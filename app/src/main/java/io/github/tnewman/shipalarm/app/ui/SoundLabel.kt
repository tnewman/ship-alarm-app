package io.github.tnewman.shipalarm.app.ui

import androidx.annotation.StringRes
import io.github.tnewman.shipalarm.app.R
import io.github.tnewman.shipalarm.app.audio.Sound

/** The name of a sound as shown on the panel. */
@get:StringRes
internal val Sound.label: Int
    get() = when (this) {
        Sound.RING -> R.string.sound_ring
        Sound.BUZZ -> R.string.sound_buzz
        Sound.THUNK -> R.string.sound_thunk
    }
