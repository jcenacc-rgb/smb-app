package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CoCurricularCatalog
import com.example.data.model.LifelongStudentPortfolio
import com.example.data.model.StudentYearSnapshot
import com.example.ui.i18n.LocalLiteMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SemanticOnPassGreenContainer
import com.example.ui.theme.SemanticPassGreen
import com.example.ui.theme.SemanticPassGreenContainer

@Composable
fun LifelongGrowthBarChart(
    snapshotsAsc: List<StudentYearSnapshot>,
    isBangla: Boolean,
    modifier: Modifier = Modifier
) {
    val isLiteMode = LocalLiteMode.current
    val points = snapshotsAsc.map { snap ->
        val score = (snap.examAvgPct ?: snap.overallPct).coerceIn(0, 100)
        Triple(snap.academicYear, snap.classLevel, score)
    }
    if (points.isEmpty()) return

    val primaryColor = MaterialTheme.colorScheme.primary
    val passLineColor = SemanticPassGreen.copy(alpha = 0.55f)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("lifelong_growth_chart"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!isLiteMode && points.size >= 2) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
            ) {
                val w = size.width
                val h = size.height
                if (w <= 8f || h <= 8f) return@Canvas
                val padX = 16f
                val padY = 12f
                val chartW = (w - padX * 2f).coerceAtLeast(1f)
                val chartH = (h - padY * 2f).coerceAtLeast(1f)

                val passY = padY + chartH * (1f - 0.33f)
                drawLine(
                    color = passLineColor,
                    start = Offset(padX, passY),
                    end = Offset(w - padX, passY),
                    strokeWidth = 2f
                )

                val barSlot = chartW / points.size.coerceAtLeast(1)
                val barW = (barSlot * 0.42f).coerceIn(14f, 44f)
                val linePath = Path()

                points.forEachIndexed { idx, (_, _, score) ->
                    val cx = padX + barSlot * idx + barSlot / 2f
                    val barH = chartH * (score / 100f)
                    val topY = padY + (chartH - barH)
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(cx - barW / 2f, padY),
                        size = Size(barW, chartH),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                    drawRoundRect(
                        color = primaryColor.copy(alpha = 0.28f),
                        topLeft = Offset(cx - barW / 2f, topY),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                    if (idx == 0) {
                        linePath.moveTo(cx, topY)
                    } else {
                        linePath.lineTo(cx, topY)
                    }
                }
                drawPath(
                    path = linePath,
                    color = primaryColor,
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )
                points.forEachIndexed { idx, (_, _, score) ->
                    val cx = padX + barSlot * idx + barSlot / 2f
                    val barH = chartH * (score / 100f)
                    val topY = padY + (chartH - barH)
                    drawCircle(color = Color.White, radius = 7f, center = Offset(cx, topY))
                    drawCircle(color = primaryColor, radius = 5f, center = Offset(cx, topY))
                }
            }
        }

        points.forEach { (yr, cls, score) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$yr ($cls)",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    modifier = Modifier.width(116.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                LinearProgressIndicator(
                    progress = { (score / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .weight(1f)
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Text(
                    text = "$score%",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = scoreTierColor(score, false)
                )
            }
        }

        if (isLiteMode) {
            Text(
                text = if (isBangla) "লাইট মোড: দ্রুত প্রোগ্রেস বার প্রদর্শিত হচ্ছে" else "Lite Mode: Compact progress bars active",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LifelongCareerTimelineCard(
    portfolio: LifelongStudentPortfolio,
    isBangla: Boolean,
    guardianMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("lifelong_career_timeline_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HistoryEdu,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = if (isBangla) "আজীবন ধারাবাহিক প্রোফাইল" else "Lifelong Continuous Portfolio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val yearsSpan = portfolio.snapshotsAsc.map { it.academicYear }.distinct()
                        Text(
                            text = if (isBangla) {
                                "একই ইউনিক আইডিতে সকল বছরের সাফল্য, দুর্বলতা ও প্রতিভা (${yearsSpan.size} বছর)"
                            } else {
                                "Continuous strengths, gaps & talents under one Unique ID (${yearsSpan.size} yr record)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                val delta = portfolio.yearOverYearDeltaPct
                if (delta != null) {
                    val isUp = delta >= 0
                    Surface(
                        color = if (isUp) SemanticPassGreenContainer else MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (isUp) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown,
                                contentDescription = null,
                                tint = if (isUp) SemanticOnPassGreenContainer else MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${if (delta >= 0) "+" else ""}$delta%",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isUp) SemanticOnPassGreenContainer else MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            if (portfolio.uniqueStudentId.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Badge,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "ID: ${portfolio.uniqueStudentId}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            portfolio.carriedBaseline?.let { base ->
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isBangla) {
                                "আগের বছর (${base.sourceYear} • ${base.sourceClassLevel}) থেকে বহনকৃত ভিত্তি: ${base.examAvgPct ?: base.overallPct}%"
                            } else {
                                "Carried Forward Baseline from ${base.sourceYear} (${base.sourceClassLevel}): ${base.examAvgPct ?: base.overallPct}%"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (base.strongSubjects.isNotEmpty()) {
                            Text(
                                text = (if (isBangla) "শক্তিশালী: " else "Strong: ") + base.strongSubjects.joinToString(", "),
                                style = MaterialTheme.typography.labelSmall,
                                color = SemanticPassGreen
                            )
                        }
                        if (base.weakSubjects.isNotEmpty() || base.skillGaps.isNotEmpty()) {
                            val items = (base.weakSubjects + base.skillGaps).distinct()
                            Text(
                                text = (if (isBangla) "গুরুত্বপূর্ণ ফোকাস: " else "Support Focus: ") + items.joinToString(", "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            if (portfolio.snapshotsAsc.size >= 2) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoGraph,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isBangla) "বছরভিত্তিক একাডেমিক অগ্রগতি" else "Multi-Year Academic Trajectory",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                LifelongGrowthBarChart(
                    snapshotsAsc = portfolio.snapshotsAsc,
                    isBangla = isBangla
                )
            }

            // Longitudinal Strengths / Resolved Weaknesses / Persistent Gaps / Talents
            if (portfolio.recurringStrengths.isNotEmpty() || portfolio.continuousSkillHighlights.isNotEmpty()) {
                PortfolioTagBlock(
                    title = if (isBangla) "ধারাবাহিক সফলতা ও দক্ষতা" else "Consistent Strengths & Skills",
                    tags = (portfolio.recurringStrengths + portfolio.continuousSkillHighlights).distinct(),
                    containerColor = SemanticPassGreenContainer,
                    contentColor = SemanticOnPassGreenContainer,
                    icon = Icons.Rounded.CheckCircle
                )
            }

            if (portfolio.resolvedWeaknesses.isNotEmpty()) {
                PortfolioTagBlock(
                    title = if (isBangla) "দুর্বলতা কাটিয়ে উন্নতি" else "Overcome / Improved Subjects",
                    tags = portfolio.resolvedWeaknesses,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    icon = Icons.Rounded.TrendingUp
                )
            }

            if (portfolio.persistentWeaknesses.isNotEmpty() || portfolio.continuousSkillGaps.isNotEmpty()) {
                PortfolioTagBlock(
                    title = if (isBangla) "ধারাবাহিক দুর্বলতা (সহায়তা প্রয়োজন)" else "Ongoing Support Areas",
                    tags = (portfolio.persistentWeaknesses + portfolio.continuousSkillGaps).distinct(),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    icon = Icons.Rounded.WarningAmber
                )
            }

            if (portfolio.continuousTalents.isNotEmpty()) {
                val localizedTalents = portfolio.continuousTalents.map { id ->
                    CoCurricularCatalog.displayLabel(id, isBangla)
                }.distinct()
                PortfolioTagBlock(
                    title = if (isBangla) "সহশিক্ষা প্রতিভা ও নেতৃত্বগুণ" else "Co-Curricular Talents & Traits",
                    tags = localizedTalents,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    icon = Icons.Rounded.EmojiEvents
                )
            }

            if (!guardianMode && portfolio.aggregatedObservations.isNotEmpty()) {
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Psychology,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isBangla) "বছরওয়ারি শিক্ষক পর্যবেক্ষণ নোট" else "Multi-Year Teacher Observation Notes",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    portfolio.aggregatedObservations.forEach { (yr, note) ->
                        Text(
                            text = "[$yr] $note",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (portfolio.snapshotsAsc.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = if (isBangla) "সালভিত্তিক ইতিহাস" else "Year-by-Year Record",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                portfolio.snapshotsAsc.asReversed().forEach { snap ->
                    YearSnapshotRow(snap = snap, isBangla = isBangla)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PortfolioTagBlock(
    title: String,
    tags: List<String>,
    containerColor: Color,
    contentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(15.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tags.forEach { tag ->
                Surface(color = containerColor, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = tag,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun YearSnapshotRow(
    snap: StudentYearSnapshot,
    isBangla: Boolean
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${snap.academicYear} • ${snap.classLevel} (Roll ${snap.rollNumber.ifBlank { "—" }})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "OVR ${snap.ovrScore} • ${snap.examAvgPct ?: snap.overallPct}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = if (isBangla) {
                    "হাজিরা: ${snap.attendancePct}%  •  অবস্থা: ${snap.promotionStatus.ifBlank { "Studying" }}"
                } else {
                    "Attendance: ${snap.attendancePct}%  •  Status: ${snap.promotionStatus.ifBlank { "Studying" }}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (snap.strongSubjects.isNotEmpty()) {
                Text(
                    text = (if (isBangla) "ভালো: " else "Strong: ") + snap.strongSubjects.take(3).joinToString(", "),
                    style = MaterialTheme.typography.labelSmall,
                    color = SemanticPassGreen
                )
            }
            if (snap.weakSubjects.isNotEmpty()) {
                Text(
                    text = (if (isBangla) "সহায়তা: " else "Focus: ") + snap.weakSubjects.take(3).joinToString(", "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (snap.overviewComment.isNotBlank()) {
                Text(
                    text = snap.overviewComment,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
