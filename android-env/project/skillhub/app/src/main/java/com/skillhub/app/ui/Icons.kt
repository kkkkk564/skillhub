package com.skillhub.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

enum class Ico {
    SEARCH, SORT, MORE, BACK, STAR, STAR_ON, COPY, FLAG, DOWNLOAD, PLUS,
    COMPASS, PERSON, GEAR, EYE, INFO, CHECK, CLOSE, TRASH, EDIT, REFRESH, MAIL,
    NOTICE, IMAGE, SUN, MOON
}

/** 24x24 网格上手绘的线性图标，风格与设计样张一致。 */
object Icons {

    fun draw(canvas: Canvas, ico: Ico, w: Int, h: Int, color: Int, strokePx: Float = dpf(2)) {
        val s = minOf(w, h) / 24f
        canvas.save()
        canvas.translate((w - 24f * s) / 2f, (h - 24f * s) / 2f)
        canvas.scale(s, s)

        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = strokePx / s
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val f = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        val path = Path()

        when (ico) {
            Ico.SEARCH -> {
                canvas.drawCircle(10.6f, 10.6f, 6.6f, p)
                canvas.drawLine(15.4f, 15.4f, 20f, 20f, p)
            }
            Ico.SORT -> {
                canvas.drawLine(4.5f, 7.5f, 19.5f, 7.5f, p)
                canvas.drawLine(4.5f, 12f, 15f, 12f, p)
                canvas.drawLine(4.5f, 16.5f, 10.5f, 16.5f, p)
            }
            Ico.MORE -> {
                canvas.drawCircle(12f, 5.6f, 1.9f, f)
                canvas.drawCircle(12f, 12f, 1.9f, f)
                canvas.drawCircle(12f, 18.4f, 1.9f, f)
            }
            Ico.BACK -> {
                path.moveTo(15f, 4.8f); path.lineTo(8.6f, 12f); path.lineTo(15f, 19.2f)
                canvas.drawPath(path, p)
            }
            Ico.STAR, Ico.STAR_ON -> {
                val star = starPath(12f, 12.6f, 8.4f, 3.7f)
                if (ico == Ico.STAR_ON) canvas.drawPath(star, f) else canvas.drawPath(star, p)
            }
            Ico.COPY -> {
                val a = RectF(3.5f, 3.5f, 14f, 14f)
                val b = RectF(10f, 10f, 20.5f, 20.5f)
                canvas.drawRoundRect(a, 2.4f, 2.4f, p)
                canvas.drawRoundRect(b, 2.4f, 2.4f, p)
            }
            Ico.NOTICE -> {
                // 喇叭：左侧梯形号筒 + 支架 + 右侧两道声波
                path.moveTo(3.6f, 10.4f)
                path.lineTo(9.4f, 6.6f)
                path.lineTo(9.4f, 17.4f)
                path.lineTo(3.6f, 13.6f)
                path.close()
                canvas.drawPath(path, p)
                path.reset()
                path.moveTo(6.2f, 14.1f)
                path.lineTo(6.2f, 18.6f)
                path.lineTo(8.8f, 18.6f)
                canvas.drawPath(path, p)
                canvas.drawArc(RectF(9.2f, 8.2f, 15.4f, 15.8f), -52f, 104f, false, p)
                canvas.drawArc(RectF(9.2f, 5.0f, 19.6f, 19.0f), -48f, 96f, false, p)
            }
            Ico.SUN -> {
                canvas.drawCircle(12f, 12f, 4.4f, p)
                for (k in 0 until 8) {
                    val ang = Math.toRadians(k * 45.0)
                    val c = Math.cos(ang).toFloat()
                    val s = Math.sin(ang).toFloat()
                    canvas.drawLine(12f + c * 7f, 12f + s * 7f, 12f + c * 9.6f, 12f + s * 9.6f, p)
                }
            }
            Ico.MOON -> {
                path.moveTo(13.2f, 3.7f)
                path.cubicTo(8.2f, 4.3f, 4.4f, 8.3f, 4.4f, 13.1f)
                path.cubicTo(4.4f, 18f, 8.4f, 20.6f, 12.6f, 20.6f)
                path.cubicTo(16.2f, 20.6f, 19.2f, 18.4f, 20.3f, 15.2f)
                path.cubicTo(15.6f, 16.4f, 10.8f, 13.6f, 10.8f, 8.6f)
                path.cubicTo(10.8f, 6.6f, 11.7f, 4.9f, 13.2f, 3.7f)
                path.close()
                canvas.drawPath(path, p)
            }
            Ico.IMAGE -> {
                // 图片：外框 + 山形 + 右上小太阳
                val r = RectF(3.4f, 4.8f, 20.6f, 19.2f)
                canvas.drawRoundRect(r, 2.6f, 2.6f, p)
                canvas.drawCircle(15.9f, 9.2f, 1.6f, p)
                path.moveTo(4.8f, 17.2f)
                path.lineTo(9.6f, 12.2f)
                path.lineTo(13.2f, 15.9f)
                path.lineTo(16.2f, 13.0f)
                path.lineTo(19.3f, 16.9f)
                canvas.drawPath(path, p)
            }            Ico.MAIL -> {
                val r = RectF(3.4f, 5.2f, 20.6f, 18.8f)
                canvas.drawRoundRect(r, 2.4f, 2.4f, p)
                path.moveTo(4.6f, 7.2f)
                path.lineTo(12f, 13.1f)
                path.lineTo(19.4f, 7.2f)
                canvas.drawPath(path, p)
            }
            Ico.FLAG -> {
                canvas.drawLine(6f, 3.5f, 6f, 20.5f, p)
                path.moveTo(6f, 4f); path.lineTo(17.5f, 8.4f); path.lineTo(6f, 12.2f)
                canvas.drawPath(path, p)
            }
            Ico.DOWNLOAD -> {
                canvas.drawLine(12f, 3.5f, 12f, 13.5f, p)
                path.moveTo(7.8f, 9.6f); path.lineTo(12f, 13.8f); path.lineTo(16.2f, 9.6f)
                canvas.drawPath(path, p)
                canvas.drawLine(4.8f, 19f, 19.2f, 19f, p)
            }
            Ico.PLUS -> {
                canvas.drawLine(12f, 4.6f, 12f, 19.4f, p)
                canvas.drawLine(4.6f, 12f, 19.4f, 12f, p)
            }
            Ico.COMPASS -> {
                canvas.drawCircle(12f, 12f, 8.2f, p)
                path.moveTo(16.2f, 7.8f); path.lineTo(10.4f, 10.4f)
                path.lineTo(7.8f, 16.2f); path.lineTo(13.6f, 13.6f); path.close()
                canvas.drawPath(path, f)
            }
            Ico.PERSON -> {
                canvas.drawCircle(12f, 8.2f, 3.7f, p)
                val r = RectF(4.6f, 14.2f, 19.4f, 27f)
                canvas.drawArc(r, 196f, 148f, false, p)
            }
            Ico.GEAR -> {
                // 8 齿齿轮：外圈星形描边 + 中心圆环
                val teeth = 8
                for (k in 0 until teeth * 2) {
                    val ang = Math.toRadians(k * 180.0 / teeth - 90.0)
                    val rr = if (k % 2 == 0) 8.9f else 6.7f
                    val x = 12f + (rr * Math.cos(ang)).toFloat()
                    val y = 12f + (rr * Math.sin(ang)).toFloat()
                    if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                canvas.drawPath(path, p)
                canvas.drawCircle(12f, 12f, 2.9f, p)
            }
            Ico.EYE -> {
                val r = RectF(3f, 7f, 21f, 17f)
                canvas.drawArc(r, 0f, 360f, false, p)
                canvas.drawCircle(12f, 12f, 2.5f, f)
            }
            Ico.INFO -> {
                canvas.drawCircle(12f, 12f, 8.4f, p)
                canvas.drawCircle(12f, 7.8f, 1.25f, f)
                canvas.drawLine(12f, 11f, 12f, 16.6f, p)
            }
            Ico.CHECK -> {
                path.moveTo(4.8f, 12.4f); path.lineTo(9.8f, 17.4f); path.lineTo(19.2f, 6.4f)
                canvas.drawPath(path, p)
            }
            Ico.CLOSE -> {
                canvas.drawLine(6.2f, 6.2f, 17.8f, 17.8f, p)
                canvas.drawLine(17.8f, 6.2f, 6.2f, 17.8f, p)
            }
            Ico.TRASH -> {
                canvas.drawLine(3.8f, 6.4f, 20.2f, 6.4f, p)
                path.moveTo(6.2f, 6.4f); path.lineTo(7.4f, 20.2f)
                path.lineTo(16.6f, 20.2f); path.lineTo(17.8f, 6.4f)
                canvas.drawPath(path, p)
                canvas.drawLine(9.4f, 3.8f, 14.6f, 3.8f, p)
                canvas.drawLine(10f, 10f, 10f, 16.8f, p)
                canvas.drawLine(14f, 10f, 14f, 16.8f, p)
            }
            Ico.EDIT -> {
                path.moveTo(4.2f, 19.8f); path.lineTo(5.4f, 15.2f); path.lineTo(15.4f, 5.2f)
                path.lineTo(18.8f, 8.6f); path.lineTo(8.8f, 18.6f); path.close()
                canvas.drawPath(path, p)
            }
            Ico.REFRESH -> {
                canvas.drawArc(RectF(4f, 4f, 20f, 20f), -70f, 300f, false, p)
                path.moveTo(12f, 2.4f); path.lineTo(16f, 5.4f); path.lineTo(12.4f, 8.4f)
                canvas.drawPath(path, p)
            }
        }
        canvas.restore()
    }

    private fun starPath(cx: Float, cy: Float, r: Float, ri: Float): Path {
        val p = Path()
        for (i in 0 until 10) {
            val ang = (-Math.PI / 2 + i * Math.PI / 5).toFloat()
            val rr = if (i % 2 == 0) r else ri
            val x = cx + rr * Math.cos(ang.toDouble()).toFloat()
            val y = cy + rr * Math.sin(ang.toDouble()).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        return p
    }
}

class IconView(
    ctx: Context,
    var ico: Ico,
    private val sizeDp: Int = 24,
    var tint: Int = C.text,
) : View(ctx) {

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(dp(sizeDp), dp(sizeDp))
    }

    override fun onDraw(canvas: Canvas) {
        Icons.draw(canvas, ico, width, height, tint)
    }
}
