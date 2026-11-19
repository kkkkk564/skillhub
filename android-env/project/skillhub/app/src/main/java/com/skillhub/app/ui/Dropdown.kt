package com.skillhub.app.ui

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupWindow

/**
 * 锚定在按钮下方、右边缘对齐的下拉菜单（替代居中弹窗），带「滑落 + 淡入」过渡动画。
 * 点击菜单外区域直接关闭；选中某一项时先播收起动画再回调。
 */
fun View.dropdownMenu(items: Array<out CharSequence>, onPick: (Int) -> Unit) {
    if (items.isEmpty()) return
    val ctx = context
    val density = ctx.resources.displayMetrics.density
    fun d(v: Float) = (v * density).toInt()

    // 宽度按最长文案量出来，夹在 168..260dp（用 Paint 量，别用临时 TextView：没有 LayoutParams 会在 setText 时 NPE）
    val paint = android.text.TextPaint().apply {
        isAntiAlias = true
        textSize = 15.5f * ctx.resources.displayMetrics.scaledDensity
    }
    var textW = 0
    for (s in items) textW = maxOf(textW, paint.measureText(s.toString()).toInt())
    val screenW = ctx.resources.displayMetrics.widthPixels
    val width = (textW + d(40f)).coerceIn(d(168f), minOf(d(260f), screenW - d(80f)))

    val card = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = d(20f).toFloat()
            setColor(C.card)
            // 不要阴影：PopupWindow 的阴影按矩形窗口轮廓投影，圆角外面会出现方块灰影，
            // 改用一根极淡的描边把边界勾出来
            setStroke(d(1f).coerceAtLeast(1), 0xFFE2E5EB.toInt())
        }
        setPadding(d(20f), d(10f), d(20f), d(10f))
        elevation = 0f
    }

    val popup = PopupWindow()
    popup.width = width
    popup.height = ViewGroup.LayoutParams.WRAP_CONTENT
    popup.isOutsideTouchable = true
    popup.isFocusable = true
    popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    popup.elevation = 0f

    // 只留 10dp 上边距，滑落动画才有地方走、不会被窗口裁掉
    val wrap = FrameLayout(ctx).apply {
        setPadding(0, d(10f), 0, 0)
    }
    wrap.addView(card, FrameLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT))

    items.forEachIndexed { index, s ->
        val row = ctx.tv(s.toString(), 15.5f, C.text).apply {
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            setPadding(d(2f), 0, d(2f), 0)
            setOnClickListener {
                card.animate().alpha(0f).translationY(-d(8f).toFloat()).setDuration(110)
                    .withEndAction {
                        popup.dismiss()
                        onPick(index)
                    }.start()
            }
            pressable(scale = 1f, ink = Ink.neutral, radiusDp = 10f)
        }
        card.addView(row, LinearLayout.LayoutParams(-1, d(50f)))
    }

    popup.contentView = wrap

    // 从按钮那一侧长出来：缩放轴心贴住右上角
    card.pivotX = (width - d(30f)).toFloat()
    card.pivotY = 0f
    card.alpha = 0f
    card.translationY = -d(10f).toFloat()
    card.scaleX = 0.94f
    card.scaleY = 0.94f

    // 右边缘与按钮右边缘对齐，向下留 2dp
    popup.showAsDropDown(this, this.width - width, d(2f))
    card.animate()
        .alpha(1f)
        .translationY(0f)
        .scaleX(1f)
        .scaleY(1f)
        .setDuration(190)
        .setInterpolator(DecelerateInterpolator())
        .start()
}
