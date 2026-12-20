package com.ikkensei.keyboard.media

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import java.io.File

/** Hands an image to the app being typed in. Only that one image becomes readable, and only to that app. */
class ImageSender(private val context: Context) {

    /** Returns false if the field takes no images, or none of this kind. */
    fun insert(image: File, kind: MediaKind, field: InputConnection, info: EditorInfo): Boolean {
        val accepted = EditorInfoCompat.getContentMimeTypes(info).toList()
        val choice = ImageFormats.choose(mimeOf(image), kind, accepted) ?: return false
        val file = if (choice.convert) convert(image, choice.mime) ?: return false else image
        val uri = uriFor(file)
        val flags = if (Build.VERSION.SDK_INT >= 25) {
            InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION
        } else {
            context.grantUriPermission(info.packageName, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            0
        }
        val content = InputContentInfoCompat(uri, ClipDescription(kind.name.lowercase(), arrayOf(choice.mime)), null)
        return InputConnectionCompat.commitContent(field, info, content, flags, null)
    }

    /** The way around: opens the share screen, of [packageName] itself if it has one. Also takes videos. */
    fun share(image: File, packageName: String?) {
        val uri = uriFor(image)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mimeOf(image)
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (packageName != null) try {
            return context.startActivity(Intent(send).setPackage(packageName))
        } catch (_: ActivityNotFoundException) {
            // It can't share, so let the user choose
        }
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun uriFor(file: File): Uri = FileProvider.getUriForFile(context, "${context.packageName}.media", file)

    /** Saves a copy in a format the app does take. Loses animation. */
    private fun convert(image: File, mime: String): File? {
        val picture = BitmapFactory.decodeFile(image.path) ?: return null
        val folder = SharedFolder.open(context)
        if (mime == ImageFormats.PNG) {
            return File(folder, "${image.nameWithoutExtension}.png").apply {
                outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        // JPEG has no transparency, which would turn black
        val opaque = Bitmap.createBitmap(picture.width, picture.height, Bitmap.Config.ARGB_8888)
        Canvas(opaque).apply { drawColor(Color.WHITE); drawBitmap(picture, 0f, 0f, null) }
        return File(folder, "${image.nameWithoutExtension}.jpg").apply {
            outputStream().use { opaque.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        }
    }

    private fun mimeOf(file: File) = when (file.extension) {
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "png" -> ImageFormats.PNG
        "mp4" -> "video/mp4"
        else -> ImageFormats.JPEG
    }
}

/** Where files are made just to be sent. They are gone again after a while. */
object SharedFolder {
    private const val KEEP_MILLIS = 60 * 60 * 1000L

    fun open(context: Context): File {
        val folder = File(context.cacheDir, "shared") // also in res/xml/shared_files.xml
        folder.mkdirs()
        // Not the newest ones: an app may still be reading the one sent just before
        val old = System.currentTimeMillis() - KEEP_MILLIS
        folder.listFiles { file -> file.lastModified() < old }?.forEach(File::delete)
        return folder
    }
}

object ImageFormats {
    const val PNG = "image/png"
    const val JPEG = "image/jpeg"

    /** WhatsApp's name for a WebP that should arrive as a sticker instead of a photo */
    const val WHATSAPP_STICKER = "image/webp.wasticker"

    class Choice(val mime: String, val convert: Boolean)

    /** Picks how to send an image of type [own] to a field that takes [accepted], or null if it can't. */
    fun choose(own: String, kind: MediaKind, accepted: List<String>): Choice? = when {
        kind == MediaKind.STICKER && own == "image/webp" && WHATSAPP_STICKER in accepted -> Choice(WHATSAPP_STICKER, false)
        accepts(accepted, own) -> Choice(own, false)
        accepts(accepted, PNG) -> Choice(PNG, true)
        accepts(accepted, JPEG) -> Choice(JPEG, true)
        else -> null
    }

    private fun accepts(accepted: List<String>, mime: String) =
        accepted.any { it == mime || it == "*/*" || it == "image/*" }
}
