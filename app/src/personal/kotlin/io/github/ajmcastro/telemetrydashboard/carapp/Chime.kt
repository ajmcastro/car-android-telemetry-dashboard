package io.github.ajmcastro.telemetrydashboard.carapp

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import androidx.core.content.edit
import io.github.ajmcastro.telemetrydashboard.R

/** Two tones, twice. Android lets no weather app pop up or sound through its notifications in a car, so the app plays them itself. */
class Chime(private val context: Context) : AlertSound {
    private val preferences = context.getSharedPreferences("alerts", Context.MODE_PRIVATE)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val later = Handler(Looper.getMainLooper())

    /** Held while it plays: Android cuts off a player that nothing refers to. */
    private var player: MediaPlayer? = null

    override var on: Boolean
        get() = preferences.getBoolean(ON, true)
        set(value) = preferences.edit { putBoolean(ON, value) }

    /** When it was last asked to play, and what came of it. For Canopy Check, because nobody can look at the screen while driving. */
    val last: Pair<Long, String>?
        get() = preferences.getString(RESULT, null)?.let { preferences.getLong(TIME, 0) to it }

    override fun play() {
        later.removeCallbacksAndMessages(null)
        if (on) attempt(1) else note("Switched off in Set up")
    }

    /** Lowers the music for a moment. Waits when the car says no, for example during a call, but not for long: then the bell has to do. */
    private fun attempt(number: Int) {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attributes).build()
        if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            note("Refused by the car, $number of $ATTEMPTS times")
            if (number < ATTEMPTS) later.postDelayed({ attempt(number + 1) }, WAIT)
            return
        }
        val new = MediaPlayer.create(context, R.raw.alert, attributes, AudioManager.AUDIO_SESSION_ID_GENERATE)
        if (new == null) {
            note("The player failed")
            audio.abandonAudioFocusRequest(focus)
            return
        }
        var failed = false
        new.setOnErrorListener { _, what, _ ->
            failed = true
            note("The player failed, code $what")
            false // Goes on to the listener below.
        }
        new.setOnCompletionListener {
            it.release()
            if (player === it) player = null
            audio.abandonAudioFocusRequest(focus)
            if (!failed) note("Played to the end")
        }
        player = new
        new.start()
        note("Started")
    }

    private fun note(result: String) = preferences.edit {
        putLong(TIME, System.currentTimeMillis())
        putString(RESULT, result)
    }

    private companion object {
        const val ON = "sound"
        const val TIME = "played"
        const val RESULT = "result"
        const val ATTEMPTS = 6
        const val WAIT = 5_000L
    }
}
