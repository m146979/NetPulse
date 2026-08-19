package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SignalCellular4Bar
import androidx.compose.material.icons.filled.SignalCellularOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ConnectionType
import com.example.model.QualityLevel
import com.example.ui.theme.CyanNeon

@Composable
fun PulseRadarIndicator(
    isConnected: Boolean,
    connectionType: ConnectionType,
    qualityLevel: QualityLevel,
    pingMs: Double,
    modifier: Modifier = Modifier
) {
    val themeColor = if (isConnected) qualityLevel.toComposeColor() else Color(0xFF78909C)

    val infiniteTransition = rememberInfiniteTransition(label = "pulse_radar")

    val wave1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave1"
    )

    val wave2 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, delayMillis = 800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave2"
    )

    val wave3 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, delayMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave3"
    )

    val centerGlow by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "centerGlow"
    )

    Box(
        modifier = modifier
            .testTag("pulse_radar_indicator")
            .size(190.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isConnected) {
            Canvas(modifier = Modifier.size(190.dp)) {
                val maxRadius = size.minDimension / 2f

                listOf(wave1, wave2, wave3).forEach { waveProgress ->
                    val radius = maxRadius * (0.35f + waveProgress * 0.65f)
                    val alpha = (1f - waveProgress).coerceIn(0f, 1f) * 0.45f
                    drawCircle(
                        color = themeColor.copy(alpha = alpha),
                        radius = radius,
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                }

                // Inner static dashed guide
                drawCircle(
                    color = themeColor.copy(alpha = 0.15f),
                    radius = maxRadius * 0.45f,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }

        // Center hub
        Box(
            modifier = Modifier
                .size(108.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            themeColor.copy(alpha = 0.28f * if (isConnected) centerGlow else 1f),
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val icon = when (connectionType) {
                    ConnectionType.WIFI -> if (isConnected) Icons.Default.Wifi else Icons.Default.WifiOff
                    ConnectionType.CELLULAR -> if (isConnected) Icons.Default.SignalCellular4Bar else Icons.Default.SignalCellularOff
                    ConnectionType.VPN -> Icons.Default.VpnKey
                    else -> if (isConnected) Icons.Default.Wifi else Icons.Default.WifiOff
                }

                Icon(
                    imageVector = icon,
                    contentDescription = connectionType.displayName,
                    tint = themeColor,
                    modifier = Modifier.size(28.dp)
                )

                Spacer(modifier = Modifier.height(4.dp))

                if (isConnected) {
                    Text(
                        text = "${pingMs.toInt()} ms",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    Text(
                        text = "OFFLINE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        ),
                        color = themeColor
                    )
                }
            }
        }
    }
}
