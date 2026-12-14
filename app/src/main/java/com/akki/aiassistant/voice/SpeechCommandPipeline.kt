package com.akki.aiassistant.voice

/**
 * Converts recognizer alternatives into one deterministic assistant command.
 *
 * Recognition alternatives are considered in the order supplied by Android.
 * The first recognized command wins; if none are recognized, the first
 * non-blank transcript is preserved as Unknown for a conversational fallback.
 * This class never executes device actions.
 */
class SpeechCommandPipeline(
    private val parser: CommandParser = CommandParser()
) {
    fun process(candidates: List<String>): AssistantCommand {
        val transcripts = candidates.map(String::trim).filter(String::isNotEmpty)
        if (transcripts.isEmpty()) return AssistantCommand.Unknown("")

        for (transcript in transcripts) {
            val command = parser.parse(transcript)
            if (command !is AssistantCommand.Unknown) return command
        }
        return AssistantCommand.Unknown(transcripts.first())
    }
}
