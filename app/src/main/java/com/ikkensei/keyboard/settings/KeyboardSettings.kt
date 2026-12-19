package com.ikkensei.keyboard.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.ikkensei.keyboard.engine.EngineOptions
import com.ikkensei.keyboard.language.LanguagePacks
import com.ikkensei.keyboard.layout.KeyboardLayout
import com.ikkensei.keyboard.layout.Layouts

/**
 * Everything the user can configure, stored on the device only.
 *
 * To add a setting: add a key and a property here, a row in SettingsFragment, and read the
 * property where it matters. The keyboard reloads itself whenever one of these changes.
 */
class KeyboardSettings(context: Context) {
    private val languagePacks = LanguagePacks(context.applicationContext)
    val prefs: SharedPreferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Whether a theme that leaves it open is light or dark. */
    val brightness: String get() = prefs.getString(BRIGHTNESS, null) ?: BRIGHTNESS_SYSTEM

    /** Id of the theme in use, see Themes. */
    val themeId: String? get() = prefs.getString(THEME, null)

    /** Uses a theme. The keyboard also reloads if it is the same one, which may have changed. */
    fun useTheme(id: String, withSound: Boolean = false) = prefs.edit {
        putString(THEME, id)
        putLong(THEME_CHANGED, System.currentTimeMillis())
        if (withSound) putBoolean(SOUND, true)
    }
    val keyHeightDp: Int get() = (prefs.getString(KEY_HEIGHT, null) ?: KEY_HEIGHT_NORMAL).toInt()
    val vibrate: Boolean get() = prefs.getBoolean(VIBRATE, true)
    val sound: Boolean get() = prefs.getBoolean(SOUND, false)

    /** Ultra privacy: character keys in random places, and "*" in place of key names. Either or both can be on. */
    val shuffleKeys: Boolean get() = prefs.getBoolean(SHUFFLE_KEYS, false)
    val hideKeyNames: Boolean get() = prefs.getBoolean(HIDE_KEY_NAMES, false)

    /** Whether the two above work in every field, or only where a password is typed. */
    val privateEverywhere: Boolean get() = prefs.getString(PRIVATE_FIELDS, null) == PRIVATE_FIELDS_ALL

    val engineOptions: EngineOptions
        get() = EngineOptions(stackOnDoubleSpace = prefs.getBoolean(STACK_ON_DOUBLE_SPACE, true), packEngine = languagePacks::engine)

    /** Every language there is: the built-in ones, then those the user added. */
    val allLanguages: List<KeyboardLayout> get() = Layouts.all + languagePacks.installed.map { it.layout }

    /** Languages that are switched on. New ones are on by default, and there is always at least one. */
    val languages: List<KeyboardLayout>
        get() = allLanguages.let { all -> all.filter { prefs.getBoolean(languageKey(it), true) }.ifEmpty { all } }

    /** Switches an added language on and to it. The keyboard reloads its keys and words, even if it only got a new version. */
    fun useAddedLanguage(language: KeyboardLayout) = prefs.edit {
        putBoolean(languageKey(language), true)
        if (prefs.getString(CURRENT_LANGUAGE, null) != language.id) putString(PREVIOUS_LANGUAGE, prefs.getString(CURRENT_LANGUAGE, null))
        putString(CURRENT_LANGUAGE, language.id)
        putLong(LANGUAGES_CHANGED, System.currentTimeMillis())
    }

    fun forgetLanguage(language: KeyboardLayout) = prefs.edit {
        remove(languageKey(language))
        putLong(LANGUAGES_CHANGED, System.currentTimeMillis())
    }

    companion object {
        const val FILE = "keyboard"

        const val THEME = "key_theme"
        private const val THEME_CHANGED = "key_theme_changed"
        const val BRIGHTNESS = "theme" // what it was called before there were themes
        const val BRIGHTNESS_SYSTEM = "system"
        const val BRIGHTNESS_LIGHT = "light"
        const val BRIGHTNESS_DARK = "dark"

        const val KEY_HEIGHT = "key_height"
        const val KEY_HEIGHT_SHORT = "42"
        const val KEY_HEIGHT_NORMAL = "48"
        const val KEY_HEIGHT_TALL = "56"

        const val VIBRATE = "vibrate"
        const val SOUND = "sound"
        const val SHUFFLE_KEYS = "shuffle_keys"
        const val HIDE_KEY_NAMES = "hide_key_names"
        const val PRIVATE_FIELDS = "private_fields"
        const val PRIVATE_FIELDS_PASSWORD = "password"
        const val PRIVATE_FIELDS_ALL = "all"
        private const val LANGUAGES_CHANGED = "languages_changed"
        const val STACK_ON_DOUBLE_SPACE = "stack_on_double_space"

        // The keyboard's own memory, not user settings
        const val CURRENT_LANGUAGE = "language"
        const val PREVIOUS_LANGUAGE = "previous_language"
        const val TOOLBAR_COLLAPSED = "toolbar_collapsed"
        val MEMORY = setOf(CURRENT_LANGUAGE, PREVIOUS_LANGUAGE, TOOLBAR_COLLAPSED)

        fun languageKey(language: KeyboardLayout) = "language_on_${language.id}"
    }
}
