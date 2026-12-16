package com.ikkensei.keyboard.media

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.AppCompatImageView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ikkensei.keyboard.R
import java.io.File

sealed interface GridItem {
    /** Starts a section. @param onRemove shows a remove button beside the title */
    class Header(val title: String, val onRemove: (() -> Unit)? = null) : GridItem
    class Symbol(val emoji: Emoji) : GridItem
    class Picture(val file: File, val description: String) : GridItem
    class Message(val text: String) : GridItem
}

/** A scrolling grid of emoji or images under headings, used in the keyboard and on the collection page. */
@SuppressLint("ViewConstructor")
class MediaGrid(
    context: Context,
    private val textColor: Int,
    private val mutedColor: Int,
    private val tileColor: Int,
    private val pressedColor: Int,
    private val cellDp: Int,
    private val onTap: (View, GridItem) -> Unit,
    private val onHold: ((View, GridItem) -> Unit)? = null,
) : RecyclerView(context) {
    private var items = emptyList<GridItem>()
    private val grid = GridLayoutManager(context, 1)

    /** Called with the number of the section at the top while scrolling. */
    var onSection: ((Int) -> Unit)? = null

    init {
        layoutManager = grid
        itemAnimator = null
        setHasFixedSize(true)
        grid.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int) = when (items[position]) {
                is GridItem.Header, is GridItem.Message -> grid.spanCount
                else -> 1
            }
        }
        adapter = Cells()
        addOnScrollListener(object : OnScrollListener() {
            override fun onScrolled(view: RecyclerView, dx: Int, dy: Int) {
                val top = grid.findFirstVisibleItemPosition()
                if (top >= 0) onSection?.invoke(maxOf(0, items.take(top + 1).count { it is GridItem.Header } - 1))
            }
        })
    }

    @SuppressLint("NotifyDataSetChanged") // always a different page
    fun show(newItems: List<GridItem>) {
        items = newItems
        adapter?.notifyDataSetChanged()
        grid.scrollToPositionWithOffset(0, 0)
    }

    fun scrollToSection(number: Int) {
        val position = items.withIndex().filter { it.value is GridItem.Header }.getOrNull(number)?.index ?: return
        stopScroll()
        grid.scrollToPositionWithOffset(position, 0)
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val width = MeasureSpec.getSize(widthSpec) - paddingLeft - paddingRight
        if (width > 0) grid.spanCount = maxOf(3, width / dp(cellDp))
        super.onMeasure(widthSpec, heightSpec)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int) = GradientDrawable().apply {
        cornerRadius = dp(10).toFloat()
        setColor(color)
    }

    private inner class Cell(view: View) : ViewHolder(view)

    private inner class Cells : Adapter<Cell>() {
        override fun getItemCount() = items.size

        override fun getItemViewType(position: Int) = when (items[position]) {
            is GridItem.Header -> HEADER
            is GridItem.Symbol -> SYMBOL
            is GridItem.Picture -> PICTURE
            is GridItem.Message -> MESSAGE
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Cell {
            val view = when (viewType) {
                HEADER -> header()
                SYMBOL -> TextView(context).apply {
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                    maxLines = 1
                    setTextColor(textColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_DIP, 27f) // not sp: it has to fit the cell
                    background = RippleDrawable(ColorStateList.valueOf(pressedColor), null, rounded(-1))
                    layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(cellDp))
                }
                PICTURE -> SquareImage(context).apply {
                    setPadding(dp(6), dp(6), dp(6), dp(6))
                    background = RippleDrawable(ColorStateList.valueOf(pressedColor), rounded(tileColor), rounded(-1))
                    layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
                        .apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
                }
                else -> TextView(context).apply {
                    gravity = Gravity.CENTER
                    setTextColor(mutedColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    setPadding(dp(24), dp(20), dp(24), dp(20))
                    layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
                }
            }
            return Cell(view).also { cell ->
                if (viewType != SYMBOL && viewType != PICTURE) return@also
                view.setOnClickListener { items.getOrNull(cell.bindingAdapterPosition)?.let { item -> onTap(view, item) } }
                if (onHold != null) view.setOnLongClickListener {
                    items.getOrNull(cell.bindingAdapterPosition)?.let { item -> onHold.invoke(view, item) }
                    true
                }
            }
        }

        override fun onBindViewHolder(holder: Cell, position: Int) {
            val view = holder.itemView
            when (val item = items[position]) {
                is GridItem.Header -> bindHeader(view as LinearLayout, item)
                is GridItem.Symbol -> (view as TextView).text = item.emoji.base
                is GridItem.Message -> (view as TextView).text = item.text
                is GridItem.Picture -> {
                    view.contentDescription = item.description
                    Thumbnails.show(item.file, view as ImageView)
                }
            }
        }

        private fun header() = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
            addView(
                TextView(context).apply {
                    setTextColor(mutedColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setTypeface(typeface, Typeface.BOLD)
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    setPadding(dp(8), dp(8), dp(8), dp(4))
                },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
            )
            addView(
                ImageView(context).apply {
                    setImageResource(R.drawable.ic_close)
                    scaleType = ImageView.ScaleType.CENTER
                    imageTintList = ColorStateList.valueOf(mutedColor)
                    background = RippleDrawable(ColorStateList.valueOf(pressedColor), null, rounded(-1))
                },
                LinearLayout.LayoutParams(dp(48), dp(48)),
            )
        }

        private fun bindHeader(view: LinearLayout, item: GridItem.Header) {
            (view.getChildAt(0) as TextView).text = item.title
            view.getChildAt(1).apply {
                visibility = if (item.onRemove == null) View.GONE else View.VISIBLE
                contentDescription = context.getString(R.string.sound_remove, item.title)
                setOnClickListener { item.onRemove?.invoke() }
            }
        }
    }

    private class SquareImage(context: Context) : AppCompatImageView(context) {
        init {
            scaleType = ScaleType.FIT_CENTER
        }

        override fun onMeasure(widthSpec: Int, heightSpec: Int) = super.onMeasure(
            widthSpec, MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthSpec), MeasureSpec.EXACTLY),
        )
    }

    private companion object {
        const val HEADER = 0
        const val SYMBOL = 1
        const val PICTURE = 2
        const val MESSAGE = 3
    }
}
