package com.kinetica.keyboard.voice

/** Same pinned multilingual Whisper small Q5_1 weights as Hex Android's default. */
object HexModel {
    const val ENGINE = "hex_whisper_small"
    const val LIVE_PREF = "hex_live_preview"
    const val RAW_PREF = "hex_model_output_only"
    const val REVISION = "5359861c739e955e79d9a303bcbc70fb988958b1"
    const val BASE_URL = "https://huggingface.co/ggerganov/whisper.cpp/resolve/$REVISION/"
    val assets = listOf(MoonshineModel.Asset("ggml-small-q5_1.bin", 190085487L,
        "ae85e4a935d7a567bd102fe55afc16bb595bdb618e11b2fc7591bc08120411bb"))
    val bytes get() = assets.sumOf { it.bytes }
}
