package com.example.data.model

import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Co-Curricular Interests & Talents catalog + 5-Point Coach/Scout Analytics Engine.
 * Designed as pure Kotlin logic so it executes fast on Dispatchers.Default and can be tested on JVM.
 */
data class TalentPreset(
    val id: String,
    val labelBn: String,
    val labelEn: String,
    val categoryBn: String,
    val categoryEn: String
) {
    fun localizedLabel(isBangla: Boolean): String = if (isBangla) labelBn else labelEn
}

object CoCurricularCatalog {
    val PRESETS = listOf(
        TalentPreset("drawing", "ছবি আঁকা", "Drawing & Art", "সৃজনশীলতা", "Creative"),
        TalentPreset("storytelling", "গল্প বলা", "Storytelling", "সাহিত্য ও প্রকাশ", "Expression"),
        TalentPreset("singing", "গান ও সংগীত", "Singing & Music", "সংস্কৃতি", "Culture"),
        TalentPreset("recitation", "আবৃত্তি ও উপস্থাপনা", "Recitation & Speaking", "সাহিত্য ও প্রকাশ", "Expression"),
        TalentPreset("sports", "খেলাধুলা", "Sports & Athletics", "ক্রীড়া", "Sports"),
        TalentPreset("cub_scout", "কাব স্কাউট", "Cub Scout", "নেতৃত্ব ও সেবা", "Scouting"),
        TalentPreset("craft_tlm", "উপকরণ তৈরি", "Craft & Teaching Aids", "হাতে-কলমে", "Hands-On"),
        TalentPreset("digital_content", "ডিজিটাল কনটেন্ট", "Digital Content & ICT", "প্রযুক্তি", "Digital"),
        TalentPreset("handwriting", "সুন্দর হাতের লেখা", "Handwriting", "একাডেমিক", "Academic"),
        TalentPreset("leadership", "দলনেতা ও শৃঙ্খলা", "Team Leadership", "নেতৃত্ব ও সেবা", "Leadership"),
        TalentPreset("gardening", "বাগান ও পরিবেশ", "Gardening & Nature", "সহশিক্ষা", "Nature")
    )

    private val presetById = PRESETS.associateBy { it.id }

    fun displayLabel(tagIdOrCustom: String, isBangla: Boolean): String {
        val preset = presetById[tagIdOrCustom]
        return preset?.localizedLabel(isBangla) ?: tagIdOrCustom
    }

    fun isBridgeToLiteracy(tag: String): Boolean =
        tag in setOf("storytelling", "recitation", "singing", "handwriting")

    fun isBridgeToStemAndVisual(tag: String): Boolean =
        tag in setOf("drawing", "craft_tlm", "digital_content")

    fun isBridgeToTeamAndDiscipline(tag: String): Boolean =
        tag in setOf("sports", "cub_scout", "leadership", "gardening")
}

enum class FormBadgeTier(
    val labelBn: String,
    val labelEn: String
) {
    TOP_FORM("শীর্ষ ফর্ম", "Top Form"),
    RISING_STAR("দ্রুত উন্নতিশীল", "Rising Star"),
    STEADY("স্থিতিশীল", "Steady"),
    WATCH("নজরদারি প্রয়োজন", "Needs Watch"),
    AT_RISK("ঝুঁকিপূর্ণ", "At Risk");

    fun localized(isBangla: Boolean): String = if (isBangla) labelBn else labelEn
}

data class SubjectCoachMetric(
    val subjectKey: String,
    val subjectName: String,
    val avgPct: Int,
    val classAvgPct: Int,
    val continuousPct: Int?,
    val summativePct: Int?,
    val fullMarks: Long,
    val failCount: Int,
    val absCount: Int,
    val latestGrade: String
)

enum class SubjectPriorityTier(val rank: Int) {
    CATEGORY_A_PLUS(0),
    CATEGORY_A(1),
    AUXILIARY(2)
}

data class SubjectPriorityInfo(
    val tier: SubjectPriorityTier,
    val canonicalOrder: Int
)

/**
 * Case-insensitive, NFC-normalized bilingual subject classifier for Student Profile Overview.
 * - Category A+: Bangla, English, Mathematics (Highest Priority — Core Literacy & Numeracy)
 * - Category A: Science, Bangladesh & Global Studies (Secondary Priority — Core Knowledge)
 * - Auxiliary: Physical & Mental Health, Arts & Crafts, Religious Studies, and all other subjects.
 */
object SubjectPriorityClassifier {
    private val whitespaceRegex = Regex("\\s+")
    private val bgsWordRegex = Regex("\\bbgs\\b")
    private val mathWordRegex = Regex("\\bmaths?\\b")
    private val artWordRegex = Regex("\\barts?\\b")

    private val auxiliaryKeywords = listOf(
        "শারীরিক",
        "মানসিক স্বাস্থ্য",
        "স্বাস্থ্য শিক্ষা",
        "physical",
        "mental health",
        "health education",
        "শিল্পকলা",
        "চারু",
        "কারুকলা",
        "arts & craft",
        "art & craft",
        "arts and craft",
        "drawing",
        "ধর্ম",
        "ইসলাম",
        "হিন্দু",
        "বৌদ্ধ",
        "খ্রিস্ট",
        "নৈতিক",
        "relig",
        "islam",
        "hindu",
        "buddh",
        "christian",
        "moral"
    )

    private val bgsKeywords = listOf(
        "বাংলাদেশ ও বিশ্ব",
        "বিশ্বপরিচয়",
        "বিশ্বপরিচয়",
        "বিশ্ব পরিচয়",
        "বিশ্ব পরিচয়",
        "bangladesh & global",
        "bangladesh and global",
        "global studies",
        "social studies",
        "social science"
    )

    private val banglaKeywords = listOf(
        "আমার বাংলা",
        "বাংলা",
        "bangla",
        "bengali"
    )

    private val englishKeywords = listOf(
        "english for today",
        "ইংরেজি",
        "english"
    )

    private val mathKeywords = listOf(
        "প্রাথমিক গণিত",
        "গণিত",
        "mathematics"
    )

    private val scienceKeywords = listOf(
        "প্রাথমিক বিজ্ঞান",
        "বিজ্ঞান",
        "science"
    )

    fun classify(rawSubjectName: String?): SubjectPriorityInfo {
        val raw = rawSubjectName?.trim().orEmpty()
        if (raw.isEmpty()) return SubjectPriorityInfo(SubjectPriorityTier.AUXILIARY, 99)
        val nfc = Normalizer.normalize(raw, Normalizer.Form.NFC)
        val clean = nfc.lowercase(Locale.ROOT).replace(whitespaceRegex, " ")

        if (auxiliaryKeywords.any { clean.contains(it) } || artWordRegex.containsMatchIn(clean)) {
            return SubjectPriorityInfo(SubjectPriorityTier.AUXILIARY, 99)
        }
        // Check BGS before Bangla because "বাংলাদেশ ও বিশ্বপরিচয়" contains "বাংলা"
        if (bgsKeywords.any { clean.contains(it) } || bgsWordRegex.containsMatchIn(clean)) {
            return SubjectPriorityInfo(SubjectPriorityTier.CATEGORY_A, 4)
        }
        if (banglaKeywords.any { clean.contains(it) }) {
            return SubjectPriorityInfo(SubjectPriorityTier.CATEGORY_A_PLUS, 0)
        }
        if (englishKeywords.any { clean.contains(it) }) {
            return SubjectPriorityInfo(SubjectPriorityTier.CATEGORY_A_PLUS, 1)
        }
        if (mathKeywords.any { clean.contains(it) } || mathWordRegex.containsMatchIn(clean)) {
            return SubjectPriorityInfo(SubjectPriorityTier.CATEGORY_A_PLUS, 2)
        }
        if (scienceKeywords.any { clean.contains(it) }) {
            return SubjectPriorityInfo(SubjectPriorityTier.CATEGORY_A, 3)
        }
        return SubjectPriorityInfo(SubjectPriorityTier.AUXILIARY, 99)
    }

    fun isAuxiliary(rawSubjectName: String?): Boolean =
        classify(rawSubjectName).tier == SubjectPriorityTier.AUXILIARY

