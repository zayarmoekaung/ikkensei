package com.ikkensei.keyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.widget.TextViewCompat
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.launchpad.LaunchItem
import com.ikkensei.keyboard.launchpad.LaunchKind
import com.ikkensei.keyboard.launchpad.LaunchPad
import com.ikkensei.keyboard.media.Thumbnails

/** The launch pad: a big round button with three smaller ones around it, and optionally buttons to add and record below. */
@SuppressLint("ViewConstructor")
class LaunchPadView(
    context: Context,
    private val style: KeyboardStyle,
    private val pad: LaunchPad,
    private val listener: Listener,
    private val showTools: Boolean = true,
) : ViewGroup(context) {

    interface Listener {
        fun onTap(slot: Int)
        fun onHold(slot: Int) = Unit
        fun onAdd() = Unit

        /** Starts recording keys, or stops it. */
        fun onRecord() = Unit

        /** Called the moment a button goes down. */
        fun onPress(slot: Int, view: View) = Unit
    }

    private val colors = style.colors
    private val buttons = List(LaunchPad.SLOTS) { button(it) }
    private val add = tool(R.string.launch_pad_add) { listener.onAdd() }
    private val record = tool(R.string.launch_pad_record) { listener.onRecord() }

    /** Changes the record button into a stop button. */
    var recording = false
        set(value) {
            field = value
            record.setImageResource(if (value) R.drawable.ic_stop else R.drawable.ic_record)
            record.background = keyBackground(if (value) RECORD_RED else colors.specialKey, colors.pressed)
            record.imageTintList = ColorStateList.valueOf(if (value) -1 else RECORD_RED)
            record.contentDescription = context.getString(if (value) R.string.launch_pad_stop else R.string.launch_pad_record)
        }

    /** Slots with their light on: the ones to choose from, or the one being edited. */
    var lit: Set<Int> = emptySet()
        set(value) {
            field = value
            refresh()
        }

    init {
        add.setImageResource(R.drawable.ic_add)
        recording = false
        buttons.forEach(::addView)
        if (showTools) listOf(add, record).forEach(::addView)
        refresh()
    }

    private fun tool(description: Int, onClick: () -> Unit) = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER
        imageTintList = ColorStateList.valueOf(style.colors.text)
        background = keyBackground(style.colors.specialKey, style.colors.pressed)
        contentDescription = context.getString(description)
        setOnClickListener { onClick() }
    }

    /** Shows the buttons as they are saved now. */
    fun refresh() = buttons.forEachIndexed { slot, button ->
        val item = pad.item(slot)
        val color = pad.color(slot) ?: when {
            item == null -> colors.specialKey
            slot == 0 -> colors.accent
            else -> colors.key
        }
        val what = if (item == null) context.getString(R.string.launch_pad_empty) else describe(context, item)
        button.contentDescription = "${slotName(context, slot)}: $what"
        button.show(color, if (item?.mediaKind != null) picture(item) else text(slot, item, color))
        button.light(on = slot in lit, blink = showTools)
    }

    private fun oval(color: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }

    private fun picture(item: LaunchItem) = ImageView(context).apply {
        Thumbnails.show(pad.fileOf(item), this)
        if (item.kind == LaunchKind.MEME) {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = oval(colors.specialKey)
            clipToOutline = true
        } else {
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
    }

    private fun text(slot: Int, item: LaunchItem?, color: Int) = TextView(context).apply {
        val big = slot == 0
        val faint = item == null && pad.color(slot) == null
        val isText = item?.kind == LaunchKind.PHRASE || item?.kind == LaunchKind.KEYS
        gravity = Gravity.CENTER
        includeFontPadding = false
        text = item?.let { it.recording?.label?.ifBlank { "⌨" } ?: it.value } ?: "+"
        setTextColor(if (faint) colors.mutedText else textOn(color))
        if (isText) {
            maxLines = if (big) 3 else 2
            ellipsize = TextUtils.TruncateAt.END
            val padding = dp(if (big) 3 else 1)
            setPadding(padding, 0, padding, 0)
        }
        val sizeDp = when {
            isText && text.length <= 3 -> if (big) 20f else 12f
            isText -> if (big) 13f else 9f
            item != null -> if (big) 31f else 17f
            else -> if (big) 26f else 16f
        }
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, sizeDp) // not sp: it has to fit the circle
        if (isText) {
            // Burmese lines are tall, and long words would be cut (Android 8+)
            TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(this, if (big) 10 else 7, sizeDp.toInt(), 1, TypedValue.COMPLEX_UNIT_DIP)
        }
    }

    @SuppressLint("ClickableViewAccessibility") // only listens, the click is handled as usual
    private fun button(slot: Int) = MechButton(context, style.dark).apply {
        isHapticFeedbackEnabled = style.vibrate
        setOnClickListener { listener.onTap(slot) }
        setOnLongClickListener { listener.onHold(slot); true }
        setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    press(true)
                    listener.onPress(slot, this)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    press(false)
                    // The click of the switch coming back up
                    if (style.vibrate && Build.VERSION.SDK_INT >= 27) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_RELEASE)
                }
            }
            false
        }
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        buttons.forEachIndexed { slot, button -> dp(if (slot == 0) BIG else SMALL).let { button.measure(exactly(it), exactly(it)) } }
        if (showTools) listOf(add, record).forEach { it.measure(exactly(dp(TOOL_WIDTH)), exactly(dp(TOOL))) }
        val least = dp(UP + DOWN + SMALL + 8 + if (showTools) TOOL + TOOL_MARGIN * 2 else 0)
        val fixed = MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY
        setMeasuredDimension(dp(WIDTH), if (fixed) MeasureSpec.getSize(heightSpec) else least)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val x = width / 2
        val room = if (showTools) height - dp(TOOL + TOOL_MARGIN) else height
        // The middle of the big button, with the whole group centred in the room there is
        val y = (room + dp(UP - DOWN)) / 2
        place(buttons[0], x, y)
        place(buttons[1], x - dp(SIDE), y - dp(UP))
        place(buttons[2], x + dp(SIDE), y - dp(UP))
        place(buttons[3], x, y + dp(DOWN))
        if (showTools) {
            val toolY = height - dp(TOOL_MARGIN + TOOL / 2)
            place(add, x - dp(TOOL_WIDTH / 2 + 2), toolY)
            place(record, x + dp(TOOL_WIDTH / 2 + 2), toolY)
        }
    }

    private fun place(view: View, x: Int, y: Int) {
        val left = x - view.measuredWidth / 2
        val top = y - view.measuredHeight / 2
        view.layout(left, top, left + view.measuredWidth, top + view.measuredHeight)
    }

    private fun exactly(size: Int) = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        // Sizes, and distances from the middle of the big button, in dp
        private const val WIDTH = 82
        private const val BIG = 70
        private const val SMALL = 39
        private const val SIDE = 20
        private const val UP = 52
        private const val DOWN = 56
        private const val TOOL = 34
        private const val TOOL_WIDTH = 34
        private const val TOOL_MARGIN = 9
        private const val RECORD_RED = 0xFFE5484D.toInt()

        /** Black or white, whichever can be read on [color]. */
        fun textOn(color: Int) = if (ColorUtils.calculateLuminance(color) > 0.4) 0xFF1E1F22.toInt() else -1

        fun slotName(context: Context, slot: Int): String =
            if (slot == 0) context.getString(R.string.launch_pad_big) else context.getString(R.string.launch_pad_small, slot)

        fun describe(context: Context, item: LaunchItem): String = when (item.kind) {
            LaunchKind.EMOJI -> item.value
            LaunchKind.PHRASE -> "“${item.value.replace('\n', ' ')}”"
            LaunchKind.KEYS -> "“${item.recording?.label.orEmpty()}”"
            LaunchKind.STICKER -> context.getString(R.string.launch_pad_sticker)
            LaunchKind.MEME -> context.getString(R.string.launch_pad_meme)
        }
    }
}
