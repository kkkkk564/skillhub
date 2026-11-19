package com.skillhub.app

import android.content.Intent
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.skillhub.app.store.Session
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController

/**
 * 导入入口行为测试。
 *
 * 捕捉的破坏：发布页只保留「选择 .md 文件」一种导入方式后，
 * 点击"导入"必须直接发起系统文件选择（ACTION_OPEN_DOCUMENT）。
 * 若有人把下拉菜单（粘贴文本 / 剪贴板导入）加回来，或按钮不再触发
 * 文件选择，此测试失败。
 */
@RunWith(RobolectricTestRunner::class)
class PublishImportTest {

    @Before
    fun setUp() {
        Session.init(ApplicationProvider.getApplicationContext())
        Session.clearDraft(null)
    }

    private fun launch(): ActivityController<PublishActivity> =
        Robolectric.buildActivity(PublishActivity::class.java).setup()

    private fun findViewByText(v: android.view.View, text: String): android.view.View? {
        if (v is TextView && v.text.toString() == text) return v
        if (v is android.view.ViewGroup) {
            for (i in 0 until v.childCount) {
                findViewByText(v.getChildAt(i), text)?.let { return it }
            }
        }
        return null
    }

    @Test
    fun importClick_opensMdFilePickerDirectly() {
        val controller = launch()
        val activity = controller.get()
        val importBtn = findViewByText(
            activity.findViewById(android.R.id.content), "导入"
        )
        assertNotNull("发布页应有导入按钮", importBtn)

        importBtn!!.performClick()

        val started = shadowOf(activity).nextStartedActivity
        assertNotNull("点击导入应直接发起文件选择，而不是弹菜单", started)
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, started.action)
    }
}
