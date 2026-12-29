package io.github.tnewman.shipalarm.app.audio

class FakePlayer : Player {
    var playing = false
    var starts = 0
    var released = false

    override fun start() {
        check(!playing) { "started twice" }
        playing = true
        starts++
    }

    override fun stop() {
        check(playing) { "stopped while silent" }
        playing = false
    }

    override fun release() {
        released = true
    }
}

/** Records what is done to the track, in order. */
class FakeLoop : Loop {
    val calls = mutableListOf<String>()

    override fun play() {
        calls += "play"
    }

    override fun fadeOut() {
        calls += "fade out"
    }

    override fun halt() {
        calls += "halt"
    }

    override fun release() {
        calls += "release"
    }
}

/** Audio focus as the rest of the phone would affect it. */
class FakeAudioFocus : AudioFocus {
    var held = false
        private set
    private var inCall = false
    private var listener: AudioFocus.Listener? = null

    override fun request(listener: AudioFocus.Listener): Boolean {
        if (inCall) return false
        this.listener = listener
        held = true
        return true
    }

    override fun abandon() {
        listener = null
        held = false
    }

    fun callStarts() {
        inCall = true
        listener?.onFocusLostTemporarily()
    }

    fun callEnds() {
        inCall = false
        listener?.onFocusGained()
    }

    /** Also what unplugging headphones does. */
    fun anotherAppTakesOver() {
        listener?.onFocusLost()
    }
}
