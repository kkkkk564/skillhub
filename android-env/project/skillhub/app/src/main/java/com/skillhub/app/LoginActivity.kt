package com.skillhub.app

import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.skillhub.app.net.Api
import com.skillhub.app.net.s
import com.skillhub.app.store.Session
import com.skillhub.app.ui.BaseActivity
import com.skillhub.app.ui.C
import com.skillhub.app.ui.Ico
import com.skillhub.app.ui.dp
import com.skillhub.app.ui.hrow
import com.skillhub.app.ui.lp
import com.skillhub.app.ui.SegmentedTabs
import com.skillhub.app.ui.pressable
import com.skillhub.app.ui.primaryBtn
import com.skillhub.app.ui.roundBg
import com.skillhub.app.ui.roundBtn
import com.skillhub.app.ui.shake
import com.skillhub.app.ui.tv
import com.skillhub.app.ui.vcol
import kotlinx.coroutines.launch
import org.json.JSONObject

class LoginActivity : BaseActivity() {

    private enum class Mode { LOGIN_CODE, LOGIN_PWD, REGISTER, RESET }

    private var mode = Mode.LOGIN_CODE
    private var countdown: CountDownTimer? = null

    /** 登录门槛拦截时带来的目标技能：登录成功后跳回它的详情页（PRD §5.3） */
    private var redirectSkillId: String? = null

    private lateinit var form: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var subView: TextView
    private lateinit var tabs: SegmentedTabs
    private var submitBtn: TextView? = null

    private var emailEt: EditText? = null
    private var codeEt: EditText? = null
    private var pwdEt: EditText? = null
    private var nickEt: EditText? = null
    private var codeBtn: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        redirectSkillId = intent.getStringExtra("redirectSkillId")

