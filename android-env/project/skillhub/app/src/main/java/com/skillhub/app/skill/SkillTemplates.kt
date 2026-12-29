package com.skillhub.app.skill

import com.skillhub.app.ui.Ico

/**
 * 发布页「模板一键插入」的内置骨架（2.1.0）。
 * 每条 md 都是完整合法的技能文件（过 [SkillValidator]），插入后可直接发布或继续改。
 * 文案与 docs/design/publish-template/prototype.html 的 TEMPLATES 保持一致。
 */
data class SkillTemplate(
    val icon: Ico,
    /** 选择层里的展示名（通用技能的 md 里 name 是「我的技能」，留给用户改） */
    val name: String,
    val desc: String,
    val md: String,
)

object SkillTemplates {

    val all: List<SkillTemplate> = listOf(
        SkillTemplate(
            Ico.PLUS, "通用技能", "空白骨架：何时使用 / 怎么做 / 示例",
            """
            ---
            name: 我的技能
            description: 一句话说清它解决什么问题
            version: 1.0.0
            ---

            ## 什么时候用

            ## 怎么做
            1.
            2.
            3.

            ## 示例

            ## 注意事项
            """.trimIndent() + "\n"
        ),
        SkillTemplate(
            Ico.PERSON, "会议纪要", "把录音转写整理成结构化纪要",
            """
            ---
            name: 会议纪要
            description: 把录音转写整理成结构化会议纪要
            version: 1.0.0
            ---

            ## 什么时候用
            拿到一段会议录音转写，需要快速产出可分发的纪要。

            ## 怎么做
            1. 提取会议主题、时间、参会人。
            2. 按议题归纳讨论要点与结论。
            3. 单列「待办事项」，标注负责人与截止时间。
            4. 输出 Markdown，标题层级不超过三级。

            ## 输出格式
            # 会议纪要：{主题}
            - 时间 / 参会人
            ## 议题与结论
            ## 待办事项（负责人 · 截止）

            ## 注意事项
            - 不臆造未发言内容；存疑处标注「待确认」。
            """.trimIndent() + "\n"
        ),
        SkillTemplate(
            Ico.STAR, "小红书爆款标题", "生成高点击率标题与正文骨架",
            """
            ---
            name: 小红书爆款标题
            description: 生成高点击率的小红书标题与正文骨架
            version: 1.0.0
            ---

            ## 什么时候用
            给定一个主题，产出适合小红书的标题与正文。

            ## 怎么做
            1. 给 5 个标题：数字法 / 反差法 / 痛点法 / 身份代入 / 悬念。
            2. 每个标题 ≤ 20 字，带 1–2 个 emoji。
            3. 正文按「钩子 → 干货分点 → 行动号召」三段。
            4. 结尾给 3–5 个话题标签。

            ## 注意事项
            - 不夸大功效，不写绝对化用语。
            """.trimIndent() + "\n"
        ),
        SkillTemplate(
            Ico.EDIT, "简历优化", "按目标岗位改写经历，量化成果",
            """
            ---
            name: 简历优化
            description: 按目标岗位改写经历，量化成果
            version: 1.0.0
            ---

            ## 什么时候用
            有一份原始简历和目标岗位 JD，需要针对性优化。

            ## 怎么做
            1. 解析 JD 关键词，对齐简历技能与经历。
            2. 每条经历用 STAR 法则：情境 / 任务 / 行动 / 结果。
            3. 结果尽量量化（提升 X%、节省 Y 小时）。
            4. 删除与岗位无关的内容，控制在一页。

            ## 注意事项
            - 不虚构经历；量化数据需可追溯。
            """.trimIndent() + "\n"
        ),
        SkillTemplate(
            Ico.SORT, "SQL 优化", "诊断慢查询，给出索引与改写建议",
            """
            ---
            name: SQL 优化
            description: 诊断慢查询，给出索引与改写建议
            version: 1.0.0
            ---

            ## 什么时候用
            拿到一条慢 SQL 与表结构，需要定位瓶颈并优化。

            ## 怎么做
            1. 读 EXPLAIN，关注 type、rows、Extra。
            2. 检查是否全表扫描、文件排序、临时表。
            3. 给出索引建议（联合索引顺序、覆盖索引）。
            4. 提供改写后的 SQL 与预期收益。

            ## 注意事项
            - 索引建议要评估写入成本；大表加索引提示锁表风险。
            """.trimIndent() + "\n"
        ),
        SkillTemplate(
            Ico.MAIL, "商务英文邮件", "得体专业的英文邮件骨架",
            """
            ---
            name: 商务英文邮件
            description: 得体专业的英文商务邮件骨架
            version: 1.0.0
            ---

            ## 什么时候用
            需要写一封专业、礼貌的英文商务邮件。

            ## 怎么做
            1. Subject：简明扼要，含关键动作。
            2. Greeting：Dear {Name} / Hi {Name}。
            3. Opening：一句说明来意。
            4. Body：分点陈述请求或信息。
            5. Closing：明确下一步与期限。
            6. Sign-off：Best regards, {Name}。

            ## 注意事项
            - 语气正式但不僵硬；避免缩写与俚语。
            """.trimIndent() + "\n"
        ),
    )

    /**
     * 正文起始位置（frontmatter 闭合 --- 之后），插入模板后把光标放到这里。
     * 拆法与 [SkillValidator.validate] 的 body 提取完全一致；没有合法头部时返回 0。
     */
    fun bodyStart(md: String): Int {
        val firstLineEnd = md.indexOf('\n')
        if (firstLineEnd < 0 || md.substring(0, firstLineEnd).trim() != "---") return 0
        val closing = md.indexOf("\n---", firstLineEnd)
        if (closing < 0) return 0
        var pos = closing + 4
        if (pos < md.length && md[pos] == '\n') pos++
        return pos.coerceIn(0, md.length)
    }
}