package io.github.tnewman.shipalarm.app.audio

import android.content.res.AssetManager
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
        .setAudioAttributes(soundAttributes)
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

/** Reads the sounds off the main thread, then makes a player for each. */
suspend fun loadLoopPlayers(assets: AssetManager): Map<Sound, Player> {
    val wavs = withContext(Dispatchers.IO) {
        Sound.entries.associateWith { sound ->
            WavFile.parse(assets.open(sound.asset).use { it.readBytes() })
        }
    }
    // No suspension from here on, so cancellation cannot leak a track.
    return wavs.mapValues { (_, wav) -> LoopPlayer(wav) }
}
