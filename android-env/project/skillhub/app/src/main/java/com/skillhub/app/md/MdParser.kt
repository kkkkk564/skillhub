package com.skillhub.app.md

/**
 * 轻量 Markdown 块级解析器（GFM 子集）。
 *
 * 只做详情页需要的事情：标题、段落、围栏代码、引用、列表、表格、分割线。
 * 不做 HTML、脚注、嵌套引用等；遇到不认识的语法按段落处理，保证内容不丢。
 */
object MdParser {

    private val headingRe = Regex("^(#{1,6})(?:\\s+(.*))?$")
    private val fenceRe = Regex("^\\s{0,3}(`{3,}|~{3,})(.*)$")
    private val bulletRe = Regex("^(\\s*)[-*+]\\s+(.*)$")
    private val orderedRe = Regex("^(\\s*)(\\d{1,9})[.)]\\s+(.*)$")
    private val tableDelimiterCell = Regex("^:?-{3,}:?$")

    fun parse(markdown: String): List<MdBlock> {
        val text = stripFrontMatter(markdown.replace("\r\n", "\n").replace('\r', '\n'))
        val lines = text.split('\n')
        val out = ArrayList<MdBlock>()
        var i = 0

        while (i < lines.size) {
            val line = lines[i]

            if (line.isBlank()) {
                i++
                continue
            }

            val fence = fenceRe.matchEntire(line)
            if (fence != null) {
                val token = fence.groupValues[1]
                val info = fence.groupValues[2].trim()
                val indent = line.indexOf(token).coerceAtLeast(0)
                val code = ArrayList<String>()
                var j = i + 1
                while (j < lines.size) {
                    val current = lines[j]
                    if (current.trim().startsWith(token)) break
                    code += if (indent > 0 && current.startsWith(" ".repeat(indent))) {
                        current.substring(indent)
                    } else {
                        current
                    }
                    j++
                }
                out += MdBlock.Code(languageOf(info), code.joinToString("\n").trimEnd('\n'))
                i = if (j < lines.size) j + 1 else j
                continue
            }

            val heading = headingRe.matchEntire(line)
            if (heading != null) {
                val level = heading.groupValues[1].length
                val body = heading.groupValues[2]
                    .replace(Regex("\\s+#+\\s*$"), "")
                    .trim()
                out += MdBlock.Heading(level, body)
                i++
                continue
            }

            if (isDivider(line)) {
                out += MdBlock.Divider
                i++
                continue
            }

            if (i + 1 < lines.size && isTableStart(lines, i)) {
                val header = splitTableRow(lines[i])
                val delimiter = splitTableRow(lines[i + 1])
                val aligns = delimiter.map {
                    val left = it.startsWith(":")
                    val right = it.endsWith(":")
                    when {
                        left && right -> TableAlign.CENTER
                        right -> TableAlign.RIGHT
                        else -> TableAlign.LEFT
                    }
                }
                val rows = ArrayList<List<String>>()
                var j = i + 2
                while (j < lines.size) {
                    val current = lines[j]
                    if (current.isBlank() || !current.contains('|')) break
                    val cells = splitTableRow(current)
                    rows += List(header.size) { index -> cells.getOrElse(index) { "" } }
                    j++
                }
                out += MdBlock.Table(header, aligns, rows)
                i = j
                continue
            }

            if (line.trimStart().startsWith(">")) {
                val quote = ArrayList<String>()
                var j = i
                while (j < lines.size && lines[j].trimStart().startsWith(">")) {
                    var body = lines[j].trimStart().substring(1)
                    if (body.startsWith(" ")) body = body.substring(1)
                    quote += body
                    j++
                }
                out += MdBlock.Quote(quote.joinToString("\n").trimEnd())
                i = j
                continue
            }

            val list = parseList(lines, i)
            if (list != null) {
                out += list.first
                i = list.second
                continue
            }

            val paragraph = ArrayList<String>()
            var j = i
            while (j < lines.size && lines[j].isNotBlank() && !startsBlock(lines, j)) {
                paragraph += lines[j].trim()
                j++
            }
            if (paragraph.isEmpty()) {
                i++
            } else {
                out += MdBlock.Paragraph(paragraph.joinToString("\n"))
                i = j
            }
        }

        return out
    }

