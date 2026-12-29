package com.shipalarm.app.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shipalarm.app.audio.FakeAudioFocus
import com.shipalarm.app.audio.FakePlayer
import com.shipalarm.app.audio.Player
import com.shipalarm.app.audio.Sound
import com.shipalarm.app.audio.SoundBoard
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AlarmViewModelTest {
    private val players = Sound.entries.associateWith { FakePlayer() }
    private val focus = FakeAudioFocus()
    private val savedState = SavedStateHandle()
    private val model by lazy { model(savedState) }

    private fun model(
        savedState: SavedStateHandle,
        loadPlayers: suspend () -> Map<Sound, Player> = { players },
    ) = AlarmViewModel(savedState, SoundBoard(focus, loadPlayers))

    private fun playing() = Sound.entries.filter { players.getValue(it).playing }.toSet()

    private val switchedOn get() = model.uiState.value.switchedOn

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun show() = model.setVisible(true)

    @Test
    fun soundPlaysWhenExactlyOneOfSwitchAndButtonIsActive() {
        show()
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
        show()
        model.setSwitch(Sound.RING, true)
        model.setSwitch(Sound.ALARM, true)
        model.setHeld(Sound.RING, true)
        assertEquals(setOf(Sound.ALARM), playing())
        model.setHeld(Sound.THUNK, true)
        assertEquals(setOf(Sound.ALARM, Sound.THUNK), playing())
    }

    @Test
    fun switchingOffUnderAHeldButtonStartsTheSound() {
        show()
        model.setSwitch(Sound.RING, true)
        model.setHeld(Sound.RING, true)
        model.setSwitch(Sound.RING, false)
        assertEquals(setOf(Sound.RING), playing())
    }

    @Test
    fun hidingSilencesAndShowingResumesSwitches() {
        show()
        model.setSwitch(Sound.RING, true)
        model.setHeld(Sound.ALARM, true)

        model.setVisible(false)
        assertEquals(emptySet<Sound>(), playing())
        assertFalse(focus.held)
        model.setHeld(Sound.ALARM, false) // the late release of a cancelled gesture

        model.setVisible(true)
        assertEquals(setOf(Sound.RING), playing())
        assertTrue(focus.held)
    }

    @Test
    fun showingAgainDoesNotRestartAPlayingSound() {
        show()
        model.setSwitch(Sound.RING, true)
        model.setVisible(true)
        assertEquals(1, players.getValue(Sound.RING).starts)
    }

    @Test
    fun focusIsHeldOnlyWhileAControlIsActive() {
        show()
        assertEquals(0, focus.requests)
        model.setSwitch(Sound.RING, true)
        assertTrue(focus.held)
        model.setHeld(Sound.RING, true) // silent, but still active
        assertTrue(focus.held)
        model.setSwitch(Sound.RING, false)
        model.setHeld(Sound.RING, false)
        assertFalse(focus.held)
    }

    @Test
    fun refusedFocusLeavesTheControlsOff() {
        show()
        focus.grant = false
        model.setSwitch(Sound.RING, true)
        model.setHeld(Sound.ALARM, true)
        assertEquals(AlarmUiState(), model.uiState.value)
        assertEquals(emptySet<Sound>(), playing())
    }

    @Test
    fun temporaryLossSilencesUntilFocusReturns() {
        show()
        model.setSwitch(Sound.RING, true)

        focus.listener.onFocusLostTemporarily()
        assertEquals(emptySet<Sound>(), playing())
        assertEquals(setOf(Sound.RING), switchedOn)

        focus.listener.onFocusGained()
        assertEquals(setOf(Sound.RING), playing())
    }

    @Test
    fun aNewInputDuringATemporaryLossAsksForFocusAgain() {
        show()
        model.setSwitch(Sound.RING, true)
        focus.listener.onFocusLostTemporarily()

        focus.grant = false
        model.setSwitch(Sound.ALARM, true)
        assertEquals(setOf(Sound.RING), switchedOn)

        focus.grant = true
        model.setSwitch(Sound.ALARM, true)
        assertEquals(setOf(Sound.RING, Sound.ALARM), playing())
    }

    @Test
    fun permanentLossFlipsEverythingOff() {
        show()
        model.setSwitch(Sound.RING, true)
        model.setHeld(Sound.ALARM, true)

        focus.listener.onFocusLost()
        assertEquals(AlarmUiState(), model.uiState.value)
        assertEquals(emptySet<Sound>(), playing())
        assertFalse(focus.held)
    }

    @Test
    fun switchesFlipOffIfFocusIsRefusedOnReturning() {
        show()
        model.setSwitch(Sound.RING, true)
        model.setVisible(false)

        focus.grant = false
        model.setVisible(true)
        assertEquals(emptySet<Sound>(), switchedOn)
        assertEquals(emptySet<Sound>(), playing())
    }

    @Test
    fun switchesSurviveProcessDeathButButtonsDoNot() {
        show()
        model.setSwitch(Sound.RING, true)
        model.setHeld(Sound.ALARM, true)
        val names = savedState.get<ArrayList<String>>(AlarmViewModel.SWITCHED_ON)

        val restored = model(SavedStateHandle(mapOf(AlarmViewModel.SWITCHED_ON to names)))
        assertEquals(AlarmUiState(switchedOn = setOf(Sound.RING)), restored.uiState.value)
    }

    @Test
    fun unknownSavedSoundsAreIgnored() {
        val saved = SavedStateHandle(
            mapOf(AlarmViewModel.SWITCHED_ON to arrayListOf("GONG", "THUNK"))
        )
        assertEquals(setOf(Sound.THUNK), model(saved).uiState.value.switchedOn)
    }

    @Test
    fun inputBeforeTheSoundsLoadPlaysOnceTheyHave() {
        val loading = CompletableDeferred<Map<Sound, Player>>()
        val model = model(savedState) { loading.await() }
        model.setVisible(true)
        model.setSwitch(Sound.RING, true)
        model.setHeld(Sound.THUNK, true)
        assertEquals(emptySet<Sound>(), playing())

        loading.complete(players)
        assertEquals(setOf(Sound.RING, Sound.THUNK), playing())
    }

    @Test
    fun clearingReleasesEveryPlayerAndFocus() {
        val store = ViewModelStore()
        val factory = viewModelFactory { initializer { model } }
        ViewModelProvider.create(store, factory)[AlarmViewModel::class]
        show()
        model.setSwitch(Sound.RING, true)

        store.clear()
        assertEquals(Sound.entries.size, players.values.count { it.released })
        assertFalse(focus.held)
    }
}
