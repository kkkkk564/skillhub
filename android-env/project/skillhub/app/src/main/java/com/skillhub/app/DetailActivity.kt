package com.skillhub.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.skillhub.app.md.Md
import com.skillhub.app.net.Api
import com.skillhub.app.net.Enums
import com.skillhub.app.net.SkillDetail
import com.skillhub.app.net.s
import com.skillhub.app.store.Session
import com.skillhub.app.ui.BaseActivity
import com.skillhub.app.ui.C
import com.skillhub.app.ui.ContactDialog
import com.skillhub.app.ui.Ico
import com.skillhub.app.ui.LoadingOverlay
import com.skillhub.app.ui.avatar
import com.skillhub.app.ui.badge
import com.skillhub.app.ui.chip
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
import java.io.File
import com.skillhub.app.ui.Dlg
import com.skillhub.app.ui.dropdownMenu

class DetailActivity : BaseActivity() {

    private var id: String = ""
    private var detail: SkillDetail? = null

    /** D3：正文视图模式，false = 渲染后的 md，true = 裸 md 原文 */
    private var showRaw = false

    private lateinit var content: LinearLayout
    private lateinit var starBtn: FrameLayout
    private var mailBtn: FrameLayout? = null
    private lateinit var actionBar: LinearLayout
    private lateinit var reportCell: LinearLayout
    private lateinit var dlBtn: LinearLayout
    private lateinit var dlIcon: com.skillhub.app.ui.IconView
    private lateinit var dlLabel: TextView
    private var dlBusy = false
    private val loading by lazy { LoadingOverlay(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        id = intent.getStringExtra("id") ?: ""

        val root = FrameLayout(this).apply { setBackgroundColor(C.bg) }
        content = vcol().apply { setPadding(dp(20), dp(10), dp(20), dp(118)) }
        val sv = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            addView(content)
        }
        root.addView(sv, FrameLayout.LayoutParams(-1, -1))

        actionBar = buildActionBar()
        val barWrap = FrameLayout(this).apply {
            setPadding(dp(18), 0, dp(18), dp(18))
            addView(actionBar, FrameLayout.LayoutParams(-1, dp(66)))
        }
        root.addView(barWrap, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        root.addView(loading, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        load()
    }

    private fun buildActionBar(): LinearLayout {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBg(C.card, 33, 1, C.hairline)
            elevation = 0f
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        bar.addView(actionCell(Ico.COPY, "复制") { copyMd() }, lp(dp(72), dp(46)))
        reportCell = actionCell(Ico.FLAG, "举报") { reportDialog() }
        bar.addView(reportCell, lp(dp(72), dp(46)))
        bar.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        dlBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = roundBg(C.primary, 23)
            isClickable = true
            minimumWidth = dp(128)
            setPadding(dp(16), 0, dp(16), 0)
            setOnClickListener { downloadMd() }
        }
        dlIcon = com.skillhub.app.ui.IconView(this, Ico.DOWNLOAD, 17, C.white)
        dlBtn.addView(dlIcon)
        dlLabel = tv("下载 md", 14.5f, C.white, bold = true).apply {
            layoutParams = lp(-2, -2).also { it.leftMargin = dp(7) }
        }
        dlBtn.addView(dlLabel)
        dlBtn.pressable(scale = 0.94f, ink = com.skillhub.app.ui.Ink.onDark, radiusDp = 23f)
        // 用 wrap_content + 内边距，而不是写死 150dp：写死宽度在 360dp 屏上会把右端圆角挤出父布局被裁掉
        bar.addView(dlBtn, lp(-2, dp(46)))
        return bar
    }

    /** 下载中：箭头 2dp 上下浮动 */
    private fun startDlBob() {
        dlIcon.animate().cancel()
        dlIcon.translationY = 0f
        dlIcon.animate().translationY(-dp(2).toFloat()).setDuration(350)
            .withEndAction {
                if (dlBusy) dlIcon.animate().translationY(dp(2).toFloat()).setDuration(350)
                    .withEndAction { if (dlBusy) startDlBob() }.start()
            }.start()
    }

    /** 下载成功：按钮转绿 + 箭头换对勾，1.4s 后还原 */
    private fun dlSuccess() {
        dlIcon.animate().cancel()
        dlIcon.translationY = 0f
        dlIcon.ico = Ico.CHECK
        dlIcon.invalidate()
        dlLabel.text = "已保存"
        (dlBtn.background as? android.graphics.drawable.RippleDrawable)?.let { rd ->
            (rd.getDrawable(0) as? android.graphics.drawable.GradientDrawable)?.setColor(C.ok)
        }
        dlBtn.postDelayed({
            dlIcon.ico = Ico.DOWNLOAD
            dlIcon.invalidate()
            dlLabel.text = "下载 md"
            (dlBtn.background as? android.graphics.drawable.RippleDrawable)?.let { rd ->
                (rd.getDrawable(0) as? android.graphics.drawable.GradientDrawable)?.setColor(C.primary)
            }
            dlBusy = false
        }, 1400)
    }

    private fun dlReset() {
        dlIcon.animate().cancel()
        dlIcon.translationY = 0f
        dlBusy = false
    }

    private fun actionCell(ico: Ico, label: String, onTap: () -> Unit): LinearLayout {
        val cell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            isClickable = true
            setOnClickListener { onTap() }
        }
        cell.addView(com.skillhub.app.ui.IconView(this, ico, 21, C.text))
        cell.addView(tv(label, 10.5f, C.text2).apply {
            layoutParams = lp(-2, -2).also { it.topMargin = dp(3) }
        })
        cell.pressable(scale = 1f, radiusDp = 12f)
        return cell
    }

