package com.skillhub.app.skill

/**
 * 客户端本地预校验（D5）：规则与后端 `com.skillhub.skill.SkillFile` 对齐，
 * 目的是把「格式不对」在提交前就地报出来，而不是等服务端 400 再弹 toast。
 *
 * 注意：**最终以服务端校验为准**——这里只做同规则的提前拦截，
 * 所以宁可漏放（交给服务端）也不要错杀。
 */
object SkillValidator {

    const val MAX_NAME_LENGTH = 40
    const val MAX_DESCRIPTION_LENGTH = 200

    private val VERSION = Regex("^\\d+\\.\\d+\\.\\d+$")

    /** 校验结果：要么带解析出的字段，要么带第一条错误 */
    sealed class Result {
        data class Ok(val name: String, val description: String, val version: String, val body: String) : Result()
        data class Err(val message: String, val field: String) : Result()
    }

    /**
     * 拆 frontmatter 并做业务校验。
     * 头部按「key: value」逐行读（与后端 YAML 的常见写法一致）；
     * 解析不了的复杂 YAML 交给服务端判，这里不试图完整实现 YAML。
     */
    fun validate(text: String?): Result {
        if (text.isNullOrBlank()) return Result.Err("内容不能为空", "contentMd")

        val content = text.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        if (!content.startsWith("---")) {
            return Result.Err("技能内容必须以 frontmatter 开头（第一行写 ---）", "frontmatter")
        }
        val firstLineEnd = content.indexOf('\n')
        if (firstLineEnd < 0 || content.substring(0, firstLineEnd).trim() != "---") {
            return Result.Err("frontmatter 起始行必须是单独的 ---", "frontmatter")
        }
        val closing = content.indexOf("\n---", firstLineEnd)
        if (closing < 0) {
            return Result.Err("frontmatter 没有闭合（缺少第二行 ---）", "frontmatter")
        }

        val head = content.substring(firstLineEnd + 1, closing + 1)
        var body = content.substring(closing + 4)
        if (body.startsWith("\n")) body = body.substring(1)

        val meta = LinkedHashMap<String, String>()
        for (rawLine in head.split('\n')) {
            val line = rawLine.trimEnd()
            if (line.isBlank()) continue
            // 缩进行属于上一级的列表/嵌套值，本地不解析（如 tags 的 `- 测试`），交给服务端
            if (line.startsWith(" ") || line.startsWith("\t")) continue
            val idx = line.indexOf(':')
            if (idx <= 0) {
                return Result.Err("frontmatter 第「${line.take(20)}」行不是合法的 key: value", "frontmatter")
            }
            meta[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
        }

        for (field in listOf("name", "description", "version")) {
            if (!meta.containsKey(field)) {
                return Result.Err("frontmatter 缺少必填字段：$field", field)
            }
        }

        val name = meta["name"].orEmpty().trim()
        if (name.isEmpty()) return Result.Err("name 不能为空", "name")
        if (name.codePointCount(0, name.length) > MAX_NAME_LENGTH) {
            return Result.Err("name 不能超过 $MAX_NAME_LENGTH 个字符", "name")
        }

        val description = meta["description"].orEmpty().trim()
        if (description.isEmpty()) return Result.Err("description 不能为空", "description")
        if (description.codePointCount(0, description.length) > MAX_DESCRIPTION_LENGTH) {
            return Result.Err("description 不能超过 $MAX_DESCRIPTION_LENGTH 个字符", "description")
        }

        val version = meta["version"].orEmpty().trim()
        if (!VERSION.matches(version)) {
            return Result.Err("version 必须是 x.y.z 形式，例如 1.0.0", "version")
        }

        if (body.isBlank()) return Result.Err("正文不能为空", "body")

        return Result.Ok(name, description, version, body.trim())
    }

    /**
     * 语义化版本比较：a > b 返回正数，相等 0，小于负数。
     * 入参已通过 [validate] 的 x.y.z 校验，这里按数字段逐位比。
     */
    fun compareVersion(a: String, b: String): Int {
        val pa = a.split('.')
        val pb = b.split('.')
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val na = pa.getOrNull(i)?.toIntOrNull() ?: 0
            val nb = pb.getOrNull(i)?.toIntOrNull() ?: 0
            if (na != nb) return na - nb
        }
        return 0
    }
}
