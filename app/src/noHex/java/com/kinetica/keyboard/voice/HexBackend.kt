package com.kinetica.keyboard.voice

import android.content.Context
import com.kinetica.keyboard.R

@Suppress("UNUSED_PARAMETER")
class HexBackend(context: Context, language: String, diagnostic: VoiceDiagnostics?, source: Int,
    onReady: () -> Unit, private val onPreview: ((String) -> Unit)?, onDecoding: (Boolean) -> Unit, onResult: (String) -> Unit,
    private val onError: (Int, String) -> Unit) : AutoCloseable {
    companion object { const val available = false }
    fun start() { onError(R.string.voice_hex_not_built, "") }
    fun finish() = Unit
    override fun close() = Unit
}
