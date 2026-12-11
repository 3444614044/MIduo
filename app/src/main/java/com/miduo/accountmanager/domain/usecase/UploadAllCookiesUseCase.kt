package com.miduo.accountmanager.domain.usecase

import com.miduo.accountmanager.core.cookie.MiCookieExtractor
import com.miduo.accountmanager.data.api.AdminApiClient
import com.miduo.accountmanager.data.prefs.SecurePrefs
import com.miduo.accountmanager.data.repository.AccountRepository
import com.miduo.accountmanager.data.upload.CookieUploader

/**
 * 一键上传全部账号的 Cookie 到 mimo_proxy。
 *
 * Cookie 按容器进程隔离，主进程读不到 CookieManager；
 * 因此各账号登录成功时把完整 Cookie 行写进 Room 的 cookieLine，
 * 这里从 Room 汇总后拼成多行，一次 POST 全部导入（代理模式 B 支持多行批量）。
 *
 * 同一 userId 只保留一行，避免重复导入。
 */
class UploadAllCookiesUseCase(
    private val repository: AccountRepository,
    private val prefs: SecurePrefs
) {
    suspend operator fun invoke(): AdminApiClient.Result {
        val payloads = repository.snapshot()
            .mapNotNull { MiCookieExtractor.extractFrom(it.cookieLine) }
            .distinctBy { it.userId }

        if (payloads.isEmpty()) {
            return AdminApiClient.Result.Failure(
                "还没有任何账号取到 Cookie，请先打开账号并完成登录"
            )
        }
        val result = CookieUploader(prefs).upload(payloads)
        prefs.lastUploadResult = when (result) {
            is AdminApiClient.Result.Success -> result.message
            is AdminApiClient.Result.Failure -> result.message
        }
        return result
    }
}
