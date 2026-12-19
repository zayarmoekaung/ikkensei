package com.ikkensei.keyboard.settings

import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.ime.KeyboardStyle
import com.ikkensei.keyboard.pack.PackException
import com.ikkensei.keyboard.theme.InstalledTheme
import com.ikkensei.keyboard.theme.Part
import com.ikkensei.keyboard.theme.Theme
import com.ikkensei.keyboard.theme.Themes
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Every theme as a small keyboard. Tapping one uses it, and the buttons above change, save and remove it. */
class ThemesPage : Fragment(R.layout.page_themes) {
    private val settings by lazy { KeyboardSettings(requireContext()) }
    private val themes by lazy { Themes(requireContext().applicationContext) }
    private val current get() = themes.findOrDefault(settings.themeId)

    private val pickFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) import(uri) }
    private val saveFile = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri -> if (uri != null) export(uri) }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.findViewById<View>(R.id.customize).setOnClickListener { customize(current) }
        view.findViewById<View>(R.id.rename).setOnClickListener { rename(current) }
        view.findViewById<View>(R.id.export).setOnClickListener { saveFile.launch(fileName(current.theme)) }
        view.findViewById<View>(R.id.remove).setOnClickListener { confirmRemove(current) }
        refresh()
    }

    private fun refresh() {
        val view = view ?: return
        val context = requireContext()
        val current = current
        val layout = settings.languages.first()
        view.findViewById<TextView>(R.id.theme_name).text = current.theme.name
        view.findViewById<View>(R.id.rename).isVisible = current.isOwn
        view.findViewById<View>(R.id.remove).isVisible = current.isOwn

        val rows = view.findViewById<LinearLayout>(R.id.grid)
        rows.removeAllViews()
        val grid = TileGrid(rows, columns = 2)
        for (installed in themes.builtIn + themes.own) {
            val preview = ThemePreviewView(context, KeyboardStyle.from(context, settings, installed.theme), layout)
            val detail = installed.theme.description ?: getString(R.string.theme_own)
            grid.add(PickerTile(context, preview, PREVIEW_DP, installed.theme.name, detail), picked = installed.id == current.id) { use(installed) }
        }
        grid.addAction(PickerTile(context, icon(R.drawable.ic_add), PREVIEW_DP, getString(R.string.theme_make), getString(R.string.theme_make_detail))) {
            edit(themes.save(Theme(getString(R.string.theme_new_name))))
        }
        grid.addAction(PickerTile(context, icon(R.drawable.ic_import), PREVIEW_DP, getString(R.string.theme_import), getString(R.string.sound_pack_import_detail))) {
            pickFile.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
        }
        grid.fillRow()
    }

    private fun icon(image: Int) = ImageView(requireContext()).apply {
        setImageResource(image)
        scaleType = ImageView.ScaleType.CENTER
        imageTintList = ColorStateList.valueOf(color(R.color.primary))
    }

    private fun use(installed: InstalledTheme) {
        val hasSound = installed.theme.soundPack != null || installed.theme.all(Part.SOUND).isNotEmpty()
        settings.useTheme(installed.id, withSound = hasSound)
        refresh()
    }

    /** Built-in themes stay as they are: changing one makes a copy. */
    private fun customize(installed: InstalledTheme) {
        if (installed.isOwn) return edit(installed)
        val name = getString(R.string.theme_copy_name, installed.theme.name).take(Theme.MAX_NAME_LENGTH)
        edit(themes.save(installed.theme.copy(name = name, description = null)))
    }

    private fun edit(installed: InstalledTheme) {
        settings.useTheme(installed.id)
        (requireActivity() as SettingsActivity).openPage(ThemeEditorPage.create(installed.id), R.string.theme_editor)
    }

    private fun rename(installed: InstalledTheme) {
        val context = requireContext()
        val field = EditText(context).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            filters = arrayOf(InputFilter.LengthFilter(Theme.MAX_NAME_LENGTH))
            append(installed.theme.name)
        }
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.theme_rename)
            .setView(FrameLayout(context).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(field) })
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                val name = field.text.toString().trim()
                if (name.isNotEmpty()) themes.save(installed.theme.copy(name = name), installed.id)
                refresh()
            }
            .show()
        field.requestFocus()
    }

    private fun confirmRemove(installed: InstalledTheme) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.sound_remove_question, installed.theme.name))
            .setMessage(R.string.theme_remove_detail)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.remove) { _, _ ->
                settings.useTheme(Themes.DEFAULT)
                themes.remove(installed)
                refresh()
            }
            .show()
    }

    private fun fileName(theme: Theme) = theme.name.map { if (it in "\\/:*?\"<>|") '-' else it }.joinToString("") + ".zip"

    private fun export(uri: Uri) = working(R.string.theme_exporting, R.string.theme_export_failed, {
        val to = requireContext().contentResolver.openOutputStream(uri) ?: throw IOException("Can't open $uri")
        themes.export(current.theme, to)
    }) { view, _ -> Snackbar.make(view, R.string.theme_exported, Snackbar.LENGTH_LONG).show() }

    private fun import(uri: Uri) = working(R.string.theme_importing, R.string.theme_import_failed, { themes.import(uri) }) { view, installed ->
        use(installed)
        Snackbar.make(view, getString(R.string.sound_pack_imported, installed.theme.name), Snackbar.LENGTH_LONG).show()
    }

    /** Does slow [work] in the background, and says what went wrong if it fails. */
    private fun <T> working(message: Int, failed: Int, work: () -> T, done: (View, T) -> Unit) {
        val progress = Snackbar.make(requireView(), message, Snackbar.LENGTH_INDEFINITE).apply { show() }
        lifecycleScope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { work() } }
            progress.dismiss()
            val view = view ?: return@launch
            result.onSuccess { done(view, it) }.onFailure { error ->
                when (error) {
                    is PackException -> MaterialAlertDialogBuilder(requireContext())
                        .setTitle(failed)
                        .setMessage(getString(R.string.sound_pack_failed_reason, error.message))
                        .setPositiveButton(R.string.done, null)
                        .show()
                    is IOException, is SecurityException -> Snackbar.make(view, failed, Snackbar.LENGTH_LONG).show()
                    else -> throw error
                }
            }
        }
    }

    private companion object {
        const val PREVIEW_DP = 104
    }
}
