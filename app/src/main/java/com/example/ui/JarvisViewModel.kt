package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.actions.ActionExecutor
import com.example.actions.AssistantAction
import com.example.ai.GeminiService
import com.example.ai.JarvisPersonality
import com.example.data.AnimationQuality
import com.example.data.AssistantLanguage
import com.example.data.CitySearchResult
import com.example.data.JarvisSettings
import com.example.data.SettingsRepository
import com.example.data.SystemTelemetry
import com.example.data.SystemTelemetryProvider
import com.example.data.WeatherData
import com.example.data.WeatherRepository
import com.example.data.WeatherResult
import com.example.memory.ActionLog
import com.example.memory.ChatMessage
import com.example.memory.Conversation
import com.example.memory.JarvisDatabase
import com.example.memory.MemoryCategory
import com.example.memory.MemoryEntry
import com.example.memory.MemoryRepository
import com.example.memory.ReminderItem
import com.example.security.SecureStorage
import com.example.ui.orb.OrbState
import com.example.voice.AudioPlayerManager
import com.example.voice.ElevenLabsResult
import com.example.voice.ElevenLabsService
import com.example.voice.SpeechRecognitionManager
import com.example.voice.SpeechState
import com.example.wakeword.WakeWordManager
import com.example.wakeword.WakeWordService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ConnectionTestState(
    val testing: Boolean = false,
    val message: String? = null,
    val success: Boolean? = null
)

sealed interface WeatherUiState {
    data object Loading : WeatherUiState
    data class Success(val data: WeatherData) : WeatherUiState
    data class Error(val message: String) : WeatherUiState
}

