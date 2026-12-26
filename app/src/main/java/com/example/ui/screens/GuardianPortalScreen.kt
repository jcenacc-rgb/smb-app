package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.SchoolRepository
import com.example.data.local.AppPreferences
import com.example.data.local.SessionRoles
import com.example.data.model.CarryForwardBaseline
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamPassOutcome
import com.example.data.model.ExamResultCalculator
import com.example.data.model.FmScoutEngine
import com.example.data.model.GuardianPrivacyFilter
import com.example.data.model.HolidayCalendarEvaluator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.data.model.LifelongPortfolioEngine
import com.example.data.model.LifelongStudentPortfolio
import com.example.data.model.NotificationCategories
import com.example.data.model.PinAccountRoles
import com.example.data.model.SmartNotificationItem
import com.example.data.model.StudentCoachingAnalytics
import com.example.data.model.StudentRecord
import com.example.data.model.WhatIfScoreCalculator
import com.example.data.model.WriteVersionGuard
import com.example.ui.components.AttendanceCalendarHeatmapCard
import com.example.ui.components.BlinkingNoticeBoardCard
import com.example.ui.components.ContSumBarMetric
import com.example.ui.components.FmScoutingShieldCard
import com.example.ui.components.LifelongCareerTimelineCard
import com.example.ui.components.NotificationBellButton
import com.example.ui.components.NotificationCenterSheet
import com.example.ui.components.PentagonRadarChart
import com.example.ui.components.PerformancePieChart
import com.example.ui.components.PieTierSlice
import com.example.ui.components.RadarAxisMetric
import com.example.ui.components.SchoolLifeGalleryCard
import com.example.ui.components.SchoolOpenClosedStatusBanner
import com.example.ui.components.StudentDailyDiaryCard
import com.example.ui.components.SubjectComparisonBarChart
import com.example.ui.components.SubjectComparisonMetric
import com.example.ui.components.SubjectContSumGroupedChart
import com.example.ui.components.TrophyCabinetCard
import com.example.ui.components.WhatIfScoreSimulatorCard
import com.example.ui.components.YearSwitcherRow
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.LocalLiteMode
import com.example.ui.theme.AppThemePalette
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SemanticOnPassGreenContainer
import com.example.ui.theme.SemanticPassGreen
import com.example.ui.theme.SemanticPassGreenContainer
import com.example.util.NotificationSoundPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class GuardianTab(val labelBn: String, val labelEn: String) {
    HOME("হোম", "Home"),
    OVERVIEW("এক নজরে", "Overview"),
    RESULTS("ফলাফল ও লক্ষ্য", "Results"),
    ATTENDANCE("হাজিরা ও নোটিশ", "Attendance"),
    GALLERY("গ্যালারি", "Gallery");

    fun label(isBangla: Boolean): String = if (isBangla) labelBn else labelEn
}

