package com.skillhub.app.md

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MdParserTest {

    @Test
    fun stripsFrontMatterAndParsesHeadingsAndParagraphs() {
        val md = """
            ---
            name: demo
            version: 1.0.0
            ---
            # 一级标题

            第一段
            第二行

            ### 三级标题
        """.trimIndent()

        val blocks = MdParser.parse(md)

        assertEquals(3, blocks.size)
        assertEquals(MdBlock.Heading(1, "一级标题"), blocks[0])
        assertEquals(MdBlock.Paragraph("第一段\n第二行"), blocks[1])
        assertEquals(MdBlock.Heading(3, "三级标题"), blocks[2])
    }

    @Test
    fun parsesFencedCodeWithLanguageAndPreservesIndent() {
        val md = """
            ```kotlin
            fun main() {
                println("hi")
            }
            ```
        """.trimIndent()

        val code = MdParser.parse(md).single() as MdBlock.Code

        assertEquals("kotlin", code.lang)
        assertEquals("fun main() {\n    println(\"hi\")\n}", code.code)
    }

    @Test
    fun parsesNestedListsAndOrderedMarkers() {
        val md = """
            - 顶层
              - 二级
                - 三级
            1. 第一步
            2. 第二步
        """.trimIndent()

        val list = MdParser.parse(md).single() as MdBlock.ListBlock

        assertEquals(5, list.items.size)
        assertEquals(listOf(0, 1, 2, 0, 0), list.items.map { it.level })
        assertEquals(listOf("•", "•", "•", "1.", "2."), list.items.map { it.marker })
        assertTrue(list.items.take(3).none { it.ordered })
        assertTrue(list.items.drop(3).all { it.ordered })
    }

    @Test
    fun parsesGfmTableWithAlignmentAndEscapedPipe() {
        val md = """
            | 能力 | 状态 | 说明 |
            |:---|:---:|---:|
            | 代码高亮 | 完成 | Kotlin / JSON |
            | 转义 | 完成 | a \| b |
        """.trimIndent()

        val table = MdParser.parse(md).single() as MdBlock.Table

        assertEquals(listOf("能力", "状态", "说明"), table.header)
        assertEquals(listOf(TableAlign.LEFT, TableAlign.CENTER, TableAlign.RIGHT), table.aligns)
        assertEquals(2, table.rows.size)
        assertEquals("a | b", table.rows[1][2])
    }

    @Test
    fun parsesQuoteDividerAndListContinuation() {
        val md = """
            > 第一行
            > 第二行

            ---

            - 一个很长的条目
              继续的说明
        """.trimIndent()

        val blocks = MdParser.parse(md)

        assertEquals(3, blocks.size)
        assertEquals(MdBlock.Quote("第一行\n第二行"), blocks[0])
        assertEquals(MdBlock.Divider, blocks[1])
        val item = (blocks[2] as MdBlock.ListBlock).items.single()
        assertEquals("一个很长的条目\n继续的说明", item.text)
    }

    @Test
    fun doesNotTreatPipeParagraphAsTableWithoutDelimiter() {
        val md = "输出待办：前端联调 | 待指定 | 下周三前 | P1"

        val block = MdParser.parse(md).single()

        assertEquals(MdBlock.Paragraph(md), block)
    }
}
