package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class SpeechEngine(
    val id: String,
    val label: String,
    val shortLabel: String,
    val subtitle: String,
) {
    GEMINI(
        id = "gemini",
        label = "Built-in Gemini AI",
        shortLabel = "Gemini AI",
        subtitle = "Zero-setup multimodal audio transcription & smart cleanup"
    ),
    GROQ(
        id = "groq",
        label = "Cloud Whisper via Groq",
        shortLabel = "Groq Whisper",
        subtitle = "Ultra-fast Whisper v3 Turbo + Groq Chat (requires your free key)"
    ),
    ON_DEVICE(
        id = "on_device",
        label = "On-Device Speech",
        shortLabel = "On-Device",
        subtitle = "Android SpeechRecognizer with optional AI cleanup"
    );

    companion object {
        fun fromId(raw: String?): SpeechEngine =
            entries.firstOrNull { it.id == raw } ?: GEMINI
    }
}

enum class DictationMode(
    val id: String,
    val title: String,
    val description: String,
    val prompt: String,
) {
    CLEAN(
        id = "clean",
        title = "Clean",
        description = "Removes ums and repeats, fixes punctuation. Keeps your words.",
        prompt = "Clean up this dictated text: remove filler words (um, uh, like, you know), false starts and repetitions, fix punctuation, capitalization and obvious mis-hearings. Keep the speaker's wording, tone and meaning. If the speaker corrects themselves (\"no wait, I mean…\"), keep only the correction."
    ),
    EMAIL(
        id = "email",
        title = "Email",
        description = "Polished, friendly and professional, with paragraphs.",
        prompt = "Turn this dictated text into a polished, friendly, professional email body. Use short paragraphs. Keep every fact and request. Do not invent a subject, names or a signature that were not said."
    ),
    CHAT(
        id = "chat",
        title = "Chat",
        description = "Short and casual for Slack, Discord or texts.",
        prompt = "Turn this dictated text into a short, casual chat message for Slack or a text. Lowercase is fine, no greeting or sign-off, keep it brief and natural."
    ),
    PROMPT(
        id = "prompt",
        title = "AI prompt",
        description = "Clear, structured instructions for coding assistants or ChatGPT.",
        prompt = "Turn this dictated text into a clear, well-structured prompt for an AI coding assistant. Keep every requirement, file name and technical term exactly. Use short paragraphs or a numbered list of steps where it helps. Do not add requirements that were not said."
    ),
    NOTES(
        id = "notes",
        title = "Notes",
        description = "Bullet points you can scan later.",
        prompt = "Turn this dictated text into concise bullet-point notes using \"- \" bullets. Keep every fact, number, name and action item."
    ),
    CUSTOM(
        id = "custom",
        title = "Custom",
        description = "Your own instructions, below.",
        prompt = ""
    ),
    RAW(
        id = "raw",
        title = "Raw",
        description = "Exactly what the engine heard. No AI.",
        prompt = ""
    );

    companion object {
        fun fromId(raw: String?): DictationMode =
            entries.firstOrNull { it.id == raw } ?: CLEAN
    }
}

data class LanguageOption(val code: String, val label: String)

val WHISPR_LANGUAGES = listOf(
    LanguageOption("en", "English"),
    LanguageOption("es", "Spanish"),
    LanguageOption("fr", "French"),
    LanguageOption("de", "German"),
    LanguageOption("pt", "Portuguese"),
    LanguageOption("ko", "Korean"),
    LanguageOption("ja", "Japanese"),
    LanguageOption("zh", "Chinese"),
    LanguageOption("auto", "Auto-detect"),
)

enum class AudioDevicePreference(val id: String, val label: String) {
    SYSTEM_DEFAULT("default", "System default"),
    BUILT_IN_MIC("builtin", "Built-in microphone"),
    BLUETOOTH_HEADSET("bluetooth", "Bluetooth headset"),
    WIRED_HEADSET("wired", "Wired / USB microphone");

    companion object {
        fun fromId(raw: String?): AudioDevicePreference =
            entries.firstOrNull { it.id == raw } ?: SYSTEM_DEFAULT
    }
}

@Keep
@IgnoreExtraProperties
data class UserConfig(
    val userId: String = "",
    val engine: String = SpeechEngine.GEMINI.id,
    val mode: String = DictationMode.CLEAN.id,
    val lang: String = "en",
    val wakeName: String = "Whispr",
    val customInstructions: String = "Write like a confident founder: short sentences, no fluff.",
    val autoPaste: Boolean = true,
    val aiClean: Boolean = true,
    val handsFree: Boolean = true,
    val notifyOnPaste: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedEngine(): SpeechEngine = SpeechEngine.fromId(engine)
    fun resolvedMode(): DictationMode = DictationMode.fromId(mode)
}

