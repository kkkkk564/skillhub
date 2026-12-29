package com.skillhub.app.md

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.TextUtils
import android.text.method.LinkMovementMethod
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.res.ResourcesCompat
import com.skillhub.app.R
import com.skillhub.app.ui.C
import com.skillhub.app.ui.Ico
import com.skillhub.app.ui.IconView
import com.skillhub.app.ui.Ink
import com.skillhub.app.ui.dp
import com.skillhub.app.ui.dpf
import com.skillhub.app.ui.lp
import com.skillhub.app.ui.pressable
import com.skillhub.app.ui.roundBg
import com.skillhub.app.ui.tv

/**
 * 详情页 Markdown 渲染入口。
 *
 * 解析与渲染分离：[MdParser] 产出 [MdBlock]，这里只负责把块映射成原生 View。
 * 不引 WebView / 第三方渲染库，保证滚动、选中、复制和主题切换都由现有 View 体系承担。
 */
object Md {

    private var cachedSource: String? = null
    private var cachedBlocks: List<MdBlock> = emptyList()

    fun render(ctx: Context, markdown: String): LinearLayout = render(ctx, markdown, 0)

    fun render(ctx: Context, markdown: String, maxWidthPx: Int): LinearLayout {
        val blocks = blocks(markdown)
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val width = if (maxWidthPx > 0) {
            maxWidthPx
        } else {
            ctx.resources.displayMetrics.widthPixels - dp(76)
        }.coerceAtLeast(dp(240))

        blocks.forEachIndexed { index, block ->
            when (block) {
                is MdBlock.Heading -> add(root, heading(ctx, block), if (index == 0) 0 else 16)
                is MdBlock.Paragraph -> add(root, paragraph(ctx, block.text), 8)
                is MdBlock.Code -> add(root, codeBlock(ctx, block), 10)
                is MdBlock.Quote -> add(root, quote(ctx, block.text), 8)
                is MdBlock.ListBlock -> add(root, list(ctx, block.items), 6)
                is MdBlock.Table -> add(root, table(ctx, block, width), 10)
                MdBlock.Divider -> add(root, divider(ctx), 12)
            }
        }
        return root
    }

    fun parse(markdown: String): List<MdBlock> = blocks(markdown)

    fun stripFrontMatter(markdown: String): String = MdParser.stripFrontMatter(markdown)

    private fun blocks(markdown: String): List<MdBlock> {
        if (cachedSource == markdown) return cachedBlocks
        val parsed = MdParser.parse(markdown)
        cachedSource = markdown
        cachedBlocks = parsed
        return parsed
    }

