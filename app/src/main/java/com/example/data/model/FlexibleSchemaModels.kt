package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.UUID

object GradeScopes {
    const val ALL_CLASSES = "All Classes"
    const val GRADES_PRE_TO_2 = "Pre-Primary - Class 2"
    const val GRADES_3_TO_5 = "Class 3 - Class 5"

    val SINGLE_CLASSES = listOf(
        "Pre-Primary",
        "Class 1",
        "Class 2",
        "Class 3",
        "Class 4",
        "Class 5"
    )

    val ALL = SINGLE_CLASSES + listOf(
        ALL_CLASSES,
        GRADES_PRE_TO_2,
        GRADES_3_TO_5
    )
}

object CustomFieldTypes {
    const val TEXT = "TEXT"
    const val NUMBER = "NUMBER"
    const val YES_NO = "YES_NO"
    const val LEVEL = "LEVEL"

    // CustomFieldDef types strictly match firestore.rules ['TEXT', 'NUMBER', 'YES_NO']
    val ALL = listOf(TEXT, NUMBER, YES_NO)

    // Subject assessment field types
    val SUBJECT_TYPES = listOf(NUMBER, LEVEL, YES_NO, TEXT)

    val SKILL_LEVEL_OPTIONS = listOf("Mastered", "Good", "Average", "Needs Help")

    fun label(type: String): String = when (type) {
        NUMBER -> "Marks / Number"
        LEVEL -> "Skill Level"
        YES_NO -> "Yes / No"
        else -> "Text / Note"
    }
}

object CustomFieldCategories {
    val SUGGESTED = listOf(
        "General",
        "Birth & Health",
        "Family & Guardian",
        "Stipend & Books",
        "Co-Curricular"
    )
}

fun generateShortId(prefix: String): String =
    "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(10)}"

fun normalizeRoomCode(raw: String): String {
    val cleaned = raw.trim().uppercase()
        .replace(Regex("[^A-Z0-9_\\-]+"), "-")
        .trim('-', '_')
        .take(40)
    return if (cleaned.length >= 2) cleaned else ""
}

@Keep
@IgnoreExtraProperties
data class SubjectFieldDef(
    val fieldId: String = "",
    val label: String = "",
    val fieldType: String = CustomFieldTypes.NUMBER,
    val maxMarks: Long = 100L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "fieldId" to fieldId.ifBlank { generateShortId("sf") }.take(40),
        "label" to label.trim().take(80),
        "fieldType" to if (fieldType in CustomFieldTypes.SUBJECT_TYPES) fieldType else CustomFieldTypes.NUMBER,
        "maxMarks" to maxMarks.coerceIn(0L, 1000L)
    )
}

