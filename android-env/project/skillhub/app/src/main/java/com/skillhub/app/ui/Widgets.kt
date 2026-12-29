package com.skillhub.app.ui

import android.annotation.SuppressLint
import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.LruCache
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.skillhub.app.net.Api
import com.skillhub.app.net.Skill
import com.skillhub.app.store.Session
import com.skillhub.app.util.Time
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    f.pressable(scale = 0.88f, radiusDp = sizeDp / 2f)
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
            pressable(scale = 0.94f, radiusDp = h / 2f)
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

/** 头像图片加载：内存缓存 + IO 协程；URL 带 v 版本参数，换头像自然换 key。 */
object AvatarLoader {
    private val cache = LruCache<String, Bitmap>(4 * 1024 * 1024)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun load(view: FrameLayout, url: String?, sizeDp: Int) {
        if (url.isNullOrBlank()) return
        val full = Api.baseUrl() + url
        view.tag = full
        cache.get(full)?.let { attach(view, it); return }
        scope.launch {
            val bmp = try {
                val bytes = Api.bytesUrl(full)
                val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@launch
                circular(raw, dp(sizeDp))
            } catch (_: Throwable) {
                null
            } ?: return@launch
            cache.put(full, bmp)
            withContext(Dispatchers.Main) {
                // 列表复用防错位：tag 仍是本次 URL 才贴图
                if (view.tag == full) attach(view, bmp)
            }
        }
    }

    private fun attach(view: FrameLayout, bmp: Bitmap) {
        val iv = ImageView(view.context).apply {
            setImageBitmap(bmp)
            scaleType = ImageView.ScaleType.FIT_XY
        }
        view.addView(iv, FrameLayout.LayoutParams(-1, -1))
    }

    private fun circular(src: Bitmap, sizePx: Int): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).also { sh ->
                val scale = sizePx.toFloat() / minOf(src.width, src.height)
                sh.setLocalMatrix(Matrix().apply {
                    setScale(scale, scale)
                    postTranslate((sizePx - src.width * scale) / 2f, (sizePx - src.height * scale) / 2f)
                })
            }
        }
        Canvas(out).drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint)
        return out
    }
}

/** 圆形头像：色块 + 昵称首字；有 url 时异步叠图片，失败保留字母底 */
fun Context.avatar(name: String, colorHex: String? = null, sizeDp: Int = 42, url: String? = null): FrameLayout {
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
    AvatarLoader.load(f, url, sizeDp)
    return f
}

// ---------------------------------------------------------------- 技能卡片

class SkillCardView(c: Context) : LinearLayout(c) {

    private val ctx: Context get() = context

    init {
        orientation = VERTICAL
        background = roundBg(C.card, 18, 1, C.hairline)
        elevation = 0f
        setPadding(dp(16), dp(16), dp(16), dp(16))
        pressable(scale = 0.985f, radiusDp = 18f, borderPress = true)
    }

    fun bind(s: Skill, showStatus: Boolean = false, subLine: String? = null) {
        removeAllViews()

        val row = ctx.hrow()
        // 左上角：作者头像（未上传=首字色块，已上传=圆形图片），替代原技能首字方块
        row.addView(ctx.avatar(s.author.nickname, s.author.avatarColor, 32, s.author.avatarUrl))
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
        // 右下角：仅使用次数（头像与作者名已移到左上角头像承载）
        val meta = subLine ?: (s.useCount.toString() + " 次使用")
        foot.addView(ctx.tv(meta, 11.5f, C.text3, maxLines = 1))
        addView(foot, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }
}

// ---------------------------------------------------------------- 底部胶囊导航

class NavPill(c: Context) : FrameLayout(c) {

    private val ctx: Context get() = context

    var onSelect: ((Int) -> Unit)? = null
    private var active = 0
    private val items = listOf("发现" to Ico.COMPASS, "我的" to Ico.PERSON)
    private val icons = ArrayList<IconView>()
    private val labels = ArrayList<TextView>()
    private var colorAnimator: ValueAnimator? = null
    private val argb = ArgbEvaluator()

