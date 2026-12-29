package io.github.tnewman.shipalarm.app.ui

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class LeverDragTest {
    private val lever = LeverDrag()

    @Test
    fun draggingUpPastTheMiddleTurnsTheSwitchOnOnce() {
        lever.grab(-1f, on = false)
        assertNull(lever.move(0.5f))
        assertEquals(true, lever.move(1f))
        assertNull(lever.move(0.5f))
    }

    @Test
    fun draggingDownPastTheMiddleTurnsTheSwitchOff() {
        lever.grab(1f, on = true)
        assertEquals(false, lever.move(-1.5f))
    }

    @Test
    fun stoppingInTheMiddleChangesNothing() {
        lever.grab(-1f, on = false)
        assertNull(lever.move(1f))
    }

    @Test
    fun theLeverStopsAtItsEnds() {
        lever.grab(1.2f, on = true) // the spring overshoots
        assertEquals(1f, lever.position)
        lever.move(-5f)
        assertEquals(-1f, lever.position)
        lever.move(5f)
        assertEquals(1f, lever.position)
    }
}
