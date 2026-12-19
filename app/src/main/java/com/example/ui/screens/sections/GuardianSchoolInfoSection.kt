package com.example.ui.screens.sections

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firebase.GuardianDashboardSnapshot
import com.example.data.firebase.PublicTeacherInfo
import com.example.data.model.ClassLevels
import com.example.data.model.DpeHolidayEntry
import com.example.data.model.HolidayCalendarEvaluator
import com.example.data.model.ParentNotice
import com.example.data.model.SmartRoutineDefaults
import com.example.data.model.StudentRecord
import com.example.ui.components.GuardianEmptyStateCard
import com.example.ui.components.GuardianInfoRow
import com.example.ui.components.GuardianSectionCard
import com.example.ui.components.SchoolOpenClosedBanner
import com.example.ui.viewmodel.SchoolInfoSubTab
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GuardianSchoolInfoSection(
    snapshot: GuardianDashboardSnapshot,
    selectedChild: StudentRecord?,
    activeSubTab: SchoolInfoSubTab,
    readNoticeIds: Set<String>,
    isBangla: Boolean,
    onSelectSubTab: (SchoolInfoSubTab) -> Unit,
    onMarkNoticeRead: (String) -> Unit
) {
    val unreadCount = remember(snapshot.notices, readNoticeIds) {
        snapshot.notices.count { it.id.isNotBlank() && it.id !in readNoticeIds }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("guardian_school_info_root")
    ) {
        // Sub-Tab Chips Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SubTabChip(
                selected = activeSubTab == SchoolInfoSubTab.NOTICES,
                label = if (isBangla) "নোটিশ বোর্ড" else "Notices",
                badgeCount = unreadCount,
                onClick = { onSelectSubTab(SchoolInfoSubTab.NOTICES) },
                testTag = "subtab_notices"
            )
            SubTabChip(
                selected = activeSubTab == SchoolInfoSubTab.ROUTINE,
                label = if (isBangla) "ক্লাস রুটিন" else "Class Routine",
                badgeCount = 0,
                onClick = { onSelectSubTab(SchoolInfoSubTab.ROUTINE) },
                testTag = "subtab_routine"
            )
            SubTabChip(
                selected = activeSubTab == SchoolInfoSubTab.HOLIDAYS,
                label = if (isBangla) "ছুটির ক্যালেন্ডার" else "Holidays",
                badgeCount = 0,
                onClick = { onSelectSubTab(SchoolInfoSubTab.HOLIDAYS) },
                testTag = "subtab_holidays"
            )
            SubTabChip(
                selected = activeSubTab == SchoolInfoSubTab.DIRECTORY,
                label = if (isBangla) "বিদ্যালয় ও শিক্ষক" else "School & Staff",
                badgeCount = 0,
                onClick = { onSelectSubTab(SchoolInfoSubTab.DIRECTORY) },
                testTag = "subtab_directory"
            )
        }

        when (activeSubTab) {
            SchoolInfoSubTab.NOTICES -> NoticesSubView(
                notices = snapshot.notices,
                readNoticeIds = readNoticeIds,
                isBangla = isBangla,
                onMarkNoticeRead = onMarkNoticeRead
            )
            SchoolInfoSubTab.ROUTINE -> RoutineSubView(
                snapshot = snapshot,
                selectedChild = selectedChild,
                isBangla = isBangla
            )
            SchoolInfoSubTab.HOLIDAYS -> HolidaysSubView(
                snapshot = snapshot,
                isBangla = isBangla
            )
            SchoolInfoSubTab.DIRECTORY -> DirectorySubView(
                snapshot = snapshot,
                isBangla = isBangla
            )
        }
    }
}

@Composable
private fun SubTabChip(
    selected: Boolean,
    label: String,
    badgeCount: Int,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = label,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                if (badgeCount > 0) {
                    Badge(containerColor = MaterialTheme.colorScheme.secondary) {
                        Text(badgeCount.toString())
                    }
                }
            }
        },
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    )
}

