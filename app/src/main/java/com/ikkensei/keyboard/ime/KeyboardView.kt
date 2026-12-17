package com.ikkensei.keyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.TextViewCompat
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyAction
import com.ikkensei.keyboard.layout.KeyboardLayout
import com.ikkensei.keyboard.layout.ShiftMode
import com.ikkensei.keyboard.sound.KeySounds
import com.ikkensei.keyboard.sound.SoundPack

/** Minimal view-based keyboard. Phase 1 replaces it with a custom-drawn view (popups, long-press, swipe). */
class KeyboardView(
    context: Context,
    private val style: KeyboardStyle,
    private val onKey: (Key) -> Unit,
    /** Null where keys only react to taps, as on the sound mapping page. */
    private val onLanguageKeyHeld: (() -> Unit)? = null,
    private val sounds: KeySounds? = null,
    /** Set to highlight only certain keys, instead of the usual enter key colour. */
    private val isMarked: ((Key) -> Boolean)? = null,
    /** Its labels, such as note names, are shown in the corner of the keys. */
    private val soundPack: SoundPack? = null,
) : LinearLayout(context) {

    private val colors = style.colors
    private var shownLayout: KeyboardLayout? = null
    private var shownShift = ShiftMode.OFF
    private val caps = mutableListOf<Pair<Key, View>>()
    private val cornerLabels = mutableListOf<View>()

    /** Shows * in place of every name. Icons stay, since those keys are always in the same place. */
    var hideNames = false
        set(value) {
            if (field == value) return
            field = value
            labelAll()
        }

    /** Whether the sound pack's labels are shown. They could tell which key is which. */
    var showSoundLabels = true
        set(value) {
            field = value
            cornerLabels.forEach { it.isVisible = value }
        }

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

    override fun onDetachedFromWindow() {
        sounds?.stopAll()
        super.onDetachedFromWindow()
    }

    fun show(layout: KeyboardLayout, shift: ShiftMode = ShiftMode.OFF) {
        // Shift changes only relabel the keys. Rebuilding them would lose a quick tap that follows.
        if (layout != shownLayout) build(layout)
        shownShift = shift
        labelAll()
    }

    private fun labelAll() {
        val layout = shownLayout ?: return
        caps.forEach { (key, cap) -> label(cap, key, layout, shownShift) }
    }

    private fun build(layout: KeyboardLayout) {
        clear()
        shownLayout = layout
        layout.rows.forEachIndexed { rowIndex, row ->
            val rowView = LinearLayout(context).apply { orientation = HORIZONTAL }
            var column = 0
            row.forEach { key ->
                if (key.action == KeyAction.TEXT) column++
                val spot = if (key.action == KeyAction.TEXT) "row${rowIndex + 1}.$column" else ""
                rowView.addView(keyView(key, spot), LayoutParams(0, dp(style.rowHeightDp), key.weight))
            }
            addView(rowView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
    }

    private fun clear() {
        sounds?.stopAll()
        removeAllViews()
        caps.clear()
        cornerLabels.clear()
        shownLayout = null
    }

    private fun label(cap: View, key: Key, layout: KeyboardLayout, shift: ShiftMode) {
        if (cap is ImageView) {
            if (key.action == KeyAction.SHIFT && isMarked == null) labelShift(cap, shift)
            return
        }
        cap as TextView
        val name = if (key.action == KeyAction.SPACE) layout.name else key.label(shift != ShiftMode.OFF)
        val label = if (hideNames) "*" else name
        cap.contentDescription = if (hideNames) name else null // screen reader users can't use a * either
        val sizeSp = if (label == layout.name || label.length > 2) 14 else 22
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

    /**
     * A key cap inside a padded frame, so keys have gaps between them. [label] fills in the text.
     * [spot] is the key's place for sound packs, see [SoundPack.assignmentFor].
     */
    private fun keyView(key: Key, spot: String) = FrameLayout(context).apply {
        setPadding(dp(2), dp(3), dp(2), dp(3))
        val cap = when (key.action) {
            KeyAction.SHIFT -> iconCap(R.drawable.ic_key_shift, R.string.shift_key)
            KeyAction.BACKSPACE -> iconCap(R.drawable.ic_key_backspace, R.string.backspace_key)
            KeyAction.ENTER -> iconCap(R.drawable.ic_key_enter, R.string.enter_key)
            KeyAction.LANGUAGE -> iconCap(R.drawable.ic_key_globe, R.string.language_key)
            KeyAction.EMOJI -> iconCap(R.drawable.ic_key_emoji, R.string.emoji_key)
            else -> TextView(context).apply {
                gravity = Gravity.CENTER
                maxLines = 1
                setTextColor(if (key.action == KeyAction.SPACE) colors.mutedText else colors.text)
            }
        }
        val typesText = key.action == KeyAction.TEXT || key.action == KeyAction.SPACE
        val accented = isMarked?.invoke(key) ?: (key.action == KeyAction.ENTER)
        cap.background = when {
            accented -> keyBackground(colors.accent)
            typesText -> keyBackground(colors.key)
            else -> keyBackground(colors.specialKey)
        }
        if (accented) {
            if (cap is ImageView) cap.imageTintList = ColorStateList.valueOf(colors.onAccent)
            if (cap is TextView) cap.setTextColor(colors.onAccent)
        }
        cap.setOnClickListener {
            vibrate(cap)
            onKey(key)
        }
        if (sounds != null) playWhilePressed(cap, key, spot, sounds)
        if (onLanguageKeyHeld != null) when (key.action) {
            KeyAction.BACKSPACE -> cap.setOnLongClickListener { repeatWhilePressed(cap) { onKey(key) }; true }
            KeyAction.LANGUAGE -> cap.setOnLongClickListener { onLanguageKeyHeld(); true }
            else -> Unit
        }
        // The framework's own long-press buzz would ignore the vibration setting
        cap.isHapticFeedbackEnabled = style.vibrate
        caps += key to cap
        addView(cap, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        soundPack?.assignmentFor(key, spot)?.label?.let {
            val corner = cornerLabel(it, if (accented) colors.onAccent else colors.mutedText)
            corner.isVisible = showSoundLabels
            cornerLabels += corner
            addView(corner)
        }
    }

    private fun cornerLabel(text: String, color: Int) = TextView(context).apply {
        this.text = text
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, 9f) // not sp: it has to fit the corner
        includeFontPadding = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END,
        ).apply { setMargins(0, dp(2), dp(4), 0) }
    }

    private fun iconCap(icon: Int, description: Int) = ImageView(context).apply {
        setImageResource(icon)
        scaleType = ImageView.ScaleType.CENTER
        imageTintList = ColorStateList.valueOf(colors.text)
        contentDescription = context.getString(description)
    }

    private fun keyBackground(color: Int) = keyBackground(color, colors.pressed)

    fun vibrate(view: View) {
        if (style.vibrate) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    /** For the language list and the emoji panel, whose buttons aren't keys and have no sound of their own. */
    fun tapFeedback(view: View) {
        vibrate(view)
        sounds?.standardClick()
    }

    /** Only listens: the touch still goes on to the key's click and long-press handling. */
    @SuppressLint("ClickableViewAccessibility")
    private fun playWhilePressed(cap: View, key: Key, spot: String, sounds: KeySounds) = cap.setOnTouchListener { _, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> sounds.press(key, spot)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> sounds.release(key.soundId)
        }
        false
    }

    /** Replaces the keys with [panel], at the same height as [current]'s keys. */
    fun showPanel(panel: View, current: KeyboardLayout) {
        clear()
        addView(panel, LayoutParams(LayoutParams.MATCH_PARENT, dp(style.rowHeightDp) * current.rows.size))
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
                setOnClickListener { tapFeedback(this); onClose() }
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
            onClick?.let { action -> setOnClickListener { tapFeedback(this); action() } }
        }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
