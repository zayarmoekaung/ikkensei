package com.ikkensei.keyboard.language

import android.content.Context
import android.net.Uri
import com.ikkensei.keyboard.engine.InputEngine
import com.ikkensei.keyboard.layout.KeyboardLayout
import com.ikkensei.keyboard.pack.PackArchive
import com.ikkensei.keyboard.pack.PackException
import java.io.File
import java.io.IOException
import java.util.UUID
import org.json.JSONObject

/** A language the user added, kept in [folder]. */
class InstalledLanguage(val id: String, val pack: LanguagePack, val folder: File) {
    val layout: KeyboardLayout = pack.layout(id)
}

/** The languages the user added, which live in the app's private storage. */
class LanguagePacks(private val context: Context) {
    private val root = File(context.filesDir, "language_packs")

    val installed: List<InstalledLanguage>
        get() = root.list().orEmpty().filter { it.startsWith(PREFIX) }.mapNotNull(::find).sortedBy { it.pack.name.lowercase() }

    private fun find(id: String): InstalledLanguage? = try {
        val folder = File(root, id)
        InstalledLanguage(id, LanguagePack.parse(File(folder, PackArchive.MANIFEST).readText()), folder)
    } catch (_: IOException) {
        null // removed, or just being replaced
    }

    /** The engine of an added language, or null if there is none with this [id]. Starts loading its words. */
    fun engine(id: String): InputEngine? {
        if (!id.startsWith(PREFIX)) return null
        val language = find(id) ?: return null
        val words = if (language.pack.wordsFile == null) null else words(language)
        return PackEngine(id, language.pack, words)
    }

    /**
     * Adds the language in a zip. One with the same name is replaced, so that a new version keeps its settings.
     * Slow: call it off the main thread. Nothing changes if any part of the pack is unusable.
     */
    @Throws(IOException::class)
    fun import(uri: Uri): InstalledLanguage {
        val work = File(context.cacheDir, "language-${UUID.randomUUID()}")
        val ready = File(work, "ready")
        ready.mkdirs()
        try {
            val zip = File(work, "pack.zip")
            val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Can't open $uri")
            input.use { from ->
                zip.outputStream().use { PackArchive.copyLimited(from, it, PackArchive.MAX_ZIP_BYTES, "it is too big") }
            }
            val pack = unpack(zip, ready)
            val id = installed.find { it.pack.name == pack.name }?.id ?: (PREFIX + UUID.randomUUID())
            val folder = File(root, id)
            root.mkdirs()
            folder.deleteRecursively()
            forgetWords(id)
            if (!ready.renameTo(folder)) throw IOException("Can't save the language")
            return find(id) ?: throw IOException("Can't read the saved language")
        } finally {
            work.deleteRecursively()
        }
    }

    fun remove(language: InstalledLanguage) {
        language.folder.deleteRecursively()
        forgetWords(language.id)
    }

    companion object {
        private const val PREFIX = "added-"
        private const val WORDS = "words.txt"

        /** Checks the pack in [zip] and writes what the keyboard needs of it to [folder]. */
        fun unpack(zip: File, folder: File): LanguagePack = PackArchive(zip).use { archive ->
            val manifest = archive.readManifest()
            val pack = LanguagePack.parse(manifest)
            val json = JSONObject(manifest)
            pack.wordsFile?.let { name ->
                val list = File(folder, "list")
                archive.copyFile(name, list)
                // Our own file name, so nothing the zip says ends up in a path
                File(folder, WORDS).writeText(PackWords.compile(list.readText()))
                list.delete()
                json.put("words", WORDS)
            }
            File(folder, PackArchive.MANIFEST).writeText(json.toString())
            pack
        }

        /** The words of the language used last. Others are let go of, because a list can be long. */
        private var loaded: Pair<String, Lazy<PackWords>>? = null

        @Synchronized
        private fun words(language: InstalledLanguage): Lazy<PackWords> {
            loaded?.let { (id, words) -> if (id == language.id) return words }
            val words = lazy {
                try {
                    PackWords(File(language.folder, WORDS).readText())
                } catch (_: IOException) {
                    PackWords("") // removed just now
                }
            }
            loaded = language.id to words
            Thread { words.value }.start()
            return words
        }

        @Synchronized
        private fun forgetWords(id: String) {
            if (loaded?.first == id) loaded = null
        }
    }
}
