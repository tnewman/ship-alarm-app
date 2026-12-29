package io.github.tnewman.shipalarm.app.audio

/** The three sounds, in the order their columns appear on the panel. */
enum class Sound(val asset: String) {
    RING("ring.wav"),
    BUZZ("buzz.wav"),
    THUNK("thunk.wav"),
}
