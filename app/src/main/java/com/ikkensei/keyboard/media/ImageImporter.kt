package com.ikkensei.keyboard.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.media.ExifInterface
import android.os.Build
import androidx.annotation.RequiresApi
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/**
 * Turns any picture into one that is ready to send. Still pictures are drawn again, which makes them
 * small and leaves behind hidden details such as where a photo was taken. Animations are kept as they are.
 */
object ImageImporter {
    private const val STICKER_SIZE = 512 // what WhatsApp and Telegram expect
    private const val STICKER_BYTES = 100 * 1024 // WhatsApp's limit for a still sticker
    private const val MEME_SIZE = 1600
    private const val ANIMATION_BYTES = 8L * 1024 * 1024

    /** Writes next to [target], with the right extension, and returns that file. */
    @Throws(IOException::class)
    fun convert(source: File, target: File, kind: MediaKind): File {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Not an image")

        val animation = when {
            bounds.outMimeType == "image/gif" -> "gif"
            isAnimatedWebp(source) -> "webp"
            else -> null
        }
        if (animation != null) {
            if (source.length() > ANIMATION_BYTES) throw IOException("The animation is too big")
            return source.copyTo(File("${target.path}.$animation"), overwrite = true)
        }

        if (kind == MediaKind.MEME) return still(source, target, MEME_SIZE)
        return File("${target.path}.webp").apply { writeBytes(stickerWebp(square(decode(source, bounds, STICKER_SIZE)))) }
    }

    /** Saves a still picture, at most [limit] pixels in each direction. Of an animation, only the start is kept. */
    @Throws(IOException::class)
    fun still(source: File, target: File, limit: Int): File {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Not an image")
        val picture = decode(source, bounds, limit)
        val (extension, format) = if (picture.hasAlpha()) "png" to Bitmap.CompressFormat.PNG else "jpg" to Bitmap.CompressFormat.JPEG
        return File("${target.path}.$extension").apply { outputStream().use { picture.compress(format, 88, it) } }
    }

    /** See the "VP8X" chunk in Google's WebP container specification. */
    private fun isAnimatedWebp(file: File): Boolean {
        val head = ByteArray(21)
        if (file.inputStream().use { it.read(head) } < head.size) return false
        return String(head, 8, 8, Charsets.US_ASCII) == "WEBPVP8X" && head[20].toInt() and 0x02 != 0
    }

    private fun decode(file: File, bounds: BitmapFactory.Options, limit: Int): Bitmap =
        if (Build.VERSION.SDK_INT >= 28) decodeModern(file, limit) else decodeOld(file, bounds, limit)

    @RequiresApi(28)
    private fun decodeModern(file: File, limit: Int): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = limit.toFloat() / maxOf(info.size.width, info.size.height)
            if (scale < 1) {
                decoder.setTargetSize(maxOf(1, (info.size.width * scale).toInt()), maxOf(1, (info.size.height * scale).toInt()))
            }
        }

    private fun decodeOld(file: File, bounds: BitmapFactory.Options, limit: Int): Bitmap {
        val options = BitmapFactory.Options().apply {
            inSampleSize = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (inSampleSize * 2) >= limit) inSampleSize *= 2
        }
        val raw = BitmapFactory.decodeFile(file.path, options) ?: throw IOException("Can't read the image")
        val turn = when (ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        val scale = minOf(1f, limit.toFloat() / maxOf(raw.width, raw.height))
        val matrix = Matrix().apply { postScale(scale, scale); postRotate(turn) }
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    }

    /** Centres the picture on a see-through square. */
    private fun square(picture: Bitmap): Bitmap {
        val result = Bitmap.createBitmap(STICKER_SIZE, STICKER_SIZE, Bitmap.Config.ARGB_8888)
        val scale = STICKER_SIZE.toFloat() / maxOf(picture.width, picture.height)
        val left = (STICKER_SIZE - picture.width * scale) / 2
        val top = (STICKER_SIZE - picture.height * scale) / 2
        val place = RectF(left, top, STICKER_SIZE - left, STICKER_SIZE - top)
        Canvas(result).drawBitmap(picture, null, place, Paint(Paint.FILTER_BITMAP_FLAG))
        return result
    }

    private fun stickerWebp(picture: Bitmap): ByteArray {
        @Suppress("DEPRECATION")
        val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
        var bytes = ByteArray(0)
        for (quality in listOf(90, 75, 60, 40)) {
            bytes = ByteArrayOutputStream().also { picture.compress(format, quality, it) }.toByteArray()
            if (bytes.size <= STICKER_BYTES) break
        }
        return bytes
    }
}
