package com.example.data.firebase

import android.util.Log
import com.example.data.model.AttendanceLog
import com.example.data.model.DpeHolidayEntry
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamTermConfig
import com.example.data.model.ExamResultCalculator
import com.example.data.model.GuardianPrivacyFilter
import com.example.data.model.HolidayCalendarEvaluator
import com.example.data.model.LessonPlanRecord
import com.example.data.model.NoticeBoardFilterHelper
import com.example.data.model.ParentNotice
import com.example.data.model.PinAccountRecord
import com.example.data.model.PinAccountRoles
import com.example.data.model.PinSecurityHelper
import com.example.data.model.SchoolDefaults
import com.example.data.model.SchoolOpenStatus
import com.example.data.model.SchoolRoutineDoc
import com.example.data.model.SchoolTeacherMember
import com.example.data.model.SchoolWorkspace
import com.example.data.model.SmartRoutineDefaults
import com.example.data.model.StudentCoachingAnalytics
import com.example.data.model.StudentCoachingProfile
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.data.model.TeacherApprovalStatuses
import com.example.data.model.TeacherProfile
import com.example.data.model.normalizeSchoolId
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale

sealed interface GuardianAuthResult {
    data class Success(
        val resolvedSchoolId: String,
        val normalizedPhone: String,
        val guardianName: String,
        val verifiedStudentIds: List<String>,
        val sessionVersion: Long
    ) : GuardianAuthResult

    data class PendingApproval(val messageBn: String, val messageEn: String) : GuardianAuthResult
    data class LockedOut(val lockedUntilMs: Long) : GuardianAuthResult
    data class Error(val messageBn: String, val messageEn: String) : GuardianAuthResult
}

/**
 * Purely read-only public teacher card (never holds passwordHash or private credentials).
 */
data class PublicTeacherInfo(
    val displayName: String,
    val designation: String,
    val classTeacherOf: String,
    val phoneNumber: String,
    val isAdmin: Boolean
)

/**
 * Strictly isolated per-child attendance snapshot (no peer student keys included).
 */
data class ChildAttendanceRecord(
    val dateKey: String,
    val monthKey: String,
    val statusCode: String, // "P", "A", "L"
    val markedByName: String
)

/**
 * Strictly child-isolated dashboard state emitted by GuardianRepository.
 * No peer student PII ever leaves the repository boundary.
 */
data class GuardianDashboardSnapshot(
    val isLoaded: Boolean = false,
    val schoolId: String = "",
    val schoolName: String = SchoolDefaults.SCHOOL_NAME_BN,
    val displaySchoolCode: String = SchoolDefaults.SCHOOL_CODE,
    val emisCode: String = SchoolDefaults.EMIS_CODE,
    val upazilaDistrict: String = "",
    val activeAcademicYear: Int = 2026,
    val stipendThresholdPct: Int = 80,
    val children: List<StudentRecord> = emptyList(),
    val examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams(),
    val publishedExams: List<ExamTermConfig> = emptyList(),
    val subjects: List<SubjectDefinition> = emptyList(),
    /** Highest score per examId -> (subjectId -> maxMark) — pure aggregate numbers, zero peer PII */
    val highestByExamAndSubject: Map<String, Map<String, Double>> = emptyMap(),
    /** Published merit rank & class count per childId -> (examId -> Pair(rank, totalStudents)) */
    val meritRankByChildAndExam: Map<String, Map<String, Pair<Int, Int>>> = emptyMap(),
    val coachingProfileByChildId: Map<String, StudentCoachingProfile> = emptyMap(),
    val attendanceByChildId: Map<String, List<ChildAttendanceRecord>> = emptyMap(),
    val lessonPlansByClass: Map<String, List<LessonPlanRecord>> = emptyMap(),
    val routines: List<SchoolRoutineDoc> = emptyList(),
    val holidays: List<DpeHolidayEntry> = emptyList(),
    val todayStatus: SchoolOpenStatus = HolidayCalendarEvaluator.evaluateDate(
        HolidayCalendarEvaluator.todayDhakaIso(),
        emptyList()
    ),
    val notices: List<ParentNotice> = emptyList(),
    val publicTeachers: List<PublicTeacherInfo> = emptyList(),
    val teacherProfileForPdf: TeacherProfile = TeacherProfile(),
    val sessionInvalidated: Boolean = false,
    val errorMessage: String? = null
)

