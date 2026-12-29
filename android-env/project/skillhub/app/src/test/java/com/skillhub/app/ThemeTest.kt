package com.skillhub.app

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.test.core.app.ApplicationProvider
import com.skillhub.app.ui.C
import com.skillhub.app.ui.Ink
import com.skillhub.app.ui.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 深色主题引擎：双表 token、tint/Ink 主题感知、偏好持久化与 DayNight 联动 */
@RunWith(RobolectricTestRunner::class)
class ThemeTest {

    private val ctx: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setup() {
        ctx.getSharedPreferences("skillhub_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        C.applyTheme(false)
    }

    @Test
    fun defaultIsLight() {
        assertFalse(Theme.isDark(ctx))
        assertFalse(C.isDark)
    }

    @Test
    fun darkTokens() {
        C.applyTheme(true)
        assertEquals(0xFF0F1216.toInt(), C.bg)
        assertEquals(0xFF191D24.toInt(), C.card)
        assertEquals(0xFFF2F4F8.toInt(), C.text)
        assertEquals(0xFFA7AFBC.toInt(), C.text2)
        assertEquals(0xFF7E8794.toInt(), C.text3)
        assertEquals(0xFFABA4F6.toInt(), C.primaryInk)
        assertEquals(0xFFABA4F6.toInt(), C.primaryDark)
        assertEquals(0xFF0F1216.toInt(), C.toastInk)
        assertEquals(0xFF3A4150.toInt(), C.segThumb)
        assertEquals(0xFF222731.toInt(), C.codeBg)
        assertEquals(0xFF4A5261.toInt(), C.emptyIcon)
    }

    @Test
    fun lightTokens() {
        C.applyTheme(false)
        assertEquals(0xFFF4F5F7.toInt(), C.bg)
        assertEquals(0xFF4F46E5.toInt(), C.primaryInk)
        assertEquals(0xFF4338CA.toInt(), C.primaryDark)
        assertEquals(0xFFFFFFFF.toInt(), C.toastInk)
        assertEquals(0xFFFFFFFF.toInt(), C.segThumb)
        assertEquals(0xFF767E8B.toInt(), C.text3)
    }

    @Test
    fun tintIsThemeAware() {
        C.applyTheme(false)
        val light = C.tint(C.primary)
        C.applyTheme(true)
        val dark = C.tint(C.primary)
        assertNotEquals(light, dark)
    }

    @Test
    fun inkRecomputesAfterSwitch() {
        C.applyTheme(false)
        val l = Ink.primary
        C.applyTheme(true)
        val d = Ink.primary
        assertNotEquals(l, d)
    }

    @Test
    fun setDarkPersistsFlipsAndQueuesToast() {
        Theme.setDark(ctx, true, "已切换为深色模式")
        assertTrue(Theme.isDark(ctx))
        assertTrue(C.isDark)
        assertEquals(AppCompatDelegate.MODE_NIGHT_YES, AppCompatDelegate.getDefaultNightMode())
        assertEquals("已切换为深色模式", Theme.consumeToast())
        assertNull(Theme.consumeToast())

        Theme.setDark(ctx, false, "已切换为浅色模式")
        assertFalse(Theme.isDark(ctx))
        assertFalse(C.isDark)
        assertEquals(AppCompatDelegate.MODE_NIGHT_NO, AppCompatDelegate.getDefaultNightMode())
    }
}