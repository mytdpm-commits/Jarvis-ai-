package com.example.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.audiofx.Visualizer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

/**
 * Unified speech output manager supporting ElevenLabs MP3 playback with live Visualizer amplitude
 * and graceful fallback to Android Text-to-Speech.
 */
class AudioPlayerManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mediaPlayer: MediaPlayer? = null
    private var visualizer: Visualizer? = null
    private var currentAudioFile: File? = null
    private var fallbackPulseJob: Job? = null

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _frequencyBands = MutableStateFlow(List(32) { 0f })
    val frequencyBands: StateFlow<List<Float>> = _frequencyBands.asStateFlow()

    private val _activeEngine = MutableStateFlow("Device TTS")
    val activeEngine: StateFlow<String> = _activeEngine.asStateFlow()

    init {
        initTts()
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) {
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                            startEnvelopePulse()
                        }

                        override fun onDone(utteranceId: String?) {
                            stopEnvelopePulse()
                            _isSpeaking.value = false
                            _amplitude.value = 0f
                            _frequencyBands.value = List(32) { 0f }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            stopEnvelopePulse()
                            _isSpeaking.value = false
                            _amplitude.value = 0f
                            _frequencyBands.value = List(32) { 0f }
                        }
                    })
                }
            }
        } catch (_: Exception) {
            ttsReady = false
        }
    }

    fun playMp3File(file: File, onComplete: () -> Unit = {}) {
        stop()
        currentAudioFile = file
        _activeEngine.value = "ElevenLabs"
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stop()
                    onComplete()
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    onComplete()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            _isSpeaking.value = true
            attachVisualizerOrFallback(mp.audioSessionId)
        } catch (_: Exception) {
            stop()
            onComplete()
        }
    }

    fun speakWithDeviceTts(
        text: String,
        languageCode: String = "en",
        speed: Float = 1.0f
    ) {
        stop()
        _activeEngine.value = "Device TTS"
        val clean = text.trim()
        if (!ttsReady || clean.isEmpty()) return

        val locale = when (languageCode) {
            "te" -> Locale.forLanguageTag("te-IN")
            "hi" -> Locale.forLanguageTag("hi-IN")
            else -> Locale.forLanguageTag("en-IN")
        }
        try {
            val avail = tts?.isLanguageAvailable(locale) ?: TextToSpeech.LANG_MISSING_DATA
            if (avail >= TextToSpeech.LANG_AVAILABLE) {
                tts?.language = locale
            } else {
                tts?.language = Locale.ENGLISH
            }
            tts?.setSpeechRate(speed.coerceIn(0.7f, 1.4f))
            val params = Bundle()
            tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, params, "jarvis_${System.currentTimeMillis()}")
        } catch (_: Exception) {
            _isSpeaking.value = false
        }
    }

    private fun attachVisualizerOrFallback(audioSessionId: Int) {
        try {
            val viz = Visualizer(audioSessionId).apply {
                captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(128)
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            visualizer: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (waveform == null || waveform.isEmpty()) return
                            var sum = 0f
                            waveform.forEach { b ->
                                val v = abs((b.toInt() and 0xFF) - 128) / 128f
                                sum += v
                            }
                            _amplitude.value = (sum / waveform.size * 2.2f).coerceIn(0f, 1f)
                            val step = (waveform.size / 32).coerceAtLeast(1)
                            _frequencyBands.value = List(32) { idx ->
                                val sample = waveform.getOrNull(idx * step)?.toInt() ?: 128
                                (abs((sample and 0xFF) - 128) / 128f * 1.9f).coerceIn(0.05f, 1f)
                            }
                        }

                        override fun onFftDataCapture(
                            visualizer: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) = Unit
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    true,
                    false
                )
                enabled = true
            }
            visualizer = viz
        } catch (_: Exception) {
            // Device policy denied Visualizer; animate smooth voice envelope while MediaPlayer plays.
            startEnvelopePulse()
        }
    }

    private fun startEnvelopePulse() {
        fallbackPulseJob?.cancel()
        fallbackPulseJob = scope.launch {
            var phase = 0f
            while (isActive && _isSpeaking.value) {
                phase += 0.35f
                val env = (0.35f + 0.32f * abs(sin(phase)) + 0.22f * abs(sin(phase * 2.3f))).coerceIn(0.15f, 0.95f)
                _amplitude.value = env
                _frequencyBands.value = List(32) { i ->
                    (0.18f + 0.72f * env * abs(sin(phase + i * 0.42f))).coerceIn(0.08f, 1f)
                }
                delay(45L)
            }
        }
    }

    private fun stopEnvelopePulse() {
        fallbackPulseJob?.cancel()
        fallbackPulseJob = null
    }

    fun stop() {
        stopEnvelopePulse()
        try {
            visualizer?.enabled = false
            visualizer?.release()
        } catch (_: Exception) {
        }
        visualizer = null
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        currentAudioFile?.delete()
        currentAudioFile = null
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        _isSpeaking.value = false
        _amplitude.value = 0f
        _frequencyBands.value = List(32) { 0f }
    }

    fun release() {
        stop()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }
}
