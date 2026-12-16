package com.ikkensei.keyboard.settings

import android.content.Context
import android.content.SharedPreferences
import com.ikkensei.keyboard.engine.EngineOptions
import com.ikkensei.keyboard.layout.KeyboardLayout
import com.ikkensei.keyboard.layout.Layouts

/**
 * Everything the user can configure, stored on the device only.
 *
 * To add a setting: add a key and a property here, a row in SettingsFragment, and read the
 * property where it matters. The keyboard reloads itself whenever one of these changes.
 */
class KeyboardSettings(context: Context) {
    val prefs: SharedPreferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    val theme: String get() = prefs.getString(THEME, THEME_SYSTEM) ?: THEME_SYSTEM
    val keyHeightDp: Int get() = (prefs.getString(KEY_HEIGHT, null) ?: KEY_HEIGHT_NORMAL).toInt()
    val vibrate: Boolean get() = prefs.getBoolean(VIBRATE, true)
    val sound: Boolean get() = prefs.getBoolean(SOUND, false)

    val engineOptions: EngineOptions
        get() = EngineOptions(stackOnDoubleSpace = prefs.getBoolean(STACK_ON_DOUBLE_SPACE, true))

    /** Languages that are switched on. New ones are on by default, and there is always at least one. */
    val languages: List<KeyboardLayout>
        get() = Layouts.all.filter { prefs.getBoolean(languageKey(it), true) }.ifEmpty { Layouts.all }

    companion object {
        const val FILE = "keyboard"

        const val THEME = "theme"
        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"

        const val KEY_HEIGHT = "key_height"
        const val KEY_HEIGHT_SHORT = "42"
        const val KEY_HEIGHT_NORMAL = "48"
        const val KEY_HEIGHT_TALL = "56"

        const val VIBRATE = "vibrate"
        const val SOUND = "sound"
        const val STACK_ON_DOUBLE_SPACE = "stack_on_double_space"

        // The keyboard's own memory, not user settings
        const val CURRENT_LANGUAGE = "language"
        const val PREVIOUS_LANGUAGE = "previous_language"

        fun languageKey(language: KeyboardLayout) = "language_on_${language.id}"
    }
}
