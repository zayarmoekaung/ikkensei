package com.ikkensei.keyboard.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.ikkensei.keyboard.media.ImageImporter
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID

/**
 * The user's own pictures on keys and behind them. They are named after what is in them, so that the
 * same picture is kept only once, however many themes use it.
 */
class ThemePictures(context: Context) {
    private val folder = File(context.filesDir, "theme_pictures")
    private val work = context.cacheDir

    fun file(id: String): File? = if (ID.matches(id)) File(folder, id.removePrefix(PREFIX)).takeIf(File::exists) else null

    /** Saves a picture small enough for a keyboard, without hidden details such as where it was taken. Slow. */
    @Throws(IOException::class)
    fun add(source: File): String {
        val converted = ImageImporter.still(source, File(work, "picture-${UUID.randomUUID()}"), MAX_SIZE)
        try {
            val digest = MessageDigest.getInstance("SHA-256").digest(converted.readBytes())
            val name = digest.take(16).joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
            folder.mkdirs()
            val target = File(folder, name)
            if (!target.exists()) converted.copyTo(target)
            return PREFIX + name
        } finally {
            converted.delete()
        }
    }

    fun load(id: String): Bitmap? {
        loaded.get(id)?.let { return it }
        val bitmap = file(id)?.let { BitmapFactory.decodeFile(it.path) } ?: return null
        loaded.put(id, bitmap)
        return bitmap
    }

    fun keepOnly(used: Set<String>) {
        folder.listFiles().orEmpty().filter { PREFIX + it.name !in used }.forEach(File::delete)
    }

    private companion object {
        const val PREFIX = "picture-"
        const val MAX_SIZE = 900
        val ID = Regex("$PREFIX[0-9a-f]{32}")

        val loaded = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
            override fun sizeOf(key: String, value: Bitmap) = value.byteCount
        }
    }
}
