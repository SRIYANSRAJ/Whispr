package com.example.service

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.ai.GeminiAiService
import com.example.ai.GroqApiService
import com.example.ai.TextCleanupPipeline
import com.example.audio.AudioCaptureManager
import com.example.audio.OnDeviceSpeechManager
import com.example.data.LocalPreferencesRepository
import com.example.data.WhisprFirestoreRepository
import com.example.model.AudioDevicePreference
import com.example.model.DictationPhase
import com.example.model.DictionaryTerm
import com.example.model.LocalPrefs
import com.example.model.Snippet
import com.example.model.SpeechEngine
import com.example.model.UserConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DictationCoordinator(
    private val appContext: Context,
    val localPrefsRepo: LocalPreferencesRepository,
    val firestoreRepo: WhisprFirestoreRepository,
    val audioCapture: AudioCaptureManager,
    val onDeviceSpeech: OnDeviceSpeechManager,
    val geminiAi: GeminiAiService,
    val groqApi: GroqApiService,
    val cleanupPipeline: TextCleanupPipeline,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _phase = MutableStateFlow<DictationPhase>(DictationPhase.Idle)
    val phase: StateFlow<DictationPhase> = _phase.asStateFlow()

    private val _liveReadout = MutableStateFlow(
        "Hold the talk button, speak, and let go. Clean text lands wherever your cursor is."
    )
    val liveReadout: StateFlow<String> = _liveReadout.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _diagnostics = MutableStateFlow<List<String>>(emptyList())
    val diagnostics: StateFlow<List<String>> = _diagnostics.asStateFlow()

    private val _waveformBars = MutableStateFlow(List(AudioCaptureManager.BAR_COUNT) { 0.04f })
    val waveformBars: StateFlow<List<Float>> = _waveformBars.asStateFlow()

    // Latest snapshots mirrored from the signed-in ViewModel/Repository so the Floating Pill always has current rules
    @Volatile var currentUserId: String? = null
    @Volatile var currentConfig: UserConfig = UserConfig()
    @Volatile var currentLocalPrefs: LocalPrefs = LocalPrefs()
    @Volatile var currentDictionary: List<DictionaryTerm> = emptyList()
    @Volatile var currentSnippets: List<Snippet> = emptyList()
    @Volatile var inAppSelectionText: String = ""

    private var activeRecordingJob: Job? = null
    private var recordingIsOnDevice: Boolean = false
    private var recordingFromOverlay: Boolean = false
    private var recordingStartedMs: Long = 0L

    init {
        scope.launch {
            localPrefsRepo.prefsFlow.collectLatest { prefs ->
                currentLocalPrefs = prefs
            }
        }
        scope.launch {
            audioCapture.amplitudeBars.collectLatest { bars ->
                if (_phase.value is DictationPhase.Recording && !recordingIsOnDevice) {
                    _waveformBars.value = bars
                }
            }
        }
        scope.launch {
            audioCapture.elapsedSecs.collectLatest { secs ->
                val cur = _phase.value
                if (cur is DictationPhase.Recording && !recordingIsOnDevice) {
                    _phase.value = cur.copy(elapsedSecs = secs)
                }
            }
        }
        scope.launch {
            onDeviceSpeech.liveTranscript.collectLatest { text ->
                if (_phase.value is DictationPhase.Recording && recordingIsOnDevice && text.isNotBlank()) {
                    _liveReadout.value = text
                }
            }
        }
        scope.launch {
            onDeviceSpeech.amplitudeLevel.collectLatest { level ->
                if (_phase.value is DictationPhase.Recording && recordingIsOnDevice) {
                    val prev = _waveformBars.value.drop(1)
                    _waveformBars.value = prev + level
                }
            }
        }
    }

    fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun hasOverlayPermission(): Boolean =
        Settings.canDrawOverlays(appContext)

    fun isAccessibilityEnabled(): Boolean =
        WhisprAccessibilityService.isConnected.value

    fun isEngineReady(config: UserConfig = currentConfig, local: LocalPrefs = currentLocalPrefs): Boolean {
        return when (config.resolvedEngine()) {
            SpeechEngine.GEMINI -> true
            SpeechEngine.GROQ -> groqApi.isKeyLikelyValid(local.groqApiKey)
            SpeechEngine.ON_DEVICE -> onDeviceSpeech.isAvailable()
        }
    }

    fun engineStatusLabel(config: UserConfig = currentConfig, local: LocalPrefs = currentLocalPrefs): String {
        return when (config.resolvedEngine()) {
            SpeechEngine.GEMINI -> "Gemini AI ready"
            SpeechEngine.GROQ -> if (groqApi.isKeyLikelyValid(local.groqApiKey)) "Groq Whisper" else "Add a Groq key"
            SpeechEngine.ON_DEVICE -> if (onDeviceSpeech.isAvailable()) "On-Device Speech" else "Speech unavailable"
        }
    }

    fun clearError() {
        if (_phase.value is DictationPhase.Error) {
            _phase.value = DictationPhase.Idle
        }
        _bannerMessage.value = null
    }

    fun setHandsFreeLocked(locked: Boolean) {
        val cur = _phase.value
        if (cur is DictationPhase.Recording) {
            _phase.value = cur.copy(isHandsFreeLocked = locked)
        }
    }

    fun startRecording(fromOverlay: Boolean, handsFreeLocked: Boolean = false): Boolean {
        if (_phase.value is DictationPhase.Recording || _phase.value.isBusy) return false

        if (!hasRecordAudioPermission()) {
            val msg = "Microphone permission is required to dictate."
            _phase.value = DictationPhase.Error(msg)
            _bannerMessage.value = msg
            logDiag(msg)
            return false
        }

        val cfg = currentConfig
        val local = currentLocalPrefs
        val engine = cfg.resolvedEngine()

        if (engine == SpeechEngine.GROQ && !groqApi.isKeyLikelyValid(local.groqApiKey)) {
            val msg = "Add your Groq API key in Settings, or switch to Built-in Gemini AI."
            _phase.value = DictationPhase.Error(msg)
            _bannerMessage.value = msg
            logDiag(msg)
            return false
        }

        if (engine == SpeechEngine.ON_DEVICE && !onDeviceSpeech.isAvailable()) {
            val msg = "On-device SpeechRecognizer is unavailable. Switch to Built-in Gemini AI in Settings."
            _phase.value = DictationPhase.Error(msg)
            _bannerMessage.value = msg
            logDiag(msg)
            return false
        }

        _bannerMessage.value = null
        recordingFromOverlay = fromOverlay
        recordingIsOnDevice = (engine == SpeechEngine.ON_DEVICE)
        recordingStartedMs = System.currentTimeMillis()
        _waveformBars.value = List(AudioCaptureManager.BAR_COUNT) { 0.06f }
        _phase.value = DictationPhase.Recording(isHandsFreeLocked = handsFreeLocked, elapsedSecs = 0.0)
        _liveReadout.value = if (recordingIsOnDevice) "Listening…" else "Keep holding while you talk. Release to finish."

        return try {
            if (recordingIsOnDevice) {
                onDeviceSpeech.startListening(cfg.lang) { err ->
                    _phase.value = DictationPhase.Error(err)
                    _bannerMessage.value = err
                    logDiag("SpeechRecognizer error: $err")
                }
            } else {
                audioCapture.startCapture(local.preferredMicType)
            }
            logDiag("Recording started (${engine.shortLabel}, overlay=$fromOverlay)")
            true
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Microphone unavailable."
            _phase.value = DictationPhase.Error(msg)
            _bannerMessage.value = msg
            logDiag("Mic start failed: $msg")
            false
        }
    }

    fun stopRecordingAndProcess() {
        val cur = _phase.value
        if (cur !is DictationPhase.Recording) return

        val cfg = currentConfig
        val local = currentLocalPrefs
        val engine = cfg.resolvedEngine()
        val dictSnapshot = currentDictionary
        val snipSnapshot = currentSnippets
        val uid = currentUserId ?: Firebase.auth.currentUser?.uid

        _phase.value = DictationPhase.Transcribing
        _liveReadout.value = "Transcribing…"

        activeRecordingJob = scope.launch {
            val totalStartMs = System.currentTimeMillis()
            try {
                val (rawTranscript, durationSecs) = if (recordingIsOnDevice) {
                    onDeviceSpeech.stopListening()
                } else {
                    val recorded = withContext(Dispatchers.IO) {
                        audioCapture.stopCapture()
                    }
                    if (recorded.durationSecs < 0.4) {
                        _phase.value = DictationPhase.Idle
                        _waveformBars.value = List(AudioCaptureManager.BAR_COUNT) { 0.04f }
                        _liveReadout.value = "Too short — hold a moment longer."
                        return@launch
                    }
                    val terms = dictSnapshot.map { it.writeAs }.filter { it.isNotBlank() }
                    val t = when (engine) {
                        SpeechEngine.GROQ -> groqApi.transcribeAudio(
                            apiKey = local.groqApiKey,
                            wavBytes = recorded.wavBytes,
                            language = cfg.lang,
                            dictionaryTerms = terms,
                        )
                        SpeechEngine.GEMINI -> geminiAi.transcribeWav(
                            wavBytes = recorded.wavBytes,
                            languageCode = cfg.lang,
                            dictionaryTerms = terms,
                        )
                        SpeechEngine.ON_DEVICE -> ""
                    }
                    t to recorded.durationSecs
                }

                val transcribeMs = System.currentTimeMillis() - totalStartMs
                logDiag("Heard in ${transcribeMs}ms (${String.format(Locale.US, "%.1f", durationSecs)}s): ${rawTranscript.take(80)}")

                if (rawTranscript.isBlank()) {
                    _phase.value = DictationPhase.Idle
                    _waveformBars.value = List(AudioCaptureManager.BAR_COUNT) { 0.04f }
                    _liveReadout.value = "Heard nothing. Check your microphone and try again."
                    return@launch
                }

                val cleanupStartMs = System.currentTimeMillis()
                val processed = cleanupPipeline.process(
                    rawTranscript = rawTranscript,
                    config = cfg,
                    groqApiKey = local.groqApiKey,
                    dictionary = dictSnapshot,
                    snippets = snipSnapshot,
                    selectedTextProvider = {
                        if (recordingFromOverlay) {
                            WhisprAccessibilityService.current()?.getSelectedText().orEmpty()
                        } else {
                            inAppSelectionText
                        }
                    },
                    onStatusStage = { isCommand ->
                        if (isCommand) {
                            _phase.value = DictationPhase.Thinking
                            _liveReadout.value = "Thinking…"
                        } else {
                            _phase.value = DictationPhase.Polishing
                            _liveReadout.value = "Polishing…"
                        }
                    }
                )
                val cleanupMs = System.currentTimeMillis() - cleanupStartMs

                if (processed.outputText.isBlank()) {
                    _phase.value = DictationPhase.Idle
                    _liveReadout.value = "Nothing to output."
                    return@launch
                }

                if (uid != null) {
                    firestoreRepo.addDictation(
                        userId = uid,
                        rawText = rawTranscript,
                        outputText = processed.outputText,
                        wordCount = processed.wordCount,
                        rawWordCount = processed.rawWordCount,
                        durationSecs = durationSecs.coerceAtLeast(0.1),
                        mode = cfg.resolvedMode(),
                        engine = engine,
                    )
                    if (engine == SpeechEngine.GROQ) {
                        firestoreRepo.addUsageEvent(uid, durationSecs.coerceAtLeast(0.1))
                    }
                }

                copyToClipboard(processed.outputText)

                var pasted = false
                if (cfg.autoPaste) {
                    val acc = WhisprAccessibilityService.current()
                    if (acc != null && recordingFromOverlay) {
                        _phase.value = DictationPhase.Pasting
                        val pasteStartMs = System.currentTimeMillis()
                        pasted = acc.injectText(
                            text = processed.outputText,
                            replaceSelection = processed.replacedSelection,
                            pressEnter = processed.shouldPressEnter,
                        )
                        val pasteMs = System.currentTimeMillis() - pasteStartMs
                        logDiag(
                            "cleanup=${cleanupMs}ms, paste=${pasteMs}ms (ok=$pasted), total=${System.currentTimeMillis() - totalStartMs}ms"
                        )
                    } else {
                        logDiag("cleanup=${cleanupMs}ms, copied to clipboard (total=${System.currentTimeMillis() - totalStartMs}ms)")
                    }
                }

                _waveformBars.value = List(AudioCaptureManager.BAR_COUNT) { 0.04f }
                _phase.value = DictationPhase.Idle
                _liveReadout.value = processed.outputText
            } catch (e: Exception) {
                Log.e(TAG, "Dictation pipeline failed", e)
                val msg = e.localizedMessage ?: "Dictation failed."
                _waveformBars.value = List(AudioCaptureManager.BAR_COUNT) { 0.04f }
                _phase.value = DictationPhase.Error(msg)
                _bannerMessage.value = msg
                logDiag("Error: $msg")
            }
        }
    }

    fun cancelRecording() {
        activeRecordingJob?.cancel()
        audioCapture.cancelCapture()
        onDeviceSpeech.cancelListening()
        _waveformBars.value = List(AudioCaptureManager.BAR_COUNT) { 0.04f }
        _phase.value = DictationPhase.Idle
        _liveReadout.value = "Cancelled."
        logDiag("Recording cancelled.")
    }

    fun copyToClipboard(text: String) {
        val clipboard = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Whispr Dictation", text))
    }

    fun testPasteInThreeSeconds() {
        scope.launch {
            _liveReadout.value = "Switch to any text field — pasting test in 3 seconds…"
            logDiag("Test paste armed (3s countdown)")
            delay(3_000L)
            val testText = "Hello from Whispr"
            copyToClipboard(testText)
            val ok = WhisprAccessibilityService.current()?.injectText(
                text = testText,
                replaceSelection = false,
                pressEnter = false,
            ) ?: false
            if (ok) {
                _liveReadout.value = "Test paste succeeded!"
                logDiag("Test paste succeeded into focused field.")
            } else {
                _liveReadout.value = "Copied \"$testText\" to clipboard (enable Accessibility for auto-paste)."
                logDiag("Test paste: no focused editable field or Accessibility disabled; copied to clipboard.")
            }
        }
    }

    fun logDiag(msg: String) {
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val line = "$stamp  $msg"
        _diagnostics.value = (listOf(line) + _diagnostics.value).take(40)
    }

    companion object {
        private const val TAG = "DictationCoordinator"
    }
}

object WhisprGraph {
    @Volatile
    private var coordinatorInstance: DictationCoordinator? = null

    fun coordinator(context: Context): DictationCoordinator {
        return coordinatorInstance ?: synchronized(this) {
            coordinatorInstance ?: run {
                val appCtx = context.applicationContext
                val db = FirebaseFirestore.getInstance(
                    appCtx.getString(com.example.R.string.firestore_database_id)
                )
                val gemini = GeminiAiService()
                val groq = GroqApiService()
                DictationCoordinator(
                    appContext = appCtx,
                    localPrefsRepo = LocalPreferencesRepository(appCtx),
                    firestoreRepo = WhisprFirestoreRepository(db),
                    audioCapture = AudioCaptureManager(appCtx),
                    onDeviceSpeech = OnDeviceSpeechManager(appCtx),
                    geminiAi = gemini,
                    groqApi = groq,
                    cleanupPipeline = TextCleanupPipeline(gemini, groq),
                ).also { coordinatorInstance = it }
            }
        }
    }
}
