package com.miduo.accountmanager.data.upload

import com.miduo.accountmanager.core.cookie.CookiePayload
import com.miduo.accountmanager.core.cookie.MiCookieExtractor
import com.miduo.accountmanager.data.api.AdminApiClient
import com.miduo.accountmanager.data.prefs.SecurePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Cookie 提取 -> 上传 的完整链路。
 *
 * 容器进程：取本进程 Cookie 上传。
 * 主进程：汇总 Room 里各账号已存好的 Cookie 行，一次请求批量上传（见 UploadAllCookiesUseCase）。
 * 关键：Cookie 按进程隔离，主进程读不到 CookieManager，只能读 Room 里的 cookieLine。
 */
class CookieUploader(
    private val prefs: SecurePrefs,
    private val api: AdminApiClient = AdminApiClient()
) {

    /** 取出当前容器进程的 Cookie 三元组 */
    fun currentPayload(): CookiePayload? = MiCookieExtractor.extract()

    /**
     * 上传当前容器的 Cookie。
     * token 优先复用缓存；缓存失效（401/403）时自动重新登录并重试一次。
     */
    suspend fun uploadCurrent(): AdminApiClient.Result {
        val payload = currentPayload()
            ?: return AdminApiClient.Result.Failure("本账号尚未登录，或 Cookie 字段不完整")
        return upload(listOf(payload))
    }

    /** 登录 + 查询账号列表，用于设置页测试连接 */
    suspend fun testConnection(): AdminApiClient.Result = withContext(Dispatchers.IO) {
        val baseUrl = prefs.serverBaseUrl
        val token = ensureToken(baseUrl) ?: return@withContext lastFailure
        api.fetchAccounts(baseUrl, token)
    }

    suspend fun upload(payloads: List<CookiePayload>): AdminApiClient.Result =
        withContext(Dispatchers.IO) { uploadBlocking(payloads) }

    private fun uploadBlocking(payloads: List<CookiePayload>): AdminApiClient.Result {
        val baseUrl = prefs.serverBaseUrl
        if (baseUrl.isBlank()) {
            return AdminApiClient.Result.Failure("未配置服务器地址")
        }
        var token = prefs.authToken
        if (token.isBlank()) {
            token = ensureToken(baseUrl) ?: return lastFailure
        }

        var result = api.upload(baseUrl, token, payloads)
        if (result is AdminApiClient.Result.Failure && result.unauthorized) {
            // token 过期：重新登录再试一次
            prefs.authToken = ""
            token = ensureToken(baseUrl) ?: return lastFailure
            result = api.upload(baseUrl, token, payloads)
        }
        return result
    }

    /** 登录并缓存 token，失败时记录原因 */
    private fun ensureToken(baseUrl: String): String? {
        val login = api.login(baseUrl, prefs.adminUser, prefs.adminPass)
        return when (login) {
            is AdminApiClient.Result.Success -> {
                prefs.authToken = login.message
                login.message
            }
            is AdminApiClient.Result.Failure -> {
                lastFailure = login
                null
            }
        }
    }

    private var lastFailure: AdminApiClient.Result.Failure =
        AdminApiClient.Result.Failure("尚未登录管理端")
}
