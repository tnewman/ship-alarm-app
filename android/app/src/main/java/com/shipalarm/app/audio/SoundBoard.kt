package com.shipalarm.app.audio

/**
 * Plays any combination of the sounds, but only while it holds audio focus.
 * A temporary loss of focus pauses them until focus returns.
 */
class SoundBoard(
    private val audioFocus: AudioFocus,
    private val loadPlayers: suspend () -> Map<Sound, Player>,
) : AudioFocus.Listener {
    /** Called when focus is lost for good. */
    var onFocusLost: () -> Unit = {}

    private var requestedFocus = false
    private var interrupted = false

    /** Empty until the sounds have loaded. */
    private var players = emptyMap<Sound, Player>()
    private var wanted = emptySet<Sound>()
    private val playing = mutableSetOf<Sound>()

    /** The sounds that are looping right now. */
    val playingSounds: Set<Sound> get() = playing.toSet()

    /** Loads the sounds, then starts any already asked for. */
    suspend fun load() {
        players = loadPlayers()
        updatePlayers()
    }

    /** Asks for focus unless it is already held, and reports whether it is. */
    fun requestFocus(): Boolean {
        if (requestedFocus && !interrupted) return true
        if (!audioFocus.request(this)) return false
        requestedFocus = true
        interrupted = false
        return true
    }

    fun abandonFocus() {
        if (!requestedFocus) return
        audioFocus.abandon()
        requestedFocus = false
        interrupted = false
        updatePlayers()
    }

    /** Plays exactly these sounds, or none without focus. */
    fun play(sounds: Set<Sound>) {
        wanted = sounds
        updatePlayers()
    }

    fun release() {
        abandonFocus()
        players.values.forEach(Player::release)
        players = emptyMap()
        playing.clear()
    }

    override fun onFocusGained() {
        interrupted = false
        updatePlayers()
    }

    override fun onFocusLostTemporarily() {
        interrupted = true
        updatePlayers()
    }

    override fun onFocusLost() = onFocusLost.invoke()

    private fun updatePlayers() {
        val audible = requestedFocus && !interrupted
        for ((sound, player) in players) {
            val shouldPlay = audible && sound in wanted
            if (shouldPlay && playing.add(sound)) {
                player.start()
            } else if (!shouldPlay && playing.remove(sound)) {
                player.stop()
            }
        }
    }
}
