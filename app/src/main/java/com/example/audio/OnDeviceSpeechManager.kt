package com.example.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.Locale

class OnDeviceSpeechManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var resultDeferred: CompletableDeferred<String>? = null
    private var accumulatedFinals = StringBuilder()
    private var latestPartial = ""
    private var startedAtMs = 0L

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

    private val _amplitudeLevel = MutableStateFlow(0.05f)
    val amplitudeLevel: StateFlow<Float> = _amplitudeLevel.asStateFlow()

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(langCode: String, onError: (String) -> Unit) {
        mainHandler.post {
            try {
                destroyInternal()
                if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                    onError("On-device SpeechRecognizer is unavailable on this device.")
                    return@post
                }
                accumulatedFinals.clear()
                latestPartial = ""
                _liveTranscript.value = ""
                startedAtMs = System.currentTimeMillis()
                resultDeferred = CompletableDeferred()

                val sr = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
                recognizer = sr
                sr.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {
                        val norm = ((rmsdB + 2f) / 12f).coerceIn(0.06f, 1.0f)
                        _amplitudeLevel.value = norm
                    }
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onError(error: Int) {
                        val combined = buildTranscript()
                        if (combined.isNotBlank() && (error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT || error == SpeechRecognizer.ERROR_NO_MATCH)) {
                            resultDeferred?.complete(combined)
                        } else if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                            resultDeferred?.complete("")
                        } else {
                            resultDeferred?.completeExceptionally(
                                IllegalStateException("Speech recognizer error ($error)")
                            )
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val best = matches?.firstOrNull().orEmpty().trim()
                        if (best.isNotEmpty()) {
                            if (accumulatedFinals.isNotEmpty()) accumulatedFinals.append(" ")
                            accumulatedFinals.append(best)
                        }
                        latestPartial = ""
                        val finalStr = buildTranscript()
                        _liveTranscript.value = finalStr
                        resultDeferred?.complete(finalStr)
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        latestPartial = matches?.firstOrNull().orEmpty().trim()
                        _liveTranscript.value = buildTranscript()
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    if (langCode != "auto" && langCode.isNotBlank()) {
                        val localeTag = when (langCode) {
                            "en" -> "en-US"
                            "es" -> "es-ES"
                            "fr" -> "fr-FR"
                            "de" -> "de-DE"
                            "pt" -> "pt-BR"
                            "ko" -> "ko-KR"
                            "ja" -> "ja-JP"
                            "zh" -> "zh-CN"
                            else -> Locale.getDefault().toLanguageTag()
                        }
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                    }
                }
                sr.startListening(intent)
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Could not start on-device speech recognizer.")
            }
        }
    }

    suspend fun stopListening(): Pair<String, Double> {
        val elapsed = ((System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)) / 1000.0
        val deferred = resultDeferred
        withContext(Dispatchers.Main) {
            try {
                recognizer?.stopListening()
            } catch (_: Exception) {
            }
        }
        val text = if (deferred != null) {
            try {
                kotlinx.coroutines.withTimeout(4_000L) {
                    deferred.await()
                }
            } catch (_: Exception) {
                buildTranscript()
            }
        } else {
            buildTranscript()
        }
        withContext(Dispatchers.Main) {
            destroyInternal()
        }
        return text.trim() to elapsed
    }

    fun cancelListening() {
        mainHandler.post {
            resultDeferred?.cancel()
            resultDeferred = null
            destroyInternal()
        }
    }

    private fun buildTranscript(): String {
        val f = accumulatedFinals.toString().trim()
        val p = latestPartial.trim()
        return listOf(f, p).filter { it.isNotEmpty() }.joinToString(" ")
    }

    private fun destroyInternal() {
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
        _amplitudeLevel.value = 0.05f
    }
}