    fun isCategoryAPlus(rawSubjectName: String?): Boolean =
        classify(rawSubjectName).tier == SubjectPriorityTier.CATEGORY_A_PLUS

    fun isCategoryA(rawSubjectName: String?): Boolean =
        classify(rawSubjectName).tier == SubjectPriorityTier.CATEGORY_A

    fun coreSubjectsInDisplayOrder(metrics: List<SubjectCoachMetric>?): List<SubjectCoachMetric> =
        metrics.orEmpty()
            .filter { !isAuxiliary(it.subjectName) }
            .sortedWith(
                compareBy<SubjectCoachMetric> { classify(it.subjectName).tier.rank }
                    .thenBy { classify(it.subjectName).canonicalOrder }
                    .thenBy { it.subjectName.lowercase(Locale.ROOT) }
            )

    fun sortForTopStrengths(metrics: List<SubjectCoachMetric>?): List<SubjectCoachMetric> =
        metrics.orEmpty()
            .filter { !isAuxiliary(it.subjectName) }
            .sortedWith(
                compareBy<SubjectCoachMetric> { classify(it.subjectName).tier.rank }
                    .thenByDescending { it.avgPct }
                    .thenBy { classify(it.subjectName).canonicalOrder }
            )

    fun sortForFocusNeeded(metrics: List<SubjectCoachMetric>?): List<SubjectCoachMetric> =
        metrics.orEmpty()
            .filter { !isAuxiliary(it.subjectName) }
            .sortedWith(
                compareBy<SubjectCoachMetric> { classify(it.subjectName).tier.rank }
                    .thenBy { it.avgPct }
                    .thenBy { classify(it.subjectName).canonicalOrder }
            )
}

data class ActionPlanItem(
    val audience: String, // "TEACHER" or "GUARDIAN"
    val titleBn: String,
    val titleEn: String,
    val detailBn: String,
    val detailEn: String
) {
    fun title(isBangla: Boolean): String = if (isBangla) titleBn else titleEn
    fun detail(isBangla: Boolean): String = if (isBangla) detailBn else detailEn
}

data class StudentCoachingProfile(
    val student: StudentRecord,
    val formTier: FormBadgeTier,
    val overallPct: Int,
    val examAvgPct: Int?,
    val attendancePct: Int,
    val continuousAvgPct: Int?,
    val summativeAvgPct: Int?,
    val consistencyScore: Int,
    val termPercentages: List<Int?>, // [T1, T2, T3]
    val termDeltaPct: Int?,         // latest - earliest
    val totalFailures: Int,
    val totalAbsents: Int,
    val riskScore: Int,
    val riskReasonsBn: List<String>,
    val riskReasonsEn: List<String>,
    val subjectMetrics: List<SubjectCoachMetric>,
    val strongSubjects: List<SubjectCoachMetric>,
    val weakSubjects: List<SubjectCoachMetric>,
    val scorecard5Metrics: List<Pair<String, Int>>, // Label -> 0..100
    val interestedTalents: List<String>,
    val skilledTalents: List<String>,
    val customTalents: List<String>,
    val coCurricularScore: Int,
    val actionPlan: List<ActionPlanItem>,
    val reportCardSummaryBn: String,
    val reportCardSummaryEn: String
) {
    fun riskReasons(isBangla: Boolean): List<String> = if (isBangla) riskReasonsBn else riskReasonsEn
    fun reportCardSummary(isBangla: Boolean): String = if (isBangla) reportCardSummaryBn else reportCardSummaryEn
}

data class SubjectBottleneckSummary(
    val subjectName: String,
    val assessedStudents: Int,
    val avgPct: Int,
    val continuousAvgPct: Int?,
    val summativeAvgPct: Int?,
    val passRatePct: Int,
    val failCount: Int,
    val absCount: Int
)

data class TalentCountSummary(
    val talentId: String,
    val labelBn: String,
    val labelEn: String,
    val interestedCount: Int,
    val skilledCount: Int
) {
    val totalCount: Int get() = interestedCount + skilledCount
    fun label(isBangla: Boolean): String = if (isBangla) labelBn else labelEn
}

data class GroupCoachingSummary(
    val totalStudents: Int,
    val avgExamPct: Int,
    val avgAttendancePct: Int,
    val avgContinuousPct: Int?,
    val avgSummativePct: Int?,
    val gradeTierCounts: List<Int>, // [80%+, 60-79%, 40-59%, 1-39% or F, Not Assessed]
    val atRiskStudents: List<StudentCoachingProfile>,
    val risingStars: List<StudentCoachingProfile>,
    val topPerformers: List<StudentCoachingProfile>,
    val subjectBottlenecks: List<SubjectBottleneckSummary>,
    val talentDistribution: List<TalentCountSummary>,
    val classActionRecommendationsBn: List<String>,
    val classActionRecommendationsEn: List<String>,
    val profilesByStudentId: Map<String, StudentCoachingProfile>
)

enum class WeaknessFinderCategory(val labelBn: String, val labelEn: String) {
    EXAM_SUBJECT("পরীক্ষা ও বিষয়ভিত্তিক দুর্বলতা", "Exam & Subject Weakness"),
    ATTENDANCE("উপস্থিতি ঝুঁকি", "Attendance Risk"),
    SUBJECT_FIELD("দক্ষতা ও শ্রেণিকক্ষ ফিল্ড", "Subject Skill Fields"),
    INCOMPLETE_DATA("অসম্পূর্ণ তথ্য / পোর্টাল", "Missing Portal / Info"),
    CO_CURRICULAR_TALENT("প্রতিভা ও সহশিক্ষা", "Talents & Interests");

    fun label(isBangla: Boolean): String = if (isBangla) labelBn else labelEn
}

enum class ExamWeaknessCondition(val labelBn: String, val labelEn: String) {
    FAIL_OR_UNDER_33("F / ৩৩% এর নিচে", "Fail / Under 33%"),
    UNDER_50("৫০% এর নিচে (গড় দুর্বল)", "Under 50%"),
    ABSENT_IN_EXAM("অনুপস্থিত (ABS / ABS+ F)", "Absent (ABS / ABS+ F)"),
    WEAK_CONTINUOUS("ধারাবাহিক অংশে দুর্বল (<৫০%)", "Weak Continuous (<50%)"),
    WEAK_SUMMATIVE("সামষ্টিক অংশে দুর্বল (<৫০%)", "Weak Summative (<50%)"),
    TERM_DROP("প্রান্তিকে নম্বর কমেছে", "Term-to-Term Drop");

    fun label(isBangla: Boolean): String = if (isBangla) labelBn else labelEn
}

enum class IncompleteFieldType(val labelBn: String, val labelEn: String) {
    MISSING_BRN("জন্ম নিবন্ধন (BRN) নেই", "Missing BRN"),
    MISSING_PHONE("অভিভাবকের ফোন নম্বর নেই", "Missing Phone"),
    MISSING_UNIQUE_ID("ইউনিক আইডি (UID) নেই", "Missing Unique ID"),
    LOW_COMPLETENESS("তথ্য পূর্ণতা ৬০% এর নিচে", "Completeness < 60%")
}

data class WeaknessFinderQuery(
    val classScope: String? = null, // null = Whole School
    val category: WeaknessFinderCategory = WeaknessFinderCategory.EXAM_SUBJECT,
    val subjectNameFilter: String? = null, // null = Any subject
    val examCondition: ExamWeaknessCondition = ExamWeaknessCondition.FAIL_OR_UNDER_33,
    val attendanceThresholdPct: Int = 75,
    val subjectFieldDefId: String? = null,
    val subjectFieldPairKey: String? = null, // "subjectId__fieldId"
    val incompleteType: IncompleteFieldType = IncompleteFieldType.MISSING_BRN,
    val talentId: String? = null, // null = Any talent
    val skilledOnlyForTalent: Boolean = false
)

data class WeaknessMatchItem(
    val student: StudentRecord,
    val headlineMetric: String,
    val detailBn: String,
    val detailEn: String,
    val urgencyRank: Int, // higher = more urgent
    val badgeTier: FormBadgeTier
)

object StudentCoachingAnalytics {

