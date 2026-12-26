package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject

fun normalizeSchoolId(raw: String): String = raw.trim().uppercase()
    .replace(Regex("[^A-Z0-9_\\-]+"), "-")
    .trim('-', '_')
    .take(32)

object SchoolDefaults {
    const val SCHOOL_CODE = "139783"
    const val EMIS_CODE = "91411 070 804"
    const val MASTER_EMIS_DIGITS = "91411070804"
    const val LEGACY_DUMMY_SCHOOL_ID = "100000"
    const val SCHOOL_NAME_EN = "Sreepur Masjid Bari GPS"
    const val SCHOOL_NAME_BN = "শ্রীপুর মসজিদ বাড়ি সরকারি প্রাথমিক বিদ্যালয়"
    const val DRIVE_PHOTO_OWNER_EMAIL = "jcenacc@gmail.com"

    fun isMasterSchool(rawSchoolId: String?): Boolean =
        normalizeSchoolId(rawSchoolId.orEmpty()) == SCHOOL_CODE

    fun isLegacyDummySchoolId(rawSchoolId: String?): Boolean =
        normalizeSchoolId(rawSchoolId.orEmpty()) == LEGACY_DUMMY_SCHOOL_ID

    fun normalizeEmisDigits(raw: String?): String = buildString {
        raw.orEmpty().forEach { ch ->
            when (ch) {
                in '0'..'9' -> append(ch)
                '০' -> append('0')
                '১' -> append('1')
                '২' -> append('2')
                '৩' -> append('3')
                '৪' -> append('4')
                '৫' -> append('5')
                '৬' -> append('6')
                '৭' -> append('7')
                '৮' -> append('8')
                '৯' -> append('9')
            }
        }
    }

    fun isReservedMasterCode(rawCode: String?): Boolean =
        normalizeSchoolId(rawCode.orEmpty()) == SCHOOL_CODE

    fun isReservedMasterEmis(rawEmis: String?): Boolean {
        val digits = normalizeEmisDigits(rawEmis)
        return digits.isNotBlank() && digits == MASTER_EMIS_DIGITS
    }

    fun validateNonMasterIdentity(
        schoolId: String,
        displayCode: String,
        emisCode: String,
        existingEmisBySchool: Map<String, String> = emptyMap(),
        authorizedByMasterAdmin: Boolean = false,
        requireNonEmptyEmis: Boolean = false
    ): String? {
        val cleanId = normalizeSchoolId(schoolId)
        if (isMasterSchool(cleanId) || authorizedByMasterAdmin) return null
        if (displayCode.isNotBlank() && isReservedMasterCode(displayCode)) {
            return "মাস্টার স্কুল কোড ($SCHOOL_CODE) সংরক্ষিত — অন্য একটি ইউনিক স্কুল কোড লিখুন।"
        }
        val cleanEmisDigits = normalizeEmisDigits(emisCode)
        if (requireNonEmptyEmis && cleanEmisDigits.isBlank()) {
            return "সরকারি EMIS কোড নিজে লিখুন (খালি রাখা যাবে না)।"
        }
        if (cleanEmisDigits.isNotBlank()) {
            if (cleanEmisDigits == MASTER_EMIS_DIGITS) {
                return "মাস্টার স্কুলের EMIS ($EMIS_CODE) অন্য স্কুলে ব্যবহার করা যাবে না।"
            }
            if (cleanEmisDigits.length < 6) {
                return "EMIS কোডটি সঠিক নয় (কমপক্ষে ৬টি ডিজিট লিখুন)।"
            }
            val duplicateOwner = existingEmisBySchool.entries.firstOrNull { (otherId, otherEmis) ->
                normalizeSchoolId(otherId) != cleanId &&
                    normalizeEmisDigits(otherEmis) == cleanEmisDigits
            }?.key
            if (duplicateOwner != null) {
                return "এই EMIS নম্বরটি ইতোমধ্যে '$duplicateOwner' স্কুলের জন্য ব্যবহৃত হচ্ছে।"
            }
        }
        return null
    }
}

object TeacherRoles {
    const val ADMIN = "ADMIN"
    const val USER = "USER"
}

object AttendanceCodes {
    const val PRESENT = "P"
    const val ABSENT = "A"
    const val LEAVE = "L"

    fun nextCycle(current: String): String = when (current) {
        PRESENT -> ABSENT
        ABSENT -> LEAVE
        LEAVE -> ""
        else -> PRESENT
    }

    fun label(code: String): String = when (code) {
        PRESENT -> "Present"
        ABSENT -> "Absent"
        LEAVE -> "Leave"
        else -> "Not Marked"
    }
}

object ChangeStatuses {
    const val PENDING = "PENDING"
    const val APPROVED = "APPROVED"
    const val REJECTED = "REJECTED"
}

object ChangeEntityTypes {
    const val STUDENT_CREATE = "STUDENT_CREATE"
    const val STUDENT_UPDATE = "STUDENT_UPDATE"
    const val STUDENT_DELETE = "STUDENT_DELETE"
    const val STUDENT_BATCH_UPDATE = "STUDENT_BATCH_UPDATE"
    const val SUBJECT_SAVE = "SUBJECT_SAVE"
    const val SUBJECT_DELETE = "SUBJECT_DELETE"
    const val CUSTOM_FIELD_SAVE = "CUSTOM_FIELD_SAVE"
    const val CUSTOM_FIELD_DELETE = "CUSTOM_FIELD_DELETE"
    const val ATTENDANCE_SAVE = "ATTENDANCE_SAVE"
    const val EXAM_CONFIG_SAVE = "EXAM_CONFIG_SAVE"
}

