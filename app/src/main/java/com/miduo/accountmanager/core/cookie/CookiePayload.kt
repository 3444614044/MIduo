package com.miduo.accountmanager.core.cookie

/**
 * 一个账号的 Cookie 三元组，对应接口要求的三个必填字段。
 *
 * 导出行格式（顺序不限、值可加引号，服务端两种写法都认）：
 *   xiaomichatbot_serviceToken="xxx"; userId=123456; xiaomichatbot_ph="yyy=="
 */
data class CookiePayload(
    val serviceToken: String,
    val userId: String,
    val ph: String
) {
    val isValid: Boolean
        get() = serviceToken.isNotBlank() && userId.isNotBlank() && ph.isNotBlank()

    /** 序列化为服务端要求的一行；缺任一字段返回 null，避免上传半截数据 */
    fun toLine(): String? {
        if (!isValid) return null
        return """xiaomichatbot_ph="$ph"; xiaomichatbot_serviceToken="$serviceToken"; userId=$userId"""
    }

    /** 打码后的摘要，仅用于界面展示与排查，不落盘明文 */
    fun masked(): String =
        """userId=$userId; serviceToken=${serviceToken.take(6)}…(${serviceToken.length}字符); ph=${ph.take(4)}…(${ph.length}字符)"""

    companion object {
        /** 批量模式（accounts 数组）下的字段名 */
        const val KEY_SERVICE_TOKEN = "xiaomichatbot_serviceToken"
        const val KEY_USER_ID = "userId"
        const val KEY_PH = "xiaomichatbot_ph"
    }
}
