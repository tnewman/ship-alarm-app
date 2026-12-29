package com.shipalarm.app.audio

/** The three sounds, in the order their columns appear on the panel. */
enum class Sound(val asset: String) {
    RING("ring.wav"),
    ALARM("alarm.wav"),
    THUNK("thunk.wav"),
}
