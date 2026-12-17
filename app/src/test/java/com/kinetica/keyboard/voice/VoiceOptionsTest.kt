package com.kinetica.keyboard.voice

import org.junit.Assert.*
import org.junit.Test

class VoiceOptionsTest {
    private fun read(values: Map<String, Any>, bundled: Boolean = true, android: Boolean = true, llm: Boolean = true) =
        VoiceOptions.resolve(values, bundled, android, llm)
    @Test fun moonshineOriginalOutputSuppressesAllExtraPassesWithoutDeletingPreferences() {
        val values = mapOf<String, Any>(MoonshineModel.ENGINE_PREF to MoonshineModel.MEDIUM,
            MoonshineModel.RAW_PREF to true, VoiceOptions.MOONSHINE_PUNCTUATION to PunctuationText.SMALL,
            VoiceOptions.MOONSHINE_FAST to true, VoiceOptions.MOONSHINE_CLEANUP to true)
        val raw = read(values)
        assertEquals(PunctuationText.OFF, raw.punctuation)
        assertFalse(raw.fastFormatting)
        assertFalse(raw.automaticCleanup)
        assertFalse(raw.cleanupAvailable)
        val extra = read(values + (MoonshineModel.RAW_PREF to false))
        assertEquals(PunctuationText.SMALL, extra.punctuation)
        assertTrue(extra.fastFormatting)
        assertTrue(extra.automaticCleanup)
    }
    @Test fun googleFormattingCanNeverBeEffectiveForMoonshine() {
        val values = mapOf<String, Any>(MoonshineModel.ENGINE_PREF to MoonshineModel.MEDIUM,
            MoonshineModel.RAW_PREF to false, VoiceOptions.MOONSHINE_PUNCTUATION to PunctuationText.ANDROID)
        assertEquals(PunctuationText.OFF, read(values).punctuation)
    }
    @Test fun changingMoonshineChoicesDoesNotOverwriteGoogleChoices() {
        val legacy = mapOf<String, Any>(PunctuationText.PREFERENCE to PunctuationText.ANDROID,
            FastVoiceFormatting.PREFERENCE to true, VoiceOptions.GOOGLE_CLEANUP to true)
        val migrated = legacy + VoiceOptions.migration(legacy, true)
        val edited = migrated + mapOf(VoiceOptions.MOONSHINE_PUNCTUATION to PunctuationText.SMALL,
            VoiceOptions.MOONSHINE_FAST to false, VoiceOptions.MOONSHINE_CLEANUP to false,
            MoonshineModel.RAW_PREF to false)
        val google = read(edited + (MoonshineModel.ENGINE_PREF to MoonshineModel.GOOGLE))
        assertEquals(PunctuationText.ANDROID, google.punctuation)
        assertTrue(google.fastFormatting)
        assertTrue(google.automaticCleanup)
        val moonshine = read(edited + (MoonshineModel.ENGINE_PREF to MoonshineModel.MEDIUM))
        assertEquals(PunctuationText.SMALL, moonshine.punctuation)
        assertFalse(moonshine.fastFormatting)
        assertFalse(moonshine.automaticCleanup)
        assertTrue(VoiceOptions.migration(edited, true).isEmpty())
    }
    @Test fun migrationPreservesExistingDisabledCleanupAndCapitalization() {
        val legacy = mapOf<String, Any>(FastVoiceFormatting.PREFERENCE to false,
            VoiceOptions.GOOGLE_CLEANUP to false, PunctuationText.PREFERENCE to PunctuationText.OFF,
            MoonshineModel.ENGINE_PREF to MoonshineModel.MEDIUM, MoonshineModel.RAW_PREF to false)
        val result = read(legacy + VoiceOptions.migration(legacy, true))
        assertFalse(result.fastFormatting)
        assertFalse(result.automaticCleanup)
        assertEquals(PunctuationText.OFF, result.punctuation)
    }
    @Test fun migrationDoesNotTurnIgnoredAndroidPunctuationIntoMoonshineCleanup() {
        val legacy = mapOf<String, Any>(PunctuationText.PREFERENCE to PunctuationText.ANDROID)
        assertEquals(PunctuationText.OFF, VoiceOptions.migration(legacy, true)[VoiceOptions.MOONSHINE_PUNCTUATION])
    }
    @Test fun missingBuildFeaturesDoNotLeaveInvisibleOptionsRunning() {
        assertEquals(PunctuationText.OFF, read(mapOf(PunctuationText.PREFERENCE to PunctuationText.SMALL), bundled = false).punctuation)
        assertEquals(PunctuationText.OFF, read(mapOf(PunctuationText.PREFERENCE to PunctuationText.ANDROID), android = false).punctuation)
        val options = read(mapOf(VoiceOptions.GOOGLE_CLEANUP to true), llm = false)
        assertFalse(options.automaticCleanup)
        assertFalse(options.cleanupAvailable)
    }
    @Test fun googleIgnoresMoonshineRawSwitchAndUsesItsOwnCleanupToggle() {
        val values = mapOf<String, Any>(MoonshineModel.RAW_PREF to true,
            VoiceOptions.GOOGLE_CLEANUP to false, VoiceOptions.MOONSHINE_CLEANUP to true)
        assertFalse(read(values).modelOutputOnly)
        assertFalse(read(values).automaticCleanup)
        assertTrue(read(values).cleanupAvailable)
        assertNotEquals(VoiceOptions.cleanupKey(MoonshineModel.GOOGLE), VoiceOptions.cleanupKey(MoonshineModel.MEDIUM))
    }
    @Test fun hexDefaultsToItsOwnTranscriptionWithoutExtraPasses() {
        val result = read(mapOf(MoonshineModel.ENGINE_PREF to HexModel.ENGINE))
        assertTrue(result.hex)
        assertTrue(result.modelOutputOnly)
        assertFalse(result.automaticCleanup)
        assertFalse(result.fastFormatting)
        assertEquals(PunctuationText.OFF, result.punctuation)
    }
    @Test fun hexPreferencesAreIndependentAndAndroidFormattingIsUnavailable() {
        val values = mapOf<String, Any>(MoonshineModel.ENGINE_PREF to HexModel.ENGINE,
            HexModel.RAW_PREF to false, VoiceOptions.GOOGLE_CLEANUP to true,
            VoiceOptions.MOONSHINE_FAST to true,
            VoiceOptions.punctuationKey(HexModel.ENGINE) to PunctuationText.ANDROID)
        val result = read(values)
        assertFalse(result.automaticCleanup)
        assertFalse(result.fastFormatting)
        assertEquals(PunctuationText.OFF, result.punctuation)
        val extra = read(values + mapOf(VoiceOptions.cleanupKey(HexModel.ENGINE) to true,
            VoiceOptions.fastKey(HexModel.ENGINE) to true,
            VoiceOptions.punctuationKey(HexModel.ENGINE) to PunctuationText.SMALL))
        assertTrue(extra.automaticCleanup)
        assertTrue(extra.fastFormatting)
        assertEquals(PunctuationText.SMALL, extra.punctuation)
        assertFalse(read(values + (HexModel.RAW_PREF to true)).cleanupAvailable)
    }
}
