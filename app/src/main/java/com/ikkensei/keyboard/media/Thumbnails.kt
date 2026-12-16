package com.ikkensei.keyboard.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import java.io.File
import java.util.concurrent.Executors

/** Small versions of images for the grids, loaded in the background and kept for a while. */
object Thumbnails {
    private const val SIZE = 256
    private val workers = Executors.newFixedThreadPool(2)
    private val main = Handler(Looper.getMainLooper())
    private val cache = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun show(image: File, view: ImageView) {
        view.tag = image.path // the view may be reused for another image before this one is ready
        val ready = cache.get(image.path)
        view.setImageBitmap(ready)
        if (ready != null) return
        workers.execute {
            val bitmap = load(image) ?: return@execute
            cache.put(image.path, bitmap)
            main.post { if (view.tag == image.path) view.setImageBitmap(bitmap) }
        }
    }

    private fun load(image: File): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(image.path, options)
        options.inSampleSize = 1
        while (minOf(options.outWidth, options.outHeight) / (options.inSampleSize * 2) >= SIZE) options.inSampleSize *= 2
        options.inJustDecodeBounds = false
        return BitmapFactory.decodeFile(image.path, options)
    }
}
