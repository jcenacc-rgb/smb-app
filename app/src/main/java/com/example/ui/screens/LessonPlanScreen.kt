package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassLevels
import com.example.data.model.ExamTermConfig
import com.example.data.model.FormBadgeTier
import com.example.data.model.LessonPlanRecord
import com.example.data.model.LessonPlanStage
import com.example.data.model.NctbPedagogyCatalog
import com.example.data.model.PedagogySuggestionChip
import com.example.data.model.SchoolWorkspace
import com.example.data.model.StudentCoachingAnalytics
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.export.ReportExporter
import com.example.export.RoutineAndLessonExporter
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LessonPlanScreen(
    workspace: SchoolWorkspace?,
    teacherName: String,
    allStudents: List<StudentRecord>,
    subjects: List<SubjectDefinition>,
    examConfigs: List<ExamTermConfig>,
    savedPlans: List<LessonPlanRecord>,
    prefilledDraft: LessonPlanRecord? = null,
    isAdmin: Boolean = false,
    isSaving: Boolean = false,
    onSavePlan: (LessonPlanRecord, onSaved: (String) -> Unit) -> Unit,
    onDeletePlan: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isBn = LocalAppLanguage.current == AppLanguage.BN
    val todayText = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date()) }

    var editingPlan by remember { mutableStateOf(prefilledDraft) }
    var openedFromPrefill by remember { mutableStateOf(prefilledDraft != null) }
    var classFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDeletePlan by remember { mutableStateOf<LessonPlanRecord?>(null) }

    LaunchedEffect(prefilledDraft) {
        if (prefilledDraft != null) {
            editingPlan = prefilledDraft
            openedFromPrefill = true
        }
    }

    val handleBack: () -> Unit = {
        if (editingPlan != null && !openedFromPrefill) {
            editingPlan = null
        } else {
            onBack()
        }
    }

    BackHandler(onBack = handleBack)

    val sortedPlans = remember(savedPlans, classFilter) {
        savedPlans
            .filter { plan ->
                classFilter == null || plan.classLevel.equals(classFilter, ignoreCase = true)
            }
            .sortedByDescending { it.updatedAtMs }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = handleBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("lesson_plan_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.backButton
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = if (editingPlan != null) {
                                if (isBn) "পাঠ পরিকল্পনা সম্পাদক" else "Lesson Plan Builder"
                            } else {
                                if (isBn) "ডিজিটাল পাঠ পরিকল্পনা" else "Digital Lesson Plans"
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isBn) {
                                "NCTB ৩-ধাপ কাঠামো ও নিরাময়মূলক সহায়তা"
                            } else {
                                "NCTB 3-Stage Matrix & Remedial Support"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    if (editingPlan == null && isAdmin) {
                        FilledTonalButton(
                            onClick = {
                                openedFromPrefill = false
                                editingPlan = LessonPlanRecord(
                                    classLevel = classFilter ?: ClassLevels.ALL.getOrElse(1) { "Class 1" },
                                    teacherName = teacherName,
                                    dateText = todayText,
                                    durationText = "40 min",
                                    stages = LessonPlanRecord.defaultEmptyStages()
                                )
                            },
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .testTag("lesson_plan_new_top_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isBn) "নতুন" else "New")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            val activeDraft = editingPlan
            if (activeDraft == null) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .align(Alignment.TopCenter),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "lp_hero_card") {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isBn) "শিক্ষক পাঠ পরিকল্পনা সহায়ক" else "NCTB Lesson Plan Workspace",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = if (isBn) {
                                        "নতুন খালি ফর্ম দিয়ে শুরু করুন অথবা পূর্বের পাঠ কপি করে দ্রুত শ্রেণি অনুযায়ী পাঠ পরিকল্পনা তৈরি, প্রিন্ট (PDF) ও শেয়ার করুন।"
                                    } else {
                                        "Start with clean editable fields or duplicate an earlier plan, pick weak students automatically, and print/share as A4 PDF."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f)
                                )
                                if (isAdmin) {
                                    Button(
                                        onClick = {
                                            openedFromPrefill = false
                                            editingPlan = LessonPlanRecord(
                                                classLevel = classFilter ?: ClassLevels.ALL.getOrElse(1) { "Class 1" },
                                                teacherName = teacherName,
                                                dateText = todayText,
                                                durationText = "40 min",
                                                stages = LessonPlanRecord.defaultEmptyStages()
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("lesson_plan_create_new_button")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (isBn) "নতুন পাঠ পরিকল্পনা তৈরি করুন" else "Create New Lesson Plan")
                                    }
                                }
                            }
                        }
                    }

                    item(key = "lp_class_filter") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = classFilter == null,
                                onClick = { classFilter = null },
                                label = { Text(if (isBn) "সকল শ্রেণি" else "All Classes") }
                            )
                            ClassLevels.ALL.forEach { cls ->
                                FilterChip(
                                    selected = classFilter == cls,
                                    onClick = { classFilter = if (classFilter == cls) null else cls },
                                    label = { Text(strings.localizeClass(cls)) }
                                )
                            }
                        }
                    }

                    if (sortedPlans.isEmpty()) {
                        item(key = "lp_empty") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MenuBook,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = if (isBn) "এখনো কোনো সংরক্ষিত পাঠ পরিকল্পনা নেই" else "No saved lesson plans yet",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isBn) {
                                            "উপরের বোতাম চাপুন অথবা ক্লাস রুটিন থেকে সরাসরি পাঠ পরিকল্পনা শুরু করুন।"
                                        } else {
                                            "Tap 'Create New Lesson Plan' above or launch directly from any Class Routine period."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(
                            items = sortedPlans,
                            key = { it.id.ifBlank { "${it.classLevel}_${it.subjectName}_${it.updatedAtMs}" } }
                        ) { plan ->
                            SavedLessonPlanCard(
                                plan = plan,
                                isBangla = isBn,
                                isAdmin = isAdmin,
                                onEdit = {
                                    openedFromPrefill = false
                                    editingPlan = plan
                                },
                                onDuplicate = {
                                    openedFromPrefill = false
                                    editingPlan = plan.copy(
                                        id = "",
                                        dateText = todayText,
                                        teacherName = teacherName.ifBlank { plan.teacherName },
                                        updatedAtMs = 0L
                                    )
                                    Toast.makeText(
                                        context,
                                        if (isBn) "পূর্বের পাঠ পরিকল্পনা কপি হয়েছে — সম্পাদনা করে সেভ করুন" else "Duplicated plan — review & save",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                onPrintPdf = {
                                    val bytes = RoutineAndLessonExporter.buildLessonPlanPdfBytes(
                                        workspace = workspace,
                                        plan = plan,
                                        isBangla = isBn
                                    )
                                    val safeSub = plan.subjectName.replace(Regex("[^A-Za-z0-9_]+"), "_").ifBlank { "plan" }
                                    ReportExporter.shareFile(
                                        context = context,
                                        fileName = "lesson_plan_${plan.classLevel.replace(" ", "_")}_$safeSub.pdf",
                                        mimeType = "application/pdf",
                                        bytes = bytes,
                                        chooserTitle = if (isBn) "পাঠ পরিকল্পনা PDF শেয়ার / প্রিন্ট" else "Share / Print Lesson Plan PDF"
                                    )
                                },
                                onDelete = { pendingDeletePlan = plan }
                            )
                        }
                    }
                }
            } else {
                LessonPlanEditorBody(
                    initialPlan = activeDraft,
                    workspace = workspace,
                    allStudents = allStudents,
                    subjects = subjects,
                    examConfigs = examConfigs,
                    isBangla = isBn,
                    isAdmin = isAdmin,
                    isSaving = isSaving,
                    onUpdateDraft = { editingPlan = it },
                    onSavePlan = { planToSave ->
                        onSavePlan(planToSave) { savedId ->
                            if (savedId.isNotBlank()) {
                                editingPlan = planToSave.copy(id = savedId)
                            }
                            if (openedFromPrefill) {
                                openedFromPrefill = false
                            }
                            Toast.makeText(
                                context,
                                if (isBn) "পাঠ পরিকল্পনা সংরক্ষিত হয়েছে!" else "Lesson plan saved!",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onExportPdf = { planToPrint ->
                        val bytes = RoutineAndLessonExporter.buildLessonPlanPdfBytes(
                            workspace = workspace,
                            plan = planToPrint,
                            isBangla = isBn
                        )
                        val safeSub = planToPrint.subjectName.replace(Regex("[^A-Za-z0-9_]+"), "_").ifBlank { "plan" }
                        ReportExporter.shareFile(
                            context = context,
                            fileName = "lesson_plan_${planToPrint.classLevel.replace(" ", "_")}_$safeSub.pdf",
                            mimeType = "application/pdf",
                            bytes = bytes,
                            chooserTitle = if (isBn) "পাঠ পরিকল্পনা PDF শেয়ার / প্রিন্ট" else "Share / Print Lesson Plan PDF"
                        )
                    },
                    onShareText = { planToShare ->
                        val shareText = RoutineAndLessonExporter.buildLessonPlanShareText(
                            plan = planToShare,
                            schoolName = workspace?.schoolName.orEmpty(),
                            isBangla = isBn
                        )
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(
                            Intent.createChooser(
                                intent,
                                if (isBn) "পাঠ পরিকল্পনা শেয়ার করুন" else "Share Lesson Plan"
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .align(Alignment.TopCenter)
                )
            }
        }
    }

    val toDelete = pendingDeletePlan
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeletePlan = null },
            title = {
                Text(if (isBn) "পাঠ পরিকল্পনা মুছবেন?" else "Delete Lesson Plan?")
            },
            text = {
                Text(
                    if (isBn) {
                        "${strings.localizeClass(toDelete.classLevel)} • ${toDelete.subjectName.ifBlank { "—" }} (${toDelete.lessonTitle.ifBlank { "শিরোনামহীন" }}) মুছে ফেলা হবে।"
                    } else {
                        "Delete ${toDelete.classLevel} • ${toDelete.subjectName.ifBlank { "—" }} (${toDelete.lessonTitle.ifBlank { "Untitled" }})?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeletePlan = null
                        if (toDelete.id.isNotBlank()) {
                            onDeletePlan(toDelete.id)
                        }
                    }
                ) {
                    Text(if (isBn) "মুছুন" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePlan = null }) {
                    Text(strings.cancelButton)
                }
            }
        )
    }
}

