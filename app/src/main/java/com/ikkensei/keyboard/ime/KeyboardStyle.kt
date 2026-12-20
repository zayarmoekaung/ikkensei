package com.ikkensei.keyboard.ime

import android.content.Context
import android.content.res.Configuration
import androidx.core.graphics.ColorUtils
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyAction
import com.ikkensei.keyboard.layout.KeyboardLayout
import com.ikkensei.keyboard.layout.ShiftMode
import com.ikkensei.keyboard.settings.KeyboardSettings
import com.ikkensei.keyboard.theme.KeyFont
import com.ikkensei.keyboard.theme.KeyShape
import com.ikkensei.keyboard.theme.KeyStyle
import com.ikkensei.keyboard.theme.Part
import com.ikkensei.keyboard.theme.Theme
import com.ikkensei.keyboard.theme.ThemePictures
import com.ikkensei.keyboard.theme.Themes

/** The colors of everything that isn't a key with a style of its own: the toolbar, panels and plain keys. */
data class KeyboardColors(
    val background: Int,
    val key: Int,
    /** Shift, backspace, enter and other keys that don't type a letter. */
    val specialKey: Int,
    val text: Int,
    val mutedText: Int,
    val pressed: Int,
    val accent: Int = 0xFF5B6EE1.toInt(),
    val onAccent: Int = 0xFFFFFFFF.toInt(),
) {
    companion object {
        val DARK = KeyboardColors(
            background = 0xFF1B1C1F.toInt(),
            key = 0xFF3A3C42.toInt(),
            specialKey = 0xFF292B30.toInt(),
            text = 0xFFFFFFFF.toInt(),
            mutedText = 0xFFA9ABB3.toInt(),
            pressed = 0x40FFFFFF,
        )
        val LIGHT = KeyboardColors(
            background = 0xFFE4E7EF.toInt(),
            key = 0xFFFFFFFF.toInt(),
            specialKey = 0xFFCCD2E0.toInt(),
            text = 0xFF1E1F22.toInt(),
            mutedText = 0xFF5A5E69.toInt(),
            pressed = 0x30000000,
        )

        /** Colors that go with a theme's [background]. */
        fun on(background: Int): KeyboardColors {
            val text = readableOn(background)
            return KeyboardColors(
                background = background,
                key = ColorUtils.blendARGB(background, text, 0.16f),
                specialKey = ColorUtils.blendARGB(background, text, 0.08f),
                text = text,
                mutedText = ColorUtils.blendARGB(text, background, 0.3f),
                pressed = ColorUtils.setAlphaComponent(text, 0x40),
            )
        }
    }
}

