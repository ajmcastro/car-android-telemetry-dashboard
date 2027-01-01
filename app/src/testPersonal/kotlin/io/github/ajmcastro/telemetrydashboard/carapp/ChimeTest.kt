package io.github.ajmcastro.telemetrydashboard.carapp

import android.media.AudioManager
import android.os.Looper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ChimeTest {
    private val context = RuntimeEnvironment.getApplication()
    private val audio = shadowOf(context.getSystemService(AudioManager::class.java))

    @Test
    fun `is on at first, and remembers when it is switched off`() {
        assertTrue(Chime(context).on)
        Chime(context).on = false
        Chime(context).play()
        assertNull(audio.lastAudioFocusRequest)
        assertEquals("Switched off in Set up", Chime(context).last!!.second)
    }

    @Test
    fun `tries again when the car refuses, and gives up after half a minute`() {
        audio.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        val chime = Chime(context)
        chime.play()
        assertEquals("Refused by the car, 1 of 6 times", chime.last!!.second)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))
        assertEquals("Refused by the car, 2 of 6 times", chime.last!!.second)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(5))
        assertEquals("Refused by the car, 6 of 6 times", chime.last!!.second)
    }

    @Test
    fun `asks to lower the music, not to stop it`() {
        audio.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        Chime(context).play()
        assertNotNull(audio.lastAudioFocusRequest)
        assertEquals(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK, audio.lastAudioFocusRequest.durationHint)
        assertNull(audio.lastAbandonedAudioFocusRequest) // Refused: nothing was played, nothing to give back.
    }
}
