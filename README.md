# Whispr for Android

**Hold, speak, release.** Clean text lands wherever your cursor is.

Whispr is a native Kotlin & Jetpack Compose voice dictation studio for Android featuring a system-wide floating waveform pill, Accessibility auto-paste, Command Mode rewrites, and three selectable speech/AI engines.

## Highlights

- **Floating Pill & Auto-Paste**: Drag the floating waveform pill over any app. Hold to talk (or double-tap for hands-free lock) and Whispr pastes clean text straight into focused fields.
- **Command Mode ("Hey Whispr, …")**: Highlight text in another app, hold the pill, and give an instruction such as *"Hey Whispr, make this more formal"* to rewrite it in place.
- **3 Selectable Engines**:
  - **Built-in Gemini AI**: Zero-setup multimodal audio transcription and smart cleanup via Firebase AI Logic.
  - **Cloud Whisper via Groq**: Whisper v3 Turbo + Groq Chat using your optional local Groq API key.
  - **On-Device Speech**: Android `SpeechRecognizer` with optional AI cleanup.
- **Styles, Dictionary & Snippets**: Choose Clean, Email, Chat, AI prompt, Notes, Custom, or Raw styles, define custom word spellings, and expand spoken trigger phrases.
- **Cloud Sync**: Signed-in Google accounts sync styles, dictionary terms, snippets, and dictation history via Firebase Firestore.

## Setup

1. Sign in with your Google account when opening the app.
2. Grant **Microphone** permission to dictate in the studio.
3. Optional for cross-app dictation: grant **Display over other apps** and enable **Whispr Auto-Paste & Command Mode** in Android Accessibility settings.

## Google sign-in setup (important)

Google sign-in only works when the **SHA-1 fingerprint of the key that signed the APK** is registered for the
Android app in Firebase. This repo ships a fixed `debug.keystore` so every local and CI debug build is signed
with the same key:

```
SHA-1:   71:02:49:B4:3F:1D:80:70:CA:15:5B:8B:A6:7C:C0:FE:3D:B7:D1:AC
SHA-256: 0B:4B:68:95:EB:B7:1A:89:1D:C8:5D:C5:F7:F8:74:AF:64:54:A6:FE:23:1A:AF:65:80:50:25:41:4C:11:3A:31
```

1. Firebase console → Project settings → your Android app (`com.aistudio.voxadictation.lxdhux`) → **Add fingerprint**
   and paste the SHA-1 (and SHA-256) above.
2. Make sure **Google** is enabled under Authentication → Sign-in method.
3. Download the fresh `google-services.json` and replace `app/google-services.json`.
4. Rebuild and reinstall.

The application ID is intentionally unchanged (it must match Firebase); only the visible app name is **Whispr**.

## Android builds

The Gradle wrapper, JDK version (`.java-version`), Android SDK level, and plugin/dependency versions are checked in.
Build locally with JDK 21 and `./gradlew :app:assembleRelease`. Release APKs are signed with the repository's
stable debug key so they can be sideloaded and upgraded consistently; this key is for testing/distribution outside
Google Play only. A Play Store release needs a private production signing key stored as a GitHub Actions secret.
Gradle dependency locks are checked in at `app/gradle.lockfile` to keep resolved dependencies reproducible.
