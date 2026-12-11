package com.miduo.accountmanager

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.miduo.accountmanager.core.security.SecurityManager
import com.miduo.accountmanager.databinding.ActivityMainBinding
import com.miduo.accountmanager.di.appContainer
import com.miduo.accountmanager.ui.accountlist.AccountListFragment
import com.miduo.accountmanager.ui.login.LoginFragment
import com.miduo.accountmanager.ui.settings.SettingsFragment
import com.miduo.accountmanager.ui.accountlist.AccountListFragment.AccountListHost

class MainActivity : AppCompatActivity(), AccountListHost {

    private lateinit var binding: ActivityMainBinding
    private val container by lazy { appContainer() }
    private lateinit var securityManager: SecurityManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        securityManager = container.securityManager

        if (savedInstanceState == null) {
            showFragment(AccountListFragment(), TAG_LIST, addToBackStack = false)
        }

        binding.actionSettings.setOnClickListener { openSettings() }
        binding.btnUnlock.setOnClickListener { requestUnlock() }
        supportFragmentManager.addOnBackStackChangedListener { syncToolbar() }
        syncToolbar()
    }

    override fun onStart() {
        super.onStart()
        val needUnlock = intent?.getBooleanExtra(EXTRA_REQUEST_UNLOCK, false) == true ||
            securityManager.shouldLock()
        if (needUnlock) {
            securityManager.markLocked()
            showLock(true)
            requestUnlock()
        } else {
            showLock(false)
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    private fun requestUnlock() {
        securityManager.authenticate(
            activity = this,
            onSuccess = {
                securityManager.markUnlocked()
                showLock(false)
                intent?.removeExtra(EXTRA_REQUEST_UNLOCK)
            },
            onFailed = {
                Toast.makeText(this, R.string.msg_lock_failed, Toast.LENGTH_SHORT).show()
            },
            onUnavailable = { message ->
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                showLock(false)
                container.securePrefs.lockEnabled = false
            }
        )
    }

    private fun showLock(show: Boolean) {
        binding.lockOverlay.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun syncToolbar() {
        val settingsVisible = supportFragmentManager.findFragmentByTag(TAG_SETTINGS)?.isVisible == true
        val loginVisible = supportFragmentManager.findFragmentByTag(TAG_LOGIN)?.isVisible == true
        binding.actionSettings.visibility = if (settingsVisible || loginVisible) View.GONE else View.VISIBLE
        binding.toolbarTitle.text = when {
            settingsVisible -> getString(R.string.title_settings)
            loginVisible -> getString(R.string.action_add_account)
            else -> getString(R.string.app_name)
        }
    }

    private fun openSettings() {
        if (supportFragmentManager.findFragmentByTag(TAG_SETTINGS)?.isVisible == true) return
        showFragment(SettingsFragment(), TAG_SETTINGS, addToBackStack = true)
    }

    override fun openAddAccount(accountId: String?) {
        showFragment(LoginFragment.newInstance(accountId), TAG_LOGIN, addToBackStack = true)
    }

    private fun showFragment(fragment: Fragment, tag: String, addToBackStack: Boolean) {
        val transaction = supportFragmentManager.beginTransaction()
            .replace(R.id.content, fragment, tag)
        if (addToBackStack) transaction.addToBackStack(tag)
        transaction.commit()
    }

    fun setToolbarTitle(title: String) {
        binding.toolbarTitle.text = title
    }

    companion object {
        const val EXTRA_REQUEST_UNLOCK = "extra_request_unlock"
        private const val TAG_LIST = "tag_list"
        private const val TAG_SETTINGS = "tag_settings"
        private const val TAG_LOGIN = "tag_login"
    }
}
