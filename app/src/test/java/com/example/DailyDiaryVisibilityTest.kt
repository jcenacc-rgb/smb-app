package com.example

import com.example.data.model.DailyDiaryFilterHelper
import com.example.data.model.DailyDiaryRecord
import com.example.data.model.DailyDiaryScopes
import com.example.data.model.StudentRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyDiaryVisibilityTest {

    private val stuA = StudentRecord(
        id = "stu_a",
        schoolId = "139783",
        studentNameEn = "Rahim",
        classLevel = "Class 5",
        section = "A",
        academicYear = 2026L
    )

    private val stuB = StudentRecord(
        id = "stu_b",
        schoolId = "139783",
        studentNameEn = "Karim",
        classLevel = "Class 5",
        section = "A",
        academicYear = 2026L
    )

    private val stuOtherSection = StudentRecord(
        id = "stu_sec_b",
        schoolId = "139783",
        studentNameEn = "Nadia",
        classLevel = "Class 5",
        section = "B",
        academicYear = 2026L
    )

    private val stuOtherSchool = StudentRecord(
        id = "stu_a",
        schoolId = "100000",
        studentNameEn = "Other School Rahim",
        classLevel = "Class 5",
        section = "A",
        academicYear = 2026L
    )

    @Test
    fun classDiaryMatchesSchoolYearClassAndOptionalSectionOnly() {
        val classAllSections = DailyDiaryRecord(
            id = "d_cls_all",
            schoolId = "139783",
            scope = DailyDiaryScopes.CLASS,
            academicYear = 2026L,
            className = "Class 5",
            section = "",
            title = "Math Homework",
            body = "Solve page 12"
        )
        val classSectionA = classAllSections.copy(id = "d_cls_a", section = "A")
        val classYear2027 = classAllSections.copy(id = "d_cls_2027", academicYear = 2027L)

        assertTrue(DailyDiaryFilterHelper.isVisibleForStudent(classAllSections, "139783", stuA))
        assertTrue(DailyDiaryFilterHelper.isVisibleForStudent(classAllSections, "139783", stuOtherSection))
        assertFalse(DailyDiaryFilterHelper.isVisibleForStudent(classAllSections, "139783", stuOtherSchool))
        assertFalse(DailyDiaryFilterHelper.isVisibleForStudent(classAllSections, "100000", stuA))

        assertTrue(DailyDiaryFilterHelper.isVisibleForStudent(classSectionA, "139783", stuA))
        assertFalse(DailyDiaryFilterHelper.isVisibleForStudent(classSectionA, "139783", stuOtherSection))

        assertFalse(DailyDiaryFilterHelper.isVisibleForStudent(classYear2027, "139783", stuA))
    }

    @Test
    fun studentDiaryNeverLeaksToOtherStudentsOrOtherSchools() {
        val individual = DailyDiaryRecord(
            id = "d_ind_1",
            schoolId = "139783",
            scope = DailyDiaryScopes.STUDENT,
            academicYear = 2026L,
            className = "Class 5",
            section = "A",
            title = "Extra Reading",
            body = "Practice paragraph 2",
            targetStudentIds = listOf("stu_a"),
            seenByStudentIds = mapOf("stu_a" to 1700000000000L)
        )

        val visibleForA = DailyDiaryFilterHelper.filterForStudent(listOf(individual), "139783", stuA)
        val visibleForB = DailyDiaryFilterHelper.filterForStudent(listOf(individual), "139783", stuB)
        val visibleForOtherSchool = DailyDiaryFilterHelper.filterForStudent(listOf(individual), "100000", stuOtherSchool)

        assertEquals(listOf("d_ind_1"), visibleForA.map { it.id })
        assertTrue(visibleForB.isEmpty())
        assertTrue(visibleForOtherSchool.isEmpty())

        assertTrue(individual.isSeenByStudent("stu_a"))
        assertFalse(individual.isSeenByStudent("stu_b"))
    }

    @Test
    fun editDeleteGuardAndValidationEnforceSchoolAuthorAdminAndTargets() {
        val diary = DailyDiaryRecord(
            id = "d1",
            schoolId = "139783",
            scope = DailyDiaryScopes.STUDENT,
            academicYear = 2026L,
            className = "Class 5",
            title = "",
            body = "Body",
            targetStudentIds = emptyList(),
            postedByUid = "uid_teacher_1",
            postedByRole = com.example.data.model.DailyDiaryRoles.TEACHER,
            postedByPhone = "01711000001",
            postedByDeviceId = "dev_1"
        )
        assertNotNull(DailyDiaryFilterHelper.validateForSave(diary))
        assertNotNull(DailyDiaryFilterHelper.validateForSave(diary.copy(title = "Note")))
        assertNull(DailyDiaryFilterHelper.validateForSave(diary.copy(title = "Note", targetStudentIds = listOf("stu_a"))))

        assertTrue(DailyDiaryFilterHelper.canEditOrDelete(diary, "139783", isAdmin = true, actorPhone = "01800000000", actorDeviceId = "other"))
        assertTrue(DailyDiaryFilterHelper.canEditOrDelete(diary, "139783", isAdmin = false, actorPhone = "01900000000", actorDeviceId = "other", actorUid = "uid_teacher_1"))
        assertTrue(DailyDiaryFilterHelper.canEditOrDelete(diary, "139783", isAdmin = false, actorPhone = "+8801711000001", actorDeviceId = "other"))
        assertTrue(DailyDiaryFilterHelper.canEditOrDelete(diary, "139783", isAdmin = false, actorPhone = "01900000000", actorDeviceId = "dev_1"))
        assertFalse(DailyDiaryFilterHelper.canEditOrDelete(diary, "139783", isAdmin = false, actorPhone = "01900000000", actorDeviceId = "other", actorUid = "uid_other"))
        assertFalse(DailyDiaryFilterHelper.canEditOrDelete(diary, "100000", isAdmin = true, actorPhone = "01711000001", actorDeviceId = "dev_1", actorUid = "uid_teacher_1"))

        val writeMap = diary.copy(title = "Note", targetStudentIds = listOf("stu_a")).toWriteMap("139783", includeCreatedAt = true)
        assertEquals("uid_teacher_1", writeMap["postedByUid"])
        assertEquals("TEACHER", writeMap["postedByRole"])
        assertEquals("139783", writeMap["schoolId"])
    }
}
