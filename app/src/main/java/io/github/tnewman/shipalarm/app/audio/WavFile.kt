package io.github.tnewman.shipalarm.app.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** A 16-bit PCM WAV file. [pcm] holds the little-endian samples of all channels. */
class WavFile(val sampleRate: Int, val channels: Int, val pcm: ByteArray) {
    /** Number of sample frames; a frame is one sample for each channel. */
    val frames: Int get() = pcm.size / (channels * BYTES_PER_SAMPLE)

    companion object {
        private const val BYTES_PER_SAMPLE = 2
        private const val PCM_FORMAT = 1

        fun parse(bytes: ByteArray): WavFile {
            val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            require(buffer.remaining() >= 12 && buffer.tag() == "RIFF") { "Not a RIFF file" }
            buffer.int // size of the rest of the file
            require(buffer.tag() == "WAVE") { "Not a WAVE file" }

            var sampleRate = 0
            var channels = 0
            while (buffer.remaining() >= 8) {
                val id = buffer.tag()
                val size = buffer.int
                require(size >= 0 && size <= buffer.remaining()) { "Truncated $id chunk" }
                val next = buffer.position() + size + (size and 1) // chunks are word aligned
                when (id) {
                    "fmt " -> {
                        require(buffer.short.toInt() == PCM_FORMAT) { "Not PCM audio" }
                        channels = buffer.short.toInt()
                        sampleRate = buffer.int
                        buffer.int // bytes per second
                        buffer.short // block alignment
                        require(buffer.short.toInt() == 16) { "Not 16-bit audio" }
                    }

                    "data" -> {
                        require(channels > 0) { "Data before format" }
                        val start = buffer.position()
                        return WavFile(sampleRate, channels, bytes.copyOfRange(start, start + size))
                    }
                }
                buffer.position(minOf(next, buffer.limit()))
            }
            throw IllegalArgumentException("No data chunk")
        }

        private fun ByteBuffer.tag(): String =
            String(ByteArray(4).also { get(it) }, Charsets.US_ASCII)
    }
}
