package com.skillhub.app.ui

import android.app.Dialog
import android.content.Context
import android.content.DialogInterface
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * 项目统一弹窗：白色 22dp 圆角卡片、无标题分割线、底部实心胶囊主按钮 + 文字次按钮，
 * 单选/列表行自带间距，替代 Material AlertDialog 的方角样式。
 */
class Dlg private constructor(private val ctx: Context) {

    private var title: CharSequence? = null
    private var message: CharSequence? = null
    private var content: View? = null
    private var items: Array<out CharSequence>? = null
    private var checked = -1
    private var onItem: DialogInterface.OnClickListener? = null
    private var negText: String? = null
    private var negListener: DialogInterface.OnClickListener? = null
    private var posText: String? = null
    private var posListener: DialogInterface.OnClickListener? = null
    private var posStyle: Int = STYLE_PRIMARY

    companion object {
        private const val STYLE_PRIMARY = 0
        private const val STYLE_DANGER = 1
        private const val STYLE_TEXT = 2
        private val DANGER_WORDS = setOf("删除", "退出", "退出登录", "下架", "下架技能", "驳回", "封禁")

        fun builder(ctx: Context) = Dlg(ctx)

        /** 存活弹窗注册表：原生 Dialog 不随 Activity recreate 自动消失，切主题前统一关掉防窗口泄漏 */
        private val showing = java.util.Collections.synchronizedSet(mutableSetOf<Dialog>())

        fun dismissAll() {
            showing.toList().forEach { runCatching { it.dismiss() } }
        }
    }

    fun setTitle(t: CharSequence?): Dlg = apply { title = t }
    fun setMessage(m: CharSequence?): Dlg = apply { message = m }
    fun setView(v: View?): Dlg = apply { content = v }

    fun setItems(list: Array<out CharSequence>, l: DialogInterface.OnClickListener?): Dlg = apply {
        items = list; onItem = l; checked = -1; singleChoice = false
    }

    fun setSingleChoiceItems(list: Array<out CharSequence>, checkedItem: Int, l: DialogInterface.OnClickListener?): Dlg =
        apply { items = list; onItem = l; checked = checkedItem; singleChoice = true }

    fun setNegativeButton(text: String?, l: DialogInterface.OnClickListener?): Dlg =
        apply { negText = text; negListener = l }

    fun setPositiveButton(text: String?, l: DialogInterface.OnClickListener?): Dlg = apply {
        posText = text; posListener = l
        if (text != null && DANGER_WORDS.contains(text)) posStyle = STYLE_DANGER
    }

    /** 主按钮改成文字样式（用于只有「知道了」这类轻提示） */
    fun setPositiveTextStyle(): Dlg = apply { posStyle = STYLE_TEXT }

