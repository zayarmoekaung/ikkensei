package com.ikkensei.keyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.media.Emoji
import com.ikkensei.keyboard.media.EmojiList
import com.ikkensei.keyboard.media.GridItem
import com.ikkensei.keyboard.media.MediaGrid
import com.ikkensei.keyboard.media.MediaKind
import com.ikkensei.keyboard.media.MediaLibrary
import com.ikkensei.keyboard.media.Thumbnails
import java.io.File
import kotlin.concurrent.thread

enum class MediaTab { EMOJI, STICKERS, MEMES }

/** Takes the place of the keys: emoji, stickers and memes, each on their own tab. */
@SuppressLint("ViewConstructor")
class MediaPanel(
    context: Context,
    private val style: KeyboardStyle,
    lettersLabel: String,
    private val actions: Actions,
) : LinearLayout(context) {

    interface Actions {
        val recentEmoji: List<String>
        fun onEmoji(emoji: String)

        /** Returns false if the field can't take it. */
        fun onImage(image: File, kind: MediaKind): Boolean
        fun onShare(image: File)
        fun onAddToLaunchPad(emoji: String)
        fun onAddToLaunchPad(image: File, kind: MediaKind)
        fun onBackspace()
        fun onLetters()

        /** Opens the page where images are added and removed. */
        fun onManage(kind: MediaKind)
        fun onTabChanged(tab: MediaTab)
        fun tapFeedback(view: View)
    }

    private val colors = style.colors
    private val library = MediaLibrary(context)
    private val categories = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
    private val categoryScroll = HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        isFillViewport = true
        addView(categories)
    }
    private val categoryMarks = mutableListOf<View>()
    private val body = FrameLayout(context)
    private val tabs = mutableMapOf<MediaTab, TextView>()
    private var overlay: View? = null
    private var tab: MediaTab? = null

    init {
        orientation = VERTICAL
        addView(categoryScroll, LayoutParams(LayoutParams.MATCH_PARENT, dp(40)))
        addView(body, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

        val bar = LinearLayout(context)
        bar.addView(
            button(lettersLabel, colors.specialKey) { actions.onLetters() }
                .apply { contentDescription = context.getString(R.string.language_picker_close) },
            barSpace(1.2f),
        )
        for ((value, name) in listOf(
            MediaTab.EMOJI to R.string.tab_emoji, MediaTab.STICKERS to R.string.tab_stickers, MediaTab.MEMES to R.string.tab_memes,
        )) {
            val view = button(context.getString(name), colors.background) { open(value) }
            tabs[value] = view
            bar.addView(view, barSpace(1.8f))
        }
        val backspace = icon(R.drawable.ic_key_backspace, R.string.backspace_key, colors.specialKey) { actions.onBackspace() }
        backspace.setOnLongClickListener { repeatWhilePressed(backspace) { actions.onBackspace() }; true }
        backspace.isHapticFeedbackEnabled = style.vibrate
        bar.addView(backspace, barSpace(1.2f))
        addView(bar, LayoutParams(LayoutParams.MATCH_PARENT, dp(46)))
    }

    private fun barSpace(weight: Float) =
        LayoutParams(0, LayoutParams.MATCH_PARENT, weight).apply { setMargins(dp(2), dp(3), dp(2), dp(3)) }

    fun open(newTab: MediaTab) {
        if (newTab == tab) return
        tab = newTab
        actions.onTabChanged(newTab)
        tabs.forEach { (value, view) ->
            view.isSelected = value == newTab
            view.background = keyBackground(if (value == newTab) colors.accent else colors.background)
            view.setTextColor(if (value == newTab) colors.onAccent else colors.mutedText)
        }
        clearBody()
        when (newTab) {
            MediaTab.EMOJI -> showEmoji()
            MediaTab.STICKERS -> showStickers()
            MediaTab.MEMES -> showMemes()
        }
    }

    private fun clearBody() {
        overlay = null
        body.removeAllViews()
        categories.removeAllViews()
        categoryMarks.clear()
    }

    private fun showEmoji() {
        val recent = actions.recentEmoji
        // Working out which emoji the phone can draw takes a moment, the first time
        thread {
            val groups = EmojiList.load(context.applicationContext)
            post { if (tab == MediaTab.EMOJI && body.childCount == 0) showEmoji(recent, groups) }
        }
    }

    private fun showEmoji(recent: List<String>, groups: List<List<Emoji>>) {
        val grid = grid(EMOJI_DP, onHold = { view, item -> if (item is GridItem.Symbol) showChoices(view, item.emoji) }) { _, item ->
            if (item is GridItem.Symbol) actions.onEmoji(item.emoji.base)
        }
        val names = resources.getStringArray(R.array.emoji_groups)
        // A recent emoji keeps its variants, so another skin tone is still one hold away
        val known = groups.flatten().flatMap { emoji -> (emoji.variants + emoji.base).map { it to emoji.variants } }.toMap()
        val sections = buildList {
            if (recent.isNotEmpty()) add(Triple("🕒", context.getString(R.string.emoji_recent), recent.map { Emoji(it, known[it].orEmpty()) }))
            groups.forEachIndexed { index, group -> if (group.isNotEmpty()) add(Triple(group[0].base, names[index], group)) }
        }
        sections.forEachIndexed { index, (symbol, name, _) ->
            val view = button(symbol, colors.background) { grid.scrollToSection(index); mark(index) }
            view.setTextColor(colors.text)
            view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 19f)
            view.contentDescription = name
            addCategory(view, weight = 1f)
        }
        grid.show(sections.flatMap { (_, name, emoji) -> listOf(GridItem.Header(name)) + emoji.map { GridItem.Symbol(it) } })
        showGrid(grid)
    }

    /**
     * A button to put the emoji on the launch pad, above its skin tones and genders. Holding one of those adds it instead.
     * Six to a row puts the neutral one first and its five tones beside it.
     */
    private fun showChoices(from: View, emoji: Emoji) {
        actions.tapFeedback(from)
        val rows = LinearLayout(context).apply {
            orientation = VERTICAL
            background = rounded(colors.key)
            setPadding(dp(6), dp(6), dp(6), dp(6))
            isClickable = true // a tap between two emoji shouldn't close it
        }
        val add = button(context.getString(R.string.launch_pad_add_item, emoji.base), colors.accent) {
            closeOverlay()
            actions.onAddToLaunchPad(emoji.base)
        }
        add.setTextColor(colors.onAccent)
        add.setPadding(dp(14), 0, dp(14), 0)
        rows.addView(add, LayoutParams(MATCH, dp(40)))
        // Three to a row if the launch pad leaves too little room for six
        val inRow = if (body.width >= dp(VARIANT_DP * 6 + 12)) 6 else 3
        if (emoji.variants.size > 1) emoji.variants.chunked(inRow).forEach { row ->
            val line = LinearLayout(context)
            row.forEach { variant ->
                val view = button(variant, colors.key) {
                    closeOverlay()
                    actions.onEmoji(variant)
                }
                view.setTextColor(colors.text)
                view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 27f)
                view.isHapticFeedbackEnabled = style.vibrate
                view.setOnLongClickListener {
                    closeOverlay()
                    actions.onAddToLaunchPad(variant)
                    true
                }
                line.addView(view, LayoutParams(dp(VARIANT_DP), dp(46)))
            }
            rows.addView(line)
        }
        showOverlay(
            android.widget.ScrollView(context).apply {
                isFillViewport = true
                setBackgroundColor(colors.background and 0x00FFFFFF or 0xCC000000.toInt())
                val frame = FrameLayout(context)
                frame.addView(rows, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
                frame.setOnClickListener { closeOverlay() }
                addView(frame)
            },
            FrameLayout.LayoutParams(MATCH, MATCH),
        )
    }

    private fun showStickers() {
        val packs = library.stickerPacks.filter { it.images.isNotEmpty() }
        val grid = imageGrid(MediaKind.STICKER)
        val description = context.getString(R.string.sticker)
        packs.forEachIndexed { index, pack ->
            val name = pack.name ?: context.getString(R.string.stickers_own)
            val view = icon(null, null, colors.background) { grid.scrollToSection(index); mark(index) }
            view.contentDescription = name
            view.scaleType = ImageView.ScaleType.FIT_CENTER
            view.setPadding(dp(4), dp(4), dp(4), dp(4))
            Thumbnails.show(pack.images.first(), view)
            addCategory(view)
        }
        addManageButton(MediaKind.STICKER)
        grid.show(
            packs.flatMap { pack ->
                val name = pack.name ?: context.getString(R.string.stickers_own)
                listOf(GridItem.Header(name)) +
                    pack.images.mapIndexed { i, file -> GridItem.Picture(file, "$name, $description ${i + 1}") }
            }.ifEmpty { listOf(GridItem.Message(context.getString(R.string.stickers_empty))) },
        )
        showGrid(grid)
    }

    private fun showMemes() {
        val memes = library.memes
        val grid = imageGrid(MediaKind.MEME)
        categories.addView(
            TextView(context).apply {
                text = context.getString(R.string.memes_own)
                setTextColor(colors.mutedText)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTypeface(typeface, Typeface.BOLD)
                setPadding(dp(8), 0, dp(8), 0)
            },
            LayoutParams(0, WRAP, 1f),
        )
        addManageButton(MediaKind.MEME)
        val description = context.getString(R.string.meme)
        grid.show(
            memes.mapIndexed { i, file -> GridItem.Picture(file, "$description ${i + 1}") }
                .ifEmpty { listOf(GridItem.Message(context.getString(R.string.memes_empty))) },
        )
        showGrid(grid)
    }

    private fun imageGrid(kind: MediaKind) = grid(
        IMAGE_DP,
        onHold = { view, item ->
            if (item is GridItem.Picture) {
                actions.tapFeedback(view)
                actions.onAddToLaunchPad(item.file, kind)
            }
        },
    ) { _, item ->
        if (item is GridItem.Picture && !actions.onImage(item.file, kind)) offerShare(item.file, kind)
    }

    private fun grid(cellDp: Int, onHold: ((View, GridItem) -> Unit)? = null, onTap: (View, GridItem) -> Unit) = MediaGrid(
        context, colors.text, colors.mutedText, colors.key, colors.pressed, cellDp,
        onTap = { view, item ->
            actions.tapFeedback(view)
            closeOverlay()
            onTap(view, item)
        },
        onHold = onHold,
    )

    private fun showGrid(grid: MediaGrid) {
        grid.onSection = ::mark
        grid.isHapticFeedbackEnabled = style.vibrate
        body.addView(grid, 0, FrameLayout.LayoutParams(MATCH, MATCH))
        mark(0)
    }

    private fun addCategory(view: View, weight: Float = 0f) {
        categoryMarks += view
        categories.addView(view, LayoutParams(if (weight > 0) 0 else dp(40), dp(36), weight).apply { setMargins(dp(1), 0, dp(1), 0) })
    }

    private fun addManageButton(kind: MediaKind) {
        val add = icon(
            R.drawable.ic_add, if (kind == MediaKind.STICKER) R.string.stickers_add else R.string.memes_add, colors.specialKey,
        ) { actions.onManage(kind) }
        categories.addView(add, LayoutParams(dp(44), dp(36)).apply { marginStart = dp(4) })
    }

    private fun mark(index: Int) = categoryMarks.forEachIndexed { i, view ->
        if (view.isSelected == (i == index)) return@forEachIndexed
        view.isSelected = i == index
        view.background = keyBackground(if (i == index) colors.key else colors.background)
        if (i == index && (view.left < categoryScroll.scrollX || view.right > categoryScroll.scrollX + categoryScroll.width)) {
            categoryScroll.smoothScrollTo(view.left, 0)
        }
    }

    /** Not every app takes images from keyboards, but nearly all can have one shared to them. */
    private fun offerShare(image: File, kind: MediaKind) {
        val message = if (kind == MediaKind.STICKER) R.string.stickers_not_accepted else R.string.memes_not_accepted
        val bar = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(colors.text)
            setPadding(dp(14), 0, dp(6), 0)
            isClickable = true
        }
        bar.addView(
            TextView(context).apply {
                accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
                text = context.getString(message)
                setTextColor(colors.background)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            },
            LayoutParams(0, WRAP, 1f),
        )
        val share = button(context.getString(R.string.share_instead), colors.accent) {
            closeOverlay()
            actions.onShare(image)
        }
        share.setTextColor(colors.onAccent)
        share.setPadding(dp(14), 0, dp(14), 0)
        bar.addView(share, LayoutParams(WRAP, dp(40)).apply { setMargins(dp(8), dp(6), 0, dp(6)) })
        showOverlay(bar, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) })
    }

    private fun showOverlay(view: View, place: FrameLayout.LayoutParams) {
        closeOverlay()
        overlay = view
        body.addView(view, place)
    }

    private fun closeOverlay() {
        overlay?.let(body::removeView)
        overlay = null
    }

    private fun button(label: String, color: Int, onClick: () -> Unit) = TextView(context).apply {
        text = label
        gravity = Gravity.CENTER
        maxLines = 1
        includeFontPadding = false
        setTextColor(colors.text)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        background = keyBackground(color)
        setOnClickListener { actions.tapFeedback(this); onClick() }
    }

    private fun icon(image: Int?, description: Int?, color: Int, onClick: () -> Unit) = ImageView(context).apply {
        if (image != null) {
            setImageResource(image)
            imageTintList = ColorStateList.valueOf(colors.text)
        }
        if (description != null) contentDescription = context.getString(description)
        scaleType = ImageView.ScaleType.CENTER
        background = keyBackground(color)
        setOnClickListener { actions.tapFeedback(this); onClick() }
    }

    private fun keyBackground(color: Int) = keyBackground(color, colors.pressed)

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val EMOJI_DP = 44
        const val IMAGE_DP = 76
        const val VARIANT_DP = 50
        const val MATCH = LayoutParams.MATCH_PARENT
        const val WRAP = LayoutParams.WRAP_CONTENT
    }
}
