package com.kinetica.keyboard.voice

import org.junit.Assert.*
import org.junit.Test

class HexAudioTest {
    @Test fun silenceAndShortClicksDoNotBecomeSpeech() {
        val pcm = ShortArray(16000)
        assertNull(HexAudio.span(pcm, pcm.size))
        pcm.fill(1000, 6400, 7040)
        assertNull(HexAudio.span(pcm, pcm.size))
    }
    @Test fun trimmingRetainsInternalPausesAndBothSpeechStretches() {
        val pcm = ShortArray(16000 * 6)
        pcm.fill(1000, 16000, 19200)
        pcm.fill(1000, 64000, 67200)
        assertEquals(11200 until 75200, HexAudio.span(pcm, pcm.size))
    }
    @Test fun unusedBufferAndOuterQuietAreExcluded() {
        val pcm = ShortArray(32000) { 1000 }
        assertEquals(0 until 3200, HexAudio.span(pcm, 3200))
        assertNull(HexAudio.span(pcm, 0))
    }
    @Test fun regionalLanguageTagsMapToWhisperLanguageCodes() {
        assertEquals("vi", HexAudio.language("vi-VN"))
        assertEquals("en", HexAudio.language("en_US"))
        assertEquals("no", HexAudio.language("nb-NO"))
    }
}
