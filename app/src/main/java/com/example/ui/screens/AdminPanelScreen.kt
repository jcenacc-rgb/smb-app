package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upgrade
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.firebase.SyncDiagnosticsReport
import com.example.data.local.UpdateLinkHelper
import com.example.data.model.AuditLogEntry
import com.example.data.model.DpeHolidayEntry
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamTermConfig
import com.example.data.model.GuardianAccountMember
import com.example.data.firebase.IssuedMasterPinPayload
import com.example.data.model.ManagedSchoolRegistryEntry
import com.example.data.model.MasterSchoolRequestRecord
import com.example.data.model.ModuleControlSettings
import com.example.data.model.PersistentUndoPayload
import com.example.data.model.PinAccountRecord
import com.example.data.model.PinSecurityHelper
import com.example.data.model.SchoolDefaults
import com.example.data.model.SchoolTeacherMember
import com.example.data.model.SchoolWorkspace
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.data.model.SystemSnapshotEntry
import com.example.data.model.TeacherRoles
import com.example.data.model.YearArchiveEvaluation
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.rounded.DeleteForever
import com.example.data.model.SchoolStatusValues
import com.example.ui.components.AdminPanelSection
import com.example.ui.components.MarksheetCustomizerDialog
import com.example.ui.components.MasterSchoolControlPanel
import com.example.ui.components.ThreeStepSchoolDeleteDialog
import com.example.ui.components.YearSwitcherRow
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.LocalPhotoStore
import com.example.util.rememberCameraOrGalleryPhotoPicker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val SEVEN_DAYS_MS = 7L * 24L * 60L * 60L * 1000L
private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L

/**
 * Dedicated top-level Admin Control Center screen (visible ONLY when isAdmin == true).
 * Consolidates AdminPanelSection, 7-day full backup reminders, Backup & Restore (.xlsx & .json),
 * Google Drive photo sync, School Code/EMIS & Teacher management, Subjects/Fields/Marksheets,
 * School Profile & Photo, Website Sync Bridge, and Annual Register / Promotion tools.
 */
