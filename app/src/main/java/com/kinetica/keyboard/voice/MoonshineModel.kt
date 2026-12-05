package com.kinetica.keyboard.voice

import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

/** Pinned English Medium Streaming weights, independently downloaded and SHA-256 verified. */
object MoonshineModel {
    const val ENGINE_PREF = "speech_engine"
    const val GOOGLE = "google"
    const val MEDIUM = "moonshine_medium_en"
    const val RAW_PREF = "moonshine_model_output_only"
    const val REVISION = "quantized_26_11_02"
    const val BASE_URL = "https://download.moonshine.ai/model/medium-streaming-en/$REVISION/"
    data class Asset(val name: String, val bytes: Long, val sha256: String)
    val assets = listOf(
        Asset("adapter.ort", 3651256L, "cbc25da09b781d3c7e4519fe7e7869d47caa6659e73b7d6f3dcc00613a5947af"),
        Asset("cross_kv.ort", 11643720L, "5a93856515ee2ba577ab968f1238a55b84e6d4cc55b005f7d82d618d7b2db0fc"),
        Asset("decoder_kv.ort", 147137432L, "83916c35fe11999ab1034cbc840602268b4f054282d4d7e0376ff2e55dcd4810"),
        Asset("encoder.ort", 94705336L, "29ceb7c83876b44a2c47200f5f864c602e4a91d80fd8a09b17246b5b64f2341d"),
        Asset("frontend.model.ort", 28768L, "70d3b8de94e3b8e3b81b0fbb019e32a67d3eb40a174292e0db2e3536bdd833ba"),
        Asset("frontend.weights.ort", 11889512L, "627934b415c8db6f275a14e59ff419436b27279e00bbc8ea30a274973dfc6dec"),
        Asset("streaming_config.json", 513L, "28e83b7a28e91472692a035e0dae3116422ae43aeb2bef5ed822c44ce89b88af"),
        Asset("tokenizer.bin", 249974L, "6884b35fd6377d4c4d32336a0bc152f36b64d1e45b6503683cdc238250a8472d")
    )
    val bytes: Long get() = assets.sumOf { it.bytes }
    fun supports(language: String) = language.substringBefore('-').substringBefore('_').equals("en", true)

    fun copyVerified(input: InputStream, output: OutputStream, asset: Asset, cancelled: () -> Boolean = { false }) {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(65536)
        var total = 0L
        while (true) {
            check(!cancelled()) { "Cancelled" }
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            check(total <= asset.bytes) { "Unexpected model size" }
            digest.update(buffer, 0, count)
            output.write(buffer, 0, count)
        }
        check(total == asset.bytes && digest.digest().joinToString("") { "%02x".format(it) } == asset.sha256) {
            "Model verification failed"
        }
    }
}
