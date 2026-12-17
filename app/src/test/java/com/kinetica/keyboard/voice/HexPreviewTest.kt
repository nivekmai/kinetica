package com.kinetica.keyboard.voice

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test

class HexPreviewTest {
    @Test fun slowPreviewSkipsBacklogAndFinalReplacesTheWholeDraft() {
        val executor = Executors.newSingleThreadExecutor()
        val release = CountDownLatch(1)
        try {
            val draft = VoiceDraft()
            draft.finish("Earlier.")
            val sizes = mutableListOf<Int>()
            val preview = HexPreview(executor, {
                sizes.add(it.size)
                check(release.await(5, TimeUnit.SECONDS))
                if (sizes.size == 1) "Cut" else "Got it"
            }, draft::partial)
            val pcm = ShortArray(96000) { 900 }
            preview.offer(pcm, 32000)
            preview.offer(pcm, 64000)
            release.countDown()
            preview.drain()
            assertEquals("Earlier. Cut", draft.text)
            preview.offer(pcm, pcm.size)
            preview.drain()
            assertEquals(listOf(32000, 96000), sizes)
            assertEquals("Earlier. Got it", draft.text)
            draft.finish("Got it right.")
            assertEquals("Earlier. Got it right.", draft.text)
        } finally { release.countDown(); executor.shutdownNow() }
    }

    @Test fun silenceSkipsInferenceAndNextPhraseRetainsPreviousWords() {
        val executor = Executors.newSingleThreadExecutor()
        try {
            val results = mutableListOf<String>()
            val preview = HexPreview(executor, { if (results.isEmpty()) "First" else "second" }, { results.add(it) })
            val pcm = ShortArray(96000)
            pcm.fill(900, 0, 16000)
            pcm.fill(900, 64000, 96000)
            for (n in listOf(32000, 64000, 96000)) {
                preview.offer(pcm, n)
                preview.drain()
            }
            assertEquals(listOf("First", "First second"), results)
        } finally { executor.shutdownNow() }
    }
}
