package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BatchDraftCodec
import com.example.data.model.ClassLevels
import com.example.data.model.CustomFieldTypes
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamResultCalculator
import com.example.data.model.ExamTermConfig
import com.example.data.model.MarkValidation
import com.example.data.model.MarksheetSubjectSpec
import com.example.data.model.SectorOptions
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.data.model.TeacherProfile
import com.example.export.ExcelBackupManager
import com.example.ui.components.ClassResultsPanel
import com.example.ui.components.EmptyRegisterState
import com.example.ui.components.MarksheetCustomizerDialog
import com.example.ui.components.bringIntoViewOnFocus
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.UiState

enum class BatchMode {
    ATTENDANCE,
    YEARLY,
    SUBJECT_FIELDS,
    EXAM_MARKS,
    CLASS_RESULTS;

    fun localizedLabel(strings: AppStrings): String = when (this) {
        ATTENDANCE -> strings.batchAttendance
        YEARLY -> strings.batchYearly
        SUBJECT_FIELDS -> strings.batchSubjectFields
        EXAM_MARKS -> strings.batchExamMarks
        CLASS_RESULTS -> strings.batchClassResults
    }
}

@Composable
fun BatchEntryScreen(
    studentsState: UiState<List<StudentRecord>>,
    subjects: List<SubjectDefinition>,
    examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams(),
    teacherProfile: TeacherProfile? = null,
    selectedYear: Int,
    isAdmin: Boolean = true,
    canEditProfiles: Boolean = isAdmin,
    canEditMarks: Boolean = isAdmin,
    isExamMarksModuleEnabled: Boolean = true,
    isSaving: Boolean,
    isMarksArchiveLocked: Boolean = false,
    archiveLockMessage: String = "",
    initialClass: String? = null,
    initialSubjectId: String? = null,
    initialBatchMode: BatchMode? = null,
    initialBatchDraftJson: String = "",
    onSaveBatchDraft: (scopeKey: String, entries: Map<String, String>) -> Unit = { _, _ -> },
    onClearBatchDraft: () -> Unit = {},
    onBatchInputActivity: () -> Unit = {},
    onSaveBatch: (
        updatesByStudentId: Map<String, Map<String, Any>>,
        customSummary: String?,
        customDetails: String?,
        onSuccess: () -> Unit
    ) -> Unit,
    onSaveExamConfigs: (List<ExamTermConfig>, onSuccess: () -> Unit) -> Unit = { _, done -> done() },
    onRegainUnlinkedMarksToSubject: ((examId: String, classLevel: String, sourceSubjectId: String, targetSubjectId: String, targetSubjectName: String, onSuccess: () -> Unit) -> Unit)? = null,
    onOpenStudentProfile: (StudentRecord) -> Unit = {},
    onAddStudent: () -> Unit,
    onOpenFieldManager: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current

    val scope = rememberCoroutineScope()
    val batchListState = rememberLazyListState()
    val resultsListState = rememberLazyListState()

    var selectedClass by rememberSaveable(initialClass) {
        mutableStateOf(initialClass?.takeIf { it in ClassLevels.ALL } ?: ClassLevels.ALL[1])
    }
    var selectedMode by rememberSaveable(initialSubjectId, initialBatchMode) {
        mutableStateOf(
            when {
                initialBatchMode != null -> initialBatchMode
                !initialSubjectId.isNullOrBlank() -> BatchMode.SUBJECT_FIELDS
                else -> BatchMode.ATTENDANCE
            }
        )
    }
    val draftEdits = remember { mutableStateMapOf<String, StudentRecord>() }
    val isBatchExamMarksLocked = selectedMode == BatchMode.EXAM_MARKS && (isMarksArchiveLocked || !isExamMarksModuleEnabled)
    val isMarksWriteAllowed = canEditMarks && isExamMarksModuleEnabled && !isMarksArchiveLocked
    val canEditCurrentMode = when (selectedMode) {
        BatchMode.EXAM_MARKS -> isMarksWriteAllowed
        BatchMode.CLASS_RESULTS -> false
        BatchMode.ATTENDANCE, BatchMode.SUBJECT_FIELDS, BatchMode.YEARLY -> canEditProfiles
    }

    val allStudents = (studentsState as? UiState.Success)?.data ?: emptyList()
    val classStudents = remember(allStudents, selectedClass) {
        allStudents.filter { it.classLevel == selectedClass }
            .sortedWith(compareBy<StudentRecord> { it.rollSortKey() }.thenBy { it.rollNumber })
    }

    val matchingSubjects = remember(subjects, selectedClass) {
        subjects.filter { it.appliesToClass(selectedClass) }
    }
    var selectedSubjectId by rememberSaveable(initialSubjectId) {
        mutableStateOf(initialSubjectId.orEmpty())
    }
    val activeSubject = matchingSubjects.firstOrNull { it.id == selectedSubjectId }
        ?: matchingSubjects.firstOrNull()

    // Class-wise Single-Subject Exam Marks state
    val normalizedExams = remember(examConfigs) { ExamDefaults.ensureThreeExams(examConfigs) }
    var selectedExamIdx by rememberSaveable { mutableIntStateOf(2) } // Default Final Exam
    val activeExam = normalizedExams[selectedExamIdx.coerceIn(0, 2)]
    val applicableExamSubjects = remember(activeExam, selectedClass) {
        activeExam.subjects.filter { it.appliesToClass(selectedClass) }
    }
    var selectedExamSubjectId by rememberSaveable { mutableStateOf("") }
    val activeExamSpec = applicableExamSubjects.firstOrNull { it.subjectId == selectedExamSubjectId }
        ?: applicableExamSubjects.firstOrNull()
    var showExamCustomizeDialog by rememberSaveable { mutableStateOf(false) }

    val subjectMarksImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val spec = activeExamSpec
        if (uri != null && spec != null) {
            try {
                val imported = ExcelBackupManager.parseSubjectTermPartsFromUri(
                    context = context,
                    uri = uri,
                    classStudents = classStudents,
                    subjectName = spec.subjectName
                )
                if (imported.isEmpty()) {
                    Toast.makeText(
                        context,
                        "No matching student roll/name rows found for ${spec.subjectName}.",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    imported.forEach { (stuId, rowImport) ->
                        val base = draftEdits[stuId] ?: classStudents.firstOrNull { it.id == stuId }
                        if (base != null) {
                            draftEdits[stuId] = if (rowImport.continuous != null || rowImport.summative != null) {
                                base.withExamTermParts(
                                    examId = activeExam.examId,
                                    subjectId = spec.subjectId,
                                    contRaw = rowImport.continuous ?: base.examContinuousRaw(activeExam.examId, spec),
                                    sumRaw = rowImport.summative ?: base.examSummativeRaw(activeExam.examId, spec)
                                )
                            } else {
                                base.withExamMark(activeExam.examId, spec.subjectId, rowImport.totalOnly.orEmpty())
                            }
                        }
                    }
                    Toast.makeText(
                        context,
                        "Loaded ${imported.size} ${spec.subjectName} mark(s) — tap Save to commit.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    e.localizedMessage ?: "Failed to read marks file.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    LaunchedEffect(selectedYear) {
        draftEdits.clear()
    }
    LaunchedEffect(canEditCurrentMode, selectedMode) {
        if (!canEditCurrentMode) {
            draftEdits.clear()
        }
    }

    val batchScopeKey = remember(
        selectedYear,
        selectedClass,
        selectedMode,
        activeSubject?.id,
        activeExam.examId,
        activeExamSpec?.subjectId
    ) {
        when (selectedMode) {
            BatchMode.EXAM_MARKS -> "${selectedYear}|${selectedClass}|EXAM_MARKS|${activeExam.examId}|${activeExamSpec?.subjectId.orEmpty()}"
            BatchMode.SUBJECT_FIELDS -> "${selectedYear}|${selectedClass}|SUBJECT_FIELDS|${activeSubject?.id.orEmpty()}"
            else -> "${selectedYear}|${selectedClass}|${selectedMode.name}"
        }
    }
    var restoredDraftForScope by remember { mutableStateOf("") }
    var hasUserEditedBatchDraft by remember { mutableStateOf(false) }

    LaunchedEffect(initialBatchDraftJson, batchScopeKey, classStudents, canEditCurrentMode, isBatchExamMarksLocked) {
        if (!canEditCurrentMode || isBatchExamMarksLocked || classStudents.isEmpty() || initialBatchDraftJson.isBlank()) return@LaunchedEffect
        if (restoredDraftForScope == batchScopeKey || draftEdits.isNotEmpty()) return@LaunchedEffect
        val decoded = BatchDraftCodec.decodeDraftMap(initialBatchDraftJson) ?: return@LaunchedEffect
        if (decoded.first == batchScopeKey && decoded.second.isNotEmpty()) {
            val byStudent = classStudents.associateBy { it.id }
            val entries = decoded.second
            val hydratedIds = entries.keys.map { it.substringBefore("::") }.distinct()
            hydratedIds.forEach { stuId ->
                val base = byStudent[stuId] ?: return@forEach
                when (selectedMode) {
                    BatchMode.EXAM_MARKS -> {
                        val spec = activeExamSpec ?: return@forEach
                        val c = entries["$stuId::cont"]
                        val s = entries["$stuId::sum"]
                        val t = entries["$stuId::total"]
                        if (c != null || s != null) {
                            draftEdits[stuId] = base.withExamTermParts(
                                examId = activeExam.examId,
                                subjectId = spec.subjectId,
                                contRaw = c ?: base.examContinuousRaw(activeExam.examId, spec),
                                sumRaw = s ?: base.examSummativeRaw(activeExam.examId, spec)
                            )
                        } else if (t != null) {
                            draftEdits[stuId] = base.withExamMark(activeExam.examId, spec.subjectId, t)
                        }
                    }
                    BatchMode.ATTENDANCE -> {
                        val dp = entries["$stuId::daysPresent"]?.toLongOrNull() ?: base.daysPresent
                        val td = entries["$stuId::totalSchoolDays"]?.toLongOrNull() ?: base.totalSchoolDays
                        draftEdits[stuId] = base.copy(daysPresent = dp, totalSchoolDays = td)
                    }
                    BatchMode.YEARLY -> {
                        val roll = entries["$stuId::roll"] ?: base.rollNumber
                        val cls = entries["$stuId::class"] ?: base.classLevel
                        val promo = entries["$stuId::promo"] ?: base.promotionStatus
                        draftEdits[stuId] = base.copy(rollNumber = roll, classLevel = cls, promotionStatus = promo)
                    }
                    BatchMode.SUBJECT_FIELDS -> {
                        val sub = activeSubject ?: return@forEach
                        var cur = base
                        entries.filterKeys { it.startsWith("$stuId::field::") }.forEach { (k, v) ->
                            val fId = k.substringAfter("$stuId::field::")
                            if (fId.isNotBlank()) cur = cur.withSubjectValue(sub.id, fId, v)
                        }
                        draftEdits[stuId] = cur
                    }
                    BatchMode.CLASS_RESULTS -> Unit
                }
            }
            restoredDraftForScope = batchScopeKey
        }
    }

    val draftSnapshot = draftEdits.toMap()
    LaunchedEffect(draftSnapshot, batchScopeKey, hasUserEditedBatchDraft, canEditCurrentMode) {
        if (!canEditCurrentMode || !hasUserEditedBatchDraft) return@LaunchedEffect
        delay(350L)
        if (draftSnapshot.isEmpty()) {
            onClearBatchDraft()
        } else {
            val encoded = linkedMapOf<String, String>()
            draftSnapshot.forEach { (stuId, stu) ->
                when (selectedMode) {
                    BatchMode.EXAM_MARKS -> {
                        val spec = activeExamSpec
                        if (spec != null) {
                            val c = if (stu.isExamContinuousAbsent(activeExam.examId, spec)) StudentRecord.ABSENT_MARKER else stu.examContinuousRaw(activeExam.examId, spec)
                            val s = if (stu.isExamSummativeAbsent(activeExam.examId, spec)) StudentRecord.ABSENT_MARKER else stu.examSummativeRaw(activeExam.examId, spec)
                            encoded["$stuId::cont"] = c
                            encoded["$stuId::sum"] = s
                            encoded["$stuId::total"] = stu.examMarkRaw(activeExam.examId, spec)
                        }
                    }
                    BatchMode.ATTENDANCE -> {
                        encoded["$stuId::daysPresent"] = stu.daysPresent.toString()
                        encoded["$stuId::totalSchoolDays"] = stu.totalSchoolDays.toString()
                    }
                    BatchMode.YEARLY -> {
                        encoded["$stuId::roll"] = stu.rollNumber
                        encoded["$stuId::class"] = stu.classLevel
                        encoded["$stuId::promo"] = stu.promotionStatus
                    }
                    BatchMode.SUBJECT_FIELDS -> {
                        val sub = activeSubject
                        sub?.fields?.forEach { f ->
                            encoded["$stuId::field::${f.fieldId}"] = stu.subjectValue(sub.id, f.fieldId)
                        }
                    }
                    BatchMode.CLASS_RESULTS -> Unit
                }
            }
            if (encoded.isNotEmpty()) {
                onSaveBatchDraft(batchScopeKey, encoded)
            }
        }
    }

    val focusManager = LocalFocusManager.current
    val rowFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }

    fun requesterFor(studentId: String, slotKey: String): FocusRequester =
        rowFocusRequesters.getOrPut("${studentId}_$slotKey") { FocusRequester() }

    fun advanceToNextStudentRow(currentIndex: Int, slotKey: String, isTabletTwoCol: Boolean = false) {
        val nextIndex = currentIndex + 1
        val nextStudent = classStudents.getOrNull(nextIndex)
        if (nextStudent == null) {
            focusManager.clearFocus()
            return
        }
        val targetListIndex = if (isTabletTwoCol) {
            1 + (nextIndex / 2) // item 0 = batch_top_controls, item 1+ = row pairs
        } else {
            nextIndex + 1 // item 0 = batch_top_controls, item 1 = classStudents[0]
        }
        val targetReq = requesterFor(nextStudent.id, slotKey)
        scope.launch {
            val layoutInfo = batchListState.layoutInfo
            val maxIdx = (layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
            val safeTargetIdx = targetListIndex.coerceIn(0, maxIdx)
            val isFullyVisible = layoutInfo.visibleItemsInfo.any { info ->
                info.index == safeTargetIdx &&
                    info.offset >= 0 &&
                    (info.offset + info.size) <= layoutInfo.viewportEndOffset
            }
            if (!isFullyVisible && layoutInfo.totalItemsCount > 0) {
                runCatching { batchListState.animateScrollToItem(index = safeTargetIdx) }
            }
            repeat(6) {
                val focused = runCatching { targetReq.requestFocus(); true }.getOrDefault(false)
                if (focused) return@launch
                delay(35L)
            }
        }
    }

    val showJumpToTopControls by remember(selectedMode) {
        derivedStateOf {
            val activeListState = if (selectedMode == BatchMode.CLASS_RESULTS) resultsListState else batchListState
            activeListState.firstVisibleItemIndex > 0
        }
    }

    val batchControlsHeader: @Composable (horizontalPaddingDp: Int) -> Unit = { horizontalPad ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPad.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClassLevels.ALL.forEach { cls ->
                        val count = allStudents.count { it.classLevel == cls }
                        FilterChip(
                            selected = selectedClass == cls,
                            onClick = { selectedClass = cls },
                            label = { Text("${strings.localizeClass(cls)} ($count)") },
                            modifier = Modifier.testTag("batch_class_${cls.lowercase().replace(" ", "_")}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BatchMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.localizedLabel(strings)) },
                            modifier = Modifier.testTag("batch_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                if (selectedMode == BatchMode.SUBJECT_FIELDS) {
                    if (matchingSubjects.isEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "No subjects created for ${strings.localizeClass(selectedClass)} yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isAdmin) {
                                    FilledTonalButton(onClick = onOpenFieldManager) {
                                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Create Subject")
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            matchingSubjects.forEach { sub ->
                                FilterChip(
                                    selected = activeSubject?.id == sub.id,
                                    onClick = { selectedSubjectId = sub.id },
                                    label = { Text("${sub.name} (${sub.fields.size})") }
                                )
                            }
                        }
                        if (activeSubject != null && activeSubject.fields.isEmpty()) {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                ),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "'${activeSubject.name}' has no assessment fields yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isAdmin) {
                                        FilledTonalButton(onClick = onOpenFieldManager) {
                                            Text("Add Fields")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (selectedMode == BatchMode.EXAM_MARKS) {
                    if (!isExamMarksModuleEnabled) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("batch_exam_module_disabled_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (strings.language == com.example.ui.i18n.AppLanguage.BN) {
                                        "পরীক্ষার নম্বর ও ব্যাচ এন্ট্রি মডিউলটি অ্যাডমিন কর্তৃক বন্ধ রাখা হয়েছে (Read-Only)।"
                                    } else {
                                        "Exam Marks & Batch Entry is paused by Admin (Read-Only)."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                    if (archiveLockMessage.isNotBlank() || isMarksArchiveLocked) {
                        Surface(
                            color = if (isMarksArchiveLocked) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("batch_exam_archive_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = if (isMarksArchiveLocked) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = archiveLockMessage.ifBlank {
                                        "Archived exam marks for $selectedYear are locked (read-only)."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isMarksArchiveLocked) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                    // Exam selector
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        normalizedExams.forEachIndexed { idx, ex ->
                            FilterChip(
                                selected = selectedExamIdx == idx,
                                onClick = { selectedExamIdx = idx },
                                label = { Text(strings.localizeExamTitle(ex)) },
                                modifier = Modifier.testTag("batch_exam_select_$idx")
                            )
                        }
                    }

                    if (applicableExamSubjects.isEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "No exam subjects configured for ${strings.localizeClass(selectedClass)} in ${strings.localizeExamTitle(activeExam)}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isAdmin) {
                                    FilledTonalButton(onClick = { showExamCustomizeDialog = true }) {
                                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.subjectsAndExamsBtn)
                                    }
                                }
                            }
                        }
                    } else {
                        // Subject selector + Customize + Excel Import
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            applicableExamSubjects.forEach { spec ->
                                FilterChip(
                                    selected = activeExamSpec?.subjectId == spec.subjectId,
                                    onClick = { selectedExamSubjectId = spec.subjectId },
                                    label = {
                                        Text("${spec.subjectName} (${spec.fullMarks})")
                                    },
                                    modifier = Modifier.testTag("batch_exam_subject_${spec.subjectId}")
                                )
                            }
                            if (isAdmin) {
                                OutlinedButton(
                                    onClick = { showExamCustomizeDialog = true },
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.subjectsAndExamsBtn, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        val (batchUnlinkedCount, firstUnlinkedExamIdx) = remember(normalizedExams, selectedClass, allStudents) {
                            com.example.ui.components.countUnlinkedSubjectIdsAcrossAllExamsInClass(
                                exams = normalizedExams,
                                classLevel = selectedClass,
                                allStudents = allStudents
                            )
                        }
                        if (isAdmin && batchUnlinkedCount > 0) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Found $batchUnlinkedCount saved unlinked subject(s)' marks across exams for ${strings.localizeClass(selectedClass)}!",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilledTonalButton(
                                        onClick = {
                                            if (firstUnlinkedExamIdx != null) {
                                                selectedExamIdx = firstUnlinkedExamIdx
                                            }
                                            showExamCustomizeDialog = true
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Text("Regain Marks", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        if (activeExamSpec != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${strings.localizeClass(selectedClass)} • ${strings.localizeExamTitle(activeExam)} • ${activeExamSpec.subjectName} (${strings.fullMarksLabel}: ${activeExamSpec.fullMarks})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = strings.examMarksSheetHint,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (isMarksWriteAllowed) {
                                        OutlinedButton(
                                            onClick = {
                                                subjectMarksImportLauncher.launch(
                                                    arrayOf(
                                                        ExcelBackupManager.MIME_XLSX,
                                                        "text/csv",
                                                        "text/comma-separated-values",
                                                        "application/vnd.ms-excel",
                                                        "*/*"
                                                    )
                                                )
                                            },
                                            enabled = classStudents.isNotEmpty() && !isMarksArchiveLocked,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(44.dp)
                                                .testTag("batch_import_subject_marks_button")
                                        ) {
                                            Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("${strings.importSubjectExcelCsv} (${activeExamSpec.subjectName})")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (canEditProfiles && classStudents.isNotEmpty()) {
                    when (selectedMode) {
                        BatchMode.ATTENDANCE -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        hasUserEditedBatchDraft = true
                                        onBatchInputActivity()
                                        classStudents.forEach { base ->
                                            val cur = draftEdits[base.id] ?: base
                                            val nextTotal = (cur.totalSchoolDays + 1L).coerceAtMost(366L)
                                            draftEdits[base.id] = cur.copy(totalSchoolDays = nextTotal)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("+1 Working Day")
                                }
                                FilledTonalButton(
                                    onClick = {
                                        hasUserEditedBatchDraft = true
                                        onBatchInputActivity()
                                        classStudents.forEach { base ->
                                            val cur = draftEdits[base.id] ?: base
                                            val nextTotal = (cur.totalSchoolDays + 1L).coerceAtMost(366L)
                                            val nextPresent = (cur.daysPresent + 1L).coerceAtMost(nextTotal)
                                            draftEdits[base.id] = cur.copy(
                                                totalSchoolDays = nextTotal,
                                                daysPresent = nextPresent
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("All Present Today")
                                }
                            }
                        }

                        BatchMode.YEARLY -> {
                            OutlinedButton(
                                onClick = {
                                    hasUserEditedBatchDraft = true
                                    onBatchInputActivity()
                                    classStudents.forEach { base ->
                                        val cur = draftEdits[base.id] ?: base
                                        draftEdits[base.id] = cur.copy(promotionStatus = "Promoted")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Mark All ${strings.localizeClass(selectedClass)} Students as Promoted")
                            }
                        }

                        BatchMode.SUBJECT_FIELDS, BatchMode.EXAM_MARKS, BatchMode.CLASS_RESULTS -> Unit
                    }
                }
        }
    }

    val hasSaveBar = canEditCurrentMode && draftEdits.isNotEmpty() && selectedMode != BatchMode.CLASS_RESULTS && !isBatchExamMarksLocked

    if (selectedMode == BatchMode.CLASS_RESULTS && studentsState is UiState.Success && classStudents.isNotEmpty()) {
        Box(modifier = modifier.fillMaxSize()) {
            ClassResultsPanel(
                selectedClass = selectedClass,
                allStudents = allStudents,
                examConfigs = normalizedExams,
                teacherProfile = teacherProfile,
                selectedYear = selectedYear,
                onSelectStudent = onOpenStudentProfile,
                onOpenExamSetup = { showExamCustomizeDialog = true },
                listState = resultsListState,
                headerContent = { batchControlsHeader(0) },
                modifier = Modifier.fillMaxSize()
            )
            AnimatedVisibility(
                visible = showJumpToTopControls,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 16.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = {
                        scope.launch {
                            runCatching { resultsListState.animateScrollToItem(0) }
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.testTag("batch_scroll_to_controls_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = "Scroll up to class & mode controls"
                    )
                }
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .imePadding()
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val isTabletTwoCol = maxWidth >= 720.dp
                val studentPairs = remember(classStudents, isTabletTwoCol) {
                    if (isTabletTwoCol) classStudents.chunked(2) else emptyList()
                }
                LazyColumn(
                    state = batchListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "batch_top_controls") {
                        batchControlsHeader(0)
                    }

                    when (studentsState) {
                        is UiState.Loading -> {
                            item(key = "batch_loading") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                        }

                        is UiState.Error -> {
                            item(key = "batch_error") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(studentsState.message, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }

                        is UiState.Success -> {
                            if (classStudents.isEmpty()) {
                                item(key = "batch_empty") {
                                    EmptyRegisterState(
                                        academicYear = selectedYear,
                                        hasActiveFilter = false,
                                        isAdmin = canEditProfiles,
                                        onAddStudent = onAddStudent,
                                        onClearFilters = {}
                                    )
                                }
                            } else if (isTabletTwoCol) {
                                val heldExamIds = ExamResultCalculator.computeHeldExamIds(classStudents, normalizedExams)
                                itemsIndexed(
                                    items = studentPairs,
                                    key = { pairIndex, pair -> "pair_${pairIndex}_${pair.first().id}" }
                                ) { pairIndex, pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        pair.forEachIndexed { subIdx, original ->
                                            val rowIndex = pairIndex * 2 + subIdx
                                            val current = draftEdits[original.id] ?: original
                                            val isDirty = draftEdits.containsKey(original.id)
                                            val isLastRow = rowIndex == classStudents.lastIndex

                                            BatchStudentRowCard(
                                                student = current,
                                                mode = selectedMode,
                                                activeSubject = activeSubject,
                                                activeExamId = activeExam.examId,
                                                activeExamSpec = activeExamSpec,
                                                normalizedExams = normalizedExams,
                                                heldExamIds = heldExamIds,
                                                isDirty = isDirty,
                                                isLastRow = isLastRow,
                                                hasSaveBar = hasSaveBar,
                                                isReadOnly = !canEditProfiles,
                                                isMarksReadOnly = !isMarksWriteAllowed,
                                                requesterFor = { slotKey -> requesterFor(original.id, slotKey) },
                                                onAdvanceToNextStudent = { nextSlotKey ->
                                                    advanceToNextStudentRow(rowIndex, nextSlotKey, isTabletTwoCol = true)
                                                },
                                                onClearFocus = { focusManager.clearFocus() },
                                                onUpdate = { updated ->
                                                    if (canEditCurrentMode) {
                                                        hasUserEditedBatchDraft = true
                                                        onBatchInputActivity()
                                                        draftEdits[original.id] = updated
                                                    }
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (pair.size == 1) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            } else {
                                val heldExamIds = ExamResultCalculator.computeHeldExamIds(classStudents, normalizedExams)
                                itemsIndexed(
                                    items = classStudents,
                                    key = { rowIndex, it -> "row_${rowIndex}_${it.id}" }
                                ) { rowIndex, original ->
                                    val current = draftEdits[original.id] ?: original
                                    val isDirty = draftEdits.containsKey(original.id)
                                    val isLastRow = rowIndex == classStudents.lastIndex

                                    BatchStudentRowCard(
                                        student = current,
                                        mode = selectedMode,
                                        activeSubject = activeSubject,
                                        activeExamId = activeExam.examId,
                                        activeExamSpec = activeExamSpec,
                                        normalizedExams = normalizedExams,
                                        heldExamIds = heldExamIds,
                                        isDirty = isDirty,
                                        isLastRow = isLastRow,
                                        hasSaveBar = hasSaveBar,
                                        isReadOnly = !canEditProfiles,
                                        isMarksReadOnly = !isMarksWriteAllowed,
                                        requesterFor = { slotKey -> requesterFor(original.id, slotKey) },
                                        onAdvanceToNextStudent = { nextSlotKey ->
                                            advanceToNextStudentRow(rowIndex, nextSlotKey, isTabletTwoCol = false)
                                        },
                                        onClearFocus = { focusManager.clearFocus() },
                                        onUpdate = { updated ->
                                            if (canEditCurrentMode) {
                                                hasUserEditedBatchDraft = true
                                                onBatchInputActivity()
                                                draftEdits[original.id] = updated
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showJumpToTopControls,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 16.dp)
                ) {
                    SmallFloatingActionButton(
                        onClick = {
                            scope.launch {
                                runCatching { batchListState.animateScrollToItem(0) }
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.testTag("batch_scroll_to_controls_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = "Scroll up to class & mode controls"
                        )
                    }
                }
            }

            if (hasSaveBar) {
                val currentBatchError = remember(draftEdits.toMap(), selectedMode, activeExamSpec, activeExam.examId) {
                    if (selectedMode == BatchMode.EXAM_MARKS && activeExamSpec != null) {
                        draftEdits.values.firstNotNullOfOrNull { s ->
                            val contRaw = s.examContinuousRaw(activeExam.examId, activeExamSpec)
                            val sumRaw = s.examSummativeRaw(activeExam.examId, activeExamSpec)
                            val totalRaw = s.examMarkRaw(activeExam.examId, activeExamSpec)
                            MarkValidation.validatePartsOrTotal(
                                contRaw = contRaw,
                                sumRaw = sumRaw,
                                totalRaw = totalRaw,
                                fullMarks = activeExamSpec.fullMarks,
                                subjectName = "${s.primaryName()} • ${activeExamSpec.subjectName}"
                            )
                        }
                    } else null
                }
                Surface(
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                    if (currentBatchError != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = currentBatchError,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                draftEdits.clear()
                                onClearBatchDraft()
                            },
                            enabled = !isSaving
                        ) {
                            Text(strings.discardButton)
                        }
                        Button(
                            onClick = {
                                if (currentBatchError != null) {
                                    Toast.makeText(context, currentBatchError, Toast.LENGTH_LONG).show()
                                    return@Button
                                }
                                if (selectedMode == BatchMode.EXAM_MARKS && activeExamSpec != null) {
                                    val markKey = "${activeExam.examId}__${activeExamSpec.subjectId}"
                                    val contKey = "${markKey}__cont"
                                    val sumKey = "${markKey}__sum"
                                    val payload = draftEdits.mapValues { (_, s) ->
                                        val cleanCont = s.examContinuousRaw(activeExam.examId, activeExamSpec)
                                            .trim().take(20)
                                        val cleanSum = s.examSummativeRaw(activeExam.examId, activeExamSpec)
                                            .trim().take(20)
                                        val cleanMark = s.examMarkRaw(activeExam.examId, activeExamSpec)
                                            .trim().take(20)
                                        mapOf<String, Any>(
                                            "examResults.$contKey" to cleanCont,
                                            "examResults.$sumKey" to cleanSum,
                                            "examResults.$markKey" to cleanMark
                                        )
                                    }
                                    val summaryText = "$selectedClass • ${activeExam.title} • ${activeExamSpec.subjectName} (${draftEdits.size} students)"
                                    val detailsText = "Class-wise single-subject Continuous & Summative marks submission (other subjects preserved)"
                                    onSaveBatch(payload, summaryText, detailsText) {
                                        draftEdits.clear()
                                        onClearBatchDraft()
                                    }
                                } else {
                                val payload = draftEdits.mapValues { (_, s) ->
                                    val cleanSubjectValues = s.subjectValues.entries
                                        .filter { it.key.isNotBlank() && it.value.isNotBlank() }
                                        .take(150)
                                        .associate { it.key.trim().take(90) to it.value.trim().take(200) }
                                    val cleanNotes = s.sectorNotes.entries
                                        .filter { it.key.isNotBlank() && it.value.isNotBlank() }
                                        .take(150)
                                        .associate { it.key.trim().take(90) to it.value.trim().take(300) }
                                    mapOf(
                                        "rollNumber" to s.rollNumber.trim().ifBlank { "1" }.take(20),
                                        "classLevel" to s.classLevel.trim().ifBlank { "Class 1" }.take(40),
                                        "totalSchoolDays" to s.totalSchoolDays.coerceIn(0L, 366L),
                                        "daysPresent" to s.daysPresent.coerceIn(0L, 366L),
                                        "promotionStatus" to s.promotionStatus.trim().ifBlank { "Studying" }.take(40),
                                        "subjectValues" to cleanSubjectValues,
                                        "sectorNotes" to cleanNotes
                                    )
                                }
                                onSaveBatch(payload, null, null) {
                                    draftEdits.clear()
                                    onClearBatchDraft()
                                }
                            }
                        },
                        enabled = !isSaving && currentBatchError == null,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("batch_save_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            val saveTxt = if (selectedMode == BatchMode.EXAM_MARKS && activeExamSpec != null) {
                                if (isMarksWriteAllowed) "${strings.saveClassSubjectMarks} (${draftEdits.size})"
                                else "${strings.submitClassSubjectMarks} (${draftEdits.size})"
                            } else {
                                "${strings.saveButton} ${draftEdits.size} ${strings.studentsCountWord}"
                            }
                            Text(saveTxt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    }
                }
            }
        }
    }
    }

    if (showExamCustomizeDialog) {
        MarksheetCustomizerDialog(
            examConfigs = normalizedExams,
            initialExamIndex = selectedExamIdx,
            defaultClassScope = selectedClass,
            schoolSubjects = subjects,
            allStudents = allStudents,
            isAdmin = isAdmin,
            isSaving = isSaving,
            onDismiss = { showExamCustomizeDialog = false },
            onSave = { updated ->
                onSaveExamConfigs(updated) {
                    showExamCustomizeDialog = false
                }
            },
            onRegainUnlinkedMarksToSubject = onRegainUnlinkedMarksToSubject
        )
    }
}

@Composable
private fun BatchStudentRowCard(
    student: StudentRecord,
    mode: BatchMode,
    activeSubject: SubjectDefinition?,
    activeExamId: String,
    activeExamSpec: MarksheetSubjectSpec?,
    normalizedExams: List<ExamTermConfig>,
    heldExamIds: Set<String>,
    isDirty: Boolean,
    isLastRow: Boolean,
    hasSaveBar: Boolean,
    isReadOnly: Boolean = false,
    isMarksReadOnly: Boolean = false,
    requesterFor: (slotKey: String) -> FocusRequester,
    onAdvanceToNextStudent: (nextSlotKey: String) -> Unit,
    onClearFocus: () -> Unit,
    onUpdate: (StudentRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isDirty) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = student.rollNumber,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = student.primaryName(),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val secondaryName = student.secondaryName()
                    if (secondaryName.isNotBlank()) {
                        Text(
                            text = secondaryName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                if (isDirty) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "Edited",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            when (mode) {
                BatchMode.ATTENDANCE -> {
                    val presentReq = requesterFor("att_present")
                    val workingReq = requesterFor("att_working")
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = if (student.daysPresent == 0L) "" else student.daysPresent.toString(),
                            enabled = !isReadOnly,
                            readOnly = isReadOnly,
                            onValueChange = { raw ->
                                if (!isReadOnly) {
                                    val v = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L
                                    onUpdate(student.copy(daysPresent = v.coerceIn(0L, 366L)))
                                }
                            },
                            label = { Text("Present") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { runCatching { workingReq.requestFocus() } },
                                onDone = { runCatching { workingReq.requestFocus() } }
                            ),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .bringIntoViewOnFocus(hasSaveBar)
                                .focusRequester(presentReq)
                        )
                        OutlinedTextField(
                            value = if (student.totalSchoolDays == 0L) "" else student.totalSchoolDays.toString(),
                            enabled = !isReadOnly,
                            readOnly = isReadOnly,
                            onValueChange = { raw ->
                                if (!isReadOnly) {
                                    val v = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L
                                    onUpdate(student.copy(totalSchoolDays = v.coerceIn(0L, 366L)))
                                }
                            },
                            label = { Text("Working") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = if (isLastRow) ImeAction.Done else ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = {
                                    if (isLastRow) onClearFocus() else onAdvanceToNextStudent("att_present")
                                },
                                onDone = {
                                    if (isLastRow) onClearFocus() else onAdvanceToNextStudent("att_present")
                                }
                            ),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .bringIntoViewOnFocus(hasSaveBar)
                                .focusRequester(workingReq)
                        )
                        if (!isReadOnly) {
                            FilledTonalButton(
                                onClick = {
                                    val nextDays = maxOf(student.totalSchoolDays, student.daysPresent + 1L).coerceAtMost(366L)
                                    val nextPresent = (student.daysPresent + 1L).coerceAtMost(366L)
                                    onUpdate(student.copy(daysPresent = nextPresent, totalSchoolDays = nextDays))
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("+1")
                            }
                        }
                    }
                }

                BatchMode.YEARLY -> {
                    val rollReq = requesterFor("yearly_roll")
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = student.rollNumber,
                            enabled = !isReadOnly,
                            readOnly = isReadOnly,
                            onValueChange = { if (!isReadOnly) onUpdate(student.copy(rollNumber = it.take(20))) },
                            label = { Text("Roll Number") },
                            keyboardOptions = KeyboardOptions(
                                imeAction = if (isLastRow) ImeAction.Done else ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = {
                                    if (isLastRow) onClearFocus() else onAdvanceToNextStudent("yearly_roll")
                                },
                                onDone = {
                                    if (isLastRow) onClearFocus() else onAdvanceToNextStudent("yearly_roll")
                                }
                            ),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewOnFocus(hasSaveBar)
                                .focusRequester(rollReq)
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ClassLevels.ALL.forEach { cls ->
                                FilterChip(
                                    selected = student.classLevel == cls,
                                    enabled = !isReadOnly,
                                    onClick = { if (!isReadOnly) onUpdate(student.copy(classLevel = cls)) },
                                    label = { Text(strings.localizeClass(cls)) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SectorOptions.promotionStatuses.forEach { status ->
                                FilterChip(
                                    selected = student.promotionStatus == status,
                                    enabled = !isReadOnly,
                                    onClick = { if (!isReadOnly) onUpdate(student.copy(promotionStatus = status)) },
                                    label = { Text(strings.localizePromotionStatus(status)) }
                                )
                            }
                        }
                    }
                }

                BatchMode.SUBJECT_FIELDS -> {
                    if (activeSubject == null || activeSubject.fields.isEmpty()) {
                        Text(
                            text = "Create a subject & assessment fields to enter values here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val textFieldIds = activeSubject.fields
                            .filter { it.fieldType != CustomFieldTypes.LEVEL && it.fieldType != CustomFieldTypes.YES_NO }
                            .map { it.fieldId }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            activeSubject.fields.forEach { field ->
                                val curVal = student.subjectValue(activeSubject.id, field.fieldId)
                                when (field.fieldType) {
                                    CustomFieldTypes.LEVEL -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(field.label, style = MaterialTheme.typography.labelMedium)
                                            Row(
                                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                CustomFieldTypes.SKILL_LEVEL_OPTIONS.forEach { opt ->
                                                    FilterChip(
                                                        selected = curVal == opt,
                                                        enabled = !isReadOnly,
                                                        onClick = {
                                                            if (!isReadOnly) {
                                                                val next = if (curVal == opt) "" else opt
                                                                onUpdate(student.withSubjectValue(activeSubject.id, field.fieldId, next))
                                                            }
                                                        },
                                                        label = { Text(opt) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    CustomFieldTypes.YES_NO -> {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(field.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                listOf("Yes", "No").forEach { opt ->
                                                    FilterChip(
                                                        selected = curVal == opt,
                                                        enabled = !isReadOnly,
                                                        onClick = {
                                                            if (!isReadOnly) {
                                                                val next = if (curVal == opt) "" else opt
                                                                onUpdate(student.withSubjectValue(activeSubject.id, field.fieldId, next))
                                                            }
                                                        },
                                                        label = { Text(opt) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    else -> {
                                        val labelSuffix = if (field.fieldType == CustomFieldTypes.NUMBER && field.maxMarks > 0) {
                                            " (/${field.maxMarks})"
                                        } else ""
                                        val fPos = textFieldIds.indexOf(field.fieldId)
                                        val nextFieldId = textFieldIds.getOrNull(fPos + 1)
                                        val firstFieldId = textFieldIds.firstOrNull()
                                        val hasNext = nextFieldId != null || (!isLastRow && firstFieldId != null)
                                        val advanceAction = {
                                            when {
                                                nextFieldId != null -> runCatching { requesterFor("sub_$nextFieldId").requestFocus() }
                                                !isLastRow && firstFieldId != null -> onAdvanceToNextStudent("sub_$firstFieldId")
                                                else -> onClearFocus()
                                            }
                                        }
                                        OutlinedTextField(
                                            value = curVal,
                                            enabled = !isReadOnly,
                                            readOnly = isReadOnly,
                                            onValueChange = { raw ->
                                                if (!isReadOnly) {
                                                    val cleaned = if (field.fieldType == CustomFieldTypes.NUMBER) {
                                                        raw.filter { it.isDigit() || it == '.' }
                                                    } else raw
                                                    onUpdate(student.withSubjectValue(activeSubject.id, field.fieldId, cleaned))
                                                }
                                            },
                                            label = { Text("${field.label}$labelSuffix", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = if (field.fieldType == CustomFieldTypes.NUMBER) {
                                                    KeyboardType.Decimal
                                                } else KeyboardType.Text,
                                                imeAction = if (hasNext) ImeAction.Next else ImeAction.Done
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onNext = { advanceAction() },
                                                onDone = { advanceAction() }
                                            ),
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .bringIntoViewOnFocus(hasSaveBar)
                                                .focusRequester(requesterFor("sub_${field.fieldId}"))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                BatchMode.EXAM_MARKS -> {
                    if (activeExamSpec == null) {
                        Text(
                            text = "Configure an Exam Subject above to enter marks.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val isContAbsent = student.isExamContinuousAbsent(activeExamId, activeExamSpec)
                        val isSumAbsent = student.isExamSummativeAbsent(activeExamId, activeExamSpec)
                        val hasAbsentPart = student.hasAnyExamAbsentPart(activeExamId, activeExamSpec)
                        val isAbsent = student.isExamSubjectAbsent(activeExamId, activeExamSpec)
                        val contRaw = if (isContAbsent) "" else student.examContinuousRaw(activeExamId, activeExamSpec)
                        val sumRaw = if (isSumAbsent) "" else student.examSummativeRaw(activeExamId, activeExamSpec)
                        val contRawForParts = if (isContAbsent) StudentRecord.ABSENT_MARKER else contRaw
                        val sumRawForParts = if (isSumAbsent) StudentRecord.ABSENT_MARKER else sumRaw
                        val totalRaw = if (isAbsent) "ABS+ F" else student.examMarkRaw(activeExamId, activeExamSpec)
                        val numeric = student.examMarkDouble(activeExamId, activeExamSpec)
                        val missingInHeld = !isAbsent && numeric == null && (activeExamId in heldExamIds)
                        val passReq = ExamResultCalculator.effectivePassMarks(activeExamSpec)
                        val (passed, grade, _) = ExamResultCalculator.evaluateGrade(
                            obtained = numeric,
                            fullMarks = activeExamSpec.fullMarks,
                            passMarks = passReq,
                            isAbsent = isAbsent,
                            hasAbsentPart = hasAbsentPart,
                            isMissingInHeldExam = missingInHeld
                        )
                        val combinedSubjectRow = remember(student, normalizedExams, activeExamSpec.subjectName, activeExamId, heldExamIds) {
                            ExamResultCalculator.computeCombinedThreeTermTotals(
                                student = student,
                                examConfigs = normalizedExams,
                                activeExamId = activeExamId,
                                heldExamIds = heldExamIds
                            ).subjectRows.firstOrNull {
                                it.specByExamId[activeExamId]?.subjectId == activeExamSpec.subjectId ||
                                    it.subjectName.equals(activeExamSpec.subjectName, ignoreCase = true)
                            }
                        }

                        val contReq = requesterFor("exam_cont")
                        val sumReq = requesterFor("exam_sum")
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = isAbsent,
                                    enabled = !isMarksReadOnly,
                                    onClick = {
                                        if (!isMarksReadOnly) {
                                            onUpdate(
                                                student.withExamSubjectAbsent(
                                                    activeExamId,
                                                    activeExamSpec.subjectId,
                                                    !isAbsent
                                                )
                                            )
                                        }
                                    },
                                    label = { Text(strings.absentLabel) },
                                    modifier = Modifier.testTag("batch_exam_absent_chip_${student.id}")
                                )
                                if (grade == "ABS+ F") {
                                    Text(
                                        text = "ABS+ F (গড় হিসাব: 0)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                } else if (hasAbsentPart && passed) {
                                    Text(
                                        text = "আংশিক অনুপস্থিত • মোট নম্বরে পাস",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            val rowMarkError = MarkValidation.validatePartsOrTotal(
                                contRaw = contRawForParts,
                                sumRaw = sumRawForParts,
                                totalRaw = if (isAbsent) StudentRecord.ABSENT_MARKER else student.examMarkRaw(activeExamId, activeExamSpec),
                                fullMarks = activeExamSpec.fullMarks,
                                subjectName = activeExamSpec.subjectName
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    OutlinedTextField(
                                        value = contRaw,
                                        enabled = !isMarksReadOnly,
                                        readOnly = isMarksReadOnly,
                                        onValueChange = { input ->
                                            if (!isMarksReadOnly) {
                                                val filtered = input.filter { it.isDigit() || it == '.' }.take(10)
                                                onUpdate(student.withExamTermParts(activeExamId, activeExamSpec.subjectId, filtered, sumRawForParts))
                                            }
                                        },
                                        isError = rowMarkError != null,
                                        label = { Text(strings.continuousMarkLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        placeholder = if (isContAbsent) { { Text(strings.absentLabel) } } else null,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Decimal,
                                            imeAction = ImeAction.Next
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onNext = { runCatching { sumReq.requestFocus() } },
                                            onDone = { runCatching { sumReq.requestFocus() } }
                                        ),
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .bringIntoViewOnFocus(hasSaveBar)
                                            .focusRequester(contReq)
                                            .testTag("batch_exam_cont_input_${student.id}")
                                    )
                                    FilterChip(
                                        selected = isContAbsent,
                                        enabled = !isMarksReadOnly,
                                        onClick = {
                                            if (!isMarksReadOnly) {
                                                val nextCont = if (isContAbsent) "" else StudentRecord.ABSENT_MARKER
                                                onUpdate(student.withExamTermParts(activeExamId, activeExamSpec.subjectId, nextCont, sumRawForParts))
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = "${strings.continuousShortCol}: ABS",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        modifier = Modifier.testTag("batch_exam_cont_absent_chip_${student.id}")
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    OutlinedTextField(
                                        value = sumRaw,
                                        enabled = !isMarksReadOnly,
                                        readOnly = isMarksReadOnly,
                                        onValueChange = { input ->
                                            if (!isMarksReadOnly) {
                                                val filtered = input.filter { it.isDigit() || it == '.' }.take(10)
                                                onUpdate(student.withExamTermParts(activeExamId, activeExamSpec.subjectId, contRawForParts, filtered))
                                            }
                                        },
                                        isError = rowMarkError != null,
                                        label = { Text(strings.summativeMarkLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        placeholder = if (isSumAbsent) { { Text(strings.absentLabel) } } else null,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Decimal,
                                            imeAction = if (isLastRow) ImeAction.Done else ImeAction.Next
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onNext = {
                                                if (isLastRow) onClearFocus() else onAdvanceToNextStudent("exam_cont")
                                            },
                                            onDone = {
                                                if (isLastRow) onClearFocus() else onAdvanceToNextStudent("exam_cont")
                                            }
                                        ),
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .bringIntoViewOnFocus(hasSaveBar)
                                            .focusRequester(sumReq)
                                            .testTag("batch_exam_sum_input_${student.id}")
                                    )
                                    FilterChip(
                                        selected = isSumAbsent,
                                        enabled = !isMarksReadOnly,
                                        onClick = {
                                            if (!isMarksReadOnly) {
                                                val nextSum = if (isSumAbsent) "" else StudentRecord.ABSENT_MARKER
                                                onUpdate(student.withExamTermParts(activeExamId, activeExamSpec.subjectId, contRawForParts, nextSum))
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = "${strings.summativeShortCol}: ABS",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        modifier = Modifier.testTag("batch_exam_sum_absent_chip_${student.id}")
                                    )
                                }
                            }
                            if (rowMarkError != null) {
                                Text(
                                    text = rowMarkError,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    val isFailColor = isAbsent || missingInHeld || (numeric != null && !passed)
                                    Text(
                                        text = "${strings.totalShortCol}: ${totalRaw.ifBlank { if (missingInHeld) "F" else "—" }}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isFailColor) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    val avgTxt = combinedSubjectRow?.threeTermAverage?.let { ExamResultCalculator.formatMark(it) } ?: "—"
                                    Text(
                                        text = "${strings.threeTermAverageCol}: $avgTxt",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                                val chipHasValue = numeric != null || isAbsent || missingInHeld
                                val chipIsFail = isAbsent || missingInHeld || (numeric != null && !passed)
                                Surface(
                                    color = when {
                                        !chipHasValue -> MaterialTheme.colorScheme.surfaceContainerHigh
                                        chipIsFail -> MaterialTheme.colorScheme.errorContainer
                                        else -> MaterialTheme.colorScheme.primaryContainer
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = when {
                                            !chipHasValue -> "—"
                                            grade == "ABS+ F" -> "ABS+ F"
                                            passed -> "$grade • ${strings.resultPass}"
                                            else -> "$grade • ${strings.resultFail}"
                                        },
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = when {
                                            !chipHasValue -> MaterialTheme.colorScheme.onSurfaceVariant
                                            chipIsFail -> MaterialTheme.colorScheme.onErrorContainer
                                            else -> MaterialTheme.colorScheme.onPrimaryContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                BatchMode.CLASS_RESULTS -> Unit
            }
        }
    }
}
