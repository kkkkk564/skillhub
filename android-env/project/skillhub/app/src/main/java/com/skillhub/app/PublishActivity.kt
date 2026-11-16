package com.skillhub.app

import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.skillhub.app.net.Api
import com.skillhub.app.net.ApiException
import com.skillhub.app.net.SkillDetail
import com.skillhub.app.net.s
import com.skillhub.app.store.Session
import com.skillhub.app.ui.BaseActivity
import com.skillhub.app.ui.C
import com.skillhub.app.ui.Ico
import com.skillhub.app.ui.LoadingOverlay
import com.skillhub.app.ui.dp
import com.skillhub.app.ui.hrow
import com.skillhub.app.ui.lp
import com.skillhub.app.ui.roundBg
import com.skillhub.app.ui.roundBtn
import com.skillhub.app.ui.tv
import com.skillhub.app.ui.vcol
import kotlinx.coroutines.launch
import org.json.JSONObject
import com.skillhub.app.ui.Dlg

class PublishActivity : BaseActivity() {

    private var editId: String? = null
    private lateinit var editor: EditText
    private lateinit var counter: TextView
    private lateinit var titleView: TextView
    private lateinit var draftHint: TextView
    private val loading by lazy { LoadingOverlay(this) }

    private val scaffold = """---
name: 我的技能
description: 一句话说清它解决什么问题
tags: [其他]
version: 1.0.0
---

## 什么时候用

## 怎么做
1. 
"""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        editId = intent.getStringExtra("id")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(C.bg)
            setPadding(dp(20), dp(12), dp(20), dp(18))
        }

        val bar = hrow()
        bar.addView(roundBtn(Ico.BACK, 40, 18) { finish() })
        bar.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        bar.addView(roundBtn(Ico.EYE, 40, 18) { preview() })
        root.addView(bar, lp(-1, -2))

        titleView = tv(if (editId == null) "发布技能" else "编辑技能", 26f, C.text, bold = true).apply {
            layoutParams = lp(-2, -2).also { it.topMargin = dp(14) }
        }
        root.addView(titleView)

        root.addView(tv("直接粘贴 md 全文，元信息写在顶部头部里", 13f, C.text3).apply {
            layoutParams = lp(-2, -2).also { it.topMargin = dp(6) }
        })

        val banner = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundBg(C.warnSoft, 14)
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = lp(-1, -2).also { it.topMargin = dp(14) }
        }
        banner.addView(com.skillhub.app.ui.IconView(this, Ico.INFO, 18, C.warnInk))
        banner.addView(tv("头部缺少 name / description / tags 会发布失败\n版本号不写默认 1.0.0，标签最多 5 个", 12f, C.warnInk).apply {
            setLineSpacing(dp(4).toFloat(), 1f)
            layoutParams = lp(0, -2, 1f).also { it.leftMargin = dp(8) }
        })
        root.addView(banner)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(C.card, 18)
            elevation = 0f
            layoutParams = lp(-1, 0, 1f).also { it.topMargin = dp(14) }
        }
        val head = hrow().apply { setPadding(dp(16), dp(15), dp(16), dp(13)) }
        head.addView(tv("Markdown 正文", 14f, C.text, bold = true))
        head.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        counter = tv("0 字", 12f, C.text3)
        head.addView(counter)
        card.addView(head, lp(-1, -2))
        card.addView(View(this).apply {
            layoutParams = lp(-1, dp(1))
            setBackgroundColor(C.line)
        })

        editor = EditText(this).apply {
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.MONOSPACE
            setTextColor(C.body)
            setHintTextColor(C.text3)
            hint = scaffold
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = null
            includeFontPadding = false
            setLineSpacing(dp(5).toFloat(), 1f)
            minLines = 10
            isVerticalScrollBarEnabled = true
        }
        card.addView(editor, lp(-1, 0, 1f))
        root.addView(card)

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBg(C.card, 33, 1, C.hairline)
            elevation = 0f
            setPadding(dp(18), dp(8), dp(8), dp(8))
            layoutParams = lp(-1, dp(66)).also { it.topMargin = dp(14) }
        }
        draftHint = tv("草稿自动保存", 12f, C.text3)
        bottom.addView(draftHint, LinearLayout.LayoutParams(0, -2, 1f))
        val submit = TextView(this).apply {
            text = if (editId == null) "发布" else "保存"
            setTextColor(C.white)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = roundBg(C.primary, 23)
            isClickable = true
            setOnClickListener { submit() }
        }
        bottom.addView(submit, lp(dp(150), dp(50)))
        root.addView(bottom)

        val wrap = FrameLayout(this)
        wrap.addView(root, FrameLayout.LayoutParams(-1, -1))
        wrap.addView(loading, FrameLayout.LayoutParams(-1, -1))
        setContentView(wrap)

        editor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                counter.text = "${s?.length ?: 0} 字"
            }
        })

        val draft = Session.draft(editId)
        if (draft != null) {
            editor.setText(draft)
            draftHint.text = "已恢复草稿"
            counter.text = "${draft.length} 字"
        } else if (editId != null) {
            loadForEdit()
        } else {
            editor.setSelection(0)
        }
    }

    private fun loadForEdit() {
        loading.show(true)
        lifecycleScope.launch {
            try {
                val d = SkillDetail.from(Api.get("/skills/$editId"))
                editor.setText(d.contentMd)
                counter.text = "${d.contentMd.length} 字"
                titleView.text = "编辑 · " + d.skill.name
            } catch (e: Throwable) {
                onApiError(e)
            } finally {
                loading.show(false)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        val text = editor.text.toString()
        if (text.isNotBlank()) Session.saveDraft(editId, text)
    }

    /** 本地粗解析 front matter，给预览用（以服务端校验为准） */
    private fun parseFrontMatter(md: String): Map<String, String> {
        val out = HashMap<String, String>()
        val lines = md.replace("\r\n", "\n").split('\n')
        if (lines.firstOrNull()?.trim() != "---") return out
        for (i in 1 until lines.size) {
            val l = lines[i].trim()
            if (l == "---") break
            val idx = l.indexOf(':')
            if (idx <= 0) continue
            out[l.substring(0, idx).trim()] = l.substring(idx + 1).trim()
        }
        return out
    }

    private fun preview() {
        val md = editor.text.toString()
        val fm = parseFrontMatter(md)
        val name = fm["name"].orEmpty()
        val desc = fm["description"].orEmpty()
        val tags = fm["tags"].orEmpty()
        val ver = fm["version"]?.takeIf { it.isNotBlank() } ?: "1.0.0"
        val body = md.substringAfter("\n---\n", "")
        val msg = buildString {
            append("名称：").append(if (name.isEmpty()) "⚠ 缺失" else name).append("\n\n")
            append("描述：").append(if (desc.isEmpty()) "⚠ 缺失" else desc).append("\n\n")
            append("标签：").append(if (tags.isEmpty()) "⚠ 缺失" else tags).append("\n\n")
            append("版本：").append(ver).append("\n\n")
            append("正文 ").append(body.length).append(" 字")
        }
        Dlg.builder(this)
            .setTitle("发布预览")
            .setMessage(msg)
            .setPositiveButton("继续编辑", null)
            .show()
    }

    private fun submit() {
        val md = editor.text.toString()
        if (md.isBlank()) {
            toast("正文不能为空")
            return
        }
        loading.show(true)
        lifecycleScope.launch {
            try {
                val body = JSONObject().put("contentMd", md)
                val res = if (editId == null) Api.post("/skills", body) else Api.put("/skills/$editId", body)
                val d = SkillDetail.from(res)
                Session.clearDraft(editId)
                val tip = when (d.skill.status) {
                    "published" -> "已发布"
                    "pending" -> "已提交，等待审核"
                    else -> "已保存"
                }
                toast(tip)
                Session.markDirty()
                finish()
            } catch (e: ApiException) {
                if (e.code == "SKILL_FORMAT_ERROR") {
                    val field = e.details?.optString("field").orEmpty()
                    toast(if (field.isEmpty()) e.message ?: "格式不对" else "$field：${e.message}")
                } else {
                    onApiError(e)
                }
            } catch (e: Throwable) {
                onApiError(e)
            } finally {
                loading.show(false)
            }
        }
    }
}
