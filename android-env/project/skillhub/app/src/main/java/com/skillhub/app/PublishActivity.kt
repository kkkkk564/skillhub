package com.skillhub.app

import android.app.Dialog
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.skillhub.app.net.Api
import com.skillhub.app.net.ApiException
import com.skillhub.app.net.SkillDetail
import com.skillhub.app.net.s
import com.skillhub.app.skill.SkillTemplate
import com.skillhub.app.skill.SkillTemplates
import com.skillhub.app.skill.SkillValidator
import com.skillhub.app.store.Session
import com.skillhub.app.ui.BaseActivity
import com.skillhub.app.ui.C
import com.skillhub.app.ui.Ico
import com.skillhub.app.ui.LoadingOverlay
import com.skillhub.app.ui.chip
import com.skillhub.app.ui.dp
import com.skillhub.app.ui.hrow
import com.skillhub.app.ui.lp
import com.skillhub.app.ui.pressable
import com.skillhub.app.ui.roundBg
import com.skillhub.app.ui.roundBtn
import com.skillhub.app.ui.tv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import com.skillhub.app.ui.Dlg

class PublishActivity : BaseActivity() {

    private var editId: String? = null
    private lateinit var editor: EditText
    private lateinit var counter: TextView
    private lateinit var titleView: TextView
    private lateinit var draftHint: TextView
    private lateinit var errorBanner: TextView
    private val loading by lazy { LoadingOverlay(this) }

    /** D5：编辑已发布技能时，记住服务端当前的 version 与 status，用于版本递增校验 */
    private var originVersion: String? = null
    private var originStatus: String? = null

