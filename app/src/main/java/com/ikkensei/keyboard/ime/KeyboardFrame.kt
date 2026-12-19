package com.ikkensei.keyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** The whole keyboard: the toolbar above the keys, and an optional panel beside them. */
@SuppressLint("ViewConstructor")
class KeyboardFrame(context: Context, style: KeyboardStyle, val toolbar: KeyboardToolbar, keys: KeyboardView) :
    LinearLayout(context) {
    private val body = LinearLayout(context)
    private var side: View? = null

    init {
        orientation = VERTICAL
        background = style.background(resources.displayMetrics.density)
        keys.background = null // it would cover this one, which also goes behind the toolbar
        addView(toolbar, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        body.addView(keys, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        addView(body, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        // Android 15+ draws keyboards behind the navigation bar. This keeps everything above it, so the keys needn't.
        ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, 0, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        ViewCompat.requestApplyInsets(this) // the view is replaced while showing when a setting changes
    }

    /** Puts [panel] beside the keys, as tall as they are, or takes it away if it is null. */
    fun showBeside(panel: View?, onLeft: Boolean) {
        side?.let(body::removeView)
        side = panel
        if (panel != null) {
            body.addView(panel, if (onLeft) 0 else 1, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        }
    }
}
