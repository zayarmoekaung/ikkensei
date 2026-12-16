package com.ikkensei.keyboard.ime

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.media.AudioManager
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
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

/** Minimal view-based keyboard. Phase 1 replaces it with a custom-drawn view (popups, long-press, swipe). */
class KeyboardView(
    context: Context,
    private val style: KeyboardStyle,
    private val onKey: (Key) -> Unit,
    private val onLanguageKeyHeld: () -> Unit,
) : LinearLayout(context) {

    private val colors = style.colors
    private var shownLayout: KeyboardLayout? = null
    private val caps = mutableListOf<Pair<Key, View>>()

    init {
        orientation = VERTICAL
        setBackgroundColor(colors.background)
        setPadding(dp(3), dp(6), dp(3), dp(6))
        // Android 15+ draws keyboards behind the navigation bar, so keep the keys above it.
        ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(dp(3) + bars.left, dp(6), dp(3) + bars.right, dp(6) + bars.bottom)
            insets
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        ViewCompat.requestApplyInsets(this) // the view is replaced while showing when a setting changes
    }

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
            row.forEach { key -> rowView.addView(keyView(key), LayoutParams(0, dp(style.rowHeightDp), key.weight)) }
            addView(rowView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
    }

    private fun clear() {
        removeAllViews()
        caps.clear()
        shownLayout = null
    }

    private fun label(cap: View, key: Key, layout: KeyboardLayout, shift: ShiftMode) {
        if (cap is ImageView) {
            if (key.action == KeyAction.SHIFT) labelShift(cap, shift)
            return
        }
        cap as TextView
        val label = if (key.action == KeyAction.SPACE) layout.name else key.label(shift != ShiftMode.OFF)
        val sizeSp = if (key.action == KeyAction.SPACE || label.length > 2) 14 else 22
        cap.text = label
        cap.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp.toFloat())
        // Shrinks wide letters such as ဪ so they fit the key (Android 8+)
        TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(cap, 10, sizeSp, 1, TypedValue.COMPLEX_UNIT_SP)
    }

    /** Filled blue for one character, inverted with a bar for caps lock, so the two can't be confused. */
    private fun labelShift(cap: ImageView, shift: ShiftMode) {
        val (icon, background, tint) = when (shift) {
            ShiftMode.OFF -> Triple(R.drawable.ic_key_shift, colors.specialKey, colors.text)
            ShiftMode.ONCE -> Triple(R.drawable.ic_key_shift_on, colors.accent, colors.onAccent)
            ShiftMode.LOCKED -> Triple(R.drawable.ic_key_shift_lock, colors.text, colors.background)
        }
        cap.setImageResource(icon)
        cap.imageTintList = ColorStateList.valueOf(tint)
        cap.background = keyBackground(background)
    }

    /** A key cap inside a padded frame, so keys have gaps between them. [label] fills in the text. */
    private fun keyView(key: Key) = FrameLayout(context).apply {
        setPadding(dp(2), dp(3), dp(2), dp(3))
        val cap = when (key.action) {
            KeyAction.SHIFT -> iconCap(R.drawable.ic_key_shift, R.string.shift_key)
            KeyAction.BACKSPACE -> iconCap(R.drawable.ic_key_backspace, R.string.backspace_key)
            KeyAction.ENTER -> iconCap(R.drawable.ic_key_enter, R.string.enter_key)
            KeyAction.LANGUAGE -> iconCap(R.drawable.ic_key_globe, R.string.language_key)
            else -> TextView(context).apply {
                gravity = Gravity.CENTER
                maxLines = 1
                setTextColor(if (key.action == KeyAction.SPACE) colors.mutedText else colors.text)
            }
        }
        val typesText = key.action == KeyAction.TEXT || key.action == KeyAction.SPACE
        cap.background = when {
            typesText -> keyBackground(colors.key)
            key.action == KeyAction.ENTER -> keyBackground(colors.accent)
            else -> keyBackground(colors.specialKey)
        }
        if (key.action == KeyAction.ENTER) (cap as ImageView).imageTintList = ColorStateList.valueOf(colors.onAccent)
        cap.setOnClickListener {
            feedback(cap, key.action)
            onKey(key)
        }
        when (key.action) {
            KeyAction.BACKSPACE -> cap.setOnLongClickListener { repeatWhilePressed(cap) { onKey(key) }; true }
            KeyAction.LANGUAGE -> cap.setOnLongClickListener { onLanguageKeyHeld(); true }
            else -> Unit
        }
        // The framework's own long-press buzz would ignore the vibration setting
        cap.isHapticFeedbackEnabled = style.vibrate
        caps += key to cap
        addView(cap, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    }

    private fun iconCap(icon: Int, description: Int) = ImageView(context).apply {
        setImageResource(icon)
        scaleType = ImageView.ScaleType.CENTER
        imageTintList = ColorStateList.valueOf(colors.text)
        contentDescription = context.getString(description)
    }

    private fun keyBackground(color: Int) =
        RippleDrawable(ColorStateList.valueOf(colors.pressed), rounded(color), rounded(color))

    private fun rounded(color: Int) = GradientDrawable().apply {
        cornerRadius = dp(8).toFloat()
        setColor(color)
    }

    private fun feedback(view: View, action: KeyAction?) {
        if (style.vibrate) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (style.sound) {
            val effect = when (action) {
                KeyAction.BACKSPACE -> AudioManager.FX_KEYPRESS_DELETE
                KeyAction.ENTER -> AudioManager.FX_KEYPRESS_RETURN
                KeyAction.SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR
                else -> AudioManager.FX_KEYPRESS_STANDARD
            }
            context.getSystemService(AudioManager::class.java).playSoundEffect(effect, KEY_VOLUME)
        }
    }

    /** Replaces the keys with a scrolling language list of the same height, so the app above doesn't jump. */
    fun showLanguages(
        languages: List<KeyboardLayout>,
        current: KeyboardLayout,
        onPick: (KeyboardLayout) -> Unit,
        onOtherKeyboards: () -> Unit,
        onClose: () -> Unit,
    ) {
        val panelHeight = dp(style.rowHeightDp) * current.rows.size
        val headerHeight = dp(44)
        clear()

        val header = LinearLayout(context).apply { orientation = HORIZONTAL }
        header.addView(
            listRow(context.getString(R.string.language_picker_title), colors.mutedText).apply {
                setTypeface(typeface, Typeface.BOLD)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            },
            LayoutParams(0, headerHeight, 1f),
        )
        header.addView(
            iconCap(R.drawable.ic_close, R.string.language_picker_close).apply {
                background = keyBackground(colors.background)
                setOnClickListener { feedback(this, null); onClose() }
            },
            LayoutParams(dp(52), headerHeight),
        )
        addView(header, LayoutParams(LayoutParams.MATCH_PARENT, headerHeight))

        val list = LinearLayout(context).apply { orientation = VERTICAL }
        fun add(row: View) = list.addView(
            row,
            LayoutParams(LayoutParams.MATCH_PARENT, dp(46)).apply { setMargins(dp(4), dp(2), dp(4), dp(2)) },
        )
        languages.forEach { language ->
            val selected = language == current
            add(
                listRow(
                    language.name,
                    if (selected) colors.onAccent else colors.text,
                    if (selected) colors.accent else colors.key,
                ) { onPick(language) }.apply { isSelected = selected },
            )
        }
        add(listRow(context.getString(R.string.other_keyboards), colors.mutedText, colors.background, onOtherKeyboards))
        addView(
            ScrollView(context).apply { addView(list) },
            LayoutParams(LayoutParams.MATCH_PARENT, panelHeight - headerHeight),
        )
    }

    private fun listRow(label: String, textColor: Int, background: Int? = null, onClick: (() -> Unit)? = null) =
        TextView(context).apply {
            text = label
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), 0, dp(16), 0)
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            background?.let { this.background = keyBackground(it) }
            onClick?.let { action -> setOnClickListener { feedback(this, null); action() } }
        }

    /** Runs [action] now and then repeatedly until the finger lifts or slides off the key. */
    private fun repeatWhilePressed(view: View, action: () -> Unit) {
        action()
        view.postDelayed({ if (view.isPressed && view.isAttachedToWindow) repeatWhilePressed(view, action) }, REPEAT_MILLIS)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private companion object {
        const val REPEAT_MILLIS = 50L
        const val KEY_VOLUME = 0.5f
    }
}
