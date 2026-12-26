package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.roundToInt

object ClassLevels {
    val ALL = listOf(
        "Pre-Primary",
        "Class 1",
        "Class 2",
        "Class 3",
        "Class 4",
        "Class 5"
    )

    fun shortLabel(classLevel: String): String = when (classLevel) {
        "Pre-Primary" -> "Pre"
        else -> classLevel.replace("Class ", "C-")
    }

    fun localized(classLevel: String, isBangla: Boolean): String = if (!isBangla) classLevel else when (classLevel) {
        "Pre-Primary" -> "প্রাক-প্রাথমিক"
        "Class 1" -> "১ম শ্রেণি"
        "Class 2" -> "২য় শ্রেণি"
        "Class 3" -> "৩য় শ্রেণি"
        "Class 4" -> "৪র্থ শ্রেণি"
        "Class 5" -> "৫ম শ্রেণি"
        else -> classLevel
    }

    fun sortOrder(classLevel: String): Int = ALL.indexOf(classLevel).let { if (it == -1) 99 else it }
}

object ScholarshipAwardStatuses {
    const val SELECTED = "SELECTED"
    const val TALENTPOOL = "TALENTPOOL"
    const val GENERAL = "GENERAL"
}

object GuidanceSources {
    const val NONE = ""
    const val AUTO = "AUTO"
    const val EDITED = "EDITED"
    const val CUSTOM = "CUSTOM"

    fun normalize(raw: String?): String = when (raw?.trim()?.uppercase()) {
        AUTO -> AUTO
        EDITED -> EDITED
        CUSTOM -> CUSTOM
        else -> NONE
    }

    fun isProtectedFromAutoRefresh(raw: String?): Boolean {
        val norm = normalize(raw)
        return norm == EDITED || norm == CUSTOM
    }
}

object MessagingPlatforms {
    const val WHATSAPP = "WHATSAPP"
    const val IMO = "IMO"
    val ALL = listOf(WHATSAPP, IMO)

    fun normalize(raw: String?): String = when (raw?.trim()?.uppercase()) {
        IMO, "IMO_HD", "IMO BETA", "ইমো" -> IMO
        else -> WHATSAPP
    }

    fun displayLabel(platform: String, isBangla: Boolean = false): String =
        when (normalize(platform)) {
            IMO -> if (isBangla) "imo (ইমো)" else "imo"
            else -> "WhatsApp"
        }

    fun shortBadge(platform: String): String =
        if (normalize(platform) == IMO) "imo" else "WA"
}

