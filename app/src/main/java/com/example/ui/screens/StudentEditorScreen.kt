package com.example.ui.screens

import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Comment
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pentagon
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomFieldDef
import com.example.data.model.EditorSectionTab
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.data.model.SubjectFieldDef
import com.example.ui.components.ChangeImpactConfirmDialog
import com.example.ui.components.ChangeImpactItem
import com.example.ui.components.CoachingScorecardBars
import com.example.ui.components.ImpactSeverity
import com.example.ui.components.RadarAxisMetric
import com.example.ui.components.computeCustomFieldImpacts
import com.example.ui.components.computeSubjectFieldImpacts
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.LocalPhotoStore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentEditorScreen(
    schoolId: String = "",
    initialStudent: StudentRecord,
    allStudents: List<StudentRecord>,
    subjects: List<SubjectDefinition>,
    customFields: List<CustomFieldDef>,
    isSaving: Boolean,
    onSelectOtherStudent: (StudentRecord) -> Unit,
    onExportStudent: (StudentRecord) -> Unit,
    onSave: (StudentRecord, ByteArray?) -> Unit,
    onDelete: (StudentRecord) -> Unit,
    hasAdminPasswordSet: Boolean = true,
    onVerifyAdminPassword: ((String) -> Boolean)? = null,
    onSaveSubject: (SubjectDefinition) -> Unit,
    onDeleteSubject: (SubjectDefinition) -> Unit,
    onAddSubjectField: (SubjectDefinition, String, String, Long) -> Unit,
    onUpdateSubjectField: (SubjectDefinition, SubjectFieldDef) -> Unit,
    onDeleteSubjectField: (SubjectDefinition, String) -> Unit,
    onSaveCustomField: (CustomFieldDef) -> Unit,
    onDeleteCustomField: (CustomFieldDef) -> Unit,
    onUploadPhotoToDrive: (StudentRecord, ByteArray) -> Unit = { _, _ -> },
    onDeleteStudentPhoto: (StudentRecord, onDone: () -> Unit) -> Unit = { _, done -> done() },
    customDropdownOptions: Map<String, List<String>> = emptyMap(),
    isAdmin: Boolean = true,
    canEditProfile: Boolean = isAdmin,
    offlineScannerEnabled: Boolean = true,
    onAddCustomDropdownOption: (fieldId: String, label: String, newOption: String) -> Unit = { _, _, _ -> },
    onOpenQrInPortalBrowser: (url: String, updatedStudent: StudentRecord) -> Unit = { _, _ -> },
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BN
    var draft by remember(initialStudent.id) { mutableStateOf(initialStudent) }
    var pendingPhotoBase64 by remember(initialStudent.id) { mutableStateOf<String?>(null) }
    var pendingPhotoDeleted by remember(initialStudent.id) { mutableStateOf(false) }
    var activeTab by rememberSaveable { mutableStateOf(EditorSectionTab.FIXED) }
    var expandAllDetails by rememberSaveable { mutableStateOf(false) }
    var showRadarPreview by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    // Inline schema creation/edit dialogs
    var showSubjectDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<SubjectDefinition?>(null) }
    var addingFieldForSubject by remember { mutableStateOf<SubjectDefinition?>(null) }
    var editingSubjectField by remember { mutableStateOf<Pair<SubjectDefinition, SubjectFieldDef>?>(null) }
    var showCustomFieldDialog by remember { mutableStateOf(false) }
    var editingCustomField by remember { mutableStateOf<CustomFieldDef?>(null) }

    var pendingImpactTitle by remember { mutableStateOf("") }
    var pendingImpactSubtitle by remember { mutableStateOf("") }
    var pendingImpactConfirmLabel by remember { mutableStateOf("") }
    var pendingImpacts by remember { mutableStateOf<List<ChangeImpactItem>>(emptyList()) }
    var pendingImpactAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun confirmWithImpact(
        title: String,
        subtitle: String,
        confirmLabel: String,
        impacts: List<ChangeImpactItem>,
        action: () -> Unit
    ) {
        if (impacts.isEmpty()) {
            action()
        } else {
            pendingImpactTitle = title
            pendingImpactSubtitle = subtitle
            pendingImpactConfirmLabel = confirmLabel
            pendingImpacts = impacts
            pendingImpactAction = action
        }
    }

    val scrollState = rememberScrollState()

    LaunchedEffect(activeTab) {
        scrollState.scrollTo(0)
    }

    val isExisting = draft.id.isNotBlank()
    val currentIndex = remember(initialStudent.id, allStudents) {
        allStudents.indexOfFirst { it.id == initialStudent.id }
    }
    val prevStudent = if (currentIndex > 0) allStudents[currentIndex - 1] else null
    val nextStudent = if (currentIndex in 0 until allStudents.lastIndex) allStudents[currentIndex + 1] else null
    val (filledCount, totalCount) = draft.filledFieldProgress(customFields, subjects)
    val commentsCount = draft.sectorCommentsCount()
    val perfScore = draft.overallPerformanceScore(subjects)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (isExisting) {
                                draft.primaryName().ifBlank { "Edit Student" }
                            } else {
                                "Enroll New Student"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${draft.classLevel} • Roll ${draft.rollNumber.ifBlank { "—" }} • $filledCount/$totalCount • $commentsCount notes",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("editor_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onExportStudent(draft) },
                        modifier = Modifier.testTag("editor_export_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Export or share student report")
                    }
                    if (isExisting) {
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
                        if (isAdmin) {
                            IconButton(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier.testTag("editor_delete_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Delete student",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (validationError != null) {
                        Text(
                            text = validationError ?: "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Button(
                        onClick = {
                            when {
                                draft.studentNameBn.isBlank() -> {
                                    validationError = "Student Name (Bangla / বাংলা নাম) is required."
                                    activeTab = EditorSectionTab.FIXED
                                }
                                draft.rollNumber.isBlank() -> {
                                    validationError = "Roll Number is required."
                                    activeTab = EditorSectionTab.YEARLY
                                }
                                draft.classLevel.isBlank() -> {
                                    validationError = "Class Name is required."
                                    activeTab = EditorSectionTab.YEARLY
                                }
                                else -> {
                                    validationError = null
                                    val performSave: () -> Unit = {
                                        if (schoolId.isNotBlank()) {
                                            if (pendingPhotoDeleted) {
                                                LocalPhotoStore.deleteStudentPhoto(context, schoolId, draft)
                                                onDeleteStudentPhoto(draft) {}
                                                onSave(draft.copy(photoBase64 = "", drivePhotoFileId = "", drivePhotoAccountEmail = ""), null)
                                            } else if (!pendingPhotoBase64.isNullOrBlank()) {
                                                val b64 = pendingPhotoBase64!!
                                                LocalPhotoStore.saveStudentPhotoBase64(context, schoolId, draft, b64)
                                                val bytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()
                                                onSave(draft.copy(photoBase64 = ""), bytes)
                                                if (bytes != null && bytes.isNotEmpty() && draft.id.isNotBlank()) {
                                                    onUploadPhotoToDrive(draft, bytes)
                                                }
                                            } else {
                                                val unsyncedBytes = if (draft.drivePhotoFileId.isBlank()) {
                                                    LocalPhotoStore.loadStudentPhotoBytes(context, schoolId, draft)
                                                } else null
                                                onSave(draft, unsyncedBytes)
                                            }
                                        } else {
                                            onSave(draft, null)
                                        }
                                    }

                                    val saveImpacts = buildList {
                                        val classChanged = isExisting && !draft.classLevel.equals(initialStudent.classLevel, ignoreCase = true)
                                        if (classChanged) {
                                            add(
                                                ChangeImpactItem(
                                                    title = if (isBn) {
                                                        "শ্রেণি পরিবর্তন (${initialStudent.classLevel} → ${draft.classLevel})"
                                                    } else {
                                                        "Class Change (${initialStudent.classLevel} → ${draft.classLevel})"
                                                    },
                                                    detail = if (isBn) {
                                                        "উভয় শ্রেণির তালিকা, উপস্থিতি খাতা, মার্কশিটের বিষয় এবং মেধাক্রম আপডেট হবে।"
                                                    } else {
                                                        "Updates attendance roster, class subjects, marksheet columns & merit ranks in both classes."
                                                    },
                                                    severity = ImpactSeverity.HIGH
                                                )
                                            )
                                        }
                                        val duplicateRollOther = allStudents.firstOrNull { other ->
                                            other.id != draft.id &&
                                                other.classLevel.equals(draft.classLevel, ignoreCase = true) &&
                                                other.rollNumber.trim().equals(draft.rollNumber.trim(), ignoreCase = true)
                                        }
                                        if (duplicateRollOther != null) {
                                            add(
                                                ChangeImpactItem(
                                                    title = if (isBn) {
                                                        "একই রোল নম্বর (${draft.rollNumber}) ইতিমধ্যে আছে!"
                                                    } else {
                                                        "Duplicate Roll ${draft.rollNumber} in ${draft.classLevel}"
                                                    },
                                                    detail = if (isBn) {
                                                        "${draft.classLevel}-এ '${duplicateRollOther.primaryName()}'-এর রোলও ${draft.rollNumber} — মেধাক্রম/ব্যাচ তালিকায় ২ জন একসাথে দেখাতে পারে।"
                                                    } else {
                                                        "'${duplicateRollOther.primaryName()}' in ${draft.classLevel} already uses Roll ${draft.rollNumber}."
                                                    },
                                                    severity = ImpactSeverity.WARNING
                                                )
                                            )
                                        }
                                    }

                                    confirmWithImpact(
                                        title = if (isBn) "সতর্কবার্তা: অন্য জায়গাতেও পরিবর্তন হবে" else "Warning: Additional Changes",
                                        subtitle = if (isBn) "এই তথ্য সেভ করলে নিচের পরিবর্তনগুলো ঘটবে:" else "Saving this profile will also cause these changes:",
                                        confirmLabel = if (isBn) "নিশ্চিত ও সেভ করুন" else "Confirm & Save",
                                        impacts = saveImpacts,
                                        action = performSave
                                    )
                                }
                            }
                        },
                        enabled = !isSaving && canEditProfile,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_student_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Saving Student…")
                        } else {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isExisting) "Save Changes ($filledCount/$totalCount)" else "Save Student to Register")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LinearProgressIndicator(
                progress = { (filledCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )

            ScrollableTabRow(
                selectedTabIndex = activeTab.index,
                edgePadding = 12.dp,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                EditorSectionTab.entries.forEach { tab ->
                    Tab(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        text = {
                            Text(
                                text = tab.shortTitle,
                                fontWeight = if (activeTab == tab) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.testTag("editor_tab_${tab.index}")
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = expandAllDetails,
                        onClick = { expandAllDetails = !expandAllDetails },
                        leadingIcon = {
                            Icon(Icons.AutoMirrored.Rounded.Comment, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(if (expandAllDetails) "Hide Empty Details" else "All Field Details") },
                        modifier = Modifier.testTag("toggle_all_details_chip")
                    )
                    FilterChip(
                        selected = showRadarPreview,
                        onClick = { showRadarPreview = !showRadarPreview },
                        leadingIcon = {
                            Icon(Icons.Rounded.Pentagon, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("5-Angle Graph ($perfScore%)") },
                        modifier = Modifier.testTag("toggle_student_radar_chip")
                    )
                }

                AnimatedVisibility(visible = showRadarPreview) {
                    val radarAxes = remember(draft, subjects) {
                        buildStudentRadarAxes(draft, subjects)
                    }
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "5-Metric Coaching Scorecard",
                                style = MaterialTheme.typography.titleMedium
                            )
                            CoachingScorecardBars(axes = radarAxes)
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(
                            text = activeTab.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = activeTab.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }

                when (activeTab) {
                    EditorSectionTab.FIXED -> FixedCoreSectionFields(
                        student = draft,
                        expandAllDetails = expandAllDetails,
                        schoolId = schoolId,
                        customFields = customFields,
                        customDropdownOptions = customDropdownOptions,
                        isAdmin = isAdmin,
                        canEditProfile = canEditProfile,
                        offlineScannerEnabled = offlineScannerEnabled,
                        onAddCustomDropdownOption = onAddCustomDropdownOption,
                        pendingPhotoBase64 = pendingPhotoBase64,
                        pendingPhotoDeleted = pendingPhotoDeleted,
                        onPhotoChanged = { b64, deleted ->
                            pendingPhotoBase64 = b64
                            pendingPhotoDeleted = deleted
                        },
                        onOpenQrInPortalBrowser = { qrUrl, updatedStudent ->
                            draft = updatedStudent
                            onOpenQrInPortalBrowser(qrUrl, updatedStudent)
                        },
                        onChange = { draft = it }
                    )

                    EditorSectionTab.YEARLY -> YearlySectionFields(
                        student = draft,
                        expandAllDetails = expandAllDetails,
                        onChange = { draft = it }
                    )

                    EditorSectionTab.SUBJECTS -> SubjectsSectionFields(
                        student = draft,
                        subjects = subjects,
                        expandAllDetails = expandAllDetails,
                        isAdmin = isAdmin,
                        onChange = { draft = it },
                        onRequestAddSubject = { if (isAdmin) showSubjectDialog = true },
                        onRequestEditSubject = { if (isAdmin) editingSubject = it },
                        onRequestDeleteSubject = { sub ->
                            val covered = sub.coveredClasses()
                            val affectedStudents = allStudents.count { stu ->
                                covered.any { it.equals(stu.classLevel, ignoreCase = true) }
                            }
                            val savedStudents = allStudents.count { stu ->
                                covered.any { it.equals(stu.classLevel, ignoreCase = true) } &&
                                    sub.fields.any { stu.subjectValue(sub.id, it.fieldId).isNotBlank() }
                            }
                            confirmWithImpact(
                                title = if (isBn) "সতর্কবার্তা: '${sub.name}' ডিলিট প্রভাব" else "Warning: Deleting '${sub.name}' Effects",
                                subtitle = if (isBn) "এটি ডিলিট করলে অন্যান্য শ্রেণি/শিক্ষার্থীতে যা ঘটবে:" else "Deleting this subject affects other students/classes:",
                                confirmLabel = if (isBn) "বিষয় ডিলিট করুন" else "Delete Subject",
                                impacts = buildList {
                                    add(
                                        ChangeImpactItem(
                                            title = if (isBn) "প্রভাবিত শ্রেণি: ${covered.joinToString(", ")}" else "Affects Classes: ${covered.joinToString(", ")}",
                                            detail = if (isBn) "$affectedStudents জন শিক্ষার্থীর প্রোফাইল থেকে বিষয়টি সরে যাবে।" else "Removes '${sub.name}' from $affectedStudents student(s).",
                                            severity = ImpactSeverity.HIGH
                                        )
                                    )
                                    if (savedStudents > 0) {
                                        add(
                                            ChangeImpactItem(
                                                title = if (isBn) "$savedStudents জন শিক্ষার্থীর সংরক্ষিত তথ্য লুকিয়ে যাবে" else "$savedStudents student(s) have saved assessments",
                                                detail = if (isBn) "তাদের অ্যাসেসমেন্ট মান ও চার্ট স্কোর আর দেখাবে না।" else "Existing assessment scores & radar chart points will hide.",
                                                severity = ImpactSeverity.HIGH
                                            )
                                        )
                                    }
                                }
                            ) {
                                onDeleteSubject(sub)
                            }
                        },
                        onRequestAddSubjectField = { addingFieldForSubject = it },
                        onRequestEditSubjectField = { sub, f -> editingSubjectField = sub to f },
                        onRequestDeleteSubjectField = { sub, fieldId ->
                            val targetField = sub.fields.firstOrNull { it.fieldId == fieldId }
                            val impacts = computeSubjectFieldImpacts(
                                subject = sub,
                                activeClass = draft.classLevel,
                                actionLabelEn = "Deleting field '${targetField?.label ?: fieldId}'",
                                actionLabelBn = "'${targetField?.label ?: fieldId}' ফিল্ড মুছে ফেলা",
                                targetField = targetField,
                                allStudents = allStudents,
                                isBn = isBn,
                                includeSameClassStudentsNote = true
                            )
                            confirmWithImpact(
                                title = if (isBn) "সতর্কবার্তা: ফিল্ড মুছলে যা যা প্রভাব পড়বে" else "Warning: Deleting Field Effects",
                                subtitle = if (isBn) "এই পরিবর্তনে নিচের শিক্ষার্থী ও শ্রেণি প্রভাবিত হবে:" else "Deleting this field also affects:",
                                confirmLabel = if (isBn) "ফিল্ড মুছুন" else "Delete Field",
                                impacts = impacts
                            ) {
                                onDeleteSubjectField(sub, fieldId)
                            }
                        }
                    )

                    EditorSectionTab.CUSTOM -> FlexibleCategorySectionFields(
                        student = draft,
                        customFields = customFields,
                        expandAllDetails = expandAllDetails,
                        customDropdownOptions = customDropdownOptions,
                        isAdmin = isAdmin,
                        onAddCustomDropdownOption = onAddCustomDropdownOption,
                        onChange = { draft = it },
                        onRequestAddCustomField = { showCustomFieldDialog = true },
                        onRequestEditCustomField = { editingCustomField = it },
                        onRequestDeleteCustomField = { cf ->
                            val delImpacts = computeCustomFieldImpacts(
                                field = cf,
                                actionLabelEn = "Deleting school-wide field",
                                actionLabelBn = "স্কুল-ব্যাপী ফিল্ড ডিলিট",
                                allStudents = allStudents,
                                isBn = isBn
                            )
                            confirmWithImpact(
                                title = if (isBn) "সতর্কবার্তা: '${cf.label}' ডিলিট প্রভাব" else "Warning: Deleting '${cf.label}' Effects",
                                subtitle = if (isBn) "এটি ডিলিট করলে সব শ্রেণিতে নিচের পরিবর্তন ঘটবে:" else "Deleting this category field affects all classes:",
                                confirmLabel = if (isBn) "ডিলিট করুন" else "Delete Field",
                                impacts = delImpacts
                            ) {
                                onDeleteCustomField(cf)
                            }
                        }
                    )
                }

                Spacer(Modifier.height(240.dp))
            }
        }
    }

    if (showDeleteConfirm) {
        var deletePassword by remember { mutableStateOf("") }
        var deletePasswordError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Admin Password Required") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Remove ${draft.primaryName()} (Roll ${draft.rollNumber}) from your ${draft.academicYear} register? This cannot be undone."
                    )
                    if (!hasAdminPasswordSet) {
                        Text(
                            text = "No Admin password is set yet. Please set an Admin password in School Settings before deleting student profiles.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        OutlinedTextField(
                            value = deletePassword,
                            onValueChange = {
                                deletePassword = it
                                deletePasswordError = null
                            },
                            label = { Text("Enter Admin Password") },
                            singleLine = true,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            isError = deletePasswordError != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("delete_student_admin_password_input")
                        )
                        deletePasswordError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = hasAdminPasswordSet,
                    onClick = {
                        when {
                            !hasAdminPasswordSet -> {
                                deletePasswordError = "Set an Admin password in School Settings first."
                            }
                            deletePassword.isBlank() -> {
                                deletePasswordError = "Enter the School Admin password."
                            }
                            onVerifyAdminPassword != null && !onVerifyAdminPassword(deletePassword) -> {
                                deletePasswordError = "Incorrect Admin password. Student profile was not deleted."
                            }
                            else -> {
                                showDeleteConfirm = false
                                onDelete(draft)
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_delete_student_button")
                ) {
                    Text("Verify & Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showSubjectDialog || editingSubject != null) {
        val prevSub = editingSubject
        SubjectFormDialog(
            initial = prevSub,
            defaultGradeScope = draft.classLevel,
            onDismiss = {
                showSubjectDialog = false
                editingSubject = null
            },
            onSave = { subject ->
                showSubjectDialog = false
                editingSubject = null
                val covered = subject.coveredClasses()
                val affectedCount = allStudents.count { stu ->
                    covered.any { it.equals(stu.classLevel, ignoreCase = true) }
                }
                val otherClasses = covered.filterNot { it.equals(draft.classLevel, ignoreCase = true) }
                val impacts = buildList {
                    if (otherClasses.isNotEmpty() || affectedCount > 1) {
                        add(
                            ChangeImpactItem(
                                title = if (isBn) {
                                    if (otherClasses.isNotEmpty()) "একাধিক শ্রেণিতে প্রভাব (${covered.size}টি)" else "${draft.classLevel}-এর সকল শিক্ষার্থী ($affectedCount জন)"
                                } else {
                                    if (otherClasses.isNotEmpty()) "Applies to ${covered.size} Classes" else "Applies to All $affectedCount Student(s) in ${draft.classLevel}"
                                },
                                detail = if (isBn) {
                                    "এটি শুধুমাত্র ${draft.primaryName()}-এ নয়, ${covered.joinToString(", ")} শ্রেণির $affectedCount জন শিক্ষার্থীর জন্য কার্যকর হবে।"
                                } else {
                                    "Not just for ${draft.primaryName()} — updates ${covered.joinToString(", ")} ($affectedCount student(s))."
                                },
                                severity = if (otherClasses.isNotEmpty()) ImpactSeverity.HIGH else ImpactSeverity.WARNING
                            )
                        )
                    }
                    if (prevSub != null && prevSub.gradeScope != subject.gradeScope) {
                        val removed = prevSub.coveredClasses().filterNot { c -> covered.any { it.equals(c, ignoreCase = true) } }
                        if (removed.isNotEmpty()) {
                            add(
                                ChangeImpactItem(
                                    title = if (isBn) "বাদ পড়া শ্রেণি: ${removed.joinToString(", ")}" else "Removed from: ${removed.joinToString(", ")}",
                                    detail = if (isBn) "এই শ্রেণিগুলোর শিক্ষার্থীদের প্রোফাইল থেকে বিষয়টি সরে যাবে।" else "Removes subject from student profiles in those class(es).",
                                    severity = ImpactSeverity.HIGH
                                )
                            )
                        }
                    }
                }
                confirmWithImpact(
                    title = if (isBn) "সতর্কবার্তা: বিষয় পরিবর্তনে অন্যদের ওপর প্রভাব" else "Warning: Subject Affects Other Students/Classes",
                    subtitle = if (isBn) "এই বিষয়টি সেভ করলে নিচের পরিবর্তনগুলো হবে:" else "Saving this subject will also apply to:",
                    confirmLabel = if (isBn) "নিশ্চিত ও সেভ করুন" else "Confirm & Save",
                    impacts = impacts
                ) {
                    onSaveSubject(subject)
                }
            }
        )
    }

    val subForField = addingFieldForSubject
    if (subForField != null) {
        SubjectFieldFormDialog(
            subjectName = subForField.name,
            initial = null,
            onDismiss = { addingFieldForSubject = null },
            onSave = { label, type, maxMarks ->
                addingFieldForSubject = null
                val impacts = computeSubjectFieldImpacts(
                    subject = subForField,
                    activeClass = draft.classLevel,
                    actionLabelEn = "Adding field '$label'",
                    actionLabelBn = "নতুন ফিল্ড '$label' যোগ",
                    targetField = null,
                    allStudents = allStudents,
                    isBn = isBn,
                    includeSameClassStudentsNote = true
                )
                confirmWithImpact(
                    title = if (isBn) "সতর্কবার্তা: সকল শিক্ষার্থী/শ্রেণিতে যোগ হবে" else "Warning: Field Adds to Class / Other Classes",
                    subtitle = if (isBn) "এই ফিল্ডটি যোগ করলে নিচের জায়গাতেও পরিবর্তন হবে:" else "Adding '$label' to '${subForField.name}' also affects:",
                    confirmLabel = if (isBn) "নিশ্চিত ও যোগ করুন" else "Confirm & Add",
                    impacts = impacts
                ) {
                    onAddSubjectField(subForField, label, type, maxMarks)
                }
            }
        )
    }

    val editSubField = editingSubjectField
    if (editSubField != null) {
        SubjectFieldFormDialog(
            subjectName = editSubField.first.name,
            initial = editSubField.second,
            onDismiss = { editingSubjectField = null },
            onSave = { label, type, maxMarks ->
                val sub = editSubField.first
                val oldField = editSubField.second
                editingSubjectField = null
                val impacts = computeSubjectFieldImpacts(
                    subject = sub,
                    activeClass = draft.classLevel,
                    actionLabelEn = "Editing field '${oldField.label}'",
                    actionLabelBn = "'${oldField.label}' ফিল্ড এডিট",
                    targetField = oldField,
                    allStudents = allStudents,
                    isBn = isBn,
                    includeSameClassStudentsNote = true
                )
                confirmWithImpact(
                    title = if (isBn) "সতর্কবার্তা: ফিল্ড পরিবর্তনে প্রভাব" else "Warning: Field Update Effects",
                    subtitle = if (isBn) "এই পরিবর্তনে নিচের জায়গাগুলোতেও পরিবর্তন হবে:" else "Updating this field also affects:",
                    confirmLabel = if (isBn) "নিশ্চিত ও সেভ করুন" else "Confirm & Save",
                    impacts = impacts
                ) {
                    onUpdateSubjectField(
                        sub,
                        oldField.copy(label = label, fieldType = type, maxMarks = maxMarks)
                    )
                }
            }
        )
    }

    if (showCustomFieldDialog || editingCustomField != null) {
        val wasEditing = editingCustomField != null
        CustomFieldFormDialog(
            initial = editingCustomField,
            existingCategories = customFields.map { it.category }.distinct(),
            onDismiss = {
                showCustomFieldDialog = false
                editingCustomField = null
            },
            onSave = { cf ->
                showCustomFieldDialog = false
                editingCustomField = null
                val impacts = computeCustomFieldImpacts(
                    field = cf,
                    actionLabelEn = if (wasEditing) "Updating" else "Creating",
                    actionLabelBn = if (wasEditing) "আপডেট" else "তৈরি",
                    allStudents = allStudents,
                    isBn = isBn
                )
                confirmWithImpact(
                    title = if (isBn) "সতর্কবার্তা: সকল শ্রেণির ওপর প্রভাব" else "Warning: Applies Across All Classes",
                    subtitle = if (isBn) "এই ক্যাটাগরি ফিল্ড সেভ করলে নিচের পরিবর্তনগুলো হবে:" else "Saving this category field affects all classes:",
                    confirmLabel = if (isBn) "নিশ্চিত ও সেভ করুন" else "Confirm & Save",
                    impacts = impacts
                ) {
                    onSaveCustomField(cf)
                }
            }
        )
    }

    val activeImpactAction = pendingImpactAction
    if (activeImpactAction != null && pendingImpacts.isNotEmpty()) {
        ChangeImpactConfirmDialog(
            title = pendingImpactTitle,
            subtitle = pendingImpactSubtitle,
            impacts = pendingImpacts,
            confirmLabel = pendingImpactConfirmLabel,
            cancelLabel = strings.cancelButton,
            onConfirm = {
                val action = activeImpactAction
                pendingImpactAction = null
                pendingImpacts = emptyList()
                action()
            },
            onDismiss = {
                pendingImpactAction = null
                pendingImpacts = emptyList()
            }
        )
    }
}

private fun buildStudentRadarAxes(
    student: StudentRecord,
    subjects: List<SubjectDefinition>
): List<RadarAxisMetric> {
    val axes = mutableListOf<RadarAxisMetric>()
    axes += RadarAxisMetric("Attend", student.attendancePercentage())

    val matchingSubjects = subjects.filter { it.appliesToClass(student.classLevel) }
    matchingSubjects.forEach { sub ->
        if (axes.size < 5) {
            val pct = student.subjectPercentage(sub) ?: 0
            axes += RadarAxisMetric(sub.name.take(8), pct)
        }
    }

    if (axes.size == 1 && (student.banglaMarks > 0 || student.englishMarks > 0 || student.mathMarks > 0)) {
        axes += RadarAxisMetric("Bangla", student.banglaMarks.coerceAtMost(100).toInt())
        axes += RadarAxisMetric("English", student.englishMarks.coerceAtMost(100).toInt())
        axes += RadarAxisMetric("Math", student.mathMarks.coerceAtMost(100).toInt())
    }

    while (axes.size < 5) {
        val label = when (axes.size) {
            1 -> "Subj 1"
            2 -> "Subj 2"
            3 -> "Subj 3"
            else -> "Overall"
        }
        val valPct = if (axes.size == 4) student.overallPerformanceScore(subjects) else 0
        axes += RadarAxisMetric(label, valPct)
    }
    return axes
}
