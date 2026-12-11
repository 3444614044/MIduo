package com.miduo.accountmanager.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.miduo.accountmanager.core.container.ContainerManager
import com.miduo.accountmanager.data.api.AdminApiClient
import com.miduo.accountmanager.data.prefs.SecurePrefs
import com.miduo.accountmanager.data.repository.AccountRepository
import com.miduo.accountmanager.data.upload.CookieUploader
import com.miduo.accountmanager.domain.usecase.UploadAllCookiesUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(
    private val prefs: SecurePrefs,
    private val repository: AccountRepository,
    private val containerManager: ContainerManager
) : ViewModel() {

    var lockEnabled: Boolean
        get() = prefs.lockEnabled
        set(value) {
            prefs.lockEnabled = value
            if (!value) prefs.locked = false
        }

    var lockTimeoutMinutes: Int
        get() = prefs.lockTimeoutMinutes
        set(value) { prefs.lockTimeoutMinutes = value }

    var jsCleanupEnabled: Boolean
        get() = prefs.jsCleanupEnabled
        set(value) { prefs.jsCleanupEnabled = value }

    var desktopUa: Boolean
        get() = prefs.desktopUa
        set(value) { prefs.desktopUa = value }

    var serverBaseUrl: String
        get() = prefs.serverBaseUrl
        set(value) { prefs.serverBaseUrl = value.trim() }

    var adminUser: String
        get() = prefs.adminUser
        set(value) { prefs.adminUser = value.trim() }

    var adminPass: String
        get() = prefs.adminPass
        set(value) { prefs.adminPass = value }

    var autoUploadEnabled: Boolean
        get() = prefs.autoUploadEnabled
        set(value) { prefs.autoUploadEnabled = value }

    /** 一键上传：汇总 Room 中所有账号的 Cookie，一次请求导入代理 */
    suspend fun uploadAll(): AdminApiClient.Result = withContext(Dispatchers.IO) {
        UploadAllCookiesUseCase(repository, prefs)()
    }

    /** 保存配置后旧 token 立即失效，避免用旧凭据指向新服务器 */
    fun invalidateToken() {
        prefs.authToken = ""
    }

    /**
     * 测试连接：登录 + GET /api/admin/accounts。
     * 只验证服务器与凭据，不读取 Cookie（Cookie 只能在容器进程取）。
     */
    suspend fun testConnection(): AdminApiClient.Result = withContext(Dispatchers.IO) {
        CookieUploader(prefs).testConnection()
    }

    fun clearAll(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.resetAllLoginState()
            containerManager.purgeAll()
            onDone()
        }
    }

    companion object {
        fun factory(
            prefs: SecurePrefs,
            repository: AccountRepository,
            containerManager: ContainerManager
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SettingsViewModel(prefs, repository, containerManager) as T
        }
    }
}
