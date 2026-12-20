package com.ikkensei.keyboard.settings

import android.content.Context
import android.graphics.Canvas
import android.view.View
import com.ikkensei.keyboard.ime.KeyDrawable
import com.ikkensei.keyboard.ime.KeyLook
import com.ikkensei.keyboard.ime.KeyboardPicture
import com.ikkensei.keyboard.ime.KeyboardStyle
import com.ikkensei.keyboard.layout.KeyboardLayout
import com.ikkensei.keyboard.layout.ShiftMode

/** A small picture of a whole keyboard, drawn just like the real one. */
class ThemePreviewView(context: Context, private val style: KeyboardStyle, private val layout: KeyboardLayout) : View(context) {
    private var picture: KeyboardPicture? = null

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w == 0 || h == 0) return
        val edge = h * 0.05f
        val scale = (h - 2 * edge) / style.heightOf(layout, 1f)
        picture = KeyboardPicture(context, style, layout, ShiftMode.OFF, w, h, scale, edge, simple = true)
    }

    override fun onDraw(canvas: Canvas) {
        picture?.draw(canvas)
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
