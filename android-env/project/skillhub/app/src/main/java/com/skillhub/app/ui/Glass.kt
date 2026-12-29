package com.skillhub.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.View

/**
 * 磨砂玻璃（frosted）：blur 20px + saturate 140% 的模糊快照上罩一层浅色磨砂。
 * 导航白磨砂 66%、FAB 靛蓝磨砂 78%——罩染越实，背后深色文字透出来的「黑影」越淡；
 * 软亮边 1px（导航墨 8% / FAB 白 45%）+ 内顶 35% + 内底 12%；顶部柔光 20%→5%→0(80%)；
 * 接触阴影调淡（导航墨 10% / FAB 靛 22%），预渲染模糊位图只在本体四周自然落影。
 *
 * 模糊实现分两档：
 * API 31+ 走 GPU 实时模糊（RenderNode + RenderEffect）：每帧把玻璃背后的内容
 * 重录进 RenderNode 交给 GPU 模糊，零延迟，滚动时雾面与内容完全同步；
 * 低版本兜底走快照伪模糊：120ms 节流重画内容层，1/6 降采样 + 四遍 box blur(r4)，
 * 交叉淡入换图——快照必然滞后于内容，这是老系统上「雾面有延迟」的由来。
 * 快照只绘制内容层（不含导航 / FAB 自身）：整窗截图会把已画出的玻璃拍进去，
 * 模糊 + 罩染逐帧自我叠加，收敛成近不透明深色，丢掉磨砂的通透感。
 * 外扩 36dp 用于容纳阴影，视觉本体尺寸不变。
 */
