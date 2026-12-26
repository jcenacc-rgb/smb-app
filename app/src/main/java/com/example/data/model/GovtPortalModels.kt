package com.example.data.model

import androidx.compose.runtime.Immutable
import com.example.export.ExcelBackupManager
import kotlin.math.roundToInt
import org.json.JSONObject

enum class GovtPortalType(
    val key: String,
    val labelEn: String,
    val labelBn: String,
    val defaultUrl: String
) {
    STIPEND(
        key = "stipend",
        labelEn = "Primary Stipend",
        labelBn = "প্রাথমিক উপবৃত্তি",
        defaultUrl = "https://pesp.finance.gov.bd/"
    ),
    CUB_SCOUT(
        key = "cub",
        labelEn = "Cub Scout",
        labelBn = "কাব স্কাউট",
        defaultUrl = "https://service.scouts.gov.bd/"
    ),
    PRIMARY_SCHOLARSHIP(
        key = "scholarship",
        labelEn = "Primary Scholarship",
        labelBn = "প্রাথমিক বৃত্তি",
        defaultUrl = "https://dpe.gov.bd/"
    );

    fun label(isBangla: Boolean): String = if (isBangla) labelBn else labelEn
}

data class GovtPortalFieldSpec(
    val id: String,
    val category: String,
    val labelEn: String,
    val labelBn: String,
    val fieldType: String = CustomFieldTypes.TEXT,
    val aliases: List<String>,
    val requiredForStipend: Boolean = false,
    val requiredForCub: Boolean = false
) {
    fun label(isBangla: Boolean): String = if (isBangla) labelBn else labelEn

    fun toCustomFieldDef(): CustomFieldDef = CustomFieldDef(
        id = id,
        category = category,
        label = labelEn,
        fieldType = fieldType,
        resetsYearly = false
    )
}

data class GovtStudentReadiness(
    val student: StudentRecord,
    val resolvedValues: Map<String, String>,
    val missingItems: List<String>,
    val warnings: List<String>,
    val isReady: Boolean,
    val isSubmitted: Boolean
)

@Immutable
data class StipendAttendanceEligibility(
    val percentage: Int,
    val presentDays: Int,
    val totalDays: Int,
    val usedMonthlyLogs: Boolean,
    val isEligible: Boolean
)

@Immutable
data class ScholarshipCandidateEvaluation(
    val student: StudentRecord,
    val sourceExamTitle: String,
    val examPct: Int,
    val totalObtained: Double,
    val configuredFullMarks: Long,
    val attendancePct: Int,
    val subjectMarksOrdered: List<Pair<String, String>>,
    val subjectMarksByName: Map<String, String>,
    val subjectScoresSummary: String,
    val hasExamData: Boolean,
    val autoEligible: Boolean,
    val manualOverride: Boolean?,
    val isSelectedCandidate: Boolean,
    val awardStatus: String,
    val meritNote: String
)

@Immutable
data class ScholarshipResultImportMatch(
    val rowNumber: Int,
    val student: StudentRecord,
    val matchedBy: String,
    val awardStatus: String,
    val meritNote: String,
    val rawStatusText: String
)

@Immutable
data class ScholarshipResultImportPreview(
    val sheetName: String,
    val totalDataRows: Int,
    val matchedSelections: List<ScholarshipResultImportMatch>,
    val rejectedOrNegativeRows: Int,
    val unmatchedLabels: List<String>
)

@Immutable
data class PortalDobFormats(
    val ddMmYyyy: String,
    val yyyyMmDd: String,
    val ddMmYyyySlash: String
)

object GovtPortalHelper {

    const val BIRTH_VERIFY_URL = "https://everify.bdris.gov.bd/"
    const val IPEMIS_URL = "https://ipemis.dpe.gov.bd/"

    val SHIFT_OPTIONS = listOf("1st Shift (১ম শিফট)", "2nd Shift (২য় শিফট)")
    val GENDER_OPTIONS = listOf("Boy (ছেলে)", "Girl (মেয়ে)", "Other (অন্যান্য)")
    val RELIGION_OPTIONS = listOf("Islam (ইসলাম)", "Hinduism (হিন্দু)", "Buddhism (বৌদ্ধ)", "Christianity (খ্রিস্টান)", "Other (অন্যান্য)")
    val BLOOD_GROUP_OPTIONS = listOf("A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-", "Unknown (অজানা)")
    val MFS_PROVIDER_OPTIONS = listOf(
        "bKash (বিকাশ)",
        "Nagad (নগদ)",
        "Rocket (রকেট)",
        "Upay (উপায়)",
        "SureCash (শিওরক্যাশ)",
        "Tap (ট্যাপ)",
        "MyCash (মাইক্যাশ)",
        "OK Wallet (ওকে ওয়ালেট)",
        "mCash (এমক্যাশ)"
    )
    val MFS_NID_OWNER_OPTIONS = listOf(
        "Father's NID (পিতার এনআইডি)",
        "Mother's NID (মাতার এনআইডি)",
        "Guardian's NID (অভিভাবকের এনআইডি)"
    )
    val DISABILITY_OPTIONS = listOf(
        "None (নেই)",
        "Physical (শারীরিক)",
        "Visual (দৃষ্টি)",
        "Hearing (শ্রবণ)",
        "Speech (বাক)",
        "Intellectual (বুদ্ধি)",
        "Autism (অটিজম)",
        "Multiple (বহুমাত্রিক)",
        "Other (অন্যান্য)"
    )
    val ETHNIC_OPTIONS = listOf(
        "No / Bengali (বাঙালি)",
        "Chakma (চাকমা)",
        "Marma (মারমা)",
        "Tripura (ত্রিপুরা)",
        "Santal (সাঁওতাল)",
        "Garo (গারো)",
        "Manipuri (মণিপুরি)",
        "Other (অন্যান্য)"
    )

    fun canonicalDropdownBucketKey(fieldId: String, label: String): String {
        val idLow = fieldId.trim().lowercase().removePrefix("cf_")
        val lblLow = label.trim().lowercase()
        return when {
            idLow == "cf_govt_shift" || lblLow.contains("shift") || lblLow.contains("শিফট") -> "cf_govt_shift"
            idLow == "cf_govt_blood_group" || lblLow.contains("blood") || lblLow.contains("রক্ত") -> "cf_govt_blood_group"
            idLow == "cf_govt_gender" || lblLow.contains("gender") || lblLow.contains("sex") || lblLow.contains("লিঙ্গ") -> "cf_govt_gender"
            idLow == "cf_govt_religion" || lblLow.contains("religion") || lblLow.contains("ধর্ম") -> "cf_govt_religion"
            idLow == "cf_govt_mfs_nid_owner" || lblLow.contains("nid owner") || lblLow.contains("অ্যাকাউন্টধারী") -> "cf_govt_mfs_nid_owner"
            idLow == "cf_govt_mfs_provider" || lblLow.contains("mfs provider") || lblLow.contains("wallet") || lblLow.contains("মোবাইল ব্যাংকিং") -> "cf_govt_mfs_provider"
            idLow == "cf_govt_disability" || lblLow.contains("disability") || lblLow.contains("প্রতিবন্ধ") -> "cf_govt_disability"
            idLow == "cf_govt_ethnic" || lblLow.contains("ethnic") || lblLow.contains("নৃ-গোষ্ঠী") -> "cf_govt_ethnic"
            else -> fieldId.trim().removePrefix("cf_")
        }
    }

    fun isExtensibleDropdownField(fieldId: String, label: String): Boolean {
        val bucket = canonicalDropdownBucketKey(fieldId, label)
        return bucket in setOf(
            "cf_govt_religion",
            "cf_govt_mfs_provider",
            "cf_govt_disability",
            "cf_govt_ethnic",
            "cf_govt_blood_group",
            "cf_govt_mfs_nid_owner"
        )
    }

    fun dropdownOptionsForField(fieldId: String, label: String): List<String>? =
        mergedDropdownOptions(fieldId, label, emptyMap())

    fun mergedDropdownOptions(
        fieldId: String,
        label: String,
        customOptionsByField: Map<String, List<String>>
    ): List<String>? {
        val bucket = canonicalDropdownBucketKey(fieldId, label)
        val base = when (bucket) {
            "cf_govt_shift" -> SHIFT_OPTIONS
            "cf_govt_blood_group" -> BLOOD_GROUP_OPTIONS
            "cf_govt_gender" -> GENDER_OPTIONS
            "cf_govt_religion" -> RELIGION_OPTIONS
            "cf_govt_mfs_provider" -> MFS_PROVIDER_OPTIONS
            "cf_govt_mfs_nid_owner" -> MFS_NID_OWNER_OPTIONS
            "cf_govt_disability" -> DISABILITY_OPTIONS
            "cf_govt_ethnic" -> ETHNIC_OPTIONS
            else -> return null
        }
        val extra = customOptionsByField[bucket].orEmpty()
            .plus(customOptionsByField[fieldId].orEmpty())
            .map { it.trim() }
            .filter { it.isNotBlank() }
        return (base + extra).distinctBy { it.lowercase() }
    }

