package com.ikkensei.keyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.launchpad.LaunchItem
import com.ikkensei.keyboard.launchpad.LaunchKind
import com.ikkensei.keyboard.launchpad.LaunchPad
import com.ikkensei.keyboard.media.Thumbnails

/** The launch pad: a big round button with three smaller ones around it, and optionally a + button below. */
@SuppressLint("ViewConstructor")
class LaunchPadView(
    context: Context,
    private val style: KeyboardStyle,
    private val pad: LaunchPad,
    private val listener: Listener,
    private val showAdd: Boolean = true,
) : ViewGroup(context) {

    interface Listener {
        fun onTap(slot: Int)
        fun onHold(slot: Int) = Unit
        fun onAdd() = Unit

        /** Called the moment a button is pressed, and [onRelease] when it is let go. */
        fun onPress(slot: Int, view: View) = Unit
        fun onRelease(slot: Int) = Unit
    }

    private val colors = style.colors
    private val buttons = List(LaunchPad.SLOTS) { button(it) }
    private val add = ImageView(context).apply {
        setImageResource(R.drawable.ic_add)
        scaleType = ImageView.ScaleType.CENTER
        imageTintList = ColorStateList.valueOf(colors.text)
        background = keyBackground(colors.specialKey, colors.pressed)
        contentDescription = context.getString(R.string.launch_pad_add)
        setOnClickListener { listener.onAdd() }
    }

    /** Slots drawn with a ring: the ones to choose from, or the one being edited. */
    var ringed: Set<Int> = emptySet()
        set(value) {
            field = value
            refresh()
        }

    init {
        buttons.forEach(::addView)
        if (showAdd) addView(add)
        refresh()
    }

    /** Shows the buttons as they are saved now. */
    fun refresh() = buttons.forEachIndexed { slot, button ->
        val item = pad.item(slot)
        val color = pad.color(slot) ?: when {
            item == null -> colors.specialKey
            slot == 0 -> colors.accent
            else -> colors.key
        }
        val ring = if (slot in ringed) dp(3) else 0
        button.background = oval(color).apply { if (ring > 0) setStroke(ring, style.colors.text) }
        button.foreground = RippleDrawable(ColorStateList.valueOf(colors.pressed), null, oval(-1))
        val what = if (item == null) context.getString(R.string.launch_pad_empty) else describe(context, item)
        button.contentDescription = "${slotName(context, slot)}: $what"
        button.removeAllViews()
        // A meme fills the circle, with the button's colour left as a border
        val margin = ring + if (item?.kind == LaunchKind.MEME) dp(if (slot == 0) 4 else 2) else 0
        button.addView(
            if (item?.mediaKind != null) picture(slot, item) else text(slot, item, color),
            FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
                .apply { setMargins(margin, margin, margin, margin) },
        )
    }

    private fun oval(color: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }

    private fun picture(slot: Int, item: LaunchItem) = ImageView(context).apply {
        Thumbnails.show(pad.fileOf(item), this)
        if (item.kind == LaunchKind.MEME) {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = oval(colors.specialKey)
            clipToOutline = true
        } else {
            scaleType = ImageView.ScaleType.FIT_CENTER
            val padding = dp(if (slot == 0) 10 else 6)
            setPadding(padding, padding, padding, padding)
        }
    }

    private fun text(slot: Int, item: LaunchItem?, color: Int) = TextView(context).apply {
        val big = slot == 0
        val faint = item == null && pad.color(slot) == null
        gravity = Gravity.CENTER
        includeFontPadding = false
        text = item?.value ?: "+"
        setTextColor(if (faint) colors.mutedText else textOn(color))
        val sizeDp = when (item?.kind) {
            LaunchKind.PHRASE -> {
                maxLines = if (big) 3 else 2
                ellipsize = TextUtils.TruncateAt.END
                val padding = dp(if (big) 7 else 4)
                setPadding(padding, 0, padding, 0)
                if (big) 12f else 9f
            }
            LaunchKind.EMOJI -> if (big) 34f else 20f
            else -> if (big) 28f else 20f
        }
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, sizeDp) // not sp: it has to fit the circle
    }

    @SuppressLint("ClickableViewAccessibility") // only listens, the click is handled as usual
    private fun button(slot: Int) = FrameLayout(context).apply {
        isHapticFeedbackEnabled = style.vibrate
        setOnClickListener { listener.onTap(slot) }
        setOnLongClickListener { listener.onHold(slot); true }
        setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.animate().scaleX(0.9f).scaleY(0.9f).setDuration(60)
                    listener.onPress(slot, view)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.animate().scaleX(1f).scaleY(1f).setDuration(120)
                    listener.onRelease(slot)
                }
            }
            false
        }
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        buttons.forEachIndexed { slot, button -> dp(if (slot == 0) BIG else SMALL).let { button.measure(exactly(it), exactly(it)) } }
        if (showAdd) add.measure(exactly(dp(WIDTH - 12)), exactly(dp(ADD)))
        val least = dp(UP + DOWN + SMALL + 8 + if (showAdd) ADD + ADD_MARGIN * 2 else 0)
        val fixed = MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY
        setMeasuredDimension(dp(WIDTH), if (fixed) MeasureSpec.getSize(heightSpec) else least)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val x = width / 2
        val room = if (showAdd) height - dp(ADD + ADD_MARGIN) else height
        // The middle of the big button, with the whole group centred in the room there is
        val y = (room + dp(UP - DOWN)) / 2
        place(buttons[0], x, y)
        place(buttons[1], x - dp(SIDE), y - dp(UP))
        place(buttons[2], x + dp(SIDE), y - dp(UP))
        place(buttons[3], x, y + dp(DOWN))
        if (showAdd) place(add, x, height - dp(ADD_MARGIN + ADD / 2))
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
        private const val BIG = 64
        private const val SMALL = 36
        private const val SIDE = 20
        private const val UP = 50
        private const val DOWN = 54
        private const val ADD = 34
        private const val ADD_MARGIN = 9

        /** Black or white, whichever can be read on [color]. */
        fun textOn(color: Int) = if (ColorUtils.calculateLuminance(color) > 0.4) 0xFF1E1F22.toInt() else -1

        fun slotName(context: Context, slot: Int): String =
            if (slot == 0) context.getString(R.string.launch_pad_big) else context.getString(R.string.launch_pad_small, slot)

        fun describe(context: Context, item: LaunchItem): String = when (item.kind) {
            LaunchKind.EMOJI -> item.value
            LaunchKind.PHRASE -> "“${item.value.replace('\n', ' ')}”"
            LaunchKind.STICKER -> context.getString(R.string.launch_pad_sticker)
            LaunchKind.MEME -> context.getString(R.string.launch_pad_meme)
        }
    }
}
