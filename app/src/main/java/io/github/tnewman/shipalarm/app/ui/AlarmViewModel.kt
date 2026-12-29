package io.github.tnewman.shipalarm.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.tnewman.shipalarm.app.audio.AndroidAudioFocus
import io.github.tnewman.shipalarm.app.audio.Sound
import io.github.tnewman.shipalarm.app.audio.SoundBoard
import io.github.tnewman.shipalarm.app.audio.loadLoopPlayers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The positions of the panel's switches and buttons. */
data class AlarmUiState(
    val switchedOn: Set<Sound> = emptySet(),
    val held: Set<Sound> = emptySet(),
) {
    /** The sounds that are on: exactly one of the switch and button is. */
    val sounding: Set<Sound> get() = switchedOn + held - switchedOn.intersect(held)

    /** Whether any control is on, even if the two of a sound cancel out. */
    val isActive: Boolean get() = switchedOn.isNotEmpty() || held.isNotEmpty()
}

/**
 * Runs the panel. A sound plays while the app is visible and either its switch
 * is on or its button is held, but not both, as far as audio focus allows.
 * Closing the app turns everything off.
 */
class AlarmViewModel(private val soundBoard: SoundBoard) : ViewModel() {
    private val state = MutableStateFlow(AlarmUiState())
    val uiState: StateFlow<AlarmUiState> = state.asStateFlow()

    private var visible = false

    init {
        soundBoard.onFocusLost = { show(AlarmUiState()) }
        viewModelScope.launch { soundBoard.load() }
    }

    fun setSwitch(sound: Sound, on: Boolean) {
        // Refused focus, such as during a call, leaves the switch off.
        if (on && (!visible || !soundBoard.requestFocus())) return
        val switches = state.value.switchedOn
        show(state.value.copy(switchedOn = if (on) switches + sound else switches - sound))
    }

    fun setHeld(sound: Sound, down: Boolean) {
        if (down && (!visible || !soundBoard.requestFocus())) return
        val held = state.value.held
        show(state.value.copy(held = if (down) held + sound else held - sound))
    }

    fun onShown() {
        visible = true
    }

    /** Closing the app turns everything off; rotating it changes nothing. */
    fun onHidden(rotating: Boolean) {
        if (rotating) return
        visible = false
        show(AlarmUiState())
    }

    override fun onCleared() = soundBoard.release()

    private fun show(next: AlarmUiState) {
        state.value = next
        soundBoard.play(next.sounding)
        if (!next.isActive) soundBoard.abandonFocus()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = checkNotNull(this[APPLICATION_KEY])
                AlarmViewModel(
                    SoundBoard(AndroidAudioFocus(application)) {
                        loadLoopPlayers(application.assets)
                    },
                )
            }
        }
    }
}
