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
        lifecycleScope.launch {
            try {
                if (reportSkillId != null) {
                    val j = Api.get("/admin/reports/$reportSkillId")
                    val sj = j.obj("skill")
                    skill = if (sj != null) Skill.from(sj) else null
                    reports = j.arr("reports").objs().map { ReportItem.from(it) }
                    render()
                } else {
                    val d = SkillDetail.from(Api.get("/admin/skills/$skillId"))
                    skill = d.skill
                    render()
                    renderBody(d)
                }
            } catch (e: Throwable) {
                onApiError(e)
            } finally {
                loading.show(false)
            }
        }
    }

    private fun render() {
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
        meta.addView(avatar(s.author.nickname, s.author.avatarColor, 20))
        meta.addView(tv(" " + s.author.nickname, 12.5f, C.text2).apply { setPadding(0, 0, 0, 0) })
        meta.addView(tv("  v${s.version}", 12f, C.text3))
        meta.addView(tv("  ·  " + Time.rel(s.updatedAt) + "更新", 12f, C.text3))
        meta.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        meta.addView(tv("${s.useCount} 次使用", 12f, C.text3))
        content.addView(meta)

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

    // ------------------------------------------------------------ 操作栏

    private fun buildActions(s: Skill) {
        actionBar.removeAllViews()
        val ghost = { label: String, ink: Int, soft: Int, tap: () -> Unit ->
            tv(label, 13.5f, ink, bold = true).apply {
                gravity = Gravity.CENTER
                background = roundBg(soft, 12)
                isClickable = true
                setOnClickListener { tap() }
                pressable(scale = 1f, ink = com.skillhub.app.ui.Ink.neutral, radiusDp = 12f)
            }
        }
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
            actionBar.addView(ghost("忽略举报", C.grayInk, C.graySoft) { dismissReports() }, lp(0, dp(48), 1f))
            actionBar.addView(View(this).apply { layoutParams = lp(dp(10), 1) })
            actionBar.addView(solid("下架技能", C.danger) { takedown() }, lp(0, dp(48), 1.2f))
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
        Dlg.builder(this)
            .setTitle(title)
            .setView(wrap)
            .setNegativeButton("取消", null)
            .setPositiveButton(okText) { _, _ ->
                val r = et.text.toString().trim()
                if (r.isEmpty()) {
                    toast("原因不能为空")
                    return@setPositiveButton
                }
                onOk(r)
            }
            .show()
    }
}
