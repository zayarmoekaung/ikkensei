package com.ikkensei.keyboard.settings

import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.core.graphics.ColorUtils
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import com.google.android.material.snackbar.Snackbar
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.ime.KeyLook
import com.ikkensei.keyboard.ime.KeyboardStyle
import com.ikkensei.keyboard.ime.KeyboardView
import com.ikkensei.keyboard.ime.readableOn
import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyAction
import com.ikkensei.keyboard.layout.KeyboardLayout
import com.ikkensei.keyboard.layout.Layouts
import com.ikkensei.keyboard.pack.PackArchive
import com.ikkensei.keyboard.pack.PackException
import com.ikkensei.keyboard.sound.InstalledPack
import com.ikkensei.keyboard.sound.PackDemo
import com.ikkensei.keyboard.sound.SoundPacks
import com.ikkensei.keyboard.theme.KeyFont
import com.ikkensei.keyboard.theme.KeyShape
import com.ikkensei.keyboard.theme.Part
import com.ikkensei.keyboard.theme.Textures
import com.ikkensei.keyboard.theme.Theme
import com.ikkensei.keyboard.theme.ThemePictures
import com.ikkensei.keyboard.theme.themeName
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Changes one of the user's own themes. The keyboard at the top is for choosing what to change:
 * tapping keys picks them, and the chips below it pick whole groups. Every change is saved at once.
 */
class ThemeEditorPage : SoundPickingPage(R.layout.page_theme_editor) {
    private enum class Tab(@param:StringRes val title: Int) {
        COLOR(R.string.tab_color), SHAPE(R.string.tab_shape), TEXTURE(R.string.tab_texture), SIZE(R.string.tab_size), TEXT(R.string.tab_text),
        SOUND(R.string.tab_sound),
    }

    private val packs by lazy { SoundPacks(requireContext().applicationContext) }
    private val pictures by lazy { ThemePictures(requireContext().applicationContext) }
    private val id by lazy { requireArguments().getString(THEME)!! }
    private lateinit var theme: Theme
    private val history = ArrayDeque<Theme>()
    private var targets = listOf(Theme.ALL)
    private var tab = Tab.COLOR
    private var pageIndex = 0
    private var demo: PackDemo? = null

