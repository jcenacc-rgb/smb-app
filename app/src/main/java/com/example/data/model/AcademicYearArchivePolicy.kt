package com.example.data.model

import java.util.Calendar
import kotlin.math.roundToInt

enum class YearEditLockStatus {
    CURRENT_OR_FUTURE,
    GRACE_PERIOD_EDITABLE,
    ARCHIVED_LOCKED,
    ADMIN_EMERGENCY_UNLOCKED
}

data class YearArchiveEvaluation(
    val academicYear: Int,
    val status: YearEditLockStatus,
    val daysRemainingInGrace: Int,
    val graceEndDateLabel: String,
    val isMarksEditable: Boolean,
    val isEmergencyUnlocked: Boolean
) {
    val isGracePeriod: Boolean get() = status == YearEditLockStatus.GRACE_PERIOD_EDITABLE
    val isArchivedLocked: Boolean get() = status == YearEditLockStatus.ARCHIVED_LOCKED
}

/**
 * Enforces the 2-month post-calendar-year grace window:
 * - Current/future academic years: always editable.
 * - Immediately preceding year (currentCalendarYear - 1): editable from Jan 1 through Feb 28/29.
 *   From March 1 onward, marks automatically lock into ARCHIVED_LOCKED (read-only).
 * - Earlier years (< currentCalendarYear - 1): ARCHIVED_LOCKED.
 * - Admin may temporarily override a locked year via `unlockedArchiveYears`.
 */
object AcademicYearArchivePolicy {

