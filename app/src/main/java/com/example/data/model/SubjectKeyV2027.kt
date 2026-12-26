package com.example.data.model

import androidx.annotation.Keep
import java.util.Locale

/**
 * STAGED (OFF for 2026) canonical subject key contract for academic year 2027+.
 *
 * Hard locks:
 * - Disabled for all 2026 live writes, marks, and routines via [SUBJECT_MIGRATION_ACTIVE_YEAR].
 * - Does not alter 2026 legacy `${examId}__${subjectId}[__cont|__sum]` schemas.
 * - Immutable key format: `{class}_{e1|e2|e3}_{code}` with optional `_{c|s}` component suffix.
 * - Provides dual-read fallback (2027 canonical -> 2026 legacy) and human-readable backup labels.
 */
object SubjectKeyV2027 {

    /** Feature gate: strictly OFF for 2026; activates only when academicYear >= 2027. */
    const val SUBJECT_MIGRATION_ACTIVE_YEAR: Int = 2027

    private val KEY_REGEX = Regex("""^([1-5])_(e[1-3])_([a-z]{3})(?:_([cs]))?$""")

    fun isMigrationActiveForYear(academicYear: Int): Boolean =
        academicYear >= SUBJECT_MIGRATION_ACTIVE_YEAR

    fun isMigrationActiveForYear(academicYear: Long): Boolean =
        academicYear >= SUBJECT_MIGRATION_ACTIVE_YEAR.toLong()

    enum class ExamSlot(
        val token: String,
        val legacyExamId: String,
        val labelBn: String,
        val labelEn: String
    ) {
        E1("e1", "exam_1", "১ম প্রান্তিক", "Term 1"),
        E2("e2", "exam_2", "২য় প্রান্তিক", "Term 2"),
        E3("e3", "exam_3", "৩য় প্রান্তিক", "Term 3");

        companion object {
            fun fromToken(token: String?): ExamSlot? =
                entries.firstOrNull { it.token == token?.trim()?.lowercase(Locale.US) }

            fun fromLegacyExamId(examId: String?): ExamSlot? {
                val clean = examId?.trim()?.lowercase(Locale.US).orEmpty()
                return when (clean) {
                    "exam_1", "term_1", "e1", "1", "01", "first", "1st" -> E1
                    "exam_2", "term_2", "e2", "2", "02", "second", "2nd", "half", "mid" -> E2
                    "exam_3", "term_3", "e3", "3", "03", "third", "3rd", "final", "annual", "barshik" -> E3
                    else -> null
                }
            }
        }
    }

    enum class MarkComponent(
        val suffix: String?,
        val legacySuffix: String,
        val labelBn: String,
        val labelEn: String
    ) {
        TOTAL(null, "", "মোট", "Total"),
        CONTINUOUS("c", "__cont", "ধারাবাহিক", "Continuous"),
        SUMMATIVE("s", "__sum", "সামষ্টিক", "Summative");

        companion object {
            fun fromSuffix(suffix: String?): MarkComponent = when (suffix?.trim()?.lowercase(Locale.US)) {
                "c" -> CONTINUOUS
                "s" -> SUMMATIVE
                else -> TOTAL
            }
        }
    }

    @Keep
    data class CanonicalSubject(
        val code: String,
        val nameBn: String,
        val nameEn: String,
        val allowedClasses: Set<Int>,
        val minActiveYear: Int = 2026
    ) {
        fun appliesTo(classNumber: Int, academicYear: Int = SUBJECT_MIGRATION_ACTIVE_YEAR): Boolean =
            classNumber in allowedClasses && academicYear >= minActiveYear

        fun backupLabel(isBangla: Boolean = true): String =
            if (isBangla) "$nameBn [$code]" else "$nameEn [$code]"
    }

    @Keep
    data class ParsedSubjectKey(
        val classNumber: Int,
        val examSlot: ExamSlot,
        val code: String,
        val component: MarkComponent,
        val rawKey: String
    )

