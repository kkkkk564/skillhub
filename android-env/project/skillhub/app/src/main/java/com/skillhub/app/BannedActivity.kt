package com.skillhub.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import com.skillhub.app.ui.BaseActivity
import com.skillhub.app.ui.C
import com.skillhub.app.ui.dp
import com.skillhub.app.ui.lp
import com.skillhub.app.ui.primaryBtn
import com.skillhub.app.ui.roundBg
import com.skillhub.app.ui.tv
import com.skillhub.app.ui.vcol

/** 被封禁账号的专用提示页：不再停留在旧页面，也不显示容易误解的“登录已过期”。 */
class BannedActivity : BaseActivity() {

    companion object {
        const val ADMIN_EMAIL = "2630307115@qq.com"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(C.bg)
        }
        val col = vcol().apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(28), dp(24), dp(32))
        }
        scroll.addView(
            col,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        setContentView(scroll)

        val icon = tv("!", 34f, C.dangerInk, bold = true).apply {
            gravity = Gravity.CENTER
            background = roundBg(C.dangerSoft, 38f)
        }
        col.addView(icon, lp(dp(76), dp(76)))

        col.addView(tv("账号已被封禁", 28f, C.text, bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(20), 0, 0)
        })

        col.addView(tv(
            "该账号已被管理员封禁，暂时无法登录、发布或互动。",
            14f, C.text2, maxLines = 3, lineHeightDp = 22
        ).apply {
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(10), dp(8), 0)
        })

        val card = vcol().apply {
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = roundBg(C.card, 18f)
            isClickable = true
            setOnClickListener { copyEmail() }
        }
        card.addView(tv("管理员邮箱", 12.5f, C.text3))
        card.addView(tv(ADMIN_EMAIL, 19f, C.primaryInk, bold = true).apply {
            setPadding(0, dp(6), 0, dp(4))
        })
        card.addView(tv("点击复制邮箱", 11.5f, C.text3))
        col.addView(card, lp(-1, -2).also { it.topMargin = dp(24) })

        col.addView(primaryBtn(this, "复制管理员邮箱") { copyEmail() }, lp(-1, -2).also {
            it.topMargin = dp(24)
        })

        val back = tv("返回登录", 15f, C.text2, bold = true).apply {
            gravity = Gravity.CENTER
            background = roundBg(C.track, 26f)
            isClickable = true
            setOnClickListener {
                startActivity(Intent(this@BannedActivity, LoginActivity::class.java))
                finish()
            }
        }
        col.addView(back, lp(-1, dp(50)).also { it.topMargin = dp(12) })

        col.addView(tv(
            "如果认为封禁有误，请通过上方邮箱联系管理员申诉。",
            12f, C.text3, maxLines = 2, lineHeightDp = 19
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, 0)
        })
    }

    private fun copyEmail() {
        val cm = getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText("管理员邮箱", ADMIN_EMAIL))
        toast("管理员邮箱已复制")
    }
}
