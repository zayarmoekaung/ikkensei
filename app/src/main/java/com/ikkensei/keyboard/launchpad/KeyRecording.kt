package com.ikkensei.keyboard.launchpad

import android.view.inputmethod.InputConnection
import com.ikkensei.keyboard.engine.EngineOptions
import com.ikkensei.keyboard.engine.EngineRegistry
import com.ikkensei.keyboard.engine.InputEngine
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** One recorded key press. */
sealed interface KeyStep {
    /** A letter, sign or space, as the key gives it to the engine */
    data class Text(val text: String) : KeyStep

    /** Finished text that goes in as it is, such as an emoji */
    data class Literal(val text: String) : KeyStep

    /** A suggested word that was tapped */
    data class Pick(val word: String) : KeyStep
    data object Enter : KeyStep
    data object Backspace : KeyStep

    /** Keeps two slow spaces from being taken for a quick double space, which stacks Burmese letters. */
    data object Pause : KeyStep

    /** The keys after this one belong to another language. */
    data class Engine(val id: String) : KeyStep
}

/** @param label what it types, with symbols for keys that type nothing */
data class KeyRecording(val label: String, val steps: List<KeyStep>) {

    fun encode(): String {
        val keys = JSONArray()
        steps.forEach { step ->
            keys.put(
                when (step) {
                    is KeyStep.Text -> "t${step.text}"
                    is KeyStep.Literal -> "l${step.text}"
                    is KeyStep.Engine -> "g${step.id}"
                    is KeyStep.Pick -> "w${step.word}"
                    KeyStep.Enter -> "enter"
                    KeyStep.Backspace -> "backspace"
                    KeyStep.Pause -> "pause"
                },
            )
        }
        return JSONObject().put("label", label).put("keys", keys).toString()
    }

    companion object {
        fun decode(text: String): KeyRecording? = try {
            val json = JSONObject(text)
            val keys = json.getJSONArray("keys")
            KeyRecording(
                json.getString("label"),
                (0 until keys.length()).map(keys::getString).mapNotNull { key ->
                    when {
                        key == "enter" -> KeyStep.Enter
                        key == "backspace" -> KeyStep.Backspace
                        key == "pause" -> KeyStep.Pause
                        key.startsWith("t") -> KeyStep.Text(key.drop(1))
                        key.startsWith("l") -> KeyStep.Literal(key.drop(1))
                        key.startsWith("w") -> KeyStep.Pick(key.drop(1))
                        key.startsWith("g") -> KeyStep.Engine(key.drop(1))
                        else -> null
                    }
                },
            )
        } catch (_: JSONException) {
            null
        }
    }
}

/** Types recorded keys through the same engines as the real ones, so that Burmese comes out spelled the same. */
class KeyPlayer(private val options: EngineOptions) {
    private var engine: InputEngine? = null

    /** @param onEnter presses enter, which depends on the field being typed in */
    fun play(step: KeyStep, field: InputConnection, onEnter: () -> Unit) {
        when (step) {
            is KeyStep.Engine -> {
                finish(field)
                engine = EngineRegistry.create(step.id, options)
            }
            is KeyStep.Text -> engine?.onText(step.text, field) ?: field.commitText(step.text, 1)
            is KeyStep.Pick -> engine?.pick(step.word, field)
            is KeyStep.Literal -> {
                finish(field)
                field.commitText(step.text, 1)
            }
            KeyStep.Enter -> {
                finish(field)
                onEnter()
            }
            KeyStep.Backspace -> engine?.onBackspace(field)
            KeyStep.Pause -> finish(field)
        }
    }

    fun finish(field: InputConnection?) {
        engine?.finish(field)
    }
}

/**
 * Collects keys between the user tapping record and stop. Only lives in memory:
 * nothing is saved until the user puts the recording on a button.
 *
 * @param preview an empty text field of its own, where the keys are tried out to make the label
 */
class KeyRecorder(
    private val preview: InputConnection,
    options: EngineOptions,
    private val nowMillis: () -> Long,
) {
    private val player = KeyPlayer(options)
    private val steps = mutableListOf<KeyStep>()
    private var engineId: String? = null
    private var lastKeyAt = 0L

    val isFull get() = steps.size >= MAX_KEYS
    val label: String get() = preview.getTextBeforeCursor(LABEL_LENGTH, 0)?.toString().orEmpty()

    /** @param engine id of the engine that the key was typed with */
    fun add(step: KeyStep, engine: String) {
        val now = nowMillis()
        val isSpace = step == SPACE
        if (isSpace && steps.lastOrNull() == SPACE && now - lastKeyAt > DOUBLE_SPACE_MILLIS) record(KeyStep.Pause)
        lastKeyAt = now
        if (engine != engineId && (step is KeyStep.Text || step == KeyStep.Backspace)) {
            engineId = engine
            record(KeyStep.Engine(engine))
        }
        record(step)
    }

    /** Takes over the keys of a button that was used while recording. */
    fun add(recording: KeyRecording) {
        recording.steps.forEach(::record)
        engineId = null // whatever it ended with, the next key names its own
    }

    fun finish(): KeyRecording? {
        if (steps.none { it !is KeyStep.Engine && it != KeyStep.Pause }) return null
        player.finish(preview)
        return KeyRecording(label, steps.toList())
    }

    private fun record(step: KeyStep) {
        steps += step
        if (step == KeyStep.Backspace && label.let { it.isEmpty() || it.endsWith(ENTER) || it.endsWith(BACKSPACE) }) {
            preview.commitText(BACKSPACE, 1) // deletes something that was there before
        } else {
            player.play(step, preview) { preview.commitText(ENTER, 1) }
        }
    }

    companion object {
        const val MAX_KEYS = 1000
        private const val LABEL_LENGTH = 1000
        private const val DOUBLE_SPACE_MILLIS = 500L // as in BurmeseEngine
        private val SPACE = KeyStep.Text(" ")
        private const val ENTER = "⏎"
        private const val BACKSPACE = "⌫"
    }
}
