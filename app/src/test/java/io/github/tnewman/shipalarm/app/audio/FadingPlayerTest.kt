package io.github.tnewman.shipalarm.app.audio

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FadingPlayerTest {
    private val loop = FakeLoop()

    private fun TestScope.startedPlayer() = FadingPlayer(loop, this).also {
        it.start()
        loop.calls.clear()
    }

    private fun assertCalls(vararg calls: String) = assertEquals(calls.toList(), loop.calls)

    @Test
    fun stoppingFadesOutBeforeHalting() = runTest {
        startedPlayer().stop()
        advanceTimeBy(HALT_DELAY_MILLIS)
        assertCalls("fade out")

        runCurrent()
        assertCalls("fade out", "halt")
    }

    @Test
    fun restartingDuringAFadePlaysFromTheBeginning() = runTest {
        val player = startedPlayer()
        player.stop()
        advanceTimeBy(FADE_MILLIS / 2)
        player.start()

        advanceUntilIdle() // the cancelled fade must not halt the new sound
        assertCalls("fade out", "halt", "play")
    }

    @Test
    fun restartingAfterAFadeOnlyPlays() = runTest {
        val player = startedPlayer()
        player.stop()
        advanceUntilIdle()
        player.start()
        assertCalls("fade out", "halt", "play")
    }

    @Test
    fun releasingDuringAFadeWaitsForIt() = runTest {
        val player = startedPlayer()
        player.stop()
        player.release()
        runCurrent()
        assertCalls("fade out")

        advanceUntilIdle()
        assertCalls("fade out", "halt", "release")
    }

    @Test
    fun releasingASilentPlayerIsImmediate() = runTest {
        FadingPlayer(loop, this).release()
        assertCalls("release")
    }

    @Test
    fun quicklyTurningOnAndOffEndsSilent() = runTest {
        val player = startedPlayer()
        player.stop()
        player.start()
        player.stop()
        advanceUntilIdle()
        assertCalls("fade out", "halt", "play", "fade out", "halt")
    }
}
