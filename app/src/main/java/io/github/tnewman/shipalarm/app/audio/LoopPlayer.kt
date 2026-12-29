package io.github.tnewman.shipalarm.app.audio

import android.content.res.AssetManager
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.VolumeShaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.withContext

/** Something that can loop one sound. */
interface Player {
    /** Starts looping from the beginning of the sound. */
    fun start()

    /** Silences the sound, fading out too quickly to seem delayed. */
    fun stop()

    fun release()
}

private val fadeToSilence = VolumeShaper.Configuration.Builder()
    .setDuration(FADE_MILLIS)
    .setCurve(floatArrayOf(0f, 1f), floatArrayOf(1f, 0f))
    .setInterpolatorType(VolumeShaper.Configuration.INTERPOLATOR_TYPE_LINEAR)
    .build()

/**
 * Loops a sound held entirely in an [AudioTrack], which repeats it at exact
 * sample positions, so there is no gap at the loop point.
 */
class TrackLoop(wav: WavFile) : Loop {
    private val frames = wav.frames
    private var fade: VolumeShaper? = null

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

    override fun play() {
        track.reloadStaticData() // rewind
        track.setLoopPoints(0, frames, -1) // -1 repeats forever
        track.play()
    }

    override fun fadeOut() {
        fade = track.createVolumeShaper(fadeToSilence).apply {
            apply(VolumeShaper.Operation.PLAY)
        }
    }

    override fun halt() {
        track.pause() // unlike stop(), takes effect at once
        track.stop()
        fade?.close() // back to full volume
        fade = null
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
    // Not the view model's scope, which is cancelled before its players are released.
    val scope = MainScope()
    return wavs.mapValues { (_, wav) -> FadingPlayer(TrackLoop(wav), scope) }
}
