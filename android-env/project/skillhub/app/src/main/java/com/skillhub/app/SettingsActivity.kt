package com.skillhub.app

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.util.Base64
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.activity.result.contract.ActivityResultContracts
import android.media.ExifInterface
import androidx.lifecycle.lifecycleScope
import com.skillhub.app.net.Api
import com.skillhub.app.net.ApiException
import com.skillhub.app.net.Me
import com.skillhub.app.net.UpdateChecker
import com.skillhub.app.net.s
import com.skillhub.app.store.Session
import com.skillhub.app.ui.BaseActivity
import com.skillhub.app.ui.C
import com.skillhub.app.ui.ContactDialog
import com.skillhub.app.ui.Ico
import com.skillhub.app.ui.avatar
import com.skillhub.app.ui.dp
import com.skillhub.app.ui.hrow
import com.skillhub.app.ui.lp
import com.skillhub.app.ui.pressable
import com.skillhub.app.ui.roundBg
import com.skillhub.app.ui.roundBtn
import com.skillhub.app.ui.SegmentedTabs
import com.skillhub.app.ui.Theme
import com.skillhub.app.ui.tv
import com.skillhub.app.ui.vcol
import com.skillhub.app.util.Time
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import com.skillhub.app.ui.Dlg

class SettingsActivity : BaseActivity() {

