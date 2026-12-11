package com.miduo.accountmanager.di

import android.content.Context
import com.miduo.accountmanager.App
import com.miduo.accountmanager.core.container.ContainerManager
import com.miduo.accountmanager.core.container.SlotAllocator
import com.miduo.accountmanager.core.security.SecurityManager
import com.miduo.accountmanager.data.db.AccountDao
import com.miduo.accountmanager.data.db.AppDatabase
import com.miduo.accountmanager.data.api.AdminApiClient
import com.miduo.accountmanager.data.prefs.SecurePrefs
import com.miduo.accountmanager.data.repository.AccountRepository
import com.miduo.accountmanager.domain.usecase.AddAccountUseCase
import com.miduo.accountmanager.domain.usecase.DeleteAccountUseCase
import com.miduo.accountmanager.domain.usecase.GetAccountsUseCase
import com.miduo.accountmanager.domain.usecase.UpdateAccountUseCase
import com.miduo.accountmanager.domain.usecase.UploadAllCookiesUseCase

/**
 * 手动依赖注入容器（轻量项目不引入 Hilt，降低入门门槛）。
 * 只在主进程创建；容器进程直接使用 AppDatabase。
 */
class AppContainer(context: Context) {

    val securePrefs: SecurePrefs = SecurePrefs(context)

    val accountDao: AccountDao = AppDatabase.get(context).accountDao()

    val repository: AccountRepository = AccountRepository(accountDao)

    val containerManager: ContainerManager = ContainerManager(context)

    val slotAllocator: SlotAllocator = SlotAllocator(repository, containerManager)

    val securityManager: SecurityManager = SecurityManager(context, securePrefs)

    /** 主进程只用于「测试连接」：登录 + 查询账号列表 */
    val adminApi: AdminApiClient = AdminApiClient()

    val getAccounts: GetAccountsUseCase = GetAccountsUseCase(repository)
    val addAccount: AddAccountUseCase = AddAccountUseCase(repository)
    val deleteAccount: DeleteAccountUseCase = DeleteAccountUseCase(repository, containerManager)
    val updateAccount: UpdateAccountUseCase = UpdateAccountUseCase(repository)
    val uploadAllCookies: UploadAllCookiesUseCase = UploadAllCookiesUseCase(repository, securePrefs)
}

fun Context.appContainer(): AppContainer =
    (applicationContext as App).requireContainer()