@Keep
@IgnoreExtraProperties
data class DictationEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rawText: String = "",
    val outputText: String = "",
    val wordCount: Long = 0L,
    val rawWordCount: Long = 0L,
    val durationSecs: Double = 0.0,
    val mode: String = DictationMode.CLEAN.id,
    val engine: String = SpeechEngine.GEMINI.id,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DictionaryTerm(
    @DocumentId val id: String = "",
    val userId: String = "",
    val heardAs: String = "",
    val writeAs: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Snippet(
    @DocumentId val id: String = "",
    val userId: String = "",
    val trigger: String = "",
    val expansionText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UsageEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val durationSecs: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class LocalPrefs(
    val groqApiKey: String = "",
    val preferredMicType: AudioDevicePreference = AudioDevicePreference.SYSTEM_DEFAULT,
    val floatingPillEnabled: Boolean = false,
    val pillOffsetX: Int = Int.MIN_VALUE,
    val pillOffsetY: Int = Int.MIN_VALUE,
)

sealed interface DictationPhase {
    data object Idle : DictationPhase
    data class Recording(
        val isHandsFreeLocked: Boolean = false,
        val elapsedSecs: Double = 0.0,
    ) : DictationPhase
    data object Transcribing : DictationPhase
    data object Thinking : DictationPhase
    data object Polishing : DictationPhase
    data object Pasting : DictationPhase
    data class Error(val message: String) : DictationPhase

    val isBusy: Boolean
        get() = this is Transcribing || this is Thinking || this is Polishing || this is Pasting
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class WhisprFeatureGuide(
    val number: String,
    val title: String,
    val description: String,
    val example: String,
)

val WHISPR_FEATURE_GUIDES = listOf(
    WhisprFeatureGuide(
        "01",
        "Hold to talk",
        "Hold the talk button or floating pill, speak, and let go. Text lands directly at your cursor in any app.",
        "Enable the Floating Pill in Settings for system-wide capture."
    ),
    WhisprFeatureGuide(
        "02",
        "Hands-free",
        "For long dictations, double-tap the talk control to lock recording on. Tap once more to finish.",
        "Tap, tap, talk as long as you want, tap."
    ),
    WhisprFeatureGuide(
        "03",
        "Auto clean-up",
        "Removes ums and false starts, adds punctuation and capital letters automatically.",
        "\"um so like send it tomorrow\" becomes \"Send it tomorrow.\""
    ),
    WhisprFeatureGuide(
        "04",
        "Backtrack",
        "Change your mind mid-sentence and Whispr keeps only the corrected version.",
        "\"Coffee at 2, actually 3\" becomes \"Coffee at 3.\""
    ),
    WhisprFeatureGuide(
        "05",
        "Smart lists",
        "Say numbers or \"first, second\" and Whispr formats your items as a numbered list.",
        "\"one eggs two milk three bread\" becomes a 3-line list."
    ),
    WhisprFeatureGuide(
        "06",
        "Voice commands",
        "Say \"new line\" or \"new paragraph\" for breaks. End with \"press enter\" to submit after pasting.",
        "\"Sounds good new line thanks press enter\""
    ),
    WhisprFeatureGuide(
        "07",
        "Command Mode",
        "Select text in any app, hold the pill and say \"Hey Whispr\" plus an instruction to rewrite it in place.",
        "\"Hey Whispr, make this more formal\""
    ),
    WhisprFeatureGuide(
        "08",
        "Styles",
        "Pick how Whispr writes: Clean, Email, Chat, AI prompt, Notes, Raw, or your own Custom style.",
        "Open the Style tab and tap any card."
    ),
    WhisprFeatureGuide(
        "09",
        "Dictionary",
        "Teach Whispr names, brands, and technical jargon so they are always spelled your way.",
        "\"n eight n\" becomes \"n8n\""
    ),
    WhisprFeatureGuide(
        "10",
        "Snippets",
        "Say a short trigger phrase and Whispr expands it to your full link, template, or intro.",
        "\"my booking link\" pastes your full scheduling link."
    ),
    WhisprFeatureGuide(
        "11",
        "Any language",
        "Choose a specific language or set Auto-detect and Whispr follows what you speak.",
        "Settings → Language."
    ),
    WhisprFeatureGuide(
        "12",
        "Pick your mic",
        "Route capture between your phone mic, Bluetooth headset, or wired USB mic.",
        "Settings → Microphone."
    ),
    WhisprFeatureGuide(
        "13",
        "Usage bar",
        "Track your rolling 1-hour and 24-hour Groq audio quota and see when room frees up.",
        "Displayed on Home and Settings."
    ),
)
