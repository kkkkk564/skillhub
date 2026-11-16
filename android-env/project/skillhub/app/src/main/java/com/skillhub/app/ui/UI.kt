package com.skillhub.app.ui

import android.content.Context
import android.content.res.Resources
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import java.security.MessageDigest

private val DM = Resources.getSystem().displayMetrics

/** dp -> px */
fun dp(v: Number): Int = (v.toFloat() * DM.density + 0.5f).toInt()

/** sp 数值（配合 setTextSize(TypedValue.COMPLEX_UNIT_SP, ...)） */
fun sp(v: Number): Float = v.toFloat()

object C {
    val bg = Color.parseColor("#F4F5F7")
    val card = Color.WHITE
    val text = Color.parseColor("#14161A")
    val text2 = Color.parseColor("#6B7280")
    val text3 = Color.parseColor("#9CA3AF")
    val line = Color.parseColor("#EDEFF2")
    val soft = Color.parseColor("#F1F2F5")
    /** 分段控件轨道 / 页底色上要能看见的浅灰块 */
    val track = Color.parseColor("#E8EAEE")
    /** 标签 chip（在页底色与白卡片上都可见） */
    val chipBg = Color.parseColor("#EBEDF1")
    /** 悬浮组件的发丝描边（代替 elevation 阴影） */
    val hairline = Color.parseColor("#E2E5EB")
    val primary = Color.parseColor("#4F46E5")
    val primaryDark = Color.parseColor("#4338CA")
    val primarySoft = Color.parseColor("#EEF0FF")
    val danger = Color.parseColor("#EF4444")
    val dangerSoft = Color.parseColor("#FDECEA")
    val dangerInk = Color.parseColor("#B42318")
    val warn = Color.parseColor("#F59E0B")
    val warnSoft = Color.parseColor("#FDF3E1")
    val warnInk = Color.parseColor("#B4740B")
    val ok = Color.parseColor("#22C55E")
    val okSoft = Color.parseColor("#E8F8EE")
    val okInk = Color.parseColor("#16794A")
    val graySoft = Color.parseColor("#EFF1F4")
    val grayInk = Color.parseColor("#4B5563")
    val body = Color.parseColor("#373C44")
    val white = Color.WHITE

    val palette = intArrayOf(
        0xFF5B8DEF.toInt(), 0xFFF2994A.toInt(), 0xFF27AE60.toInt(), 0xFFEB5757.toInt(),
        0xFF9B51E0.toInt(), 0xFF2D9CDB.toInt(), 0xFFF2C94C.toInt(), 0xFF219653.toInt(),
        0xFFE07A5F.toInt(), 0xFF6C6CE5.toInt()
    )

    /** 与后端 Avatars.java 一致的取色：SHA-256(name)[0] % 10 */
    fun of(name: String): Int {
        val d = MessageDigest.getInstance("SHA-256").digest(name.toByteArray(Charsets.UTF_8))
        return palette[(d[0].toInt() and 0xFF) % palette.size]
    }

    /** 白色混色，模拟 14% 透明底 */
    fun tint(color: Int, alpha: Float = 0.14f): Int {
        val r = (255 + (Color.red(color) - 255) * alpha).toInt()
        val g = (255 + (Color.green(color) - 255) * alpha).toInt()
        val b = (255 + (Color.blue(color) - 255) * alpha).toInt()
        return Color.rgb(r, g, b)
    }
}

fun roundBg(color: Int, radiusDp: Number, strokeDp: Number = 0, strokeColor: Int = 0): GradientDrawable {
    val g = GradientDrawable()
    g.cornerRadius = dpf(radiusDp)
    g.setColor(color)
    if (strokeDp.toInt() > 0) g.setStroke(dp(strokeDp), strokeColor)
    return g
}

fun dpf(v: Number): Float = v.toFloat() * DM.density

fun ovalBg(color: Int): GradientDrawable {
    val g = GradientDrawable()
    g.shape = GradientDrawable.OVAL
    g.setColor(color)
    return g
}

fun Context.textSizeOf(v: Number): Float = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_SP, v.toFloat(), resources.displayMetrics
)

fun Context.tv(
    s: CharSequence = "",
    size: Number = 14.5f,
    color: Int = C.text,
    bold: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
    lineHeightDp: Number? = null,
): TextView = TextView(this).apply {
    text = s
    setTextColor(color)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, size.toFloat())
    if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    this.maxLines = maxLines
    ellipsize = if (maxLines != Int.MAX_VALUE) TextUtils.TruncateAt.END else null
    includeFontPadding = false
    if (lineHeightDp != null) {
        setLineSpacing(dpf(lineHeightDp.toFloat()) - textSize, 1f)
    }
}

fun lp(
    w: Int, h: Int, weight: Float = 0f,
    l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0
): LinearLayout.LayoutParams {
    val p = LinearLayout.LayoutParams(w, h)
    p.weight = weight
    p.setMargins(l, t, r, b)
    return p
}

fun ViewGroup.vspacer(h: Int = 0, weight: Float = 0f): View =
    View(context).apply { layoutParams = lp(ViewGroup.LayoutParams.MATCH_PARENT, h, weight) }

fun ViewGroup.hspacer(w: Int = 0, weight: Float = 0f): View =
    View(context).apply { layoutParams = lp(w, ViewGroup.LayoutParams.MATCH_PARENT, weight) }

fun View.margins(l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0) {
    val p = layoutParams
    if (p is ViewGroup.MarginLayoutParams) {
        p.setMargins(l, t, r, b)
        layoutParams = p
    }
}

fun Context.vcol(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

fun Context.hrow(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
}

fun Context.cardBox(radiusDp: Number = 18, elevationDp: Number = 0, padDp: Int = 0): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = roundBg(C.card, radiusDp)
        elevation = dpf(elevationDp)
        setPadding(padDp, padDp, padDp, padDp)
    }

