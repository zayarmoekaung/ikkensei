package com.ikkensei.keyboard.performance

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.ColorUtils
import com.ikkensei.keyboard.ime.KeyboardPicture
import com.ikkensei.keyboard.ime.KeyboardStyle
import com.ikkensei.keyboard.ime.readableOn
import com.ikkensei.keyboard.layout.KeyboardLayout
import com.ikkensei.keyboard.layout.ShiftMode
import com.ikkensei.keyboard.sound.SoundPack

/** Draws the pictures of a video: what was typed, big, and the keyboard below it. */
class PerformanceDrawing(
    private val context: Context,
    private val style: KeyboardStyle,
    private val soundPack: SoundPack?,
    layouts: List<KeyboardLayout>,
) {
    private class Page(val picture: KeyboardPicture, val unlit: Bitmap)

    /** Pixels in a dp, so that the keys look the way they do on this phone held upright. */
    private val scale = (WIDTH.toFloat() / context.resources.configuration.smallestScreenWidthDp).coerceIn(1.2f, 2.4f)
    private val keysHeight = (layouts.maxOf { style.heightOf(it, scale) } + 2 * EDGE).toInt()

    /** Video sizes have to be multiples of 16. */
    val height = (keysHeight + TEXT_HEIGHT + 15) / 16 * 16
    private val textHeight = height - keysHeight

    private val paper = ColorUtils.blendARGB(style.colors.background, readableOn(style.colors.background), 0.06f)
    private val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
        color = readableOn(paper)
        typeface = Typeface.DEFAULT_BOLD
    }
    private val pages = mutableMapOf<Pair<KeyboardLayout, ShiftMode>, Page>()

    fun draw(canvas: Canvas, scene: Scene) {
        canvas.drawColor(paper)
        drawText(canvas, scene.text)
        val page = pageOf(scene.layout ?: return, scene.shift)
        canvas.save()
        canvas.translate(0f, textHeight.toFloat())
        canvas.drawBitmap(page.unlit, 0f, 0f, null)
        page.picture.drawLit(canvas, scene.lit)
        canvas.restore()
    }

    private fun pageOf(layout: KeyboardLayout, shift: ShiftMode) = pages.getOrPut(layout to shift) {
        val picture = KeyboardPicture(context, style, layout, shift, WIDTH, keysHeight, scale, EDGE, soundPack = soundPack)
        Page(picture, Bitmap.createBitmap(WIDTH, keysHeight, Bitmap.Config.ARGB_8888).also { picture.draw(Canvas(it)) })
    }

    private fun drawText(canvas: Canvas, text: String) {
        val room = textHeight - 2 * MARGIN
        var size = LARGEST
        var lines = wrap(text, size)
        while (lines.height > room && size > SMALLEST) {
            size -= 6
            lines = wrap(text, size)
        }
        canvas.save()
        canvas.clipRect(0, 0, WIDTH, textHeight)
        // In the middle, or with the end in view if it is too long even for the smallest letters
        val top = if (lines.height <= room) (textHeight - lines.height) / 2 else textHeight - MARGIN - lines.height
        canvas.translate(MARGIN.toFloat(), top.toFloat())
        lines.draw(canvas)
        drawCursor(canvas, lines)
        canvas.restore()
    }

    private fun drawCursor(canvas: Canvas, lines: StaticLayout) {
        val line = lines.lineCount - 1
        val x = (lines.getLineRight(line) + 6).coerceAtMost(WIDTH - 2f * MARGIN + 12)
        val color = paint.color
        paint.color = style.colors.accent or 0xFF000000.toInt()
        val inset = (lines.getLineBottom(line) - lines.getLineTop(line)) * 0.12f
        canvas.drawRect(x, lines.getLineTop(line) + inset, x + 6, lines.getLineBottom(line) - inset, paint)
        paint.color = color
    }

    private fun wrap(text: String, size: Int): StaticLayout {
        paint.textSize = size.toFloat()
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, WIDTH - 2 * MARGIN).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
    }

    companion object {
        const val WIDTH = 720
        private const val EDGE = 8f
        private const val MARGIN = 40
        private const val TEXT_HEIGHT = 400
        private const val LARGEST = 96
        private const val SMALLEST = 30
    }
}
