package com.miduo.accountmanager.ui.accountlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.miduo.accountmanager.domain.model.Account
import com.miduo.accountmanager.domain.usecase.DeleteAccountUseCase
import com.miduo.accountmanager.domain.usecase.GetAccountsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AccountListViewModel(
    private val getAccounts: GetAccountsUseCase,
    private val deleteAccount: DeleteAccountUseCase
) : ViewModel() {

    sealed interface UiState {
        object Loading : UiState
        data class Content(val accounts: List<Account>) : UiState
    }

    private val _state = MutableStateFlow<UiState>(UiState.Loading)
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            getAccounts().collect { list ->
                _state.value = UiState.Content(list)
            }
        }
    }

    fun delete(account: Account) {
        viewModelScope.launch { deleteAccount(account) }
    }

    companion object {
        fun factory(
            getAccounts: GetAccountsUseCase,
            deleteAccount: DeleteAccountUseCase
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
                AccountListViewModel(getAccounts, deleteAccount) as T
        }
    }
}
