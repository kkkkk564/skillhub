package com.skillhub.app.net

import org.json.JSONArray
import org.json.JSONObject

fun JSONObject.s(k: String): String = if (isNull(k)) "" else optString(k, "")
fun JSONObject.sOrNull(k: String): String? = if (isNull(k) || !has(k)) null else optString(k, "")
fun JSONObject.i(k: String): Int = if (isNull(k)) 0 else optInt(k, 0)
fun JSONObject.b(k: String): Boolean = optBoolean(k, false)
fun JSONObject.obj(k: String): JSONObject? = if (isNull(k) || !has(k)) null else optJSONObject(k)
fun JSONObject.arr(k: String): JSONArray = if (isNull(k) || !has(k)) JSONArray() else optJSONArray(k) ?: JSONArray()

fun JSONArray.strings(): List<String> {
    val out = ArrayList<String>(length())
    for (i in 0 until length()) out.add(optString(i, ""))
    return out
}

fun JSONArray.objs(): List<JSONObject> {
    val out = ArrayList<JSONObject>(length())
    for (i in 0 until length()) optJSONObject(i)?.let { out.add(it) }
    return out
}

data class User(
    val id: String = "",
    val nickname: String = "",
    val avatarColor: String = "#5B8DEF",
    val avatarUrl: String? = null,
) {
    companion object {
        fun from(j: JSONObject?) = User(
            id = j?.s("id") ?: "",
            nickname = j?.s("nickname") ?: "",
            avatarColor = j?.s("avatarColor") ?: "#5B8DEF",
            avatarUrl = j?.sOrNull("avatarUrl"),
        )
    }
}

data class Me(
    val id: String = "",
    val nickname: String = "",
    val avatarColor: String = "#5B8DEF",
    val email: String = "",
    val role: String = "user",
    val status: String = "active",
    val hasPassword: Boolean = false,
    val createdAt: String = "",
    val nicknameUpdatedAt: String? = null,
    val canRenameAt: String? = null,
    val avatarUrl: String? = null,
    val contactable: Boolean = true,
) {
    val isAdmin get() = role == "admin"

    companion object {
        fun from(j: JSONObject) = Me(
            id = j.s("id"),
            nickname = j.s("nickname"),
            avatarColor = j.s("avatarColor"),
            email = j.s("email"),
            role = j.s("role").ifEmpty { "user" },
            status = j.s("status").ifEmpty { "active" },
            hasPassword = j.b("hasPassword"),
            createdAt = j.s("createdAt"),
            nicknameUpdatedAt = j.sOrNull("nicknameUpdatedAt"),
            canRenameAt = j.sOrNull("canRenameAt"),
            avatarUrl = j.sOrNull("avatarUrl"),
            contactable = if (j.has("contactable")) j.b("contactable") else true,
        )
    }
}

data class Skill(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val version: String = "1.0.0",
    val status: String = "published",
    val author: User = User(),
    val useCount: Int = 0,
    val createdAt: String = "",
    val updatedAt: String = "",
    val favorited: Boolean = false,
    val reportCount: Int? = null,
) {
    companion object {
        fun from(j: JSONObject) = Skill(
            id = j.s("id"),
            name = j.s("name"),
            description = j.s("description"),
            version = j.s("version").ifEmpty { "1.0.0" },
            status = j.s("status").ifEmpty { "published" },
            author = User.from(j.obj("author")),
            useCount = j.i("useCount"),
            createdAt = j.s("createdAt"),
            updatedAt = j.s("updatedAt"),
            favorited = j.b("favorited"),
            reportCount = if (j.isNull("reportCount")) null else j.optInt("reportCount"),
        )
    }
}

data class SkillDetail(
    val skill: Skill = Skill(),
    val contentMd: String = "",
    val rejectReason: String? = null,
    val takedownReason: String? = null,
    val authorId: String = "",
    val authorContactable: Boolean = false,
) {
    companion object {
        fun from(j: JSONObject) = SkillDetail(
            skill = Skill.from(j),
            contentMd = j.s("contentMd"),
            rejectReason = j.sOrNull("rejectReason"),
            takedownReason = j.sOrNull("takedownReason"),
            authorId = j.sOrNull("authorId") ?: User.from(j.obj("author")).id,
            authorContactable = j.b("authorContactable"),
        )
    }
}

