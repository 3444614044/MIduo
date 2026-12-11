package com.miduo.accountmanager.core.container

import android.content.Context
import android.webkit.WebView
import java.util.LinkedHashMap

/**
 * 容器进程运行时：持有本进程槽位与 WebView 实例池。
 *
 * 一个进程固定服务一个槽位，池内通常只有 1 个实例；
 * 仍保留 LRU 上限是为了兼容未来「一进程多实例」或异常重建的情况。
 */
object ContainerRuntime {

    private const val MAX_POOL_SIZE = 5

    @Volatile
    var slot: ContainerSlot? = null
        private set

    private val pool = LinkedHashMap<String, WebView>(MAX_POOL_SIZE, 0.75f, true)

    @Synchronized
    fun init(slot: ContainerSlot) {
        if (this.slot == null) {
            CookieIsolator.applySuffix(slot)
            this.slot = slot
        }
    }

    @Synchronized
    fun getOrCreate(
        context: Context,
        config: ContainerAccountConfig,
        host: WebViewHost
    ): WebView {
        pool[config.accountId]?.let { return it }
        val webView = WebViewFactory.create(context.applicationContext, config, host)
        pool[config.accountId] = webView
        if (pool.size > MAX_POOL_SIZE) {
            val eldest = pool.entries.firstOrNull()
            if (eldest != null) {
                eldest.value.destroy()
                pool.remove(eldest.key)
            }
        }
        return webView
    }

    @Synchronized
    fun peek(accountId: String): WebView? = pool[accountId]

    @Synchronized
    fun destroy(accountId: String) {
        pool.remove(accountId)?.let {
            runCatching {
                it.stopLoading()
                it.loadUrl("about:blank")
                it.clearHistory()
                it.destroy()
            }
        }
    }

    @Synchronized
    fun destroyAll() {
        pool.values.forEach { runCatching { it.destroy() } }
        pool.clear()
    }

    @Synchronized
    fun size(): Int = pool.size

    /** 系统内存紧张时释放非当前实例的 WebView */
    @Synchronized
    fun trim(level: Int, keepAccountId: String?) {
        if (level < android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) return
        pool.entries.filter { it.key != keepAccountId }
            .forEach {
                it.value.destroy()
                pool.remove(it.key)
            }
    }
}