    private data class ClassAnalyticsPeerContext(
        val peers: List<StudentRecord>,
        val heldExamIds: Set<String>,
        val peerAvgBySubjectKey: Map<String, Int>,
        val peerAvgBySubjectNameLower: Map<String, Int>,
        val dynamicAvgBySubjectId: Map<String, Int>
    )

    private fun buildClassPeerContext(
        peers: List<StudentRecord>,
        subjects: List<SubjectDefinition>,
        normalizedExams: List<ExamTermConfig>,
        classLevel: String
    ): ClassAnalyticsPeerContext {
        val heldExamIds = ExamResultCalculator.computeHeldExamIds(peers, normalizedExams)
        val activeExamId = normalizedExams.lastOrNull()?.examId ?: ExamResultCalculator.FINAL_EXAM_ID
        val sumByKey = HashMap<String, Double>()
        val countByKey = HashMap<String, Int>()
        val sumByName = HashMap<String, Double>()
        val countByName = HashMap<String, Int>()

        peers.forEach { peer ->
            val pComb = ExamResultCalculator.computeCombinedThreeTermTotals(
                student = peer,
                examConfigs = normalizedExams,
                activeExamId = activeExamId,
                heldExamIds = heldExamIds
            )
            val seenKeys = HashSet<String>()
            val seenNames = HashSet<String>()
            pComb.subjectRows.forEach { pRow ->
                val avg = pRow.threeTermAverage ?: return@forEach
                val pct = ((avg / pRow.fullMarks.coerceAtLeast(1L).toDouble()) * 100.0).coerceIn(0.0, 100.0)
                if (seenKeys.add(pRow.subjectKey)) {
                    sumByKey[pRow.subjectKey] = (sumByKey[pRow.subjectKey] ?: 0.0) + pct
                    countByKey[pRow.subjectKey] = (countByKey[pRow.subjectKey] ?: 0) + 1
                }
                val nameLower = pRow.subjectName.lowercase()
                if (seenNames.add(nameLower)) {
                    sumByName[nameLower] = (sumByName[nameLower] ?: 0.0) + pct
                    countByName[nameLower] = (countByName[nameLower] ?: 0) + 1
                }
            }
        }

        val peerAvgByKey = sumByKey.mapValues { (k, sum) ->
            val cnt = countByKey[k] ?: 1
            (sum / cnt).roundToInt()
        }
        val peerAvgByName = sumByName.mapValues { (k, sum) ->
            val cnt = countByName[k] ?: 1
            (sum / cnt).roundToInt()
        }

        val classSubjects = subjects.filter { it.appliesToClass(classLevel) }
        val dynamicAvgs = HashMap<String, Int>(classSubjects.size)
        classSubjects.forEach { sub ->
            var sum = 0
            var cnt = 0
            peers.forEach { peer ->
                val p = peer.subjectPercentage(sub)
                if (p != null) {
                    sum += p
                    cnt++
                }
            }
            if (cnt > 0) {
                dynamicAvgs[sub.id] = (sum.toDouble() / cnt.toDouble()).roundToInt()
            }
        }

        return ClassAnalyticsPeerContext(
            peers = peers,
            heldExamIds = heldExamIds,
            peerAvgBySubjectKey = peerAvgByKey,
            peerAvgBySubjectNameLower = peerAvgByName,
            dynamicAvgBySubjectId = dynamicAvgs
        )
    }

    fun buildStudentProfile(
        student: StudentRecord,
        classPeers: List<StudentRecord>,
        subjects: List<SubjectDefinition>,
        examConfigs: List<ExamTermConfig>,
        isBangla: Boolean = true
    ): StudentCoachingProfile {
        val normalized = ExamDefaults.ensureThreeExams(examConfigs)
        val peers = classPeers.filter { it.classLevel == student.classLevel }.ifEmpty { listOf(student) }
        val peerCtx = buildClassPeerContext(
            peers = peers,
            subjects = subjects,
            normalizedExams = normalized,
            classLevel = student.classLevel
        )
        return buildStudentProfileWithContext(
            student = student,
            peerCtx = peerCtx,
            subjects = subjects,
            normalized = normalized,
            isBangla = isBangla
        )
    }

