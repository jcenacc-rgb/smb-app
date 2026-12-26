package com.example.ui.commandcenter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassLevels
import com.example.data.model.ClassSubjectAnalyticsData
import com.example.data.model.CoCurricularActivityRow
import com.example.data.model.CoCurricularCatalog
import com.example.data.model.CommandCenterAnalytics
import com.example.data.model.DiscoveredSubjectStat
import com.example.data.model.ExamTermConfig
import com.example.data.model.MeritAttentionEntry
import com.example.data.model.MeritAttentionSplitData
import com.example.data.model.SchoolOverviewMetrics
import com.example.data.model.StudentCoachingProfile
import com.example.data.model.StudentRecord
import com.example.ui.components.PentagonRadarChart
import com.example.ui.components.RadarAxisMetric
import com.example.ui.components.scoreTierColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SemanticIronGold
import com.example.ui.theme.SemanticOnPassGreenContainer
import com.example.ui.theme.SemanticPassGreen
import com.example.ui.theme.SemanticPassGreenContainer
import com.example.ui.theme.SemanticWarningAmber
import com.example.util.LocalPhotoStore

@Composable
internal fun CommandStudentAvatar(
    schoolId: String,
    student: StudentRecord,
    sizeDp: Dp = 36.dp,
    maxDimPx: Int = 160
) {
    val context = LocalContext.current
    val initial = remember(schoolId, student.id, student.photoBase64, maxDimPx) {
        LocalPhotoStore.getCachedStudentThumbnail(schoolId, student, maxDimPx)
    }
    val bitmap by produceState<ImageBitmap?>(initialValue = initial, schoolId, student.id, student.photoBase64, maxDimPx) {
        if (value == null) {
            value = LocalPhotoStore.loadStudentThumbnailAsync(context, schoolId, student, maxDimPx)
        }
    }
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = student.primaryName(),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = student.primaryName(),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(sizeDp * 0.56f)
            )
        }
    }
}

@Composable
internal fun MetricTile(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    subtitle: String = "",
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.24f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun MiniHorizontalBarRow(
    label: String,
    pct: Int,
    trailingText: String,
    barColor: Color,
    onClick: (() -> Unit)? = null
) {
    val safePct = pct.coerceIn(0, 100)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onClick() }
                } else Modifier
            )
            .padding(vertical = 3.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(96.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(10.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((safePct / 100f).coerceAtLeast(if (safePct > 0) 0.04f else 0f))
                    .clip(RoundedCornerShape(6.dp))
                    .background(barColor)
            )
        }
        Text(
            text = trailingText,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = barColor,
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier.width(46.dp)
        )
    }
}

/**
 * Window 1: বিদ্যালয় সারসংক্ষেপ (School Overview)
 * Compact: 1st Shift (Pre-Primary–Class 2), 2nd Shift (Class 3–Class 5), Boy/Girl counts, overall KPIs.
 * Maximized: Class-wise average & pass-rate bar charts, 1st–3rd term trend, Stipend / Cub Scout / Scholarship stats.
 */
