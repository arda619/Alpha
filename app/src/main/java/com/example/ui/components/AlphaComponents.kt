package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ChatMessageEntity
import com.example.device.WeatherInfo
import com.example.ui.theme.AlphaBlue
import com.example.ui.theme.AlphaBlueBright
import com.example.ui.theme.AlphaBlueGlow
import com.example.ui.theme.AlphaCyan
import com.example.ui.theme.AlphaCyanSoft
import com.example.ui.theme.AlphaSuccess
import com.example.ui.theme.AlphaWarning
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun Modifier.alphaHudBackground(isDark: Boolean): Modifier = this.drawBehind {
    val bgTop = if (isDark) Color(0xFF04090D) else Color(0xFFF2F7FC)
    val bgBottom = if (isDark) Color(0xFF071319) else Color(0xFFE6EFF9)
    val glowColor = if (isDark) Color(0xFF0C3B4E).copy(alpha = 0.45f) else AlphaBlueGlow.copy(alpha = 0.16f)
    val gridColor = if (isDark) Color(0xFF143542).copy(alpha = 0.24f) else Color(0xFF94A3B8).copy(alpha = 0.16f)

    drawRect(brush = Brush.verticalGradient(listOf(bgTop, bgBottom)))

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glowColor, Color.Transparent),
            center = Offset(size.width * 0.5f, size.height * 0.27f),
            radius = size.width * 0.72f
        ),
        center = Offset(size.width * 0.5f, size.height * 0.27f),
        radius = size.width * 0.72f
    )

    val step = 34.dp.toPx()
    var x = 0f
    while (x <= size.width) {
        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.8f)
        x += step
    }
    var y = 0f
    while (y <= size.height) {
        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.8f)
        y += step
    }
}