    private fun buildStudentProfileWithContext(
        student: StudentRecord,
        peerCtx: ClassAnalyticsPeerContext,
        subjects: List<SubjectDefinition>,
        normalized: List<ExamTermConfig>,
        isBangla: Boolean
    ): StudentCoachingProfile {
        val heldExamIds = peerCtx.heldExamIds
        val combined = ExamResultCalculator.computeCombinedThreeTermTotals(
            student = student,
            examConfigs = normalized,
            activeExamId = normalized.lastOrNull()?.examId ?: ExamResultCalculator.FINAL_EXAM_ID,
            heldExamIds = heldExamIds
        )

        val attendancePct = student.attendancePercentage()
        val hasAttendanceRecord = student.totalSchoolDays > 0L

        // Term percentages [T1, T2, T3]
        val termPcts = normalized.map { exam ->
            val sSummary = ExamResultCalculator.evaluateSingleStudentSummary(
                exam = exam,
                student = student,
                highestBySubjectId = emptyMap(),
                allExamConfigs = normalized,
                normalizedConfigs = normalized,
                heldExamIds = heldExamIds
            )
            val hasActivity = sSummary.scoredCount > 0 || sSummary.outcome == ExamPassOutcome.FAIL
            if (hasActivity) sSummary.percentage else null
        }

        val scoredTermPcts = termPcts.filterNotNull()
        val termDeltaPct = if (scoredTermPcts.size >= 2) {
            scoredTermPcts.last() - scoredTermPcts.first()
        } else null

        val consistencyScore = when {
            scoredTermPcts.isEmpty() -> 0
            scoredTermPcts.size == 1 -> scoredTermPcts.first()
            else -> {
                val maxSpread = (scoredTermPcts.max() - scoredTermPcts.min()).coerceIn(0, 100)
                (100 - maxSpread).coerceIn(0, 100)
            }
        }

        val contPctInputs = mutableListOf<Double>()
        val sumPctInputs = mutableListOf<Double>()
        var absCountTotal = 0

        val examSubjectMetrics = combined.subjectRows.map { row ->
            val full = row.fullMarks.coerceAtLeast(1L).toDouble()
            val breakdowns = listOf(row.term1, row.term2, row.term3).filter { it.hasAnyScore || it.isMissingInHeldExam }
            absCountTotal += breakdowns.count { it.isAbsent || it.hasAbsentPart }

            val stuAvgVal = row.threeTermAverage ?: breakdowns.mapNotNull { it.total }.let {
                if (it.isEmpty()) null else it.average()
            }
            val stuPct = if (stuAvgVal != null) ((stuAvgVal / full) * 100.0).roundToInt().coerceIn(0, 100) else 0

            val contList = breakdowns.mapNotNull { tb ->
                val spec = row.specByExamId[tb.examId]
                val assumedContFull = ((spec?.fullMarks ?: row.fullMarks) * 0.30).coerceAtLeast(1.0)
                val rawC = tb.continuous ?: if (tb.continuousAbsent) 0.0 else null
                rawC?.let { ((it / assumedContFull) * 100.0).coerceIn(0.0, 100.0) }
            }
            val sumList = breakdowns.mapNotNull { tb ->
                val spec = row.specByExamId[tb.examId]
                val assumedSumFull = ((spec?.fullMarks ?: row.fullMarks) * 0.70).coerceAtLeast(1.0)
                val rawS = tb.summative ?: if (tb.summativeAbsent) 0.0 else null
                rawS?.let { ((it / assumedSumFull) * 100.0).coerceIn(0.0, 100.0) }
            }
            val contPct = if (contList.isNotEmpty()) contList.average().roundToInt() else null
            val sumPct = if (sumList.isNotEmpty()) sumList.average().roundToInt() else null
            if (contPct != null) contPctInputs += contPct.toDouble()
            if (sumPct != null) sumPctInputs += sumPct.toDouble()

            val classAvg = peerCtx.peerAvgBySubjectKey[row.subjectKey]
                ?: peerCtx.peerAvgBySubjectNameLower[row.subjectName.lowercase()]
                ?: stuPct

            val failInTerms = breakdowns.count { it.isFailed }
            val absInTerms = breakdowns.count { it.isAbsent || it.hasAbsentPart }

            SubjectCoachMetric(
                subjectKey = row.subjectKey,
                subjectName = row.subjectName,
                avgPct = stuPct,
                classAvgPct = classAvg,
                continuousPct = contPct,
                summativePct = sumPct,
                fullMarks = row.fullMarks,
                failCount = failInTerms,
                absCount = absInTerms,
                latestGrade = row.activeTermGrade
            )
        }

        // Fallback if no examResults configured yet: use dynamic SubjectDefinition percentages
        val classSubjects = subjects.filter { it.appliesToClass(student.classLevel) }
        val finalSubjectMetrics = if (examSubjectMetrics.any { it.avgPct > 0 || it.failCount > 0 || it.absCount > 0 }) {
            examSubjectMetrics
        } else {
            val dynamicMetrics = classSubjects.mapNotNull { sub ->
                val pct = student.subjectPercentage(sub) ?: return@mapNotNull null
                val clsAvg = peerCtx.dynamicAvgBySubjectId[sub.id] ?: pct
                SubjectCoachMetric(
                    subjectKey = sub.id,
                    subjectName = sub.name,
                    avgPct = pct,
                    classAvgPct = clsAvg,
                    continuousPct = null,
                    summativePct = null,
                    fullMarks = 100L,
                    failCount = if (pct < 33) 1 else 0,
                    absCount = 0,
                    latestGrade = gradeLetterForPct(pct)
                )
            }
            dynamicMetrics.ifEmpty { examSubjectMetrics }
        }

        val totalFailures = ExamResultCalculator.countTotalFailuresAcrossAllExams(student, normalized, heldExamIds)
        val examAvgPct = if (scoredTermPcts.isNotEmpty()) {
            scoredTermPcts.average().roundToInt()
        } else {
            student.examPerformancePercentage(normalized)
        }
        val overallPct = student.overallPerformanceScore(classSubjects, normalized)
        val continuousAvgPct = if (contPctInputs.isNotEmpty()) contPctInputs.average().roundToInt() else null
        val summativeAvgPct = if (sumPctInputs.isNotEmpty()) sumPctInputs.average().roundToInt() else null

        val interested = student.interestedTalents()
        val skilled = student.skilledTalents()
        val custom = student.customTalents()
        val coCurricularScore = ((skilled.size * 30 + interested.size * 15 + custom.size * 20).coerceAtMost(100))

        // 1. Risk Reasons Detection
        val riskReasonsBn = mutableListOf<String>()
        val riskReasonsEn = mutableListOf<String>()
        var riskScore = 0

        if (hasAttendanceRecord && attendancePct < 75) {
            riskScore += if (attendancePct < 60) 35 else 22
            riskReasonsBn += "উপস্থিতি কম ($attendancePct% — ৭৫% এর নিচে)"
            riskReasonsEn += "Low attendance ($attendancePct% < 75%)"
        }
        if (absCountTotal > 0) {
            riskScore += (absCountTotal * 18).coerceAtMost(40)
            riskReasonsBn += "$absCountTotal বার পরীক্ষা বা অংশে অনুপস্থিত (ABS / ABS+ F)"
            riskReasonsEn += "$absCountTotal absent exam/part mark(s) (ABS / ABS+ F)"
        }
        if (totalFailures > 0) {
            riskScore += (totalFailures * 16).coerceAtMost(45)
            riskReasonsBn += "$totalFailures টি বিষয়-পর্বে অকৃতকার্য (F)"
            riskReasonsEn += "$totalFailures failed subject entry/entries (F)"
        }
        if (termDeltaPct != null && termDeltaPct <= -10) {
            riskScore += 20
            riskReasonsBn += "ধারাবাহিকতায় পতন: প্রান্তিকে ${abs(termDeltaPct)}% নম্বর কমেছে"
            riskReasonsEn += "Term drop: decreased by ${abs(termDeltaPct)}% across terms"
        }
        if (continuousAvgPct != null && summativeAvgPct != null) {
            if (summativeAvgPct + 15 < continuousAvgPct) {
                riskScore += 12
                riskReasonsBn += "শ্রেণিকক্ষে ভালো (${continuousAvgPct}%), কিন্তু লিখিত সামষ্টিক পরীক্ষায় দুর্বল (${summativeAvgPct}%)"
                riskReasonsEn += "Good in continuous (${continuousAvgPct}%), weak in written summative (${summativeAvgPct}%)"
            } else if (continuousAvgPct + 15 < summativeAvgPct) {
                riskScore += 10
                riskReasonsBn += "লিখিত পরীক্ষায় ভালো (${summativeAvgPct}%), কিন্তু নিয়মিত ক্লাসওয়ার্ক/ধারাবাহিকে ঘাটতি (${continuousAvgPct}%)"
                riskReasonsEn += "Strong written (${summativeAvgPct}%), needs better classwork (${continuousAvgPct}%)"
            }
        }
        val scoredSubs = finalSubjectMetrics.filter { it.avgPct > 0 || it.failCount > 0 || it.absCount > 0 }
        val weakSubjects = SubjectPriorityClassifier.sortForFocusNeeded(
            scoredSubs.filter { it.avgPct < 50 || it.failCount > 0 || it.absCount > 0 }
        )
        val strongSubjects = SubjectPriorityClassifier.sortForTopStrengths(
            scoredSubs.filter { it.avgPct >= 70 && it.failCount == 0 && it.absCount == 0 }
        )

        if (weakSubjects.isNotEmpty() && totalFailures == 0) {
            riskScore += 12
            val names = weakSubjects.take(2).joinToString(", ") { it.subjectName }
            riskReasonsBn += "বিশেষ মনোযোগ প্রয়োজন: $names (<৫০%)"
            riskReasonsEn += "Needs focus in: $names (<50%)"
        }

        val effectivePerf = examAvgPct ?: overallPct
        val formTier = when {
            riskScore >= 30 || totalFailures > 0 || absCountTotal > 0 || (hasAttendanceRecord && attendancePct < 65) ->
                FormBadgeTier.AT_RISK
            riskScore in 15..29 || weakSubjects.isNotEmpty() ->
                FormBadgeTier.WATCH
            termDeltaPct != null && termDeltaPct >= 8 ->
                FormBadgeTier.RISING_STAR
            effectivePerf >= 75 && totalFailures == 0 && (!hasAttendanceRecord || attendancePct >= 80) ->
                FormBadgeTier.TOP_FORM
            else ->
                FormBadgeTier.STEADY
        }

        // 4. Tailored Teacher & Guardian Action Plan (using Co-Curricular Talents as bridges!)
        val actionPlan = buildActionPlan(
            student = student,
            attendancePct = attendancePct,
            hasAttendance = hasAttendanceRecord,
            weakSubjects = weakSubjects,
            strongSubjects = strongSubjects,
            continuousAvgPct = continuousAvgPct,
            summativeAvgPct = summativeAvgPct,
            termDeltaPct = termDeltaPct,
            absCount = absCountTotal,
            talents = (skilled + interested).distinct()
        )

        // 5-Metric Coaching Scorecard
        val scorecard = listOf(
            (if (isBangla) "পরীক্ষা গড়" else "Exam Avg") to (examAvgPct ?: overallPct),
            (if (isBangla) "উপস্থিতি" else "Attendance") to if (hasAttendanceRecord) attendancePct else 0,
            (if (isBangla) "ধারাবাহিক" else "Continuous") to (continuousAvgPct ?: (examAvgPct ?: 0)),
            (if (isBangla) "ধারাবাহিকতা" else "Consistency") to consistencyScore,
            (if (isBangla) "সহশিক্ষা ও প্রতিভা" else "Talents") to coCurricularScore
        )

        // 5. 2-3 Line Report Card Summary (Bangla + English)
        val summaryBn = buildReportCardSummary(
            student = student,
            isBangla = true,
            examAvgPct = examAvgPct ?: overallPct,
            attendancePct = attendancePct,
            hasAttendance = hasAttendanceRecord,
            strongSubjects = strongSubjects,
            weakSubjects = weakSubjects,
            talents = (skilled + interested + custom).distinct(),
            formTier = formTier,
            totalFailures = totalFailures,
            termDeltaPct = termDeltaPct
        )
        val summaryEn = buildReportCardSummary(
            student = student,
            isBangla = false,
            examAvgPct = examAvgPct ?: overallPct,
            attendancePct = attendancePct,
            hasAttendance = hasAttendanceRecord,
            strongSubjects = strongSubjects,
            weakSubjects = weakSubjects,
            talents = (skilled + interested + custom).distinct(),
            formTier = formTier,
            totalFailures = totalFailures,
            termDeltaPct = termDeltaPct
        )

        return StudentCoachingProfile(
            student = student,
            formTier = formTier,
            overallPct = overallPct,
            examAvgPct = examAvgPct,
            attendancePct = attendancePct,
            continuousAvgPct = continuousAvgPct,
            summativeAvgPct = summativeAvgPct,
            consistencyScore = consistencyScore,
            termPercentages = termPcts,
            termDeltaPct = termDeltaPct,
            totalFailures = totalFailures,
            totalAbsents = absCountTotal,
            riskScore = riskScore,
            riskReasonsBn = riskReasonsBn,
            riskReasonsEn = riskReasonsEn,
            subjectMetrics = finalSubjectMetrics,
            strongSubjects = strongSubjects,
            weakSubjects = weakSubjects,
            scorecard5Metrics = scorecard,
            interestedTalents = interested,
            skilledTalents = skilled,
            customTalents = custom,
            coCurricularScore = coCurricularScore,
            actionPlan = actionPlan,
            reportCardSummaryBn = summaryBn,
            reportCardSummaryEn = summaryEn
        )
    }

