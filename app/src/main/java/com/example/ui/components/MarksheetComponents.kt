package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import android.widget.Toast
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import com.example.data.model.ClassLevels
import com.example.data.model.CombinedThreeTermTotals
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamPassOutcome
import com.example.data.model.ExamResultCalculator
import com.example.data.model.ExamTermConfig
import com.example.data.model.GradeScopes
import com.example.data.model.MarkValidation
import com.example.data.model.MarksheetSubjectSpec
import com.example.data.model.StudentExamResultSummary
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectCodeHelper
import com.example.data.model.SubjectDefinition
import com.example.data.model.TeacherProfile
import com.example.data.model.generateShortId
import com.example.export.ReportExporter
import com.example.messaging.ParentMessagingHelper
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.LocalPhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun StudentMarksheetPanel(
    student: StudentRecord,
    allStudents: List<StudentRecord>,
    examConfigs: List<ExamTermConfig>,
    schoolSubjects: List<SubjectDefinition>,
    teacherProfile: TeacherProfile? = null,
    isAdmin: Boolean,
    isSaving: Boolean,
    onSaveStudentMarks: (StudentRecord, onSuccess: () -> Unit) -> Unit,
    onSaveExamConfigs: (List<ExamTermConfig>, onSuccess: () -> Unit) -> Unit,
    onRegainUnlinkedMarksToSubject: ((examId: String, classLevel: String, sourceSubjectId: String, targetSubjectId: String, targetSubjectName: String, onSuccess: () -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val focusManager = LocalFocusManager.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val effectiveSchoolId = teacherProfile?.schoolRoomId?.trim().orEmpty().ifBlank { student.schoolId.trim() }

    val normalizedExams = remember(examConfigs) { ExamDefaults.ensureThreeExams(examConfigs) }
    var activeExamIdx by remember { mutableIntStateOf(0) }
    val activeExam = normalizedExams[activeExamIdx.coerceIn(0, 2)]

    var isEditingMarks by remember { mutableStateOf(false) }
    var showCustomizeDialog by remember { mutableStateOf(false) }
    var showFullThreeTermTable by remember { mutableStateOf(true) }
    var showImportDialog by remember { mutableStateOf(false) }
    val isBn = strings.language == AppLanguage.BN
    val academicYearInt = student.academicYear.toInt().coerceIn(2020, 2099)

    var draftRevision by remember(student.id) { mutableIntStateOf(0) }
    val draftMarks = remember(student.id) {
        mutableStateMapOf<String, String>().apply {
            putAll(student.examResults)
        }
    }

    LaunchedEffect(student.id, student.examResults) {
        if (!isEditingMarks) {
            draftMarks.clear()
            draftMarks.putAll(student.examResults)
            draftRevision++
        }
    }

    val draftStudent = remember(student, isEditingMarks, draftRevision) {
        if (!isEditingMarks) student
        else student.copy(examResults = draftMarks.filterValues { it.isNotBlank() })
    }

    val classPeers = remember(student.classLevel, allStudents, student) {
        allStudents.filter { it.classLevel == student.classLevel }.ifEmpty { listOf(student) }
    }

    val initialBaseSheet = remember(activeExam, student.classLevel, normalizedExams, student) {
        ExamResultCalculator.computeClassResultSheet(
            exam = activeExam,
            classLevel = student.classLevel,
            allStudentsInYear = listOf(student),
            allExamConfigs = normalizedExams
        )
    }

    // Heavy class-wide computation runs off Main thread and NEVER depends on keystroke draftMarks
    val baseClassSheet by produceState(
        initialBaseSheet,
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

    // While typing marks, re-evaluate ONLY this single student using precomputed class highest marks
    val summary = remember(baseClassSheet, baseStudentSummary, draftStudent, activeExam, normalizedExams, isEditingMarks, heldExamIds) {
        if (!isEditingMarks && baseStudentSummary != null) {
            baseStudentSummary
        } else {
            ExamResultCalculator.evaluateSingleStudentSummary(
                exam = activeExam,
                student = draftStudent,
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

    val combinedTotals = remember(normalizedExams, draftStudent, activeExam.examId, heldExamIds) {
        ExamResultCalculator.computeCombinedThreeTermTotals(
            student = draftStudent,
            examConfigs = normalizedExams,
            activeExamId = activeExam.examId,
            heldExamIds = heldExamIds
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Exam Term Switcher
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Grade,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = strings.marksheetSectionTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { showCustomizeDialog = true },
                        modifier = Modifier.testTag("marksheet_customize_button")
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.subjectsAndExamsBtn, maxLines = 1)
                    }
                }

                // 3 Exams Selector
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

                // Full 3-Term View Toggle + Direct Website/Excel Import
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
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (isBn) "পূর্ণ ৩-প্রান্তিক মার্কশিট ভিউ" else "Full 3-Term View",
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        modifier = Modifier.testTag("marksheet_full_3term_toggle")
                    )
                    if (applicableSpecs.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { showImportDialog = true },
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("marksheet_import_marks_button"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileUpload,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isBn) "নম্বর ইমপোর্ট (ওয়েবসাইট/Excel)" else "Import Marks",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                // Exam Summary Strip + Merit Badge (Final Exam ONLY)
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                    modifier = Modifier.padding(top = 6.dp)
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
                                            modifier = Modifier.size(15.dp)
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
                        }
                        if (summary.scoredCount > 0 || summary.outcome == ExamPassOutcome.FAIL) {
                            val isPass = summary.outcome == ExamPassOutcome.PASS
                            Surface(
                                color = if (isPass) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.error,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = strings.localizeOutcome(summary.outcome.name),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isPass) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onError,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Send Result to Guardian Card (WhatsApp, PDF, Image PNG, Standard Share)
        if (applicableSpecs.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(16.dp)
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isImo = draftStudent.isImoPreferred()
                        val isBn = strings.language == AppLanguage.BN
                        FilledTonalButton(
                            onClick = {
                                val text = ReportExporter.buildStudentExamResultWhatsAppText(
                                    student = draftStudent,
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
                                    singlePhone = draftStudent.guardianPhone.ifBlank { null },
                                    message = text,
                                    preferredPlatform = draftStudent.resolvedMessagingPlatform()
                                )
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("marksheet_share_whatsapp_button")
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
                                            LocalPhotoStore.ensureStudentPhotoBytesAsync(context, effectiveSchoolId, draftStudent)
                                        } else {
                                            LocalPhotoStore.loadStudentPhotoBytes(context, "default", draftStudent)
                                        }
                                    }
                                    val pdfBytes = ReportExporter.buildStudentExamResultPdfBytes(
                                        student = draftStudent,
                                        exam = activeExam,
                                        summary = summary,
                                        examConfigs = normalizedExams,
                                        teacherProfile = teacherProfile,
                                        strings = strings,
                                        studentPhotoBytes = photoBytes,
                                        forceFullThreeTermView = showFullThreeTermTable,
                                        heldExamIds = heldExamIds
                                    )
                                    val fileName = ReportExporter.buildMarksheetShareFileName(
                                        student = draftStudent,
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
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("marksheet_share_pdf_button")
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
                                            LocalPhotoStore.ensureStudentPhotoBytesAsync(context, effectiveSchoolId, draftStudent)
                                        } else {
                                            LocalPhotoStore.loadStudentPhotoBytes(context, "default", draftStudent)
                                        }
                                    }
                                    val pngBytes = ReportExporter.buildStudentExamResultPngBytes(
                                        student = draftStudent,
                                        exam = activeExam,
                                        summary = summary,
                                        examConfigs = normalizedExams,
                                        teacherProfile = teacherProfile,
                                        strings = strings,
                                        studentPhotoBytes = photoBytes,
                                        forceFullThreeTermView = showFullThreeTermTable,
                                        heldExamIds = heldExamIds
                                    )
                                    val fileName = ReportExporter.buildMarksheetShareFileName(
                                        student = draftStudent,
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
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("marksheet_share_png_button")
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.shareResultImage)
                        }

                        OutlinedButton(
                            onClick = {
                                val text = ReportExporter.buildStudentExamResultWhatsAppText(
                                    student = draftStudent,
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
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("marksheet_share_standard_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.shareStandard)
                        }
                    }
                }
            }
        }

        val draftValidationError = remember(applicableSpecs, draftRevision, activeExam.examId, isEditingMarks) {
            if (!isEditingMarks) null
            else applicableSpecs.firstNotNullOfOrNull { spec ->
                val effectiveSubId = draftStudent.resolveExamSubjectId(activeExam.examId, spec)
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

        // Action row: Edit Marks / Save Marks
        if (applicableSpecs.isNotEmpty()) {
            if (isEditingMarks && draftValidationError != null) {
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
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isEditingMarks) {
                    Button(
                        onClick = { isEditingMarks = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("marksheet_edit_marks_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${strings.enterEditMarksPrefix} (${strings.localizeExamTitle(activeExam)})")
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            draftMarks.clear()
                            draftMarks.putAll(student.examResults)
                            isEditingMarks = false
                        },
                        modifier = Modifier
                            .weight(0.8f)
                            .height(48.dp)
                    ) {
                        Text(strings.cancelButton)
                    }
                    Button(
                        onClick = {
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
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAdmin) strings.saveButton else strings.submitClassSubjectMarks)
                    }
                }
            }
        }

        // Marksheet Preview Table Chart OR Subject Continuous+Summative Input Cards when editing
        if (applicableSpecs.isEmpty()) {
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
        } else if (!isEditingMarks) {
            MarksheetFormTableCard(
                student = draftStudent,
                exam = activeExam,
                examConfigs = normalizedExams,
                summary = summary,
                combinedTotals = combinedTotals,
                teacherProfile = teacherProfile,
                showFullThreeTermTable = showFullThreeTermTable
            )
        } else {
            val subjectRequesters = remember(activeExam.examId, summary.subjectEvaluations.size) {
                List(summary.subjectEvaluations.size) { FocusRequester() to FocusRequester() }
            }
            summary.subjectEvaluations.forEachIndexed { idx, ev ->
                val spec = ev.spec
                val (contReq, sumReq) = subjectRequesters[idx]
                val nextContReq = subjectRequesters.getOrNull(idx + 1)?.first
                val markKey = student.examMarkKey(activeExam.examId, spec.subjectId)
                val contKey = student.examContinuousKey(activeExam.examId, spec.subjectId)
                val sumKey = student.examSummativeKey(activeExam.examId, spec.subjectId)
                val effectiveSubId = draftStudent.resolveExamSubjectId(activeExam.examId, spec)
                val effMarkKey = student.examMarkKey(activeExam.examId, effectiveSubId)
                val effContKey = student.examContinuousKey(activeExam.examId, effectiveSubId)
                val effSumKey = student.examSummativeKey(activeExam.examId, effectiveSubId)

                val rawCont = draftMarks[contKey] ?: draftMarks[effContKey].orEmpty()
                val rawSum = draftMarks[sumKey] ?: draftMarks[effSumKey].orEmpty()
                val totalVal = draftMarks[markKey] ?: draftMarks[effMarkKey].orEmpty()
                val legacyFullAbsent = StudentRecord.isAbsentMark(totalVal) && rawCont.isBlank() && rawSum.isBlank()
                val contVal = if (legacyFullAbsent || StudentRecord.isAbsentMark(rawCont)) StudentRecord.ABSENT_MARKER else rawCont
                val sumVal = if (legacyFullAbsent || StudentRecord.isAbsentMark(rawSum)) StudentRecord.ABSENT_MARKER else rawSum
                val isContAbsent = StudentRecord.isAbsentMark(contVal)
                val isSumAbsent = StudentRecord.isAbsentMark(sumVal)
                val cNumNow = if (isContAbsent) null else contVal.trim().toDoubleOrNull()
                val sNumNow = if (isSumAbsent) null else sumVal.trim().toDoubleOrNull()
                val isFullyAbsent = (isContAbsent && isSumAbsent) ||
                    (StudentRecord.isAbsentMark(totalVal) && cNumNow == null && sNumNow == null)
                val hasAbsentPart = isContAbsent || isSumAbsent || StudentRecord.isAbsentMark(totalVal)
                val combinedRow = combinedTotals.subjectRows.firstOrNull {
                    it.specByExamId[activeExam.examId]?.subjectId == spec.subjectId ||
                        it.subjectName.equals(spec.subjectName, ignoreCase = true)
                }

                fun updateParts(nextCont: String, nextSum: String) {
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
                        draftMarks[markKey] = ExamResultCalculator.formatMark((c ?: 0.0) + (s ?: 0.0))
                    } else if (nextContAbs || nextSumAbs) {
                        draftMarks[markKey] = StudentRecord.ABSENT_MARKER
                    } else {
                        draftMarks.remove(markKey)
                    }
                    draftRevision++
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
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
                                    label = {
                                        Text(
                                            text = strings.absentLabel,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    modifier = Modifier.testTag("mark_absent_chip_${spec.subjectId}")
                                )
                                val passReq = ExamResultCalculator.effectivePassMarks(spec)
                                val totalNum = if (isFullyAbsent) null else totalVal.trim().toDoubleOrNull()
                                val missingInHeld = !isFullyAbsent && totalNum == null && (activeExam.examId in heldExamIds)
                                val (livePassed, liveGrade, _) = ExamResultCalculator.evaluateGrade(
                                    obtained = totalNum,
                                    fullMarks = spec.fullMarks,
                                    passMarks = passReq,
                                    isAbsent = isFullyAbsent,
                                    hasAbsentPart = hasAbsentPart,
                                    isMissingInHeldExam = missingInHeld
                                )
                                val badgeHasVal = totalNum != null || isFullyAbsent || missingInHeld
                                val badgeIsFail = isFullyAbsent || missingInHeld || (totalNum != null && !livePassed)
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
                                            liveGrade == "ABS+ F" -> "ABS+ F"
                                            livePassed -> "$liveGrade • ${strings.resultPass}"
                                            else -> "$liveGrade • ${strings.resultFail}"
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

                        val cardError = MarkValidation.validatePartsOrTotal(
                            contRaw = contVal,
                            sumRaw = sumVal,
                            totalRaw = totalVal,
                            fullMarks = spec.fullMarks,
                            subjectName = spec.subjectName
                        )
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
                                        onNext = { runCatching { sumReq.requestFocus() } },
                                        onDone = { runCatching { sumReq.requestFocus() } }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(contReq)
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
                                        imeAction = if (nextContReq != null) ImeAction.Next else ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = {
                                            runCatching { nextContReq?.requestFocus() ?: focusManager.clearFocus() }
                                        },
                                        onDone = {
                                            runCatching { nextContReq?.requestFocus() ?: focusManager.clearFocus() }
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(sumReq)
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
                                    val totNumCard = if (isFullyAbsent) null else totalVal.trim().toDoubleOrNull()
                                    val totPassReq = ExamResultCalculator.effectivePassMarks(spec)
                                    val cardFailColor = isFullyAbsent ||
                                        (totNumCard == null && activeExam.examId in heldExamIds) ||
                                        (totNumCard != null && totNumCard < totPassReq.toDouble())
                                    Text(
                                        text = if (isFullyAbsent) "ABS+ F" else totalVal.ifBlank { if (activeExam.examId in heldExamIds) "F" else "—" },
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (cardFailColor) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (summary.isFinalExam) {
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
                                            text = combinedRow?.threeTermAverage?.let { ExamResultCalculator.formatMark(it) } ?: "—",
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
            Spacer(Modifier.height(140.dp))
        }
    }

    if (showImportDialog) {
        MarksheetImportDialog(
            student = draftStudent,
            exam = activeExam,
            applicableSpecs = applicableSpecs,
            onApplyImportedMarks = { importedMap ->
                importedMap.forEach { (spec, parts) ->
                    val resolvedId = draftStudent.resolveExamSubjectId(activeExam.examId, spec).ifBlank { spec.subjectId }
                    val markKey = student.examMarkKey(activeExam.examId, resolvedId)
                    val contKey = student.examContinuousKey(activeExam.examId, resolvedId)
                    val sumKey = student.examSummativeKey(activeExam.examId, resolvedId)
                    if (parts.first.isNotBlank()) draftMarks[contKey] = parts.first
                    if (parts.second.isNotBlank()) draftMarks[sumKey] = parts.second
                    if (parts.third.isNotBlank()) draftMarks[markKey] = parts.third
                }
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
 * 3-Term Combined Marksheet Chart:
 * - No Pass column
 * - 3 individual columns per Term Examination: Continuous | Summative | Total Obtained (auto-summed)
 * - 3-Term Average column at the end + Grade/Status
 */
@Composable
internal fun MarksheetFormTableCard(
    student: StudentRecord,
    exam: ExamTermConfig,
    examConfigs: List<ExamTermConfig>,
    summary: StudentExamResultSummary,
    combinedTotals: CombinedThreeTermTotals,
    teacherProfile: TeacherProfile?,
    showFullThreeTermTable: Boolean = true,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val normalizedExams = remember(examConfigs) { ExamDefaults.ensureThreeExams(examConfigs) }

    val subjectColW = 116.dp
    val fullColW = 42.dp
    val contColW = 44.dp
    val sumColW = 44.dp
    val termTotColW = 50.dp
    val termGroupW = contColW + sumColW + termTotColW // 138.dp
    val avgColW = 68.dp
    val gradeColW = 72.dp

    fun fmt(v: Double?): String = v?.let { ExamResultCalculator.formatMark(it) } ?: "—"

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Center: School + Exam Name ONLY (No School ID / EMIS)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val schoolTitle = teacherProfile?.schoolName?.ifBlank { strings.appName } ?: strings.appName
                Text(
                    text = schoolTitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${strings.localizeExamTitle(exam)} • ${student.academicYear}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            HorizontalDivider()

            // Left: Name, Class, Roll, Merit Position | Right: 3:4 (1.5"x2") Student Photo
            val context = LocalContext.current
            val effectiveRoomId = teacherProfile?.schoolRoomId?.trim().orEmpty().ifBlank { student.schoolId.trim() }
            val safeRoomId = effectiveRoomId.ifBlank { "default" }
            var previewPhoto by remember(student.id, student.drivePhotoFileId, student.photoBase64, safeRoomId) {
                mutableStateOf<ImageBitmap?>(
                    LocalPhotoStore.getCachedFullStudentPhoto(safeRoomId, student)
                )
            }
            LaunchedEffect(student.id, student.drivePhotoFileId, student.photoBase64, safeRoomId) {
                if (previewPhoto == null) {
                    previewPhoto = withContext(Dispatchers.IO) {
                        LocalPhotoStore.loadStudentPhotoBitmap(context, safeRoomId, student)
                    } ?: if (effectiveRoomId.isNotBlank() && student.drivePhotoFileId.isNotBlank()) {
                        LocalPhotoStore.ensureStudentPhotoBitmapAsync(context, effectiveRoomId, student)
                    } else null
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val displayName = student.combinedDisplayName()
                        val clsStr = strings.localizeClass(student.classLevel)
                        val meritStr = summary.meritPosition?.let { ExamResultCalculator.ordinal(it) } ?: "—"
                        Text(
                            text = "${strings.resultSheetStudentName}: $displayName",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${strings.resultSheetClassName}: $clsStr",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val rollAndIdText = if (student.uniqueStudentId.isNotBlank()) {
                            "${strings.resultSheetRollNo}: ${student.rollNumber.ifBlank { "—" }} • ID: ${student.uniqueStudentId}"
                        } else {
                            "${strings.resultSheetRollNo}: ${student.rollNumber.ifBlank { "—" }}"
                        }
                        Text(
                            text = rollAndIdText,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Surface(
                            color = Color(0xFF065F46),
                            border = BorderStroke(1.dp, Color(0xFF047857)),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                text = "${strings.meritPositionLabel}: $meritStr",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (student.isScholarshipSelected(student.academicYear.toInt())) {
                            val schLabel = student.scholarshipBadgeText(
                                isBangla = strings.language == AppLanguage.BN,
                                year = student.academicYear.toInt()
                            )
                            Surface(
                                color = Color(0xFFFEF3C7),
                                border = BorderStroke(1.dp, Color(0xFFD97706)),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .padding(top = 3.dp)
                                    .testTag("marksheet_form_scholarship_badge")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EmojiEvents,
                                        contentDescription = null,
                                        tint = Color(0xFFB45309),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = schLabel,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF78350F)
                                    )
                                }
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(width = 66.dp, height = 88.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, borderColor, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = previewPhoto
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = "${student.primaryName()} marksheet photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        } else {
                            Text(
                                text = "1.5×2\nPhoto",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Text(
                text = strings.swipeTableHint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )

            if (!showFullThreeTermTable && !summary.isFinalExam) {
                // Single-Exam Focused Marksheet Table (1st & 2nd Terminal Exams)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                        .horizontalScroll(rememberScrollState())
                ) {
                    Row(
                        modifier = Modifier
                            .height(IntrinsicSize.Min)
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            strings.resultSheetSubjectCol,
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(subjectColW).padding(horizontal = 8.dp)
                        )
                        VerticalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f))
                        Text(
                            strings.resultSheetFullCol,
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(fullColW)
                        )
                        VerticalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f))
                        Text(
                            strings.continuousShortCol,
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(56.dp)
                        )
                        VerticalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f))
                        Text(
                            strings.summativeShortCol,
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(56.dp)
                        )
                        VerticalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f))
                        Text(
                            strings.resultSheetObtainedCol,
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(64.dp)
                        )
                        VerticalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f))
                        Text(
                            strings.resultSheetGradeCol,
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(gradeColW + 14.dp).padding(horizontal = 4.dp)
                        )
                    }
                    HorizontalDivider(color = borderColor)

                    summary.subjectEvaluations.forEachIndexed { idx, ev ->
                        val bg = if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface
                        Row(
                            modifier = Modifier
                                .height(IntrinsicSize.Min)
                                .background(bg)
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                ev.spec.subjectName,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(subjectColW).padding(horizontal = 8.dp)
                            )
                            VerticalDivider(color = borderColor.copy(alpha = 0.6f))
                            Text(
                                ev.spec.fullMarks.toString(),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(fullColW)
                            )
                            VerticalDivider(color = borderColor.copy(alpha = 0.5f))
                            val contAbs = ev.isAbsent || ev.continuousAbsent
                            val sumAbs = ev.isAbsent || ev.summativeAbsent
                            Text(
                                if (contAbs) "ABS" else fmt(ev.continuous),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (contAbs) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(56.dp)
                            )
                            VerticalDivider(color = borderColor.copy(alpha = 0.5f))
                            Text(
                                if (sumAbs) "ABS" else fmt(ev.summative),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sumAbs) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(56.dp)
                            )
                            VerticalDivider(color = borderColor.copy(alpha = 0.5f))
                            Text(
                                when {
                                    ev.isAbsent -> "ABS"
                                    ev.isMissingInHeldExam -> "F"
                                    else -> fmt(ev.obtained)
                                },
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (ev.isAbsent || ev.isMissingInHeldExam || (!ev.isPassed && ev.hasScore)) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(64.dp)
                            )
                            VerticalDivider(color = borderColor.copy(alpha = 0.6f))
                            val stText = when {
                                ev.isAbsPlusFail -> "ABS+ F"
                                ev.isMissingInHeldExam -> "${ev.letterGrade} (${strings.resultFail})"
                                !ev.hasScore -> "—"
                                ev.isPassed -> "${ev.letterGrade} (${strings.resultPass})"
                                else -> "${ev.letterGrade} (${strings.resultFail})"
                            }
                            val stColor = when {
                                ev.isAbsPlusFail || ev.isMissingInHeldExam -> MaterialTheme.colorScheme.error
                                !ev.hasScore -> MaterialTheme.colorScheme.onSurfaceVariant
                                ev.isPassed -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.error
                            }
                            Text(
                                stText,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall,
                                color = stColor,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(gradeColW + 14.dp).padding(horizontal = 4.dp)
                            )
                        }
                        HorizontalDivider(color = borderColor.copy(alpha = 0.5f))
                    }

                    // Single-Exam Total Row
                    Row(
                        modifier = Modifier
                            .height(IntrinsicSize.Min)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            strings.resultSheetTotalRow,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(subjectColW).padding(horizontal = 8.dp)
                        )
                        VerticalDivider(color = borderColor)
                        Text(
                            summary.configuredFullMarks.toString(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(fullColW)
                        )
                        VerticalDivider(color = borderColor.copy(alpha = 0.5f))
                        val contTot = summary.subjectEvaluations.sumOf { it.continuous ?: 0.0 }
                        val sumTot = summary.subjectEvaluations.sumOf { it.summative ?: 0.0 }
                        Text(
                            if (contTot > 0.0) ExamResultCalculator.formatMark(contTot) else "—",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(56.dp)
                        )
                        VerticalDivider(color = borderColor.copy(alpha = 0.5f))
                        Text(
                            if (sumTot > 0.0) ExamResultCalculator.formatMark(sumTot) else "—",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(56.dp)
                        )
                        VerticalDivider(color = borderColor.copy(alpha = 0.5f))
                        Text(
                            if (summary.scoredCount > 0 || summary.outcome == ExamPassOutcome.FAIL) ExamResultCalculator.formatMark(summary.totalObtained) else "—",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (summary.outcome == ExamPassOutcome.FAIL) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(64.dp)
                        )
                        VerticalDivider(color = borderColor)
                        val totalResText = when (summary.outcome) {
                            ExamPassOutcome.PASS -> "${strings.resultPass} (${ExamResultCalculator.formatGpa(summary.gpa)})"
                            ExamPassOutcome.FAIL -> "${strings.resultFail} (${summary.failedSubjectsCount}F)"
                            ExamPassOutcome.PENDING -> strings.resultPending
                        }
                        Text(
                            totalResText,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (summary.outcome == ExamPassOutcome.FAIL) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(gradeColW + 14.dp).padding(horizontal = 4.dp)
                        )
                    }
                }
            } else {
                // Full Combined 3-Term Academic Year Marksheet Table (Final / 3rd Exam ONLY)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                        .horizontalScroll(rememberScrollState())
                ) {
                    // Tier 1 Group Header
                    Row(
                        modifier = Modifier
                            .height(IntrinsicSize.Min)
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            strings.resultSheetSubjectCol,
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .width(subjectColW)
                                .padding(horizontal = 8.dp)
                        )
                        VerticalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f))
                        Text(
                            strings.resultSheetFullCol,
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(fullColW)
                        )
                        normalizedExams.forEach { termExam ->
                            VerticalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.35f))
                            Text(
                                text = strings.localizeExamTitle(termExam),
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .width(termGroupW)
                                    .padding(horizontal = 4.dp)
                            )
                        }
                        VerticalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.35f))
                        Text(
                            strings.threeTermAverageCol,
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .width(avgColW)
                                .padding(horizontal = 4.dp)
                        )
                        VerticalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f))
                        Text(
                            strings.resultSheetGradeCol,
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .width(gradeColW)
                                .padding(horizontal = 4.dp)
                        )
                    }

                    // Tier 2 Sub-Header (Cont. | Sum. | Total per Term)
                    Row(
                        modifier = Modifier
                            .height(IntrinsicSize.Min)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(Modifier.width(subjectColW))
                        VerticalDivider(color = borderColor)
                        Spacer(Modifier.width(fullColW))
                        repeat(3) {
                            VerticalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                            Text(
                                strings.continuousShortCol,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier.width(contColW)
                            )
                            VerticalDivider(color = borderColor.copy(alpha = 0.6f))
                            Text(
                                strings.summativeShortCol,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier.width(sumColW)
                            )
                            VerticalDivider(color = borderColor.copy(alpha = 0.6f))
                            Text(
                                strings.totalShortCol,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier.width(termTotColW)
                            )
                        }
                        VerticalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                        Text(
                            strings.threeTermAverageCol,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.width(avgColW)
                        )
                        VerticalDivider(color = borderColor)
                        Text(
                            strings.resultSheetOverallResult,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.width(gradeColW)
                        )
                    }

                    HorizontalDivider(color = borderColor)

                    // Subject Rows across all 3 Terms
                    combinedTotals.subjectRows.forEachIndexed { idx, row ->
                        val bg = if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceContainerLow
                        else MaterialTheme.colorScheme.surface
                        Row(
                            modifier = Modifier
                                .height(IntrinsicSize.Min)
                                .background(bg)
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                row.subjectName,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .width(subjectColW)
                                    .padding(horizontal = 8.dp)
                            )
                            VerticalDivider(color = borderColor.copy(alpha = 0.6f))
                            Text(
                                row.fullMarks.toString(),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(fullColW)
                            )
                            listOf(row.term1, row.term2, row.term3).forEach { term ->
                                val contAbs = term.isAbsent || term.continuousAbsent
                                val sumAbs = term.isAbsent || term.summativeAbsent
                                VerticalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                                Text(
                                    if (contAbs) "ABS" else fmt(term.continuous),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (contAbs) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(contColW)
                                )
                                VerticalDivider(color = borderColor.copy(alpha = 0.45f))
                                Text(
                                    if (sumAbs) "ABS" else fmt(term.summative),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sumAbs) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(sumColW)
                                )
                                VerticalDivider(color = borderColor.copy(alpha = 0.45f))
                                Text(
                                    when {
                                        term.isAbsent -> "ABS"
                                        term.total != null -> fmt(term.total)
                                        term.isMissingInHeldExam -> "F"
                                        else -> "—"
                                    },
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        term.isAbsPlusFail || term.isAbsent || term.isMissingInHeldExam || term.isFailed -> MaterialTheme.colorScheme.error
                                        term.total != null -> MaterialTheme.colorScheme.onSurface
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(termTotColW)
                                )
                            }
                            VerticalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                            Text(
                                fmt(row.threeTermAverage),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (row.threeTermAverage != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(avgColW)
                            )
                            VerticalDivider(color = borderColor.copy(alpha = 0.6f))
                            val stColor = when {
                                row.activeTermAbsPlusFail -> MaterialTheme.colorScheme.error
                                !row.activeTermHasScore -> MaterialTheme.colorScheme.onSurfaceVariant
                                row.activeTermPassed -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.error
                            }
                            val stText = when {
                                row.activeTermAbsPlusFail -> "ABS+ F"
                                !row.activeTermHasScore -> "—"
                                row.activeTermPassed -> "${row.activeTermGrade} (${strings.resultPass})"
                                else -> "${row.activeTermGrade} (${strings.resultFail})"
                            }
                            Text(
                                stText,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall,
                                color = stColor,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .width(gradeColW)
                                    .padding(horizontal = 4.dp)
                            )
                        }
                        HorizontalDivider(color = borderColor.copy(alpha = 0.5f))
                    }

                    // Bottom Auto-Calculated Total Summary Row
                    Row(
                        modifier = Modifier
                            .height(IntrinsicSize.Min)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            strings.resultSheetTotalRow,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .width(subjectColW)
                                .padding(horizontal = 8.dp)
                        )
                        VerticalDivider(color = borderColor)
                        Text(
                            combinedTotals.configuredFullMarks.toString(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(fullColW)
                        )
                        val termTotalsList = listOf(
                            Triple(combinedTotals.t1ContTotal, combinedTotals.t1SumTotal, Triple(combinedTotals.t1Total, combinedTotals.t1HasScore || combinedTotals.t1Held, combinedTotals.t1AllAbsent)),
                            Triple(combinedTotals.t2ContTotal, combinedTotals.t2SumTotal, Triple(combinedTotals.t2Total, combinedTotals.t2HasScore || combinedTotals.t2Held, combinedTotals.t2AllAbsent)),
                            Triple(combinedTotals.t3ContTotal, combinedTotals.t3SumTotal, Triple(combinedTotals.t3Total, combinedTotals.t3HasScore || combinedTotals.t3Held, combinedTotals.t3AllAbsent))
                        )
                        termTotalsList.forEach { (cSum, sSum, totTriple) ->
                            val (tVal, tHas, tAbsent) = totTriple
                            VerticalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                            Text(
                                if (tAbsent) "ABS" else if (tHas && cSum > 0.0) ExamResultCalculator.formatMark(cSum) else "—",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (tAbsent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(contColW)
                            )
                            VerticalDivider(color = borderColor.copy(alpha = 0.5f))
                            Text(
                                if (tAbsent) "ABS" else if (tHas && sSum > 0.0) ExamResultCalculator.formatMark(sSum) else "—",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (tAbsent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(sumColW)
                            )
                            VerticalDivider(color = borderColor.copy(alpha = 0.5f))
                            Text(
                                if (tAbsent) "ABS" else if (tHas) ExamResultCalculator.formatMark(tVal) else "—",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (tAbsent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(termTotColW)
                            )
                        }
                        VerticalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        Text(
                            fmt(combinedTotals.threeTermAvgTotal),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(avgColW)
                        )
                        VerticalDivider(color = borderColor)
                        val totalResultText = when (summary.outcome) {
                            ExamPassOutcome.PASS -> "${strings.resultPass} (${ExamResultCalculator.formatGpa(summary.gpa)})"
                            ExamPassOutcome.FAIL -> "${strings.resultFail} (${summary.totalFailedAllExamsCount}F)"
                            ExamPassOutcome.PENDING -> strings.resultPending
                        }
                        Text(
                            totalResultText,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (summary.outcome == ExamPassOutcome.FAIL) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .width(gradeColW)
                                .padding(horizontal = 4.dp)
                        )
                    }
                }
            }

            if ((showFullThreeTermTable || summary.isFinalExam) && summary.meritPosition != null) {
                Surface(
                    color = Color(0xFF065F46),
                    border = BorderStroke(1.5.dp, Color(0xFF047857)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${strings.meritPositionLabel}: ${ExamResultCalculator.ordinal(summary.meritPosition)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                    }
                }
            }

            // Auto-filled Class Teacher & Head Teacher Signature Strip
            val resolvedClassTeacher = teacherProfile?.classTeacherFor(student.classLevel).orEmpty().trim()
            val resolvedHeadTeacher = teacherProfile?.headTeacherName.orEmpty().trim()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = resolvedClassTeacher.ifBlank { " " },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    HorizontalDivider(
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .fillMaxWidth()
                    )
                    Text(
                        text = strings.resultSheetClassTeacherSig,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = resolvedHeadTeacher.ifBlank { " " },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    HorizontalDivider(
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .fillMaxWidth()
                    )
                    Text(
                        text = strings.resultSheetHeadTeacherSig,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

private data class UnlinkedExamMarksGroup(
    val subjectId: String,
    val studentCount: Int,
    val samplePreview: String,
    val suggestedName: String,
    val suggestedFullMarks: Long,
    val suggestedPassMarks: Long
)

private const val RAW_EXAM_KEY_PREFIX = "RAWKEY:"

/**
 * Counts how many unlinked subjectIds have saved marks in [allStudents] for [classLevel] & [exam]
 * that are not currently active in [exam.subjects] (checking both primary `subjectId` and `aliasSubjectIds`).
 */
fun countUnlinkedSubjectIdsInClass(
    exam: ExamTermConfig,
    classLevel: String,
    allStudents: List<StudentRecord>
): Int {
    val classStudents = allStudents.filter { it.classLevel.equals(classLevel, ignoreCase = true) }
    if (classStudents.isEmpty()) return 0
    val activeIds = exam.subjects
        .filter { it.appliesToClass(classLevel) }
        .flatMap { it.allCandidateIds() }
        .toSet()
    val prefix = "${exam.examId}__"
    val unlinkedIds = mutableSetOf<String>()
    classStudents.forEach { stu ->
        stu.examResults.keys.forEach { rawKey ->
            if (rawKey.startsWith(prefix)) {
                val subId = rawKey.removePrefix(prefix)
                    .removeSuffix("__cont")
                    .removeSuffix("__sum")
                if (subId.isNotBlank() && subId !in activeIds && stu.examMarkRaw(exam.examId, subId).isNotBlank()) {
                    unlinkedIds += subId
                }
            }
        }
    }
    return unlinkedIds.size
}

/**
 * Scans ALL 3 exams in [exams] (plus any non-standard legacy `examResults` keys) for unlinked saved marks
 * belonging to [classLevel]. Returns `Pair(totalUnlinkedGroupsCount, firstExamIndexWithUnlinkedOrNull)`.
 */
fun countUnlinkedSubjectIdsAcrossAllExamsInClass(
    exams: List<ExamTermConfig>,
    classLevel: String,
    allStudents: List<StudentRecord>
): Pair<Int, Int?> {
    val normalized = ExamDefaults.ensureThreeExams(exams)
    val classStudents = allStudents.filter { it.classLevel.equals(classLevel, ignoreCase = true) }
    if (classStudents.isEmpty()) return 0 to null
    var total = 0
    var firstIdx: Int? = null
    normalized.forEachIndexed { idx, exam ->
        val c = countUnlinkedSubjectIdsInClass(exam, classLevel, classStudents)
        if (c > 0) {
            total += c
            if (firstIdx == null) firstIdx = idx
        }
    }
    val knownPrefixes = normalized.map { "${it.examId}__" }
    val activeAll = normalized.flatMap { it.subjects }
        .filter { it.appliesToClass(classLevel) }
        .flatMap { it.allCandidateIds() }
        .toSet()
    val extraRawKeys = mutableSetOf<String>()
    classStudents.forEach { stu ->
        stu.examResults.forEach { (rawKey, rawVal) ->
            if (rawVal.isNotBlank() && knownPrefixes.none { rawKey.startsWith(it) }) {
                val cleanBase = rawKey.removeSuffix("__cont").removeSuffix("__sum")
                if (cleanBase !in activeAll) {
                    extraRawKeys += cleanBase
                }
            }
        }
    }
    total += extraRawKeys.size
    return total to (firstIdx ?: if (extraRawKeys.isNotEmpty()) 0 else null)
}

/**
 * Isolates a single [MarksheetSubjectSpec] inside [this] mutable list at [index] for [activeClass]
 * ONLY if it currently covers more than 1 class. Other classes keep the original spec and original `subjectId`
 * at the exact original position, while [activeClass] receives an isolated single-class copy that retains
 * all original IDs in `aliasSubjectIds` so ZERO saved marks are ever lost.
 * Returns the index of the single-class spec for [activeClass].
 */
private fun MutableList<MarksheetSubjectSpec>.isolateSlotForClass(
    index: Int,
    activeClass: String
): Int {
    val existing = this[index]
    val excluded = existing.scopedExcluding(activeClass) ?: return index
    val dedicated = existing.copy(
        subjectId = generateShortId("es"),
        classScope = activeClass
    ).withAliases(existing.allCandidateIds())
    this[index] = excluded
    add(index + 1, dedicated)
    return index + 1
}

/**
 * Moves [subjectId] up ([direction] = -1) or down ([direction] = +1) among the subjects
 * that apply to [activeClass].
 * STRICT PER-CLASS ISOLATION: If either swapped slot is shared across multiple classes (e.g. "All Classes"),
 * [activeClass] is split out cleanly BEFORE swapping so other classes (e.g. Class 4) keep their exact
 * original order, subjectIds, marks, and totals untouched, AND [activeClass] keeps all saved marks via
 * `aliasSubjectIds`.
 */
fun moveSubjectForClassInList(
    subjectsList: List<MarksheetSubjectSpec>,
    activeClass: String,
    subjectId: String,
    direction: Int
): List<MarksheetSubjectSpec> {
    val matchingIndices = subjectsList.indices.filter { subjectsList[it].appliesToClass(activeClass) }
    val posInClass = matchingIndices.indexOfFirst { subjectsList[it].subjectId == subjectId }
    if (posInClass < 0) return subjectsList
    val targetPosInClass = posInClass + direction
    if (targetPosInClass !in matchingIndices.indices) return subjectsList

    val working = subjectsList.toMutableList()
    var curA = matchingIndices[posInClass]
    var curB = matchingIndices[targetPosInClass]

    // Isolate higher index first so the lower index does not shift prior to its isolation
    if (curA > curB) {
        val nextA = working.isolateSlotForClass(curA, activeClass)
        val nextB = working.isolateSlotForClass(curB, activeClass)
        curA = if (nextB > curB) nextA + 1 else nextA
        curB = nextB
    } else {
        val nextB = working.isolateSlotForClass(curB, activeClass)
        val nextA = working.isolateSlotForClass(curA, activeClass)
        curB = if (nextA > curA) nextB + 1 else nextB
        curA = nextA
    }

    val tmp = working[curA]
    working[curA] = working[curB]
    working[curB] = tmp
    return working
}

/**
 * Reorders subjects of [targetClass] inside [targetExam] to match the display order of [orderedSourceSpecs],
 * isolating any shared specs first so other classes remain completely untouched and all saved marks stay linked
 * via `aliasSubjectIds`.
 */
fun reorderExamSubjectsForSingleClass(
    targetExam: ExamTermConfig,
    targetClass: String,
    orderedSourceSpecs: List<MarksheetSubjectSpec>
): ExamTermConfig {
    if (orderedSourceSpecs.size <= 1) return targetExam

    // Step 1: Isolate any shared spec applying to targetClass so other classes stay locked in-place
    val isolatedList = mutableListOf<MarksheetSubjectSpec>()
    targetExam.subjects.forEach { spec ->
        if (!spec.appliesToClass(targetClass)) {
            isolatedList += spec
        } else {
            val excluded = spec.scopedExcluding(targetClass)
            if (excluded == null) {
                isolatedList += spec
            } else {
                isolatedList += excluded
                isolatedList += spec.copy(
                    subjectId = generateShortId("es"),
                    classScope = targetClass
                ).withAliases(spec.allCandidateIds())
            }
        }
    }

    val matchingIndices = isolatedList.indices.filter { isolatedList[it].appliesToClass(targetClass) }
    if (matchingIndices.size <= 1) return targetExam.copy(subjects = isolatedList)

    val rankById = LinkedHashMap<String, Int>()
    val rankByName = LinkedHashMap<String, Int>()
    orderedSourceSpecs.forEachIndexed { idx, spec ->
        spec.allCandidateIds().forEach { id -> rankById.putIfAbsent(id, idx) }
        val normName = spec.subjectName.trim().lowercase()
        if (normName.isNotBlank()) rankByName.putIfAbsent(normName, idx)
    }

    val sortedMatching = matchingIndices.mapIndexed { originalPos, listIdx ->
        val spec = isolatedList[listIdx]
        val rank = spec.allCandidateIds().firstNotNullOfOrNull { rankById[it] }
            ?: rankByName[spec.subjectName.trim().lowercase()]
            ?: (orderedSourceSpecs.size + originalPos)
        Triple(rank, originalPos, spec)
    }.sortedWith(compareBy<Triple<Int, Int, MarksheetSubjectSpec>> { it.first }.thenBy { it.second })
        .map { it.third }

    matchingIndices.forEachIndexed { slot, targetListIdx ->
        isolatedList[targetListIdx] = sortedMatching[slot]
    }
    return targetExam.copy(subjects = isolatedList)
}

/**
 * Non-destructively applies the exact subject display order of [activeClass] from [sourceExamIdx]
 * across all other exams in [exams], isolating [activeClass] from any shared specs so no other class's
 * order, IDs, marks, or results are ever affected.
 */
fun syncClassOrderAcrossAllExams(
    exams: List<ExamTermConfig>,
    sourceExamIdx: Int,
    activeClass: String
): List<ExamTermConfig> {
    if (exams.isEmpty() || sourceExamIdx !in exams.indices) return exams
    val sourceClassSpecs = exams[sourceExamIdx].subjects.filter { it.appliesToClass(activeClass) }
    if (sourceClassSpecs.size <= 1) return exams

    return exams.mapIndexed { idx, exam ->
        if (idx == sourceExamIdx) exam
        else reorderExamSubjectsForSingleClass(exam, activeClass, sourceClassSpecs)
    }
}

/**
 * Optional (non-mandatory) helper to apply [sourceClass]'s subject display order inside [exam]
 * to specifically chosen [targetClasses] ONLY — leaving all unselected classes and all saved marks untouched.
 */
fun applyClassOrderToSelectedClasses(
    exam: ExamTermConfig,
    sourceClass: String,
    targetClasses: Set<String>
): ExamTermConfig {
    val cleanTargets = targetClasses
        .map { it.trim() }
        .filter { it.isNotBlank() && !it.equals(sourceClass.trim(), ignoreCase = true) }
    if (cleanTargets.isEmpty()) return exam
    val sourceSpecs = exam.subjects.filter { it.appliesToClass(sourceClass) }
    if (sourceSpecs.size <= 1) return exam
    var updated = exam
    cleanTargets.forEach { targetCls ->
        updated = reorderExamSubjectsForSingleClass(updated, targetCls, sourceSpecs)
    }
    return updated
}

/**
 * Re-links [targetSpec] for [activeClass] to [savedSubjectId] IN-PLACE (preserving exact `#1, #2...`
 * subject position AND preserving previous IDs in `aliasSubjectIds`). If [targetSpec] was shared
 * across multiple classes, other classes retain the original spec and ID untouched.
 */
fun relinkSubjectToSavedIdInList(
    subjectsList: List<MarksheetSubjectSpec>,
    activeClass: String,
    targetSpec: MarksheetSubjectSpec,
    savedSubjectId: String
): List<MarksheetSubjectSpec> {
    val covered = targetSpec.coveredClasses()
    val out = mutableListOf<MarksheetSubjectSpec>()
    subjectsList.forEach { existing ->
        if (existing.subjectId != targetSpec.subjectId) {
            out += existing
        } else if (covered.size <= 1) {
            out += existing.copy(
                subjectId = savedSubjectId,
                classScope = activeClass
            ).withAliases(existing.allCandidateIds())
        } else {
            existing.scopedExcluding(activeClass)?.let { out += it }
            out += existing.copy(
                subjectId = savedSubjectId,
                classScope = activeClass
            ).withAliases(existing.allCandidateIds())
        }
    }
    return out
}

@Composable
fun MarksheetCustomizerDialog(
    examConfigs: List<ExamTermConfig>,
    initialExamIndex: Int = 0,
    defaultClassScope: String = "Class 1",
    schoolSubjects: List<SubjectDefinition> = emptyList(),
    allStudents: List<StudentRecord> = emptyList(),
    isAdmin: Boolean = true,
    isSaving: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (List<ExamTermConfig>) -> Unit,
    onRegainUnlinkedMarksToSubject: ((examId: String, classLevel: String, sourceSubjectId: String, targetSubjectId: String, targetSubjectName: String, onSuccess: () -> Unit) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BN
    var draftConfigs by remember(examConfigs) {
        mutableStateOf(ExamDefaults.ensureThreeExams(examConfigs))
    }
    var selectedExamIdx by remember(initialExamIndex) {
        mutableIntStateOf(initialExamIndex.coerceIn(0, 2))
    }
    var activeClass by remember(defaultClassScope) {
        mutableStateOf(if (defaultClassScope in ClassLevels.ALL) defaultClassScope else "Class 1")
    }

    val currentExam = draftConfigs[selectedExamIdx]
    var examTitleInput by remember(selectedExamIdx, currentExam.title) { mutableStateOf(currentExam.title) }

    val classSubjects = remember(currentExam.subjects, activeClass) {
        currentExam.subjects.filter { it.appliesToClass(activeClass) }
    }
    val matchingSchoolSubjects = remember(schoolSubjects, activeClass) {
        schoolSubjects.filter { it.appliesToClass(activeClass) }
    }

    val unlinkedMarksGroups by produceState(
        emptyList<UnlinkedExamMarksGroup>(),
        allStudents,
        activeClass,
        currentExam,
        draftConfigs,
        schoolSubjects
    ) {
        value = withContext(Dispatchers.Default) {
            val classStudents = allStudents.filter { it.classLevel.equals(activeClass, ignoreCase = true) }
            val activeIds = currentExam.subjects
                .filter { it.appliesToClass(activeClass) }
                .flatMap { it.allCandidateIds() }
                .toSet()
            val allKnownExamPrefixes = draftConfigs.map { "${it.examId}__" }
            val activeIdsAllExams = draftConfigs.flatMap { it.subjects }
                .filter { it.appliesToClass(activeClass) }
                .flatMap { it.allCandidateIds() }
                .toSet()
            val prefix = "${currentExam.examId}__"
            val bySubId = linkedMapOf<String, MutableList<Pair<StudentRecord, String>>>()

            classStudents.forEach { stu ->
                val seenSubIdsForStu = mutableSetOf<String>()
                stu.examResults.keys.forEach { rawKey ->
                    if (rawKey.startsWith(prefix)) {
                        val subId = rawKey.removePrefix(prefix)
                            .removeSuffix("__cont")
                            .removeSuffix("__sum")
                        if (subId.isNotBlank() && subId !in activeIds && seenSubIdsForStu.add(subId)) {
                            val markStr = stu.examMarkRaw(currentExam.examId, subId)
                            if (markStr.isNotBlank()) {
                                bySubId.getOrPut(subId) { mutableListOf() }.add(stu to markStr)
                            }
                        }
                    } else if (allKnownExamPrefixes.none { rawKey.startsWith(it) }) {
                        val baseRaw = rawKey.removeSuffix("__cont").removeSuffix("__sum")
                        val rawToken = "$RAW_EXAM_KEY_PREFIX$baseRaw"
                        if (baseRaw.isNotBlank() && baseRaw !in activeIdsAllExams && seenSubIdsForStu.add(rawToken)) {
                            val directVal = stu.examResults[baseRaw]?.trim().orEmpty()
                                .ifBlank { stu.examResults[rawKey]?.trim().orEmpty() }
                            if (directVal.isNotBlank()) {
                                bySubId.getOrPut(rawToken) { mutableListOf() }.add(stu to directVal)
                            }
                        }
                    }
                }
            }

            bySubId.map { (subId, pairs) ->
                val lookupId = subId.removePrefix(RAW_EXAM_KEY_PREFIX).substringAfter("__", subId.removePrefix(RAW_EXAM_KEY_PREFIX))
                val knownSpec = draftConfigs.flatMap { it.subjects }.firstOrNull {
                    it.subjectId == subId || it.subjectId == lookupId || lookupId in it.aliasSubjectIds
                }
                val knownSchoolSub = schoolSubjects.firstOrNull { it.id == subId || it.id == lookupId }
                val suggestedName = knownSpec?.subjectName?.takeIf { it.isNotBlank() }
                    ?: knownSchoolSub?.name?.takeIf { it.isNotBlank() }
                    ?: ""
                val suggestedFull = knownSpec?.fullMarks ?: 100L
                val suggestedPass = knownSpec?.let { ExamResultCalculator.effectivePassMarks(it) } ?: 33L
                val preview = pairs.take(3).joinToString(" • ") { (stu, mark) ->
                    val rollPart = stu.rollNumber.ifBlank { "—" }
                    val namePart = stu.primaryName().take(12)
                    "Roll $rollPart ($namePart): $mark"
                }
                UnlinkedExamMarksGroup(
                    subjectId = subId,
                    studentCount = pairs.size,
                    samplePreview = preview,
                    suggestedName = suggestedName,
                    suggestedFullMarks = suggestedFull,
                    suggestedPassMarks = suggestedPass
                )
            }
        }
    }

    val recoverNameDrafts = remember { mutableStateMapOf<String, String>() }
    val recoverFullDrafts = remember { mutableStateMapOf<String, Long>() }
    val recoverTargetSubjectSelection = remember { mutableStateMapOf<String, String>() }

    var newSubjectName by remember { mutableStateOf("") }
    var newSubjectCode by remember { mutableStateOf("") }
    var newCodeManuallyEdited by remember { mutableStateOf(false) }
    var autoLinkTerm1To2And3 by remember { mutableStateOf(true) }
    var newFullMarks by remember { mutableStateOf("100") }
    var newPassMarks by remember { mutableStateOf("33") }
    var passManuallyEdited by remember { mutableStateOf(false) }
    var newHighestOverride by remember { mutableStateOf("") }
    var editingSubject by remember { mutableStateOf<MarksheetSubjectSpec?>(null) }
    var showOptionalCopyOrderDialog by remember { mutableStateOf(false) }
    var syncedNotice by remember { mutableStateOf<String?>(null) }

    var pendingImpactTitle by remember { mutableStateOf("") }
    var pendingImpactSubtitle by remember { mutableStateOf("") }
    var pendingImpactConfirmLabel by remember { mutableStateOf("") }
    var pendingImpactList by remember { mutableStateOf<List<ChangeImpactItem>>(emptyList()) }
    var pendingImpactAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val pendingMarksheetImpacts = remember(examConfigs, draftConfigs, activeClass, allStudents, isBn) {
        computeMarksheetChangeImpacts(
            original = examConfigs,
            updated = draftConfigs,
            activeClass = activeClass,
            allStudents = allStudents,
            isBn = isBn
        )
    }

    fun requestImpactConfirm(
        title: String,
        subtitle: String,
        confirmLabel: String,
        impacts: List<ChangeImpactItem>,
        onConfirmed: () -> Unit
    ) {
        if (impacts.isEmpty()) {
            onConfirmed()
        } else {
            pendingImpactTitle = title
            pendingImpactSubtitle = subtitle
            pendingImpactConfirmLabel = confirmLabel
            pendingImpactList = impacts
            pendingImpactAction = onConfirmed
        }
    }

    fun updateCurrentExam(transform: (ExamTermConfig) -> ExamTermConfig) {
        draftConfigs = draftConfigs.mapIndexed { idx, exam ->
            if (idx == selectedExamIdx) transform(exam) else exam
        }
    }

    /**
     * Removes [targetSpec] from [activeClass] ONLY.
     * If [targetSpec] was shared across multiple classes (e.g. "All Classes" or "Class 3 - Class 5"),
     * the original spec (and its subjectId + marks) is preserved for every OTHER class.
     */
    fun detachOrDeleteSubjectForActiveClass(
        subjectsList: List<MarksheetSubjectSpec>,
        targetSpec: MarksheetSubjectSpec
    ): List<MarksheetSubjectSpec> {
        val covered = targetSpec.coveredClasses()
        return if (covered.size <= 1) {
            subjectsList.filterNot { it.subjectId == targetSpec.subjectId }
        } else {
            val narrowed = targetSpec.scopedExcluding(activeClass)
            subjectsList.mapNotNull { existing ->
                if (existing.subjectId == targetSpec.subjectId) narrowed else existing
            }
        }
    }

    /**
     * Updates [targetSpec] for [targetClass] ONLY IN-PLACE (never scrambling `#1, #2...` order).
     * Smart mark preservation: keeps original IDs in `aliasSubjectIds` on BOTH sides if splitting
     * so ZERO saved marks are ever orphaned for either [targetClass] or any other class!
     */
    fun updateSubjectForSingleClassOnly(
        subjectsList: List<MarksheetSubjectSpec>,
        targetClass: String,
        targetSpec: MarksheetSubjectSpec,
        newName: String,
        newFull: Long,
        newPass: Long,
        newHighest: Long,
        newSubjectCode: String = targetSpec.subjectCode
    ): List<MarksheetSubjectSpec> {
        val covered = targetSpec.coveredClasses()
        return if (covered.size <= 1) {
            subjectsList.map { existing ->
                if (existing.subjectId == targetSpec.subjectId) {
                    existing.copy(
                        subjectName = newName,
                        classScope = targetClass,
                        fullMarks = newFull,
                        passMarks = newPass,
                        highestMarkOverride = newHighest,
                        subjectCode = SubjectCodeHelper.extractBaseCode(newSubjectCode).ifBlank { existing.subjectCode }
                    )
                } else existing
            }
        } else {
            val activeHasMarks = allStudents.any { stu ->
                stu.classLevel.equals(targetClass, ignoreCase = true) &&
                    stu.hasAnyMarkForSpec(currentExam.examId, targetSpec)
            }
            val othersHaveMarks = allStudents.any { stu ->
                !stu.classLevel.equals(targetClass, ignoreCase = true) &&
                    targetSpec.appliesToClass(stu.classLevel) &&
                    stu.hasAnyMarkForSpec(currentExam.examId, targetSpec)
            }
            val keepOriginalIdOnActive = activeHasMarks && !othersHaveMarks

            val preservedForOtherClasses = targetSpec.scopedExcluding(targetClass)?.let { narrowed ->
                if (keepOriginalIdOnActive) {
                    narrowed.copy(subjectId = generateShortId("es"))
                        .withAliases(targetSpec.allCandidateIds())
                } else {
                    narrowed
                }
            }
            val dedicatedSpec = MarksheetSubjectSpec(
                subjectId = if (keepOriginalIdOnActive) targetSpec.subjectId else generateShortId("es"),
                subjectName = newName,
                classScope = targetClass,
                fullMarks = newFull,
                passMarks = newPass,
                highestMarkOverride = newHighest,
                subjectCode = SubjectCodeHelper.extractBaseCode(newSubjectCode).ifBlank { targetSpec.subjectCode }
            ).withAliases(targetSpec.allCandidateIds())

            val result = mutableListOf<MarksheetSubjectSpec>()
            subjectsList.forEach { existing ->
                if (existing.subjectId == targetSpec.subjectId) {
                    preservedForOtherClasses?.let { result += it }
                    result += dedicatedSpec
                } else {
                    result += existing
                }
            }
            result
        }
    }

    /**
     * Optional (non-mandatory) multi-class helper: applies the edit from [sourceSpec] to [activeClass]
     * AND any explicitly user-selected [extraClasses], leaving all unselected classes & saved marks untouched.
     */
    fun updateSubjectForActiveAndSelectedClasses(
        subjectsList: List<MarksheetSubjectSpec>,
        sourceSpec: MarksheetSubjectSpec,
        extraClasses: Set<String>,
        newName: String,
        newFull: Long,
        newPass: Long,
        newHighest: Long,
        newSubjectCode: String = sourceSpec.subjectCode
    ): List<MarksheetSubjectSpec> {
        var working = updateSubjectForSingleClassOnly(
            subjectsList = subjectsList,
            targetClass = activeClass,
            targetSpec = sourceSpec,
            newName = newName,
            newFull = newFull,
            newPass = newPass,
            newHighest = newHighest,
            newSubjectCode = newSubjectCode
        )
        val extraTargets = extraClasses
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.equals(activeClass.trim(), ignoreCase = true) }
        extraTargets.forEach { targetCls ->
            val matching = working.firstOrNull { spec ->
                spec.appliesToClass(targetCls) && (
                    spec.subjectId == sourceSpec.subjectId ||
                        sourceSpec.allCandidateIds().any { it in spec.allCandidateIds() } ||
                        spec.subjectName.trim().equals(sourceSpec.subjectName.trim(), ignoreCase = true)
                    )
            }
            working = if (matching != null) {
                updateSubjectForSingleClassOnly(
                    subjectsList = working,
                    targetClass = targetCls,
                    targetSpec = matching,
                    newName = newName,
                    newFull = newFull,
                    newPass = newPass,
                    newHighest = newHighest,
                    newSubjectCode = matching.subjectCode
                )
            } else {
                working + MarksheetSubjectSpec(
                    subjectId = generateShortId("es"),
                    subjectName = newName,
                    classScope = targetCls,
                    fullMarks = newFull,
                    passMarks = newPass,
                    highestMarkOverride = newHighest,
                    subjectCode = SubjectCodeHelper.suggestBaseCode(newName, targetCls)
                )
            }
        }
        return working
    }

    /**
     * Auto-links subjects configured for [activeClass] in Term 1 (`exam_1`) into Term 2 & Term 3
     * while preserving any existing subjectIds/aliases and saved marks for all classes.
     */
    fun autoLinkTerm1SpecsToTerms2And3(newSpecs: List<MarksheetSubjectSpec>) {
        if (selectedExamIdx != 0 || !autoLinkTerm1To2And3 || newSpecs.isEmpty()) return
        draftConfigs = draftConfigs.mapIndexed { idx, exam ->
            if (idx == 0) {
                exam
            } else {
                var nextSubjects = exam.subjects
                newSpecs.forEach { src ->
                    val already = nextSubjects.firstOrNull { existing ->
                        existing.appliesToClass(activeClass) && (
                            existing.subjectName.trim().equals(src.subjectName.trim(), ignoreCase = true) ||
                                (src.subjectCode.isNotBlank() && existing.subjectCode.equals(src.subjectCode, ignoreCase = true))
                            )
                    }
                    if (already == null) {
                        nextSubjects = nextSubjects + MarksheetSubjectSpec(
                            subjectId = generateShortId("es"),
                            subjectName = src.subjectName,
                            classScope = activeClass,
                            fullMarks = src.fullMarks,
                            passMarks = src.passMarks,
                            highestMarkOverride = src.highestMarkOverride,
                            subjectCode = src.effectiveBaseCode(activeClass)
                        )
                    }
                }
                exam.copy(subjects = nextSubjects)
            }
        }
    }

    fun restoreOrphanedSubject(group: UnlinkedExamMarksGroup) {
        if (group.subjectId.startsWith(RAW_EXAM_KEY_PREFIX)) {
            val cleanNewId = generateShortId("es")
            val chosenName = (recoverNameDrafts[group.subjectId] ?: group.suggestedName)
                .trim()
                .ifBlank { if (isBn) "পুনরুদ্ধারকৃত বিষয়" else "Recovered Subject" }
            val chosenFull = (recoverFullDrafts[group.subjectId] ?: group.suggestedFullMarks).coerceIn(1L, 1000L)
            val chosenPass = ExamResultCalculator.bangladeshPassMarks(chosenFull)
            updateCurrentExam { exam ->
                exam.copy(
                    subjects = exam.subjects + MarksheetSubjectSpec(
                        subjectId = cleanNewId,
                        subjectName = chosenName,
                        classScope = activeClass,
                        fullMarks = chosenFull,
                        passMarks = chosenPass,
                        highestMarkOverride = 0L
                    )
                )
            }
            onRegainUnlinkedMarksToSubject?.invoke(
                currentExam.examId,
                activeClass,
                group.subjectId,
                cleanNewId,
                chosenName
            ) {
                syncedNotice = if (isBn) {
                    "'$chosenName' (${group.studentCount} জন শিক্ষার্থীর নম্বর) ${strings.localizeClass(activeClass)}-এ পুনরুদ্ধার হয়েছে! সেভ করুন।"
                } else {
                    "Restored '$chosenName' (${group.studentCount} students' marks) to ${strings.localizeClass(activeClass)}! Tap Save."
                }
            }
            return
        }

        val chosenName = (recoverNameDrafts[group.subjectId] ?: group.suggestedName)
            .trim()
            .ifBlank { if (isBn) "পুনরুদ্ধারকৃত বিষয়" else "Recovered Subject" }
        val chosenFull = (recoverFullDrafts[group.subjectId] ?: group.suggestedFullMarks).coerceIn(1L, 1000L)
        val chosenPass = ExamResultCalculator.bangladeshPassMarks(chosenFull)

        updateCurrentExam { exam ->
            val existingSameId = exam.subjects.firstOrNull { it.subjectId == group.subjectId }
            val nextSubjects = if (existingSameId != null) {
                val mergedClasses = (existingSameId.coveredClasses() + activeClass).distinct()
                exam.subjects.map { spec ->
                    if (spec.subjectId == group.subjectId) {
                        spec.copy(classScope = mergedClasses.joinToString(", "))
                    } else spec
                }
            } else {
                exam.subjects + MarksheetSubjectSpec(
                    subjectId = group.subjectId,
                    subjectName = chosenName,
                    classScope = activeClass,
                    fullMarks = chosenFull,
                    passMarks = chosenPass,
                    highestMarkOverride = 0L
                )
            }
            exam.copy(subjects = nextSubjects)
        }
        syncedNotice = if (isBn) {
            "'$chosenName' (${group.studentCount} জন শিক্ষার্থীর নম্বর) ${strings.localizeClass(activeClass)}-এ পুনরুদ্ধার হয়েছে! সেভ করুন।"
        } else {
            "Restored '$chosenName' (${group.studentCount} students' marks) to ${strings.localizeClass(activeClass)}! Tap Save."
        }
    }

    fun regainOrphanedIntoExistingSubject(
        group: UnlinkedExamMarksGroup,
        targetSpec: MarksheetSubjectSpec
    ) {
        if (group.subjectId.startsWith(RAW_EXAM_KEY_PREFIX)) {
            onRegainUnlinkedMarksToSubject?.invoke(
                currentExam.examId,
                activeClass,
                group.subjectId,
                targetSpec.subjectId,
                targetSpec.subjectName
            ) {
                syncedNotice = if (isBn) {
                    "'${targetSpec.subjectName}'-এ ${group.studentCount} জন শিক্ষার্থীর সংরক্ষিত নম্বর ফেরানো হয়েছে!"
                } else {
                    "Regained saved marks for ${group.studentCount} student(s) into '${targetSpec.subjectName}'!"
                }
            }
            return
        }

        val activeTargetMarksCount = allStudents.count { stu ->
            stu.classLevel.equals(activeClass, ignoreCase = true) &&
                stu.hasAnyMarkForSpec(currentExam.examId, targetSpec)
        }
        val savedIdUsedElsewhere = currentExam.subjects.any {
            it.subjectId == group.subjectId && it.subjectId != targetSpec.subjectId
        }
        if (activeTargetMarksCount == 0 && !savedIdUsedElsewhere) {
            updateCurrentExam { exam ->
                exam.copy(
                    subjects = relinkSubjectToSavedIdInList(
                        subjectsList = exam.subjects,
                        activeClass = activeClass,
                        targetSpec = targetSpec,
                        savedSubjectId = group.subjectId
                    )
                )
            }
            syncedNotice = if (isBn) {
                "'${targetSpec.subjectName}'-এ ${group.studentCount} জন শিক্ষার্থীর সংরক্ষিত নম্বর যুক্ত হয়েছে! নিশ্চিত করতে Save চাপুন।"
            } else {
                "Linked ${group.studentCount} student(s)' saved marks into '${targetSpec.subjectName}'! Tap Save below to confirm."
            }
        } else {
            // Attach saved ID as alias immediately so marks resolve right away even before/after Firestore merge
            updateCurrentExam { exam ->
                val isolatedOrLinked = if (targetSpec.coveredClasses().size > 1) {
                    val out = mutableListOf<MarksheetSubjectSpec>()
                    exam.subjects.forEach { existing ->
                        if (existing.subjectId != targetSpec.subjectId) {
                            out += existing
                        } else {
                            existing.scopedExcluding(activeClass)?.let { out += it }
                            out += existing.copy(
                                subjectId = generateShortId("es"),
                                classScope = activeClass
                            ).withAliases(existing.allCandidateIds() + group.subjectId)
                        }
                    }
                    out
                } else {
                    exam.subjects.map { existing ->
                        if (existing.subjectId == targetSpec.subjectId) {
                            existing.withAliases(listOf(group.subjectId))
                        } else existing
                    }
                }
                exam.copy(subjects = isolatedOrLinked)
            }
            if (onRegainUnlinkedMarksToSubject != null) {
                onRegainUnlinkedMarksToSubject(
                    currentExam.examId,
                    activeClass,
                    group.subjectId,
                    targetSpec.subjectId,
                    targetSpec.subjectName
                ) {
                    syncedNotice = if (isBn) {
                        "'${targetSpec.subjectName}'-এ ${group.studentCount} জন শিক্ষার্থীর সংরক্ষিত নম্বর ফেরানো হয়েছে!"
                    } else {
                        "Regained saved marks for ${group.studentCount} student(s) into '${targetSpec.subjectName}'!"
                    }
                }
            } else {
                syncedNotice = if (isBn) {
                    "'${targetSpec.subjectName}'-এ ${group.studentCount} জন শিক্ষার্থীর নম্বর সংযুক্ত হয়েছে! Save চাপুন।"
                } else {
                    "Attached ${group.studentCount} student(s)' saved marks to '${targetSpec.subjectName}'! Tap Save."
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isBn) "পরীক্ষা ও শ্রেণিভিত্তিক বিষয় সেটআপ" else "Exam & Per-Class Subjects")
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    val otherExamsWithUnlinked = remember(allStudents, activeClass, draftConfigs, selectedExamIdx) {
                        val classStudents = allStudents.filter { it.classLevel.equals(activeClass, ignoreCase = true) }
                        if (classStudents.isEmpty()) emptyList()
                        else draftConfigs.mapIndexedNotNull { idx, exam ->
                            if (idx == selectedExamIdx) null
                            else {
                                val activeIds = exam.subjects
                                    .filter { it.appliesToClass(activeClass) }
                                    .flatMap { it.allCandidateIds() }
                                    .toSet()
                                val prefix = "${exam.examId}__"
                                val hasAny = classStudents.any { stu ->
                                    stu.examResults.keys.any { rawKey ->
                                        if (!rawKey.startsWith(prefix)) false
                                        else {
                                            val subId = rawKey.removePrefix(prefix)
                                                .removeSuffix("__cont")
                                                .removeSuffix("__sum")
                                            subId.isNotBlank() && subId !in activeIds &&
                                                stu.examMarkRaw(exam.examId, subId).isNotBlank()
                                        }
                                    }
                                }
                                if (hasAny) idx to exam.title else null
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            draftConfigs.forEachIndexed { idx, _ ->
                                SegmentedButton(
                                    selected = selectedExamIdx == idx,
                                    onClick = {
                                        selectedExamIdx = idx
                                        syncedNotice = null
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(idx, draftConfigs.size)
                                ) {
                                    Text("Exam ${idx + 1}", maxLines = 1)
                                }
                            }
                        }
                        if (otherExamsWithUnlinked.isNotEmpty()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                otherExamsWithUnlinked.forEach { (idx, title) ->
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            selectedExamIdx = idx
                                            syncedNotice = null
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Sync,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = if (isBn) {
                                                    "Exam ${idx + 1} ($title)-এ লুকানো নম্বর আছে"
                                                } else {
                                                    "Hidden marks in Exam ${idx + 1} ($title)"
                                                },
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = examTitleInput,
                        onValueChange = { nextTitle ->
                            examTitleInput = nextTitle
                            updateCurrentExam { it.copy(title = nextTitle) }
                        },
                        label = { Text(if (isBn) "পরীক্ষা ${selectedExamIdx + 1} এর নাম" else "Exam ${selectedExamIdx + 1} Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Class Isolation Selector
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isBn) "কোন শ্রেণির বিষয় সাজাবেন? (আলাদা শ্রেণি নির্বাচন করুন)" else "Select Class to Edit (Isolated Per Class)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ClassLevels.ALL.forEach { cls ->
                                val countForCls = currentExam.subjects.count { it.appliesToClass(cls) }
                                FilterChip(
                                    selected = activeClass == cls,
                                    onClick = {
                                        activeClass = cls
                                        syncedNotice = null
                                    },
                                    label = {
                                        Text(
                                            text = "${strings.localizeClass(cls)} ($countForCls)",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    modifier = Modifier.testTag("marksheet_class_scope_${cls.lowercase().replace(" ", "_")}")
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isBn) {
                                        "শুধুমাত্র ${strings.localizeClass(activeClass)} এডিট হচ্ছে — অন্য কোনো শ্রেণির (যেমন ৪র্থ শ্রেণি) বিষয় বা সংরক্ষিত নম্বর পরিবর্তন হবে না।"
                                    } else {
                                        "Editing ONLY ${strings.localizeClass(activeClass)} — other classes (e.g. Class 4) & their saved marks stay untouched."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                        if (pendingMarksheetImpacts.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            ChangeImpactNoticeBanner(
                                impacts = pendingMarksheetImpacts,
                                isBn = isBn
                            )
                        }
                    }
                }

                // Recover Unlinked / Hidden Saved Marks for Active Class
                if (unlinkedMarksGroups.isNotEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("marksheet_recover_unlinked_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isBn) {
                                        "${strings.localizeClass(activeClass)}-এর ${unlinkedMarksGroups.size}টি আগের সংরক্ষিত বিষয়ের নম্বর পাওয়া গেছে!"
                                    } else {
                                        "Found ${unlinkedMarksGroups.size} Saved Unlinked Subject(s) for ${strings.localizeClass(activeClass)}!"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = if (isBn) {
                                        "আগে সাবজেক্ট বদলানোর কারণে এগুলো লুকিয়ে ছিল। নিচের নমুনা নম্বর দেখে বিষয়ের নাম লিখে 'পুনরুদ্ধার করুন' চাপুন:"
                                    } else {
                                        "These marks are still saved on student records. Confirm the subject name below and tap Restore:"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f)
                                )

                                unlinkedMarksGroups.forEach { grp ->
                                    val draftName = recoverNameDrafts[grp.subjectId] ?: grp.suggestedName
                                    val draftFull = recoverFullDrafts[grp.subjectId] ?: grp.suggestedFullMarks
                                    val autoMatchedTargetId = classSubjects.firstOrNull {
                                        grp.suggestedName.isNotBlank() &&
                                            it.subjectName.trim().equals(grp.suggestedName.trim(), ignoreCase = true)
                                    }?.subjectId.orEmpty()
                                    val selectedTargetId = recoverTargetSubjectSelection[grp.subjectId]
                                        ?.takeIf { selId -> classSubjects.any { it.subjectId == selId } }
                                        ?: autoMatchedTargetId
                                    val selectedTargetSpec = classSubjects.firstOrNull { it.subjectId == selectedTargetId }

                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = if (isBn) {
                                                    "${grp.studentCount} জন শিক্ষার্থীর নম্বর সংরক্ষিত আছে"
                                                } else {
                                                    "${grp.studentCount} student(s) have saved marks"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = grp.samplePreview,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )

                                            if (classSubjects.isNotEmpty()) {
                                                HorizontalDivider()
                                                Text(
                                                    text = if (isBn) {
                                                        "এই শ্রেণির কোন বিষয়ে এই নম্বরগুলো ফেরাবেন?"
                                                    } else {
                                                        "Match & Regain into Existing Subject:"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Row(
                                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    classSubjects.forEachIndexed { subIdx, spec ->
                                                        FilterChip(
                                                            selected = selectedTargetId == spec.subjectId,
                                                            onClick = {
                                                                recoverTargetSubjectSelection[grp.subjectId] = spec.subjectId
                                                            },
                                                            label = {
                                                                Text(
                                                                    text = "#${subIdx + 1} ${spec.subjectName}",
                                                                    style = MaterialTheme.typography.labelSmall
                                                                )
                                                            }
                                                        )
                                                    }
                                                }
                                                if (selectedTargetSpec != null) {
                                                    Button(
                                                        onClick = {
                                                            regainOrphanedIntoExistingSubject(grp, selectedTargetSpec)
                                                        },
                                                        enabled = !isSaving,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(44.dp)
                                                            .testTag("marksheet_regain_into_${selectedTargetSpec.subjectId}")
                                                    ) {
                                                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text(
                                                            text = if (isBn) {
                                                                "'${selectedTargetSpec.subjectName}' বিষয়ে সব নম্বর ফিরিয়ে আনুন"
                                                            } else {
                                                                "Regain Marks into '${selectedTargetSpec.subjectName}'"
                                                            },
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                HorizontalDivider()
                                                Text(
                                                    text = if (isBn) {
                                                        "অথবা নতুন বিষয় সারি হিসেবে যোগ করুন:"
                                                    } else {
                                                        "Or restore as a new subject row:"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }

                                            OutlinedTextField(
                                                value = draftName,
                                                onValueChange = { recoverNameDrafts[grp.subjectId] = it },
                                                label = {
                                                    Text(if (isBn) "বিষয়ের নাম লিখুন (যেমন: বিজ্ঞান)" else "Subject Name (e.g. Science)")
                                                },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                FilterChip(
                                                    selected = draftFull == 100L,
                                                    onClick = { recoverFullDrafts[grp.subjectId] = 100L },
                                                    label = { Text("100") }
                                                )
                                                FilterChip(
                                                    selected = draftFull == 50L,
                                                    onClick = { recoverFullDrafts[grp.subjectId] = 50L },
                                                    label = { Text("50") }
                                                )
                                                Spacer(Modifier.weight(1f))
                                                OutlinedButton(
                                                    onClick = { restoreOrphanedSubject(grp) },
                                                    enabled = draftName.isNotBlank() || grp.suggestedName.isNotBlank(),
                                                    modifier = Modifier.height(44.dp)
                                                ) {
                                                    Text(if (isBn) "নতুন হিসেবে ফেরান" else "Restore Row")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Class-Scoped Quick Actions: Standard Preset & Sync This Class Across All 3 Exams
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val stdPresetNames = if (activeClass in listOf("Pre-Primary", "Class 1", "Class 2")) {
                            listOf("বাংলা", "ইংরেজি", "গণিত")
                        } else {
                            listOf("বাংলা", "ইংরেজি", "গণিত", "প্রাথমিক বিজ্ঞান", "বাংলাদেশ ও বিশ্বপরিচয়", "ধর্ম ও নৈতিক শিক্ষা")
                        }
                        FilledTonalButton(
                            onClick = {
                                val existingLower = classSubjects.map { it.subjectName.trim().lowercase() }.toSet()
                                val toAdd = stdPresetNames
                                    .filter { it.lowercase() !in existingLower }
                                    .map { name ->
                                        MarksheetSubjectSpec(
                                            subjectId = generateShortId("es"),
                                            subjectName = name,
                                            classScope = activeClass,
                                            fullMarks = 100L,
                                            passMarks = 33L,
                                            highestMarkOverride = 0L,
                                            subjectCode = SubjectCodeHelper.suggestBaseCode(name, activeClass)
                                        )
                                    }
                                if (toAdd.isNotEmpty()) {
                                    updateCurrentExam { it.copy(subjects = it.subjects + toAdd) }
                                    autoLinkTerm1SpecsToTerms2And3(toAdd)
                                    syncedNotice = if (isBn) {
                                        "${strings.localizeClass(activeClass)}-এ ${toAdd.size}টি আদর্শ বিষয় যোগ হয়েছে" +
                                            if (selectedExamIdx == 0 && autoLinkTerm1To2And3) " (২য় ও ৩য় প্রান্তিকেও অটো-যুক্ত)" else ""
                                    } else {
                                        "Added ${toAdd.size} standard subject(s) for ${strings.localizeClass(activeClass)}" +
                                            if (selectedExamIdx == 0 && autoLinkTerm1To2And3) " (auto-linked to Term 2 & 3)" else ""
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isBn) {
                                    "${strings.localizeClass(activeClass)} আদর্শ বিষয় যোগ করুন"
                                } else {
                                    "Add Standard Subjects (${strings.localizeClass(activeClass)})"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (matchingSchoolSubjects.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    val existingNames = classSubjects.map { it.subjectName.trim().lowercase() }.toSet()
                                    val imported = matchingSchoolSubjects
                                        .filter { it.name.trim().lowercase() !in existingNames }
                                        .map { s ->
                                            val firstNumericMax = s.fields.firstOrNull { it.maxMarks > 0L }?.maxMarks ?: 100L
                                            val passAuto = ExamResultCalculator.bangladeshPassMarks(firstNumericMax)
                                            MarksheetSubjectSpec(
                                                subjectId = generateShortId("es"),
                                                subjectName = s.name.trim(),
                                                classScope = activeClass,
                                                fullMarks = firstNumericMax,
                                                passMarks = passAuto,
                                                highestMarkOverride = 0L
                                            )
                                        }
                                    if (imported.isNotEmpty()) {
                                        updateCurrentExam { it.copy(subjects = it.subjects + imported) }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isBn) {
                                        "স্কুল বিষয় থেকে ${strings.localizeClass(activeClass)}-এ ইম্পোর্ট (${matchingSchoolSubjects.size})"
                                    } else {
                                        "Import ${strings.localizeClass(activeClass)} School Subjects (${matchingSchoolSubjects.size})"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (classSubjects.size > 1) {
                            FilledTonalButton(
                                onClick = {
                                    draftConfigs = syncClassOrderAcrossAllExams(
                                        exams = draftConfigs,
                                        sourceExamIdx = selectedExamIdx,
                                        activeClass = activeClass
                                    )
                                    syncedNotice = if (isBn) {
                                        "${strings.localizeClass(activeClass)}-এর একই বিষয় ক্রম ৩টি পরীক্ষায় সেট হয়েছে — অন্য শ্রেণি বা কোনো নম্বর পরিবর্তন হয়নি! সেভ করুন।"
                                    } else {
                                        "Synced ${strings.localizeClass(activeClass)} subject order across all 3 exams without altering other classes or marks! Tap Save."
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("marksheet_sync_order_all_exams")
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isBn) {
                                        "${strings.localizeClass(activeClass)}-এর এই ক্রম ৩টি পরীক্ষায় সেট করুন (নম্বর মুছবে না)"
                                    } else {
                                        "Sync ${strings.localizeClass(activeClass)} Order to All 3 Exams (Keeps Marks)"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = { showOptionalCopyOrderDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("marksheet_optional_copy_order_classes")
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isBn) {
                                        "ঐচ্ছিক: এই ক্রমটি অন্য নির্ধারিত ক্লাসেও দিন (বাধ্যতামূলক নয়)"
                                    } else {
                                        "Optional: Copy Order to Other Selected Classes..."
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (classSubjects.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    val applyCopyToAllExams: () -> Unit = {
                                        draftConfigs = draftConfigs.mapIndexed { idx, exam ->
                                            if (idx == selectedExamIdx) {
                                                exam
                                            } else {
                                                val allApplyingInTarget = exam.subjects.filter { it.appliesToClass(activeClass) }
                                                val otherClassesPreserved = exam.subjects.mapNotNull { existing ->
                                                    if (!existing.appliesToClass(activeClass)) {
                                                        existing
                                                    } else if (existing.coveredClasses().size > 1) {
                                                        existing.scopedExcluding(activeClass)
                                                    } else {
                                                        null
                                                    }
                                                }

                                                val copiedForClass = classSubjects.map { src ->
                                                    val matchById = allApplyingInTarget.firstOrNull { spec ->
                                                        (spec.subjectId == src.subjectId ||
                                                            spec.allCandidateIds().any { it in src.allCandidateIds() }) &&
                                                            (spec.coveredClasses().size == 1 ||
                                                                allStudents.any { stu ->
                                                                    stu.classLevel.equals(activeClass, ignoreCase = true) &&
                                                                        stu.hasAnyMarkForSpec(exam.examId, spec)
                                                                })
                                                    }
                                                    val matchByName = allApplyingInTarget.firstOrNull { spec ->
                                                        spec.subjectName.trim().equals(src.subjectName.trim(), ignoreCase = true) &&
                                                            (spec.coveredClasses().size == 1 ||
                                                                (allStudents.any { stu ->
                                                                    stu.classLevel.equals(activeClass, ignoreCase = true) &&
                                                                        stu.hasAnyMarkForSpec(exam.examId, spec)
                                                                } && !allStudents.any { stu ->
                                                                    !stu.classLevel.equals(activeClass, ignoreCase = true) &&
                                                                        spec.appliesToClass(stu.classLevel) &&
                                                                        stu.hasAnyMarkForSpec(exam.examId, spec)
                                                                }))
                                                    }
                                                    val chosenId = matchById?.subjectId
                                                        ?: matchByName?.subjectId
                                                        ?: generateShortId("es")
                                                    val carryAliases = (src.allCandidateIds() +
                                                        (matchById?.allCandidateIds().orEmpty()) +
                                                        (matchByName?.allCandidateIds().orEmpty()))
                                                    src.copy(
                                                        subjectId = chosenId,
                                                        classScope = activeClass
                                                    ).withAliases(carryAliases)
                                                }
                                                exam.copy(subjects = otherClassesPreserved + copiedForClass)
                                            }
                                        }
                                        syncedNotice = if (isBn) {
                                            "শুধুমাত্র ${strings.localizeClass(activeClass)}-এর বিষয় ৩টি পরীক্ষায় কপি হয়েছে"
                                        } else {
                                            "Applied ${strings.localizeClass(activeClass)} subjects to all 3 exams"
                                        }
                                    }
                                    val copyImpacts = computeCopyClassToAllExamsImpacts(
                                        exams = draftConfigs,
                                        sourceExamIdx = selectedExamIdx,
                                        activeClass = activeClass,
                                        allStudents = allStudents,
                                        isBn = isBn
                                    )
                                    requestImpactConfirm(
                                        title = if (isBn) {
                                            "সতর্কবার্তা: অন্য পরীক্ষাতেও পরিবর্তন হবে!"
                                        } else {
                                            "Warning: Other Exams Will Be Updated"
                                        },
                                        subtitle = if (isBn) {
                                            "${strings.localizeClass(activeClass)}-এর বিষয়গুলো বাকি পরীক্ষায় কপি করলে নিচের পরিবর্তনগুলো ঘটবে:"
                                        } else {
                                            "Copying ${strings.localizeClass(activeClass)} subjects across all 3 exams will make these additional changes:"
                                        },
                                        confirmLabel = if (isBn) "সব পরীক্ষায় প্রয়োগ করুন" else "Apply to All Exams",
                                        impacts = copyImpacts,
                                        onConfirmed = applyCopyToAllExams
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isBn) {
                                        "${strings.localizeClass(activeClass)} বিষয়গুলো ৩টি পরীক্ষাতেই প্রয়োগ করুন"
                                    } else {
                                        "Copy ${strings.localizeClass(activeClass)} Subjects to All 3 Exams"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (!syncedNotice.isNullOrBlank()) {
                            Text(
                                text = syncedNotice.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Add New Subject Strictly for activeClass
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isBn) {
                                    "${strings.localizeClass(activeClass)}-এ নতুন বিষয় যোগ করুন"
                                } else {
                                    "Add Subject to ${strings.localizeClass(activeClass)} Only"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.bangladeshPassRuleHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            OutlinedTextField(
                                value = newSubjectName,
                                onValueChange = { next ->
                                    newSubjectName = next
                                    if (!newCodeManuallyEdited) {
                                        newSubjectCode = if (next.isBlank()) "" else SubjectCodeHelper.suggestBaseCode(next, activeClass)
                                    }
                                },
                                label = { Text(if (isBn) "বিষয়ের নাম (যেমন: বাংলা)" else "Subject Name (e.g. Bangla)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewOnFocus()
                            )
                            val effectiveNewBase = SubjectCodeHelper.sanitizeBaseCode(newSubjectCode)
                                .ifBlank { SubjectCodeHelper.suggestBaseCode(newSubjectName.ifBlank { "b1" }, activeClass) }
                            val previewTermCode = SubjectCodeHelper.buildTermUniqueCode(
                                baseCode = effectiveNewBase,
                                examId = currentExam.examId,
                                examTitle = currentExam.title,
                                examIndex = selectedExamIdx
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newSubjectCode,
                                    onValueChange = { raw ->
                                        newCodeManuallyEdited = raw.isNotBlank()
                                        newSubjectCode = SubjectCodeHelper.sanitizeBaseCode(raw)
                                    },
                                    label = { Text(if (isBn) "ইউনিক কোড (যেমন: b1)" else "Subject Code (e.g. b1)") },
                                    placeholder = { Text(effectiveNewBase) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .bringIntoViewOnFocus()
                                        .testTag("marksheet_new_subject_code_input")
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = previewTermCode,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                            if (selectedExamIdx == 0) {
                                FilterChip(
                                    selected = autoLinkTerm1To2And3,
                                    onClick = { autoLinkTerm1To2And3 = !autoLinkTerm1To2And3 },
                                    label = {
                                        Text(
                                            text = if (isBn) {
                                                "১ম প্রান্তিকে যোগ করলে ২য় ও ৩য় প্রান্তিকেও অটো-যুক্ত হবে (${strings.localizeClass(activeClass)})"
                                            } else {
                                                "Auto-link to 2nd & 3rd Term (${strings.localizeClass(activeClass)})"
                                            },
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    modifier = Modifier.testTag("marksheet_autolink_term1_toggle")
                                )
                            }

                            // Same-name pre-saved marks detection for activeClass
                            val matchedPreSaved = remember(newSubjectName, activeClass, unlinkedMarksGroups) {
                                val cleanNew = newSubjectName.trim().lowercase()
                                if (cleanNew.length < 2) null
                                else unlinkedMarksGroups.firstOrNull { grp ->
                                    grp.suggestedName.trim().lowercase() == cleanNew ||
                                        grp.suggestedName.trim().lowercase().contains(cleanNew) ||
                                        cleanNew.contains(grp.suggestedName.trim().lowercase()).takeIf { grp.suggestedName.isNotBlank() } == true
                                } ?: unlinkedMarksGroups.firstOrNull { grp ->
                                    val grpBase = SubjectCodeHelper.extractBaseCode(grp.subjectId)
                                    grpBase.isNotBlank() && grpBase == effectiveNewBase
                                }
                            }
                            if (matchedPreSaved != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (isBn) {
                                                "${strings.localizeClass(activeClass)}-এ '${matchedPreSaved.suggestedName.ifBlank { newSubjectName }}'-এর ${matchedPreSaved.studentCount} জন শিক্ষার্থীর পূর্বের সেভ করা নম্বর পাওয়া গেছে!"
                                            } else {
                                                "Found pre-saved marks for ${matchedPreSaved.studentCount} student(s) in ${strings.localizeClass(activeClass)}!"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                        Text(
                                            text = matchedPreSaved.samplePreview,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    val full = (newFullMarks.toLongOrNull() ?: matchedPreSaved.suggestedFullMarks).coerceIn(1L, 1000L)
                                                    val pass = (newPassMarks.toLongOrNull() ?: ExamResultCalculator.bangladeshPassMarks(full)).coerceIn(0L, full)
                                                    val spec = MarksheetSubjectSpec(
                                                        subjectId = if (matchedPreSaved.subjectId.startsWith(RAW_EXAM_KEY_PREFIX)) generateShortId("es") else matchedPreSaved.subjectId,
                                                        subjectName = newSubjectName.trim(),
                                                        classScope = activeClass,
                                                        fullMarks = full,
                                                        passMarks = pass,
                                                        highestMarkOverride = (newHighestOverride.toLongOrNull() ?: 0L).coerceIn(0L, full),
                                                        subjectCode = effectiveNewBase
                                                    )
                                                    updateCurrentExam { it.copy(subjects = it.subjects + spec) }
                                                    autoLinkTerm1SpecsToTerms2And3(listOf(spec))
                                                    if (matchedPreSaved.subjectId.startsWith(RAW_EXAM_KEY_PREFIX)) {
                                                        onRegainUnlinkedMarksToSubject?.invoke(
                                                            currentExam.examId,
                                                            activeClass,
                                                            matchedPreSaved.subjectId,
                                                            spec.subjectId,
                                                            spec.subjectName
                                                        ) {}
                                                    }
                                                    newSubjectName = ""
                                                    newSubjectCode = ""
                                                    newCodeManuallyEdited = false
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(if (isBn) "আগের নম্বরসহ যোগ করুন" else "Add & Link Marks", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newFullMarks,
                                    onValueChange = { raw ->
                                        val cleaned = raw.filter { c -> c.isDigit() }
                                        newFullMarks = cleaned
                                        if (!passManuallyEdited) {
                                            cleaned.toLongOrNull()?.let { f ->
                                                newPassMarks = ExamResultCalculator.bangladeshPassMarks(f).toString()
                                            }
                                        }
                                    },
                                    label = { Text(strings.fullMarksLabel) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = newPassMarks,
                                    onValueChange = {
                                        passManuallyEdited = true
                                        newPassMarks = it.filter { c -> c.isDigit() }
                                    },
                                    label = { Text(strings.passMarksLabel) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = newHighestOverride,
                                    onValueChange = { newHighestOverride = it.filter { c -> c.isDigit() } },
                                    label = { Text(strings.highestInClass) },
                                    placeholder = { Text("Auto") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FilterChip(
                                    selected = newFullMarks == "100",
                                    onClick = {
                                        newFullMarks = "100"
                                        newPassMarks = "33"
                                        passManuallyEdited = false
                                    },
                                    label = { Text("100 (Pass 33)") }
                                )
                                FilterChip(
                                    selected = newFullMarks == "50",
                                    onClick = {
                                        newFullMarks = "50"
                                        newPassMarks = "17"
                                        passManuallyEdited = false
                                    },
                                    label = { Text("50 (Pass 17)") }
                                )
                            }
                            Button(
                                onClick = {
                                    val cleanName = newSubjectName.trim()
                                    if (cleanName.isNotEmpty()) {
                                        val full = (newFullMarks.toLongOrNull() ?: 100L).coerceIn(1L, 1000L)
                                        val pass = (newPassMarks.toLongOrNull()
                                            ?: ExamResultCalculator.bangladeshPassMarks(full)).coerceIn(0L, full)
                                        val highest = (newHighestOverride.toLongOrNull() ?: 0L).coerceIn(0L, full)
                                        val spec = MarksheetSubjectSpec(
                                            subjectId = generateShortId("es"),
                                            subjectName = cleanName,
                                            classScope = activeClass,
                                            fullMarks = full,
                                            passMarks = pass,
                                            highestMarkOverride = highest,
                                            subjectCode = effectiveNewBase
                                        )
                                        updateCurrentExam { it.copy(subjects = it.subjects + spec) }
                                        autoLinkTerm1SpecsToTerms2And3(listOf(spec))
                                        newSubjectName = ""
                                        newSubjectCode = ""
                                        newCodeManuallyEdited = false
                                        newHighestOverride = ""
                                        passManuallyEdited = false
                                    }
                                },
                                enabled = newSubjectName.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("marksheet_add_subject_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isBn) {
                                        "${strings.localizeClass(activeClass)}-এ বিষয় যোগ করুন"
                                    } else {
                                        "Add Subject to ${strings.localizeClass(activeClass)}"
                                    }
                                )
                            }
                        }
                    }
                }

                item {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.localizeClass(activeClass)} • ${currentExam.title} (${classSubjects.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (classSubjects.size > 1) {
                            Text(
                                text = if (isBn) "↑↓ দিয়ে ক্রম সাজান" else "↑↓ Reorder",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (classSubjects.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isBn) {
                                    "${strings.localizeClass(activeClass)}-এর জন্য এখনো কোনো বিষয় যোগ করা হয়নি। উপরে আদর্শ বিষয় যোগ করুন বা নতুন বিষয় লিখুন।"
                                } else {
                                    "No subjects set for ${strings.localizeClass(activeClass)} yet. Tap 'Add Standard Subjects' or add one above."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                } else {
                    itemsIndexed(classSubjects, key = { idx, spec -> "cls_${activeClass}_${idx}_${spec.subjectId}" }) { idx, spec ->
                        val isShared = spec.coveredClasses().size > 1
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "#${idx + 1}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = spec.subjectName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Code: ${spec.termUniqueCode(currentExam.examId, examTitle = currentExam.title, examIndex = selectedExamIdx)} • Full: ${spec.fullMarks} • Pass: ${ExamResultCalculator.effectivePassMarks(spec)} • Highest: ${if (spec.highestMarkOverride > 0) spec.highestMarkOverride else "Auto"}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (isShared) {
                                            Text(
                                                text = if (isBn) {
                                                    "কমন বিষয় (${spec.classScope}) • পরিবর্তন করলে শুধু ${strings.localizeClass(activeClass)} আলাদা হবে"
                                                } else {
                                                    "Shared (${spec.classScope}) • Editing affects ${strings.localizeClass(activeClass)} only"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                updateCurrentExam { exam ->
                                                    exam.copy(
                                                        subjects = moveSubjectForClassInList(
                                                            subjectsList = exam.subjects,
                                                            activeClass = activeClass,
                                                            subjectId = spec.subjectId,
                                                            direction = -1
                                                        )
                                                    )
                                                }
                                            },
                                            enabled = idx > 0,
                                            modifier = Modifier.testTag("marksheet_move_up_${spec.subjectId}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ArrowUpward,
                                                contentDescription = "Move ${spec.subjectName} up",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                updateCurrentExam { exam ->
                                                    exam.copy(
                                                        subjects = moveSubjectForClassInList(
                                                            subjectsList = exam.subjects,
                                                            activeClass = activeClass,
                                                            subjectId = spec.subjectId,
                                                            direction = +1
                                                        )
                                                    )
                                                }
                                            },
                                            enabled = idx < classSubjects.lastIndex,
                                            modifier = Modifier.testTag("marksheet_move_down_${spec.subjectId}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ArrowDownward,
                                                contentDescription = "Move ${spec.subjectName} down",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { editingSubject = spec },
                                            modifier = Modifier.testTag("marksheet_edit_subject_${spec.subjectId}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.Edit,
                                                contentDescription = "Edit subject for ${strings.localizeClass(activeClass)}",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val doRemove: () -> Unit = {
                                                    updateCurrentExam { exam ->
                                                        exam.copy(
                                                            subjects = detachOrDeleteSubjectForActiveClass(
                                                                subjectsList = exam.subjects,
                                                                targetSpec = spec
                                                            )
                                                        )
                                                    }
                                                }
                                                val clsWithMarks = allStudents.count { stu ->
                                                    stu.classLevel.equals(activeClass, ignoreCase = true) &&
                                                        stu.examMarkRaw(currentExam.examId, spec).isNotBlank()
                                                }
                                                if (clsWithMarks > 0) {
                                                    val deleteImpacts = buildList {
                                                        add(
                                                            ChangeImpactItem(
                                                                title = if (isBn) {
                                                                    "$clsWithMarks জন শিক্ষার্থীর '${spec.subjectName}' নম্বর লুকিয়ে যাবে"
                                                                } else {
                                                                    "Saved marks for $clsWithMarks student(s) will hide"
                                                                },
                                                                detail = if (isBn) {
                                                                    "${strings.localizeClass(activeClass)} (${currentExam.title})-এ এই বিষয়ে নম্বর সেভ করা আছে। বাদ দিলে মার্কশিটে দেখাবে না (পরে পুনরুদ্ধার টুল দিয়ে ফেরানো যাবে)।"
                                                                } else {
                                                                    "$clsWithMarks student(s) in ${strings.localizeClass(activeClass)} (${currentExam.title}) have saved marks that will unlink (recoverable later)."
                                                                },
                                                                severity = ImpactSeverity.HIGH
                                                            )
                                                        )
                                                        add(
                                                            ChangeImpactItem(
                                                                title = if (isBn) {
                                                                    "মোট নম্বর, GPA ও মেধাক্রম পরিবর্তন"
                                                                } else {
                                                                    "Total Marks, GPA & Merit Recalculation"
                                                                },
                                                                detail = if (isBn) {
                                                                    "${strings.localizeClass(activeClass)}-এর ফলাফল শিট ও পাস/ফেল নতুন করে হিসাব হবে।"
                                                                } else {
                                                                    "Class result sheet totals, pass/fail, GPA & merit positions for ${strings.localizeClass(activeClass)} will update."
                                                                },
                                                                severity = ImpactSeverity.WARNING
                                                            )
                                                        )
                                                    }
                                                    requestImpactConfirm(
                                                        title = if (isBn) {
                                                            "সতর্কবার্তা: '${spec.subjectName}' বাদ দিলে যা হবে"
                                                        } else {
                                                            "Warning: Removing '${spec.subjectName}' Effects"
                                                        },
                                                        subtitle = if (isBn) {
                                                            "এই বিষয়টি বাদ দিলে নিচের পরিবর্তনগুলো ঘটবে:"
                                                        } else {
                                                            "Removing this subject will cause the following changes:"
                                                        },
                                                        confirmLabel = if (isBn) "বিষয় বাদ দিন" else "Remove Subject",
                                                        impacts = deleteImpacts,
                                                        onConfirmed = doRemove
                                                    )
                                                } else {
                                                    doRemove()
                                                }
                                            },
                                            modifier = Modifier.testTag("marksheet_delete_subject_${spec.subjectId}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "Remove subject from ${strings.localizeClass(activeClass)}",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    requestImpactConfirm(
                        title = if (isBn) {
                            "সতর্কবার্তা: এই সেভের ফলে যা যা পরিবর্তন হবে"
                        } else {
                            "Warning: Additional Changes on Save"
                        },
                        subtitle = if (isBn) {
                            "সেভ করলে অন্যান্য শ্রেণি/পরীক্ষা/নম্বরে নিচের পরিবর্তনগুলো ঘটবে:"
                        } else {
                            "Saving this setup will also cause the following changes:"
                        },
                        confirmLabel = if (isBn) "নিশ্চিত ও সেভ করুন" else "Confirm & Save",
                        impacts = pendingMarksheetImpacts,
                        onConfirmed = { onSave(draftConfigs) }
                    )
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("marksheet_save_setup_button")
            ) {
                Text(if (isAdmin) strings.saveButton else "Submit Setup")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelButton)
            }
        }
    )

    if (showOptionalCopyOrderDialog) {
        val otherClasses = remember(activeClass) {
            ClassLevels.ALL.filterNot { it.equals(activeClass, ignoreCase = true) }
        }
        val selectedExtraOrderClasses = remember { mutableStateMapOf<String, Boolean>() }
        AlertDialog(
            onDismissRequest = { showOptionalCopyOrderDialog = false },
            title = {
                Text(
                    if (isBn) "ঐচ্ছিক: কোন ক্লাসে এই ক্রমটি দেবেন?"
                    else "Optional: Apply Order to Other Classes"
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBn) {
                            "এটি বাধ্যতামূলক নয়। শুধু যে ক্লাসগুলো বেছে নেবেন সেগুলোর ক্রম ${strings.localizeClass(activeClass)}-এর মতো হবে; বাকি ক্লাস ও সব শিক্ষার্থীর নম্বর সম্পূর্ণ অক্ষত থাকবে।"
                        } else {
                            "Not mandatory. Only checked classes will match ${strings.localizeClass(activeClass)}'s order — unchecked classes & all saved marks stay untouched."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        otherClasses.forEach { cls ->
                            val isChecked = selectedExtraOrderClasses[cls] == true
                            FilterChip(
                                selected = isChecked,
                                onClick = { selectedExtraOrderClasses[cls] = !isChecked },
                                label = { Text(strings.localizeClass(cls), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosen = otherClasses.filter { selectedExtraOrderClasses[it] == true }.toSet()
                        if (chosen.isNotEmpty()) {
                            updateCurrentExam { exam ->
                                applyClassOrderToSelectedClasses(
                                    exam = exam,
                                    sourceClass = activeClass,
                                    targetClasses = chosen
                                )
                            }
                            syncedNotice = if (isBn) {
                                "${chosen.joinToString(", ") { strings.localizeClass(it) }}-এ ক্রম আপডেট হয়েছে (কোনো নম্বর বদলায়নি)।"
                            } else {
                                "Updated order for ${chosen.joinToString(", ")} (all saved marks preserved)."
                            }
                        }
                        showOptionalCopyOrderDialog = false
                    },
                    enabled = otherClasses.any { selectedExtraOrderClasses[it] == true }
                ) {
                    Text(if (isBn) "নির্বাচিত ক্লাসে প্রয়োগ করুন" else "Apply to Selected")
                }
            },
            dismissButton = {
                TextButton(onClick = { showOptionalCopyOrderDialog = false }) {
                    Text(strings.cancelButton)
                }
            }
        )
    }

    val toEdit = editingSubject
    if (toEdit != null) {
        var eName by remember(toEdit.subjectId, activeClass) { mutableStateOf(toEdit.subjectName) }
        var eCode by remember(toEdit.subjectId, activeClass) { mutableStateOf(toEdit.effectiveBaseCode(activeClass)) }
        var eFull by remember(toEdit.subjectId, activeClass) { mutableStateOf(toEdit.fullMarks.toString()) }
        var ePass by remember(toEdit.subjectId, activeClass) {
            mutableStateOf(ExamResultCalculator.effectivePassMarks(toEdit).toString())
        }
        var editPassManual by remember(toEdit.subjectId, activeClass) { mutableStateOf(false) }
        var eHigh by remember(toEdit.subjectId, activeClass) {
            mutableStateOf(if (toEdit.highestMarkOverride > 0) toEdit.highestMarkOverride.toString() else "")
        }
        var showOptionalExtraClasses by remember(toEdit.subjectId, activeClass) { mutableStateOf(false) }
        val optionalExtraClasses = remember(toEdit.subjectId, activeClass) { mutableStateMapOf<String, Boolean>() }

        val savedStudentsCount = remember(toEdit.subjectId, activeClass, currentExam.examId, allStudents) {
            allStudents.count { stu ->
                stu.classLevel.equals(activeClass, ignoreCase = true) &&
                    stu.examMarkRaw(currentExam.examId, toEdit).isNotBlank()
            }
        }
        val parsedFull = (eFull.toLongOrNull() ?: toEdit.fullMarks).coerceIn(1L, 1000L)
        val parsedPass = (ePass.toLongOrNull() ?: ExamResultCalculator.effectivePassMarks(toEdit)).coerceIn(0L, parsedFull)
        val parsedHigh = (eHigh.toLongOrNull() ?: 0L).coerceIn(0L, parsedFull)
        val editImpacts = remember(savedStudentsCount, parsedFull, parsedPass, parsedHigh, eName, toEdit, isBn) {
            if (savedStudentsCount <= 0) emptyList()
            else {
                val list = mutableListOf<ChangeImpactItem>()
                if (parsedFull != toEdit.fullMarks || parsedPass != ExamResultCalculator.effectivePassMarks(toEdit) || parsedHigh != toEdit.highestMarkOverride) {
                    list += ChangeImpactItem(
                        title = if (isBn) {
                            "$savedStudentsCount জন শিক্ষার্থীর ফলাফল পুনর্গণনা হবে"
                        } else {
                            "Results recalculate for $savedStudentsCount student(s)"
                        },
                        detail = if (isBn) {
                            "পূর্ণমান/পাস মার্ক/সর্বোচ্চ নম্বর বদলালে আগে সেভ করা নম্বরের গ্রেড, পাস/ফেল ও GPA আপডেট হবে।"
                        } else {
                            "Changing Full/Pass/Highest marks recalculates grades, pass/fail & GPA for existing marks."
                        },
                        severity = ImpactSeverity.HIGH
                    )
                }
                if (eName.trim().isNotBlank() && eName.trim() != toEdit.subjectName) {
                    list += ChangeImpactItem(
                        title = if (isBn) "৩-সাময়িকী সমন্বিত রেজাল্ট" else "Combined 3-Term Matching",
                        detail = if (isBn) {
                            "নাম '${toEdit.subjectName}' → '${eName.trim()}' করলে সব পরীক্ষায় একই নাম থাকলে গড় হিসাব ঠিক থাকবে। পূর্বের কোনো নম্বর হারাবে না।"
                        } else {
                            "Renaming '${toEdit.subjectName}' → '${eName.trim()}' updates headers only for selected class(es); saved marks stay safe."
                        },
                        severity = ImpactSeverity.WARNING
                    )
                }
                list
            }
        }

        AlertDialog(
            onDismissRequest = { editingSubject = null },
            title = { Text("Edit ${toEdit.subjectName} (${strings.localizeClass(activeClass)})") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (isBn) {
                                "ডিফল্টভাবে শুধুমাত্র ${strings.localizeClass(activeClass)} পরিবর্তন হবে — অন্য শ্রেণির (যেমন ৪র্থ শ্রেণি) নাম, ক্রম বা সংরক্ষিত নম্বর পরিবর্তন হবে না।"
                            } else {
                                "Changes apply ONLY to ${strings.localizeClass(activeClass)} by default — other classes & saved marks stay completely untouched."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    if (editImpacts.isNotEmpty()) {
                        ChangeImpactNoticeBanner(impacts = editImpacts, isBn = isBn)
                    }
                    OutlinedTextField(
                        value = eName,
                        onValueChange = { eName = it },
                        label = { Text("Subject Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = eCode,
                        onValueChange = { eCode = SubjectCodeHelper.sanitizeBaseCode(it) },
                        label = {
                            val built = SubjectCodeHelper.buildTermUniqueCode(
                                baseCode = eCode.ifBlank { "b1" },
                                examId = currentExam.examId,
                                examTitle = currentExam.title,
                                examIndex = selectedExamIdx
                            )
                            Text(if (isBn) "ইউনিক কোড (যেমন: b1 -> $built)" else "Subject Code ($built)")
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = eFull,
                        onValueChange = { raw ->
                            val clean = raw.filter { c -> c.isDigit() }
                            eFull = clean
                            if (!editPassManual) {
                                clean.toLongOrNull()?.let { f ->
                                    ePass = ExamResultCalculator.bangladeshPassMarks(f).toString()
                                }
                            }
                        },
                        label = { Text(strings.fullMarksLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = ePass,
                        onValueChange = {
                            editPassManual = true
                            ePass = it.filter { c -> c.isDigit() }
                        },
                        label = { Text(strings.passMarksLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = eHigh,
                        onValueChange = { eHigh = it.filter { c -> c.isDigit() } },
                        label = { Text("Highest Mark Override (blank = Auto)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    FilterChip(
                        selected = showOptionalExtraClasses,
                        onClick = { showOptionalExtraClasses = !showOptionalExtraClasses },
                        label = {
                            Text(
                                text = if (isBn) {
                                    "ঐচ্ছিক: অন্য ক্লাসেও প্রয়োগ করবেন? (বাধ্যতামূলক নয়)"
                                } else {
                                    "Optional: Also apply to other classes (Not mandatory)"
                                },
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                    if (showOptionalExtraClasses) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ClassLevels.ALL.filterNot { it.equals(activeClass, ignoreCase = true) }.forEach { cls ->
                                val picked = optionalExtraClasses[cls] == true
                                FilterChip(
                                    selected = picked,
                                    onClick = { optionalExtraClasses[cls] = !picked },
                                    label = { Text(strings.localizeClass(cls), style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val full = (eFull.toLongOrNull() ?: 100L).coerceIn(1L, 1000L)
                        val pass = (ePass.toLongOrNull()
                            ?: ExamResultCalculator.bangladeshPassMarks(full)).coerceIn(0L, full)
                        val high = (eHigh.toLongOrNull() ?: 0L).coerceIn(0L, full)
                        val nextName = eName.trim().ifBlank { toEdit.subjectName }
                        val chosenExtras = if (showOptionalExtraClasses) {
                            optionalExtraClasses.filterValues { it }.keys
                        } else emptySet()
                        updateCurrentExam { exam ->
                            exam.copy(
                                subjects = updateSubjectForActiveAndSelectedClasses(
                                    subjectsList = exam.subjects,
                                    sourceSpec = toEdit,
                                    extraClasses = chosenExtras,
                                    newName = nextName,
                                    newFull = full,
                                    newPass = pass,
                                    newHighest = high,
                                    newSubjectCode = eCode.ifBlank { toEdit.effectiveBaseCode(activeClass) }
                                )
                            )
                        }
                        editingSubject = null
                    }
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSubject = null }) {
                    Text(strings.cancelButton)
                }
            }
        )
    }

    val activeImpactAction = pendingImpactAction
    if (activeImpactAction != null && pendingImpactList.isNotEmpty()) {
        ChangeImpactConfirmDialog(
            title = pendingImpactTitle,
            subtitle = pendingImpactSubtitle,
            impacts = pendingImpactList,
            confirmLabel = pendingImpactConfirmLabel,
            cancelLabel = strings.cancelButton,
            onConfirm = {
                val action = activeImpactAction
                pendingImpactAction = null
                pendingImpactList = emptyList()
                action()
            },
            onDismiss = {
                pendingImpactAction = null
                pendingImpactList = emptyList()
            }
        )
    }
}
