package com.shipalarm.app.audio

import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

class WavFileTest {
    @ParameterizedTest
    @EnumSource
    fun readsTheCommittedSound(sound: Sound) {
        // Unit tests run from the app module's directory.
        val wav = WavFile.parse(File("../../sounds/out/${sound.asset}").readBytes())
        assertEquals(48000, wav.sampleRate)
        assertEquals(2, wav.channels)
        assertEquals(wav.pcm.size, wav.frames * 4)
    }

    @Test
    fun rejectsOtherFiles() {
        assertThrows(IllegalArgumentException::class.java) {
            WavFile.parse("not a wav file at all".toByteArray())
        }
    }
}