    fun evaluate(
        academicYear: Int,
        unlockedArchiveYears: List<Long> = emptyList(),
        now: Calendar = Calendar.getInstance()
    ): YearArchiveEvaluation {
        val currentCalYear = now.get(Calendar.YEAR)
        val currentMonth = now.get(Calendar.MONTH) // 0 = Jan, 1 = Feb, 2 = Mar
        val isUnlockedByAdmin = unlockedArchiveYears.any { it.toInt() == academicYear }

        if (academicYear >= currentCalYear) {
            return YearArchiveEvaluation(
                academicYear = academicYear,
                status = YearEditLockStatus.CURRENT_OR_FUTURE,
                daysRemainingInGrace = 0,
                graceEndDateLabel = "",
                isMarksEditable = true,
                isEmergencyUnlocked = false
            )
        }

        val march1Next = Calendar.getInstance().apply {
            clear()
            set(academicYear + 1, Calendar.MARCH, 1, 0, 0, 0)
        }
        val febLastDay = Calendar.getInstance().apply {
            clear()
            set(academicYear + 1, Calendar.FEBRUARY, 1, 0, 0, 0)
        }.getActualMaximum(Calendar.DAY_OF_MONTH)
        val graceEndLabel = "$febLastDay Feb ${academicYear + 1}"

        // Check if we are in Jan or Feb of academicYear + 1
        if (academicYear == currentCalYear - 1 &&
            (currentMonth == Calendar.JANUARY || currentMonth == Calendar.FEBRUARY)
        ) {
            val todayMidnight = Calendar.getInstance().apply {
                clear()
                set(currentCalYear, currentMonth, now.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
            }
            val diffDays = ((march1Next.timeInMillis - todayMidnight.timeInMillis) / 86_400_000L)
                .toInt()
                .coerceAtLeast(1)
            return YearArchiveEvaluation(
                academicYear = academicYear,
                status = YearEditLockStatus.GRACE_PERIOD_EDITABLE,
                daysRemainingInGrace = diffDays,
                graceEndDateLabel = graceEndLabel,
                isMarksEditable = true,
                isEmergencyUnlocked = false
            )
        }

        return if (isUnlockedByAdmin) {
            YearArchiveEvaluation(
                academicYear = academicYear,
                status = YearEditLockStatus.ADMIN_EMERGENCY_UNLOCKED,
                daysRemainingInGrace = 0,
                graceEndDateLabel = graceEndLabel,
                isMarksEditable = true,
                isEmergencyUnlocked = true
            )
        } else {
            YearArchiveEvaluation(
                academicYear = academicYear,
                status = YearEditLockStatus.ARCHIVED_LOCKED,
                daysRemainingInGrace = 0,
                graceEndDateLabel = graceEndLabel,
                isMarksEditable = false,
                isEmergencyUnlocked = false
            )
        }
    }

    fun bannerText(eval: YearArchiveEvaluation, isBangla: Boolean): String = when (eval.status) {
        YearEditLockStatus.CURRENT_OR_FUTURE -> ""
        YearEditLockStatus.GRACE_PERIOD_EDITABLE -> if (isBangla) {
            "${eval.academicYear} সালের নম্বর সংশোধনের সুযোগ আর ${eval.daysRemainingInGrace} দিন (${eval.graceEndDateLabel} পর্যন্ত); ১ মার্চ অটো-আর্কাইভ হবে।"
        } else {
            "${eval.academicYear} marks remain editable for ${eval.daysRemainingInGrace} more day(s) (until ${eval.graceEndDateLabel}), then auto-archive."
        }
        YearEditLockStatus.ARCHIVED_LOCKED -> if (isBangla) {
            "${eval.academicYear} সালের নম্বর আর্কাইভ ও লক করা হয়েছে (শুধু পড়া যাবে)। অ্যাডমিন চাইলে জরুরি আনলক করতে পারবেন।"
        } else {
            "${eval.academicYear} marks are archived & read-only (2-month grace period ended). Admin can temporarily unlock if needed."
        }
        YearEditLockStatus.ADMIN_EMERGENCY_UNLOCKED -> if (isBangla) {
            "${eval.academicYear} সালের আর্কাইভ অ্যাডমিন ইমার্জেন্সি মোডে সাময়িকভাবে আনলক করা আছে। কাজ শেষে আবার লক করুন।"
        } else {
            "${eval.academicYear} archive is temporarily unlocked by Admin. Re-lock once corrections are complete."
        }
    }
}

// ─────────────────────────── LIFELONG UNIQUE ID CONTINUOUS PORTFOLIO ───────────────────────────

data class CarryForwardBaseline(
    val sourceYear: Int,
    val sourceClassLevel: String,
    val overallPct: Int,
    val examAvgPct: Int?,
    val attendancePct: Int,
    val strongSubjects: List<String>,
    val weakSubjects: List<String>,
    val skillHighlights: List<String>,
    val skillGaps: List<String>
) {
    fun encodeCompact(): String {
        val parts = mutableListOf(
            "\"y\":$sourceYear",
            "\"c\":${quoteJsonString(sourceClassLevel.take(18))}",
            "\"o\":${overallPct.coerceIn(0, 100)}"
        )
        if (examAvgPct != null) parts += "\"e\":${examAvgPct.coerceIn(0, 100)}"
        parts += "\"a\":${attendancePct.coerceIn(0, 100)}"
        if (strongSubjects.isNotEmpty()) {
            parts += "\"s\":[${strongSubjects.take(3).joinToString(",") { quoteJsonString(it.take(18)) }}]"
        }
        if (weakSubjects.isNotEmpty()) {
            parts += "\"w\":[${weakSubjects.take(3).joinToString(",") { quoteJsonString(it.take(18)) }}]"
        }
        if (skillHighlights.isNotEmpty()) {
            parts += "\"kh\":[${skillHighlights.take(2).joinToString(",") { quoteJsonString(it.take(22)) }}]"
        }
        if (skillGaps.isNotEmpty()) {
            parts += "\"kg\":[${skillGaps.take(2).joinToString(",") { quoteJsonString(it.take(22)) }}]"
        }
        val candidate = "{${parts.joinToString(",")}}"
        if (candidate.length <= 290) return candidate
        // Trim optional arrays safely so JSON remains valid and within 290 chars
        val minimal = parts.filter { it.startsWith("\"y\":") || it.startsWith("\"c\":") || it.startsWith("\"o\":") || it.startsWith("\"e\":") || it.startsWith("\"a\":") }
        return "{${minimal.joinToString(",")}}".take(290)
    }

    companion object {
        const val CUSTOM_VALUE_KEY = "__carry_baseline"

        private fun quoteJsonString(raw: String): String {
            val sb = StringBuilder(raw.length + 2)
            sb.append('"')
            for (ch in raw) {
                when (ch) {
                    '\\' -> sb.append("\\\\")
                    '"' -> sb.append("\\\"")
                    '\n' -> sb.append("\\n")
                    '\r' -> sb.append("\\r")
                    '\t' -> sb.append("\\t")
                    else -> sb.append(ch)
                }
            }
            sb.append('"')
            return sb.toString()
        }

        private fun unescapeJsonString(raw: String): String {
            val sb = StringBuilder(raw.length)
            var i = 0
            while (i < raw.length) {
                val ch = raw[i]
                if (ch == '\\' && i + 1 < raw.length) {
                    when (val nxt = raw[i + 1]) {
                        '\\' -> sb.append('\\')
                        '"' -> sb.append('"')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        else -> sb.append(nxt)
                    }
                    i += 2
                } else {
                    sb.append(ch)
                    i += 1
                }
            }
            return sb.toString()
        }

        fun decodeOrNull(raw: String?): CarryForwardBaseline? {
            val clean = raw?.trim().orEmpty()
            if (clean.isBlank() || !clean.startsWith("{")) return null
            return runCatching {
                val scalars = mutableMapOf<String, String>()
                val arrays = mutableMapOf<String, List<String>>()
                var i = 1 // skip '{'
                fun skipWs() {
                    while (i < clean.length && (clean[i].isWhitespace() || clean[i] == ',')) i++
                }
                fun readQuoted(): String? {
                    if (i >= clean.length || clean[i] != '"') return null
                    i++ // skip opening '"'
                    val start = i
                    while (i < clean.length) {
                        if (clean[i] == '\\') {
                            i += 2
                        } else if (clean[i] == '"') {
                            val token = clean.substring(start, i)
                            i++ // skip closing '"'
                            return unescapeJsonString(token)
                        } else {
                            i++
                        }
                    }
                    return null
                }
                while (i < clean.length) {
                    skipWs()
                    if (i >= clean.length || clean[i] == '}') break
                    val key = readQuoted() ?: break
                    while (i < clean.length && (clean[i].isWhitespace() || clean[i] == ':')) i++
                    if (i >= clean.length) break
                    when (clean[i]) {
                        '"' -> {
                            scalars[key] = readQuoted().orEmpty()
                        }
                        '[' -> {
                            i++ // skip '['
                            val items = mutableListOf<String>()
                            while (i < clean.length) {
                                skipWs()
                                if (i >= clean.length || clean[i] == ']') {
                                    if (i < clean.length) i++
                                    break
                                }
                                val elem = readQuoted()
                                if (elem != null) {
                                    if (elem.isNotBlank()) items += elem
                                } else {
                                    i++
                                }
                            }
                            arrays[key] = items
                        }
                        else -> {
                            val start = i
                            while (i < clean.length && clean[i] != ',' && clean[i] != '}') i++
                            scalars[key] = clean.substring(start, i).trim()
                        }
                    }
                }
                val sourceYear = scalars["y"]?.toIntOrNull() ?: 0
                if (sourceYear <= 0) return@runCatching null
                CarryForwardBaseline(
                    sourceYear = sourceYear,
                    sourceClassLevel = scalars["c"].orEmpty(),
                    overallPct = (scalars["o"]?.toIntOrNull() ?: 0).coerceIn(0, 100),
                    examAvgPct = scalars["e"]?.toIntOrNull()?.coerceIn(0, 100),
                    attendancePct = (scalars["a"]?.toIntOrNull() ?: 0).coerceIn(0, 100),
                    strongSubjects = arrays["s"].orEmpty(),
                    weakSubjects = arrays["w"].orEmpty(),
                    skillHighlights = arrays["kh"].orEmpty(),
                    skillGaps = arrays["kg"].orEmpty()
                )
            }.getOrNull()
        }
    }
}

data class StudentYearSnapshot(
    val academicYear: Int,
    val classLevel: String,
    val rollNumber: String,
    val attendancePct: Int,
    val overallPct: Int,
    val examAvgPct: Int?,
    val ovrScore: Int,
    val strongSubjects: List<String>,
    val weakSubjects: List<String>,
    val skillStrengths: List<String>,
    val skillGaps: List<String>,
    val talents: List<String>,
    val promotionStatus: String,
    val overviewComment: String,
    val observationNotes: List<String>
)

data class LifelongStudentPortfolio(
    val uniqueStudentId: String,
    val snapshotsAsc: List<StudentYearSnapshot>,
    val carriedBaseline: CarryForwardBaseline?,
    val recurringStrengths: List<String>,
    val persistentWeaknesses: List<String>,
    val resolvedWeaknesses: List<String>,
    val continuousTalents: List<String>,
    val continuousSkillHighlights: List<String>,
    val continuousSkillGaps: List<String>,
    val aggregatedObservations: List<Pair<Int, String>>,
    val yearOverYearDeltaPct: Int?
) {
    fun hasMultiYearOrBaseline(): Boolean = snapshotsAsc.size > 1 || carriedBaseline != null
}

object LifelongPortfolioEngine {

