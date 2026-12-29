package io.github.tnewman.shipalarm.app.audio

/** Permission from the system to be heard over other apps. */
interface AudioFocus {
    interface Listener {
        /** Focus has returned after a temporary loss. */
        fun onFocusGained()

        /** Something else, such as a call, needs to be heard for now. */
        fun onFocusLostTemporarily()

        /** Another app took over, or the headphones came unplugged. */
        fun onFocusLost()
    }

    /** Asks for focus, and reports whether it was granted. */
    fun request(listener: Listener): Boolean

    /** Gives focus back. No more changes are reported after this. */
    fun abandon()
}
