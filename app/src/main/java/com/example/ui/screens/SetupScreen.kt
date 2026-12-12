package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.AiProvider
import com.example.data.preferences.AlphaSettings
import com.example.ui.PermissionItemState
import com.example.ui.theme.AlphaBlue
import com.example.ui.theme.AlphaSuccess
import com.example.ui.theme.AlphaWarning

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupScreen(
    settings: AlphaSettings,
    permissions: List<PermissionItemState>,
    isTestingApi: Boolean,
    apiTestResult: Pair<Boolean, String>?,
    onRequestAllPermissions: () -> Unit,
    onTestApi: (AiProvider, String, String, String) -> Unit,
    onSaveAndContinue: (AiProvider, String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedProvider by rememberSaveable { mutableStateOf(settings.provider) }
    var apiKey by rememberSaveable { mutableStateOf(settings.apiKey) }
    var modelName by rememberSaveable { mutableStateOf(settings.modelName) }
    var customBaseUrl by rememberSaveable { mutableStateOf(settings.customBaseUrl) }
    var showKey by rememberSaveable { mutableStateOf(false) }

    val allGranted = permissions.isNotEmpty() && permissions.all { it.isGranted }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = modifier.fillMaxSize()
    ) { padding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 600.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_alpha_orb),
                    contentDescription = "Alpha Yapay Zeka Küresi",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Alpha'ya Hoş Geldin",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Başlamak için telefon izinlerini onaylayın ve kullanmak istediğiniz AI API anahtarını girin.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Permissions Section
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = AlphaBlue
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "1. Gerekli Telefon İzinleri",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            if (allGranted) {
                                Text(
                                    text = "Tamamlandı",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AlphaSuccess
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        permissions.forEach { perm ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = if (perm.isGranted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (perm.isGranted) AlphaSuccess else AlphaWarning,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${perm.title}: ",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (perm.isGranted) "Onaylı" else "İzin bekleniyor",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = onRequestAllPermissions,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_request_permissions_button")
                        ) {
                            Text(if (allGranted) "İzinleri Yeniden Kontrol Et" else "Tüm İzinleri İste")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // AI API Setup Section
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = AlphaBlue
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "2. AI API Bağlantısı",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Kullanmak istediğiniz yapay zeka sağlayıcısını seçin. İstediğiniz zaman Ayarlar'dan değiştirebilirsiniz.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))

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
                                    },
                                    label = { Text(provider.displayName) },
                                    modifier = Modifier.testTag("setup_provider_${provider.name}")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = selectedProvider.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = apiKey,
                            onValueChange = { apiKey = it },
                            label = { Text("API Anahtarı (${selectedProvider.displayName})") },
                            placeholder = { Text(selectedProvider.keyHint) },
                            singleLine = true,
                            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(
                                        imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (showKey) "Anahtarı gizle" else "Anahtarı göster"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_api_key_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = modelName,
                            onValueChange = { modelName = it },
                            label = { Text("Model Adı") },
                            placeholder = { Text(selectedProvider.defaultModel) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_model_input")
                        )

                        if (selectedProvider == AiProvider.CUSTOM) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = customBaseUrl,
                                onValueChange = { customBaseUrl = it },
                                label = { Text("Özel API Base URL") },
                                placeholder = { Text("https://api.example.com/v1") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("setup_custom_url_input")
                            )
                        }

                        if (apiTestResult != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = (if (apiTestResult.first) AlphaSuccess else MaterialTheme.colorScheme.error).copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = apiTestResult.second,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (apiTestResult.first) AlphaSuccess else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                enabled = apiKey.isNotBlank() && !isTestingApi,
                                onClick = { onTestApi(selectedProvider, apiKey, modelName, customBaseUrl) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("setup_test_api_button")
                            ) {
                                if (isTestingApi) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Text("Test Et")
                                }
                            }
                            Button(
                                enabled = apiKey.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AlphaBlue,
                                    contentColor = Color.White
                                ),
                                onClick = { onSaveAndContinue(selectedProvider, apiKey, modelName, customBaseUrl) },
                                modifier = Modifier
                                    .weight(1.4f)
                                    .testTag("setup_save_continue_button")
                            ) {
                                Text("Alpha'yı Başlat")
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
