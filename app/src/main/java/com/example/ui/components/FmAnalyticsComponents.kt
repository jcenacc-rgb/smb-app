package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.StarHalf
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AnonymizedClassBenchmark
import com.example.data.model.AttendanceHeatmapCell
import com.example.data.model.FmScoutCardMetrics
import com.example.data.model.FormPillStatus
import com.example.data.model.SeasonBadge
import com.example.data.model.WhatIfScoreCalculator
import com.example.data.model.WhatIfSubjectInput
import com.example.ui.i18n.LocalLiteMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SemanticIronGold
import com.example.ui.theme.SemanticOnPassGreenContainer
import com.example.ui.theme.SemanticPassGreen
import com.example.ui.theme.SemanticPassGreenContainer
import com.example.ui.theme.SemanticWarningAmber
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Dual-polygon FM-style 5-axis Attribute Radar Chart rendered purely on Compose Canvas.
 * Supports comparing primary entity against an anonymized Class Average or a peer.
 */
@Composable
fun PentagonRadarChart(
    axes: List<RadarAxisMetric>,
    comparisonAxes: List<RadarAxisMetric>? = null,
    primaryLabel: String = "",
    comparisonLabel: String = "",
    modifier: Modifier = Modifier
) {
    val safeAxes = axes.ifEmpty { List(5) { RadarAxisMetric("Metric ${it + 1}", 0) } }
    val isLiteMode = LocalLiteMode.current
    if (isLiteMode || safeAxes.size < 3) {
        Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CoachingScorecardBars(axes = safeAxes)
            if (!comparisonAxes.isNullOrEmpty() && comparisonLabel.isNotBlank()) {
                val cmpSummary = comparisonAxes.joinToString(" • ") { "${it.label}: ${it.percentage}%" }
                Text(
                    text = "$comparisonLabel: $cmpSummary",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
        return
    }
    val n = safeAxes.size
    val primaryColor = MaterialTheme.colorScheme.primary
    val compareColor = MaterialTheme.colorScheme.secondary
    val webColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurface
    val labelStyle = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
    val textMeasurer = rememberTextMeasurer()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (primaryLabel.isNotBlank() || comparisonLabel.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (primaryLabel.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(10.dp).background(primaryColor, CircleShape))
                        Text(primaryLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (!comparisonAxes.isNullOrEmpty() && comparisonLabel.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(10.dp).background(compareColor, CircleShape))
                        Text(comparisonLabel, style = MaterialTheme.typography.labelSmall, color = compareColor, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(228.dp)
        ) {
            if (size.width <= 48f || size.height <= 48f) return@Canvas
            val cx = size.width / 2f
            val cy = size.height / 2f + 4.dp.toPx()
            val radius = (min(size.width, size.height) * 0.34f).coerceAtLeast(24f)
            val rings = listOf(0.25f, 0.50f, 0.75f, 1.0f)

            fun pointAt(idx: Int, ratio: Float): Offset {
                val angle = -PI / 2.0 + (2.0 * PI * idx / n)
                return Offset(
                    x = cx + (radius * ratio * cos(angle)).toFloat(),
                    y = cy + (radius * ratio * sin(angle)).toFloat()
                )
            }

            rings.forEachIndexed { ringIdx, r ->
                val ringPath = Path()
                for (i in 0 until n) {
                    val pt = pointAt(i, r)
                    if (i == 0) ringPath.moveTo(pt.x, pt.y) else ringPath.lineTo(pt.x, pt.y)
                }
                ringPath.close()
                drawPath(
                    path = ringPath,
                    color = webColor.copy(alpha = if (ringIdx == rings.lastIndex) 0.85f else 0.5f),
                    style = Stroke(
                        width = if (ringIdx == rings.lastIndex) 1.4.dp.toPx() else 1.dp.toPx(),
                        pathEffect = if (ringIdx < rings.lastIndex) PathEffect.dashPathEffect(floatArrayOf(6f, 5f)) else null
                    )
                )
            }

            for (i in 0 until n) {
                val outer = pointAt(i, 1.0f)
                drawLine(color = webColor.copy(alpha = 0.7f), start = Offset(cx, cy), end = outer, strokeWidth = 1.dp.toPx())
            }

            // Comparison polygon (e.g. Class Average or Peer B)
            if (!comparisonAxes.isNullOrEmpty()) {
                val cmpPath = Path()
                for (i in 0 until n) {
                    val pct = (comparisonAxes.getOrNull(i)?.percentage ?: 0).coerceIn(0, 100) / 100f
                    val pt = pointAt(i, pct.coerceAtLeast(0.05f))
                    if (i == 0) cmpPath.moveTo(pt.x, pt.y) else cmpPath.lineTo(pt.x, pt.y)
                }
                cmpPath.close()
                drawPath(path = cmpPath, color = compareColor.copy(alpha = 0.16f))
                drawPath(
                    path = cmpPath,
                    color = compareColor,
                    style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f)))
                )
            }

            // Primary polygon
            val mainPath = Path()
            val dots = mutableListOf<Offset>()
            for (i in 0 until n) {
                val pct = safeAxes[i].percentage.coerceIn(0, 100) / 100f
                val pt = pointAt(i, pct.coerceAtLeast(0.06f))
                dots += pt
                if (i == 0) mainPath.moveTo(pt.x, pt.y) else mainPath.lineTo(pt.x, pt.y)
            }
            mainPath.close()
            drawPath(path = mainPath, color = primaryColor.copy(alpha = 0.24f))
            drawPath(path = mainPath, color = primaryColor, style = Stroke(width = 2.5.dp.toPx()))
            dots.forEach { pt ->
                drawCircle(color = Color.White, radius = 4.2.dp.toPx(), center = pt)
                drawCircle(color = primaryColor, radius = 3.dp.toPx(), center = pt)
            }

            // Labels around outer vertices
            for (i in 0 until n) {
                val angle = -PI / 2.0 + (2.0 * PI * i / n)
                val cosA = cos(angle).toFloat()
                val sinA = sin(angle).toFloat()
                val labelDist = radius + 22.dp.toPx()
                val anchorX = cx + labelDist * cosA
                val anchorY = cy + labelDist * sinA
                val txt = "${safeAxes[i].label}\n${safeAxes[i].percentage}%"
                val measured = textMeasurer.measure(txt, style = labelStyle)
                val drawX = (anchorX - measured.size.width / 2f + cosA * 8f)
                    .coerceIn(2f, (size.width - measured.size.width - 2f).coerceAtLeast(2f))
                val drawY = (anchorY - measured.size.height / 2f + sinA * 4f)
                    .coerceIn(2f, (size.height - measured.size.height - 2f).coerceAtLeast(2f))
                drawText(
                    textLayoutResult = measured,
                    color = labelColor,
                    topLeft = Offset(drawX, drawY)
                )
            }
        }
    }
}

