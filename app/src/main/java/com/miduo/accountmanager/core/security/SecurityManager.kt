package com.miduo.accountmanager.core.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.miduo.accountmanager.R
import com.miduo.accountmanager.data.prefs.SecurePrefs

class SecurityManager(
    private val context: Context,
    private val prefs: SecurePrefs
) {

    fun isLockEnabled(): Boolean = prefs.lockEnabled

    /**
     * 是否需要锁定：开启应用锁，且退后台时长超过设定阈值。
     */
    fun shouldLock(): Boolean {
        if (!prefs.lockEnabled) return false
        if (prefs.locked) return true
        val last = prefs.lastBackgroundAt
        if (last <= 0L) return false
        val timeoutMs = prefs.lockTimeoutMinutes.coerceAtLeast(0) * 60_000L
        return System.currentTimeMillis() - last >= timeoutMs
    }

    fun markLocked() {
        prefs.locked = true
    }

    fun markUnlocked() {
        prefs.locked = false
        prefs.lastBackgroundAt = 0L
        ForegroundTracker.resetBackground()
    }

    /** 记录「已退后台」，主进程与容器进程都会调用 */
    fun markBackground() {
        prefs.lastBackgroundAt = System.currentTimeMillis()
    }

    /** 记录「已回到前台」 */
    fun markForeground() {
        prefs.lastBackgroundAt = 0L
        ForegroundTracker.resetBackground()
    }

    fun canAuthenticate(): Boolean {
        val manager = BiometricManager.from(context)
        return manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    fun authenticate(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onFailed: () -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        if (!canAuthenticate()) {
            onUnavailable(context.getString(R.string.msg_lock_unavailable))
            return
        }
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(context.getString(R.string.lock_action_unlock))
            .setSubtitle(context.getString(R.string.lock_desc))
            .setNegativeButtonText(context.getString(R.string.action_cancel))
            .build()

        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(context),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationFailed() {
                    onFailed()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onFailed()
                }
            }
        )
        prompt.authenticate(promptInfo)
    }
}
