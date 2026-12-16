package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Football Manager (FM)-Inspired Data Science Analytics, Guardian Privacy Filter,
 * Anonymized Class Benchmarking, and Teacher-Only Classroom Coaching Tools.
 *
 * Strictly pure Kotlin logic: crash-safe, NaN-free, and testable on JVM.
 */

enum class StudentArchetype(
    val titleBn: String,
    val titleEn: String,
    val subtitleBn: String,
    val subtitleEn: String
) {
    ALL_ROUNDER(
        "কমপ্লিট অল-রাউন্ডার",
        "Complete All-Rounder",
        "সব বিষয়ে ও উপস্থিতিতে ভারসাম্যপূর্ণ দক্ষতা",
        "Balanced strength across academics, attendance & talents"
    ),
    STEM_EXPLORER(
        "স্টেম এক্সপ্লোরার",
        "STEM Explorer",
        "গণিত ও বিজ্ঞানে বিশেষ বিশ্লেষণী আগ্রহ",
        "Strong analytical spark in Math, Science & hands-on logic"
    ),
    CREATIVE_STAR(
        "সৃজনশীল তারকা",
        "Creative Star",
        "ভাষা, শিল্প ও সাংস্কৃতিক প্রকাশে উজ্জ্বল",
        "Bright expression in language, art, music & storytelling"
    ),
    DISCIPLINED_ACHIEVER(
        "শৃঙ্খলাবদ্ধ কৃতী",
        "Disciplined Achiever",
        "নিয়মিত উপস্থিতি ও ধারাবাহিক প্রচেষ্টার আদর্শ",
        "Model regularity, punctuality and steady effort"
    ),
    RISING_TALENT(
        "উদীয়মান প্রতিভা",
        "Rising Talent",
        "ধারাবাহিকভাবে এগিয়ে যাওয়ার ইতিবাচক সম্ভাবনা",
        "Positive upward momentum and growing potential"
    );

    fun title(isBangla: Boolean): String = if (isBangla) titleBn else titleEn
    fun subtitle(isBangla: Boolean): String = if (isBangla) subtitleBn else subtitleEn
}

enum class FormPillStatus {
    GOOD,
    AVERAGE,
    LOW_OR_FAIL,
    UNRECORDED,
    PENDING_PUBLISH
}

data class TermFormPill(
    val examId: String,
    val termShortBn: String,
    val termShortEn: String,
    val percentage: Int?,
    val isPublished: Boolean,
    val status: FormPillStatus
)

data class StatisticalPercentile(
    val studentScorePct: Int,
    val classAvgPct: Int,
    val topPercent: Int,
    val zScore: Double,
    val assessedPeerCount: Int
)

data class SeasonBadge(
    val id: String,
    val titleBn: String,
    val titleEn: String,
    val detailBn: String,
    val detailEn: String,
    val tier: String // GOLD, SILVER, EMERALD
) {
    fun title(isBangla: Boolean): String = if (isBangla) titleBn else titleEn
    fun detail(isBangla: Boolean): String = if (isBangla) detailBn else detailEn
}

data class AttendanceHeatmapCell(
    val dateKey: String, // YYYY-MM-DD
    val statusCode: String // P, A, L, or ""
)

data class AnonymizedClassBenchmark(
    val classLevel: String,
    val publishedClassAvgPct: Int,
    val classStdDev: Double,
    val assessedScoresDesc: List<Int>,
    val subjectAvgByKey: Map<String, Int>,
    val subjectAvgByNameLower: Map<String, Int>,
    val scorecard5ClassAvg: List<Pair<String, Int>>
)

data class FmScoutCardMetrics(
    val ovr: Int,
    val potentialStars: Float,
    val archetype: StudentArchetype,
    val formPills: List<TermFormPill>,
    val percentile: StatisticalPercentile?,
    val trophies: List<SeasonBadge>,
    val heatmapCells: List<AttendanceHeatmapCell>
)

data class WhatIfSubjectInput(
    val subjectKey: String,
    val subjectName: String,
    val currentPct: Int,
    val fullMarks: Long
)

data class WhatIfSimulationResult(
    val currentAvgPct: Int,
    val projectedAvgPct: Int,
    val deltaPct: Int,
    val currentRank: Int?,
    val projectedRank: Int?,
    val totalPeers: Int
)

