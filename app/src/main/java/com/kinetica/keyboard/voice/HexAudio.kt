package com.kinetica.keyboard.voice

import java.util.Locale
import kotlin.math.sqrt
import com.kinetica.keyboard.engine.KineticaConstants as K

/** Adapted from Hex's MIT-licensed SpeechEdges/speechSpan capture policy. Only trim outer quiet. */
object HexAudio {
    fun language(tag: String): String = tag.substringBefore('-').substringBefore('_').lowercase(Locale.ROOT)
        .let { if (it == "nb" || it == "nn") "no" else it }
    fun span(pcm: ShortArray, count: Int): IntRange? {
        require(count in 0..pcm.size)
        var first = -1
        var last = 0
        var start = -1
        var end = 0
        var voice = 0
        var at = 0
        while (at < count) {
            val n = minOf(K.HEX_FRAME_SAMPLES, count - at)
            var energy = 0.0
            for (i in at until at + n) energy += pcm[i].toDouble() * pcm[i]
            if (sqrt(energy / n) / 32768.0 > K.HEX_VOICE_RMS) {
                if (start < 0 || at - end > K.VOICE_SAMPLE_RATE * K.HEX_GAP_MS / 1000) { start = at; voice = 0 }
                voice += n; end = at + n
                if (voice >= K.VOICE_SAMPLE_RATE * K.HEX_MIN_VOICE_MS / 1000) {
                    if (first < 0) first = start
                    last = end
                }
            }
            at += n
        }
        if (first < 0) return null
        return maxOf(0, first - K.VOICE_SAMPLE_RATE * K.HEX_LEAD_MS / 1000) until
            minOf(count, last + K.VOICE_SAMPLE_RATE * K.HEX_TAIL_MS / 1000)
    }
}
