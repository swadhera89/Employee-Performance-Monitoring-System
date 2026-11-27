package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.PerformanceBand
import com.example.domain.PerformanceCalculator
import com.example.ui.theme.NiDangerRed
import com.example.ui.theme.NiPurpleAccent
import com.example.ui.theme.NiRedPrimary
import com.example.ui.theme.NiSuccessGreen
import com.example.ui.theme.NiTealAccent
import com.example.ui.theme.NiWarningOrange
import kotlin.math.atan2
import kotlin.math.hypot

data class ChartSegment(
    val key: String,
    val label: String,
    val value: Float,
    val color: Color
)

data class BarEntry(
    val key: String,
    val label: String,
    val value: Float,
    val secondaryValue: Float? = null,
    val color: Color = NiRedPrimary
)

data class TrendSeriesPoint(
    val label: String,
    val salesPct: Float,
    val productionPct: Float,
    val taskPct: Float
)

fun bandColor(band: PerformanceBand): Color = when (band) {
    PerformanceBand.ON_TRACK -> NiSuccessGreen
    PerformanceBand.ATTENTION -> NiWarningOrange
    PerformanceBand.CRITICAL -> NiDangerRed
}

@Composable
fun CircularProgressRing(
    percent: Double,
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp
) {
    val visualFraction = (percent / 100.0).toFloat().coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = visualFraction,
        animationSpec = tween(durationMillis = 650),
        label = "ring_anim"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 8.dp.toPx()
                val inset = strokeWidth / 2f
                val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
                drawArc(
                    color = color.copy(alpha = 0.15f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = animated * 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
            Text(
                text = PerformanceCalculator.formatPercent(percent),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StatusProgressBar(
    percent: Double,
    color: Color,
    modifier: Modifier = Modifier
) {
    val fraction = (percent / 100.0).toFloat().coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(550),
        label = "bar_anim"
    )
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(6.dp))
    ) {
        drawRoundRect(
            color = color.copy(alpha = 0.16f),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )
        if (animated > 0f) {
            drawRoundRect(
                color = color,
                size = Size(size.width * animated, size.height),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractivePieDonutChart(
    segments: List<ChartSegment>,
    isDonut: Boolean,
    centerTitle: String,
    centerSubtitle: String,
    selectedKey: String?,
    onSegmentClick: (ChartSegment) -> Unit,
    modifier: Modifier = Modifier
) {
    val nonZero = remember(segments) { segments.filter { it.value > 0f } }
    val total = remember(nonZero) { nonZero.sumOf { it.value.toDouble() }.toFloat().coerceAtLeast(1f) }

    Column(modifier = modifier.fillMaxWidth()) {
        if (nonZero.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "No chart records in selected filter",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(164.dp)
                        .pointerInput(nonZero) {
                            detectTapGestures { offset ->
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val dx = offset.x - cx
                                val dy = offset.y - cy
                                val radius = size.width.coerceAtMost(size.height) / 2f
                                val dist = hypot(dx, dy)
                                if (dist <= radius && (!isDonut || dist >= radius * 0.48f)) {
                                    var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                                    if (angle < 0f) angle += 360f
                                    var acc = 0f
                                    for (seg in nonZero) {
                                        val sweep = (seg.value / total) * 360f
                                        if (angle in acc..(acc + sweep)) {
                                            onSegmentClick(seg)
                                            break
                                        }
                                        acc += sweep
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val diameter = size.minDimension - 12.dp.toPx()
                        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                        val arcSize = Size(diameter, diameter)
                        var startAngle = -90f
                        nonZero.forEach { seg ->
                            val sweep = (seg.value / total) * 360f
                            val isSelected = seg.key == selectedKey
                            val strokeW = if (isDonut) {
                                if (isSelected) 30.dp.toPx() else 24.dp.toPx()
                            } else 0f

                            if (isDonut) {
                                drawArc(
                                    color = seg.color,
                                    startAngle = startAngle,
                                    sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                                )
                            } else {
                                val pad = if (isSelected) 0f else 6.dp.toPx()
                                drawArc(
                                    color = seg.color,
                                    startAngle = startAngle,
                                    sweepAngle = (sweep - 1.5f).coerceAtLeast(1f),
                                    useCenter = true,
                                    topLeft = Offset(topLeft.x + pad / 2f, topLeft.y + pad / 2f),
                                    size = Size(arcSize.width - pad, arcSize.height - pad)
                                )
                            }
                            startAngle += sweep
                        }
                    }
                    if (isDonut) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = centerTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = centerSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    nonZero.forEach { seg ->
                        val pct = (seg.value / total) * 100f
                        val isSel = seg.key == selectedKey
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSel) seg.color.copy(alpha = 0.14f) else Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSegmentClick(seg) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(seg.color, CircleShape)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = seg.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${seg.value.toInt()} (${pct.toInt()}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InteractiveBarChart(
    entries: List<BarEntry>,
    maxValue: Float = 100f,
    selectedKey: String?,
    onBarClick: (BarEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    if (entries.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(160.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "No department metrics available",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    val effectiveMax = remember(entries, maxValue) {
        maxOf(maxValue, entries.maxOfOrNull { maxOf(it.value, it.secondaryValue ?: 0f) } ?: 100f, 1f)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .pointerInput(entries) {
                    detectTapGestures { offset ->
                        val slotWidth = size.width / entries.size.toFloat()
                        val idx = (offset.x / slotWidth).toInt().coerceIn(0, entries.lastIndex)
                        onBarClick(entries[idx])
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val barSlot = size.width / entries.size.toFloat()
                val gridLines = 4
                for (g in 0..gridLines) {
                    val y = size.height - (size.height * (g / gridLines.toFloat()))
                    drawLine(
                        color = Color(0xFFE2E8F0),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                entries.forEachIndexed { idx, entry ->
                    val centerX = idx * barSlot + barSlot / 2f
                    val barW = (barSlot * 0.44f).coerceAtMost(32.dp.toPx())
                    val frac = (entry.value / effectiveMax).coerceIn(0f, 1f)
                    val barH = frac * (size.height - 16.dp.toPx())
                    val isSel = entry.key == selectedKey
                    val barColor = if (isSel) NiTealAccent else entry.color

                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(centerX - barW / 2f, size.height - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            entries.forEach { entry ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onBarClick(entry) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${entry.value.toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (entry.key == selectedKey) NiTealAccent else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = entry.label,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun InteractiveTrendLineChart(
    points: List<TrendSeriesPoint>,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) return
    var selectedIdx by remember(points) { mutableIntStateOf(points.lastIndex) }
    val selectedPoint = points.getOrNull(selectedIdx)

    Column(modifier = modifier.fillMaxWidth()) {
        if (selectedPoint != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedPoint.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Sales ${selectedPoint.salesPct.toInt()}%  •  Prod ${selectedPoint.productionPct.toInt()}%  •  Tasks ${selectedPoint.taskPct.toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.size > 1) {
                            val step = size.width / (points.size - 1).toFloat()
                            selectedIdx = (offset.x / step + 0.5f).toInt().coerceIn(0, points.lastIndex)
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val maxVal = maxOf(
                    100f,
                    points.maxOf { maxOf(it.salesPct, it.productionPct, it.taskPct) }
                )
                val padX = 14.dp.toPx()
                val usableW = (size.width - padX * 2).coerceAtLeast(1f)
                val usableH = (size.height - 20.dp.toPx()).coerceAtLeast(1f)

                for (i in 0..4) {
                    val y = size.height - 10.dp.toPx() - usableH * (i / 4f)
                    drawLine(
                        color = Color(0xFFE2E8F0),
                        start = Offset(padX, y),
                        end = Offset(size.width - padX, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                fun drawSeries(values: List<Float>, color: Color) {
                    if (values.size < 2) return
                    val path = Path()
                    val step = usableW / (values.size - 1).toFloat()
                    values.forEachIndexed { idx, v ->
                        val x = padX + idx * step
                        val y = size.height - 10.dp.toPx() - ((v / maxVal).coerceIn(0f, 1f) * usableH)
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path = path, color = color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                    values.forEachIndexed { idx, v ->
                        val x = padX + idx * step
                        val y = size.height - 10.dp.toPx() - ((v / maxVal).coerceIn(0f, 1f) * usableH)
                        drawCircle(
                            color = color,
                            radius = if (idx == selectedIdx) 5.5.dp.toPx() else 3.5.dp.toPx(),
                            center = Offset(x, y)
                        )
                    }
                }

                drawSeries(points.map { it.salesPct }, NiRedPrimary)
                drawSeries(points.map { it.productionPct }, NiPurpleAccent)
                drawSeries(points.map { it.taskPct }, NiWarningOrange)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEachIndexed { idx, pt ->
                Text(
                    text = pt.monthLabelShort(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (idx == selectedIdx) FontWeight.Bold else FontWeight.Normal,
                    color = if (idx == selectedIdx) NiRedPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { selectedIdx = idx }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LegendChip("Sales", NiRedPrimary)
            LegendChip("Production", NiPurpleAccent)
            LegendChip("Tasks", NiWarningOrange)
        }
    }
}

private fun TrendSeriesPoint.monthLabelShort(): String = label.substringBefore(" ")

@Composable
private fun LegendChip(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .background(color, CircleShape)
        )
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}
