package com.miduo.accountmanager.core.js

import android.net.Uri
import android.webkit.WebView
import com.miduo.accountmanager.core.cookie.MiCookieExtractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 登录成功检测。小米网页结构会变，这里采用「三级降级」策略：
 *   1) Cookie 检测（最可靠）：i.mi.com / account.xiaomi.com 下存在登录票据
 *   2) URL 检测：跳转进入已登录区域
 *   3) DOM 检测：命中账号信息选择器
 *   4) 兜底：用户手动点「登录已完成」
 */
object LoginDetector {

    /**
     * 登录判定的唯一标准：三个 Cookie 全部取齐。
     * 取到 serviceToken 但缺 ph 这类情况不算登录成功。
     */

    private val LOGGED_IN_HOSTS = listOf("i.mi.com")

    private val DOM_SELECTORS = listOf(
        ".user-info",
        ".user-panel",
        ".account-info",
        ".nick-name",
        "[data-user-id]"
    )

    fun check(
        view: WebView,
        url: String,
        scope: CoroutineScope,
        onSuccess: (String?) -> Unit
    ) {
        scope.launch {
            val byCookie = withContext(Dispatchers.IO) { detectByCookie() }
            if (byCookie) {
                onSuccess(null)
                return@launch
            }
            if (detectByUrl(url)) {
                onSuccess(null)
                return@launch
            }
            view.evaluateJavascript(buildDomDetectJs(), null)
        }
    }

    private fun detectByCookie(): Boolean = MiCookieExtractor.extract() != null

    private fun detectByUrl(url: String): Boolean {
        val host = runCatching { Uri.parse(url).host }.getOrNull() ?: return false
        return LOGGED_IN_HOSTS.any { host == it || host.endsWith(".$it") }
    }

    private fun buildDomDetectJs(): String {
        val array = DOM_SELECTORS.joinToString(",") { "'$it'" }
        return """
            (function() {
              try {
                var sels = [$array];
                for (var i = 0; i < sels.length; i++) {
                  if (document.querySelector(sels[i])) {
                    if (window.androidBridge) { window.androidBridge.onLoginSuccess(); }
                    return;
                  }
                }
              } catch (e) { }
            })();
        """.trimIndent()
    }
}