    fun computeStipendAttendanceEligibility(
        student: StudentRecord,
        attendanceLogs: List<AttendanceLog>,
        thresholdPct: Int = 80,
        activeMonthKey: String? = null
    ): StipendAttendanceEligibility {
        val safeThreshold = thresholdPct.coerceIn(50, 100)
        val classLogs = attendanceLogs.filter { log ->
            log.classLevel.equals(student.classLevel, ignoreCase = true) &&
                log.academicYear == student.academicYear
        }
        val targetMonth = activeMonthKey?.takeIf { key ->
            key.isNotBlank() && classLogs.any { it.monthKey == key && it.statuses.containsKey(student.id) }
        } ?: classLogs
            .filter { it.statuses.containsKey(student.id) && it.monthKey.isNotBlank() }
            .maxByOrNull { it.monthKey }
            ?.monthKey

        val monthlyLogs = if (!targetMonth.isNullOrBlank()) {
            classLogs.filter { it.monthKey == targetMonth && it.statuses.containsKey(student.id) }
        } else {
            classLogs.filter { it.statuses.containsKey(student.id) }
        }

        if (monthlyLogs.isNotEmpty()) {
            var present = 0
            var total = 0
            monthlyLogs.forEach { log ->
                val code = log.statuses[student.id].orEmpty().trim()
                if (code.isNotEmpty()) {
                    total++
                    if (code.equals(AttendanceCodes.PRESENT, ignoreCase = true) ||
                        code.equals(AttendanceCodes.LEAVE, ignoreCase = true)
                    ) {
                        present++
                    }
                }
            }
            if (total > 0) {
                val pct = ((present * 100.0) / total).toInt().coerceIn(0, 100)
                return StipendAttendanceEligibility(
                    percentage = pct,
                    presentDays = present,
                    totalDays = total,
                    usedMonthlyLogs = true,
                    isEligible = pct >= safeThreshold
                )
            }
        }

        val fallbackPct = student.attendancePercentage().coerceIn(0, 100)
        val fallbackTotal = student.totalSchoolDays.toInt().coerceAtLeast(0)
        val fallbackPresent = student.daysPresent.toInt().coerceAtLeast(0)
        return StipendAttendanceEligibility(
            percentage = fallbackPct,
            presentDays = fallbackPresent,
            totalDays = fallbackTotal,
            usedMonthlyLogs = false,
            isEligible = fallbackTotal > 0 && fallbackPct >= safeThreshold
        )
    }

    fun evaluateScholarshipCandidate(
        student: StudentRecord,
        attendanceLogs: List<AttendanceLog>,
        examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams(),
        minExamPct: Int = 70,
        minAttendancePct: Int = 75,
        year: Int = student.academicYear.toInt()
    ): ScholarshipCandidateEvaluation {
        val safeMinExam = minExamPct.coerceIn(0, 100)
        val safeMinAttend = minAttendancePct.coerceIn(0, 100)
        val normalizedExams = ExamDefaults.ensureThreeExams(examConfigs)
        val attendInfo = computeStipendAttendanceEligibility(
            student = student,
            attendanceLogs = attendanceLogs,
            thresholdPct = safeMinAttend.coerceAtLeast(50)
        )
        val attendancePct = attendInfo.percentage.coerceIn(0, 100)

        // Pick the latest exam that has entries for this student (preferring Final / exam_3 -> exam_2 -> exam_1)
        val examSummariesWithScores = normalizedExams.map { exam ->
            ExamResultCalculator.evaluateSingleStudentSummary(
                exam = exam,
                student = student,
                highestBySubjectId = emptyMap(),
                allExamConfigs = normalizedExams,
                normalizedConfigs = normalizedExams
            )
        }
        val activeSummary = examSummariesWithScores
            .lastOrNull { it.scoredCount > 0 || it.totalObtained > 0.0 }
            ?: examSummariesWithScores.lastOrNull()

        val sortedSubjectEvals = activeSummary?.subjectEvaluations.orEmpty()
            .sortedWith(
                compareBy<SubjectEvaluation> { SubjectPriorityClassifier.classify(it.spec.subjectName).tier.rank }
                    .thenBy { SubjectPriorityClassifier.classify(it.spec.subjectName).canonicalOrder }
                    .thenBy { it.spec.subjectName.lowercase() }
            )

        val subjectPairs = mutableListOf<Pair<String, String>>()
        val subjectMap = linkedMapOf<String, String>()
        sortedSubjectEvals.forEach { ev ->
            val subName = ev.spec.subjectName.trim().ifBlank { ev.spec.subjectId }
            val scoreText = when {
                ev.isAbsent -> "ABS"
                ev.obtained != null -> ExamResultCalculator.formatMark(ev.obtained)
                else -> ""
            }
            if (subName.isNotBlank()) {
                subjectPairs += subName to scoreText
                subjectMap[subName] = scoreText
            }
        }

        val hasExamData = activeSummary != null && (activeSummary.scoredCount > 0 || activeSummary.totalObtained > 0.0)
        val totalObtained = activeSummary?.totalObtained ?: 0.0
        val fullMarks = activeSummary?.let {
            if (it.scoredFullMarks > 0L) it.scoredFullMarks else it.configuredFullMarks
        } ?: 0L
        val computedPct = when {
            activeSummary != null && activeSummary.percentage > 0 -> activeSummary.percentage.coerceIn(0, 100)
            hasExamData && fullMarks > 0L -> ((totalObtained * 100.0) / fullMarks.toDouble()).roundToInt().coerceIn(0, 100)
            else -> student.examPerformancePercentage(normalizedExams)?.coerceIn(0, 100) ?: 0
        }

        val examOk = if (safeMinExam <= 0) true else (hasExamData && computedPct >= safeMinExam)
        val attendOk = if (safeMinAttend <= 0) true else (attendancePct >= safeMinAttend)
        val autoEligible = examOk && attendOk
        val manualOverride = student.scholarshipCandidateOverride(year)
        val isSelectedCandidate = manualOverride ?: autoEligible

        val summaryLine = subjectPairs
            .filter { it.second.isNotBlank() }
            .joinToString(" • ") { "${it.first}: ${it.second}" }

        return ScholarshipCandidateEvaluation(
            student = student,
            sourceExamTitle = activeSummary?.examTitle ?: normalizedExams.lastOrNull()?.title.orEmpty(),
            examPct = computedPct,
            totalObtained = totalObtained,
            configuredFullMarks = fullMarks,
            attendancePct = attendancePct,
            subjectMarksOrdered = subjectPairs,
            subjectMarksByName = subjectMap,
            subjectScoresSummary = summaryLine,
            hasExamData = hasExamData,
            autoEligible = autoEligible,
            manualOverride = manualOverride,
            isSelectedCandidate = isSelectedCandidate,
            awardStatus = student.scholarshipAwardStatus(year),
            meritNote = student.scholarshipMeritNote(year)
        )
    }