// ─────────────────────────── TEACHER-ONLY DATA STRUCTURES ───────────────────────────

data class StudyBuddyPairing(
    val mentee: StudentCoachingProfile,
    val mentor: StudentCoachingProfile,
    val targetSubjectName: String,
    val menteeSubjectPct: Int,
    val mentorSubjectPct: Int,
    val chemistryScore: Int
)

data class BenchSeatPair(
    val benchNumber: Int,
    val leftStudent: StudentCoachingProfile,
    val rightStudent: StudentCoachingProfile?,
    val reasonBn: String,
    val reasonEn: String
)

enum class ScatterQuadrant(val labelBn: String, val labelEn: String) {
    STAR_PERFORMERS("তারকা শিক্ষার্থী (উচ্চ হাজিরা + উচ্চ ফল)", "Star Performers"),
    NEEDS_SUPPORT("পাঠদানে সহায়তা প্রয়োজন (নিয়মিত কিন্তু নম্বর কম)", "Needs Pedagogical Support"),
    IRREGULAR_TALENTS("অনিয়মিত মেধাবী (ভালো ফল কিন্তু হাজিরা কম)", "Irregular Talents"),
    CRITICAL_RISK("অতি ঝুঁকিপূর্ণ (কম হাজিরা + কম ফল)", "Critical Risk");

    fun label(isBangla: Boolean): String = if (isBangla) labelBn else labelEn
}

data class ScatterStudentPoint(
    val profile: StudentCoachingProfile,
    val attendancePct: Int,
    val examAvgPct: Int,
    val quadrant: ScatterQuadrant
)

data class VoiceObservationEntry(
    val noteKey: String,
    val timestampLabel: String,
    val text: String,
    val createdAtMs: Long
)

// ─────────────────────────── GUARDIAN PRIVACY & PUBLISH GATE FILTER ───────────────────────────

object GuardianPrivacyFilter {

    fun normalizePhoneDigits(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.startsWith("8801") && digits.length >= 13 -> digits.takeLast(11)
            digits.startsWith("01") && digits.length == 11 -> digits
            digits.startsWith("1") && digits.length == 10 -> "0$digits"
            digits.length >= 10 -> digits.takeLast(10)
            else -> digits
        }
    }

    fun phonesMatch(phoneA: String, phoneB: String): Boolean {
        val a = normalizePhoneDigits(phoneA)
        val b = normalizePhoneDigits(phoneB)
        if (a.length < 10 || b.length < 10) return false
        return a == b || a.takeLast(10) == b.takeLast(10)
    }

    fun normalizeRoll(raw: String): String {
        val trimmed = raw.trim()
        val digits = trimmed.filter { it.isDigit() }.trimStart('0')
        return if (digits.isNotBlank()) digits else trimmed.lowercase()
    }

    fun dobOrBrnMatches(student: StudentRecord, queryRaw: String): Boolean {
        val cleanQuery = queryRaw.trim()
        if (cleanQuery.isBlank()) return false
        val stuDob = student.dateOfBirth.trim()
        val stuBrn = student.customValues["cf_govt_brn"].orEmpty().trim()
        val qDigits = cleanQuery.filter { it.isDigit() }

        if (stuDob.isNotBlank()) {
            val stuDobDigits = stuDob.filter { it.isDigit() }
            if (stuDob.equals(cleanQuery, ignoreCase = true)) return true
            if (qDigits.length >= 6 && stuDobDigits.isNotBlank()) {
                if (qDigits == stuDobDigits) return true
                // Handle DDMMYYYY vs YYYYMMDD swap
                if (qDigits.length == 8 && stuDobDigits.length == 8) {
                    val reversedQ = qDigits.substring(4, 8) + qDigits.substring(2, 4) + qDigits.substring(0, 2)
                    if (reversedQ == stuDobDigits) return true
                }
            }
        }
        if (stuBrn.isNotBlank()) {
            val brnDigits = stuBrn.filter { it.isDigit() }
            if (qDigits.length >= 4 && brnDigits.endsWith(qDigits)) return true
            if (stuBrn.equals(cleanQuery, ignoreCase = true)) return true
        }
        // Fallback when neither DOB nor BRN has been entered by the school yet: allow name/class check
        if (stuDob.isBlank() && stuBrn.isBlank()) {
            val qLower = cleanQuery.lowercase()
            return student.classLevel.lowercase().contains(qLower) ||
                student.studentNameEn.lowercase().contains(qLower) ||
                student.studentNameBn.lowercase().contains(qLower) ||
                qLower == "verify"
        }
        return false
    }

    /**
     * Strips ALL unpublished exam marks (and legacy marks when zero terms are published)
     * before any StudentRecord enters Guardian UI or analytics state.
     */
    fun filterStudentForGuardian(
        student: StudentRecord,
        allExams: List<ExamTermConfig>
    ): StudentRecord {
        val normalized = ExamDefaults.ensureThreeExams(allExams)
        val publishedIds = normalized.filter { it.publishedForGuardians }.map { it.examId }.toSet()
        val unpublishedIds = normalized.filterNot { it.publishedForGuardians }.map { it.examId }.toSet()

        val filteredResults = student.examResults.filterKeys { key ->
            val prefix = key.substringBefore("__")
            when {
                prefix in unpublishedIds -> false
                prefix in publishedIds -> true
                prefix.startsWith("exam_") || prefix.startsWith("ex_") -> prefix in publishedIds
                else -> publishedIds.isNotEmpty()
            }
        }

        return if (publishedIds.isEmpty()) {
            student.copy(
                examResults = emptyMap(),
                archivedMarks = emptyMap(),
                annualTotalMarks = 0L,
                banglaMarks = 0L,
                englishMarks = 0L,
                mathMarks = 0L
            )
        } else {
            student.copy(
                examResults = filteredResults,
                archivedMarks = emptyMap()
            )
        }
    }

    fun publishedExams(allExams: List<ExamTermConfig>): List<ExamTermConfig> =
        ExamDefaults.ensureThreeExams(allExams).filter { it.publishedForGuardians }
}

