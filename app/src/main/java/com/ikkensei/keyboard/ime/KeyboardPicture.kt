package com.ikkensei.keyboard.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyAction
import com.ikkensei.keyboard.layout.KeyboardLayout
import com.ikkensei.keyboard.layout.ShiftMode
import com.ikkensei.keyboard.sound.SoundPack

/**
 * A whole keyboard drawn as a picture that looks like the real one, where that can't be used: in previews and videos.
 *
 * @param scale pixels in a dp
 * @param edge space around the keys in pixels
 * @param simple leaves out the names of keys that don't type a character, which are too small to see in a preview
 * @param soundPack its labels are shown on the keys
 */
class KeyboardPicture(
    private val context: Context,
    private val style: KeyboardStyle,
    private val layout: KeyboardLayout,
    private val shift: ShiftMode,
    private val width: Int,
    private val height: Int,
    private val scale: Float,
    private val edge: Float,
    private val simple: Boolean = false,
    private val soundPack: SoundPack? = null,
) {
    private class Cap(
        val key: Key, val spot: String, val look: KeyLook, val drawable: KeyDrawable, val cell: RectF, val icon: Int?, val x: Float, val y: Float,
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val background = style.background(scale).apply { setBounds(0, 0, width, height) }
    private val caps: List<Cap>

    init {
        val rows = layout.spots.map { row -> row.map { (key, spot) -> Triple(key, spot, style.look(key, spot)) } }
        val percents = rows.map { row -> style.rowPercent(row.map { it.third }) }
        var top = edge
        caps = rows.flatMapIndexed { i, row ->
            val rowHeight = style.rowHeight(percents[i], 1f) * scale
            val weights = row.map { (key, _, look) -> key.weight * look.width / 100 }
            val unit = (width - 2 * edge) / maxOf(weights.sum(), row.map { it.first.weight }.sum())
            var left = (width - unit * weights.sum()) / 2
            val y = top
            top += rowHeight
            row.mapIndexed { j, (key, spot, plain) ->
                val cell = RectF(left, y, left + unit * weights[j], y + rowHeight)
                left = cell.right
                val (shiftIcon, look) = if (key.action == KeyAction.SHIFT) style.shiftLook(plain, shift) else null to plain
                Cap(
                    key, spot, look, drawable(look, cell, spot, percents[i]), cell, shiftIcon ?: ICONS[key.action],
                    cell.centerX(), y + (rowHeight - look.depth * scale) / 2 + rowHeight * (look.shape?.labelDrop ?: 0f),
                )
            }
        }
    }

    private fun drawable(look: KeyLook, cell: RectF, spot: String, rowPercent: Int): KeyDrawable {
        val gapX = (if (simple) 1.5f else 2f) * scale
        val gapY = (if (simple) 1.5f else 3f) * scale
        return KeyDrawable(KeyDrawable.inRow(look, rowPercent), scale, seed = spot.hashCode()).apply {
            setBounds((cell.left + gapX).toInt(), (cell.top + gapY).toInt(), (cell.right - gapX).toInt(), (cell.bottom - gapY).toInt())
        }
    }

    fun draw(canvas: Canvas) {
        background.draw(canvas)
        caps.forEach { draw(canvas, it) }
    }

    /** Draws keys again on top of the picture, pushed in and as bright as [lit] says, from 0 to 1. */
    fun drawLit(canvas: Canvas, lit: Map<Pair<Key, String>, Float>) {
        for (cap in caps) {
            val level = lit[cap.key to cap.spot] ?: continue
            canvas.save()
            canvas.clipRect(cap.cell)
            background.draw(canvas)
            canvas.translate(0f, cap.look.depth * scale * KeyDrawable.SINK * level)
            draw(canvas, cap)
            canvas.saveLayerAlpha(cap.cell, (level * 255).toInt())
            val color = lightOn(cap.look)
            val look = cap.look.copy(color = color, color2 = null, texture = null, picture = null, text = readableOn(color), border = null, glow = null)
            KeyDrawable(KeyDrawable.inRow(look, rowPercentOf(cap)), scale).apply { bounds = cap.drawable.bounds }.draw(canvas)
            label(canvas, cap, look)
            canvas.restore()
            canvas.restore()
        }
    }

    private fun rowPercentOf(cap: Cap) = layout.spots.first { row -> row.any { it.first == cap.key && it.second == cap.spot } }
        .let { row -> style.rowPercent(row.map { (key, spot) -> style.look(key, spot) }) }

    /** The accent, or something else if the key has nearly that color already. */
    private fun lightOn(look: KeyLook): Int {
        val accent = style.colors.accent or 0xFF000000.toInt()
        val key = ColorUtils.compositeColors(look.color, style.colors.background)
        return if (ColorUtils.calculateContrast(accent, key) < 1.3) ColorUtils.blendARGB(accent, readableOn(accent), 0.65f) else accent
    }

    private fun draw(canvas: Canvas, cap: Cap) {
        cap.drawable.draw(canvas)
        label(canvas, cap, cap.look)
    }

    private fun label(canvas: Canvas, cap: Cap, look: KeyLook) {
        if (simple) {
            if (cap.key.action == KeyAction.TEXT) text(canvas, cap, cap.key.label, look, 18)
            return
        }
        if (cap.icon != null) {
            val half = (12 * scale).toInt()
            ContextCompat.getDrawable(context, cap.icon)!!.mutate().apply {
                setTint(look.text)
                setBounds(cap.x.toInt() - half, cap.y.toInt() - half, cap.x.toInt() + half, cap.y.toInt() + half)
                draw(canvas)
            }
        } else {
            val name = if (cap.key.action == KeyAction.SPACE) layout.name else cap.key.label(shift != ShiftMode.OFF)
            text(canvas, cap, withCircle(name), look, if (cap.key.action == KeyAction.SPACE || name.length > 2) 14 else 22)
        }
        soundPack?.assignmentFor(cap.key, cap.spot)?.label?.let {
            paint.textAlign = Paint.Align.RIGHT
            paint.typeface = null
            paint.textSize = 9 * scale
            paint.color = look.text
            paint.alpha = 190
            canvas.drawText(it, cap.cell.right - 6 * scale, cap.cell.top + 13 * scale, paint)
        }
    }

    private fun text(canvas: Canvas, cap: Cap, text: String, look: KeyLook, size: Int) {
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = look.typeface
        paint.color = look.text
        paint.textSize = size * scale * look.textSize / 100
        val room = cap.cell.width() - 8 * scale
        val needed = paint.measureText(text)
        if (!simple && needed > room) paint.textSize *= room / needed
        canvas.drawText(text, cap.x, cap.y - (paint.ascent() + paint.descent()) / 2, paint)
    }

    private companion object {
        val ICONS = mapOf(
            KeyAction.BACKSPACE to R.drawable.ic_key_backspace,
            KeyAction.ENTER to R.drawable.ic_key_enter,
            KeyAction.LANGUAGE to R.drawable.ic_key_globe,
            KeyAction.EMOJI to R.drawable.ic_key_emoji,
        )
    }
}
