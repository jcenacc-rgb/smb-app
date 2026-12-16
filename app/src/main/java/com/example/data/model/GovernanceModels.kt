package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale
import kotlin.math.roundToInt

object TeacherApprovalStatuses {
    const val PENDING = "PENDING"
    const val APPROVED = "APPROVED"
    const val REJECTED = "REJECTED"

    /**
     * Existing/legacy teachers without an approvalStatus field MUST default to APPROVED
     * so no existing user is ever locked out after updating.
     */
    fun normalize(raw: String?): String = when (raw?.trim()?.uppercase(Locale.US)) {
        PENDING -> PENDING
        REJECTED -> REJECTED
        else -> APPROVED
    }
}

object AuditActionTypes {
    const val MARKS_SAVE = "MARKS_SAVE"
    const val BATCH_MARKS_SAVE = "BATCH_MARKS_SAVE"
    const val MARKS_IMPORT = "MARKS_IMPORT"
    const val SUBJECT_CONFIG_SAVE = "SUBJECT_CONFIG_SAVE"
    const val SUBJECT_CODE_CHANGE = "SUBJECT_CODE_CHANGE"
    const val MARKS_ARCHIVE_RESTORE = "MARKS_ARCHIVE_RESTORE"
    const val STUDENT_CREATE = "STUDENT_CREATE"
    const val STUDENT_UPDATE = "STUDENT_UPDATE"
    const val STUDENT_SOFT_DELETE = "STUDENT_SOFT_DELETE"
    const val STUDENT_RESTORE = "STUDENT_RESTORE"
    const val STUDENT_ID_MIGRATION = "STUDENT_ID_MIGRATION"
    const val TEACHER_APPROVAL = "TEACHER_APPROVAL"
    const val TEACHER_PROFILE_UPDATE = "TEACHER_PROFILE_UPDATE"
    const val SNAPSHOT_ROLLBACK = "SNAPSHOT_ROLLBACK"
    const val PIN_APPROVED = "PIN_APPROVED"
    const val PIN_RESET = "PIN_RESET"
    const val PIN_REJECTED = "PIN_REJECTED"
    const val PIN_FORCE_LOGOUT = "PIN_FORCE_LOGOUT"
}

