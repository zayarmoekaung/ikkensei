package com.ikkensei.keyboard.sound

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.SystemClock
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Reads the start of any audio file Android can play. Runs on the phone, off the main thread. */
object AudioDecoder {
    /** Enough for a key sound plus any silence before it. The rest of a long song is never read. */
    private const val READ_SECONDS = 6
    private const val GIVE_UP_MILLIS = 15_000L
    private const val WAIT_MICROS = 10_000L

    @Throws(IOException::class)
    fun decode(context: Context, uri: Uri): PcmClip {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val track = (0 until extractor.trackCount).firstOrNull { mime(extractor.getTrackFormat(it)).startsWith("audio/") }
                ?: throw IOException("No audio in this file")
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            codec = MediaCodec.createDecoderByType(mime(format))
            codec.configure(format, null, null, 0)
            codec.start()
            return read(extractor, codec)
        } catch (e: RuntimeException) { // codecs report bad files with several unchecked exceptions
            throw IOException("Can't read this file", e)
        } finally {
            codec?.release()
            extractor.release()
        }
    }

    private fun mime(format: MediaFormat) = format.getString(MediaFormat.KEY_MIME).orEmpty()

    private fun read(extractor: MediaExtractor, codec: MediaCodec): PcmClip {
        val deadline = SystemClock.elapsedRealtime() + GIVE_UP_MILLIS
        val info = MediaCodec.BufferInfo()
        val chunks = mutableListOf<ShortArray>()
        var total = 0
        var inputDone = false
        var channels = 0
        var sampleRate = 0

        while (SystemClock.elapsedRealtime() < deadline) {
            if (!inputDone) {
                val index = codec.dequeueInputBuffer(WAIT_MICROS)
                if (index >= 0) {
                    val size = extractor.readSampleData(codec.getInputBuffer(index)!!, 0)
                    if (size < 0) {
                        codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val index = codec.dequeueOutputBuffer(info, WAIT_MICROS)
            if (index < 0) continue
            if (info.size > 0) {
                val format = codec.getOutputFormat(index)
                channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                val buffer = codec.getOutputBuffer(index)!!
                buffer.position(info.offset).limit(info.offset + info.size)
                toShorts(buffer, format).let { chunks += it; total += it.size }
            }
            codec.releaseOutputBuffer(index, false)
            val finished = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
            if (finished || (total > 0 && total >= READ_SECONDS * sampleRate * channels)) {
                if (total == 0) throw IOException("No audio in this file")
                val all = ShortArray(total)
                var at = 0
                chunks.forEach { it.copyInto(all, at); at += it.size }
                return PcmClip.fromInterleaved(all, channels, sampleRate)
            }
        }
        throw IOException("Reading took too long")
    }

    private fun toShorts(buffer: ByteBuffer, format: MediaFormat): ShortArray {
        val data = buffer.slice().order(ByteOrder.nativeOrder())
        val encoding =
            if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) format.getInteger(MediaFormat.KEY_PCM_ENCODING)
            else AudioFormat.ENCODING_PCM_16BIT
        return when (encoding) {
            AudioFormat.ENCODING_PCM_16BIT -> data.asShortBuffer().let { b -> ShortArray(b.remaining()).also(b::get) }
            AudioFormat.ENCODING_PCM_FLOAT -> data.asFloatBuffer().let { b ->
                ShortArray(b.remaining()) { (b.get(it).coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort() }
            }
            else -> throw IOException("Unsupported audio format")
        }
    }
}
