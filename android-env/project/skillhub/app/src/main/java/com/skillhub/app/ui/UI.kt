package com.skillhub.app.ui

import android.content.Context
import android.content.res.Resources
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import java.security.MessageDigest

private val DM = Resources.getSystem().displayMetrics

/** dp -> px */
fun dp(v: Number): Int = (v.toFloat() * DM.density + 0.5f).toInt()

/**
 * 全局色板：浅色 / 深色双表，单一色源。
 * 全部界面由代码构建 View，颜色只从这里取；切换主题时 [applyTheme] 一次性换表，
 * 随后 AppCompat DayNight 触发全栈 recreate，重建的 View 自然拿到新色。
 * 深色由浅色同色相推导：冷灰轴（蓝相 ≈220°）+ 靛蓝提亮一档，不引入新色相。
 */
object C {
    var isDark = false
        private set

    var bg = 0; var card = 0; var text = 0; var text2 = 0; var text3 = 0
    var line = 0; var soft = 0; var track = 0; var chipBg = 0; var hairline = 0
    var primary = 0; var primaryDark = 0; var primarySoft = 0; var primaryInk = 0
    // 底部导航：浅色沿用旧值，深色按 2.1.3 方案 B（月光白胶囊）
    var navPill = 0; var navPillInk = 0; var navPillLabel = 0; var navInactive = 0
    var danger = 0; var dangerSoft = 0; var dangerInk = 0
    var warn = 0; var warnSoft = 0; var warnInk = 0
    var ok = 0; var okSoft = 0; var okInk = 0
    var graySoft = 0; var grayInk = 0
    var body = 0; var codeBg = 0; var toastInk = 0; var segThumb = 0; var emptyIcon = 0
    // Markdown 代码高亮的 token 色：按“关键字/字符串/数字/注释/类型/函数/标签/属性”分组
    var codeKeyword = 0; var codeString = 0; var codeNumber = 0; var codeComment = 0
    var codeType = 0; var codeFunc = 0; var codeTag = 0; var codeAttr = 0
    val white = Color.WHITE

    init { applyTheme(false) }

    private fun p(hex: String) = Color.parseColor(hex)

    /** 换表。必须在任何 Activity 建 View 之前调用（App.onCreate / 切换时）。 */
    fun applyTheme(dark: Boolean) {
        isDark = dark
        if (!dark) {
            bg = p("#F4F5F7"); card = Color.WHITE; text = p("#14161A")
            text2 = p("#6B7280"); text3 = p("#767E8B")
            line = p("#EDEFF2"); soft = p("#F1F2F5"); track = p("#E8EAEE")
            chipBg = p("#EBEDF1"); hairline = p("#E2E5EB")
            primary = p("#4F46E5"); primaryDark = p("#4338CA")
            primarySoft = p("#EEF0FF"); primaryInk = p("#4F46E5")
            navPill = primarySoft; navPillInk = primaryInk; navPillLabel = primaryDark; navInactive = text2
            danger = p("#EF4444"); dangerSoft = p("#FDECEA"); dangerInk = p("#B42318")
            warn = p("#F59E0B"); warnSoft = p("#FDF3E1"); warnInk = p("#B4740B")
            ok = p("#22C55E"); okSoft = p("#E8F8EE"); okInk = p("#16794A")
            graySoft = p("#EFF1F4"); grayInk = p("#4B5563")
            body = p("#373C44"); codeBg = p("#F1F2F5"); toastInk = Color.WHITE
            segThumb = Color.WHITE; emptyIcon = p("#C7CBD3")
            codeKeyword = p("#6D28D9"); codeString = p("#0F766E"); codeNumber = p("#B45309")
            codeComment = p("#8A94A6"); codeType = p("#1D4ED8"); codeFunc = p("#C2410C")
            codeTag = p("#BE123C"); codeAttr = p("#0369A1")
        } else {
            bg = p("#0F1216"); card = p("#191D24"); text = p("#F2F4F8")
            text2 = p("#A7AFBC"); text3 = p("#7E8794")
            line = p("#252B34"); soft = p("#222731"); track = p("#2A303B")
            chipBg = p("#262C36"); hairline = p("#313845")
            primary = p("#655CE8"); primaryDark = p("#ABA4F6")
            primarySoft = p("#272C50"); primaryInk = p("#ABA4F6")
            // 方案 B：近白胶囊 + 深墨字，选中态 14.45:1
            navPill = p("#E8EBF2"); navPillInk = p("#171B23"); navPillLabel = p("#171B23"); navInactive = p("#A9B1BF")
            danger = p("#FF6B61"); dangerSoft = p("#341C1A"); dangerInk = p("#FFA79F")
            warn = p("#FFB224"); warnSoft = p("#33270F"); warnInk = p("#FFD076")
            ok = p("#3FDB7A"); okSoft = p("#122B1D"); okInk = p("#8CEEB2")
            graySoft = p("#262B33"); grayInk = p("#A8B0BD")
            body = p("#C6CCD6"); codeBg = p("#222731"); toastInk = p("#0F1216")
            segThumb = p("#3A4150"); emptyIcon = p("#4A5261")
            codeKeyword = p("#C4B5FD"); codeString = p("#5EEAD4"); codeNumber = p("#FBBF24")
            codeComment = p("#7E8794"); codeType = p("#93C5FD"); codeFunc = p("#FDBA74")
            codeTag = p("#FDA4AF"); codeAttr = p("#7DD3FC")
        }
    }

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

    /** 14% 混色底：浅色向白混、深色向卡片色混，两主题都成立 */
    fun tint(color: Int, alpha: Float = 0.14f): Int {
        val base = if (isDark) card else Color.WHITE
        val r = (Color.red(base) + (Color.red(color) - Color.red(base)) * alpha).toInt()
        val g = (Color.green(base) + (Color.green(color) - Color.green(base)) * alpha).toInt()
        val b = (Color.blue(base) + (Color.blue(color) - Color.blue(base)) * alpha).toInt()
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

fun Context.vcol(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

fun Context.hrow(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
}