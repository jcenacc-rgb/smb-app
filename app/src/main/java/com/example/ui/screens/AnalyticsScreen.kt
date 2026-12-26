package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Class
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassLevels
import com.example.data.model.CustomFieldDef
import com.example.data.model.CustomFieldTypes
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamTermConfig
import com.example.data.model.FmScoutEngine
import com.example.data.model.GroupCoachingSummary
import com.example.data.model.MessagingPlatforms
import com.example.data.model.StudentCoachingAnalytics
import com.example.data.model.StudentCoachingProfile
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.data.model.TeacherClassroomCoachEngine
import com.example.ui.components.ClassBarMetric
import com.example.ui.components.ClassComparisonBarChart
import com.example.ui.components.ClassroomBenchFormationCard
import com.example.ui.components.CoachingScorecardBars
import com.example.ui.components.ContSumBarMetric
import com.example.ui.components.EmptyRegisterState
import com.example.ui.components.ExamTermProgressChart
import com.example.ui.components.FmScoutingShieldCard
import com.example.ui.components.FormTierBadge
import com.example.ui.components.FourQuadrantScatterPlotCard
import com.example.ui.components.HeadToHeadComparisonCard
import com.example.ui.components.HorizontalBarMetric
import com.example.ui.components.HorizontalMetricBarChart
import com.example.ui.components.PentagonRadarChart
import com.example.ui.components.PerformancePieChart
import com.example.ui.components.PieTierSlice
import com.example.ui.components.RadarAxisMetric
import com.example.ui.components.ReportCardFeedbackSummaryCard
import com.example.ui.components.StudyBuddyChemistryCard
import com.example.ui.components.SubjectComparisonBarChart
import com.example.ui.components.SubjectComparisonMetric
import com.example.ui.components.SubjectContSumGroupedChart
import com.example.ui.components.SubjectStudentsFieldMatrixCard
import com.example.ui.components.TalentBarMetric
import com.example.ui.components.TalentDistributionBarChart
import com.example.ui.components.TermProgressMetric
import com.example.ui.components.WeaknessFinderSection
import com.example.ui.components.scoreTierColor
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SemanticIronGold
import com.example.ui.theme.SemanticOnPassGreenContainer
import com.example.ui.theme.SemanticPassGreen
import com.example.ui.theme.SemanticPassGreenContainer
import com.example.ui.theme.SemanticWarningAmber
import com.example.ui.viewmodel.UiState
import com.example.messaging.ParentMessagingHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class AnalyticsViewMode(val labelBn: String, val labelEn: String) {
    SCHOOL_COACH("পুরো স্কুল", "School"),
    CLASS_COACH("শ্রেণি", "Class"),
    STUDENT_SCOUT("শিক্ষার্থী", "Student"),
    FINDER("দুর্বলতা খুঁজুন", "Finder");

    fun localized(isBangla: Boolean): String = if (isBangla) labelBn else labelEn
}

