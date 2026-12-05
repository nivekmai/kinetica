package com.kinetica.keyboard.voice

import org.junit.Assert.*
import org.junit.Test

class MoonshineTranscriptTest {
    private fun line(id: Long, text: String, complete: Boolean = false) = MoonshineTranscript.Line(id, text, complete)
    @Test fun revisedPartialReplacesWordsInsteadOfAppending() {
        val transcript = MoonshineTranscript()
        assertEquals(listOf(MoonshineTranscript.Update("I cut", false)), transcript.accept(listOf(line(1, "I cut"))))
        assertEquals(listOf(MoonshineTranscript.Update("I got it.", false)), transcript.accept(listOf(line(1, "I got it."))))
        assertTrue(transcript.accept(listOf(line(1, "I got it."))).isEmpty())
    }
    @Test fun repeatedFinalAndLatePartialCannotDuplicateCompletedSpeech() {
        val transcript = MoonshineTranscript()
        transcript.accept(listOf(line(1, "One, the first item.", true)))
        assertTrue(transcript.accept(listOf(line(1, "One, the first item.", true))).isEmpty())
        assertTrue(transcript.accept(listOf(line(1, "One, the first"))).isEmpty())
    }
    @Test fun finalAndNextUtteranceInSameSnapshotPreserveBoth() {
        val transcript = MoonshineTranscript()
        transcript.accept(listOf(line(1, "First")))
        assertEquals(listOf(MoonshineTranscript.Update("First.", true), MoonshineTranscript.Update("Second", false)),
            transcript.accept(listOf(line(1, "First.", true), line(2, "Second"))))
        assertEquals(listOf(MoonshineTranscript.Update("Second.", true), MoonshineTranscript.Update("", false)),
            transcript.accept(listOf(line(1, "First.", true), line(2, "Second.", true))))
    }
    @Test fun emptyFinalRetractsProvisionalNoise() {
        val transcript = MoonshineTranscript()
        transcript.accept(listOf(line(1, "Background")))
        assertEquals(listOf(MoonshineTranscript.Update("", true), MoonshineTranscript.Update("", false)),
            transcript.accept(listOf(line(1, "", true))))
    }
    @Test fun oneSnapshotPublishesFinalAndNextPartialTogether() {
        val transcript = MoonshineTranscript()
        val draft = VoiceDraft()
        val published = mutableListOf<String>()
        fun publish(lines: List<MoonshineTranscript.Line>) {
            MoonshineTranscript.applyToDraft(draft, transcript.accept(lines))
            published.add(draft.text)
        }
        publish(listOf(line(1, "First")))
        publish(listOf(line(1, "First.", true), line(2, "Second")))
        assertEquals(listOf("First", "First. Second"), published)
        assertEquals("First. Second", draft.text)
    }
    @Test fun emptyFinalDoesNotCommitRetractedNoiseIntoDraft() {
        val transcript = MoonshineTranscript()
        val draft = VoiceDraft()
        MoonshineTranscript.applyToDraft(draft, transcript.accept(listOf(line(1, "Noise"))))
        assertFalse(MoonshineTranscript.applyToDraft(draft, transcript.accept(listOf(line(1, "", true)))))
        assertEquals("", draft.text)
    }
    @Test fun pauseFlushDoesNotDoubleCommitTextIntoDraft() {
        val transcript = MoonshineTranscript()
        val draft = VoiceDraft()
        fun apply(lines: List<MoonshineTranscript.Line>) {
            MoonshineTranscript.applyToDraft(draft, transcript.accept(lines))
        }
        apply(listOf(line(1, "This is a test")))
        apply(listOf(line(1, "This is a test.", true), line(2, "At 4:15")))
        apply(listOf(line(1, "This is a test.", true), line(2, "At 4:15 p.m.", true)))
        draft.finish()
        assertEquals("This is a test. At 4:15 p.m.", draft.text)
    }
}
