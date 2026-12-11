package com.miduo.accountmanager.domain.usecase

import com.miduo.accountmanager.core.container.ContainerManager
import com.miduo.accountmanager.data.repository.AccountRepository
import com.miduo.accountmanager.domain.model.Account

class DeleteAccountUseCase(
    private val repository: AccountRepository,
    private val containerManager: ContainerManager
) {
    /**
     * 删除账号：清 Room 记录 -> 通知对应容器进程清 Cookie 并自杀 -> 删除该槽位的 WebView 数据目录。
     * 顺序不能颠倒，否则容器进程复活时会把 Cookie 重新写回。
     */
    suspend operator fun invoke(account: Account) {
        repository.deleteById(account.id)
        // containerDir 为空说明该账号从未分配过槽位（添加后没打开过），无需清理
        if (account.containerDir.isNotBlank()) {
            containerManager.purge(account.containerDir)
        }
    }
}
