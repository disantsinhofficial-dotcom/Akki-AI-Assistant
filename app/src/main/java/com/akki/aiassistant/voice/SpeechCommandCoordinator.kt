package com.akki.aiassistant.voice

/**
 * Connects final speech-recognition transcripts to the deterministic parser.
 *
 * The coordinator only emits classified commands; it never launches apps,
 * changes settings, or performs other device actions.
 */
class SpeechCommandCoordinator(
    private val pipeline: SpeechCommandPipeline = SpeechCommandPipeline(),
    private val callbacks: Callbacks
) : AndroidSpeechRecognitionClient.Listener {

    interface Callbacks {
        fun onPartialTranscript(text: String)
        fun onCommand(command: AssistantCommand)
        fun onRecognitionFailure(failure: RecognitionFailure)
    }

    override fun onPartialResult(text: String) {
        if (text.isNotBlank()) callbacks.onPartialTranscript(text.trim())
    }

    override fun onFinalResults(candidates: List<String>) {
        callbacks.onCommand(pipeline.process(candidates))
    }

    override fun onFailure(failure: RecognitionFailure) {
        callbacks.onRecognitionFailure(failure)
    }
}
