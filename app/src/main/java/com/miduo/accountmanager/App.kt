package com.miduo.accountmanager

import android.app.Application
import com.miduo.accountmanager.core.container.ContainerRuntime
import com.miduo.accountmanager.core.container.ContainerSlot
import com.miduo.accountmanager.core.security.ForegroundTracker
import com.miduo.accountmanager.data.db.AppDatabase
import com.miduo.accountmanager.di.AppContainer

class App : Application() {

    private var _container: AppContainer? = null

    val isMainProcess: Boolean
        get() = ContainerSlot.fromProcessName(processName()) == null

    override fun onCreate() {
        super.onCreate()
        AppDatabase.get(this)

        val slot = ContainerSlot.fromProcessName(processName())
        if (slot != null) {
            // 容器进程：必须在创建任何 WebView 之前设置数据目录后缀
            ContainerRuntime.init(slot)
        } else {
            val container = AppContainer(this)
            _container = container
            ForegroundTracker.init(this) {
                container.securePrefs.lastBackgroundAt = System.currentTimeMillis()
            }
        }
    }

    fun requireContainer(): AppContainer =
        _container ?: error("AppContainer 只在主进程可用")

    private fun processName(): String? = runCatching {
        Application.getProcessName()
    }.getOrNull()
}
