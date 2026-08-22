package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.db.NetPulseEntity
import com.example.ui.theme.BorderGlass
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

@Composable
fun InteractiveChart(
    records: List<NetPulseEntity>,
    isPingChart: Boolean,
    primaryColor: Color,
    modifier: Modifier = Modifier
) {
    val animProgress = remember { Animatable(0f) }
    LaunchedEffect(records.size, isPingChart) {
        animProgress.snapTo(0f)
        animProgress.animateTo(1f, animationSpec = tween(700))
    }

    var selectedIndex by remember { mutableStateOf<Int?>(null) }

    val dataPoints = remember(records, isPingChart) {
        records.map { entity ->
            val value = if (isPingChart) entity.pingMs else entity.downloadMbps
            Pair(entity.timestamp, value)
        }
    }

    val unit = if (isPingChart) "ms" else "Mbps"
    val title = if (isPingChart) stringResource(R.string.chart_latency_trend) else stringResource(R.string.chart_speed_trend)

    val maxVal = remember(dataPoints) {
        val highest = dataPoints.maxOfOrNull { it.second } ?: 100.0
        if (highest <= 0) 10.0 else highest * 1.15
    }

    val minVal = remember(dataPoints) {
        val lowest = dataPoints.minOfOrNull { it.second } ?: 0.0
        (lowest * 0.85).coerceAtLeast(0.0)
    }

    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    val dateFormat = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()) }

    Box(
        modifier = modifier
            .testTag(if (isPingChart) "ping_interactive_chart" else "speed_interactive_chart")
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                    )
                )
            )
            .border(1.dp, BorderGlass.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (dataPoints.isNotEmpty()) {
                            stringResource(R.string.chart_samples_recorded, dataPoints.size)
                        } else {
                            stringResource(R.string.chart_waiting_data)
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (selectedIndex != null && selectedIndex!! in dataPoints.indices) {
                    val point = dataPoints[selectedIndex!!]
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(primaryColor.copy(alpha = 0.15f))
                            .border(1.dp, primaryColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${timeFormat.format(Date(point.first))}: ${point.second.toInt()} $unit",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = primaryColor
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (dataPoints.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.chart_waiting_data),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(dataPoints) {
                                detectTapGestures { offset ->
                                    if (dataPoints.isNotEmpty()) {
                                        val spacing = size.width / max(1, dataPoints.size - 1)
                                        val index = (offset.x / spacing).toInt().coerceIn(0, dataPoints.lastIndex)
                                        selectedIndex = index
                                    }
                                }
                            }
                            .pointerInput(dataPoints) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        if (dataPoints.isNotEmpty()) {
                                            val spacing = size.width / max(1, dataPoints.size - 1)
                                            val index = (offset.x / spacing).toInt().coerceIn(0, dataPoints.lastIndex)
                                            selectedIndex = index
                                        }
                                    },
                                    onDragEnd = { selectedIndex = null },
                                    onDragCancel = { selectedIndex = null },
                                    onDrag = { change, _ ->
                                        if (dataPoints.isNotEmpty()) {
                                            val spacing = size.width / max(1, dataPoints.size - 1)
                                            val index = (change.position.x / spacing).toInt().coerceIn(0, dataPoints.lastIndex)
                                            selectedIndex = index
                                        }
                                    }
                                )
                            }
                    ) {
                        val width = size.width
                        val height = size.height
                        val range = (maxVal - minVal).coerceAtLeast(1.0)
                        val pointsCount = dataPoints.size

                        // Draw background horizontal grid guides
                        val gridLines = 4
                        for (i in 0..gridLines) {
                            val y = height * (i.toFloat() / gridLines)
                            drawLine(
                                color = Color.White.copy(alpha = 0.08f),
                                start = Offset(0f, y),
                                end = Offset(width, y),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                            )
                        }

                        if (pointsCount == 1) {
                            // Single point
                            val ptY = height - ((dataPoints[0].second - minVal) / range * height).toFloat()
                            drawCircle(
                                color = primaryColor,
                                radius = 6.dp.toPx(),
                                center = Offset(width / 2f, ptY)
                            )
                            return@Canvas
                        }

                        val spacing = width / (pointsCount - 1).toFloat()
                        val computedPoints = dataPoints.mapIndexed { index, pair ->
                            val x = index * spacing
                            val normalizedY = ((pair.second - minVal) / range).toFloat().coerceIn(0f, 1f)
                            val y = height - (normalizedY * height * animProgress.value)
                            Offset(x, y)
                        }

                        // Path with cubic Bezier smoothing
                        val strokePath = Path().apply {
                            moveTo(computedPoints.first().x, computedPoints.first().y)
                            for (i in 0 until computedPoints.size - 1) {
                                val p0 = computedPoints[i]
                                val p1 = computedPoints[i + 1]
                                val controlX1 = p0.x + (p1.x - p0.x) / 2f
                                val controlY1 = p0.y
                                val controlX2 = p0.x + (p1.x - p0.x) / 2f
                                val controlY2 = p1.y
                                cubicTo(controlX1, controlY1, controlX2, controlY2, p1.x, p1.y)
                            }
                        }

                        // Area Gradient fill path
                        val fillPath = Path().apply {
                            addPath(strokePath)
                            lineTo(computedPoints.last().x, height)
                            lineTo(computedPoints.first().x, height)
                            close()
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    primaryColor.copy(alpha = 0.35f * animProgress.value),
                                    primaryColor.copy(alpha = 0.0f)
                                ),
                                startY = 0f,
                                endY = height
                            )
                        )

                        drawPath(
                            path = strokePath,
                            color = primaryColor,
                            style = Stroke(
                                width = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        // Highlight selected scrubber point
                        val sel = selectedIndex
                        if (sel != null && sel in computedPoints.indices) {
                            val activePt = computedPoints[sel]
                            // Vertical guide line
                            drawLine(
                                color = primaryColor.copy(alpha = 0.7f),
                                start = Offset(activePt.x, 0f),
                                end = Offset(activePt.x, height),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                            )

                            // Outer pulse ring
                            drawCircle(
                                color = primaryColor.copy(alpha = 0.25f),
                                radius = 10.dp.toPx(),
                                center = activePt
                            )
                            // Inner core
                            drawCircle(
                                color = Color.White,
                                radius = 4.5.dp.toPx(),
                                center = activePt
                            )
                            drawCircle(
                                color = primaryColor,
                                radius = 3.dp.toPx(),
                                center = activePt
                            )
                        }
                    }
                }

                // X-axis time labels
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val firstTime = dataPoints.firstOrNull()?.first ?: System.currentTimeMillis()
                    val lastTime = dataPoints.lastOrNull()?.first ?: System.currentTimeMillis()

                    Text(
                        text = timeFormat.format(Date(firstTime)),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Now (${timeFormat.format(Date(lastTime))})",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
