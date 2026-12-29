package com.shipalarm.app.audio

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class WavFileTest {
    @Test
    fun readsTheCommittedSounds() {
        // Unit tests run from the app module's directory.
        for (sound in Sound.entries) {
            val wav = WavFile.parse(File("../../sounds/out/${sound.asset}").readBytes())
            assertEquals(48000, wav.sampleRate)
            assertEquals(2, wav.channels)
            assertEquals(wav.pcm.size, wav.frames * 4)
        }
    }

    @Test
    fun rejectsOtherFiles() {
        assertThrows(IllegalArgumentException::class.java) {
            WavFile.parse("not a wav file at all".toByteArray())
        }
    }
}