@Keep
@IgnoreExtraProperties
data class SchoolTeacherMember(
    val deviceId: String = "",
    val name: String = "",
    val phoneNumber: String = "",
    val passwordHash: String = "",
    val role: String = TeacherRoles.USER,
    val joinedAtMs: Long = 0L,
    val nameEn: String = "",
    val nameBn: String = "",
    val designation: String = "",
    val classTeacherOf: String = "",
    val photoDriveUrl: String = "",
    val approvalStatus: String = TeacherApprovalStatuses.APPROVED,
    val ipemisId: String = "",
    val photoBase64: String = ""
) {
    fun effectiveDisplayName(): String =
        nameBn.trim().ifBlank { nameEn.trim() }.ifBlank { name.trim() }.ifBlank { "Teacher" }

    fun normalizedApprovalStatus(): String = TeacherApprovalStatuses.normalize(approvalStatus)

    fun stablePhotoKey(): String {
        val normPhone = TeacherProfile.normalizePhone(phoneNumber)
        return when {
            normPhone.isNotBlank() -> "ph_$normPhone"
            deviceId.isNotBlank() -> "dev_${deviceId.trim()}"
            else -> "nm_${name.trim().lowercase()}"
        }
    }

    fun toMap(): Map<String, Any> = buildMap {
        put("deviceId", deviceId.take(64))
        put("name", name.trim().ifBlank { nameBn.ifBlank { nameEn } }.ifBlank { "Teacher" }.take(100))
        put("phoneNumber", TeacherProfile.normalizePhone(phoneNumber).take(25))
        put("passwordHash", passwordHash.trim().take(128))
        put("role", if (role == TeacherRoles.ADMIN) TeacherRoles.ADMIN else TeacherRoles.USER)
        put("joinedAtMs", joinedAtMs)
        put("approvalStatus", normalizedApprovalStatus())
        if (nameEn.isNotBlank()) put("nameEn", nameEn.trim().take(100))
        if (nameBn.isNotBlank()) put("nameBn", nameBn.trim().take(100))
        if (designation.isNotBlank()) put("designation", designation.trim().take(80))
        if (classTeacherOf.isNotBlank()) put("classTeacherOf", classTeacherOf.trim().take(40))
        if (photoDriveUrl.isNotBlank()) put("photoDriveUrl", photoDriveUrl.trim().take(300))
        if (ipemisId.isNotBlank()) put("ipemisId", ipemisId.trim().take(60))
        if (photoBase64.isNotBlank()) put("photoBase64", photoBase64.trim().take(45000))
    }
}

@Keep
@IgnoreExtraProperties
data class GuardianAccountMember(
    @DocumentId val id: String = "",
    val schoolId: String = "",
    val phoneNumber: String = "",
    val passwordHash: String = "",
    val approvalStatus: String = TeacherApprovalStatuses.PENDING,
    val verifiedStudentIds: List<String> = emptyList(),
    val studentPreview: String = "",
    val requestedAtMs: Long = 0L,
    val reviewedAtMs: Long = 0L,
    val reviewedByName: String = "",
    val passwordResetPending: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun normalizedApprovalStatus(): String = TeacherApprovalStatuses.normalize(approvalStatus)

    fun effectiveDocId(): String = id.ifBlank { docIdForPhone(phoneNumber) }

    fun toCreateMap(targetSchoolId: String): Map<String, Any> = mapOf(
        "schoolId" to targetSchoolId.take(32),
        "phoneNumber" to TeacherProfile.normalizePhone(phoneNumber).take(25),
        "passwordHash" to passwordHash.trim().take(128),
        "approvalStatus" to TeacherApprovalStatuses.PENDING,
        "verifiedStudentIds" to verifiedStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(30),
        "studentPreview" to studentPreview.trim().take(200),
        "requestedAtMs" to (requestedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()),
        "reviewedAtMs" to 0L,
        "reviewedByName" to "",
        "passwordResetPending" to passwordResetPending,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        fun docIdForPhone(rawPhone: String): String {
            val digits = GuardianPrivacyFilter.normalizePhoneDigits(rawPhone)
            if (digits.isNotBlank()) return digits.take(40)
            val norm = TeacherProfile.normalizePhone(rawPhone).replace(Regex("[^a-zA-Z0-9]+"), "")
            return norm.ifBlank { "guardian_${System.currentTimeMillis()}" }.take(40)
        }
    }
}

