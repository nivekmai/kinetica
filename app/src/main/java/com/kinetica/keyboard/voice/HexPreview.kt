package com.kinetica.keyboard.voice

import java.util.concurrent.ExecutorService
import java.util.concurrent.Future
import com.kinetica.keyboard.engine.KineticaConstants as K

/** One capture thread offers growing PCM prefixes. Skip stale work while the decoder is busy. */
internal class HexPreview(private val executor: ExecutorService, private val decode: (ShortArray) -> String?,
                          private val publish: (String) -> Unit) {
    private val interval = K.VOICE_SAMPLE_RATE * K.HEX_PREVIEW_MS / 1000
    private var next = interval
    private var pending: Future<*>? = null
    private var start = 0
    private var prefix = ""

    fun offer(pcm: ShortArray, count: Int) {
        if (count < next || pending?.isDone == false) return
        next = count + interval
        // The capture thread only writes beyond count. The worker alone owns start and prefix.
        pending = executor.submit {
            val window = pcm.copyOfRange(start, count)
            try {
                val span = HexAudio.span(window, window.size) ?: return@submit
                val speech = window.copyOfRange(span.first, span.last + 1)
                val text = try { decode(speech)?.trim() } finally { speech.fill(0) }
                if (text.isNullOrEmpty()) return@submit
                val result = (prefix + text).trim()
                publish(result)
                // Only advance after a quiet tail. Continuous speech retains its full context.
                if (span.last < window.lastIndex) {
                    start = count
                    prefix = "$result "
                }
            } finally { window.fill(0) }
        }
    }

    /** Wait for native code to exit before reusing or freeing its model handle. */
    fun drain() { pending?.get() }
}
