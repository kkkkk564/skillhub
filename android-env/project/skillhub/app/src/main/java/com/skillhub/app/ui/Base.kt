package com.skillhub.app.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import androidx.appcompat.app.AppCompatActivity
import com.skillhub.app.LoginActivity
import com.skillhub.app.net.ApiException
import com.skillhub.app.store.Session

open class BaseActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Session.ensureInit(this)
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
        setBackgroundColor(0x33FFFFFF)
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
    col.addView(IconView(act, Ico.COMPASS, 40, 0xFFC7CBD3.toInt()).apply { popIn() })
    col.addView(act.tv(title, 15f, 0xFF6B7280.toInt(), bold = true).apply {
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).also { it.topMargin = dp(14) }
    })
    if (sub.isNotEmpty()) {
        col.addView(act.tv(sub, 12.5f, 0xFF9CA3AF.toInt()).apply {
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
