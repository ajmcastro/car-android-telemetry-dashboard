package io.github.ajmcastro.telemetrydashboard.carapp

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.core.content.edit
import io.github.ajmcastro.telemetrydashboard.R

/** Two soft tones. Android lets no weather app pop up or sound through its notifications in a car, so the app plays them itself. */
class Chime(private val context: Context) : AlertSound {
    private val preferences = context.getSharedPreferences("alerts", Context.MODE_PRIVATE)
    private val audio = context.getSystemService(AudioManager::class.java)

    /** Held while it plays: Android cuts off a player that nothing refers to. */
    private var player: MediaPlayer? = null

    override var on: Boolean
        get() = preferences.getBoolean(ON, true)
        set(value) = preferences.edit { putBoolean(ON, value) }

    /** Lowers the music for a moment. Silent when the car says no, for example during a call. */
    override fun play() {
        if (!on) return
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attributes).build()
        if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        val new = MediaPlayer.create(context, R.raw.alert, attributes, AudioManager.AUDIO_SESSION_ID_GENERATE)
        if (new == null) {
            audio.abandonAudioFocusRequest(focus)
            return
        }
        // Also comes after an error, because nothing else listens for one.
        new.setOnCompletionListener {
            it.release()
            if (player === it) player = null
            audio.abandonAudioFocusRequest(focus)
        }
        player = new
        new.start()
    }

    private companion object {
        const val ON = "sound"
    }
}