    /**
     * Builds a compact baseline snapshot from [student] right before rolling forward to next year.
     * Stored in customValues["__carry_baseline"] so even offline day-1 views retain last year's
     * academic strengths, weaknesses, and skill status until new year marks replace them.
     */
    fun buildCarryForwardBaseline(
        student: StudentRecord,
        subjects: List<SubjectDefinition>,
        examConfigs: List<ExamTermConfig>
    ): CarryForwardBaseline {
        val matchingSubjects = subjects.filter { it.appliesToClass(student.classLevel) }
        val profile = StudentCoachingAnalytics.buildStudentProfile(
            student = student,
            classPeers = listOf(student),
            subjects = matchingSubjects,
            examConfigs = examConfigs,
            isBangla = false
        )
        val strongSubs = profile.subjectMetrics
            .filter { it.avgPct >= 75 }
            .sortedByDescending { it.avgPct }
            .map { it.subjectName }
            .take(3)
        val weakSubs = profile.subjectMetrics
            .filter { it.avgPct < 55 || it.failCount > 0 || it.absCount > 0 }
            .sortedBy { it.avgPct }
            .map { it.subjectName }
            .take(3)

        val (skillHigh, skillLow) = extractSkillStrengthsAndGaps(student, matchingSubjects)

        return CarryForwardBaseline(
            sourceYear = student.academicYear.toInt(),
            sourceClassLevel = student.classLevel,
            overallPct = profile.overallPct,
            examAvgPct = profile.examAvgPct,
            attendancePct = profile.attendancePct,
            strongSubjects = strongSubs,
            weakSubjects = weakSubs,
            skillHighlights = skillHigh.take(2),
            skillGaps = skillLow.take(2)
        )
    }