@Keep
@IgnoreExtraProperties
data class StudentRecord(
    @DocumentId val id: String = "",
    val uniqueStudentId: String = "",
    val userId: String = "",
    val schoolId: String = "",
    val lastUpdatedByName: String = "",

    // 1. FIXED CORE FIELDS (Never removed, shared across years)
    val studentNameEn: String = "",
    val studentNameBn: String = "",
    val fatherNameEn: String = "",
    val motherNameEn: String = "",
    val dateOfBirth: String = "",
    val guardianPhone: String = "",
    val guardianMessagingApp: String = MessagingPlatforms.WHATSAPP,
    val address: String = "",
    val photoBase64: String = "",
    val drivePhotoFileId: String = "",
    val drivePhotoFolderId: String = "",
    val drivePhotoAccountEmail: String = "",

    // Legacy address sub-fields preserved only for backwards-compatible reading
    val villageWard: String = "",
    val unionMunicipality: String = "",
    val upazilaDistrict: String = "",

    // 2. YEARLY FIELDS (Changeable every academic year)
    val rollNumber: String = "",
    val nextYearRollNumber: String = "",
    val classLevel: String = "Class 1",
    val section: String = "",
    val academicYear: Long = 2026L,
    val totalSchoolDays: Long = 0L,
    val daysPresent: Long = 0L,
    val promotionStatus: String = "Studying",

    // Legacy marks preserved only for fallback score reading on older docs
    val annualTotalMarks: Long = 0L,
    val banglaMarks: Long = 0L,
    val englishMarks: Long = 0L,
    val mathMarks: Long = 0L,

    // 3. FLEXIBLE DYNAMIC VALUES (Created freely by the teacher)
    val customValues: Map<String, String> = emptyMap(),
    val subjectValues: Map<String, String> = emptyMap(),
    val examResults: Map<String, String> = emptyMap(),
    val archivedMarks: Map<String, String> = emptyMap(),

    // Soft-delete metadata (recoverable by Admin, never hard-deleted unexpectedly)
    @get:PropertyName("isDeleted")
    @PropertyName("isDeleted")
    val deleted: Boolean = false,
    val deletedAtMs: Long = 0L,
    val deletedBy: String = "",

    // 4. PER-FIELD COMMENTS & DETAILS (Available on every fixed, yearly, subject, and custom field)
    val sectorNotes: Map<String, String> = emptyMap(),

    // 5. TEACHER-CONTROLLED STUDENT GUIDANCE ("AUTO" | "EDITED" | "CUSTOM")
    val guidanceText: String = "",
    val guidanceSource: String = GuidanceSources.NONE,
    val guidanceUpdatedAtMs: Long = 0L,

    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun primaryName(): String = studentNameBn.trim().ifBlank { studentNameEn.trim() }

    fun secondaryName(): String {
        val bn = studentNameBn.trim()
        val en = studentNameEn.trim()
        return if (bn.isNotBlank() && en.isNotBlank() && !en.equals(bn, ignoreCase = false)) en else ""
    }

    fun combinedDisplayName(): String {
        val primary = primaryName()
        if (primary.isBlank()) return "—"
        val secondary = secondaryName()
        return if (secondary.isNotBlank()) "$primary ($secondary)" else primary
    }

    fun effectiveAddress(): String {
        if (address.isNotBlank()) return address
        return listOf(villageWard, unionMunicipality, upazilaDistrict)
            .filter { it.isNotBlank() }
            .joinToString(", ")
    }

    fun shiftLabel(): String = customValue("cf_govt_shift").trim()

    fun resolvedMessagingPlatform(): String = MessagingPlatforms.normalize(guardianMessagingApp)

    fun isImoPreferred(): Boolean = resolvedMessagingPlatform() == MessagingPlatforms.IMO

    fun attendancePercentage(): Int {
        if (totalSchoolDays <= 0L) return 0
        return ((daysPresent.toDouble() / totalSchoolDays.toDouble()) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)
    }

    fun sectorCommentsCount(): Int = sectorNotes.count { it.value.isNotBlank() }

    fun noteForKey(key: String): String = sectorNotes[key] ?: ""

    fun overviewComment(): String = sectorNotes[OVERVIEW_COMMENT_KEY]?.trim().orEmpty()

    fun withOverviewComment(comment: String): StudentRecord =
        withNoteForKey(OVERVIEW_COMMENT_KEY, comment)

    fun normalizedGuidanceSource(): String = GuidanceSources.normalize(guidanceSource)

    fun withGuidance(
        text: String,
        source: String,
        updatedAtMs: Long = System.currentTimeMillis()
    ): StudentRecord {
        val cleanText = text.trim().take(2500)
        val cleanSource = if (cleanText.isBlank()) GuidanceSources.NONE else GuidanceSources.normalize(source)
        return copy(
            guidanceText = cleanText,
            guidanceSource = cleanSource,
            guidanceUpdatedAtMs = if (cleanText.isBlank()) 0L else updatedAtMs.coerceAtLeast(0L)
        )
    }

    fun withNoteForKey(key: String, note: String): StudentRecord {
        val next = sectorNotes.toMutableMap()
        if (note.isBlank()) {
            next.remove(key)
        } else {
            next[key] = note.take(300)
        }
        return copy(sectorNotes = next)
    }

    companion object {
        const val OVERVIEW_COMMENT_KEY = "profile_overview"
        const val ABSENT_MARKER = "ABS"
        const val TALENT_INTERESTED_KEY = "__talent_interested"
        const val TALENT_SKILLED_KEY = "__talent_skilled"
        const val TALENT_CUSTOM_KEY = "__talent_custom"

        fun scholarshipCandidateKey(year: Int): String = "__scholarship_cand_$year"
        fun scholarshipAwardKey(year: Int): String = "__scholarship_award_$year"
        fun scholarshipNoteKey(year: Int): String = "__scholarship_note_$year"

        private fun parseTagList(raw: String?): List<String> =
            raw.orEmpty()
                .split(',')
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()

        private fun encodeTagList(items: List<String>, maxChars: Int = 290): String {
            val cleaned = items.map { it.trim().replace(",", " ") }.filter { it.isNotBlank() }.distinct()
            val out = StringBuilder()
            for (tag in cleaned) {
                val candidate = if (out.isEmpty()) tag else "${out},$tag"
                if (candidate.length > maxChars) break
                out.clear()
                out.append(candidate)
            }
            return out.toString()
        }

        fun isAbsentMark(raw: String): Boolean {
            val cleaned = raw.trim().uppercase()
            return cleaned == "ABS" ||
                cleaned == "A" ||
                cleaned == "AB" ||
                cleaned == "ABSENT" ||
                raw.trim() == "অনুপস্থিত"
        }
    }

    fun scholarshipCandidateOverride(year: Int = academicYear.toInt()): Boolean? {
        val raw = customValues[scholarshipCandidateKey(year)].orEmpty().trim().uppercase()
        return when (raw) {
            "YES", "TRUE", "1" -> true
            "NO", "FALSE", "0" -> false
            else -> null
        }
    }

    fun withScholarshipCandidateOverride(year: Int, selected: Boolean?): StudentRecord {
        val key = scholarshipCandidateKey(year)
        val encoded = when (selected) {
            true -> "YES"
            false -> "NO"
            null -> ""
        }
        return withCustomValue(key, encoded)
    }

    fun scholarshipAwardStatus(year: Int = academicYear.toInt()): String {
        val direct = customValues[scholarshipAwardKey(year)].orEmpty().trim().uppercase()
        if (direct.isNotBlank()) return direct
        val anyYearEntry = customValues.entries
            .filter { (k, v) -> k.startsWith("__scholarship_award_") && v.isNotBlank() }
            .maxByOrNull { it.key }
        return anyYearEntry?.value?.trim()?.uppercase().orEmpty()
    }

    fun scholarshipMeritNote(year: Int = academicYear.toInt()): String {
        val direct = customValues[scholarshipNoteKey(year)].orEmpty().trim()
        if (direct.isNotBlank()) return direct
        val anyYearEntry = customValues.entries
            .filter { (k, v) -> k.startsWith("__scholarship_note_") && v.isNotBlank() }
            .maxByOrNull { it.key }
        return anyYearEntry?.value?.trim().orEmpty()
    }

    fun isScholarshipSelected(year: Int = academicYear.toInt()): Boolean {
        val status = scholarshipAwardStatus(year)
        return status == ScholarshipAwardStatuses.SELECTED ||
            status == ScholarshipAwardStatuses.TALENTPOOL ||
            status == ScholarshipAwardStatuses.GENERAL
    }

    fun scholarshipBadgeText(isBangla: Boolean, year: Int = academicYear.toInt()): String {
        val status = scholarshipAwardStatus(year)
        val note = scholarshipMeritNote(year)
        val base = when (status) {
            ScholarshipAwardStatuses.TALENTPOOL -> if (isBangla) "বৃত্তিপ্রাপ্ত (ট্যালেন্টপুল)" else "Scholarship (Talentpool)"
            ScholarshipAwardStatuses.GENERAL -> if (isBangla) "বৃত্তিপ্রাপ্ত (সাধারণ)" else "Scholarship (General)"
            ScholarshipAwardStatuses.SELECTED -> if (isBangla) "বৃত্তিপ্রাপ্ত" else "Scholarship Selected"
            else -> ""
        }
        return if (base.isNotBlank() && note.isNotBlank()) "$base • $note" else base
    }

    fun withScholarshipAward(
        year: Int,
        awardStatus: String,
        meritNote: String = ""
    ): StudentRecord {
        val cleanStatus = awardStatus.trim().uppercase()
        return withCustomValue(scholarshipAwardKey(year), cleanStatus)
            .withCustomValue(scholarshipNoteKey(year), if (cleanStatus.isBlank()) "" else meritNote.trim().take(80))
    }

    fun customValue(fieldId: String): String = customValues[fieldId] ?: ""

    fun withCustomValue(fieldId: String, value: String): StudentRecord {
        val next = customValues.toMutableMap()
        if (value.isBlank()) {
            next.remove(fieldId)
        } else {
            next[fieldId] = value.take(300)
        }
        return copy(customValues = next)
    }

    fun subjectKey(subjectId: String, fieldId: String): String = "${subjectId}__${fieldId}"

    fun subjectValue(subjectId: String, fieldId: String): String =
        subjectValues[subjectKey(subjectId, fieldId)] ?: ""

    fun withSubjectValue(subjectId: String, fieldId: String, value: String): StudentRecord {
        val next = subjectValues.toMutableMap()
        val key = subjectKey(subjectId, fieldId)
        if (value.isBlank()) {
            next.remove(key)
        } else {
            next[key] = value.take(200)
        }
        return copy(subjectValues = next)
    }

    fun examMarkKey(examId: String, subjectId: String): String = "${examId}__${subjectId}"

    fun examContinuousKey(examId: String, subjectId: String): String = "${examId}__${subjectId}__cont"

    fun examSummativeKey(examId: String, subjectId: String): String = "${examId}__${subjectId}__sum"

    fun examContinuousRaw(examId: String, subjectId: String): String =
        examResults[examContinuousKey(examId, subjectId)] ?: ""

    fun examSummativeRaw(examId: String, subjectId: String): String =
        examResults[examSummativeKey(examId, subjectId)] ?: ""

    fun isExamContinuousAbsent(examId: String, subjectId: String): Boolean {
        val rawCont = examContinuousRaw(examId, subjectId)
        if (isAbsentMark(rawCont)) return true
        val rawSum = examSummativeRaw(examId, subjectId)
        val rawTotal = examResults[examMarkKey(examId, subjectId)].orEmpty()
        return rawCont.isBlank() && rawSum.isBlank() && isAbsentMark(rawTotal)
    }

    fun isExamSummativeAbsent(examId: String, subjectId: String): Boolean {
        val rawSum = examSummativeRaw(examId, subjectId)
        if (isAbsentMark(rawSum)) return true
        val rawCont = examContinuousRaw(examId, subjectId)
        val rawTotal = examResults[examMarkKey(examId, subjectId)].orEmpty()
        return rawCont.isBlank() && rawSum.isBlank() && isAbsentMark(rawTotal)
    }

    fun hasAnyExamAbsentPart(examId: String, subjectId: String): Boolean {
        val rawTotal = examResults[examMarkKey(examId, subjectId)].orEmpty()
        val rawCont = examContinuousRaw(examId, subjectId)
        val rawSum = examSummativeRaw(examId, subjectId)
        return isAbsentMark(rawTotal) || isAbsentMark(rawCont) || isAbsentMark(rawSum)
    }

    fun isExamSubjectAbsent(examId: String, subjectId: String): Boolean {
        val rawCont = examContinuousRaw(examId, subjectId)
        val rawSum = examSummativeRaw(examId, subjectId)
        val rawTotal = examResults[examMarkKey(examId, subjectId)].orEmpty()
        val contNum = if (isAbsentMark(rawCont)) null else rawCont.trim().toDoubleOrNull()
        val sumNum = if (isAbsentMark(rawSum)) null else rawSum.trim().toDoubleOrNull()
        if (contNum != null || sumNum != null) return false
        return isAbsentMark(rawTotal) || isAbsentMark(rawCont) || isAbsentMark(rawSum)
    }

    fun withExamSubjectAbsent(examId: String, subjectId: String, absent: Boolean): StudentRecord {
        val next = examResults.toMutableMap()
        val markKey = examMarkKey(examId, subjectId)
        val contKey = examContinuousKey(examId, subjectId)
        val sumKey = examSummativeKey(examId, subjectId)
        if (absent) {
            next[markKey] = ABSENT_MARKER
            next[contKey] = ABSENT_MARKER
            next[sumKey] = ABSENT_MARKER
        } else {
            if (isAbsentMark(next[markKey].orEmpty())) next.remove(markKey)
            if (isAbsentMark(next[contKey].orEmpty())) next.remove(contKey)
            if (isAbsentMark(next[sumKey].orEmpty())) next.remove(sumKey)
        }
        return copy(examResults = next)
    }

    fun examContinuousDouble(examId: String, subjectId: String): Double? {
        if (isExamContinuousAbsent(examId, subjectId)) return null
        return examContinuousRaw(examId, subjectId).trim().toDoubleOrNull()
    }

    fun examSummativeDouble(examId: String, subjectId: String): Double? {
        if (isExamSummativeAbsent(examId, subjectId)) return null
        return examSummativeRaw(examId, subjectId).trim().toDoubleOrNull()
    }

    fun examMarkRaw(examId: String, subjectId: String): String {
        if (isExamSubjectAbsent(examId, subjectId)) return "Absent"
        val cont = examContinuousDouble(examId, subjectId)
        val sum = examSummativeDouble(examId, subjectId)
        if (cont != null || sum != null) {
            val total = (cont ?: 0.0) + (sum ?: 0.0)
            val rounded = total.roundToInt().toDouble()
            return if (kotlin.math.abs(total - rounded) < 0.01) {
                rounded.toInt().toString()
            } else {
                String.format(java.util.Locale.US, "%.1f", total)
            }
        }
        return examResults[examMarkKey(examId, subjectId)] ?: ""
    }

    fun examMarkDouble(examId: String, subjectId: String): Double? {
        if (isExamSubjectAbsent(examId, subjectId)) return null
        val cont = examContinuousDouble(examId, subjectId)
        val sum = examSummativeDouble(examId, subjectId)
        return if (cont != null || sum != null) {
            (cont ?: 0.0) + (sum ?: 0.0)
        } else {
            examResults[examMarkKey(examId, subjectId)]?.trim()?.toDoubleOrNull()
        }
    }

    fun hasAnyMarkForSubjectId(examId: String, subjectId: String): Boolean {
        if (subjectId.isBlank()) return false
        return examResults[examMarkKey(examId, subjectId)].orEmpty().isNotBlank() ||
            examResults[examContinuousKey(examId, subjectId)].orEmpty().isNotBlank() ||
            examResults[examSummativeKey(examId, subjectId)].orEmpty().isNotBlank()
    }

    /**
     * Resolves the effective subjectId holding saved marks for [spec] in [examId],
     * checking [MarksheetSubjectSpec.subjectId] first and then any [MarksheetSubjectSpec.aliasSubjectIds]
     * carried over from class splits, re-links, or website syncs.
     */
    fun resolveExamSubjectId(examId: String, spec: MarksheetSubjectSpec): String {
        val candidates = spec.allCandidateIds(examId, academicYear.toInt())
        for (candidate in candidates) {
            if (hasAnyMarkForSubjectId(examId, candidate)) {
                return candidate
            }
        }
        return spec.subjectId
    }

    fun hasAnyMarkForSpec(examId: String, spec: MarksheetSubjectSpec): Boolean =
        spec.allCandidateIds(examId, academicYear.toInt()).any { hasAnyMarkForSubjectId(examId, it) }

    fun examContinuousRaw(examId: String, spec: MarksheetSubjectSpec): String =
        examContinuousRaw(examId, resolveExamSubjectId(examId, spec))

    fun examSummativeRaw(examId: String, spec: MarksheetSubjectSpec): String =
        examSummativeRaw(examId, resolveExamSubjectId(examId, spec))

    fun isExamContinuousAbsent(examId: String, spec: MarksheetSubjectSpec): Boolean =
        isExamContinuousAbsent(examId, resolveExamSubjectId(examId, spec))

    fun isExamSummativeAbsent(examId: String, spec: MarksheetSubjectSpec): Boolean =
        isExamSummativeAbsent(examId, resolveExamSubjectId(examId, spec))

    fun hasAnyExamAbsentPart(examId: String, spec: MarksheetSubjectSpec): Boolean =
        hasAnyExamAbsentPart(examId, resolveExamSubjectId(examId, spec))

    fun isExamSubjectAbsent(examId: String, spec: MarksheetSubjectSpec): Boolean =
        isExamSubjectAbsent(examId, resolveExamSubjectId(examId, spec))

    fun examContinuousDouble(examId: String, spec: MarksheetSubjectSpec): Double? =
        examContinuousDouble(examId, resolveExamSubjectId(examId, spec))

    fun examSummativeDouble(examId: String, spec: MarksheetSubjectSpec): Double? =
        examSummativeDouble(examId, resolveExamSubjectId(examId, spec))

    fun examMarkRaw(examId: String, spec: MarksheetSubjectSpec): String =
        examMarkRaw(examId, resolveExamSubjectId(examId, spec))

    fun examMarkDouble(examId: String, spec: MarksheetSubjectSpec): Double? =
        examMarkDouble(examId, resolveExamSubjectId(examId, spec))

    fun withExamMark(examId: String, subjectId: String, rawValue: String): StudentRecord {
        val next = examResults.toMutableMap()
        val key = examMarkKey(examId, subjectId)
        val clean = rawValue.trim()
        if (clean.isBlank()) {
            next.remove(key)
        } else if (isAbsentMark(clean)) {
            next[key] = ABSENT_MARKER
            next[examContinuousKey(examId, subjectId)] = ABSENT_MARKER
            next[examSummativeKey(examId, subjectId)] = ABSENT_MARKER
        } else {
            next[key] = clean.take(20)
        }
        return copy(examResults = next)
    }

    fun withExamTermParts(
        examId: String,
        subjectId: String,
        contRaw: String,
        sumRaw: String
    ): StudentRecord {
        val next = examResults.toMutableMap()
        val contKey = examContinuousKey(examId, subjectId)
        val sumKey = examSummativeKey(examId, subjectId)
        val totalKey = examMarkKey(examId, subjectId)

        val cleanCont = contRaw.trim().take(20)
        val cleanSum = sumRaw.trim().take(20)
        val contAbsent = isAbsentMark(cleanCont)
        val sumAbsent = isAbsentMark(cleanSum)

        if (cleanCont.isBlank()) next.remove(contKey)
        else next[contKey] = if (contAbsent) ABSENT_MARKER else cleanCont

        if (cleanSum.isBlank()) next.remove(sumKey)
        else next[sumKey] = if (sumAbsent) ABSENT_MARKER else cleanSum

        val contNum = if (contAbsent) null else cleanCont.toDoubleOrNull()
        val sumNum = if (sumAbsent) null else cleanSum.toDoubleOrNull()
        if (contNum != null || sumNum != null) {
            val total = (contNum ?: 0.0) + (sumNum ?: 0.0)
            val rounded = total.roundToInt().toDouble()
            next[totalKey] = if (kotlin.math.abs(total - rounded) < 0.01) {
                rounded.toInt().toString()
            } else {
                String.format(java.util.Locale.US, "%.1f", total)
            }
        } else if (contAbsent || sumAbsent) {
            next[totalKey] = ABSENT_MARKER
        } else {
            if (!isAbsentMark(next[totalKey].orEmpty())) {
                next.remove(totalKey)
            }
        }
        return copy(examResults = next)
    }

    fun filledFieldProgress(
        customFields: List<CustomFieldDef> = emptyList(),
        subjects: List<SubjectDefinition> = emptyList()
    ): Pair<Int, Int> {
        val fixedValues = listOf(
            primaryName(), fatherNameEn, motherNameEn, dateOfBirth, guardianPhone, effectiveAddress()
        )
        val yearlyValues = listOf(
            rollNumber, classLevel, academicYear.toString()
        )
        val matchingSubjectFields = subjects
            .filter { it.appliesToClass(classLevel) }
            .flatMap { sub -> sub.fields.map { sub.id to it.fieldId } }

        val filledFixed = fixedValues.count { it.isNotBlank() }
        val filledYearly = yearlyValues.count { it.isNotBlank() }
        val filledCustom = customFields.count { cf -> !customValues[cf.id].isNullOrBlank() }
        val filledSubjects = matchingSubjectFields.count { (subId, fId) ->
            subjectValue(subId, fId).isNotBlank()
        }

        val total = fixedValues.size + yearlyValues.size + customFields.size + matchingSubjectFields.size
        val filled = filledFixed + filledYearly + filledCustom + filledSubjects
        return filled to total.coerceAtLeast(1)
    }

    fun interestedTalents(): List<String> = parseTagList(customValues[TALENT_INTERESTED_KEY])

    fun skilledTalents(): List<String> {
        val explicit = parseTagList(customValues[TALENT_SKILLED_KEY])
        val hasCubPack = !customValues["cf_govt_cub_pack"].isNullOrBlank()
        return if (hasCubPack && "cub_scout" !in explicit && "cub_scout" !in interestedTalents()) {
            explicit + "cub_scout"
        } else {
            explicit
        }
    }

    fun customTalents(): List<String> = parseTagList(customValues[TALENT_CUSTOM_KEY])

    fun withTalents(
        interested: List<String> = interestedTalents(),
        skilled: List<String> = parseTagList(customValues[TALENT_SKILLED_KEY]),
        custom: List<String> = customTalents()
    ): StudentRecord {
        val next = customValues.toMutableMap()
        val encInterested = encodeTagList(interested)
        val encSkilled = encodeTagList(skilled.filterNot { it in interested })
        val encCustom = encodeTagList(custom)
        if (encInterested.isBlank()) next.remove(TALENT_INTERESTED_KEY) else next[TALENT_INTERESTED_KEY] = encInterested
        if (encSkilled.isBlank()) next.remove(TALENT_SKILLED_KEY) else next[TALENT_SKILLED_KEY] = encSkilled
        if (encCustom.isBlank()) next.remove(TALENT_CUSTOM_KEY) else next[TALENT_CUSTOM_KEY] = encCustom
        return copy(customValues = next)
    }

    fun subjectPercentage(subject: SubjectDefinition): Int? {
        val scores = subject.fields.mapNotNull { field ->
            val rawVal = subjectValue(subject.id, field.fieldId).trim()
            if (rawVal.isBlank()) return@mapNotNull null
            when (field.fieldType) {
                CustomFieldTypes.NUMBER -> {
                    val raw = rawVal.toDoubleOrNull() ?: return@mapNotNull null
                    val max = if (field.maxMarks > 0L) field.maxMarks.toDouble() else 100.0
                    ((raw / max) * 100.0).coerceIn(0.0, 100.0)
                }
                CustomFieldTypes.LEVEL -> when (rawVal) {
                    "Mastered" -> 100.0
                    "Good" -> 75.0
                    "Average" -> 50.0
                    "Needs Help" -> 25.0
                    else -> null
                }
                CustomFieldTypes.YES_NO -> when (rawVal) {
                    "Yes" -> 100.0
                    "No" -> 0.0
                    else -> null
                }
                else -> null
            }
        }
        return if (scores.isEmpty()) null else scores.average().roundToInt()
    }

    /**
     * Computes average percentage across all recorded exam marks in [examResults]
     * using [examConfigs] full marks where matched, or fallback total numeric keys.
     */
    fun examPerformancePercentage(
        examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams()
    ): Int? {
        if (examResults.isEmpty()) return null
        val normalized = ExamDefaults.ensureThreeExams(examConfigs)
        val pctList = mutableListOf<Double>()
        val matchedKeys = mutableSetOf<String>()

        normalized.forEach { exam ->
            val specs = exam.subjects.filter { it.appliesToClass(classLevel) }
            specs.forEach { spec ->
                val resolvedId = resolveExamSubjectId(exam.examId, spec)
                val full = spec.fullMarks.coerceAtLeast(1L).toDouble()
                val fullyAbsent = isExamSubjectAbsent(exam.examId, spec)
                val obtained = examMarkDouble(exam.examId, spec)
                if (fullyAbsent) {
                    pctList += 0.0
                    matchedKeys += examMarkKey(exam.examId, resolvedId)
                } else if (obtained != null) {
                    pctList += ((obtained / full) * 100.0).coerceIn(0.0, 100.0)
                    matchedKeys += examMarkKey(exam.examId, resolvedId)
                }
            }
        }

        if (pctList.isEmpty()) {
            // Fallback for custom subject IDs when default configs were passed
            examResults.forEach { (key, rawVal) ->
                if (!key.endsWith("__cont") && !key.endsWith("__sum") && key !in matchedKeys) {
                    val trimmed = rawVal.trim()
                    if (isAbsentMark(trimmed)) {
                        pctList += 0.0
                    } else {
                        val num = trimmed.toDoubleOrNull()
                        if (num != null) {
                            pctList += num.coerceIn(0.0, 100.0)
                        }
                    }
                }
            }
        }
        return if (pctList.isEmpty()) null else pctList.average().roundToInt().coerceIn(0, 100)
    }

    fun overallPerformanceScore(subjects: List<SubjectDefinition> = emptyList()): Int =
        overallPerformanceScore(subjects, ExamDefaults.defaultThreeExams())

    fun overallPerformanceScore(
        subjects: List<SubjectDefinition>,
        examConfigs: List<ExamTermConfig>
    ): Int {
        val matchingSubjects = subjects.filter { it.appliesToClass(classLevel) }
        val subjectPcts = matchingSubjects.mapNotNull { subjectPercentage(it) }
        val examPct = examPerformancePercentage(examConfigs)
        val parts = buildList {
            if (totalSchoolDays > 0L) add(attendancePercentage())
            if (examPct != null) {
                add(examPct)
                add(examPct) // Weight actual exam marks meaningfully alongside attendance & fields
            }
            addAll(subjectPcts)
            // Fallback to legacy fields if neither examResults nor dynamic subject scores exist yet
            if (subjectPcts.isEmpty() && examPct == null) {
                if (banglaMarks > 0L) add(banglaMarks.coerceAtMost(100L).toInt())
                if (englishMarks > 0L) add(englishMarks.coerceAtMost(100L).toInt())
                if (mathMarks > 0L) add(mathMarks.coerceAtMost(100L).toInt())
                if (annualTotalMarks > 0L) {
                    add(((annualTotalMarks * 100.0) / 600.0).roundToInt().coerceIn(0, 100))
                }
            }
        }
        return if (parts.isEmpty()) 0 else parts.average().roundToInt().coerceIn(0, 100)
    }

    fun rollSortKey(): Int = rollNumber.filter { it.isDigit() }.toIntOrNull() ?: Int.MAX_VALUE

    fun toMutableFieldMap(): Map<String, Any> {
        val cleanCustom = customValues.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .take(100)
            .associate { it.key.trim().take(60) to it.value.trim().take(300) }
        val cleanSubjects = subjectValues.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .take(150)
            .associate { it.key.trim().take(90) to it.value.trim().take(200) }
        val cleanNotes = sectorNotes.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .take(150)
            .associate { it.key.trim().take(90) to it.value.trim().take(300) }
        val cleanExams = examResults.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .take(350)
            .associate { it.key.trim().take(90) to it.value.trim().take(20) }
        val cleanArchive = archivedMarks.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .take(500)
            .associate { it.key.trim().take(120) to it.value.trim().take(30) }

        return buildMap {
            if (uniqueStudentId.isNotBlank()) put("uniqueStudentId", uniqueStudentId.trim().take(32))
            put("studentNameEn", studentNameEn.trim().take(120))
            put("studentNameBn", studentNameBn.trim().take(120))
            put("fatherNameEn", fatherNameEn.trim().take(120))
            put("motherNameEn", motherNameEn.trim().take(120))
            put("dateOfBirth", dateOfBirth.trim().take(30))
            put("guardianPhone", guardianPhone.trim().take(30))
            put("guardianMessagingApp", resolvedMessagingPlatform())
            put("address", effectiveAddress().trim().take(250))
            // Clear legacy Base64 once uploaded to Google Drive; preserve unsynced Base64 until Drive sync runs
            put("photoBase64", if (drivePhotoFileId.isNotBlank()) "" else photoBase64.trim().take(140000))
            put("drivePhotoFileId", drivePhotoFileId.trim().take(128))
            put("drivePhotoFolderId", drivePhotoFolderId.trim().take(128))
            put("drivePhotoAccountEmail", drivePhotoAccountEmail.trim().take(150))
            put("rollNumber", rollNumber.trim().take(20))
            put("nextYearRollNumber", nextYearRollNumber.trim().take(20))
            put("classLevel", classLevel.trim().ifBlank { "Class 1" }.take(40))
            put("section", "")
            put("academicYear", academicYear.coerceIn(2020L, 2050L))
            put("totalSchoolDays", totalSchoolDays.coerceIn(0L, 366L))
            put("daysPresent", daysPresent.coerceIn(0L, 366L))
            put("promotionStatus", promotionStatus.trim().ifBlank { "Studying" }.take(40))
            put("customValues", cleanCustom)
            put("subjectValues", cleanSubjects)
            put("examResults", cleanExams)
            if (cleanArchive.isNotEmpty()) put("archivedMarks", cleanArchive)
            put("isDeleted", deleted)
            if (deletedAtMs > 0L) put("deletedAtMs", deletedAtMs)
            if (deletedBy.isNotBlank()) put("deletedBy", deletedBy.trim().take(100))
            put("sectorNotes", cleanNotes)
            put("overviewComment", overviewComment().take(300))
            val cleanGuidance = guidanceText.trim().take(2500)
            val cleanGuidanceSrc = if (cleanGuidance.isBlank()) GuidanceSources.NONE else GuidanceSources.normalize(guidanceSource)
            put("guidanceText", cleanGuidance)
            put("guidanceSource", cleanGuidanceSrc)
            if (guidanceUpdatedAtMs > 0L) put("guidanceUpdatedAtMs", guidanceUpdatedAtMs)
            put("lastUpdatedByName", lastUpdatedByName.trim().take(100))
            put("appVersion", WriteVersionGuard.APP_WRITE_VERSION)
            put("updatedByRole", WriteVersionGuard.UPDATED_BY_ROLE_ADMIN)
            put("updatedAt", FieldValue.serverTimestamp())
        }
    }

    fun toCreateMap(uid: String): Map<String, Any> {
        val map = toMutableFieldMap().toMutableMap()
        map["userId"] = uid
        map["createdAt"] = FieldValue.serverTimestamp()
        return map
    }

    fun toCreateMapForSchool(targetSchoolId: String, actorName: String): Map<String, Any> {
        val map = toMutableFieldMap().toMutableMap()
        map["schoolId"] = targetSchoolId.take(32)
        if (actorName.isNotBlank()) {
            map["lastUpdatedByName"] = actorName.trim().take(100)
        }
        map["createdAt"] = FieldValue.serverTimestamp()
        return map
    }
}
