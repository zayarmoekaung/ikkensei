package com.ikkensei.keyboard.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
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

    /** Ultra privacy: character keys in random places, and "*" in place of key names. Either or both can be on. */
    val shuffleKeys: Boolean get() = prefs.getBoolean(SHUFFLE_KEYS, false)
    val hideKeyNames: Boolean get() = prefs.getBoolean(HIDE_KEY_NAMES, false)

    /** Whether the two above work in every field, or only where a password is typed. */
    val privateEverywhere: Boolean get() = prefs.getString(PRIVATE_FIELDS, null) == PRIVATE_FIELDS_ALL

    /** Sound ids (see SoundLibrary) by [com.ikkensei.keyboard.layout.Key.soundId], for keys with their own sound. */
    val keySounds: Map<String, String>
        get() = prefs.all.entries
            .filter { it.key.startsWith(KEY_SOUND_PREFIX) }
            .associate { it.key.removePrefix(KEY_SOUND_PREFIX) to it.value.toString() }

    /** The sound of every other key, or null for Android's standard click. */
    val defaultKeySound: String? get() = prefs.getString(DEFAULT_KEY_SOUND, null)

    /** Id of the sound pack (see SoundPacks) for keys without their own sound, or null. */
    var soundPack: String?
        get() = prefs.getString(SOUND_PACK, null)
        set(id) = prefs.edit {
            putString(SOUND_PACK, id)
            if (id != null) putBoolean(SOUND, true)
        }

    /** Gives a key a sound, or the default one again if [soundId] is null. A null [key] sets the default. */
    fun setKeySound(key: String?, soundId: String?) = prefs.edit {
        putString(if (key == null) DEFAULT_KEY_SOUND else KEY_SOUND_PREFIX + key, soundId)
        if (soundId != null) putBoolean(SOUND, true) // choosing a sound means wanting to hear it
    }

    /** Resets every key that uses [soundId], or every key if it is null. */
    fun clearKeySounds(soundId: String? = null) = prefs.edit {
        keySounds.filterValues { soundId == null || it == soundId }.keys.forEach { remove(KEY_SOUND_PREFIX + it) }
        if (soundId == null || defaultKeySound == soundId) remove(DEFAULT_KEY_SOUND)
        if (soundId == null) remove(SOUND_PACK)
    }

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
        const val SHUFFLE_KEYS = "shuffle_keys"
        const val HIDE_KEY_NAMES = "hide_key_names"
        const val PRIVATE_FIELDS = "private_fields"
        const val PRIVATE_FIELDS_PASSWORD = "password"
        const val PRIVATE_FIELDS_ALL = "all"
        const val DEFAULT_KEY_SOUND = "default_key_sound"
        const val SOUND_PACK = "sound_pack"
        private const val KEY_SOUND_PREFIX = "key_sound:"
        const val STACK_ON_DOUBLE_SPACE = "stack_on_double_space"

        // The keyboard's own memory, not user settings
        const val CURRENT_LANGUAGE = "language"
        const val PREVIOUS_LANGUAGE = "previous_language"
        const val TOOLBAR_COLLAPSED = "toolbar_collapsed"
        val MEMORY = setOf(CURRENT_LANGUAGE, PREVIOUS_LANGUAGE, TOOLBAR_COLLAPSED)

        fun languageKey(language: KeyboardLayout) = "language_on_${language.id}"
    }
}
