package com.ikkensei.keyboard.ime

import android.content.Context
import android.graphics.Color
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.TextViewCompat
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyAction
import com.ikkensei.keyboard.layout.KeyboardLayout
import com.ikkensei.keyboard.layout.ShiftMode

/** Minimal view-based keyboard. Phase 2 replaces it with a custom-drawn view (popups, long-press, swipe). */
class KeyboardView(
    context: Context,
    private val onKey: (Key) -> Unit,
    private val onLanguageKeyHeld: () -> Unit,
) : LinearLayout(context) {

    init {
        orientation = VERTICAL
        setBackgroundColor(Color.parseColor("#1E1F22"))
        setPadding(dp(3), dp(4), dp(3), dp(6))
        // Android 15+ draws keyboards behind the navigation bar, so keep the keys above it.
        ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(dp(3) + bars.left, dp(4), dp(3) + bars.right, dp(6) + bars.bottom)
            insets
        }
    }

    private var shownLayout: KeyboardLayout? = null
    private val caps = mutableListOf<Pair<Key, TextView>>()

    fun show(layout: KeyboardLayout, shift: ShiftMode = ShiftMode.OFF) {
        // Shift changes only relabel the keys. Rebuilding them would lose a quick tap that follows.
        if (layout != shownLayout) build(layout)
        caps.forEach { (key, cap) -> label(cap, key, layout, shift) }
    }

    private fun build(layout: KeyboardLayout) {
        clear()
        shownLayout = layout
        layout.rows.forEach { row ->
            val rowView = LinearLayout(context).apply { orientation = HORIZONTAL }
            row.forEach { key -> rowView.addView(keyView(key), LayoutParams(0, dp(ROW_HEIGHT), key.weight)) }
            addView(rowView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
    }

    private fun clear() {
        removeAllViews()
        caps.clear()
        shownLayout = null
    }

    /** Replaces the keys with a scrolling language list of the same height, so the app above doesn't jump. */
    fun showLanguages(
        languages: List<KeyboardLayout>,
        current: KeyboardLayout,
        onPick: (KeyboardLayout) -> Unit,
        onOtherKeyboards: () -> Unit,
        onClose: () -> Unit,
    ) {
        val panelHeight = dp(ROW_HEIGHT) * current.rows.size
        clear()

        val header = LinearLayout(context).apply { orientation = HORIZONTAL }
        header.addView(
            listRow(context.getString(R.string.language_picker_title), textColor = "#A9ABB3"),
            LayoutParams(0, dp(ROW_HEIGHT), 1f),
        )
        header.addView(
            listRow("✕", onClick = onClose).apply {
                gravity = Gravity.CENTER
                contentDescription = context.getString(R.string.language_picker_close)
            },
            LayoutParams(dp(56), dp(ROW_HEIGHT)),
        )
        addView(header, LayoutParams(LayoutParams.MATCH_PARENT, dp(ROW_HEIGHT)))

        val list = LinearLayout(context).apply { orientation = VERTICAL }
        fun add(row: View) = list.addView(
            row,
            LayoutParams(LayoutParams.MATCH_PARENT, dp(ROW_HEIGHT - 4)).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) },
        )
        languages.forEach { language ->
            val selected = language == current
            add(listRow(language.name, if (selected) ACTIVE_COLOR else KEY_COLOR) { onPick(language) }
                .apply { isSelected = selected })
        }
        add(listRow(context.getString(R.string.other_keyboards), textColor = "#A9ABB3", onClick = onOtherKeyboards))
        addView(
            ScrollView(context).apply { addView(list) },
            LayoutParams(LayoutParams.MATCH_PARENT, panelHeight - dp(ROW_HEIGHT)),
        )
    }

    private fun listRow(
        label: String,
        background: String? = null,
        textColor: String = "#FFFFFF",
        onClick: (() -> Unit)? = null,
    ) = TextView(context).apply {
        text = label
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(16), 0, dp(16), 0)
        setTextColor(Color.parseColor(textColor))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
        background?.let { setBackgroundColor(Color.parseColor(it)) }
        onClick?.let { action ->
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                action()
            }
        }
    }

    private fun label(cap: TextView, key: Key, layout: KeyboardLayout, shift: ShiftMode) {
        val shifted = shift != ShiftMode.OFF
        val label = when {
            key.action == KeyAction.SPACE -> layout.name
            key.action == KeyAction.SHIFT && shift == ShiftMode.LOCKED -> "⇪"
            else -> key.label(shifted)
        }
        val sizeSp = if (label.length > 2) 13 else 20
        cap.text = label
        cap.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp.toFloat())
        // Shrinks wide letters such as ဪ so they fit the key (Android 8+)
        TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(cap, 10, sizeSp, 1, TypedValue.COMPLEX_UNIT_SP)
        // Shift turns blue for one character; caps lock inverts the key so the two can't be confused
        val (background, textColor) = when {
            key.action != KeyAction.SHIFT || shift == ShiftMode.OFF -> KEY_COLOR to "#FFFFFF"
            shift == ShiftMode.LOCKED -> "#FFFFFF" to "#1E1F22"
            else -> ACTIVE_COLOR to "#FFFFFF"
        }
        cap.setBackgroundColor(Color.parseColor(background))
        cap.setTextColor(Color.parseColor(textColor))
    }

    /** A key cap inside a padded frame, so keys have gaps between them. [label] fills in the text. */
    private fun keyView(key: Key) = FrameLayout(context).apply {
        setPadding(dp(2), dp(3), dp(2), dp(3))
        val cap = TextView(context).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onKey(key)
            }
            if (key.action == KeyAction.BACKSPACE) {
                setOnLongClickListener { repeatWhilePressed(this) { onKey(key) }; true }
            }
            if (key.action == KeyAction.LANGUAGE) {
                contentDescription = context.getString(R.string.language_key)
                setOnLongClickListener { onLanguageKeyHeld(); true }
            }
        }
        caps += key to cap
        addView(cap, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    }

    /** Runs [action] now and then repeatedly until the finger lifts or slides off the key. */
    private fun repeatWhilePressed(view: View, action: () -> Unit) {
        action()
        view.postDelayed({ if (view.isPressed && view.isAttachedToWindow) repeatWhilePressed(view, action) }, REPEAT_MILLIS)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private companion object {
        const val ROW_HEIGHT = 48
        const val REPEAT_MILLIS = 50L
        const val KEY_COLOR = "#3A3B3F"
        const val ACTIVE_COLOR = "#5B6EE1"
    }
}
