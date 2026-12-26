package com.example

import android.accounts.AccountManager
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Approval
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.SchoolRepository
import com.example.data.local.AppPreferences
import com.example.data.local.SessionRoles
import com.example.data.local.UpdateLinkHelper
import com.example.data.model.AcademicYearArchivePolicy
import com.example.data.model.ExamDefaults
import com.example.data.model.GovtPortalHelper
import com.example.data.model.LessonPlanRecord
import com.example.data.model.MessagingPlatforms
import com.example.data.model.NoticeBoardFilterHelper
import com.example.data.model.PinAccountRoles
import com.example.data.model.SchoolDefaults
import com.example.data.model.SchoolTeacherMember
import com.example.data.model.SmartRoutineDefaults
import com.example.data.model.StudentRecord
import com.example.data.model.TeacherApprovalStatuses
import com.example.data.model.YearEditLockStatus
import com.example.export.AppShareHelper
import com.example.export.BackupParseResult
import com.example.export.ExcelBackupManager
import com.example.export.ExportTargetFormat
import com.example.export.RawWorkbookPreview
import com.example.export.ReportExporter
import com.example.export.RestoreModuleScope
import com.example.export.ShareAppDialog
import com.example.messaging.ParentMessagingHelper
import com.example.ui.components.EditMyTeacherProfileDialog
import com.example.ui.components.ExportShareBottomSheet
import com.example.ui.components.NotificationBellButton
import com.example.ui.components.NotificationCenterSheet
import com.example.ui.components.PendingApprovalScreen
import com.example.ui.components.UniversalExcelImportDialog
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.LocalLiteMode
import com.example.ui.i18n.stringsForLanguage
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.ApprovalsScreen
import com.example.ui.screens.AttendanceSheetScreen
import com.example.ui.screens.BatchMode
import com.example.ui.screens.ConnectScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FieldSchemaManagerScreen
import com.example.ui.screens.GovtPortalScreen
import com.example.ui.screens.GuardianPortalScreen
import com.example.ui.screens.LessonPlanScreen
import com.example.ui.screens.PromotionRollManagerScreen
import com.example.ui.screens.RegisterScreen
import com.example.ui.screens.RoutineScreen
import com.example.ui.screens.SchoolEntryScreen
import com.example.ui.screens.SchoolSettingsScreen
import com.example.ui.screens.StudentEditorScreen
import com.example.ui.screens.StudentMarksheetScreen
import com.example.ui.screens.StudentProfileScreen
import com.example.ui.theme.AppThemePalette
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ShikkhaKhataTheme
import com.example.data.drive.DriveAuthOutcome
import com.example.data.drive.GoogleDrivePhotoService
import com.example.ui.viewmodel.SchoolViewModel
import com.example.ui.viewmodel.UiState
import com.example.util.ClassTimerPhase
import com.example.util.ClassTimerScheduler
import com.example.util.ClassTimerTrigger
import com.example.util.LocalPhotoStore
import com.example.util.NetworkMonitor
import com.example.util.NotificationSoundPlayer
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("Overview", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    REGISTER("Students", Icons.Rounded.Groups, Icons.Outlined.Groups),
    ATTENDANCE("Attend", Icons.Rounded.EventAvailable, Icons.Outlined.EventAvailable),
    CHARTS("Charts", Icons.Rounded.PieChart, Icons.Outlined.PieChart),
    SCHOOL("School", Icons.Rounded.School, Icons.Outlined.School),
    ADMIN_PANEL("Admin", Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings);

    fun localizedLabel(strings: AppStrings): String = when (this) {
        DASHBOARD -> strings.tabDashboard
        REGISTER -> strings.tabRegister
        ATTENDANCE -> strings.tabAttendance
        CHARTS -> strings.tabCharts
        SCHOOL -> strings.tabSchool
        ADMIN_PANEL -> strings.tabAdminPanel
    }
}

private enum class SchoolSubTab {
    APPROVALS,
    CONNECT,
    SETTINGS;

    fun localizedLabel(strings: AppStrings): String = when (this) {
        APPROVALS -> strings.subTabApprovals
        CONNECT -> strings.subTabConnect
        SETTINGS -> strings.subTabSettings
    }
}

private sealed interface ExportRequest {
    data class SingleStudent(val student: StudentRecord) : ExportRequest
    data class StudentList(val students: List<StudentRecord>, val label: String) : ExportRequest
}

