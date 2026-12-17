package com.kinetica.keyboard.ui

/** Own the gesture until all fingers lift, but pause on the original finger's release. */
internal class VoiceHold {
    private var owner = -1
    private var pause: (() -> Unit)? = null
    val active get() = owner != -1

    fun begin(pointer: Int, release: () -> Unit) {
        cancel()
        owner = pointer
        pause = release
    }

    fun lift(pointer: Int) {
        if (pointer == owner) releaseOnce()
    }

    fun cancel() {
        owner = -1
        releaseOnce()
    }

    private fun releaseOnce() {
        val action = pause
        pause = null
        action?.invoke()
    }
}