    /**
     * Filters [subjectValues] during year promotion so qualitative competencies
     * ("can present = Yes", "writing = Needs Help", skill levels, text notes) carry forward automatically,
     * while numeric subject exam/test counters reset cleanly for the new class.
     */
    fun carryForwardSubjectValues(
        student: StudentRecord,
        subjects: List<SubjectDefinition>
    ): Map<String, String> {
        if (student.subjectValues.isEmpty()) return emptyMap()
        if (subjects.isEmpty()) {
            // Without subject schema, keep non-pure-integer competency values & preserve everything descriptive
            return student.subjectValues.filterValues { raw ->
                val v = raw.trim()
                v in setOf("Mastered", "Good", "Average", "Needs Help", "Yes", "No", "হ্যাঁ", "না") ||
                    v.toDoubleOrNull() == null
            }
        }
        val fieldTypeByKey = buildMap<String, String> {
            subjects.forEach { sub ->
                sub.fields.forEach { f ->
                    put(student.subjectKey(sub.id, f.fieldId), f.fieldType)
                }
            }
        }
        return student.subjectValues.filter { (key, value) ->
            val type = fieldTypeByKey[key]
            when (type) {
                CustomFieldTypes.NUMBER -> false
                CustomFieldTypes.LEVEL, CustomFieldTypes.YES_NO, CustomFieldTypes.TEXT -> value.isNotBlank()
                else -> value.trim().toDoubleOrNull() == null && value.isNotBlank()
            }
        }
    }

    fun extractSkillStrengthsAndGaps(
        student: StudentRecord,
        subjects: List<SubjectDefinition>
    ): Pair<List<String>, List<String>> {
        val strengths = mutableListOf<String>()
        val gaps = mutableListOf<String>()
        subjects.filter {
            it.appliesToClass(student.classLevel) ||
                it.fields.any { f -> student.subjectValue(it.id, f.fieldId).isNotBlank() }
        }.forEach { sub ->
            sub.fields.forEach { f ->
                val raw = student.subjectValue(sub.id, f.fieldId).trim()
                if (raw.isBlank()) return@forEach
                val tag = "${sub.name}: ${f.label}"
                when (f.fieldType) {
                    CustomFieldTypes.LEVEL -> when (raw) {
                        "Mastered", "Good" -> strengths += "$tag ($raw)"
                        "Needs Help" -> gaps += "$tag ($raw)"
                    }
                    CustomFieldTypes.YES_NO -> when {
                        raw.equals("Yes", ignoreCase = true) || raw == "হ্যাঁ" -> strengths += tag
                        raw.equals("No", ignoreCase = true) || raw == "না" -> gaps += tag
                    }
                }
            }
        }
        return strengths.distinct() to gaps.distinct()
    }

