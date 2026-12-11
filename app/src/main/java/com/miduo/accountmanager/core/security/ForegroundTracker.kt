package com.miduo.accountmanager.core.security

import android.app.Activity
import android.app.Application
import android.os.Bundle

/**
 * 轻量前后台判定：统计处于 STARTED 状态的 Activity 数量。
 * 不引入 lifecycle-process 依赖，保持包体。
 */
object ForegroundTracker {

    @Volatile
    var backgroundAt: Long = 0L
        private set

    @Volatile
    var isForeground: Boolean = false
        private set

    private var startedCount = 0

    fun init(app: Application, onBackground: (() -> Unit)? = null) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                if (startedCount == 0) {
                    isForeground = true
                }
                startedCount++
            }

            override fun onActivityStopped(activity: Activity) {
                startedCount--
                if (startedCount <= 0) {
                    startedCount = 0
                    isForeground = false
                    backgroundAt = System.currentTimeMillis()
                    onBackground?.invoke()
                }
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    fun millisSinceBackground(): Long =
        if (backgroundAt == 0L) 0L else System.currentTimeMillis() - backgroundAt

    fun resetBackground() {
        backgroundAt = 0L
    }
}