    fun stripFrontMatter(markdown: String): String {
        val text = markdown.replace("\r\n", "\n").replace('\r', '\n')
        if (!text.startsWith("---\n")) return text
        val lines = text.split('\n')
        if (lines.firstOrNull()?.trim() != "---") return text
        for (i in 1 until lines.size) {
            val trimmed = lines[i].trim()
            if (trimmed == "---" || trimmed == "...") {
                return lines.drop(i + 1).joinToString("\n").trimStart('\n')
            }
        }
        return text
    }

    private fun parseList(lines: List<String>, start: Int): Pair<MdBlock, Int>? {
        val items = ArrayList<MdListItem>()
        var i = start
        while (i < lines.size) {
            val bullet = bulletRe.matchEntire(lines[i])
            val ordered = orderedRe.matchEntire(lines[i])
            if (bullet == null && ordered == null) break

            val indent = (bullet?.groupValues?.get(1) ?: ordered!!.groupValues[1])
                .replace("\t", "  ").length
            val level = when {
                indent <= 0 -> 0
                indent <= 2 -> 1
                indent <= 4 -> 2
                else -> 3
            }
            val isOrdered = bullet == null
            val marker = if (isOrdered) "${ordered!!.groupValues[2]}." else "•"
            var body = if (isOrdered) ordered!!.groupValues[3] else bullet!!.groupValues[2]
            i++

            // 支持列表项的续行（缩进比标记更深），避免长段落被拆成多个条目。
            while (i < lines.size && lines[i].isNotBlank() && !startsBlock(lines, i)) {
                val continuation = lines[i]
                val lead = continuation.takeWhile { it == ' ' || it == '\t' }
                    .replace("\t", "  ").length
                if (lead <= indent) break
                body += "\n" + continuation.trim()
                i++
            }
            items += MdListItem(level, isOrdered, marker, body)
        }
        return if (items.isEmpty()) null else MdBlock.ListBlock(items) to i
    }

    private fun startsBlock(lines: List<String>, index: Int): Boolean {
        val line = lines[index]
        if (line.isBlank()) return true
        if (fenceRe.matches(line)) return true
        if (headingRe.matches(line)) return true
        if (isDivider(line)) return true
        if (line.trimStart().startsWith(">")) return true
        if (bulletRe.matches(line) || orderedRe.matches(line)) return true
        if (index + 1 < lines.size && isTableStart(lines, index)) return true
        return false
    }

    private fun isTableStart(lines: List<String>, index: Int): Boolean {
        if (!lines[index].contains('|')) return false
        if (index + 1 >= lines.size) return false
        val header = splitTableRow(lines[index])
        val delimiter = splitTableRow(lines[index + 1])
        if (header.isEmpty() || delimiter.size != header.size) return false
        return delimiter.all { tableDelimiterCell.matches(it.trim()) }
    }

    /** 拆分表格行，支持 `\|` 转义；允许行首/行尾省略竖线。 */
    fun splitTableRow(line: String): List<String> {
        var text = line.trim()
        if (text.startsWith("|")) text = text.substring(1)
        if (text.endsWith("|") && (text.length < 2 || text[text.length - 2] != '\\')) {
            text = text.dropLast(1)
        }

        val cells = ArrayList<String>()
        val cell = StringBuilder()
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch == '\\' && i + 1 < text.length && text[i + 1] == '|') {
                cell.append('|')
                i += 2
            } else if (ch == '|') {
                cells += cell.toString().trim()
                cell.clear()
                i++
            } else {
                cell.append(ch)
                i++
            }
        }
        cells += cell.toString().trim()
        return cells
    }

    private fun isDivider(line: String): Boolean {
        val compact = line.trim().replace(" ", "")
        if (compact.length < 3) return false
        return compact.all { it == '-' } || compact.all { it == '*' } || compact.all { it == '_' }
    }

    private fun languageOf(info: String): String? {
        if (info.isBlank()) return null
        var token = info.substringBefore(' ').trim()
        if (token.startsWith("{.") && token.endsWith("}")) {
            token = token.substring(2, token.length - 1)
        }
        token = token.removePrefix(".").lowercase()
        return token.ifBlank { null }
    }
}
