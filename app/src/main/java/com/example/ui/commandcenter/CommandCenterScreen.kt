package com.example.ui.commandcenter

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AppPreferences
import com.example.data.model.AttendanceLog
import com.example.data.model.ClassLevels
import com.example.data.model.CommandCenterAnalytics
import com.example.data.model.CommandCenterCatalog
import com.example.data.model.CommandWidgetType
import com.example.data.model.CommandWindowSlotConfig
import com.example.data.model.CustomWindowDefinition
import com.example.data.model.ExamTermConfig
import com.example.data.model.GroupCoachingSummary
import com.example.data.model.SchoolTeacherMember
import com.example.data.model.SingleStudentWindowType
import com.example.data.model.StudentCoachingAnalytics
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Full-screen Dynamic 5-Window Desktop Command Center for Samsung DeX, tablets & wide monitors
 * (>= 1024.dp auto-detected OR manually toggled for Admin/Teachers).
 * Conditionally composed ONLY when active so mobile memory & 60fps remain untouched.
 */
@Composable
fun CommandCenterScreen(
    schoolId: String,
    schoolName: String,
    selectedYear: Int,
    students: List<StudentRecord>,
    subjects: List<SubjectDefinition>,
    examConfigs: List<ExamTermConfig>,
    attendanceLogs: List<AttendanceLog>,
    teachers: List<SchoolTeacherMember>,
    isBangla: Boolean,
    isAutoDesktop: Boolean,
    onOpenStudentProfile: (StudentRecord) -> Unit,
    onExitCommandCenter: () -> Unit
) {
    val context = LocalContext.current

    var slotConfigs by remember(schoolId) {
        mutableStateOf(AppPreferences.loadCommandCenterSlots(context, schoolId))
    }
    var customWindows by remember(schoolId) {
        mutableStateOf(AppPreferences.loadCustomCommandWindows(context, schoolId))
    }

    var selectedClassFilter by remember { mutableStateOf("") }
    var subjectWidgetClass by remember { mutableStateOf("") }
    var isRadarProfileLinked by remember { mutableStateOf(true) }
    var singleStudentMode by remember { mutableStateOf(false) }

    var selectedStudentId by remember(students) {
        mutableStateOf(students.firstOrNull()?.id)
    }
    var radarOnlyStudentId by remember(students) {
        mutableStateOf(students.firstOrNull()?.id)
    }

    var maximizedSlotIndex by remember { mutableStateOf<Int?>(null) }
    var showCustomizerForSlot by remember { mutableStateOf<Int?>(null) }
    var showStudentPicker by remember { mutableStateOf(false) }

    // Async coaching analytics computed on Dispatchers.Default for smooth 60fps rendering
    val groupSummary by produceState<GroupCoachingSummary?>(
        initialValue = null,
        students,
        subjects,
        examConfigs,
        isBangla
    ) {
        value = withContext(Dispatchers.Default) {
            StudentCoachingAnalytics.buildGroupSummary(
                students = students,
                allYearStudents = students,
                subjects = subjects,
                examConfigs = examConfigs,
                isBangla = isBangla
            )
        }
    }

    val profilesById = groupSummary?.profilesByStudentId.orEmpty()
    val scopedStudents = remember(students, selectedClassFilter) {
        if (selectedClassFilter.isBlank()) students else students.filter { it.classLevel == selectedClassFilter }
    }
    val selectedStudent = remember(students, selectedStudentId) {
        students.firstOrNull { it.id == selectedStudentId } ?: students.firstOrNull()
    }
    val effectiveRadarStudent = remember(isRadarProfileLinked, selectedStudent, students, radarOnlyStudentId) {
        if (isRadarProfileLinked) selectedStudent
        else students.firstOrNull { it.id == radarOnlyStudentId } ?: selectedStudent
    }

    val schoolOverview = remember(scopedStudents, profilesById, examConfigs, attendanceLogs, selectedYear) {
        CommandCenterAnalytics.computeSchoolOverview(scopedStudents, profilesById, examConfigs, attendanceLogs, selectedYear)
    }
    val subjectAnalytics = remember(students, profilesById, subjectWidgetClass, selectedClassFilter) {
        val effectiveCls = subjectWidgetClass.ifBlank { selectedClassFilter }
        CommandCenterAnalytics.computeClassSubjectAnalytics(students, profilesById, effectiveCls)
    }
    val meritAttention = remember(scopedStudents, profilesById, selectedClassFilter) {
        CommandCenterAnalytics.computeMeritAndAttention(scopedStudents, profilesById, selectedClassFilter)
    }
    val coCurricularRows = remember(scopedStudents, selectedClassFilter) {
        CommandCenterAnalytics.computeSchoolCoCurricularMatrix(scopedStudents, selectedClassFilter)
    }

    // Window positioning & focus state
    var layoutPreset by remember { mutableStateOf(CommandLayoutPreset.AUTO_TILE) }
    var frames by remember { mutableStateOf<List<CommandWindowFrame>>(emptyList()) }
    var zCounter by remember { mutableFloatStateOf(10f) }
    var focusedSlot by remember { mutableIntStateOf(0) }
    var draggingSlot by remember { mutableStateOf<Int?>(null) }

    BackHandler {
        when {
            maximizedSlotIndex != null -> maximizedSlotIndex = null
            singleStudentMode -> singleStudentMode = false
            else -> onExitCommandCenter()
        }
    }

    fun selectStudentSync(stu: StudentRecord) {
        selectedStudentId = stu.id
        if (isRadarProfileLinked) {
            radarOnlyStudentId = stu.id
        }
    }

    fun bringToFront(slot: Int) {
        zCounter += 1f
        focusedSlot = slot
        frames = frames.map { f -> if (f.slotIndex == slot) f.copy(zIndex = zCounter) else f }
    }

    fun toggleMinimize(slot: Int) {
        frames = frames.map { f -> if (f.slotIndex == slot) f.copy(isMinimized = !f.isMinimized) else f }
        if (maximizedSlotIndex == slot) maximizedSlotIndex = null
    }

    fun slotDisplayTitle(slotIdx: Int): String {
        if (singleStudentMode) {
            return SingleStudentWindowType.entries.getOrNull(slotIdx)?.title(isBangla) ?: "Window ${slotIdx + 1}"
        }
        val cfg = slotConfigs.getOrNull(slotIdx)
        if (cfg?.isCustom == true) {
            val cw = customWindows.firstOrNull { it.id == cfg.customWindowId }
            if (cw != null) return cw.title
        }
        return (cfg?.widgetType ?: CommandWidgetType.DEFAULT_FIVE[slotIdx.coerceIn(0, 4)]).title(isBangla)
    }

    fun slotBadgeText(slotIdx: Int): String {
        if (singleStudentMode) return selectedStudent?.primaryName().orEmpty()
        val cfg = slotConfigs.getOrNull(slotIdx)
        return when {
            cfg?.isCustom == true -> if (isBangla) "কাস্টম ফিল্টার" else "Custom Filter"
            cfg?.widgetType == CommandWidgetType.CLASS_SUBJECT_ANALYTICS ->
                if (subjectWidgetClass.isBlank()) (if (isBangla) "সকল শ্রেণি" else "All Classes")
                else ClassLevels.localized(subjectWidgetClass, isBangla)
            cfg?.widgetType == CommandWidgetType.RADAR_PROFILE_SYNC -> effectiveRadarStudent?.primaryName().orEmpty()
            else -> if (selectedClassFilter.isBlank()) "$selectedYear" else ClassLevels.localized(selectedClassFilter, isBangla)
        }
    }

    @Composable
    fun RenderSlotBody(slotIdx: Int, isMaximized: Boolean) {
        if (singleStudentMode) {
            val type = SingleStudentWindowType.entries.getOrNull(slotIdx) ?: SingleStudentWindowType.PROFILE_FAMILY
            SingleStudentSpotlightWindowContent(
                windowType = type,
                schoolId = schoolId,
                student = selectedStudent,
                profile = selectedStudent?.let { profilesById[it.id] },
                allStudents = students,
                attendanceLogs = attendanceLogs,
                examConfigs = examConfigs,
                isBangla = isBangla,
                isMaximized = isMaximized,
                onOpenFullProfile = onOpenStudentProfile
            )
            return
        }

        val cfg = slotConfigs.getOrNull(slotIdx) ?: CommandWindowSlotConfig(slotIdx)
        if (cfg.isCustom) {
            val def = customWindows.firstOrNull { it.id == cfg.customWindowId }
            if (def != null) {
                CustomFilterWindowWidget(
                    schoolId = schoolId,
                    definition = def,
                    students = students,
                    profilesById = profilesById,
                    isBangla = isBangla,
                    onSelectStudent = ::selectStudentSync
                )
            } else {
                Text(
                    text = if (isBangla) "কাস্টম উইন্ডোটি পাওয়া যায়নি। উইজেট বদলান।" else "Custom window not found. Swap widget.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return
        }

        when (cfg.widgetType) {
            CommandWidgetType.SCHOOL_OVERVIEW -> SchoolOverviewWidget(
                metrics = schoolOverview,
                isBangla = isBangla,
                isMaximized = isMaximized
            )
            CommandWidgetType.CLASS_SUBJECT_ANALYTICS -> ClassSubjectAnalyticsWidget(
                data = subjectAnalytics,
                selectedClass = subjectWidgetClass.ifBlank { selectedClassFilter },
                isBangla = isBangla,
                isMaximized = isMaximized,
                onSelectClass = { subjectWidgetClass = it }
            )
            CommandWidgetType.RADAR_PROFILE_SYNC -> RadarProfileSyncWidget(
                schoolId = schoolId,
                student = effectiveRadarStudent,
                profile = effectiveRadarStudent?.let { profilesById[it.id] },
                examConfigs = examConfigs,
                isLinked = isRadarProfileLinked,
                isBangla = isBangla,
                isMaximized = isMaximized,
                onToggleLink = { isRadarProfileLinked = !isRadarProfileLinked },
                onOpenFullProfile = onOpenStudentProfile,
                onEnableSingleStudentSpotlight = { stu ->
                    selectStudentSync(stu)
                    singleStudentMode = true
                    maximizedSlotIndex = null
                }
            )
            CommandWidgetType.MERIT_ATTENTION_SPLIT -> MeritAttentionSplitWidget(
                schoolId = schoolId,
                data = meritAttention,
                selectedStudentId = selectedStudent?.id,
                isBangla = isBangla,
                isMaximized = isMaximized,
                onSelectStudent = ::selectStudentSync
            )
            CommandWidgetType.CO_CURRICULAR_MATRIX -> CoCurricularMatrixWidget(
                rows = coCurricularRows,
                selectedStudent = selectedStudent,
                allStudents = students,
                profilesById = profilesById,
                isBangla = isBangla,
                isMaximized = isMaximized
            )
            CommandWidgetType.ATTENDANCE_PULSE -> AttendancePulseWidget(
                schoolId = schoolId,
                metrics = schoolOverview,
                students = scopedStudents,
                isBangla = isBangla,
                onSelectStudent = ::selectStudentSync
            )
            CommandWidgetType.TERM_TREND_TRACKER -> TermTrendTrackerWidget(
                metrics = schoolOverview,
                isBangla = isBangla
            )
            CommandWidgetType.STIPEND_SCHOLARSHIP_HUB -> StipendScholarshipHubWidget(
                schoolId = schoolId,
                metrics = schoolOverview,
                students = scopedStudents,
                year = selectedYear,
                isBangla = isBangla,
                onSelectStudent = ::selectStudentSync
            )
            CommandWidgetType.BLOOD_GROUP_DIRECTORY -> BloodGroupDirectoryWidget(
                schoolId = schoolId,
                students = scopedStudents,
                isBangla = isBangla,
                onSelectStudent = ::selectStudentSync
            )
            CommandWidgetType.RISK_ALERT_RADAR -> RiskAlertRadarWidget(
                schoolId = schoolId,
                profilesById = profilesById,
                students = scopedStudents,
                isBangla = isBangla,
                onSelectStudent = ::selectStudentSync
            )
            CommandWidgetType.TALENT_INTEREST_MAP -> TalentInterestMapWidget(
                students = scopedStudents,
                isBangla = isBangla
            )
            CommandWidgetType.TEACHER_STAFF_ROSTER -> TeacherStaffRosterWidget(
                teachers = teachers,
                isBangla = isBangla
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .statusBarsPadding()
            .testTag("command_center_screen")
    ) {
        // Top Command Strip
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.DesktopWindows, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = if (isBangla) "🖥️ কমান্ড সেন্টার — $schoolName" else "🖥️ Command Center — $schoolName",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$selectedYear • ${students.size} ${if (isBangla) "জন শিক্ষার্থী" else "students"}" +
                            if (isAutoDesktop) (if (isBangla) " • অটো ডেস্কটপ" else " • Auto Desktop") else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.width(6.dp))

                FilterChip(
                    selected = selectedClassFilter.isBlank(),
                    onClick = { selectedClassFilter = "" },
                    label = { Text(if (isBangla) "সকল শ্রেণি" else "All") }
                )
                ClassLevels.ALL.forEach { cls ->
                    FilterChip(
                        selected = selectedClassFilter == cls,
                        onClick = { selectedClassFilter = cls },
                        label = { Text(ClassLevels.localized(cls, isBangla)) }
                    )
                }

                OutlinedButton(
                    onClick = { showStudentPicker = true },
                    modifier = Modifier.testTag("cmd_student_picker_button")
                ) {
                    Icon(Icons.Rounded.PersonSearch, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = selectedStudent?.primaryName() ?: (if (isBangla) "শিক্ষার্থী বাছাই" else "Pick Student"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = { isRadarProfileLinked = !isRadarProfileLinked },
                    modifier = Modifier.testTag("cmd_topbar_link_button")
                ) {
                    Icon(
                        imageVector = if (isRadarProfileLinked) Icons.Rounded.Link else Icons.Rounded.LinkOff,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (isRadarProfileLinked) (if (isBangla) "রাডার সিঙ্ক" else "Linked")
                        else (if (isBangla) "আনলিঙ্ক" else "Unlinked")
                    )
                }

                OutlinedButton(
                    onClick = onExitCommandCenter,
                    modifier = Modifier.testTag("cmd_exit_mobile_view_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isBangla) "মোবাইল ভিউ" else "Mobile View")
                }
            }
        }

        // Main Floating/Dockable 5-Window Workspace Canvas
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer)
        ) {
            val cw = maxWidth.value
            val ch = maxHeight.value

            LaunchedEffect(cw, ch, layoutPreset) {
                if (cw > 100f && ch > 100f) {
                    frames = computeFiveWindowLayout(layoutPreset, cw, ch, existing = frames.takeIf { it.isNotEmpty() })
                }
            }

            if (groupSummary == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator()
                        Text(
                            text = if (isBangla) "কমান্ড সেন্টার বিশ্লেষণ লোড হচ্ছে…" else "Computing Command Center analytics…",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            } else {
                val activeFrames = if (frames.size == 5) frames else computeFiveWindowLayout(layoutPreset, cw, ch)
                activeFrames.forEach { frame ->
                    if (!frame.isMinimized && maximizedSlotIndex == null) {
                        FloatingCommandWindow(
                            title = slotDisplayTitle(frame.slotIndex),
                            badgeText = slotBadgeText(frame.slotIndex),
                            frame = frame,
                            isFocused = focusedSlot == frame.slotIndex,
                            isBangla = isBangla,
                            isDragging = draggingSlot == frame.slotIndex,
                            canSwapWidget = !singleStudentMode,
                            onBringToFront = { bringToFront(frame.slotIndex) },
                            onDragDelta = { dx, dy ->
                                frames = frames.map { f ->
                                    if (f.slotIndex == frame.slotIndex) {
                                        f.copy(
                                            xDp = (f.xDp + dx).coerceIn(0f, (cw - 120f).coerceAtLeast(0f)),
                                            yDp = (f.yDp + dy).coerceIn(0f, (ch - 60f).coerceAtLeast(0f))
                                        )
                                    } else f
                                }
                            },
                            onDragStateChange = { dragging -> draggingSlot = if (dragging) frame.slotIndex else null },
                            onMinimize = { toggleMinimize(frame.slotIndex) },
                            onMaximize = { maximizedSlotIndex = frame.slotIndex },
                            onSwapWidget = { showCustomizerForSlot = frame.slotIndex }
                        ) {
                            RenderSlotBody(slotIdx = frame.slotIndex, isMaximized = false)
                        }
                    }
                }

                val maxIdx = maximizedSlotIndex
                if (maxIdx != null) {
                    MaximizedSpotlightChrome(
                        title = slotDisplayTitle(maxIdx),
                        subtitle = slotBadgeText(maxIdx),
                        isBangla = isBangla,
                        onRestore = { maximizedSlotIndex = null }
                    ) {
                        RenderSlotBody(slotIdx = maxIdx, isMaximized = true)
                    }
                }
            }
        }

        // Bottom Command Center Taskbar Dock (with navigationBarsPadding for edge-to-edge)
        val minimizedList = frames.filter { it.isMinimized }.map { it.slotIndex to slotDisplayTitle(it.slotIndex) }
        CommandCenterTaskbarDock(
            isBangla = isBangla,
            singleStudentMode = singleStudentMode,
            minimizedSlots = minimizedList,
            onCommandSpread = {
                maximizedSlotIndex = null
                layoutPreset = CommandLayoutPreset.COMMAND_SPREAD
                frames = emptyList()
            },
            onAutoTile = {
                maximizedSlotIndex = null
                layoutPreset = CommandLayoutPreset.AUTO_TILE
                frames = emptyList()
            },
            onOpenWidgetsCustomizer = { showCustomizerForSlot = focusedSlot },
            onToggleSingleStudentMode = {
                maximizedSlotIndex = null
                singleStudentMode = !singleStudentMode
            },
            onRestoreMinimized = { slot ->
                frames = frames.map { f -> if (f.slotIndex == slot) f.copy(isMinimized = false) else f }
                bringToFront(slot)
            },
            modifier = Modifier.navigationBarsPadding()
        )
    }

    // Widget Library & Custom Filter Window Dialog
    val customizerSlot = showCustomizerForSlot
    if (customizerSlot != null) {
        CommandCenterCustomizerDialog(
            initialSlotIndex = customizerSlot,
            currentSlots = slotConfigs,
            customWindows = customWindows,
            isBangla = isBangla,
            onAssignWidget = { slot, w ->
                val updated = slotConfigs.map { cfg ->
                    if (cfg.slotIndex == slot) CommandWindowSlotConfig(slot, widgetType = w, customWindowId = null) else cfg
                }
                slotConfigs = updated
                AppPreferences.saveCommandCenterSlots(context, schoolId, updated)
            },
            onAssignCustomWindow = { slot, cwId ->
                val updated = slotConfigs.map { cfg ->
                    if (cfg.slotIndex == slot) cfg.copy(customWindowId = cwId) else cfg
                }
                slotConfigs = updated
                AppPreferences.saveCommandCenterSlots(context, schoolId, updated)
            },
            onCreateCustomWindow = { slot, def ->
                val newList = customWindows + def
                customWindows = newList
                AppPreferences.saveCustomCommandWindows(context, schoolId, newList)
                val updatedSlots = slotConfigs.map { cfg ->
                    if (cfg.slotIndex == slot) cfg.copy(customWindowId = def.id) else cfg
                }
                slotConfigs = updatedSlots
                AppPreferences.saveCommandCenterSlots(context, schoolId, updatedSlots)
            },
            onDeleteCustomWindow = { cwId ->
                val newList = customWindows.filterNot { it.id == cwId }
                customWindows = newList
                AppPreferences.saveCustomCommandWindows(context, schoolId, newList)
                val defaults = CommandCenterCatalog.defaultSlotConfigs()
                val updatedSlots = slotConfigs.map { cfg ->
                    if (cfg.customWindowId == cwId) defaults[cfg.slotIndex] else cfg
                }
                slotConfigs = updatedSlots
                AppPreferences.saveCommandCenterSlots(context, schoolId, updatedSlots)
            },
            onDismiss = { showCustomizerForSlot = null }
        )
    }

    // Synced Student Picker Dialog
    if (showStudentPicker) {
        var searchQuery by remember { mutableStateOf("") }
        val filtered = remember(scopedStudents, searchQuery) {
            val q = searchQuery.trim().lowercase()
            if (q.isBlank()) scopedStudents
            else scopedStudents.filter {
                it.primaryName().lowercase().contains(q) ||
                    it.secondaryName().lowercase().contains(q) ||
                    it.rollNumber.lowercase().contains(q) ||
                    it.uniqueStudentId.lowercase().contains(q)
            }
        }
        AlertDialog(
            onDismissRequest = { showStudentPicker = false },
            title = { Text(if (isBangla) "শিক্ষার্থী নির্বাচন করুন" else "Select Student") },
            text = {
                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(if (isBangla) "নাম বা রোল দিয়ে খুঁজুন…" else "Search name or roll…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(filtered.take(60), key = { "pick_${it.id}" }) { stu ->
                            Surface(
                                color = if (stu.id == selectedStudent?.id) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        selectStudentSync(stu)
                                        showStudentPicker = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CommandStudentAvatar(schoolId = schoolId, student = stu, sizeDp = 32.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(stu.primaryName(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${ClassLevels.localized(stu.classLevel, isBangla)} • ${if (isBangla) "রোল" else "Roll"} ${stu.rollNumber.ifBlank { "—" }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStudentPicker = false }) {
                    Text(if (isBangla) "বন্ধ" else "Close")
                }
            }
        )
    }
}
