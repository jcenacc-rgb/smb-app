package com.example

import com.example.data.model.CommandCenterAnalytics
import com.example.data.model.CommandCenterCatalog
import com.example.data.model.CommandCenterPreferencesCodec
import com.example.data.model.CommandWidgetType
import com.example.data.model.CommandWindowSlotConfig
import com.example.data.model.CustomWindowDefinition
import com.example.data.model.CustomWindowViewMode
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamTermConfig
import com.example.data.model.GradeScopes
import com.example.data.model.MarksheetSubjectSpec
import com.example.data.model.StudentCoachingAnalytics
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandCenterAnalyticsTest {

    private fun makeSubjects(): List<SubjectDefinition> = listOf(
        SubjectDefinition(id = "sub_bn", name = "বাংলা", gradeScope = GradeScopes.ALL_CLASSES),
        SubjectDefinition(id = "sub_en", name = "English", gradeScope = GradeScopes.ALL_CLASSES),
        SubjectDefinition(id = "sub_math", name = "প্রাথমিক গণিত", gradeScope = GradeScopes.ALL_CLASSES),
        SubjectDefinition(id = "sub_sci", name = "বিজ্ঞান", gradeScope = GradeScopes.ALL_CLASSES),
        SubjectDefinition(id = "sub_bgs", name = "বাংলাদেশ ও বিশ্বপরিচয়", gradeScope = GradeScopes.ALL_CLASSES)
    )

    private fun makeExams(subjects: List<SubjectDefinition>): List<ExamTermConfig> {
        val specs = subjects.map {
            MarksheetSubjectSpec(
                subjectId = it.id,
                subjectName = it.name,
                classScope = GradeScopes.ALL_CLASSES,
                fullMarks = 100L,
                passMarks = 33L
            )
        }
        return ExamDefaults.defaultThreeExams().mapIndexed { idx, ex ->
            if (idx == 0) ex.copy(subjects = specs) else ex
        }
    }

    private fun makeStudent(
        id: String,
        name: String,
        classLevel: String,
        roll: String,
        gender: String,
        marks: Map<String, Long>,
        daysPresent: Long = 90L,
        totalDays: Long = 100L,
        customExtras: Map<String, String> = emptyMap()
    ): StudentRecord {
        val term1Id = ExamDefaults.defaultThreeExams().first().examId
        val examResults = marks.entries.associate { (subId, score) ->
            "${term1Id}__${subId}" to score.toString()
        }
        val customValues = buildMap {
            put("cf_govt_gender", gender)
            putAll(customExtras)
        }
        return StudentRecord(
            id = id,
            studentNameBn = name,
            studentNameEn = name,
            classLevel = classLevel,
            rollNumber = roll,
            academicYear = 2026L,
            daysPresent = daysPresent,
            totalSchoolDays = totalDays,
            examResults = examResults,
            customValues = customValues
        )
    }

    @Test
    fun `school overview splits first shift and second shift and counts boys girls`() {
        val subjects = makeSubjects()
        val exams = makeExams(subjects)
        val s1 = makeStudent("s1", "আরিফ", "Pre-Primary", "1", "Boy (ছেলে)", mapOf("sub_bn" to 90, "sub_en" to 85, "sub_math" to 88))
        val s2 = makeStudent("s2", "মীম", "Class 2", "2", "Girl (মেয়ে)", mapOf("sub_bn" to 78, "sub_en" to 82, "sub_math" to 80))
        val s3 = makeStudent("s3", "সাকিব", "Class 3", "3", "Boy (ছেলে)", mapOf("sub_bn" to 60, "sub_en" to 55, "sub_math" to 50))
        val s4 = makeStudent("s4", "তানিয়া", "Class 5", "4", "Girl (মেয়ে)", mapOf("sub_bn" to 95, "sub_en" to 92, "sub_math" to 94), customExtras = mapOf("cf_govt_mfs_number" to "01711000000", "cf_govt_cub_pack" to "Yellow Pack"))
        val all = listOf(s1, s2, s3, s4)

        val summary = StudentCoachingAnalytics.buildGroupSummary(all, all, subjects, exams, isBangla = true)
        val ov = CommandCenterAnalytics.computeSchoolOverview(all, summary.profilesByStudentId, exams, emptyList(), 2026)

        assertEquals(4, ov.totalStudents)
        assertEquals(2, ov.firstShiftCount)   // Pre-Primary + Class 2
        assertEquals(2, ov.secondShiftCount)  // Class 3 + Class 5
        assertEquals(2, ov.boysCount)
        assertEquals(2, ov.girlsCount)
        assertEquals(1, ov.cubScoutCount)
        assertEquals(1, ov.stipendEligibleCount)
    }

    @Test
    fun `subject analytics returns all discovered subjects maximized and strictly 3 core compact`() {
        val subjects = makeSubjects()
        val exams = makeExams(subjects)
        val s1 = makeStudent(
            "s1", "রাফি", "Class 4", "1", "Boy (ছেলে)",
            mapOf("sub_bn" to 80, "sub_en" to 70, "sub_math" to 90, "sub_sci" to 75, "sub_bgs" to 85)
        )
        val all = listOf(s1)
        val summary = StudentCoachingAnalytics.buildGroupSummary(all, all, subjects, exams, isBangla = true)
        val data = CommandCenterAnalytics.computeClassSubjectAnalytics(all, summary.profilesByStudentId, "Class 4")

        assertEquals(5, data.allSubjects.size)
        assertEquals(3, data.compactCoreThree.size)
        assertTrue(data.compactCoreThree.all { it.isCoreThree })
    }

    @Test
    fun `merit ranks top highest first and needs attention ranks lowest most urgent first`() {
        val subjects = makeSubjects()
        val exams = makeExams(subjects)
        val topStu = makeStudent("s_top", "সেরা", "Class 5", "1", "Girl (মেয়ে)", mapOf("sub_bn" to 96, "sub_en" to 94, "sub_math" to 98, "sub_sci" to 95, "sub_bgs" to 92))
        val midStu = makeStudent("s_mid", "মধ্যম", "Class 5", "2", "Boy (ছেলে)", mapOf("sub_bn" to 72, "sub_en" to 70, "sub_math" to 74, "sub_sci" to 71, "sub_bgs" to 73))
        val weakStu = makeStudent(
            "s_weak", "দুর্বল", "Class 5", "3", "Boy (ছেলে)",
            mapOf("sub_bn" to 25, "sub_en" to 20, "sub_math" to 18, "sub_sci" to 22, "sub_bgs" to 28),
            daysPresent = 45L,
            totalDays = 100L,
            customExtras = mapOf("cf_govt_weaknesses" to "রিডিং দুর্বল, গুণতে সমস্যা")
        )
        val mildStu = makeStudent("s_mild", "মাঝারি ঝুঁকি", "Class 5", "4", "Girl (মেয়ে)", mapOf("sub_bn" to 48, "sub_en" to 52, "sub_math" to 50, "sub_sci" to 49, "sub_bgs" to 51))
        val all = listOf(topStu, midStu, weakStu, mildStu)

        val summary = StudentCoachingAnalytics.buildGroupSummary(all, all, subjects, exams, isBangla = true)
        val split = CommandCenterAnalytics.computeMeritAndAttention(all, summary.profilesByStudentId, "Class 5")

        assertEquals("s_top", split.topAllDesc.first().student.id)
        assertEquals(1, split.topAllDesc.first().rank)
        assertEquals("s_weak", split.attentionAllUrgentFirst.first().student.id)
        assertTrue(split.attentionAllUrgentFirst.first().dynamicWeaknesses.any { it.contains("রিডিং দুর্বল") })
    }

    @Test
    fun `co-curricular matrix includes all 10 core activities plus dynamic firestore tags`() {
        val s1 = makeStudent(
            "s1", "সাবা", "Class 4", "1", "Girl (মেয়ে)",
            mapOf("sub_bn" to 80),
            customExtras = mapOf(
                "cf_govt_cub_pack" to "Shapla Pack",
                "cf_govt_co_curricular" to "yellow_bird, origami_club",
                "cf_govt_weaknesses" to "হাতের লেখা ধীর"
            )
        )
        val matrix = CommandCenterAnalytics.computeSchoolCoCurricularMatrix(listOf(s1), null)
        assertTrue(matrix.count { it.isCoreActivity } == 10)
        assertEquals(1, matrix.first { it.id == "cub_scout" }.activeCount)
        assertEquals(1, matrix.first { it.id == "yellow_bird" }.activeCount)
        assertEquals(0, matrix.first { it.id == "little_doctor" }.activeCount)
        assertTrue(matrix.any { it.category == "WEAKNESS" && it.labelBn.contains("হাতের লেখা ধীর") })

        val checks = CommandCenterAnalytics.evaluateStudentCoCurricularChecks(s1, null, listOf(s1))
        assertTrue(checks.first { it.id == "cub_scout" }.isActive)
        assertFalse(checks.first { it.id == "little_doctor" }.isActive)
    }

    @Test
    fun `custom filter window filters properly and preferences codec round-trips`() {
        val subjects = makeSubjects()
        val exams = makeExams(subjects)
        val s1 = makeStudent(
            "s1", "নাইম", "Class 5", "1", "Boy (ছেলে)",
            mapOf("sub_bn" to 88, "sub_en" to 84, "sub_math" to 92),
            daysPresent = 95L,
            totalDays = 100L,
            customExtras = mapOf("cf_govt_blood_group" to "O+", "cf_govt_mfs_number" to "01811000000")
        )
        val s2 = makeStudent(
            "s2", "রানা", "Class 4", "2", "Boy (ছেলে)",
            mapOf("sub_bn" to 40, "sub_en" to 42, "sub_math" to 45),
            daysPresent = 60L,
            totalDays = 100L,
            customExtras = mapOf("cf_govt_blood_group" to "A+")
        )
        val all = listOf(s1, s2)
        val summary = StudentCoachingAnalytics.buildGroupSummary(all, all, subjects, exams, isBangla = true)

        val def = CustomWindowDefinition(
            id = "cw_test",
            title = "Class 5 O+ Stipend",
            filterClass = "Class 5",
            filterSubject = "গণিত",
            minMarksPct = 80,
            maxMarksPct = 100,
            minAttendancePct = 90,
            maxAttendancePct = 100,
            bloodGroupFilter = "O+",
            stipendOnly = true,
            viewMode = CustomWindowViewMode.BAR_CHART
        )
        val matched = CommandCenterAnalytics.filterStudentsForCustomWindow(def, all, summary.profilesByStudentId)
        assertEquals(1, matched.size)
        assertEquals("s1", matched.first().student.id)

        val encoded = CommandCenterPreferencesCodec.encodeCustomWindows(listOf(def))
        val decoded = CommandCenterPreferencesCodec.decodeCustomWindows(encoded)
        assertEquals(listOf(def), decoded)

        val slots = CommandCenterCatalog.defaultSlotConfigs().map { cfg ->
            if (cfg.slotIndex == 4) CommandWindowSlotConfig(4, CommandWidgetType.ATTENDANCE_PULSE, customWindowId = "cw_test") else cfg
        }
        val decodedSlots = CommandCenterPreferencesCodec.decodeSlotTokens(CommandCenterPreferencesCodec.encodeSlotTokens(slots))
        assertEquals("cw_test", decodedSlots[4].customWindowId)
        assertEquals(CommandWidgetType.SCHOOL_OVERVIEW, decodedSlots[0].widgetType)
    }
}