@Keep
@IgnoreExtraProperties
data class MarksheetSubjectSpec(
    val subjectId: String = "",
    val subjectName: String = "",
    val classScope: String = GradeScopes.ALL_CLASSES,
    val fullMarks: Long = 100L,
    val passMarks: Long = 33L,
    val highestMarkOverride: Long = 0L,
    val aliasSubjectIds: List<String> = emptyList(),
    val subjectCode: String = ""
) {
    fun effectiveBaseCode(fallbackClass: String = classScope): String {
        val clean = SubjectCodeHelper.extractBaseCode(subjectCode)
        return if (clean.isNotBlank()) clean
        else SubjectCodeHelper.suggestBaseCode(subjectName, fallbackClass)
    }

    fun termUniqueCode(
        examId: String,
        academicYear: Int = 2026,
        examTitle: String = "",
        examIndex: Int? = null
    ): String {
        val base = effectiveBaseCode()
        return SubjectCodeHelper.buildTermUniqueCode(
            baseCode = base,
            examId = examId,
            academicYear = academicYear,
            examTitle = examTitle,
            examIndex = examIndex
        )
    }

    fun allCandidateIds(
        examId: String = "",
        academicYear: Int = 2026,
        examTitle: String = "",
        examIndex: Int? = null
    ): List<String> = buildList {
        if (subjectId.isNotBlank()) add(subjectId)
        if (examId.isNotBlank()) {
            val codeKey = termUniqueCode(examId, academicYear, examTitle, examIndex)
            if (codeKey.isNotBlank() && codeKey !in this) add(codeKey)
        }
        val cleanBase = SubjectCodeHelper.extractBaseCode(subjectCode)
        if (cleanBase.isNotBlank() && cleanBase !in this) add(cleanBase)
        aliasSubjectIds.forEach { alias ->
            val clean = alias.trim()
            if (clean.isNotBlank() && clean !in this) add(clean)
        }
    }

    fun withAliases(extraIds: Collection<String>): MarksheetSubjectSpec {
        val merged = (aliasSubjectIds + extraIds)
            .map { it.trim() }
            .filter { it.isNotBlank() && it != subjectId }
            .distinct()
            .take(10)
        return copy(aliasSubjectIds = merged)
    }

    fun coveredClasses(): List<String> = when (classScope.trim()) {
        GradeScopes.ALL_CLASSES, "" -> ClassLevels.ALL
        GradeScopes.GRADES_PRE_TO_2 -> listOf("Pre-Primary", "Class 1", "Class 2")
        GradeScopes.GRADES_3_TO_5 -> listOf("Class 3", "Class 4", "Class 5")
        else -> {
            val parts = classScope.split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }
            if (parts.isEmpty()) ClassLevels.ALL else parts
        }
    }

    fun appliesToClass(classLevel: String): Boolean =
        coveredClasses().any { it.equals(classLevel.trim(), ignoreCase = true) }

    /**
     * Returns a copy covering every previously covered class EXCEPT [excludedClass],
     * preserving the original [subjectId] so existing student marks in all other classes
     * stay 100% intact. Returns null if no other class remains.
     */
    fun scopedExcluding(excludedClass: String): MarksheetSubjectSpec? {
        val remaining = coveredClasses().filterNot { it.equals(excludedClass.trim(), ignoreCase = true) }
        if (remaining.isEmpty()) return null
        val remSet = remaining.toSet()
        val canonicalScope = when {
            remaining.size == 1 -> remaining.first()
            remSet == ClassLevels.ALL.toSet() -> GradeScopes.ALL_CLASSES
            remSet == setOf("Pre-Primary", "Class 1", "Class 2") -> GradeScopes.GRADES_PRE_TO_2
            remSet == setOf("Class 3", "Class 4", "Class 5") -> GradeScopes.GRADES_3_TO_5
            else -> remaining.joinToString(", ")
        }
        return copy(classScope = canonicalScope)
    }

    fun toMap(): Map<String, Any> = buildMap {
        val cleanId = subjectId.ifBlank { generateShortId("es") }.take(40)
        put("subjectId", cleanId)
        put("subjectName", subjectName.trim().take(80))
        put("classScope", classScope.trim().ifBlank { GradeScopes.ALL_CLASSES }.take(120))
        put("fullMarks", fullMarks.coerceIn(1L, 1000L))
        put("passMarks", passMarks.coerceIn(0L, 1000L))
        put("highestMarkOverride", highestMarkOverride.coerceIn(0L, 1000L))
        val cleanCode = SubjectCodeHelper.extractBaseCode(subjectCode)
        if (cleanCode.isNotBlank()) {
            put("subjectCode", cleanCode.take(24))
        }
        val cleanAliases = aliasSubjectIds
            .map { it.trim().take(40) }
            .filter { it.isNotBlank() && it != cleanId }
            .distinct()
            .take(10)
        if (cleanAliases.isNotEmpty()) {
            put("aliasSubjectIds", cleanAliases)
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ExamTermConfig(
    val examId: String = "",
    val title: String = "",
    val subjects: List<MarksheetSubjectSpec> = emptyList(),
    val publishedForGuardians: Boolean = false
) {
    fun toMap(): Map<String, Any> = mapOf(
        "examId" to examId.ifBlank { generateShortId("ex") }.take(30),
        "title" to title.trim().ifBlank { "Exam" }.take(60),
        "subjects" to subjects.take(120).map { it.toMap() },
        "publishedForGuardians" to publishedForGuardians
    )
}

object ExamDefaults {
    fun defaultThreeExams(): List<ExamTermConfig> = listOf(
        ExamTermConfig(examId = "exam_1", title = "প্রথম প্রান্তিক মূল্যায়ন পরীক্ষা", subjects = emptyList()),
        ExamTermConfig(examId = "exam_2", title = "দ্বিতীয় প্রান্তিক মূল্যায়ন পরীক্ষা", subjects = emptyList()),
        ExamTermConfig(examId = "exam_3", title = "তৃতীয় প্রান্তিক মূল্যায়ন পরীক্ষা", subjects = emptyList())
    )

    fun ensureThreeExams(existing: List<ExamTermConfig>): List<ExamTermConfig> {
        val base = defaultThreeExams()
        return base.mapIndexed { idx, fallback ->
            existing.firstOrNull { it.examId == fallback.examId }
                ?: existing.getOrNull(idx)
                ?: fallback
        }
    }

    fun inferTermIndex(exam: ExamTermConfig, allExams: List<ExamTermConfig> = emptyList()): Int? {
        val idxInList = allExams.indexOfFirst { it.examId == exam.examId && exam.examId.isNotBlank() }
        if (idxInList in 0..2) return idxInList
        return when (SubjectCodeHelper.termNumber2Digits(exam.examId, exam.title)) {
            "01" -> 0
            "02" -> 1
            "03" -> 2
            else -> null
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CustomGovtPortal(
    val id: String = "",
    val name: String = "",
    val url: String = "",
    val createdAtMs: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id.trim().take(64),
        "name" to name.trim().take(80),
        "url" to sanitizePortalUrl(url).take(500),
        "createdAtMs" to createdAtMs
    )

    companion object {
        fun sanitizePortalUrl(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return ""
            val lower = trimmed.lowercase()
            if (lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("file:")) {
                return ""
            }
            return when {
                lower.startsWith("https://") || lower.startsWith("http://") -> trimmed
                else -> "https://$trimmed"
            }
        }
    }
}

object PortalWorkspaceCodec {
    fun encodeDropdownOptions(map: Map<String, List<String>>): String {
        val obj = JSONObject()
        map.forEach { (key, list) ->
            val cleanKey = key.trim()
            if (cleanKey.isNotBlank()) {
                val arr = JSONArray()
                list.map { it.trim() }.filter { it.isNotBlank() }.distinct().forEach { arr.put(it) }
                obj.put(cleanKey, arr)
            }
        }
        return obj.toString()
    }

    fun decodeDropdownOptions(jsonStr: String): Map<String, List<String>> {
        if (jsonStr.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(jsonStr)
            val out = linkedMapOf<String, List<String>>()
            obj.keys().forEach { key ->
                val arr = obj.optJSONArray(key)
                if (arr != null) {
                    val items = buildList {
                        for (i in 0 until arr.length()) {
                            val v = arr.optString(i, "").trim()
                            if (v.isNotBlank()) add(v)
                        }
                    }.distinct()
                    if (items.isNotEmpty()) out[key] = items
                }
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun encodeCustomPortals(portals: List<CustomGovtPortal>): String {
        val arr = JSONArray()
        portals.forEach { portal ->
            val cleanUrl = CustomGovtPortal.sanitizePortalUrl(portal.url)
            if (portal.name.isNotBlank() && cleanUrl.isNotBlank()) {
                arr.put(JSONObject().apply {
                    put("id", portal.id.ifBlank { "portal_${portal.createdAtMs}" })
                    put("name", portal.name.trim().take(80))
                    put("url", cleanUrl.take(500))
                    put("createdAtMs", portal.createdAtMs)
                })
            }
        }
        return arr.toString()
    }

    fun decodeCustomPortals(jsonStr: String): List<CustomGovtPortal> {
        if (jsonStr.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(jsonStr)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "").trim()
                    val url = CustomGovtPortal.sanitizePortalUrl(obj.optString("url", ""))
                    if (name.isNotBlank() && url.isNotBlank()) {
                        add(
                            CustomGovtPortal(
                                id = obj.optString("id", "portal_$i").ifBlank { "portal_$i" },
                                name = name,
                                url = url,
                                createdAtMs = obj.optLong("createdAtMs", 0L)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
}

@Keep
@IgnoreExtraProperties
data class ModuleControlSettings(
    val teacherDataInputEnabled: Boolean = false,
    val examMarksBatchEntryEnabled: Boolean = true,
    val govtPortalsEditEnabled: Boolean = true,
    val offlineDocScannerEnabled: Boolean = true,
    val classPromotionBulkToolsEnabled: Boolean = true
) {
    fun toUpdateMap(): Map<String, Any> = mapOf(
        "teacherDataInputEnabled" to teacherDataInputEnabled,
        "examMarksBatchEntryEnabled" to examMarksBatchEntryEnabled,
        "govtPortalsEditEnabled" to govtPortalsEditEnabled,
        "offlineDocScannerEnabled" to offlineDocScannerEnabled,
        "classPromotionBulkToolsEnabled" to classPromotionBulkToolsEnabled
    )
}

@Keep
@IgnoreExtraProperties
data class SchoolWorkspace(
    @DocumentId val id: String = "",
    val schoolId: String = "",
    val displaySchoolCode: String = "",
    val schoolName: String = "",
    val emisCode: String = "",
    val upazilaDistrict: String = "",
    val defaultAcademicYear: Long = 2026L,
    val lastAutoRolloverYear: Long = 0L,
    val teachersPanelVersion: Long = 1L,
    val adminDeviceId: String = "",
    val adminName: String = "",
    val drivePhotoFolderId: String = "",
    val driveOwnerEmail: String = SchoolDefaults.DRIVE_PHOTO_OWNER_EMAIL,
    val teachers: List<SchoolTeacherMember> = emptyList(),
    val examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams(),
    val recentMessages: List<RecentChatEntry> = emptyList(),
    val latestAppVersionCode: Long = 0L,
    val latestAppVersionName: String = "",
    val appUpdateUrl: String = "",
    val appUpdateNotes: String = "",
    val unlockedArchiveYears: List<Long> = emptyList(),
    val whatsappGroupLinks: Map<String, String> = emptyMap(),
    val appVersion: String = "",
    val minRequiredAppVersion: String = "",
    val updatedByRole: String = "",
    val stipendAttendanceThresholdPct: Long = 80L,
    val customDropdownOptions: Map<String, List<String>> = emptyMap(),
    val customGovtPortals: List<CustomGovtPortal> = emptyList(),
    val teacherDataInputEnabled: Boolean = false,
    val examMarksBatchEntryEnabled: Boolean = true,
    val govtPortalsEditEnabled: Boolean = true,
    val offlineDocScannerEnabled: Boolean = true,
    val classPromotionBulkToolsEnabled: Boolean = true,
    val schoolStatus: String = SchoolStatusValues.ACTIVE,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun normalizedSchoolStatus(): String =
        if (SchoolDefaults.isMasterSchool(schoolId)) SchoolStatusValues.ACTIVE
        else SchoolStatusValues.normalize(schoolStatus)

    fun moduleControlSettings(): ModuleControlSettings = ModuleControlSettings(
        teacherDataInputEnabled = teacherDataInputEnabled,
        examMarksBatchEntryEnabled = examMarksBatchEntryEnabled,
        govtPortalsEditEnabled = govtPortalsEditEnabled,
        offlineDocScannerEnabled = offlineDocScannerEnabled,
        classPromotionBulkToolsEnabled = classPromotionBulkToolsEnabled
    )

    fun isDeviceAdmin(deviceId: String): Boolean =
        adminDeviceId.isNotBlank() && adminDeviceId == deviceId

    fun findTeacher(deviceId: String, phoneNumber: String = ""): SchoolTeacherMember? {
        val normPhone = TeacherProfile.normalizePhone(phoneNumber)
        if (normPhone.isNotBlank()) {
            val byPhone = teachers.firstOrNull {
                it.phoneNumber.isNotBlank() &&
                    (PinSecurityHelper.phonesEquivalent(it.phoneNumber, normPhone) ||
                        TeacherProfile.normalizePhone(it.phoneNumber) == normPhone)
            }
            if (byPhone != null) return byPhone
        }
        return teachers.firstOrNull { it.deviceId == deviceId }
    }

    fun isTeacherAdmin(deviceId: String, phoneNumber: String = ""): Boolean {
        val normPhone = TeacherProfile.normalizePhone(phoneNumber)
        if (normPhone.isNotBlank()) {
            val byPhone = teachers.firstOrNull {
                it.phoneNumber.isNotBlank() &&
                    (PinSecurityHelper.phonesEquivalent(it.phoneNumber, normPhone) ||
                        TeacherProfile.normalizePhone(it.phoneNumber) == normPhone)
            }
            if (byPhone != null) {
                val status = byPhone.normalizedApprovalStatus()
                val statusAllowed = status != TeacherApprovalStatuses.PENDING &&
                    status != TeacherApprovalStatuses.REJECTED
                return statusAllowed && byPhone.role.equals(TeacherRoles.ADMIN, ignoreCase = true)
            }
            if (teachers.isNotEmpty()) {
                return false
            }
        }
        return isDeviceAdmin(deviceId)
    }

    fun canonicalSchoolId(): String =
        if (SchoolDefaults.isMasterSchool(schoolId)) SchoolDefaults.SCHOOL_CODE
        else normalizeSchoolId(schoolId.ifBlank { id })

    fun effectiveDisplaySchoolCode(): String = canonicalSchoolId()

    fun effectiveEmisCode(): String {
        val clean = emisCode.trim()
        if (SchoolDefaults.isMasterSchool(schoolId)) {
            return clean.ifBlank { SchoolDefaults.EMIS_CODE }
        }
        return if (SchoolDefaults.isReservedMasterEmis(clean)) "" else clean
    }

    fun toTeacherProfileView(activeTeacherName: String): TeacherProfile {
        val classMap = teachers
            .filter {
                it.normalizedApprovalStatus() == TeacherApprovalStatuses.APPROVED &&
                    it.classTeacherOf.isNotBlank()
            }
            .associate { it.classTeacherOf.trim() to it.effectiveDisplayName() }
        val headName = TeacherSignatureResolver.resolve(teachers, "").headTeacherName
        return TeacherProfile(
            id = schoolId,
            userId = schoolId,
            teacherName = activeTeacherName.ifBlank { adminName },
            schoolName = schoolName,
            displaySchoolCode = effectiveDisplaySchoolCode(),
            emisCode = effectiveEmisCode(),
            upazilaDistrict = upazilaDistrict,
            schoolRoomId = schoolId,
            defaultAcademicYear = defaultAcademicYear,
            headTeacherName = headName,
            classTeachersByClass = classMap
        )
    }

    fun toCreateMap(): Map<String, Any> = mapOf(
        "schoolId" to schoolId.take(32),
        "displaySchoolCode" to effectiveDisplaySchoolCode().take(32),
        "schoolName" to schoolName.trim().ifBlank { "My Primary School" }.take(150),
        "emisCode" to emisCode.trim().take(30),
        "upazilaDistrict" to upazilaDistrict.trim().take(100),
        "defaultAcademicYear" to defaultAcademicYear.coerceIn(2020L, 2050L),
        "lastAutoRolloverYear" to lastAutoRolloverYear.coerceIn(0L, 2050L),
        "teachersPanelVersion" to teachersPanelVersion.coerceAtLeast(2L),
        "adminDeviceId" to adminDeviceId.take(64),
        "adminName" to adminName.trim().ifBlank { "Head Teacher" }.take(100),
        "drivePhotoFolderId" to drivePhotoFolderId.trim().take(128),
        "driveOwnerEmail" to driveOwnerEmail.trim().ifBlank { SchoolDefaults.DRIVE_PHOTO_OWNER_EMAIL }.take(150),
        "teachers" to teachers.take(60).map { it.toMap() },
        "examConfigs" to ExamDefaults.ensureThreeExams(examConfigs).map { it.toMap() },
        "recentMessages" to recentMessages.takeLast(30).map { it.toMap() },
        "latestAppVersionCode" to latestAppVersionCode.coerceIn(0L, 999999L),
        "latestAppVersionName" to latestAppVersionName.trim().take(20),
        "appUpdateUrl" to appUpdateUrl.trim().take(500),
        "appUpdateNotes" to appUpdateNotes.trim().take(300),
        "unlockedArchiveYears" to unlockedArchiveYears.distinct().take(25),
        "whatsappGroupLinks" to whatsappGroupLinks.filterKeys { it.isNotBlank() },
        "appVersion" to appVersion.trim().take(40),
        "minRequiredAppVersion" to minRequiredAppVersion.trim().take(40),
        "updatedByRole" to updatedByRole.trim().take(30),
        "stipendAttendanceThresholdPct" to stipendAttendanceThresholdPct.coerceIn(50L, 100L),
        "customDropdownOptions" to customDropdownOptions
            .filterKeys { it.isNotBlank() }
            .mapValues { (_, list) -> list.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(60) },
        "customGovtPortals" to customGovtPortals.take(40).map { it.toMap() },
        "teacherDataInputEnabled" to teacherDataInputEnabled,
        "examMarksBatchEntryEnabled" to examMarksBatchEntryEnabled,
        "govtPortalsEditEnabled" to govtPortalsEditEnabled,
        "offlineDocScannerEnabled" to offlineDocScannerEnabled,
        "classPromotionBulkToolsEnabled" to classPromotionBulkToolsEnabled,
        "schoolStatus" to normalizedSchoolStatus(),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AttendanceLog(
    @DocumentId val id: String = "",
    val schoolId: String = "",
    val academicYear: Long = 2026L,
    val classLevel: String = "Class 1",
    val dateKey: String = "",   // YYYY-MM-DD
    val monthKey: String = "",  // YYYY-MM
    val statuses: Map<String, String> = emptyMap(), // studentId -> P / A / L
    val markedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(targetSchoolId: String): Map<String, Any> = mapOf(
        "schoolId" to targetSchoolId.take(32),
        "academicYear" to academicYear.coerceIn(2020L, 2050L),
        "classLevel" to classLevel.trim().ifBlank { "Class 1" }.take(40),
        "dateKey" to dateKey.trim().take(16),
        "monthKey" to monthKey.trim().take(10),
        "statuses" to cleanStatusesMap(),
        "markedByName" to markedByName.trim().ifBlank { "Teacher" }.take(100),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "statuses" to cleanStatusesMap(),
        "markedByName" to markedByName.trim().ifBlank { "Teacher" }.take(100),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun cleanStatusesMap(): Map<String, String> = statuses.entries
        .filter { it.key.isNotBlank() && it.value in listOf(AttendanceCodes.PRESENT, AttendanceCodes.ABSENT, AttendanceCodes.LEAVE) }
        .take(2000)
        .associate { it.key.trim().take(64) to it.value }

    companion object {
        fun buildDocId(academicYear: Int, classLevel: String, dateKey: String): String {
            val safeClass = classLevel.trim().replace(Regex("[^a-zA-Z0-9]+"), "_")
            return "${academicYear}_${safeClass}_${dateKey}"
        }
    }
}

@Keep
@IgnoreExtraProperties
data class PendingChangeRequest(
    @DocumentId val id: String = "",
    val schoolId: String = "",
    val entityType: String = ChangeEntityTypes.STUDENT_UPDATE,
    val targetId: String = "",
    val submittedByDeviceId: String = "",
    val submittedByName: String = "",
    val summary: String = "",
    val detailsText: String = "",
    val payloadJson: String = "{}",
    val status: String = ChangeStatuses.PENDING,
    val reviewedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(targetSchoolId: String): Map<String, Any> = mapOf(
        "schoolId" to targetSchoolId.take(32),
        "entityType" to entityType.take(40),
        "targetId" to targetId.take(80),
        "submittedByDeviceId" to submittedByDeviceId.take(64),
        "submittedByName" to submittedByName.trim().ifBlank { "Teacher" }.take(100),
        "summary" to summary.trim().ifBlank { "Pending change" }.take(180),
        "detailsText" to detailsText.trim().take(800),
        "payloadJson" to payloadJson.take(180000),
        "status" to ChangeStatuses.PENDING,
        "reviewedByName" to "",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

object PendingPayloadCodec {
    private fun mapToJson(map: Map<String, String>): JSONObject {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj
    }

    private fun jsonToMap(obj: JSONObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val map = mutableMapOf<String, String>()
        obj.keys().forEach { k ->
            val v = obj.optString(k, "")
            if (v.isNotBlank()) map[k] = v
        }
        return map
    }

    fun encodeStudent(student: StudentRecord): String = JSONObject().apply {
        put("id", student.id)
        put("uniqueStudentId", student.uniqueStudentId)
        put("studentNameEn", student.studentNameEn)
        put("studentNameBn", student.studentNameBn)
        put("fatherNameEn", student.fatherNameEn)
        put("motherNameEn", student.motherNameEn)
        put("dateOfBirth", student.dateOfBirth)
        put("guardianPhone", student.guardianPhone)
        put("guardianMessagingApp", student.resolvedMessagingPlatform())
        put("address", student.effectiveAddress())
        put("photoBase64", if (student.drivePhotoFileId.isNotBlank()) "" else student.photoBase64)
        put("drivePhotoFileId", student.drivePhotoFileId)
        put("drivePhotoFolderId", student.drivePhotoFolderId)
        put("drivePhotoAccountEmail", student.drivePhotoAccountEmail)
        put("rollNumber", student.rollNumber)
        put("nextYearRollNumber", student.nextYearRollNumber)
        put("classLevel", student.classLevel)
        put("section", student.section)
        put("academicYear", student.academicYear)
        put("totalSchoolDays", student.totalSchoolDays)
        put("daysPresent", student.daysPresent)
        put("promotionStatus", student.promotionStatus)
        put("isDeleted", student.deleted)
        put("deletedAtMs", student.deletedAtMs)
        put("deletedBy", student.deletedBy)
        put("customValues", mapToJson(student.customValues))
        put("subjectValues", mapToJson(student.subjectValues))
        put("examResults", mapToJson(student.examResults))
        put("archivedMarks", mapToJson(student.archivedMarks))
        put("sectorNotes", mapToJson(student.sectorNotes))
    }.toString()

    fun decodeStudent(jsonStr: String): StudentRecord {
        val obj = JSONObject(jsonStr)
        return StudentRecord(
            id = obj.optString("id", ""),
            uniqueStudentId = obj.optString("uniqueStudentId", ""),
            studentNameEn = obj.optString("studentNameEn", ""),
            studentNameBn = obj.optString("studentNameBn", ""),
            fatherNameEn = obj.optString("fatherNameEn", ""),
            motherNameEn = obj.optString("motherNameEn", ""),
            dateOfBirth = obj.optString("dateOfBirth", ""),
            guardianPhone = obj.optString("guardianPhone", ""),
            guardianMessagingApp = MessagingPlatforms.normalize(obj.optString("guardianMessagingApp", MessagingPlatforms.WHATSAPP)),
            address = obj.optString("address", ""),
            photoBase64 = obj.optString("photoBase64", ""),
            drivePhotoFileId = obj.optString("drivePhotoFileId", ""),
            drivePhotoFolderId = obj.optString("drivePhotoFolderId", ""),
            drivePhotoAccountEmail = obj.optString("drivePhotoAccountEmail", ""),
            rollNumber = obj.optString("rollNumber", ""),
            nextYearRollNumber = obj.optString("nextYearRollNumber", ""),
            classLevel = obj.optString("classLevel", "Class 1"),
            section = obj.optString("section", ""),
            academicYear = obj.optLong("academicYear", 2026L),
            totalSchoolDays = obj.optLong("totalSchoolDays", 0L),
            daysPresent = obj.optLong("daysPresent", 0L),
            promotionStatus = obj.optString("promotionStatus", "Studying"),
            deleted = obj.optBoolean("isDeleted", false),
            deletedAtMs = obj.optLong("deletedAtMs", 0L),
            deletedBy = obj.optString("deletedBy", ""),
            customValues = jsonToMap(obj.optJSONObject("customValues")),
            subjectValues = jsonToMap(obj.optJSONObject("subjectValues")),
            examResults = jsonToMap(obj.optJSONObject("examResults")),
            archivedMarks = jsonToMap(obj.optJSONObject("archivedMarks")),
            sectorNotes = jsonToMap(obj.optJSONObject("sectorNotes"))
        )
    }

    fun encodeSubject(subject: SubjectDefinition): String = JSONObject().apply {
        put("id", subject.id)
        put("name", subject.name)
        put("gradeScope", subject.gradeScope)
        val arr = JSONArray()
        subject.fields.forEach { f ->
            arr.put(JSONObject().apply {
                put("fieldId", f.fieldId)
                put("label", f.label)
                put("fieldType", f.fieldType)
                put("maxMarks", f.maxMarks)
            })
        }
        put("fields", arr)
    }.toString()

    fun decodeSubject(jsonStr: String): SubjectDefinition {
        val obj = JSONObject(jsonStr)
        val arr = obj.optJSONArray("fields") ?: JSONArray()
        val fields = buildList {
            for (i in 0 until arr.length()) {
                val f = arr.getJSONObject(i)
                add(
                    SubjectFieldDef(
                        fieldId = f.optString("fieldId", ""),
                        label = f.optString("label", ""),
                        fieldType = f.optString("fieldType", CustomFieldTypes.NUMBER),
                        maxMarks = f.optLong("maxMarks", 100L)
                    )
                )
            }
        }
        return SubjectDefinition(
            id = obj.optString("id", ""),
            name = obj.optString("name", ""),
            gradeScope = obj.optString("gradeScope", GradeScopes.ALL_CLASSES),
            fields = fields
        )
    }

    fun encodeCustomField(field: CustomFieldDef): String = JSONObject().apply {
        put("id", field.id)
        put("category", field.category)
        put("label", field.label)
        put("fieldType", field.fieldType)
        put("resetsYearly", field.resetsYearly)
    }.toString()

    fun decodeCustomField(jsonStr: String): CustomFieldDef {
        val obj = JSONObject(jsonStr)
        return CustomFieldDef(
            id = obj.optString("id", ""),
            category = obj.optString("category", "General"),
            label = obj.optString("label", ""),
            fieldType = obj.optString("fieldType", CustomFieldTypes.TEXT),
            resetsYearly = obj.optBoolean("resetsYearly", false)
        )
    }

    fun encodeAttendanceLog(log: AttendanceLog): String = JSONObject().apply {
        put("id", log.id)
        put("academicYear", log.academicYear)
        put("classLevel", log.classLevel)
        put("dateKey", log.dateKey)
        put("monthKey", log.monthKey)
        put("markedByName", log.markedByName)
        put("statuses", mapToJson(log.statuses))
    }.toString()

    fun decodeAttendanceLog(jsonStr: String): AttendanceLog {
        val obj = JSONObject(jsonStr)
        return AttendanceLog(
            id = obj.optString("id", ""),
            academicYear = obj.optLong("academicYear", 2026L),
            classLevel = obj.optString("classLevel", "Class 1"),
            dateKey = obj.optString("dateKey", ""),
            monthKey = obj.optString("monthKey", ""),
            markedByName = obj.optString("markedByName", "Teacher"),
            statuses = jsonToMap(obj.optJSONObject("statuses"))
        )
    }

    fun encodeExamConfigs(configs: List<ExamTermConfig>): String {
        val arr = JSONArray()
        configs.forEach { exam ->
            val subArr = JSONArray()
            exam.subjects.forEach { sub ->
                subArr.put(JSONObject().apply {
                    put("subjectId", sub.subjectId)
                    put("subjectName", sub.subjectName)
                    put("classScope", sub.classScope)
                    put("fullMarks", sub.fullMarks)
                    put("passMarks", sub.passMarks)
                    put("highestMarkOverride", sub.highestMarkOverride)
                    if (sub.subjectCode.isNotBlank()) {
                        put("subjectCode", sub.subjectCode)
                    }
                    if (sub.aliasSubjectIds.isNotEmpty()) {
                        put("aliasSubjectIds", JSONArray(sub.aliasSubjectIds))
                    }
                })
            }
            arr.put(JSONObject().apply {
                put("examId", exam.examId)
                put("title", exam.title)
                put("subjects", subArr)
                put("publishedForGuardians", exam.publishedForGuardians)
            })
        }
        return arr.toString()
    }

    fun decodeExamConfigs(jsonStr: String): List<ExamTermConfig> {
        val arr = JSONArray(jsonStr)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val subArr = obj.optJSONArray("subjects") ?: JSONArray()
                val subs = buildList {
                    for (j in 0 until subArr.length()) {
                        val s = subArr.getJSONObject(j)
                        val aliasesArr = s.optJSONArray("aliasSubjectIds")
                        val aliases = buildList {
                            if (aliasesArr != null) {
                                for (k in 0 until aliasesArr.length()) {
                                    val a = aliasesArr.optString(k, "").trim()
                                    if (a.isNotBlank()) add(a)
                                }
                            }
                        }
                        add(
                            MarksheetSubjectSpec(
                                subjectId = s.optString("subjectId", ""),
                                subjectName = s.optString("subjectName", ""),
                                classScope = s.optString("classScope", GradeScopes.ALL_CLASSES),
                                fullMarks = s.optLong("fullMarks", 100L),
                                passMarks = s.optLong("passMarks", 33L),
                                highestMarkOverride = s.optLong("highestMarkOverride", 0L),
                                aliasSubjectIds = aliases,
                                subjectCode = s.optString("subjectCode", "")
                            )
                        )
                    }
                }
                add(
                    ExamTermConfig(
                        examId = obj.optString("examId", "exam_${i + 1}"),
                        title = obj.optString("title", "Exam ${i + 1}"),
                        subjects = subs,
                        publishedForGuardians = obj.optBoolean("publishedForGuardians", false)
                    )
                )
            }
        }
    }

    fun encodeBatchStudentUpdates(updatesByStudentId: Map<String, Map<String, Any>>): String {
        val root = JSONObject()
        updatesByStudentId.forEach { (stuId, fields) ->
            val fObj = JSONObject()
            fields.forEach { (k, v) ->
                when (v) {
                    is Map<*, *> -> {
                        val sub = JSONObject()
                        v.forEach { (mk, mv) ->
                            if (mk != null && mv != null) sub.put(mk.toString(), mv.toString())
                        }
                        fObj.put(k, sub)
                    }
                    is Number -> fObj.put(k, v.toLong())
                    else -> fObj.put(k, v.toString())
                }
            }
            root.put(stuId, fObj)
        }
        return root.toString()
    }

    fun decodeBatchStudentUpdates(jsonStr: String): Map<String, Map<String, Any>> {
        val root = JSONObject(jsonStr)
        val out = mutableMapOf<String, Map<String, Any>>()
        root.keys().forEach { stuId ->
            val fObj = root.getJSONObject(stuId)
            val fields = mutableMapOf<String, Any>()
            fObj.keys().forEach { k ->
                val raw = fObj.get(k)
                val expectString = k.startsWith("examResults.") ||
                    k.startsWith("subjectValues.") ||
                    k.startsWith("customValues.") ||
                    k.startsWith("sectorNotes.") ||
                    k in setOf("rollNumber", "nextYearRollNumber", "guardianPhone", "classLevel", "section", "promotionStatus")
                when (raw) {
                    is JSONObject -> {
                        fields[k] = jsonToMap(raw)
                    }
                    is Number -> fields[k] = if (expectString) raw.toString() else raw.toLong()
                    else -> fields[k] = raw.toString()
                }
            }
            out[stuId] = fields
        }
        return out
    }
}
