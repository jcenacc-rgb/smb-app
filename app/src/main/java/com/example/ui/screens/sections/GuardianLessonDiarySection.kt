package com.example.ui.screens.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassLevels
import com.example.data.model.HolidayCalendarEvaluator
import com.example.data.model.LessonPlanRecord
import com.example.data.model.StudentRecord
import com.example.ui.components.GuardianEmptyStateCard
import com.example.ui.viewmodel.GuardianViewModel
import com.example.ui.viewmodel.LessonDateFilter

@Composable
fun GuardianLessonDiarySection(
    selectedChild: StudentRecord?,
    lessonPlansByClass: Map<String, List<LessonPlanRecord>>,
    activeFilter: LessonDateFilter,
    isBangla: Boolean,
    onSelectFilter: (LessonDateFilter) -> Unit
) {
    if (selectedChild == null) {
        GuardianEmptyStateCard(
            icon = Icons.AutoMirrored.Rounded.MenuBook,
            title = if (isBangla) "শিক্ষার্থী নির্বাচিত নয়" else "No Child Selected",
            subtitle = if (isBangla) "পাঠ ডায়েরি দেখতে অনুগ্রহ করে একজন শিক্ষার্থী নির্বাচন করুন।" else "Select a child to view their daily lesson diary.",
            modifier = Modifier.padding(16.dp)
        )
        return
    }

    val todayIso = remember { HolidayCalendarEvaluator.todayDhakaIso() }
    val yesterdayIso = remember { GuardianViewModel.yesterdayDhakaIso() }
    val classPlans = lessonPlansByClass[selectedChild.classLevel].orEmpty()

    val filteredPlans = remember(classPlans, activeFilter, todayIso, yesterdayIso) {
        when (activeFilter) {
            LessonDateFilter.TODAY -> classPlans.filter {
                HolidayCalendarEvaluator.normalizeIsoDate(it.dateText) == todayIso
            }
            LessonDateFilter.YESTERDAY -> classPlans.filter {
                HolidayCalendarEvaluator.normalizeIsoDate(it.dateText) == yesterdayIso
            }
            LessonDateFilter.ALL -> classPlans
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("lesson_diary_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isBangla) {
                        "${ClassLevels.localized(selectedChild.classLevel, true)} • প্রতিদিনের পাঠ ডায়েরি"
                    } else {
                        "${selectedChild.classLevel} • Daily Class Diary"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeFilter == LessonDateFilter.TODAY,
                        onClick = { onSelectFilter(LessonDateFilter.TODAY) },
                        label = {
                            Text(if (isBangla) "আজকের পড়া ($todayIso)" else "Today ($todayIso)")
                        },
                        modifier = Modifier.testTag("lesson_filter_today")
                    )
                    FilterChip(
                        selected = activeFilter == LessonDateFilter.YESTERDAY,
                        onClick = { onSelectFilter(LessonDateFilter.YESTERDAY) },
                        label = {
                            Text(if (isBangla) "গতকালের পড়া" else "Yesterday")
                        },
                        modifier = Modifier.testTag("lesson_filter_yesterday")
                    )
                    FilterChip(
                        selected = activeFilter == LessonDateFilter.ALL,
                        onClick = { onSelectFilter(LessonDateFilter.ALL) },
                        label = {
                            Text(if (isBangla) "সব ডায়েরি (${classPlans.size})" else "All (${classPlans.size})")
                        },
                        modifier = Modifier.testTag("lesson_filter_all")
                    )
                }
            }
        }

        if (filteredPlans.isEmpty()) {
            item {
                GuardianEmptyStateCard(
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    title = when (activeFilter) {
                        LessonDateFilter.TODAY -> if (isBangla) "আজকের কোনো পাঠ ডায়েরি এখনো যুক্ত হয়নি" else "No Lesson Diary Recorded Today"
                        LessonDateFilter.YESTERDAY -> if (isBangla) "গতকালের কোনো পাঠ ডায়েরি পাওয়া যায়নি" else "No Lesson Diary for Yesterday"
                        LessonDateFilter.ALL -> if (isBangla) "এখনো কোনো পাঠ ডায়েরি সংরক্ষিত হয়নি" else "No Lesson Plans Available Yet"
                    },
                    subtitle = if (activeFilter != LessonDateFilter.ALL && classPlans.isNotEmpty()) {
                        if (isBangla) "আগের ক্লাসের পড়া ও বাড়ির কাজ দেখতে 'সব ডায়েরি' ট্যাপ করুন।"
                        else "Tap 'All' above to browse previous days' lessons and homework."
                    } else {
                        if (isBangla) "শিক্ষক শ্রেণিকক্ষের পাঠ পরিকল্পনা যুক্ত করলে তা এখানে সরাসরি দেখা যাবে।"
                        else "Lessons recorded by your child's teachers will appear here automatically."
                    }
                )
            }
        } else {
            items(filteredPlans, key = { it.id.ifBlank { "${it.dateText}_${it.subjectName}_${it.lessonTitle}" } }) { plan ->
                LessonDiaryCard(plan = plan, isBangla = isBangla)
            }
        }
    }
}

@Composable
private fun LessonDiaryCard(
    plan: LessonPlanRecord,
    isBangla: Boolean
) {
    val normDate = HolidayCalendarEvaluator.normalizeIsoDate(plan.dateText) ?: plan.dateText
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = plan.subjectName.ifBlank { if (isBangla) "বিষয়" else "Subject" },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 2.dp)
                    )
                    Text(
                        text = normDate.ifBlank { "—" },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = plan.lessonTitle.ifBlank { if (isBangla) "পাঠের শিরোনাম" else "Lesson Title" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (plan.learningOutcomes.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isBangla) "শিখনফল ও পাঠ সারসংক্ষেপ:" else "Learning Outcomes:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = plan.learningOutcomes,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            val stageNotes = plan.stages.mapNotNull { st ->
                val detail = st.studentActivity.ifBlank { st.teacherActivity }.trim()
                if (detail.isBlank()) null else "${st.localizedTitle(isBangla)}: $detail"
            }
            if (stageNotes.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isBangla) "শ্রেণিকক্ষ কার্যক্রম:" else "Classroom Activities:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    stageNotes.forEach { line ->
                        Text(
                            text = "• $line",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (plan.remedialNotes.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Assignment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Column {
                            Text(
                                text = if (isBangla) "বাড়ির কাজ / নিরাময়মূলক পরামর্শ" else "Homework / Guidance Notes",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = plan.remedialNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            if (plan.teacherName.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${if (isBangla) "শিক্ষক" else "Teacher"}: ${plan.teacherName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
