package com.example.data.model

import androidx.compose.runtime.Immutable
import com.google.firebase.firestore.FieldValue
import java.util.Calendar
import java.util.Locale

// ─────────────────────────── SMART CLASS ROUTINE MODELS ───────────────────────────

@Immutable
data class RoutinePeriodSlot(
    val slotId: String = "",
    val periodNumber: Int = 1,
    val startTime: String = "",
    val endTime: String = "",
    val subjectName: String = "",
    val teacherName: String = "",
    val isBreak: Boolean = false,
    val breakLabelBn: String = "",
    val breakLabelEn: String = ""
) {
    fun effectiveTimeRange(): String = when {
        startTime.isNotBlank() && endTime.isNotBlank() -> "$startTime – $endTime"
        startTime.isNotBlank() -> startTime
        else -> ""
    }

    fun effectiveSubjectOrBreak(isBangla: Boolean): String = if (isBreak) {
        if (isBangla) breakLabelBn.ifBlank { "লাঞ্চ ও নামাজের বিরতি" }
        else breakLabelEn.ifBlank { "Lunch & Prayer Break" }
    } else {
        subjectName.ifBlank { if (isBangla) "নির্ধারিত বিষয়" else "Assigned Subject" }
    }

    fun toMap(): Map<String, Any> = mapOf(
        "slotId" to slotId.take(40),
        "periodNumber" to periodNumber,
        "startTime" to startTime.trim().take(24),
        "endTime" to endTime.trim().take(24),
        "subjectName" to subjectName.trim().take(120),
        "teacherName" to teacherName.trim().take(120),
        "isBreak" to isBreak,
        "breakLabelBn" to breakLabelBn.trim().take(100),
        "breakLabelEn" to breakLabelEn.trim().take(100)
    )
}

@Immutable
data class DayRoutine(
    val dayKey: String = "SUN",
    val periods: List<RoutinePeriodSlot> = emptyList()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "dayKey" to dayKey,
        "periods" to periods.map { it.toMap() }
    )
}

@Immutable
data class SchoolRoutineDoc(
    val id: String = "",
    val schoolId: String = "",
    val classLevel: String = "",
    val shiftLabel: String = "",
    val days: List<DayRoutine> = emptyList(),
    val updatedByName: String = "",
    val appUpdatedAtMs: Long = 0L
) {
    fun dayPeriods(dayKey: String): List<RoutinePeriodSlot> =
        days.firstOrNull { it.dayKey.equals(dayKey, ignoreCase = true) }?.periods.orEmpty()

    fun withDayPeriods(dayKey: String, updatedPeriods: List<RoutinePeriodSlot>): SchoolRoutineDoc {
        val nextDays = if (days.any { it.dayKey.equals(dayKey, ignoreCase = true) }) {
            days.map { if (it.dayKey.equals(dayKey, ignoreCase = true)) it.copy(periods = updatedPeriods) else it }
        } else {
            days + DayRoutine(dayKey = dayKey, periods = updatedPeriods)
        }
        return copy(days = nextDays)
    }

    fun toWriteMap(targetSchoolId: String, actorName: String, includeCreatedAt: Boolean = false): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "schoolId" to targetSchoolId.take(32),
            "classLevel" to classLevel.trim().take(50),
            "shiftLabel" to shiftLabel.trim().take(80),
            "days" to days.map { it.toMap() },
            "updatedByName" to actorName.trim().take(120),
            "appUpdatedAtMs" to System.currentTimeMillis(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }
}

data class TeacherScheduledClassItem(
    val dayKey: String,
    val isToday: Boolean,
    val isTomorrow: Boolean,
    val classLevel: String,
    val shiftLabel: String,
    val slot: RoutinePeriodSlot
)

object SmartRoutineDefaults {
    val WEEK_DAYS: List<Triple<String, String, String>> = listOf(
        Triple("SUN", "রবিবার", "Sunday"),
        Triple("MON", "সোমবার", "Monday"),
        Triple("TUE", "মঙ্গলবার", "Tuesday"),
        Triple("WED", "বুধবার", "Wednesday"),
        Triple("THU", "বৃহস্পতিবার", "Thursday")
    )

    fun dayLabel(dayKey: String, isBangla: Boolean): String {
        val match = WEEK_DAYS.firstOrNull { it.first.equals(dayKey, ignoreCase = true) } ?: return dayKey
        return if (isBangla) match.second else match.third
    }

