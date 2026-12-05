package com.kinetica.keyboard.voice

/** Native snapshots repeat old lines. Commit each completed line once, replace provisional text. */
class MoonshineTranscript {
    companion object {
        /** Apply the entire snapshot before the caller renders once into the editor. */
        fun applyToDraft(draft: VoiceDraft, updates: List<Update>): Boolean {
            var hadFinalSpeech = false
            for (update in updates) {
                if (update.complete) {
                    // An empty native final retracts provisional noise instead of keeping it.
                    draft.partial("")
                    draft.finish(update.text)
                    hadFinalSpeech = hadFinalSpeech || update.text.isNotBlank()
                } else draft.partial(update.text)
            }
            return hadFinalSpeech
        }
    }
    data class Line(val id: Long, val text: String, val complete: Boolean)
    data class Update(val text: String, val complete: Boolean)
    private val completed = mutableSetOf<Long>()
    private val pending = linkedMapOf<Long, String>()
    private var partial = ""
    fun accept(lines: List<Line>): List<Update> {
        val updates = mutableListOf<Update>()
        for (line in lines) {
            if (line.id in completed) continue
            if (line.complete) {
                completed.add(line.id)
                pending.remove(line.id)
                // An empty final explicitly clears the provisional hypothesis.
                updates.add(Update(line.text.trim(), true))
            } else pending[line.id] = line.text.trim()
        }
        val next = pending.values.filter { it.isNotEmpty() }.joinToString(" ")
        if (next != partial || updates.isNotEmpty()) updates.add(Update(next, false))
        partial = next
        return updates
    }
}
