package com.example

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.example.data.ai.AiConversationTurn
import com.example.data.ai.AlphaActionType
import com.example.data.ai.AlphaAiClient
import com.example.data.ai.AlphaPromptBuilder
import com.example.data.local.AlphaDatabase
import com.example.data.local.ChatMessageEntity
import com.example.data.preferences.AlphaPreferences
import com.example.data.preferences.AlphaSettings
import com.example.device.PhoneControlManager
import com.example.device.ScreenShareManager
import com.example.device.VoiceController
import com.example.device.WeatherInfo
import com.example.device.WeatherRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CoordinatorEvent {
    data object RequestScreenSharePermission : CoordinatorEvent
    data class RequestMissingPermission(val permission: String) : CoordinatorEvent
}

class AlphaCoordinator private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    val preferences = AlphaPreferences(appContext)
    val database = AlphaDatabase.getInstance(appContext)
    val chatDao = database.chatDao()
    val aiClient = AlphaAiClient()
    val weatherRepository = WeatherRepository(appContext)
    val phoneControl = PhoneControlManager(appContext)
    val voiceController = VoiceController(appContext)
    val screenShareManager = ScreenShareManager(appContext)

    val loadedSettings: StateFlow<AlphaSettings?> = preferences.settingsFlow
        .stateIn(scope, SharingStarted.Eagerly, null)

    val settings: StateFlow<AlphaSettings> = preferences.settingsFlow
        .stateIn(scope, SharingStarted.Eagerly, AlphaSettings())

    val messages: StateFlow<List<ChatMessageEntity>> = chatDao.observeAll()
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _latestWeather = MutableStateFlow<WeatherInfo?>(null)
    val latestWeather: StateFlow<WeatherInfo?> = _latestWeather.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _events = MutableSharedFlow<CoordinatorEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<CoordinatorEvent> = _events.asSharedFlow()

    private var lastKnownLocationLabel: String? = null

    fun refreshWeatherSilently() {
        if (!weatherRepository.hasLocationPermission()) return
        scope.launch {
            weatherRepository.getWeather(null).onSuccess { weather ->
                _latestWeather.value = weather
                lastKnownLocationLabel = weather.locationName
            }
        }
    }

    fun startVoiceListening(fromBackground: Boolean = false) {
        val currentSettings = settings.value
        if (!currentSettings.isApiConfigured) {
            val msg = "Alpha'yı kullanmak için önce bir AI API anahtarı girmelisiniz."
            _statusBanner.value = msg
            if (currentSettings.voiceEnabled) {
                voiceController.speak(msg, currentSettings.speechRate)
            }
            return
        }

        voiceController.startListening(
            onResult = { spokenText ->
                submitUserMessage(
                    text = spokenText,
                    autoContinueListening = fromBackground && settings.value.continuousListening
                )
            },
            onError = { errMsg ->
                _statusBanner.value = errMsg
                if (fromBackground && settings.value.continuousListening && voiceController.hasMicPermission()) {
                    mainHandler.postDelayed({
                        if (settings.value.backgroundVoiceEnabled && settings.value.continuousListening) {
                            startVoiceListening(fromBackground = true)
                        }
                    }, 1200L)
                }
            }
        )
    }

    fun submitUserMessage(
        text: String,
        attachScreenFrame: Boolean = false,
        customImageJpeg: ByteArray? = null,
        autoContinueListening: Boolean = false
    ) {
        val cleanInput = text.trim()
        if (cleanInput.isBlank() || _isProcessing.value) return

        scope.launch {
            _isProcessing.value = true
            _statusBanner.value = null

            val currentSettings = preferences.settingsFlow.first()
            chatDao.insert(ChatMessageEntity(role = "USER", content = cleanInput))

            if (!currentSettings.isApiConfigured) {
                val reply = "Henüz bir AI API anahtarı tanımlı değil. Lütfen API ayarlarından anahtarınızı girin."
                chatDao.insert(ChatMessageEntity(role = "ASSISTANT", content = reply, isError = true))
                speakIfEnabled(reply, currentSettings, autoContinueListening)
                _isProcessing.value = false
                return@launch
            }

            if (lastKnownLocationLabel == null && weatherRepository.hasLocationPermission()) {
                lastKnownLocationLabel = weatherRepository.getQuickLocationLabel()
            }

            val recentTurns = chatDao.getRecent(10).reversed().dropLast(1).map {
                AiConversationTurn(isUser = it.role == "USER", text = it.content)
            }

            val systemPrompt = AlphaPromptBuilder.buildSystemPrompt(
                locationSummary = lastKnownLocationLabel,
                isScreenSharing = screenShareManager.isSharing.value,
                hasContactsPermission = phoneControl.hasContactsPermission(),
                hasCallPermission = phoneControl.hasCallPermission(),
                hasLocationPermission = weatherRepository.hasLocationPermission()
            )

            val shouldAttachScreen = (attachScreenFrame || looksLikeScreenAnalysis(cleanInput)) &&
                screenShareManager.isSharing.value
            val jpegBytes = customImageJpeg
                ?: if (shouldAttachScreen) screenShareManager.getLatestFrameJpegBytes() else null

            val aiResult = aiClient.generateResponse(
                settings = currentSettings,
                systemPrompt = systemPrompt,
                history = recentTurns,
                userMessage = cleanInput,
                screenCaptureJpeg = jpegBytes
            )

            aiResult.fold(
                onSuccess = { parsed ->
                    val execution = executeAction(parsed.action, parsed.params, parsed.reply)
                    val finalReply = execution.finalReply
                    chatDao.insert(
                        ChatMessageEntity(
                            role = "ASSISTANT",
                            content = finalReply,
                            actionBadge = parsed.action.badgeLabel,
                            isError = execution.isError
                        )
                    )
                    speakIfEnabled(finalReply, currentSettings, autoContinueListening)
                },
                onFailure = { error ->
                    val errorMsg = error.localizedMessage ?: "AI yanıtı alınamadı."
                    chatDao.insert(
                        ChatMessageEntity(
                            role = "ASSISTANT",
                            content = errorMsg,
                            isError = true
                        )
                    )
                    speakIfEnabled(errorMsg, currentSettings, autoContinueListening)
                }
            )
            _isProcessing.value = false
        }
    }

    private data class ActionExecutionOutcome(
        val finalReply: String,
        val isError: Boolean = false
    )

    private suspend fun executeAction(
        action: AlphaActionType,
        params: Map<String, String>,
        aiReply: String
    ): ActionExecutionOutcome {
        return when (action) {
            AlphaActionType.NONE -> ActionExecutionOutcome(aiReply)

            AlphaActionType.PLAY_SPOTIFY -> {
                val query = params["query"].orEmpty()
                val outcome = phoneControl.playOnSpotify(query)
                ActionExecutionOutcome(
                    finalReply = if (outcome.success) aiReply.ifBlank { outcome.spokenFeedback } else outcome.spokenFeedback,
                    isError = !outcome.success
                )
            }

            AlphaActionType.CALL_CONTACT -> {
                val name = params["name"].orEmpty()
                val phone = params["phone"]
                val outcome = phoneControl.callContactOrNumber(name, phone)
                outcome.needsPermission?.let { _events.tryEmit(CoordinatorEvent.RequestMissingPermission(it)) }
                ActionExecutionOutcome(
                    finalReply = if (outcome.success && outcome.needsPermission == null) {
                        outcome.spokenFeedback
                    } else {
                        outcome.spokenFeedback
                    },
                    isError = !outcome.success
                )
            }

            AlphaActionType.INSTALL_APP -> {
                val appName = params["appName"].orEmpty()
                val outcome = phoneControl.installAppFromPlayStore(appName)
                ActionExecutionOutcome(outcome.spokenFeedback, isError = !outcome.success)
            }

            AlphaActionType.OPEN_APP -> {
                val appName = params["appName"].orEmpty()
                val outcome = phoneControl.openInstalledApp(appName)
                ActionExecutionOutcome(outcome.spokenFeedback, isError = !outcome.success)
            }

            AlphaActionType.GET_WEATHER -> {
                val city = params["city"]?.takeIf { it.isNotBlank() }
                val weatherRes = weatherRepository.getWeather(city)
                weatherRes.fold(
                    onSuccess = { info ->
                        _latestWeather.value = info
                        if (city == null) lastKnownLocationLabel = info.locationName
                        ActionExecutionOutcome(info.toSpokenSummary())
                    },
                    onFailure = { err ->
                        if (err is SecurityException) {
                            _events.tryEmit(CoordinatorEvent.RequestMissingPermission(android.Manifest.permission.ACCESS_FINE_LOCATION))
                        }
                        ActionExecutionOutcome(err.localizedMessage ?: "Hava durumu alınamadı.", isError = true)
                    }
                )
            }

            AlphaActionType.SCREEN_SHARE -> {
                val mode = params["mode"]?.lowercase().orEmpty()
                when (mode) {
                    "stop" -> {
                        stopScreenShareService()
                        ActionExecutionOutcome("Ekran paylaşımı durduruldu.")
                    }
                    "analyze" -> {
                        if (screenShareManager.isSharing.value) {
                            ActionExecutionOutcome(aiReply)
                        } else {
                            _events.tryEmit(CoordinatorEvent.RequestScreenSharePermission)
                            ActionExecutionOutcome("Ekranınızı görebilmem için ekran paylaşımı iznini onaylayın.")
                        }
                    }
                    else -> {
                        if (screenShareManager.isSharing.value) {
                            ActionExecutionOutcome("Ekran paylaşımı zaten aktif.")
                        } else {
                            _events.tryEmit(CoordinatorEvent.RequestScreenSharePermission)
                            ActionExecutionOutcome("Ekran paylaşımını başlatmak için onay penceresini açıyorum.")
                        }
                    }
                }
            }

            AlphaActionType.TORCH -> {
                val enabled = params["enabled"]?.lowercase() != "false"
                val outcome = phoneControl.setTorch(enabled)
                ActionExecutionOutcome(outcome.spokenFeedback, isError = !outcome.success)
            }

            AlphaActionType.SET_ALARM -> {
                val outcome = phoneControl.setAlarm(params["hour"], params["minute"], params["label"])
                ActionExecutionOutcome(outcome.spokenFeedback, isError = !outcome.success)
            }

            AlphaActionType.WEB_SEARCH -> {
                val outcome = phoneControl.webSearch(params["query"].orEmpty())
                ActionExecutionOutcome(outcome.spokenFeedback, isError = !outcome.success)
            }

            AlphaActionType.SEND_SMS -> {
                val outcome = phoneControl.sendSms(params["name"].orEmpty(), params["message"].orEmpty())
                ActionExecutionOutcome(outcome.spokenFeedback, isError = !outcome.success)
            }
        }
    }

    private fun speakIfEnabled(
        reply: String,
        settings: AlphaSettings,
        autoContinueListening: Boolean
    ) {
        if (settings.voiceEnabled) {
            voiceController.speak(reply, settings.speechRate) {
                if (autoContinueListening && this.settings.value.backgroundVoiceEnabled) {
                    mainHandler.postDelayed({
                        startVoiceListening(fromBackground = true)
                    }, 550L)
                }
            }
        } else if (autoContinueListening && this.settings.value.backgroundVoiceEnabled) {
            mainHandler.postDelayed({
                startVoiceListening(fromBackground = true)
            }, 550L)
        }
    }

    private fun looksLikeScreenAnalysis(input: String): Boolean {
        val lower = input.lowercase()
        return ("ekran" in lower && ("ne var" in lower || "analiz" in lower || "bak" in lower || "oku" in lower || "gör" in lower))
    }

    fun stopScreenShareService() {
        screenShareManager.stopProjection()
        runCatching {
            appContext.stopService(Intent(appContext, com.example.service.AlphaScreenShareService::class.java))
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: AlphaCoordinator? = null

        fun getInstance(context: Context): AlphaCoordinator {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AlphaCoordinator(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
