package com.skillhub.app

import android.app.Dialog
import android.os.Bundle
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.lifecycle.lifecycleScope
import com.skillhub.app.net.AdminUser
import com.skillhub.app.net.Api
import com.skillhub.app.net.ApiException
import com.skillhub.app.net.arr
import com.skillhub.app.net.b
import com.skillhub.app.net.i
import com.skillhub.app.net.objs
import com.skillhub.app.net.s
import com.skillhub.app.store.Session
import com.skillhub.app.ui.BaseActivity
import com.skillhub.app.ui.C
import com.skillhub.app.ui.Dlg
import com.skillhub.app.ui.Ico
import com.skillhub.app.ui.LoadingOverlay
import com.skillhub.app.ui.avatar
import com.skillhub.app.ui.badge
import com.skillhub.app.ui.dp
import com.skillhub.app.ui.emptyView
import com.skillhub.app.ui.hrow
import com.skillhub.app.ui.lp
import com.skillhub.app.ui.pressable
import com.skillhub.app.ui.roundBg
import com.skillhub.app.ui.roundBtn
import com.skillhub.app.ui.tv
import com.skillhub.app.ui.vcol
import com.skillhub.app.util.Time
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 人员管理：全部注册用户、资料弹窗、封禁/解封。首版按注册时间倒序，不做搜索。 */
class UserManageActivity : BaseActivity() {

