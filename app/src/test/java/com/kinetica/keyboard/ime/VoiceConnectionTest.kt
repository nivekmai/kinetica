package com.kinetica.keyboard.ime

import android.view.inputmethod.InputConnection
import java.lang.reflect.Proxy
import org.junit.Assert.*
import org.junit.Test

class VoiceConnectionTest {
    private val calls = mutableListOf<String>()
    private fun editor(deleteOk: Boolean = true) = Proxy.newProxyInstance(
        InputConnection::class.java.classLoader, arrayOf(InputConnection::class.java)
    ) { _, method, _ ->
        calls.add(method.name)
        method.name != "deleteSurroundingText" || deleteOk
    } as InputConnection

    @Test fun lateVoiceUpdateCannotEditAnotherFieldOrTerminal() {
        val initial = editor()
        var current = editor()
        var raw = false
        val helper = InputConnectionHelper({ current }, { raw })
        assertFalse(helper.replaceVoiceText(initial, 4, "next").committed)
        current = initial
        raw = true
        assertFalse(helper.replaceVoiceText(initial, 4, "next").committed)
        assertTrue(calls.isEmpty())
    }

    @Test fun failedVoiceDeletionDoesNotDuplicateTextOrLeaveABatchOpen() {
        val field = editor(deleteOk = false)
        val helper = InputConnectionHelper({ field })
        assertFalse(helper.replaceVoiceText(field, 4, "next").committed)
        assertEquals(listOf("beginBatchEdit", "deleteSurroundingText", "endBatchEdit"), calls)
    }
}
