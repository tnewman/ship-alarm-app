package com.shipalarm.app

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack

/** Something that can loop one sound. */
interface Player {
    /** Starts looping from the beginning of the sound. */
    fun start()

    /** Silences the sound immediately. */
    fun stop()

    fun release()
}

/**
 * Loops a sound held entirely in an [AudioTrack], which repeats it at exact
 * sample positions, so there is no gap at the loop point.
 */
class LoopPlayer(wav: WavFile) : Player {
    private val frames = wav.frames

    private val track = AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .setAudioFormat(
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(wav.sampleRate)
                .setChannelMask(
                    if (wav.channels == 1) AudioFormat.CHANNEL_OUT_MONO
                    else AudioFormat.CHANNEL_OUT_STEREO
                )
                .build()
        )
        .setTransferMode(AudioTrack.MODE_STATIC)
        .setBufferSizeInBytes(wav.pcm.size)
        .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        .build()
        .apply { write(wav.pcm, 0, wav.pcm.size) }

    override fun start() {
        track.reloadStaticData() // rewind
        track.setLoopPoints(0, frames, -1) // -1 repeats forever
        track.play()
    }

    override fun stop() {
        track.pause() // unlike stop(), takes effect at once
        track.stop()
    }

    override fun release() = track.release()
}
