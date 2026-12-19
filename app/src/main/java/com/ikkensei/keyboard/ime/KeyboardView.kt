package com.ikkensei.keyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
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
import androidx.core.graphics.ColorUtils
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
import com.ikkensei.keyboard.theme.themeName

/** Minimal view-based keyboard. Phase 1 replaces it with a custom-drawn view (popups, long-press, swipe). */
class KeyboardView(
    context: Context,
    private val style: KeyboardStyle,
    private val onKey: (Key) -> Unit,
    /** Null where keys only react to taps, as on the sound mapping page. */
    private val onLanguageKeyHeld: (() -> Unit)? = null,
    private val sounds: KeySounds? = null,
    /** Which keys have a frame around them, where keys are chosen instead of typed with. */
    private val isChosen: ((Key) -> Boolean)? = null,
    /** Its labels, such as note names, are shown in the corner of the keys. */
    private val soundPack: SoundPack? = null,
) : LinearLayout(context) {

    private val colors = style.colors
    private var shownLayout: KeyboardLayout? = null
    private var shownShift = ShiftMode.OFF
    private val caps = mutableListOf<Triple<Key, View, KeyLook>>()
    private val cornerLabels = mutableListOf<View>()
    private lateinit var shiftLook: KeyLook

    /** Leaves out what a theme has only for single characters, which could tell which key is which. Counts from the next [show]. */
    var anonymous = false
        set(value) {
            if (field != value) shownLayout = null
            field = value
        }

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
        background = style.background(resources.displayMetrics.density)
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
        caps.forEach { (key, cap, look) -> label(cap, key, look, layout, shownShift) }
    }

    private fun build(layout: KeyboardLayout) {
        clear()
        shownLayout = layout
        layout.spots.forEach { row ->
            val looks = row.map { (key, spot) -> style.look(key, spot, anonymous) }
            val percent = style.rowPercent(looks)
            val height = style.rowHeight(percent, resources.displayMetrics.density)
            val rowView = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_HORIZONTAL
                // Wide keys take space from the others, but narrow ones leave it empty
                weightSum = maxOf(row.sumOf { it.first.weight.toDouble() }, row.indices.sumOf { row[it].first.weight * looks[it].width / 100.0 }).toFloat()
            }
            row.forEachIndexed { i, (key, spot) ->
                rowView.addView(keyView(key, spot, looks[i], percent), LayoutParams(0, height, key.weight * looks[i].width / 100))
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

    /** Shows where a sign goes on its letter, as in ◌ี. Burmese fonts already do this by themselves. */
    private fun withCircle(name: String): String {
        val needsCircle = name.firstOrNull()?.category == CharCategory.NON_SPACING_MARK && name[0] !in '\u1000'..'\u109F'
        return if (needsCircle) "◌$name" else name
    }

    private fun label(cap: View, key: Key, look: KeyLook, layout: KeyboardLayout, shift: ShiftMode) {
        if (cap is ImageView) {
            if (key.action == KeyAction.SHIFT && isChosen == null) labelShift(cap, shift)
            return
        }
        cap as TextView
        val name = if (key.action == KeyAction.SPACE) layout.name else key.label(shift != ShiftMode.OFF)
        val label = if (hideNames) "*" else withCircle(name)
        cap.contentDescription = if (label != name) name else null // screen reader users can't use a * either
        val usualSp = if (label == layout.name || name.length > 2) 14 else 22
        val sizeSp = maxOf(MIN_LABEL_SP + 1, usualSp * look.textSize / 100)
        cap.text = label
        cap.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp.toFloat())
        // Shrinks wide letters such as ဪ so they fit the key (Android 8+)
        TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(cap, MIN_LABEL_SP, sizeSp, 1, TypedValue.COMPLEX_UNIT_SP)
    }

    /** Filled blue for one character, inverted with a bar for caps lock, so the two can't be confused. */
    private fun labelShift(cap: ImageView, shift: ShiftMode) {
        val off = shiftLook
        val (icon, color) = when (shift) {
            ShiftMode.OFF -> R.drawable.ic_key_shift to off.color
            // A theme may have the accent on this key already
            ShiftMode.ONCE -> R.drawable.ic_key_shift_on to
                if (off.color == colors.accent) ColorUtils.blendARGB(off.color, off.text, 0.4f) else colors.accent
            ShiftMode.LOCKED -> R.drawable.ic_key_shift_lock to (off.text or 0xFF000000.toInt())
        }
        cap.setImageResource(icon)
        val look = if (shift == ShiftMode.OFF) off else off.copy(color = color, color2 = null, text = readableOn(color))
        val padding = cap.paddingTop to cap.paddingBottom
        cap.showLook(look, colors.pressed)
        cap.setPadding(0, padding.first, 0, padding.second)
        cap.imageTintList = ColorStateList.valueOf(look.text)
    }

    /**
     * A key cap inside a padded frame, so keys have gaps between them. [label] fills in the text.
     * [spot] is the key's place for sound packs, see [SoundPack.assignmentFor].
     */
    private fun keyView(key: Key, spot: String, look: KeyLook, rowPercent: Int) = FrameLayout(context).apply {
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
                typeface = look.typeface
                setTextColor(look.text)
            }
        }
        cap.showLook(look, ColorUtils.setAlphaComponent(look.text, 0x48), rowPercent, seed = (key.themeName + spot).hashCode())
        if (cap is ImageView) cap.imageTintList = ColorStateList.valueOf(look.text)
        if (key.action == KeyAction.SHIFT) shiftLook = KeyDrawable.inRow(look, rowPercent)
        // Keeps the label in the middle of the face, which is not the middle of the view
        val drop = dp(style.rowHeight(look.height, 1f)) * look.shape!!.labelDrop
        cap.setPadding(0, maxOf(0f, drop * 2).toInt(), 0, dp(look.depth) + maxOf(0f, -drop * 2).toInt())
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
        caps += Triple(key, cap, look)
        addView(cap, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        soundPack?.assignmentFor(key, spot)?.label?.let {
            val behind = ColorUtils.compositeColors(look.color, colors.background)
            val corner = cornerLabel(it, if (look.shape.filling) ColorUtils.blendARGB(look.text, behind, 0.25f) else colors.mutedText)
            corner.isVisible = showSoundLabels
            cornerLabels += corner
            addView(corner)
        }
        if (isChosen?.invoke(key) == true) foreground = chosenFrame()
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

    /** White with a blue line in it, which can be seen on keys of any color. */
    private fun chosenFrame(): Drawable {
        fun line(width: Int, color: Int) = GradientDrawable().apply {
            cornerRadius = dp(9).toFloat()
            setStroke(dp(width), color)
        }
        return LayerDrawable(arrayOf(line(5, -1), line(3, KeyboardColors.DARK.accent)))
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
        panel.setBackgroundColor(style.veil)
        addView(panel, LayoutParams(LayoutParams.MATCH_PARENT, style.heightOf(current, resources.displayMetrics.density)))
    }

    /** Replaces the keys with a scrolling language list of the same height, so the app above doesn't jump. */
    fun showLanguages(
        languages: List<KeyboardLayout>,
        current: KeyboardLayout,
        onPick: (KeyboardLayout) -> Unit,
        onOtherKeyboards: () -> Unit,
        onClose: () -> Unit,
    ) {
        val panelHeight = style.heightOf(current, resources.displayMetrics.density)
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
                background = keyBackground(0)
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
        add(listRow(context.getString(R.string.other_keyboards), colors.mutedText, 0, onOtherKeyboards))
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

    private companion object {
        const val MIN_LABEL_SP = 10
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
