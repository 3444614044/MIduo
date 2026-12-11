package com.miduo.accountmanager.core.container

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.PopupMenu
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.miduo.accountmanager.MainActivity
import com.miduo.accountmanager.R
import com.miduo.accountmanager.core.cookie.MiCookieExtractor
import com.miduo.accountmanager.core.js.AndroidBridge
import com.miduo.accountmanager.core.js.AutoLoginJs
import com.miduo.accountmanager.core.js.JsInjector
import com.miduo.accountmanager.core.js.LoginDetector
import com.miduo.accountmanager.core.security.SecurityManager
import com.miduo.accountmanager.data.api.AdminApiClient
import com.miduo.accountmanager.data.db.AccountDao
import com.miduo.accountmanager.data.db.AppDatabase
import com.miduo.accountmanager.data.prefs.SecurePrefs
import com.miduo.accountmanager.data.upload.CookieUploader
import com.miduo.accountmanager.databinding.ActivityContainerBinding
import com.miduo.accountmanager.domain.model.Account
import com.miduo.accountmanager.domain.model.StartPageUrls
import com.miduo.accountmanager.ui.browser.BrowserToolbar
import com.miduo.accountmanager.ui.browser.BrowserViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 容器进程内的浏览页宿主。Manifest 中为 5 个槽位各声明一个子类，
 * 每个子类运行在不同的 :cN 进程里，从而实现 Cookie/缓存的物理隔离。
 */
open class ContainerHostActivity : AppCompatActivity(), WebViewHost {

    protected lateinit var binding: ActivityContainerBinding
    protected val viewModel: BrowserViewModel by viewModels()
    private lateinit var dao: AccountDao
    private lateinit var securePrefs: SecurePrefs
    private lateinit var toolbarBinder: BrowserToolbar
    private lateinit var securityManager: SecurityManager
    private lateinit var cookieUploader: CookieUploader

    private var accountId: String = ""
    private var account: Account? = null
    private var webView: WebView? = null
    private var bridge: AndroidBridge? = null
    private var pendingLoginCheck = false
    private var autoLoginTried = false
    private var captchaDetected = false
    private var finishingByLogin = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 依赖先于 accountId 校验初始化，避免 finish 后生命周期回调访问未初始化的字段
        dao = AppDatabase.get(this).accountDao()
        securePrefs = SecurePrefs(this)
        securityManager = SecurityManager(this, securePrefs)
        cookieUploader = CookieUploader(securePrefs)

        accountId = intent.getStringExtra(ContainerManager.EXTRA_ACCOUNT_ID).orEmpty()
        if (accountId.isEmpty()) {
            finish()
            return
        }

        binding = ActivityContainerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        toolbarBinder = BrowserToolbar(binding) { action ->
            when (action) {
                BrowserToolbar.Action.BACK -> webView?.goBack()
                BrowserToolbar.Action.FORWARD -> webView?.goForward()
                BrowserToolbar.Action.REFRESH -> webView?.reload()
                BrowserToolbar.Action.HOME -> webView?.loadUrl(startUrl())
            }
        }

        if (securityManager.shouldLock()) {
            goUnlock()
            return
        }

        binding.actionMore.setOnClickListener { showOverflowMenu(it) }
        observeState()