/**
 * Central MVVM ViewModel orchestrating Gemini AI, ElevenLabs/TTS voice pipeline,
 * Room persistent memory, DataStore settings, real Android telemetry, Open-Meteo weather,
 * allowlisted device actions, and Fibonacci orb animation state.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    val secureStorage = SecureStorage(context)
    private val settingsRepo = SettingsRepository(context)
    private val db = JarvisDatabase.getInstance(context)
    private val memoryRepo = MemoryRepository(db.jarvisDao(), secureStorage)
    private val telemetryProvider = SystemTelemetryProvider(context)
    private val weatherRepo = WeatherRepository()
    private val geminiService = GeminiService()
    private val elevenLabsService = ElevenLabsService(context, secureStorage)
    val speechManager = SpeechRecognitionManager(context)
    private val audioPlayer = AudioPlayerManager(context)
    private val actionExecutor = ActionExecutor(context, memoryRepo, telemetryProvider)

    val settings: StateFlow<JarvisSettings> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, JarvisSettings())

    val memories: StateFlow<List<MemoryEntry>> = memoryRepo.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conversations: StateFlow<List<Conversation>> = memoryRepo.conversations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentActions: StateFlow<List<ActionLog>> = memoryRepo.recentActions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<ReminderItem>> = memoryRepo.reminders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

    val messages: StateFlow<List<ChatMessage>> = _activeConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else memoryRepo.observeMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _streamingText = MutableStateFlow("")
    val streamingText: StateFlow<String> = _streamingText.asStateFlow()

    private val _orbState = MutableStateFlow(OrbState.IDLE)
    val orbState: StateFlow<OrbState> = _orbState.asStateFlow()

    private val _latestUserText = MutableStateFlow("")
    val latestUserText: StateFlow<String> = _latestUserText.asStateFlow()

    private val _latestAssistantText = MutableStateFlow(
        "Systems online. Tap the microphone or type a command in English, Telugu, or Hindi."
    )
    val latestAssistantText: StateFlow<String> = _latestAssistantText.asStateFlow()

    private val _pendingAction = MutableStateFlow<AssistantAction?>(null)
    val pendingAction: StateFlow<AssistantAction?> = _pendingAction.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _telemetry = MutableStateFlow(telemetryProvider.snapshot())
    val telemetry: StateFlow<SystemTelemetry> = _telemetry.asStateFlow()

    private val _weatherState = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
    val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

    private val _cityResults = MutableStateFlow<List<CitySearchResult>>(emptyList())
    val cityResults: StateFlow<List<CitySearchResult>> = _cityResults.asStateFlow()

    private val _hasElevenLabsKey = MutableStateFlow(secureStorage.hasElevenLabsApiKey())
    val hasElevenLabsKey: StateFlow<Boolean> = _hasElevenLabsKey.asStateFlow()

    private val _geminiTestState = MutableStateFlow(ConnectionTestState())
    val geminiTestState: StateFlow<ConnectionTestState> = _geminiTestState.asStateFlow()

    private val _elevenLabsTestState = MutableStateFlow(ConnectionTestState())
    val elevenLabsTestState: StateFlow<ConnectionTestState> = _elevenLabsTestState.asStateFlow()

    val isSpeaking: StateFlow<Boolean> = audioPlayer.isSpeaking
    val speechState: StateFlow<SpeechState> = speechManager.state
    val activeVoiceEngine: StateFlow<String> = audioPlayer.activeEngine
    val frequencyBands: StateFlow<List<Float>> = audioPlayer.frequencyBands

    val liveAmplitude: StateFlow<Float> = combine(
        speechManager.amplitude,
        audioPlayer.amplitude,
        _orbState
    ) { micAmp, spkAmp, state ->
        when (state) {
            OrbState.LISTENING -> micAmp
            OrbState.SPEAKING -> spkAmp
            OrbState.THINKING -> 0.25f
            else -> 0f
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f)

    private var activeAiJob: Job? = null

    init {
        viewModelScope.launch {
            // Ensure initial conversation exists or attach to most recent
            conversations.collect { list ->
                if (_activeConversationId.value == null && list.isNotEmpty()) {
                    _activeConversationId.value = list.first().id
                }
            }
        }
        viewModelScope.launch {
            // Periodic real telemetry refresh
            while (isActive) {
                val snap = telemetryProvider.snapshot()
                _telemetry.value = snap
                if (!snap.isOnline && _orbState.value == OrbState.IDLE) {
                    _orbState.value = OrbState.OFFLINE
                } else if (snap.isOnline && _orbState.value == OrbState.OFFLINE) {
                    _orbState.value = OrbState.IDLE
                }
                delay(4_000L)
            }
        }
        viewModelScope.launch {
            audioPlayer.isSpeaking.collect { speaking ->
                if (speaking) {
                    _orbState.value = OrbState.SPEAKING
                } else if (_orbState.value == OrbState.SPEAKING) {
                    _orbState.value = if (_telemetry.value.isOnline) OrbState.IDLE else OrbState.OFFLINE
                }
            }
        }
        WakeWordService.onWakeWordCallback = {
            viewModelScope.launch {
                _statusBanner.value = "Wake phrase detected: Hey Jarvis"
                startVoiceInput()
            }
        }
        refreshWeather()
    }

    fun startNewConversation() {
        viewModelScope.launch {
            val id = memoryRepo.createConversation("Session")
            _activeConversationId.value = id
            _streamingText.value = ""
        }
    }

    fun selectConversation(id: Long) {
        _activeConversationId.value = id
        _streamingText.value = ""
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            memoryRepo.deleteConversation(id)
            if (_activeConversationId.value == id) {
                _activeConversationId.value = null
            }
        }
    }

    fun startVoiceInput() {
        // Interrupt assistant speech immediately when user starts speaking
        stopSpeaking()
        activeAiJob?.cancel()
        _orbState.value = OrbState.LISTENING
        val localeTag = settings.value.language.localeTag
        speechManager.startListening(
            localeTag = localeTag,
            onFinalResult = { spokenText ->
                _latestUserText.value = spokenText
                sendMessage(spokenText)
            },
            onError = { msg ->
                _statusBanner.value = msg
                pulseErrorAndReset()
            }
        )
    }

    fun stopVoiceInput() {
        speechManager.stopListening()
        if (_orbState.value == OrbState.LISTENING) {
            _orbState.value = if (_telemetry.value.isOnline) OrbState.IDLE else OrbState.OFFLINE
        }
    }

    fun stopSpeaking() {
        elevenLabsService.cancelActive()
        audioPlayer.stop()
        if (_orbState.value == OrbState.SPEAKING) {
            _orbState.value = if (_telemetry.value.isOnline) OrbState.IDLE else OrbState.OFFLINE
        }
    }

    fun cancelActiveRequest() {
        activeAiJob?.cancel()
        activeAiJob = null
        _streamingText.value = ""
        _orbState.value = if (_telemetry.value.isOnline) OrbState.IDLE else OrbState.OFFLINE
    }

    fun sendMessage(text: String, imageUri: Uri? = null) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() && imageUri == null) return

        stopSpeaking()
        activeAiJob?.cancel()
        _latestUserText.value = trimmed.ifEmpty { "Image analysis request" }
        _statusBanner.value = null

        activeAiJob = viewModelScope.launch {
            val convId = _activeConversationId.value ?: memoryRepo.createConversation(
                trimmed.take(32).ifBlank { "Image Session" }
            ).also { _activeConversationId.value = it }

            val langCode = JarvisPersonality.detectLanguageCode(trimmed)
            val historyBefore = memoryRepo.getMessagesOnce(convId)
            val bitmap = imageUri?.let { loadScaledBitmap(it) }

            memoryRepo.insertMessage(
                conversationId = convId,
                role = "user",
                content = trimmed.ifEmpty { "Analyze attached image." },
                languageCode = langCode,
                hasImage = bitmap != null
            )
            if (historyBefore.isEmpty()) {
                memoryRepo.updateConversationMeta(convId, trimmed.take(34).ifBlank { "Vision Query" })
            }

            _orbState.value = OrbState.THINKING
            _streamingText.value = ""

            try {
                val cfg = settings.value
                val relevantMemories = if (cfg.memoryEnabled) {
                    memoryRepo.retrieveRelevantMemories(trimmed, 10)
                } else emptyList()
                val telemetrySnap = telemetryProvider.snapshot()
                _telemetry.value = telemetrySnap

                val systemPrompt = JarvisPersonality.buildSystemInstruction(
                    language = cfg.language,
                    relevantMemories = relevantMemories,
                    telemetry = telemetrySnap
                )

                val reply = geminiService.streamReply(
                    preferredModel = cfg.geminiModel,
                    systemPrompt = systemPrompt,
                    history = historyBefore,
                    userText = trimmed,
                    imageBitmap = bitmap,
                    onPartialText = { partial ->
                        _streamingText.value = partial
                        if (partial.isNotBlank()) _latestAssistantText.value = partial
                    }
                )

                var actionSummary: String? = null
                val action = reply.action
                if (action != null) {
                    if (action.requiresConfirmation) {
                        _pendingAction.value = action
                        actionSummary = "Awaiting confirmation: ${action.summary}"
                    } else {
                        _orbState.value = OrbState.EXECUTING
                        val execResult = actionExecutor.execute(action)
                        actionSummary = execResult.message
                        _statusBanner.value = execResult.message
                        _telemetry.value = telemetryProvider.snapshot()
                    }
                }

                val finalText = reply.displayText
                _streamingText.value = ""
                _latestAssistantText.value = finalText
                memoryRepo.insertMessage(
                    conversationId = convId,
                    role = "assistant",
                    content = finalText,
                    languageCode = JarvisPersonality.detectLanguageCode(finalText),
                    actionSummary = actionSummary
                )

                if (cfg.voiceOutputEnabled) {
                    speakText(finalText, JarvisPersonality.detectLanguageCode(finalText))
                } else {
                    _orbState.value = if (_telemetry.value.isOnline) OrbState.IDLE else OrbState.OFFLINE
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI request timed out", e)
                _streamingText.value = ""
                val msg = "Response timed out. Please check your connection and try again."
                _latestAssistantText.value = msg
                _statusBanner.value = msg
                pulseErrorAndReset()
            } catch (e: CancellationException) {
                _streamingText.value = ""
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI request failed", e)
                _streamingText.value = ""
                val msg = e.localizedMessage ?: "Unable to reach Gemini AI."
                _latestAssistantText.value = msg
                _statusBanner.value = msg
                pulseErrorAndReset()
            }
        }
    }

    fun executeQuickAction(action: AssistantAction) {
        viewModelScope.launch {
            if (action.requiresConfirmation) {
                _pendingAction.value = action
                return@launch
            }
            _orbState.value = OrbState.EXECUTING
            val result = actionExecutor.execute(action)
            _statusBanner.value = result.message
            _latestAssistantText.value = result.message
            _telemetry.value = telemetryProvider.snapshot()
            delay(600L)
            _orbState.value = if (_telemetry.value.isOnline) OrbState.IDLE else OrbState.OFFLINE
        }
    }

    fun confirmPendingAction() {
        val action = _pendingAction.value ?: return
        _pendingAction.value = null
        viewModelScope.launch {
            _orbState.value = OrbState.EXECUTING
            val result = actionExecutor.execute(action)
            _statusBanner.value = result.message
            _latestAssistantText.value = result.message
            delay(600L)
            _orbState.value = if (_telemetry.value.isOnline) OrbState.IDLE else OrbState.OFFLINE
        }
    }

    fun cancelPendingAction() {
        val action = _pendingAction.value ?: return
        _pendingAction.value = null
        viewModelScope.launch {
            memoryRepo.logAction(action.type.name, "Cancelled by user: ${action.summary}", "CANCELLED")
            _statusBanner.value = "Action cancelled."
        }
    }

    private suspend fun speakText(text: String, languageCode: String) {
        val cfg = settings.value
        if (secureStorage.hasElevenLabsApiKey()) {
            when (
                val res = elevenLabsService.synthesizeToFile(
                    text = text,
                    voiceId = cfg.elevenLabsVoiceId,
                    modelId = cfg.elevenLabsModelId,
                    speed = cfg.speechSpeed,
                    stability = cfg.voiceStability,
                    similarity = cfg.voiceSimilarity
                )
            ) {
                is ElevenLabsResult.Success -> {
                    audioPlayer.playMp3File(res.audioFile)
                }
                is ElevenLabsResult.NotConfigured, is ElevenLabsResult.Error -> {
                    audioPlayer.speakWithDeviceTts(text, languageCode, cfg.speechSpeed)
                }
            }
        } else {
            audioPlayer.speakWithDeviceTts(text, languageCode, cfg.speechSpeed)
        }
    }

    private fun pulseErrorAndReset() {
        viewModelScope.launch {
            _orbState.value = OrbState.ERROR
            delay(1_800L)
            if (_orbState.value == OrbState.ERROR) {
                _orbState.value = if (_telemetry.value.isOnline) OrbState.IDLE else OrbState.OFFLINE
            }
        }
    }

    // Memory CRUD
    fun addMemory(title: String, content: String, category: MemoryCategory, sensitive: Boolean) {
        viewModelScope.launch {
            try {
                memoryRepo.saveMemory(title, content, category, sensitive)
                _statusBanner.value = "Memory saved locally."
            } catch (e: IllegalArgumentException) {
                _statusBanner.value = e.message
            }
        }
    }

    fun updateMemory(entry: MemoryEntry, title: String, content: String, category: MemoryCategory, sensitive: Boolean) {
        viewModelScope.launch {
            try {
                memoryRepo.updateMemory(entry, title, content, category, sensitive)
                _statusBanner.value = "Memory updated."
            } catch (e: IllegalArgumentException) {
                _statusBanner.value = e.message
            }
        }
    }

    fun deleteMemory(entry: MemoryEntry) {
        viewModelScope.launch {
            memoryRepo.deleteMemory(entry)
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            memoryRepo.clearAllMemories()
            _statusBanner.value = "All memories cleared."
        }
    }

    // Reminders
    fun addReminder(title: String, timeLabel: String) {
        viewModelScope.launch {
            memoryRepo.addReminder(title, timeLabel)
        }
    }

    fun toggleReminder(item: ReminderItem) {
        viewModelScope.launch {
            memoryRepo.toggleReminder(item.id, !item.isDone)
        }
    }

    fun deleteReminder(item: ReminderItem) {
        viewModelScope.launch {
            memoryRepo.deleteReminder(item.id)
        }
    }

    // Weather
    fun refreshWeather() {
        viewModelScope.launch {
            _weatherState.value = WeatherUiState.Loading
            val cfg = settings.value
            when (val res = weatherRepo.fetchWeather(cfg.weatherCity, cfg.weatherLat, cfg.weatherLon)) {
                is WeatherResult.Success -> _weatherState.value = WeatherUiState.Success(res.data)
                is WeatherResult.Error -> _weatherState.value = WeatherUiState.Error(res.message)
            }
        }
    }

    fun searchCities(query: String) {
        viewModelScope.launch {
            _cityResults.value = weatherRepo.searchCities(query)
        }
    }

    fun selectWeatherCity(city: CitySearchResult) {
        viewModelScope.launch {
            settingsRepo.setWeatherLocation(city.name, city.lat, city.lon)
            _cityResults.value = emptyList()
            when (val res = weatherRepo.fetchWeather(city.name, city.lat, city.lon)) {
                is WeatherResult.Success -> _weatherState.value = WeatherUiState.Success(res.data)
                is WeatherResult.Error -> _weatherState.value = WeatherUiState.Error(res.message)
            }
        }
    }

    fun updateWeatherCoordinates(lat: Double, lon: Double, label: String = "Current Location") {
        viewModelScope.launch {
            settingsRepo.setWeatherLocation(label, lat, lon)
            when (val res = weatherRepo.fetchWeather(label, lat, lon)) {
                is WeatherResult.Success -> _weatherState.value = WeatherUiState.Success(res.data)
                is WeatherResult.Error -> _weatherState.value = WeatherUiState.Error(res.message)
            }
        }
    }

    // Settings
    fun setGeminiModel(modelId: String) = viewModelScope.launch { settingsRepo.setGeminiModel(modelId) }
    fun setLanguage(lang: AssistantLanguage) = viewModelScope.launch { settingsRepo.setLanguage(lang) }
    fun setVoiceOutputEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepo.setVoiceOutputEnabled(enabled) }
    fun setMemoryEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepo.setMemoryEnabled(enabled) }
    fun setAnimationQuality(q: AnimationQuality) = viewModelScope.launch { settingsRepo.setAnimationQuality(q) }
    fun setBatterySaverMode(enabled: Boolean) = viewModelScope.launch { settingsRepo.setBatterySaverMode(enabled) }
    fun setScanlinesEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepo.setScanlinesEnabled(enabled) }
    fun setElevenLabsVoice(voiceId: String, modelId: String) =
        viewModelScope.launch { settingsRepo.setElevenLabsVoice(voiceId, modelId) }
    fun setVoiceTuning(speed: Float, stability: Float, similarity: Float) =
        viewModelScope.launch { settingsRepo.setVoiceTuning(speed, stability, similarity) }

    fun saveElevenLabsApiKey(key: String) {
        secureStorage.saveElevenLabsApiKey(key)
        _hasElevenLabsKey.value = secureStorage.hasElevenLabsApiKey()
        _statusBanner.value = if (_hasElevenLabsKey.value) {
            "ElevenLabs key saved encrypted in Android Keystore."
        } else {
            "ElevenLabs API key removed."
        }
    }

    fun setWakeWordEnabled(enabled: Boolean): Boolean {
        val ok = if (enabled) WakeWordManager.start(context) else {
            WakeWordManager.stop(context)
            true
        }
        viewModelScope.launch {
            settingsRepo.setWakeWordEnabled(enabled && ok)
        }
        return ok
    }

    fun testGeminiConnection() {
        viewModelScope.launch {
            _geminiTestState.value = ConnectionTestState(testing = true, message = "Testing Gemini AI Logic...")
            val res = geminiService.testConnection()
            _geminiTestState.value = res.fold(
                onSuccess = { ConnectionTestState(testing = false, message = it, success = true) },
                onFailure = {
                    ConnectionTestState(
                        testing = false,
                        message = it.localizedMessage ?: "Gemini connection failed.",
                        success = false
                    )
                }
            )
        }
    }

    fun testElevenLabsConnection() {
        viewModelScope.launch {
            _elevenLabsTestState.value = ConnectionTestState(testing = true, message = "Testing ElevenLabs voice...")
            val res = elevenLabsService.testConnection(settings.value.elevenLabsVoiceId)
            _elevenLabsTestState.value = res.fold(
                onSuccess = { ConnectionTestState(testing = false, message = it, success = true) },
                onFailure = {
                    ConnectionTestState(
                        testing = false,
                        message = it.localizedMessage ?: "ElevenLabs connection failed.",
                        success = false
                    )
                }
            )
        }
    }

    fun testSpeakSample() {
        viewModelScope.launch {
            speakText("Hello. JARVIS voice systems are calibrated and ready.", "en")
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            stopSpeaking()
            WakeWordManager.stop(context)
            memoryRepo.clearAllUserData()
            settingsRepo.resetDefaults()
            _activeConversationId.value = null
            _hasElevenLabsKey.value = false
            _statusBanner.value = "All local data, memories, and credentials erased."
        }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun refreshTelemetry() {
        _telemetry.value = telemetryProvider.snapshot()
    }

    private fun loadScaledBitmap(uri: Uri): Bitmap? {
        return try {
            val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                    decoder.isMutableRequired = false
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            }
            val maxDim = 1024
            if (raw.width > maxDim || raw.height > maxDim) {
                val scale = maxDim.toFloat() / maxOf(raw.width, raw.height)
                Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt(), (raw.height * scale).toInt(), true)
            } else raw
        } catch (_: Exception) {
            null
        }
    }

    override fun onCleared() {
        super.onCleared()
        WakeWordService.onWakeWordCallback = null
        speechManager.stopListening()
        audioPlayer.release()
    }

    companion object {
        private const val TAG = "JarvisViewModel"
    }
}
