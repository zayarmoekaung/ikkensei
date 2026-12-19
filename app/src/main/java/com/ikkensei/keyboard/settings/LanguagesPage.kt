package com.ikkensei.keyboard.settings

import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.language.InstalledLanguage
import com.ikkensei.keyboard.language.LanguagePacks
import com.ikkensei.keyboard.layout.KeyboardLayout
import com.ikkensei.keyboard.layout.Layouts
import com.ikkensei.keyboard.pack.PackException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Which languages the 🌐 key offers, and where the user adds and removes language packs. */
class LanguagesPage : SettingsPage() {
    private val packs by lazy { LanguagePacks(requireContext().applicationContext) }

    private val pickPack = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) add(uri)
    }

    override fun PreferenceGroup.rows() {
        category(R.string.languages_built_in) { Layouts.all.forEach { language(it) } }
        val added = packs.installed
        category(R.string.languages_added) {
            added.forEach { language(it.layout, it.pack.description) }
            row(R.string.language_add, getString(R.string.language_add_summary)) {
                pickPack.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
            }
            if (added.isNotEmpty()) row(R.string.language_remove) { chooseRemoval(added) }
        }
    }

    private fun PreferenceGroup.language(language: KeyboardLayout, description: String? = null) {
        val key = KeyboardSettings.languageKey(language)
        switch(key, language.name, default = true, summary = description).setOnPreferenceChangeListener { _, on ->
            val isLast = on == false && settings.languages.singleOrNull()?.id == language.id
            if (isLast) Snackbar.make(requireView(), R.string.languages_keep_one, Snackbar.LENGTH_SHORT).show()
            !isLast
        }
    }

    private fun add(uri: Uri) {
        val progress = Snackbar.make(requireView(), R.string.language_adding, Snackbar.LENGTH_INDEFINITE).apply { show() }
        lifecycleScope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { packs.import(uri) } }
            progress.dismiss()
            result.onSuccess { settings.useAddedLanguage(it.layout) }
            val view = view ?: return@launch
            result.onSuccess {
                rebuild()
                Snackbar.make(view, getString(R.string.language_added, it.pack.name), Snackbar.LENGTH_LONG).show()
            }.onFailure { error ->
                when (error) {
                    is PackException -> MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.language_add_failed)
                        .setMessage(getString(R.string.sound_pack_failed_reason, error.message))
                        .setPositiveButton(R.string.done, null)
                        .show()
                    is IOException, is SecurityException ->
                        Snackbar.make(view, R.string.language_add_failed, Snackbar.LENGTH_LONG).show()
                    else -> throw error
                }
            }
        }
    }

    private fun chooseRemoval(added: List<InstalledLanguage>) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.language_remove)
            .setItems(added.map { it.pack.name }.toTypedArray()) { _, i -> confirmRemoval(added[i]) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun confirmRemoval(language: InstalledLanguage) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.sound_remove_question, language.pack.name))
            .setMessage(R.string.language_remove_detail)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.remove) { _, _ ->
                packs.remove(language)
                settings.forgetLanguage(language.layout)
                rebuild()
            }
            .show()
    }
}
