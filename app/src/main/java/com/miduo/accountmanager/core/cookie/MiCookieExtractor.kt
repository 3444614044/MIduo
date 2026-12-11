package com.miduo.accountmanager.core.cookie

import android.webkit.CookieManager
import com.miduo.accountmanager.domain.model.StartPageUrls
import java.util.Locale

/**
 * 提取 mimo 登录态的三个 Cookie：
 *   xiaomichatbot_ph / xiaomichatbot_serviceToken / userId
 *
 * 必须在容器进程（:cN）内调用：Cookie 按进程数据目录隔离，主进程读到的一定是空。
 *
 * 三个字段全部取到才算成功，缺任一返回 null，避免上传半截数据。
 */
object MiCookieExtractor {

    /** serviceToken 两种写法都认 */
    private val SERVICE_TOKEN_KEYS = listOf("xiaomichatbot_servicetoken", "servicetoken")
    private val USER_ID_KEYS = listOf("userid")
    private val PH_KEYS = listOf("xiaomichatbot_ph")

    fun extract(): CookiePayload? = extractFrom(readMerged())

    fun extractFrom(raw: String?): CookiePayload? {
        if (raw.isNullOrBlank()) return null
        val map = parse(raw)
        if (map.isEmpty()) return null
        return CookiePayload(
            serviceToken = firstValue(map, SERVICE_TOKEN_KEYS),
            userId = firstValue(map, USER_ID_KEYS),
            ph = firstValue(map, PH_KEYS)
        ).takeIf { it.isValid }
    }

    /**
     * 解析 Cookie 串，值可被引号包裹。
     * 注意 ph 的取值以 "==" 结尾，必须用 limit=2 切分，否则会被截断。
     */
    fun parse(raw: String): Map<String, String> {
        val out = linkedMapOf<String, String>()
        raw.split(";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) return@forEach
                val key = part.substring(0, idx).trim().lowercase(Locale.US)
                val value = part.substring(idx + 1).trim().trim('"').trim('\'')
                if (key.isNotEmpty() && value.isNotEmpty()) out[key] = value
            }
        return out
    }

    private fun firstValue(map: Map<String, String>, keys: List<String>): String =
        keys.firstNotNullOfOrNull { map[it] }.orEmpty()

    /** 逐域读取并合并，避免漏掉只在某个域下发的字段 */
    fun readMerged(): String {
        val manager = runCatching { CookieManager.getInstance() }.getOrNull() ?: return ""
        return buildString {
            StartPageUrls.COOKIE_PROBE_URLS.forEach { url ->
                val value = runCatching { manager.getCookie(url) }.getOrNull()
                if (!value.isNullOrBlank()) {
                    if (isNotEmpty()) append(';')
                    append(value)
                }
            }
        }
    }
}
