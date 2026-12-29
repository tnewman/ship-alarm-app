package com.shipalarm.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

/**
 * The state of the panel. A sound plays while the app is visible and either its
 * switch is on or its button is held, but not both.
 */
class AlarmViewModel(private val players: Map<Sound, Player>) : ViewModel() {
    var switchedOn by mutableStateOf(emptySet<Sound>())
        private set
    var held by mutableStateOf(emptySet<Sound>())
        private set

    private var visible = false
    private val playing = mutableSetOf<Sound>()

    fun setSwitch(sound: Sound, on: Boolean) {
        switchedOn = if (on) switchedOn + sound else switchedOn - sound
        update(sound)
    }

    fun setHeld(sound: Sound, down: Boolean) {
        held = if (down) held + sound else held - sound
        update(sound)
    }

    fun setVisible(visible: Boolean) {
        this.visible = visible
        // No button stays held, by finger or latch, once the app is hidden.
        if (!visible) held = emptySet()
        Sound.entries.forEach(::update)
    }

    private fun update(sound: Sound) {
        val shouldPlay = visible && ((sound in switchedOn) != (sound in held))
        if (shouldPlay && playing.add(sound)) {
            players.getValue(sound).start()
        } else if (!shouldPlay && playing.remove(sound)) {
            players.getValue(sound).stop()
        }
    }

    public override fun onCleared() {
        players.values.forEach(Player::release)
    }
}