    fun docIdForClass(classLevel: String): String =
        "routine_" + classLevel.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_")

    fun todayAndTomorrowDayKeys(calendar: Calendar = Calendar.getInstance()): Pair<String, String> {
        fun mapCalDay(dow: Int): String = when (dow) {
            Calendar.SUNDAY -> "SUN"
            Calendar.MONDAY -> "MON"
            Calendar.TUESDAY -> "TUE"
            Calendar.WEDNESDAY -> "WED"
            Calendar.THURSDAY -> "THU"
            Calendar.FRIDAY -> "FRI"
            Calendar.SATURDAY -> "SAT"
            else -> "SUN"
        }
        val today = mapCalDay(calendar.get(Calendar.DAY_OF_WEEK))
        val tomorrowCal = (calendar.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        val tomorrow = mapCalDay(tomorrowCal.get(Calendar.DAY_OF_WEEK))
        return today to tomorrow
    }

    fun defaultDaysForClass(classLevel: String): List<DayRoutine> {
        val clean = classLevel.trim()
        return when {
            clean.equals("Pre-Primary", ignoreCase = true) -> {
                WEEK_DAYS.map { (dayKey, _, _) ->
                    DayRoutine(
                        dayKey = dayKey,
                        periods = listOf(
                            RoutinePeriodSlot(
                                slotId = "pp_${dayKey}_1",
                                periodNumber = 1,
                                startTime = "9:30 AM",
                                endTime = "12:00 PM",
                                subjectName = "প্রাক-প্রাথমিক ধারাবাহিক কার্যক্রম",
                                teacherName = ""
                            )
                        )
                    )
                }
            }
            clean.equals("Class 1", ignoreCase = true) || clean.equals("Class 2", ignoreCase = true) -> {
                val subjectsCycle = if (clean.equals("Class 1", ignoreCase = true)) {
                    listOf("আমার বাংলা বই", "English for Today", "প্রাথমিক গণিত", "স্বাস্থ্য ও শিল্পকলা")
                } else {
                    listOf("আমার বাংলা বই", "English for Today", "প্রাথমিক গণিত", "ধর্ম ও নৈতিক শিক্ষা")
                }
                val timings = listOf(
                    "9:00 AM" to "9:40 AM",
                    "9:40 AM" to "10:20 AM",
                    "10:20 AM" to "11:00 AM",
                    "11:00 AM" to "11:45 AM"
                )
                WEEK_DAYS.mapIndexed { dIdx, (dayKey, _, _) ->
                    val slots = timings.mapIndexed { pIdx, (start, end) ->
                        RoutinePeriodSlot(
                            slotId = "${docIdForClass(clean)}_${dayKey}_${pIdx + 1}",
                            periodNumber = pIdx + 1,
                            startTime = start,
                            endTime = end,
                            subjectName = subjectsCycle[(pIdx + dIdx) % subjectsCycle.size],
                            teacherName = ""
                        )
                    }
                    DayRoutine(dayKey = dayKey, periods = slots)
                }
            }
            else -> {
                // Class 3, 4, 5 (2nd Shift): 12:10 PM - 1:25 PM (2 periods), 1:25 PM - 2:05 PM Break, 2:05 PM - 4:15 PM (3 periods)
                val coreSubjects = listOf(
                    "বাংলা",
                    "English",
                    "গণিত",
                    "প্রাথমিক বিজ্ঞান",
                    "বাংলাদেশ ও বিশ্বপরিচয়"
                )
                WEEK_DAYS.mapIndexed { dIdx, (dayKey, _, _) ->
                    val subFor = { offset: Int -> coreSubjects[(dIdx + offset) % coreSubjects.size] }
                    val slots = listOf(
                        RoutinePeriodSlot(
                            slotId = "${docIdForClass(clean)}_${dayKey}_1",
                            periodNumber = 1,
                            startTime = "12:10 PM",
                            endTime = "12:48 PM",
                            subjectName = subFor(0)
                        ),
                        RoutinePeriodSlot(
                            slotId = "${docIdForClass(clean)}_${dayKey}_2",
                            periodNumber = 2,
                            startTime = "12:48 PM",
                            endTime = "1:25 PM",
                            subjectName = subFor(1)
                        ),
                        RoutinePeriodSlot(
                            slotId = "${docIdForClass(clean)}_${dayKey}_break",
                            periodNumber = 0,
                            startTime = "1:25 PM",
                            endTime = "2:05 PM",
                            isBreak = true,
                            breakLabelBn = "লাঞ্চ ও নামাজের বিরতি",
                            breakLabelEn = "Lunch & Prayer Break"
                        ),
                        RoutinePeriodSlot(
                            slotId = "${docIdForClass(clean)}_${dayKey}_3",
                            periodNumber = 3,
                            startTime = "2:05 PM",
                            endTime = "2:48 PM",
                            subjectName = subFor(2)
                        ),
                        RoutinePeriodSlot(
                            slotId = "${docIdForClass(clean)}_${dayKey}_4",
                            periodNumber = 4,
                            startTime = "2:48 PM",
                            endTime = "3:31 PM",
                            subjectName = subFor(3)
                        ),
                        RoutinePeriodSlot(
                            slotId = "${docIdForClass(clean)}_${dayKey}_5",
                            periodNumber = 5,
                            startTime = "3:31 PM",
                            endTime = "4:15 PM",
                            subjectName = subFor(4)
                        )
                    )
                    DayRoutine(dayKey = dayKey, periods = slots)
                }
            }
        }
    }

    fun defaultShiftLabel(classLevel: String, isBangla: Boolean): String = when {
        classLevel.equals("Pre-Primary", ignoreCase = true) ->
            if (isBangla) "প্রাক-প্রাথমিক (সকাল ৯:৩০ – দুপুর ১২:০০)" else "Pre-Primary (9:30 AM – 12:00 PM)"
        classLevel.equals("Class 1", ignoreCase = true) || classLevel.equals("Class 2", ignoreCase = true) ->
            if (isBangla) "১ম শিফট (সকাল ৯:০০ – ১১:৪৫)" else "1st Shift (9:00 AM – 11:45 AM)"
        else ->
            if (isBangla) "২য় শিফট (১২:১০ – ৪:১৫ • ১:২৫–২:০৫ বিরতি)" else "2nd Shift (12:10 PM – 4:15 PM • Lunch 1:25–2:05)"
    }

    fun defaultRoutineForClass(classLevel: String, schoolId: String = ""): SchoolRoutineDoc {
        return SchoolRoutineDoc(
            id = docIdForClass(classLevel),
            schoolId = schoolId,
            classLevel = classLevel,
            shiftLabel = defaultShiftLabel(classLevel, isBangla = true),
            days = defaultDaysForClass(classLevel)
        )
    }

    fun mergedAllClassRoutines(
        savedRoutines: List<SchoolRoutineDoc>,
        schoolId: String
    ): List<SchoolRoutineDoc> {
        val byClass = savedRoutines.associateBy { it.classLevel.trim().lowercase(Locale.ROOT) }
        return ClassLevels.ALL.map { cls ->
            byClass[cls.lowercase(Locale.ROOT)] ?: defaultRoutineForClass(cls, schoolId)
        }
    }

    fun findMyUpcomingClasses(
        routines: List<SchoolRoutineDoc>,
        teacherNames: List<String>,
        calendar: Calendar = Calendar.getInstance()
    ): List<TeacherScheduledClassItem> {
        val (todayKey, tomorrowKey) = todayAndTomorrowDayKeys(calendar)
        val cleanNames = teacherNames.map { it.trim().lowercase(Locale.ROOT) }.filter { it.length >= 2 }
        val results = mutableListOf<TeacherScheduledClassItem>()
        routines.forEach { routine ->
            listOf(todayKey to true, tomorrowKey to false).forEach { (dKey, isTodayFlag) ->
                if (dKey == "FRI" || dKey == "SAT") return@forEach
                routine.dayPeriods(dKey).forEach { slot ->
                    if (slot.isBreak) return@forEach
                    val slotTeacher = slot.teacherName.trim().lowercase(Locale.ROOT)
                    val matchesTeacher = cleanNames.isEmpty() ||
                        (slotTeacher.isNotBlank() && cleanNames.any { name ->
                            slotTeacher.contains(name) || name.contains(slotTeacher)
                        })
                    if (matchesTeacher && slotTeacher.isNotBlank()) {
                        results += TeacherScheduledClassItem(
                            dayKey = dKey,
                            isToday = isTodayFlag,
                            isTomorrow = !isTodayFlag,
                            classLevel = routine.classLevel,
                            shiftLabel = routine.shiftLabel,
                            slot = slot
                        )
                    }
                }
            }
        }
        return results
    }
}

// ─────────────────────────── DIGITAL LESSON PLAN MODELS ───────────────────────────

@Immutable
data class LessonPlanStage(
    val stageKey: String = "PREP",
    val titleBn: String = "",
    val titleEn: String = "",
    val durationMinutes: String = "",
    val teacherActivity: String = "",
    val studentActivity: String = ""
) {
    fun localizedTitle(isBangla: Boolean): String = if (isBangla) titleBn else titleEn

    fun toMap(): Map<String, Any> = mapOf(
        "stageKey" to stageKey,
        "titleBn" to titleBn.take(80),
        "titleEn" to titleEn.take(80),
        "durationMinutes" to durationMinutes.trim().take(20),
        "teacherActivity" to teacherActivity.trim().take(1200),
        "studentActivity" to studentActivity.trim().take(1200)
    )
}

@Immutable
data class LessonPlanRecord(
    val id: String = "",
    val schoolId: String = "",
    val classLevel: String = ClassLevels.ALL.getOrElse(1) { "Class 1" },
    val subjectName: String = "",
    val lessonTitle: String = "",
    val teacherName: String = "",
    val dateText: String = "",
    val durationText: String = "",
    val learningOutcomes: String = "",
    val methodsTechniques: String = "",
    val teachingAids: String = "",
    val stages: List<LessonPlanStage> = defaultEmptyStages(),
    val remedialMinutes: String = "",
    val remedialNotes: String = "",
    val remedialStudentIds: List<String> = emptyList(),
    val remedialStudentNames: List<String> = emptyList(),
    val updatedAtMs: Long = 0L
) {
    fun toWriteMap(targetSchoolId: String, includeCreatedAt: Boolean = false): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "schoolId" to targetSchoolId.take(32),
            "classLevel" to classLevel.trim().take(50),
            "subjectName" to subjectName.trim().take(120),
            "lessonTitle" to lessonTitle.trim().take(200),
            "teacherName" to teacherName.trim().take(120),
            "dateText" to dateText.trim().take(40),
            "durationText" to durationText.trim().take(40),
            "learningOutcomes" to learningOutcomes.trim().take(2000),
            "methodsTechniques" to methodsTechniques.trim().take(1000),
            "teachingAids" to teachingAids.trim().take(1000),
            "stages" to stages.map { it.toMap() },
            "remedialMinutes" to remedialMinutes.trim().take(30),
            "remedialNotes" to remedialNotes.trim().take(1500),
            "remedialStudentIds" to remedialStudentIds.take(100),
            "remedialStudentNames" to remedialStudentNames.take(100),
            "updatedAtMs" to System.currentTimeMillis(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    companion object {
        fun defaultEmptyStages(): List<LessonPlanStage> = listOf(
            LessonPlanStage(
                stageKey = "PREP",
                titleBn = "১. প্রস্তুতি (Preparation)",
                titleEn = "1. Preparation",
                durationMinutes = "০৫ মিনিট",
                teacherActivity = "",
                studentActivity = ""
            ),
            LessonPlanStage(
                stageKey = "PRESENT",
                titleBn = "২. উপস্থাপন (Presentation)",
                titleEn = "2. Presentation",
                durationMinutes = "২৫ মিনিট",
                teacherActivity = "",
                studentActivity = ""
            ),
            LessonPlanStage(
                stageKey = "EVAL",
                titleBn = "৩. মূল্যায়ন (Evaluation)",
                titleEn = "3. Evaluation",
                durationMinutes = "১০ মিনিট",
                teacherActivity = "",
                studentActivity = ""
            )
        )
    }
}

@Immutable
data class PedagogySuggestionChip(
    val chipLabelBn: String,
    val chipLabelEn: String,
    val targetSection: String, // "OUTCOME", "METHODS", "AIDS", "PREP_TEACHER", "PRESENT_TEACHER", "EVAL_TEACHER", "REMEDIAL"
    val appendTextBn: String,
    val appendTextEn: String
) {
    fun label(isBangla: Boolean): String = if (isBangla) chipLabelBn else chipLabelEn
    fun snippet(isBangla: Boolean): String = if (isBangla) appendTextBn else appendTextEn
}

object NctbPedagogyCatalog {
    fun chipsForSubject(subjectName: String): List<PedagogySuggestionChip> {
        val low = subjectName.trim().lowercase(Locale.ROOT)
        return when {
            low.contains("bangla") || low.contains("বাংলা") -> listOf(
                PedagogySuggestionChip("প্রমিত উচ্চারণ", "Pronunciation", "OUTCOME", "শুদ্ধ ও প্রমিত উচ্চারণে পাঠ্যাংশ পড়তে ও বুঝতে পারবে।", "Read the passage with accurate pronunciation and comprehension."),
                PedagogySuggestionChip("শব্দার্থ ও বাক্যগঠন", "Word Meaning", "PRESENT_TEACHER", "নতুন শব্দের অর্থ বোর্ডে লিখে যুক্তবর্ণ ভেঙে দেখাবেন ও বাক্য গঠন করাবেন।", "Explain new vocabulary, break conjunct letters on board, and practice sentence making."),
                PedagogySuggestionChip("সরব ও নীরব পাঠ", "Guided Reading", "METHODS", "সরব পাঠ, নীরব পাঠ, দলীয় আলোচনা ও প্রশ্নোত্তর।", "Loud reading, silent reading, pair work, and Q&A."),
                PedagogySuggestionChip("ফ্ল্যাশকার্ড ও চার্ট", "Flashcards", "AIDS", "পাঠ্যবই, শব্দ ও যুক্তবর্ণের ফ্ল্যাশকার্ড, বিষয়ভিত্তিক ছবি।", "Textbook, word/letter flashcards, and thematic picture chart."),
                PedagogySuggestionChip("মৌখিক ও লিখিত প্রশ্ন", "Reading Check", "EVAL_TEACHER", "মূলভাব মুখে বলতে ও ছোট প্রশ্ন লিখতে বলবেন।", "Ask comprehension questions orally and verify short written answers.")
            )
            low.contains("english") || low.contains("ইংরেজি") -> listOf(
                PedagogySuggestionChip("Phonics & Listening", "Phonics & Listening", "PREP_TEACHER", "ছড়া/অডিওর মাধ্যমে ধ্বনি ও শুভেচ্ছা বিনিময় অনুশীলন করাবেন।", "Warm up with short rhyme/dialogue and phonics sound drill."),
                PedagogySuggestionChip("Pair Dialogue", "Pair Dialogue", "METHODS", "TPR (Total Physical Response), Pair Work, Role-play ও Drilling।", "TPR, Pair Work, Role-play, and Guided Choral Drilling."),
                PedagogySuggestionChip("Vocabulary Cards", "Vocabulary Cards", "AIDS", "English for Today textbook, picture flashcards, realia, audio clip.", "English for Today textbook, picture flashcards, realia, audio clip."),
                PedagogySuggestionChip("Read & Speak", "Read & Speak", "OUTCOME", "নতুন ইংরেজি শব্দ ও ছোট বাক্য শুনে বুঝতে ও বলতে পারবে।", "Recognize target vocabulary, respond to simple prompts, and speak short sentences."),
                PedagogySuggestionChip("Oral Assessment", "Oral Assessment", "EVAL_TEACHER", "শিক্ষার্থীদের দিয়ে জোড়ায় সংলাপ ও উচ্চারণ যাচাই করবেন।", "Check pronunciation and comprehension with quick pair dialogue prompts.")
            )
            low.contains("math") || low.contains("গণিত") -> listOf(
                PedagogySuggestionChip("বাস্তব উপকরণ (কাঠি/মার্বেল)", "Realia / Counters", "AIDS", "বাস্তব উপকরণ (কাঠি, বীজ, মার্বেল), সংখ্যা কার্ড ও ব্ল্যাকবোর্ড।", "Concrete counters (sticks, beads), number cards, and chalkboard."),
                PedagogySuggestionChip("বাস্তব→অর্ধবাস্তব→বস্তুনিরপেক্ষ", "CPA Method", "METHODS", "বাস্তব → অর্ধবাস্তব → বস্তুনিরপেক্ষ পদ্ধতি ও দলীয় অনুশীলন।", "Concrete → Pictorial → Abstract (CPA) approach and guided practice."),
                PedagogySuggestionChip("বোর্ডে ধাপে ধাপে সমাধান", "Step-by-Step Board", "PRESENT_TEACHER", "বাস্তব উপকরণে ধারণা দিয়ে বোর্ডে ধাপে ধাপে গাণিতিক সমস্যা সমাধান করাবেন।", "Demonstrate with real objects, then model step-by-step calculation on the board."),
                PedagogySuggestionChip("দৈনন্দিন সমস্যা সমাধান", "Problem Solving", "OUTCOME", "গাণিতিক ধারণা বুঝে দৈনন্দিন জীবনের সহজ সমস্যা সমাধান করতে পারবে।", "Apply calculation steps accurately to solve everyday word problems."),
                PedagogySuggestionChip("২টি চকবোর্ড সমস্যা", "2 Exit Problems", "EVAL_TEACHER", "সকলকে ২টি অনুশীলনী অঙ্ক দিয়ে খাতা ঘুরে মূল্যায়ন করবেন।", "Assign 2 quick practice problems and check notebooks individually.")
            )
            low.contains("science") || low.contains("বিজ্ঞান") -> listOf(
                PedagogySuggestionChip("পর্যবেক্ষণ ও অনুসন্ধান", "Inquiry & Observation", "METHODS", "পর্যবেক্ষণ, দলীয় পরীক্ষা, প্রশ্নোত্তর ও অনুসন্ধানমূলক পদ্ধতি।", "Guided inquiry, hands-on observation, group experiment, and Q&A."),
                PedagogySuggestionChip("বাস্তব নমুনা ও চার্ট", "Samples & Charts", "AIDS", "পাঠ্যবই, প্রাকৃতিক নমুনা (পাতা/মাটি/পানি) ও বিজ্ঞানের চিত্র চার্ট।", "Textbook, natural samples, and science diagram poster."),
                PedagogySuggestionChip("হাতে-কলমে প্রদর্শন", "Live Demo", "PRESENT_TEACHER", "দলগতভাবে উপকরণ পর্যবেক্ষণ করিয়ে মূল বৈজ্ঞানিক কারণ ব্যাখ্যা করবেন।", "Guide small-group observation and explain the core scientific concept."),
                PedagogySuggestionChip("কারণ ব্যাখ্যা", "Explain Concept", "OUTCOME", "পর্যবেক্ষণের ভিত্তিতে প্রাকৃতিক ঘটনা ও কারণ ব্যাখ্যা করতে পারবে।", "Observe, classify, and explain natural phenomena clearly.")
            )
            low.contains("bgs") || low.contains("বিশ্বপরিচয়") || low.contains("সমাজ") -> listOf(
                PedagogySuggestionChip("মানচিত্র ও গল্প", "Map & Story", "AIDS", "বাংলাদেশের মানচিত্র, ঐতিহাসিক/সামাজিক ছবি ও পাঠ্যবই।", "Map of Bangladesh, historical/civic picture cards, and textbook."),
                PedagogySuggestionChip("দলীয় আলোচনা ও মানচিত্র পাঠ", "Group Discussion", "METHODS", "গল্প বলা, মানচিত্র বিশ্লেষণ, দলীয় কাজ ও প্রশ্নোত্তর।", "Storytelling, map reading, group discussion, and Q&A."),
                PedagogySuggestionChip("নাগরিক ও সামাজিক মূল্যবোধ", "Civic Awareness", "OUTCOME", "পরিবার, সমাজ, পরিবেশ ও দেশের ইতিহাস সম্পর্কে সচেতনতা অর্জন করবে।", "Describe civic responsibilities, culture, or geographic features clearly.")
            )
            else -> listOf(
                PedagogySuggestionChip("শিখনফল (Learning Outcome)", "Learning Outcome", "OUTCOME", "পাঠ শেষে শিক্ষার্থীরা মূল ধারণাটি স্পষ্টভাবে বলতে ও লিখতে পারবে।", "Students will be able to explain and apply the core lesson concept."),
                PedagogySuggestionChip("দলীয় কাজ ও প্রশ্নোত্তর", "Group Work & Q&A", "METHODS", "আলোচনা, দলীয় কাজ, অনুশীলন ও প্রশ্নোত্তর পদ্ধতি।", "Interactive discussion, pair/group work, guided practice, and Q&A."),
                PedagogySuggestionChip("সহজ উপকরণ ও বোর্ড", "Teaching Aids", "AIDS", "পাঠ্যবই, পোস্টার/ছবি, ফ্ল্যাশকার্ড ও চকবোর্ড।", "Textbook, poster charts, flashcards, and chalkboard."),
                PedagogySuggestionChip("নিরাময়মূলক সহায়তা", "Remedial Tip", "REMEDIAL", "দুর্বল শিক্ষার্থীদের পাশে বসে সহজ উদাহরণে পুনরায় অনুশীলন করানো।", "Provide 1-on-1 simplified examples and extra guided practice.")
            )
        }
    }
}

// ─────────────────────────── REAL-TIME SMART NOTIFICATIONS ───────────────────────────

object NotificationRecipientRoles {
    const val ADMIN = "ADMIN"
    const val TEACHER = "TEACHER"
    const val GUARDIAN = "GUARDIAN"
    const val ALL = "ALL"
}

object NotificationCategories {
    const val ACCOUNT_REQUEST = "ACCOUNT_REQUEST"
    const val TEACHER_EDIT = "TEACHER_EDIT"
    const val GUARDIAN_ACK = "GUARDIAN_ACK"
    const val NOTICE = "NOTICE"
    const val STUDENT_UPDATE = "STUDENT_UPDATE"
    const val SECURITY_ALERT = "SECURITY_ALERT"
    const val MASTER_CONTROL = "MASTER_CONTROL"
}

@Immutable
data class SmartNotificationItem(
    val id: String = "",
    val schoolId: String = "",
    val recipientRole: String = NotificationRecipientRoles.ADMIN,
    val recipientPhone: String = "",
    val category: String = NotificationCategories.NOTICE,
    val titleBn: String = "",
    val titleEn: String = "",
    val bodyBn: String = "",
    val bodyEn: String = "",
    val relatedStudentId: String = "",
    val relatedNoticeId: String = "",
    val acknowledgedByGuardian: Boolean = false,
    val acknowledgedByName: String = "",
    val acknowledgedAtMs: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis(),
    val appUpdatedAtMs: Long = System.currentTimeMillis()
) {
    fun title(isBangla: Boolean): String =
        if (isBangla) titleBn.ifBlank { titleEn } else titleEn.ifBlank { titleBn }

    fun body(isBangla: Boolean): String =
        if (isBangla) bodyBn.ifBlank { bodyEn } else bodyEn.ifBlank { bodyBn }

    fun matchesGuardian(normalizedPhone: String, childIds: Set<String>): Boolean {
        if (recipientRole == NotificationRecipientRoles.ALL) return true
        if (recipientRole != NotificationRecipientRoles.GUARDIAN) return false
        val phoneOk = recipientPhone.isBlank() ||
            GuardianPrivacyFilter.phonesMatch(recipientPhone, normalizedPhone)
        val studentOk = relatedStudentId.isBlank() || relatedStudentId in childIds
        return phoneOk && studentOk
    }

    fun matchesTeacherOrAdmin(
        isAdmin: Boolean,
        isMasterSchool: Boolean = true,
        activeSchoolId: String = ""
    ): Boolean {
        if (activeSchoolId.isNotBlank() && schoolId.isNotBlank() &&
            normalizeSchoolId(schoolId) != normalizeSchoolId(activeSchoolId)
        ) {
            return false
        }
        if (category == NotificationCategories.MASTER_CONTROL && !isMasterSchool) {
            return false
        }
        return when (recipientRole) {
            NotificationRecipientRoles.ADMIN -> isAdmin
            NotificationRecipientRoles.TEACHER, NotificationRecipientRoles.ALL -> true
            else -> false
        }
    }

    fun toCreateMap(targetSchoolId: String): Map<String, Any> {
        val now = if (createdAtMs > 0L) createdAtMs else System.currentTimeMillis()
        return mapOf(
            "schoolId" to targetSchoolId.take(32),
            "recipientRole" to recipientRole.ifBlank { NotificationRecipientRoles.ADMIN },
            "recipientPhone" to recipientPhone.trim().take(40),
            "category" to category.trim().take(60),
            "titleBn" to titleBn.trim().take(200),
            "titleEn" to titleEn.trim().take(200),
            "bodyBn" to bodyBn.trim().take(1200),
            "bodyEn" to bodyEn.trim().take(1200),
            "relatedStudentId" to relatedStudentId.trim().take(128),
            "relatedNoticeId" to relatedNoticeId.trim().take(128),
            "acknowledgedByGuardian" to acknowledgedByGuardian,
            "acknowledgedByName" to acknowledgedByName.trim().take(120),
            "acknowledgedAtMs" to acknowledgedAtMs,
            "createdAtMs" to now,
            "appUpdatedAtMs" to now,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}
