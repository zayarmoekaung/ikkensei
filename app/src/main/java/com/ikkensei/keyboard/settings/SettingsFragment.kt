package com.ikkensei.keyboard.settings

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.annotation.StringRes
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroup
import androidx.preference.SwitchPreferenceCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.launchpad.LaunchPad
import com.ikkensei.keyboard.layout.Layouts
import com.ikkensei.keyboard.media.MediaLibrary
import com.ikkensei.keyboard.media.RecentEmoji
import com.ikkensei.keyboard.sound.SoundPacks

/** Base for settings pages: stores into [KeyboardSettings.FILE] and has helpers to add rows in one line. */
abstract class SettingsPage : PreferenceFragmentCompat() {
    protected val settings by lazy { KeyboardSettings(requireContext()) }

    protected abstract fun PreferenceGroup.rows()

    final override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceManager.sharedPreferencesName = KeyboardSettings.FILE
        val screen = preferenceManager.createPreferenceScreen(preferenceManager.context)
        preferenceScreen = screen
        screen.rows()
    }

    protected fun PreferenceGroup.category(@StringRes title: Int, rows: PreferenceGroup.() -> Unit) =
        PreferenceCategory(context).also {
            it.setTitle(title)
            add(it)
            it.rows()
        }

    protected fun PreferenceGroup.row(@StringRes title: Int, summary: String? = null, onClick: (() -> Unit)? = null) =
        Preference(context).also {
            it.setTitle(title)
            it.summary = summary
            it.isSelectable = onClick != null
            it.setOnPreferenceClickListener { onClick?.invoke(); true }
            add(it)
        }

    protected fun PreferenceGroup.switch(key: String, title: String, default: Boolean, summary: String? = null) =
        SwitchPreferenceCompat(context).also {
            it.key = key
            it.title = title
            it.summary = summary
            it.setDefaultValue(default)
            add(it)
        }

    protected fun PreferenceGroup.choice(key: String, @StringRes title: Int, default: String, options: Map<String, Int>) =
        ListPreference(context).also {
            it.key = key
            it.setTitle(title)
            it.setDialogTitle(title)
            it.entryValues = options.keys.toTypedArray()
            it.entries = options.values.map(::getString).toTypedArray()
            it.setDefaultValue(default)
            it.summaryProvider = ListPreference.SimpleSummaryProvider.getInstance()
            add(it)
        }

    private fun PreferenceGroup.add(preference: Preference) {
        preference.isIconSpaceReserved = false
        addPreference(preference)
    }
}

/** The main settings page. A later feature gets its own category, or its own page like [LanguagesPage]. */
class SettingsFragment : SettingsPage() {
    private lateinit var setup: PreferenceCategory
    private lateinit var enable: Preference
    private lateinit var select: Preference
    private lateinit var languages: Preference
    private lateinit var privateFields: Preference
    private lateinit var sound: SwitchPreferenceCompat
    private lateinit var keySounds: Preference
    private lateinit var collection: Preference
    private lateinit var launchPad: Preference
    private lateinit var physicalKeyboard: Preference