    /**
     * Immutable canonical master subject catalog:
     * - Classes 1–5: ban, eng, mth, hlt, rel, art
     * - Classes 1–2: int
     * - Classes 3–5: sci, bgs
     * - Class 4 (2027+): spt (খেলাধুলা), cul (সংস্কৃতি)
     */
    val CANONICAL_CATALOG: List<CanonicalSubject> = listOf(
        CanonicalSubject("ban", "বাংলা", "Bangla", setOf(1, 2, 3, 4, 5)),
        CanonicalSubject("eng", "ইংরেজি", "English", setOf(1, 2, 3, 4, 5)),
        CanonicalSubject("mth", "গণিত", "Mathematics", setOf(1, 2, 3, 4, 5)),
        CanonicalSubject("hlt", "শারীরিক ও মানসিক স্বাস্থ্য", "Health & Wellbeing", setOf(1, 2, 3, 4, 5)),
        CanonicalSubject("rel", "ধর্ম ও নৈতিক শিক্ষা", "Religion & Moral Education", setOf(1, 2, 3, 4, 5)),
        CanonicalSubject("art", "শিল্পকলা", "Art & Craft", setOf(1, 2, 3, 4, 5)),
        CanonicalSubject("int", "সমন্বিত শিক্ষা", "Integrated Studies", setOf(1, 2)),
        CanonicalSubject("sci", "প্রাথমিক বিজ্ঞান", "Science", setOf(3, 4, 5)),
        CanonicalSubject("bgs", "বাংলাদেশ ও বিশ্বপরিচয়", "Bangladesh & Global Studies", setOf(3, 4, 5)),
        CanonicalSubject("spt", "খেলাধুলা", "Sports", setOf(4), minActiveYear = 2027),
        CanonicalSubject("cul", "সংস্কৃতি", "Culture", setOf(4), minActiveYear = 2027)
    )

    private val CATALOG_BY_CODE: Map<String, CanonicalSubject> =
        CANONICAL_CATALOG.associateBy { it.code }

    fun entryByCode(code: String?): CanonicalSubject? =
        CATALOG_BY_CODE[code?.trim()?.lowercase(Locale.US)]

    fun catalogForClass(classNumber: Int, academicYear: Int): List<CanonicalSubject> =
        CANONICAL_CATALOG.filter { it.appliesTo(classNumber, academicYear) }

    fun catalogForClass(classLevel: String, academicYear: Int): List<CanonicalSubject> {
        val num = parseClassNumber(classLevel) ?: return emptyList()
        return catalogForClass(num, academicYear)
    }

    fun parseClassNumber(classLevelOrNumber: String?): Int? {
        val clean = classLevelOrNumber?.trim()?.lowercase(Locale.US).orEmpty()
        if (clean.isBlank() || clean.contains("pre") || clean.contains("প্রাক")) return null
        return when {
            clean == "1" || clean.contains("class 1") || clean.contains("১ম") -> 1
            clean == "2" || clean.contains("class 2") || clean.contains("২য়") || clean.contains("২য়") -> 2
            clean == "3" || clean.contains("class 3") || clean.contains("৩য়") || clean.contains("৩য়") -> 3
            clean == "4" || clean.contains("class 4") || clean.contains("৪র্থ") -> 4
            clean == "5" || clean.contains("class 5") || clean.contains("৫ম") -> 5
            else -> Regex("""\b([1-5])\b""").find(clean)?.groupValues?.getOrNull(1)?.toIntOrNull()
        }
    }

    /** Best-effort mapping from canonical code or legacy Bangla/English subject name. */
    fun resolveCanonicalCode(codeOrName: String?): String? {
        val raw = codeOrName?.trim()?.lowercase(Locale.US).orEmpty()
        if (raw.isBlank()) return null
        if (raw in CATALOG_BY_CODE) return raw
        return when {
            raw.contains("খেলাধুলা") || raw.contains("sport") || raw.contains("game") -> "spt"
            raw.contains("সংস্কৃতি") || raw.contains("cultur") || raw.contains("সংগীত") || raw.contains("music") -> "cul"
            raw.contains("সমন্বিত") || raw.contains("integrat") -> "int"
            raw.contains("বিশ্বপরিচয়") || raw.contains("বিশ্ব পরিচয়") || raw.contains("বিশ্বপরিচয়") || raw.contains("bgs") || raw.contains("social") -> "bgs"
            raw.contains("বিজ্ঞান") || raw.contains("science") -> "sci"
            raw.contains("স্বাস্থ্য") || raw.contains("শারীরিক") || raw.contains("health") || raw.contains("physical") -> "hlt"
            raw.contains("ধর্ম") || raw.contains("ইসলাম") || raw.contains("হিন্দু") || raw.contains("relig") || raw.contains("moral") -> "rel"
            raw.contains("শিল্প") || raw.contains("চারু") || raw.contains("art") || raw.contains("craft") -> "art"
            raw.contains("গণিত") || raw.contains("math") -> "mth"
            raw.contains("ইংরেজি") || raw.contains("english") -> "eng"
            raw.contains("বাংলা") || raw.contains("bangla") || raw.contains("bengali") -> "ban"
            else -> null
        }
    }

    /**
     * Builds an immutable key matching `{class}_{e1|e2|e3}_{code}` (optional `_{c|s}`).
     * Returns null if class/code/year constraints are invalid (never fabricates keys).
     */
    fun buildKey(
        classNumber: Int,
        examSlot: ExamSlot,
        code: String,
        component: MarkComponent = MarkComponent.TOTAL,
        academicYear: Int = SUBJECT_MIGRATION_ACTIVE_YEAR
    ): String? {
        val entry = entryByCode(code) ?: return null
        if (!entry.appliesTo(classNumber, academicYear)) return null
        val base = "${classNumber}_${examSlot.token}_${entry.code}"
        return if (component.suffix != null) "${base}_${component.suffix}" else base
    }