class GlassLayer(
    ctx: Context,
    private val tint: Int,
    private val radiusDp: Float,
    private val shadowColor: Int,
    private val rimColor: Int = Color.argb(102, 255, 255, 255),
) : View(ctx) {

    private var contentRoot: View? = null
    private var glassBmp: Bitmap? = null
    private var prevBmp: Bitmap? = null
    private var fadeStart = 0L
    private var shadowBmp: Bitmap? = null
    // 快照/模糊/输出三块缓冲复用，避免快速滚动时每帧分配位图引发 GC 卡顿
    private var capBmp: Bitmap? = null
    private var pxA: IntArray? = null
    private var pxB: IntArray? = null
    private var outBmp: Bitmap? = null
    /** API 31+：GPU 实时模糊；null 表示低版本走快照兜底 */
    private val live: LiveGlass? =
        if (android.os.Build.VERSION.SDK_INT >= 31) LiveGlass(dpf(12)) else null
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.4f) })
    }
    private val tintPaint = Paint()
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dpf(1)
        color = rimColor
    }
    private val innerTopPaint = Paint().apply { color = Color.argb(89, 255, 255, 255) }
    private val innerBottomPaint = Paint().apply { color = Color.argb(31, 255, 255, 255) }
    private val sheenPaint = Paint()
    private val shadowSrcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = shadowColor
        maskFilter = BlurMaskFilter(dpf(12), BlurMaskFilter.Blur.NORMAL)
    }
    private var lastCapture = 0L
    private var captureQueued = false
    private val tmpLoc = IntArray(2)
    private val rootLoc = IntArray(2)

    private val inset get() = dp(36)

    fun attach(root: View, activity: android.app.Activity? = null) {
        contentRoot = root
    }

    /**
     * 内容变化（滚动/切换）时调用。
     * 实时模糊路径只需触发重绘（onDraw 里当帧重录 + GPU 模糊，零延迟）；
     * 快照兜底路径走 120ms 节流 + trailing 合并，避免老机型每帧重画整页。
     */
    fun markContentDirty() {
        if (live != null) {
            invalidate()
            // 入场瀑布 / 网络回包稍后才落定：补一次重绘，雾面跟上最终内容
            removeCallbacks(settleInvalidate)
            postDelayed(settleInvalidate, 700L)
            return
        }
        // 入场瀑布 / 网络回包稍后才落定：补拍一次，避免玻璃停在空列表底色
        removeCallbacks(settleCapture)
        postDelayed(settleCapture, 700L)
        val now = System.currentTimeMillis()
        if (now - lastCapture >= 120) {
            lastCapture = now
            capture()
        } else if (!captureQueued) {
            captureQueued = true
            postDelayed(throttledCapture, 120 - (now - lastCapture))
        }
    }

    private val settleInvalidate = Runnable { invalidate() }

    private val throttledCapture = Runnable {
        captureQueued = false
        lastCapture = System.currentTimeMillis()
        capture()
    }

    private val settleCapture = Runnable {
        lastCapture = System.currentTimeMillis()
        capture()
    }

    private fun capture() {
        val w = width - inset * 2
        val h = height - inset * 2
        if (w <= 0 || h <= 0) return
        getLocationInWindow(tmpLoc)
        captureManual(tmpLoc[0] + inset, tmpLoc[1] + inset, w, h)
    }

    /** 只绘制内容层：玻璃永远只罩染「背后内容」一次，不会自我叠加变黑 */
    private fun captureManual(left: Int, top: Int, w: Int, h: Int) {
        val root = contentRoot ?: return
        root.getLocationInWindow(rootLoc)
        val sw = maxOf(1, w / 6)
        val sh = maxOf(1, h / 6)
        var small = capBmp
        if (small == null || small.width != sw || small.height != sh) {
            small = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
            capBmp = small
        }
        val c = Canvas(small)
        // 先铺页面底色再画内容：快照不透明，玻璃后不会透出未模糊的实时文字造成双影闪动
        c.drawColor(C.bg)
        c.scale(1f / 6f, 1f / 6f)
        c.translate(-(left - rootLoc[0]).toFloat(), -(top - rootLoc[1]).toFloat())
        root.background?.draw(c)
        root.draw(c)
        val blurred = blurSmall(small)
        // 旧快照交叉淡入新快照：快速滚动时模糊光斑平滑流动，不整块跳变
        prevBmp = glassBmp
        glassBmp = blurred
        fadeStart = if (prevBmp != null && !Motion.reduced(context)) System.currentTimeMillis() else 0L
        invalidate()
    }

    /** 四遍 box blur(r4) + 1/6 降采样 ≈ 20px+ 高斯，字糊成光斑；缓冲全部复用 */
    private fun blurSmall(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val n = w * h
        var px = pxA
        var tmp = pxB
        if (px == null || px.size != n) {
            px = IntArray(n); pxA = px
            tmp = IntArray(n); pxB = tmp
        }
        src.getPixels(px, 0, w, 0, 0, w, h)
        boxPass(px, tmp!!, w, h, true)
        boxPass(tmp, px, w, h, false)
        boxPass(px, tmp, w, h, true)
        boxPass(tmp, px, w, h, false)
        var out = outBmp
        if (out == null || out.width != w || out.height != h) {
            out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            outBmp = out
        }
        out.setPixels(px, 0, w, 0, 0, w, h)
        return out
    }

    private fun boxPass(src: IntArray, dst: IntArray, w: Int, h: Int, horizontal: Boolean) {
        val r = 4
        val n = r * 2 + 1
        if (horizontal) {
            for (y in 0 until h) {
                val row = y * w
                for (x in 0 until w) {
                    var a = 0; var rr = 0; var g = 0; var b = 0
                    for (k in -r..r) {
                        val c = src[row + (x + k).coerceIn(0, w - 1)]
                        a += c ushr 24; rr += (c shr 16) and 255; g += (c shr 8) and 255; b += c and 255
                    }
                    dst[row + x] = (a / n shl 24) or (rr / n shl 16) or (g / n shl 8) or (b / n)
                }
            }
        } else {
            for (y in 0 until h) {
                for (x in 0 until w) {
                    var a = 0; var rr = 0; var g = 0; var b = 0
                    for (k in -r..r) {
                        val c = src[(y + k).coerceIn(0, h - 1) * w + x]
                        a += c ushr 24; rr += (c shr 16) and 255; g += (c shr 8) and 255; b += c and 255
                    }
                    dst[y * w + x] = (a / n shl 24) or (rr / n shl 16) or (g / n shl 8) or (b / n)
                }
            }
        }
    }

    /** 预渲染接触阴影：模糊圆角矩形位图，向下偏 8dp，一次绘制无环带 */
    private fun buildShadow() {
        if (width <= 0 || height <= 0) return
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val body = RectF(inset.toFloat(), inset.toFloat(), (width - inset).toFloat(), (height - inset).toFloat())
        body.offset(0f, dpf(8))
        c.drawRoundRect(body, dpf(radiusDp), dpf(radiusDp), shadowSrcPaint)
        shadowBmp = bmp
    }

    override fun onDraw(canvas: Canvas) {
        val body = RectF(inset.toFloat(), inset.toFloat(), (width - inset).toFloat(), (height - inset).toFloat())
        val rad = dpf(radiusDp)
        // 与 CSS box-shadow 一致：外阴影不画进本体，避免透过半透明罩染显脏
        shadowBmp?.let {
            canvas.save()
            canvas.clipPath(
                Path().apply { addRoundRect(body, rad, rad, Path.Direction.CW) },
                android.graphics.Region.Op.DIFFERENCE
            )
            canvas.drawBitmap(it, 0f, 0f, null)
            canvas.restore()
        }
        // 模糊背景：API 31+ 当帧 GPU 实时模糊；低版本用节流快照，未采样时兜底中性灰
        if (live != null) {
            recordLive(body)
            canvas.save()
            canvas.clipPath(Path().apply { addRoundRect(body, rad, rad, Path.Direction.CW) })
            canvas.translate(body.left, body.top)
            canvas.drawRenderNode(live.node)
            canvas.restore()
        } else {
            val bmp = glassBmp
            if (bmp != null) {
                canvas.save()
                canvas.clipPath(Path().apply { addRoundRect(body, rad, rad, Path.Direction.CW) })
                val old = prevBmp
                val t = if (fadeStart == 0L) 1f
                    else ((System.currentTimeMillis() - fadeStart) / FADE_MS.toFloat()).coerceIn(0f, 1f)
                if (old != null && t < 1f) {
                    canvas.drawBitmap(old, null, body, bmpPaint)
                    bmpPaint.alpha = (255 * t).toInt()
                    canvas.drawBitmap(bmp, null, body, bmpPaint)
                    bmpPaint.alpha = 255
                    postInvalidateOnAnimation()
                } else {
                    prevBmp = null
                    canvas.drawBitmap(bmp, null, body, bmpPaint)
                }
                canvas.restore()
            } else {
                tintPaint.color = Color.rgb(154, 157, 164)
                canvas.drawRoundRect(body, rad, rad, tintPaint)
            }
        }
        // 磨砂罩染
        tintPaint.color = tint
        canvas.drawRoundRect(body, rad, rad, tintPaint)
        // 顶部柔光
        sheenPaint.shader = LinearGradient(
            0f, body.top, 0f, body.bottom,
            intArrayOf(Color.argb(51, 255, 255, 255), Color.argb(13, 255, 255, 255), Color.TRANSPARENT),
            floatArrayOf(0f, 0.5f, 0.8f), Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(body, rad, rad, sheenPaint)
        // 软亮边 + 内顶/内底光
        canvas.drawRoundRect(body, rad, rad, rimPaint)
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(body, rad, rad, Path.Direction.CW) })
        canvas.drawRect(body.left, body.top, body.right, body.top + dpf(1), innerTopPaint)
        canvas.drawRect(body.left, body.bottom - dpf(1), body.right, body.bottom, innerBottomPaint)
        canvas.restore()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        buildShadow()
        if (live != null) invalidate() else post { capture() }
    }

    /**
     * 把玻璃背后的内容当帧重录进 RenderNode（记录的是绘制指令，
     * 实际栅格化只发生在玻璃本体大小内），GPU 模糊后零延迟上屏。
     */
    private fun recordLive(body: RectF) {
        val root = contentRoot ?: return
        val w = body.width().toInt()
        val h = body.height().toInt()
        if (w <= 0 || h <= 0) return
        getLocationInWindow(tmpLoc)
        root.getLocationInWindow(rootLoc)
        val left = tmpLoc[0] + inset
        val top = tmpLoc[1] + inset
        val rec = live!!.node.beginRecording(w, h)
        live.node.setPosition(0, 0, w, h)
        // 先铺页面底色：玻璃永远有底，不会透出未模糊的实时内容
        rec.drawColor(C.bg)
        rec.save()
        rec.translate(-(left - rootLoc[0]).toFloat(), -(top - rootLoc[1]).toFloat())
        root.draw(rec)
        rec.restore()
        live.node.endRecording()
    }

    companion object {
        /** 新旧快照交叉淡入时长：短于节流间隔，光斑流动不拖影 */
        private const val FADE_MS = 120
    }
}

