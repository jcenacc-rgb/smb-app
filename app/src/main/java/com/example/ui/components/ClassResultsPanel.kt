package com.example.ui.components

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamPassOutcome
import com.example.data.model.ExamResultCalculator
import com.example.data.model.ExamTermConfig
import com.example.data.model.StudentExamResultSummary
import com.example.data.model.StudentRecord
import com.example.data.model.TeacherProfile
import androidx.compose.runtime.produceState
import com.example.export.ReportExporter
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.LocalPhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

@Composable
fun ClassResultsPanel(
    selectedClass: String,
    allStudents: List<StudentRecord>,
    examConfigs: List<ExamTermConfig>,
    teacherProfile: TeacherProfile?,
    selectedYear: Int,
    onSelectStudent: (StudentRecord) -> Unit,
    onOpenExamSetup: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    headerContent: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BN
    val scope = rememberCoroutineScope()
    var isGeneratingBulkPdf by remember { mutableStateOf(false) }
    val normalizedExams = remember(examConfigs) { ExamDefaults.ensureThreeExams(examConfigs) }
    var selectedExamIdx by remember { mutableIntStateOf(2) } // Default to Final Exam
    val activeExam = normalizedExams[selectedExamIdx.coerceIn(0, 2)]

    val fallbackSheet = remember(activeExam, selectedClass) {
        ExamResultCalculator.computeClassResultSheet(
            exam = activeExam,
            classLevel = selectedClass,
            allStudentsInYear = emptyList(),
            allExamConfigs = normalizedExams
        )
    }
    val sheet by produceState(
        fallbackSheet,
        activeExam,
        selectedClass,
        allStudents,
        normalizedExams
    ) {
        value = withContext(Dispatchers.Default) {
            ExamResultCalculator.computeClassResultSheet(
                exam = activeExam,
                classLevel = selectedClass,
                allStudentsInYear = allStudents,
                allExamConfigs = normalizedExams
            )
        }
    }

    val sortedSummaries = remember(sheet) {
        if (sheet.isFinalExam) {
            sheet.studentSummaries.sortedWith(
                compareBy<StudentExamResultSummary> { it.meritPosition ?: Int.MAX_VALUE }
                    .thenBy { it.outcome.ordinal }
                    .thenBy { it.student.rollSortKey() }
            )
        } else {
            sheet.studentSummaries
        }
    }

    val unlinkedScan by produceState<Pair<Int, Int?>>(
        0 to null,
        normalizedExams,
        selectedClass,
        allStudents
    ) {
        value = withContext(Dispatchers.Default) {
            countUnlinkedSubjectIdsAcrossAllExamsInClass(
                exams = normalizedExams,
                classLevel = selectedClass,
                allStudents = allStudents
            )
        }
    }
    val (unlinkedSubjectsCount, firstUnlinkedExamIdx) = unlinkedScan

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (headerContent != null) {
            item(key = "results_host_controls") {
                headerContent()
            }
        }
        // Exam Selector Row
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                normalizedExams.forEachIndexed { idx, ex ->
                    FilterChip(
                        selected = selectedExamIdx == idx,
                        onClick = { selectedExamIdx = idx },
                        label = { Text(strings.localizeExamTitle(ex)) },
                        modifier = Modifier.testTag("class_results_exam_$idx")
                    )
                }
            }
        }

        // Class KPI Summary Card + Merit Rule Note
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                ),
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${strings.localizeClass(selectedClass)} • ${strings.localizeExamTitle(activeExam)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (sheet.isFinalExam) strings.finalMeritNote else strings.termNoMeritNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = if (sheet.isFinalExam) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ResultStatChip(strings.appearedLabel, sheet.appearedCount.toString(), Modifier.weight(1f))
                        ResultStatChip(strings.passedLabel, sheet.passedCount.toString(), Modifier.weight(1f))
                        ResultStatChip(strings.failedLabel, sheet.failedCount.toString(), Modifier.weight(1f))
                        ResultStatChip(strings.passRateLabel, "${sheet.passPercentage}%", Modifier.weight(1f))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val bytes = ReportExporter.buildClassExamResultPdfBytes(
                                    sheet = sheet,
                                    teacherProfile = teacherProfile,
                                    year = selectedYear,
                                    strings = strings
                                )
                                val safeCls = selectedClass.lowercase().replace(" ", "_")
                                ReportExporter.shareFile(
                                    context = context,
                                    fileName = "result_${safeCls}_${activeExam.examId}_$selectedYear.pdf",
                                    mimeType = "application/pdf",
                                    bytes = bytes,
                                    chooserTitle = strings.shareClassResultPdf
                                )
                            },
                            enabled = sheet.studentSummaries.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("class_result_pdf_button")
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.shareClassResultPdf, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                val bytes = ReportExporter.buildClassExamResultCsvBytes(sheet)
                                val safeCls = selectedClass.lowercase().replace(" ", "_")
                                ReportExporter.shareFile(
                                    context = context,
                                    fileName = "result_${safeCls}_${activeExam.examId}_$selectedYear.csv",
                                    mimeType = "text/csv",
                                    bytes = bytes,
                                    chooserTitle = strings.exportClassResultCsv
                                )
                            },
                            enabled = sheet.studentSummaries.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("class_result_csv_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.exportClassResultCsv, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    // Batch Individual Marksheets (1 A4 page per student, includes Attendance + 3 signatures)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                if (isGeneratingBulkPdf) return@Button
                                isGeneratingBulkPdf = true
                                scope.launch {
                                    try {
                                        val orderedStudents = sortedSummaries.map { it.student }
                                        val bytes = withContext(Dispatchers.IO) {
                                            val schoolKey = teacherProfile?.schoolRoomId.orEmpty()
                                            val photoByStudentId = if (schoolKey.isNotBlank()) {
                                                val sem = Semaphore(4)
                                                coroutineScope {
                                                    orderedStudents.map { st ->
                                                        async {
                                                            sem.withPermit {
                                                                val hdBytes = LocalPhotoStore.ensureStudentPhotoBytesAsync(context, schoolKey, st)
                                                                    ?: LocalPhotoStore.findExistingStudentPhotoBytes(context, schoolKey, st)
                                                                st.id to hdBytes
                                                            }
                                                        }
                                                    }.awaitAll().toMap()
                                                }
                                            } else emptyMap()
                                            ReportExporter.buildBulkStudentsExamResultPdfBytes(
                                                targetStudents = orderedStudents,
                                                allStudentsInYear = allStudents,
                                                exam = activeExam,
                                                examConfigs = normalizedExams,
                                                teacherProfile = teacherProfile,
                                                strings = strings,
                                                photoBytesProvider = { st -> photoByStudentId[st.id] },
                                                forceFullThreeTermView = com.example.data.model.ExamResultCalculator.isFinalExam(activeExam)
                                            )
                                        }
                                        val safeCls = selectedClass.lowercase().replace(" ", "_")
                                        ReportExporter.shareFile(
                                            context = context,
                                            fileName = "marksheets_${safeCls}_${activeExam.examId}_$selectedYear.pdf",
                                            mimeType = "application/pdf",
                                            bytes = bytes,
                                            chooserTitle = if (isBn) "সবার আলাদা মার্কশিট একসাথে" else "Batch Individual Marksheets"
                                        )
                                    } finally {
                                        isGeneratingBulkPdf = false
                                    }
                                }
                            },
                            enabled = sheet.studentSummaries.isNotEmpty() && !isGeneratingBulkPdf,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("class_batch_individual_marksheets_pdf_button")
                        ) {
                            if (isGeneratingBulkPdf) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isBn) {
                                    "সবার আলাদা মার্কশিট একসাথে (${sheet.studentSummaries.size})"
                                } else {
                                    "Batch Individual Marksheets (${sheet.studentSummaries.size})"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalIconButton(
                            onClick = {
                                if (isGeneratingBulkPdf) return@FilledTonalIconButton
                                isGeneratingBulkPdf = true
                                scope.launch {
                                    try {
                                        val orderedStudents = sortedSummaries.map { it.student }
                                        val bytes = withContext(Dispatchers.IO) {
                                            val schoolKey = teacherProfile?.schoolRoomId.orEmpty()
                                            val photoByStudentId = if (schoolKey.isNotBlank()) {
                                                val sem = Semaphore(4)
                                                coroutineScope {
                                                    orderedStudents.map { st ->
                                                        async {
                                                            sem.withPermit {
                                                                val hdBytes = LocalPhotoStore.ensureStudentPhotoBytesAsync(context, schoolKey, st)
                                                                    ?: LocalPhotoStore.findExistingStudentPhotoBytes(context, schoolKey, st)
                                                                st.id to hdBytes
                                                            }
                                                        }
                                                    }.awaitAll().toMap()
                                                }
                                            } else emptyMap()
                                            ReportExporter.buildBulkStudentsExamResultPdfBytes(
                                                targetStudents = orderedStudents,
                                                allStudentsInYear = allStudents,
                                                exam = activeExam,
                                                examConfigs = normalizedExams,
                                                teacherProfile = teacherProfile,
                                                strings = strings,
                                                photoBytesProvider = { st -> photoByStudentId[st.id] },
                                                forceFullThreeTermView = com.example.data.model.ExamResultCalculator.isFinalExam(activeExam)
                                            )
                                        }
                                        val safeCls = selectedClass.lowercase().replace(" ", "_")
                                        ReportExporter.printPdfBytes(
                                            context = context,
                                            jobName = "Marksheets - $selectedClass ($selectedYear)",
                                            pdfBytes = bytes,
                                            fallbackShareFileName = "marksheets_${safeCls}_${activeExam.examId}_$selectedYear.pdf",
                                            pageCount = orderedStudents.size
                                        )
                                    } finally {
                                        isGeneratingBulkPdf = false
                                    }
                                }
                            },
                            enabled = sheet.studentSummaries.isNotEmpty() && !isGeneratingBulkPdf,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("class_batch_individual_marksheets_print_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Print,
                                contentDescription = if (isBn) "সবার মার্কশিট প্রিন্ট করুন" else "Print Batch Individual Marksheets"
                            )
                        }
                    }
                }
            }
        }

        if (unlinkedSubjectsCount > 0) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("class_results_unlinked_marks_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Found $unlinkedSubjectsCount saved subject(s)' marks unlinked for ${strings.localizeClass(selectedClass)}!",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = "All students' marks are still safe in the database. Tap below to match and regain them back into their subjects.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f)
                        )
                        FilledTonalButton(
                            onClick = {
                                if (firstUnlinkedExamIdx != null) {
                                    selectedExamIdx = firstUnlinkedExamIdx
                                }
                                onOpenExamSetup()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("class_results_regain_marks_button")
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Regain Saved Marks")
                        }
                    }
                }
            }
        }

        if (sheet.applicableSpecs.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No Marksheet Subjects configured for ${strings.localizeClass(selectedClass)} in ${strings.localizeExamTitle(activeExam)}.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        FilledTonalButton(
                            onClick = onOpenExamSetup,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.subjectsAndExamsBtn)
                        }
                    }
                }
            }
        }

        itemsIndexed(sortedSummaries, key = { idx, s -> "res_${idx}_${s.student.id}" }) { _, summary ->
            val stu = summary.student
            val outcomeColor = when (summary.outcome) {
                ExamPassOutcome.PASS -> MaterialTheme.colorScheme.primary
                ExamPassOutcome.FAIL -> MaterialTheme.colorScheme.error
                ExamPassOutcome.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val outcomeContainer = when (summary.outcome) {
                ExamPassOutcome.PASS -> MaterialTheme.colorScheme.primaryContainer
                ExamPassOutcome.FAIL -> MaterialTheme.colorScheme.errorContainer
                ExamPassOutcome.PENDING -> MaterialTheme.colorScheme.surfaceContainerHigh
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelectStudent(stu) }
                    .testTag("class_result_row_${stu.id}")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = stu.rollNumber.ifBlank { "—" },
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stu.primaryName(),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val hasVisibleOutcome = summary.scoredCount > 0 || summary.outcome == ExamPassOutcome.FAIL
                            val displayFullMarks = if (summary.scoredFullMarks > 0L) summary.scoredFullMarks else summary.configuredFullMarks
                            Text(
                                text = if (hasVisibleOutcome) {
                                    "${strings.resultSheetTotalRow}: ${ExamResultCalculator.formatMark(summary.totalObtained)}/$displayFullMarks (${summary.percentage}%) • ${strings.resultSheetGpaLabel} ${ExamResultCalculator.formatGpa(summary.gpa)}"
                                } else {
                                    strings.resultPending
                                },
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                color = outcomeContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                val badgeText = buildString {
                                    append(strings.localizeOutcome(summary.outcome.name))
                                    if (summary.isFinalExam && summary.totalFailedAllExamsCount > 0) {
                                        append(" (${summary.totalFailedAllExamsCount}F)")
                                    } else if (!summary.isFinalExam && summary.failedSubjectsCount > 0) {
                                        append(" (${summary.failedSubjectsCount}F)")
                                    }
                                }
                                Text(
                                    text = badgeText,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = outcomeColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            if (summary.absentCount > 0) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${summary.absentCount} ${strings.absentLabel}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (summary.isFinalExam && summary.meritPosition != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "Rank ${ExamResultCalculator.ordinal(summary.meritPosition)}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (summary.subjectEvaluations.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            summary.subjectEvaluations.forEach { ev ->
                                val chipIsFail = ev.isAbsPlusFail || ev.isAbsent || ev.isMissingInHeldExam || (ev.hasScore && !ev.isPassed)
                                val chipBg = when {
                                    chipIsFail -> MaterialTheme.colorScheme.errorContainer
                                    !ev.hasScore -> MaterialTheme.colorScheme.surface
                                    else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                }
                                val chipFg = when {
                                    chipIsFail -> MaterialTheme.colorScheme.onErrorContainer
                                    !ev.hasScore -> MaterialTheme.colorScheme.onSurfaceVariant
                                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                                }
                                Surface(
                                    color = chipBg,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    val markStr = when {
                                        ev.isAbsPlusFail || ev.isAbsent -> "ABS+ F"
                                        ev.isMissingInHeldExam -> "F"
                                        ev.obtained != null -> "${ExamResultCalculator.formatMark(ev.obtained)}/${ev.spec.fullMarks}"
                                        else -> "—"
                                    }
                                    Text(
                                        text = "${ev.spec.subjectName}: $markStr",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = chipFg,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
