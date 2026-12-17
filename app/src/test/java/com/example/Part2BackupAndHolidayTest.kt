package com.example

import com.example.data.model.CustomGovtPortal
import com.example.data.model.DpeHolidayEntry
import com.example.data.model.ExamDefaults
import com.example.data.model.HolidayCalendarEvaluator
import com.example.data.model.StudentRecord
import com.example.export.BackupParseResult
import com.example.export.ExcelBackupManager
import com.example.export.RestoreModuleScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class Part2BackupAndHolidayTest {

    private fun sampleStudent(): StudentRecord = StudentRecord(
        id = "doc_stu_1",
        uniqueStudentId = "STU_2026_001",
        academicYear = 2026L,
        classLevel = "Class 5",
        rollNumber = "01",
        nextYearRollNumber = "02",
        studentNameEn = "Nusrat Jahan Mim",
        studentNameBn = "নুসরাত জাহান মিম",
        fatherNameEn = "Md Karim Ahmed",
        motherNameEn = "Salma Begum",
        dateOfBirth = "24-05-2016",
        guardianPhone = "01712345678",
        photoBase64 = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/FAKE_BASE64_SHOULD_NEVER_EXPORT",
        drivePhotoFileId = "1AbCDefGhIjKlMnOpQrStUvWxYz_12345",
        drivePhotoFolderId = "folder_999",
        drivePhotoAccountEmail = "headteacher@school.edu.bd",
        totalSchoolDays = 120L,
        daysPresent = 114L,
        promotionStatus = "Promoted",
        customValues = mapOf(
            "cf_govt_shift" to "1st Shift (১ম শিফট)",
            "cf_govt_brn" to "20161234567890123",
            "cf_govt_mfs_provider" to "bKash (বিকাশ)",
            "cf_govt_mfs_number" to "01712345678"
        ),
        examResults = mapOf(
            "term1__sub_bangla__final" to "86",
            "term3__sub_math__final" to "92"
        )
    )

    private fun readZipTextEntries(xlsxBytes: ByteArray): Map<String, String> {
        val out = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    out[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                }
                entry = zip.nextEntry
            }
        }
        return out
    }

    @Test
    fun `all excel backup modules exclude base64 images and put Student ID in column A`() {
        val student = sampleStudent()
        val exams = ExamDefaults.defaultThreeExams()
        val customPortal = CustomGovtPortal(
            id = "p_custom_1",
            name = "Upazila Education Portal",
            url = "https://dpe.portal.gov.bd"
        )

        val mod1 = ExcelBackupManager.buildModule1ProfilesXlsxBytes(listOf(student))
        val mod2 = ExcelBackupManager.buildModule2PhotoLinksXlsxBytes(listOf(student))
        val mod3 = ExcelBackupManager.buildModule3ExamsXlsxBytes(listOf(student), exams)
        val mod4 = ExcelBackupManager.buildModule4OfficeAttendanceXlsxBytes(
            students = listOf(student),
            customPortals = listOf(customPortal),
            holidays = listOf(
                DpeHolidayEntry(
                    id = "hol_1",
                    titleBn = "স্বাধীনতা দিবস",
                    titleEn = "Independence Day",
                    startDate = "2026-03-26",
                    endDate = "2026-03-26"
                )
            )
        )
        val full = ExcelBackupManager.buildWorkbookXlsxBytes(
            students = listOf(student),
            subjects = emptyList(),
            customFields = emptyList()
        )

        listOf(mod1, mod2, mod3, mod4, full).forEach { bytes ->
            val entries = readZipTextEntries(bytes)
            assertFalse("XLSX must never contain raw data:image Base64 strings", entries.values.any {
                it.contains("data:image", ignoreCase = true) ||
                    it.contains("FAKE_BASE64_SHOULD_NEVER_EXPORT")
            })
        }

        val mod1Parsed = ExcelBackupManager.parseRawWorkbookFromBytes(mod1, 2026, emptyList(), emptyList())
        assertTrue(mod1Parsed.isNativeMySchoolBackup)
        assertEquals(setOf(RestoreModuleScope.PROFILES), mod1Parsed.nativeBackupResult?.restoreScopes)
        assertEquals("Student ID", mod1Parsed.sheets.first().rows.first().first())
        assertEquals("STU_2026_001", mod1Parsed.nativeBackupResult?.students?.first()?.uniqueStudentId)

        val mod2Parsed = ExcelBackupManager.parseRawWorkbookFromBytes(mod2, 2026, emptyList(), emptyList())
        assertEquals(setOf(RestoreModuleScope.PHOTO_LINKS), mod2Parsed.nativeBackupResult?.restoreScopes)
        assertEquals("Student ID", mod2Parsed.sheets.first().rows.first().first())
        val restoredPhotoStu = mod2Parsed.nativeBackupResult?.students?.first()!!
        assertEquals("STU_2026_001", restoredPhotoStu.uniqueStudentId)
        assertEquals("1AbCDefGhIjKlMnOpQrStUvWxYz_12345", restoredPhotoStu.drivePhotoFileId)

        val mod3Parsed = ExcelBackupManager.parseRawWorkbookFromBytes(mod3, 2026, emptyList(), emptyList())
        assertEquals(setOf(RestoreModuleScope.EXAM_MARKS), mod3Parsed.nativeBackupResult?.restoreScopes)
        assertEquals("Student ID", mod3Parsed.sheets.first().rows.first().first())
        assertEquals("86", mod3Parsed.nativeBackupResult?.students?.first()?.examResults?.get("term1__sub_bangla__final"))

        val mod4Parsed = ExcelBackupManager.parseRawWorkbookFromBytes(mod4, 2026, emptyList(), emptyList())
        assertEquals(setOf(RestoreModuleScope.OFFICE_ATTENDANCE), mod4Parsed.nativeBackupResult?.restoreScopes)
        assertEquals("Student ID", mod4Parsed.sheets.first().rows.first().first())
        assertEquals(114L, mod4Parsed.nativeBackupResult?.students?.first()?.daysPresent)
        assertEquals(1, mod4Parsed.nativeBackupResult?.customPortalsToUpsert?.size)
        assertEquals("https://dpe.portal.gov.bd", mod4Parsed.nativeBackupResult?.customPortalsToUpsert?.first()?.url)
    }

    @Test
    fun `mergeStudentForRestore and combineBackupParseResults preserve untouched module fields by Student ID`() {
        val existing = sampleStudent()

        // Updating only Photo Links should preserve existing finalized marks, attendance, and profile info
        val incomingPhotoOnly = StudentRecord(
            uniqueStudentId = "STU_2026_001",
            drivePhotoFileId = "NEW_DRIVE_FILE_ID_987654321",
            drivePhotoFolderId = "new_folder_1",
            drivePhotoAccountEmail = "new@school.edu.bd"
        )
        val mergedAfterPhoto = ExcelBackupManager.mergeStudentForRestore(
            existing = existing,
            incoming = incomingPhotoOnly,
            scopes = setOf(RestoreModuleScope.PHOTO_LINKS)
        )
        assertEquals("NEW_DRIVE_FILE_ID_987654321", mergedAfterPhoto.drivePhotoFileId)
        assertEquals("86", mergedAfterPhoto.examResults["term1__sub_bangla__final"])
        assertEquals(114L, mergedAfterPhoto.daysPresent)
        assertEquals("Nusrat Jahan Mim", mergedAfterPhoto.studentNameEn)

        // Combining multiple partial modular backup results merges cleanly by uniqueStudentId
        val partProfiles = BackupParseResult(
            students = listOf(
                StudentRecord(
                    uniqueStudentId = "STU_2026_001",
                    academicYear = 2026L,
                    classLevel = "Class 5",
                    rollNumber = "01",
                    studentNameEn = "Nusrat Jahan Mim Updated"
                )
            ),
            subjectsToUpsert = emptyList(),
            customFieldsToUpsert = emptyList(),
            formatLabel = "Profiles",
            restoreScopes = setOf(RestoreModuleScope.PROFILES)
        )
        val partExams = BackupParseResult(
            students = listOf(
                StudentRecord(
                    uniqueStudentId = "STU_2026_001",
                    academicYear = 2026L,
                    classLevel = "Class 5",
                    rollNumber = "01",
                    examResults = mapOf("term1__sub_bangla__final" to "95")
                )
            ),
            subjectsToUpsert = emptyList(),
            customFieldsToUpsert = emptyList(),
            formatLabel = "Exam Marks",
            restoreScopes = setOf(RestoreModuleScope.EXAM_MARKS)
        )
        val combined = ExcelBackupManager.combineBackupParseResults(listOf(partProfiles, partExams))
        assertEquals(1, combined.students.size)
        assertEquals(setOf(RestoreModuleScope.PROFILES, RestoreModuleScope.EXAM_MARKS), combined.restoreScopes)
        assertEquals("Nusrat Jahan Mim Updated", combined.students.first().studentNameEn)
        assertEquals("95", combined.students.first().examResults["term1__sub_bangla__final"])
    }

    @Test
    fun `drive photo url round-trip and bulk holiday spreadsheet table parsing work accurately`() {
        val url = ExcelBackupManager.directDrivePhotoUrl("1AbCDefGhIjKlMnOpQrStUvWxYz")
        assertEquals("https://lh3.googleusercontent.com/d/1AbCDefGhIjKlMnOpQrStUvWxYz", url)
        assertEquals("1AbCDefGhIjKlMnOpQrStUvWxYz", ExcelBackupManager.extractDriveFileIdFromUrl(url))
        assertEquals("", ExcelBackupManager.extractDriveFileIdFromUrl("data:image/jpeg;base64,ABC"))

        val holidaySheet = listOf(
            "DPE_Holidays" to listOf(
                listOf("Start Date", "End Date", "Title BN", "Title EN"),
                listOf("2026-02-21", "", "শহীদ দিবস", "International Mother Language Day"),
                listOf("17-03-2026", "26-03-2026", "ঈদুল ফিতর", "Eid-ul-Fitr")
            )
        )
        val parsed = HolidayCalendarEvaluator.parseHolidaysFromTables(holidaySheet, "139783")
        assertEquals(2, parsed.size)
        assertEquals("2026-02-21", parsed[0].startDate)
        assertEquals("2026-02-21", parsed[0].endDate)
        assertEquals("2026-03-17", parsed[1].startDate)
        assertEquals("2026-03-26", parsed[1].endDate)
        assertTrue(parsed[1].coversDate("2026-03-21"))
        assertEquals("2026-03-17", HolidayCalendarEvaluator.formatUtcMillisToIso(1773705600000L))
    }
}