/** API 31+ 的 RenderNode 封装：GPU 高斯模糊，隔离新 API 引用 */
@androidx.annotation.RequiresApi(31)
private class LiveGlass(radiusPx: Float) {
    val node = android.graphics.RenderNode("GlassLive")

    init {
        // 只做 GPU 高斯模糊；磨砂罩染已盖住背后饱和度，省去 chainEffect（当前 SDK 未导出）
        node.setRenderEffect(
            android.graphics.RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
        )
    }
}

object Glass {
    /** 导航磨砂：浅色白雾面 66%；深色用冷炭 #212630@78%，与卡片 #191D24 拉开一档 */
    val navTint: Int get() = if (C.isDark) Color.argb(199, 33, 38, 48) else Color.argb(168, 255, 255, 255)
    /** 导航软边：浅色墨 8% 勾轮廓；深色改白 16% 亮边 */
    val navRim: Int get() = if (C.isDark) Color.argb(40, 255, 255, 255) else Color.argb(20, 20, 22, 26)
    /** FAB 靛蓝磨砂：深色提到 90%（白胶囊当选中态，FAB 需要更实才不被压住）；浅色保持 78% */
    val fabTint: Int get() = Color.argb(
        if (C.isDark) 230 else 199,
        Color.red(C.primary), Color.green(C.primary), Color.blue(C.primary)
    )
    /** 导航接触阴影 墨 10%（原 18%，调淡减黑影） */
    val navShadow = Color.argb(26, 20, 22, 26)
    /** FAB 接触阴影 靛 22%（原 35%，调淡减黑影） */
    val fabShadow = Color.argb(56, 67, 56, 202)
}