    fun buildPortfolio(
        currentStudent: StudentRecord,
        historyRecords: List<StudentRecord>,
        subjects: List<SubjectDefinition>,
        examConfigs: List<ExamTermConfig>,
        isBangla: Boolean = false,
        guardianMode: Boolean = false
    ): LifelongStudentPortfolio {
        val normalizedExams = ExamDefaults.ensureThreeExams(examConfigs)
        val combinedDocs = (historyRecords + currentStudent)
            .filter { !it.deleted }
            .groupBy { it.academicYear.toInt() }
            .values
            .map { sameYearDocs ->
                sameYearDocs.firstOrNull { it.id == currentStudent.id }
                    ?: sameYearDocs.maxByOrNull {
                        it.examResults.size + it.subjectValues.size + it.sectorNotes.size
                    }
                    ?: sameYearDocs.first()
            }
            .sortedBy { it.academicYear }

        val snapshots = combinedDocs.map { rawDoc ->
            val doc = if (guardianMode) {
                GuardianPrivacyFilter.filterStudentForGuardian(rawDoc, normalizedExams)
            } else {
                rawDoc
            }
            val matchingSubs = subjects.filter {
                it.appliesToClass(doc.classLevel) ||
                    it.fields.any { f -> doc.subjectValue(it.id, f.fieldId).isNotBlank() }
            }
            val prof = StudentCoachingAnalytics.buildStudentProfile(
                student = doc,
                classPeers = listOf(doc),
                subjects = matchingSubs,
                examConfigs = normalizedExams,
                isBangla = isBangla
            )
            val scout = FmScoutEngine.buildScoutMetrics(
                profile = prof,
                allExams = normalizedExams,
                benchmark = null,
                attendanceLogs = emptyList(),
                guardianMode = guardianMode
            )
            val strongSubs = prof.subjectMetrics
                .filter { it.avgPct >= 75 }
                .sortedByDescending { it.avgPct }
                .map { "${it.subjectName} (${it.avgPct}%)" }
            val weakSubs = prof.subjectMetrics
                .filter { it.avgPct < 55 || it.failCount > 0 || it.absCount > 0 }
                .sortedBy { it.avgPct }
                .map { "${it.subjectName} (${it.avgPct}%)" }
            val (skStrong, skGap) = extractSkillStrengthsAndGaps(doc, matchingSubs)
            val docTalents = (doc.skilledTalents() + doc.interestedTalents() + doc.customTalents()).distinct()
            val obsTexts = if (guardianMode) {
                emptyList()
            } else {
                VoiceObservationHelper.readObservations(doc).map { obs ->
                    if (obs.timestampLabel.isNotBlank()) "${obs.timestampLabel}: ${obs.text}" else obs.text
                }
            }

            StudentYearSnapshot(
                academicYear = doc.academicYear.toInt(),
                classLevel = doc.classLevel,
                rollNumber = doc.rollNumber,
                attendancePct = doc.attendancePercentage(),
                overallPct = prof.overallPct,
                examAvgPct = prof.examAvgPct,
                ovrScore = scout.ovr,
                strongSubjects = strongSubs,
                weakSubjects = weakSubs,
                skillStrengths = skStrong,
                skillGaps = skGap,
                talents = docTalents,
                promotionStatus = doc.promotionStatus,
                overviewComment = doc.overviewComment(),
                observationNotes = obsTexts
            )
        }

        val baseline = CarryForwardBaseline.decodeOrNull(
            currentStudent.customValues[CarryForwardBaseline.CUSTOM_VALUE_KEY]
        )

        // Derive longitudinal subject patterns across all snapshots
        val strongCounts = linkedMapOf<String, Int>()
        val weakCounts = linkedMapOf<String, Int>()
        snapshots.forEach { snap ->
            snap.strongSubjects.forEach { s ->
                val name = s.substringBefore(" (").trim()
                strongCounts[name] = (strongCounts[name] ?: 0) + 1
            }
            snap.weakSubjects.forEach { w ->
                val name = w.substringBefore(" (").trim()
                weakCounts[name] = (weakCounts[name] ?: 0) + 1
            }
        }
        val latest = snapshots.lastOrNull()
        val latestWeakNames = latest?.weakSubjects?.map { it.substringBefore(" (").trim() }?.toSet().orEmpty()
        val latestStrongNames = latest?.strongSubjects?.map { it.substringBefore(" (").trim() }?.toSet().orEmpty()

        val recurringStrengths = strongCounts.entries
            .sortedByDescending { it.value }
            .map { it.key }
            .ifEmpty { baseline?.strongSubjects.orEmpty() }
            .distinct()
            .take(4)

        val persistentWeaknesses = weakCounts.entries
            .filter { it.key in latestWeakNames || latest?.examAvgPct == null }
            .sortedByDescending { it.value }
            .map { it.key }
            .ifEmpty { if (latest?.examAvgPct == null) baseline?.weakSubjects.orEmpty() else emptyList() }
            .distinct()
            .take(4)

        val resolvedWeaknesses = weakCounts.keys
            .filter { it !in latestWeakNames && it in latestStrongNames }
            .distinct()
            .take(4)

        val currentSkillPair = extractSkillStrengthsAndGaps(
            currentStudent,
            subjects.filter { it.appliesToClass(currentStudent.classLevel) }
        )
        val continuousSkillsHigh = (currentSkillPair.first +
            snapshots.flatMap { it.skillStrengths } +
            baseline?.skillHighlights.orEmpty())
            .distinct()
            .take(6)
        val continuousSkillsGap = (currentSkillPair.second +
            if (currentSkillPair.second.isEmpty()) baseline?.skillGaps.orEmpty() else emptyList())
            .distinct()
            .take(6)

        val continuousTalents = (snapshots.flatMap { it.talents } +
            currentStudent.skilledTalents() +
            currentStudent.interestedTalents() +
            currentStudent.customTalents())
            .distinct()

        val aggregatedObservations = snapshots.flatMap { snap ->
            snap.observationNotes.map { snap.academicYear to it }
        }.take(10)

        val scoredYears = snapshots.mapNotNull { s ->
            val v = s.examAvgPct ?: s.overallPct.takeIf { it > 0 }
            if (v != null) s.academicYear to v else null
        }
        val deltaPct = when {
            scoredYears.size >= 2 -> scoredYears.last().second - scoredYears[scoredYears.size - 2].second
            latest?.examAvgPct != null && baseline?.examAvgPct != null -> latest.examAvgPct - baseline.examAvgPct
            else -> null
        }

        return LifelongStudentPortfolio(
            uniqueStudentId = currentStudent.uniqueStudentId,
            snapshotsAsc = snapshots,
            carriedBaseline = baseline,
            recurringStrengths = recurringStrengths,
            persistentWeaknesses = persistentWeaknesses,
            resolvedWeaknesses = resolvedWeaknesses,
            continuousTalents = continuousTalents,
            continuousSkillHighlights = continuousSkillsHigh,
            continuousSkillGaps = continuousSkillsGap,
            aggregatedObservations = aggregatedObservations,
            yearOverYearDeltaPct = deltaPct
        )
    }

