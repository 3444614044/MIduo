package com.miduo.accountmanager.core.js

import android.webkit.WebView

/**
 * 页面净化：隐藏网页中的推广、下载引导与冗余模块。
 *
 * 说明：小米网页端会改版，选择器可能失效。这里做成「可配置选择器列表 + 静默失败」，
 * 失效时只影响观感，不影响功能。实际运营时按页面审查结果更新 SELECTORS 即可。
 */
object JsInjector {

    private val SELECTORS = listOf(
        ".download-app",
        ".download-app-bar",
        ".app-download",
        ".open-app",
        ".top-banner",
        ".ad-banner",
        ".float-ad",
        ".guide-download",
        "#j-top-banner",
        ".header-download"
    )

    fun buildCleanupJs(): String {
        val array = SELECTORS.joinToString(",") { "'$it'" }
        return """
            (function() {
              try {
                var sels = [$array];
                for (var i = 0; i < sels.length; i++) {
                  var nodes = document.querySelectorAll(sels[i]);
                  for (var j = 0; j < nodes.length; j++) {
                    nodes[j].style.display = 'none';
                  }
                }
              } catch (e) { }
            })();
        """.trimIndent()
    }

    /**
     * 必须在 onPageFinished 之后注入：onPageStarted 时 DOM 尚未构建，注入无效
     *（开发文档 4.3 写在 onPageStarted，这里已修正）。
     */
    fun injectCleanup(webView: WebView) {
        webView.evaluateJavascript(buildCleanupJs(), null)
    }
}
