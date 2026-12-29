package com.shipalarm.app.ui

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import com.shipalarm.app.MainActivity
import org.junit.Rule
import org.junit.Test

/** The real app, with its real view model and audio focus. */
class AlarmScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val ringSwitch get() = rule.onNodeWithContentDescription("Ring switch")

    @Test
    fun aSwitchStaysOnWhenTheActivityIsRecreated() {
        ringSwitch.assertIsOff().performClick().assertIsOn()
        rule.activityRule.scenario.recreate()
        ringSwitch.assertIsOn()
    }

    @Test
    fun aSwitchStaysOnWhenTheAppIsHiddenAndShownAgain() {
        ringSwitch.assertIsOff().performClick().assertIsOn()
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        ringSwitch.assertIsOn()
    }
}