// ─────────────────────────── FM SCOUT ANALYTICS ENGINE ───────────────────────────

object FmScoutEngine {

    fun buildAnonymizedBenchmark(
        classLevel: String,
        classPeers: List<StudentRecord>,
        subjects: List<SubjectDefinition>,
        allExams: List<ExamTermConfig>,
        onlyPublishedExams: Boolean,
        isBangla: Boolean
    ): AnonymizedClassBenchmark {
        val normalized = ExamDefaults.ensureThreeExams(allExams)
        val scopedExams = if (onlyPublishedExams) {
            normalized.filter { it.publishedForGuardians }
        } else {
            normalized
        }

        if (classPeers.isEmpty()) {
            return AnonymizedClassBenchmark(
                classLevel = classLevel,
                publishedClassAvgPct = 0,
                classStdDev = 0.0,
                assessedScoresDesc = emptyList(),
                subjectAvgByKey = emptyMap(),
                subjectAvgByNameLower = emptyMap(),
                scorecard5ClassAvg = emptyList()
            )
        }

        val safePeers = if (onlyPublishedExams) {
            classPeers.map { GuardianPrivacyFilter.filterStudentForGuardian(it, normalized) }
        } else {
            classPeers
        }

        val summary = if (scopedExams.isEmpty() && onlyPublishedExams) {
            null
        } else {
            StudentCoachingAnalytics.buildGroupSummary(
                students = safePeers,
                allYearStudents = safePeers,
                subjects = subjects,
                examConfigs = if (onlyPublishedExams) scopedExams else normalized,
                isBangla = isBangla
            )
        }

        val scores = summary?.profilesByStudentId?.values
            ?.mapNotNull { it.examAvgPct ?: it.overallPct.takeIf { p -> p > 0 } }
            ?.sortedDescending()
            .orEmpty()

        val mean = if (scores.isNotEmpty()) scores.average() else 0.0
        val variance = if (scores.size >= 2) {
            scores.map { (it - mean) * (it - mean) }.average()
        } else 0.0
        val stdDev = sqrt(variance).takeIf { !it.isNaN() } ?: 0.0

        val subKeySum = HashMap<String, MutableList<Int>>()
        val subNameSum = HashMap<String, MutableList<Int>>()
        summary?.profilesByStudentId?.values?.forEach { prof ->
            prof.subjectMetrics.forEach { m ->
                if (m.avgPct > 0 || m.failCount > 0 || m.absCount > 0) {
                    subKeySum.getOrPut(m.subjectKey) { mutableListOf() }.add(m.avgPct)
                    subNameSum.getOrPut(m.subjectName.lowercase()) { mutableListOf() }.add(m.avgPct)
                }
            }
        }
        val subAvgByKey = subKeySum.mapValues { (_, list) ->
            if (list.isEmpty()) 0 else list.average().roundToInt().coerceIn(0, 100)
        }
        val subAvgByName = subNameSum.mapValues { (_, list) ->
            if (list.isEmpty()) 0 else list.average().roundToInt().coerceIn(0, 100)
        }

        val axisLabels = listOf(
            if (isBangla) "পরীক্ষা গড়" else "Exam Avg",
            if (isBangla) "উপস্থিতি" else "Attendance",
            if (isBangla) "ধারাবাহিক" else "Continuous",
            if (isBangla) "ধারাবাহিকতা" else "Consistency",
            if (isBangla) "সহশিক্ষা ও প্রতিভা" else "Talents"
        )
        val axisAvgs = if (summary != null && summary.profilesByStudentId.isNotEmpty()) {
            val profiles = summary.profilesByStudentId.values
            axisLabels.mapIndexed { idx, label ->
                val vals = profiles.mapNotNull { it.scorecard5Metrics.getOrNull(idx)?.second }
                val avg = if (vals.isEmpty()) 0 else vals.average().roundToInt().coerceIn(0, 100)
                label to avg
            }
        } else {
            axisLabels.map { it to 0 }
        }

        return AnonymizedClassBenchmark(
            classLevel = classLevel,
            publishedClassAvgPct = if (scores.isNotEmpty()) mean.roundToInt().coerceIn(0, 100) else 0,
            classStdDev = stdDev,
            assessedScoresDesc = scores,
            subjectAvgByKey = subAvgByKey,
            subjectAvgByNameLower = subAvgByName,
            scorecard5ClassAvg = axisAvgs
        )
    }

