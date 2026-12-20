package com.ikkensei.keyboard.performance

import com.ikkensei.keyboard.ime.KeyboardView
import com.ikkensei.keyboard.launchpad.KeyRecorder
import com.ikkensei.keyboard.launchpad.KeyRecording
import com.ikkensei.keyboard.launchpad.KeyStep
import com.ikkensei.keyboard.layout.Key
import com.ikkensei.keyboard.layout.KeyboardLayout
import com.ikkensei.keyboard.layout.ShiftMode

/** Something that happened on the keyboard, [at] so many milliseconds after the start. */
sealed interface Moment {
    val at: Long

    data class Page(override val at: Long, val layout: KeyboardLayout, val shift: ShiftMode) : Moment
    data class Press(override val at: Long, val key: Key, val spot: String) : Moment
    data class Release(override val at: Long, val key: Key, val spot: String) : Moment

    /** [text] is everything typed so far. */
    data class Typed(override val at: Long, val text: String) : Moment

    /** A launch pad button with the sound [sound] from the library. */
    data class Sound(override val at: Long, val sound: String) : Moment
}

private fun Moment.movedTo(at: Long) = when (this) {
    is Moment.Page -> copy(at = at)
    is Moment.Press -> copy(at = at)
    is Moment.Release -> copy(at = at)
    is Moment.Typed -> copy(at = at)
    is Moment.Sound -> copy(at = at)
}

/** What was played and typed between record and stop, ready to be made into a video. */
class Performance(val moments: List<Moment>) {
    companion object {
        /** The one to show on the next [PerformanceActivity]. Only lives in memory, and only until it is taken. */
        var ready: Performance? = null
    }
}

/**
 * Notes what happens on the keyboard while the user records a performance.
 *
 * @param typing works out what the keys amount to, in a text field of its own
 * @param nowMillis the clock that touches are timed by
 */
class PerformanceRecorder(private val typing: KeyRecorder, private val nowMillis: () -> Long) : KeyboardView.Watcher {
    private val moments = mutableListOf<Moment>()
    private val held = mutableMapOf<Pair<Key, String>, Long>()

    /** When the keys were pressed whose text hasn't come yet: it does when they are let go. */
    private val waiting = mutableMapOf<Key, Long>()

    val isFull get() = typing.isFull

    override fun onPage(layout: KeyboardLayout, shift: ShiftMode) {
        add(Moment.Page(nowMillis(), layout, shift))
    }

    override fun onPress(key: Key, spot: String, at: Long) {
        held[key to spot] = at
        waiting[key] = at
        add(Moment.Press(at, key, spot))
    }

    override fun onRelease(key: Key, spot: String, at: Long) {
        if (held.remove(key to spot) != null) add(Moment.Release(at, key, spot))
    }

    fun onSound(sound: String) = add(Moment.Sound(nowMillis(), sound))

    /** @param key the key that typed it, if it was one. The text then shows from when it was pressed, in time with its sound. */
    fun onStep(step: KeyStep, engine: String, key: Key? = null) {
        typing.add(step, engine)
        typed(key)
    }

    fun onRecording(recording: KeyRecording) {
        typing.add(recording)
        typed(null)
    }

    private fun typed(key: Key?) {
        val text = typing.label.replace(KeyRecorder.ENTER, "\n").replace(KeyRecorder.BACKSPACE, "")
        add(Moment.Typed(key?.let(waiting::remove) ?: nowMillis(), text))
    }

    private fun add(moment: Moment) {
        moments += moment
    }

    /** Returns null if nothing was pressed. Leaves out the time before the first key and after the last. */
    fun finish(): Performance? {
        val now = nowMillis()
        held.keys.toList().forEach { (key, spot) -> onRelease(key, spot, now) }
        val first = moments.filter { it !is Moment.Page }.minOfOrNull { it.at } ?: return null
        val start = first - LEAD_MILLIS
        var latestText = 0L
        val ordered = moments.map { moment ->
            var at = maxOf(0, moment.at - start)
            // Two keys can be let go in another order than they were pressed, but a text never comes before the one it adds to
            if (moment is Moment.Typed) at = maxOf(at, latestText).also { latestText = it }
            moment.movedTo(at)
        }.sortedBy { it.at }
        return Performance(ordered)
    }

    companion object {
        const val LEAD_MILLIS = 500L
        const val MAX_MILLIS = 60_000L
    }
}
