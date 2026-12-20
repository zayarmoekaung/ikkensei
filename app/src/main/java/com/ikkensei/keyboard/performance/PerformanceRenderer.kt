package com.ikkensei.keyboard.performance

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import com.ikkensei.keyboard.ime.KeyboardStyle
import com.ikkensei.keyboard.media.SharedFolder
import com.ikkensei.keyboard.settings.KeyboardSettings
import com.ikkensei.keyboard.sound.KeyVoices
import com.ikkensei.keyboard.sound.PcmClip
import com.ikkensei.keyboard.sound.SoundLibrary
import com.ikkensei.keyboard.sound.SoundPacks
import com.ikkensei.keyboard.theme.Part
import com.ikkensei.keyboard.theme.Themes
import java.io.File
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/** Makes a video of a performance, with the theme and sounds that the keyboard has now. */
class PerformanceRenderer(private val context: Context) {
    private val settings = KeyboardSettings(context)
    private val theme = Themes(context).findOrDefault(settings.themeId).theme
    private val packs = SoundPacks(context)
    private val pack = if (settings.sound) theme.soundPack?.let(packs::find) else null

    /** Slow: call it off the main thread. @param onProgress from 0 to 1. May throw to stop. */
    @Throws(IOException::class)
    fun render(performance: Performance, onProgress: (Float) -> Unit): File {
        val file = File(SharedFolder.open(context), "ikkensei-${System.currentTimeMillis()}.mp4")
        try {
            write(performance, file, onProgress)
            return file
        } catch (e: CancellationException) {
            file.delete()
            throw e
        } catch (e: Exception) { // encoders report what they can't do with several unchecked exceptions
            file.delete()
            throw IOException("Can't make the video", e)
        }
    }

    private fun write(performance: Performance, file: File, onProgress: (Float) -> Unit) {
        val layouts = performance.moments.filterIsInstance<Moment.Page>().map { it.layout }.distinct()
        val drawing = PerformanceDrawing(context, KeyboardStyle.from(context, settings, theme), pack?.pack, layouts)
        val bitmap = Bitmap.createBitmap(PerformanceDrawing.WIDTH, drawing.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val playback = Playback(performance)
        var shown: Scene? = null
        VideoWriter(bitmap.width, bitmap.height).write(
            file, soundOf(performance),
            pixelsAt = { millis, pixels ->
                val scene = playback.sceneAt(millis)
                val changed = scene != shown
                if (changed) {
                    shown = scene
                    drawing.draw(canvas, scene)
                    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                }
                changed
            },
            onProgress,
        )
    }

    private fun soundOf(performance: Performance): PcmClip {
        val library = SoundLibrary(context)
        val voices = KeyVoices(theme, pack?.pack, theme.all(Part.SOUND).distinct().mapNotNull(library::find))
        val silent = PcmClip(ShortArray(0), Soundtrack.SAMPLE_RATE)
        // With key sounds switched off, only the launch pad can be heard
        val audible = if (settings.sound) performance else Performance(performance.moments.filter { it !is Moment.Press })
        return Soundtrack(
            voiceOf = voices::find,
            libraryVoice = { library.find(it)?.let(KeyVoices::of) },
            clipOf = { voice ->
                if (voice.fromPack) packs.read(checkNotNull(pack), voice.sound) else library.find(voice.sound)?.let(library::read) ?: silent
            },
        ).render(audible)
    }
}
