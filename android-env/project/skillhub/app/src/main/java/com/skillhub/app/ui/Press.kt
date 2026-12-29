package com.skillhub.app.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 「墨落纸面」统一点击反馈。
 *
 * 纪律：不加阴影、一主一辅（墨晕 + 微形变）、快进快回（80ms 按下 / 260ms 回弹）、
 * 颜色即语义（靛蓝常规 / 白深底 / 红危险 / 琥珀待办）。
 * 系统开启「移除动画」时全部降级为无动画。
 */
object Motion {
    const val RELEASE_MS = 260L
    const val MORPH_MS = 200L
    const val RIPPLE_MS = 450L
    const val STAGGER_MS = 40L
    const val STAGGER_CAP = 8

    /** 回弹：约 4% 过冲 */
    val spring = PathInterpolator(0.34f, 1.4f, 0.64f, 1f)

    /** 渐变：与 NavPill 现有缓动同源 */
    val smooth = PathInterpolator(0.22f, 1f, 0.36f, 1f)

    fun reduced(ctx: android.content.Context): Boolean = try {
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    } catch (_: Throwable) {
        false
    }

    fun withAlpha(color: Int, alpha: Float): Int =
        Color.argb((alpha * 255).toInt().coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}

/** 墨晕颜色：常规靛蓝 12%、深底白 30%、危险红 12%、琥珀 14% */
object Ink {
    // getter：切主题后 C 换表，墨晕颜色须随之重算，不能类加载时缓存
    val primary get() = Motion.withAlpha(C.primary, 0.12f)
    val onDark = Motion.withAlpha(Color.WHITE, 0.30f)
    val danger get() = Motion.withAlpha(C.danger, 0.12f)
    val warn get() = Motion.withAlpha(C.warn, 0.14f)
    val neutral get() = Motion.withAlpha(C.text, 0.08f)
}

/**
 * 给任意 View 挂上「按压缩放 + 圆角裁剪墨晕」。
 * 不消费触摸事件，原有 OnClickListener 照常工作；scale=1 时只有墨晕（列表行/弹窗按钮）。
 */
@SuppressLint("ClickableViewAccessibility")
fun View.pressable(
    scale: Float = 0.96f,
    ink: Int = Ink.primary,
    radiusDp: Float = 18f,
    borderPress: Boolean = false,
    onPress: (() -> Unit)? = null,
    onRelease: (() -> Unit)? = null,
): View {
    clipToOutline = true
    object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setRoundRect(0, 0, view.width, view.height, dpf(radiusDp))
        }
    }.let { outlineProvider = it }

    val mask = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        setColor(Color.WHITE)
        cornerRadius = dpf(radiusDp)
    }
    background = RippleDrawable(ColorStateList.valueOf(ink), background, mask)

    if (Motion.reduced(context)) return this

    setOnTouchListener { v, ev ->
        val rd = v.background as? RippleDrawable
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                onPress?.invoke()
                // 缩放瞬时到位：属性动画要等下一帧才启动，直接赋值才是「跟手」
                if (scale != 1f) {
                    v.animate().cancel()
                    v.scaleX = scale
                    v.scaleY = scale
                }
                // 立即点亮墨晕：RippleDrawable 在滚动容器里默认有 ~150ms 的
                // 「滚动判别延迟」，手动置 pressed 态 + 热点可绕过，按下即见涟漪
                rd?.let {
                    it.setHotspot(ev.x, ev.y)
                    it.state = intArrayOf(android.R.attr.state_pressed, android.R.attr.state_enabled)
                }
                if (borderPress) {
                    (rd?.getDrawable(0) as? GradientDrawable)?.setStroke(dp(1), if (C.isDark) C.hairline else 0xFFC9CEDA.toInt())
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (ev.actionMasked == MotionEvent.ACTION_UP) onRelease?.invoke()
                rd?.state = intArrayOf(android.R.attr.state_enabled)
                if (scale != 1f) {
                    v.animate().cancel()
                    v.animate().scaleX(1f).scaleY(1f)
                        .setDuration(Motion.RELEASE_MS).setInterpolator(Motion.spring).start()
                }
                if (borderPress) {
                    (rd?.getDrawable(0) as? GradientDrawable)?.setStroke(dp(1), C.hairline)
                }
            }
        }
        false
    }
    return this
}

/** 校验失败：±6dp 横摇 3 次，320ms */
fun View.shake() {
    if (Motion.reduced(context)) return
    animate().cancel()
    val a = dp(6).toFloat()
    animate().translationX(-a).setDuration(60).withEndAction {
        animate().translationX(a).setDuration(60).withEndAction {
            animate().translationX(-a * 0.66f).setDuration(60).withEndAction {
                animate().translationX(a * 0.66f).setDuration(60).withEndAction {
                    animate().translationX(0f).setDuration(80).start()
                }.start()
            }.start()
        }.start()
    }.start()
}