        val root = FrameLayout(this).apply { setBackgroundColor(C.bg) }
        val sv = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            isFillViewport = true
            setBackgroundColor(C.bg)
        }
        val col = vcol().apply { setPadding(dp(22), dp(12), dp(22), dp(32)) }

        val bar = hrow()
        bar.addView(roundBtn(Ico.BACK, 40, 18) { finish() })
        bar.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        col.addView(bar, lp(-1, -2))

        titleView = tv("登录", 30f, C.text, bold = true).apply {
            layoutParams = lp(-2, -2).also { it.topMargin = dp(16) }
        }
        col.addView(titleView)

        subView = tv("用邮箱验证码或密码登录", 13f, C.text3).apply {
            layoutParams = lp(-2, -2).also { it.topMargin = dp(6) }
        }
        col.addView(subView)

        tabs = SegmentedTabs(this, arrayOf("验证码登录", "密码登录")).apply {
            layoutParams = lp(-1, dp(46)).also { it.topMargin = dp(18) }
            onSelect = { i ->
                mode = if (i == 0) Mode.LOGIN_CODE else Mode.LOGIN_PWD
                render()
            }
        }
        col.addView(tabs)

        form = vcol().apply { layoutParams = lp(-1, -2).also { it.topMargin = dp(18) } }
        col.addView(form)

        sv.addView(col)
        root.addView(sv, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        render()
    }

    // ---------------------------------------------------------------- 渲染

    private fun render() {
        titleView.text = when (mode) {
            Mode.LOGIN_CODE, Mode.LOGIN_PWD -> "登录"
            Mode.REGISTER -> "注册"
            Mode.RESET -> "重设密码"
        }
        subView.text = when (mode) {
            Mode.LOGIN_CODE -> "验证码会发到你的邮箱"
            Mode.LOGIN_PWD -> "连续输错会临时锁定账号"
            Mode.REGISTER -> "注册后就能发布和下载技能"
            Mode.RESET -> "通过邮箱验证码重设密码"
        }

        tabs.visibility = if (mode == Mode.LOGIN_CODE || mode == Mode.LOGIN_PWD) View.VISIBLE else View.GONE
        if (tabs.visibility == View.VISIBLE) {
            tabs.select(if (mode == Mode.LOGIN_CODE) 0 else 1)
        }

        form.removeAllViews()
        emailEt = null; codeEt = null; pwdEt = null; nickEt = null; codeBtn = null; submitBtn = null

        form.addView(label("邮箱"))
        val emailField = field("you@example.com", InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        form.addView(emailField, lp(-1, dp(52)))
        emailEt = emailField

        when (mode) {
            Mode.LOGIN_CODE, Mode.REGISTER, Mode.RESET -> {
                form.addView(label("邮箱验证码"))
                val row = hrow()
                val et = field("6 位数字", InputType.TYPE_CLASS_NUMBER)
                codeEt = et
                row.addView(et, LinearLayout.LayoutParams(0, dp(52), 1f))
                val btn = tv("获取验证码", 13f, C.primaryInk, bold = true).apply {
                    gravity = Gravity.CENTER
                    background = roundBg(C.primarySoft, 26)
                    isClickable = true
                    setOnClickListener { sendCode() }
                    pressable(scale = 0.94f, radiusDp = 26f)
                }
                codeBtn = btn
                row.addView(btn, LinearLayout.LayoutParams(dp(112), dp(52)).also { it.leftMargin = dp(10) })
                form.addView(row, lp(-1, -2))
            }
            Mode.LOGIN_PWD -> {
                form.addView(label("密码"))
                pwdEt = field("输入密码", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
                form.addView(pwdEt, lp(-1, dp(52)))
            }
            else -> {}
        }

        if (mode == Mode.REGISTER) {
            form.addView(label("昵称"))
            nickEt = field("别人看到的名字", InputType.TYPE_CLASS_TEXT)
            form.addView(nickEt, lp(-1, dp(52)))
        }
        if (mode == Mode.RESET) {
            form.addView(label("新密码"))
            pwdEt = field("至少 8 位", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
            form.addView(pwdEt, lp(-1, dp(52)))
        }

        val action = when (mode) {
            Mode.LOGIN_CODE, Mode.LOGIN_PWD -> "登录"
            Mode.REGISTER -> "注册并登录"
            Mode.RESET -> "重设并登录"
        }
        val btn = primaryBtn(this, action, 52) { submit() }
        btn.layoutParams = lp(-1, dp(52)).also { it.topMargin = dp(22) }
        submitBtn = btn
        form.addView(btn)

        val links = hrow().apply {
            gravity = Gravity.CENTER
            layoutParams = lp(-1, -2).also { it.topMargin = dp(18) }
        }
        when (mode) {
            Mode.LOGIN_CODE, Mode.LOGIN_PWD -> {
                links.addView(link("注册新账号") { mode = Mode.REGISTER; render() })
                links.addView(tv("·", 13f, C.text3).apply {
                    layoutParams = lp(-2, -2).also { it.leftMargin = dp(10); it.rightMargin = dp(10) }
                })
                links.addView(link("忘记密码") { mode = Mode.RESET; render() })
            }
            else -> links.addView(link("返回登录") { mode = Mode.LOGIN_CODE; render() })
        }
        form.addView(links)
    }

    private fun label(text: String): TextView = tv(text, 12.5f, C.text2).apply {
        layoutParams = lp(-2, -2).also { it.topMargin = dp(14); it.bottomMargin = dp(7) }
    }

    private fun field(hint: String, inputType: Int): EditText {
        val e = EditText(this).apply {
            this.hint = hint
            this.inputType = inputType
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(C.text)
            setHintTextColor(C.text3)
            setPadding(dp(16), 0, dp(16), 0)
            background = roundBg(C.card, 14)
            includeFontPadding = false
            isSingleLine = true
            layoutParams = lp(-1, dp(52))
        }
        return e
    }

    private fun link(text: String, onTap: () -> Unit): TextView =
        tv(text, 13f, C.primaryInk, bold = true).apply {
            isClickable = true
            setOnClickListener { onTap() }
        }

    // ---------------------------------------------------------------- 逻辑

    private fun currentEmail(): String = emailEt?.text?.toString()?.trim() ?: ""

    private fun sendCode() {
        val email = currentEmail()
        if (!email.contains("@")) {
            toast("请先填邮箱")
            return
        }
        val scene = when (mode) {
            Mode.REGISTER -> "register"
            Mode.RESET -> "reset"
            else -> "login"
        }
        lifecycleScope.launch {
            try {
                val j = Api.post("/auth/code", JSONObject().put("email", email).put("scene", scene))
                // 生产环境 debugCode 为 JSON null；optString 会把它转成字符串 "null"，
                // 导致验证码框被填入 "null" 并误提示“已填入调试验证码”。用 s() 统一把 null 当空串。
                val debug = j.s("debugCode")
                if (debug.isNotBlank()) {
                    codeEt?.setText(debug)
                    toast("已填入调试验证码")
                } else {
                    toast("验证码已发送")
                }
                startCountdown()
            } catch (e: Throwable) {
                onApiError(e)
            }
        }
    }

    private fun startCountdown() {
        countdown?.cancel()
        codeBtn?.isEnabled = false
        countdown = object : CountDownTimer(60_000, 1000) {
            override fun onTick(ms: Long) {
                codeBtn?.text = "${ms / 1000}s"
                codeBtn?.setTextColor(C.text3)
            }

            override fun onFinish() {
                codeBtn?.text = "获取验证码"
                codeBtn?.isEnabled = true
                codeBtn?.setTextColor(C.primaryInk)
            }
        }.start()
    }

    private fun submit() {
        val email = currentEmail()
        if (!email.contains("@")) {
            toast("请填正确的邮箱")
            submitBtn?.shake()
            return
        }
        lifecycleScope.launch {
            try {
                val auth: JSONObject = when (mode) {
                    Mode.LOGIN_CODE -> {
                        val code = codeEt?.text?.toString()?.trim() ?: ""
                        if (code.isBlank()) { toast("请填验证码"); submitBtn?.shake(); return@launch }
                        Api.post("/auth/login/code", JSONObject().put("email", email).put("code", code))
                    }
                    Mode.LOGIN_PWD -> {
                        val pwd = pwdEt?.text?.toString() ?: ""
                        if (pwd.isBlank()) { toast("请填密码"); submitBtn?.shake(); return@launch }
                        Api.post("/auth/login/password", JSONObject().put("email", email).put("password", pwd))
                    }
                    Mode.REGISTER -> {
                        val code = codeEt?.text?.toString()?.trim() ?: ""
                        val nick = nickEt?.text?.toString()?.trim() ?: ""
                        if (code.isBlank()) { toast("请填验证码"); submitBtn?.shake(); return@launch }
                        if (nick.isBlank()) { toast("请填昵称"); submitBtn?.shake(); return@launch }
                        Api.post(
                            "/auth/register",
                            JSONObject().put("email", email).put("code", code).put("nickname", nick)
                        )
                    }
                    Mode.RESET -> {
                        val code = codeEt?.text?.toString()?.trim() ?: ""
                        val pwd = pwdEt?.text?.toString() ?: ""
                        if (code.isBlank()) { toast("请填验证码"); submitBtn?.shake(); return@launch }
                        if (pwd.length < 8) { toast("新密码至少 8 位"); submitBtn?.shake(); return@launch }
                        Api.post(
                            "/auth/password/reset",
                            JSONObject().put("email", email).put("code", code).put("newPassword", pwd)
                        )
                    }
                }
                Session.saveAuth(auth)
                toast(if (mode == Mode.REGISTER) "注册成功" else "登录成功")
                // 先把首页收拢到栈底，再压入目标详情：登录前拦截自哪个技能，登录后就回到哪个技能
                startActivity(Intent(this@LoginActivity, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                })
                redirectSkillId?.let {
                    startActivity(Intent(this@LoginActivity, DetailActivity::class.java).putExtra("id", it))
                }
                finish()
            } catch (e: Throwable) {
                submitBtn?.shake()
                onApiError(e)
            }
        }
    }

    override fun onDestroy() {
        countdown?.cancel()
        super.onDestroy()
    }
}
