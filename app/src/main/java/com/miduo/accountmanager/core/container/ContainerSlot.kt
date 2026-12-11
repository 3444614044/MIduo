package com.miduo.accountmanager.core.container

/**
 * 容器槽位：与进程一一对应。
 *
 * WebView.setDataDirectorySuffix() 在单进程内只能调用一次，重复调用会抛 IllegalStateException。
 * 因此隔离粒度必须是「进程」而不是「WebView 实例」：
 *   slot C0..C{N-1}  ->  进程 :c0..:c{N-1}  ->  数据目录后缀 c0..c{N-1}
 * 每个进程在 Application.onCreate 中设置一次后缀，该进程内所有 WebView 共享同一份 Cookie/缓存，
 * 不同进程之间则由 app_webview_cN 目录实现物理隔离。
 *
 * 槽位是「同时能保持登录态的容量」，不是账号上限：
 * 账号数量本身没有限制，槽位不够时由 SlotAllocator 按 LRU 回收最久未用的槽位，
 * 被回收的账号下次打开会重新分配槽位并需要重新登录。
 */
enum class ContainerSlot(val index: Int, val suffix: String) {
    C0(0, "c0"),
    C1(1, "c1"),
    C2(2, "c2"),
    C3(3, "c3"),
    C4(4, "c4"),
    C5(5, "c5"),
    C6(6, "c6"),
    C7(7, "c7"),
    C8(8, "c8"),
    C9(9, "c9"),
    C10(10, "c10"),
    C11(11, "c11"),
    C12(12, "c12"),
    C13(13, "c13"),
    C14(14, "c14"),
    C15(15, "c15"),
    C16(16, "c16"),
    C17(17, "c17"),
    C18(18, "c18"),
    C19(19, "c19");

    val processNameSuffix: String get() = ":$suffix"

    companion object {
        /** 槽位池大小（编译期上限，受 Manifest 静态声明约束） */
        const val MAX_SLOTS = 20

        fun of(index: Int): ContainerSlot = values()[index.coerceIn(0, MAX_SLOTS - 1)]

        /** 从完整进程名（com.miduo.accountmanager:c2）解析槽位，主进程返回 null */
        fun fromProcessName(processName: String?): ContainerSlot? {
            if (processName == null || !processName.contains(':')) return null
            val suffix = processName.substringAfterLast(':')
            return values().firstOrNull { it.suffix == suffix }
        }

        fun fromContainerDir(dir: String?): ContainerSlot? =
            values().firstOrNull { it.suffix == dir }
    }
}
