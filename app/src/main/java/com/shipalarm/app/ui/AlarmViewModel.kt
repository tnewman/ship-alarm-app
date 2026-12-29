package com.shipalarm.app.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shipalarm.app.audio.AndroidAudioFocus
import com.shipalarm.app.audio.Sound
import com.shipalarm.app.audio.SoundBoard
import com.shipalarm.app.audio.loadLoopPlayers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The positions of the panel's switches and buttons. */
data class AlarmUiState(
    val switchedOn: Set<Sound> = emptySet(),
    val held: Set<Sound> = emptySet(),
) {
    /** Whether any control is on, even if the two of a sound cancel out. */
    val isActive: Boolean get() = switchedOn.isNotEmpty() || held.isNotEmpty()
}

/**
 * Runs the panel. A sound plays while the app is visible and either its switch
 * is on or its button is held, but not both, as far as audio focus allows.
 * Switches are kept if the system kills the process.
 */
class AlarmViewModel(
    private val savedState: SavedStateHandle,
    private val soundBoard: SoundBoard,
) : ViewModel() {
    private val state = MutableStateFlow(AlarmUiState(switchedOn = restoreSwitches()))
    val uiState: StateFlow<AlarmUiState> = state.asStateFlow()

    private var visible = false

    init {
        soundBoard.onFocusLost = { show(AlarmUiState()) }
        viewModelScope.launch { soundBoard.load() }
    }

    fun setSwitch(sound: Sound, on: Boolean) {
        // Refused focus, such as during a call, leaves the switch off.
        if (on && visible && !soundBoard.requestFocus()) return
        val switches = state.value.switchedOn
        show(state.value.copy(switchedOn = if (on) switches + sound else switches - sound))
    }

    fun setHeld(sound: Sound, down: Boolean) {
        if (down && visible && !soundBoard.requestFocus()) return
        val held = state.value.held
        show(state.value.copy(held = if (down) held + sound else held - sound))
    }

    fun onShown() = setVisible(true)

    /** Rotating restarts the activity but should not interrupt the sound. */
    fun onHidden(rotating: Boolean) {
        if (!rotating) setVisible(false)
    }

    private fun setVisible(visible: Boolean) {
        this.visible = visible
        var next = state.value
        // No button stays held, by finger or latch, once the app is hidden.
        if (!visible) next = next.copy(held = emptySet())
        if (visible && next.isActive && !soundBoard.requestFocus()) next = AlarmUiState()
        show(next)
    }

    override fun onCleared() = soundBoard.release()

    private fun show(next: AlarmUiState) {
        state.value = next
        savedState[SWITCHED_ON] = ArrayList(next.switchedOn.map { it.name })
        // A sound plays if exactly one of its switch and button is on.
        val on = next.switchedOn + next.held - next.switchedOn.intersect(next.held)
        soundBoard.play(if (visible) on else emptySet())
        if (!visible || !next.isActive) soundBoard.abandonFocus()
    }

    private fun restoreSwitches(): Set<Sound> {
        val names = savedState.get<ArrayList<String>>(SWITCHED_ON).orEmpty()
        return Sound.entries.filter { it.name in names }.toSet()
    }

    companion object {
        private const val SWITCHED_ON = "switchedOn"

        val Factory = viewModelFactory {
            initializer {
                val application = checkNotNull(this[APPLICATION_KEY])
                AlarmViewModel(
                    savedState = createSavedStateHandle(),
                    soundBoard = SoundBoard(AndroidAudioFocus(application)) {
                        loadLoopPlayers(application.assets)
                    },
                )
            }
        }
    }
}