    fun parseKey(key: String?): ParsedSubjectKey? {
        val clean = key?.trim()?.lowercase(Locale.US).orEmpty()
        val match = KEY_REGEX.matchEntire(clean) ?: return null
        val classNumber = match.groupValues[1].toIntOrNull() ?: return null
        val examSlot = ExamSlot.fromToken(match.groupValues[2]) ?: return null
        val code = match.groupValues[3]
        val entry = CATALOG_BY_CODE[code] ?: return null
        if (classNumber !in entry.allowedClasses) return null
        val component = MarkComponent.fromSuffix(match.groupValues[4].ifBlank { null })
        return ParsedSubjectKey(
            classNumber = classNumber,
            examSlot = examSlot,
            code = code,
            component = component,
            rawKey = clean
        )
    }

    fun isValidKey(key: String?): Boolean = parseKey(key) != null

    fun legacyKey(
        examId: String,
        subjectId: String,
        component: MarkComponent = MarkComponent.TOTAL
    ): String = "${examId}__${subjectId}${component.legacySuffix}"

    /**
     * Ordered candidate keys for read/audit.
     * - For year < 2027: returns ONLY legacy 2026 keys (canonical keys remain OFF).
     * - For year >= 2027: returns canonical key first, then legacy key(s) for dual-read fallback.
     */
    fun candidateReadKeys(
        academicYear: Int,
        classLevel: String,
        examId: String,
        legacySubjectId: String,
        legacyAliasIds: List<String> = emptyList(),
        canonicalCodeOrName: String = "",
        component: MarkComponent = MarkComponent.TOTAL
    ): List<String> = buildList {
        if (isMigrationActiveForYear(academicYear)) {
            val classNumber = parseClassNumber(classLevel)
            val examSlot = ExamSlot.fromLegacyExamId(examId)
            val code = resolveCanonicalCode(canonicalCodeOrName.ifBlank { legacySubjectId })
            if (classNumber != null && examSlot != null && code != null) {
                buildKey(classNumber, examSlot, code, component, academicYear)?.let { add(it) }
            }
        }
        if (legacySubjectId.isNotBlank()) {
            add(legacyKey(examId, legacySubjectId, component))
        }
        legacyAliasIds.forEach { alias ->
            val clean = alias.trim()
            if (clean.isNotBlank()) {
                val k = legacyKey(examId, clean, component)
                if (k !in this) add(k)
            }
        }
    }

    /**
     * Dual-read mark resolver:
     * - 2026 (or earlier): strictly reads legacy `${examId}__${subjectId}[__cont|__sum]` keys.
     * - 2027+: reads canonical `{class}_{e1|e2|e3}_{code}[_{c|s}]` first, then falls back to legacy keys.
     */
    fun readMarkWithFallback(
        examResults: Map<String, String>,
        academicYear: Int,
        classLevel: String,
        examId: String,
        legacySubjectId: String,
        legacyAliasIds: List<String> = emptyList(),
        canonicalCodeOrName: String = "",
        component: MarkComponent = MarkComponent.TOTAL
    ): String {
        val candidates = candidateReadKeys(
            academicYear = academicYear,
            classLevel = classLevel,
            examId = examId,
            legacySubjectId = legacySubjectId,
            legacyAliasIds = legacyAliasIds,
            canonicalCodeOrName = canonicalCodeOrName,
            component = component
        )
        for (key in candidates) {
            val value = examResults[key]
            if (!value.isNullOrBlank()) return value
        }
        return ""
    }

    /** Human-readable backup label for a canonical key (safe passthrough for unknown/legacy keys). */
    fun formatBackupLabelForKey(key: String, isBangla: Boolean = true): String {
        val parsed = parseKey(key) ?: return key
        val entry = CATALOG_BY_CODE[parsed.code] ?: return key
        return if (isBangla) {
            val compSuffix = if (parsed.component == MarkComponent.TOTAL) "" else " (${parsed.component.labelBn})"
            "শ্রেণি ${parsed.classNumber} • ${parsed.examSlot.labelBn} • ${entry.nameBn}$compSuffix [${parsed.rawKey}]"
        } else {
            val compSuffix = if (parsed.component == MarkComponent.TOTAL) "" else " (${parsed.component.labelEn})"
            "Class ${parsed.classNumber} • ${parsed.examSlot.labelEn} • ${entry.nameEn}$compSuffix [${parsed.rawKey}]"
        }
    }
}
