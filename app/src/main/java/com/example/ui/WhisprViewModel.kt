package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.AudioDevicePreference
import com.example.model.DictationEntry
import com.example.model.DictationMode
import com.example.model.DictationPhase
import com.example.model.DictionaryTerm
import com.example.model.LocalPrefs
import com.example.model.Snippet
import com.example.model.SpeechEngine
import com.example.model.UiState
import com.example.model.UsageEvent
import com.example.model.UserConfig
import com.example.service.DictationCoordinator
import com.example.service.WhisprAccessibilityService
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.roundToInt

data class WhisprStats(
    val wordsThisWeek: Long = 0L,
    val avgWpm: Int = 0,
    val savedDisplay: String = "0m",
    val totalDictations: Int = 0,
    val todayCount: Int = 0,
    val todayWords: Long = 0L,
    val todayTalkedDisplay: String = "0.0 min",
    val allTimeWords: Long = 0L,
)

data class GroqUsageMetrics(
    val hourUsedSecs: Double = 0.0,
    val dayUsedSecs: Double = 0.0,
    val hourLimitSecs: Double = 7200.0,
    val dayLimitSecs: Double = 28800.0,
    val hourResetText: String = "",
    val dayResetText: String = "",
)

class WhisprViewModel(
    val coordinator: DictationCoordinator,
    private val currentUserId: String,
) : ViewModel() {

    private val firestoreRepo = coordinator.firestoreRepo
    private val localPrefsRepo = coordinator.localPrefsRepo

    private val _mutationError = MutableStateFlow<String?>(null)
    val mutationError: StateFlow<String?> = _mutationError.asStateFlow()

    val phase: StateFlow<DictationPhase> = coordinator.phase
    val liveReadout: StateFlow<String> = coordinator.liveReadout
    val bannerMessage: StateFlow<String?> = coordinator.bannerMessage
    val diagnostics: StateFlow<List<String>> = coordinator.diagnostics
    val waveformBars: StateFlow<List<Float>> = coordinator.waveformBars
    val accessibilityConnected: StateFlow<Boolean> = WhisprAccessibilityService.isConnected

    val localPrefs: StateFlow<LocalPrefs> = localPrefsRepo.prefsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = coordinator.currentLocalPrefs
        )

    val configState: StateFlow<UiState<UserConfig>> = firestoreRepo.observeConfig(currentUserId)
        .map<UserConfig, UiState<UserConfig>> { cfg ->
            coordinator.currentConfig = cfg
            UiState.Success(cfg)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing config", root)
            emit(UiState.Error(root.message ?: "Failed to load configuration"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val dictationsState: StateFlow<UiState<List<DictationEntry>>> = firestoreRepo.observeDictations(currentUserId)
        .map<List<DictationEntry>, UiState<List<DictationEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing dictations", root)
            emit(UiState.Error(root.message ?: "Failed to load dictation history"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val dictionaryState: StateFlow<UiState<List<DictionaryTerm>>> = firestoreRepo.observeDictionary(currentUserId)
        .map<List<DictionaryTerm>, UiState<List<DictionaryTerm>>> { terms ->
            coordinator.currentDictionary = terms
            UiState.Success(terms)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing dictionary", root)
            emit(UiState.Error(root.message ?: "Failed to load dictionary"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val snippetsState: StateFlow<UiState<List<Snippet>>> = firestoreRepo.observeSnippets(currentUserId)
        .map<List<Snippet>, UiState<List<Snippet>>> { snips ->
            coordinator.currentSnippets = snips
            UiState.Success(snips)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing snippets", root)
            emit(UiState.Error(root.message ?: "Failed to load snippets"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val usageEventsState: StateFlow<UiState<List<UsageEvent>>> = firestoreRepo.observeUsageEvents(currentUserId)
        .map<List<UsageEvent>, UiState<List<UsageEvent>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing usageEvents", root)
            emit(UiState.Error(root.message ?: "Failed to load usage metrics"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val stats: StateFlow<WhisprStats> = dictationsState
        .map { state ->
            val entries = (state as? UiState.Success)?.data ?: emptyList()
            computeStats(entries)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = WhisprStats()
        )

    val groqUsage: StateFlow<GroqUsageMetrics> = usageEventsState
        .map { state ->
            val events = (state as? UiState.Success)?.data ?: emptyList()
            computeGroqUsage(events)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = GroqUsageMetrics()
        )

    val availableMics: StateFlow<List<Pair<AudioDevicePreference, String>>> =
        MutableStateFlow(coordinator.audioCapture.getAvailableInputLabels())

    val currentConfig: StateFlow<UserConfig> = combine(configState, localPrefs) { cfgUi, _ ->
        (cfgUi as? UiState.Success)?.data ?: coordinator.currentConfig
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UserConfig(userId = currentUserId)
    )

    init {
        coordinator.currentUserId = currentUserId
        viewModelScope.launch {
            val res = firestoreRepo.ensureSeededForUser(currentUserId)
            res.onFailure { e ->
                _mutationError.value = e.localizedMessage ?: "Failed to sync user profile"
            }
        }
    }

    fun dismissMutationError() {
        _mutationError.value = null
    }

    fun refreshMicrophones() {
        (availableMics as MutableStateFlow).value = coordinator.audioCapture.getAvailableInputLabels()
        coordinator.logDiag("Refreshed audio input devices.")
    }

    fun setMode(mode: DictationMode) = updateConfig(mapOf("mode" to mode.id))

    fun setEngine(engine: SpeechEngine) = updateConfig(mapOf("engine" to engine.id))

    fun setLanguage(langCode: String) = updateConfig(mapOf("lang" to langCode))

    fun setWakeName(wake: String) {
        val clean = wake.trim().take(40)
        if (clean.isNotEmpty()) {
            updateConfig(mapOf("wakeName" to clean))
        }
    }

    fun setCustomInstructions(text: String) =
        updateConfig(mapOf("customInstructions" to text.take(2000)))

    fun setAutoPaste(enabled: Boolean) = updateConfig(mapOf("autoPaste" to enabled))

    fun setAiClean(enabled: Boolean) = updateConfig(mapOf("aiClean" to enabled))

    fun setHandsFree(enabled: Boolean) = updateConfig(mapOf("handsFree" to enabled))

    fun setNotifyOnPaste(enabled: Boolean) = updateConfig(mapOf("notifyOnPaste" to enabled))

    fun setGroqApiKey(key: String) {
        viewModelScope.launch {
            localPrefsRepo.setGroqApiKey(key)
        }
    }

    fun setPreferredMic(pref: AudioDevicePreference) {
        viewModelScope.launch {
            localPrefsRepo.setPreferredMicType(pref)
        }
    }

    fun setFloatingPillEnabled(enabled: Boolean) {
        viewModelScope.launch {
            localPrefsRepo.setFloatingPillEnabled(enabled)
        }
    }

    fun deleteDictation(entryId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteDictation(currentUserId, entryId)
                .onFailure { _mutationError.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun addDictionaryTerm(heardAs: String, writeAs: String) {
        viewModelScope.launch {
            firestoreRepo.addDictionaryTerm(currentUserId, heardAs, writeAs)
                .onFailure { _mutationError.value = it.localizedMessage ?: "Failed to add term" }
        }
    }

    fun updateDictionaryTerm(termId: String, heardAs: String, writeAs: String) {
        viewModelScope.launch {
            firestoreRepo.updateDictionaryTerm(currentUserId, termId, heardAs, writeAs)
                .onFailure { _mutationError.value = it.localizedMessage ?: "Failed to update term" }
        }
    }

    fun deleteDictionaryTerm(termId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteDictionaryTerm(currentUserId, termId)
                .onFailure { _mutationError.value = it.localizedMessage ?: "Failed to delete term" }
        }
    }

    fun addSnippet(trigger: String, expansionText: String) {
        viewModelScope.launch {
            firestoreRepo.addSnippet(currentUserId, trigger, expansionText)
                .onFailure { _mutationError.value = it.localizedMessage ?: "Failed to add snippet" }
        }
    }

    fun updateSnippet(snippetId: String, trigger: String, expansionText: String) {
        viewModelScope.launch {
            firestoreRepo.updateSnippet(currentUserId, snippetId, trigger, expansionText)
                .onFailure { _mutationError.value = it.localizedMessage ?: "Failed to update snippet" }
        }
    }

    fun deleteSnippet(snippetId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteSnippet(currentUserId, snippetId)
                .onFailure { _mutationError.value = it.localizedMessage ?: "Failed to delete snippet" }
        }
    }

    private fun updateConfig(fields: Map<String, Any>) {
        viewModelScope.launch {
            firestoreRepo.updateConfigFields(currentUserId, fields)
                .onFailure { _mutationError.value = it.localizedMessage ?: "Failed to update setting" }
        }
    }

    private fun computeStats(entries: List<DictationEntry>): WhisprStats {
        val nowCal = Calendar.getInstance()
        nowCal.set(Calendar.HOUR_OF_DAY, 0)
        nowCal.set(Calendar.MINUTE, 0)
        nowCal.set(Calendar.SECOND, 0)
        nowCal.set(Calendar.MILLISECOND, 0)
        val todayStartMs = nowCal.timeInMillis

        val weekCal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            if (timeInMillis > System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, -7)
            }
        }
        val weekStartMs = weekCal.timeInMillis

        val todayEntries = entries.filter { (it.createdAt?.toDate()?.time ?: 0L) >= todayStartMs }
        val weekEntries = entries.filter { (it.createdAt?.toDate()?.time ?: 0L) >= weekStartMs }

        val wordsThisWeek = weekEntries.sumOf { it.wordCount }
        val totalRawWords = entries.sumOf { it.rawWordCount }
        val totalSecs = entries.sumOf { it.durationSecs }
        val avgWpm = if (totalSecs > 3.0) (totalRawWords / (totalSecs / 60.0)).roundToInt() else 0

        val savedMins = entries.sumOf { (it.wordCount / 40.0) - (it.durationSecs / 60.0) }.coerceAtLeast(0.0)
        val savedDisplay = if (savedMins >= 60.0) {
            String.format("%.1fh", savedMins / 60.0)
        } else {
            "${savedMins.roundToInt()}m"
        }

        val todayTalkedMins = todayEntries.sumOf { it.durationSecs } / 60.0
        val todayTalkedDisplay = if (todayTalkedMins < 10.0) {
            String.format("%.1f min", todayTalkedMins)
        } else {
            "${todayTalkedMins.roundToInt()} min"
        }

        return WhisprStats(
            wordsThisWeek = wordsThisWeek,
            avgWpm = avgWpm,
            savedDisplay = savedDisplay,
            totalDictations = entries.size,
            todayCount = todayEntries.size,
            todayWords = todayEntries.sumOf { it.wordCount },
            todayTalkedDisplay = todayTalkedDisplay,
            allTimeWords = entries.sumOf { it.wordCount },
        )
    }

    private fun computeGroqUsage(events: List<UsageEvent>): GroqUsageMetrics {
        val nowMs = System.currentTimeMillis()
        val hourWindowMs = 3_600_000L
        val dayWindowMs = 86_400_000L

        val hourEvents = events.filter { (it.createdAt?.toDate()?.time ?: nowMs) > nowMs - hourWindowMs }
        val dayEvents = events.filter { (it.createdAt?.toDate()?.time ?: nowMs) > nowMs - dayWindowMs }

        val oldestHourMs = hourEvents.minOfOrNull { it.createdAt?.toDate()?.time ?: nowMs }
        val oldestDayMs = dayEvents.minOfOrNull { it.createdAt?.toDate()?.time ?: nowMs }

        return GroqUsageMetrics(
            hourUsedSecs = hourEvents.sumOf { it.durationSecs },
            dayUsedSecs = dayEvents.sumOf { it.durationSecs },
            hourResetText = oldestHourMs?.let { formatReset((it + hourWindowMs - nowMs).coerceAtLeast(60_000L)) }.orEmpty(),
            dayResetText = oldestDayMs?.let { formatReset((it + dayWindowMs - nowMs).coerceAtLeast(60_000L)) }.orEmpty(),
        )
    }

    private fun formatReset(ms: Long): String {
        val mins = kotlin.math.ceil(ms / 60000.0).toInt().coerceAtLeast(1)
        return if (mins >= 60) {
            "frees up in ${mins / 60}h ${mins % 60}m"
        } else {
            "frees up in ${mins}m"
        }
    }

    companion object {
        private const val TAG = "WhisprViewModel"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
