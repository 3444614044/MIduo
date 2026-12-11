package com.miduo.accountmanager.domain.usecase

import com.miduo.accountmanager.data.repository.AccountRepository
import com.miduo.accountmanager.domain.model.Account
import kotlinx.coroutines.flow.Flow

class GetAccountsUseCase(private val repository: AccountRepository) {
    operator fun invoke(): Flow<List<Account>> = repository.observeAll()
    suspend fun snapshot(): List<Account> = repository.snapshot()
}
