package com.example.ui.screens.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.firebase.ChildAttendanceRecord
import com.example.data.model.AttendanceCodes
import com.example.data.model.StudentRecord
import com.example.ui.components.GuardianEmptyStateCard
import com.example.ui.components.GuardianSectionCard
import com.example.ui.components.semanticAttendanceColor
import com.example.ui.theme.SemanticPassGreen
import com.example.ui.theme.SemanticPassGreenContainer
import com.example.ui.theme.SemanticWarningAmber
import com.example.ui.theme.SemanticWarningAmberContainer
import kotlin.math.roundToInt

@Composable
fun GuardianAttendanceSection(
    selectedChild: StudentRecord?,
    attendanceRecords: List<ChildAttendanceRecord>,
    stipendThresholdPct: Int,
    isBangla: Boolean
) {
    if (selectedChild == null) {
        GuardianEmptyStateCard(
            icon = Icons.Rounded.EventAvailable,
            title = if (isBangla) "শিক্ষার্থী নির্বাচিত নয়" else "No Child Selected",
            subtitle = if (isBangla) "উপস্থিতি দেখতে অনুগ্রহ করে একজন শিক্ষার্থী নির্বাচন করুন।" else "Select a child to view attendance records.",
            modifier = Modifier.padding(16.dp)
        )
        return
    }

    val totalDays = selectedChild.totalSchoolDays
    val presentDays = selectedChild.daysPresent
    val absentDays = (totalDays - presentDays).coerceAtLeast(0L)
    val attPct = selectedChild.attendancePercentage()
    val stipendMet = totalDays == 0L || attPct >= stipendThresholdPct

    val monthlyGroups = remember(attendanceRecords) {
        attendanceRecords
            .groupBy { it.monthKey.ifBlank { it.dateKey.take(7) } }
            .entries
            .sortedByDescending { it.key }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("guardian_attendance_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Summary Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (isBangla) "বাৎসরিক উপস্থিতির হার" else "Overall Attendance Rate",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${selectedChild.primaryName()} • ${selectedChild.academicYear}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (totalDays > 0) "$attPct%" else "—",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (totalDays > 0) semanticAttendanceColor(attPct) else MaterialTheme.colorScheme.primary
                        )
                    }

                    if (totalDays > 0) {
                        LinearProgressIndicator(
                            progress = { (attPct / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = semanticAttendanceColor(attPct),
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AttendanceStatTile(
                            label = if (isBangla) "মোট কর্মদিবস" else "Working Days",
                            value = totalDays.toString(),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        AttendanceStatTile(
                            label = if (isBangla) "উপস্থিত" else "Present",
                            value = presentDays.toString(),
                            color = SemanticPassGreen,
                            modifier = Modifier.weight(1f)
                        )
                        AttendanceStatTile(
                            label = if (isBangla) "অনুপস্থিত" else "Absent",
                            value = absentDays.toString(),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (stipendMet) SemanticPassGreenContainer else MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (totalDays == 0L) {
                                if (isBangla) "শ্রেণি শিক্ষক দৈনিক হাজিরা গ্রহণ করলে পরিসংখ্যান স্বয়ংক্রিয়ভাবে যুক্ত হবে।"
                                else "Statistics will update once daily attendance is marked."
                            } else if (stipendMet) {
                                if (isBangla) "উপবৃত্তির ন্যূনতম $stipendThresholdPct% উপস্থিতির শর্ত পূরণ হয়েছে।"
                                else "Meets the $stipendThresholdPct% minimum stipend attendance requirement."
                            } else {
                                if (isBangla) "সতর্কতা: উপস্থিতি $stipendThresholdPct% এর নিচে রয়েছে — নিয়মিত বিদ্যালয়ে পাঠান।"
                                else "Alert: Attendance is below the $stipendThresholdPct% stipend threshold."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = if (stipendMet) Color(0xFF065F46) else MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // Monthly Summary
        if (monthlyGroups.isNotEmpty()) {
            item {
                GuardianSectionCard(
                    title = if (isBangla) "মাসিক উপস্থিতি সারসংক্ষেপ" else "Monthly Attendance Breakdown",
                    icon = Icons.Rounded.CalendarMonth
                ) {
                    monthlyGroups.forEachIndexed { idx, (monthKey, list) ->
                        val pCount = list.count { it.statusCode == AttendanceCodes.PRESENT }
                        val aCount = list.count { it.statusCode == AttendanceCodes.ABSENT }
                        val lCount = list.count { it.statusCode == AttendanceCodes.LEAVE }
                        val pct = ((pCount * 100.0) / list.size.coerceAtLeast(1)).roundToInt()

                        if (idx > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = monthKey,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isBangla) {
                                        "উপস্থিত $pCount • অনুপস্থিত $aCount • ছুটি $lCount"
                                    } else {
                                        "Present $pCount • Absent $aCount • Leave $lCount"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = semanticAttendanceColor(pct).copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = semanticAttendanceColor(pct),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = if (isBangla) "সাম্প্রতিক দৈনিক হাজিরা (${attendanceRecords.size})" else "Recent Daily Logs (${attendanceRecords.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            items(attendanceRecords.take(45), key = { it.dateKey }) { rec ->
                DailyAttendanceRowCard(record = rec, isBangla = isBangla)
            }
        } else {
            item {
                GuardianEmptyStateCard(
                    icon = Icons.Rounded.EventAvailable,
                    title = if (isBangla) "দৈনিক হাজিরার লগ এখনো পাওয়া যায়নি" else "No Daily Attendance Logs Yet",
                    subtitle = if (isBangla) "শ্রেণি শিক্ষক ডিজিটাল হাজিরা নিলে তারিখ অনুযায়ী বিবরণ এখানে দেখা যাবে।"
                    else "Daily logs will appear here once recorded by the class teacher."
                )
            }
        }
    }
}

@Composable
private fun AttendanceStatTile(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DailyAttendanceRowCard(
    record: ChildAttendanceRecord,
    isBangla: Boolean
) {
    val (label, bg, fg) = when (record.statusCode) {
        AttendanceCodes.PRESENT -> Triple(
            if (isBangla) "উপস্থিত" else "Present",
            SemanticPassGreenContainer,
            SemanticPassGreen
        )
        AttendanceCodes.LEAVE -> Triple(
            if (isBangla) "ছুটি" else "Leave",
            SemanticWarningAmberContainer,
            SemanticWarningAmber
        )
        else -> Triple(
            if (isBangla) "অনুপস্থিত" else "Absent",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.error
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = record.dateKey,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                if (record.markedByName.isNotBlank()) {
                    Text(
                        text = "${if (isBangla) "শিক্ষক" else "By"}: ${record.markedByName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = bg
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = fg,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}
