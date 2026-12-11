package com.miduo.accountmanager.ui.browser

import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.webkit.WebView
import com.miduo.accountmanager.databinding.ActivityContainerBinding

/** 容器页底部工具栏的绑定与状态同步 */
class BrowserToolbar(
    private val binding: ActivityContainerBinding,
    private val onAction: (Action) -> Unit
) {

    enum class Action { BACK, FORWARD, REFRESH, HOME }

    init {
        binding.btnBack.setOnClickListener { onAction(Action.BACK) }
        binding.btnForward.setOnClickListener { onAction(Action.FORWARD) }
        binding.btnRefresh.setOnClickListener { onAction(Action.REFRESH) }
        binding.btnHome.setOnClickListener { onAction(Action.HOME) }
    }

    fun update(webView: WebView?) {
        binding.btnBack.isEnabled = webView?.canGoBack() == true
        binding.btnForward.isEnabled = webView?.canGoForward() == true
        binding.btnBack.alpha = if (binding.btnBack.isEnabled) 1f else 0.3f
        binding.btnForward.alpha = if (binding.btnForward.isEnabled) 1f else 0.3f
    }

    companion object {
        fun colorDot(color: Int): Drawable =
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                setSize(24, 24)
            }
    }
}