@Composable
fun AlphaHudOrb(
    isListening: Boolean,
    isSpeaking: Boolean,
    isProcessing: Boolean,
    rmsDb: Float,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "hudOrb")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening || isSpeaking) 2200 else 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    val arcRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 11000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "arcRotation"
    )
    val corePulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "corePulse"
    )

    val liveEnergy by animateFloatAsState(
        targetValue = when {
            isListening -> 0.55f + (rmsDb / 14f).coerceIn(0f, 0.85f)
            isSpeaking -> 0.65f
            isProcessing -> 0.45f
            else -> 0.18f
        },
        animationSpec = tween(140),
        label = "liveEnergy"
    )

    val primaryRingColor = if (isDark) AlphaCyanSoft else AlphaBlue
    val secondaryRingColor = if (isDark) Color(0xFF38BDF8) else AlphaBlueBright
    val amberAccentColor = Color(0xFFF59E0B)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(210.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("hud_orb_button")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f

            // Ambient radial aura behind core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryRingColor.copy(alpha = if (isDark) 0.42f else 0.28f),
                        secondaryRingColor.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR * 0.62f * corePulse
                ),
                center = center,
                radius = maxR * 0.62f * corePulse
            )

            // Glowing white-cyan center dot
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White,
                        primaryRingColor.copy(alpha = 0.9f),
                        primaryRingColor.copy(alpha = 0.0f)
                    ),
                    center = center,
                    radius = maxR * 0.20f * corePulse
                ),
                center = center,
                radius = maxR * 0.20f * corePulse
            )
            drawCircle(
                color = Color.White,
                radius = maxR * 0.072f * corePulse,
                center = center
            )

            // 3 concentric organic wavy rings
            val ringRadii = listOf(maxR * 0.46f, maxR * 0.61f, maxR * 0.74f)
            val ringAlphas = listOf(0.85f, 0.56f, 0.34f)
            ringRadii.forEachIndexed { idx, baseR ->
                val path = Path()
                val steps = 120
                val freq1 = (4 + idx)
                val freq2 = (7 - idx)
                val amp = maxR * (0.018f + 0.036f * liveEnergy) * (1f + idx * 0.18f)
                val localPhase = phase * (if (idx % 2 == 0) 1f else -1.2f) + idx * 1.1f

                for (i in 0..steps) {
                    val theta = (i.toFloat() / steps) * (2f * PI).toFloat()
                    val offset = (sin(freq1 * theta + localPhase) * 0.65f +
                        cos(freq2 * theta - localPhase * 0.8f) * 0.35f) * amp
                    val r = baseR + offset
                    val px = center.x + r * cos(theta)
                    val py = center.y + r * sin(theta)
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(
                    path = path,
                    color = primaryRingColor.copy(alpha = ringAlphas[idx]),
                    style = Stroke(width = (2.1f - idx * 0.35f).dp.toPx())
                )
            }

            // Outer precision tick-mark telemetry circle
            val tickCount = 72
            val tickInner = maxR * 0.84f
            val tickOuterShort = maxR * 0.875f
            val tickOuterLong = maxR * 0.90f
            for (i in 0 until tickCount) {
                val angle = Math.toRadians((i * (360.0 / tickCount)))
                val isMajor = i % 6 == 0
                val outer = if (isMajor) tickOuterLong else tickOuterShort
                val start = Offset(
                    center.x + (tickInner * cos(angle)).toFloat(),
                    center.y + (tickInner * sin(angle)).toFloat()
                )
                val end = Offset(
                    center.x + (outer * cos(angle)).toFloat(),
                    center.y + (outer * sin(angle)).toFloat()
                )
                drawLine(
                    color = primaryRingColor.copy(alpha = if (isMajor) 0.55f else 0.25f),
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 1.6.dp.toPx() else 1.dp.toPx()
                )
            }

            // Outer bright cyan sweeping arc (top-right)
            val arcRadius = maxR * 0.93f
            val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
            drawArc(
                color = primaryRingColor.copy(alpha = 0.92f),
                startAngle = -55f + (if (isProcessing || isListening) arcRotation else 0f),
                sweepAngle = 115f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
            )

            // Bottom warm amber/orange telemetry arc (matching reference HUD)
            drawArc(
                color = amberAccentColor.copy(alpha = 0.88f),
                startAngle = 68f - (if (isProcessing) arcRotation * 0.6f else 0f),
                sweepAngle = 62f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
fun BlueMicButton(
    isListening: Boolean,
    isSpeaking: Boolean,
    isProcessing: Boolean,
    rmsDb: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "micPulse")
    val basePulse by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val rmsScale by animateFloatAsState(
        targetValue = if (isListening) 1f + (rmsDb / 24f).coerceIn(0f, 0.35f) else 1f,
        animationSpec = tween(120),
        label = "rmsScale"
    )

    val buttonColor by animateColorAsState(
        targetValue = when {
            isListening -> AlphaBlueBright
            isSpeaking -> AlphaBlue
            else -> AlphaBlue
        },
        label = "micColor"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
        if (isListening || isSpeaking) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .scale(if (isListening) rmsScale * basePulse else basePulse)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                AlphaBlueGlow.copy(alpha = 0.50f),
                                AlphaCyan.copy(alpha = 0.16f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = buttonColor,
            shadowElevation = if (isListening) 12.dp else 6.dp,
            border = BorderStroke(
                width = 1.6.dp,
                color = if (isListening) AlphaCyanSoft else AlphaBlueGlow.copy(alpha = 0.75f)
            ),
            modifier = Modifier
                .size(54.dp)
                .minimumInteractiveComponentSize()
                .testTag("blue_mic_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = when {
                        isSpeaking -> Icons.Rounded.Stop
                        isListening -> Icons.Rounded.GraphicEq
                        else -> Icons.Rounded.Mic
                    },
                    contentDescription = when {
                        isSpeaking -> "Konuşmayı durdur"
                        isListening -> "Dinleniyor, durdurmak için dokunun"
                        isProcessing -> "Alpha düşünüyor"
                        else -> "Alpha ile sesli konuş"
                    },
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
fun HudTranscriptMessage(
    message: ChatMessageEntity,
    onSpeakClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isUser = message.role == "USER"
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = !isUser) { onSpeakClick(message.content) }
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        if (!isUser && !message.actionBadge.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = AlphaCyan.copy(alpha = 0.16f),
                border = BorderStroke(0.8.dp, AlphaCyan.copy(alpha = 0.4f)),
                modifier = Modifier.padding(bottom = 4.dp)
            ) {
                Text(
                    text = message.actionBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = AlphaCyanSoft,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = message.content,
                style = if (isUser) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                color = when {
                    message.isError -> MaterialTheme.colorScheme.error
                    isUser -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                    else -> MaterialTheme.colorScheme.onBackground
                },
                fontWeight = if (isUser) FontWeight.Normal else FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (!isUser) {
                IconButton(
                    onClick = { onSpeakClick(message.content) },
                    modifier = Modifier
                        .size(28.dp)
                        .padding(start = 4.dp)
                        .testTag("speak_message_button_${message.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Sesli dinle",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AlphaWeatherCompactPill(
    weather: WeatherInfo,
    onRefresh: () -> Unit,
    onAskWeather: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
            .clickable(onClick = onAskWeather)
            .testTag("weather_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
        ) {
            Icon(
                imageVector = weatherIconFor(weather.wmoCode, weather.isDay),
                contentDescription = weather.conditionText,
                tint = AlphaCyanSoft,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "${weather.locationName} • ${weather.temperatureC}°C • ${weather.conditionText}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.WaterDrop,
                contentDescription = null,
                tint = AlphaBlueGlow,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "%${weather.humidityPercent}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.Air,
                contentDescription = null,
                tint = AlphaBlueGlow,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "${weather.windKmh}km/s",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IconButton(
                onClick = onRefresh,
                modifier = Modifier
                    .size(32.dp)
                    .testTag("refresh_weather_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Hava durumunu yenile",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun ScreenShareActiveBanner(
    latestFrame: Bitmap?,
    onAnalyzeScreen: () -> Unit,
    onStopScreenShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = AlphaCyan.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, AlphaCyan.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("screen_share_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(10.dp)
        ) {
            if (latestFrame != null) {
                Image(
                    bitmap = latestFrame.asImageBitmap(),
                    contentDescription = "Paylaşılan ekran önizlemesi",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 38.dp, height = 54.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AlphaCyan.copy(alpha = 0.2f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ScreenShare,
                            contentDescription = "Ekran paylaşımı aktif",
                            tint = AlphaCyanSoft
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(AlphaSuccess)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Ekran Paylaşımı Açık",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                FilledTonalButton(
                    onClick = onAnalyzeScreen,
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("analyze_screen_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Ekranı Analiz Et", style = MaterialTheme.typography.labelSmall)
                }
            }
            IconButton(
                onClick = onStopScreenShare,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("stop_screen_share_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.StopScreenShare,
                    contentDescription = "Ekran paylaşımını durdur",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private fun weatherIconFor(wmoCode: Int, isDay: Boolean) = when (wmoCode) {
    0, 1 -> if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
    2, 3, 45, 48 -> Icons.Rounded.Cloud
    in 95..99 -> Icons.Rounded.Thunderstorm
    else -> Icons.Rounded.WaterDrop
}
