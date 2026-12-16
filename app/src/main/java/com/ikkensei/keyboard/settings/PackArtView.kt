package com.ikkensei.keyboard.settings

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.sound.InstalledPack

/** A small picture for a sound pack. Imported packs get their own colour, taken from their name. */
class PackArtView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var pack: InstalledPack? = null

    fun show(pack: InstalledPack?) {
        this.pack = pack
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val pack = pack
        when (pack?.id) {
            null -> drawKeys(canvas, color(R.color.selected), color(R.color.selected), color(R.color.surface), color(R.color.surface))
            "typewriter" -> drawTypewriter(canvas)
            "techno" -> drawPiano(canvas)
            else -> {
                val hue = Math.floorMod(pack.pack.name.hashCode(), 360).toFloat()
                drawKeys(
                    canvas,
                    Color.HSVToColor(floatArrayOf(hue, 0.55f, 0.85f)),
                    Color.HSVToColor(floatArrayOf((hue + 40) % 360, 0.7f, 0.6f)),
                    0x59FFFFFF,
                    Color.WHITE,
                )
            }
        }
    }

    private fun background(canvas: Canvas, from: Int, to: Int) {
        paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), from, to, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
    }

    private fun box(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, radius: Float, color: Int) {
        paint.color = color
        rect.set(left, top, right, bottom)
        canvas.drawRoundRect(rect, radius, radius, paint)
    }

    /** Plain key caps, a few of them lit. */
    private fun drawKeys(canvas: Canvas, from: Int, to: Int, key: Int, lit: Int) {
        background(canvas, from, to)
        val size = height / 4.2f
        val gap = size * 0.22f
        for (row in 0..2) {
            val count = 6 - row % 2
            val start = (width - count * size - (count - 1) * gap) / 2
            val top = (height - 3 * size - 2 * gap) / 2 + row * (size + gap)
            for (i in 0 until count) {
                val left = start + i * (size + gap)
                box(canvas, left, top, left + size, top + size, size * 0.26f, if ((i * 3 + row * 4) % 7 == 1) lit else key)
            }
        }
    }

    /** Round cream keys on black enamel, with a red one for the bell. */
    private fun drawTypewriter(canvas: Canvas) {
        background(canvas, 0xFF4A4740.toInt(), 0xFF1F1E1B.toInt())
        val radius = height / 6.6f
        val step = radius * 2.35f
        paint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        paint.textAlign = Paint.Align.CENTER
        listOf("QWERT", "ASDF", "ZXC").forEachIndexed { row, letters ->
            val y = height / 2f + (row - 1) * step * 0.86f
            letters.forEachIndexed { i, letter ->
                val x = width / 2f + (i - (letters.length - 1) / 2f) * step
                val bell = row == 1 && i == letters.length - 1
                paint.color = 0xFFC9B37C.toInt()
                canvas.drawCircle(x, y, radius, paint)
                paint.color = if (bell) 0xFFC8442F.toInt() else 0xFFF6EEDC.toInt()
                canvas.drawCircle(x, y, radius * 0.84f, paint)
                if (bell) return@forEachIndexed
                paint.color = 0xFF2B2A26.toInt()
                paint.textSize = radius * 1.05f
                canvas.drawText(letter.toString(), x, y + radius * 0.37f, paint)
            }
        }
        paint.typeface = null
    }

    /** Piano keys under neon light, with a chord held down. */
    private fun drawPiano(canvas: Canvas) {
        background(canvas, 0xFF7B2FF7.toInt(), 0xFF1A0B4B.toInt())
        val keys = 8
        val margin = width * 0.1f
        val step = (width - 2 * margin) / keys
        val top = height * 0.24f
        val bottom = height * 0.84f
        for (i in 0 until keys) {
            val color = when (i) {
                0 -> 0xFF2DE2E6.toInt()
                2 -> 0xFFFF5FD2.toInt()
                4 -> 0xFFFFD166.toInt()
                else -> 0xFFF4F1FF.toInt()
            }
            val left = margin + i * step
            box(canvas, left + step * 0.05f, top, left + step * 0.95f, bottom, step * 0.16f, color)
        }
        for (i in 1 until keys) if (i % 7 != 0 && i % 7 != 3) {
            val middle = margin + i * step
            box(canvas, middle - step * 0.3f, top, middle + step * 0.3f, top + (bottom - top) * 0.58f, step * 0.12f, 0xFF1A0B4B.toInt())
        }
    }
}