    // ------------------------------------------------------------ 加载

    private fun load() {
        loading.show(true)
        lifecycleScope.launch {
            try {
                val d = SkillDetail.from(Api.get("/skills/$id"))
                detail = d
                render(d)
            } catch (e: Throwable) {
                onApiError(e)
            } finally {
                loading.show(false)
            }
        }
    }

    private fun render(d: SkillDetail) {
        content.removeAllViews()
        val s = d.skill

        // PRD §6 规则 4：作者本人看不到自己的举报按钮（与 ⋮ 菜单的 isOwner 判断对齐）
        val isOwner = Session.me != null && s.author.id == Session.me!!.id
        reportCell.visibility = if (isOwner) View.GONE else View.VISIBLE

        val bar = hrow()
        bar.addView(roundBtn(Ico.BACK, 42, 19) { finish() })
        bar.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        // 作者关闭「允许联系」、技能未上架、或看自己的技能时不显示邮件入口
        if (d.authorContactable && s.status == "published" && !isOwner) {
            mailBtn = roundBtn(Ico.MAIL, 42, 19) { openContact(d) }
            bar.addView(mailBtn, lp(dp(42), dp(42)).also { it.leftMargin = dp(9) })
        } else {
            mailBtn = null
        }
        starBtn = roundBtn(if (s.favorited) Ico.STAR_ON else Ico.STAR, 42, 19,
            tint = if (s.favorited) C.primaryInk else C.text) { toggleFav() }
        bar.addView(starBtn, lp(dp(42), dp(42)).also { it.leftMargin = dp(9) })
        val moreBtn = roundBtn(Ico.MORE, 42, 19) { }
        moreBtn.setOnClickListener { moreMenu(moreBtn) }
        bar.addView(moreBtn, lp(dp(42), dp(42)).also { it.leftMargin = dp(9) })
        content.addView(bar, lp(-1, -2))

        content.addView(tv(s.name, 26f, C.text, bold = true, maxLines = 3).apply {
            layoutParams = lp(-1, -2).also { it.topMargin = dp(18) }
        })

        if (s.status != "published") {
            val st = com.skillhub.app.ui.statusStyle(s.status)
            content.addView(badge(st.label, st.ink, st.soft).apply {
                layoutParams = lp(-2, dp(20)).also { it.topMargin = dp(10) }
            })
        }

        val meta = hrow().apply { layoutParams = lp(-1, -2).also { it.topMargin = dp(10) } }
        meta.addView(avatar(s.author.nickname, s.author.avatarColor, 20, s.author.avatarUrl))
        meta.addView(tv(s.author.nickname, 12f, C.text2).apply {
            layoutParams = lp(-2, -2).also { it.leftMargin = dp(6) }
        })
        meta.addView(tv("v" + s.version, 12f, C.text3).apply {
            layoutParams = lp(-2, -2).also { it.leftMargin = dp(8) }
        })
        meta.addView(tv("· 更新于 " + Time.rel(s.updatedAt.ifEmpty { s.createdAt }), 12f, C.text3).apply {
            layoutParams = lp(-2, -2).also { it.leftMargin = dp(8) }
        })
        meta.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        meta.addView(tv(s.useCount.toString() + " 次使用", 12f, C.text3))
        content.addView(meta)

        // 驳回 / 下架原因
        val reason = d.rejectReason ?: d.takedownReason
        if (!reason.isNullOrBlank()) {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                background = roundBg(C.dangerSoft, 14)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = lp(-1, -2).also { it.topMargin = dp(14) }
            }
            box.addView(com.skillhub.app.ui.IconView(this, Ico.INFO, 18, C.dangerInk))
            box.addView(tv(reason, 12.5f, C.dangerInk).apply {
                setLineSpacing(dp(4).toFloat(), 1f)
                layoutParams = lp(0, -2, 1f).also { it.leftMargin = dp(8) }
            })
            content.addView(box)
        }

