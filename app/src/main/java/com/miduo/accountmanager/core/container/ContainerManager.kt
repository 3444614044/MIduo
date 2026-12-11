package com.miduo.accountmanager.core.container

import android.app.Activity
import android.content.Context
import android.content.Intent

/**
 * 主进程侧的容器管理器：负责路由到正确的容器进程，以及跨进程清除容器数据。
 * 真正的 WebView 实例由容器进程的 ContainerRuntime 持有。
 */
class ContainerManager(private val context: Context) {

    fun activityClass(slot: ContainerSlot): Class<out Activity> = when (slot) {
        ContainerSlot.C0 -> ContainerHostActivity0::class.java
        ContainerSlot.C1 -> ContainerHostActivity1::class.java
        ContainerSlot.C2 -> ContainerHostActivity2::class.java
        ContainerSlot.C3 -> ContainerHostActivity3::class.java
        ContainerSlot.C4 -> ContainerHostActivity4::class.java
        ContainerSlot.C5 -> ContainerHostActivity5::class.java
        ContainerSlot.C6 -> ContainerHostActivity6::class.java
        ContainerSlot.C7 -> ContainerHostActivity7::class.java
        ContainerSlot.C8 -> ContainerHostActivity8::class.java
        ContainerSlot.C9 -> ContainerHostActivity9::class.java
        ContainerSlot.C10 -> ContainerHostActivity10::class.java
        ContainerSlot.C11 -> ContainerHostActivity11::class.java
        ContainerSlot.C12 -> ContainerHostActivity12::class.java
        ContainerSlot.C13 -> ContainerHostActivity13::class.java
        ContainerSlot.C14 -> ContainerHostActivity14::class.java
        ContainerSlot.C15 -> ContainerHostActivity15::class.java
        ContainerSlot.C16 -> ContainerHostActivity16::class.java
        ContainerSlot.C17 -> ContainerHostActivity17::class.java
        ContainerSlot.C18 -> ContainerHostActivity18::class.java
        ContainerSlot.C19 -> ContainerHostActivity19::class.java
    }

    private fun receiverClass(slot: ContainerSlot): Class<*> = when (slot) {
        ContainerSlot.C0 -> ContainerPurgeReceiver0::class.java
        ContainerSlot.C1 -> ContainerPurgeReceiver1::class.java
        ContainerSlot.C2 -> ContainerPurgeReceiver2::class.java
        ContainerSlot.C3 -> ContainerPurgeReceiver3::class.java
        ContainerSlot.C4 -> ContainerPurgeReceiver4::class.java
        ContainerSlot.C5 -> ContainerPurgeReceiver5::class.java
        ContainerSlot.C6 -> ContainerPurgeReceiver6::class.java
        ContainerSlot.C7 -> ContainerPurgeReceiver7::class.java
        ContainerSlot.C8 -> ContainerPurgeReceiver8::class.java
        ContainerSlot.C9 -> ContainerPurgeReceiver9::class.java
        ContainerSlot.C10 -> ContainerPurgeReceiver10::class.java
        ContainerSlot.C11 -> ContainerPurgeReceiver11::class.java
        ContainerSlot.C12 -> ContainerPurgeReceiver12::class.java
        ContainerSlot.C13 -> ContainerPurgeReceiver13::class.java
        ContainerSlot.C14 -> ContainerPurgeReceiver14::class.java
        ContainerSlot.C15 -> ContainerPurgeReceiver15::class.java
        ContainerSlot.C16 -> ContainerPurgeReceiver16::class.java
        ContainerSlot.C17 -> ContainerPurgeReceiver17::class.java
        ContainerSlot.C18 -> ContainerPurgeReceiver18::class.java
        ContainerSlot.C19 -> ContainerPurgeReceiver19::class.java
    }

    /** 生成打开指定账号容器的 Intent（目标 Activity 在 :cN 进程） */
    fun intentFor(containerDir: String, accountId: String): Intent? {
        val slot = ContainerSlot.fromContainerDir(containerDir) ?: return null
        return Intent(context, activityClass(slot))
            .putExtra(EXTRA_ACCOUNT_ID, accountId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** 清除某个槽位的全部容器数据：先让进程清 Cookie 并自杀，再删目录 */
    fun purge(containerDir: String) {
        val slot = ContainerSlot.fromContainerDir(containerDir) ?: return
        runCatching {
            context.sendBroadcast(
                Intent(ACTION_PURGE).setClass(context, receiverClass(slot))
            )
        }
        CookieIsolator.deleteDataDirs(context, slot)
    }

    fun purgeAll() {
        ContainerSlot.values().forEach { purge(it.suffix) }
    }

    companion object {
        const val EXTRA_ACCOUNT_ID = "extra_account_id"
        const val ACTION_PURGE = "com.miduo.accountmanager.action.PURGE"
    }
}
