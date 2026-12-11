package com.miduo.accountmanager.data.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import com.miduo.accountmanager.core.security.KeystoreHelper
import com.miduo.accountmanager.data.api.AdminApiClient

/**
 * 加密偏好存储。Keystore 在个别设备上可能不可用，这里降级为普通 SharedPreferences，
 * 保证功能不中断（应用锁强度下降，但不会崩溃）。
 */
class SecurePrefs(context: Context) {

    private val prefs: SharedPreferences = try {
        EncryptedSharedPreferences.create(
            context,
            FILE_NAME,
            KeystoreHelper.masterKey(context),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (t: Throwable) {
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
    }

    var lockEnabled: Boolean
        get() = prefs.getBoolean(KEY_LOCK_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_LOCK_ENABLED, value).apply()

    var lockTimeoutMinutes: Int
        get() = prefs.getInt(KEY_LOCK_TIMEOUT, 1)
        set(value) = prefs.edit().putInt(KEY_LOCK_TIMEOUT, value).apply()

    var jsCleanupEnabled: Boolean
        get() = prefs.getBoolean(KEY_JS_CLEANUP, true)
        set(value) = prefs.edit().putBoolean(KEY_JS_CLEANUP, value).apply()

    var desktopUa: Boolean
        get() = prefs.getBoolean(KEY_DESKTOP_UA, false)
        set(value) = prefs.edit().putBoolean(KEY_DESKTOP_UA, value).apply()

    /** 最近一次退后台的时间戳。主进程与容器进程共享，用于跨进程判断是否需要上锁 */
    var lastBackgroundAt: Long
        get() = prefs.getLong(KEY_LAST_BACKGROUND, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_BACKGROUND, value).apply()

    var locked: Boolean
        get() = prefs.getBoolean(KEY_LOCKED, false)
        set(value) = prefs.edit().putBoolean(KEY_LOCKED, value).apply()

    // ---------- 管理端接口 ----------

    var serverBaseUrl: String
        get() = prefs.getString(KEY_SERVER_BASE_URL, null)
            ?: AdminApiClient.DEFAULT_BASE_URL
        set(value) = prefs.edit().putString(KEY_SERVER_BASE_URL, value).apply()

    var adminUser: String
        get() = prefs.getString(KEY_ADMIN_USER, null) ?: "admin"
        set(value) = prefs.edit().putString(KEY_ADMIN_USER, value).apply()

    var adminPass: String
        get() = prefs.getString(KEY_ADMIN_PASS, null) ?: ""
        set(value) = prefs.edit().putString(KEY_ADMIN_PASS, value).apply()

    /** 登录拿到并缓存的 token；失效后清空并重新登录 */
    var authToken: String
        get() = prefs.getString(KEY_AUTH_TOKEN, null) ?: ""
        set(value) = prefs.edit().putString(KEY_AUTH_TOKEN, value).apply()

    /** 登录成功后自动上传本账号 Cookie */
    var autoUploadEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_UPLOAD, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_UPLOAD, value).apply()

    // ---------- 登录凭据与交互策略 ----------

    /**
     * 账号级登录邮箱。按 accountId 分键存储，避免跨账号串用。
     * 凭据只在容器进程注入登录页时使用，不对外发送。
     */
    fun loginEmail(accountId: String): String {
        if (accountId.isBlank()) return ""
        return prefs.getString(KEY_LOGIN_EMAIL + accountId, null) ?: ""
    }

    fun setLoginEmail(accountId: String, value: String) {
        if (accountId.isBlank()) return
        prefs.edit().putString(KEY_LOGIN_EMAIL + accountId, value.trim()).apply()
    }

    fun loginPassword(accountId: String): String {
        if (accountId.isBlank()) return ""
        return prefs.getString(KEY_LOGIN_PASS + accountId, null) ?: ""
    }

    fun setLoginPassword(accountId: String, value: String) {
        if (accountId.isBlank()) return
        prefs.edit().putString(KEY_LOGIN_PASS + accountId, value).apply()
    }

    fun clearCredentials(accountId: String) {
        if (accountId.isBlank()) return
        prefs.edit()
            .remove(KEY_LOGIN_EMAIL + accountId)
            .remove(KEY_LOGIN_PASS + accountId)
            .apply()
    }

    /** true = 域外链接也在容器内打开，永不跳外部浏览器（默认，满足「不跳转其他浏览器」） */
    var keepLinksInApp: Boolean
        get() = prefs.getBoolean(KEY_KEEP_IN_APP, true)
        set(value) = prefs.edit().putBoolean(KEY_KEEP_IN_APP, value).apply()

    /** 登录成功后自动关闭容器页回到主页 */
    var autoBackAfterLogin: Boolean
        get() = prefs.getBoolean(KEY_AUTO_BACK, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_BACK, value).apply()

    /** 最近一次成功取到的 Cookie 行，供设置页查看与排查 */
    var lastCookiePayload: String
        get() = prefs.getString(KEY_LAST_COOKIE, null) ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_COOKIE, value).apply()

    /** 最近一次上传结果，供容器页展示 */
    var lastUploadResult: String
        get() = prefs.getString(KEY_LAST_UPLOAD, null) ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_UPLOAD, value).apply()

    companion object {
        private const val FILE_NAME = "miduo_secure"
        private const val KEY_LOCK_ENABLED = "lock_enabled"
        private const val KEY_LOCK_TIMEOUT = "lock_timeout"
        private const val KEY_JS_CLEANUP = "js_cleanup"
        private const val KEY_DESKTOP_UA = "desktop_ua"
        private const val KEY_LOCKED = "locked"
        private const val KEY_LAST_BACKGROUND = "last_background"
        private const val KEY_SERVER_BASE_URL = "server_base_url"
        private const val KEY_ADMIN_USER = "admin_user"
        private const val KEY_ADMIN_PASS = "admin_pass"
        private const val KEY_AUTH_TOKEN = "auth_token"
        private const val KEY_AUTO_UPLOAD = "auto_upload"
        private const val KEY_LAST_UPLOAD = "last_upload_result"
        private const val KEY_LOGIN_EMAIL = "login_email_"
        private const val KEY_LOGIN_PASS = "login_pass_"
        private const val KEY_KEEP_IN_APP = "keep_links_in_app"
        private const val KEY_AUTO_BACK = "auto_back_after_login"
        private const val KEY_LAST_COOKIE = "last_cookie_payload"
    }
}
