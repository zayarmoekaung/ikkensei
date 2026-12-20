package com.ikkensei.keyboard.performance

import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaFormat
import android.media.MediaMuxer
import com.ikkensei.keyboard.sound.PcmClip
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Makes an MP4 that any app can play, with H.264 pictures and AAC sound. Only uses what Android has built in. */
class VideoWriter(private val width: Int, private val height: Int) {
    private class Packet(val data: ByteArray, val micros: Long, val flags: Int)

    // The picture in the form that video has: brightness for every pixel, and two color values for every four
    private val brightness = ByteArray(width * height)
    private val blue = ByteArray(width * height / 4)
    private val red = ByteArray(width * height / 4)

    /**
     * @param pixelsAt fills the array with the picture at that time, and returns false if it is the same as before
     * @param onProgress from 0 to 1. May throw to stop.
     */
    fun write(file: File, sound: PcmClip, pixelsAt: (Long, IntArray) -> Boolean, onProgress: (Float) -> Unit) {
        var soundFormat: MediaFormat? = null
        val packets = mutableListOf<Packet>()
        encodeSound(sound, { soundFormat = it }) { data, info ->
            packets += Packet(ByteArray(info.size).also(data::get), info.presentationTimeUs, info.flags)
        }

        val muxer = MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            var soundTrack = 0
            var pictureTrack = 0
            var nextPacket = 0
            fun writeSoundUntil(micros: Long) {
                while (nextPacket < packets.size && packets[nextPacket].micros <= micros) {
                    val packet = packets[nextPacket++]
                    val info = MediaCodec.BufferInfo().apply { set(0, packet.data.size, packet.micros, packet.flags) }
                    muxer.writeSampleData(soundTrack, ByteBuffer.wrap(packet.data), info)
                }
            }
            val pixels = IntArray(width * height)
            encodePictures(
                count = sound.millis * FRAMES_PER_SECOND / 1000 + 1,
                fill = { frame, image ->
                    onProgress(frame * 1000f / FRAMES_PER_SECOND / sound.millis)
                    if (pixelsAt(frame * 1000L / FRAMES_PER_SECOND, pixels)) convert(pixels)
                    copyTo(image)
                },
                onFormat = {
                    pictureTrack = muxer.addTrack(it)
                    soundTrack = muxer.addTrack(checkNotNull(soundFormat))
                    muxer.start()
                },
            ) { data, info ->
                writeSoundUntil(info.presentationTimeUs)
                muxer.writeSampleData(pictureTrack, data, info)
            }
            writeSoundUntil(Long.MAX_VALUE)
            muxer.stop()
        } finally {
            muxer.release()
        }
    }

    private fun encodeSound(sound: PcmClip, onFormat: (MediaFormat) -> Unit, onData: (ByteBuffer, MediaCodec.BufferInfo) -> Unit) {
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sound.sampleRate, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
        }
        var at = 0
        encode(format, onFormat, onData) { codec, index ->
            val buffer = codec.getInputBuffer(index)!!
            buffer.clear()
            val count = minOf(buffer.remaining() / 2, sound.samples.size - at)
            buffer.order(ByteOrder.nativeOrder()).asShortBuffer().put(sound.samples, at, count)
            val micros = at * 1_000_000L / sound.sampleRate
            at += count
            val done = at == sound.samples.size
            codec.queueInputBuffer(index, 0, count * 2, micros, if (done) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
            done
        }
    }

    private fun encodePictures(
        count: Int, fill: (Int, Image) -> Unit, onFormat: (MediaFormat) -> Unit, onData: (ByteBuffer, MediaCodec.BufferInfo) -> Unit,
    ) {
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, 1_500_000) // the picture hardly moves, and not everyone has fast internet
            setInteger(MediaFormat.KEY_FRAME_RATE, FRAMES_PER_SECOND)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT709)
            setInteger(MediaFormat.KEY_COLOR_RANGE, MediaFormat.COLOR_RANGE_LIMITED)
            setInteger(MediaFormat.KEY_COLOR_TRANSFER, MediaFormat.COLOR_TRANSFER_SDR_VIDEO)
        }
        var frame = 0
        encode(format, onFormat, onData) { codec, index ->
            val micros = frame * 1_000_000L / FRAMES_PER_SECOND
            val done = frame == count
            if (done) {
                codec.queueInputBuffer(index, 0, 0, micros, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            } else {
                fill(frame, checkNotNull(codec.getInputImage(index)) { "The encoder takes no pictures" })
                codec.queueInputBuffer(index, 0, width * height * 3 / 2, micros, 0)
                frame++
            }
            done
        }
    }

    /** @param feed fills an input buffer and returns true if it was the last one */
    private fun encode(
        format: MediaFormat,
        onFormat: (MediaFormat) -> Unit,
        onData: (ByteBuffer, MediaCodec.BufferInfo) -> Unit,
        feed: (MediaCodec, Int) -> Boolean,
    ) {
        val codec = MediaCodec.createEncoderByType(format.getString(MediaFormat.KEY_MIME)!!)
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            val info = MediaCodec.BufferInfo()
            var fed = false
            while (true) {
                if (!fed) {
                    val index = codec.dequeueInputBuffer(WAIT_MICROS)
                    if (index >= 0) fed = feed(codec, index)
                }
                val index = codec.dequeueOutputBuffer(info, if (fed) WAIT_MICROS else 0)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) onFormat(codec.outputFormat)
                if (index < 0) continue
                // The first buffer only describes the format, which the file already has from onFormat
                if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                    val data = codec.getOutputBuffer(index)!!
                    data.position(info.offset).limit(info.offset + info.size)
                    onData(data, info)
                }
                codec.releaseOutputBuffer(index, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
            }
        } finally {
            codec.release()
        }
    }

    /** RGB to BT.709, in whole numbers because this runs for every pixel. */
    private fun convert(pixels: IntArray) {
        var at = 0
        var half = 0
        for (row in 0 until height) {
            for (column in 0 until width) {
                val pixel = pixels[at]
                val r = pixel shr 16 and 0xFF
                val g = pixel shr 8 and 0xFF
                val b = pixel and 0xFF
                brightness[at++] = ((47 * r + 157 * g + 16 * b + 128 shr 8) + 16).toByte()
                if (row and 1 == 0 && column and 1 == 0) {
                    blue[half] = ((-26 * r - 86 * g + 112 * b + 128 shr 8) + 128).toByte()
                    red[half++] = ((112 * r - 102 * g - 10 * b + 128 shr 8) + 128).toByte()
                }
            }
        }
    }

    private fun copyTo(image: Image) {
        copy(brightness, width, image.planes[0])
        copy(blue, width / 2, image.planes[1])
        copy(red, width / 2, image.planes[2])
    }

    /** Phones lay out the colors differently: each on its own, or the two taking turns. */
    private fun copy(from: ByteArray, rowLength: Int, plane: Image.Plane) {
        val to = plane.buffer
        val start = to.position()
        val step = plane.pixelStride
        for (row in 0 until from.size / rowLength) {
            val rowStart = start + row * plane.rowStride
            if (step == 1) {
                to.position(rowStart)
                to.put(from, row * rowLength, rowLength)
            } else {
                for (i in 0 until rowLength) to.put(rowStart + i * step, from[row * rowLength + i])
            }
        }
    }

    private companion object {
        const val FRAMES_PER_SECOND = 30
        const val WAIT_MICROS = 10_000L
    }
}
