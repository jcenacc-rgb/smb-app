package com.example.data.firebase

import com.example.data.model.AdminResetCooldownPolicy
import com.example.data.model.AdminResetCooldownResult
import com.example.data.model.ExamDefaults
import com.example.data.model.ManagedSchoolRegistryEntry
import com.example.data.model.MasterPinOtpGenerator
import com.example.data.model.MasterRequestStatuses
import com.example.data.model.MasterRequestTypes
import com.example.data.model.MasterSchoolRequestRecord
import com.example.data.model.NotificationCategories
import com.example.data.model.NotificationRecipientRoles
import com.example.data.model.PinAccountRecord
import com.example.data.model.PinAccountRoles
import com.example.data.model.PinRequestTypes
import com.example.data.model.PinSecurityHelper
import com.example.data.model.SchoolDefaults
import com.example.data.model.SchoolStatusValues
import com.example.data.model.SchoolTeacherMember
import com.example.data.model.SchoolWorkspace
import com.example.data.model.SmartNotificationItem
import com.example.data.model.TeacherApprovalStatuses
import com.example.data.model.TeacherProfile
import com.example.data.model.TeacherRoles
import com.example.data.model.WriteVersionGuard
import com.example.data.model.generateShortId
import com.example.data.model.normalizeSchoolId
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

data class OneTimePinCheckResult(
    val isValid: Boolean = false,
    val isExpired: Boolean = false,
    val isAlreadyUsed: Boolean = false,
    val isPending: Boolean = false,
    val remainingSeconds: Long = 0L,
    val serverOffsetMs: Long = 0L,
    val errorMessageBn: String = "",
    val request: MasterSchoolRequestRecord? = null
)

data class IssuedMasterPinPayload(
    val request: MasterSchoolRequestRecord,
    val plainOneTimePin: String,
    val expiresAtMs: Long
)

/**
 * Control-Plane service for:
 * - New School Requests (no self-creation bypass)
 * - Master Admin 5-minute single-use PIN issuance & burn
 * - School Admin Forgot/Reset PIN routing with cooldown & 24h cap
 * - Control-Plane vs Data-Plane separation (zero other-school academic data exposed)
 * - Master School (139783) immutability & non-master demo school Soft-Archive / Purge
 */