    fun show(): Dialog {
        val d = Dialog(ctx)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val card = build()
        d.setContentView(card)
        d.setCanceledOnTouchOutside(true)
        d.window?.let { w ->
            w.setBackgroundDrawableResource(android.R.color.transparent)
            w.setDimAmount(0.32f)
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            val dm = ctx.resources.displayMetrics
            val width = minOf(dm.widthPixels - dp(52), dp(344))
            val lp = w.attributes
            lp.width = width
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT
            lp.gravity = Gravity.CENTER
            w.attributes = lp
            w.setWindowAnimations(android.R.style.Animation_Dialog)
        }
        card.alpha = 0f
        card.scaleX = 0.94f
        card.scaleY = 0.94f
        d.setOnShowListener {
            card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160)
                .setInterpolator(Motion.smooth).start()
        }
        // 关键：按钮的点击回调里用的是 currentDialog?.dismiss()，
        // 之前这个字段声明了却从没赋值 → 所有按钮点了都没反应（弹窗关不掉）。
        currentDialog = d
        d.setOnDismissListener {
            if (currentDialog === d) currentDialog = null
            showing.remove(d)
        }
        showing.add(d)
        d.show()
        return d
    }

    // ------------------------------------------------------------ 布局

    private fun build(): LinearLayout {
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(C.card, 22)
            setPadding(dp(20), dp(20), dp(20), dp(16))
            elevation = dpf(0f)
        }
        title?.let {
            card.addView(ctx.tv(it.toString(), 17.5f, C.text, bold = true))
        }
        message?.let {
            if (title != null) card.addView(spacer(dp(8)))
            card.addView(ctx.tv(it.toString(), 14.5f, C.text2).apply {
                setLineSpacing(dpf(5f), 1f)
            })
        }
        val body = buildBody()
        if (body != null) {
            if (title != null || message != null) card.addView(spacer(dp(14)))
            val maxH = (ctx.resources.displayMetrics.heightPixels * 0.58f).toInt()
            val sc = MaxScroll(ctx).apply { this.maxH = maxH }
            sc.addView(body, ViewGroup.LayoutParams(-1, -2))
            card.addView(sc, LinearLayout.LayoutParams(-1, -2))
        }
        val bar = buildButtons(card) ?: return card
        card.addView(bar, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(18) })
        return card
    }

    private fun buildBody(): View? {
        val list = items ?: return content
        val wrap = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val optCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        fillRows(optCol)
        wrap.addView(optCol, LinearLayout.LayoutParams(-1, -2))
        content?.let { v ->
            (v.parent as? ViewGroup)?.removeView(v)
            wrap.addView(v, LinearLayout.LayoutParams(-1, -2).also { p -> p.topMargin = dp(14) })
        }
        return wrap
    }

    private fun fillRows(col: LinearLayout) {
        val list = items ?: return
        for (i in list.indices) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                setPadding(dp(2), 0, dp(2), 0)
                setOnClickListener {
                    if (singleChoice) {
                        checked = i
                        onItem?.onClick(currentDialog, i)
                        col.removeAllViews()
                        fillRows(col)
                    } else {
                        onItem?.onClick(currentDialog, i)
                        currentDialog?.dismiss()
                    }
                }
                pressable(scale = 1f, ink = Ink.neutral, radiusDp = 12f)
            }
            if (singleChoice) {
                row.addView(radioDot(ctx, i == checked), LinearLayout.LayoutParams(dp(20), dp(20)))
                row.addView(ctx.tv(list[i].toString(), 15f, C.text).also {
                    it.layoutParams = LinearLayout.LayoutParams(0, -2, 1f).also { p -> p.leftMargin = dp(12) }
                })
            } else {
                row.addView(ctx.tv(list[i].toString(), 15.5f, C.text), LinearLayout.LayoutParams(0, -2, 1f))
            }
            col.addView(row, LinearLayout.LayoutParams(-1, dp(if (singleChoice) 46 else 52)))
        }
    }

    private var currentDialog: Dialog? = null

    /** 主按钮回调里调用 preventDismiss() 可以让弹窗不关闭（校验没通过时用） */
    private var vetoed = false

    /** 校验不通过时调用：主按钮点完弹窗保持打开 */
    fun preventDismiss() {
        vetoed = true
    }


    private var singleChoice = false

    private fun buildButtons(card: LinearLayout): LinearLayout? {
        if (posText == null && negText == null) return null
        val bar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
        }
        val hasPos = posText != null
        val hasNeg = negText != null
        if (hasNeg) {
            val neg = TextView(ctx).apply {
                text = negText
                setTextColor(C.text2)
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14.5f)
                includeFontPadding = false
                gravity = Gravity.CENTER
                setPadding(dp(16), 0, dp(16), 0)
                isClickable = true
                setOnClickListener {
                    negListener?.onClick(currentDialog, DialogInterface.BUTTON_NEGATIVE)
                    currentDialog?.dismiss()
                }
                pressable(scale = 1f, ink = Ink.neutral, radiusDp = 22f)
            }
            bar.addView(neg, LinearLayout.LayoutParams(-2, dp(44)))
        }
        if (hasPos && hasNeg) bar.addView(spacer(dp(6)))
        if (hasPos) {
            val (bg, fg) = when (posStyle) {
                STYLE_DANGER -> Pair(C.danger, C.white)
                STYLE_TEXT -> Pair(0, C.primaryInk)
                else -> Pair(C.primary, C.white)
            }
            val pos = TextView(ctx).apply {
                text = posText
                setTextColor(fg)
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14.5f)
                includeFontPadding = false
                gravity = Gravity.CENTER
                setPadding(dp(18), 0, dp(18), 0)
                if (bg != 0) background = roundBg(bg, 22)
                isClickable = true
                setOnClickListener {
                    vetoed = false
                    posListener?.onClick(currentDialog, DialogInterface.BUTTON_POSITIVE)
                    if (!vetoed) currentDialog?.dismiss()
                }
                when (posStyle) {
                    STYLE_DANGER -> pressable(scale = 0.96f, ink = Ink.onDark, radiusDp = 22f)
                    STYLE_TEXT -> pressable(scale = 1f, ink = Ink.primary, radiusDp = 22f)
                    else -> pressable(scale = 0.96f, ink = Ink.onDark, radiusDp = 22f)
                }
            }
            pos.minWidth = dp(88)
            bar.addView(pos, LinearLayout.LayoutParams(-2, dp(44)))
        }
        return bar
    }

    private fun spacer(h: Int) = View(ctx).apply { layoutParams = LinearLayout.LayoutParams(1, h) }

    private fun radioDot(ctx: Context, on: Boolean): View = FrameLayout(ctx).apply {
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.TRANSPARENT)
            setStroke(dpf(2f).toInt(), if (on) C.primary else C.text3)
        }
        if (on) addView(View(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(C.primary)
            }
        }, FrameLayout.LayoutParams(dp(9), dp(9), Gravity.CENTER))
    }

    private fun dp(v: Int) = com.skillhub.app.ui.dp(v)
}

/** 弹窗里常用的单行/多行输入框（与主题一致的浅灰底 14dp 圆角） */
fun dialogInput(ctx: Context, hint: String, multiline: Boolean = false, heightDp: Int = 52): EditText =
    EditText(ctx).apply {
        this.hint = hint
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14.5f)
        setTextColor(C.text)
        setHintTextColor(C.text3)
        setPadding(dp(14), if (multiline) dp(12) else 0, dp(14), 0)
        background = roundBg(C.soft, 14)
        includeFontPadding = false
        inputType = if (multiline)
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        else InputType.TYPE_CLASS_TEXT
        minLines = if (multiline) 3 else 1
        gravity = if (multiline) Gravity.TOP else Gravity.CENTER_VERTICAL
    }

/** 有最大高度限制的 ScrollView：弹窗内容过长时内部滚动，而不是把卡片撑出屏幕 */
private class MaxScroll(ctx: Context) : ScrollView(ctx) {
    var maxH: Int = Int.MAX_VALUE
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val mode = View.MeasureSpec.getMode(heightMeasureSpec)
        val size = View.MeasureSpec.getSize(heightMeasureSpec)
        val capped = when {
            maxH == Int.MAX_VALUE -> heightMeasureSpec
            mode == View.MeasureSpec.UNSPECIFIED -> View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST)
            else -> View.MeasureSpec.makeMeasureSpec(minOf(size, maxH), mode)
        }
        super.onMeasure(widthMeasureSpec, capped)
    }
}