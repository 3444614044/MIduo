package com.miduo.accountmanager.domain.usecase

import com.miduo.accountmanager.data.repository.AccountRepository
import com.miduo.accountmanager.domain.model.Account
import com.miduo.accountmanager.domain.model.StartPage
import java.util.UUID

/**
 * 添加账号。
 *
 * 这里**不分配容器槽位**（containerDir 留空），槽位推迟到首次打开账号时
 * 由 SlotAllocator 分配。因此账号数量没有上限，添加永远不会被拒绝。
 */
class AddAccountUseCase(private val repository: AccountRepository) {

    suspend operator fun invoke(
        remark: String,
        colorTag: Int,
        startPage: StartPage,
        customUrl: String?,
        userAgent: String? = null
    ): Account {
        val now = System.currentTimeMillis()
        val account = Account(
            id = UUID.randomUUID().toString(),
            remark = remark.ifBlank { "账号 ${repository.count() + 1}" },
            containerDir = "",
            startPage = startPage,
            customUrl = customUrl,
            userAgent = userAgent,
            colorTag = colorTag,
            sortOrder = repository.count(),
            createdAt = now,
            lastUsedAt = now
        )
        repository.save(account)
        return account
    }
}
