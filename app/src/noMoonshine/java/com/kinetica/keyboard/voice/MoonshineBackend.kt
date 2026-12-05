package com.kinetica.keyboard.voice

import android.content.Context
import com.kinetica.keyboard.R

/** Standard builds remain usable without the optional native SDK. */
@Suppress("UNUSED_PARAMETER")
class MoonshineBackend(context: Context, diagnostic: VoiceDiagnostics?, source: Int,
    onReady: () -> Unit, onText: (List<MoonshineTranscript.Update>) -> Unit, onFinished: () -> Unit,
    private val onError: (Int, String) -> Unit) : AutoCloseable {
    companion object { const val available = false }
    fun start() { onError(R.string.voice_moonshine_not_built, "") }
    fun finish() = Unit
    override fun close() = Unit
}
