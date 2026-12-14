package com.akki.aiassistant.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechCommandCoordinatorTest {
    private class RecordingCallbacks : SpeechCommandCoordinator.Callbacks {
        val partials = mutableListOf<String>()
        val commands = mutableListOf<AssistantCommand>()
        val failures = mutableListOf<RecognitionFailure>()

        override fun onPartialTranscript(text: String) { partials += text }
        override fun onCommand(command: AssistantCommand) { commands += command }
        override fun onRecognitionFailure(failure: RecognitionFailure) { failures += failure }
    }

    @Test fun partialTranscriptIsTrimmedAndForwarded() {
        val callbacks = RecordingCallbacks()
        val coordinator = SpeechCommandCoordinator(callbacks = callbacks)
        coordinator.onPartialResult("  open youtube ")
        coordinator.onPartialResult(" ")
        assertEquals(listOf("open youtube"), callbacks.partials)
    }

    @Test fun finalHindiTranscriptIsClassified() {
        val callbacks = RecordingCallbacks()
        val coordinator = SpeechCommandCoordinator(callbacks = callbacks)
        coordinator.onFinalResults(listOf("settings kholo"))
        assertEquals(listOf(AssistantCommand.OpenSettings), callbacks.commands)
    }

    @Test fun finalUnknownTranscriptIsPreserved() {
        val callbacks = RecordingCallbacks()
        val coordinator = SpeechCommandCoordinator(callbacks = callbacks)
        coordinator.onFinalResults(listOf("turn on the fan"))
        assertEquals(listOf(AssistantCommand.Unknown("turn on the fan")), callbacks.commands)
    }

    @Test fun recognitionFailureIsForwardedWithoutCommand() {
        val callbacks = RecordingCallbacks()
        val coordinator = SpeechCommandCoordinator(callbacks = callbacks)
        coordinator.onFailure(RecognitionFailure.NETWORK)
        assertEquals(listOf(RecognitionFailure.NETWORK), callbacks.failures)
        assertEquals(emptyList<AssistantCommand>(), callbacks.commands)
    }
}
