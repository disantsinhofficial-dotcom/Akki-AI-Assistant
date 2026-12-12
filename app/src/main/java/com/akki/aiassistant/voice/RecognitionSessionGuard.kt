package com.akki.aiassistant.voice

/**
 * Main-thread session token guard for SpeechRecognizer callbacks.
 * Tokens invalidate callbacks from cancelled, completed, or released sessions.
 */
internal class RecognitionSessionGuard {
    private enum class State { IDLE, LISTENING, STOPPING, RELEASED }

    private var state = State.IDLE
    private var generation = 0L

    val isIdle: Boolean get() = state == State.IDLE
    val isReleased: Boolean get() = state == State.RELEASED

    fun begin(): Long? {
        if (state != State.IDLE) return null
        generation += 1
        state = State.LISTENING
        return generation
    }

    fun isCurrent(token: Long): Boolean =
        token == generation && (state == State.LISTENING || state == State.STOPPING)

    fun markStopping(): Boolean {
        if (state != State.LISTENING) return false
        state = State.STOPPING
        return true
    }

    fun finish(token: Long): Boolean {
        if (token != generation || (state != State.LISTENING && state != State.STOPPING)) return false
        state = State.IDLE
        return true
    }

    fun cancel(): Boolean {
        if (state != State.LISTENING && state != State.STOPPING) return false
        generation += 1
        state = State.IDLE
        return true
    }

    fun release() {
        generation += 1
        state = State.RELEASED
    }
}
