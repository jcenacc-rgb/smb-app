package com.example

import com.example.data.model.AttendanceLog
import com.example.data.model.CustomFieldDef
import com.example.data.model.CustomFieldTypes
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamTermConfig
import com.example.data.model.GovtPortalHelper
import com.example.data.model.GovtPortalType
import com.example.data.model.MarksheetSubjectSpec
import com.example.data.model.ScholarshipAwardStatuses
import com.example.data.model.SchoolDefaults
import com.example.data.model.SchoolWorkspace
import com.example.data.model.StudentRecord
import com.example.export.ExcelBackupManager
import com.example.export.ExcelColumnRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GovtPortalAndImportTest {

    @Test
    fun `displaySchoolCode defaults cleanly while background schoolId remains untouched`() {
        val ws = SchoolWorkspace(
            id = "OLD_ROOM_99",
            schoolId = "OLD_ROOM_99",
            displaySchoolCode = "",
            emisCode = "",
            schoolName = "Sreepur Masjid Bari GPS"
        )
        assertEquals("OLD_ROOM_99", ws.schoolId)
        assertEquals(SchoolDefaults.SCHOOL_CODE, ws.effectiveDisplaySchoolCode())
        assertEquals(SchoolDefaults.EMIS_CODE, ws.effectiveEmisCode())

        val profile = ws.toTeacherProfileView("Head Teacher")
        assertEquals("OLD_ROOM_99", profile.schoolRoomId)
        assertEquals(SchoolDefaults.SCHOOL_CODE, profile.displaySchoolCode)
        assertEquals(SchoolDefaults.EMIS_CODE, profile.emisCode)
    }

    @Test
    fun `readiness resolves existing custom field aliases without duplicating fields`() {
        val existingCustom = listOf(
            CustomFieldDef(id = "custom_1", category = "Birth & Health", label = "Student BRN Number", fieldType = CustomFieldTypes.TEXT),
            CustomFieldDef(id = "custom_2", category = "Birth & Health", label = "Gender", fieldType = CustomFieldTypes.TEXT),
            CustomFieldDef(id = "custom_3", category = "Birth & Health", label = "Religion", fieldType = CustomFieldTypes.TEXT),
            CustomFieldDef(id = "custom_4", category = "Family", label = "Mother NID", fieldType = CustomFieldTypes.TEXT)
        )
        val student = StudentRecord(
            id = "s1",
            studentNameEn = "Rafi Ahmed",
            fatherNameEn = "Karim Ahmed",
            motherNameEn = "Salma Begum",
            dateOfBirth = "2017-05-10",
            guardianPhone = "01712345678",
            address = "Sreepur",
            rollNumber = "01",
            classLevel = "Class 4",
            customValues = mapOf(
                "custom_1" to "20171234567890123",
                "custom_2" to "Male",
                "custom_3" to "Islam",
                "custom_4" to "1990123456789"
            )
        )

        val readiness = GovtPortalHelper.evaluateReadiness(
            student = student,
            portal = GovtPortalType.STIPEND,
            year = 2026,
            existingCustomFields = existingCustom
        )
        assertTrue("Expected student with existing aliased fields to be ready, missing: ${readiness.missingItems}", readiness.isReady)

        // Updating BRN should update existing field id 'custom_1' without creating duplicate key
        val updated = GovtPortalHelper.withPortalFieldUpdated(
            student = student,
            spec = GovtPortalHelper.PRESET_FIELDS.first { it.id == "cf_govt_brn" },
            newValue = "20179999999999999",
            existingCustomFields = existingCustom
        )
        assertEquals("20179999999999999", updated.customValue("custom_1"))
        assertEquals("", updated.customValue("cf_govt_brn"))
    }

    @Test
    fun `portal export csv and xlsx preserve leading zeros and 17 digit BRN`() {
        val student = StudentRecord(
            id = "s2",
            studentNameEn = "Nusrat Jahan",
            fatherNameEn = "Habibullah",
            motherNameEn = "Ayesha",
            dateOfBirth = "2016-02-14",
            guardianPhone = "01811223344",
            address = "Sreepur",
            rollNumber = "02",
            classLevel = "Class 5",
            customValues = mapOf(
                "cf_govt_brn" to "20161234567890123",
                "cf_govt_gender" to "Female",
                "cf_govt_religion" to "Islam",
                "cf_govt_blood_group" to "O+"
            )
        )
        val ws = SchoolWorkspace(
            schoolId = "OLD_ID",
            displaySchoolCode = "139783",
            emisCode = "91411 070 804",
            schoolName = "Sreepur Masjid Bari GPS"
        )
        val csv = GovtPortalHelper.buildPortalCsvBytes(
            students = listOf(student),
            portal = GovtPortalType.CUB_SCOUT,
            year = 2026,
            workspace = ws,
            existingCustomFields = emptyList()
        ).toString(Charsets.UTF_8)

        assertTrue(csv.contains("139783"))
        assertTrue(csv.contains("91411 070 804"))
        assertTrue(csv.contains("20161234567890123"))
        assertTrue(csv.contains("01811223344"))

        val xlsx = GovtPortalHelper.buildPortalXlsxBytes(
            students = listOf(student),
            portal = GovtPortalType.CUB_SCOUT,
            year = 2026,
            workspace = ws,
            existingCustomFields = emptyList()
        )
        assertTrue(xlsx.size > 200)
        assertEquals(0x50.toByte(), xlsx[0])
        assertEquals(0x4B.toByte(), xlsx[1])
    }

    @Test
    fun `submission toggle preserves existing overview comment and marks portal status`() {
        val base = StudentRecord(id = "s3").withOverviewComment("Fluent reader")
        val marked = GovtPortalHelper.withSubmissionStatus(base, GovtPortalType.STIPEND, 2026, true)
        assertTrue(GovtPortalHelper.isSubmitted(marked, GovtPortalType.STIPEND, 2026))
        assertFalse(GovtPortalHelper.isSubmitted(marked, GovtPortalType.CUB_SCOUT, 2026))
        assertEquals("Fluent reader", marked.overviewComment())
    }

    @Test
    fun `excel header guesser distinguishes birth registration number from date of birth`() {
        assertEquals(ExcelColumnRole.CUSTOM_TEXT_FIELD, ExcelBackupManager.guessColumnRole("Birth Registration No (BRN)"))
        assertEquals(ExcelColumnRole.CUSTOM_TEXT_FIELD, ExcelBackupManager.guessColumnRole("জন্ম নিবন্ধন নম্বর"))
        assertEquals(ExcelColumnRole.DATE_OF_BIRTH, ExcelBackupManager.guessColumnRole("Date of Birth"))
        assertEquals(ExcelColumnRole.DATE_OF_BIRTH, ExcelBackupManager.guessColumnRole("জন্ম তারিখ"))
    }

    @Test
    fun `primary scholarship evaluates eligibility subject marks and exports csv xlsx tsv`() {
        val examConfigs = listOf(
            ExamTermConfig(
                examId = "exam_1",
                title = "১ম প্রান্তিক",
                subjects = listOf(
                    MarksheetSubjectSpec(subjectId = "sub_ban", subjectName = "বাংলা", fullMarks = 100L),
                    MarksheetSubjectSpec(subjectId = "sub_eng", subjectName = "English", fullMarks = 100L),
                    MarksheetSubjectSpec(subjectId = "sub_math", subjectName = "গণিত", fullMarks = 100L)
                )
            ),
            ExamDefaults.defaultThreeExams()[1],
            ExamDefaults.defaultThreeExams()[2]
        )
        val eligibleStudent = StudentRecord(
            id = "sch_1",
            uniqueStudentId = "SMB-2026-0001",
            studentNameEn = "Tasnim Tabassum",
            studentNameBn = "তাসনিম তাবাসসুম",
            fatherNameEn = "Kamrul Islam",
            motherNameEn = "Nasrin Akter",
            dateOfBirth = "2015-03-12",
            guardianPhone = "01711002233",
            address = "Sreepur",
            rollNumber = "01",
            classLevel = "Class 5",
            academicYear = 2026L,
            totalSchoolDays = 100L,
            daysPresent = 90L,
            customValues = mapOf(
                "cf_govt_brn" to "20151234567890123",
                "cf_govt_gender" to "Female",
                "cf_govt_religion" to "Islam"
            ),
            examResults = mapOf(
                "exam_1__sub_ban" to "88",
                "exam_1__sub_eng" to "84",
                "exam_1__sub_math" to "92"
            )
        )
        val noMarksStudent = StudentRecord(
            id = "sch_2",
            uniqueStudentId = "SMB-2026-0002",
            studentNameEn = "Imran Hossain",
            fatherNameEn = "Jamal",
            motherNameEn = "Rina",
            dateOfBirth = "2015-08-01",
            guardianPhone = "01811002233",
            address = "Sreepur",
            rollNumber = "02",
            classLevel = "Class 5",
            academicYear = 2026L,
            totalSchoolDays = 0L,
            daysPresent = 0L
        )

        val readiness = GovtPortalHelper.evaluateReadiness(
            student = eligibleStudent,
            portal = GovtPortalType.PRIMARY_SCHOLARSHIP,
            year = 2026,
            existingCustomFields = emptyList()
        )
        assertTrue("Primary Scholarship should not require NID/Blood/MFS: ${readiness.missingItems}", readiness.isReady)

        val eval1 = GovtPortalHelper.evaluateScholarshipCandidate(
            student = eligibleStudent,
            attendanceLogs = emptyList<AttendanceLog>(),
            examConfigs = examConfigs,
            minExamPct = 70,
            minAttendancePct = 75,
            year = 2026
        )
        assertTrue(eval1.hasExamData)
        assertEquals(88, eval1.examPct)
        assertEquals(264.0, eval1.totalObtained, 0.01)
        assertEquals(90, eval1.attendancePct)
        assertTrue(eval1.autoEligible)
        assertTrue(eval1.isSelectedCandidate)

        val eval2 = GovtPortalHelper.evaluateScholarshipCandidate(
            student = noMarksStudent,
            attendanceLogs = emptyList(),
            examConfigs = examConfigs,
            minExamPct = 70,
            minAttendancePct = 75,
            year = 2026
        )
        assertFalse(eval2.hasExamData)
        assertEquals(0, eval2.examPct)
        assertFalse(eval2.isSelectedCandidate)

        val manualIncluded = noMarksStudent.withScholarshipCandidateOverride(2026, true)
        val eval2Manual = GovtPortalHelper.evaluateScholarshipCandidate(
            student = manualIncluded,
            attendanceLogs = emptyList(),
            examConfigs = examConfigs,
            minExamPct = 70,
            minAttendancePct = 75,
            year = 2026
        )
        assertTrue(eval2Manual.isSelectedCandidate)

        val ws = SchoolWorkspace(schoolId = "SMB", displaySchoolCode = "139783", emisCode = "91411 070 804")
        val csv = GovtPortalHelper.buildPortalCsvBytes(
            students = listOf(eligibleStudent),
            portal = GovtPortalType.PRIMARY_SCHOLARSHIP,
            year = 2026,
            workspace = ws,
            existingCustomFields = emptyList(),
            examConfigs = examConfigs
        ).toString(Charsets.UTF_8)
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("SMB-2026-0001"))
        assertTrue(csv.contains("বাংলা Marks"))
        assertTrue(csv.contains("264"))
        assertTrue(csv.contains("88%"))

        val tsv = GovtPortalHelper.buildScholarshipClipboardTable(
            students = listOf(eligibleStudent),
            year = 2026,
            workspace = ws,
            existingCustomFields = emptyList(),
            examConfigs = examConfigs
        )
        assertTrue(tsv.contains("\t"))
        assertTrue(tsv.contains("Tasnim Tabassum"))

        val xlsx = GovtPortalHelper.buildPortalXlsxBytes(
            students = listOf(eligibleStudent),
            portal = GovtPortalType.PRIMARY_SCHOLARSHIP,
            year = 2026,
            workspace = ws,
            existingCustomFields = emptyList(),
            examConfigs = examConfigs
        )
        assertTrue(xlsx.size > 200)
        assertEquals(0x50.toByte(), xlsx[0])
        assertEquals(0x4B.toByte(), xlsx[1])
    }

    @Test
    fun `scholarship result reverse import matches students detects tiers skips fail rows and builds badges`() {
        val stu1 = StudentRecord(
            id = "s_uid",
            uniqueStudentId = "SMB-2026-0010",
            studentNameEn = "Mahia Rahman",
            classLevel = "Class 5",
            rollNumber = "01",
            academicYear = 2026L
        )
        val stu2 = StudentRecord(
            id = "s_brn",
            uniqueStudentId = "SMB-2026-0011",
            studentNameEn = "Tanvir Hasan",
            classLevel = "Class 5",
            rollNumber = "02",
            academicYear = 2026L,
            customValues = mapOf("cf_govt_brn" to "20159876543210987")
        )
        val stu3 = StudentRecord(
            id = "s_roll",
            studentNameEn = "Nadia Islam",
            classLevel = "Class 5",
            rollNumber = "03",
            academicYear = 2026L
        )
        val stu4 = StudentRecord(
            id = "s_fail",
            uniqueStudentId = "SMB-2026-0014",
            studentNameEn = "Karim Mia",
            classLevel = "Class 5",
            rollNumber = "04",
            academicYear = 2026L
        )

        val importedSheet = listOf(
            listOf("Unique Student ID", "BRN", "Class", "Roll No", "Student Name (EN)", "Scholarship Result", "Scholarship Roll/Merit"),
            listOf("SMB-2026-0010", "", "Class 5", "1", "Mahia Rahman", "Talentpool (ট্যালেন্টপুল)", "Merit-55101"),
            listOf("", "20159876543210987", "Class 5", "2", "Tanvir Hasan", "সাধারণ বৃত্তি (General)", "Merit-55109"),
            listOf("", "", "Class 5", "03", "Nadia Islam", "বৃত্তিপ্রাপ্ত (Selected)", ""),
            listOf("SMB-2026-0014", "", "Class 5", "04", "Karim Mia", "Not Selected", ""),
            listOf("UNKNOWN-99", "", "Class 5", "99", "Ghost Student", "Talentpool", "")
        )

        val preview = GovtPortalHelper.parseScholarshipResultFromTables(
            sheets = listOf("ScholarshipResult" to importedSheet),
            candidates = listOf(stu1, stu2, stu3, stu4),
            year = 2026,
            existingCustomFields = emptyList()
        )

        assertEquals(3, preview.matchedSelections.size)
        assertEquals(1, preview.rejectedOrNegativeRows)
        assertEquals(1, preview.unmatchedLabels.size)

        val m1 = preview.matchedSelections[0]
        assertEquals("s_uid", m1.student.id)
        assertEquals("Unique ID", m1.matchedBy)
        assertEquals(ScholarshipAwardStatuses.TALENTPOOL, m1.awardStatus)
        assertEquals("Merit-55101", m1.meritNote)

        val m2 = preview.matchedSelections[1]
        assertEquals("s_brn", m2.student.id)
        assertEquals("17-digit BRN", m2.matchedBy)
        assertEquals(ScholarshipAwardStatuses.GENERAL, m2.awardStatus)

        val m3 = preview.matchedSelections[2]
        assertEquals("s_roll", m3.student.id)
        assertEquals("Class & Roll", m3.matchedBy)
        assertEquals(ScholarshipAwardStatuses.SELECTED, m3.awardStatus)

        val awarded1 = stu1.withScholarshipAward(2026, m1.awardStatus, m1.meritNote)
        assertTrue(awarded1.isScholarshipSelected(2026))
        assertTrue(awarded1.scholarshipBadgeText(isBangla = true, year = 2026).contains("ট্যালেন্টপুল"))
        assertTrue(awarded1.scholarshipBadgeText(isBangla = false, year = 2026).contains("Talentpool"))
        assertTrue(awarded1.scholarshipBadgeText(isBangla = false, year = 2026).contains("Merit-55101"))
    }

    @Test
    fun `formatDobForPortals adapts cleanly between DD-MM-YYYY DD_MM_YYYY and YYYY-MM-DD`() {
        val fromDmy = GovtPortalHelper.formatDobForPortals("24-05-2016")
        assertEquals("24-05-2016", fromDmy.ddMmYyyy)
        assertEquals("2016-05-24", fromDmy.yyyyMmDd)
        assertEquals("24/05/2016", fromDmy.ddMmYyyySlash)

        val fromSlashSingle = GovtPortalHelper.formatDobForPortals("4/7/2015")
        assertEquals("04-07-2015", fromSlashSingle.ddMmYyyy)
        assertEquals("2015-07-04", fromSlashSingle.yyyyMmDd)
        assertEquals("04/07/2015", fromSlashSingle.ddMmYyyySlash)

        val fromYmd = GovtPortalHelper.formatDobForPortals("2016-05-24")
        assertEquals("24-05-2016", fromYmd.ddMmYyyy)
        assertEquals("2016-05-24", fromYmd.yyyyMmDd)
        assertEquals("24/05/2016", fromYmd.ddMmYyyySlash)

        val fromBangla = GovtPortalHelper.formatDobForPortals("২৪-০৫-২০১৬")
        assertEquals("24-05-2016", fromBangla.ddMmYyyy)
        assertEquals("2016-05-24", fromBangla.yyyyMmDd)

        val blank = GovtPortalHelper.formatDobForPortals("   ")
        assertEquals("", blank.ddMmYyyy)
        assertEquals("", blank.yyyyMmDd)
    }
}
