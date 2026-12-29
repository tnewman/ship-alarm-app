package com.shipalarm.app.audio

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundBoardTest {
    private val players = Sound.entries.associateWith { FakePlayer() }
    private val focus = FakeAudioFocus()
    private val board = SoundBoard(focus) { players }

    private fun playing() = Sound.entries.filter { players.getValue(it).playing }.toSet()

    @Test
    fun isSilentWithoutFocus() = runTest {
        board.load()
        board.play(setOf(Sound.RING))
        assertEquals(emptySet<Sound>(), playing())

        focus.grant = false
        assertFalse(board.requestFocus())
        assertEquals(emptySet<Sound>(), playing())
    }

    @Test
    fun playsWhatWasAskedForOnceLoaded() = runTest {
        assertTrue(board.requestFocus())
        board.play(setOf(Sound.RING, Sound.THUNK))
        assertEquals(emptySet<Sound>(), playing())

        board.load()
        assertEquals(setOf(Sound.RING, Sound.THUNK), playing())
    }

    @Test
    fun abandoningFocusSilences() = runTest {
        board.load()
        board.requestFocus()
        board.play(setOf(Sound.ALARM))

        board.abandonFocus()
        assertEquals(emptySet<Sound>(), playing())
        assertFalse(focus.held)
    }

    @Test
    fun pausesForATemporaryLoss() = runTest {
        board.load()
        board.requestFocus()
        board.play(setOf(Sound.RING))

        focus.listener.onFocusLostTemporarily()
        assertEquals(emptySet<Sound>(), playing())
        focus.listener.onFocusGained()
        assertEquals(setOf(Sound.RING), playing())
    }

    @Test
    fun reportsAPermanentLoss() = runTest {
        var losses = 0
        board.onFocusLost = { losses++ }
        board.requestFocus()

        focus.listener.onFocusLost()
        assertEquals(1, losses)
    }

    @Test
    fun releaseFreesEveryPlayerAndFocus() = runTest {
        board.load()
        board.requestFocus()
        board.play(setOf(Sound.RING))

        board.release()
        assertEquals(Sound.entries.size, players.values.count { it.released })
        assertEquals(emptySet<Sound>(), playing())
        assertFalse(focus.held)
    }
}
