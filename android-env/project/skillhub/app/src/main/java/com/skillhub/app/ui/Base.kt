package com.skillhub.app.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import androidx.appcompat.app.AppCompatActivity
import com.skillhub.app.BannedActivity
import com.skillhub.app.LoginActivity
import com.skillhub.app.net.ApiException
import com.skillhub.app.store.Session

open class BaseActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Session.ensureInit(this)
        // 主题：窗口底色与状态栏图标明暗随 C；首帧由 DayNight 资源兜底，这里双保险
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(C.bg))
        // 2.1.1：状态栏/导航栏底色显式随 C（夜间样式包缺项会回退 Material3 默认紫，这里双保险）
        window.statusBarColor = C.bg
        window.navigationBarColor = C.bg
        // 手势导航条不再被系统强制罩浅色对比层（部分机型深色下发白的根因）
        if (android.os.Build.VERSION.SDK_INT >= 29) window.setNavigationBarContrastEnforced(false)
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !C.isDark
            isAppearanceLightNavigationBars = !C.isDark
        }
        // 主题切换后的成功提示：旧实例已销毁，由重建后的新实例补发
        window.decorView.post { Theme.consumeToast()?.let { motionToast(it) } }
    }

    fun toast(msg: String) {
        motionToast(msg)
    }

    /** 统一错误处理：401 清票去登录，其余弹后端中文 message */
    fun onApiError(e: Throwable) {
        // 页面销毁 / 主动取消会抛 CancellationException，属于正常生命周期，
        // 不能当成网络故障弹「网络不太好」误导用户
        if (e is kotlinx.coroutines.CancellationException) return
        android.util.Log.e("SkillHub", "api error: ${e.javaClass.simpleName}: ${e.message}", e)
        if (e is ApiException) {
            if (e.isBanned) {
                showBanned()
                return
            }
            if (e.isUnauthorized) {
                Session.clear()
                toast("登录已过期，请重新登录")
                startActivity(Intent(this, LoginActivity::class.java))
                return
            }
            toast(e.message ?: "请求失败")
        } else {
            toast("网络不太好，稍后再试")
        }
    }

    private fun showBanned() {
        Session.clear()
        val intent = Intent(this, BannedActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(intent)
        finish()
    }

    fun requireLogin(action: () -> Unit) {
        if (Session.loggedIn) action()
        else startActivity(Intent(this, LoginActivity::class.java))
    }
}

fun View.visible(v: Boolean) {
    visibility = if (v) View.VISIBLE else View.GONE
}

class LoadingOverlay(activity: AppCompatActivity) : FrameLayout(activity) {
    init {
        addView(
            ProgressBar(activity),
            FrameLayout.LayoutParams(dp(34), dp(34), android.view.Gravity.CENTER)
        )
        setBackgroundColor(if (C.isDark) 0x66000000 else 0x33FFFFFF)
        visibility = View.GONE
        isClickable = true
    }

    fun show(v: Boolean) {
        visibility = if (v) View.VISIBLE else View.GONE
    }
}

fun emptyView(act: AppCompatActivity, title: String, sub: String = ""): LinearLayout {
    val col = LinearLayout(act).apply {
        orientation = LinearLayout.VERTICAL
        gravity = android.view.Gravity.CENTER_HORIZONTAL
        setPadding(dp(30), dp(56), dp(30), dp(40))
    }
    col.addView(IconView(act, Ico.COMPASS, 40, C.emptyIcon).apply { popIn() })
    col.addView(act.tv(title, 15f, C.text2, bold = true).apply {
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).also { it.topMargin = dp(14) }
    })
    if (sub.isNotEmpty()) {
        col.addView(act.tv(sub, 12.5f, C.text3).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).also { it.topMargin = dp(6) }
        })
    }
    return col
}

/** 主按钮 */
fun primaryBtn(act: AppCompatActivity, label: String, h: Int = 52, onTap: () -> Unit) =
    android.widget.TextView(act).apply {
        text = label
        setTextColor(C.white)
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15.5f)
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        gravity = android.view.Gravity.CENTER
        background = roundBg(C.primary, h / 2f)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(h))
        isClickable = true
        setOnClickListener { onTap() }
        pressable(scale = 0.96f, ink = Ink.onDark, radiusDp = h / 2f)
    }