    private fun add(root: LinearLayout, view: View, topDp: Int) {
        view.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).also { it.topMargin = dp(topDp) }
        root.addView(view)
    }

    private fun heading(ctx: Context, block: MdBlock.Heading): TextView {
        val size = when (block.level) {
            1 -> 20f
            2 -> 17f
            3 -> 15.5f
            else -> 14.5f
        }
        return mdText(ctx, block.text, size, C.text, bold = true, lineHeightDp = 5)
    }

    private fun paragraph(ctx: Context, text: String): TextView =
        mdText(ctx, text, 15f, C.body, lineHeightDp = 6)

    private fun quote(ctx: Context, text: String): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundBg(C.soft, 8)
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        val bar = View(ctx).apply {
            background = roundBg(C.text3, 2)
            layoutParams = LinearLayout.LayoutParams(dp(3), LinearLayout.LayoutParams.MATCH_PARENT)
        }
        row.addView(bar)
        val body = mdText(ctx, text, 14f, C.text2, lineHeightDp = 5)
        row.addView(body, lp(0, -2, 1f, l = 10))
        return row
    }

    private fun list(ctx: Context, items: List<MdListItem>): LinearLayout {
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        items.forEach { item ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.TOP
                setPadding(dp(item.level * 16), 0, 0, 0)
            }
            val marker = TextView(ctx).apply {
                text = item.marker
                setTextColor(C.text2)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                typeface = Typeface.MONOSPACE
                includeFontPadding = false
                gravity = Gravity.TOP or Gravity.END
                setPadding(0, dp(2), 0, 0)
                layoutParams = LinearLayout.LayoutParams(dp(26), LinearLayout.LayoutParams.WRAP_CONTENT)
                    .also { it.rightMargin = dp(6) }
            }
            row.addView(marker)
            val body = mdText(ctx, item.text, 14.5f, C.body, lineHeightDp = 5)
            row.addView(body, lp(0, -2, 1f))
            box.addView(row, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).also { it.topMargin = dp(5) })
        }
        return box
    }

    private fun codeBlock(ctx: Context, block: MdBlock.Code): LinearLayout {
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(C.codeBg, 10)
            clipToOutline = true
        }

        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(11), dp(6), dp(7), dp(6))
        }
        val lang = TextView(ctx).apply {
            text = CodeHighlighter.label(block.lang) ?: "CODE"
            setTextColor(C.text3)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = ResourcesCompat.getFont(ctx, R.font.jetbrains_mono_bold)
                ?: Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
            includeFontPadding = false
        }
        head.addView(lang)
        head.addView(View(ctx), lp(0, 1, 1f))

        val copyLabel = TextView(ctx).apply {
            text = "复制"
            setTextColor(C.text2)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            includeFontPadding = false
        }
        val copyIcon = IconView(ctx, Ico.COPY, 13, C.text2)
        val copy = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = roundBg(C.soft, 7)
        }
        copy.addView(copyIcon, LinearLayout.LayoutParams(dp(13), dp(13)).also { it.rightMargin = dp(4) })
        copy.addView(copyLabel)
        copy.pressable(scale = 1f, ink = Ink.neutral, radiusDp = 7f)
        copy.setOnClickListener {
            val clipboard = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("code", block.code))
            Toast.makeText(ctx, "代码已复制", Toast.LENGTH_SHORT).show()
            copyLabel.text = "已复制"
            copyLabel.setTextColor(C.okInk)
            copyIcon.tint = C.okInk
            copy.postDelayed({
                copyLabel.text = "复制"
                copyLabel.setTextColor(C.text2)
                copyIcon.tint = C.text2
            }, 1200)
        }
        head.addView(copy)
        box.addView(head, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ))
        box.addView(View(ctx).apply {
            setBackgroundColor(C.hairline)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
        })

        val body = TextView(ctx).apply {
            text = CodeHighlighter.highlight(block.code, block.lang)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(C.body)
            typeface = ResourcesCompat.getFont(ctx, R.font.jetbrains_mono_regular)
                ?: Typeface.MONOSPACE
            includeFontPadding = false
            setLineSpacing(dpf(4f), 1f)
            setHorizontallyScrolling(true)
            setTextIsSelectable(true)
            setPadding(dp(12), dp(10), dp(12), dp(12))
        }
        val scroller = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(body, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ))
        }
        box.addView(scroller, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ))
        return box
    }

    private fun table(ctx: Context, block: MdBlock.Table, maxWidthPx: Int): LinearLayout {
        val widths = columnWidths(ctx, block, maxWidthPx)
        val total = widths.sum()
        val table = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(C.card, 10, 1, C.hairline)
            clipToOutline = true
        }
        table.addView(tableRow(ctx, block.header, widths, block.aligns, header = true))
        table.addView(rowDivider(ctx))
        block.rows.forEachIndexed { index, cells ->
            table.addView(tableRow(ctx, cells, widths, block.aligns, header = false))
            if (index != block.rows.lastIndex) table.addView(rowDivider(ctx))
        }

        val scroller = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(table, ViewGroup.LayoutParams(total, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        val holder = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        holder.addView(scroller, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ))
        if (total > maxWidthPx) {
            holder.addView(TextView(ctx).apply {
                text = "↔ 左右滑动查看完整表格"
                setTextColor(C.text3)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                includeFontPadding = false
                setPadding(dp(4), dp(5), 0, 0)
            })
        }
        return holder
    }

    private fun tableRow(
        ctx: Context,
        cells: List<String>,
        widths: IntArray,
        aligns: List<TableAlign>,
        header: Boolean,
    ): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            if (header) setBackgroundColor(C.soft)
        }
        for (index in widths.indices) {
            val cell = mdText(
                ctx,
                cells.getOrElse(index) { "" },
                13.5f,
                if (header) C.text else C.body,
                bold = header,
                lineHeightDp = 4,
            )
            cell.setPadding(dp(10), dp(8), dp(10), dp(8))
            cell.gravity = when (aligns.getOrElse(index) { TableAlign.LEFT }) {
                TableAlign.LEFT -> Gravity.START or Gravity.TOP
                TableAlign.CENTER -> Gravity.CENTER_HORIZONTAL or Gravity.TOP
                TableAlign.RIGHT -> Gravity.END or Gravity.TOP
            }
            cell.textAlignment = when (aligns.getOrElse(index) { TableAlign.LEFT }) {
                TableAlign.LEFT -> View.TEXT_ALIGNMENT_VIEW_START
                TableAlign.CENTER -> View.TEXT_ALIGNMENT_CENTER
                TableAlign.RIGHT -> View.TEXT_ALIGNMENT_VIEW_END
            }
            row.addView(cell, LinearLayout.LayoutParams(widths[index], LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        return row
    }

    private fun rowDivider(ctx: Context): View = View(ctx).apply {
        setBackgroundColor(C.hairline)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
    }

    private fun columnWidths(ctx: Context, block: MdBlock.Table, maxWidthPx: Int): IntArray {
        val columns = block.header.size
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = dpf(13.5f)
            typeface = Typeface.DEFAULT
        }
        val headerPaint = Paint(bodyPaint).apply { typeface = Typeface.DEFAULT_BOLD }
        val widths = IntArray(columns)
        val minWidth = dp(64)
        val maxWidth = dp(220)
        for (column in 0 until columns) {
            var textWidth = headerPaint.measureText(plain(block.header[column]))
            for (row in block.rows) {
                textWidth = maxOf(textWidth, bodyPaint.measureText(plain(row.getOrElse(column) { "" })))
            }
            widths[column] = (textWidth + dp(20)).toInt().coerceIn(minWidth, maxWidth)
        }

        val available = maxWidthPx - dp(2)
        var total = widths.sum()
        if (total < available && total > 0) {
            val extra = available - total
            var used = 0
            for (index in widths.indices) {
                val add = extra * widths[index] / total
                widths[index] += add
                used += add
            }
            widths[widths.lastIndex] += extra - used
            total = available
        }
        return widths
    }

    private fun plain(text: String): String = text
        .replace(Regex("""!?\[([^\]]*)]\([^)]*\)"""), "$1")
        .replace(Regex("""[`*_~]"""), "")

    private fun divider(ctx: Context): View = View(ctx).apply {
        setBackgroundColor(C.line)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
    }

    private fun mdText(
        ctx: Context,
        text: String,
        sizeSp: Float,
        color: Int,
        bold: Boolean = false,
        lineHeightDp: Int = 6,
    ): TextView {
        val inline = InlineParser.render(text)
        val view = TextView(ctx).apply {
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            includeFontPadding = false
            breakStrategy = Layout.BREAK_STRATEGY_HIGH_QUALITY
            hyphenationFrequency = Layout.HYPHENATION_FREQUENCY_NORMAL
            setLineSpacing(dpf(lineHeightDp), 1f)
            ellipsize = null
            maxLines = Int.MAX_VALUE
            setText(inline.text)
            if (inline.hasLink) {
                movementMethod = LinkMovementMethod.getInstance()
                isClickable = true
                highlightColor = Color.TRANSPARENT
            }
        }
        if (TextUtils.isEmpty(inline.text)) view.text = ""
        return view
    }
}
