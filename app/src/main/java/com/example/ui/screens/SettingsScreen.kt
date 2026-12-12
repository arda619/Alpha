package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AiProvider
import com.example.data.preferences.AlphaSettings
import com.example.data.preferences.ThemeMode
import com.example.ui.PermissionItemState
import com.example.ui.theme.AlphaBlue
import com.example.ui.theme.AlphaSuccess
import com.example.ui.theme.AlphaWarning
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AlphaSettings,
    permissions: List<PermissionItemState>,
    isTestingApi: Boolean,
    apiTestResult: Pair<Boolean, String>?,
    onBack: () -> Unit,
    onSaveApiConfig: (AiProvider, String, String, String) -> Unit,
    onTestApiConfig: (AiProvider, String, String, String) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onVoiceEnabledChange: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onTestVoice: () -> Unit,
    onBackgroundVoiceChange: (Boolean) -> Unit,
    onContinuousListeningChange: (Boolean) -> Unit,
    onRequestAllPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedProvider by rememberSaveable(settings.provider) { mutableStateOf(settings.provider) }
    var apiKey by rememberSaveable(settings.apiKey) { mutableStateOf(settings.apiKey) }
    var modelName by rememberSaveable(settings.modelName) { mutableStateOf(settings.modelName) }
    var customBaseUrl by rememberSaveable(settings.customBaseUrl) { mutableStateOf(settings.customBaseUrl) }
    var showKey by rememberSaveable { mutableStateOf(false) }
    var savedToast by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = modifier.fillMaxSize()
    ) { padding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Geri dön"
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Alpha Ayarları",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                // 1. AI API Change Section
                SettingsCard(title = "AI API Değiştir & Yapılandır", icon = Icons.Rounded.Key) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AiProvider.entries.forEach { provider ->
                            FilterChip(
                                selected = selectedProvider == provider,
                                onClick = {
                                    selectedProvider = provider
                                    modelName = provider.defaultModel
                                    customBaseUrl = provider.defaultBaseUrl
                                    savedToast = false
                                },
                                label = { Text(provider.displayName) },
                                modifier = Modifier.testTag("settings_provider_${provider.name}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = {
                            apiKey = it
                            savedToast = false
                        },
                        label = { Text("API Anahtarı") },
                        placeholder = { Text(selectedProvider.keyHint) },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Anahtarı göster veya gizle"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_api_key_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = modelName,
                        onValueChange = {
                            modelName = it
                            savedToast = false
                        },
                        label = { Text("Model") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_model_input")
                    )

                    if (selectedProvider == AiProvider.CUSTOM) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = customBaseUrl,
                            onValueChange = {
                                customBaseUrl = it
                                savedToast = false
                            },
                            label = { Text("Base URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (apiTestResult != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = apiTestResult.second,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (apiTestResult.first) AlphaSuccess else MaterialTheme.colorScheme.error
                        )
                    }

                    if (savedToast) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "API ayarları kaydedildi!",
                            style = MaterialTheme.typography.labelLarge,
                            color = AlphaSuccess
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            enabled = apiKey.isNotBlank() && !isTestingApi,
                            onClick = { onTestApiConfig(selectedProvider, apiKey, modelName, customBaseUrl) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_test_api_button")
                        ) {
                            if (isTestingApi) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            } else {
                                Text("Bağlantıyı Test Et")
                            }
                        }
                        Button(
                            enabled = apiKey.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AlphaBlue,
                                contentColor = Color.White
                            ),
                            onClick = {
                                onSaveApiConfig(selectedProvider, apiKey, modelName, customBaseUrl)
                                savedToast = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_save_api_button")
                        ) {
                            Text("Kaydet")
                        }
                    }
                }

                // 2. Voice & Background Mode Section
                SettingsCard(title = "Ses ve Arka Plan Çalışması", icon = Icons.AutoMirrored.Rounded.VolumeUp) {
                    SettingsSwitchRow(
                        title = "Sesli Yanıt (TTS)",
                        subtitle = "Alpha yanıtlarını Türkçe sesli okusun.",
                        checked = settings.voiceEnabled,
                        onCheckedChange = onVoiceEnabledChange,
                        testTag = "settings_voice_switch"
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Konuşma Hızı: ${(settings.speechRate * 10).roundToInt() / 10f}x",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Slider(
                        value = settings.speechRate,
                        onValueChange = onSpeechRateChange,
                        valueRange = 0.6f..1.5f
                    )
                    OutlinedButton(
                        onClick = onTestVoice,
                        modifier = Modifier.testTag("settings_test_voice_button")
                    ) {
                        Text("Alpha Sesini Test Et")
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    SettingsSwitchRow(
                        title = "Arka Planda Sesli Çalış",
                        subtitle = "Uygulamadan çıksanız bile bildirim üzerinden sesli komut alır.",
                        checked = settings.backgroundVoiceEnabled,
                        onCheckedChange = onBackgroundVoiceChange,
                        testTag = "settings_background_switch"
                    )

                    if (settings.backgroundVoiceEnabled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        SettingsSwitchRow(
                            title = "Sürekli Eller Serbest Dinleme",
                            subtitle = "Alpha yanıtını bitirdikten sonra otomatik tekrar dinler.",
                            checked = settings.continuousListening,
                            onCheckedChange = onContinuousListeningChange,
                            testTag = "settings_continuous_switch"
                        )
                    }
                }

                // 3. Dark Theme Section
                SettingsCard(title = "Tema Seçeneği", icon = Icons.Rounded.DarkMode) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("settings_theme_${mode.name}")
                            )
                        }
                    }
                }

                // 4. Permissions Section
                SettingsCard(title = "Uygulama İzinleri", icon = Icons.Rounded.Security) {
                    permissions.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (item.isGranted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (item.isGranted) AlphaSuccess else AlphaWarning,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = item.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = onRequestAllPermissions,
                            colors = ButtonDefaults.buttonColors(containerColor = AlphaBlue, contentColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_request_permissions_button")
                        ) {
                            Text("Tüm İzinleri İste")
                        }
                        OutlinedButton(
                            onClick = onOpenAppSettings,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sistem Ayarları")
                        }
                    }
                }

                // 5. Chat History
                OutlinedButton(
                    onClick = onClearHistory,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_clear_history_button")
                ) {
                    Icon(imageVector = Icons.Rounded.DeleteOutline, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sohbet Geçmişini Temizle")
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = icon, contentDescription = null, tint = AlphaBlue)
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
