package com.skillhub.app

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
import com.skillhub.app.md.Md
import com.skillhub.app.net.Api
import com.skillhub.app.net.ApiException
import com.skillhub.app.net.AdminUser
import com.skillhub.app.net.ReportItem
import com.skillhub.app.net.Skill
import com.skillhub.app.net.SkillDetail
import com.skillhub.app.net.arr
import com.skillhub.app.net.obj
import com.skillhub.app.net.objs
import com.skillhub.app.net.s
import com.skillhub.app.store.Session
import com.skillhub.app.ui.BaseActivity
import com.skillhub.app.ui.C
import com.skillhub.app.ui.Ico
import com.skillhub.app.ui.LoadingOverlay
import com.skillhub.app.ui.avatar
import com.skillhub.app.ui.badge
import com.skillhub.app.ui.dp
import com.skillhub.app.ui.hrow
import com.skillhub.app.ui.lp
import com.skillhub.app.ui.pressable
import com.skillhub.app.ui.roundBg
import com.skillhub.app.ui.roundBtn
import com.skillhub.app.ui.tv
import com.skillhub.app.ui.vcol
import com.skillhub.app.util.Time
import kotlinx.coroutines.launch
import org.json.JSONObject
import com.skillhub.app.ui.Dlg

/** 管理端详情：技能审核 / 举报处理 两种入口 */
class AdminDetailActivity : BaseActivity() {

    private var skillId = ""
    private var reportSkillId: String? = null
    private var skill: Skill? = null
    private var reports: List<ReportItem> = emptyList()
    private var author: AdminUser? = null

    private lateinit var content: LinearLayout
    private lateinit var actionBar: LinearLayout
    private val loading by lazy { LoadingOverlay(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        skillId = intent.getStringExtra("id") ?: ""
        reportSkillId = intent.getStringExtra("reportSkillId")

        val root = FrameLayout(this).apply { setBackgroundColor(C.bg) }
        val sv = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
        }
        content = vcol().apply { setPadding(dp(20), dp(12), dp(20), dp(130)) }
        sv.addView(content, LinearLayout.LayoutParams(-1, -2))
        root.addView(sv, FrameLayout.LayoutParams(-1, -1))

        actionBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBg(C.card, 33, 1, C.hairline)
            elevation = 0f
            setPadding(dp(10), dp(8), dp(8), dp(8))
        }
        root.addView(actionBar, FrameLayout.LayoutParams(-1, dp(64), Gravity.BOTTOM).also {
            it.leftMargin = dp(20); it.rightMargin = dp(20); it.bottomMargin = dp(18)
        })

        root.addView(loading, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        load()
    }

    private fun load() {
        loading.show(true)
        author = null
        lifecycleScope.launch {
            try {
                if (reportSkillId != null) {
                    val j = Api.get("/admin/reports/$reportSkillId")
                    val sj = j.obj("skill")
                    val d = if (sj != null) SkillDetail.from(sj) else null
                    skill = d?.skill
                    reports = j.arr("reports").objs().map { ReportItem.from(it) }
                    // 作者风控：用作者 id 取举报统计和 canBan，服务端判权限。
                    val authorId = d?.authorId ?: ""
                    if (authorId.isNotBlank()) {
                        try {
                            author = AdminUser.from(Api.get("/admin/users/$authorId"))
                        } catch (_: Throwable) {
                            // 风控卡取不到就隐藏，不影响举报处理主流程
                        }
                    }
                    // 举报详情接口同样返回 contentMd；用完整 detail 渲染正文，
                    // 不能只解析 Skill，否则只能看到标题、看不到被举报内容。
                    render(d)
                } else {
                    val d = SkillDetail.from(Api.get("/admin/skills/$skillId"))
                    skill = d.skill
                    render(d)
                }
            } catch (e: Throwable) {
                onApiError(e)
            } finally {
                loading.show(false)
            }
        }
    }

