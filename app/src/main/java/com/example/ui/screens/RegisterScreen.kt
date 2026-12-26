package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.LocalLiteMode
import com.example.util.LocalPhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.data.model.ClassLevels
import com.example.data.model.CustomFieldDef
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamTermConfig
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.data.model.TeacherProfile
import com.example.ui.components.ClassFilterRow
import com.example.ui.components.EmptyRegisterState
import com.example.ui.components.StudentCardStats
import com.example.ui.components.StudentListCard
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.FieldFilterMatchMode
import com.example.ui.viewmodel.RegisterFieldFilter
import com.example.ui.viewmodel.RegisterQuickFilter
import com.example.ui.viewmodel.UiState

private enum class RegisterSubMode {
    STUDENT_LIST,
    BATCH_UPDATE
}

@Composable
fun RegisterScreen(
    schoolId: String = "",
    studentsState: UiState<List<StudentRecord>>,
    filteredStudents: List<StudentRecord>,
    subjects: List<SubjectDefinition>,
    customFields: List<CustomFieldDef>,
    examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams(),
    teacherProfile: TeacherProfile? = null,
    selectedYear: Int,
    searchQuery: String,
    selectedClassFilter: String?,
    quickFilter: RegisterQuickFilter,
    fieldFilter: RegisterFieldFilter? = null,
    isAdmin: Boolean = true,
    canEditProfiles: Boolean = isAdmin,
    canEditMarks: Boolean = isAdmin,
    isExamMarksModuleEnabled: Boolean = true,
    canOpenPromotion: Boolean = isAdmin,
    isSaving: Boolean,
    isMarksArchiveLocked: Boolean = false,
    archiveLockMessage: String = "",
    initialBatchMode: Boolean = false,
    initialBatchClass: String? = null,
    initialBatchSubjectId: String? = null,
    initialBatchModeEnum: BatchMode? = null,
    initialBatchDraftJson: String = "",
    onSaveBatchDraft: (scopeKey: String, entries: Map<String, String>) -> Unit = { _, _ -> },
    onClearBatchDraft: () -> Unit = {},
    onBatchInputActivity: () -> Unit = {},
    onBatchSubModeChanged: (Boolean) -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onClassFilterChange: (String?) -> Unit,
    onQuickFilterChange: (RegisterQuickFilter) -> Unit,
    onFieldFilterChange: (RegisterFieldFilter?) -> Unit = {},
    onStudentClick: (StudentRecord) -> Unit,
    onAddStudent: () -> Unit,
    onSaveBatch: (
        updatesByStudentId: Map<String, Map<String, Any>>,
        customSummary: String?,
        customDetails: String?,
        onSuccess: () -> Unit
    ) -> Unit,
    onSaveExamConfigs: (List<ExamTermConfig>, onSuccess: () -> Unit) -> Unit = { _, done -> done() },
    onRegainUnlinkedMarksToSubject: ((examId: String, classLevel: String, sourceSubjectId: String, targetSubjectId: String, targetSubjectName: String, onSuccess: () -> Unit) -> Unit)? = null,
    onOpenFieldManager: () -> Unit,
    onOpenPromotionManager: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var showFieldFilterMenu by remember { mutableStateOf(false) }
    var selectedPreviewStudentId by rememberSaveable { mutableStateOf<String?>(null) }

    val availableFieldFilterOptions = remember(subjects, customFields, selectedClassFilter) {
        buildList {
            subjects.filter { selectedClassFilter == null || it.appliesToClass(selectedClassFilter) }
                .forEach { sub ->
                    sub.fields.forEach { field ->
                        add(
                            RegisterFieldFilter(
                                sourceKind = "SUBJECT",
                                parentId = sub.id,
                                fieldId = field.fieldId,
                                displayLabel = "${sub.name}: ${field.label}",
                                fieldType = field.fieldType,
                                maxMarks = field.maxMarks
                            )
                        )
                    }
                }
            customFields.forEach { cf ->
                add(
                    RegisterFieldFilter(
                        sourceKind = "CUSTOM",
                        parentId = cf.id,
                        fieldId = cf.id,
                        displayLabel = cf.label,
                        fieldType = cf.fieldType,
                        maxMarks = 100L
                    )
                )
            }
        }
    }
    var subMode by rememberSaveable(initialBatchMode, initialBatchSubjectId, initialBatchModeEnum) {
        mutableStateOf(
            if (initialBatchMode || !initialBatchSubjectId.isNullOrBlank() || initialBatchModeEnum != null) {
                RegisterSubMode.BATCH_UPDATE
            } else RegisterSubMode.STUDENT_LIST
        )
    }

    LaunchedEffect(initialBatchMode, initialBatchModeEnum, initialBatchSubjectId) {
        if (initialBatchMode || initialBatchModeEnum != null || !initialBatchSubjectId.isNullOrBlank()) {
            subMode = RegisterSubMode.BATCH_UPDATE
        }
    }

    LaunchedEffect(subMode) {
        onBatchSubModeChanged(subMode == RegisterSubMode.BATCH_UPDATE)
    }

    BackHandler(enabled = subMode == RegisterSubMode.BATCH_UPDATE) {
        subMode = RegisterSubMode.STUDENT_LIST
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                RegisterSubMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = subMode == mode,
                        onClick = { subMode = mode },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = RegisterSubMode.entries.size
                        ),
                        icon = {
                            Icon(
                                imageVector = if (mode == RegisterSubMode.STUDENT_LIST) Icons.Rounded.Groups else Icons.Rounded.EditNote,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("register_mode_${mode.name.lowercase()}")
                    ) {
                        Text(
                            text = if (mode == RegisterSubMode.STUDENT_LIST) strings.modeStudentList else strings.modeBatchEntry,
                            maxLines = 1
                        )
                    }
                }
            }

            if (isAdmin) {
                FilledTonalButton(
                    onClick = onOpenFieldManager,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("register_open_schema_button")
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.subjectsAndExamsBtn.substringBefore(" "))
                }
            }
            if (canOpenPromotion) {
                FilledTonalButton(
                    onClick = onOpenPromotionManager,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("register_open_promotion_button")
                ) {
                    Icon(Icons.Rounded.SwapVert, contentDescription = strings.menuPromotionRolls, modifier = Modifier.size(16.dp))
                }
            }
        }

        if (subMode == RegisterSubMode.BATCH_UPDATE) {
            BatchEntryScreen(
                studentsState = studentsState,
                subjects = subjects,
                examConfigs = examConfigs,
                teacherProfile = teacherProfile,
                selectedYear = selectedYear,
                isAdmin = isAdmin,
                canEditProfiles = canEditProfiles,
                canEditMarks = canEditMarks,
                isExamMarksModuleEnabled = isExamMarksModuleEnabled,
                isSaving = isSaving,
                isMarksArchiveLocked = isMarksArchiveLocked,
                archiveLockMessage = archiveLockMessage,
                initialClass = initialBatchClass,
                initialSubjectId = initialBatchSubjectId,
                initialBatchMode = initialBatchModeEnum,
                initialBatchDraftJson = initialBatchDraftJson,
                onSaveBatchDraft = onSaveBatchDraft,
                onClearBatchDraft = onClearBatchDraft,
                onBatchInputActivity = onBatchInputActivity,
                onSaveBatch = onSaveBatch,
                onSaveExamConfigs = onSaveExamConfigs,
                onRegainUnlinkedMarksToSubject = onRegainUnlinkedMarksToSubject,
                onOpenStudentProfile = onStudentClick,
                onAddStudent = onAddStudent,
                onOpenFieldManager = onOpenFieldManager,
                modifier = Modifier.weight(1f)
            )
            return
        }

        val listControlsHeader: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(strings.pathSearchHint) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("register_search_input")
                )

                ClassFilterRow(
                    selectedClass = selectedClassFilter,
                    onClassSelected = onClassFilterChange
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RegisterQuickFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = quickFilter == filter,
                            onClick = { onQuickFilterChange(filter) },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("quick_filter_${filter.name.lowercase()}")
                        )
                    }
                }

                if (availableFieldFilterOptions.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                OutlinedButton(
                                    onClick = { showFieldFilterMenu = true },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("register_field_filter_button")
                                ) {
                                    Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = fieldFilter?.displayLabel ?: strings.fieldFilterTitle,
                                        maxLines = 1
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                DropdownMenu(
                                    expanded = showFieldFilterMenu,
                                    onDismissRequest = { showFieldFilterMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("All Fields (No Skill Filter)") },
                                        onClick = {
                                            showFieldFilterMenu = false
                                            onFieldFilterChange(null)
                                        }
                                    )
                                    availableFieldFilterOptions.forEach { option ->
                                        val isCurrent = fieldFilter?.uniqueKey() == option.uniqueKey()
                                        DropdownMenuItem(
                                            text = { Text(option.displayLabel) },
                                            leadingIcon = {
                                                if (isCurrent) {
                                                    Icon(Icons.Rounded.Check, contentDescription = null)
                                                }
                                            },
                                            onClick = {
                                                showFieldFilterMenu = false
                                                onFieldFilterChange(
                                                    option.copy(
                                                        matchMode = fieldFilter?.matchMode ?: FieldFilterMatchMode.ABLE
                                                    )
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                            if (fieldFilter != null) {
                                IconButton(
                                    onClick = { onFieldFilterChange(null) },
                                    modifier = Modifier.testTag("register_clear_field_filter_button")
                                ) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Clear Field Filter")
                                }
                            }
                        }

                        if (fieldFilter != null) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FieldFilterMatchMode.entries.forEach { mode ->
                                    val selected = fieldFilter.matchMode == mode
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onFieldFilterChange(fieldFilter.copy(matchMode = mode)) },
                                        label = {
                                            Text(
                                                if (currentLanguage == AppLanguage.BN) mode.labelBn else mode.labelEn
                                            )
                                        },
                                        modifier = Modifier.testTag("field_filter_mode_${mode.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }

                if (studentsState is UiState.Success && filteredStudents.isNotEmpty()) {
                    Text(
                        text = "Showing ${filteredStudents.size} of ${studentsState.data.size} ${strings.studentsCountWord} ($selectedYear)",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        val showScrollTop by remember {
            derivedStateOf { listState.firstVisibleItemIndex > 0 }
        }

        val subjectsByClass = remember(subjects) {
            ClassLevels.ALL.associateWith { cls -> subjects.filter { it.appliesToClass(cls) } }
        }
        val cardStatsByStudentKey by produceState(
            initialValue = emptyMap<String, StudentCardStats>(),
            filteredStudents,
            subjectsByClass,
            customFields
        ) {
            value = withContext(Dispatchers.Default) {
                filteredStudents.associate { stu ->
                    val clsSubjects = subjectsByClass[stu.classLevel] ?: subjects.filter { it.appliesToClass(stu.classLevel) }
                    val (filled, total) = stu.filledFieldProgress(customFields, clsSubjects)
                    val key = stu.id.ifBlank { "${stu.classLevel}_${stu.rollNumber}_${stu.primaryName()}" }
                    key to StudentCardStats(
                        filledCount = filled,
                        totalCount = total,
                        commentsCount = stu.sectorCommentsCount(),
                        attendancePct = stu.attendancePercentage(),
                        perfScore = stu.overallPerformanceScore(clsSubjects)
                    )
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isSplitTablet = maxWidth >= 600.dp

            if (isSplitTablet) {
                val selectedPreviewStudent = remember(filteredStudents, selectedPreviewStudentId) {
                    filteredStudents.firstOrNull { it.id == selectedPreviewStudentId } ?: filteredStudents.firstOrNull()
                }
                Row(modifier = Modifier.fillMaxSize()) {
                    // Left Pane: Search + Filters + Scrollable Student List
                    Box(
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight()
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 12.dp,
                                top = 4.dp,
                                bottom = 88.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item(key = "student_list_filters_header") {
                                listControlsHeader()
                            }

                            when (studentsState) {
                                is UiState.Loading -> {
                                    item(key = "student_list_loading") {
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
                                    item(key = "student_list_error") {
                                        Surface(
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.padding(12.dp)
                                        ) {
                                            Text(
                                                text = studentsState.message,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.padding(16.dp)
                                            )
                                        }
                                    }
                                }

                                is UiState.Success -> {
                                    val hasFilter = searchQuery.isNotBlank() ||
                                        selectedClassFilter != null ||
                                        quickFilter != RegisterQuickFilter.ALL ||
                                        fieldFilter != null
                                    if (filteredStudents.isEmpty()) {
                                        item(key = "student_list_empty") {
                                            EmptyRegisterState(
                                                academicYear = selectedYear,
                                                hasActiveFilter = hasFilter,
                                                isAdmin = canEditProfiles,
                                                onAddStudent = onAddStudent,
                                                onClearFilters = {
                                                    onSearchQueryChange("")
                                                    onClassFilterChange(null)
                                                    onQuickFilterChange(RegisterQuickFilter.ALL)
                                                    onFieldFilterChange(null)
                                                }
                                            )
                                        }
                                    } else {
                                        itemsIndexed(
                                            items = filteredStudents,
                                            key = { idx, stu -> "reg_split_card_${idx}_${stu.id}" },
                                            contentType = { _, _ -> "student_card" }
                                        ) { _, student ->
                                            val isSelected = selectedPreviewStudent?.id == student.id
                                            val statsKey = student.id.ifBlank { "${student.classLevel}_${student.rollNumber}_${student.primaryName()}" }
                                            Surface(
                                                shape = RoundedCornerShape(20.dp),
                                                border = if (isSelected) {
                                                    BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                                } else null,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                StudentListCard(
                                                    student = student,
                                                    subjects = subjects,
                                                    customFields = customFields,
                                                    schoolId = schoolId,
                                                    onClick = { selectedPreviewStudentId = student.id },
                                                    precomputedStats = cardStatsByStudentKey[statsKey]
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    VerticalDivider()

                    // Right Pane: Live Selected Student Detail Preview
                    Box(
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight()
                            .testTag("register_tablet_detail_pane")
                    ) {
                        if (selectedPreviewStudent == null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (currentLanguage == AppLanguage.BN) {
                                        "বাম দিক থেকে একজন শিক্ষার্থী নির্বাচন করুন"
                                    } else {
                                        "Select a student on the left to inspect details"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            RegisterTabletDetailPreviewPane(
                                student = selectedPreviewStudent,
                                schoolId = schoolId,
                                subjects = subjects,
                                isBangla = currentLanguage == AppLanguage.BN,
                                onOpenFullProfile = { onStudentClick(selectedPreviewStudent) }
                            )
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 88.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "student_list_filters_header") {
                            listControlsHeader()
                        }

                        when (studentsState) {
                            is UiState.Loading -> {
                                item(key = "student_list_loading") {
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
                                item(key = "student_list_error") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            shape = RoundedCornerShape(16.dp)
                                        ) {
                                            Text(
                                                text = studentsState.message,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.padding(16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            is UiState.Success -> {
                                val hasFilter = searchQuery.isNotBlank() ||
                                    selectedClassFilter != null ||
                                    quickFilter != RegisterQuickFilter.ALL ||
                                    fieldFilter != null

                                if (filteredStudents.isEmpty()) {
                                    item(key = "student_list_empty") {
                                        EmptyRegisterState(
                                            academicYear = selectedYear,
                                            hasActiveFilter = hasFilter,
                                            isAdmin = canEditProfiles,
                                            onAddStudent = onAddStudent,
                                            onClearFilters = {
                                                onSearchQueryChange("")
                                                onClassFilterChange(null)
                                                onQuickFilterChange(RegisterQuickFilter.ALL)
                                                onFieldFilterChange(null)
                                            }
                                        )
                                    }
                                } else {
                                    itemsIndexed(
                                        items = filteredStudents,
                                        key = { idx, stu -> "reg_card_${idx}_${stu.id}" },
                                        contentType = { _, _ -> "student_card" }
                                    ) { _, student ->
                                        val statsKey = student.id.ifBlank { "${student.classLevel}_${student.rollNumber}_${student.primaryName()}" }
                                        StudentListCard(
                                            student = student,
                                            subjects = subjects,
                                            customFields = customFields,
                                            schoolId = schoolId,
                                            onClick = { onStudentClick(student) },
                                            precomputedStats = cardStatsByStudentKey[statsKey]
                                        )
                                    }
                                }
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showScrollTop,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 8.dp, end = 16.dp)
                    ) {
                        SmallFloatingActionButton(
                            onClick = { scope.launch { runCatching { listState.animateScrollToItem(0) } } },
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.testTag("register_scroll_to_filters_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Scroll up to search and filters"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RegisterTabletDetailPreviewPane(
    student: StudentRecord,
    schoolId: String,
    subjects: List<SubjectDefinition>,
    isBangla: Boolean,
    onOpenFullProfile: () -> Unit
) {
    val context = LocalContext.current
    val isLiteMode = LocalLiteMode.current
    val effectiveSchoolId = schoolId.ifBlank { "default" }
    var thumbBitmap by remember(effectiveSchoolId, student.id, student.photoBase64, isLiteMode) {
        mutableStateOf<ImageBitmap?>(
            if (isLiteMode) null else LocalPhotoStore.getCachedStudentThumbnail(effectiveSchoolId, student, maxDimPx = 300)
        )
    }
    LaunchedEffect(effectiveSchoolId, student.id, student.photoBase64, isLiteMode) {
        if (!isLiteMode && thumbBitmap == null) {
            thumbBitmap = LocalPhotoStore.loadStudentThumbnailAsync(
                context = context,
                schoolId = effectiveSchoolId,
                student = student,
                maxDimPx = 300
            )
        }
    }
    val clsSubjects = remember(subjects, student.classLevel) {
        subjects.filter { it.appliesToClass(student.classLevel) }
    }
    val attendancePct = remember(student) { student.attendancePercentage() }
    val perfScore = remember(student, clsSubjects) { student.overallPerformanceScore(clsSubjects) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (thumbBitmap != null) {
                        Image(
                            bitmap = thumbBitmap!!,
                            contentDescription = "${student.primaryName()} photo",
                            modifier = Modifier
                                .size(width = 72.dp, height = 90.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = student.rollNumber.ifBlank { "—" },
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (student.uniqueStudentId.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "ID: ${student.uniqueStudentId}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = student.primaryName(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (student.secondaryName().isNotBlank()) {
                            Text(
                                text = student.secondaryName(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${student.classLevel} • Roll ${student.rollNumber} • ${student.shiftLabel()} (${student.academicYear})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = if (isBangla) "উপস্থিতি" else "Attendance",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = if (student.totalSchoolDays > 0) "$attendancePct% (${student.daysPresent}/${student.totalSchoolDays})" else "—",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = if (isBangla) "সার্বিক গড়" else "Overall Score",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = if (perfScore > 0) "$perfScore%" else "—",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = if (isBangla) "উত্তীর্ণ স্থিতি" else "Promotion",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = student.promotionStatus.ifBlank { "—" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                HorizontalDivider()

                @Composable
                fun DetailLine(label: String, value: String) {
                    if (value.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                DetailLine(if (isBangla) "জন্ম তারিখ" else "Date of Birth", student.dateOfBirth)
                DetailLine(if (isBangla) "জন্ম নিবন্ধন (BRN)" else "Birth Reg (BRN)", student.customValue("cf_govt_brn"))
                DetailLine(if (isBangla) "পিতার নাম" else "Father's Name", student.fatherNameEn)
                DetailLine(if (isBangla) "মাতার নাম" else "Mother's Name", student.motherNameEn)
                DetailLine(if (isBangla) "অভিভাবকের মোবাইল" else "Guardian Phone", student.guardianPhone)
                DetailLine(
                    if (isBangla) "উপবৃত্তি MFS" else "Stipend MFS",
                    listOf(student.customValue("cf_govt_mfs_provider"), student.customValue("cf_govt_mfs_number"))
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                )
                DetailLine(if (isBangla) "ঠিকানা" else "Address", student.effectiveAddress())
                DetailLine(if (isBangla) "সার্বিক মন্তব্য" else "Overview", student.overviewComment())

                Button(
                    onClick = onOpenFullProfile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("register_tablet_open_profile_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBangla) "পূর্ণ প্রোফাইল ও মার্কশীট খুলুন" else "Open Full Profile & Marksheet")
                }
            }
        }
    }
}