    fun buildGroupSummary(
        students: List<StudentRecord>,
        allYearStudents: List<StudentRecord>,
        subjects: List<SubjectDefinition>,
        examConfigs: List<ExamTermConfig>,
        isBangla: Boolean = true
    ): GroupCoachingSummary {
        if (students.isEmpty()) {
            return GroupCoachingSummary(
                totalStudents = 0,
                avgExamPct = 0,
                avgAttendancePct = 0,
                avgContinuousPct = null,
                avgSummativePct = null,
                gradeTierCounts = listOf(0, 0, 0, 0, 0),
                atRiskStudents = emptyList(),
                risingStars = emptyList(),
                topPerformers = emptyList(),
                subjectBottlenecks = emptyList(),
                talentDistribution = emptyList(),
                classActionRecommendationsBn = emptyList(),
                classActionRecommendationsEn = emptyList(),
                profilesByStudentId = emptyMap()
            )
        }

        val normalized = ExamDefaults.ensureThreeExams(examConfigs)
        val peersByClass = allYearStudents.groupBy { it.classLevel }
        val peerCtxByClass = HashMap<String, ClassAnalyticsPeerContext>(peersByClass.size + 1)
        val profiles = students.map { stu ->
            val peerCtx = peerCtxByClass.getOrPut(stu.classLevel) {
                val peers = peersByClass[stu.classLevel]?.takeIf { it.isNotEmpty() }
                    ?: students.filter { it.classLevel == stu.classLevel }.ifEmpty { listOf(stu) }
                buildClassPeerContext(
                    peers = peers,
                    subjects = subjects,
                    normalizedExams = normalized,
                    classLevel = stu.classLevel
                )
            }
            buildStudentProfileWithContext(
                student = stu,
                peerCtx = peerCtx,
                subjects = subjects,
                normalized = normalized,
                isBangla = isBangla
            )
        }
        val profileMap = profiles.associateBy { it.student.id }

        val examScores = profiles.mapNotNull { it.examAvgPct }
        val avgExam = if (examScores.isNotEmpty()) examScores.average().roundToInt() else {
            profiles.map { it.overallPct }.filter { it > 0 }.let { if (it.isEmpty()) 0 else it.average().roundToInt() }
        }
        val attScores = profiles.filter { it.student.totalSchoolDays > 0 }.map { it.attendancePct }
        val avgAtt = if (attScores.isNotEmpty()) attScores.average().roundToInt() else 0

        val contScores = profiles.mapNotNull { it.continuousAvgPct }
        val sumScores = profiles.mapNotNull { it.summativeAvgPct }
        val avgCont = if (contScores.isNotEmpty()) contScores.average().roundToInt() else null
        val avgSum = if (sumScores.isNotEmpty()) sumScores.average().roundToInt() else null

        val tier80Plus = profiles.count { (it.examAvgPct ?: it.overallPct) >= 80 && it.totalFailures == 0 }
        val tier60To79 = profiles.count { (it.examAvgPct ?: it.overallPct) in 60..79 && it.totalFailures == 0 }
        val tier40To59 = profiles.count { (it.examAvgPct ?: it.overallPct) in 40..59 && it.totalFailures == 0 }
        val tierFailOrLow = profiles.count {
            val pct = it.examAvgPct ?: it.overallPct
            it.totalFailures > 0 || it.totalAbsents > 0 || (pct in 1..39)
        }
        val tierNotAssessed = (profiles.size - (tier80Plus + tier60To79 + tier40To59 + tierFailOrLow)).coerceAtLeast(0)

        val atRisk = profiles
            .filter { it.formTier == FormBadgeTier.AT_RISK || it.formTier == FormBadgeTier.WATCH }
            .sortedWith(compareByDescending<StudentCoachingProfile> { it.riskScore }.thenBy { it.examAvgPct ?: it.overallPct })

        val rising = profiles
            .filter { (it.termDeltaPct ?: 0) >= 5 }
            .sortedByDescending { it.termDeltaPct ?: 0 }

        val topPerf = profiles
            .filter { it.totalFailures == 0 && (it.examAvgPct ?: it.overallPct) > 0 }
            .sortedWith(
                compareByDescending<StudentCoachingProfile> { it.examAvgPct ?: it.overallPct }
                    .thenByDescending { it.consistencyScore }
                    .thenByDescending { it.attendancePct }
            )

        // Aggregate per-subject bottlenecks across all selected profiles
        val subjectGrouped = profiles.flatMap { prof ->
            prof.subjectMetrics.map { m -> prof.student.id to m }
        }.groupBy { it.second.subjectName.trim() }

        val bottlenecks = subjectGrouped.entries.mapNotNull { (subName, entries) ->
            if (subName.isBlank()) return@mapNotNull null
            val metrics = entries.map { it.second }
            val assessed = metrics.count { it.avgPct > 0 || it.failCount > 0 || it.absCount > 0 }
            if (assessed == 0) return@mapNotNull null
            val avgSubPct = metrics.filter { it.avgPct > 0 || it.failCount > 0 }.let {
                if (it.isEmpty()) 0 else it.map { m -> m.avgPct }.average().roundToInt()
            }
            val cAvg = metrics.mapNotNull { it.continuousPct }.let { if (it.isEmpty()) null else it.average().roundToInt() }
            val sAvg = metrics.mapNotNull { it.summativePct }.let { if (it.isEmpty()) null else it.average().roundToInt() }
            val fails = metrics.count { it.failCount > 0 }
            val absents = metrics.count { it.absCount > 0 }
            val passedCount = (assessed - fails).coerceAtLeast(0)
            val passRate = ((passedCount * 100.0) / assessed.coerceAtLeast(1)).roundToInt()
            SubjectBottleneckSummary(
                subjectName = subName,
                assessedStudents = assessed,
                avgPct = avgSubPct,
                continuousAvgPct = cAvg,
                summativeAvgPct = sAvg,
                passRatePct = passRate,
                failCount = fails,
                absCount = absents
            )
        }.sortedWith(compareBy<SubjectBottleneckSummary> { it.avgPct }.thenByDescending { it.failCount })

        // Co-curricular talent distribution
        val talentCounts = CoCurricularCatalog.PRESETS.mapNotNull { preset ->
            val intCount = students.count { preset.id in it.interestedTalents() }
            val skCount = students.count { preset.id in it.skilledTalents() }
            if (intCount + skCount == 0) null
            else TalentCountSummary(
                talentId = preset.id,
                labelBn = preset.labelBn,
                labelEn = preset.labelEn,
                interestedCount = intCount,
                skilledCount = skCount
            )
        }.sortedByDescending { it.totalCount }

        val recsBn = mutableListOf<String>()
        val recsEn = mutableListOf<String>()
        val weakestSub = bottlenecks.firstOrNull()
        if (weakestSub != null && (weakestSub.failCount > 0 || weakestSub.avgPct < 60)) {
            recsBn += "${weakestSub.subjectName} বিষয়ে সবচেয়ে বেশি ঘাটতি (গড় ${weakestSub.avgPct}%, ${weakestSub.failCount} জন অকৃতকার্য) — প্রতি সপ্তাহে ২টি রিমেডিয়াল ক্লাস নিন।"
            recsEn += "${weakestSub.subjectName} shows the lowest avg (${weakestSub.avgPct}%, ${weakestSub.failCount} failed) — add 2 weekly remedial drills."
        }
        if (avgCont != null && avgSum != null && avgSum + 10 < avgCont) {
            recsBn += "ক্লাস মূল্যায়ন ভালো ($avgCont%), কিন্তু লিখিত পরীক্ষায় গড় কম ($avgSum%) — মডেল টেস্ট ও খাতায় লেখা অনুশীলন বাড়ান।"
            recsEn += "Continuous avg ($avgCont%) exceeds summative ($avgSum%) — add timed written practice tests."
        }
        val lowAttCount = profiles.count { it.student.totalSchoolDays > 0 && it.attendancePct < 75 }
        if (lowAttCount > 0) {
            recsBn += "$lowAttCount জন শিক্ষার্থীর উপস্থিতি ৭৫% এর নিচে — অভিভাবকদের সাথে ফোনে/গ্রুপে যোগাযোগ করুন।"
            recsEn += "$lowAttCount student(s) below 75% attendance — schedule guardian follow-up calls."
        }
        if (atRisk.isNotEmpty()) {
            recsBn += "${atRisk.size} জন ঝুঁকিপূর্ণ/নজরদারি শিক্ষার্থীকে জোড়ায় (Peer Buddy) বসিয়ে বিশেষ সহায়তা দিন।"
            recsEn += "Pair ${atRisk.size} at-risk/watch student(s) with top-form peer buddies for guided revision."
        }

        return GroupCoachingSummary(
            totalStudents = students.size,
            avgExamPct = avgExam,
            avgAttendancePct = avgAtt,
            avgContinuousPct = avgCont,
            avgSummativePct = avgSum,
            gradeTierCounts = listOf(tier80Plus, tier60To79, tier40To59, tierFailOrLow, tierNotAssessed),
            atRiskStudents = atRisk,
            risingStars = rising,
            topPerformers = topPerf,
            subjectBottlenecks = bottlenecks,
            talentDistribution = talentCounts,
            classActionRecommendationsBn = recsBn,
            classActionRecommendationsEn = recsEn,
            profilesByStudentId = profileMap
        )
    }

