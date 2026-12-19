package com.example

import com.example.data.model.DpeHolidayEntry
import com.example.data.model.ExamDefaults
import com.example.data.model.GuardianPrivacyFilter
import com.example.data.model.HolidayCalendarEvaluator
import com.example.data.model.NoticeAudienceTypes
import com.example.data.model.NoticeBoardFilterHelper
import com.example.data.model.ParentNotice
import com.example.data.model.PinSecurityHelper
import com.example.data.model.StudentRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ExampleUnitTest {

    @Test
    fun bangladeshiPhoneNormalization_matchesLocalAndInternationalFormats() {
        assertTrue(GuardianPrivacyFilter.phonesMatch("01812345678", "+8801812345678"))
        assertTrue(GuardianPrivacyFilter.phonesMatch("8801812345678", "01812-345-678"))
        assertTrue(PinSecurityHelper.phonesEquivalent("+880 1812 345678", "01812345678"))
        assertFalse(GuardianPrivacyFilter.phonesMatch("01812345678", "01712345678"))
    }

    @Test
    fun pinHashingAndLockout_verifiesCorrectPinAndTracksLockoutWindow() {
        val hash = PinSecurityHelper.hashPin("4829")
        assertTrue(PinSecurityHelper.verifyPin("4829", hash))
        assertFalse(PinSecurityHelper.verifyPin("9999", hash))
        assertFalse(PinSecurityHelper.verifyPin("12", hash))

        val now = 1_700_000_000_000L
        assertTrue(PinSecurityHelper.isLockoutActive(now + 60_000L, now))
        assertFalse(PinSecurityHelper.isLockoutActive(now - 1_000L, now))
    }

    @Test
    fun publishGate_stripsUnpublishedTermMarksForGuardians() {
        val exams = ExamDefaults.defaultThreeExams().mapIndexed { idx, exam ->
            // Only Term 1 published; Term 2 and Term 3 remain unpublished
            exam.copy(publishedForGuardians = idx == 0)
        }
        val student = StudentRecord(
            id = "stu_1",
            studentNameBn = "তানভীর আহমেদ",
            classLevel = "Class 4",
            examResults = mapOf(
                "exam_1__sub_bangla" to "82",
                "exam_2__sub_bangla" to "91",
                "exam_3__sub_bangla" to "88"
            )
        )

        val safeStudent = GuardianPrivacyFilter.filterStudentForGuardian(student, exams)
        assertEquals("82", safeStudent.examResults["exam_1__sub_bangla"])
        assertFalse(safeStudent.examResults.containsKey("exam_2__sub_bangla"))
        assertFalse(safeStudent.examResults.containsKey("exam_3__sub_bangla"))
    }

    @Test
    fun holidayEvaluator_recognizesWeeklyHolidaysDpeHolidaysAndOpenDays() {
        val holidays = listOf(
            DpeHolidayEntry(
                id = "eid",
                titleBn = "পবিত্র ঈদুল ফিতর",
                titleEn = "Eid-ul-Fitr",
                startDate = "2026-03-22",
                endDate = "2026-03-25"
            )
        )

        // 2026-03-20 is Friday (weekly holiday)
        val friday = HolidayCalendarEvaluator.evaluateDate("2026-03-20", holidays)
        assertFalse(friday.isOpen)
        assertTrue(friday.isWeeklyHoliday)

        // 2026-03-21 is Saturday (weekly holiday)
        val saturday = HolidayCalendarEvaluator.evaluateDate("2026-03-21", holidays)
        assertFalse(saturday.isOpen)
        assertTrue(saturday.isWeeklyHoliday)

        // 2026-03-23 falls in Eid DPE holiday range
        val eidDay = HolidayCalendarEvaluator.evaluateDate("2026-03-23", holidays)
        assertFalse(eidDay.isOpen)
        assertFalse(eidDay.isWeeklyHoliday)
        assertEquals("পবিত্র ঈদুল ফিতর", eidDay.holidayReasonBn)

        // 2026-03-29 is Sunday (open school day)
        val sunday = HolidayCalendarEvaluator.evaluateDate("2026-03-29", holidays)
        assertTrue(sunday.isOpen)
        assertFalse(sunday.isWeeklyHoliday)
    }

    @Test
    fun noticeBoardFilter_enforcesSevenDayWindowAndChildIsolation() {
        val now = 1_750_000_000_000L
        val myChild = StudentRecord(
            id = "child_a",
            classLevel = "Class 3",
            guardianPhone = "01811223344"
        )
        val notices = listOf(
            ParentNotice(
                id = "n_all",
                audienceType = NoticeAudienceTypes.ALL_SCHOOL,
                title = "বিদ্যালয় সভা",
                expiresAt = now + 86_400_000L,
                createdAtMs = now - 1_000L
            ),
            ParentNotice(
                id = "n_teachers",
                audienceType = NoticeAudienceTypes.TEACHERS_ONLY,
                title = "শিক্ষক মিটিং",
                expiresAt = now + 86_400_000L,
                createdAtMs = now - 2_000L
            ),
            ParentNotice(
                id = "n_other_class",
                audienceType = NoticeAudienceTypes.CLASS,
                targetClass = "Class 5",
                title = "৫ম শ্রেণি নোটিশ",
                expiresAt = now + 86_400_000L,
                createdAtMs = now - 3_000L
            ),
            ParentNotice(
                id = "n_my_class",
                audienceType = NoticeAudienceTypes.CLASS,
                targetClass = "Class 3",
                title = "৩য় শ্রেণি পড়া",
                expiresAt = now + 86_400_000L,
                createdAtMs = now - 4_000L
            ),
            ParentNotice(
                id = "n_expired",
                audienceType = NoticeAudienceTypes.ALL_SCHOOL,
                title = "পুরনো নোটিশ",
                expiresAt = now - 10_000L,
                createdAtMs = now - 800_000_000L
            ),
            ParentNotice(
                id = "n_other_child",
                audienceType = NoticeAudienceTypes.INDIVIDUAL,
                targetStudentId = "other_student",
                targetGuardianPhone = "01999887766",
                title = "অন্য অভিভাবক",
                expiresAt = now + 86_400_000L,
                createdAtMs = now - 5_000L
            )
        )

        val visibleIds = NoticeBoardFilterHelper.filterForGuardian(
            notices = notices,
            guardianChildren = listOf(myChild),
            guardianPhone = "01811223344",
            nowMs = now
        ).map { it.id }

        assertEquals(listOf("n_all", "n_my_class"), visibleIds)
    }

    @Test
    fun staticSourceAudit_guardianAppIsStrictlyReadOnlyAndFreeOfErpBloat() {
        val repoFile = listOf(
            File("app/src/main/java/com/example/data/firebase/GuardianRepository.kt"),
            File("src/main/java/com/example/data/firebase/GuardianRepository.kt")
        ).firstOrNull { it.exists() }

        assertTrue("GuardianRepository.kt should exist on disk", repoFile != null)
        val repoCodeWithoutComments = repoFile!!.readLines()
            .filterNot { line ->
                val t = line.trim()
                t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")
            }
            .joinToString("\n")
        val forbiddenWritePatterns = listOf(".set(", ".update(", ".delete(", "runBatch", "runTransaction")
        forbiddenWritePatterns.forEach { pat ->
            assertFalse("GuardianRepository must not contain write call $pat", repoCodeWithoutComments.contains(pat))
        }

        val srcRoot = listOf(File("app/src/main/java"), File("src/main/java")).first { it.exists() }
        val ktFiles = srcRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue(ktFiles.isNotEmpty())
        ktFiles.forEach { file ->
            val content = file.readText()
            assertFalse("ML Kit dependency should not remain in ${file.name}", content.contains("com.google.mlkit"))
            assertFalse("FirebaseAuth should not remain in ${file.name}", content.contains("com.google.firebase.auth"))
        }
    }
}
