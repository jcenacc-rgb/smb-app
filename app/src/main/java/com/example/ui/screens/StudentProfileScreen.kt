package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsScore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.drive.GoogleDrivePhotoService
import androidx.compose.material.icons.rounded.Lock
import com.example.data.model.AnonymizedClassBenchmark
import com.example.data.model.AttendanceLog
import com.example.data.model.CarryForwardBaseline
import com.example.data.model.CustomFieldDef
import com.example.data.model.DailyDiaryRecord
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamPassOutcome
import com.example.data.model.ExamResultCalculator
import com.example.data.model.ExamTermConfig
import com.example.data.model.FmScoutEngine
import com.example.data.model.GovtPortalHelper
import com.example.data.model.GovtPortalType
import com.example.data.model.LifelongPortfolioEngine
import com.example.data.model.LifelongStudentPortfolio
import com.example.data.model.MessagingPlatforms
import com.example.data.model.StudentCoachingAnalytics
import com.example.data.model.StudentCoachingProfile
import com.example.data.model.StudentRecord
import com.example.data.model.StudentUniqueIdGenerator
import com.example.data.model.SubjectDefinition
import com.example.data.model.TeacherProfile
import com.example.data.model.WhatIfScoreCalculator
import com.example.ui.components.DailyDiaryComposerDialog
import com.example.ui.components.LifelongCareerTimelineCard
import com.example.ui.components.LifelongGrowthBarChart
import com.example.ui.components.AttendanceCalendarHeatmapCard
import com.example.ui.components.CameraPhotoBackgroundDialog
import com.example.ui.components.CoCurricularTalentsEditorCard
import com.example.ui.components.CoachingScorecardBars
import com.example.ui.components.ContSumBarMetric
import com.example.ui.components.ExamTermProgressChart
import com.example.ui.components.FmScoutingShieldCard
import com.example.ui.components.FormTierBadge
import com.example.ui.components.HorizontalBarMetric
import com.example.ui.components.HorizontalMetricBarChart
import com.example.ui.components.PentagonRadarChart
import com.example.ui.components.PerformancePieChart
import com.example.ui.components.PieTierSlice
import com.example.ui.components.RadarAxisMetric
import com.example.ui.components.ReportCardFeedbackSummaryCard
import com.example.ui.components.RiskReasonsAndActionPlanSection
import com.example.ui.components.ScoutQuickSummaryCard
import com.example.ui.components.StudentAttendancePercentagePanel
import com.example.ui.components.StudentDailyDiaryCard
import com.example.ui.components.StudentGuidanceEditorCard
import com.example.ui.components.SubjectComparisonBarChart
import com.example.ui.components.SubjectComparisonMetric
import com.example.ui.components.SubjectContSumGroupedChart
import com.example.ui.components.TermProgressMetric
import com.example.ui.components.TrophyCabinetCard
import com.example.ui.components.VoiceObservationLogCard
import com.example.ui.components.WhatIfScoreSimulatorCard
import com.example.ui.components.bringIntoViewOnFocus
import com.example.ui.components.scoreTierColor
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SemanticOnPassGreenContainer
import com.example.ui.theme.SemanticPassGreen
import com.example.ui.theme.SemanticPassGreenContainer
import com.example.messaging.ContactsAndGroupHelper
import com.example.messaging.ParentMessagingHelper
import com.example.util.LocalPhotoStore
import com.example.util.StudentPhotoHelper
import com.example.util.rememberCameraOrGalleryPhotoPicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ProfilePage(val labelBn: String, val labelEn: String) {
    SCOUT("এক নজরে", "Scout"),
    TRENDS("গ্রাফ", "Graphs"),
    COACHING("করণীয় ও প্রতিভা", "Coaching"),
    BIO("তথ্য ও হাজিরা", "Bio & Attend");

    fun label(isBangla: Boolean): String = if (isBangla) labelBn else labelEn
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudentProfileScreen(
    schoolId: String = "",
    student: StudentRecord,
    allStudents: List<StudentRecord>,
    subjects: List<SubjectDefinition>,
    customFields: List<CustomFieldDef>,
    attendanceLogs: List<AttendanceLog> = emptyList(),
    examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams(),
    teacherProfile: TeacherProfile? = null,
    isAdmin: Boolean = true,
    canEditProfile: Boolean = isAdmin,
    isSaving: Boolean = false,
    isSyncingPhoto: Boolean = false,
    lifelongHistory: List<StudentRecord> = emptyList(),
    isMarksArchiveLocked: Boolean = false,
    archiveLockMessage: String = "",
    dailyDiaries: List<DailyDiaryRecord> = emptyList(),
    canEditOrDeleteDiary: (DailyDiaryRecord) -> Boolean = { false },
    onSaveDailyDiary: ((DailyDiaryRecord, onDone: () -> Unit) -> Unit)? = null,
    onDeleteDailyDiary: ((DailyDiaryRecord) -> Unit)? = null,
    onSelectOtherStudent: (StudentRecord) -> Unit,
    onEditStudent: () -> Unit,
    onUpdateStudentRecord: (StudentRecord, onSuccess: () -> Unit) -> Unit,
    onUploadPhotoToDrive: (StudentRecord, ByteArray) -> Unit = { _, _ -> },
    onDeleteStudentPhoto: (StudentRecord, onDone: () -> Unit) -> Unit = { _, done -> done() },
    onSaveExamConfigs: (List<ExamTermConfig>, onSuccess: () -> Unit) -> Unit = { _, done -> done() },
    onRegainUnlinkedMarksToSubject: ((examId: String, classLevel: String, sourceSubjectId: String, targetSubjectId: String, targetSubjectName: String, onSuccess: () -> Unit) -> Unit)? = null,
    onOpenMarksheet: (initialEditMode: Boolean) -> Unit = {},
    onExportStudent: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val strings = LocalAppStrings.current
    val isBangla = LocalAppLanguage.current == AppLanguage.BN
    val scope = rememberCoroutineScope()
    var activePage by rememberSaveable { mutableStateOf(ProfilePage.SCOUT) }
    var showPhotoSourceDialog by remember { mutableStateOf(false) }
    var showDiaryComposer by remember { mutableStateOf(false) }
    var editingDiary by remember { mutableStateOf<DailyDiaryRecord?>(null) }
    var pendingCameraPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var localPhotoRevision by remember { mutableIntStateOf(0) }
    var overviewDraft by remember(student.id, student.overviewComment()) {
        mutableStateOf(student.overviewComment())
    }
    var remoteDriveBitmap by remember(student.id, student.drivePhotoFileId, localPhotoRevision) {
        mutableStateOf<ImageBitmap?>(null)
    }
    val cachedFullPhoto = remember(schoolId, student.id, localPhotoRevision) {
        if (schoolId.isNotBlank()) LocalPhotoStore.getCachedFullStudentPhoto(schoolId, student) else null
    }
    val cachedThumbPhoto = remember(schoolId, student.id, localPhotoRevision) {
        if (schoolId.isNotBlank()) LocalPhotoStore.getCachedStudentThumbnail(schoolId, student, maxDimPx = 160) else null
    }
    val localPhotoBitmap by produceState(
        cachedFullPhoto,
        schoolId,
        student.id,
        student.photoBase64,
        localPhotoRevision
    ) {
        value = withContext(Dispatchers.IO) {
            if (schoolId.isNotBlank()) {
                LocalPhotoStore.loadStudentPhotoBitmap(context, schoolId, student)
            } else {
                StudentPhotoHelper.decodeBase64ToImageBitmap(student.photoBase64)
            }
        }
    }
    LaunchedEffect(schoolId, student.id, student.drivePhotoFileId, localPhotoRevision) {
        if (schoolId.isBlank() || student.drivePhotoFileId.isBlank()) return@LaunchedEffect
        val refreshed = if (localPhotoBitmap == null && cachedFullPhoto == null) {
            LocalPhotoStore.ensureStudentPhotoBitmapAsync(context, schoolId, student)
        } else {
            LocalPhotoStore.refreshStudentPhotoFromDriveSilently(context, schoolId, student)
        }
        if (refreshed != null) {
            remoteDriveBitmap = refreshed
        }
    }
    val photoBitmap = remoteDriveBitmap ?: localPhotoBitmap ?: cachedThumbPhoto

    val persistCapturedMasterPhoto: (ByteArray?, String) -> Unit = { masterBytes, fallbackBase64 ->
        val decodedBytes = masterBytes ?: runCatching { Base64.decode(fallbackBase64, Base64.DEFAULT) }.getOrNull()
        if (schoolId.isNotBlank() && decodedBytes != null && decodedBytes.isNotEmpty()) {
            LocalPhotoStore.saveStudentPhotoBytes(context, schoolId, student, decodedBytes)
            localPhotoRevision++
            val sizeKb = (decodedBytes.size / 1024).coerceAtLeast(1)
            Toast.makeText(
                context,
                if (isBangla) "HD ছবি ($sizeKb KB) সংরক্ষণ ও গুগল ড্রাইভে আপলোড শুরু হচ্ছে..."
                else "HD photo ($sizeKb KB) cached & syncing to Google Drive...",
                Toast.LENGTH_SHORT
            ).show()
            onUploadPhotoToDrive(student, decodedBytes)
            if (student.photoBase64.isNotBlank()) {
                onUpdateStudentRecord(student.copy(photoBase64 = "")) {}
            }
        } else if (schoolId.isNotBlank() && fallbackBase64.isNotBlank()) {
            LocalPhotoStore.saveStudentPhotoBase64(context, schoolId, student, fallbackBase64)
            localPhotoRevision++
        } else if (fallbackBase64.isNotBlank()) {
            onUpdateStudentRecord(student.copy(photoBase64 = fallbackBase64)) {}
        }
    }
    val persistCapturedPhotoBase64: (String) -> Unit = { encoded ->
        persistCapturedMasterPhoto(null, encoded)
    }

    val photoPickerActions = rememberCameraOrGalleryPhotoPicker(
        onCameraPhotoUriCaptured = { uri -> pendingCameraPhotoUri = uri },
        onGalleryPhotoUriPicked = { uri -> pendingCameraPhotoUri = uri },
        onPhotoBase64 = persistCapturedPhotoBase64
    )

    val currentIndex = remember(student.id, allStudents) {
        allStudents.indexOfFirst { it.id == student.id }
    }
    LaunchedEffect(schoolId, currentIndex, allStudents) {
        if (schoolId.isNotBlank() && currentIndex in allStudents.indices) {
            LocalPhotoStore.prefetchAdjacentPhotos(
                context = context,
                schoolId = schoolId,
                students = allStudents,
                centerIndex = currentIndex
            )
        }
    }
    val prevStudent = if (currentIndex > 0) allStudents[currentIndex - 1] else null
    val nextStudent = if (currentIndex in 0 until allStudents.lastIndex) allStudents[currentIndex + 1] else null

    val (filledCount, totalCount) = remember(student, customFields, subjects) {
        student.filledFieldProgress(customFields, subjects)
    }
    val commentsCount = remember(student) { student.sectorCommentsCount() }
    val attendancePct = student.attendancePercentage()

    val matchingSubjects = remember(subjects, student) {
        subjects.filter { sub ->
            sub.appliesToClass(student.classLevel) ||
                sub.fields.any { student.subjectValue(sub.id, it.fieldId).isNotBlank() }
        }
    }

    val normalizedExams = remember(examConfigs) {
        ExamDefaults.ensureThreeExams(examConfigs)
    }

    val classPeers = remember(student.classLevel, student.id, allStudents) {
        allStudents.filter { it.classLevel == student.classLevel }.ifEmpty { listOf(student) }
    }

    val heldExamIds = remember(classPeers, normalizedExams) {
        ExamResultCalculator.computeHeldExamIds(classPeers, normalizedExams)
    }

    val carriedBaseline = remember(student.id, student.customValues) {
        CarryForwardBaseline.decodeOrNull(student.customValues[CarryForwardBaseline.CUSTOM_VALUE_KEY])
    }

    val coachingProfile by produceState<StudentCoachingProfile?>(
        initialValue = null,
        student,
        classPeers,
        matchingSubjects,
        normalizedExams,
        carriedBaseline,
        isBangla
    ) {
        value = withContext(Dispatchers.Default) {
            val base = StudentCoachingAnalytics.buildStudentProfile(
                student = student,
                classPeers = classPeers,
                subjects = matchingSubjects,
                examConfigs = normalizedExams,
                isBangla = isBangla
            )
            LifelongPortfolioEngine.applyBaselineIfCurrentYearEmpty(
                profile = base,
                baseline = carriedBaseline,
                isBangla = isBangla
            )
        }
    }

    val lifelongPortfolio by produceState<LifelongStudentPortfolio?>(
        initialValue = null,
        student,
        lifelongHistory,
        matchingSubjects,
        normalizedExams,
        isBangla
    ) {
        value = withContext(Dispatchers.Default) {
            LifelongPortfolioEngine.buildPortfolio(
                currentStudent = student,
                historyRecords = lifelongHistory,
                subjects = matchingSubjects,
                examConfigs = normalizedExams,
                isBangla = isBangla,
                guardianMode = false
            )
        }
    }

    val termProgressPoints by produceState(
        emptyList<TermProgressMetric>(),
        student,
        normalizedExams,
        heldExamIds,
        strings
    ) {
        value = withContext(Dispatchers.Default) {
            normalizedExams.map { ex ->
                val sSummary = ExamResultCalculator.evaluateSingleStudentSummary(
                    exam = ex,
                    student = student,
                    highestBySubjectId = emptyMap(),
                    allExamConfigs = normalizedExams,
                    normalizedConfigs = normalizedExams,
                    heldExamIds = heldExamIds
                )
                TermProgressMetric(
                    termLabel = strings.localizeExamTitle(ex),
                    percentage = sSummary.percentage,
                    hasScore = sSummary.scoredCount > 0 || sSummary.outcome == ExamPassOutcome.FAIL,
                    passed = sSummary.outcome != ExamPassOutcome.FAIL
                )
            }
        }
    }

    val scorecardAxes = remember(coachingProfile) {
        coachingProfile?.scorecard5Metrics?.map { (lbl, pct) -> RadarAxisMetric(lbl, pct) }.orEmpty()
    }

    val subjectComparisons = remember(coachingProfile) {
        coachingProfile?.subjectMetrics?.map { m ->
            SubjectComparisonMetric(
                subjectName = m.subjectName,
                studentPct = m.avgPct,
                classAvgPct = m.classAvgPct
            )
        }.orEmpty()
    }

    val contSumBars = remember(coachingProfile) {
        coachingProfile?.subjectMetrics
            ?.filter { it.continuousPct != null || it.summativePct != null }
            ?.map { m ->
                ContSumBarMetric(
                    label = m.subjectName,
                    continuousPct = m.continuousPct,
                    summativePct = m.summativePct,
                    totalPct = m.avgPct,
                    hasAbsentOrFail = m.failCount > 0 || m.absCount > 0
                )
            }.orEmpty()
    }

    val dynamicSubjectBars = remember(student, matchingSubjects) {
        matchingSubjects.map { sub ->
            val pct = student.subjectPercentage(sub) ?: 0
            val filledInSub = sub.fields.count { student.subjectValue(sub.id, it.fieldId).isNotBlank() }
            HorizontalBarMetric(
                label = sub.name,
                percentage = pct,
                subtitle = "$filledInSub/${sub.fields.size} assessment field(s) recorded"
            )
        }
    }

    val portalInfoSummary = remember(student, customFields) {
        GovtPortalHelper.PRESET_FIELDS.associate { pf ->
            pf.id to GovtPortalHelper.resolveFieldValue(student, pf, customFields)
        }
    }

    val perfScore = coachingProfile?.let { it.examAvgPct ?: it.overallPct } ?: attendancePct

    val classBenchmark by produceState<AnonymizedClassBenchmark?>(
        initialValue = null,
        student.classLevel,
        classPeers,
        matchingSubjects,
        normalizedExams,
        isBangla
    ) {
        value = withContext(Dispatchers.Default) {
            FmScoutEngine.buildAnonymizedBenchmark(
                classLevel = student.classLevel,
                classPeers = classPeers,
                subjects = matchingSubjects,
                allExams = normalizedExams,
                onlyPublishedExams = false,
                isBangla = isBangla
            )
        }
    }

    val fmMetrics = remember(coachingProfile, normalizedExams, classBenchmark, attendanceLogs) {
        coachingProfile?.let { prof ->
            FmScoutEngine.buildScoutMetrics(
                profile = prof,
                allExams = normalizedExams,
                benchmark = classBenchmark,
                attendanceLogs = attendanceLogs,
                guardianMode = false
            )
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = student.primaryName().ifBlank { "Student Profile" },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val subtitleIdPrefix = if (student.uniqueStudentId.isNotBlank()) "${student.uniqueStudentId} • " else ""
                        Text(
                            text = "$subtitleIdPrefix${student.classLevel} • Roll ${student.rollNumber} • ${student.academicYear}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("profile_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Register")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { prevStudent?.let(onSelectOtherStudent) },
                        enabled = prevStudent != null
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous student")
                    }
                    IconButton(
                        onClick = { nextStudent?.let(onSelectOtherStudent) },
                        enabled = nextStudent != null
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next student")
                    }
                    IconButton(
                        onClick = onExportStudent,
                        modifier = Modifier.testTag("profile_export_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Export or share student profile")
                    }
                    if (canEditProfile) {
                        IconButton(
                            onClick = onEditStudent,
                            modifier = Modifier.testTag("profile_edit_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit student details", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            val isWide = maxWidth >= 720.dp

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 220.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Hero Identity + Form Badge + Govt Portal List + Passport Photo
                item(key = "profile_hero_card") {
                    val safeYear = student.academicYear.toInt().coerceIn(2000, 2100)
                    val stipendSubmitted = GovtPortalHelper.isSubmitted(student, GovtPortalType.STIPEND, safeYear)
                    val cubSubmitted = GovtPortalHelper.isSubmitted(student, GovtPortalType.CUB_SCOUT, safeYear)
                    val brnVal = portalInfoSummary["cf_govt_brn"].orEmpty()
                    val genderVal = portalInfoSummary["cf_govt_gender"].orEmpty()
                    val religionVal = portalInfoSummary["cf_govt_religion"].orEmpty()
                    val bloodVal = portalInfoSummary["cf_govt_blood_group"].orEmpty()
                    val fatherNidVal = portalInfoSummary["cf_govt_father_nid"].orEmpty()
                    val motherNidVal = portalInfoSummary["cf_govt_mother_nid"].orEmpty()
                    val mfsVal = portalInfoSummary["cf_govt_mfs_number"].orEmpty()
                    val mfsProviderVal = portalInfoSummary["cf_govt_mfs_provider"].orEmpty()
                    val cubPackVal = portalInfoSummary["cf_govt_cub_pack"].orEmpty()

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        ),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = student.primaryName().ifBlank { "Unnamed Student" },
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        coachingProfile?.let { prof ->
                                            FormTierBadge(tier = prof.formTier, isBangla = isBangla)
                                        }
                                    }
                                    val secondary = student.secondaryName()
                                    if (secondary.isNotBlank()) {
                                        Text(
                                            text = secondary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(bottom = 2.dp)
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.testTag("profile_unique_student_id")
                                        ) {
                                            Text(
                                                text = if (student.uniqueStudentId.isNotBlank()) {
                                                    "ID: ${student.uniqueStudentId}"
                                                } else if (isBangla) {
                                                    "ইউনিক আইডি: নির্ধারিত নয়"
                                                } else {
                                                    "Unique ID: Not Assigned"
                                                },
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (student.uniqueStudentId.isNotBlank()) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        if (student.uniqueStudentId.isBlank() && canEditProfile) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .clickable(enabled = !isSaving) {
                                                        val nextId = StudentUniqueIdGenerator.nextAvailableId(
                                                            existingStudents = allStudents,
                                                            year = safeYear
                                                        )
                                                        onUpdateStudentRecord(student.copy(uniqueStudentId = nextId)) {}
                                                    }
                                                    .testTag("profile_assign_unique_id_button")
                                            ) {
                                                Text(
                                                    text = if (isBangla) "আইডি দিন" else "Assign ID",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }

                                    val shiftVal = student.shiftLabel()
                                    val classRollDisplay = buildString {
                                        append("${strings.localizeClass(student.classLevel)} • Roll ${student.rollNumber.ifBlank { "—" }}")
                                        if (shiftVal.isNotBlank()) append(" • $shiftVal")
                                    }
                                    ProfileHeaderInfoLine(
                                        label = if (isBangla) "শ্রেণি, রোল ও শিফট" else "Class & Roll",
                                        value = classRollDisplay
                                    )
                                    ProfileHeaderInfoLine(
                                        label = if (isBangla) "পিতার নাম" else "Father",
                                        value = student.fatherNameEn.ifBlank { "—" } +
                                            if (fatherNidVal.isNotBlank()) " (NID: $fatherNidVal)" else "",
                                        onCopy = fatherNidVal.takeIf { it.isNotBlank() }?.let { nid ->
                                            {
                                                clipboardManager.setText(AnnotatedString(nid))
                                                Toast.makeText(context, if (isBangla) "কপি হয়েছে (Copied!)" else "Copied!", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        copyTestTag = "profile_copy_father_nid_button"
                                    )
                                    ProfileHeaderInfoLine(
                                        label = if (isBangla) "মাতার নাম" else "Mother",
                                        value = student.motherNameEn.ifBlank { "—" } +
                                            if (motherNidVal.isNotBlank()) " (NID: $motherNidVal)" else "",
                                        onCopy = motherNidVal.takeIf { it.isNotBlank() }?.let { nid ->
                                            {
                                                clipboardManager.setText(AnnotatedString(nid))
                                                Toast.makeText(context, if (isBangla) "কপি হয়েছে (Copied!)" else "Copied!", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        copyTestTag = "profile_copy_mother_nid_button"
                                    )
                                    ProfileHeaderInfoLine(
                                        label = if (isBangla) "ফোন" else "Phone",
                                        value = if (student.guardianPhone.isBlank()) {
                                            "—"
                                        } else {
                                            "${student.guardianPhone} (${MessagingPlatforms.displayLabel(student.resolvedMessagingPlatform(), isBangla)})"
                                        },
                                        onCopy = student.guardianPhone.takeIf { it.isNotBlank() }?.let { phoneStr ->
                                            {
                                                clipboardManager.setText(AnnotatedString(phoneStr.trim()))
                                                Toast.makeText(context, if (isBangla) "কপি হয়েছে (Copied!)" else "Copied!", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        copyTestTag = "profile_copy_phone_button"
                                    )
                                    if (student.guardianPhone.isNotBlank()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    ContactsAndGroupHelper.openSingleContactInsert(
                                                        context = context,
                                                        student = student,
                                                        schoolName = teacherProfile?.schoolName.orEmpty(),
                                                        isBangla = isBangla
                                                    )
                                                }
                                                .testTag("student_save_phone_contact_btn")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Contacts,
                                                    contentDescription = if (isBangla) "ফোনে কন্ট্যাক্ট সেভ করুন" else "Save Contact to Phone",
                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = if (isBangla) "ফোনে সেভ করুন" else "Save Contact",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                    }
                                    ProfileHeaderInfoLine(
                                        label = if (isBangla) "জন্ম নিবন্ধন (BRN)" else "Online BRN",
                                        value = brnVal.ifBlank { "—" },
                                        onCopy = brnVal.takeIf { it.isNotBlank() }?.let { brn ->
                                            {
                                                clipboardManager.setText(AnnotatedString(brn))
                                                Toast.makeText(context, if (isBangla) "কপি হয়েছে (Copied!)" else "Copied!", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        copyTestTag = "profile_copy_brn_button"
                                    )
                                    if (student.dateOfBirth.isNotBlank()) {
                                        ProfileHeaderInfoLine(
                                            label = if (isBangla) "জন্ম তারিখ" else "DOB",
                                            value = student.dateOfBirth
                                        )
                                    }
                                    if (genderVal.isNotBlank() || religionVal.isNotBlank() || bloodVal.isNotBlank()) {
                                        val extraDemo = listOfNotNull(
                                            genderVal.takeIf { it.isNotBlank() },
                                            religionVal.takeIf { it.isNotBlank() },
                                            bloodVal.takeIf { it.isNotBlank() }?.let { "Blood: $it" }
                                        ).joinToString(" • ")
                                        ProfileHeaderInfoLine(
                                            label = if (isBangla) "পোর্টাল তথ্য" else "Stipend/Cub",
                                            value = extraDemo
                                        )
                                    }
                                    if (mfsVal.isNotBlank() || cubPackVal.isNotBlank()) {
                                        val accountStr = buildString {
                                            if (mfsVal.isNotBlank()) {
                                                append("MFS: $mfsVal")
                                                if (mfsProviderVal.isNotBlank()) append(" ($mfsProviderVal)")
                                            }
                                            if (cubPackVal.isNotBlank()) {
                                                if (isNotEmpty()) append(" • ")
                                                append("Cub: $cubPackVal")
                                            }
                                        }
                                        ProfileHeaderInfoLine(
                                            label = if (isBangla) "উপবৃত্তি/কাব" else "Portal A/C",
                                            value = accountStr,
                                            onCopy = mfsVal.takeIf { it.isNotBlank() }?.let { mfs ->
                                                {
                                                    clipboardManager.setText(AnnotatedString(mfs))
                                                    Toast.makeText(context, if (isBangla) "কপি হয়েছে (Copied!)" else "Copied!", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            copyTestTag = "profile_copy_mfs_button"
                                        )
                                    }
                                }

                                // 3:4 Passport Photo Box with Camera Badge
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 100.dp, height = 133.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .border(
                                                width = 2.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .clickable(enabled = canEditProfile) { showPhotoSourceDialog = true }
                                            .testTag("profile_photo_box"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (photoBitmap != null) {
                                            Image(
                                                bitmap = photoBitmap,
                                                contentDescription = "${student.primaryName()} passport photograph",
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.padding(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Person,
                                                    contentDescription = "No passport photo",
                                                    modifier = Modifier.size(34.dp),
                                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                                )
                                                Text(
                                                    text = if (canEditProfile) {
                                                        if (isBangla) "ছবি যোগ\nকরুন" else "Tap to\nAdd Photo"
                                                    } else {
                                                        if (isBangla) "ছবি নেই" else "No Photo"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        if (isSyncingPhoto) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.align(Alignment.Center)
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier
                                                        .padding(6.dp)
                                                        .size(20.dp),
                                                    strokeWidth = 2.dp
                                                )
                                            }
                                        }

                                        if (student.drivePhotoFileId.isNotBlank()) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                                                shape = RoundedCornerShape(bottomEnd = 8.dp),
                                                modifier = Modifier.align(Alignment.TopStart)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CloudDone,
                                                    contentDescription = "Synced to Google Drive",
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier
                                                        .padding(4.dp)
                                                        .size(13.dp)
                                                )
                                            }
                                        }

                                        if (canEditProfile) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                                                shape = RoundedCornerShape(topStart = 10.dp),
                                                modifier = Modifier.align(Alignment.BottomEnd)
                                            ) {
                                                IconButton(
                                                    onClick = { showPhotoSourceDialog = true },
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .testTag("profile_camera_badge_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.CameraAlt,
                                                        contentDescription = strings.captureWithCamera,
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Metric Chips & Portal Badges
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(10.dp)) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(if (isBangla) "গড়" else "Overall", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            "$perfScore%",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = scoreTierColor(perfScore, (coachingProfile?.totalFailures ?: 0) > 0)
                                        )
                                    }
                                }
                                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(10.dp)) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(if (isBangla) "হাজিরা" else "Attend", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            "$attendancePct%",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(10.dp)) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Fields", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            "$filledCount/$totalCount",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                                if (stipendSubmitted) {
                                    Surface(color = SemanticPassGreenContainer, shape = RoundedCornerShape(10.dp)) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SemanticOnPassGreenContainer, modifier = Modifier.size(13.dp))
                                            Text(
                                                text = if (isBangla) "উপবৃত্তি জমা" else "Stipend ✓",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = SemanticOnPassGreenContainer
                                            )
                                        }
                                    }
                                }
                                if (cubSubmitted) {
                                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp)) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(13.dp))
                                            Text(
                                                text = if (isBangla) "কাব স্কাউট জমা" else "Cub Scout ✓",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }
                                if (student.isScholarshipSelected(safeYear)) {
                                    val schLabel = student.scholarshipBadgeText(isBangla, safeYear)
                                    Surface(
                                        color = Color(0xFFFEF3C7),
                                        border = BorderStroke(1.dp, Color(0xFFD97706)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("profile_scholarship_selected_badge")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(13.dp))
                                            Text(
                                                text = schLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF78350F)
                                            )
                                        }
                                    }
                                }
                            }

                            if (archiveLockMessage.isNotBlank() || isMarksArchiveLocked) {
                                Surface(
                                    color = if (isMarksArchiveLocked) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = if (isMarksArchiveLocked) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = archiveLockMessage.ifBlank {
                                                if (isBangla) "আর্কাইভ করা বছরের মার্কশিট শুধু পড়া যাবে।"
                                                else "Archived academic year marks are read-only."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isMarksArchiveLocked) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }
                                }
                            }

                            // Action Row: Edit | Share Profile (CV) | Open Marksheet
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (canEditProfile) {
                                    OutlinedButton(
                                        onClick = onEditStudent,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .height(44.dp)
                                            .testTag("profile_edit_full_button")
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isBangla) "সম্পাদনা" else "Edit", maxLines = 1)
                                    }
                                }
                                Button(
                                    onClick = onExportStudent,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("profile_share_button")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        if (isBangla) "প্রোফাইল শেয়ার" else "Share Profile",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { onOpenMarksheet(false) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("profile_share_marksheet_button")
                                ) {
                                    Icon(Icons.Rounded.Grade, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        if (isBangla) "মার্কশিট খুলুন" else "Marksheet",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Crisp 4-Page Selector Bar
                item(key = "profile_4page_selector") {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ProfilePage.entries.forEachIndexed { idx, page ->
                            SegmentedButton(
                                selected = activePage == page,
                                onClick = { activePage = page },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = ProfilePage.entries.size
                                ),
                                icon = {
                                    Icon(
                                        imageVector = when (page) {
                                            ProfilePage.SCOUT -> Icons.Rounded.SportsScore
                                            ProfilePage.TRENDS -> Icons.Rounded.Insights
                                            ProfilePage.COACHING -> Icons.Rounded.Psychology
                                            ProfilePage.BIO -> Icons.Rounded.Badge
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                modifier = Modifier.testTag("profile_page_${page.name.lowercase()}")
                            ) {
                                Text(
                                    text = page.label(isBangla),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                // 3. Active Page Content (with 2-column Tablet Adaptive Layout!)
                when (activePage) {
                    ProfilePage.SCOUT -> {
                        item(key = "scout_page_main") {
                            val leftPane: @Composable (Modifier) -> Unit = { mod ->
                                Column(modifier = mod, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    val prof = coachingProfile
                                    if (prof == null) {
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                            shape = RoundedCornerShape(18.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                                androidx.compose.material3.CircularProgressIndicator()
                                            }
                                        }
                                    } else {
                                        fmMetrics?.let { metrics ->
                                            FmScoutingShieldCard(
                                                metrics = metrics,
                                                studentName = student.primaryName(),
                                                subtitle = "${student.classLevel} • Roll ${student.rollNumber} • ${student.academicYear}",
                                                isBangla = isBangla,
                                                guardianMode = false
                                            )
                                        }
                                        ScoutQuickSummaryCard(
                                            profile = prof,
                                            isBangla = isBangla,
                                            onJumpToCoaching = { activePage = ProfilePage.COACHING }
                                        )
                                        ReportCardFeedbackSummaryCard(
                                            profile = prof,
                                            isBangla = isBangla,
                                            sharePlatformLabel = MessagingPlatforms.displayLabel(
                                                student.resolvedMessagingPlatform(),
                                                isBangla
                                            ),
                                            onCopySummary = { txt ->
                                                clipboardManager.setText(AnnotatedString(txt))
                                                Toast.makeText(
                                                    context,
                                                    if (isBangla) "মূল্যায়ন কপি হয়েছে" else "Feedback copied!",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
                                            onShareWhatsApp = { txt ->
                                                val fullMsg = buildString {
                                                    appendLine("*${student.primaryName()}* (${student.classLevel}, Roll ${student.rollNumber})")
                                                    append(txt)
                                                }
                                                ParentMessagingHelper.sendToParentPreferredApp(
                                                    context = context,
                                                    singlePhone = student.guardianPhone.ifBlank { null },
                                                    message = fullMsg,
                                                    preferredPlatform = student.resolvedMessagingPlatform()
                                                )
                                            },
                                            onApplyToOverviewComment = if (canEditProfile) {
                                                { txt -> overviewDraft = txt }
                                            } else null
                                        )
                                    }
                                }
                            }

                            val rightPane: @Composable (Modifier) -> Unit = { mod ->
                                Column(modifier = mod, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = if (isBangla) "৫-সূচক স্কাউট ওয়েব বনাম শ্রেণি গড়" else "5-Metric Radar vs. Class Avg",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            PentagonRadarChart(
                                                axes = scorecardAxes,
                                                comparisonAxes = classBenchmark?.scorecard5ClassAvg?.map { RadarAxisMetric(it.first, it.second) },
                                                primaryLabel = student.primaryName(),
                                                comparisonLabel = if (isBangla) "শ্রেণির গড়" else "Class Avg"
                                            )
                                            HorizontalDivider()
                                            CoachingScorecardBars(axes = scorecardAxes)
                                        }
                                    }

                                    fmMetrics?.let { metrics ->
                                        TrophyCabinetCard(
                                            badges = metrics.trophies,
                                            isBangla = isBangla
                                        )
                                    }

                                    // Teacher Overview & Performance Comment
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                        border = androidx.compose.foundation.BorderStroke(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                        ),
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = strings.profileOverviewCommentTitle,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            OutlinedTextField(
                                                value = overviewDraft,
                                                onValueChange = { if (canEditProfile) overviewDraft = it },
                                                readOnly = !canEditProfile,
                                                placeholder = { Text(strings.profileOverviewCommentHint) },
                                                minLines = 2,
                                                maxLines = 5,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .bringIntoViewOnFocus()
                                                    .testTag("profile_overview_comment_input")
                                            )
                                            if (canEditProfile) {
                                                val isDirtyComment = overviewDraft.trim() != student.overviewComment().trim()
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = if (isDirtyComment) "Unsaved changes" else "Saved to student profile",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isDirtyComment) MaterialTheme.colorScheme.tertiary else SemanticPassGreen
                                                    )
                                                    Button(
                                                        onClick = {
                                                            onUpdateStudentRecord(student.withOverviewComment(overviewDraft)) {
                                                                Toast.makeText(context, "Overview comment saved.", Toast.LENGTH_SHORT).show()
                                                            }
                                                        },
                                                        enabled = !isSaving && (isDirtyComment || overviewDraft.isNotBlank()),
                                                        modifier = Modifier.testTag("profile_save_overview_comment_button")
                                                    ) {
                                                        Text("${strings.saveButton} Comment")
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Teacher-Controlled Auto-Generated Student Guidance (normalized by fullMarks)
                                    StudentGuidanceEditorCard(
                                        student = student,
                                        examConfigs = examConfigs,
                                        isBangla = isBangla,
                                        canEdit = canEditProfile,
                                        isSaving = isSaving,
                                        onSaveGuidance = { updated ->
                                            onUpdateStudentRecord(updated) {
                                                Toast.makeText(
                                                    context,
                                                    if (isBangla) "শিক্ষার্থী নির্দেশনা সেভ হয়েছে।" else "Student guidance saved.",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    )
                                }
                            }

                            if (isWide) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    leftPane(Modifier.weight(1f))
                                    rightPane(Modifier.weight(1f))
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    leftPane(Modifier.fillMaxWidth())
                                    rightPane(Modifier.fillMaxWidth())
                                }
                            }
                        }

                        item(key = "profile_daily_diary_card") {
                            StudentDailyDiaryCard(
                                schoolId = schoolId,
                                student = student,
                                diaries = dailyDiaries,
                                isBangla = isBangla,
                                isTeacherMode = true,
                                canEditOrDeleteDiary = canEditOrDeleteDiary,
                                onAddIndividualDiary = if (onSaveDailyDiary != null) {
                                    {
                                        editingDiary = null
                                        showDiaryComposer = true
                                    }
                                } else null,
                                onEditDiary = if (onSaveDailyDiary != null) {
                                    { entry ->
                                        editingDiary = entry
                                        showDiaryComposer = true
                                    }
                                } else null,
                                onDeleteDiary = onDeleteDailyDiary
                            )
                        }
                    }

                    ProfilePage.TRENDS -> {
                        item(key = "trends_row_1") {
                            val cardTerm: @Composable (Modifier) -> Unit = { mod ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = mod
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = if (isBangla) "১. তিন প্রান্তিকের ফর্ম ও অগ্রগতি (৩৩% পাস)" else "1. Three-Term Form Trend (33% Pass Line)",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        ExamTermProgressChart(points = termProgressPoints)
                                    }
                                }
                            }

                            val cardContSum: @Composable (Modifier) -> Unit = { mod ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = mod
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = if (isBangla) "২. ধারাবাহিক বনাম সামষ্টিক তুলনা" else "2. Continuous vs. Summative Split",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        SubjectContSumGroupedChart(
                                            items = contSumBars,
                                            continuousLabel = if (isBangla) "ধারাবাহিক %" else "Continuous %",
                                            summativeLabel = if (isBangla) "সামষ্টিক %" else "Summative %"
                                        )
                                    }
                                }
                            }

                            if (isWide) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    cardTerm(Modifier.weight(1f))
                                    cardContSum(Modifier.weight(1f))
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    cardTerm(Modifier.fillMaxWidth())
                                    cardContSum(Modifier.fillMaxWidth())
                                }
                            }
                        }

                        item(key = "trends_row_2") {
                            val cardVsClass: @Composable (Modifier) -> Unit = { mod ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = mod
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = if (isBangla) "৩. বিষয়ভিত্তিক নম্বর বনাম শ্রেণির গড়" else "3. Subject Score vs. Class Average",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (subjectComparisons.isEmpty()) {
                                            Text(
                                                text = if (isBangla) "মার্কশিটে বা বিষয় ফিল্ডে নম্বর দিলে তুলনামূলক গ্রাফ দেখা যাবে।" else "Enter exam or subject marks to compare against class peers.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            SubjectComparisonBarChart(
                                                items = subjectComparisons,
                                                studentLabel = if (isBangla) "শিক্ষার্থী %" else "Student %",
                                                classAvgLabel = if (isBangla) "শ্রেণির গড় %" else "Class Avg %"
                                            )
                                        }
                                    }
                                }
                            }

                            val cardPieAndHeatmap: @Composable (Modifier) -> Unit = { mod ->
                                StudentBreakdownPieBarCard(
                                    student = student,
                                    attendancePct = attendancePct,
                                    perfScore = perfScore,
                                    subjectBars = dynamicSubjectBars,
                                    isBangla = isBangla,
                                    modifier = mod
                                )
                            }

                            if (isWide) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    cardVsClass(Modifier.weight(1f))
                                    cardPieAndHeatmap(Modifier.weight(1f))
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    cardVsClass(Modifier.fillMaxWidth())
                                    cardPieAndHeatmap(Modifier.fillMaxWidth())
                                }
                            }
                        }

                        item(key = "trends_heatmap_and_whatif") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                lifelongPortfolio?.takeIf { it.snapshotsAsc.size >= 2 || it.carriedBaseline != null }?.let { port ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = if (isBangla) "৫. বহুবর্ষীয় ধারাবাহিক গ্রাফ (${port.uniqueStudentId.ifBlank { student.academicYear.toString() }})" else "5. Multi-Year Lifelong Growth",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            LifelongGrowthBarChart(
                                                snapshotsAsc = port.snapshotsAsc,
                                                isBangla = isBangla
                                            )
                                        }
                                    }
                                }
                                AttendanceCalendarHeatmapCard(
                                    cells = fmMetrics?.heatmapCells.orEmpty(),
                                    daysPresent = student.daysPresent,
                                    totalSchoolDays = student.totalSchoolDays,
                                    isBangla = isBangla
                                )
                                coachingProfile?.let { prof ->
                                    val whatIfInputs = remember(prof) { WhatIfScoreCalculator.buildSubjectInputs(prof) }
                                    if (whatIfInputs.isNotEmpty()) {
                                        WhatIfScoreSimulatorCard(
                                            inputs = whatIfInputs,
                                            benchmark = classBenchmark,
                                            isBangla = isBangla
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ProfilePage.COACHING -> {
                        item(key = "coaching_and_talents") {
                            val planCard: @Composable (Modifier) -> Unit = { mod ->
                                val prof = coachingProfile
                                if (prof == null) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = mod
                                    ) {
                                        Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                            androidx.compose.material3.CircularProgressIndicator()
                                        }
                                    }
                                } else {
                                    RiskReasonsAndActionPlanSection(
                                        profile = prof,
                                        isBangla = isBangla,
                                        modifier = mod
                                    )
                                }
                            }
                            val talentsCard: @Composable (Modifier) -> Unit = { mod ->
                                CoCurricularTalentsEditorCard(
                                    student = student,
                                    isBangla = isBangla,
                                    isSaving = isSaving,
                                    isAdmin = canEditProfile,
                                    onSaveTalents = { updatedStudent ->
                                        onUpdateStudentRecord(updatedStudent) {
                                            Toast.makeText(
                                                context,
                                                if (isBangla) "প্রতিভা ও আগ্রহ সংরক্ষিত হয়েছে!" else "Talents & interests saved!",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    modifier = mod
                                )
                            }

                            if (isWide) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    planCard(Modifier.weight(1f))
                                    talentsCard(Modifier.weight(1f))
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    planCard(Modifier.fillMaxWidth())
                                    talentsCard(Modifier.fillMaxWidth())
                                }
                            }
                        }

                        item(key = "coaching_voice_observations") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                lifelongPortfolio?.let { port ->
                                    LifelongCareerTimelineCard(
                                        portfolio = port,
                                        isBangla = isBangla,
                                        guardianMode = false
                                    )
                                }
                                VoiceObservationLogCard(
                                    student = student,
                                    isBangla = isBangla,
                                    isSaving = isSaving,
                                    isAdmin = canEditProfile,
                                    onSaveStudent = onUpdateStudentRecord,
                                    onCopyToOverviewComment = if (canEditProfile) {
                                        { txt ->
                                            overviewDraft = txt
                                            activePage = ProfilePage.SCOUT
                                        }
                                    } else null
                                )
                            }
                        }
                    }

                    ProfilePage.BIO -> {
                        item(key = "bio_attendance_panel") {
                            StudentAttendancePercentagePanel(
                                student = student,
                                attendanceLogs = attendanceLogs,
                                isAdmin = canEditProfile,
                                isSaving = isSaving,
                                onUpdateStudentDays = onUpdateStudentRecord
                            )
                        }

                        item(key = "bio_subjects_and_custom") {
                            val subjectsCard: @Composable (Modifier) -> Unit = { mod ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = mod
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "Subjects & Assessment Details (${matchingSubjects.size})",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (matchingSubjects.isEmpty()) {
                                            Text(
                                                text = "No subjects configured for ${student.classLevel} yet.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            matchingSubjects.forEach { subject ->
                                                val subPct = student.subjectPercentage(subject)
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surface,
                                                    shape = RoundedCornerShape(14.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(12.dp),
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = subject.name,
                                                                style = MaterialTheme.typography.titleSmall,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                            Surface(
                                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                                shape = RoundedCornerShape(8.dp)
                                                            ) {
                                                                Text(
                                                                    text = if (subPct != null) "$subPct%" else "Not Scored",
                                                                    fontFamily = JetBrainsMonoFontFamily,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                                )
                                                            }
                                                        }
                                                        if (subPct != null) {
                                                            LinearProgressIndicator(
                                                                progress = { (subPct / 100f).coerceIn(0f, 1f) },
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .height(5.dp)
                                                                    .clip(RoundedCornerShape(3.dp))
                                                            )
                                                        }
                                                        if (subject.fields.isEmpty()) {
                                                            Text(
                                                                text = "No assessment fields created in ${subject.name}.",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        } else {
                                                            subject.fields.forEach { f ->
                                                                val raw = student.subjectValue(subject.id, f.fieldId).ifBlank { "—" }
                                                                val note = student.noteForKey("sf_${subject.id}__${f.fieldId}")
                                                                val displayVal = if (f.maxMarks > 0 && raw != "—") "$raw / ${f.maxMarks}" else raw
                                                                DossierDetailRow(f.label, displayVal, note)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            val customFieldsCard: @Composable (Modifier) -> Unit = { mod ->
                                val groupedCustom = remember(customFields) { customFields.groupBy { it.category } }
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = mod
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Flexible Category Fields (${customFields.size})",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (customFields.isEmpty()) {
                                            Text(
                                                text = "No extra flexible category fields added yet.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            groupedCustom.forEach { (category, fields) ->
                                                Text(
                                                    text = category,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                fields.forEach { cf ->
                                                    DossierDetailRow(
                                                        label = cf.label,
                                                        value = student.customValue(cf.id).ifBlank { "—" },
                                                        note = student.noteForKey("cf_${cf.id}")
                                                    )
                                                }
                                                HorizontalDivider()
                                            }
                                        }
                                    }
                                }
                            }

                            if (isWide) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    subjectsCard(Modifier.weight(1f))
                                    customFieldsCard(Modifier.weight(1f))
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    subjectsCard(Modifier.fillMaxWidth())
                                    customFieldsCard(Modifier.fillMaxWidth())
                                }
                            }
                        }

                        item(key = "bio_fixed_yearly") {
                            if (isWide) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    FixedCoreDossierCard(student, Modifier.weight(1f))
                                    YearlyDossierCard(student, attendancePct, filledCount, totalCount, commentsCount, Modifier.weight(1f))
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    FixedCoreDossierCard(student, Modifier.fillMaxWidth())
                                    YearlyDossierCard(student, attendancePct, filledCount, totalCount, commentsCount, Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDiaryComposer && onSaveDailyDiary != null) {
        DailyDiaryComposerDialog(
            schoolId = schoolId,
            academicYear = student.academicYear,
            allStudents = allStudents,
            subjects = subjects,
            initialDiary = editingDiary,
            preselectedStudent = if (editingDiary == null) student else null,
            isBangla = isBangla,
            isSaving = isSaving,
            onSave = { draft ->
                onSaveDailyDiary(draft) {
                    showDiaryComposer = false
                    editingDiary = null
                }
            },
            onDismiss = {
                showDiaryComposer = false
                editingDiary = null
            }
        )
    }

    if (showPhotoSourceDialog) {
        AlertDialog(
            onDismissRequest = { showPhotoSourceDialog = false },
            title = { Text(strings.pickPhotoSourceTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            showPhotoSourceDialog = false
                            photoPickerActions.launchCamera()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_take_camera_photo_button")
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.captureWithCamera)
                    }
                    OutlinedButton(
                        onClick = {
                            showPhotoSourceDialog = false
                            photoPickerActions.launchGallery()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_choose_gallery_photo_button")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.chooseFromGallery)
                    }
                    if (photoBitmap != null) {
                        FilledTonalButton(
                            onClick = {
                                showPhotoSourceDialog = false
                                scope.launch {
                                    val tempUri = withContext(Dispatchers.IO) {
                                        val bytes = LocalPhotoStore.ensureStudentPhotoBytesAsync(context, schoolId, student)
                                        if (bytes != null && bytes.isNotEmpty()) {
                                            StudentPhotoHelper.createTempPhotoUriFromBytes(context, bytes)
                                        } else null
                                    }
                                    if (tempUri != null) {
                                        pendingCameraPhotoUri = tempUri
                                    } else {
                                        Toast.makeText(
                                            context,
                                            if (isBangla) "ছবি প্রসেস করা যায়নি।" else "Could not load photo for background editing.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("profile_enhance_bg_photo_button")
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBangla) "ব্যাকগ্রাউন্ড ও রঙ পরিবর্তন করুন" else "Change Background Color")
                        }
                        FilledTonalButton(
                            onClick = {
                                showPhotoSourceDialog = false
                                scope.launch {
                                    val bytes = withContext(Dispatchers.IO) {
                                        LocalPhotoStore.ensureStudentPhotoBytesAsync(context, schoolId, student)
                                    }
                                    if (bytes != null && bytes.isNotEmpty()) {
                                        val res = withContext(Dispatchers.IO) {
                                            GoogleDrivePhotoService.savePortalPhotoToDevicePictures(context, student, bytes)
                                        }
                                        res.onSuccess {
                                            Toast.makeText(
                                                context,
                                                if (isBangla) "পোর্টালের ছবি (≤১০০ KB) Pictures/MySchool_Portals ফোল্ডারে সেভ হয়েছে!"
                                                else "Portal photo (≤100 KB) saved to Pictures/MySchool_Portals!",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }.onFailure { err ->
                                            Toast.makeText(context, err.message ?: "Failed to save portal photo.", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("profile_save_portal_photo_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBangla) "সরকারি পোর্টালের জন্য ছবি সেভ (≤100 KB)" else "Save Photo for Govt Portal (≤100 KB)")
                        }
                    }
                    if (student.drivePhotoFileId.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                showPhotoSourceDialog = false
                                val viewUrl = GoogleDrivePhotoService.directViewUrl(student.drivePhotoFileId)
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(viewUrl)))
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("profile_view_drive_photo_button")
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBangla) "গুগল ড্রাইভে ছবি দেখুন" else "Open Photo in Google Drive")
                        }
                    }
                    if (photoBitmap != null || student.drivePhotoFileId.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                showPhotoSourceDialog = false
                                onDeleteStudentPhoto(student) {
                                    localPhotoRevision++
                                    remoteDriveBitmap = null
                                }
                                if (student.photoBase64.isNotBlank()) {
                                    onUpdateStudentRecord(student.copy(photoBase64 = "")) {}
                                }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("profile_delete_photo_button")
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBangla) "ছবি ডিলিট করুন (ফোন ও ড্রাইভ)" else "Delete Photo (Phone & Drive)")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showPhotoSourceDialog = false }) {
                    Text(strings.cancelButton)
                }
            }
        )
    }

    val capturedUri = pendingCameraPhotoUri
    if (capturedUri != null) {
        CameraPhotoBackgroundDialog(
            capturedUri = capturedUri,
            onSelectPhotoBase64 = { selectedBase64 ->
                pendingCameraPhotoUri = null
                persistCapturedPhotoBase64(selectedBase64)
            },
            onSelectMasterPhotoBytes = { hdBytes, compactFallbackB64 ->
                pendingCameraPhotoUri = null
                persistCapturedMasterPhoto(hdBytes, compactFallbackB64)
            },
            onDismiss = { pendingCameraPhotoUri = null }
        )
    }
}

@Composable
private fun ProfileHeaderInfoLine(
    label: String,
    value: String,
    onCopy: (() -> Unit)? = null,
    copyTestTag: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
            modifier = Modifier.width(88.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(1f)
        )
        if (onCopy != null) {
            IconButton(
                onClick = onCopy,
                modifier = Modifier
                    .size(32.dp)
                    .let { m -> if (!copyTestTag.isNullOrBlank()) m.testTag(copyTestTag) else m }
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy $label",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun StudentBreakdownPieBarCard(
    student: StudentRecord,
    attendancePct: Int,
    perfScore: Int,
    subjectBars: List<HorizontalBarMetric>,
    isBangla: Boolean,
    modifier: Modifier = Modifier
) {
    val presentDays = student.daysPresent.toInt().coerceAtLeast(0)
    val absentDays = (student.totalSchoolDays - student.daysPresent).toInt().coerceAtLeast(0)
    val pieSlices = listOf(
        PieTierSlice(if (isBangla) "উপস্থিত" else "Present Days", presentDays, SemanticPassGreen),
        PieTierSlice(if (isBangla) "অনুপস্থিত" else "Absent Days", absentDays, MaterialTheme.colorScheme.error)
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isBangla) "৪. উপস্থিতি ডোনাট ও শ্রেণি-দক্ষতা" else "4. Attendance Donut & Class Skill Bars",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            PerformancePieChart(
                slices = pieSlices,
                centerValue = "$attendancePct%",
                centerLabel = if (isBangla) "হাজিরা" else "Attendance"
            )
            if (subjectBars.isNotEmpty()) {
                HorizontalDivider()
                HorizontalMetricBarChart(items = subjectBars)
            } else {
                Text(
                    text = if (isBangla) "সার্বিক স্কোর: $perfScore% • মার্কশিট থেকে সব বিষয় অটো হিসাব হয়।" else "Overall Score: $perfScore% • Calculated automatically from marksheet records.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FixedCoreDossierCard(
    student: StudentRecord,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Fixed Core Details",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            DossierDetailRow("Student Name (BN)", student.studentNameBn.ifBlank { "—" }, student.noteForKey("fixed_name_bn"))
            DossierDetailRow("Student Name (EN / Optional)", student.studentNameEn.ifBlank { "—" }, student.noteForKey("fixed_name_en"))
            DossierDetailRow("Father's Name", student.fatherNameEn.ifBlank { "—" }, student.noteForKey("fixed_father"))
            DossierDetailRow("Mother's Name", student.motherNameEn.ifBlank { "—" }, student.noteForKey("fixed_mother"))
            DossierDetailRow("Date of Birth", student.dateOfBirth.ifBlank { "—" }, student.noteForKey("fixed_dob"))
            val phoneDisplay = if (student.guardianPhone.isBlank()) {
                "—"
            } else {
                "${student.guardianPhone} (${MessagingPlatforms.displayLabel(student.resolvedMessagingPlatform())})"
            }
            DossierDetailRow("Phone Number", phoneDisplay, student.noteForKey("fixed_phone"))
            DossierDetailRow("Address", student.effectiveAddress().ifBlank { "—" }, student.noteForKey("fixed_address"))
        }
    }
}

@Composable
private fun YearlyDossierCard(
    student: StudentRecord,
    attendancePct: Int,
    filledCount: Int,
    totalCount: Int,
    commentsCount: Int,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Yearly Academic Details (${student.academicYear})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            DossierDetailRow("Academic Year", student.academicYear.toString(), student.noteForKey("yearly_year"))
            DossierDetailRow("Class Name", student.classLevel, student.noteForKey("yearly_class"))
            DossierDetailRow("Roll Number", student.rollNumber.ifBlank { "—" }, student.noteForKey("yearly_roll"))
            if (student.nextYearRollNumber.isNotBlank()) {
                DossierDetailRow("Next Year Roll (${student.academicYear + 1})", student.nextYearRollNumber, student.noteForKey("yearly_next_roll"))
            }
            DossierDetailRow(
                "Attendance",
                if (student.totalSchoolDays > 0) "${student.daysPresent} / ${student.totalSchoolDays} days ($attendancePct%)" else "—",
                student.noteForKey("yearly_attendance")
            )
            DossierDetailRow("Promotion Status", student.promotionStatus.ifBlank { "—" }, student.noteForKey("yearly_promotion"))
            DossierDetailRow("Completeness", "$filledCount / $totalCount sectors • $commentsCount notes", "")
        }
    }
}

@Composable
private fun DossierDetailRow(
    label: String,
    value: String,
    note: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(0.45f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(0.55f)
            )
        }
        if (note.isNotBlank()) {
            Text(
                text = "Note: $note",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}