        // D3：正文视图切换（渲染 ↔ 原文）
        val switchRow = hrow().apply {
            layoutParams = lp(-1, -2).also { it.topMargin = dp(16) }
        }
        switchRow.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        switchRow.addView(chip(if (showRaw) "查看渲染" else "查看原文", h = 32) {
            showRaw = !showRaw
            render(d)
        })
        content.addView(switchRow)

        // 正文卡片
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(C.card, 18)
            elevation = 0f
            setPadding(dp(18), dp(16), dp(18), dp(18))
            layoutParams = lp(-1, -2).also { it.topMargin = dp(8) }
        }
        if (showRaw) {
            // 裸 md 原文：等宽字体、可横向滚动看长行，保留 frontmatter
            val raw = TextView(this).apply {
                text = d.contentMd
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = android.graphics.Typeface.MONOSPACE
                setTextColor(C.body)
                setLineSpacing(dp(4).toFloat(), 1f)
                setTextIsSelectable(true)
            }
            card.addView(
                android.widget.HorizontalScrollView(this).apply {
                    isHorizontalScrollBarEnabled = false
                    addView(raw)
                },
                lp(-1, -2)
            )
        } else {
            card.addView(Md.render(this, d.contentMd.ifBlank { "（正文为空）" }))
        }
        content.addView(card)
    }

    // ------------------------------------------------------------ 操作

    private fun openContact(d: SkillDetail) {
        lifecycleScope.launch {
            try {
                val j = Api.get("/skills/$id/author-contact")
                ContactDialog.show(
                    this@DetailActivity,
                    title = "联系作者",
                    subtitle = "技术交流 · 请勿发送营销内容",
                    name = j.s("nickname").ifEmpty { d.skill.author.nickname },
                    colorHex = d.skill.author.avatarColor,
                    source = "来自《${d.skill.name}》",
                    email = j.s("email"),
                )
            } catch (e: Throwable) {
                onApiError(e)
            }
        }
    }

    private fun toggleFav() {
        val d = detail ?: return
        val fav = d.skill.favorited
        lifecycleScope.launch {
            try {
                if (fav) Api.delete("/skills/$id/favorite") else Api.post("/skills/$id/favorite")
                detail = d.copy(skill = d.skill.copy(favorited = !fav))
                render(detail!!)
                if (!fav) {
                    starBtn.animate().scaleX(1.25f).scaleY(1.25f).setDuration(150)
                        .setInterpolator(com.skillhub.app.ui.Motion.smooth)
                        .withEndAction {
                            starBtn.animate().scaleX(1f).scaleY(1f).setDuration(150)
                                .setInterpolator(com.skillhub.app.ui.Motion.spring).start()
                        }.start()
                    com.skillhub.app.ui.favBurst(starBtn)
                }
                toast(if (fav) "已取消收藏" else "已收藏")
            } catch (e: Throwable) {
                onApiError(e)
            }
        }
    }

    private fun copyMd() {
        val d = detail ?: return
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(d.skill.name, d.contentMd))
        toast("已复制 Markdown 全文")
        markUsed()
    }

    private fun markUsed() {
        lifecycleScope.launch {
            try {
                Api.post("/skills/$id/use")
            } catch (_: Throwable) {
            }
        }
    }

    private fun downloadMd() {
        val d = detail ?: return
        if (dlBusy) return
        dlBusy = true
        startDlBob()
        lifecycleScope.launch {
            try {
                val (text, name) = Api.rawText("/skills/$id/raw")
                val file = saveToDownloads(name, text)
                dlSuccess()
                toast("已保存到 " + (file?.path ?: "下载目录"))
                markUsed()
            } catch (e: Throwable) {
                dlReset()
                onApiError(e)
            }
        }
    }

    private fun saveToDownloads(name: String, text: String): File? {
        val bytes = text.toByteArray(Charsets.UTF_8)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, "text/markdown")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri: Uri? = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    contentResolver.update(uri, values, null, null)
                }
                File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), name)
            } else {
                val dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
                val f = File(dir, name)
                f.writeBytes(bytes)
                f
            }
        } catch (e: Exception) {
            val f = File(filesDir, name)
            f.writeBytes(bytes)
            f
        }
    }

    private fun moreMenu(anchor: View): Boolean {
        val d = detail ?: return false
        val me = Session.me
        val isOwner = me != null && d.skill.author.id == me.id
        val items = ArrayList<String>()
        // 编辑 / 删除只属于作者本人；管理员看别人技能时只有审核类入口
        if (isOwner) { items.add("编辑"); items.add("删除") }
        if (d.skill.status == "published" && !isOwner) items.add("举报")
        if (Session.isAdmin) items.add("管理端查看")
        if (items.isEmpty()) { toast("没有更多操作"); return false }
        anchor.dropdownMenu(items.toTypedArray()) { which ->
            when (items[which]) {
                "编辑" -> startActivity(
                    Intent(this, PublishActivity::class.java).putExtra("id", id)
                )
                "删除" -> confirmDelete()
                "举报" -> reportDialog()
                "管理端查看" -> startActivity(
                    Intent(this, AdminDetailActivity::class.java).putExtra("id", id)
                )
            }
        }
        return true
    }

    private fun confirmDelete() {
        Dlg.builder(this)
            .setTitle("删除这个技能？")
            .setMessage("删除后无法恢复，已下载到手机的 md 不受影响。")
            .setNegativeButton("取消", null)
            .setPositiveButton("删除") { _, _ ->
                lifecycleScope.launch {
                    try {
                        Api.delete("/skills/$id")
                        toast("已删除")
                        Session.markDirty()
                        finish()
                    } catch (e: Throwable) {
                        onApiError(e)
                    }
                }
            }
            .show()
    }

    private fun reportDialog() {
        if (detail?.skill?.author?.id == Session.me?.id) {
            toast("不能举报自己的技能")
            return
        }
        val labels = Enums.REASONS.map { Enums.reason(it) }.toTypedArray()
        var picked = 0
        val detailEt = EditText(this).apply {
            hint = "补充说明（选「其他」必填）"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = roundBg(C.soft, 12)
            minLines = 3
            gravity = Gravity.TOP
        }
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(6), dp(20), dp(4))
        }
        wrap.addView(detailEt, lp(-1, dp(96)))
        // D2：必填说明校验失败时保持弹窗打开，不丢用户已选原因与已填内容
        val dlg = Dlg.builder(this)
            .setTitle("举报原因")
            .setSingleChoiceItems(labels, 0) { _, which -> picked = which }
            .setView(wrap)
            .setNegativeButton("取消", null)
        dlg.setPositiveButton("提交") { _, _ ->
            val reason = Enums.REASONS[picked]
            val detailText = detailEt.text.toString().trim()
            if (reason == "other" && detailText.isEmpty()) {
                dlg.preventDismiss()
                detailEt.requestFocus()
                toast("选「其他」时请写清原因")
                return@setPositiveButton
            }
            lifecycleScope.launch {
                try {
                    val body = JSONObject().put("reason", reason)
                    if (detailText.isNotEmpty()) body.put("detail", detailText)
                    Api.post("/skills/$id/report", body)
                    toast("已提交举报，感谢反馈")
                } catch (e: Throwable) {
                    onApiError(e)
                }
            }
        }
        dlg.show()
    }
}
