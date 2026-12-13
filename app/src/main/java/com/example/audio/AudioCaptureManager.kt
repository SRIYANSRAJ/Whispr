package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import com.example.model.AudioDevicePreference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

data class RecordedAudio(
    val wavBytes: ByteArray,
    val durationSecs: Double,
)

class AudioCaptureManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var audioRecord: AudioRecord? = null
    private var captureJob: Job? = null
    private val pcmStream = ByteArrayOutputStream()
    private var startedAtMs: Long = 0L

    private val _amplitudeBars = MutableStateFlow(List(BAR_COUNT) { 0.04f })
    val amplitudeBars: StateFlow<List<Float>> = _amplitudeBars.asStateFlow()

    private val _elapsedSecs = MutableStateFlow(0.0)
    val elapsedSecs: StateFlow<Double> = _elapsedSecs.asStateFlow()

    fun getAvailableInputLabels(): List<Pair<AudioDevicePreference, String>> {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val inputs = am.getDevices(AudioManager.GET_DEVICES_INPUTS)
        val hasBluetooth = inputs.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= 31 && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
        }
        val hasWired = inputs.any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        return listOf(
            AudioDevicePreference.SYSTEM_DEFAULT to "System default",
            AudioDevicePreference.BUILT_IN_MIC to "Built-in microphone",
            AudioDevicePreference.BLUETOOTH_HEADSET to if (hasBluetooth) "Bluetooth headset (connected)" else "Bluetooth headset (not connected)",
            AudioDevicePreference.WIRED_HEADSET to if (hasWired) "Wired / USB mic (connected)" else "Wired / USB mic (not connected)",
        )
    }

    @SuppressLint("MissingPermission")
    fun startCapture(preferredDevice: AudioDevicePreference) {
        stopInternal(discard = true)

        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val record = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            throw IllegalStateException("Microphone failed to initialize. Check audio permission.")
        }

        applyPreferredInput(record, preferredDevice)

        synchronized(pcmStream) {
            pcmStream.reset()
        }
        _amplitudeBars.value = List(BAR_COUNT) { 0.04f }
        _elapsedSecs.value = 0.0
        startedAtMs = System.currentTimeMillis()
        audioRecord = record

        record.startRecording()

        captureJob = scope.launch {
            val shortBuf = ShortArray(1024)
            val byteBuf = ByteArray(shortBuf.size * 2)
            val bars = FloatArray(BAR_COUNT) { 0.04f }
            var tickCount = 0

            while (isActive) {
                val read = record.read(shortBuf, 0, shortBuf.size)
                if (read > 0) {
                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val s = shortBuf[i].toInt()
                        sumSq += s * s
                        byteBuf[i * 2] = (s and 0xFF).toByte()
                        byteBuf[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
                    }
                    synchronized(pcmStream) {
                        pcmStream.write(byteBuf, 0, read * 2)
                    }
                    val rms = sqrt(sumSq / read) / 32768.0
                    val normalized = (sqrt(rms) * 2.4).toFloat().coerceIn(0.05f, 1.0f)

                    for (i in 0 until BAR_COUNT - 1) {
                        bars[i] = bars[i + 1]
                    }
                    bars[BAR_COUNT - 1] = normalized
                    _amplitudeBars.value = bars.toList()

                    tickCount++
                    if (tickCount % 2 == 0) {
                        _elapsedSecs.value = (System.currentTimeMillis() - startedAtMs) / 1000.0
                    }
                }
            }
        }
    }

    fun stopCapture(): RecordedAudio {
        captureJob?.cancel()
        captureJob = null

        val record = audioRecord
        audioRecord = null
        if (record != null) {
            try {
                if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    record.stop()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping AudioRecord", e)
            } finally {
                record.release()
            }
        }

        val pcmBytes = synchronized(pcmStream) {
            val data = pcmStream.toByteArray()
            pcmStream.reset()
            data
        }
        _amplitudeBars.value = List(BAR_COUNT) { 0.04f }
        _elapsedSecs.value = 0.0

        val durationSecs = pcmBytes.size / 32000.0
        return RecordedAudio(
            wavBytes = encodeWav(pcmBytes),
            durationSecs = durationSecs,
        )
    }

    fun cancelCapture() {
        stopInternal(discard = true)
    }

    private fun stopInternal(discard: Boolean) {
        captureJob?.cancel()
        captureJob = null
        val record = audioRecord
        audioRecord = null
        if (record != null) {
            try {
                if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    record.stop()
                }
            } catch (_: Exception) {
            } finally {
                record.release()
            }
        }
        if (discard) {
            synchronized(pcmStream) {
                pcmStream.reset()
            }
        }
        _amplitudeBars.value = List(BAR_COUNT) { 0.04f }
        _elapsedSecs.value = 0.0
    }

    private fun applyPreferredInput(record: AudioRecord, pref: AudioDevicePreference) {
        if (pref == AudioDevicePreference.SYSTEM_DEFAULT) return
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val inputs = am.getDevices(AudioManager.GET_DEVICES_INPUTS)
        val matched = when (pref) {
            AudioDevicePreference.BUILT_IN_MIC -> inputs.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC
            }
            AudioDevicePreference.BLUETOOTH_HEADSET -> inputs.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    (Build.VERSION.SDK_INT >= 31 && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
            }
            AudioDevicePreference.WIRED_HEADSET -> inputs.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET
            }
            AudioDevicePreference.SYSTEM_DEFAULT -> null
        }
        if (matched != null) {
            val ok = record.setPreferredDevice(matched)
            Log.d(TAG, "Preferred input device ${matched.productName} applied=$ok")
        } else {
            Log.w(TAG, "Preferred mic $pref not found; falling back to system default")
        }
    }

    private fun encodeWav(pcmBytes: ByteArray): ByteArray {
        val totalDataLen = pcmBytes.size + 36
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(totalDataLen)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16) // Subchunk1Size for PCM
        header.putShort(1.toShort()) // AudioFormat = 1 (PCM)
        header.putShort(1.toShort()) // NumChannels = 1 (Mono)
        header.putInt(SAMPLE_RATE)
        header.putInt(SAMPLE_RATE * 2) // ByteRate = 32000
        header.putShort(2.toShort()) // BlockAlign = 2
        header.putShort(16.toShort()) // BitsPerSample = 16
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(pcmBytes.size)
        return header.array() + pcmBytes
    }

    companion object {
        private const val TAG = "AudioCaptureManager"
        private const val SAMPLE_RATE = 16000
        const val BAR_COUNT = 24
    }
}
