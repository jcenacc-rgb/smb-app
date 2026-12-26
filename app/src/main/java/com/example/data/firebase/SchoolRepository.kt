package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.local.UpdateLinkHelper
import com.example.data.model.AnonymizedClassBenchmark
import com.example.data.model.AttendanceCodes
import com.example.data.model.AttendanceLog
import com.example.data.model.AuditActionTypes
import com.example.data.model.AuditLogEntry
import com.example.data.model.ChangeEntityTypes
import com.example.data.model.ChangeStatuses
import com.example.data.model.ClassLevels
import com.example.data.model.CustomFieldDef
import com.example.data.model.CustomGovtPortal
import com.example.data.model.DailyDiaryFilterHelper
import com.example.data.model.DailyDiaryRecord
import com.example.data.model.DailyDiaryRoles
import com.example.data.model.DailyDiaryScopes
import com.example.data.model.DpeHolidayEntry
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamTermConfig
import com.example.data.model.FmScoutEngine
import com.example.data.model.GuardianAccountMember
import com.example.data.model.GuardianPrivacyFilter
import com.example.data.model.HolidayCalendarEvaluator
import com.example.data.model.LessonPlanRecord
import com.example.data.model.ManagedSchoolRegistryEntry
import com.example.data.model.MasterSchoolRequestRecord
import com.example.data.model.NotificationCategories
import com.example.data.model.NotificationRecipientRoles
import com.example.data.model.ParentNotice
import com.example.data.model.PendingChangeRequest
import com.example.data.model.PendingPayloadCodec
import com.example.data.model.PersistentUndoPayload
import com.example.data.model.PinAccountRecord
import com.example.data.model.PinAccountRoles
import com.example.data.model.PinRequestTypes
import com.example.data.model.PinSecurityHelper
import com.example.data.model.RecentChatEntry
import com.example.data.model.SchoolChatMessage
import com.example.data.model.SchoolDefaults
import com.example.data.model.SchoolLifePhotoRecord
import com.example.data.model.SchoolRoutineDoc
import com.example.data.model.SchoolStatusValues
import com.example.data.model.SchoolTeacherMember
import com.example.data.model.SchoolWorkspace
import com.example.data.model.SmartNotificationItem
import com.example.data.model.StudentMarkRecord
import com.example.data.model.StudentRecord
import com.example.data.model.StudentUniqueIdGenerator
import com.example.data.model.SubjectDefinition
import com.example.data.model.SystemSnapshotEntry
import com.example.data.model.TeacherApprovalStatuses
import com.example.data.model.TeacherLeaveProxyRecord
import com.example.data.model.TeacherProfile
import com.example.data.model.TeacherRoles
import com.example.data.model.WriteVersionGuard
import com.example.data.model.generateShortId
import com.example.data.model.normalizeSchoolId
import com.example.export.ExcelBackupManager
import com.example.export.RestoreModuleScope
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import com.example.util.NetworkMonitor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

data class YearStudentsPartition(
    val activeStudents: List<StudentRecord> = emptyList(),
    val softDeletedStudents: List<StudentRecord> = emptyList(),
    val allYearsActiveStudents: List<StudentRecord> = emptyList()
)

data class OtherRoomPopulation(
    val roomId: String,
    val studentCountAllYears: Int,
    val schoolName: String = ""
)

data class SyncDiagnosticsReport(
    val activeRoomId: String,
    val cacheStudentCountYear: Int = 0,
    val serverStudentCountYear: Int? = null,
    val serverStudentCountAllYears: Int? = null,
    val serverWorkspaceExists: Boolean? = null,
    val serverPendingChangesCount: Int = 0,
    val hasLocalPendingWrites: Boolean = false,
    val otherPopulatedRooms: List<OtherRoomPopulation> = emptyList(),
    val serverError: String? = null
)

