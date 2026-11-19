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
) {
    companion object {
        fun from(j: JSONObject) = SkillDetail(
            skill = Skill.from(j),
            contentMd = j.s("contentMd"),
            rejectReason = j.sOrNull("rejectReason"),
            takedownReason = j.sOrNull("takedownReason"),
            authorId = j.sOrNull("authorId") ?: User.from(j.obj("author")).id,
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

data class Paged<T>(val items: List<T>, val total: Int, val page: Int, val hasMore: Boolean)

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