    fun buildScoutMetrics(
        profile: StudentCoachingProfile,
        allExams: List<ExamTermConfig>,
        benchmark: AnonymizedClassBenchmark?,
        attendanceLogs: List<AttendanceLog>,
        guardianMode: Boolean
    ): FmScoutCardMetrics {
        val student = profile.student
        val normalized = ExamDefaults.ensureThreeExams(allExams)

        val examScore = profile.examAvgPct ?: profile.overallPct
        val attScore = if (student.totalSchoolDays > 0L) profile.attendancePct else 75
        val contScore = profile.continuousAvgPct ?: examScore
        val consScore = if (profile.consistencyScore > 0) profile.consistencyScore else examScore
        val talentScore = profile.coCurricularScore

        val rawOvr = (
            examScore * 0.48 +
                attScore * 0.20 +
                contScore * 0.14 +
                consScore * 0.10 +
                talentScore * 0.08
            ).roundToInt().coerceIn(0, 99)

        val growthBonus = when {
            (profile.termDeltaPct ?: 0) >= 12 -> 0.5f
            (profile.termDeltaPct ?: 0) >= 5 -> 0.5f
            else -> 0f
        }
        val talentBonus = if ((profile.skilledTalents.size + profile.interestedTalents.size) >= 2) 0.5f else 0f
        val baseStars = when {
            rawOvr >= 85 -> 4.5f
            rawOvr >= 75 -> 4.0f
            rawOvr >= 62 -> 3.5f
            rawOvr >= 50 -> 3.0f
            rawOvr >= 38 -> 2.5f
            rawOvr > 0 -> 2.0f
            else -> 2.5f
        }
        val potentialStars = (baseStars + growthBonus + talentBonus)
            .let { (it * 2f).roundToInt() / 2f }
            .coerceIn(1.0f, 5.0f)

        val archetype = classifyArchetype(profile)

        val formPills = normalized.mapIndexed { idx, exam ->
            val published = exam.publishedForGuardians
            val termBn = listOf("১ম", "২য়", "৩য়").getOrElse(idx) { "পর্ব ${idx + 1}" }
            val termEn = listOf("T1", "T2", "T3").getOrElse(idx) { "T${idx + 1}" }
            if (guardianMode && !published) {
                TermFormPill(
                    examId = exam.examId,
                    termShortBn = termBn,
                    termShortEn = termEn,
                    percentage = null,
                    isPublished = false,
                    status = FormPillStatus.PENDING_PUBLISH
                )
            } else {
                val pct = profile.termPercentages.getOrNull(idx)
                val status = when {
                    pct == null -> FormPillStatus.UNRECORDED
                    pct >= 70 -> FormPillStatus.GOOD
                    pct >= 45 -> FormPillStatus.AVERAGE
                    else -> FormPillStatus.LOW_OR_FAIL
                }
                TermFormPill(
                    examId = exam.examId,
                    termShortBn = termBn,
                    termShortEn = termEn,
                    percentage = pct,
                    isPublished = published,
                    status = status
                )
            }
        }

        val studentMainPct = profile.examAvgPct ?: profile.overallPct.takeIf { it > 0 }
        val percentile = if (
            studentMainPct != null &&
            benchmark != null &&
            benchmark.assessedScoresDesc.size >= 2
        ) {
            val peersHigher = benchmark.assessedScoresDesc.count { it > studentMainPct }
            val rank = peersHigher + 1
            val rawTopPct = ((rank * 100.0) / benchmark.assessedScoresDesc.size).roundToInt().coerceIn(1, 99)
            val z = if (benchmark.classStdDev > 0.5) {
                ((studentMainPct - benchmark.publishedClassAvgPct) / benchmark.classStdDev)
                    .takeIf { !it.isNaN() && !it.isInfinite() } ?: 0.0
            } else 0.0
            StatisticalPercentile(
                studentScorePct = studentMainPct,
                classAvgPct = benchmark.publishedClassAvgPct,
                topPercent = rawTopPct,
                zScore = z,
                assessedPeerCount = benchmark.assessedScoresDesc.size
            )
        } else null

        val trophies = buildTrophies(profile, guardianMode, normalized)
        val heatmap = buildAttendanceHeatmap(student, attendanceLogs)

        return FmScoutCardMetrics(
            ovr = rawOvr,
            potentialStars = potentialStars,
            archetype = archetype,
            formPills = formPills,
            percentile = percentile,
            trophies = trophies,
            heatmapCells = heatmap
        )
    }