    val PRESET_FIELDS: List<GovtPortalFieldSpec> = listOf(
        GovtPortalFieldSpec(
            id = "cf_govt_brn",
            category = "Birth & Health",
            labelEn = "Birth Reg No (17-digit BRN)",
            labelBn = "জন্ম নিবন্ধন নম্বর (১৭ ডিজিট)",
            aliases = listOf("brn", "birth reg", "birth registration", "bdris", "জন্ম নিবন্ধন"),
            requiredForStipend = true,
            requiredForCub = true
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_uid",
            category = "Birth & Health",
            labelEn = "CRVS / IPEMIS Student UID (Optional)",
            labelBn = "CRVS / IPEMIS ইউনিক আইডি (ঐচ্ছিক)",
            aliases = listOf("crvs", "ipemis uid", "student uid", "ইউনিক আইডি")
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_shift",
            category = "Academic & Admission",
            labelEn = "School Shift (1st / 2nd)",
            labelBn = "শিফট (১ম / ২য় শিফট)",
            aliases = listOf("shift", "শিফট")
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_adm_reg",
            category = "Academic & Admission",
            labelEn = "Admission Register No.",
            labelBn = "ভর্তি রেজিস্টার নং",
            aliases = listOf("admission reg", "admission no", "ভর্তি রেজিস্টার")
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_adm_year",
            category = "Academic & Admission",
            labelEn = "Admission Year",
            labelBn = "ভর্তির বছর",
            aliases = listOf("admission year", "ভর্তির বছর"),
            fieldType = CustomFieldTypes.NUMBER
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_gender",
            category = "Birth & Health",
            labelEn = "Gender (Boy/Girl)",
            labelBn = "লিঙ্গ (ছেলে/মেয়ে)",
            aliases = listOf("gender", "sex", "লিঙ্গ"),
            requiredForStipend = true,
            requiredForCub = true
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_religion",
            category = "Birth & Health",
            labelEn = "Religion",
            labelBn = "ধর্ম",
            aliases = listOf("religion", "ধর্ম"),
            requiredForStipend = true,
            requiredForCub = true
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_blood_group",
            category = "Birth & Health",
            labelEn = "Blood Group",
            labelBn = "রক্তের গ্রুপ",
            aliases = listOf("blood", "রক্ত"),
            requiredForStipend = false,
            requiredForCub = true
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_disability",
            category = "Birth & Health",
            labelEn = "Disability / Special Needs",
            labelBn = "প্রতিবন্ধকতা / বিশেষ চাহিদা",
            aliases = listOf("disability", "special need", "প্রতিবন্ধ")
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_ethnic",
            category = "Birth & Health",
            labelEn = "Ethnic Minority",
            labelBn = "ক্ষুদ্র নৃ-গোষ্ঠী",
            aliases = listOf("ethnic", "minority", "নৃ-গোষ্ঠী")
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_father_name_bn",
            category = "Family & Guardian",
            labelEn = "Father's Name (Bangla)",
            labelBn = "পিতার নাম (বাংলা)",
            aliases = listOf("father name bn", "পিতার নাম বাংলা")
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_father_nid",
            category = "Family & Guardian",
            labelEn = "Father NID (10/13/17-digit)",
            labelBn = "পিতার এনআইডি (NID)",
            aliases = listOf("father nid", "father's nid", "পিতার nid", "পিতার এনআইডি", "বাবার এনআইডি"),
            requiredForStipend = true,
            requiredForCub = false
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_father_dob",
            category = "Family & Guardian",
            labelEn = "Father's DOB (DD-MM-YYYY)",
            labelBn = "পিতার জন্ম তারিখ",
            aliases = listOf("father dob", "পিতার জন্ম তারিখ")
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_mother_name_bn",
            category = "Family & Guardian",
            labelEn = "Mother's Name (Bangla)",
            labelBn = "মাতার নাম (বাংলা)",
            aliases = listOf("mother name bn", "মাতার নাম বাংলা")
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_mother_nid",
            category = "Family & Guardian",
            labelEn = "Mother NID (10/13/17-digit)",
            labelBn = "মাতার এনআইডি (NID)",
            aliases = listOf("mother nid", "mother's nid", "মাতার nid", "মাতার এনআইডি", "মায়ের এনআইডি", "মায়ের এনআইডি"),
            requiredForStipend = true,
            requiredForCub = false
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_mother_dob",
            category = "Family & Guardian",
            labelEn = "Mother's DOB (DD-MM-YYYY)",
            labelBn = "মাতার জন্ম তারিখ",
            aliases = listOf("mother dob", "মাতার জন্ম তারিখ")
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_guardian_name",
            category = "Family & Guardian",
            labelEn = "Guardian Name (If Other)",
            labelBn = "অভিভাবকের নাম (প্রযোজ্য ক্ষেত্রে)",
            aliases = listOf("guardian name", "অভিভাবকের নাম")
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_guardian_relation",
            category = "Family & Guardian",
            labelEn = "Relation with Student",
            labelBn = "শিক্ষার্থীর সাথে সম্পর্ক",
            aliases = listOf("relation", "সম্পর্ক")
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_mfs_number",
            category = "Stipend & Books",
            labelEn = "MFS / Payment Mobile (01...)",
            labelBn = "উপবৃত্তির মোবাইল / MFS (01...)",
            aliases = listOf("mfs", "bkash", "nagad", "rocket", "upay", "stipend mobile", "payment mobile", "উপবৃত্তি মোবাইল"),
            requiredForStipend = true,
            requiredForCub = false
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_mfs_provider",
            category = "Stipend & Books",
            labelEn = "MFS Provider (bKash/Nagad/Rocket)",
            labelBn = "মোবাইল ব্যাংকিং (বিকাশ/নগদ/রকেট)",
            aliases = listOf("mfs provider", "provider", "wallet", "মোবাইল ব্যাংকিং", "অপারেটর"),
            requiredForStipend = true,
            requiredForCub = false
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_mfs_nid_owner",
            category = "Stipend & Books",
            labelEn = "MFS Account Holder NID",
            labelBn = "MFS অ্যাকাউন্টধারীর এনআইডি",
            aliases = listOf("nid owner", "account holder", "অ্যাকাউন্টধারী")
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_village",
            category = "Address Breakdown",
            labelEn = "Village / Para",
            labelBn = "গ্রাম / পাড়া",
            aliases = listOf("village", "para", "গ্রাম")
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_ward",
            category = "Address Breakdown",
            labelEn = "Ward No.",
            labelBn = "ওয়ার্ড নং",
            aliases = listOf("ward", "ওয়ার্ড")
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_union",
            category = "Address Breakdown",
            labelEn = "Union / Pourashava",
            labelBn = "ইউনিয়ন / পৌরসভা",
            aliases = listOf("union", "pourashava", "ইউনিয়ন")
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_upazila",
            category = "Address Breakdown",
            labelEn = "Upazila / Thana",
            labelBn = "উপজেলা / থানা",
            aliases = listOf("upazila", "thana", "উপজেলা")
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_district",
            category = "Address Breakdown",
            labelEn = "District",
            labelBn = "জেলা",
            aliases = listOf("district", "জেলা")
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_cub_pack",
            category = "Co-Curricular & Guidance",
            labelEn = "Cub Pack / Sixer Name",
            labelBn = "কাব দল / ষষ্ঠকের নাম",
            aliases = listOf("cub", "pack", "scout", "কাব", "ষষ্ঠক"),
            requiredForStipend = false,
            requiredForCub = false
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_weaknesses",
            category = "Co-Curricular & Guidance",
            labelEn = "Student Weaknesses",
            labelBn = "শিক্ষার্থীর দুর্বলতা",
            aliases = listOf("weakness", "দুর্বলতা")
        ),
        GovtPortalFieldSpec(
            id = "cf_govt_improvement_notes",
            category = "Co-Curricular & Guidance",
            labelEn = "Improvement & Support Notes",
            labelBn = "উন্নতির পরিকল্পনা ও নোট",
            aliases = listOf("improvement", "support note", "উন্নতি")
        )
    )

    fun submissionNoteKey(portal: GovtPortalType, year: Int): String =
        "govt_${portal.key}_$year"

    fun isSubmitted(student: StudentRecord, portal: GovtPortalType, year: Int): Boolean {
        val v = student.noteForKey(submissionNoteKey(portal, year)).trim()
        return v.equals("Submitted", ignoreCase = true) || v.equals("Yes", ignoreCase = true) || v == "হ্যাঁ"
    }

    fun withSubmissionStatus(
        student: StudentRecord,
        portal: GovtPortalType,
        year: Int,
        submitted: Boolean
    ): StudentRecord = student.withNoteForKey(
        submissionNoteKey(portal, year),
        if (submitted) "Submitted" else ""
    )

    fun findMissingPresetFields(existingCustomFields: List<CustomFieldDef>): List<CustomFieldDef> {
        val existingIds = existingCustomFields.map { it.id }.toSet()
        val existingLabels = existingCustomFields.map { it.label.trim().lowercase() }
        return PRESET_FIELDS.filter { spec ->
            val hasId = spec.id in existingIds
            val hasAlias = existingLabels.any { lbl ->
                spec.aliases.any { alias -> lbl.contains(alias.lowercase()) }
            }
            !hasId && !hasAlias
        }.map { it.toCustomFieldDef() }
    }

    fun resolveTargetFieldId(
        student: StudentRecord,
        spec: GovtPortalFieldSpec,
        existingCustomFields: List<CustomFieldDef>
    ): String {
        if (!student.customValues[spec.id].isNullOrBlank()) return spec.id
        if (existingCustomFields.any { it.id == spec.id }) return spec.id
        val aliasMatch = existingCustomFields.firstOrNull { cf ->
            val low = cf.label.trim().lowercase()
            spec.aliases.any { alias -> low.contains(alias.lowercase()) }
        }
        return aliasMatch?.id?.takeIf { it.isNotBlank() } ?: spec.id
    }

    fun resolveFieldValue(
        student: StudentRecord,
        spec: GovtPortalFieldSpec,
        existingCustomFields: List<CustomFieldDef>
    ): String {
        val direct = student.customValue(spec.id).trim()
        if (direct.isNotBlank()) return direct
        for (cf in existingCustomFields) {
            val low = cf.label.trim().lowercase()
            if (spec.aliases.any { alias -> low.contains(alias.lowercase()) }) {
                val valStr = student.customValue(cf.id).trim()
                if (valStr.isNotBlank()) return valStr
            }
        }
        return ""
    }

    fun withPortalFieldUpdated(
        student: StudentRecord,
        spec: GovtPortalFieldSpec,
        newValue: String,
        existingCustomFields: List<CustomFieldDef>
    ): StudentRecord {
        val targetId = resolveTargetFieldId(student, spec, existingCustomFields)
        return student.withCustomValue(targetId, newValue.trim())
    }

    fun cleanDigits(raw: String): String = raw.filter { it.isDigit() }

    fun normalizeBdPhone11(raw: String): String {
        val d = cleanDigits(raw)
        return when {
            d.length == 13 && d.startsWith("8801") -> "0${d.substring(3)}"
            d.length == 10 && d.startsWith("1") -> "0$d"
            else -> d
        }
    }