    private val pickPicture = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) addPicture(uri) }
    private val pickPack = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) importPack(uri) }

    private val pages: List<Pair<String, KeyboardLayout>> by lazy {
        val languages = settings.languages
        languages.map { it.name to it } +
            listOf("?123" to Layouts.symbols(languages.first()), "=\\<" to Layouts.symbols(languages.first(), more = true))
    }

    /** Every key by its name in the theme, with its place. */
    private val keys: Map<String, Pair<Key, String>> by lazy {
        pages.flatMap { it.second.spots.flatten() }.associateBy { it.first.themeName }
    }

    private val isBackground get() = targets == listOf(Theme.BACKGROUND)
    private val isGroup get() = targets.singleOrNull() in GROUPS

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        theme = themes.findOrDefault(id).theme
        savedInstanceState?.let {
            targets = it.getStringArrayList(TARGETS)!!
            tab = Tab.entries[it.getInt(TAB)]
            pageIndex = it.getInt(PAGE)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(TARGETS, ArrayList(targets))
        outState.putInt(TAB, tab.ordinal)
        outState.putInt(PAGE, pageIndex)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        pageIndex = pageIndex.coerceIn(pages.indices)
        val chips = view.findViewById<ChipGroup>(R.id.pages)
        pages.forEachIndexed { index, (name, _) ->
            chip(chips, name, index == pageIndex) {
                pageIndex = index
                showKeyboard()
            }
        }
        view.findViewById<View>(R.id.undo).setOnClickListener {
            history.removeLastOrNull()?.let {
                store(it)
                refresh()
            }
        }
        refresh()
    }

    // The keyboard on this page already shows every change, and small phones need the room
    override fun onStart() {
        super.onStart()
        requireActivity().findViewById<View>(R.id.try_field).isVisible = false
    }

    override fun onStop() {
        requireActivity().findViewById<View>(R.id.try_field).isVisible = true
        super.onStop()
    }

    private fun chip(group: ChipGroup, name: String, checked: Boolean, onPick: () -> Unit) {
        val chip = Chip(requireContext(), null, com.google.android.material.R.attr.chipStyle).apply {
            id = View.generateViewId()
            text = name
            isCheckable = true
            isCheckedIconVisible = false
            isSaveEnabled = false
            setOnClickListener { onPick() }
        }
        group.addView(chip)
        if (checked) group.check(chip.id)
    }

    // --- Changing the theme

    private fun store(changed: Theme) {
        theme = changed
        themes.save(changed, id)
        settings.useTheme(id)
    }

    private fun apply(changed: Theme) {
        if (changed == theme) return
        history += theme
        if (history.size > MAX_HISTORY) history.removeFirst()
        store(changed)
        showKeyboard()
    }

    private fun <T : Any> set(part: Part<T>, value: T?) = apply(theme.with(targets, part, value))

    /** What [part] is now, for the chosen keys or the first of them. */
    private fun <T : Any> current(part: Part<T>): T? = when (val target = targets.first()) {
        Theme.ALL, Theme.BACKGROUND -> theme[target][part]
        Theme.LETTERS, Theme.SPECIAL -> theme[target][part] ?: theme[Theme.ALL][part]
        else -> keys[target]?.let { (key, spot) -> theme.style(key, spot)[part] } ?: theme[target][part]
    }

    // --- The parts of the page

    override fun refresh() {
        if (view == null) return
        showKeyboard()
        showTargets()
        showPanel()
    }

    private fun style() = KeyboardStyle.from(requireContext(), settings, theme)

    private fun showKeyboard() {
        val view = view ?: return
        val keyboard = KeyboardView(
            requireContext(), style(), onKey = ::tap,
            isChosen = { it.themeName in targets },
            soundPack = theme.soundPack?.let(packs::find)?.pack,
        )
        keyboard.show(pages[pageIndex].second)
        view.findViewById<FrameLayout>(R.id.keyboard).apply {
            removeAllViews()
            addView(keyboard)
        }
        view.findViewById<View>(R.id.undo).isEnabled = history.isNotEmpty()
    }

    /** The first tap leaves a group for this key. More taps add keys, and a second tap on one takes it out. */
    private fun tap(key: Key) {
        val name = key.themeName
        targets = when {
            isGroup -> listOf(name)
            name in targets -> (targets - name).ifEmpty { listOf(Theme.ALL) }
            else -> targets + name
        }
        refresh()
    }

    private fun showTargets() {
        val group = requireView().findViewById<ChipGroup>(R.id.targets)
        group.removeAllViews()
        if (!isGroup) {
            chip(group, if (targets.size == 1) targets.first().let(::keyName) else getString(R.string.theme_keys, targets.size), true) {}
        }
        GROUPS.forEach { (target, name) ->
            chip(group, getString(name), targets == listOf(target)) {
                targets = listOf(target)
                refresh()
            }
        }
        val tabs = requireView().findViewById<ChipGroup>(R.id.tabs)
        val shown = if (isBackground) listOf(Tab.COLOR, Tab.TEXTURE) else Tab.entries
        if (tab !in shown) tab = Tab.COLOR
        tabs.removeAllViews()
        shown.forEach { value ->
            chip(tabs, getString(value.title), value == tab) {
                tab = value
                showPanel()
            }
        }
    }

    private fun keyName(name: String): String {
        val key = keys[name]?.first ?: return name
        return when (key.action) {
            KeyAction.SPACE -> getString(R.string.space_key)
            KeyAction.SHIFT -> getString(R.string.shift_key_name)
            KeyAction.BACKSPACE -> getString(R.string.backspace_key)
            KeyAction.ENTER -> getString(R.string.enter_key)
            KeyAction.LANGUAGE -> getString(R.string.language_key_name)
            KeyAction.EMOJI -> getString(R.string.emoji_key_name)
            else -> key.label
        }
    }

    private fun showPanel() {
        val panel = requireView().findViewById<LinearLayout>(R.id.panel)
        panel.removeAllViews()
        (panel.parent as ScrollView).scrollTo(0, 0)
        when (tab) {
            Tab.COLOR -> {
                colors(panel, if (isBackground) R.string.color_background else R.string.color_key, Part.COLOR)
                colors(panel, R.string.color_gradient, Part.COLOR2)
                if (!isBackground) {
                    colors(panel, R.string.color_text, Part.TEXT)
                    colors(panel, R.string.color_border, Part.BORDER)
                    colors(panel, R.string.color_glow, Part.GLOW)
                }
            }
            Tab.SHAPE -> {
                shapes(panel)
                slider(panel, R.string.theme_depth, Part.DEPTH, 0, 8, usual = 0)
                slider(panel, R.string.theme_border_width, Part.BORDER_WIDTH, 0, 6, usual = KeyboardStyle.DEFAULT_BORDER)
            }
            Tab.TEXTURE -> {
                textures(panel)
                val isPicture = current(Part.TEXTURE)?.let(pictures::file) != null
                val usual = if (isPicture) 100 else KeyLook.DEFAULT_STRENGTH
                slider(panel, R.string.theme_strength, Part.STRENGTH, 0, 100, usual = usual, step = 5)
            }
            Tab.SIZE -> {
                slider(panel, R.string.theme_width, Part.WIDTH, 50, 200, usual = 100, step = 5)
                slider(panel, R.string.theme_height, Part.HEIGHT, 60, 150, usual = 100, step = 5)
            }
            Tab.TEXT -> {
                fonts(panel)
                slider(panel, R.string.theme_text_size, Part.TEXT_SIZE, 50, 150, usual = 100, step = 5)
                colors(panel, R.string.color_text, Part.TEXT)
            }
            Tab.SOUND -> sounds(panel)
        }
        button(panel, getString(if (isBackground) R.string.theme_reset_background else R.string.theme_reset)) {
            apply(theme.without(targets))
            showPanel()
        }
    }

    private fun title(panel: LinearLayout, text: String) = TextView(requireContext()).also {
        it.text = text
        it.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelLarge)
        it.setTextColor(it.color(R.color.on_surface))
        it.setPadding(it.dp(16), it.dp(8), it.dp(16), it.dp(2))
        panel.addView(it)
    }

    private fun button(panel: LinearLayout, label: String, onClick: () -> Unit) =
        MaterialButton(requireContext(), null, androidx.appcompat.R.attr.borderlessButtonStyle).also {
            it.text = label
            it.setOnClickListener { onClick() }
            panel.addView(it, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = it.dp(4) })
        }

    private fun colors(panel: LinearLayout, @StringRes name: Int, part: Part<Int>) {
        title(panel, getString(name))
        val row = LinearLayout(requireContext()).apply { setPadding(dp(12), 0, dp(12), 0) }
        panel.addView(HorizontalScrollView(requireContext()).apply { isHorizontalScrollBarEnabled = false; addView(row) })
        fillColors(row, name, part)
    }

    private fun fillColors(row: LinearLayout, @StringRes name: Int, part: Part<Int>) {
        row.removeAllViews()
        val now = current(part)
        fun swatch(fill: Int?, mark: String, description: String, picked: Boolean, onClick: () -> Unit) {
            val cell = FrameLayout(requireContext())
            val swatch = TextView(requireContext()).apply {
                val shown = fill ?: color(R.color.surface_raised)
                gravity = Gravity.CENTER
                text = if (picked) "✓" else mark
                textSize = 17f
                setTextColor(readableOn(ColorUtils.compositeColors(shown, color(R.color.surface))))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(shown)
                    setStroke(dp(if (picked) 3 else 1), color(if (picked) R.color.primary else R.color.on_surface_variant))
                }
                contentDescription = description
                isSelected = picked
                setOnClickListener { onClick() }
            }
            cell.addView(swatch, FrameLayout.LayoutParams(cell.dp(40), cell.dp(40), Gravity.CENTER))
            row.addView(cell, cell.dp(50), cell.dp(50))
        }
        fun pick(color: Int?) {
            set(part, color)
            fillColors(row, name, part)
        }
        swatch(null, "A", getString(R.string.color_automatic), now == null) { pick(null) }
        swatch(null, "∅", getString(R.string.color_none), now == Part.NO_COLOR) { pick(Part.NO_COLOR) }
        swatch(null, "+", getString(R.string.color_custom), false) {
            ColorPicker.show(requireContext(), getString(name), now?.takeIf { it != Part.NO_COLOR } ?: PALETTE.first(), ::pick)
        }
        val own = listOfNotNull(now).filter { it != Part.NO_COLOR && it !in PALETTE }
        (own + PALETTE).forEach { color -> swatch(color, "", Part.writeColor(color), color == now) { pick(color) } }
    }

    private fun slider(panel: LinearLayout, @StringRes name: Int, part: Part<Int>, from: Int, to: Int, usual: Int, step: Int = 1) {
        fun label(value: Int) = getString(R.string.theme_slider, getString(name), value)
        val now = (current(part) ?: usual).coerceIn(from, to)
        val title = title(panel, label(now))
        val slider = Slider(requireContext()).apply {
            valueFrom = from.toFloat()
            valueTo = to.toFloat()
            stepSize = step.toFloat()
            value = (from + (now - from) / step * step).toFloat()
            isTickVisible = false
            contentDescription = getString(name)
            isSaveEnabled = false
            addOnChangeListener { _, value, _ -> title.text = label(value.toInt()) }
            addOnSliderTouchListener(
                object : Slider.OnSliderTouchListener {
                    override fun onStartTrackingTouch(slider: Slider) = Unit
                    override fun onStopTrackingTouch(slider: Slider) = set(part, slider.value.toInt())
                },
            )
        }
        panel.addView(slider, LinearLayout.LayoutParams(MATCH, WRAP).apply { marginStart = slider.dp(6); marginEnd = slider.dp(6) })
    }

    private fun grid(panel: LinearLayout, columns: Int): TileGrid {
        val rows = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, dp(11), 0) }
        panel.addView(rows, MATCH, WRAP)
        return TileGrid(rows, columns)
    }

    /** The chosen key as it looks now, to show what a shape or texture would do to it. */
    private fun sample(): KeyLook {
        if (isBackground) return KeyLook(style().colors.background, shape = KeyShape.ROUNDED)
        val (key, spot) = when (val target = targets.first()) {
            Theme.SPECIAL -> Key("", action = KeyAction.SHIFT) to ""
            in keys -> keys.getValue(target)
            else -> pages.first().second.spots[1][1]
        }
        return style().look(key, spot).copy(width = 100, height = 100)
    }

    private fun shapes(panel: LinearLayout) {
        val sample = sample()
        val names = resources.getStringArray(R.array.key_shapes)
        val grid = grid(panel, 4)
        val now = current(Part.SHAPE) ?: KeyShape.ROUNDED
        KeyShape.entries.forEachIndexed { i, shape ->
            val picture = KeyPreviewView(requireContext(), sample.copy(shape = shape), 38, 46)
            grid.add(PickerTile(requireContext(), picture, 56, names[i]), picked = shape == now) { set(Part.SHAPE, shape) }
        }
        grid.fillRow()
    }

    private fun textures(panel: LinearLayout) {
        val sample = sample().copy(shape = KeyShape.SOFT, picture = null, strength = 80, depth = 0)
        val names = resources.getStringArray(R.array.key_textures)
        val grid = grid(panel, 4)
        val now = current(Part.TEXTURE) ?: Part.NO_TEXTURE
        fun tile(texture: String, name: String, look: KeyLook) =
            grid.add(PickerTile(requireContext(), KeyPreviewView(requireContext(), look, 56, 46), 56, name), picked = texture == now) { set(Part.TEXTURE, texture) }
        tile(Part.NO_TEXTURE, getString(R.string.sound_pack_none), sample.copy(texture = null))
        Textures.NAMES.forEachIndexed { i, texture -> tile(texture, names[i], sample.copy(texture = texture)) }
        theme.all(Part.TEXTURE).forEach { texture ->
            pictures.load(texture)?.let { tile(texture, getString(R.string.texture_picture), sample.copy(texture = texture, picture = it, strength = 100)) }
        }
        grid.addAction(PickerTile(requireContext(), plus(), 56, getString(R.string.sound_add))) { pickPicture.launch(arrayOf("image/*")) }
        grid.fillRow()
    }

    private fun fonts(panel: LinearLayout) {
        val names = resources.getStringArray(R.array.key_fonts)
        val grid = grid(panel, 3)
        val now = current(Part.FONT) ?: KeyFont.NORMAL
        KeyFont.entries.forEachIndexed { i, font ->
            val picture = TextView(requireContext()).apply {
                text = getString(R.string.font_sample)
                typeface = KeyLook(0, font = font).typeface
                gravity = Gravity.CENTER
                textSize = 22f
                setTextColor(color(R.color.on_surface))
            }
            grid.add(PickerTile(requireContext(), picture, 52, names[i]), picked = font == now) { set(Part.FONT, font) }
        }
        grid.fillRow()
    }

    private fun addPicture(uri: Uri) {
        val context = requireContext().applicationContext
        lifecycleScope.launch {
            val picture = runCatching {
                withContext(Dispatchers.IO) {
                    val file = File(context.cacheDir, "picked-${UUID.randomUUID()}")
                    try {
                        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Can't open $uri")
                        input.use { from -> file.outputStream().use { PackArchive.copyLimited(from, it, PackArchive.MAX_ZIP_BYTES, "it is too big") } }
                        pictures.add(file)
                    } finally {
                        file.delete()
                    }
                }
            }
            val view = view ?: return@launch
            picture.onSuccess {
                // Without this, a key that had a faint pattern would show the picture just as faint
                apply(theme.with(targets, Part.STRENGTH, null).with(targets, Part.TEXTURE, it))
                refresh()
            }.onFailure { error ->
                if (error !is IOException && error !is SecurityException) throw error
                Snackbar.make(view, R.string.collection_add_failed, Snackbar.LENGTH_LONG).show()
            }
        }
    }

    // --- Sounds

    private fun sounds(panel: LinearLayout) {
        title(panel, getString(R.string.key_sounds_help)).setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
        val sound = current(Part.SOUND)?.let(library::find)?.name ?: getString(noSoundName(target()))
        button(panel, getString(R.string.sound_of, targetName(), sound)) { choose(target()) }
        val pack = theme.soundPack?.let(packs::find)?.pack?.name ?: getString(R.string.sound_pack_none)
        button(panel, getString(R.string.sound_pack_of, pack)) { choosePack() }
    }

    private fun targetName() =
        GROUPS[targets.first()]?.let(::getString) ?: if (targets.size == 1) keyName(targets.first()) else getString(R.string.theme_keys, targets.size)

    private fun target() = Target(targets.first(), targetName())

    override fun currentSound(target: Target) = current(Part.SOUND)

    override fun saveSound(target: Target, soundId: String?) {
        set(Part.SOUND, soundId)
        if (soundId != null) settings.useTheme(id, withSound = true) // choosing a sound means wanting to hear it
    }

    override fun sheetTitle(target: Target) = getString(R.string.sound_for_key, target.label)

    override fun noSoundName(target: Target) = if (target.id == Theme.ALL) R.string.sound_from_pack else R.string.sound_same_as_others

    /** The shared page removes sounds from saved themes, so what is open here has to follow. */
    override fun onSoundRemoved() {
        theme = themes.findOrDefault(id).theme
        history.clear()
    }

    private fun choosePack() {
        val current = theme.soundPack
        val context = requireContext()
        val sheet = PickerSheet(context, getString(R.string.sound_pack), getString(R.string.sound_pack_hint), columns = 2)
        sheet.add(
            PickerTile(context, PackArtView(context), PACK_ART_DP, getString(R.string.sound_pack_none), getString(R.string.sound_pack_none_detail)),
            picked = current == null,
        ) {
            stopPreview()
            usePack(null)
        }
        for (installed in packs.builtIn + packs.imported) {
            val pack = installed.pack
            val detail = pack.description ?: resources.getQuantityString(R.plurals.sound_pack_count, pack.sounds.size, pack.sounds.size)
            val tile = PickerTile(context, PackArtView(context).apply { show(installed) }, PACK_ART_DP, pack.name, detail)
            if (installed.folder != null) tile.onRemove(getString(R.string.sound_remove, pack.name)) { confirmRemovePack(installed) }
            sheet.add(tile, picked = installed.id == current) {
                usePack(installed)
                playDemo(installed)
            }
        }
        sheet.addAction(
            PickerTile(context, plus(), PACK_ART_DP, getString(R.string.sound_pack_import), getString(R.string.sound_pack_import_detail)),
        ) {
            sheet.dismiss()
            pickPack.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
        }
        open(sheet)
    }

    /** A pack is for the whole keyboard, so a sound that all keys share makes way for it. */
    private fun usePack(installed: InstalledPack?) {
        val quiet = if (installed == null) theme else theme.copy(styles = theme.styles + (Theme.ALL to theme[Theme.ALL].with(Part.SOUND, null)))
        apply(quiet.copy(soundPack = installed?.id, styles = quiet.styles.filterValues { !it.isEmpty }))
        if (installed != null) settings.useTheme(id, withSound = true)
        showPanel()
    }

    private fun playDemo(installed: InstalledPack) {
        stopPreview()
        demo = PackDemo(requireContext().applicationContext, installed, pages.first().second)
    }

    private fun importPack(uri: Uri) {
        val progress = Snackbar.make(requireView(), R.string.sound_pack_importing, Snackbar.LENGTH_INDEFINITE).apply { show() }
        lifecycleScope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { packs.import(uri) } }
            progress.dismiss()
            val view = view ?: return@launch
            result.onSuccess {
                usePack(it)
                playDemo(it)
                Snackbar.make(view, getString(R.string.sound_pack_imported, it.pack.name), Snackbar.LENGTH_LONG).show()
            }.onFailure { error ->
                when (error) {
                    is PackException -> MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.sound_pack_failed)
                        .setMessage(getString(R.string.sound_pack_failed_reason, error.message))
                        .setPositiveButton(R.string.done, null)
                        .show()
                    is IOException, is SecurityException -> Snackbar.make(view, R.string.sound_pack_failed, Snackbar.LENGTH_LONG).show()
                    else -> throw error
                }
            }
        }
    }

    private fun confirmRemovePack(installed: InstalledPack) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.sound_remove_question, installed.pack.name))
            .setMessage(R.string.sound_pack_remove_detail)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.remove) { _, _ ->
                themes.forgetSoundPack(installed.id)
                packs.remove(installed)
                onSoundRemoved()
                settings.useTheme(id)
                refresh()
                choosePack()
            }
            .show()
    }

    override fun stopPreview() {
        super.stopPreview()
        demo?.close()
        demo = null
    }

    companion object {
        private const val THEME = "theme"
        private const val TARGETS = "targets"
        private const val TAB = "tab"
        private const val PAGE = "page"
        private const val MAX_HISTORY = 100
        private const val PACK_ART_DP = 92
        private const val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
        private const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

        private val GROUPS = linkedMapOf(
            Theme.ALL to R.string.theme_all_keys,
            Theme.LETTERS to R.string.theme_letters,
            Theme.SPECIAL to R.string.theme_special,
            Theme.BACKGROUND to R.string.theme_background,
        )

        private val PALETTE = listOf(
            0xFFFFFFFF, 0xFFCFD3DC, 0xFF7A7F8C, 0xFF2B2D33, 0xFF000000, 0xFFE5484D, 0xFFF2762E, 0xFFF5C518, 0xFF9BCB3C, 0xFF3DA35D, 0xFF17A2A2,
            0xFF4FC3F7, 0xFF3E7BFA, 0xFF5B6EE1, 0xFF8E5BD9, 0xFFE667A5, 0xFFFFC9DA, 0xFFF8F1DF, 0xFF8A5A36, 0xFF2DE2E6, 0xFFFF5FD2,
        ).map { it.toInt() }

        fun create(id: String) = ThemeEditorPage().apply { arguments = bundleOf(THEME to id) }
    }
}
