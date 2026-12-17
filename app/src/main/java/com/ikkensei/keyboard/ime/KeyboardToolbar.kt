package com.ikkensei.keyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.ikkensei.keyboard.R

/**
 * A button on the toolbar.
 * @param isOn highlights it, for tools that stay open
 * @param isShown for tools that are only there when they are of use
 * @param onHeld for tools that work while they are held: called with true when pressed, and false when let go
 */
class Tool(
    val icon: Int,
    val description: Int,
    val isOn: () -> Boolean = { false },
    val isShown: () -> Boolean = { true },
    val onHeld: ((Boolean) -> Unit)? = null,
    val onClick: () -> Unit = {},
)

/**
 * The thin bar above the keys. It scrolls if there are more [tools] than fit, can be collapsed to a
 * handle, and shows short messages or suggested words in place of the tools.
 */
@SuppressLint("ViewConstructor")
class KeyboardToolbar(
    context: Context,
    style: KeyboardStyle,
    private val tools: List<Tool>,
    private var collapsed: Boolean,
    private val onCollapsed: (Boolean) -> Unit,
    private val tapFeedback: (View) -> Unit,
) : LinearLayout(context) {

    class Action(val label: Int, val onClick: () -> Unit)

    private val colors = style.colors
    private val hideMessage = Runnable { clearMessage() }
    private var showingMessage = false

    /** Draws the message again after suggestions took its place. */
    private var drawMessage = {}
    private var suggestions = emptyList<String>()

    /** Stays as tall as it is with suggestions, so that the keys don't jump with every word. */
    var keepOpen = false
        set(value) {
            if (field == value) return
            field = value
            refresh()
        }

    init {
        gravity = Gravity.CENTER_VERTICAL
        showTools()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(hideMessage)
        super.onDetachedFromWindow()
    }

    /** Draws the tools again, after one was switched on or off. Leaves a message alone. */
    fun refresh() {
        if (!showingMessage) showTools()
    }

    /** Shows [words] to pick from, the first being the one that space takes. With none, shows what was there before. */
    fun suggest(words: List<String>, onPick: (String) -> Unit) {
        if (words == suggestions) return
        suggestions = words
        if (words.isEmpty()) return if (showingMessage) drawMessage() else showTools()
        removeAllViews()
        val row = LinearLayout(context)
        words.forEachIndexed { i, word ->
            val view = TextView(context).apply {
                text = word
                gravity = Gravity.CENTER
                maxLines = 1
                setTextColor(if (i == 0) colors.onAccent else colors.text)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                setPadding(dp(14), 0, dp(14), 0)
                background = keyBackground(if (i == 0) colors.accent else colors.background, colors.pressed)
                setOnClickListener { tapFeedback(this); onPick(word) }
            }
            row.addView(view, LayoutParams(LayoutParams.WRAP_CONTENT, dp(HEIGHT - 4)).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) })
        }
        val scroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            addView(row)
        }
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, dp(HEIGHT)))
    }

    private fun showTools() {
        if (suggestions.isNotEmpty()) return
        removeAllViews()
        if (collapsed && !keepOpen) {
            val handle = icon(R.drawable.ic_collapse, R.string.toolbar_show) { collapse(false) }
            handle.rotation = 180f
            addView(handle, LayoutParams(LayoutParams.MATCH_PARENT, dp(COLLAPSED)))
            return
        }
        val row = LinearLayout(context)
        tools.filter { it.isShown() }.forEach { tool ->
            val view = icon(tool.icon, tool.description, tool.onClick)
            tool.onHeld?.let { whileHeld(view, it) }
            if (tool.isOn()) {
                view.isSelected = true
                view.background = keyBackground(colors.accent, colors.pressed)
                view.imageTintList = ColorStateList.valueOf(colors.onAccent)
            }
            row.addView(view, LayoutParams(dp(46), dp(HEIGHT - 4)).apply { setMargins(dp(3), dp(2), dp(3), dp(2)) })
        }
        val scroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            addView(row)
        }
        addView(scroll, LayoutParams(0, dp(HEIGHT), 1f))
        if (!keepOpen) addView(icon(R.drawable.ic_collapse, R.string.toolbar_hide) { collapse(true) }, LayoutParams(dp(46), dp(HEIGHT)))
    }

    @SuppressLint("ClickableViewAccessibility") // holding is all it does, a click has no meaning
    private fun whileHeld(view: View, onHeld: (Boolean) -> Unit) = view.setOnTouchListener { _, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                view.parent.requestDisallowInterceptTouchEvent(true) // a moving thumb must not scroll the tools
                view.isPressed = true
                tapFeedback(view)
                onHeld(true)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                view.isPressed = false
                onHeld(false)
            }
        }
        true
    }

    private fun collapse(value: Boolean) {
        collapsed = value
        onCollapsed(value)
        showTools()
    }

    /**
     * Shows [text] in place of the tools, even while collapsed.
     * @param onClose called if the user closes it. With this it stays until closed or replaced,
     *   without it the message leaves by itself.
     */
    fun message(text: String, actions: List<Action> = emptyList(), onClose: (() -> Unit)? = null) {
        removeCallbacks(hideMessage)
        showingMessage = true
        drawMessage = { drawMessage(text, actions, onClose) }
        if (suggestions.isEmpty()) drawMessage()
        if (onClose == null) postDelayed(hideMessage, if (actions.isEmpty()) SHORT_MILLIS else LONG_MILLIS)
    }

    private fun drawMessage(text: String, actions: List<Action>, onClose: (() -> Unit)?) {
        removeAllViews()
        addView(
            TextView(context).apply {
                accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
                this.text = text
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(colors.text)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(dp(10), 0, dp(6), 0)
            },
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f),
        )
        actions.forEach { action ->
            addView(button(action), LayoutParams(LayoutParams.WRAP_CONTENT, dp(HEIGHT - 6)).apply { setMargins(dp(2), dp(3), dp(2), dp(3)) })
        }
        addView(
            icon(R.drawable.ic_close, R.string.close) {
                clearMessage()
                onClose?.invoke()
            },
            LayoutParams(dp(42), dp(HEIGHT)),
        )
    }

    fun clearMessage() {
        removeCallbacks(hideMessage)
        if (!showingMessage) return
        showingMessage = false
        showTools()
    }

    private fun button(action: Action) = TextView(context).apply {
        setText(action.label)
        gravity = Gravity.CENTER
        maxLines = 1
        setTextColor(colors.onAccent)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        setPadding(dp(12), 0, dp(12), 0)
        background = keyBackground(colors.accent, colors.pressed)
        setOnClickListener {
            tapFeedback(this)
            clearMessage()
            action.onClick()
        }
    }

    private fun icon(image: Int, description: Int, onClick: () -> Unit) = ImageView(context).apply {
        setImageResource(image)
        scaleType = ImageView.ScaleType.CENTER
        imageTintList = ColorStateList.valueOf(colors.mutedText)
        contentDescription = context.getString(description)
        background = keyBackground(colors.background, colors.pressed)
        setOnClickListener { tapFeedback(this); onClick() }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val HEIGHT = 36
        const val COLLAPSED = 18
        const val SHORT_MILLIS = 3000L
        const val LONG_MILLIS = 6000L
    }
}
