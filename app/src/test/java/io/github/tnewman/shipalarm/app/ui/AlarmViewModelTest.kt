package io.github.tnewman.shipalarm.app.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.tnewman.shipalarm.app.audio.FakeAudioFocus
import io.github.tnewman.shipalarm.app.audio.FakePlayer
import io.github.tnewman.shipalarm.app.audio.Player
import io.github.tnewman.shipalarm.app.audio.Sound
import io.github.tnewman.shipalarm.app.audio.SoundBoard
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

@OptIn(ExperimentalCoroutinesApi::class)
class AlarmViewModelTest {
    private val players = Sound.entries.associateWith { FakePlayer() }
    private val phone = FakeAudioFocus()
    private val model by lazy { model() }

    private fun model(loadPlayers: suspend () -> Map<Sound, Player> = { players }) =
        AlarmViewModel(SoundBoard(phone, loadPlayers))

    private val switchedOn get() = model.uiState.value.switchedOn

    private fun assertHearing(vararg sounds: Sound) = assertEquals(
        sounds.toSet(),
        Sound.entries.filter { players.getValue(it).playing }.toSet(),
    )

    @BeforeEach
    fun openTheApp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        model.onShown()
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @ParameterizedTest
    @EnumSource
    fun aButtonPlaysItsSoundWhileHeld(sound: Sound) {
        model.setHeld(sound, true)
        assertHearing(sound)
        model.setHeld(sound, false)
        assertHearing()
    }

    @ParameterizedTest
    @EnumSource
    fun aSwitchPlaysItsSoundWhileOn(sound: Sound) {
        model.setSwitch(sound, true)
        assertHearing(sound)
        model.setSwitch(sound, false)
        assertHearing()
    }

    @ParameterizedTest
    @EnumSource
    fun aButtonSilencesItsSwitchedOnSound(sound: Sound) {
        model.setSwitch(sound, true)
        model.setHeld(sound, true)
        assertHearing()
        model.setHeld(sound, false)
        assertHearing(sound)
    }

    @ParameterizedTest
    @EnumSource
    fun switchingOffUnderAHeldButtonPlaysItsSound(sound: Sound) {
        model.setSwitch(sound, true)
        model.setHeld(sound, true)
        model.setSwitch(sound, false)
        assertHearing(sound)
    }

    @ParameterizedTest
    @EnumSource
    fun aSoundIsOnWhenExactlyOneOfItsControlsIs(sound: Sound) {
        fun assertOn(on: Boolean) =
            assertEquals(if (on) setOf(sound) else emptySet(), model.uiState.value.sounding)

        assertOn(false)
        model.setSwitch(sound, true)
        assertOn(true)
        model.setHeld(sound, true)
        assertOn(false)
        model.setSwitch(sound, false)
        assertOn(true)
    }

    @Test
    fun aButtonSilencesOnlyItsOwnSound() {
        model.setSwitch(Sound.RING, true)
        model.setSwitch(Sound.BUZZ, true)
        model.setHeld(Sound.RING, true)
        model.setHeld(Sound.THUNK, true)
        assertHearing(Sound.BUZZ, Sound.THUNK)
    }

    @Test
    fun closingAndReopeningTheAppTurnsEverythingOff() {
        model.setSwitch(Sound.RING, true)
        model.setHeld(Sound.BUZZ, true)

        model.onHidden(rotating = false)
        assertEquals(AlarmUiState(), model.uiState.value)
        assertHearing()
        assertFalse(phone.held)
        model.setHeld(Sound.BUZZ, false) // the late release of a cancelled gesture

        model.onShown()
        assertEquals(AlarmUiState(), model.uiState.value)
        assertHearing()
    }

    @Test
    fun controlsStayOffWhileTheAppIsClosed() {
        model.onHidden(rotating = false)
        model.setSwitch(Sound.RING, true)
        model.setHeld(Sound.BUZZ, true)
        assertEquals(AlarmUiState(), model.uiState.value)
        assertHearing()
        assertFalse(phone.held)
    }

    @Test
    fun rotatingDoesNotInterruptASound() {
        model.setSwitch(Sound.RING, true)

        // The activity is hidden and shown again.
        model.onHidden(rotating = true)
        assertHearing(Sound.RING)
        model.onShown()
        assertHearing(Sound.RING)
        assertEquals(setOf(Sound.RING), switchedOn)
        assertEquals(1, players.getValue(Sound.RING).starts)
    }

    @Test
    fun soundsPlayTogetherAndStoppingOneLeavesTheOthers() {
        Sound.entries.forEach { model.setSwitch(it, true) }
        assertHearing(Sound.RING, Sound.BUZZ, Sound.THUNK)

        model.setSwitch(Sound.BUZZ, false)
        assertHearing(Sound.RING, Sound.THUNK)
    }

    @Test
    fun otherAppsGetTheAudioBackOnceEverythingIsOff() {
        assertFalse(phone.held)
        model.setSwitch(Sound.RING, true)
        model.setHeld(Sound.RING, true) // silent, but still in use
        assertTrue(phone.held)
        model.setSwitch(Sound.RING, false)
        model.setHeld(Sound.RING, false)
        assertFalse(phone.held)
    }

    @Test
    fun aCallPausesTheSoundUntilItEnds() {
        model.setSwitch(Sound.RING, true)

        phone.callStarts()
        assertHearing()
        assertEquals(setOf(Sound.RING), switchedOn)

        phone.callEnds()
        assertHearing(Sound.RING)
    }

    @Test
    fun controlsStayOffIfUsedDuringACall() {
        phone.callStarts()
        model.setSwitch(Sound.RING, true)
        model.setHeld(Sound.BUZZ, true)
        assertEquals(AlarmUiState(), model.uiState.value)
        assertHearing()
    }

    @Test
    fun anotherAppTakingOverTurnsEverythingOff() {
        model.setSwitch(Sound.RING, true)
        model.setHeld(Sound.BUZZ, true)

        phone.anotherAppTakesOver()
        assertEquals(AlarmUiState(), model.uiState.value)
        assertHearing()
        assertFalse(phone.held)
    }

    @Test
    fun controlsUsedBeforeTheSoundsLoadPlayOnceTheyHave() {
        val loading = CompletableDeferred<Map<Sound, Player>>()
        val model = model { loading.await() }
        model.onShown()
        model.setSwitch(Sound.RING, true)
        model.setHeld(Sound.THUNK, true)
        assertHearing()

        loading.complete(players)
        assertHearing(Sound.RING, Sound.THUNK)
    }

    @Test
    fun closingTheAppReleasesThePlayersAndTheAudio() {
        val store = ViewModelStore()
        val factory = viewModelFactory { initializer { model } }
        ViewModelProvider.create(store, factory)[AlarmViewModel::class]
        model.setSwitch(Sound.RING, true)

        store.clear()
        assertEquals(Sound.entries.size, players.values.count { it.released })
        assertFalse(phone.held)
    }
}
