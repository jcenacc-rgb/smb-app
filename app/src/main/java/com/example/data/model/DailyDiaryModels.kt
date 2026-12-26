package com.example.data.model

import androidx.compose.runtime.Immutable
import com.google.firebase.firestore.FieldValue

object DailyDiaryScopes {
    const val CLASS = "CLASS"
    const val STUDENT = "STUDENT"

    fun normalize(raw: String?): String = when (raw?.trim()?.uppercase()) {
        STUDENT, "INDIVIDUAL", "PERSONAL" -> STUDENT
        else -> CLASS
    }
}

object DailyDiaryRoles {
    const val ADMIN = "ADMIN"
    const val TEACHER = "TEACHER"

    fun normalize(raw: String?): String = when (raw?.trim()?.uppercase()) {
        ADMIN -> ADMIN
        else -> TEACHER
    }
}

/**
 * Dual-scope Daily Diary entry stored strictly under:
 * `schools/{schoolId}/dailyDiaries/{diaryId}`
 *
 * - `CLASS`: targets all students matching `schoolId + academicYear + className (+ optional section)`
 * - `STUDENT`: targets ONLY the exact student document IDs inside `targetStudentIds`
 */
@Immutable
data class DailyDiaryRecord(
    val id: String = "",
    val schoolId: String = "",
    val scope: String = DailyDiaryScopes.CLASS,
    val academicYear: Long = 2026L,
    val className: String = "",
    val section: String = "",
    val subject: String = "",
    val date: String = "",
    val title: String = "",
    val body: String = "",
    val targetStudentIds: List<String> = emptyList(),
    val postedBy: String = "",
    val postedByUid: String = "",
    val postedByRole: String = DailyDiaryRoles.TEACHER,
    val postedByPhone: String = "",
    val postedByDeviceId: String = "",
    val seenByStudentIds: Map<String, Long> = emptyMap(),
    val appVersion: String = WriteVersionGuard.APP_WRITE_VERSION,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
) {
    fun normalizedScope(): String = DailyDiaryScopes.normalize(scope)

    fun isIndividual(): Boolean = normalizedScope() == DailyDiaryScopes.STUDENT

    fun isSeenByStudent(studentId: String): Boolean {
        val clean = studentId.trim()
        return clean.isNotEmpty() && (seenByStudentIds[clean] ?: 0L) > 0L
    }

    fun toWriteMap(
        targetSchoolId: String,
        includeCreatedAt: Boolean = false
    ): Map<String, Any> {
        val cleanSchool = normalizeSchoolId(targetSchoolId).take(32)
        val cleanScope = normalizedScope()
        val cleanTargets = if (cleanScope == DailyDiaryScopes.STUDENT) {
            targetStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(300)
        } else {
            emptyList()
        }
        val cleanDate = (HolidayCalendarEvaluator.normalizeIsoDate(date)
            ?: HolidayCalendarEvaluator.todayDhakaIso()).take(16)
        val nowMs = System.currentTimeMillis()
        return buildMap {
            put("schoolId", cleanSchool)
            put("scope", cleanScope)
            put("academicYear", if (academicYear > 0L) academicYear else 2026L)
            put("className", className.trim().take(50))
            put("section", section.trim().take(30))
            put("subject", subject.trim().take(100))
            put("date", cleanDate)
            put("title", title.trim().take(200))
            put("body", body.trim().take(3000))
            put("targetStudentIds", cleanTargets)
            put("postedBy", postedBy.trim().ifBlank { "Teacher" }.take(120))
            put("postedByUid", postedByUid.trim().take(128))
            put("postedByRole", DailyDiaryRoles.normalize(postedByRole))
            put("postedByPhone", TeacherProfile.normalizePhone(postedByPhone).take(30))
            put("postedByDeviceId", postedByDeviceId.trim().take(128))
            put("appVersion", WriteVersionGuard.APP_WRITE_VERSION)
            put("updatedAtMs", nowMs)
            put("updatedAt", FieldValue.serverTimestamp())
            if (includeCreatedAt) {
                put("seenByStudentIds", seenByStudentIds.filterKeys { it.isNotBlank() })
                put("createdAtMs", if (createdAtMs > 0L) createdAtMs else nowMs)
                put("createdAt", FieldValue.serverTimestamp())
            }
        }
    }
}

object DailyDiaryFilterHelper {