/**
 * Football Manager-inspired Player Scouting Shield Card with OVR rating, 5-star Potential,
 * Archetype pill, Statistical Percentile (+Z-score), and Recent Term Form Pills.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FmScoutingShieldCard(
    metrics: FmScoutCardMetrics,
    studentName: String,
    subtitle: String,
    isBangla: Boolean,
    guardianMode: Boolean,
    modifier: Modifier = Modifier
) {
    val ovrColor = when {
        metrics.ovr >= 80 -> SemanticPassGreen
        metrics.ovr >= 62 -> SemanticIronGold
        metrics.ovr >= 42 -> MaterialTheme.colorScheme.primary
        else -> SemanticWarningAmber
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, ovrColor.copy(alpha = 0.28f)),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // OVR Shield Badge
                Surface(
                    color = ovrColor,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(64.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "OVR",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${metrics.ovr}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = studentName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // 5-Star Potential Rating + Archetype
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isBangla) "সম্ভাবনা:" else "Potential:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        for (star in 1..5) {
                            val icon = when {
                                metrics.potentialStars >= star -> Icons.Rounded.Star
                                metrics.potentialStars >= star - 0.5f -> Icons.Rounded.StarHalf
                                else -> Icons.Rounded.StarBorder
                            }
                            Icon(icon, contentDescription = null, tint = SemanticIronGold, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }

            // Archetype + Statistical Percentile Pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(14.dp))
                        Text(
                            text = metrics.archetype.title(isBangla),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                metrics.percentile?.let { stat ->
                    val zText = String.format(Locale.US, "%+.1fσ", stat.zScore)
                    Surface(
                        color = if (stat.zScore >= 0) SemanticPassGreenContainer else MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (isBangla) {
                                "শ্রেণির শীর্ষ ${stat.topPercent}% • গড় ${stat.classAvgPct}% ($zText)"
                            } else {
                                "Top ${stat.topPercent}% • Class Avg ${stat.classAvgPct}% ($zText)"
                            },
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (stat.zScore >= 0) SemanticOnPassGreenContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Text(
                text = metrics.archetype.subtitle(isBangla),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Recent Form Pills (T1, T2, T3)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBangla) "প্রান্তিক ফর্ম:" else "Term Form:",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                metrics.formPills.forEach { pill ->
                    val (bg, fg, label) = when (pill.status) {
                        FormPillStatus.PENDING_PUBLISH -> Triple(
                            MaterialTheme.colorScheme.surfaceContainerHighest,
                            MaterialTheme.colorScheme.onSurfaceVariant,
                            if (isBangla) "${pill.termShortBn}: স্থগিত" else "${pill.termShortEn}: Pending"
                        )
                        FormPillStatus.GOOD -> Triple(
                            SemanticPassGreenContainer,
                            SemanticOnPassGreenContainer,
                            "${if (isBangla) pill.termShortBn else pill.termShortEn}: ${pill.percentage ?: 0}%"
                        )
                        FormPillStatus.AVERAGE -> Triple(
                            Color(0xFFFEF3C7),
                            Color(0xFF92400E),
                            "${if (isBangla) pill.termShortBn else pill.termShortEn}: ${pill.percentage ?: 0}%"
                        )
                        FormPillStatus.LOW_OR_FAIL -> Triple(
                            MaterialTheme.colorScheme.errorContainer,
                            MaterialTheme.colorScheme.onErrorContainer,
                            "${if (isBangla) pill.termShortBn else pill.termShortEn}: ${pill.percentage ?: 0}%"
                        )
                        FormPillStatus.UNRECORDED -> Triple(
                            MaterialTheme.colorScheme.surfaceContainerHigh,
                            MaterialTheme.colorScheme.onSurfaceVariant,
                            "${if (isBangla) pill.termShortBn else pill.termShortEn}: —"
                        )
                    }
                    Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (pill.status == FormPillStatus.PENDING_PUBLISH && guardianMode) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = fg, modifier = Modifier.size(11.dp))
                            }
                            Text(
                                text = label,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = fg
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrophyCabinetCard(
    badges: List<SeasonBadge>,
    isBangla: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = SemanticIronGold)
                Text(
                    text = if (isBangla) "অর্জন ও পদক ক্যাবিনেট (${badges.size})" else "Season Trophy Cabinet (${badges.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (badges.isEmpty()) {
                Text(
                    text = if (isBangla) "নিয়মিত উপস্থিতি, পরীক্ষা উন্নতি ও সহশিক্ষা দক্ষতায় পদক যুক্ত হবে।" else "Badges unlock from attendance streaks, term comebacks, subject excellence & talents.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    badges.forEach { badge ->
                        val (bg, fg) = when (badge.tier) {
                            "GOLD" -> Color(0xFFFEF3C7) to Color(0xFF92400E)
                            "EMERALD" -> SemanticPassGreenContainer to SemanticOnPassGreenContainer
                            else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                        }
                        Surface(color = bg, shape = RoundedCornerShape(12.dp)) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                Text(
                                    text = badge.title(isBangla),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = fg
                                )
                                Text(
                                    text = badge.detail(isBangla),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fg.copy(alpha = 0.85f)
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
fun AttendanceCalendarHeatmapCard(
    cells: List<AttendanceHeatmapCell>,
    daysPresent: Long,
    totalSchoolDays: Long,
    isBangla: Boolean,
    modifier: Modifier = Modifier
) {
    var inspectedCell by remember(cells) { mutableStateOf<AttendanceHeatmapCell?>(null) }
    val pct = if (totalSchoolDays > 0L) ((daysPresent * 100) / totalSchoolDays).toInt().coerceIn(0, 100) else 0

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBangla) "উপস্থিতি ক্যালেন্ডার হিটম্যাপ" else "Attendance Streak Heatmap",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Surface(color = SemanticPassGreenContainer, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = if (totalSchoolDays > 0L) "$daysPresent/$totalSchoolDays ($pct%)" else "—",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = SemanticOnPassGreenContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (cells.isEmpty()) {
                Text(
                    text = if (isBangla) {
                        "দৈনিক ডিজিটাল হাজিরা শিট সংরক্ষণ করলে এখানে ৪২ দিনের রঙিন হিটম্যাপ দেখা যাবে।"
                    } else {
                        "Save daily attendance sheets to populate the 42-day presence heatmap."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (LocalLiteMode.current) {
                val pCount = cells.count { it.statusCode.equals("P", ignoreCase = true) }
                val aCount = cells.count { it.statusCode.equals("A", ignoreCase = true) }
                val lCount = cells.count { it.statusCode.equals("L", ignoreCase = true) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = SemanticPassGreenContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (isBangla) "উপস্থিত: $pCount" else "Present: $pCount",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall,
                            color = SemanticOnPassGreenContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (isBangla) "অনুপস্থিত: $aCount" else "Absent: $aCount",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (isBangla) "ছুটি: $lCount" else "Leave: $lCount",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            } else {
                val rows = remember(cells) { cells.chunked(7) }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    rows.forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            for (idx in 0 until 7) {
                                val cell = week.getOrNull(idx)
                                if (cell == null) {
                                    Spacer(Modifier.weight(1f).height(24.dp))
                                } else {
                                    val (tileBg, tileTextColor) = when (cell.statusCode.uppercase()) {
                                        "P" -> SemanticPassGreen to Color.White
                                        "A" -> MaterialTheme.colorScheme.error to Color.White
                                        "L" -> MaterialTheme.colorScheme.primary to Color.White
                                        else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(26.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(tileBg)
                                            .clickable { inspectedCell = cell },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = cell.statusCode.ifBlank { "·" },
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = tileTextColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                inspectedCell?.let { cell ->
                    val statusDesc = when (cell.statusCode.uppercase()) {
                        "P" -> if (isBangla) "উপস্থিত (Present)" else "Present"
                        "A" -> if (isBangla) "অনুপস্থিত (Absent)" else "Absent"
                        "L" -> if (isBangla) "ছুটি (Leave)" else "Leave"
                        else -> if (isBangla) "রেকর্ড নেই" else "Not Marked"
                    }
                    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = "${cell.dateKey}: $statusDesc",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    HeatmapLegendDot(SemanticPassGreen, if (isBangla) "P উপস্থিত" else "P Present")
                    HeatmapLegendDot(MaterialTheme.colorScheme.error, if (isBangla) "A অনুপস্থিত" else "A Absent")
                    HeatmapLegendDot(MaterialTheme.colorScheme.primary, if (isBangla) "L ছুটি" else "L Leave")
                }
            }
        }
    }
}

@Composable
private fun HeatmapLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(9.dp).background(color, RoundedCornerShape(3.dp)))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun WhatIfScoreSimulatorCard(
    inputs: List<WhatIfSubjectInput>,
    benchmark: AnonymizedClassBenchmark?,
    isBangla: Boolean,
    modifier: Modifier = Modifier
) {
    if (inputs.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    val simulatedPct = remember(inputs) { mutableStateMapOf<String, Int>() }
    val simResult = remember(inputs, simulatedPct.toMap(), benchmark) {
        WhatIfScoreCalculator.simulate(inputs, simulatedPct, benchmark)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .testTag("whatif_simulator_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = if (isBangla) "লক্ষ্য ও ফলাফল সিমুলেটর (What-If)" else "Goal & Target Score Simulator",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isBangla) "মূল নম্বর পরিবর্তন না করেই সম্ভাব্য উন্নতি যাচাই করুন" else "Preview potential rank & avg without changing saved marks",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null)
            }

            if (expanded) {
                HorizontalDivider()
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (isBangla) "সম্ভাব্য গড়" else "Projected Avg",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${simResult.projectedAvgPct}% (${if (simResult.deltaPct >= 0) "+${simResult.deltaPct}" else simResult.deltaPct}%)",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (simResult.projectedRank != null && simResult.totalPeers > 1) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (isBangla) "সম্ভাব্য অবস্থান" else "Projected Class Pos.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "#${simResult.projectedRank} / ${simResult.totalPeers}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                inputs.forEach { item ->
                    val cur = (simulatedPct[item.subjectKey] ?: item.currentPct).coerceIn(0, 100)
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(item.subjectName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "$cur% (${if (isBangla) "বর্তমান" else "Now"} ${item.currentPct}%)",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Slider(
                            value = cur.toFloat(),
                            onValueChange = { simulatedPct[item.subjectKey] = it.toInt().coerceIn(0, 100) },
                            valueRange = 0f..100f
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { simulatedPct.clear() }) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBangla) "রিসেট করুন" else "Reset Sliders")
                    }
                }
            }
        }
    }
}