    fun queryWeakOrTargetStudents(
        query: WeaknessFinderQuery,
        allStudents: List<StudentRecord>,
        groupSummary: GroupCoachingSummary,
        subjects: List<SubjectDefinition>,
        customFields: List<CustomFieldDef>,
        isBangla: Boolean = true
    ): List<WeaknessMatchItem> {
        val scoped = if (query.classScope.isNullOrBlank()) allStudents else {
            allStudents.filter { it.classLevel == query.classScope }
        }
        val results = mutableListOf<WeaknessMatchItem>()

        when (query.category) {
            WeaknessFinderCategory.EXAM_SUBJECT -> {
                scoped.forEach { stu ->
                    val prof = groupSummary.profilesByStudentId[stu.id] ?: return@forEach
                    val targetSubs = if (query.subjectNameFilter.isNullOrBlank()) {
                        prof.subjectMetrics
                    } else {
                        prof.subjectMetrics.filter {
                            it.subjectName.equals(query.subjectNameFilter, ignoreCase = true)
                        }
                    }
                    val matchedSubs = targetSubs.filter { sub ->
                        val hasData = sub.avgPct > 0 || sub.failCount > 0 || sub.absCount > 0
                        when (query.examCondition) {
                            ExamWeaknessCondition.FAIL_OR_UNDER_33 -> sub.failCount > 0 || (hasData && sub.avgPct < 33)
                            ExamWeaknessCondition.UNDER_50 -> hasData && sub.avgPct < 50
                            ExamWeaknessCondition.ABSENT_IN_EXAM -> sub.absCount > 0
                            ExamWeaknessCondition.WEAK_CONTINUOUS -> sub.continuousPct != null && sub.continuousPct < 50
                            ExamWeaknessCondition.WEAK_SUMMATIVE -> sub.summativePct != null && sub.summativePct < 50
                            ExamWeaknessCondition.TERM_DROP -> (prof.termDeltaPct ?: 0) <= -8
                        }
                    }
                    val termDropWhole = query.examCondition == ExamWeaknessCondition.TERM_DROP && (prof.termDeltaPct ?: 0) <= -8
                    if (matchedSubs.isNotEmpty() || termDropWhole) {
                        val worst = matchedSubs.minByOrNull { it.avgPct }
                        val headline = when {
                            query.examCondition == ExamWeaknessCondition.TERM_DROP && prof.termDeltaPct != null ->
                                "${prof.termDeltaPct}%"
                            query.examCondition == ExamWeaknessCondition.ABSENT_IN_EXAM ->
                                "ABS (${matchedSubs.sumOf { it.absCount }})"
                            worst != null -> "${worst.avgPct}%"
                            else -> "${prof.examAvgPct ?: prof.overallPct}%"
                        }
                        val subSummary = matchedSubs.take(3).joinToString(", ") { "${it.subjectName} (${it.avgPct}%)" }
                        val detailBn = if (termDropWhole && subSummary.isBlank()) {
                            "প্রান্তিকে ${abs(prof.termDeltaPct ?: 0)}% নম্বর কমেছে"
                        } else {
                            subSummary.ifBlank { "অবস্থা: ${prof.formTier.labelBn}" }
                        }
                        val detailEn = if (termDropWhole && subSummary.isBlank()) {
                            "Dropped ${abs(prof.termDeltaPct ?: 0)}% across terms"
                        } else {
                            subSummary.ifBlank { prof.formTier.labelEn }
                        }
                        val urgency = prof.riskScore + (matchedSubs.sumOf { it.failCount } * 15) + (100 - (worst?.avgPct ?: 50))
                        results += WeaknessMatchItem(stu, headline, detailBn, detailEn, urgency, prof.formTier)
                    }
                }
            }

            WeaknessFinderCategory.ATTENDANCE -> {
                scoped.forEach { stu ->
                    val prof = groupSummary.profilesByStudentId[stu.id]
                    val att = stu.attendancePercentage()
                    val matched = stu.totalSchoolDays > 0 && att < query.attendanceThresholdPct
                    if (matched) {
                        results += WeaknessMatchItem(
                            student = stu,
                            headlineMetric = "$att%",
                            detailBn = "উপস্থিতি: ${stu.daysPresent}/${stu.totalSchoolDays} দিন ($att%)",
                            detailEn = "Attendance: ${stu.daysPresent}/${stu.totalSchoolDays} days ($att%)",
                            urgencyRank = (100 - att) + (prof?.riskScore ?: 0),
                            badgeTier = prof?.formTier ?: FormBadgeTier.WATCH
                        )
                    }
                }
            }

            WeaknessFinderCategory.SUBJECT_FIELD -> {
                val pair = query.subjectFieldPairKey?.split("__")
                val targetSubId = pair?.getOrNull(0)
                val targetFieldId = pair?.getOrNull(1)
                val targetSub = subjects.firstOrNull { it.id == targetSubId }
                val targetField = targetSub?.fields?.firstOrNull { it.fieldId == targetFieldId }
                if (targetSub != null && targetField != null) {
                    scoped.forEach { stu ->
                        if (!targetSub.appliesToClass(stu.classLevel)) return@forEach
                        val prof = groupSummary.profilesByStudentId[stu.id]
                        val raw = stu.subjectValue(targetSub.id, targetField.fieldId).trim()
                        val isWeak = when (targetField.fieldType) {
                            CustomFieldTypes.NUMBER -> {
                                val num = raw.toDoubleOrNull()
                                val max = if (targetField.maxMarks > 0L) targetField.maxMarks.toDouble() else 100.0
                                num == null || ((num / max) * 100.0) < 50.0
                            }
                            CustomFieldTypes.LEVEL -> raw.isBlank() || raw == "Needs Help" || raw == "Average"
                            CustomFieldTypes.YES_NO -> raw.isBlank() || raw == "No"
                            else -> raw.isBlank()
                        }
                        if (isWeak) {
                            val shownVal = if (raw.isBlank()) (if (isBangla) "ফাঁকা" else "Blank") else raw
                            results += WeaknessMatchItem(
                                student = stu,
                                headlineMetric = shownVal,
                                detailBn = "${targetSub.name} → ${targetField.label}: $shownVal",
                                detailEn = "${targetSub.name} → ${targetField.label}: $shownVal",
                                urgencyRank = if (raw == "Needs Help" || raw == "No") 90 else if (raw.isBlank()) 40 else 65,
                                badgeTier = prof?.formTier ?: FormBadgeTier.WATCH
                            )
                        }
                    }
                }
            }

            WeaknessFinderCategory.INCOMPLETE_DATA -> {
                scoped.forEach { stu ->
                    val prof = groupSummary.profilesByStudentId[stu.id]
                    val brn = GovtPortalHelper.resolveFieldValue(stu, GovtPortalHelper.PRESET_FIELDS.first { it.id == "cf_govt_brn" }, customFields)
                    val (filled, max) = stu.filledFieldProgress(customFields, subjects.filter { it.appliesToClass(stu.classLevel) })
                    val pct = (filled * 100) / max
                    val matched = when (query.incompleteType) {
                        IncompleteFieldType.MISSING_BRN -> brn.isBlank()
                        IncompleteFieldType.MISSING_PHONE -> stu.guardianPhone.isBlank()
                        IncompleteFieldType.MISSING_UNIQUE_ID -> stu.uniqueStudentId.isBlank()
                        IncompleteFieldType.LOW_COMPLETENESS -> pct < 60
                    }
                    if (matched) {
                        results += WeaknessMatchItem(
                            student = stu,
                            headlineMetric = "$pct%",
                            detailBn = "${query.incompleteType.labelBn} (তথ্য পূর্ণতা $filled/$max)",
                            detailEn = "${query.incompleteType.labelEn} ($filled/$max fields)",
                            urgencyRank = 100 - pct,
                            badgeTier = prof?.formTier ?: FormBadgeTier.STEADY
                        )
                    }
                }
            }

            WeaknessFinderCategory.CO_CURRICULAR_TALENT -> {
                scoped.forEach { stu ->
                    val prof = groupSummary.profilesByStudentId[stu.id]
                    val skilled = stu.skilledTalents()
                    val interested = stu.interestedTalents()
                    val custom = stu.customTalents()
                    val targetId = query.talentId
                    val matched = if (targetId.isNullOrBlank()) {
                        if (query.skilledOnlyForTalent) skilled.isNotEmpty()
                        else (skilled.isNotEmpty() || interested.isNotEmpty() || custom.isNotEmpty())
                    } else {
                        if (query.skilledOnlyForTalent) targetId in skilled
                        else (targetId in skilled || targetId in interested || targetId in custom)
                    }
                    if (matched) {
                        val tagsToShow = if (targetId.isNullOrBlank()) {
                            (skilled.map { "★ ${CoCurricularCatalog.displayLabel(it, isBangla)}" } +
                                interested.map { CoCurricularCatalog.displayLabel(it, isBangla) } +
                                custom.filterNot { it in skilled || it in interested }).take(3)
                        } else {
                            val badge = if (targetId in skilled) "★ " else ""
                            listOf("$badge${CoCurricularCatalog.displayLabel(targetId, isBangla)}")
                        }
                        val isSkilledHit = if (targetId.isNullOrBlank()) skilled.isNotEmpty() else targetId in skilled
                        results += WeaknessMatchItem(
                            student = stu,
                            headlineMetric = if (isSkilledHit) "★ Skilled" else "Interested",
                            detailBn = tagsToShow.joinToString(" • "),
                            detailEn = tagsToShow.joinToString(" • "),
                            urgencyRank = if (isSkilledHit) 100 else 60,
                            badgeTier = prof?.formTier ?: FormBadgeTier.STEADY
                        )
                    }
                }
            }
        }

        return results.sortedWith(
            compareByDescending<WeaknessMatchItem> { it.urgencyRank }
                .thenBy { it.student.classLevel }
                .thenBy { it.student.rollSortKey() }
        )
    }

