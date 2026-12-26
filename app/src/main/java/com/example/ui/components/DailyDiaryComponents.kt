package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassLevels
import com.example.data.model.DailyDiaryFilterHelper
import com.example.data.model.DailyDiaryRecord
import com.example.data.model.DailyDiaryScopes
import com.example.data.model.HolidayCalendarEvaluator
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SemanticOnPassGreenContainer
import com.example.ui.theme.SemanticPassGreen
import com.example.ui.theme.SemanticPassGreenContainer

@Composable
private fun DiaryScopeBadge(
    isIndividual: Boolean,
    isBangla: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isIndividual) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer
    val fgColor = if (isIndividual) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isIndividual) Icons.Rounded.Person else Icons.Rounded.Groups,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = if (isIndividual) {
                    if (isBangla) "ব্যক্তিগত / Individual" else "Personal / Individual"
                } else {
                    if (isBangla) "শ্রেণিভিত্তিক / Class" else "Class-Wide"
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fgColor,
                maxLines = 1
            )
        }
    }
}

/**
 * Dual-scope Daily Diary Composer dialog supporting:
 * - `CLASS`: targets `schoolId + academicYear + className (+ optional section)`
 * - `STUDENT`: targets specific individual student IDs via `targetStudentIds`
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyDiaryComposerDialog(
    schoolId: String,
    academicYear: Long,
    allStudents: List<StudentRecord>,
    subjects: List<SubjectDefinition> = emptyList(),
    initialDiary: DailyDiaryRecord? = null,
    preselectedStudent: StudentRecord? = null,
    isBangla: Boolean,
    isSaving: Boolean = false,
    onSave: (DailyDiaryRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val initialScope = when {
        initialDiary != null -> initialDiary.normalizedScope()
        preselectedStudent != null -> DailyDiaryScopes.STUDENT
        else -> DailyDiaryScopes.CLASS
    }
    var scope by remember(initialDiary?.id, preselectedStudent?.id) { mutableStateOf(initialScope) }
    var selectedClass by remember(initialDiary?.id, preselectedStudent?.id) {
        mutableStateOf(
            initialDiary?.className?.ifBlank { null }
                ?: preselectedStudent?.classLevel?.ifBlank { null }
                ?: ClassLevels.ALL.first()
        )
    }
    var section by remember(initialDiary?.id, preselectedStudent?.id) {
        mutableStateOf(initialDiary?.section ?: preselectedStudent?.section.orEmpty())
    }
    var subject by remember(initialDiary?.id) { mutableStateOf(initialDiary?.subject.orEmpty()) }
    var date by remember(initialDiary?.id) {
        mutableStateOf(initialDiary?.date?.ifBlank { null } ?: HolidayCalendarEvaluator.todayDhakaIso())
    }
    var title by remember(initialDiary?.id) { mutableStateOf(initialDiary?.title.orEmpty()) }
    var body by remember(initialDiary?.id) { mutableStateOf(initialDiary?.body.orEmpty()) }
    var selectedStudentIds by remember(initialDiary?.id, preselectedStudent?.id) {
        mutableStateOf(
            when {
                initialDiary != null && initialDiary.targetStudentIds.isNotEmpty() -> initialDiary.targetStudentIds.toSet()
                preselectedStudent != null && preselectedStudent.id.isNotBlank() -> setOf(preselectedStudent.id)
                else -> emptySet()
            }
        )
    }
    var studentSearch by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val classOptions = remember(allStudents) {
        (ClassLevels.ALL + allStudents.map { it.classLevel }.filter { it.isNotBlank() }).distinct()
    }
    val matchingStudents = remember(allStudents, academicYear, selectedClass, section, studentSearch) {
        val secClean = section.trim()
        val q = studentSearch.trim().lowercase()
        allStudents.filter { stu ->
            val yearOk = academicYear <= 0L || stu.academicYear == academicYear
            val clsOk = selectedClass.isBlank() || stu.classLevel.equals(selectedClass, ignoreCase = true)
            val secOk = secClean.isBlank() || stu.section.equals(secClean, ignoreCase = true)
            val qOk = q.isBlank() ||
                stu.primaryName().lowercase().contains(q) ||
                stu.rollNumber.lowercase().contains(q)
            yearOk && clsOk && secOk && qOk
        }.sortedBy { it.rollNumber.toIntOrNull() ?: Int.MAX_VALUE }
    }
    val suggestedSubjects = remember(subjects, selectedClass) {
        subjects.filter { it.appliesToClass(selectedClass) }.map { it.name }.distinct().take(8)
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        icon = { Icon(Icons.Rounded.MenuBook, contentDescription = null) },
        title = {
            Text(
                text = if (initialDiary != null) {
                    if (isBangla) "ডায়েরি সম্পাদনা" else "Edit Daily Diary"
                } else if (preselectedStudent != null) {
                    if (isBangla) "ব্যক্তিগত ডায়েরি (${preselectedStudent.primaryName()})" else "Individual Diary (${preselectedStudent.primaryName()})"
                } else {
                    if (isBangla) "নতুন দৈনিক ডায়েরি" else "New Daily Diary"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        DailyDiaryScopes.CLASS to (if (isBangla) "শ্রেণিভিত্তিক (CLASS)" else "Class-Wise"),
                        DailyDiaryScopes.STUDENT to (if (isBangla) "ব্যক্তিগত (STUDENT)" else "Student-Wise")
                    ).forEachIndexed { idx, (key, label) ->
                        SegmentedButton(
                            selected = scope == key,
                            onClick = {
                                scope = key
                                errorMsg = null
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                            modifier = Modifier.testTag("diary_scope_${key.lowercase()}")
                        ) {
                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Text(
                    text = if (isBangla) "শিক্ষাবর্ষ: $academicYear • শ্রেণি নির্বাচন করুন:" else "Year: $academicYear • Select Class:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    classOptions.forEach { cls ->
                        FilterChip(
                            selected = selectedClass == cls,
                            onClick = {
                                selectedClass = cls
                                if (preselectedStudent == null && initialDiary == null) {
                                    selectedStudentIds = emptySet()
                                }
                            },
                            label = { Text(ClassLevels.localized(cls, isBangla), maxLines = 1) }
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = section,
                        onValueChange = { section = it },
                        label = { Text(if (isBangla) "শাখা (ঐচ্ছিক)" else "Section (opt)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = { Text(if (isBangla) "তারিখ" else "Date") },
                        placeholder = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier.weight(1.1f)
                    )
                }

                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text(if (isBangla) "বিষয় (ঐচ্ছিক)" else "Subject (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (suggestedSubjects.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        suggestedSubjects.forEach { sName ->
                            FilterChip(
                                selected = subject.equals(sName, ignoreCase = true),
                                onClick = { subject = sName },
                                label = { Text(sName, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            )
                        }
                    }
                }

                if (scope == DailyDiaryScopes.STUDENT) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isBangla) {
                                    "নির্বাচিত শিক্ষার্থী: ${selectedStudentIds.size} জন"
                                } else {
                                    "Selected Students: ${selectedStudentIds.size}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (preselectedStudent == null) {
                                OutlinedTextField(
                                    value = studentSearch,
                                    onValueChange = { studentSearch = it },
                                    label = { Text(if (isBangla) "নাম বা রোল খুঁজুন" else "Search name or roll") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 170.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (matchingStudents.isEmpty()) {
                                    Text(
                                        text = if (isBangla) "এই শ্রেণিতে শিক্ষার্থী পাওয়া যায়নি।" else "No students found in this class.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    matchingStudents.forEach { stu ->
                                        val checked = stu.id in selectedStudentIds
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    selectedStudentIds = if (checked) {
                                                        selectedStudentIds - stu.id
                                                    } else {
                                                        selectedStudentIds + stu.id
                                                    }
                                                }
                                                .padding(vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = { isChecked ->
                                                    selectedStudentIds = if (isChecked) {
                                                        selectedStudentIds + stu.id
                                                    } else {
                                                        selectedStudentIds - stu.id
                                                    }
                                                }
                                            )
                                            Text(
                                                text = "R-${stu.rollNumber} • ${stu.primaryName()}",
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorMsg = null
                    },
                    label = { Text(if (isBangla) "শিরোনাম *" else "Title *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("diary_title_input")
                )

                OutlinedTextField(
                    value = body,
                    onValueChange = {
                        body = it
                        errorMsg = null
                    },
                    label = { Text(if (isBangla) "বাড়ির কাজ / বিবরণ *" else "Homework / Note *") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("diary_body_input")
                )

                errorMsg?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = {
                    val draft = DailyDiaryRecord(
                        id = initialDiary?.id.orEmpty(),
                        schoolId = schoolId,
                        scope = scope,
                        academicYear = initialDiary?.academicYear?.takeIf { it > 0L } ?: academicYear,
                        className = selectedClass,
                        section = section.trim(),
                        subject = subject.trim(),
                        date = date.trim().ifBlank { HolidayCalendarEvaluator.todayDhakaIso() },
                        title = title.trim(),
                        body = body.trim(),
                        targetStudentIds = if (scope == DailyDiaryScopes.STUDENT) selectedStudentIds.toList() else emptyList(),
                        postedBy = initialDiary?.postedBy.orEmpty(),
                        postedByPhone = initialDiary?.postedByPhone.orEmpty(),
                        postedByDeviceId = initialDiary?.postedByDeviceId.orEmpty(),
                        seenByStudentIds = initialDiary?.seenByStudentIds.orEmpty(),
                        createdAtMs = initialDiary?.createdAtMs ?: 0L
                    )
                    val validationErr = DailyDiaryFilterHelper.validateForSave(draft)
                    if (validationErr != null) {
                        errorMsg = validationErr
                    } else {
                        errorMsg = null
                        onSave(draft)
                    }
                },
                modifier = Modifier.testTag("diary_save_button")
            ) {
                Text(if (isBangla) "সংরক্ষণ করুন" else "Save Diary")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text(if (isBangla) "বাতিল" else "Cancel")
            }
        }
    )
}

/**
 * Shared Daily Diary card for BOTH Student Profile (Teacher/Admin) and Guardian Portal (Read-Only).
 * Strictly filters via `DailyDiaryFilterHelper.filterForStudent(diaries, schoolId, student)`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentDailyDiaryCard(
    schoolId: String,
    student: StudentRecord,
    diaries: List<DailyDiaryRecord>,
    isBangla: Boolean,
    isTeacherMode: Boolean,
    canEditOrDeleteDiary: (DailyDiaryRecord) -> Boolean = { false },
    localSeenDiaryIds: Set<String> = emptySet(),
    onAddIndividualDiary: (() -> Unit)? = null,
    onEditDiary: ((DailyDiaryRecord) -> Unit)? = null,
    onDeleteDiary: ((DailyDiaryRecord) -> Unit)? = null,
    onMarkSeen: ((DailyDiaryRecord) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val visibleDiaries = remember(diaries, schoolId, student.id, student.classLevel, student.section, student.academicYear) {
        DailyDiaryFilterHelper.filterForStudent(diaries, schoolId, student)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("student_daily_diary_card")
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
                        imageVector = Icons.Rounded.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (isBangla) {
                            "দৈনিক ডায়েরি (${visibleDiaries.size})"
                        } else {
                            "Daily Diary (${visibleDiaries.size})"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (isTeacherMode && onAddIndividualDiary != null) {
                    FilledTonalButton(
                        onClick = onAddIndividualDiary,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("profile_add_student_diary_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isBangla) "ব্যক্তিগত নোট" else "Individual",
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            if (visibleDiaries.isEmpty()) {
                Text(
                    text = if (isBangla) {
                        "এই শিক্ষার্থীর জন্য এখনো কোনো শ্রেণিভিত্তিক বা ব্যক্তিগত ডায়েরি নেই।"
                    } else {
                        "No class-wide or individual diary notes for this student yet."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                visibleDiaries.take(20).forEach { entry ->
                    val isIndividual = entry.isIndividual()
                    val isSeen = entry.isSeenByStudent(student.id) || entry.id in localSeenDiaryIds
                    val editable = isTeacherMode && canEditOrDeleteDiary(entry)
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isIndividual) {
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("diary_item_${entry.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                DiaryScopeBadge(isIndividual = isIndividual, isBangla = isBangla)
                                if (entry.date.isNotBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = entry.date,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                if (entry.subject.isNotBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = entry.subject,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = entry.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    if (entry.postedBy.isNotBlank()) {
                                        Text(
                                            text = if (isBangla) "শিক্ষক: ${entry.postedBy}" else "By: ${entry.postedBy}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isTeacherMode && entry.seenByStudentIds.isNotEmpty()) {
                                        Text(
                                            text = if (isSeen) {
                                                if (isBangla) "অভিভাবক দেখেছেন ✓" else "Seen by Guardian ✓"
                                            } else {
                                                if (isBangla) "মোট দেখা: ${entry.seenByStudentIds.size}" else "Seen: ${entry.seenByStudentIds.size}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSeen) SemanticPassGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (editable) {
                                    Row {
                                        if (onEditDiary != null) {
                                            IconButton(onClick = { onEditDiary(entry) }) {
                                                Icon(
                                                    Icons.Rounded.Edit,
                                                    contentDescription = if (isBangla) "সম্পাদনা" else "Edit",
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        if (onDeleteDiary != null) {
                                            IconButton(onClick = { onDeleteDiary(entry) }) {
                                                Icon(
                                                    Icons.Rounded.Delete,
                                                    contentDescription = if (isBangla) "মুছুন" else "Delete",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                } else if (!isTeacherMode) {
                                    if (isSeen) {
                                        Surface(
                                            color = SemanticPassGreenContainer,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = SemanticPassGreen,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = if (isBangla) "দেখা হয়েছে ✓" else "Seen ✓",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = SemanticOnPassGreenContainer
                                                )
                                            }
                                        }
                                    } else if (onMarkSeen != null) {
                                        OutlinedButton(
                                            onClick = { onMarkSeen(entry) },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = SemanticPassGreen),
                                            border = BorderStroke(1.dp, SemanticPassGreen),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("diary_mark_seen_${entry.id}")
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (isBangla) "দেখেছি" else "Mark Seen",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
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
    }
}

/**
 * School-App Daily Diary management dialog opened from Dashboard.
 * Supports viewing, filtering, creating, editing, and deleting both CLASS and STUDENT diaries.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SchoolDailyDiaryDialog(
    schoolId: String,
    academicYear: Long,
    allStudents: List<StudentRecord>,
    subjects: List<SubjectDefinition>,
    diaries: List<DailyDiaryRecord>,
    isBangla: Boolean,
    isSaving: Boolean,
    canEditOrDeleteDiary: (DailyDiaryRecord) -> Boolean,
    onSaveDiary: (DailyDiaryRecord, onDone: () -> Unit) -> Unit,
    onDeleteDiary: (DailyDiaryRecord) -> Unit,
    onDismiss: () -> Unit
) {
    var scopeFilter by remember { mutableStateOf("ALL") }
    var classFilter by remember { mutableStateOf("ALL") }
    var showComposer by remember { mutableStateOf(false) }
    var editingDiary by remember { mutableStateOf<DailyDiaryRecord?>(null) }

    val filtered = remember(diaries, schoolId, academicYear, classFilter, scopeFilter) {
        DailyDiaryFilterHelper.filterForSchool(
            diaries = diaries,
            activeSchoolId = schoolId,
            academicYear = academicYear,
            classFilter = classFilter,
            scopeFilter = scopeFilter
        )
    }
    val studentNameById = remember(allStudents) {
        allStudents.associate { it.id to "${it.primaryName()} (R-${it.rollNumber})" }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (isBangla) "দৈনিক ডায়েরি ($academicYear)" else "Daily Diary ($academicYear)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        editingDiary = null
                        showComposer = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("school_diary_new_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBangla) "নতুন ডায়েরি লিখুন (Class / Student)" else "New Daily Diary (Class / Student)")
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "ALL" to (if (isBangla) "সব" else "All"),
                        DailyDiaryScopes.CLASS to (if (isBangla) "শ্রেণিভিত্তিক" else "Class-Wise"),
                        DailyDiaryScopes.STUDENT to (if (isBangla) "ব্যক্তিগত" else "Individual")
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = scopeFilter == key,
                            onClick = { scopeFilter = key },
                            label = { Text(label, maxLines = 1) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = classFilter == "ALL",
                        onClick = { classFilter = "ALL" },
                        label = { Text(if (isBangla) "সকল শ্রেণি" else "All Classes", maxLines = 1) }
                    )
                    ClassLevels.ALL.forEach { cls ->
                        FilterChip(
                            selected = classFilter == cls,
                            onClick = { classFilter = cls },
                            label = { Text(ClassLevels.shortLabel(cls), maxLines = 1) }
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (filtered.isEmpty()) {
                        Text(
                            text = if (isBangla) "কোনো ডায়েরি পাওয়া যায়নি।" else "No diary entries match your filter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        filtered.forEach { entry ->
                            val isIndividual = entry.isIndividual()
                            val editable = canEditOrDeleteDiary(entry)
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        DiaryScopeBadge(isIndividual = isIndividual, isBangla = isBangla)
                                        Text(
                                            text = "${entry.className}${if (entry.section.isNotBlank()) " • ${entry.section}" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                        if (entry.date.isNotBlank()) {
                                            Text(
                                                text = entry.date,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                    }
                                    if (isIndividual) {
                                        val labels = entry.targetStudentIds.mapNotNull { studentNameById[it] }
                                        val preview = if (labels.isNotEmpty()) {
                                            labels.take(3).joinToString(", ") + if (labels.size > 3) " +${labels.size - 3}" else ""
                                        } else {
                                            "${entry.targetStudentIds.size} student(s)"
                                        }
                                        Text(
                                            text = if (isBangla) "প্রাপক: $preview" else "For: $preview",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                    Text(entry.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(entry.body, style = MaterialTheme.typography.bodySmall)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${entry.postedBy.ifBlank { "Teacher" }} • Seen: ${entry.seenByStudentIds.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (editable) {
                                            Row {
                                                IconButton(
                                                    onClick = {
                                                        editingDiary = entry
                                                        showComposer = true
                                                    }
                                                ) {
                                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp))
                                                }
                                                IconButton(onClick = { onDeleteDiary(entry) }) {
                                                    Icon(
                                                        Icons.Rounded.Delete,
                                                        contentDescription = "Delete",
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
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBangla) "বন্ধ করুন" else "Close")
            }
        }
    )

    if (showComposer) {
        DailyDiaryComposerDialog(
            schoolId = schoolId,
            academicYear = academicYear,
            allStudents = allStudents,
            subjects = subjects,
            initialDiary = editingDiary,
            isBangla = isBangla,
            isSaving = isSaving,
            onSave = { draft ->
                onSaveDiary(draft) {
                    showComposer = false
                    editingDiary = null
                }
            },
            onDismiss = {
                showComposer = false
                editingDiary = null
            }
        )
    }
}