    private fun render(detail: SkillDetail? = null) {
        val s = skill ?: return
        content.removeAllViews()

        val bar = hrow()
        bar.addView(roundBtn(Ico.BACK, 40, 18) { finish() })
        content.addView(bar, lp(-1, -2))

        val st = com.skillhub.app.ui.statusStyle(s.status)
        val head = hrow().apply { layoutParams = lp(-1, -2).also { it.topMargin = dp(14) } }
        head.addView(tv(s.name, 24f, C.text, bold = true, maxLines = 2), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(badge(st.label, st.ink, st.soft).apply {
            layoutParams = lp(-2, -2).also { it.leftMargin = dp(8) }
        })
        content.addView(head)

        val meta = hrow().apply { layoutParams = lp(-1, -2).also { it.topMargin = dp(10) } }
        meta.addView(avatar(s.author.nickname, s.author.avatarColor, 20, s.author.avatarUrl))
        meta.addView(tv(" " + s.author.nickname, 12.5f, C.text2).apply { setPadding(0, 0, 0, 0) })
        meta.addView(tv("  v${s.version}", 12f, C.text3))
        meta.addView(tv("  ·  " + Time.rel(s.updatedAt) + "更新", 12f, C.text3))
        meta.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        meta.addView(tv("${s.useCount} 次使用", 12f, C.text3))
        content.addView(meta)

        // 先展示被举报技能的正文，再列举报记录；举报入口也要能直接审阅内容。
        if (detail != null) renderBody(detail)

        if (reports.isNotEmpty()) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = roundBg(C.card, 18)
                elevation = 0f
                layoutParams = lp(-1, -2).also { it.topMargin = dp(14) }
            }
            card.addView(tv("举报记录 ${reports.size} 条", 14.5f, C.text, bold = true).apply {
                setPadding(dp(16), dp(15), dp(16), dp(8))
            })
            for ((i, r) in reports.withIndex()) {
                if (i > 0) card.addView(View(this).apply {
                    layoutParams = lp(-1, dp(1)).also {
                        it.leftMargin = dp(16); it.rightMargin = dp(16)
                    }
                    setBackgroundColor(C.line)
                })
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(16), dp(12), dp(16), dp(12))
                }
                val top = hrow()
                top.addView(tv(com.skillhub.app.net.Enums.reason(r.reason), 13.5f, C.dangerInk, bold = true))
                top.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                top.addView(tv(Time.rel(r.createdAt) + " · " + r.reporter.nickname, 11.5f, C.text3))
                row.addView(top)
                if (!r.detail.isNullOrBlank()) {
                    row.addView(tv(r.detail, 13f, C.text2, maxLines = 4).also {
                        it.layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(5) }
                        it.setLineSpacing(dp(4).toFloat(), 1f)
                    })
                }
                card.addView(row)
            }
            content.addView(card)
        }

        if (reportSkillId != null) renderAuthorRisk(author)

        buildActions(s)
    }

    private fun renderBody(d: SkillDetail) {
        val reason = when (d.skill.status) {
            "rejected" -> d.rejectReason
            "taken_down" -> d.takedownReason
            else -> null
        }
        if (!reason.isNullOrBlank()) {
            content.addView(tv(reason, 12.5f, C.dangerInk).apply {
                background = roundBg(C.dangerSoft, 12)
                setPadding(dp(14), dp(10), dp(14), dp(10))
                setLineSpacing(dp(4).toFloat(), 1f)
                layoutParams = lp(-1, -2).also { it.topMargin = dp(12) }
            })
        }
        if (d.contentMd.isNotBlank()) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = roundBg(C.card, 18)
                elevation = 0f
                setPadding(dp(16), dp(16), dp(16), dp(16))
                layoutParams = lp(-1, -2).also { it.topMargin = dp(12) }
            }
            card.addView(Md.render(this, d.contentMd))
            content.addView(card)
        }
    }

    /**
     * 作者风控卡：举报成立数按不同技能去重；达到阈值且服务端 canBan=true 才出现封禁按钮。
     * 未达阈值只展示进度，避免管理员在证据不足时误封。
     */
    private fun renderAuthorRisk(u: AdminUser?) {
        if (u == null) return
        // 管理员账号不能封，自己也不能封；这类情况不展示风控卡，避免误解。
        if (u.isAdmin || u.id == Session.me?.id) return

        val count = u.resolvedReportCount
        val threshold = if (u.banThreshold > 0) u.banThreshold else 3
        // 举报详情里的快捷封禁必须满 3 次；人员管理里的人工封禁不受这个门槛限制。
        val eligible = u.canBan && !u.isBanned && count >= threshold

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(
                if (eligible) C.dangerSoft else C.warnSoft, 18,
                1, if (eligible) C.danger else C.warn,
            )
            setPadding(dp(16), dp(15), dp(16), dp(15))
            layoutParams = lp(-1, -2).also { it.topMargin = dp(14) }
        }

        val head = hrow()
        head.addView(tv("作者风控", 14.5f, C.text, bold = true))
        head.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        head.addView(badge(
            "举报成立 $count 次",
            if (eligible) C.dangerInk else C.warnInk,
            if (eligible) C.dangerSoft else C.warnSoft,
        ))
        card.addView(head)

        val body = tv("", 12.5f, C.text2).apply {
            setLineSpacing(dp(4).toFloat(), 1f)
            layoutParams = lp(-1, -2).also { it.topMargin = dp(9) }
        }

        if (u.isBanned) {
            body.text = "该用户已被封禁，无法登录和发布内容。可在「人员管理」中解封。"
            card.addView(body)
            content.addView(card)
            return
        }

        if (eligible) {
            body.text = "作者已有 $count 个技能因举报被下架，达到封禁条件。封禁后该用户将无法登录和发布内容。"
            card.addView(body)

            val btn = tv("封禁用户", 14f, C.white, bold = true).apply {
                gravity = Gravity.CENTER
                background = roundBg(C.danger, 14)
                isClickable = true
                setOnClickListener {
                    askReason("封禁原因", "封禁") { reason -> banAuthor(u.id, reason) }
                }
                pressable(scale = 0.96f, ink = com.skillhub.app.ui.Ink.onDark, radiusDp = 14f)
            }
            card.addView(btn, lp(-1, dp(44)).also { it.topMargin = dp(12) })
        } else {
            body.text = "作者已有 $count 个技能因举报被下架，再成立 ${(threshold - count).coerceAtLeast(1)} 次即可封禁。"
            card.addView(body)

            val track = hrow().apply {
                layoutParams = lp(-1, dp(6)).also { it.topMargin = dp(12) }
            }
            for (i in 0 until threshold) {
                track.addView(View(this).apply {
                    background = roundBg(if (i < count) C.warn else C.warnSoft, 3)
                }, LinearLayout.LayoutParams(0, dp(6), 1f))
                if (i < threshold - 1) {
                    track.addView(View(this).apply { layoutParams = lp(dp(6), 1) })
                }
            }
            card.addView(track)
            card.addView(tv("还差 ${(threshold - count).coerceAtLeast(1)} 次", 12f, C.warnInk, bold = true).also {
                it.layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(8) }
            })
            card.addView(tv("满 $threshold 次后此处会出现「封禁用户」按钮", 11.5f, C.text3).also {
                it.layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(8) }
            })
        }
        content.addView(card)
    }

    private fun banAuthor(userId: String, reason: String) {
        loading.show(true)
        lifecycleScope.launch {
            try {
                Api.post(
                    "/admin/users/$userId/status",
                    JSONObject().put("action", "ban").put("reason", reason),
                )
                toast("已封禁")
                Session.markDirty()
                loading.show(false)
                load()
            } catch (e: ApiException) {
                loading.show(false)
                onApiError(e)
            } catch (e: Throwable) {
                loading.show(false)
                onApiError(e)
            }
        }
    }

    // ------------------------------------------------------------ 操作栏

    private fun buildActions(s: Skill) {
        actionBar.removeAllViews()
        val solid = { label: String, bg: Int, tap: () -> Unit ->
            tv(label, 13.5f, C.white, bold = true).apply {
                gravity = Gravity.CENTER
                background = roundBg(bg, 22)
                isClickable = true
                setOnClickListener { tap() }
                pressable(scale = 0.96f, ink = com.skillhub.app.ui.Ink.onDark, radiusDp = 22f)
            }
        }

        if (reportSkillId != null) {
            // 忽略举报与下架技能统一为同一种实心按钮：同高、同圆角、等宽，仅颜色区分语义
            actionBar.addView(solid("忽略举报", C.grayInk) { dismissReports() }, lp(0, dp(48), 1f))
            actionBar.addView(View(this).apply { layoutParams = lp(dp(10), 1) })
            actionBar.addView(solid("下架技能", C.danger) { takedown() }, lp(0, dp(48), 1f))
            return
        }

        when (s.status) {
            "pending" -> {
                // 驳回与通过审核统一为同一种实心按钮：同高、同圆角、等宽，仅颜色区分语义
                actionBar.addView(solid("驳回", C.danger) { reject() }, lp(0, dp(48), 1f))
                actionBar.addView(View(this).apply { layoutParams = lp(dp(10), 1) })
                actionBar.addView(solid("通过审核", C.primary) { approve() }, lp(0, dp(48), 1f))
            }
            "published" -> {
                actionBar.addView(
                    tv("下架此技能", 14f, C.danger, bold = true).apply {
                        gravity = Gravity.CENTER
                        background = roundBg(C.dangerSoft, 22)
                        isClickable = true
                        setOnClickListener { takedown() }
                        pressable(scale = 0.96f, ink = com.skillhub.app.ui.Ink.danger, radiusDp = 22f)
                    },
                    lp(0, dp(48), 1f)
                )
            }
            "taken_down" -> {
                actionBar.addView(solid("恢复上架", C.primary) { restore() }, lp(0, dp(48), 1f))
            }
            else -> {
                actionBar.visibility = View.GONE
            }
        }
    }

    private fun runAction(path: String, body: JSONObject, okMsg: String) {
        loading.show(true)
        lifecycleScope.launch {
            try {
                Api.post(path, body)
                toast(okMsg)
                Session.markDirty()
                finish()
            } catch (e: ApiException) {
                onApiError(e)
            } catch (e: Throwable) {
                onApiError(e)
            } finally {
                loading.show(false)
            }
        }
    }

    private fun approve() {
        Dlg.builder(this)
            .setMessage("确认通过审核？通过后会立即对所有用户可见")
            .setNegativeButton("取消", null)
            .setPositiveButton("通过") { _, _ ->
                runAction("/admin/skills/${skill?.id}/review", JSONObject().put("action", "approve"), "已通过")
            }
            .show()
    }

    private fun reject() {
        askReason("驳回原因", "驳回") { reason ->
            runAction(
                "/admin/skills/${skill?.id}/review",
                JSONObject().put("action", "reject").put("reason", reason),
                "已驳回"
            )
        }
    }

    private fun takedown() {
        askReason("下架原因", "下架") { reason ->
            val path = if (reportSkillId != null) "/admin/reports/$reportSkillId/handle"
            else "/admin/skills/${skill?.id}/takedown"
            val body = if (reportSkillId != null)
                JSONObject().put("action", "takedown").put("reason", reason)
            else JSONObject().put("reason", reason)
            runAction(path, body, "已下架")
        }
    }

    private fun restore() {
        runAction("/admin/skills/${skill?.id}/restore", JSONObject(), "已恢复上架")
    }

    private fun dismissReports() {
        Dlg.builder(this)
            .setMessage("忽略这些举报？技能保持上架")
            .setNegativeButton("取消", null)
            .setPositiveButton("忽略") { _, _ ->
                runAction(
                    "/admin/reports/$reportSkillId/handle",
                    JSONObject().put("action", "dismiss"),
                    "已忽略"
                )
            }
            .show()
    }

    private fun askReason(title: String, okText: String, onOk: (String) -> Unit) {
        val et = EditText(this).apply {
            hint = "写清原因，作者能看到"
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
        // D2：原因必填，校验失败时保持弹窗打开，不丢用户已填内容
        val dlg = Dlg.builder(this)
            .setTitle(title)
            .setView(wrap)
            .setNegativeButton("取消", null)
        dlg.setPositiveButton(okText) { _, _ ->
            val r = et.text.toString().trim()
            if (r.isEmpty()) {
                dlg.preventDismiss()
                et.requestFocus()
                toast("原因不能为空")
                return@setPositiveButton
            }
            onOk(r)
        }
        dlg.show()
    }
}
