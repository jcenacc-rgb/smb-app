package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomFieldTypes
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.ui.i18n.LocalLiteMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SemanticIronGold
import com.example.ui.theme.SemanticPassGreen
import com.example.ui.theme.SemanticWarningAmber

data class RadarAxisMetric(
    val label: String,
    val percentage: Int
)

data class PieTierSlice(
    val label: String,
    val count: Int,
    val color: Color
)

data class ClassBarMetric(
    val shortClassLabel: String,
    val attendancePct: Int,
    val examAvgPct: Int
)

data class HorizontalBarMetric(
    val label: String,
    val percentage: Int,
    val subtitle: String = ""
)

data class TermProgressMetric(
    val termLabel: String,
    val percentage: Int,
    val hasScore: Boolean,
    val passed: Boolean = true
)

data class SubjectComparisonMetric(
    val subjectName: String,
    val studentPct: Int,
    val classAvgPct: Int
)

data class ContSumBarMetric(
    val label: String,
    val continuousPct: Int?,
    val summativePct: Int?,
    val totalPct: Int,
    val hasAbsentOrFail: Boolean = false
)

data class TalentBarMetric(
    val label: String,
    val skilledCount: Int,
    val interestedCount: Int
)

@Composable
fun scoreTierColor(pct: Int, failed: Boolean = false): Color = when {
    failed || pct in 1..32 -> MaterialTheme.colorScheme.error
    pct >= 80 -> SemanticPassGreen
    pct >= 60 -> SemanticIronGold
    pct >= 33 -> SemanticWarningAmber
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

/**
 * Replaces the legacy pentagon chart with an immediately scannable 5-Metric Coaching Scorecard.
 * Keeps `FiveAngleRadarChart` symbol for seamless drop-in compatibility across screens.
 */
@Composable
fun FiveAngleRadarChart(
    axes: List<RadarAxisMetric>,
    modifier: Modifier = Modifier
) {
    CoachingScorecardBars(axes = axes, modifier = modifier)
}

@Composable
fun CoachingScorecardBars(
    axes: List<RadarAxisMetric>,
    modifier: Modifier = Modifier
) {
    val safeAxes = axes.ifEmpty { List(5) { RadarAxisMetric("Metric ${it + 1}", 0) } }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val isLiteMode = LocalLiteMode.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        safeAxes.forEach { axis ->
            val pct = axis.percentage.coerceIn(0, 100)
            val fillColor = when {
                pct >= 80 -> SemanticPassGreen
                pct >= 60 -> SemanticIronGold
                pct >= 40 -> SemanticWarningAmber
                pct > 0 -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.outline
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = axis.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = fillColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "$pct%",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium,
                            color = fillColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                if (isLiteMode) {
                    LinearProgressIndicator(
                        progress = { pct / 100f },
                        color = fillColor,
                        trackColor = trackColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                } else {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                    ) {
                        if (size.width <= 2f || size.height <= 2f) return@Canvas
                        val corner = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                        drawRoundRect(
                            color = trackColor,
                            size = size,
                            cornerRadius = corner
                        )
                        if (pct > 0) {
                            val fillW = (size.width * (pct / 100f)).coerceAtLeast(1f)
                            drawRoundRect(
                                color = fillColor,
                                size = Size(fillW, size.height),
                                cornerRadius = corner
                            )
                        }
                        // Subtle 33% pass benchmark tick
                        val passX = size.width * 0.33f
                        drawLine(
                            color = Color.White.copy(alpha = 0.6f),
                            start = Offset(passX, 0f),
                            end = Offset(passX, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PerformancePieChart(
    slices: List<PieTierSlice>,
    centerValue: String,
    centerLabel: String,
    modifier: Modifier = Modifier
) {
    val totalRaw = slices.sumOf { it.count }
    val total = totalRaw.coerceAtLeast(1)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val isLiteMode = LocalLiteMode.current

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (isLiteMode) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.size(width = 88.dp, height = 80.dp)
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = centerValue,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = centerLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier.size(144.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(136.dp)) {
                    val strokeWidth = 24.dp.toPx()
                    if (size.width <= strokeWidth + 2f || size.height <= strokeWidth + 2f) return@Canvas
                    val arcSize = Size(
                        (size.width - strokeWidth).coerceAtLeast(2f),
                        (size.height - strokeWidth).coerceAtLeast(2f)
                    )
                    val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

                    if (totalRaw == 0) {
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth)
                        )
                    } else {
                        val nonZero = slices.filter { it.count > 0 }
                        val gapDeg = if (nonZero.size > 1) 2.5f else 0f
                        var startAngle = -90f
                        nonZero.forEach { slice ->
                            val rawSweep = (slice.count.toFloat() / total.toFloat()) * 360f
                            val drawSweep = (rawSweep - gapDeg).coerceAtLeast(1.5f)
                            drawArc(
                                color = slice.color,
                                startAngle = startAngle,
                                sweepAngle = drawSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                            )
                            startAngle += rawSweep
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = centerValue,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = centerLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            slices.forEach { slice ->
                val pct = if (totalRaw > 0) (slice.count * 100) / total else 0
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(slice.color, CircleShape)
                    )
                    Text(
                        text = slice.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${slice.count} ($pct%)",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun ExamTermProgressChart(
    points: List<TermProgressMetric>,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val goldColor = MaterialTheme.colorScheme.secondary
    val failColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (points.all { !it.hasScore }) {
            Text(
                text = "Enter marks in Term 1, Term 2, or Term 3 to see exam form trend.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return
        }

        if (!LocalLiteMode.current) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp)
            ) {
                if (size.width <= 4f || size.height <= 4f) return@Canvas
                val count = points.size.coerceAtLeast(1)
                val groupW = size.width / count
                val topPad = 14.dp.toPx()
                val bottomPad = 10.dp.toPx()
                val chartH = (size.height - topPad - bottomPad).coerceAtLeast(4f)

                // Reference lines (25, 50, 75, 100)
                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                    val y = topPad + chartH * (1f - frac)
                    drawLine(
                        color = gridColor.copy(alpha = 0.45f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // 33% Bangladesh pass benchmark dashed line
                val passY = topPad + chartH * (1f - 0.33f)
                drawLine(
                    color = failColor.copy(alpha = 0.5f),
                    start = Offset(0f, passY),
                    end = Offset(size.width, passY),
                    strokeWidth = 1.4.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )

                val coords = mutableListOf<Pair<Offset, Boolean>>()
                val barW = (groupW * 0.28f).coerceIn(2f, 32.dp.toPx())
                points.forEachIndexed { idx, pt ->
                    val cx = groupW * idx + groupW / 2f
                    val pct = if (pt.hasScore) pt.percentage.coerceIn(0, 100) else 0
                    val h = chartH * (pct / 100f)
                    val topY = topPad + chartH - h
                    if (pt.hasScore) {
                        val col = if (pt.passed) SemanticPassGreen else failColor
                        drawRoundRect(
                            color = col.copy(alpha = 0.16f),
                            topLeft = Offset(cx - barW / 2f, topY),
                            size = Size(barW, h.coerceAtLeast(4.dp.toPx())),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                        coords += Offset(cx, topY) to pt.passed
                    }
                }

                if (coords.size >= 2) {
                    val areaPath = Path().apply {
                        moveTo(coords.first().first.x, topPad + chartH)
                        coords.forEach { (pt, _) -> lineTo(pt.x, pt.y) }
                        lineTo(coords.last().first.x, topPad + chartH)
                        close()
                    }
                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = 0.26f),
                                goldColor.copy(alpha = 0.04f)
                            ),
                            startY = topPad,
                            endY = (topPad + chartH).coerceAtLeast(topPad + 1f)
                        )
                    )
                    for (i in 0 until coords.lastIndex) {
                        drawLine(
                            color = primaryColor,
                            start = coords[i].first,
                            end = coords[i + 1].first,
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                coords.forEach { (pt, passed) ->
                    val dotCol = if (passed) goldColor else failColor
                    drawCircle(color = dotCol, radius = 6.dp.toPx(), center = pt)
                    drawCircle(color = Color.White, radius = 2.6.dp.toPx(), center = pt)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            points.forEach { pt ->
                val pillColor = when {
                    !pt.hasScore -> MaterialTheme.colorScheme.onSurfaceVariant
                    !pt.passed -> failColor
                    pt.percentage >= 80 -> SemanticPassGreen
                    else -> primaryColor
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (pt.hasScore) "${pt.percentage}%" else "—",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge,
                            color = pillColor
                        )
                        Text(
                            text = pt.termLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SubjectContSumGroupedChart(
    items: List<ContSumBarMetric>,
    continuousLabel: String = "Continuous",
    summativeLabel: String = "Summative",
    modifier: Modifier = Modifier
) {
    val contColor = MaterialTheme.colorScheme.secondary
    val sumColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (items.isEmpty()) {
            Text(
                text = "Enter Continuous & Summative marks to inspect score split.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(contColor, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(continuousLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(sumColor, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(summativeLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            }
        }

        val isLiteMode = LocalLiteMode.current
        items.forEach { item ->
            val cPct = (item.continuousPct ?: 0).coerceIn(0, 100)
            val sPct = (item.summativePct ?: 0).coerceIn(0, 100)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    val summaryText = buildString {
                        append("C:${item.continuousPct?.let { "$it%" } ?: "—"}")
                        append(" • S:${item.summativePct?.let { "$it%" } ?: "—"}")
                    }
                    Text(
                        text = summaryText,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (item.hasAbsentOrFail) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isLiteMode) {
                    LinearProgressIndicator(
                        progress = { if (item.continuousPct != null) cPct / 100f else 0f },
                        color = contColor,
                        trackColor = trackColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                    LinearProgressIndicator(
                        progress = { if (item.summativePct != null) sPct / 100f else 0f },
                        color = sumColor,
                        trackColor = trackColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                } else {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                    ) {
                        if (size.width <= 2f || size.height <= 4f) return@Canvas
                        val radius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        val barH = 6.dp.toPx().coerceAtMost(size.height / 2f)
                        drawRoundRect(color = trackColor, size = Size(size.width, barH), cornerRadius = radius)
                        if (item.continuousPct != null && cPct > 0) {
                            drawRoundRect(
                                color = contColor,
                                size = Size((size.width * (cPct / 100f)).coerceAtLeast(1f), barH),
                                cornerRadius = radius
                            )
                        }
                        val y2 = (barH + 2.dp.toPx()).coerceAtMost(size.height - barH)
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(0f, y2),
                            size = Size(size.width, barH),
                            cornerRadius = radius
                        )
                        if (item.summativePct != null && sPct > 0) {
                            drawRoundRect(
                                color = sumColor,
                                topLeft = Offset(0f, y2),
                                size = Size((size.width * (sPct / 100f)).coerceAtLeast(1f), barH),
                                cornerRadius = radius
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ClassComparisonBarChart(
    bars: List<ClassBarMetric>,
    attendanceLabel: String = "Attendance %",
    examLabel: String = "Exam Avg %",
    modifier: Modifier = Modifier
) {
    val attColor = MaterialTheme.colorScheme.secondary
    val examColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val isLiteMode = LocalLiteMode.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isLiteMode) {
            val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            bars.forEach { bar ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = bar.shortClassLabel,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.width(34.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        LinearProgressIndicator(
                            progress = { bar.attendancePct.coerceIn(0, 100) / 100f },
                            color = attColor,
                            trackColor = trackColor,
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                        )
                        LinearProgressIndicator(
                            progress = { bar.examAvgPct.coerceIn(0, 100) / 100f },
                            color = examColor,
                            trackColor = trackColor,
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                        )
                    }
                    Text(
                        text = "${bar.attendancePct}/${bar.examAvgPct}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(166.dp)
            ) {
                if (bars.isEmpty() || size.width <= 4f || size.height <= 20f.coerceAtLeast(16.dp.toPx())) return@Canvas
                val groupWidth = size.width / bars.size
                val barWidth = (groupWidth * 0.28f).coerceIn(2f, 24.dp.toPx())
                val chartHeight = (size.height - 16.dp.toPx()).coerceAtLeast(4f)
                val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())

                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                    val y = chartHeight * (1f - frac) + 8.dp.toPx()
                    drawLine(
                        color = gridColor.copy(alpha = 0.5f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                bars.forEachIndexed { idx, bar ->
                    val centerX = groupWidth * idx + groupWidth / 2f
                    val attHeight = chartHeight * (bar.attendancePct.coerceIn(0, 100) / 100f)
                    val examHeight = chartHeight * (bar.examAvgPct.coerceIn(0, 100) / 100f)

                    if (attHeight > 0f) {
                        drawRoundRect(
                            color = attColor,
                            topLeft = Offset(centerX - barWidth - 2.dp.toPx(), chartHeight - attHeight + 8.dp.toPx()),
                            size = Size(barWidth, attHeight),
                            cornerRadius = radius
                        )
                    }
                    if (examHeight > 0f) {
                        drawRoundRect(
                            color = examColor,
                            topLeft = Offset(centerX + 2.dp.toPx(), chartHeight - examHeight + 8.dp.toPx()),
                            size = Size(barWidth, examHeight),
                            cornerRadius = radius
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                bars.forEach { bar ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = bar.shortClassLabel,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${bar.attendancePct}/${bar.examAvgPct}%",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(attColor, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(attendanceLabel, style = MaterialTheme.typography.labelSmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(examColor, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(examLabel, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
fun TalentDistributionBarChart(
    items: List<TalentBarMetric>,
    skilledLabel: String = "Skilled ★",
    interestedLabel: String = "Interested",
    modifier: Modifier = Modifier
) {
    val skilledColor = MaterialTheme.colorScheme.primary
    val interestedColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val maxTotal = (items.maxOfOrNull { it.skilledCount + it.interestedCount } ?: 1).coerceAtLeast(1)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (items.isEmpty()) {
            Text(
                text = "Tag co-curricular interests & talents on student profiles to see school/class breakdown.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(skilledColor, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(skilledLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(interestedColor, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(interestedLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            }
        }

        val isLiteMode = LocalLiteMode.current
        items.forEach { item ->
            val total = item.skilledCount + item.interestedCount
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "★${item.skilledCount} + ${item.interestedCount} = $total",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = skilledColor
                    )
                }
                if (isLiteMode) {
                    LinearProgressIndicator(
                        progress = { (total.toFloat() / maxTotal.toFloat()).coerceIn(0f, 1f) },
                        color = skilledColor,
                        trackColor = trackColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                } else {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                    ) {
                        if (size.width <= 2f || size.height <= 2f) return@Canvas
                        val radius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                        drawRoundRect(color = trackColor, size = size, cornerRadius = radius)
                        val skW = size.width * (item.skilledCount.toFloat() / maxTotal.toFloat())
                        val intW = size.width * (item.interestedCount.toFloat() / maxTotal.toFloat())
                        if (intW > 0f) {
                            drawRoundRect(
                                color = interestedColor,
                                size = Size((skW + intW).coerceIn(1f, size.width), size.height),
                                cornerRadius = radius
                            )
                        }
                        if (skW > 0f) {
                            drawRoundRect(
                                color = skilledColor,
                                size = Size(skW.coerceIn(1f, size.width), size.height),
                                cornerRadius = radius
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HorizontalMetricBarChart(
    items: List<HorizontalBarMetric>,
    modifier: Modifier = Modifier,
    barColor: Color? = null,
    semanticHeatColors: Boolean = true
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val isLiteMode = LocalLiteMode.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items.forEach { item ->
            val pct = item.percentage.coerceIn(0, 100)
            val resolvedColor = when {
                barColor != null -> barColor
                semanticHeatColors -> scoreTierColor(pct)
                else -> MaterialTheme.colorScheme.primary
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (item.subtitle.isNotBlank()) {
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = "$pct%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium,
                        color = resolvedColor
                    )
                }
                if (isLiteMode) {
                    LinearProgressIndicator(
                        progress = { pct / 100f },
                        color = resolvedColor,
                        trackColor = trackColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                } else {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                    ) {
                        if (size.width <= 2f || size.height <= 2f) return@Canvas
                        val corner = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                        drawRoundRect(
                            color = trackColor,
                            size = size,
                            cornerRadius = corner
                        )
                        val fillW = size.width * (pct / 100f)
                        if (fillW > 0f) {
                            drawRoundRect(
                                color = resolvedColor,
                                size = Size(fillW.coerceAtLeast(1f), size.height),
                                cornerRadius = corner
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SubjectComparisonBarChart(
    items: List<SubjectComparisonMetric>,
    studentLabel: String = "Student %",
    classAvgLabel: String = "Class Avg %",
    modifier: Modifier = Modifier
) {
    val studentColor = MaterialTheme.colorScheme.primary
    val classColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(studentColor, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(studentLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(classColor, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(classAvgLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            }
        }

        val isLiteMode = LocalLiteMode.current
        items.forEach { item ->
            val stuPct = item.studentPct.coerceIn(0, 100)
            val clsPct = item.classAvgPct.coerceIn(0, 100)
            val stuBarCol = if (stuPct < 33 && stuPct > 0) MaterialTheme.colorScheme.error else studentColor
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.subjectName,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$stuPct% (Avg $clsPct%)",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = stuBarCol
                    )
                }
                if (isLiteMode) {
                    LinearProgressIndicator(
                        progress = { stuPct / 100f },
                        color = stuBarCol,
                        trackColor = trackColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                    LinearProgressIndicator(
                        progress = { clsPct / 100f },
                        color = classColor,
                        trackColor = trackColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                } else {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                    ) {
                        if (size.width <= 2f || size.height <= 4f) return@Canvas
                        val radius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        val barH = 6.dp.toPx().coerceAtMost(size.height / 2f)
                        drawRoundRect(color = trackColor, size = Size(size.width, barH), cornerRadius = radius)
                        if (stuPct > 0) {
                            drawRoundRect(
                                color = stuBarCol,
                                size = Size((size.width * (stuPct / 100f)).coerceAtLeast(1f), barH),
                                cornerRadius = radius
                            )
                        }
                        val y2 = (barH + 2.dp.toPx()).coerceAtMost(size.height - barH)
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(0f, y2),
                            size = Size(size.width, barH),
                            cornerRadius = radius
                        )
                        if (clsPct > 0) {
                            drawRoundRect(
                                color = classColor,
                                topLeft = Offset(0f, y2),
                                size = Size((size.width * (clsPct / 100f)).coerceAtLeast(1f), barH),
                                cornerRadius = radius
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SubjectStudentsFieldMatrixCard(
    className: String,
    subject: SubjectDefinition,
    students: List<StudentRecord>,
    onSelectStudent: (StudentRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val sortedStudents = students.sortedWith(
        compareBy<StudentRecord> { it.rollSortKey() }
            .thenBy { it.primaryName().lowercase() }
    )
    val fields = subject.fields
    val rollW = 46.dp
    val nameW = 132.dp
    val fieldW = 100.dp
    val overallW = 68.dp

    if (sortedStudents.isEmpty() || fields.isEmpty()) {
        Text(
            text = if (sortedStudents.isEmpty()) "No students found in $className."
            else "No performance fields defined for ${subject.name} yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .horizontalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier
                .height(IntrinsicSize.Min)
                .background(MaterialTheme.colorScheme.primary)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Roll",
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(rollW)
            )
            VerticalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f))
            Text(
                text = "Student Name",
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(nameW).padding(horizontal = 8.dp)
            )
            fields.forEach { field ->
                VerticalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f))
                Text(
                    text = field.label,
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(fieldW).padding(horizontal = 4.dp)
                )
            }
            VerticalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f))
            Text(
                text = "Subject %",
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(overallW)
            )
        }
        HorizontalDivider(color = borderColor)

        sortedStudents.forEachIndexed { idx, stu ->
            val bg = if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface
            Row(
                modifier = Modifier
                    .height(IntrinsicSize.Min)
                    .background(bg)
                    .clickable { onSelectStudent(stu) }
                    .padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stu.rollNumber.ifBlank { "—" },
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(rollW)
                )
                VerticalDivider(color = borderColor.copy(alpha = 0.6f))
                Text(
                    text = stu.primaryName(),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(nameW).padding(horizontal = 8.dp)
                )
                fields.forEach { field ->
                    VerticalDivider(color = borderColor.copy(alpha = 0.5f))
                    val rawVal = stu.subjectValue(subject.id, field.fieldId).trim()
                    val displayVal = when {
                        rawVal.isBlank() -> "—"
                        field.fieldType == CustomFieldTypes.NUMBER && field.maxMarks > 0L -> "$rawVal/${field.maxMarks}"
                        else -> rawVal
                    }
                    val cellColor = when {
                        rawVal.isBlank() -> MaterialTheme.colorScheme.onSurfaceVariant
                        rawVal == "Yes" || rawVal == "Mastered" || rawVal == "Good" -> SemanticPassGreen
                        rawVal == "No" || rawVal == "Needs Help" -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Text(
                        text = displayVal,
                        fontFamily = if (field.fieldType == CustomFieldTypes.NUMBER) JetBrainsMonoFontFamily else null,
                        fontWeight = if (rawVal.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                        style = MaterialTheme.typography.labelSmall,
                        color = cellColor,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(fieldW).padding(horizontal = 4.dp)
                    )
                }
                VerticalDivider(color = borderColor.copy(alpha = 0.6f))
                val pct = stu.subjectPercentage(subject)
                Text(
                    text = pct?.let { "$it%" } ?: "—",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = pct?.let { scoreTierColor(it) } ?: MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(overallW)
                )
            }
            HorizontalDivider(color = borderColor.copy(alpha = 0.5f))
        }
    }
}
