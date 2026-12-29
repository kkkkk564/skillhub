package com.skillhub.app.ui

import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import androidx.lifecycle.lifecycleScope
import com.skillhub.app.net.Api
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * 公告配图：列表里的圆角缩略图、全屏查看、以及发布前的压缩（base64）。
 * 加载思路与 AvatarLoader 一致（LruCache + IO 协程），但这里要 centerCrop + 圆角，
 * 所以直接画一张目标尺寸的位图，避免 ImageView 自己拉伸变形。
 */
object NoticeImage {

    private const val THUMB_H_DP = 171
    private const val THUMB_W_DP = 304
    private const val RADIUS_DP = 12f
    private const val MAX_SIDE = 1600
    private const val TARGET_BYTES = 300 * 1024

    private val cache = LruCache<String, Bitmap>(8 * 1024 * 1024)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 圆角裁剪：给容器设置圆角 outline，子 View 超出部分会被裁掉。 */
    fun rounded(view: View, radiusDp: Float = RADIUS_DP) {
        view.clipToOutline = true
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setRoundRect(0, 0, v.width, v.height, dpf(radiusDp))
            }
        }
    }

    /** 列表用缩略图：圆角容器 + 占位图标；点击进全屏。 */
    fun block(activity: BaseActivity, url: String?): FrameLayout {
        val holder = FrameLayout(activity).apply {
            background = roundBg(C.soft, RADIUS_DP.toInt())
            rounded(this)
        }
        val placeholder = IconView(activity, Ico.IMAGE, 26, C.text3)
        holder.addView(placeholder, FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER))
        if (url.isNullOrBlank()) return holder

        val iv = ImageView(activity).apply {
            scaleType = ImageView.ScaleType.FIT_XY
            visibility = View.INVISIBLE
        }
        holder.addView(iv, FrameLayout.LayoutParams(-1, -1))
        holder.setOnClickListener { open(activity, url) }

        val full = Api.baseUrl() + url
        val w = dp(THUMB_W_DP)
        val h = dp(THUMB_H_DP)
        cache.get(key(full, w, h))?.let {
            iv.setImageBitmap(it)
            iv.visibility = View.VISIBLE
            placeholder.visibility = View.INVISIBLE
            return holder
        }
        scope.launch {
            val bmp = try {
                val bytes = Api.bytesUrl(full)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { centerCrop(it, w, h) }
            } catch (_: Throwable) {
                null
            } ?: return@launch
            cache.put(key(full, w, h), bmp)
            withContext(Dispatchers.Main) {
                iv.setImageBitmap(bmp)
                iv.visibility = View.VISIBLE
                placeholder.visibility = View.INVISIBLE
            }
        }
        return holder
    }

    /** 全屏查看：黑底、FIT_CENTER、点任意处关闭。 */
    fun open(activity: BaseActivity, url: String) {
        val dlg = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val root = FrameLayout(activity).apply {
            setBackgroundColor(0xFF08090C.toInt())
            setOnClickListener { dlg.dismiss() }
        }
        val iv = ImageView(activity).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
        }
        val bar = ProgressBar(activity).apply { isIndeterminate = true }
        root.addView(iv, FrameLayout.LayoutParams(-1, -1).also { it.setMargins(dp(24), dp(48), dp(24), dp(48)) })
        root.addView(bar, FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
        val hint = activity.tv("点击任意处关闭", 12.5f, 0x8CFFFFFF.toInt()).apply {
            gravity = Gravity.CENTER
        }
        root.addView(hint, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            .also { it.bottomMargin = dp(36) })
        val close = IconView(activity, Ico.CLOSE, 18, 0xE6FFFFFF.toInt()).apply {
            background = ovalBg(0x2EFFFFFF)
            setOnClickListener { dlg.dismiss() }
        }
        root.addView(close, FrameLayout.LayoutParams(dp(36), dp(36), Gravity.TOP or Gravity.END)
            .also { it.topMargin = dp(28); it.rightMargin = dp(20) })

        dlg.setContentView(root)
        dlg.window?.let { w ->
            w.setBackgroundDrawable(ColorDrawable(0xFF08090C.toInt()))
            w.decorView.setBackgroundColor(0xFF08090C.toInt())
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            // 全屏看图：铺到状态栏后面并隐藏系统栏，避免顶部留一条浅色带
            w.setFlags(
                WindowManager.LayoutParams.FLAG_FULLSCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                WindowManager.LayoutParams.FLAG_FULLSCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            )
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                w.setDecorFitsSystemWindows(false)
                w.insetsController?.hide(WindowInsets.Type.statusBars())
            } else {
                @Suppress("DEPRECATION")
                w.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN
                        or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
            }
        }
        dlg.show()
        // 主题的 windowBackground 会在 show 时覆盖，这里再刷一次，保证顶部留白也是同一个黑
        dlg.window?.setBackgroundDrawable(ColorDrawable(0xFF08090C.toInt()))

        val full = Api.baseUrl() + url
        activity.lifecycleScope.launch {
            try {
                val bytes = Api.bytesUrl(full)
                val bmp = withContext(Dispatchers.IO) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
                if (bmp != null && dlg.isShowing) {
                    iv.setImageBitmap(bmp)
                    bar.visibility = View.GONE
                }
            } catch (_: Throwable) {
                if (dlg.isShowing) {
                    bar.visibility = View.GONE
                    hint.text = "图片加载失败，点击关闭"
                }
            }
        }
    }

    /** 发布前本地预览：把刚压好的 base64 按目标尺寸裁好，避免把整张相册原图塞进 ImageView。 */
    fun previewFromBase64(b64: String, w: Int, h: Int): Bitmap? {
        return try {
            val bytes = Base64.decode(b64, Base64.NO_WRAP)
            decodeSampled(bytes, max(w, h) * 2)?.let { centerCrop(it, w, h) }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * 相册选图 → 压缩成 base64（长边 ≤1600、优先 ≤300KB）。
     * 失败返回 null，调用方 toast 提示；不抛异常，避免发布流程半截崩掉。
     */
    fun base64From(ctx: Context, uri: Uri): String? {
        return try {
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            var bmp = decodeSampled(bytes, MAX_SIDE * 2) ?: return null
            bmp = scaleDown(bmp, MAX_SIDE)
            var quality = 85
            var out = compress(bmp, quality)
            while (out.size > TARGET_BYTES && quality > 55) {
                quality -= 15
                out = compress(bmp, quality)
            }
            if (out.size > TARGET_BYTES) {
                bmp = scaleDown(bmp, 1280)
                out = compress(bmp, 70)
            }
            Base64.encodeToString(out, Base64.NO_WRAP)
        } catch (_: Throwable) {
            null
        }
    }

    // ------------------------------------------------------------ 内部

    private fun key(url: String, w: Int, h: Int) = "$url@${w}x$h"

    private fun decodeSampled(bytes: ByteArray, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        var w = bounds.outWidth
        var h = bounds.outHeight
        while (max(w, h) / sample > maxSide) sample *= 2
        val opt = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opt)
    }

    private fun scaleDown(src: Bitmap, maxSide: Int): Bitmap {
        val side = max(src.width, src.height)
        if (side <= maxSide) return src
        val scale = maxSide.toFloat() / side
        return Bitmap.createScaledBitmap(src, (src.width * scale).toInt().coerceAtLeast(1),
            (src.height * scale).toInt().coerceAtLeast(1), true)
    }

    private fun compress(bmp: Bitmap, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }

    private fun centerCrop(src: Bitmap, w: Int, h: Int): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val scale = max(w.toFloat() / src.width, h.toFloat() / src.height)
        val m = Matrix().apply {
            setScale(scale, scale)
            postTranslate((w - src.width * scale) / 2f, (h - src.height * scale) / 2f)
        }
        c.drawBitmap(src, m, paint)
        return out
    }
}