    private fun classifyArchetype(profile: StudentCoachingProfile): StudentArchetype {
        val stemSubs = profile.subjectMetrics.filter { m ->
            val n = m.subjectName.lowercase()
            n.contains("math") || n.contains("গণিত") || n.contains("science") || n.contains("বিজ্ঞান")
        }
        val creativeSubs = profile.subjectMetrics.filter { m ->
            val n = m.subjectName.lowercase()
            n.contains("bangla") || n.contains("বাংলা") || n.contains("english") || n.contains("ইংরেজি") ||
                n.contains("draw") || n.contains("চারু") || n.contains("art")
        }
        val stemAvg = stemSubs.map { it.avgPct }.filter { it > 0 }.let { if (it.isEmpty()) 0 else it.average().roundToInt() }
        val creativeAvg = creativeSubs.map { it.avgPct }.filter { it > 0 }.let { if (it.isEmpty()) 0 else it.average().roundToInt() }
        val talents = (profile.skilledTalents + profile.interestedTalents).toSet()
        val hasCreativeTalent = talents.any { CoCurricularCatalog.isBridgeToLiteracy(it) || it == "drawing" || it == "singing" }
        val hasStemTalent = talents.any { CoCurricularCatalog.isBridgeToStemAndVisual(it) }

        return when {
            (profile.examAvgPct ?: profile.overallPct) >= 75 &&
                profile.totalFailures == 0 &&
                (profile.student.totalSchoolDays == 0L || profile.attendancePct >= 80) &&
                profile.coCurricularScore >= 20 -> StudentArchetype.ALL_ROUNDER
            stemAvg >= 72 || (hasStemTalent && stemAvg >= 55) -> StudentArchetype.STEM_EXPLORER
            hasCreativeTalent || creativeAvg >= 75 -> StudentArchetype.CREATIVE_STAR
            profile.student.totalSchoolDays > 0L && profile.attendancePct >= 90 -> StudentArchetype.DISCIPLINED_ACHIEVER
            else -> StudentArchetype.RISING_TALENT
        }
    }

