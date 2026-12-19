package com.example.data.model

import kotlin.math.roundToInt

/**
 * Built-in widget library (12 rich widgets) for the Dynamic Multi-Window Command Center.
 * Default 5-window dock: SCHOOL_OVERVIEW, CLASS_SUBJECT_ANALYTICS, RADAR_PROFILE_SYNC,
 * MERIT_ATTENTION_SPLIT, CO_CURRICULAR_MATRIX.
 */
enum class CommandWidgetType(
    val key: String,
    val titleBn: String,
    val titleEn: String,
    val subtitleBn: String,
    val subtitleEn: String
) {
    SCHOOL_OVERVIEW(
        "school_overview",
        "বিদ্যালয় সারসংক্ষেপ",
        "School Overview",
        "শিফট, ছাত্র-ছাত্রী, শ্রেণি গড় ও উপবৃত্তি",
        "Shifts, boys/girls, class avg & stipends"
    ),
    CLASS_SUBJECT_ANALYTICS(
        "class_subject_analytics",
        "শ্রেণিভিত্তিক বিষয় বিশ্লেষণ",
        "Class Subject Analytics",
        "৩টি মূল বিষয় / ম্যাক্সিমাইজে সব বিষয়",
        "3 core subjects compact / all maximized"
    ),
    RADAR_PROFILE_SYNC(
        "radar_profile_sync",
        "৫-অক্ষ রাডার ও প্রোফাইল সিঙ্ক",
        "5-Axis Radar & 360° Profile",
        "সিঙ্কড রাডার, নম্বর, আগ্রহ ও মন্তব্য",
        "Synced radar, marks, interests & notes"
    ),
    MERIT_ATTENTION_SPLIT(
        "merit_attention_split",
        "সেরা ও মনোযোগ প্রয়োজন শিক্ষার্থী",
        "Merit & Attention Split",
        "সেরা (#১ উপরে) ও সবচেয়ে জরুরি মনোযোগ",
        "Top (#1 first) & most urgent attention"
    ),
    CO_CURRICULAR_MATRIX(
        "co_curricular_matrix",
        "ডাইনামিক সহশিক্ষাক্রমিক কার্যক্রম",
        "Dynamic Co-Curricular Matrix",
        "১০ মূল কার্যক্রম + ডাইনামিক ট্যাগ (✓/✗)",
        "10 core activities + dynamic tags (✓/✗)"
    ),
    ATTENDANCE_PULSE(
        "attendance_pulse",
        "উপস্থিতি ও অনুপস্থিতি পালস",
        "Attendance Pulse",
        "শ্রেণিভিত্তিক উপস্থিতি ও ঝুঁকিপূর্ণ তালিকা",
        "Class attendance & low-attendance list"
    ),
    TERM_TREND_TRACKER(
        "term_trend_tracker",
        "১ম–৩য় প্রান্তিক প্রবণতা",
        "Term 1–3 Trend Tracker",
        "প্রান্তিক অনুযায়ী অগ্রগতি তুলনা",
        "Progress trend across Term 1, 2 & 3"
    ),
    STIPEND_SCHOLARSHIP_HUB(
        "stipend_scholarship_hub",
        "উপবৃত্তি ও বৃত্তি হাব",
        "Stipend & Scholarship Hub",
        "যোগ্যতা, কাব স্কাউট ও বৃত্তিপ্রাপ্ত তালিকা",
        "Stipend eligibility, Cub & Scholarship"
    ),
    BLOOD_GROUP_DIRECTORY(
        "blood_group_directory",
        "রক্তের গ্রুপ ডিরেক্টরি",
        "Blood Group Directory",
        "জরুরি রক্তের গ্রুপ বিভাজন ও তালিকা",
        "Emergency blood group counts & list"
    ),
    RISK_ALERT_RADAR(
        "risk_alert_radar",
        "ঝুঁকিপূর্ণ শিক্ষার্থী সতর্কতা",
        "Risk Alert Radar",
        "অকৃতকার্য, অনুপস্থিত ও কম হাজিরা",
        "Failures, absents & attendance risks"
    ),
    TALENT_INTEREST_MAP(
        "talent_interest_map",
        "প্রতিভা ও আগ্রহ মানচিত্র",
        "Talent & Interest Map",
        "সব আগ্রহ ও দক্ষতার জনপ্রিয়তা",
        "Breakdown of student talents & interests"
    ),
    TEACHER_STAFF_ROSTER(
        "teacher_staff_roster",
        "শিক্ষক ও কর্মী তালিকা",
        "Teacher & Staff Roster",
        "শ্রেণিশিক্ষক, পদবি ও যোগাযোগ",
        "Class teachers, roles & phone info"
    );

    fun title(isBangla: Boolean): String = if (isBangla) titleBn else titleEn
    fun subtitle(isBangla: Boolean): String = if (isBangla) subtitleBn else subtitleEn

    companion object {
        val DEFAULT_FIVE = listOf(
            SCHOOL_OVERVIEW,
            CLASS_SUBJECT_ANALYTICS,
            RADAR_PROFILE_SYNC,
            MERIT_ATTENTION_SPLIT,
            CO_CURRICULAR_MATRIX
        )

        fun fromKey(raw: String?): CommandWidgetType? =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class SingleStudentWindowType(
    val slotIndex: Int,
    val titleBn: String,
    val titleEn: String
) {
    PROFILE_FAMILY(0, "শিক্ষার্থী প্রোফাইল ও পরিবার", "Profile & Family Info"),
    COCURRICULAR_STRENGTHS(1, "সহশিক্ষা (✓/✗), আগ্রহ ও সবলতা", "Co-Curricular, Interests & Strengths"),
    ATTENDANCE_BREAKDOWN(2, "উপস্থিতি ও অনুপস্থিতি বিশ্লেষণ", "Attendance & Absence Breakdown"),
    TERMS_AND_RADAR(3, "৩-প্রান্তিক ফলাফল ও ৫-অক্ষ রাডার", "3-Term Results & 5-Axis Radar"),
    WEAKNESSES_ACTION_PLAN(4, "দুর্বলতা ও উন্নতির সুপারিশ", "Weaknesses & Improvement Plan");

    fun title(isBangla: Boolean): String = if (isBangla) titleBn else titleEn
}

enum class CustomWindowViewMode {
    LIST,
    BAR_CHART;

    companion object {
        fun fromKey(raw: String?): CustomWindowViewMode =
            if (raw.equals("BAR_CHART", ignoreCase = true)) BAR_CHART else LIST
    }
}

/**
 * User-created filter window persisted locally inside SharedPreferences JSON.
 */
data class CustomWindowDefinition(
    val id: String,
    val title: String,
    val filterClass: String = "",        // "" = All Classes
    val filterSubject: String = "",      // "" = Overall Avg
    val minMarksPct: Int = 0,
    val maxMarksPct: Int = 100,
    val minAttendancePct: Int = 0,
    val maxAttendancePct: Int = 100,
    val bloodGroupFilter: String = "",   // "" = Any
    val stipendOnly: Boolean = false,
    val interestKeyword: String = "",    // "" = Any
    val viewMode: CustomWindowViewMode = CustomWindowViewMode.LIST
)

/**
 * Slot assignment backing each of the 5 Command Center windows:
 * either a built-in widget OR a custom window ID (`custom:<id>`).
 */
data class CommandWindowSlotConfig(
    val slotIndex: Int,
    val widgetType: CommandWidgetType = CommandWidgetType.DEFAULT_FIVE[slotIndex.coerceIn(0, 4)],
    val customWindowId: String? = null
) {
    val isCustom: Boolean get() = !customWindowId.isNullOrBlank()
    val storageToken: String
        get() = if (!customWindowId.isNullOrBlank()) "custom:$customWindowId" else widgetType.key
}

data class ClassOverviewStat(
    val classLevel: String,
    val total: Int,
    val boys: Int,
    val girls: Int,
    val avgScorePct: Int,
    val passRatePct: Int,
    val attendanceAvgPct: Int
)

data class SchoolOverviewMetrics(
    val totalStudents: Int,
    val firstShiftCount: Int,   // Pre-Primary – Class 2
    val secondShiftCount: Int,  // Class 3 – Class 5
    val boysCount: Int,
    val girlsCount: Int,
    val unspecifiedGenderCount: Int,
    val overallAvgScorePct: Int,
    val overallPassRatePct: Int,
    val overallAttendancePct: Int,
    val termAverages: List<Pair<String, Int?>>, // [T1, T2, T3]
    val stipendEligibleCount: Int,
    val stipendDataReadyCount: Int,
    val cubScoutCount: Int,
    val scholarshipCandidateCount: Int,
    val scholarshipAwardedCount: Int,
    val classStats: List<ClassOverviewStat>
)

data class DiscoveredSubjectStat(
    val subjectKey: String,
    val subjectName: String,
    val isCoreThree: Boolean,
    val canonicalOrder: Int,
    val assessedCount: Int,
    val avgPct: Int,
    val continuousAvgPct: Int?,
    val summativeAvgPct: Int?,
    val passRatePct: Int,
    val highestPct: Int,
    val lowestPct: Int,
    val failCount: Int,
    val absCount: Int
)

data class ClassSubjectAnalyticsData(
    val classScope: String,
    val allSubjects: List<DiscoveredSubjectStat>,
    val compactCoreThree: List<DiscoveredSubjectStat>
)

data class MeritAttentionEntry(
    val rank: Int,
    val student: StudentRecord,
    val profile: StudentCoachingProfile,
    val primaryScorePct: Int,
    val weakSubjectsSummary: String,
    val dynamicWeaknesses: List<String>,
    val urgencyScore: Int
)

data class MeritAttentionSplitData(
    val topAllDesc: List<MeritAttentionEntry>,
    val attentionAllUrgentFirst: List<MeritAttentionEntry>
)

data class CoreCoCurricularActivity(
    val id: String,
    val labelBn: String,
    val labelEn: String,
    val matchTokens: List<String>
) {
    fun label(isBangla: Boolean): String = if (isBangla) labelBn else labelEn
}

data class CoCurricularActivityRow(
    val id: String,
    val labelBn: String,
    val labelEn: String,
    val isCoreActivity: Boolean,
    val activeCount: Int,
    val inactiveCount: Int,
    val category: String // "ACTIVITY", "INTEREST", "STRENGTH", "WEAKNESS"
)

data class StudentCoCurricularCheck(
    val id: String,
    val labelBn: String,
    val labelEn: String,
    val isActive: Boolean,
    val isCoreActivity: Boolean,
    val detailText: String = ""
)

data class CustomWindowMatchRow(
    val student: StudentRecord,
    val scorePct: Int,
    val attendancePct: Int,
    val subtitle: String
)

object CommandCenterCatalog {

    val FIRST_SHIFT_CLASSES = setOf("Pre-Primary", "Class 1", "Class 2")
    val SECOND_SHIFT_CLASSES = setOf("Class 3", "Class 4", "Class 5")

    /**
     * All 10 mandatory core primary school co-curricular activities required in the Command Center.
     */
    val TEN_CORE_ACTIVITIES = listOf(
        CoreCoCurricularActivity(
            id = "cub_scout",
            labelBn = "কাব স্কাউট",
            labelEn = "Cub Scout",
            matchTokens = listOf("cub_scout", "cub scout", "cub", "scout", "কাব স্কাউট", "কাব", "স্কাউট", "ষষ্ঠক")
        ),
        CoreCoCurricularActivity(
            id = "little_doctor",
            labelBn = "ক্ষুদে ডাক্তার দল",
            labelEn = "Little Doctor Team",
            matchTokens = listOf("little_doctor", "little doctor", "doctor", "ক্ষুদে ডাক্তার", "খুদে ডাক্তার", "ডাক্তার")
        ),
        CoreCoCurricularActivity(
            id = "student_council",
            labelBn = "স্টুডেন্ট কাউন্সিল",
            labelEn = "Student Council",
            matchTokens = listOf("student_council", "student council", "council", "leadership", "স্টুডেন্ট কাউন্সিল", "কাউন্সিল", "দলনেতা", "নেতৃত্ব")
        ),
        CoreCoCurricularActivity(
            id = "yellow_bird",
            labelBn = "হলদে পাখি",
            labelEn = "Yellow Bird (Holde Pakhi)",
            matchTokens = listOf("yellow_bird", "yellow bird", "holde pakhi", "girl guide", "হলদে পাখি", "গার্ল গাইড")
        ),
        CoreCoCurricularActivity(
            id = "sports",
            labelBn = "ক্রীড়া ও খেলাধুলা",
            labelEn = "Sports & Athletics",
            matchTokens = listOf("sports", "sport", "athletics", "football", "cricket", "ক্রীড়া", "ক্রীড়া", "খেলাধুলা", "ফুটবল", "ক্রিকেট")
        ),
        CoreCoCurricularActivity(
            id = "music_dance_recitation",
            labelBn = "সংগীত, নৃত্য ও আবৃত্তি",
            labelEn = "Music, Dance & Recitation",
            matchTokens = listOf("singing", "music", "dance", "recitation", "সংগীত", "গান", "নৃত্য", "নাচ", "আবৃত্তি")
        ),
        CoreCoCurricularActivity(
            id = "drawing_handwriting",
            labelBn = "চিত্রাঙ্কন ও হাতের লেখা",
            labelEn = "Drawing & Handwriting",
            matchTokens = listOf("drawing", "handwriting", "art", "craft_tlm", "চিত্রাঙ্কন", "ছবি আঁকা", "আঁকা", "হাতের লেখা", "চারু")
        ),
        CoreCoCurricularActivity(
            id = "debate_speaking",
            labelBn = "বিতর্ক ও উপস্থিত বক্তৃতা",
            labelEn = "Debate & Speaking",
            matchTokens = listOf("debate", "speaking", "storytelling", "বিতর্ক", "বক্তৃতা", "উপস্থিত বক্তৃতা", "গল্প বলা", "উপস্থাপনা")
        ),
        CoreCoCurricularActivity(
            id = "science_math_olympiad",
            labelBn = "বিজ্ঞান মেলা ও গণিত অলিম্পিয়াড",
            labelEn = "Science Fair & Math Olympiad",
            matchTokens = listOf("science", "math", "olympiad", "digital_content", "বিজ্ঞান মেলা", "গণিত অলিম্পিয়াড", "অলিম্পিয়াড", "বিজ্ঞান", "ডিজিটাল")
        ),
        CoreCoCurricularActivity(
            id = "tree_plantation_clean",
            labelBn = "বৃক্ষরোপণ ও পরিচ্ছন্নতা ব্রিগেড",
            labelEn = "Tree Plantation & Cleanliness Brigade",
            matchTokens = listOf("gardening", "tree", "plantation", "clean", "brigade", "বৃক্ষরোপণ", "পরিচ্ছন্নতা", "বাগান", "পরিবেশ")
        )
    )

    fun defaultSlotConfigs(): List<CommandWindowSlotConfig> =
        CommandWidgetType.DEFAULT_FIVE.mapIndexed { idx, w ->
            CommandWindowSlotConfig(slotIndex = idx, widgetType = w)
        }
}

object CommandCenterAnalytics {

    fun isBoy(student: StudentRecord): Boolean {
        val g = student.customValue("cf_govt_gender").trim().lowercase()
        if (g.isBlank()) return false
        return g.contains("boy") || g.contains("male") && !g.contains("female") ||
            g.contains("ছেলে") || g.contains("বালক") || g.contains("পুরুষ")
    }

    fun isGirl(student: StudentRecord): Boolean {
        val g = student.customValue("cf_govt_gender").trim().lowercase()
        if (g.isBlank()) return false
        return g.contains("girl") || g.contains("female") ||
            g.contains("মেয়ে") || g.contains("মেয়ে") || g.contains("বালিকা") || g.contains("নারী")
    }

    fun isFirstShiftClass(classLevel: String): Boolean {
        val clean = classLevel.trim()
        return CommandCenterCatalog.FIRST_SHIFT_CLASSES.any { it.equals(clean, ignoreCase = true) }
    }

    fun isSecondShiftClass(classLevel: String): Boolean {
        val clean = classLevel.trim()
        return CommandCenterCatalog.SECOND_SHIFT_CLASSES.any { it.equals(clean, ignoreCase = true) }
    }

    fun extractDynamicWeaknesses(
        student: StudentRecord,
        profile: StudentCoachingProfile
    ): List<String> = buildList {
        val rawCustom = student.customValue("cf_govt_weaknesses").trim()
        if (rawCustom.isNotBlank()) {
            rawCustom.split(',', ';', '\n')
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .forEach { add(it) }
        }
        student.sectorNotes.forEach { (key, value) ->
            val lowKey = key.lowercase()
            if ((lowKey.contains("weak") || lowKey.contains("gap") || lowKey.contains("issue") ||
                    lowKey.contains("দুর্বল")) && value.isNotBlank()
            ) {
                add(value.trim())
            }
        }
        profile.weakSubjects.forEach { ws ->
            add("${ws.subjectName} (${ws.avgPct}%)")
        }
    }.distinct()

    fun extractDynamicStrengths(
        student: StudentRecord,
        profile: StudentCoachingProfile
    ): List<String> = buildList {
        profile.skilledTalents.forEach { add(CoCurricularCatalog.displayLabel(it, isBangla = true)) }
        profile.strongSubjects.forEach { add("${it.subjectName} (${it.avgPct}%)") }
        student.sectorNotes.forEach { (key, value) ->
            val lowKey = key.lowercase()
            if ((lowKey.contains("strength") || lowKey.contains("সবল") || lowKey.contains("দক্ষ")) && value.isNotBlank()) {
                add(value.trim())
            }
        }
    }.distinct()

    fun extractImprovementNotes(student: StudentRecord): List<String> = buildList {
        val direct = student.customValue("cf_govt_improvement_notes").trim()
        if (direct.isNotBlank()) add(direct)
        val overview = student.overviewComment().trim()
        if (overview.isNotBlank()) add(overview)
        student.sectorNotes.forEach { (key, value) ->
            if (value.isBlank() || key == StudentRecord.OVERVIEW_COMMENT_KEY) return@forEach
            if (key.startsWith("govt_")) return@forEach
            val cleaned = if (key.startsWith("obs_")) value.substringAfter("|", value).trim() else value.trim()
            if (cleaned.isNotBlank()) add(cleaned)
        }
    }.distinct()

    fun computeSchoolOverview(
        students: List<StudentRecord>,
        profilesById: Map<String, StudentCoachingProfile>,
        examConfigs: List<ExamTermConfig>,
        attendanceLogs: List<AttendanceLog>,
        year: Int
    ): SchoolOverviewMetrics {
        if (students.isEmpty()) {
            return SchoolOverviewMetrics(
                totalStudents = 0,
                firstShiftCount = 0,
                secondShiftCount = 0,
                boysCount = 0,
                girlsCount = 0,
                unspecifiedGenderCount = 0,
                overallAvgScorePct = 0,
                overallPassRatePct = 0,
                overallAttendancePct = 0,
                termAverages = listOf("T1" to null, "T2" to null, "T3" to null),
                stipendEligibleCount = 0,
                stipendDataReadyCount = 0,
                cubScoutCount = 0,
                scholarshipCandidateCount = 0,
                scholarshipAwardedCount = 0,
                classStats = emptyList()
            )
        }

        val normalizedExams = ExamDefaults.ensureThreeExams(examConfigs)
        val firstShift = students.count { isFirstShiftClass(it.classLevel) }
        val secondShift = students.count { isSecondShiftClass(it.classLevel) }
        val boys = students.count { isBoy(it) }
        val girls = students.count { isGirl(it) }
        val unspecified = (students.size - boys - girls).coerceAtLeast(0)

        val profiles = students.mapNotNull { profilesById[it.id] }
        val avgScores = profiles.mapNotNull { it.examAvgPct ?: it.overallPct.takeIf { p -> p > 0 } }
        val overallAvg = if (avgScores.isEmpty()) 0 else avgScores.average().roundToInt().coerceIn(0, 100)
        val assessedProfiles = profiles.filter { it.examAvgPct != null || it.totalFailures > 0 }
        val passedProfiles = assessedProfiles.count { it.totalFailures == 0 }
        val passRate = if (assessedProfiles.isEmpty()) 0 else {
            ((passedProfiles * 100.0) / assessedProfiles.size).roundToInt().coerceIn(0, 100)
        }
        val attProfiles = profiles.filter { it.student.totalSchoolDays > 0L }
        val overallAtt = if (attProfiles.isEmpty()) 0 else attProfiles.map { it.attendancePct }.average().roundToInt().coerceIn(0, 100)

        val termAvgs = normalizedExams.mapIndexed { idx, exam ->
            val vals = profiles.mapNotNull { it.termPercentages.getOrNull(idx) }
            val label = exam.title.ifBlank { "Term ${idx + 1}" }
            label to if (vals.isEmpty()) null else vals.average().roundToInt().coerceIn(0, 100)
        }

        val stipendEligible = students.count { stu ->
            val att = stu.attendancePercentage()
            val hasMfs = stu.customValue("cf_govt_mfs_number").isNotBlank()
            (stu.totalSchoolDays == 0L || att >= 85) && hasMfs
        }
        val stipendReady = students.count { stu ->
            stu.customValue("cf_govt_brn").isNotBlank() &&
                stu.customValue("cf_govt_mfs_number").isNotBlank() &&
                stu.customValue("cf_govt_father_nid").isNotBlank() &&
                stu.customValue("cf_govt_mother_nid").isNotBlank()
        }
        val cubCount = students.count { stu ->
            stu.customValue("cf_govt_cub_pack").isNotBlank() ||
                "cub_scout" in stu.skilledTalents() ||
                "cub_scout" in stu.interestedTalents()
        }
        val scholarCand = students.count { stu ->
            stu.scholarshipCandidateOverride(year) == true ||
                (stu.classLevel == "Class 5" && (profilesById[stu.id]?.examAvgPct ?: 0) >= 80)
        }
        val scholarAwarded = students.count { it.isScholarshipSelected(year) }

        val classStats = ClassLevels.ALL.mapNotNull { cls ->
            val group = students.filter { it.classLevel == cls }
            if (group.isEmpty()) return@mapNotNull null
            val gProfiles = group.mapNotNull { profilesById[it.id] }
            val gScores = gProfiles.mapNotNull { it.examAvgPct ?: it.overallPct.takeIf { p -> p > 0 } }
            val gAvg = if (gScores.isEmpty()) 0 else gScores.average().roundToInt().coerceIn(0, 100)
            val gAssessed = gProfiles.filter { it.examAvgPct != null || it.totalFailures > 0 }
            val gPass = if (gAssessed.isEmpty()) 0 else {
                ((gAssessed.count { it.totalFailures == 0 } * 100.0) / gAssessed.size).roundToInt().coerceIn(0, 100)
            }
            val gAttList = gProfiles.filter { it.student.totalSchoolDays > 0L }.map { it.attendancePct }
            val gAtt = if (gAttList.isEmpty()) 0 else gAttList.average().roundToInt().coerceIn(0, 100)
            ClassOverviewStat(
                classLevel = cls,
                total = group.size,
                boys = group.count { isBoy(it) },
                girls = group.count { isGirl(it) },
                avgScorePct = gAvg,
                passRatePct = gPass,
                attendanceAvgPct = gAtt
            )
        }

        // Extra safety: ignore unused attendanceLogs reference cleanly while remaining ready for monthly breakdowns
        val _hasLogs = attendanceLogs.isNotEmpty()
        return SchoolOverviewMetrics(
            totalStudents = students.size,
            firstShiftCount = firstShift,
            secondShiftCount = secondShift,
            boysCount = boys,
            girlsCount = girls,
            unspecifiedGenderCount = unspecified,
            overallAvgScorePct = overallAvg,
            overallPassRatePct = passRate,
            overallAttendancePct = overallAtt,
            termAverages = termAvgs,
            stipendEligibleCount = if (_hasLogs) stipendEligible else stipendEligible,
            stipendDataReadyCount = stipendReady,
            cubScoutCount = cubCount,
            scholarshipCandidateCount = scholarCand,
            scholarshipAwardedCount = scholarAwarded,
            classStats = classStats
        )
    }

    /**
     * Dynamically discovers ALL evaluated subjects from Firestore for [selectedClass]
     * (empty/blank = whole school). Compact grid strictly surfaces ONLY the 3 core subjects
     * (বাংলা, English, প্রাথমিক গণিত); maximized spotlight shows ALL discovered subjects.
     */
    fun computeClassSubjectAnalytics(
        students: List<StudentRecord>,
        profilesById: Map<String, StudentCoachingProfile>,
        selectedClass: String?
    ): ClassSubjectAnalyticsData {
        val scoped = if (selectedClass.isNullOrBlank()) students else students.filter { it.classLevel == selectedClass }
        val grouped = LinkedHashMap<String, MutableList<SubjectCoachMetric>>()
        val canonicalNameByKey = HashMap<String, String>()

        scoped.forEach { stu ->
            val prof = profilesById[stu.id] ?: return@forEach
            prof.subjectMetrics.forEach { m ->
                val cleanName = m.subjectName.trim()
                if (cleanName.isBlank()) return@forEach
                val normKey = cleanName.lowercase()
                canonicalNameByKey.putIfAbsent(normKey, cleanName)
                grouped.getOrPut(normKey) { mutableListOf() }.add(m)
            }
        }

        val allStats = grouped.entries.mapNotNull { (normKey, metrics) ->
            val assessed = metrics.filter { it.avgPct > 0 || it.failCount > 0 || it.absCount > 0 }
            if (assessed.isEmpty()) return@mapNotNull null
            val displayName = canonicalNameByKey[normKey] ?: normKey
            val priority = SubjectPriorityClassifier.classify(displayName)
            val pcts = assessed.filter { it.avgPct > 0 || it.failCount > 0 }.map { it.avgPct }
            val avg = if (pcts.isEmpty()) 0 else pcts.average().roundToInt().coerceIn(0, 100)
            val cVals = assessed.mapNotNull { it.continuousPct }
            val sVals = assessed.mapNotNull { it.summativePct }
            val fails = assessed.count { it.failCount > 0 }
            val absents = assessed.count { it.absCount > 0 }
            val passRate = (((assessed.size - fails).coerceAtLeast(0) * 100.0) / assessed.size.coerceAtLeast(1))
                .roundToInt().coerceIn(0, 100)
            DiscoveredSubjectStat(
                subjectKey = normKey,
                subjectName = displayName,
                isCoreThree = priority.tier == SubjectPriorityTier.CATEGORY_A_PLUS,
                canonicalOrder = priority.canonicalOrder,
                assessedCount = assessed.size,
                avgPct = avg,
                continuousAvgPct = if (cVals.isEmpty()) null else cVals.average().roundToInt().coerceIn(0, 100),
                summativeAvgPct = if (sVals.isEmpty()) null else sVals.average().roundToInt().coerceIn(0, 100),
                passRatePct = passRate,
                highestPct = pcts.maxOrNull() ?: 0,
                lowestPct = pcts.minOrNull() ?: 0,
                failCount = fails,
                absCount = absents
            )
        }.sortedWith(
            compareByDescending<DiscoveredSubjectStat> { it.isCoreThree }
                .thenBy { it.canonicalOrder }
                .thenBy { it.subjectName.lowercase() }
        )

        val coreThree = allStats
            .filter { it.isCoreThree }
            .sortedBy { it.canonicalOrder }
            .take(3)
            .ifEmpty { allStats.take(3) }

        return ClassSubjectAnalyticsData(
            classScope = selectedClass?.takeIf { it.isNotBlank() } ?: "All Classes",
            allSubjects = allStats,
            compactCoreThree = coreThree
        )
    }

    /**
     * Left column: Top Performers (#1 highest score at top).
     * Right column: Needs Attention (LOWEST-scoring / MOST URGENT students at top).
     */
    fun computeMeritAndAttention(
        students: List<StudentRecord>,
        profilesById: Map<String, StudentCoachingProfile>,
        selectedClass: String?
    ): MeritAttentionSplitData {
        val scoped = if (selectedClass.isNullOrBlank()) students else students.filter { it.classLevel == selectedClass }
        val entries = scoped.mapNotNull { stu ->
            val prof = profilesById[stu.id] ?: return@mapNotNull null
            val primaryScore = prof.examAvgPct ?: prof.overallPct
            val dynWeak = extractDynamicWeaknesses(stu, prof)
            val weakSubSummary = prof.weakSubjects.take(3).joinToString(", ") { "${it.subjectName} ${it.avgPct}%" }
            val urgency = (100 - primaryScore) +
                (prof.totalFailures * 25) +
                (prof.totalAbsents * 18) +
                (if (stu.totalSchoolDays > 0 && prof.attendancePct < 75) 20 else 0) +
                (if (dynWeak.isNotEmpty()) 8 else 0)
            Triple(stu, prof, Triple(primaryScore, weakSubSummary, dynWeak to urgency))
        }

        val topSorted = entries
            .filter { (it.second.examAvgPct != null || it.second.overallPct > 0) && it.second.totalFailures == 0 }
            .sortedWith(
                compareByDescending<Triple<StudentRecord, StudentCoachingProfile, Triple<Int, String, Pair<List<String>, Int>>>> { it.third.first }
                    .thenByDescending { it.second.attendancePct }
                    .thenByDescending { it.second.consistencyScore }
            )
            .mapIndexed { idx, (stu, prof, pack) ->
                MeritAttentionEntry(
                    rank = idx + 1,
                    student = stu,
                    profile = prof,
                    primaryScorePct = pack.first,
                    weakSubjectsSummary = pack.second,
                    dynamicWeaknesses = pack.third.first,
                    urgencyScore = pack.third.second
                )
            }

        // Needs Attention: lowest-scoring / most urgent students strictly at the top!
        val attentionSorted = entries
            .filter { (_, prof, pack) ->
                val score = pack.first
                prof.formTier == FormBadgeTier.AT_RISK ||
                    prof.formTier == FormBadgeTier.WATCH ||
                    prof.totalFailures > 0 ||
                    prof.totalAbsents > 0 ||
                    (score in 1..59) ||
                    pack.third.first.isNotEmpty()
            }
            .sortedWith(
                compareByDescending<Triple<StudentRecord, StudentCoachingProfile, Triple<Int, String, Pair<List<String>, Int>>>> { it.third.third.second }
                    .thenBy { it.third.first }
                    .thenBy { it.second.attendancePct }
            )
            .mapIndexed { idx, (stu, prof, pack) ->
                MeritAttentionEntry(
                    rank = idx + 1,
                    student = stu,
                    profile = prof,
                    primaryScorePct = pack.first,
                    weakSubjectsSummary = pack.second,
                    dynamicWeaknesses = pack.third.first,
                    urgencyScore = pack.third.second
                )
            }

        return MeritAttentionSplitData(
            topAllDesc = topSorted,
            attentionAllUrgentFirst = attentionSorted
        )
    }

    private fun studentMatchesTokens(student: StudentRecord, tokens: List<String>): Boolean {
        val haystack = buildList {
            addAll(student.skilledTalents().map { it.lowercase() })
            addAll(student.interestedTalents().map { it.lowercase() })
            addAll(student.customTalents().map { it.lowercase() })
            student.customValues["cf_govt_cub_pack"]?.takeIf { it.isNotBlank() }?.let { add(it.lowercase()) }
            student.customValues["cf_govt_co_curricular"]?.takeIf { it.isNotBlank() }?.let { add(it.lowercase()) }
        }
        if (haystack.isEmpty()) return false
        return tokens.any { token ->
            val lowTok = token.lowercase()
            haystack.any { item -> item == lowTok || item.contains(lowTok) }
        }
    }

    fun evaluateStudentCoCurricularChecks(
        student: StudentRecord,
        profile: StudentCoachingProfile?,
        allStudents: List<StudentRecord>
    ): List<StudentCoCurricularCheck> {
        val coreChecks = CommandCenterCatalog.TEN_CORE_ACTIVITIES.map { core ->
            val active = studentMatchesTokens(student, core.matchTokens) ||
                (core.id == "cub_scout" && student.customValue("cf_govt_cub_pack").isNotBlank())
            val detail = if (core.id == "cub_scout") student.customValue("cf_govt_cub_pack").trim() else ""
            StudentCoCurricularCheck(
                id = core.id,
                labelBn = core.labelBn,
                labelEn = core.labelEn,
                isActive = active,
                isCoreActivity = true,
                detailText = detail
            )
        }

        // Dynamically discover extra custom tags/interests/activities stored across Firestore
        val coreTokenSet = CommandCenterCatalog.TEN_CORE_ACTIVITIES.flatMap { it.matchTokens }.map { it.lowercase() }.toSet()
        val dynamicTags = LinkedHashSet<String>()
        allStudents.forEach { stu ->
            (stu.customTalents() + stu.skilledTalents() + stu.interestedTalents()).forEach { tag ->
                val clean = tag.trim()
                val low = clean.lowercase()
                if (clean.isNotBlank() && low !in coreTokenSet &&
                    coreTokenSet.none { low.contains(it) || it.contains(low) }
                ) {
                    dynamicTags += clean
                }
            }
        }
        val stuAllTagsLower = (student.customTalents() + student.skilledTalents() + student.interestedTalents())
            .map { it.trim().lowercase() }.toSet()

        val dynamicChecks = dynamicTags.take(14).map { tag ->
            StudentCoCurricularCheck(
                id = "dyn_$tag",
                labelBn = CoCurricularCatalog.displayLabel(tag, isBangla = true),
                labelEn = CoCurricularCatalog.displayLabel(tag, isBangla = false),
                isActive = tag.lowercase() in stuAllTagsLower,
                isCoreActivity = false
            )
        }

        // Also surface student's profile weaknesses/strengths as checked insights
        val extraStrengths = if (profile != null) {
            extractDynamicStrengths(student, profile).take(2).map { s ->
                StudentCoCurricularCheck("str_$s", "সবলতা: $s", "Strength: $s", isActive = true, isCoreActivity = false)
            }
        } else emptyList()

        return coreChecks + dynamicChecks + extraStrengths
    }

    fun computeSchoolCoCurricularMatrix(
        students: List<StudentRecord>,
        selectedClass: String?
    ): List<CoCurricularActivityRow> {
        val scoped = if (selectedClass.isNullOrBlank()) students else students.filter { it.classLevel == selectedClass }
        val coreRows = CommandCenterCatalog.TEN_CORE_ACTIVITIES.map { core ->
            val active = scoped.count { stu ->
                studentMatchesTokens(stu, core.matchTokens) ||
                    (core.id == "cub_scout" && stu.customValue("cf_govt_cub_pack").isNotBlank())
            }
            CoCurricularActivityRow(
                id = core.id,
                labelBn = core.labelBn,
                labelEn = core.labelEn,
                isCoreActivity = true,
                activeCount = active,
                inactiveCount = (scoped.size - active).coerceAtLeast(0),
                category = "ACTIVITY"
            )
        }

        val coreTokens = CommandCenterCatalog.TEN_CORE_ACTIVITIES.flatMap { it.matchTokens }.map { it.lowercase() }.toSet()
        val dynCounter = LinkedHashMap<String, Int>()
        val weaknessCounter = LinkedHashMap<String, Int>()
        scoped.forEach { stu ->
            val tags = (stu.customTalents() + stu.skilledTalents() + stu.interestedTalents()).distinct()
            tags.forEach { raw ->
                val clean = raw.trim()
                val low = clean.lowercase()
                if (clean.isNotBlank() && low !in coreTokens && coreTokens.none { low.contains(it) }) {
                    dynCounter[clean] = (dynCounter[clean] ?: 0) + 1
                }
            }
            stu.customValue("cf_govt_weaknesses")
                .split(',', ';', '\n')
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .forEach { w -> weaknessCounter[w] = (weaknessCounter[w] ?: 0) + 1 }
        }

        val dynamicRows = dynCounter.entries
            .sortedByDescending { it.value }
            .take(10)
            .map { (tag, count) ->
                CoCurricularActivityRow(
                    id = "dyn_$tag",
                    labelBn = CoCurricularCatalog.displayLabel(tag, isBangla = true),
                    labelEn = CoCurricularCatalog.displayLabel(tag, isBangla = false),
                    isCoreActivity = false,
                    activeCount = count,
                    inactiveCount = (scoped.size - count).coerceAtLeast(0),
                    category = "INTEREST"
                )
            }

        val weaknessRows = weaknessCounter.entries
            .sortedByDescending { it.value }
            .take(6)
            .map { (w, count) ->
                CoCurricularActivityRow(
                    id = "weak_$w",
                    labelBn = "দুর্বলতা: $w",
                    labelEn = "Weakness: $w",
                    isCoreActivity = false,
                    activeCount = count,
                    inactiveCount = (scoped.size - count).coerceAtLeast(0),
                    category = "WEAKNESS"
                )
            }

        return coreRows + dynamicRows + weaknessRows
    }

    fun filterStudentsForCustomWindow(
        def: CustomWindowDefinition,
        students: List<StudentRecord>,
        profilesById: Map<String, StudentCoachingProfile>
    ): List<CustomWindowMatchRow> {
        val kw = def.interestKeyword.trim().lowercase()
        return students.mapNotNull { stu ->
            if (def.filterClass.isNotBlank() && !stu.classLevel.equals(def.filterClass, ignoreCase = true)) {
                return@mapNotNull null
            }
            if (def.bloodGroupFilter.isNotBlank()) {
                val bg = stu.customValue("cf_govt_blood_group").trim()
                if (!bg.equals(def.bloodGroupFilter.trim(), ignoreCase = true)) return@mapNotNull null
            }
            if (def.stipendOnly) {
                val hasMfs = stu.customValue("cf_govt_mfs_number").isNotBlank()
                if (!hasMfs) return@mapNotNull null
            }
            val prof = profilesById[stu.id]
            val attPct = if (stu.totalSchoolDays > 0L) stu.attendancePercentage() else 0
            if (attPct !in def.minAttendancePct..def.maxAttendancePct) return@mapNotNull null

            val scorePct = if (def.filterSubject.isNotBlank()) {
                val matchSub = prof?.subjectMetrics?.firstOrNull {
                    it.subjectName.equals(def.filterSubject, ignoreCase = true) ||
                        it.subjectName.contains(def.filterSubject, ignoreCase = true)
                } ?: return@mapNotNull null
                matchSub.avgPct
            } else {
                prof?.examAvgPct ?: prof?.overallPct ?: 0
            }
            if (scorePct !in def.minMarksPct..def.maxMarksPct) return@mapNotNull null

            if (kw.isNotBlank()) {
                val blob = buildString {
                    append(stu.skilledTalents().joinToString(" ") { CoCurricularCatalog.displayLabel(it, true) })
                    append(" ")
                    append(stu.interestedTalents().joinToString(" ") { CoCurricularCatalog.displayLabel(it, true) })
                    append(" ")
                    append(stu.customTalents().joinToString(" "))
                    append(" ")
                    append(stu.customValue("cf_govt_weaknesses"))
                    append(" ")
                    append(stu.customValue("cf_govt_cub_pack"))
                }.lowercase()
                if (!blob.contains(kw)) return@mapNotNull null
            }

            CustomWindowMatchRow(
                student = stu,
                scorePct = scorePct,
                attendancePct = attPct,
                subtitle = "${stu.classLevel} • Roll ${stu.rollNumber.ifBlank { "—" }}"
            )
        }.sortedByDescending { it.scorePct }
    }
}

object CommandCenterPreferencesCodec {

    private fun enc(raw: String): String = java.net.URLEncoder.encode(raw, "UTF-8")
    private fun dec(raw: String): String = java.net.URLDecoder.decode(raw, "UTF-8")

    fun encodeCustomWindows(list: List<CustomWindowDefinition>): String = runCatching {
        list.joinToString("\n") { d ->
            listOf(
                enc(d.id),
                enc(d.title),
                enc(d.filterClass),
                enc(d.filterSubject),
                d.minMarksPct.toString(),
                d.maxMarksPct.toString(),
                d.minAttendancePct.toString(),
                d.maxAttendancePct.toString(),
                enc(d.bloodGroupFilter),
                if (d.stipendOnly) "1" else "0",
                enc(d.interestKeyword),
                d.viewMode.name
            ).joinToString("|")
        }
    }.getOrDefault("")

    fun decodeCustomWindows(raw: String): List<CustomWindowDefinition> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            raw.lineSequence()
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .mapNotNull { line ->
                    val p = line.split("|")
                    if (p.size < 12) return@mapNotNull null
                    val id = dec(p[0]).trim()
                    val title = dec(p[1]).trim()
                    if (id.isBlank() || title.isBlank()) return@mapNotNull null
                    CustomWindowDefinition(
                        id = id,
                        title = title,
                        filterClass = dec(p[2]),
                        filterSubject = dec(p[3]),
                        minMarksPct = (p[4].toIntOrNull() ?: 0).coerceIn(0, 100),
                        maxMarksPct = (p[5].toIntOrNull() ?: 100).coerceIn(0, 100),
                        minAttendancePct = (p[6].toIntOrNull() ?: 0).coerceIn(0, 100),
                        maxAttendancePct = (p[7].toIntOrNull() ?: 100).coerceIn(0, 100),
                        bloodGroupFilter = dec(p[8]),
                        stipendOnly = p[9] == "1",
                        interestKeyword = dec(p[10]),
                        viewMode = CustomWindowViewMode.fromKey(p[11])
                    )
                }.toList()
        }.getOrDefault(emptyList())
    }

    fun encodeSlotTokens(slots: List<CommandWindowSlotConfig>): String =
        slots.sortedBy { it.slotIndex }.take(5).joinToString(",") { it.storageToken }

    fun decodeSlotTokens(raw: String): List<CommandWindowSlotConfig> {
        val defaults = CommandCenterCatalog.defaultSlotConfigs()
        if (raw.isBlank()) return defaults
        val tokens = raw.split(",").map { it.trim() }.filter { it.isNotBlank() }
        if (tokens.size < 5) return defaults
        return (0..4).map { idx ->
            val tok = tokens[idx]
            if (tok.startsWith("custom:")) {
                val cId = tok.removePrefix("custom:").trim()
                CommandWindowSlotConfig(
                    slotIndex = idx,
                    widgetType = defaults[idx].widgetType,
                    customWindowId = cId.takeIf { it.isNotBlank() }
                )
            } else {
                CommandWindowSlotConfig(
                    slotIndex = idx,
                    widgetType = CommandWidgetType.fromKey(tok) ?: defaults[idx].widgetType
                )
            }
        }
    }
}
