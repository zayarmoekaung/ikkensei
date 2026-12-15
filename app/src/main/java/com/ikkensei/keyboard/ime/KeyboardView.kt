package com.ikkensei.keyboard.ime

import android.content.Context
import android.graphics.Color
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyboardLayout

/** Minimal view-based keyboard. Phase 2 replaces it with a custom-drawn view (popups, long-press, swipe). */
class KeyboardView(context: Context, private val onKey: (Key) -> Unit) : LinearLayout(context) {

    var shifted = false
        private set

    init {
        orientation = VERTICAL
        setBackgroundColor(Color.parseColor("#1E1F22"))
        setPadding(dp(3), dp(4), dp(3), dp(6))
    }

    fun show(layout: KeyboardLayout, shift: Boolean = false) {
        shifted = shift
        removeAllViews()
        layout.rows.forEach { row ->
            val rowView = LinearLayout(context).apply { orientation = HORIZONTAL }
            row.forEach { key -> rowView.addView(keyView(key), LayoutParams(0, dp(48), key.weight)) }
            addView(rowView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
    }

    /** A key cap inside a padded frame, so keys have gaps between them. */
    private fun keyView(key: Key) = FrameLayout(context).apply {
        setPadding(dp(2), dp(3), dp(2), dp(3))
        val cap = TextView(context).apply {
            text = if (shifted) key.label.uppercase() else key.label
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (key.label.length > 2) 13f else 20f)
            setBackgroundColor(Color.parseColor("#3A3B3F"))
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onKey(key)
            }
        }
        addView(cap, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
