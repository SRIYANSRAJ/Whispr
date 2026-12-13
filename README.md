# Voxa for Android

**Hold, speak, release.** Clean text lands wherever your cursor is.

Voxa is a native Kotlin & Jetpack Compose voice dictation studio for Android featuring a system-wide floating waveform pill, Accessibility auto-paste, Command Mode rewrites, and three selectable speech/AI engines.

## Highlights

- **Floating Pill & Auto-Paste**: Drag the floating waveform pill over any app. Hold to talk (or double-tap for hands-free lock) and Voxa pastes clean text straight into focused fields.
- **Command Mode ("Hey Voxa, …")**: Highlight text in another app, hold the pill, and give an instruction such as *"Hey Voxa, make this more formal"* to rewrite it in place.
- **3 Selectable Engines**:
  - **Built-in Gemini AI**: Zero-setup multimodal audio transcription and smart cleanup via Firebase AI Logic.
  - **Cloud Whisper via Groq**: Whisper v3 Turbo + Groq Chat using your optional local Groq API key.
  - **On-Device Speech**: Android `SpeechRecognizer` with optional AI cleanup.
- **Styles, Dictionary & Snippets**: Choose Clean, Email, Chat, AI prompt, Notes, Custom, or Raw styles, define custom word spellings, and expand spoken trigger phrases.
- **Cloud Sync**: Signed-in Google accounts sync styles, dictionary terms, snippets, and dictation history via Firebase Firestore.

## Setup

1. Sign in with your Google account when opening the app.
2. Grant **Microphone** permission to dictate in the studio.
3. Optional for cross-app dictation: grant **Display over other apps** and enable **Voxa Auto-Paste & Command Mode** in Android Accessibility settings.
