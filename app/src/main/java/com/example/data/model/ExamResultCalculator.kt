package com.example.data.model

import kotlin.math.roundToInt

enum class ExamPassOutcome {
    PASS,
    FAIL,
    PENDING
}

data class SubjectEvaluation(
    val spec: MarksheetSubjectSpec,
    val continuous: Double? = null,
    val summative: Double? = null,
    val obtained: Double?,
    val highestInClass: Double,
    val effectivePassMarks: Long,
    val isPassed: Boolean,
    val letterGrade: String,
    val gpa: Double,
    val isAbsent: Boolean = false,
    val continuousAbsent: Boolean = false,
    val summativeAbsent: Boolean = false,
    val hasAbsentPart: Boolean = false,
    val isMissingInHeldExam: Boolean = false
) {
    val hasScore: Boolean get() = obtained != null
    val isAbsPlusFail: Boolean get() = !isPassed && (isAbsent || hasAbsentPart)
}

data class TermMarkBreakdown(
    val examId: String,
    val examTitle: String,
    val continuous: Double? = null,
    val summative: Double? = null,
    val total: Double? = null,
    val isAbsent: Boolean = false,
    val continuousAbsent: Boolean = false,
    val summativeAbsent: Boolean = false,
    val hasAbsentPart: Boolean = false,
    val isMissingInHeldExam: Boolean = false,
    val isFailed: Boolean = false,
    val isAbsPlusFail: Boolean = false
) {
    val hasAnyScore: Boolean get() = total != null || continuous != null || summative != null || isAbsent || hasAbsentPart
}

data class CombinedThreeTermSubjectRow(
    val subjectKey: String,
    val subjectName: String,
    val fullMarks: Long,
    val specByExamId: Map<String, MarksheetSubjectSpec>,
    val term1: TermMarkBreakdown,
    val term2: TermMarkBreakdown,
    val term3: TermMarkBreakdown,
    val threeTermAverage: Double?,
    val highestAcrossClass: Double = 0.0,
    val activeTermGrade: String = "—",
    val activeTermPassed: Boolean = false,
    val activeTermHasScore: Boolean = false,
    val activeTermAbsent: Boolean = false,
    val activeTermAbsPlusFail: Boolean = false
) {
    fun breakdownForExam(examId: String): TermMarkBreakdown = when (examId) {
        term1.examId -> term1
        term2.examId -> term2
        term3.examId -> term3
        else -> term1
    }
}

data class CombinedThreeTermTotals(
    val configuredFullMarks: Long,
    val t1ContTotal: Double,
    val t1SumTotal: Double,
    val t1Total: Double,
    val t1HasScore: Boolean,
    val t2ContTotal: Double,
    val t2SumTotal: Double,
    val t2Total: Double,
    val t2HasScore: Boolean,
    val t3ContTotal: Double,
    val t3SumTotal: Double,
    val t3Total: Double,
    val t3HasScore: Boolean,
    val threeTermAvgTotal: Double?,
    val subjectRows: List<CombinedThreeTermSubjectRow>,
    val t1AllAbsent: Boolean = false,
    val t2AllAbsent: Boolean = false,
    val t3AllAbsent: Boolean = false,
    val t1Held: Boolean = false,
    val t2Held: Boolean = false,
    val t3Held: Boolean = false
)

data class StudentExamResultSummary(
    val student: StudentRecord,
    val examId: String,
    val examTitle: String,
    val isFinalExam: Boolean,
    val subjectEvaluations: List<SubjectEvaluation>,
    val scoredCount: Int,
    val totalSubjectsCount: Int,
    val totalObtained: Double,
    val scoredFullMarks: Long,
    val configuredFullMarks: Long,
    val percentage: Int,
    val gpa: Double,
    val outcome: ExamPassOutcome,
    val meritPosition: Int? = null,
    val absentCount: Int = 0,
    val failedSubjectsCount: Int = 0,
    val totalFailedAllExamsCount: Int = 0,
    val combinedThreeTermAvgObtained: Double? = null
)

data class ClassExamResultSheet(
    val classLevel: String,
    val exam: ExamTermConfig,
    val isFinalExam: Boolean,
    val applicableSpecs: List<MarksheetSubjectSpec>,
    val highestBySubjectId: Map<String, Double>,
    val studentSummaries: List<StudentExamResultSummary>,
    val appearedCount: Int,
    val passedCount: Int,
    val failedCount: Int,
    val passPercentage: Int
)

