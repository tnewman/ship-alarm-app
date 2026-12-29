package io.github.tnewman.shipalarm.app.audio

import java.io.File
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

class WavFileTest {
    @ParameterizedTest
    @EnumSource
    fun everySoundCanBeLoadedAndIsNotSilent(sound: Sound) {
        // Unit tests run from the app module's directory.
        val wav = WavFile.parse(File("../sounds/out/${sound.asset}").readBytes())
        assertTrue(wav.pcm.any { it != 0.toByte() })
    }

    @Test
    fun rejectsOtherFiles() {
        assertThrows(IllegalArgumentException::class.java) {
            WavFile.parse("not a wav file at all".toByteArray())
        }
    }
}
