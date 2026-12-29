package com.shipalarm.app.ui

import androidx.annotation.StringRes
import com.shipalarm.app.R
import com.shipalarm.app.audio.Sound

/** The name of a sound as shown on the panel. */
@get:StringRes
internal val Sound.label: Int
    get() = when (this) {
        Sound.RING -> R.string.sound_ring
        Sound.ALARM -> R.string.sound_alarm
        Sound.THUNK -> R.string.sound_thunk
    }
