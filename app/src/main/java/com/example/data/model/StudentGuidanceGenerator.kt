package com.example.data.model

import kotlin.math.roundToInt

enum class GuidanceTier {
    EXCELLENT_OVER_80,     // > 80%
    GOOD_60_TO_80,         // 60% – 80% inclusive
    DEVELOPING_33_TO_59,   // 33% – 59% (33.0 <= pct < 60.0)
    URGENT_UNDER_33        // < 33%
}

data class NormalizedSubjectScore(
    val subjectId: String,
    val subjectName: String,
    val obtained: Double,
    val fullMarks: Long,
    val percentage: Double,
    val isAbsent: Boolean,
    val tier: GuidanceTier
) {
    val roundedPct: Int get() = percentage.roundToInt().coerceIn(0, 100)

    fun formatContext(): String {
        val markText = if (isAbsent) {
            "ABS"
        } else {
            "${ExamResultCalculator.formatMark(obtained)}/$fullMarks"
        }
        return "$subjectName ($markText • $roundedPct%)"
    }
}

data class GeneratedGuidanceDraft(
    val text: String,
    val source: String = GuidanceSources.AUTO,
    val subjectsAnalyzed: List<NormalizedSubjectScore> = emptyList(),
    val examTitleUsed: String = ""
)

/**
 * Pure-Kotlin rule-based Student Guidance generator that normalizes every subject
 * by `(obtained / fullMarks) * 100` so 50-mark subjects are evaluated fairly alongside
 * 100-mark subjects, while retaining raw marks context (e.g. `36/50 • 72%`).
 *
 * Guarantees non-overwrite protection for teacher `EDITED` or `CUSTOM` guidance.
 */
object StudentGuidanceGenerator {

    fun classifyPercentageTier(percentage: Double): GuidanceTier = when {
        percentage > 80.0 -> GuidanceTier.EXCELLENT_OVER_80
        percentage >= 60.0 -> GuidanceTier.GOOD_60_TO_80
        percentage >= 33.0 -> GuidanceTier.DEVELOPING_33_TO_59
        else -> GuidanceTier.URGENT_UNDER_33
    }

    fun collectNormalizedScores(
        student: StudentRecord,
        examConfigs: List<ExamTermConfig>,
        activeExamId: String? = null
    ): Pair<String, List<NormalizedSubjectScore>> {
        val normalized = ExamDefaults.ensureThreeExams(examConfigs)
        val preferredExam = activeExamId?.takeIf { it.isNotBlank() }?.let { id ->
            normalized.firstOrNull { it.examId == id }
        }

        fun extractForExam(exam: ExamTermConfig): List<NormalizedSubjectScore> {
            return exam.subjects
                .filter { it.appliesToClass(student.classLevel) }
                .mapNotNull { spec ->
                    val isAbs = student.isExamSubjectAbsent(exam.examId, spec)
                    val rawObtained = student.examMarkDouble(exam.examId, spec)
                    if (!isAbs && rawObtained == null) return@mapNotNull null
                    val safeFull = spec.fullMarks.coerceAtLeast(1L)
                    val obtained = if (isAbs) 0.0 else rawObtained!!.coerceIn(0.0, safeFull.toDouble())
                    val pct = ((obtained / safeFull.toDouble()) * 100.0).coerceIn(0.0, 100.0)
                    NormalizedSubjectScore(
                        subjectId = spec.subjectId,
                        subjectName = spec.subjectName.ifBlank { spec.subjectId },
                        obtained = obtained,
                        fullMarks = safeFull,
                        percentage = pct,
                        isAbsent = isAbs,
                        tier = classifyPercentageTier(pct)
                    )
                }
        }

        if (preferredExam != null) {
            val scores = extractForExam(preferredExam)
            if (scores.isNotEmpty()) {
                return preferredExam.title to scores
            }
        }

        // Fall back to latest exam that has actual entries for this student
        for (exam in normalized.asReversed()) {
            val scores = extractForExam(exam)
            if (scores.isNotEmpty()) {
                return exam.title to scores
            }
        }

        return "" to emptyList()
    }