@Keep
@IgnoreExtraProperties
data class SubjectDefinition(
    @DocumentId val id: String = "",
    val userId: String = "",
    val schoolId: String = "",
    val name: String = "",
    val gradeScope: String = GradeScopes.GRADES_3_TO_5,
    val fields: List<SubjectFieldDef> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun coveredClasses(): List<String> = when (gradeScope.trim()) {
        GradeScopes.ALL_CLASSES, "" -> GradeScopes.SINGLE_CLASSES
        GradeScopes.GRADES_PRE_TO_2 -> listOf("Pre-Primary", "Class 1", "Class 2")
        GradeScopes.GRADES_3_TO_5 -> listOf("Class 3", "Class 4", "Class 5")
        else -> {
            val parts = gradeScope.split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }
            if (parts.isEmpty()) GradeScopes.SINGLE_CLASSES else parts
        }
    }

    fun appliesToClass(classLevel: String): Boolean =
        coveredClasses().any { it.equals(classLevel.trim(), ignoreCase = true) }

    fun scopedExcluding(excludedClass: String): SubjectDefinition? {
        val remaining = coveredClasses().filterNot { it.equals(excludedClass.trim(), ignoreCase = true) }
        if (remaining.isEmpty()) return null
        val remSet = remaining.toSet()
        val canonicalScope = when {
            remaining.size == 1 -> remaining.first()
            remSet == GradeScopes.SINGLE_CLASSES.toSet() -> GradeScopes.ALL_CLASSES
            remSet == setOf("Pre-Primary", "Class 1", "Class 2") -> GradeScopes.GRADES_PRE_TO_2
            remSet == setOf("Class 3", "Class 4", "Class 5") -> GradeScopes.GRADES_3_TO_5
            else -> remaining.joinToString(", ")
        }
        return copy(gradeScope = canonicalScope.take(58))
    }

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name.trim().take(80),
        "gradeScope" to gradeScope.trim().ifBlank { GradeScopes.ALL_CLASSES }.take(58),
        "fields" to fields.take(30).map { it.toMap() },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toCreateMapForSchool(targetSchoolId: String): Map<String, Any> = mapOf(
        "schoolId" to targetSchoolId.take(32),
        "name" to name.trim().take(80),
        "gradeScope" to gradeScope.trim().ifBlank { GradeScopes.ALL_CLASSES }.take(58),
        "fields" to fields.take(30).map { it.toMap() },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(80),
        "gradeScope" to gradeScope.trim().ifBlank { GradeScopes.ALL_CLASSES }.take(58),
        "fields" to fields.take(30).map { it.toMap() },
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CustomFieldDef(
    @DocumentId val id: String = "",
    val userId: String = "",
    val schoolId: String = "",
    val category: String = "General",
    val label: String = "",
    val fieldType: String = CustomFieldTypes.TEXT,
    val resetsYearly: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "category" to category.trim().ifBlank { "General" }.take(60),
        "label" to label.trim().take(80),
        "fieldType" to if (fieldType in CustomFieldTypes.ALL) fieldType else CustomFieldTypes.TEXT,
        "resetsYearly" to resetsYearly,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toCreateMapForSchool(targetSchoolId: String): Map<String, Any> = mapOf(
        "schoolId" to targetSchoolId.take(32),
        "category" to category.trim().ifBlank { "General" }.take(60),
        "label" to label.trim().take(80),
        "fieldType" to if (fieldType in CustomFieldTypes.ALL) fieldType else CustomFieldTypes.TEXT,
        "resetsYearly" to resetsYearly,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "category" to category.trim().ifBlank { "General" }.take(60),
        "label" to label.trim().take(80),
        "fieldType" to if (fieldType in CustomFieldTypes.ALL) fieldType else CustomFieldTypes.TEXT,
        "resetsYearly" to resetsYearly,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

object NoticeAudienceTypes {
    const val ALL_SCHOOL = "ALL_SCHOOL"
    const val TEACHERS_ONLY = "TEACHERS_ONLY"
    const val CLASS = "CLASS"
    const val INDIVIDUAL = "INDIVIDUAL"
    const val SELECTED_STUDENTS = "SELECTED_STUDENTS"
    const val FAILED_STUDENTS = "FAILED_STUDENTS"
    const val ABSENT_IRREGULAR = "ABSENT_IRREGULAR"

    val ALL = setOf(
        ALL_SCHOOL,
        TEACHERS_ONLY,
        CLASS,
        INDIVIDUAL,
        SELECTED_STUDENTS,
        FAILED_STUDENTS,
        ABSENT_IRREGULAR
    )
}

@Keep
@IgnoreExtraProperties
data class ParentNotice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val schoolId: String = "",
    val audienceType: String = NoticeAudienceTypes.ALL_SCHOOL, // ALL_SCHOOL, TEACHERS_ONLY, CLASS, INDIVIDUAL, SELECTED_STUDENTS, FAILED_STUDENTS, ABSENT_IRREGULAR
    val targetLabel: String = "",
    val targetClass: String = "",
    val targetStudentId: String = "",
    val targetGuardianPhone: String = "",
    val targetStudentIds: List<String> = emptyList(),
    val targetGuardianPhones: List<String> = emptyList(),
    val recipientCount: Long = 1L,
    val channel: String = "IN_APP", // IN_APP, SMS, WHATSAPP, IMO, SHARE
    val title: String = "",
    val messageBody: String = "",
    val sentByName: String = "",
    val createdAtMs: Long = 0L,
    val expiresAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val SEVEN_DAYS_MS: Long = 7L * 24L * 60L * 60L * 1000L

        fun normalizePhoneDigits(raw: String): String {
            val digits = raw.filter { it.isDigit() }
            if (digits.isBlank()) return ""
            val bdLocal = when {
                digits.length == 13 && digits.startsWith("880") -> "0${digits.substring(3)}"
                digits.length == 10 && digits.startsWith("1") -> "0$digits"
                digits.length > 11 -> digits.takeLast(11)
                else -> digits
            }
            return bdLocal
        }

        fun phonesMatch(a: String, b: String): Boolean {
            val na = normalizePhoneDigits(a)
            val nb = normalizePhoneDigits(b)
            return na.isNotBlank() && na == nb
        }
    }

    fun effectiveCreatedAtMs(): Long =
        if (createdAtMs > 0L) createdAtMs else (createdAt?.toDate()?.time ?: 0L)

    fun toCreateMap(uid: String): Map<String, Any> {
        val nowMs = createdAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
        val expMs = expiresAt.takeIf { it > 0L } ?: (nowMs + SEVEN_DAYS_MS)
        val cleanAudience = if (audienceType in NoticeAudienceTypes.ALL) audienceType else NoticeAudienceTypes.ALL_SCHOOL
        return mapOf(
            "userId" to uid,
            "audienceType" to cleanAudience,
            "targetLabel" to targetLabel.trim().ifBlank { "Parents" }.take(120),
            "targetClass" to targetClass.trim().take(60),
            "targetStudentId" to targetStudentId.trim().take(128),
            "targetGuardianPhone" to normalizePhoneDigits(targetGuardianPhone).take(40),
            "targetStudentIds" to targetStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(500),
            "targetGuardianPhones" to targetGuardianPhones.map { normalizePhoneDigits(it) }.filter { it.isNotBlank() }.distinct().take(500),
            "recipientCount" to recipientCount.coerceIn(0L, 1000L),
            "channel" to if (channel in listOf("IN_APP", "SMS", "WHATSAPP", "IMO", "SHARE")) channel else "IN_APP",
            "title" to title.trim().take(120),
            "messageBody" to messageBody.trim().take(1500),
            "createdAtMs" to nowMs,
            "expiresAt" to expMs,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun toCreateMapForSchool(targetSchoolId: String, senderName: String): Map<String, Any> {
        val nowMs = createdAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
        val expMs = expiresAt.takeIf { it > 0L } ?: (nowMs + SEVEN_DAYS_MS)
        val cleanAudience = if (audienceType in NoticeAudienceTypes.ALL) audienceType else NoticeAudienceTypes.ALL_SCHOOL
        val normPhone = normalizePhoneDigits(targetGuardianPhone)
        val cleanIds = targetStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(500)
        val cleanPhones = targetGuardianPhones.map { normalizePhoneDigits(it) }.filter { it.isNotBlank() }.distinct().take(500)
        return mapOf(
            "schoolId" to targetSchoolId.take(32),
            "audienceType" to cleanAudience,
            "targetLabel" to targetLabel.trim().ifBlank { "Parents" }.take(120),
            "targetClass" to targetClass.trim().take(60),
            "targetStudentId" to targetStudentId.trim().take(128),
            "targetGuardianPhone" to normPhone.take(40),
            "targetStudentIds" to cleanIds,
            "targetGuardianPhones" to cleanPhones,
            "recipientCount" to recipientCount.coerceIn(0L, 1000L),
            "channel" to if (channel in listOf("IN_APP", "SMS", "WHATSAPP", "IMO", "SHARE")) channel else "IN_APP",
            "title" to title.trim().take(120),
            "messageBody" to messageBody.trim().take(1500),
            "sentByName" to senderName.trim().ifBlank { "Teacher" }.take(100),
            "createdAtMs" to nowMs,
            "expiresAt" to expMs,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun toUpdateMap(): Map<String, Any> {
        val cleanAudience = if (audienceType in NoticeAudienceTypes.ALL) audienceType else NoticeAudienceTypes.ALL_SCHOOL
        val map = mutableMapOf<String, Any>(
            "audienceType" to cleanAudience,
            "targetLabel" to targetLabel.trim().ifBlank { "Parents" }.take(120),
            "targetClass" to targetClass.trim().take(60),
            "targetStudentId" to targetStudentId.trim().take(128),
            "targetGuardianPhone" to normalizePhoneDigits(targetGuardianPhone).take(40),
            "targetStudentIds" to targetStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(500),
            "targetGuardianPhones" to targetGuardianPhones.map { normalizePhoneDigits(it) }.filter { it.isNotBlank() }.distinct().take(500),
            "recipientCount" to recipientCount.coerceIn(0L, 1000L),
            "channel" to if (channel in listOf("IN_APP", "SMS", "WHATSAPP", "IMO", "SHARE")) channel else "IN_APP",
            "title" to title.trim().take(120),
            "messageBody" to messageBody.trim().take(1500),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (expiresAt > 0L) {
            map["expiresAt"] = expiresAt
        }
        return map
    }
}

object NoticeBoardFilterHelper {
    /**
     * Fresh-Cutoff & 7-Day Auto-Expiration:
     * Only displays notices that explicitly carry an `expiresAt` timestamp (> 0)
     * and are still within their active 7-day window (`nowMs <= expiresAt`).
     * Legacy/historical notices missing `expiresAt` remain safely untouched in Firestore
     * while staying automatically hidden from all active Notice Boards.
     */
    fun isActiveFreshNotice(
        notice: ParentNotice,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val exp = notice.expiresAt
        return exp > 0L && nowMs <= exp
    }

    fun isVisibleForTeacherOrAdmin(
        notice: ParentNotice,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean = isActiveFreshNotice(notice, nowMs)

    fun isVisibleForGuardian(
        notice: ParentNotice,
        guardianChildren: List<StudentRecord>,
        guardianPhone: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!isActiveFreshNotice(notice, nowMs)) return false
        val type = notice.audienceType.trim().uppercase()
        return when (type) {
            NoticeAudienceTypes.ALL_SCHOOL -> true
            NoticeAudienceTypes.TEACHERS_ONLY -> false
            NoticeAudienceTypes.CLASS -> {
                val resolvedClass = resolveClassTarget(notice)
                if (resolvedClass.isBlank()) {
                    false
                } else {
                    guardianChildren.any { it.classLevel.trim().equals(resolvedClass, ignoreCase = true) }
                }
            }
            NoticeAudienceTypes.INDIVIDUAL,
            NoticeAudienceTypes.SELECTED_STUDENTS,
            NoticeAudienceTypes.FAILED_STUDENTS,
            NoticeAudienceTypes.ABSENT_IRREGULAR -> matchesTargetStudentsOrGuardian(
                notice = notice,
                guardianChildren = guardianChildren,
                guardianPhone = guardianPhone
            )
            else -> false
        }
    }

    fun filterForTeacherOrAdmin(
        notices: List<ParentNotice>,
        nowMs: Long = System.currentTimeMillis()
    ): List<ParentNotice> = notices
        .filter { isVisibleForTeacherOrAdmin(it, nowMs) }
        .sortedByDescending { it.effectiveCreatedAtMs() }

    fun filterForGuardian(
        notices: List<ParentNotice>,
        guardianChildren: List<StudentRecord>,
        guardianPhone: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): List<ParentNotice> = notices
        .filter { isVisibleForGuardian(it, guardianChildren, guardianPhone, nowMs) }
        .sortedByDescending { it.effectiveCreatedAtMs() }

    fun resolveClassTarget(notice: ParentNotice): String {
        val explicit = notice.targetClass.trim()
        if (explicit.isNotBlank()) return explicit
        val label = notice.targetLabel.trim()
        return GradeScopes.SINGLE_CLASSES.firstOrNull { cls ->
            label.contains(cls, ignoreCase = true)
        }.orEmpty()
    }

    private fun matchesTargetStudentsOrGuardian(
        notice: ParentNotice,
        guardianChildren: List<StudentRecord>,
        guardianPhone: String
    ): Boolean {
        if (guardianChildren.isEmpty()) return false
        val targetId = notice.targetStudentId.trim()
        val extraIds = notice.targetStudentIds.asSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()
        val targetPhoneNorm = ParentNotice.normalizePhoneDigits(notice.targetGuardianPhone)
        val extraPhonesNorm = notice.targetGuardianPhones.asSequence()
            .map { ParentNotice.normalizePhoneDigits(it) }
            .filter { it.isNotBlank() }
            .toSet()
        val loginPhoneNorm = ParentNotice.normalizePhoneDigits(guardianPhone)

        val hasExplicitTarget = targetId.isNotBlank() ||
            extraIds.isNotEmpty() ||
            targetPhoneNorm.isNotBlank() ||
            extraPhonesNorm.isNotEmpty()

        if (!hasExplicitTarget) return false

        val childMatch = guardianChildren.any { child ->
            val cid = child.id.trim()
            val idHit = (targetId.isNotBlank() && cid == targetId) ||
                (cid.isNotBlank() && cid in extraIds)
            val phoneHit = (targetPhoneNorm.isNotBlank() && ParentNotice.phonesMatch(child.guardianPhone, targetPhoneNorm)) ||
                (extraPhonesNorm.isNotEmpty() && ParentNotice.normalizePhoneDigits(child.guardianPhone) in extraPhonesNorm)
            idHit || phoneHit
        }
        if (childMatch) return true

        // Fallback when Admin edited manual guardian phone matching this guardian's login phone:
        // only allow when targetStudentId is blank OR belongs to one of guardianChildren.
        if (loginPhoneNorm.isNotBlank() &&
            (targetId.isBlank() || guardianChildren.any { it.id.trim() == targetId })
        ) {
            if ((targetPhoneNorm.isNotBlank() && loginPhoneNorm == targetPhoneNorm) ||
                loginPhoneNorm in extraPhonesNorm
            ) {
                return true
            }
        }
        return false
    }
}

@Keep
@IgnoreExtraProperties
data class RecentChatEntry(
    val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val tag: String = "",
    val text: String = "",
    val sentAtEpochMs: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id.take(80),
        "senderUid" to senderUid.take(128),
        "senderName" to senderName.take(100),
        "tag" to tag.take(40),
        "text" to text.take(1000),
        "sentAtEpochMs" to sentAtEpochMs
    )
}

@Keep
@IgnoreExtraProperties
data class SchoolChatRoom(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val schoolName: String = "",
    val emisCode: String = "",
    val createdByUid: String = "",
    val memberUids: List<String> = emptyList(),
    val recentMessages: List<RecentChatEntry> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SchoolChatMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val schoolId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val tag: String = "General",
    val text: String = "",
    val editedFlag: Boolean = false,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "roomId" to roomId.take(40),
        "senderUid" to senderUid.take(128),
        "senderName" to senderName.trim().ifBlank { "Teacher" }.take(100),
        "tag" to tag.trim().take(40),
        "text" to text.trim().take(1000),
        "editedFlag" to false,
        "memberUids" to memberUids.distinct().take(100),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toCreateMapForSchool(targetSchoolId: String): Map<String, Any> = mapOf(
        "schoolId" to targetSchoolId.take(32),
        "roomId" to targetSchoolId.take(40),
        "senderUid" to senderUid.take(128),
        "senderName" to senderName.trim().ifBlank { "Teacher" }.take(100),
        "tag" to tag.trim().take(40),
        "text" to text.trim().take(1000),
        "editedFlag" to false,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toEditMap(newText: String, newTag: String): Map<String, Any> = mapOf(
        "text" to newText.trim().take(1000),
        "tag" to newTag.trim().take(40),
        "editedFlag" to true,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