    private fun buildActionPlan(
        student: StudentRecord,
        attendancePct: Int,
        hasAttendance: Boolean,
        weakSubjects: List<SubjectCoachMetric>,
        strongSubjects: List<SubjectCoachMetric>,
        continuousAvgPct: Int?,
        summativeAvgPct: Int?,
        termDeltaPct: Int?,
        absCount: Int,
        talents: List<String>
    ): List<ActionPlanItem> {
        val list = mutableListOf<ActionPlanItem>()
        val coreWeakSubjects = SubjectPriorityClassifier.sortForFocusNeeded(weakSubjects)
        val coreStrongSubjects = SubjectPriorityClassifier.sortForTopStrengths(strongSubjects)
        val weakName = coreWeakSubjects.firstOrNull()?.subjectName
        val strongName = coreStrongSubjects.firstOrNull()?.subjectName

        // 1. Academic / Subject teacher action
        if (weakName != null) {
            list += ActionPlanItem(
                audience = "TEACHER",
                titleBn = "$weakName বিষয়ে বিশেষ অনুশীলন",
                titleEn = "Focused Practice in $weakName",
                detailBn = "প্রতিদিন ক্লাস শেষে ১০ মিনিট সহজ উদাহরণ ও বোর্ড প্র্যাকটিস দিন; সপ্তাহে ১টি ছোট মূল্যায়ন নিন।",
                detailEn = "Give 10 minutes of guided board practice daily and 1 short weekly checkpoint quiz."
            )
        } else if (strongName != null) {
            list += ActionPlanItem(
                audience = "TEACHER",
                titleBn = "$strongName ও শীর্ষ মান ধরে রাখা",
                titleEn = "Stretch Goals in $strongName",
                detailBn = "${student.primaryName()} ভালো করছে — সৃজনশীল প্রশ্ন ও সহপাঠীদের সাহায্য করার দায়িত্ব দিয়ে আত্মবিশ্বাস আরও বাড়ান।",
                detailEn = "Assign creative problem sets and peer-helper leadership roles to keep momentum high."
            )
        }

        // 2. Continuous vs Summative coaching
        if (continuousAvgPct != null && summativeAvgPct != null && summativeAvgPct + 12 < continuousAvgPct) {
            list += ActionPlanItem(
                audience = "TEACHER",
                titleBn = "লিখিত পরীক্ষার ভয় কাটানো ও সময় ব্যবস্থাপনা",
                titleEn = "Written Exam Readiness",
                detailBn = "ক্লাসে পারদর্শী হলেও লিখিত অংশে কম নম্বর পাচ্ছে — সময় ধরে খাতায় লেখার মডেল টেস্ট নিন।",
                detailEn = "Strong classwork isn't fully showing on written papers — practice timed mock questions."
            )
        } else if (termDeltaPct != null && termDeltaPct <= -8) {
            list += ActionPlanItem(
                audience = "TEACHER",
                titleBn = "নম্বর কমে যাওয়ার কারণ যাচাই",
                titleEn = "Diagnose Recent Score Drop",
                detailBn = "সাম্প্রতিক প্রান্তিকে ফলাফল কিছুটা কমেছে; ক্লাসে একান্তে কথা বলে কোনো পড়ার জড়তা বা সমস্যা আছে কিনা জানুন।",
                detailEn = "Check in one-on-one to identify what caused the recent term dip."
            )
        }

        // 3. Co-curricular Talent -> Academic Bridge (Teacher coaching insight!)
        val talentBridge = talents.firstOrNull()
        if (talentBridge != null) {
            val tBn = CoCurricularCatalog.displayLabel(talentBridge, true)
            val tEn = CoCurricularCatalog.displayLabel(talentBridge, false)
            val bridgeBn = when {
                CoCurricularCatalog.isBridgeToVisual(talentBridge) || CoCurricularCatalog.isBridgeToStemAndVisual(talentBridge) ->
                    "'$tBn' প্রতিভাকে কাজে লাগিয়ে চার্ট, ছবি বা ডিজিটাল উপকরণ বানিয়ে দুর্বল বিষয়গুলো শেখালে দ্রুত আয়ত্ত করতে পারবে।"
                CoCurricularCatalog.isBridgeToLiteracy(talentBridge) ->
                    "'$tBn' দক্ষতাকে কাজে লাগিয়ে পড়াশোনার পাঠগুলো নিজের ভাষায় উপস্থাপন করতে উৎসাহিত করুন — এতে বাংলা ও ইংরেজি ভীতি কাটবে।"
                else ->
                    "'$tBn' এর শৃঙ্খলা ও দলগত চেতনাকে ক্লাসের পড়াশোনা ও গ্রুপ স্টাডিতে নেতৃত্ব দেওয়ার কাজে লাগান।"
            }
            val bridgeEn = "Use student's strength in '$tEn' for creative visual/group learning activities to boost engagement in academic lessons."
            list += ActionPlanItem(
                audience = "TEACHER",
                titleBn = "প্রতিভার মাধ্যমে পড়াশোনায় আগ্রহ বৃদ্ধি ($tBn)",
                titleEn = "Talent-Powered Learning ($tEn)",
                detailBn = bridgeBn,
                detailEn = bridgeEn
            )
        }

        // 4. Guardian actions
        if (absCount > 0 || (hasAttendance && attendancePct < 75)) {
            list += ActionPlanItem(
                audience = "GUARDIAN",
                titleBn = "নিয়মিত স্কুলে পাঠানো ও পরীক্ষার উপস্থিতি নিশ্চিত করা",
                titleEn = "Ensure Regular Attendance & Exam Presence",
                detailBn = "উপস্থিতি ও পরীক্ষায় অনুপস্থিতি ফলাফলের বড় ক্ষতি করছে — অসুস্থতা ছাড়া কোনো ক্লাস বা পরীক্ষা মিস যেন না হয় খেয়াল রাখুন।",
                detailEn = "Missed classes and exams directly lower term averages — prioritize daily school attendance."
            )
        }

        list += ActionPlanItem(
            audience = "GUARDIAN",
            titleBn = if (weakName != null) "বাসায় $weakName বিষয়ে নিয়মিত অনুশীলন" else "বাসায় পড়ার নির্দিষ্ট রুটিন ও উৎসাহ",
            titleEn = if (weakName != null) "Daily Home Revision in $weakName" else "Steady Home Study Routine",
            detailBn = if (weakName != null) {
                "সন্ধ্যায় অন্তত ৩০ মিনিট $weakName অনুশীলন ও শিক্ষকের দেওয়া বাড়ির কাজ নিয়মিত দেখে দিন।"
            } else {
                "প্রতিদিন নির্দিষ্ট সময়ে ৩০–৪৫ মিনিট পাঠ্যবই রিভিশন ও ভালো কাজের প্রশংসা অব্যাহত রাখুন।"
            },
            detailEn = if (weakName != null) {
                "Spend 30 minutes each evening reviewing $weakName homework and class notes together."
            } else {
                "Keep a consistent 30–45 minute daily reading routine and encourage creative hobbies."
            }
        )

        return list
    }

