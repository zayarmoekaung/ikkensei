package com.ikkensei.keyboard.settings

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.graphics.ColorUtils
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.ime.readableOn
import com.ikkensei.keyboard.theme.Part

/** Any color at all, with sliders or by its code. */
object ColorPicker {
    fun show(context: Context, title: String, start: Int, onPick: (Int) -> Unit) {
        var color = start
        var sliding = false
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(12), dp(24), 0)
        }
        val code = EditText(context).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            filters = arrayOf(InputFilter.LengthFilter(9))
            gravity = Gravity.CENTER
            setText(Part.writeColor(start))
        }
        fun tint() {
            code.background = GradientDrawable().apply {
                cornerRadius = code.dp(14).toFloat()
                setColor(color)
                setStroke(code.dp(1), code.color(R.color.on_surface_variant))
            }
            code.setTextColor(readableOn(ColorUtils.compositeColors(color, code.color(R.color.surface))))
        }
        column.addView(code, LinearLayout.LayoutParams.MATCH_PARENT, column.dp(56))

        val parts = FloatArray(3).also { Color.colorToHSV(start, it) } + (Color.alpha(start) / 255f)
        val sliders = mutableListOf<Slider>()
        fun slider(@StringRes label: Int, index: Int, most: Float) {
            column.addView(TextView(context).apply { setText(label); setPadding(0, dp(10), 0, 0) })
            val slider = Slider(context).apply {
                valueTo = most
                value = parts[index].coerceIn(0f, most)
                contentDescription = context.getString(label)
                addOnChangeListener { _, value, fromUser ->
                    if (!fromUser) return@addOnChangeListener
                    parts[index] = value
                    color = Color.HSVToColor((parts[3] * 255).toInt(), parts.copyOf(3))
                    sliding = true // or the new code would move the sliders
                    code.setText(Part.writeColor(color))
                    sliding = false
                    tint()
                }
            }
            sliders += slider
            column.addView(slider)
        }
        slider(R.string.color_hue, 0, 360f)
        slider(R.string.color_saturation, 1, 1f)
        slider(R.string.color_brightness, 2, 1f)
        slider(R.string.color_opacity, 3, 1f)
        code.doAfterTextChanged { text ->
            if (sliding) return@doAfterTextChanged
            val typed = Part.parseColor("#" + text.toString().removePrefix("#"))?.takeIf { it != color } ?: return@doAfterTextChanged
            color = typed
            Color.colorToHSV(typed, parts)
            parts[3] = Color.alpha(typed) / 255f
            sliders.forEachIndexed { i, slider -> slider.value = parts[i].coerceIn(0f, slider.valueTo) }
            tint()
        }
        tint()
        MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setView(ScrollView(context).apply { addView(column) })
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.done) { _, _ -> onPick(color) }
            .show()
    }
}
