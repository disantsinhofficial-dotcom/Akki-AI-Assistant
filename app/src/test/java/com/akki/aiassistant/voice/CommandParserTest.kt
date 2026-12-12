package com.akki.aiassistant.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class CommandParserTest {
    private val parser = CommandParser()

    @Test fun recognizesStopListening() {
        assertEquals(AssistantCommand.StopListening, parser.parse("Stop listening"))
    }

    @Test fun recognizesSettings() {
        assertEquals(AssistantCommand.OpenSettings, parser.parse("open settings"))
    }

    @Test fun extractsAppName() {
        assertEquals(AssistantCommand.OpenApp("youtube"), parser.parse("Open YouTube"))
    }

    @Test fun preservesQuestionText() {
        assertEquals(AssistantCommand.AskAssistant("what time is it"), parser.parse("Ask what time is it"))
    }

    @Test fun blankInputIsUnknown() {
        assertEquals(AssistantCommand.Unknown(""), parser.parse("   "))
    }

    @Test fun recognizesHindiStopPhrase() {\n        assertEquals(AssistantCommand.StopListening, parser.parse("sunna band karo"))\n    }\n\n    @Test fun recognizesHindiSettingsPhrase() {\n        assertEquals(AssistantCommand.OpenSettings, parser.parse("settings kholo"))\n    }\n\n    @Test fun extractsAppNameFromHindiOpenPhrase() {\n        assertEquals(AssistantCommand.OpenApp("youtube"), parser.parse("kholo youtube"))\n    }\n\n    @Test fun unsupportedPhraseDoesNotInventAction() {
        assertEquals(AssistantCommand.Unknown("turn off the lights"), parser.parse("turn off the lights"))
    }
}
