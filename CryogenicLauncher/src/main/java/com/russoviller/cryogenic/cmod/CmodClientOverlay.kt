package com.russoviller.cryogenic.cmod

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View

/**
 * API 4: desenha as camadas do lado cliente dos mods (CryoCanvas) por cima do jogo. Não pega
 * toques. Redesenha só quando chega um quadro novo de alguma camada.
 */
internal class CmodClientOverlay(context: Context) : View(context) {
    private val density = resources.displayMetrics.density
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setShadowLayer(3f * resources.displayMetrics.density, 0f, 1f, 0xB0000000.toInt())
    }
    private val rect = RectF()
    private val path = Path()
    private val invalidator = Runnable { invalidate() }

    init {
        isClickable = false
        isFocusable = false
        setWillNotDraw(false)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        CmodClientBridge.onFrame = { removeCallbacks(invalidator); post(invalidator) }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        CmodClientBridge.onFrame = null
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        for ((key, list) in CmodClientBridge.layers) {
            if (key in CmodClientBridge.hiddenLayers) continue
            for (op in list.ops) draw(canvas, op, w, h)
        }
    }

    private fun draw(canvas: Canvas, op: CmodDrawList.Op, w: Float, h: Float) {
        when (op) {
            is CmodDrawList.Op.Line -> {
                stroke.color = op.color
                stroke.strokeWidth = op.width * density
                canvas.drawLine(op.x1 * w, op.y1 * h, op.x2 * w, op.y2 * h, stroke)
            }
            is CmodDrawList.Op.Rect -> {
                rect.set(op.x * w, op.y * h, (op.x + op.w) * w, (op.y + op.h) * h)
                val r = op.radius * density
                val p = if (op.stroke > 0f) stroke.apply { strokeWidth = op.stroke * density; color = op.color } else fill.apply { color = op.color }
                if (r > 0f) canvas.drawRoundRect(rect, r, r, p) else canvas.drawRect(rect, p)
            }
            is CmodDrawList.Op.Circle -> {
                val p = if (op.stroke > 0f) stroke.apply { strokeWidth = op.stroke * density; color = op.color } else fill.apply { color = op.color }
                canvas.drawCircle(op.x * w, op.y * h, op.radius * density, p)
            }
            is CmodDrawList.Op.Text -> {
                text.color = op.color
                text.textSize = op.size * density
                text.textAlign = when (op.align) { 1 -> Paint.Align.CENTER; 2 -> Paint.Align.RIGHT; else -> Paint.Align.LEFT }
                //y é o topo do texto; "\n" quebra a linha
                var ty = op.y * h - text.ascent()
                val lineH = text.fontSpacing
                for (line in op.text.split('\n')) {
                    canvas.drawText(line, op.x * w, ty, text)
                    ty += lineH
                }
            }
            is CmodDrawList.Op.Path -> {
                val pts = op.points
                if (pts.size < 4) return
                path.reset()
                path.moveTo(pts[0] * w, pts[1] * h)
                var i = 2
                while (i + 1 < pts.size) {
                    path.lineTo(pts[i] * w, pts[i + 1] * h)
                    i += 2
                }
                if (op.closed) path.close()
                stroke.color = op.color
                stroke.strokeWidth = op.width * density
                canvas.drawPath(path, stroke)
            }
        }
    }
}
