package com.skillhub.app.md

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.skillhub.app.ui.C
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MdRenderTest {

    private val ctx: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setup() {
        C.applyTheme(false)
    }

    @Test
    fun rendersTableCodeAndInlineTextWithoutCrashing() {
        val md = """
            ## 行内样式
            这是 **粗体**、*斜体*、`inline code` 和 [链接](https://example.com)。

            | 能力 | 状态 |
            |:---|:---:|
            | 表格 | 完成 |
            | 代码 | 完成 |

            ```kotlin
            fun greet(): String = "hi"
            ```
        """.trimIndent()

        val root = Md.render(ctx, md, 900)
        val texts = ArrayList<String>()
        collectText(root, texts)

        assertTrue(texts.any { it == "行内样式" })
        assertTrue(texts.any { it == "能力" })
        assertTrue(texts.any { it == "表格" })
        assertTrue(texts.any { it == "KOTLIN" })
        assertTrue(texts.any { it == "复制" })
        assertTrue(texts.any { it.contains("fun greet") })
    }

    private fun collectText(view: View, out: MutableList<String>) {
        if (view is TextView) out += view.text.toString()
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) collectText(view.getChildAt(index), out)
        }
    }
}
