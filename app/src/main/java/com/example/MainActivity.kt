package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.AlphaViewModel
import com.example.ui.screens.AlphaHomeScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AlphaTheme

private const val ROUTE_SETUP = "setup"
private const val ROUTE_HOME = "home"
private const val ROUTE_SETTINGS = "settings"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AlphaAppRoot()
        }
    }
}

@Composable
private fun AlphaAppRoot(viewModel: AlphaViewModel = viewModel()) {
    val context = LocalContext.current
    val navController = rememberNavController()

    val loadedSettings by viewModel.loadedSettings.collectAsStateWithLifecycle()
    val settings = loadedSettings ?: return
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val isProcessing by viewModel.isProcessing.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val rmsDb by viewModel.rmsDb.collectAsStateWithLifecycle()
    val weather by viewModel.latestWeather.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isScreenSharing by viewModel.isScreenSharing.collectAsStateWithLifecycle()
    val latestScreenFrame by viewModel.latestScreenFrame.collectAsStateWithLifecycle()
    val permissions by viewModel.permissionsState.collectAsStateWithLifecycle()
    val isTestingApi by viewModel.isTestingApi.collectAsStateWithLifecycle()
    val apiTestResult by viewModel.apiTestResult.collectAsStateWithLifecycle()

    val allPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissions()
    }

    val singlePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    var pendingPhotoPrompt by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.sendPhotoCommand(uri, pendingPhotoPrompt)
            pendingPhotoPrompt = ""
        }
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            viewModel.startScreenShareWithGrant(result.resultCode, result.data!!)
        }
    }

    fun launchScreenSharePrompt() {
        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        screenCaptureLauncher.launch(mgr.createScreenCaptureIntent())
    }

    // Automatically request all runtime permissions on very first launch
    LaunchedEffect(settings.permissionsRequestedOnStart) {
        if (!settings.permissionsRequestedOnStart) {
            viewModel.markPermissionsRequested()
            allPermissionsLauncher.launch(viewModel.allRequiredRuntimePermissions())
        }
    }

    // Ensure background service runs if enabled
    LaunchedEffect(settings.backgroundVoiceEnabled) {
        if (settings.backgroundVoiceEnabled) {
            com.example.service.AlphaVoiceService.start(context)
        }
    }

    // Listen to coordinator events (e.g. voice command asking for screen share or missing permission)
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                CoordinatorEvent.RequestScreenSharePermission -> launchScreenSharePrompt()
                is CoordinatorEvent.RequestMissingPermission -> singlePermissionLauncher.launch(event.permission)
            }
        }
    }

    AlphaTheme(themeMode = settings.themeMode) {
        val startRoute = if (settings.isApiConfigured) ROUTE_HOME else ROUTE_SETUP

        NavHost(
            navController = navController,
            startDestination = startRoute
        ) {
            composable(ROUTE_SETUP) {
                SetupScreen(
                    settings = settings,
                    permissions = permissions,
                    isTestingApi = isTestingApi,
                    apiTestResult = apiTestResult,
                    onRequestAllPermissions = {
                        allPermissionsLauncher.launch(viewModel.allRequiredRuntimePermissions())
                    },
                    onTestApi = { provider, key, model, url ->
                        viewModel.testApiConfig(provider, key, model, url)
                    },
                    onSaveAndContinue = { provider, key, model, url ->
                        viewModel.saveApiConfig(provider, key, model, url)
                        navController.navigate(ROUTE_HOME) {
                            popUpTo(ROUTE_SETUP) { inclusive = true }
                        }
                    }
                )
            }

            composable(ROUTE_HOME) {
                AlphaHomeScreen(
                    settings = settings,
                    messages = messages,
                    isProcessing = isProcessing,
                    isListening = isListening,
                    isSpeaking = isSpeaking,
                    partialTranscript = partialTranscript,
                    rmsDb = rmsDb,
                    weather = weather,
                    statusBanner = statusBanner,
                    isScreenSharing = isScreenSharing,
                    latestScreenFrame = latestScreenFrame,
                    onToggleMic = { viewModel.toggleBlueMic() },
                    onSendText = { viewModel.sendTextCommand(it) },
                    onPickPhoto = { prompt ->
                        pendingPhotoPrompt = prompt
                        photoPickerLauncher.launch(
                            androidx.activity.result.PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    },
                    onSpeakMessage = { viewModel.speakMessage(it) },
                    onRefreshWeather = { viewModel.coordinator.refreshWeatherSilently() },
                    onAskWeather = { viewModel.fetchCurrentWeather() },
                    onToggleScreenShare = {
                        if (isScreenSharing) {
                            viewModel.stopScreenShare()
                        } else {
                            launchScreenSharePrompt()
                        }
                    },
                    onAnalyzeScreen = { viewModel.analyzeScreen() },
                    onToggleTheme = { viewModel.cycleThemeMode() },
                    onToggleVoice = { viewModel.setVoiceEnabled(!settings.voiceEnabled) },
                    onOpenSettings = {
                        viewModel.clearApiTestResult()
                        navController.navigate(ROUTE_SETTINGS)
                    }
                )
            }

            composable(ROUTE_SETTINGS) {
                SettingsScreen(
                    settings = settings,
                    permissions = permissions,
                    isTestingApi = isTestingApi,
                    apiTestResult = apiTestResult,
                    onBack = { navController.popBackStack() },
                    onSaveApiConfig = { provider, key, model, url ->
                        viewModel.saveApiConfig(provider, key, model, url)
                    },
                    onTestApiConfig = { provider, key, model, url ->
                        viewModel.testApiConfig(provider, key, model, url)
                    },
                    onThemeModeChange = { viewModel.setThemeMode(it) },
                    onVoiceEnabledChange = { viewModel.setVoiceEnabled(it) },
                    onSpeechRateChange = { viewModel.setSpeechRate(it) },
                    onTestVoice = {
                        viewModel.speakMessage("Merhaba, ben Alpha. Türkçe ses ayarlarınız aktif ve hazır.")
                    },
                    onBackgroundVoiceChange = { enabled ->
                        if (enabled) {
                            val hasMic = permissions.firstOrNull {
                                it.permission == android.Manifest.permission.RECORD_AUDIO
                            }?.isGranted == true
                            if (!hasMic) {
                                allPermissionsLauncher.launch(viewModel.allRequiredRuntimePermissions())
                            } else {
                                viewModel.setBackgroundVoiceEnabled(true)
                            }
                        } else {
                            viewModel.setBackgroundVoiceEnabled(false)
                        }
                    },
                    onContinuousListeningChange = { viewModel.setContinuousListening(it) },
                    onRequestAllPermissions = {
                        allPermissionsLauncher.launch(viewModel.allRequiredRuntimePermissions())
                    },
                    onOpenAppSettings = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                    },
                    onClearHistory = { viewModel.clearChatHistory() }
                )
            }
        }
    }
}
