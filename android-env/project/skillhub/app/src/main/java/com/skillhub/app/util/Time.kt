package com.skillhub.app.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object Time {

    private val UTC = TimeZone.getTimeZone("UTC")
    private val UTC_FMT = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
        timeZone = UTC
    }
    private val UTC_FMT2 = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = UTC
    }
    private val OFF_FMT = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US)
    private val OFF_FMT2 = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US)

    fun parse(iso: String?): Date? {
        if (iso.isNullOrBlank()) return null
        val s = iso.trim()
        return runCatching {
            when {
                s.endsWith("Z") && s.contains('.') -> UTC_FMT.parse(s)
                s.endsWith("Z") -> UTC_FMT2.parse(s)
                Regex("[+-]\\d\\d:\\d\\d$").containsMatchIn(s) && s.contains('.') -> OFF_FMT.parse(s)
                Regex("[+-]\\d\\d:\\d\\d$").containsMatchIn(s) -> OFF_FMT2.parse(s)
                else -> UTC_FMT.parse(s)
            }
        }.getOrNull()
    }

    private fun now() = System.currentTimeMillis()

    /** 相对时间：刚刚 / 3 分钟前 / 2 小时前 / 昨天 / 11/13 / 2025/11/13 */
    fun rel(iso: String?): String {
        val d = parse(iso) ?: return ""
        val diff = now() - d.time
        val min = diff / 60000L
        return when {
            min < 1 -> "刚刚"
            min < 60 -> "${min} 分钟前"
            min < 60 * 24 -> "${min / 60} 小时前"
            min < 60 * 24 * 2 -> "昨天"
            min < 60 * 24 * 30 -> {
                val f = SimpleDateFormat("MM/dd", Locale.getDefault())
                f.format(d)
            }
            else -> {
                val f = SimpleDateFormat("yyyy/MM/dd", Locale.getDefault())
                f.format(d)
            }
        }
    }

    fun isRecent(iso: String?, hours: Int = 24): Boolean {
        val d = parse(iso) ?: return false
        return now() - d.time < hours * 3600_000L
    }

    fun date(iso: String?): String {
        val d = parse(iso) ?: return ""
        return SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(d)
    }
}