    private lateinit var body: LinearLayout
    private var contactSaving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this).apply { setBackgroundColor(C.bg) }
        val sv = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
        }
        body = vcol().apply { setPadding(dp(20), dp(12), dp(20), dp(40)) }

        val bar = hrow()
        bar.addView(roundBtn(Ico.BACK, 40, 18) { finish() })
        bar.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        body.addView(bar, lp(-1, -2))
        body.addView(tv("设置", 30f, C.text, bold = true).apply {
            layoutParams = lp(-2, -2).also { it.topMargin = dp(14) }
        })

        sv.addView(body)
        root.addView(sv, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        render()
        refreshMe()
    }

    private fun refreshMe() {
        if (!Session.loggedIn) return
        lifecycleScope.launch {
            try {
                Session.saveMe(Me.from(Api.get("/users/me")))
                render()
            } catch (_: Throwable) {
            }
        }
    }

    // ---- 头像上传 ----
    private var avatarUploading = false
    private var avatarMsg: String? = null

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) uploadAvatar(uri)
    }

    private fun pickAvatar() {
        if (avatarUploading) return
        pickImage.launch("image/*")
    }

    private fun uploadAvatar(uri: Uri) {
        avatarUploading = true
        avatarMsg = null
        render()
        lifecycleScope.launch {
            try {
                val base64 = withContext(Dispatchers.IO) { readAndCompress(uri) }
                val resp = Api.post("/users/me/avatar", JSONObject().put("imageBase64", base64))
                Session.saveMe(Me.from(resp))
                Session.markDirty()
                Session.markFeedDirty()
                toast("头像已更新")
            } catch (e: ApiException) {
                avatarMsg = e.message
            } catch (_: Throwable) {
                avatarMsg = "读取图片失败，换一张试试"
            } finally {
                avatarUploading = false
                render()
            }
        }
    }

    /** 限长读流 → 采样解码 → EXIF 纠旋转 → 中心裁方缩 256 → JPEG q85 → base64。 */
    private fun readAndCompress(uri: Uri): String {
        val bytes = contentResolver.openInputStream(uri)?.use { input ->
            val buf = ByteArray(8 * 1024)
            val out = java.io.ByteArrayOutputStream()
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                if (out.size() > 10 * 1024 * 1024) throw IllegalArgumentException("图片太大")
            }
            out.toByteArray()
        } ?: throw IllegalArgumentException("无法读取图片")

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) sample *= 2
        var bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample })
            ?: throw IllegalArgumentException("无法解析图片")

        val exif = ExifInterface(java.io.ByteArrayInputStream(bytes))
        val rot = when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (rot != 0f) {
            bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height,
                Matrix().apply { postRotate(rot) }, true)
        }
        val side = minOf(bmp.width, bmp.height)
        val square = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
        val scaled = Bitmap.createScaledBitmap(square, 256, 256, true)
        val out = java.io.ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun render() {
        body.removeAllViews()
        val bar = hrow()
        bar.addView(roundBtn(Ico.BACK, 40, 18) { finish() })
        body.addView(bar, lp(-1, -2))
        body.addView(tv("设置", 30f, C.text, bold = true).apply {
            layoutParams = lp(-2, -2).also { it.topMargin = dp(14) }
        })

        val me = Session.me
        if (me != null) {
            val card = card()
            val row = hrow().apply { setPadding(dp(16), dp(16), dp(16), dp(16)) }
            val av = avatar(me.nickname, me.avatarColor, 44, me.avatarUrl)
            av.isClickable = true
            av.setOnClickListener { pickAvatar() }
            row.addView(av)
            val col = vcol().apply { setPadding(dp(12), 0, 0, 0) }
            col.addView(tv(me.nickname, 16f, C.text, bold = true))
            col.addView(tv(me.email, 12f, C.text3).also {
                it.layoutParams = lp(-2, -2).also { p -> p.topMargin = dp(4) }
            })
            col.addView(tv(
                when {
                    avatarUploading -> "头像上传中…"
                    avatarMsg != null -> avatarMsg!!
                    else -> "点击头像上传新头像"
                },
                11.5f, if (avatarMsg != null) C.dangerInk else C.text3,
            ).also { it.layoutParams = lp(-2, -2).also { p -> p.topMargin = dp(4) } })
            row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(roundBtn(Ico.EDIT, 34, 16, C.soft, C.text2) { editNickname() })
            card.addView(row)
            body.addView(card, lp(-1, -2).also { it.topMargin = dp(16) })

            val nickCard = card()
            nickCard.addView(rowItem("昵称", me.nickname) { editNickname() })
            nickCard.addView(divider())
            nickCard.addView(
                rowItem(
                    "修改密码",
                    if (me.hasPassword) "已设置" else "还没设置",
                ) { changePassword() }
            )
            body.addView(nickCard, lp(-1, -2).also { it.topMargin = dp(12) })
        }

        // 外观：登录态之外，游客也能切换主题
        body.addView(tv("外观", 11.5f, C.text3, bold = true).apply {
            layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(20); p.leftMargin = dp(4) }
        })
        val appearCard = card()
        val apHead = vcol().apply { setPadding(dp(16), dp(16), dp(16), dp(12)) }
        apHead.addView(tv("主题外观", 14.5f, C.text, bold = true))
        apHead.addView(tv("浅色与深色，切换后立即生效，选择会保存在本机", 11.5f, C.text3).also {
            it.layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(4) }
            it.setLineSpacing(dp(2).toFloat(), 1f)
        })
        appearCard.addView(apHead)
        val themeSeg = SegmentedTabs(this, arrayOf("浅色", "深色"), arrayOf(Ico.SUN, Ico.MOON)).apply {
            preset(if (Theme.isDark(this@SettingsActivity)) 1 else 0)
            onSelect = { i -> switchTheme(i == 1) }
        }
        appearCard.addView(themeSeg, lp(-1, dp(40)).also {
            it.leftMargin = dp(16); it.rightMargin = dp(16); it.bottomMargin = dp(16)
        })
        body.addView(appearCard, lp(-1, -2).also { it.topMargin = dp(8) })

        // 关于：游客也能检查更新
        body.addView(tv("关于", 11.5f, C.text3, bold = true).apply {
            layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(20); p.leftMargin = dp(4) }
        })
        val aboutCard = card()
        aboutCard.addView(rowItem("检查更新", "v${BuildConfig.VERSION_NAME}") { checkUpdate() })
        body.addView(aboutCard, lp(-1, -2).also { it.topMargin = dp(8) })

        if (me != null) {
            body.addView(tv("隐私", 11.5f, C.text3, bold = true).apply {
                layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(20); p.leftMargin = dp(4) }
            })
            val privacyCard = card()
            val contactRow = hrow().apply {
                setPadding(dp(16), dp(12), dp(16), dp(12))
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                setOnClickListener { toggleContactable() }
            }
            val contactCol = vcol()
            contactCol.addView(tv("允许联系", 14.5f, C.text, bold = true))
            contactCol.addView(tv(
                if (me.contactable) "开启后其他登录用户可在你的技能页看到邮箱"
                else "已关闭：详情页不会显示邮件按钮",
                11.5f, C.text3,
            ).also {
                it.layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(4) }
                it.setLineSpacing(dp(2).toFloat(), 1f)
            })
            contactRow.addView(contactCol, LinearLayout.LayoutParams(0, -2, 1f))
            contactRow.addView(switchView(me.contactable), lp(dp(46), dp(26)).also { it.leftMargin = dp(12) })
            contactRow.pressable(scale = 1f, radiusDp = 18f)
            privacyCard.addView(contactRow)
            body.addView(privacyCard, lp(-1, -2).also { it.topMargin = dp(8) })

            if (me.isAdmin) {
                body.addView(tv("管理", 11.5f, C.text3, bold = true).apply {
                    layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(20); p.leftMargin = dp(4) }
                })
                val manageCard = card()
                manageCard.addView(rowItem("人员管理", "查看全部用户") {
                    startActivity(Intent(this@SettingsActivity, UserManageActivity::class.java))
                })
                body.addView(manageCard, lp(-1, -2).also { it.topMargin = dp(8) })
            }

            body.addView(tv("帮助", 11.5f, C.text3, bold = true).apply {
                layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(20); p.leftMargin = dp(4) }
            })
            val helpCard = card()
            helpCard.addView(rowItem("联系管理员", "账号、举报与使用问题") { loadSupportContact() })
            body.addView(helpCard, lp(-1, -2).also { it.topMargin = dp(8) })
        }

        if (BuildConfig.DEBUG) {
            val serverCard = card()
            val sHead = vcol().apply { setPadding(dp(16), dp(14), dp(16), dp(6)) }
            sHead.addView(tv("后端地址", 14.5f, C.text, bold = true))
            sHead.addView(tv("USB 调试时用 adb reverse tcp:8080 tcp:8080，就能填 127.0.0.1", 11.5f, C.text3).also {
                it.layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(4) }
                it.setLineSpacing(dp(3).toFloat(), 1f)
            })
            serverCard.addView(sHead)
            val sRow = hrow().apply { setPadding(dp(16), dp(6), dp(16), dp(14)) }
            val urls = EditText(this).apply {
                setText(Session.baseUrl)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                setTextColor(C.text)
                setPadding(dp(14), 0, dp(14), 0)
                background = roundBg(C.bg, 12)
                isSingleLine = true
                includeFontPadding = false
                inputType = InputType.TYPE_TEXT_VARIATION_URI
            }
            sRow.addView(urls, LinearLayout.LayoutParams(0, dp(44), 1f))
            sRow.addView(tv("保存", 13f, C.white, bold = true).apply {
                gravity = Gravity.CENTER
                background = roundBg(C.primary, 12)
                isClickable = true
                setOnClickListener {
                    val v = urls.text.toString().trim()
                    if (!v.startsWith("http")) { toast("地址要以 http:// 开头"); return@setOnClickListener }
                    Session.baseUrl = v
                    toast("已保存，重新进入页面生效")
                }
                pressable(scale = 0.94f, ink = com.skillhub.app.ui.Ink.onDark, radiusDp = 12f)
            }, lp(dp(64), dp(44)).also { it.leftMargin = dp(10) })
            serverCard.addView(sRow)
            body.addView(serverCard, lp(-1, -2).also { it.topMargin = dp(12) })
        }

        if (Session.loggedIn) {
            body.addView(tv("退出登录", 15f, C.danger, bold = true).apply {
                gravity = Gravity.CENTER
                background = roundBg(C.dangerSoft, 14)
                isClickable = true
                setOnClickListener { logout() }
                pressable(scale = 0.96f, ink = com.skillhub.app.ui.Ink.danger, radiusDp = 14f)
            }, lp(-1, dp(50)).also { it.topMargin = dp(20) })
        } else {
            body.addView(tv("去登录", 15f, C.white, bold = true).apply {
                gravity = Gravity.CENTER
                background = roundBg(C.primary, 25)
                isClickable = true
                setOnClickListener { startActivity(Intent(this@SettingsActivity, LoginActivity::class.java)) }
                pressable(scale = 0.96f, ink = com.skillhub.app.ui.Ink.onDark, radiusDp = 25f)
            }, lp(-1, dp(50)).also { it.topMargin = dp(20) })
        }

        body.addView(tv("SkillHub Android v${BuildConfig.VERSION_NAME}", 11.5f, C.text3).apply {
            gravity = Gravity.CENTER
            layoutParams = lp(-1, -2).also { it.topMargin = dp(18) }
        })
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = roundBg(C.card, 18)
        elevation = 0f
    }

    private fun divider(): View = View(this).apply {
        layoutParams = lp(-1, dp(1)).also { it.leftMargin = dp(16); it.rightMargin = dp(16) }
        setBackgroundColor(C.line)
    }

    private fun rowItem(label: String, value: String, color: Int = C.text3, onTap: () -> Unit): LinearLayout {
        val row = hrow().apply {
            setPadding(dp(16), 0, dp(16), 0)
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = lp(-1, dp(54))
            isClickable = true
            setOnClickListener { onTap() }
        }
        row.addView(tv(label, 14.5f, C.text, bold = true))
        row.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        row.addView(tv(value, 13f, color))
        val arrow = com.skillhub.app.ui.IconView(this, Ico.BACK, 16, C.text3).apply {
            rotation = 180f
            layoutParams = lp(dp(16), dp(16)).also { it.leftMargin = dp(6) }
        }
        row.addView(arrow)
        row.pressable(scale = 1f, radiusDp = 18f, onRelease = {
            arrow.animate().translationX(dp(2).toFloat()).setDuration(120)
                .withEndAction { arrow.animate().translationX(0f).setDuration(120).start() }.start()
        })
        return row
    }

    // ---------------------------------------------------------------- 动作

    private fun switchView(checked: Boolean): FrameLayout {
        val track = FrameLayout(this)
        track.background = roundBg(if (checked) C.primary else C.graySoft, 13)
        val knob = View(this)
        knob.background = roundBg(C.white, 10)
        knob.elevation = dp(1).toFloat()
        val p = FrameLayout.LayoutParams(dp(20), dp(20))
        p.gravity = Gravity.CENTER_VERTICAL
        p.leftMargin = if (checked) dp(23) else dp(3)
        track.addView(knob, p)
        return track
    }

    private fun switchTheme(dark: Boolean) {
        if (dark == Theme.isDark(this)) return
        Theme.setDark(this, dark, if (dark) "已切换为深色模式" else "已切换为浅色模式")
    }

    private fun checkUpdate() {
        toast("正在检查更新…")
        lifecycleScope.launch { UpdateChecker.manualCheck(this@SettingsActivity) }
    }

    private fun toggleContactable() {
        val me = Session.me ?: return
        if (contactSaving) return
        contactSaving = true
        val target = !me.contactable
        lifecycleScope.launch {
            try {
                val resp = Api.patch("/users/me/contactable", JSONObject().put("enabled", target))
                Session.saveMe(Me.from(resp))
                toast(if (target) "已开启允许联系" else "已关闭允许联系")
            } catch (e: Throwable) {
                onApiError(e)
            } finally {
                contactSaving = false
                render()
            }
        }
    }

    private fun loadSupportContact() {
        lifecycleScope.launch {
            try {
                val j = Api.get("/support/contact")
                ContactDialog.show(
                    this@SettingsActivity,
                    title = "联系管理员",
                    subtitle = "账号、举报与使用问题",
                    name = "SkillHub 管理员",
                    colorHex = "#5B8DEF",
                    source = "负责账号与内容审核",
                    email = j.s("email"),
                    avatarName = "管理员",
                    emailLabel = "管理员邮箱",
                    footer = "邮箱用于账号、举报与使用问题；请勿发送营销内容。",
                )
            } catch (e: Throwable) {
                onApiError(e)
            }
        }
    }

    private fun editNickname() {
        val me = Session.me ?: return
        if (!me.isAdmin && me.canRenameAt != null) {
            val d = Time.parse(me.canRenameAt)
            if (d != null && d.time > System.currentTimeMillis()) {
                toast("改名冷却中，可用时间 " + Time.date(me.canRenameAt))
                return
            }
        }
        val et = EditText(this).apply {
            setText(me.nickname)
            setSelection(me.nickname.length)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = roundBg(C.soft, 12)
        }
        val wrap = LinearLayout(this).apply {
            setPadding(dp(20), dp(6), dp(20), dp(4))
            addView(et, lp(-1, dp(48)))
        }
        val dlg = Dlg.builder(this)
            .setTitle("修改昵称")
            .setView(wrap)
            .setNegativeButton("取消", null)
        dlg.setPositiveButton("保存") { _, _ ->
            val nick = et.text.toString().trim()
            if (nick.isEmpty()) {
                dlg.preventDismiss()
                toast("昵称不能为空")
                return@setPositiveButton
            }
            lifecycleScope.launch {
                try {
                    Session.saveMe(Me.from(Api.patch("/users/me", JSONObject().put("nickname", nick))))
                    toast("已修改")
                    render()
                } catch (e: ApiException) {
                    if (e.code == "NICKNAME_COOLDOWN") {
                        val at = e.details?.optString("canRenameAt").orEmpty()
                        toast("改名太频繁，可用时间 " + Time.date(at))
                    } else {
                        onApiError(e)
                    }
                } catch (e: Throwable) {
                    onApiError(e)
                }
            }
        }
        dlg.show()
    }

    private fun changePassword() {
        val me = Session.me ?: return
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(6), dp(20), dp(4))
        }
        val oldEt = EditText(this).apply {
            hint = "当前密码"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = roundBg(C.soft, 12)
            visibility = if (me.hasPassword) View.VISIBLE else View.GONE
        }
        val newEt = EditText(this).apply {
            hint = if (me.hasPassword) "新密码，至少 8 位" else "设置密码，至少 8 位"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = roundBg(C.soft, 12)
        }
        val confirmEt = EditText(this).apply {
            hint = "再输入一次新密码"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = roundBg(C.soft, 12)
        }
        col.addView(oldEt, lp(-1, dp(48)))
        col.addView(newEt, lp(-1, dp(48)).also { it.topMargin = dp(9) })
        col.addView(confirmEt, lp(-1, dp(48)).also { it.topMargin = dp(9) })
        val dlg = Dlg.builder(this)
            .setTitle(if (me.hasPassword) "修改密码" else "设置密码")
            .setView(col)
            .setNegativeButton("取消", null)
        dlg.setPositiveButton("确定") { _, _ ->
            val np = newEt.text.toString()
            val cp = confirmEt.text.toString()
            if (np.length < 8) {
                dlg.preventDismiss()
                toast(if (me.hasPassword) "新密码至少 8 位" else "密码至少 8 位")
                return@setPositiveButton
            }
            if (np != cp) {
                dlg.preventDismiss()
                confirmEt.setText("")
                confirmEt.requestFocus()
                toast("两次输入的新密码不一致")
                return@setPositiveButton
            }
            lifecycleScope.launch {
                try {
                    val body = JSONObject().put("newPassword", np)
                    if (me.hasPassword) body.put("oldPassword", oldEt.text.toString())
                    Api.post("/auth/password", body)
                    toast("密码已更新")
                    refreshMe()
                } catch (e: Throwable) {
                    onApiError(e)
                }
            }
        }
        dlg.show()
    }

    private fun logout() {
        Dlg.builder(this)
            .setMessage("确定退出登录？")
            .setNegativeButton("取消", null)
            .setPositiveButton("退出") { _, _ ->
                lifecycleScope.launch {
                    try {
                        Api.post("/auth/logout")
                    } catch (_: Throwable) {
                    }
                    Session.clear()
                    toast("已退出")
                    startActivity(Intent(this@SettingsActivity, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    })
                    finish()
                }
            }
            .show()
    }
}
