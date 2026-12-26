package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.drive.GoogleDrivePhotoService
import com.example.data.model.AttendanceLog
import com.example.data.model.ClassLevels
import com.example.data.model.CustomFieldDef
import com.example.data.model.CustomGovtPortal
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamResultCalculator
import com.example.data.model.ExamTermConfig
import com.example.data.model.GovtPortalHelper
import com.example.data.model.GovtPortalType
import com.example.data.model.GovtStudentReadiness
import com.example.data.model.ScholarshipAwardStatuses
import com.example.data.model.ScholarshipCandidateEvaluation
import com.example.data.model.ScholarshipResultImportPreview
import com.example.data.model.SchoolDefaults
import com.example.data.model.SchoolWorkspace
import com.example.data.model.StipendAttendanceEligibility
import com.example.data.model.StudentRecord
import com.example.export.ExcelBackupManager
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.AdaptedPortalPhoto
import com.example.util.LocalPhotoStore
import com.example.util.PortalBgMode
import com.example.util.PortalPhotoAdapter
import com.example.util.PortalPhotoDimension
import com.example.util.PortalPhotoSession
import com.example.util.PortalSizeLimit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GovtPortalScreen(
    schoolId: String = "",
    allStudents: List<StudentRecord>,
    customFields: List<CustomFieldDef>,
    workspace: SchoolWorkspace?,
    selectedYear: Int,
    isSaving: Boolean,
    onSyncPresetFields: (List<CustomFieldDef>) -> Unit,
    onSaveStudent: (StudentRecord, () -> Unit) -> Unit,
    onExportPortalCsv: (GovtPortalType, List<StudentRecord>) -> Unit,
    onExportPortalXlsx: (GovtPortalType, List<StudentRecord>) -> Unit,
    onBack: () -> Unit,
    attendanceLogs: List<AttendanceLog> = emptyList(),
    examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams(),
    isAdmin: Boolean = false,
    canEditPortals: Boolean = isAdmin,
    customDropdownOptions: Map<String, List<String>> = emptyMap(),
    customGovtPortals: List<CustomGovtPortal> = emptyList(),
    onUpsertCustomPortal: (CustomGovtPortal) -> Unit = {},
    onDeleteCustomPortal: (String) -> Unit = {},
    onUpdateStipendThreshold: (Long) -> Unit = {},
    onBatchSaveStudents: (Map<String, Map<String, Any>>, String, () -> Unit) -> Unit = { _, _, done -> done() },
    initialBrowserUrl: String? = null,
    initialBrowserStudentId: String = "",
    initialBrowserNonce: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isBangla = LocalAppLanguage.current == AppLanguage.BN
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val hasInitialQrRequest = initialBrowserNonce > 0 && !initialBrowserUrl.isNullOrBlank()
    var activePortal by rememberSaveable { mutableStateOf(GovtPortalType.STIPEND) }
    var activeModeIdx by rememberSaveable { mutableIntStateOf(if (hasInitialQrRequest) 1 else 0) } // 0 = Readiness & Export, 1 = Portal Browser
    var selectedClass by rememberSaveable { mutableStateOf<String?>(null) }
    var searchFilter by rememberSaveable { mutableStateOf("") }
    var editingStudentForPortal by remember { mutableStateOf<StudentRecord?>(null) }
    var activeBrowserStudentId by rememberSaveable {
        mutableStateOf(if (hasInitialQrRequest) initialBrowserStudentId else "")
    }
    var showCustomPortalManager by remember { mutableStateOf(false) }
    var requestedPortalUrl by remember { mutableStateOf(if (hasInitialQrRequest) initialBrowserUrl else null) }
    var requestedPortalNonce by remember { mutableIntStateOf(if (hasInitialQrRequest) initialBrowserNonce else 0) }

    LaunchedEffect(initialBrowserNonce) {
        val target = initialBrowserUrl?.trim().orEmpty()
        if (initialBrowserNonce > 0 && target.isNotBlank()) {
            if (initialBrowserStudentId.isNotBlank()) {
                activeBrowserStudentId = initialBrowserStudentId
            }
            requestedPortalUrl = target
            requestedPortalNonce = initialBrowserNonce
            activeModeIdx = 1
        }
    }

    BackHandler(enabled = activeModeIdx == 0) {
        onBack()
    }

    // Primary Scholarship specific filter state
    var scholarshipMinExamPct by rememberSaveable { mutableIntStateOf(70) }
    var scholarshipMinAttendPct by rememberSaveable { mutableIntStateOf(75) }
    var scholarshipCandidatesOnly by rememberSaveable { mutableStateOf(true) }
    var pendingScholarshipPreview by remember { mutableStateOf<ScholarshipResultImportPreview?>(null) }

    val missingPresetFields = remember(customFields) {
        GovtPortalHelper.findMissingPresetFields(customFields)
    }

    val scopedStudents = remember(allStudents, selectedClass, searchFilter) {
        val q = searchFilter.trim().lowercase()
        allStudents.filter { s ->
            val clsOk = selectedClass == null || s.classLevel == selectedClass
            val qOk = q.isBlank() ||
                s.primaryName().lowercase().contains(q) ||
                s.studentNameEn.lowercase().contains(q) ||
                s.rollNumber.lowercase().contains(q)
            clsOk && qOk
        }.sortedWith(
            compareBy<StudentRecord> { ClassLevels.sortOrder(it.classLevel) }
                .thenBy { it.rollSortKey() }
                .thenBy { it.primaryName() }
        )
    }

    val readinessList = remember(scopedStudents, activePortal, selectedYear, customFields, isBangla) {
        scopedStudents.map { s ->
            GovtPortalHelper.evaluateReadiness(
                student = s,
                portal = activePortal,
                year = selectedYear,
                existingCustomFields = customFields,
                isBangla = isBangla
            )
        }
    }

    val readyCount = readinessList.count { it.isReady }
    val submittedCount = readinessList.count { it.isSubmitted }
    val missingCount = readinessList.size - readyCount
    val stipendThresholdPct = (workspace?.stipendAttendanceThresholdPct ?: 80L).toInt().coerceIn(50, 100)
    val eligibilityByStudentId = remember(scopedStudents, attendanceLogs, stipendThresholdPct, activePortal) {
        if (activePortal != GovtPortalType.STIPEND) {
            emptyMap()
        } else {
            scopedStudents.associate { s ->
                val key = s.id.ifBlank { "${s.classLevel}_${s.rollNumber}" }
                key to GovtPortalHelper.computeStipendAttendanceEligibility(
                    student = s,
                    attendanceLogs = attendanceLogs,
                    thresholdPct = stipendThresholdPct
                )
            }
        }
    }
    val scholarshipResultImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val parsedRes = withContext(Dispatchers.IO) {
                    runCatching {
                        ExcelBackupManager.parseRawWorkbookFromUri(
                            context = context,
                            uri = uri,
                            defaultAcademicYear = selectedYear,
                            existingSubjects = emptyList(),
                            existingCustomFields = customFields
                        )
                    }
                }
                parsedRes.onSuccess { workbook ->
                    val sheets = workbook.sheets.map { it.sheetName to it.rows }
                    val candidatePool = allStudents.ifEmpty { scopedStudents }
                    val preview = GovtPortalHelper.parseScholarshipResultFromTables(
                        sheets = sheets,
                        candidates = candidatePool,
                        year = selectedYear,
                        existingCustomFields = customFields
                    )
                    if (preview.totalDataRows == 0) {
                        Toast.makeText(
                            context,
                            if (isBangla) "ফাইলে কোনো শিক্ষার্থীর তথ্য পাওয়া যায়নি।" else "No rows found in the selected file.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        pendingScholarshipPreview = preview
                    }
                }.onFailure { err ->
                    Toast.makeText(
                        context,
                        err.message ?: if (isBangla) "ফাইল পড়া যায়নি।" else "Could not read Excel/CSV file.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    val scholarshipEvalById = remember(
        scopedStudents,
        attendanceLogs,
        examConfigs,
        scholarshipMinExamPct,
        scholarshipMinAttendPct,
        selectedYear,
        activePortal
    ) {
        if (activePortal != GovtPortalType.PRIMARY_SCHOLARSHIP) {
            emptyMap()
        } else {
            scopedStudents.associate { s ->
                val key = s.id.ifBlank { "${s.classLevel}_${s.rollNumber}" }
                key to GovtPortalHelper.evaluateScholarshipCandidate(
                    student = s,
                    attendanceLogs = attendanceLogs,
                    examConfigs = examConfigs,
                    minExamPct = scholarshipMinExamPct,
                    minAttendancePct = scholarshipMinAttendPct,
                    year = selectedYear
                )
            }
        }
    }

    val displayedReadinessList = remember(
        readinessList,
        activePortal,
        scholarshipCandidatesOnly,
        scholarshipEvalById
    ) {
        if (activePortal != GovtPortalType.PRIMARY_SCHOLARSHIP || !scholarshipCandidatesOnly) {
            readinessList
        } else {
            readinessList.filter { item ->
                val key = item.student.id.ifBlank { "${item.student.classLevel}_${item.student.rollNumber}" }
                val eval = scholarshipEvalById[key]
                eval?.isSelectedCandidate == true || item.student.isScholarshipSelected(selectedYear)
            }
        }
    }

    val exportTargetStudents = remember(displayedReadinessList) {
        displayedReadinessList.map { it.student }
    }

    val isBrowserMode = activeModeIdx == 1

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = if (isBrowserMode) WindowInsets(0, 0, 0, 0) else WindowInsets(0, 0, 0, 0),
        topBar = {
            if (!isBrowserMode) {
                CenterAlignedTopAppBar(
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = strings.menuGovtPortal,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val displayCode = workspace?.effectiveDisplaySchoolCode() ?: SchoolDefaults.SCHOOL_CODE
                            val emis = workspace?.effectiveEmisCode() ?: SchoolDefaults.EMIS_CODE
                            Text(
                                text = "Code: $displayCode • EMIS: $emis • $selectedYear",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("govt_portal_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = strings.backButton
                            )
                        }
                    },
                    actions = {
                        if (isAdmin && missingPresetFields.isNotEmpty()) {
                            IconButton(
                                onClick = { onSyncPresetFields(missingPresetFields) },
                                enabled = !isSaving,
                                modifier = Modifier.testTag("govt_sync_fields_action")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = "Sync Govt Portal Fields"
                                )
                            }
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(if (isBrowserMode) Modifier else Modifier.padding(horizontal = 14.dp)),
            verticalArrangement = Arrangement.spacedBy(if (isBrowserMode) 0.dp else 10.dp)
        ) {
            if (!isBrowserMode) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val modes = listOf(
                        if (isBangla) "প্রস্তুতি ও এক্সপোর্ট" else "Readiness & Export",
                        if (isBangla) "পোর্টাল ব্রাউজার" else "Portal Browser"
                    )
                    modes.forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = activeModeIdx == idx,
                            onClick = { activeModeIdx = idx },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
                            modifier = Modifier.testTag("govt_mode_tab_$idx")
                        ) {
                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // Portal Type & Class filter strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GovtPortalType.entries.forEach { portal ->
                        FilterChip(
                            selected = activePortal == portal,
                            onClick = {
                                activePortal = portal
                                if (portal == GovtPortalType.PRIMARY_SCHOLARSHIP && selectedClass == null) {
                                    selectedClass = "Class 5"
                                }
                            },
                            label = { Text(portal.label(isBangla), fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("govt_portal_type_${portal.key}")
                        )
                    }
                    FilterChip(
                        selected = selectedClass == null,
                        onClick = { selectedClass = null },
                        label = { Text(if (isBangla) "সকল শ্রেণি" else "All Classes") }
                    )
                    ClassLevels.ALL.forEach { cls ->
                        FilterChip(
                            selected = selectedClass == cls,
                            onClick = { selectedClass = if (selectedClass == cls) null else cls },
                            label = { Text(strings.localizeClass(cls)) }
                        )
                    }
                }
            }

            if (activeModeIdx == 0) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!canEditPortals) {
                        item(key = "govt_portals_readonly_banner") {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("govt_portals_readonly_banner")
                            ) {
                                Text(
                                    text = if (isBangla) {
                                        "সরকারি পোর্টাল এডিট বর্তমানে শুধু পঠনযোগ্য (Read-Only) — তালিকা, এক্সপোর্ট ও ব্রাউজার ব্যবহার করা যাবে।"
                                    } else {
                                        "Govt. Portals Edit is locked (Read-Only). Lists, Excel/CSV exports & browser remain available."
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                    if (isAdmin && canEditPortals) {
                        item(key = "custom_portals_admin_card") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isBangla) "কাস্টম ওয়েবসাইট ম্যানেজার (${customGovtPortals.size}টি)" else "Custom Portal Websites (${customGovtPortals.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isBangla) "যেকোনো সরকারি বা শিক্ষা ওয়েবসাইট সেভ করুন — অটো-পূরণ ও কপি চিপসহ ব্রাউজারে খুলবে।"
                                            else "Add any govt/education URL so it opens inside the full-screen browser with Auto-Fill.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = { showCustomPortalManager = true },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("govt_manage_websites_button")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isBangla) "ম্যানেজ" else "Manage", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    if (isAdmin && canEditPortals && missingPresetFields.isNotEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                                ),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isBangla) "সরকারি পোর্টালের ${missingPresetFields.size}টি প্রয়োজনীয় ঘর যোগ করুন"
                                            else "Add ${missingPresetFields.size} Govt Portal Field(s) to Register",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isBangla) "BRN, লিঙ্গ, ধর্ম, রক্তের গ্রুপ, পিতা/মাতার NID ও MFS ঘর যুক্ত হবে — পুরোনো কোনো তথ্য মুছবে না।"
                                            else "Safely adds BRN, Gender, Religion, Blood Group, Father/Mother NID & MFS fields with zero data loss.",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = { onSyncPresetFields(missingPresetFields) },
                                        enabled = !isSaving,
                                        modifier = Modifier.testTag("govt_add_preset_fields_button")
                                    ) {
                                        Text(if (isBangla) "যোগ করুন" else "Add Fields")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        // Summary Metrics Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryPill(
                                label = if (isBangla) "প্রস্তুত" else "Ready",
                                count = readyCount,
                                bg = Color(0xFFD1FAE5),
                                fg = Color(0xFF065F46),
                                modifier = Modifier.weight(1f)
                            )
                            SummaryPill(
                                label = if (isBangla) "তথ্য বাকি" else "Missing",
                                count = missingCount,
                                bg = Color(0xFFFFEDD5),
                                fg = Color(0xFF9A3412),
                                modifier = Modifier.weight(1f)
                            )
                            SummaryPill(
                                label = if (isBangla) "জমা হয়েছে" else "Submitted",
                                count = submittedCount,
                                bg = Color(0xFFDBEAFE),
                                fg = Color(0xFF1E40AF),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val exportList = if (activePortal == GovtPortalType.PRIMARY_SCHOLARSHIP) exportTargetStudents else scopedStudents
                            Button(
                                onClick = { onExportPortalXlsx(activePortal, exportList) },
                                enabled = exportList.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("govt_export_xlsx_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (activePortal == GovtPortalType.PRIMARY_SCHOLARSHIP) "Excel (${exportList.size})" else "Excel (.xlsx)",
                                    maxLines = 1
                                )
                            }
                            FilledTonalButton(
                                onClick = { onExportPortalCsv(activePortal, exportList) },
                                enabled = exportList.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("govt_export_csv_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (activePortal == GovtPortalType.PRIMARY_SCHOLARSHIP) "CSV (${exportList.size})" else "Portal CSV",
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (activePortal == GovtPortalType.PRIMARY_SCHOLARSHIP) {
                        item(key = "scholarship_controls_card") {
                            val totalCandidates = scholarshipEvalById.values.count { it.isSelectedCandidate }
                            val awardedCount = scopedStudents.count { it.isScholarshipSelected(selectedYear) }
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isBangla) "প্রাথমিক বৃত্তি যোগ্যতা ও ফলাফল" else "Primary Scholarship Criteria & Results",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (isBangla) {
                                                    "প্রার্থী: $totalCandidates/${scopedStudents.size} জন • বৃত্তিপ্রাপ্ত: $awardedCount জন"
                                                } else {
                                                    "Candidates: $totalCandidates/${scopedStudents.size} • Scholarship Selected: $awardedCount"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        FilterChip(
                                            selected = scholarshipCandidatesOnly,
                                            onClick = { scholarshipCandidatesOnly = !scholarshipCandidatesOnly },
                                            label = {
                                                Text(
                                                    if (isBangla) (if (scholarshipCandidatesOnly) "শুধু প্রার্থী ✓" else "সকল শিক্ষার্থী")
                                                    else (if (scholarshipCandidatesOnly) "Candidates Only" else "All Students"),
                                                    maxLines = 1
                                                )
                                            },
                                            modifier = Modifier.testTag("scholarship_candidates_only_chip")
                                        )
                                    }

                                    // Exam % auto-filter chips
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isBangla) "নম্বর ≥" else "Exam ≥",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        listOf(0, 60, 70, 80).forEach { pct ->
                                            FilterChip(
                                                selected = scholarshipMinExamPct == pct,
                                                onClick = { scholarshipMinExamPct = pct },
                                                label = { Text(if (pct == 0) (if (isBangla) "সকল" else "All") else "$pct%") },
                                                modifier = Modifier.testTag("scholarship_min_exam_$pct")
                                            )
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (isBangla) "হাজিরা ≥" else "Attend ≥",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        listOf(0, 75, 80).forEach { pct ->
                                            FilterChip(
                                                selected = scholarshipMinAttendPct == pct,
                                                onClick = { scholarshipMinAttendPct = pct },
                                                label = { Text(if (pct == 0) (if (isBangla) "বন্ধ" else "Off") else "$pct%") },
                                                modifier = Modifier.testTag("scholarship_min_attend_$pct")
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                val exportList = exportTargetStudents
                                                if (exportList.isNotEmpty()) {
                                                    val tsv = GovtPortalHelper.buildScholarshipClipboardTable(
                                                        students = exportList,
                                                        year = selectedYear,
                                                        workspace = workspace,
                                                        existingCustomFields = customFields,
                                                        examConfigs = examConfigs,
                                                        attendanceLogs = attendanceLogs,
                                                        minExamPct = scholarshipMinExamPct,
                                                        minAttendancePct = scholarshipMinAttendPct
                                                    )
                                                    clipboard.setText(AnnotatedString(tsv))
                                                    Toast.makeText(
                                                        context,
                                                        if (isBangla) "${exportList.size} জন শিক্ষার্থীর বৃত্তি তালিকা ক্লিপবোর্ডে কপি হয়েছে!" else "Copied ${exportList.size} Scholarship rows (TSV) to clipboard!",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            },
                                            enabled = exportTargetStudents.isNotEmpty(),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("scholarship_copy_tsv_button")
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (isBangla) "টেবিল কপি" else "Copy Table", maxLines = 1)
                                        }
                                        if (canEditPortals) {
                                            FilledTonalButton(
                                                onClick = {
                                                    scholarshipResultImportLauncher.launch(
                                                        arrayOf(
                                                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                            "text/csv",
                                                            "text/comma-separated-values",
                                                            "application/vnd.ms-excel",
                                                            "*/*"
                                                        )
                                                    )
                                                },
                                                enabled = !isSaving,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("scholarship_import_results_button")
                                            ) {
                                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(if (isBangla) "ফলাফল ইমপোর্ট" else "Import Results", maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (activePortal == GovtPortalType.STIPEND) {
                        item(key = "stipend_threshold_card") {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isBangla) "উপবৃত্তি উপস্থিতি শর্ত: ≥$stipendThresholdPct%" else "Stipend Attendance Eligibility: ≥$stipendThresholdPct%",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isBangla) {
                                                val eligibleCnt = eligibilityByStudentId.values.count { it.isEligible }
                                                "যোগ্য: $eligibleCnt / ${scopedStudents.size} জন (চলতি মাসের হাজিরা অনুযায়ী)"
                                            } else {
                                                val eligibleCnt = eligibilityByStudentId.values.count { it.isEligible }
                                                "Eligible: $eligibleCnt / ${scopedStudents.size} student(s) based on active attendance"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isAdmin && canEditPortals) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf(80L, 85L).forEach { pctOption ->
                                                FilterChip(
                                                    selected = stipendThresholdPct.toLong() == pctOption,
                                                    onClick = { onUpdateStipendThreshold(pctOption) },
                                                    enabled = !isSaving,
                                                    label = { Text("$pctOption%") },
                                                    modifier = Modifier.testTag("stipend_threshold_${pctOption}_chip")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = searchFilter,
                            onValueChange = { searchFilter = it },
                            label = { Text(if (isBangla) "নাম বা রোল খুঁজুন" else "Filter by name or roll") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    items(displayedReadinessList, key = { it.student.id.ifBlank { "${it.student.classLevel}_${it.student.rollNumber}_${it.student.primaryName()}" } }) { item ->
                        val eligibilityKey = item.student.id.ifBlank { "${item.student.classLevel}_${item.student.rollNumber}" }
                        val schEval = scholarshipEvalById[eligibilityKey]
                        GovtStudentReadinessCard(
                            readiness = item,
                            stipendEligibility = eligibilityByStudentId[eligibilityKey],
                            stipendThresholdPct = stipendThresholdPct,
                            scholarshipEvaluation = schEval,
                            selectedYear = selectedYear,
                            isBangla = isBangla,
                            isAdmin = canEditPortals,
                            isSaving = isSaving,
                            onQuickFill = { editingStudentForPortal = item.student },
                            onToggleSubmitted = {
                                val updated = GovtPortalHelper.withSubmissionStatus(
                                    student = item.student,
                                    portal = activePortal,
                                    year = selectedYear,
                                    submitted = !item.isSubmitted
                                )
                                onSaveStudent(updated) {}
                            },
                            onToggleScholarshipCandidate = if (schEval != null) {
                                {
                                    val nextOverride = !schEval.isSelectedCandidate
                                    val updated = item.student.withScholarshipCandidateOverride(selectedYear, nextOverride)
                                    onSaveStudent(updated) {}
                                }
                            } else null,
                            onCycleScholarshipAward = if (activePortal == GovtPortalType.PRIMARY_SCHOLARSHIP) {
                                {
                                    val curStatus = item.student.scholarshipAwardStatus(selectedYear)
                                    val nextStatus = when (curStatus) {
                                        "" -> ScholarshipAwardStatuses.TALENTPOOL
                                        ScholarshipAwardStatuses.TALENTPOOL -> ScholarshipAwardStatuses.GENERAL
                                        ScholarshipAwardStatuses.GENERAL -> ScholarshipAwardStatuses.SELECTED
                                        else -> ""
                                    }
                                    val updated = item.student.withScholarshipAward(
                                        year = selectedYear,
                                        awardStatus = nextStatus,
                                        meritNote = item.student.scholarshipMeritNote(selectedYear)
                                    )
                                    onSaveStudent(updated) {}
                                }
                            } else null,
                            onOpenInBrowser = {
                                activeBrowserStudentId = item.student.id
                                activeModeIdx = 1
                            }
                        )
                    }
                }
            } else {
                // Tab 2: Embedded Portal Browser + 1-Tap Copy + Safe JS Auto-Fill
                val browserStudents = (if (activePortal == GovtPortalType.PRIMARY_SCHOLARSHIP) exportTargetStudents else scopedStudents)
                    .ifEmpty { scopedStudents }
                    .ifEmpty { allStudents }
                val currentIdx = browserStudents.indexOfFirst { it.id == activeBrowserStudentId }
                    .let { if (it >= 0) it else 0 }
                val activeStudent = browserStudents.getOrNull(currentIdx)

                GovtPortalBrowserPane(
                    schoolId = schoolId,
                    portal = activePortal,
                    workspace = workspace,
                    customFields = customFields,
                    customGovtPortals = customGovtPortals,
                    isAdmin = isAdmin && canEditPortals,
                    requestedUrl = requestedPortalUrl,
                    requestedUrlNonce = requestedPortalNonce,
                    examConfigs = examConfigs,
                    attendanceLogs = attendanceLogs,
                    student = activeStudent,
                    browserStudents = browserStudents,
                    studentIndex = currentIdx,
                    totalStudents = browserStudents.size,
                    isBangla = isBangla,
                    onSelectStudent = { picked -> activeBrowserStudentId = picked.id },
                    onPrevStudent = {
                        if (browserStudents.isNotEmpty()) {
                            val next = (currentIdx - 1 + browserStudents.size) % browserStudents.size
                            activeBrowserStudentId = browserStudents[next].id
                        }
                    },
                    onNextStudent = {
                        if (browserStudents.isNotEmpty()) {
                            val next = (currentIdx + 1) % browserStudents.size
                            activeBrowserStudentId = browserStudents[next].id
                        }
                    },
                    onCopyValue = { label, value ->
                        if (value.isNotBlank()) {
                            clipboard.setText(AnnotatedString(value))
                            Toast.makeText(context, "Copied $label: $value", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "$label is empty for this student.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onExitBrowser = { activeModeIdx = 0 },
                    onOpenWebsiteManager = { showCustomPortalManager = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    val preview = pendingScholarshipPreview
    if (preview != null) {
        AlertDialog(
            onDismissRequest = { pendingScholarshipPreview = null },
            title = {
                Text(
                    text = if (isBangla) "বৃত্তি ফলাফল ইমপোর্ট প্রিভিউ" else "Scholarship Result Import Preview",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Text(
                            text = if (isBangla) {
                                "শিট: ${preview.sheetName} • মিল পাওয়া গেছে: ${preview.matchedSelections.size} জন"
                            } else {
                                "Sheet: ${preview.sheetName} • Matched Selected: ${preview.matchedSelections.size}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (preview.rejectedOrNegativeRows > 0) {
                            Text(
                                text = if (isBangla) "অনির্বাচিত/বাদ পড়া সারি: ${preview.rejectedOrNegativeRows} টি" else "Non-selected rows skipped: ${preview.rejectedOrNegativeRows}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (preview.unmatchedLabels.isNotEmpty()) {
                            Text(
                                text = (if (isBangla) "মেলেনি (${preview.unmatchedLabels.size}): " else "Unmatched (${preview.unmatchedLabels.size}): ") +
                                    preview.unmatchedLabels.take(4).joinToString("; "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    items(preview.matchedSelections, key = { it.student.id }) { m ->
                        val badgeStr = when (m.awardStatus) {
                            ScholarshipAwardStatuses.TALENTPOOL -> if (isBangla) "ট্যালেন্টপুল" else "Talentpool"
                            ScholarshipAwardStatuses.GENERAL -> if (isBangla) "সাধারণ" else "General"
                            else -> if (isBangla) "বৃত্তিপ্রাপ্ত" else "Selected"
                        }
                        Surface(
                            color = Color(0xFFFEF3C7),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${m.student.primaryName()} (${m.student.classLevel}, Roll ${m.student.rollNumber})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF78350F)
                                    )
                                    val sub = listOfNotNull(
                                        "Matched: ${m.matchedBy}",
                                        m.meritNote.takeIf { it.isNotBlank() }
                                    ).joinToString(" • ")
                                    Text(sub, style = MaterialTheme.typography.labelSmall, color = Color(0xFF92400E))
                                }
                                Text(
                                    text = "🏆 $badgeStr",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF065F46)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val awardKey = StudentRecord.scholarshipAwardKey(selectedYear)
                        val noteKey = StudentRecord.scholarshipNoteKey(selectedYear)
                        val candKey = StudentRecord.scholarshipCandidateKey(selectedYear)
                        val sentKey = GovtPortalHelper.submissionNoteKey(GovtPortalType.PRIMARY_SCHOLARSHIP, selectedYear)
                        val updates = preview.matchedSelections.associate { m ->
                            m.student.id to buildMap {
                                put("customValues.$awardKey", m.awardStatus)
                                put("customValues.$candKey", "YES")
                                if (m.meritNote.isNotBlank()) {
                                    put("customValues.$noteKey", m.meritNote.take(80))
                                }
                                put("sectorNotes.$sentKey", "Submitted")
                            }
                        }
                        if (updates.isNotEmpty()) {
                            onBatchSaveStudents(
                                updates,
                                "Imported ${updates.size} Scholarship Selections ($selectedYear)"
                            ) {
                                pendingScholarshipPreview = null
                                Toast.makeText(
                                    context,
                                    if (isBangla) "${updates.size} জন শিক্ষার্থীর বৃত্তি ফলাফল সেভ হয়েছে!" else "Saved ${updates.size} Scholarship selection badge(s)!",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        } else {
                            pendingScholarshipPreview = null
                        }
                    },
                    enabled = !isSaving && preview.matchedSelections.isNotEmpty(),
                    modifier = Modifier.testTag("scholarship_confirm_import_button")
                ) {
                    Text(if (isBangla) "সংরক্ষণ করুন (${preview.matchedSelections.size})" else "Save Selected (${preview.matchedSelections.size})")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingScholarshipPreview = null }) {
                    Text(strings.cancelButton)
                }
            }
        )
    }

    val editingStu = editingStudentForPortal
    if (editingStu != null) {
        QuickFillGovtStudentDialog(
            student = editingStu,
            customFields = customFields,
            customDropdownOptions = customDropdownOptions,
            isBangla = isBangla,
            isSaving = isSaving,
            onDismiss = { editingStudentForPortal = null },
            onSave = { updated ->
                onSaveStudent(updated) {
                    editingStudentForPortal = null
                }
            }
        )
    }

    if (showCustomPortalManager) {
        CustomWebsiteManagerDialog(
            portals = customGovtPortals,
            isAdmin = isAdmin && canEditPortals,
            isBangla = isBangla,
            onSavePortal = onUpsertCustomPortal,
            onDeletePortal = onDeleteCustomPortal,
            onOpenInBrowser = { targetUrl ->
                showCustomPortalManager = false
                requestedPortalUrl = targetUrl
                requestedPortalNonce += 1
                activeModeIdx = 1
            },
            onDismiss = { showCustomPortalManager = false }
        )
    }
}

@Composable
private fun SummaryPill(
    label: String,
    count: Int,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$count",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = fg
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GovtStudentReadinessCard(
    readiness: GovtStudentReadiness,
    stipendEligibility: StipendAttendanceEligibility?,
    stipendThresholdPct: Int,
    scholarshipEvaluation: ScholarshipCandidateEvaluation? = null,
    selectedYear: Int = 2025,
    isBangla: Boolean,
    isAdmin: Boolean = false,
    isSaving: Boolean,
    onQuickFill: () -> Unit,
    onToggleSubmitted: () -> Unit,
    onToggleScholarshipCandidate: (() -> Unit)? = null,
    onCycleScholarshipAward: (() -> Unit)? = null,
    onOpenInBrowser: () -> Unit
) {
    val s = readiness.student
    val strings = LocalAppStrings.current
    val isAwarded = s.isScholarshipSelected(selectedYear)
    val badgeText = s.scholarshipBadgeText(isBangla, selectedYear)
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val idPrefix = if (s.uniqueStudentId.isNotBlank()) "${s.uniqueStudentId} • " else ""
                    Text(
                        text = "$idPrefix${strings.localizeClass(s.classLevel)} • Roll ${s.rollNumber.ifBlank { "—" }}",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = s.combinedDisplayName(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    color = when {
                        readiness.isSubmitted -> Color(0xFFDBEAFE)
                        readiness.isReady -> Color(0xFFD1FAE5)
                        else -> Color(0xFFFFEDD5)
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (readiness.isReady || readiness.isSubmitted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = when {
                                readiness.isSubmitted -> Color(0xFF1E40AF)
                                readiness.isReady -> Color(0xFF065F46)
                                else -> Color(0xFF9A3412)
                            },
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = when {
                                readiness.isSubmitted -> if (isBangla) "জমা হয়েছে" else "Submitted"
                                readiness.isReady -> if (isBangla) "প্রস্তুত" else "Ready"
                                else -> if (isBangla) "${readiness.missingItems.size}টি বাকি" else "Missing ${readiness.missingItems.size}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                readiness.isSubmitted -> Color(0xFF1E40AF)
                                readiness.isReady -> Color(0xFF065F46)
                                else -> Color(0xFF9A3412)
                            }
                        )
                    }
                }
            }

            if (isAwarded && badgeText.isNotBlank()) {
                Surface(
                    color = Color(0xFFFEF3C7),
                    border = BorderStroke(1.dp, Color(0xFFD97706)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = Color(0xFFB45309),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF78350F)
                        )
                    }
                }
            }

            if (scholarshipEvaluation != null) {
                Surface(
                    color = if (scholarshipEvaluation.isSelectedCandidate) Color(0xFFD1FAE5) else Color(0xFFF3F4F6),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val examStr = if (scholarshipEvaluation.hasExamData) {
                            "${ExamResultCalculator.formatMark(scholarshipEvaluation.totalObtained)}/${scholarshipEvaluation.configuredFullMarks} (${scholarshipEvaluation.examPct}%)"
                        } else {
                            if (isBangla) "নম্বর নেই" else "No marks"
                        }
                        val statusTag = when (scholarshipEvaluation.manualOverride) {
                            true -> if (isBangla) "✓ নির্বাচিত প্রার্থী" else "✓ Manual Candidate"
                            false -> if (isBangla) "বাদ দেওয়া" else "Excluded"
                            null -> if (scholarshipEvaluation.autoEligible) (if (isBangla) "✓ স্বয়ংক্রিয় যোগ্য" else "✓ Auto Eligible") else (if (isBangla) "শর্ত পূরণ নয়" else "Below Criteria")
                        }
                        Text(
                            text = "$statusTag • ${if (isBangla) "নম্বর" else "Exam"}: $examStr • ${if (isBangla) "হাজিরা" else "Attend"}: ${scholarshipEvaluation.attendancePct}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (scholarshipEvaluation.isSelectedCandidate) Color(0xFF065F46) else Color(0xFF374151)
                        )
                        if (scholarshipEvaluation.subjectScoresSummary.isNotBlank()) {
                            Text(
                                text = scholarshipEvaluation.subjectScoresSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF1F2937),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (stipendEligibility != null) {
                val eligibleBg = if (stipendEligibility.isEligible) Color(0xFFD1FAE5) else Color(0xFFFEE2E2)
                val eligibleFg = if (stipendEligibility.isEligible) Color(0xFF065F46) else Color(0xFF991B1B)
                val attLabel = if (stipendEligibility.totalDays > 0) {
                    "${stipendEligibility.percentage}% (${stipendEligibility.presentDays}/${stipendEligibility.totalDays})"
                } else {
                    if (isBangla) "হাজিরা নেই" else "No attendance data"
                }
                Surface(
                    color = eligibleBg,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (stipendEligibility.isEligible) {
                            if (isBangla) "✓ উপবৃত্তি যোগ্য • উপস্থিতি $attLabel (≥$stipendThresholdPct%)"
                            else "✓ Stipend Eligible • Attendance $attLabel (≥$stipendThresholdPct%)"
                        } else {
                            if (isBangla) "⚠ উপস্থিতি $attLabel (<$stipendThresholdPct% শর্ত)"
                            else "⚠ Attendance $attLabel (<$stipendThresholdPct% rule)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = eligibleFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (readiness.missingItems.isNotEmpty()) {
                Text(
                    text = (if (isBangla) "বাকি: " else "Missing: ") + readiness.missingItems.joinToString(", "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (readiness.warnings.isNotEmpty()) {
                Text(
                    text = (if (isBangla) "পরামর্শ: " else "Note: ") + readiness.warnings.joinToString(", "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isAdmin) {
                    OutlinedButton(
                        onClick = onQuickFill,
                        enabled = !isSaving
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBangla) "তথ্য দিন" else "Quick Fill", maxLines = 1)
                    }
                    if (onToggleScholarshipCandidate != null && scholarshipEvaluation != null) {
                        FilterChip(
                            selected = scholarshipEvaluation.isSelectedCandidate,
                            onClick = onToggleScholarshipCandidate,
                            enabled = !isSaving,
                            label = {
                                Text(
                                    if (scholarshipEvaluation.isSelectedCandidate) (if (isBangla) "প্রার্থী ✓" else "Candidate ✓")
                                    else (if (isBangla) "প্রার্থী করুন" else "Include"),
                                    maxLines = 1
                                )
                            }
                        )
                    }
                    if (onCycleScholarshipAward != null) {
                        FilterChip(
                            selected = isAwarded,
                            onClick = onCycleScholarshipAward,
                            enabled = !isSaving,
                            label = {
                                Text(
                                    if (isAwarded) "🏆 ${if (isBangla) "বৃত্তিপ্রাপ্ত" else "Awarded"}"
                                    else (if (isBangla) "বৃত্তি চিহ্নিত" else "Mark Award"),
                                    maxLines = 1
                                )
                            }
                        )
                    }
                    FilterChip(
                        selected = readiness.isSubmitted,
                        onClick = onToggleSubmitted,
                        enabled = !isSaving,
                        label = {
                            Text(
                                if (readiness.isSubmitted) (if (isBangla) "জমা ✓" else "Submitted ✓")
                                else (if (isBangla) "জমা চিহ্ন" else "Mark Sent"),
                                maxLines = 1
                            )
                        }
                    )
                }
                FilledTonalButton(
                    onClick = onOpenInBrowser
                ) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isBangla) "পোর্টাল" else "Browser", maxLines = 1)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun GovtPortalBrowserPane(
    schoolId: String = "",
    portal: GovtPortalType,
    workspace: SchoolWorkspace?,
    customFields: List<CustomFieldDef>,
    customGovtPortals: List<CustomGovtPortal> = emptyList(),
    isAdmin: Boolean = false,
    requestedUrl: String? = null,
    requestedUrlNonce: Int = 0,
    examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams(),
    attendanceLogs: List<AttendanceLog> = emptyList(),
    student: StudentRecord?,
    browserStudents: List<StudentRecord> = emptyList(),
    studentIndex: Int,
    totalStudents: Int,
    isBangla: Boolean,
    onSelectStudent: (StudentRecord) -> Unit = {},
    onPrevStudent: () -> Unit,
    onNextStudent: () -> Unit,
    onCopyValue: (label: String, value: String) -> Unit,
    onExitBrowser: () -> Unit = {},
    onOpenWebsiteManager: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val effectiveSchoolId = schoolId.ifBlank { workspace?.schoolId.orEmpty() }
    val initialUrl = remember(portal, requestedUrlNonce) {
        requestedUrl?.takeIf { requestedUrlNonce > 0 && it.isNotBlank() } ?: portal.defaultUrl
    }
    var urlInput by rememberSaveable(portal) { mutableStateOf(initialUrl) }
    var activeLoadUrl by rememberSaveable(portal) { mutableStateOf(initialUrl) }
    var isLoadingPage by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var webViewInstanceNonce by remember { mutableIntStateOf(0) }
    var useSoftwareWebLayer by remember { mutableStateOf(false) }
    var rendererCrashCount by remember { mutableIntStateOf(0) }
    var showRendererCrashCard by remember { mutableStateOf(false) }

    var isTopBarVisible by remember { mutableStateOf(true) }
    var showDataPhotoSheet by remember { mutableStateOf(false) }
    var showPortalSwitcherSheet by remember { mutableStateOf(false) }

    BackHandler {
        when {
            showDataPhotoSheet -> showDataPhotoSheet = false
            showPortalSwitcherSheet -> showPortalSwitcherSheet = false
            webViewRef?.canGoBack() == true -> webViewRef?.goBack()
            else -> onExitBrowser()
        }
    }

    val detectedPreset = remember(urlInput, portal) {
        PortalPhotoAdapter.detectPortalPhotoPreset(urlInput, portal)
    }
    var selectedBgMode by remember(portal) { mutableStateOf(detectedPreset.defaultBgMode) }
    var selectedDimension by remember(portal) { mutableStateOf(detectedPreset.defaultDimension) }
    var selectedSizeLimit by remember(portal) { mutableStateOf(PortalSizeLimit.STANDARD) }
    var photoSession by remember(student?.id, effectiveSchoolId) { mutableStateOf<PortalPhotoSession?>(null) }
    var isLoadingPhotoSession by remember(student?.id, effectiveSchoolId) { mutableStateOf(false) }
    var adaptedPhoto by remember(student?.id, effectiveSchoolId) { mutableStateOf<AdaptedPortalPhoto?>(null) }
    var readyPortalPhotoUri by remember(student?.id, effectiveSchoolId) { mutableStateOf<Uri?>(null) }
    var isSavingAdaptedPhoto by remember { mutableStateOf(false) }

    var pendingFilePathCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var showWebFileChooserDialog by remember { mutableStateOf(false) }

    val latestStudent by rememberUpdatedState(student)
    val latestAdaptedPhoto by rememberUpdatedState(adaptedPhoto)

    val deviceFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { pickedUri ->
        val cb = pendingFilePathCallback
        pendingFilePathCallback = null
        cb?.onReceiveValue(if (pickedUri != null) arrayOf(pickedUri) else null)
    }

    DisposableEffect(photoSession) {
        val active = photoSession
        onDispose {
            active?.recycle()
        }
    }

    LaunchedEffect(detectedPreset.siteKey) {
        selectedDimension = detectedPreset.defaultDimension
        selectedSizeLimit = PortalSizeLimit.STANDARD
        selectedBgMode = if (photoSession?.subjectDetected == false) {
            PortalBgMode.ORIGINAL
        } else {
            detectedPreset.defaultBgMode
        }
        readyPortalPhotoUri = null
    }

    LaunchedEffect(student?.id, effectiveSchoolId) {
        val activeStudent = student
        adaptedPhoto = null
        readyPortalPhotoUri = null
        if (activeStudent == null) {
            photoSession = null
            isLoadingPhotoSession = false
            return@LaunchedEffect
        }
        isLoadingPhotoSession = true
        val prepared = withContext(Dispatchers.IO) {
            val masterBytes = if (effectiveSchoolId.isNotBlank()) {
                LocalPhotoStore.ensureStudentPhotoBytesAsync(context, effectiveSchoolId, activeStudent)
                    ?: LocalPhotoStore.findExistingStudentPhotoBytes(context, effectiveSchoolId, activeStudent)
            } else {
                LocalPhotoStore.findExistingStudentPhotoBytes(context, "default", activeStudent)
            }
            if (masterBytes != null && masterBytes.isNotEmpty()) {
                PortalPhotoAdapter.prepareSessionFromMasterBytes(masterBytes)
            } else null
        }
        photoSession = prepared
        if (prepared != null && !prepared.subjectDetected) {
            selectedBgMode = PortalBgMode.ORIGINAL
        } else if (prepared != null && selectedBgMode == PortalBgMode.ORIGINAL) {
            selectedBgMode = detectedPreset.defaultBgMode
        }
        isLoadingPhotoSession = false
    }

    LaunchedEffect(photoSession, selectedBgMode, selectedDimension, selectedSizeLimit, detectedPreset) {
        val session = photoSession
        if (session == null) {
            adaptedPhoto = null
            return@LaunchedEffect
        }
        val maxKb = PortalPhotoAdapter.effectiveMaxKb(detectedPreset, selectedSizeLimit)
        val effectiveBg = if (session.subjectDetected) selectedBgMode else PortalBgMode.ORIGINAL
        adaptedPhoto = withContext(Dispatchers.Default) {
            session.renderAdapted(
                bgMode = effectiveBg,
                dimension = selectedDimension,
                maxKbLimit = maxKb
            )
        }
        readyPortalPhotoUri = null
    }

    val saveCurrentAdaptedPhoto: (onSaved: (Uri) -> Unit) -> Unit = { onSaved ->
        val activeStudent = student
        val currentAdapted = adaptedPhoto
        if (activeStudent == null || currentAdapted == null) {
            Toast.makeText(
                context,
                if (isBangla) "এই শিক্ষার্থীর ছবি এখনো প্রস্তুত হয়নি।" else "Student photo is not ready yet.",
                Toast.LENGTH_SHORT
            ).show()
        } else if (!isSavingAdaptedPhoto) {
            isSavingAdaptedPhoto = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    GoogleDrivePhotoService.saveAdaptedPortalJpegToDevicePictures(
                        context = context,
                        student = activeStudent,
                        adaptedJpegBytes = currentAdapted.jpegBytes,
                        width = currentAdapted.width,
                        height = currentAdapted.height,
                        portalTag = detectedPreset.siteKey
                    )
                }
                isSavingAdaptedPhoto = false
                res.onSuccess { uri ->
                    readyPortalPhotoUri = uri
                    onSaved(uri)
                }.onFailure { err ->
                    Toast.makeText(
                        context,
                        err.message ?: "Could not save portal photo.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingFilePathCallback?.onReceiveValue(null)
            pendingFilePathCallback = null
            runCatching {
                webViewRef?.stopLoading()
                (webViewRef?.parent as? ViewGroup)?.removeView(webViewRef)
                webViewRef?.destroy()
            }
            webViewRef = null
        }
    }

    val safeNavigate: (String) -> Unit = { raw ->
        val sanitized = CustomGovtPortal.sanitizePortalUrl(raw)
        if (sanitized.isNotBlank()) {
            urlInput = sanitized
            activeLoadUrl = sanitized
            isTopBarVisible = true
            webViewRef?.loadUrl(sanitized)
        } else {
            Toast.makeText(
                context,
                if (isBangla) "সঠিক https:// ওয়েবসাইট ঠিকানা দিন।" else "Enter a valid https:// website URL.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    LaunchedEffect(requestedUrlNonce) {
        val target = requestedUrl?.trim().orEmpty()
        if (requestedUrlNonce > 0 && target.isNotBlank()) {
            safeNavigate(target)
        }
    }

    val triggerAutoFill: () -> Unit = {
        val activeStu = student
        val wv = webViewRef
        if (activeStu != null && wv != null) {
            val script = GovtPortalHelper.buildAutoFillScript(
                student = activeStu,
                workspace = workspace,
                existingCustomFields = customFields,
                examConfigs = examConfigs,
                attendanceLogs = attendanceLogs
            )
            wv.evaluateJavascript(script) { rawRes ->
                val count = rawRes?.toIntOrNull() ?: 0
                val msg = if (count > 0) {
                    if (isBangla) "${activeStu.primaryName()}-এর $count টি ঘর স্বয়ংক্রিয়ভাবে পূরণ হয়েছে!"
                    else "Auto-filled $count form field(s) for ${activeStu.primaryName()}!"
                } else {
                    if (isBangla) "দৃশ্যমান মিল পাওয়া যায়নি — 📋 ডেটা ও ছবি বাটন থেকে ১-ট্যাপে কপি করুন।"
                    else "No matching visible fields found — tap 📋 Data & Photo to copy fields."
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        AnimatedVisibility(
            visible = isTopBarVisible,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut()
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 3.dp,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("govt_browser_compact_topbar")
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 2.dp)
                ) {
                    val isWideBar = maxWidth >= 540.dp
                    val isMediumBar = maxWidth >= 420.dp
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = onExitBrowser,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("govt_browser_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = if (isBangla) "ফিরে যান" else "Back",
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (student != null) {
                            IconButton(
                                onClick = onPrevStudent,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("govt_browser_prev_student")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronLeft,
                                    contentDescription = if (isBangla) "পূর্ববর্তী শিক্ষার্থী" else "Previous Student",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = "${student.primaryName()} (${student.rollNumber.ifBlank { "-" }})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onNextStudent,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("govt_browser_next_student")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = if (isBangla) "পরবর্তী শিক্ষার্থী" else "Next Student",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            FilledTonalButton(
                                onClick = triggerAutoFill,
                                contentPadding = PaddingValues(horizontal = if (isWideBar) 10.dp else 6.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .widthIn(min = 48.dp)
                                    .testTag("govt_webview_autofill_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoFixHigh,
                                    contentDescription = if (isBangla) "অটো-পূরণ" else "Auto-Fill",
                                    modifier = Modifier.size(18.dp)
                                )
                                if (isWideBar) {
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (isBangla) "অটো-পূরণ" else "Auto-Fill",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                } else if (isMediumBar) {
                                    Spacer(Modifier.width(2.dp))
                                    Text(
                                        text = if (isBangla) "অটো" else "Fill",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = { showDataPhotoSheet = true },
                                contentPadding = PaddingValues(horizontal = if (isWideBar) 10.dp else 6.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .widthIn(min = 48.dp)
                                    .testTag("govt_browser_data_photo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = if (isBangla) "ডেটা ও ছবি" else "Data & Photo",
                                    modifier = Modifier.size(17.dp)
                                )
                                if (isWideBar) {
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (isBangla) "ডেটা ও ছবি ▾" else "Data & Photo ▾",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = portal.label(isBangla),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        FilledTonalButton(
                            onClick = { showPortalSwitcherSheet = true },
                            contentPadding = PaddingValues(horizontal = if (isWideBar) 10.dp else 6.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .widthIn(min = 48.dp)
                                .testTag("govt_browser_portals_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = if (isBangla) "পোর্টাল" else "Portals",
                                modifier = Modifier.size(18.dp)
                            )
                            if (isWideBar) {
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isBangla) "পোর্টাল ▾" else "Portals ▾",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isLoadingPage) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isTabletBrowserSplit = maxWidth >= 600.dp && student != null

            Row(modifier = Modifier.fillMaxSize()) {
                if (isTabletBrowserSplit && student != null) {
                    val activeAdapted = adaptedPhoto
                    val activeMaxKb = PortalPhotoAdapter.effectiveMaxKb(detectedPreset, selectedSizeLimit)
                    val resolvedSide = remember(student, customFields) {
                        GovtPortalHelper.PRESET_FIELDS.associate { it.id to GovtPortalHelper.resolveFieldValue(student, it, customFields) }
                    }
                    val dobSide = remember(student.dateOfBirth) {
                        GovtPortalHelper.formatDobForPortals(student.dateOfBirth)
                    }
                    val phoneSide = GovtPortalHelper.normalizeBdPhone11(
                        resolvedSide["cf_govt_mfs_number"].orEmpty().ifBlank { student.guardianPhone }
                    )
                    val sideCopyItems = listOfNotNull(
                        student.uniqueStudentId.takeIf { it.isNotBlank() }?.let { "ID" to it },
                        "Name EN" to student.studentNameEn.ifBlank { student.primaryName() },
                        "Name BN" to student.studentNameBn,
                        "Roll" to student.rollNumber,
                        "BRN" to GovtPortalHelper.cleanDigits(resolvedSide["cf_govt_brn"].orEmpty()),
                        "DOB" to dobSide.ddMmYyyy,
                        "DOB ISO" to dobSide.yyyyMmDd,
                        "Father" to student.fatherNameEn,
                        "Father NID" to GovtPortalHelper.cleanDigits(resolvedSide["cf_govt_father_nid"].orEmpty()),
                        "Mother" to student.motherNameEn,
                        "Mother NID" to GovtPortalHelper.cleanDigits(resolvedSide["cf_govt_mother_nid"].orEmpty()),
                        "Phone" to phoneSide,
                        "MFS" to resolvedSide["cf_govt_mfs_provider"].orEmpty(),
                        "Address" to student.effectiveAddress()
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .width(292.dp)
                            .fillMaxSize()
                            .testTag("govt_browser_tablet_side_pane")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isBangla) "ট্যাবলেট সহকারী প্যানেল" else "Tablet Form Side-Panel",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (browserStudents.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    browserStudents.take(40).forEach { candidate ->
                                        val isCur = candidate.id == student.id
                                        FilterChip(
                                            selected = isCur,
                                            onClick = { onSelectStudent(candidate) },
                                            label = {
                                                Text(
                                                    text = "${candidate.rollNumber}. ${candidate.primaryName().take(10)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                            if (activeAdapted != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Image(
                                        bitmap = activeAdapted.previewBitmap,
                                        contentDescription = "Adapted photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${activeAdapted.width}×${activeAdapted.height} • ${activeAdapted.sizeKbRounded} KB (<$activeMaxKb KB)",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            saveCurrentAdaptedPhoto {
                                                Toast.makeText(context, "Portal photo saved.", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        enabled = !isSavingAdaptedPhoto,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(if (isBangla) "সেভ" else "Save", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            HorizontalDivider()
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                sideCopyItems.forEach { (label, value) ->
                                    AssistChip(
                                        onClick = { onCopyValue(label, value) },
                                        label = {
                                            Text(
                                                text = "$label: ${value.ifBlank { "—" }.take(18)}",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    if (showRendererCrashCard) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = if (isBangla) "পোর্টাল ব্রাউজার রেন্ডারার বন্ধ হয়েছে" else "Portal Web Renderer Stopped",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (isBangla) {
                                        "কম র‍্যাম বা গ্রাফিক্সের কারণে ওয়েব পেজটি রিসেট করতে হবে। শিক্ষার্থীর সব তথ্য নিরাপদ আছে।"
                                    } else {
                                        "Low memory or GPU renderer interruption occurred. Student records are safe — reload using software safe mode or open in external browser."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(16.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            useSoftwareWebLayer = true
                                            rendererCrashCount = 0
                                            showRendererCrashCard = false
                                            webViewInstanceNonce++
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isBangla) "পুনরায় লোড" else "Reload Portal")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val clean = CustomGovtPortal.sanitizePortalUrl(activeLoadUrl)
                                            if (clean.isNotBlank()) {
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(clean)))
                                                }
                                            }
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isBangla) "ক্রোমে খুলুন" else "Open External")
                                    }
                                }
                            }
                        }
                    } else {
                        key(webViewInstanceNonce) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        setLayerType(
                                            if (useSoftwareWebLayer) View.LAYER_TYPE_SOFTWARE else View.LAYER_TYPE_HARDWARE,
                                            null
                                        )
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true)
                                        }
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        settings.allowFileAccess = false
                                        settings.allowContentAccess = true
                                        settings.builtInZoomControls = true
                                        settings.displayZoomControls = false
                                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                                        settings.useWideViewPort = true
                                        settings.loadWithOverviewMode = true
                                        setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                                            val dy = scrollY - oldScrollY
                                            if (dy > 18 && scrollY > 40 && isTopBarVisible) {
                                                isTopBarVisible = false
                                            } else if ((dy < -10 || scrollY <= 8) && !isTopBarVisible) {
                                                isTopBarVisible = true
                                            }
                                        }
                                        webChromeClient = object : WebChromeClient() {
                                            override fun onShowFileChooser(
                                                webView: WebView?,
                                                filePathCallback: ValueCallback<Array<Uri>>?,
                                                fileChooserParams: FileChooserParams?
                                            ): Boolean {
                                                if (filePathCallback == null) return false
                                                pendingFilePathCallback?.onReceiveValue(null)
                                                pendingFilePathCallback = filePathCallback
                                                if (latestAdaptedPhoto != null && latestStudent != null) {
                                                    showWebFileChooserDialog = true
                                                } else {
                                                    val launched = runCatching {
                                                        deviceFilePickerLauncher.launch("image/*")
                                                    }.isSuccess
                                                    if (!launched) {
                                                        pendingFilePathCallback?.onReceiveValue(null)
                                                        pendingFilePathCallback = null
                                                    }
                                                }
                                                return true
                                            }
                                        }
                                        webViewClient = object : WebViewClient() {
                                            override fun shouldOverrideUrlLoading(
                                                view: WebView?,
                                                request: WebResourceRequest?
                                            ): Boolean {
                                                val target = request?.url?.toString().orEmpty()
                                                val scheme = request?.url?.scheme?.lowercase().orEmpty()
                                                return (scheme != "http" && scheme != "https") || target.isBlank()
                                            }

                                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                                isLoadingPage = true
                                                isTopBarVisible = true
                                                if (!url.isNullOrBlank()) urlInput = url
                                            }

                                            override fun onPageFinished(view: WebView?, url: String?) {
                                                isLoadingPage = false
                                                isTopBarVisible = true
                                                if (!url.isNullOrBlank()) urlInput = url
                                            }

                                            override fun onRenderProcessGone(
                                                view: WebView?,
                                                detail: RenderProcessGoneDetail?
                                            ): Boolean {
                                                isLoadingPage = false
                                                runCatching {
                                                    view?.stopLoading()
                                                    (view?.parent as? ViewGroup)?.removeView(view)
                                                    view?.destroy()
                                                }
                                                if (webViewRef === view) {
                                                    webViewRef = null
                                                }
                                                rendererCrashCount++
                                                if (rendererCrashCount <= 1) {
                                                    useSoftwareWebLayer = true
                                                    webViewInstanceNonce++
                                                } else {
                                                    showRendererCrashCard = true
                                                }
                                                return true
                                            }
                                        }
                                        loadUrl(activeLoadUrl)
                                        webViewRef = this
                                    }
                                }
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isTopBarVisible && !showRendererCrashCard,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 6.dp)
                    ) {
                        Surface(
                            onClick = { isTopBarVisible = true },
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                            shape = CircleShape,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("govt_browser_reveal_topbar_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = if (isBangla) "টুলবার দেখান" else "Show Browser Bar",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDataPhotoSheet && student != null) {
        val activeAdapted = adaptedPhoto
        val activeMaxKb = PortalPhotoAdapter.effectiveMaxKb(detectedPreset, selectedSizeLimit)
        val resolved = remember(student, customFields) {
            GovtPortalHelper.PRESET_FIELDS.associate { it.id to GovtPortalHelper.resolveFieldValue(student, it, customFields) }
        }
        val scholarshipEval = remember(student, examConfigs, attendanceLogs) {
            GovtPortalHelper.evaluateScholarshipCandidate(student, attendanceLogs, examConfigs)
        }
        val dobFormats = remember(student.dateOfBirth) {
            GovtPortalHelper.formatDobForPortals(student.dateOfBirth)
        }
        val phoneVal = GovtPortalHelper.normalizeBdPhone11(
            resolved["cf_govt_mfs_number"].orEmpty().ifBlank { student.guardianPhone }
        )
        val copyItems = listOfNotNull(
            student.uniqueStudentId.takeIf { it.isNotBlank() }?.let { "Unique ID" to it },
            resolved["cf_govt_uid"].orEmpty().takeIf { it.isNotBlank() }?.let { "CRVS UID" to it },
            "Name EN" to student.studentNameEn.ifBlank { student.primaryName() },
            "Name BN" to student.studentNameBn,
            student.shiftLabel().takeIf { it.isNotBlank() }?.let { "Shift" to it },
            "Roll" to student.rollNumber,
            "BRN" to GovtPortalHelper.cleanDigits(resolved["cf_govt_brn"].orEmpty()),
            "DOB (DD-MM-YYYY)" to dobFormats.ddMmYyyy,
            "DOB (YYYY-MM-DD)" to dobFormats.yyyyMmDd,
            "Gender" to resolved["cf_govt_gender"].orEmpty(),
            "Religion" to resolved["cf_govt_religion"].orEmpty(),
            "Blood" to resolved["cf_govt_blood_group"].orEmpty(),
            "Father" to student.fatherNameEn,
            resolved["cf_govt_father_name_bn"].orEmpty().takeIf { it.isNotBlank() }?.let { "Father BN" to it },
            "Father NID" to GovtPortalHelper.cleanDigits(resolved["cf_govt_father_nid"].orEmpty()),
            "Mother" to student.motherNameEn,
            resolved["cf_govt_mother_name_bn"].orEmpty().takeIf { it.isNotBlank() }?.let { "Mother BN" to it },
            "Mother NID" to GovtPortalHelper.cleanDigits(resolved["cf_govt_mother_nid"].orEmpty()),
            resolved["cf_govt_guardian_name"].orEmpty().takeIf { it.isNotBlank() }?.let { "Guardian" to it },
            resolved["cf_govt_guardian_relation"].orEmpty().takeIf { it.isNotBlank() }?.let { "Relation" to it },
            "Phone/MFS" to phoneVal,
            "MFS Provider" to resolved["cf_govt_mfs_provider"].orEmpty(),
            "MFS NID Owner" to resolved["cf_govt_mfs_nid_owner"].orEmpty(),
            if (scholarshipEval.hasExamData) "Total Marks" to ExamResultCalculator.formatMark(scholarshipEval.totalObtained) else null,
            if (scholarshipEval.hasExamData) "Exam %" to "${scholarshipEval.examPct}%" else null,
            "Attendance %" to "${scholarshipEval.attendancePct}%",
            "Address" to student.effectiveAddress(),
            "School Code" to (workspace?.effectiveDisplaySchoolCode() ?: SchoolDefaults.SCHOOL_CODE),
            "EMIS" to (workspace?.effectiveEmisCode() ?: SchoolDefaults.EMIS_CODE)
        )

        ModalBottomSheet(
            onDismissRequest = { showDataPhotoSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = student.combinedDisplayName(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${student.classLevel} • Roll ${student.rollNumber} (${studentIndex + 1}/$totalStudents)",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            showDataPhotoSheet = false
                            triggerAutoFill()
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBangla) "অটো-পূরণ" else "Auto-Fill", maxLines = 1)
                    }
                }

                // Dynamic Portal Photo Adapter inside Sheet
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("portal_photo_adapter_bar")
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
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .background(
                                        activeAdapted?.bgMode?.bgArgb?.let { Color(it) }
                                            ?: MaterialTheme.colorScheme.surfaceContainerHighest
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    isLoadingPhotoSession -> {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    }
                                    activeAdapted != null -> {
                                        Image(
                                            bitmap = activeAdapted.previewBitmap,
                                            contentDescription = "Adapted portal photo preview",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    else -> {
                                        Icon(
                                            Icons.Rounded.PhotoCamera,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                val siteTitle = if (isBangla) detectedPreset.siteLabelBn else detectedPreset.siteLabelEn
                                Text(
                                    text = if (activeAdapted != null) {
                                        "$siteTitle • ${activeAdapted.width}×${activeAdapted.height} • ${activeAdapted.sizeKbRounded} KB (<$activeMaxKb KB)"
                                    } else {
                                        "$siteTitle Auto (${detectedPreset.defaultDimension.width}×${detectedPreset.defaultDimension.height} • <$activeMaxKb KB)"
                                    },
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = when {
                                        isLoadingPhotoSession -> if (isBangla) "ছবি প্রস্তুত হচ্ছে…" else "Preparing portal photo…"
                                        readyPortalPhotoUri != null -> if (isBangla) "Pictures/MySchool_Portals-এ সেভ হয়েছে" else "Saved to MySchool_Portals • Ready"
                                        activeAdapted != null -> if (isBangla) "১ ক্লিকে ব্যাকগ্রাউন্ড/সাইজ বদলান বা সেভ করুন" else "Switch background/size or Save"
                                        else -> if (isBangla) "এই শিক্ষার্থীর ছবি প্রোফাইল থেকে যোগ করুন" else "No student photo saved yet"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (readyPortalPhotoUri != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    saveCurrentAdaptedPhoto {
                                        val savedInfo = activeAdapted?.let { "${it.width}×${it.height}, ${it.sizeKbRounded} KB" } ?: ""
                                        Toast.makeText(
                                            context,
                                            if (isBangla) "সেভ হয়েছে ($savedInfo) — ওয়েবসাইটে আপলোডের সময় সরাসরি যুক্ত করতে পারবেন।"
                                            else "Saved ($savedInfo) — ready to auto-attach on portal upload!",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                },
                                enabled = activeAdapted != null && !isSavingAdaptedPhoto,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("portal_adapter_save_button")
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBangla) "সেভ" else "Save", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        if (activeAdapted != null) {
                            val canSwapBg = photoSession?.subjectDetected == true
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PortalBgMode.entries.forEach { bgMode ->
                                    val selected = (if (canSwapBg) selectedBgMode else PortalBgMode.ORIGINAL) == bgMode
                                    FilterChip(
                                        selected = selected,
                                        enabled = canSwapBg || bgMode == PortalBgMode.ORIGINAL,
                                        onClick = { selectedBgMode = bgMode },
                                        leadingIcon = {
                                            val dotColor = bgMode.bgArgb?.let { Color(it) }
                                            if (dotColor != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .clip(CircleShape)
                                                        .background(dotColor)
                                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                                )
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = if (isBangla) "${bgMode.labelBn} ${bgMode.labelEn}" else bgMode.labelEn,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("portal_bg_${bgMode.key}")
                                    )
                                }
                                PortalPhotoDimension.entries.forEach { dim ->
                                    FilterChip(
                                        selected = selectedDimension == dim,
                                        onClick = { selectedDimension = dim },
                                        label = {
                                            Text(
                                                text = if (isBangla) dim.labelBn else dim.labelEn,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("portal_dim_${dim.key}")
                                    )
                                }
                                PortalSizeLimit.entries.forEach { limit ->
                                    val limitKb = PortalPhotoAdapter.effectiveMaxKb(detectedPreset, limit)
                                    val labelText = when (limit) {
                                        PortalSizeLimit.STANDARD -> if (isBangla) "স্ট্যান্ডার্ড <$limitKb KB" else "Standard <$limitKb KB"
                                        PortalSizeLimit.STRICT_50 -> if (isBangla) "স্ট্রিক্ট <50KB" else "Strict <50KB"
                                    }
                                    FilterChip(
                                        selected = selectedSizeLimit == limit,
                                        onClick = { selectedSizeLimit = limit },
                                        label = { Text(labelText, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("portal_limit_${limit.key}")
                                    )
                                }
                            }
                        }
                    }
                }

                // 1-Tap Copy Chips in FlowRow
                Text(
                    text = if (isBangla) "১-ট্যাপ কপি চিপস (ফর্মে পেস্ট করুন)" else "1-Tap Copy Chips",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    copyItems.forEach { (label, valStr) ->
                        AssistChip(
                            onClick = { onCopyValue(label, valStr) },
                            leadingIcon = {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            },
                            label = {
                                val preview = if (valStr.isBlank()) "—" else valStr.take(22)
                                Text("$label: $preview", style = MaterialTheme.typography.labelSmall)
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    if (showPortalSwitcherSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPortalSwitcherSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isBangla) "সরকারি ও কাস্টম ওয়েবসাইট পোর্টাল" else "Govt & Custom Website Portals",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Portal URL (https://...)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = {
                            safeNavigate(urlInput)
                            showPortalSwitcherSheet = false
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Public, contentDescription = "Open URL", modifier = Modifier.size(18.dp))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            webViewRef?.goBack()
                            showPortalSwitcherSheet = false
                        },
                        enabled = webViewRef?.canGoBack() == true,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBangla) "পেজ ব্যাক" else "Page Back")
                    }
                    OutlinedButton(
                        onClick = {
                            webViewRef?.reload()
                            showPortalSwitcherSheet = false
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBangla) "রিলোড" else "Reload")
                    }
                }

                Text(
                    text = if (isBangla) "সরকারি ওয়েবসাইট" else "Official Portals",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "PESMIS Stipend" to GovtPortalType.STIPEND.defaultUrl,
                        "BD Scouts Portal" to GovtPortalType.CUB_SCOUT.defaultUrl,
                        "DPE Scholarship" to GovtPortalType.PRIMARY_SCHOLARSHIP.defaultUrl,
                        "IPEMIS" to GovtPortalHelper.IPEMIS_URL,
                        "BDRIS Birth Verify" to GovtPortalHelper.BIRTH_VERIFY_URL
                    ).forEach { (title, url) ->
                        AssistChip(
                            onClick = {
                                safeNavigate(url)
                                showPortalSwitcherSheet = false
                            },
                            label = { Text(title) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                if (customGovtPortals.isNotEmpty() || isAdmin) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isBangla) "কাস্টম ওয়েবসাইট (${customGovtPortals.size})" else "Custom Websites (${customGovtPortals.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (isAdmin) {
                            TextButton(
                                onClick = {
                                    showPortalSwitcherSheet = false
                                    onOpenWebsiteManager()
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("govt_sheet_manage_websites_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBangla) "+ নতুন ওয়েবসাইট যোগ করুন" else "+ Add / Manage URLs")
                            }
                        }
                    }

                    if (customGovtPortals.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            customGovtPortals.forEach { customPortal ->
                                AssistChip(
                                    onClick = {
                                        safeNavigate(customPortal.url)
                                        showPortalSwitcherSheet = false
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(customPortal.name) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        showPortalSwitcherSheet = false
                        onExitBrowser()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBangla) "ব্রাউজার বন্ধ করে তালিকায় ফিরুন" else "Exit Browser to Readiness List")
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showWebFileChooserDialog) {
        val currentAdapted = adaptedPhoto
        AlertDialog(
            onDismissRequest = {
                showWebFileChooserDialog = false
                pendingFilePathCallback?.onReceiveValue(null)
                pendingFilePathCallback = null
            },
            title = {
                Text(
                    text = if (isBangla) "পোর্টাল ফরমে ছবি আপলোড" else "Upload Portal Photo",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (currentAdapted != null) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                                .background(
                                    currentAdapted.bgMode.bgArgb?.let { Color(it) }
                                        ?: MaterialTheme.colorScheme.surface
                                )
                        ) {
                            Image(
                                bitmap = currentAdapted.previewBitmap,
                                contentDescription = "Adapted student photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Text(
                            text = "${currentAdapted.width}×${currentAdapted.height} px • ${currentAdapted.sizeKbRounded} KB",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = if (isBangla) {
                            "শিক্ষার্থীর প্রস্তুতকৃত ছবিটি সরাসরি পোর্টালে সংযুক্ত করুন অথবা ফোন থেকে অন্য ফাইল বাছাই করুন।"
                        } else {
                            "Attach the auto-adapted student photo directly into this portal form, or pick another file from your device."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showWebFileChooserDialog = false
                        val cb = pendingFilePathCallback
                        val cachedUri = readyPortalPhotoUri
                        if (cachedUri != null) {
                            pendingFilePathCallback = null
                            cb?.onReceiveValue(arrayOf(cachedUri))
                        } else {
                            saveCurrentAdaptedPhoto { savedUri ->
                                pendingFilePathCallback = null
                                cb?.onReceiveValue(arrayOf(savedUri))
                            }
                        }
                    },
                    enabled = currentAdapted != null,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("portal_attach_adapted_photo_button")
                ) {
                    Text(if (isBangla) "প্রস্তুত ছবি সংযুক্ত করুন" else "Attach Portal Photo")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            showWebFileChooserDialog = false
                            val launched = runCatching {
                                deviceFilePickerLauncher.launch("image/*")
                            }.isSuccess
                            if (!launched) {
                                pendingFilePathCallback?.onReceiveValue(null)
                                pendingFilePathCallback = null
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("portal_pick_device_file_button")
                    ) {
                        Text(if (isBangla) "ফোন থেকে বাছুন" else "Pick File")
                    }
                    TextButton(
                        onClick = {
                            showWebFileChooserDialog = false
                            pendingFilePathCallback?.onReceiveValue(null)
                            pendingFilePathCallback = null
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(if (isBangla) "বাতিল" else "Cancel")
                    }
                }
            },
            modifier = Modifier.testTag("portal_webview_file_chooser_dialog")
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickFillGovtStudentDialog(
    student: StudentRecord,
    customFields: List<CustomFieldDef>,
    customDropdownOptions: Map<String, List<String>> = emptyMap(),
    isBangla: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (StudentRecord) -> Unit
) {
    var nameEn by remember(student) { mutableStateOf(student.studentNameEn) }
    var nameBn by remember(student) { mutableStateOf(student.studentNameBn) }
    var dob by remember(student) { mutableStateOf(student.dateOfBirth) }
    var father by remember(student) { mutableStateOf(student.fatherNameEn) }
    var mother by remember(student) { mutableStateOf(student.motherNameEn) }
    var phone by remember(student) { mutableStateOf(student.guardianPhone) }
    var address by remember(student) { mutableStateOf(student.effectiveAddress()) }

    val customDrafts = remember(student, customFields) {
        mutableStateMapOf<String, String>().apply {
            GovtPortalHelper.PRESET_FIELDS.forEach { spec ->
                put(spec.id, GovtPortalHelper.resolveFieldValue(student, spec, customFields))
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isBangla) "পোর্টাল তথ্য পূরণ: ${student.primaryName()}"
                else "Quick Fill Govt Info: ${student.primaryName()}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = nameEn,
                        onValueChange = { nameEn = it },
                        label = { Text("Student Name (English)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = nameBn,
                        onValueChange = { nameBn = it },
                        label = { Text("Student Name (Bangla)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = dob,
                        onValueChange = { dob = it },
                        label = { Text("Date of Birth (YYYY-MM-DD / DD-MM-YYYY)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = father,
                        onValueChange = { father = it },
                        label = { Text("Father's Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = mother,
                        onValueChange = { mother = it },
                        label = { Text("Mother's Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Guardian Mobile (01...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Address (Village / Ward / Upazila)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    HorizontalDivider()
                }
                items(GovtPortalHelper.PRESET_FIELDS, key = { it.id }) { spec ->
                    val currentVal = customDrafts[spec.id].orEmpty()
                    val dropdownOpts = GovtPortalHelper.mergedDropdownOptions(
                        fieldId = spec.id,
                        label = spec.label(isBangla),
                        customOptionsByField = customDropdownOptions
                    )
                    if (dropdownOpts != null) {
                        var expanded by remember(spec.id) { mutableStateOf(false) }
                        ExposedDropdownMenuBox(
                            expanded = expanded,
                            onExpandedChange = { expanded = !expanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = currentVal,
                                onValueChange = { customDrafts[spec.id] = it },
                                readOnly = false,
                                label = { Text(spec.label(isBangla)) },
                                placeholder = { Text(if (isBangla) "নির্বাচন করুন" else "Select option") },
                                singleLine = true,
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryEditable)
                                    .fillMaxWidth()
                                    .testTag("quickfill_dropdown_${spec.id}")
                            )
                            ExposedDropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false }
                            ) {
                                dropdownOpts.forEach { opt ->
                                    DropdownMenuItem(
                                        text = { Text(opt) },
                                        onClick = {
                                            customDrafts[spec.id] = opt
                                            expanded = false
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = currentVal,
                            onValueChange = { customDrafts[spec.id] = it },
                            label = { Text(spec.label(isBangla)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    var nextStudent = student.copy(
                        studentNameEn = nameEn.trim(),
                        studentNameBn = nameBn.trim(),
                        dateOfBirth = dob.trim(),
                        fatherNameEn = father.trim(),
                        motherNameEn = mother.trim(),
                        guardianPhone = GovtPortalHelper.normalizeBdPhone11(phone).ifBlank { phone.trim() },
                        address = address.trim()
                    )
                    GovtPortalHelper.PRESET_FIELDS.forEach { spec ->
                        nextStudent = GovtPortalHelper.withPortalFieldUpdated(
                            student = nextStudent,
                            spec = spec,
                            newValue = customDrafts[spec.id].orEmpty(),
                            existingCustomFields = customFields
                        )
                    }
                    onSave(nextStudent)
                },
                enabled = !isSaving
            ) {
                Text(if (isBangla) "সংরক্ষণ" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBangla) "বাতিল" else "Cancel")
            }
        }
    )
}

@Composable
private fun CustomWebsiteManagerDialog(
    portals: List<CustomGovtPortal>,
    isAdmin: Boolean,
    isBangla: Boolean,
    onSavePortal: (CustomGovtPortal) -> Unit,
    onDeletePortal: (String) -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var editingId by remember { mutableStateOf<String?>(null) }
    var nameInput by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("") }
    var urlError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isBangla) "কাস্টম ওয়েবসাইট ম্যানেজার" else "Custom Portal Websites",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isAdmin) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text(if (isBangla) "ওয়েবসাইটের নাম (যেমন: DPE পোর্টাল)" else "Portal Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_portal_name_input")
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = {
                            urlInput = it
                            urlError = null
                        },
                        label = { Text("URL (https://...)") },
                        singleLine = true,
                        isError = urlError != null,
                        supportingText = urlError?.let { err -> { Text(err) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_portal_url_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val cleanName = nameInput.trim()
                                val cleanUrl = CustomGovtPortal.sanitizePortalUrl(urlInput)
                                if (cleanName.isBlank() || cleanUrl.isBlank()) {
                                    urlError = if (isBangla) "নাম এবং সঠিক https:// লিংক দিন।" else "Enter a valid name and https:// URL."
                                } else {
                                    onSavePortal(
                                        CustomGovtPortal(
                                            id = editingId ?: java.util.UUID.randomUUID().toString(),
                                            name = cleanName,
                                            url = cleanUrl,
                                            createdAtMs = System.currentTimeMillis()
                                        )
                                    )
                                    editingId = null
                                    nameInput = ""
                                    urlInput = ""
                                    urlError = null
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("custom_portal_save_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (editingId != null) {
                                    if (isBangla) "আপডেট করুন" else "Update"
                                } else {
                                    if (isBangla) "যোগ করুন" else "Add Website"
                                },
                                maxLines = 1
                            )
                        }
                        if (editingId != null) {
                            OutlinedButton(
                                onClick = {
                                    editingId = null
                                    nameInput = ""
                                    urlInput = ""
                                    urlError = null
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(if (isBangla) "বাতিল" else "Clear")
                            }
                        }
                    }
                    HorizontalDivider()
                }

                if (portals.isEmpty()) {
                    Text(
                        text = if (isBangla) "এখনো কোনো কাস্টম ওয়েবসাইট যোগ করা হয়নি।" else "No custom websites saved yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    portals.forEach { portal ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = portal.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = portal.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onOpenInBrowser(portal.url) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInBrowser,
                                        contentDescription = "Open ${portal.name}",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (isAdmin) {
                                    IconButton(
                                        onClick = {
                                            editingId = portal.id
                                            nameInput = portal.name
                                            urlInput = portal.url
                                            urlError = null
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit ${portal.name}"
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeletePortal(portal.id) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Delete ${portal.name}",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (isBangla) "বন্ধ করুন" else "Close")
            }
        }
    )
}
