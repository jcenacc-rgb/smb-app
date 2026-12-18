package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Upgrade
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.data.model.ClassLevels
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamPassOutcome
import com.example.data.model.ExamResultCalculator
import com.example.data.model.ExamTermConfig
import com.example.data.model.StudentRecord
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily

private data class PromotionRowDraft(
    val currentRoll: String,
    val nextYearRoll: String,
    val status: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromotionRollManagerScreen(
    allStudents: List<StudentRecord>,
    examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams(),
    selectedYear: Int,
    initialSelectedClass: String?,
    isAdmin: Boolean,
    canEditPromotion: Boolean = isAdmin,
    isSaving: Boolean,
    onSaveBatch: (
        updatesByStudentId: Map<String, Map<String, Any>>,
        customSummary: String?,
        customDetails: String?,
        onSuccess: () -> Unit
    ) -> Unit,
    onRunPromotion: (Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val strings = LocalAppStrings.current
    val canModify = isAdmin && canEditPromotion
    val normalizedExams = remember(examConfigs) { ExamDefaults.ensureThreeExams(examConfigs) }
    val finalExam = remember(normalizedExams) {
        normalizedExams.firstOrNull { ExamResultCalculator.isFinalExam(it) } ?: normalizedExams.last()
    }

    var selectedClass by remember { mutableStateOf(initialSelectedClass ?: "Class 1") }
    val orderedIds = remember { mutableStateListOf<String>() }
    val drafts = remember { mutableStateMapOf<String, PromotionRowDraft>() }
    var showConfirmRunDialog by remember { mutableStateOf(false) }
    var positionEditStudentId by remember { mutableStateOf<String?>(null) }

    val promoListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val rollFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }

    fun requesterFor(studentId: String, fieldKey: String): FocusRequester =
        rollFocusRequesters.getOrPut("${studentId}_$fieldKey") { FocusRequester() }

    fun advanceToNextStudentRoll(currentIndex: Int) {
        val nextId = orderedIds.getOrNull(currentIndex + 1)
        if (nextId == null) {
            focusManager.clearFocus()
            return
        }
        val targetListIndex = currentIndex + 4 // 3 header items before itemsIndexed
        val targetReq = requesterFor(nextId, "curr")
        scope.launch {
            val layoutInfo = promoListState.layoutInfo
            val isFullyVisible = layoutInfo.visibleItemsInfo.any { info ->
                info.index == targetListIndex &&
                    info.offset >= 0 &&
                    (info.offset + info.size) <= layoutInfo.viewportEndOffset
            }
            val maxIdx = (layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
            val safeScrollIdx = (currentIndex + 3).coerceIn(0, maxIdx)
            if (!isFullyVisible && layoutInfo.totalItemsCount > 0) {
                runCatching { promoListState.animateScrollToItem(index = safeScrollIdx) }
            }
            repeat(6) {
                val focused = runCatching { targetReq.requestFocus(); true }.getOrDefault(false)
                if (focused) return@launch
                delay(35L)
            }
        }
    }

    val classStudents = remember(allStudents, selectedClass) {
        allStudents
            .filter { it.classLevel == selectedClass && it.id.isNotBlank() }
            .sortedWith(
                compareBy<StudentRecord> { it.rollSortKey() }
                    .thenBy { it.rollNumber }
                    .thenBy { it.primaryName().lowercase() }
            )
    }

    LaunchedEffect(classStudents) {
        orderedIds.clear()
        drafts.clear()
        classStudents.forEach { stu ->
            orderedIds.add(stu.id)
            drafts[stu.id] = PromotionRowDraft(
                currentRoll = stu.rollNumber,
                nextYearRoll = stu.nextYearRollNumber.ifBlank { stu.rollNumber },
                status = stu.promotionStatus.ifBlank { "Studying" }
            )
        }
    }

    val studentById = remember(classStudents) { classStudents.associateBy { it.id } }

    fun autoNumberRolls() {
        orderedIds.forEachIndexed { idx, id ->
            val numbered = (idx + 1).toString().padStart(2, '0')
            val old = drafts[id] ?: return@forEachIndexed
            drafts[id] = old.copy(currentRoll = numbered, nextYearRoll = numbered)
        }
    }

    val finalExamSheet = remember(finalExam, selectedClass, allStudents, normalizedExams) {
        ExamResultCalculator.computeClassResultSheet(
            exam = finalExam,
            classLevel = selectedClass,
            allStudentsInYear = allStudents,
            allExamConfigs = normalizedExams
        )
    }
    val summaryByStudentId = remember(finalExamSheet) {
        finalExamSheet.studentSummaries.associateBy { it.student.id }
    }

    fun renumberNextYearPositions() {
        orderedIds.forEachIndexed { idx, id ->
            val numbered = (idx + 1).toString().padStart(2, '0')
            val old = drafts[id] ?: return@forEachIndexed
            drafts[id] = old.copy(nextYearRoll = numbered)
        }
    }

    fun autoApplyFinalExamMerit() {
        val rankedIds = finalExamSheet.studentSummaries
            .sortedWith(
                compareBy<com.example.data.model.StudentExamResultSummary> {
                    it.meritPosition ?: Int.MAX_VALUE
                }.thenBy { it.totalFailedAllExamsCount }
                    .thenBy {
                        when (it.outcome) {
                            ExamPassOutcome.PASS -> 0
                            ExamPassOutcome.FAIL -> 1
                            ExamPassOutcome.PENDING -> 2
                        }
                    }.thenBy { it.student.rollSortKey() }
            )
            .map { it.student.id }

        if (rankedIds.isEmpty()) return
        orderedIds.clear()
        orderedIds.addAll(rankedIds)
        rankedIds.forEachIndexed { idx, id ->
            val s = summaryByStudentId[id] ?: return@forEachIndexed
            val old = drafts[id] ?: return@forEachIndexed
            val nextRoll = (idx + 1).toString().padStart(2, '0')
            val nextStatus = when (s.outcome) {
                ExamPassOutcome.PASS -> "Promoted"
                ExamPassOutcome.FAIL -> "Not Promoted"
                ExamPassOutcome.PENDING -> old.status
            }
            drafts[id] = old.copy(
                nextYearRoll = nextRoll,
                status = nextStatus
            )
        }
    }

    fun movePosition(index: Int, delta: Int) {
        val targetIndex = index + delta
        if (index !in orderedIds.indices || targetIndex !in orderedIds.indices) return
        val item = orderedIds.removeAt(index)
        orderedIds.add(targetIndex, item)
        renumberNextYearPositions()
    }

    fun setManualPositionAndShiftOthers(studentId: String, targetPosition1Based: Int) {
        val updatedOrder = ExamResultCalculator.repositionWithAutoShift(
            orderedIds = orderedIds.toList(),
            movedId = studentId,
            targetPosition1Based = targetPosition1Based
        )
        orderedIds.clear()
        orderedIds.addAll(updatedOrder)
        renumberNextYearPositions()
    }

    fun saveAllChanges(afterSave: () -> Unit = {}) {
        val batchMap = mutableMapOf<String, Map<String, Any>>()
        classStudents.forEach { original ->
            val draft = drafts[original.id] ?: return@forEach
            val nextCurrRoll = draft.currentRoll.trim().ifBlank { original.rollNumber }
            val nextNextRoll = draft.nextYearRoll.trim()
            val nextStatus = draft.status.trim().ifBlank { "Studying" }
            if (nextCurrRoll != original.rollNumber ||
                nextNextRoll != original.nextYearRollNumber ||
                nextStatus != original.promotionStatus
            ) {
                batchMap[original.id] = mapOf(
                    "rollNumber" to nextCurrRoll,
                    "nextYearRollNumber" to nextNextRoll,
                    "promotionStatus" to nextStatus
                )
            }
        }
        if (batchMap.isEmpty()) {
            afterSave()
            return
        }
        onSaveBatch(
            batchMap,
            "$selectedClass • Promotion & Rolls (${batchMap.size} students)",
            "Updated next-year roll positions & promotion status",
            afterSave
        )
    }

    val classIdx = ClassLevels.ALL.indexOf(selectedClass)
    val nextClassLabel = if (classIdx in 0 until ClassLevels.ALL.lastIndex) {
        ClassLevels.ALL[classIdx + 1]
    } else {
        "Passed Out"
    }

    val promotedCount = drafts.values.count { it.status == "Promoted" }
    val notPromotedCount = drafts.values.count { it.status == "Not Promoted" }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = strings.promotionTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${strings.localizeClass(selectedClass)} • $selectedYear -> ${selectedYear + 1}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("promo_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                state = promoListState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        ),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Auto Calendar-Year End Promotion (31 Dec)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "• Promoted -> automatically moves to $nextClassLabel after 31 Dec.\n• Not Promoted -> stays in $selectedClass.\n• Use arrows or edit Roll / Next-Year Position fields freely.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ClassLevels.ALL.forEach { cls ->
                            FilterChip(
                                selected = selectedClass == cls,
                                onClick = { selectedClass = cls },
                                label = { Text(cls) },
                                modifier = Modifier.testTag("promo_class_${cls.replace(" ", "_").lowercase()}")
                            )
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!canModify) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("promo_locked_banner")
                            ) {
                                Text(
                                    text = "শ্রেণি উন্নীতকরণ ও বাল্ক টুলস অ্যাডমিন প্যানেল থেকে বন্ধ রাখা হয়েছে (Read-Only)।",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${classStudents.size} ${strings.studentsCountWord} • $promotedCount ${strings.statusPromoted} • $notPromotedCount ${strings.statusNotPromoted}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = { autoNumberRolls() },
                                enabled = canModify && orderedIds.isNotEmpty(),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("promo_autonumber_button")
                            ) {
                                Icon(Icons.Rounded.FormatListNumbered, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.autoNumberRolls, maxLines = 1)
                            }
                        }

                        OutlinedButton(
                            onClick = { autoApplyFinalExamMerit() },
                            enabled = canModify && orderedIds.isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("promo_auto_final_merit_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.autoMeritFromFinalExam, maxLines = 1)
                        }
                    }
                }

                if (orderedIds.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No students found in $selectedClass for $selectedYear.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    itemsIndexed(orderedIds, key = { idx, id -> "promo_${idx}_${id}" }) { idx, stuId ->
                        val student = studentById[stuId] ?: return@itemsIndexed
                        val draft = drafts[stuId] ?: PromotionRowDraft(
                            currentRoll = student.rollNumber,
                            nextYearRoll = student.nextYearRollNumber,
                            status = student.promotionStatus
                        )

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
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
                                        val finalSummary = summaryByStudentId[stuId]
                                        val meritSuffix = buildString {
                                            if (finalSummary?.meritPosition != null) {
                                                append(" • Rank ${ExamResultCalculator.ordinal(finalSummary.meritPosition)}")
                                            }
                                            if (finalSummary != null && finalSummary.totalFailedAllExamsCount > 0) {
                                                append(" (${finalSummary.totalFailedAllExamsCount}F)")
                                            }
                                        }
                                        Text(
                                            text = "${idx + 1}. ${student.primaryName()}$meritSuffix",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (draft.status == "Promoted") {
                                                "Moves -> ${strings.localizeClass(nextClassLabel)} (Roll ${draft.nextYearRoll.ifBlank { draft.currentRoll }})"
                                            } else {
                                                "Remains in ${strings.localizeClass(student.classLevel)} (Roll ${draft.nextYearRoll.ifBlank { draft.currentRoll }})"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (draft.status == "Promoted") MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = { positionEditStudentId = stuId },
                                            enabled = canModify,
                                            modifier = Modifier.testTag("promo_set_pos_$stuId")
                                        ) {
                                            Text(
                                                text = "#${idx + 1}",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        IconButton(
                                            onClick = { movePosition(idx, -1) },
                                            enabled = canModify && idx > 0,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up")
                                        }
                                        IconButton(
                                            onClick = { movePosition(idx, +1) },
                                            enabled = canModify && idx < orderedIds.lastIndex,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down")
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val currReq = requesterFor(stuId, "curr")
                                    val nextReq = requesterFor(stuId, "next")
                                    val hasNextStudent = idx < orderedIds.lastIndex
                                    OutlinedTextField(
                                        value = draft.currentRoll,
                                        onValueChange = { v -> if (canModify) drafts[stuId] = draft.copy(currentRoll = v) },
                                        readOnly = !canModify,
                                        label = { Text("$selectedYear Roll") },
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Number,
                                            imeAction = ImeAction.Next
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onNext = { runCatching { nextReq.requestFocus() } }
                                        ),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(currReq)
                                    )
                                    OutlinedTextField(
                                        value = draft.nextYearRoll,
                                        onValueChange = { v -> if (canModify) drafts[stuId] = draft.copy(nextYearRoll = v) },
                                        readOnly = !canModify,
                                        label = { Text("${selectedYear + 1} Position/Roll") },
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Number,
                                            imeAction = if (hasNextStudent) ImeAction.Next else ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onNext = { advanceToNextStudentRoll(idx) },
                                            onDone = { focusManager.clearFocus() }
                                        ),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(nextReq)
                                    )
                                }

                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("Studying", "Promoted", "Not Promoted").forEach { option ->
                                        FilterChip(
                                            selected = draft.status == option,
                                            onClick = { if (canModify) drafts[stuId] = draft.copy(status = option) },
                                            enabled = canModify,
                                            label = { Text(option) },
                                            modifier = Modifier.testTag("promo_status_${stuId}_${option.replace(" ", "_").lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { saveAllChanges() },
                            enabled = !isSaving && canModify && classStudents.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("promo_save_batch_button")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isAdmin) "Save Positions & Status" else "Submit to Admin", maxLines = 1)
                            }
                        }
                        if (canModify) {
                            OutlinedButton(
                                onClick = {
                                    saveAllChanges {
                                        showConfirmRunDialog = true
                                    }
                                },
                                enabled = !isSaving && allStudents.isNotEmpty() && selectedYear < 2030,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("promo_run_year_rollover_button")
                            ) {
                                Icon(Icons.Rounded.Upgrade, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Apply to ${selectedYear + 1}", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConfirmRunDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmRunDialog = false },
            title = { Text("Apply Promotion & Roll Positions to ${selectedYear + 1}?") },
            text = {
                Text(
                    "Promoted students move to the next class (Class 5 becomes 'Passed Out'), 'Not Promoted' students remain in their current class, and every student takes their assigned ${selectedYear + 1} Roll / Serial position. All identities, photos, and notes are preserved."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmRunDialog = false
                        onRunPromotion(selectedYear + 1)
                    }
                ) {
                    Text("Apply Promotion")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmRunDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val editPosId = positionEditStudentId
    if (editPosId != null) {
        val targetStu = studentById[editPosId]
        val currentPos = (orderedIds.indexOf(editPosId) + 1).coerceAtLeast(1)
        var posInput by remember(editPosId) { mutableStateOf(currentPos.toString()) }
        AlertDialog(
            onDismissRequest = { positionEditStudentId = null },
            title = { Text("Set Position & Auto-Shift Class") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${targetStu?.primaryName() ?: "Student"} — Enter new position (1 to ${orderedIds.size}). Other students in $selectedClass will shift automatically.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = posInput,
                        onValueChange = { posInput = it.filter { c -> c.isDigit() } },
                        label = { Text("New Position (1..${orderedIds.size})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = posInput.toIntOrNull()?.coerceIn(1, orderedIds.size.coerceAtLeast(1))
                        if (parsed != null) {
                            setManualPositionAndShiftOthers(editPosId, parsed)
                        }
                        positionEditStudentId = null
                    },
                    enabled = posInput.isNotBlank()
                ) {
                    Text("Apply & Shift")
                }
            },
            dismissButton = {
                TextButton(onClick = { positionEditStudentId = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
