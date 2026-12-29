package io.github.tnewman.shipalarm.app.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager

/** How the app's sounds are described to the system. */
internal val soundAttributes: AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_MEDIA)
    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    .build()

/**
 * Transient focus, so that other apps may resume once the panel is quiet. The
 * system lowers our volume by itself when another app only needs ducking.
 */
class AndroidAudioFocus(private val context: Context) : AudioFocus {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private var listener: AudioFocus.Listener? = null

    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(soundAttributes)
        .setOnAudioFocusChangeListener { change -> listener?.let { report(change, it) } }
        .build()

    // Unplugged headphones must not send the sound to the speaker.
    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) listener?.onFocusLost()
        }
    }
    private var receiving = false

    override fun request(listener: AudioFocus.Listener): Boolean {
        this.listener = listener
        val granted =
            audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (granted && !receiving) {
            context.registerReceiver(
                noisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            )
            receiving = true
        }
        return granted
    }

    override fun abandon() {
        listener = null
        audioManager.abandonAudioFocusRequest(request)
        if (receiving) {
            context.unregisterReceiver(noisyReceiver)
            receiving = false
        }
    }

    internal companion object {
        /** Passes on one of [AudioManager]'s focus changes. */
        fun report(change: Int, listener: AudioFocus.Listener) {
            when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> listener.onFocusGained()
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> listener.onFocusLostTemporarily()
                AudioManager.AUDIOFOCUS_LOSS -> listener.onFocusLost()
            }
        }
    }
}
