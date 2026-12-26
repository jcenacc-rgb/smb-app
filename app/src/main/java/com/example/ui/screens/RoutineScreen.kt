package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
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
import com.example.data.model.LessonPlanRecord
import com.example.data.model.PinAccountRecord
import com.example.data.model.PinAccountRoles
import com.example.data.model.RoutinePeriodSlot
import com.example.data.model.SchoolRoutineDoc
import com.example.data.model.SchoolWorkspace
import com.example.data.model.SmartRoutineDefaults
import com.example.data.model.SubjectDefinition
import com.example.data.model.TeacherApprovalStatuses
import com.example.data.model.generateShortId
import com.example.export.ReportExporter
import com.example.export.RoutineAndLessonExporter
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineScreen(
    workspace: SchoolWorkspace?,
    teacherName: String,
    isAdmin: Boolean,
    savedRoutines: List<SchoolRoutineDoc>,
    isSaving: Boolean,
    onSaveRoutine: (SchoolRoutineDoc) -> Unit,
    onResetClassRoutine: (String) -> Unit,
    onCreateLessonPlanFromPeriod: (LessonPlanRecord) -> Unit,
    onBack: () -> Unit,
    subjects: List<SubjectDefinition> = emptyList(),
    examConfigs: List<ExamTermConfig> = emptyList(),
    pinAccounts: List<PinAccountRecord> = emptyList(),
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isBn = LocalAppLanguage.current == AppLanguage.BN

    val mergedRoutines = remember(savedRoutines, workspace?.schoolId) {
        SmartRoutineDefaults.mergedAllClassRoutines(savedRoutines, workspace?.schoolId.orEmpty())
    }

    val (todayKey, tomorrowKey) = remember { SmartRoutineDefaults.todayAndTomorrowDayKeys() }
    val initialDay = remember(todayKey) {
        if (todayKey in setOf("SUN", "MON", "TUE", "WED", "THU")) todayKey else "SUN"
    }

    var selectedClass by rememberSaveable { mutableStateOf(ClassLevels.ALL.getOrElse(1) { "Class 1" }) }
    var selectedDayKey by rememberSaveable { mutableStateOf(initialDay) }
    var showMyClassesOnly by rememberSaveable { mutableStateOf(false) }

    var editingSlot by remember { mutableStateOf<RoutinePeriodSlot?>(null) }
    var isAddingNewSlot by remember { mutableStateOf(false) }
    var showShiftEditor by remember { mutableStateOf(false) }
    var showPrintMenuDialog by remember { mutableStateOf(false) }

    val teacherNameCandidates = remember(teacherName) {
        listOf(teacherName.trim()).filter { it.length >= 2 }
    }
    val upcomingMyClasses by remember(mergedRoutines, teacherNameCandidates) {
        derivedStateOf {
            SmartRoutineDefaults.findMyUpcomingClasses(mergedRoutines, teacherNameCandidates)
        }
    }

    val activeRoutine by remember(mergedRoutines, selectedClass) {
        derivedStateOf {
            mergedRoutines.firstOrNull { it.classLevel.equals(selectedClass, ignoreCase = true) }
                ?: SmartRoutineDefaults.defaultRoutineForClass(selectedClass, workspace?.schoolId.orEmpty())
        }
    }
    val activePeriods by remember(activeRoutine, selectedDayKey) {
        derivedStateOf { activeRoutine.dayPeriods(selectedDayKey) }
    }

    val classSubjectOptions by remember(subjects, examConfigs, selectedClass, activeRoutine) {
        derivedStateOf {
            val fromSubjects = subjects
                .filter { sub -> sub.coveredClasses().any { it.equals(selectedClass, ignoreCase = true) } }
                .mapNotNull { it.name.trim().takeIf(String::isNotBlank) }
            val fromExamConfigs = examConfigs.flatMap { it.subjects }
                .filter { it.appliesToClass(selectedClass) }
                .mapNotNull { it.subjectName.trim().takeIf(String::isNotBlank) }
            val fromRoutine = activeRoutine.days.flatMap { it.periods }
                .filterNot { it.isBreak }
                .mapNotNull { it.subjectName.trim().takeIf(String::isNotBlank) }
            (fromSubjects + fromExamConfigs + fromRoutine).distinctBy { it.lowercase(Locale.ROOT) }
        }
    }

    val approvedTeacherOptions by remember(workspace?.teachers, pinAccounts, teacherName) {
        derivedStateOf {
            val fromWorkspace = workspace?.teachers.orEmpty()
                .filter { it.normalizedApprovalStatus() == TeacherApprovalStatuses.APPROVED }
                .mapNotNull { it.effectiveDisplayName().trim().takeIf(String::isNotBlank) }
            val fromPins = pinAccounts
                .filter {
                    it.normalizedRole() == PinAccountRoles.TEACHER &&
                        it.normalizedStatus() == TeacherApprovalStatuses.APPROVED
                }
                .mapNotNull { it.fullName.trim().takeIf(String::isNotBlank) }
            val currentClean = listOfNotNull(teacherName.trim().takeIf(String::isNotBlank))
            (fromWorkspace + fromPins + currentClean).distinctBy { it.lowercase(Locale.ROOT) }
        }
    }

    fun buildPrefilledPlan(classLevel: String, slot: RoutinePeriodSlot, dayOffset: Int = 0): LessonPlanRecord {
        val cal = Calendar.getInstance().apply { if (dayOffset != 0) add(Calendar.DAY_OF_YEAR, dayOffset) }
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(cal.time)
        return LessonPlanRecord(
            classLevel = classLevel,
            subjectName = slot.subjectName,
            teacherName = slot.teacherName.ifBlank { teacherName },
            dateText = dateStr,
            durationText = slot.effectiveTimeRange()
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("routine_back_button")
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
                            text = if (isBn) "স্মার্ট ক্লাস রুটিন" else "Smart Class Routine",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isBn) "রবিবার – বৃহস্পতিবার • ডাবল শিফট" else "Sunday – Thursday • 2-Shift BD Primary",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showPrintMenuDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("routine_print_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Print,
                            contentDescription = if (isBn) "রুটিন প্রিন্ট / PDF" else "Print / Export PDF"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 920.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Smart Teacher Upcoming Class Reminder Banner
                if (upcomingMyClasses.isNotEmpty()) {
                    val todayCount = upcomingMyClasses.count { it.isToday }
                    val tomorrowCount = upcomingMyClasses.count { it.isTomorrow }
                    item(key = "routine_upcoming_banner") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = if (isBn) "আপনার নির্ধারিত ক্লাস রিমাইন্ডার" else "Your Assigned Class Reminder",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isBn) {
                                            "আজ ($todayKey): $todayCount টি ক্লাস  •  আগামীকাল ($tomorrowKey): $tomorrowCount টি ক্লাস"
                                        } else {
                                            "Today ($todayKey): $todayCount class(es)  •  Tomorrow ($tomorrowKey): $tomorrowCount class(es)"
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { showMyClassesOnly = !showMyClassesOnly },
                                    modifier = Modifier.height(42.dp).testTag("routine_my_classes_toggle")
                                ) {
                                    Text(
                                        text = if (showMyClassesOnly) (if (isBn) "সকল শ্রেণি" else "All Classes")
                                        else (if (isBn) "আমার ক্লাস" else "My Classes"),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item(key = "routine_filter_chip_row") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            FilterChip(
                                selected = showMyClassesOnly,
                                onClick = { showMyClassesOnly = !showMyClassesOnly },
                                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(if (isBn) "শুধু আমার ক্লাস ($teacherName)" else "My Classes ($teacherName)") },
                                modifier = Modifier.testTag("routine_my_classes_toggle")
                            )
                        }
                    }
                }

                if (showMyClassesOnly) {
                    item(key = "my_classes_header") {
                        Text(
                            text = if (isBn) "আমার নির্ধারিত ক্লাসসমূহ (আজ ও আগামীকাল)" else "My Scheduled Classes (Today & Tomorrow)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (upcomingMyClasses.isEmpty()) {
                        item(key = "my_classes_empty") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isBn) {
                                        "আজ বা আগামীকালের কোনো পিরিয়ডে '$teacherName' এর নাম নির্ধারিত নেই। অ্যাডমিন প্রতিটি পিরিয়ডে শিক্ষকের নাম যুক্ত করতে পারবেন।"
                                    } else {
                                        "No periods assigned to '$teacherName' for today/tomorrow yet. Admin can assign teachers in any period."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(upcomingMyClasses, key = { "${it.dayKey}_${it.classLevel}_${it.slot.slotId}" }) { item ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = if (item.isToday) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = (if (item.isToday) (if (isBn) "আজ" else "TODAY") else (if (isBn) "আগামীকাল" else "TOMORROW")) +
                                                    " • ${SmartRoutineDefaults.dayLabel(item.dayKey, isBn)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        Text(
                                            text = item.slot.effectiveTimeRange(),
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = "${item.classLevel} • ${item.slot.effectiveSubjectOrBreak(isBn)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    FilledTonalButton(
                                        onClick = {
                                            onCreateLessonPlanFromPeriod(
                                                buildPrefilledPlan(item.classLevel, item.slot, if (item.isTomorrow) 1 else 0)
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.EventNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isBn) "এই ক্লাসের পাঠ পরিকল্পনা তৈরি করুন" else "Create Lesson Plan for This Class")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // 2. Class Selector Tabs
                    item(key = "routine_class_tabs") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ClassLevels.ALL.forEach { cls ->
                                FilterChip(
                                    selected = cls == selectedClass,
                                    onClick = { selectedClass = cls },
                                    label = { Text(strings.localizeClass(cls)) },
                                    modifier = Modifier.testTag("routine_class_chip_${cls.replace(" ", "_")}")
                                )
                            }
                        }
                    }

                    // 3. Weekday Selector Tabs (Sunday - Thursday)
                    item(key = "routine_day_tabs") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SmartRoutineDefaults.WEEK_DAYS.forEach { (dKey, bnName, enName) ->
                                val isToday = dKey == todayKey
                                FilterChip(
                                    selected = dKey == selectedDayKey,
                                    onClick = { selectedDayKey = dKey },
                                    label = {
                                        val suffix = if (isToday) (if (isBn) " (আজ)" else " (Today)") else ""
                                        Text((if (isBn) bnName else enName) + suffix)
                                    },
                                    modifier = Modifier.testTag("routine_day_chip_$dKey")
                                )
                            }
                        }
                    }

                    // 4. Shift Header & Admin Controls
                    item(key = "routine_shift_header") {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = strings.localizeClass(selectedClass),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = activeRoutine.shiftLabel.ifBlank {
                                            SmartRoutineDefaults.defaultShiftLabel(selectedClass, isBn)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isAdmin) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(
                                            onClick = { showShiftEditor = true },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit Shift Label")
                                        }
                                        IconButton(
                                            onClick = { onResetClassRoutine(selectedClass) },
                                            enabled = !isSaving,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset Default Routine")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 5. Periods for Active Class & Day
                    items(activePeriods, key = { "${selectedClass}_${selectedDayKey}_${it.slotId}" }) { slot ->
                        if (slot.isBreak) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = slot.effectiveSubjectOrBreak(isBn),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                        Text(
                                            text = slot.effectiveTimeRange(),
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }
                                    if (isAdmin) {
                                        IconButton(
                                            onClick = { isAddingNewSlot = false; editingSlot = slot },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit Break")
                                        }
                                    }
                                }
                            }
                        } else {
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
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = if (isBn) "${slot.periodNumber}ম পিরিয়ড" else "Period ${slot.periodNumber}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                                Text(
                                                    text = slot.effectiveTimeRange(),
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        if (isAdmin) {
                                            IconButton(
                                                onClick = { isAddingNewSlot = false; editingSlot = slot },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("routine_edit_slot_${slot.slotId}")
                                            ) {
                                                Icon(Icons.Rounded.Edit, contentDescription = "Edit Period")
                                            }
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                        Column {
                                            Text(
                                                text = slot.effectiveSubjectOrBreak(isBn),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (slot.teacherName.isNotBlank()) {
                                                    "${if (isBn) "শিক্ষক:" else "Teacher:"} ${slot.teacherName}"
                                                } else {
                                                    if (isBn) "শিক্ষক নির্ধারিত নয়" else "Teacher not assigned yet"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    FilledTonalButton(
                                        onClick = {
                                            onCreateLessonPlanFromPeriod(buildPrefilledPlan(selectedClass, slot))
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("routine_create_lesson_plan_${slot.slotId}")
                                    ) {
                                        Icon(Icons.Rounded.EventNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isBn) "পাঠ পরিকল্পনা তৈরি করুন" else "Create Lesson Plan")
                                    }
                                }
                            }
                        }
                    }

                    if (isAdmin) {
                        item(key = "routine_add_period_btn") {
                            OutlinedButton(
                                onClick = {
                                    isAddingNewSlot = true
                                    editingSlot = RoutinePeriodSlot(
                                        slotId = generateShortId("per"),
                                        periodNumber = activePeriods.count { !it.isBreak } + 1,
                                        startTime = "10:00 AM",
                                        endTime = "10:40 AM"
                                    )
                                },
                                enabled = !isSaving,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("routine_add_period_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isBn) "নতুন পিরিয়ড / বিরতি যোগ করুন" else "Add Period / Break Slot")
                            }
                        }
                    }
                }
            }
        }
    }

    // Admin Period Edit / Add Dialog
    editingSlot?.let { slotDraft ->
        var periodNum by remember(slotDraft.slotId) { mutableStateOf(slotDraft.periodNumber.toString()) }
        var startTime by remember(slotDraft.slotId) { mutableStateOf(slotDraft.startTime) }
        var endTime by remember(slotDraft.slotId) { mutableStateOf(slotDraft.endTime) }
        var subject by remember(slotDraft.slotId) { mutableStateOf(slotDraft.subjectName) }
        var assignedTeacher by remember(slotDraft.slotId) { mutableStateOf(slotDraft.teacherName) }
        var isBreak by remember(slotDraft.slotId) { mutableStateOf(slotDraft.isBreak) }
        var breakBn by remember(slotDraft.slotId) { mutableStateOf(slotDraft.breakLabelBn.ifBlank { "লাঞ্চ ও নামাজের বিরতি" }) }
        var breakEn by remember(slotDraft.slotId) { mutableStateOf(slotDraft.breakLabelEn.ifBlank { "Lunch & Prayer Break" }) }
        var subjectDropdownExpanded by remember(slotDraft.slotId) { mutableStateOf(false) }
        var useCustomSubjectInput by remember(slotDraft.slotId, classSubjectOptions) {
            mutableStateOf(
                slotDraft.subjectName.isNotBlank() &&
                    classSubjectOptions.none { it.equals(slotDraft.subjectName.trim(), ignoreCase = true) }
            )
        }
        var teacherDropdownExpanded by remember(slotDraft.slotId) { mutableStateOf(false) }
        var useCustomTeacherInput by remember(slotDraft.slotId, approvedTeacherOptions) {
            mutableStateOf(
                slotDraft.teacherName.isNotBlank() &&
                    approvedTeacherOptions.none { it.equals(slotDraft.teacherName.trim(), ignoreCase = true) }
            )
        }

        AlertDialog(
            onDismissRequest = { editingSlot = null },
            title = {
                Text(
                    text = if (isAddingNewSlot) {
                        if (isBn) "নতুন পিরিয়ড যোগ করুন" else "Add Period Slot"
                    } else {
                        if (isBn) "পিরিয়ড সম্পাদনা ($selectedClass)" else "Edit Period ($selectedClass)"
                    },
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(if (isBn) "বিরতি (Break Slot)?" else "Break Slot?", style = MaterialTheme.typography.labelLarge)
                        Switch(checked = isBreak, onCheckedChange = { isBreak = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = startTime,
                            onValueChange = { startTime = it },
                            label = { Text(if (isBn) "শুরু" else "Start") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = endTime,
                            onValueChange = { endTime = it },
                            label = { Text(if (isBn) "শেষ" else "End") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (isBreak) {
                        OutlinedTextField(
                            value = breakBn,
                            onValueChange = { breakBn = it },
                            label = { Text("Break Label (BN)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = breakEn,
                            onValueChange = { breakEn = it },
                            label = { Text("Break Label (EN)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedTextField(
                            value = periodNum,
                            onValueChange = { periodNum = it.filter { c -> c.isDigit() } },
                            label = { Text(if (isBn) "পিরিয়ড নম্বর" else "Period #") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        ExposedDropdownMenuBox(
                            expanded = subjectDropdownExpanded,
                            onExpandedChange = { subjectDropdownExpanded = !subjectDropdownExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = if (useCustomSubjectInput) {
                                    if (isBn) "অন্যান্য (নিজে লিখুন)" else "Custom Subject"
                                } else {
                                    subject.ifBlank { if (isBn) "বিষয় নির্বাচন করুন" else "Select Subject" }
                                },
                                onValueChange = {},
                                readOnly = true,
                                singleLine = true,
                                label = { Text(if (isBn) "বিষয় (${strings.localizeClass(selectedClass)})" else "Subject ($selectedClass)") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subjectDropdownExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("routine_subject_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = subjectDropdownExpanded,
                                onDismissRequest = { subjectDropdownExpanded = false }
                            ) {
                                classSubjectOptions.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option) },
                                        onClick = {
                                            subject = option
                                            useCustomSubjectInput = false
                                            subjectDropdownExpanded = false
                                        }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(if (isBn) "অন্যান্য বিষয় লিখুন..." else "Custom / Enter manually...") },
                                    onClick = {
                                        useCustomSubjectInput = true
                                        subjectDropdownExpanded = false
                                    }
                                )
                            }
                        }
                        if (useCustomSubjectInput || classSubjectOptions.isEmpty()) {
                            OutlinedTextField(
                                value = subject,
                                onValueChange = { subject = it },
                                label = { Text(if (isBn) "বিষয়ের নাম লিখুন" else "Enter Subject Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        ExposedDropdownMenuBox(
                            expanded = teacherDropdownExpanded,
                            onExpandedChange = { teacherDropdownExpanded = !teacherDropdownExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = when {
                                    useCustomTeacherInput -> if (isBn) "অন্যান্য শিক্ষক (লিখুন)" else "Custom Teacher"
                                    assignedTeacher.isBlank() -> if (isBn) "নির্ধারিত নয় (Unassigned)" else "Unassigned"
                                    else -> assignedTeacher
                                },
                                onValueChange = {},
                                readOnly = true,
                                singleLine = true,
                                label = { Text(if (isBn) "দায়িত্বপ্রাপ্ত শিক্ষক" else "Assigned Teacher") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = teacherDropdownExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("routine_teacher_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = teacherDropdownExpanded,
                                onDismissRequest = { teacherDropdownExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (isBn) "নির্ধারিত নয় (খালি)" else "Unassigned") },
                                    onClick = {
                                        assignedTeacher = ""
                                        useCustomTeacherInput = false
                                        teacherDropdownExpanded = false
                                    }
                                )
                                approvedTeacherOptions.forEach { tName ->
                                    DropdownMenuItem(
                                        text = { Text(tName) },
                                        onClick = {
                                            assignedTeacher = tName
                                            useCustomTeacherInput = false
                                            teacherDropdownExpanded = false
                                        }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(if (isBn) "অন্য নাম লিখুন..." else "Enter custom teacher name...") },
                                    onClick = {
                                        useCustomTeacherInput = true
                                        teacherDropdownExpanded = false
                                    }
                                )
                            }
                        }
                        if (useCustomTeacherInput) {
                            OutlinedTextField(
                                value = assignedTeacher,
                                onValueChange = { assignedTeacher = it },
                                label = { Text(if (isBn) "শিক্ষকের নাম লিখুন" else "Enter Teacher Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    if (!isAddingNewSlot) {
                        TextButton(
                            onClick = {
                                val nextList = activePeriods.filterNot { it.slotId == slotDraft.slotId }
                                val updated = activeRoutine.withDayPeriods(selectedDayKey, nextList)
                                editingSlot = null
                                onSaveRoutine(updated)
                            }
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(4.dp))
                            Text(if (isBn) "এই স্লট মুছুন" else "Delete Slot", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updatedSlot = slotDraft.copy(
                            periodNumber = periodNum.toIntOrNull() ?: slotDraft.periodNumber,
                            startTime = startTime.trim(),
                            endTime = endTime.trim(),
                            subjectName = if (isBreak) "" else subject.trim(),
                            teacherName = if (isBreak) "" else assignedTeacher.trim(),
                            isBreak = isBreak,
                            breakLabelBn = if (isBreak) breakBn.trim() else "",
                            breakLabelEn = if (isBreak) breakEn.trim() else ""
                        )
                        val nextList = if (isAddingNewSlot) {
                            activePeriods + updatedSlot
                        } else {
                            activePeriods.map { if (it.slotId == slotDraft.slotId) updatedSlot else it }
                        }
                        val updatedRoutine = activeRoutine.withDayPeriods(selectedDayKey, nextList)
                        editingSlot = null
                        onSaveRoutine(updatedRoutine)
                    }
                ) { Text(strings.saveButton) }
            },
            dismissButton = {
                TextButton(onClick = { editingSlot = null }) { Text(strings.cancelButton) }
            }
        )
    }

    if (showShiftEditor) {
        var shiftDraft by remember(activeRoutine.shiftLabel) { mutableStateOf(activeRoutine.shiftLabel) }
        AlertDialog(
            onDismissRequest = { showShiftEditor = false },
            title = { Text(if (isBn) "শিফট তথ্য সম্পাদনা" else "Edit Shift Header") },
            text = {
                OutlinedTextField(
                    value = shiftDraft,
                    onValueChange = { shiftDraft = it },
                    label = { Text(if (isBn) "শিফট ও সময়সূচি" else "Shift & Time Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    showShiftEditor = false
                    onSaveRoutine(activeRoutine.copy(shiftLabel = shiftDraft.trim()))
                }) { Text(strings.saveButton) }
            },
            dismissButton = {
                TextButton(onClick = { showShiftEditor = false }) { Text(strings.cancelButton) }
            }
        )
    }

    if (showPrintMenuDialog) {
        AlertDialog(
            onDismissRequest = { showPrintMenuDialog = false },
            title = { Text(if (isBn) "A4 রুটিন PDF প্রিন্ট / শেয়ার" else "A4 Routine PDF Print / Share", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            showPrintMenuDialog = false
                            val pdf = RoutineAndLessonExporter.buildRoutinePdfBytes(
                                workspace = workspace,
                                routines = mergedRoutines,
                                focusClassLevel = selectedClass,
                                teacherFilterName = null,
                                isBangla = isBn
                            )
                            ReportExporter.printPdfBytes(
                                context = context,
                                jobName = "Class Routine - $selectedClass",
                                pdfBytes = pdf,
                                fallbackShareFileName = "routine_${selectedClass.replace(" ", "_")}.pdf"
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(if (isBn) "$selectedClass রুটিন (A4 PDF)" else "$selectedClass Routine (A4 PDF)")
                    }
                    FilledTonalButton(
                        onClick = {
                            showPrintMenuDialog = false
                            val pdf = RoutineAndLessonExporter.buildRoutinePdfBytes(
                                workspace = workspace,
                                routines = mergedRoutines,
                                focusClassLevel = null,
                                teacherFilterName = teacherName,
                                isBangla = isBn
                            )
                            ReportExporter.printPdfBytes(
                                context = context,
                                jobName = "Teacher Routine - $teacherName",
                                pdfBytes = pdf,
                                fallbackShareFileName = "teacher_routine.pdf"
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(if (isBn) "আমার শিক্ষক রুটিন (A4 PDF)" else "My Teacher Schedule (A4 PDF)")
                    }
                    OutlinedButton(
                        onClick = {
                            showPrintMenuDialog = false
                            val pdf = RoutineAndLessonExporter.buildRoutinePdfBytes(
                                workspace = workspace,
                                routines = mergedRoutines,
                                focusClassLevel = null,
                                teacherFilterName = null,
                                isBangla = isBn
                            )
                            ReportExporter.printPdfBytes(
                                context = context,
                                jobName = "Full School Routine",
                                pdfBytes = pdf,
                                fallbackShareFileName = "full_school_routine.pdf"
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(if (isBn) "সম্পূর্ণ বিদ্যালয়ের রুটিন (A4 PDF)" else "All Classes School Routine (A4 PDF)")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrintMenuDialog = false }) { Text(strings.cancelButton) }
            }
        )
    }
}
