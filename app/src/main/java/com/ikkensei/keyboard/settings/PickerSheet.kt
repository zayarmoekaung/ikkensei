package com.ikkensei.keyboard.settings

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.ikkensei.keyboard.R

internal fun View.dp(value: Int) = (value * resources.displayMetrics.density).toInt()
internal fun View.color(@ColorRes id: Int) = ContextCompat.getColor(context, id)

/** A panel that slides up with a grid of [PickerTile]s. Picking applies at once and the panel stays open. */
class PickerSheet(context: Context, title: String, hint: String, columns: Int) : BottomSheetDialog(context) {
    private val content: View = LayoutInflater.from(context).inflate(R.layout.sheet_picker, null)
    private val grid = TileGrid(content.findViewById(R.id.grid), columns)

    init {
        content.findViewById<TextView>(R.id.title).text = title
        content.findViewById<TextView>(R.id.hint).text = hint
        content.findViewById<View>(R.id.close).setOnClickListener { dismiss() }
        setContentView(content)
        behavior.skipCollapsed = true
        behavior.state = BottomSheetBehavior.STATE_EXPANDED
    }

    fun add(tile: PickerTile, picked: Boolean, onPick: () -> Unit) = grid.add(tile, picked, onPick)

    /** The last tile: adds something new instead of being picked. */
    fun addAction(tile: PickerTile, onClick: () -> Unit) {
        grid.addAction(tile, onClick)
        grid.fillRow()
    }
}

/** Fills [rows] with [PickerTile]s, of which one is picked. */
class TileGrid(private val rows: LinearLayout, private val columns: Int) {
    private val tiles = mutableListOf<PickerTile>()
    private var count = 0

    fun add(tile: PickerTile, picked: Boolean, onPick: () -> Unit) {
        tiles += tile
        tile.isSelected = picked
        tile.setOnClickListener {
            tiles.forEach { it.isSelected = it === tile }
            onPick()
        }
        place(tile)
    }

    /** Adds a tile that does something instead of being picked. */
    fun addAction(tile: PickerTile, onClick: () -> Unit) {
        tile.setOnClickListener { onClick() }
        place(tile)
    }

    /** Call this after the last tile. Invisible ones fill the row, so that it keeps its width. */
    fun fillRow() {
        while (count % columns != 0) place(View(rows.context).apply { visibility = View.INVISIBLE })
    }

    private fun place(view: View) {
        if (count % columns == 0) rows.addView(LinearLayout(rows.context), LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        val gap = rows.dp(5)
        (rows.getChildAt(rows.childCount - 1) as LinearLayout).addView(
            view,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply { setMargins(gap, gap, gap, gap) },
        )
        count++
    }
}

/** One choice in a [PickerSheet]: a picture with a name, and a remove button if it was added by the user. */
class PickerTile(context: Context, picture: View, pictureHeightDp: Int, name: String, detail: String? = null) : FrameLayout(context) {
    private val texts = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    init {
        val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        column.addView(picture, ViewGroup.LayoutParams.MATCH_PARENT, dp(pictureHeightDp))
        column.addView(texts, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        addView(column, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        val centered = detail == null
        texts.setPadding(dp(8), dp(if (centered) 2 else 8), dp(8), dp(10))
        addText(name, com.google.android.material.R.style.TextAppearance_Material3_LabelLarge, R.color.on_surface, 1, centered)
        if (detail != null) addText(detail, com.google.android.material.R.style.TextAppearance_Material3_BodySmall, R.color.on_surface_variant, 2, false)
        clipToOutline = true
        isSelected = false
    }

    private fun addText(value: String, style: Int, @ColorRes color: Int, lines: Int, centered: Boolean) = texts.addView(
        TextView(context).apply {
            text = value
            setTextAppearance(style)
            setTextColor(color(color))
            maxLines = lines
            ellipsize = android.text.TextUtils.TruncateAt.END
            if (centered) gravity = Gravity.CENTER
        },
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
    )

    override fun setSelected(selected: Boolean) {
        super.setSelected(selected)
        val shape = GradientDrawable().apply {
            cornerRadius = dp(16).toFloat()
            setColor(color(if (selected) R.color.selected else R.color.surface_raised))
        }
        background = shape
        // The border is in front, so a picture that fills the tile doesn't hide it
        val border = GradientDrawable().apply {
            cornerRadius = dp(16).toFloat()
            if (selected) setStroke(dp(2), color(R.color.primary))
        }
        val mask = GradientDrawable().apply {
            cornerRadius = dp(16).toFloat()
            setColor(-1)
        }
        foreground = RippleDrawable(ColorStateList.valueOf(color(R.color.primary) and 0x33FFFFFF), border, mask)
    }

    fun onRemove(description: String, action: () -> Unit): PickerTile {
        val button = ImageButton(context).apply {
            setImageResource(R.drawable.ic_close)
            imageTintList = ColorStateList.valueOf(color(R.color.on_surface))
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(6), dp(6), dp(6), dp(6))
            background = android.graphics.drawable.InsetDrawable(
                GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color(R.color.surface)) }, 0,
            )
            contentDescription = description
            setOnClickListener { action() }
        }
        // The round button is small, but a larger area around it reacts
        val area = FrameLayout(context).apply {
            addView(button, LayoutParams(dp(26), dp(26), Gravity.CENTER))
            setOnClickListener { action() }
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        addView(area, LayoutParams(dp(42), dp(42), Gravity.TOP or Gravity.END))
        return this
    }
}
