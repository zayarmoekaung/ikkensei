package com.ikkensei.keyboard.performance

import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyboardLayout
import com.ikkensei.keyboard.layout.ShiftMode

/** What can be seen at one moment. @param lit how brightly keys are lit, from 0 to 1 */
data class Scene(
    val layout: KeyboardLayout? = null,
    val shift: ShiftMode = ShiftMode.OFF,
    val text: String = "",
    val lit: Map<Pair<Key, String>, Float> = emptyMap(),
)

/** Goes through a performance from start to end. */
class Playback(performance: Performance) {
    private class Light(val from: Long, var until: Long = Long.MAX_VALUE / 2)

    private val moments = performance.moments
    private var next = 0
    private var scene = Scene()
    private val lights = mutableMapOf<Pair<Key, String>, Light>()

    /** @param millis never earlier than the time before */
    fun sceneAt(millis: Long): Scene {
        while (next < moments.size && moments[next].at <= millis) {
            when (val moment = moments[next++]) {
                is Moment.Page -> scene = scene.copy(layout = moment.layout, shift = moment.shift)
                is Moment.Typed -> scene = scene.copy(text = moment.text)
                is Moment.Press -> lights[moment.key to moment.spot] = Light(moment.at)
                // A quick tap would be over before anyone saw it
                is Moment.Release -> lights[moment.key to moment.spot]?.let { it.until = maxOf(moment.at, it.from + SEEN_MILLIS) }
                is Moment.Sound -> Unit
            }
        }
        lights.values.removeAll { millis >= it.until + FADE_MILLIS }
        return scene.copy(
            lit = lights.mapValues { (_, light) -> if (millis <= light.until) 1f else 1f - (millis - light.until).toFloat() / FADE_MILLIS },
        )
    }

    private companion object {
        const val SEEN_MILLIS = 90L
        const val FADE_MILLIS = 180L
    }
}