/** 列表入场瀑布：8dp 上移 + 淡入，40ms/项，封顶 8 项，其余直接出现 */
fun ViewGroup.staggerIn() {
    if (Motion.reduced(context)) return
    val n = minOf(childCount, Motion.STAGGER_CAP)
    for (i in 0 until n) {
        val c = getChildAt(i)
        c.alpha = 0f
        c.translationY = dp(8).toFloat()
        c.animate().alpha(1f).translationY(0f)
            .setStartDelay(i * Motion.STAGGER_MS)
            .setDuration(320L)
            .setInterpolator(Motion.smooth)
            .start()
    }
}

/** 计数徽章脉冲：1 → 1.15 → 1，300ms */
fun View.pulse() {
    if (Motion.reduced(context)) return
    animate().cancel()
    animate().scaleX(1.15f).scaleY(1.15f).setDuration(150).setInterpolator(Motion.smooth)
        .withEndAction {
            animate().scaleX(1f).scaleY(1f).setDuration(150).setInterpolator(Motion.spring).start()
        }.start()
}

/** 图标签名动作：松手转一个角度再回正（FAB 加号 90° / 齿轮 30°） */
fun View.spinOnce(deg: Float) {
    if (Motion.reduced(context)) return
    animate().cancel()
    animate().rotation(deg).setDuration(Motion.MORPH_MS).setInterpolator(Motion.smooth)
        .withEndAction {
            animate().rotation(0f).setDuration(Motion.MORPH_MS).setInterpolator(Motion.smooth).start()
        }.start()
}

/** 收藏庆祝：星标弹性放大 + 细环扩灭 + 3 粒墨点（挂到按钮的父容器上，避免被圆钮裁剪） */
fun favBurst(anchor: View) {
    val parent = anchor.parent as? ViewGroup ?: return
    if (Motion.reduced(anchor.context)) return
    val cx = anchor.x + anchor.width / 2f
    val cy = anchor.y + anchor.height / 2f
    val overlay = object : View(anchor.context) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        var progress = 0f
        override fun onDraw(canvas: Canvas) {
            val p = progress
            // 细环
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dpf(2)
            paint.color = Motion.withAlpha(C.primary, 0.55f * (1f - p))
            val r = dpf(24) + dpf(20) * p
            canvas.drawCircle(cx, cy, r, paint)
            // 3 粒墨点，沿上方 120° 散开
            paint.style = Paint.Style.FILL
            paint.color = Motion.withAlpha(C.primary, 0.8f * (1f - p))
            val dist = dpf(14) + dpf(18) * p
            for (deg in intArrayOf(-150, -90, -30)) {
                val rad = Math.toRadians(deg.toDouble())
                val x = cx + (dist * Math.cos(rad)).toFloat()
                val y = cy + (dist * Math.sin(rad)).toFloat()
                canvas.drawCircle(x, y, dpf(2) * (1f - 0.7f * p), paint)
            }
        }
    }
    parent.addView(overlay, ViewGroup.LayoutParams(parent.width, parent.height))
    ValueAnimator.ofFloat(0f, 1f).apply {
        duration = Motion.RIPPLE_MS
        interpolator = Motion.smooth
        addUpdateListener {
            overlay.progress = it.animatedValue as Float
            overlay.invalidate()
        }
        addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                parent.removeView(overlay)
            }
        })
    }.start()
}

/** 顶部下滑 Toast：深色胶囊 + 语义色点，挂在状态栏正下方，不压顶栏按钮 */
fun Activity.motionToast(msg: String, dotColor: Int = C.ok) {
    val root = findViewById<FrameLayout>(android.R.id.content) ?: return
    val pill = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = roundBg(C.text, 12)
        setPadding(dp(16), dp(10), dp(16), dp(10))
    }
    pill.addView(View(this).apply {
        layoutParams = LinearLayout.LayoutParams(dp(6), dp(6)).also { it.rightMargin = dp(8) }
        background = ovalBg(dotColor)
    })
    pill.addView(tv(msg, 13f, C.toastInk))
    val wrap = FrameLayout(this).apply {
        addView(pill, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL))
    }
    val statusBar = resources.getIdentifier("status_bar_height", "dimen", "android")
        .let { if (it > 0) resources.getDimensionPixelSize(it) else 0 }
    root.addView(wrap, FrameLayout.LayoutParams(-1, -2, Gravity.TOP).also { it.topMargin = statusBar + dp(8) })
    if (Motion.reduced(this)) {
        wrap.postDelayed({ root.removeView(wrap) }, 1800)
        return
    }
    wrap.alpha = 0f
    wrap.translationY = -dp(12).toFloat()
    wrap.animate().alpha(1f).translationY(0f).setDuration(240).setInterpolator(Motion.smooth).start()
    wrap.postDelayed({
        wrap.animate().alpha(0f).translationY(-dp(6).toFloat()).setDuration(200)
            .withEndAction { root.removeView(wrap) }.start()
    }, 1800)
}

