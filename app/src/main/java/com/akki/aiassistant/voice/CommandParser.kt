package com.akki.aiassistant.voice

/**
 * Deterministic first-stage command classifier.
 *
 * This does not perform speech recognition or wake-word detection. It accepts
 * already-transcribed text and maps only explicit, low-risk phrases.
 */
sealed interface AssistantCommand {
    data object OpenSettings : AssistantCommand
    data object StopListening : AssistantCommand
    data object Help : AssistantCommand
    data class OpenApp(val appName: String) : AssistantCommand
    data class AskAssistant(val question: String) : AssistantCommand
    data class Unknown(val utterance: String) : AssistantCommand
}

class CommandParser {
    fun parse(transcript: String): AssistantCommand {
        val normalized = transcript.trim().lowercase()
        if (normalized.isBlank()) return AssistantCommand.Unknown("")

        return when {
            normalized in setOf("help", "what can you do", "show commands", "madad", "madad karo", "kya kar sakte ho") ->
                AssistantCommand.Help

            normalized in setOf("stop listening", "stop assistant", "go to sleep", "sunna band karo", "band karo", "ruk jao") ->
                AssistantCommand.StopListening

            normalized in setOf("open settings", "assistant settings", "settings kholo", "setting kholo") ->
                AssistantCommand.OpenSettings

            normalized.startsWith("open ") ->
                appCommand(normalized.removePrefix("open ").trim(), transcript)

            normalized.startsWith("kholo ") ->
                appCommand(normalized.removePrefix("kholo ").trim(), transcript)

            normalized.startsWith("ask ") ->
                AssistantCommand.AskAssistant(normalized.removePrefix("ask ").trim())

            else -> AssistantCommand.Unknown(transcript.trim())
        }
    }

    private fun appCommand(appName: String, originalTranscript: String): AssistantCommand =
        if (appName.isBlank()) AssistantCommand.Unknown(originalTranscript.trim())
        else AssistantCommand.OpenApp(appName)
}
