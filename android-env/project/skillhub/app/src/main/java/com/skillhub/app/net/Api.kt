package com.skillhub.app.net

import com.skillhub.app.store.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class ApiException(
    val code: String,
    val http: Int,
    message: String,
    val details: JSONObject? = null,
) : Exception(message) {
    val isUnauthorized get() = http == 401 || code == "UNAUTHORIZED" || code == "TOKEN_EXPIRED"
    val isBanned get() = code == "ACCOUNT_BANNED"
}

object Api {

    const val PREFIX = "/api/v1"

    fun baseUrl(): String = Session.baseUrl

    private fun buildUrl(path: String, query: Map<String, String>): URL {
        val sb = StringBuilder(baseUrl()).append(PREFIX).append(path)
        val parts = query.entries.filter { it.value.isNotEmpty() }
            .joinToString("&") { "${it.key}=${URLEncoder.encode(it.value, "UTF-8")}" }
        if (parts.isNotEmpty()) sb.append('?').append(parts)
        return URL(sb.toString())
    }

    suspend fun get(path: String, query: Map<String, String> = emptyMap()): JSONObject =
        exec("GET", path, query, null)

    suspend fun post(path: String, body: JSONObject? = null): JSONObject =
        exec("POST", path, emptyMap(), body)

    suspend fun put(path: String, body: JSONObject? = null): JSONObject =
        exec("PUT", path, emptyMap(), body)

    suspend fun patch(path: String, body: JSONObject? = null): JSONObject =
        exec("PATCH", path, emptyMap(), body)

    suspend fun delete(path: String, body: JSONObject? = null): JSONObject =
        exec("DELETE", path, emptyMap(), body)

    /** 原始文本（GET /skills/{id}/raw） */
    suspend fun rawText(path: String): Pair<String, String> = withContext(Dispatchers.IO) {
        val url = buildUrl(path, emptyMap())
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 15000
            Session.token?.let { setRequestProperty("Authorization", "Bearer $it") }
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = (conn.errorStream?.bufferedReader()?.readText()) ?: ""
                throw parseError(code, err)
            }
            val disp = conn.getHeaderField("Content-Disposition") ?: ""
            val name = Regex("filename\\*=[^']*''([^;]+)").find(disp)?.groupValues?.get(1)
                ?: Regex("filename=\"?([^\";]+)\"?").find(disp)?.groupValues?.get(1)
                ?: "skill.md"
            conn.inputStream.bufferedReader().readText() to java.net.URLDecoder.decode(name, "UTF-8")
        } finally {
            conn.disconnect()
        }
    }

    /** 按完整 URL 读字节（头像等二进制资源）；非 2xx 抛 IOException，调用方自行回退。 */
    suspend fun bytesUrl(fullUrl: String): ByteArray = withContext(Dispatchers.IO) {
        val conn = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 15000
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP_$code")
            conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }

    suspend fun getArray(path: String, query: Map<String, String> = emptyMap()): JSONArray =
        withContext(Dispatchers.IO) {
            val text = execRaw("GET", path, query, null)
            if (text.isBlank()) JSONArray() else JSONArray(text)
        }

    private suspend fun exec(
        method: String,
        path: String,
        query: Map<String, String>,
        body: JSONObject?,
    ): JSONObject = withContext(Dispatchers.IO) {
        val text = execRaw(method, path, query, body)
        if (text.isBlank()) JSONObject() else JSONObject(text)
    }

    private fun execRaw(
        method: String,
        path: String,
        query: Map<String, String>,
        body: JSONObject?,
    ): String {
        val url = buildUrl(path, query)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
            Session.token?.let { setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val text = try {
                if (code in 200..299) conn.inputStream.bufferedReader().readText()
                else conn.errorStream?.bufferedReader()?.readText() ?: ""
            } catch (e: IOException) {
                ""
            }
            if (code !in 200..299) throw parseError(code, text)
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun parseError(http: Int, text: String): ApiException {
        return try {
            val err = JSONObject(text).optJSONObject("error")
            if (err != null) {
                ApiException(
                    err.optString("code", "ERROR"),
                    http,
                    err.optString("message", "请求失败"),
                    err.optJSONObject("details"),
                )
            } else {
                ApiException("HTTP_$http", http, "请求失败（$http）")
            }
        } catch (e: Exception) {
            ApiException("HTTP_$http", http, if (http == 401) "登录已过期，请重新登录" else "网络不太好，稍后再试")
        }
    }
}
