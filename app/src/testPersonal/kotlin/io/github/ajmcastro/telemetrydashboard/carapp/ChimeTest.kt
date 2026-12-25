package io.github.ajmcastro.telemetrydashboard.carapp

import android.media.AudioManager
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