object ExamResultCalculator {

    const val FINAL_EXAM_ID = "exam_3"

    fun isFinalExam(exam: ExamTermConfig): Boolean =
        exam.examId == FINAL_EXAM_ID ||
            exam.title.contains("final", ignoreCase = true) ||
            exam.title.contains("annual", ignoreCase = true) ||
            exam.title.contains("বার্ষিক", ignoreCase = true) ||
            exam.title.contains("তৃতীয় প্রান্তিক")

    /**
     * Bangladesh school pass rule (kept internal for GPA/Grade/Result & Final Merit):
     * - 100 marks -> 33 pass (below 33 is Fail)
     * - 50 marks  -> 17 pass (below 17 is Fail)
     * - General   -> ceil(fullMarks * 33%)
     */
    fun bangladeshPassMarks(fullMarks: Long): Long {
        val safeFull = fullMarks.coerceIn(1L, 1000L)
        return when (safeFull) {
            100L -> 33L
            50L -> 17L
            else -> ((safeFull * 33L) + 99L) / 100L
        }.coerceIn(1L, safeFull)
    }

    fun effectivePassMarks(spec: MarksheetSubjectSpec): Long {
        if (spec.fullMarks == 50L && (spec.passMarks <= 0L || spec.passMarks == 33L)) {
            return 17L
        }
        return if (spec.passMarks > 0L) spec.passMarks.coerceAtMost(spec.fullMarks)
        else bangladeshPassMarks(spec.fullMarks)
    }

    fun evaluateGrade(
        obtained: Double?,
        fullMarks: Long,
        passMarks: Long,
        isAbsent: Boolean = false,
        hasAbsentPart: Boolean = false,
        isMissingInHeldExam: Boolean = false
    ): Triple<Boolean, String, Double> {
        if (isAbsent) return Triple(false, "ABS+ F", 0.0)
        if (obtained == null) {
            return if (isMissingInHeldExam) {
                Triple(false, "F", 0.0)
            } else {
                Triple(false, "—", 0.0)
            }
        }
        if (obtained < passMarks.toDouble()) {
            val gradeLabel = if (hasAbsentPart) "ABS+ F" else "F"
            return Triple(false, gradeLabel, 0.0)
        }
        val safeFull = fullMarks.coerceAtLeast(1L).toDouble()
        val pct = (obtained / safeFull) * 100.0
        val (grade, gpa) = when {
            pct >= 80.0 -> "A+" to 5.0
            pct >= 70.0 -> "A" to 4.0
            pct >= 60.0 -> "A-" to 3.5
            pct >= 50.0 -> "B" to 3.0
            pct >= 40.0 -> "C" to 2.0
            else -> "D" to 1.0
        }
        return Triple(true, grade, gpa)
    }

    fun formatMark(value: Double): String {
        val rounded = value.roundToInt().toDouble()
        return if (kotlin.math.abs(value - rounded) < 0.01) {
            rounded.toInt().toString()
        } else {
            String.format(java.util.Locale.US, "%.1f", value)
        }
    }

    fun formatGpa(gpa: Double): String = String.format(java.util.Locale.US, "%.2f", gpa)

    private fun studentHasEntryForExam(student: StudentRecord, exam: ExamTermConfig): Boolean {
        val prefix = "${exam.examId}__"
        if (student.examResults.entries.any { (k, v) -> k.startsWith(prefix) && v.isNotBlank() }) {
            return true
        }
        return exam.subjects
            .filter { it.appliesToClass(student.classLevel) }
            .any { spec ->
                student.hasAnyMarkForSpec(exam.examId, spec) ||
                    student.hasAnyExamAbsentPart(exam.examId, spec)
            }
    }

    /**
     * Determines which exams have actually started / been held for a class so that
     * missing or absent marks in held exams count as Fail (never Pending), while
     * completely unheld future terms (0 entries across the entire class) stay "—".
     */
    fun computeHeldExamIds(
        classStudents: List<StudentRecord>,
        examConfigs: List<ExamTermConfig>
    ): Set<String> {
        val normalized = ExamDefaults.ensureThreeExams(examConfigs)
        val directHeld = normalized.mapNotNull { exam ->
            if (classStudents.any { stu -> studentHasEntryForExam(stu, exam) }) exam.examId else null
        }.toMutableSet()
        // If a later term is held, earlier terms are also considered held
        if (normalized.getOrNull(2)?.examId in directHeld) {
            normalized.getOrNull(0)?.examId?.let { directHeld += it }
            normalized.getOrNull(1)?.examId?.let { directHeld += it }
        } else if (normalized.getOrNull(1)?.examId in directHeld) {
            normalized.getOrNull(0)?.examId?.let { directHeld += it }
        }
        return directHeld
    }

