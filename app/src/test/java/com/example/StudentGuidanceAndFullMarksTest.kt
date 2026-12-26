package com.example

import com.example.data.model.ExamResultCalculator
import com.example.data.model.ExamTermConfig
import com.example.data.model.GuidanceSources
import com.example.data.model.GuidanceTier
import com.example.data.model.MarksheetSubjectSpec
import com.example.data.model.StudentGuidanceGenerator
import com.example.data.model.StudentRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudentGuidanceAndFullMarksTest {

    private fun sampleExamConfigs(): List<ExamTermConfig> = listOf(
        ExamTermConfig(
            examId = "exam_1",
            title = "1st Term",
            publishedForGuardians = true,
            subjects = listOf(
                MarksheetSubjectSpec(
                    subjectId = "bangla",
                    subjectName = "Bangla",
                    fullMarks = 100L,
                    passMarks = 33L
                ),
                MarksheetSubjectSpec(
                    subjectId = "health",
                    subjectName = "Physical & Mental Health",
                    fullMarks = 50L,
                    passMarks = 17L
                ),
                MarksheetSubjectSpec(
                    subjectId = "art",
                    subjectName = "Art & Craft",
                    fullMarks = 50L,
                    passMarks = 17L
                ),
                MarksheetSubjectSpec(
                    subjectId = "religion",
                    subjectName = "Religion",
                    fullMarks = 50L,
                    passMarks = 17L
                )
            )
        )
    )

    @Test
    fun fiftyMarkSubject_passMarksAndGradesAreNormalized() {
        val specZero = MarksheetSubjectSpec(subjectId = "h", subjectName = "Health", fullMarks = 50L, passMarks = 0L)
        val specLegacy33 = MarksheetSubjectSpec(subjectId = "h", subjectName = "Health", fullMarks = 50L, passMarks = 33L)
        val spec17 = MarksheetSubjectSpec(subjectId = "h", subjectName = "Health", fullMarks = 50L, passMarks = 17L)
        assertEquals(17L, ExamResultCalculator.effectivePassMarks(specZero))
        assertEquals(17L, ExamResultCalculator.effectivePassMarks(specLegacy33))
        assertEquals(17L, ExamResultCalculator.effectivePassMarks(spec17))

        val passD = ExamResultCalculator.evaluateGrade(obtained = 17.0, fullMarks = 50L, passMarks = 17L)
        assertEquals(true, passD.first)
        assertEquals("D", passD.second)
        assertEquals(1.0, passD.third, 0.001)

        val failF = ExamResultCalculator.evaluateGrade(obtained = 16.0, fullMarks = 50L, passMarks = 17L)
        assertEquals(false, failF.first)
        assertEquals("F", failF.second)
        assertEquals(0.0, failF.third, 0.001)

        val aPlus = ExamResultCalculator.evaluateGrade(obtained = 40.0, fullMarks = 50L, passMarks = 17L)
        assertEquals(true, aPlus.first)
        assertEquals("A+", aPlus.second)
        assertEquals(5.0, aPlus.third, 0.001)
    }

    @Test
    fun classifyPercentageTier_respectsExactBoundaries() {
        assertEquals(GuidanceTier.EXCELLENT_OVER_80, StudentGuidanceGenerator.classifyPercentageTier(80.1))
        assertEquals(GuidanceTier.GOOD_60_TO_80, StudentGuidanceGenerator.classifyPercentageTier(80.0))
        assertEquals(GuidanceTier.GOOD_60_TO_80, StudentGuidanceGenerator.classifyPercentageTier(60.0))
        assertEquals(GuidanceTier.DEVELOPING_33_TO_59, StudentGuidanceGenerator.classifyPercentageTier(59.9))
        assertEquals(GuidanceTier.DEVELOPING_33_TO_59, StudentGuidanceGenerator.classifyPercentageTier(33.0))
        assertEquals(GuidanceTier.URGENT_UNDER_33, StudentGuidanceGenerator.classifyPercentageTier(32.9))
    }

    @Test
    fun generate_normalizesFiftyMarkSubjectsAndIncludesHolisticClosing() {
        val student = StudentRecord(
            id = "s1",
            studentNameEn = "Amina",
            classLevel = "Class 3",
            examResults = mapOf(
                "exam_1__bangla" to "85",
                "exam_1__health" to "36",
                "exam_1__art" to "25",
                "exam_1__religion" to "15"
            )
        )

        val draftBn = StudentGuidanceGenerator.generate(
            student = student,
            examConfigs = sampleExamConfigs(),
            activeExamId = "exam_1",
            isBangla = true
        )

        assertEquals(GuidanceSources.AUTO, draftBn.source)
        assertEquals(4, draftBn.subjectsAnalyzed.size)
        assertTrue(draftBn.text.contains("36/50 • 72%"))
        assertTrue(draftBn.text.contains("25/50 • 50%"))
        assertTrue(draftBn.text.contains("15/50 • 30%"))
        assertTrue(draftBn.text.contains("খেলাধুলা"))
        assertTrue(draftBn.text.contains("আবৃত্তি"))
        assertTrue(draftBn.text.contains("আঁকাআঁকি"))
        assertTrue(draftBn.text.contains("সাংস্কৃতিক/দলগত কাজ"))
    }

    @Test
    fun resolveRefreshCandidate_neverOverwritesEditedOrCustomGuidance() {
        val student = StudentRecord(
            id = "s2",
            studentNameEn = "Rafi",
            classLevel = "Class 3",
            examResults = mapOf("exam_1__health" to "42")
        )

        val editedRefresh = StudentGuidanceGenerator.resolveRefreshCandidate(
            currentText = "Teacher customized advice.",
            currentSource = GuidanceSources.EDITED,
            student = student,
            examConfigs = sampleExamConfigs(),
            activeExamId = "exam_1"
        )
        assertNull(editedRefresh)

        val customRefresh = StudentGuidanceGenerator.resolveRefreshCandidate(
            currentText = "Written from scratch by teacher.",
            currentSource = GuidanceSources.CUSTOM,
            student = student,
            examConfigs = sampleExamConfigs(),
            activeExamId = "exam_1"
        )
        assertNull(customRefresh)

        val autoRefresh = StudentGuidanceGenerator.resolveRefreshCandidate(
            currentText = "Old auto draft.",
            currentSource = GuidanceSources.AUTO,
            student = student,
            examConfigs = sampleExamConfigs(),
            activeExamId = "exam_1"
        )
        assertNotNull(autoRefresh)
        assertEquals(GuidanceSources.AUTO, autoRefresh!!.source)

        val explicitRegenerate = StudentGuidanceGenerator.resolveRefreshCandidate(
            currentText = "Written from scratch by teacher.",
            currentSource = GuidanceSources.CUSTOM,
            student = student,
            examConfigs = sampleExamConfigs(),
            activeExamId = "exam_1",
            explicitRegenerate = true
        )
        assertNotNull(explicitRegenerate)
        assertEquals(GuidanceSources.AUTO, explicitRegenerate!!.source)
    }
}
