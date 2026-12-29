package com.skillhub.app.net

import android.content.Intent
import android.net.Uri
import com.skillhub.app.BuildConfig
import com.skillhub.app.store.Session
import com.skillhub.app.ui.BaseActivity
import com.skillhub.app.ui.Dlg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * 版本更新检查。
 *
 * 服务端只放一个静态文件：`GET {baseUrl}/download/version.json`
 * （由 `deploy/publish-release.ps1` 在发版时生成），客户端比较 versionCode：
 * - 启动时静默检查一次（6 小时内不重复，用户跳过过的版本不再打扰）；
 * - 设置页「检查更新」手动检查，总是给反馈。
 *
 * 下载先走浏览器（不申请存储/安装权限）；version.json 里的 sha256 / size
 * 供后续升级成应用内下载校验时使用。
 */
data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val url: String,
    val size: Long,
    val sha256: String,
    val notes: String,
)

object UpdateChecker {

    private const val MANIFEST_PATH = "/download/version.json"
    private const val CHECK_INTERVAL_MS = 6 * 3600_000L

    suspend fun fetch(): UpdateInfo? = withContext(Dispatchers.IO) {
        val base = Session.baseUrl.trimEnd('/')
        val conn = (URL(base + MANIFEST_PATH).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (conn.responseCode !in 200..299) return@withContext null
            val j = JSONObject(conn.inputStream.bufferedReader().readText())
            val code = j.optInt("versionCode", 0)
            if (code <= 0) return@withContext null
            UpdateInfo(
                versionCode = code,
                versionName = j.optString("versionName", "").ifBlank { "新版本" },
                url = j.optString("url", ""),
                size = j.optLong("size", 0L),
                sha256 = j.optString("sha256", ""),
                notes = j.optString("notes", ""),
            )
        } catch (e: Throwable) {
            null
        } finally {
            conn.disconnect()
        }
    }

    fun hasUpdate(info: UpdateInfo?): Boolean = info != null && info.versionCode > BuildConfig.VERSION_CODE

    /** 启动时的静默检查：任何失败都不打扰用户 */
    suspend fun silentCheck(activity: BaseActivity) {
        if (System.currentTimeMillis() - Session.lastUpdateCheckAt() < CHECK_INTERVAL_MS) return
        val info = fetch() ?: return
        Session.markUpdateChecked()
        if (!hasUpdate(info)) return
        if (info.versionCode == Session.skippedUpdateVersion()) return
        if (activity.isFinishing || activity.isDestroyed) return
        prompt(activity, info, manual = false)
    }

    /** 设置页手动检查：无论结果都给提示 */
    suspend fun manualCheck(activity: BaseActivity) {
        val info = fetch()
        Session.markUpdateChecked()
        if (info == null) {
            activity.toast("检查失败，稍后再试")
            return
        }
        if (!hasUpdate(info)) {
            activity.toast("已是最新版本 v${BuildConfig.VERSION_NAME}")
            return
        }
        prompt(activity, info, manual = true)
    }

    private fun prompt(activity: BaseActivity, info: UpdateInfo, manual: Boolean) {
        val notes = info.notes.ifBlank { "建议更新到最新版本。" }
        val sizeText = if (info.size > 0) " · ${fmtSize(info.size)}" else ""
        Dlg.builder(activity)
            .setTitle("发现新版本 v${info.versionName}")
            .setMessage("当前 v${BuildConfig.VERSION_NAME} → 最新 v${info.versionName}$sizeText\n\n$notes")
            .setNegativeButton(if (manual) "取消" else "以后再说") { _, _ ->
                if (!manual) Session.skipUpdateVersion(info.versionCode)
            }
            .setPositiveButton("去下载") { _, _ ->
                if (info.url.isBlank()) {
                    activity.toast("下载地址缺失")
                } else {
                    runCatching {
                        activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.url)))
                    }.onFailure {
                        activity.toast("没有可用的浏览器，请手动访问 ${info.url}")
                    }
                }
            }
            .show()
    }

    private fun fmtSize(bytes: Long): String =
        if (bytes >= 1024L * 1024L) {
            String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)
        } else {
            "${bytes / 1024} KB"
        }
}
