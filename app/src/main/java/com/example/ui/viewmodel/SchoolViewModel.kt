package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.drive.DriveConnectionTestResult
import com.example.data.drive.DrivePhotoUploadResult
import com.example.data.drive.GoogleDrivePhotoService
import com.example.data.firebase.IssuedMasterPinPayload
import com.example.data.firebase.SchoolRepository
import com.example.data.firebase.SyncDiagnosticsReport
import com.example.data.firebase.YearStudentsPartition
import com.example.data.local.AppPreferences
import com.example.data.model.AcademicYearArchivePolicy
import com.example.data.model.ManagedSchoolRegistryEntry
import com.example.data.model.MasterSchoolRequestRecord
import com.example.data.model.SchoolStatusValues
import com.example.data.model.AttendanceLog
import com.example.data.model.AuditActionTypes
import com.example.data.model.AuditLogEntry
import com.example.data.model.BatchDraftCodec
import com.example.data.model.YearArchiveEvaluation
import com.example.data.model.ChangeEntityTypes
import com.example.data.model.ChangeStatuses
import com.example.data.model.ClassLevels
import com.example.data.model.CustomFieldDef
import com.example.data.model.CustomGovtPortal
import com.example.data.model.DailyDiaryFilterHelper
import com.example.data.model.DailyDiaryRecord
import com.example.data.model.DailyDiaryRoles
import com.example.data.model.DpeHolidayEntry
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamResultCalculator
import com.example.data.model.ExamTermConfig
import com.example.data.model.GovtPortalHelper
import com.example.data.model.GuardianAccountMember
import com.example.data.model.GuidanceSources
import com.example.data.model.HolidayCalendarEvaluator
import com.example.data.model.LessonPlanRecord
import com.example.data.model.MarkValidation
import com.example.data.model.MarksheetSubjectSpec
import com.example.data.model.ModuleControlSettings
import com.example.data.model.NotificationCategories
import com.example.data.model.NotificationRecipientRoles
import com.example.data.model.ParentNotice
import com.example.data.model.PendingChangeRequest
import com.example.data.model.PendingPayloadCodec
import com.example.data.model.PersistentUndoCodec
import com.example.data.model.PersistentUndoPayload
import com.example.data.model.PersistentUndoStudentState
import com.example.data.model.PinAccountRecord
import com.example.data.model.PinAccountRoles
import com.example.data.model.PinRequestTypes
import com.example.data.model.PinSecurityHelper
import com.example.data.model.SchoolChatMessage
import com.example.data.model.SchoolLifePhotoRecord
import com.example.data.model.SchoolOpenStatus
import com.example.data.model.SchoolRoutineDoc
import com.example.data.model.SchoolTeacherMember
import com.example.data.model.SchoolWorkspace
import com.example.data.model.SmartNotificationItem
import com.example.data.model.SmartRoutineDefaults
import com.example.data.model.StudentGuidanceGenerator
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.data.model.SubjectFieldDef
import com.example.data.model.SystemSnapshotEntry
import com.example.data.model.TeacherApprovalStatuses
import com.example.data.model.TeacherLeaveProxyRecord
import com.example.data.model.TeacherProfile
import com.example.data.model.TeacherRoles
import com.example.data.model.SchoolDefaults
import com.example.data.model.WriteVersionGuard
import com.example.data.model.generateShortId
import com.example.data.model.normalizeSchoolId
import org.json.JSONArray
import org.json.JSONObject
import com.example.util.LocalPhotoStore
import com.example.util.NetworkMonitor
import com.example.util.NotificationSoundPlayer
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class RegisterQuickFilter(val label: String) {
    ALL("All Students"),
    MISSING_PHONE("Missing Phone"),
    PROMOTED("Promoted"),
    WITH_NOTES("Has Notes")
}

enum class FieldFilterMatchMode(val labelEn: String, val labelBn: String) {
    ABLE("Able / Yes", "পারে / হ্যাঁ"),
    NOT_ABLE("Not Able / Needs Help", "পারে না / অনুশীলন প্রয়োজন")
}

data class RegisterFieldFilter(
    val sourceKind: String, // "SUBJECT" or "CUSTOM"
    val parentId: String,   // subjectId or customFieldId
    val fieldId: String,    // subjectFieldId or customFieldId
    val displayLabel: String,
    val fieldType: String,
    val maxMarks: Long = 100L,
    val matchMode: FieldFilterMatchMode = FieldFilterMatchMode.ABLE
) {
    fun uniqueKey(): String = "$sourceKind|$parentId|$fieldId"
}

data class DashboardSummary(
    val totalStudents: Int = 0,
    val averageAttendancePct: Int = 0,
    val averageCompletenessPct: Int = 0,
    val averagePerformancePct: Int = 0,
    val subjectsCount: Int = 0,
    val customFieldsCount: Int = 0,
    val pendingChangesCount: Int = 0,
    val pendingGuardianCount: Int = 0,
    val classCounts: Map<String, Int> = emptyMap(),
    val classAvgCompleteness: Map<String, Int> = emptyMap()
) {
    fun totalPendingApprovalsCount(): Int = pendingChangesCount + pendingGuardianCount
}

