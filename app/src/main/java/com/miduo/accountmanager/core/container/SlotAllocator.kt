package com.miduo.accountmanager.core.container

import com.miduo.accountmanager.data.repository.AccountRepository
import com.miduo.accountmanager.domain.model.Account

/**
 * 槽位分配器：账号数量无上限的关键。
 *
 * 背景：Android 的 Activity / 进程必须在 Manifest 静态声明，无法运行时创建，
 * 所以「槽位池」一定有编译期上限（ContainerSlot.MAX_SLOTS）。
 * 但账号数量可以不受限——做法是**延迟分配 + LRU 回收**：
 *
 *   1. 添加账号时不占槽位（containerDir 留空），因此添加永远不会被拒绝
 *   2. 首次打开账号时才分配槽位
 *   3. 槽位占满时，回收最久未使用的那个，清空它的数据并解绑
 *      —— 被回收的账号下次打开会重新拿到槽位，但需要重新登录
 *
 * 也就是说：账号想加多少加多少，槽位只决定「同时能保持登录态」的个数。
 */
class SlotAllocator(
    private val repository: AccountRepository,
    private val containerManager: ContainerManager
) {

    sealed class Outcome {
        /** 拿到槽位，且未影响其他账号 */
        data class Ready(val slot: ContainerSlot) : Outcome()

        /** 拿到槽位，但回收了另一个账号，该账号需重新登录 */
        data class Recycled(val slot: ContainerSlot, val victimRemark: String) : Outcome()

        data class Failure(val reason: String) : Outcome()
    }

    suspend fun allocateFor(accountId: String): Outcome {
        val accounts = repository.snapshot()
        val mine = accounts.firstOrNull { it.id == accountId }
            ?: return Outcome.Failure("账号不存在")

        // 已绑定过槽位：直接复用
        ContainerSlot.fromContainerDir(mine.containerDir)?.let { existing ->
            repository.save(mine.copy(lastUsedAt = System.currentTimeMillis()))
            return Outcome.Ready(existing)
        }

        val used = accounts
            .mapNotNull { ContainerSlot.fromContainerDir(it.containerDir) }
            .toSet()

        // 有空闲槽位：直接占
        val free = ContainerSlot.values().firstOrNull { it !in used }
        if (free != null) {
            bind(mine, free)
            return Outcome.Ready(free)
        }

        // 槽位占满：回收最久未用的那个
        val victim = accounts
            .filter { it.id != mine.id }
            .filter { ContainerSlot.fromContainerDir(it.containerDir) != null }
            .minByOrNull { it.lastUsedAt }
            ?: return Outcome.Failure("没有可用槽位")

        val slot = ContainerSlot.fromContainerDir(victim.containerDir)
            ?: return Outcome.Failure("槽位解析失败")

        // 先让容器进程清 Cookie 并自杀，再删数据目录（顺序不能反，否则会被复活写回）
        containerManager.purge(slot.suffix)
        repository.save(
            victim.copy(
                containerDir = "",
                loggedIn = false,
                cookieReady = false,
                cookieLine = "",
                displayName = null,
                avatarUrl = null
            )
        )

        bind(mine, slot)
        return Outcome.Recycled(slot, victim.remark)
    }

    /** 主动释放某个账号占用的槽位（删除账号时用） */
    suspend fun release(account: Account) {
        val slot = ContainerSlot.fromContainerDir(account.containerDir) ?: return
        containerManager.purge(slot.suffix)
        repository.save(account.copy(
            containerDir = "",
            loggedIn = false,
            cookieReady = false,
            cookieLine = ""
        ))
    }

    /** 已被占用的槽位数 */
    suspend fun usedCount(): Int = repository.snapshot()
        .mapNotNull { ContainerSlot.fromContainerDir(it.containerDir) }
        .distinct()
        .size

    private suspend fun bind(account: Account, slot: ContainerSlot) {
        repository.save(
            account.copy(
                containerDir = slot.suffix,
                lastUsedAt = System.currentTimeMillis()
            )
        )
    }
}
