package com.miduo.accountmanager.domain.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 账号实体（同时作为 Room 表实体，避免实体/领域模型两套映射）。
 *
 * containerDir：容器槽位后缀，取值 "c0".."c19"，与进程 :c0..:c19 一一对应。
 * 之所以不随机生成，是因为 WebView.setDataDirectorySuffix() 在单进程内只能设置一次，
 * 必须由「进程 + 槽位」绑定来实现隔离，后缀必须与进程固定。
 */
@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey val id: String,
    val remark: String,
    val displayName: String? = null,
    val avatarUrl: String? = null,
    val containerDir: String,
    val startPage: StartPage = StartPage.MIMO_CHAT,
    val customUrl: String? = null,
    val userAgent: String? = null,
    val colorTag: Int,
    val sortOrder: Int = 0,
    val loggedIn: Boolean = false,
    val cookieReady: Boolean = false,
    /**
     * 登录成功后由容器进程写入的完整 Cookie 行。
     * Room 跨进程可见（enableMultiInstanceInvalidation），主进程「一键上传」从这里汇总。
     */
    val cookieLine: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val lastUsedAt: Long = System.currentTimeMillis()
)

enum class StartPage {
    MIMO_CHAT,
    MIMO_STUDIO,
    MIMO_PLATFORM,
    MI_ACCOUNT_CENTER,
    MI_CLOUD,
    CUSTOM
}

object StartPageUrls {
    // ---- MiMo 入口（主场景）----
    const val MIMO_CHAT = "https://mimo.xiaomi.com/"
    const val MIMO_STUDIO = "https://aistudio.xiaomimimo.com/"
    const val MIMO_PLATFORM = "https://platform.xiaomimimo.com/"

    // ---- 小米账号 ----
    const val MI_ACCOUNT_CENTER = "https://account.xiaomi.com"
    const val MI_CLOUD = "https://i.mi.com"

    fun getUrl(startPage: StartPage, customUrl: String?): String = when (startPage) {
        StartPage.MIMO_CHAT -> MIMO_CHAT
        StartPage.MIMO_STUDIO -> MIMO_STUDIO
        StartPage.MIMO_PLATFORM -> MIMO_PLATFORM
        StartPage.MI_ACCOUNT_CENTER -> MI_ACCOUNT_CENTER
        StartPage.MI_CLOUD -> MI_CLOUD
        StartPage.CUSTOM -> normalize(customUrl) ?: MIMO_CHAT
    }

    private fun normalize(url: String?): String? {
        val raw = url?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
    }

    fun label(startPage: StartPage): String = when (startPage) {
        StartPage.MIMO_CHAT -> "MiMo Chat"
        StartPage.MIMO_STUDIO -> "MiMo Studio"
        StartPage.MIMO_PLATFORM -> "MiMo 开放平台"
        StartPage.MI_ACCOUNT_CENTER -> "小米账号中心"
        StartPage.MI_CLOUD -> "小米云服务"
        StartPage.CUSTOM -> "自定义"
    }

    /** Cookie 抓取时依次探测的域，覆盖 mimo 与小米账号 */
    val COOKIE_PROBE_URLS = listOf(
        "https://mimo.xiaomi.com/",
        "https://aistudio.xiaomimimo.com/",
        "https://platform.xiaomimimo.com/",
        "https://account.xiaomi.com/",
        "https://i.mi.com/"
    )
}