    /**
     * Converts [StudentCoachingProfile] for a newly promoted student who has 0 current-year marks yet
     * into a carried-forward baseline view so Scout / Coaching / Strengths & Weaknesses never drop to 0/blank.
     */
    fun applyBaselineIfCurrentYearEmpty(
        profile: StudentCoachingProfile,
        baseline: CarryForwardBaseline?,
        isBangla: Boolean
    ): StudentCoachingProfile {
        if (baseline == null) return profile
        if (profile.examAvgPct != null) return profile

        val baseAvg = baseline.examAvgPct ?: baseline.overallPct
        val coreBaselineStrong = baseline.strongSubjects.filterNot { SubjectPriorityClassifier.isAuxiliary(it) }
        val coreBaselineWeak = baseline.weakSubjects.filterNot { SubjectPriorityClassifier.isAuxiliary(it) }

        val carryStrong = coreBaselineStrong.mapIndexed { idx, sub ->
            SubjectCoachMetric(
                subjectKey = "carry_strong_$idx",
                subjectName = "$sub (${baseline.sourceYear})",
                avgPct = baseAvg.coerceAtLeast(75),
                classAvgPct = baseAvg,
                continuousPct = null,
                summativePct = null,
                fullMarks = 100L,
                failCount = 0,
                absCount = 0,
                latestGrade = "A"
            )
        }
        val carryWeak = coreBaselineWeak.mapIndexed { idx, sub ->
            SubjectCoachMetric(
                subjectKey = "carry_weak_$idx",
                subjectName = "$sub (${baseline.sourceYear})",
                avgPct = baseAvg.coerceAtMost(50),
                classAvgPct = baseAvg,
                continuousPct = null,
                summativePct = null,
                fullMarks = 100L,
                failCount = 0,
                absCount = 0,
                latestGrade = "C"
            )
        }
        val carryFocusBn = (coreBaselineWeak + baseline.skillGaps).distinct().map { item ->
            "$item — ${baseline.sourceYear} (${baseline.sourceClassLevel}) থেকে সহায়তা প্রয়োজন"
        }
        val carryFocusEn = (coreBaselineWeak + baseline.skillGaps).distinct().map { item ->
            "$item — Needs support since ${baseline.sourceYear} (${baseline.sourceClassLevel})"
        }
        val carryNoteBn = "গত বছর (${baseline.sourceYear}, ${baseline.sourceClassLevel}) থেকে ধারাবাহিক প্রোফাইল বহাল আছে (${baseAvg}%)। এ বছরের নম্বর যোগ হলে স্বয়ংক্রিয়ভাবে আপডেট হবে।"
        val carryNoteEn = "Carried forward from ${baseline.sourceYear} (${baseline.sourceClassLevel}, $baseAvg%). Updates automatically once current-year marks are entered."

        val carryPlanItem = ActionPlanItem(
            audience = "GUARDIAN",
            titleBn = "পূর্ববর্তী বছরের ধারাবাহিক লক্ষ্য (${baseline.sourceYear})",
            titleEn = "Carried-Forward Focus (${baseline.sourceYear})",
            detailBn = carryNoteBn,
            detailEn = carryNoteEn
        )
        val mergedSummaryBn = buildString {
            append(carryNoteBn)
            if (coreBaselineStrong.isNotEmpty() || baseline.skillHighlights.isNotEmpty()) {
                append(" শক্তিশালী দিক: ${(coreBaselineStrong + baseline.skillHighlights).joinToString(", ")}।")
            }
            if (coreBaselineWeak.isNotEmpty() || baseline.skillGaps.isNotEmpty()) {
                append(" উন্নয়নের ক্ষেত্র: ${(coreBaselineWeak + baseline.skillGaps).joinToString(", ")}।")
            }
        }
        val mergedSummaryEn = buildString {
            append(carryNoteEn)
            if (coreBaselineStrong.isNotEmpty() || baseline.skillHighlights.isNotEmpty()) {
                append(" Strengths: ${(coreBaselineStrong + baseline.skillHighlights).joinToString(", ")}.")
            }
            if (coreBaselineWeak.isNotEmpty() || baseline.skillGaps.isNotEmpty()) {
                append(" Support focus: ${(coreBaselineWeak + baseline.skillGaps).joinToString(", ")}.")
            }
        }

        return profile.copy(
            overallPct = baseAvg,
            examAvgPct = baseline.examAvgPct,
            strongSubjects = SubjectPriorityClassifier.sortForTopStrengths(
                (carryStrong + profile.strongSubjects).distinctBy { it.subjectName }
            ),
            weakSubjects = SubjectPriorityClassifier.sortForFocusNeeded(
                (carryWeak + profile.weakSubjects).distinctBy { it.subjectName }
            ),
            riskReasonsBn = (profile.riskReasonsBn + carryFocusBn).distinct().take(5),
            riskReasonsEn = (profile.riskReasonsEn + carryFocusEn).distinct().take(5),
            actionPlan = (listOf(carryPlanItem) + profile.actionPlan).distinctBy { it.titleEn }.take(5),
            reportCardSummaryBn = mergedSummaryBn,
            reportCardSummaryEn = mergedSummaryEn
        )
    }
}
