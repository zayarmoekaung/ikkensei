package com.ikkensei.keyboard.sound

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.RawRes
import androidx.core.content.edit
import com.ikkensei.keyboard.R
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * A sound a key can have: built in ([raw]) or added by the user ([file]).
 * @param once always plays to its end, instead of repeating while the key is held and stopping with it
 */
class KeySound(val id: String, val name: String, @param:RawRes val raw: Int = 0, val file: File? = null, val once: Boolean = false)

/** Built-in sounds plus the ones the user added, which are copied into the app's private storage. */
class SoundLibrary(private val context: Context) {
    private val folder = File(context.filesDir, "key_sounds")
    private val names = context.getSharedPreferences("key_sound_names", Context.MODE_PRIVATE)

    val builtIn: List<KeySound> = listOf(
        KeySound("click", context.getString(R.string.sound_click), R.raw.sound_click),
        KeySound("pop", context.getString(R.string.sound_pop), R.raw.sound_pop),
        KeySound("wood", context.getString(R.string.sound_wood), R.raw.sound_wood),
        KeySound("drum", context.getString(R.string.sound_drum), R.raw.sound_drum),
        KeySound("bell", context.getString(R.string.sound_bell), R.raw.sound_bell),
        KeySound("organ", context.getString(R.string.sound_organ), R.raw.sound_organ),
        KeySound("fah", context.getString(R.string.sound_fah), R.raw.sound_fah, once = true),
        KeySound("fart", context.getString(R.string.sound_fart), R.raw.sound_fart, once = true),
        KeySound("fart_squeaky", context.getString(R.string.sound_fart_squeaky), R.raw.sound_fart_squeaky, once = true),
        KeySound("fart_wet", context.getString(R.string.sound_fart_wet), R.raw.sound_fart_wet, once = true),
        KeySound("womp", context.getString(R.string.sound_womp), R.raw.sound_womp, once = true),
    )

    val added: List<KeySound>
        get() = names.all.mapNotNull { (id, name) ->
            fileFor(id).takeIf(File::exists)?.let { KeySound(id, name.toString(), file = it) }
        }.sortedBy { it.name.lowercase() }

    fun find(id: String): KeySound? = builtIn.find { it.id == id } ?: added.find { it.id == id }

    /** Copies the first moments of an audio file in. Slow: call it off the main thread. */
    @Throws(IOException::class)
    fun add(uri: Uri, name: String = displayName(uri)): KeySound {
        val clip = AudioDecoder.decode(context, uri).toKeySound() ?: throw IOException("The file starts with silence")
        val wav = clip.toWav()
        // Themes bring their sounds along, so the same one can arrive many times
        added.find { it.name == name && it.file?.readBytes()?.contentEquals(wav) == true }?.let { return it }
        val id = "added-${UUID.randomUUID()}"
        folder.mkdirs()
        fileFor(id).writeBytes(wav)
        names.edit { putString(id, name) }
        return KeySound(id, name, file = fileFor(id))
    }

    fun read(sound: KeySound): PcmClip = PcmClip.fromWav(
        sound.file?.readBytes() ?: context.resources.openRawResource(sound.raw).use { it.readBytes() },
    )

    fun remove(sound: KeySound) {
        sound.file?.delete()
        names.edit { remove(sound.id) }
    }

    private fun fileFor(id: String) = File(folder, "$id.wav")

    private fun displayName(uri: Uri): String {
        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
        return name?.substringBeforeLast('.')?.ifBlank { null } ?: context.getString(R.string.sound_unnamed)
    }
}
