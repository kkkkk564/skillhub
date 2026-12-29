package com.skillhub.app.md

/** Markdown 块级结构：解析与渲染分离，渲染层只认这些类型。 */
sealed interface MdBlock {

    data class Heading(val level: Int, val text: String) : MdBlock

    data class Paragraph(val text: String) : MdBlock

    data class Code(val lang: String?, val code: String) : MdBlock

    data class Quote(val text: String) : MdBlock

    data class ListBlock(val items: List<MdListItem>) : MdBlock

    data class Table(
        val header: List<String>,
        val aligns: List<TableAlign>,
        val rows: List<List<String>>,
    ) : MdBlock

    data object Divider : MdBlock
}

data class MdListItem(
    /** 0 为顶层，1 为一级缩进，最多 3 级。 */
    val level: Int,
    val ordered: Boolean,
    /** 展示用标记：有序列表保留原始序号（如 "3."），无序列表固定为 "•"。 */
    val marker: String,
    val text: String,
)

enum class TableAlign { LEFT, CENTER, RIGHT }