private fun provideFirestore(context: Context): FirebaseFirestore {
    val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
    val db = FirebaseFirestore.getInstance(databaseId)
    try {
        db.firestoreSettings = firestoreSettings {
            setLocalCacheSettings(
                persistentCacheSettings {
                    setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                }
            )
        }
    } catch (_: Exception) {
        // Firestore settings already initialized in this process
    }
    return db
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppNavigation()
        }
    }
}

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val db = remember(context) { provideFirestore(context) }
    val repository = remember(db, context) {
        SchoolRepository(
            db = db,
            isOnlineProvider = { NetworkMonitor.isCurrentlyOnline(context.applicationContext) }
        )
    }
    var session by remember {
        mutableStateOf(AppPreferences.loadSession(context, BuildConfig.VERSION_CODE))
    }
    var appLanguage by remember {
        mutableStateOf(AppLanguage.fromCode(AppPreferences.loadLanguageCode(context)))
    }
    var themePalette by remember {
        mutableStateOf(AppThemePalette.fromKey(AppPreferences.loadThemePaletteKey(context)))
    }
    var isLiteMode by remember {
        mutableStateOf(AppPreferences.loadLiteModeEnabled(context))
    }
    val appStrings = remember(appLanguage) { stringsForLanguage(appLanguage) }
    val updateLanguage: (AppLanguage) -> Unit = { lang ->
        appLanguage = lang
        AppPreferences.saveLanguageCode(context, lang.code)
    }
    val updatePalette: (AppThemePalette) -> Unit = { pal ->
        themePalette = pal
        AppPreferences.saveThemePaletteKey(context, pal.key)
    }
    val toggleLiteMode: () -> Unit = {
        val next = !isLiteMode
        isLiteMode = next
        AppPreferences.saveLiteModeEnabled(context, next)
    }

    ShikkhaKhataTheme(palette = themePalette) {
        CompositionLocalProvider(
            LocalAppLanguage provides appLanguage,
            LocalAppStrings provides appStrings,
            LocalLiteMode provides isLiteMode
        ) {
            if (session.activeSchoolId.isBlank()) {
                SchoolEntryScreen(
                    deviceId = session.deviceId,
                    initialTeacherName = session.teacherName,
                    initialTeacherPhone = session.teacherPhone,
                    recentSchools = session.recentSchools,
                    repository = repository,
                    onToggleLanguage = {
                        updateLanguage(if (appLanguage == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN)
                    },
                    isLiteMode = isLiteMode,
                    onToggleLiteMode = toggleLiteMode,
                    onEnteredSchool = { schoolId, teacherName, teacherPhone ->
                        AppPreferences.saveActiveSchool(context, schoolId, teacherName, teacherPhone)
                        session = AppPreferences.loadSession(context, BuildConfig.VERSION_CODE)
                    },
                    onEnteredGuardian = { schoolId, guardianPhone, verifiedIds ->
                        AppPreferences.saveGuardianSession(context, schoolId, guardianPhone, verifiedIds)
                        session = AppPreferences.loadSession(context, BuildConfig.VERSION_CODE)
                    }
                )
            } else if (session.isGuardianMode()) {
                key(session.activeSchoolId, session.guardianPhone, session.role) {
                    GuardianPortalScreen(
                        schoolId = session.activeSchoolId,
                        guardianPhone = session.guardianPhone,
                        verifiedStudentIds = session.guardianVerifiedStudentIds,
                        initialYear = session.selectedYear,
                        repository = repository,
                        currentPalette = themePalette,
                        onSelectPalette = updatePalette,
                        isLiteMode = isLiteMode,
                        onToggleLiteMode = toggleLiteMode,
                        onSelectLanguage = updateLanguage,
                        onLogout = {
                            AppPreferences.clearActiveSchool(context)
                            session = AppPreferences.loadSession(context, BuildConfig.VERSION_CODE)
                        }
                    )
                }
            } else {
                key(session.activeSchoolId, session.deviceId, session.teacherPhone) {
                    SharedSchoolApp(
                        schoolId = session.activeSchoolId,
                        deviceId = session.deviceId,
                        teacherName = session.teacherName,
                        teacherPhone = session.teacherPhone,
                        recentSchools = session.recentSchools,
                        initialYear = session.selectedYear,
                        upgradedNotice = session.upgradedNoticeMessage,
                        db = db,
                        currentPalette = themePalette,
                        isLiteMode = isLiteMode,
                        onToggleLiteMode = toggleLiteMode,
                        onSelectPalette = updatePalette,
                        onSelectLanguage = updateLanguage,
                        onSchoolIdMigrated = { newSchoolId ->
                            AppPreferences.saveActiveSchool(
                                context,
                                newSchoolId,
                                session.teacherName,
                                session.teacherPhone
                            )
                            session = AppPreferences.loadSession(context, BuildConfig.VERSION_CODE)
                        },
                        onSwitchSchool = {
                            AppPreferences.clearActiveSchool(context)
                            session = AppPreferences.loadSession(context, BuildConfig.VERSION_CODE)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SharedSchoolApp(
    schoolId: String,
    deviceId: String,
    teacherName: String,
    teacherPhone: String,
    recentSchools: List<String> = emptyList(),
    initialYear: Int,
    upgradedNotice: String?,
    db: FirebaseFirestore,
    currentPalette: AppThemePalette = AppThemePalette.FACEBOOK_BLUE,
    isLiteMode: Boolean = false,
    onToggleLiteMode: () -> Unit = {},
    onSelectPalette: (AppThemePalette) -> Unit = {},
    onSelectLanguage: (AppLanguage) -> Unit,
    onSchoolIdMigrated: (String) -> Unit = {},
    onSwitchSchool: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    val scope = rememberCoroutineScope()

    val viewModel: SchoolViewModel = viewModel(
        key = "${schoolId}_${deviceId}_${teacherPhone}",
        factory = viewModelFactory {
            initializer {
                SchoolViewModel(
                    repository = SchoolRepository(
                        db = db,
                        isOnlineProvider = { NetworkMonitor.isCurrentlyOnline(context.applicationContext) }
                    ),
                    schoolId = schoolId,
                    deviceId = deviceId,
                    teacherName = teacherName,
                    teacherPhone = teacherPhone,
                    initialYear = initialYear,
                    appContext = context.applicationContext
                )
            }
        }
    )

    val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()
    val workspaceState by viewModel.schoolWorkspaceState.collectAsStateWithLifecycle()
    val isAdminRaw by viewModel.isAdminState.collectAsStateWithLifecycle()
    val canInputDataRaw by viewModel.canInputDataState.collectAsStateWithLifecycle()
    val moduleControls by viewModel.moduleControlSettingsState.collectAsStateWithLifecycle()
    val isClientOutdated by viewModel.isClientOutdatedState.collectAsStateWithLifecycle()
    val isAdmin = isAdminRaw && !isClientOutdated
    val canEditProfiles = !isClientOutdated && (isAdmin || canInputDataRaw)
    val canEditExamMarks = canEditProfiles && moduleControls.examMarksBatchEntryEnabled
    val canEditGovtPortals = canEditProfiles && moduleControls.govtPortalsEditEnabled
    val canUseOfflineScanner = canEditProfiles && moduleControls.offlineDocScannerEnabled
    val canUsePromotionTools = isAdmin && moduleControls.classPromotionBulkToolsEnabled
    val studentsState by viewModel.studentsState.collectAsStateWithLifecycle()
    val subjectsState by viewModel.subjectsState.collectAsStateWithLifecycle()
    val customFieldsState by viewModel.customFieldsState.collectAsStateWithLifecycle()
    val attendanceLogsState by viewModel.attendanceLogsState.collectAsStateWithLifecycle()
    val pendingChangesState by viewModel.pendingChangesState.collectAsStateWithLifecycle()
    val parentNoticesState by viewModel.parentNoticesState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val filteredStudents by viewModel.filteredStudents.collectAsStateWithLifecycle()
    val pendingApprovalsCount by viewModel.pendingApprovalsCount.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedClassFilter by viewModel.selectedClassFilter.collectAsStateWithLifecycle()
    val quickFilter by viewModel.quickFilter.collectAsStateWithLifecycle()
    val fieldFilter by viewModel.fieldFilter.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val lastSyncError by viewModel.lastSyncError.collectAsStateWithLifecycle()
    val syncDiagnostics by viewModel.syncDiagnostics.collectAsStateWithLifecycle()
    val isCheckingSync by viewModel.isCheckingSync.collectAsStateWithLifecycle()
    val photoSyncProgress by viewModel.photoSyncProgress.collectAsStateWithLifecycle()
    val lastDriveError by viewModel.lastDriveError.collectAsStateWithLifecycle()
    val driveTestStatus by viewModel.driveTestStatus.collectAsStateWithLifecycle()
    var isTestingDrive by remember { mutableStateOf(false) }
    var isUploadingSchoolLifePhoto by remember { mutableStateOf(false) }
    val isOnline by viewModel.isOnlineState.collectAsStateWithLifecycle()
    val hasPendingSync by viewModel.hasPendingSyncState.collectAsStateWithLifecycle()
    val isCurrentTeacherPendingApproval by viewModel.isCurrentTeacherPendingApproval.collectAsStateWithLifecycle()
    val currentTeacherMember by viewModel.currentTeacherMemberState.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val systemSnapshots by viewModel.systemSnapshotsState.collectAsStateWithLifecycle()
    val softDeletedStudents by viewModel.softDeletedStudentsState.collectAsStateWithLifecycle()
    val guardianAccountsState by viewModel.guardianAccountsState.collectAsStateWithLifecycle()
    val pinAccountsState by viewModel.pinAccountsState.collectAsStateWithLifecycle()
    val allYearsStudents by viewModel.allYearsStudentsState.collectAsStateWithLifecycle()
    val yearArchiveEvaluation by viewModel.yearArchiveEvaluation.collectAsStateWithLifecycle()
    val routinesState by viewModel.routinesState.collectAsStateWithLifecycle()
    val lessonPlansState by viewModel.lessonPlansState.collectAsStateWithLifecycle()
    val holidaysState by viewModel.holidayCalendarState.collectAsStateWithLifecycle()
    val todaySchoolStatus by viewModel.todaySchoolStatusState.collectAsStateWithLifecycle()
    val teacherLeavesState by viewModel.teacherLeavesState.collectAsStateWithLifecycle()
    val schoolLifePhotosState by viewModel.schoolLifePhotosState.collectAsStateWithLifecycle()
    val dailyDiariesState by viewModel.dailyDiariesState.collectAsStateWithLifecycle()
    val readNoticeIds by viewModel.readNoticeIdsState.collectAsStateWithLifecycle()
    val localUndoSnapshot by viewModel.localUndoSnapshotState.collectAsStateWithLifecycle()
    val scopedNotifications by viewModel.scopedNotificationsState.collectAsStateWithLifecycle()
    val unreadNotificationsCount by viewModel.unreadNotificationsCountState.collectAsStateWithLifecycle()
    val readNotificationIds by viewModel.readNotificationIdsState.collectAsStateWithLifecycle()
    val latestNotificationBanner by viewModel.latestIncomingNotificationBanner.collectAsStateWithLifecycle()
    val customDropdownOptions by viewModel.customDropdownOptionsState.collectAsStateWithLifecycle()
    val customGovtPortals by viewModel.customGovtPortalsState.collectAsStateWithLifecycle()
    val masterServerOffsetMs by viewModel.masterServerOffsetMsState.collectAsStateWithLifecycle()
    val masterSchoolRequests by viewModel.masterSchoolRequestsState.collectAsStateWithLifecycle()
    val managedSchools by viewModel.managedSchoolsState.collectAsStateWithLifecycle()
    val lastIssuedMasterPin by viewModel.lastIssuedMasterPinState.collectAsStateWithLifecycle()

    val activeUnreadNoticeIds = remember(parentNoticesState, readNoticeIds) {
        val notices = (parentNoticesState as? UiState.Success)?.data.orEmpty()
        val nowMs = System.currentTimeMillis()
        NoticeBoardFilterHelper.filterForTeacherOrAdmin(notices, nowMs)
            .filter { n ->
                n.id.isNotBlank() &&
                    n.id !in readNoticeIds &&
                    "notice_${n.id}" !in readNoticeIds
            }
            .map { it.id }
    }
    var acknowledgedMenuNoticeIds by remember(schoolId) { mutableStateOf(emptySet<String>()) }
    var acknowledgedMenuApprovalsCount by remember(schoolId) { mutableIntStateOf(0) }

    var activeTab by rememberSaveable(schoolId) { mutableStateOf(MainTab.DASHBOARD) }
    LaunchedEffect(activeTab) {
        viewModel.setAnalyticsTabActive(activeTab == MainTab.CHARTS || activeTab == MainTab.DASHBOARD)
    }
    var activeSchoolSubTab by rememberSaveable(schoolId) { mutableStateOf(SchoolSubTab.APPROVALS) }
    var openRegisterInBatch by rememberSaveable { mutableStateOf(false) }
    var isRegisterBatchModeActive by rememberSaveable { mutableStateOf(false) }
    var batchNavRevealNonce by remember { mutableIntStateOf(0) }
    var isBatchNavVisible by remember { mutableStateOf(true) }
    var batchTargetClass by rememberSaveable { mutableStateOf<String?>(null) }
    var batchTargetSubjectId by rememberSaveable { mutableStateOf<String?>(null) }
    var batchInitialModeEnum by rememberSaveable { mutableStateOf<BatchMode?>(null) }
    var showFieldManager by rememberSaveable { mutableStateOf(false) }
    var showPromotionManager by rememberSaveable { mutableStateOf(false) }
    var showGovtPortalHelper by rememberSaveable { mutableStateOf(false) }
    var requestedQrPortalUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var requestedQrStudentId by rememberSaveable { mutableStateOf("") }
    var requestedQrNonce by remember { mutableIntStateOf(0) }
    var showRoutineScreen by rememberSaveable { mutableStateOf(false) }
    var showLessonPlanScreen by rememberSaveable { mutableStateOf(false) }
    var showDailyDiaryDialog by rememberSaveable(schoolId) { mutableStateOf(false) }
    var pendingLessonPlanDraft by remember { mutableStateOf<LessonPlanRecord?>(null) }
    var showNotificationSheet by rememberSaveable(schoolId) { mutableStateOf(false) }
    var showTopMenu by remember { mutableStateOf(false) }
    var showShareAppDialog by rememberSaveable { mutableStateOf(false) }
    var showAppUpdateDialog by rememberSaveable { mutableStateOf(false) }
    var showSetSchoolIdDialog by rememberSaveable(schoolId) { mutableStateOf(false) }
    var showEditMyProfileDialog by rememberSaveable { mutableStateOf(false) }
    var showPalettePickerDialog by rememberSaveable { mutableStateOf(false) }
    var showArchiveUnlockDialog by remember { mutableStateOf(false) }
    var adminEditingTeacher by remember { mutableStateOf<SchoolTeacherMember?>(null) }
    var dismissedUpdateBannerCode by rememberSaveable { mutableStateOf(0L) }
    var lastFullBackupAtMs by remember(schoolId) {
        mutableStateOf(AppPreferences.loadLastFullBackupAtMs(context, schoolId))
    }
    var dismissedBackupReminderAtMs by remember(schoolId) {
        mutableStateOf(AppPreferences.loadDismissedBackupReminderAtMs(context, schoolId))
    }
    var viewingProfileStudentId by rememberSaveable { mutableStateOf<String?>(null) }
    var viewingProfileStudent by remember { mutableStateOf<StudentRecord?>(null) }
    var manualCommandCenterOverride by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var marksheetStudentId by rememberSaveable { mutableStateOf<String?>(null) }
    var marksheetStudent by remember { mutableStateOf<StudentRecord?>(null) }
    var marksheetInitialEditMode by rememberSaveable { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<StudentRecord?>(null) }
    var activeExportRequest by remember { mutableStateOf<ExportRequest?>(null) }
    var pendingSaveBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingSaveLabel by remember { mutableStateOf("File") }
    var pendingSaveIsFullBackup by remember { mutableStateOf(false) }
    var pendingRestorePreview by remember { mutableStateOf<BackupParseResult?>(null) }
    var pendingRawWorkbookPreview by remember { mutableStateOf<RawWorkbookPreview?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardManager = LocalClipboardManager.current
    var driveConnectedEmail by remember(schoolId) {
        mutableStateOf(GoogleDrivePhotoService.savedConnectedEmail(context))
    }
    var isSyncingDrivePhoto by remember { mutableStateOf(false) }
    var pendingDriveAction by remember {
        mutableStateOf<(suspend (accessToken: String, accountEmail: String) -> Unit)?>(null)
    }

    var pendingDrivePreferredEmail by remember { mutableStateOf<String?>(null) }
    var pendingDriveCancelCallback by remember { mutableStateOf<(() -> Unit)?>(null) }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val actionToRun = pendingDriveAction
        pendingDriveAction = null
        val onCancelOrFail = pendingDriveCancelCallback
        pendingDriveCancelCallback = null
        val fallbackEmail = pendingDrivePreferredEmail
        pendingDrivePreferredEmail = null
        if (result.resultCode == Activity.RESULT_OK) {
            scope.launch {
                val auth = GoogleDrivePhotoService.handleConsentIntentResult(
                    context = context,
                    data = result.data,
                    fallbackEmail = fallbackEmail
                )
                when (auth) {
                    is DriveAuthOutcome.Authorized -> {
                        viewModel.clearDriveError()
                        driveConnectedEmail = auth.accountEmail
                        try {
                            actionToRun?.invoke(auth.accessToken, auth.accountEmail)
                        } finally {
                            onCancelOrFail?.invoke()
                        }
                    }
                    is DriveAuthOutcome.Failure -> {
                        viewModel.reportDriveError(auth.message)
                        Toast.makeText(context, auth.message, Toast.LENGTH_LONG).show()
                        onCancelOrFail?.invoke()
                    }
                    is DriveAuthOutcome.NeedsConsent -> {
                        onCancelOrFail?.invoke()
                    }
                }
            }
        } else {
            onCancelOrFail?.invoke()
            scope.launch {
                val inspected = if (result.data != null) {
                    GoogleDrivePhotoService.handleConsentIntentResult(
                        context = context,
                        data = result.data,
                        fallbackEmail = fallbackEmail
                    )
                } else null
                val errMsg = when (inspected) {
                    is DriveAuthOutcome.Failure -> inspected.message
                    else -> if (!fallbackEmail.isNullOrBlank()) {
                        "Google blocked or cancelled Drive access for $fallbackEmail. Make sure $fallbackEmail is added to OAuth Test Users on project gen-lang-client-0998631791."
                    } else {
                        "Google Drive authorization was cancelled or blocked."
                    }
                }
                viewModel.reportDriveError(errMsg)
                Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
            }
        }
    }

    fun launchWithDriveAuth(
        forceSwitchAccount: Boolean = false,
        preferredEmail: String? = null,
        onCancelOrFail: (() -> Unit)? = null,
        onAuthorized: suspend (accessToken: String, accountEmail: String) -> Unit
    ) {
        scope.launch {
            if (!preferredEmail.isNullOrBlank()) {
                pendingDrivePreferredEmail = preferredEmail
            }
            if (forceSwitchAccount) {
                GoogleDrivePhotoService.switchAccount(context)
            }
            when (
                val auth = GoogleDrivePhotoService.authorizeDrive(
                    context = context,
                    forceRefresh = forceSwitchAccount,
                    preferredEmail = preferredEmail
                )
            ) {
                is DriveAuthOutcome.Authorized -> {
                    viewModel.clearDriveError()
                    driveConnectedEmail = auth.accountEmail
                    try {
                        onAuthorized(auth.accessToken, auth.accountEmail)
                    } finally {
                        onCancelOrFail?.invoke()
                    }
                }
                is DriveAuthOutcome.NeedsConsent -> {
                    pendingDriveAction = onAuthorized
                    pendingDriveCancelCallback = onCancelOrFail
                    driveConsentLauncher.launch(
                        IntentSenderRequest.Builder(auth.pendingIntent).build()
                    )
                }
                is DriveAuthOutcome.Failure -> {
                    viewModel.reportDriveError(auth.message)
                    Toast.makeText(context, auth.message, Toast.LENGTH_LONG).show()
                    onCancelOrFail?.invoke()
                }
            }
        }
    }

    val driveAccountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val chosenEmail = if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)?.trim().orEmpty()
        } else ""
        if (chosenEmail.isNotBlank()) {
            pendingDrivePreferredEmail = chosenEmail
            launchWithDriveAuth(forceSwitchAccount = true, preferredEmail = chosenEmail) { token, email ->
                val linkRes = viewModel.linkDriveWorkspaceFolder(token, email)
                if (linkRes.isSuccess) {
                    viewModel.syncAllLocalPhotosToDrive(
                        context = context,
                        accessToken = token,
                        accountEmail = email,
                        onlyUnsyncedForAccount = true,
                        extraSchoolIds = recentSchools
                    )
                    Toast.makeText(
                        context,
                        "Connected Google Drive: $email",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(
                        context,
                        linkRes.exceptionOrNull()?.message ?: "Could not access Google Drive folder.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    val workspace = (workspaceState as? UiState.Success)?.data
    val trimmedUpdateUrl = UpdateLinkHelper.normalizeWebUrl(workspace?.appUpdateUrl.orEmpty())
    val hasValidUpdateUrl = trimmedUpdateUrl.isNotBlank()
    val remoteVersionCode = workspace?.latestAppVersionCode ?: 0L
    val hasRemoteUpdate = remoteVersionCode > BuildConfig.VERSION_CODE.toLong() && hasValidUpdateUrl
    val remoteAppVersionTag = workspace?.appVersion?.trim().orEmpty()
    var ackRemoteVersionTag by remember(schoolId) {
        mutableStateOf(AppPreferences.loadAcknowledgedRemoteAppVersion(context, schoolId))
    }
    val hasWorkspaceAppVersionNotice = remoteAppVersionTag.isNotBlank() &&
        !remoteAppVersionTag.equals(BuildConfig.VERSION_NAME.trim(), ignoreCase = true) &&
        !remoteAppVersionTag.equals(ackRemoteVersionTag, ignoreCase = true)
    val teacherProfileView = remember(workspace, teacherName) {
        workspace?.toTeacherProfileView(teacherName)
    }
    val allStudents = (studentsState as? UiState.Success)?.data ?: emptyList()
    val subjects = (subjectsState as? UiState.Success)?.data ?: emptyList()
    val customFields = (customFieldsState as? UiState.Success)?.data ?: emptyList()
    val attendanceLogs = (attendanceLogsState as? UiState.Success)?.data ?: emptyList()
    val examConfigs = remember(workspace?.examConfigs) {
        ExamDefaults.ensureThreeExams(workspace?.examConfigs.orEmpty())
    }
    val isMarksArchiveLocked = !yearArchiveEvaluation.isMarksEditable
    val archiveLockMessage = remember(yearArchiveEvaluation, currentLanguage) {
        AcademicYearArchivePolicy.bannerText(
            yearArchiveEvaluation,
            isBangla = currentLanguage == AppLanguage.BN
        )
    }
    val mergedRoutines = remember(routinesState, schoolId) {
        SmartRoutineDefaults.mergedAllClassRoutines(routinesState, schoolId)
    }
    val teacherNamesForRoutine = remember(currentTeacherMember, teacherName) {
        listOfNotNull(
            teacherName.takeIf { it.isNotBlank() },
            currentTeacherMember?.name?.takeIf { it.isNotBlank() },
            currentTeacherMember?.nameEn?.takeIf { it.isNotBlank() },
            currentTeacherMember?.nameBn?.takeIf { it.isNotBlank() }
        ).distinct()
    }
    val upcomingClassesCount = remember(mergedRoutines, teacherNamesForRoutine) {
        SmartRoutineDefaults.findMyUpcomingClasses(mergedRoutines, teacherNamesForRoutine).size
    }

    var activeClassTimerTrigger by remember { mutableStateOf<ClassTimerTrigger?>(null) }
    val firedClassTimerKeys = remember(schoolId, teacherName) { mutableSetOf<String>() }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(lifecycleOwner, mergedRoutines, teacherNamesForRoutine) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val popupEnabled = AppPreferences.loadClassTimerPopupEnabled(context)
                val preToneEnabled = AppPreferences.loadClassTimerPreToneEnabled(context)
                val silentVibrateEnabled = AppPreferences.loadClassTimerSilentVibrateEnabled(context)
                val warnMinutes = AppPreferences.loadClassTimerWarningMinutes(context)

                val due = ClassTimerScheduler.evaluateDueTriggers(
                    routines = mergedRoutines,
                    teacherNames = teacherNamesForRoutine,
                    nowCal = Calendar.getInstance(),
                    warningMinutes = warnMinutes
                )
                due.forEach { trigger ->
                    if (firedClassTimerKeys.add(trigger.triggerKey)) {
                        if (firedClassTimerKeys.size > 150) {
                            firedClassTimerKeys.clear()
                            firedClassTimerKeys.add(trigger.triggerKey)
                        }
                        when (trigger.phase) {
                            ClassTimerPhase.PRE_END_WARNING -> {
                                if (preToneEnabled) {
                                    NotificationSoundPlayer.playGentleChime()
                                }
                                if (popupEnabled) {
                                    activeClassTimerTrigger = trigger
                                }
                            }
                            ClassTimerPhase.PERIOD_END -> {
                                // Silent vibration ONLY on class end (zero audio chime)
                                if (silentVibrateEnabled) {
                                    NotificationSoundPlayer.vibrateSilentEndPattern(context)
                                }
                                if (popupEnabled) {
                                    activeClassTimerTrigger = trigger
                                }
                            }
                        }
                    }
                }
                delay(20_000L)
            }
        }
    }

    LaunchedEffect(isAdmin) {
        if (!isAdmin && activeTab == MainTab.ADMIN_PANEL) {
            activeTab = MainTab.DASHBOARD
        }
    }

    LaunchedEffect(workspace?.schoolStatus, schoolId) {
        val ws = workspace ?: return@LaunchedEffect
        if (!SchoolDefaults.isMasterSchool(schoolId) &&
            com.example.data.model.SchoolStatusValues.isLoginBlocked(ws.normalizedSchoolStatus())
        ) {
            Toast.makeText(
                context,
                if (currentLanguage == AppLanguage.BN) {
                    "এই স্কুল ওয়ার্কস্পেস (${ws.schoolId}) মাস্টার অ্যাডমিন দ্বারা স্থগিত বা আর্কাইভ করা হয়েছে।"
                } else {
                    "School workspace (${ws.schoolId}) is ${ws.normalizedSchoolStatus()} by Master Admin."
                },
                Toast.LENGTH_LONG
            ).show()
            AppPreferences.clearActiveSchool(context)
            onSwitchSchool()
        }
    }

    val effectiveUserPhone = remember(teacherPhone, currentTeacherMember?.phoneNumber) {
        teacherPhone.ifBlank { currentTeacherMember?.phoneNumber.orEmpty() }
    }
    val currentUserPinAccount by remember(viewModel, effectiveUserPhone) {
        viewModel.observeCurrentUserPinAccount(PinAccountRoles.TEACHER, effectiveUserPhone)
    }.collectAsStateWithLifecycle(initialValue = null)

    LaunchedEffect(currentUserPinAccount?.sessionVersion) {
        val acc = currentUserPinAccount ?: return@LaunchedEffect
        if (acc.isPrimaryAdmin) return@LaunchedEffect
        val serverVer = acc.effectiveSessionVersion()
        val localVer = AppPreferences.loadLocalSessionVersion(
            context = context,
            schoolId = schoolId,
            role = SessionRoles.TEACHER,
            phone = acc.phoneNumber.ifBlank { effectiveUserPhone }
        )
        if (serverVer > localVer) {
            Toast.makeText(
                context,
                if (currentLanguage == AppLanguage.BN) {
                    "অ্যাডমিন আপনার সেশন লগআউট করেছেন — আবার লগইন করুন।"
                } else {
                    "Session signed out by Admin — please log in again."
                },
                Toast.LENGTH_LONG
            ).show()
            onSwitchSchool()
        }
    }

    LaunchedEffect(latestNotificationBanner?.id) {
        if (latestNotificationBanner != null) {
            NotificationSoundPlayer.playGentleChime()
        }
    }

    LaunchedEffect(isOnline) {
        if (isOnline && hasPendingSync) {
            viewModel.syncPendingWritesAndCheckUpdates {}
        }
    }

    LaunchedEffect(upgradedNotice) {
        if (!upgradedNotice.isNullOrBlank()) {
            snackbarHostState.showSnackbar(upgradedNotice)
        }
    }

    LaunchedEffect(workspace) {
        val ws = workspace
        if (ws != null) {
            viewModel.ensureLoggedInTeacherInRoster(ws)
        }
    }

    LaunchedEffect(workspace, isAdmin, allStudents.size) {
        val ws = workspace
        if (ws != null && isAdmin && allStudents.isNotEmpty()) {
            val calendarYear = Calendar.getInstance().get(Calendar.YEAR)
            viewModel.checkAndRunAutoCalendarYearRollover(context, calendarYear)
        }
    }

    val handleSavedUri: (Uri?) -> Unit = { uri ->
        val bytes = pendingSaveBytes
        val markBackupCompleted = pendingSaveIsFullBackup
        pendingSaveBytes = null
        pendingSaveIsFullBackup = false
        if (uri != null && bytes != null) {
            try {
                ReportExporter.writeBytesToUri(context, uri, bytes)
                if (markBackupCompleted) {
                    val now = System.currentTimeMillis()
                    AppPreferences.saveLastFullBackupAtMs(context, schoolId, now)
                    lastFullBackupAtMs = now
                }
                val msg = "$pendingSaveLabel saved successfully."
                if (editingStudent != null || viewingProfileStudent != null || marksheetStudent != null) {
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                } else {
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            } catch (e: Exception) {
                val err = e.localizedMessage ?: "Failed to save $pendingSaveLabel"
                if (editingStudent != null || viewingProfileStudent != null || marksheetStudent != null) {
                    Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                } else {
                    scope.launch { snackbarHostState.showSnackbar(err) }
                }
            }
        }
    }

    val pdfSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExportTargetFormat.PDF.mimeType),
        onResult = handleSavedUri
    )
    val csvSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExportTargetFormat.GOOGLE_SHEETS.mimeType),
        onResult = handleSavedUri
    )
    val docxSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExportTargetFormat.MICROSOFT_WORD.mimeType),
        onResult = handleSavedUri
    )
    val xlsxSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExcelBackupManager.MIME_XLSX),
        onResult = handleSavedUri
    )
    val jsonSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExcelBackupManager.MIME_JSON),
        onResult = handleSavedUri
    )
    val restoreDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val parsedRaw = ExcelBackupManager.parseRawWorkbookFromUri(
                    context = context,
                    uri = uri,
                    defaultAcademicYear = selectedYear,
                    existingSubjects = subjects,
                    existingCustomFields = customFields
                )
                if (parsedRaw.isNativeMySchoolBackup && parsedRaw.nativeBackupResult != null) {
                    pendingRestorePreview = parsedRaw.nativeBackupResult
                } else {
                    pendingRawWorkbookPreview = parsedRaw
                }
            } catch (e: Exception) {
                scope.launch {
                    snackbarHostState.showSnackbar(e.localizedMessage ?: "Could not read backup file.")
                }
            }
        }
    }

    val restoreMultiDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            try {
                if (uris.size == 1) {
                    val parsedRaw = ExcelBackupManager.parseRawWorkbookFromUri(
                        context = context,
                        uri = uris.first(),
                        defaultAcademicYear = selectedYear,
                        existingSubjects = subjects,
                        existingCustomFields = customFields
                    )
                    if (parsedRaw.isNativeMySchoolBackup && parsedRaw.nativeBackupResult != null) {
                        pendingRestorePreview = parsedRaw.nativeBackupResult
                    } else {
                        pendingRawWorkbookPreview = parsedRaw
                    }
                } else {
                    pendingRestorePreview = ExcelBackupManager.parseModularBackupFromUris(
                        context = context,
                        uris = uris,
                        defaultAcademicYear = selectedYear,
                        existingSubjects = subjects,
                        existingCustomFields = customFields
                    )
                }
            } catch (e: Exception) {
                scope.launch {
                    snackbarHostState.showSnackbar(e.localizedMessage ?: "Could not read selected backup file(s).")
                }
            }
        }
    }

    val launchExcelBackupToDeviceOrDrive: () -> Unit = {
        pendingSaveBytes = ExcelBackupManager.buildWorkbookXlsxBytes(
            students = allStudents,
            subjects = subjects,
            customFields = customFields,
            attendanceLogs = attendanceLogs,
            pinAccounts = (pinAccountsState as? UiState.Success)?.data.orEmpty(),
            routines = routinesState,
            lessonPlans = lessonPlansState,
            examConfigs = examConfigs,
            holidays = holidaysState,
            teacherLeaves = teacherLeavesState,
            parentNotices = (parentNoticesState as? UiState.Success)?.data.orEmpty(),
            schoolLifePhotos = schoolLifePhotosState
        )
        pendingSaveIsFullBackup = true
        pendingSaveLabel = "Complete Excel Backup (.xlsx)"
        xlsxSaveLauncher.launch("my_school_${schoolId}_${selectedYear}_full_backup.xlsx")
    }

    val launchModule1ProfilesBackup: () -> Unit = {
        val pool = allYearsStudents.ifEmpty { allStudents }
        val stamp = com.example.data.model.HolidayCalendarEvaluator.todayDhakaIso().replace("-", "")
        pendingSaveBytes = ExcelBackupManager.buildModule1ProfilesXlsxBytes(
            students = pool,
            customFields = customFields
        )
        pendingSaveIsFullBackup = true
        pendingSaveLabel = "Module 1: Profiles Backup (.xlsx)"
        xlsxSaveLauncher.launch("1_Profiles_Backup_${stamp}.xlsx")
    }

    val launchModule2PhotosBackup: () -> Unit = {
        val pool = allYearsStudents.ifEmpty { allStudents }
        val stamp = com.example.data.model.HolidayCalendarEvaluator.todayDhakaIso().replace("-", "")
        pendingSaveBytes = ExcelBackupManager.buildModule2PhotoLinksXlsxBytes(students = pool)
        pendingSaveIsFullBackup = true
        pendingSaveLabel = "Module 2: Photo Links Backup (.xlsx)"
        xlsxSaveLauncher.launch("2_Photos_Backup_${stamp}.xlsx")
    }

    val launchModule3ExamsBackup: () -> Unit = {
        val pool = allYearsStudents.ifEmpty { allStudents }
        val stamp = com.example.data.model.HolidayCalendarEvaluator.todayDhakaIso().replace("-", "")
        pendingSaveBytes = ExcelBackupManager.buildModule3ExamsXlsxBytes(
            students = pool,
            examConfigs = examConfigs
        )
        pendingSaveIsFullBackup = true
        pendingSaveLabel = "Module 3: Term Exams Backup (.xlsx)"
        xlsxSaveLauncher.launch("3_Exams_Backup_${stamp}.xlsx")
    }

    val launchModule4OfficeBackup: () -> Unit = {
        val pool = allYearsStudents.ifEmpty { allStudents }
        val stamp = com.example.data.model.HolidayCalendarEvaluator.todayDhakaIso().replace("-", "")
        pendingSaveBytes = ExcelBackupManager.buildModule4OfficeAttendanceXlsxBytes(
            students = pool,
            attendanceLogs = attendanceLogs,
            pinAccounts = (pinAccountsState as? UiState.Success)?.data.orEmpty(),
            routines = routinesState,
            lessonPlans = lessonPlansState,
            holidays = holidaysState,
            teacherLeaves = teacherLeavesState,
            parentNotices = (parentNoticesState as? UiState.Success)?.data.orEmpty(),
            schoolLifePhotos = schoolLifePhotosState,
            customPortals = customGovtPortals,
            teachers = workspace?.teachers.orEmpty(),
            subjects = subjects,
            customFields = customFields
        )
        pendingSaveIsFullBackup = true
        pendingSaveLabel = "Module 4: Office & Attendance Backup (.xlsx)"
        xlsxSaveLauncher.launch("4_Office_Attendance_Backup_${stamp}.xlsx")
    }

    val launchJsonBackupToDevice: () -> Unit = {
        pendingSaveBytes = ExcelBackupManager.buildFullJsonBackupBytes(
            schoolId = schoolId,
            students = allStudents,
            subjects = subjects,
            customFields = customFields,
            attendanceLogs = attendanceLogs,
            pinAccounts = (pinAccountsState as? UiState.Success)?.data.orEmpty(),
            routines = routinesState,
            lessonPlans = lessonPlansState,
            holidays = holidaysState,
            teacherLeaves = teacherLeavesState,
            parentNotices = (parentNoticesState as? UiState.Success)?.data.orEmpty(),
            schoolLifePhotos = schoolLifePhotosState
        )
        pendingSaveIsFullBackup = true
        pendingSaveLabel = "Full JSON Backup (.json)"
        jsonSaveLauncher.launch("my_school_${schoolId}_${selectedYear}_full_backup.json")
    }

    val launchExcelBackupToCloudShare: () -> Unit = {
        val bytes = ExcelBackupManager.buildWorkbookXlsxBytes(
            students = allStudents,
            subjects = subjects,
            customFields = customFields,
            attendanceLogs = attendanceLogs,
            pinAccounts = (pinAccountsState as? UiState.Success)?.data.orEmpty(),
            routines = routinesState,
            lessonPlans = lessonPlansState,
            examConfigs = examConfigs,
            holidays = holidaysState,
            teacherLeaves = teacherLeavesState,
            parentNotices = (parentNoticesState as? UiState.Success)?.data.orEmpty(),
            schoolLifePhotos = schoolLifePhotosState
        )
        val now = System.currentTimeMillis()
        AppPreferences.saveLastFullBackupAtMs(context, schoolId, now)
        lastFullBackupAtMs = now
        ReportExporter.shareFile(
            context = context,
            fileName = "my_school_${schoolId}_${selectedYear}_full_backup.xlsx",
            mimeType = ExcelBackupManager.MIME_XLSX,
            bytes = bytes,
            chooserTitle = "Save / Upload Backup to Google Drive or Cloud"
        )
    }

    val restoreMimeTypes = arrayOf(
        ExcelBackupManager.MIME_XLSX,
        ExcelBackupManager.MIME_JSON,
        "text/csv",
        "text/comma-separated-values",
        "application/vnd.ms-excel",
        "text/plain",
        "*/*"
    )

    val launchRestorePicker: () -> Unit = {
        restoreDocumentLauncher.launch(restoreMimeTypes)
    }

    val launchMultiRestorePicker: () -> Unit = {
        restoreMultiDocumentLauncher.launch(restoreMimeTypes)
    }

    suspend fun resolveExportBytes(request: ExportRequest, format: ExportTargetFormat): ByteArray =
        when (request) {
            is ExportRequest.SingleStudent -> when (format) {
                ExportTargetFormat.PDF -> {
                    val photoBytes = withContext(Dispatchers.IO) {
                        LocalPhotoStore.ensureStudentPhotoBytesAsync(context, schoolId, request.student)
                    }
                    withContext(Dispatchers.IO) {
                        ReportExporter.buildStudentPdfBytes(
                            student = request.student,
                            teacherProfile = teacherProfileView,
                            subjects = subjects,
                            customFields = customFields,
                            studentPhotoBytes = photoBytes,
                            examConfigs = examConfigs,
                            allStudents = allStudents,
                            strings = strings,
                            attendanceLogs = attendanceLogs,
                            historyRecords = viewModel.historyForStudent(request.student)
                        )
                    }
                }
                ExportTargetFormat.GOOGLE_SHEETS -> ReportExporter.writeCsvBytes(listOf(request.student), subjects, customFields)
                ExportTargetFormat.MICROSOFT_WORD -> ReportExporter.buildStudentDocxBytes(request.student, teacherProfileView, subjects, customFields)
                ExportTargetFormat.WHATSAPP -> ReportExporter.buildStudentWhatsAppText(request.student, teacherProfileView, subjects, customFields).toByteArray()
            }
            is ExportRequest.StudentList -> when (format) {
                ExportTargetFormat.PDF -> ReportExporter.buildRegisterPdfBytes(request.students, teacherProfileView, selectedYear, subjects, customFields)
                ExportTargetFormat.GOOGLE_SHEETS -> ReportExporter.writeCsvBytes(request.students, subjects, customFields)
                ExportTargetFormat.MICROSOFT_WORD -> ReportExporter.buildRegisterDocxBytes(request.students, teacherProfileView, selectedYear, subjects, customFields)
                ExportTargetFormat.WHATSAPP -> ReportExporter.buildRegisterWhatsAppText(request.students, teacherProfileView, selectedYear, subjects).toByteArray()
            }
        }

    fun buildExportFileName(request: ExportRequest, format: ExportTargetFormat): String =
        when (request) {
            is ExportRequest.SingleStudent -> {
                ReportExporter.buildStudentCvFileName(
                    student = request.student,
                    strings = strings,
                    ext = format.extension
                )
            }
            is ExportRequest.StudentList -> {
                "my_school_${schoolId}_${selectedYear}_students.${format.extension}"
            }
        }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val openNewStudent: () -> Unit = {
        val nextClass = selectedClassFilter ?: "Class 1"
        val classCount = allStudents.count { it.classLevel == nextClass }
        val suggestedRoll = (classCount + 1).toString().padStart(2, '0')
        editingStudent = StudentRecord(
            classLevel = nextClass,
            rollNumber = suggestedRoll,
            academicYear = selectedYear.toLong(),
            upazilaDistrict = workspace?.upazilaDistrict ?: ""
        )
    }

    val activeEditor = editingStudent
    val activeProfileRaw = viewingProfileStudent
    val activeProfile = when {
        activeProfileRaw != null -> allStudents.firstOrNull { it.id == activeProfileRaw.id } ?: activeProfileRaw
        !viewingProfileStudentId.isNullOrBlank() -> allStudents.firstOrNull { it.id == viewingProfileStudentId }
        else -> null
    }
    val activeMarksheetRaw = marksheetStudent
    val activeMarksheetStudent = when {
        activeMarksheetRaw != null -> allStudents.firstOrNull { it.id == activeMarksheetRaw.id } ?: activeMarksheetRaw
        !marksheetStudentId.isNullOrBlank() -> allStudents.firstOrNull { it.id == marksheetStudentId }
        else -> null
    }

    val pendingTeacherCount = remember(workspace?.teachers) {
        workspace?.teachers.orEmpty().count {
            it.normalizedApprovalStatus() == TeacherApprovalStatuses.PENDING
        }
    }

    if (isCurrentTeacherPendingApproval) {
        PendingApprovalScreen(
            schoolId = schoolId,
            workspace = workspace,
            member = currentTeacherMember,
            teacherName = teacherName,
            isSyncing = isCheckingSync || isSaving,
            onSyncNow = {
                viewModel.syncPendingWritesAndCheckUpdates {}
            },
            onEditProfile = { showEditMyProfileDialog = true },
            onSwitchSchool = onSwitchSchool
        )
    } else if (showRoutineScreen) {
        RoutineScreen(
            workspace = workspace,
            teacherName = currentTeacherMember?.effectiveDisplayName()?.ifBlank { teacherName } ?: teacherName,
            isAdmin = isAdmin,
            savedRoutines = routinesState,
            isSaving = isSaving,
            onSaveRoutine = viewModel::saveRoutineDoc,
            onResetClassRoutine = viewModel::resetClassRoutineToDefault,
            onCreateLessonPlanFromPeriod = { prefillPlan ->
                pendingLessonPlanDraft = prefillPlan
                showRoutineScreen = false
                showLessonPlanScreen = true
            },
            onBack = { showRoutineScreen = false },
            subjects = subjects,
            examConfigs = examConfigs,
            pinAccounts = (pinAccountsState as? UiState.Success)?.data.orEmpty()
        )
    } else if (showLessonPlanScreen) {
        LessonPlanScreen(
            workspace = workspace,
            teacherName = currentTeacherMember?.effectiveDisplayName()?.ifBlank { teacherName } ?: teacherName,
            allStudents = allStudents,
            subjects = subjects,
            examConfigs = examConfigs,
            savedPlans = lessonPlansState,
            prefilledDraft = pendingLessonPlanDraft,
            isAdmin = isAdmin,
            isSaving = isSaving,
            onSavePlan = viewModel::saveLessonPlan,
            onDeletePlan = viewModel::deleteLessonPlan,
            onBack = {
                showLessonPlanScreen = false
                pendingLessonPlanDraft = null
            }
        )
    } else if (showPromotionManager) {
        PromotionRollManagerScreen(
            allStudents = allStudents,
            examConfigs = examConfigs,
            selectedYear = selectedYear,
            initialSelectedClass = selectedClassFilter,
            isAdmin = isAdmin,
            canEditPromotion = moduleControls.classPromotionBulkToolsEnabled,
            isSaving = isSaving,
            onSaveBatch = { updates, summaryTxt, detailsTxt, onSuccess ->
                viewModel.saveBatchUpdates(updates, summaryTxt, detailsTxt, onSuccess)
            },
            onRunPromotion = { targetYear ->
                viewModel.promoteEligibleStudentsToNextYear(targetYear)
            },
            onBack = { showPromotionManager = false }
        )
    } else if (showGovtPortalHelper) {
        GovtPortalScreen(
            schoolId = schoolId,
            allStudents = allStudents,
            customFields = customFields,
            workspace = workspace,
            selectedYear = selectedYear,
            isSaving = isSaving,
            onSyncPresetFields = { missing ->
                viewModel.ensureCustomFieldsPresent(missing)
            },
            onSaveStudent = { updated, onDone ->
                viewModel.saveStudent(updated, onDone)
            },
            onExportPortalCsv = { portal, scoped ->
                pendingSaveBytes = GovtPortalHelper.buildPortalCsvBytes(
                    students = scoped,
                    portal = portal,
                    year = selectedYear,
                    workspace = workspace,
                    existingCustomFields = customFields,
                    examConfigs = examConfigs,
                    attendanceLogs = attendanceLogs
                )
                pendingSaveLabel = "${portal.labelEn} CSV"
                csvSaveLauncher.launch("govt_${portal.key}_${selectedYear}.csv")
            },
            onExportPortalXlsx = { portal, scoped ->
                pendingSaveBytes = GovtPortalHelper.buildPortalXlsxBytes(
                    students = scoped,
                    portal = portal,
                    year = selectedYear,
                    workspace = workspace,
                    existingCustomFields = customFields,
                    examConfigs = examConfigs,
                    attendanceLogs = attendanceLogs
                )
                pendingSaveLabel = "${portal.labelEn} Excel (.xlsx)"
                xlsxSaveLauncher.launch("govt_${portal.key}_${selectedYear}.xlsx")
            },
            onBack = {
                showGovtPortalHelper = false
                requestedQrPortalUrl = null
            },
            attendanceLogs = attendanceLogs,
            examConfigs = examConfigs,
            isAdmin = isAdmin,
            canEditPortals = canEditGovtPortals,
            customDropdownOptions = customDropdownOptions,
            customGovtPortals = customGovtPortals,
            onUpsertCustomPortal = viewModel::upsertCustomGovtPortal,
            onDeleteCustomPortal = viewModel::deleteCustomGovtPortal,
            onUpdateStipendThreshold = viewModel::updateStipendAttendanceThreshold,
            onBatchSaveStudents = { updates, summary, onDone ->
                viewModel.saveBatchUpdates(updates, customSummary = summary, onSuccess = onDone)
            },
            initialBrowserUrl = requestedQrPortalUrl,
            initialBrowserStudentId = requestedQrStudentId,
            initialBrowserNonce = requestedQrNonce
        )
    } else if (showFieldManager) {
        FieldSchemaManagerScreen(
            subjects = subjects,
            customFields = customFields,
            allStudents = allStudents,
            initialSelectedClass = selectedClassFilter ?: "Class 5",
            onSaveSubject = { viewModel.saveSubject(it) },
            onDeleteSubject = viewModel::deleteSubject,
            onAddSubjectField = { sub, label, type, max ->
                viewModel.addFieldToSubject(sub, label, type, max)
            },
            onUpdateSubjectField = { sub, updatedField ->
                viewModel.updateFieldInSubject(sub, updatedField)
            },
            onDeleteSubjectField = viewModel::removeFieldFromSubject,
            onSaveCustomField = { viewModel.saveCustomField(it) },
            onDeleteCustomField = viewModel::deleteCustomField,
            onAssessWholeClass = { targetClass, subjectId ->
                showFieldManager = false
                batchTargetClass = targetClass
                batchTargetSubjectId = subjectId
                openRegisterInBatch = true
                activeTab = MainTab.REGISTER
            },
            onBack = { showFieldManager = false }
        )
    } else if (activeEditor != null) {
        StudentEditorScreen(
            schoolId = schoolId,
            initialStudent = activeEditor,
            allStudents = allStudents,
            subjects = subjects,
            customFields = customFields,
            isSaving = isSaving,
            onSelectOtherStudent = { next ->
                editingStudent = next
                if (viewingProfileStudent != null) viewingProfileStudent = next
            },
            onExportStudent = { draftStudent ->
                activeExportRequest = ExportRequest.SingleStudent(draftStudent)
            },
            onSave = { updated, pendingPhotoBytes ->
                viewModel.saveStudentWithPhoto(
                    student = updated,
                    pendingPhotoBytes = pendingPhotoBytes,
                    onPhotoCreatedForNewStudent = { createdStudent, photoBytes ->
                        launchWithDriveAuth(forceSwitchAccount = false) { token, email ->
                            val res = viewModel.syncStudentPhotoToDriveWithToken(
                                context = context,
                                student = createdStudent,
                                jpegBytes = photoBytes,
                                accessToken = token,
                                accountEmail = email
                            )
                            res.onSuccess {
                                Toast.makeText(
                                    context,
                                    "Photo saved to Google Drive ($email)!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    err.message ?: "Could not upload photo to Google Drive.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                ) {
                    if (viewingProfileStudent != null && canEditProfiles) {
                        viewingProfileStudent = updated
                    }
                    editingStudent = null
                }
            },
            onDelete = { toDelete ->
                viewModel.deleteStudent(toDelete) {
                    if (isAdmin) {
                        viewingProfileStudent = null
                    }
                    editingStudent = null
                }
            },
            hasAdminPasswordSet = viewModel.hasAdminPasswordSet(context),
            onVerifyAdminPassword = { pw -> viewModel.verifyAdminPassword(context, pw) },
            onSaveSubject = { viewModel.saveSubject(it) },
            onDeleteSubject = viewModel::deleteSubject,
            onAddSubjectField = { sub, label, type, max ->
                viewModel.addFieldToSubject(sub, label, type, max)
            },
            onUpdateSubjectField = { sub, updatedField ->
                viewModel.updateFieldInSubject(sub, updatedField)
            },
            onDeleteSubjectField = viewModel::removeFieldFromSubject,
            onSaveCustomField = { viewModel.saveCustomField(it) },
            onDeleteCustomField = viewModel::deleteCustomField,
            onUploadPhotoToDrive = { targetStudent, jpegBytes ->
                launchWithDriveAuth(forceSwitchAccount = false) { token, email ->
                    val res = viewModel.syncStudentPhotoToDriveWithToken(
                        context = context,
                        student = targetStudent,
                        jpegBytes = jpegBytes,
                        accessToken = token,
                        accountEmail = email
                    )
                    res.onSuccess {
                        Toast.makeText(
                            context,
                            "Photo synced to Google Drive ($email)!",
                            Toast.LENGTH_SHORT
                        ).show()
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            err.message ?: "Could not upload photo to Google Drive.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            },
            onDeleteStudentPhoto = { targetStudent, onDone ->
                viewModel.deleteStudentPhotoEverywhere(context, targetStudent, onDone)
            },
            customDropdownOptions = customDropdownOptions,
            isAdmin = isAdmin,
            canEditProfile = canEditProfiles,
            offlineScannerEnabled = canUseOfflineScanner,
            onAddCustomDropdownOption = viewModel::addCustomDropdownOption,
            onOpenQrInPortalBrowser = { qrUrl, updatedDraft ->
                editingStudent = updatedDraft
                requestedQrPortalUrl = qrUrl
                requestedQrStudentId = updatedDraft.id
                requestedQrNonce += 1
                showGovtPortalHelper = true
            },
            onBack = { editingStudent = null }
        )
    } else if (activeMarksheetStudent != null) {
        StudentMarksheetScreen(
            schoolId = schoolId,
            student = activeMarksheetStudent,
            allStudents = allStudents,
            examConfigs = examConfigs,
            schoolSubjects = subjects,
            teacherProfile = teacherProfileView,
            isAdmin = isAdmin,
            canEditMarks = canEditExamMarks,
            isSaving = isSaving,
            initialEditMode = marksheetInitialEditMode,
            isMarksArchiveLocked = isMarksArchiveLocked,
            archiveLockMessage = archiveLockMessage,
            onSelectOtherStudent = { next ->
                marksheetStudent = next
                marksheetStudentId = next.id
                if (viewingProfileStudent != null || viewingProfileStudentId != null) {
                    viewingProfileStudent = next
                    viewingProfileStudentId = next.id
                }
            },
            onSaveStudentMarks = { updated, onDone ->
                viewModel.saveStudentMarksFastTrack(updated) {
                    if (canEditExamMarks) {
                        marksheetStudent = updated
                        marksheetStudentId = updated.id
                        if (viewingProfileStudent != null || viewingProfileStudentId != null) {
                            viewingProfileStudent = updated
                            viewingProfileStudentId = updated.id
                        }
                    }
                    onDone()
                }
            },
            onSaveExamConfigs = { configs, onDone ->
                viewModel.saveExamConfigs(configs, onDone)
            },
            onRegainUnlinkedMarksToSubject = viewModel::regainUnlinkedMarksToSubject,
            onBack = {
                marksheetStudent = null
                marksheetStudentId = null
            }
        )
    } else if (activeProfile != null) {
        StudentProfileScreen(
            schoolId = schoolId,
            student = activeProfile,
            allStudents = allStudents,
            subjects = subjects,
            customFields = customFields,
            attendanceLogs = attendanceLogs,
            examConfigs = examConfigs,
            teacherProfile = teacherProfileView,
            isAdmin = isAdmin,
            canEditProfile = canEditProfiles,
            isSaving = isSaving,
            isSyncingPhoto = isSyncingDrivePhoto,
            lifelongHistory = remember(activeProfile, allYearsStudents) {
                viewModel.historyForStudent(activeProfile)
            },
            isMarksArchiveLocked = isMarksArchiveLocked,
            archiveLockMessage = archiveLockMessage,
            dailyDiaries = dailyDiariesState,
            canEditOrDeleteDiary = viewModel::canEditOrDeleteDiary,
            onSaveDailyDiary = { draft, onDone -> viewModel.saveDailyDiary(draft, onDone) },
            onDeleteDailyDiary = { draft -> viewModel.deleteDailyDiary(draft) },
            onSelectOtherStudent = { next ->
                viewingProfileStudent = next
                viewingProfileStudentId = next.id
            },
            onEditStudent = { editingStudent = activeProfile },
            onUpdateStudentRecord = { updated, onDone ->
                viewModel.saveStudentMarksFastTrack(updated) {
                    if (canEditProfiles) {
                        viewingProfileStudent = updated
                        viewingProfileStudentId = updated.id
                    }
                    onDone()
                }
            },
            onUploadPhotoToDrive = { targetStudent, jpegBytes ->
                launchWithDriveAuth(forceSwitchAccount = false) { token, email ->
                    isSyncingDrivePhoto = true
                    try {
                        val res = viewModel.syncStudentPhotoToDriveWithToken(
                            context = context,
                            student = targetStudent,
                            jpegBytes = jpegBytes,
                            accessToken = token,
                            accountEmail = email
                        )
                        res.onSuccess {
                            Toast.makeText(
                                context,
                                "Photo synced to Google Drive ($email)!",
                                Toast.LENGTH_SHORT
                            ).show()
                        }.onFailure { err ->
                            Toast.makeText(
                                context,
                                err.message ?: "Could not upload photo to Google Drive.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    } finally {
                        isSyncingDrivePhoto = false
                    }
                }
            },
            onDeleteStudentPhoto = { targetStudent, onDone ->
                viewModel.deleteStudentPhotoEverywhere(context, targetStudent, onDone)
            },
            onSaveExamConfigs = { configs, onDone ->
                viewModel.saveExamConfigs(configs, onDone)
            },
            onRegainUnlinkedMarksToSubject = viewModel::regainUnlinkedMarksToSubject,
            onOpenMarksheet = { editMode ->
                marksheetInitialEditMode = editMode
                marksheetStudent = activeProfile
                marksheetStudentId = activeProfile.id
            },
            onExportStudent = {
                activeExportRequest = ExportRequest.SingleStudent(activeProfile)
            },
            onBack = {
                viewingProfileStudent = null
                viewingProfileStudentId = null
            }
        )
    } else {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val isAutoDesktopCommandCenter = maxWidth >= 1024.dp
            val showCommandCenter = (manualCommandCenterOverride ?: isAutoDesktopCommandCenter) && !isCurrentTeacherPendingApproval
            if (showCommandCenter) {
                com.example.ui.commandcenter.CommandCenterScreen(
                    schoolId = schoolId,
                    schoolName = workspace?.schoolName?.ifBlank { strings.appName } ?: strings.appName,
                    selectedYear = selectedYear,
                    students = allStudents,
                    subjects = subjects,
                    examConfigs = examConfigs,
                    attendanceLogs = attendanceLogs,
                    teachers = workspace?.teachers.orEmpty(),
                    isBangla = currentLanguage == AppLanguage.BN,
                    isAutoDesktop = isAutoDesktopCommandCenter,
                    onOpenStudentProfile = { stu ->
                        viewingProfileStudent = stu
                        viewingProfileStudentId = stu.id
                    },
                    onExitCommandCenter = {
                        manualCommandCenterOverride = false
                    }
                )
            } else {
            BackHandler(enabled = activeTab != MainTab.DASHBOARD) {
                activeTab = MainTab.DASHBOARD
            }
            val isBatchFocusActive = (activeTab == MainTab.REGISTER && isRegisterBatchModeActive) ||
                activeTab == MainTab.ATTENDANCE
            LaunchedEffect(isBatchFocusActive, batchNavRevealNonce) {
                if (!isBatchFocusActive) {
                    isBatchNavVisible = true
                } else {
                    delay(1500L)
                    isBatchNavVisible = false
                }
            }
            val useRail = maxWidth >= 600.dp
            val containerMaxHeight = maxHeight
            val isImeVisible = WindowInsets.isImeVisible
            val visibleTabs = remember(isAdmin) {
                MainTab.entries.filter { isAdmin || it != MainTab.ADMIN_PANEL }
            }

            Scaffold(
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = when (activeTab) {
                                        MainTab.DASHBOARD -> workspace?.schoolName?.ifBlank { strings.appName } ?: strings.appName
                                        MainTab.REGISTER -> strings.titleRegister
                                        MainTab.ATTENDANCE -> strings.titleAttendance
                                        MainTab.CHARTS -> strings.titleCharts
                                        MainTab.SCHOOL -> strings.titleSchool
                                        MainTab.ADMIN_PANEL -> strings.titleAdminPanel
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val displayCodeTop = workspace?.canonicalSchoolId()?.ifBlank { schoolId } ?: schoolId
                                val emisTop = (workspace?.effectiveEmisCode()
                                    ?: if (SchoolDefaults.isMasterSchool(schoolId)) SchoolDefaults.EMIS_CODE else "").ifBlank { "—" }
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(enabled = isAdmin) { showSetSchoolIdDialog = true }
                                        .testTag("topbar_school_id_emis_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "ID: $displayCodeTop • EMIS: $emisTop • $selectedYear (${allStudents.size})",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isAdmin) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Set School ID & EMIS",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        actions = {
                            NotificationBellButton(
                                unreadCount = unreadNotificationsCount,
                                onClick = { showNotificationSheet = true },
                                testTag = "topbar_notifications_bell",
                                contentDescription = if (currentLanguage == AppLanguage.BN) "বিজ্ঞপ্তি" else "Notifications"
                            )
                            TextButton(
                                onClick = {
                                    onSelectLanguage(if (currentLanguage == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN)
                                },
                                modifier = Modifier.testTag("topbar_language_toggle")
                            ) {
                                Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (currentLanguage == AppLanguage.EN) " বাংলা" else " EN",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Box {
                                val pendingApprovalsForMenu = if (isAdmin) pendingApprovalsCount else 0
                                LaunchedEffect(pendingApprovalsForMenu) {
                                    if (pendingApprovalsForMenu == 0) {
                                        acknowledgedMenuApprovalsCount = 0
                                    }
                                }
                                val unackedNoticeMenuCount = activeUnreadNoticeIds.count { it !in acknowledgedMenuNoticeIds }
                                val unackedApprovalMenuCount = if (pendingApprovalsForMenu > acknowledgedMenuApprovalsCount) {
                                    pendingApprovalsForMenu
                                } else 0
                                val menuBadgeCount = unackedNoticeMenuCount + unackedApprovalMenuCount

                                IconButton(
                                    onClick = {
                                        acknowledgedMenuNoticeIds = acknowledgedMenuNoticeIds + activeUnreadNoticeIds
                                        acknowledgedMenuApprovalsCount = pendingApprovalsForMenu
                                        showTopMenu = true
                                    },
                                    modifier = Modifier.testTag("topbar_more_menu_button")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (menuBadgeCount > 0) {
                                                Badge {
                                                    Text("$menuBadgeCount")
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "Open Menu"
                                        )
                                    }
                                }
                                val topMenuScrollState = rememberScrollState()
                                val density = LocalDensity.current
                                val safeTopInset = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
                                val safeBottomInset = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
                                val maxTopMenuHeight = (containerMaxHeight - safeTopInset - safeBottomInset - 96.dp).coerceAtLeast(180.dp)
                                LaunchedEffect(showTopMenu) {
                                    if (showTopMenu) {
                                        topMenuScrollState.scrollTo(0)
                                    }
                                }
                                DropdownMenu(
                                    expanded = showTopMenu,
                                    onDismissRequest = { showTopMenu = false },
                                    scrollState = topMenuScrollState,
                                    properties = PopupProperties(focusable = true, clippingEnabled = true),
                                    modifier = Modifier
                                        .heightIn(max = maxTopMenuHeight)
                                        .testTag("topbar_more_menu_dropdown")
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                            .testTag("menu_version_build_stamp")
                                    ) {
                                        Text(
                                            text = "v${BuildConfig.VERSION_NAME} • Build ${BuildConfig.BUILD_TIMESTAMP}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(strings.menuChatMessages) },
                                        leadingIcon = { Icon(Icons.Rounded.Forum, contentDescription = null) },
                                        onClick = {
                                            showTopMenu = false
                                            activeSchoolSubTab = SchoolSubTab.CONNECT
                                            activeTab = MainTab.SCHOOL
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.menuRoutine) },
                                        leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null) },
                                        onClick = {
                                            showTopMenu = false
                                            showRoutineScreen = true
                                        },
                                        modifier = Modifier.testTag("menu_routine_item")
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.menuLessonPlan) },
                                        leadingIcon = { Icon(Icons.Rounded.MenuBook, contentDescription = null) },
                                        onClick = {
                                            showTopMenu = false
                                            pendingLessonPlanDraft = null
                                            showLessonPlanScreen = true
                                        },
                                        modifier = Modifier.testTag("menu_lesson_plan_item")
                                    )
                                    if (isAdmin) {
                                        DropdownMenuItem(
                                            text = { Text(strings.titleAdminPanel) },
                                            leadingIcon = { Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null) },
                                            onClick = {
                                                showTopMenu = false
                                                activeTab = MainTab.ADMIN_PANEL
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("${strings.menuApprovals} ($pendingApprovalsCount)") },
                                            leadingIcon = { Icon(Icons.Rounded.Approval, contentDescription = null) },
                                            onClick = {
                                                showTopMenu = false
                                                activeSchoolSubTab = SchoolSubTab.APPROVALS
                                                activeTab = MainTab.SCHOOL
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (hasRemoteUpdate) "${strings.updateAppButton} (${strings.updateAvailableBadge})"
                                                else strings.updateAppButton
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
                                        onClick = {
                                            showTopMenu = false
                                            showAppUpdateDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.menuShareApp) },
                                        leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                        onClick = {
                                            showTopMenu = false
                                            showShareAppDialog = true
                                        }
                                    )
                                    if (isAdmin) {
                                        DropdownMenuItem(
                                            text = { Text("Set School ID & EMIS") },
                                            leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) },
                                            onClick = {
                                                showTopMenu = false
                                                showSetSchoolIdDialog = true
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (currentLanguage == AppLanguage.BN) "কালার থিম পরিবর্তন"
                                                else "Color Palette Theme"
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
                                        onClick = {
                                            showTopMenu = false
                                            showPalettePickerDialog = true
                                        },
                                        modifier = Modifier.testTag("menu_theme_palette_item")
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (currentLanguage == AppLanguage.BN) {
                                                    if (isLiteMode) "লাইট মোড: চালু" else "লাইট মোড: বন্ধ"
                                                } else {
                                                    if (isLiteMode) "Lite Mode: ON" else "Lite Mode: OFF"
                                                }
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.Bolt, contentDescription = null) },
                                        onClick = {
                                            showTopMenu = false
                                            onToggleLiteMode()
                                        },
                                        modifier = Modifier.testTag("menu_lite_mode_toggle")
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(strings.menuAttendanceSheet) },
                                        leadingIcon = { Icon(Icons.Rounded.EventAvailable, contentDescription = null) },
                                        onClick = {
                                            showTopMenu = false
                                            activeTab = MainTab.ATTENDANCE
                                        }
                                    )
                                    if (isAdmin) {
                                        DropdownMenuItem(
                                            text = { Text(strings.menuSubjectsFields) },
                                            leadingIcon = { Icon(Icons.Rounded.MenuBook, contentDescription = null) },
                                            onClick = {
                                                showTopMenu = false
                                                showFieldManager = true
                                            }
                                        )
                                        if (canUsePromotionTools) {
                                            DropdownMenuItem(
                                                text = { Text(strings.menuPromotionRolls) },
                                                leadingIcon = { Icon(Icons.Rounded.SwapVert, contentDescription = null) },
                                                onClick = {
                                                    showTopMenu = false
                                                    showPromotionManager = true
                                                }
                                            )
                                        }
                                    }
                                    if (isAdmin || canEditProfiles) {
                                        DropdownMenuItem(
                                            text = { Text(strings.menuGovtPortal) },
                                            leadingIcon = { Icon(Icons.Rounded.Public, contentDescription = null) },
                                            onClick = {
                                                showTopMenu = false
                                                showGovtPortalHelper = true
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (currentLanguage == AppLanguage.BN) "🖥️ কমান্ড সেন্টার"
                                                else "🖥️ Command Center"
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.DesktopWindows, contentDescription = null) },
                                        modifier = Modifier.testTag("menu_command_center_item"),
                                        onClick = {
                                            showTopMenu = false
                                            manualCommandCenterOverride = true
                                        }
                                    )
                                    if (isAdmin) {
                                        DropdownMenuItem(
                                            text = { Text(strings.menuBackupExcel) },
                                            leadingIcon = { Icon(Icons.Rounded.Backup, contentDescription = null) },
                                            enabled = allStudents.isNotEmpty(),
                                            onClick = {
                                                showTopMenu = false
                                                launchExcelBackupToDeviceOrDrive()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.menuBackupJson) },
                                            leadingIcon = { Icon(Icons.Rounded.DataObject, contentDescription = null) },
                                            enabled = allStudents.isNotEmpty(),
                                            onClick = {
                                                showTopMenu = false
                                                launchJsonBackupToDevice()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.menuRestoreExcel) },
                                            leadingIcon = { Icon(Icons.Rounded.Restore, contentDescription = null) },
                                            onClick = {
                                                showTopMenu = false
                                                launchRestorePicker()
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(strings.menuExportRegister) },
                                        enabled = allStudents.isNotEmpty(),
                                        onClick = {
                                            showTopMenu = false
                                            activeExportRequest = ExportRequest.StudentList(
                                                students = allStudents,
                                                label = "$selectedYear Full School Register (${allStudents.size} Students)"
                                            )
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.menuLogoutSwitch) },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null) },
                                        onClick = {
                                            showTopMenu = false
                                            onSwitchSchool()
                                        }
                                    )
                                    Spacer(Modifier.height(8.dp))
                                }
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                },
                bottomBar = {
                    if (!useRail && !isImeVisible) {
                        val showFullNavBar = !isBatchFocusActive || isBatchNavVisible
                        AnimatedVisibility(
                            visible = showFullNavBar,
                            enter = slideInVertically { it } + fadeIn(),
                            exit = slideOutVertically { it } + fadeOut()
                        ) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                visibleTabs.forEach { tab ->
                                    val selected = activeTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            openRegisterInBatch = false
                                            isRegisterBatchModeActive = false
                                            batchTargetClass = null
                                            batchTargetSubjectId = null
                                            batchInitialModeEnum = null
                                            activeTab = tab
                                        },
                                        icon = {
                                            val tabText = tab.localizedLabel(strings)
                                            val showBadge = tab == MainTab.ADMIN_PANEL && isAdmin &&
                                                pendingApprovalsCount > 0
                                            if (showBadge) {
                                                BadgedBox(badge = { Badge { Text("$pendingApprovalsCount") } }) {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tabText
                                                    )
                                                }
                                            } else {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tabText
                                                )
                                            }
                                        },
                                        label = { Text(tab.localizedLabel(strings), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                        if (!showFullNavBar) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f),
                                tonalElevation = 2.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .minimumInteractiveComponentSize()
                                    .pointerInput(Unit) {
                                        detectVerticalDragGestures { _, dragAmount ->
                                            if (dragAmount < -12f) {
                                                isBatchNavVisible = true
                                                batchNavRevealNonce++
                                            }
                                        }
                                    }
                                    .clickable {
                                        isBatchNavVisible = true
                                        batchNavRevealNonce++
                                    }
                                    .testTag("batch_nav_reveal_handle")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = "Show menu bar",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (currentLanguage == AppLanguage.BN) {
                                            "মেনু বার দেখুন (উপরে সোয়াইপ বা ট্যাপ)"
                                        } else {
                                            "Show Menu Bar (Swipe up or tap)"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (canEditProfiles && !isImeVisible && (activeTab == MainTab.REGISTER || activeTab == MainTab.DASHBOARD)) {
                        ExtendedFloatingActionButton(
                            onClick = openNewStudent,
                            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            text = { Text(strings.newStudentButton) },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_new_student")
                        )
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                ) {
                    if (isClientOutdated) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mandatory_version_guard_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (currentLanguage == AppLanguage.BN) {
                                        "আপডেট আবশ্যক: এই সংস্করণে পরিবর্তন লক করা হয়েছে। অনুগ্রহ করে নতুন সংস্করণ আপডেট করুন।"
                                    } else {
                                        "Update Required: Edits are locked on this older version. Please update the app."
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                if (hasValidUpdateUrl) {
                                    TextButton(onClick = { showAppUpdateDialog = true }) {
                                        Text(strings.updateNowAction, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    if (!isOnline || hasPendingSync) {
                        Surface(
                            color = if (!isOnline) {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("offline_sync_status_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (!isOnline) Icons.Rounded.CloudOff else Icons.Rounded.CloudSync,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (!isOnline) strings.offlineBannerText else strings.pendingSyncBannerText,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isOnline && hasPendingSync) {
                                    TextButton(
                                        onClick = {
                                            viewModel.syncPendingWritesAndCheckUpdates {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(strings.syncedStatusText)
                                                }
                                            }
                                        },
                                        modifier = Modifier.testTag("banner_sync_now_button")
                                    ) {
                                        Text(strings.syncNowButton, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = activeClassTimerTrigger != null) {
                        val timerAlert = activeClassTimerTrigger
                        if (timerAlert != null) {
                            val isBnTimer = currentLanguage == AppLanguage.BN
                            val isEnd = timerAlert.phase == ClassTimerPhase.PERIOD_END
                            Surface(
                                color = if (isEnd) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("class_timer_alert_banner")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isEnd) Icons.Rounded.Vibration else Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = if (isEnd) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isEnd) {
                                                if (isBnTimer) {
                                                    "${timerAlert.classLevel} (${timerAlert.subjectName}) পিরিয়ড শেষ হয়েছে (${timerAlert.endTime})"
                                                } else {
                                                    "${timerAlert.classLevel} (${timerAlert.subjectName}) period ended at ${timerAlert.endTime}"
                                                }
                                            } else {
                                                if (isBnTimer) {
                                                    "${timerAlert.classLevel} (${timerAlert.subjectName}) শেষ হতে ${timerAlert.minutesRemaining} মিনিট বাকি"
                                                } else {
                                                    "${timerAlert.classLevel} (${timerAlert.subjectName}) ends in ${timerAlert.minutesRemaining} min"
                                                }
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isEnd) {
                                                if (isBnTimer) "নীরব ভাইব্রেশন সতর্কতা (কোনো শব্দ নেই)" else "Silent end vibration alert"
                                            } else {
                                                "${timerAlert.startTime} – ${timerAlert.endTime}"
                                            },
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    IconButton(
                                        onClick = { activeClassTimerTrigger = null },
                                        modifier = Modifier.testTag("dismiss_class_timer_banner")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Dismiss class timer alert",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (hasWorkspaceAppVersionNotice) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    AppPreferences.saveAcknowledgedRemoteAppVersion(context, schoolId, remoteAppVersionTag)
                                    ackRemoteVersionTag = remoteAppVersionTag
                                    viewModel.syncPendingWritesAndCheckUpdates { ws ->
                                        val syncedMsg = if (currentLanguage == AppLanguage.BN) {
                                            "নতুন ডেটা ও কনফিগারেশন রিফ্রেশ হয়েছে ($remoteAppVersionTag)"
                                        } else {
                                            "School data refreshed ($remoteAppVersionTag)"
                                        }
                                        scope.launch { snackbarHostState.showSnackbar(syncedMsg) }
                                        if (hasRemoteUpdate) {
                                            showAppUpdateDialog = true
                                        }
                                    }
                                }
                                .testTag("workspace_version_refresh_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (currentLanguage == AppLanguage.BN) {
                                        "নতুন আপডেট এসেছে ($remoteAppVersionTag) — রিফ্রেশ করুন"
                                    } else {
                                        "New Update Available ($remoteAppVersionTag) — Tap to Refresh"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (hasRemoteUpdate && dismissedUpdateBannerCode != remoteVersionCode) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("remote_app_update_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    val verLabel = workspace?.latestAppVersionName?.trim().orEmpty()
                                        .ifBlank { remoteVersionCode.toString() }
                                    Text(
                                        text = "${strings.updateAvailableBadge}: v$verLabel",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val notesPreview = workspace?.appUpdateNotes?.trim().orEmpty()
                                    if (notesPreview.isNotBlank()) {
                                        Text(
                                            text = notesPreview,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = { showAppUpdateDialog = true },
                                    modifier = Modifier.testTag("banner_update_now_button")
                                ) {
                                    Text(
                                        text = strings.updateNowAction,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                IconButton(
                                    onClick = { dismissedUpdateBannerCode = remoteVersionCode },
                                    modifier = Modifier.testTag("banner_dismiss_update_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss update notice",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (archiveLockMessage.isNotBlank()) {
                        Surface(
                            color = when (yearArchiveEvaluation.status) {
                                YearEditLockStatus.ARCHIVED_LOCKED -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
                                YearEditLockStatus.ADMIN_EMERGENCY_UNLOCKED -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
                                else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("year_archive_policy_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (yearArchiveEvaluation.isArchivedLocked) Icons.Rounded.Lock else Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = archiveLockMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isAdmin && (yearArchiveEvaluation.isArchivedLocked || yearArchiveEvaluation.isEmergencyUnlocked)) {
                                    TextButton(
                                        onClick = {
                                            if (yearArchiveEvaluation.isArchivedLocked) {
                                                showArchiveUnlockDialog = true
                                            } else {
                                                viewModel.toggleArchiveYearAdminLock(selectedYear, unlock = false)
                                            }
                                        },
                                        modifier = Modifier.testTag("banner_archive_unlock_relock_button")
                                    ) {
                                        Text(
                                            text = if (yearArchiveEvaluation.isArchivedLocked) {
                                                if (currentLanguage == AppLanguage.BN) "আনলক (অ্যাডমিন)" else "Unlock (Admin)"
                                            } else {
                                                if (currentLanguage == AppLanguage.BN) "পুনরায় লক" else "Re-lock"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = latestNotificationBanner != null) {
                        val bannerItem = latestNotificationBanner
                        if (bannerItem != null) {
                            val isBnBanner = currentLanguage == AppLanguage.BN
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (bannerItem.id.isNotBlank()) {
                                            viewModel.markNotificationsRead(listOf(bannerItem.id))
                                        }
                                        viewModel.dismissIncomingNotificationBanner()
                                        showNotificationSheet = true
                                    }
                                    .testTag("live_notification_banner")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsActive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bannerItem.title(isBnBanner),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = bannerItem.body(isBnBanner),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.dismissIncomingNotificationBanner() },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Dismiss notification banner",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            windowInsets = WindowInsets(0, 0, 0, 0)
                        ) {
                            Spacer(Modifier.size(8.dp))
                            visibleTabs.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        openRegisterInBatch = false
                                        batchTargetClass = null
                                        batchTargetSubjectId = null
                                        batchInitialModeEnum = null
                                        activeTab = tab
                                    },
                                    icon = {
                                        val tabText = tab.localizedLabel(strings)
                                        val showBadge = tab == MainTab.ADMIN_PANEL && isAdmin &&
                                            pendingApprovalsCount > 0
                                        if (showBadge) {
                                            BadgedBox(badge = { Badge { Text("$pendingApprovalsCount") } }) {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tabText
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tabText
                                            )
                                        }
                                    },
                                    label = { Text(tab.localizedLabel(strings)) },
                                    modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }

                    when (activeTab) {
                        MainTab.DASHBOARD -> {
                            val summary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
                            DashboardScreen(
                                schoolId = schoolId,
                                teacherName = teacherName,
                                isAdmin = isAdmin,
                                canAddStudent = canEditProfiles,
                                canOpenExamMarks = true,
                                canOpenGovtPortal = isAdmin || canEditProfiles,
                                canOpenPromotion = canUsePromotionTools,
                                summary = summary,
                            schoolWorkspace = workspace,
                            selectedYear = selectedYear,
                            onYearSelected = { year ->
                                viewModel.setSelectedYear(year)
                                AppPreferences.saveSelectedYear(context, year)
                            },
                            onOpenClassRegister = { cls ->
                                viewModel.setClassFilter(cls)
                                openRegisterInBatch = false
                                batchTargetClass = null
                                batchTargetSubjectId = null
                                batchInitialModeEnum = null
                                activeTab = MainTab.REGISTER
                            },
                            onAddStudent = openNewStudent,
                            onOpenAttendanceSheet = { activeTab = MainTab.ATTENDANCE },
                            onOpenApprovals = {
                                activeSchoolSubTab = SchoolSubTab.APPROVALS
                                activeTab = MainTab.SCHOOL
                            },
                            onOpenBatchEntry = {
                                openRegisterInBatch = true
                                batchTargetClass = null
                                batchTargetSubjectId = null
                                batchInitialModeEnum = null
                                activeTab = MainTab.REGISTER
                            },
                            onOpenExamMarksSheet = {
                                openRegisterInBatch = true
                                batchTargetClass = selectedClassFilter
                                batchTargetSubjectId = null
                                batchInitialModeEnum = BatchMode.EXAM_MARKS
                                activeTab = MainTab.REGISTER
                            },
                            onOpenClassResults = {
                                openRegisterInBatch = true
                                batchTargetClass = selectedClassFilter
                                batchTargetSubjectId = null
                                batchInitialModeEnum = BatchMode.CLASS_RESULTS
                                activeTab = MainTab.REGISTER
                            },
                            onOpenFieldManager = { showFieldManager = true },
                            onExportReport = {
                                activeExportRequest = ExportRequest.StudentList(
                                    students = allStudents,
                                    label = "$selectedYear Full School Register (${allStudents.size} Students)"
                                )
                            },
                            onOpenBackupRestore = {
                                if (isAdmin) {
                                    activeTab = MainTab.ADMIN_PANEL
                                }
                            },
                            onShareApp = { showShareAppDialog = true },
                            onOpenPromotionManager = { showPromotionManager = true },
                            onOpenGovtPortal = { showGovtPortalHelper = true },
                            onOpenCommandCenter = { manualCommandCenterOverride = true },
                            onOpenSchoolSettings = {
                                activeSchoolSubTab = SchoolSubTab.SETTINGS
                                activeTab = MainTab.SCHOOL
                            },
                            onApplyOfficialSchoolCode = {
                                if (SchoolDefaults.isMasterSchool(schoolId)) {
                                    viewModel.updateDisplayCodeAndEmis(
                                        displayCode = SchoolDefaults.SCHOOL_CODE,
                                        emisCode = SchoolDefaults.EMIS_CODE,
                                        schoolName = workspace?.schoolName?.ifBlank { SchoolDefaults.SCHOOL_NAME_EN }
                                            ?: SchoolDefaults.SCHOOL_NAME_EN
                                    )
                                }
                            },
                            onOpenSetSchoolIdDialog = { showSetSchoolIdDialog = true },
                            currentDeviceId = deviceId,
                            currentTeacherPhone = teacherPhone,
                            onRemoveTeacher = { member ->
                                viewModel.removeTeacherMember(member)
                            },
                            onEditMyProfile = { showEditMyProfileDialog = true },
                            onEditTeacherProfile = { member ->
                                if (isAdmin) {
                                    adminEditingTeacher = member
                                }
                            },
                            pendingTeacherCount = pendingTeacherCount,
                            onApprovePendingTeacher = viewModel::approveTeacherSignup,
                            onRejectPendingTeacher = viewModel::rejectTeacherSignup,
                            onOpenRoutine = { showRoutineScreen = true },
                            onOpenLessonPlan = {
                                pendingLessonPlanDraft = null
                                showLessonPlanScreen = true
                            },
                            onOpenDailyDiary = { showDailyDiaryDialog = true },
                            dailyDiaryCount = dailyDiariesState.count {
                                it.academicYear == selectedYear.toLong()
                            },
                            upcomingClassesCount = upcomingClassesCount,
                            todaySchoolStatus = todaySchoolStatus,
                            notices = (parentNoticesState as? UiState.Success)?.data.orEmpty(),
                            readNoticeIds = readNoticeIds,
                            schoolLifePhotos = schoolLifePhotosState,
                            isGalleryUploading = isUploadingSchoolLifePhoto,
                            onMarkNoticeRead = { key -> viewModel.markNoticesRead(listOf(key)) },
                            onDeleteNotice = viewModel::deleteParentNotice,
                            onOpenPostNotice = {
                                activeSchoolSubTab = SchoolSubTab.CONNECT
                                activeTab = MainTab.SCHOOL
                            },
                            onUploadSchoolLifePhoto = { title, caption, eventDate, jpegBytes, onDone ->
                                isUploadingSchoolLifePhoto = true
                                launchWithDriveAuth(
                                    forceSwitchAccount = false,
                                    onCancelOrFail = {
                                        isUploadingSchoolLifePhoto = false
                                        onDone()
                                    }
                                ) { token, email ->
                                    val res = viewModel.uploadAndSaveSchoolLifePhotoWithToken(
                                        context = context,
                                        title = title,
                                        caption = caption,
                                        eventDate = eventDate,
                                        jpegBytes = jpegBytes,
                                        accessToken = token,
                                        accountEmail = email
                                    )
                                    res.onSuccess {
                                        Toast.makeText(
                                            context,
                                            if (currentLanguage == AppLanguage.BN) "ছবি গ্যালারিতে আপলোড হয়েছে!" else "Photo uploaded to School Gallery!",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }.onFailure { err ->
                                        Toast.makeText(
                                            context,
                                            err.message ?: "Could not upload photo.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            },
                            onDeleteSchoolLifePhoto = viewModel::deleteSchoolLifePhoto
                        )
                        }

                        MainTab.REGISTER -> RegisterScreen(
                            schoolId = schoolId,
                            studentsState = studentsState,
                            filteredStudents = filteredStudents,
                            subjects = subjects,
                            customFields = customFields,
                            examConfigs = examConfigs,
                            teacherProfile = teacherProfileView,
                            selectedYear = selectedYear,
                            searchQuery = searchQuery,
                            selectedClassFilter = selectedClassFilter,
                            quickFilter = quickFilter,
                            fieldFilter = fieldFilter,
                            isAdmin = isAdmin,
                            canEditProfiles = canEditProfiles,
                            canEditMarks = canEditExamMarks,
                            isExamMarksModuleEnabled = moduleControls.examMarksBatchEntryEnabled,
                            canOpenPromotion = canUsePromotionTools,
                            isSaving = isSaving,
                            isMarksArchiveLocked = isMarksArchiveLocked,
                            archiveLockMessage = archiveLockMessage,
                            initialBatchMode = openRegisterInBatch,
                            initialBatchClass = batchTargetClass,
                            initialBatchSubjectId = batchTargetSubjectId,
                            initialBatchModeEnum = batchInitialModeEnum,
                            initialBatchDraftJson = remember(schoolId) {
                                AppPreferences.loadBatchMarksDraftJson(context, schoolId)
                            },
                            onSaveBatchDraft = viewModel::saveBatchMarksDraft,
                            onClearBatchDraft = viewModel::clearBatchMarksDraft,
                            onBatchInputActivity = {
                                isBatchNavVisible = false
                            },
                            onBatchSubModeChanged = { inBatch ->
                                isRegisterBatchModeActive = inBatch
                            },
                            onSearchQueryChange = viewModel::setSearchQuery,
                            onClassFilterChange = viewModel::setClassFilter,
                            onQuickFilterChange = viewModel::setQuickFilter,
                            onFieldFilterChange = viewModel::setFieldFilter,
                            onStudentClick = { student ->
                                viewingProfileStudent = student
                                viewingProfileStudentId = student.id
                            },
                            onAddStudent = openNewStudent,
                            onSaveBatch = { updates, summaryTxt, detailsTxt, onSuccess ->
                                viewModel.saveBatchUpdates(updates, summaryTxt, detailsTxt, onSuccess)
                            },
                            onSaveExamConfigs = viewModel::saveExamConfigs,
                            onRegainUnlinkedMarksToSubject = viewModel::regainUnlinkedMarksToSubject,
                            onOpenFieldManager = { showFieldManager = true },
                            onOpenPromotionManager = { showPromotionManager = true }
                        )

                        MainTab.ATTENDANCE -> AttendanceSheetScreen(
                            allStudents = allStudents,
                            attendanceLogsState = attendanceLogsState,
                            selectedYear = selectedYear,
                            isAdmin = isAdmin,
                            canMarkAttendance = canEditProfiles,
                            isSaving = isSaving,
                            initialSelectedClass = selectedClassFilter,
                            initialDraftJson = remember(schoolId) {
                                AppPreferences.loadAttendanceDraftJson(context, schoolId)
                            },
                            onSaveDraft = viewModel::saveAttendanceDraft,
                            onClearDraft = viewModel::clearAttendanceDraft,
                            onAttendanceActivity = {
                                isBatchNavVisible = false
                            },
                            onSaveAttendanceSheet = viewModel::saveAttendanceSheet,
                            onOpenStudentProfile = { student ->
                                viewingProfileStudent = student
                                viewingProfileStudentId = student.id
                            }
                        )

                        MainTab.CHARTS -> AnalyticsScreen(
                            studentsState = studentsState,
                            subjects = subjects,
                            selectedYear = selectedYear,
                            examConfigs = examConfigs,
                            customFields = customFields,
                            onOpenExportSheet = { scopedStudents ->
                                activeExportRequest = ExportRequest.StudentList(
                                    students = scopedStudents,
                                    label = "$selectedYear Performance Report (${scopedStudents.size} Students)"
                                )
                            },
                            onOpenStudentProfile = { student ->
                                viewingProfileStudent = student
                                viewingProfileStudentId = student.id
                            },
                            onAddStudent = openNewStudent
                        )

                        MainTab.SCHOOL -> Column(modifier = Modifier.fillMaxSize()) {
                            SingleChoiceSegmentedButtonRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                SchoolSubTab.entries.forEachIndexed { idx, sub ->
                                    SegmentedButton(
                                        selected = activeSchoolSubTab == sub,
                                        onClick = { activeSchoolSubTab = sub },
                                        shape = SegmentedButtonDefaults.itemShape(
                                            index = idx,
                                            count = SchoolSubTab.entries.size
                                        ),
                                        icon = {
                                            Icon(
                                                imageVector = when (sub) {
                                                    SchoolSubTab.APPROVALS -> Icons.Rounded.AdminPanelSettings
                                                    SchoolSubTab.CONNECT -> Icons.Rounded.Forum
                                                    SchoolSubTab.SETTINGS -> Icons.Rounded.Settings
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        modifier = Modifier.testTag("school_subtab_${sub.name.lowercase()}")
                                    ) {
                                        val subText = sub.localizedLabel(strings)
                                        val txt = if (isAdmin && sub == SchoolSubTab.APPROVALS && pendingApprovalsCount > 0) {
                                            "$subText ($pendingApprovalsCount)"
                                        } else subText
                                        Text(txt, maxLines = 1)
                                    }
                                }
                            }

                            when (activeSchoolSubTab) {
                                SchoolSubTab.APPROVALS -> ApprovalsScreen(
                                    pendingChangesState = pendingChangesState,
                                    isAdmin = isAdmin,
                                    adminName = workspace?.adminName ?: "Admin",
                                    isSaving = isSaving,
                                    examConfigs = examConfigs,
                                    subjects = subjects,
                                    customFields = customFields,
                                    allStudents = allStudents,
                                    onApproveChange = viewModel::approvePendingChange,
                                    onApproveAll = viewModel::approveAllPendingChanges,
                                    onRejectChange = viewModel::rejectPendingChange,
                                    guardianAccountsState = guardianAccountsState,
                                    onApproveGuardian = viewModel::approveGuardianAccount,
                                    onRejectGuardian = viewModel::rejectGuardianAccount,
                                    onDeleteGuardian = viewModel::deleteGuardianAccount,
                                    pinAccountsState = pinAccountsState,
                                    schoolName = workspace?.schoolName.orEmpty(),
                                    schoolCode = workspace?.effectiveDisplaySchoolCode().orEmpty(),
                                    onApprovePinAccount = { acc, pin -> viewModel.approvePinAccountAndIssuePin(acc, pin) },
                                    onRejectPinAccount = viewModel::rejectPinAccountRequest,
                                    onDeletePinAccount = viewModel::deletePinAccountRequest,
                                    modifier = Modifier.weight(1f)
                                )

                                SchoolSubTab.CONNECT -> ConnectScreen(
                                    schoolId = schoolId,
                                    deviceId = deviceId,
                                    teacherName = teacherName,
                                    schoolWorkspace = workspace,
                                    allStudents = allStudents,
                                    examConfigs = examConfigs,
                                    subjects = subjects,
                                    attendanceLogs = attendanceLogs,
                                    selectedYear = selectedYear,
                                    messagesState = messagesState,
                                    parentNoticesState = parentNoticesState,
                                    isSaving = isSaving,
                                    onSendChatMessage = viewModel::sendChatMessage,
                                    onEditChatMessage = viewModel::editChatMessage,
                                    onDeleteChatMessage = viewModel::deleteChatMessage,
                                    onSaveParentNotice = viewModel::saveParentNotice,
                                    onDeleteParentNotice = viewModel::deleteParentNotice,
                                    isAdmin = isAdmin,
                                    readNoticeIds = readNoticeIds,
                                    onMarkNoticeRead = { key -> viewModel.markNoticesRead(listOf(key)) },
                                    routines = mergedRoutines,
                                    teacherLeaves = teacherLeavesState,
                                    onSaveTeacherLeaveProxy = viewModel::saveTeacherLeaveProxy,
                                    onDeleteTeacherLeaveProxy = viewModel::deleteTeacherLeaveProxy,
                                    modifier = Modifier.weight(1f)
                                )

                                SchoolSubTab.SETTINGS -> {
                                    SchoolSettingsScreen(
                                        schoolId = schoolId,
                                        teacherName = teacherName,
                                        workspace = workspace,
                                        isAdmin = isAdmin,
                                        isSaving = isSaving,
                                        isOnline = isOnline,
                                        hasPendingSync = hasPendingSync,
                                        currentPalette = currentPalette,
                                        onSelectPalette = onSelectPalette,
                                        onSelectLanguage = onSelectLanguage,
                                        onSyncNow = {
                                            viewModel.syncPendingWritesAndCheckUpdates { ws ->
                                                if (ws != null) {
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar(strings.syncedStatusText)
                                                    }
                                                }
                                            }
                                        },
                                        onOpenUpdateDialog = { showAppUpdateDialog = true },
                                        onSwitchSchool = onSwitchSchool,
                                        onShareApp = { showShareAppDialog = true },
                                        isLiteMode = isLiteMode,
                                        onToggleLiteMode = { _ -> onToggleLiteMode() },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        MainTab.ADMIN_PANEL -> if (isAdmin) {
                            var pendingLocalPhotoCount by remember { mutableStateOf(0) }
                            LaunchedEffect(allStudents, schoolId, photoSyncProgress.isSyncing) {
                                pendingLocalPhotoCount = withContext(Dispatchers.IO) {
                                    LocalPhotoStore.countPendingLocalPhotos(
                                        context = context,
                                        schoolId = schoolId,
                                        students = allStudents,
                                        extraSchoolIds = recentSchools
                                    )
                                }
                            }
                            AdminPanelScreen(
                                schoolId = schoolId,
                                deviceId = deviceId,
                                teacherName = teacherName,
                                workspace = workspace,
                                isAdmin = isAdmin,
                                onUpdateModuleControls = viewModel::updateModuleInputControls,
                                selectedYear = selectedYear,
                                studentCount = allStudents.size,
                                subjects = subjects,
                                customFieldsCount = customFields.size,
                                isSaving = isSaving,
                                lastSyncError = lastSyncError,
                                syncDiagnostics = syncDiagnostics,
                                isCheckingSync = isCheckingSync,
                                lastFullBackupAtMs = lastFullBackupAtMs,
                                dismissedBackupReminderAtMs = dismissedBackupReminderAtMs,
                                onDismissBackupReminder = {
                                    val now = System.currentTimeMillis()
                                    AppPreferences.saveDismissedBackupReminderAtMs(context, schoolId, now)
                                    dismissedBackupReminderAtMs = now
                                },
                                onRunSyncDiagnostics = {
                                    viewModel.runSyncDiagnostics(recentSchools)
                                },
                                onMergeFromOtherRoom = { srcRoom ->
                                    viewModel.mergeSplitRoomIntoCurrent(srcRoom, recentSchools)
                                },
                                onCopyWebsiteSyncPrompt = { dbId ->
                                    clipboardManager.setText(
                                        AnnotatedString(viewModel.buildWebsiteSyncPrompt(dbId))
                                    )
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Website Prompt copied for School '$schoolId'!")
                                    }
                                },
                                onBuildWebsiteSyncPrompt = viewModel::buildWebsiteSyncPrompt,
                                onClearSyncError = viewModel::clearSyncError,
                                onSaveAppUpdateMetadata = viewModel::saveAppUpdateMetadata,
                                onUpdateSchoolDetails = viewModel::updateSchoolDetails,
                                onUpdateDisplayCodeAndEmis = { dCode, emis, name ->
                                    viewModel.updateDisplayCodeAndEmis(dCode, emis, name)
                                },
                                onSaveExamConfigs = viewModel::saveExamConfigs,
                                onToggleTermPublish = viewModel::setTermPublishedForGuardians,
                                onRegainUnlinkedMarksToSubject = viewModel::regainUnlinkedMarksToSubject,
                                onTransferAdmin = viewModel::transferAdminRole,
                                onVerifyAdminPassword = { pw -> viewModel.verifyAdminPassword(context, pw) },
                                onResetTeachersPanel = { viewModel.resetTeachersPanel(context) },
                                onMigrateLegacyData = viewModel::migrateLegacyRecordsIfAny,
                                onMigrateSchoolCode = { targetCode, newEmis, newName ->
                                    viewModel.migrateSchoolCode(
                                        targetSchoolId = targetCode,
                                        newEmisCode = newEmis,
                                        newSchoolName = newName
                                    ) { newId, _ ->
                                        if (newId != schoolId) {
                                            onSchoolIdMigrated(newId)
                                        }
                                    }
                                },
                                onOpenFieldManager = { showFieldManager = true },
                                onExportReport = {
                                    activeExportRequest = ExportRequest.StudentList(
                                        students = allStudents,
                                        label = "$selectedYear Full School Register (${allStudents.size} Students)"
                                    )
                                },
                                onBackupExcelToDeviceOrDrive = launchExcelBackupToDeviceOrDrive,
                                onBackupModule1Profiles = launchModule1ProfilesBackup,
                                onBackupModule2Photos = launchModule2PhotosBackup,
                                onBackupModule3Exams = launchModule3ExamsBackup,
                                onBackupModule4Office = launchModule4OfficeBackup,
                                onBackupJsonToDevice = launchJsonBackupToDevice,
                                onBackupExcelToCloudShare = launchExcelBackupToCloudShare,
                                onRestoreFromDeviceOrDrive = launchRestorePicker,
                                onRestoreMultipleFromDevice = launchMultiRestorePicker,
                                onOpenPromotionManager = { showPromotionManager = true },
                                onPromoteToNextYear = viewModel::promoteEligibleStudentsToNextYear,
                                driveConnectedEmail = driveConnectedEmail,
                                syncedPhotoCount = remember(allStudents) {
                                    allStudents.count { it.drivePhotoFileId.isNotBlank() }
                                },
                                pendingLocalPhotoCount = pendingLocalPhotoCount,
                                photoSyncProgress = photoSyncProgress,
                                lastDriveError = lastDriveError,
                                driveTestStatus = driveTestStatus,
                                isTestingDrive = isTestingDrive,
                                onClearDriveError = viewModel::clearDriveError,
                                onTestDriveConnection = {
                                    launchWithDriveAuth(forceSwitchAccount = false) { token, email ->
                                        isTestingDrive = true
                                        try {
                                            val res = viewModel.testDriveConnection(context, token, email)
                                            if (res.ok) {
                                                Toast.makeText(
                                                    context,
                                                    "Google Drive OK: ${res.accountEmail}",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            } else {
                                                Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                            }
                                        } finally {
                                            isTestingDrive = false
                                        }
                                    }
                                },
                                onConnectOrSwitchDrive = {
                                    runCatching {
                                        driveAccountPickerLauncher.launch(
                                            GoogleDrivePhotoService.buildGoogleAccountChooserIntent()
                                        )
                                    }.onFailure {
                                        launchWithDriveAuth(forceSwitchAccount = true) { token, email ->
                                            val linkRes = viewModel.linkDriveWorkspaceFolder(token, email)
                                            if (linkRes.isSuccess) {
                                                viewModel.syncAllLocalPhotosToDrive(
                                                    context = context,
                                                    accessToken = token,
                                                    accountEmail = email,
                                                    onlyUnsyncedForAccount = true,
                                                    extraSchoolIds = recentSchools
                                                )
                                                Toast.makeText(
                                                    context,
                                                    "Connected Google Drive: $email",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            } else {
                                                Toast.makeText(
                                                    context,
                                                    linkRes.exceptionOrNull()?.message ?: "Could not access Google Drive folder.",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        }
                                    }
                                },
                                onSyncAllPhotosToDrive = {
                                    launchWithDriveAuth(forceSwitchAccount = false) { token, email ->
                                        viewModel.syncAllLocalPhotosToDrive(
                                            context = context,
                                            accessToken = token,
                                            accountEmail = email,
                                            onlyUnsyncedForAccount = true,
                                            extraSchoolIds = recentSchools
                                        )
                                    }
                                },
                                allStudents = allStudents,
                                softDeletedStudents = softDeletedStudents,
                                auditLogs = auditLogs,
                                systemSnapshots = systemSnapshots,
                                onApproveTeacher = viewModel::approveTeacherSignup,
                                onRejectTeacher = viewModel::rejectTeacherSignup,
                                onUndoAuditLog = viewModel::undoAuditLogEntry,
                                onRollbackSnapshot = viewModel::rollbackToSystemSnapshot,
                                onRestoreSoftDeletedStudent = viewModel::restoreSoftDeletedStudent,
                                onRestoreArchivedMarks = viewModel::restoreArchivedMarksByCode,
                                onAutoAssignStudentIds = viewModel::autoAssignIdsToOldStudents,
                                guardianAccounts = (guardianAccountsState as? UiState.Success)?.data ?: emptyList(),
                                onApproveGuardian = viewModel::approveGuardianAccount,
                                onRejectGuardian = viewModel::rejectGuardianAccount,
                                onDeleteGuardian = viewModel::deleteGuardianAccount,
                                pinAccounts = (pinAccountsState as? UiState.Success)?.data ?: emptyList(),
                                onApprovePinAccount = { acc, pin -> viewModel.approvePinAccountAndIssuePin(acc, pin) },
                                onRejectPinAccount = viewModel::rejectPinAccountRequest,
                                onDeletePinAccount = viewModel::deletePinAccountRequest,
                                hasAdminPasswordSet = viewModel.hasAdminPasswordSet(context),
                                onForceLogoutPinAccount = viewModel::forceLogoutPinAccount,
                                onUpdateMyAdminPin = { newPin, done -> viewModel.updateMyAdminPin(context, newPin, done) },
                                yearArchiveEvaluation = yearArchiveEvaluation,
                                onToggleArchiveYearLock = { unlock ->
                                    if (unlock) {
                                        showArchiveUnlockDialog = true
                                    } else {
                                        viewModel.toggleArchiveYearAdminLock(selectedYear, unlock = false)
                                    }
                                },
                                onSaveClassWhatsAppGroupLink = viewModel::saveClassWhatsAppGroupLink,
                                localUndoSnapshot = localUndoSnapshot,
                                onRollbackLocalUndo = viewModel::rollbackLatestLocalPersistentUndo,
                                onAddTeacherWithPin = { fullName, designation, phone, assigned, photoBytes, pin, onDone ->
                                    viewModel.adminAddTeacherWithPin(
                                        fullName = fullName,
                                        designation = designation,
                                        phoneNumber = phone,
                                        assignedClassOrSubject = assigned,
                                        photoBytes = photoBytes,
                                        photoDriveUrl = "",
                                        plainPin = pin,
                                        onSuccess = { onDone() }
                                    )
                                },
                                onDeleteTeacherWithVerify = { adminPinOrPw, targetMember, onDone ->
                                    viewModel.adminDeleteTeacherWithPasswordVerify(
                                        context = context,
                                        adminPasswordOrPin = adminPinOrPw,
                                        targetMember = targetMember,
                                        onSuccess = onDone
                                    )
                                },
                                holidays = holidaysState,
                                onSaveHolidayEntries = viewModel::saveHolidayEntries,
                                onImportHolidaysText = viewModel::importDpeHolidaysTextOrCsv,
                                onImportHolidayFile = { uri, done -> viewModel.importDpeHolidaysFromUri(context, uri, done) },
                                onDeleteHolidayEntry = viewModel::deleteHolidayEntry,
                                masterServerOffsetMs = masterServerOffsetMs,
                                masterSchoolRequests = masterSchoolRequests,
                                managedSchools = managedSchools,
                                lastIssuedMasterPin = lastIssuedMasterPin,
                                onIssueMasterOneTimePin = viewModel::issueMasterOneTimePinForRequest,
                                onApproveMasterRequest = viewModel::approveMasterSchoolRequest,
                                onRejectMasterRequest = viewModel::rejectMasterSchoolRequest,
                                onUpdateManagedSchoolStatus = viewModel::updateManagedSchoolStatus,
                                onSoftArchiveManagedSchool = viewModel::softArchiveManagedSchool,
                                onHardPurgeDemoSchool = viewModel::purgeManagedDemoSchool,
                                onSyncKnownSchoolsToRegistry = {
                                    viewModel.syncKnownSchoolsToMasterRegistry(recentSchools)
                                },
                                onIssueMasterPinForSchool = viewModel::issueMasterOneTimePinForSchool,
                                onModifyManagedSchool = { id, name, status, emis, upazila, admName, admPhone, onDone ->
                                    viewModel.updateManagedSchoolMetadata(
                                        targetSchoolId = id,
                                        schoolName = name,
                                        schoolStatus = status,
                                        emisCode = emis,
                                        upazilaDistrict = upazila,
                                        adminName = admName,
                                        adminPhone = admPhone,
                                        onDone = onDone
                                    )
                                },
                                onSelfSoftArchiveSchool = { cred1, cred2, onDone ->
                                    viewModel.selfSoftArchiveCurrentSchool(
                                        context = context,
                                        firstCredential = cred1,
                                        secondCredential = cred2,
                                        onSuccess = {
                                            onDone()
                                            onSwitchSchool()
                                        }
                                    )
                                },
                                onSelfDeleteSchool = { cred1, cred2, onDone ->
                                    viewModel.selfDeleteCurrentSchool(
                                        context = context,
                                        firstCredential = cred1,
                                        secondCredential = cred2,
                                        onSuccess = {
                                            onDone()
                                            onSwitchSchool()
                                        }
                                    )
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                }
            }
            }
        }
    }

    if (showDailyDiaryDialog) {
        com.example.ui.components.SchoolDailyDiaryDialog(
            schoolId = schoolId,
            academicYear = selectedYear.toLong(),
            allStudents = allStudents,
            subjects = subjects,
            diaries = dailyDiariesState,
            isBangla = currentLanguage == AppLanguage.BN,
            isSaving = isSaving,
            canEditOrDeleteDiary = viewModel::canEditOrDeleteDiary,
            onSaveDiary = { draft, onDone -> viewModel.saveDailyDiary(draft, onDone) },
            onDeleteDiary = { draft -> viewModel.deleteDailyDiary(draft) },
            onDismiss = { showDailyDiaryDialog = false }
        )
    }

    if (showEditMyProfileDialog) {
        EditMyTeacherProfileDialog(
            member = currentTeacherMember,
            fallbackName = teacherName,
            fallbackPhone = teacherPhone,
            isSaving = isSaving,
            schoolId = schoolId,
            isEditingOtherTeacher = false,
            onSave = { nameEn, nameBn, phone, desig, clsTeacherOf, ipemisId, photoUrl, photoBase64 ->
                viewModel.updateMyTeacherProfile(
                    nameEn = nameEn,
                    nameBn = nameBn,
                    phoneNumber = phone,
                    designation = desig,
                    classTeacherOf = clsTeacherOf,
                    ipemisId = ipemisId,
                    photoDriveUrl = photoUrl,
                    photoBase64 = photoBase64
                ) {
                    showEditMyProfileDialog = false
                }
            },
            onDismiss = { showEditMyProfileDialog = false }
        )
    }

    val adminTargetTeacher = adminEditingTeacher
    if (isAdmin && adminTargetTeacher != null) {
        EditMyTeacherProfileDialog(
            member = adminTargetTeacher,
            fallbackName = adminTargetTeacher.name,
            fallbackPhone = adminTargetTeacher.phoneNumber,
            isSaving = isSaving,
            schoolId = schoolId,
            isEditingOtherTeacher = true,
            onSave = { nameEn, nameBn, phone, desig, clsTeacherOf, ipemisId, photoUrl, photoBase64 ->
                viewModel.adminUpdateTeacherProfile(
                    targetMember = adminTargetTeacher,
                    nameEn = nameEn,
                    nameBn = nameBn,
                    phoneNumber = phone,
                    designation = desig,
                    classTeacherOf = clsTeacherOf,
                    ipemisId = ipemisId,
                    photoDriveUrl = photoUrl,
                    photoBase64 = photoBase64
                ) {
                    adminEditingTeacher = null
                }
            },
            onDismiss = { adminEditingTeacher = null }
        )
    }

    if (showNotificationSheet) {
        NotificationCenterSheet(
            notifications = scopedNotifications,
            readIds = readNotificationIds,
            isBangla = currentLanguage == AppLanguage.BN,
            isGuardianMode = false,
            onMarkRead = viewModel::markNotificationsRead,
            onMarkAllRead = viewModel::markAllNotificationsRead,
            onDismiss = { showNotificationSheet = false }
        )
    }

    val restoreCandidate = pendingRestorePreview
    if (restoreCandidate != null) {
        AlertDialog(
            onDismissRequest = { pendingRestorePreview = null },
            title = { Text("Restore Backup Data?") },
            text = {
                val extraParts = buildList {
                    if (restoreCandidate.attendanceLogsToUpsert.isNotEmpty()) {
                        add("${restoreCandidate.attendanceLogsToUpsert.size} attendance log(s)")
                    }
                    if (restoreCandidate.routinesToUpsert.isNotEmpty()) {
                        add("${restoreCandidate.routinesToUpsert.size} class routine(s)")
                    }
                    if (restoreCandidate.lessonPlansToUpsert.isNotEmpty()) {
                        add("${restoreCandidate.lessonPlansToUpsert.size} lesson plan(s)")
                    }
                    if (restoreCandidate.holidaysToUpsert.isNotEmpty()) {
                        add("${restoreCandidate.holidaysToUpsert.size} DPE holiday(s)")
                    }
                    if (restoreCandidate.teacherLeavesToUpsert.isNotEmpty()) {
                        add("${restoreCandidate.teacherLeavesToUpsert.size} leave/proxy record(s)")
                    }
                    if (restoreCandidate.parentNoticesToUpsert.isNotEmpty()) {
                        add("${restoreCandidate.parentNoticesToUpsert.size} notice(s)")
                    }
                    if (restoreCandidate.schoolLifePhotosToUpsert.isNotEmpty()) {
                        add("${restoreCandidate.schoolLifePhotosToUpsert.size} gallery photo(s)")
                    }
                    if (restoreCandidate.customPortalsToUpsert.isNotEmpty()) {
                        add("${restoreCandidate.customPortalsToUpsert.size} govt portal link(s)")
                    }
                    if (restoreCandidate.pinAccountsPreviewCount > 0) {
                        add("${restoreCandidate.pinAccountsPreviewCount} safe PIN roster entry(ies)")
                    }
                }
                val isBnDialog = currentLanguage == AppLanguage.BN
                val scopeBadges = restoreCandidate.restoreScopes
                    .ifEmpty { setOf(RestoreModuleScope.FULL) }
                    .joinToString(" • ") { if (isBnDialog) it.labelBn else it.labelEn }
                val extraLine = if (extraParts.isNotEmpty()) {
                    ", plus ${extraParts.joinToString(", ")}"
                } else ""
                Text(
                    "Detected Modules: $scopeBadges\n\n" +
                        "Found ${restoreCandidate.students.size} student(s), " +
                        "${restoreCandidate.subjectsToUpsert.size} new/updated subject(s), and " +
                        "${restoreCandidate.customFieldsToUpsert.size} new category field(s)$extraLine (${restoreCandidate.formatLabel}).\n\n" +
                        "Students match strictly by Student ID (uniqueStudentId) first and only merge fields owned by the detected module(s)—other data stays 100% untouched."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRestorePreview = null
                        viewModel.restoreFromBackup(restoreCandidate)
                    }
                ) {
                    Text(strings.restoreNowBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestorePreview = null }) {
                    Text(strings.cancelButton)
                }
            }
        )
    }

    val rawWorkbookPreview = pendingRawWorkbookPreview
    if (rawWorkbookPreview != null) {
        UniversalExcelImportDialog(
            preview = rawWorkbookPreview,
            examConfigs = examConfigs,
            existingCustomFields = customFields,
            selectedYear = selectedYear,
            onDismiss = { pendingRawWorkbookPreview = null },
            onConfirmImport = { mappedResult ->
                pendingRawWorkbookPreview = null
                viewModel.restoreFromBackup(mappedResult)
            }
        )
    }

    if (showShareAppDialog) {
        ShareAppDialog(
            schoolName = workspace?.schoolName,
            schoolRoomId = schoolId,
            onDismiss = { showShareAppDialog = false },
            onShareWhatsApp = {
                AppShareHelper.shareInviteViaWhatsApp(
                    context = context,
                    schoolName = workspace?.schoolName,
                    schoolRoomId = schoolId
                )
            },
            onShareSystem = {
                AppShareHelper.shareInviteText(
                    context = context,
                    schoolName = workspace?.schoolName,
                    schoolRoomId = schoolId
                )
            },
            onShareApk = {
                AppShareHelper.shareAppApk(context)
            }
        )
    }

    if (showAppUpdateDialog) {
        val remoteCode = remoteVersionCode
        val remoteName = workspace?.latestAppVersionName.orEmpty()
        val updateUrl = trimmedUpdateUrl
        val releaseNotes = workspace?.appUpdateNotes?.trim().orEmpty()
        var dialogUpdateUrl by remember(updateUrl) { mutableStateOf(updateUrl) }
        val normalizedInputUrl = UpdateLinkHelper.normalizeWebUrl(dialogUpdateUrl)
        val generatedLink = UpdateLinkHelper.generateShareableUpdateUrl(
            raw = normalizedInputUrl.ifBlank { updateUrl },
            schoolId = schoolId
        )
        val hasAnyLink = generatedLink.isNotBlank()
        val hasNewerRelease = remoteCode > BuildConfig.VERSION_CODE.toLong() && hasAnyLink

        AlertDialog(
            onDismissRequest = { showAppUpdateDialog = false },
            icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
            title = { Text(strings.updateCheckTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Installed Version: v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (remoteCode > 0L) {
                                Text(
                                    text = "Website / Cloud Version: v${remoteName.ifBlank { remoteCode.toString() }} (#$remoteCode)",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        !isOnline -> Icons.Rounded.CloudOff
                                        hasPendingSync -> Icons.Rounded.CloudSync
                                        else -> Icons.Rounded.CloudDone
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = when {
                                        !isOnline -> strings.offlineBannerText
                                        hasPendingSync -> strings.pendingSyncBannerText
                                        else -> strings.syncedStatusText
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }

                    if (hasNewerRelease) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${strings.updateAvailableBadge}: v${remoteName.ifBlank { remoteCode.toString() }}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (releaseNotes.isNotBlank()) {
                                    Text(
                                        text = releaseNotes,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    if (isAdmin) {
                        OutlinedTextField(
                            value = dialogUpdateUrl,
                            onValueChange = { dialogUpdateUrl = it },
                            label = { Text("Website / APK Update Link") },
                            placeholder = { Text("https://your-school-site.com/... or APK link") },
                            singleLine = true,
                            trailingIcon = {
                                if (generatedLink.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(generatedLink))
                                            Toast.makeText(context, "Update link copied.", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.testTag("dialog_copy_update_url_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Copy Update Link",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dialog_update_url_input")
                        )
                        if (normalizedInputUrl.isNotBlank() && normalizedInputUrl != updateUrl) {
                            OutlinedButton(
                                onClick = {
                                    val nextVerCode = maxOf(
                                        remoteCode,
                                        BuildConfig.VERSION_CODE.toLong() + 1L
                                    )
                                    viewModel.saveAppUpdateMetadata(
                                        latestVersionCode = nextVerCode,
                                        latestVersionName = remoteName.ifBlank { BuildConfig.VERSION_NAME },
                                        updateUrl = normalizedInputUrl,
                                        releaseNotes = releaseNotes
                                    ) {
                                        Toast.makeText(context, "Update link saved for all teachers.", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Save Link for All Teachers")
                            }
                        }
                    } else if (hasAnyLink) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = generatedLink,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(generatedLink))
                                        Toast.makeText(context, "Update link copied.", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.testTag("dialog_copy_update_url_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy Update Link",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = if (hasAnyLink) {
                            "Opens your update link in the phone browser to download and install the APK safely — no school data is affected."
                        } else {
                            "Paste your website or APK download URL above (or in Settings) to update directly or generate a shareable update link."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = {
                            if (hasAnyLink) {
                                if (isAdmin && normalizedInputUrl.isNotBlank() && normalizedInputUrl != updateUrl) {
                                    viewModel.saveAppUpdateMetadata(
                                        latestVersionCode = maxOf(remoteCode, BuildConfig.VERSION_CODE.toLong() + 1L),
                                        latestVersionName = remoteName.ifBlank { BuildConfig.VERSION_NAME },
                                        updateUrl = normalizedInputUrl,
                                        releaseNotes = releaseNotes
                                    ) {}
                                }
                                if (UpdateLinkHelper.openUrlInBrowser(context, generatedLink, preferDirectDownload = true)) {
                                    showAppUpdateDialog = false
                                }
                            } else {
                                Toast.makeText(context, "Please enter a website or APK update URL first.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = hasAnyLink,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_open_update_url_button")
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.updateNowAction)
                    }

                    FilledTonalButton(
                        onClick = {
                            if (hasAnyLink) {
                                if (isAdmin && normalizedInputUrl.isNotBlank() && normalizedInputUrl != updateUrl) {
                                    viewModel.saveAppUpdateMetadata(
                                        latestVersionCode = maxOf(remoteCode, BuildConfig.VERSION_CODE.toLong() + 1L),
                                        latestVersionName = remoteName.ifBlank { BuildConfig.VERSION_NAME },
                                        updateUrl = normalizedInputUrl,
                                        releaseNotes = releaseNotes
                                    ) {}
                                }
                                clipboardManager.setText(AnnotatedString(generatedLink))
                                val shareMsg = buildString {
                                    appendLine("${workspace?.schoolName?.ifBlank { strings.appName } ?: strings.appName} — App Update Link")
                                    val displayCodeShare = workspace?.canonicalSchoolId()?.ifBlank { schoolId } ?: schoolId
                                    val emisShare = (workspace?.effectiveEmisCode()
                                        ?: if (SchoolDefaults.isMasterSchool(schoolId)) SchoolDefaults.EMIS_CODE else "").ifBlank { "—" }
                                    appendLine("School ID: $displayCodeShare • EMIS: $emisShare")
                                    if (releaseNotes.isNotBlank()) {
                                        appendLine("Notes: $releaseNotes")
                                    }
                                    append("Update Link: $generatedLink")
                                }
                                Toast.makeText(context, "Update link generated & copied!", Toast.LENGTH_SHORT).show()
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareMsg)
                                }
                                context.startActivity(Intent.createChooser(intent, strings.generateUpdateLinkButton))
                            } else {
                                Toast.makeText(context, "Enter your website or APK link above to generate a direct update link.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_generate_update_link_button")
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.generateUpdateLinkButton)
                    }

                    if (isAdmin) {
                        TextButton(
                            onClick = {
                                showAppUpdateDialog = false
                                activeTab = MainTab.ADMIN_PANEL
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("More Release Options in Admin Panel")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.syncPendingWritesAndCheckUpdates { refreshed ->
                            val refreshedUrl = UpdateLinkHelper.normalizeWebUrl(refreshed?.appUpdateUrl.orEmpty())
                            val msg = if (refreshed != null &&
                                refreshed.latestAppVersionCode > BuildConfig.VERSION_CODE.toLong() &&
                                refreshedUrl.isNotBlank()
                            ) {
                                "${strings.updateAvailableBadge}: v${refreshed.latestAppVersionName}"
                            } else if (refreshed != null && refreshed.latestAppVersionCode > 0L) {
                                "Up to date (Website version #${refreshed.latestAppVersionCode})"
                            } else {
                                strings.syncedStatusText
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = !isSaving
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.syncNowButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAppUpdateDialog = false }) {
                    Text(strings.cancelButton)
                }
            }
        )
    }

    if (showSetSchoolIdDialog) {
        val isMasterForDialog = SchoolDefaults.isMasterSchool(schoolId)
        val canonicalIdForDialog = workspace?.canonicalSchoolId()?.ifBlank { schoolId } ?: schoolId
        var targetEmis by remember(schoolId, workspace?.emisCode) {
            mutableStateOf(
                workspace?.effectiveEmisCode()
                    ?: if (isMasterForDialog) SchoolDefaults.EMIS_CODE else ""
            )
        }
        var targetName by remember(schoolId, workspace?.schoolName) {
            mutableStateOf(
                workspace?.schoolName?.ifBlank {
                    if (isMasterForDialog) SchoolDefaults.SCHOOL_NAME_EN else ""
                } ?: if (isMasterForDialog) SchoolDefaults.SCHOOL_NAME_EN else ""
            )
        }
        val identityValidationError = if (!isMasterForDialog) {
            SchoolDefaults.validateNonMasterIdentity(
                schoolId = canonicalIdForDialog,
                displayCode = canonicalIdForDialog,
                emisCode = targetEmis
            )
        } else null

        AlertDialog(
            onDismissRequest = { showSetSchoolIdDialog = false },
            icon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) },
            title = { Text("Edit School Name & EMIS", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "School ID / Code is unified and fixed as '$canonicalIdForDialog'. Update this school's own EMIS and name below with zero data loss.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    if (isMasterForDialog) {
                        FilledTonalButton(
                            onClick = {
                                targetEmis = SchoolDefaults.EMIS_CODE
                                if (targetName.isBlank()) targetName = SchoolDefaults.SCHOOL_NAME_EN
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dialog_fill_official_school_id_emis_button")
                        ) {
                            Text("Use Official EMIS: 91411 070 804")
                        }
                    }
                    OutlinedTextField(
                        value = canonicalIdForDialog,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("School ID / Code") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_school_code_input")
                    )
                    OutlinedTextField(
                        value = targetEmis,
                        onValueChange = { targetEmis = it },
                        label = { Text("EMIS Code") },
                        placeholder = { Text(if (isMasterForDialog) SchoolDefaults.EMIS_CODE else "Enter unique EMIS") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_emis_code_input")
                    )
                    OutlinedTextField(
                        value = targetName,
                        onValueChange = { targetName = it },
                        label = { Text("School Name") },
                        placeholder = { Text(if (isMasterForDialog) SchoolDefaults.SCHOOL_NAME_EN else "School Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_school_name_input")
                    )
                    if (!identityValidationError.isNullOrBlank()) {
                        Text(
                            text = identityValidationError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateDisplayCodeAndEmis(
                            displayCode = canonicalIdForDialog,
                            emisCode = targetEmis.trim(),
                            schoolName = targetName.trim()
                        ) {
                            showSetSchoolIdDialog = false
                        }
                    },
                    enabled = canonicalIdForDialog.length >= 2 && identityValidationError == null && !isSaving,
                    modifier = Modifier.testTag("dialog_save_school_id_emis_button")
                ) {
                    Text(if (isSaving) "Saving..." else "Save & Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSetSchoolIdDialog = false }) {
                    Text(strings.cancelButton)
                }
            }
        )
    }

    if (showPalettePickerDialog) {
        val isBnDialog = currentLanguage == AppLanguage.BN
        AlertDialog(
            onDismissRequest = { showPalettePickerDialog = false },
            icon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
            title = {
                Text(
                    text = if (isBnDialog) "অ্যাপের কালার প্যালেট" else "Choose Color Palette",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemePalette.entries.forEach { pal ->
                        val selected = pal == currentPalette
                        Surface(
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelectPalette(pal)
                                    showPalettePickerDialog = false
                                }
                                .testTag("dialog_palette_${pal.key}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(pal.previewPrimary)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(pal.previewSecondary)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isBnDialog) pal.labelBn else pal.labelEn,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isBnDialog) pal.subtitleBn else pal.subtitleEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPalettePickerDialog = false }) {
                    Text(strings.cancelButton)
                }
            }
        )
    }

    if (showArchiveUnlockDialog) {
        val hasPw = viewModel.hasAdminPasswordSet(context)
        var passwordDraft by remember { mutableStateOf("") }
        var passwordError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showArchiveUnlockDialog = false },
            icon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
            title = {
                Text(
                    text = if (currentLanguage == AppLanguage.BN) "অ্যাডমিন জরুরি আনলক" else "Admin Emergency Unlock",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (currentLanguage == AppLanguage.BN) {
                            "$selectedYear সালের আর্কাইভ নম্বর সাময়িকভাবে সংশোধনের জন্য আনলক করতে চান?"
                        } else {
                            "Temporarily unlock $selectedYear archived marks for Admin corrections?"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (hasPw) {
                        OutlinedTextField(
                            value = passwordDraft,
                            onValueChange = {
                                passwordDraft = it
                                passwordError = null
                            },
                            label = {
                                Text(
                                    if (currentLanguage == AppLanguage.BN) "অ্যাডমিন পিন / পাসওয়ার্ড"
                                    else "Admin PIN / Password"
                                )
                            },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            isError = passwordError != null,
                            supportingText = passwordError?.let { err -> { Text(err) } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dialog_archive_unlock_password_input")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (!hasPw || viewModel.verifyAdminPassword(context, passwordDraft)) {
                            showArchiveUnlockDialog = false
                            viewModel.toggleArchiveYearAdminLock(selectedYear, unlock = true)
                        } else {
                            passwordError = if (currentLanguage == AppLanguage.BN) {
                                "অ্যাডমিন পিন / পাসওয়ার্ড সঠিক নয়"
                            } else {
                                "Incorrect admin PIN / password"
                            }
                        }
                    },
                    modifier = Modifier.testTag("dialog_archive_unlock_confirm_btn")
                ) {
                    Text(if (currentLanguage == AppLanguage.BN) "আনলক করুন" else "Unlock")
                }
            },
            dismissButton = {
                TextButton(onClick = { showArchiveUnlockDialog = false }) {
                    Text(strings.cancelButton)
                }
            }
        )
    }

    val currentExport = activeExportRequest
    if (currentExport != null) {
        val sheetTitle = when (currentExport) {
            is ExportRequest.SingleStudent -> "Export ${currentExport.student.primaryName().ifBlank { "Student" }}"
            is ExportRequest.StudentList -> "Export & Share Register"
        }
        val sheetSubtitle = when (currentExport) {
            is ExportRequest.SingleStudent -> "${currentExport.student.classLevel} • Roll ${currentExport.student.rollNumber} • Fixed, yearly, subject & flexible fields + comments"
            is ExportRequest.StudentList -> currentExport.label
        }

        val messagingTitle = when (currentExport) {
            is ExportRequest.SingleStudent -> if (currentExport.student.isImoPreferred()) {
                "imo Message"
            } else {
                ExportTargetFormat.WHATSAPP.title
            }
            is ExportRequest.StudentList -> ExportTargetFormat.WHATSAPP.title
        }
        val messagingSubtitle = when (currentExport) {
            is ExportRequest.SingleStudent -> if (currentExport.student.isImoPreferred()) {
                "Send formatted student summary via imo (phone copied)"
            } else {
                ExportTargetFormat.WHATSAPP.subtitle
            }
            is ExportRequest.StudentList -> ExportTargetFormat.WHATSAPP.subtitle
        }

        ExportShareBottomSheet(
            title = sheetTitle,
            subtitle = sheetSubtitle,
            messagingCardTitle = messagingTitle,
            messagingCardSubtitle = messagingSubtitle,
            onDismiss = { activeExportRequest = null },
            onSaveToDevice = { format ->
                scope.launch {
                    val bytes = resolveExportBytes(currentExport, format)
                    val fileName = buildExportFileName(currentExport, format)
                    pendingSaveBytes = bytes
                    pendingSaveLabel = format.title
                    when (format) {
                        ExportTargetFormat.PDF -> pdfSaveLauncher.launch(fileName)
                        ExportTargetFormat.GOOGLE_SHEETS -> csvSaveLauncher.launch(fileName)
                        ExportTargetFormat.MICROSOFT_WORD -> docxSaveLauncher.launch(fileName)
                        ExportTargetFormat.WHATSAPP -> Unit
                    }
                }
            },
            onShareDirect = { format ->
                if (format == ExportTargetFormat.WHATSAPP) {
                    when (currentExport) {
                        is ExportRequest.SingleStudent -> {
                            val text = ReportExporter.buildStudentWhatsAppText(currentExport.student, teacherProfileView, subjects, customFields)
                            ParentMessagingHelper.sendToParentPreferredApp(
                                context = context,
                                singlePhone = currentExport.student.guardianPhone.ifBlank { null },
                                message = text,
                                preferredPlatform = currentExport.student.resolvedMessagingPlatform()
                            )
                        }
                        is ExportRequest.StudentList -> {
                            val text = ReportExporter.buildRegisterWhatsAppText(currentExport.students, teacherProfileView, selectedYear, subjects)
                            ReportExporter.shareWhatsAppText(context, text)
                        }
                    }
                } else {
                    scope.launch {
                        val bytes = resolveExportBytes(currentExport, format)
                        val fileName = buildExportFileName(currentExport, format)
                        ReportExporter.shareFile(
                            context = context,
                            fileName = fileName,
                            mimeType = format.mimeType,
                            bytes = bytes,
                            chooserTitle = "Share ${format.title}"
                        )
                    }
                }
            }
        )
    }
}
