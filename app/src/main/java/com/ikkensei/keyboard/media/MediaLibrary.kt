package com.ikkensei.keyboard.media

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.ikkensei.keyboard.sound.SoundPackArchive
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.zip.ZipFile

enum class MediaKind { STICKER, MEME }

/** @param name null for the user's own collection, which is always there and can't be removed */
class StickerPack(val folder: File, val name: String?, val images: List<File>)

/** The user's stickers and memes, kept in the app's private storage. Adding is slow: do it off the main thread. */
class MediaLibrary(private val context: Context) {
    private val root = File(context.filesDir, FOLDER)
    private val memesFolder = File(root, "memes")
    private val packsFolder = File(root, "packs")
    private val ownStickers = File(root, "stickers")

    /** Newest first */
    val memes: List<File> get() = images(memesFolder).reversed()

    /** The user's own stickers first, then imported packs by name. */
    val stickerPacks: List<StickerPack>
        get() = listOf(StickerPack(ownStickers, null, images(ownStickers).reversed())) +
            packsFolder.listFiles().orEmpty()
                .map { StickerPack(it, nameFile(it).takeIf(File::exists)?.readText().orEmpty(), images(it)) }
                .filter { it.images.isNotEmpty() }
                .sortedBy { it.name?.lowercase() }

    private fun images(folder: File) = folder.listFiles { file -> file.name != NAME_FILE }.orEmpty().sortedBy { it.name }

    private fun nameFile(pack: File) = File(pack, NAME_FILE)

    @Throws(IOException::class)
    fun add(uri: Uri, kind: MediaKind): File = inWorkFolder { work ->
        val source = File(work, "source")
        copy(uri, source, MAX_IMAGE_BYTES)
        val folder = if (kind == MediaKind.STICKER) ownStickers else memesFolder
        folder.mkdirs()
        val image = ImageImporter.convert(source, File(work, "image"), kind)
        // Time first, so sorting by name sorts by age
        moveInto(folder, image, "${number(System.currentTimeMillis(), 13)}-${UUID.randomUUID().toString().take(4)}")
    }

    /**
     * Adds a zip of images, or a .wastickers file, which is also a zip.
     * Images that can't be read are left out; it only fails if none can.
     */
    @Throws(IOException::class)
    fun importPack(uri: Uri): StickerPack = inWorkFolder { work ->
        val zipFile = File(work, "pack.zip")
        copy(uri, zipFile, MAX_PACK_BYTES)
        val ready = File(work, "ready").apply { mkdirs() }
        val name = ZipFile(zipFile).use { zip ->
            val entries = StickerZip.images(zip.entries().asSequence().map { it.name }.toList())
            entries.forEachIndexed { index, entry ->
                try {
                    val source = File(work, "source")
                    source.outputStream().use { out ->
                        zip.getInputStream(zip.getEntry(entry)).use {
                            SoundPackArchive.copyLimited(it, out, MAX_IMAGE_BYTES, "too big")
                        }
                    }
                    moveInto(ready, ImageImporter.convert(source, File(work, "image"), MediaKind.STICKER), number(index.toLong(), 3))
                } catch (_: IOException) {
                    // Leave this one out
                }
            }
            // WhatsApp packs carry their name in title.txt
            zip.getEntry("title.txt")?.let { entry ->
                val title = ByteArrayOutputStream()
                zip.getInputStream(entry).use { SoundPackArchive.copyLimited(it, title, MAX_TITLE_BYTES, "too big") }
                title.toString("UTF-8").trim()
            }
        }
        if (ready.list().isNullOrEmpty()) throw IOException("No images in this pack")
        nameFile(ready).writeText((name?.ifEmpty { null } ?: displayName(uri)).take(MAX_NAME_LENGTH))
        packsFolder.mkdirs()
        val folder = File(packsFolder, UUID.randomUUID().toString())
        if (!ready.renameTo(folder)) throw IOException("Can't save the pack")
        StickerPack(folder, nameFile(folder).readText(), images(folder))
    }

    fun remove(image: File) {
        image.delete()
    }

    fun remove(pack: StickerPack) {
        pack.folder.deleteRecursively()
    }

    private fun <T> inWorkFolder(block: (File) -> T): T {
        val work = File(context.cacheDir, "media-${UUID.randomUUID()}")
        work.mkdirs()
        try {
            return block(work)
        } catch (e: OutOfMemoryError) {
            throw IOException("The image is too big", e)
        } catch (e: IllegalArgumentException) { // a zip with broken file names
            throw IOException("Not a readable file", e)
        } finally {
            work.deleteRecursively()
        }
    }

    /** Not String.format, which would write Burmese digits on a phone set to Burmese. */
    private fun number(value: Long, digits: Int) = value.toString().padStart(digits, '0')

    private fun moveInto(folder: File, image: File, name: String): File {
        val target = File(folder, "$name.${image.extension}")
        if (!image.renameTo(target)) throw IOException("Can't save the image")
        return target
    }

    private fun copy(uri: Uri, to: File, limit: Long) {
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Can't open $uri")
        input.use { from -> to.outputStream().use { SoundPackArchive.copyLimited(from, it, limit, "too big") } }
    }

    private fun displayName(uri: Uri): String {
        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
        return name?.substringBeforeLast('.').orEmpty()
    }

    companion object {
        const val FOLDER = "media" // also in res/xml/shared_files.xml
        private const val NAME_FILE = "name.txt"
        private const val MAX_NAME_LENGTH = 40
        private const val MAX_TITLE_BYTES = 4096L
        private const val MAX_IMAGE_BYTES = 25L * 1024 * 1024
        private const val MAX_PACK_BYTES = 100L * 1024 * 1024
    }
}

object StickerZip {
    private const val MAX_IMAGES = 200
    private val extensions = setOf("webp", "png", "jpg", "jpeg", "gif")

    /** The stickers among the files of a zip, in order, without hidden files and WhatsApp's pack icon. */
    fun images(names: List<String>): List<String> = names
        .filter { name ->
            val file = name.substringAfterLast('/')
            file.substringAfterLast('.', "").lowercase() in extensions &&
                !file.startsWith(".") && !file.startsWith("tray", ignoreCase = true) && !name.startsWith("__MACOSX/")
        }
        // Pads numbers so that 2.webp comes before 10.webp
        .sortedBy { name -> name.lowercase().replace(Regex("\\d+")) { it.value.padStart(12, '0') } }
        .take(MAX_IMAGES)
}