class SchoolRepository(
    private val db: FirebaseFirestore,
    private val isOnlineProvider: () -> Boolean = { true }
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        isOnlineProvider = { NetworkMonitor.isCurrentlyOnline(context.applicationContext) }
    )

    private suspend fun <T> Task<T>.awaitWriteOfflineSafe(): T? {
        val timeoutMs = if (isOnlineProvider()) 3500L else 200L
        return withTimeoutOrNull(timeoutMs) { await() }
    }

    private suspend fun getDocOfflineSafe(
        ref: com.google.firebase.firestore.DocumentReference
    ): DocumentSnapshot? {
        if (isOnlineProvider()) {
            val onlineSnap = withTimeoutOrNull(2500L) {
                runCatching { ref.get().await() }.getOrNull()
            }
            if (onlineSnap != null) return onlineSnap
        }
        return runCatching { ref.get(Source.CACHE).await() }.getOrNull()
    }

    private suspend fun getQueryOfflineSafe(query: Query): com.google.firebase.firestore.QuerySnapshot? {
        if (isOnlineProvider()) {
            val onlineSnap = withTimeoutOrNull(2500L) {
                runCatching { query.get().await() }.getOrNull()
            }
            if (onlineSnap != null) return onlineSnap
        }
        return runCatching { query.get(Source.CACHE).await() }.getOrNull()
    }

    private fun requireSchoolId(schoolId: String): String {
        val clean = normalizeSchoolId(schoolId)
        require(clean.length >= 2) { "A valid School ID (at least 2 characters) is required." }
        return clean
    }

    private fun schoolDoc(schoolId: String) =
        db.collection("schools").document(requireSchoolId(schoolId))

    private fun handleFlowError(error: Throwable, op: OperationType, path: String): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        return error
    }

    // ─────────────────────────── SCHOOL WORKSPACE ENTRY & SETTINGS ───────────────────────────

    suspend fun fetchSchoolWorkspaceOnce(rawSchoolId: String): Result<SchoolWorkspace?> {
        val cleanId = normalizeSchoolId(rawSchoolId)
        if (cleanId.length < 2) return Result.success(null)
        val path = "schools/$cleanId"
        return try {
            val snap = db.collection("schools").document(cleanId).get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                Result.success(FirestoreSafeParser.parseSchoolWorkspace(snap))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    private val masterControlPlane by lazy {
        MasterControlPlaneService(db = db, isOnlineProvider = isOnlineProvider)
    }

    /**
     * Direct self-creation of non-master schools is permanently disabled.
     * Callers must go through [submitNewSchoolRequest] + [completeNewSchoolActivationWithPin].
     */
    suspend fun createSchoolWorkspace(
        rawSchoolId: String,
        schoolName: String,
        emisCode: String,
        upazilaDistrict: String,
        teacherName: String,
        deviceId: String,
        phoneNumber: String = "",
        passwordHash: String = ""
    ): Result<String> {
        return Result.failure(
            IllegalStateException(
                "নতুন স্কুল সরাসরি খোলা বন্ধ করা হয়েছে। মাস্টার অ্যাডমিনের কাছে আবেদন পাঠিয়ে ৫-মিনিটের ১-বারের পিন দিয়ে সক্রিয় করুন।"
            )
        )
    }

    suspend fun joinSchoolWorkspace(
        rawSchoolId: String,
        teacherName: String,
        deviceId: String,
        phoneNumber: String = "",
        passwordHash: String = "",
        isPasswordReset: Boolean = false
    ): Result<String> {
        val cleanId = normalizeSchoolId(rawSchoolId)
        val path = "schools/$cleanId"
        return try {
            require(cleanId.length >= 2) { "Enter a valid School ID (at least 2 characters)." }
            require(teacherName.isNotBlank()) { "Please enter your Teacher Name." }

            val docRef = db.collection("schools").document(cleanId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(
                    IllegalStateException("No school found with ID '$cleanId'. Ask your School Admin for the exact ID, or create a new school.")
                )
            }

            val existing = FirestoreSafeParser.parseSchoolWorkspace(snap)
                ?: SchoolWorkspace(schoolId = cleanId)

            val cleanName = teacherName.trim().take(100)
            val normPhone = TeacherProfile.normalizePhone(phoneNumber)
            val cleanHash = passwordHash.trim()

            // v1.1 -> v1.2 Teachers Panel migration:
            // Preserve all students/subjects/marks/attendance; reset ONLY the Teachers panel so the first
            // teacher who signs into this updated version becomes School Admin automatically.
            if (existing.teachersPanelVersion < 2L) {
                val firstV2Admin = SchoolTeacherMember(
                    deviceId = deviceId,
                    name = cleanName,
                    phoneNumber = normPhone,
                    passwordHash = cleanHash,
                    role = TeacherRoles.ADMIN,
                    joinedAtMs = System.currentTimeMillis()
                )
                docRef.update(
                    mapOf(
                        "teachersPanelVersion" to 2L,
                        "adminDeviceId" to deviceId.take(64),
                        "adminName" to cleanName,
                        "teachers" to listOf(firstV2Admin.toMap()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                return Result.success(cleanId)
            }

            // Match uniquely by normalized Phone Number first so multiple devices never duplicate a teacher,
            // and separate phones on one shared tablet never collide or overwrite each other.
            val matchedByPhone = if (normPhone.isNotBlank()) {
                existing.teachers.firstOrNull {
                    it.phoneNumber.isNotBlank() && TeacherProfile.normalizePhone(it.phoneNumber) == normPhone
                }
            } else null

            val matchedLegacyByDevice = if (matchedByPhone == null) {
                existing.teachers.firstOrNull {
                    it.deviceId == deviceId && it.phoneNumber.isBlank()
                } ?: if (normPhone.isBlank()) existing.teachers.firstOrNull { it.deviceId == deviceId } else null
            } else null

            val matchedExisting = matchedByPhone ?: matchedLegacyByDevice

            // Verify password server-state when account already has a password hash and not resetting via OTP
            if (matchedExisting != null &&
                matchedExisting.passwordHash.isNotBlank() &&
                cleanHash.isNotBlank() &&
                !isPasswordReset &&
                matchedExisting.passwordHash != cleanHash
            ) {
                return Result.failure(
                    IllegalArgumentException("Incorrect password for $normPhone. Use 'Forgot Password?' if needed.")
                )
            }

            val hasAnyAdmin = existing.teachers.any { it.role.equals(TeacherRoles.ADMIN, ignoreCase = true) } ||
                (existing.teachers.isEmpty() && existing.adminDeviceId.isNotBlank())

            val role = when {
                matchedExisting?.role.equals(TeacherRoles.ADMIN, ignoreCase = true) -> TeacherRoles.ADMIN
                matchedLegacyByDevice != null && existing.isDeviceAdmin(deviceId) -> TeacherRoles.ADMIN
                !hasAnyAdmin -> TeacherRoles.ADMIN
                else -> TeacherRoles.USER
            }

            val effectiveHash = when {
                isPasswordReset && cleanHash.isNotBlank() -> cleanHash
                !matchedExisting?.passwordHash.isNullOrBlank() -> matchedExisting!!.passwordHash
                else -> cleanHash
            }

            val approvalStatus = when {
                role == TeacherRoles.ADMIN -> TeacherApprovalStatuses.APPROVED
                matchedExisting != null -> matchedExisting.normalizedApprovalStatus()
                else -> TeacherApprovalStatuses.PENDING
            }

            val updatedMember = SchoolTeacherMember(
                deviceId = deviceId,
                name = cleanName,
                phoneNumber = normPhone.ifBlank { matchedExisting?.phoneNumber.orEmpty() },
                passwordHash = effectiveHash,
                role = role,
                joinedAtMs = matchedExisting?.joinedAtMs?.takeIf { it > 0L } ?: System.currentTimeMillis(),
                nameEn = matchedExisting?.nameEn.orEmpty(),
                nameBn = matchedExisting?.nameBn.orEmpty(),
                designation = matchedExisting?.designation.orEmpty(),
                classTeacherOf = matchedExisting?.classTeacherOf.orEmpty(),
                photoDriveUrl = matchedExisting?.photoDriveUrl.orEmpty(),
                approvalStatus = approvalStatus
            )

            val remainingTeachers = existing.teachers.filterNot { member ->
                val samePhone = normPhone.isNotBlank() &&
                    member.phoneNumber.isNotBlank() &&
                    TeacherProfile.normalizePhone(member.phoneNumber) == normPhone
                val sameLegacySlot = matchedByPhone == null && matchedLegacyByDevice != null && member == matchedLegacyByDevice
                samePhone || sameLegacySlot
            }

            val updatedTeachers = (remainingTeachers + updatedMember).take(60).map { it.toMap() }
            val updates = mutableMapOf<String, Any>(
                "teachersPanelVersion" to 2L,
                "teachers" to updatedTeachers,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (role == TeacherRoles.ADMIN) {
                updates["adminDeviceId"] = deviceId.take(64)
                updates["adminName"] = cleanName
            }

            docRef.update(updates).await()
            Result.success(cleanId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /** Clears all existing teachers & resets admin so the Teachers/Admin panel starts fresh without touching student data */
    suspend fun resetTeachersAndAdminPanel(
        rawSchoolId: String,
        newAdminName: String,
        adminDeviceId: String,
        phoneNumber: String = "",
        plainPassword: String = "",
        passwordHash: String = ""
    ): Result<Unit> {
        val cleanId = normalizeSchoolId(rawSchoolId)
        val path = "schools/$cleanId"
        return try {
            require(cleanId.length >= 2) { "A valid School ID is required." }
            require(newAdminName.isNotBlank()) { "Admin teacher name is required." }

            val cleanName = newAdminName.trim().take(100)
            val effectiveHash = when {
                passwordHash.isNotBlank() -> passwordHash.trim()
                plainPassword.isNotBlank() -> TeacherProfile.hashPassword(plainPassword)
                else -> ""
            }
            val freshAdminMember = SchoolTeacherMember(
                deviceId = adminDeviceId,
                name = cleanName,
                phoneNumber = TeacherProfile.normalizePhone(phoneNumber),
                passwordHash = effectiveHash,
                role = TeacherRoles.ADMIN,
                joinedAtMs = System.currentTimeMillis()
            )

            schoolDoc(cleanId).update(
                mapOf(
                    "teachersPanelVersion" to 2L,
                    "adminDeviceId" to adminDeviceId.take(64),
                    "adminName" to cleanName,
                    "teachers" to listOf(freshAdminMember.toMap()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeSchoolWorkspace(schoolId: String): Flow<SchoolWorkspace?> = flow {
        val id = requireSchoolId(schoolId)
        val path = "schools/$id"
        emitAll(
            db.collection("schools").document(id)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        FirestoreSafeParser.parseSchoolWorkspace(snapshot)
                    } else null
                }
                .catch { error -> throw handleFlowError(error, OperationType.GET, path) }
        )
    }

    fun observeHasPendingSync(schoolId: String): Flow<Boolean> = flow {
        val id = requireSchoolId(schoolId)
        val studentsPending = schoolDoc(id).collection("students")
            .snapshots(MetadataChanges.INCLUDE)
            .map { it.metadata.hasPendingWrites() }
            .catch { emit(false) }
        val attendancePending = schoolDoc(id).collection("attendanceLogs")
            .snapshots(MetadataChanges.INCLUDE)
            .map { it.metadata.hasPendingWrites() }
            .catch { emit(false) }
        val changesPending = schoolDoc(id).collection("pendingChanges")
            .snapshots(MetadataChanges.INCLUDE)
            .map { it.metadata.hasPendingWrites() }
            .catch { emit(false) }
        emitAll(
            combine(studentsPending, attendancePending, changesPending) { a, b, c ->
                a || b || c
            }
        )
    }

    suspend fun syncPendingWritesAndCheckUpdates(schoolId: String): Result<SchoolWorkspace?> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId"
        return try {
            withTimeoutOrNull(6000L) {
                db.waitForPendingWrites().await()
            }
            val snap = if (isOnlineProvider()) {
                withTimeoutOrNull(4500L) {
                    schoolDoc(cleanId).get(Source.SERVER).await()
                } ?: schoolDoc(cleanId).get(Source.CACHE).await()
            } else {
                schoolDoc(cleanId).get(Source.CACHE).await()
            }
            val ws = if (snap.exists()) {
                FirestoreSafeParser.parseSchoolWorkspace(snap)
            } else null
            Result.success(ws)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun saveAppUpdateMetadata(
        schoolId: String,
        latestVersionCode: Long,
        latestVersionName: String,
        updateUrl: String,
        releaseNotes: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId"
        val normalizedUrl = UpdateLinkHelper.normalizeWebUrl(updateUrl).take(500)
        return try {
            schoolDoc(cleanId).update(
                mapOf(
                    "latestAppVersionCode" to latestVersionCode.coerceIn(0L, 999999L),
                    "latestAppVersionName" to latestVersionName.trim().take(20),
                    "appUpdateUrl" to normalizedUrl,
                    "appUpdateNotes" to releaseNotes.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSchoolDetails(
        schoolId: String,
        schoolName: String,
        emisCode: String,
        upazilaDistrict: String,
        defaultAcademicYear: Long,
        displaySchoolCode: String? = null
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId"
        return try {
            SchoolDefaults.validateNonMasterIdentity(
                schoolId = cleanId,
                displayCode = displaySchoolCode.orEmpty(),
                emisCode = emisCode
            )?.let { msg ->
                return Result.failure(IllegalArgumentException(msg))
            }
            val fields = mutableMapOf<String, Any>(
                "schoolName" to schoolName.trim().ifBlank { "My School" }.take(150),
                "displaySchoolCode" to cleanId.take(32),
                "emisCode" to emisCode.trim().take(30),
                "upazilaDistrict" to upazilaDistrict.trim().take(100),
                "defaultAcademicYear" to defaultAcademicYear.coerceIn(2020L, 2050L),
                "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                "updatedByRole" to WriteVersionGuard.UPDATED_BY_ROLE_ADMIN,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            schoolDoc(cleanId).update(fields).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDisplayCodeAndEmis(
        schoolId: String,
        displaySchoolCode: String,
        emisCode: String,
        schoolName: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId"
        return try {
            val isMaster = SchoolDefaults.isMasterSchool(cleanId)
            val requestedCode = normalizeSchoolId(displaySchoolCode)
            if (!isMaster && requestedCode.isNotBlank() && SchoolDefaults.isReservedMasterCode(requestedCode)) {
                return Result.failure(
                    IllegalArgumentException("মাস্টার স্কুল কোড (${SchoolDefaults.SCHOOL_CODE}) সংরক্ষিত — অন্য স্কুলে ব্যবহার করা যাবে না।")
                )
            }
            val cleanCode = if (isMaster) SchoolDefaults.SCHOOL_CODE else cleanId
            val cleanEmis = emisCode.trim().ifBlank {
                if (isMaster) SchoolDefaults.EMIS_CODE else ""
            }.take(30)
            val cleanName = schoolName.trim().ifBlank {
                if (isMaster) SchoolDefaults.SCHOOL_NAME_EN else cleanId
            }.take(150)
            SchoolDefaults.validateNonMasterIdentity(
                schoolId = cleanId,
                displayCode = cleanCode,
                emisCode = cleanEmis
            )?.let { msg ->
                return Result.failure(IllegalArgumentException(msg))
            }
            schoolDoc(cleanId).update(
                mapOf(
                    "displaySchoolCode" to cleanCode.take(32),
                    "emisCode" to cleanEmis,
                    "schoolName" to cleanName,
                    "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                    "updatedByRole" to WriteVersionGuard.UPDATED_BY_ROLE_ADMIN,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun transferAdminRole(
        schoolId: String,
        workspace: SchoolWorkspace,
        newAdminDeviceId: String,
        newAdminName: String
    ): Result<Unit> {
        val path = "schools/$schoolId"
        return try {
            val nextTeachers = workspace.teachers.map { member ->
                val matchesTarget = member.deviceId == newAdminDeviceId &&
                    (newAdminName.isBlank() || member.name.equals(newAdminName, ignoreCase = true) ||
                        workspace.teachers.count { it.deviceId == newAdminDeviceId } == 1)
                val nextRole = if (matchesTarget) TeacherRoles.ADMIN else TeacherRoles.USER
                member.copy(role = nextRole).toMap()
            }
            schoolDoc(schoolId).update(
                mapOf(
                    "adminDeviceId" to newAdminDeviceId.take(64),
                    "adminName" to newAdminName.trim().ifBlank { "Admin Teacher" }.take(100),
                    "teachers" to nextTeachers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeTeacherMember(
        schoolId: String,
        workspace: SchoolWorkspace,
        targetMember: SchoolTeacherMember
    ): Result<Unit> {
        val path = "schools/$schoolId"
        return try {
            val targetIsAdmin = targetMember.role.equals(TeacherRoles.ADMIN, ignoreCase = true) ||
                (targetMember.deviceId.isNotBlank() && targetMember.deviceId == workspace.adminDeviceId)
            require(!targetIsAdmin) { "Cannot remove the School Admin. Transfer Admin role first if needed." }

            val targetNormPhone = TeacherProfile.normalizePhone(targetMember.phoneNumber)
            val nextTeachers = workspace.teachers.filterNot { member ->
                val samePhone = targetNormPhone.isNotBlank() &&
                    member.phoneNumber.isNotBlank() &&
                    TeacherProfile.normalizePhone(member.phoneNumber) == targetNormPhone
                val sameDeviceAndName = targetNormPhone.isBlank() &&
                    member.deviceId == targetMember.deviceId &&
                    member.name.equals(targetMember.name, ignoreCase = true)
                samePhone || sameDeviceAndName
            }.map { it.toMap() }

            schoolDoc(schoolId).update(
                mapOf(
                    "teachers" to nextTeachers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Ensures an already-logged-in existing teacher is present in `schools/{schoolId}.teachers`
     * without duplicating phones, altering existing roles, or overwriting `joinedAtMs`.
     */
    suspend fun ensureLoggedInTeacherPresence(
        schoolId: String,
        existingWorkspace: SchoolWorkspace,
        deviceId: String,
        teacherName: String,
        teacherPhone: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val cleanName = teacherName.trim().take(100)
        if (cleanName.isBlank() || existingWorkspace.teachersPanelVersion < 2L) {
            return Result.success(Unit)
        }
        val normPhone = TeacherProfile.normalizePhone(teacherPhone)
        val alreadyListed = existingWorkspace.teachers.any { member ->
            (normPhone.isNotBlank() && TeacherProfile.normalizePhone(member.phoneNumber) == normPhone) ||
                (normPhone.isBlank() && member.deviceId == deviceId)
        }
        if (alreadyListed) return Result.success(Unit)

        val path = "schools/$cleanId"
        return try {
            val docRef = schoolDoc(cleanId)
            val snap = docRef.get().await()
            val fresh = FirestoreSafeParser.parseSchoolWorkspace(snap) ?: return Result.success(Unit)
            val freshAlreadyListed = fresh.teachers.any { member ->
                (normPhone.isNotBlank() && TeacherProfile.normalizePhone(member.phoneNumber) == normPhone) ||
                    (normPhone.isBlank() && member.deviceId == deviceId)
            }
            if (freshAlreadyListed) return Result.success(Unit)

            val hasAnyAdmin = fresh.teachers.any { it.role.equals(TeacherRoles.ADMIN, ignoreCase = true) } ||
                (fresh.teachers.isEmpty() && fresh.adminDeviceId.isNotBlank())
            val role = when {
                fresh.isDeviceAdmin(deviceId) -> TeacherRoles.ADMIN
                !hasAnyAdmin -> TeacherRoles.ADMIN
                else -> TeacherRoles.USER
            }
            val member = SchoolTeacherMember(
                deviceId = deviceId,
                name = cleanName,
                phoneNumber = normPhone,
                passwordHash = "",
                role = role,
                joinedAtMs = System.currentTimeMillis()
            )
            val updatedTeachers = (fresh.teachers + member).take(60).map { it.toMap() }
            val updates = mutableMapOf<String, Any>(
                "teachersPanelVersion" to 2L,
                "teachers" to updatedTeachers,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (role == TeacherRoles.ADMIN) {
                updates["adminDeviceId"] = deviceId.take(64)
                updates["adminName"] = cleanName
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveExamConfigsDirect(schoolId: String, configs: List<ExamTermConfig>): Result<Unit> {
        val path = "schools/$schoolId"
        return try {
            val normalized = ExamDefaults.ensureThreeExams(configs).map { it.toMap() }
            schoolDoc(schoolId).update(
                mapOf(
                    "examConfigs" to normalized,
                    "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                    "updatedByRole" to WriteVersionGuard.UPDATED_BY_ROLE_ADMIN,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ─────────────────────────── STUDENTS & YEAR-END PROMOTION ───────────────────────────

    fun observeStudentsPartitioned(schoolId: String, academicYear: Int): Flow<YearStudentsPartition> = flow {
        val id = requireSchoolId(schoolId)
        val path = "schools/$id/students"
        val studentsFlow = schoolDoc(id).collection("students")
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    FirestoreSafeParser.parseStudent(doc)
                }
            }
            .flowOn(Dispatchers.Default)
            .catch { error -> throw handleFlowError(error, OperationType.LIST, path) }

        val marksFlow = schoolDoc(id).collection("studentMarks")
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    FirestoreSafeParser.parseStudentMarkRecord(doc)
                }.associateBy { it.studentDocId.ifBlank { it.id } }
            }
            .flowOn(Dispatchers.Default)
            .catch { emit(emptyMap()) }

        emitAll(
            combine(studentsFlow, marksFlow) { rawStudents, marksByStudentId ->
                val yearLong = academicYear.toLong()
                val allActive = rawStudents
                    .filter { !it.deleted }
                    .map { stu ->
                        val markOverlay = marksByStudentId[stu.id]
                        if (markOverlay != null && markOverlay.marks.isNotEmpty()) {
                            val merged = stu.examResults.toMutableMap()
                            markOverlay.marks.forEach { (k, v) ->
                                if (k.isNotBlank() && v.isNotBlank()) merged[k] = v
                            }
                            stu.copy(
                                uniqueStudentId = stu.uniqueStudentId.ifBlank { markOverlay.uniqueStudentId },
                                examResults = merged
                            )
                        } else {
                            stu
                        }
                    }
                    .sortedWith(
                        compareBy<StudentRecord> { ClassLevels.sortOrder(it.classLevel) }
                            .thenBy { it.rollSortKey() }
                            .thenBy { it.rollNumber }
                            .thenBy { it.primaryName().lowercase() }
                    )
                val active = allActive.filter { it.academicYear == yearLong }
                val deleted = rawStudents
                    .filter { it.deleted && it.academicYear == yearLong }
                    .sortedByDescending { it.deletedAtMs }
                YearStudentsPartition(
                    activeStudents = active,
                    softDeletedStudents = deleted,
                    allYearsActiveStudents = allActive
                )
            }.flowOn(Dispatchers.Default)
        )
    }

    fun observeStudents(schoolId: String, academicYear: Int): Flow<List<StudentRecord>> =
        observeStudentsPartitioned(schoolId, academicYear).map { it.activeStudents }

    fun observeSoftDeletedStudents(schoolId: String, academicYear: Int): Flow<List<StudentRecord>> =
        observeStudentsPartitioned(schoolId, academicYear).map { it.softDeletedStudents }

    suspend fun fetchAllStudentsOnce(schoolId: String): List<StudentRecord> {
        val id = requireSchoolId(schoolId)
        val query = schoolDoc(id).collection("students")
        val snap = getQueryOfflineSafe(query) ?: return emptyList()
        return snap.documents.mapNotNull { doc ->
            FirestoreSafeParser.parseStudent(doc)
        }.filter { !it.deleted }.sortedWith(
            compareBy<StudentRecord> { it.academicYear }
                .thenBy { ClassLevels.sortOrder(it.classLevel) }
                .thenBy { it.rollSortKey() }
                .thenBy { it.rollNumber }
        )
    }

    suspend fun createStudentDirect(
        schoolId: String,
        student: StudentRecord,
        actorName: String
    ): Result<String> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/students"
        return try {
            require(student.studentNameBn.isNotBlank() || student.studentNameEn.isNotBlank()) {
                "Student Name (Bangla) is required."
            }
            require(student.rollNumber.isNotBlank()) { "Roll number is required." }
            val colRef = schoolDoc(cleanId).collection("students")
            val docRef = if (student.id.isNotBlank()) colRef.document(student.id) else colRef.document()
            val assignedUniqueId = if (student.uniqueStudentId.isNotBlank()) {
                student.uniqueStudentId
            } else {
                val existing = fetchAllStudentsOnce(cleanId)
                StudentUniqueIdGenerator.nextAvailableId(existing, student.academicYear.toInt())
            }
            val prepared = student.copy(uniqueStudentId = assignedUniqueId)
            docRef.set(prepared.toCreateMapForSchool(cleanId, actorName)).awaitWriteOfflineSafe()
            if (prepared.examResults.isNotEmpty() || prepared.archivedMarks.isNotEmpty()) {
                val markRec = StudentMarkRecord(
                    id = docRef.id,
                    schoolId = cleanId,
                    studentDocId = docRef.id,
                    uniqueStudentId = assignedUniqueId,
                    academicYear = prepared.academicYear,
                    marks = prepared.examResults,
                    updatedByName = actorName
                )
                schoolDoc(cleanId).collection("studentMarks").document(docRef.id)
                    .set(markRec.toCreateOrUpdateMap(cleanId))
                    .awaitWriteOfflineSafe()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStudentDirect(
        schoolId: String,
        student: StudentRecord,
        actorName: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        require(student.id.isNotBlank()) { "Student ID is required for update." }
        val path = "schools/$cleanId/students/${student.id}"
        return try {
            val fields = student.copy(
                lastUpdatedByName = actorName.ifBlank { student.lastUpdatedByName }
            ).toMutableFieldMap()
            schoolDoc(cleanId).collection("students").document(student.id).update(fields).awaitWriteOfflineSafe()
            if (student.examResults.isNotEmpty() || student.archivedMarks.isNotEmpty()) {
                val markRec = StudentMarkRecord(
                    id = student.id,
                    schoolId = cleanId,
                    studentDocId = student.id,
                    uniqueStudentId = student.uniqueStudentId,
                    academicYear = student.academicYear,
                    marks = student.examResults,
                    updatedByName = actorName
                )
                schoolDoc(cleanId).collection("studentMarks").document(student.id)
                    .set(markRec.toCreateOrUpdateMap(cleanId))
                    .awaitWriteOfflineSafe()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * High-priority delta-only marks update for a single student.
     * Writes ONLY changed `examResults.*` / `archivedMarks.*` keys and `v2_secure` metadata
     * to `students/{id}` and merges the changed mark entries into `studentMarks/{id}`.
     */
    suspend fun patchStudentMarksDeltaDirect(
        schoolId: String,
        studentId: String,
        uniqueStudentId: String,
        academicYear: Long,
        marksDelta: Map<String, String>,
        archivedMarksDelta: Map<String, String>,
        actorName: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val cleanStuId = studentId.trim()
        require(cleanStuId.isNotBlank()) { "Student ID is required for marks delta patch." }
        if (marksDelta.isEmpty() && archivedMarksDelta.isEmpty()) return Result.success(Unit)
        val path = "schools/$cleanId/students/$cleanStuId"
        return try {
            val cleanActor = actorName.trim().take(100)
            val studentUpdate = mutableMapOf<String, Any>(
                "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                "updatedByRole" to WriteVersionGuard.UPDATED_BY_ROLE_ADMIN,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanActor.isNotBlank()) {
                studentUpdate["lastUpdatedByName"] = cleanActor
            }
            val marksMerged = mutableMapOf<String, Any>()
            marksDelta.forEach { (rawKey, rawVal) ->
                val k = rawKey.trim().take(90)
                if (k.isBlank()) return@forEach
                val v = rawVal.trim().take(20)
                if (v.isBlank()) {
                    studentUpdate["examResults.$k"] = FieldValue.delete()
                    marksMerged[k] = FieldValue.delete()
                } else {
                    studentUpdate["examResults.$k"] = v
                    marksMerged[k] = v
                }
            }
            archivedMarksDelta.forEach { (rawKey, rawVal) ->
                val k = rawKey.trim().take(120)
                val v = rawVal.trim().take(30)
                if (k.isNotBlank() && v.isNotBlank()) {
                    studentUpdate["archivedMarks.$k"] = v
                }
            }

            val batch = db.batch()
            batch.update(schoolDoc(cleanId).collection("students").document(cleanStuId), studentUpdate)
            val markRef = schoolDoc(cleanId).collection("studentMarks").document(cleanStuId)
            if (marksMerged.isNotEmpty()) {
                val mergePayload = mutableMapOf<String, Any>(
                    "schoolId" to cleanId,
                    "studentDocId" to cleanStuId,
                    "academicYear" to academicYear.coerceIn(2020L, 2050L),
                    "marks" to marksMerged,
                    "updatedByName" to cleanActor,
                    "updatedAtMs" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (uniqueStudentId.isNotBlank()) {
                    mergePayload["uniqueStudentId"] = uniqueStudentId.trim().take(32)
                }
                batch.set(markRef, mergePayload, SetOptions.merge())
            }
            batch.commit().awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Soft-deletes a student record without destroying Firebase data so Admin can recover it anytime.
     */
    suspend fun deleteStudentDirect(
        schoolId: String,
        studentId: String,
        actorName: String = "Teacher"
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/students/$studentId"
        return try {
            require(studentId.isNotBlank()) { "Student ID is required." }
            schoolDoc(cleanId).collection("students").document(studentId).update(
                mapOf(
                    "isDeleted" to true,
                    "deletedAtMs" to System.currentTimeMillis(),
                    "deletedBy" to actorName.trim().ifBlank { "Teacher" }.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun restoreSoftDeletedStudentDirect(
        schoolId: String,
        studentId: String,
        actorName: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/students/$studentId"
        return try {
            require(studentId.isNotBlank()) { "Student ID is required." }
            schoolDoc(cleanId).collection("students").document(studentId).update(
                mapOf(
                    "isDeleted" to false,
                    "deletedAtMs" to 0L,
                    "deletedBy" to "",
                    "lastUpdatedByName" to actorName.trim().ifBlank { "Admin" }.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun batchUpdateStudentsDirect(
        schoolId: String,
        updatesByStudentId: Map<String, Map<String, Any>>,
        actorName: String
    ): Result<Int> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/students"
        return try {
            if (updatesByStudentId.isEmpty()) return Result.success(0)
            val col = schoolDoc(cleanId).collection("students")
            val entries = updatesByStudentId.entries.filter { it.key.isNotBlank() && it.value.isNotEmpty() }
            entries.chunked(200).forEach { chunk ->
                val batch = db.batch()
                val markCol = schoolDoc(cleanId).collection("studentMarks")
                chunk.forEach { (stuId, rawFields) ->
                    val fields = mutableMapOf<String, Any>()
                    val markSubUpdates = mutableMapOf<String, Any>()
                    rawFields.forEach { (k, v) ->
                        val isStringMapEntry = k.startsWith("examResults.") ||
                            k.startsWith("subjectValues.") ||
                            k.startsWith("customValues.") ||
                            k.startsWith("sectorNotes.") ||
                            k.startsWith("archivedMarks.")
                        if ((k.startsWith("examResults.") || k.startsWith("subjectValues.")) &&
                            v is String && v.isBlank()
                        ) {
                            fields[k] = FieldValue.delete()
                            if (k.startsWith("examResults.")) {
                                val markKey = k.removePrefix("examResults.")
                                markSubUpdates["marks.$markKey"] = FieldValue.delete()
                            }
                        } else if (isStringMapEntry) {
                            val cleanVal = FirestoreSafeParser.anyToCleanString(v).trim()
                            if (cleanVal.isBlank() && (k.startsWith("examResults.") || k.startsWith("subjectValues."))) {
                                fields[k] = FieldValue.delete()
                                if (k.startsWith("examResults.")) {
                                    val markKey = k.removePrefix("examResults.")
                                    markSubUpdates["marks.$markKey"] = FieldValue.delete()
                                }
                            } else {
                                fields[k] = cleanVal
                                if (k.startsWith("examResults.")) {
                                    val markKey = k.removePrefix("examResults.")
                                    markSubUpdates["marks.$markKey"] = cleanVal
                                }
                            }
                        } else {
                            fields[k] = v
                        }
                    }
                    if (actorName.isNotBlank()) {
                        fields["lastUpdatedByName"] = actorName.trim().take(100)
                    }
                    fields["appVersion"] = WriteVersionGuard.APP_WRITE_VERSION
                    fields["updatedByRole"] = WriteVersionGuard.UPDATED_BY_ROLE_ADMIN
                    fields["updatedAt"] = FieldValue.serverTimestamp()
                    batch.update(col.document(stuId), fields)
                    if (markSubUpdates.isNotEmpty()) {
                        val flatMarks = markSubUpdates.entries
                            .filter { it.key.startsWith("marks.") && it.value is String }
                            .associate { it.key.removePrefix("marks.") to (it.value as String) }
                        if (flatMarks.isNotEmpty()) {
                            batch.set(
                                markCol.document(stuId),
                                mapOf(
                                    "schoolId" to cleanId,
                                    "studentDocId" to stuId,
                                    "marks" to flatMarks,
                                    "updatedByName" to actorName.trim().take(100),
                                    "updatedAtMs" to System.currentTimeMillis(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                ),
                                SetOptions.merge()
                            )
                        }
                    }
                }
                batch.commit().awaitWriteOfflineSafe()
            }
            Result.success(entries.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Non-destructively reconciles `students/{id}.examResults` and `studentMarks/{id}.marks`
     * on the Firestore server so BOTH collections contain every saved mark and canonical
     * `${examId}__${spec.subjectId}` keys alongside any existing alias/code keys.
     * Never deletes or overwrites any existing non-blank mark value.
     */
    suspend fun reconcileAllMarksForWebSync(
        schoolId: String,
        examConfigs: List<ExamTermConfig>,
        actorName: String = "Teacher"
    ): Result<Int> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/students"
        return try {
            withTimeoutOrNull(6000L) {
                db.waitForPendingWrites().await()
            }
            val stuCol = schoolDoc(cleanId).collection("students")
            val markCol = schoolDoc(cleanId).collection("studentMarks")

            val stuSnap = getQueryOfflineSafe(stuCol) ?: return Result.success(0)
            val markSnap = getQueryOfflineSafe(markCol)
            val marksByStuId = markSnap?.documents
                ?.mapNotNull { FirestoreSafeParser.parseStudentMarkRecord(it) }
                ?.associateBy { it.studentDocId.ifBlank { it.id } }
                .orEmpty()

            val normalizedExams = ExamDefaults.ensureThreeExams(examConfigs)
            val pendingPatches = mutableListOf<Triple<StudentRecord, Map<String, String>, Boolean>>()

            stuSnap.documents.mapNotNull { FirestoreSafeParser.parseStudent(it) }
                .filter { !it.deleted }
                .forEach { stu ->
                    val markOverlay = marksByStuId[stu.id]
                    val merged = stu.examResults.toMutableMap()
                    var changedStudentDoc = false
                    var changedMarksDoc = markOverlay == null && merged.isNotEmpty()

                    markOverlay?.marks?.forEach { (k, v) ->
                        val cleanK = k.trim()
                        val cleanV = v.trim()
                        if (cleanK.isNotBlank() && cleanV.isNotBlank() && merged[cleanK].isNullOrBlank()) {
                            merged[cleanK] = cleanV
                            changedStudentDoc = true
                        }
                    }

                    // Also ensure any mark currently readable only via alias/termUniqueCode/subjectCode
                    // is cleanly mirrored (never overwritten!) under `${exam.examId}__${spec.subjectId}`
                    val workingStu = stu.copy(examResults = merged)
                    normalizedExams.forEach { exam ->
                        exam.subjects
                            .filter { it.appliesToClass(workingStu.classLevel) && it.subjectId.isNotBlank() }
                            .forEach { spec ->
                                val resolvedId = workingStu.resolveExamSubjectId(exam.examId, spec)
                                if (resolvedId != spec.subjectId && resolvedId.isNotBlank()) {
                                    val dstTotalKey = "${exam.examId}__${spec.subjectId}"
                                    val dstContKey = "${dstTotalKey}__cont"
                                    val dstSumKey = "${dstTotalKey}__sum"
                                    val hasDstAny = !merged[dstTotalKey].isNullOrBlank() ||
                                        !merged[dstContKey].isNullOrBlank() ||
                                        !merged[dstSumKey].isNullOrBlank()
                                    if (!hasDstAny) {
                                        val isAbs = workingStu.isExamSubjectAbsent(exam.examId, resolvedId)
                                        if (isAbs) {
                                            merged[dstTotalKey] = StudentRecord.ABSENT_MARKER
                                            changedStudentDoc = true
                                            changedMarksDoc = true
                                        } else {
                                            val c = workingStu.examContinuousRaw(exam.examId, resolvedId).trim()
                                            val s = workingStu.examSummativeRaw(exam.examId, resolvedId).trim()
                                            val t = workingStu.examMarkRaw(exam.examId, resolvedId).trim()
                                            if (c.isNotBlank()) {
                                                merged[dstContKey] = c
                                                changedStudentDoc = true
                                                changedMarksDoc = true
                                            }
                                            if (s.isNotBlank()) {
                                                merged[dstSumKey] = s
                                                changedStudentDoc = true
                                                changedMarksDoc = true
                                            }
                                            if (t.isNotBlank()) {
                                                merged[dstTotalKey] = t
                                                changedStudentDoc = true
                                                changedMarksDoc = true
                                            }
                                        }
                                    }
                                }
                            }
                    }

                    if (markOverlay != null) {
                        merged.forEach { (k, v) ->
                            if (v.isNotBlank() && markOverlay.marks[k]?.trim() != v.trim()) {
                                changedMarksDoc = true
                            }
                        }
                    }

                    if ((changedStudentDoc || changedMarksDoc) && merged.isNotEmpty()) {
                        pendingPatches.add(Triple(stu, merged.toMap(), changedStudentDoc))
                    }
                }

            if (pendingPatches.isEmpty()) return Result.success(0)

            var updatedCount = 0
            pendingPatches.chunked(150).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (stu, mergedMarks, writeStuDoc) ->
                    if (writeStuDoc) {
                        val stuUpdate = linkedMapOf<String, Any>(
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        mergedMarks.forEach { (k, v) ->
                            if (stu.examResults[k]?.trim() != v.trim()) {
                                stuUpdate["examResults.${k.take(90)}"] = v.take(20)
                            }
                        }
                        if (stuUpdate.size > 1) {
                            batch.update(stuCol.document(stu.id), stuUpdate)
                        }
                    }
                    val markRec = StudentMarkRecord(
                        id = stu.id,
                        schoolId = cleanId,
                        studentDocId = stu.id,
                        uniqueStudentId = stu.uniqueStudentId,
                        academicYear = stu.academicYear,
                        marks = mergedMarks,
                        updatedByName = actorName
                    )
                    batch.set(
                        markCol.document(stu.id),
                        markRec.toCreateOrUpdateMap(cleanId),
                        SetOptions.merge()
                    )
                    updatedCount++
                }
                batch.commit().awaitWriteOfflineSafe()
            }
            withTimeoutOrNull(5000L) {
                db.waitForPendingWrites().await()
            }
            Result.success(updatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Rolls forward an academic year (after 31 Dec or triggered manually):
     * - "Promoted" in Pre-Primary..Class 4 -> moves to next class in targetYear with nextYearRollNumber (or current roll).
     * - "Promoted" in Class 5 -> source record updated to "Passed Out".
     * - "Not Promoted" (or "Studying" when includeStudyingInSameClass == true) -> remains in SAME class in targetYear
     *   with flexible roll position (nextYearRollNumber or current roll).
     * Prevents duplicate student entries in targetYear and preserves fixed identity, photo, and comments.
     */
    suspend fun setArchiveYearAdminUnlock(
        schoolId: String,
        targetYear: Int,
        unlock: Boolean
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId"
        return try {
            val docRef = schoolDoc(cleanId)
            val snap = getDocOfflineSafe(docRef)
            val ws = snap?.let { FirestoreSafeParser.parseSchoolWorkspace(it) }
                ?: return Result.failure(IllegalStateException("School workspace not found."))
            val current = ws.unlockedArchiveYears.toMutableSet()
            if (unlock) {
                current.add(targetYear.toLong())
            } else {
                current.remove(targetYear.toLong())
            }
            docRef.update(
                mapOf(
                    "unlockedArchiveYears" to current.sorted().take(25),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveClassWhatsAppGroupLink(
        schoolId: String,
        classKey: String,
        inviteUrl: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val cleanKey = classKey.trim().ifBlank { "ALL_SCHOOL" }.take(32)
        val path = "schools/$cleanId"
        return try {
            val docRef = schoolDoc(cleanId)
            val snap = getDocOfflineSafe(docRef)
            val ws = snap?.let { FirestoreSafeParser.parseSchoolWorkspace(it) }
                ?: return Result.failure(IllegalStateException("School workspace not found."))
            val normalizedUrl = com.example.messaging.ContactsAndGroupHelper.normalizeWhatsAppInviteUrl(inviteUrl)
            val updatedLinks = ws.whatsappGroupLinks.toMutableMap()
            if (normalizedUrl.isBlank()) {
                updatedLinks.remove(cleanKey)
            } else {
                updatedLinks[cleanKey] = normalizedUrl
            }
            docRef.update(
                mapOf(
                    "whatsappGroupLinks" to updatedLinks.filterKeys { it.isNotBlank() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    data class PromotionExecutionResult(
        val affectedCount: Int = 0,
        val createdStudentIds: List<String> = emptyList()
    )

    suspend fun promoteStudentsToNextYear(
        schoolId: String,
        studentsToPromote: List<StudentRecord>,
        targetYear: Int,
        yearlyCustomFieldIds: Set<String>,
        actorName: String,
        includeStudyingInSameClass: Boolean = false,
        subjects: List<SubjectDefinition> = emptyList(),
        examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams()
    ): Result<PromotionExecutionResult> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/students"
        return try {
            val col = schoolDoc(cleanId).collection("students")
            val existingInTargetSnap = col.get().await()
            val allSchoolDocs = existingInTargetSnap.documents.mapNotNull { doc ->
                FirestoreSafeParser.parseStudent(doc)
            }
            val existingKeys = allSchoolDocs.mapNotNull { s ->
                if (s.academicYear != targetYear.toLong()) return@mapNotNull null
                "${s.primaryName().trim().lowercase()}|${s.fatherNameEn.trim().lowercase()}|${s.dateOfBirth.trim()}"
            }.toMutableSet()

            val runningUniquePool = allSchoolDocs.toMutableList()
            val sourceUniqueIdPatches = mutableListOf<Pair<String, String>>()

            var affectedCount = 0
            val pendingCreates = mutableListOf<Map<String, Any>>()
            val createdIds = mutableListOf<String>()
            val class5PassedOutIds = mutableListOf<String>()

            studentsToPromote.forEach { student ->
                val status = student.promotionStatus.trim()
                if (status == "Passed Out" || status == "Transferred") return@forEach

                val isPromoted = status == "Promoted"
                val isRepeatSameClass = status == "Not Promoted" ||
                    (includeStudyingInSameClass && (status == "Studying" || status.isBlank()))

                if (!isPromoted && !isRepeatSameClass) return@forEach

                val classIdx = ClassLevels.ALL.indexOf(student.classLevel)
                if (isPromoted && classIdx == ClassLevels.ALL.lastIndex) {
                    // Class 5 promoted -> completed primary school ("Passed Out")
                    if (student.id.isNotBlank()) {
                        class5PassedOutIds += student.id
                    }
                    return@forEach
                }

                val key = "${student.primaryName().trim().lowercase()}|${student.fatherNameEn.trim().lowercase()}|${student.dateOfBirth.trim()}"
                if (existingKeys.contains(key)) return@forEach
                existingKeys.add(key)

                val stableUniqueId = if (student.uniqueStudentId.isNotBlank()) {
                    student.uniqueStudentId
                } else {
                    val assigned = com.example.data.model.StudentUniqueIdGenerator.nextAvailableId(
                        runningUniquePool,
                        student.academicYear.toInt()
                    )
                    val patched = student.copy(uniqueStudentId = assigned)
                    runningUniquePool.add(patched)
                    if (student.id.isNotBlank()) {
                        sourceUniqueIdPatches += student.id to assigned
                    }
                    assigned
                }

                val nextClass = if (isPromoted && classIdx in 0 until ClassLevels.ALL.lastIndex) {
                    ClassLevels.ALL[classIdx + 1]
                } else {
                    student.classLevel
                }

                val nextRoll = student.nextYearRollNumber.trim()
                    .ifBlank { student.rollNumber.trim() }
                    .ifBlank { "01" }

                val carriedCustomValues = student.customValues
                    .filterKeys { it !in yearlyCustomFieldIds }
                    .toMutableMap()
                val baseline = com.example.data.model.LifelongPortfolioEngine.buildCarryForwardBaseline(
                    student = student,
                    subjects = subjects,
                    examConfigs = examConfigs
                )
                carriedCustomValues[com.example.data.model.CarryForwardBaseline.CUSTOM_VALUE_KEY] =
                    baseline.encodeCompact()

                val carriedSubjects = com.example.data.model.LifelongPortfolioEngine.carryForwardSubjectValues(
                    student = student,
                    subjects = subjects
                )

                val rolledRecord = student.copy(
                    id = "",
                    uniqueStudentId = stableUniqueId,
                    rollNumber = nextRoll,
                    nextYearRollNumber = "",
                    classLevel = nextClass,
                    academicYear = targetYear.toLong(),
                    totalSchoolDays = 0L,
                    daysPresent = 0L,
                    promotionStatus = "Studying",
                    customValues = carriedCustomValues,
                    subjectValues = carriedSubjects,
                    examResults = emptyMap(),
                    archivedMarks = emptyMap()
                )
                pendingCreates += rolledRecord.toCreateMapForSchool(cleanId, actorName)
            }

            sourceUniqueIdPatches.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (stuId, uidStr) ->
                    batch.update(
                        col.document(stuId),
                        mapOf(
                            "uniqueStudentId" to uidStr,
                            "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                            "updatedByRole" to WriteVersionGuard.UPDATED_BY_ROLE_ADMIN,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }

            pendingCreates.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { data ->
                    val newDocRef = col.document()
                    createdIds += newDocRef.id
                    batch.set(newDocRef, data)
                    affectedCount++
                }
                batch.commit().await()
            }

            class5PassedOutIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { stuId ->
                    batch.update(
                        col.document(stuId),
                        mapOf(
                            "promotionStatus" to "Passed Out",
                            "lastUpdatedByName" to actorName.trim().take(100),
                            "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                            "updatedByRole" to WriteVersionGuard.UPDATED_BY_ROLE_ADMIN,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    affectedCount++
                }
                batch.commit().await()
            }

            schoolDoc(cleanId).update(
                mapOf(
                    "defaultAcademicYear" to targetYear.toLong().coerceIn(2020L, 2050L),
                    "lastAutoRolloverYear" to targetYear.toLong().coerceIn(2020L, 2050L),
                    "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                    "updatedByRole" to WriteVersionGuard.UPDATED_BY_ROLE_ADMIN,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(PromotionExecutionResult(affectedCount = affectedCount, createdStudentIds = createdIds))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun rollbackPersistentSnapshot(
        schoolId: String,
        payload: PersistentUndoPayload,
        actorName: String
    ): Result<Int> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/students"
        return try {
            val col = schoolDoc(cleanId).collection("students")
            val markCol = schoolDoc(cleanId).collection("studentMarks")
            var restored = 0
            payload.students.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { st ->
                    val fields = mutableMapOf<String, Any>(
                        "academicYear" to st.academicYear.coerceIn(2020L, 2050L),
                        "classLevel" to st.classLevel.ifBlank { "Class 1" },
                        "rollNumber" to st.rollNumber,
                        "nextYearRollNumber" to st.nextYearRollNumber,
                        "promotionStatus" to st.promotionStatus.ifBlank { "Studying" },
                        "isDeleted" to st.isDeleted,
                        "lastUpdatedByName" to "Undo ($actorName)".take(100),
                        "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                        "updatedByRole" to WriteVersionGuard.UPDATED_BY_ROLE_ADMIN,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (st.uniqueStudentId.isNotBlank()) {
                        fields["uniqueStudentId"] = st.uniqueStudentId
                    }
                    if (st.examResults.isNotEmpty()) {
                        fields["examResults"] = st.examResults
                        batch.set(
                            markCol.document(st.id),
                            mapOf(
                                "schoolId" to cleanId,
                                "studentDocId" to st.id,
                                "uniqueStudentId" to st.uniqueStudentId,
                                "academicYear" to st.academicYear.coerceIn(2020L, 2050L),
                                "marks" to st.examResults,
                                "updatedByName" to "Undo ($actorName)".take(100),
                                "updatedAtMs" to System.currentTimeMillis(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            ),
                            SetOptions.merge()
                        )
                    }
                    batch.update(col.document(st.id), fields)
                    restored++
                }
                batch.commit().awaitWriteOfflineSafe()
            }

            if (payload.createdStudentIds.isNotEmpty()) {
                payload.createdStudentIds.distinct().chunked(250).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { createdId ->
                        batch.update(
                            col.document(createdId),
                            mapOf(
                                "isDeleted" to true,
                                "deletedAtMs" to System.currentTimeMillis(),
                                "deletedBy" to "Undo Promotion ($actorName)".take(100),
                                "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                                "updatedByRole" to WriteVersionGuard.UPDATED_BY_ROLE_ADMIN,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    batch.commit().awaitWriteOfflineSafe()
                }
            }

            if (payload.actionType == "CLASS_PROMOTION" && payload.sourceYear in 2020..2050) {
                schoolDoc(cleanId).update(
                    mapOf(
                        "defaultAcademicYear" to payload.sourceYear.toLong(),
                        "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                        "updatedByRole" to WriteVersionGuard.UPDATED_BY_ROLE_ADMIN,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitWriteOfflineSafe()
            }

            if (payload.snapshotId.isNotBlank()) {
                runCatching {
                    schoolDoc(cleanId).collection("systemSnapshots").document(payload.snapshotId)
                        .update("rolledBack", true)
                        .awaitWriteOfflineSafe()
                }
            }
            Result.success(restored)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun restoreBackupData(
        schoolId: String,
        students: List<StudentRecord>,
        existingStudents: List<StudentRecord>,
        subjectsToUpsert: List<SubjectDefinition>,
        customFieldsToUpsert: List<CustomFieldDef>,
        actorName: String,
        replaceMatchedExisting: Boolean = true,
        restoreScopes: Set<RestoreModuleScope> = setOf(RestoreModuleScope.FULL),
        attendanceLogsToUpsert: List<AttendanceLog> = emptyList(),
        routinesToUpsert: List<SchoolRoutineDoc> = emptyList(),
        lessonPlansToUpsert: List<LessonPlanRecord> = emptyList(),
        holidaysToUpsert: List<DpeHolidayEntry> = emptyList(),
        teacherLeavesToUpsert: List<TeacherLeaveProxyRecord> = emptyList(),
        parentNoticesToUpsert: List<ParentNotice> = emptyList(),
        schoolLifePhotosToUpsert: List<SchoolLifePhotoRecord> = emptyList(),
        customPortalsToUpsert: List<CustomGovtPortal> = emptyList()
    ): Result<Triple<Int, Int, Int>> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId"
        return try {
            val schoolRef = schoolDoc(cleanId)
            val existingByUniqueId = existingStudents
                .filter { it.uniqueStudentId.isNotBlank() }
                .associateBy { it.uniqueStudentId.trim().uppercase() }
            val existingByMatchKey = existingStudents.associateBy { s ->
                "${s.academicYear}|${s.classLevel.lowercase()}|${s.rollNumber.trim().lowercase()}|${s.primaryName().trim().lowercase()}"
            }

            // Upsert subjects
            var subCount = 0
            subjectsToUpsert.forEach { sub ->
                val targetId = sub.id.ifBlank { generateShortId("sub") }
                val cleanSub = sub.copy(id = targetId)
                schoolRef.collection("subjects").document(targetId)
                    .set(cleanSub.toCreateMapForSchool(cleanId), SetOptions.merge())
                    .await()
                subCount++
            }

            // Upsert custom fields
            var cfCount = 0
            customFieldsToUpsert.forEach { cf ->
                val targetId = cf.id.ifBlank { generateShortId("cf") }
                val cleanCf = cf.copy(id = targetId)
                schoolRef.collection("customFields").document(targetId)
                    .set(cleanCf.toCreateMapForSchool(cleanId), SetOptions.merge())
                    .await()
                cfCount++
            }

            // Upsert students in batches
            val stuCol = schoolRef.collection("students")
            val markCol = schoolRef.collection("studentMarks")
            var stuCount = 0
            val effectiveScopes = restoreScopes.ifEmpty { setOf(RestoreModuleScope.FULL) }
            val shouldWriteExamMarksScope =
                RestoreModuleScope.FULL in effectiveScopes || RestoreModuleScope.EXAM_MARKS in effectiveScopes
            students.chunked(300).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { incoming ->
                    val uidKey = incoming.uniqueStudentId.trim().uppercase()
                    val matchKey = "${incoming.academicYear}|${incoming.classLevel.lowercase()}|${incoming.rollNumber.trim().lowercase()}|${incoming.primaryName().trim().lowercase()}"
                    val existing = if (replaceMatchedExisting) {
                        uidKey.takeIf { it.isNotBlank() }?.let { existingByUniqueId[it] } ?: existingByMatchKey[matchKey]
                    } else null
                    if (existing == null && incoming.primaryName().isBlank()) return@forEach

                    val normalizedIncoming = incoming.copy(
                        lastUpdatedByName = actorName.ifBlank { "Backup Restore" }
                    )
                    val finalStudent = if (existing != null) {
                        ExcelBackupManager.mergeStudentForRestore(
                            existing = existing,
                            incoming = normalizedIncoming,
                            scopes = effectiveScopes
                        ).copy(lastUpdatedByName = actorName.ifBlank { "Backup Restore" })
                    } else {
                        normalizedIncoming.copy(
                            rollNumber = normalizedIncoming.rollNumber.ifBlank { "01" }
                        )
                    }
                    val targetDocRef = if (existing != null && existing.id.isNotBlank()) {
                        batch.update(stuCol.document(existing.id), finalStudent.toMutableFieldMap())
                        stuCol.document(existing.id)
                    } else {
                        val ref = if (finalStudent.id.isNotBlank()) stuCol.document(finalStudent.id) else stuCol.document()
                        batch.set(ref, finalStudent.toCreateMapForSchool(cleanId, actorName), SetOptions.merge())
                        ref
                    }
                    if (finalStudent.examResults.isNotEmpty() && (existing == null || shouldWriteExamMarksScope)) {
                        val markRec = StudentMarkRecord(
                            id = targetDocRef.id,
                            schoolId = cleanId,
                            studentDocId = targetDocRef.id,
                            uniqueStudentId = finalStudent.uniqueStudentId,
                            academicYear = finalStudent.academicYear,
                            marks = finalStudent.examResults,
                            updatedByName = actorName.ifBlank { "Backup Restore" }
                        )
                        batch.set(
                            markCol.document(targetDocRef.id),
                            markRec.toCreateOrUpdateMap(cleanId),
                            SetOptions.merge()
                        )
                    }
                    stuCount++
                }
                batch.commit().await()
            }

            // Upsert attendance logs if present in full backup
            attendanceLogsToUpsert.chunked(300).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { log ->
                    if (log.dateKey.isBlank() || log.classLevel.isBlank()) return@forEach
                    val docId = log.id.ifBlank {
                        AttendanceLog.buildDocId(log.academicYear.toInt(), log.classLevel, log.dateKey)
                    }
                    batch.set(
                        schoolRef.collection("attendanceLogs").document(docId),
                        log.toCreateMap(cleanId),
                        SetOptions.merge()
                    )
                }
                batch.commit().awaitWriteOfflineSafe()
            }

            // Upsert routines if present in full backup
            routinesToUpsert.forEach { routine ->
                if (routine.classLevel.isNotBlank()) {
                    val docId = routine.id.ifBlank {
                        com.example.data.model.SmartRoutineDefaults.docIdForClass(routine.classLevel)
                    }
                    schoolRef.collection("routines").document(docId)
                        .set(routine.toWriteMap(cleanId, actorName.ifBlank { "Backup Restore" }, includeCreatedAt = true), SetOptions.merge())
                        .awaitWriteOfflineSafe()
                }
            }

            // Upsert lesson plans if present in full backup
            lessonPlansToUpsert.forEach { plan ->
                if (plan.lessonTitle.isNotBlank() || plan.subjectName.isNotBlank()) {
                    val docId = plan.id.ifBlank { generateShortId("lp") }
                    schoolRef.collection("lessonPlans").document(docId)
                        .set(plan.toWriteMap(cleanId, includeCreatedAt = true), SetOptions.merge())
                        .awaitWriteOfflineSafe()
                }
            }

            // Upsert DPE holidays if present in full backup
            if (holidaysToUpsert.isNotEmpty()) {
                saveHolidayEntries(cleanId, holidaysToUpsert, actorName.ifBlank { "Backup Restore" })
            }

            // Upsert teacher leaves/proxy records if present in full backup
            teacherLeavesToUpsert.forEach { lv ->
                if (lv.dateIso.isNotBlank() && lv.absentTeacherName.isNotBlank()) {
                    val docId = lv.id.ifBlank {
                        TeacherLeaveProxyRecord.buildDocId(lv.dateIso, lv.absentTeacherName, lv.absentTeacherPhone)
                    }
                    schoolRef.collection("teacherLeaves").document(docId)
                        .set(lv.toWriteMap(cleanId, actorName.ifBlank { "Backup Restore" }, includeCreatedAt = true), SetOptions.merge())
                        .awaitWriteOfflineSafe()
                }
            }

            // Upsert Parent Notices if present in full backup
            parentNoticesToUpsert.forEach { notice ->
                if (notice.title.isNotBlank() || notice.messageBody.isNotBlank()) {
                    val docId = notice.id.ifBlank { generateShortId("notice") }
                    schoolRef.collection("parentNotices").document(docId)
                        .set(notice.toCreateMapForSchool(cleanId, notice.sentByName.ifBlank { actorName }), SetOptions.merge())
                        .awaitWriteOfflineSafe()
                }
            }

            // Upsert School Life gallery records if present in full backup
            schoolLifePhotosToUpsert.forEach { photo ->
                if (photo.driveFileId.isNotBlank() || photo.imageUrl.isNotBlank()) {
                    val docId = photo.id.ifBlank { generateShortId("slp") }
                    schoolRef.collection("schoolLifePhotos").document(docId)
                        .set(photo.toWriteMap(cleanId, includeCreatedAt = true), SetOptions.merge())
                        .awaitWriteOfflineSafe()
                }
            }

            // Upsert custom government portal websites if present in Office Setup backup
            if (customPortalsToUpsert.isNotEmpty()) {
                val wsSnap = runCatching { schoolRef.get().await() }.getOrNull()
                val existingPortals = wsSnap?.let { FirestoreSafeParser.parseSchoolWorkspace(it)?.customGovtPortals }.orEmpty()
                val mergedPortals = (existingPortals + customPortalsToUpsert)
                    .distinctBy { it.url.trim().lowercase().ifBlank { it.id } }
                    .take(40)
                updateWorkspaceCustomPortals(cleanId, mergedPortals)
            }

            schoolRef.update(
                mapOf(
                    "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                    "updatedByRole" to WriteVersionGuard.UPDATED_BY_ROLE_ADMIN,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()

            Result.success(Triple(stuCount, subCount, cfCount))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ─────────────────────────── SUBJECTS & FLEXIBLE FIELDS ───────────────────────────

    fun observeSubjects(schoolId: String): Flow<List<SubjectDefinition>> = flow {
        val id = requireSchoolId(schoolId)
        val path = "schools/$id/subjects"
        emitAll(
            schoolDoc(id).collection("subjects")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        FirestoreSafeParser.parseSubjectDefinition(doc)
                    }.sortedBy { it.name.lowercase() }
                }
                .catch { error -> throw handleFlowError(error, OperationType.LIST, path) }
        )
    }

    suspend fun saveSubjectDirect(schoolId: String, subject: SubjectDefinition): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/subjects"
        return try {
            require(subject.name.isNotBlank()) { "Subject name is required." }
            val col = schoolDoc(cleanId).collection("subjects")
            if (subject.id.isBlank()) {
                val docRef = col.document(generateShortId("sub"))
                docRef.set(subject.toCreateMapForSchool(cleanId)).awaitWriteOfflineSafe()
            } else {
                val docRef = col.document(subject.id)
                val snap = getDocOfflineSafe(docRef)
                if (snap != null && snap.exists()) {
                    docRef.update(subject.toUpdateMap()).awaitWriteOfflineSafe()
                } else {
                    docRef.set(subject.toCreateMapForSchool(cleanId), SetOptions.merge()).awaitWriteOfflineSafe()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSubjectDirect(schoolId: String, subjectId: String): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/subjects/$subjectId"
        return try {
            require(subjectId.isNotBlank()) { "Subject ID is required." }
            schoolDoc(cleanId).collection("subjects").document(subjectId).delete().awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeCustomFields(schoolId: String): Flow<List<CustomFieldDef>> = flow {
        val id = requireSchoolId(schoolId)
        val path = "schools/$id/customFields"
        emitAll(
            schoolDoc(id).collection("customFields")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        FirestoreSafeParser.parseCustomFieldDef(doc)
                    }.sortedWith(compareBy<CustomFieldDef> { it.category.lowercase() }.thenBy { it.label.lowercase() })
                }
                .catch { error -> throw handleFlowError(error, OperationType.LIST, path) }
        )
    }

    suspend fun saveCustomFieldDirect(schoolId: String, field: CustomFieldDef): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/customFields"
        return try {
            require(field.label.isNotBlank()) { "Field label is required." }
            val col = schoolDoc(cleanId).collection("customFields")
            if (field.id.isBlank()) {
                val docRef = col.document(generateShortId("cf"))
                docRef.set(field.toCreateMapForSchool(cleanId)).awaitWriteOfflineSafe()
            } else {
                val docRef = col.document(field.id)
                val snap = getDocOfflineSafe(docRef)
                if (snap != null && snap.exists()) {
                    docRef.update(field.toUpdateMap()).awaitWriteOfflineSafe()
                } else {
                    docRef.set(field.toCreateMapForSchool(cleanId), SetOptions.merge()).awaitWriteOfflineSafe()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomFieldDirect(schoolId: String, fieldId: String): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/customFields/$fieldId"
        return try {
            require(fieldId.isNotBlank()) { "Field ID is required." }
            schoolDoc(cleanId).collection("customFields").document(fieldId).delete().awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ─────────────────────────── CLASS ATTENDANCE SHEETS ───────────────────────────

    fun observeAttendanceLogs(schoolId: String, academicYear: Int): Flow<List<AttendanceLog>> = flow {
        val id = requireSchoolId(schoolId)
        val path = "schools/$id/attendanceLogs"
        emitAll(
            schoolDoc(id).collection("attendanceLogs")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        FirestoreSafeParser.parseAttendanceLog(doc)
                    }.filter { it.academicYear == academicYear.toLong() }
                        .sortedByDescending { it.dateKey }
                }
                .catch { error -> throw handleFlowError(error, OperationType.LIST, path) }
        )
    }

    suspend fun saveAttendanceLogDirect(
        schoolId: String,
        log: AttendanceLog,
        classStudents: List<StudentRecord>
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val docId = log.id.ifBlank {
            AttendanceLog.buildDocId(log.academicYear.toInt(), log.classLevel, log.dateKey)
        }
        val path = "schools/$cleanId/attendanceLogs/$docId"
        return try {
            val docRef = schoolDoc(cleanId).collection("attendanceLogs").document(docId)
            val snap = getDocOfflineSafe(docRef)
            if (snap != null && snap.exists()) {
                docRef.update(log.toUpdateMap()).awaitWriteOfflineSafe()
            } else {
                docRef.set(log.toCreateMap(cleanId)).awaitWriteOfflineSafe()
            }

            // Recompute cumulative daysPresent / totalSchoolDays across this class & year (works offline via cache)
            val logsSnap = getQueryOfflineSafe(
                schoolDoc(cleanId).collection("attendanceLogs")
            )
            val classLogs = logsSnap?.documents.orEmpty().mapNotNull {
                FirestoreSafeParser.parseAttendanceLog(it)
            }.filter { it.academicYear == log.academicYear && it.classLevel == log.classLevel }.let { list ->
                if (list.any { it.dateKey == log.dateKey }) list else list + log
            }

            if (classStudents.isNotEmpty()) {
                val stuCol = schoolDoc(cleanId).collection("students")
                classStudents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { stu ->
                        if (stu.id.isBlank()) return@forEach
                        val stuLogs = classLogs.mapNotNull { it.statuses[stu.id] }
                        if (stuLogs.isNotEmpty()) {
                            val totalDays = stuLogs.size.toLong().coerceIn(0L, 366L)
                            val presentDays = stuLogs.count { it == AttendanceCodes.PRESENT }.toLong().coerceIn(0L, totalDays)
                            batch.update(
                                stuCol.document(stu.id),
                                mapOf(
                                    "totalSchoolDays" to totalDays,
                                    "daysPresent" to presentDays,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                    batch.commit().awaitWriteOfflineSafe()
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ─────────────────────────── PENDING ADMIN CONFIRMATIONS ───────────────────────────

    fun observePendingChanges(schoolId: String): Flow<List<PendingChangeRequest>> = flow {
        val id = requireSchoolId(schoolId)
        val path = "schools/$id/pendingChanges"
        emitAll(
            schoolDoc(id).collection("pendingChanges")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        FirestoreSafeParser.parsePendingChange(doc)
                    }.filter { it.schoolId.isBlank() || normalizeSchoolId(it.schoolId) == id }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> throw handleFlowError(error, OperationType.LIST, path) }
        )
    }

    suspend fun submitPendingChange(schoolId: String, request: PendingChangeRequest): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/pendingChanges"
        return try {
            schoolDoc(cleanId).collection("pendingChanges")
                .add(request.toCreateMap(cleanId))
                .awaitWriteOfflineSafe()
            val notif = SmartNotificationItem(
                schoolId = cleanId,
                recipientRole = NotificationRecipientRoles.ADMIN,
                category = NotificationCategories.TEACHER_EDIT,
                titleBn = "শিক্ষকের নতুন পরিবর্তনের আবেদন",
                titleEn = "New Teacher Edit Request",
                bodyBn = "${request.submittedByName.ifBlank { "Teacher" }}: ${request.summary}",
                bodyEn = "${request.submittedByName.ifBlank { "Teacher" }}: ${request.summary}",
                relatedStudentId = request.targetId
            )
            runCatching { createNotification(cleanId, notif) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun approvePendingChange(
        schoolId: String,
        change: PendingChangeRequest,
        reviewerName: String,
        allStudents: List<StudentRecord>
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/pendingChanges/${change.id}"
        return try {
            val applyResult: Result<*> = when (change.entityType) {
                ChangeEntityTypes.STUDENT_CREATE -> {
                    val stu = PendingPayloadCodec.decodeStudent(change.payloadJson)
                    createStudentDirect(cleanId, stu, change.submittedByName.ifBlank { reviewerName })
                }
                ChangeEntityTypes.STUDENT_UPDATE -> {
                    val stu = PendingPayloadCodec.decodeStudent(change.payloadJson)
                    val targetStu = if (stu.id.isBlank() && change.targetId.isNotBlank()) stu.copy(id = change.targetId) else stu
                    if (targetStu.id.isBlank()) {
                        createStudentDirect(cleanId, targetStu, change.submittedByName.ifBlank { reviewerName })
                    } else {
                        updateStudentDirect(cleanId, targetStu, change.submittedByName.ifBlank { reviewerName })
                    }
                }
                ChangeEntityTypes.STUDENT_DELETE -> {
                    val idFromJson = runCatching { JSONObject(change.payloadJson).optString("id", "") }.getOrDefault("")
                    val targetId = change.targetId.ifBlank { idFromJson }
                    deleteStudentDirect(cleanId, targetId)
                }
                ChangeEntityTypes.STUDENT_BATCH_UPDATE -> {
                    val map = PendingPayloadCodec.decodeBatchStudentUpdates(change.payloadJson)
                    batchUpdateStudentsDirect(cleanId, map, change.submittedByName.ifBlank { reviewerName })
                }
                ChangeEntityTypes.SUBJECT_SAVE -> {
                    val sub = PendingPayloadCodec.decodeSubject(change.payloadJson)
                    saveSubjectDirect(cleanId, sub)
                }
                ChangeEntityTypes.SUBJECT_DELETE -> {
                    val idFromJson = runCatching { JSONObject(change.payloadJson).optString("id", "") }.getOrDefault("")
                    deleteSubjectDirect(cleanId, change.targetId.ifBlank { idFromJson })
                }
                ChangeEntityTypes.CUSTOM_FIELD_SAVE -> {
                    val cf = PendingPayloadCodec.decodeCustomField(change.payloadJson)
                    saveCustomFieldDirect(cleanId, cf)
                }
                ChangeEntityTypes.CUSTOM_FIELD_DELETE -> {
                    val idFromJson = runCatching { JSONObject(change.payloadJson).optString("id", "") }.getOrDefault("")
                    deleteCustomFieldDirect(cleanId, change.targetId.ifBlank { idFromJson })
                }
                ChangeEntityTypes.ATTENDANCE_SAVE -> {
                    val log = PendingPayloadCodec.decodeAttendanceLog(change.payloadJson)
                    val classStudents = allStudents.filter { it.classLevel == log.classLevel }
                    saveAttendanceLogDirect(cleanId, log, classStudents)
                }
                ChangeEntityTypes.EXAM_CONFIG_SAVE -> {
                    val configs = PendingPayloadCodec.decodeExamConfigs(change.payloadJson)
                    saveExamConfigsDirect(cleanId, configs)
                }
                else -> Result.success(Unit)
            }

            if (applyResult.isFailure) {
                return Result.failure(applyResult.exceptionOrNull() ?: IllegalStateException("Could not apply pending change."))
            }

            schoolDoc(cleanId).collection("pendingChanges").document(change.id).update(
                mapOf(
                    "status" to ChangeStatuses.APPROVED,
                    "reviewedByName" to reviewerName.trim().ifBlank { "Admin" }.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectPendingChange(
        schoolId: String,
        changeId: String,
        reviewerName: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/pendingChanges/$changeId"
        return try {
            schoolDoc(cleanId).collection("pendingChanges").document(changeId).update(
                mapOf(
                    "status" to ChangeStatuses.REJECTED,
                    "reviewedByName" to reviewerName.trim().ifBlank { "Admin" }.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ─────────────────────────── PARENT NOTICES & TEACHERS CHAT ───────────────────────────

    fun observeParentNotices(schoolId: String): Flow<List<ParentNotice>> = flow {
        val id = requireSchoolId(schoolId)
        val path = "schools/$id/parentNotices"
        emitAll(
            schoolDoc(id).collection("parentNotices")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        FirestoreSafeParser.parseParentNotice(doc)
                    }.filter { it.schoolId.isBlank() || normalizeSchoolId(it.schoolId) == id }
                        .sortedByDescending { it.effectiveCreatedAtMs() }
                }
                .catch { error -> throw handleFlowError(error, OperationType.LIST, path) }
        )
    }

    suspend fun saveParentNotice(
        schoolId: String,
        notice: ParentNotice,
        senderName: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/parentNotices"
        return try {
            val nowMs = System.currentTimeMillis()
            val normalizedNotice = if (notice.id.isBlank()) {
                val cAt = notice.createdAtMs.takeIf { it > 0L } ?: nowMs
                val exp = notice.expiresAt.takeIf { it > 0L } ?: (cAt + ParentNotice.SEVEN_DAYS_MS)
                notice.copy(createdAtMs = cAt, expiresAt = exp)
            } else {
                val exp = notice.expiresAt.takeIf { it > 0L } ?: ((notice.createdAtMs.takeIf { it > 0L } ?: nowMs) + ParentNotice.SEVEN_DAYS_MS)
                notice.copy(expiresAt = exp)
            }
            val col = schoolDoc(cleanId).collection("parentNotices")
            val isCreate = normalizedNotice.id.isBlank()
            val noticeId: String
            if (isCreate) {
                val ref = col.document()
                noticeId = ref.id
                ref.set(normalizedNotice.toCreateMapForSchool(cleanId, senderName)).awaitWriteOfflineSafe()
            } else {
                noticeId = normalizedNotice.id
                col.document(normalizedNotice.id).update(normalizedNotice.toUpdateMap()).awaitWriteOfflineSafe()
            }
            if (isCreate) {
                val noticeTitle = normalizedNotice.title.ifBlank { normalizedNotice.targetLabel }.ifBlank { "বিদ্যালয়ের নতুন নোটিশ" }
                val notifRole = when (normalizedNotice.audienceType.uppercase()) {
                    com.example.data.model.NoticeAudienceTypes.TEACHERS_ONLY -> NotificationRecipientRoles.TEACHER
                    else -> NotificationRecipientRoles.GUARDIAN
                }
                val notif = SmartNotificationItem(
                    schoolId = cleanId,
                    recipientRole = notifRole,
                    recipientPhone = ParentNotice.normalizePhoneDigits(normalizedNotice.targetGuardianPhone),
                    category = NotificationCategories.NOTICE,
                    titleBn = "নতুন নোটিশ: $noticeTitle",
                    titleEn = "New School Notice: $noticeTitle",
                    bodyBn = normalizedNotice.messageBody.ifBlank { noticeTitle },
                    bodyEn = normalizedNotice.messageBody.ifBlank { noticeTitle },
                    relatedStudentId = normalizedNotice.targetStudentId,
                    relatedNoticeId = noticeId,
                    createdAtMs = nowMs
                )
                runCatching { createNotification(cleanId, notif) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteParentNotice(schoolId: String, noticeId: String): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/parentNotices/$noticeId"
        return try {
            schoolDoc(cleanId).collection("parentNotices").document(noticeId).delete().awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeSchoolMessages(schoolId: String): Flow<List<SchoolChatMessage>> = flow {
        val id = requireSchoolId(schoolId)
        val path = "schools/$id/messages"
        emitAll(
            schoolDoc(id).collection("messages")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        FirestoreSafeParser.parseSchoolChatMessage(doc)
                    }.sortedBy { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> throw handleFlowError(error, OperationType.LIST, path) }
        )
    }

    suspend fun sendSchoolMessage(
        schoolId: String,
        workspace: SchoolWorkspace?,
        senderDeviceId: String,
        senderName: String,
        tag: String,
        text: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/messages"
        return try {
            val cleanText = text.trim()
            require(cleanText.isNotEmpty()) { "Message cannot be empty." }
            val msg = SchoolChatMessage(
                roomId = cleanId,
                schoolId = cleanId,
                senderUid = senderDeviceId,
                senderName = senderName,
                tag = tag.ifBlank { "General" },
                text = cleanText
            )
            val docRef = schoolDoc(cleanId).collection("messages").document()
            docRef.set(msg.toCreateMapForSchool(cleanId)).awaitWriteOfflineSafe()

            val recent = (workspace?.recentMessages.orEmpty() + RecentChatEntry(
                id = docRef.id,
                senderUid = senderDeviceId,
                senderName = senderName,
                tag = tag.ifBlank { "General" },
                text = cleanText,
                sentAtEpochMs = System.currentTimeMillis()
            )).takeLast(30)

            schoolDoc(cleanId).update(
                mapOf(
                    "recentMessages" to recent.map { it.toMap() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun editSchoolMessage(
        schoolId: String,
        messageId: String,
        newText: String,
        newTag: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/messages/$messageId"
        return try {
            val msg = SchoolChatMessage(text = newText, tag = newTag)
            schoolDoc(cleanId).collection("messages").document(messageId)
                .update(msg.toEditMap(newText, newTag))
                .awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSchoolMessage(
        schoolId: String,
        workspace: SchoolWorkspace?,
        messageId: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/messages/$messageId"
        return try {
            schoolDoc(cleanId).collection("messages").document(messageId).delete().awaitWriteOfflineSafe()
            if (workspace != null) {
                val filteredRecent = workspace.recentMessages.filterNot { it.id == messageId }
                if (filteredRecent.size != workspace.recentMessages.size) {
                    schoolDoc(cleanId).update(
                        mapOf(
                            "recentMessages" to filteredRecent.map { it.toMap() },
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitWriteOfflineSafe()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ─────────────────────────── LEGACY V1.0 IMPORT SUPPORT ───────────────────────────

    suspend fun migrateLegacyUserIfPresent(schoolId: String, actorName: String): Result<Int> {
        val cleanId = requireSchoolId(schoolId)
        val uid = Firebase.auth.currentUser?.uid ?: return Result.success(0)
        val path = "users/$uid/students"
        return try {
            val legacyUserRef = db.collection("users").document(uid)
            val legacyStudentsSnap = legacyUserRef.collection("students").get().await()
            if (legacyStudentsSnap.isEmpty) return Result.success(0)

            val legacySubjects = legacyUserRef.collection("subjects").get().await()
                .documents.mapNotNull { FirestoreSafeParser.parseSubjectDefinition(it) }
            val legacyCustom = legacyUserRef.collection("customFields").get().await()
                .documents.mapNotNull { FirestoreSafeParser.parseCustomFieldDef(it) }

            val schoolRef = schoolDoc(cleanId)
            legacySubjects.forEach { sub ->
                val targetId = sub.id.ifBlank { generateShortId("sub") }
                schoolRef.collection("subjects").document(targetId)
                    .set(sub.toCreateMapForSchool(cleanId)).await()
            }
            legacyCustom.forEach { cf ->
                val targetId = cf.id.ifBlank { generateShortId("cf") }
                schoolRef.collection("customFields").document(targetId)
                    .set(cf.toCreateMapForSchool(cleanId)).await()
            }

            val existingSnap = schoolRef.collection("students").get().await()
            val existingKeys = existingSnap.documents.mapNotNull { doc ->
                val s = FirestoreSafeParser.parseStudent(doc) ?: return@mapNotNull null
                "${s.academicYear}|${s.classLevel.lowercase()}|${s.rollNumber.trim().lowercase()}|${s.primaryName().trim().lowercase()}"
            }.toMutableSet()

            var imported = 0
            val stuCol = schoolRef.collection("students")
            val legacyStudents = legacyStudentsSnap.documents.mapNotNull {
                FirestoreSafeParser.parseStudent(it)
            }
            legacyStudents.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { s ->
                    if (s.primaryName().isBlank()) return@forEach
                    val k = "${s.academicYear}|${s.classLevel.lowercase()}|${s.rollNumber.trim().lowercase()}|${s.primaryName().trim().lowercase()}"
                    if (!existingKeys.contains(k)) {
                        existingKeys.add(k)
                        batch.set(stuCol.document(), s.toCreateMapForSchool(cleanId, actorName))
                        imported++
                    }
                }
                batch.commit().await()
            }
            Result.success(imported)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun runLiveSyncDiagnostics(
        schoolId: String,
        academicYear: Int,
        candidateOtherRoomIds: List<String> = emptyList()
    ): SyncDiagnosticsReport {
        val cleanId = normalizeSchoolId(schoolId)
        if (cleanId.length < 2) {
            return SyncDiagnosticsReport(
                activeRoomId = cleanId,
                serverError = "Invalid active School ID."
            )
        }
        val ref = schoolDoc(cleanId)
        val cacheSnap = runCatching { ref.collection("students").get(Source.CACHE).await() }.getOrNull()
        val cacheStudents = cacheSnap?.documents?.mapNotNull { FirestoreSafeParser.parseStudent(it) }.orEmpty()
        val cacheYearCount = cacheStudents.count { it.academicYear == academicYear.toLong() }
        val hasPending = cacheSnap?.metadata?.hasPendingWrites() == true

        return try {
            val wsSnap = withTimeoutOrNull(4500L) { ref.get(Source.SERVER).await() }
                ?: return SyncDiagnosticsReport(
                    activeRoomId = cleanId,
                    cacheStudentCountYear = cacheYearCount,
                    hasLocalPendingWrites = hasPending,
                    serverError = "Timed out reaching Firestore server."
                )
            val stuSnap = ref.collection("students").get(Source.SERVER).await()
            val serverStudents = stuSnap.documents.mapNotNull { FirestoreSafeParser.parseStudent(it) }
            val serverYearCount = serverStudents.count { it.academicYear == academicYear.toLong() }
            val pendingSnap = runCatching { ref.collection("pendingChanges").get(Source.SERVER).await() }.getOrNull()
            val pendingCount = pendingSnap?.documents?.count { doc ->
                doc.getString("status").orEmpty().equals(ChangeStatuses.PENDING, ignoreCase = true)
            } ?: 0

            val otherRooms = candidateOtherRoomIds
                .map { normalizeSchoolId(it) }
                .filter { it.length >= 2 && it != cleanId }
                .distinct()
                .mapNotNull { otherId ->
                    runCatching {
                        val otherRef = schoolDoc(otherId)
                        val otherStuSnap = otherRef.collection("students").get(Source.SERVER).await()
                        val countAll = otherStuSnap.size()
                        if (countAll > 0) {
                            val otherWs = runCatching { otherRef.get(Source.SERVER).await() }.getOrNull()
                            OtherRoomPopulation(
                                roomId = otherId,
                                studentCountAllYears = countAll,
                                schoolName = otherWs?.getString("schoolName").orEmpty()
                            )
                        } else null
                    }.getOrNull()
                }

            SyncDiagnosticsReport(
                activeRoomId = cleanId,
                cacheStudentCountYear = cacheYearCount,
                serverStudentCountYear = serverYearCount,
                serverStudentCountAllYears = serverStudents.size,
                serverWorkspaceExists = wsSnap.exists(),
                serverPendingChangesCount = pendingCount,
                hasLocalPendingWrites = hasPending || stuSnap.metadata.hasPendingWrites(),
                otherPopulatedRooms = otherRooms,
                serverError = null
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SyncDiagnosticsReport(
                activeRoomId = cleanId,
                cacheStudentCountYear = cacheYearCount,
                hasLocalPendingWrites = hasPending,
                serverError = e.message ?: "Live server sync check failed."
            )
        }
    }

    /**
     * Non-destructively copies all workspace settings and subcollections (students, subjects, customFields,
     * attendanceLogs, pendingChanges, parentNotices, messages) from [sourceSchoolId] into [targetSchoolId]
     * without deleting source data, updating EMIS code & school name cleanly.
     */
    suspend fun migrateSchoolWorkspaceId(
        sourceSchoolId: String,
        targetSchoolId: String,
        newEmisCode: String,
        newSchoolName: String,
        fallbackDeviceId: String = "",
        fallbackAdminName: String = ""
    ): Result<Int> {
        val srcId = requireSchoolId(sourceSchoolId)
        val dstId = requireSchoolId(targetSchoolId)
        val path = "schools/$dstId"
        return try {
            val srcRef = schoolDoc(srcId)
            val dstRef = schoolDoc(dstId)
            val srcSnap = srcRef.get().await()
            val srcWs = if (srcSnap.exists()) {
                FirestoreSafeParser.parseSchoolWorkspace(srcSnap)
            } else null

            val cleanName = newSchoolName.trim().ifBlank { srcWs?.schoolName ?: SchoolDefaults.SCHOOL_NAME_EN }.take(150)
            val cleanEmis = newEmisCode.trim().take(30)

            if (srcId == dstId) {
                dstRef.update(
                    mapOf(
                        "schoolName" to cleanName,
                        "emisCode" to cleanEmis,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitWriteOfflineSafe()
                return Result.success(0)
            }

            require(srcSnap.exists()) { "Source school '$srcId' not found on server." }

            val dstSnap = dstRef.get().await()
            val wsData = (srcWs ?: SchoolWorkspace(
                schoolId = dstId,
                adminDeviceId = fallbackDeviceId,
                adminName = fallbackAdminName
            )).copy(
                id = dstId,
                schoolId = dstId,
                schoolName = cleanName,
                emisCode = cleanEmis,
                adminDeviceId = srcWs?.adminDeviceId?.ifBlank { fallbackDeviceId } ?: fallbackDeviceId,
                adminName = srcWs?.adminName?.ifBlank { fallbackAdminName } ?: fallbackAdminName
            ).toCreateMap()
            if (!dstSnap.exists()) {
                dstRef.set(wsData).await()
            } else {
                dstRef.update(
                    mapOf(
                        "schoolName" to cleanName,
                        "emisCode" to cleanEmis,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            var copiedDocs = 0
            val subCollections = listOf(
                "students",
                "subjects",
                "customFields",
                "attendanceLogs",
                "pendingChanges",
                "parentNotices",
                "messages"
            )
            subCollections.forEach { subName ->
                val docs = srcRef.collection(subName).get().await().documents
                docs.chunked(300).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { doc ->
                        val raw = doc.data?.toMutableMap() ?: return@forEach
                        raw["schoolId"] = dstId
                        if (subName == "students") {
                            raw["photoBase64"] = ""
                            raw["section"] = ""
                        }
                        batch.set(dstRef.collection(subName).document(doc.id), raw)
                        copiedDocs++
                    }
                    batch.commit().await()
                }
            }
            Result.success(copiedDocs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkspaceDriveSettings(
        schoolId: String,
        drivePhotoFolderId: String,
        driveOwnerEmail: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId"
        return try {
            val fields = mutableMapOf<String, Any>(
                "driveOwnerEmail" to driveOwnerEmail.trim().ifBlank { SchoolDefaults.DRIVE_PHOTO_OWNER_EMAIL }.take(150),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (drivePhotoFolderId.isNotBlank()) {
                fields["drivePhotoFolderId"] = drivePhotoFolderId.trim().take(128)
            }
            schoolDoc(cleanId).update(fields).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStipendThresholdPct(
        schoolId: String,
        pct: Long
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId"
        return try {
            val safePct = pct.coerceIn(50L, 100L)
            schoolDoc(cleanId).update(
                mapOf(
                    "stipendAttendanceThresholdPct" to safePct,
                    "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                    "updatedByRole" to WriteVersionGuard.UPDATED_BY_ROLE_ADMIN,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkspaceCustomDropdownOptions(
        schoolId: String,
        customDropdownOptions: Map<String, List<String>>
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId"
        return try {
            val cleanMap = customDropdownOptions
                .filterKeys { it.isNotBlank() }
                .mapValues { (_, list) ->
                    list.map { it.trim().take(80) }.filter { it.isNotBlank() }.distinct().take(60)
                }
            schoolDoc(cleanId).update(
                mapOf(
                    "customDropdownOptions" to cleanMap,
                    "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                    "updatedByRole" to WriteVersionGuard.UPDATED_BY_ROLE_ADMIN,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkspaceCustomPortals(
        schoolId: String,
        portals: List<CustomGovtPortal>
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId"
        return try {
            val cleanList = portals.take(40).map { it.toMap() }
            schoolDoc(cleanId).update(
                mapOf(
                    "customGovtPortals" to cleanList,
                    "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                    "updatedByRole" to WriteVersionGuard.UPDATED_BY_ROLE_ADMIN,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateModuleInputControls(
        schoolId: String,
        settings: com.example.data.model.ModuleControlSettings
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId"
        return try {
            val payload = settings.toUpdateMap().toMutableMap()
            payload["appVersion"] = WriteVersionGuard.APP_WRITE_VERSION
            payload["updatedByRole"] = WriteVersionGuard.UPDATED_BY_ROLE_ADMIN
            payload["updatedAt"] = FieldValue.serverTimestamp()
            schoolDoc(cleanId).update(payload).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStudentDrivePhotoRefs(
        schoolId: String,
        studentId: String,
        fileId: String,
        folderId: String,
        accountEmail: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/students/$studentId"
        return try {
            require(studentId.isNotBlank()) { "Student ID is required." }
            schoolDoc(cleanId).collection("students").document(studentId).update(
                mapOf(
                    "photoBase64" to "",
                    "drivePhotoFileId" to fileId.trim().take(128),
                    "drivePhotoFolderId" to folderId.trim().take(128),
                    "drivePhotoAccountEmail" to accountEmail.trim().take(150),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ─────────────────────────── GOVERNANCE: APPROVALS, UNIQUE IDS, ARCHIVE, AUDIT & SNAPSHOTS ───────────────────────────

    suspend fun setTeacherApprovalStatus(
        schoolId: String,
        workspace: SchoolWorkspace,
        targetMember: SchoolTeacherMember,
        newStatus: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId"
        return try {
            val cleanStatus = TeacherApprovalStatuses.normalize(newStatus)
            val targetNormPhone = TeacherProfile.normalizePhone(targetMember.phoneNumber)
            val nextTeachers = workspace.teachers.map { member ->
                val samePhone = targetNormPhone.isNotBlank() &&
                    member.phoneNumber.isNotBlank() &&
                    TeacherProfile.normalizePhone(member.phoneNumber) == targetNormPhone
                val sameDeviceAndName = targetNormPhone.isBlank() &&
                    member.deviceId == targetMember.deviceId &&
                    member.name.equals(targetMember.name, ignoreCase = true)
                if (samePhone || sameDeviceAndName) {
                    member.copy(approvalStatus = cleanStatus).toMap()
                } else {
                    member.toMap()
                }
            }
            schoolDoc(cleanId).update(
                mapOf(
                    "teachers" to nextTeachers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTeacherMemberProfile(
        schoolId: String,
        workspace: SchoolWorkspace,
        targetDeviceId: String,
        targetPhone: String,
        targetName: String = "",
        targetJoinedAtMs: Long = 0L,
        nameEn: String,
        nameBn: String,
        phoneNumber: String,
        designation: String,
        classTeacherOf: String,
        ipemisId: String = "",
        photoDriveUrl: String,
        photoBase64: String? = null
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId"
        return try {
            val oldNormPhone = TeacherProfile.normalizePhone(targetPhone)
            val newNormPhone = TeacherProfile.normalizePhone(phoneNumber).ifBlank { oldNormPhone }
            var found = false
            var updatedAdminName: String? = null
            val nextTeachers = workspace.teachers.map { member ->
                val matchesPhone = oldNormPhone.isNotBlank() &&
                    member.phoneNumber.isNotBlank() &&
                    TeacherProfile.normalizePhone(member.phoneNumber) == oldNormPhone
                val matchesDevice = targetDeviceId.isNotBlank() &&
                    member.deviceId == targetDeviceId &&
                    (oldNormPhone.isBlank() || member.phoneNumber.isBlank() || matchesPhone)
                val matchesFallback = oldNormPhone.isBlank() &&
                    targetDeviceId.isBlank() &&
                    targetName.isNotBlank() &&
                    member.name.equals(targetName.trim(), ignoreCase = true) &&
                    (targetJoinedAtMs <= 0L || member.joinedAtMs == targetJoinedAtMs)
                val matches = matchesPhone || matchesDevice || matchesFallback
                if (matches && !found) {
                    found = true
                    val updatedName = nameBn.trim().ifBlank { nameEn.trim() }.ifBlank { member.name }
                    val resolvedPhotoBase64 = photoBase64 ?: member.photoBase64
                    val updatedMember = member.copy(
                        name = updatedName.take(100),
                        phoneNumber = newNormPhone,
                        nameEn = nameEn.trim().take(100),
                        nameBn = nameBn.trim().take(100),
                        designation = designation.trim().take(80),
                        classTeacherOf = classTeacherOf.trim().take(40),
                        ipemisId = ipemisId.trim().take(60),
                        photoDriveUrl = photoDriveUrl.trim().take(300),
                        photoBase64 = resolvedPhotoBase64.trim().take(45000)
                    )
                    val memberIsAdmin = updatedMember.role.equals(TeacherRoles.ADMIN, ignoreCase = true) ||
                        (updatedMember.deviceId.isNotBlank() && updatedMember.deviceId == workspace.adminDeviceId)
                    if (memberIsAdmin) {
                        updatedAdminName = updatedName.take(100)
                    }
                    updatedMember.toMap()
                } else {
                    member.toMap()
                }
            }
            require(found) { "Target teacher record not found in school workspace." }
            val updateMap = mutableMapOf<String, Any>(
                "teachers" to nextTeachers,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!updatedAdminName.isNullOrBlank()) {
                updateMap["adminName"] = updatedAdminName!!
            }
            schoolDoc(cleanId).update(updateMap).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun autoAssignUniqueStudentIds(
        schoolId: String,
        academicYear: Int,
        students: List<StudentRecord>,
        actorName: String
    ): Result<Int> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/students"
        return try {
            val sorted = students.filter { it.id.isNotBlank() && it.uniqueStudentId.isBlank() }
                .sortedWith(
                    compareBy<StudentRecord> { ClassLevels.sortOrder(it.classLevel) }
                        .thenBy { it.rollSortKey() }
                        .thenBy { it.primaryName().lowercase() }
                )
            if (sorted.isEmpty()) return Result.success(0)

            var runningList = students.toMutableList()
            val stuCol = schoolDoc(cleanId).collection("students")
            val markCol = schoolDoc(cleanId).collection("studentMarks")
            var updatedCount = 0

            sorted.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { stu ->
                    val nextId = StudentUniqueIdGenerator.nextAvailableId(runningList, academicYear)
                    runningList.add(stu.copy(uniqueStudentId = nextId))
                    batch.update(
                        stuCol.document(stu.id),
                        mapOf(
                            "uniqueStudentId" to nextId,
                            "lastUpdatedByName" to actorName.trim().ifBlank { "Admin" }.take(100),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.set(
                        markCol.document(stu.id),
                        mapOf(
                            "schoolId" to cleanId,
                            "studentDocId" to stu.id,
                            "uniqueStudentId" to nextId,
                            "academicYear" to stu.academicYear,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                    updatedCount++
                }
                batch.commit().awaitWriteOfflineSafe()
            }
            Result.success(updatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAuditLogs(schoolId: String): Flow<List<AuditLogEntry>> = flow {
        val id = requireSchoolId(schoolId)
        emitAll(
            schoolDoc(id).collection("auditLogs")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        FirestoreSafeParser.parseAuditLogEntry(doc)
                    }.sortedByDescending { it.createdAtMs.takeIf { ts -> ts > 0L } ?: (it.createdAt?.seconds?.times(1000L) ?: 0L) }
                        .take(80)
                }
                .flowOn(Dispatchers.Default)
                .catch { emit(emptyList()) }
        )
    }

    suspend fun recordAuditLog(schoolId: String, entry: AuditLogEntry): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/auditLogs"
        return try {
            schoolDoc(cleanId).collection("auditLogs")
                .add(entry.toCreateMap(cleanId))
                .awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAuditLogUndone(schoolId: String, logId: String): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/auditLogs/$logId"
        return try {
            schoolDoc(cleanId).collection("auditLogs").document(logId)
                .update("undone", true)
                .awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeSystemSnapshots(schoolId: String): Flow<List<SystemSnapshotEntry>> = flow {
        val id = requireSchoolId(schoolId)
        emitAll(
            schoolDoc(id).collection("systemSnapshots")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        FirestoreSafeParser.parseSystemSnapshotEntry(doc)
                    }.sortedByDescending { it.createdAtMs.takeIf { ts -> ts > 0L } ?: (it.createdAt?.seconds?.times(1000L) ?: 0L) }
                        .take(20)
                }
                .flowOn(Dispatchers.Default)
                .catch { emit(emptyList()) }
        )
    }

    suspend fun createSystemSnapshot(schoolId: String, entry: SystemSnapshotEntry): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/systemSnapshots"
        return try {
            schoolDoc(cleanId).collection("systemSnapshots")
                .add(entry.toCreateMap(cleanId))
                .awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markSnapshotRolledBack(schoolId: String, snapshotId: String): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/systemSnapshots/$snapshotId"
        return try {
            schoolDoc(cleanId).collection("systemSnapshots").document(snapshotId)
                .update("rolledBack", true)
                .awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ─────────────────────────── GUARDIAN PORTAL (STRICT READ-ONLY ISOLATION) ───────────────────────────

    data class GuardianLoginResult(
        val schoolId: String,
        val schoolName: String,
        val normalizedPhone: String,
        val verifiedStudentIds: List<String>,
        val sessionVersion: Long = 1L
    )

    data class GuardianPortalSnapshot(
        val workspace: SchoolWorkspace? = null,
        val children: List<StudentRecord> = emptyList(),
        val childHistoryById: Map<String, List<StudentRecord>> = emptyMap(),
        val subjects: List<SubjectDefinition> = emptyList(),
        val examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams(),
        val benchmarksByClass: Map<String, AnonymizedClassBenchmark> = emptyMap(),
        val childAttendanceLogs: List<AttendanceLog> = emptyList(),
        val parentNotices: List<ParentNotice> = emptyList(),
        val notifications: List<SmartNotificationItem> = emptyList(),
        val holidays: List<DpeHolidayEntry> = emptyList(),
        val schoolLifePhotos: List<SchoolLifePhotoRecord> = emptyList(),
        val dailyDiaries: List<DailyDiaryRecord> = emptyList()
    )

    private fun guardianDoc(schoolId: String, docId: String) =
        schoolDoc(schoolId).collection("guardianAccounts").document(docId)

    suspend fun lookupGuardianAccountOnce(rawSchoolId: String, rawPhone: String): GuardianAccountMember? {
        val cleanId = normalizeSchoolId(rawSchoolId)
        val docId = GuardianAccountMember.docIdForPhone(rawPhone)
        if (cleanId.length < 2 || GuardianPrivacyFilter.normalizePhoneDigits(rawPhone).length < 10) return null
        return runCatching {
            val snap = guardianDoc(cleanId, docId).get().await()
            FirestoreSafeParser.parseGuardianAccount(snap)
        }.getOrNull()
    }

    fun observeSingleGuardianAccount(schoolId: String, rawPhone: String): Flow<GuardianAccountMember?> = flow {
        val cleanId = normalizeSchoolId(schoolId)
        val digits = GuardianPrivacyFilter.normalizePhoneDigits(rawPhone)
        if (cleanId.length < 2 || digits.length < 10) {
            emit(null)
            return@flow
        }
        val docId = GuardianAccountMember.docIdForPhone(rawPhone)
        emitAll(
            guardianDoc(cleanId, docId)
                .snapshots()
                .map { snap -> FirestoreSafeParser.parseGuardianAccount(snap) }
                .catch { emit(null) }
        )
    }

    fun observeGuardianAccounts(schoolId: String): Flow<List<GuardianAccountMember>> = flow {
        val id = requireSchoolId(schoolId)
        emitAll(
            schoolDoc(id).collection("guardianAccounts")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        FirestoreSafeParser.parseGuardianAccount(doc)
                    }.filter { it.schoolId.isBlank() || normalizeSchoolId(it.schoolId) == id }
                        .sortedWith(
                        compareBy<GuardianAccountMember> {
                            when (it.normalizedApprovalStatus()) {
                                TeacherApprovalStatuses.PENDING -> 0
                                TeacherApprovalStatuses.APPROVED -> 1
                                else -> 2
                            }
                        }.thenByDescending { it.requestedAtMs }
                    )
                }
                .flowOn(Dispatchers.Default)
                .catch { emit(emptyList()) }
        )
    }

    /**
     * Registers a new password-protected Guardian account (or submits a password reset request)
     * in PENDING state after verifying school code + registered phone + student Roll/DOB.
     * Access to Guardian Portal remains blocked until School Admin approves the account.
     */
    suspend fun registerOrResetGuardianAccount(
        rawSchoolId: String,
        rawPhone: String,
        rollNumber: String,
        dateOfBirthOrBrn: String,
        passwordHash: String,
        isReset: Boolean = false
    ): Result<GuardianAccountMember> {
        val cleanId = normalizeSchoolId(rawSchoolId)
        val normDigits = GuardianPrivacyFilter.normalizePhoneDigits(rawPhone)
        val cleanRoll = GuardianPrivacyFilter.normalizeRoll(rollNumber)
        val cleanDobOrBrn = dateOfBirthOrBrn.trim()
        val cleanHash = passwordHash.trim()

        return try {
            require(cleanId.length >= 2) { "Enter a valid School ID." }
            require(normDigits.length >= 10) { "Enter a valid registered guardian mobile number." }
            require(cleanHash.length >= 32) { "Password must be at least 4 characters." }
            require(cleanRoll.isNotBlank() || cleanDobOrBrn.isNotBlank()) {
                "Enter Student Roll Number or Date of Birth to verify child ownership."
            }

            fetchSchoolWorkspaceOnce(cleanId).getOrNull()
                ?: return Result.failure(IllegalArgumentException("No school found with ID '$cleanId'."))

            val allActive = fetchAllStudentsOnce(cleanId)
            val phoneMatches = allActive.filter { stu ->
                GuardianPrivacyFilter.phonesMatch(stu.guardianPhone, rawPhone)
            }
            if (phoneMatches.isEmpty()) {
                return Result.failure(
                    IllegalArgumentException("No student found for this mobile number in School '$cleanId'.")
                )
            }

            val verifiedChildren = phoneMatches.filter { stu ->
                val rollOk = cleanRoll.isBlank() || GuardianPrivacyFilter.normalizeRoll(stu.rollNumber) == cleanRoll
                val dobOk = if (cleanDobOrBrn.isBlank()) {
                    true
                } else {
                    GuardianPrivacyFilter.dobOrBrnMatches(stu, cleanDobOrBrn)
                }
                rollOk && dobOk
            }

            if (verifiedChildren.isEmpty()) {
                val hint = if (cleanRoll.isNotBlank()) {
                    "Roll Number or Date of Birth did not match the student linked to this phone."
                } else {
                    "Date of Birth / Birth Registration did not match."
                }
                return Result.failure(IllegalArgumentException(hint))
            }

            val docId = GuardianAccountMember.docIdForPhone(rawPhone)
            val verifiedIds = phoneMatches.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } }.distinct()
            val preview = phoneMatches.take(3).joinToString(", ") { stu ->
                "${stu.primaryName()} (${stu.classLevel} • R-${stu.rollNumber.ifBlank { "—" }})"
            }
            val nowMs = System.currentTimeMillis()
            val account = GuardianAccountMember(
                id = docId,
                schoolId = cleanId,
                phoneNumber = TeacherProfile.normalizePhone(rawPhone),
                passwordHash = cleanHash,
                approvalStatus = TeacherApprovalStatuses.PENDING,
                verifiedStudentIds = verifiedIds,
                studentPreview = preview,
                requestedAtMs = nowMs,
                reviewedAtMs = 0L,
                reviewedByName = "",
                passwordResetPending = isReset
            )

            guardianDoc(cleanId, docId)
                .set(account.toCreateMap(cleanId))
                .awaitWriteOfflineSafe()

            Result.success(account)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "schools/$cleanId/guardianAccounts")
            Result.failure(e)
        }
    }

    /**
     * Authenticates a returning Guardian by School ID + Phone + Password and strictly requires
     * Admin approvalStatus == APPROVED before returning scoped student IDs.
     */
    suspend fun signInGuardianWithPassword(
        rawSchoolId: String,
        rawPhone: String,
        plainPassword: String
    ): Result<GuardianLoginResult> {
        val cleanId = normalizeSchoolId(rawSchoolId)
        val normDigits = GuardianPrivacyFilter.normalizePhoneDigits(rawPhone)

        return try {
            require(cleanId.length >= 2) { "Enter a valid School ID." }
            require(normDigits.length >= 10) { "Enter a valid registered guardian mobile number." }
            require(plainPassword.isNotBlank()) { "Enter your password to sign in." }

            val ws = fetchSchoolWorkspaceOnce(cleanId).getOrNull()
                ?: return Result.failure(IllegalArgumentException("No school found with ID '$cleanId'."))

            val account = lookupGuardianAccountOnce(cleanId, rawPhone)
                ?: return Result.failure(
                    IllegalStateException("No registered guardian account found for $normDigits. Please create an account first.")
                )

            if (!TeacherProfile.verifyPassword(plainPassword, account.passwordHash)) {
                return Result.failure(
                    IllegalArgumentException("Incorrect password for $normDigits. Tap 'Forgot Password?' to request a reset.")
                )
            }

            when (account.normalizedApprovalStatus()) {
                TeacherApprovalStatuses.PENDING -> {
                    val msg = if (account.passwordResetPending) {
                        "Your password reset request is waiting for School Admin approval."
                    } else {
                        "Your guardian account is waiting for School Admin approval. Please contact the school."
                    }
                    return Result.failure(IllegalStateException(msg))
                }
                TeacherApprovalStatuses.REJECTED -> {
                    return Result.failure(
                        IllegalStateException("Your guardian access request was declined by School Admin. Contact the school or submit a new request.")
                    )
                }
            }

            val allActive = fetchAllStudentsOnce(cleanId)
            val phoneMatches = allActive.filter { stu ->
                GuardianPrivacyFilter.phonesMatch(stu.guardianPhone, rawPhone)
            }
            val liveIds = phoneMatches.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } }.distinct()
            val effectiveIds = liveIds.ifEmpty { account.verifiedStudentIds }
            if (effectiveIds.isEmpty()) {
                return Result.failure(
                    IllegalStateException("No active student is currently linked to $normDigits in School '$cleanId'.")
                )
            }

            Result.success(
                GuardianLoginResult(
                    schoolId = cleanId,
                    schoolName = ws.schoolName.ifBlank { cleanId },
                    normalizedPhone = normDigits,
                    verifiedStudentIds = effectiveIds
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setGuardianApprovalStatus(
        schoolId: String,
        guardianDocId: String,
        status: String,
        adminName: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val cleanDocId = guardianDocId.trim()
        val path = "schools/$cleanId/guardianAccounts/$cleanDocId"
        return try {
            val normalizedStatus = TeacherApprovalStatuses.normalize(status)
            guardianDoc(cleanId, cleanDocId)
                .update(
                    mapOf(
                        "approvalStatus" to normalizedStatus,
                        "reviewedByName" to adminName.trim().ifBlank { "Admin" }.take(100),
                        "reviewedAtMs" to System.currentTimeMillis(),
                        "passwordResetPending" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteGuardianAccount(
        schoolId: String,
        guardianDocId: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val cleanDocId = guardianDocId.trim()
        val path = "schools/$cleanId/guardianAccounts/$cleanDocId"
        return try {
            guardianDoc(cleanId, cleanDocId).delete().awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ─────────────────────────── BANK-STYLE ADMIN-ISSUED PIN AUTHENTICATION ───────────────────────────

    data class TeacherPinLoginResult(
        val schoolId: String,
        val schoolName: String,
        val teacherName: String,
        val normalizedPhone: String,
        val isAdmin: Boolean,
        val sessionVersion: Long = 1L
    )

    private fun pinAccountDoc(schoolId: String, docId: String) =
        schoolDoc(schoolId).collection("pinAccounts").document(docId)

    fun observePinAccount(schoolId: String, role: String, rawPhone: String): Flow<PinAccountRecord?> = flow {
        val cleanId = normalizeSchoolId(schoolId)
        val digits = PinSecurityHelper.canonicalPhoneDigits(rawPhone)
        if (cleanId.length < 2 || digits.length < 10) {
            emit(null)
            return@flow
        }
        val docId = PinSecurityHelper.accountDocId(role, rawPhone)
        emitAll(
            pinAccountDoc(cleanId, docId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) FirestoreSafeParser.parsePinAccount(snap) else null
                }
                .catch { emit(null) }
        )
    }

    fun observePinAccounts(schoolId: String): Flow<List<PinAccountRecord>> = flow {
        val id = requireSchoolId(schoolId)
        emitAll(
            schoolDoc(id).collection("pinAccounts")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        FirestoreSafeParser.parsePinAccount(doc)
                    }.filter { it.schoolId.isBlank() || normalizeSchoolId(it.schoolId) == id }
                        .sortedWith(
                        compareBy<PinAccountRecord> {
                            when (it.normalizedStatus()) {
                                TeacherApprovalStatuses.PENDING -> 0
                                TeacherApprovalStatuses.APPROVED -> if (it.isPrimaryAdmin) 1 else 2
                                else -> 3
                            }
                        }.thenBy { it.normalizedRole() }
                            .thenByDescending { it.requestedAtMs }
                            .thenBy { it.fullName.lowercase() }
                    )
                }
                .flowOn(Dispatchers.Default)
                .catch { emit(emptyList()) }
        )
    }

    suspend fun lookupPinAccountOnce(
        rawSchoolId: String,
        role: String,
        rawPhone: String
    ): PinAccountRecord? {
        val cleanId = normalizeSchoolId(rawSchoolId)
        val digits = PinSecurityHelper.canonicalPhoneDigits(rawPhone)
        if (cleanId.length < 2 || digits.length < 10) return null
        val docId = PinSecurityHelper.accountDocId(role, rawPhone)
        val directSnap = getDocOfflineSafe(pinAccountDoc(cleanId, docId))
        val parsedDirect = directSnap?.let { FirestoreSafeParser.parsePinAccount(it) }
        if (parsedDirect != null) return parsedDirect
        val allSnap = getQueryOfflineSafe(schoolDoc(cleanId).collection("pinAccounts")) ?: return null
        val normRole = PinAccountRoles.normalize(role)
        return allSnap.documents
            .mapNotNull { FirestoreSafeParser.parsePinAccount(it) }
            .firstOrNull {
                it.normalizedRole() == normRole && PinSecurityHelper.phonesEquivalent(it.phoneNumber, rawPhone)
            }
    }

    suspend fun submitNewPinAccountRequest(
        rawSchoolId: String,
        role: String,
        fullName: String,
        rawPhone: String,
        childClass: String = "",
        childRoll: String = ""
    ): Result<PinAccountRecord> {
        val cleanId = normalizeSchoolId(rawSchoolId)
        val normRole = PinAccountRoles.normalize(role)
        val cleanName = fullName.trim().take(100)
        val digits = PinSecurityHelper.canonicalPhoneDigits(rawPhone)
        val normPhone = TeacherProfile.normalizePhone(rawPhone)
        val cleanClass = childClass.trim().take(40)
        val cleanRoll = childRoll.trim().take(20)

        return try {
            require(cleanId.length >= 2) { "একটি সঠিক স্কুল আইডি (School ID) দিন।" }
            require(cleanName.isNotBlank()) { "অনুগ্রহ করে পূর্ণ নাম লিখুন।" }
            require(digits.length >= 10) { "সঠিক ১১ ডিজিটের মোবাইল নম্বর দিন।" }
            if (normRole == PinAccountRoles.GUARDIAN) {
                require(cleanClass.isNotBlank()) { "শিক্ষার্থীর শ্রেণি নির্বাচন করুন।" }
                require(cleanRoll.isNotBlank()) { "শিক্ষার্থীর রোল নম্বর লিখুন।" }
            }

            val ws = fetchSchoolWorkspaceOnce(cleanId).getOrNull()
                ?: return Result.failure(
                    IllegalArgumentException("'$cleanId' আইডির কোনো স্কুল পাওয়া যায়নি। সঠিক School ID যাচাই করুন।")
                )

            val docId = PinSecurityHelper.accountDocId(normRole, normPhone)
            val existingPinAcc = lookupPinAccountOnce(cleanId, normRole, normPhone)
            if (existingPinAcc?.isPrimaryAdmin == true) {
                return Result.failure(
                    IllegalStateException("এই নম্বরটি স্কুল অ্যাডমিনের জন্য সংরক্ষিত। সরাসরি লগইন করুন।")
                )
            }
            if (existingPinAcc?.normalizedStatus() == TeacherApprovalStatuses.APPROVED) {
                return Result.failure(
                    IllegalStateException("এই মোবাইল নম্বরে ইতিমধ্যে অনুমোদিত অ্যাকাউন্ট আছে। পিন ভুলে গেলে 'পিন ভুলে গেছেন?' ব্যবহার করুন।")
                )
            }

            if (normRole == PinAccountRoles.TEACHER) {
                val existingTeacher = ws.teachers.firstOrNull {
                    it.phoneNumber.isNotBlank() && PinSecurityHelper.phonesEquivalent(it.phoneNumber, normPhone)
                }
                if (existingTeacher != null &&
                    existingTeacher.normalizedApprovalStatus() == TeacherApprovalStatuses.APPROVED &&
                    existingTeacher.passwordHash.isNotBlank()
                ) {
                    return Result.failure(
                        IllegalStateException("এই মোবাইল নম্বরে ইতিমধ্যে একজন অনুমোদিত শিক্ষক নিবন্ধিত আছেন। পিন ভুলে গেলে 'পিন ভুলে গেছেন?' ব্যবহার করুন।")
                    )
                }
            }

            var matchedStudentIds: List<String> = emptyList()
            var preview = ""
            if (normRole == PinAccountRoles.GUARDIAN) {
                val allStudents = fetchAllStudentsOnce(cleanId)
                val phoneMatches = allStudents.filter { stu ->
                    GuardianPrivacyFilter.phonesMatch(stu.guardianPhone, normPhone)
                }
                val classRollMatches = allStudents.filter { stu ->
                    stu.classLevel.equals(cleanClass, ignoreCase = true) &&
                        GuardianPrivacyFilter.normalizeRoll(stu.rollNumber) == GuardianPrivacyFilter.normalizeRoll(cleanRoll)
                }
                val resolvedMatches = phoneMatches.ifEmpty { classRollMatches }
                matchedStudentIds = resolvedMatches.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } }.distinct()
                preview = if (resolvedMatches.isNotEmpty()) {
                    resolvedMatches.take(3).joinToString(", ") { stu ->
                        "${stu.primaryName()} (${stu.classLevel} • রোল ${stu.rollNumber.ifBlank { "—" }})"
                    }
                } else {
                    "$cleanClass • রোল $cleanRoll"
                }
            }

            val nowMs = System.currentTimeMillis()
            val record = PinAccountRecord(
                id = docId,
                schoolId = cleanId,
                role = normRole,
                isPrimaryAdmin = false,
                fullName = cleanName,
                phoneNumber = normPhone,
                normalizedDigits = digits,
                childClass = cleanClass,
                childRoll = cleanRoll,
                childPreview = preview,
                verifiedStudentIds = matchedStudentIds,
                approvalStatus = TeacherApprovalStatuses.PENDING,
                requestType = PinRequestTypes.NEW_ACCOUNT,
                pinHash = "",
                vaultPinProtected = "",
                requestedAtMs = nowMs,
                reviewedAtMs = 0L,
                issuedAtMs = 0L,
                issuedByName = ""
            )

            pinAccountDoc(cleanId, docId)
                .set(record.toWriteMap(cleanId, includeCreatedAt = existingPinAcc == null))
                .awaitWriteOfflineSafe()

            // Keep legacy teacher roster synchronized cleanly for Pending Teacher requests
            if (normRole == PinAccountRoles.TEACHER) {
                val alreadyListed = ws.teachers.any {
                    it.phoneNumber.isNotBlank() && PinSecurityHelper.phonesEquivalent(it.phoneNumber, normPhone)
                }
                if (!alreadyListed) {
                    val newMember = SchoolTeacherMember(
                        deviceId = "",
                        name = cleanName,
                        phoneNumber = normPhone,
                        passwordHash = "",
                        role = TeacherRoles.USER,
                        joinedAtMs = nowMs,
                        approvalStatus = TeacherApprovalStatuses.PENDING
                    )
                    val updatedTeachers = (ws.teachers + newMember).take(60).map { it.toMap() }
                    runCatching {
                        schoolDoc(cleanId).update(
                            mapOf(
                                "teachersPanelVersion" to 2L,
                                "teachers" to updatedTeachers,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).awaitWriteOfflineSafe()
                    }
                }
            }

            val pinNotif = SmartNotificationItem(
                schoolId = cleanId,
                recipientRole = NotificationRecipientRoles.ADMIN,
                category = NotificationCategories.ACCOUNT_REQUEST,
                titleBn = if (normRole == PinAccountRoles.GUARDIAN) "নতুন অভিভাবক অ্যাকাউন্ট আবেদন" else "নতুন শিক্ষক অ্যাকাউন্ট আবেদন",
                titleEn = if (normRole == PinAccountRoles.GUARDIAN) "New Guardian Signup Request" else "New Teacher Signup Request",
                bodyBn = "$cleanName ($normPhone) পিন ও অনুমোদনের জন্য আবেদন করেছেন।",
                bodyEn = "$cleanName ($normPhone) requested account approval & PIN."
            )
            runCatching { createNotification(cleanId, pinNotif) }

            Result.success(record)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "schools/$cleanId/pinAccounts")
            Result.failure(e)
        }
    }

    suspend fun submitForgotPinRequest(
        rawSchoolId: String,
        roleHint: String?,
        rawPhone: String
    ): Result<PinAccountRecord> {
        val cleanId = normalizeSchoolId(rawSchoolId)
        val digits = PinSecurityHelper.canonicalPhoneDigits(rawPhone)
        val normPhone = TeacherProfile.normalizePhone(rawPhone)

        return try {
            require(cleanId.length >= 2) { "সঠিক স্কুল আইডি (School ID) দিন।" }
            require(digits.length >= 10) { "আপনার নিবন্ধিত মোবাইল নম্বর দিন।" }

            val ws = fetchSchoolWorkspaceOnce(cleanId).getOrNull()
                ?: return Result.failure(
                    IllegalArgumentException("'$cleanId' আইডির কোনো স্কুল পাওয়া যায়নি।")
                )

            val preferredRole = roleHint?.let { PinAccountRoles.normalize(it) }
            val rolesOrder = when (preferredRole) {
                PinAccountRoles.GUARDIAN -> listOf(PinAccountRoles.GUARDIAN, PinAccountRoles.TEACHER)
                PinAccountRoles.TEACHER -> listOf(PinAccountRoles.TEACHER, PinAccountRoles.GUARDIAN)
                else -> listOf(PinAccountRoles.TEACHER, PinAccountRoles.GUARDIAN)
            }

            var resolvedRole: String? = null
            var existingPinAcc: PinAccountRecord? = null
            for (candidateRole in rolesOrder) {
                val found = lookupPinAccountOnce(cleanId, candidateRole, normPhone)
                if (found != null) {
                    resolvedRole = candidateRole
                    existingPinAcc = found
                    break
                }
            }

            val legacyTeacher = ws.teachers.firstOrNull {
                it.phoneNumber.isNotBlank() && PinSecurityHelper.phonesEquivalent(it.phoneNumber, normPhone)
            }
            val legacyGuardian = if (resolvedRole == null || resolvedRole == PinAccountRoles.GUARDIAN) {
                lookupGuardianAccountOnce(cleanId, normPhone)
            } else null

            if (existingPinAcc == null) {
                when {
                    preferredRole == PinAccountRoles.GUARDIAN && legacyGuardian != null -> {
                        resolvedRole = PinAccountRoles.GUARDIAN
                    }
                    preferredRole == PinAccountRoles.TEACHER && legacyTeacher != null -> {
                        resolvedRole = PinAccountRoles.TEACHER
                    }
                    legacyTeacher != null -> resolvedRole = PinAccountRoles.TEACHER
                    legacyGuardian != null -> resolvedRole = PinAccountRoles.GUARDIAN
                }
            }

            if (resolvedRole == null) {
                return Result.failure(
                    IllegalStateException("এই মোবাইল নম্বরে কোনো নিবন্ধিত অ্যাকাউন্ট পাওয়া যায়নি। নতুন অ্যাকাউন্টের জন্য আবেদন করুন।")
                )
            }

            val targetIsPrimaryAdmin = existingPinAcc?.isPrimaryAdmin == true ||
                (resolvedRole == PinAccountRoles.TEACHER && (
                    legacyTeacher?.role.equals(TeacherRoles.ADMIN, ignoreCase = true) ||
                        ws.isTeacherAdmin(normPhone, "")
                    ))

            if (targetIsPrimaryAdmin) {
                return Result.failure(
                    IllegalStateException("প্রধান অ্যাডমিনের পিন নিরাপত্তার স্বার্থে লগইন স্ক্রিন থেকে রিসেট করা যায় না। স্কুল সেটিংস থেকে পিন পরিবর্তন করুন।")
                )
            }

            val docId = existingPinAcc?.id?.ifBlank { PinSecurityHelper.accountDocId(resolvedRole, normPhone) }
                ?: PinSecurityHelper.accountDocId(resolvedRole, normPhone)

            val resolvedName = existingPinAcc?.fullName?.ifBlank {
                legacyTeacher?.effectiveDisplayName()?.ifBlank { "Teacher" } ?: "Guardian"
            } ?: when (resolvedRole) {
                PinAccountRoles.TEACHER -> legacyTeacher?.effectiveDisplayName()?.ifBlank { "Teacher" } ?: "Teacher"
                else -> "অভিভাবক ($digits)"
            }

            val nowMs = System.currentTimeMillis()
            val updatedRecord = (existingPinAcc ?: PinAccountRecord(
                id = docId,
                schoolId = cleanId,
                role = resolvedRole,
                isPrimaryAdmin = false,
                fullName = resolvedName,
                phoneNumber = normPhone,
                normalizedDigits = digits,
                childPreview = legacyGuardian?.studentPreview.orEmpty(),
                verifiedStudentIds = legacyGuardian?.verifiedStudentIds.orEmpty(),
                pinHash = legacyTeacher?.passwordHash?.ifBlank { legacyGuardian?.passwordHash.orEmpty() }
                    ?: legacyGuardian?.passwordHash.orEmpty()
            )).copy(
                id = docId,
                schoolId = cleanId,
                role = resolvedRole,
                isPrimaryAdmin = false,
                fullName = resolvedName,
                phoneNumber = normPhone,
                normalizedDigits = digits,
                approvalStatus = TeacherApprovalStatuses.PENDING,
                requestType = PinRequestTypes.PIN_RESET,
                requestedAtMs = nowMs,
                reviewedAtMs = 0L
            )

            pinAccountDoc(cleanId, docId)
                .set(updatedRecord.toWriteMap(cleanId, includeCreatedAt = existingPinAcc == null))
                .awaitWriteOfflineSafe()

            if (resolvedRole == PinAccountRoles.GUARDIAN && legacyGuardian != null) {
                runCatching {
                    guardianDoc(cleanId, legacyGuardian.id.ifBlank { GuardianAccountMember.docIdForPhone(normPhone) })
                        .update(
                            mapOf(
                                "approvalStatus" to TeacherApprovalStatuses.PENDING,
                                "passwordResetPending" to true,
                                "requestedAtMs" to nowMs,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        .awaitWriteOfflineSafe()
                }
            }

            val resetNotif = SmartNotificationItem(
                schoolId = cleanId,
                recipientRole = NotificationRecipientRoles.ADMIN,
                category = NotificationCategories.ACCOUNT_REQUEST,
                titleBn = "নতুন পিন রিসেট অনুরোধ (PIN Reset)",
                titleEn = "New PIN Reset Request",
                bodyBn = "$resolvedName ($normPhone) নতুন পিন রিসেটের আবেদন করেছেন।",
                bodyEn = "$resolvedName ($normPhone) requested a new Admin-issued PIN."
            )
            runCatching { createNotification(cleanId, resetNotif) }

            Result.success(updatedRecord)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "schools/$cleanId/pinAccounts")
            Result.failure(e)
        }
    }

    suspend fun signInTeacherWithPin(
        rawSchoolId: String,
        rawPhone: String,
        rawPin: String,
        deviceId: String,
        legacyDevicePasswordHash: String = ""
    ): Result<TeacherPinLoginResult> {
        val cleanId = normalizeSchoolId(rawSchoolId)
        val digits = PinSecurityHelper.canonicalPhoneDigits(rawPhone)
        val normPhone = TeacherProfile.normalizePhone(rawPhone)
        val cleanPin = rawPin.trim()

        return try {
            require(cleanId.length >= 2) { "সঠিক স্কুল আইডি (School ID) দিন।" }
            require(digits.length >= 10) { "সঠিক মোবাইল নম্বর দিন।" }
            require(cleanPin.isNotEmpty()) { "আপনার পাসওয়ার্ড বা গোপন পিন (PIN) লিখুন।" }

            val ws = fetchSchoolWorkspaceOnce(cleanId).getOrNull()
                ?: return Result.failure(
                    IllegalArgumentException("'$cleanId' আইডির কোনো স্কুল পাওয়া যায়নি।")
                )
            if (SchoolStatusValues.isLoginBlocked(ws.normalizedSchoolStatus())) {
                return Result.failure(
                    IllegalStateException(
                        "এই স্কুল ওয়ার্কস্পেসটি বর্তমানে ${SchoolStatusValues.displayLabel(ws.normalizedSchoolStatus(), isBangla = true)} অবস্থায় রয়েছে। মাস্টার অ্যাডমিনের সাথে যোগাযোগ করুন।"
                    )
                )
            }

            val pinAccount = lookupPinAccountOnce(cleanId, PinAccountRoles.TEACHER, normPhone)
            val teacherMember = ws.teachers.firstOrNull {
                it.phoneNumber.isNotBlank() && PinSecurityHelper.phonesEquivalent(it.phoneNumber, normPhone)
            }

            if (pinAccount == null && teacherMember == null) {
                return Result.failure(
                    IllegalStateException("এই মোবাইল নম্বরে কোনো নিবন্ধিত শিক্ষক নেই। নতুন অ্যাকাউন্টের জন্য আবেদন করুন।")
                )
            }

            if (pinAccount != null) {
                when (pinAccount.normalizedStatus()) {
                    TeacherApprovalStatuses.PENDING -> {
                        val msg = if (pinAccount.normalizedRequestType() == PinRequestTypes.PIN_RESET) {
                            "আপনার পিন রিসেট অনুরোধ অ্যাডমিনের অনুমোদনের অপেক্ষায় আছে। নতুন পিন পেতে স্কুল অ্যাডমিনের সাথে যোগাযোগ করুন।"
                        } else {
                            "আপনার শিক্ষক অ্যাকাউন্টটি অ্যাডমিনের অনুমোদনের অপেক্ষায় আছে। অনুমোদনের পর স্কুল অ্যাডমিনের কাছ থেকে আপনার লগইন পিন সংগ্রহ করুন।"
                        }
                        return Result.failure(IllegalStateException(msg))
                    }
                    TeacherApprovalStatuses.REJECTED -> {
                        return Result.failure(
                            IllegalStateException("আপনার শিক্ষক অ্যাকাউন্টের আবেদন অ্যাডমিন কর্তৃক বাতিল করা হয়েছে।")
                        )
                    }
                }
            } else if (teacherMember != null) {
                when (teacherMember.normalizedApprovalStatus()) {
                    TeacherApprovalStatuses.PENDING -> {
                        return Result.failure(
                            IllegalStateException("আপনার শিক্ষক অ্যাকাউন্টটি অ্যাডমিনের অনুমোদনের অপেক্ষায় আছে।")
                        )
                    }
                    TeacherApprovalStatuses.REJECTED -> {
                        return Result.failure(
                            IllegalStateException("আপনার শিক্ষক অ্যাকাউন্টের আবেদন অ্যাডমিন কর্তৃক বাতিল করা হয়েছে।")
                        )
                    }
                }
            }

            val nowMs = System.currentTimeMillis()
            if (pinAccount != null && PinSecurityHelper.isLockoutActive(pinAccount.pinLockedUntilMs, nowMs)) {
                val waitText = PinSecurityHelper.formatLockoutRemaining(pinAccount.pinLockedUntilMs, isBangla = true, nowMs = nowMs)
                return Result.failure(
                    IllegalStateException("সুরক্ষার জন্য এই অ্যাকাউন্টটি সাময়িকভাবে লক করা হয়েছে। $waitText পর আবার চেষ্টা করুন।")
                )
            }

            val isMemberAdmin = pinAccount?.isPrimaryAdmin == true ||
                teacherMember?.role.equals(TeacherRoles.ADMIN, ignoreCase = true) ||
                ws.isTeacherAdmin(deviceId = deviceId, phoneNumber = normPhone)

            val serverHash = pinAccount?.pinHash?.ifBlank { teacherMember?.passwordHash.orEmpty() }
                ?: teacherMember?.passwordHash.orEmpty()
            val storedHash = serverHash.ifBlank {
                if (teacherMember != null && pinAccount == null) legacyDevicePasswordHash.trim() else ""
            }

            if (storedHash.isBlank()) {
                return Result.failure(
                    IllegalStateException("আপনার অ্যাকাউন্টে এখনও পাসওয়ার্ড বা পিন নির্ধারণ করা হয়নি। অনুগ্রহ করে স্কুল অ্যাডমিনের কাছ থেকে পিন সংগ্রহ করুন।")
                )
            }

            // Use TeacherProfile.verifyPassword so both 4-6 digit PINs and pre-upgrade legacy passwords work seamlessly
            if (!TeacherProfile.verifyPassword(cleanPin, storedHash)) {
                val baseAttempts = if (pinAccount != null && pinAccount.pinLockedUntilMs in 1..nowMs) 0L else (pinAccount?.failedPinAttempts ?: 0L)
                val nextAttempts = baseAttempts + 1L
                val lockUntil = if (nextAttempts >= PinSecurityHelper.LOCKOUT_THRESHOLD) {
                    nowMs + PinSecurityHelper.LOCKOUT_DURATION_MS
                } else {
                    0L
                }
                if (pinAccount != null) {
                    val docId = pinAccount.effectiveDocId()
                    runCatching {
                        pinAccountDoc(cleanId, docId).update(
                            mapOf(
                                "failedPinAttempts" to nextAttempts,
                                "pinLockedUntilMs" to lockUntil,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).awaitWriteOfflineSafe()
                    }
                    if (lockUntil > nowMs) {
                        runCatching {
                            createNotification(
                                cleanId,
                                SmartNotificationItem(
                                    schoolId = cleanId,
                                    recipientRole = NotificationRecipientRoles.ADMIN,
                                    category = NotificationCategories.SECURITY_ALERT,
                                    titleBn = "সতর্কতা: ভুল পিনে শিক্ষক অ্যাকাউন্ট লক",
                                    titleEn = "Security Alert: Teacher Account Locked",
                                    bodyBn = "${pinAccount.fullName.ifBlank { normPhone }} ($normPhone) ৫ বার ভুল পিন দিয়েছেন—অ্যাকাউন্ট ১৫ মিনিটের জন্য লক করা হয়েছে।",
                                    bodyEn = "${pinAccount.fullName.ifBlank { normPhone }} ($normPhone) entered 5 wrong PINs and was locked for 15 minutes.",
                                    createdAtMs = nowMs,
                                    appUpdatedAtMs = nowMs
                                )
                            )
                        }
                    }
                }
                val errMsg = if (nextAttempts >= PinSecurityHelper.LOCKOUT_THRESHOLD) {
                    "৫ বার ভুল পাসওয়ার্ড/পিন দেওয়া হয়েছে! সুরক্ষার জন্য অ্যাকাউন্টটি ১৫ মিনিটের জন্য লক করা হলো।"
                } else {
                    val rem = PinSecurityHelper.LOCKOUT_THRESHOLD - nextAttempts.toInt()
                    "ভুল পাসওয়ার্ড বা পিন। আর $rem বার ভুল করলে ১৫ মিনিটের জন্য অ্যাকাউন্ট লক হয়ে যাবে।"
                }
                return Result.failure(IllegalArgumentException(errMsg))
            }

            if (pinAccount != null && (pinAccount.failedPinAttempts > 0L || pinAccount.pinLockedUntilMs > 0L)) {
                runCatching {
                    pinAccountDoc(cleanId, pinAccount.effectiveDocId()).update(
                        mapOf(
                            "failedPinAttempts" to 0L,
                            "pinLockedUntilMs" to 0L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitWriteOfflineSafe()
                }
            }

            val resolvedName = teacherMember?.effectiveDisplayName()?.ifBlank { pinAccount?.fullName.orEmpty() }
                ?: pinAccount?.fullName.orEmpty().ifBlank { "শিক্ষক" }

            // Ensure primary Admin has a protected pinAccount entry (never storing reversible vault PIN)
            if (isMemberAdmin && pinAccount == null) {
                val adminDocId = PinSecurityHelper.accountDocId(PinAccountRoles.TEACHER, normPhone)
                val adminPinRec = PinAccountRecord(
                    id = adminDocId,
                    schoolId = cleanId,
                    role = PinAccountRoles.TEACHER,
                    isPrimaryAdmin = true,
                    fullName = resolvedName,
                    phoneNumber = normPhone,
                    normalizedDigits = digits,
                    approvalStatus = TeacherApprovalStatuses.APPROVED,
                    requestType = PinRequestTypes.ADMIN_ISSUED,
                    pinHash = storedHash,
                    vaultPinProtected = "",
                    requestedAtMs = nowMs,
                    reviewedAtMs = nowMs,
                    issuedAtMs = nowMs,
                    issuedByName = resolvedName,
                    sessionVersion = 1L
                )
                runCatching {
                    pinAccountDoc(cleanId, adminDocId)
                        .set(adminPinRec.toWriteMap(cleanId, includeCreatedAt = true))
                        .awaitWriteOfflineSafe()
                }
            }

            // Safely sync deviceId on the teacher member without changing ADMIN/USER role or losing profile data
            if (teacherMember != null && deviceId.isNotBlank() && teacherMember.deviceId != deviceId) {
                val updatedTeachers = ws.teachers.map { member ->
                    if (member.phoneNumber.isNotBlank() && PinSecurityHelper.phonesEquivalent(member.phoneNumber, normPhone)) {
                        member.copy(deviceId = deviceId).toMap()
                    } else {
                        member.toMap()
                    }
                }
                val updates = mutableMapOf<String, Any>(
                    "teachers" to updatedTeachers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isMemberAdmin) {
                    updates["adminDeviceId"] = deviceId.take(64)
                }
                runCatching {
                    schoolDoc(cleanId).update(updates).awaitWriteOfflineSafe()
                }
            }

            Result.success(
                TeacherPinLoginResult(
                    schoolId = cleanId,
                    schoolName = ws.schoolName.ifBlank { cleanId },
                    teacherName = resolvedName,
                    normalizedPhone = normPhone,
                    isAdmin = isMemberAdmin,
                    sessionVersion = pinAccount?.effectiveSessionVersion() ?: 1L
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInGuardianWithPin(
        rawSchoolId: String,
        rawPhone: String,
        rawPin: String
    ): Result<GuardianLoginResult> {
        val cleanId = normalizeSchoolId(rawSchoolId)
        val digits = PinSecurityHelper.canonicalPhoneDigits(rawPhone)
        val normPhone = TeacherProfile.normalizePhone(rawPhone)
        val cleanPin = rawPin.trim()

        return try {
            require(cleanId.length >= 2) { "সঠিক স্কুল আইডি (School ID) দিন।" }
            require(digits.length >= 10) { "সঠিক অভিভাবক মোবাইল নম্বর দিন।" }
            require(cleanPin.length >= 4) { "কমপক্ষে ৪ ডিজিটের পিন (PIN) লিখুন।" }

            val ws = fetchSchoolWorkspaceOnce(cleanId).getOrNull()
                ?: return Result.failure(
                    IllegalArgumentException("'$cleanId' আইডির কোনো স্কুল পাওয়া যায়নি।")
                )
            if (SchoolStatusValues.isLoginBlocked(ws.normalizedSchoolStatus())) {
                return Result.failure(
                    IllegalStateException(
                        "এই স্কুল ওয়ার্কস্পেসটি বর্তমানে ${SchoolStatusValues.displayLabel(ws.normalizedSchoolStatus(), isBangla = true)} অবস্থায় রয়েছে। অনুগ্রহ করে স্কুল অ্যাডমিনের সাথে যোগাযোগ করুন।"
                    )
                )
            }

            val pinAccount = lookupPinAccountOnce(cleanId, PinAccountRoles.GUARDIAN, normPhone)
            val legacyGuardian = lookupGuardianAccountOnce(cleanId, normPhone)

            if (pinAccount == null && legacyGuardian == null) {
                return Result.failure(
                    IllegalStateException("এই মোবাইল নম্বরে কোনো অভিভাবক অ্যাকাউন্ট পাওয়া যায়নি। নতুন অ্যাকাউন্টের জন্য আবেদন করুন।")
                )
            }

            val effectiveStatus = pinAccount?.normalizedStatus()
                ?: legacyGuardian?.normalizedApprovalStatus()
                ?: TeacherApprovalStatuses.PENDING

            when (effectiveStatus) {
                TeacherApprovalStatuses.PENDING -> {
                    val isReset = pinAccount?.normalizedRequestType() == PinRequestTypes.PIN_RESET ||
                        legacyGuardian?.passwordResetPending == true
                    val msg = if (isReset) {
                        "আপনার পিন রিসেট অনুরোধ অ্যাডমিনের অনুমোদনের অপেক্ষায় আছে। নতুন পিন পেতে স্কুল অ্যাডমিনের সাথে যোগাযোগ করুন।"
                    } else {
                        "আপনার অভিভাবক অ্যাকাউন্টটি অ্যাডমিনের অনুমোদনের অপেক্ষায় আছে। অনুমোদনের পর স্কুল অ্যাডমিনের কাছ থেকে আপনার পিন সংগ্রহ করুন।"
                    }
                    return Result.failure(IllegalStateException(msg))
                }
                TeacherApprovalStatuses.REJECTED -> {
                    return Result.failure(
                        IllegalStateException("আপনার অভিভাবক অ্যাকাউন্টের আবেদন অ্যাডমিন কর্তৃক বাতিল করা হয়েছে।")
                    )
                }
            }

            val nowMs = System.currentTimeMillis()
            if (pinAccount != null && PinSecurityHelper.isLockoutActive(pinAccount.pinLockedUntilMs, nowMs)) {
                val waitText = PinSecurityHelper.formatLockoutRemaining(pinAccount.pinLockedUntilMs, isBangla = true, nowMs = nowMs)
                return Result.failure(
                    IllegalStateException("সুরক্ষার জন্য এই অ্যাকাউন্টটি সাময়িকভাবে লক করা হয়েছে। $waitText পর আবার চেষ্টা করুন।")
                )
            }

            val storedHash = pinAccount?.pinHash?.ifBlank { legacyGuardian?.passwordHash.orEmpty() }
                ?: legacyGuardian?.passwordHash.orEmpty()

            if (storedHash.isBlank()) {
                return Result.failure(
                    IllegalStateException("আপনার অ্যাকাউন্টে এখনও পিন নির্ধারণ করা হয়নি। স্কুল অ্যাডমিনের সাথে যোগাযোগ করুন।")
                )
            }

            if (!TeacherProfile.verifyPassword(cleanPin, storedHash)) {
                val baseAttempts = if (pinAccount != null && pinAccount.pinLockedUntilMs in 1..nowMs) 0L else (pinAccount?.failedPinAttempts ?: 0L)
                val nextAttempts = baseAttempts + 1L
                val lockUntil = if (nextAttempts >= PinSecurityHelper.LOCKOUT_THRESHOLD) {
                    nowMs + PinSecurityHelper.LOCKOUT_DURATION_MS
                } else {
                    0L
                }
                if (pinAccount != null) {
                    val docId = pinAccount.effectiveDocId()
                    runCatching {
                        pinAccountDoc(cleanId, docId).update(
                            mapOf(
                                "failedPinAttempts" to nextAttempts,
                                "pinLockedUntilMs" to lockUntil,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).awaitWriteOfflineSafe()
                    }
                    if (lockUntil > nowMs) {
                        runCatching {
                            createNotification(
                                cleanId,
                                SmartNotificationItem(
                                    schoolId = cleanId,
                                    recipientRole = NotificationRecipientRoles.ADMIN,
                                    category = NotificationCategories.SECURITY_ALERT,
                                    titleBn = "সতর্কতা: ভুল পিনে অভিভাবক অ্যাকাউন্ট লক",
                                    titleEn = "Security Alert: Guardian Account Locked",
                                    bodyBn = "${pinAccount.fullName.ifBlank { normPhone }} ($normPhone) ৫ বার ভুল পিন দিয়েছেন—অ্যাকাউন্ট ১৫ মিনিটের জন্য লক করা হয়েছে।",
                                    bodyEn = "${pinAccount.fullName.ifBlank { normPhone }} ($normPhone) entered 5 wrong PINs and was locked for 15 minutes.",
                                    createdAtMs = nowMs,
                                    appUpdatedAtMs = nowMs
                                )
                            )
                        }
                    }
                }
                val errMsg = if (nextAttempts >= PinSecurityHelper.LOCKOUT_THRESHOLD) {
                    "৫ বার ভুল পিন (PIN) দেওয়া হয়েছে! সুরক্ষার জন্য অ্যাকাউন্টটি ১৫ মিনিটের জন্য লক করা হলো।"
                } else {
                    val rem = PinSecurityHelper.LOCKOUT_THRESHOLD - nextAttempts.toInt()
                    "ভুল পিন (PIN)। আর $rem বার ভুল করলে ১৫ মিনিটের জন্য অ্যাকাউন্ট লক হয়ে যাবে।"
                }
                return Result.failure(IllegalArgumentException(errMsg))
            }

            if (pinAccount != null && (pinAccount.failedPinAttempts > 0L || pinAccount.pinLockedUntilMs > 0L)) {
                runCatching {
                    pinAccountDoc(cleanId, pinAccount.effectiveDocId()).update(
                        mapOf(
                            "failedPinAttempts" to 0L,
                            "pinLockedUntilMs" to 0L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitWriteOfflineSafe()
                }
            }

            val allActive = fetchAllStudentsOnce(cleanId)
            val phoneMatches = allActive.filter { stu ->
                GuardianPrivacyFilter.phonesMatch(stu.guardianPhone, normPhone)
            }
            val liveIds = phoneMatches.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } }.distinct()
            val fallbackIds = pinAccount?.verifiedStudentIds?.ifEmpty { legacyGuardian?.verifiedStudentIds.orEmpty() }
                ?: legacyGuardian?.verifiedStudentIds.orEmpty()
            val effectiveIds = liveIds.ifEmpty { fallbackIds }

            if (effectiveIds.isEmpty()) {
                return Result.failure(
                    IllegalStateException("এই মোবাইল নম্বরের সাথে কোনো সক্রিয় শিক্ষার্থী যুক্ত পাওয়া যায়নি। স্কুল অ্যাডমিনের সাথে যোগাযোগ করুন।")
                )
            }

            Result.success(
                GuardianLoginResult(
                    schoolId = cleanId,
                    schoolName = ws.schoolName.ifBlank { cleanId },
                    normalizedPhone = digits,
                    verifiedStudentIds = effectiveIds,
                    sessionVersion = pinAccount?.effectiveSessionVersion() ?: 1L
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun approvePinAccountAndIssuePin(
        schoolId: String,
        workspace: SchoolWorkspace?,
        targetAccount: PinAccountRecord,
        newPin: String,
        adminName: String,
        allStudents: List<StudentRecord>
    ): Result<PinAccountRecord> {
        val cleanId = requireSchoolId(schoolId)
        val cleanPin = newPin.trim()
        val path = "schools/$cleanId/pinAccounts"

        return try {
            require(PinSecurityHelper.isValidPin(cleanPin)) {
                "PIN must be 4 to 6 numeric digits."
            }
            require(!targetAccount.isPrimaryAdmin) {
                "Primary Admin PIN is protected and cannot be modified or revealed in the User PIN Vault."
            }

            val normRole = targetAccount.normalizedRole()
            val normPhone = TeacherProfile.normalizePhone(targetAccount.phoneNumber.ifBlank { targetAccount.normalizedDigits })
            val digits = PinSecurityHelper.canonicalPhoneDigits(normPhone.ifBlank { targetAccount.normalizedDigits })
            val docId = targetAccount.id.ifBlank { PinSecurityHelper.accountDocId(normRole, normPhone) }
            val pinHash = PinSecurityHelper.hashPin(cleanPin)
            val vaultSealed = PinSecurityHelper.sealVaultPin(
                rawPin = cleanPin,
                schoolId = cleanId,
                docId = docId,
                isPrimaryAdmin = false
            )
            val nowMs = System.currentTimeMillis()
            val cleanAdmin = adminName.trim().ifBlank { "Admin" }.take(100)

            var verifiedIds = targetAccount.verifiedStudentIds
            var childPreview = targetAccount.childPreview

            if (normRole == PinAccountRoles.GUARDIAN) {
                val phoneMatches = allStudents.filter { stu ->
                    GuardianPrivacyFilter.phonesMatch(stu.guardianPhone, normPhone)
                }
                val classRollMatches = if (targetAccount.childClass.isNotBlank() && targetAccount.childRoll.isNotBlank()) {
                    allStudents.filter { stu ->
                        stu.classLevel.equals(targetAccount.childClass, ignoreCase = true) &&
                            GuardianPrivacyFilter.normalizeRoll(stu.rollNumber) == GuardianPrivacyFilter.normalizeRoll(targetAccount.childRoll)
                    }
                } else emptyList()
                val resolvedMatches = phoneMatches.ifEmpty { classRollMatches }
                if (resolvedMatches.isNotEmpty()) {
                    verifiedIds = resolvedMatches.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } }.distinct()
                    childPreview = resolvedMatches.take(3).joinToString(", ") { stu ->
                        "${stu.primaryName()} (${stu.classLevel} • রোল ${stu.rollNumber.ifBlank { "—" }})"
                    }
                } else if (childPreview.isBlank() && targetAccount.childClass.isNotBlank()) {
                    childPreview = "${targetAccount.childClass} • রোল ${targetAccount.childRoll}"
                }

                // Sync to legacy guardianAccounts cleanly
                val gDocId = GuardianAccountMember.docIdForPhone(normPhone)
                val gRef = guardianDoc(cleanId, gDocId)
                val existingG = getDocOfflineSafe(gRef)?.takeIf { it.exists() }
                if (existingG != null) {
                    gRef.update(
                        mapOf(
                            "phoneNumber" to normPhone.take(25),
                            "passwordHash" to pinHash,
                            "approvalStatus" to TeacherApprovalStatuses.APPROVED,
                            "verifiedStudentIds" to verifiedIds.take(30),
                            "studentPreview" to childPreview.take(240),
                            "reviewedByName" to cleanAdmin,
                            "reviewedAtMs" to nowMs,
                            "passwordResetPending" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitWriteOfflineSafe()
                } else {
                    val pendingSeed = GuardianAccountMember(
                        id = gDocId,
                        schoolId = cleanId,
                        phoneNumber = normPhone,
                        passwordHash = pinHash,
                        approvalStatus = TeacherApprovalStatuses.PENDING,
                        verifiedStudentIds = verifiedIds,
                        studentPreview = childPreview,
                        requestedAtMs = targetAccount.requestedAtMs.takeIf { it > 0L } ?: nowMs,
                        reviewedAtMs = nowMs,
                        reviewedByName = cleanAdmin,
                        passwordResetPending = false
                    )
                    // Satisfy guardianAccounts create rule (PENDING create -> APPROVED update) cleanly
                    gRef.set(pendingSeed.toCreateMap(cleanId)).awaitWriteOfflineSafe()
                    gRef.update(
                        mapOf(
                            "approvalStatus" to TeacherApprovalStatuses.APPROVED,
                            "reviewedByName" to cleanAdmin,
                            "reviewedAtMs" to nowMs,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitWriteOfflineSafe()
                }
            } else {
                // TEACHER role sync to schools/{schoolId}.teachers without altering Admin or wiping member metadata
                val freshWs = workspace ?: fetchSchoolWorkspaceOnce(cleanId).getOrNull()
                if (freshWs != null) {
                    val matchedTeacher = freshWs.teachers.firstOrNull {
                        it.phoneNumber.isNotBlank() && PinSecurityHelper.phonesEquivalent(it.phoneNumber, normPhone)
                    }
                    val nextTeachers = if (matchedTeacher != null) {
                        freshWs.teachers.map { member ->
                            if (member.phoneNumber.isNotBlank() && PinSecurityHelper.phonesEquivalent(member.phoneNumber, normPhone)) {
                                member.copy(
                                    name = member.name.ifBlank { targetAccount.fullName },
                                    passwordHash = pinHash,
                                    approvalStatus = TeacherApprovalStatuses.APPROVED
                                ).toMap()
                            } else {
                                member.toMap()
                            }
                        }
                    } else {
                        val added = SchoolTeacherMember(
                            deviceId = "",
                            name = targetAccount.fullName.ifBlank { "Teacher" },
                            phoneNumber = normPhone,
                            passwordHash = pinHash,
                            role = TeacherRoles.USER,
                            joinedAtMs = targetAccount.requestedAtMs.takeIf { it > 0L } ?: nowMs,
                            approvalStatus = TeacherApprovalStatuses.APPROVED
                        )
                        (freshWs.teachers + added).take(60).map { it.toMap() }
                    }
                    schoolDoc(cleanId).update(
                        mapOf(
                            "teachers" to nextTeachers,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitWriteOfflineSafe()
                }
            }

            val updatedRecord = targetAccount.copy(
                id = docId,
                schoolId = cleanId,
                role = normRole,
                isPrimaryAdmin = false,
                phoneNumber = normPhone,
                normalizedDigits = digits,
                childPreview = childPreview,
                verifiedStudentIds = verifiedIds,
                approvalStatus = TeacherApprovalStatuses.APPROVED,
                pinHash = pinHash,
                vaultPinProtected = vaultSealed,
                reviewedAtMs = nowMs,
                issuedAtMs = nowMs,
                issuedByName = cleanAdmin,
                failedPinAttempts = 0L,
                pinLockedUntilMs = 0L
            )
            pinAccountDoc(cleanId, docId)
                .set(updatedRecord.toWriteMap(cleanId, includeCreatedAt = targetAccount.createdAt == null))
                .awaitWriteOfflineSafe()

            Result.success(updatedRecord)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePrimaryAdminPin(
        schoolId: String,
        workspace: SchoolWorkspace,
        adminPhone: String,
        adminDeviceId: String,
        adminName: String,
        newPin: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val cleanPin = newPin.trim()
        val path = "schools/$cleanId"
        return try {
            require(PinSecurityHelper.isValidPin(cleanPin)) {
                "Admin PIN must be 4 to 6 numeric digits."
            }
            val pinHash = PinSecurityHelper.hashPin(cleanPin)
            val normPhone = TeacherProfile.normalizePhone(adminPhone)
            val digits = PinSecurityHelper.canonicalPhoneDigits(normPhone)

            val nextTeachers = workspace.teachers.map { member ->
                val matchesPhone = normPhone.isNotBlank() &&
                    member.phoneNumber.isNotBlank() &&
                    PinSecurityHelper.phonesEquivalent(member.phoneNumber, normPhone)
                val matchesAdmin = member.role.equals(TeacherRoles.ADMIN, ignoreCase = true) ||
                    (adminDeviceId.isNotBlank() && member.deviceId == adminDeviceId)
                if (matchesPhone || matchesAdmin) {
                    member.copy(
                        passwordHash = pinHash,
                        approvalStatus = TeacherApprovalStatuses.APPROVED
                    ).toMap()
                } else {
                    member.toMap()
                }
            }
            schoolDoc(cleanId).update(
                mapOf(
                    "teachers" to nextTeachers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()

            val adminDocId = if (digits.length >= 10) {
                PinSecurityHelper.accountDocId(PinAccountRoles.TEACHER, normPhone)
            } else {
                "T_${adminDeviceId.filter { it.isLetterOrDigit() }.take(24).ifBlank { "admin" }}"
            }
            val nowMs = System.currentTimeMillis()
            val adminPinRecord = PinAccountRecord(
                id = adminDocId,
                schoolId = cleanId,
                role = PinAccountRoles.TEACHER,
                isPrimaryAdmin = true,
                fullName = adminName.trim().ifBlank { workspace.adminName.ifBlank { "Admin" } },
                phoneNumber = normPhone,
                normalizedDigits = digits,
                approvalStatus = TeacherApprovalStatuses.APPROVED,
                requestType = PinRequestTypes.ADMIN_ISSUED,
                pinHash = pinHash,
                vaultPinProtected = "",
                requestedAtMs = nowMs,
                reviewedAtMs = nowMs,
                issuedAtMs = nowMs,
                issuedByName = adminName.trim().ifBlank { "Admin" }
            )
            pinAccountDoc(cleanId, adminDocId)
                .set(adminPinRecord.toWriteMap(cleanId, includeCreatedAt = true))
                .awaitWriteOfflineSafe()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectPinAccountRequest(
        schoolId: String,
        workspace: SchoolWorkspace?,
        targetAccount: PinAccountRecord,
        adminName: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/pinAccounts/${targetAccount.effectiveDocId()}"
        return try {
            require(!targetAccount.isPrimaryAdmin) { "Cannot reject Primary Admin." }
            val cleanAdmin = adminName.trim().ifBlank { "Admin" }.take(100)
            val nowMs = System.currentTimeMillis()
            val docId = targetAccount.effectiveDocId()

            pinAccountDoc(cleanId, docId).update(
                mapOf(
                    "approvalStatus" to TeacherApprovalStatuses.REJECTED,
                    "reviewedAtMs" to nowMs,
                    "issuedByName" to cleanAdmin,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()

            if (targetAccount.normalizedRole() == PinAccountRoles.GUARDIAN) {
                val gDocId = GuardianAccountMember.docIdForPhone(targetAccount.phoneNumber)
                runCatching {
                    val snap = getDocOfflineSafe(guardianDoc(cleanId, gDocId))
                    if (snap != null && snap.exists()) {
                        guardianDoc(cleanId, gDocId).update(
                            mapOf(
                                "approvalStatus" to TeacherApprovalStatuses.REJECTED,
                                "reviewedByName" to cleanAdmin,
                                "reviewedAtMs" to nowMs,
                                "passwordResetPending" to false,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).awaitWriteOfflineSafe()
                    }
                }
            } else {
                val freshWs = workspace ?: fetchSchoolWorkspaceOnce(cleanId).getOrNull()
                if (freshWs != null) {
                    val normPhone = targetAccount.phoneNumber
                    val nextTeachers = freshWs.teachers.map { member ->
                        if (member.phoneNumber.isNotBlank() && PinSecurityHelper.phonesEquivalent(member.phoneNumber, normPhone)) {
                            member.copy(approvalStatus = TeacherApprovalStatuses.REJECTED).toMap()
                        } else {
                            member.toMap()
                        }
                    }
                    schoolDoc(cleanId).update(
                        mapOf(
                            "teachers" to nextTeachers,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitWriteOfflineSafe()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePinAccountRecord(
        schoolId: String,
        targetAccount: PinAccountRecord
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val docId = targetAccount.effectiveDocId()
        val path = "schools/$cleanId/pinAccounts/$docId"
        return try {
            require(!targetAccount.isPrimaryAdmin) { "Cannot delete Primary Admin record." }
            pinAccountDoc(cleanId, docId).delete().awaitWriteOfflineSafe()
            if (targetAccount.normalizedRole() == PinAccountRoles.GUARDIAN) {
                val gDocId = GuardianAccountMember.docIdForPhone(targetAccount.phoneNumber)
                runCatching {
                    guardianDoc(cleanId, gDocId).delete().awaitWriteOfflineSafe()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun forceLogoutPinAccount(
        schoolId: String,
        targetAccount: PinAccountRecord,
        adminName: String
    ): Result<Long> {
        val cleanId = requireSchoolId(schoolId)
        val docId = targetAccount.effectiveDocId()
        val path = "schools/$cleanId/pinAccounts/$docId"
        return try {
            require(!targetAccount.isPrimaryAdmin) { "Cannot remotely sign out Primary Admin." }
            val fresh = getDocOfflineSafe(pinAccountDoc(cleanId, docId))?.let { FirestoreSafeParser.parsePinAccount(it) }
            val currentVer = maxOf(targetAccount.effectiveSessionVersion(), fresh?.effectiveSessionVersion() ?: 1L)
            val nextVer = currentVer + 1L
            val cleanAdmin = adminName.trim().ifBlank { "Admin" }.take(100)
            pinAccountDoc(cleanId, docId).update(
                mapOf(
                    "sessionVersion" to nextVer,
                    "issuedByName" to cleanAdmin,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(nextVer)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Verifies Guardian phone + secondary check (Roll Number and/or DOB/BRN) and returns ONLY
     * matching student document IDs without exposing any peer records.
     */
    suspend fun verifyGuardianAccess(
        rawSchoolId: String,
        rawPhone: String,
        rollNumber: String,
        dateOfBirthOrBrn: String
    ): Result<GuardianLoginResult> {
        val cleanId = normalizeSchoolId(rawSchoolId)
        val normPhone = GuardianPrivacyFilter.normalizePhoneDigits(rawPhone)
        val cleanRoll = GuardianPrivacyFilter.normalizeRoll(rollNumber)
        val cleanDobOrBrn = dateOfBirthOrBrn.trim()

        return try {
            require(cleanId.length >= 2) { "Enter a valid School ID." }
            require(normPhone.length >= 10) { "Enter a valid registered guardian mobile number." }
            require(cleanRoll.isNotBlank() || cleanDobOrBrn.isNotBlank()) {
                "Enter Student Roll Number or Date of Birth for verification."
            }

            val ws = fetchSchoolWorkspaceOnce(cleanId).getOrNull()
                ?: return Result.failure(IllegalArgumentException("No school found with ID '$cleanId'."))

            val allActive = fetchAllStudentsOnce(cleanId)
            val phoneMatches = allActive.filter { stu ->
                GuardianPrivacyFilter.phonesMatch(stu.guardianPhone, rawPhone)
            }
            if (phoneMatches.isEmpty()) {
                return Result.failure(
                    IllegalArgumentException("No student found for this mobile number in School '$cleanId'.")
                )
            }

            val verifiedChildren = phoneMatches.filter { stu ->
                val rollOk = cleanRoll.isBlank() || GuardianPrivacyFilter.normalizeRoll(stu.rollNumber) == cleanRoll
                val dobOk = if (cleanDobOrBrn.isBlank()) {
                    true
                } else {
                    GuardianPrivacyFilter.dobOrBrnMatches(stu, cleanDobOrBrn)
                }
                rollOk && dobOk
            }

            if (verifiedChildren.isEmpty()) {
                val hint = if (cleanRoll.isNotBlank()) {
                    "Roll Number or Date of Birth did not match the student linked to this phone."
                } else {
                    "Date of Birth / Birth Registration did not match."
                }
                return Result.failure(IllegalArgumentException(hint))
            }

            Result.success(
                GuardianLoginResult(
                    schoolId = cleanId,
                    schoolName = ws.schoolName.ifBlank { cleanId },
                    normalizedPhone = normPhone,
                    verifiedStudentIds = phoneMatches.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } }.distinct()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Streams ONLY the authenticated guardian's children (with unpublished exam marks stripped)
     * plus anonymized aggregate class statistics (zero peer names/marks/rolls/photos).
     */
    fun observeGuardianPortalData(
        schoolId: String,
        academicYear: Int,
        normalizedPhone: String,
        verifiedStudentIds: List<String>,
        isBangla: Boolean = true
    ): Flow<GuardianPortalSnapshot> {
        val verifiedSet = verifiedStudentIds.toSet()
        val workspaceFlow = observeSchoolWorkspace(schoolId).catch { emit(null) }
        val studentsPartitionFlow = observeStudentsPartitioned(schoolId, academicYear)
        val subjectsFlow = observeSubjects(schoolId).catch { emit(emptyList()) }
        val attendanceFlow = observeAttendanceLogs(schoolId, academicYear).catch { emit(emptyList()) }
        val noticesFlow = observeParentNotices(schoolId).catch { emit(emptyList()) }
        val notificationsFlow = observeNotifications(schoolId).catch { emit(emptyList()) }
        val holidaysFlow = observeHolidayCalendar(schoolId).catch { emit(emptyList()) }
        val photosFlow = observeSchoolLifePhotos(schoolId).catch { emit(emptyList()) }
        val dailyDiariesFlow = observeDailyDiaries(schoolId).catch { emit(emptyList()) }
        val noticesAndExtrasFlow = combine(
            noticesFlow,
            notificationsFlow,
            holidaysFlow,
            photosFlow,
            dailyDiariesFlow
        ) { n, notifs, holidays, photos, diaries ->
            QuadData(n, notifs, holidays, photos, diaries)
        }

        return combine(
            workspaceFlow,
            studentsPartitionFlow,
            subjectsFlow,
            attendanceFlow,
            noticesAndExtrasFlow
        ) { ws, partition, subjects, logs, extras ->
            val notices = extras.notices
            val allNotifications = extras.notifications
            val examConfigs = ExamDefaults.ensureThreeExams(ws?.examConfigs.orEmpty())
            val active = partition.activeStudents

            val matchedRaw = active.filter { stu ->
                (stu.id.isNotBlank() && stu.id in verifiedSet) ||
                    GuardianPrivacyFilter.phonesMatch(stu.guardianPhone, normalizedPhone)
            }
            val matchedIds = matchedRaw.map { it.id }.toSet()

            // Compute anonymized class benchmarks ONLY from published exams, then discard all peers
            val neededClasses = matchedRaw.map { it.classLevel }.distinct()
            val benchmarksByClass = neededClasses.associateWith { cls ->
                val classPeers = active.filter { it.classLevel == cls }
                FmScoutEngine.buildAnonymizedBenchmark(
                    classLevel = cls,
                    classPeers = classPeers,
                    subjects = subjects,
                    allExams = examConfigs,
                    onlyPublishedExams = true,
                    isBangla = isBangla
                )
            }

            // Strictly strip unpublished term marks before leaving Repository
            val safeChildren = matchedRaw.map { child ->
                GuardianPrivacyFilter.filterStudentForGuardian(child, examConfigs)
            }

            // Also resolve strictly-isolated multi-year history ONLY for the guardian's own children
            val allYearsStudents = partition.allYearsActiveStudents
            val childHistoryById = safeChildren.associate { child ->
                val historyDocs = allYearsStudents.filter { cand ->
                    val uidMatch = child.uniqueStudentId.isNotBlank() &&
                        cand.uniqueStudentId.equals(child.uniqueStudentId, ignoreCase = true)
                    val compositeMatch = child.uniqueStudentId.isBlank() &&
                        cand.primaryName().equals(child.primaryName(), ignoreCase = true) &&
                        cand.fatherNameEn.equals(child.fatherNameEn, ignoreCase = true) &&
                        GuardianPrivacyFilter.phonesMatch(cand.guardianPhone, normalizedPhone)
                    uidMatch || compositeMatch
                }.map { hist ->
                    GuardianPrivacyFilter.filterStudentForGuardian(hist, examConfigs)
                }.sortedBy { it.academicYear }
                child.id to historyDocs
            }

            // Strip peer student attendance statuses from AttendanceLog entries
            val safeLogs = logs.mapNotNull { log ->
                if (log.classLevel !in neededClasses) return@mapNotNull null
                val ownStatuses = log.statuses.filterKeys { it in matchedIds }
                log.copy(statuses = ownStatuses)
            }

            val nowMs = System.currentTimeMillis()
            val noticeById = notices.associateBy { it.id }
            val scopedActiveNotices = com.example.data.model.NoticeBoardFilterHelper.filterForGuardian(
                notices = notices,
                guardianChildren = safeChildren,
                guardianPhone = normalizedPhone,
                nowMs = nowMs
            )

            val scopedNotifications = allNotifications.filter { item ->
                if (!item.matchesGuardian(normalizedPhone, matchedIds)) return@filter false
                if (item.category == NotificationCategories.NOTICE && item.relatedNoticeId.isNotBlank()) {
                    val linkedNotice = noticeById[item.relatedNoticeId]
                    linkedNotice != null && com.example.data.model.NoticeBoardFilterHelper.isVisibleForGuardian(
                        notice = linkedNotice,
                        guardianChildren = safeChildren,
                        guardianPhone = normalizedPhone,
                        nowMs = nowMs
                    )
                } else {
                    true
                }
            }

            // Strictly filter daily diaries to ONLY the guardian's own matched children & active school
            val scopedDiaries = extras.dailyDiaries.filter { diary ->
                safeChildren.any { child ->
                    DailyDiaryFilterHelper.isVisibleForStudent(diary, schoolId, child)
                }
            }

            GuardianPortalSnapshot(
                workspace = ws,
                children = safeChildren,
                childHistoryById = childHistoryById,
                subjects = subjects,
                examConfigs = examConfigs,
                benchmarksByClass = benchmarksByClass,
                childAttendanceLogs = safeLogs,
                parentNotices = scopedActiveNotices,
                notifications = scopedNotifications,
                holidays = extras.holidays,
                schoolLifePhotos = extras.schoolLifePhotos,
                dailyDiaries = scopedDiaries
            )
        }.flowOn(Dispatchers.Default)
    }

    private data class QuadData(
        val notices: List<ParentNotice>,
        val notifications: List<SmartNotificationItem>,
        val holidays: List<DpeHolidayEntry>,
        val schoolLifePhotos: List<SchoolLifePhotoRecord>,
        val dailyDiaries: List<DailyDiaryRecord> = emptyList()
    )

    // ─────────────────────────── SMART CLASS ROUTINE, LESSON PLANS & NOTIFICATIONS ───────────────────────────

    fun observeRoutines(schoolId: String): Flow<List<SchoolRoutineDoc>> = flow {
        val id = requireSchoolId(schoolId)
        emitAll(
            schoolDoc(id).collection("routines")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        FirestoreSafeParser.parseRoutineDoc(doc)
                    }.sortedBy { ClassLevels.sortOrder(it.classLevel) }
                }
                .flowOn(Dispatchers.Default)
                .catch { emit(emptyList()) }
        )
    }

    suspend fun saveRoutineDoc(
        schoolId: String,
        routine: SchoolRoutineDoc,
        actorName: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val docId = routine.id.ifBlank { com.example.data.model.SmartRoutineDefaults.docIdForClass(routine.classLevel) }
        val path = "schools/$cleanId/routines/$docId"
        return try {
            val docRef = schoolDoc(cleanId).collection("routines").document(docId)
            val exists = getDocOfflineSafe(docRef)?.exists() == true
            docRef.set(
                routine.toWriteMap(cleanId, actorName, includeCreatedAt = !exists),
                SetOptions.merge()
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRoutineDoc(schoolId: String, routineId: String): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/routines/$routineId"
        return try {
            require(routineId.isNotBlank())
            schoolDoc(cleanId).collection("routines").document(routineId).delete().awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeLessonPlans(schoolId: String): Flow<List<LessonPlanRecord>> = flow {
        val id = requireSchoolId(schoolId)
        emitAll(
            schoolDoc(id).collection("lessonPlans")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        FirestoreSafeParser.parseLessonPlanDoc(doc)
                    }.sortedByDescending { it.updatedAtMs }
                }
                .flowOn(Dispatchers.Default)
                .catch { emit(emptyList()) }
        )
    }

    suspend fun saveLessonPlan(schoolId: String, plan: LessonPlanRecord): Result<String> {
        val cleanId = requireSchoolId(schoolId)
        val docId = plan.id.ifBlank { generateShortId("lp") }
        val path = "schools/$cleanId/lessonPlans/$docId"
        return try {
            val docRef = schoolDoc(cleanId).collection("lessonPlans").document(docId)
            val exists = getDocOfflineSafe(docRef)?.exists() == true
            docRef.set(
                plan.toWriteMap(cleanId, includeCreatedAt = !exists),
                SetOptions.merge()
            ).awaitWriteOfflineSafe()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLessonPlan(schoolId: String, planId: String): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/lessonPlans/$planId"
        return try {
            require(planId.isNotBlank())
            schoolDoc(cleanId).collection("lessonPlans").document(planId).delete().awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeNotifications(schoolId: String): Flow<List<SmartNotificationItem>> = flow {
        val id = requireSchoolId(schoolId)
        val isMaster = SchoolDefaults.isMasterSchool(id)
        emitAll(
            schoolDoc(id).collection("notifications")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        FirestoreSafeParser.parseSmartNotificationItem(doc)
                    }.filter { item ->
                        (item.schoolId.isBlank() || normalizeSchoolId(item.schoolId) == id) &&
                            (isMaster || item.category != NotificationCategories.MASTER_CONTROL)
                    }.sortedByDescending { it.createdAtMs.takeIf { ts -> ts > 0L } ?: it.appUpdatedAtMs }
                        .take(100)
                }
                .flowOn(Dispatchers.Default)
                .catch { emit(emptyList()) }
        )
    }

    suspend fun createNotification(schoolId: String, item: SmartNotificationItem): Result<String> {
        val cleanId = requireSchoolId(schoolId)
        val docId = item.id.ifBlank { generateShortId("ntf") }
        val path = "schools/$cleanId/notifications/$docId"
        return try {
            schoolDoc(cleanId).collection("notifications").document(docId)
                .set(item.toCreateMap(cleanId))
                .awaitWriteOfflineSafe()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeNotificationAsGuardian(
        schoolId: String,
        notification: SmartNotificationItem,
        guardianLabel: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val cleanLabel = guardianLabel.trim().ifBlank { "Guardian" }.take(120)
        val nowMs = System.currentTimeMillis()
        val path = "schools/$cleanId/notifications/${notification.id}"
        return try {
            if (notification.id.isNotBlank()) {
                schoolDoc(cleanId).collection("notifications").document(notification.id)
                    .update(
                        mapOf(
                            "acknowledgedByGuardian" to true,
                            "acknowledgedByName" to cleanLabel,
                            "acknowledgedAtMs" to nowMs,
                            "appUpdatedAtMs" to nowMs,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitWriteOfflineSafe()
            }
            val receiptForTeachersAndAdmin = SmartNotificationItem(
                schoolId = cleanId,
                recipientRole = NotificationRecipientRoles.ALL,
                category = NotificationCategories.GUARDIAN_ACK,
                titleBn = "অভিভাবক বার্তা দেখেছেন (Seen by Guardian)",
                titleEn = "Seen by Guardian",
                bodyBn = "$cleanLabel আপনার পাঠানো বার্তা/আপডেট ('${notification.titleBn.ifBlank { notification.titleEn }}') দেখেছেন ও বুঝেছেন।",
                bodyEn = "$cleanLabel acknowledged '${notification.titleEn.ifBlank { notification.titleBn }}'.",
                relatedStudentId = notification.relatedStudentId,
                relatedNoticeId = notification.relatedNoticeId,
                acknowledgedByGuardian = true,
                acknowledgedByName = cleanLabel,
                acknowledgedAtMs = nowMs,
                createdAtMs = nowMs
            )
            runCatching { createNotification(cleanId, receiptForTeachersAndAdmin) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeParentNoticeAsGuardian(
        schoolId: String,
        notice: ParentNotice,
        guardianPhone: String,
        childLabel: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val nowMs = System.currentTimeMillis()
        val label = if (childLabel.isNotBlank()) "$childLabel (${guardianPhone.takeLast(11)})" else guardianPhone
        val title = notice.title.ifBlank { notice.targetLabel }.ifBlank { "বিদ্যালয়ের নোটিশ" }
        return createNotification(
            schoolId = cleanId,
            item = SmartNotificationItem(
                schoolId = cleanId,
                recipientRole = NotificationRecipientRoles.ALL,
                recipientPhone = guardianPhone,
                category = NotificationCategories.GUARDIAN_ACK,
                titleBn = "অভিভাবক নোটিশ দেখেছেন ✓",
                titleEn = "Guardian Acknowledged Notice ✓",
                bodyBn = "$label '$title' নোটিশটি দেখেছেন ও বুঝেছেন।",
                bodyEn = "$label acknowledged notice '$title'.",
                relatedNoticeId = notice.id,
                acknowledgedByGuardian = true,
                acknowledgedByName = label.take(120),
                acknowledgedAtMs = nowMs,
                createdAtMs = nowMs
            )
        ).map { }
    }

    // ─────────────────────────── ADMIN TEACHER MANAGER, HOLIDAYS, LEAVE PROXY & GALLERY ───────────────────────────

    suspend fun adminCreateTeacherWithPin(
        schoolId: String,
        workspace: SchoolWorkspace?,
        fullName: String,
        designation: String,
        phoneNumber: String,
        assignedClassOrSubject: String,
        photoUrlOrBase64: String,
        plainPin: String,
        adminName: String
    ): Result<PinAccountRecord> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId"
        return try {
            val cleanName = fullName.trim().take(100)
            require(cleanName.isNotBlank()) { "Teacher full name is required." }
            val digits = PinSecurityHelper.canonicalPhoneDigits(phoneNumber)
            require(digits.length >= 10) { "Enter a valid 11-digit mobile number." }
            val cleanPin = plainPin.trim()
            require(PinSecurityHelper.isValidPin(cleanPin)) { "PIN must be 4 to 6 numeric digits." }

            val normPhone = TeacherProfile.normalizePhone(phoneNumber)
            val docId = PinSecurityHelper.accountDocId(PinAccountRoles.TEACHER, normPhone)
            val pinHash = PinSecurityHelper.hashPin(cleanPin)
            val vaultSealed = PinSecurityHelper.sealVaultPin(cleanPin, cleanId, docId, isPrimaryAdmin = false)
            val nowMs = System.currentTimeMillis()
            val cleanAdmin = adminName.trim().ifBlank { "Admin" }.take(100)

            val freshWs = workspace ?: fetchSchoolWorkspaceOnce(cleanId).getOrNull()
            val isPhotoUrl = photoUrlOrBase64.startsWith("http", ignoreCase = true)
            val driveUrl = if (isPhotoUrl) photoUrlOrBase64.trim().take(300) else ""
            val inlineB64 = if (!isPhotoUrl && photoUrlOrBase64.isNotBlank()) photoUrlOrBase64.trim().take(45000) else ""

            if (freshWs != null) {
                val existingMember = freshWs.teachers.firstOrNull {
                    it.phoneNumber.isNotBlank() && PinSecurityHelper.phonesEquivalent(it.phoneNumber, normPhone)
                }
                val updatedTeachers = if (existingMember != null) {
                    freshWs.teachers.map { m ->
                        if (m.phoneNumber.isNotBlank() && PinSecurityHelper.phonesEquivalent(m.phoneNumber, normPhone)) {
                            m.copy(
                                name = cleanName,
                                nameBn = cleanName,
                                designation = designation.trim().ifBlank { m.designation },
                                classTeacherOf = assignedClassOrSubject.trim().ifBlank { m.classTeacherOf },
                                passwordHash = pinHash,
                                photoDriveUrl = driveUrl.ifBlank { m.photoDriveUrl },
                                photoBase64 = inlineB64.ifBlank { m.photoBase64 },
                                approvalStatus = TeacherApprovalStatuses.APPROVED
                            ).toMap()
                        } else m.toMap()
                    }
                } else {
                    val member = SchoolTeacherMember(
                        deviceId = "",
                        name = cleanName,
                        nameBn = cleanName,
                        phoneNumber = normPhone,
                        passwordHash = pinHash,
                        role = TeacherRoles.USER,
                        joinedAtMs = nowMs,
                        designation = designation.trim(),
                        classTeacherOf = assignedClassOrSubject.trim(),
                        photoDriveUrl = driveUrl,
                        photoBase64 = inlineB64,
                        approvalStatus = TeacherApprovalStatuses.APPROVED
                    )
                    (freshWs.teachers + member).take(60).map { it.toMap() }
                }
                schoolDoc(cleanId).update(
                    mapOf(
                        "teachers" to updatedTeachers,
                        "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                        "updatedByRole" to WriteVersionGuard.UPDATED_BY_ROLE_ADMIN,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitWriteOfflineSafe()
            }

            val pinRecord = PinAccountRecord(
                id = docId,
                schoolId = cleanId,
                role = PinAccountRoles.TEACHER,
                isPrimaryAdmin = false,
                fullName = cleanName,
                phoneNumber = normPhone,
                normalizedDigits = digits,
                approvalStatus = TeacherApprovalStatuses.APPROVED,
                requestType = PinRequestTypes.ADMIN_ISSUED,
                pinHash = pinHash,
                vaultPinProtected = vaultSealed,
                requestedAtMs = nowMs,
                reviewedAtMs = nowMs,
                issuedAtMs = nowMs,
                issuedByName = cleanAdmin,
                sessionVersion = 1L,
                failedPinAttempts = 0L,
                pinLockedUntilMs = 0L
            )
            pinAccountDoc(cleanId, docId)
                .set(pinRecord.toWriteMap(cleanId, includeCreatedAt = true), SetOptions.merge())
                .awaitWriteOfflineSafe()
            Result.success(pinRecord)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteTeacherAccount(
        schoolId: String,
        workspace: SchoolWorkspace,
        targetMember: SchoolTeacherMember
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId"
        return try {
            val targetIsAdmin = targetMember.role.equals(TeacherRoles.ADMIN, ignoreCase = true) ||
                (targetMember.deviceId.isNotBlank() && targetMember.deviceId == workspace.adminDeviceId)
            require(!targetIsAdmin) { "Primary School Admin cannot be deleted." }

            val targetNormPhone = TeacherProfile.normalizePhone(targetMember.phoneNumber)
            val nextTeachers = workspace.teachers.filterNot { member ->
                val samePhone = targetNormPhone.isNotBlank() &&
                    member.phoneNumber.isNotBlank() &&
                    PinSecurityHelper.phonesEquivalent(member.phoneNumber, targetNormPhone)
                val sameDeviceAndName = targetNormPhone.isBlank() &&
                    member.deviceId == targetMember.deviceId &&
                    member.name.equals(targetMember.name, ignoreCase = true)
                samePhone || sameDeviceAndName
            }.map { it.toMap() }

            schoolDoc(cleanId).update(
                mapOf(
                    "teachers" to nextTeachers,
                    "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                    "updatedByRole" to WriteVersionGuard.UPDATED_BY_ROLE_ADMIN,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()

            if (targetNormPhone.isNotBlank()) {
                val docId = PinSecurityHelper.accountDocId(PinAccountRoles.TEACHER, targetNormPhone)
                runCatching {
                    pinAccountDoc(cleanId, docId).delete().awaitWriteOfflineSafe()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeHolidayCalendar(schoolId: String): Flow<List<DpeHolidayEntry>> = flow {
        val id = requireSchoolId(schoolId)
        emitAll(
            schoolDoc(id).collection("holidayCalendar")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        FirestoreSafeParser.parseDpeHolidayEntry(doc)
                    }.sortedBy { it.startDate }
                }
                .flowOn(Dispatchers.Default)
                .catch { emit(emptyList()) }
        )
    }

    suspend fun saveHolidayEntries(
        schoolId: String,
        entries: List<DpeHolidayEntry>,
        actorName: String
    ): Result<Int> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/holidayCalendar"
        return try {
            if (entries.isEmpty()) return Result.success(0)
            val col = schoolDoc(cleanId).collection("holidayCalendar")
            var count = 0
            entries.chunked(250).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { entry ->
                    val startIso = HolidayCalendarEvaluator.normalizeIsoDate(entry.startDate) ?: return@forEach
                    val endIso = HolidayCalendarEvaluator.normalizeIsoDate(entry.effectiveEndDate()) ?: startIso
                    val docId = entry.id.ifBlank {
                        HolidayCalendarEvaluator.docIdForHoliday(startIso, endIso, entry.titleBn.ifBlank { entry.titleEn })
                    }
                    batch.set(
                        col.document(docId),
                        entry.copy(id = docId, startDate = startIso, endDate = endIso)
                            .toWriteMap(cleanId, actorName, includeCreatedAt = true),
                        SetOptions.merge()
                    )
                    count++
                }
                batch.commit().awaitWriteOfflineSafe()
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHolidayEntry(schoolId: String, holidayId: String): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/holidayCalendar/$holidayId"
        return try {
            require(holidayId.isNotBlank())
            schoolDoc(cleanId).collection("holidayCalendar").document(holidayId).delete().awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeTeacherLeaves(schoolId: String): Flow<List<TeacherLeaveProxyRecord>> = flow {
        val id = requireSchoolId(schoolId)
        emitAll(
            schoolDoc(id).collection("teacherLeaves")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        FirestoreSafeParser.parseTeacherLeaveProxyRecord(doc)
                    }.sortedByDescending { it.dateIso }
                }
                .flowOn(Dispatchers.Default)
                .catch { emit(emptyList()) }
        )
    }

    suspend fun saveTeacherLeaveProxy(
        schoolId: String,
        record: TeacherLeaveProxyRecord,
        actorName: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val docId = record.id.ifBlank {
            TeacherLeaveProxyRecord.buildDocId(record.dateIso, record.absentTeacherName, record.absentTeacherPhone)
        }
        val path = "schools/$cleanId/teacherLeaves/$docId"
        return try {
            val docRef = schoolDoc(cleanId).collection("teacherLeaves").document(docId)
            val exists = getDocOfflineSafe(docRef)?.exists() == true
            docRef.set(
                record.copy(id = docId).toWriteMap(cleanId, actorName, includeCreatedAt = !exists),
                SetOptions.merge()
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTeacherLeaveProxy(schoolId: String, leaveId: String): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/teacherLeaves/$leaveId"
        return try {
            require(leaveId.isNotBlank())
            schoolDoc(cleanId).collection("teacherLeaves").document(leaveId).delete().awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeSchoolLifePhotos(schoolId: String): Flow<List<SchoolLifePhotoRecord>> = flow {
        val id = requireSchoolId(schoolId)
        emitAll(
            schoolDoc(id).collection("schoolLifePhotos")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        FirestoreSafeParser.parseSchoolLifePhotoRecord(doc)
                    }.sortedByDescending { it.createdAtMs }
                }
                .flowOn(Dispatchers.Default)
                .catch { emit(emptyList()) }
        )
    }

    suspend fun saveSchoolLifePhoto(schoolId: String, photo: SchoolLifePhotoRecord): Result<String> {
        val cleanId = requireSchoolId(schoolId)
        val docId = photo.id.ifBlank { generateShortId("slp") }
        val path = "schools/$cleanId/schoolLifePhotos/$docId"
        return try {
            val docRef = schoolDoc(cleanId).collection("schoolLifePhotos").document(docId)
            val exists = getDocOfflineSafe(docRef)?.exists() == true
            docRef.set(
                photo.copy(id = docId).toWriteMap(cleanId, includeCreatedAt = !exists),
                SetOptions.merge()
            ).awaitWriteOfflineSafe()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSchoolLifePhoto(schoolId: String, photoId: String): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val path = "schools/$cleanId/schoolLifePhotos/$photoId"
        return try {
            require(photoId.isNotBlank())
            schoolDoc(cleanId).collection("schoolLifePhotos").document(photoId).delete().awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ─────────────────────────── DUAL-SCOPE DAILY DIARY (CLASS + STUDENT) ───────────────────────────

    fun observeDailyDiaries(schoolId: String): Flow<List<DailyDiaryRecord>> = flow {
        val id = requireSchoolId(schoolId)
        emitAll(
            schoolDoc(id).collection("dailyDiaries")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        FirestoreSafeParser.parseDailyDiaryRecord(doc)
                    }.filter { rec ->
                        rec.schoolId.isBlank() || normalizeSchoolId(rec.schoolId) == id
                    }.map { rec ->
                        if (rec.schoolId.isBlank()) rec.copy(schoolId = id) else rec
                    }.sortedWith(
                        compareByDescending<DailyDiaryRecord> { it.date }
                            .thenByDescending { maxOf(it.updatedAtMs, it.createdAtMs) }
                    )
                }
                .flowOn(Dispatchers.Default)
                .catch { emit(emptyList()) }
        )
    }

    suspend fun saveDailyDiary(
        schoolId: String,
        diary: DailyDiaryRecord,
        actorName: String,
        actorPhone: String,
        actorDeviceId: String,
        isAdmin: Boolean,
        actorUid: String = "",
        actorRole: String = ""
    ): Result<String> {
        val cleanId = requireSchoolId(schoolId)
        val validationError = DailyDiaryFilterHelper.validateForSave(diary)
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        val effectiveUid = actorUid.trim().ifBlank {
            runCatching { Firebase.auth.currentUser?.uid.orEmpty() }.getOrDefault("")
        }
        val effectiveRole = DailyDiaryRoles.normalize(
            actorRole.ifBlank { if (isAdmin) DailyDiaryRoles.ADMIN else DailyDiaryRoles.TEACHER }
        )
        val docId = diary.id.trim().ifBlank { generateShortId("dd") }
        val path = "schools/$cleanId/dailyDiaries/$docId"
        return try {
            val docRef = schoolDoc(cleanId).collection("dailyDiaries").document(docId)
            val existingSnap = getDocOfflineSafe(docRef)
            val exists = existingSnap?.exists() == true
            val existing = if (exists) FirestoreSafeParser.parseDailyDiaryRecord(existingSnap) else null
            if (existing != null && !DailyDiaryFilterHelper.canEditOrDelete(
                    diary = existing.copy(schoolId = existing.schoolId.ifBlank { cleanId }),
                    activeSchoolId = cleanId,
                    isAdmin = isAdmin,
                    actorPhone = actorPhone,
                    actorDeviceId = actorDeviceId,
                    actorUid = effectiveUid
                )
            ) {
                return Result.failure(
                    SecurityException("শুধুমাত্র লেখক বা অ্যাডমিন এই ডায়েরি সম্পাদনা করতে পারবেন।")
                )
            }
            val cleanRecord = diary.copy(
                id = docId,
                schoolId = cleanId,
                scope = diary.normalizedScope(),
                postedBy = if (exists) {
                    existing?.postedBy?.ifBlank { null } ?: diary.postedBy.ifBlank { actorName }
                } else {
                    actorName.ifBlank { diary.postedBy }
                },
                postedByUid = if (exists) {
                    existing?.postedByUid?.ifBlank { null } ?: diary.postedByUid.ifBlank { effectiveUid }
                } else {
                    effectiveUid.ifBlank { diary.postedByUid }
                },
                postedByRole = if (exists) {
                    existing?.postedByRole?.ifBlank { null } ?: diary.postedByRole.ifBlank { effectiveRole }
                } else {
                    effectiveRole
                },
                postedByPhone = if (exists) {
                    existing?.postedByPhone?.ifBlank { null } ?: diary.postedByPhone.ifBlank { actorPhone }
                } else {
                    actorPhone.ifBlank { diary.postedByPhone }
                },
                postedByDeviceId = if (exists) {
                    existing?.postedByDeviceId?.ifBlank { null } ?: diary.postedByDeviceId.ifBlank { actorDeviceId }
                } else {
                    actorDeviceId.ifBlank { diary.postedByDeviceId }
                }
            )
            docRef.set(
                cleanRecord.toWriteMap(targetSchoolId = cleanId, includeCreatedAt = !exists),
                SetOptions.merge()
            ).awaitWriteOfflineSafe()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDailyDiary(
        schoolId: String,
        diaryId: String,
        actorPhone: String,
        actorDeviceId: String,
        isAdmin: Boolean,
        actorUid: String = ""
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val cleanDiaryId = diaryId.trim()
        val effectiveUid = actorUid.trim().ifBlank {
            runCatching { Firebase.auth.currentUser?.uid.orEmpty() }.getOrDefault("")
        }
        val path = "schools/$cleanId/dailyDiaries/$cleanDiaryId"
        return try {
            require(cleanDiaryId.isNotBlank())
            val docRef = schoolDoc(cleanId).collection("dailyDiaries").document(cleanDiaryId)
            val existingSnap = getDocOfflineSafe(docRef)
            val existing = existingSnap?.let { FirestoreSafeParser.parseDailyDiaryRecord(it) }
            if (existing != null && !DailyDiaryFilterHelper.canEditOrDelete(
                    diary = existing.copy(schoolId = existing.schoolId.ifBlank { cleanId }),
                    activeSchoolId = cleanId,
                    isAdmin = isAdmin,
                    actorPhone = actorPhone,
                    actorDeviceId = actorDeviceId,
                    actorUid = effectiveUid
                )
            ) {
                return Result.failure(
                    SecurityException("শুধুমাত্র লেখক বা অ্যাডমিন এই ডায়েরি মুছতে পারবেন।")
                )
            }
            docRef.delete().awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun markDailyDiarySeen(
        schoolId: String,
        diary: DailyDiaryRecord,
        studentId: String
    ): Result<Unit> {
        val cleanId = requireSchoolId(schoolId)
        val cleanDiaryId = diary.id.trim()
        val cleanStudentId = studentId.trim()
        if (cleanDiaryId.isBlank() || cleanStudentId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid diary or student ID."))
        }
        if (normalizeSchoolId(diary.schoolId) != cleanId) {
            return Result.failure(SecurityException("Cross-school diary access denied."))
        }
        if (diary.normalizedScope() == DailyDiaryScopes.STUDENT &&
            diary.targetStudentIds.none { it.trim() == cleanStudentId }
        ) {
            return Result.failure(SecurityException("Diary is not addressed to this student."))
        }
        val path = "schools/$cleanId/dailyDiaries/$cleanDiaryId"
        val nowMs = System.currentTimeMillis()
        return try {
            schoolDoc(cleanId).collection("dailyDiaries").document(cleanDiaryId)
                .update(
                    mapOf(
                        "seenByStudentIds.$cleanStudentId" to nowMs,
                        "updatedAtMs" to nowMs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ─────────────────────────── MASTER CONTROL PLANE DELEGATES ───────────────────────────

    suspend fun syncServerTimeOffsetMs(): Long = masterControlPlane.syncServerTimeOffsetMs()

    fun observeMasterSchoolRequests(): Flow<List<MasterSchoolRequestRecord>> =
        masterControlPlane.observeMasterSchoolRequests()

    fun observeManagedSchools(): Flow<List<ManagedSchoolRegistryEntry>> =
        masterControlPlane.observeManagedSchools()

    fun observeMasterSchoolRequest(requestId: String): Flow<MasterSchoolRequestRecord?> =
        masterControlPlane.observeMasterSchoolRequest(requestId)

    suspend fun ensureMasterSchoolRegistrySeeded(workspace: SchoolWorkspace?) =
        masterControlPlane.ensureMasterSchoolRegistrySeeded(workspace)

    suspend fun syncRegistryMetadataFromWorkspace(ws: SchoolWorkspace) =
        masterControlPlane.syncRegistryMetadataFromWorkspace(ws)

    suspend fun submitNewSchoolRequest(
        rawSchoolId: String,
        schoolName: String,
        emisCode: String,
        upazilaDistrict: String,
        adminName: String,
        adminPhone: String
    ): Result<MasterSchoolRequestRecord> =
        masterControlPlane.submitNewSchoolRequest(
            rawSchoolId = rawSchoolId,
            schoolName = schoolName,
            emisCode = emisCode,
            upazilaDistrict = upazilaDistrict,
            adminName = adminName,
            adminPhone = adminPhone
        )

    suspend fun submitAdminPinResetRequest(
        rawSchoolId: String,
        rawPhone: String,
        adminNameHint: String = ""
    ): Result<MasterSchoolRequestRecord> =
        masterControlPlane.submitAdminPinResetRequest(
            rawSchoolId = rawSchoolId,
            rawPhone = rawPhone,
            adminNameHint = adminNameHint
        )

    suspend fun issueMasterOneTimePin(
        requestId: String,
        issuedByName: String
    ): Result<IssuedMasterPinPayload> =
        masterControlPlane.issueMasterOneTimePin(requestId, issuedByName)

    suspend fun rejectMasterSchoolRequest(requestId: String): Result<Unit> =
        masterControlPlane.rejectMasterSchoolRequest(requestId)

    suspend fun verifyOneTimePinStatus(
        requestId: String,
        enteredPin: String
    ): OneTimePinCheckResult =
        masterControlPlane.verifyOneTimePinStatus(requestId, enteredPin)

    suspend fun completeNewSchoolActivationWithPin(
        rawSchoolId: String,
        schoolName: String,
        emisCode: String,
        upazilaDistrict: String,
        adminName: String,
        adminPhone: String,
        oneTimePin: String,
        newPassword: String,
        confirmPassword: String,
        deviceId: String
    ): Result<String> =
        masterControlPlane.completeNewSchoolActivationWithPin(
            rawSchoolId = rawSchoolId,
            schoolName = schoolName,
            emisCode = emisCode,
            upazilaDistrict = upazilaDistrict,
            adminName = adminName,
            adminPhone = adminPhone,
            oneTimePin = oneTimePin,
            newPassword = newPassword,
            confirmPassword = confirmPassword,
            deviceId = deviceId
        )

    suspend fun completeAdminPinResetWithPin(
        rawSchoolId: String,
        rawPhone: String,
        oneTimePin: String,
        newPassword: String,
        confirmPassword: String
    ): Result<Unit> =
        masterControlPlane.completeAdminPinResetWithPin(
            rawSchoolId = rawSchoolId,
            rawPhone = rawPhone,
            oneTimePin = oneTimePin,
            newPassword = newPassword,
            confirmPassword = confirmPassword
        )

    suspend fun updateManagedSchoolStatus(
        targetSchoolId: String,
        newStatus: String,
        actorName: String
    ): Result<Unit> =
        masterControlPlane.updateManagedSchoolStatus(targetSchoolId, newStatus, actorName)

    suspend fun purgeNonMasterDemoSchool(
        targetSchoolId: String,
        actorName: String
    ): Result<Unit> =
        masterControlPlane.purgeNonMasterDemoSchool(targetSchoolId, actorName)

    suspend fun syncExistingSchoolMetadataById(rawSchoolId: String): Result<ManagedSchoolRegistryEntry> =
        masterControlPlane.syncExistingSchoolMetadataById(rawSchoolId)

    suspend fun syncKnownSchoolsMetadataToRegistry(schoolIds: List<String>): Int =
        masterControlPlane.syncKnownSchoolsMetadataToRegistry(schoolIds)

    suspend fun issueMasterOneTimePinForSchool(
        entry: ManagedSchoolRegistryEntry,
        issuedByName: String
    ): Result<IssuedMasterPinPayload> =
        masterControlPlane.issueMasterOneTimePinForSchool(entry, issuedByName)

    suspend fun updateManagedSchoolMetadata(
        targetSchoolId: String,
        schoolName: String,
        schoolStatus: String,
        emisCode: String,
        upazilaDistrict: String,
        adminName: String,
        adminPhone: String,
        actorName: String
    ): Result<ManagedSchoolRegistryEntry> =
        masterControlPlane.updateManagedSchoolMetadata(
            targetSchoolId = targetSchoolId,
            schoolName = schoolName,
            schoolStatus = schoolStatus,
            emisCode = emisCode,
            upazilaDistrict = upazilaDistrict,
            adminName = adminName,
            adminPhone = adminPhone,
            actorName = actorName
        )

    suspend fun approveNewSchoolRequest(
        request: MasterSchoolRequestRecord,
        actorName: String
    ): Result<ManagedSchoolRegistryEntry> =
        masterControlPlane.approveNewSchoolRequest(request, actorName)
}