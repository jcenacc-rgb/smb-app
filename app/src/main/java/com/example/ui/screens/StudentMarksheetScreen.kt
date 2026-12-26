package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassExamResultSheet
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamPassOutcome
import com.example.data.model.ExamResultCalculator
import com.example.data.model.ExamTermConfig
import com.example.data.model.MarkValidation
import com.example.data.model.MessagingPlatforms
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.data.model.SubjectEvaluation
import com.example.data.model.TeacherProfile
import com.example.export.ReportExporter
import com.example.messaging.ParentMessagingHelper
import com.example.ui.components.MarksheetCustomizerDialog
import com.example.ui.components.MarksheetFormTableCard
import com.example.ui.components.MarksheetImportDialog
import com.example.ui.components.StudentGuidanceEditorCard
import com.example.ui.components.bringIntoViewOnFocus
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.LocalPhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dedicated Full-Screen Marksheet Page launched from [StudentProfileScreen].
 * Separates heavy marksheet viewing, 3-term comparison, sharing, and lag-free LazyColumn
 * mark entry away from the Student Profile screen so both screens stay fast and uncluttered.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentMarksheetScreen(
    schoolId: String = "",
    student: StudentRecord,
    allStudents: List<StudentRecord>,
    examConfigs: List<ExamTermConfig>,
    schoolSubjects: List<SubjectDefinition>,
    teacherProfile: TeacherProfile? = null,
    isAdmin: Boolean,
    canEditMarks: Boolean = isAdmin,
    isSaving: Boolean,
    initialEditMode: Boolean = false,
    isMarksArchiveLocked: Boolean = false,
    archiveLockMessage: String = "",
    onSelectOtherStudent: (StudentRecord) -> Unit,
    onSaveStudentMarks: (StudentRecord, onSuccess: () -> Unit) -> Unit,
    onSaveExamConfigs: (List<ExamTermConfig>, onSuccess: () -> Unit) -> Unit,
    onRegainUnlinkedMarksToSubject: ((examId: String, classLevel: String, sourceSubjectId: String, targetSubjectId: String, targetSubjectName: String, onSuccess: () -> Unit) -> Unit)? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val isBn = strings.language == AppLanguage.BN
    val effectiveSchoolId = schoolId.ifBlank {
        teacherProfile?.schoolRoomId?.trim().orEmpty().ifBlank { student.schoolId.trim() }
    }
    val academicYearInt = student.academicYear.toInt().coerceIn(2020, 2099)

    val normalizedExams = remember(examConfigs) { ExamDefaults.ensureThreeExams(examConfigs) }
    var activeExamIdx by remember { mutableIntStateOf(0) }
    val activeExam = normalizedExams[activeExamIdx.coerceIn(0, 2)]

    var isEditingMarks by remember(student.id) { mutableStateOf(initialEditMode && canEditMarks && !isMarksArchiveLocked) }
    LaunchedEffect(isMarksArchiveLocked, canEditMarks) {
        if ((isMarksArchiveLocked || !canEditMarks) && isEditingMarks) {
            isEditingMarks = false
        }
    }
    var showCustomizeDialog by remember { mutableStateOf(false) }
    var showFullThreeTermTable by remember { mutableStateOf(true) }
    var showImportDialog by remember { mutableStateOf(false) }

    BackHandler {
        if (isEditingMarks) {
            isEditingMarks = false
        } else {
            onBack()
        }
    }

    val draftMarks = remember(student.id) {
        mutableStateMapOf<String, String>().apply {
            putAll(student.examResults)
        }
    }
    var draftRevision by remember(student.id) { mutableIntStateOf(0) }

    LaunchedEffect(student.id, student.examResults) {
        if (!isEditingMarks) {
            draftMarks.clear()
            draftMarks.putAll(student.examResults)
            draftRevision++
        }
    }

    val currentIndex = remember(student.id, allStudents) {
        allStudents.indexOfFirst { it.id == student.id }
    }
    val prevStudent = if (!isEditingMarks && currentIndex > 0) allStudents[currentIndex - 1] else null
    val nextStudent = if (!isEditingMarks && currentIndex in 0 until allStudents.lastIndex) allStudents[currentIndex + 1] else null

    val classPeers = remember(student.classLevel, allStudents, student.id) {
        allStudents.filter { it.classLevel == student.classLevel }.ifEmpty { listOf(student) }
    }

    // Heavy class-wide computation (for Merit position & Class Highest) runs strictly on Dispatchers.Default
    val initialBaseSheet = remember(activeExam, student.classLevel, normalizedExams, student) {
        ExamResultCalculator.computeClassResultSheet(
            exam = activeExam,
            classLevel = student.classLevel,
            allStudentsInYear = listOf(student),
            allExamConfigs = normalizedExams
        )
    }
    val baseClassSheet by produceState<ClassExamResultSheet>(
        initialValue = initialBaseSheet,
        activeExam,
        student.classLevel,
        classPeers,
        normalizedExams
    ) {
        value = withContext(Dispatchers.Default) {
            ExamResultCalculator.computeClassResultSheet(
                exam = activeExam,
                classLevel = student.classLevel,
                allStudentsInYear = classPeers,
                allExamConfigs = normalizedExams
            )
        }
    }

    val baseStudentSummary = remember(baseClassSheet, student.id) {
        baseClassSheet.studentSummaries.firstOrNull { it.student.id == student.id }
    }

    val heldExamIds = remember(classPeers, normalizedExams) {
        ExamResultCalculator.computeHeldExamIds(classPeers, normalizedExams)
    }

    // Rebuilt ONLY when entering view mode or hitting Save/Exit Edit (NOT on every keystroke)
    val evaluatedStudent = remember(student, isEditingMarks, draftRevision) {
        if (!isEditingMarks && draftRevision == 0) student
        else student.copy(examResults = draftMarks.filterValues { it.isNotBlank() })
    }

    val summary = remember(baseClassSheet, baseStudentSummary, evaluatedStudent, activeExam, normalizedExams, isEditingMarks, heldExamIds) {
        if (!isEditingMarks && baseStudentSummary != null) {
            baseStudentSummary
        } else {
            ExamResultCalculator.evaluateSingleStudentSummary(
                exam = activeExam,
                student = evaluatedStudent,
                highestBySubjectId = baseClassSheet.highestBySubjectId,
                allExamConfigs = normalizedExams,
                applicableSpecs = baseClassSheet.applicableSpecs,
                normalizedConfigs = normalizedExams,
                meritPosition = baseStudentSummary?.meritPosition,
                heldExamIds = heldExamIds
            )
        }
    }

    val applicableSpecs = summary.subjectEvaluations.map { it.spec }

    val combinedTotals by produceState(
        initialValue = ExamResultCalculator.computeCombinedThreeTermTotals(
            student = evaluatedStudent,
            examConfigs = normalizedExams,
            activeExamId = activeExam.examId,
            heldExamIds = heldExamIds
        ),
        normalizedExams,
        evaluatedStudent,
        activeExam.examId,
        heldExamIds
    ) {
        value = withContext(Dispatchers.Default) {
            ExamResultCalculator.computeCombinedThreeTermTotals(
                student = evaluatedStudent,
                examConfigs = normalizedExams,
                activeExamId = activeExam.examId,
                heldExamIds = heldExamIds
            )
        }
    }

    // Validation runs incrementally from draftRevision only when checking Save or displaying bottom error banner
    val draftValidationError = remember(applicableSpecs, draftRevision, activeExam.examId, isEditingMarks) {
        if (!isEditingMarks) null
        else applicableSpecs.firstNotNullOfOrNull { spec ->
            val effectiveSubId = student.resolveExamSubjectId(activeExam.examId, spec)
            val markKey = student.examMarkKey(activeExam.examId, spec.subjectId)
            val contKey = student.examContinuousKey(activeExam.examId, spec.subjectId)
            val sumKey = student.examSummativeKey(activeExam.examId, spec.subjectId)
            val effMarkKey = student.examMarkKey(activeExam.examId, effectiveSubId)
            val effContKey = student.examContinuousKey(activeExam.examId, effectiveSubId)
            val effSumKey = student.examSummativeKey(activeExam.examId, effectiveSubId)
            val contVal = draftMarks[contKey] ?: draftMarks[effContKey].orEmpty()
            val sumVal = draftMarks[sumKey] ?: draftMarks[effSumKey].orEmpty()
            val totalVal = draftMarks[markKey] ?: draftMarks[effMarkKey].orEmpty()
            MarkValidation.validatePartsOrTotal(
                contRaw = contVal,
                sumRaw = sumVal,
                totalRaw = totalVal,
                fullMarks = spec.fullMarks,
                subjectName = spec.subjectName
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
                            text = student.primaryName().ifBlank { strings.marksheetSectionTitle },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val idPart = if (student.uniqueStudentId.isNotBlank()) "${student.uniqueStudentId} • " else ""
                        Text(
                            text = "$idPart${strings.localizeClass(student.classLevel)} • Roll ${student.rollNumber}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (isEditingMarks) {
                                draftMarks.clear()
                                draftMarks.putAll(student.examResults)
                                draftRevision++
                                isEditingMarks = false
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier.testTag("marksheet_screen_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Student Profile")
                    }
                },
                actions = {
                    if (!isEditingMarks) {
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
                    }
                    if (canEditMarks && applicableSpecs.isNotEmpty() && !isMarksArchiveLocked) {
                        IconButton(
                            onClick = { showImportDialog = true },
                            modifier = Modifier.testTag("marksheet_import_marks_button")
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = "Import Marks")
                        }
                    }
                    if (isAdmin) {
                        IconButton(
                            onClick = { showCustomizeDialog = true },
                            modifier = Modifier.testTag("marksheet_customize_button")
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = strings.subjectsAndExamsBtn)
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            if (isEditingMarks && applicableSpecs.isNotEmpty()) {
                Surface(
                    tonalElevation = 8.dp,
                    shadowElevation = 6.dp,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .navigationBarsPadding()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (draftValidationError != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = draftValidationError,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    draftMarks.clear()
                                    draftMarks.putAll(student.examResults)
                                    draftRevision++
                                    isEditingMarks = false
                                },
                                modifier = Modifier
                                    .weight(0.8f)
                                    .height(48.dp)
                                    .testTag("marksheet_cancel_edit_button")
                            ) {
                                Text(strings.cancelButton)
                            }
                            Button(
                                onClick = {
                                    focusManager.clearFocus()
                                    if (draftValidationError == null) {
                                        val cleanExamResults = draftMarks.entries
                                            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
                                            .associate { it.key.trim().take(90) to it.value.trim().take(20) }
                                        val updated = student.copy(examResults = cleanExamResults)
                                        onSaveStudentMarks(updated) {
                                            isEditingMarks = false
                                        }
                                    }
                                },
                                enabled = !isSaving && draftValidationError == null,
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(48.dp)
                                    .testTag("marksheet_save_marks_button")
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (canEditMarks) strings.saveButton else strings.submitClassSubjectMarks)
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        val editListState = rememberLazyListState()
        val subjectRequesters = remember(activeExam.examId, summary.subjectEvaluations.size) {
            List(summary.subjectEvaluations.size) { FocusRequester() to FocusRequester() }
        }

        fun advanceToSubject(nextIdx: Int, isTabletWideGrid: Boolean) {
            if (nextIdx !in summary.subjectEvaluations.indices) {
                runCatching { focusManager.clearFocus() }
                return
            }
            val targetListIndex = if (isTabletWideGrid) 1 + (nextIdx / 2) else 1 + nextIdx
            val targetReq = subjectRequesters.getOrNull(nextIdx)?.first
            if (targetReq == null) {
                runCatching { focusManager.clearFocus() }
                return
            }
            scope.launch {
                val layoutInfo = editListState.layoutInfo
                val maxIdx = (layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                val safeTargetIdx = targetListIndex.coerceIn(0, maxIdx)
                val isFullyVisible = layoutInfo.visibleItemsInfo.any { info ->
                    info.index == safeTargetIdx &&
                        info.offset >= 0 &&
                        (info.offset + info.size) <= layoutInfo.viewportEndOffset
                }
                if (!isFullyVisible && layoutInfo.totalItemsCount > 0) {
                    runCatching { editListState.animateScrollToItem(index = safeTargetIdx) }
                }
                repeat(8) {
                    val focused = runCatching { targetReq.requestFocus(); true }.getOrDefault(false)
                    if (focused) return@launch
                    delay(35L)
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .then(if (!isEditingMarks) Modifier.imePadding() else Modifier)
        ) {
            val isTabletWide = maxWidth >= 720.dp

            LazyColumn(
                state = editListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 140.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            // 1. Term Selector + Mode Switcher + Compact Summary
            item(key = "marksheet_top_controls") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            normalizedExams.forEachIndexed { idx, exam ->
                                SegmentedButton(
                                    selected = activeExamIdx == idx,
                                    onClick = { activeExamIdx = idx },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = idx,
                                        count = normalizedExams.size
                                    ),
                                    modifier = Modifier.testTag("marksheet_exam_tab_$idx")
                                ) {
                                    Text(
                                        text = strings.localizeExamTitle(exam),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }

                        if (isAdmin && applicableSpecs.isNotEmpty()) {
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                SegmentedButton(
                                    selected = !isEditingMarks,
                                    onClick = {
                                        focusManager.clearFocus()
                                        isEditingMarks = false
                                        draftRevision++
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                                    icon = { Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    modifier = Modifier.testTag("marksheet_mode_view")
                                ) {
                                    Text(if (isBn) "মার্কশিট দেখুন" else "View Marksheet", maxLines = 1)
                                }
                                SegmentedButton(
                                    selected = isEditingMarks,
                                    onClick = { if (!isMarksArchiveLocked) isEditingMarks = true },
                                    enabled = !isMarksArchiveLocked,
                                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                                    icon = {
                                        Icon(
                                            imageVector = if (isMarksArchiveLocked) Icons.Rounded.Lock else Icons.Rounded.Edit,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("marksheet_mode_edit")
                                ) {
                                    Text(
                                        text = when {
                                            isMarksArchiveLocked && isBn -> "আর্কাইভ (লক)"
                                            isMarksArchiveLocked -> "Archived (Locked)"
                                            isBn -> "নম্বর যোগ / এডিট"
                                            else -> "Enter / Edit Marks"
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${strings.localizeExamTitle(activeExam)} • ${strings.localizeClass(student.classLevel)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val hasVisibleOutcome = summary.scoredCount > 0 || summary.outcome == ExamPassOutcome.FAIL
                                    val displayFullMarks = if (summary.scoredFullMarks > 0L) summary.scoredFullMarks else summary.configuredFullMarks
                                    Text(
                                        text = if (!hasVisibleOutcome) {
                                            "${applicableSpecs.size} subject(s) • ${strings.fullMarksLabel}: ${summary.configuredFullMarks}"
                                        } else {
                                            "${strings.obtainedMark}: ${ExamResultCalculator.formatMark(summary.totalObtained)} / $displayFullMarks (${summary.percentage}%) • ${strings.resultSheetGpaLabel} ${ExamResultCalculator.formatGpa(summary.gpa)}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if ((showFullThreeTermTable || summary.isFinalExam) && summary.meritPosition != null) {
                                        Surface(
                                            color = Color(0xFF065F46),
                                            border = BorderStroke(1.dp, Color(0xFF047857)),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.padding(top = 5.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.EmojiEvents,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "${strings.meritPositionLabel}: ${ExamResultCalculator.ordinal(summary.meritPosition)}",
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                    if (student.isScholarshipSelected(academicYearInt)) {
                                        val schText = student.scholarshipBadgeText(isBn, academicYearInt)
                                        Surface(
                                            color = Color(0xFFFEF3C7),
                                            border = BorderStroke(1.dp, Color(0xFFD97706)),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .padding(top = 5.dp)
                                                .testTag("marksheet_scholarship_badge")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.EmojiEvents,
                                                    contentDescription = null,
                                                    tint = Color(0xFFB45309),
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = schText,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF78350F)
                                                )
                                            }
                                        }
                                    }
                                }
                                if (summary.scoredCount > 0 || summary.outcome == ExamPassOutcome.FAIL) {
                                    val isPass = summary.outcome == ExamPassOutcome.PASS
                                    Surface(
                                        color = if (isPass) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = strings.localizeOutcome(summary.outcome.name),
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isPass) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onError,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (archiveLockMessage.isNotBlank() || isMarksArchiveLocked) {
                            Surface(
                                color = if (isMarksArchiveLocked) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("marksheet_archive_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = if (isMarksArchiveLocked) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = archiveLockMessage.ifBlank {
                                            if (isBn) "এই শিক্ষাবর্ষের নম্বর আর্কাইভ ও লক করা হয়েছে (শুধু পড়া ও শেয়ার করা যাবে)।"
                                            else "Exam marks for this year are archived & read-only (view and share only)."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isMarksArchiveLocked) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (applicableSpecs.isEmpty()) {
                item(key = "marksheet_no_subjects") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "No Marksheet Subjects for ${strings.localizeExamTitle(activeExam)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.bangladeshPassRuleHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isAdmin) {
                                FilledTonalButton(
                                    onClick = { showCustomizeDialog = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.subjectsAndExamsBtn)
                                }
                            }
                        }
                    }
                }
            } else if (!isEditingMarks) {
                item(key = "marksheet_view_actions") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = showFullThreeTermTable,
                            onClick = { showFullThreeTermTable = !showFullThreeTermTable },
                            leadingIcon = {
                                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = {
                                Text(
                                    text = if (isBn) "পূর্ণ ৩-প্রান্তিক মার্কশিট ভিউ" else "Full 3-Term View",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            modifier = Modifier.testTag("marksheet_full_3term_toggle")
                        )
                        if (canEditMarks) {
                            Button(
                                onClick = { if (!isMarksArchiveLocked) isEditingMarks = true },
                                enabled = !isMarksArchiveLocked,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(42.dp)
                                    .testTag("marksheet_edit_marks_button")
                            ) {
                                Icon(
                                    imageVector = if (isMarksArchiveLocked) Icons.Rounded.Lock else Icons.Rounded.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    when {
                                        isMarksArchiveLocked && isBn -> "আর্কাইভ (লক)"
                                        isMarksArchiveLocked -> "Archived (Read-Only)"
                                        isBn -> "নম্বর যোগ / সম্পাদনা"
                                        else -> "Edit Marks"
                                    }
                                )
                            }
                        }
                    }
                }

                val shareCardContent: @Composable (Modifier) -> Unit = { cardMod ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = cardMod
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${strings.sendResultToGuardian} (${strings.localizeExamTitle(activeExam)})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            val shareButtonsContent: @Composable () -> Unit = {
                                val btnModifier = if (isTabletWide) Modifier.fillMaxWidth().height(46.dp) else Modifier.height(48.dp)
                                val isImo = evaluatedStudent.isImoPreferred()
                                FilledTonalButton(
                                    onClick = {
                                        val text = ReportExporter.buildStudentExamResultWhatsAppText(
                                            student = evaluatedStudent,
                                            exam = activeExam,
                                            summary = summary,
                                            examConfigs = normalizedExams,
                                            teacherProfile = teacherProfile,
                                            strings = strings,
                                            forceFullThreeTermView = showFullThreeTermTable,
                                            heldExamIds = heldExamIds
                                        )
                                        ParentMessagingHelper.sendToParentPreferredApp(
                                            context = context,
                                            singlePhone = evaluatedStudent.guardianPhone.ifBlank { null },
                                            message = text,
                                            preferredPlatform = evaluatedStudent.resolvedMessagingPlatform()
                                        )
                                    },
                                    modifier = btnModifier.testTag("marksheet_share_whatsapp_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isImo) {
                                            if (isBn) "imo-তে পাঠান" else "Send via imo"
                                        } else {
                                            strings.sendViaWhatsApp
                                        }
                                    )
                                }

                                FilledTonalButton(
                                    onClick = {
                                        scope.launch {
                                            val photoBytes = withContext(Dispatchers.IO) {
                                                if (effectiveSchoolId.isNotBlank()) {
                                                    LocalPhotoStore.ensureStudentPhotoBytesAsync(context, effectiveSchoolId, evaluatedStudent)
                                                } else {
                                                    LocalPhotoStore.loadStudentPhotoBytes(context, "default", evaluatedStudent)
                                                }
                                            }
                                            val pdfBytes = withContext(Dispatchers.IO) {
                                                ReportExporter.buildStudentExamResultPdfBytes(
                                                    student = evaluatedStudent,
                                                    exam = activeExam,
                                                    summary = summary,
                                                    examConfigs = normalizedExams,
                                                    teacherProfile = teacherProfile,
                                                    strings = strings,
                                                    studentPhotoBytes = photoBytes,
                                                    forceFullThreeTermView = showFullThreeTermTable,
                                                    heldExamIds = heldExamIds
                                                )
                                            }
                                            val fileName = ReportExporter.buildMarksheetShareFileName(
                                                student = evaluatedStudent,
                                                exam = activeExam,
                                                strings = strings,
                                                ext = "pdf"
                                            )
                                            ReportExporter.shareFile(
                                                context = context,
                                                fileName = fileName,
                                                mimeType = "application/pdf",
                                                bytes = pdfBytes,
                                                chooserTitle = strings.shareResultPdf
                                            )
                                        }
                                    },
                                    modifier = btnModifier.testTag("marksheet_share_pdf_button")
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.shareResultPdf)
                                }

                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val photoBytes = withContext(Dispatchers.IO) {
                                                if (effectiveSchoolId.isNotBlank()) {
                                                    LocalPhotoStore.ensureStudentPhotoBytesAsync(context, effectiveSchoolId, evaluatedStudent)
                                                } else {
                                                    LocalPhotoStore.loadStudentPhotoBytes(context, "default", evaluatedStudent)
                                                }
                                            }
                                            val pngBytes = withContext(Dispatchers.IO) {
                                                ReportExporter.buildStudentExamResultPngBytes(
                                                    student = evaluatedStudent,
                                                    exam = activeExam,
                                                    summary = summary,
                                                    examConfigs = normalizedExams,
                                                    teacherProfile = teacherProfile,
                                                    strings = strings,
                                                    studentPhotoBytes = photoBytes,
                                                    forceFullThreeTermView = showFullThreeTermTable,
                                                    heldExamIds = heldExamIds
                                                )
                                            }
                                            val fileName = ReportExporter.buildMarksheetShareFileName(
                                                student = evaluatedStudent,
                                                exam = activeExam,
                                                strings = strings,
                                                ext = "png"
                                            )
                                            ReportExporter.shareFile(
                                                context = context,
                                                fileName = fileName,
                                                mimeType = "image/png",
                                                bytes = pngBytes,
                                                chooserTitle = strings.shareResultImage
                                            )
                                        }
                                    },
                                    modifier = btnModifier.testTag("marksheet_share_png_button")
                                ) {
                                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.shareResultImage)
                                }

                                OutlinedButton(
                                    onClick = {
                                        val text = ReportExporter.buildStudentExamResultWhatsAppText(
                                            student = evaluatedStudent,
                                            exam = activeExam,
                                            summary = summary,
                                            examConfigs = normalizedExams,
                                            teacherProfile = teacherProfile,
                                            strings = strings,
                                            forceFullThreeTermView = showFullThreeTermTable,
                                            heldExamIds = heldExamIds
                                        )
                                        ReportExporter.sharePlainText(
                                            context = context,
                                            text = text,
                                            chooserTitle = strings.shareStandard
                                        )
                                    },
                                    modifier = btnModifier.testTag("marksheet_share_standard_button")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.shareStandard)
                                }
                            }

                            if (isTabletWide) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    shareButtonsContent()
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    shareButtonsContent()
                                }
                            }
                        }
                    }
                }

                if (isTabletWide) {
                    item(key = "marksheet_wide_view_split") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            MarksheetFormTableCard(
                                student = evaluatedStudent,
                                exam = activeExam,
                                examConfigs = normalizedExams,
                                summary = summary,
                                combinedTotals = combinedTotals,
                                teacherProfile = teacherProfile,
                                showFullThreeTermTable = showFullThreeTermTable,
                                modifier = Modifier.weight(0.62f)
                            )
                            shareCardContent(Modifier.weight(0.38f))
                        }
                    }
                } else {
                    item(key = "marksheet_table_card") {
                        MarksheetFormTableCard(
                            student = evaluatedStudent,
                            exam = activeExam,
                            examConfigs = normalizedExams,
                            summary = summary,
                            combinedTotals = combinedTotals,
                            teacherProfile = teacherProfile,
                            showFullThreeTermTable = showFullThreeTermTable
                        )
                    }

                    item(key = "marksheet_share_card") {
                        shareCardContent(Modifier.fillMaxWidth())
                    }
                }

                item(key = "marksheet_student_guidance_card") {
                    StudentGuidanceEditorCard(
                        student = student,
                        examConfigs = normalizedExams,
                        activeExamId = activeExam.examId,
                        isBangla = isBn,
                        canEdit = canEditMarks,
                        isSaving = isSaving,
                        onSaveGuidance = { updated ->
                            onSaveStudentMarks(updated) {
                                Toast.makeText(
                                    context,
                                    if (isBn) "শিক্ষার্থী নির্দেশনা সেভ হয়েছে।" else "Student guidance saved.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }
            } else if (isTabletWide) {
                val editPairs = summary.subjectEvaluations.chunked(2)
                itemsIndexed(
                    items = editPairs,
                    key = { pairIdx, pair -> "${activeExam.examId}__pair_${pairIdx}_${pair.first().spec.subjectId}" },
                    contentType = { _, _ -> "subject_mark_edit_pair" }
                ) { pairIdx, pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        pair.forEachIndexed { subIdx, ev ->
                            val idx = pairIdx * 2 + subIdx
                            val reqPair = subjectRequesters.getOrNull(idx)
                            val contReq = reqPair?.first ?: remember(activeExam.examId, idx, "cont") { FocusRequester() }
                            val sumReq = reqPair?.second ?: remember(activeExam.examId, idx, "sum") { FocusRequester() }
                            val hasNextSubject = (idx + 1) < summary.subjectEvaluations.size
                            val spec = ev.spec
                            val combinedRow = combinedTotals.subjectRows.firstOrNull {
                                it.specByExamId[activeExam.examId]?.subjectId == spec.subjectId ||
                                    it.subjectName.equals(spec.subjectName, ignoreCase = true)
                            }
                            MarksheetSubjectEditCard(
                                student = student,
                                activeExam = activeExam,
                                activeExamIdx = activeExamIdx,
                                academicYearInt = academicYearInt,
                                ev = ev,
                                isExamHeld = activeExam.examId in heldExamIds,
                                isFinalExam = summary.isFinalExam,
                                threeTermAverageText = combinedRow?.threeTermAverage?.let { ExamResultCalculator.formatMark(it) } ?: "—",
                                draftMarks = draftMarks,
                                contRequester = contReq,
                                sumRequester = sumReq,
                                hasNextSubject = hasNextSubject,
                                onFocusNextSubject = { advanceToSubject(idx + 1, isTabletWideGrid = true) },
                                onMarkChanged = { draftRevision++ },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                item(key = "marksheet_edit_bottom_pad") {
                    Spacer(Modifier.height(120.dp))
                }
            } else {
                // Smooth Lag-Free LazyColumn Edit Cards (each card manages isolated local text state!)
                itemsIndexed(
                    items = summary.subjectEvaluations,
                    key = { idx, ev -> "${activeExam.examId}__${idx}_${ev.spec.subjectId}" },
                    contentType = { _, _ -> "subject_mark_edit_card" }
                ) { idx, ev ->
                    val reqPair = subjectRequesters.getOrNull(idx)
                    val contReq = reqPair?.first ?: remember(activeExam.examId, idx, "cont_s") { FocusRequester() }
                    val sumReq = reqPair?.second ?: remember(activeExam.examId, idx, "sum_s") { FocusRequester() }
                    val hasNextSubject = (idx + 1) < summary.subjectEvaluations.size
                    val spec = ev.spec
                    val combinedRow = combinedTotals.subjectRows.firstOrNull {
                        it.specByExamId[activeExam.examId]?.subjectId == spec.subjectId ||
                            it.subjectName.equals(spec.subjectName, ignoreCase = true)
                    }
                    MarksheetSubjectEditCard(
                        student = student,
                        activeExam = activeExam,
                        activeExamIdx = activeExamIdx,
                        academicYearInt = academicYearInt,
                        ev = ev,
                        isExamHeld = activeExam.examId in heldExamIds,
                        isFinalExam = summary.isFinalExam,
                        threeTermAverageText = combinedRow?.threeTermAverage?.let { ExamResultCalculator.formatMark(it) } ?: "—",
                        draftMarks = draftMarks,
                        contRequester = contReq,
                        sumRequester = sumReq,
                        hasNextSubject = hasNextSubject,
                        onFocusNextSubject = { advanceToSubject(idx + 1, isTabletWideGrid = false) },
                        onMarkChanged = { draftRevision++ }
                    )
                }

                item(key = "marksheet_edit_bottom_pad") {
                    Spacer(Modifier.height(120.dp))
                }
            }
        }
        }
    }

    if (showImportDialog) {
        MarksheetImportDialog(
            student = evaluatedStudent,
            exam = activeExam,
            applicableSpecs = applicableSpecs,
            onApplyImportedMarks = { importedMap ->
                importedMap.forEach { (spec, parts) ->
                    val resolvedId = evaluatedStudent.resolveExamSubjectId(activeExam.examId, spec).ifBlank { spec.subjectId }
                    val markKey = student.examMarkKey(activeExam.examId, resolvedId)
                    val contKey = student.examContinuousKey(activeExam.examId, resolvedId)
                    val sumKey = student.examSummativeKey(activeExam.examId, resolvedId)
                    if (parts.first.isNotBlank()) draftMarks[contKey] = parts.first
                    if (parts.second.isNotBlank()) draftMarks[sumKey] = parts.second
                    if (parts.third.isNotBlank()) draftMarks[markKey] = parts.third
                }
                draftRevision++
                val cleanExamResults = draftMarks.entries
                    .filter { it.key.isNotBlank() && it.value.isNotBlank() }
                    .associate { it.key.trim().take(90) to it.value.trim().take(20) }
                val updated = student.copy(examResults = cleanExamResults)
                onSaveStudentMarks(updated) {
                    isEditingMarks = false
                    Toast.makeText(
                        context,
                        if (isBn) "${importedMap.size}টি বিষয়ের নম্বর ইমপোর্ট ও সেভ হয়েছে!" else "Imported & saved ${importedMap.size} subject mark(s)!",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onDismiss = { showImportDialog = false }
        )
    }

    if (showCustomizeDialog) {
        MarksheetCustomizerDialog(
            examConfigs = normalizedExams,
            initialExamIndex = activeExamIdx,
            defaultClassScope = student.classLevel,
            schoolSubjects = schoolSubjects,
            allStudents = allStudents,
            isAdmin = isAdmin,
            isSaving = isSaving,
            onDismiss = { showCustomizeDialog = false },
            onSave = { updatedConfigs ->
                onSaveExamConfigs(updatedConfigs) {
                    showCustomizeDialog = false
                }
            },
            onRegainUnlinkedMarksToSubject = onRegainUnlinkedMarksToSubject
        )
    }
}

/**
 * Isolated per-subject mark entry card. Holds local buffered text state so typing into
 * one subject field ONLY recomposes this single small card instead of the whole screen.
 */
@Composable
private fun MarksheetSubjectEditCard(
    student: StudentRecord,
    activeExam: ExamTermConfig,
    activeExamIdx: Int,
    academicYearInt: Int,
    ev: SubjectEvaluation,
    isExamHeld: Boolean,
    isFinalExam: Boolean,
    threeTermAverageText: String,
    draftMarks: MutableMap<String, String>,
    contRequester: FocusRequester,
    sumRequester: FocusRequester,
    hasNextSubject: Boolean,
    onFocusNextSubject: () -> Unit,
    onMarkChanged: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val focusManager = LocalFocusManager.current
    val spec = ev.spec

    val markKey = student.examMarkKey(activeExam.examId, spec.subjectId)
    val contKey = student.examContinuousKey(activeExam.examId, spec.subjectId)
    val sumKey = student.examSummativeKey(activeExam.examId, spec.subjectId)
    val effectiveSubId = remember(student.id, activeExam.examId, spec.subjectId) {
        student.resolveExamSubjectId(activeExam.examId, spec)
    }
    val effMarkKey = student.examMarkKey(activeExam.examId, effectiveSubId)
    val effContKey = student.examContinuousKey(activeExam.examId, effectiveSubId)
    val effSumKey = student.examSummativeKey(activeExam.examId, effectiveSubId)

    var contVal by remember(student.id, activeExam.examId, spec.subjectId) {
        mutableStateOf(
            (draftMarks[contKey] ?: draftMarks[effContKey]).orEmpty().ifBlank {
                val totRaw = (draftMarks[markKey] ?: draftMarks[effMarkKey]).orEmpty()
                if (StudentRecord.isAbsentMark(totRaw)) StudentRecord.ABSENT_MARKER else ""
            }
        )
    }
    var sumVal by remember(student.id, activeExam.examId, spec.subjectId) {
        mutableStateOf(
            (draftMarks[sumKey] ?: draftMarks[effSumKey]).orEmpty().ifBlank {
                val totRaw = (draftMarks[markKey] ?: draftMarks[effMarkKey]).orEmpty()
                if (StudentRecord.isAbsentMark(totRaw)) StudentRecord.ABSENT_MARKER else ""
            }
        )
    }
    var totalVal by remember(student.id, activeExam.examId, spec.subjectId) {
        mutableStateOf((draftMarks[markKey] ?: draftMarks[effMarkKey]).orEmpty())
    }

    val isContAbsent = StudentRecord.isAbsentMark(contVal)
    val isSumAbsent = StudentRecord.isAbsentMark(sumVal)
    val hasNumericPart = (!isContAbsent && contVal.trim().toDoubleOrNull() != null) ||
        (!isSumAbsent && sumVal.trim().toDoubleOrNull() != null)
    val hasAbsentPart = isContAbsent || isSumAbsent || StudentRecord.isAbsentMark(totalVal)
    val isFullyAbsent = (isContAbsent && isSumAbsent) ||
        (!hasNumericPart && StudentRecord.isAbsentMark(totalVal)) ||
        (isContAbsent && sumVal.isBlank()) ||
        (isSumAbsent && contVal.isBlank())

    fun updateParts(nextCont: String, nextSum: String) {
        contVal = nextCont
        sumVal = nextSum
        val nextContAbs = StudentRecord.isAbsentMark(nextCont)
        val nextSumAbs = StudentRecord.isAbsentMark(nextSum)
        if (effMarkKey != markKey && StudentRecord.isAbsentMark(draftMarks[effMarkKey].orEmpty())) {
            draftMarks.remove(effMarkKey)
        }
        if (effContKey != contKey && StudentRecord.isAbsentMark(draftMarks[effContKey].orEmpty())) {
            draftMarks.remove(effContKey)
        }
        if (effSumKey != sumKey && StudentRecord.isAbsentMark(draftMarks[effSumKey].orEmpty())) {
            draftMarks.remove(effSumKey)
        }
        if (nextCont.isBlank()) draftMarks.remove(contKey) else draftMarks[contKey] = nextCont.trim()
        if (nextSum.isBlank()) draftMarks.remove(sumKey) else draftMarks[sumKey] = nextSum.trim()
        val c = if (nextContAbs) null else nextCont.trim().toDoubleOrNull()
        val s = if (nextSumAbs) null else nextSum.trim().toDoubleOrNull()
        if (c != null || s != null) {
            val formatted = ExamResultCalculator.formatMark((c ?: 0.0) + (s ?: 0.0))
            draftMarks[markKey] = formatted
            totalVal = formatted
        } else if (nextContAbs || nextSumAbs) {
            draftMarks[markKey] = StudentRecord.ABSENT_MARKER
            totalVal = StudentRecord.ABSENT_MARKER
        } else {
            draftMarks.remove(markKey)
            totalVal = ""
        }
        onMarkChanged()
    }

    val cardError = MarkValidation.validatePartsOrTotal(
        contRaw = contVal,
        sumRaw = sumVal,
        totalRaw = totalVal,
        fullMarks = spec.fullMarks,
        subjectName = spec.subjectName
    )

    val passReq = ExamResultCalculator.effectivePassMarks(spec)
    val totalNum = if (isFullyAbsent) null else totalVal.trim().toDoubleOrNull()
    val missingInHeld = !isFullyAbsent && totalNum == null && isExamHeld
    val (isPassed, gradeStr, _) = ExamResultCalculator.evaluateGrade(
        obtained = totalNum,
        fullMarks = spec.fullMarks,
        passMarks = passReq,
        isAbsent = isFullyAbsent,
        hasAbsentPart = hasAbsentPart,
        isMissingInHeldExam = missingInHeld
    )
    val badgeHasVal = totalNum != null || isFullyAbsent || missingInHeld
    val badgeIsFail = isFullyAbsent || missingInHeld || (totalNum != null && !isPassed)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = spec.subjectName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    val highStr = if (ev.highestInClass > 0.0) ExamResultCalculator.formatMark(ev.highestInClass) else "—"
                    Text(
                        text = "[${spec.termUniqueCode(activeExam.examId, academicYearInt, examTitle = activeExam.title, examIndex = activeExamIdx)}] • ${strings.fullMarksLabel}: ${spec.fullMarks} • ${strings.highestInClass}: $highStr",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = isFullyAbsent,
                        onClick = {
                            if (isFullyAbsent) {
                                updateParts("", "")
                            } else {
                                updateParts(StudentRecord.ABSENT_MARKER, StudentRecord.ABSENT_MARKER)
                            }
                        },
                        label = { Text(strings.absentLabel, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("mark_absent_chip_${spec.subjectId}")
                    )
                    Surface(
                        color = when {
                            !badgeHasVal -> MaterialTheme.colorScheme.surfaceContainerHigh
                            badgeIsFail -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.primaryContainer
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = when {
                                !badgeHasVal -> "—"
                                gradeStr == "ABS+ F" -> "ABS+ F"
                                isPassed -> "$gradeStr • ${strings.resultPass}"
                                else -> "$gradeStr • ${strings.resultFail}"
                            },
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                !badgeHasVal -> MaterialTheme.colorScheme.onSurfaceVariant
                                badgeIsFail -> MaterialTheme.colorScheme.onErrorContainer
                                else -> MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = if (isContAbsent) "" else contVal,
                        onValueChange = { input ->
                            val filtered = input.filter { it.isDigit() || it == '.' }.take(10)
                            updateParts(filtered, sumVal)
                        },
                        isError = cardError != null,
                        label = { Text(strings.continuousMarkLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        placeholder = { if (isContAbsent) Text(strings.absentLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { runCatching { sumRequester.requestFocus() } },
                            onDone = { runCatching { sumRequester.requestFocus() } }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(contRequester)
                            .bringIntoViewOnFocus()
                            .testTag("mark_cont_input_${spec.subjectId}")
                    )
                    FilterChip(
                        selected = isContAbsent,
                        onClick = {
                            if (isContAbsent) updateParts("", sumVal)
                            else updateParts(StudentRecord.ABSENT_MARKER, sumVal)
                        },
                        label = {
                            Text(
                                text = "${strings.continuousShortCol}: ABS",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("mark_cont_absent_chip_${spec.subjectId}")
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = if (isSumAbsent) "" else sumVal,
                        onValueChange = { input ->
                            val filtered = input.filter { it.isDigit() || it == '.' }.take(10)
                            updateParts(contVal, filtered)
                        },
                        isError = cardError != null,
                        label = { Text(strings.summativeMarkLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        placeholder = { if (isSumAbsent) Text(strings.absentLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = if (hasNextSubject) ImeAction.Next else ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = {
                                if (hasNextSubject) onFocusNextSubject()
                                else runCatching { focusManager.clearFocus() }
                            },
                            onDone = {
                                if (hasNextSubject) onFocusNextSubject()
                                else runCatching { focusManager.clearFocus() }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(sumRequester)
                            .bringIntoViewOnFocus()
                            .testTag("mark_sum_input_${spec.subjectId}")
                    )
                    FilterChip(
                        selected = isSumAbsent,
                        onClick = {
                            if (isSumAbsent) updateParts(contVal, "")
                            else updateParts(contVal, StudentRecord.ABSENT_MARKER)
                        },
                        label = {
                            Text(
                                text = "${strings.summativeShortCol}: ABS",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("mark_sum_absent_chip_${spec.subjectId}")
                    )
                }
            }

            if (cardError != null) {
                Text(
                    text = cardError,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.totalObtainedMarkLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        val cardFailColor = badgeIsFail
                        Text(
                            text = if (isFullyAbsent) "ABS+ F" else totalVal.ifBlank { if (isExamHeld) "F" else "—" },
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (cardFailColor) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (isFinalExam) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.threeTermAverageCol,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = threeTermAverageText,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }
    }
}
