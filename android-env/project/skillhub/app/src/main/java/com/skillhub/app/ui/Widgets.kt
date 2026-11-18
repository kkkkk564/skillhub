package com.skillhub.app.ui

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.skillhub.app.net.Skill
import com.skillhub.app.util.Time

// ---------------------------------------------------------------- 基础小件

fun Context.roundBtn(
    ico: Ico,
    sizeDp: Int = 42,
    iconDp: Int = 19,
    bg: Int = C.soft,
    tint: Int = C.text,
    onClick: (() -> Unit)? = null,
): FrameLayout {
    val f = FrameLayout(this).apply {
        layoutParams = lp(dp(sizeDp), dp(sizeDp))
        background = ovalBg(bg)
    }
    val v = IconView(this, ico, iconDp, tint)
    f.addView(v, FrameLayout.LayoutParams(dp(iconDp), dp(iconDp), Gravity.CENTER))
    if (onClick != null) {
        f.isClickable = true
        f.setOnClickListener { onClick() }
    }
    return f
}

fun Context.dot(sizeDp: Int = 6, color: Int = C.danger): View = View(this).apply {
    layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
    background = ovalBg(color)
}

fun Context.hline(topDp: Int = 11, bottomDp: Int = 11): View = View(this).apply {
    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        .also { it.topMargin = dp(topDp); it.bottomMargin = dp(bottomDp) }
    setBackgroundColor(C.line)
}

fun Context.chip(text: String, selected: Boolean = false, h: Int = 32, onTap: (() -> Unit)? = null): TextView {
    return TextView(this).apply {
        this.text = text
        setTextColor(if (selected) C.white else C.text2)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        includeFontPadding = false
        gravity = Gravity.CENTER
        setPadding(dp(13), 0, dp(13), 0)
        background = roundBg(if (selected) C.text else C.card, h / 2f)
        layoutParams = lp(ViewGroup.LayoutParams.WRAP_CONTENT, dp(h))
        if (onTap != null) {
            isClickable = true
            setOnClickListener { onTap() }
        }
    }
}

fun Context.tagChip(text: String, h: Int = 24): TextView = TextView(this).apply {
    this.text = text
    setTextColor(C.text2)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
    includeFontPadding = false
    gravity = Gravity.CENTER
    setPadding(dp(9), 0, dp(9), 0)
    background = roundBg(C.chipBg, h / 2f)
    layoutParams = lp(ViewGroup.LayoutParams.WRAP_CONTENT, dp(h))
}

fun Context.badge(text: String, ink: Int, soft: Int): TextView = TextView(this).apply {
    this.text = text
    setTextColor(ink)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
    includeFontPadding = false
    gravity = Gravity.CENTER
    setPadding(dp(9), 0, dp(9), 0)
    background = roundBg(soft, 9)
    minHeight = dp(18)
}

data class StatusStyle(val label: String, val ink: Int, val soft: Int)

fun statusStyle(status: String): StatusStyle = when (status) {
    "published" -> StatusStyle("已上架", C.okInk, C.okSoft)
    "pending" -> StatusStyle("待审核", C.warnInk, C.warnSoft)
    "rejected" -> StatusStyle("未通过", C.dangerInk, C.dangerSoft)
    "taken_down" -> StatusStyle("已下架", C.grayInk, C.graySoft)
    else -> StatusStyle("已删除", C.grayInk, C.graySoft)
}

fun Context.statusBadge(status: String): TextView {
    val s = statusStyle(status)
    return badge(s.label, s.ink, s.soft)
}

/** 首字方块（技能图标） */
fun Context.skillSquare(name: String, colorHex: String? = null, sizeDp: Int = 32): FrameLayout {
    val col = try {
        if (colorHex != null) Color.parseColor(colorHex) else C.of(name)
    } catch (e: Exception) {
        C.of(name)
    }
    val f = FrameLayout(this).apply {
        layoutParams = lp(dp(sizeDp), dp(sizeDp))
        background = roundBg(C.tint(col, 0.14f), (sizeDp * 0.34f))
    }
    f.addView(TextView(this).apply {
        text = name.take(1)
        setTextColor(col)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeDp * 0.42f)
        setTypeface(typeface, Typeface.BOLD)
        includeFontPadding = false
        gravity = Gravity.CENTER
    }, FrameLayout.LayoutParams(dp(sizeDp), dp(sizeDp), Gravity.CENTER))
    return f
}

/** 圆形头像：色块 + 昵称首字 */
fun Context.avatar(name: String, colorHex: String? = null, sizeDp: Int = 42): FrameLayout {
    val col = try {
        if (colorHex != null) Color.parseColor(colorHex) else C.of(name)
    } catch (e: Exception) {
        C.of(name)
    }
    val f = FrameLayout(this).apply {
        layoutParams = lp(dp(sizeDp), dp(sizeDp))
        background = ovalBg(col)
    }
    f.addView(TextView(this).apply {
        text = name.take(1)
        setTextColor(C.white)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeDp * 0.42f)
        setTypeface(typeface, Typeface.BOLD)
        includeFontPadding = false
        gravity = Gravity.CENTER
    }, FrameLayout.LayoutParams(dp(sizeDp), dp(sizeDp), Gravity.CENTER))
    return f
}

