package com.kinetica.keyboard.settings

import com.kinetica.keyboard.keys.ActionRow
import com.kinetica.keyboard.keys.EditorAction
import org.junit.Assert.*
import org.junit.Test

class LearningPauseTest {
    @Test fun pausingSuppressesAutocorrectionWithoutReplacingSavedPreferences() {
        for (level in listOf("off", "normal", "aggressive")) {
            val original = mapOf<String, Any>(Prefs.AUTOCORRECT_LEVEL to level, Prefs.LEARN_PHRASES to true)
            val before = MapPrefs.config(original)
            val paused = MapPrefs.config(original + (Prefs.LEARNING_PAUSED to true))
            assertTrue(paused.learningPaused)
            assertNull(paused.autocorrectConfidence)
            assertEquals(before.peckMode, paused.peckMode)
            assertEquals(before.learnPhrases, paused.learnPhrases)
            assertEquals(before.language, paused.language)
            val resumed = MapPrefs.config(original + (Prefs.LEARNING_PAUSED to false))
            assertFalse(resumed.learningPaused)
            assertEquals(before.autocorrectConfidence, resumed.autocorrectConfidence)
        }
    }

    @Test fun toggleIsAvailableForEdgeSwipesChordsAndNamedAlternates() {
        val action = EditorAction.TOGGLE_LEARNING_AUTOCORRECT
        val kind = ShortcutKind.Action(action)
        assertTrue(kind in ShortcutKinds.edgeSwipes)
        assertTrue(kind in ShortcutKinds.chords)
        assertEquals(kind, ShortcutKinds.decode(ShortcutKinds.encode(kind, "")).first)
        assertEquals(action, ActionRow.tokenAction(":toggle_learning_autocorrect"))
        assertEquals(action, EditorAction.of(action.output))
        assertTrue(action in ActionRow.ALL)
    }
}
