package com.akki.aiassistant.voice

import org.junit.Assert.*
import org.junit.Test

class RecognitionSessionGuardTest {
    @Test fun beginPreventsConcurrentSession() {
        val guard = RecognitionSessionGuard()
        assertNotNull(guard.begin())
        assertNull(guard.begin())
        assertFalse(guard.isIdle)
    }

    @Test fun stoppingKeepsCurrentCallbackValidUntilCompletion() {
        val guard = RecognitionSessionGuard()
        val token = guard.begin()!!
        assertTrue(guard.markStopping())
        assertTrue(guard.isCurrent(token))
        assertTrue(guard.finish(token))
        assertTrue(guard.isIdle)
        assertFalse(guard.isCurrent(token))
    }

    @Test fun cancelInvalidatesOldCallbacksAndAllowsNewSession() {
        val guard = RecognitionSessionGuard()
        val oldToken = guard.begin()!!
        assertTrue(guard.cancel())
        assertFalse(guard.isCurrent(oldToken))
        val newToken = guard.begin()!!
        assertNotEquals(oldToken, newToken)
        assertFalse(guard.finish(oldToken))
        assertTrue(guard.isCurrent(newToken))
    }

    @Test fun releaseIsTerminalAndInvalidatesCallbacks() {
        val guard = RecognitionSessionGuard()
        val token = guard.begin()!!
        guard.release()
        assertTrue(guard.isReleased)
        assertFalse(guard.isCurrent(token))
        assertNull(guard.begin())
        assertFalse(guard.cancel())
    }

    @Test fun duplicateFinishAndStopAreIgnored() {
        val guard = RecognitionSessionGuard()
        val token = guard.begin()!!
        assertTrue(guard.finish(token))
        assertFalse(guard.finish(token))
        assertFalse(guard.markStopping())
    }
}
