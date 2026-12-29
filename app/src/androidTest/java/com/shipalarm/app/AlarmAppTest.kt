package com.shipalarm.app

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.AndroidComposeUiTest
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.shipalarm.app.audio.Sound
import com.shipalarm.app.ui.AlarmViewModel
import java.util.concurrent.atomic.AtomicInteger
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

private const val TIMEOUT_MILLIS = 5_000L

/** How long silence must last to count, so that a late start is caught. */
private const val SILENCE_MILLIS = 500L

/** Each button and switch of the real app, and what is heard when they are used. */
@OptIn(ExperimentalTestApi::class)
class AlarmAppTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val audioManager = context.getSystemService(AudioManager::class.java)

    @ParameterizedTest
    @EnumSource
    fun holdingAButtonPlaysItsSound(sound: Sound) = launchApp {
        press(sound)
        assertHearing(sound)
        letGo(sound)
        assertSilence()
    }

    @ParameterizedTest
    @EnumSource
    fun tappingASwitchPlaysItsSoundUntilTappedAgain(sound: Sound) = launchApp {
        switch(sound).performClick().assertIsOn()
        assertHearing(sound)
        switch(sound).performClick().assertIsOff()
        assertSilence()
    }

    @ParameterizedTest
    @EnumSource
    fun draggingALeverUpPlaysItsSoundAndDownStopsIt(sound: Sound) = launchApp {
        switch(sound).performTouchInput { swipeUp() }
        switch(sound).assertIsOn()
        assertHearing(sound)
        switch(sound).performTouchInput { swipeDown() }
        switch(sound).assertIsOff()
        assertSilence()
    }

    @ParameterizedTest
    @EnumSource
    fun holdingAButtonSilencesItsSwitchedOnSound(sound: Sound) = launchApp {
        switch(sound).performClick()
        assertHearing(sound)
        press(sound)
        assertSilence()
        letGo(sound)
        assertHearing(sound)
    }

    @ParameterizedTest
    @EnumSource
    fun holdingSpaceOnAButtonPlaysItsSound(sound: Sound) = launchApp {
        button(sound).requestFocus().performKeyInput { keyDown(Key.Spacebar) }
        assertHearing(sound)
        button(sound).performKeyInput { keyUp(Key.Spacebar) }
        assertSilence()
    }

    @ParameterizedTest
    @EnumSource
    fun tabbingAwayFromAHeldButtonStopsItsSound(sound: Sound) = launchApp {
        button(sound).requestFocus().performKeyInput { keyDown(Key.Spacebar) }
        assertHearing(sound)
        button(sound).performKeyInput { pressKey(Key.Tab) }
        assertSilence()
    }

    @ParameterizedTest
    @EnumSource
    fun aScreenReaderCanStartAndStopASoundWithItsButton(sound: Sound) = launchApp {
        button(sound).performSemanticsAction(SemanticsActions.OnClick)
        button(sound).assert(hasStateDescription("Held"))
        assertHearing(sound)
        button(sound).performSemanticsAction(SemanticsActions.OnClick)
        button(sound).assert(hasStateDescription("Released"))
        assertSilence()
    }

    @ParameterizedTest
    @EnumSource
    fun touchingJustOutsideARoundButtonPlaysNothing(sound: Sound) = launchApp {
        button(sound).performTouchInput { down(topLeft) }
        assertSilence()
    }

    @Test
    fun holdingTwoButtonsAtOncePlaysBothSounds() = launchApp {
        button(Sound.RING).performTouchInput { down(0, center) }
        button(Sound.THUNK).performTouchInput { down(1, center) }
        assertHearing(Sound.RING, Sound.THUNK)
        button(Sound.RING).performTouchInput { up(0) }
        assertHearing(Sound.THUNK)
        button(Sound.THUNK).performTouchInput { up(1) }
        assertSilence()
    }

    @Test
    fun allThreeSwitchesPlayAllThreeSounds() = launchApp {
        Sound.entries.forEach { switch(it).performClick() }
        assertHearing(Sound.RING, Sound.ALARM, Sound.THUNK)
        switch(Sound.ALARM).performClick()
        assertHearing(Sound.RING, Sound.THUNK)
    }

    @Test
    fun holdingAButtonPlaysOverAnotherSwitchedOnSound() = launchApp {
        switch(Sound.RING).performClick()
        press(Sound.THUNK)
        assertHearing(Sound.RING, Sound.THUNK)
        letGo(Sound.THUNK)
        assertHearing(Sound.RING)
    }

    @Test
    fun rotatingThePhoneDoesNotStopASound() = launchApp {
        switch(Sound.RING).performClick()
        assertHearing(Sound.RING)

        // Records any gap, even one too short to be seen afterwards.
        val fewest = AtomicInteger(1)
        val gaps = object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>) {
                fewest.accumulateAndGet(configs.count(::isOurs), ::minOf)
            }
        }
        audioManager.registerAudioPlaybackCallback(gaps, Handler(Looper.getMainLooper()))
        try {
            val portrait = activity!!
            runOnUiThread {
                portrait.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
            waitUntil("the screen is landscape", TIMEOUT_MILLIS) {
                activity?.resources?.configuration?.orientation ==
                    Configuration.ORIENTATION_LANDSCAPE
            }
            switch(Sound.RING).assertIsOn()
            assertHearing(Sound.RING)
            assertEquals(1, fewest.get(), "The sound stopped during rotation")
        } finally {
            audioManager.unregisterAudioPlaybackCallback(gaps)
        }
    }

    @Test
    fun leavingTheAppSilencesItUntilTheUserComesBack() = launchApp {
        switch(Sound.ALARM).performClick()
        assertHearing(Sound.ALARM)

        val app = activity!!
        runOnUiThread { app.moveTaskToBack(true) }
        assertSilence()

        // Tapping the app's icon again.
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)!!
        context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        switch(Sound.ALARM).assertIsOn()
        assertHearing(Sound.ALARM)
    }

    private fun launchApp(test: AndroidComposeUiTest<MainActivity>.() -> Unit) {
        runAndroidComposeUiTest<MainActivity> { test() }
    }

    private val Sound.spokenName get() = name.lowercase().replaceFirstChar(Char::uppercase)

    private fun AndroidComposeUiTest<MainActivity>.button(sound: Sound) =
        onNodeWithContentDescription("${sound.spokenName} button")

    private fun AndroidComposeUiTest<MainActivity>.switch(sound: Sound) =
        onNodeWithContentDescription("${sound.spokenName} switch")

    private fun AndroidComposeUiTest<MainActivity>.press(sound: Sound) {
        button(sound).performTouchInput { down(center) }
    }

    private fun AndroidComposeUiTest<MainActivity>.letGo(sound: Sound) {
        button(sound).performTouchInput { up() }
    }

    /**
     * Waits until exactly these sounds are heard. Android reports how many of
     * the app's players are active but not which, so the app says which.
     */
    private fun AndroidComposeUiTest<MainActivity>.assertHearing(vararg sounds: Sound) {
        val expected = Heard(sounds.toSet(), sounds.size)
        var heard = heard()
        try {
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
                heard = heard()
                heard == expected
            }
        } catch (_: ComposeTimeoutException) {
            // The assertion below says what was heard instead.
        }
        assertEquals(expected, heard)
    }

    private fun AndroidComposeUiTest<MainActivity>.assertSilence() {
        assertHearing()
        val end = System.currentTimeMillis() + SILENCE_MILLIS
        while (System.currentTimeMillis() < end) {
            Thread.sleep(50)
            assertEquals(Heard(emptySet(), 0), heard())
        }
    }

    private data class Heard(val sounds: Set<Sound>, val activePlayers: Int)

    private fun AndroidComposeUiTest<MainActivity>.heard(): Heard {
        val app = activity!!
        val sounds = runOnUiThread {
            ViewModelProvider(app)[AlarmViewModel::class.java].soundBoard.playingSounds
        }
        return Heard(sounds, audioManager.activePlaybackConfigurations.count(::isOurs))
    }

    // Other apps' players are listed too, but none describes itself this way.
    private fun isOurs(config: AudioPlaybackConfiguration) =
        config.audioAttributes.usage == AudioAttributes.USAGE_MEDIA &&
            config.audioAttributes.contentType == AudioAttributes.CONTENT_TYPE_SONIFICATION
}