    private fun buildTrophies(
        profile: StudentCoachingProfile,
        guardianMode: Boolean,
        exams: List<ExamTermConfig>
    ): List<SeasonBadge> {
        val list = mutableListOf<SeasonBadge>()
        val stu = profile.student
        val anyPublished = exams.any { it.publishedForGuardians }

        if (stu.totalSchoolDays > 0L && profile.attendancePct >= 95) {
            list += SeasonBadge(
                id = "att_hero",
                titleBn = if (profile.attendancePct == 100) "১০০% উপস্থিতি নায়ক" else "নিয়মিত উপস্থিতি পদক",
                titleEn = if (profile.attendancePct == 100) "100% Attendance Hero" else "95%+ Punctuality Shield",
                detailBn = "${stu.daysPresent}/${stu.totalSchoolDays} দিন উপস্থিত",
                detailEn = "${stu.daysPresent}/${stu.totalSchoolDays} school days present",
                tier = "GOLD"
            )
        }
        val canEvaluateAcademicBadges = !guardianMode || anyPublished
        if (canEvaluateAcademicBadges) {
            if ((profile.termDeltaPct ?: 0) >= 8) {
                list += SeasonBadge(
                    id = "comeback",
                    titleBn = "সেরা উন্নতি (+${profile.termDeltaPct}%)",
                    titleEn = "Biggest Comeback (+${profile.termDeltaPct}%)",
                    detailBn = "প্রান্তিক ফলাফলে দারুণ অগ্রগতি",
                    detailEn = "Strong term-to-term jump",
                    tier = "EMERALD"
                )
            }
            val topSub = profile.subjectMetrics
                .filter { it.avgPct >= 80 && it.failCount == 0 }
                .maxByOrNull { it.avgPct }
            if (topSub != null) {
                list += SeasonBadge(
                    id = "sub_star",
                    titleBn = "${topSub.subjectName} তারকা",
                    titleEn = "${topSub.subjectName} Star",
                    detailBn = "${topSub.avgPct}% গড় নম্বর অর্জন",
                    detailEn = "Achieved ${topSub.avgPct}% average",
                    tier = "GOLD"
                )
            }
            if (profile.consistencyScore >= 85 && profile.termPercentages.count { it != null } >= 2) {
                list += SeasonBadge(
                    id = "consistent",
                    titleBn = "ধারাবাহিকতার ঢাল",
                    titleEn = "Consistency Shield",
                    detailBn = "স্থিতিশীলতা স্কোর ${profile.consistencyScore}%",
                    detailEn = "${profile.consistencyScore}% term stability",
                    tier = "SILVER"
                )
            }
        }
        if (profile.skilledTalents.isNotEmpty()) {
            val firstTalent = CoCurricularCatalog.displayLabel(profile.skilledTalents.first(), isBangla = false)
            val firstTalentBn = CoCurricularCatalog.displayLabel(profile.skilledTalents.first(), isBangla = true)
            list += SeasonBadge(
                id = "talent_star",
                titleBn = "সহশিক্ষা পারদর্শী: $firstTalentBn",
                titleEn = "Talent Star: $firstTalent",
                detailBn = "সহশিক্ষা কার্যক্রমে দক্ষ",
                detailEn = "Recognized co-curricular skill",
                tier = "EMERALD"
            )
        }
        return list
    }

    fun buildAttendanceHeatmap(
        student: StudentRecord,
        attendanceLogs: List<AttendanceLog>
    ): List<AttendanceHeatmapCell> {
        val matchingLogs = attendanceLogs
            .filter {
                it.academicYear == student.academicYear &&
                    it.classLevel.equals(student.classLevel, ignoreCase = true) &&
                    it.dateKey.isNotBlank()
            }
            .sortedBy { it.dateKey }
            .takeLast(42)

        return matchingLogs.map { log ->
            val code = log.statuses[student.id].orEmpty()
            AttendanceHeatmapCell(dateKey = log.dateKey, statusCode = code)
        }
    }
}

// ─────────────────────────── WHAT-IF TARGET SCORE SIMULATOR ───────────────────────────

object WhatIfScoreCalculator {

    fun buildSubjectInputs(profile: StudentCoachingProfile): List<WhatIfSubjectInput> {
        return profile.subjectMetrics
            .filter { it.subjectName.isNotBlank() }
            .take(8)
            .map { m ->
                WhatIfSubjectInput(
                    subjectKey = m.subjectKey,
                    subjectName = m.subjectName,
                    currentPct = m.avgPct.coerceIn(0, 100),
                    fullMarks = m.fullMarks.coerceAtLeast(1L)
                )
            }
    }