    fun generate(
        student: StudentRecord,
        examConfigs: List<ExamTermConfig>,
        activeExamId: String? = null,
        isBangla: Boolean = true
    ): GeneratedGuidanceDraft {
        val (examTitle, scores) = collectNormalizedScores(student, examConfigs, activeExamId)
        val studentLabel = student.primaryName().ifBlank { if (isBangla) "শিক্ষার্থী" else "Student" }

        val over80 = scores.filter { it.tier == GuidanceTier.EXCELLENT_OVER_80 }
        val mid60To80 = scores.filter { it.tier == GuidanceTier.GOOD_60_TO_80 }
        val mid33To59 = scores.filter { it.tier == GuidanceTier.DEVELOPING_33_TO_59 }
        val under33 = scores.filter { it.tier == GuidanceTier.URGENT_UNDER_33 }

        val text = if (isBangla) {
            buildString {
                if (scores.isEmpty()) {
                    appendLine("$studentLabel-এর জন্য এখনো পরীক্ষার নম্বর এন্ট্রি করা হয়নি।")
                    appendLine("নিয়মিত পড়াশোনা, বাড়ির কাজ ও শ্রেণির উপস্থিতি বজায় রাখার পরামর্শ দেওয়া হচ্ছে।")
                } else {
                    appendLine("$studentLabel-এর ফলাফলভিত্তিক পরামর্শ${if (examTitle.isNotBlank()) " ($examTitle)" else ""}:")
                    if (over80.isNotEmpty()) {
                        appendLine("• ৮০%+: ${over80.joinToString(", ") { it.formatContext() }} — অতিরিক্ত চাপের প্রয়োজন নেই; যা জানা আছে তা স্বাভাবিকভাবে নিয়মিত রিভিশন করুন।")
                    }
                    if (mid60To80.isNotEmpty()) {
                        appendLine("• ৬০%–৮০%: ${mid60To80.joinToString(", ") { it.formatContext() }} — আরেকটু মনোযোগ দিন এবং প্রতিদিন নির্দিষ্ট সময়ে ৩০–৪০ মিনিট অনুশীলন করুন।")
                    }
                    if (mid33To59.isNotEmpty()) {
                        appendLine("• ৩৩%–৫৯%: ${mid33To59.joinToString(", ") { it.formatContext() }} — প্রতিদিন রুটিনমাফিক অনুশীলন, মূল ধারণা পুনরালোচনা ও শিক্ষক/অভিভাবকের নিয়মিত খোঁজখবর প্রয়োজন।")
                    }
                    if (under33.isNotEmpty()) {
                        appendLine("• ৩৩%-এর নিচে: ${under33.joinToString(", ") { it.formatContext() }} — উল্লেখযোগ্যভাবে বেশি সময় দিয়ে ধাপে ধাপে মূল ভিত্তি তৈরি করুন এবং অবিলম্বে অভিভাবক ও শিক্ষকের নিবিড় সহায়তা নিন।")
                    }
                }
                append("সার্বিক বিকাশ: প্রতিটি বিষয়ের দক্ষতার পাশাপাশি খেলাধুলা, আবৃত্তি, আঁকাআঁকি ও সাংস্কৃতিক/দলগত কাজে নিয়মিত অংশগ্রহণের জন্য উৎসাহিত করুন।")
            }.trim().take(2500)
        } else {
            buildString {
                if (scores.isEmpty()) {
                    appendLine("No exam marks recorded yet for $studentLabel.")
                    appendLine("Encourage regular study habits, homework completion, and consistent attendance.")
                } else {
                    appendLine("Personalized guidance for $studentLabel${if (examTitle.isNotBlank()) " ($examTitle)" else ""}:")
                    if (over80.isNotEmpty()) {
                        appendLine("• Above 80%: ${over80.joinToString(", ") { it.formatContext() }} — No heavy extra burden needed; maintain steady normal revision of what is already known.")
                    }
                    if (mid60To80.isNotEmpty()) {
                        appendLine("• 60%–80%: ${mid60To80.joinToString(", ") { it.formatContext() }} — Give focused extra attention with a daily 30–40 minute study slot.")
                    }
                    if (mid33To59.isNotEmpty()) {
                        appendLine("• 33%–59%: ${mid33To59.joinToString(", ") { it.formatContext() }} — Follow structured daily practice, concept review, and regular teacher/guardian follow-up.")
                    }
                    if (under33.isNotEmpty()) {
                        appendLine("• Below 33%: ${under33.joinToString(", ") { it.formatContext() }} — Dedicate significantly more study time with step-by-step foundational help and immediate guardian/teacher support.")
                    }
                }
                append("Holistic growth: Alongside every subject, encourage co-curricular activities such as sports (খেলাধুলা), recitation (আবৃত্তি), drawing (আঁকাআঁকি), and cultural/group work (সাংস্কৃতিক/দলগত কাজ) for all-round skill development.")
            }.trim().take(2500)
        }

        return GeneratedGuidanceDraft(
            text = text,
            source = GuidanceSources.AUTO,
            subjectsAnalyzed = scores,
            examTitleUsed = examTitle
        )
    }

    /**
     * Non-overwrite guard used on marks save / sync refresh:
     * - Returns null when saved guidance is `EDITED` or `CUSTOM` (unless teacher explicitly taps regenerate).
     * - Returns updated `(text, "AUTO")` when saved guidance is still `AUTO` (and non-blank).
     * - Returns null when teacher has not opted into guidance yet.
     */
    fun resolveRefreshCandidate(
        currentText: String,
        currentSource: String,
        student: StudentRecord,
        examConfigs: List<ExamTermConfig>,
        activeExamId: String? = null,
        isBangla: Boolean = true,
        explicitRegenerate: Boolean = false
    ): GeneratedGuidanceDraft? {
        if (explicitRegenerate) {
            return generate(student, examConfigs, activeExamId, isBangla)
        }
        val normSource = GuidanceSources.normalize(currentSource)
        if (GuidanceSources.isProtectedFromAutoRefresh(normSource)) {
            return null
        }
        if (normSource == GuidanceSources.AUTO && currentText.isNotBlank()) {
            return generate(student, examConfigs, activeExamId, isBangla)
        }
        return null
    }
}
