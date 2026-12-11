package com.miduo.accountmanager.core.container

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Process

/**
 * 容器进程内的清理接收器。
 * 主进程删除账号时通过显式广播唤醒对应进程：先清 Cookie（必须在容器内清，才作用于正确的数据目录），
 * 再删除数据目录，最后结束进程，确保下次进入是干净状态。
 */
open class ContainerPurgeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ContainerManager.ACTION_PURGE) return
        val slot = ContainerRuntime.slot
            ?: ContainerSlot.fromProcessName(currentProcessName(context))
            ?: return

        CookieIsolator.clearCookies()
        CookieIsolator.deleteDataDirs(context, slot)
        ContainerRuntime.destroyAll()

        // 结束本容器进程，释放 WebView 占用的内存
        Process.killProcess(Process.myPid())
    }

    private fun currentProcessName(context: Context): String? {
        val pid = Process.myPid()
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE)
                as? android.app.ActivityManager ?: return null
        return manager.runningAppProcesses
            ?.firstOrNull { it.pid == pid }
            ?.processName
    }
}

class ContainerPurgeReceiver0 : ContainerPurgeReceiver()
class ContainerPurgeReceiver1 : ContainerPurgeReceiver()
class ContainerPurgeReceiver2 : ContainerPurgeReceiver()
class ContainerPurgeReceiver3 : ContainerPurgeReceiver()
class ContainerPurgeReceiver4 : ContainerPurgeReceiver()
class ContainerPurgeReceiver5 : ContainerPurgeReceiver()
class ContainerPurgeReceiver6 : ContainerPurgeReceiver()
class ContainerPurgeReceiver7 : ContainerPurgeReceiver()
class ContainerPurgeReceiver8 : ContainerPurgeReceiver()
class ContainerPurgeReceiver9 : ContainerPurgeReceiver()
class ContainerPurgeReceiver10 : ContainerPurgeReceiver()
class ContainerPurgeReceiver11 : ContainerPurgeReceiver()
class ContainerPurgeReceiver12 : ContainerPurgeReceiver()
class ContainerPurgeReceiver13 : ContainerPurgeReceiver()
class ContainerPurgeReceiver14 : ContainerPurgeReceiver()
class ContainerPurgeReceiver15 : ContainerPurgeReceiver()
class ContainerPurgeReceiver16 : ContainerPurgeReceiver()
class ContainerPurgeReceiver17 : ContainerPurgeReceiver()
class ContainerPurgeReceiver18 : ContainerPurgeReceiver()
class ContainerPurgeReceiver19 : ContainerPurgeReceiver()
