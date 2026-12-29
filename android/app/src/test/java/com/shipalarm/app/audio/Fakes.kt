package com.shipalarm.app.audio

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

class FakeAudioFocus : AudioFocus {
    var grant = true
    var held = false
    var requests = 0
    lateinit var listener: AudioFocus.Listener

    override fun request(listener: AudioFocus.Listener): Boolean {
        requests++
        this.listener = listener
        if (grant) held = true
        return grant
    }

    override fun abandon() {
        held = false
    }
}
