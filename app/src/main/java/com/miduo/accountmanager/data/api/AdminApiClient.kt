package com.miduo.accountmanager.data.api

import com.miduo.accountmanager.core.cookie.CookiePayload
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 管理端接口客户端。
 *
 * 流程（与调用方约定一致）：
 *   1) POST {base}/api/admin/login  body {"user":"admin","pass":"admin"}  -> {"token":"..."}
 *   2) POST {base}/api/admin/accounts  header "Authorization: Bearer <token>"
 *
 * 认证头同时发送 "Authorization: Bearer" 与 "X-Admin-Token"，
 * 服务端认其一即可，避免不同实现之间来回改。
 */
class AdminApiClient(
    private val client: OkHttpClient = defaultClient()
) {

    sealed class Result {
        data class Success(val message: String) : Result()
        data class Failure(val message: String, val unauthorized: Boolean = false) : Result()
    }

    /**
     * 登录拿 token。成功时 Result.Success.message 即 token。
     * 响应里 token / access_token / data.token 三种位置都兼容。
     */
    fun login(baseUrl: String, user: String, pass: String): Result {
        if (baseUrl.isBlank()) return Result.Failure("服务器地址为空")
        if (user.isBlank() || pass.isBlank()) return Result.Failure("管理员账号或密码为空")

        val body = JSONObject()
            .put("user", user)
            .put("pass", pass)
            .toString()

        val request = Request.Builder()
            .url(join(baseUrl, PATH_LOGIN))
            .post(body.toRequestBody(JSON_TYPE))
            .build()

        return runCatching {
            client.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.Failure(
                        "登录失败 HTTP ${response.code}：${clip(responseBody)}",
                        unauthorized = isUnauthorized(response.code)
                    )
                }
                val token = extractToken(responseBody)
                if (token.isNullOrBlank()) {
                    Result.Failure("登录响应中没有 token：${clip(responseBody)}")
                } else {
                    Result.Success(token)
                }
            }
        }.getOrElse { Result.Failure("登录请求异常：${it.message}") }
    }

    /** 查询已有账号列表，用于设置页「测试连接」 */
    fun fetchAccounts(baseUrl: String, token: String): Result {
        val request = Request.Builder()
            .url(join(baseUrl, PATH_ACCOUNTS))
            .get()
            .applyAuth(token)
            .build()

        return runCatching {
            client.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.Failure(
                        "查询失败 HTTP ${response.code}：${clip(responseBody)}",
                        unauthorized = isUnauthorized(response.code)
                    )
                }
                val count = countOf(responseBody)
                Result.Success(if (count >= 0) "连接正常，当前 $count 条账号" else "连接正常")
            }
        }.getOrElse { Result.Failure("查询请求异常：${it.message}") }
    }

    /**
     * 上传 Cookie 到代理的 POST /api/admin/accounts。
     *
     * body 固定为 {"cookie":"行1\n行2"}：代理端按换行切分，
     * 一行一个账号，一次请求即可导入全部账号（模式 B，多行批量）。
     */
    fun upload(
        baseUrl: String,
        token: String,
        payloads: List<CookiePayload>
    ): Result {
        if (payloads.isEmpty()) return Result.Failure("没有可上传的 Cookie")
        val body = buildUploadBody(payloads)
            ?: return Result.Failure("Cookie 字段不完整（serviceToken / userId / ph 缺一不可）")

        val request = Request.Builder()
            .url(join(baseUrl, PATH_ACCOUNTS))
            .post(body.toRequestBody(JSON_TYPE))
            .applyAuth(token)
            .build()

        return runCatching {
            client.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.Failure(
                        "上传失败 HTTP ${response.code}：${clip(responseBody)}",
                        unauthorized = isUnauthorized(response.code)
                    )
                }
                Result.Success(summarize(responseBody))
            }
        }.getOrElse { Result.Failure("上传请求异常：${it.message}") }
    }

    private fun buildUploadBody(payloads: List<CookiePayload>): String? {
        val lines = payloads.mapNotNull { it.toLine() }
        if (lines.isEmpty()) return null
        return JSONObject().put(FIELD_COOKIE, lines.joinToString("\n")).toString()
    }

    private fun Request.Builder.applyAuth(token: String): Request.Builder {
        if (token.isBlank()) return this
        return header("Authorization", "Bearer $token")
            .header("X-Admin-Token", token)
    }

    private fun extractToken(body: String): String? {
        if (body.isBlank()) return null
        return runCatching {
            val obj = JSONObject(body)
            obj.optString("token").takeIf { it.isNotBlank() }
                ?: obj.optString("access_token").takeIf { it.isNotBlank() }
                ?: obj.optJSONObject("data")?.optString("token")?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun countOf(body: String): Int = runCatching {
        val trimmed = body.trimStart()
        if (trimmed.startsWith("[")) return@runCatching JSONArray(body).length()
        val obj = JSONObject(body)
        when (val data = obj.opt("data")) {
            is JSONArray -> data.length()
            is JSONObject -> data.optJSONArray("list")?.length()
                ?: data.optJSONArray("accounts")?.length() ?: -1
            else -> obj.optJSONArray("accounts")?.length()
                ?: obj.optJSONArray("list")?.length() ?: -1
        }
    }.getOrDefault(-1)

    /**
     * 解析代理的真实响应：
     * {"ok":true,"added":[{"uid":"...","ok":true,"error":null}],"failed":[...]}
     * added[].ok 是代理逐个 test_account 的结果，false 表示 Cookie 已失效。
     */
    private fun summarize(body: String): String {
        if (body.isBlank()) return "上传成功"
        return runCatching {
            val obj = JSONObject(body)
            val added = obj.optJSONArray("added")
            val failed = obj.optJSONArray("failed")
            if (added == null && failed == null) {
                return@runCatching obj.optString("message").takeIf { it.isNotBlank() }
                    ?: obj.optString("msg").takeIf { it.isNotBlank() }
                    ?: "上传成功"
            }
            var valid = 0
            var invalid = 0
            val reasons = mutableListOf<String>()
            for (i in 0 until (added?.length() ?: 0)) {
                val item = added?.optJSONObject(i) ?: continue
                if (item.optBoolean("ok", false)) {
                    valid++
                } else {
                    invalid++
                    val err = item.optString("error")
                    if (err.isNotBlank()) {
                        reasons += "${item.optString("uid")}：${err.take(40)}"
                    }
                }
            }
            val parseFailed = failed?.length() ?: 0
            buildString {
                append(if (valid > 0) "上传完成" else "上传失败")
                append("：可用 $valid 个")
                if (invalid + parseFailed > 0) {
                    append("，失败 ${invalid + parseFailed} 个")
                }
                if (reasons.isNotEmpty()) {
                    append("（${reasons.take(2).joinToString("；")}）")
                }
            }
        }.getOrDefault("上传成功")
    }

    private fun isUnauthorized(code: Int) = code == 401 || code == 403

    private fun clip(text: String, max: Int = 200): String =
        if (text.length <= max) text else text.take(max) + "…"

    companion object {
        const val PATH_LOGIN = "/api/admin/login"
        const val PATH_ACCOUNTS = "/api/admin/accounts"
        const val FIELD_COOKIE = "cookie"
        const val DEFAULT_BASE_URL = "http://127.0.0.1:8081"

        private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()

        /**
         * 上传时代理会逐个 test_account（真实网络请求），账号多时耗时较长，
         * 读超时放到 120s，避免一次上传多个账号被客户端提前掐断。
         */
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()

        fun join(baseUrl: String, path: String): String {
            val base = baseUrl.trim().trimEnd('/')
            return if (path.startsWith("/")) base + path else "$base/$path"
        }
    }
}