// ---------------------------------------------------------------- 技能卡片

class SkillCardView(c: Context) : LinearLayout(c) {

    private val ctx: Context get() = context

    init {
        orientation = VERTICAL
        background = roundBg(C.card, 18)
        elevation = 0f
        setPadding(dp(16), dp(16), dp(16), dp(16))
    }

    fun bind(s: Skill, showStatus: Boolean = false, subLine: String? = null) {
        removeAllViews()

        val row = ctx.hrow()
        row.addView(ctx.skillSquare(s.name, null, 32))
        row.addView(View(ctx).apply { layoutParams = lp(dp(10), dp(1)) })

        val nameTv = ctx.tv(s.name, 16f, C.text, bold = true, maxLines = 1)
        row.addView(nameTv, lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        row.addView(ctx.tv("v" + s.version, 10.5f, C.text3).apply {
            layoutParams = lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).also { it.leftMargin = dp(6) }
        })
        row.addView(View(ctx).apply { layoutParams = lp(0, 1, 1f) })

        if (showStatus) {
            row.addView(ctx.statusBadge(s.status))
        } else {
            row.addView(ctx.tv(Time.rel(s.updatedAt.ifEmpty { s.createdAt }), 12f, C.text3))
        }
        addView(row, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        addView(ctx.hline(11, 11))

        val desc = ctx.tv(s.description, 14.5f, C.body, maxLines = 3, lineHeightDp = 22)
        addView(desc, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val foot = ctx.hrow().apply {
            layoutParams = lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .also { it.topMargin = dp(10) }
        }
        foot.addView(View(ctx).apply { layoutParams = lp(0, 1, 1f) })
        val meta = subLine ?: (s.author.nickname + " · " + s.useCount + " 次使用")
        foot.addView(ctx.tv(meta, 11.5f, C.text3, maxLines = 1))
        addView(foot, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }
}

// ---------------------------------------------------------------- 底部胶囊导航

class NavPill(c: Context) : LinearLayout(c) {

    private val ctx: Context get() = context

    var onSelect: ((Int) -> Unit)? = null
    private var active = 0
    private val items = listOf("发现" to Ico.COMPASS, "我的" to Ico.PERSON)
    private val icons = ArrayList<IconView>()
    private val labels = ArrayList<TextView>()
    private var colorAnimator: ValueAnimator? = null
    private val argb = ArgbEvaluator()

    init {
        orientation = HORIZONTAL
        background = roundBg(C.card, 29, 1, C.hairline)
        elevation = 0f
        layoutParams = FrameLayout.LayoutParams(dp(180), dp(58), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            .also { it.bottomMargin = dp(20) }
        build()
    }

    private fun build() {
        removeAllViews()
        icons.clear()
        labels.clear()
        for ((i, item) in items.withIndex()) {
            val col = if (i == active) C.text else C.text3
            val cell = LinearLayout(ctx).apply {
                orientation = VERTICAL
                // 上下都不留 padding：靠 gravity=CENTER 让「图标 + 文字」这一组整体垂直居中。
                // 之前这里写了 dp(11) 的上内边距，会把整组往下压 5.5dp，看起来就是偏下。
                gravity = Gravity.CENTER
                isClickable = true
            }
            val icon = IconView(ctx, item.second, 23, col)
            val label = TextView(ctx).apply {
                text = item.first
                setTextColor(col)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                includeFontPadding = false
                gravity = Gravity.CENTER
                layoutParams = lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .also { it.topMargin = dp(4) }
            }
            cell.addView(icon)
            cell.addView(label)
            cell.setOnClickListener {
                if (active != i) {
                    active = i
                    tintTo(i)
                    onSelect?.invoke(i)
                }
            }
            icons.add(icon)
            labels.add(label)
            addView(cell, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        }
    }

    /** 选中色用 200ms 渐变过去，配合页面切换，导航不会「啪」地跳色。 */
    private fun tintTo(target: Int) {
        colorAnimator?.cancel()
        val start = IntArray(icons.size) { icons[it].tint }
        val end = IntArray(icons.size) { if (it == target) C.text else C.text3 }
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 200L
            interpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
            addUpdateListener { va ->
                val f = va.animatedValue as Float
                for (j in icons.indices) {
                    val color = argb.evaluate(f, start[j], end[j]) as Int
                    icons[j].tint = color
                    icons[j].invalidate()
                    labels[j].setTextColor(color)
                }
            }
        }
        colorAnimator = animator
        animator.start()
    }

    fun setActive(i: Int) {
        if (active == i) return
        active = i
        tintTo(i)
    }
}

fun Context.fab(iconDp: Int = 25, sizeDp: Int = 58, onClick: () -> Unit): FrameLayout {
    val f = FrameLayout(this).apply {
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(C.primary)
        }
        elevation = 0f
        layoutParams = FrameLayout.LayoutParams(dp(sizeDp), dp(sizeDp), Gravity.BOTTOM or Gravity.END)
            .also { it.rightMargin = dp(20); it.bottomMargin = dp(20) }
        isClickable = true
        setOnClickListener { onClick() }
    }
    f.addView(IconView(this, Ico.PLUS, iconDp, C.white), FrameLayout.LayoutParams(dp(iconDp), dp(iconDp), Gravity.CENTER))
    return f
}
