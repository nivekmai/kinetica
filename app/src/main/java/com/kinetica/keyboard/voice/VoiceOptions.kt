package com.kinetica.keyboard.voice

/** Shared settings policy for the UI and a running dictation session. No Android dependencies. */
data class VoiceOptions(
    val engine: String,
    val modelOutputOnly: Boolean,
    val punctuation: String,
    val fastFormatting: Boolean,
    val automaticCleanup: Boolean,
    val cleanupAvailable: Boolean,
) {
    val moonshine get() = engine == MoonshineModel.MEDIUM
    val hex get() = engine == HexModel.ENGINE
    val localModel get() = moonshine || hex
    companion object {
        const val WIFI = "model_downloads_wifi_only"
        const val MOONSHINE_PUNCTUATION = "moonshine_punctuation_mode"
        const val MOONSHINE_FAST = "moonshine_fast_formatting"
        const val MOONSHINE_CLEANUP = "moonshine_automatic_cleanup"
        const val GOOGLE_CLEANUP = "automatic_cleanup"
        fun rawKey(engine: String) = if (engine == HexModel.ENGINE) HexModel.RAW_PREF else MoonshineModel.RAW_PREF
        fun punctuationKey(engine: String) = when (engine) {
            HexModel.ENGINE -> "hex_punctuation_mode"
            MoonshineModel.MEDIUM -> MOONSHINE_PUNCTUATION
            else -> PunctuationText.PREFERENCE
        }
        fun fastKey(engine: String) = when (engine) {
            HexModel.ENGINE -> "hex_fast_formatting"
            MoonshineModel.MEDIUM -> MOONSHINE_FAST
            else -> FastVoiceFormatting.PREFERENCE
        }
        fun cleanupKey(engine: String) = when (engine) {
            HexModel.ENGINE -> "hex_automatic_cleanup"
            MoonshineModel.MEDIUM -> MOONSHINE_CLEANUP
            else -> GOOGLE_CLEANUP
        }
        private fun legacyPunctuation(values: Map<String, *>, bundled: Boolean): String =
            values[PunctuationText.PREFERENCE] as? String ?: if (bundled) PunctuationText.SMALL
            else if (values["android_formatting"] != false) PunctuationText.ANDROID else PunctuationText.OFF

        /** Snapshot legacy shared settings once; switching engines must never copy them again. */
        fun migration(values: Map<String, *>, bundled: Boolean): Map<String, Any> = buildMap {
            if (!values.containsKey(MOONSHINE_PUNCTUATION)) put(MOONSHINE_PUNCTUATION,
                legacyPunctuation(values, bundled).takeUnless { it == PunctuationText.ANDROID } ?: PunctuationText.OFF)
            if (!values.containsKey(MOONSHINE_FAST)) put(MOONSHINE_FAST, values[FastVoiceFormatting.PREFERENCE] as? Boolean ?: true)
            if (!values.containsKey(MOONSHINE_CLEANUP)) put(MOONSHINE_CLEANUP, values[GOOGLE_CLEANUP] as? Boolean ?: true)
        }

        fun resolve(values: Map<String, *>, bundled: Boolean, androidFormatting: Boolean, llm: Boolean): VoiceOptions {
            val engine = (values[MoonshineModel.ENGINE_PREF] as? String)?.takeIf { it in setOf(MoonshineModel.MEDIUM, HexModel.ENGINE) } ?: MoonshineModel.GOOGLE
            val local = engine != MoonshineModel.GOOGLE
            val raw = local && values[rawKey(engine)] != false
            val saved = values[punctuationKey(engine)] as? String ?: if (engine == HexModel.ENGINE) PunctuationText.OFF else legacyPunctuation(values, bundled)
            val punctuation = when {
                raw -> PunctuationText.OFF
                saved == PunctuationText.SMALL && bundled -> PunctuationText.SMALL
                saved == PunctuationText.ANDROID && !local && androidFormatting -> PunctuationText.ANDROID
                else -> PunctuationText.OFF
            }
            return VoiceOptions(engine, raw, punctuation,
                !raw && (values[fastKey(engine)] as? Boolean ?: (engine != HexModel.ENGINE)),
                !raw && llm && (values[cleanupKey(engine)] as? Boolean ?: (engine != HexModel.ENGINE)),
                !raw && llm)
        }
    }
}