        lifecycleScope.launch {
            val acc = dao.getById(accountId)
            if (acc == null) {
                finish()
                return@launch
            }
            account = acc
            bindHeader(acc)
            attachWebView(acc)
        }
    }

    private fun goUnlock() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_REQUEST_UNLOCK, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )
        finish()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun attachWebView(acc: Account) {
        val config = ContainerAccountConfig(
            accountId = acc.id,
            userAgent = acc.userAgent ?: if (securePrefs.desktopUa) WebViewFactory.UA_DESKTOP else null,
            startUrl = startUrl()
        )
        val wv = ContainerRuntime.getOrCreate(this, config, this)
        (wv.parent as? ViewGroup)?.removeView(wv)

        if (bridge == null) {
            bridge = AndroidBridge(lifecycleScope) { onLoginDetected(null) }
            wv.addJavascriptInterface(bridge!!, AndroidBridge.NAME)
        }
        binding.webContainer.addView(wv)
        webView = wv
        pendingLoginCheck = !acc.loggedIn

        if (wv.url == null) {
            wv.loadUrl(startUrl())
        } else {
            toolbarBinder.update(wv)
        }
    }

    private fun startUrl(): String {
        val acc = account ?: return StartPageUrls.MI_ACCOUNT_CENTER
        return StartPageUrls.getUrl(acc.startPage, acc.customUrl)
    }

    private fun bindHeader(acc: Account) {
        binding.toolbarTitle.text = acc.remark
        binding.toolbarColorTag.background = BrowserToolbar.colorDot(acc.colorTag)
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.progress.collect { progress ->
                    val visible = progress in 1..99
                    binding.progressBar.visibility = if (visible) View.VISIBLE else View.GONE
                    binding.progressBar.progress = progress
                }
            }
        }
    }

    private fun showOverflowMenu(anchor: View) {
        val menu = PopupMenu(this, anchor)
        menu.inflate(R.menu.menu_container)
        menu.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_mark_login -> {
                    onLoginDetected(null, force = true)
                    true
                }
                R.id.action_open_external -> {
                    val url = webView?.url
                    if (!url.isNullOrEmpty()) handleExternally(url)
                    true
                }
                R.id.action_copy_link -> {
                    copyLink(webView?.url)
                    true
                }
                R.id.action_clear_data -> {
                    clearContainerData()
                    true
                }
                R.id.action_upload_cookie -> {
                    uploadCookie(manual = true)
                    true
                }
                else -> false
            }
        }
        menu.show()
    }

    private fun clearContainerData() {
        val acc = account ?: return
        val slot = ContainerSlot.fromContainerDir(acc.containerDir) ?: return
        ContainerRuntime.destroy(acc.id)
        binding.webContainer.removeAllViews()
        webView = null
        CookieIsolator.clearCookies()
        CookieIsolator.deleteDataDirs(this, slot)
        lifecycleScope.launch {
            dao.getById(acc.id)?.let { dao.update(it.copy(loggedIn = false, displayName = null, avatarUrl = null)) }
        }
        recreate()
        Toast.makeText(this, R.string.msg_data_cleared, Toast.LENGTH_SHORT).show()
    }

    /** 手动上传：从菜单触发，结果直接 Toast */
    private fun uploadCookie(manual: Boolean = false) {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { cookieUploader.uploadCurrent() }
            val text = describe(result)
            securePrefs.lastUploadResult = text
            if (manual || result is AdminApiClient.Result.Failure) {
                Toast.makeText(this@ContainerHostActivity, text, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun describe(result: AdminApiClient.Result): String = when (result) {
        is AdminApiClient.Result.Success -> getString(R.string.msg_upload_ok, result.message)
        is AdminApiClient.Result.Failure -> getString(R.string.msg_upload_fail, result.message)
    }

    private fun copyLink(url: String?) {
        if (url.isNullOrEmpty()) return
        val manager = getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        manager?.setPrimaryClip(android.content.ClipData.newPlainText("url", url))
        Toast.makeText(this, R.string.msg_link_copied, Toast.LENGTH_SHORT).show()
    }

    // ---------- WebViewHost ----------

    override fun onProgressChanged(progress: Int) {
        viewModel.setProgress(progress)
    }

    override fun onPageStarted(url: String) = Unit

    override fun onPageFinished(url: String) {
        toolbarBinder.update(webView)
        lifecycleScope.launch {
            viewModel.setTitle(webView?.title)
            if (securePrefs.jsCleanupEnabled) {
                webView?.let { JsInjector.injectCleanup(it) }
            }
            val wv = webView ?: return@launch
            if (UrlWhiteList.isAuthDomain(url) && account?.loggedIn != true) {
                tryAutoLogin(wv, url)
            }
            if (pendingLoginCheck) {
                detectLogin(wv, url)
            }
        }
    }

    /** 已有邮箱密码且尚未尝试过 -> 自动填充并提交 */
    private fun tryAutoLogin(wv: WebView, url: String) {
        if (autoLoginTried) return
        val id = accountId
        val email = securePrefs.loginEmail(id)
        val password = securePrefs.loginPassword(id)
        if (email.isBlank() || password.isBlank()) return
        autoLoginTried = true
        wv.evaluateJavascript(AutoLoginJs.build(email, password, submit = true)) { result ->
            when {
                result.contains("need-captcha") -> {
                    captchaDetected = true
                    onCaptchaRequired()
                }
                result.contains("no-email-field") -> Unit // 页面不是登录表单，交给用户手动
                else -> Unit
            }
        }
    }

    /** 页面需要验证码：不自动取码，提示用户在页面内手动完成 */
    private fun onCaptchaRequired() {
        Toast.makeText(this, R.string.msg_captcha_manual, Toast.LENGTH_LONG).show()
    }

    override fun onTitleReceived(title: String?) {
        viewModel.setTitle(title)
    }

    /**
     * 默认不跳外部浏览器：域外链接一律继续在容器内加载，
     * 保证登录流程不被打断（用户要求）。设置里可改回用浏览器打开。
     */
    override fun handleExternally(url: String): Boolean {
        if (securePrefs.keepLinksInApp) return false
        return runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
            true
        }.getOrDefault(false)
    }

    override fun onCreateWindow(url: String) {
        webView?.loadUrl(url)
    }

    private fun detectLogin(view: WebView, url: String) {
        LoginDetector.check(
            view = view,
            url = url,
            scope = lifecycleScope,
            onSuccess = { onLoginDetected(it) }
        )
    }

    private fun onLoginDetected(displayName: String?, force: Boolean = false) {
        if (!pendingLoginCheck && !force) return
        val acc = account ?: return
        pendingLoginCheck = false

        lifecycleScope.launch {
            // 取三个 Cookie，取全才算登录完成
            val payload = MiCookieExtractor.extract()
            val ready = payload != null
            // 写入 Room 而非仅存本地偏好：主进程一键上传时从这里汇总所有账号的 Cookie
            val cookieLine = payload?.toLine().orEmpty()
            if (ready) {
                securePrefs.lastCookiePayload = cookieLine
            }

            dao.getById(acc.id)?.let {
                dao.update(
                    it.copy(
                        loggedIn = ready,
                        cookieReady = ready,
                        cookieLine = cookieLine,
                        displayName = displayName ?: payload?.userId,
                        lastUsedAt = System.currentTimeMillis()
                    )
                )
            }

            if (!ready) {
                Toast.makeText(
                    this@ContainerHostActivity,
                    R.string.msg_cookie_incomplete,
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }

            Toast.makeText(this@ContainerHostActivity, R.string.msg_login_detected, Toast.LENGTH_SHORT).show()
            if (securePrefs.autoUploadEnabled) {
                uploadCookie(manual = false)
            }
            if (securePrefs.autoBackAfterLogin) {
                finishingByLogin = true
                Toast.makeText(
                    this@ContainerHostActivity,
                    R.string.msg_back_to_home,
                    Toast.LENGTH_SHORT
                ).show()
                finish()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (!::securityManager.isInitialized) return
        if (securityManager.shouldLock()) {
            goUnlock()
        } else {
            securityManager.markForeground()
        }
    }

    override fun onStop() {
        super.onStop()
        if (!::securityManager.isInitialized) return
        if (!isFinishing && !isChangingConfigurations) {
            securityManager.markBackground()
        }
    }

    override fun onBackPressed() {
        val wv = webView
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        if (finishingByLogin) {
            // 登录成功主动退出：保留 WebView 实例与 Cookie，下次打开直接是已登录态
            webView?.let { (it.parent as? ViewGroup)?.removeView(it) }
        } else {
            webView?.let { (it.parent as? ViewGroup)?.removeView(it) }
        }
        super.onDestroy()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        ContainerRuntime.trim(level, accountId.takeIf { it.isNotEmpty() })
    }
}

class ContainerHostActivity0 : ContainerHostActivity()
class ContainerHostActivity1 : ContainerHostActivity()
class ContainerHostActivity2 : ContainerHostActivity()
class ContainerHostActivity3 : ContainerHostActivity()
class ContainerHostActivity4 : ContainerHostActivity()
class ContainerHostActivity5 : ContainerHostActivity()
class ContainerHostActivity6 : ContainerHostActivity()
class ContainerHostActivity7 : ContainerHostActivity()
class ContainerHostActivity8 : ContainerHostActivity()
class ContainerHostActivity9 : ContainerHostActivity()
class ContainerHostActivity10 : ContainerHostActivity()
class ContainerHostActivity11 : ContainerHostActivity()
class ContainerHostActivity12 : ContainerHostActivity()
class ContainerHostActivity13 : ContainerHostActivity()
class ContainerHostActivity14 : ContainerHostActivity()
class ContainerHostActivity15 : ContainerHostActivity()
class ContainerHostActivity16 : ContainerHostActivity()
class ContainerHostActivity17 : ContainerHostActivity()
class ContainerHostActivity18 : ContainerHostActivity()
class ContainerHostActivity19 : ContainerHostActivity()