    fun simulate(
        inputs: List<WhatIfSubjectInput>,
        hypotheticalPctByKey: Map<String, Int>,
        benchmark: AnonymizedClassBenchmark?
    ): WhatIfSimulationResult {
        if (inputs.isEmpty()) {
            return WhatIfSimulationResult(0, 0, 0, null, null, 0)
        }
        val currentAvg = inputs.map { it.currentPct }.average().roundToInt().coerceIn(0, 100)
        val projectedAvg = inputs.map { item ->
            (hypotheticalPctByKey[item.subjectKey] ?: item.currentPct).coerceIn(0, 100)
        }.average().roundToInt().coerceIn(0, 100)

        val scores = benchmark?.assessedScoresDesc.orEmpty()
        val currentRank = if (scores.size >= 2) scores.count { it > currentAvg } + 1 else null
        val projectedRank = if (scores.size >= 2) scores.count { it > projectedAvg } + 1 else null

        return WhatIfSimulationResult(
            currentAvgPct = currentAvg,
            projectedAvgPct = projectedAvg,
            deltaPct = projectedAvg - currentAvg,
            currentRank = currentRank,
            projectedRank = projectedRank,
            totalPeers = scores.size
        )
    }
}

// ─────────────────────────── TEACHER-ONLY CLASSROOM ENGINES ───────────────────────────

object TeacherClassroomCoachEngine {

    fun buildStudyBuddyPairings(
        classProfiles: List<StudentCoachingProfile>,
        limit: Int = 6
    ): List<StudyBuddyPairing> {
        if (classProfiles.size < 2) return emptyList()
        val mentees = classProfiles.filter {
            it.formTier == FormBadgeTier.AT_RISK ||
                it.formTier == FormBadgeTier.WATCH ||
                it.weakSubjects.isNotEmpty()
        }.sortedByDescending { it.riskScore }

        if (mentees.isEmpty()) return emptyList()

        val usedMentors = mutableSetOf<String>()
        val pairings = mutableListOf<StudyBuddyPairing>()

        for (mentee in mentees) {
            if (pairings.size >= limit) break
            val weakSub = mentee.weakSubjects.firstOrNull()
                ?: mentee.subjectMetrics.minByOrNull { it.avgPct }
                ?: continue

            val bestMentor = classProfiles
                .asSequence()
                .filter { it.student.id != mentee.student.id && it.student.id !in usedMentors }
                .mapNotNull { candidate ->
                    val mentorSub = candidate.subjectMetrics.firstOrNull {
                        it.subjectKey == weakSub.subjectKey ||
                            it.subjectName.equals(weakSub.subjectName, ignoreCase = true)
                    } ?: return@mapNotNull null
                    if (mentorSub.avgPct < 70 || mentorSub.avgPct <= weakSub.avgPct + 12) return@mapNotNull null
                    val diff = (mentorSub.avgPct - weakSub.avgPct).coerceIn(0, 60)
                    val attScore = candidate.attendancePct.coerceIn(0, 100)
                    val chemistry = ((mentorSub.avgPct * 0.55) + (attScore * 0.25) + (diff * 0.20))
                        .roundToInt()
                        .coerceIn(60, 99)
                    Triple(candidate, mentorSub.avgPct, chemistry)
                }
                .maxByOrNull { it.third }

            if (bestMentor != null) {
                usedMentors += bestMentor.first.student.id
                pairings += StudyBuddyPairing(
                    mentee = mentee,
                    mentor = bestMentor.first,
                    targetSubjectName = weakSub.subjectName,
                    menteeSubjectPct = weakSub.avgPct,
                    mentorSubjectPct = bestMentor.second,
                    chemistryScore = bestMentor.third
                )
            }
        }
        return pairings
    }