class MasterControlPlaneService(
    private val db: FirebaseFirestore,
    private val isOnlineProvider: () -> Boolean
) {
    private val requestsCol = db.collection("masterSchoolRequests")
    private val registryCol = db.collection("masterSchoolRegistry")
    private val probesCol = db.collection("serverClockProbes")

    private fun schoolDoc(schoolId: String): DocumentReference =
        db.collection("schools").document(normalizeSchoolId(schoolId))

    private suspend fun <T> Task<T>.awaitControlPlane(): T? {
        val timeoutMs = if (isOnlineProvider()) 5000L else 250L
        return withTimeoutOrNull(timeoutMs) { await() }
    }

    private suspend fun getDocServerFirst(ref: DocumentReference): DocumentSnapshot? {
        if (isOnlineProvider()) {
            val serverSnap = withTimeoutOrNull(3500L) {
                runCatching { ref.get(Source.SERVER).await() }.getOrNull()
            }
            if (serverSnap != null) return serverSnap
        }
        return withTimeoutOrNull(1500L) {
            runCatching { ref.get(Source.CACHE).await() }.getOrNull()
        } ?: withTimeoutOrNull(2000L) {
            runCatching { ref.get().await() }.getOrNull()
        }
    }

    suspend fun syncServerTimeOffsetMs(): Long {
        if (!isOnlineProvider()) return 0L
        return runCatching {
            val probeId = generateShortId("clk")
            val ref = probesCol.document(probeId)
            withTimeoutOrNull(3500L) {
                ref.set(mapOf("ts" to FieldValue.serverTimestamp())).await()
                val snap = ref.get(Source.SERVER).await()
                val serverTsMs = snap.getTimestamp("ts")?.toDate()?.time ?: 0L
                runCatching { ref.delete() }
                if (serverTsMs > 0L) {
                    com.example.data.model.ServerClockHelper.computeOffsetMs(
                        serverTimestampMs = serverTsMs,
                        localNowMs = System.currentTimeMillis()
                    )
                } else 0L
            } ?: 0L
        }.getOrDefault(0L)
    }

    fun observeMasterSchoolRequests(): Flow<List<MasterSchoolRequestRecord>> =
        requestsCol
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    FirestoreSafeParser.parseMasterSchoolRequest(doc)
                }.filter { !SchoolDefaults.isMasterSchool(it.schoolId) }
                    .sortedByDescending { maxOf(it.lastRequestedAtMs, it.updatedAtMs) }
            }
            .flowOn(Dispatchers.Default)
            .catch { emit(emptyList()) }

    fun observeManagedSchools(): Flow<List<ManagedSchoolRegistryEntry>> =
        registryCol
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    FirestoreSafeParser.parseManagedSchoolRegistry(doc)
                }.sortedWith(
                    compareByDescending<ManagedSchoolRegistryEntry> { it.isProtectedMaster() }
                        .thenByDescending { it.updatedAtMs }
                        .thenBy { it.schoolName.lowercase() }
                ).distinctBy { normalizeSchoolId(it.schoolId) }
            }
            .flowOn(Dispatchers.Default)
            .catch { emit(emptyList()) }

    fun observeMasterSchoolRequest(requestId: String): Flow<MasterSchoolRequestRecord?> =
        requestsCol.document(requestId)
            .snapshots()
            .map { doc -> FirestoreSafeParser.parseMasterSchoolRequest(doc) }
            .flowOn(Dispatchers.Default)
            .catch { emit(null) }

    suspend fun ensureMasterSchoolRegistrySeeded(workspace: SchoolWorkspace?) {
        if (!isOnlineProvider()) return
        val ws = workspace ?: return
        if (!SchoolDefaults.isMasterSchool(ws.schoolId)) return
        runCatching {
            val regRef = registryCol.document(SchoolDefaults.SCHOOL_CODE)
            val snap = getDocServerFirst(regRef)
            if (snap == null || !snap.exists()) {
                val entry = ManagedSchoolRegistryEntry(
                    schoolId = SchoolDefaults.SCHOOL_CODE,
                    displaySchoolCode = ws.effectiveDisplaySchoolCode(),
                    schoolName = ws.schoolName.ifBlank { SchoolDefaults.SCHOOL_NAME_BN },
                    emisCode = ws.effectiveEmisCode(),
                    upazilaDistrict = ws.upazilaDistrict,
                    adminName = ws.adminName,
                    adminPhone = ws.teachers.firstOrNull {
                        it.role.equals(TeacherRoles.ADMIN, ignoreCase = true)
                    }?.phoneNumber.orEmpty(),
                    schoolStatus = SchoolStatusValues.ACTIVE,
                    isMasterSchool = true,
                    archivedAtMs = 0L,
                    statusUpdatedBy = ws.adminName.ifBlank { "Master Admin" }
                )
                regRef.set(entry.toRegistryMap(isCreate = true), SetOptions.merge()).awaitControlPlane()
            }
        }
    }

    suspend fun syncRegistryMetadataFromWorkspace(ws: SchoolWorkspace) {
        if (!isOnlineProvider()) return
        val cleanId = normalizeSchoolId(ws.schoolId)
        if (cleanId.length < 2) return
        runCatching {
            val regRef = registryCol.document(cleanId)
            val snap = getDocServerFirst(regRef)
            val isMaster = SchoolDefaults.isMasterSchool(cleanId)
            val existingStatus = snap?.let { FirestoreSafeParser.parseManagedSchoolRegistry(it)?.normalizedStatus() }
                ?: ws.normalizedSchoolStatus()
            val entry = ManagedSchoolRegistryEntry(
                schoolId = cleanId,
                displaySchoolCode = ws.effectiveDisplaySchoolCode(),
                schoolName = ws.schoolName.ifBlank { cleanId },
                emisCode = ws.emisCode,
                upazilaDistrict = ws.upazilaDistrict,
                adminName = ws.adminName,
                adminPhone = ws.teachers.firstOrNull {
                    it.role.equals(TeacherRoles.ADMIN, ignoreCase = true)
                }?.phoneNumber.orEmpty(),
                schoolStatus = if (isMaster) SchoolStatusValues.ACTIVE else existingStatus,
                isMasterSchool = isMaster,
                archivedAtMs = if (isMaster) 0L else (snap?.getLong("archivedAtMs") ?: 0L),
                statusUpdatedBy = snap?.getString("statusUpdatedBy").orEmpty()
            )
            regRef.set(entry.toRegistryMap(isCreate = snap == null || !snap.exists()), SetOptions.merge())
                .awaitControlPlane()
        }
    }

    /**
     * Metadata-only Control-Plane lookup: reads ONLY root /schools/{schoolId} (zero students/marks/attendance)
     * and upserts basic school identity into masterSchoolRegistry so pre-existing schools appear in Master Admin.
     */
    suspend fun syncExistingSchoolMetadataById(rawSchoolId: String): Result<ManagedSchoolRegistryEntry> {
        val cleanId = normalizeSchoolId(rawSchoolId)
        return try {
            require(cleanId.length >= 2) { "সঠিক স্কুল আইডি লিখুন।" }
            if (!isOnlineProvider()) {
                return Result.failure(IllegalStateException("স্কুল তালিকা সিঙ্ক করতে ইন্টারনেট সংযোগ প্রয়োজন।"))
            }
            val wsSnap = getDocServerFirst(schoolDoc(cleanId))
                ?: return Result.failure(IllegalStateException("স্কুল '$cleanId' যাচাই করা যায়নি।"))
            if (!wsSnap.exists()) {
                return Result.failure(IllegalArgumentException("'$cleanId' আইডির কোনো স্কুল পাওয়া যায়নি।"))
            }
            val ws = FirestoreSafeParser.parseSchoolWorkspace(wsSnap)
                ?: return Result.failure(IllegalStateException("স্কুল '$cleanId' এর তথ্য পড়া যায়নি।"))
            val regRef = registryCol.document(cleanId)
            val existingSnap = getDocServerFirst(regRef)
            val existingReg = existingSnap?.let { FirestoreSafeParser.parseManagedSchoolRegistry(it) }
            val isMaster = SchoolDefaults.isMasterSchool(cleanId)
            val entry = ManagedSchoolRegistryEntry(
                schoolId = cleanId,
                displaySchoolCode = ws.effectiveDisplaySchoolCode().ifBlank { cleanId },
                schoolName = ws.schoolName.ifBlank { existingReg?.schoolName.orEmpty() }.ifBlank { cleanId },
                emisCode = ws.emisCode.ifBlank { existingReg?.emisCode.orEmpty() },
                upazilaDistrict = ws.upazilaDistrict.ifBlank { existingReg?.upazilaDistrict.orEmpty() },
                adminName = ws.adminName.ifBlank { existingReg?.adminName.orEmpty() },
                adminPhone = ws.teachers.firstOrNull {
                    it.role.equals(TeacherRoles.ADMIN, ignoreCase = true) && it.phoneNumber.isNotBlank()
                }?.phoneNumber.orEmpty().ifBlank { existingReg?.adminPhone.orEmpty() },
                schoolStatus = if (isMaster) SchoolStatusValues.ACTIVE else (existingReg?.normalizedStatus() ?: ws.normalizedSchoolStatus()),
                isMasterSchool = isMaster,
                archivedAtMs = if (isMaster) 0L else (existingReg?.archivedAtMs ?: 0L),
                statusUpdatedBy = existingReg?.statusUpdatedBy.orEmpty()
            )
            regRef.set(entry.toRegistryMap(isCreate = existingSnap == null || !existingSnap.exists()), SetOptions.merge())
                .awaitControlPlane()
            Result.success(entry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncKnownSchoolsMetadataToRegistry(schoolIds: List<String>): Int {
        if (!isOnlineProvider()) return 0
        var synced = 0
        val discoveredIds = LinkedHashSet<String>()
        schoolIds.forEach { raw ->
            val clean = normalizeSchoolId(raw)
            if (clean.length >= 2) discoveredIds.add(clean)
        }
        // Shallow root /schools metadata list ONLY — Firestore queries never descend into students/marks subcollections
        val rootSchoolsSnap = runCatching {
            db.collection("schools").get().awaitControlPlane()
        }.getOrNull()
        rootSchoolsSnap?.documents?.forEach { doc ->
            val clean = normalizeSchoolId(doc.id)
            if (clean.length >= 2) discoveredIds.add(clean)
        }
        discoveredIds
            .take(100)
            .forEach { code ->
                if (syncExistingSchoolMetadataById(code).isSuccess) {
                    synced++
                }
            }
        return synced
    }

    /**
     * Master Admin Control-Plane modify for any NON-MASTER school ONLY:
     * updates metadata (schoolName, schoolStatus [ACTIVE/DEMO/SUSPENDED/SOFT_ARCHIVED],
     * emisCode, upazilaDistrict, adminName, adminPhone) without touching students/marks/attendance.
     */
    suspend fun updateManagedSchoolMetadata(
        targetSchoolId: String,
        schoolName: String,
        schoolStatus: String,
        emisCode: String,
        upazilaDistrict: String,
        adminName: String,
        adminPhone: String,
        actorName: String
    ): Result<ManagedSchoolRegistryEntry> {
        val cleanId = normalizeSchoolId(targetSchoolId)
        val cleanStatus = SchoolStatusValues.normalize(schoolStatus)
        val cleanName = schoolName.trim()
        val cleanAdminName = adminName.trim()
        val normPhone = TeacherProfile.normalizePhone(adminPhone)
        return try {
            if (SchoolDefaults.isMasterSchool(cleanId)) {
                return Result.failure(
                    IllegalStateException("মাস্টার স্কুল (139783) সম্পূর্ণ লকড — পরিবর্তন বা ডিলিট করা যাবে না।")
                )
            }
            require(cleanId.length >= 2) { "সঠিক স্কুল আইডি নির্বাচন করুন।" }
            require(cleanName.isNotBlank()) { "স্কুলের নাম খালি রাখা যাবে না।" }
            if (cleanStatus == SchoolStatusValues.PURGED) {
                return Result.failure(IllegalArgumentException("স্থায়ী ডিলিট করতে ৩-ধাপের ডিলিট বাটন ব্যবহার করুন।"))
            }
            if (!isOnlineProvider()) {
                return Result.failure(IllegalStateException("স্কুলের তথ্য আপডেট করতে ইন্টারনেট সংযোগ প্রয়োজন।"))
            }
            SchoolDefaults.validateNonMasterIdentity(
                schoolId = cleanId,
                displayCode = cleanId,
                emisCode = emisCode
            )?.let { msg ->
                return Result.failure(IllegalArgumentException(msg))
            }
            val cleanEmisDigits = SchoolDefaults.normalizeEmisDigits(emisCode)
            if (cleanEmisDigits.isNotBlank()) {
                val allRegs = runCatching { registryCol.get().await() }.getOrNull()
                val dupId = allRegs?.documents
                    ?.mapNotNull { FirestoreSafeParser.parseManagedSchoolRegistry(it) }
                    ?.firstOrNull { entry ->
                        normalizeSchoolId(entry.schoolId) != cleanId &&
                            SchoolDefaults.normalizeEmisDigits(entry.emisCode) == cleanEmisDigits
                    }?.schoolId
                if (dupId != null) {
                    return Result.failure(
                        IllegalStateException("এই EMIS নম্বরটি ইতোমধ্যে '$dupId' স্কুলের জন্য নিবন্ধিত রয়েছে।")
                    )
                }
            }

            val regRef = registryCol.document(cleanId)
            val schoolRef = schoolDoc(cleanId)
            val regSnap = getDocServerFirst(regRef)
            val wsSnap = getDocServerFirst(schoolRef)
            val existingReg = regSnap?.let { FirestoreSafeParser.parseManagedSchoolRegistry(it) }
            val ws = wsSnap?.let { FirestoreSafeParser.parseSchoolWorkspace(it) }

            val effectiveAdminName = cleanAdminName.ifBlank { existingReg?.adminName.orEmpty() }.ifBlank { ws?.adminName.orEmpty() }
            val effectiveAdminPhone = if (adminPhone.isNotBlank()) normPhone else {
                existingReg?.adminPhone.orEmpty().ifBlank {
                    ws?.teachers?.firstOrNull { it.role.equals(TeacherRoles.ADMIN, ignoreCase = true) }?.phoneNumber.orEmpty()
                }
            }
            val archivedAt = if (cleanStatus == SchoolStatusValues.SOFT_ARCHIVED) {
                existingReg?.archivedAtMs?.takeIf { it > 0L } ?: System.currentTimeMillis()
            } else 0L

            val updatedEntry = ManagedSchoolRegistryEntry(
                schoolId = cleanId,
                displaySchoolCode = existingReg?.displaySchoolCode?.ifBlank { cleanId } ?: cleanId,
                schoolName = cleanName.take(150),
                emisCode = emisCode.trim().take(40),
                upazilaDistrict = upazilaDistrict.trim().take(120),
                adminName = effectiveAdminName.take(120),
                adminPhone = effectiveAdminPhone.take(30),
                schoolStatus = cleanStatus,
                isMasterSchool = false,
                archivedAtMs = archivedAt,
                statusUpdatedBy = actorName.trim().ifBlank { "Master Admin" }
            )

            regRef.set(updatedEntry.toRegistryMap(isCreate = existingReg == null), SetOptions.merge()).await()

            if (wsSnap?.exists() == true && ws != null) {
                val updates = mutableMapOf<String, Any>(
                    "schoolName" to updatedEntry.schoolName,
                    "emisCode" to updatedEntry.emisCode,
                    "upazilaDistrict" to updatedEntry.upazilaDistrict,
                    "adminName" to updatedEntry.adminName,
                    "schoolStatus" to cleanStatus,
                    "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                    "updatedByRole" to TeacherRoles.ADMIN,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (effectiveAdminName.isNotBlank() || effectiveAdminPhone.isNotBlank()) {
                    var touchedAdmin = false
                    val patchedTeachers = ws.teachers.map { m ->
                        if (!touchedAdmin && m.role.equals(TeacherRoles.ADMIN, ignoreCase = true)) {
                            touchedAdmin = true
                            m.copy(
                                name = effectiveAdminName.ifBlank { m.name },
                                phoneNumber = effectiveAdminPhone.ifBlank { m.phoneNumber }
                            )
                        } else m
                    }
                    if (touchedAdmin) {
                        updates["teachers"] = patchedTeachers.map { it.toMap() }
                        updates["teachersPanelVersion"] = ws.teachersPanelVersion + 1L
                    }
                }
                schoolRef.update(updates).await()
            }

            Result.success(updatedEntry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Allows Master Admin to issue a 5-min single-use Admin PIN directly from a non-master directory row.
     * Hard-blocks Master School (139783) and preserves server-timestamp TTL + single-use burn.
     */
    suspend fun issueMasterOneTimePinForSchool(
        entry: ManagedSchoolRegistryEntry,
        issuedByName: String
    ): Result<IssuedMasterPinPayload> {
        val cleanId = normalizeSchoolId(entry.schoolId)
        return try {
            if (SchoolDefaults.isMasterSchool(cleanId)) {
                return Result.failure(
                    IllegalStateException("মাস্টার স্কুল (139783) সম্পূর্ণ সুরক্ষিত (LOCKED) — এখান থেকে রিসেট পিন ইস্যু নিষিদ্ধ।")
                )
            }
            require(cleanId.length >= 2) { "সঠিক স্কুল আইডি নির্বাচন করুন।" }
            if (!isOnlineProvider()) {
                return Result.failure(IllegalStateException("৫-মিনিটের পিন ইস্যু করতে ইন্টারনেট সংযোগ প্রয়োজন।"))
            }

            // Reuse any existing pending/issued request for this school first
            val existingReqsSnap = requestsCol.whereEqualTo("schoolId", cleanId).get().awaitControlPlane()
            val reusable = existingReqsSnap?.documents
                ?.mapNotNull { FirestoreSafeParser.parseMasterSchoolRequest(it) }
                ?.firstOrNull {
                    MasterRequestStatuses.normalize(it.status) in setOf(
                        MasterRequestStatuses.PENDING,
                        MasterRequestStatuses.PIN_ISSUED,
                        MasterRequestStatuses.REJECTED
                    )
                }
            if (reusable != null) {
                return issueMasterOneTimePin(reusable.requestId, issuedByName)
            }

            // Otherwise resolve admin phone from registry or root school metadata doc
            var normPhone = TeacherProfile.normalizePhone(entry.adminPhone)
            var schoolName = entry.schoolName
            var emisCode = entry.emisCode
            var upazila = entry.upazilaDistrict
            var adminName = entry.adminName
            if (PinSecurityHelper.canonicalPhoneDigits(normPhone).length < 10) {
                val wsSnap = getDocServerFirst(schoolDoc(cleanId))
                val ws = wsSnap?.let { FirestoreSafeParser.parseSchoolWorkspace(it) }
                if (ws != null) {
                    normPhone = ws.teachers.firstOrNull {
                        it.role.equals(TeacherRoles.ADMIN, ignoreCase = true) && it.phoneNumber.isNotBlank()
                    }?.phoneNumber.orEmpty()
                    schoolName = schoolName.ifBlank { ws.schoolName }
                    emisCode = emisCode.ifBlank { ws.emisCode }
                    upazila = upazila.ifBlank { ws.upazilaDistrict }
                    adminName = adminName.ifBlank { ws.adminName }
                }
            }
            val digits = PinSecurityHelper.canonicalPhoneDigits(normPhone)
            require(digits.length >= 10) { "এই স্কুলের অ্যাডমিন মোবাইল নম্বর পাওয়া যায়নি।" }

            val serverOffsetMs = syncServerTimeOffsetMs()
            val serverNowMs = com.example.data.model.ServerClockHelper.syncedNowMs(serverOffsetMs)
            val reqId = MasterSchoolRequestRecord.adminResetRequestId(cleanId, normPhone)
            val reqRef = requestsCol.document(reqId)
            val reqSnap = getDocServerFirst(reqRef)

            val pendingPayload = buildMap<String, Any> {
                put("requestId", reqId)
                put("requestType", MasterRequestTypes.ADMIN_PIN_RESET)
                put("schoolId", cleanId.take(32))
                put("schoolName", schoolName.ifBlank { cleanId }.take(150))
                put("emisCode", emisCode.take(40))
                put("upazilaDistrict", upazila.take(120))
                put("adminName", adminName.ifBlank { "Admin" }.take(120))
                put("adminPhone", normPhone.take(30))
                put("normalizedDigits", digits.take(24))
                put("status", MasterRequestStatuses.PENDING)
                put("oneTimePinHash", "")
                put("oneTimePinUsed", false)
                put("pinExpiresAtMs", 0L)
                put("issuedByName", "")
                put("requestedAt", FieldValue.serverTimestamp())
                put("lastRequestedAtMs", serverNowMs)
                put("resetCount24h", 1)
                put("windowStartMs", serverNowMs)
                put("appVersion", WriteVersionGuard.APP_WRITE_VERSION)
                put("updatedAt", FieldValue.serverTimestamp())
                if (reqSnap == null || !reqSnap.exists()) {
                    put("createdAt", FieldValue.serverTimestamp())
                }
            }
            if (reqSnap?.exists() == true) {
                reqRef.update(pendingPayload).await()
            } else {
                reqRef.set(pendingPayload).await()
            }
            issueMasterOneTimePin(reqId, issuedByName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun notifyMasterAdmin(
        category: String,
        titleBn: String,
        titleEn: String,
        bodyBn: String,
        bodyEn: String
    ) {
        runCatching {
            val nowMs = System.currentTimeMillis()
            val notifRef = schoolDoc(SchoolDefaults.SCHOOL_CODE)
                .collection("notifications")
                .document(generateShortId("mc"))
            val item = SmartNotificationItem(
                schoolId = SchoolDefaults.SCHOOL_CODE,
                recipientRole = NotificationRecipientRoles.ADMIN,
                category = category,
                titleBn = titleBn,
                titleEn = titleEn,
                bodyBn = bodyBn,
                bodyEn = bodyEn,
                createdAtMs = nowMs,
                appUpdatedAtMs = nowMs
            )
            notifRef.set(item.toCreateMap(SchoolDefaults.SCHOOL_CODE)).awaitControlPlane()
        }
    }

    suspend fun submitNewSchoolRequest(
        rawSchoolId: String,
        schoolName: String,
        emisCode: String,
        upazilaDistrict: String,
        adminName: String,
        adminPhone: String
    ): Result<MasterSchoolRequestRecord> {
        val cleanId = normalizeSchoolId(rawSchoolId)
        val cleanName = schoolName.trim()
        val cleanAdmin = adminName.trim()
        val normPhone = TeacherProfile.normalizePhone(adminPhone)
        val digits = PinSecurityHelper.canonicalPhoneDigits(adminPhone)
        return try {
            require(cleanId.length >= 2) { "স্কুল আইডি (School ID) কমপক্ষে ২ অক্ষরের হতে হবে।" }
            if (SchoolDefaults.isMasterSchool(cleanId)) {
                return Result.failure(
                    IllegalStateException("মাস্টার স্কুল কোড (${SchoolDefaults.SCHOOL_CODE}) সংরক্ষিত। অন্য একটি ইউনিক স্কুল কোড লিখুন।")
                )
            }
            if (SchoolDefaults.isLegacyDummySchoolId(cleanId)) {
                return Result.failure(
                    IllegalStateException("'${SchoolDefaults.LEGACY_DUMMY_SCHOOL_ID}' কোডটি বিদ্যমান ডেমো স্কুলের জন্য সংরক্ষিত — অন্য একটি সরকারি স্কুল আইডি লিখুন।")
                )
            }
            SchoolDefaults.validateNonMasterIdentity(
                schoolId = cleanId,
                displayCode = cleanId,
                emisCode = emisCode,
                requireNonEmptyEmis = true
            )?.let { msg ->
                return Result.failure(IllegalArgumentException(msg))
            }
            val cleanEmisDigitsReq = SchoolDefaults.normalizeEmisDigits(emisCode)
            val existingRegsForReq = runCatching { registryCol.get().await() }.getOrNull()
            val dupEmisOwner = existingRegsForReq?.documents
                ?.mapNotNull { FirestoreSafeParser.parseManagedSchoolRegistry(it) }
                ?.firstOrNull { entry ->
                    normalizeSchoolId(entry.schoolId) != cleanId &&
                        SchoolDefaults.normalizeEmisDigits(entry.emisCode) == cleanEmisDigitsReq
                }?.schoolId
            if (dupEmisOwner != null) {
                return Result.failure(
                    IllegalStateException("এই EMIS নম্বরটি ইতোমধ্যে '$dupEmisOwner' স্কুলের জন্য নিবন্ধিত রয়েছে।")
                )
            }
            require(cleanName.isNotBlank()) { "স্কুলের নাম লিখুন।" }
            require(cleanAdmin.isNotBlank()) { "স্কুল অ্যাডমিন / প্রধান শিক্ষকের নাম লিখুন।" }
            require(digits.length >= 10) { "অ্যাডমিনের সঠিক ১১ ডিজিটের মোবাইল নম্বর লিখুন।" }

            if (!isOnlineProvider()) {
                return Result.failure(
                    IllegalStateException("নতুন স্কুলের অনুরোধ পাঠাতে ইন্টারনেট সংযোগ প্রয়োজন।")
                )
            }

            val existingSchool = getDocServerFirst(schoolDoc(cleanId))
            if (existingSchool?.exists() == true) {
                return Result.failure(
                    IllegalStateException("'$cleanId' আইডির স্কুলটি ইতোমধ্যে চালু রয়েছে। 'লগইন / অ্যাকাউন্ট আবেদন' ট্যাব থেকে প্রবেশ করুন।")
                )
            }

            val reqId = MasterSchoolRequestRecord.newSchoolRequestId(cleanId)
            val reqRef = requestsCol.document(reqId)
            val existingSnap = getDocServerFirst(reqRef)
            val existing = existingSnap?.let { FirestoreSafeParser.parseMasterSchoolRequest(it) }
            if (existing != null && MasterRequestStatuses.normalize(existing.status) == MasterRequestStatuses.ACTIVATED) {
                return Result.failure(
                    IllegalStateException("'$cleanId' আইডির সক্রিয়করণ পিন ইতোমধ্যে ব্যবহৃত হয়েছে।")
                )
            }

            val serverOffsetMs = syncServerTimeOffsetMs()
            val serverNowMs = com.example.data.model.ServerClockHelper.syncedNowMs(serverOffsetMs)

            val payload = buildMap<String, Any> {
                put("requestId", reqId)
                put("requestType", MasterRequestTypes.NEW_SCHOOL)
                put("schoolId", cleanId.take(32))
                put("schoolName", cleanName.take(150))
                put("emisCode", emisCode.trim().take(40))
                put("upazilaDistrict", upazilaDistrict.trim().take(120))
                put("adminName", cleanAdmin.take(120))
                put("adminPhone", normPhone.take(30))
                put("normalizedDigits", digits.take(24))
                put("status", MasterRequestStatuses.PENDING_APPROVAL)
                put("oneTimePinHash", "")
                put("oneTimePinUsed", false)
                put("pinExpiresAtMs", 0L)
                put("issuedByName", "")
                put("requestedAt", FieldValue.serverTimestamp())
                put("lastRequestedAtMs", serverNowMs)
                put("resetCount24h", 0)
                put("windowStartMs", serverNowMs)
                put("appVersion", WriteVersionGuard.APP_WRITE_VERSION)
                put("updatedAt", FieldValue.serverTimestamp())
                if (existing == null) {
                    put("createdAt", FieldValue.serverTimestamp())
                }
            }

            if (existingSnap?.exists() == true) {
                reqRef.update(payload).await()
            } else {
                reqRef.set(payload).await()
            }

            notifyMasterAdmin(
                category = NotificationCategories.MASTER_CONTROL,
                titleBn = "নতুন স্কুল অনুমোদনের আবেদন",
                titleEn = "New School Approval Request",
                bodyBn = "$cleanName (কোড: $cleanId${if (emisCode.isNotBlank()) " • EMIS: ${emisCode.trim()}" else ""}) — অ্যাডমিন: $cleanAdmin ($normPhone)। মাস্টার কন্ট্রোল থেকে ৫-মিনিটের পিন ইস্যু করুন।",
                bodyEn = "$cleanName (ID: $cleanId) requested by $cleanAdmin ($normPhone). Issue a 5-min activation PIN from Master Control."
            )

            Result.success(
                MasterSchoolRequestRecord(
                    requestId = reqId,
                    requestType = MasterRequestTypes.NEW_SCHOOL,
                    schoolId = cleanId,
                    schoolName = cleanName,
                    emisCode = emisCode.trim(),
                    upazilaDistrict = upazilaDistrict.trim(),
                    adminName = cleanAdmin,
                    adminPhone = normPhone,
                    normalizedDigits = digits,
                    status = MasterRequestStatuses.PENDING_APPROVAL,
                    oneTimePinUsed = false,
                    lastRequestedAtMs = serverNowMs,
                    windowStartMs = serverNowMs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun submitAdminPinResetRequest(
        rawSchoolId: String,
        rawPhone: String,
        adminNameHint: String = ""
    ): Result<MasterSchoolRequestRecord> {
        val cleanId = normalizeSchoolId(rawSchoolId)
        val normPhone = TeacherProfile.normalizePhone(rawPhone)
        val digits = PinSecurityHelper.canonicalPhoneDigits(rawPhone)
        return try {
            require(cleanId.length >= 2) { "সঠিক স্কুল আইডি (School ID) লিখুন।" }
            if (SchoolDefaults.isMasterSchool(cleanId)) {
                return Result.failure(
                    IllegalStateException("মাস্টার স্কুল (${SchoolDefaults.SCHOOL_CODE}) সুরক্ষিত — বাইরের পাসওয়ার্ড রিসেট অনুমোদিত নয়।")
                )
            }
            require(digits.length >= 10) { "অ্যাডমিনের সঠিক ১১ ডিজিটের মোবাইল নম্বর লিখুন।" }

            if (!isOnlineProvider()) {
                return Result.failure(
                    IllegalStateException("পাসওয়ার্ড রিসেট অনুরোধ পাঠাতে ইন্টারনেট সংযোগ প্রয়োজন।")
                )
            }

            val wsSnap = getDocServerFirst(schoolDoc(cleanId))
            if (wsSnap == null || !wsSnap.exists()) {
                return Result.failure(
                    IllegalArgumentException("'$cleanId' আইডির কোনো স্কুল পাওয়া যায়নি।")
                )
            }
            val ws = FirestoreSafeParser.parseSchoolWorkspace(wsSnap)
                ?: return Result.failure(
                    IllegalArgumentException("'$cleanId' স্কুলের তথ্য সঠিকভাবে পড়া যায়নি।")
                )
            if (ws.normalizedSchoolStatus() in setOf(SchoolStatusValues.SOFT_ARCHIVED, SchoolStatusValues.PURGED)) {
                return Result.failure(
                    IllegalStateException("এই স্কুল ওয়ার্কস্পেসটি আর্কাইভ বা বন্ধ রয়েছে। মাস্টার অ্যাডমিনের সাথে যোগাযোগ করুন।")
                )
            }

            val matchingAdmin = ws.teachers.firstOrNull { member ->
                member.role.equals(TeacherRoles.ADMIN, ignoreCase = true) &&
                    member.phoneNumber.isNotBlank() &&
                    PinSecurityHelper.phonesEquivalent(member.phoneNumber, normPhone)
            }
            if (matchingAdmin == null) {
                return Result.failure(
                    IllegalStateException("এই মোবাইল নম্বরটি ($normPhone) '$cleanId' স্কুলের অ্যাডমিন হিসেবে নিবন্ধিত নয়।")
                )
            }

            val serverOffsetMs = syncServerTimeOffsetMs()
            val serverNowMs = com.example.data.model.ServerClockHelper.syncedNowMs(serverOffsetMs)

            val reqId = MasterSchoolRequestRecord.adminResetRequestId(cleanId, normPhone)
            val reqRef = requestsCol.document(reqId)
            val existingSnap = getDocServerFirst(reqRef)
            val existing = existingSnap?.let { FirestoreSafeParser.parseMasterSchoolRequest(it) }

            when (val cooldown = AdminResetCooldownPolicy.evaluate(existing, serverNowMs)) {
                is AdminResetCooldownResult.Blocked -> {
                    return Result.failure(IllegalStateException(cooldown.reasonBn))
                }
                is AdminResetCooldownResult.Allowed -> {
                    val effectiveAdminName = matchingAdmin.effectiveDisplayName()
                        .ifBlank { adminNameHint.trim() }
                        .ifBlank { ws.adminName }
                    val payload = buildMap<String, Any> {
                        put("requestId", reqId)
                        put("requestType", MasterRequestTypes.ADMIN_PIN_RESET)
                        put("schoolId", cleanId.take(32))
                        put("schoolName", ws.schoolName.ifBlank { cleanId }.take(150))
                        put("emisCode", ws.emisCode.take(40))
                        put("upazilaDistrict", ws.upazilaDistrict.take(120))
                        put("adminName", effectiveAdminName.take(120))
                        put("adminPhone", normPhone.take(30))
                        put("normalizedDigits", digits.take(24))
                        put("status", MasterRequestStatuses.PENDING)
                        put("oneTimePinHash", "")
                        put("oneTimePinUsed", false)
                        put("pinExpiresAtMs", 0L)
                        put("issuedByName", "")
                        put("requestedAt", FieldValue.serverTimestamp())
                        put("lastRequestedAtMs", serverNowMs)
                        put("resetCount24h", cooldown.nextResetCount24h)
                        put("windowStartMs", cooldown.nextWindowStartMs)
                        put("appVersion", WriteVersionGuard.APP_WRITE_VERSION)
                        put("updatedAt", FieldValue.serverTimestamp())
                        if (existing == null) {
                            put("createdAt", FieldValue.serverTimestamp())
                        }
                    }

                    if (existingSnap?.exists() == true) {
                        reqRef.update(payload).await()
                    } else {
                        reqRef.set(payload).await()
                    }

                    notifyMasterAdmin(
                        category = NotificationCategories.MASTER_CONTROL,
                        titleBn = "স্কুল অ্যাডমিন পিন/পাসওয়ার্ড রিসেট আবেদন",
                        titleEn = "School Admin PIN Reset Request",
                        bodyBn = "${ws.schoolName.ifBlank { cleanId }} (কোড: $cleanId) — অ্যাডমিন: $effectiveAdminName ($normPhone) নতুন ৫-মিনিটের রিসেট পিন চেয়েছেন।",
                        bodyEn = "Admin $effectiveAdminName ($normPhone) of ${ws.schoolName.ifBlank { cleanId }} ($cleanId) requested a 5-min reset PIN."
                    )

                    return Result.success(
                        MasterSchoolRequestRecord(
                            requestId = reqId,
                            requestType = MasterRequestTypes.ADMIN_PIN_RESET,
                            schoolId = cleanId,
                            schoolName = ws.schoolName,
                            emisCode = ws.emisCode,
                            upazilaDistrict = ws.upazilaDistrict,
                            adminName = effectiveAdminName,
                            adminPhone = normPhone,
                            normalizedDigits = digits,
                            status = MasterRequestStatuses.PENDING,
                            oneTimePinUsed = false,
                            lastRequestedAtMs = serverNowMs,
                            resetCount24h = cooldown.nextResetCount24h,
                            windowStartMs = cooldown.nextWindowStartMs
                        )
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun issueMasterOneTimePin(
        requestId: String,
        issuedByName: String
    ): Result<IssuedMasterPinPayload> {
        return try {
            require(requestId.isNotBlank()) { "অনুরোধ আইডি সঠিক নয়।" }
            if (!isOnlineProvider()) {
                return Result.failure(IllegalStateException("১-বারের পিন ইস্যু করতে ইন্টারনেট সংযোগ প্রয়োজন।"))
            }

            val reqRef = requestsCol.document(requestId)
            val snap = getDocServerFirst(reqRef)
                ?: return Result.failure(IllegalStateException("অনুরোধটি খুঁজে পাওয়া যায়নি।"))
            val req = FirestoreSafeParser.parseMasterSchoolRequest(snap)
                ?: return Result.failure(IllegalStateException("অনুরোধের তথ্য পড়া যায়নি।"))

            if (SchoolDefaults.isMasterSchool(req.schoolId)) {
                return Result.failure(IllegalStateException("মাস্টার স্কুল (139783) সুরক্ষিত।"))
            }
            if (MasterRequestStatuses.normalize(req.status) == MasterRequestStatuses.ACTIVATED) {
                return Result.failure(IllegalStateException("এই অনুরোধটি ইতোমধ্যে সক্রিয় ও ব্যবহৃত হয়ে গেছে।"))
            }

            val serverOffsetMs = syncServerTimeOffsetMs()
            val serverNowMs = com.example.data.model.ServerClockHelper.syncedNowMs(serverOffsetMs)
            val expiresAtMs = serverNowMs + com.example.data.model.ServerClockHelper.PIN_TTL_MS

            val plainPin = MasterPinOtpGenerator.generateOneTime6DigitPin()
            val pinHash = TeacherProfile.hashPassword(plainPin)
            val cleanIssuer = issuedByName.trim().ifBlank { "Master Admin" }.take(120)

            reqRef.update(
                mapOf(
                    "status" to MasterRequestStatuses.PIN_ISSUED,
                    "oneTimePinHash" to pinHash,
                    "oneTimePinUsed" to false,
                    "pinIssuedAt" to FieldValue.serverTimestamp(),
                    "pinExpiresAtMs" to expiresAtMs,
                    "issuedByName" to cleanIssuer,
                    "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val updatedSnap = getDocServerFirst(reqRef)
            val updatedReq = updatedSnap?.let { FirestoreSafeParser.parseMasterSchoolRequest(it) }
                ?: req.copy(
                    status = MasterRequestStatuses.PIN_ISSUED,
                    oneTimePinHash = pinHash,
                    oneTimePinUsed = false,
                    pinIssuedAtMs = serverNowMs,
                    pinExpiresAtMs = expiresAtMs,
                    issuedByName = cleanIssuer
                )

            Result.success(
                IssuedMasterPinPayload(
                    request = updatedReq,
                    plainOneTimePin = plainPin,
                    expiresAtMs = expiresAtMs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun approveNewSchoolRequest(
        request: MasterSchoolRequestRecord,
        actorName: String
    ): Result<ManagedSchoolRegistryEntry> {
        val cleanId = normalizeSchoolId(request.schoolId)
        val cleanActor = actorName.trim().ifBlank { "Master Admin" }.take(120)
        return try {
            if (SchoolDefaults.isMasterSchool(cleanId)) {
                return Result.failure(
                    IllegalStateException("মাস্টার স্কুল (139783) আগে থেকেই সক্রিয় ও লকড।")
                )
            }
            require(cleanId.length >= 2) { "সঠিক স্কুল আইডি নির্বাচন করুন।" }
            if (MasterRequestTypes.normalize(request.requestType) != MasterRequestTypes.NEW_SCHOOL) {
                return Result.failure(
                    IllegalArgumentException("রিসেট অনুরোধের জন্য '৫-মিঃ পিন ইস্যু করুন' বাটন ব্যবহার করুন।")
                )
            }
            if (!isOnlineProvider()) {
                return Result.failure(IllegalStateException("স্কুল অনুমোদন করতে ইন্টারনেট সংযোগ প্রয়োজন।"))
            }

            val reqRef = requestsCol.document(request.requestId.ifBlank { MasterSchoolRequestRecord.newSchoolRequestId(cleanId) })
            val schoolRef = schoolDoc(cleanId)
            val regRef = registryCol.document(cleanId)
            val nowMs = System.currentTimeMillis()

            val cleanName = request.schoolName.trim().ifBlank { cleanId }.take(150)
            val cleanEmis = request.emisCode.trim().take(40)
            val cleanUpazila = request.upazilaDistrict.trim().take(120)
            val cleanAdminName = request.adminName.trim().ifBlank { "Admin" }.take(120)
            val cleanAdminPhone = TeacherProfile.normalizePhone(request.adminPhone).take(30)

            val workspace = SchoolWorkspace(
                schoolId = cleanId,
                displaySchoolCode = cleanId,
                schoolName = cleanName,
                emisCode = cleanEmis,
                upazilaDistrict = cleanUpazila,
                defaultAcademicYear = 2026L,
                lastAutoRolloverYear = 0L,
                teachersPanelVersion = 1L,
                adminDeviceId = "",
                adminName = cleanAdminName,
                teachers = listOf(
                    SchoolTeacherMember(
                        deviceId = "",
                        name = cleanAdminName,
                        phoneNumber = cleanAdminPhone,
                        passwordHash = "",
                        role = TeacherRoles.ADMIN,
                        joinedAtMs = nowMs,
                        approvalStatus = TeacherApprovalStatuses.APPROVED
                    )
                ),
                examConfigs = ExamDefaults.defaultThreeExams(),
                appVersion = WriteVersionGuard.APP_WRITE_VERSION,
                schoolStatus = SchoolStatusValues.ACTIVE
            )

            val registryEntry = ManagedSchoolRegistryEntry(
                schoolId = cleanId,
                displaySchoolCode = cleanId,
                schoolName = cleanName,
                emisCode = cleanEmis,
                upazilaDistrict = cleanUpazila,
                adminName = cleanAdminName,
                adminPhone = cleanAdminPhone,
                schoolStatus = SchoolStatusValues.ACTIVE,
                isMasterSchool = false,
                archivedAtMs = 0L,
                statusUpdatedBy = cleanActor,
                updatedAtMs = nowMs
            )

            db.runTransaction { tx ->
                // All reads first
                val reqSnap = tx.get(reqRef)
                val schoolSnap = tx.get(schoolRef)
                val regSnap = tx.get(regRef)

                val currentReq = FirestoreSafeParser.parseMasterSchoolRequest(reqSnap)
                    ?: throw IllegalStateException("অনুমোদন অনুরোধটি পাওয়া যায়নি।")
                if (MasterRequestStatuses.isActiveOrActivated(currentReq.status)) {
                    throw IllegalStateException("এই স্কুল অনুরোধটি ইতোমধ্যে অনুমোদিত (active)।")
                }

                // Transition pending_approval -> active
                tx.update(
                    reqRef,
                    mapOf(
                        "status" to MasterRequestStatuses.ACTIVE,
                        "oneTimePinUsed" to true,
                        "oneTimePinHash" to "",
                        "issuedByName" to cleanActor,
                        "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                if (!schoolSnap.exists()) {
                    tx.set(schoolRef, workspace.toCreateMap())
                } else {
                    tx.update(
                        schoolRef,
                        mapOf(
                            "schoolStatus" to SchoolStatusValues.ACTIVE,
                            "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                            "updatedByRole" to TeacherRoles.ADMIN,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.set(regRef, registryEntry.toRegistryMap(isCreate = !regSnap.exists()), SetOptions.merge())
                Unit
            }.await()

            Result.success(registryEntry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun rejectMasterSchoolRequest(requestId: String): Result<Unit> {
        return try {
            require(requestId.isNotBlank())
            requestsCol.document(requestId).update(
                mapOf(
                    "status" to MasterRequestStatuses.REJECTED_STATUS,
                    "oneTimePinHash" to "",
                    "oneTimePinUsed" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitControlPlane()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun verifyOneTimePinStatus(
        requestId: String,
        enteredPin: String
    ): OneTimePinCheckResult {
        val cleanPin = enteredPin.trim()
        if (cleanPin.length < 4) {
            return OneTimePinCheckResult(
                isValid = false,
                errorMessageBn = "মাস্টার অ্যাডমিনের দেওয়া ৬-ডিজিটের ১-বারের পিন লিখুন।"
            )
        }
        return try {
            val snap = getDocServerFirst(requestsCol.document(requestId))
            val req = snap?.let { FirestoreSafeParser.parseMasterSchoolRequest(it) }
                ?: return OneTimePinCheckResult(
                    isValid = false,
                    errorMessageBn = "এই স্কুলের জন্য কোনো অনুরোধ পাওয়া যায়নি। প্রথমে অনুরোধ পাঠান।"
                )

            val serverOffsetMs = syncServerTimeOffsetMs()
            val serverNowMs = com.example.data.model.ServerClockHelper.syncedNowMs(serverOffsetMs)
            val cleanStatus = MasterRequestStatuses.normalize(req.status)

            when {
                req.oneTimePinUsed || cleanStatus == MasterRequestStatuses.ACTIVATED ->
                    OneTimePinCheckResult(
                        isValid = false,
                        isAlreadyUsed = true,
                        serverOffsetMs = serverOffsetMs,
                        errorMessageBn = "এই ১-বারের পিনটি ইতোমধ্যে ব্যবহার হয়ে গেছে। প্রয়োজন হলে নতুন অনুরোধ পাঠান।",
                        request = req
                    )
                cleanStatus == MasterRequestStatuses.REJECTED ->
                    OneTimePinCheckResult(
                        isValid = false,
                        serverOffsetMs = serverOffsetMs,
                        errorMessageBn = "অনুরোধটি বাতিল করা হয়েছে। নতুন করে অনুরোধ পাঠান।",
                        request = req
                    )
                cleanStatus == MasterRequestStatuses.PENDING || req.oneTimePinHash.isBlank() ->
                    OneTimePinCheckResult(
                        isValid = false,
                        isPending = true,
                        serverOffsetMs = serverOffsetMs,
                        errorMessageBn = "মাস্টার অ্যাডমিন এখনও পিন ইস্যু করেননি। অনুমোদনের পর পিন দিন।",
                        request = req
                    )
                req.isPinExpired(serverNowMs) ->
                    OneTimePinCheckResult(
                        isValid = false,
                        isExpired = true,
                        serverOffsetMs = serverOffsetMs,
                        errorMessageBn = "পিনের ৫ মিনিটের মেয়াদ শেষ হয়ে গেছে! আপনার ফর্মের তথ্য সংরক্ষিত আছে — রিসেন্ড করুন।",
                        request = req
                    )
                !TeacherProfile.verifyPassword(cleanPin, req.oneTimePinHash) ->
                    OneTimePinCheckResult(
                        isValid = false,
                        serverOffsetMs = serverOffsetMs,
                        errorMessageBn = "ভুল ১-বারের পিন। মাস্টার অ্যাডমিনের দেওয়া পিনটি যাচাই করে লিখুন।",
                        request = req
                    )
                else ->
                    OneTimePinCheckResult(
                        isValid = true,
                        remainingSeconds = req.remainingPinSeconds(serverNowMs),
                        serverOffsetMs = serverOffsetMs,
                        request = req
                    )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            OneTimePinCheckResult(
                isValid = false,
                errorMessageBn = e.localizedMessage ?: "পিন যাচাই করা যায়নি।"
            )
        }
    }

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
    ): Result<String> {
        val cleanId = normalizeSchoolId(rawSchoolId)
        val cleanName = schoolName.trim()
        val cleanAdmin = adminName.trim()
        val normPhone = TeacherProfile.normalizePhone(adminPhone)
        val cleanPin = oneTimePin.trim()
        val cleanPass = newPassword.trim()
        return try {
            require(cleanId.length >= 2) { "সঠিক স্কুল আইডি লিখুন।" }
            if (SchoolDefaults.isMasterSchool(cleanId)) {
                return Result.failure(IllegalStateException("মাস্টার স্কুল (139783) পুনরায় তৈরি করা যাবে না।"))
            }
            if (SchoolDefaults.isLegacyDummySchoolId(cleanId)) {
                return Result.failure(
                    IllegalStateException("'${SchoolDefaults.LEGACY_DUMMY_SCHOOL_ID}' কোডটি বিদ্যমান ডেমো স্কুলের জন্য সংরক্ষিত — অন্য একটি সরকারি স্কুল আইডি লিখুন।")
                )
            }
            SchoolDefaults.validateNonMasterIdentity(
                schoolId = cleanId,
                displayCode = cleanId,
                emisCode = emisCode,
                requireNonEmptyEmis = true
            )?.let { msg ->
                return Result.failure(IllegalArgumentException(msg))
            }
            require(cleanName.isNotBlank()) { "স্কুলের নাম লিখুন।" }
            require(cleanAdmin.isNotBlank()) { "অ্যাডমিনের নাম লিখুন।" }
            require(PinSecurityHelper.canonicalPhoneDigits(adminPhone).length >= 10) { "সঠিক মোবাইল নম্বর লিখুন।" }
            require(cleanPin.length >= 4) { "৫-মিনিটের ১-বারের পিন লিখুন।" }
            require(cleanPass.length >= 4) { "নিজের পাসওয়ার্ড কমপক্ষে ৪ অক্ষরের দিন।" }
            require(cleanPass == confirmPassword.trim()) { "পাসওয়ার্ড ও কনফার্ম পাসওয়ার্ড মেলেনি।" }

            if (!isOnlineProvider()) {
                return Result.failure(IllegalStateException("স্কুল সক্রিয় করতে ইন্টারনেট সংযোগ প্রয়োজন।"))
            }

            val serverOffsetMs = syncServerTimeOffsetMs()
            val serverNowMs = com.example.data.model.ServerClockHelper.syncedNowMs(serverOffsetMs)

            val reqId = MasterSchoolRequestRecord.newSchoolRequestId(cleanId)
            val reqRef = requestsCol.document(reqId)
            val schoolRef = schoolDoc(cleanId)
            val regRef = registryCol.document(cleanId)
            val adminPinDocId = PinSecurityHelper.accountDocId(PinAccountRoles.TEACHER, normPhone)
            val pinRef = schoolRef.collection("pinAccounts").document(adminPinDocId)

            val newPasswordHash = TeacherProfile.hashPassword(cleanPass)
            val workspace = SchoolWorkspace(
                schoolId = cleanId,
                displaySchoolCode = cleanId,
                schoolName = cleanName,
                emisCode = emisCode.trim(),
                upazilaDistrict = upazilaDistrict.trim(),
                defaultAcademicYear = 2026L,
                lastAutoRolloverYear = 0L,
                teachersPanelVersion = 2L,
                adminDeviceId = deviceId,
                adminName = cleanAdmin,
                teachers = listOf(
                    SchoolTeacherMember(
                        deviceId = deviceId,
                        name = cleanAdmin,
                        phoneNumber = normPhone,
                        passwordHash = newPasswordHash,
                        role = TeacherRoles.ADMIN,
                        joinedAtMs = serverNowMs,
                        approvalStatus = TeacherApprovalStatuses.APPROVED
                    )
                ),
                examConfigs = ExamDefaults.defaultThreeExams(),
                appVersion = WriteVersionGuard.APP_WRITE_VERSION,
                schoolStatus = SchoolStatusValues.ACTIVE
            )

            val primaryAdminPinRecord = PinAccountRecord(
                id = adminPinDocId,
                schoolId = cleanId,
                role = PinAccountRoles.TEACHER,
                isPrimaryAdmin = true,
                fullName = cleanAdmin,
                phoneNumber = normPhone,
                normalizedDigits = PinSecurityHelper.canonicalPhoneDigits(normPhone),
                approvalStatus = TeacherApprovalStatuses.APPROVED,
                requestType = PinRequestTypes.ADMIN_ISSUED,
                pinHash = newPasswordHash,
                vaultPinProtected = "",
                requestedAtMs = serverNowMs,
                reviewedAtMs = serverNowMs,
                issuedAtMs = serverNowMs,
                issuedByName = cleanAdmin,
                sessionVersion = 1L
            )

            val registryEntry = ManagedSchoolRegistryEntry(
                schoolId = cleanId,
                displaySchoolCode = cleanId,
                schoolName = cleanName,
                emisCode = emisCode.trim(),
                upazilaDistrict = upazilaDistrict.trim(),
                adminName = cleanAdmin,
                adminPhone = normPhone,
                schoolStatus = SchoolStatusValues.ACTIVE,
                isMasterSchool = false,
                archivedAtMs = 0L,
                statusUpdatedBy = cleanAdmin
            )

            db.runTransaction { tx ->
                // ALL reads must happen before ANY writes in Firestore transaction
                val reqSnap = tx.get(reqRef)
                val schoolSnap = tx.get(schoolRef)
                val regSnap = tx.get(regRef)

                if (schoolSnap.exists()) {
                    throw IllegalStateException("'$cleanId' স্কুলটি ইতোমধ্যে তৈরি হয়ে গেছে।")
                }
                val req = FirestoreSafeParser.parseMasterSchoolRequest(reqSnap)
                    ?: throw IllegalStateException("অনুমোদন অনুরোধ পাওয়া যায়নি।")

                if (req.oneTimePinUsed || MasterRequestStatuses.normalize(req.status) == MasterRequestStatuses.ACTIVATED) {
                    throw IllegalStateException("এই ১-বারের পিনটি ইতোমধ্যে ব্যবহার হয়ে গেছে (Burned)।")
                }
                if (MasterRequestStatuses.normalize(req.status) != MasterRequestStatuses.PIN_ISSUED || req.oneTimePinHash.isBlank()) {
                    throw IllegalStateException("মাস্টার অ্যাডমিন এখনও পিন ইস্যু করেননি।")
                }
                if (req.isPinExpired(serverNowMs)) {
                    throw IllegalStateException("পিনের ৫ মিনিটের মেয়াদ শেষ হয়ে গেছে! আপনার ফর্মের তথ্য সংরক্ষিত আছে — রিসেন্ড করুন।")
                }
                if (!TeacherProfile.verifyPassword(cleanPin, req.oneTimePinHash)) {
                    throw IllegalArgumentException("ভুল ১-বারের পিন।")
                }

                // Burn PIN immediately + create workspace + primary admin + control-plane registry
                tx.update(
                    reqRef,
                    mapOf(
                        "status" to MasterRequestStatuses.ACTIVATED,
                        "oneTimePinUsed" to true,
                        "oneTimePinHash" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(schoolRef, workspace.toCreateMap())
                tx.set(pinRef, primaryAdminPinRecord.toWriteMap(cleanId, includeCreatedAt = true))
                tx.set(regRef, registryEntry.toRegistryMap(isCreate = !regSnap.exists()), SetOptions.merge())
                Unit
            }.await()

            Result.success(cleanId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun completeAdminPinResetWithPin(
        rawSchoolId: String,
        rawPhone: String,
        oneTimePin: String,
        newPassword: String,
        confirmPassword: String
    ): Result<Unit> {
        val cleanId = normalizeSchoolId(rawSchoolId)
        val normPhone = TeacherProfile.normalizePhone(rawPhone)
        val digits = PinSecurityHelper.canonicalPhoneDigits(rawPhone)
        val cleanPin = oneTimePin.trim()
        val cleanPass = newPassword.trim()

        return try {
            require(cleanId.length >= 2) { "সঠিক স্কুল আইডি লিখুন।" }
            if (SchoolDefaults.isMasterSchool(cleanId)) {
                return Result.failure(IllegalStateException("মাস্টার স্কুল (139783) বাইরের রিসেট থেকে সুরক্ষিত।"))
            }
            require(digits.length >= 10) { "সঠিক অ্যাডমিন মোবাইল নম্বর লিখুন।" }
            require(cleanPin.length >= 4) { "৫-মিনিটের ১-বারের পিন লিখুন।" }
            require(cleanPass.length >= 4) { "নতুন পাসওয়ার্ড কমপক্ষে ৪ অক্ষরের দিন।" }
            require(cleanPass == confirmPassword.trim()) { "নতুন পাসওয়ার্ড ও কনফার্ম পাসওয়ার্ড মেলেনি।" }

            if (!isOnlineProvider()) {
                return Result.failure(IllegalStateException("পাসওয়ার্ড রিসেট সম্পন্ন করতে ইন্টারনেট সংযোগ প্রয়োজন।"))
            }

            val serverOffsetMs = syncServerTimeOffsetMs()
            val serverNowMs = com.example.data.model.ServerClockHelper.syncedNowMs(serverOffsetMs)

            val reqId = MasterSchoolRequestRecord.adminResetRequestId(cleanId, normPhone)
            val reqRef = requestsCol.document(reqId)
            val schoolRef = schoolDoc(cleanId)
            val adminPinDocId = PinSecurityHelper.accountDocId(PinAccountRoles.TEACHER, normPhone)
            val pinRef = schoolRef.collection("pinAccounts").document(adminPinDocId)

            val newPasswordHash = TeacherProfile.hashPassword(cleanPass)

            db.runTransaction { tx ->
                // ALL reads first
                val reqSnap = tx.get(reqRef)
                val wsSnap = tx.get(schoolRef)
                val pinSnap = tx.get(pinRef)

                val req = FirestoreSafeParser.parseMasterSchoolRequest(reqSnap)
                    ?: throw IllegalStateException("রিসেট অনুরোধ পাওয়া যায়নি।")

                if (req.oneTimePinUsed || MasterRequestStatuses.normalize(req.status) == MasterRequestStatuses.ACTIVATED) {
                    throw IllegalStateException("এই ১-বারের পিনটি ইতোমধ্যে ব্যবহার হয়ে গেছে (Burned)।")
                }
                if (MasterRequestStatuses.normalize(req.status) != MasterRequestStatuses.PIN_ISSUED || req.oneTimePinHash.isBlank()) {
                    throw IllegalStateException("মাস্টার অ্যাডমিন এখনও রিসেট পিন ইস্যু করেননি।")
                }
                if (req.isPinExpired(serverNowMs)) {
                    throw IllegalStateException("রিসেট পিনের ৫ মিনিটের মেয়াদ শেষ হয়ে গেছে! নতুন রিসেট অনুরোধ পাঠান।")
                }
                if (!TeacherProfile.verifyPassword(cleanPin, req.oneTimePinHash)) {
                    throw IllegalArgumentException("ভুল ১-বারের পিন।")
                }

                if (!wsSnap.exists()) {
                    throw IllegalStateException("'$cleanId' স্কুল পাওয়া যায়নি।")
                }
                val ws = FirestoreSafeParser.parseSchoolWorkspace(wsSnap)
                    ?: throw IllegalStateException("'$cleanId' স্কুলের তথ্য পড়া যায়নি।")
                if (SchoolStatusValues.isLoginBlocked(ws.normalizedSchoolStatus())) {
                    throw IllegalStateException("এই স্কুলটি বর্তমানে সক্রিয় অবস্থায় নেই।")
                }

                var updatedAdminFound = false
                val updatedTeachers = ws.teachers.map { m ->
                    val matchesPhone = m.phoneNumber.isNotBlank() &&
                        PinSecurityHelper.phonesEquivalent(m.phoneNumber, normPhone)
                    if (matchesPhone && m.role.equals(TeacherRoles.ADMIN, ignoreCase = true)) {
                        updatedAdminFound = true
                        m.copy(
                            passwordHash = newPasswordHash,
                            approvalStatus = TeacherApprovalStatuses.APPROVED
                        )
                    } else m
                }
                if (!updatedAdminFound) {
                    throw IllegalStateException("এই মোবাইল নম্বরে স্কুল অ্যাডমিন পাওয়া যায়নি।")
                }

                val matchedMember = updatedTeachers.firstOrNull {
                    it.phoneNumber.isNotBlank() && PinSecurityHelper.phonesEquivalent(it.phoneNumber, normPhone)
                }

                // Burn PIN immediately
                tx.update(
                    reqRef,
                    mapOf(
                        "status" to MasterRequestStatuses.ACTIVATED,
                        "oneTimePinUsed" to true,
                        "oneTimePinHash" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.update(
                    schoolRef,
                    mapOf(
                        "teachers" to updatedTeachers.map { it.toMap() },
                        "teachersPanelVersion" to ws.teachersPanelVersion + 1L,
                        "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                        "updatedByRole" to TeacherRoles.ADMIN,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                if (pinSnap.exists()) {
                    val existingVer = pinSnap.getLong("sessionVersion") ?: 1L
                    tx.update(
                        pinRef,
                        mapOf(
                            "pinHash" to newPasswordHash,
                            "vaultPinProtected" to "",
                            "isPrimaryAdmin" to true,
                            "approvalStatus" to TeacherApprovalStatuses.APPROVED,
                            "requestType" to PinRequestTypes.PIN_RESET,
                            "sessionVersion" to (existingVer + 1L),
                            "failedPinAttempts" to 0L,
                            "pinLockedUntilMs" to 0L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val newPinDoc = PinAccountRecord(
                        id = adminPinDocId,
                        schoolId = cleanId,
                        role = PinAccountRoles.TEACHER,
                        isPrimaryAdmin = true,
                        fullName = matchedMember?.effectiveDisplayName().orEmpty().ifBlank { ws.adminName },
                        phoneNumber = normPhone,
                        normalizedDigits = digits,
                        approvalStatus = TeacherApprovalStatuses.APPROVED,
                        requestType = PinRequestTypes.PIN_RESET,
                        pinHash = newPasswordHash,
                        vaultPinProtected = "",
                        requestedAtMs = serverNowMs,
                        reviewedAtMs = serverNowMs,
                        issuedAtMs = serverNowMs,
                        issuedByName = "Master Control",
                        sessionVersion = 2L
                    )
                    tx.set(pinRef, newPinDoc.toWriteMap(cleanId, includeCreatedAt = true))
                }
                Unit
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateManagedSchoolStatus(
        targetSchoolId: String,
        newStatus: String,
        actorName: String
    ): Result<Unit> {
        val cleanId = normalizeSchoolId(targetSchoolId)
        val cleanStatus = SchoolStatusValues.normalize(newStatus)
        return try {
            if (SchoolDefaults.isMasterSchool(cleanId)) {
                return Result.failure(
                    IllegalStateException("মাস্টার স্কুল (139783) সম্পূর্ণ সুরক্ষিত (IMMUTABLE) — স্ট্যাটাস পরিবর্তন বা আর্কাইভ নিষিদ্ধ।")
                )
            }
            require(cleanId.length >= 2) { "সঠিক স্কুল আইডি নির্বাচন করুন।" }
            if (cleanStatus == SchoolStatusValues.PURGED) {
                return Result.failure(IllegalArgumentException("হার্ড ডিলিট করতে ৩-ধাপের ডিলিট ফ্লো ব্যবহার করুন।"))
            }

            val regRef = registryCol.document(cleanId)
            val schoolRef = schoolDoc(cleanId)
            val regSnap = getDocServerFirst(regRef)
            val wsSnap = getDocServerFirst(schoolRef)

            val ws = wsSnap?.let { FirestoreSafeParser.parseSchoolWorkspace(it) }
            val existingReg = regSnap?.let { FirestoreSafeParser.parseManagedSchoolRegistry(it) }
            val archivedAt = if (cleanStatus == SchoolStatusValues.SOFT_ARCHIVED) System.currentTimeMillis() else 0L

            val nextEntry = ManagedSchoolRegistryEntry(
                schoolId = cleanId,
                displaySchoolCode = existingReg?.displaySchoolCode?.ifBlank { cleanId } ?: cleanId,
                schoolName = existingReg?.schoolName?.ifBlank { ws?.schoolName.orEmpty() }
                    ?: ws?.schoolName?.ifBlank { cleanId }
                    ?: cleanId,
                emisCode = existingReg?.emisCode?.ifBlank { ws?.emisCode.orEmpty() } ?: ws?.emisCode.orEmpty(),
                upazilaDistrict = existingReg?.upazilaDistrict?.ifBlank { ws?.upazilaDistrict.orEmpty() }
                    ?: ws?.upazilaDistrict.orEmpty(),
                adminName = existingReg?.adminName?.ifBlank { ws?.adminName.orEmpty() } ?: ws?.adminName.orEmpty(),
                adminPhone = existingReg?.adminPhone?.ifBlank {
                    ws?.teachers?.firstOrNull { it.role.equals(TeacherRoles.ADMIN, ignoreCase = true) }?.phoneNumber.orEmpty()
                }.orEmpty(),
                schoolStatus = cleanStatus,
                isMasterSchool = false,
                archivedAtMs = archivedAt,
                statusUpdatedBy = actorName.trim().ifBlank { "Master Admin" }
            )

            regRef.set(nextEntry.toRegistryMap(isCreate = existingReg == null), SetOptions.merge()).await()

            if (wsSnap?.exists() == true) {
                schoolRef.update(
                    mapOf(
                        "schoolStatus" to cleanStatus,
                        "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                        "updatedByRole" to TeacherRoles.ADMIN,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun purgeNonMasterDemoSchool(
        targetSchoolId: String,
        actorName: String
    ): Result<Unit> {
        val cleanId = normalizeSchoolId(targetSchoolId)
        return try {
            if (SchoolDefaults.isMasterSchool(cleanId)) {
                return Result.failure(
                    IllegalStateException("মাস্টার স্কুল (139783) সম্পূর্ণ সুরক্ষিত (IMMUTABLE) — কখনোই মুছে ফেলা যাবে না।")
                )
            }
            require(cleanId.length >= 2) { "সঠিক স্কুল আইডি দিন।" }
            if (!isOnlineProvider()) {
                return Result.failure(IllegalStateException("ডেমো স্কুল স্থায়ীভাবে মুছতে ইন্টারনেট সংযোগ প্রয়োজন।"))
            }

            // Ensure school is SOFT_ARCHIVED first (required by Firestore security rules before hard purge)
            val regRef = registryCol.document(cleanId)
            val regSnap = getDocServerFirst(regRef)
            val existingReg = regSnap?.let { FirestoreSafeParser.parseManagedSchoolRegistry(it) }
            if (existingReg == null || existingReg.normalizedStatus() != SchoolStatusValues.SOFT_ARCHIVED) {
                updateManagedSchoolStatus(cleanId, SchoolStatusValues.SOFT_ARCHIVED, actorName).getOrThrow()
            }

            val schoolRef = schoolDoc(cleanId)
            // Control-Plane purge: fetch doc IDs ONLY (no student/marks data read into UI) and delete in batches
            val subcollections = listOf(
                "students",
                "subjects",
                "customFields",
                "attendanceLogs",
                "pendingChanges",
                "parentNotices",
                "messages",
                "appReleaseChunks",
                "studentMarks",
                "auditLogs",
                "systemSnapshots",
                "guardianAccounts",
                "pinAccounts",
                "routines",
                "lessonPlans",
                "notifications",
                "holidayCalendar",
                "teacherLeaves",
                "schoolLifePhotos",
                "dailyDiaries"
            )
            subcollections.forEach { subName ->
                val subCol = schoolRef.collection(subName)
                while (true) {
                    val page = subCol.limit(100).get().await()
                    if (page.isEmpty) break
                    val batch = db.batch()
                    page.documents.forEach { doc -> batch.delete(doc.reference) }
                    batch.commit().await()
                }
            }

            val schoolSnap = getDocServerFirst(schoolRef)
            if (schoolSnap?.exists() == true) {
                schoolRef.delete().await()
            }

            // Clean up onboarding request if present so demo code can be re-requested cleanly later if needed
            val newReqRef = requestsCol.document(MasterSchoolRequestRecord.newSchoolRequestId(cleanId))
            runCatching {
                if (getDocServerFirst(newReqRef)?.exists() == true) {
                    newReqRef.delete().await()
                }
            }

            regRef.set(
                mapOf(
                    "schoolStatus" to SchoolStatusValues.PURGED,
                    "archivedAtMs" to System.currentTimeMillis(),
                    "statusUpdatedBy" to actorName.trim().ifBlank { "Master Admin" },
                    "appVersion" to WriteVersionGuard.APP_WRITE_VERSION,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
