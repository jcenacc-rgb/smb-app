package com.example

import com.example.data.model.NoticeAudienceTypes
import com.example.data.model.NoticeBoardFilterHelper
import com.example.data.model.ParentNotice
import com.example.data.model.StudentRecord
import com.example.ui.components.isNoticeMarkedRead
import com.example.ui.components.noticeReadStorageKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoticeBoardTargetingTest {

    private val baseNowMs = 1_780_000_000_000L

    private fun sampleStudent(
        id: String,
        name: String,
        classLevel: String,
        roll: String,
        phone: String
    ) = StudentRecord(
        id = id,
        studentNameEn = name,
        classLevel = classLevel,
        rollNumber = roll,
        guardianPhone = phone
    )

    @Test
    fun legacyNoticesWithoutExpiresAtAreHiddenFromActiveBoards() {
        val legacyNotice = ParentNotice(
            id = "legacy_1",
            audienceType = NoticeAudienceTypes.ALL_SCHOOL,
            targetLabel = "Whole School",
            title = "Old 2024 Notice",
            messageBody = "Historical notice from past database.",
            createdAtMs = baseNowMs - 100L * 86_400_000L,
            expiresAt = 0L
        )
        val child = sampleStudent("stu_1", "Rahim", "Class 2", "1", "01711000001")

        assertFalse(NoticeBoardFilterHelper.isActiveFreshNotice(legacyNotice, baseNowMs))
        assertFalse(NoticeBoardFilterHelper.isVisibleForTeacherOrAdmin(legacyNotice, baseNowMs))
        assertFalse(
            NoticeBoardFilterHelper.isVisibleForGuardian(
                notice = legacyNotice,
                guardianChildren = listOf(child),
                guardianPhone = "01711000001",
                nowMs = baseNowMs
            )
        )
    }

    @Test
    fun activeNoticesPersistForSevenDaysAndAutoExpireAfterSevenDays() {
        val freshNotice = ParentNotice(
            id = "fresh_1",
            audienceType = NoticeAudienceTypes.ALL_SCHOOL,
            targetLabel = "Whole School",
            title = "Annual Sports Day",
            messageBody = "School ground event tomorrow.",
            createdAtMs = baseNowMs,
            expiresAt = baseNowMs + ParentNotice.SEVEN_DAYS_MS
        )

        val createMap = freshNotice.toCreateMapForSchool("school_1", "Head Teacher")
        assertEquals(baseNowMs + ParentNotice.SEVEN_DAYS_MS, createMap["expiresAt"])

        // Still visible at day 6 + 23 hours
        val justBeforeExpiry = baseNowMs + ParentNotice.SEVEN_DAYS_MS - 1_000L
        assertTrue(NoticeBoardFilterHelper.isVisibleForTeacherOrAdmin(freshNotice, justBeforeExpiry))

        // Automatically expired 1ms after 7 days
        val afterExpiry = baseNowMs + ParentNotice.SEVEN_DAYS_MS + 1L
        assertFalse(NoticeBoardFilterHelper.isVisibleForTeacherOrAdmin(freshNotice, afterExpiry))
    }

    @Test
    fun teachersOnlyNoticesAreStrictlyHiddenFromGuardians() {
        val staffNotice = ParentNotice(
            id = "staff_1",
            audienceType = NoticeAudienceTypes.TEACHERS_ONLY,
            targetLabel = "Teachers & Admin Only",
            title = "Staff Coordination Meeting",
            messageBody = "Meet in teachers room at 2 PM.",
            createdAtMs = baseNowMs,
            expiresAt = baseNowMs + ParentNotice.SEVEN_DAYS_MS
        )
        val child = sampleStudent("stu_1", "Rahim", "Class 2", "1", "01711000001")

        assertTrue(NoticeBoardFilterHelper.isVisibleForTeacherOrAdmin(staffNotice, baseNowMs))
        assertFalse(
            NoticeBoardFilterHelper.isVisibleForGuardian(
                notice = staffNotice,
                guardianChildren = listOf(child),
                guardianPhone = "01711000001",
                nowMs = baseNowMs
            )
        )
    }

    @Test
    fun specificClassNoticeVisibleOnlyToGuardiansInThatClass() {
        val class2Notice = ParentNotice(
            id = "cls2_1",
            audienceType = NoticeAudienceTypes.CLASS,
            targetClass = "Class 2",
            targetLabel = "Class 2 (30 students)",
            title = "Class 2 Homework",
            messageBody = "Bring Bangla textbook tomorrow.",
            createdAtMs = baseNowMs,
            expiresAt = baseNowMs + ParentNotice.SEVEN_DAYS_MS
        )
        val class2Child = sampleStudent("stu_c2", "Karim", "Class 2", "3", "01711000002")
        val class5Child = sampleStudent("stu_c5", "Nadia", "Class 5", "1", "01711000005")

        assertTrue(NoticeBoardFilterHelper.isVisibleForTeacherOrAdmin(class2Notice, baseNowMs))
        assertTrue(
            NoticeBoardFilterHelper.isVisibleForGuardian(
                notice = class2Notice,
                guardianChildren = listOf(class2Child),
                guardianPhone = "01711000002",
                nowMs = baseNowMs
            )
        )
        assertFalse(
            NoticeBoardFilterHelper.isVisibleForGuardian(
                notice = class2Notice,
                guardianChildren = listOf(class5Child),
                guardianPhone = "01711000005",
                nowMs = baseNowMs
            )
        )
    }

    @Test
    fun specificStudentNoticeIsolatedStrictlyToTargetStudentAndGuardian() {
        val individualNotice = ParentNotice(
            id = "ind_1",
            audienceType = NoticeAudienceTypes.INDIVIDUAL,
            targetClass = "Class 2",
            targetStudentId = "stu_target",
            targetGuardianPhone = "+8801711223344",
            targetLabel = "Rahim (Class 2, Roll 1)",
            title = "Absence Alert",
            messageBody = "Student absent for 3 consecutive days.",
            createdAtMs = baseNowMs,
            expiresAt = baseNowMs + ParentNotice.SEVEN_DAYS_MS
        )
        val targetChild = sampleStudent("stu_target", "Rahim", "Class 2", "1", "01711223344")
        val sameClassOtherChild = sampleStudent("stu_other", "Rahim Hasan", "Class 2", "2", "01899887766")

        assertTrue(NoticeBoardFilterHelper.isVisibleForTeacherOrAdmin(individualNotice, baseNowMs))
        assertTrue(
            NoticeBoardFilterHelper.isVisibleForGuardian(
                notice = individualNotice,
                guardianChildren = listOf(targetChild),
                guardianPhone = "01711223344",
                nowMs = baseNowMs
            )
        )
        // Strictly hidden from another guardian even in the same class and similar name
        assertFalse(
            NoticeBoardFilterHelper.isVisibleForGuardian(
                notice = individualNotice,
                guardianChildren = listOf(sameClassOtherChild),
                guardianPhone = "01899887766",
                nowMs = baseNowMs
            )
        )
    }

    @Test
    fun blinkingReadStateStopsImmediatelyUponMarkingRead() {
        val activeNotice = ParentNotice(
            id = "not_read_test",
            audienceType = NoticeAudienceTypes.ALL_SCHOOL,
            title = "Holiday Update",
            messageBody = "School open normally.",
            createdAtMs = baseNowMs,
            expiresAt = baseNowMs + ParentNotice.SEVEN_DAYS_MS
        )

        val initialReadIds = emptySet<String>()
        assertFalse(isNoticeMarkedRead(activeNotice, initialReadIds))

        val afterTapByStorageKey = initialReadIds + noticeReadStorageKey(activeNotice.id)
        assertTrue(isNoticeMarkedRead(activeNotice, afterTapByStorageKey))

        val afterTapByRawId = initialReadIds + activeNotice.id
        assertTrue(isNoticeMarkedRead(activeNotice, afterTapByRawId))
    }
}
