package com.ikkensei.keyboard.pack

import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipFile

/** Says in plain words what is wrong with a pack, for the person who made or picked it. */
class PackException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * Reads a pack from a zip that could come from anywhere. Names inside the zip are only ever looked
 * up, never used as a place to write to, and every read is limited, so a bad zip can't fill the phone.
 */
class PackArchive private constructor(private val file: File, inside: String?) : Closeable {
    constructor(file: File) : this(file, null)

    private val zip = try {
        ZipFile(file)
    } catch (e: IOException) {
        throw PackException("it isn't a zip file, or it's damaged", e)
    }

    /** pack.json may be inside a folder, which is what zipping a folder gives. */
    private val folder: String = inside ?: zip.entries().asSequence().map { it.name }
        .filter { it == MANIFEST || it.endsWith("/${MANIFEST}") }
        .filterNot { it.startsWith("__MACOSX/") }
        .minByOrNull { it.length }
        ?.removeSuffix(MANIFEST)
        ?: run {
            zip.close()
            throw PackException("there is no ${MANIFEST} in it")
        }

    fun readManifest(): String {
        val out = ByteArrayOutputStream()
        copy(MANIFEST, out, MAX_MANIFEST_BYTES)
        return out.toString("UTF-8").removePrefix("\uFEFF") // Windows Notepad may add this mark
    }

    fun copyFile(name: String, to: File) = to.outputStream().use { copy(name, it, MAX_FILE_BYTES) }

    /** Another pack that this one brings along, in the folder [name]. */
    fun inside(name: String) = PackArchive(file, "$folder$name/")

    private fun copy(name: String, to: OutputStream, limit: Long) {
        val entry = zip.getEntry(folder + name) ?: throw PackException("“$name” is missing")
        zip.getInputStream(entry).use { copyLimited(it, to, limit, "“$name” is too big") }
    }

    override fun close() = zip.close()

    companion object {
        const val MANIFEST = "pack.json"
        const val MAX_ZIP_BYTES = 50L * 1024 * 1024
        private const val MAX_FILE_BYTES = 20L * 1024 * 1024
        private const val MAX_MANIFEST_BYTES = 256L * 1024

        /** Counts the bytes itself, because the sizes written in a zip can be false. */
        fun copyLimited(from: InputStream, to: OutputStream, limit: Long, tooBig: String) {
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val count = from.read(buffer)
                if (count < 0) return
                total += count
                if (total > limit) throw PackException(tooBig)
                to.write(buffer, 0, count)
            }
        }
    }
}
