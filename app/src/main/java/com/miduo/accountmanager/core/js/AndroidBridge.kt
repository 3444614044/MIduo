package com.miduo.accountmanager.core.js

import android.webkit.JavascriptInterface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * JS -> Native 桥接。仅暴露无副作用的回调，不传递任何账号凭据。
 * 注入范围限定在白名单域内（见 UrlWhiteList），不向第三方页面开放。
 */
class AndroidBridge(
    private val scope: CoroutineScope,
    private val onLoginSuccess: () -> Unit
) {
    @JavascriptInterface
    fun onLoginSuccess() {
        scope.launch(Dispatchers.Main) { onLoginSuccess() }
    }

    @JavascriptInterface
    fun notify(message: String?) {
        // 预留：页面侧调试信息
    }

    companion object {
        const val NAME = "androidBridge"
    }
}