/**
 * STRICT READ-ONLY GUARDIAN PORTAL:
 * - Only loads children matching the guardian's verified phone number.
 * - Strictly hides ALL unpublished exam terms (even if marks exist in teacher mode).
 * - Never accesses peer student names, rolls, marks, Study Buddy, Bench Plan, or Edit/Delete actions.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GuardianPortalScreen(
    schoolId: String,
    guardianPhone: String,
    verifiedStudentIds: List<String>,
    initialYear: Int,
    repository: SchoolRepository,
    currentPalette: AppThemePalette,
    onSelectPalette: (AppThemePalette) -> Unit,
    isLiteMode: Boolean = LocalLiteMode.current,
    onToggleLiteMode: () -> Unit = {},
    onSelectLanguage: (AppLanguage) -> Unit,
    onLogout: () -> Unit
) {
    val currentLang = LocalAppLanguage.current
    val isBangla = currentLang == AppLanguage.BN
    val strings = LocalAppStrings.current

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedYear by rememberSaveable { mutableIntStateOf(initialYear) }
    var activeTab by rememberSaveable { mutableStateOf(GuardianTab.HOME) }
    var selectedChildId by rememberSaveable { mutableStateOf(verifiedStudentIds.firstOrNull().orEmpty()) }
    var showPaletteDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = activeTab != GuardianTab.HOME) {
        activeTab = GuardianTab.HOME
    }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var readNotificationIds by remember(schoolId, guardianPhone) {
        mutableStateOf(AppPreferences.loadReadNotificationIds(context, "${schoolId}_$guardianPhone"))
    }
    var acknowledgedNoticeLocalIds by remember { mutableStateOf(setOf<String>()) }
    var popupNotification by remember { mutableStateOf<SmartNotificationItem?>(null) }
    val seenNotifIds = remember { mutableSetOf<String>() }
    var notifsPrimed by remember { mutableStateOf(false) }

    val portalFlow = remember(schoolId, selectedYear, guardianPhone, verifiedStudentIds, isBangla) {
        repository.observeGuardianPortalData(
            schoolId = schoolId,
            academicYear = selectedYear,
            normalizedPhone = guardianPhone,
            verifiedStudentIds = verifiedStudentIds,
            isBangla = isBangla
        )
    }
    val snapshot by portalFlow.collectAsStateWithLifecycle(
        initialValue = SchoolRepository.GuardianPortalSnapshot()
    )

    val pinAccountFlow = remember(schoolId, guardianPhone) {
        repository.observePinAccount(schoolId, PinAccountRoles.GUARDIAN, guardianPhone)
    }
    val livePinAccount by pinAccountFlow.collectAsStateWithLifecycle(initialValue = null)

    LaunchedEffect(livePinAccount?.sessionVersion) {
        val serverVer = livePinAccount?.effectiveSessionVersion() ?: return@LaunchedEffect
        val localVer = AppPreferences.loadLocalSessionVersion(context, schoolId, SessionRoles.GUARDIAN, guardianPhone)
        if (serverVer > localVer) {
            Toast.makeText(
                context,
                if (isBangla) {
                    "অ্যাডমিন আপনার সেশন লগআউট করেছেন — আবার লগইন করুন।"
                } else {
                    "Session signed out by Admin — please log in again."
                },
                Toast.LENGTH_LONG
            ).show()
            onLogout()
        }
    }

    val guardianNotifications = remember(snapshot.notifications) {
        snapshot.notifications.filter { it.category != NotificationCategories.GUARDIAN_ACK }
    }
    val unreadCount = remember(guardianNotifications, readNotificationIds) {
        guardianNotifications.count { it.id.isNotBlank() && it.id !in readNotificationIds }
    }

    LaunchedEffect(guardianNotifications) {
        val currentIds = guardianNotifications.mapNotNull { it.id.takeIf(String::isNotBlank) }
        if (!notifsPrimed) {
            if (currentIds.isNotEmpty() || snapshot.workspace != null) {
                seenNotifIds.addAll(currentIds)
                notifsPrimed = true
            }
            return@LaunchedEffect
        }
        val newestUnread = guardianNotifications.firstOrNull {
            it.id.isNotBlank() && it.id !in seenNotifIds && it.id !in readNotificationIds
        }
        seenNotifIds.addAll(currentIds)
        if (newestUnread != null) {
            popupNotification = newestUnread
            NotificationSoundPlayer.playGentleChime()
        }
    }

    val safeChildren = snapshot.children
    val scopedNotices = remember(snapshot.parentNotices, safeChildren, guardianPhone) {
        com.example.data.model.NoticeBoardFilterHelper.filterForGuardian(
            notices = snapshot.parentNotices,
            guardianChildren = safeChildren,
            guardianPhone = guardianPhone
        )
    }
    val activeChild: StudentRecord? = remember(safeChildren, selectedChildId) {
        safeChildren.firstOrNull { it.id == selectedChildId } ?: safeChildren.firstOrNull()
    }
    var localSeenDiaryIds by remember(schoolId, activeChild?.id) {
        mutableStateOf(
            activeChild?.id?.takeIf { it.isNotBlank() }?.let { cid ->
                AppPreferences.loadSeenDiaryIds(context, schoolId, cid)
            } ?: emptySet()
        )
    }
    val markDiarySeenForActiveChild: (com.example.data.model.DailyDiaryRecord) -> Unit = { diary ->
        val childNow = activeChild
        if (childNow != null && childNow.id.isNotBlank()) {
            AppPreferences.markDiarySeenLocal(context, schoolId, childNow.id, diary.id)
            localSeenDiaryIds = localSeenDiaryIds + diary.id
            scope.launch {
                repository.markDailyDiarySeen(schoolId, diary, childNow.id)
                snackbarHostState.showSnackbar(
                    if (isBangla) "ডায়েরিটি দেখা হয়েছে হিসেবে সংরক্ষিত হয়েছে।" else "Diary marked as seen."
                )
            }
        }
    }
    val allExams = remember(snapshot.examConfigs) { ExamDefaults.ensureThreeExams(snapshot.examConfigs) }
    val publishedExams = remember(allExams) { GuardianPrivacyFilter.publishedExams(allExams) }
    val schoolTitle = snapshot.workspace?.schoolName?.ifBlank { schoolId } ?: schoolId
    val activeBenchmark = activeChild?.let { snapshot.benchmarksByClass[it.classLevel] }
    val childBaseline = remember(activeChild) {
        activeChild?.let { CarryForwardBaseline.decodeOrNull(it.customValues[CarryForwardBaseline.CUSTOM_VALUE_KEY]) }
    }
    val childProfile = remember(activeChild, snapshot.subjects, allExams, childBaseline, isBangla) {
        activeChild?.let { child ->
            val base = StudentCoachingAnalytics.buildStudentProfile(
                student = child,
                classPeers = listOf(child),
                subjects = snapshot.subjects.filter { it.appliesToClass(child.classLevel) },
                examConfigs = allExams,
                isBangla = isBangla
            )
            LifelongPortfolioEngine.applyBaselineIfCurrentYearEmpty(
                profile = base,
                baseline = childBaseline,
                isBangla = isBangla
            )
        }
    }
    val childPortfolio by produceState<LifelongStudentPortfolio?>(
        initialValue = null,
        activeChild,
        snapshot.childHistoryById,
        snapshot.subjects,
        allExams,
        isBangla
    ) {
        value = activeChild?.let { child ->
            withContext(Dispatchers.Default) {
                LifelongPortfolioEngine.buildPortfolio(
                    currentStudent = child,
                    historyRecords = snapshot.childHistoryById[child.id].orEmpty(),
                    subjects = snapshot.subjects,
                    examConfigs = allExams,
                    isBangla = isBangla,
                    guardianMode = true
                )
            }
        }
    }
    val scoutMetrics = remember(childProfile, allExams, activeBenchmark, snapshot.childAttendanceLogs) {
        childProfile?.let { prof ->
            FmScoutEngine.buildScoutMetrics(
                profile = prof,
                allExams = allExams,
                benchmark = activeBenchmark,
                attendanceLogs = snapshot.childAttendanceLogs,
                guardianMode = true
            )
        }
    }

    val childDisplayLabel = remember(activeChild, guardianPhone) {
        activeChild?.let { "${it.primaryName()} (${it.classLevel})" } ?: guardianPhone
    }
    val isClientOutdated = remember(snapshot.workspace) {
        WriteVersionGuard.isClientOutdated(snapshot.workspace)
    }
    val todaySchoolStatus = remember(snapshot.holidays) {
        HolidayCalendarEvaluator.evaluateDate(
            HolidayCalendarEvaluator.todayDhakaIso(),
            snapshot.holidays
        )
    }
    val markNoticeReadLocal: (String) -> Unit = { key ->
        val clean = key.trim()
        if (clean.isNotBlank()) {
            val baseId = clean.removePrefix("notice_")
            val keys = listOfNotNull(
                clean,
                baseId.takeIf { it.isNotBlank() },
                baseId.takeIf { it.isNotBlank() }?.let { "notice_$it" }
            ).distinct()
            AppPreferences.markNotificationsRead(context, "${schoolId}_$guardianPhone", keys)
            readNotificationIds = readNotificationIds + keys
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = schoolTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(12.dp))
                            Text(
                                text = if (isBangla) "অভিভাবক পোর্টাল (Read-Only)" else "Guardian Portal • Read-Only",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                actions = {
                    NotificationBellButton(
                        unreadCount = unreadCount,
                        onClick = { showNotificationsSheet = true },
                        testTag = "guardian_notifications_button",
                        contentDescription = if (isBangla) "নোটিফিকেশন" else "Notifications"
                    )
                    IconButton(
                        onClick = onToggleLiteMode,
                        modifier = Modifier.testTag("guardian_lite_mode_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = if (isBangla) "লাইট মোড" else "Lite Mode",
                            tint = if (isLiteMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showPaletteDialog = true }, modifier = Modifier.testTag("guardian_palette_button")) {
                        Icon(Icons.Rounded.Palette, contentDescription = "Theme Palette")
                    }
                    IconButton(
                        onClick = {
                            onSelectLanguage(if (currentLang == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN)
                        },
                        modifier = Modifier.testTag("guardian_language_button")
                    ) {
                        Icon(Icons.Rounded.Translate, contentDescription = "Switch Language")
                    }
                    IconButton(onClick = onLogout, modifier = Modifier.testTag("guardian_logout_button")) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign Out")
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
            val isWide = maxWidth >= 680.dp
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 980.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isClientOutdated) {
                    item(key = "guardian_mandatory_update_banner") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("guardian_update_required_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = if (isBangla) "অ্যাপ আপডেট প্রয়োজন" else "App Update Required",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = snapshot.workspace?.appUpdateNotes?.ifBlank {
                                            if (isBangla) "নতুন সংস্করণ প্রকাশিত হয়েছে। অনুগ্রহ করে অ্যাপটি আপডেট করুন।" else "A newer version is required. Please update your app."
                                        } ?: if (isBangla) "অনুগ্রহ করে অ্যাপটি আপডেট করুন।" else "Please update your app.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }
                }

                if (popupNotification != null) {
                    val liveAlert = popupNotification!!
                    item(key = "guardian_live_alert_banner") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Text(
                                            text = liveAlert.title(isBangla),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (liveAlert.id.isNotBlank()) {
                                                AppPreferences.markNotificationsRead(context, "${schoolId}_$guardianPhone", listOf(liveAlert.id))
                                                readNotificationIds = readNotificationIds + liveAlert.id
                                            }
                                            popupNotification = null
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss")
                                    }
                                }
                                if (liveAlert.body(isBangla).isNotBlank()) {
                                    Text(liveAlert.body(isBangla), style = MaterialTheme.typography.bodySmall)
                                }
                                if (!liveAlert.acknowledgedByGuardian) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                repository.acknowledgeNotificationAsGuardian(schoolId, liveAlert, childDisplayLabel)
                                                if (liveAlert.id.isNotBlank()) {
                                                    AppPreferences.markNotificationsRead(context, "${schoolId}_$guardianPhone", listOf(liveAlert.id))
                                                    readNotificationIds = readNotificationIds + liveAlert.id
                                                }
                                                popupNotification = null
                                                snackbarHostState.showSnackbar(
                                                    if (isBangla) "শিক্ষককে জানানো হয়েছে যে আপনি বার্তাটি দেখেছেন।" else "Teacher notified that you have seen this message."
                                                )
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = SemanticPassGreen),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isBangla) "মেসেজটি দেখেছি ও বুঝেছি (Acknowledge)" else "Message Seen & Understood")
                                    }
                                }
                            }
                        }
                    }
                }
                item(key = "guardian_year_and_child_selector") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        YearSwitcherRow(
                            selectedYear = selectedYear,
                            onYearSelected = { selectedYear = it }
                        )
                        if (safeChildren.size > 1) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                safeChildren.forEach { child ->
                                    FilterChip(
                                        selected = child.id == activeChild?.id,
                                        onClick = { selectedChildId = child.id },
                                        label = {
                                            Text("${child.primaryName()} (${child.classLevel} • R-${child.rollNumber})")
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (activeChild == null) {
                    item(key = "guardian_status_when_empty") {
                        SchoolOpenClosedStatusBanner(
                            status = todaySchoolStatus,
                            isBangla = isBangla
                        )
                    }
                    item(key = "guardian_empty_year") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (isBangla) "$selectedYear শিক্ষাবর্ষে এই ফোন নম্বরের কোনো শিক্ষার্থী পাওয়া যায়নি।" else "No linked child found in academic year $selectedYear.",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isBangla) "উপরে থেকে সঠিক শিক্ষাবর্ষ নির্বাচন করুন অথবা স্কুলের সাথে যোগাযোগ করুন।" else "Try selecting a different academic year above or contact your school.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    item(key = "guardian_gallery_when_empty") {
                        SchoolLifeGalleryCard(
                            schoolId = schoolId,
                            photos = snapshot.schoolLifePhotos,
                            isAdmin = false,
                            isBangla = isBangla,
                            onUploadPhotoBytes = { _, _, _, _, done -> done() },
                            onDeletePhoto = null
                        )
                    }
                } else if (childProfile != null && scoutMetrics != null) {
                    val child = activeChild
                    val classBenchmark = activeBenchmark

                    item(key = "guardian_tabs") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GuardianTab.entries.forEach { tab ->
                                FilterChip(
                                    selected = activeTab == tab,
                                    onClick = { activeTab = tab },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = when (tab) {
                                                GuardianTab.HOME -> Icons.Rounded.Home
                                                GuardianTab.OVERVIEW -> Icons.Rounded.Dashboard
                                                GuardianTab.RESULTS -> Icons.Rounded.Assessment
                                                GuardianTab.ATTENDANCE -> Icons.Rounded.EventAvailable
                                                GuardianTab.GALLERY -> Icons.Rounded.PhotoLibrary
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(tab.label(isBangla), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    },
                                    modifier = Modifier.testTag("guardian_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }

                    when (activeTab) {
                        GuardianTab.HOME -> {
                            item(key = "guardian_home_status") {
                                SchoolOpenClosedStatusBanner(
                                    status = todaySchoolStatus,
                                    isBangla = isBangla
                                )
                            }

                            item(key = "guardian_home_notice_board") {
                                BlinkingNoticeBoardCard(
                                    notices = scopedNotices,
                                    readNoticeIds = readNotificationIds,
                                    isAdmin = false,
                                    isBangla = isBangla,
                                    onMarkNoticeRead = markNoticeReadLocal
                                )
                            }

                            item(key = "guardian_home_daily_diary") {
                                StudentDailyDiaryCard(
                                    schoolId = schoolId,
                                    student = child,
                                    diaries = snapshot.dailyDiaries,
                                    isBangla = isBangla,
                                    isTeacherMode = false,
                                    localSeenDiaryIds = localSeenDiaryIds,
                                    onMarkSeen = markDiarySeenForActiveChild
                                )
                            }

                            item(key = "guardian_home_quick_cards") {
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
                                            text = if (isBangla) "সন্তানের ড্যাশবোর্ড (${child.primaryName()})" else "${child.primaryName()} • Quick Access",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (publishedExams.isNotEmpty() && child.isScholarshipSelected(child.academicYear.toInt())) {
                                            Surface(
                                                color = Color(0xFFFEF3C7),
                                                border = BorderStroke(1.dp, Color(0xFFD97706)),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.testTag("guardian_scholarship_badge")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.EmojiEvents,
                                                        contentDescription = null,
                                                        tint = Color(0xFFB45309),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = child.scholarshipBadgeText(isBangla, child.academicYear.toInt()),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFF78350F)
                                                    )
                                                }
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                GuardianQuickNavCard(
                                                    title = if (isBangla) "এক নজরে" else "Overview",
                                                    subtitle = if (isBangla) "স্কাউটিং ও র‍্যাডার" else "Scout & Radar",
                                                    icon = Icons.Rounded.Dashboard,
                                                    onClick = { activeTab = GuardianTab.OVERVIEW },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("guardian_quick_overview")
                                                )
                                                GuardianQuickNavCard(
                                                    title = if (isBangla) "ফলাফল" else "Results",
                                                    subtitle = if (isBangla) "প্রকাশিত নম্বরপত্র" else "Published Marks",
                                                    icon = Icons.Rounded.Assessment,
                                                    onClick = { activeTab = GuardianTab.RESULTS },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("guardian_quick_results")
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                GuardianQuickNavCard(
                                                    title = if (isBangla) "হাজিরা" else "Attendance",
                                                    subtitle = "${child.attendancePercentage()}%",
                                                    icon = Icons.Rounded.EventAvailable,
                                                    onClick = { activeTab = GuardianTab.ATTENDANCE },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("guardian_quick_attendance")
                                                )
                                                GuardianQuickNavCard(
                                                    title = if (isBangla) "গ্যালারি" else "Gallery",
                                                    subtitle = "${snapshot.schoolLifePhotos.size} ${if (isBangla) "টি ছবি" else "Photos"}",
                                                    icon = Icons.Rounded.PhotoLibrary,
                                                    onClick = { activeTab = GuardianTab.GALLERY },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("guardian_quick_gallery")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        GuardianTab.OVERVIEW -> {
                            item(key = "guardian_scout_shield") {
                                FmScoutingShieldCard(
                                    metrics = scoutMetrics,
                                    studentName = child.primaryName(),
                                    subtitle = "${child.classLevel} • Roll ${child.rollNumber} • ${child.academicYear}",
                                    isBangla = isBangla,
                                    guardianMode = true
                                )
                            }

                            item(key = "guardian_radar_and_trophies") {
                                val radarCard: @Composable (Modifier) -> Unit = { mod ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = mod
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = if (isBangla) "৫-সূচক স্কাউটিং ও শ্রেণি গড় তুলনা" else "5-Metric Radar vs. Class Avg",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            PentagonRadarChart(
                                                axes = childProfile.scorecard5Metrics.map { RadarAxisMetric(it.first, it.second) },
                                                comparisonAxes = classBenchmark?.scorecard5ClassAvg?.map { RadarAxisMetric(it.first, it.second) },
                                                primaryLabel = child.primaryName(),
                                                comparisonLabel = if (isBangla) "শ্রেণির গড় (বেনামী)" else "Class Avg (Anonymized)"
                                            )
                                        }
                                    }
                                }

                                val trophyCard: @Composable (Modifier) -> Unit = { mod ->
                                    TrophyCabinetCard(
                                        badges = scoutMetrics.trophies,
                                        isBangla = isBangla,
                                        modifier = mod
                                    )
                                }

                                if (isWide) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        radarCard(Modifier.weight(1f))
                                        trophyCard(Modifier.weight(1f))
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        radarCard(Modifier.fillMaxWidth())
                                        trophyCard(Modifier.fillMaxWidth())
                                    }
                                }
                            }

                            val guardianTalents =
                                childProfile.skilledTalents.map { "★ ${com.example.data.model.CoCurricularCatalog.displayLabel(it, isBangla)}" } +
                                    childProfile.interestedTalents.map { com.example.data.model.CoCurricularCatalog.displayLabel(it, isBangla) } +
                                    childProfile.customTalents.filterNot { it in childProfile.skilledTalents || it in childProfile.interestedTalents }
                            if (guardianTalents.isNotEmpty()) {
                                item(key = "guardian_talents_card") {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = if (isBangla) "সহশিক্ষা প্রতিভা ও আগ্রহ" else "Co-Curricular Talents & Interests",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                guardianTalents.forEach { tag ->
                                                    val isStarred = tag.startsWith("★ ")
                                                    Surface(
                                                        color = if (isStarred) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                                        shape = RoundedCornerShape(8.dp)
                                                    ) {
                                                        Text(
                                                            text = tag,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = if (isStarred) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (isStarred) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            val guardianTips = childProfile.actionPlan.filter { it.audience == "GUARDIAN" }
                            if (child.guidanceText.isNotBlank() || child.overviewComment().isNotBlank() || guardianTips.isNotEmpty()) {
                                item(key = "guardian_teacher_feedback") {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = if (isBangla) "শিক্ষকের মন্তব্য ও অভিভাবকের করণীয়" else "Teacher Note & Home Guidance",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (child.guidanceText.isNotBlank()) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(10.dp),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Text(
                                                            text = if (isBangla) "শিক্ষকের নির্দেশনা" else "Teacher Guidance",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                        Text(
                                                            text = child.guidanceText,
                                                            style = MaterialTheme.typography.bodySmall
                                                        )
                                                        if (child.guidanceUpdatedAtMs > 0L) {
                                                            val updatedFmt = remember(child.guidanceUpdatedAtMs) {
                                                                SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
                                                                    .format(Date(child.guidanceUpdatedAtMs))
                                                            }
                                                            Text(
                                                                text = if (isBangla) "আপডেট: $updatedFmt" else "Updated: $updatedFmt",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            if (child.overviewComment().isNotBlank()) {
                                                Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), shape = RoundedCornerShape(10.dp)) {
                                                    Text(
                                                        text = child.overviewComment(),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        modifier = Modifier.padding(10.dp)
                                                    )
                                                }
                                            }
                                            guardianTips.forEach { tip ->
                                                Text(
                                                    text = "• ${tip.title(isBangla)}: ${tip.detail(isBangla)}",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            childPortfolio?.let { port ->
                                item(key = "guardian_lifelong_portfolio") {
                                    LifelongCareerTimelineCard(
                                        portfolio = port,
                                        isBangla = isBangla,
                                        guardianMode = true
                                    )
                                }
                            }
                        }

                        GuardianTab.RESULTS -> {
                            val guardianHeldIds = publishedExams
                                .filter { pub ->
                                    val pfx = "${pub.examId}__"
                                    child.examResults.entries.any { (k, v) -> k.startsWith(pfx) && v.isNotBlank() } ||
                                        pub.subjects.filter { it.appliesToClass(child.classLevel) }.any { spec ->
                                            child.hasAnyMarkForSpec(pub.examId, spec) ||
                                                child.hasAnyExamAbsentPart(pub.examId, spec)
                                        }
                                }
                                .map { it.examId }
                                .toSet()
                            allExams.forEach { exam ->
                                item(key = "guardian_exam_${exam.examId}") {
                                    if (!exam.publishedForGuardians) {
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            shape = RoundedCornerShape(18.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        text = strings.localizeExamTitle(exam),
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = "ফলাফল এখনো প্রকাশিত হয়নি / সাময়িকভাবে স্থগিত রয়েছে (Result Pending Publication)",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        val summary = remember(exam, child, allExams, guardianHeldIds) {
                                            ExamResultCalculator.evaluateSingleStudentSummary(
                                                exam = exam,
                                                student = child,
                                                highestBySubjectId = emptyMap(),
                                                allExamConfigs = allExams,
                                                normalizedConfigs = allExams,
                                                heldExamIds = guardianHeldIds
                                            )
                                        }
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                            shape = RoundedCornerShape(18.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        Text(
                                                            text = strings.localizeExamTitle(exam),
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        if (summary.scoredCount > 0 || summary.outcome == ExamPassOutcome.FAIL) {
                                                            val displayFull = if (summary.scoredFullMarks > 0L) summary.scoredFullMarks else summary.configuredFullMarks
                                                            Text(
                                                                text = "${ExamResultCalculator.formatMark(summary.totalObtained)}/$displayFull • GPA ${ExamResultCalculator.formatGpa(summary.gpa)}",
                                                                fontFamily = JetBrainsMonoFontFamily,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                    Surface(
                                                        color = if (summary.outcome == ExamPassOutcome.FAIL) MaterialTheme.colorScheme.errorContainer else SemanticPassGreenContainer,
                                                        shape = RoundedCornerShape(8.dp)
                                                    ) {
                                                        Text(
                                                            text = "${summary.percentage}% • ${summary.outcome.name}",
                                                            fontFamily = JetBrainsMonoFontFamily,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (summary.outcome == ExamPassOutcome.FAIL) MaterialTheme.colorScheme.onErrorContainer else SemanticOnPassGreenContainer,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                                HorizontalDivider()
                                                summary.subjectEvaluations.forEach { ev ->
                                                    val contPart = when {
                                                        ev.continuousAbsent -> "ABS"
                                                        ev.continuous != null -> ExamResultCalculator.formatMark(ev.continuous)
                                                        else -> null
                                                    }
                                                    val sumPart = when {
                                                        ev.summativeAbsent -> "ABS"
                                                        ev.summative != null -> ExamResultCalculator.formatMark(ev.summative)
                                                        else -> null
                                                    }
                                                    val hasParts = contPart != null || sumPart != null
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = ev.spec.subjectName,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                fontWeight = FontWeight.Medium
                                                            )
                                                            val subMeta = buildString {
                                                                append(if (isBangla) "পূর্ণমান ${ev.spec.fullMarks}" else "Full ${ev.spec.fullMarks}")
                                                                if (hasParts) {
                                                                    append(" • ")
                                                                    append(if (isBangla) "ধা: ${contPart ?: "—"} + সা: ${sumPart ?: "—"}" else "C: ${contPart ?: "—"} + S: ${sumPart ?: "—"}")
                                                                }
                                                            }
                                                            Text(
                                                                text = subMeta,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                        val scoreStr = when {
                                                            ev.isAbsent -> "ABS"
                                                            ev.obtained != null -> "${ExamResultCalculator.formatMark(ev.obtained)}/${ev.spec.fullMarks} (${ev.letterGrade})"
                                                            else -> "—"
                                                        }
                                                        Text(
                                                            text = scoreStr,
                                                            fontFamily = JetBrainsMonoFontFamily,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (!ev.isPassed && (ev.hasScore || ev.isAbsent)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (publishedExams.isNotEmpty()) {
                                val vsClassItems = childProfile.subjectMetrics
                                    .filter { it.avgPct > 0 || it.failCount > 0 }
                                    .map { m ->
                                        val clsAvg = classBenchmark?.subjectAvgByKey?.get(m.subjectKey)
                                            ?: classBenchmark?.subjectAvgByNameLower?.get(m.subjectName.lowercase())
                                            ?: 0
                                        SubjectComparisonMetric(m.subjectName, m.avgPct, clsAvg)
                                    }
                                if (vsClassItems.isNotEmpty()) {
                                    item(key = "guardian_vs_class_avg") {
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                            shape = RoundedCornerShape(18.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    text = if (isBangla) "বিষয়ভিত্তিক নম্বর বনাম শ্রেণির গড় (প্রকাশিত)" else "Subject Score vs Class Avg (Published)",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                SubjectComparisonBarChart(
                                                    items = vsClassItems,
                                                    studentLabel = child.primaryName(),
                                                    classAvgLabel = if (isBangla) "শ্রেণির গড় %" else "Class Avg %"
                                                )
                                            }
                                        }
                                    }
                                }

                                val contSum = childProfile.subjectMetrics
                                    .filter { it.continuousPct != null || it.summativePct != null }
                                    .map { m -> ContSumBarMetric(m.subjectName, m.continuousPct, m.summativePct, m.avgPct, m.failCount > 0 || m.absCount > 0) }
                                if (contSum.isNotEmpty()) {
                                    item(key = "guardian_cont_sum") {
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                            shape = RoundedCornerShape(18.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    text = if (isBangla) "ধারাবাহিক বনাম সামষ্টিক মূল্যায়ন" else "Continuous vs. Summative Split",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                SubjectContSumGroupedChart(
                                                    items = contSum,
                                                    continuousLabel = if (isBangla) "ধারাবাহিক %" else "Continuous %",
                                                    summativeLabel = if (isBangla) "সামষ্টিক %" else "Summative %"
                                                )
                                            }
                                        }
                                    }
                                }

                                val whatIfInputs = WhatIfScoreCalculator.buildSubjectInputs(childProfile)
                                if (whatIfInputs.isNotEmpty()) {
                                    item(key = "guardian_what_if") {
                                        WhatIfScoreSimulatorCard(
                                            inputs = whatIfInputs,
                                            benchmark = classBenchmark,
                                            isBangla = isBangla
                                        )
                                    }
                                }
                            }

                            if (child.guidanceText.isNotBlank()) {
                                item(key = "guardian_result_guidance_card") {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("guardian_result_guidance_card")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (isBangla) "শিক্ষকের বিষয়ভিত্তিক নির্দেশনা" else "Teacher Subject-Wise Guidance",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = child.guidanceText,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            if (child.guidanceUpdatedAtMs > 0L) {
                                                val updatedFmt = remember(child.guidanceUpdatedAtMs) {
                                                    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
                                                        .format(Date(child.guidanceUpdatedAtMs))
                                                }
                                                Text(
                                                    text = if (isBangla) "আপডেট: $updatedFmt" else "Updated: $updatedFmt",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        GuardianTab.ATTENDANCE -> {
                            item(key = "guardian_att_heatmap") {
                                AttendanceCalendarHeatmapCard(
                                    cells = scoutMetrics.heatmapCells,
                                    daysPresent = child.daysPresent,
                                    totalSchoolDays = child.totalSchoolDays,
                                    isBangla = isBangla
                                )
                            }

                            item(key = "guardian_att_donut") {
                                val present = child.daysPresent.toInt().coerceAtLeast(0)
                                val absent = (child.totalSchoolDays - child.daysPresent).toInt().coerceAtLeast(0)
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = if (isBangla) "মোট উপস্থিতির হিসাব" else "Annual Attendance Summary",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        PerformancePieChart(
                                            slices = listOf(
                                                PieTierSlice(if (isBangla) "উপস্থিত দিন" else "Present Days", present, SemanticPassGreen),
                                                PieTierSlice(if (isBangla) "অনুপস্থিত দিন" else "Absent Days", absent, MaterialTheme.colorScheme.error)
                                            ),
                                            centerValue = "${child.attendancePercentage()}%",
                                            centerLabel = if (isBangla) "হাজিরা" else "Attend"
                                        )
                                    }
                                }
                            }

                            item(key = "guardian_att_daily_diary") {
                                StudentDailyDiaryCard(
                                    schoolId = schoolId,
                                    student = child,
                                    diaries = snapshot.dailyDiaries,
                                    isBangla = isBangla,
                                    isTeacherMode = false,
                                    localSeenDiaryIds = localSeenDiaryIds,
                                    onMarkSeen = markDiarySeenForActiveChild
                                )
                            }

                            item(key = "guardian_notices") {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = if (isBangla) "বিদ্যালয়ের নোটিশ ও বার্তা (${scopedNotices.size})" else "School Notices (${scopedNotices.size})",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (scopedNotices.isEmpty()) {
                                            Text(
                                                text = if (isBangla) "বিগত ৭ দিনের কোনো প্রযোজ্য নোটিশ নেই।" else "No active school or class notices in the last 7 days.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            scopedNotices.take(12).forEach { notice ->
                                                val isAcked = notice.id in acknowledgedNoticeLocalIds ||
                                                    snapshot.notifications.any {
                                                        it.relatedNoticeId == notice.id && it.acknowledgedByGuardian
                                                    }
                                                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        Text(notice.title.ifBlank { notice.targetLabel }, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                                        Text(notice.messageBody, style = MaterialTheme.typography.bodySmall)
                                                        if (isAcked) {
                                                            Surface(
                                                                color = SemanticPassGreenContainer,
                                                                shape = RoundedCornerShape(8.dp)
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                                ) {
                                                                    Icon(
                                                                        Icons.Rounded.CheckCircle,
                                                                        contentDescription = null,
                                                                        tint = SemanticPassGreen,
                                                                        modifier = Modifier.size(15.dp)
                                                                    )
                                                                    Text(
                                                                        text = if (isBangla) "আপনি এটি দেখেছেন ও বুঝেছেন ✓" else "Seen & Acknowledged ✓",
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = SemanticOnPassGreenContainer
                                                                    )
                                                                }
                                                            }
                                                        } else {
                                                            Button(
                                                                onClick = {
                                                                    acknowledgedNoticeLocalIds = acknowledgedNoticeLocalIds + notice.id
                                                                    scope.launch {
                                                                        repository.acknowledgeParentNoticeAsGuardian(
                                                                            schoolId = schoolId,
                                                                            notice = notice,
                                                                            guardianPhone = guardianPhone,
                                                                            childLabel = childDisplayLabel
                                                                        )
                                                                        snackbarHostState.showSnackbar(
                                                                            if (isBangla) "ধন্যবাদ! শিক্ষক ও অ্যাডমিনকে জানানো হয়েছে।" else "Thank you! Teacher & Admin notified."
                                                                        )
                                                                    }
                                                                },
                                                                colors = ButtonDefaults.buttonColors(
                                                                    containerColor = SemanticPassGreen,
                                                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                                                ),
                                                                shape = RoundedCornerShape(10.dp),
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .testTag("guardian_ack_notice_${notice.id}")
                                                            ) {
                                                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                                Spacer(Modifier.width(6.dp))
                                                                Text(
                                                                    text = if (isBangla) "মেসেজটি দেখেছি ও বুঝেছি (Acknowledge)" else "Message Seen & Understood",
                                                                    fontWeight = FontWeight.Bold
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

                        GuardianTab.GALLERY -> {
                            item(key = "guardian_school_life_gallery") {
                                SchoolLifeGalleryCard(
                                    schoolId = schoolId,
                                    photos = snapshot.schoolLifePhotos,
                                    isAdmin = false,
                                    isBangla = isBangla,
                                    onUploadPhotoBytes = { _, _, _, _, done -> done() },
                                    onDeletePhoto = null
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNotificationsSheet) {
        NotificationCenterSheet(
            notifications = guardianNotifications,
            readIds = readNotificationIds,
            isBangla = isBangla,
            isGuardianMode = true,
            onMarkRead = { ids ->
                AppPreferences.markNotificationsRead(context, "${schoolId}_$guardianPhone", ids)
                readNotificationIds = readNotificationIds + ids
            },
            onMarkAllRead = {
                val allIds = guardianNotifications.mapNotNull { it.id.takeIf(String::isNotBlank) }
                AppPreferences.markNotificationsRead(context, "${schoolId}_$guardianPhone", allIds)
                readNotificationIds = readNotificationIds + allIds
                popupNotification = null
            },
            onAcknowledgeAsGuardian = { item ->
                scope.launch {
                    repository.acknowledgeNotificationAsGuardian(schoolId, item, childDisplayLabel)
                    if (item.id.isNotBlank()) {
                        AppPreferences.markNotificationsRead(context, "${schoolId}_$guardianPhone", listOf(item.id))
                        readNotificationIds = readNotificationIds + item.id
                    }
                    snackbarHostState.showSnackbar(
                        if (isBangla) "শিক্ষক ও অ্যাডমিনকে জানানো হয়েছে যে আপনি এটি দেখেছেন।" else "Teacher notified that you acknowledged this alert."
                    )
                }
            },
            onDismiss = { showNotificationsSheet = false }
        )
    }

    if (showPaletteDialog) {
        AlertDialog(
            onDismissRequest = { showPaletteDialog = false },
            title = { Text(if (isBangla) "রঙ ও থিম পরিবর্তন" else "Theme Palette") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemePalette.entries.forEach { pal ->
                        OutlinedButton(
                            onClick = {
                                onSelectPalette(pal)
                                showPaletteDialog = false
                            },
                            border = if (currentPalette == pal) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isBangla) pal.labelBn else pal.labelEn)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPaletteDialog = false }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun GuardianQuickNavCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
