package com.ikkensei.keyboard.launchpad

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.ikkensei.keyboard.engine.EmojiClusters
import com.ikkensei.keyboard.media.MediaKind
import com.ikkensei.keyboard.media.MediaLibrary
import java.io.File

enum class LaunchKind { EMOJI, PHRASE, KEYS, STICKER, MEME }

/** What a launch pad button sends. [value] is the text itself, a [KeyRecording], or an image's path inside the media folder. */
data class LaunchItem(val kind: LaunchKind, val value: String) {
    val mediaKind: MediaKind?
        get() = when (kind) {
            LaunchKind.STICKER -> MediaKind.STICKER
            LaunchKind.MEME -> MediaKind.MEME
            else -> null
        }

    /** The keys it presses, if it is a recording that can be read. */
    val recording: KeyRecording? by lazy { if (kind == LaunchKind.KEYS) KeyRecording.decode(value) else null }

    fun encode() = "$kind:$value"

    companion object {
        fun decode(text: String): LaunchItem? {
            val kind = LaunchKind.entries.find { it.name == text.substringBefore(':') } ?: return null
            return LaunchItem(kind, text.substringAfter(':'))
                .takeIf { it.value.isNotEmpty() && (kind != LaunchKind.KEYS || it.recording != null) }
        }

        /** Text that is a single emoji is shown as one. */
        fun text(text: String) =
            LaunchItem(if (EmojiClusters.lengthAtEnd(text) == text.length) LaunchKind.EMOJI else LaunchKind.PHRASE, text)
    }
}

/** Finds the phrase the user means when they tap "add" while typing. */
object PhraseCapture {
    const val MAX_LENGTH = 1000

    /** The selected text, or else the line typed so far. Null if there is none. */
    fun from(selected: CharSequence?, beforeCursor: CharSequence?): String? {
        val text = if (!selected.isNullOrBlank()) selected else beforeCursor?.toString().orEmpty().substringAfterLast('\n')
        return text.trim().toString().ifEmpty { null }
    }
}

/**
 * The launch pad's buttons and how it looks. Kept apart from KeyboardSettings, because a change here
 * only redraws the pad. Slot 0 is the big button.
 *
 * Nothing is recorded by itself: phrases and keys are only saved when the user adds them.
 */
class LaunchPad(context: Context) {
    val prefs: SharedPreferences = context.getSharedPreferences("launch_pad", Context.MODE_PRIVATE)
    private val media = File(context.filesDir, MediaLibrary.FOLDER)

    var isOpen: Boolean
        get() = prefs.getBoolean(OPEN, false)
        set(value) = prefs.edit { putBoolean(OPEN, value) }

    var onLeft: Boolean
        get() = prefs.getBoolean(ON_LEFT, false)
        set(value) = prefs.edit { putBoolean(ON_LEFT, value) }

    /** Null if the button is empty, or its image has been removed from the collection. */
    fun item(slot: Int): LaunchItem? = prefs.getString("$ITEM$slot", null)?.let(LaunchItem::decode)
        ?.takeIf { it.mediaKind == null || fileOf(it).exists() }

    fun setItem(slot: Int, item: LaunchItem?) = prefs.edit { putString("$ITEM$slot", item?.encode()) }

    fun fileOf(image: LaunchItem) = File(media, image.value)

    fun imageItem(image: File, kind: MediaKind) = LaunchItem(
        if (kind == MediaKind.STICKER) LaunchKind.STICKER else LaunchKind.MEME,
        image.relativeTo(media).invariantSeparatorsPath,
    )

    /** Null for the theme's own colour. */
    fun color(slot: Int): Int? = if ("$COLOR$slot" in prefs) prefs.getInt("$COLOR$slot", 0) else null

    fun setColor(slot: Int, color: Int?) =
        prefs.edit { if (color == null) remove("$COLOR$slot") else putInt("$COLOR$slot", color) }

    /** Whether the buttons make their own sounds. They don't depend on the sound setting of the keys. */
    var soundOn: Boolean
        get() = prefs.getBoolean(SOUND_ON, true)
        set(value) = prefs.edit { putBoolean(SOUND_ON, value) }

    /** Id of a sound in SoundLibrary, or null to sound like the keys. */
    fun sound(slot: Int): String? = (prefs.getString(soundKey(slot), null) ?: DEFAULT_SOUNDS[slot]).ifEmpty { null }

    fun setSound(slot: Int, id: String?) = prefs.edit { putString(soundKey(slot), id.orEmpty()) }

    /** Gives every button with this sound, which is being removed, its first one back. */
    fun clearSound(id: String) = prefs.edit { (0 until SLOTS).filter { sound(it) == id }.forEach { remove(soundKey(it)) } }

    /** Sound ids by [soundKey]. */
    val sounds: Map<String, String>
        get() = if (!soundOn) emptyMap() else (0 until SLOTS).mapNotNull { slot -> sound(slot)?.let { soundKey(slot) to it } }.toMap()

    companion object {
        const val SLOTS = 4
        private val DEFAULT_SOUNDS = listOf("fah", "fart", "fart_squeaky", "fart_wet")
        private const val SOUND_ON = "sound_on"
        private const val OPEN = "open"
        private const val ON_LEFT = "on_left"
        private const val ITEM = "item"
        private const val COLOR = "color"

        fun soundKey(slot: Int) = "sound$slot"
    }
}
