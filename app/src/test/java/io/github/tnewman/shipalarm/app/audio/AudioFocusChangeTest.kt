package io.github.tnewman.shipalarm.app.audio

import android.media.AudioManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AudioFocusChangeTest {
    private val reported = mutableListOf<String>()
    private val listener = object : AudioFocus.Listener {
        override fun onFocusGained() {
            reported += "gained"
        }

        override fun onFocusLostTemporarily() {
            reported += "lost for now"
        }

        override fun onFocusLost() {
            reported += "lost"
        }
    }

    private fun report(change: Int) = AndroidAudioFocus.report(change, listener)

    @Test
    fun aCallIsATemporaryLossFollowedByAGain() {
        report(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        report(AudioManager.AUDIOFOCUS_GAIN)
        assertEquals(listOf("lost for now", "gained"), reported)
    }

    @Test
    fun musicElsewhereIsAPermanentLoss() {
        report(AudioManager.AUDIOFOCUS_LOSS)
        assertEquals(listOf("lost"), reported)
    }

    @Test
    fun aRequestToLowerTheVolumeIsLeftToTheSystem() {
        report(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        assertEquals(emptyList<String>(), reported)
    }
}
