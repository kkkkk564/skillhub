package com.skillhub.app.md

import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import android.text.style.URLSpan
import com.skillhub.app.ui.C

data class InlineText(val text: CharSequence, val hasLink: Boolean)

/** 行内 Markdown：粗体、斜体、删除线、行内代码、链接、反斜杠转义。 */
object InlineParser {

    private val tokenRe = Regex(
        """\\[\`*_{}\[\]()#+\-.!~|>]""" +
            """|`([^`\n]+)`""" +
            """|\[([^\]]+)\]\(([^)\s]+)(?:\s+"[^"]*")?\)""" +
            """|<((?:https?|mailto):[^>\s]+)>""" +
            """|~~([^~\n]+)~~""" +
            """|\*\*([^*\n]+)\*\*""" +
            """|__([^_\n]+)__""" +
            """|(?<!\*)\*([^*\n]+)\*(?!\*)""" +
            """|(?<![A-Za-z0-9_])_([^_\n]+)_(?![A-Za-z0-9_])""",
    )

    fun render(text: String): InlineText {
        val out = SpannableStringBuilder()
        var last = 0
        var hasLink = false

        for (match in tokenRe.findAll(text)) {
            out.append(text, last, match.range.first)
            val start = out.length
            val groups = match.groupValues

            when {
                match.value.startsWith("\\") -> {
                    out.append(match.value.substring(1))
                }

                groups[1].isNotEmpty() -> {
                    out.append(groups[1])
                    out.setSpan(
                        BackgroundColorSpan(C.codeBg), start, out.length,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
                    )
                    out.setSpan(
                        ForegroundColorSpan(C.dangerInk), start, out.length,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
                    )
                    out.setSpan(
                        android.text.style.TypefaceSpan("monospace"), start, out.length,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
                    )
                }

                groups[2].isNotEmpty() && groups[3].isNotEmpty() -> {
                    appendLink(out, start, groups[2], groups[3])?.let { hasLink = true }
                }

                groups[4].isNotEmpty() -> {
                    appendLink(out, start, groups[4], groups[4])?.let { hasLink = true }
                }

                groups[5].isNotEmpty() -> {
                    out.append(groups[5])
                    out.setSpan(
                        StrikethroughSpan(), start, out.length,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
                    )
                }

                groups[6].isNotEmpty() -> appendBold(out, start, groups[6])
                groups[7].isNotEmpty() -> appendBold(out, start, groups[7])

                groups[8].isNotEmpty() -> appendItalic(out, start, groups[8])
                groups[9].isNotEmpty() -> appendItalic(out, start, groups[9])
            }

            last = match.range.last + 1
        }

        out.append(text, last, text.length)
        return InlineText(out, hasLink)
    }

    private fun appendBold(out: SpannableStringBuilder, start: Int, text: String) {
        out.append(text)
        out.setSpan(
            StyleSpan(Typeface.BOLD), start, out.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
    }

    private fun appendItalic(out: SpannableStringBuilder, start: Int, text: String) {
        out.append(text)
        out.setSpan(
            StyleSpan(Typeface.ITALIC), start, out.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
    }

    private fun appendLink(
        out: SpannableStringBuilder,
        start: Int,
        label: String,
        url: String,
    ): Unit? {
        out.append(label)
        if (!isSafeUrl(url)) return null
        out.setSpan(
            URLSpan(url), start, out.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        out.setSpan(
            ForegroundColorSpan(C.primary), start, out.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        out.setSpan(
            UnderlineSpan(), start, out.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        return Unit
    }

    private fun isSafeUrl(url: String): Boolean {
        val value = url.trim()
        return value.startsWith("http://") ||
            value.startsWith("https://") ||
            value.startsWith("mailto:")
    }
}
