package com.example.ui.screens.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firebase.GuardianDashboardSnapshot
import com.example.data.model.ClassLevels
import com.example.data.model.ExamPassOutcome
import com.example.data.model.ExamResultCalculator
import com.example.data.model.HolidayCalendarEvaluator
import com.example.data.model.StudentRecord
import com.example.ui.components.ChildPhotoAvatar
import com.example.ui.components.GuardianEmptyStateCard
import com.example.ui.components.SchoolOpenClosedBanner
import com.example.ui.components.resolveChildShiftLabel
import com.example.ui.components.semanticAttendanceColor
import com.example.ui.viewmodel.GuardianSection

@Composable
fun GuardianHomeSection(
    snapshot: GuardianDashboardSnapshot,
    selectedChild: StudentRecord?,
    unreadNoticesCount: Int,
    isBangla: Boolean,
    onNavigate: (GuardianSection) -> Unit
) {
    val todayIso = remember { HolidayCalendarEvaluator.todayDhakaIso() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("guardian_home_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SchoolOpenClosedBanner(
                status = snapshot.todayStatus,
                isBangla = isBangla
            )
        }

        if (selectedChild == null) {
            item {
                GuardianEmptyStateCard(
                    icon = Icons.Rounded.School,
                    title = if (isBangla) {
                        if (!snapshot.isLoaded) "তথ্য লোড হচ্ছে..." else "কোনো শিক্ষার্থীর তথ্য পাওয়া যায়নি"
                    } else {
                        if (!snapshot.isLoaded) "Loading student records..." else "No Matching Child Found"
                    },
                    subtitle = if (isBangla) {
                        "আপনার এই মোবাইল নম্বরটি বিদ্যালয়ের ছাত্র-ছাত্রী তালিকায় যুক্ত আছে কিনা শ্রেণি শিক্ষকের কাছে যাচাই করুন।"
                    } else {
                        "Please verify with your school teacher that your mobile number is saved on your child's profile."
                    }
                )
            }
            return@LazyColumn
        }

        // Hero Child Card
        item {
            val latestPublishedExam = snapshot.publishedExams.lastOrNull()
            val latestExamSummary = remember(selectedChild, latestPublishedExam, snapshot.highestByExamAndSubject, snapshot.meritRankByChildAndExam) {
                latestPublishedExam?.let { ex ->
                    val highest = snapshot.highestByExamAndSubject[ex.examId].orEmpty()
                    val merit = snapshot.meritRankByChildAndExam[selectedChild.id]?.get(ex.examId)
                    ExamResultCalculator.evaluateSingleStudentSummary(
                        exam = ex,
                        student = selectedChild,
                        highestBySubjectId = highest,
                        allExamConfigs = snapshot.examConfigs,
                        meritPosition = merit?.first
                    ) to merit
                }
            }
            val attPct = selectedChild.attendancePercentage()
            val todayLessonsCount = remember(snapshot.lessonPlansByClass, selectedChild.classLevel, todayIso) {
                snapshot.lessonPlansByClass[selectedChild.classLevel].orEmpty().count {
                    HolidayCalendarEvaluator.normalizeIsoDate(it.dateText) == todayIso
                }
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_child_hero_card"),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ChildPhotoAvatar(student = selectedChild, size = 72.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedChild.primaryName(),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val secondary = selectedChild.secondaryName()
                            if (secondary.isNotBlank()) {
                                Text(
                                    text = secondary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                InfoPillBadge(
                                    text = ClassLevels.localized(selectedChild.classLevel, isBangla),
                                    container = MaterialTheme.colorScheme.primaryContainer,
                                    content = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                InfoPillBadge(
                                    text = resolveChildShiftLabel(selectedChild, isBangla),
                                    container = MaterialTheme.colorScheme.secondaryContainer,
                                    content = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                InfoPillBadge(
                                    text = "${if (isBangla) "রোল" else "Roll"} ${selectedChild.rollNumber.ifBlank { "—" }}",
                                    container = MaterialTheme.colorScheme.tertiaryContainer,
                                    content = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }

                    // 3 Key Metric Tiles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HomeMetricBox(
                            label = if (isBangla) "মোট উপস্থিতি" else "Attendance",
                            value = if (selectedChild.totalSchoolDays > 0) "$attPct%" else "—",
                            sub = "${selectedChild.daysPresent}/${selectedChild.totalSchoolDays} ${if (isBangla) "দিন" else "days"}",
                            accent = if (selectedChild.totalSchoolDays > 0) semanticAttendanceColor(attPct) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        val gpaValue = latestExamSummary?.first?.let { s ->
                            if (s.outcome == ExamPassOutcome.PENDING) "—"
                            else ExamResultCalculator.formatGpa(s.gpa)
                        } ?: "—"
                        val gpaSub = latestPublishedExam?.title?.take(18) ?: if (isBangla) "প্রকাশিত নয়" else "Unpublished"
                        HomeMetricBox(
                            label = if (isBangla) "সর্বশেষ GPA" else "Latest GPA",
                            value = gpaValue,
                            sub = gpaSub,
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        val meritText = latestExamSummary?.second?.let { (r, total) ->
                            "${ExamResultCalculator.ordinal(r)}/$total"
                        } ?: "—"
                        HomeMetricBox(
                            label = if (isBangla) "মেধাক্রম" else "Merit Rank",
                            value = meritText,
                            sub = if (isBangla) "আজকের পাঠ: $todayLessonsCount" else "Today lessons: $todayLessonsCount",
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Quick Access Menu Header
        item {
            Text(
                text = if (isBangla) "সকল সেবাসমূহ" else "All Guardian Services",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // 7-Section Quick Tiles Grid (2 columns)
        val tiles = listOf(
            QuickMenuTileData(
                section = GuardianSection.LESSON_DIARY,
                icon = Icons.AutoMirrored.Rounded.MenuBook,
                title = if (isBangla) "আজকের পড়া ও ডায়েরি" else "Daily Lesson Diary",
                subtitle = if (isBangla) "আজ ও গত দিনের পড়া, বাড়ির কাজ" else "Today's & past lessons, homework",
                badgeCount = 0
            ),
            QuickMenuTileData(
                section = GuardianSection.RESULTS,
                icon = Icons.Rounded.Assessment,
                title = if (isBangla) "ফলাফল ও মার্কশিট PDF" else "Exam Results & PDF",
                subtitle = if (isBangla) "প্রকাশিত পরীক্ষার নম্বর ও A4 ডাউনলোড" else "Published marks & A4 download",
                badgeCount = snapshot.publishedExams.size
            ),
            QuickMenuTileData(
                section = GuardianSection.ATTENDANCE,
                icon = Icons.Rounded.EventAvailable,
                title = if (isBangla) "উপস্থিতি ও অনুপস্থিতি" else "Attendance Tracker",
                subtitle = if (isBangla) "মাসিক ও দৈনিক হাজিরার হিসাব" else "Monthly & daily attendance log",
                badgeCount = 0
            ),
            QuickMenuTileData(
                section = GuardianSection.PROFILE,
                icon = Icons.Rounded.Badge,
                title = if (isBangla) "সম্পূর্ণ প্রোফাইল ও উপবৃত্তি" else "Full Profile & Stipend",
                subtitle = if (isBangla) "জন্ম নিবন্ধন, পিতা-মাতা, MFS ও কাব" else "BRN, parents, MFS & Cub Scout",
                badgeCount = 0
            ),
            QuickMenuTileData(
                section = GuardianSection.GUIDANCE,
                icon = Icons.Rounded.Lightbulb,
                title = if (isBangla) "আগ্রহ, দক্ষতা ও পরামর্শ" else "Strengths & Guidance",
                subtitle = if (isBangla) "সবলতা, দুর্বলতা ও করণীয়" else "Talents, focus areas & action plan",
                badgeCount = 0
            ),
            QuickMenuTileData(
                section = GuardianSection.SCHOOL_INFO,
                icon = Icons.Rounded.NotificationsActive,
                title = if (isBangla) "নোটিশ, রুটিন ও ছুটি" else "Notices, Routine & Holidays",
                subtitle = if (isBangla) "৭ দিনের নোটিশ, ক্লাস রুটিন ও শিক্ষক তালিকা" else "Notices, 2-shift routine & staff",
                badgeCount = unreadNoticesCount
            )
        )

        items(tiles.chunked(2).size) { rowIdx ->
            val pair = tiles.chunked(2)[rowIdx]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { tile ->
                    QuickAccessTileCard(
                        tile = tile,
                        onClick = { onNavigate(tile.section) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        // Latest Notice Teaser if unread/available
        snapshot.notices.firstOrNull()?.let { latestNotice ->
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onNavigate(GuardianSection.SCHOOL_INFO) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = latestNotice.title.ifBlank {
                                    if (isBangla) "বিদ্যালয়ের সাম্প্রতিক নোটিশ" else "Latest School Notice"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = latestNotice.messageBody,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class QuickMenuTileData(
    val section: GuardianSection,
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val badgeCount: Int
)

@Composable
private fun QuickAccessTileCard(
    tile: QuickMenuTileData,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .heightIn(min = 112.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("home_tile_${tile.section.name.lowercase()}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = tile.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(8.dp)
                    )
                }
                if (tile.badgeCount > 0) {
                    Badge(containerColor = MaterialTheme.colorScheme.secondary) {
                        Text(tile.badgeCount.toString())
                    }
                }
            }
            Text(
                text = tile.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = tile.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InfoPillBadge(
    text: String,
    container: Color,
    content: Color
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = container
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun HomeMetricBox(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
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
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
