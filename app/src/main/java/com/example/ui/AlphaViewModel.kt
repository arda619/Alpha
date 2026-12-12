package com.example.ui

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AlphaCoordinator
import com.example.CoordinatorEvent
import com.example.data.preferences.AiProvider
import com.example.data.preferences.AlphaSettings
import com.example.data.preferences.ThemeMode
import com.example.service.AlphaScreenShareService
import com.example.service.AlphaVoiceService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PermissionItemState(
    val permission: String,
    val title: String,
    val description: String,
    val isGranted: Boolean
)

class AlphaViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    val coordinator = AlphaCoordinator.getInstance(context)

    val loadedSettings: StateFlow<AlphaSettings?> = coordinator.loadedSettings
    val settings: StateFlow<AlphaSettings> = coordinator.settings
    val messages = coordinator.messages
    val isProcessing = coordinator.isProcessing
    val latestWeather = coordinator.latestWeather
    val statusBanner = coordinator.statusBanner
    val events: SharedFlow<CoordinatorEvent> = coordinator.events

    val isListening = coordinator.voiceController.isListening
    val isSpeaking = coordinator.voiceController.isSpeaking
    val partialTranscript = coordinator.voiceController.partialTranscript
    val rmsDb = coordinator.voiceController.rmsDb

    val isScreenSharing = coordinator.screenShareManager.isSharing
    val latestScreenFrame = coordinator.screenShareManager.latestFrame

    private val _permissionsState = MutableStateFlow<List<PermissionItemState>>(emptyList())
    val permissionsState: StateFlow<List<PermissionItemState>> = _permissionsState.asStateFlow()

    private val _apiTestResult = MutableStateFlow<Pair<Boolean, String>?>(null)
    val apiTestResult: StateFlow<Pair<Boolean, String>?> = _apiTestResult.asStateFlow()

    private val _isTestingApi = MutableStateFlow(false)
    val isTestingApi: StateFlow<Boolean> = _isTestingApi.asStateFlow()

    init {
        refreshPermissions()
        coordinator.refreshWeatherSilently()
    }

    fun allRequiredRuntimePermissions(): Array<String> {
        val list = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.CALL_PHONE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return list.toTypedArray()
    }

    fun refreshPermissions() {
        val items = mutableListOf(
            PermissionItemState(
                permission = Manifest.permission.RECORD_AUDIO,
                title = "Mikrofon",
                description = "Alpha ile sesli konuşmak ve arka planda komut almak için.",
                isGranted = isGranted(Manifest.permission.RECORD_AUDIO)
            ),
            PermissionItemState(
                permission = Manifest.permission.ACCESS_FINE_LOCATION,
                title = "Konum",
                description = "Bulunduğunuz yerin anlık hava durumunu söylemek için.",
                isGranted = isGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
                    isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)
            ),
            PermissionItemState(
                permission = Manifest.permission.READ_CONTACTS,
                title = "Rehber",
                description = "Telefon rehberinizdeki kişileri bulup arayabilmek için.",
                isGranted = isGranted(Manifest.permission.READ_CONTACTS)
            ),
            PermissionItemState(
                permission = Manifest.permission.CALL_PHONE,
                title = "Telefon Arama",
                description = "Sesli komutla doğrudan arama başlatabilmek için.",
                isGranted = isGranted(Manifest.permission.CALL_PHONE)
            )
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            items.add(
                PermissionItemState(
                    permission = Manifest.permission.POST_NOTIFICATIONS,
                    title = "Bildirimler",
                    description = "Arka plan sesli modu ve ekran paylaşımı kontrolü için.",
                    isGranted = isGranted(Manifest.permission.POST_NOTIFICATIONS)
                )
            )
        }
        _permissionsState.value = items
        if (isGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
            isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)
        ) {
            coordinator.refreshWeatherSilently()
        }
    }

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun markPermissionsRequested() {
        viewModelScope.launch {
            coordinator.preferences.markPermissionsRequested()
        }
    }

    fun toggleBlueMic() {
        if (isSpeaking.value) {
            coordinator.voiceController.stopSpeaking()
            return
        }
        if (isListening.value) {
            coordinator.voiceController.stopListening()
        } else {
            coordinator.startVoiceListening(fromBackground = false)
        }
    }

    fun sendTextCommand(text: String, attachScreen: Boolean = false) {
        coordinator.submitUserMessage(text, attachScreenFrame = attachScreen)
    }

    fun sendPhotoCommand(uri: android.net.Uri, prompt: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val raw = android.graphics.BitmapFactory.decodeStream(stream) ?: return@use null
                    val maxDim = 1024f
                    val scale = minOf(1f, maxDim / maxOf(raw.width, raw.height).coerceAtLeast(1))
                    val scaled = if (scale < 1f) {
                        android.graphics.Bitmap.createScaledBitmap(
                            raw,
                            (raw.width * scale).toInt().coerceAtLeast(1),
                            (raw.height * scale).toInt().coerceAtLeast(1),
                            true
                        )
                    } else {
                        raw
                    }
                    val out = java.io.ByteArrayOutputStream()
                    scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, out)
                    if (scaled !== raw) scaled.recycle()
                    raw.recycle()
                    out.toByteArray()
                }
            }.getOrNull()

            if (bytes != null) {
                val question = prompt.trim().ifBlank { "Bu görselde ne var? Türkçe olarak açıkla." }
                coordinator.submitUserMessage(text = question, customImageJpeg = bytes)
            }
        }
    }

    fun speakMessage(text: String) {
        coordinator.voiceController.speak(text, settings.value.speechRate)
    }

    fun stopSpeaking() {
        coordinator.voiceController.stopSpeaking()
    }

    fun fetchCurrentWeather() {
        coordinator.submitUserMessage("Güncel bulunduğum yerin hava durumu nasıl?")
    }

    fun startScreenShareWithGrant(resultCode: Int, data: Intent) {
        AlphaScreenShareService.start(context, resultCode, data)
    }

    fun stopScreenShare() {
        coordinator.stopScreenShareService()
    }

    fun analyzeScreen() {
        if (isScreenSharing.value) {
            coordinator.submitUserMessage(
                text = "Şu an ekranımda ne görünüyor? Kısaca özetle ve yardımcı ol.",
                attachScreenFrame = true
            )
        }
    }

    fun saveApiConfig(
        provider: AiProvider,
        apiKey: String,
        modelName: String,
        customBaseUrl: String
    ) {
        viewModelScope.launch {
            coordinator.preferences.saveApiConfig(provider, apiKey, modelName, customBaseUrl)
            _apiTestResult.value = null
        }
    }

    fun testApiConfig(
        provider: AiProvider,
        apiKey: String,
        modelName: String,
        customBaseUrl: String
    ) {
        viewModelScope.launch {
            _isTestingApi.value = true
            _apiTestResult.value = null
            val probeSettings = settings.value.copy(
                provider = provider,
                apiKey = apiKey.trim(),
                modelName = modelName.trim().ifBlank { provider.defaultModel },
                customBaseUrl = customBaseUrl.trim().ifBlank { provider.defaultBaseUrl }
            )
            val result = coordinator.aiClient.testConnection(probeSettings)
            _apiTestResult.value = result.fold(
                onSuccess = { msg -> true to "Bağlantı başarılı: $msg" },
                onFailure = { err -> false to (err.localizedMessage ?: "Bağlantı kurulamadı.") }
            )
            _isTestingApi.value = false
        }
    }

    fun clearApiTestResult() {
        _apiTestResult.value = null
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            coordinator.preferences.setThemeMode(mode)
        }
    }

    fun cycleThemeMode() {
        val next = when (settings.value.themeMode) {
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.SYSTEM -> ThemeMode.DARK
        }
        setThemeMode(next)
    }

    fun setVoiceEnabled(enabled: Boolean) {
        viewModelScope.launch {
            coordinator.preferences.setVoiceEnabled(enabled)
            if (!enabled) coordinator.voiceController.stopSpeaking()
        }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch {
            coordinator.preferences.setSpeechRate(rate)
        }
    }

    fun setBackgroundVoiceEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                if (!isGranted(Manifest.permission.RECORD_AUDIO)) {
                    coordinator.preferences.setBackgroundVoiceEnabled(false)
                    return@launch
                }
                coordinator.preferences.setBackgroundVoiceEnabled(true)
                AlphaVoiceService.start(context)
            } else {
                coordinator.preferences.setBackgroundVoiceEnabled(false)
                AlphaVoiceService.stop(context)
            }
        }
    }

    fun setContinuousListening(enabled: Boolean) {
        viewModelScope.launch {
            coordinator.preferences.setContinuousListening(enabled)
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            coordinator.chatDao.clearAll()
        }
    }
}
