package com.miduo.accountmanager.core.container

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebView
import java.io.File

/**
 * Cookie / 缓存隔离。
 * 注意：applySuffix 只能在一个进程内调用一次，且必须在任何 WebView 实例化之前。
 */
object CookieIsolator {

    @Volatile
    private var applied: String? = null

    fun applySuffix(slot: ContainerSlot) {
        if (applied == slot.suffix) return
        check(applied == null) {
            "WebView data directory suffix already set to $applied in this process"
        }
        WebView.setDataDirectorySuffix(slot.suffix)
        applied = slot.suffix
    }

    /** 当前进程已应用的后缀，未应用则为 null */
    fun appliedSuffix(): String? = applied

    fun clearCookies() {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.removeAllCookies(null)
        cookieManager.removeSessionCookies(null)
        cookieManager.flush()
    }

    /** 读取指定域下的 Cookie 串，用于登录态检测 */
    fun cookieFor(url: String): String? = runCatching {
        CookieManager.getInstance().getCookie(url)
    }.getOrNull()

    /** 删除某槽位的 WebView 数据目录（Cookie、Cache、localStorage 的物理载体） */
    fun deleteDataDirs(context: Context, slot: ContainerSlot) {
        val names = listOf(
            "app_webview_${slot.suffix}",
            "app_webview_${slot.suffix}_code_cache",
            "app_webview_${slot.suffix}_crashpad"
        )
        names
            .map { File(context.dataDir, it) }
            .filter { it.exists() }
            .forEach { runCatching { it.deleteRecursively() } }

        // WebView 的部分偏好与崩溃计数存在 shared_prefs 下
        context.filesDir.parentFile?.let { root ->
            File(root, "shared_prefs").listFiles()
                ?.filter { it.name.contains(slot.suffix) }
                ?.forEach { runCatching { it.delete() } }
        }
    }
}
