package com.skillhub.app.ui

import android.app.Dialog
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import androidx.lifecycle.lifecycleScope
import com.skillhub.app.net.Announcement
import com.skillhub.app.net.Api
import com.skillhub.app.net.arr
import com.skillhub.app.net.objs
import com.skillhub.app.store.Session
import com.skillhub.app.util.Time
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * 发现页「公告」弹窗。
 * 公告只保留最新一条：所有人只看到这一条，空态提示「还没有公告」。
 * 管理员：底部多一个「发布公告」，发布成功即替换旧公告并刷新。
 */
object NoticeSheet {

    private const val PAGE_SIZE = 1

    /** 选图能力由调用方提供（Activity 的 GetContent），回来的是压缩后的 base64。 */
    interface Picker {
        fun pick(onPicked: (base64: String?) -> Unit)
    }

    fun show(activity: BaseActivity, onSeen: (() -> Unit)? = null, picker: Picker? = null) {
        val body = activity.vcol()
        val dlg = Dlg.builder(activity).setTitle("公告").setView(body)
        if (Session.isAdmin) {
            dlg.setNegativeButton("关闭", null)
            dlg.setPositiveButton("发布公告") { _, _ ->
                // 保持列表弹窗在下面，发布完直接刷新
                dlg.preventDismiss()
                compose(activity, picker) { load(activity, body, onSeen) }
            }
        } else {
            dlg.setPositiveButton("知道了", null)
            dlg.setPositiveTextStyle()
        }
        dlg.show()
        load(activity, body, onSeen)
    }

    private fun load(activity: BaseActivity, body: LinearLayout, onSeen: (() -> Unit)? = null) {
        body.removeAllViews()
        body.addView(loadingView(activity), lp(-1, dp(72)))
        activity.lifecycleScope.launch {
            try {
                val res = Api.get("/announcements", mapOf("page" to "1", "pageSize" to PAGE_SIZE.toString()))
                val items = res.arr("items").objs().map { Announcement.from(it) }
                // 后端只返回最新一条；即使连到旧后端（可能返回多条），客户端也只展示最新的一条。
                val latest = items.maxByOrNull { it.id.toLongOrNull() ?: 0L }
                // 真正展示出来才算「已读」：记下这条 id，并让入口红点消失
                if (latest != null) {
                    Session.markNoticeSeen(latest.id.toLongOrNull() ?: 0L)
                    onSeen?.invoke()
                }
                body.removeAllViews()
                body.addView(
                    if (latest == null) emptyView(activity) else itemView(activity, latest),
                    lp(-1, -2)
                )
            } catch (e: Throwable) {
                if (e is CancellationException) return@launch
                body.removeAllViews()
                body.addView(retryView(activity) { load(activity, body, onSeen) }, lp(-1, -2))
                activity.onApiError(e)
            }
        }
    }

    // ------------------------------------------------------------ 公告内容

    private fun itemView(activity: BaseActivity, a: Announcement): LinearLayout =
        activity.vcol().apply {
            addView(activity.tv(a.title, 15.5f, C.text, bold = true))
            addView(
                activity.tv("${Time.rel(a.createdAt)} · ${a.authorNickname}", 12f, C.text3),
                lp(-1, -2, 0, dp(5), 0, 0)
            )
            if (!a.imageUrl.isNullOrBlank()) {
                addView(
                    NoticeImage.block(activity, a.imageUrl),
                    lp(-1, dp(171), 0, dp(12), 0, 0)
                )
            }
            addView(
                activity.tv(a.content, 14f, C.text2, lineHeightDp = 21),
                lp(-1, -2, 0, dp(10), 0, 0)
            )
        }