/**
 * 100% READ-ONLY Firebase Firestore repository for the Guardian Companion App.
 * Zero `.set()`, `.update()`, `.delete()`, or batch mutation APIs exist in this class.
 */
class GuardianRepository(
    private val db: FirebaseFirestore,
    private val isOnlineProvider: () -> Boolean = { true }
) {
    private val tag = "GuardianRepository"

    private fun schoolDoc(schoolId: String) =
        db.collection("schools").document(normalizeSchoolId(schoolId))

    private suspend fun getDocOnlineFirst(ref: com.google.firebase.firestore.DocumentReference) =
        if (isOnlineProvider()) {
            try {
                ref.get(Source.SERVER).await()
            } catch (_: Exception) {
                ref.get(Source.DEFAULT).await()
            }
        } else {
            ref.get(Source.DEFAULT).await()
        }

    private suspend fun resolveActualSchoolId(rawSchoolId: String): String? {
        val cleanRaw = rawSchoolId.trim()
        if (cleanRaw.isBlank()) return null
        val norm = normalizeSchoolId(cleanRaw)

        // 1. Direct document ID check
        val directSnap = runCatching { getDocOnlineFirst(schoolDoc(norm)) }.getOrNull()
        if (directSnap != null && directSnap.exists()) {
            return directSnap.id
        }

        // 2. Match by displaySchoolCode (e.g., "139783") or schoolId field
        val byCode = runCatching {
            db.collection("schools")
                .whereEqualTo("displaySchoolCode", cleanRaw)
                .limit(1)
                .get()
                .await()
        }.getOrNull()
        val found = byCode?.documents?.firstOrNull()
        if (found != null && found.exists()) return found.id

        return norm
    }

    suspend fun signInGuardian(
        rawSchoolId: String,
        rawPhone: String,
        rawPin: String,
        localLockedUntilMs: Long = 0L
    ): GuardianAuthResult = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        if (PinSecurityHelper.isLockoutActive(localLockedUntilMs, nowMs)) {
            return@withContext GuardianAuthResult.LockedOut(localLockedUntilMs)
        }

        val canonicalDigits = PinSecurityHelper.canonicalPhoneDigits(rawPhone)
        if (canonicalDigits.length < 10) {
            return@withContext GuardianAuthResult.Error(
                messageBn = "সঠিক ১১ ডিজিটের মোবাইল নম্বর দিন (যেমন: 018...)।",
                messageEn = "Please enter a valid 11-digit mobile number (e.g., 018...)."
            )
        }
        val cleanPin = rawPin.trim()
        if (!PinSecurityHelper.isValidPin(cleanPin)) {
            return@withContext GuardianAuthResult.Error(
                messageBn = "৪ থেকে ৬ সংখ্যার সঠিক পিন (PIN) দিন।",
                messageEn = "Please enter a valid 4 to 6 digit PIN."
            )
        }

        try {
            val resolvedSchoolId = resolveActualSchoolId(rawSchoolId)
            if (resolvedSchoolId.isNullOrBlank()) {
                return@withContext GuardianAuthResult.Error(
                    messageBn = "বিদ্যালয়ের আইডি দিন (যেমন: ${SchoolDefaults.SCHOOL_CODE})।",
                    messageEn = "Please enter a valid School ID (e.g., ${SchoolDefaults.SCHOOL_CODE})."
                )
            }

            val schoolRef = db.collection("schools").document(resolvedSchoolId)
            val wsSnap = runCatching { getDocOnlineFirst(schoolRef) }.getOrNull()
            if (wsSnap == null || !wsSnap.exists()) {
                return@withContext GuardianAuthResult.Error(
                    messageBn = "এই বিদ্যালয় আইডি (${rawSchoolId.trim()}) খুঁজে পাওয়া যায়নি।",
                    messageEn = "School room (${rawSchoolId.trim()}) was not found."
                )
            }

            // 1. Check pinAccounts collection (primary document G_<11digits>, fallback scan by phone + GUARDIAN role)
            val pinDocId = PinSecurityHelper.accountDocId(PinAccountRoles.GUARDIAN, rawPhone)
            val directPinDoc = runCatching {
                getDocOnlineFirst(schoolRef.collection("pinAccounts").document(pinDocId))
            }.getOrNull()

            var matchedPinAccount: PinAccountRecord? = directPinDoc?.let { FirestoreSafeParser.parsePinAccount(it) }
                ?.takeIf { it.normalizedRole() == PinAccountRoles.GUARDIAN }

            if (matchedPinAccount == null) {
                val pinQuerySnap = runCatching {
                    schoolRef.collection("pinAccounts").get().await()
                }.getOrNull()
                matchedPinAccount = pinQuerySnap?.documents
                    ?.mapNotNull { FirestoreSafeParser.parsePinAccount(it) }
                    ?.firstOrNull { acc ->
                        acc.normalizedRole() == PinAccountRoles.GUARDIAN &&
                            (PinSecurityHelper.phonesEquivalent(acc.phoneNumber, rawPhone) ||
                                PinSecurityHelper.phonesEquivalent(acc.normalizedDigits, rawPhone))
                    }
            }

            if (matchedPinAccount != null) {
                if (PinSecurityHelper.isLockoutActive(matchedPinAccount.pinLockedUntilMs, nowMs)) {
                    return@withContext GuardianAuthResult.LockedOut(matchedPinAccount.pinLockedUntilMs)
                }
                when (matchedPinAccount.normalizedStatus()) {
                    TeacherApprovalStatuses.PENDING -> {
                        return@withContext GuardianAuthResult.PendingApproval(
                            messageBn = "আপনার অভিভাবক অ্যাকাউন্টটি প্রধান শিক্ষকের অনুমোদনের অপেক্ষায় আছে।",
                            messageEn = "Your guardian account is pending approval from the Head Teacher."
                        )
                    }
                    TeacherApprovalStatuses.REJECTED -> {
                        return@withContext GuardianAuthResult.Error(
                            messageBn = "এই নম্বরটির অভিভাবক অ্যাক্সেস অনুমোদিত নয়। বিদ্যালয়ে যোগাযোগ করুন।",
                            messageEn = "Guardian access for this number was declined. Please contact the school."
                        )
                    }
                }
                if (matchedPinAccount.pinHash.isBlank()) {
                    return@withContext GuardianAuthResult.Error(
                        messageBn = "আপনার পিন এখনো সেট করা হয়নি। বিদ্যালয়ের শিক্ষকের কাছ থেকে পিন জেনে নিন।",
                        messageEn = "Your PIN has not been issued yet. Please contact the school."
                    )
                }
                if (!PinSecurityHelper.verifyPin(cleanPin, matchedPinAccount.pinHash)) {
                    return@withContext GuardianAuthResult.Error(
                        messageBn = "মোবাইল নম্বর বা পিন সঠিক নয়। আবার চেষ্টা করুন।",
                        messageEn = "Incorrect mobile number or PIN. Please try again."
                    )
                }

                val normPhone = TeacherProfile.normalizePhone(rawPhone)
                return@withContext GuardianAuthResult.Success(
                    resolvedSchoolId = resolvedSchoolId,
                    normalizedPhone = normPhone,
                    guardianName = matchedPinAccount.fullName.trim(),
                    verifiedStudentIds = matchedPinAccount.verifiedStudentIds,
                    sessionVersion = matchedPinAccount.effectiveSessionVersion()
                )
            }

            // 2. Fallback to legacy guardianAccounts collection
            val legacyDocId = com.example.data.model.GuardianAccountMember.docIdForPhone(rawPhone)
            val directLegacy = runCatching {
                getDocOnlineFirst(schoolRef.collection("guardianAccounts").document(legacyDocId))
            }.getOrNull()
            var matchedLegacy = directLegacy?.let { FirestoreSafeParser.parseGuardianAccount(it) }
            if (matchedLegacy == null) {
                val legacySnap = runCatching {
                    schoolRef.collection("guardianAccounts").get().await()
                }.getOrNull()
                matchedLegacy = legacySnap?.documents
                    ?.mapNotNull { FirestoreSafeParser.parseGuardianAccount(it) }
                    ?.firstOrNull { PinSecurityHelper.phonesEquivalent(it.phoneNumber, rawPhone) }
            }

            if (matchedLegacy != null) {
                when (matchedLegacy.normalizedApprovalStatus()) {
                    TeacherApprovalStatuses.PENDING -> {
                        return@withContext GuardianAuthResult.PendingApproval(
                            messageBn = "আপনার অভিভাবক অ্যাকাউন্টটি প্রধান শিক্ষকের অনুমোদনের অপেক্ষায় আছে।",
                            messageEn = "Your guardian account is pending Head Teacher approval."
                        )
                    }
                    TeacherApprovalStatuses.REJECTED -> {
                        return@withContext GuardianAuthResult.Error(
                            messageBn = "এই নম্বরটির অভিভাবক অ্যাক্সেস অনুমোদিত নয়।",
                            messageEn = "Guardian access is not approved for this number."
                        )
                    }
                }
                if (!PinSecurityHelper.verifyPin(cleanPin, matchedLegacy.passwordHash)) {
                    return@withContext GuardianAuthResult.Error(
                        messageBn = "মোবাইল নম্বর বা পিন সঠিক নয়। আবার চেষ্টা করুন।",
                        messageEn = "Incorrect mobile number or PIN. Please try again."
                    )
                }
                return@withContext GuardianAuthResult.Success(
                    resolvedSchoolId = resolvedSchoolId,
                    normalizedPhone = TeacherProfile.normalizePhone(rawPhone),
                    guardianName = "",
                    verifiedStudentIds = matchedLegacy.verifiedStudentIds,
                    sessionVersion = 1L
                )
            }

            return@withContext GuardianAuthResult.Error(
                messageBn = "এই মোবাইল নম্বরে কোনো অভিভাবক পিন অ্যাকাউন্ট পাওয়া যায়নি। বিদ্যালয়ে যোগাযোগ করে পিন চালু করুন।",
                messageEn = "No guardian PIN account found for this number. Please ask the school Admin to issue your PIN."
            )
        } catch (e: Exception) {
            Log.e(tag, "signInGuardian failed", e)
            handleFirestoreError(e, OperationType.GET, "schools/$rawSchoolId/guardianLogin")
            val err = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unable to connect to server."
            return@withContext GuardianAuthResult.Error(
                messageBn = "লগইন করতে সমস্যা হয়েছে: $err",
                messageEn = err
            )
        }
    }

    /**
     * Real-time read-only dashboard observer.
     * Computes published exam ranks/subject highs internally and immediately discards all peer records
     * so non-child data never leaves this repository.
     */
    fun observeGuardianDashboard(
        schoolId: String,
        guardianPhone: String,
        localSessionVersion: Long
    ): Flow<GuardianDashboardSnapshot> = callbackFlow {
        val cleanSchoolId = schoolId.trim()
        val schoolRef = db.collection("schools").document(cleanSchoolId)

        var latestWorkspace: SchoolWorkspace? = null
        var rawAllStudents: List<StudentRecord> = emptyList()
        var latestSubjects: List<SubjectDefinition> = emptyList()
        var latestAttendance: List<AttendanceLog> = emptyList()
        var latestLessons: List<LessonPlanRecord> = emptyList()
        var latestRoutines: List<SchoolRoutineDoc> = emptyList()
        var latestHolidays: List<DpeHolidayEntry> = emptyList()
        var latestNotices: List<ParentNotice> = emptyList()
        var sessionInvalidated = false
        var hasStudentsLoaded = false
        var hasWorkspaceLoaded = false
        var lastError: String? = null

        fun emitSnapshot() {
            val ws = latestWorkspace
            val activeYear = (ws?.defaultAcademicYear ?: 2026L).toInt().coerceIn(2020, 2050)
            val examConfigs = ExamDefaults.ensureThreeExams(ws?.examConfigs.orEmpty())
            val publishedExams = GuardianPrivacyFilter.publishedExams(examConfigs)

            // Active students in the school's active academic year (or all years if child exists in previous/current)
            val activeAll = rawAllStudents.filter { !it.deleted }

            // Strict sibling isolation: ONLY match guardianPhone against student.guardianPhone
            val matchedRawChildren = activeAll.filter { stu ->
                GuardianPrivacyFilter.phonesMatch(stu.guardianPhone, guardianPhone)
            }.let { allYearsMatched ->
                // Prefer activeYear records if multiple years exist for the same student, keeping any single-year records
                val inActiveYear = allYearsMatched.filter { it.academicYear.toInt() == activeYear }
                inActiveYear.ifEmpty {
                    val latestYear = allYearsMatched.maxOfOrNull { it.academicYear } ?: activeYear.toLong()
                    allYearsMatched.filter { it.academicYear == latestYear }
                }
            }.sortedWith(compareBy<StudentRecord> {
                com.example.data.model.ClassLevels.sortOrder(it.classLevel)
            }.thenBy { it.rollSortKey() }.thenBy { it.primaryName() })

            // Filter marks strictly to published terms BEFORE exposing children
            val safeChildren = matchedRawChildren.map { child ->
                GuardianPrivacyFilter.filterStudentForGuardian(child, examConfigs)
            }
            val safeChildMap = safeChildren.associateBy { it.id }

            // Compute aggregate highest subject marks & merit ranks for published exams internally,
            // discarding all peer records immediately afterwards.
            val highestByExamAndSubject = LinkedHashMap<String, Map<String, Double>>()
            val meritRankByChildAndExam = LinkedHashMap<String, MutableMap<String, Pair<Int, Int>>>()
            val coachingByChild = LinkedHashMap<String, StudentCoachingProfile>()

            val childrenClasses = matchedRawChildren.map { it.classLevel }.distinct()
            childrenClasses.forEach { cls ->
                val childYear = matchedRawChildren.firstOrNull { it.classLevel == cls }?.academicYear?.toInt() ?: activeYear
                val classPeers = activeAll.filter {
                    it.classLevel.equals(cls, ignoreCase = true) && it.academicYear.toInt() == childYear
                }
                val safeClassPeers = classPeers.map { GuardianPrivacyFilter.filterStudentForGuardian(it, examConfigs) }

                publishedExams.forEach { pubExam ->
                    val sheet = ExamResultCalculator.computeClassResultSheet(
                        exam = pubExam,
                        classLevel = cls,
                        allStudentsInYear = safeClassPeers,
                        allExamConfigs = examConfigs
                    )
                    highestByExamAndSubject[pubExam.examId] = sheet.highestBySubjectId
                    val totalClassCount = sheet.studentSummaries.size.coerceAtLeast(1)
                    sheet.studentSummaries.forEach { summary ->
                        if (summary.student.id in safeChildMap) {
                            val rank = summary.meritPosition
                            if (rank != null) {
                                meritRankByChildAndExam
                                    .getOrPut(summary.student.id) { linkedMapOf() }[pubExam.examId] =
                                    rank to totalClassCount
                            }
                        }
                    }
                }

                // Coaching analytics per child (using safe published peers for class avg, then keeping only child's profile)
                safeChildren.filter { it.classLevel.equals(cls, ignoreCase = true) }.forEach { safeChild ->
                    val prof = StudentCoachingAnalytics.buildStudentProfile(
                        student = safeChild,
                        classPeers = safeClassPeers,
                        subjects = latestSubjects,
                        examConfigs = examConfigs,
                        isBangla = true
                    )
                    coachingByChild[safeChild.id] = prof
                }
            }

            // Isolate daily attendance logs strictly to each child's own ID (zero peer keys)
            val attendanceByChild = LinkedHashMap<String, List<ChildAttendanceRecord>>()
            safeChildren.forEach { child ->
                val logsForChild = latestAttendance
                    .filter {
                        it.academicYear == child.academicYear &&
                            it.classLevel.equals(child.classLevel, ignoreCase = true) &&
                            it.dateKey.isNotBlank()
                    }
                    .mapNotNull { log ->
                        val status = log.statuses[child.id].orEmpty().trim().uppercase(Locale.US)
                        if (status.isBlank()) null
                        else ChildAttendanceRecord(
                            dateKey = log.dateKey,
                            monthKey = log.monthKey.ifBlank { log.dateKey.take(7) },
                            statusCode = status,
                            markedByName = log.markedByName
                        )
                    }
                    .sortedByDescending { it.dateKey }
                attendanceByChild[child.id] = logsForChild
            }

            // Filter lesson plans strictly to children's classes
            val childClassSet = safeChildren.map { it.classLevel.trim().lowercase(Locale.ROOT) }.toSet()
            val lessonsByClass = latestLessons
                .filter { it.classLevel.trim().lowercase(Locale.ROOT) in childClassSet }
                .sortedWith(
                    compareByDescending<LessonPlanRecord> {
                        HolidayCalendarEvaluator.normalizeIsoDate(it.dateText) ?: it.dateText
                    }.thenByDescending { it.updatedAtMs }
                )
                .groupBy { it.classLevel }

            val mergedRoutines = SmartRoutineDefaults.mergedAllClassRoutines(latestRoutines, cleanSchoolId)
            val todayIso = HolidayCalendarEvaluator.todayDhakaIso()
            val todayStatus = HolidayCalendarEvaluator.evaluateDate(todayIso, latestHolidays)

            val filteredNotices = NoticeBoardFilterHelper.filterForGuardian(
                notices = latestNotices,
                guardianChildren = safeChildren,
                guardianPhone = guardianPhone,
                nowMs = System.currentTimeMillis()
            )

            // Read-only teacher directory: only approved teachers, strip passwordHash completely
            val publicTeachers = ws?.teachers.orEmpty()
                .filter { it.normalizedApprovalStatus() == TeacherApprovalStatuses.APPROVED }
                .map { m ->
                    PublicTeacherInfo(
                        displayName = m.effectiveDisplayName(),
                        designation = m.designation.trim(),
                        classTeacherOf = m.classTeacherOf.trim(),
                        phoneNumber = m.phoneNumber.trim(),
                        isAdmin = m.role.equals(com.example.data.model.TeacherRoles.ADMIN, ignoreCase = true)
                    )
                }
                .sortedWith(compareByDescending<PublicTeacherInfo> { it.isAdmin }.thenBy { it.displayName })

            trySend(
                GuardianDashboardSnapshot(
                    isLoaded = hasWorkspaceLoaded || hasStudentsLoaded,
                    schoolId = cleanSchoolId,
                    schoolName = ws?.schoolName?.ifBlank { SchoolDefaults.SCHOOL_NAME_BN } ?: SchoolDefaults.SCHOOL_NAME_BN,
                    displaySchoolCode = ws?.effectiveDisplaySchoolCode() ?: SchoolDefaults.SCHOOL_CODE,
                    emisCode = ws?.effectiveEmisCode() ?: SchoolDefaults.EMIS_CODE,
                    upazilaDistrict = ws?.upazilaDistrict.orEmpty(),
                    activeAcademicYear = activeYear,
                    stipendThresholdPct = (ws?.stipendAttendanceThresholdPct ?: 80L).toInt().coerceIn(50, 100),
                    children = safeChildren,
                    examConfigs = examConfigs,
                    publishedExams = publishedExams,
                    subjects = latestSubjects,
                    highestByExamAndSubject = highestByExamAndSubject,
                    meritRankByChildAndExam = meritRankByChildAndExam,
                    coachingProfileByChildId = coachingByChild,
                    attendanceByChildId = attendanceByChild,
                    lessonPlansByClass = lessonsByClass,
                    routines = mergedRoutines,
                    holidays = latestHolidays.sortedBy { it.startDate },
                    todayStatus = todayStatus,
                    notices = filteredNotices,
                    publicTeachers = publicTeachers,
                    teacherProfileForPdf = ws?.toTeacherProfileView("") ?: TeacherProfile(
                        schoolName = SchoolDefaults.SCHOOL_NAME_BN,
                        displaySchoolCode = SchoolDefaults.SCHOOL_CODE,
                        emisCode = SchoolDefaults.EMIS_CODE
                    ),
                    sessionInvalidated = sessionInvalidated,
                    errorMessage = lastError
                )
            )
        }

        val regs = mutableListOf<com.google.firebase.firestore.ListenerRegistration>()

        regs += schoolRef.addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.GET, "schools/$cleanSchoolId")
                lastError = err.localizedMessage ?: "Sync error"
            } else if (snap != null && snap.exists()) {
                latestWorkspace = FirestoreSafeParser.parseSchoolWorkspace(snap)
                hasWorkspaceLoaded = true
                lastError = null
            }
            emitSnapshot()
        }

        val pinDocId = PinSecurityHelper.accountDocId(PinAccountRoles.GUARDIAN, guardianPhone)
        regs += schoolRef.collection("pinAccounts").document(pinDocId)
            .addSnapshotListener { snap, _ ->
                val acc = snap?.let { FirestoreSafeParser.parsePinAccount(it) }
                if (acc != null && acc.effectiveSessionVersion() > localSessionVersion) {
                    sessionInvalidated = true
                    emitSnapshot()
                }
            }

        regs += schoolRef.collection("students").addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "schools/$cleanSchoolId/students")
                lastError = err.localizedMessage ?: "Sync error"
            } else if (snap != null) {
                rawAllStudents = snap.documents.mapNotNull { FirestoreSafeParser.parseStudent(it) }
                hasStudentsLoaded = true
                lastError = null
            }
            emitSnapshot()
        }

        regs += schoolRef.collection("subjects").addSnapshotListener { snap, _ ->
            if (snap != null) {
                latestSubjects = snap.documents.mapNotNull { FirestoreSafeParser.parseSubjectDefinition(it) }
                emitSnapshot()
            }
        }

        regs += schoolRef.collection("attendanceLogs").addSnapshotListener { snap, _ ->
            if (snap != null) {
                latestAttendance = snap.documents.mapNotNull { FirestoreSafeParser.parseAttendanceLog(it) }
                emitSnapshot()
            }
        }

        regs += schoolRef.collection("lessonPlans").addSnapshotListener { snap, _ ->
            if (snap != null) {
                latestLessons = snap.documents.mapNotNull { FirestoreSafeParser.parseLessonPlanDoc(it) }
                emitSnapshot()
            }
        }

        regs += schoolRef.collection("routines").addSnapshotListener { snap, _ ->
            if (snap != null) {
                latestRoutines = snap.documents.mapNotNull { FirestoreSafeParser.parseRoutineDoc(it) }
                emitSnapshot()
            }
        }

        regs += schoolRef.collection("holidayCalendar").addSnapshotListener { snap, _ ->
            if (snap != null) {
                latestHolidays = snap.documents.mapNotNull { FirestoreSafeParser.parseDpeHolidayEntry(it) }
                emitSnapshot()
            }
        }

        regs += schoolRef.collection("parentNotices").addSnapshotListener { snap, _ ->
            if (snap != null) {
                latestNotices = snap.documents.mapNotNull { FirestoreSafeParser.parseParentNotice(it) }
                emitSnapshot()
            }
        }

        awaitClose {
            regs.forEach { it.remove() }
        }
    }
}
