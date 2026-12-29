package com.skillhub.app.store

import android.content.Context
import android.content.SharedPreferences
import com.skillhub.app.BuildConfig
import com.skillhub.app.net.Me
import com.skillhub.app.net.obj
import com.skillhub.app.net.s
import org.json.JSONObject

object Session {

    private const val FILE = "skillhub"
    private val DEFAULT_BASE = BuildConfig.DEFAULT_BASE_URL

    private lateinit var p: SharedPreferences

    var token: String? = null
        private set
    var me: Me? = null
        private set

    fun init(ctx: Context) {
        p = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        token = p.getString("token", null)
        me = p.getString("me", null)?.let {
            runCatching { Me.from(JSONObject(it)) }.getOrNull()
        }
    }

    fun ensureInit(ctx: Context) {
        if (!this::p.isInitialized) init(ctx)
    }

    val loggedIn: Boolean get() = !token.isNullOrEmpty()
    val isAdmin: Boolean get() = me?.isAdmin == true

    fun saveAuth(auth: JSONObject) {
        token = auth.s("token")
        val u = auth.obj("user")
        if (u != null) {
            me = Me.from(u)
            p.edit().putString("me", u.toString()).apply()
        }
        p.edit().putString("token", token).apply()
    }

    fun saveMe(m: Me) {
        me = m
        p.edit().putString("me", JSONObject().apply {
            put("id", m.id); put("nickname", m.nickname); put("avatarColor", m.avatarColor)
            put("email", m.email); put("role", m.role); put("status", m.status)
            put("hasPassword", m.hasPassword); put("createdAt", m.createdAt)
            put("avatarUrl", m.avatarUrl)
        }.toString()).apply()
    }

    fun clear() {
        token = null
        me = null
        p.edit().remove("token").remove("me").apply()
    }

    // ---- 首页刷新标记（发布/编辑/删除后回主页要重载列表） ----
    private var dirty = false
    fun markDirty() { dirty = true }
    fun consumeDirty(): Boolean { val d = dirty; dirty = false; return d }

    // ---- 发现页刷新标记（头像更新后回主页要重拉列表） ----
    private var feedDirty = false
    fun markFeedDirty() { feedDirty = true }
    fun consumeFeedDirty(): Boolean { val d = feedDirty; feedDirty = false; return d }

    // ---- 服务端地址 ----
    // 线上包只认构建时注入的地址，避免旧版本遗留在 SharedPreferences 里的覆盖值继续生效。
    var baseUrl: String
        get() = if (BuildConfig.DEBUG) {
            p.getString("base", DEFAULT_BASE) ?: DEFAULT_BASE
        } else {
            DEFAULT_BASE
        }
        set(v) {
            if (BuildConfig.DEBUG) p.edit().putString("base", v.trim().trimEnd('/')).apply()
        }

    // ---- 草稿 ----
    fun draft(skillId: String?): String? = p.getString("draft_" + (skillId ?: "new"), null)
    fun saveDraft(skillId: String?, text: String) {
        p.edit().putString("draft_" + (skillId ?: "new"), text).apply()
    }
    fun clearDraft(skillId: String?) {
        p.edit().remove("draft_" + (skillId ?: "new")).apply()
    }

    // ---- 搜索历史 ----
    fun history(): List<String> = p.getString("history", "")!!.split('\n').filter { it.isNotBlank() }

    fun pushHistory(q: String) {
        if (q.isBlank()) return
        val list = ArrayList(history())
        list.remove(q)
        list.add(0, q)
        p.edit().putString("history", list.take(10).joinToString("\n")).apply()
    }

    fun clearHistory() = p.edit().remove("history").apply()

    // ---- 公告已读（按账号隔离，游客用 guest 桶） ----
    private fun noticeKey(): String = "noticeSeen_" + (me?.id?.toString() ?: "guest")

    fun lastSeenNoticeId(): Long = p.getLong(noticeKey(), 0L)

    fun markNoticeSeen(id: Long) {
        if (id <= lastSeenNoticeId()) return
        p.edit().putLong(noticeKey(), id).apply()
    }

    // ---- 版本更新检查节流 ----
    fun lastUpdateCheckAt(): Long = p.getLong("updateCheckedAt", 0L)
    fun markUpdateChecked() = p.edit().putLong("updateCheckedAt", System.currentTimeMillis()).apply()

    /** 用户点过「以后再说」的版本，静默检查不再重复打扰 */
    fun skippedUpdateVersion(): Int = p.getInt("updateSkipped", 0)
    fun skipUpdateVersion(v: Int) = p.edit().putInt("updateSkipped", v).apply()
}