/** 空状态图标入场轻弹一次 */
fun View.popIn() {
    if (Motion.reduced(context)) return
    scaleX = 0.6f; scaleY = 0.6f; alpha = 0f
    animate().scaleX(1f).scaleY(1f).alpha(1f)
        .setDuration(300).setInterpolator(Motion.spring).start()
}

/** 分段控件：灰轨道 + 白色滑块平移，替代整块重建 */
class SegmentedTabs(
    ctx: android.content.Context,
    private val labels: Array<String>,
    private val icons: Array<Ico>? = null,
) : FrameLayout(ctx) {

    private val thumb = View(ctx)
    private val texts = ArrayList<TextView>()
    private val iconViews = ArrayList<IconView>()
    var active = 0
        private set
    var onSelect: ((Int) -> Unit)? = null

    init {
        background = roundBg(C.track, 14)
        setPadding(dp(4), dp(4), dp(4), dp(4))
        thumb.background = roundBg(C.segThumb, 11)
        addView(thumb, LayoutParams(0, -1))
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        for ((i, label) in labels.withIndex()) {
            val t = TextView(ctx).apply {
                text = label
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, if (icons != null) 13f else 14f)
                gravity = Gravity.CENTER
                includeFontPadding = false
                isClickable = icons == null
                if (icons == null) setOnClickListener { select(i) }
            }
            texts.add(t)
            val ico = icons?.getOrNull(i)
            if (ico != null) {
                val iv = IconView(ctx, ico, 14, C.text2)
                iconViews.add(iv)
                val cell = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    isClickable = true
                    setOnClickListener { select(i) }
                    addView(iv, LinearLayout.LayoutParams(dp(14), dp(14)).also { it.rightMargin = dp(6) })
                    addView(t, LinearLayout.LayoutParams(-2, -2))
                }
                row.addView(cell, LinearLayout.LayoutParams(0, -1, 1f))
            } else {
                row.addView(t, LinearLayout.LayoutParams(0, -1, 1f))
            }
        }
        addView(row, LayoutParams(-1, -1))
        applyColors(false)
    }

    /** 静默设初始选中项（不触发 onSelect / 动画）：深色首帧需直接落在深色槽 */
    fun preset(i: Int) {
        active = i.coerceIn(0, labels.size - 1)
        applyColors(false)
    }

    fun select(i: Int) {
        if (i == active) return
        active = i
        applyColors(true)
        onSelect?.invoke(i)
    }

    private fun applyColors(animate: Boolean) {
        for ((i, t) in texts.withIndex()) {
            t.setTextColor(if (i == active) C.text else C.text2)
            t.setTypeface(t.typeface, if (i == active) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        }
        for ((i, iv) in iconViews.withIndex()) {
            iv.tint = if (i == active) C.text else C.text2
            iv.invalidate()
        }
        layoutThumb(animate)
    }

    private fun layoutThumb(animate: Boolean) {
        val w = width
        if (w == 0) return
        val cellW = (w - dp(8)) / labels.size
        val lp = thumb.layoutParams as LayoutParams
        lp.width = cellW
        lp.height = height - dp(8)
        thumb.layoutParams = lp
        val target = (dp(4) + active * cellW).toFloat()
        if (animate && !Motion.reduced(context)) {
            thumb.animate().x(target).setDuration(220).setInterpolator(Motion.smooth).start()
        } else {
            thumb.x = target
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutThumb(false)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        // 滑块宽度/位置原先只靠 onSizeChanged 补：后台预构建的页面首帧可能
        // 拿不到那次回调，白滑块留在宽度 0 的初始态，看起来「我发布的」没被选中。
        // 测量阶段直接按选中项落位，首帧即正确。
        val cellW = (measuredWidth - dp(8)) / labels.size
        val lp = thumb.layoutParams as LayoutParams
        if (lp.width != cellW) {
            lp.width = cellW
            lp.height = measuredHeight - dp(8)
            thumb.layoutParams = lp
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
        thumb.x = (dp(4) + active * cellW).toFloat()
    }
}