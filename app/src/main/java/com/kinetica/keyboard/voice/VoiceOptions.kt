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
    companion object {
        const val WIFI = "model_downloads_wifi_only"
        const val MOONSHINE_PUNCTUATION = "moonshine_punctuation_mode"
        const val MOONSHINE_FAST = "moonshine_fast_formatting"
        const val MOONSHINE_CLEANUP = "moonshine_automatic_cleanup"
        const val GOOGLE_CLEANUP = "automatic_cleanup"
        fun punctuationKey(engine: String) = if (engine == MoonshineModel.MEDIUM) MOONSHINE_PUNCTUATION else PunctuationText.PREFERENCE
        fun fastKey(engine: String) = if (engine == MoonshineModel.MEDIUM) MOONSHINE_FAST else FastVoiceFormatting.PREFERENCE
        fun cleanupKey(engine: String) = if (engine == MoonshineModel.MEDIUM) MOONSHINE_CLEANUP else GOOGLE_CLEANUP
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
            val engine = if (values[MoonshineModel.ENGINE_PREF] == MoonshineModel.MEDIUM) MoonshineModel.MEDIUM else MoonshineModel.GOOGLE
            val moonshine = engine == MoonshineModel.MEDIUM
            val raw = moonshine && values[MoonshineModel.RAW_PREF] != false
            val saved = values[punctuationKey(engine)] as? String ?: legacyPunctuation(values, bundled)
            val punctuation = when {
                raw -> PunctuationText.OFF
                saved == PunctuationText.SMALL && bundled -> PunctuationText.SMALL
                saved == PunctuationText.ANDROID && !moonshine && androidFormatting -> PunctuationText.ANDROID
                else -> PunctuationText.OFF
            }
            return VoiceOptions(engine, raw, punctuation,
                !raw && values[fastKey(engine)] != false,
                !raw && llm && values[cleanupKey(engine)] != false,
                !raw && llm)
        }
    }
}