data class ReportGroup(
    val skillId: String = "",
    val skillName: String = "",
    val skillStatus: String = "",
    val authorNickname: String = "",
    val pendingCount: Int = 0,
    val reasons: List<String> = emptyList(),
    val latestAt: String = "",
) {
    companion object {
        fun from(j: JSONObject) = ReportGroup(
            skillId = j.s("skillId"),
            skillName = j.s("skillName"),
            skillStatus = j.s("skillStatus"),
            authorNickname = j.s("authorNickname"),
            pendingCount = j.i("pendingCount"),
            reasons = j.arr("reasons").strings(),
            latestAt = j.s("latestAt"),
        )
    }
}

data class ReportItem(
    val id: String = "",
    val skillId: String = "",
    val reason: String = "",
    val detail: String? = null,
    val status: String = "pending",
    val createdAt: String = "",
    val handledAt: String? = null,
    val reporter: User = User(),
    val skillName: String = "",
    val skillStatus: String = "",
    val authorNickname: String = "",
) {
    companion object {
        fun from(j: JSONObject) = ReportItem(
            id = j.s("id"),
            skillId = j.s("skillId"),
            reason = j.s("reason"),
            detail = j.sOrNull("detail"),
            status = j.s("status").ifEmpty { "pending" },
            createdAt = j.s("createdAt"),
            handledAt = j.sOrNull("handledAt"),
            reporter = User.from(j.obj("reporter")),
            skillName = j.s("skillName"),
            skillStatus = j.s("skillStatus"),
            authorNickname = j.s("authorNickname"),
        )
    }
}

/** 人员管理 / 举报作者风控用。列表接口没有 banThreshold/canBan，详情接口才有。 */
data class AdminUser(
    val id: String = "",
    val email: String = "",
    val nickname: String = "",
    val avatarColor: String = "#5B8DEF",
    val role: String = "user",
    val status: String = "active",
    val hasPassword: Boolean = false,
    val createdAt: String = "",
    val skillCount: Int = 0,
    val resolvedReportCount: Int = 0,
    val pendingReportCount: Int = 0,
    val banThreshold: Int = 3,
    val canBan: Boolean = false,
) {
    val isAdmin get() = role == "admin"
    val isBanned get() = status == "banned"

    companion object {
        fun from(j: JSONObject) = AdminUser(
            id = j.s("id"),
            email = j.s("email"),
            nickname = j.s("nickname"),
            avatarColor = j.s("avatarColor").ifEmpty { "#5B8DEF" },
            role = j.s("role").ifEmpty { "user" },
            status = j.s("status").ifEmpty { "active" },
            hasPassword = j.b("hasPassword"),
            createdAt = j.s("createdAt"),
            skillCount = j.i("skillCount"),
            resolvedReportCount = j.i("resolvedReportCount"),
            pendingReportCount = j.i("pendingReportCount"),
            banThreshold = j.i("banThreshold").let { if (it <= 0) 3 else it },
            canBan = j.b("canBan"),
        )
    }
}

data class Paged<T>(val items: List<T>, val total: Int, val page: Int, val hasMore: Boolean)

/** 发现页公告：所有人可读，只有管理员能发；imageUrl 为可选的配图地址。 */
data class Announcement(
    val id: String = "",
    val title: String = "",
    val content: String = "",
    val authorNickname: String = "",
    val createdAt: String = "",
    val imageUrl: String? = null,
) {
    companion object {
        fun from(j: JSONObject) = Announcement(
            id = j.s("id"),
            title = j.s("title"),
            content = j.s("content"),
            authorNickname = j.s("authorNickname"),
            createdAt = j.s("createdAt"),
            imageUrl = j.sOrNull("imageUrl"),
        )
    }
}

enum class Enums(val cn: String) {
    // 技能状态
    PENDING("待审核"), PUBLISHED("已上架"), TAKEN_DOWN("已下架"),
    REJECTED("未通过"), DELETED("已删除");

    companion object {
        fun status(cn: String): String = when (cn) {
            "pending" -> "待审核"
            "published" -> "已上架"
            "taken_down" -> "已下架"
            "rejected" -> "未通过"
            "deleted" -> "已删除"
            else -> cn
        }

        fun reason(cn: String): String = when (cn) {
            "illegal" -> "违法违规"
            "porn" -> "色情低俗"
            "violence" -> "暴力血腥"
            "fraud" -> "诈骗诱导"
            "copyright" -> "侵权盗用"
            "other" -> "其他"
            else -> cn
        }

        val REASONS = listOf("illegal", "porn", "violence", "fraud", "copyright", "other")
    }
}
