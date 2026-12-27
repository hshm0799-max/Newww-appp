package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.DailyUsagePoint
import com.example.data.WaterCategory
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

@Composable
fun BannerArtwork(
    resId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(resId)
    } else {
        null
    }
    AsyncImage(
        model = resId,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = contentScale,
        modifier = modifier
    )
}

@Composable
fun LiquidWaterGauge(
    usedLiters: Int,
    goalLiters: Int,
    benchmarkLiters: Int,
    modifier: Modifier = Modifier
) {
    val rawRatio = if (goalLiters > 0) usedLiters.toFloat() / goalLiters.toFloat() else 0f
    val clampedFill by animateFloatAsState(
        targetValue = rawRatio.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 200f),
        label = "gauge_fill"
    )
    val overBudget = usedLiters > goalLiters
    val waveColorTop = if (overBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
    val waveColorBottom = if (overBudget) MaterialTheme.colorScheme.error.copy(alpha = 0.85f) else MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    val ringColor = if (overBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

    val infiniteTransition = rememberInfiniteTransition(label = "water_wave")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val pctDisplay = (rawRatio * 100f).toInt().coerceAtMost(999)

    Box(
        modifier = modifier.size(216.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val outerStroke = 10.dp.toPx()
            val inset = outerStroke / 2f + 2.dp.toPx()
            val diameter = size.minDimension - inset * 2f
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)

            // Outer background ring
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = Size(diameter, diameter),
                style = Stroke(width = outerStroke, cap = StrokeCap.Round)
            )
            // Outer progress arc
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = (rawRatio.coerceIn(0f, 1f) * 360f),
                useCenter = false,
                topLeft = topLeft,
                size = Size(diameter, diameter),
                style = Stroke(width = outerStroke, cap = StrokeCap.Round)
            )

            // Inner liquid vessel circle
            val vesselRadius = diameter / 2f - 12.dp.toPx()
            val center = Offset(size.width / 2f, size.height / 2f)
            val vesselPath = Path().apply {
                addOval(
                    androidx.compose.ui.geometry.Rect(
                        center.x - vesselRadius,
                        center.y - vesselRadius,
                        center.x + vesselRadius,
                        center.y + vesselRadius
                    )
                )
            }
            drawPath(path = vesselPath, color = trackColor.copy(alpha = 0.45f))

            clipPath(vesselPath) {
                val waterTopY = (center.y + vesselRadius) - (vesselRadius * 2f * clampedFill)
                val amplitude = if (clampedFill in 0.03f..0.97f) 7.dp.toPx() else 2.dp.toPx()

                // Secondary soft back wave
                val backPath = Path().apply {
                    moveTo(center.x - vesselRadius, center.y + vesselRadius)
                    var x = center.x - vesselRadius
                    while (x <= center.x + vesselRadius + 6f) {
                        val norm = (x - (center.x - vesselRadius)) / (vesselRadius * 2f)
                        val y = waterTopY + sin(norm * 2f * PI + phase + 1.4f).toFloat() * amplitude * 0.85f
                        lineTo(x, y)
                        x += 6f
                    }
                    lineTo(center.x + vesselRadius, center.y + vesselRadius)
                    close()
                }
                drawPath(path = backPath, color = waveColorTop.copy(alpha = 0.35f))

                // Primary front wave
                val frontPath = Path().apply {
                    moveTo(center.x - vesselRadius, center.y + vesselRadius)
                    var x = center.x - vesselRadius
                    while (x <= center.x + vesselRadius + 6f) {
                        val norm = (x - (center.x - vesselRadius)) / (vesselRadius * 2f)
                        val y = waterTopY + sin(norm * 2f * PI + phase).toFloat() * amplitude
                        lineTo(x, y)
                        x += 6f
                    }
                    lineTo(center.x + vesselRadius, center.y + vesselRadius)
                    close()
                }
                drawPath(
                    path = frontPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(waveColorTop.copy(alpha = 0.65f), waveColorBottom.copy(alpha = 0.85f)),
                        startY = waterTopY,
                        endY = center.y + vesselRadius
                    )
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$usedLiters L",
                style = MaterialTheme.typography.displaySmall,
                color = if (clampedFill > 0.52f) Color.White else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "of $goalLiters L goal ($pctDisplay%)",
                style = MaterialTheme.typography.labelMedium,
                color = if (clampedFill > 0.52f) Color.White.copy(alpha = 0.92f) else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (usedLiters <= benchmarkLiters) "Below 135 LPCD norm" else "Above 135 LPCD norm",
                style = MaterialTheme.typography.labelSmall,
                color = if (clampedFill > 0.52f) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun WeeklyTrendChart(
    points: List<DailyUsagePoint>,
    goalLiters: Int,
    modifier: Modifier = Modifier
) {
    val maxData = max(points.maxOfOrNull { it.liters } ?: 0, goalLiters)
    val scaleMax = (maxData * 1.18f).coerceAtLeast(100f)
    val barSafeColor = MaterialTheme.colorScheme.secondary
    val barNormalColor = MaterialTheme.colorScheme.primary
    val barOverColor = MaterialTheme.colorScheme.error
    val goalLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val emptyBarColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .padding(horizontal = 4.dp)
        ) {
            val slotWidth = size.width / points.size.coerceAtLeast(1)
            val barWidth = (slotWidth * 0.48f).coerceAtMost(28.dp.toPx())
            val goalY = size.height * (1f - (goalLiters / scaleMax).coerceIn(0f, 1f))

            // Dashed daily goal line
            drawLine(
                color = goalLineColor,
                start = Offset(0f, goalY),
                end = Offset(size.width, goalY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )

            points.forEachIndexed { idx, point ->
                val centerX = slotWidth * idx + slotWidth / 2f
                val ratio = (point.liters / scaleMax).coerceIn(0f, 1f)
                val barHeight = if (point.liters > 0) (size.height * ratio).coerceAtLeast(8.dp.toPx()) else 4.dp.toPx()
                val topY = size.height - barHeight
                val color = when {
                    point.liters == 0 -> emptyBarColor
                    point.liters > goalLiters -> barOverColor
                    point.liters <= (goalLiters * 0.85f).toInt() -> barSafeColor
                    else -> barNormalColor
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(centerX - barWidth / 2f, topY),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            points.forEach { point ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = point.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (point.label == "Today") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                    if (point.liters > 0) {
                        Text(
                            text = "${point.liters}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryUsageBar(
    category: WaterCategory,
    liters: Int,
    totalLiters: Int,
    modifier: Modifier = Modifier
) {
    val fraction = if (totalLiters > 0) (liters.toFloat() / totalLiters.toFloat()).coerceIn(0f, 1f) else 0f
    val pct = (fraction * 100f).toInt()
    val tint = when (category) {
        WaterCategory.BATHROOM -> MaterialTheme.colorScheme.primary
        WaterCategory.KITCHEN -> MaterialTheme.colorScheme.tertiary
        WaterCategory.LAUNDRY -> MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
        WaterCategory.GARDEN -> MaterialTheme.colorScheme.secondary
        WaterCategory.DRINKING -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
        WaterCategory.CLEANING -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.75f)
        WaterCategory.TANK_REFILL -> MaterialTheme.colorScheme.error
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(tint)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = category.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "$liters L  ($pct%)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { fraction },
            color = tint,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        )
    }
}
