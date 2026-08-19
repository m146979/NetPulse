package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.preferences.AppSettingsData
import com.example.tools.SpeedTestPhase
import com.example.tools.SpeedTestState
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.CardGlass
import com.example.ui.theme.CyanBright
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.GreenExcellent
import com.example.ui.theme.OrangeFair
import com.example.util.NumberFormatterHelper
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SpeedometerGauge(
    state: SpeedTestState,
    onStartTest: () -> Unit,
    modifier: Modifier = Modifier,
    settings: AppSettingsData? = null
) {
    val isRunning = state.phase != SpeedTestPhase.IDLE && state.phase != SpeedTestPhase.COMPLETED && state.phase != SpeedTestPhase.ERROR
    val usePersianDigits = settings?.usePersianDigits ?: false

    // Animated gauge speed angle
    val currentSpeed = state.currentInstantMbps
    val targetRatio: Float = when {
        currentSpeed <= 0.0 -> 0f
        currentSpeed <= 10.0 -> (currentSpeed / 10.0 * 0.2).toFloat()
        currentSpeed <= 100.0 -> (0.2 + (currentSpeed - 10.0) / 90.0 * 0.4).toFloat()
        else -> (0.6 + ((currentSpeed - 100.0) / 400.0).coerceAtMost(1.0) * 0.4).toFloat().coerceAtMost(1f)
    }

    val animatedRatio by animateFloatAsState(
        targetValue = targetRatio,
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "GaugeNeedleAnimation"
    )

    val phaseLabel = when (state.phase) {
        SpeedTestPhase.IDLE -> stringResource(R.string.speedtest_phase_idle)
        SpeedTestPhase.PING -> stringResource(R.string.speedtest_phase_ping)
        SpeedTestPhase.JITTER -> stringResource(R.string.speedtest_phase_jitter)
        SpeedTestPhase.DOWNLOAD -> stringResource(R.string.speedtest_phase_download)
        SpeedTestPhase.UPLOAD -> stringResource(R.string.speedtest_phase_upload)
        SpeedTestPhase.COMPLETED -> stringResource(R.string.speedtest_phase_completed)
        SpeedTestPhase.ERROR -> stringResource(R.string.speedtest_phase_error)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(CardGlass)
            .border(1.dp, BorderGlass, RoundedCornerShape(24.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = phaseLabel,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                color = when (state.phase) {
                    SpeedTestPhase.COMPLETED -> GreenExcellent
                    SpeedTestPhase.ERROR -> MaterialTheme.colorScheme.error
                    SpeedTestPhase.DOWNLOAD, SpeedTestPhase.UPLOAD -> CyanNeon
                    else -> MaterialTheme.colorScheme.onSurface
                }
            ),
            modifier = Modifier.testTag("speed_test_phase_label")
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Speedometer Arc & Needle Canvas
        Box(
            modifier = Modifier.size(260.dp, 170.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(170.dp)) {
                val center = Offset(size.width / 2f, size.height - 10f)
                val radius = size.width * 0.42f
                val strokeWidth = 14.dp.toPx()

                // Background Track Arc (from 150 deg to 390 deg -> 240 deg sweep)
                drawArc(
                    color = Color(0xFF334155),
                    startAngle = 150f,
                    sweepAngle = 240f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Active Gradient Arc
                val activeSweep = (240f * animatedRatio).coerceIn(0f, 240f)
                if (activeSweep > 1f) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to CyanNeon,
                            0.5f to CyanBright,
                            0.8f to GreenExcellent,
                            1.0f to OrangeFair,
                            center = center
                        ),
                        startAngle = 150f,
                        sweepAngle = activeSweep,
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2, radius * 2),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }

                // Needle Line
                val needleAngleDeg = 150f + activeSweep
                val needleRad = Math.toRadians(needleAngleDeg.toDouble())
                val needleLen = radius * 0.85f
                val needleEnd = Offset(
                    (center.x + needleLen * cos(needleRad)).toFloat(),
                    (center.y + needleLen * sin(needleRad)).toFloat()
                )

                drawLine(
                    color = Color.White,
                    start = center,
                    end = needleEnd,
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Center Needle Hub
                drawCircle(
                    color = CyanNeon,
                    radius = 8.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = Color(0xFF0F172A),
                    radius = 4.dp.toPx(),
                    center = center
                )
            }

            // Digital readout in the center
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(bottom = 20.dp)
            ) {
                val numericSpeed = if (isRunning) {
                    currentSpeed
                } else if (state.phase == SpeedTestPhase.COMPLETED) {
                    state.downloadMbps
                } else {
                    0.0
                }
                val displaySpeed = NumberFormatterHelper.formatNumber(numericSpeed, usePersianDigits)

                Text(
                    text = displaySpeed,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.Black,
                        fontSize = 42.sp,
                        color = Color.White
                    ),
                    modifier = Modifier.testTag("speedometer_digital_value")
                )
                Text(
                    text = "Mbps",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = CyanBright
                    )
                )
            }
        }

        // Test Progress Bar
        if (isRunning) {
            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = CyanNeon,
                trackColor = Color(0xFF334155)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Results Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            val downVal = if (state.downloadMbps > 0) "${NumberFormatterHelper.formatNumber(state.downloadMbps, usePersianDigits)} Mbps" else "--"
            val upVal = if (state.uploadMbps > 0) "${NumberFormatterHelper.formatNumber(state.uploadMbps, usePersianDigits)} Mbps" else "--"
            val pingVal = if (state.pingMs > 0) "${NumberFormatterHelper.formatNumber(state.pingMs.toInt(), usePersianDigits)} ms" else "--"
            val jitterVal = if (state.jitterMs > 0) "${NumberFormatterHelper.formatNumber(state.jitterMs.toInt(), usePersianDigits)} ms" else "--"

            ResultPill(
                label = stringResource(R.string.metric_download_title),
                value = downVal,
                color = CyanNeon
            )
            ResultPill(
                label = stringResource(R.string.metric_upload_title),
                value = upVal,
                color = GreenExcellent
            )
            ResultPill(
                label = stringResource(R.string.metric_latency_title),
                value = pingVal,
                color = OrangeFair
            )
            ResultPill(
                label = stringResource(R.string.metric_jitter_title),
                value = jitterVal,
                color = Color(0xFFA855F7)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Start / Retest Button
        Button(
            onClick = onStartTest,
            enabled = !isRunning,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("start_speed_test_button"),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = CyanNeon,
                contentColor = Color.Black,
                disabledContainerColor = Color(0xFF334155),
                disabledContentColor = Color(0xFF94A3B8)
            )
        ) {
            if (isRunning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Color.Black,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.speedtest_testing_bandwidth), fontWeight = FontWeight.Bold)
            } else {
                Text(
                    text = if (state.phase == SpeedTestPhase.COMPLETED) {
                        stringResource(R.string.speedtest_retest_button)
                    } else {
                        stringResource(R.string.speedtest_start_button)
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }
}

@Composable
private fun ResultPill(
    label: String,
    value: String,
    color: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1E293B))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                color = Color(0xFF94A3B8)
            )
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = color
            )
        )
    }
}