    fun inferStudentHeldExamIds(
        student: StudentRecord,
        examConfigs: List<ExamTermConfig>
    ): Set<String> = computeHeldExamIds(listOf(student), examConfigs)

    fun countTotalFailuresAcrossAllExams(
        student: StudentRecord,
        examConfigs: List<ExamTermConfig>,
        heldExamIds: Set<String> = inferStudentHeldExamIds(student, examConfigs)
    ): Int {
        val normalized = ExamDefaults.ensureThreeExams(examConfigs)
        var fCount = 0
        normalized.forEach { exam ->
            val examHeld = exam.examId in heldExamIds || studentHasEntryForExam(student, exam)
            exam.subjects.filter { it.appliesToClass(student.classLevel) }.forEach { spec ->
                val fullyAbsent = student.isExamSubjectAbsent(exam.examId, spec)
                val obtained = student.examMarkDouble(exam.examId, spec)
                val passReq = effectivePassMarks(spec).toDouble()
                when {
                    fullyAbsent -> fCount++
                    obtained != null -> if (obtained < passReq) fCount++
                    examHeld -> fCount++
                }
            }
        }
        return fCount
    }

    fun computeCombinedThreeTermTotals(
        student: StudentRecord,
        examConfigs: List<ExamTermConfig>,
        activeExamId: String = FINAL_EXAM_ID,
        heldExamIds: Set<String> = inferStudentHeldExamIds(student, examConfigs)
    ): CombinedThreeTermTotals {
        val normalized = ExamDefaults.ensureThreeExams(examConfigs)
        val e1 = normalized[0]
        val e2 = normalized[1]
        val e3 = normalized[2]
        val e1Held = e1.examId in heldExamIds || studentHasEntryForExam(student, e1)
        val e2Held = e2.examId in heldExamIds || studentHasEntryForExam(student, e2)
        val e3Held = e3.examId in heldExamIds || studentHasEntryForExam(student, e3)

        // Preserve subject order of the active exam (then remaining exams) while aligning identical names
        val groupedSpecs = linkedMapOf<String, MutableMap<String, MarksheetSubjectSpec>>()
        val displayNames = linkedMapOf<String, String>()
        val fullMarksByKey = linkedMapOf<String, Long>()
        val orderedExamsForOrder = buildList {
            normalized.firstOrNull { it.examId == activeExamId }?.let { add(it) }
            normalized.forEach { if (it.examId != activeExamId) add(it) }
        }

        orderedExamsForOrder.forEach { exam ->
            exam.subjects.filter { it.appliesToClass(student.classLevel) }.forEach { spec ->
                val normKey = spec.subjectName.trim().lowercase().ifBlank { spec.subjectId }
                val mapForSub = groupedSpecs.getOrPut(normKey) { mutableMapOf() }
                mapForSub[exam.examId] = spec
                displayNames.putIfAbsent(normKey, spec.subjectName.ifBlank { spec.subjectId })
                fullMarksByKey.putIfAbsent(normKey, spec.fullMarks)
            }
        }

        fun extractTerm(
            exam: ExamTermConfig,
            spec: MarksheetSubjectSpec?,
            isExamHeld: Boolean
        ): TermMarkBreakdown {
            if (spec == null) {
                return TermMarkBreakdown(examId = exam.examId, examTitle = exam.title)
            }
            val contAbsent = student.isExamContinuousAbsent(exam.examId, spec)
            val sumAbsent = student.isExamSummativeAbsent(exam.examId, spec)
            val anyAbsent = student.hasAnyExamAbsentPart(exam.examId, spec)
            val fullyAbsent = student.isExamSubjectAbsent(exam.examId, spec)
            val cont = student.examContinuousDouble(exam.examId, spec)
            val sum = student.examSummativeDouble(exam.examId, spec)
            val total = student.examMarkDouble(exam.examId, spec)
            val missingInHeld = !fullyAbsent && total == null && isExamHeld
            val (passed, _, _) = evaluateGrade(
                obtained = total,
                fullMarks = spec.fullMarks,
                passMarks = effectivePassMarks(spec),
                isAbsent = fullyAbsent,
                hasAbsentPart = anyAbsent,
                isMissingInHeldExam = missingInHeld
            )
            val hasEntryOrHeldFail = fullyAbsent || total != null || missingInHeld
            val failed = hasEntryOrHeldFail && !passed
            val absPlusFail = failed && (fullyAbsent || anyAbsent)
            return TermMarkBreakdown(
                examId = exam.examId,
                examTitle = exam.title,
                continuous = cont,
                summative = sum,
                total = total,
                isAbsent = fullyAbsent,
                continuousAbsent = contAbsent,
                summativeAbsent = sumAbsent,
                hasAbsentPart = anyAbsent,
                isMissingInHeldExam = missingInHeld,
                isFailed = failed,
                isAbsPlusFail = absPlusFail
            )
        }

        fun effectiveTermScore(tb: TermMarkBreakdown, isExamHeld: Boolean): Double? = when {
            tb.total != null -> tb.total
            tb.isAbsent || isExamHeld -> 0.0
            else -> null
        }

        val rows = groupedSpecs.keys.map { key ->
            val specs = groupedSpecs[key].orEmpty()
            val t1 = extractTerm(e1, specs[e1.examId], e1Held)
            val t2 = extractTerm(e2, specs[e2.examId], e2Held)
            val t3 = extractTerm(e3, specs[e3.examId], e3Held)

            // Option ক: ABS and held missing terms count as 0.0 in the 3-term average
            val avgInputs = listOfNotNull(
                effectiveTermScore(t1, e1Held),
                effectiveTermScore(t2, e2Held),
                effectiveTermScore(t3, e3Held)
            )
            val avg = if (avgInputs.isNotEmpty()) {
                (avgInputs.average() * 10.0).roundToInt() / 10.0
            } else null

            val evalSpec = specs[activeExamId] ?: specs.values.first()
            val passReq = effectivePassMarks(evalSpec)

            val (activePassed, activeGrade, activeHasScore, activeAbsent, activeAbsPlusFail) =
                if (activeExamId == FINAL_EXAM_ID) {
                    val terms = listOf(t1, t2, t3)
                    val anyAbsPlusF = terms.any { it.isAbsPlusFail }
                    val anyPlainFail = terms.any { it.isFailed && !it.isAbsPlusFail }
                    when {
                        anyAbsPlusF -> {
                            GradeResolution(false, "ABS+ F", true, true, true)
                        }
                        anyPlainFail -> {
                            GradeResolution(false, "F", true, false, false)
                        }
                        else -> {
                            val (p, g, _) = evaluateGrade(
                                obtained = avg ?: t3.total,
                                fullMarks = evalSpec.fullMarks,
                                passMarks = passReq
                            )
                            GradeResolution(p, g, (avg ?: t3.total) != null, false, false)
                        }
                    }
                } else {
                    val activeTb = when (activeExamId) {
                        e1.examId -> t1
                        e2.examId -> t2
                        else -> t3
                    }
                    val (p, g, _) = evaluateGrade(
                        obtained = activeTb.total,
                        fullMarks = evalSpec.fullMarks,
                        passMarks = passReq,
                        isAbsent = activeTb.isAbsent,
                        hasAbsentPart = activeTb.hasAbsentPart,
                        isMissingInHeldExam = activeTb.isMissingInHeldExam
                    )
                    GradeResolution(
                        passed = p,
                        grade = g,
                        hasScore = activeTb.total != null || activeTb.isAbsent || activeTb.isMissingInHeldExam,
                        absent = activeTb.isAbsent,
                        absPlusFail = activeTb.isAbsPlusFail
                    )
                }

            CombinedThreeTermSubjectRow(
                subjectKey = key,
                subjectName = displayNames[key].orEmpty(),
                fullMarks = fullMarksByKey[key] ?: 100L,
                specByExamId = specs,
                term1 = t1,
                term2 = t2,
                term3 = t3,
                threeTermAverage = avg,
                activeTermGrade = activeGrade,
                activeTermPassed = activePassed,
                activeTermHasScore = activeHasScore,
                activeTermAbsent = activeAbsent,
                activeTermAbsPlusFail = activeAbsPlusFail
            )
        }

        val t1ContTotal = rows.sumOf { it.term1.continuous ?: 0.0 }
        val t1SumTotal = rows.sumOf { it.term1.summative ?: 0.0 }
        val t1Total = rows.sumOf { it.term1.total ?: 0.0 }
        val t1Has = rows.any { it.term1.total != null }
        val t1AllAbsent = rows.isNotEmpty() && !t1Has && rows.any { it.term1.isAbsent }

        val t2ContTotal = rows.sumOf { it.term2.continuous ?: 0.0 }
        val t2SumTotal = rows.sumOf { it.term2.summative ?: 0.0 }
        val t2Total = rows.sumOf { it.term2.total ?: 0.0 }
        val t2Has = rows.any { it.term2.total != null }
        val t2AllAbsent = rows.isNotEmpty() && !t2Has && rows.any { it.term2.isAbsent }

        val t3ContTotal = rows.sumOf { it.term3.continuous ?: 0.0 }
        val t3SumTotal = rows.sumOf { it.term3.summative ?: 0.0 }
        val t3Total = rows.sumOf { it.term3.total ?: 0.0 }
        val t3Has = rows.any { it.term3.total != null }
        val t3AllAbsent = rows.isNotEmpty() && !t3Has && rows.any { it.term3.isAbsent }

        val participatingTermTotals = buildList {
            if (t1Has || t1AllAbsent || e1Held) add(t1Total)
            if (t2Has || t2AllAbsent || e2Held) add(t2Total)
            if (t3Has || t3AllAbsent || e3Held) add(t3Total)
        }
        val avgOfTerms = if (participatingTermTotals.isNotEmpty()) {
            (participatingTermTotals.average() * 10.0).roundToInt() / 10.0
        } else null

        return CombinedThreeTermTotals(
            configuredFullMarks = rows.sumOf { it.fullMarks },
            t1ContTotal = t1ContTotal,
            t1SumTotal = t1SumTotal,
            t1Total = t1Total,
            t1HasScore = t1Has,
            t2ContTotal = t2ContTotal,
            t2SumTotal = t2SumTotal,
            t2Total = t2Total,
            t2HasScore = t2Has,
            t3ContTotal = t3ContTotal,
            t3SumTotal = t3SumTotal,
            t3Total = t3Total,
            t3HasScore = t3Has,
            threeTermAvgTotal = avgOfTerms,
            subjectRows = rows,
            t1AllAbsent = t1AllAbsent,
            t2AllAbsent = t2AllAbsent,
            t3AllAbsent = t3AllAbsent,
            t1Held = e1Held,
            t2Held = e2Held,
            t3Held = e3Held
        )
    }