@Keep
@IgnoreExtraProperties
data class StudentMarkRecord(
    @DocumentId val id: String = "",
    val schoolId: String = "",
    val studentDocId: String = "",
    val uniqueStudentId: String = "",
    val academicYear: Long = 2026L,
    val marks: Map<String, String> = emptyMap(),
    val updatedByName: String = "",
    val updatedAtMs: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateOrUpdateMap(targetSchoolId: String): Map<String, Any> = mapOf(
        "schoolId" to targetSchoolId.take(32),
        "studentDocId" to studentDocId.ifBlank { id }.take(80),
        "uniqueStudentId" to uniqueStudentId.trim().take(32),
        "academicYear" to academicYear.coerceIn(2020L, 2050L),
        "marks" to marks.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .take(500)
            .associate { it.key.trim().take(90) to it.value.trim().take(30) },
        "updatedByName" to updatedByName.trim().take(100),
        "updatedAtMs" to if (updatedAtMs > 0L) updatedAtMs else System.currentTimeMillis(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val schoolId: String = "",
    val actorName: String = "",
    val actorRole: String = TeacherRoles.USER,
    val actionType: String = AuditActionTypes.MARKS_SAVE,
    val targetId: String = "",
    val summary: String = "",
    val beforePayloadJson: String = "",
    val afterPayloadJson: String = "",
    val undone: Boolean = false,
    val createdAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(targetSchoolId: String): Map<String, Any> = mapOf(
        "schoolId" to targetSchoolId.take(32),
        "actorName" to actorName.trim().ifBlank { "Teacher" }.take(100),
        "actorRole" to if (actorRole.equals(TeacherRoles.ADMIN, ignoreCase = true)) TeacherRoles.ADMIN else TeacherRoles.USER,
        "actionType" to actionType.trim().take(48),
        "targetId" to targetId.trim().take(80),
        "summary" to summary.trim().ifBlank { "Update" }.take(240),
        "beforePayloadJson" to beforePayloadJson.take(180000),
        "afterPayloadJson" to afterPayloadJson.take(180000),
        "undone" to undone,
        "createdAtMs" to if (createdAtMs > 0L) createdAtMs else System.currentTimeMillis(),
        "createdAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class SystemSnapshotEntry(
    @DocumentId val id: String = "",
    val schoolId: String = "",
    val title: String = "",
    val createdByName: String = "",
    val payloadJson: String = "{}",
    val studentCount: Long = 0L,
    val rolledBack: Boolean = false,
    val createdAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(targetSchoolId: String): Map<String, Any> = mapOf(
        "schoolId" to targetSchoolId.take(32),
        "title" to title.trim().ifBlank { "System Restore Point" }.take(160),
        "createdByName" to createdByName.trim().ifBlank { "Teacher" }.take(100),
        "payloadJson" to payloadJson.take(450000),
        "studentCount" to studentCount.coerceAtLeast(0L),
        "rolledBack" to rolledBack,
        "createdAtMs" to if (createdAtMs > 0L) createdAtMs else System.currentTimeMillis(),
        "createdAt" to FieldValue.serverTimestamp()
    )
}

object MarkValidation {
    fun validatePartsOrTotal(
        contRaw: String = "",
        sumRaw: String = "",
        totalRaw: String = "",
        fullMarks: Long,
        subjectName: String = ""
    ): String? {
        val safeFull = fullMarks.coerceIn(1L, 1000L)
        val label = if (subjectName.isBlank()) "This subject" else subjectName
        val cleanCont = contRaw.trim()
        val cleanSum = sumRaw.trim()
        val cleanTotal = totalRaw.trim()

        val contAbsent = StudentRecord.isAbsentMark(cleanCont)
        val sumAbsent = StudentRecord.isAbsentMark(cleanSum)
        val totalAbsent = StudentRecord.isAbsentMark(cleanTotal)

        if (contAbsent && (sumAbsent || cleanSum.isBlank())) return null
        if (sumAbsent && (contAbsent || cleanCont.isBlank())) return null
        if (totalAbsent && cleanCont.isBlank() && cleanSum.isBlank()) return null

        if (cleanCont.isNotBlank() && !contAbsent) {
            val cont = cleanCont.toDoubleOrNull()
                ?: return "$label: Continuous marks must be a valid number."
            if (cont < 0.0) return "$label: Marks cannot be negative."
            if (cont > safeFull.toDouble()) {
                return "$label: Continuous marks (${formatNum(cont)}) cannot exceed Full Marks ($safeFull)."
            }
        }
        if (cleanSum.isNotBlank() && !sumAbsent) {
            val sum = cleanSum.toDoubleOrNull()
                ?: return "$label: Summative marks must be a valid number."
            if (sum < 0.0) return "$label: Marks cannot be negative."
            if (sum > safeFull.toDouble()) {
                return "$label: Summative marks (${formatNum(sum)}) cannot exceed Full Marks ($safeFull)."
            }
        }
        if (cleanCont.isNotBlank() || cleanSum.isNotBlank()) {
            val cNum = if (contAbsent) 0.0 else (cleanCont.toDoubleOrNull() ?: 0.0)
            val sNum = if (sumAbsent) 0.0 else (cleanSum.toDoubleOrNull() ?: 0.0)
            val combined = cNum + sNum
            if (combined > safeFull.toDouble() + 0.001) {
                return "$label: Total (${formatNum(combined)}) exceeds Full Marks ($safeFull)!"
            }
            return null
        }

        if (cleanTotal.isNotBlank() && !totalAbsent) {
            val total = cleanTotal.toDoubleOrNull()
                ?: return "$label: Marks must be a valid number."
            if (total < 0.0) return "$label: Marks cannot be negative."
            if (total > safeFull.toDouble() + 0.001) {
                return "$label: Obtained marks (${formatNum(total)}) exceed Full Marks ($safeFull)!"
            }
        }
        return null
    }

    private fun formatNum(value: Double): String {
        val rounded = value.roundToInt().toDouble()
        return if (kotlin.math.abs(value - rounded) < 0.01) rounded.toInt().toString()
        else String.format(Locale.US, "%.1f", value)
    }
}

data class ResolvedSignatures(
    val classTeacherName: String = "",
    val classTeacherDesignation: String = "",
    val headTeacherName: String = "",
    val headTeacherDesignation: String = ""
)

object TeacherSignatureResolver {
    fun resolve(
        teachers: List<SchoolTeacherMember>,
        classLevel: String
    ): ResolvedSignatures {
        val approved = teachers.filter {
            TeacherApprovalStatuses.normalize(it.approvalStatus) == TeacherApprovalStatuses.APPROVED
        }
        val cleanClass = classLevel.trim()
        val classTeacher = approved.firstOrNull {
            it.classTeacherOf.trim().equals(cleanClass, ignoreCase = true)
        }
        val headTeacher = approved.firstOrNull { member ->
            val des = member.designation.trim().lowercase(Locale.US)
            des.contains("প্রধান") ||
                des.contains("head teacher") ||
                des.contains("headmaster") ||
                des.contains("head mistress") ||
                des.contains("headmistress") ||
                des.contains("principal")
        }
        return ResolvedSignatures(
            classTeacherName = classTeacher?.effectiveDisplayName().orEmpty(),
            classTeacherDesignation = classTeacher?.designation?.trim().orEmpty(),
            headTeacherName = headTeacher?.effectiveDisplayName().orEmpty(),
            headTeacherDesignation = headTeacher?.designation?.trim().orEmpty()
        )
    }
}

object StudentUniqueIdGenerator {
    private val ID_REGEX = Regex("""^STU_(\d{4})_(\d{1,6})$""", RegexOption.IGNORE_CASE)

    fun formatId(year: Int, sequence1Based: Int): String {
        val safeYear = year.coerceIn(2020, 2099)
        val seq = sequence1Based.coerceAtLeast(1)
        return "STU_${safeYear}_${seq.toString().padStart(3, '0')}"
    }

    fun nextAvailableId(existingStudents: List<StudentRecord>, year: Int): String {
        var maxSeq = 0
        existingStudents.forEach { stu ->
            val match = ID_REGEX.matchEntire(stu.uniqueStudentId.trim())
            if (match != null) {
                val idYear = match.groupValues[1].toIntOrNull()
                val seq = match.groupValues[2].toIntOrNull() ?: 0
                if (idYear == year && seq > maxSeq) {
                    maxSeq = seq
                }
            }
        }
        return formatId(year, maxSeq + 1)
    }
}

object SubjectCodeHelper {
    fun classSuffix(classLevelOrScope: String): String {
        val clean = classLevelOrScope.trim().lowercase(Locale.US)
        return when {
            clean.contains("pre") || clean.contains("প্রাক") -> "0"
            clean.contains("1") -> "1"
            clean.contains("2") -> "2"
            clean.contains("3") -> "3"
            clean.contains("4") -> "4"
            clean.contains("5") -> "5"
            else -> "1"
        }
    }

    fun sanitizeBaseCode(raw: String): String =
        raw.trim().lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "")
            .take(16)

    fun suggestBaseCode(subjectName: String, classLevelOrScope: String = "Class 1"): String {
        val name = subjectName.trim().lowercase(Locale.US)
        val prefix = when {
            name.contains("বাংলা") || name.contains("bangla") || name.contains("bengali") -> {
                if (name.contains("বিশ্ব") || name.contains("bgs") || name.contains("samaj")) "g" else "b"
            }
            name.contains("ইংরেজি") || name.contains("english") -> "e"
            name.contains("গণিত") || name.contains("math") -> "m"
            name.contains("বিজ্ঞান") || name.contains("science") -> "s"
            name.contains("বিশ্বপরিচয়") || name.contains("বিশ্ব পরিচয়") || name.contains("social") || name.contains("bgs") -> "g"
            name.contains("ধর্ম") || name.contains("ইসলাম") || name.contains("হিন্দু") || name.contains("relig") || name.contains("moral") -> "r"
            name.contains("শারীরিক") || name.contains("physical") || name.contains("health") -> "p"
            name.contains("শিল্প") || name.contains("চারু") || name.contains("art") || name.contains("craft") -> "a"
            name.contains("সংগীত") || name.contains("music") || name.contains("co-curricular") -> "c"
            else -> {
                val ascii = name.replace(Regex("[^a-z0-9]+"), "")
                ascii.take(2).ifBlank { "sub" }
            }
        }
        val suffix = classSuffix(classLevelOrScope)
        return if (prefix.lastOrNull()?.isDigit() == true) prefix else "$prefix$suffix"
    }

    fun termNumber2Digits(
        examId: String,
        examTitle: String = "",
        examIndex: Int? = null
    ): String {
        val cleanId = examId.trim().lowercase(Locale.US)
        when (cleanId) {
            "exam_1", "term_1", "1", "01", "first", "1st" -> return "01"
            "exam_2", "term_2", "2", "02", "second", "2nd", "half", "mid" -> return "02"
            "exam_3", "term_3", "3", "03", "third", "3rd", "final", "annual", "barshik" -> return "03"
        }

        val combined = "$cleanId ${examTitle.trim().lowercase(Locale.US)}"
        when {
            combined.contains("তৃতীয়") ||
                combined.contains("তৃতীয়") ||
                combined.contains("৩য়") ||
                combined.contains("৩য়") ||
                combined.contains("বার্ষিক") ||
                combined.contains("third") ||
                combined.contains("3rd") ||
                combined.contains("final") ||
                combined.contains("annual") ||
                combined.contains("barshik") ||
                combined.contains("exam_3") ||
                combined.contains("term_3") -> return "03"

            combined.contains("দ্বিতীয়") ||
                combined.contains("দ্বিতীয়") ||
                combined.contains("২য়") ||
                combined.contains("২য়") ||
                combined.contains("অর্ধ") ||
                combined.contains("second") ||
                combined.contains("2nd") ||
                combined.contains("half") ||
                combined.contains("mid") ||
                combined.contains("exam_2") ||
                combined.contains("term_2") -> return "02"

            combined.contains("প্রথম") ||
                combined.contains("১ম") ||
                combined.contains("first") ||
                combined.contains("1st") ||
                combined.contains("exam_1") ||
                combined.contains("term_1") -> return "01"
        }

        if (examIndex != null && examIndex >= 0) {
            return (examIndex + 1).coerceIn(1, 99).toString().padStart(2, '0')
        }

        val digits = Regex("""0*([1-9][0-9]?)""").find(cleanId)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: cleanId.filter { it.isDigit() }.toIntOrNull()
            ?: 1
        return digits.coerceIn(1, 99).toString().padStart(2, '0')
    }

    fun buildTermUniqueCode(
        baseCode: String,
        examId: String,
        academicYear: Int = 2026,
        examTitle: String = "",
        examIndex: Int? = null
    ): String {
        val cleanBase = sanitizeBaseCode(baseCode)
        if (cleanBase.isBlank()) return ""
        val termPart = termNumber2Digits(examId = examId, examTitle = examTitle, examIndex = examIndex)
        val safeYear = academicYear.coerceIn(2020, 2099)
        return "${cleanBase}_${termPart}_${safeYear}"
    }

    fun extractBaseCode(codeOrBase: String): String {
        val clean = codeOrBase.trim().lowercase(Locale.US)
        val match = Regex("""^([a-z0-9]+)_(0[1-9]|[1-9][0-9])_\d{4}$""").matchEntire(clean)
        return match?.groupValues?.get(1) ?: sanitizeBaseCode(clean)
    }
}
