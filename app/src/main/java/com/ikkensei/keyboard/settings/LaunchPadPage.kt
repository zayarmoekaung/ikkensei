package com.ikkensei.keyboard.settings

import android.content.SharedPreferences
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.os.bundleOf
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.ime.KeyboardStyle
import com.ikkensei.keyboard.ime.LaunchPadView
import com.ikkensei.keyboard.launchpad.LaunchItem
import com.ikkensei.keyboard.launchpad.LaunchPad
import com.ikkensei.keyboard.launchpad.PhraseCapture

/** The launch pad's settings: its side, and what each button sends, looks like and sounds like. */
class LaunchPadPage : SoundPickingPage(R.layout.page_launch_pad) {
    private val pad by lazy { LaunchPad(requireContext()) }
    private var slot = 0

    /** The keyboard can change a button while this page shows. Must stay referenced: prefs hold it weakly. */
    private val onChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        slot = (savedInstanceState ?: arguments)?.getInt(SLOT) ?: 0
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(SLOT, slot)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.findViewById<ChipGroup>(R.id.side).apply {
            isSaveEnabled = false
            check(if (pad.onLeft) R.id.side_left else R.id.side_right)
            setOnCheckedStateChangeListener { _, ids -> pad.onLeft = R.id.side_left in ids }
        }
        view.findViewById<MaterialSwitch>(R.id.sound_on).apply {
            isSaveEnabled = false
            isChecked = pad.soundOn
            setOnCheckedChangeListener { _, on -> pad.soundOn = on }
        }
        view.findViewById<View>(R.id.write).setOnClickListener { writePhrase() }
        view.findViewById<View>(R.id.clear).setOnClickListener { pad.setItem(slot, null) }
        view.findViewById<View>(R.id.sound).setOnClickListener { choose(Target(slot.toString(), null)) }
        refresh()
    }

    override fun onStart() {
        super.onStart()
        pad.prefs.registerOnSharedPreferenceChangeListener(onChanged)
        refresh()
    }

    override fun onStop() {
        pad.prefs.unregisterOnSharedPreferenceChangeListener(onChanged)
        super.onStop()
    }

    override fun refresh() {
        val view = view ?: return
        val context = requireContext()
        val style = KeyboardStyle.from(context, settings)
        val preview = LaunchPadView(
            context, style, pad,
            object : LaunchPadView.Listener {
                override fun onTap(slot: Int) {
                    this@LaunchPadPage.slot = slot
                    refresh()
                }
            },
            showTools = false,
        )
        preview.lit = setOf(slot)
        view.findViewById<FrameLayout>(R.id.preview).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(style.colors.background)
            }
            removeAllViews()
            addView(preview, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
        }

        val item = pad.item(slot)
        view.findViewById<TextView>(R.id.slot_name).text = LaunchPadView.slotName(context, slot)
        view.findViewById<TextView>(R.id.slot_item).text =
            if (item == null) getString(R.string.launch_pad_empty) else LaunchPadView.describe(context, item)
        view.findViewById<MaterialButton>(R.id.clear).isEnabled = item != null
        val sound = view.findViewById<MaterialButton>(R.id.sound)
        sound.isEnabled = pad.soundOn
        sound.text =
            getString(R.string.launch_pad_sound, pad.sound(slot)?.let(library::find)?.name ?: getString(R.string.launch_pad_sound_none))
        showColors(view.findViewById(R.id.colors))
    }

    private fun showColors(rows: LinearLayout) {
        val picked = pad.color(slot)
        rows.removeAllViews()
        val names = resources.getStringArray(R.array.launch_pad_colors)
        (listOf<Int?>(null) + COLORS).withIndex().chunked(COLORS_IN_ROW).forEach { row ->
            val line = LinearLayout(context)
            row.forEach { (index, color) ->
                val swatch = TextView(context).apply {
                    gravity = Gravity.CENTER
                    val fill = color ?: color(R.color.surface_raised)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(fill)
                        if (color == null) setStroke(dp(1), color(R.color.on_surface_variant))
                    }
                    if (color == picked) text = "✓" else if (color == null) text = "A"
                    textSize = 18f
                    setTextColor(LaunchPadView.textOn(fill))
                    contentDescription = names[index]
                    isSelected = color == picked
                    setOnClickListener { pad.setColor(slot, color) }
                }
                val cell = FrameLayout(requireContext())
                cell.addView(swatch, FrameLayout.LayoutParams(cell.dp(44), cell.dp(44), Gravity.CENTER))
                line.addView(cell, LinearLayout.LayoutParams(0, cell.dp(54), 1f))
            }
            rows.addView(line)
        }
    }

    private fun writePhrase() {
        val context = requireContext()
        val slot = slot
        val field = EditText(context).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            filters = arrayOf(InputFilter.LengthFilter(PhraseCapture.MAX_LENGTH))
            maxLines = 5
            setHint(R.string.launch_pad_write_hint)
            pad.item(slot)?.takeIf { it.mediaKind == null && it.recording == null }?.let { append(it.value) }
        }
        val frame = FrameLayout(context).apply {
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(field)
        }
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.launch_pad_write)
            .setView(frame)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                field.text.toString().trim().takeIf { it.isNotEmpty() }?.let { pad.setItem(slot, LaunchItem.text(it)) }
            }
            .show()
        field.requestFocus()
    }

    override fun currentSound(target: Target) = pad.sound(target.id!!.toInt())

    override fun saveSound(target: Target, soundId: String?) = pad.setSound(target.id!!.toInt(), soundId)

    override fun sheetTitle(target: Target) =
        getString(R.string.sound_for_key, LaunchPadView.slotName(requireContext(), target.id!!.toInt()))

    override fun noSoundName(target: Target) = R.string.launch_pad_sound_none

    companion object {
        private const val SLOT = "slot"
        private const val WRAP = FrameLayout.LayoutParams.WRAP_CONTENT
        private const val COLORS_IN_ROW = 5

        /** Named in the same order in R.array.launch_pad_colors, after the theme's own colour. */
        private val COLORS = listOf(
            0xFFE5484D, 0xFFF2762E, 0xFFF5C518, 0xFF3DA35D, 0xFF17A2A2, 0xFF3E7BFA, 0xFF8E5BD9, 0xFFE667A5, 0xFF2B2D33,
        ).map { it.toInt() }

        fun create(slot: Int) = LaunchPadPage().apply { arguments = bundleOf(SLOT to slot) }
    }
}
