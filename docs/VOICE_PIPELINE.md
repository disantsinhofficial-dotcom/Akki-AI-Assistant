# Voice pipeline contract

## Current milestone: transcript-to-command core

The first deterministic command parser accepts text produced by a future speech
recognizer and returns a typed command. It does not access the microphone, run a
wake-word model, launch apps, or execute device actions.

## Planned pipeline

1. User-controlled microphone foreground service and explicit permission state.
2. Audio capture abstraction with lifecycle and cancellation.
3. Acoustic wake-word detector (separate from speech-to-text; no transcript
   substring matching as a substitute).
4. Speech-to-text adapters: Android SpeechRecognizer and optional offline engine.
5. Transcript normalization and typed command parsing.
6. Permission-gated command execution with confirmation for sensitive actions.
7. Transcript/status overlay and accessibility-safe interaction.
8. Hindi/English locale tests, device tests, battery/lifecycle tests.

## Safety and platform constraints

Android may deny microphone foreground-service starts when background-start
restrictions apply. Force Stop disables the app until the user launches it again.
No promise is made that OEM battery management will preserve continuous listening.
A system speech recognizer may play its own audio cues; suppressing those cues is
not guaranteed across providers or devices.

## Release policy

Do not add an APK artifact or release workflow until the owner explicitly asks
for an APK after the agreed completion criteria are met. CI may run source,
unit, lint, and instrumentation checks; CI validation is not an APK delivery.
