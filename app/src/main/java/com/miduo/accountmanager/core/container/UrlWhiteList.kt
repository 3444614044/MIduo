package com.miduo.accountmanager.core.container

import android.net.Uri
import java.util.Locale

/**
 * 域名白名单。
 *
 * 判断必须在 host 上做后缀匹配，不能用 url.contains("mi.com")：
 * 后者会被 https://evil.com/?next=mi.com 之类的地址绕过。
 *
 * 登录链路用到的域（小米账号体系 + MiMo 各入口）都在下面，
 * 保证整个登录流程不跳出容器。
 */
object UrlWhiteList {

    private val ROOTS = listOf(
        // 小米账号与云服务
        "mi.com",
        "xiaomi.com",
        "xiaomi.cn",
        "miui.com",
        // MiMo 各入口（xiaomichatbot_ 系列 Cookie 出自这些域）
        "xiaomimimo.com",
        // 接码平台（可选，用户在设置里开启后才需要）
        "215.im"
    )

    fun isInternal(url: String?): Boolean {
        if (url == null) return false
        if (url.startsWith("about:") || url.startsWith("data:")) return true
        val host = runCatching { Uri.parse(url).host }.getOrNull()
            ?.lowercase(Locale.US) ?: return false
        return ROOTS.any { host == it || host.endsWith(".$it") }
    }

    /** 是否需要登录态：只有小米账号域下才有登录 Cookie */
    fun isAuthDomain(url: String?): Boolean {
        val host = runCatching { Uri.parse(url).host }.getOrNull()
            ?.lowercase(Locale.US) ?: return false
        return listOf("mi.com", "xiaomi.com", "xiaomimimo.com").any {
            host == it || host.endsWith(".$it")
        }
    }
}