    private fun emptyView(activity: BaseActivity): LinearLayout =
        activity.vcol().apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(8), dp(18), dp(8), dp(10))
            addView(IconView(activity, Ico.NOTICE, 30, C.text3), lp(dp(30), dp(30)))
            addView(activity.tv("还没有公告", 14.5f, C.text2), lp(-2, -2, 0, dp(12), 0, 0))
            addView(
                activity.tv("管理员发布后会出现在这里", 12.5f, C.text3),
                lp(-2, -2, 0, dp(5), 0, 0)
            )
        }

    private fun loadingView(activity: BaseActivity): LinearLayout =
        activity.hrow().apply {
            gravity = Gravity.CENTER
            addView(ProgressBar(activity).apply {
                isIndeterminate = true
                indeterminateDrawable?.setTint(C.text3)
            }, lp(dp(18), dp(18)))
            addView(activity.tv("正在加载…", 13f, C.text3), lp(-2, -2, dp(9), 0, 0, 0))
        }

    private fun retryView(activity: BaseActivity, retry: () -> Unit): LinearLayout =
        activity.vcol().apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(8), dp(16), dp(8), dp(8))
            addView(activity.tv("公告加载失败", 14f, C.text2))
            addView(
                activity.tv("点击重试", 13f, C.primaryInk).apply {
                    isClickable = true
                    setPadding(dp(10), dp(8), dp(10), 0)
                    setOnClickListener { retry() }
                },
                lp(-2, -2, 0, dp(4), 0, 0)
            )
        }

    // ------------------------------------------------------------ 发布（仅管理员）

    private fun compose(activity: BaseActivity, picker: Picker?, onPublished: () -> Unit) {
        val col = activity.vcol()
        col.addView(
            activity.tv("发布后会替换当前公告，旧公告不再保留。", 12.5f, C.danger),
            lp(-1, -2, 0, 0, 0, dp(10))
        )
        val titleEt = dialogInput(activity, "标题，例如「2.4.0 更新说明」")
        val contentEt = dialogInput(activity, "公告内容：影响范围、时间、需要注意什么", multiline = true, heightDp = 112)
        col.addView(titleEt, lp(-1, dp(48)))
        col.addView(contentEt, lp(-1, dp(112), 0, dp(9), 0, 0))

        // ---- 配图（选填）：一条公告一张，发布前本地预览
        var pickedB64: String? = null
        val imgW = dp(304)
        val imgH = dp(171)

        val preview = ImageView(activity).apply {
            scaleType = ImageView.ScaleType.FIT_XY
            visibility = View.GONE
        }
        val empty = activity.vcol().apply {
            gravity = Gravity.CENTER
            background = roundBg(C.soft, 12, 1, C.line)
            isClickable = true
            addView(IconView(activity, Ico.IMAGE, 26, C.text3), lp(-2, -2))
            addView(activity.tv("添加配图", 13f, C.text2, bold = true), lp(-2, -2, 0, dp(8), 0, 0))
            addView(
                activity.tv("JPEG / PNG · 建议 16:9 · 不超过 300KB", 11.5f, C.text3),
                lp(-2, -2, 0, dp(4), 0, 0)
            )
        }
        val remove = FrameLayout(activity).apply {
            background = ovalBg(0xB3121418.toInt())
            visibility = View.GONE
            isClickable = true
            addView(IconView(activity, Ico.CLOSE, 14, C.text), FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        }
        val box = FrameLayout(activity).apply { NoticeImage.rounded(this) }
        box.addView(empty, FrameLayout.LayoutParams(-1, -1))
        box.addView(preview, FrameLayout.LayoutParams(-1, -1))
        box.addView(
            remove,
            FrameLayout.LayoutParams(dp(28), dp(28), Gravity.TOP or Gravity.END)
                .also { it.topMargin = dp(8); it.rightMargin = dp(8) }
        )
        val hint = activity.tv("不配图也可以发布，和现在一样", 11.5f, C.text3)

        fun choose() {
            val p = picker ?: run {
                activity.toast("当前页面不支持选图")
                return
            }
            p.pick { b64 ->
                val bmp = b64?.takeIf { it.isNotBlank() }
                    ?.let { NoticeImage.previewFromBase64(it, imgW, imgH) }
                if (b64.isNullOrBlank() || bmp == null) {
                    activity.toast("图片读取失败，换一张试试")
                } else {
                    pickedB64 = b64
                    preview.setImageBitmap(bmp)
                    preview.visibility = View.VISIBLE
                    empty.visibility = View.GONE
                    remove.visibility = View.VISIBLE
                    hint.text = "点图片可以更换，右上角可以移除"
                }
            }
        }
        empty.setOnClickListener { choose() }
        preview.setOnClickListener { choose() }
        remove.setOnClickListener {
            pickedB64 = null
            preview.setImageDrawable(null)
            preview.visibility = View.GONE
            remove.visibility = View.GONE
            empty.visibility = View.VISIBLE
            hint.text = "不配图也可以发布，和现在一样"
        }

        col.addView(activity.tv("配图（选填）", 12f, C.text3), lp(-1, -2, 0, dp(12), 0, 0))
        col.addView(box, lp(-1, imgH, 0, dp(6), 0, 0))
        col.addView(hint, lp(-1, -2, 0, dp(6), 0, 0))

        var busy = false
        var window: Dialog? = null
        val dlg = Dlg.builder(activity)
            .setTitle("发布新公告")
            .setView(col)
            .setNegativeButton("取消", null)
        dlg.setPositiveButton("发布") { _, _ ->
            val t = titleEt.text.toString().trim()
            val c = contentEt.text.toString().trim()
            when {
                t.isEmpty() -> {
                    dlg.preventDismiss()
                    activity.toast("标题不能为空")
                }
                c.isEmpty() -> {
                    dlg.preventDismiss()
                    activity.toast("公告内容不能为空")
                }
                busy -> dlg.preventDismiss()
                else -> {
                    busy = true
                    // 网络请求期间先别关，成功后手动 dismiss
                    dlg.preventDismiss()
                    activity.lifecycleScope.launch {
                        try {
                            val payload = JSONObject().put("title", t).put("content", c)
                            pickedB64?.let { payload.put("imageBase64", it) }
                            Api.post("/announcements", payload)
                            window?.dismiss()
                            activity.toast("已发布，当前公告已更新")
                            onPublished()
                        } catch (e: Throwable) {
                            busy = false
                            activity.onApiError(e)
                        }
                    }
                }
            }
        }
        window = dlg.show()
    }

    private fun dp(v: Int) = com.skillhub.app.ui.dp(v)

    /** 本文件用的边距写法：lp(w, h, left, top, right, bottom) */
    private fun lp(
        w: Int,
        h: Int,
        l: Int = 0,
        t: Int = 0,
        r: Int = 0,
        b: Int = 0,
    ): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(w, h)
        p.setMargins(l, t, r, b)
        return p
    }
}
