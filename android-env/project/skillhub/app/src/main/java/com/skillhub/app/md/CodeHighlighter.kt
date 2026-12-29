package com.skillhub.app.md

import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import com.skillhub.app.ui.C

/**
 * 轻量代码高亮：按规则从高优先级到低优先级着色，已着色的区间不重复涂。
 * 不追求编译器级准确，目标是让常见片段在手机上有可读的层次。
 */
object CodeHighlighter {

    private data class Rule(val regex: Regex, val color: Int, val italic: Boolean = false)

    private val labels = mapOf(
        "kotlin" to "KOTLIN", "java" to "JAVA", "python" to "PYTHON",
        "javascript" to "JAVASCRIPT", "typescript" to "TYPESCRIPT", "json" to "JSON",
        "bash" to "BASH", "sql" to "SQL", "yaml" to "YAML", "xml" to "XML",
        "css" to "CSS", "http" to "HTTP",
    )

    fun label(lang: String?): String? {
        val normalized = normalize(lang)
        if (normalized.isBlank()) return null
        return labels[normalized] ?: normalized.uppercase().take(12)
    }

    fun highlight(code: String, lang: String?): CharSequence {
        val rules = rulesFor(normalize(lang))
        if (rules.isNullOrEmpty() || code.isEmpty()) return code

        val out = SpannableString(code)
        val painted = BooleanArray(code.length)
        for (rule in rules) {
            for (match in rule.regex.findAll(code)) {
                val start = match.range.first
                val end = match.range.last + 1
                if (start < 0 || end <= start) continue
                var overlap = false
                for (i in start until end) {
                    if (painted[i]) {
                        overlap = true
                        break
                    }
                }
                if (overlap) continue

                out.setSpan(
                    ForegroundColorSpan(rule.color), start, end,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
                if (rule.italic) {
                    out.setSpan(
                        StyleSpan(Typeface.ITALIC), start, end,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
                    )
                }
                for (i in start until end) painted[i] = true
            }
        }
        return out
    }

    private fun normalize(lang: String?): String {
        val value = lang?.trim()?.lowercase()?.removePrefix("language-") ?: ""
        return when (value) {
            "kt", "kts" -> "kotlin"
            "py" -> "python"
            "js", "mjs", "cjs", "jsx" -> "javascript"
            "ts", "tsx" -> "typescript"
            "sh", "shell", "zsh", "console" -> "bash"
            "yml" -> "yaml"
            "htm", "html", "svg" -> "xml"
            "plaintext", "text", "txt" -> "text"
            else -> value
        }
    }

    private fun rulesFor(lang: String): List<Rule>? = when (lang) {
        "kotlin" -> jvmRules(KOTLIN_KEYWORDS)
        "java" -> jvmRules(JAVA_KEYWORDS)
        "python" -> pythonRules()
        "javascript" -> scriptRules(JS_KEYWORDS)
        "typescript" -> scriptRules(TS_KEYWORDS)
        "json" -> jsonRules()
        "bash" -> bashRules()
        "sql" -> sqlRules()
        "yaml" -> yamlRules()
        "xml" -> xmlRules()
        "css" -> cssRules()
        "http" -> httpRules()
        else -> null
    }

    private fun jvmRules(keywords: String): List<Rule> = listOf(
        Rule(rx("""//[^\n]*|/\*[\s\S]*?\*/""", RegexOption.DOT_MATCHES_ALL), C.codeComment, true),
        Rule(
            rx(TRIPLE_DOUBLE + """|"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*'"""),
            C.codeString,
        ),
        Rule(rx("""@[A-Za-z_]\w*"""), C.codeAttr),
        Rule(rx("""\b(?:0[xX][0-9a-fA-F_]+|\d[\d_]*(?:\.\d[\d_]*)?(?:[eE][+-]?\d+)?[fFdDlL]?)\b"""), C.codeNumber),
        Rule(rx("""\b(?:$keywords)\b"""), C.codeKeyword),
        Rule(rx("""\b[A-Z][A-Za-z0-9_]*\b"""), C.codeType),
        Rule(rx("""\b[a-z_][A-Za-z0-9_]*(?=\s*\()"""), C.codeFunc),
    )

    private fun pythonRules(): List<Rule> = listOf(
        Rule(rx("""#[^\n]*"""), C.codeComment, true),
        Rule(
            rx(
                TRIPLE_DOUBLE +
                    """|'''[\s\S]*?'''|"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*'""",
                RegexOption.DOT_MATCHES_ALL,
            ),
            C.codeString,
        ),
        Rule(rx("""@[A-Za-z_]\w*"""), C.codeAttr),
        Rule(rx("""\b(?:0[xX][0-9a-fA-F_]+|\d[\d_]*(?:\.\d[\d_]*)?(?:[eE][+-]?\d+)?j?)\b"""), C.codeNumber),
        Rule(rx("""\b(?:$PYTHON_KEYWORDS)\b"""), C.codeKeyword),
        Rule(rx("""\b(?:$PYTHON_TYPES)\b"""), C.codeType),
    )

    private fun scriptRules(keywords: String): List<Rule> = listOf(
        Rule(rx("""//[^\n]*|/\*[\s\S]*?\*/""", RegexOption.DOT_MATCHES_ALL), C.codeComment, true),
        Rule(
            rx("""`(?:\\.|[^`\\])*`|"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*'"""),
            C.codeString,
        ),
        Rule(rx("""\b(?:0[xX][0-9a-fA-F_]+|\d[\d_]*(?:\.\d[\d_]*)?(?:[eE][+-]?\d+)?n?)\b"""), C.codeNumber),
        Rule(rx("""\b(?:$keywords)\b"""), C.codeKeyword),
        Rule(rx("""\b[A-Z][A-Za-z0-9_]*\b"""), C.codeType),
        Rule(rx("""\b[a-z_$][A-Za-z0-9_$]*(?=\s*\()"""), C.codeFunc),
    )

    private fun jsonRules(): List<Rule> = listOf(
        Rule(rx("\"(?:\\\\.|[^\"\\\\])*\"(?=\\s*:)"), C.codeAttr),
        Rule(rx("\"(?:\\\\.|[^\"\\\\])*\""), C.codeString),
        Rule(rx("""\b-?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?\b"""), C.codeNumber),
        Rule(rx("""\b(?:true|false|null)\b"""), C.codeKeyword),
    )

    private fun bashRules(): List<Rule> = listOf(
        Rule(rx("""#[^\n]*"""), C.codeComment, true),
        Rule(rx(""""(?:\\.|[^"\\])*"|'[^']*'"""), C.codeString),
        Rule(rx("""\$\{?[A-Za-z_][A-Za-z0-9_]*\}?"""), C.codeAttr),
        Rule(rx("""\b(?:$BASH_KEYWORDS)\b"""), C.codeKeyword),
        Rule(rx("""\b\d+\b"""), C.codeNumber),
        Rule(
            rx(
                """(?m)^\s*(?:sudo|apt|apt-get|cd|echo|export|source|curl|wget|git|docker|kubectl|systemctl|grep|sed|awk|cat|chmod|chown|mkdir|rm|cp|mv|npm|pnpm|yarn|node|python|python3|pip|java|gradle|mvn|ssh|scp|tar|unzip)\b""",
            ),
            C.codeFunc,
        ),
    )

    private fun sqlRules(): List<Rule> = listOf(
        Rule(rx("""--[^\n]*|/\*[\s\S]*?\*/""", RegexOption.DOT_MATCHES_ALL), C.codeComment, true),
        Rule(rx("""'(?:''|\\.|[^'\\])*'"""), C.codeString),
        Rule(rx("""\b\d+(?:\.\d+)?\b"""), C.codeNumber),
        Rule(rx("""\b(?:$SQL_KEYWORDS)\b""", RegexOption.IGNORE_CASE), C.codeKeyword),
        Rule(rx("""\b[A-Za-z_]\w*(?=\s*\()"""), C.codeFunc),
    )

    private fun yamlRules(): List<Rule> = listOf(
        Rule(rx("""(?m)^\s*[\w.-]+(?=\s*:)"""), C.codeAttr),
        Rule(rx("""#[^\n]*"""), C.codeComment, true),
        Rule(rx(""""(?:\\.|[^"\\])*"|'[^']*'"""), C.codeString),
        Rule(rx("""\b(?:true|false|null|yes|no|on|off)\b""", RegexOption.IGNORE_CASE), C.codeKeyword),
        Rule(rx("""\b-?\d+(?:\.\d+)?\b"""), C.codeNumber),
        Rule(rx("""&\w+|\*\w+|!{1,2}\w+"""), C.codeTag),
    )

    private fun xmlRules(): List<Rule> = listOf(
        Rule(rx("""<!--[\s\S]*?-->""", RegexOption.DOT_MATCHES_ALL), C.codeComment, true),
        Rule(rx("""</?[A-Za-z_][\w:.-]*"""), C.codeTag),
        Rule(rx("""\b[\w:.-]+(?=\s*=)"""), C.codeAttr),
        Rule(rx(""""(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'"""), C.codeString),
        Rule(rx("""&\w+;"""), C.codeNumber),
    )

    private fun cssRules(): List<Rule> = listOf(
        Rule(rx("""/\*[\s\S]*?\*/""", RegexOption.DOT_MATCHES_ALL), C.codeComment, true),
        Rule(rx(""""(?:\\.|[^"\\])*"|'[^']*'"""), C.codeString),
        Rule(rx("""(?m)^\s*[-a-zA-Z]+(?=\s*:)"""), C.codeAttr),
        Rule(rx("""@[a-zA-Z-]+"""), C.codeKeyword),
        Rule(rx("""#[0-9a-fA-F]{3,8}\b"""), C.codeNumber),
        Rule(rx("""\b\d+(?:\.\d+)?(?:px|rem|em|%|vh|vw|s|ms|deg)?\b"""), C.codeNumber),
    )

    private fun httpRules(): List<Rule> = listOf(
        Rule(rx("""(?m)^(?:GET|POST|PUT|PATCH|DELETE|HEAD|OPTIONS|TRACE)\b"""), C.codeKeyword),
        Rule(rx("""(?m)^[A-Za-z-]+(?=:)"""), C.codeAttr),
        Rule(rx("""\b\d{3}\b"""), C.codeNumber),
    )

    private fun rx(pattern: String, vararg options: RegexOption): Regex =
        if (options.isEmpty()) Regex(pattern) else Regex(pattern, options.toSet())

    private const val TRIPLE_DOUBLE = "\"\"\"[\\s\\S]*?\"\"\""

    private const val KOTLIN_KEYWORDS =
        "as|break|class|continue|do|else|false|for|fun|if|in|interface|is|null|object|package|return|super|this|throw|true|try|typealias|typeof|val|var|when|while|by|catch|constructor|delegate|dynamic|field|file|finally|get|import|init|param|property|receiver|set|setparam|where|actual|abstract|annotation|companion|const|crossinline|data|enum|expect|external|final|infix|inline|inner|internal|lateinit|noinline|open|operator|out|override|private|protected|public|reified|sealed|suspend|tailrec|vararg|it"

    private const val JAVA_KEYWORDS =
        "abstract|assert|boolean|break|byte|case|catch|char|class|const|continue|default|do|double|else|enum|extends|final|finally|float|for|goto|if|implements|import|instanceof|int|interface|long|native|new|package|private|protected|public|return|short|static|strictfp|super|switch|synchronized|this|throw|throws|transient|try|void|volatile|while|true|false|null|var|record|sealed|permits|yield"

    private const val PYTHON_KEYWORDS =
        "and|as|assert|async|await|break|class|continue|def|del|elif|else|except|finally|for|from|global|if|import|in|is|lambda|nonlocal|not|or|pass|raise|return|try|while|with|yield|match|case"

    private const val PYTHON_TYPES =
        "str|int|float|bool|list|dict|set|tuple|bytes|bytearray|object|type|None|True|False|Exception|ValueError|RuntimeError|KeyError|IndexError|self|cls"

    private const val JS_KEYWORDS =
        "break|case|catch|class|const|continue|debugger|default|delete|do|else|export|extends|finally|for|function|if|import|in|instanceof|new|return|super|switch|this|throw|try|typeof|var|void|while|with|yield|let|static|async|await|of|get|set|true|false|null|undefined"

    private const val TS_KEYWORDS =
        "$JS_KEYWORDS|interface|type|enum|implements|namespace|declare|abstract|readonly|public|private|protected|keyof|infer|is|asserts|satisfies|override|as"

    private const val BASH_KEYWORDS =
        "if|then|else|elif|fi|for|while|do|done|case|esac|function|in|select|until|time|coproc|break|continue|return|local|export|readonly|declare|unset|shift|source"

    private const val SQL_KEYWORDS =
        "select|from|where|and|or|not|null|is|in|like|between|order|by|group|having|limit|offset|join|left|right|inner|outer|on|as|distinct|union|all|insert|into|values|update|set|delete|create|table|alter|drop|index|primary|key|foreign|references|default|not|exists|case|when|then|else|end|count|sum|avg|min|max|asc|desc|if|begin|commit|rollback|transaction|with|returning"
}
