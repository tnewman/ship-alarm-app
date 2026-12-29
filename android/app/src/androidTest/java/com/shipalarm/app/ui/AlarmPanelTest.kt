package com.shipalarm.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import com.shipalarm.app.audio.Sound
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class AlarmPanelTest {
    @get:Rule
    val rule = createComposeRule()

    private var switchedOn by mutableStateOf(emptySet<Sound>())
    private var held by mutableStateOf(emptySet<Sound>())

    private val ringSwitch get() = rule.onNodeWithContentDescription("Ring switch")
    private val ringButton get() = rule.onNodeWithContentDescription("Ring button")

    @Before
    fun setContent() {
        rule.setContent {
            AlarmPanel(
                switchedOn = switchedOn,
                held = held,
                onSwitch = { sound, on ->
                    switchedOn = if (on) switchedOn + sound else switchedOn - sound
                },
                onHold = { sound, down ->
                    held = if (down) held + sound else held - sound
                },
            )
        }
    }

    private fun assertHeld(vararg sounds: Sound) = rule.runOnIdle {
        assertEquals(sounds.toSet(), held)
    }

    @Test
    fun tappingASwitchTogglesIt() {
        ringSwitch.assertIsOff().performClick().assertIsOn()
        ringSwitch.performClick().assertIsOff()
    }

    @Test
    fun draggingASwitchMovesIt() {
        ringSwitch.performTouchInput { swipeUp() }
        ringSwitch.assertIsOn().performTouchInput { swipeDown() }
        ringSwitch.assertIsOff()
    }

    @Test
    fun aButtonIsHeldWhileTouched() {
        ringButton.performTouchInput { down(center) }
        assertHeld(Sound.RING)
        ringButton.performTouchInput { up() }
        assertHeld()
    }

    @Test
    fun touchesOutsideTheRoundButtonAreIgnored() {
        ringButton.performTouchInput { down(topLeft) }
        assertHeld()
    }

    @Test
    fun anAccessibilityClickLatchesAButton() {
        ringButton.performSemanticsAction(SemanticsActions.OnClick)
        assertHeld(Sound.RING)
        ringButton.performSemanticsAction(SemanticsActions.OnClick)
        assertHeld()
    }

    @Test
    fun aButtonIsHeldWhileAKeyIsDown() {
        ringButton.requestFocus().performKeyInput { keyDown(Key.Spacebar) }
        assertHeld(Sound.RING)
        ringButton.performKeyInput { keyUp(Key.Spacebar) }
        assertHeld()
    }

    @Test
    fun aButtonIsReleasedWhenItLosesFocus() {
        ringButton.requestFocus().performKeyInput { keyDown(Key.Enter) }
        assertHeld(Sound.RING)
        rule.onNodeWithContentDescription("Alarm button").requestFocus()
        assertHeld()
    }
}
