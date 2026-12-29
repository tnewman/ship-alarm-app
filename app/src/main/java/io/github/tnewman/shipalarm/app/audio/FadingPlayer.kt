package io.github.tnewman.shipalarm.app.audio

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long a sound takes to die away when stopped. */
const val FADE_MILLIS = 40L

/** The fade, plus time for the audio still queued to reach the speaker. */
const val HALT_DELAY_MILLIS = FADE_MILLIS + 40L

/** The operations on a looping audio track. */
interface Loop {
    /** Starts from the beginning of the sound, at full volume. */
    fun play()

    /** Starts lowering the volume to silence over [FADE_MILLIS]. */
    fun fadeOut()

    /** Stops the track at once, and restores full volume. */
    fun halt()

    fun release()
}

/**
 * Fades a [loop] out before halting it, because cutting a waveform off
 * mid-swing is heard as a click. The [scope] must outlive the player's owner,
 * so that a fade begun as the app closes still finishes.
 */
class FadingPlayer(private val loop: Loop, private val scope: CoroutineScope) : Player {
    private var fading: Job? = null

    override fun start() {
        fading?.let {
            if (it.isActive) {
                it.cancel()
                loop.halt()
            }
        }
        loop.play()
    }

    override fun stop() {
        loop.fadeOut()
        fading = scope.launch {
            delay(HALT_DELAY_MILLIS)
            loop.halt()
        }
    }

    override fun release() {
        val fade = fading
        if (fade?.isActive == true) {
            scope.launch {
                fade.join()
                loop.release()
            }
        } else {
            loop.release()
        }
    }
}
