package com.skillhub.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * 联系作者 / 联系管理员的统一邮箱卡。
 * 只做展示与复制，不提供 mailto，避免把邮箱交给第三方邮件客户端解析。
 */
object ContactDialog {

    fun show(
        ctx: Context,
        title: String,
        subtitle: String,
        name: String,
        colorHex: String = "#5B8DEF",
        source: String? = null,
        email: String,
        avatarName: String = name,
        emailLabel: String = "作者邮箱",
        footer: String? = null,
    ) {
        val col = ctx.vcol()

        col.addView(ctx.tv(title, 17.5f, C.text, bold = true))
        col.addView(ctx.tv(subtitle, 12f, C.text3).also {
            it.layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(6) }
            it.setLineSpacing(dp(3).toFloat(), 1f)
        })

        val head = ctx.hrow().also {
            it.layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(16) }
        }
        head.addView(ctx.avatar(avatarName, colorHex, 40))
        val who = ctx.vcol().also { it.setPadding(dp(12), 0, 0, 0) }
        who.addView(ctx.tv(name, 15f, C.text, bold = true))
        if (source != null) {
            who.addView(ctx.tv(source, 11.5f, C.text3).also {
                it.layoutParams = lp(-2, -2).also { p -> p.topMargin = dp(3) }
            })
        }
        head.addView(who, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(head)

        val hasEmail = email.isNotBlank()
        val emailBox = ctx.vcol().also {
            it.background = roundBg(C.soft, 14)
            it.setPadding(dp(14), dp(12), dp(14), dp(12))
            it.layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(16) }
            it.isClickable = hasEmail
            it.pressable(scale = 1f, radiusDp = 14f)
        }
        emailBox.addView(ctx.tv(emailLabel, 10.5f, C.text3))
        val emailRow = ctx.hrow().also {
            it.layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(4) }
        }
        emailRow.addView(ctx.tv(if (hasEmail) email else "作者未留下可联系邮箱", 15f,
            if (hasEmail) C.text else C.text3, bold = hasEmail, maxLines = 1).also {
            it.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        if (hasEmail) {
            emailRow.addView(IconView(ctx, Ico.COPY, 17, C.primaryInk).also {
                it.layoutParams = lp(dp(20), dp(20)).also { p -> p.leftMargin = dp(8) }
            })
        }
        emailBox.addView(emailRow)
        col.addView(emailBox)

        val copyBtn = ctx.tv(if (hasEmail) "复制邮箱" else "暂无可复制邮箱", 14.5f,
            if (hasEmail) C.white else C.text3, bold = true).also {
            it.gravity = Gravity.CENTER
            it.background = roundBg(if (hasEmail) C.primary else C.graySoft, 24)
            it.isClickable = hasEmail
            it.layoutParams = lp(-1, dp(48)).also { p -> p.topMargin = dp(14) }
            it.pressable(scale = 0.97f, ink = if (hasEmail) Ink.onDark else Ink.neutral, radiusDp = 24f)
        }
        col.addView(copyBtn)

        col.addView(ctx.tv(
            footer ?: "邮箱由作者注册时提供，仅用于技术交流；请勿骚扰或用于营销。",
            10.5f, C.text3,
        ).also {
            it.layoutParams = lp(-1, -2).also { p -> p.topMargin = dp(14) }
            it.setLineSpacing(dp(3).toFloat(), 1f)
        })

        fun copy() {
            if (!hasEmail) return
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("邮箱", email))
            Toast.makeText(ctx, "邮箱已复制", Toast.LENGTH_SHORT).show()
            copyBtn.text = "✓ 邮箱已复制"
            copyBtn.background = roundBg(C.ok, 24)
            copyBtn.postDelayed({
                copyBtn.text = "复制邮箱"
                copyBtn.background = roundBg(C.primary, 24)
            }, 1500)
        }
        if (hasEmail) {
            copyBtn.setOnClickListener { copy() }
            emailBox.setOnClickListener { copy() }
        }

        Dlg.builder(ctx)
            .setView(col)
            .setNegativeButton("关闭", null)
            .show()
    }
}
