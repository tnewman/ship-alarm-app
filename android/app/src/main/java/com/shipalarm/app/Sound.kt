package com.shipalarm.app

/** The three sounds, in the order their columns appear on the panel. */
enum class Sound(val label: String, val asset: String) {
    RING("RING", "ring.wav"),
    ALARM("ALARM", "alarm.wav"),
    THUNK("THUNK", "thunk.wav"),
}