@Composable
private fun NoticesSubView(
    notices: List<ParentNotice>,
    readNoticeIds: Set<String>,
    isBangla: Boolean,
    onMarkNoticeRead: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (notices.isEmpty()) {
            item {
                GuardianEmptyStateCard(
                    icon = Icons.Rounded.NotificationsActive,
                    title = if (isBangla) "কোনো সক্রিয় নোটিশ নেই" else "No Active Notices",
                    subtitle = if (isBangla) {
                        "বিদ্যালয় থেকে প্রকাশিত গত ৭ দিনের নোটিশগুলো এখানে স্বয়ংক্রিয়ভাবে প্রদর্শিত হয়।"
                    } else {
                        "School notices published within the last 7 days appear here automatically."
                    }
                )
            }
        } else {
            items(notices, key = { it.id.ifBlank { "${it.title}_${it.createdAtMs}" } }) { notice ->
                val isUnread = notice.id.isNotBlank() && notice.id !in readNoticeIds
                val dateFmt = remember(notice.createdAtMs, notice.createdAt) {
                    val ms = notice.effectiveCreatedAtMs()
                    if (ms > 0L) SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(ms)) else ""
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onMarkNoticeRead(notice.id) }
                        .testTag("notice_card_${notice.id}"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isUnread) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isUnread) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = notice.title.ifBlank {
                                    if (isBangla) "বিদ্যালয়ের নোটিশ" else "School Notice"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            if (isUnread) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Text(
                                        text = if (isBangla) "নতুন" else "NEW",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        if (dateFmt.isNotBlank() || notice.sentByName.isNotBlank()) {
                            Text(
                                text = listOfNotNull(
                                    notice.sentByName.takeIf { it.isNotBlank() },
                                    dateFmt.takeIf { it.isNotBlank() }
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = notice.messageBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoutineSubView(
    snapshot: GuardianDashboardSnapshot,
    selectedChild: StudentRecord?,
    isBangla: Boolean
) {
    val defaultClass = selectedChild?.classLevel?.takeIf { it.isNotBlank() } ?: ClassLevels.ALL.first()
    var chosenClass by rememberSaveable(selectedChild?.id) { mutableStateOf(defaultClass) }
    val defaultDay = remember {
        val todayKey = SmartRoutineDefaults.todayAndTomorrowDayKeys().first
        if (SmartRoutineDefaults.WEEK_DAYS.any { it.first == todayKey }) todayKey else "SUN"
    }
    var chosenDay by rememberSaveable { mutableStateOf(defaultDay) }

    val activeRoutine = remember(snapshot.routines, chosenClass) {
        snapshot.routines.firstOrNull { it.classLevel.equals(chosenClass, ignoreCase = true) }
            ?: SmartRoutineDefaults.defaultRoutineForClass(chosenClass, snapshot.schoolId)
    }
    val periods = remember(activeRoutine, chosenDay) {
        activeRoutine.dayPeriods(chosenDay)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClassLevels.ALL.forEach { cls ->
                    FilterChip(
                        selected = chosenClass.equals(cls, ignoreCase = true),
                        onClick = { chosenClass = cls },
                        label = {
                            Text(
                                text = ClassLevels.localized(cls, isBangla),
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmartRoutineDefaults.WEEK_DAYS.forEach { (dayKey, bnLabel, enLabel) ->
                    FilterChip(
                        selected = chosenDay == dayKey,
                        onClick = { chosenDay = dayKey },
                        label = {
                            Text(
                                text = if (isBangla) bnLabel else enLabel,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = SmartRoutineDefaults.defaultShiftLabel(chosenClass, isBangla),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        items(periods, key = { "${chosenClass}_${chosenDay}_${it.slotId}_${it.periodNumber}" }) { slot ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (slot.isBreak) {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    }
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (slot.isBreak) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (slot.isBreak) "☕" else "${slot.periodNumber}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (slot.isBreak) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = slot.effectiveSubjectOrBreak(isBangla),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        val meta = buildString {
                            val time = slot.effectiveTimeRange()
                            if (time.isNotBlank()) append(time)
                            if (slot.teacherName.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(slot.teacherName)
                            }
                        }
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HolidaysSubView(
    snapshot: GuardianDashboardSnapshot,
    isBangla: Boolean
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SchoolOpenClosedBanner(
                status = snapshot.todayStatus,
                isBangla = isBangla
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EventBusy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (isBangla) {
                            "প্রতি শুক্রবার ও শনিবার বিদ্যালয়ের নিয়মিত সাপ্তাহিক ছুটি।"
                        } else {
                            "Friday and Saturday are regular weekly school holidays."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        if (snapshot.holidays.isEmpty()) {
            item {
                GuardianEmptyStateCard(
                    icon = Icons.Rounded.CalendarMonth,
                    title = if (isBangla) "কোনো সরকারি ছুটির তালিকা যুক্ত নেই" else "No DPE Holidays Added Yet",
                    subtitle = if (isBangla) {
                        "প্রধান শিক্ষক বার্ষিক ছুটির ক্যালেন্ডার আপলোড করলে এখানে দেখা যাবে।"
                    } else {
                        "Annual DPE holiday dates will appear here once uploaded by the school Admin."
                    }
                )
            }
        } else {
            items(snapshot.holidays, key = { it.id.ifBlank { "${it.startDate}_${it.titleBn}" } }) { holiday ->
                HolidayRowCard(holiday = holiday, isBangla = isBangla)
            }
        }
    }
}

@Composable
private fun HolidayRowCard(
    holiday: DpeHolidayEntry,
    isBangla: Boolean
) {
    val dateRange = if (holiday.effectiveEndDate() == holiday.startDate || holiday.effectiveEndDate().isBlank()) {
        holiday.startDate
    } else {
        "${holiday.startDate} → ${holiday.effectiveEndDate()}"
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = holiday.displayTitle(isBangla),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = dateRange,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DirectorySubView(
    snapshot: GuardianDashboardSnapshot,
    isBangla: Boolean
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GuardianSectionCard(
                title = if (isBangla) "বিদ্যালয়ের পরিচিতি" else "School Profile",
                icon = Icons.Rounded.School
            ) {
                GuardianInfoRow(
                    label = if (isBangla) "বিদ্যালয়ের নাম" else "School Name",
                    value = snapshot.schoolName,
                    icon = Icons.Rounded.School
                )
                GuardianInfoRow(
                    label = if (isBangla) "বিদ্যালয় কোড / আইডি" else "School ID",
                    value = snapshot.displaySchoolCode
                )
                GuardianInfoRow(
                    label = "EMIS",
                    value = snapshot.emisCode
                )
                if (snapshot.upazilaDistrict.isNotBlank()) {
                    GuardianInfoRow(
                        label = if (isBangla) "উপজেলা ও জেলা" else "Upazila & District",
                        value = snapshot.upazilaDistrict,
                        icon = Icons.Rounded.LocationOn
                    )
                }
                GuardianInfoRow(
                    label = if (isBangla) "শিক্ষাবর্ষ" else "Academic Year",
                    value = snapshot.activeAcademicYear.toString()
                )
                GuardianInfoRow(
                    label = if (isBangla) "শিফট সময়সূচি" else "Shift Schedule",
                    value = if (isBangla) {
                        "১ম শিফট (শিশু–২য়): সকাল ৯:০০–১১:৪৫ • ২য় শিফট (৩য়–৫ম): ১২:১০–৪:১৫"
                    } else {
                        "1st Shift (Pre–Class 2): 9:00–11:45 AM • 2nd Shift (Class 3–5): 12:10–4:15 PM"
                    },
                    icon = Icons.Rounded.Schedule
                )
            }
        }

        item {
            GuardianSectionCard(
                title = if (isBangla) "শিক্ষকমণ্ডলীর তালিকা (Read-Only)" else "Approved Teachers Directory",
                icon = Icons.Rounded.Groups
            ) {
                if (snapshot.publicTeachers.isEmpty()) {
                    Text(
                        text = if (isBangla) "শিক্ষকের তালিকা লোড হয়নি।" else "No teacher profiles available.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        snapshot.publicTeachers.forEachIndexed { idx, teacher ->
                            TeacherDirectoryRow(
                                teacher = teacher,
                                isBangla = isBangla,
                                onCall = { rawPhone ->
                                    val clean = rawPhone.filter { it.isDigit() || it == '+' }
                                    if (clean.isNotBlank()) {
                                        runCatching {
                                            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
                                            context.startActivity(dialIntent)
                                        }
                                    }
                                }
                            )
                            if (idx < snapshot.publicTeachers.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeacherDirectoryRow(
    teacher: PublicTeacherInfo,
    isBangla: Boolean,
    onCall: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = if (teacher.isAdmin) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = teacher.displayName.take(1).ifBlank { "T" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (teacher.isAdmin) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = teacher.displayName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val roleLine = buildString {
                val desig = teacher.designation.ifBlank {
                    if (teacher.isAdmin) {
                        if (isBangla) "প্রধান শিক্ষক" else "Head Teacher"
                    } else {
                        if (isBangla) "সহকারী শিক্ষক" else "Assistant Teacher"
                    }
                }
                append(desig)
                if (teacher.classTeacherOf.isNotBlank()) {
                    append(" • ")
                    append(if (isBangla) "শ্রেণি শিক্ষক: " else "Class Teacher: ")
                    append(ClassLevels.localized(teacher.classTeacherOf, isBangla))
                }
            }
            Text(
                text = roleLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
        if (teacher.phoneNumber.isNotBlank()) {
            IconButton(onClick = { onCall(teacher.phoneNumber) }) {
                Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = if (isBangla) "${teacher.displayName}-কে কল করুন" else "Call ${teacher.displayName}",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
