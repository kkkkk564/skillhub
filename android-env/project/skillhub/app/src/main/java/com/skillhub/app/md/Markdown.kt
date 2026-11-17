package com.skillhub.app.md

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.skillhub.app.ui.C
import com.skillhub.app.ui.dp
import com.skillhub.app.ui.dpf
import com.skillhub.app.ui.roundBg

/**
 * Markdown 子集渲染器：标题 / 无序列表 / 有序列表 / 引用 / 分割线 / 代码块 / 行内粗体与代码。
 * 输出一个纵向 LinearLayout，可直接塞进卡片。
 */
object Md {

    /** 去掉开头的 YAML front matter（`---` 包裹的元信息块），发布正文里它只是元数据。 */
    fun stripFrontMatter(md: String): String {
        val norm = md.replace("\r\n", "\n").replace("\r", "\n")
        val lines = norm.split('\n')
        if (lines.isEmpty() || lines[0].trim() != "---") return norm
        var end = -1
        for (k in 1 until lines.size) {
            val t = lines[k].trim()
            if (t == "---" || t == "...") { end = k; break }
        }
        if (end <= 0) return norm
        return lines.subList(end + 1, lines.size).joinToString("\n").trimStart('\n')
    }

    fun render(ctx: Context, md: String): LinearLayout {
        val root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val lines = stripFrontMatter(md).split('\n')
        var i = 0
        var pendingBlank = false

        while (i < lines.size) {
            val raw = lines[i]
            val line = raw.trimEnd()
            val t = line.trim()

            if (t.startsWith("```")) {
                val buf = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    buf.append(lines[i]).append('\n')
                    i++
                }
                i++
                root.addView(codeBlock(ctx, buf.toString().trimEnd('\n')))
                pendingBlank = false
                continue
            }

            when {
                t.isEmpty() -> pendingBlank = true

                t == "---" || t == "***" || t == "___" -> {
                    root.addView(View(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
                            .also { it.topMargin = dp(12); it.bottomMargin = dp(12) }
                        setBackgroundColor(C.line)
                    })
                }

                t.startsWith("#") -> {
                    val level = t.takeWhile { it == '#' }.length.coerceAtMost(4)
                    val body = t.drop(level).trim()
                    val size = when (level) { 1 -> 20f; 2 -> 17f; 3 -> 15.5f; else -> 14.5f }
                    val tv = ctx.mdText(body, size, C.text, bold = true)
                    tv.layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    ).also { it.topMargin = if (root.childCount == 0) 0 else dp(14); it.bottomMargin = dp(6) }
                    root.addView(tv)
                }

                t.startsWith(">") -> {
                    val body = t.trimStart('>').trim()
                    val row = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                        ).also { it.topMargin = dp(6) }
                    }
                    row.addView(View(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(3), ViewGroup.LayoutParams.MATCH_PARENT)
                        setBackground(roundBg(C.text3, 2))
                    })
                    val tv = ctx.mdText(body, 14.5f, C.text2)
                    tv.setPadding(dp(10), 0, 0, 0)
                    row.addView(tv, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    root.addView(row)
                }

                isBullet(t) || isOrdered(t) -> {
                    val ordered = isOrdered(t)
                    val body = if (ordered) t.replaceFirst(Regex("^\\d+[.)]\\s*"), "") else t.drop(2)
                    val marker = if (ordered) t.takeWhile { it.isDigit() } + "." else "•"
                    val row = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                        ).also { it.topMargin = dp(5) }
                    }
                    val dot = TextView(ctx).apply {
                        text = marker
                        setTextColor(C.text3)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
                        includeFontPadding = false
                        gravity = Gravity.TOP
                        minWidth = dp(18)
                    }
                    row.addView(dot, LinearLayout.LayoutParams(dp(18), ViewGroup.LayoutParams.WRAP_CONTENT))
                    row.addView(
                        ctx.mdText(body, 14.5f, C.body),
                        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    )
                    root.addView(row)
                }

                else -> {
                    val tv = ctx.mdText(t, 14.5f, C.body)
                    tv.layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    ).also { it.topMargin = if (pendingBlank) dp(8) else dp(5) }
                    root.addView(tv)
                }
            }
            pendingBlank = false
            i++
        }
        return root
    }

    private fun isBullet(t: String) = t.startsWith("- ") || t.startsWith("* ") || t.startsWith("+ ")

    private fun isOrdered(t: String) = Regex("^\\d+[.)]\\s+").containsMatchIn(t)

    private fun codeBlock(ctx: Context, code: String): View {
        val tv = TextView(ctx).apply {
            text = code
            typeface = Typeface.MONOSPACE
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(C.body)
            setLineSpacing(dpf(4f), 1f)
            includeFontPadding = false
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackground(roundBg(C.soft, 10))
            isHorizontalScrollBarEnabled = true
        }
        val hsv = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            addView(tv)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).also { it.topMargin = dp(8); it.bottomMargin = dp(4) }
        }
        return hsv
    }

    /** 解析行内 **粗体** 与 `代码`（去掉标记符本身） */
    fun inline(ctx: Context, s: String): CharSequence {
        val re = Regex("\\*\\*(.+?)\\*\\*|`([^`]+)`")
        val sb = SpannableStringBuilder()
        var last = 0
        for (m in re.findAll(s)) {
            sb.append(s, last, m.range.first)
            val boldText = m.groups[1]?.value
            val codeText = m.groups[2]?.value
            val start = sb.length
            if (boldText != null) {
                sb.append(boldText)
                sb.setSpan(
                    StyleSpan(Typeface.BOLD), start, sb.length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            } else if (codeText != null) {
                sb.append(codeText)
                sb.setSpan(
                    TypefaceSpan("monospace"), start, sb.length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                sb.setSpan(
                    BackgroundColorSpan(Color.parseColor("#F1F2F5")), start, sb.length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                sb.setSpan(
                    ForegroundColorSpan(Color.parseColor("#B42318")), start, sb.length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
            last = m.range.last + 1
        }
        sb.append(s, last, s.length)
        return sb
    }

    private fun Context.mdText(s: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = inline(this@mdText, s)
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            includeFontPadding = false
            setLineSpacing(dpf(6f), 1f)
        }
}
