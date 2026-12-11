package com.miduo.accountmanager.core.container

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout

object WebViewFactory {

    const val DEFAULT_UA_MOBILE =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/120.0.0.0 Mobile Safari/537.36"

    const val UA_DESKTOP =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    @SuppressLint("SetJavaScriptEnabled")
    fun create(appContext: Context, account: ContainerAccountConfig, host: WebViewHost): WebView {
        // 用 applicationContext 创建，避免 WebView 长期持有 Activity 造成泄漏
        val webView = WebView(appContext)
        webView.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            loadWithOverviewMode = true
            useWideViewPort = true
            mediaPlaybackRequiresUserGesture = false
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            // 安全：禁止本地文件与内容提供者访问，阻断 file:// 越界
            allowFileAccess = false
            allowContentAccess = false
            // 不允许混合内容，避免 HTTPS 页面里加载 HTTP 资源
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            userAgentString = account.userAgent ?: DEFAULT_UA_MOBILE
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                host.onProgressChanged(newProgress)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                host.onTitleReceived(title)
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: android.os.Message?
            ): Boolean {
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                // 不新建窗口，直接在当前 WebView 打开，保持登录态与 Cookie
                transport.webView = view
                resultMsg.sendToTarget()
                return true
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (url != null) host.onPageStarted(url)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (url != null) host.onPageFinished(url)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: android.webkit.WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return false
                if (UrlWhiteList.isInternal(url)) return false
                // 域外链接或第三方 scheme：交给系统浏览器，不污染当前容器
                return host.handleExternally(url)
            }
        }

        return webView
    }
}

/** WebView 创建所需的最小账号配置，避免 core 层依赖 Room 实体 */
data class ContainerAccountConfig(
    val accountId: String,
    val userAgent: String?,
    val startUrl: String
)
