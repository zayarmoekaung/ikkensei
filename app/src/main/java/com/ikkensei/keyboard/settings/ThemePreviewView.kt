package com.ikkensei.keyboard.settings

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import com.ikkensei.keyboard.ime.KeyDrawable
import com.ikkensei.keyboard.ime.KeyLook
import com.ikkensei.keyboard.ime.KeyboardStyle
import com.ikkensei.keyboard.layout.KeyAction
import com.ikkensei.keyboard.layout.KeyboardLayout

/** A small picture of a whole keyboard, drawn just like the real one. */
class ThemePreviewView(context: Context, private val style: KeyboardStyle, private val layout: KeyboardLayout) : View(context) {
    private class Cap(val drawable: KeyDrawable, val look: KeyLook, val label: String, val x: Float, val y: Float)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private var background: KeyDrawable? = null
    private var caps = emptyList<Cap>()
    private var scale = 1f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w == 0 || h == 0) return
        val rows = layout.spots.map { row -> row.map { (key, spot) -> Triple(key, spot, style.look(key, spot)) } }
        val percents = rows.map { row -> style.rowPercent(row.map { it.third }) }
        val edge = h * 0.05f
        scale = (h - 2 * edge) / percents.sumOf { style.rowHeight(it, 1f) }
        background = style.background(scale).apply { setBounds(0, 0, w, h) }
        var top = edge
        caps = rows.flatMapIndexed { i, row ->
            val height = style.rowHeight(percents[i], 1f) * scale
            val weights = row.map { (key, _, look) -> key.weight * look.width / 100 }
            val unit = (w - 2 * edge) / maxOf(weights.sum(), row.map { it.first.weight }.sum())
            var left = (w - unit * weights.sum()) / 2
            val gap = 1.5f * scale
            val y = top
            top += height
            row.mapIndexed { j, (key, spot, look) ->
                val width = unit * weights[j]
                val drawable = KeyDrawable(KeyDrawable.inRow(look, percents[i]), scale, seed = spot.hashCode())
                drawable.setBounds((left + gap).toInt(), (y + gap).toInt(), (left + width - gap).toInt(), (y + height - gap).toInt())
                val middle = left + width / 2
                left += width
                val label = if (key.action == KeyAction.TEXT) key.label else ""
                Cap(drawable, look, label, middle, y + (height - look.depth * scale) / 2 + height * (look.shape?.labelDrop ?: 0f))
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        background?.draw(canvas)
        for (cap in caps) {
            cap.drawable.draw(canvas)
            if (cap.label.isEmpty()) continue
            paint.color = cap.look.text
            paint.typeface = cap.look.typeface
            paint.textSize = 18 * scale * cap.look.textSize / 100
            canvas.drawText(cap.label, cap.x, cap.y - (paint.ascent() + paint.descent()) / 2, paint)
        }
    }
}

/** One key, to show a shape or texture. */
class KeyPreviewView(context: Context, private val look: KeyLook, private val widthDp: Int, private val heightDp: Int) : View(context) {
    override fun onDraw(canvas: Canvas) {
        val w = dp(widthDp)
        val h = dp(heightDp)
        KeyDrawable(look, resources.displayMetrics.density).apply {
            setBounds((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2)
            draw(canvas)
        }
    }
}
