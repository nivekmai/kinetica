package com.kinetica.keyboard.ui

/** Start on down. Only a tap that began idle can leave recording on after lift. */
internal class VoiceHold(private val longPressMs: Int) {
    class Press(val wasRecording: Boolean, val release: (pause: Boolean) -> Unit)

    private var owner = -1
    private var press: Press? = null
    val active get() = owner != -1

    fun begin(pointer: Int, next: Press) {
        cancel()
        owner = pointer
        press = next
    }

    fun lift(pointer: Int, durationMs: Long) {
        if (pointer == owner) releaseOnce(durationMs >= longPressMs)
    }

    fun cancel() {
        owner = -1
        releaseOnce(true)
    }

    private fun releaseOnce(forcePause: Boolean) {
        val current = press ?: return
        press = null
        current.release(forcePause || current.wasRecording)
    }
}
