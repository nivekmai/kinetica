package com.kinetica.keyboard.ime

import org.junit.Assert.*
import org.junit.Test

/** The actual Learner owns Android-backed stores; guard every dictionary write entrance. */
class LearningPauseSourceTest {
    @Test fun pauseBlocksCountsCapitalVotesAndPhrasesBeforeAnyMutation() {
        val src = ImeSources.all().single { it.name == "Learner.kt" }.text
        for (name in listOf("learnWord", "voteCase", "forgetCase", "restoreCase", "takeBack", "learnPair", "adjustPair", "unlearnPair", "unlearnWord")) {
            val start = src.indexOf("fun $name(")
            assertTrue(name, start >= 0)
            val body = src.substring(src.indexOf('{', start) + 1).trimStart()
            assertTrue("$name may update the personal dictionary while paused", body.startsWith("if (config().learningPaused) return"))
        }
    }

    @Test fun toggleBoundaryAbandonsPendingTextRatherThanLearningOrCorrectingIt() {
        val src = ImeSources.declaring("class KineticaIME").text
        val block = src.substringAfter("if (config.learningPaused != previous.learningPaused) {").substringBefore("\n            }")
        for (call in listOf("autospace.cancel()", "commit.abandonWord()", "composer?.reset()", "forgetCommitMarks()", "learner.forgetLearningContext()")) assertTrue(call, block.contains(call))
        assertFalse(block.contains("finalizePendingWord()"))
        val commands = ImeSources.declaring("fun toggleLearningAutocorrect()").text
        val toggle = commands.substringAfter("fun toggleLearningAutocorrect() {").substringBefore("\n    }")
        assertTrue(toggle.contains("Prefs.LEARNING_PAUSED"))
        assertFalse(toggle.contains("Prefs.AUTOCORRECT_LEVEL"))
    }
}