@Composable
fun SchoolOverviewWidget(
    metrics: SchoolOverviewMetrics,
    isBangla: Boolean,
    isMaximized: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MetricTile(
                label = if (isBangla) "মোট শিক্ষার্থী" else "Total Students",
                value = metrics.totalStudents.toString(),
                accent = MaterialTheme.colorScheme.primary,
                subtitle = if (isBangla) "পাস ${metrics.overallPassRatePct}%" else "Pass ${metrics.overallPassRatePct}%",
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = if (isBangla) "ছেলে / মেয়ে" else "Boys / Girls",
                value = "${metrics.boysCount} / ${metrics.girlsCount}",
                accent = MaterialTheme.colorScheme.secondary,
                subtitle = if (metrics.unspecifiedGenderCount > 0) {
                    if (isBangla) "অনির্ধারিত ${metrics.unspecifiedGenderCount}" else "N/A ${metrics.unspecifiedGenderCount}"
                } else {
                    if (isBangla) "গড় ${metrics.overallAvgScorePct}%" else "Avg ${metrics.overallAvgScorePct}%"
                },
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MetricTile(
                label = if (isBangla) "১ম শিফট (প্রাক–২য়)" else "1st Shift (Pre–C2)",
                value = metrics.firstShiftCount.toString(),
                accent = SemanticPassGreen,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = if (isBangla) "২য় শিফট (৩য়–৫ম)" else "2nd Shift (C3–C5)",
                value = metrics.secondShiftCount.toString(),
                accent = SemanticIronGold,
                modifier = Modifier.weight(1f)
            )
        }

        if (!isMaximized) {
            // Compact mini class bar preview
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            metrics.classStats.take(6).forEach { cs ->
                MiniHorizontalBarRow(
                    label = "${ClassLevels.localized(cs.classLevel, isBangla)} (${cs.total})",
                    pct = cs.avgScorePct,
                    trailingText = "${cs.avgScorePct}%",
                    barColor = scoreTierColor(cs.avgScorePct)
                )
            }
        } else {
            // Maximized rich view: Stipend / Scout / Scholarship + Term 1-3 trend + Class avg/pass bars
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    label = if (isBangla) "উপবৃত্তি যোগ্য" else "Stipend Eligible",
                    value = metrics.stipendEligibleCount.toString(),
                    accent = SemanticPassGreen,
                    subtitle = if (isBangla) "ডাটা রেডি ${metrics.stipendDataReadyCount}" else "Ready ${metrics.stipendDataReadyCount}",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = if (isBangla) "কাব স্কাউট" else "Cub Scouts",
                    value = metrics.cubScoutCount.toString(),
                    accent = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = if (isBangla) "বৃত্তি (প্রার্থী/প্রাপ্ত)" else "Scholarship",
                    value = "${metrics.scholarshipCandidateCount}/${metrics.scholarshipAwardedCount}",
                    accent = SemanticIronGold,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = if (isBangla) "গড় উপস্থিতি" else "Attendance Avg",
                    value = "${metrics.overallAttendancePct}%",
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBangla) "১ম–৩য় প্রান্তিক গড় ফলাফল প্রবণতা" else "1st–3rd Term Average Trend",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    metrics.termAverages.forEachIndexed { idx, (label, avg) ->
                        MiniHorizontalBarRow(
                            label = label.ifBlank { "Term ${idx + 1}" },
                            pct = avg ?: 0,
                            trailingText = if (avg != null) "$avg%" else "—",
                            barColor = if (avg != null) scoreTierColor(avg) else MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBangla) "শ্রেণিভিত্তিক গড় নম্বর ও পাসের হার" else "Class-Wise Average & Pass Rate",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    metrics.classStats.forEach { cs ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${ClassLevels.localized(cs.classLevel, isBangla)} • ${cs.total} (${cs.boys}♂/${cs.girls}♀)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isBangla) "উপস্থিতি ${cs.attendanceAvgPct}%" else "Att ${cs.attendanceAvgPct}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            MiniHorizontalBarRow(
                                label = if (isBangla) "গড় নম্বর" else "Average",
                                pct = cs.avgScorePct,
                                trailingText = "${cs.avgScorePct}%",
                                barColor = MaterialTheme.colorScheme.primary
                            )
                            MiniHorizontalBarRow(
                                label = if (isBangla) "পাসের হার" else "Pass Rate",
                                pct = cs.passRatePct,
                                trailingText = "${cs.passRatePct}%",
                                barColor = SemanticPassGreen
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}

/**
 * Window 2: শ্রেণিভিত্তিক বিষয় বিশ্লেষণ (Class Subject Analytics)
 * Compact: strictly 3 core subjects (বাংলা, English, প্রাথমিক গণিত).
 * Maximized: ALL dynamically discovered subjects in wide horizontally scrollable bar chart + summary table.
 */
@Composable
fun ClassSubjectAnalyticsWidget(
    data: ClassSubjectAnalyticsData,
    selectedClass: String,
    isBangla: Boolean,
    isMaximized: Boolean,
    onSelectClass: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Class selector chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedClass.isBlank(),
                onClick = { onSelectClass("") },
                label = { Text(if (isBangla) "সকল শ্রেণি" else "All", maxLines = 1) }
            )
            ClassLevels.ALL.forEach { cls ->
                FilterChip(
                    selected = selectedClass == cls,
                    onClick = { onSelectClass(cls) },
                    label = { Text(ClassLevels.localized(cls, isBangla), maxLines = 1) }
                )
            }
        }

        val subjectsToShow = if (isMaximized) data.allSubjects else data.compactCoreThree
        if (subjectsToShow.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (isBangla) "এই শ্রেণিতে মূল্যায়িত বিষয়ের নম্বর পাওয়া যায়নি।" else "No evaluated subject marks found for this class.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else if (!isMaximized) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (isBangla) {
                        "মূল ৩টি বিষয় (ম্যাক্সিমাইজে মোট ${data.allSubjects.size}টি বিষয়)"
                    } else {
                        "Core 3 Subjects (${data.allSubjects.size} total when maximized)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                subjectsToShow.forEach { stat ->
                    CoreSubjectCompactCard(stat = stat, isBangla = isBangla)
                }
            }
        } else {
            // Maximized: wide horizontally scrollable vertical bar chart + summary table below
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isBangla) {
                        "ডিসকভার্ড সকল বিষয় (${data.allSubjects.size}টি) • ডানে স্ক্রল করুন"
                    } else {
                        "All Discovered Subjects (${data.allSubjects.size}) • Scroll horizontally"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(14.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    data.allSubjects.forEach { s ->
                        val barH = (s.avgPct.coerceIn(0, 100) * 1.35f).dp.coerceAtLeast(8.dp)
                        val color = if (s.isCoreThree) MaterialTheme.colorScheme.primary else scoreTierColor(s.avgPct)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                            modifier = Modifier.width(86.dp)
                        ) {
                            Text(
                                text = "${s.avgPct}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = color
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(38.dp)
                                    .height(140.dp),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(barH)
                                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                        .background(color)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = s.subjectName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (s.isCoreThree) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Detailed summary table
                Text(
                    text = if (isBangla) "বিস্তারিত বিষয়ভিত্তিক পরিসংখ্যান সারণি" else "Detailed Subject Summary Table",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SubjectTableRow(
                        isHeader = true,
                        cols = listOf(
                            if (isBangla) "বিষয়" else "Subject",
                            if (isBangla) "শিক্ষার্থী" else "Count",
                            if (isBangla) "গড়%" else "Avg%",
                            if (isBangla) "ধারাবাহিক" else "Cont%",
                            if (isBangla) "সামষ্টিক" else "Sum%",
                            if (isBangla) "পাস%" else "Pass%",
                            if (isBangla) "সর্বোচ্চ" else "High",
                            if (isBangla) "সর্বনিম্ন" else "Low",
                            if (isBangla) "ফেল" else "Fail",
                            if (isBangla) "অনু." else "ABS"
                        )
                    )
                    HorizontalDivider()
                    data.allSubjects.forEach { s ->
                        SubjectTableRow(
                            isHeader = false,
                            cols = listOf(
                                s.subjectName,
                                s.assessedCount.toString(),
                                "${s.avgPct}%",
                                s.continuousAvgPct?.let { "$it%" } ?: "—",
                                s.summativeAvgPct?.let { "$it%" } ?: "—",
                                "${s.passRatePct}%",
                                "${s.highestPct}%",
                                "${s.lowestPct}%",
                                s.failCount.toString(),
                                s.absCount.toString()
                            )
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CoreSubjectCompactCard(stat: DiscoveredSubjectStat, isBangla: Boolean) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = stat.subjectName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (isBangla) "পাস ${stat.passRatePct}% • ফেল ${stat.failCount}" else "Pass ${stat.passRatePct}% • F:${stat.failCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            MiniHorizontalBarRow(
                label = if (isBangla) "গড় অর্জন" else "Avg Score",
                pct = stat.avgPct,
                trailingText = "${stat.avgPct}%",
                barColor = scoreTierColor(stat.avgPct)
            )
        }
    }
}

@Composable
private fun SubjectTableRow(isHeader: Boolean, cols: List<String>) {
    val widths = listOf(150.dp, 64.dp, 60.dp, 76.dp, 72.dp, 64.dp, 64.dp, 64.dp, 50.dp, 50.dp)
    Row(
        modifier = Modifier.padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        cols.forEachIndexed { idx, txt ->
            Text(
                text = txt,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isHeader || idx == 0) FontWeight.Bold else FontWeight.Medium,
                fontFamily = if (!isHeader && idx > 0) JetBrainsMonoFontFamily else null,
                color = if (isHeader) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (idx == 0) TextAlign.Start else TextAlign.Center,
                modifier = Modifier.width(widths.getOrElse(idx) { 64.dp }).padding(horizontal = 4.dp)
            )
        }
    }
}

/**
 * Window 3: ৫-অক্ষ রাডার ও প্রোফাইল সিঙ্ক (5-Axis Radar & Student 360° Profile)
 * Syncs selected student with Link/Unlink toggle. Maximized renders a 3-column 360° dashboard
 * (Photo & Identity, All-Subject 3-Term Marks, 5-Axis Radar & Attendance) plus scrollable
 * Interests, Strengths, Weaknesses & Improvement Notes below.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RadarProfileSyncWidget(
    schoolId: String,
    student: StudentRecord?,
    profile: StudentCoachingProfile?,
    examConfigs: List<ExamTermConfig>,
    isLinked: Boolean,
    isBangla: Boolean,
    isMaximized: Boolean,
    onToggleLink: () -> Unit,
    onOpenFullProfile: (StudentRecord) -> Unit,
    onEnableSingleStudentSpotlight: (StudentRecord) -> Unit
) {
    if (student == null || profile == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = if (isBangla) "রাডার দেখার জন্য একটি শিক্ষার্থী নির্বাচন করুন।" else "Select a student to view 5-axis radar & profile.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val axes = remember(profile) {
        profile.scorecard5Metrics.map { RadarAxisMetric(it.first, it.second) }
    }
    val classAvgAxes = remember(profile) {
        listOf(
            RadarAxisMetric(profile.scorecard5Metrics.getOrNull(0)?.first ?: "Exam", 70),
            RadarAxisMetric(profile.scorecard5Metrics.getOrNull(1)?.first ?: "Att", 85),
            RadarAxisMetric(profile.scorecard5Metrics.getOrNull(2)?.first ?: "Cont", 68),
            RadarAxisMetric(profile.scorecard5Metrics.getOrNull(3)?.first ?: "Sum", 65),
            RadarAxisMetric(profile.scorecard5Metrics.getOrNull(4)?.first ?: "Co", 50)
        )
    }

    val weaknesses = remember(student, profile) { CommandCenterAnalytics.extractDynamicWeaknesses(student, profile) }
    val strengths = remember(student, profile) { CommandCenterAnalytics.extractDynamicStrengths(student, profile) }
    val notes = remember(student) { CommandCenterAnalytics.extractImprovementNotes(student) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Student Sync Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CommandStudentAvatar(schoolId = schoolId, student = student, sizeDp = if (isMaximized) 48.dp else 38.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = student.primaryName(),
                    style = if (isMaximized) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${ClassLevels.localized(student.classLevel, isBangla)} • ${if (isBangla) "রোল" else "Roll"} ${student.rollNumber.ifBlank { "—" }} • ${profile.overallPct}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = if (isLinked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { onToggleLink() }
                    .testTag("cmd_radar_link_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isLinked) Icons.Rounded.Link else Icons.Rounded.LinkOff,
                        contentDescription = if (isBangla) "সিঙ্ক লিঙ্ক" else "Sync Link",
                        modifier = Modifier.size(16.dp),
                        tint = if (isLinked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (isLinked) {
                            if (isBangla) "সিঙ্ক" else "Linked"
                        } else {
                            if (isBangla) "আনলিঙ্ক" else "Unlinked"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (!isMaximized) {
            PentagonRadarChart(
                axes = axes,
                comparisonAxes = classAvgAxes,
                primaryLabel = student.primaryName(),
                comparisonLabel = if (isBangla) "বেঞ্চমার্ক" else "Benchmark"
            )
            if (weaknesses.isNotEmpty() || strengths.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    strengths.take(2).forEach { s ->
                        Surface(color = SemanticPassGreenContainer, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "✓ $s",
                                style = MaterialTheme.typography.labelSmall,
                                color = SemanticOnPassGreenContainer,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                    weaknesses.take(2).forEach { w ->
                        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "! $w",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        } else {
            // Maximized 3-column 360° dashboard
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Column 1: Photo & Identity
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CommandStudentAvatar(schoolId = schoolId, student = student, sizeDp = 96.dp, maxDimPx = 360)
                        Text(student.primaryName(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        if (student.secondaryName().isNotBlank()) {
                            Text(student.secondaryName(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        }
                        HorizontalDivider()
                        ProfileKeyVal(if (isBangla) "শ্রেণি ও রোল" else "Class & Roll", "${ClassLevels.localized(student.classLevel, isBangla)} • ${student.rollNumber.ifBlank { "—" }}")
                        ProfileKeyVal(if (isBangla) "পিতা" else "Father", student.fatherNameEn.ifBlank { student.customValue("cf_govt_father_name_bn").ifBlank { "—" } })
                        ProfileKeyVal(if (isBangla) "মাতা" else "Mother", student.motherNameEn.ifBlank { student.customValue("cf_govt_mother_name_bn").ifBlank { "—" } })
                        ProfileKeyVal(if (isBangla) "অভিভাবক ফোন" else "Phone", student.guardianPhone.ifBlank { "—" })
                        ProfileKeyVal(if (isBangla) "রক্তের গ্রুপ" else "Blood Group", student.customValue("cf_govt_blood_group").ifBlank { "—" })
                        ProfileKeyVal("UID", student.uniqueStudentId.ifBlank { "—" })
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { onOpenFullProfile(student) },
                                modifier = Modifier.weight(1f).testTag("cmd_360_open_profile")
                            ) {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBangla) "পূর্ণ প্রোফাইল" else "Profile", maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = { onEnableSingleStudentSpotlight(student) },
                            modifier = Modifier.fillMaxWidth().testTag("cmd_360_single_spotlight")
                        ) {
                            Text(if (isBangla) "👤 ৫-উইন্ডো স্পটলাইট" else "👤 5-Window Spotlight", maxLines = 1)
                        }
                    }
                }

                // Column 2: All-Subject 3-Term Marks
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.15f)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isBangla) "৩-প্রান্তিক ফলাফল ও সকল বিষয়" else "3-Term Marks & All Subjects",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            examConfigs.forEachIndexed { idx, ex ->
                                val pct = profile.termPercentages.getOrNull(idx)
                                MetricTile(
                                    label = ex.title.ifBlank { "T${idx + 1}" },
                                    value = pct?.let { "$it%" } ?: "—",
                                    accent = pct?.let { scoreTierColor(it) } ?: MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        HorizontalDivider()
                        profile.subjectMetrics.forEach { sm ->
                            MiniHorizontalBarRow(
                                label = sm.subjectName,
                                pct = sm.avgPct,
                                trailingText = "${sm.avgPct}% (${sm.latestGrade.ifBlank { "-" }})",
                                barColor = scoreTierColor(sm.avgPct)
                            )
                        }
                    }
                }

                // Column 3: 5-Axis Radar & Attendance
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isBangla) "৫-অক্ষ রাডার ও উপস্থিতি" else "5-Axis Radar & Attendance",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        PentagonRadarChart(
                            axes = axes,
                            comparisonAxes = classAvgAxes,
                            primaryLabel = student.primaryName(),
                            comparisonLabel = if (isBangla) "বেঞ্চমার্ক" else "Benchmark"
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MetricTile(
                                label = if (isBangla) "উপস্থিতি" else "Attendance",
                                value = "${profile.attendancePct}%",
                                subtitle = "${student.daysPresent}/${student.totalSchoolDays}",
                                accent = scoreTierColor(profile.attendancePct),
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = if (isBangla) "সামঞ্জস্যতা" else "Consistency",
                                value = "${profile.consistencyScore}%",
                                accent = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Scrollable Interests, Strengths, Weaknesses & Improvement Notes below
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBangla) "আগ্রহ, সবলতা, দুর্বলতা ও উন্নতির মন্তব্য" else "Interests, Strengths, Weaknesses & Improvement Notes",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (student.interestedTalents().isNotEmpty()) {
                        Text(
                            text = (if (isBangla) "আগ্রহ: " else "Interests: ") +
                                student.interestedTalents().joinToString(", ") { CoCurricularCatalog.displayLabel(it, isBangla) },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (strengths.isNotEmpty()) {
                        Text(
                            text = (if (isBangla) "সবলতা: " else "Strengths: ") + strengths.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = SemanticPassGreen
                        )
                    }
                    if (weaknesses.isNotEmpty()) {
                        Text(
                            text = (if (isBangla) "দুর্বলতা: " else "Weaknesses: ") + weaknesses.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (notes.isNotEmpty()) {
                        notes.forEach { n ->
                            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = "• $n",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.fillMaxWidth().padding(8.dp)
                                )
                            }
                        }
                    } else if (weaknesses.isEmpty() && strengths.isEmpty()) {
                        Text(
                            text = if (isBangla) "কোনো অতিরিক্ত মন্তব্য সংরক্ষিত নেই।" else "No additional notes recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProfileKeyVal(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Window 4: সেরা ও মনোযোগ প্রয়োজন শিক্ষার্থী (Merit & Attention 2-Column Split)
 * Compact: Top 5 & Attention 5.
 * Maximized: 2 independent scrollable columns — Left = Top Performers (#1 highest at top),
 * Right = Needs Attention (LOWEST-scoring / MOST URGENT at top with weak subject marks & dynamic weaknesses).
 */
@Composable
fun MeritAttentionSplitWidget(
    schoolId: String,
    data: MeritAttentionSplitData,
    selectedStudentId: String?,
    isBangla: Boolean,
    isMaximized: Boolean,
    onSelectStudent: (StudentRecord) -> Unit
) {
    val topItems = if (isMaximized) data.topAllDesc else data.topAllDesc.take(5)
    val attentionItems = if (isMaximized) data.attentionAllUrgentFirst else data.attentionAllUrgentFirst.take(5)

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Left column: Top Performers (#1 highest score at top)
        Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(
                color = SemanticPassGreenContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = SemanticOnPassGreenContainer, modifier = Modifier.size(16.dp))
                    Text(
                        text = if (isBangla) "সেরা শিক্ষার্থী (${data.topAllDesc.size})" else "Top Performers (${data.topAllDesc.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = SemanticOnPassGreenContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (topItems.isEmpty()) {
                Text(
                    text = if (isBangla) "এখনো মেধা তালিকা তৈরি হয়নি।" else "No ranked scores yet.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(topItems, key = { "top_${it.student.id}" }) { entry ->
                        MeritAttentionRowCard(
                            schoolId = schoolId,
                            entry = entry,
                            isAttention = false,
                            isSelected = entry.student.id == selectedStudentId,
                            isBangla = isBangla,
                            showDetails = isMaximized,
                            onClick = { onSelectStudent(entry.student) }
                        )
                    }
                }
            }
        }

        // Right column: Needs Attention (lowest-scoring / most urgent strictly at top)
        Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(16.dp))
                    Text(
                        text = if (isBangla) "মনোযোগ প্রয়োজন (${data.attentionAllUrgentFirst.size})" else "Needs Attention (${data.attentionAllUrgentFirst.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (attentionItems.isEmpty()) {
                Text(
                    text = if (isBangla) "কোনো ঝুঁকিপূর্ণ শিক্ষার্থী নেই!" else "No urgent attention alerts!",
                    style = MaterialTheme.typography.labelSmall,
                    color = SemanticPassGreen
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(attentionItems, key = { "att_${it.student.id}" }) { entry ->
                        MeritAttentionRowCard(
                            schoolId = schoolId,
                            entry = entry,
                            isAttention = true,
                            isSelected = entry.student.id == selectedStudentId,
                            isBangla = isBangla,
                            showDetails = isMaximized,
                            onClick = { onSelectStudent(entry.student) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MeritAttentionRowCard(
    schoolId: String,
    entry: MeritAttentionEntry,
    isAttention: Boolean,
    isSelected: Boolean,
    isBangla: Boolean,
    showDetails: Boolean,
    onClick: () -> Unit
) {
    val badgeBg = if (isAttention) MaterialTheme.colorScheme.error else SemanticPassGreen
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(color = badgeBg, shape = CircleShape, modifier = Modifier.size(22.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isAttention) "!" else "#${entry.rank}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
                if (showDetails) {
                    CommandStudentAvatar(schoolId = schoolId, student = entry.student, sizeDp = 28.dp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.student.primaryName(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${ClassLevels.localized(entry.student.classLevel, isBangla)} • ${if (isBangla) "রোল" else "R"}${entry.student.rollNumber.ifBlank { "—" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Text(
                    text = "${entry.primaryScorePct}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = if (isAttention) MaterialTheme.colorScheme.error else SemanticPassGreen
                )
            }
            if (isAttention && (showDetails || entry.weakSubjectsSummary.isNotBlank())) {
                val detail = buildString {
                    if (entry.weakSubjectsSummary.isNotBlank()) append(entry.weakSubjectsSummary)
                    if (showDetails && entry.dynamicWeaknesses.isNotEmpty()) {
                        if (isNotEmpty()) append(" • ")
                        append(entry.dynamicWeaknesses.take(2).joinToString(", "))
                    }
                    if (entry.profile.totalFailures > 0) {
                        if (isNotEmpty()) append(" • ")
                        append("F:${entry.profile.totalFailures}")
                    }
                    if (entry.profile.totalAbsents > 0) {
                        if (isNotEmpty()) append(" • ")
                        append("ABS:${entry.profile.totalAbsents}")
                    }
                }
                if (detail.isNotBlank()) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = if (showDetails) 2 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (!isAttention && showDetails) {
                Text(
                    text = if (isBangla) "উপস্থিতি ${entry.profile.attendancePct}% • ধারাবাহিকতা ${entry.profile.consistencyScore}%"
                    else "Att ${entry.profile.attendancePct}% • Consistency ${entry.profile.consistencyScore}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Window 5: ডাইনামিক সহশিক্ষাক্রমিক কার্যক্রম (Dynamic Co-Curricular Matrix)
 * Surfaces all 10 mandatory core activities PLUS dynamically discovered activities/interests/weaknesses.
 * Active items marked Green ✓, inactive items marked Red ✗.
 */
@Composable
fun CoCurricularMatrixWidget(
    rows: List<CoCurricularActivityRow>,
    selectedStudent: StudentRecord?,
    allStudents: List<StudentRecord>,
    profilesById: Map<String, StudentCoachingProfile>,
    isBangla: Boolean,
    isMaximized: Boolean
) {
    val studentChecks = remember(selectedStudent, allStudents, profilesById) {
        if (selectedStudent != null) {
            CommandCenterAnalytics.evaluateStudentCoCurricularChecks(
                student = selectedStudent,
                profile = profilesById[selectedStudent.id],
                allStudents = allStudents
            )
        } else emptyList()
    }

    if (!isMaximized) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (selectedStudent != null) {
                item {
                    Text(
                        text = if (isBangla) "সক্রিয়/নিষ্ক্রিয়: ${selectedStudent.primaryName()}" else "Checks: ${selectedStudent.primaryName()}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(studentChecks.take(10), key = { "stu_cc_${it.id}" }) { chk ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (chk.isActive) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                            contentDescription = if (chk.isActive) "Active" else "Inactive",
                            tint = if (chk.isActive) SemanticPassGreen else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isBangla) chk.labelBn else chk.labelEn,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (chk.isActive) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (chk.isActive) "✓" else "✗",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (chk.isActive) SemanticPassGreen else MaterialTheme.colorScheme.error
                        )
                    }
                }
            } else {
                items(rows.take(10), key = { "sch_cc_${it.id}" }) { row ->
                    CoCurricularSchoolRow(row = row, isBangla = isBangla)
                }
            }
        }
    } else {
        // Maximized: 2-column view with full school matrix on left & selected student ✓/✗ checks on right
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1.15f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isBangla) "বিদ্যালয়ব্যাপী ১০টি মূল ও ডাইনামিক কার্যক্রম (${rows.size})" else "School-Wide 10 Core & Dynamic Matrix (${rows.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(rows, key = { "max_sch_cc_${it.id}" }) { row ->
                        CoCurricularSchoolRow(row = row, isBangla = isBangla)
                    }
                }
            }
            Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (selectedStudent != null) {
                        if (isBangla) "${selectedStudent.primaryName()} — ✓ / ✗ চেকলিস্ট" else "${selectedStudent.primaryName()} — ✓ / ✗ Checklist"
                    } else {
                        if (isBangla) "শিক্ষার্থী চেকলিস্ট" else "Student Checklist"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (selectedStudent == null) {
                    Text(
                        text = if (isBangla) "চেকলিস্ট দেখতে যেকোনো শিক্ষার্থী নির্বাচন করুন।" else "Select a student to inspect ✓/✗ checklist.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(studentChecks, key = { "max_stu_cc_${it.id}" }) { chk ->
                            Surface(
                                color = if (chk.isActive) SemanticPassGreenContainer.copy(alpha = 0.7f)
                                else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (chk.isActive) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                                        contentDescription = if (chk.isActive) "Active" else "Inactive",
                                        tint = if (chk.isActive) SemanticPassGreen else MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isBangla) chk.labelBn else chk.labelEn,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (chk.detailText.isNotBlank()) {
                                            Text(
                                                text = chk.detailText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (chk.isActive) "✓" else "✗",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (chk.isActive) SemanticPassGreen else MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoCurricularSchoolRow(row: CoCurricularActivityRow, isBangla: Boolean) {
    val total = (row.activeCount + row.inactiveCount).coerceAtLeast(1)
    val pct = ((row.activeCount * 100f) / total).toInt()
    val tint = when {
        row.category == "WEAKNESS" -> SemanticWarningAmber
        row.activeCount > 0 -> SemanticPassGreen
        else -> MaterialTheme.colorScheme.error
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isBangla) row.labelBn else row.labelEn,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (row.isCoreActivity) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "✓ ${row.activeCount}   ✗ ${row.inactiveCount}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = tint
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(4.dp))
                        .background(tint)
                )
            }
        }
    }
}