class SchoolViewModel(
    private val repository: SchoolRepository,
    val schoolId: String,
    val deviceId: String,
    val teacherName: String,
    val teacherPhone: String = "",
    initialYear: Int = 2026,
    appContext: Context? = null
) : ViewModel() {

    private val storedAppContext: Context? = appContext?.applicationContext

    private val _selectedYear = MutableStateFlow(initialYear)
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedClassFilter = MutableStateFlow<String?>(null)
    val selectedClassFilter: StateFlow<String?> = _selectedClassFilter.asStateFlow()

    private val _quickFilter = MutableStateFlow(RegisterQuickFilter.ALL)
    val quickFilter: StateFlow<RegisterQuickFilter> = _quickFilter.asStateFlow()

    private val _fieldFilter = MutableStateFlow<RegisterFieldFilter?>(null)
    val fieldFilter: StateFlow<RegisterFieldFilter?> = _fieldFilter.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _lastSyncError = MutableStateFlow<String?>(null)
    val lastSyncError: StateFlow<String?> = _lastSyncError.asStateFlow()

    private val _syncDiagnostics = MutableStateFlow<SyncDiagnosticsReport?>(null)
    val syncDiagnostics: StateFlow<SyncDiagnosticsReport?> = _syncDiagnostics.asStateFlow()

    private val _isCheckingSync = MutableStateFlow(false)
    val isCheckingSync: StateFlow<Boolean> = _isCheckingSync.asStateFlow()

    data class PhotoSyncProgress(
        val isSyncing: Boolean = false,
        val processed: Int = 0,
        val total: Int = 0,
        val uploaded: Int = 0,
        val skipped: Int = 0,
        val failed: Int = 0
    )

    private val _photoSyncProgress = MutableStateFlow(PhotoSyncProgress())
    val photoSyncProgress: StateFlow<PhotoSyncProgress> = _photoSyncProgress.asStateFlow()

    private val _lastDriveError = MutableStateFlow<String?>(null)
    val lastDriveError: StateFlow<String?> = _lastDriveError.asStateFlow()

    private val _driveTestStatus = MutableStateFlow<DriveConnectionTestResult?>(null)
    val driveTestStatus: StateFlow<DriveConnectionTestResult?> = _driveTestStatus.asStateFlow()

    val isOnlineState: StateFlow<Boolean> = if (appContext != null) {
        NetworkMonitor.observeIsOnline(appContext.applicationContext)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = NetworkMonitor.isCurrentlyOnline(appContext.applicationContext)
            )
    } else {
        flowOf(true).stateIn(viewModelScope, SharingStarted.Eagerly, true)
    }

    val hasPendingSyncState: StateFlow<Boolean> = repository.observeHasPendingSync(schoolId)
        .catch { emit(false) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = false
        )

    private fun <T> Flow<T>.toUiStateFlow(
        tagMsg: String,
        initial: UiState<T> = UiState.Loading
    ): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, tagMsg, rootError)
                emit(UiState.Error(rootError.message ?: tagMsg))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = initial
            )

    val schoolWorkspaceState: StateFlow<UiState<SchoolWorkspace?>> =
        repository.observeSchoolWorkspace(schoolId)
            .toUiStateFlow("Failed to load school workspace")

    private val _localCustomDropdownOptions = MutableStateFlow(
        storedAppContext?.let { AppPreferences.loadCustomDropdownOptions(it, schoolId) }.orEmpty()
    )

    val customDropdownOptionsState: StateFlow<Map<String, List<String>>> =
        combine(schoolWorkspaceState, _localCustomDropdownOptions) { wsState, localMap ->
            val remoteMap = (wsState as? UiState.Success)?.data?.customDropdownOptions.orEmpty()
            val allKeys = (localMap.keys + remoteMap.keys).distinct()
            val merged = linkedMapOf<String, List<String>>()
            allKeys.forEach { key ->
                val list = (remoteMap[key].orEmpty() + localMap[key].orEmpty())
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinctBy { it.lowercase() }
                if (list.isNotEmpty()) merged[key] = list
            }
            if (remoteMap.isNotEmpty()) {
                storedAppContext?.let { ctx ->
                    AppPreferences.saveCustomDropdownOptions(ctx, schoolId, merged)
                }
            }
            merged
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = _localCustomDropdownOptions.value
        )

    private val _localCustomPortals = MutableStateFlow(
        storedAppContext?.let { AppPreferences.loadCustomGovtPortals(it, schoolId) }.orEmpty()
    )

    val customGovtPortalsState: StateFlow<List<CustomGovtPortal>> =
        combine(schoolWorkspaceState, _localCustomPortals) { wsState, localList ->
            val wsData = (wsState as? UiState.Success)?.data
            val resolved = if (wsData != null) {
                val merged = (wsData.customGovtPortals + localList)
                    .filter { it.name.isNotBlank() && CustomGovtPortal.sanitizePortalUrl(it.url).isNotBlank() }
                    .distinctBy { it.id.ifBlank { it.url.lowercase() } }
                if (wsData.customGovtPortals.isNotEmpty()) {
                    storedAppContext?.let { ctx ->
                        AppPreferences.saveCustomGovtPortals(ctx, schoolId, wsData.customGovtPortals)
                    }
                    wsData.customGovtPortals
                } else {
                    merged
                }
            } else {
                localList
            }
            resolved
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = _localCustomPortals.value
        )

    private val initialCachedIsAdmin: Boolean = storedAppContext?.let { ctx ->
        AppPreferences.loadCachedIsAdmin(ctx, schoolId, teacherPhone)
    } ?: false

    val isAdminState: StateFlow<Boolean> = schoolWorkspaceState
        .map { state ->
            when (state) {
                is UiState.Success -> {
                    val ws = state.data
                    if (ws != null) {
                        val resolved = ws.isTeacherAdmin(deviceId, teacherPhone)
                        storedAppContext?.let { ctx ->
                            AppPreferences.saveCachedRoleMetadata(
                                context = ctx,
                                schoolId = schoolId,
                                phone = teacherPhone,
                                isAdmin = resolved
                            )
                        }
                        resolved
                    } else {
                        storedAppContext?.let { ctx ->
                            AppPreferences.loadCachedIsAdmin(ctx, schoolId, teacherPhone)
                        } ?: initialCachedIsAdmin
                    }
                }
                else -> {
                    storedAppContext?.let { ctx ->
                        AppPreferences.loadCachedIsAdmin(ctx, schoolId, teacherPhone)
                    } ?: initialCachedIsAdmin
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = initialCachedIsAdmin
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val yearStudentsPartitionState: StateFlow<UiState<YearStudentsPartition>> =
        _selectedYear.flatMapLatest { year ->
            repository.observeStudentsPartitioned(schoolId, year)
        }.toUiStateFlow("Failed to load student register")

    private data class MarksDeltaQueueJob(
        val studentId: String,
        val uniqueStudentId: String,
        val academicYear: Long,
        val marksDelta: Map<String, String>,
        val archivedMarksDelta: Map<String, String>,
        val actorName: String,
        val timestampMs: Long
    )

    private val _optimisticStudentOverrides = MutableStateFlow<Map<String, StudentRecord>>(emptyMap())
    private val pendingMarksDeltaMap = linkedMapOf<String, MarksDeltaQueueJob>()
    private val marksQueueLock = Any()
    private val fastTrackMarksChannel = Channel<MarksDeltaQueueJob>(capacity = Channel.UNLIMITED)

    private val _isAnalyticsTabActive = MutableStateFlow(false)
    fun setAnalyticsTabActive(active: Boolean) {
        _isAnalyticsTabActive.value = active
    }

    val studentsState: StateFlow<UiState<List<StudentRecord>>> =
        combine(yearStudentsPartitionState, _optimisticStudentOverrides) { state, overrides ->
            when (state) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> UiState.Error(state.message)
                is UiState.Success -> {
                    if (overrides.isEmpty()) {
                        UiState.Success(state.data.activeStudents)
                    } else {
                        val patched = state.data.activeStudents.map { stu ->
                            overrides[stu.id]?.takeIf { it.academicYear == stu.academicYear } ?: stu
                        }
                        UiState.Success(patched)
                    }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val allYearsStudentsState: StateFlow<List<StudentRecord>> =
        yearStudentsPartitionState
            .map { state -> (state as? UiState.Success)?.data?.allYearsActiveStudents ?: emptyList() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val yearArchiveEvaluation: StateFlow<YearArchiveEvaluation> = combine(
        _selectedYear,
        schoolWorkspaceState
    ) { year, wsState ->
        val ws = (wsState as? UiState.Success)?.data
        AcademicYearArchivePolicy.evaluate(
            academicYear = year,
            unlockedArchiveYears = ws?.unlockedArchiveYears.orEmpty()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AcademicYearArchivePolicy.evaluate(_selectedYear.value)
    )

    fun evaluateArchiveLockForYear(year: Int): YearArchiveEvaluation {
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data
        return AcademicYearArchivePolicy.evaluate(
            academicYear = year,
            unlockedArchiveYears = ws?.unlockedArchiveYears.orEmpty()
        )
    }

    val isClientOutdatedState: StateFlow<Boolean> = schoolWorkspaceState
        .map { state ->
            val ws = (state as? UiState.Success)?.data
            WriteVersionGuard.isClientOutdated(ws)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val moduleControlSettingsState: StateFlow<ModuleControlSettings> = schoolWorkspaceState
        .map { state ->
            (state as? UiState.Success)?.data?.moduleControlSettings() ?: ModuleControlSettings()
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ModuleControlSettings())

    val canInputDataState: StateFlow<Boolean> = combine(
        isAdminState,
        schoolWorkspaceState,
        isClientOutdatedState
    ) { isAdmin, wsState, isOutdated ->
        if (isOutdated) {
            false
        } else if (isAdmin) {
            true
        } else {
            val ws = (wsState as? UiState.Success)?.data
            val member = ws?.findTeacher(deviceId, teacherPhone)
            val isApprovedTeacher = member != null &&
                member.normalizedApprovalStatus() == TeacherApprovalStatuses.APPROVED
            isApprovedTeacher && ws?.teacherDataInputEnabled == true
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, initialCachedIsAdmin)

    private fun requireAdminWriteAccess(): Boolean {
        if (isClientOutdatedState.value) {
            _feedbackMessage.value = "অনুগ্রহ করে অ্যাপটি আপডেট করুন / Please update to the latest version before making changes."
            return false
        }
        if (!isAdminState.value) {
            _feedbackMessage.value = "শুধুমাত্র অ্যাডমিন তথ্য পরিবর্তন করতে পারবেন (Read-Only Mode)।"
            return false
        }
        return true
    }

    private fun requireDataInputAccess(): Boolean {
        if (isClientOutdatedState.value) {
            _feedbackMessage.value = "অনুগ্রহ করে অ্যাপটি আপডেট করুন / Please update to the latest version before making changes."
            return false
        }
        val activeStatus = (schoolWorkspaceState.value as? UiState.Success)?.data?.normalizedSchoolStatus()
        if (!isMasterSchoolSession && activeStatus != null && SchoolStatusValues.isLoginBlocked(activeStatus)) {
            _feedbackMessage.value = "এই স্কুলটি বর্তমানে অনুমোদিত বা সক্রিয় নয় (${SchoolStatusValues.displayLabel(activeStatus, isBangla = true)}) — লাইভ নম্বর এন্ট্রি বন্ধ আছে।"
            return false
        }
        if (!canInputDataState.value) {
            _feedbackMessage.value = "শুধুমাত্র অ্যাডমিন বা অনুমোদিত শিক্ষক (অনুমতি চালু থাকলে) তথ্য পরিবর্তন করতে পারবেন (Read-Only Mode)।"
            return false
        }
        return true
    }

    private fun requireDiaryWriteAccess(): Boolean {
        if (isClientOutdatedState.value) {
            _feedbackMessage.value = "অনুগ্রহ করে অ্যাপটি আপডেট করুন / Please update to the latest version before making changes."
            return false
        }
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data
        val activeStatus = ws?.normalizedSchoolStatus()
        if (!isMasterSchoolSession && activeStatus != null && SchoolStatusValues.isLoginBlocked(activeStatus)) {
            _feedbackMessage.value = "এই স্কুলটি বর্তমানে অনুমোদিত বা সক্রিয় নয় (${SchoolStatusValues.displayLabel(activeStatus, isBangla = true)}) — ডায়েরি পাঠানো বন্ধ আছে।"
            return false
        }
        if (isAdminState.value) return true
        val member = ws?.findTeacher(deviceId, teacherPhone)
        val isApprovedMember = member != null &&
            member.normalizedApprovalStatus() == TeacherApprovalStatuses.APPROVED
        if (!isApprovedMember) {
            _feedbackMessage.value = "শুধুমাত্র এই স্কুলের অ্যাডমিন বা অনুমোদিত শিক্ষক ডায়েরি পাঠাতে পারবেন।"
            return false
        }
        return true
    }

    private fun currentDiaryActorUid(): String =
        runCatching { Firebase.auth.currentUser?.uid.orEmpty() }.getOrDefault("")

    private fun currentDiaryActorRole(): String =
        if (isAdminState.value) DailyDiaryRoles.ADMIN else DailyDiaryRoles.TEACHER

    fun toggleArchiveYearAdminLock(year: Int, unlock: Boolean) {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.setArchiveYearAdminUnlock(schoolId, year, unlock)
            _isSaving.value = false
            res.onSuccess {
                _feedbackMessage.value = if (unlock) {
                    "Temporarily unlocked $year archive for Admin corrections."
                } else {
                    "Re-locked $year archived marks safely."
                }
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not update archive lock."
            }
        }
    }

    fun saveClassWhatsAppGroupLink(classKey: String, inviteUrl: String) {
        if (!requireAdminWriteAccess()) return
        val cleanInput = inviteUrl.trim()
        val normalized = if (cleanInput.isBlank()) {
            ""
        } else {
            com.example.messaging.ContactsAndGroupHelper.normalizeWhatsAppInviteUrl(cleanInput)
        }
        if (cleanInput.isNotBlank() && normalized.isBlank()) {
            _feedbackMessage.value = "Enter a valid WhatsApp invite link (e.g. https://chat.whatsapp.com/...)."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveClassWhatsAppGroupLink(schoolId, classKey, normalized)
            _isSaving.value = false
            res.onSuccess {
                _feedbackMessage.value = if (normalized.isBlank()) {
                    "Cleared WhatsApp group link for $classKey."
                } else {
                    "Saved WhatsApp group link for $classKey."
                }
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not save WhatsApp group link."
            }
        }
    }

    fun historyForStudent(student: StudentRecord): List<StudentRecord> {
        val pool = allYearsStudentsState.value
        if (pool.isEmpty()) return listOf(student)
        return pool.filter { cand ->
            val uidMatch = student.uniqueStudentId.isNotBlank() &&
                cand.uniqueStudentId.equals(student.uniqueStudentId, ignoreCase = true)
            val fallbackMatch = student.uniqueStudentId.isBlank() &&
                cand.primaryName().equals(student.primaryName(), ignoreCase = true) &&
                cand.fatherNameEn.equals(student.fatherNameEn, ignoreCase = true) &&
                cand.dateOfBirth.trim() == student.dateOfBirth.trim()
            uidMatch || fallbackMatch
        }.sortedBy { it.academicYear }
    }

    val subjectsState: StateFlow<UiState<List<SubjectDefinition>>> =
        repository.observeSubjects(schoolId)
            .toUiStateFlow("Failed to load subjects")

    val customFieldsState: StateFlow<UiState<List<CustomFieldDef>>> =
        repository.observeCustomFields(schoolId)
            .toUiStateFlow("Failed to load flexible category fields")

    @OptIn(ExperimentalCoroutinesApi::class)
    val attendanceLogsState: StateFlow<UiState<List<AttendanceLog>>> =
        _selectedYear.flatMapLatest { year ->
            repository.observeAttendanceLogs(schoolId, year)
        }.toUiStateFlow("Failed to load class attendance sheets")

    val pendingChangesState: StateFlow<UiState<List<PendingChangeRequest>>> =
        repository.observePendingChanges(schoolId)
            .toUiStateFlow("Failed to load pending approvals")

    val guardianAccountsState: StateFlow<UiState<List<GuardianAccountMember>>> =
        repository.observeGuardianAccounts(schoolId)
            .toUiStateFlow("Failed to load guardian accounts")

    val pinAccountsState: StateFlow<UiState<List<PinAccountRecord>>> =
        repository.observePinAccounts(schoolId)
            .toUiStateFlow("Failed to load PIN accounts")

    val parentNoticesState: StateFlow<UiState<List<ParentNotice>>> =
        repository.observeParentNotices(schoolId)
            .toUiStateFlow("Failed to load parent notices")

    val messagesState: StateFlow<UiState<List<SchoolChatMessage>>> =
        repository.observeSchoolMessages(schoolId)
            .toUiStateFlow("Failed to load teachers chat")

    val softDeletedStudentsState: StateFlow<List<StudentRecord>> =
        yearStudentsPartitionState
            .map { state -> (state as? UiState.Success)?.data?.softDeletedStudents ?: emptyList() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val auditLogsState: StateFlow<List<AuditLogEntry>> =
        repository.observeAuditLogs(schoolId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val systemSnapshotsState: StateFlow<List<SystemSnapshotEntry>> =
        repository.observeSystemSnapshots(schoolId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val routinesState: StateFlow<List<SchoolRoutineDoc>> =
        repository.observeRoutines(schoolId)
            .map { saved -> SmartRoutineDefaults.mergedAllClassRoutines(saved, schoolId) }
            .catch { emit(SmartRoutineDefaults.mergedAllClassRoutines(emptyList(), schoolId)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = SmartRoutineDefaults.mergedAllClassRoutines(emptyList(), schoolId)
            )

    val lessonPlansState: StateFlow<List<LessonPlanRecord>> =
        repository.observeLessonPlans(schoolId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val holidayCalendarState: StateFlow<List<DpeHolidayEntry>> =
        repository.observeHolidayCalendar(schoolId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val todaySchoolStatusState: StateFlow<SchoolOpenStatus> = holidayCalendarState
        .map { holidays ->
            HolidayCalendarEvaluator.evaluateDate(HolidayCalendarEvaluator.todayDhakaIso(), holidays)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = HolidayCalendarEvaluator.evaluateDate(HolidayCalendarEvaluator.todayDhakaIso(), emptyList())
        )

    val teacherLeavesState: StateFlow<List<TeacherLeaveProxyRecord>> =
        repository.observeTeacherLeaves(schoolId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val schoolLifePhotosState: StateFlow<List<SchoolLifePhotoRecord>> =
        repository.observeSchoolLifePhotos(schoolId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val dailyDiariesState: StateFlow<List<DailyDiaryRecord>> =
        repository.observeDailyDiaries(schoolId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    private val _readNoticeIds = MutableStateFlow(
        storedAppContext?.let { AppPreferences.loadReadNoticeIds(it, "${schoolId}_$teacherPhone") } ?: emptySet()
    )
    val readNoticeIdsState: StateFlow<Set<String>> = _readNoticeIds.asStateFlow()

    val unreadNoticesCountState: StateFlow<Int> = combine(
        parentNoticesState,
        _readNoticeIds
    ) { noticeState, readIds ->
        val notices = (noticeState as? UiState.Success)?.data.orEmpty()
        val nowMs = System.currentTimeMillis()
        notices.count { notice ->
            notice.id.isNotBlank() &&
                com.example.data.model.NoticeBoardFilterHelper.isVisibleForTeacherOrAdmin(notice, nowMs) &&
                notice.id !in readIds &&
                "notice_${notice.id}" !in readIds
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private val _localUndoSnapshot = MutableStateFlow(
        storedAppContext?.let { ctx ->
            AppPreferences.loadLastUndoSnapshotJson(ctx, schoolId)
        }?.let { PersistentUndoCodec.decode(it) }
    )
    val localUndoSnapshotState: StateFlow<PersistentUndoPayload?> = _localUndoSnapshot.asStateFlow()

    private val notificationScopeKey: String =
        "${normalizeSchoolId(schoolId)}_${PinSecurityHelper.canonicalPhoneDigits(teacherPhone).ifBlank { deviceId }}"

    private val _readNotificationIds = MutableStateFlow(
        storedAppContext?.let { AppPreferences.loadReadNotificationIds(it, notificationScopeKey) } ?: emptySet()
    )
    val readNotificationIdsState: StateFlow<Set<String>> = _readNotificationIds.asStateFlow()

    val isMasterSchoolSession: Boolean = SchoolDefaults.isMasterSchool(schoolId)

    val scopedNotificationsState: StateFlow<List<SmartNotificationItem>> = combine(
        repository.observeNotifications(schoolId).catch { emit(emptyList()) },
        isAdminState
    ) { allItems, adminFlag ->
        allItems.filter {
            it.matchesTeacherOrAdmin(
                isAdmin = adminFlag,
                isMasterSchool = isMasterSchoolSession,
                activeSchoolId = schoolId
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _masterServerOffsetMs = MutableStateFlow(0L)
    val masterServerOffsetMsState: StateFlow<Long> = _masterServerOffsetMs.asStateFlow()

    private val _lastIssuedMasterPin = MutableStateFlow<IssuedMasterPinPayload?>(null)
    val lastIssuedMasterPinState: StateFlow<IssuedMasterPinPayload?> = _lastIssuedMasterPin.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val masterSchoolRequestsState: StateFlow<List<MasterSchoolRequestRecord>> =
        if (isMasterSchoolSession) {
            isAdminState.flatMapLatest { adminFlag ->
                if (adminFlag) repository.observeMasterSchoolRequests() else flowOf(emptyList())
            }.catch { emit(emptyList()) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())
        } else {
            MutableStateFlow<List<MasterSchoolRequestRecord>>(emptyList()).asStateFlow()
        }

    private val cachedManagedSchoolsSeed: List<ManagedSchoolRegistryEntry> =
        if (isMasterSchoolSession) {
            storedAppContext?.let { AppPreferences.loadCachedManagedSchools(it) }.orEmpty()
        } else emptyList()

    @OptIn(ExperimentalCoroutinesApi::class)
    val managedSchoolsState: StateFlow<List<ManagedSchoolRegistryEntry>> =
        if (isMasterSchoolSession) {
            isAdminState.flatMapLatest { adminFlag ->
                if (!adminFlag) {
                    flowOf(emptyList())
                } else {
                    repository.observeManagedSchools().map { liveList ->
                        val merged = buildList {
                            addAll(liveList)
                            if (liveList.isEmpty()) addAll(cachedManagedSchoolsSeed)
                        }.sortedWith(
                            compareByDescending<ManagedSchoolRegistryEntry> { it.isProtectedMaster() }
                                .thenByDescending { it.updatedAtMs }
                                .thenBy { it.schoolName.lowercase() }
                        ).distinctBy { normalizeSchoolId(it.schoolId) }
                        if (liveList.isNotEmpty()) {
                            storedAppContext?.let { ctx ->
                                AppPreferences.saveCachedManagedSchools(ctx, merged)
                            }
                        }
                        merged
                    }
                }
            }.catch { emit(cachedManagedSchoolsSeed) }
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    cachedManagedSchoolsSeed
                )
        } else {
            MutableStateFlow<List<ManagedSchoolRegistryEntry>>(emptyList()).asStateFlow()
        }

    val unreadNotificationsCountState: StateFlow<Int> = combine(
        scopedNotificationsState,
        _readNotificationIds
    ) { items, readIds ->
        items.count { it.id.isNotBlank() && it.id !in readIds }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private val _latestIncomingNotificationBanner = MutableStateFlow<SmartNotificationItem?>(null)
    val latestIncomingNotificationBanner: StateFlow<SmartNotificationItem?> =
        _latestIncomingNotificationBanner.asStateFlow()

    private val seenLiveNotificationIds = mutableSetOf<String>()
    private var notificationStreamPrimed = false

    init {
        viewModelScope.launch {
            scopedNotificationsState.collect { items ->
                val ids = items.mapNotNull { it.id.takeIf(String::isNotBlank) }
                if (!notificationStreamPrimed) {
                    if (ids.isNotEmpty()) {
                        seenLiveNotificationIds.addAll(ids)
                        notificationStreamPrimed = true
                    } else {
                        notificationStreamPrimed = true
                    }
                    return@collect
                }
                val readSet = _readNotificationIds.value
                val newlyArrived = items.firstOrNull { item ->
                    item.id.isNotBlank() &&
                        item.id !in seenLiveNotificationIds &&
                        item.id !in readSet
                }
                seenLiveNotificationIds.addAll(ids)
                if (newlyArrived != null) {
                    _latestIncomingNotificationBanner.value = newlyArrived
                    NotificationSoundPlayer.playGentleChime()
                }
            }
        }

        // Load any persisted offline marks delta jobs and run dedicated high-priority fast-track consumer
        restorePendingMarksDeltaQueue()
        viewModelScope.launch(Dispatchers.IO) {
            for (job in fastTrackMarksChannel) {
                processMarksDeltaJob(job)
            }
        }
        viewModelScope.launch {
            var wasOnline = isOnlineState.value
            isOnlineState.collect { online ->
                if (online && !wasOnline) {
                    flushPendingMarksDeltaQueue()
                }
                wasOnline = online
            }
        }
        viewModelScope.launch {
            if (isMasterSchoolSession) {
                _masterServerOffsetMs.value = repository.syncServerTimeOffsetMs()
            }
            var masterSeeded = false
            var nonMasterRegistrySynced = false
            schoolWorkspaceState.collect { wsState ->
                val ws = (wsState as? UiState.Success)?.data ?: return@collect
                if (isMasterSchoolSession && !masterSeeded && isAdminState.value) {
                    masterSeeded = true
                    repository.ensureMasterSchoolRegistrySeeded(ws)
                } else if (!isMasterSchoolSession && !nonMasterRegistrySynced) {
                    nonMasterRegistrySynced = true
                    repository.syncRegistryMetadataFromWorkspace(ws)
                }
            }
        }
    }

    private fun persistPendingMarksDeltaQueueLocked() {
        val ctx = storedAppContext ?: return
        if (pendingMarksDeltaMap.isEmpty()) {
            AppPreferences.clearPendingMarksDeltaQueueJson(ctx, schoolId)
            return
        }
        val arr = JSONArray()
        pendingMarksDeltaMap.values.forEach { job ->
            val obj = JSONObject()
            obj.put("studentId", job.studentId)
            obj.put("uniqueStudentId", job.uniqueStudentId)
            obj.put("academicYear", job.academicYear)
            obj.put("actorName", job.actorName)
            obj.put("timestampMs", job.timestampMs)
            obj.put("marksDelta", JSONObject(job.marksDelta))
            obj.put("archivedMarksDelta", JSONObject(job.archivedMarksDelta))
            arr.put(obj)
        }
        AppPreferences.savePendingMarksDeltaQueueJson(ctx, schoolId, arr.toString())
    }

    private fun restorePendingMarksDeltaQueue() {
        val ctx = storedAppContext ?: return
        val raw = AppPreferences.loadPendingMarksDeltaQueueJson(ctx, schoolId)
        if (raw.isBlank()) return
        val restored = runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val stuId = obj.optString("studentId").trim()
                    if (stuId.isBlank()) continue
                    val marksObj = obj.optJSONObject("marksDelta") ?: JSONObject()
                    val marksMap = buildMap {
                        marksObj.keys().forEach { k -> put(k, marksObj.optString(k)) }
                    }
                    val archObj = obj.optJSONObject("archivedMarksDelta") ?: JSONObject()
                    val archMap = buildMap {
                        archObj.keys().forEach { k -> put(k, archObj.optString(k)) }
                    }
                    if (marksMap.isNotEmpty() || archMap.isNotEmpty()) {
                        add(
                            MarksDeltaQueueJob(
                                studentId = stuId,
                                uniqueStudentId = obj.optString("uniqueStudentId"),
                                academicYear = obj.optLong("academicYear", _selectedYear.value.toLong()),
                                marksDelta = marksMap,
                                archivedMarksDelta = archMap,
                                actorName = obj.optString("actorName", activeActorName()),
                                timestampMs = obj.optLong("timestampMs", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
        if (restored.isEmpty()) return
        synchronized(marksQueueLock) {
            restored.forEach { pendingMarksDeltaMap[it.studentId] = it }
        }
        flushPendingMarksDeltaQueue()
    }

    private fun flushPendingMarksDeltaQueue() {
        val snapshot = synchronized(marksQueueLock) { pendingMarksDeltaMap.values.toList() }
        snapshot.forEach { fastTrackMarksChannel.trySend(it) }
    }

    private suspend fun processMarksDeltaJob(incoming: MarksDeltaQueueJob) {
        val latest = synchronized(marksQueueLock) { pendingMarksDeltaMap[incoming.studentId] } ?: return
        val res = repository.patchStudentMarksDeltaDirect(
            schoolId = schoolId,
            studentId = latest.studentId,
            uniqueStudentId = latest.uniqueStudentId,
            academicYear = latest.academicYear,
            marksDelta = latest.marksDelta,
            archivedMarksDelta = latest.archivedMarksDelta,
            actorName = latest.actorName
        )
        res.onSuccess {
            val shouldClearOverride = synchronized(marksQueueLock) {
                val cur = pendingMarksDeltaMap[latest.studentId]
                if (cur != null && cur.timestampMs <= latest.timestampMs) {
                    pendingMarksDeltaMap.remove(latest.studentId)
                    persistPendingMarksDeltaQueueLocked()
                    true
                } else {
                    false
                }
            }
            if (shouldClearOverride) {
                _optimisticStudentOverrides.value = _optimisticStudentOverrides.value - latest.studentId
            }
            _lastSyncError.value = null
        }.onFailure { err ->
            // Keep persisted delta + optimistic UI override so offline/reconnect flush retries safely
            _lastSyncError.value = err.message ?: "Marks queued offline for sync."
        }
    }

    val currentTeacherMemberState: StateFlow<SchoolTeacherMember?> = schoolWorkspaceState
        .map { state ->
            val ws = (state as? UiState.Success)?.data
            ws?.findTeacher(deviceId, teacherPhone)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val isCurrentTeacherPendingApproval: StateFlow<Boolean> = combine(
        schoolWorkspaceState,
        isAdminState,
        currentTeacherMemberState
    ) { wsState, adminFlag, member ->
        val ws = (wsState as? UiState.Success)?.data ?: return@combine false
        if (adminFlag || ws.teachersPanelVersion < 2L || member == null) return@combine false
        member.normalizedApprovalStatus() != TeacherApprovalStatuses.APPROVED
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val filteredStudents: StateFlow<List<StudentRecord>> = combine(
        studentsState,
        _searchQuery,
        _selectedClassFilter,
        _quickFilter,
        _fieldFilter
    ) { state, query, classFilter, quick, fieldFilter ->
        val list = (state as? UiState.Success)?.data ?: emptyList()
        val rawQ = query.trim()
        val q = rawQ.lowercase()
        val fullPathMatch = Regex("""^(\d{1,2})/(\d{1,4})$""").matchEntire(rawQ)
        val classOnlyPathMatch = Regex("""^(\d{1,2})/$""").matchEntire(rawQ)

        list.filter { student ->
            val matchesClass = classFilter == null || student.classLevel == classFilter
            val matchesQuick = when (quick) {
                RegisterQuickFilter.ALL -> true
                RegisterQuickFilter.MISSING_PHONE -> student.guardianPhone.isBlank()
                RegisterQuickFilter.PROMOTED -> student.promotionStatus == "Promoted"
                RegisterQuickFilter.WITH_NOTES -> student.sectorCommentsCount() > 0
            }
            val matchesField = if (fieldFilter == null) {
                true
            } else {
                val rawVal = if (fieldFilter.sourceKind == "SUBJECT") {
                    student.subjectValue(fieldFilter.parentId, fieldFilter.fieldId).trim()
                } else {
                    student.customValue(fieldFilter.fieldId).trim()
                }
                val isAble = when (fieldFilter.fieldType) {
                    com.example.data.model.CustomFieldTypes.YES_NO ->
                        rawVal.equals("Yes", ignoreCase = true) || rawVal == "হ্যাঁ"
                    com.example.data.model.CustomFieldTypes.LEVEL ->
                        rawVal.equals("Mastered", ignoreCase = true) || rawVal.equals("Good", ignoreCase = true)
                    com.example.data.model.CustomFieldTypes.NUMBER -> {
                        val num = rawVal.toDoubleOrNull()
                        val passThreshold = (fieldFilter.maxMarks.coerceAtLeast(1L) * 0.4)
                        num != null && num >= passThreshold
                    }
                    else -> rawVal.isNotBlank() &&
                        !rawVal.equals("No", ignoreCase = true) &&
                        !rawVal.equals("Needs Help", ignoreCase = true) &&
                        !rawVal.equals("Unable", ignoreCase = true)
                }
                when (fieldFilter.matchMode) {
                    FieldFilterMatchMode.ABLE -> isAble
                    FieldFilterMatchMode.NOT_ABLE -> !isAble
                }
            }
            val matchesQuery = when {
                q.isBlank() -> true
                fullPathMatch != null -> {
                    val clsNum = fullPathMatch.groupValues[1].toIntOrNull()
                    val rollNum = fullPathMatch.groupValues[2].toIntOrNull()
                    val targetClass = when (clsNum) {
                        0 -> "Pre-Primary"
                        in 1..5 -> "Class $clsNum"
                        else -> null
                    }
                    val stuRollNum = student.rollSortKey()
                    val rollDigits = fullPathMatch.groupValues[2].trimStart('0').ifBlank { "0" }
                    val stuRollDigits = student.rollNumber.trim().trimStart('0').ifBlank { "0" }
                    (targetClass != null && student.classLevel == targetClass) &&
                        ((rollNum != null && stuRollNum == rollNum) || stuRollDigits == rollDigits)
                }
                classOnlyPathMatch != null -> {
                    val clsNum = classOnlyPathMatch.groupValues[1].toIntOrNull()
                    val targetClass = when (clsNum) {
                        0 -> "Pre-Primary"
                        in 1..5 -> "Class $clsNum"
                        else -> null
                    }
                    targetClass != null && student.classLevel == targetClass
                }
                else -> student.studentNameEn.lowercase().contains(q) ||
                    student.studentNameBn.lowercase().contains(q) ||
                    student.rollNumber.lowercase().contains(q) ||
                    student.fatherNameEn.lowercase().contains(q) ||
                    student.motherNameEn.lowercase().contains(q) ||
                    student.guardianPhone.lowercase().contains(q) ||
                    student.effectiveAddress().lowercase().contains(q)
            }
            matchesClass && matchesQuick && matchesField && matchesQuery
        }
    }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val pendingApprovalsCount: StateFlow<Int> = combine(
        isAdminState,
        pendingChangesState,
        guardianAccountsState,
        pinAccountsState
    ) { adminFlag, pendingState, gState, pinState ->
        if (!adminFlag) {
            0
        } else {
            val pendingCount = ((pendingState as? UiState.Success)?.data ?: emptyList())
                .count { it.status == ChangeStatuses.PENDING }
            val pinList = (pinState as? UiState.Success)?.data ?: emptyList()
            val pendingPinCount = pinList.count { it.normalizedStatus() == TeacherApprovalStatuses.PENDING }
            val pendingPinGuardianDigits = pinList
                .filter { it.normalizedRole() == PinAccountRoles.GUARDIAN && it.normalizedStatus() == TeacherApprovalStatuses.PENDING }
                .map { PinSecurityHelper.canonicalPhoneDigits(it.phoneNumber) }
                .toSet()
            val legacyPendingGuardianCount = ((gState as? UiState.Success)?.data ?: emptyList())
                .count {
                    it.normalizedApprovalStatus() == TeacherApprovalStatuses.PENDING &&
                        PinSecurityHelper.canonicalPhoneDigits(it.phoneNumber) !in pendingPinGuardianDigits
                }
            pendingCount + pendingPinCount + legacyPendingGuardianCount
        }
    }.distinctUntilChanged().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = 0
    )

    private var lastComputedSummary = DashboardSummary()

    @OptIn(FlowPreview::class)
    val dashboardSummary: StateFlow<DashboardSummary> = combine(
        _isAnalyticsTabActive,
        studentsState,
        subjectsState,
        customFieldsState,
        combine(pendingChangesState, schoolWorkspaceState, guardianAccountsState, pinAccountsState) { p, ws, g, pin ->
            arrayOf(p, ws, g, pin)
        }
    ) { analyticsActive, stuState, subState, cfState, meta ->
        @Suppress("UNCHECKED_CAST")
        val pendingState = meta[0] as UiState<List<PendingChangeRequest>>
        @Suppress("UNCHECKED_CAST")
        val wsState = meta[1] as UiState<SchoolWorkspace?>
        @Suppress("UNCHECKED_CAST")
        val gState = meta[2] as UiState<List<GuardianAccountMember>>
        @Suppress("UNCHECKED_CAST")
        val pinState = meta[3] as UiState<List<PinAccountRecord>>
        arrayOf(analyticsActive, stuState, subState, cfState, pendingState, wsState, gState, pinState)
    }.debounce { arr ->
        val active = arr[0] as Boolean
        if (active && lastComputedSummary.totalStudents == 0) 0L else 300L
    }.map { arr ->
        val analyticsActive = arr[0] as Boolean
        if (!analyticsActive) {
            return@map lastComputedSummary
        }
        @Suppress("UNCHECKED_CAST")
        val stuState = arr[1] as UiState<List<StudentRecord>>
        @Suppress("UNCHECKED_CAST")
        val subState = arr[2] as UiState<List<SubjectDefinition>>
        @Suppress("UNCHECKED_CAST")
        val cfState = arr[3] as UiState<List<CustomFieldDef>>
        @Suppress("UNCHECKED_CAST")
        val pendingState = arr[4] as UiState<List<PendingChangeRequest>>
        @Suppress("UNCHECKED_CAST")
        val wsState = arr[5] as UiState<SchoolWorkspace?>
        @Suppress("UNCHECKED_CAST")
        val gState = arr[6] as UiState<List<GuardianAccountMember>>
        @Suppress("UNCHECKED_CAST")
        val pinState = arr[7] as UiState<List<PinAccountRecord>>

        val students = (stuState as? UiState.Success)?.data ?: emptyList()
        val subjects = (subState as? UiState.Success)?.data ?: emptyList()
        val customFields = (cfState as? UiState.Success)?.data ?: emptyList()
        val examConfigs = (wsState as? UiState.Success)?.data?.examConfigs.orEmpty()
        val pendingCount = ((pendingState as? UiState.Success)?.data ?: emptyList())
            .count { it.status == ChangeStatuses.PENDING }
        val pinList = (pinState as? UiState.Success)?.data ?: emptyList()
        val pendingPinCount = pinList.count { it.normalizedStatus() == TeacherApprovalStatuses.PENDING }
        val pendingPinGuardianDigits = pinList
            .filter { it.normalizedRole() == PinAccountRoles.GUARDIAN && it.normalizedStatus() == TeacherApprovalStatuses.PENDING }
            .map { PinSecurityHelper.canonicalPhoneDigits(it.phoneNumber) }
            .toSet()
        val legacyPendingGuardianCount = ((gState as? UiState.Success)?.data ?: emptyList())
            .count {
                it.normalizedApprovalStatus() == TeacherApprovalStatuses.PENDING &&
                    PinSecurityHelper.canonicalPhoneDigits(it.phoneNumber) !in pendingPinGuardianDigits
            }
        val pendingGuardianCount = pendingPinCount + legacyPendingGuardianCount

        val computed = if (students.isEmpty()) {
            DashboardSummary(
                subjectsCount = subjects.size,
                customFieldsCount = customFields.size,
                pendingChangesCount = pendingCount,
                pendingGuardianCount = pendingGuardianCount
            )
        } else {
            val total = students.size
            val subjectsByClass = ClassLevels.ALL.associateWith { cls ->
                subjects.filter { it.appliesToClass(cls) }
            }
            var attSum = 0L
            var attCount = 0
            var completenessSum = 0L
            var perfSum = 0L
            var perfCount = 0
            val counts = LinkedHashMap<String, Int>(ClassLevels.ALL.size).apply {
                ClassLevels.ALL.forEach { put(it, 0) }
            }
            val classCompleteSum = LinkedHashMap<String, Long>(ClassLevels.ALL.size)

            students.forEach { s ->
                if (s.totalSchoolDays > 0L) {
                    attSum += s.attendancePercentage()
                    attCount++
                }
                val clsSubjects = subjectsByClass[s.classLevel] ?: subjects.filter { it.appliesToClass(s.classLevel) }
                val (filled, max) = s.filledFieldProgress(customFields, clsSubjects)
                val completePct = (filled * 100) / max
                completenessSum += completePct

                val perf = s.overallPerformanceScore(clsSubjects, examConfigs)
                if (perf > 0) {
                    perfSum += perf
                    perfCount++
                }
                counts[s.classLevel] = (counts[s.classLevel] ?: 0) + 1
                classCompleteSum[s.classLevel] = (classCompleteSum[s.classLevel] ?: 0L) + completePct
            }

            val avgAttendance = if (attCount > 0) (attSum / attCount).toInt() else 0
            val avgCompleteness = (completenessSum / total).toInt()
            val avgPerf = if (perfCount > 0) (perfSum / perfCount).toInt() else 0
            val classComplete = ClassLevels.ALL.associateWith { cls ->
                val c = counts[cls] ?: 0
                if (c == 0) 0 else ((classCompleteSum[cls] ?: 0L) / c).toInt()
            }

            DashboardSummary(
                totalStudents = total,
                averageAttendancePct = avgAttendance,
                averageCompletenessPct = avgCompleteness,
                averagePerformancePct = avgPerf,
                subjectsCount = subjects.size,
                customFieldsCount = customFields.size,
                pendingChangesCount = pendingCount,
                pendingGuardianCount = pendingGuardianCount,
                classCounts = counts,
                classAvgCompleteness = classComplete
            )
        }
        lastComputedSummary = computed
        computed
    }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DashboardSummary()
    )

    fun setSelectedYear(year: Int) {
        _selectedYear.value = year
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setClassFilter(classLevel: String?) {
        _selectedClassFilter.value = classLevel
    }

    fun setQuickFilter(filter: RegisterQuickFilter) {
        _quickFilter.value = filter
    }

    fun setFieldFilter(filter: RegisterFieldFilter?) {
        _fieldFilter.value = filter
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun clearSyncError() {
        _lastSyncError.value = null
    }

    fun clearDriveError() {
        _lastDriveError.value = null
    }

    fun reportDriveError(msg: String) {
        if (msg.isNotBlank()) {
            _lastDriveError.value = msg
        }
    }

    fun showMessage(msg: String) {
        _feedbackMessage.value = msg
    }

    private fun activeActorName(): String {
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data
        val fromWs = ws?.findTeacher(deviceId, teacherPhone)?.name
        return fromWs?.takeIf { it.isNotBlank() } ?: teacherName.ifBlank { "Teacher" }
    }

    // ─────────────────────────── STUDENTS (ADMIN DIRECT / TEACHER QUEUE) ───────────────────────────

    fun saveStudent(student: StudentRecord, onSuccess: () -> Unit = {}) {
        saveStudentWithPhoto(
            student = student,
            pendingPhotoBytes = null,
            onPhotoCreatedForNewStudent = { _, _ -> },
            onSuccess = onSuccess
        )
    }

    /**
     * Immediate marks save path:
     * 1) Validates permissions, module flag, and 2026 archive lock.
     * 2) If non-marks fields also changed or this is a new student, falls back to full [saveStudent].
     * 3) Otherwise applies optimistic UI state immediately, persists only the marks delta to the
     *    offline queue, pushes it on the isolated high-priority fast-track queue (never blocked by
     *    bulk backups/reports), and invokes [onSuccess] immediately.
     */
    fun saveStudentMarksFastTrack(student: StudentRecord, onSuccess: () -> Unit = {}) {
        val existingStudent = (studentsState.value as? UiState.Success)?.data
            ?.firstOrNull { it.id == student.id && student.id.isNotBlank() }
        if (existingStudent == null) {
            saveStudent(student, onSuccess)
            return
        }
        val onlyMarksChanged = student.copy(
            examResults = existingStudent.examResults,
            archivedMarks = existingStudent.archivedMarks
        ) == existingStudent
        if (!onlyMarksChanged) {
            saveStudent(student, onSuccess)
            return
        }
        if (student.examResults == existingStudent.examResults) {
            onSuccess()
            return
        }
        // Non-overwrite guard: only refresh guidance if it is still AUTO (never EDITED or CUSTOM).
        val workspaceExams = (schoolWorkspaceState.value as? UiState.Success)?.data?.examConfigs.orEmpty()
        val refreshedDraft = StudentGuidanceGenerator.resolveRefreshCandidate(
            currentText = existingStudent.guidanceText,
            currentSource = existingStudent.guidanceSource,
            student = student,
            examConfigs = workspaceExams,
            isBangla = true,
            explicitRegenerate = false
        )
        if (refreshedDraft != null && refreshedDraft.text != existingStudent.guidanceText) {
            saveStudent(student.withGuidance(refreshedDraft.text, GuidanceSources.AUTO), onSuccess)
            return
        }
        if (!requireDataInputAccess()) return
        val moduleControls = moduleControlSettingsState.value
        if (!moduleControls.examMarksBatchEntryEnabled) {
            _feedbackMessage.value = "Exam Marks & Batch Entry is currently turned OFF by School Admin."
            return
        }
        val targetEval = evaluateArchiveLockForYear(student.academicYear.toInt())
        if (!targetEval.isMarksEditable) {
            _feedbackMessage.value = "Archive Locked: ${student.academicYear} marks became read-only after the 2-month grace period. Admin can unlock temporarily in Settings."
            return
        }

        val actor = activeActorName()
        val ts = System.currentTimeMillis()
        val marksDelta = linkedMapOf<String, String>()
        val archivedDelta = linkedMapOf<String, String>()
        val allKeys = existingStudent.examResults.keys + student.examResults.keys
        allKeys.forEach { key ->
            val oldVal = existingStudent.examResults[key].orEmpty()
            val newVal = student.examResults[key].orEmpty()
            if (oldVal != newVal) {
                marksDelta[key] = newVal
                if (oldVal.isNotBlank()) {
                    archivedDelta["${key}__arch_${ts}"] = oldVal
                }
            }
        }
        if (marksDelta.isEmpty()) {
            onSuccess()
            return
        }

        val mergedArchive = if (archivedDelta.isNotEmpty()) {
            student.archivedMarks + archivedDelta
        } else {
            student.archivedMarks
        }
        val optimisticRecord = student.copy(
            archivedMarks = mergedArchive,
            lastUpdatedByName = actor
        )

        // 1. Instant local UI update (no wait on Firestore/bulk operations)
        _optimisticStudentOverrides.value = _optimisticStudentOverrides.value + (optimisticRecord.id to optimisticRecord)

        // 2. Persist delta in offline queue (coalescing multiple rapid edits for same student)
        val mergedJob = synchronized(marksQueueLock) {
            val prev = pendingMarksDeltaMap[optimisticRecord.id]
            val combinedMarks = (prev?.marksDelta.orEmpty()) + marksDelta
            val combinedArch = (prev?.archivedMarksDelta.orEmpty()) + archivedDelta
            MarksDeltaQueueJob(
                studentId = optimisticRecord.id,
                uniqueStudentId = optimisticRecord.uniqueStudentId,
                academicYear = optimisticRecord.academicYear,
                marksDelta = combinedMarks,
                archivedMarksDelta = combinedArch,
                actorName = actor,
                timestampMs = ts
            ).also {
                pendingMarksDeltaMap[optimisticRecord.id] = it
                persistPendingMarksDeltaQueueLocked()
            }
        }

        // 3. Dispatch on high-priority fast-track queue (never blocks UI or bulk backups/reports)
        fastTrackMarksChannel.trySend(mergedJob)
        _feedbackMessage.value = if (isOnlineState.value) {
            "Saved ${optimisticRecord.primaryName()}'s marks (syncing...)"
        } else {
            "Saved ${optimisticRecord.primaryName()}'s marks locally (offline queue)"
        }
        onSuccess()
    }

    fun saveStudentWithPhoto(
        student: StudentRecord,
        pendingPhotoBytes: ByteArray? = null,
        onPhotoCreatedForNewStudent: (createdStudent: StudentRecord, photoBytes: ByteArray) -> Unit = { _, _ -> },
        onSuccess: () -> Unit = {}
    ) {
        if (!requireDataInputAccess()) return
        val actor = activeActorName()
        val existingStudent = (studentsState.value as? UiState.Success)?.data
            ?.firstOrNull { it.id == student.id && student.id.isNotBlank() }

        val moduleControls = moduleControlSettingsState.value
        if (existingStudent != null && !moduleControls.examMarksBatchEntryEnabled) {
            val examChanged = student.examResults != existingStudent.examResults
            if (examChanged) {
                _feedbackMessage.value = "Exam Marks & Batch Entry is currently turned OFF by School Admin."
                return
            }
        }

        // Enforce 2-month post-calendar-year archive lock for marks changes
        val targetEval = evaluateArchiveLockForYear(student.academicYear.toInt())
        if (existingStudent != null && !targetEval.isMarksEditable) {
            val examChanged = student.examResults != existingStudent.examResults
            if (examChanged) {
                _feedbackMessage.value = "Archive Locked: ${student.academicYear} marks became read-only after the 2-month grace period. Admin can unlock temporarily in Settings."
                return
            }
        }

        // Archive replaced/changed marks on student before saving so no historical mark is ever lost
        val archivedStudent = if (existingStudent != null) {
            val nextArchive = student.archivedMarks.toMutableMap()
            val ts = System.currentTimeMillis()
            existingStudent.examResults.forEach { (k, oldVal) ->
                val newVal = student.examResults[k].orEmpty()
                if (oldVal.isNotBlank() && oldVal != newVal) {
                    nextArchive["${k}__arch_${ts}"] = oldVal
                }
            }
            if (nextArchive.size != student.archivedMarks.size) {
                student.copy(archivedMarks = nextArchive)
            } else student
        } else student

        val allPool = allYearsStudentsState.value.ifEmpty {
            (studentsState.value as? UiState.Success)?.data.orEmpty()
        }
        val withAssignedId = if (archivedStudent.uniqueStudentId.isBlank()) {
            archivedStudent.copy(
                uniqueStudentId = com.example.data.model.StudentUniqueIdGenerator.nextAvailableId(
                    existingStudents = allPool,
                    year = archivedStudent.academicYear.toInt()
                )
            )
        } else {
            archivedStudent
        }

        // Non-overwrite guard: refresh AUTO guidance on marks changes when teacher did not edit guidance manually.
        val workspaceExams = (schoolWorkspaceState.value as? UiState.Success)?.data?.examConfigs.orEmpty()
        val studentWithGuidanceGuard = if (
            existingStudent != null &&
            withAssignedId.examResults != existingStudent.examResults &&
            withAssignedId.guidanceText == existingStudent.guidanceText &&
            withAssignedId.guidanceSource == existingStudent.guidanceSource
        ) {
            val refreshedDraft = StudentGuidanceGenerator.resolveRefreshCandidate(
                currentText = existingStudent.guidanceText,
                currentSource = existingStudent.guidanceSource,
                student = withAssignedId,
                examConfigs = workspaceExams,
                isBangla = true,
                explicitRegenerate = false
            )
            if (refreshedDraft != null && refreshedDraft.text != existingStudent.guidanceText) {
                withAssignedId.withGuidance(refreshedDraft.text, GuidanceSources.AUTO)
            } else {
                withAssignedId
            }
        } else {
            withAssignedId
        }

        viewModelScope.launch {
            _isSaving.value = true
            val isCreate = studentWithGuidanceGuard.id.isBlank()
            val result = if (isCreate) {
                repository.createStudentDirect(schoolId, studentWithGuidanceGuard, actor)
            } else {
                repository.updateStudentDirect(schoolId, studentWithGuidanceGuard, actor).map { studentWithGuidanceGuard.id }
            }
            _isSaving.value = false
            result.onSuccess { savedId ->
                _lastSyncError.value = null
                val savedStudent = if (savedId.isNotBlank()) studentWithGuidanceGuard.copy(id = savedId) else studentWithGuidanceGuard
                logAuditEvent(
                    actionType = if (isCreate) AuditActionTypes.STUDENT_CREATE else AuditActionTypes.STUDENT_UPDATE,
                    targetId = savedStudent.id,
                    summary = if (isCreate) "Added ${savedStudent.primaryName()} (${savedStudent.classLevel})"
                    else "Updated ${savedStudent.primaryName()} (${savedStudent.classLevel})",
                    beforeJson = existingStudent?.let { PendingPayloadCodec.encodeStudent(it) }.orEmpty(),
                    afterJson = PendingPayloadCodec.encodeStudent(savedStudent)
                )
                if (!isCreate && existingStudent != null) {
                    val commentChanged = existingStudent.overviewComment() != savedStudent.overviewComment() ||
                        existingStudent.guidanceText != savedStudent.guidanceText
                    val talentsChanged = existingStudent.skilledTalents() != savedStudent.skilledTalents() ||
                        existingStudent.interestedTalents() != savedStudent.interestedTalents()
                    val marksChanged = existingStudent.examResults != savedStudent.examResults
                    if (commentChanged || talentsChanged || marksChanged) {
                        viewModelScope.launch {
                            val detailBn = buildString {
                                if (commentChanged) append("শিক্ষকের মন্তব্য/পরামর্শ হালনাগাদ হয়েছে। ")
                                if (talentsChanged) append("সহশিক্ষা ও দক্ষতা ব্যাজ আপডেট হয়েছে। ")
                                if (marksChanged) append("পরীক্ষার ফলাফল/নম্বর আপডেট হয়েছে।")
                            }.trim()
                            val detailEn = buildString {
                                if (commentChanged) append("Teacher guidance updated. ")
                                if (talentsChanged) append("Talent/interest tags updated. ")
                                if (marksChanged) append("Academic marks updated.")
                            }.trim()
                            repository.createNotification(
                                schoolId = schoolId,
                                item = SmartNotificationItem(
                                    schoolId = schoolId,
                                    recipientRole = NotificationRecipientRoles.GUARDIAN,
                                    recipientPhone = savedStudent.guardianPhone,
                                    category = NotificationCategories.STUDENT_UPDATE,
                                    titleBn = "${savedStudent.primaryName()}-এর প্রোফাইল আপডেট",
                                    titleEn = "${savedStudent.primaryName()} Profile Updated",
                                    bodyBn = detailBn,
                                    bodyEn = detailEn,
                                    relatedStudentId = savedStudent.id
                                )
                            )
                        }
                    }
                }
                if (isCreate && pendingPhotoBytes != null && pendingPhotoBytes.isNotEmpty()) {
                    storedAppContext?.let { ctx ->
                        LocalPhotoStore.saveStudentPhotoBytes(ctx, schoolId, savedStudent, pendingPhotoBytes)
                    }
                    if (savedStudent.id.isNotBlank()) {
                        onPhotoCreatedForNewStudent(savedStudent, pendingPhotoBytes)
                    }
                }
                _feedbackMessage.value = if (isCreate) {
                    "Added ${savedStudent.primaryName()} (Roll ${savedStudent.rollNumber})"
                } else {
                    "Updated ${savedStudent.primaryName()}'s record"
                }
                onSuccess()
            }.onFailure { err ->
                val msg = err.message ?: "Could not save student record."
                _lastSyncError.value = msg
                _feedbackMessage.value = msg
            }
        }
    }

    fun deleteStudent(student: StudentRecord, onSuccess: () -> Unit = {}) {
        if (!requireAdminWriteAccess()) return
        val actor = activeActorName()
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteStudentDirect(schoolId, student.id, actor)
            _isSaving.value = false
            result.onSuccess {
                logAuditEvent(
                    actionType = AuditActionTypes.STUDENT_SOFT_DELETE,
                    targetId = student.id,
                    summary = "Moved ${student.primaryName()} (${student.classLevel}) to Trash (Recoverable)",
                    beforeJson = PendingPayloadCodec.encodeStudent(student),
                    afterJson = ""
                )
                _feedbackMessage.value = "Moved ${student.primaryName()} to recoverable Trash (data kept safe)"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not remove student."
            }
        }
    }

    fun saveBatchUpdates(
        updatesByStudentId: Map<String, Map<String, Any>>,
        customSummary: String? = null,
        customDetails: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        if (!requireDataInputAccess()) return
        val actor = activeActorName()
        val activeStudents = (studentsState.value as? UiState.Success)?.data.orEmpty().associateBy { it.id }

        val moduleControls = moduleControlSettingsState.value
        val yearEval = evaluateArchiveLockForYear(_selectedYear.value)
        val hasMarksWrite = updatesByStudentId.values.any { fields ->
            fields.keys.any { it.startsWith("examResults.") }
        }
        val hasPromoWrite = updatesByStudentId.values.any { fields ->
            fields.keys.any { it == "nextYearRollNumber" || it == "promotionStatus" }
        }
        val hasPortalWrite = updatesByStudentId.values.any { fields ->
            fields.keys.any { it.startsWith("customValues.cf_govt_") || it.startsWith("sectorNotes.govt_portal_") }
        }
        if (hasMarksWrite && !moduleControls.examMarksBatchEntryEnabled) {
            _feedbackMessage.value = "Exam Marks & Batch Entry is currently turned OFF by School Admin."
            return
        }
        if (hasPromoWrite && (!isAdminState.value || !moduleControls.classPromotionBulkToolsEnabled)) {
            _feedbackMessage.value = "Class Promotion & Bulk Tools are restricted to Admin when enabled."
            return
        }
        if (hasPortalWrite && !moduleControls.govtPortalsEditEnabled) {
            _feedbackMessage.value = "Govt. Portals Edit module is currently turned OFF by School Admin."
            return
        }
        if (hasMarksWrite && !yearEval.isMarksEditable) {
            _feedbackMessage.value = "Archive Locked: ${_selectedYear.value} marks became read-only after Feb 28/29. Admin can temporarily unlock from Settings."
            return
        }

        // Capture full persistent undo snapshot before bulk edits
        if (updatesByStudentId.isNotEmpty()) {
            savePreOperationSnapshot(
                title = customSummary?.take(90) ?: "Before Batch Update (${updatesByStudentId.size} students)",
                targetStudentIds = updatesByStudentId.keys
            )
        }

        // Enrich batch updates with archive-before-overwrite for any replaced examResults.* key
        val ts = System.currentTimeMillis()
        val enrichedUpdates = updatesByStudentId.mapValues { (stuId, rawFields) ->
            val prev = activeStudents[stuId]
            if (prev == null) rawFields
            else {
                val nextMap = rawFields.toMutableMap()
                rawFields.forEach { (k, v) ->
                    if (k.startsWith("examResults.")) {
                        val examKey = k.removePrefix("examResults.")
                        val oldVal = prev.examResults[examKey].orEmpty()
                        val newVal = v.toString().trim()
                        if (oldVal.isNotBlank() && oldVal != newVal) {
                            nextMap["archivedMarks.${examKey}__arch_${ts}"] = oldVal
                        }
                    }
                }
                nextMap
            }
        }
        val beforeBatchSnapshot = updatesByStudentId.keys.associateWith { stuId ->
            val prev = activeStudents[stuId]
            val patchBack = mutableMapOf<String, Any>()
            updatesByStudentId[stuId]?.keys?.forEach { fieldKey ->
                if (fieldKey.startsWith("examResults.") && prev != null) {
                    val examKey = fieldKey.removePrefix("examResults.")
                    patchBack[fieldKey] = prev.examResults[examKey].orEmpty()
                }
            }
            patchBack
        }.filterValues { it.isNotEmpty() }

        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.batchUpdateStudentsDirect(schoolId, enrichedUpdates, actor)
            _isSaving.value = false
            result.onSuccess { count ->
                logAuditEvent(
                    actionType = AuditActionTypes.BATCH_MARKS_SAVE,
                    targetId = "batch_${enrichedUpdates.size}",
                    summary = customSummary?.take(200) ?: "Batch update for $count student(s)",
                    beforeJson = if (beforeBatchSnapshot.isNotEmpty()) PendingPayloadCodec.encodeBatchStudentUpdates(beforeBatchSnapshot) else "",
                    afterJson = PendingPayloadCodec.encodeBatchStudentUpdates(updatesByStudentId)
                )
                _feedbackMessage.value = "Saved updates for $count student(s)"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Batch save failed."
            }
        }
    }

    fun promoteEligibleStudentsToNextYear(targetYear: Int, isAutoRollover: Boolean = false) {
        if (!requireAdminWriteAccess()) return
        if (!isAutoRollover && !moduleControlSettingsState.value.classPromotionBulkToolsEnabled) {
            _feedbackMessage.value = "Class Promotion & Bulk Tools module is currently turned OFF."
            return
        }
        val currentList = (studentsState.value as? UiState.Success)?.data ?: emptyList()
        val customFields = (customFieldsState.value as? UiState.Success)?.data ?: emptyList()
        val subjects = (subjectsState.value as? UiState.Success)?.data ?: emptyList()
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data
        val examConfigs = ExamDefaults.ensureThreeExams(ws?.examConfigs.orEmpty())
        val yearlyFieldIds = customFields.filter { it.resetsYearly }.map { it.id }.toSet()
        val eligible = currentList.filter { s ->
            s.promotionStatus == "Promoted" ||
                s.promotionStatus == "Not Promoted" ||
                (isAutoRollover && (s.promotionStatus == "Studying" || s.promotionStatus.isBlank()))
        }
        if (eligible.isEmpty()) {
            if (!isAutoRollover) {
                _feedbackMessage.value = "Mark students as 'Promoted' or 'Not Promoted' before rolling forward."
            }
            return
        }
        val sourceYear = currentList.firstOrNull()?.academicYear?.toInt() ?: _selectedYear.value
        val preStates = currentList.filter { it.id.isNotBlank() }.map { stu ->
            PersistentUndoStudentState(
                id = stu.id,
                uniqueStudentId = stu.uniqueStudentId,
                academicYear = stu.academicYear,
                classLevel = stu.classLevel,
                rollNumber = stu.rollNumber,
                nextYearRollNumber = stu.nextYearRollNumber,
                promotionStatus = stu.promotionStatus,
                isDeleted = stu.deleted,
                examResults = stu.examResults
            )
        }
        val actor = activeActorName()
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.promoteStudentsToNextYear(
                schoolId = schoolId,
                studentsToPromote = currentList,
                targetYear = targetYear,
                yearlyCustomFieldIds = yearlyFieldIds,
                actorName = actor,
                includeStudyingInSameClass = isAutoRollover,
                subjects = subjects,
                examConfigs = examConfigs
            )
            _isSaving.value = false
            result.onSuccess { promoRes ->
                val count = promoRes.affectedCount
                if (preStates.isNotEmpty()) {
                    val undoPayload = PersistentUndoPayload(
                        snapshotId = generateShortId("undo"),
                        title = "Before Class Promotion ($sourceYear -> $targetYear)",
                        actionType = "CLASS_PROMOTION",
                        schoolId = schoolId,
                        sourceYear = sourceYear,
                        targetYear = targetYear,
                        createdStudentIds = promoRes.createdStudentIds,
                        students = preStates,
                        createdAtMs = System.currentTimeMillis()
                    )
                    val encoded = PersistentUndoCodec.encode(undoPayload)
                    _localUndoSnapshot.value = undoPayload
                    storedAppContext?.let { ctx ->
                        AppPreferences.saveLastUndoSnapshotJson(ctx, schoolId, encoded)
                    }
                    viewModelScope.launch(Dispatchers.Default) {
                        repository.createSystemSnapshot(
                            schoolId = schoolId,
                            entry = SystemSnapshotEntry(
                                schoolId = schoolId,
                                title = undoPayload.title,
                                createdByName = actor,
                                payloadJson = encoded,
                                studentCount = preStates.size.toLong(),
                                createdAtMs = undoPayload.createdAtMs
                            )
                        )
                    }
                }
                _selectedYear.value = targetYear
                _feedbackMessage.value = if (isAutoRollover) {
                    "Year-end promotion applied after Dec 31: updated $count student(s) into $targetYear"
                } else {
                    "Applied promotion & roll positions for $count student(s) into $targetYear"
                }
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Year promotion failed."
            }
        }
    }

    fun checkAndRunAutoCalendarYearRollover(context: Context, currentCalendarYear: Int) {
        if (!isAdminState.value || isClientOutdatedState.value) return
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data ?: return
        val currentList = (studentsState.value as? UiState.Success)?.data ?: return
        if (currentList.isEmpty()) return
        if (currentCalendarYear <= ws.defaultAcademicYear || currentCalendarYear <= ws.lastAutoRolloverYear) return
        if (AppPreferences.getLastAutoRolloverYear(context, schoolId) >= currentCalendarYear) return

        val eligibleToRoll = currentList.any {
            it.academicYear < currentCalendarYear &&
                (it.promotionStatus == "Promoted" || it.promotionStatus == "Not Promoted")
        }
        AppPreferences.markAutoRolloverDone(context, schoolId, currentCalendarYear)
        if (eligibleToRoll) {
            promoteEligibleStudentsToNextYear(targetYear = currentCalendarYear, isAutoRollover = true)
        }
    }

    private fun resolveAdminPasswordHash(context: Context): String {
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data
        val adminMember = ws?.teachers?.firstOrNull {
            it.role.equals(TeacherRoles.ADMIN, ignoreCase = true)
        } ?: ws?.teachers?.firstOrNull { it.deviceId == ws.adminDeviceId }
        val remoteHash = adminMember?.passwordHash.orEmpty().trim()
        if (remoteHash.isNotBlank()) return remoteHash

        val pinAccHash = (pinAccountsState.value as? UiState.Success)?.data
            ?.firstOrNull { it.isPrimaryAdmin && it.pinHash.isNotBlank() }
            ?.pinHash?.trim().orEmpty()
        if (pinAccHash.isNotBlank()) return pinAccHash

        val adminPhone = TeacherProfile.normalizePhone(adminMember?.phoneNumber.orEmpty())
            .ifBlank { if (isAdminState.value) TeacherProfile.normalizePhone(teacherPhone) else "" }
        if (adminPhone.isNotBlank()) {
            val localKey = "cred_${normalizeSchoolId(schoolId)}_${adminPhone}_hash"
            val localHash = AppPreferences.authPrefs(context).getString(localKey, "").orEmpty().trim()
            if (localHash.isNotBlank()) return localHash
        }
        return ""
    }

    fun hasAdminPasswordSet(context: Context): Boolean =
        resolveAdminPasswordHash(context).isNotBlank()

    fun verifyAdminPassword(context: Context, plainPassword: String): Boolean {
        val clean = plainPassword.trim()
        if (clean.isEmpty()) return false
        val adminHash = resolveAdminPasswordHash(context)
        if (adminHash.isNotBlank() && TeacherProfile.verifyPassword(clean, adminHash)) {
            return true
        }
        val pinAccHash = (pinAccountsState.value as? UiState.Success)?.data
            ?.firstOrNull { it.isPrimaryAdmin && it.pinHash.isNotBlank() }
            ?.pinHash?.trim().orEmpty()
        if (pinAccHash.isNotBlank() && TeacherProfile.verifyPassword(clean, pinAccHash)) {
            return true
        }
        return false
    }

    fun resetTeachersPanel(context: Context) {
        if (!requireAdminWriteAccess()) return
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data
        val firestoreHash = ws?.findTeacher(deviceId, teacherPhone)?.passwordHash.orEmpty()
        val normPhone = TeacherProfile.normalizePhone(teacherPhone)
        val effectiveHash = firestoreHash.ifBlank {
            if (normPhone.isNotBlank()) {
                AppPreferences.authPrefs(context).getString("cred_${normalizeSchoolId(schoolId)}_${normPhone}_hash", "").orEmpty()
            } else ""
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.resetTeachersAndAdminPanel(
                rawSchoolId = schoolId,
                newAdminName = activeActorName(),
                adminDeviceId = deviceId,
                phoneNumber = teacherPhone,
                passwordHash = effectiveHash
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Teachers panel reset — student & subject data preserved."
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not reset teachers panel."
            }
        }
    }

    fun restoreFromBackup(
        parsed: com.example.export.BackupParseResult,
        onSuccess: () -> Unit = {}
    ) {
        if (!requireAdminWriteAccess()) return
        val existingPool = allYearsStudentsState.value.ifEmpty {
            (studentsState.value as? UiState.Success)?.data ?: emptyList()
        }
        savePreOperationSnapshot("Before Relational Backup Restore")
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.restoreBackupData(
                schoolId = schoolId,
                students = parsed.students,
                existingStudents = existingPool,
                subjectsToUpsert = parsed.subjectsToUpsert,
                customFieldsToUpsert = parsed.customFieldsToUpsert,
                actorName = activeActorName(),
                replaceMatchedExisting = parsed.replaceMatchedExisting,
                restoreScopes = parsed.restoreScopes,
                attendanceLogsToUpsert = parsed.attendanceLogsToUpsert,
                routinesToUpsert = parsed.routinesToUpsert,
                lessonPlansToUpsert = parsed.lessonPlansToUpsert,
                holidaysToUpsert = parsed.holidaysToUpsert,
                teacherLeavesToUpsert = parsed.teacherLeavesToUpsert,
                parentNoticesToUpsert = parsed.parentNoticesToUpsert,
                schoolLifePhotosToUpsert = parsed.schoolLifePhotosToUpsert,
                customPortalsToUpsert = parsed.customPortalsToUpsert
            )
            _isSaving.value = false
            result.onSuccess { (stuCount, subCount, cfCount) ->
                val targetYear = parsed.students.firstOrNull()?.academicYear?.toInt()
                if (targetYear != null) _selectedYear.value = targetYear
                if (parsed.customPortalsToUpsert.isNotEmpty()) {
                    val mergedPortals = (customGovtPortalsState.value + parsed.customPortalsToUpsert)
                        .distinctBy { it.url.trim().lowercase().ifBlank { it.id } }
                        .take(40)
                    _localCustomPortals.value = mergedPortals
                    storedAppContext?.let { ctx ->
                        AppPreferences.saveCustomGovtPortals(ctx, schoolId, mergedPortals)
                    }
                }
                val extras = buildList {
                    if (parsed.attendanceLogsToUpsert.isNotEmpty()) add("${parsed.attendanceLogsToUpsert.size} attendance log(s)")
                    if (parsed.routinesToUpsert.isNotEmpty()) add("${parsed.routinesToUpsert.size} routine(s)")
                    if (parsed.lessonPlansToUpsert.isNotEmpty()) add("${parsed.lessonPlansToUpsert.size} lesson plan(s)")
                    if (parsed.holidaysToUpsert.isNotEmpty()) add("${parsed.holidaysToUpsert.size} holiday(s)")
                    if (parsed.teacherLeavesToUpsert.isNotEmpty()) add("${parsed.teacherLeavesToUpsert.size} leave/proxy(s)")
                    if (parsed.parentNoticesToUpsert.isNotEmpty()) add("${parsed.parentNoticesToUpsert.size} notice(s)")
                    if (parsed.schoolLifePhotosToUpsert.isNotEmpty()) add("${parsed.schoolLifePhotosToUpsert.size} gallery photo(s)")
                    if (parsed.customPortalsToUpsert.isNotEmpty()) add("${parsed.customPortalsToUpsert.size} portal(s)")
                }
                val extraSuffix = if (extras.isEmpty()) "" else " + ${extras.joinToString(", ")}"
                _feedbackMessage.value = "Restored $stuCount student(s), $subCount subject(s), $cfCount field(s)$extraSuffix from ${parsed.formatLabel}"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Restore failed."
            }
        }
    }

    // ─────────────────────────── CLASS ATTENDANCE SHEET ───────────────────────────

    fun saveAttendanceSheet(
        classLevel: String,
        dateKey: String,
        statuses: Map<String, String>,
        onSuccess: () -> Unit = {}
    ) {
        if (!requireDataInputAccess()) return
        val year = _selectedYear.value
        val monthKey = dateKey.take(7)
        val actor = activeActorName()
        val log = AttendanceLog(
            id = AttendanceLog.buildDocId(year, classLevel, dateKey),
            schoolId = schoolId,
            academicYear = year.toLong(),
            classLevel = classLevel,
            dateKey = dateKey,
            monthKey = monthKey,
            statuses = statuses,
            markedByName = actor
        )
        val allStudents = (studentsState.value as? UiState.Success)?.data ?: emptyList()
        val classStudents = allStudents.filter { it.classLevel == classLevel }

        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveAttendanceLogDirect(schoolId, log, classStudents)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Saved $classLevel attendance ($dateKey)"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not save attendance sheet."
            }
        }
    }

    // ─────────────────────────── 3-EXAM MARKSHEET CUSTOMIZATION ───────────────────────────

    fun saveExamConfigs(configs: List<ExamTermConfig>, onSuccess: () -> Unit = {}) {
        if (!requireAdminWriteAccess()) return
        val clean = ExamDefaults.ensureThreeExams(configs)
        val prevWs = (schoolWorkspaceState.value as? UiState.Success)?.data
        val prevConfigs = ExamDefaults.ensureThreeExams(prevWs?.examConfigs.orEmpty())
        val beforeJson = PendingPayloadCodec.encodeExamConfigs(prevConfigs)
        val afterJson = PendingPayloadCodec.encodeExamConfigs(clean)
        savePreOperationSnapshot("Before Subject/Marksheet Setup Update")
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveExamConfigsDirect(schoolId, clean)
            _isSaving.value = false
            result.onSuccess {
                logAuditEvent(
                    actionType = AuditActionTypes.SUBJECT_CONFIG_SAVE,
                    targetId = "exam_configs",
                    summary = "Updated marksheet subjects & codes (${clean.sumOf { it.subjects.size }} entries)",
                    beforeJson = beforeJson,
                    afterJson = afterJson
                )
                _feedbackMessage.value = "Exam & Marksheet subjects updated"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not save exam subjects."
            }
        }
    }

    /**
     * Admin-only two-way Guardian Result Publish Control.
     * Supports instant Publish and instant Unpublish/Rollback without touching any student marks.
     */
    fun setTermPublishedForGuardians(
        examId: String,
        publish: Boolean,
        onDone: () -> Unit = {}
    ) {
        if (!requireAdminWriteAccess()) return
        val prevWs = (schoolWorkspaceState.value as? UiState.Success)?.data
        val prevConfigs = ExamDefaults.ensureThreeExams(prevWs?.examConfigs.orEmpty())
        val updated = prevConfigs.map { exam ->
            if (exam.examId == examId) exam.copy(publishedForGuardians = publish) else exam
        }
        val changedExam = updated.firstOrNull { it.examId == examId } ?: return
        val beforeJson = PendingPayloadCodec.encodeExamConfigs(prevConfigs)
        val afterJson = PendingPayloadCodec.encodeExamConfigs(updated)

        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveExamConfigsDirect(schoolId, updated)
            _isSaving.value = false
            result.onSuccess {
                logAuditEvent(
                    actionType = AuditActionTypes.SUBJECT_CONFIG_SAVE,
                    targetId = "guardian_publish_$examId",
                    summary = if (publish) {
                        "Published '${changedExam.title}' results for Guardians"
                    } else {
                        "Unpublished '${changedExam.title}' results for Guardians (Hidden)"
                    },
                    beforeJson = beforeJson,
                    afterJson = afterJson
                )
                if (publish) {
                    viewModelScope.launch {
                        repository.createNotification(
                            schoolId = schoolId,
                            item = SmartNotificationItem(
                                schoolId = schoolId,
                                recipientRole = NotificationRecipientRoles.GUARDIAN,
                                category = NotificationCategories.STUDENT_UPDATE,
                                titleBn = "${changedExam.title} ফলাফল প্রকাশিত হয়েছে",
                                titleEn = "${changedExam.title} Results Published",
                                bodyBn = "এখন অভিভাবক পোর্টালে প্রকাশিত পরীক্ষার ফলাফল ও বিশ্লেষণ দেখতে পারবেন।",
                                bodyEn = "Published term results and insights are now live in the Guardian Portal."
                            )
                        )
                    }
                }
                _feedbackMessage.value = if (publish) {
                    "'${changedExam.title}' is now Published for Guardians."
                } else {
                    "'${changedExam.title}' unpublished — hidden from Guardian view."
                }
                onDone()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not update publication status."
            }
        }
    }

    fun updateStipendAttendanceThreshold(pct: Long) {
        if (!requireAdminWriteAccess()) return
        if (!moduleControlSettingsState.value.govtPortalsEditEnabled) {
            _feedbackMessage.value = "Govt. Portals Edit is currently turned OFF."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateStipendThresholdPct(schoolId, pct)
            _isSaving.value = false
            res.onSuccess {
                _feedbackMessage.value = "Stipend attendance threshold updated to ${pct.coerceIn(50L, 100L)}%."
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not update stipend threshold."
            }
        }
    }

    fun updateModuleInputControls(settings: ModuleControlSettings) {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateModuleInputControls(schoolId, settings)
            _isSaving.value = false
            res.onSuccess {
                _feedbackMessage.value = "মডিউল ও শিক্ষক ইনপুট নিয়ন্ত্রণ সংরক্ষিত হয়েছে।"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not save module & teacher input controls."
            }
        }
    }

    fun addCustomDropdownOption(
        fieldId: String,
        label: String,
        newOption: String
    ) {
        if (!requireAdminWriteAccess()) return
        val cleanOpt = newOption.trim().take(80)
        if (cleanOpt.isBlank()) return
        val bucketKey = GovtPortalHelper.canonicalDropdownBucketKey(fieldId, label)
        val currentMap = customDropdownOptionsState.value.toMutableMap()
        val existingList = currentMap[bucketKey].orEmpty()
        if (existingList.any { it.equals(cleanOpt, ignoreCase = true) }) {
            _feedbackMessage.value = "'$cleanOpt' is already in this dropdown."
            return
        }
        currentMap[bucketKey] = (existingList + cleanOpt).distinctBy { it.lowercase() }.take(60)
        _localCustomDropdownOptions.value = currentMap
        storedAppContext?.let { ctx ->
            AppPreferences.saveCustomDropdownOptions(ctx, schoolId, currentMap)
        }
        viewModelScope.launch {
            val res = repository.updateWorkspaceCustomDropdownOptions(schoolId, currentMap)
            res.onSuccess {
                _feedbackMessage.value = "Added '$cleanOpt' to dropdown options."
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Saved locally; will sync when online."
            }
        }
    }

    fun upsertCustomGovtPortal(portal: CustomGovtPortal) {
        if (!requireAdminWriteAccess()) return
        if (!moduleControlSettingsState.value.govtPortalsEditEnabled) {
            _feedbackMessage.value = "Govt. Portals Edit is currently turned OFF."
            return
        }
        val cleanName = portal.name.trim().take(80)
        val cleanUrl = CustomGovtPortal.sanitizePortalUrl(portal.url).take(500)
        if (cleanName.isBlank() || cleanUrl.isBlank()) {
            _feedbackMessage.value = "Enter a valid website name and https:// URL."
            return
        }
        val effectiveId = portal.id.ifBlank { "portal_${System.currentTimeMillis()}" }
        val normalized = CustomGovtPortal(
            id = effectiveId,
            name = cleanName,
            url = cleanUrl,
            createdAtMs = portal.createdAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
        val currentList = customGovtPortalsState.value.toMutableList()
        val idx = currentList.indexOfFirst { it.id == effectiveId }
        if (idx >= 0) {
            currentList[idx] = normalized
        } else {
            currentList += normalized
        }
        val trimmedList = currentList.take(40)
        _localCustomPortals.value = trimmedList
        storedAppContext?.let { ctx ->
            AppPreferences.saveCustomGovtPortals(ctx, schoolId, trimmedList)
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateWorkspaceCustomPortals(schoolId, trimmedList)
            _isSaving.value = false
            res.onSuccess {
                _feedbackMessage.value = "Saved portal '${normalized.name}'."
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Saved website locally; will sync when online."
            }
        }
    }

    fun deleteCustomGovtPortal(portalId: String) {
        if (!requireAdminWriteAccess()) return
        if (!moduleControlSettingsState.value.govtPortalsEditEnabled) {
            _feedbackMessage.value = "Govt. Portals Edit is currently turned OFF."
            return
        }
        if (portalId.isBlank()) return
        val nextList = customGovtPortalsState.value.filterNot { it.id == portalId }
        _localCustomPortals.value = nextList
        storedAppContext?.let { ctx ->
            AppPreferences.saveCustomGovtPortals(ctx, schoolId, nextList)
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateWorkspaceCustomPortals(schoolId, nextList)
            _isSaving.value = false
            res.onSuccess {
                _feedbackMessage.value = "Removed custom portal website."
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Updated locally; will sync when online."
            }
        }
    }

    /**
     * Non-destructively merges/regains saved marks from an unlinked [sourceSubjectId] into an existing
     * [targetSubjectId] across all students in [classLevel] for [examId], without altering subject order
     * or overwriting any marks already recorded under [targetSubjectId].
     */
    fun regainUnlinkedMarksToSubject(
        examId: String,
        classLevel: String,
        sourceSubjectId: String,
        targetSubjectId: String,
        targetSubjectName: String,
        onSuccess: () -> Unit = {}
    ) {
        if (!requireAdminWriteAccess()) return
        if (examId.isBlank() || sourceSubjectId.isBlank() || targetSubjectId.isBlank() ||
            sourceSubjectId == targetSubjectId
        ) {
            return
        }
        val allStudents = (studentsState.value as? UiState.Success)?.data.orEmpty()
        val classStudents = allStudents.filter { it.classLevel.equals(classLevel, ignoreCase = true) }
        val isRawKey = sourceSubjectId.startsWith("RAWKEY:")
        val rawBase = sourceSubjectId.removePrefix("RAWKEY:")
        val srcMarkKey = if (isRawKey) rawBase else "${examId}__${sourceSubjectId}"
        val srcContKey = "${srcMarkKey}__cont"
        val srcSumKey = "${srcMarkKey}__sum"

        val dstMarkKey = "${examId}__${targetSubjectId}"
        val dstContKey = "${dstMarkKey}__cont"
        val dstSumKey = "${dstMarkKey}__sum"

        val updatesByStudentId = linkedMapOf<String, Map<String, Any>>()
        classStudents.forEach { stu ->
            val srcCont = stu.examResults[srcContKey].orEmpty().trim()
            val srcSum = stu.examResults[srcSumKey].orEmpty().trim()
            val srcMark = stu.examResults[srcMarkKey].orEmpty().trim()
            val fallbackComputed = if (srcMark.isBlank() && (srcCont.isNotBlank() || srcSum.isNotBlank())) {
                if (isRawKey) {
                    val c = srcCont.toDoubleOrNull()
                    val s = srcSum.toDoubleOrNull()
                    if (c != null || s != null) ExamResultCalculator.formatMark((c ?: 0.0) + (s ?: 0.0)) else ""
                } else {
                    stu.examMarkRaw(examId, sourceSubjectId).trim()
                }
            } else srcMark
            if (srcCont.isBlank() && srcSum.isBlank() && fallbackComputed.isBlank()) {
                return@forEach
            }

            val dstHasAny = stu.examResults[dstMarkKey].orEmpty().isNotBlank() ||
                stu.examResults[dstContKey].orEmpty().isNotBlank() ||
                stu.examResults[dstSumKey].orEmpty().isNotBlank()

            val patch = linkedMapOf<String, Any>()
            if (!dstHasAny) {
                if (srcCont.isNotBlank()) patch["examResults.$dstContKey"] = srcCont.take(20)
                if (srcSum.isNotBlank()) patch["examResults.$dstSumKey"] = srcSum.take(20)
                if (fallbackComputed.isNotBlank()) patch["examResults.$dstMarkKey"] = fallbackComputed.take(20)
            }
            if (stu.examResults.containsKey(srcContKey)) patch["examResults.$srcContKey"] = ""
            if (stu.examResults.containsKey(srcSumKey)) patch["examResults.$srcSumKey"] = ""
            if (stu.examResults.containsKey(srcMarkKey)) patch["examResults.$srcMarkKey"] = ""

            if (patch.isNotEmpty()) {
                updatesByStudentId[stu.id] = patch
            }
        }

        if (updatesByStudentId.isEmpty()) {
            _feedbackMessage.value = "No unlinked marks found to merge for $classLevel"
            onSuccess()
            return
        }

        saveBatchUpdates(
            updatesByStudentId = updatesByStudentId,
            customSummary = "Regain Marks: $classLevel • $targetSubjectName (${updatesByStudentId.size} students)",
            customDetails = "Non-destructive recovery from unlinked ID ($sourceSubjectId) into $targetSubjectName ($targetSubjectId)",
            onSuccess = {
                _feedbackMessage.value = "Regained saved marks for ${updatesByStudentId.size} student(s) into '$targetSubjectName'"
                onSuccess()
            }
        )
    }

    // ─────────────────────────── SUBJECTS & FLEXIBLE FIELDS ───────────────────────────

    fun saveSubject(subject: SubjectDefinition, onSuccess: () -> Unit = {}) {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveSubjectDirect(schoolId, subject)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Saved subject '${subject.name}'"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not save subject."
            }
        }
    }

    fun addFieldToSubject(
        subject: SubjectDefinition,
        fieldLabel: String,
        fieldType: String,
        maxMarks: Long,
        onSuccess: () -> Unit = {}
    ) {
        if (!requireAdminWriteAccess()) return
        if (fieldLabel.isBlank()) return
        val newField = SubjectFieldDef(
            fieldId = generateShortId("sf"),
            label = fieldLabel.trim(),
            fieldType = fieldType,
            maxMarks = maxMarks
        )
        saveSubject(subject.copy(fields = subject.fields + newField), onSuccess)
    }

    fun updateFieldInSubject(
        subject: SubjectDefinition,
        updatedField: SubjectFieldDef,
        onSuccess: () -> Unit = {}
    ) {
        if (!requireAdminWriteAccess()) return
        val nextFields = subject.fields.map {
            if (it.fieldId == updatedField.fieldId) updatedField else it
        }
        saveSubject(subject.copy(fields = nextFields), onSuccess)
    }

    fun removeFieldFromSubject(subject: SubjectDefinition, fieldId: String) {
        if (!requireAdminWriteAccess()) return
        val nextFields = subject.fields.filterNot { it.fieldId == fieldId }
        saveSubject(subject.copy(fields = nextFields))
    }

    fun deleteSubject(subject: SubjectDefinition) {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteSubjectDirect(schoolId, subject.id)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Removed subject '${subject.name}'"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not remove subject."
            }
        }
    }

    fun saveCustomField(field: CustomFieldDef, onSuccess: () -> Unit = {}) {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveCustomFieldDirect(schoolId, field)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Saved field '${field.label}' in ${field.category}"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not save flexible field."
            }
        }
    }

    fun deleteCustomField(field: CustomFieldDef) {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteCustomFieldDirect(schoolId, field.id)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Removed field '${field.label}'"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not remove field."
            }
        }
    }

    // ─────────────────────────── ADMIN CONFIRMATION QUEUE ───────────────────────────

    fun approvePendingChange(change: PendingChangeRequest) {
        if (!requireAdminWriteAccess()) return
        val allStudents = (studentsState.value as? UiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.approvePendingChange(schoolId, change, activeActorName(), allStudents)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Confirmed: ${change.summary}"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Approval failed."
            }
        }
    }

    fun approveAllPendingChanges() {
        if (!requireAdminWriteAccess()) return
        val pending = ((pendingChangesState.value as? UiState.Success)?.data ?: emptyList())
            .filter { it.status == ChangeStatuses.PENDING }
        if (pending.isEmpty()) return
        val allStudents = (studentsState.value as? UiState.Success)?.data ?: emptyList()
        val adminName = activeActorName()

        viewModelScope.launch {
            _isSaving.value = true
            var approvedCount = 0
            pending.forEach { ch ->
                val res = repository.approvePendingChange(schoolId, ch, adminName, allStudents)
                if (res.isSuccess) approvedCount++
            }
            _isSaving.value = false
            _feedbackMessage.value = "Confirmed & applied $approvedCount pending change(s)"
        }
    }

    fun rejectPendingChange(change: PendingChangeRequest) {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.rejectPendingChange(schoolId, change.id, activeActorName())
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Rejected: ${change.summary}"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Rejection failed."
            }
        }
    }

    // ─────────────────────────── SCHOOL DETAILS, CHAT & PARENT NOTICES ───────────────────────────

    fun updateSchoolDetails(
        schoolName: String,
        emisCode: String,
        upazilaDistrict: String,
        defaultAcademicYear: Long,
        displaySchoolCode: String? = null
    ) {
        if (!requireAdminWriteAccess()) return
        val effectiveCodeForValidation = displaySchoolCode?.trim().orEmpty()
        SchoolDefaults.validateNonMasterIdentity(
            schoolId = schoolId,
            displayCode = effectiveCodeForValidation,
            emisCode = emisCode
        )?.let { msg ->
            _feedbackMessage.value = msg
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateSchoolDetails(
                schoolId = schoolId,
                schoolName = schoolName,
                emisCode = emisCode,
                upazilaDistrict = upazilaDistrict,
                defaultAcademicYear = defaultAcademicYear,
                displaySchoolCode = displaySchoolCode
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "School profile updated"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not save school profile."
            }
        }
    }

    fun updateDisplayCodeAndEmis(
        displayCode: String,
        emisCode: String,
        schoolName: String,
        onSaved: () -> Unit = {}
    ) {
        if (!requireAdminWriteAccess()) return
        val requestedCode = normalizeSchoolId(displayCode)
        if (!isMasterSchoolSession && requestedCode.isNotBlank() && SchoolDefaults.isReservedMasterCode(requestedCode)) {
            _feedbackMessage.value = "মাস্টার স্কুল কোড (${SchoolDefaults.SCHOOL_CODE}) সংরক্ষিত — অন্য স্কুলে ব্যবহার করা যাবে না।"
            return
        }
        val cleanDisplay = if (isMasterSchoolSession) SchoolDefaults.SCHOOL_CODE else normalizeSchoolId(schoolId)
        val cleanEmis = emisCode.trim()
        SchoolDefaults.validateNonMasterIdentity(
            schoolId = schoolId,
            displayCode = cleanDisplay,
            emisCode = cleanEmis
        )?.let { msg ->
            _feedbackMessage.value = msg
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateDisplayCodeAndEmis(
                schoolId = schoolId,
                displaySchoolCode = cleanDisplay,
                emisCode = cleanEmis,
                schoolName = schoolName
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "School ID ($cleanDisplay) & EMIS (${cleanEmis.ifBlank { "—" }}) saved with zero data loss."
                onSaved()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not update School ID & EMIS."
            }
        }
    }

    fun ensureCustomFieldsPresent(missingFields: List<CustomFieldDef>, onDone: (Int) -> Unit = {}) {
        if (!requireAdminWriteAccess()) return
        if (missingFields.isEmpty()) {
            onDone(0)
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            var added = 0
            missingFields.forEach { cf ->
                val res = repository.saveCustomFieldDirect(schoolId, cf)
                if (res.isSuccess) added++
            }
            _isSaving.value = false
            _feedbackMessage.value = "Added $added Govt Portal field(s) safely without modifying existing records."
            onDone(added)
        }
    }

    fun transferAdminRole(newAdminDeviceId: String, newAdminName: String) {
        if (!requireAdminWriteAccess()) return
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.transferAdminRole(schoolId, ws, newAdminDeviceId, newAdminName)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "$newAdminName is now the School Admin"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not transfer Admin role."
            }
        }
    }

    fun removeTeacherMember(member: SchoolTeacherMember, onSuccess: () -> Unit = {}) {
        if (!requireAdminWriteAccess()) return
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.removeTeacherMember(schoolId, ws, member)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Removed ${member.name} from Teachers Panel"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not remove teacher."
            }
        }
    }

    fun sendChatMessage(tag: String, text: String, onSuccess: () -> Unit = {}) {
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data
        viewModelScope.launch {
            val result = repository.sendSchoolMessage(
                schoolId = schoolId,
                workspace = ws,
                senderDeviceId = deviceId,
                senderName = activeActorName(),
                tag = tag,
                text = text
            )
            result.onSuccess { onSuccess() }
                .onFailure { err ->
                    _feedbackMessage.value = err.message ?: "Could not send message."
                }
        }
    }

    fun editChatMessage(messageId: String, newText: String, newTag: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.editSchoolMessage(schoolId, messageId, newText, newTag)
            result.onSuccess {
                _feedbackMessage.value = "Message updated"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not edit message."
            }
        }
    }

    fun deleteChatMessage(messageId: String) {
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data
        viewModelScope.launch {
            val result = repository.deleteSchoolMessage(schoolId, ws, messageId)
            result.onSuccess {
                _feedbackMessage.value = "Message deleted"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not delete message."
            }
        }
    }

    fun saveParentNotice(notice: ParentNotice, onSuccess: () -> Unit = {}) {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            val result = repository.saveParentNotice(schoolId, notice, activeActorName())
            result.onSuccess {
                _feedbackMessage.value = "Notice published to school notice board"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not save notice."
            }
        }
    }

    fun deleteParentNotice(notice: ParentNotice) {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            val result = repository.deleteParentNotice(schoolId, notice.id)
            result.onSuccess {
                _feedbackMessage.value = "Parent notice deleted"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not delete notice."
            }
        }
    }

    fun markNoticesRead(noticeIds: Collection<String>) {
        if (noticeIds.isEmpty()) return
        val normalized = buildSet {
            noticeIds.forEach { raw ->
                val clean = raw.trim()
                if (clean.isNotBlank()) {
                    add(clean)
                    val baseId = clean.removePrefix("notice_")
                    if (baseId.isNotBlank()) {
                        add(baseId)
                        add("notice_$baseId")
                    }
                }
            }
        }
        if (normalized.isEmpty()) return
        val next = _readNoticeIds.value + normalized
        _readNoticeIds.value = next
        storedAppContext?.let { AppPreferences.markNoticesRead(it, "${schoolId}_$teacherPhone", normalized) }
    }

    fun syncPendingWritesAndCheckUpdates(
        onComplete: (SchoolWorkspace?) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.syncPendingWritesAndCheckUpdates(schoolId)
            val ws = result.getOrNull()
            if (isAdminState.value && ws != null) {
                repository.reconcileAllMarksForWebSync(
                    schoolId = schoolId,
                    examConfigs = ws.examConfigs,
                    actorName = activeActorName()
                )
            }
            _isSaving.value = false
            result.onSuccess { fetchedWs ->
                _lastSyncError.value = null
                onComplete(fetchedWs)
            }.onFailure { err ->
                val msg = err.message ?: "Could not sync right now — edits remain saved locally."
                _lastSyncError.value = msg
                _feedbackMessage.value = msg
                onComplete(null)
            }
        }
    }

    fun runSyncDiagnostics(recentSchools: List<String> = emptyList()) {
        viewModelScope.launch {
            _isCheckingSync.value = true
            val wsConfigs = (schoolWorkspaceState.value as? UiState.Success)?.data?.examConfigs.orEmpty()
            var mirroredCount = 0
            if (isAdminState.value && wsConfigs.isNotEmpty()) {
                mirroredCount = repository.reconcileAllMarksForWebSync(
                    schoolId = schoolId,
                    examConfigs = wsConfigs,
                    actorName = activeActorName()
                ).getOrDefault(0)
            }
            val report = repository.runLiveSyncDiagnostics(
                schoolId = schoolId,
                academicYear = _selectedYear.value,
                candidateOtherRoomIds = recentSchools
            )
            _syncDiagnostics.value = report
            _isCheckingSync.value = false
            if (report.serverError == null) {
                _lastSyncError.value = null
                if (mirroredCount > 0) {
                    _feedbackMessage.value = "Synced & mirrored marks for $mirroredCount student(s) to cloud & website!"
                }
            } else {
                _lastSyncError.value = report.serverError
            }
        }
    }

    fun mergeSplitRoomIntoCurrent(
        sourceRoomId: String,
        recentSchools: List<String> = emptyList()
    ) {
        val cleanSource = normalizeSchoolId(sourceRoomId)
        if (cleanSource.length < 2 || cleanSource == schoolId) return
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data
        val currentName = ws?.schoolName?.ifBlank {
            if (isMasterSchoolSession) SchoolDefaults.SCHOOL_NAME_EN else schoolId
        } ?: if (isMasterSchoolSession) SchoolDefaults.SCHOOL_NAME_EN else schoolId
        val currentEmis = ws?.effectiveEmisCode().orEmpty()
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.migrateSchoolWorkspaceId(
                sourceSchoolId = cleanSource,
                targetSchoolId = schoolId,
                newEmisCode = currentEmis,
                newSchoolName = currentName,
                fallbackDeviceId = deviceId,
                fallbackAdminName = activeActorName()
            )
            _isSaving.value = false
            result.onSuccess { count ->
                _lastSyncError.value = null
                _feedbackMessage.value = if (count > 0) {
                    "Safely merged $count record(s) from room '$cleanSource' into '$schoolId' with zero data loss."
                } else {
                    "All records from room '$cleanSource' are already present in '$schoolId'."
                }
                runSyncDiagnostics(recentSchools)
            }.onFailure { err ->
                val msg = err.message ?: "Could not merge from room '$cleanSource'."
                _lastSyncError.value = msg
                _feedbackMessage.value = msg
            }
        }
    }

    fun buildWebsiteSyncPrompt(databaseId: String): String {
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data
        val displayCode = ws?.effectiveDisplaySchoolCode()
            ?: if (isMasterSchoolSession) SchoolDefaults.SCHOOL_CODE else schoolId
        val emis = ws?.effectiveEmisCode().orEmpty()
        val schoolTitle = ws?.schoolName?.ifBlank {
            if (isMasterSchoolSession) SchoolDefaults.SCHOOL_NAME_EN else schoolId
        } ?: if (isMasterSchoolSession) SchoolDefaults.SCHOOL_NAME_EN else schoolId
        val activeDriveEmail = ws?.driveOwnerEmail?.trim().orEmpty()
            .ifBlank {
                storedAppContext?.let { com.example.data.drive.GoogleDrivePhotoService.savedConnectedEmail(it) }.orEmpty()
            }
            .ifBlank { SchoolDefaults.DRIVE_PHOTO_OWNER_EMAIL }
        return """
Update/build the complete bilingual (Bangla + English) companion school management website for "$schoolTitle" ("My School" / "শিক্ষক খাতা") using Next.js (App Router) + React + Tailwind CSS + Firebase Web SDK, synced bidirectionally with the Android app with **ZERO DATA LOSS** (preserving all existing Firestore records and Google Drive photos on `$activeDriveEmail`).

1. EXACT FIREBASE CONNECTION & NAMED DATABASE:
- Firebase Project ID: `gen-lang-client-0998631791`
- Named Firestore Database ID: `$databaseId`
  `const db = getFirestore(app, process.env.NEXT_PUBLIC_FIREBASE_DATABASE_ID || "$databaseId");`
- School ID (`schoolId`): `$schoolId` (display code `"$displayCode"`, EMIS `"$emis"`). Never run `collection(db, "schools")` list query.

2. EXACT STUDENT PROFILE & ATTENDANCE FIELD NAMES (FIXES BLANK FATHER/MOTHER/ATTENDANCE/PHOTO):
- In `schools/$schoolId/students/{studentId}`, read exact Android Firestore field names (with legacy fallbacks):
  - Name: `studentNameBn || studentNameEn || name` (normalize Bangla Unicode with `.normalize("NFC")` everywhere so `সাদিয়া` and `সাদিয়া` always match!)
  - Unique ID: `uniqueStudentId` (e.g., `STU_2026_001`)
  - Parents: `fatherNameEn || fatherName || "—"` and `motherNameEn || motherName || "—"` (never read only `fatherName`/`motherName` because Android saves `fatherNameEn` & `motherNameEn`!)
  - Attendance: `Number(daysPresent || 0)` / `Number(totalSchoolDays || 0)` (do NOT read `attendedDays`/`totalDays`!)
  - Mobile & Birth Reg: `guardianPhone || phone`, `birthRegistrationNo`, `nidNumber`, `address`
  - Photo: Check `student.drivePhotoFileId` (render via `/api/drive-photo?fileId=${'$'}{student.drivePhotoFileId}` proxy and fallback to `https://drive.google.com/thumbnail?id=${'$'}{id}&sz=w400`), else `student.photoBase64` (`data:image/jpeg;base64,...`).

3. CRITICAL MARKSHEET SYNC FIX — SHOW 100% OF SAVED NUMBERS FROM THE ANDROID APP:
- **STOP USING HARDCODED SUBJECT LISTS (`[b1]`, `[e1]`, `[m1]`, `[p1]`):** If your website renders hardcoded default subjects (like `বাংলা [b1]`, `বাংলাদেশ ও বিশ্বপরিচয় [b1]`, `শারীরিক ও মানসিক স্বাস্থ্য শিক্ষা [p1]`) instead of `schools/$schoolId.examConfigs`, ALL mark lookups fail (`–`) because Android saves marks against the real Firestore `spec.subjectId` (`es_...`) inside `schools/$schoolId.examConfigs`!
  - You MUST read `schools/$schoolId` -> `examConfigs` (3 exams: `exam_1`, `exam_2`, `exam_3`, normalized in order), filter `exam.subjects` by `appliesToClass(student.classLevel)` (`"All Classes"`, `"Grades 3–5"`, `"Grades Pre–2"`, or comma-separated class names like `"Class 3"`), and ONLY use defaults if `exam.subjects` is completely empty!
- **Merge BOTH Firestore Mark Sources + Sibling Roll Match:** Listen to BOTH `schools/$schoolId/students` and `schools/$schoolId/studentMarks`. For every student, merge `studentMarks[student.id]?.marks` ON TOP OF `student.examResults` (`mergedMarks = { ...stringifyNonBlank(student.examResults), ...stringifyNonBlank(studentMarks[student.id]?.marks) }`). Also, if multiple student docs share the same `(Number(academicYear || 2026), normalizeClass(classLevel), normalizeRoll(rollNumber))` and one doc has empty marks while a sibling doc has saved marks, surface/merge read-only marks from the matching doc and `studentMarks`! Always coerce Firestore number values (`85`, `42.5`) to trimmed strings.
- **Exact Android Candidate-ID Resolution (DO NOT look up `spec.subjectId` alone!):** For a subject `spec` inside `exam` (`examId`: `"exam_1"`, `"exam_2"`, `"exam_3"`), build `candidateIds` in this priority order:
  1) `spec.subjectId || spec.id`
  2) `termUniqueCode` = `${'$'}{baseCode}_${'$'}{term2Digits}_${'$'}{academicYear}` (e.g., `b3_01_2026`, `b3_02_2026`, `b3_03_2026`, where Term 1=`01`, Term 2=`02`, Term 3=`03`)
  3) `spec.subjectCode` (base code, e.g. `b3`, `e3`, `m3`, `s3`, `g3`, `p3`, `r3`, `a3`)
  4) All entries in `spec.aliasSubjectIds || []`
  5) **Subject Name / Cross-Term ID Fallback:** Check if `mergedMarks` has any non-blank key `${'$'}{examId}__<id>(__cont|__sum)?` whose `<id>` belongs to another term's subject (or `schools/$schoolId/subjects`) with the same normalized `.normalize("NFC").replace(/\s+/g, "").toLowerCase()` subjectName or baseCode.
  6) **Raw Mark Keys Diagnostic:** If a student has non-empty `mergedMarks` for an `examId` but a row still resolves to `—`, show a small expandable "Unmatched Raw Mark Keys" diagnostic pill inside the marksheet showing the exact raw keys & values so hidden keys are immediately visible and linkable.
- **Resolve Total, Continuous (`__cont`), Summative (`__sum`), Independent `ABS`, `"ABS+ F"`, and Held-Exam `"F"`:**
  - Check keys `${'$'}{examId}__${'$'}{cid}`, `${'$'}{examId}__${'$'}{cid}__cont`, `${'$'}{examId}__${'$'}{cid}__sum` across all `candidateIds` (independently resolving `__cont` & `__sum` if split across IDs).
  - Independent `ABS` token check (`"AB"`, `"ABS"`, `"Absent"` case-insensitive): `__cont` and `__sum` can be independently marked absent (`contAbsent`, `sumAbsent`). Absent part counts as `0` marks (`total = Number(contAbsent ? 0 : cont || 0) + Number(sumAbsent ? 0 : sum || 0)`).
  - **Held-Exam Missing Rule (Pending নয় Fail):** Compute `heldExamIds` per class (any term with >=1 mark/ABS entry across the class, plus earlier terms if a later term has entries). If `examId` is in `heldExamIds` and a student has neither `ABS` nor numeric marks for a subject, treat that missing subject as **Fail (`"F"`, `0` marks, `0.00` GPA, `+1 F`)** — NEVER `"Pending"`. Only completely unheld future terms stay `"—"`.
  - **Subject Evaluation (`ABS+ F` vs Pass vs Fail):** If both parts are `ABS` (or total `< effectivePassMarks` with any `ABS` part), display **`"ABS+ F"`** in **red** (`0.00` GPA, `+1 F`). If a student has one part `ABS` (e.g. `Cont: ABS`) and the other part scores enough that `total >= effectivePassMarks`, the subject **PASSES** with normal grade & GPA!
- **Fix Duplicate Subject Code Bug (`[b1]` on BGS & Wrong Class Number!):** When auto-suggesting base codes for subjects, ALWAYS check `"বিশ্ব"` / `"পরিচয়"` / `"social"` / `"bgs"` BEFORE `"বাংলা"`, so `বাংলাদেশ ও বিশ্বপরিচয়` receives `g`, NEVER `b`. And pass the student's actual `classLevel` (e.g. `Class 3` -> suffix `3` -> `b3`, `e3`, `m3`, `s3`, `g3`, `p3`, `r3`, `a3`)!

4. EXACT ANDROID MARKSHEET TABLE PARITY, 3-TERM AVERAGE, MERIT RANKING & DIRECT EDIT:
- **Exact Android 3-Term Marksheet Table Layout:** Render the exact same comprehensive table layout as the Android app:
  - Columns: `Subject | Full | ১ম প্রান্তিক পরীক্ষা (Cont. | Sum. | Total) | ২য় প্রান্তিক পরীক্ষা (Cont. | Sum. | Total) | ৩য় প্রান্তিক পরীক্ষা (Cont. | Sum. | Total) | Annual Avg | Grade Status`
  - **3-Term `Annual Avg` & `Grade Status`:** Any term that is `ABS` or missing in a held exam contributes `0.0` to `(t1 + t2 + t3) / heldCount` (so e.g. `Term1=80, Term2=ABS, Term3=70` -> `150 / 3 = 50`). In `Grade Status`, show **`"ABS+ F"`** in **red** if ANY held term has `ABS+ F`, else **`"F"` (Fail)** in **red** if ANY held term failed, else normal annual grade.
  - Footer `Total` row summing `Full`, each term's `Cont. | Sum. | Total`, `Annual Avg`, overall outcome (`PASS` / `FAIL` in red + GPA `0.00` on fail even if all subjects absent), and prominent **`Next-Class Merit Position`** badge (`1st`, `2nd`...).
  - **All-Absent Merit Ranking:** All-absent or all-missing-in-held-exam students evaluate to `FAIL (GPA 0.00)` with `F` counted per subject across held terms, automatically ranking them behind all students with fewer `F`s under 0-F priority sorting.
- **Working Direct `"নম্বর যোগ / সম্পাদনা (Add / Edit Marks)"` Inside Every Student Marksheet:**
  - Clicking `"নম্বর যোগ / সম্পাদনা"` opens an inline interactive marks editor panel directly inside the Student Marksheet card (with Term 1 / Term 2 / Term 3 selector), listing all class subjects in exact order with `fullMarks` (`50`/`100`) and Unique Code (`b3_01_2026`, `b3_02_2026`, `b3_03_2026`).
  - Keep BOTH numeric inputs (**Continuous (ধারাবাহিক)** & **Summative (সামষ্টিক)**) editable alongside independent **`Cont: ABS`**, **`Sum: ABS`**, and full-subject **`Absent`** toggles, live Total / `"ABS+ F"` / Pass preview, and strict validation (`numeric part <= fullMarks`, combined `cont + sum <= fullMarks`).
  - Saving dual-writes `${'$'}{examId}__${'$'}{spec.subjectId}`, `__cont`, `__sum` to `schools/$schoolId/students/{id}.examResults` AND `schools/$schoolId/studentMarks/{id}.marks`, archives overwritten marks to `archivedMarks`, and logs to `auditLogs`.
- **Mobile Keyboard & Performance:** On input `onFocus`, call `scrollIntoView({ behavior: "smooth", block: "center" })` with `pb-60` bottom padding. Use a single shared Firestore listener + memoized per-student summary updates so typing has zero lag.

5. TEACHERS PANEL PARITY (PHOTO + IPEMIS ID + ADMIN-ONLY EDIT + CR80 TEACHER ID CARD PDF/PRINT):
- Extend `schools/$schoolId.teachers[]` entries with optional fields (keeping all legacy accounts working): `ipemisId`, `photoDriveUrl`, `photoBase64` (compact portrait JPEG < 45KB fallback), `nameEn`, `nameBn`, `phoneNumber`, `designation`, `classTeacherOf`, `approvalStatus`.
- **Teacher Photo & IPEMIS ID:** In Teacher Profile edit modal, provide **Gallery/File Upload** (auto-compressed & synced) OR **Google Drive URL** input with live preview + clear button, plus an **IPEMIS ID** field (`ipemisId`). Display teacher photos (avatars) & IPEMIS ID in the Teachers Panel list and Teacher Profile modal.
- **Admin-Only `'Edit Profile'` on Every Teacher Row:** Strictly when `currentUser.role === "ADMIN"` (`isAdmin === true`), display an **`Edit Profile`** button beside **EVERY** teacher's row in the Teachers Panel (and inside their profile modal) so the Admin can edit & save any teacher's Bangla/English Name, Designation, Mobile, Class Duty, **IPEMIS ID**, and **Photo**. Regular teachers must NOT see `'Edit Profile'` next to other teachers (only their own `'Edit My Profile'`).
- **Teacher ID Card Generator & Print / Save PDF:** Inside **every teacher's profile**, add a **`Generate ID Card`** button opening a crisp Teacher Identity Card preview (School Name BN/EN, Code & EMIS, Gold `শিক্ষক পরিচিতি পত্র • TEACHER ID CARD` ribbon, 3:4 portrait photo, Bangla + English Name, Designation badge, IPEMIS ID, Mobile, Class Duty) with **`Print / Save PDF`** (`window.print()` `@page` exact CR80 `54mm × 85.6mm` Front & Back with cut guides on A4) and Download PDF buttons.
- Auto-fill **"Class Teacher / শ্রেণি শিক্ষক"** and **"Head Teacher / প্রধান শিক্ষক"** signatures on all Student Marksheets & PDFs from teacher profiles.
        """.trimIndent()
    }

    private var syncedTeacherRosterOnce = false

    fun ensureLoggedInTeacherInRoster(workspace: SchoolWorkspace) {
        if (syncedTeacherRosterOnce || teacherName.isBlank()) return
        syncedTeacherRosterOnce = true
        viewModelScope.launch {
            repository.ensureLoggedInTeacherPresence(
                schoolId = schoolId,
                existingWorkspace = workspace,
                deviceId = deviceId,
                teacherName = teacherName,
                teacherPhone = teacherPhone
            )
        }
    }

    fun saveAppUpdateMetadata(
        latestVersionCode: Long,
        latestVersionName: String,
        updateUrl: String,
        releaseNotes: String,
        onSuccess: () -> Unit = {}
    ) {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveAppUpdateMetadata(
                schoolId = schoolId,
                latestVersionCode = latestVersionCode,
                latestVersionName = latestVersionName,
                updateUrl = updateUrl,
                releaseNotes = releaseNotes
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "App update link & version saved for all teachers"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not save app update info."
            }
        }
    }

    fun migrateLegacyRecordsIfAny() {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.migrateLegacyUserIfPresent(schoolId, activeActorName())
            _isSaving.value = false
            result.onSuccess { count ->
                if (count > 0) {
                    _feedbackMessage.value = "Imported $count student(s) from your previous app version into School $schoolId"
                } else {
                    _feedbackMessage.value = "No earlier v1.0 student records found to import."
                }
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Legacy import failed."
            }
        }
    }

    fun migrateSchoolCode(
        targetSchoolId: String,
        newEmisCode: String,
        newSchoolName: String,
        onMigrated: (newSchoolId: String, copiedDocs: Int) -> Unit
    ) {
        if (!requireAdminWriteAccess()) return
        val cleanTarget = normalizeSchoolId(targetSchoolId)
        if (!isMasterSchoolSession) {
            SchoolDefaults.validateNonMasterIdentity(
                schoolId = schoolId,
                displayCode = cleanTarget,
                emisCode = newEmisCode
            )?.let { msg ->
                _feedbackMessage.value = msg
                return
            }
        }
        viewModelScope.launch {
            _isSaving.value = true
            storedAppContext?.let { ctx ->
                LocalPhotoStore.migrateSchoolPhotos(ctx, schoolId, cleanTarget)
            }
            val result = repository.migrateSchoolWorkspaceId(
                sourceSchoolId = schoolId,
                targetSchoolId = cleanTarget,
                newEmisCode = newEmisCode,
                newSchoolName = newSchoolName,
                fallbackDeviceId = deviceId,
                fallbackAdminName = teacherName
            )
            _isSaving.value = false
            result.onSuccess { count ->
                _feedbackMessage.value = if (cleanTarget == schoolId) {
                    "Updated School Code ($cleanTarget) & EMIS ($newEmisCode)."
                } else {
                    "Safely migrated $count record(s) to School Code $cleanTarget & EMIS $newEmisCode with zero data loss."
                }
                onMigrated(cleanTarget, count)
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Migration to $targetSchoolId failed."
            }
        }
    }

    fun autoApplyOfficialCodeIfNeeded(
        context: Context,
        workspace: SchoolWorkspace,
        isAdmin: Boolean,
        onMigrated: (newSchoolId: String) -> Unit
    ) {
        // Never auto-apply Master School (139783) codes/EMIS onto non-master or newly created schools.
        if (!SchoolDefaults.isMasterSchool(schoolId)) return
        if (!isAdmin && workspace.teachers.size > 1) return
        if (AppPreferences.hasAutoAppliedOfficial139783(context)) return
        val needsCodeChange = !schoolId.equals(SchoolDefaults.SCHOOL_CODE, ignoreCase = true)
        val needsEmisChange = workspace.emisCode.trim() != SchoolDefaults.EMIS_CODE
        if (!needsCodeChange && !needsEmisChange) {
            AppPreferences.markAutoAppliedOfficial139783(context)
            return
        }
        migrateSchoolCode(
            targetSchoolId = SchoolDefaults.SCHOOL_CODE,
            newEmisCode = SchoolDefaults.EMIS_CODE,
            newSchoolName = workspace.schoolName.ifBlank { SchoolDefaults.SCHOOL_NAME_EN }
        ) { newId, _ ->
            AppPreferences.markAutoAppliedOfficial139783(context)
            onMigrated(newId)
        }
    }

    suspend fun testDriveConnection(
        context: Context,
        accessToken: String,
        accountEmail: String
    ): DriveConnectionTestResult {
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data
        val wsFolderId = if (ws?.driveOwnerEmail.equals(accountEmail, ignoreCase = true)) {
            ws?.drivePhotoFolderId.orEmpty()
        } else ""
        val res = GoogleDrivePhotoService.testDriveConnection(
            context = context,
            accessToken = accessToken,
            accountEmail = accountEmail,
            schoolId = schoolId,
            existingRootFolderId = wsFolderId
        )
        _driveTestStatus.value = res
        if (res.ok) {
            _lastDriveError.value = null
            if (res.folderId.isNotBlank() &&
                (wsFolderId != res.folderId || !ws?.driveOwnerEmail.equals(res.accountEmail, ignoreCase = true))
            ) {
                repository.updateWorkspaceDriveSettings(
                    schoolId = schoolId,
                    drivePhotoFolderId = res.folderId,
                    driveOwnerEmail = res.accountEmail
                )
            }
        } else {
            _lastDriveError.value = res.message
        }
        return res
    }

    suspend fun linkDriveWorkspaceFolder(
        accessToken: String,
        accountEmail: String
    ): Result<String> {
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data
        val wsFolderId = if (ws?.driveOwnerEmail.equals(accountEmail, ignoreCase = true)) {
            ws?.drivePhotoFolderId.orEmpty()
        } else ""
        val folderRes = GoogleDrivePhotoService.ensureSchoolFolder(
            accessToken = accessToken,
            schoolId = schoolId,
            existingFolderId = wsFolderId
        )
        folderRes.onSuccess { folderId ->
            _lastDriveError.value = null
            repository.updateWorkspaceDriveSettings(
                schoolId = schoolId,
                drivePhotoFolderId = folderId,
                driveOwnerEmail = accountEmail
            )
        }.onFailure { err ->
            val msg = err.message ?: "Could not access Google Drive folder."
            _lastDriveError.value = msg
        }
        return folderRes
    }

    suspend fun syncStudentPhotoToDriveWithToken(
        context: Context,
        student: StudentRecord,
        jpegBytes: ByteArray,
        accessToken: String,
        accountEmail: String
    ): Result<DrivePhotoUploadResult> {
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data
        val wsFolderId = ws?.drivePhotoFolderId.orEmpty()
        val wsOwnerEmail = ws?.driveOwnerEmail.orEmpty()
        val uploadRes = GoogleDrivePhotoService.uploadStudentPhoto(
            accessToken = accessToken,
            accountEmail = accountEmail,
            schoolId = schoolId,
            student = student,
            jpegBytes = jpegBytes,
            existingRootFolderId = if (wsOwnerEmail.equals(accountEmail, ignoreCase = true)) wsFolderId else ""
        )
        uploadRes.onSuccess { res ->
            _lastDriveError.value = null
            if (wsFolderId != res.folderId || !wsOwnerEmail.equals(res.accountEmail, ignoreCase = true)) {
                repository.updateWorkspaceDriveSettings(
                    schoolId = schoolId,
                    drivePhotoFolderId = res.folderId,
                    driveOwnerEmail = res.accountEmail
                )
            }
            if (student.id.isNotBlank()) {
                repository.updateStudentDrivePhotoRefs(
                    schoolId = schoolId,
                    studentId = student.id,
                    fileId = res.fileId,
                    folderId = res.folderId,
                    accountEmail = res.accountEmail
                )
            }
        }.onFailure { err ->
            val msg = err.message ?: "Google Drive photo upload failed."
            if (msg.contains("401") || msg.contains("403") || msg.contains("expired", ignoreCase = true) ||
                msg.contains("insufficient", ignoreCase = true)
            ) {
                GoogleDrivePhotoService.clearCachedAuth(context)
            }
            _lastDriveError.value = msg
        }
        return uploadRes
    }

    fun deleteStudentPhotoEverywhere(
        context: Context,
        student: StudentRecord,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            LocalPhotoStore.deleteStudentPhoto(context, schoolId, student)
            val fileId = student.drivePhotoFileId.trim()
            if (fileId.isNotBlank()) {
                val auth = com.example.data.drive.GoogleDrivePhotoService.authorizeDrive(context)
                if (auth is com.example.data.drive.DriveAuthOutcome.Authorized) {
                    com.example.data.drive.GoogleDrivePhotoService.deletePhoto(auth.accessToken, fileId)
                }
                if (student.id.isNotBlank()) {
                    repository.updateStudentDrivePhotoRefs(
                        schoolId = schoolId,
                        studentId = student.id,
                        fileId = "",
                        folderId = student.drivePhotoFolderId,
                        accountEmail = ""
                    )
                }
            }
            _feedbackMessage.value = "Photo deleted from phone & Google Drive."
            onComplete()
        }
    }

    fun syncAllLocalPhotosToDrive(
        context: Context,
        accessToken: String,
        accountEmail: String,
        onlyUnsyncedForAccount: Boolean = true,
        extraSchoolIds: List<String> = emptyList(),
        onComplete: (uploaded: Int, skipped: Int, failed: Int) -> Unit = { _, _, _ -> }
    ) {
        if (_photoSyncProgress.value.isSyncing) return
        viewModelScope.launch {
            _isSaving.value = true
            _lastDriveError.value = null
            val allYearStudents = repository.fetchAllStudentsOnce(schoolId)
                .ifEmpty { (studentsState.value as? UiState.Success)?.data.orEmpty() }
            if (allYearStudents.isEmpty()) {
                _isSaving.value = false
                _feedbackMessage.value = "No students found to sync."
                onComplete(0, 0, 0)
                return@launch
            }

            val folderLinkRes = linkDriveWorkspaceFolder(accessToken, accountEmail)
            if (folderLinkRes.isFailure) {
                val errMsg = folderLinkRes.exceptionOrNull()?.message
                    ?: "Could not access Google Drive folder."
                if (errMsg.contains("401") || errMsg.contains("403") || errMsg.contains("expired", ignoreCase = true) ||
                    errMsg.contains("insufficient", ignoreCase = true)
                ) {
                    GoogleDrivePhotoService.clearCachedAuth(context)
                }
                _lastDriveError.value = errMsg
                _isSaving.value = false
                _feedbackMessage.value = errMsg
                onComplete(0, 0, allYearStudents.size)
                return@launch
            }

            val candidates = allYearStudents.filter { stu ->
                val alreadyOnThisAccount = stu.drivePhotoFileId.isNotBlank() &&
                    (stu.drivePhotoAccountEmail.isBlank() || stu.drivePhotoAccountEmail.equals(accountEmail, ignoreCase = true))
                !(onlyUnsyncedForAccount && alreadyOnThisAccount && stu.photoBase64.isBlank())
            }

            val total = candidates.size
            if (total == 0) {
                _isSaving.value = false
                val alreadyCount = allYearStudents.count { it.drivePhotoFileId.isNotBlank() }
                _feedbackMessage.value = "All $alreadyCount student photo(s) are already synced with Google Drive ($accountEmail)."
                onComplete(0, allYearStudents.size, 0)
                return@launch
            }

            _photoSyncProgress.value = PhotoSyncProgress(
                isSyncing = true,
                processed = 0,
                total = total
            )

            var uploaded = 0
            var skipped = allYearStudents.size - candidates.size
            var failed = 0
            var firstFailureMsg: String? = null
            candidates.forEachIndexed { idx, stu ->
                val existingBytes = LocalPhotoStore.findExistingStudentPhotoBytes(
                    context = context,
                    schoolId = schoolId,
                    student = stu,
                    extraSchoolIds = extraSchoolIds
                )
                if (existingBytes == null || existingBytes.isEmpty()) {
                    skipped++
                } else {
                    val res = syncStudentPhotoToDriveWithToken(
                        context = context,
                        student = stu,
                        jpegBytes = existingBytes,
                        accessToken = accessToken,
                        accountEmail = accountEmail
                    )
                    if (res.isSuccess) {
                        uploaded++
                    } else {
                        failed++
                        if (firstFailureMsg == null) {
                            firstFailureMsg = res.exceptionOrNull()?.message
                        }
                    }
                }
                _photoSyncProgress.value = PhotoSyncProgress(
                    isSyncing = true,
                    processed = idx + 1,
                    total = total,
                    uploaded = uploaded,
                    skipped = skipped,
                    failed = failed
                )
            }

            _photoSyncProgress.value = PhotoSyncProgress(isSyncing = false)
            _isSaving.value = false
            if (failed > 0 && !firstFailureMsg.isNullOrBlank()) {
                _lastDriveError.value = firstFailureMsg
            }
            _feedbackMessage.value = if (failed == 0) {
                "Synced $uploaded existing profile photo(s) to Google Drive ($accountEmail). Skipped $skipped without local photo."
            } else {
                val detail = firstFailureMsg?.let { ": $it" }.orEmpty()
                "Uploaded $uploaded photo(s), $failed failed$detail"
            }
            onComplete(uploaded, skipped, failed)
        }
    }

    // ─────────────────────────── AUDIT LOGGING, SNAPSHOTS, ID MIGRATION & PROFILE/APPROVAL ───────────────────────────

    private fun logAuditEvent(
        actionType: String,
        targetId: String,
        summary: String,
        beforeJson: String = "",
        afterJson: String = ""
    ) {
        val role = if (isAdminState.value) TeacherRoles.ADMIN else TeacherRoles.USER
        val actor = activeActorName()
        viewModelScope.launch {
            repository.recordAuditLog(
                schoolId = schoolId,
                entry = AuditLogEntry(
                    schoolId = schoolId,
                    actorName = actor,
                    actorRole = role,
                    actionType = actionType,
                    targetId = targetId,
                    summary = summary,
                    beforePayloadJson = beforeJson,
                    afterPayloadJson = afterJson,
                    undone = false,
                    createdAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun savePreOperationSnapshot(
        title: String,
        filterClassLevel: String? = null,
        targetStudentIds: Set<String>? = null
    ) {
        if (!requireDataInputAccess()) return
        val currentStudents = (studentsState.value as? UiState.Success)?.data.orEmpty()
        val scopedStudents = currentStudents.filter { stu ->
            if (stu.id.isBlank()) return@filter false
            val matchesClass = filterClassLevel.isNullOrBlank() ||
                stu.classLevel.equals(filterClassLevel, ignoreCase = true)
            val matchesId = targetStudentIds.isNullOrEmpty() || stu.id in targetStudentIds
            matchesClass && matchesId
        }
        if (scopedStudents.isEmpty()) return
        val actor = activeActorName()
        val states = scopedStudents.map { stu ->
            PersistentUndoStudentState(
                id = stu.id,
                uniqueStudentId = stu.uniqueStudentId,
                academicYear = stu.academicYear,
                classLevel = stu.classLevel,
                rollNumber = stu.rollNumber,
                nextYearRollNumber = stu.nextYearRollNumber,
                promotionStatus = stu.promotionStatus,
                isDeleted = stu.deleted,
                examResults = stu.examResults
            )
        }
        val payload = PersistentUndoPayload(
            snapshotId = generateShortId("undo"),
            title = title,
            actionType = "BULK_EDIT",
            schoolId = schoolId,
            sourceYear = _selectedYear.value,
            targetYear = _selectedYear.value,
            createdStudentIds = emptyList(),
            students = states,
            createdAtMs = System.currentTimeMillis()
        )
        val encoded = PersistentUndoCodec.encode(payload)
        _localUndoSnapshot.value = payload
        storedAppContext?.let { ctx ->
            AppPreferences.saveLastUndoSnapshotJson(ctx, schoolId, encoded)
        }
        viewModelScope.launch(Dispatchers.Default) {
            repository.createSystemSnapshot(
                schoolId = schoolId,
                entry = SystemSnapshotEntry(
                    schoolId = schoolId,
                    title = title,
                    createdByName = actor,
                    payloadJson = encoded,
                    studentCount = scopedStudents.size.toLong(),
                    createdAtMs = payload.createdAtMs
                )
            )
        }
    }

    fun approveTeacherSignup(member: SchoolTeacherMember) {
        if (!isAdminState.value) return
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.setTeacherApprovalStatus(schoolId, ws, member, TeacherApprovalStatuses.APPROVED)
            _isSaving.value = false
            res.onSuccess {
                logAuditEvent(
                    actionType = AuditActionTypes.TEACHER_APPROVAL,
                    targetId = member.phoneNumber.ifBlank { member.deviceId },
                    summary = "Approved teacher ${member.effectiveDisplayName()}"
                )
                _feedbackMessage.value = "${member.effectiveDisplayName()} approved!"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not approve teacher."
            }
        }
    }

    fun rejectTeacherSignup(member: SchoolTeacherMember) {
        if (!isAdminState.value) return
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.setTeacherApprovalStatus(schoolId, ws, member, TeacherApprovalStatuses.REJECTED)
            _isSaving.value = false
            res.onSuccess {
                logAuditEvent(
                    actionType = AuditActionTypes.TEACHER_APPROVAL,
                    targetId = member.phoneNumber.ifBlank { member.deviceId },
                    summary = "Declined teacher ${member.effectiveDisplayName()}"
                )
                _feedbackMessage.value = "${member.effectiveDisplayName()} marked as declined."
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not update teacher status."
            }
        }
    }

    fun approveGuardianAccount(account: GuardianAccountMember) {
        if (!isAdminState.value) return
        val admin = activeActorName()
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.setGuardianApprovalStatus(
                schoolId = schoolId,
                guardianDocId = account.effectiveDocId(),
                status = TeacherApprovalStatuses.APPROVED,
                adminName = admin
            )
            _isSaving.value = false
            res.onSuccess {
                logAuditEvent(
                    actionType = AuditActionTypes.TEACHER_APPROVAL,
                    targetId = account.phoneNumber.ifBlank { account.effectiveDocId() },
                    summary = "Approved guardian ${account.phoneNumber} (${account.studentPreview})"
                )
                _feedbackMessage.value = "Guardian ${account.phoneNumber} approved!"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not approve guardian account."
            }
        }
    }

    fun rejectGuardianAccount(account: GuardianAccountMember) {
        if (!isAdminState.value) return
        val admin = activeActorName()
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.setGuardianApprovalStatus(
                schoolId = schoolId,
                guardianDocId = account.effectiveDocId(),
                status = TeacherApprovalStatuses.REJECTED,
                adminName = admin
            )
            _isSaving.value = false
            res.onSuccess {
                logAuditEvent(
                    actionType = AuditActionTypes.TEACHER_APPROVAL,
                    targetId = account.phoneNumber.ifBlank { account.effectiveDocId() },
                    summary = "Declined/revoked guardian ${account.phoneNumber}"
                )
                _feedbackMessage.value = "Guardian ${account.phoneNumber} marked as declined."
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not update guardian status."
            }
        }
    }

    fun deleteGuardianAccount(account: GuardianAccountMember) {
        if (!isAdminState.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.deleteGuardianAccount(schoolId, account.effectiveDocId())
            _isSaving.value = false
            res.onSuccess {
                logAuditEvent(
                    actionType = AuditActionTypes.TEACHER_APPROVAL,
                    targetId = account.phoneNumber.ifBlank { account.effectiveDocId() },
                    summary = "Removed guardian account ${account.phoneNumber}"
                )
                _feedbackMessage.value = "Guardian account ${account.phoneNumber} removed."
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not remove guardian account."
            }
        }
    }

    fun approvePinAccountAndIssuePin(
        targetAccount: PinAccountRecord,
        newPin: String,
        onSuccess: (PinAccountRecord) -> Unit = {}
    ) {
        if (!isAdminState.value) {
            _feedbackMessage.value = "Only the School Admin can issue or approve PINs."
            return
        }
        if (targetAccount.isPrimaryAdmin) {
            _feedbackMessage.value = "Primary Admin PIN is protected and cannot be modified via PIN Vault."
            return
        }
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data
        val allStudents = allYearsStudentsState.value.ifEmpty {
            (studentsState.value as? UiState.Success)?.data.orEmpty()
        }
        val adminName = activeActorName()
        val wasAlreadyApprovedOrReset = targetAccount.normalizedStatus() == TeacherApprovalStatuses.APPROVED ||
            targetAccount.normalizedRequestType() == PinRequestTypes.PIN_RESET
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.approvePinAccountAndIssuePin(
                schoolId = schoolId,
                workspace = ws,
                targetAccount = targetAccount,
                newPin = newPin,
                adminName = adminName,
                allStudents = allStudents
            )
            _isSaving.value = false
            res.onSuccess { updated ->
                val action = if (wasAlreadyApprovedOrReset) {
                    AuditActionTypes.PIN_RESET
                } else {
                    AuditActionTypes.PIN_APPROVED
                }
                val roleLabel = if (updated.normalizedRole() == PinAccountRoles.GUARDIAN) "Guardian" else "Teacher"
                logAuditEvent(
                    actionType = action,
                    targetId = updated.effectiveDocId(),
                    summary = "${if (action == AuditActionTypes.PIN_RESET) "Issued new PIN" else "Approved & issued PIN"} for $roleLabel ${updated.fullName} (${updated.phoneNumber})"
                )
                _feedbackMessage.value = "PIN issued & activated for ${updated.fullName}."
                onSuccess(updated)
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not issue PIN."
            }
        }
    }

    fun rejectPinAccountRequest(targetAccount: PinAccountRecord) {
        if (!isAdminState.value) return
        if (targetAccount.isPrimaryAdmin) return
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data
        val adminName = activeActorName()
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.rejectPinAccountRequest(
                schoolId = schoolId,
                workspace = ws,
                targetAccount = targetAccount,
                adminName = adminName
            )
            _isSaving.value = false
            res.onSuccess {
                logAuditEvent(
                    actionType = AuditActionTypes.PIN_REJECTED,
                    targetId = targetAccount.effectiveDocId(),
                    summary = "Declined ${targetAccount.normalizedRole().lowercase()} PIN request for ${targetAccount.fullName} (${targetAccount.phoneNumber})"
                )
                _feedbackMessage.value = "${targetAccount.fullName} marked as declined."
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not update PIN request status."
            }
        }
    }

    fun deletePinAccountRequest(targetAccount: PinAccountRecord) {
        if (!isAdminState.value) return
        if (targetAccount.isPrimaryAdmin) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.deletePinAccountRecord(schoolId, targetAccount)
            _isSaving.value = false
            res.onSuccess {
                logAuditEvent(
                    actionType = AuditActionTypes.PIN_REJECTED,
                    targetId = targetAccount.effectiveDocId(),
                    summary = "Removed PIN account record for ${targetAccount.fullName} (${targetAccount.phoneNumber})"
                )
                _feedbackMessage.value = "Removed account record for ${targetAccount.fullName}."
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not remove PIN account."
            }
        }
    }

    fun observeCurrentUserPinAccount(role: String, phone: String): Flow<PinAccountRecord?> =
        repository.observePinAccount(schoolId, role, phone)

    fun forceLogoutPinAccount(
        targetAccount: PinAccountRecord,
        onSuccess: () -> Unit = {}
    ) {
        if (!isAdminState.value || targetAccount.isPrimaryAdmin) return
        val adminName = activeActorName()
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.forceLogoutPinAccount(schoolId, targetAccount, adminName)
            _isSaving.value = false
            res.onSuccess { nextVer ->
                logAuditEvent(
                    actionType = AuditActionTypes.PIN_FORCE_LOGOUT,
                    targetId = targetAccount.effectiveDocId(),
                    summary = "Forced remote sign-out (session v$nextVer) for ${targetAccount.fullName} (${targetAccount.phoneNumber})"
                )
                _feedbackMessage.value = "${targetAccount.fullName}-কে সব ডিভাইস থেকে লগআউট করা হয়েছে।"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not force sign-out account."
            }
        }
    }

    fun updateMyAdminPin(
        context: Context,
        newPin: String,
        onSuccess: () -> Unit = {}
    ) {
        if (!isAdminState.value) return
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data ?: return
        val adminName = activeActorName()
        val adminPhone = TeacherProfile.normalizePhone(teacherPhone)
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updatePrimaryAdminPin(
                schoolId = schoolId,
                workspace = ws,
                adminPhone = adminPhone,
                adminDeviceId = deviceId,
                adminName = adminName,
                newPin = newPin
            )
            _isSaving.value = false
            res.onSuccess {
                if (adminPhone.isNotBlank()) {
                    val key = "cred_${normalizeSchoolId(schoolId)}_${adminPhone}_hash"
                    AppPreferences.authPrefs(context).edit()
                        .putString(key, PinSecurityHelper.hashPin(newPin))
                        .apply()
                }
                logAuditEvent(
                    actionType = AuditActionTypes.PIN_RESET,
                    targetId = adminPhone.ifBlank { deviceId },
                    summary = "Primary Admin updated personal security PIN"
                )
                _feedbackMessage.value = "Admin PIN updated securely."
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not update Admin PIN."
            }
        }
    }

    fun updateMyTeacherProfile(
        nameEn: String,
        nameBn: String,
        phoneNumber: String,
        designation: String,
        classTeacherOf: String,
        photoDriveUrl: String,
        ipemisId: String = "",
        photoBase64: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        if (!requireAdminWriteAccess()) return
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data ?: return
        val currentMember = currentTeacherMemberState.value
        saveTeacherProfileInternal(
            ws = ws,
            targetDeviceId = currentMember?.deviceId?.ifBlank { deviceId } ?: deviceId,
            targetPhone = currentMember?.phoneNumber?.ifBlank { teacherPhone } ?: teacherPhone,
            targetName = currentMember?.name?.ifBlank { teacherName } ?: teacherName,
            targetJoinedAtMs = currentMember?.joinedAtMs ?: 0L,
            existingMember = currentMember,
            nameEn = nameEn,
            nameBn = nameBn,
            phoneNumber = phoneNumber,
            designation = designation,
            classTeacherOf = classTeacherOf,
            ipemisId = ipemisId.ifBlank { currentMember?.ipemisId.orEmpty() },
            photoDriveUrl = photoDriveUrl,
            photoBase64 = photoBase64,
            isAdminEditOther = false,
            onSuccess = onSuccess
        )
    }

    fun adminUpdateTeacherProfile(
        targetMember: SchoolTeacherMember,
        nameEn: String,
        nameBn: String,
        phoneNumber: String,
        designation: String,
        classTeacherOf: String,
        ipemisId: String,
        photoDriveUrl: String,
        photoBase64: String?,
        onSuccess: () -> Unit = {}
    ) {
        if (!requireAdminWriteAccess()) return
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data ?: return
        saveTeacherProfileInternal(
            ws = ws,
            targetDeviceId = targetMember.deviceId,
            targetPhone = targetMember.phoneNumber,
            targetName = targetMember.name,
            targetJoinedAtMs = targetMember.joinedAtMs,
            existingMember = targetMember,
            nameEn = nameEn,
            nameBn = nameBn,
            phoneNumber = phoneNumber,
            designation = designation,
            classTeacherOf = classTeacherOf,
            ipemisId = ipemisId,
            photoDriveUrl = photoDriveUrl,
            photoBase64 = photoBase64,
            isAdminEditOther = true,
            onSuccess = onSuccess
        )
    }

    private fun saveTeacherProfileInternal(
        ws: SchoolWorkspace,
        targetDeviceId: String,
        targetPhone: String,
        targetName: String,
        targetJoinedAtMs: Long,
        existingMember: SchoolTeacherMember?,
        nameEn: String,
        nameBn: String,
        phoneNumber: String,
        designation: String,
        classTeacherOf: String,
        ipemisId: String,
        photoDriveUrl: String,
        photoBase64: String?,
        isAdminEditOther: Boolean,
        onSuccess: () -> Unit
    ) {
        val beforeName = existingMember?.effectiveDisplayName() ?: activeActorName()
        val displayTitle = nameBn.trim().ifBlank { nameEn.trim() }.ifBlank { beforeName }
        viewModelScope.launch {
            _isSaving.value = true
            var finalDriveUrl = photoDriveUrl.trim()
            var finalPhotoBase64 = photoBase64
            val ctx = storedAppContext
            val photoKey = existingMember?.copy(
                phoneNumber = phoneNumber.ifBlank { targetPhone },
                deviceId = targetDeviceId,
                name = displayTitle
            )?.stablePhotoKey() ?: "ph_${TeacherProfile.normalizePhone(phoneNumber).ifBlank { targetDeviceId }}"

            if (ctx != null && photoBase64 != null) {
                if (photoBase64.isBlank()) {
                    LocalPhotoStore.deleteTeacherPhoto(ctx, schoolId, photoKey)
                    existingMember?.let { LocalPhotoStore.invalidateTeacherCache(schoolId, it) }
                } else {
                    val bytes = runCatching { android.util.Base64.decode(photoBase64, android.util.Base64.DEFAULT) }.getOrNull()
                    if (bytes != null && bytes.isNotEmpty()) {
                        LocalPhotoStore.saveTeacherPhotoBytes(ctx, schoolId, photoKey, bytes)
                        val token = com.example.data.drive.GoogleDrivePhotoService.getValidCachedToken(ctx)
                        if (!token.isNullOrBlank()) {
                            val driveEmail = ws.driveOwnerEmail.ifBlank {
                                com.example.data.drive.GoogleDrivePhotoService.savedConnectedEmail(ctx)
                            }
                            com.example.data.drive.GoogleDrivePhotoService.uploadTeacherPhoto(
                                accessToken = token,
                                accountEmail = driveEmail,
                                schoolId = schoolId,
                                teacherKey = photoKey,
                                teacherName = displayTitle,
                                existingDriveUrl = finalDriveUrl,
                                jpegBytes = bytes,
                                existingRootFolderId = ws.drivePhotoFolderId
                            ).onSuccess { up ->
                                finalDriveUrl = com.example.data.drive.GoogleDrivePhotoService.directViewUrl(up.fileId)
                            }
                        }
                    }
                }
            }

            val res = repository.updateTeacherMemberProfile(
                schoolId = schoolId,
                workspace = ws,
                targetDeviceId = targetDeviceId,
                targetPhone = targetPhone,
                targetName = targetName,
                targetJoinedAtMs = targetJoinedAtMs,
                nameEn = nameEn,
                nameBn = nameBn,
                phoneNumber = phoneNumber,
                designation = designation,
                classTeacherOf = classTeacherOf,
                ipemisId = ipemisId,
                photoDriveUrl = finalDriveUrl,
                photoBase64 = finalPhotoBase64
            )
            _isSaving.value = false
            res.onSuccess {
                logAuditEvent(
                    actionType = AuditActionTypes.TEACHER_PROFILE_UPDATE,
                    targetId = targetPhone.ifBlank { targetDeviceId },
                    summary = if (isAdminEditOther) {
                        "Admin updated teacher profile: $displayTitle (IPEMIS: ${ipemisId.ifBlank { "—" }})"
                    } else {
                        "Updated profile: $displayTitle (${designation.ifBlank { "Teacher" }})"
                    }
                )
                _feedbackMessage.value = "Teacher profile updated!"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not update teacher profile."
            }
        }
    }

    fun autoAssignIdsToOldStudents() {
        if (!isAdminState.value) return
        val students = (studentsState.value as? UiState.Success)?.data.orEmpty()
        val missingCount = students.count { it.uniqueStudentId.isBlank() }
        if (missingCount == 0) {
            _feedbackMessage.value = "All existing students already have a unique ID (STU_...)."
            return
        }
        val targetIds = students.filter { it.uniqueStudentId.isBlank() }.map { it.id }.toSet()
        savePreOperationSnapshot(
            title = "Before Assigning Unique Student IDs ($missingCount students)",
            targetStudentIds = targetIds
        )
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.autoAssignUniqueStudentIds(
                schoolId = schoolId,
                academicYear = _selectedYear.value,
                students = students,
                actorName = activeActorName()
            )
            _isSaving.value = false
            res.onSuccess { count ->
                logAuditEvent(
                    actionType = AuditActionTypes.STUDENT_ID_MIGRATION,
                    targetId = "year_${_selectedYear.value}",
                    summary = "Auto-assigned STU_${_selectedYear.value}_XXX IDs to $count student(s)"
                )
                _feedbackMessage.value = "Assigned unique IDs to $count old student(s) safely!"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "ID assignment failed."
            }
        }
    }

    fun restoreSoftDeletedStudent(student: StudentRecord) {
        if (!isAdminState.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.restoreSoftDeletedStudentDirect(schoolId, student.id, activeActorName())
            _isSaving.value = false
            res.onSuccess {
                logAuditEvent(
                    actionType = AuditActionTypes.STUDENT_RESTORE,
                    targetId = student.id,
                    summary = "Restored deleted student ${student.primaryName()} (${student.classLevel})"
                )
                _feedbackMessage.value = "Restored ${student.primaryName()} back into ${student.classLevel}"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not restore student."
            }
        }
    }

    fun restoreArchivedMarksByCode(
        classLevel: String,
        uniqueCodeOrSubjectKey: String,
        examId: String,
        targetSubjectId: String
    ) {
        if (!isAdminState.value) return
        val cleanQuery = uniqueCodeOrSubjectKey.trim().lowercase()
        val students = (studentsState.value as? UiState.Success)?.data.orEmpty()
            .filter { it.classLevel.equals(classLevel, ignoreCase = true) }

        val updates = linkedMapOf<String, Map<String, Any>>()
        students.forEach { stu ->
            val patch = linkedMapOf<String, Any>()
            // Group archived entries by original exam key (strip __arch_<ts>) and pick latest timestamp
            val bestBySuffix = linkedMapOf<String, Pair<Long, String>>()
            stu.archivedMarks.forEach { (archKey, archVal) ->
                val base = archKey.substringBefore("__arch_")
                val ts = archKey.substringAfter("__arch_", "0").toLongOrNull() ?: 0L
                val matchesCode = cleanQuery.isBlank() ||
                    base.lowercase().contains(cleanQuery)
                if (matchesCode && archVal.isNotBlank()) {
                    val prev = bestBySuffix[base]
                    if (prev == null || ts >= prev.first) {
                        bestBySuffix[base] = ts to archVal
                    }
                }
            }
            bestBySuffix.forEach { (origKey, pair) ->
                val targetKey = when {
                    origKey.endsWith("__cont") -> "${examId}__${targetSubjectId}__cont"
                    origKey.endsWith("__sum") -> "${examId}__${targetSubjectId}__sum"
                    else -> "${examId}__${targetSubjectId}"
                }
                patch["examResults.$targetKey"] = pair.second
            }
            if (patch.isNotEmpty()) {
                updates[stu.id] = patch
            }
        }

        if (updates.isEmpty()) {
            _feedbackMessage.value = "No archived marks matched '$uniqueCodeOrSubjectKey' in $classLevel."
            return
        }

        savePreOperationSnapshot(
            title = "Before Archive Restore ($classLevel • $uniqueCodeOrSubjectKey)",
            filterClassLevel = classLevel,
            targetStudentIds = updates.keys
        )
        saveBatchUpdates(
            updatesByStudentId = updates,
            customSummary = "Archive Restore: $classLevel • $uniqueCodeOrSubjectKey (${updates.size} students)"
        )
    }

    fun undoAuditLogEntry(entry: AuditLogEntry) {
        if (!isAdminState.value || entry.undone) return
        viewModelScope.launch {
            _isSaving.value = true
            val res: Result<*> = when (entry.actionType) {
                AuditActionTypes.STUDENT_SOFT_DELETE -> {
                    repository.restoreSoftDeletedStudentDirect(schoolId, entry.targetId, activeActorName())
                }
                AuditActionTypes.STUDENT_UPDATE, AuditActionTypes.MARKS_SAVE -> {
                    if (entry.beforePayloadJson.isNotBlank()) {
                        runCatching {
                            val prev = PendingPayloadCodec.decodeStudent(entry.beforePayloadJson)
                            repository.updateStudentDirect(schoolId, prev, activeActorName())
                        }.getOrElse { Result.failure(it) }
                    } else {
                        Result.failure<Unit>(IllegalStateException("No previous state stored to undo."))
                    }
                }
                AuditActionTypes.BATCH_MARKS_SAVE, AuditActionTypes.MARKS_IMPORT -> {
                    if (entry.beforePayloadJson.isNotBlank()) {
                        runCatching {
                            val patch = PendingPayloadCodec.decodeBatchStudentUpdates(entry.beforePayloadJson)
                            repository.batchUpdateStudentsDirect(schoolId, patch, activeActorName())
                        }.getOrElse { Result.failure(it) }
                    } else {
                        Result.failure<Unit>(IllegalStateException("No batch snapshot stored for this entry."))
                    }
                }
                AuditActionTypes.SUBJECT_CONFIG_SAVE, AuditActionTypes.SUBJECT_CODE_CHANGE -> {
                    if (entry.beforePayloadJson.isNotBlank()) {
                        runCatching {
                            val prevConfigs = PendingPayloadCodec.decodeExamConfigs(entry.beforePayloadJson)
                            repository.saveExamConfigsDirect(schoolId, prevConfigs)
                        }.getOrElse { Result.failure(it) }
                    } else {
                        Result.failure<Unit>(IllegalStateException("No previous subject configuration stored."))
                    }
                }
                else -> Result.failure<Unit>(IllegalStateException("Undo is not supported for '${entry.actionType}'."))
            }

            if (res.isSuccess) {
                repository.markAuditLogUndone(schoolId, entry.id)
                _feedbackMessage.value = "Undid: ${entry.summary}"
            } else {
                _feedbackMessage.value = res.exceptionOrNull()?.message ?: "Could not undo change."
            }
            _isSaving.value = false
        }
    }

    fun rollbackToSystemSnapshot(snapshot: SystemSnapshotEntry) {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val persistent = PersistentUndoCodec.decode(snapshot.payloadJson)
            if (persistent != null && (persistent.students.isNotEmpty() || persistent.createdStudentIds.isNotEmpty())) {
                val res = repository.rollbackPersistentSnapshot(
                    schoolId = schoolId,
                    payload = persistent.copy(snapshotId = snapshot.id),
                    actorName = activeActorName()
                )
                if (res.isSuccess) {
                    val count = res.getOrDefault(0)
                    if (persistent.actionType == "CLASS_PROMOTION" && persistent.sourceYear in 2020..2050) {
                        _selectedYear.value = persistent.sourceYear
                    }
                    if (_localUndoSnapshot.value?.createdAtMs == persistent.createdAtMs) {
                        _localUndoSnapshot.value = null
                        storedAppContext?.let { AppPreferences.clearLastUndoSnapshotJson(it, schoolId) }
                    }
                    logAuditEvent(
                        actionType = AuditActionTypes.SNAPSHOT_ROLLBACK,
                        targetId = snapshot.id,
                        summary = "Rolled back '${snapshot.title}' ($count students restored)"
                    )
                    _feedbackMessage.value = "Rolled back $count student(s) to '${snapshot.title}'!"
                } else {
                    _feedbackMessage.value = res.exceptionOrNull()?.message ?: "Rollback failed."
                }
                _isSaving.value = false
                return@launch
            }

            val restoreMap = linkedMapOf<String, Map<String, Any>>()
            runCatching {
                val arr = JSONArray(snapshot.payloadJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val stuId = obj.optString("id", "").trim()
                    if (stuId.isBlank()) continue
                    val marksObj = obj.optJSONObject("examResults") ?: continue
                    val patch = linkedMapOf<String, Any>()
                    marksObj.keys().forEach { k ->
                        patch["examResults.$k"] = marksObj.optString(k, "")
                    }
                    if (patch.isNotEmpty()) restoreMap[stuId] = patch
                }
            }
            if (restoreMap.isEmpty()) {
                _isSaving.value = false
                _feedbackMessage.value = "Snapshot has no marks data to restore."
                return@launch
            }
            val res = repository.batchUpdateStudentsDirect(schoolId, restoreMap, activeActorName())
            if (res.isSuccess) {
                repository.markSnapshotRolledBack(schoolId, snapshot.id)
                logAuditEvent(
                    actionType = AuditActionTypes.SNAPSHOT_ROLLBACK,
                    targetId = snapshot.id,
                    summary = "Rolled back to '${snapshot.title}' (${restoreMap.size} students)"
                )
                _feedbackMessage.value = "Rolled back ${restoreMap.size} student(s) to '${snapshot.title}'!"
            } else {
                _feedbackMessage.value = res.exceptionOrNull()?.message ?: "Rollback failed."
            }
            _isSaving.value = false
        }
    }

    fun rollbackLatestLocalPersistentUndo() {
        if (!requireAdminWriteAccess()) return
        val payload = _localUndoSnapshot.value ?: return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.rollbackPersistentSnapshot(
                schoolId = schoolId,
                payload = payload,
                actorName = activeActorName()
            )
            _isSaving.value = false
            res.onSuccess { count ->
                if (payload.actionType == "CLASS_PROMOTION" && payload.sourceYear in 2020..2050) {
                    _selectedYear.value = payload.sourceYear
                }
                _localUndoSnapshot.value = null
                storedAppContext?.let { AppPreferences.clearLastUndoSnapshotJson(it, schoolId) }
                logAuditEvent(
                    actionType = AuditActionTypes.SNAPSHOT_ROLLBACK,
                    targetId = payload.snapshotId.ifBlank { "local_undo" },
                    summary = "Persistent Undo: '${payload.title}' ($count student(s) restored)"
                )
                _feedbackMessage.value = "পূর্বের অবস্থায় ফেরানো হয়েছে ($count জন শিক্ষার্থী পুনরুদ্ধার)।"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Undo rollback failed."
            }
        }
    }

    fun importMarksEntriesForClassOrStudent(
        examId: String,
        classLevel: String,
        targetStudent: StudentRecord?,
        parsedEntries: List<Pair<StudentRecord, Map<MarksheetSubjectSpec, Triple<String, String, String>>>>,
        onSuccess: () -> Unit = {}
    ) {
        if (!requireAdminWriteAccess()) return
        val updates = linkedMapOf<String, Map<String, Any>>()
        parsedEntries.forEach { (stu, specMap) ->
            val patch = linkedMapOf<String, Any>()
            specMap.forEach { (spec, parts) ->
                val (cont, sum, total) = parts
                val err = MarkValidation.validatePartsOrTotal(
                    contRaw = cont,
                    sumRaw = sum,
                    totalRaw = total,
                    fullMarks = spec.fullMarks,
                    subjectName = spec.subjectName
                )
                if (err != null) {
                    _feedbackMessage.value = err
                    return@importMarksEntriesForClassOrStudent
                }
                val resolvedId = stu.resolveExamSubjectId(examId, spec).ifBlank { spec.subjectId }
                if (cont.isNotBlank()) patch["examResults.${stu.examContinuousKey(examId, resolvedId)}"] = cont.trim()
                if (sum.isNotBlank()) patch["examResults.${stu.examSummativeKey(examId, resolvedId)}"] = sum.trim()
                if (total.isNotBlank()) {
                    patch["examResults.${stu.examMarkKey(examId, resolvedId)}"] = total.trim()
                } else if (cont.isNotBlank() || sum.isNotBlank()) {
                    val sumVal = (cont.trim().toDoubleOrNull() ?: 0.0) + (sum.trim().toDoubleOrNull() ?: 0.0)
                    patch["examResults.${stu.examMarkKey(examId, resolvedId)}"] = ExamResultCalculator.formatMark(sumVal)
                }
            }
            if (patch.isNotEmpty()) updates[stu.id] = patch
        }

        if (updates.isEmpty()) {
            _feedbackMessage.value = "No valid marks found in imported data."
            return
        }

        savePreOperationSnapshot(
            title = "Before Marks Import ($classLevel • ${targetStudent?.primaryName() ?: "${updates.size} students"})",
            filterClassLevel = classLevel,
            targetStudentIds = updates.keys
        )
        saveBatchUpdates(
            updatesByStudentId = updates,
            customSummary = "Imported Marks: $classLevel (${updates.size} students)",
            onSuccess = onSuccess
        )
    }

    // ─────────────────────────── SMART NOTIFICATIONS, ROUTINES & LESSON PLANS ───────────────────────────

    fun dismissIncomingNotificationBanner() {
        _latestIncomingNotificationBanner.value = null
    }

    fun markNotificationsRead(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val next = _readNotificationIds.value + ids.filter { it.isNotBlank() }
        _readNotificationIds.value = next
        storedAppContext?.let { AppPreferences.markNotificationsRead(it, notificationScopeKey, ids) }
    }

    fun markAllNotificationsRead() {
        val allIds = scopedNotificationsState.value.mapNotNull { it.id.takeIf(String::isNotBlank) }
        markNotificationsRead(allIds)
        _latestIncomingNotificationBanner.value = null
    }

    fun saveRoutineDoc(routine: SchoolRoutineDoc, onSuccess: () -> Unit = {}) {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveRoutineDoc(schoolId, routine, activeActorName())
            _isSaving.value = false
            res.onSuccess {
                _feedbackMessage.value = "Saved routine for ${routine.classLevel}"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not save routine."
            }
        }
    }

    fun resetClassRoutineToDefault(classLevel: String) {
        if (!requireAdminWriteAccess()) return
        val def = SmartRoutineDefaults.defaultRoutineForClass(classLevel, schoolId)
        saveRoutineDoc(def)
    }

    fun saveLessonPlan(plan: LessonPlanRecord, onSuccess: (String) -> Unit = {}) {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveLessonPlan(schoolId, plan)
            _isSaving.value = false
            res.onSuccess { savedId ->
                _feedbackMessage.value = "Lesson plan saved"
                onSuccess(savedId)
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not save lesson plan."
            }
        }
    }

    fun deleteLessonPlan(planId: String) {
        if (!requireAdminWriteAccess()) return
        if (planId.isBlank()) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.deleteLessonPlan(schoolId, planId)
            _isSaving.value = false
            res.onSuccess {
                _feedbackMessage.value = "Lesson plan deleted"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not delete lesson plan."
            }
        }
    }

    // ─────────────────────────── TEACHER PROFILE MANAGER, HOLIDAYS, LEAVE PROXY & GALLERY ───────────────────────────

    fun adminAddTeacherWithPin(
        fullName: String,
        designation: String,
        phoneNumber: String,
        assignedClassOrSubject: String,
        photoBytes: ByteArray?,
        photoDriveUrl: String,
        plainPin: String,
        onSuccess: (PinAccountRecord) -> Unit = {}
    ) {
        if (!requireAdminWriteAccess()) return
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data
        val ctx = storedAppContext
        val normPhone = TeacherProfile.normalizePhone(phoneNumber)
        viewModelScope.launch {
            _isSaving.value = true
            var resolvedPhotoRef = photoDriveUrl.trim()
            if (photoBytes != null && photoBytes.isNotEmpty() && ctx != null) {
                val compressed = GoogleDrivePhotoService.compressJpegUnder150Kb(photoBytes)
                val photoKey = "ph_${normPhone.ifBlank { generateShortId("t") }}"
                LocalPhotoStore.saveTeacherPhotoBytes(ctx, schoolId, photoKey, compressed)
                val token = GoogleDrivePhotoService.getValidCachedToken(ctx)
                if (!token.isNullOrBlank() && resolvedPhotoRef.isBlank()) {
                    val driveEmail = ws?.driveOwnerEmail.orEmpty().ifBlank {
                        GoogleDrivePhotoService.savedConnectedEmail(ctx)
                    }
                    GoogleDrivePhotoService.uploadTeacherPhoto(
                        accessToken = token,
                        accountEmail = driveEmail,
                        schoolId = schoolId,
                        teacherKey = photoKey,
                        teacherName = fullName.trim(),
                        existingDriveUrl = "",
                        jpegBytes = compressed,
                        existingRootFolderId = ws?.drivePhotoFolderId.orEmpty()
                    ).onSuccess { up ->
                        resolvedPhotoRef = GoogleDrivePhotoService.directViewUrl(up.fileId)
                    }
                }
                if (resolvedPhotoRef.isBlank() && compressed.size <= 32000) {
                    resolvedPhotoRef = android.util.Base64.encodeToString(compressed, android.util.Base64.NO_WRAP)
                }
            }
            val res = repository.adminCreateTeacherWithPin(
                schoolId = schoolId,
                workspace = ws,
                fullName = fullName,
                designation = designation,
                phoneNumber = phoneNumber,
                assignedClassOrSubject = assignedClassOrSubject,
                photoUrlOrBase64 = resolvedPhotoRef,
                plainPin = plainPin,
                adminName = activeActorName()
            )
            _isSaving.value = false
            res.onSuccess { rec ->
                logAuditEvent(
                    actionType = AuditActionTypes.PIN_APPROVED,
                    targetId = rec.effectiveDocId(),
                    summary = "Admin added teacher ${rec.fullName} (${rec.phoneNumber}) with PIN"
                )
                _feedbackMessage.value = "${rec.fullName} added & PIN activated!"
                onSuccess(rec)
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not create teacher profile."
            }
        }
    }

    fun adminDeleteTeacherWithPasswordVerify(
        context: Context,
        adminPasswordOrPin: String,
        targetMember: SchoolTeacherMember,
        onSuccess: () -> Unit = {}
    ) {
        if (!requireAdminWriteAccess()) return
        if (hasAdminPasswordSet(context) && !verifyAdminPassword(context, adminPasswordOrPin)) {
            _feedbackMessage.value = "অ্যাডমিন পিন বা পাসওয়ার্ড ভুল হয়েছে / Incorrect Admin PIN or password."
            return
        }
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.adminDeleteTeacherAccount(schoolId, ws, targetMember)
            _isSaving.value = false
            res.onSuccess {
                logAuditEvent(
                    actionType = AuditActionTypes.TEACHER_APPROVAL,
                    targetId = targetMember.phoneNumber.ifBlank { targetMember.deviceId },
                    summary = "Admin deleted teacher account ${targetMember.effectiveDisplayName()}"
                )
                _feedbackMessage.value = "Removed ${targetMember.effectiveDisplayName()}."
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not delete teacher account."
            }
        }
    }

    fun saveHolidayEntries(entries: List<DpeHolidayEntry>, onSuccess: () -> Unit = {}) {
        if (!requireAdminWriteAccess()) return
        if (entries.isEmpty()) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveHolidayEntries(schoolId, entries, activeActorName())
            _isSaving.value = false
            res.onSuccess { count ->
                _feedbackMessage.value = "Saved $count DPE holiday entry(ies)."
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not save holiday calendar."
            }
        }
    }

    fun importDpeHolidaysTextOrCsv(rawText: String, onSuccess: () -> Unit = {}) {
        if (!requireAdminWriteAccess()) return
        val parsed = HolidayCalendarEvaluator.parseHolidaysFromCsvOrText(rawText, schoolId, activeActorName())
        if (parsed.isEmpty()) {
            _feedbackMessage.value = "No valid YYYY-MM-DD dates found in DPE holiday input."
            return
        }
        saveHolidayEntries(parsed, onSuccess)
    }

    fun importDpeHolidaysFromUri(context: Context, uri: Uri, onSuccess: () -> Unit = {}) {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val parsedEntries = kotlinx.coroutines.withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: return@runCatching emptyList()
                    val workbook = com.example.export.ExcelBackupManager.parseRawWorkbookFromBytes(
                        bytes = bytes,
                        defaultAcademicYear = _selectedYear.value,
                        existingSubjects = emptyList(),
                        existingCustomFields = emptyList()
                    )
                    val sheetTables = workbook.sheets.map { it.sheetName to it.rows }
                    val fromTables = HolidayCalendarEvaluator.parseHolidaysFromTables(
                        sheets = sheetTables,
                        schoolId = schoolId,
                        actorName = activeActorName()
                    )
                    if (fromTables.isNotEmpty()) {
                        fromTables
                    } else {
                        val rawText = bytes.toString(Charsets.UTF_8)
                        HolidayCalendarEvaluator.parseHolidaysFromCsvOrText(
                            rawInput = rawText,
                            schoolId = schoolId,
                            actorName = activeActorName()
                        )
                    }
                }.getOrElse { emptyList() }
            }
            _isSaving.value = false
            if (parsedEntries.isEmpty()) {
                _feedbackMessage.value = "No valid holiday rows (Date / Start Date & Title) found in selected file."
            } else {
                saveHolidayEntries(parsedEntries, onSuccess)
            }
        }
    }

    fun deleteHolidayEntry(holidayId: String) {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.deleteHolidayEntry(schoolId, holidayId)
            _isSaving.value = false
            res.onSuccess {
                _feedbackMessage.value = "Removed holiday entry."
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not remove holiday."
            }
        }
    }

    fun saveTeacherLeaveProxy(record: TeacherLeaveProxyRecord, onSuccess: () -> Unit = {}) {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveTeacherLeaveProxy(schoolId, record, activeActorName())
            _isSaving.value = false
            res.onSuccess {
                _feedbackMessage.value = "Saved leave & proxy schedule for ${record.absentTeacherName}."
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not save teacher leave."
            }
        }
    }

    fun deleteTeacherLeaveProxy(leaveId: String) {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.deleteTeacherLeaveProxy(schoolId, leaveId)
            _isSaving.value = false
            res.onSuccess {
                _feedbackMessage.value = "Removed leave record."
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not delete leave record."
            }
        }
    }

    suspend fun uploadAndSaveSchoolLifePhotoWithToken(
        context: Context,
        title: String,
        caption: String,
        eventDate: String,
        jpegBytes: ByteArray,
        accessToken: String,
        accountEmail: String
    ): Result<SchoolLifePhotoRecord> {
        if (!requireAdminWriteAccess()) {
            return Result.failure(IllegalStateException("Admin permission required."))
        }
        val ws = (schoolWorkspaceState.value as? UiState.Success)?.data
        val wsFolderId = ws?.drivePhotoFolderId.orEmpty()
        val wsOwner = ws?.driveOwnerEmail.orEmpty()
        val compressed = GoogleDrivePhotoService.compressJpegUnder150Kb(jpegBytes)
        val resolvedDate = eventDate.trim().ifBlank { HolidayCalendarEvaluator.todayDhakaIso() }
        val upRes = GoogleDrivePhotoService.uploadSchoolLifePhoto(
            accessToken = accessToken,
            accountEmail = accountEmail,
            schoolId = schoolId,
            photoTitle = title,
            eventDate = resolvedDate,
            sourceBytes = compressed,
            existingRootFolderId = if (wsOwner.equals(accountEmail, ignoreCase = true)) wsFolderId else ""
        )
        return upRes.fold(
            onSuccess = { upload ->
                if (wsFolderId != upload.folderId || !wsOwner.equals(upload.accountEmail, ignoreCase = true)) {
                    repository.updateWorkspaceDriveSettings(schoolId, upload.folderId, upload.accountEmail)
                }
                val recordId = generateShortId("slp")
                val url = GoogleDrivePhotoService.publicLh3Url(upload.fileId)
                LocalPhotoStore.saveSchoolLifePhotoBytes(context, schoolId, recordId, compressed)
                val record = SchoolLifePhotoRecord(
                    id = recordId,
                    schoolId = schoolId,
                    title = title.trim().ifBlank { "বিদ্যালয় কার্যক্রম" },
                    caption = caption.trim(),
                    eventDate = eventDate.trim().ifBlank { HolidayCalendarEvaluator.todayDhakaIso() },
                    driveFileId = upload.fileId,
                    imageUrl = url,
                    uploadedByName = activeActorName(),
                    createdAtMs = System.currentTimeMillis()
                )
                repository.saveSchoolLifePhoto(schoolId, record).map { record }
            },
            onFailure = { err -> Result.failure(err) }
        )
    }

    fun deleteSchoolLifePhoto(photo: SchoolLifePhotoRecord) {
        if (!requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.deleteSchoolLifePhoto(schoolId, photo.id)
            if (res.isSuccess && photo.driveFileId.isNotBlank()) {
                storedAppContext?.let { ctx ->
                    val auth = GoogleDrivePhotoService.authorizeDrive(ctx)
                    if (auth is com.example.data.drive.DriveAuthOutcome.Authorized) {
                        GoogleDrivePhotoService.deletePhoto(auth.accessToken, photo.driveFileId)
                    }
                }
            }
            _isSaving.value = false
            res.onSuccess {
                _feedbackMessage.value = "Photo removed from gallery."
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not delete gallery photo."
            }
        }
    }

    // ─────────────────────────── DUAL-SCOPE DAILY DIARY ───────────────────────────

    fun canEditOrDeleteDiary(diary: DailyDiaryRecord): Boolean =
        DailyDiaryFilterHelper.canEditOrDelete(
            diary = diary,
            activeSchoolId = schoolId,
            isAdmin = isAdminState.value,
            actorPhone = teacherPhone,
            actorDeviceId = deviceId,
            actorUid = currentDiaryActorUid()
        )

    fun saveDailyDiary(diary: DailyDiaryRecord, onSuccess: () -> Unit = {}) {
        if (!requireDiaryWriteAccess()) return
        val actorUid = currentDiaryActorUid()
        val actorRole = currentDiaryActorRole()
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveDailyDiary(
                schoolId = schoolId,
                diary = diary,
                actorName = activeActorName(),
                actorPhone = teacherPhone,
                actorDeviceId = deviceId,
                isAdmin = isAdminState.value,
                actorUid = actorUid,
                actorRole = actorRole
            )
            _isSaving.value = false
            res.onSuccess {
                _feedbackMessage.value = if (diary.isIndividual()) {
                    "ব্যক্তিগত ডায়েরি সংরক্ষিত হয়েছে।"
                } else {
                    "শ্রেণিভিত্তিক ডায়েরি সংরক্ষিত হয়েছে।"
                }
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not save daily diary."
            }
        }
    }

    fun deleteDailyDiary(diary: DailyDiaryRecord, onSuccess: () -> Unit = {}) {
        if (!requireDiaryWriteAccess()) return
        if (!canEditOrDeleteDiary(diary)) {
            _feedbackMessage.value = "শুধুমাত্র লেখক বা অ্যাডমিন এই ডায়েরি মুছতে পারবেন।"
            return
        }
        val actorUid = currentDiaryActorUid()
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.deleteDailyDiary(
                schoolId = schoolId,
                diaryId = diary.id,
                actorPhone = teacherPhone,
                actorDeviceId = deviceId,
                isAdmin = isAdminState.value,
                actorUid = actorUid
            )
            _isSaving.value = false
            res.onSuccess {
                _feedbackMessage.value = "ডায়েরি মুছে ফেলা হয়েছে।"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not delete daily diary."
            }
        }
    }

    fun saveBatchMarksDraft(scopeKey: String, entries: Map<String, String>) {
        val ctx = storedAppContext ?: return
        if (entries.isEmpty()) {
            AppPreferences.clearBatchMarksDraftJson(ctx, schoolId)
        } else {
            AppPreferences.saveBatchMarksDraftJson(
                ctx,
                schoolId,
                BatchDraftCodec.encodeDraftMap(scopeKey, entries)
            )
        }
    }

    fun loadBatchMarksDraft(): Pair<String, Map<String, String>>? {
        val ctx = storedAppContext ?: return null
        val json = AppPreferences.loadBatchMarksDraftJson(ctx, schoolId)
        if (json.isBlank()) return null
        return BatchDraftCodec.decodeDraftMap(json)
    }

    fun clearBatchMarksDraft() {
        storedAppContext?.let { AppPreferences.clearBatchMarksDraftJson(it, schoolId) }
    }

    fun saveAttendanceDraft(scopeKey: String, entries: Map<String, String>) {
        val ctx = storedAppContext ?: return
        if (entries.isEmpty()) {
            AppPreferences.clearAttendanceDraftJson(ctx, schoolId)
        } else {
            AppPreferences.saveAttendanceDraftJson(
                ctx,
                schoolId,
                BatchDraftCodec.encodeDraftMap(scopeKey, entries)
            )
        }
    }

    fun loadAttendanceDraft(): Pair<String, Map<String, String>>? {
        val ctx = storedAppContext ?: return null
        val json = AppPreferences.loadAttendanceDraftJson(ctx, schoolId)
        if (json.isBlank()) return null
        return BatchDraftCodec.decodeDraftMap(json)
    }

    fun clearAttendanceDraft() {
        storedAppContext?.let { AppPreferences.clearAttendanceDraftJson(it, schoolId) }
    }

    // ─────────────────────────── MASTER CONTROL PLANE ACTIONS ───────────────────────────

    fun refreshMasterServerOffset() {
        if (!isMasterSchoolSession || !isAdminState.value) return
        viewModelScope.launch {
            _masterServerOffsetMs.value = repository.syncServerTimeOffsetMs()
        }
    }

    fun issueMasterOneTimePinForRequest(request: MasterSchoolRequestRecord) {
        if (!isMasterSchoolSession || !requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            _masterServerOffsetMs.value = repository.syncServerTimeOffsetMs()
            val res = repository.issueMasterOneTimePin(
                requestId = request.requestId,
                issuedByName = activeActorName()
            )
            _isSaving.value = false
            res.onSuccess { payload ->
                _lastIssuedMasterPin.value = payload
                _feedbackMessage.value = "৫-মিনিটের একবার ব্যবহারযোগ্য পিন তৈরি হয়েছে: ${payload.plainOneTimePin} (${payload.request.schoolId})"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not issue one-time PIN."
            }
        }
    }

    fun approveMasterSchoolRequest(request: MasterSchoolRequestRecord) {
        if (!isMasterSchoolSession || !requireAdminWriteAccess()) return
        if (SchoolDefaults.isMasterSchool(request.schoolId)) {
            _feedbackMessage.value = "মাস্টার স্কুল (139783) আগে থেকেই সক্রিয় ও লকড।"
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.approveNewSchoolRequest(
                request = request,
                actorName = activeActorName()
            )
            _isSaving.value = false
            res.onSuccess { entry ->
                _feedbackMessage.value = "অনুমোদিত (active): ${entry.schoolName} (${entry.schoolId})"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not approve request."
            }
        }
    }

    fun rejectMasterSchoolRequest(request: MasterSchoolRequestRecord) {
        if (!isMasterSchoolSession || !requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.rejectMasterSchoolRequest(request.requestId)
            _isSaving.value = false
            res.onSuccess {
                _feedbackMessage.value = "অনুরোধ বাতিল হয়েছে (rejected): ${request.schoolId}"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not reject request."
            }
        }
    }

    fun updateManagedSchoolStatus(targetSchoolId: String, newStatus: String) {
        if (!isMasterSchoolSession || !requireAdminWriteAccess()) return
        if (SchoolDefaults.isMasterSchool(targetSchoolId)) {
            _feedbackMessage.value = "মাস্টার স্কুল (139783) অপরিবর্তনীয় এবং সুরক্ষিত।"
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateManagedSchoolStatus(
                targetSchoolId = targetSchoolId,
                newStatus = newStatus,
                actorName = activeActorName()
            )
            _isSaving.value = false
            res.onSuccess {
                _feedbackMessage.value = "School $targetSchoolId status -> ${SchoolStatusValues.normalize(newStatus)}"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not update school status."
            }
        }
    }

    fun softArchiveManagedSchool(entry: ManagedSchoolRegistryEntry) {
        if (!isMasterSchoolSession || !requireAdminWriteAccess()) return
        if (SchoolDefaults.isMasterSchool(entry.schoolId)) {
            _feedbackMessage.value = "মাস্টার স্কুল (139783) আর্কাইভ বা ডিলিট করা যাবে না।"
            return
        }
        updateManagedSchoolStatus(entry.schoolId, SchoolStatusValues.SOFT_ARCHIVED)
    }

    fun purgeManagedDemoSchool(entry: ManagedSchoolRegistryEntry) {
        if (!isMasterSchoolSession || !requireAdminWriteAccess()) return
        if (SchoolDefaults.isMasterSchool(entry.schoolId)) {
            _feedbackMessage.value = "মাস্টার স্কুল (139783) চিরস্থায়ীভাবে সুরক্ষিত — ডিলিট করা যাবে না।"
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.purgeNonMasterDemoSchool(
                targetSchoolId = entry.schoolId,
                actorName = activeActorName()
            )
            _isSaving.value = false
            res.onSuccess {
                _feedbackMessage.value = "Demo school ${entry.schoolId} purged cleanly."
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not purge school."
            }
        }
    }

    /**
     * Self-service Soft-Archive for the currently logged-in NON-MASTER school ONLY.
     * Enforces Master School (139783) exclusion + independent Step-3 password/PIN re-verification.
     */
    fun selfSoftArchiveCurrentSchool(
        context: Context,
        firstCredential: String,
        secondCredential: String,
        onSuccess: () -> Unit = {}
    ) {
        if (SchoolDefaults.isMasterSchool(schoolId) || isMasterSchoolSession) {
            _feedbackMessage.value = "মাস্টার স্কুল (139783) সম্পূর্ণ সুরক্ষিত (IMMUTABLE) — মুছে ফেলা বা আর্কাইভ নিষিদ্ধ।"
            return
        }
        if (!requireAdminWriteAccess()) return
        val check = com.example.data.model.ThreeStepSchoolDeleteValidator.validateStep3(
            schoolId = schoolId,
            firstCredential = firstCredential,
            secondCredential = secondCredential,
            verifyMasterCredential = { verifyAdminPassword(context, it) }
        )
        if (check is com.example.data.model.SchoolDeleteValidationResult.Invalid) {
            _feedbackMessage.value = check.messageBn
            return
        }
        val scopedSchoolId = schoolId
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateManagedSchoolStatus(
                targetSchoolId = scopedSchoolId,
                newStatus = SchoolStatusValues.SOFT_ARCHIVED,
                actorName = activeActorName()
            )
            _isSaving.value = false
            res.onSuccess {
                AppPreferences.clearActiveSchool(context)
                _feedbackMessage.value = "স্কুল ($scopedSchoolId) সফট-আর্কাইভ করা হয়েছে।"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not archive school."
            }
        }
    }

    /**
     * Self-service Permanent Delete for the currently logged-in NON-MASTER school ONLY.
     * Strictly scoped to this ViewModel's schoolId; never touches Master school or other schools.
     */
    fun selfDeleteCurrentSchool(
        context: Context,
        firstCredential: String,
        secondCredential: String,
        onSuccess: () -> Unit = {}
    ) {
        if (SchoolDefaults.isMasterSchool(schoolId) || isMasterSchoolSession) {
            _feedbackMessage.value = "মাস্টার স্কুল (139783) সম্পূর্ণ সুরক্ষিত (IMMUTABLE) — কখনোই মুছে ফেলা যাবে না।"
            return
        }
        if (!requireAdminWriteAccess()) return
        val check = com.example.data.model.ThreeStepSchoolDeleteValidator.validateStep3(
            schoolId = schoolId,
            firstCredential = firstCredential,
            secondCredential = secondCredential,
            verifyMasterCredential = { verifyAdminPassword(context, it) }
        )
        if (check is com.example.data.model.SchoolDeleteValidationResult.Invalid) {
            _feedbackMessage.value = check.messageBn
            return
        }
        val scopedSchoolId = schoolId
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.purgeNonMasterDemoSchool(
                targetSchoolId = scopedSchoolId,
                actorName = activeActorName()
            )
            _isSaving.value = false
            res.onSuccess {
                AppPreferences.clearActiveSchool(context)
                _feedbackMessage.value = "স্কুল ($scopedSchoolId) স্থায়ীভাবে মুছে ফেলা হয়েছে।"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Could not delete school."
            }
        }
    }

    fun clearLastIssuedMasterPin() {
        _lastIssuedMasterPin.value = null
    }

    fun syncKnownSchoolsToMasterRegistry(extraSchoolIds: List<String>) {
        if (!isMasterSchoolSession || !isAdminState.value) return
        viewModelScope.launch {
            _isSaving.value = true
            _masterServerOffsetMs.value = repository.syncServerTimeOffsetMs()
            val candidateIds = buildSet {
                add(SchoolDefaults.SCHOOL_CODE)
                addAll(extraSchoolIds)
                masterSchoolRequestsState.value.forEach { add(it.schoolId) }
                managedSchoolsState.value.forEach { add(it.schoolId) }
            }.toList()
            val count = repository.syncKnownSchoolsMetadataToRegistry(candidateIds)
            _isSaving.value = false
            _feedbackMessage.value = if (count > 0) {
                "সকল পরিচিত স্কুলের তালিকা সিঙ্ক হয়েছে ($count টি স্কুল)।"
            } else {
                "স্কুল তালিকা হালনাগাদ আছে।"
            }
        }
    }

    fun syncExistingSchoolIntoMasterRegistry(rawSchoolId: String) {
        if (!isMasterSchoolSession || !requireAdminWriteAccess()) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.syncExistingSchoolMetadataById(rawSchoolId)
            _isSaving.value = false
            res.onSuccess { entry ->
                _feedbackMessage.value = "তালিকায় যোগ/আপডেট হয়েছে: ${entry.schoolName} (${entry.schoolId})"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "স্কুল কোড খুঁজে পাওয়া যায়নি।"
            }
        }
    }

    fun issueMasterOneTimePinForSchool(entry: ManagedSchoolRegistryEntry) {
        if (!isMasterSchoolSession || !requireAdminWriteAccess()) return
        if (entry.isProtectedMaster()) {
            _feedbackMessage.value = "মাস্টার স্কুল (139783) লকড ও সুরক্ষিত।"
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            _masterServerOffsetMs.value = repository.syncServerTimeOffsetMs()
            val res = repository.issueMasterOneTimePinForSchool(entry, activeActorName())
            _isSaving.value = false
            res.onSuccess { payload ->
                _lastIssuedMasterPin.value = payload
                _feedbackMessage.value = "৫-মিনিটের ১-বারের পিন তৈরি হয়েছে: ${payload.plainOneTimePin} (${payload.request.schoolId})"
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "পিন ইস্যু করা যায়নি।"
            }
        }
    }

    fun updateManagedSchoolMetadata(
        targetSchoolId: String,
        schoolName: String,
        schoolStatus: String,
        emisCode: String,
        upazilaDistrict: String,
        adminName: String,
        adminPhone: String,
        onDone: () -> Unit = {}
    ) {
        if (!isMasterSchoolSession || !requireAdminWriteAccess()) return
        if (SchoolDefaults.isMasterSchool(targetSchoolId)) {
            _feedbackMessage.value = "মাস্টার স্কুল (139783) লকড — পরিবর্তন বা ডিলিট করা যাবে না।"
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateManagedSchoolMetadata(
                targetSchoolId = targetSchoolId,
                schoolName = schoolName,
                schoolStatus = schoolStatus,
                emisCode = emisCode,
                upazilaDistrict = upazilaDistrict,
                adminName = adminName,
                adminPhone = adminPhone,
                actorName = activeActorName()
            )
            _isSaving.value = false
            res.onSuccess { updated ->
                _feedbackMessage.value = "আপডেট হয়েছে: ${updated.schoolName} (${updated.schoolId}) • ${updated.normalizedStatus()}"
                onDone()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "স্কুলের তথ্য আপডেট করা যায়নি।"
            }
        }
    }

    private companion object {
        const val TAG = "SchoolViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
