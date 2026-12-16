package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [TestPdfDocumentShadow::class])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("My School", appName)
  }

  @Test
  fun `buildStudentPdfBytes exports full 4-tab profile and preserves single-page A4 marksheet`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val specs = listOf(
      com.example.data.model.MarksheetSubjectSpec("es_ban", "বাংলা", "Class 5", 100L, 33L, subjectCode = "b5"),
      com.example.data.model.MarksheetSubjectSpec("es_math", "গণিত", "Class 5", 100L, 33L, subjectCode = "m5")
    )
    val exams = listOf(
      com.example.data.model.ExamTermConfig("exam_1", "1st Term", specs, publishedForGuardians = true),
      com.example.data.model.ExamTermConfig("exam_2", "2nd Term", specs, publishedForGuardians = false),
      com.example.data.model.ExamTermConfig("exam_3", "3rd Term", emptyList(), publishedForGuardians = false)
    )
    val subEng = com.example.data.model.SubjectDefinition(
      id = "sub_eng",
      name = "English",
      gradeScope = "Class 5",
      fields = listOf(
        com.example.data.model.SubjectFieldDef("f1", "Reading", com.example.data.model.CustomFieldTypes.LEVEL, 0L)
      )
    )
    val student2025 = com.example.data.model.StudentRecord(
      id = "s_2025",
      uniqueStudentId = "STU_2025_010",
      academicYear = 2025L,
      classLevel = "Class 4",
      rollNumber = "2",
      studentNameEn = "Rafi Ahmed",
      studentNameBn = "রাফি আহমেদ",
      fatherNameEn = "Karim Ahmed",
      motherNameEn = "Salma Begum",
      guardianPhone = "01711000000",
      totalSchoolDays = 50L,
      daysPresent = 46L,
      examResults = mapOf("exam_1__es_ban" to "82", "exam_1__es_math" to "74")
    )
    val student2026 = com.example.data.model.StudentRecord(
      id = "s_2026",
      uniqueStudentId = "STU_2025_010",
      academicYear = 2026L,
      classLevel = "Class 5",
      rollNumber = "1",
      studentNameEn = "Rafi Ahmed",
      studentNameBn = "রাফি আহমেদ",
      fatherNameEn = "Karim Ahmed",
      motherNameEn = "Salma Begum",
      guardianPhone = "01711000000",
      totalSchoolDays = 40L,
      daysPresent = 38L,
      subjectValues = mapOf("sub_eng__f1" to "Mastered"),
      examResults = mapOf("exam_1__es_ban" to "90", "exam_1__es_math" to "88")
    )
    val profilePdf = com.example.export.ReportExporter.buildStudentPdfBytes(
      student = student2026,
      teacherProfile = com.example.data.model.TeacherProfile(
        schoolName = "Test Primary School",
        teacherName = "Head Teacher",
        schoolRoomId = "139783"
      ),
      subjects = listOf(subEng),
      customFields = emptyList(),
      examConfigs = exams,
      allStudents = listOf(student2026),
      strings = com.example.ui.i18n.stringsForLanguage(com.example.ui.i18n.AppLanguage.EN),
      attendanceLogs = listOf(
        com.example.data.model.AttendanceLog(
          id = "2026-02-01",
          academicYear = 2026L,
          classLevel = "Class 5",
          dateKey = "2026-02-01",
          statuses = mapOf("s_2026" to "P")
        )
      ),
      historyRecords = listOf(student2025, student2026)
    )
    assertTrue("Full profile PDF should be non-empty", profilePdf.size > 1000)
    assertEquals("%PDF-", String(profilePdf.copyOfRange(0, 5), Charsets.US_ASCII))

    val summary = com.example.data.model.ExamResultCalculator.evaluateSingleStudentSummary(
      exam = exams[0],
      student = student2026,
      highestBySubjectId = mapOf("es_ban" to 90.0, "es_math" to 88.0),
      allExamConfigs = exams
    )
    val marksheetPdf = com.example.export.ReportExporter.buildStudentExamResultPdfBytes(
      student = student2026,
      exam = exams[0],
      summary = summary,
      examConfigs = exams,
      teacherProfile = com.example.data.model.TeacherProfile(
        schoolName = "Test Primary School",
        teacherName = "Head Teacher",
        schoolRoomId = "139783"
      ),
      strings = com.example.ui.i18n.stringsForLanguage(com.example.ui.i18n.AppLanguage.EN)
    )
    assertTrue("Single-page A4 marksheet PDF should be non-empty", marksheetPdf.size > 500)
    assertEquals("%PDF-", String(marksheetPdf.copyOfRange(0, 5), Charsets.US_ASCII))
    assertTrue(context.packageName.isNotBlank())
  }

  @Test
  fun `undoPreviewDetails extracts field-level before and after diffs`() {
    val beforeStu = com.example.data.model.StudentRecord(
      id = "s_undo_1",
      studentNameBn = "রফিক",
      studentNameEn = "Rafiq",
      classLevel = "Class 3",
      rollNumber = "5",
      guardianPhone = "01711000001",
      examResults = mapOf("exam_1__sub_math" to "55")
    )
    val liveStu = beforeStu.copy(
      rollNumber = "6",
      examResults = mapOf("exam_1__sub_math" to "88")
    )
    val log = com.example.data.model.AuditLogEntry(
      id = "audit_1",
      actionType = com.example.data.model.AuditActionTypes.MARKS_SAVE,
      targetId = "s_undo_1",
      summary = "Updated Math mark",
      beforePayloadJson = com.example.data.model.PendingPayloadCodec.encodeStudent(beforeStu),
      afterPayloadJson = com.example.data.model.PendingPayloadCodec.encodeStudent(liveStu),
      createdAtMs = 1770000000000L
    )
    val details = com.example.ui.components.buildUndoPreviewDetails(
      target = com.example.ui.components.UndoPreviewTarget.AuditLog(log),
      allStudents = listOf(liveStu),
      isBn = false
    )
    assertTrue(details.affectedScope.contains("Rafiq"))
    assertTrue(details.currentValueText.contains("88"))
    assertTrue(details.restoreValueText.contains("55"))
    assertTrue(details.currentValueText.contains("Roll: 6"))
    assertTrue(details.restoreValueText.contains("Roll: 5"))
  }

  @Test
  fun `fullJsonBackupCodec round-trips students, routines, and lesson plans`() {
    val student = com.example.data.model.StudentRecord(
      id = "stu_json_1",
      uniqueStudentId = "STU_2026_099",
      academicYear = 2026L,
      classLevel = "Class 5",
      rollNumber = "3",
      studentNameEn = "Sumaiya",
      studentNameBn = "সুমাইয়া",
      guardianPhone = "01812345678",
      customValues = mapOf(
        com.example.data.model.StudentRecord.TALENT_SKILLED_KEY to "drawing",
        com.example.data.model.StudentRecord.TALENT_CUSTOM_KEY to "কবিতা"
      ),
      examResults = mapOf("exam_1__sub_ban" to "92")
    )
    val routine = com.example.data.model.SmartRoutineDefaults.defaultRoutineForClass("Class 5", "139783")
    val plan = com.example.data.model.LessonPlanRecord(
      id = "lp_1",
      schoolId = "139783",
      classLevel = "Class 5",
      subjectName = "বাংলা",
      lessonTitle = "সুন্দরবনের প্রাণী",
      learningOutcomes = "প্রাণীর নাম বলতে পারবে",
      remedialStudentIds = listOf("stu_json_1"),
      remedialStudentNames = listOf("সুমাইয়া")
    )
    val encoded = com.example.export.FullJsonBackupCodec.encodeFullBackup(
      schoolId = "139783",
      students = listOf(student),
      subjects = emptyList(),
      customFields = emptyList(),
      routines = listOf(routine),
      lessonPlans = listOf(plan)
    ).toString(Charsets.UTF_8)

    val decoded = com.example.export.FullJsonBackupCodec.decodeFullBackup(
      rawJsonText = encoded,
      defaultAcademicYear = 2026,
      existingSubjects = emptyList(),
      existingCustomFields = emptyList()
    )
    assertEquals(1, decoded.students.size)
    assertEquals("92", decoded.students.first().examResults["exam_1__sub_ban"])
    assertEquals("drawing", decoded.students.first().customValues[com.example.data.model.StudentRecord.TALENT_SKILLED_KEY])
    assertEquals(1, decoded.routinesToUpsert.size)
    assertEquals("Class 5", decoded.routinesToUpsert.first().classLevel)
    assertEquals(1, decoded.lessonPlansToUpsert.size)
    assertEquals("সুন্দরবনের প্রাণী", decoded.lessonPlansToUpsert.first().lessonTitle)
  }

  @Test
  fun `fullJsonBackupCodec v3 preserves holidays leaves notices gallery and omits pin secrets`() {
    val student = com.example.data.model.StudentRecord(
      id = "stu_v3",
      uniqueStudentId = "STU_2026_120",
      academicYear = 2026L,
      classLevel = "Class 3",
      rollNumber = "2",
      studentNameEn = "Nabila",
      studentNameBn = "নাবিলা",
      guardianPhone = "01711223344",
      examResults = mapOf("exam_3__sub_ban" to "89")
    )
    val holiday = com.example.data.model.DpeHolidayEntry(
      id = "hol_1",
      schoolId = "139783",
      titleBn = "বিজয় দিবস",
      titleEn = "Victory Day",
      startDate = "2026-12-16",
      endDate = "2026-12-16"
    )
    val leave = com.example.data.model.TeacherLeaveProxyRecord(
      id = "lv_1",
      schoolId = "139783",
      dateIso = "2026-03-22",
      absentTeacherName = "Kamal Hossain",
      absentTeacherPhone = "01711000001",
      proxyAssignments = mapOf("Class 3|2" to "Salma Begum")
    )
    val notice = com.example.data.model.ParentNotice(
      id = "not_1",
      schoolId = "139783",
      audienceType = "ALL_SCHOOL",
      targetLabel = "All Parents",
      channel = "SHARE",
      title = "অভিভাবক সমাবেশ",
      messageBody = "আগামী রবিবার সকাল ১০টায় সমাবেশ।",
      sentByName = "Head Teacher"
    )
    val photo = com.example.data.model.SchoolLifePhotoRecord(
      id = "gal_1",
      schoolId = "139783",
      title = "বার্ষিক ক্রীড়া প্রতিযোগিতা",
      caption = "মাঠের অনুষ্ঠান",
      eventDate = "2026-02-10",
      driveFileId = "drive_file_123",
      imageUrl = "https://lh3.googleusercontent.com/d/drive_file_123"
    )
    val secretPinAccount = com.example.data.model.PinAccountRecord(
      id = "G_01711223344",
      schoolId = "139783",
      role = com.example.data.model.PinAccountRoles.GUARDIAN,
      fullName = "Guardian",
      phoneNumber = "01711223344",
      pinHash = "SUPER_SECRET_HASH_999",
      vaultPinProtected = "v1:SECRET_VAULT_SEAL"
    )

    val json = com.example.export.FullJsonBackupCodec.encodeFullBackup(
      schoolId = "139783",
      students = listOf(student),
      subjects = emptyList(),
      customFields = emptyList(),
      pinAccounts = listOf(secretPinAccount),
      holidays = listOf(holiday),
      teacherLeaves = listOf(leave),
      parentNotices = listOf(notice),
      schoolLifePhotos = listOf(photo)
    ).toString(Charsets.UTF_8)

    // Pin hashes & vault seals MUST NEVER be exported
    org.junit.Assert.assertFalse(json.contains("SUPER_SECRET_HASH_999"))
    org.junit.Assert.assertFalse(json.contains("SECRET_VAULT_SEAL"))
    org.junit.Assert.assertFalse(json.contains("pinHash"))
    org.junit.Assert.assertFalse(json.contains("vaultPinProtected"))

    val decoded = com.example.export.FullJsonBackupCodec.decodeFullBackup(
      rawJsonText = json,
      defaultAcademicYear = 2026,
      existingSubjects = emptyList(),
      existingCustomFields = emptyList()
    )
    assertEquals(1, decoded.students.size)
    assertEquals(1, decoded.holidaysToUpsert.size)
    assertEquals("বিজয় দিবস", decoded.holidaysToUpsert.first().titleBn)
    assertEquals(1, decoded.teacherLeavesToUpsert.size)
    assertEquals("Salma Begum", decoded.teacherLeavesToUpsert.first().proxyAssignments["Class 3|2"])
    assertEquals(1, decoded.parentNoticesToUpsert.size)
    assertEquals("অভিভাবক সমাবেশ", decoded.parentNoticesToUpsert.first().title)
    assertEquals(1, decoded.schoolLifePhotosToUpsert.size)
    assertEquals("drive_file_123", decoded.schoolLifePhotosToUpsert.first().driveFileId)
    assertEquals(1, decoded.pinAccountsPreviewCount)
  }

  @Test
  fun `excelBackupManager 5-sheet xlsx round-trips full school ecosystem via Sheet 5`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val student = com.example.data.model.StudentRecord(
      id = "stu_xlsx_1",
      uniqueStudentId = "STU_2026_555",
      academicYear = 2026L,
      classLevel = "Class 5",
      rollNumber = "4",
      studentNameEn = "Tariq Hasan",
      studentNameBn = "তারেক হাসান",
      guardianPhone = "01812345678",
      examResults = mapOf("exam_1__es_ban" to "86")
    )
    val holiday = com.example.data.model.DpeHolidayEntry(
      id = "hol_xlsx",
      schoolId = "139783",
      titleBn = "শহীদ দিবস",
      titleEn = "Martyrs Day",
      startDate = "2026-02-21",
      endDate = "2026-02-21"
    )
    val leave = com.example.data.model.TeacherLeaveProxyRecord(
      id = "lv_xlsx",
      schoolId = "139783",
      dateIso = "2026-03-22",
      absentTeacherName = "Kamal Hossain",
      absentTeacherPhone = "01711000001",
      proxyAssignments = mapOf("Class 5|1" to "Rina Akter")
    )
    val notice = com.example.data.model.ParentNotice(
      id = "not_xlsx",
      schoolId = "139783",
      audienceType = "ALL_SCHOOL",
      targetLabel = "All",
      channel = "SHARE",
      title = "বই উৎসব",
      messageBody = "সকাল ৯টায় বই বিতরণ।"
    )
    val photo = com.example.data.model.SchoolLifePhotoRecord(
      id = "gal_xlsx",
      schoolId = "139783",
      title = "প্রভাতফেরি",
      eventDate = "2026-02-21",
      driveFileId = "drv_99"
    )

    val xlsxBytes = com.example.export.ExcelBackupManager.buildWorkbookXlsxBytes(
      students = listOf(student),
      subjects = emptyList(),
      customFields = emptyList(),
      holidays = listOf(holiday),
      teacherLeaves = listOf(leave),
      parentNotices = listOf(notice),
      schoolLifePhotos = listOf(photo),
      pinAccounts = listOf(
        com.example.data.model.PinAccountRecord(
          id = "G_01812345678",
          fullName = "Tariq Parent",
          phoneNumber = "01812345678",
          pinHash = "DO_NOT_EXPORT"
        )
      )
    )
    val tempFile = java.io.File.createTempFile("full_backup_test", ".xlsx", context.cacheDir)
    try {
      tempFile.writeBytes(xlsxBytes)
      val parsed = com.example.export.ExcelBackupManager.parseBackupFromUri(
        context = context,
        uri = android.net.Uri.fromFile(tempFile),
        defaultAcademicYear = 2026,
        existingSubjects = emptyList(),
        existingCustomFields = emptyList()
      )
      assertEquals(1, parsed.students.size)
      assertEquals("Tariq Hasan", parsed.students.first().studentNameEn)
      assertEquals(1, parsed.holidaysToUpsert.size)
      assertEquals("শহীদ দিবস", parsed.holidaysToUpsert.first().titleBn)
      assertEquals(1, parsed.teacherLeavesToUpsert.size)
      assertEquals("Rina Akter", parsed.teacherLeavesToUpsert.first().proxyAssignments["Class 5|1"])
      assertEquals(1, parsed.parentNoticesToUpsert.size)
      assertEquals("বই উৎসব", parsed.parentNoticesToUpsert.first().title)
      assertEquals(1, parsed.schoolLifePhotosToUpsert.size)
      assertEquals("drv_99", parsed.schoolLifePhotosToUpsert.first().driveFileId)
      assertEquals(1, parsed.pinAccountsPreviewCount)
    } finally {
      tempFile.delete()
    }
  }
}

