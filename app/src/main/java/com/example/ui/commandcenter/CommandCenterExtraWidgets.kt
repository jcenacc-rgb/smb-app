package com.example.ui.commandcenter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassLevels
import com.example.data.model.CoCurricularCatalog
import com.example.data.model.CommandCenterAnalytics
import com.example.data.model.CustomWindowDefinition
import com.example.data.model.CustomWindowViewMode
import com.example.data.model.SchoolOverviewMetrics
import com.example.data.model.SchoolTeacherMember
import com.example.data.model.StudentCoachingProfile
import com.example.data.model.StudentRecord
import com.example.ui.components.scoreTierColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SemanticIronGold
import com.example.ui.theme.SemanticPassGreen
import com.example.ui.theme.SemanticWarningAmber

@Composable
fun AttendancePulseWidget(
    schoolId: String,
    metrics: SchoolOverviewMetrics,
    students: List<StudentRecord>,
    isBangla: Boolean,
    onSelectStudent: (StudentRecord) -> Unit
) {
    val lowAttendance = remember(students) {
        students.filter { it.totalSchoolDays > 0L && it.attendancePercentage() < 80 }
            .sortedBy { it.attendancePercentage() }
            .take(25)
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricTile(
                    label = if (isBangla) "গড় উপস্থিতি" else "School Avg",
                    value = "${metrics.overallAttendancePct}%",
                    accent = scoreTierColor(metrics.overallAttendancePct),
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = if (isBangla) "কম হাজিরা (<৮০%)" else "Low (<80%)",
                    value = lowAttendance.size.toString(),
                    accent = if (lowAttendance.isEmpty()) SemanticPassGreen else MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        items(metrics.classStats, key = { "att_cls_${it.classLevel}" }) { cs ->
            MiniHorizontalBarRow(
                label = ClassLevels.localized(cs.classLevel, isBangla),
                pct = cs.attendanceAvgPct,
                trailingText = "${cs.attendanceAvgPct}%",
                barColor = scoreTierColor(cs.attendanceAvgPct)
            )
        }
        if (lowAttendance.isNotEmpty()) {
            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Text(
                    text = if (isBangla) "অনুপস্থিতি ঝুঁকিপূর্ণ তালিকা" else "Low Attendance List",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
            }
            items(lowAttendance, key = { "low_att_${it.id}" }) { stu ->
                SimpleStudentScoreRow(
                    schoolId = schoolId,
                    student = stu,
                    trailing = "${stu.attendancePercentage()}%",
                    subtitle = "${stu.daysPresent}/${stu.totalSchoolDays} • ${ClassLevels.localized(stu.classLevel, isBangla)}",
                    accent = MaterialTheme.colorScheme.error,
                    onClick = { onSelectStudent(stu) }
                )
            }
        }
    }
}

@Composable
fun TermTrendTrackerWidget(
    metrics: SchoolOverviewMetrics,
    isBangla: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (isBangla) "১ম–৩য় প্রান্তিক তুলনামূলক অগ্রগতি" else "Term 1–3 Progress Comparison",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
        metrics.termAverages.forEachIndexed { idx, (label, avg) ->
            MetricTile(
                label = label.ifBlank { "Term ${idx + 1}" },
                value = avg?.let { "$it%" } ?: "—",
                accent = avg?.let { scoreTierColor(it) } ?: MaterialTheme.colorScheme.outline,
                modifier = Modifier.fillMaxWidth()
            )
            MiniHorizontalBarRow(
                label = "T${idx + 1}",
                pct = avg ?: 0,
                trailingText = avg?.let { "$it%" } ?: "—",
                barColor = avg?.let { scoreTierColor(it) } ?: MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
fun StipendScholarshipHubWidget(
    schoolId: String,
    metrics: SchoolOverviewMetrics,
    students: List<StudentRecord>,
    year: Int,
    isBangla: Boolean,
    onSelectStudent: (StudentRecord) -> Unit
) {
    val stipendReady = remember(students) {
        students.filter { it.customValue("cf_govt_mfs_number").isNotBlank() }.take(30)
    }
    val scholars = remember(students, year) {
        students.filter { it.isScholarshipSelected(year) || it.scholarshipCandidateOverride(year) == true }
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricTile(
                    label = if (isBangla) "উপবৃত্তি যোগ্য" else "Stipend",
                    value = metrics.stipendEligibleCount.toString(),
                    accent = SemanticPassGreen,
                    subtitle = if (isBangla) "তথ্য পূর্ণ ${metrics.stipendDataReadyCount}" else "Ready ${metrics.stipendDataReadyCount}",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = if (isBangla) "বৃত্তিপ্রাপ্ত" else "Scholars",
                    value = metrics.scholarshipAwardedCount.toString(),
                    accent = SemanticIronGold,
                    subtitle = if (isBangla) "প্রার্থী ${metrics.scholarshipCandidateCount}" else "Cand ${metrics.scholarshipCandidateCount}",
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (scholars.isNotEmpty()) {
            item {
                Text(
                    text = if (isBangla) "বৃত্তি শিক্ষার্থী" else "Scholarship Students",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = SemanticIronGold
                )
            }
            items(scholars, key = { "sch_${it.id}" }) { stu ->
                SimpleStudentScoreRow(
                    schoolId = schoolId,
                    student = stu,
                    trailing = if (stu.isScholarshipSelected(year)) "★" else "•",
                    subtitle = ClassLevels.localized(stu.classLevel, isBangla),
                    accent = SemanticIronGold,
                    onClick = { onSelectStudent(stu) }
                )
            }
        }
        item {
            Text(
                text = if (isBangla) "MFS উপবৃত্তি তথ্যযুক্ত (${stipendReady.size})" else "MFS Ready Students (${stipendReady.size})",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
        items(stipendReady, key = { "st_${it.id}" }) { stu ->
            SimpleStudentScoreRow(
                schoolId = schoolId,
                student = stu,
                trailing = "${stu.attendancePercentage()}%",
                subtitle = "${ClassLevels.localized(stu.classLevel, isBangla)} • ${stu.customValue("cf_govt_mfs_number")}",
                accent = SemanticPassGreen,
                onClick = { onSelectStudent(stu) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BloodGroupDirectoryWidget(
    schoolId: String,
    students: List<StudentRecord>,
    isBangla: Boolean,
    onSelectStudent: (StudentRecord) -> Unit
) {
    val grouped = remember(students) {
        students.mapNotNull { stu ->
            val bg = stu.customValue("cf_govt_blood_group").trim().uppercase()
            if (bg.isBlank()) null else bg to stu
        }.groupBy({ it.first }, { it.second })
            .toList()
            .sortedByDescending { it.second.size }
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                grouped.forEach { (bg, list) ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Bloodtype, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.error)
                            Text(
                                text = "$bg (${list.size})",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
        if (grouped.isEmpty()) {
            item {
                Text(
                    text = if (isBangla) "কোনো রক্তের গ্রুপ এখনো সংরক্ষিত নেই।" else "No blood groups recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            grouped.forEach { (bg, list) ->
                items(list.take(10), key = { "bg_${bg}_${it.id}" }) { stu ->
                    SimpleStudentScoreRow(
                        schoolId = schoolId,
                        student = stu,
                        trailing = bg,
                        subtitle = "${ClassLevels.localized(stu.classLevel, isBangla)} • ${stu.guardianPhone.ifBlank { "—" }}",
                        accent = MaterialTheme.colorScheme.error,
                        onClick = { onSelectStudent(stu) }
                    )
                }
            }
        }
    }
}

@Composable
fun RiskAlertRadarWidget(
    schoolId: String,
    profilesById: Map<String, StudentCoachingProfile>,
    students: List<StudentRecord>,
    isBangla: Boolean,
    onSelectStudent: (StudentRecord) -> Unit
) {
    val risky = remember(students, profilesById) {
        students.mapNotNull { profilesById[it.id] }
            .filter { it.totalFailures > 0 || it.totalAbsents > 0 || (it.student.totalSchoolDays > 0 && it.attendancePct < 75) }
            .sortedByDescending { it.riskScore }
            .take(30)
    }
    if (risky.isEmpty()) {
        Text(
            text = if (isBangla) "কোনো জরুরি ঝুঁকি সতর্কতা নেই!" else "No urgent academic or attendance alerts!",
            style = MaterialTheme.typography.bodySmall,
            color = SemanticPassGreen
        )
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(risky, key = { "risk_${it.student.id}" }) { prof ->
            SimpleStudentScoreRow(
                schoolId = schoolId,
                student = prof.student,
                trailing = "F:${prof.totalFailures} A:${prof.totalAbsents}",
                subtitle = prof.riskReasons(isBangla).take(2).joinToString(" • ").ifBlank { "${prof.overallPct}%" },
                accent = MaterialTheme.colorScheme.error,
                onClick = { onSelectStudent(prof.student) }
            )
        }
    }
}

@Composable
fun TalentInterestMapWidget(
    students: List<StudentRecord>,
    isBangla: Boolean
) {
    val ranking = remember(students) {
        val counts = LinkedHashMap<String, Int>()
        students.forEach { stu ->
            (stu.skilledTalents() + stu.interestedTalents() + stu.customTalents()).distinct().forEach { tag ->
                val clean = tag.trim()
                if (clean.isNotBlank()) counts[clean] = (counts[clean] ?: 0) + 1
            }
        }
        counts.entries.sortedByDescending { it.value }.take(20)
    }
    val maxCount = (ranking.firstOrNull()?.value ?: 1).coerceAtLeast(1)
    if (ranking.isEmpty()) {
        Text(
            text = if (isBangla) "এখনো কোনো প্রতিভা বা আগ্রহ ট্যাগ নেই।" else "No talent or interest tags recorded yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        items(ranking, key = { "tal_${it.key}" }) { (tag, count) ->
            MiniHorizontalBarRow(
                label = CoCurricularCatalog.displayLabel(tag, isBangla),
                pct = ((count * 100f) / maxCount).toInt(),
                trailingText = count.toString(),
                barColor = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun TeacherStaffRosterWidget(
    teachers: List<SchoolTeacherMember>,
    isBangla: Boolean
) {
    if (teachers.isEmpty()) {
        Text(
            text = if (isBangla) "শিক্ষক তালিকা পাওয়া যায়নি।" else "No teacher roster found.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(teachers, key = { "tch_${it.deviceId}_${it.phoneNumber}" }) { tch ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tch.effectiveDisplayName(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = buildString {
                                append(tch.designation.ifBlank { tch.role })
                                if (tch.classTeacherOf.isNotBlank()) append(" • ${ClassLevels.localized(tch.classTeacherOf, isBangla)}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    if (tch.phoneNumber.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(13.dp), tint = SemanticPassGreen)
                            Text(tch.phoneNumber, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomFilterWindowWidget(
    schoolId: String,
    definition: CustomWindowDefinition,
    students: List<StudentRecord>,
    profilesById: Map<String, StudentCoachingProfile>,
    isBangla: Boolean,
    onSelectStudent: (StudentRecord) -> Unit
) {
    val matches = remember(definition, students, profilesById) {
        CommandCenterAnalytics.filterStudentsForCustomWindow(definition, students, profilesById)
    }
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val summary = buildString {
            append(if (definition.filterClass.isBlank()) (if (isBangla) "সকল শ্রেণি" else "All") else ClassLevels.localized(definition.filterClass, isBangla))
            if (definition.filterSubject.isNotBlank()) append(" • ${definition.filterSubject}")
            append(" • ${definition.minMarksPct}-${definition.maxMarksPct}%")
            if (definition.stipendOnly) append(if (isBangla) " • উপবৃত্তি" else " • Stipend")
            if (definition.bloodGroupFilter.isNotBlank()) append(" • ${definition.bloodGroupFilter}")
            if (definition.interestKeyword.isNotBlank()) append(" • \"${definition.interestKeyword}\"")
        }
        Surface(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f), shape = RoundedCornerShape(8.dp)) {
            Text(
                text = "$summary  (${matches.size})",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (matches.isEmpty()) {
            Text(
                text = if (isBangla) "এই ফিল্টারে কোনো শিক্ষার্থী মেলেনি।" else "No students matched this filter.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                items(matches, key = { "cust_${definition.id}_${it.student.id}" }) { row ->
                    if (definition.viewMode == CustomWindowViewMode.BAR_CHART) {
                        MiniHorizontalBarRow(
                            label = row.student.primaryName(),
                            pct = row.scorePct,
                            trailingText = "${row.scorePct}%",
                            barColor = scoreTierColor(row.scorePct),
                            onClick = { onSelectStudent(row.student) }
                        )
                    } else {
                        SimpleStudentScoreRow(
                            schoolId = schoolId,
                            student = row.student,
                            trailing = "${row.scorePct}%",
                            subtitle = "${row.subtitle} • Att ${row.attendancePct}%",
                            accent = scoreTierColor(row.scorePct),
                            onClick = { onSelectStudent(row.student) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SimpleStudentScoreRow(
    schoolId: String,
    student: StudentRecord,
    trailing: String,
    subtitle: String,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CommandStudentAvatar(schoolId = schoolId, student = student, sizeDp = 30.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(student.primaryName(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
        }
    }
}