    /**
     * Strict visibility predicate for Student Profile & Guardian Portal views.
     * Ensures:
     * 1) `diary.schoolId` strictly equals `activeSchoolId`.
     * 2) `CLASS` diaries match `academicYear + className (+ optional section)`.
     * 3) `STUDENT` diaries match ONLY when `targetStudentIds` contains exact `student.id`.
     */
    fun isVisibleForStudent(
        diary: DailyDiaryRecord,
        activeSchoolId: String,
        student: StudentRecord
    ): Boolean {
        val cleanActiveSchool = normalizeSchoolId(activeSchoolId)
        val cleanDiarySchool = normalizeSchoolId(diary.schoolId)
        if (cleanActiveSchool.length < 2 || cleanDiarySchool != cleanActiveSchool) return false

        val studentSchool = normalizeSchoolId(student.schoolId)
        if (studentSchool.isNotBlank() && studentSchool != cleanActiveSchool) return false

        if (diary.academicYear > 0L && student.academicYear > 0L && diary.academicYear != student.academicYear) {
            return false
        }

        return when (diary.normalizedScope()) {
            DailyDiaryScopes.STUDENT -> {
                val sid = student.id.trim()
                sid.isNotBlank() && diary.targetStudentIds.any { it.trim() == sid }
            }
            else -> {
                val diaryClass = diary.className.trim()
                if (diaryClass.isBlank() || !diaryClass.equals(student.classLevel.trim(), ignoreCase = true)) {
                    false
                } else {
                    val diarySection = diary.section.trim()
                    diarySection.isBlank() || diarySection.equals(student.section.trim(), ignoreCase = true)
                }
            }
        }
    }

    fun filterForStudent(
        diaries: List<DailyDiaryRecord>,
        activeSchoolId: String,
        student: StudentRecord
    ): List<DailyDiaryRecord> = diaries
        .filter { isVisibleForStudent(it, activeSchoolId, student) }
        .sortedWith(
            compareByDescending<DailyDiaryRecord> { it.date }
                .thenByDescending { maxOf(it.updatedAtMs, it.createdAtMs) }
        )

    fun filterForSchool(
        diaries: List<DailyDiaryRecord>,
        activeSchoolId: String,
        academicYear: Long? = null,
        classFilter: String = "ALL",
        scopeFilter: String = "ALL"
    ): List<DailyDiaryRecord> {
        val cleanActive = normalizeSchoolId(activeSchoolId)
        if (cleanActive.length < 2) return emptyList()
        return diaries.filter { diary ->
            if (normalizeSchoolId(diary.schoolId) != cleanActive) return@filter false
            if (academicYear != null && academicYear > 0L && diary.academicYear > 0L && diary.academicYear != academicYear) {
                return@filter false
            }
            if (classFilter != "ALL" && !diary.className.trim().equals(classFilter.trim(), ignoreCase = true)) {
                return@filter false
            }
            if (scopeFilter != "ALL" && diary.normalizedScope() != DailyDiaryScopes.normalize(scopeFilter)) {
                return@filter false
            }
            true
        }.sortedWith(
            compareByDescending<DailyDiaryRecord> { it.date }
                .thenByDescending { maxOf(it.updatedAtMs, it.createdAtMs) }
        )
    }

    fun canEditOrDelete(
        diary: DailyDiaryRecord,
        activeSchoolId: String,
        isAdmin: Boolean,
        actorPhone: String,
        actorDeviceId: String,
        actorUid: String = ""
    ): Boolean {
        val cleanActive = normalizeSchoolId(activeSchoolId)
        if (cleanActive.length < 2 || normalizeSchoolId(diary.schoolId) != cleanActive) return false
        if (isAdmin) return true
        val cleanActorUid = actorUid.trim()
        val cleanAuthorUid = diary.postedByUid.trim()
        if (cleanActorUid.isNotBlank() && cleanAuthorUid.isNotBlank() && cleanActorUid == cleanAuthorUid) {
            return true
        }
        val normActorPhone = actorPhone.trim()
        val normAuthorPhone = diary.postedByPhone.trim()
        if (normActorPhone.isNotBlank() && normAuthorPhone.isNotBlank() &&
            PinSecurityHelper.phonesEquivalent(normAuthorPhone, normActorPhone)
        ) {
            return true
        }
        val cleanActorDevice = actorDeviceId.trim()
        val cleanAuthorDevice = diary.postedByDeviceId.trim()
        return cleanActorDevice.isNotBlank() && cleanAuthorDevice.isNotBlank() && cleanActorDevice == cleanAuthorDevice
    }

    fun validateForSave(diary: DailyDiaryRecord): String? {
        if (diary.title.trim().isBlank()) return "শিরোনাম লিখুন (Title is required)."
        if (diary.body.trim().isBlank()) return "ডায়েরির বিবরণ লিখুন (Details are required)."
        return when (diary.normalizedScope()) {
            DailyDiaryScopes.STUDENT -> {
                if (diary.targetStudentIds.none { it.trim().isNotBlank() }) {
                    "অন্তত একজন শিক্ষার্থী নির্বাচন করুন (Select at least one student)."
                } else null
            }
            else -> {
                if (diary.className.trim().isBlank()) {
                    "শ্রেণি নির্বাচন করুন (Select a class)."
                } else null
            }
        }
    }
}