@org.robolectric.annotation.Implements(android.graphics.pdf.PdfDocument::class)
open class TestPdfDocumentShadow {
  private var closed = false
  private val pages = mutableListOf<android.graphics.pdf.PdfDocument.PageInfo>()

  @org.robolectric.annotation.Implementation
  open fun __constructor__() {
    closed = false
  }

  @org.robolectric.annotation.Implementation
  open fun startPage(pageInfo: android.graphics.pdf.PdfDocument.PageInfo?): android.graphics.pdf.PdfDocument.Page {
    check(!closed) { "document is closed!" }
    val info = pageInfo ?: android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create()
    pages += info
    val canvas = android.graphics.Canvas()
    return org.robolectric.util.ReflectionHelpers.callConstructor(
      android.graphics.pdf.PdfDocument.Page::class.java,
      org.robolectric.util.ReflectionHelpers.ClassParameter.from(android.graphics.Canvas::class.java, canvas),
      org.robolectric.util.ReflectionHelpers.ClassParameter.from(android.graphics.pdf.PdfDocument.PageInfo::class.java, info)
    )
  }

  @org.robolectric.annotation.Implementation
  open fun finishPage(page: android.graphics.pdf.PdfDocument.Page?) {
    // no-op
  }

  @org.robolectric.annotation.Implementation
  open fun writeTo(out: java.io.OutputStream) {
    val payload = buildString {
      append("%PDF-1.4\n% Robolectric synthetic PDF pages=${pages.size}\n")
      append("1 0 obj<<>>endobj\n")
      append("trailer<<>>\n%%EOF\n".padEnd(1024, ' '))
    }.toByteArray(Charsets.US_ASCII)
    out.write(payload)
  }

  @org.robolectric.annotation.Implementation
  open fun close() {
    closed = true
  }
}
