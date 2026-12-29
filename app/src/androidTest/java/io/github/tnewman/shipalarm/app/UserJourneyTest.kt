package io.github.tnewman.shipalarm.app

import android.media.AudioAttributes
import android.media.AudioManager
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

private const val TIMEOUT_MILLIS = 5_000L

/**
 * What a user does with each sound, from opening the app: what they touch, what
 * the panel then shows, and whether the phone is playing a sound.
 */
@RunWith(Parameterized::class)
class UserJourneyTest(private val sound: String) {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val audioManager = InstrumentationRegistry.getInstrumentation()
        .targetContext.getSystemService(AudioManager::class.java)

    @Test
    fun holdingTheButtonPlaysTheSoundUntilReleased() {
        assertSoundsPlaying(0)

        button().performTouchInput { down(center) }
        button().assert(hasStateDescription("Held"))
        assertSoundsPlaying(1)

        button().performTouchInput { up() }
        button().assert(hasStateDescription("Released"))
        assertSoundsPlaying(0)
    }

    @Test
    fun flippingTheSwitchPlaysTheSoundUntilFlippedBack() {
        assertSoundsPlaying(0)

        switch().performClick()
        switch().assertIsOn()
        assertSoundsPlaying(1)

        switch().performClick()
        switch().assertIsOff()
        assertSoundsPlaying(0)
    }

    @Test
    fun reopeningTheAppStartsWithTheSwitchOff() {
        switch().performClick()
        assertSoundsPlaying(1)

        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        assertSoundsPlaying(0)

        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        switch().assertIsOff()
        assertSoundsPlaying(0)
    }

    private fun button() = compose.onNodeWithContentDescription("$sound button")

    private fun switch() = compose.onNodeWithContentDescription("$sound switch")

    private fun assertSoundsPlaying(count: Int) {
        try {
            compose.waitUntil(timeoutMillis = TIMEOUT_MILLIS) { soundsPlaying() == count }
        } catch (_: ComposeTimeoutException) {
            // The assertion below says how many were playing instead.
        }
        assertEquals("Sounds playing", count, soundsPlaying())
    }

    // Other apps' players are listed too, but none describes itself this way.
    private fun soundsPlaying() = audioManager.activePlaybackConfigurations.count {
        it.audioAttributes.usage == AudioAttributes.USAGE_MEDIA &&
            it.audioAttributes.contentType == AudioAttributes.CONTENT_TYPE_SONIFICATION
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun sounds() = listOf("Ring", "Buzz", "Thunk")
    }
}