    override fun PreferenceGroup.rows() {
        setup = category(R.string.category_setup) {
            enable = row(R.string.setup_enable) { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
            select = row(R.string.setup_select) { inputMethods().showInputMethodPicker() }
        }
        category(R.string.category_languages) {
            languages = row(R.string.languages) {
                (requireActivity() as SettingsActivity).openPage(LanguagesPage(), R.string.languages)
            }
        }
        category(R.string.ultra_privacy) {
            val shuffle = switch(
                KeyboardSettings.SHUFFLE_KEYS, getString(R.string.shuffle_mode),
                default = false, summary = getString(R.string.shuffle_mode_summary),
            )
            val hide = switch(
                KeyboardSettings.HIDE_KEY_NAMES, getString(R.string.password_mode),
                default = false, summary = getString(R.string.password_mode_summary),
            )
            privateFields = choice(
                KeyboardSettings.PRIVATE_FIELDS, R.string.private_fields, KeyboardSettings.PRIVATE_FIELDS_PASSWORD,
                linkedMapOf(
                    KeyboardSettings.PRIVATE_FIELDS_PASSWORD to R.string.private_fields_password,
                    KeyboardSettings.PRIVATE_FIELDS_ALL to R.string.private_fields_all,
                ),
            )
            shuffle.setOnPreferenceChangeListener { _, on -> privateFields.isEnabled = on == true || hide.isChecked; true }
            hide.setOnPreferenceChangeListener { _, on -> privateFields.isEnabled = on == true || shuffle.isChecked; true }
        }
        category(R.string.category_look) {
            choice(
                KeyboardSettings.THEME, R.string.theme, KeyboardSettings.THEME_SYSTEM,
                linkedMapOf(
                    KeyboardSettings.THEME_SYSTEM to R.string.theme_system,
                    KeyboardSettings.THEME_LIGHT to R.string.theme_light,
                    KeyboardSettings.THEME_DARK to R.string.theme_dark,
                ),
            )
            choice(
                KeyboardSettings.KEY_HEIGHT, R.string.key_height, KeyboardSettings.KEY_HEIGHT_NORMAL,
                linkedMapOf(
                    KeyboardSettings.KEY_HEIGHT_SHORT to R.string.key_height_short,
                    KeyboardSettings.KEY_HEIGHT_NORMAL to R.string.key_height_normal,
                    KeyboardSettings.KEY_HEIGHT_TALL to R.string.key_height_tall,
                ),
            )
            switch(KeyboardSettings.VIBRATE, getString(R.string.vibrate), default = true)
            sound = switch(KeyboardSettings.SOUND, getString(R.string.sound), default = false)
            keySounds = row(R.string.key_sounds) {
                (requireActivity() as SettingsActivity).openPage(KeySoundsPage(), R.string.key_sounds)
            }
        }
        category(R.string.launch_pad) {
            launchPad = row(R.string.launch_pad_buttons) {
                (requireActivity() as SettingsActivity).openPage(LaunchPadPage(), R.string.launch_pad)
            }
        }
        category(R.string.category_media) {
            collection = row(R.string.collection) {
                (requireActivity() as SettingsActivity).openPage(CollectionPage(), R.string.collection)
            }
            row(R.string.emoji_clear_recent, getString(R.string.emoji_clear_recent_summary)) {
                RecentEmoji(context).clear()
                Snackbar.make(requireView(), R.string.emoji_cleared, Snackbar.LENGTH_SHORT).show()
            }
        }
        category(R.string.category_burmese) {
            switch(
                KeyboardSettings.STACK_ON_DOUBLE_SPACE, getString(R.string.stacking),
                default = true, summary = getString(R.string.stacking_summary),
            )
        }
        category(R.string.category_about) {
            physicalKeyboard = row(R.string.physical_keyboard, getString(R.string.physical_keyboard_summary)) {
                startActivity(Intent(Settings.ACTION_HARD_KEYBOARD_SETTINGS))
            }
            row(R.string.privacy, getString(R.string.privacy_summary))
            row(R.string.credits, getString(R.string.credits_summary)) {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.credits)
                    .setMessage(context.assets.open("credits.txt").bufferedReader().use { it.readText() })
                    .setPositiveButton(R.string.close, null)
                    .show()
            }
            row(R.string.version, context.packageManager.getPackageInfo(context.packageName, 0).versionName)
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    /** Updates the rows that depend on the phone's state or on other pages. */
    fun refresh() {
        val context = context ?: return
        val enabled = inputMethods().enabledInputMethodList.any { it.packageName == context.packageName }
        val selected = Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.startsWith("${context.packageName}/") == true
        setup.isVisible = !(enabled && selected)
        enable.setSummary(if (enabled) R.string.setup_done else R.string.setup_enable_summary)
        select.setSummary(if (selected) R.string.setup_done else R.string.setup_select_summary)
        select.isEnabled = enabled
        languages.summary = settings.languages.joinToString { it.name }
        privateFields.isEnabled = settings.shuffleKeys || settings.hideKeyNames
        sound.isChecked = settings.sound // choosing a key sound turns it on
        val mapped = settings.keySounds.size
        keySounds.summary = listOfNotNull(
            settings.soundPack?.let(SoundPacks(context)::find)?.pack?.name,
            if (mapped > 0) resources.getQuantityString(R.plurals.key_sounds_count, mapped, mapped) else null,
        ).joinToString().ifEmpty { getString(R.string.key_sounds_none) }
        val pad = LaunchPad(context)
        launchPad.summary = getString(R.string.launch_pad_summary, (0 until LaunchPad.SLOTS).count { pad.item(it) != null }, LaunchPad.SLOTS)
        val library = MediaLibrary(context)
        val stickers = library.stickerPacks.sumOf { it.images.size }
        val memes = library.memes.size
        collection.summary = listOfNotNull(
            if (stickers > 0) resources.getQuantityString(R.plurals.sticker_count, stickers, stickers) else null,
            if (memes > 0) resources.getQuantityString(R.plurals.meme_count, memes, memes) else null,
        ).joinToString().ifEmpty { getString(R.string.collection_none) }
        physicalKeyboard.isVisible = resources.configuration.keyboard != Configuration.KEYBOARD_NOKEYS
    }

    private fun inputMethods() =
        requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
}

/** Which languages the 🌐 key offers. Anything added to [Layouts.all] shows up here by itself. */
class LanguagesPage : SettingsPage() {
    override fun PreferenceGroup.rows() = Layouts.all.forEach { language ->
        val key = KeyboardSettings.languageKey(language)
        switch(key, language.name, default = true).setOnPreferenceChangeListener { _, on ->
            val isLast = on == false && settings.languages.singleOrNull() == language
            if (isLast) Snackbar.make(requireView(), R.string.languages_keep_one, Snackbar.LENGTH_SHORT).show()
            !isLast
        }
    }
}
