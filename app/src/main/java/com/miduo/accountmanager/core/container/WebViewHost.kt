package com.miduo.accountmanager.core.container

/** WebView 与宿主 UI（Activity）之间的回调通道，避免 Activity 直接持有 WebView 配置细节 */
interface WebViewHost {
    fun onProgressChanged(progress: Int)
    fun onPageStarted(url: String)
    fun onPageFinished(url: String)
    fun onTitleReceived(title: String?)
    /** 非白名单域或第三方 scheme，交由系统浏览器；返回 true 表示已外部化处理 */
    fun handleExternally(url: String): Boolean
    /** 页面要求新窗口（target=_blank）时的兜底处理 */
    fun onCreateWindow(url: String)
}