    private data class GradeResolution(
        val passed: Boolean,
        val grade: String,
        val hasScore: Boolean,
        val absent: Boolean,
        val absPlusFail: Boolean
    )

    fun evaluateSingleStudentSummary(
        exam: ExamTermConfig,
        student: StudentRecord,
        highestBySubjectId: Map<String, Double>,
        allExamConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams(),
        applicableSpecs: List<MarksheetSubjectSpec> = exam.subjects.filter { it.appliesToClass(student.classLevel) },
        normalizedConfigs: List<ExamTermConfig> = ExamDefaults.ensureThreeExams(allExamConfigs),
        meritPosition: Int? = null,
        heldExamIds: Set<String> = inferStudentHeldExamIds(student, normalizedConfigs)
    ): StudentExamResultSummary {
        val finalExamFlag = isFinalExam(exam)
        val examHeld = exam.examId in heldExamIds || studentHasEntryForExam(student, exam)
        val combinedTotals = if (finalExamFlag) {
            computeCombinedThreeTermTotals(
                student = student,
                examConfigs = normalizedConfigs,
                activeExamId = exam.examId,
                heldExamIds = heldExamIds
            )
        } else null

        val evals = applicableSpecs.map { spec ->
            val contAbsent = student.isExamContinuousAbsent(exam.examId, spec)
            val sumAbsent = student.isExamSummativeAbsent(exam.examId, spec)
            val anyAbsent = student.hasAnyExamAbsentPart(exam.examId, spec)
            val isFullyAbsent = student.isExamSubjectAbsent(exam.examId, spec)
            val cont = student.examContinuousDouble(exam.examId, spec)
            val sum = student.examSummativeDouble(exam.examId, spec)
            val obtained = student.examMarkDouble(exam.examId, spec)
            val missingInHeld = !isFullyAbsent && obtained == null && examHeld
            val passReq = effectivePassMarks(spec)
            val highest = maxOf(highestBySubjectId[spec.subjectId] ?: 0.0, obtained ?: 0.0)
            val (passed, grade, gpa) = evaluateGrade(
                obtained = obtained,
                fullMarks = spec.fullMarks,
                passMarks = passReq,
                isAbsent = isFullyAbsent,
                hasAbsentPart = anyAbsent,
                isMissingInHeldExam = missingInHeld
            )
            SubjectEvaluation(
                spec = spec,
                continuous = cont,
                summative = sum,
                obtained = obtained,
                highestInClass = highest,
                effectivePassMarks = passReq,
                isPassed = passed,
                letterGrade = grade,
                gpa = gpa,
                isAbsent = isFullyAbsent,
                continuousAbsent = contAbsent,
                summativeAbsent = sumAbsent,
                hasAbsentPart = anyAbsent,
                isMissingInHeldExam = missingInHeld
            )
        }
        val scored = evals.filter { it.hasScore }
        val activeEvaluated = evals.filter { it.hasScore || it.isAbsent || it.isMissingInHeldExam }
        val absentCount = evals.count { it.isAbsent || it.hasAbsentPart }
        val totalObtained = scored.sumOf { it.obtained ?: 0.0 }
        val scoredFull = activeEvaluated.sumOf { it.spec.fullMarks }
        val configuredFull = applicableSpecs.sumOf { it.fullMarks }
        val pct = if (scoredFull > 0L && (scored.isNotEmpty() || examHeld)) {
            ((totalObtained * 100.0) / scoredFull.toDouble()).roundToInt().coerceIn(0, 100)
        } else if (finalExamFlag && combinedTotals?.threeTermAvgTotal != null && combinedTotals.configuredFullMarks > 0L) {
            ((combinedTotals.threeTermAvgTotal * 100.0) / combinedTotals.configuredFullMarks.toDouble()).roundToInt().coerceIn(0, 100)
        } else 0

        val failedInThisExam = activeEvaluated.count { !it.isPassed }
        val totalFailedAllExams = if (finalExamFlag) {
            countTotalFailuresAcrossAllExams(student, normalizedConfigs, heldExamIds)
        } else {
            failedInThisExam
        }

        val hasAnyActivity = activeEvaluated.isNotEmpty() || (finalExamFlag && heldExamIds.isNotEmpty())
        val effectiveFailedForOutcome = if (finalExamFlag) totalFailedAllExams else failedInThisExam

        val outcome = when {
            !hasAnyActivity -> ExamPassOutcome.PENDING
            effectiveFailedForOutcome > 0 -> ExamPassOutcome.FAIL
            else -> ExamPassOutcome.PASS
        }

        val overallGpa = when {
            !hasAnyActivity -> 0.0
            effectiveFailedForOutcome > 0 -> 0.0
            scored.isNotEmpty() -> ((scored.map { it.gpa }.average()) * 100.0).roundToInt() / 100.0
            else -> 0.0
        }

        return StudentExamResultSummary(
            student = student,
            examId = exam.examId,
            examTitle = exam.title,
            isFinalExam = finalExamFlag,
            subjectEvaluations = evals,
            scoredCount = scored.size,
            totalSubjectsCount = applicableSpecs.size,
            totalObtained = totalObtained,
            scoredFullMarks = scoredFull,
            configuredFullMarks = configuredFull,
            percentage = pct,
            gpa = overallGpa,
            outcome = outcome,
            meritPosition = meritPosition,
            absentCount = absentCount,
            failedSubjectsCount = failedInThisExam,
            totalFailedAllExamsCount = totalFailedAllExams,
            combinedThreeTermAvgObtained = combinedTotals?.threeTermAvgTotal
        )
    }

