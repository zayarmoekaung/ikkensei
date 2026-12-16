package com.ikkensei.keyboard.ime

import android.content.Context
import android.content.res.Configuration
import com.ikkensei.keyboard.settings.KeyboardSettings

class KeyboardColors(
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
    }
}

/** How the keyboard looks and reacts, as chosen in settings. */
class KeyboardStyle(
    val dark: Boolean,
    val rowHeightDp: Int,
    val vibrate: Boolean,
    val sound: Boolean,
) {
    val colors = if (dark) KeyboardColors.DARK else KeyboardColors.LIGHT

    companion object {
        fun from(context: Context, settings: KeyboardSettings): KeyboardStyle {
            val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            return KeyboardStyle(
                dark = when (settings.theme) {
                    KeyboardSettings.THEME_LIGHT -> false
                    KeyboardSettings.THEME_DARK -> true
                    else -> night == Configuration.UI_MODE_NIGHT_YES
                },
                rowHeightDp = settings.keyHeightDp,
                vibrate = settings.vibrate,
                sound = settings.sound,
            )
        }
    }
}