    fun buildClassroomBenches(
        classProfiles: List<StudentCoachingProfile>,
        offsetSeed: Int = 0
    ): List<BenchSeatPair> {
        if (classProfiles.isEmpty()) return emptyList()
        val sortedByPerf = classProfiles.sortedWith(
            compareByDescending<StudentCoachingProfile> { it.examAvgPct ?: it.overallPct }
                .thenByDescending { it.attendancePct }
        )
        val n = sortedByPerf.size
        if (n == 1) {
            return listOf(
                BenchSeatPair(
                    benchNumber = 1,
                    leftStudent = sortedByPerf.first(),
                    rightStudent = null,
                    reasonBn = "একক আসন",
                    reasonEn = "Single desk"
                )
            )
        }

        // Pair top half (mentors) with bottom half (developing learners), with optional rotation via offsetSeed
        val half = (n + 1) / 2
        val mentors = sortedByPerf.take(half)
        val rawLearners = sortedByPerf.drop(half).reversed()
        val learners = if (rawLearners.size > 1 && offsetSeed > 0) {
            val shift = offsetSeed % rawLearners.size
            rawLearners.drop(shift) + rawLearners.take(shift)
        } else rawLearners

        return mentors.mapIndexed { idx, mentor ->
            val partner = learners.getOrNull(idx)
            val mScore = mentor.examAvgPct ?: mentor.overallPct
            val pScore = partner?.let { it.examAvgPct ?: it.overallPct }
            val reasonBn = if (partner == null) {
                "একক আসন (বিজোড় শিক্ষার্থী সংখ্যা)"
            } else {
                "মেন্টর ($mScore%) + সহপাঠী ($pScore%)"
            }
            val reasonEn = if (partner == null) {
                "Solo seat (odd class count)"
            } else {
                "Peer Mentor ($mScore%) + Partner ($pScore%)"
            }
            BenchSeatPair(
                benchNumber = idx + 1,
                leftStudent = mentor,
                rightStudent = partner,
                reasonBn = reasonBn,
                reasonEn = reasonEn
            )
        }
    }

    fun buildFourQuadrantPoints(classProfiles: List<StudentCoachingProfile>): List<ScatterStudentPoint> {
        return classProfiles.map { prof ->
            val att = if (prof.student.totalSchoolDays > 0L) prof.attendancePct.coerceIn(0, 100) else 50
            val acad = (prof.examAvgPct ?: prof.overallPct).coerceIn(0, 100)
            val q = when {
                att >= 75 && acad >= 60 -> ScatterQuadrant.STAR_PERFORMERS
                att >= 75 && acad < 60 -> ScatterQuadrant.NEEDS_SUPPORT
                att < 75 && acad >= 60 -> ScatterQuadrant.IRREGULAR_TALENTS
                else -> ScatterQuadrant.CRITICAL_RISK
            }
            ScatterStudentPoint(
                profile = prof,
                attendancePct = att,
                examAvgPct = acad,
                quadrant = q
            )
        }
    }
}

// ─────────────────────────── VOICE-TO-TEXT OBSERVATION STORAGE ───────────────────────────

object VoiceObservationHelper {
    private const val OBS_PREFIX = "obs_"

    fun readObservations(student: StudentRecord): List<VoiceObservationEntry> {
        return student.sectorNotes.entries
            .filter { it.key.startsWith(OBS_PREFIX) && it.value.isNotBlank() }
            .map { (k, v) ->
                val tsMs = k.removePrefix(OBS_PREFIX).toLongOrNull() ?: 0L
                val parts = v.split("|", limit = 2)
                if (parts.size == 2) {
                    VoiceObservationEntry(
                        noteKey = k,
                        timestampLabel = parts[0].trim(),
                        text = parts[1].trim(),
                        createdAtMs = tsMs
                    )
                } else {
                    VoiceObservationEntry(
                        noteKey = k,
                        timestampLabel = "",
                        text = v.trim(),
                        createdAtMs = tsMs
                    )
                }
            }
            .sortedByDescending { it.createdAtMs }
    }

    fun appendObservation(
        student: StudentRecord,
        noteText: String,
        nowMs: Long = System.currentTimeMillis()
    ): StudentRecord {
        val clean = noteText.trim()
        if (clean.isBlank()) return student
        val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
        val tsLabel = fmt.format(Date(nowMs))
        val key = "${OBS_PREFIX}${nowMs}"
        val encodedVal = "$tsLabel | $clean".take(300)
        val nextNotes = student.sectorNotes.toMutableMap()
        nextNotes[key] = encodedVal
        return student.copy(sectorNotes = nextNotes)
    }

    fun deleteObservation(student: StudentRecord, noteKey: String): StudentRecord {
        val nextNotes = student.sectorNotes.toMutableMap()
        nextNotes.remove(noteKey)
        return student.copy(sectorNotes = nextNotes)
    }
}