    private fun buildReportCardSummary(
        student: StudentRecord,
        isBangla: Boolean,
        examAvgPct: Int,
        attendancePct: Int,
        hasAttendance: Boolean,
        strongSubjects: List<SubjectCoachMetric>,
        weakSubjects: List<SubjectCoachMetric>,
        talents: List<String>,
        formTier: FormBadgeTier,
        totalFailures: Int,
        termDeltaPct: Int?
    ): String {
        val name = student.primaryName().ifBlank { if (isBangla) "শিক্ষার্থী" else "Student" }
        val topSub = strongSubjects.firstOrNull()?.subjectName
        val focusSub = weakSubjects.firstOrNull()?.subjectName
        val talentLabel = talents.firstOrNull()?.let { CoCurricularCatalog.displayLabel(it, isBangla) }

        return if (isBangla) {
            val line1 = when {
                formTier == FormBadgeTier.TOP_FORM ->
                    "$name সামগ্রিকভাবে চমৎকার ফলাফল করছে (গড় $examAvgPct%" + (if (hasAttendance) ", উপস্থিতি $attendancePct%" else "") + ")।"
                formTier == FormBadgeTier.RISING_STAR ->
                    "$name আগের প্রান্তিকের চেয়ে +${termDeltaPct ?: 0}% উন্নতি করে দারুণ অগ্রগতি দেখিয়েছে (বর্তমান গড় $examAvgPct%)।"
                totalFailures > 0 ->
                    "$name পরীক্ষায় $totalFailures টি অংশে অকৃতকার্য হয়েছে এবং বর্তমান গড় $examAvgPct% — নিয়মিত সহায়তা প্রয়োজন।"
                else ->
                    "$name-এর বর্তমান সার্বিক গড় $examAvgPct%" + (if (hasAttendance) " ও স্কুলে উপস্থিতি $attendancePct%" else "") + "।"
            }
            val line2 = buildString {
                if (topSub != null) append("সে $topSub বিষয়ে বেশ ভালো করছে")
                if (focusSub != null) {
                    if (isNotEmpty()) append(", তবে ") else append("সে ")
                    append("$focusSub বিষয়ে আরেকটু বেশি অনুশীলন করলে ফলাফল আরও ভালো হবে")
                }
                if (talentLabel != null) {
                    if (isNotEmpty()) append(" এবং ")
                    append("$talentLabel-এ তার বিশেষ আগ্রহ ও দক্ষতা প্রশংসনীয়")
                }
                if (isEmpty()) append("ক্লাসের পড়াশোনায় মনোযোগ অব্যাহত রয়েছে")
                append("।")
            }
            val line3 = if (hasAttendance && attendancePct < 75) {
                "নিয়মিত স্কুলে উপস্থিতি নিশ্চিত করলে এবং বাসায় একটু বাড়তি যত্ন নিলে সে দ্রুত উন্নতি করবে।"
            } else {
                "বাসায় নিয়মিত রিভিশন ও অভিভাবকের উৎসাহ অব্যাহত থাকলে আগামী প্রান্তিকে আরও ভালো ফলাফল আশা করা যায়।"
            }
            "$line1 $line2 $line3"
        } else {
            val line1 = when {
                formTier == FormBadgeTier.TOP_FORM ->
                    "$name is performing strongly overall with $examAvgPct% average" + (if (hasAttendance) " and $attendancePct% attendance" else "") + "."
                formTier == FormBadgeTier.RISING_STAR ->
                    "$name improved by +${termDeltaPct ?: 0}% across terms and currently holds a $examAvgPct% average."
                totalFailures > 0 ->
                    "$name currently has $totalFailures subject issue(s) with $examAvgPct% average and needs guided support."
                else ->
                    "$name currently holds a $examAvgPct% overall score" + (if (hasAttendance) " with $attendancePct% attendance" else "") + "."
            }
            val line2 = buildString {
                if (topSub != null) append("Shows clear strength in $topSub")
                if (focusSub != null) {
                    if (isNotEmpty()) append(", while ") else append("Needs ")
                    append("$focusSub needs extra daily practice")
                }
                if (talentLabel != null) {
                    if (isNotEmpty()) append("; ")
                    append("great potential in $talentLabel")
                }
                if (isEmpty()) append("Classroom participation stays steady")
                append(".")
            }
            val line3 = if (hasAttendance && attendancePct < 75) {
                "Improving daily school attendance and home study habits will bring strong gains next term."
            } else {
                "Consistent home revision and parent encouragement will help sustain strong growth next term."
            }
            "$line1 $line2 $line3"
        }
    }

    private fun CoCurricularCatalog.isBridgeToVisual(tag: String): Boolean =
        tag == "drawing" || tag == "craft_tlm" || tag == "digital_content"

    private fun gradeLetterForPct(pct: Int): String = when {
        pct >= 80 -> "A+"
        pct >= 70 -> "A"
        pct >= 60 -> "A-"
        pct >= 50 -> "B"
        pct >= 40 -> "C"
        pct >= 33 -> "D"
        else -> "F"
    }
}
