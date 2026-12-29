package com.skillhub.app.ui

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

/**
 * 主题偏好：浅色 / 深色，存本机 SharedPreferences，默认浅色（与历史行为一致）。
 *
 * 混合路线：
 *  - 代码构建的 View 走 [C] 色板（applyTheme 换表）；
 *  - 窗口背景 / 状态栏走 DayNight 资源（values-night），首帧不闪白；
 *  - AppCompatDelegate.setDefaultNightMode 会自动重建所有已启动的 AppCompatActivity，
 *    不需要手工维护 Activity 注册表。
 */
object Theme {
    private const val PREFS = "skillhub_prefs"
    private const val KEY = "theme_mode"

    /** 切换后要补发的提示：recreate 是异步的，旧实例上发 toast 会丢，交给新实例 onCreate 补发 */
    private var pendingToast: String? = null

    fun isDark(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "light") == "dark"

    /** Application.onCreate 第一行调用：先定色板与 DayNight，再建任何 Activity */
    fun apply(ctx: Context) {
        val dark = isDark(ctx)
        C.applyTheme(dark)
        AppCompatDelegate.setDefaultNightMode(mode(dark))
    }

    /** 设置页切换：存偏好 → 关掉存活弹窗（原生 Dialog 不随 recreate 自动消失）→ 换表 → 全栈重建 */
    fun setDark(ctx: Context, dark: Boolean, toastMsg: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, if (dark) "dark" else "light").apply()
        pendingToast = toastMsg
        Dlg.dismissAll()
        C.applyTheme(dark)
        AppCompatDelegate.setDefaultNightMode(mode(dark))
    }

    fun consumeToast(): String? = pendingToast.also { pendingToast = null }

    private fun mode(dark: Boolean): Int =
        if (dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
}