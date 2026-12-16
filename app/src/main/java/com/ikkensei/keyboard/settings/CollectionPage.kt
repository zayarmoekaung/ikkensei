package com.ikkensei.keyboard.settings

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.media.GridItem
import com.ikkensei.keyboard.media.MediaGrid
import com.ikkensei.keyboard.media.MediaKind
import com.ikkensei.keyboard.media.MediaLibrary
import com.ikkensei.keyboard.media.StickerPack
import com.ikkensei.keyboard.media.Thumbnails
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where the user adds and removes the stickers and memes that the keyboard offers. */
class CollectionPage : Fragment(R.layout.page_collection) {
    private val library by lazy { MediaLibrary(requireContext().applicationContext) }
    private var kind = MediaKind.STICKER
    private lateinit var grid: MediaGrid

    // One picker for each kind, because Android may close the app while its picker is open
    private val pickStickers = picker(MediaKind.STICKER)
    private val pickMemes = picker(MediaKind.MEME)

    private val pickPack = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importPack(uri)
    }

    private fun picker(kind: MediaKind) =
        registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_AT_ONCE)) { uris ->
            if (uris.isNotEmpty()) addImages(uris, kind)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val name = savedInstanceState?.getString(KIND) ?: arguments?.getString(KIND)
        kind = MediaKind.entries.find { it.name == name } ?: MediaKind.STICKER
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KIND, kind.name)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        grid = MediaGrid(
            requireContext(),
            textColor = view.color(R.color.on_surface),
            mutedColor = view.color(R.color.on_surface_variant),
            tileColor = view.color(R.color.surface_raised),
            pressedColor = view.color(R.color.primary) and 0x33FFFFFF,
            cellDp = 92,
            onTap = { _, item -> if (item is GridItem.Picture) showImage(item.file) },
        )
        grid.clipToPadding = false
        grid.setPadding(view.dp(10), 0, view.dp(10), view.dp(12))
        view.findViewById<FrameLayout>(R.id.images).addView(grid)

        view.findViewById<ChipGroup>(R.id.kinds).apply {
            isSaveEnabled = false
            check(if (kind == MediaKind.STICKER) R.id.kind_stickers else R.id.kind_memes)
            setOnCheckedStateChangeListener { _, ids ->
                kind = if (R.id.kind_memes in ids) MediaKind.MEME else MediaKind.STICKER
                refresh()
            }
        }
        view.findViewById<View>(R.id.add_images).setOnClickListener {
            val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            (if (kind == MediaKind.STICKER) pickStickers else pickMemes).launch(request)
        }
        // Phones don't know the .wastickers type, so every file can be picked and is checked afterwards
        view.findViewById<View>(R.id.import_pack).setOnClickListener { pickPack.launch(arrayOf("*/*")) }
        refresh()
    }

    private fun refresh() {
        val view = view ?: return
        val stickers = kind == MediaKind.STICKER
        view.findViewById<TextView>(R.id.help).setText(if (stickers) R.string.stickers_help else R.string.memes_help)
        view.findViewById<MaterialButton>(R.id.import_pack).isVisible = stickers
        grid.show(if (stickers) stickerItems() else memeItems())
    }

    private fun stickerItems(): List<GridItem> {
        val packs = library.stickerPacks.filter { it.images.isNotEmpty() }
        if (packs.isEmpty()) return listOf(GridItem.Message(getString(R.string.collection_stickers_empty)))
        return packs.flatMap { pack ->
            val name = pack.name ?: getString(R.string.stickers_own)
            listOf(GridItem.Header(name, onRemove = if (pack.name == null) null else ({ confirmRemove(pack) }))) +
                pictures(pack.images, "$name, ${getString(R.string.sticker)}")
        }
    }

    private fun memeItems() = pictures(library.memes, getString(R.string.meme))
        .ifEmpty { listOf(GridItem.Message(getString(R.string.collection_memes_empty))) }

    private fun pictures(files: List<File>, name: String) =
        files.mapIndexed { index, file -> GridItem.Picture(file, "$name ${index + 1}") }

    private fun addImages(uris: List<Uri>, kind: MediaKind) = withProgress(R.string.collection_adding) {
        // Newest comes first, so adding in reverse keeps the order they were picked in
        val failed = withContext(Dispatchers.IO) { uris.reversed().count { attempt { library.add(it, kind) } == null } }
        val added = uris.size - failed
        when {
            failed == 0 -> resources.getQuantityString(R.plurals.collection_added, added, added)
            added == 0 -> getString(R.string.collection_add_failed)
            else -> getString(R.string.collection_added_some, added, uris.size)
        }
    }

    private fun importPack(uri: Uri) = withProgress(R.string.collection_importing) {
        val pack = withContext(Dispatchers.IO) { attempt { library.importPack(uri) } }
        if (pack == null) {
            getString(R.string.collection_import_failed)
        } else {
            resources.getQuantityString(R.plurals.collection_imported, pack.images.size, pack.images.size, pack.name)
        }
    }

    private fun <T : Any> attempt(block: () -> T): T? = try {
        block()
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) { // the app that owns the file took back access
        null
    }

    /** Shows [message] while [work] runs, then the message it returns. */
    private fun withProgress(message: Int, work: suspend () -> String) {
        val progress = Snackbar.make(requireView(), message, Snackbar.LENGTH_INDEFINITE).apply { show() }
        lifecycleScope.launch {
            val result = work()
            progress.dismiss()
            refresh()
            view?.let { Snackbar.make(it, result, Snackbar.LENGTH_LONG).show() }
        }
    }

    private fun showImage(image: File) {
        val picture = ImageView(requireContext()).apply {
            adjustViewBounds = true
            maxHeight = dp(280)
            setPadding(dp(24), dp(8), dp(24), 0)
        }
        Thumbnails.show(image, picture)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (kind == MediaKind.STICKER) R.string.sticker_remove_question else R.string.meme_remove_question)
            .setMessage(R.string.collection_remove_detail)
            .setView(picture)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.remove) { _, _ ->
                library.remove(image)
                refresh()
            }
            .show()
    }

    private fun confirmRemove(pack: StickerPack) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.sound_remove_question, pack.name))
            .setMessage(R.string.collection_remove_detail)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.remove) { _, _ ->
                library.remove(pack)
                refresh()
            }
            .show()
    }

    companion object {
        private const val KIND = "kind"
        private const val MAX_AT_ONCE = 50

        fun create(kind: String?) = CollectionPage().apply { arguments = bundleOf(KIND to kind) }
    }
}