@Composable
fun AdminPanelScreen(
    schoolId: String,
    deviceId: String,
    teacherName: String,
    workspace: SchoolWorkspace?,
    isAdmin: Boolean,
    selectedYear: Int,
    studentCount: Int,
    subjects: List<SubjectDefinition>,
    customFieldsCount: Int,
    isSaving: Boolean,
    lastSyncError: String? = null,
    syncDiagnostics: SyncDiagnosticsReport? = null,
    isCheckingSync: Boolean = false,
    lastFullBackupAtMs: Long = 0L,
    dismissedBackupReminderAtMs: Long = 0L,
    onDismissBackupReminder: () -> Unit = {},
    onRunSyncDiagnostics: () -> Unit = {},
    onMergeFromOtherRoom: (String) -> Unit = {},
    onCopyWebsiteSyncPrompt: (String) -> Unit = {},
    onBuildWebsiteSyncPrompt: (String) -> String = { "" },
    onClearSyncError: () -> Unit = {},
    onSaveAppUpdateMetadata: (
        latestVersionCode: Long,
        latestVersionName: String,
        updateUrl: String,
        releaseNotes: String,
        onSuccess: () -> Unit
    ) -> Unit = { _, _, _, _, done -> done() },
    onUpdateSchoolDetails: (schoolName: String, emisCode: String, upazilaDistrict: String, defaultAcademicYear: Long, displaySchoolCode: String?) -> Unit,
    onUpdateDisplayCodeAndEmis: (displayCode: String, emisCode: String, schoolName: String) -> Unit = { _, _, _ -> },
    onSaveExamConfigs: (List<ExamTermConfig>, () -> Unit) -> Unit,
    onToggleTermPublish: (examId: String, publish: Boolean) -> Unit = { _, _ -> },
    onRegainUnlinkedMarksToSubject: ((examId: String, classLevel: String, sourceSubjectId: String, targetSubjectId: String, targetSubjectName: String, onSuccess: () -> Unit) -> Unit)? = null,
    onTransferAdmin: (newAdminDeviceId: String, newAdminName: String) -> Unit,
    onVerifyAdminPassword: ((String) -> Boolean)? = null,
    onResetTeachersPanel: (() -> Unit)? = null,
    onMigrateLegacyData: () -> Unit,
    onMigrateSchoolCode: (targetCode: String, newEmis: String, newSchoolName: String) -> Unit = { _, _, _ -> },
    onOpenFieldManager: () -> Unit,
    onExportReport: () -> Unit,
    onBackupExcelToDeviceOrDrive: () -> Unit,
    onBackupModule1Profiles: () -> Unit = {},
    onBackupModule2Photos: () -> Unit = {},
    onBackupModule3Exams: () -> Unit = {},
    onBackupModule4Office: () -> Unit = {},
    onBackupJsonToDevice: () -> Unit = {},
    onBackupExcelToCloudShare: () -> Unit,
    onRestoreFromDeviceOrDrive: () -> Unit,
    onRestoreMultipleFromDevice: () -> Unit = onRestoreFromDeviceOrDrive,
    onOpenPromotionManager: () -> Unit = {},
    onPromoteToNextYear: (Int) -> Unit,
    driveConnectedEmail: String = "",
    syncedPhotoCount: Int = 0,
    pendingLocalPhotoCount: Int = 0,
    photoSyncProgress: com.example.ui.viewmodel.SchoolViewModel.PhotoSyncProgress =
        com.example.ui.viewmodel.SchoolViewModel.PhotoSyncProgress(),
    lastDriveError: String? = null,
    driveTestStatus: com.example.data.drive.DriveConnectionTestResult? = null,
    isTestingDrive: Boolean = false,
    onClearDriveError: () -> Unit = {},
    onTestDriveConnection: () -> Unit = {},
    onConnectOrSwitchDrive: () -> Unit = {},
    onSyncAllPhotosToDrive: () -> Unit = {},
    allStudents: List<StudentRecord> = emptyList(),
    softDeletedStudents: List<StudentRecord> = emptyList(),
    auditLogs: List<AuditLogEntry> = emptyList(),
    systemSnapshots: List<SystemSnapshotEntry> = emptyList(),
    onApproveTeacher: (SchoolTeacherMember) -> Unit = {},
    onRejectTeacher: (SchoolTeacherMember) -> Unit = {},
    onUndoAuditLog: (AuditLogEntry) -> Unit = {},
    onRollbackSnapshot: (SystemSnapshotEntry) -> Unit = {},
    onRestoreSoftDeletedStudent: (StudentRecord) -> Unit = {},
    onRestoreArchivedMarks: (classLevel: String, uniqueCodeOrKey: String, examId: String, targetSubjectId: String) -> Unit = { _, _, _, _ -> },
    onAutoAssignStudentIds: () -> Unit = {},
    guardianAccounts: List<GuardianAccountMember> = emptyList(),
    onApproveGuardian: (GuardianAccountMember) -> Unit = {},
    onRejectGuardian: (GuardianAccountMember) -> Unit = {},
    onDeleteGuardian: (GuardianAccountMember) -> Unit = {},
    pinAccounts: List<PinAccountRecord> = emptyList(),
    onApprovePinAccount: (PinAccountRecord, String) -> Unit = { _, _ -> },
    onRejectPinAccount: (PinAccountRecord) -> Unit = {},
    onDeletePinAccount: (PinAccountRecord) -> Unit = {},
    hasAdminPasswordSet: Boolean = false,
    onForceLogoutPinAccount: (PinAccountRecord) -> Unit = {},
    onUpdateMyAdminPin: ((newPin: String, onSuccess: () -> Unit) -> Unit)? = null,
    yearArchiveEvaluation: YearArchiveEvaluation? = null,
    onToggleArchiveYearLock: (Boolean) -> Unit = {},
    onSaveClassWhatsAppGroupLink: (String, String) -> Unit = { _, _ -> },
    localUndoSnapshot: PersistentUndoPayload? = null,
    onRollbackLocalUndo: () -> Unit = {},
    onAddTeacherWithPin: (
        fullName: String,
        designation: String,
        phoneNumber: String,
        assignedClassOrSubject: String,
        photoBytes: ByteArray?,
        plainPin: String,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, done -> done() },
    onDeleteTeacherWithVerify: (
        adminPasswordOrPin: String,
        targetMember: SchoolTeacherMember,
        onDone: () -> Unit
    ) -> Unit = { _, _, done -> done() },
    holidays: List<DpeHolidayEntry> = emptyList(),
    onSaveHolidayEntries: (List<DpeHolidayEntry>, () -> Unit) -> Unit = { _, done -> done() },
    onImportHolidaysText: (String, () -> Unit) -> Unit = { _, done -> done() },
    onImportHolidayFile: (Uri, () -> Unit) -> Unit = { _, done -> done() },
    onDeleteHolidayEntry: (String) -> Unit = {},
    onUpdateModuleControls: (ModuleControlSettings) -> Unit = {},
    masterServerOffsetMs: Long = 0L,
    masterSchoolRequests: List<MasterSchoolRequestRecord> = emptyList(),
    managedSchools: List<ManagedSchoolRegistryEntry> = emptyList(),
    lastIssuedMasterPin: IssuedMasterPinPayload? = null,
    onIssueMasterOneTimePin: (MasterSchoolRequestRecord) -> Unit = {},
    onApproveMasterRequest: (MasterSchoolRequestRecord) -> Unit = {},
    onRejectMasterRequest: (MasterSchoolRequestRecord) -> Unit = {},
    onUpdateManagedSchoolStatus: (schoolId: String, newStatus: String) -> Unit = { _, _ -> },
    onSoftArchiveManagedSchool: (ManagedSchoolRegistryEntry) -> Unit = {},
    onHardPurgeDemoSchool: (ManagedSchoolRegistryEntry) -> Unit = {},
    onSyncKnownSchoolsToRegistry: () -> Unit = {},
    onIssueMasterPinForSchool: (ManagedSchoolRegistryEntry) -> Unit = {},
    onModifyManagedSchool: (
        schoolId: String,
        schoolName: String,
        schoolStatus: String,
        emisCode: String,
        upazilaDistrict: String,
        adminName: String,
        adminPhone: String,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, done -> done() },
    onSelfSoftArchiveSchool: (firstCred: String, secondCred: String, onDone: () -> Unit) -> Unit = { _, _, _ -> },
    onSelfDeleteSchool: (firstCred: String, secondCred: String, onDone: () -> Unit) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    if (!isAdmin) return

    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    val isBn = currentLanguage == AppLanguage.BN
    val clipboard = LocalClipboardManager.current

    val isMasterSchool = SchoolDefaults.isMasterSchool(schoolId)
    var editSchoolCode by remember(schoolId, workspace?.displaySchoolCode) {
        mutableStateOf(
            workspace?.effectiveDisplaySchoolCode()
                ?: if (isMasterSchool) SchoolDefaults.SCHOOL_CODE else schoolId
        )
    }
    var schoolName by remember(schoolId) { mutableStateOf(workspace?.schoolName ?: "") }
    var emisCode by remember(schoolId) {
        mutableStateOf(
            workspace?.effectiveEmisCode()
                ?: if (isMasterSchool) SchoolDefaults.EMIS_CODE else ""
        )
    }
    var upazilaDistrict by remember(schoolId) { mutableStateOf(workspace?.upazilaDistrict ?: "") }
    var defaultYear by remember(schoolId) { mutableIntStateOf((workspace?.defaultAcademicYear ?: 2026L).toInt()) }
    var schoolPhotoRev by remember { mutableIntStateOf(0) }
    var migrateTargetCode by remember(schoolId) {
        mutableStateOf(if (isMasterSchool) SchoolDefaults.SCHOOL_CODE else schoolId)
    }
    var migrateTargetEmis by remember(schoolId) {
        mutableStateOf(if (isMasterSchool) SchoolDefaults.EMIS_CODE else workspace?.emisCode.orEmpty())
    }
    var migrateTargetName by remember(schoolId, workspace?.schoolName) {
        mutableStateOf(
            workspace?.schoolName?.ifBlank {
                if (isMasterSchool) SchoolDefaults.SCHOOL_NAME_EN else schoolId
            } ?: if (isMasterSchool) SchoolDefaults.SCHOOL_NAME_EN else schoolId
        )
    }
    var showDisplayCodeDialog by remember { mutableStateOf(false) }
    var showMigrateCodeDialog by remember { mutableStateOf(false) }
    var showPromoteDialog by remember { mutableStateOf(false) }
    var showExamSetupDialog by remember { mutableStateOf(false) }
    var showSelfDeleteSchoolDialog by remember { mutableStateOf(false) }
    var showPublishUpdateEditor by remember { mutableStateOf(false) }
    var draftUpdateVerCode by remember {
        mutableStateOf((workspace?.latestAppVersionCode?.takeIf { it > 0L } ?: BuildConfig.VERSION_CODE.toLong()).toString())
    }
    var draftUpdateVerName by remember {
        mutableStateOf(workspace?.latestAppVersionName?.ifBlank { BuildConfig.VERSION_NAME } ?: BuildConfig.VERSION_NAME)
    }
    var draftUpdateUrl by remember { mutableStateOf(workspace?.appUpdateUrl ?: "") }
    var draftUpdateNotes by remember { mutableStateOf(workspace?.appUpdateNotes ?: "") }

    var pendingAdminTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var adminConfirmPassword by remember { mutableStateOf("") }
    var adminTransferError by remember { mutableStateOf<String?>(null) }
    var showResetTeachersDialog by remember { mutableStateOf(false) }
    var showWebsitePromptDialog by remember { mutableStateOf(false) }
    var websitePromptCopied by remember { mutableStateOf(false) }
    var showDriveTroubleshoot by remember { mutableStateOf(false) }
    var showChangeAdminPinDialog by remember { mutableStateOf(false) }

    LaunchedEffect(workspace) {
        if (workspace != null) {
            editSchoolCode = workspace.effectiveDisplaySchoolCode()
            schoolName = workspace.schoolName
            emisCode = workspace.effectiveEmisCode()
            upazilaDistrict = workspace.upazilaDistrict
            defaultYear = workspace.defaultAcademicYear.toInt()
            if (workspace.latestAppVersionCode > 0L) {
                draftUpdateVerCode = workspace.latestAppVersionCode.toString()
            }
            if (workspace.latestAppVersionName.isNotBlank()) {
                draftUpdateVerName = workspace.latestAppVersionName
            }
            if (workspace.appUpdateUrl.isNotBlank()) {
                draftUpdateUrl = workspace.appUpdateUrl
            }
            if (workspace.appUpdateNotes.isNotBlank()) {
                draftUpdateNotes = workspace.appUpdateNotes
            }
        }
    }

    val examConfigs = remember(workspace?.examConfigs) {
        ExamDefaults.ensureThreeExams(workspace?.examConfigs.orEmpty())
    }
    val nowMs = remember(lastFullBackupAtMs, dismissedBackupReminderAtMs) { System.currentTimeMillis() }
    val isBackupOverdue = remember(lastFullBackupAtMs, dismissedBackupReminderAtMs, studentCount) {
        studentCount > 0 &&
            (lastFullBackupAtMs == 0L || (nowMs - lastFullBackupAtMs) > SEVEN_DAYS_MS) &&
            (dismissedBackupReminderAtMs == 0L || (nowMs - dismissedBackupReminderAtMs) > ONE_DAY_MS)
    }
    val lastBackupLabel = remember(lastFullBackupAtMs, isBn) {
        if (lastFullBackupAtMs <= 0L) {
            if (isBn) "এখনো কোনো পূর্ণ ব্যাকআপ নেওয়া হয়নি" else "No full backup recorded on this device yet"
        } else {
            val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
            if (isBn) "সর্বশেষ পূর্ণ ব্যাকআপ: ${fmt.format(Date(lastFullBackupAtMs))}"
            else "Last full backup: ${fmt.format(Date(lastFullBackupAtMs))}"
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 240.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (SchoolDefaults.isMasterSchool(schoolId)) {
                item(key = "master_school_control_plane") {
                    MasterSchoolControlPanel(
                        currentSchoolId = schoolId,
                        masterSchoolNameFallback = workspace?.schoolName.orEmpty(),
                        masterAdminNameFallback = workspace?.adminName.orEmpty(),
                        isAdmin = isAdmin,
                        isBangla = isBn,
                        isSaving = isSaving,
                        serverOffsetMs = masterServerOffsetMs,
                        requests = masterSchoolRequests,
                        managedSchools = managedSchools,
                        lastIssuedPin = lastIssuedMasterPin,
                        onIssueOneTimePin = onIssueMasterOneTimePin,
                        onApproveRequest = onApproveMasterRequest,
                        onIssuePinForSchool = onIssueMasterPinForSchool,
                        onRejectRequest = onRejectMasterRequest,
                        onUpdateSchoolStatus = onUpdateManagedSchoolStatus,
                        onVerifyMasterCredential = onVerifyAdminPassword,
                        onSoftArchiveSchool = onSoftArchiveManagedSchool,
                        onHardPurgeDemoSchool = onHardPurgeDemoSchool,
                        onSyncDirectory = onSyncKnownSchoolsToRegistry,
                        onModifySchool = onModifyManagedSchool
                    )
                }
            }

            // 0. 7-Day Full Backup Overdue Reminder Banner
            if (isBackupOverdue) {
                item(key = "admin_backup_reminder_banner") {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_backup_overdue_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Backup,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = if (isBn) {
                                        "৭ দিনের ব্যাকআপ রিমাইন্ডার"
                                    } else {
                                        "7-Day Full Backup Reminder"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismissBackupReminder,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = if (isBn) "রিমাইন্ডার বাদ দিন" else "Dismiss reminder",
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                            Text(
                                text = if (isBn) {
                                    "ডেটা সুরক্ষার জন্য প্রতি ৭ দিন পরপর সকল শিক্ষার্থীর প্রোফাইল, নম্বর, ছবি ও রুটিনের পূর্ণ Excel / JSON ব্যাকআপ নিন। ($lastBackupLabel)"
                                } else {
                                    "Create a complete Excel / JSON backup of all student profiles, marks, attendance logs, routines, and lesson plans every 7 days. ($lastBackupLabel)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Button(
                                onClick = onBackupExcelToDeviceOrDrive,
                                enabled = !isSaving && studentCount > 0,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_banner_backup_now_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (isBn) "এখনই পূর্ণ ব্যাকআপ নিন (Backup Now)" else "Backup Now (.xlsx)")
                            }
                        }
                    }
                }
            }

            // 1. Admin Control Hub (Approvals, Term Publish, Contacts/WhatsApp, Undo/Trash)
            item(key = "admin_control_hub_section") {
                AdminPanelSection(
                    workspace = workspace,
                    selectedYear = selectedYear,
                    allStudents = allStudents,
                    softDeletedStudents = softDeletedStudents,
                    auditLogs = auditLogs,
                    systemSnapshots = systemSnapshots,
                    isSaving = isSaving,
                    onOpenSubjectCustomizer = { showExamSetupDialog = true },
                    onApproveTeacher = onApproveTeacher,
                    onRejectTeacher = onRejectTeacher,
                    onUndoAuditLog = onUndoAuditLog,
                    onRollbackSnapshot = onRollbackSnapshot,
                    onRestoreSoftDeletedStudent = onRestoreSoftDeletedStudent,
                    onRestoreArchivedMarks = onRestoreArchivedMarks,
                    onAutoAssignStudentIds = onAutoAssignStudentIds,
                    onFullBackupExcel = onBackupExcelToDeviceOrDrive,
                    onToggleTermPublish = onToggleTermPublish,
                    guardianAccounts = guardianAccounts,
                    onApproveGuardian = onApproveGuardian,
                    onRejectGuardian = onRejectGuardian,
                    onDeleteGuardian = onDeleteGuardian,
                    pinAccounts = pinAccounts,
                    onApprovePinAccount = onApprovePinAccount,
                    onRejectPinAccount = onRejectPinAccount,
                    onDeletePinAccount = onDeletePinAccount,
                    yearArchiveEvaluation = yearArchiveEvaluation,
                    onToggleArchiveYearLock = onToggleArchiveYearLock,
                    hasAdminPasswordSet = hasAdminPasswordSet,
                    onVerifyAdminPassword = onVerifyAdminPassword,
                    onForceLogoutPinAccount = onForceLogoutPinAccount,
                    onSaveClassWhatsAppGroupLink = onSaveClassWhatsAppGroupLink,
                    localUndoSnapshot = localUndoSnapshot,
                    onRollbackLocalUndo = onRollbackLocalUndo,
                    onAddTeacherWithPin = onAddTeacherWithPin,
                    onDeleteTeacherWithVerify = onDeleteTeacherWithVerify,
                    holidays = holidays,
                    onSaveHolidayEntries = onSaveHolidayEntries,
                    onImportHolidaysText = onImportHolidaysText,
                    onImportHolidayFile = onImportHolidayFile,
                    onDeleteHolidayEntry = onDeleteHolidayEntry
                )
            }

            // 1B. Module & Teacher Input Controls Sub-Panel (persistent Firestore-synced On/Off switches)
            item(key = "admin_module_teacher_controls") {
                val controls = workspace?.moduleControlSettings() ?: ModuleControlSettings()
                ModuleAndTeacherControlsCard(
                    controls = controls,
                    isSaving = isSaving,
                    isBn = isBn,
                    onUpdateControls = onUpdateModuleControls
                )
            }

            // 2. Display School Code / EMIS, Connected Teachers & Admin PIN
            item(key = "admin_school_code_teachers") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val canonicalIdNow = workspace?.canonicalSchoolId()?.ifBlank { schoolId } ?: schoolId
                        val emisNow = (workspace?.effectiveEmisCode()
                            ?: if (isMasterSchool) SchoolDefaults.EMIS_CODE else "").ifBlank { "—" }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (isBn) "বিদ্যালয় কোড / স্কুল আইডি" else "School ID / Code",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = canonicalIdNow,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "EMIS: $emisNow",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME} • Build ${BuildConfig.BUILD_TIMESTAMP}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = { showDisplayCodeDialog = true },
                            enabled = !isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_quick_edit_school_id_emis_button")
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBn) "স্কুলের নাম ও EMIS সেট করুন" else "Set School Name & EMIS")
                        }

                        val teachers = workspace?.teachers.orEmpty()
                        if (teachers.isNotEmpty()) {
                            HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isBn) "যুক্ত শিক্ষকবৃন্দ (${teachers.size})" else "Connected Teachers (${teachers.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (onResetTeachersPanel != null && teachers.size > 1) {
                                    TextButton(onClick = { showResetTeachersDialog = true }) {
                                        Icon(Icons.Rounded.PersonRemove, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Reset List", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }

                            teachers.forEach { member ->
                                val memberIsAdmin = member.role == TeacherRoles.ADMIN || member.deviceId == workspace?.adminDeviceId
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
                                            imageVector = Icons.Rounded.AdminPanelSettings,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = if (memberIsAdmin) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = if (member.deviceId == deviceId) "${member.name} (You)" else member.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (memberIsAdmin) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                    if (memberIsAdmin) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "School Admin",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    } else {
                                        TextButton(
                                            onClick = {
                                                adminConfirmPassword = ""
                                                adminTransferError = null
                                                pendingAdminTarget = member.deviceId to member.name
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Transfer Admin")
                                        }
                                    }
                                }
                            }
                        }

                        if (onUpdateMyAdminPin != null) {
                            OutlinedButton(
                                onClick = { showChangeAdminPinDialog = true },
                                enabled = !isSaving,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_update_my_admin_pin_button")
                            ) {
                                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (isBn) "অ্যাডমিন পিন পরিবর্তন করুন" else "Update My Admin PIN")
                            }
                        }
                    }
                }
            }

            // 3. Complete Full-Profile Backup & Restore (Excel .xlsx & Full JSON)
            item(key = "admin_backup_restore_card") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isBn) "সম্পূর্ণ ব্যাকআপ ও পুনরুদ্ধার (Excel & JSON)" else "Complete Backup & Restore (Excel & JSON)",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isBn) {
                                "সকল শিক্ষার্থীর প্রোফাইল, NID/BRN, উপবৃত্তি MFS, পরীক্ষার নম্বর, উপস্থিতি লগ, প্রতিভা/আগ্রহ, রুটিন ও পাঠ পরিকল্পনা (.xlsx এবং .json) সংরক্ষণ ও রিস্টোর করুন।"
                            } else {
                                "Export or restore every student field, NID/BRN, stipend MFS, marksheets, attendance logs, talents, routines & lesson plans as .xlsx or .json."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = lastBackupLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isBn) {
                                        "মডিউলার ৪-পার্ট Excel ব্যাকআপ (Student ID সংযুক্ত • Zero Base64)"
                                    } else {
                                        "4-Part Modular Excel Backup (Student ID Linked • Zero Base64)"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (isBn) {
                                        "মেমোরি ক্র্যাশ (OOM) রোধে ছবি Base64 হিসেবে নয়, সরাসরি Google Drive লিংকে সংরক্ষিত হয়। প্রতিটি শিটের কলাম A হলো Student ID।"
                                    } else {
                                        "Prevents OOM crashes by exporting Drive URLs instead of Base64 images. Column A in every student sheet is Student ID for relational sync."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = onBackupModule1Profiles,
                                        enabled = studentCount > 0 && !isSaving,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("settings_backup_mod1_profiles")
                                    ) {
                                        Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (isBn) "১. প্রোফাইল" else "1. Profiles",
                                            maxLines = 1
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = onBackupModule2Photos,
                                        enabled = studentCount > 0 && !isSaving,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("settings_backup_mod2_photos")
                                    ) {
                                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (isBn) "২. ছবির লিংক" else "2. Photo Links",
                                            maxLines = 1
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = onBackupModule3Exams,
                                        enabled = studentCount > 0 && !isSaving,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("settings_backup_mod3_exams")
                                    ) {
                                        Icon(Icons.Rounded.Grade, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (isBn) "৩. পরীক্ষার নম্বর" else "3. Exam Marks",
                                            maxLines = 1
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = onBackupModule4Office,
                                        enabled = !isSaving,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("settings_backup_mod4_office")
                                    ) {
                                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (isBn) "৪. অফিস ও উপস্থিতি" else "4. Office & Att.",
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onBackupExcelToDeviceOrDrive,
                                    enabled = studentCount > 0 && !isSaving,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("settings_backup_device_excel_button")
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("All-in-One (.xlsx)", maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = onBackupJsonToDevice,
                                    enabled = studentCount > 0 && !isSaving,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("settings_backup_json_button")
                                ) {
                                    Icon(Icons.Rounded.DataObject, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Full JSON (.json)", maxLines = 1)
                                }
                            }
                        } else {
                            Button(
                                onClick = onBackupExcelToDeviceOrDrive,
                                enabled = studentCount > 0 && !isSaving,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_backup_device_excel_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (isBn) "সমন্বিত Excel (.xlsx) ব্যাকআপ সেভ" else "Save All-in-One Excel (.xlsx)")
                            }
                            FilledTonalButton(
                                onClick = onBackupJsonToDevice,
                                enabled = studentCount > 0 && !isSaving,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_backup_json_button")
                            ) {
                                Icon(Icons.Rounded.DataObject, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (isBn) "পূর্ণ JSON (.json) স্ন্যাপশট সেভ" else "Save Full JSON (.json) Snapshot")
                            }
                        }

                        FilledTonalButton(
                            onClick = onBackupExcelToCloudShare,
                            enabled = studentCount > 0 && !isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_backup_cloud_drive_button")
                        ) {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBn) "Google Drive / শেয়ার করুন" else "Upload Backup to Google Drive / Cloud")
                        }

                        OutlinedButton(
                            onClick = onRestoreMultipleFromDevice,
                            enabled = !isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_restore_excel_button")
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isBn) {
                                    "স্মার্ট রিস্টোর (১টি বা একাধিক Excel / JSON)"
                                } else {
                                    "Smart Restore (1 or Multiple Excel / JSON Files)"
                                }
                            )
                        }

                        TextButton(
                            onClick = onMigrateLegacyData,
                            enabled = !isSaving,
                            modifier = Modifier.testTag("settings_migrate_legacy_button")
                        ) {
                            Text("Import Earlier App Version (v1.0) Data into School $schoolId")
                        }
                    }
                }
            }

            // 4. Google Drive Photo Sync
            item(key = "admin_google_drive_sync") {
                val activeDriveEmail = driveConnectedEmail.ifBlank { workspace?.driveOwnerEmail.orEmpty() }
                val isLinked = driveConnectedEmail.isNotBlank() || !workspace?.drivePhotoFolderId.isNullOrBlank()
                val displayEmail = activeDriveEmail.ifBlank { SchoolDefaults.DRIVE_PHOTO_OWNER_EMAIL }
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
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
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Google Drive Photo Sync", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Surface(
                                color = if (isLinked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (isLinked) "LINKED" else "CONNECT",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLinked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Drive Account: $displayEmail",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Synced ($selectedYear): $syncedPhotoCount • Pending Local: $pendingLocalPhotoCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (!lastDriveError.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                                    Text(
                                        text = lastDriveError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = onClearDriveError, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss Drive error")
                                    }
                                }
                            }
                        }

                        if (driveTestStatus != null && driveTestStatus.ok) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = "${driveTestStatus.message} ${driveTestStatus.storageSummary}",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }

                        if (photoSyncProgress.isSyncing && photoSyncProgress.total > 0) {
                            LinearProgressIndicator(
                                progress = {
                                    (photoSyncProgress.processed.toFloat() / photoSyncProgress.total.coerceAtLeast(1).toFloat())
                                        .coerceIn(0f, 1f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }

                        OutlinedButton(
                            onClick = onConnectOrSwitchDrive,
                            enabled = !isSaving && !photoSyncProgress.isSyncing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_connect_drive_button")
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (activeDriveEmail.isNotBlank()) "Switch Google Drive Account" else "Connect Google Drive Account")
                        }
                        Button(
                            onClick = onSyncAllPhotosToDrive,
                            enabled = studentCount > 0 && !isSaving && !photoSyncProgress.isSyncing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_sync_all_photos_drive_button")
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                when {
                                    photoSyncProgress.isSyncing -> "Syncing (${photoSyncProgress.processed}/${photoSyncProgress.total})..."
                                    pendingLocalPhotoCount > 0 -> "Sync $pendingLocalPhotoCount Existing Photo(s) to Drive"
                                    else -> "Sync All Existing Photos to Drive"
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onTestDriveConnection,
                                enabled = !isSaving && !photoSyncProgress.isSyncing && !isTestingDrive,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_test_drive_button")
                            ) {
                                if (isTestingDrive) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(if (isTestingDrive) "Testing..." else "Test Drive", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showDriveTroubleshoot = !showDriveTroubleshoot },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_drive_troubleshoot_button")
                            ) {
                                Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (showDriveTroubleshoot) "Hide Setup" else "Fix Access", maxLines = 1)
                            }
                        }
                        if (showDriveTroubleshoot) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Google Cloud Drive Access Checklist (Project: gen-lang-client-0998631791)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "1. Enable Google Drive API on project gen-lang-client-0998631791.\n2. Add authorized Gmail under OAuth Audience -> Test Users.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Subjects, Fields & Examination Marksheets
            item(key = "admin_subjects_marksheets") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isBn) "বিষয়, কাস্টম ফিল্ড ও মার্কশিট সেটআপ" else "Subjects, Fields & Examination Marksheets",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "${subjects.size} subject(s) & $customFieldsCount flexible field(s) active.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onOpenFieldManager,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_open_schema_button")
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBn) "বিষয় ও ফিল্ড ব্যবস্থাপনা" else "Manage Subjects & Flexible Fields")
                        }
                        FilledTonalButton(
                            onClick = { showExamSetupDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_open_marksheet_setup_button")
                        ) {
                            Icon(Icons.Rounded.Grade, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBn) "পরীক্ষা ও পূর্ণমান কাস্টমাইজ করুন" else "Customize Exams & Subjects")
                        }
                    }
                }
            }

            // 6. Live Sync Diagnostics, Website Bridge & App Release Link Publisher
            item(key = "admin_website_sync_bridge") {
                val databaseId = remember(context) {
                    context.applicationContext.getString(R.string.firestore_database_id)
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Website & App Live Sync Bridge", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "Project: gen-lang-client-0998631791 • DB: $databaseId • School ID: $schoolId",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!lastSyncError.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Sync Error: $lastSyncError",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = onClearSyncError, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss sync error")
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                val promptText = onBuildWebsiteSyncPrompt(databaseId)
                                if (promptText.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(promptText))
                                }
                                onCopyWebsiteSyncPrompt(databaseId)
                                websitePromptCopied = true
                                Toast.makeText(context, "Website Creation & Sync Prompt copied!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_copy_website_sync_prompt_button")
                        ) {
                            Icon(
                                imageVector = if (websitePromptCopied) Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (websitePromptCopied) "Website Prompt Copied ✓" else "Copy Website Prompt")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onRunSyncDiagnostics,
                                enabled = !isCheckingSync && !isSaving,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_run_sync_check_button")
                            ) {
                                if (isCheckingSync) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(if (isCheckingSync) "Checking..." else "Check Live Sync", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showWebsitePromptDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_preview_website_prompt_button")
                            ) {
                                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("View Prompt", maxLines = 1)
                            }
                        }

                        if (syncDiagnostics != null) {
                            val diag = syncDiagnostics
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = diag.serverError ?: "School '${diag.activeRoomId}' ($selectedYear): Cache ${diag.cacheStudentCountYear} • Server ${diag.serverStudentCountYear ?: 0} • All Years ${diag.serverStudentCountAllYears ?: 0}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    diag.otherPopulatedRooms.forEach { other ->
                                        FilledTonalButton(
                                            onClick = { onMergeFromOtherRoom(other.roomId) },
                                            enabled = !isSaving,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                        ) {
                                            Text("Safely Merge '${other.roomId}' Into '${diag.activeRoomId}'")
                                        }
                                    }
                                }
                            }
                        }

                        TextButton(
                            onClick = { showPublishUpdateEditor = !showPublishUpdateEditor },
                            modifier = Modifier.testTag("settings_toggle_publish_update")
                        ) {
                            Text(
                                if (showPublishUpdateEditor) "Hide App Release Link Settings"
                                else "Configure School App Update Link (Admin)"
                            )
                        }

                        if (showPublishUpdateEditor) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = draftUpdateVerCode,
                                        onValueChange = { draftUpdateVerCode = it.filter { c -> c.isDigit() } },
                                        label = { Text("Version Code") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = draftUpdateVerName,
                                        onValueChange = { draftUpdateVerName = it },
                                        label = { Text("Version Name") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                OutlinedTextField(
                                    value = draftUpdateUrl,
                                    onValueChange = { draftUpdateUrl = it },
                                    label = { Text("Website / APK Update URL (https://...)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = draftUpdateNotes,
                                    onValueChange = { draftUpdateNotes = it },
                                    label = { Text("Release Notes (Optional)") },
                                    maxLines = 2,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                FilledTonalButton(
                                    onClick = {
                                        val code = (draftUpdateVerCode.toLongOrNull() ?: BuildConfig.VERSION_CODE.toLong())
                                            .coerceIn(1L, 999999L)
                                        onSaveAppUpdateMetadata(
                                            code,
                                            draftUpdateVerName,
                                            UpdateLinkHelper.normalizeWebUrl(draftUpdateUrl),
                                            draftUpdateNotes
                                        ) {
                                            showPublishUpdateEditor = false
                                        }
                                    },
                                    enabled = !isSaving && UpdateLinkHelper.normalizeWebUrl(draftUpdateUrl).isNotBlank(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("settings_publish_update_button")
                                ) {
                                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save Release Link for Teachers")
                                }
                            }
                        }
                    }
                }
            }

            // 7. School Details
            item(key = "admin_school_details") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("School Details", style = MaterialTheme.typography.titleLarge)
                        OutlinedTextField(
                            value = schoolName,
                            onValueChange = { schoolName = it },
                            label = { Text("Government Primary School Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_school_name")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = workspace?.canonicalSchoolId()?.ifBlank { schoolId } ?: schoolId,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("School ID / Code") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_school_code")
                            )
                            OutlinedTextField(
                                value = emisCode,
                                onValueChange = { emisCode = it },
                                label = { Text("EMIS Code") },
                                singleLine = true,
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                        OutlinedTextField(
                            value = upazilaDistrict,
                            onValueChange = { upazilaDistrict = it },
                            label = { Text("Upazila & District") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Default Calendar Year", style = MaterialTheme.typography.labelLarge)
                        YearSwitcherRow(selectedYear = defaultYear, onYearSelected = { defaultYear = it })
                        Button(
                            onClick = {
                                onUpdateSchoolDetails(
                                    schoolName,
                                    emisCode,
                                    upazilaDistrict,
                                    defaultYear.toLong(),
                                    workspace?.canonicalSchoolId()?.ifBlank { schoolId } ?: schoolId
                                )
                            },
                            enabled = !isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_save_profile_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Save School Details")
                        }
                    }
                }
            }

            // 8. Local School Photograph
            item(key = "admin_school_photo") {
                val schoolPhotoPicker = rememberCameraOrGalleryPhotoPicker { encoded ->
                    LocalPhotoStore.saveSchoolPhotoBase64(context, schoolId, encoded)
                    schoolPhotoRev++
                    Toast.makeText(context, "School photograph saved on this phone.", Toast.LENGTH_SHORT).show()
                }
                val localSchoolBitmap = remember(schoolId, schoolPhotoRev) {
                    LocalPhotoStore.loadSchoolPhotoBitmap(context, schoolId)
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("School Photograph (Phone Storage Only)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (localSchoolBitmap != null) {
                            Image(
                                bitmap = localSchoolBitmap,
                                contentDescription = "Local school photograph",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = schoolPhotoPicker.launchCamera,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_school_photo_camera")
                            ) {
                                Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Camera", maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = schoolPhotoPicker.launchGallery,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_school_photo_gallery")
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Gallery", maxLines = 1)
                            }
                            if (localSchoolBitmap != null) {
                                OutlinedButton(
                                    onClick = {
                                        LocalPhotoStore.deleteSchoolPhoto(context, schoolId)
                                        schoolPhotoRev++
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove school photo")
                                }
                            }
                        }
                    }
                }
            }

            // 9. Workspace Copy & Annual Register Promotion Tools
            item(key = "admin_annual_register_tools") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Annual Register & Workspace Tools ($selectedYear)",
                            style = MaterialTheme.typography.titleLarge
                        )
                        FilledTonalButton(
                            onClick = onExportReport,
                            enabled = studentCount > 0,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_export_report_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Export / Share $selectedYear ($studentCount Students)")
                        }
                        FilledTonalButton(
                            onClick = onOpenPromotionManager,
                            enabled = studentCount > 0,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_promotion_rolls_button")
                        ) {
                            Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Manage Promotion & Roll Positions")
                        }
                        OutlinedButton(
                            onClick = { showPromoteDialog = true },
                            enabled = studentCount > 0 && selectedYear < 2030,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_promote_year_button")
                        ) {
                            Icon(Icons.Rounded.Upgrade, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Year-End Promotion (31 Dec -> ${selectedYear + 1})")
                        }
                        OutlinedButton(
                            onClick = { showMigrateCodeDialog = true },
                            enabled = !isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_migrate_school_code_button")
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Workspace to New Server ID")
                        }
                    }
                }
            }

            // 10. Non-Master School ONLY: 3-Step Delete School Danger Zone (completely hidden for Master School 139783)
            if (!SchoolDefaults.isMasterSchool(schoolId)) {
                item(key = "non_master_delete_school_section") {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("non_master_delete_school_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = if (isBn) "স্কুল মুছে ফেলুন (Danger Zone)" else "Delete School (Danger Zone)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Text(
                                text = if (isBn) {
                                    "এটি শুধুমাত্র এই স্কুলের (${schoolId}) অ্যাকাউন্ট ও রেকর্ড আর্কাইভ বা স্থায়ীভাবে মুছে ফেলবে। মাস্টার স্কুল বা অন্য কোনো স্কুলে কোনো প্রভাব পড়বে না। ৩-ধাপের যাচাইকরণ বাধ্যতামূলক।"
                                } else {
                                    "Removes ONLY this school's ($schoolId) account and records. Master school and other schools remain completely unaffected. 3-step verification is required."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                enabled = !isSaving,
                                onClick = { showSelfDeleteSchoolDialog = true },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("self_delete_school_button")
                            ) {
                                Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (isBn) "এই স্কুলটি মুছে ফেলুন (৩-ধাপ)" else "Delete School (3-Step Guard)"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSelfDeleteSchoolDialog && !SchoolDefaults.isMasterSchool(schoolId)) {
        val selfEntry = remember(schoolId, workspace?.schoolName, workspace?.emisCode, workspace?.upazilaDistrict, workspace?.adminName, workspace?.schoolStatus) {
            ManagedSchoolRegistryEntry(
                schoolId = schoolId,
                displaySchoolCode = workspace?.effectiveDisplaySchoolCode() ?: schoolId,
                schoolName = workspace?.schoolName?.ifBlank { schoolId } ?: schoolId,
                emisCode = workspace?.emisCode.orEmpty(),
                upazilaDistrict = workspace?.upazilaDistrict.orEmpty(),
                adminName = workspace?.adminName.orEmpty(),
                schoolStatus = workspace?.normalizedSchoolStatus() ?: SchoolStatusValues.ACTIVE,
                isMasterSchool = false
            )
        }
        ThreeStepSchoolDeleteDialog(
            school = selfEntry,
            isBangla = isBn,
            isSelfSchoolDelete = true,
            onVerifyMasterCredential = onVerifyAdminPassword,
            onDismiss = { showSelfDeleteSchoolDialog = false },
            onSoftArchive = {},
            onConfirmHardPurge = {},
            onSoftArchiveWithCredentials = { cred1, cred2 ->
                showSelfDeleteSchoolDialog = false
                onSelfSoftArchiveSchool(cred1, cred2) {}
            },
            onConfirmHardPurgeWithCredentials = { cred1, cred2 ->
                showSelfDeleteSchoolDialog = false
                onSelfDeleteSchool(cred1, cred2) {}
            }
        )
    }

    pendingAdminTarget?.let { (targetDeviceId, targetName) ->
        AlertDialog(
            onDismissRequest = { pendingAdminTarget = null },
            title = { Text("Transfer Admin Role?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("You are transferring School Admin control to $targetName. You will become a regular Teacher user.")
                    OutlinedTextField(
                        value = adminConfirmPassword,
                        onValueChange = {
                            adminConfirmPassword = it
                            adminTransferError = null
                        },
                        label = { Text("Enter Your Admin PIN / Password to Confirm") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        isError = adminTransferError != null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    adminTransferError?.let { err ->
                        Text(text = err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            adminConfirmPassword.length < 4 -> {
                                adminTransferError = "Enter your PIN / password (at least 4 characters) to confirm."
                            }
                            onVerifyAdminPassword != null && !onVerifyAdminPassword(adminConfirmPassword) -> {
                                adminTransferError = "Incorrect Admin PIN / password."
                            }
                            else -> {
                                pendingAdminTarget = null
                                onTransferAdmin(targetDeviceId, targetName)
                            }
                        }
                    }
                ) { Text("Confirm Transfer") }
            },
            dismissButton = {
                TextButton(onClick = { pendingAdminTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (showResetTeachersDialog) {
        AlertDialog(
            onDismissRequest = { showResetTeachersDialog = false },
            title = { Text("Reset Teachers List?") },
            text = { Text("Removes duplicate/old teacher accounts while keeping Admin and preserving 100% of data.") },
            confirmButton = {
                Button(onClick = { showResetTeachersDialog = false; onResetTeachersPanel?.invoke() }) {
                    Text("Reset Teachers")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetTeachersDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showExamSetupDialog) {
        MarksheetCustomizerDialog(
            examConfigs = examConfigs,
            defaultClassScope = "Class 1",
            schoolSubjects = subjects,
            allStudents = allStudents,
            isAdmin = isAdmin,
            isSaving = isSaving,
            onDismiss = { showExamSetupDialog = false },
            onSave = { nextConfigs ->
                onSaveExamConfigs(nextConfigs) { showExamSetupDialog = false }
            },
            onRegainUnlinkedMarksToSubject = onRegainUnlinkedMarksToSubject
        )
    }

    if (showPromoteDialog) {
        AlertDialog(
            onDismissRequest = { showPromoteDialog = false },
            title = { Text("End-of-Year Promotion ($selectedYear -> ${selectedYear + 1})?") },
            text = {
                Text("Applies year-end promotion into ${selectedYear + 1} while preserving fixed student IDs & photos.")
            },
            confirmButton = {
                TextButton(onClick = { showPromoteDialog = false; onPromoteToNextYear(selectedYear + 1) }) {
                    Text("Run Promotion")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPromoteDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showMigrateCodeDialog) {
        AlertDialog(
            onDismissRequest = { showMigrateCodeDialog = false },
            title = { Text("Copy Workspace to Server ID") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = migrateTargetCode,
                        onValueChange = { migrateTargetCode = it.uppercase() },
                        label = { Text("Target School Code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = migrateTargetEmis,
                        onValueChange = { migrateTargetEmis = it },
                        label = { Text("EMIS Code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = migrateTargetName,
                        onValueChange = { migrateTargetName = it },
                        label = { Text("School Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMigrateCodeDialog = false
                        onMigrateSchoolCode(migrateTargetCode.trim(), migrateTargetEmis.trim(), migrateTargetName.trim())
                    },
                    enabled = migrateTargetCode.trim().length >= 2 && !isSaving
                ) { Text("Copy Safely") }
            },
            dismissButton = {
                TextButton(onClick = { showMigrateCodeDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDisplayCodeDialog) {
        val canonicalId = workspace?.canonicalSchoolId()?.ifBlank { schoolId } ?: schoolId
        var nextEmis by remember(schoolId, workspace?.emisCode) {
            mutableStateOf(
                workspace?.effectiveEmisCode()
                    ?: if (isMasterSchool) SchoolDefaults.EMIS_CODE else ""
            )
        }
        var nextName by remember(schoolId, workspace?.schoolName) {
            mutableStateOf(
                workspace?.schoolName?.ifBlank {
                    if (isMasterSchool) SchoolDefaults.SCHOOL_NAME_EN else schoolId
                } ?: if (isMasterSchool) SchoolDefaults.SCHOOL_NAME_EN else schoolId
            )
        }
        val emisError = if (!isMasterSchool) {
            SchoolDefaults.validateNonMasterIdentity(
                schoolId = canonicalId,
                displayCode = canonicalId,
                emisCode = nextEmis
            )
        } else null
        AlertDialog(
            onDismissRequest = { showDisplayCodeDialog = false },
            icon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) },
            title = { Text("Edit School Name & EMIS", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = canonicalId,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("School ID / Code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = nextEmis,
                        onValueChange = { nextEmis = it },
                        label = { Text("EMIS Code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = nextName,
                        onValueChange = { nextName = it },
                        label = { Text("School Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!emisError.isNullOrBlank()) {
                        Text(
                            text = emisError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDisplayCodeDialog = false
                        onUpdateDisplayCodeAndEmis(
                            canonicalId,
                            nextEmis.trim(),
                            nextName.trim()
                        )
                    },
                    enabled = emisError == null && !isSaving
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showDisplayCodeDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showWebsitePromptDialog) {
        val dbIdForPrompt = remember(context) {
            context.applicationContext.getString(R.string.firestore_database_id)
        }
        val fullPrompt = remember(showWebsitePromptDialog, workspace, schoolId, dbIdForPrompt) {
            onBuildWebsiteSyncPrompt(dbIdForPrompt)
        }
        AlertDialog(
            onDismissRequest = { showWebsitePromptDialog = false },
            icon = { Icon(Icons.Rounded.Public, contentDescription = null) },
            title = { Text("Website Creation & Sync Prompt", fontWeight = FontWeight.Bold) },
            text = {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 340.dp)
                ) {
                    SelectionContainer {
                        Text(
                            text = fullPrompt,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (fullPrompt.isNotBlank()) clipboard.setText(AnnotatedString(fullPrompt))
                        onCopyWebsiteSyncPrompt(dbIdForPrompt)
                        websitePromptCopied = true
                        Toast.makeText(context, "Website Creation & Sync Prompt copied!", Toast.LENGTH_SHORT).show()
                        showWebsitePromptDialog = false
                    },
                    modifier = Modifier.testTag("dialog_copy_website_prompt_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Prompt")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWebsitePromptDialog = false }) { Text("Close") }
            }
        )
    }

    if (showChangeAdminPinDialog && onUpdateMyAdminPin != null) {
        var currentPinDraft by remember { mutableStateOf("") }
        var newPinDraft by remember { mutableStateOf("") }
        var showNewPin by remember { mutableStateOf(false) }
        var pinDialogError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { if (!isSaving) showChangeAdminPinDialog = false },
            icon = { Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(if (isBn) "অ্যাডমিন পিন পরিবর্তন করুন" else "Update Primary Admin PIN", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = currentPinDraft,
                        onValueChange = { currentPinDraft = it; pinDialogError = null },
                        label = { Text(if (isBn) "বর্তমান অ্যাডমিন পিন / পাসওয়ার্ড" else "Current Admin PIN / Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_change_pin_current_input")
                    )
                    OutlinedTextField(
                        value = newPinDraft,
                        onValueChange = { raw -> newPinDraft = raw.filter { it.isDigit() }.take(6); pinDialogError = null },
                        label = { Text(if (isBn) "নতুন ৪–৬ সংখ্যার পিন" else "New 4–6 Digit PIN") },
                        singleLine = true,
                        visualTransformation = if (showNewPin) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        trailingIcon = {
                            IconButton(onClick = { showNewPin = !showNewPin }, modifier = Modifier.size(48.dp)) {
                                Icon(
                                    imageVector = if (showNewPin) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showNewPin) "Hide PIN" else "Show PIN"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_change_pin_new_input")
                    )
                    pinDialogError?.let { err ->
                        Text(text = err, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            onVerifyAdminPassword != null && !onVerifyAdminPassword(currentPinDraft) -> {
                                pinDialogError = if (isBn) "বর্তমান পিন / পাসওয়ার্ড সঠিক নয়।" else "Current Admin PIN / password is incorrect."
                            }
                            !PinSecurityHelper.isValidPin(newPinDraft) -> {
                                pinDialogError = if (isBn) "নতুন পিন ৪ থেকে ৬ ডিজিটের সংখ্যা হতে হবে।" else "New PIN must be 4 to 6 numeric digits."
                            }
                            else -> {
                                onUpdateMyAdminPin(newPinDraft.trim()) { showChangeAdminPinDialog = false }
                            }
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier.testTag("admin_change_pin_confirm_button")
                ) { Text(if (isBn) "পিন আপডেট করুন" else "Update PIN") }
            },
            dismissButton = {
                TextButton(onClick = { showChangeAdminPinDialog = false }, enabled = !isSaving) {
                    Text(strings.cancelButton)
                }
            }
        )
    }
}

@Composable
private fun ModuleAndTeacherControlsCard(
    controls: ModuleControlSettings,
    isSaving: Boolean,
    isBn: Boolean,
    onUpdateControls: (ModuleControlSettings) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_module_teacher_controls_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(38.dp)
                ) {
                    androidx.compose.foundation.layout.Box(
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "মডিউল ও শিক্ষক ইনপুট নিয়ন্ত্রণ (Module & Teacher Controls)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBn) {
                            "স্কুলের মডিউল ও শিক্ষকদের ইনপুট অনুমতি লাইভ অন/অফ করুন। অ্যাডমিনের দৈনিক হাজিরা ইনপুট সর্বদা সক্রিয় থাকে।"
                        } else {
                            "Live persistent toggles for module access & teacher data entry. Daily Attendance Input remains permanently active for Admin."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isBn) {
                            "দৈনিক হাজিরা খাতা (Daily Attendance Input): অ্যাডমিনের জন্য সর্বদা চালু"
                        } else {
                            "Daily Attendance Input: Permanently Active for Admin"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            HorizontalDivider()

            ModuleControlToggleRow(
                title = if (isBn) "শিক্ষক তথ্য ইনপুট অনুমতি (Teacher Data Input Permission)" else "Teacher Data Input Permission",
                subtitle = if (isBn) {
                    "বন্ধ থাকলে শিক্ষকরা শুধু দেখতে পারবেন (Read-Only)। চালু করলে অনুমোদিত শিক্ষকরা নম্বর, হাজিরা ও শিক্ষার্থী প্রোফাইল এডিট করতে পারবেন (অ্যাডমিন প্যানেল সর্বদা গোপন থাকবে)।"
                } else {
                    "OFF (default) = Teachers 100% Read-Only. ON = Approved Teachers can edit marks, attendance & student profiles (Admin Panel stays hidden)."
                },
                checked = controls.teacherDataInputEnabled,
                enabled = !isSaving,
                testTag = "switch_teacher_data_input",
                onCheckedChange = { checked ->
                    onUpdateControls(controls.copy(teacherDataInputEnabled = checked))
                }
            )

            HorizontalDivider()

            ModuleControlToggleRow(
                title = if (isBn) "পরীক্ষার নম্বর ও ব্যাচ এন্ট্রি (Exam Marks & Batch Entry)" else "Exam Marks & Batch Entry",
                subtitle = if (isBn) {
                    "বন্ধ থাকলে নম্বর ও ব্যাচ মার্কস এডিট লক থাকবে; মার্কশিট ও ক্লাস রেজাল্ট শুধু পড়া যাবে।"
                } else {
                    "ON (default). OFF locks marks & batch marks input while keeping read-only marksheets & results viewable."
                },
                checked = controls.examMarksBatchEntryEnabled,
                enabled = !isSaving,
                testTag = "switch_exam_marks_batch",
                onCheckedChange = { checked ->
                    onUpdateControls(controls.copy(examMarksBatchEntryEnabled = checked))
                }
            )

            HorizontalDivider()

            ModuleControlToggleRow(
                title = if (isBn) "সরকারি পোর্টাল এডিট (Govt. Portals Edit: উপবৃত্তি/কাব/বৃত্তি)" else "Govt. Portals Edit (Stipend/Scout/Scholarship)",
                subtitle = if (isBn) {
                    "বন্ধ থাকলে Quick Fill, জমা বাটন, বৃত্তি নির্বাচন/ইমপোর্ট ও কাস্টম পোর্টাল এডিট বন্ধ থাকবে; তালিকা ও এক্সপোর্ট সচল থাকবে।"
                } else {
                    "ON (default). OFF locks Quick Fill, Submitted toggles, Scholarship edits/import & threshold/portal edits while keeping lists & exports active."
                },
                checked = controls.govtPortalsEditEnabled,
                enabled = !isSaving,
                testTag = "switch_govt_portals_edit",
                onCheckedChange = { checked ->
                    onUpdateControls(controls.copy(govtPortalsEditEnabled = checked))
                }
            )

            HorizontalDivider()

            ModuleControlToggleRow(
                title = if (isBn) "অফলাইন ডকুমেন্ট স্ক্যানার (Offline Document Scanner)" else "Offline Document Scanner",
                subtitle = if (isBn) {
                    "বন্ধ থাকলে শিক্ষার্থী প্রোফাইল এডিটরের স্ক্যানার বাটন লুকানো থাকবে এবং র‍্যাম সাশ্রয় হবে।"
                } else {
                    "ON (default). OFF hides the built-in scanner button inside student profiles."
                },
                checked = controls.offlineDocScannerEnabled,
                enabled = !isSaving,
                testTag = "switch_offline_doc_scanner",
                onCheckedChange = { checked ->
                    onUpdateControls(controls.copy(offlineDocScannerEnabled = checked))
                }
            )

            HorizontalDivider()

            ModuleControlToggleRow(
                title = if (isBn) "শ্রেণি উন্নীতকরণ ও বাল্ক টুলস (Class Promotion & Bulk Tools)" else "Class Promotion & Bulk Tools",
                subtitle = if (isBn) {
                    "বন্ধ থাকলে রোল ও প্রমোশন ম্যানেজার, অটো মেধাক্রম এবং বার্ষিক প্রমোশন লক থাকবে।"
                } else {
                    "ON (default). OFF locks Promotion & Roll Manager, auto-merit, save batch, and year rollover."
                },
                checked = controls.classPromotionBulkToolsEnabled,
                enabled = !isSaving,
                testTag = "switch_class_promotion_tools",
                onCheckedChange = { checked ->
                    onUpdateControls(controls.copy(classPromotionBulkToolsEnabled = checked))
                }
            )
        }
    }
}

@Composable
private fun ModuleControlToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(testTag)
        )
    }
}

