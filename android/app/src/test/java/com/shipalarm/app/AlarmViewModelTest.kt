package com.shipalarm.app

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class AlarmViewModelTest {
    private class FakePlayer : Player {
        var playing = false
        var starts = 0
        var released = false

        override fun start() {
            check(!playing) { "started twice" }
            playing = true
            starts++
        }

        override fun stop() {
            check(playing) { "stopped while silent" }
            playing = false
        }

        override fun release() {
            released = true
        }
    }

    private val players = Sound.entries.associateWith { FakePlayer() }
    private val model = AlarmViewModel(players)

    private fun playing() = Sound.entries.filter { players.getValue(it).playing }.toSet()

    @Before
    fun show() = model.setVisible(true)

    @Test
    fun soundPlaysWhenExactlyOneOfSwitchAndButtonIsActive() {
        for (sound in Sound.entries) {
            model.setHeld(sound, true)
            assertEquals(setOf(sound), playing())
            model.setHeld(sound, false)
            assertEquals(emptySet<Sound>(), playing())

            model.setSwitch(sound, true)
            assertEquals(setOf(sound), playing())
            model.setHeld(sound, true)
            assertEquals(emptySet<Sound>(), playing())
            model.setHeld(sound, false)
            assertEquals(setOf(sound), playing())
            model.setSwitch(sound, false)
            assertEquals(emptySet<Sound>(), playing())
        }
    }

    @Test
    fun buttonSuppressesOnlyItsOwnSound() {
        model.setSwitch(Sound.RING, true)
        model.setSwitch(Sound.ALARM, true)
        model.setHeld(Sound.RING, true)
        assertEquals(setOf(Sound.ALARM), playing())
        model.setHeld(Sound.THUNK, true)
        assertEquals(setOf(Sound.ALARM, Sound.THUNK), playing())
    }

    @Test
    fun switchingOffUnderAHeldButtonStartsTheSound() {
        model.setSwitch(Sound.RING, true)
        model.setHeld(Sound.RING, true)
        model.setSwitch(Sound.RING, false)
        assertEquals(setOf(Sound.RING), playing())
    }

    @Test
    fun hidingSilencesAndShowingResumesSwitches() {
        model.setSwitch(Sound.RING, true)
        model.setHeld(Sound.ALARM, true)

        model.setVisible(false)
        assertEquals(emptySet<Sound>(), playing())
        model.setHeld(Sound.ALARM, false) // the late release of a cancelled gesture

        model.setVisible(true)
        assertEquals(setOf(Sound.RING), playing())
    }

    @Test
    fun showingAgainDoesNotRestartAPlayingSound() {
        model.setSwitch(Sound.RING, true)
        model.setVisible(true)
        assertEquals(1, players.getValue(Sound.RING).starts)
    }

    @Test
    fun clearingReleasesEveryPlayer() {
        model.onCleared()
        assertEquals(Sound.entries.size, players.values.count { it.released })
    }
}