    fun computeClassResultSheet(
        exam: ExamTermConfig,
        classLevel: String,
        allStudentsInYear: List<StudentRecord>,
        draftOverridesByStudentId: Map<String, StudentRecord> = emptyMap(),
        allExamConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams()
    ): ClassExamResultSheet {
        val classStudents = allStudentsInYear
            .filter { it.classLevel == classLevel }
            .map { draftOverridesByStudentId[it.id] ?: it }
            .sortedWith(compareBy<StudentRecord> { it.rollSortKey() }.thenBy { it.rollNumber }.thenBy { it.primaryName().lowercase() })

        val applicableSpecs = exam.subjects.filter { it.appliesToClass(classLevel) }
        val finalExamFlag = isFinalExam(exam)
        val normalizedConfigs = ExamDefaults.ensureThreeExams(allExamConfigs)
        val heldExamIds = computeHeldExamIds(classStudents, normalizedConfigs)

        val highestBySubjectId = applicableSpecs.associate { spec ->
            val maxFromPeers = classStudents
                .mapNotNull { it.examMarkDouble(exam.examId, spec) }
                .maxOrNull() ?: 0.0
            val effectiveHighest = if (spec.highestMarkOverride > 0L) {
                spec.highestMarkOverride.toDouble()
            } else {
                maxFromPeers
            }
            spec.subjectId to effectiveHighest
        }

        val rawSummaries = classStudents.map { student ->
            evaluateSingleStudentSummary(
                exam = exam,
                student = student,
                highestBySubjectId = highestBySubjectId,
                allExamConfigs = normalizedConfigs,
                applicableSpecs = applicableSpecs,
                normalizedConfigs = normalizedConfigs,
                meritPosition = null,
                heldExamIds = heldExamIds
            )
        }

        // Merit ranking strictly ONLY for Final / Annual Exam using the 0-F priority method:
        // 1) Students with 0 F grades across ALL held exams first, then 1 F, then 2 F, etc.
        // 2) All-absent / missing students receive full F count & 0.0 avg, placing them at the end.
        // 3) Within the same F count, higher combined 3-term average ranks higher.
        val meritMap: Map<String, Int> = if (finalExamFlag) {
            val rankedAppeared = rawSummaries
                .filter { it.outcome != ExamPassOutcome.PENDING }
                .sortedWith(
                    compareBy<StudentExamResultSummary> { it.totalFailedAllExamsCount }
                        .thenByDescending { it.combinedThreeTermAvgObtained ?: it.totalObtained }
                        .thenByDescending { it.totalObtained }
                        .thenByDescending { it.percentage }
                        .thenByDescending { it.student.attendancePercentage() }
                        .thenBy { it.student.rollSortKey() }
                        .thenBy { it.student.primaryName().lowercase() }
                )
            rankedAppeared.mapIndexed { idx, s -> s.student.id to (idx + 1) }.toMap()
        } else {
            emptyMap()
        }

        val withMerit = rawSummaries.map { summary ->
            val rank = if (finalExamFlag) meritMap[summary.student.id] else null
            summary.copy(meritPosition = rank)
        }

        val appeared = withMerit.count { it.outcome != ExamPassOutcome.PENDING }
        val passed = withMerit.count { it.outcome == ExamPassOutcome.PASS }
        val failed = withMerit.count { it.outcome == ExamPassOutcome.FAIL }
        val passPct = if (appeared > 0) ((passed * 100.0) / appeared.toDouble()).roundToInt() else 0

        return ClassExamResultSheet(
            classLevel = classLevel,
            exam = exam,
            isFinalExam = finalExamFlag,
            applicableSpecs = applicableSpecs,
            highestBySubjectId = highestBySubjectId,
            studentSummaries = withMerit,
            appearedCount = appeared,
            passedCount = passed,
            failedCount = failed,
            passPercentage = passPct
        )
    }

    /**
     * Moves [movedId] to 1-based [targetPosition1Based] within [orderedIds] and automatically shifts
     * all other students in the same class so every student keeps a unique consecutive position.
     */
    fun repositionWithAutoShift(
        orderedIds: List<String>,
        movedId: String,
        targetPosition1Based: Int
    ): List<String> {
        if (orderedIds.isEmpty() || movedId !in orderedIds) return orderedIds
        val without = orderedIds.filterNot { it == movedId }.toMutableList()
        val targetIndex = (targetPosition1Based - 1).coerceIn(0, without.size)
        without.add(targetIndex, movedId)
        return without
    }

    fun ordinal(rank: Int): String {
        val mod100 = rank % 100
        val suffix = if (mod100 in 11..13) "th" else when (rank % 10) {
            1 -> "st"
            2 -> "nd"
            3 -> "rd"
            else -> "th"
        }
        return "$rank$suffix"
    }
}
