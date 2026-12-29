package io.github.tnewman.shipalarm.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ButtonInputTest {
    /** Each press (true) and release (false), in order. */
    private val reported = mutableListOf<Boolean>()
    private val input = ButtonInput { reported += it }

    private fun down(key: Key) = input.onKey(key, KeyEventType.KeyDown)

    private fun up(key: Key) = input.onKey(key, KeyEventType.KeyUp)

    @Test
    fun spaceAndEnterHoldTheButtonUntilLetGo() {
        for (key in listOf(Key.Spacebar, Key.Enter, Key.NumPadEnter, Key.DirectionCenter)) {
            reported.clear()
            assertTrue(down(key))
            assertEquals(listOf(true), reported)
            assertTrue(up(key))
            assertEquals(listOf(true, false), reported)
        }
    }

    @Test
    fun aRepeatingKeyPressesOnlyOnce() {
        down(Key.Spacebar)
        down(Key.Spacebar)
        assertEquals(listOf(true), reported)
    }

    @Test
    fun otherKeysAreLeftAlone() {
        assertFalse(down(Key.Tab))
        assertFalse(up(Key.Tab))
        assertEquals(emptyList<Boolean>(), reported)
    }

    @Test
    fun losingFocusReleasesAHeldKeyOnce() {
        down(Key.Spacebar)
        input.releaseKey()
        up(Key.Spacebar)
        assertEquals(listOf(true, false), reported)
    }

    @Test
    fun aScreenReaderClickHoldsTheButtonAndTheNextReleasesIt() {
        input.click(pressed = false)
        input.click(pressed = true)
        assertEquals(listOf(true, false), reported)
    }

    @Test
    fun onlyTouchesOnTheRoundButtonCount() {
        assertTrue(isOnButton(Offset(50f, 50f), width = 100f))
        assertTrue(isOnButton(Offset(50f, 0f), width = 100f))
        for (corner in listOf(Offset(0f, 0f), Offset(100f, 0f), Offset(0f, 100f), Offset(100f, 100f))) {
            assertFalse(isOnButton(corner, width = 100f))
        }
    }
}