@Composable
fun AnalyticsScreen(
    studentsState: UiState<List<StudentRecord>>,
    subjects: List<SubjectDefinition>,
    selectedYear: Int,
    onOpenExportSheet: (List<StudentRecord>) -> Unit,
    onOpenStudentProfile: (StudentRecord) -> Unit,
    onAddStudent: () -> Unit,
    examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams(),
    customFields: List<CustomFieldDef> = emptyList(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val isBangla = LocalAppLanguage.current == AppLanguage.BN

    var mode by rememberSaveable { mutableStateOf(AnalyticsViewMode.SCHOOL_COACH) }
    var selectedClass by rememberSaveable { mutableStateOf("Class 5") }
    var selectedSubjectId by rememberSaveable { mutableStateOf<String?>(null) }
    var studentSearch by rememberSaveable { mutableStateOf("") }
    var selectedStudentId by rememberSaveable { mutableStateOf<String?>(null) }

    when (studentsState) {
        is UiState.Loading -> {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        is UiState.Error -> {
            Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(studentsState.message, color = MaterialTheme.colorScheme.error)
            }
        }

        is UiState.Success -> {
            val allStudents = studentsState.data
            if (allStudents.isEmpty()) {
                EmptyRegisterState(
                    academicYear = selectedYear,
                    hasActiveFilter = false,
                    onAddStudent = onAddStudent,
                    onClearFilters = {}
                )
                return
            }

            val normalizedExams = remember(examConfigs) { ExamDefaults.ensureThreeExams(examConfigs) }

            val schoolBundle by produceState(
                initialValue = SchoolCoachingBundle(),
                allStudents,
                subjects,
                normalizedExams,
                isBangla
            ) {
                if (value.summary.totalStudents > 0) {
                    delay(250L)
                }
                value = withContext(Dispatchers.Default) {
                    val summary = StudentCoachingAnalytics.buildGroupSummary(
                        students = allStudents,
                        allYearStudents = allStudents,
                        subjects = subjects,
                        examConfigs = normalizedExams,
                        isBangla = isBangla
                    )
                    val classBars = ClassLevels.ALL.map { cls ->
                        val clsStudents = allStudents.filter { it.classLevel == cls }
                        val clsProfiles = clsStudents.mapNotNull { summary.profilesByStudentId[it.id] }
                        val att = clsStudents.filter { it.totalSchoolDays > 0 }
                            .let { if (it.isEmpty()) 0 else it.map { s -> s.attendancePercentage() }.average().roundToInt() }
                        val exam = clsProfiles.mapNotNull { it.examAvgPct }.ifEmpty {
                            clsProfiles.map { it.overallPct }.filter { it > 0 }
                        }.let { if (it.isEmpty()) 0 else it.average().roundToInt() }
                        ClassBarMetric(ClassLevels.shortLabel(cls), att, exam)
                    }
                    SchoolCoachingBundle(summary = summary, classBars = classBars)
                }
            }

            val classStudents = remember(allStudents, selectedClass) {
                allStudents.filter { it.classLevel == selectedClass }
            }
            val classSubjects = remember(subjects, selectedClass) {
                subjects.filter { it.appliesToClass(selectedClass) }
            }
            val activeSubject = remember(classSubjects, selectedSubjectId) {
                classSubjects.firstOrNull { it.id == selectedSubjectId } ?: classSubjects.firstOrNull()
            }

            val classBundle by produceState(
                initialValue = ClassCoachingBundle(),
                mode,
                selectedClass,
                classStudents,
                allStudents,
                classSubjects,
                activeSubject,
                normalizedExams,
                isBangla
            ) {
                if (mode == AnalyticsViewMode.CLASS_COACH) {
                    if (value.summary.totalStudents > 0) {
                        delay(250L)
                    }
                    value = withContext(Dispatchers.Default) {
                        val summary = StudentCoachingAnalytics.buildGroupSummary(
                            students = classStudents,
                            allYearStudents = allStudents,
                            subjects = subjects,
                            examConfigs = normalizedExams,
                            isBangla = isBangla
                        )
                        val fieldBars = activeSubject?.fields?.map { field ->
                            val pcts = classStudents.mapNotNull { s ->
                                subjectFieldPct(s.subjectValue(activeSubject.id, field.fieldId), field.fieldType, field.maxMarks)
                            }
                            val avg = if (pcts.isEmpty()) 0 else pcts.average().roundToInt()
                            HorizontalBarMetric(
                                label = field.label,
                                percentage = avg,
                                subtitle = "${pcts.size}/${classStudents.size} assessed"
                            )
                        }.orEmpty()
                        ClassCoachingBundle(summary = summary, fieldBars = fieldBars)
                    }
                }
            }

            val matchingStudents = remember(allStudents, studentSearch) {
                val q = studentSearch.trim().lowercase()
                if (q.isBlank()) allStudents
                else allStudents.filter {
                    it.studentNameBn.lowercase().contains(q) ||
                        it.studentNameEn.lowercase().contains(q) ||
                        it.rollNumber.lowercase().contains(q) ||
                        it.classLevel.lowercase().contains(q)
                }
            }
            val activeStudent = remember(allStudents, selectedStudentId, matchingStudents) {
                allStudents.firstOrNull { it.id == selectedStudentId }
                    ?: matchingStudents.firstOrNull()
                    ?: allStudents.first()
            }
            val studentProfile by produceState<StudentCoachingProfile?>(
                initialValue = null,
                mode,
                activeStudent,
                allStudents,
                subjects,
                normalizedExams,
                isBangla
            ) {
                if (mode == AnalyticsViewMode.STUDENT_SCOUT) {
                    value = withContext(Dispatchers.Default) {
                        StudentCoachingAnalytics.buildStudentProfile(
                            student = activeStudent,
                            classPeers = allStudents,
                            subjects = subjects,
                            examConfigs = normalizedExams,
                            isBangla = isBangla
                        )
                    }
                }
            }

            BoxWithConstraints(modifier = modifier.fillMaxSize()) {
                val isSplitTablet = maxWidth >= 600.dp
                val isWide = if (isSplitTablet) (maxWidth - 268.dp) >= 620.dp else maxWidth >= 680.dp
                val errorColor = MaterialTheme.colorScheme.error

                val schoolSum = schoolBundle.summary
                val schoolScorecard = remember(schoolSum, isBangla) { buildGroupScorecard(schoolSum, isBangla) }
                val schoolSlices = remember(schoolSum, isBangla, errorColor) { buildGroupPieSlices(schoolSum, isBangla, errorColor) }
                val schoolContSumBars = remember(schoolSum) {
                    schoolSum.subjectBottlenecks.map {
                        ContSumBarMetric(
                            label = it.subjectName,
                            continuousPct = it.continuousAvgPct,
                            summativePct = it.summativeAvgPct,
                            totalPct = it.avgPct,
                            hasAbsentOrFail = it.failCount > 0 || it.absCount > 0
                        )
                    }
                }
                val schoolBottleneckBars = remember(schoolSum, isBangla) {
                    schoolSum.subjectBottlenecks.map {
                        HorizontalBarMetric(
                            label = it.subjectName,
                            percentage = it.avgPct,
                            subtitle = if (isBangla) {
                                "পাস হার ${it.passRatePct}% • F: ${it.failCount} জন • মূল্যায়িত ${it.assessedStudents}"
                            } else {
                                "Pass ${it.passRatePct}% • F: ${it.failCount} • Assessed ${it.assessedStudents}"
                            }
                        )
                    }
                }
                val schoolTalentBars = remember(schoolSum, isBangla) {
                    schoolSum.talentDistribution.map {
                        TalentBarMetric(it.label(isBangla), it.skilledCount, it.interestedCount)
                    }
                }

                val classSum = classBundle.summary
                val classScorecard = remember(classSum, isBangla) { buildGroupScorecard(classSum, isBangla) }
                val classSlices = remember(classSum, isBangla, errorColor) { buildGroupPieSlices(classSum, isBangla, errorColor) }
                val classBottleneckBars = remember(classSum, isBangla) {
                    classSum.subjectBottlenecks.map {
                        HorizontalBarMetric(
                            label = it.subjectName,
                            percentage = it.avgPct,
                            subtitle = if (isBangla) "পাস ${it.passRatePct}% • F: ${it.failCount}" else "Pass ${it.passRatePct}% • F: ${it.failCount}"
                        )
                    }
                }
                val classContSumBars = remember(classSum) {
                    classSum.subjectBottlenecks.map {
                        ContSumBarMetric(
                            label = it.subjectName,
                            continuousPct = it.continuousAvgPct,
                            summativePct = it.summativeAvgPct,
                            totalPct = it.avgPct,
                            hasAbsentOrFail = it.failCount > 0 || it.absCount > 0
                        )
                    }
                }
                val classProfiles = remember(classSum) { classSum.profilesByStudentId.values.toList() }
                val scatterPoints = remember(classProfiles) { TeacherClassroomCoachEngine.buildFourQuadrantPoints(classProfiles) }
                val studyBuddies = remember(classProfiles) { TeacherClassroomCoachEngine.buildStudyBuddyPairings(classProfiles) }

                val sameClassPeers = remember(allStudents, activeStudent.classLevel) {
                    allStudents.filter { it.classLevel == activeStudent.classLevel }
                }
                val studentBenchmark by produceState<com.example.data.model.AnonymizedClassBenchmark?>(
                    initialValue = null,
                    mode,
                    activeStudent.classLevel,
                    sameClassPeers,
                    subjects,
                    normalizedExams,
                    isBangla
                ) {
                    if (mode == AnalyticsViewMode.STUDENT_SCOUT) {
                        value = withContext(Dispatchers.Default) {
                            FmScoutEngine.buildAnonymizedBenchmark(
                                classLevel = activeStudent.classLevel,
                                classPeers = sameClassPeers,
                                subjects = subjects,
                                allExams = normalizedExams,
                                onlyPublishedExams = false,
                                isBangla = isBangla
                            )
                        }
                    }
                }
                val fmMetrics = remember(studentProfile, normalizedExams, studentBenchmark) {
                    studentProfile?.let { prof ->
                        FmScoutEngine.buildScoutMetrics(
                            profile = prof,
                            allExams = normalizedExams,
                            benchmark = studentBenchmark,
                            attendanceLogs = emptyList(),
                            guardianMode = false
                        )
                    }
                }
                val peerProfiles = remember(schoolSum, activeStudent.classLevel) {
                    schoolSum.profilesByStudentId.values.filter {
                        it.student.classLevel == activeStudent.classLevel
                    }
                }

                val renderChartsLazyColumn: @Composable (Modifier) -> Unit = { listMod ->
                    LazyColumn(
                        modifier = listMod,
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (!isSplitTablet) {
                            // Header + 4-Mode Switcher (mobile / narrow layout)
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Column {
                                        Text(
                                            text = if (isBangla) "একাডেমিক বিশ্লেষণ ও স্কাউটিং" else "Coaching & Performance Analytics",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isBangla) {
                                                "$selectedYear — ঝুঁকিপূর্ণ, উন্নতিশীল শিক্ষার্থী, দুর্বলতা ও গ্রাফ"
                                            } else {
                                                "$selectedYear — School, Class, Student & Weakness Finder"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                        AnalyticsViewMode.entries.forEachIndexed { idx, option ->
                                            SegmentedButton(
                                                selected = mode == option,
                                                onClick = { mode = option },
                                                shape = SegmentedButtonDefaults.itemShape(idx, AnalyticsViewMode.entries.size),
                                                icon = {
                                                    Icon(
                                                        imageVector = when (option) {
                                                            AnalyticsViewMode.SCHOOL_COACH -> Icons.Rounded.AccountBalance
                                                            AnalyticsViewMode.CLASS_COACH -> Icons.Rounded.Class
                                                            AnalyticsViewMode.STUDENT_SCOUT -> Icons.Rounded.Person
                                                            AnalyticsViewMode.FINDER -> Icons.Rounded.FilterList
                                                        },
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                },
                                                modifier = Modifier.testTag("analytics_mode_${option.name.lowercase()}")
                                            ) {
                                                Text(option.localized(isBangla), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                    when (mode) {
                        // ─────────────────────────── 1. WHOLE SCHOOL COACH ───────────────────────────
                        AnalyticsViewMode.SCHOOL_COACH -> {
                            val sum = schoolSum
                            val scorecard = schoolScorecard
                            val slices = schoolSlices
                            val contSumBars = schoolContSumBars
                            val bottleneckBars = schoolBottleneckBars
                            val talentBars = schoolTalentBars

                            if (!isSplitTablet) {
                                item {
                                    Button(
                                        onClick = { onOpenExportSheet(allStudents) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("analytics_export_share_button")
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            if (isBangla) "পুরো স্কুলের রিপোর্ট এক্সপোর্ট / শেয়ার (${allStudents.size} জন)"
                                            else "Export / Share Whole School (${allStudents.size} Students)"
                                        )
                                    }
                                }
                            }

                            item {
                                ChartGridSection(
                                    isWide = isWide,
                                    firstCard = { mod ->
                                        ChartCard(if (isBangla) "স্কুল ৫-সূচক স্কাউট ওয়েব" else "School 5-Metric Scout Web", mod) {
                                            PentagonRadarChart(axes = scorecard)
                                            CoachingScorecardBars(axes = scorecard)
                                        }
                                    },
                                    secondCard = { mod ->
                                        ChartCard(if (isBangla) "ফলাফলের মান বিভাজন (Donut)" else "Grade Tier Distribution", mod) {
                                            PerformancePieChart(
                                                slices = slices,
                                                centerValue = "${sum.avgExamPct}%",
                                                centerLabel = if (isBangla) "স্কুল গড়" else "School Avg"
                                            )
                                        }
                                    }
                                )
                            }

                            item {
                                ChartGridSection(
                                    isWide = isWide,
                                    firstCard = { mod ->
                                        ChartCard(if (isBangla) "১. ঝুঁকিপূর্ণ ও নজরদারি শিক্ষার্থী (${sum.atRiskStudents.size})" else "1. At-Risk Students (${sum.atRiskStudents.size})", mod) {
                                            CoachStudentAlertList(
                                                profiles = sum.atRiskStudents.take(8),
                                                emptyText = if (isBangla) "এখনো কোনো ঝুঁকিপূর্ণ শিক্ষার্থী শনাক্ত হয়নি।" else "No at-risk students flagged.",
                                                isRisk = true,
                                                isBangla = isBangla,
                                                onOpenStudent = { onOpenStudentProfile(it.student) }
                                            )
                                        }
                                    },
                                    secondCard = { mod ->
                                        ChartCard(if (isBangla) "৩. দ্রুত উন্নতিশীল ও শীর্ষ শিক্ষার্থী" else "3. Rising Stars & Top Performers", mod) {
                                            RisingAndTopSection(
                                                risingStars = sum.risingStars.take(4),
                                                topPerformers = sum.topPerformers.take(5),
                                                isBangla = isBangla,
                                                onOpenStudent = { onOpenStudentProfile(it.student) }
                                            )
                                        }
                                    }
                                )
                            }

                            item {
                                ChartGridSection(
                                    isWide = isWide,
                                    firstCard = { mod ->
                                        ChartCard(if (isBangla) "২. বিষয়ভিত্তিক দুর্বলতা (কম গড় আগে)" else "2. Subject Bottlenecks (Weakest First)", mod) {
                                            if (bottleneckBars.isEmpty()) {
                                                Text(
                                                    text = if (isBangla) "পরীক্ষার নম্বর বা বিষয় ফিল্ড এন্ট্রি করলে বিষয়ভিত্তিক গ্রাফ দেখা যাবে।" else "Enter exam marks or subject fields to compare subjects.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            } else {
                                                HorizontalMetricBarChart(items = bottleneckBars)
                                            }
                                        }
                                    },
                                    secondCard = { mod ->
                                        ChartCard(if (isBangla) "ধারাবাহিক বনাম সামষ্টিক তুলনা" else "Continuous vs Summative Split", mod) {
                                            SubjectContSumGroupedChart(
                                                items = contSumBars,
                                                continuousLabel = if (isBangla) "ধারাবাহিক (Cont)" else "Continuous",
                                                summativeLabel = if (isBangla) "সামষ্টিক (Sum)" else "Summative"
                                            )
                                        }
                                    }
                                )
                            }

                            item {
                                ChartGridSection(
                                    isWide = isWide,
                                    firstCard = { mod ->
                                        ChartCard(if (isBangla) "শ্রেণি অনুযায়ী উপস্থিতি বনাম পরীক্ষা গড়" else "Class Attendance vs Exam Avg", mod) {
                                            ClassComparisonBarChart(
                                                bars = schoolBundle.classBars,
                                                attendanceLabel = if (isBangla) "উপস্থিতি %" else "Attendance %",
                                                examLabel = if (isBangla) "পরীক্ষা গড় %" else "Exam Avg %"
                                            )
                                        }
                                    },
                                    secondCard = { mod ->
                                        ChartCard(if (isBangla) "সহশিক্ষা প্রতিভা ও আগ্রহ গ্রাফ" else "Co-Curricular Talents Graph", mod) {
                                            TalentDistributionBarChart(
                                                items = talentBars,
                                                skilledLabel = if (isBangla) "পারদর্শী ★" else "Skilled ★",
                                                interestedLabel = if (isBangla) "আগ্রহী" else "Interested"
                                            )
                                        }
                                    }
                                )
                            }

                            val schoolRecs = if (isBangla) sum.classActionRecommendationsBn else sum.classActionRecommendationsEn
                            if (schoolRecs.isNotEmpty()) {
                                item {
                                    ClassActionRecommendationsCard(
                                        title = if (isBangla) "৪. স্কুল পর্যায়ের করণীয় পরামর্শ" else "4. School Coaching Action Plan",
                                        recommendations = schoolRecs
                                    )
                                }
                            }
                        }

                        // ─────────────────────────── 2. CLASS-WISE COACH ───────────────────────────
                        AnalyticsViewMode.CLASS_COACH -> {
                            val sum = classSum
                            val scorecard = classScorecard
                            val slices = classSlices
                            val bottleneckBars = classBottleneckBars
                            val contSumBars = classContSumBars

                            if (!isSplitTablet) {
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = if (isBangla) "শ্রেণি নির্বাচন করুন:" else "Select Class:",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ClassLevels.ALL.forEach { cls ->
                                                val count = allStudents.count { it.classLevel == cls }
                                                FilterChip(
                                                    selected = selectedClass == cls,
                                                    onClick = { selectedClass = cls },
                                                    label = { Text("$cls ($count)") },
                                                    modifier = Modifier.testTag("analytics_class_chip_${cls.lowercase().replace(" ", "_")}")
                                                )
                                            }
                                        }

                                        Button(
                                            onClick = { onOpenExportSheet(classStudents.ifEmpty { allStudents }) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("analytics_export_share_button")
                                        ) {
                                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                if (isBangla) "$selectedClass এক্সপোর্ট / শেয়ার (${classStudents.size} জন)"
                                                else "Export / Share $selectedClass (${classStudents.size} Students)"
                                            )
                                        }
                                    }
                                }
                            }

                            item {
                                ChartGridSection(
                                    isWide = isWide,
                                    firstCard = { mod ->
                                        ChartCard("$selectedClass — ${if (isBangla) "৫-সূচক ওয়েব" else "5-Metric Radar"}", mod) {
                                            PentagonRadarChart(axes = scorecard)
                                            CoachingScorecardBars(axes = scorecard)
                                        }
                                    },
                                    secondCard = { mod ->
                                        ChartCard("$selectedClass — ${if (isBangla) "মান বিভাজন" else "Grade Tiers"}", mod) {
                                            PerformancePieChart(
                                                slices = slices,
                                                centerValue = "${sum.avgExamPct}%",
                                                centerLabel = ClassLevels.shortLabel(selectedClass)
                                            )
                                        }
                                    }
                                )
                            }

                            item {
                                ChartGridSection(
                                    isWide = isWide,
                                    firstCard = { mod ->
                                        ChartCard("$selectedClass — ${if (isBangla) "বিষয়ভিত্তিক গড় ও দুর্বলতা" else "Subject Bottlenecks"}", mod) {
                                            if (bottleneckBars.isEmpty()) {
                                                Text(
                                                    text = if (isBangla) "এ শ্রেণির পরীক্ষার নম্বর বা বিষয় যুক্ত করা হয়নি।" else "No exam marks or subjects recorded yet.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            } else {
                                                HorizontalMetricBarChart(items = bottleneckBars)
                                            }
                                        }
                                    },
                                    secondCard = { mod ->
                                        ChartCard("$selectedClass — ${if (isBangla) "ধারাবাহিক বনাম সামষ্টিক" else "Continuous vs Summative"}", mod) {
                                            SubjectContSumGroupedChart(
                                                items = contSumBars,
                                                continuousLabel = if (isBangla) "ধারাবাহিক" else "Continuous",
                                                summativeLabel = if (isBangla) "সামষ্টিক" else "Summative"
                                            )
                                        }
                                    }
                                )
                            }

                            item {
                                ChartGridSection(
                                    isWide = isWide,
                                    firstCard = { mod ->
                                        ChartCard(if (isBangla) "$selectedClass ঝুঁকিপূর্ণ শিক্ষার্থী (${sum.atRiskStudents.size})" else "$selectedClass At-Risk (${sum.atRiskStudents.size})", mod) {
                                            CoachStudentAlertList(
                                                profiles = sum.atRiskStudents.take(8),
                                                emptyText = if (isBangla) "এই শ্রেণিতে কোনো ঝুঁকিপূর্ণ শিক্ষার্থী নেই।" else "No at-risk students in this class.",
                                                isRisk = true,
                                                isBangla = isBangla,
                                                onOpenStudent = { onOpenStudentProfile(it.student) }
                                            )
                                        }
                                    },
                                    secondCard = { mod ->
                                        val recs = if (isBangla) sum.classActionRecommendationsBn else sum.classActionRecommendationsEn
                                        ClassActionRecommendationsCard(
                                            title = "$selectedClass — ${if (isBangla) "শ্রেণি অ্যাকশন প্ল্যান" else "Class Action Plan"}",
                                            recommendations = recs.ifEmpty {
                                                listOf(
                                                    if (isBangla) "সব বিষয়ে ফলাফল ভালো রয়েছে; ধারাবাহিকতা বজায় রাখুন।" else "All subjects are steady; continue regular checkpoints."
                                                )
                                            },
                                            modifier = mod
                                        )
                                    }
                                )
                            }

                            if (classSubjects.isNotEmpty()) {
                                item {
                                    ChartCard(
                                        title = if (isBangla) "দক্ষতা ও শ্রেণিকক্ষ ফিল্ড ম্যাট্রিক্স ($selectedClass)" else "Skill Fields Breakdown ($selectedClass)",
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            classSubjects.forEach { sub ->
                                                FilterChip(
                                                    selected = activeSubject?.id == sub.id,
                                                    onClick = { selectedSubjectId = sub.id },
                                                    leadingIcon = { Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                                    label = { Text(sub.name) }
                                                )
                                            }
                                        }
                                        if (classBundle.fieldBars.isNotEmpty()) {
                                            HorizontalMetricBarChart(
                                                items = classBundle.fieldBars,
                                                barColor = MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                        if (activeSubject != null) {
                                            SubjectStudentsFieldMatrixCard(
                                                className = selectedClass,
                                                subject = activeSubject,
                                                students = classStudents,
                                                onSelectStudent = onOpenStudentProfile
                                            )
                                        }
                                    }
                                }
                            }

                            item {
                                FourQuadrantScatterPlotCard(
                                    points = scatterPoints,
                                    isBangla = isBangla,
                                    onOpenStudentProfile = onOpenStudentProfile
                                )
                            }

                            item {
                                ChartGridSection(
                                    isWide = isWide,
                                    firstCard = { mod ->
                                        StudyBuddyChemistryCard(
                                            pairings = studyBuddies,
                                            isBangla = isBangla,
                                            onOpenStudent = onOpenStudentProfile,
                                            modifier = mod
                                        )
                                    },
                                    secondCard = { mod ->
                                        ClassroomBenchFormationCard(
                                            classProfiles = classProfiles,
                                            isBangla = isBangla,
                                            onOpenStudent = onOpenStudentProfile,
                                            modifier = mod
                                        )
                                    }
                                )
                            }
                        }

                        // ─────────────────────────── 3. STUDENT SCOUT & GRAPHS ───────────────────────────
                        AnalyticsViewMode.STUDENT_SCOUT -> {
                            if (!isSplitTablet) {
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                        shape = RoundedCornerShape(18.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = studentSearch,
                                                onValueChange = { studentSearch = it },
                                                label = { Text(if (isBangla) "শিক্ষার্থী খুঁজুন (নাম, রোল বা শ্রেণি)" else "Search student (name, roll, class)") },
                                                singleLine = true,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("analytics_student_search")
                                            )
                                            Row(
                                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                matchingStudents.take(30).forEach { s ->
                                                    FilterChip(
                                                        selected = activeStudent.id == s.id,
                                                        onClick = { selectedStudentId = s.id },
                                                        label = { Text("${s.primaryName()} (${ClassLevels.shortLabel(s.classLevel)}-${s.rollNumber})") }
                                                    )
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Button(
                                                    onClick = { onOpenStudentProfile(activeStudent) },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                ) {
                                                    Text(if (isBangla) "৪-পেজ স্কাউট প্রোফাইল খুলুন" else "Open 4-Page Scout Profile")
                                                }
                                                Button(
                                                    onClick = { onOpenExportSheet(listOf(activeStudent)) },
                                                    modifier = Modifier.height(48.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Share, contentDescription = "Share Student Report", modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            val prof = studentProfile
                            if (prof == null) {
                                item {
                                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator()
                                    }
                                }
                            } else {
                                fmMetrics?.let { metrics ->
                                    item {
                                        FmScoutingShieldCard(
                                            metrics = metrics,
                                            studentName = activeStudent.primaryName(),
                                            subtitle = "${activeStudent.classLevel} • Roll ${activeStudent.rollNumber}",
                                            isBangla = isBangla,
                                            guardianMode = false
                                        )
                                    }
                                }

                                item {
                                    ChartGridSection(
                                        isWide = isWide,
                                        firstCard = { mod ->
                                            ChartCard("${activeStudent.primaryName()} — ${if (isBangla) "৫-সূচক স্কাউট ওয়েব" else "5-Metric Scout Radar"}", mod) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "${activeStudent.classLevel} • Roll ${activeStudent.rollNumber}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    FormTierBadge(tier = prof.formTier, isBangla = isBangla)
                                                }
                                                val axes = prof.scorecard5Metrics.map { RadarAxisMetric(it.first, it.second) }
                                                PentagonRadarChart(
                                                    axes = axes,
                                                    comparisonAxes = studentBenchmark?.scorecard5ClassAvg?.map { RadarAxisMetric(it.first, it.second) },
                                                    primaryLabel = activeStudent.primaryName(),
                                                    comparisonLabel = if (isBangla) "শ্রেণির গড়" else "Class Avg"
                                                )
                                                CoachingScorecardBars(axes = axes)
                                            }
                                        },
                                        secondCard = { mod ->
                                            ChartCard(if (isBangla) "৩-প্রান্তিক ফর্ম গ্রাফ" else "3-Term Exam Form Graph", mod) {
                                                val termPts = normalizedExams.mapIndexed { idx, exam ->
                                                    val pct = prof.termPercentages.getOrNull(idx)
                                                    TermProgressMetric(
                                                        termLabel = exam.title,
                                                        percentage = pct ?: 0,
                                                        hasScore = pct != null,
                                                        passed = (pct ?: 0) >= 33
                                                    )
                                                }
                                                ExamTermProgressChart(points = termPts)
                                            }
                                        }
                                    )
                                }

                                item {
                                    ChartGridSection(
                                        isWide = isWide,
                                        firstCard = { mod ->
                                            ChartCard(if (isBangla) "বিষয় বনাম শ্রেণি গড় তুলনা" else "Subject vs Class Avg", mod) {
                                                val items = prof.subjectMetrics
                                                    .filter { it.avgPct > 0 || it.failCount > 0 || it.absCount > 0 }
                                                    .map { SubjectComparisonMetric(it.subjectName, it.avgPct, it.classAvgPct) }
                                                if (items.isEmpty()) {
                                                    Text(
                                                        text = if (isBangla) "মার্কশীটে নম্বর এন্ট্রি করলে বিষয়ভিত্তিক তুলনা দেখা যাবে।" else "Enter exam marks to compare against class averages.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                } else {
                                                    SubjectComparisonBarChart(
                                                        items = items,
                                                        studentLabel = activeStudent.primaryName(),
                                                        classAvgLabel = if (isBangla) "শ্রেণি গড় %" else "Class Avg %"
                                                    )
                                                }
                                            }
                                        },
                                        secondCard = { mod ->
                                            ChartCard(if (isBangla) "উপস্থিতি ও সার্বিক ডোনাট" else "Attendance Donut", mod) {
                                                val present = activeStudent.daysPresent.toInt().coerceAtLeast(0)
                                                val absent = (activeStudent.totalSchoolDays - activeStudent.daysPresent).toInt().coerceAtLeast(0)
                                                PerformancePieChart(
                                                    slices = listOf(
                                                        PieTierSlice(if (isBangla) "উপস্থিত" else "Present", present, SemanticPassGreen),
                                                        PieTierSlice(if (isBangla) "অনুপস্থিত" else "Absent", absent, MaterialTheme.colorScheme.error)
                                                    ),
                                                    centerValue = "${prof.examAvgPct ?: prof.overallPct}%",
                                                    centerLabel = if (isBangla) "গড়" else "Avg"
                                                )
                                            }
                                        }
                                    )
                                }

                                item {
                                    val activePlatform = activeStudent.resolvedMessagingPlatform()
                                    ReportCardFeedbackSummaryCard(
                                        profile = prof,
                                        isBangla = isBangla,
                                        sharePlatformLabel = MessagingPlatforms.displayLabel(activePlatform, isBangla),
                                        onCopySummary = { txt ->
                                            clipboardManager.setText(AnnotatedString(txt))
                                            Toast.makeText(
                                                context,
                                                if (isBangla) "রিপোর্ট কার্ড মূল্যায়ন কপি হয়েছে" else "Feedback copied",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        onShareWhatsApp = { txt ->
                                            val msg = buildString {
                                                appendLine("*${activeStudent.primaryName()}* (${activeStudent.classLevel}, Roll ${activeStudent.rollNumber})")
                                                append(txt)
                                            }
                                            ParentMessagingHelper.sendToParentPreferredApp(
                                                context = context,
                                                singlePhone = activeStudent.guardianPhone.ifBlank { null },
                                                message = msg,
                                                preferredPlatform = activePlatform
                                            )
                                        },
                                        onApplyToOverviewComment = {
                                            onOpenStudentProfile(activeStudent)
                                        }
                                    )
                                }

                                item {
                                    HeadToHeadComparisonCard(
                                        primaryProfile = prof,
                                        peerProfiles = peerProfiles,
                                        isBangla = isBangla
                                    )
                                }
                            }
                        }

                        // ─────────────────────────── 4. WEAKNESS & TALENT FINDER ───────────────────────────
                        AnalyticsViewMode.FINDER -> {
                            item {
                                WeaknessFinderSection(
                                    allStudents = allStudents,
                                    groupSummary = schoolBundle.summary,
                                    subjects = subjects,
                                    customFields = customFields,
                                    isWide = isWide,
                                    onOpenStudentProfile = onOpenStudentProfile,
                                    onExportMatchedStudents = onOpenExportSheet
                                )
                            }
                        }
                    }
                }
                }

                if (isSplitTablet) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .width(268.dp)
                                .fillMaxHeight()
                                .testTag("analytics_tablet_left_pane")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (isBangla) "একাডেমিক বিশ্লেষণ ও স্কাউটিং" else "Coaching & Analytics",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$selectedYear • ${allStudents.size} ${if (isBangla) "জন" else "Students"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    AnalyticsViewMode.entries.forEach { option ->
                                        val selected = mode == option
                                        val icon = when (option) {
                                            AnalyticsViewMode.SCHOOL_COACH -> Icons.Rounded.AccountBalance
                                            AnalyticsViewMode.CLASS_COACH -> Icons.Rounded.Class
                                            AnalyticsViewMode.STUDENT_SCOUT -> Icons.Rounded.Person
                                            AnalyticsViewMode.FINDER -> Icons.Rounded.FilterList
                                        }
                                        if (selected) {
                                            Button(
                                                onClick = { mode = option },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .testTag("analytics_mode_${option.name.lowercase()}")
                                            ) {
                                                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text(option.localized(isBangla), modifier = Modifier.weight(1f), maxLines = 1)
                                            }
                                        } else {
                                            FilledTonalButton(
                                                onClick = { mode = option },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .testTag("analytics_mode_${option.name.lowercase()}")
                                            ) {
                                                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text(option.localized(isBangla), modifier = Modifier.weight(1f), maxLines = 1)
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider()

                                when (mode) {
                                    AnalyticsViewMode.SCHOOL_COACH -> {
                                        Button(
                                            onClick = { onOpenExportSheet(allStudents) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("analytics_export_share_button")
                                        ) {
                                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (isBangla) "স্কুল রিপোর্ট এক্সপোর্ট" else "Export School Report", maxLines = 1)
                                        }
                                    }

                                    AnalyticsViewMode.CLASS_COACH -> {
                                        Text(
                                            text = if (isBangla) "শ্রেণি নির্বাচন করুন" else "Select Class",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        ClassLevels.ALL.forEach { cls ->
                                            val count = allStudents.count { it.classLevel == cls }
                                            FilterChip(
                                                selected = selectedClass == cls,
                                                onClick = { selectedClass = cls },
                                                label = { Text("$cls ($count)") },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("analytics_class_chip_${cls.lowercase().replace(" ", "_")}")
                                            )
                                        }
                                        Button(
                                            onClick = { onOpenExportSheet(classStudents.ifEmpty { allStudents }) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("analytics_export_share_button")
                                        ) {
                                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (isBangla) "$selectedClass শেয়ার" else "Share $selectedClass", maxLines = 1)
                                        }
                                    }

                                    AnalyticsViewMode.STUDENT_SCOUT -> {
                                        OutlinedTextField(
                                            value = studentSearch,
                                            onValueChange = { studentSearch = it },
                                            label = { Text(if (isBangla) "শিক্ষার্থী খুঁজুন" else "Search student") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("analytics_student_search")
                                        )
                                        matchingStudents.take(35).forEach { s ->
                                            FilterChip(
                                                selected = activeStudent.id == s.id,
                                                onClick = { selectedStudentId = s.id },
                                                label = {
                                                    Text(
                                                        text = "${s.primaryName()} (${ClassLevels.shortLabel(s.classLevel)}-${s.rollNumber})",
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                        Button(
                                            onClick = { onOpenStudentProfile(activeStudent) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                        ) {
                                            Text(if (isBangla) "৪-পেজ স্কাউট প্রোফাইল" else "Open 4-Page Profile", maxLines = 1)
                                        }
                                        FilledTonalButton(
                                            onClick = { onOpenExportSheet(listOf(activeStudent)) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (isBangla) "রিপোর্ট শেয়ার" else "Share Report", maxLines = 1)
                                        }
                                    }

                                    AnalyticsViewMode.FINDER -> {
                                        Text(
                                            text = if (isBangla) {
                                                "ডান পাশে বিষয়, দক্ষতা ও দুর্বলতা ফিল্টার ব্যবহার করুন।"
                                            } else {
                                                "Use the filters on the right to scout weak or skilled students."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        VerticalDivider()

                        renderChartsLazyColumn(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    renderChartsLazyColumn(Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun CoachStudentAlertList(
    profiles: List<StudentCoachingProfile>,
    emptyText: String,
    isRisk: Boolean,
    isBangla: Boolean,
    onOpenStudent: (StudentCoachingProfile) -> Unit
) {
    if (profiles.isEmpty()) {
        Text(
            text = emptyText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        profiles.forEach { prof ->
            val reasons = prof.riskReasons(isBangla)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenStudent(prof) }
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isRisk) Icons.Rounded.WarningAmber else Icons.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = if (isRisk) MaterialTheme.colorScheme.error else SemanticPassGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${prof.student.primaryName()} (${ClassLevels.shortLabel(prof.student.classLevel)}-${prof.student.rollNumber})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (reasons.isNotEmpty()) {
                            Text(
                                text = reasons.first(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = "${prof.examAvgPct ?: prof.overallPct}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium,
                        color = scoreTierColor(prof.examAvgPct ?: prof.overallPct, prof.totalFailures > 0)
                    )
                }
            }
        }
    }
}

@Composable
private fun RisingAndTopSection(
    risingStars: List<StudentCoachingProfile>,
    topPerformers: List<StudentCoachingProfile>,
    isBangla: Boolean,
    onOpenStudent: (StudentCoachingProfile) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (risingStars.isNotEmpty()) {
            Text(
                text = if (isBangla) "দ্রুত উন্নতিশীল (Rising Stars):" else "Rising Stars:",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary
            )
            risingStars.forEach { prof ->
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenStudent(prof) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${prof.student.primaryName()} (${ClassLevels.shortLabel(prof.student.classLevel)}-${prof.student.rollNumber})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "+${prof.termDeltaPct ?: 0}% ↑",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium,
                            color = SemanticPassGreen
                        )
                    }
                }
            }
        }

        Text(
            text = if (isBangla) "ধারাবাহিক শীর্ষ ফর্ম:" else "Top Consistent Form:",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = SemanticPassGreen
        )
        if (topPerformers.isEmpty()) {
            Text(
                text = if (isBangla) "পরীক্ষার ফলাফল এন্ট্রি করলে শীর্ষ তালিকা তৈরি হবে।" else "Enter exam marks to rank top performers.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            topPerformers.forEachIndexed { idx, prof ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenStudent(prof) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${idx + 1}. ${prof.student.primaryName()} (${ClassLevels.shortLabel(prof.student.classLevel)}-${prof.student.rollNumber})",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = SemanticPassGreenContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${prof.examAvgPct ?: prof.overallPct}%",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall,
                            color = SemanticOnPassGreenContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassActionRecommendationsCard(
    title: String,
    recommendations: List<String>,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            recommendations.forEach { rec ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "• $rec",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartGridSection(
    isWide: Boolean,
    firstCard: @Composable (Modifier) -> Unit,
    secondCard: @Composable (Modifier) -> Unit
) {
    if (isWide) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            firstCard(Modifier.weight(1f))
            secondCard(Modifier.weight(1f))
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            firstCard(Modifier.fillMaxWidth())
            secondCard(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ChartCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

private fun buildGroupScorecard(sum: GroupCoachingSummary, isBangla: Boolean): List<RadarAxisMetric> {
    val activeTalentRatio = if (sum.totalStudents > 0) {
        val tagged = sum.profilesByStudentId.values.count { it.coCurricularScore > 0 }
        ((tagged * 100.0) / sum.totalStudents).roundToInt()
    } else 0
    val consistencyAvg = sum.profilesByStudentId.values.map { it.consistencyScore }
        .filter { it > 0 }
        .let { if (it.isEmpty()) 0 else it.average().roundToInt() }

    return listOf(
        RadarAxisMetric(if (isBangla) "পরীক্ষা গড়" else "Exam Avg", sum.avgExamPct),
        RadarAxisMetric(if (isBangla) "উপস্থিতি" else "Attendance", sum.avgAttendancePct),
        RadarAxisMetric(if (isBangla) "ধারাবাহিক" else "Continuous", sum.avgContinuousPct ?: sum.avgExamPct),
        RadarAxisMetric(if (isBangla) "সামষ্টিক" else "Summative", sum.avgSummativePct ?: sum.avgExamPct),
        RadarAxisMetric(if (isBangla) "ধারাবাহিকতা ও প্রতিভা" else "Consistency", (consistencyAvg + activeTalentRatio) / 2)
    )
}

private fun buildGroupPieSlices(
    sum: GroupCoachingSummary,
    isBangla: Boolean,
    errorColor: Color
): List<PieTierSlice> {
    val counts = sum.gradeTierCounts
    return listOf(
        PieTierSlice(if (isBangla) "A+/A (৮০%+)" else "A+/A (80%+)", counts.getOrElse(0) { 0 }, SemanticPassGreen),
        PieTierSlice(if (isBangla) "B/A- (৬০–৭৯%)" else "B/A- (60–79%)", counts.getOrElse(1) { 0 }, SemanticIronGold),
        PieTierSlice(if (isBangla) "C/D (৪০–৫৯%)" else "C/D (40–59%)", counts.getOrElse(2) { 0 }, SemanticWarningAmber),
        PieTierSlice(if (isBangla) "F / <৪০%" else "F / <40%", counts.getOrElse(3) { 0 }, errorColor),
        PieTierSlice(if (isBangla) "অমূল্যায়িত" else "Not Assessed", counts.getOrElse(4) { 0 }, Color(0xFF9BA49E))
    )
}

private fun subjectFieldPct(rawVal: String, fieldType: String, maxMarks: Long): Double? {
    val clean = rawVal.trim()
    if (clean.isBlank()) return null
    return when (fieldType) {
        CustomFieldTypes.NUMBER -> {
            val raw = clean.toDoubleOrNull() ?: return null
            val max = if (maxMarks > 0L) maxMarks.toDouble() else 100.0
            ((raw / max) * 100.0).coerceIn(0.0, 100.0)
        }
        CustomFieldTypes.LEVEL -> when (clean) {
            "Mastered" -> 100.0
            "Good" -> 75.0
            "Average" -> 50.0
            "Needs Help" -> 25.0
            else -> null
        }
        CustomFieldTypes.YES_NO -> when (clean) {
            "Yes" -> 100.0
            "No" -> 0.0
            else -> null
        }
        else -> null
    }
}

private data class SchoolCoachingBundle(
    val summary: GroupCoachingSummary = GroupCoachingSummary(
        totalStudents = 0,
        avgExamPct = 0,
        avgAttendancePct = 0,
        avgContinuousPct = null,
        avgSummativePct = null,
        gradeTierCounts = listOf(0, 0, 0, 0, 0),
        atRiskStudents = emptyList(),
        risingStars = emptyList(),
        topPerformers = emptyList(),
        subjectBottlenecks = emptyList(),
        talentDistribution = emptyList(),
        classActionRecommendationsBn = emptyList(),
        classActionRecommendationsEn = emptyList(),
        profilesByStudentId = emptyMap()
    ),
    val classBars: List<ClassBarMetric> = emptyList()
)

private data class ClassCoachingBundle(
    val summary: GroupCoachingSummary = SchoolCoachingBundle().summary,
    val fieldBars: List<HorizontalBarMetric> = emptyList()
)
