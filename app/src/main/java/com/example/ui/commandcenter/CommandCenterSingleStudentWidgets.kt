package com.example.ui.commandcenter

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
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceCodes
import com.example.data.model.AttendanceLog
import com.example.data.model.ClassLevels
import com.example.data.model.CoCurricularCatalog
import com.example.data.model.CommandCenterAnalytics
import com.example.data.model.ExamTermConfig
import com.example.data.model.SingleStudentWindowType
import com.example.data.model.StudentCoachingProfile
import com.example.data.model.StudentRecord
import com.example.ui.components.PentagonRadarChart
import com.example.ui.components.RadarAxisMetric
import com.example.ui.components.scoreTierColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SemanticOnPassGreenContainer
import com.example.ui.theme.SemanticPassGreen
import com.example.ui.theme.SemanticPassGreenContainer
import com.example.ui.theme.SemanticWarningAmber

/**
 * Renders each of the 5 dedicated windows when **Single-Student Spotlight Mode** is active.
 */
@Composable
fun SingleStudentSpotlightWindowContent(
    windowType: SingleStudentWindowType,
    schoolId: String,
    student: StudentRecord?,
    profile: StudentCoachingProfile?,
    allStudents: List<StudentRecord>,
    attendanceLogs: List<AttendanceLog>,
    examConfigs: List<ExamTermConfig>,
    isBangla: Boolean,
    isMaximized: Boolean,
    onOpenFullProfile: (StudentRecord) -> Unit
) {
    if (student == null || profile == null) {
        Text(
            text = if (isBangla) "উপরের বার থেকে একটি শিক্ষার্থী নির্বাচন করুন।" else "Pick a student from the top bar.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    when (windowType) {
        SingleStudentWindowType.PROFILE_FAMILY -> SingleStudentProfileFamilyPane(
            schoolId = schoolId,
            student = student,
            isBangla = isBangla,
            isMaximized = isMaximized,
            onOpenFullProfile = onOpenFullProfile
        )

        SingleStudentWindowType.COCURRICULAR_STRENGTHS -> SingleStudentCoCurricularPane(
            student = student,
            profile = profile,
            allStudents = allStudents,
            isBangla = isBangla
        )

        SingleStudentWindowType.ATTENDANCE_BREAKDOWN -> SingleStudentAttendancePane(
            student = student,
            profile = profile,
            attendanceLogs = attendanceLogs,
            isBangla = isBangla
        )

        SingleStudentWindowType.TERMS_AND_RADAR -> SingleStudentTermsRadarPane(
            profile = profile,
            examConfigs = examConfigs,
            isBangla = isBangla
        )

        SingleStudentWindowType.WEAKNESSES_ACTION_PLAN -> SingleStudentWeaknessesPane(
            student = student,
            profile = profile,
            isBangla = isBangla
        )
    }
}

@Composable
private fun SingleStudentProfileFamilyPane(
    schoolId: String,
    student: StudentRecord,
    isBangla: Boolean,
    isMaximized: Boolean,
    onOpenFullProfile: (StudentRecord) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CommandStudentAvatar(schoolId = schoolId, student = student, sizeDp = if (isMaximized) 84.dp else 56.dp, maxDimPx = if (isMaximized) 320 else 180)
            Column(modifier = Modifier.weight(1f)) {
                Text(student.primaryName(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (student.secondaryName().isNotBlank()) {
                    Text(student.secondaryName(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                Text(
                    "${ClassLevels.localized(student.classLevel, isBangla)} • ${if (isBangla) "রোল" else "Roll"} ${student.rollNumber.ifBlank { "—" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        HorizontalDivider()
        ProfileKeyVal(if (isBangla) "শিফট" else "Shift", if (CommandCenterAnalytics.isFirstShiftClass(student.classLevel)) (if (isBangla) "১ম শিফট" else "1st Shift") else (if (isBangla) "২য় শিফট" else "2nd Shift"))
        ProfileKeyVal(if (isBangla) "পিতা" else "Father", student.fatherNameEn.ifBlank { student.customValue("cf_govt_father_name_bn").ifBlank { "—" } })
        ProfileKeyVal(if (isBangla) "মাতা" else "Mother", student.motherNameEn.ifBlank { student.customValue("cf_govt_mother_name_bn").ifBlank { "—" } })
        ProfileKeyVal(if (isBangla) "অভিভাবক ফোন" else "Phone", student.guardianPhone.ifBlank { "—" })
        ProfileKeyVal(if (isBangla) "জন্মনিবন্ধন (BRN)" else "BRN", student.customValue("cf_govt_brn").ifBlank { "—" })
        ProfileKeyVal(if (isBangla) "রক্তের গ্রুপ" else "Blood Group", student.customValue("cf_govt_blood_group").ifBlank { "—" })
        ProfileKeyVal("MFS / UID", "${student.customValue("cf_govt_mfs_number").ifBlank { "—" }} / ${student.uniqueStudentId.ifBlank { "—" }}")
        Button(onClick = { onOpenFullProfile(student) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(if (isBangla) " পূর্ণ প্রোফাইল খুলুন" else " Open Full Profile")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SingleStudentCoCurricularPane(
    student: StudentRecord,
    profile: StudentCoachingProfile,
    allStudents: List<StudentRecord>,
    isBangla: Boolean
) {
    val checks = remember(student, profile, allStudents) {
        CommandCenterAnalytics.evaluateStudentCoCurricularChecks(student, profile, allStudents)
    }
    val strengths = remember(student, profile) {
        CommandCenterAnalytics.extractDynamicStrengths(student, profile)
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (student.interestedTalents().isNotEmpty() || strengths.isNotEmpty()) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    student.interestedTalents().forEach { t ->
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(8.dp)) {
                            Text(CoCurricularCatalog.displayLabel(t, isBangla), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                        }
                    }
                    strengths.forEach { s ->
                        Surface(color = SemanticPassGreenContainer, shape = RoundedCornerShape(8.dp)) {
                            Text("★ $s", style = MaterialTheme.typography.labelSmall, color = SemanticOnPassGreenContainer, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                        }
                    }
                }
            }
        }
        items(checks, key = { "ss_cc_${it.id}" }) { chk ->
            Surface(
                color = if (chk.isActive) SemanticPassGreenContainer.copy(alpha = 0.7f)
                else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (chk.isActive) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                        contentDescription = if (chk.isActive) "Active" else "Inactive",
                        tint = if (chk.isActive) SemanticPassGreen else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(if (isBangla) chk.labelBn else chk.labelEn, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (chk.isActive) "✓" else "✗", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (chk.isActive) SemanticPassGreen else MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun SingleStudentAttendancePane(
    student: StudentRecord,
    profile: StudentCoachingProfile,
    attendanceLogs: List<AttendanceLog>,
    isBangla: Boolean
) {
    val recentLogs = remember(attendanceLogs, student.id) {
        attendanceLogs.mapNotNull { log ->
            val st = log.statuses[student.id] ?: return@mapNotNull null
            Triple(log.dateKey, st, log.markedByName)
        }.sortedByDescending { it.first }.take(20)
    }
    val absentDays = (student.totalSchoolDays - student.daysPresent).coerceAtLeast(0L)

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricTile(if (isBangla) "উপস্থিতি %" else "Att %", "${profile.attendancePct}%", scoreTierColor(profile.attendancePct), modifier = Modifier.weight(1f))
                MetricTile(if (isBangla) "উপস্থিত" else "Present", student.daysPresent.toString(), SemanticPassGreen, modifier = Modifier.weight(1f))
                MetricTile(if (isBangla) "অনুপস্থিত" else "Absent", absentDays.toString(), MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
            }
        }
        if (recentLogs.isEmpty()) {
            item {
                Text(
                    text = if (isBangla) "দৈনিক হাজিরা লগ পাওয়া যায়নি।" else "No daily attendance logs found yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(recentLogs, key = { "ss_att_${it.first}" }) { (dateKey, st, marker) ->
                val color = when (st) {
                    AttendanceCodes.PRESENT -> SemanticPassGreen
                    AttendanceCodes.ABSENT -> MaterialTheme.colorScheme.error
                    else -> SemanticWarningAmber
                }
                val label = when (st) {
                    AttendanceCodes.PRESENT -> if (isBangla) "উপস্থিত (P)" else "Present (P)"
                    AttendanceCodes.ABSENT -> if (isBangla) "অনুপস্থিত (A)" else "Absent (A)"
                    else -> if (isBangla) "ছুটি (L)" else "Leave (L)"
                }
                Surface(color = color.copy(alpha = 0.1f), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(dateKey, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
                        Text(label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
                        Text(marker.take(12), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun SingleStudentTermsRadarPane(
    profile: StudentCoachingProfile,
    examConfigs: List<ExamTermConfig>,
    isBangla: Boolean
) {
    val axes = remember(profile) { profile.scorecard5Metrics.map { RadarAxisMetric(it.first, it.second) } }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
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
        PentagonRadarChart(
            axes = axes,
            primaryLabel = profile.student.primaryName()
        )
        profile.subjectMetrics.forEach { sm ->
            MiniHorizontalBarRow(
                label = sm.subjectName,
                pct = sm.avgPct,
                trailingText = "${sm.avgPct}%",
                barColor = scoreTierColor(sm.avgPct)
            )
        }
    }
}

@Composable
private fun SingleStudentWeaknessesPane(
    student: StudentRecord,
    profile: StudentCoachingProfile,
    isBangla: Boolean
) {
    val weaknesses = remember(student, profile) { CommandCenterAnalytics.extractDynamicWeaknesses(student, profile) }
    val notes = remember(student) { CommandCenterAnalytics.extractImprovementNotes(student) }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Text(
                text = if (isBangla) "চিহ্নিত দুর্বলতা (${weaknesses.size})" else "Identified Weaknesses (${weaknesses.size})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
        }
        if (weaknesses.isEmpty()) {
            item {
                Text(
                    text = if (isBangla) "কোনো বিশেষ দুর্বলতা চিহ্নিত হয়নি।" else "No specific weaknesses flagged.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SemanticPassGreen
                )
            }
        } else {
            items(weaknesses, key = { "ss_wk_$it" }) { wk ->
                Surface(color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("! $wk", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(8.dp))
                }
            }
        }

        if (notes.isNotEmpty()) {
            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Text(
                    text = if (isBangla) "শিক্ষকের উন্নতি মন্তব্য" else "Improvement Notes",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(notes, key = { "ss_nt_$it" }) { n ->
                Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("• $n", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                }
            }
        }

        if (profile.actionPlan.isNotEmpty()) {
            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Text(
                    text = if (isBangla) "প্রস্তাবিত কর্মপরিকল্পনা" else "Recommended Action Plan",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(profile.actionPlan, key = { "ss_ap_${it.titleEn}" }) { plan ->
                Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(plan.title(isBangla), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Text(plan.detail(isBangla), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
