package com.miduo.accountmanager.data.repository

import com.miduo.accountmanager.data.db.AccountDao
import com.miduo.accountmanager.domain.model.Account
import kotlinx.coroutines.flow.Flow

class AccountRepository(private val dao: AccountDao) {

    fun observeAll(): Flow<List<Account>> = dao.observeAll()

    suspend fun snapshot(): List<Account> = dao.snapshot()

    suspend fun getById(id: String): Account? = dao.getById(id)

    suspend fun count(): Int = dao.count()

    suspend fun save(account: Account) = dao.insert(account)

    suspend fun deleteById(id: String) = dao.deleteById(id)

    suspend fun markLoggedIn(id: String, displayName: String?, avatarUrl: String?) {
        val account = dao.getById(id) ?: return
        dao.update(
            account.copy(
                loggedIn = true,
                displayName = displayName ?: account.displayName,
                avatarUrl = avatarUrl ?: account.avatarUrl,
                lastUsedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun markLoggedOut(id: String) {
        val account = dao.getById(id) ?: return
        dao.update(account.copy(loggedIn = false, displayName = null, avatarUrl = null))
    }

    suspend fun touch(id: String) {
        val account = dao.getById(id) ?: return
        dao.update(account.copy(lastUsedAt = System.currentTimeMillis()))
    }

    suspend fun resetAllLoginState() = dao.resetAllLoginState()
}
