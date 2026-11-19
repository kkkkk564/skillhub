package com.skillhub.app

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.skillhub.app.store.Session
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController

/**
 * 轻提示（toast）位置回归测试。
 *
 * 捕捉的破坏：提示条必须出现在页面顶部（状态栏正下方），而不是底部。
 * 若有人把 Gravity 改回 BOTTOM、或顶距大到压住顶栏按钮行，此测试失败。
 * 通过设置页"后端地址"本地校验触发提示，不依赖网络。
 */
@RunWith(RobolectricTestRunner::class)
class ToastPositionTest {

    @Before
    fun setUp() {
        Session.init(ApplicationProvider.getApplicationContext())
        Session.clear() // 未登录态即可触发本地校验提示
    }

    private fun launch(): ActivityController<SettingsActivity> =
        Robolectric.buildActivity(SettingsActivity::class.java).setup()

    private fun findViewByText(v: View, text: String): View? {
        if (v is TextView && v.text.toString() == text) return v
        if (v is ViewGroup) {
            for (i in 0 until v.childCount) {
                findViewByText(v.getChildAt(i), text)?.let { return it }
            }
        }
        return null
    }

    private fun findEditText(v: View): EditText? {
        if (v is EditText) return v
        if (v is ViewGroup) {
            for (i in 0 until v.childCount) {
                findEditText(v.getChildAt(i))?.let { return it }
            }
        }
        return null
    }

    @Test
    fun toast_appearsAtTopBelowStatusBar() {
        val controller = launch()
        val activity = controller.get()
        val content = activity.findViewById<ViewGroup>(android.R.id.content)

        findEditText(content)!!.setText("ftp://bad-address")
        findViewByText(content, "保存")!!.performClick()
        shadowOf(android.os.Looper.getMainLooper()).idle()

        val toastText = findViewByText(content, "地址要以 http:// 开头")
        assertNotNull("应弹出校验提示", toastText)

        // 提示条外层 wrapper：直接挂在 content 下、FrameLayout 布局参数
        var wrapper: View = toastText!!
        while (wrapper.parent !== content) wrapper = wrapper.parent as View
        val lp = wrapper.layoutParams as FrameLayout.LayoutParams

        assertEquals("提示条应挂在顶部", Gravity.TOP, lp.gravity and Gravity.VERTICAL_GRAVITY_MASK)

        val res = activity.resources
        val id = res.getIdentifier("status_bar_height", "dimen", "android")
        val statusBar = if (id > 0) res.getDimensionPixelSize(id) else 0
        val density = res.displayMetrics.density
        assertTrue("顶距应不小于状态栏高度", lp.topMargin >= statusBar)
        assertTrue("顶距不应压住顶栏按钮行", lp.topMargin <= statusBar + (12 * density).toInt())
    }
}