    /** D4：选择 .md 文件导入（SAF，无需存储权限） */
    private val pickMd = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importFromUri(uri)
    }

    private companion object {
        /** 导入文件上限 512KB：md 技能文件都远小于此，避免误选大文件把内存吃掉 */
        const val MAX_IMPORT_BYTES = 512 * 1024
    }

    private val scaffold = """---
name: 我的技能
description: 一句话说清它解决什么问题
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
        banner.addView(tv("头部缺少 name / description 会发布失败\n版本号不写默认 1.0.0", 12f, C.warnInk).apply {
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
        // 2.1.0 模板一键插入：入口在「导入」左侧，primarySoft 底微高亮。
        // 先换底再 pressable——pressable 会把现有背景包进 Ripple，顺序反了墨晕就丢了
        val tplChip = chip("模板", h = 30)
        tplChip.setTextColor(C.primaryInk)
        tplChip.background = roundBg(C.primarySoft, 15)
        tplChip.isClickable = true
        tplChip.setOnClickListener { showTemplatePicker() }
        tplChip.pressable(scale = 0.94f, ink = com.skillhub.app.ui.Ink.primary, radiusDp = 15f)
        head.addView(tplChip, lp(-2, dp(30)).also { it.rightMargin = dp(8) })
        // D4：导入只保留选择 .md 文件；粘贴用输入法长按即可，不再单独做入口
        val importChip = chip("导入", h = 30) { }
        importChip.setOnClickListener { pickMd.launch(arrayOf("text/markdown", "text/plain", "*/*")) }
        head.addView(importChip, lp(-2, dp(30)).also { it.rightMargin = dp(10) })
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

        // D5：本地预校验的就地报错条（默认隐藏，校验失败才出现）
        errorBanner = tv("", 12.5f, C.dangerInk).apply {
            background = roundBg(C.dangerSoft, 12)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setLineSpacing(dp(4).toFloat(), 1f)
            layoutParams = lp(-1, -2).also { it.topMargin = dp(10) }
            visibility = View.GONE
        }
        root.addView(errorBanner)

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
            pressable(scale = 0.96f, ink = com.skillhub.app.ui.Ink.onDark, radiusDp = 23f)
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
                // 用户一改内容就收起上一条就地报错，避免旧提示误导
                hideError()
            }
        })

        val draft = Session.draft(editId)
        if (draft != null) {
            editor.setText(draft)
            draftHint.text = "已恢复草稿"
            counter.text = "${draft.length} 字"
            // 恢复了草稿也要拿到服务端当前版本，否则版本递增校验没有基准
            if (editId != null) loadOriginMeta()
        } else if (editId != null) {
            loadForEdit()
        } else {
            editor.setSelection(0)
        }
    }

    /** 编辑模式：只记录服务端当前的 version / status，作为版本递增校验的基准 */
    private fun loadOriginMeta() {
        lifecycleScope.launch {
            try {
                val d = SkillDetail.from(Api.get("/skills/$editId"))
                originVersion = d.skill.version
                originStatus = d.skill.status
            } catch (_: Throwable) {
                // 拿不到基准就跳过本地版本校验，服务端仍会兜底
            }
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
                originVersion = d.skill.version
                originStatus = d.skill.status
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
        else Session.clearDraft(editId) // 清空即视为放弃草稿，否则旧草稿会一直被恢复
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

    // ------------------------------------------------------------ D4 导入

    /** 编辑器已有内容时先确认，避免导入/插模板把没保存的草稿冲掉 */
    private fun confirmOverwrite(actionDesc: String = "导入", apply: () -> Unit) {
        if (editor.text.isBlank()) { apply(); return }
        Dlg.builder(this)
            .setTitle("替换当前内容？")
            .setMessage("编辑器里已有内容，${actionDesc}后会覆盖掉。")
            .setNegativeButton("取消", null)
            .setPositiveButton("替换") { _, _ -> apply() }
            .show()
    }

    private fun importFromUri(uri: Uri) {
        loading.show(true)
        lifecycleScope.launch {
            val result = try {
                withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { input ->
                        val buf = ByteArray(MAX_IMPORT_BYTES + 1)
                        var read = 0
                        while (read < buf.size) {
                            val n = input.read(buf, read, buf.size - read)
                            if (n < 0) break
                            read += n
                        }
                        if (read > MAX_IMPORT_BYTES) null
                        else String(buf, 0, read, Charsets.UTF_8)
                    }
                }
            } catch (_: Throwable) {
                ""
            } finally {
                loading.show(false)
            }
            when {
                result == null -> toast("文件太大，只支持 512KB 以内的 md")
                result.isNullOrBlank() -> toast("读取失败，换一个文件试试")
                else -> confirmOverwrite { setImported(result, "已导入文件内容") }
            }
        }
    }

    /** 导入后自动解析 frontmatter，用解析结果回显，让用户确认导入到了什么 */
    private fun setImported(text: String, okMsg: String) {
        val md = text.replace("\r\n", "\n")
        editor.setText(md)
        counter.text = "${md.length} 字"
        editor.setSelection(0)
        val fm = parseFrontMatter(md)
        val name = fm["name"].orEmpty()
        val ver = fm["version"].orEmpty()
        val tip = if (name.isNotEmpty()) {
            okMsg + "：" + name + (if (ver.isNotEmpty()) " v$ver" else "")
        } else {
            okMsg + "，但没读到 name，请检查头部"
        }
        toast(tip)
    }

    // ------------------------------------------------------------ 2.1.0 模板一键插入

    /** 模板选择层：复用 Dlg 白卡 + 自定义内容视图（Dlg 内部自带限高滚动），一行一个骨架 */
    private fun showTemplatePicker() {
        var picker: Dialog? = null
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        SkillTemplates.all.forEachIndexed { i, t ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                setPadding(dp(4), dp(9), dp(4), dp(9))
                setOnClickListener {
                    picker?.dismiss()
                    pickTemplate(t)
                }
                pressable(scale = 1f, ink = com.skillhub.app.ui.Ink.neutral, radiusDp = 14f)
            }
            val iconBox = FrameLayout(this).apply {
                background = roundBg(C.primarySoft, 12)
                addView(
                    com.skillhub.app.ui.IconView(this@PublishActivity, t.icon, 18, C.primaryInk),
                    FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                )
            }
            row.addView(iconBox, LinearLayout.LayoutParams(dp(36), dp(36)))
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(tv(t.name, 14.5f, C.text, bold = true))
            col.addView(tv(t.desc, 11.5f, C.text3).apply {
                layoutParams = lp(-2, -2).also { it.topMargin = dp(2) }
            })
            row.addView(col, LinearLayout.LayoutParams(0, -2, 1f).also { it.leftMargin = dp(12) })
            // BACK 是左箭头，转 180° 当右 caret，不新增手绘图标
            row.addView(
                com.skillhub.app.ui.IconView(this, Ico.BACK, 16, C.text3).apply { rotation = 180f },
                LinearLayout.LayoutParams(dp(16), dp(16))
            )
            list.addView(row, lp(-1, -2).also { if (i > 0) it.topMargin = dp(2) })
        }
        picker = Dlg.builder(this)
            .setTitle("选择模板")
            .setMessage("选一个骨架，插入后可自由修改")
            .setView(list)
            .setNegativeButton("取消", null)
            .show()
    }

    private fun pickTemplate(t: SkillTemplate) {
        confirmOverwrite("插入「${t.name}」模板") { applyTemplate(t) }
    }

    /** 复用导入的回显链路（setText/计数/parseFrontMatter/toast），光标改落正文起始 */
    private fun applyTemplate(t: SkillTemplate) {
        setImported(t.md, "已插入模板")
        editor.setSelection(SkillTemplates.bodyStart(editor.text.toString()))
    }

    private fun preview() {
        val md = editor.text.toString()
        val fm = parseFrontMatter(md)
        val name = fm["name"].orEmpty()
        val desc = fm["description"].orEmpty()
        val ver = fm["version"]?.takeIf { it.isNotBlank() } ?: "1.0.0"
        val body = md.substringAfter("\n---\n", "")
        val msg = buildString {
            append("名称：").append(if (name.isEmpty()) "⚠ 缺失" else name).append("\n\n")
            append("描述：").append(if (desc.isEmpty()) "⚠ 缺失" else desc).append("\n\n")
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
            showError("正文不能为空")
            return
        }

        // D5：提交前本地校验（规则与服务端 SkillFile 一致），不合格就地报错，不发请求
        val checked = SkillValidator.validate(md)
        if (checked is SkillValidator.Result.Err) {
            showError(fieldPrefix(checked.field) + checked.message)
            return
        }
        val parsed = checked as SkillValidator.Result.Ok

        // D5：编辑已上架技能时，version 必须比服务端当前版本更大
        val base = originVersion
        if (editId != null && originStatus == "published" && !base.isNullOrBlank()
            && SkillValidator.compareVersion(parsed.version, base) <= 0
        ) {
            showError("这个技能已上架（当前 v$base），保存前请把 version 改大，例如 ${nextVersion(base)}")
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
                // 服务端兜底的校验失败也就地标注，而不是只弹 toast
                when (e.code) {
                    "SKILL_FORMAT_ERROR" -> {
                        val field = e.details?.optString("field").orEmpty()
                        showError(fieldPrefix(field) + (e.message ?: "格式不对"))
                    }
                    "VERSION_MUST_INCREASE" -> {
                        val cur = e.details?.optString("currentVersion").orEmpty()
                        showError(e.message ?: if (cur.isBlank()) "已上架技能的 version 必须递增"
                        else "已上架技能当前是 v$cur，请把 version 改大")
                    }
                    else -> onApiError(e)
                }
            } catch (e: Throwable) {
                onApiError(e)
            } finally {
                loading.show(false)
            }
        }
    }

    /** 报错条：显示文案 + 抖一下，让用户注意到是哪里不对 */
    private fun showError(msg: String) {
        errorBanner.text = msg
        errorBanner.visibility = View.VISIBLE
        errorBanner.animate().cancel()
        errorBanner.translationX = 0f
        errorBanner.animate().translationX(dp(6).toFloat()).setDuration(50)
            .withEndAction {
                errorBanner.animate().translationX(-dp(6).toFloat()).setDuration(70)
                    .withEndAction {
                        errorBanner.animate().translationX(0f).setDuration(60).start()
                    }.start()
            }.start()
        toast(msg)
    }

    private fun hideError() {
        if (errorBanner.visibility == View.VISIBLE) errorBanner.visibility = View.GONE
    }

    /** 把服务端/本地校验的 field 名转成中文前缀，报错更明确 */
    private fun fieldPrefix(field: String): String = when (field) {
        "name" -> "name："
        "description" -> "description："
        "version" -> "version："
        "body" -> "正文："
        "frontmatter" -> "头部："
        "" -> ""
        else -> "$field："
    }

    /** 给出建议的下一个版本号：修订位 +1（如 1.2.3 → 1.2.4） */
    private fun nextVersion(v: String): String {
        val parts = v.split('.')
        if (parts.size != 3) return v
        val patch = parts[2].toIntOrNull() ?: return v
        return "${parts[0]}.${parts[1]}.${patch + 1}"
    }
}
