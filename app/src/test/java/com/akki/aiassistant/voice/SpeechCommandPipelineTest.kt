package com.akki.aiassistant.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechCommandPipelineTest {
    private val pipeline = SpeechCommandPipeline()

    @Test fun parsesEnglishCommandFromFirstCandidate() {
        assertEquals(
            AssistantCommand.OpenApp("youtube"),
            pipeline.process(listOf("open youtube", "open you tube"))
        )
    }

    @Test fun parsesHindiCommandFromRecognitionAlternative() {
        assertEquals(
            AssistantCommand.OpenSettings,
            pipeline.process(listOf("settings kholo", "setting kholo"))
        )
    }

    @Test fun skipsUnknownCandidateWhenLaterAlternativeIsRecognized() {
        assertEquals(
            AssistantCommand.StopListening,
            pipeline.process(listOf("some unclear phrase", "sunna band karo"))
        )
    }

    @Test fun preservesFirstCandidateWhenNoCommandMatches() {
        assertEquals(
            AssistantCommand.Unknown("turn on the fan"),
            pipeline.process(listOf("  turn on the fan  ", "switch fan on"))
        )
    }

    @Test fun emptyCandidatesReturnEmptyUnknown() {
        assertEquals(AssistantCommand.Unknown(""), pipeline.process(emptyList()))
    }

    @Test fun blankCandidatesAreIgnored() {
        assertEquals(
            AssistantCommand.Help,
            pipeline.process(listOf(" ", "madad karo"))
        )
    }
}