    fun isValidBrn(raw: String): Boolean = cleanDigits(raw).length == 17

    fun isValidNid(raw: String): Boolean = cleanDigits(raw).length in setOf(10, 13, 17)

    fun isValidBdPhone(raw: String): Boolean {
        val normalized = normalizeBdPhone11(raw)
        return normalized.length == 11 && normalized.startsWith("01")
    }

    private fun toAsciiDigits(raw: String): String {
        if (raw.isEmpty()) return raw
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                in '০'..'৯' -> sb.append(('0'.code + (ch.code - '০'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatDobForPortals(rawDob: String): PortalDobFormats {
        val trimmed = toAsciiDigits(rawDob).trim()
        if (trimmed.isBlank()) {
            return PortalDobFormats(ddMmYyyy = "", yyyyMmDd = "", ddMmYyyySlash = "")
        }

        val sepParts = trimmed.split(Regex("[-/.\\s]+")).filter { it.isNotBlank() }
        var dayInt: Int? = null
        var monthInt: Int? = null
        var yearInt: Int? = null

        if (sepParts.size >= 3 && sepParts.take(3).all { p -> p.all { it.isDigit() } }) {
            val p0 = sepParts[0]
            val p1 = sepParts[1]
            val p2 = sepParts[2]
            if (p0.length == 4) {
                yearInt = p0.toIntOrNull()
                monthInt = p1.toIntOrNull()
                dayInt = p2.toIntOrNull()
            } else if (p2.length == 4) {
                val first = p0.toIntOrNull()
                val second = p1.toIntOrNull()
                yearInt = p2.toIntOrNull()
                if (first != null && second != null) {
                    if (second > 12 && first in 1..12) {
                        monthInt = first
                        dayInt = second
                    } else {
                        dayInt = first
                        monthInt = second
                    }
                }
            }
        } else {
            val digitsOnly = trimmed.filter { it.isDigit() }
            if (digitsOnly.length == 8) {
                val first4 = digitsOnly.substring(0, 4).toIntOrNull()
                if (first4 != null && first4 in 1950..2099) {
                    yearInt = first4
                    monthInt = digitsOnly.substring(4, 6).toIntOrNull()
                    dayInt = digitsOnly.substring(6, 8).toIntOrNull()
                } else {
                    dayInt = digitsOnly.substring(0, 2).toIntOrNull()
                    monthInt = digitsOnly.substring(2, 4).toIntOrNull()
                    yearInt = digitsOnly.substring(4, 8).toIntOrNull()
                }
            }
        }

        val d = dayInt
        val m = monthInt
        val y = yearInt
        return if (d != null && m != null && y != null && d in 1..31 && m in 1..12 && y in 1950..2099) {
            val dd = d.toString().padStart(2, '0')
            val mm = m.toString().padStart(2, '0')
            val yyyy = y.toString().padStart(4, '0')
            PortalDobFormats(
                ddMmYyyy = "$dd-$mm-$yyyy",
                yyyyMmDd = "$yyyy-$mm-$dd",
                ddMmYyyySlash = "$dd/$mm/$yyyy"
            )
        } else {
            PortalDobFormats(
                ddMmYyyy = trimmed,
                yyyyMmDd = trimmed,
                ddMmYyyySlash = trimmed
            )
        }
    }

    fun evaluateReadiness(
        student: StudentRecord,
        portal: GovtPortalType,
        year: Int,
        existingCustomFields: List<CustomFieldDef>,
        isBangla: Boolean = false
    ): GovtStudentReadiness {
        val resolved = PRESET_FIELDS.associate { spec ->
            spec.id to resolveFieldValue(student, spec, existingCustomFields)
        }
        val missing = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (student.primaryName().isBlank()) {
            missing += if (isBangla) "শিক্ষার্থীর নাম" else "Student Name"
        }
        if (student.rollNumber.isBlank()) {
            missing += if (isBangla) "রোল নম্বর" else "Roll No"
        }
        if (student.dateOfBirth.isBlank()) {
            missing += if (isBangla) "জন্ম তারিখ" else "Date of Birth"
        }
        if (student.fatherNameEn.isBlank()) {
            missing += if (isBangla) "পিতার নাম" else "Father's Name"
        }
        if (student.motherNameEn.isBlank()) {
            missing += if (isBangla) "মাতার নাম" else "Mother's Name"
        }

        val brn = resolved["cf_govt_brn"].orEmpty()
        if (brn.isBlank()) {
            missing += if (isBangla) "১৭ ডিজিট জন্ম নিবন্ধন (BRN)" else "17-digit BRN"
        } else if (!isValidBrn(brn)) {
            missing += if (isBangla) "জন্ম নিবন্ধন ১৭ ডিজিট নয় (${cleanDigits(brn).length})" else "BRN must be 17 digits (${cleanDigits(brn).length})"
        }

        val gender = resolved["cf_govt_gender"].orEmpty()
        if (gender.isBlank()) {
            missing += if (isBangla) "লিঙ্গ" else "Gender"
        }

        val religion = resolved["cf_govt_religion"].orEmpty()
        if (religion.isBlank()) {
            missing += if (isBangla) "ধর্ম" else "Religion"
        }

        if (student.effectiveAddress().isBlank()) {
            missing += if (isBangla) "ঠিকানা" else "Address"
        }

        val mfsRaw = resolved["cf_govt_mfs_number"].orEmpty().ifBlank { student.guardianPhone }
        val normalizedPhone = normalizeBdPhone11(mfsRaw)

        when (portal) {
            GovtPortalType.STIPEND -> {
                val fNid = resolved["cf_govt_father_nid"].orEmpty()
                val mNid = resolved["cf_govt_mother_nid"].orEmpty()
                val hasAnyNid = fNid.isNotBlank() || mNid.isNotBlank()
                if (!hasAnyNid) {
                    missing += if (isBangla) "পিতা/মাতার এনআইডি" else "Father/Mother NID"
                } else {
                    if (fNid.isNotBlank() && !isValidNid(fNid)) {
                        warnings += if (isBangla) "পিতার NID ১০/১৩/১৭ ডিজিট হতে হবে" else "Father NID should be 10/13/17 digits"
                    }
                    if (mNid.isNotBlank() && !isValidNid(mNid)) {
                        warnings += if (isBangla) "মাতার NID ১০/১৩/১৭ ডিজিট হতে হবে" else "Mother NID should be 10/13/17 digits"
                    }
                }

                if (mfsRaw.isBlank()) {
                    missing += if (isBangla) "উপবৃত্তি মোবাইল (01...)" else "MFS / Payment Phone"
                } else if (!isValidBdPhone(mfsRaw)) {
                    missing += if (isBangla) "মোবাইল ১১ ডিজিট (01...) নয়" else "Phone must be 11 digits (01...)"
                }

                if (resolved["cf_govt_mfs_provider"].isNullOrBlank()) {
                    warnings += if (isBangla) "MFS অপারেটর (bKash/Nagad/Rocket) দেওয়া ভালো" else "Set MFS Provider (bKash/Nagad/Rocket)"
                }
            }

            GovtPortalType.CUB_SCOUT -> {
                val blood = resolved["cf_govt_blood_group"].orEmpty()
                if (blood.isBlank()) {
                    missing += if (isBangla) "রক্তের গ্রুপ" else "Blood Group"
                }
                if (mfsRaw.isBlank()) {
                    missing += if (isBangla) "অভিভাবকের মোবাইল" else "Guardian Phone"
                } else if (!isValidBdPhone(normalizedPhone)) {
                    warnings += if (isBangla) "মোবাইল ১১ ডিজিট (01...) হতে হবে" else "Guardian Phone should be 11 digits (01...)"
                }
                if (student.classLevel == "Pre-Primary") {
                    warnings += if (isBangla) "প্রাক-প্রাথমিক সাধারণত কাব স্কাউটের জন্য প্রযোজ্য নয়" else "Cub Scouts usually enroll Classes 1–5"
                }
            }

            GovtPortalType.PRIMARY_SCHOLARSHIP -> {
                if (mfsRaw.isBlank()) {
                    missing += if (isBangla) "অভিভাবকের মোবাইল" else "Guardian Phone"
                } else if (!isValidBdPhone(normalizedPhone)) {
                    warnings += if (isBangla) "মোবাইল ১১ ডিজিট (01...) হতে হবে" else "Guardian Phone should be 11 digits (01...)"
                }
                if (student.classLevel != "Class 5") {
                    warnings += if (isBangla) "প্রাথমিক বৃত্তি সাধারণত ৫ম শ্রেণির জন্য প্রযোজ্য" else "Primary Scholarship usually applies to Class 5"
                }
            }
        }

        val submitted = isSubmitted(student, portal, year)
        return GovtStudentReadiness(
            student = student,
            resolvedValues = resolved,
            missingItems = missing,
            warnings = warnings,
            isReady = missing.isEmpty(),
            isSubmitted = submitted
        )
    }

    fun buildPortalTableRows(
        students: List<StudentRecord>,
        portal: GovtPortalType,
        year: Int,
        workspace: SchoolWorkspace?,
        existingCustomFields: List<CustomFieldDef>,
        examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams(),
        attendanceLogs: List<AttendanceLog> = emptyList(),
        minExamPct: Int = 70,
        minAttendancePct: Int = 75
    ): List<List<String>> {
        val schoolName = workspace?.schoolName?.ifBlank {
            if (SchoolDefaults.isMasterSchool(workspace.schoolId)) SchoolDefaults.SCHOOL_NAME_EN else workspace.schoolId
        }.orEmpty()
        val schoolCode = workspace?.effectiveDisplaySchoolCode().orEmpty()
        val emisCode = workspace?.effectiveEmisCode().orEmpty()

        if (portal == GovtPortalType.PRIMARY_SCHOLARSHIP) {
            val evaluations = students.map { s ->
                evaluateScholarshipCandidate(
                    student = s,
                    attendanceLogs = attendanceLogs,
                    examConfigs = examConfigs,
                    minExamPct = minExamPct,
                    minAttendancePct = minAttendancePct,
                    year = year
                )
            }
            val orderedSubjects = evaluations
                .flatMap { it.subjectMarksOrdered.map { pair -> pair.first } }
                .distinct()
                .sortedWith(
                    compareBy<String> { SubjectPriorityClassifier.classify(it).tier.rank }
                        .thenBy { SubjectPriorityClassifier.classify(it).canonicalOrder }
                        .thenBy { it.lowercase() }
                )

            val headers = buildList {
                add("Academic Year")
                add("School Name")
                add("School Code")
                add("EMIS Code")
                add("Unique Student ID")
                add("Class")
                add("Roll No")
                add("Student Name (EN)")
                add("Student Name (BN)")
                add("Date of Birth")
                add("Birth Reg No (17-digit BRN)")
                add("Gender")
                add("Religion")
                add("Father Name")
                add("Mother Name")
                add("Guardian Mobile")
                add("Address")
                add("Attendance %")
                orderedSubjects.forEach { sub -> add("$sub Marks") }
                add("Total Obtained")
                add("Full Marks")
                add("Exam %")
                add("Candidate Status")
                add("Scholarship Result")
                add("Scholarship Roll/Merit")
                add("Portal Status ($year)")
            }

            val rows = mutableListOf(headers)
            evaluations.forEach { eval ->
                val s = eval.student
                val r = evaluateReadiness(s, portal, year, existingCustomFields)
                val brn = cleanDigits(r.resolvedValues["cf_govt_brn"].orEmpty()).ifBlank { r.resolvedValues["cf_govt_brn"].orEmpty() }
                val rawPhone = r.resolvedValues["cf_govt_mfs_number"].orEmpty().ifBlank { s.guardianPhone }
                val cleanPhone = normalizeBdPhone11(rawPhone).ifBlank { rawPhone }
                val candidateText = when (eval.manualOverride) {
                    true -> "Selected (Manual)"
                    false -> "Excluded"
                    null -> if (eval.autoEligible) "Eligible (Auto)" else "Candidate"
                }
                val awardText = when (eval.awardStatus) {
                    ScholarshipAwardStatuses.TALENTPOOL -> "Talentpool"
                    ScholarshipAwardStatuses.GENERAL -> "General"
                    ScholarshipAwardStatuses.SELECTED -> "Selected"
                    else -> ""
                }
                rows.add(buildList<String> {
                    add(year.toString())
                    add(schoolName)
                    add(schoolCode)
                    add(emisCode)
                    add(s.uniqueStudentId)
                    add(s.classLevel)
                    add(s.rollNumber)
                    add(s.studentNameEn)
                    add(s.studentNameBn)
                    add(s.dateOfBirth)
                    add(brn)
                    add(r.resolvedValues["cf_govt_gender"].orEmpty())
                    add(r.resolvedValues["cf_govt_religion"].orEmpty())
                    add(s.fatherNameEn)
                    add(s.motherNameEn)
                    add(cleanPhone)
                    add(s.effectiveAddress())
                    add("${eval.attendancePct}%")
                    orderedSubjects.forEach { sub -> add(eval.subjectMarksByName[sub].orEmpty()) }
                    add(if (eval.hasExamData) ExamResultCalculator.formatMark(eval.totalObtained) else "")
                    add(if (eval.configuredFullMarks > 0L) eval.configuredFullMarks.toString() else "")
                    add(if (eval.hasExamData) "${eval.examPct}%" else "")
                    add(candidateText)
                    add(awardText)
                    add(eval.meritNote)
                    add(
                        when {
                            r.isSubmitted -> "Submitted"
                            r.isReady -> "Ready"
                            else -> "Missing (${r.missingItems.size})"
                        }
                    )
                })
            }
            return rows
        }

        val headers = listOf(
            "Academic Year",
            "School Name",
            "School Code",
            "EMIS Code",
            "Class",
            "Roll No",
            "Student Name (EN)",
            "Student Name (BN)",
            "Date of Birth",
            "Birth Reg No (17-digit BRN)",
            "Gender",
            "Religion",
            "Blood Group",
            "Father Name",
            "Father NID",
            "Mother Name",
            "Mother NID",
            "MFS / Guardian Mobile",
            "MFS Provider",
            "Cub Pack",
            "Address",
            "Portal Status ($year)"
        )

        val rows = mutableListOf(headers)
        students.forEach { s ->
            val r = evaluateReadiness(s, portal, year, existingCustomFields)
            val brn = cleanDigits(r.resolvedValues["cf_govt_brn"].orEmpty()).ifBlank { r.resolvedValues["cf_govt_brn"].orEmpty() }
            val fNid = cleanDigits(r.resolvedValues["cf_govt_father_nid"].orEmpty()).ifBlank { r.resolvedValues["cf_govt_father_nid"].orEmpty() }
            val mNid = cleanDigits(r.resolvedValues["cf_govt_mother_nid"].orEmpty()).ifBlank { r.resolvedValues["cf_govt_mother_nid"].orEmpty() }
            val rawPhone = r.resolvedValues["cf_govt_mfs_number"].orEmpty().ifBlank { s.guardianPhone }
            val cleanPhone = normalizeBdPhone11(rawPhone).ifBlank { rawPhone }

            rows += listOf(
                year.toString(),
                schoolName,
                schoolCode,
                emisCode,
                s.classLevel,
                s.rollNumber,
                s.studentNameEn,
                s.studentNameBn,
                s.dateOfBirth,
                brn,
                r.resolvedValues["cf_govt_gender"].orEmpty(),
                r.resolvedValues["cf_govt_religion"].orEmpty(),
                r.resolvedValues["cf_govt_blood_group"].orEmpty(),
                s.fatherNameEn,
                fNid,
                s.motherNameEn,
                mNid,
                cleanPhone,
                r.resolvedValues["cf_govt_mfs_provider"].orEmpty(),
                r.resolvedValues["cf_govt_cub_pack"].orEmpty(),
                s.effectiveAddress(),
                when {
                    r.isSubmitted -> "Submitted"
                    r.isReady -> "Ready"
                    else -> "Missing (${r.missingItems.size})"
                }
            )
        }
        return rows
    }

    fun buildPortalCsvBytes(
        students: List<StudentRecord>,
        portal: GovtPortalType,
        year: Int,
        workspace: SchoolWorkspace?,
        existingCustomFields: List<CustomFieldDef>,
        examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams(),
        attendanceLogs: List<AttendanceLog> = emptyList(),
        minExamPct: Int = 70,
        minAttendancePct: Int = 75
    ): ByteArray {
        val rows = buildPortalTableRows(
            students = students,
            portal = portal,
            year = year,
            workspace = workspace,
            existingCustomFields = existingCustomFields,
            examConfigs = examConfigs,
            attendanceLogs = attendanceLogs,
            minExamPct = minExamPct,
            minAttendancePct = minAttendancePct
        )
        val sb = StringBuilder()
        sb.append('\uFEFF')
        rows.forEach { cols ->
            sb.appendLine(
                cols.joinToString(",") { cell ->
                    "\"${cell.replace("\"", "\"\"")}\""
                }
            )
        }
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    fun buildPortalXlsxBytes(
        students: List<StudentRecord>,
        portal: GovtPortalType,
        year: Int,
        workspace: SchoolWorkspace?,
        existingCustomFields: List<CustomFieldDef>,
        examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams(),
        attendanceLogs: List<AttendanceLog> = emptyList(),
        minExamPct: Int = 70,
        minAttendancePct: Int = 75
    ): ByteArray {
        val rows = buildPortalTableRows(
            students = students,
            portal = portal,
            year = year,
            workspace = workspace,
            existingCustomFields = existingCustomFields,
            examConfigs = examConfigs,
            attendanceLogs = attendanceLogs,
            minExamPct = minExamPct,
            minAttendancePct = minAttendancePct
        )
        val sheetName = when (portal) {
            GovtPortalType.STIPEND -> "Stipend_$year"
            GovtPortalType.CUB_SCOUT -> "CubScout_$year"
            GovtPortalType.PRIMARY_SCHOLARSHIP -> "Scholarship_$year"
        }
        return ExcelBackupManager.buildSingleSheetXlsxBytes(sheetName, rows)
    }

    fun buildScholarshipClipboardTable(
        students: List<StudentRecord>,
        year: Int,
        workspace: SchoolWorkspace?,
        existingCustomFields: List<CustomFieldDef>,
        examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams(),
        attendanceLogs: List<AttendanceLog> = emptyList(),
        minExamPct: Int = 70,
        minAttendancePct: Int = 75
    ): String {
        val rows = buildPortalTableRows(
            students = students,
            portal = GovtPortalType.PRIMARY_SCHOLARSHIP,
            year = year,
            workspace = workspace,
            existingCustomFields = existingCustomFields,
            examConfigs = examConfigs,
            attendanceLogs = attendanceLogs,
            minExamPct = minExamPct,
            minAttendancePct = minAttendancePct
        )
        return rows.joinToString("\n") { cols ->
            cols.joinToString("\t") { it.replace("\t", " ").replace("\n", " ") }
        }
    }

    fun parseScholarshipResultFromTables(
        sheets: List<Pair<String, List<List<String>>>>,
        candidates: List<StudentRecord>,
        year: Int,
        existingCustomFields: List<CustomFieldDef>
    ): ScholarshipResultImportPreview {
        if (sheets.isEmpty()) {
            return ScholarshipResultImportPreview(
                sheetName = "",
                totalDataRows = 0,
                matchedSelections = emptyList(),
                rejectedOrNegativeRows = 0,
                unmatchedLabels = emptyList()
            )
        }

        fun normalizeRoll(raw: String): String {
            val trimmed = raw.trim()
            val digits = trimmed.filter { it.isDigit() }
            return digits.toIntOrNull()?.toString() ?: trimmed.lowercase()
        }

        fun normalizeClass(raw: String): String {
            val low = raw.trim().lowercase()
            return when {
                low.contains("5") || low.contains("five") || low.contains("পঞ্চম") || low.contains("৫ম") -> "Class 5"
                low.contains("4") || low.contains("four") || low.contains("চতুর্থ") || low.contains("৪র্থ") -> "Class 4"
                low.contains("3") || low.contains("three") || low.contains("তৃতীয়") || low.contains("তৃতীয়") -> "Class 3"
                low.contains("2") || low.contains("two") || low.contains("দ্বিতীয়") || low.contains("দ্বিতীয়") -> "Class 2"
                low.contains("1") || low.contains("one") || low.contains("প্রথম") -> "Class 1"
                low.contains("pre") || low.contains("প্রাক") -> "Pre-Primary"
                else -> raw.trim()
            }
        }

        fun findCol(headers: List<String>, exactAliases: List<String>, containsAliases: List<String>): Int {
            headers.forEachIndexed { idx, h ->
                val clean = h.trim().lowercase()
                if (exactAliases.any { clean == it }) return idx
            }
            headers.forEachIndexed { idx, h ->
                val clean = h.trim().lowercase()
                if (containsAliases.any { clean.contains(it) }) return idx
            }
            return -1
        }

        val brnSpec = PRESET_FIELDS.firstOrNull { it.id == "cf_govt_brn" }
        val brnByStudentId = candidates.associate { stu ->
            val resolved = if (brnSpec != null) resolveFieldValue(stu, brnSpec, existingCustomFields) else stu.customValue("cf_govt_brn")
            stu.id to cleanDigits(resolved)
        }

        val bestSheet = sheets.maxByOrNull { (_, rows) -> rows.size } ?: sheets.first()
        val sheetName = bestSheet.first
        val rawRows = bestSheet.second.filter { row -> row.any { it.isNotBlank() } }
        if (rawRows.isEmpty()) {
            return ScholarshipResultImportPreview(sheetName, 0, emptyList(), 0, emptyList())
        }

        val headerTokens = listOf("name", "roll", "brn", "birth", "unique", "student id", "result", "status", "scholarship", "নাম", "রোল", "বৃত্তি", "ফলাফল", "আইডি")
        val headerRowIdx = rawRows.take(15).indexOfFirst { row ->
            val hits = row.count { cell ->
                val low = cell.trim().lowercase()
                headerTokens.any { tok -> low.contains(tok) }
            }
            hits >= 2
        }.let { if (it >= 0) it else 0 }

        val headers = rawRows[headerRowIdx]
        val colUniqueId = findCol(
            headers,
            exactAliases = listOf("unique student id", "unique id", "student id", "uid", "id", "ইউনিক আইডি"),
            containsAliases = listOf("unique student id", "unique id", "student_id", "student id", "ইউনিক আইডি")
        )
        val colBrn = findCol(
            headers,
            exactAliases = listOf("brn", "birth reg no", "birth reg no (17-digit brn)", "birth registration", "জন্ম নিবন্ধন"),
            containsAliases = listOf("brn", "birth reg", "নিবন্ধন")
        )
        val colClass = findCol(
            headers,
            exactAliases = listOf("class", "class level", "শ্রেণি"),
            containsAliases = listOf("class", "শ্রেণি")
        )
        val colRoll = findCol(
            headers,
            exactAliases = listOf("roll", "roll no", "class roll", "রোল", "রোল নম্বর"),
            containsAliases = listOf("class roll", "roll no", "roll", "রোল")
        )
        val colNameEn = findCol(
            headers,
            exactAliases = listOf("student name (en)", "student name", "name (en)", "name"),
            containsAliases = listOf("student name", "name (en)", "name_en")
        ).let { if (it >= 0) it else findCol(headers, listOf("name"), listOf("শিক্ষার্থীর নাম", "নাম")) }
        val colNameBn = findCol(
            headers,
            exactAliases = listOf("student name (bn)", "name (bn)", "বাংলা নাম"),
            containsAliases = listOf("name (bn)", "name_bn", "বাংলা নাম")
        )
        val colStatus = findCol(
            headers,
            exactAliases = listOf("scholarship result", "scholarship status", "result", "status", "tier", "award", "বৃত্তি ফলাফল", "ফলাফল", "ধরন"),
            containsAliases = listOf("scholarship result", "scholarship status", "award", "tier", "category", "বৃত্তির ধরন", "ফলাফল", "status", "result")
        )
        val colMeritRoll = findCol(
            headers,
            exactAliases = listOf("scholarship roll/merit", "scholarship roll", "merit", "merit note", "বৃত্তি রোল", "মেধা"),
            containsAliases = listOf("scholarship roll", "merit", "বৃত্তি রোল", "বৃত্তি নম্বর")
        )

        val dataRows = rawRows.drop(headerRowIdx + 1)
        val matches = mutableListOf<ScholarshipResultImportMatch>()
        val unmatched = mutableListOf<String>()
        var rejectedRows = 0
        val seenStudentIds = mutableSetOf<String>()

        dataRows.forEachIndexed { offset, row ->
            fun cell(idx: Int): String = if (idx in row.indices) row[idx].trim() else ""

            val uniqueIdVal = cell(colUniqueId)
            val brnVal = cleanDigits(cell(colBrn))
            val classVal = normalizeClass(cell(colClass))
            val rollVal = normalizeRoll(cell(colRoll))
            val nameEnVal = cell(colNameEn)
            val nameBnVal = cell(colNameBn)
            val statusRaw = cell(colStatus)
            val meritRaw = cell(colMeritRoll)

            if (listOf(uniqueIdVal, brnVal, rollVal, nameEnVal, nameBnVal, statusRaw, meritRaw).all { it.isBlank() }) {
                return@forEachIndexed
            }

            val statusLow = statusRaw.lowercase()
            val isNegative = statusLow in setOf("no", "n", "0", "fail", "failed", "not selected", "rejected", "absent", "abs", "না", "নয়", "নয়", "অকৃতকার্য", "অনুত্তীর্ণ", "বাতিল") ||
                statusLow.contains("not selected") ||
                statusLow.contains("not awarded") ||
                statusLow.contains("fail") ||
                statusLow.contains("অকৃতকার্য") ||
                statusLow.contains("বাতিল") ||
                statusLow.contains("অনুত্তীর্ণ")

            if (isNegative) {
                rejectedRows++
                return@forEachIndexed
            }

            val detectedAward = when {
                statusLow.contains("talent") || statusLow.contains("ট্যালেন্টপুল") || statusLow.contains("মেধাবৃত্তি") -> ScholarshipAwardStatuses.TALENTPOOL
                statusLow.contains("general") || statusLow.contains("সাধারণ") -> ScholarshipAwardStatuses.GENERAL
                statusLow.isBlank() -> ScholarshipAwardStatuses.SELECTED // Selection-only list where every listed student is selected
                statusLow.contains("select") || statusLow.contains("award") || statusLow.contains("pass") ||
                    statusLow.contains("scholar") || statusLow.contains("বৃত্তি") || statusLow.contains("উত্তীর্ণ") ||
                    statusLow.contains("নির্বাচিত") || statusLow in setOf("yes", "y", "1", "true", "হ্যাঁ") -> ScholarshipAwardStatuses.SELECTED
                else -> ScholarshipAwardStatuses.SELECTED
            }

            var matchedBy = ""
            var matchedStudent: StudentRecord? = null

            if (uniqueIdVal.isNotBlank()) {
                matchedStudent = candidates.firstOrNull {
                    it.uniqueStudentId.equals(uniqueIdVal, ignoreCase = true)
                }
                if (matchedStudent != null) matchedBy = "Unique ID"
            }
            if (matchedStudent == null && brnVal.length >= 10) {
                matchedStudent = candidates.firstOrNull { stu ->
                    val stuBrn = brnByStudentId[stu.id].orEmpty()
                    stuBrn.isNotBlank() && stuBrn == brnVal
                }
                if (matchedStudent != null) matchedBy = "17-digit BRN"
            }
            if (matchedStudent == null && rollVal.isNotBlank()) {
                val rollMatches = candidates.filter { stu ->
                    normalizeRoll(stu.rollNumber) == rollVal &&
                        (classVal.isBlank() || stu.classLevel.equals(classVal, ignoreCase = true))
                }
                if (rollMatches.size == 1) {
                    matchedStudent = rollMatches.first()
                    matchedBy = if (classVal.isNotBlank()) "Class & Roll" else "Roll"
                } else if (rollMatches.size > 1 && (nameEnVal.isNotBlank() || nameBnVal.isNotBlank())) {
                    matchedStudent = rollMatches.firstOrNull { stu ->
                        (nameEnVal.isNotBlank() && stu.studentNameEn.trim().equals(nameEnVal, ignoreCase = true)) ||
                            (nameBnVal.isNotBlank() && stu.studentNameBn.trim() == nameBnVal)
                    }
                    if (matchedStudent != null) matchedBy = "Roll & Name"
                }
            }
            if (matchedStudent == null && (nameEnVal.isNotBlank() || nameBnVal.isNotBlank())) {
                val nameMatches = candidates.filter { stu ->
                    (nameEnVal.isNotBlank() && (stu.studentNameEn.trim().equals(nameEnVal, ignoreCase = true) || stu.studentNameBn.trim() == nameEnVal)) ||
                        (nameBnVal.isNotBlank() && (stu.studentNameBn.trim() == nameBnVal || stu.studentNameEn.trim().equals(nameBnVal, ignoreCase = true)))
                }
                if (nameMatches.size == 1) {
                    matchedStudent = nameMatches.first()
                    matchedBy = "Name"
                }
            }

            if (matchedStudent != null) {
                if (seenStudentIds.add(matchedStudent.id)) {
                    matches += ScholarshipResultImportMatch(
                        rowNumber = headerRowIdx + offset + 2,
                        student = matchedStudent,
                        matchedBy = matchedBy,
                        awardStatus = detectedAward,
                        meritNote = meritRaw,
                        rawStatusText = statusRaw.ifBlank { detectedAward }
                    )
                }
            } else {
                val label = listOfNotNull(
                    nameEnVal.takeIf { it.isNotBlank() },
                    nameBnVal.takeIf { it.isNotBlank() },
                    rollVal.takeIf { it.isNotBlank() }?.let { "Roll $it" },
                    uniqueIdVal.takeIf { it.isNotBlank() },
                    brnVal.takeIf { it.isNotBlank() }
                ).joinToString(" • ").ifBlank { "Row ${headerRowIdx + offset + 2}" }
                unmatched += label
            }
        }

        return ScholarshipResultImportPreview(
            sheetName = sheetName,
            totalDataRows = dataRows.size,
            matchedSelections = matches,
            rejectedOrNegativeRows = rejectedRows,
            unmatchedLabels = unmatched
        )
    }

    /**
     * Generates a safe JavaScript snippet that populates matching visible <input>, <select>,
     * and <textarea> elements on PESMIS / Bangladesh Scouts / DPE Scholarship forms using JSONObject.quote escaping.
     */
    fun buildAutoFillScript(
        student: StudentRecord,
        workspace: SchoolWorkspace?,
        existingCustomFields: List<CustomFieldDef>,
        examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams(),
        attendanceLogs: List<AttendanceLog> = emptyList()
    ): String {
        val resolved = PRESET_FIELDS.associate { it.id to resolveFieldValue(student, it, existingCustomFields) }
        val brn = cleanDigits(resolved["cf_govt_brn"].orEmpty()).ifBlank { resolved["cf_govt_brn"].orEmpty() }
        val fNid = cleanDigits(resolved["cf_govt_father_nid"].orEmpty()).ifBlank { resolved["cf_govt_father_nid"].orEmpty() }
        val mNid = cleanDigits(resolved["cf_govt_mother_nid"].orEmpty()).ifBlank { resolved["cf_govt_mother_nid"].orEmpty() }
        val phoneRaw = resolved["cf_govt_mfs_number"].orEmpty().ifBlank { student.guardianPhone }
        val phone = normalizeBdPhone11(phoneRaw).ifBlank { phoneRaw }
        val schoolCode = workspace?.effectiveDisplaySchoolCode().orEmpty()
        val emisCode = workspace?.effectiveEmisCode().orEmpty()
        val scholarshipEval = evaluateScholarshipCandidate(
            student = student,
            attendanceLogs = attendanceLogs,
            examConfigs = examConfigs
        )
        val dobFormats = formatDobForPortals(student.dateOfBirth)

        val payload = JSONObject().apply {
            put("uniqueId", student.uniqueStudentId)
            put("crvsUid", resolved["cf_govt_uid"].orEmpty())
            put("nameEn", student.studentNameEn.ifBlank { student.primaryName() })
            put("nameBn", student.studentNameBn.ifBlank { student.primaryName() })
            put("dob", student.dateOfBirth)
            put("dobYmd", dobFormats.yyyyMmDd)
            put("dobDmy", dobFormats.ddMmYyyy)
            put("dobDmySlash", dobFormats.ddMmYyyySlash)
            put("brn", brn)
            put("gender", resolved["cf_govt_gender"].orEmpty())
            put("religion", resolved["cf_govt_religion"].orEmpty())
            put("bloodGroup", resolved["cf_govt_blood_group"].orEmpty())
            put("shift", resolved["cf_govt_shift"].orEmpty())
            put("admissionReg", resolved["cf_govt_adm_reg"].orEmpty())
            put("admissionYear", resolved["cf_govt_adm_year"].orEmpty())
            put("fatherName", student.fatherNameEn)
            put("fatherNameBn", resolved["cf_govt_father_name_bn"].orEmpty())
            put("fatherNid", fNid)
            put("fatherDob", resolved["cf_govt_father_dob"].orEmpty())
            put("motherName", student.motherNameEn)
            put("motherNameBn", resolved["cf_govt_mother_name_bn"].orEmpty())
            put("motherNid", mNid)
            put("motherDob", resolved["cf_govt_mother_dob"].orEmpty())
            put("guardianName", resolved["cf_govt_guardian_name"].orEmpty())
            put("guardianRelation", resolved["cf_govt_guardian_relation"].orEmpty())
            put("phone", phone)
            put("mfsProvider", resolved["cf_govt_mfs_provider"].orEmpty())
            put("mfsNidOwner", resolved["cf_govt_mfs_nid_owner"].orEmpty())
            put("disability", resolved["cf_govt_disability"].orEmpty())
            put("ethnic", resolved["cf_govt_ethnic"].orEmpty())
            put("village", resolved["cf_govt_village"].orEmpty())
            put("ward", resolved["cf_govt_ward"].orEmpty())
            put("union", resolved["cf_govt_union"].orEmpty())
            put("upazila", resolved["cf_govt_upazila"].orEmpty())
            put("district", resolved["cf_govt_district"].orEmpty())
            put("cubPack", resolved["cf_govt_cub_pack"].orEmpty())
            put("address", student.effectiveAddress())
            put("className", student.classLevel)
            put("roll", student.rollNumber)
            put("schoolCode", schoolCode)
            put("emis", emisCode)
            put("totalMarks", if (scholarshipEval.hasExamData) ExamResultCalculator.formatMark(scholarshipEval.totalObtained) else "")
            put("examPct", if (scholarshipEval.hasExamData) scholarshipEval.examPct.toString() else "")
            put("attendancePct", scholarshipEval.attendancePct.toString())
        }

        val jsonLiteral = JSONObject.quote(payload.toString())
        return """
            (function() {
              try {
                var data = JSON.parse($jsonLiteral);
                function parseDobParts(raw) {
                  if (!raw) return null;
                  var s = String(raw).trim();
                  var parts = s.split(/[-/.\s]+/).filter(Boolean);
                  var d = null, m = null, y = null;
                  if (parts.length >= 3 && /^\d+$/.test(parts[0]) && /^\d+$/.test(parts[1]) && /^\d+$/.test(parts[2])) {
                    if (parts[0].length === 4) {
                      y = parseInt(parts[0], 10); m = parseInt(parts[1], 10); d = parseInt(parts[2], 10);
                    } else if (parts[2].length === 4) {
                      var f = parseInt(parts[0], 10), sec = parseInt(parts[1], 10);
                      y = parseInt(parts[2], 10);
                      if (sec > 12 && f >= 1 && f <= 12) { m = f; d = sec; } else { d = f; m = sec; }
                    }
                  } else {
                    var digits = s.replace(/\D/g, '');
                    if (digits.length === 8) {
                      var y4 = parseInt(digits.slice(0, 4), 10);
                      if (y4 >= 1950 && y4 <= 2099) {
                        y = y4; m = parseInt(digits.slice(4, 6), 10); d = parseInt(digits.slice(6, 8), 10);
                      } else {
                        d = parseInt(digits.slice(0, 2), 10); m = parseInt(digits.slice(2, 4), 10); y = parseInt(digits.slice(4, 8), 10);
                      }
                    }
                  }
                  if (!d || !m || !y || d < 1 || d > 31 || m < 1 || m > 12 || y < 1950 || y > 2099) return null;
                  var dd = String(d).padStart(2, '0');
                  var mm = String(m).padStart(2, '0');
                  var yyyy = String(y).padStart(4, '0');
                  return {
                    day: dd,
                    month: mm,
                    year: yyyy,
                    dmy: dd + '-' + mm + '-' + yyyy,
                    dmySlash: dd + '/' + mm + '/' + yyyy,
                    ymd: yyyy + '-' + mm + '-' + dd
                  };
                }
                var dobParts = parseDobParts(data.dob) || parseDobParts(data.dobYmd) || parseDobParts(data.dobDmy);
                function resolveDobForElement(el, hintLabel) {
                  var ymd = (dobParts && dobParts.ymd) || data.dobYmd || data.dob || '';
                  var dmy = (dobParts && dobParts.dmy) || data.dobDmy || data.dob || '';
                  var dmySlash = (dobParts && dobParts.dmySlash) || data.dobDmySlash || dmy;
                  var type = (el.type || '').toLowerCase();
                  if (type === 'date') return ymd;
                  var ph = (el.placeholder || '').toLowerCase();
                  var pat = (el.getAttribute('pattern') || '').toLowerCase();
                  var fmtAttr = (el.getAttribute('data-date-format') || el.getAttribute('data-format') || '').toLowerCase();
                  var spec = (ph + ' ' + pat + ' ' + fmtAttr + ' ' + (hintLabel || '')).toLowerCase();
                  var expectsDmySlash = spec.indexOf('dd/mm/yyyy') !== -1 || spec.indexOf('dd/mm/yy') !== -1 || spec.indexOf('d/m/y') !== -1;
                  var expectsDmyDash = spec.indexOf('dd-mm-yyyy') !== -1 || spec.indexOf('dd-mm-yy') !== -1 || spec.indexOf('d-m-y') !== -1;
                  var expectsYmd = spec.indexOf('yyyy-mm-dd') !== -1 || spec.indexOf('yyyy/mm/dd') !== -1 || spec.indexOf('yyyy mm dd') !== -1 || pat.indexOf('\\d{4}-') !== -1 || pat.indexOf('[0-9]{4}-') !== -1;
                  if (expectsYmd) return ymd;
                  if (expectsDmySlash) return dmySlash;
                  if (expectsDmyDash) return dmy;
                  var host = '';
                  try { host = (window.location && window.location.hostname ? window.location.hostname : '').toLowerCase(); } catch (_err) {}
                  if (host.indexOf('bdris.gov.bd') !== -1 || host.indexOf('ipemis.dpe.gov.bd') !== -1 || host.indexOf('scouts.gov.bd') !== -1) {
                    return ymd;
                  }
                  return dmy;
                }
                var inputs = Array.from(document.querySelectorAll('input:not([type=hidden]):not([type=password]):not([type=file]), select, textarea'));
                var filled = 0;
                function labelFor(el) {
                  var parts = [];
                  if (el.name) parts.push(el.name);
                  if (el.id) {
                    parts.push(el.id);
                    var lbl = document.querySelector('label[for="' + el.id.replace(/"/g, '\\"') + '"]');
                    if (lbl && lbl.innerText) parts.push(lbl.innerText);
                  }
                  if (el.placeholder) parts.push(el.placeholder);
                  if (el.getAttribute('aria-label')) parts.push(el.getAttribute('aria-label'));
                  var parentLbl = el.closest('label');
                  if (parentLbl && parentLbl.innerText) parts.push(parentLbl.innerText);
                  return parts.join(' ').toLowerCase();
                }
                function setVal(el, val) {
                  if (!val) return false;
                  var proto = el.tagName === 'SELECT' ? HTMLSelectElement.prototype : (el.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype);
                  var desc = Object.getOwnPropertyDescriptor(proto, 'value');
                  if (el.tagName === 'SELECT') {
                    var targetLow = String(val).toLowerCase();
                    var opt = Array.from(el.options).find(function(o) {
                      return (o.value || '').toLowerCase() === targetLow || (o.text || '').toLowerCase().indexOf(targetLow) !== -1;
                    });
                    if (!opt) return false;
                    if (desc && desc.set) desc.set.call(el, opt.value); else el.value = opt.value;
                  } else {
                    if (desc && desc.set) desc.set.call(el, val); else el.value = val;
                  }
                  el.dispatchEvent(new Event('input', { bubbles: true }));
                  el.dispatchEvent(new Event('change', { bubbles: true }));
                  return true;
                }
                inputs.forEach(function(el) {
                  if (el.disabled || el.readOnly) return;
                  var h = labelFor(el);
                  var elType = (el.type || '').toLowerCase();
                  var val = '';
                  if ((h.indexOf('brn') !== -1 || h.indexOf('birth reg') !== -1 || h.indexOf('নিবন্ধন') !== -1) && data.brn) val = data.brn;
                  else if ((h.indexOf('unique') !== -1 || h.indexOf('student id') !== -1 || h.indexOf('ইউনিক') !== -1) && data.uniqueId) val = data.uniqueId;
                  else if ((elType === 'date' || h.indexOf('dob') !== -1 || h.indexOf('birth date') !== -1 || h.indexOf('date of birth') !== -1 || h.indexOf('জন্ম তারিখ') !== -1) && (data.dob || data.dobYmd || data.dobDmy)) val = resolveDobForElement(el, h);
                  else if ((h.indexOf('father') !== -1 || h.indexOf('পিতা') !== -1) && h.indexOf('nid') !== -1 && data.fatherNid) val = data.fatherNid;
                  else if ((h.indexOf('mother') !== -1 || h.indexOf('মাতা') !== -1) && h.indexOf('nid') !== -1 && data.motherNid) val = data.motherNid;
                  else if ((h.indexOf('father') !== -1 || h.indexOf('পিতা') !== -1) && data.fatherName) val = data.fatherName;
                  else if ((h.indexOf('mother') !== -1 || h.indexOf('মাতা') !== -1) && data.motherName) val = data.motherName;
                  else if ((h.indexOf('blood') !== -1 || h.indexOf('রক্ত') !== -1) && data.bloodGroup) val = data.bloodGroup;
                  else if ((h.indexOf('gender') !== -1 || h.indexOf('sex') !== -1 || h.indexOf('লিঙ্গ') !== -1) && data.gender) val = data.gender;
                  else if ((h.indexOf('religion') !== -1 || h.indexOf('ধর্ম') !== -1) && data.religion) val = data.religion;
                  else if ((h.indexOf('provider') !== -1 || h.indexOf('operator') !== -1 || h.indexOf('wallet') !== -1) && data.mfsProvider) val = data.mfsProvider;
                  else if ((h.indexOf('phone') !== -1 || h.indexOf('mobile') !== -1 || h.indexOf('mfs') !== -1 || h.indexOf('মোবাইল') !== -1) && data.phone) val = data.phone;
                  else if ((h.indexOf('address') !== -1 || h.indexOf('village') !== -1 || h.indexOf('ঠিকানা') !== -1) && data.address) val = data.address;
                  else if ((h.indexOf('total mark') !== -1 || h.indexOf('obtained') !== -1 || h.indexOf('মোট নম্বর') !== -1) && data.totalMarks) val = data.totalMarks;
                  else if ((h.indexOf('attendance') !== -1 || h.indexOf('হাজিরা') !== -1) && data.attendancePct) val = data.attendancePct;
                  else if ((h.indexOf('roll') !== -1 || h.indexOf('রোল') !== -1) && data.roll) val = data.roll;
                  else if ((h.indexOf('emis') !== -1) && data.emis) val = data.emis;
                  else if ((h.indexOf('school code') !== -1) && data.schoolCode) val = data.schoolCode;
                  else if ((h.indexOf('bangla') !== -1 || h.indexOf('bn') !== -1 || h.indexOf('বাংলা') !== -1) && h.indexOf('name') !== -1 && data.nameBn) val = data.nameBn;
                  else if ((h.indexOf('student') !== -1 || h.indexOf('full name') !== -1 || h === 'name') && data.nameEn) val = data.nameEn;
                  if (val && setVal(el, val)) filled++;
                });
                return filled;
              } catch (e) {
                return -1;
              }
            })();
        """.trimIndent()
    }
}
