package com.ikkensei.keyboard.sound

import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyAction
import java.io.IOException
import org.json.JSONException
import org.json.JSONObject

/** Says in plain words what is wrong with a pack, for the person who made or picked it. */
class SoundPackException(message: String, cause: Throwable? = null) : IOException(message, cause)

/** A set of sounds for the whole keyboard, described by a pack.json. The format is in docs/SOUND_PACKS.md. */
class SoundPack(
    val name: String,
    val description: String?,
    val sounds: Map<String, Sound>,
    private val keys: Map<String, Assignment>,
) {

    /** @param once plays to the end however short the tap, instead of repeating while the key is held */
    class Sound(val file: String, val once: Boolean)

    /** @param label shown small on the key, e.g. the note it plays */
    class Assignment(val sound: String, val semitones: Int, val label: String?)

    /**
     * A named key wins over a [spot], and "default" covers the rest.
     * @param spot where the key is, as in "row2.1": rows count from the top, and columns count
     *   only the keys that type a character. It lets a pack fit every language.
     */
    fun assignmentFor(key: Key, spot: String?): Assignment? {
        val name = if (key.action == KeyAction.TEXT) key.output else key.action.name.lowercase()
        return keys[name] ?: spot?.let(keys::get) ?: keys[DEFAULT]
    }

    companion object {
        const val MANIFEST = "pack.json"
        const val MAX_SOUNDS = 64
        private const val MAX_NAME_LENGTH = 40
        private const val MAX_DESCRIPTION_LENGTH = 80
        private const val MAX_LABEL_LENGTH = 4
        private const val MAX_SEMITONES = 12 // SoundPool can play at half to double speed
        private const val DEFAULT = "default"

        @Throws(SoundPackException::class)
        fun parse(json: String): SoundPack = try {
            parse(JSONObject(json))
        } catch (e: JSONException) {
            throw SoundPackException("$MANIFEST isn't written correctly", e)
        }

        private fun parse(json: JSONObject): SoundPack {
            val name = json.optString("name").trim().take(MAX_NAME_LENGTH)
            if (name.isEmpty()) throw SoundPackException("the pack has no name")

            val soundsJson = json.optJSONObject("sounds") ?: throw SoundPackException("the pack lists no sounds")
            if (soundsJson.length() > MAX_SOUNDS) throw SoundPackException("it has more than $MAX_SOUNDS sounds")
            val sounds = soundsJson.keys().asSequence().associateWith { id ->
                val sound = soundsJson.getJSONObject(id)
                Sound(
                    file = sound.getString("file"),
                    once = when (val play = sound.optString("play", "once")) {
                        "once" -> true
                        "hold" -> false
                        else -> throw SoundPackException("“$play” isn't a way to play a sound. Use once or hold")
                    },
                )
            }

            val keysJson = json.optJSONObject("keys") ?: throw SoundPackException("the pack gives no key a sound")
            val keys = keysJson.keys().asSequence().associateWith { key ->
                // Either just a sound, or an object with more detail
                val detail = keysJson.optJSONObject(key) ?: JSONObject().put("sound", keysJson.getString(key))
                val sound = detail.getString("sound")
                if (sound !in sounds) throw SoundPackException("key “$key” uses “$sound”, which isn't in the list of sounds")
                Assignment(
                    sound = sound,
                    semitones = detail.optInt("semitones", 0).coerceIn(-MAX_SEMITONES, MAX_SEMITONES),
                    label = detail.optString("label").take(MAX_LABEL_LENGTH).ifBlank { null },
                )
            }
            if (keys.isEmpty()) throw SoundPackException("the pack gives no key a sound")
            val description = json.optString("description").trim().take(MAX_DESCRIPTION_LENGTH).ifEmpty { null }
            return SoundPack(name, description, sounds, keys)
        }
    }
}