/** How the keyboard looks and feels, as chosen in settings. */
class KeyboardStyle(
    darkPreferred: Boolean,
    private val rowHeightDp: Int,
    val vibrate: Boolean,
    private val theme: Theme,
    private val pictures: ThemePictures,
) {
    val colors: KeyboardColors
    val dark: Boolean

    init {
        val background = theme.background.color(Part.COLOR)?.let { it or 0xFF000000.toInt() }
        val plain = if (background != null) KeyboardColors.on(background) else if (darkPreferred) KeyboardColors.DARK else KeyboardColors.LIGHT
        val enter = theme.style(Key("", action = KeyAction.ENTER), "").color(Part.COLOR)
        colors = if (enter == null) plain else seen(enter, plain.background).let { plain.copy(accent = it, onAccent = readableOn(it)) }
        dark = readableOn(colors.background) == -1
    }

    /** The color of [part], or null if there is none. */
    private fun KeyStyle.color(part: Part<Int>) = this[part]?.takeIf { it != Part.NO_COLOR }

    /** What a color that may be see-through looks like on [background]. */
    private fun seen(color: Int, background: Int) = ColorUtils.compositeColors(color, background)

    /** @param spot and [anonymous]: see [Theme.style] */
    fun look(key: Key, spot: String, anonymous: Boolean = false): KeyLook {
        val style = theme.style(key, spot, anonymous)
        val own = style[Part.COLOR]
        val plain = when (key.action) {
            KeyAction.ENTER -> colors.accent
            KeyAction.TEXT, KeyAction.SPACE -> colors.key
            else -> colors.specialKey
        }
        val text = style.color(Part.TEXT) ?: when {
            own != null -> readableOn(seen(own, colors.background))
            key.action == KeyAction.ENTER -> colors.onAccent
            key.action == KeyAction.SPACE -> colors.mutedText
            else -> colors.text
        }
        return textured(style).copy(
            color = own ?: plain,
            text = text,
            border = style.color(Part.BORDER),
            borderWidth = if (style.color(Part.BORDER) == null) 0 else style[Part.BORDER_WIDTH] ?: DEFAULT_BORDER,
            glow = style.color(Part.GLOW),
            depth = style[Part.DEPTH] ?: 0,
            shape = style[Part.SHAPE] ?: KeyShape.ROUNDED,
            font = style[Part.FONT] ?: KeyFont.NORMAL,
            textSize = style[Part.TEXT_SIZE] ?: 100,
            width = style[Part.WIDTH] ?: 100,
            height = style[Part.HEIGHT] ?: 100,
        )
    }

    /** Icon and look of the shift key, which is [off] while shift is off. */
    fun shiftLook(off: KeyLook, shift: ShiftMode): Pair<Int, KeyLook> {
        val (icon, color) = when (shift) {
            ShiftMode.OFF -> return R.drawable.ic_key_shift to off
            // A theme may have the accent on this key already
            ShiftMode.ONCE -> R.drawable.ic_key_shift_on to
                if (off.color == colors.accent) ColorUtils.blendARGB(off.color, off.text, 0.4f) else colors.accent
            ShiftMode.LOCKED -> R.drawable.ic_key_shift_lock to (off.text or 0xFF000000.toInt())
        }
        return icon to off.copy(color = color, color2 = null, text = readableOn(color))
    }

    private fun textured(style: KeyStyle): KeyLook {
        val texture = style[Part.TEXTURE]?.takeIf { it != Part.NO_TEXTURE }
        val picture = if (texture == null || isPattern(texture)) null else pictures.load(texture)
        return KeyLook(
            color = colors.background,
            color2 = style.color(Part.COLOR2),
            texture = texture,
            picture = picture,
            strength = style[Part.STRENGTH] ?: if (picture != null) 100 else KeyLook.DEFAULT_STRENGTH,
        )
    }

    /** Laid over the background where there is text right on it, or 0. A picture can make that hard to read. */
    val veil: Int
        get() = if (textured(theme.background).picture == null) 0 else ColorUtils.setAlphaComponent(colors.background, 0xCC)

    /** What is behind the keys. */
    fun background(dp: Float) = KeyDrawable(textured(theme.background), dp)

    /** How high a row is, in percent of the usual height. */
    fun rowPercent(looks: List<KeyLook>) = looks.maxOfOrNull { it.height } ?: 100

    fun rowHeight(percent: Int, dp: Float) = (rowHeightDp * dp * percent / 100).toInt()

    /** How high all the keys of [layout] are together, for panels that take their place. */
    fun heightOf(layout: KeyboardLayout, dp: Float) =
        layout.spots.sumOf { row -> rowHeight(rowPercent(row.map { (key, spot) -> look(key, spot) }), dp) }

    companion object {
        const val DEFAULT_BORDER = 1

        fun from(context: Context, settings: KeyboardSettings, theme: Theme = Themes(context).findOrDefault(settings.themeId).theme): KeyboardStyle {
            val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            return KeyboardStyle(
                darkPreferred = when (settings.brightness) {
                    KeyboardSettings.BRIGHTNESS_LIGHT -> false
                    KeyboardSettings.BRIGHTNESS_DARK -> true
                    else -> night == Configuration.UI_MODE_NIGHT_YES
                },
                rowHeightDp = settings.keyHeightDp,
                vibrate = settings.vibrate,
                theme = theme,
                pictures = ThemePictures(context),
            )
        }
    }
}
