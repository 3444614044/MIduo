package com.miduo.accountmanager.domain.usecase

import com.miduo.accountmanager.data.repository.AccountRepository
import com.miduo.accountmanager.domain.model.Account

class UpdateAccountUseCase(private val repository: AccountRepository) {
    suspend operator fun invoke(account: Account) {
        repository.save(account.copy(lastUsedAt = System.currentTimeMillis()))
    }
}