    private lateinit var list: LinearLayout
    private lateinit var subtitle: android.widget.TextView
    private val loading by lazy { LoadingOverlay(this) }
    private var loadJob: Job? = null
    private var loaded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this).apply { setBackgroundColor(C.bg) }
        val col = vcol().apply { setPadding(dp(20), dp(12), dp(20), 0) }

        val bar = hrow()
        bar.addView(roundBtn(Ico.BACK, 40, 18) { finish() })
        col.addView(bar, lp(-1, -2))

        col.addView(tv("人员管理", 30f, C.text, bold = true).apply {
            layoutParams = lp(-2, -2).also { it.topMargin = dp(14) }
        })
        subtitle = tv("正在加载…", 12.5f, C.text3).apply {
            layoutParams = lp(-1, -2).also { it.topMargin = dp(6) }
        }
        col.addView(subtitle)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
        }
        list = vcol().apply { setPadding(0, dp(14), 0, dp(40)) }
        scroll.addView(list, LinearLayout.LayoutParams(-1, -2))
        col.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        root.addView(col, FrameLayout.LayoutParams(-1, -1))
        root.addView(loading, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        load()
    }

    override fun onResume() {
        super.onResume()
        if (loaded && loadJob?.isActive != true) load(silent = true)
    }

    private fun load(silent: Boolean = false) {
        loadJob?.cancel()
        if (!silent) loading.show(true)
        loadJob = lifecycleScope.launch {
            try {
                val j = Api.get("/admin/users", mapOf("page" to "1", "pageSize" to "50"))
                val users = j.arr("items").objs().map { AdminUser.from(it) }
                val total = j.i("total")
                subtitle.text = "共 $total 位注册用户 · 按注册时间倒序"
                render(users)
                loaded = true
            } catch (e: Throwable) {
                if (!silent) onApiError(e)
            } finally {
                loading.show(false)
            }
        }
    }

    private fun render(users: List<AdminUser>) {
        list.removeAllViews()
        if (users.isEmpty()) {
            list.addView(emptyView(this, "还没有注册用户", "新的账号会出现在这里"))
            return
        }
        for ((index, u) in users.withIndex()) {
            list.addView(userCard(u), lp(-1, -2).also {
                it.topMargin = if (index == 0) 0 else dp(10)
            })
        }
    }

    private fun userCard(u: AdminUser): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(C.card, 18)
            setPadding(dp(16), dp(14), dp(16), dp(12))
            isClickable = true
            setOnClickListener { openUser(u) }
            pressable(scale = 1f, ink = com.skillhub.app.ui.Ink.neutral, radiusDp = 18f)
        }

        val row = hrow()
        row.addView(avatar(u.nickname, u.avatarColor, 44, null))
        val col = vcol().apply { setPadding(dp(12), 0, dp(8), 0) }
        val nameRow = hrow()
        nameRow.addView(tv(u.nickname, 16f, C.text, bold = true, maxLines = 1))
        nameRow.addView(badge(
            if (u.isAdmin) "管理员" else "普通用户",
            if (u.isAdmin) C.primaryInk else C.text2,
            if (u.isAdmin) C.primarySoft else C.graySoft,
        ).apply { layoutParams = lp(-2, -2).also { it.leftMargin = dp(6) } })
        nameRow.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        nameRow.addView(badge(
            if (u.isBanned) "已封禁" else "正常",
            if (u.isBanned) C.dangerInk else C.okInk,
            if (u.isBanned) C.dangerSoft else C.okSoft,
        ))
        col.addView(nameRow)
        col.addView(tv(u.email, 12f, C.text3, maxLines = 1).also {
            it.layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(4) }
        })
        val meta = buildString {
            append("注册于 ").append(Time.date(u.createdAt))
            append(" · ").append(u.skillCount).append(" 个已上架技能")
        }
        col.addView(tv(meta, 11.5f, C.text3, maxLines = 1).also {
            it.layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(4) }
        })
        if (u.resolvedReportCount > 0) {
            col.addView(tv(
                "举报成立 ${u.resolvedReportCount} 次" +
                    if (u.pendingReportCount > 0) " · 待处理 ${u.pendingReportCount} 条" else "",
                11.5f, C.dangerInk, bold = true,
            ).also { it.layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(4) } })
        }
        row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(row)
        return card
    }

    private fun openUser(u: AdminUser) {
        loading.show(true)
        lifecycleScope.launch {
            try {
                // 列表接口不带 canBan，必须取详情，避免客户端重复判权限。
                val detail = AdminUser.from(Api.get("/admin/users/${u.id}"))
                loading.show(false)
                showDetail(detail)
            } catch (e: Throwable) {
                loading.show(false)
                onApiError(e)
            }
        }
    }

    private fun showDetail(u: AdminUser) {
        val content = vcol()
        val head = hrow()
        head.addView(avatar(u.nickname, u.avatarColor, 56, null))
        val headCol = vcol().apply { setPadding(dp(12), 0, 0, 0) }
        headCol.addView(tv(u.nickname, 19f, C.text, bold = true))
        headCol.addView(tv(u.email, 12.5f, C.text3).also {
            it.layoutParams = lp(-2, -2).also { p -> p.topMargin = dp(4) }
        })
        val chips = hrow().apply { layoutParams = lp(-2, -2).also { it.topMargin = dp(7) } }
        chips.addView(badge(
            if (u.isAdmin) "管理员" else "普通用户",
            if (u.isAdmin) C.primaryInk else C.text2,
            if (u.isAdmin) C.primarySoft else C.graySoft,
        ))
        chips.addView(badge(
            if (u.isBanned) "已封禁" else "正常",
            if (u.isBanned) C.dangerInk else C.okInk,
            if (u.isBanned) C.dangerSoft else C.okSoft,
        ).apply { layoutParams = lp(-2, -2).also { it.leftMargin = dp(6) } })
        headCol.addView(chips)
        head.addView(headCol)
        content.addView(head, lp(-1, -2))

        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(C.soft, 14)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = lp(-1, -2).also { it.topMargin = dp(16) }
        }
        info.addView(infoRow("用户 ID", "#${u.id}", "角色", if (u.isAdmin) "管理员" else "普通用户"))
        info.addView(infoRow("注册时间", Time.date(u.createdAt), "账号状态", if (u.isBanned) "已封禁" else "正常"))
        info.addView(infoRow(
            "已发布技能", "${u.skillCount} 个",
            "举报成立",
            "${u.resolvedReportCount} 次",
            value2Color = if (u.resolvedReportCount > 0) C.dangerInk else C.text,
        ))
        if (u.pendingReportCount > 0) {
            info.addView(tv("另有 ${u.pendingReportCount} 条待处理举报", 11.5f, C.text3).also {
                it.layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(7) }
            })
        }
        content.addView(info)

        lateinit var dialog: Dialog
        val actions = hrow().apply { layoutParams = lp(-1, -2).also { it.topMargin = dp(16) } }
        val canBan = u.canBan && !u.isBanned
        val ban = actionButton("封禁", C.danger, C.white, canBan) {
            dialog.dismiss()
            confirmBan(u)
        }
        val canUnban = u.isBanned
        val unban = actionButton("解封", C.graySoft, C.grayInk, canUnban) {
            dialog.dismiss()
            confirmUnban(u)
        }
        actions.addView(ban, lp(0, dp(46), 1f))
        actions.addView(View(this).apply { layoutParams = lp(dp(10), 1) })
        actions.addView(unban, lp(0, dp(46), 1f))
        content.addView(actions)

        val note = when {
            u.isAdmin -> "管理员账号不可封禁"
            u.id == Session.me?.id -> "不能封禁自己"
            u.isBanned -> "该用户已被封禁，解封后恢复登录与互动"
            !u.canBan -> "当前账号不可封禁"
            else -> "封禁需填写原因并二次确认；封禁后该用户将无法登录和互动"
        }
        content.addView(tv(note, 11.5f, C.text3).apply {
            gravity = Gravity.CENTER
            setLineSpacing(dp(3).toFloat(), 1f)
            layoutParams = lp(-1, -2).also { it.topMargin = dp(10) }
        })

        Dlg.builder(this)
            .setTitle("用户资料")
            .setView(content)
            .setNegativeButton("关闭", null)
            .show()
            .also { dialog = it }
    }

    private fun infoRow(
        label1: String, value1: String,
        label2: String, value2: String,
        value2Color: Int = C.text,
    ): LinearLayout {
        val row = hrow().apply { setPadding(0, dp(6), 0, dp(6)) }
        row.addView(infoCell(label1, value1, C.text), lp(0, -2, 1f))
        row.addView(infoCell(label2, value2, value2Color), lp(0, -2, 1f))
        return row
    }

    private fun infoCell(label: String, value: String, color: Int): LinearLayout {
        val col = vcol()
        col.addView(tv(label, 10.5f, C.text3))
        col.addView(tv(value, 13f, color, bold = true, maxLines = 1).also {
            it.layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(3) }
        })
        return col
    }

    private fun actionButton(label: String, bg: Int, ink: Int, enabled: Boolean, tap: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = roundBg(if (enabled) bg else C.soft, 14)
            isClickable = enabled
            alpha = if (enabled) 1f else 0.7f
            addView(tv(label, 14f, if (enabled) ink else C.text3, bold = true))
            if (enabled) {
                setOnClickListener { tap() }
                pressable(scale = 0.96f, ink = com.skillhub.app.ui.Ink.neutral, radiusDp = 14f)
            }
        }
    }

    private fun confirmBan(u: AdminUser) {
        val et = EditText(this).apply {
            hint = "填写封禁原因，会写入审计日志"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = roundBg(C.soft, 12)
            minLines = 3
            gravity = Gravity.TOP
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        val wrap = LinearLayout(this).apply {
            setPadding(dp(20), dp(8), dp(20), dp(4))
            addView(et, lp(-1, dp(96)))
        }
        val dlg = Dlg.builder(this)
            .setTitle("封禁 ${u.nickname}")
            .setMessage("封禁后该用户将无法登录、发布和互动。")
            .setView(wrap)
            .setNegativeButton("取消", null)
        lateinit var dialog: Dialog
        dlg.setPositiveButton("封禁") { _, _ ->
            val reason = et.text.toString().trim()
            if (reason.isEmpty()) {
                dlg.preventDismiss()
                et.requestFocus()
                toast("封禁原因不能为空")
                return@setPositiveButton
            }
            lifecycleScope.launch {
                try {
                    Api.post(
                        "/admin/users/${u.id}/status",
                        JSONObject().put("action", "ban").put("reason", reason),
                    )
                    dialog.dismiss()
                    toast("已封禁")
                    load()
                } catch (e: ApiException) {
                    onApiError(e)
                } catch (e: Throwable) {
                    onApiError(e)
                }
            }
        }
        dialog = dlg.show()
    }

    private fun confirmUnban(u: AdminUser) {
        Dlg.builder(this)
            .setMessage("确定解封 ${u.nickname}？解封后该账号可重新登录。")
            .setNegativeButton("取消", null)
            .setPositiveButton("解封") { _, _ ->
                lifecycleScope.launch {
                    try {
                        Api.post("/admin/users/${u.id}/status", JSONObject().put("action", "unban"))
                        toast("已解封")
                        load()
                    } catch (e: Throwable) {
                        onApiError(e)
                    }
                }
            }
            .show()
    }
}