@Composable
private fun SavedLessonPlanCard(
    plan: LessonPlanRecord,
    isBangla: Boolean,
    isAdmin: Boolean = false,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onPrintPdf: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lesson_plan_card_${plan.id}")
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
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${strings.localizeClass(plan.classLevel)} • ${plan.subjectName.ifBlank { if (isBangla) "বিষয়" else "Subject" }}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (plan.dateText.isNotBlank()) {
                    Text(
                        text = plan.dateText,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = plan.lessonTitle.ifBlank {
                    if (isBangla) "শিরোনামহীন পাঠ পরিকল্পনা" else "Untitled Lesson Plan"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            val metaLine = listOfNotNull(
                plan.teacherName.takeIf { it.isNotBlank() },
                plan.durationText.takeIf { it.isNotBlank() },
                if (plan.remedialStudentNames.isNotEmpty()) {
                    if (isBangla) "নিরাময়: ${plan.remedialStudentNames.size} জন" else "Remedial: ${plan.remedialStudentNames.size}"
                } else null
            ).joinToString(" • ")

            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalButton(
                    onClick = onEdit,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (isAdmin) (if (isBangla) "খুলুন" else "Open") else (if (isBangla) "দেখুন" else "View"),
                        maxLines = 1
                    )
                }
                if (isAdmin) {
                    OutlinedButton(
                        onClick = onDuplicate,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(48.dp)
                            .testTag("lesson_plan_duplicate_button_${plan.id}")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBangla) "কপি করুন" else "Duplicate", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                IconButton(
                    onClick = onPrintPdf,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Print,
                        contentDescription = if (isBangla) "PDF প্রিন্ট" else "Print PDF",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                if (isAdmin) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = if (isBangla) "মুছুন" else "Delete",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LessonPlanEditorBody(
    initialPlan: LessonPlanRecord,
    workspace: SchoolWorkspace?,
    allStudents: List<StudentRecord>,
    subjects: List<SubjectDefinition>,
    examConfigs: List<ExamTermConfig>,
    isBangla: Boolean,
    isAdmin: Boolean = false,
    isSaving: Boolean,
    onUpdateDraft: (LessonPlanRecord) -> Unit,
    onSavePlan: (LessonPlanRecord) -> Unit,
    onExportPdf: (LessonPlanRecord) -> Unit,
    onShareText: (LessonPlanRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val draft = initialPlan

    val classStudents = remember(allStudents, draft.classLevel) {
        allStudents
            .filter { it.classLevel.equals(draft.classLevel, ignoreCase = true) }
            .sortedBy { it.rollSortKey() }
    }

    val nctbChips = remember(draft.subjectName) {
        NctbPedagogyCatalog.chipsForSubject(draft.subjectName)
    }

    val commonSubjectsForClass = remember(subjects, draft.classLevel) {
        val customNames = subjects
            .filter { it.appliesToClass(draft.classLevel) }
            .map { it.name.trim() }
            .filter { it.isNotBlank() }
        val defaults = listOf(
            "বাংলা",
            "English",
            "প্রাথমিক গণিত",
            "প্রাথমিক বিজ্ঞান",
            "বাংলাদেশ ও বিশ্বপরিচয়",
            "ধর্ম ও নৈতিক শিক্ষা"
        )
        (customNames + defaults).distinct()
    }

    fun applyChipToDraft(chip: PedagogySuggestionChip) {
        val snippet = chip.snippet(isBangla)
        fun append(cur: String): String =
            if (cur.isBlank()) snippet else "$cur\n• $snippet"

        val next = when (chip.targetSection) {
            "OUTCOME" -> draft.copy(learningOutcomes = append(draft.learningOutcomes))
            "METHODS" -> draft.copy(methodsTechniques = append(draft.methodsTechniques))
            "AIDS" -> draft.copy(teachingAids = append(draft.teachingAids))
            "PREP_TEACHER" -> draft.copy(
                stages = draft.stages.map {
                    if (it.stageKey == "PREP") it.copy(teacherActivity = append(it.teacherActivity)) else it
                }
            )
            "PRESENT_TEACHER" -> draft.copy(
                stages = draft.stages.map {
                    if (it.stageKey == "PRESENT") it.copy(teacherActivity = append(it.teacherActivity)) else it
                }
            )
            "EVAL_TEACHER" -> draft.copy(
                stages = draft.stages.map {
                    if (it.stageKey == "EVAL") it.copy(teacherActivity = append(it.teacherActivity)) else it
                }
            )
            "REMEDIAL" -> draft.copy(remedialNotes = append(draft.remedialNotes))
            else -> draft.copy(learningOutcomes = append(draft.learningOutcomes))
        }
        onUpdateDraft(next)
    }

    fun autoPickWeakStudents() {
        if (classStudents.isEmpty()) {
            Toast.makeText(
                context,
                if (isBangla) "${strings.localizeClass(draft.classLevel)}-এ কোনো শিক্ষার্থী পাওয়া যায়নি" else "No students enrolled in ${draft.classLevel}",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val groupSummary = StudentCoachingAnalytics.buildGroupSummary(
            students = classStudents,
            allYearStudents = allStudents,
            subjects = subjects,
            examConfigs = examConfigs,
            isBangla = isBangla
        )
        val cleanSub = draft.subjectName.trim().lowercase(Locale.ROOT)
        val picked = classStudents.mapNotNull { stu ->
            val prof = groupSummary.profilesByStudentId[stu.id]
            val subMetric = if (cleanSub.isNotBlank()) {
                prof?.subjectMetrics?.firstOrNull { metric ->
                    val mLow = metric.subjectName.trim().lowercase(Locale.ROOT)
                    mLow == cleanSub || mLow.contains(cleanSub) || cleanSub.contains(mLow)
                }
            } else null

            val isWeakInSubject = subMetric != null &&
                (subMetric.failCount > 0 || subMetric.absCount > 0 || (subMetric.avgPct in 1..49))
            val isAtRiskOverall = prof != null &&
                (prof.formTier == FormBadgeTier.AT_RISK ||
                    prof.formTier == FormBadgeTier.WATCH ||
                    prof.totalFailures > 0 ||
                    ((prof.examAvgPct ?: prof.overallPct) in 1..49))
            val lowAttendance = stu.totalSchoolDays > 0L && stu.attendancePercentage() < 75

            if (isWeakInSubject || isAtRiskOverall || lowAttendance) {
                val urgency = (subMetric?.failCount ?: 0) * 100 +
                    (100 - (subMetric?.avgPct ?: prof?.examAvgPct ?: prof?.overallPct ?: 50))
                stu to urgency
            } else null
        }
            .sortedByDescending { it.second }
            .take(12)
            .map { it.first }

        if (picked.isEmpty()) {
            Toast.makeText(
                context,
                if (isBangla) "স্বয়ংক্রিয়ভাবে ঝুঁকিপূর্ণ শিক্ষার্থী পাওয়া যায়নি; নিচে থেকে হাতে বেছে নিন।" else "No weak/at-risk students flagged automatically; select manually below.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val mergedIds = (draft.remedialStudentIds + picked.map { it.id }).distinct()
        val idToStu = classStudents.associateBy { it.id }
        val mergedNames = mergedIds.mapNotNull { id ->
            idToStu[id]?.let { s ->
                val roll = s.rollNumber.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                "${s.primaryName().ifBlank { "Student" }}$roll"
            }
        }
        onUpdateDraft(
            draft.copy(
                remedialStudentIds = mergedIds,
                remedialStudentNames = mergedNames
            )
        )
        Toast.makeText(
            context,
            if (isBangla) "${picked.size} জন দুর্বল শিক্ষার্থী বাছাই করা হয়েছে" else "Picked ${picked.size} weak/at-risk student(s)",
            Toast.LENGTH_SHORT
        ).show()
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Class & Subject Metadata
        item(key = "lp_meta_card") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isBnLabel(isBangla)) "১. পাঠ পরিচিতি (শ্রেণি, বিষয় ও সময়)" else "1. Lesson Metadata",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ClassLevels.ALL.forEach { cls ->
                            FilterChip(
                                selected = draft.classLevel.equals(cls, ignoreCase = true),
                                enabled = isAdmin,
                                onClick = { if (isAdmin) onUpdateDraft(draft.copy(classLevel = cls)) },
                                label = { Text(strings.localizeClass(cls)) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = draft.subjectName,
                        onValueChange = { if (isAdmin) onUpdateDraft(draft.copy(subjectName = it)) },
                        readOnly = !isAdmin,
                        label = { Text(if (isBangla) "বিষয়ের নাম" else "Subject Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lesson_plan_subject_input")
                    )

                    if (isAdmin) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            commonSubjectsForClass.take(8).forEach { subOpt ->
                                AssistChip(
                                    onClick = { onUpdateDraft(draft.copy(subjectName = subOpt)) },
                                    label = { Text(subOpt, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = draft.lessonTitle,
                        onValueChange = { if (isAdmin) onUpdateDraft(draft.copy(lessonTitle = it)) },
                        readOnly = !isAdmin,
                        label = { Text(if (isBangla) "পাঠের শিরোনাম / অধ্যায়" else "Lesson Title / Chapter") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lesson_plan_title_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = draft.dateText,
                            onValueChange = { if (isAdmin) onUpdateDraft(draft.copy(dateText = it)) },
                            readOnly = !isAdmin,
                            label = { Text(if (isBangla) "তারিখ" else "Date") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.durationText,
                            onValueChange = { if (isAdmin) onUpdateDraft(draft.copy(durationText = it)) },
                            readOnly = !isAdmin,
                            label = { Text(if (isBangla) "সময়কাল" else "Time / Duration") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = draft.teacherName,
                        onValueChange = { if (isAdmin) onUpdateDraft(draft.copy(teacherName = it)) },
                        readOnly = !isAdmin,
                        label = { Text(if (isBangla) "শিক্ষকের নাম" else "Teacher Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 2. Subject-Aware NCTB Quick Suggestion Chips
        if (isAdmin) {
            item(key = "lp_nctb_chips") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isBangla) {
                                    "NCTB বিষয়ভিত্তিক দ্রুত পরামর্শ (ট্যাপ করলে যুক্ত হবে)"
                                } else {
                                    "NCTB Pedagogy Quick-Fill Chips (Tap to Append)"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            nctbChips.forEachIndexed { idx, chip ->
                                AssistChip(
                                    onClick = { applyChipToDraft(chip) },
                                    label = { Text("+ ${chip.label(isBangla)}") },
                                    modifier = Modifier.testTag("lesson_plan_nctb_chip_$idx")
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Outcomes, Methods & Teaching Aids (Empty editable by default)
        item(key = "lp_outcomes_methods") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isBangla) "২. শিখনফল, পদ্ধতি ও উপকরণ" else "2. Outcomes, Methods & Teaching Aids",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = draft.learningOutcomes,
                        onValueChange = { if (isAdmin) onUpdateDraft(draft.copy(learningOutcomes = it)) },
                        readOnly = !isAdmin,
                        label = { Text(if (isBangla) "শিখনফল (Learning Outcomes)" else "Learning Outcomes") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lesson_plan_outcomes_input")
                    )
                    OutlinedTextField(
                        value = draft.methodsTechniques,
                        onValueChange = { if (isAdmin) onUpdateDraft(draft.copy(methodsTechniques = it)) },
                        readOnly = !isAdmin,
                        label = { Text(if (isBangla) "শিক্ষণ পদ্ধতি ও কৌশল" else "Teaching Methods & Techniques") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lesson_plan_methods_input")
                    )
                    OutlinedTextField(
                        value = draft.teachingAids,
                        onValueChange = { if (isAdmin) onUpdateDraft(draft.copy(teachingAids = it)) },
                        readOnly = !isAdmin,
                        label = { Text(if (isBangla) "শিক্ষা উপকরণ (Teaching Aids)" else "Teaching Aids / Materials") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lesson_plan_aids_input")
                    )
                }
            }
        }

        // 4. 3 Editable Lesson Delivery Stages
        items(
            items = draft.stages.ifEmpty { LessonPlanRecord.defaultEmptyStages() },
            key = { it.stageKey }
        ) { stage ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(18.dp),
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
                        Text(
                            text = stage.localizedTitle(isBangla),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = stage.durationMinutes,
                            onValueChange = { newDur ->
                                if (isAdmin) {
                                    val nextStages = draft.stages.map {
                                        if (it.stageKey == stage.stageKey) it.copy(durationMinutes = newDur) else it
                                    }
                                    onUpdateDraft(draft.copy(stages = nextStages))
                                }
                            },
                            readOnly = !isAdmin,
                            label = { Text(if (isBangla) "সময়" else "Time") },
                            singleLine = true,
                            modifier = Modifier.width(120.dp)
                        )
                    }

                    OutlinedTextField(
                        value = stage.teacherActivity,
                        onValueChange = { newTxt ->
                            if (isAdmin) {
                                val nextStages = draft.stages.map {
                                    if (it.stageKey == stage.stageKey) it.copy(teacherActivity = newTxt) else it
                                }
                                onUpdateDraft(draft.copy(stages = nextStages))
                            }
                        },
                        readOnly = !isAdmin,
                        label = { Text(if (isBangla) "শিক্ষকের কার্যক্রম" else "Teacher Activity") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = stage.studentActivity,
                        onValueChange = { newTxt ->
                            if (isAdmin) {
                                val nextStages = draft.stages.map {
                                    if (it.stageKey == stage.stageKey) it.copy(studentActivity = newTxt) else it
                                }
                                onUpdateDraft(draft.copy(stages = nextStages))
                            }
                        },
                        readOnly = !isAdmin,
                        label = { Text(if (isBangla) "শিক্ষার্থীর কার্যক্রম" else "Student Activity") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 5. Remedial Corner with Auto-Pick Weak Students
        item(key = "lp_remedial_corner") {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isBangla) "নিরাময়মূলক সহায়তা কর্নার (Remedial Corner)" else "Remedial Support Corner",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = draft.remedialMinutes,
                            onValueChange = { if (isAdmin) onUpdateDraft(draft.copy(remedialMinutes = it)) },
                            readOnly = !isAdmin,
                            label = { Text(if (isBangla) "নিরাময় সময় (মিনিট)" else "Extra Minutes") },
                            singleLine = true,
                            modifier = Modifier.width(145.dp)
                        )
                        if (isAdmin) {
                            FilledTonalButton(
                                onClick = ::autoPickWeakStudents,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("lesson_plan_auto_pick_weak_button")
                            ) {
                                Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isBangla) "দুর্বল শিক্ষার্থী বাছাই" else "Auto-Pick Weak Students",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (classStudents.isNotEmpty()) {
                        Text(
                            text = if (isBangla) {
                                "নিরাময় শিক্ষার্থী নির্বাচন (${draft.remedialStudentIds.size} জন নির্বাচিত):"
                            } else {
                                "Target Remedial Students (${draft.remedialStudentIds.size} selected):"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            classStudents.forEach { stu ->
                                val selected = stu.id in draft.remedialStudentIds
                                val roll = stu.rollNumber.takeIf { it.isNotBlank() }?.let { "($it) " } ?: ""
                                val chipLabel = "$roll${stu.primaryName().ifBlank { "Student" }}"
                                FilterChip(
                                    selected = selected,
                                    enabled = isAdmin,
                                    onClick = {
                                        if (isAdmin) {
                                            val nextIds = if (selected) {
                                                draft.remedialStudentIds.filterNot { it == stu.id }
                                            } else {
                                                (draft.remedialStudentIds + stu.id).distinct()
                                            }
                                            val idMap = classStudents.associateBy { it.id }
                                            val nextNames = nextIds.mapNotNull { id ->
                                                idMap[id]?.let { s ->
                                                    val r = s.rollNumber.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                                                    "${s.primaryName().ifBlank { "Student" }}$r"
                                                }
                                            }
                                            onUpdateDraft(
                                                draft.copy(
                                                    remedialStudentIds = nextIds,
                                                    remedialStudentNames = nextNames
                                                )
                                            )
                                        }
                                    },
                                    label = { Text(chipLabel, maxLines = 1) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = draft.remedialNotes,
                        onValueChange = { if (isAdmin) onUpdateDraft(draft.copy(remedialNotes = it)) },
                        readOnly = !isAdmin,
                        label = { Text(if (isBangla) "নিরাময়মূলক পরিকল্পনা ও কৌশল" else "Remedial Action Notes") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lesson_plan_remedial_notes_input")
                    )
                }
            }
        }

        // 6. Save, Print PDF & Share Text Actions
        item(key = "lp_actions_footer") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isAdmin) {
                    Button(
                        onClick = { onSavePlan(draft) },
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("lesson_plan_save_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBangla) "পাঠ পরিকল্পনা সংরক্ষণ করুন" else "Save Lesson Plan")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onExportPdf(draft) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("lesson_plan_pdf_button")
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBangla) "A4 প্রিন্ট / PDF" else "A4 Print / PDF")
                    }
                    OutlinedButton(
                        onClick = { onShareText(draft) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("lesson_plan_share_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBangla) "টেক্সট শেয়ার" else "Share Text")
                    }
                }
            }
        }
    }
}

private fun isBnLabel(isBangla: Boolean): Boolean = isBangla