    private val glass = GlassLayer(ctx, Glass.navTint, 29f, Glass.navShadow, Glass.navRim)
    // 深色方案 B：近白胶囊 + 深墨字；浅色仍走 primarySoft / primaryInk，观感不变
    private val selPill = View(ctx).apply {
        background = roundBg(C.navPill, 25)
    }
    private val row = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
    }

    private val inactiveIcon = C.navInactive
    private val inactiveText = C.navInactive

    init {
        // 外扩 36dp 画接触阴影，视觉本体仍是 180×58、底部 20dp
        layoutParams = FrameLayout.LayoutParams(dp(252), dp(130), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            .also { it.bottomMargin = dp(-16) }
        addView(glass, LayoutParams(-1, -1))
        addView(selPill, LayoutParams(dp(66), dp(50)).also { it.leftMargin = dp(48); it.topMargin = dp(40) })
        addView(row, LayoutParams(dp(180), dp(58)).also { it.leftMargin = dp(36); it.topMargin = dp(36) })
        buildCells()
        post { layoutSel(false) }
    }

    fun attachContent(root: View, activity: android.app.Activity? = null) = glass.attach(root, activity)
    fun markContentDirty() = glass.markContentDirty()

    private fun buildCells() {
        for ((i, item) in items.withIndex()) {
            val col = if (i == active) C.navPillInk else inactiveIcon
            val cell = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                isClickable = true
            }
            val icon = IconView(ctx, item.second, 22, col)
            val label = TextView(ctx).apply {
                text = item.first
                setTextColor(if (i == active) C.navPillLabel else inactiveText)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                setTypeface(typeface, Typeface.BOLD)
                includeFontPadding = false
                gravity = Gravity.CENTER
                layoutParams = lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .also { it.topMargin = dp(3) }
            }
            cell.addView(icon)
            cell.addView(label)
            cell.setOnClickListener {
                if (active != i) {
                    active = i
                    tintTo(i)
                    layoutSel(true)
                    onSelect?.invoke(i)
                }
            }
            attachJelly(cell)
            icons.add(icon)
            labels.add(label)
            row.addView(cell, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        }
    }

    /** 玻璃不被压扁但会被按颤：整片果冻形变 + 该格擦亮 */
    @SuppressLint("ClickableViewAccessibility")
    private fun attachJelly(cell: View) {
        cell.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    if (!Motion.reduced(ctx)) {
                        animate().cancel()
                        scaleX = 1.04f; scaleY = 0.93f
                    }
                    cell.background = roundBg(Color.argb(20, 20, 22, 26), 26)
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    cell.background = null
                    if (!Motion.reduced(ctx)) {
                        animate().cancel()
                        animate().scaleX(1f).scaleY(1f)
                            .setDuration(Motion.RELEASE_MS).setInterpolator(Motion.spring).start()
                    } else {
                        scaleX = 1f; scaleY = 1f
                    }
                }
            }
            false
        }
    }

    private fun layoutSel(animate: Boolean) {
        // 相对偏移定位：leftMargin 已对应 active=0 的位置，translationX 只承担 tab 间距。
        // 不要用绝对 x —— 主题切换重建时 post{} 会在布局前执行，绝对 x 赋值会折算成
        // 永久 translationX，布局后再叠加 leftMargin，导致胶囊整体右移一个边距。
        val target = (active * dp(90)).toFloat()
        if (animate && !Motion.reduced(ctx)) {
            selPill.animate().translationX(target).setDuration(320).setInterpolator(Motion.spring)
                .withEndAction { selPill.scaleX = 1f; selPill.scaleY = 1f }.start()
            selPill.scaleX = 1.08f; selPill.scaleY = 0.92f
            selPill.animate().scaleX(1f).scaleY(1f).setDuration(320).setInterpolator(Motion.smooth).start()
        } else {
            selPill.animate().cancel()
            selPill.translationX = target
        }
    }

    /** 选中色用 200ms 渐变过去：选中靛蓝坐浅胶囊，未选中深灰坐磨砂。 */
    private fun tintTo(target: Int) {
        colorAnimator?.cancel()
        val startI = IntArray(icons.size) { icons[it].tint }
        val startL = IntArray(labels.size) { labels[it].currentTextColor }
        val endI = IntArray(icons.size) { if (it == target) C.navPillInk else inactiveIcon }
        val endL = IntArray(labels.size) { if (it == target) C.navPillLabel else inactiveText }
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 200L
            interpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
            addUpdateListener { va ->
                val f = va.animatedValue as Float
                for (j in icons.indices) {
                    icons[j].tint = argb.evaluate(f, startI[j], endI[j]) as Int
                    icons[j].invalidate()
                    labels[j].setTextColor(argb.evaluate(f, startL[j], endL[j]) as Int)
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
        layoutSel(true)
    }
}

fun Context.fab(iconDp: Int = 25, sizeDp: Int = 58, activity: android.app.Activity? = null, onClick: () -> Unit): FrameLayout {
    // 靛蓝磨砂：外扩 36dp 画淡紫接触阴影，视觉本体 58dp、右下 20dp
    val f = FrameLayout(this).apply {
        layoutParams = FrameLayout.LayoutParams(dp(sizeDp + 72), dp(sizeDp + 72), Gravity.BOTTOM or Gravity.END)
            .also { it.rightMargin = dp(-16); it.bottomMargin = dp(-16) }
        isClickable = true
    }
    val glass = GlassLayer(this, Glass.fabTint, sizeDp / 2f, Glass.fabShadow)
    f.addView(glass, FrameLayout.LayoutParams(-1, -1))
    val icon = IconView(this, Ico.PLUS, iconDp, C.white)
    f.addView(icon, FrameLayout.LayoutParams(dp(iconDp), dp(iconDp), Gravity.CENTER))
    // 「蓄墨」：按下沉 0.90、加号收紧 0.78；墨晕只铺在圆形玻璃本体上（不含阴影外扩区）
    val mask = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.WHITE)
    }
    val ripple = android.graphics.drawable.RippleDrawable(
        android.content.res.ColorStateList.valueOf(Ink.onDark), null, mask
    )
    val rippleHost = View(this).apply { background = ripple }
    f.addView(rippleHost, FrameLayout.LayoutParams(dp(sizeDp), dp(sizeDp), Gravity.CENTER))
    f.setOnTouchListener { v, ev ->
        when (ev.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                if (!Motion.reduced(this)) {
                    v.animate().cancel()
                    v.scaleX = 0.90f; v.scaleY = 0.90f
                    icon.animate().cancel()
                    icon.scaleX = 0.78f; icon.scaleY = 0.78f
                }
                ripple.setHotspot(ev.x - dp(36), ev.y - dp(36))
                ripple.state = intArrayOf(android.R.attr.state_pressed, android.R.attr.state_enabled)
            }
            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                ripple.state = intArrayOf(android.R.attr.state_enabled)
                if (!Motion.reduced(this)) {
                    v.animate().cancel()
                    v.animate().scaleX(1f).scaleY(1f)
                        .setDuration(Motion.RELEASE_MS).setInterpolator(Motion.spring).start()
                    icon.animate().scaleX(1f).scaleY(1f)
                        .setDuration(Motion.RELEASE_MS).setInterpolator(Motion.spring).start()
                } else {
                    v.scaleX = 1f; v.scaleY = 1f
                    icon.scaleX = 1f; icon.scaleY = 1f
                }
            }
        }
        false
    }
    f.setOnClickListener { onClick() }
    return f
}

/** 让 MainActivity 能拿到 FAB 的玻璃层接滚动快照 */
fun View.fabGlass(): GlassLayer? = (this as? ViewGroup)?.let { g ->
    (0 until g.childCount).firstNotNullOfOrNull { g.getChildAt(it) as? GlassLayer }
}

fun View.attachFabGlass(root: View, activity: android.app.Activity?) {
    fabGlass()?.attach(root, activity)
}
