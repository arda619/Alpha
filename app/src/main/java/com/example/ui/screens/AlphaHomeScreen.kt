package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ChatMessageEntity
import com.example.data.preferences.AlphaSettings
import com.example.data.preferences.ThemeMode
import com.example.device.WeatherInfo
import com.example.ui.components.AlphaHudOrb
import com.example.ui.components.AlphaWeatherCompactPill
import com.example.ui.components.BlueMicButton
import com.example.ui.components.HudTranscriptMessage
import com.example.ui.components.ScreenShareActiveBanner
import com.example.ui.components.alphaHudBackground
import com.example.ui.theme.AlphaBlueBright
import com.example.ui.theme.AlphaBlueGlow
import com.example.ui.theme.AlphaCyan
import com.example.ui.theme.AlphaCyanSoft
import com.example.ui.theme.AlphaSuccess

private data class QuickPromptItem(
    val label: String,
    val command: String,
    val icon: ImageVector
)

private val QUICK_PROMPTS = listOf(
    QuickPromptItem("Spotify Aç", "Spotify'dan Ahmet Kaya parçası aç", Icons.Rounded.MusicNote),
    QuickPromptItem("Hava Durumu", "Bulunduğum yerin hava durumu nasıl?", Icons.Rounded.WbSunny),
    QuickPromptItem("Rehberden Ara", "Rehberden birini aramak istiyorum", Icons.Rounded.Phone),
    QuickPromptItem("Play Store", "Play Store'dan WhatsApp indir", Icons.Rounded.Shop)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlphaHomeScreen(
    settings: AlphaSettings,
    messages: List<ChatMessageEntity>,
    isProcessing: Boolean,
    isListening: Boolean,
    isSpeaking: Boolean,
    partialTranscript: String,
    rmsDb: Float,
    weather: WeatherInfo?,
    statusBanner: String?,
    isScreenSharing: Boolean,
    latestScreenFrame: Bitmap?,
    onToggleMic: () -> Unit,
    onSendText: (String) -> Unit,
    onPickPhoto: (String) -> Unit,
    onSpeakMessage: (String) -> Unit,
    onRefreshWeather: () -> Unit,
    onAskWeather: () -> Unit,
    onToggleScreenShare: () -> Unit,
    onAnalyzeScreen: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleVoice: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    var showQuickMenu by rememberSaveable { mutableStateOf(false) }
    var showInfoDialog by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val isDark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text("Alpha Sesli Asistan") },
            text = {
                Text(
                    "Aktif API: ${settings.provider.displayName} (${settings.effectiveModel})\n\n" +
                        "• Mavi mikrofon tuşu ile Türkçe sesli konuşun\n" +
                        "• Spotify'dan şarkı açın, rehberden kişi arayın\n" +
                        "• Güncel konumunuzun hava durumunu öğrenin\n" +
                        "• Play Store'dan uygulama indirin\n" +
                        "• Ekran paylaşımı veya fotoğraf ile görsel analiz yapın\n" +
                        "• Ayarlar'dan arka plan sesli modunu açabilirsiniz"
                )
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) {
                    Text("Tamam")
                }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        modifier = modifier
            .fillMaxSize()
            .alphaHudBackground(isDark)
    ) { padding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
        ) {
            // Minimalist Futuristic Top Bar matching reference ("A L P H A v   (i) ● ⚙")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showQuickMenu = true }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("alpha_brand_menu")
                    ) {
                        Text(
                            text = "A L P H A",
                            style = MaterialTheme.typography.titleLarge.copy(
                                letterSpacing = 4.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Hızlı menü",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showQuickMenu,
                        onDismissRequest = { showQuickMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Hava Durumunu Sor") },
                            leadingIcon = { Icon(Icons.Rounded.WbSunny, null) },
                            onClick = {
                                showQuickMenu = false
                                onAskWeather()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isScreenSharing) "Ekran Paylaşımını Durdur" else "Ekran Paylaş") },
                            leadingIcon = {
                                Icon(
                                    if (isScreenSharing) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare,
                                    null
                                )
                            },
                            onClick = {
                                showQuickMenu = false
                                onToggleScreenShare()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (settings.voiceEnabled) "Sesi Kapat" else "Sesi Aç") },
                            leadingIcon = {
                                Icon(
                                    if (settings.voiceEnabled) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    null
                                )
                            },
                            onClick = {
                                showQuickMenu = false
                                onToggleVoice()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isDark) "Açık Temaya Geç" else "Karanlık Temaya Geç") },
                            leadingIcon = { Icon(if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, null) },
                            onClick = {
                                showQuickMenu = false
                                onToggleTheme()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("API & İzin Ayarları") },
                            leadingIcon = { Icon(Icons.Rounded.Settings, null) },
                            onClick = {
                                showQuickMenu = false
                                onOpenSettings()
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                IconButton(
                    onClick = { showInfoDialog = true },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("top_info_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "Alpha hakkında bilgi",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Live Green Connection Status Dot
                Box(
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(if (settings.isApiConfigured) AlphaSuccess else MaterialTheme.colorScheme.error)
                )

                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("top_theme_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (isDark) "Açık tema" else "Karanlık tema",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("top_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Ayarlar ve API değiştir",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Optional Weather / Screen Share Status Strip
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = 660.dp)
                    .padding(horizontal = 16.dp)
            ) {
                if (weather != null) {
                    AlphaWeatherCompactPill(
                        weather = weather,
                        onRefresh = onRefreshWeather,
                        onAskWeather = onAskWeather
                    )
                }

                AnimatedVisibility(visible = isScreenSharing) {
                    Column {
                        Spacer(modifier = Modifier.height(6.dp))
                        ScreenShareActiveBanner(
                            latestFrame = latestScreenFrame,
                            onAnalyzeScreen = onAnalyzeScreen,
                            onStopScreenShare = onToggleScreenShare
                        )
                    }
                }
            }

            // Centerpiece Futuristic HUD Orb
            AlphaHudOrb(
                isListening = isListening,
                isSpeaking = isSpeaking,
                isProcessing = isProcessing,
                rmsDb = rmsDb,
                isDark = isDark,
                onClick = onToggleMic,
                modifier = Modifier.padding(top = 6.dp)
            )

            // Spaced Uppercase Status Label ("D İ N L İ Y O R" / "H A Z I R" / etc.)
            Text(
                text = when {
                    isListening -> "D İ N L İ Y O R"
                    isProcessing -> "D Ü Ş Ü N Ü Y O R"
                    isSpeaking -> "K O N U Ş U Y O R"
                    else -> "H A Z I R"
                },
                style = MaterialTheme.typography.labelLarge.copy(
                    letterSpacing = 4.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (isDark) AlphaCyanSoft else AlphaBlueBright,
                modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)
            )

            if (!statusBanner.isNullOrBlank()) {
                Text(
                    text = statusBanner,
                    style = MaterialTheme.typography.labelSmall,
                    color = AlphaCyanSoft,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp)
                )
            }

            // Fading Centered Transcript Feed matching reference screenshot
            Box(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 660.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                if (messages.isEmpty() && partialTranscript.isBlank()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Text(
                            text = "ALPHA hazır efendim, emrinizdeyim.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QUICK_PROMPTS.forEach { item ->
                                AssistChip(
                                    onClick = { onSendText(item.command) },
                                    label = { Text(item.label) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null,
                                            tint = AlphaCyanSoft,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("quick_chip_${item.label}")
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom),
                        contentPadding = PaddingValues(top = 28.dp, bottom = 10.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        0.20f to Color.Black,
                                        1.0f to Color.Black
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            HudTranscriptMessage(
                                message = msg,
                                onSpeakClick = onSpeakMessage
                            )
                        }
                        if (partialTranscript.isNotBlank()) {
                            item {
                                Text(
                                    text = partialTranscript,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AlphaCyanSoft,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Action Bar matching reference: [ (Gallery) YAZ... (Send) ]  (ScreenShare)  (Blue Mic)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .widthIn(max = 660.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                // Pill Text Input ("YAZ...") with Photo Picker icon
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.72f else 0.92f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        IconButton(
                            onClick = {
                                val prompt = inputText.trim()
                                inputText = ""
                                onPickPhoto(prompt)
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("gallery_pick_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = "Fotoğraf seç ve Alpha'ya sor",
                                tint = AlphaCyanSoft,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                        ) {
                            if (inputText.isEmpty()) {
                                Text(
                                    text = "YAZ...",
                                    style = MaterialTheme.typography.bodyMedium.copy(letterSpacing = 1.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            BasicTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(AlphaCyanSoft),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        if (inputText.isNotBlank() && !isProcessing) {
                                            onSendText(inputText)
                                            inputText = ""
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chat_text_input")
                            )
                        }

                        if (inputText.isNotBlank()) {
                            IconButton(
                                enabled = !isProcessing,
                                onClick = {
                                    onSendText(inputText)
                                    inputText = ""
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("send_text_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Gönder",
                                    tint = AlphaBlueBright,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Circular Screen Share Button (right next to input pill)
                Surface(
                    onClick = onToggleScreenShare,
                    shape = CircleShape,
                    color = if (isScreenSharing) {
                        AlphaCyan.copy(alpha = 0.22f)
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.72f else 0.92f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isScreenSharing) AlphaCyanSoft else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .size(52.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("bottom_screen_share_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isScreenSharing) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare,
                            contentDescription = if (isScreenSharing) "Ekran paylaşımını durdur" else "Ekran paylaş",
                            tint = if (isScreenSharing) AlphaCyanSoft else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Signature Blue Mic Button on the right
                BlueMicButton(
                    isListening = isListening,
                    isSpeaking = isSpeaking,
                    isProcessing = isProcessing,
                    rmsDb = rmsDb,
                    onClick = onToggleMic
                )
            }
        }
    }
}
