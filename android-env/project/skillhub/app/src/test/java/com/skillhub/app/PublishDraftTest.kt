package com.skillhub.app

import android.content.Context
import android.widget.EditText
import androidx.test.core.app.ApplicationProvider
import com.skillhub.app.store.Session
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController

/**
 * 草稿生命周期回归测试。
 *
 * 捕捉的缺陷：用户在发布页清空正文后离开页面，onPause 只在非空时保存草稿、
 * 从不清除旧草稿，导致下次进入仍恢复旧内容（"删掉了重新进去还是显示"）。
 */
@RunWith(RobolectricTestRunner::class)
class PublishDraftTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        Session.init(context)
        Session.clearDraft(null)
    }

    private fun launch(): ActivityController<PublishActivity> =
        Robolectric.buildActivity(PublishActivity::class.java).setup()

    private fun ActivityController<PublishActivity>.editor(): EditText {
        val content = get().findViewById<android.view.View>(android.R.id.content)
        return findEditText(content)!!
    }

    private fun findEditText(v: android.view.View): EditText? {
        if (v is EditText) return v
        if (v is android.view.ViewGroup) {
            for (i in 0 until v.childCount) {
                findEditText(v.getChildAt(i))?.let { return it }
            }
        }
        return null
    }

    /** 清空正文并离开页面后，旧草稿必须被删除，而不是原样保留 */
    @Test
    fun clearingBodyAndLeaving_removesSavedDraft() {
        val first = launch()
        first.editor().setText("---\nname: 旧草稿\ndescription: 待删除\nversion: 1.0.0\n---\n\n正文")
        first.pause() // 非空内容 → 自动保存草稿
        assertNotNull("非空离开应先保存草稿", Session.draft(null))

        first.editor().setText("") // 用户清空正文
        first.pause().stop() // 离开页面

        assertNull("清空正文离开后，草稿应被清除", Session.draft(null))
    }

    /** 对照行为：非空正文离开页面仍要自动保存草稿（防止修复矫枉过正） */
    @Test
    fun nonEmptyBodyAndLeaving_stillSavesDraft() {
        val first = launch()
        first.editor().setText("---\nname: 保留草稿\ndescription: 应保留\nversion: 1.0.0\n---\n\n正文")
        first.pause().stop()

        assertEquals("---\nname: 保留草稿\ndescription: 应保留\nversion: 1.0.0\n---\n\n正文", Session.draft(null))
    }

    /** 从草稿恢复后再清空离开，重进页面不得再出现旧内容 */
    @Test
    fun clearedDraft_doesNotResurrectOnReentry() {
        val first = launch()
        first.editor().setText("---\nname: 旧草稿\ndescription: 待删除\nversion: 1.0.0\n---\n\n正文")
        first.pause()
        first.editor().setText("")
        first.pause().stop()

        val second = launch()
        assertEquals("", second.editor().text.toString())
    }

    /** 边界：只剩空白字符也算清空，旧草稿同样要删除 */
    @Test
    fun whitespaceOnlyBodyAndLeaving_removesSavedDraft() {
        val first = launch()
        first.editor().setText("---\nname: 旧草稿\ndescription: 待删除\nversion: 1.0.0\n---\n\n正文")
        first.pause()
        first.editor().setText(" \n\t ")
        first.pause().stop()

        assertNull("空白正文离开后，草稿应被清除", Session.draft(null))
    }

}
