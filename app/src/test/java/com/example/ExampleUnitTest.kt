package com.example

import com.example.data.model.ExamTermConfig
import com.example.data.model.GradeScopes
import com.example.data.model.MarksheetSubjectSpec
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.data.model.SubjectFieldDef
import com.example.ui.components.computeCopyClassToAllExamsImpacts
import com.example.ui.components.computeMarksheetChangeImpacts
import com.example.ui.components.computeSubjectFieldImpacts
import org.junit.Assert.*
import org.junit.Test

/**
 * Local unit tests for core school data models, per-class subject isolation, and ripple-impact warnings.
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun marksheetSubject_scopedExcluding_preservesOtherClassesAndOriginalId() {
    val sharedScience = MarksheetSubjectSpec(
      subjectId = "es_science_1",
      subjectName = "Science",
      classScope = GradeScopes.ALL_CLASSES,
      fullMarks = 100L,
      passMarks = 33L
    )

    assertTrue(sharedScience.appliesToClass("Class 1"))
    assertTrue(sharedScience.appliesToClass("Class 4"))

    val withoutClass1 = sharedScience.scopedExcluding("Class 1")
    assertNotNull(withoutClass1)
    assertEquals("es_science_1", withoutClass1!!.subjectId)
    assertFalse(withoutClass1.appliesToClass("Class 1"))
    assertTrue(withoutClass1.appliesToClass("Class 2"))
    assertTrue(withoutClass1.appliesToClass("Class 4"))
    assertTrue(withoutClass1.appliesToClass("Class 5"))

    val singleOnly = MarksheetSubjectSpec(
      subjectId = "es_c1",
      subjectName = "Bangla",
      classScope = "Class 1"
    )
    assertNull(singleOnly.scopedExcluding("Class 1"))
  }

  @Test
  fun subjectDefinition_scopedExcluding_fitsFirestoreLengthLimit() {
    val shared = SubjectDefinition(
      id = "sub_1",
      name = "English",
      gradeScope = GradeScopes.ALL_CLASSES
    )
    val withoutPre = shared.scopedExcluding("Pre-Primary")
    assertNotNull(withoutPre)
    assertFalse(withoutPre!!.appliesToClass("Pre-Primary"))
    assertTrue(withoutPre.appliesToClass("Class 1"))
    assertTrue(withoutPre.appliesToClass("Class 4"))
    assertTrue(withoutPre.gradeScope.length <= 60)
  }

  @Test
  fun changeImpactAnalyzer_detectsCrossClassAndSavedMarkImpacts() {
    val specC4 = MarksheetSubjectSpec(
      subjectId = "es_c4_sci",
      subjectName = "Science",
      classScope = "Class 4",
      fullMarks = 100L,
      passMarks = 33L
    )
    val specC1 = MarksheetSubjectSpec(
      subjectId = "es_c1_ban",
      subjectName = "Bangla",
      classScope = "Class 1",
      fullMarks = 100L,
      passMarks = 33L
    )
    val original = listOf(
      ExamTermConfig(examId = "exam_1", title = "1st Term", subjects = listOf(specC1, specC4)),
      ExamTermConfig(examId = "exam_2", title = "2nd Term", subjects = listOf(specC1))
    )
    // User modified exam title AND edited Class 4's full marks while viewing Class 1
    val updated = listOf(
      ExamTermConfig(
        examId = "exam_1",
        title = "First Terminal",
        subjects = listOf(specC1, specC4.copy(fullMarks = 50L, passMarks = 17L))
      ),
      ExamTermConfig(examId = "exam_2", title = "2nd Term", subjects = listOf(specC1))
    )
    val students = listOf(
      StudentRecord(
        id = "stu_c4",
        classLevel = "Class 4",
        studentNameBn = "Rahim",
        examResults = mapOf("exam_1__es_c4_sci" to "82")
      )
    )

    val impacts = computeMarksheetChangeImpacts(
      original = original,
      updated = updated,
      activeClass = "Class 1",
      allStudents = students,
      isBn = false
    )
    assertTrue(impacts.any { it.title.contains("Exam Title Changed") })
    assertTrue(impacts.any { it.title.contains("Class 4") })
    assertTrue(impacts.any { it.title.contains("Results Recalculated") })
  }

  @Test
  fun copyClassToAllExamsAndSharedSubjectField_listOtherAffectedPlaces() {
    val exams = listOf(
      ExamTermConfig(
        examId = "exam_1",
        title = "Term 1",
        subjects = listOf(MarksheetSubjectSpec("es_1", "Bangla", "Class 1", 100L, 33L))
      ),
      ExamTermConfig(
        examId = "exam_2",
        title = "Term 2",
        subjects = listOf(MarksheetSubjectSpec("es_old", "Drawing", "Class 1", 50L, 17L))
      )
    )
    val stuC1 = StudentRecord(
      id = "s1",
      classLevel = "Class 1",
      examResults = mapOf("exam_2__es_old" to "45")
    )
    val copyImpacts = computeCopyClassToAllExamsImpacts(
      exams = exams,
      sourceExamIdx = 0,
      activeClass = "Class 1",
      allStudents = listOf(stuC1),
      isBn = false
    )
    assertTrue(copyImpacts.any { it.title.contains("Exam 2") })
    assertTrue(copyImpacts.any { it.title.contains("Drawing") })

    val sharedSubject = SubjectDefinition(
      id = "sub_shared",
      name = "English",
      gradeScope = "Class 1, Class 4",
      fields = listOf(SubjectFieldDef("f1", "Reading", "number", 20L))
    )
    val stuC4 = StudentRecord(
      id = "s4",
      classLevel = "Class 4",
      subjectValues = mapOf("sub_shared__f1" to "18")
    )
    val fieldImpacts = computeSubjectFieldImpacts(
      subject = sharedSubject,
      activeClass = "Class 1",
      actionLabelEn = "Editing field 'Reading'",
      actionLabelBn = "ফিল্ড এডিট",
      targetField = sharedSubject.fields.first(),
      allStudents = listOf(stuC1, stuC4),
      isBn = false
    )
    assertTrue(fieldImpacts.any { it.detail.contains("Class 4") })
    assertTrue(fieldImpacts.any { it.title.contains("Saved Data") })
  }

  @Test
  fun moveSubjectForClassInList_reordersOnlySelectedClass() {
    val c1Bangla = MarksheetSubjectSpec("es_1", "Bangla", "Class 1", 100L, 33L)
    val c4Sci = MarksheetSubjectSpec("es_4", "Science", "Class 4", 100L, 33L)
    val c1Math = MarksheetSubjectSpec("es_2", "Math", "Class 1", 100L, 33L)
    val list = listOf(c1Bangla, c4Sci, c1Math)

    val movedUp = com.example.ui.components.moveSubjectForClassInList(
      subjectsList = list,
      activeClass = "Class 1",
      subjectId = "es_2",
      direction = -1
    )
    assertEquals(listOf("es_2", "es_1"), movedUp.filter { it.appliesToClass("Class 1") }.map { it.subjectId })
    assertEquals(listOf("es_4"), movedUp.filter { it.appliesToClass("Class 4") }.map { it.subjectId })
  }

  @Test
  fun syncClassOrderAcrossAllExams_preservesAllIdsAndOtherClasses() {
    val c4Sci = MarksheetSubjectSpec("es_c4_sci", "Science", "Class 4", 100L, 33L)
    val e1 = ExamTermConfig(
      examId = "exam_1",
      title = "Term 1",
      subjects = listOf(
        MarksheetSubjectSpec("es_1_math", "Math", "Class 1", 100L, 33L),
        c4Sci,
        MarksheetSubjectSpec("es_1_ban", "Bangla", "Class 1", 100L, 33L)
      )
    )
    val e2 = ExamTermConfig(
      examId = "exam_2",
      title = "Term 2",
      subjects = listOf(
        MarksheetSubjectSpec("es_2_ban", "Bangla", "Class 1", 100L, 33L),
        MarksheetSubjectSpec("es_2_math", "Math", "Class 1", 100L, 33L),
        MarksheetSubjectSpec("es_2_eng", "English", "Class 1", 50L, 17L)
      )
    )

    val synced = com.example.ui.components.syncClassOrderAcrossAllExams(
      exams = listOf(e1, e2),
      sourceExamIdx = 0,
      activeClass = "Class 1"
    )
    // Exam 2 Class 1 now matches Exam 1's Math -> Bangla order, keeping its own IDs & extra English subject
    val e2Class1 = synced[1].subjects.filter { it.appliesToClass("Class 1") }
    assertEquals(listOf("es_2_math", "es_2_ban", "es_2_eng"), e2Class1.map { it.subjectId })
    assertEquals(listOf("es_c4_sci"), synced[0].subjects.filter { it.appliesToClass("Class 4") }.map { it.subjectId })
  }

  @Test
  fun relinkSubjectToSavedIdInList_isolatesActiveClassInPlace() {
    val shared = MarksheetSubjectSpec("es_new", "Bangla", GradeScopes.ALL_CLASSES, 100L, 33L)
    val math = MarksheetSubjectSpec("es_m", "Math", "Class 4", 100L, 33L)
    val updated = com.example.ui.components.relinkSubjectToSavedIdInList(
      subjectsList = listOf(shared, math),
      activeClass = "Class 4",
      targetSpec = shared,
      savedSubjectId = "es_old_c4"
    )
    val c4List = updated.filter { it.appliesToClass("Class 4") }
    assertEquals(listOf("es_old_c4", "es_m"), c4List.map { it.subjectId })
    val c1List = updated.filter { it.appliesToClass("Class 1") }
    assertEquals(listOf("es_new"), c1List.map { it.subjectId })
  }

  @Test
  fun moveSharedSubjectInClass1_neverAltersClass4OrderOrMarks_andPreservesClass1Marks() {
    val sharedBangla = MarksheetSubjectSpec("es_ban", "Bangla", GradeScopes.ALL_CLASSES, 100L, 33L)
    val sharedMath = MarksheetSubjectSpec("es_math", "Math", GradeScopes.ALL_CLASSES, 100L, 33L)
    val initialList = listOf(sharedBangla, sharedMath)

    val stuC1 = StudentRecord(
      id = "s1",
      classLevel = "Class 1",
      rollNumber = "1",
      studentNameBn = "Amina",
      examResults = mapOf("exam_1__es_ban" to "85", "exam_1__es_math" to "90")
    )
    val stuC4 = StudentRecord(
      id = "s4",
      classLevel = "Class 4",
      rollNumber = "1",
      studentNameBn = "Rafi",
      examResults = mapOf("exam_1__es_ban" to "75", "exam_1__es_math" to "88")
    )

    val reorderedC1 = com.example.ui.components.moveSubjectForClassInList(
      subjectsList = initialList,
      activeClass = "Class 1",
      subjectId = "es_math",
      direction = -1
    )

    val c1Specs = reorderedC1.filter { it.appliesToClass("Class 1") }
    val c4Specs = reorderedC1.filter { it.appliesToClass("Class 4") }

    // Class 1 reordered to Math -> Bangla; Class 4 stays Bangla -> Math with original IDs!
    assertEquals(listOf("Math", "Bangla"), c1Specs.map { it.subjectName })
    assertEquals(listOf("es_ban", "es_math"), c4Specs.map { it.subjectId })

    // Both students still resolve 100% of their previously saved marks!
    val examAfter = ExamTermConfig("exam_1", "Term 1", reorderedC1)
    val sheetC1 = com.example.data.model.ExamResultCalculator.computeClassResultSheet(
      exam = examAfter,
      classLevel = "Class 1",
      allStudentsInYear = listOf(stuC1, stuC4)
    )
    val sheetC4 = com.example.data.model.ExamResultCalculator.computeClassResultSheet(
      exam = examAfter,
      classLevel = "Class 4",
      allStudentsInYear = listOf(stuC1, stuC4)
    )
    assertEquals(175.0, sheetC1.studentSummaries.first().totalObtained, 0.01)
    assertEquals(163.0, sheetC4.studentSummaries.first().totalObtained, 0.01)
    assertEquals(0, com.example.ui.components.countUnlinkedSubjectIdsInClass(examAfter, "Class 1", listOf(stuC1)))
    assertEquals(0, com.example.ui.components.countUnlinkedSubjectIdsInClass(examAfter, "Class 4", listOf(stuC4)))
  }

  @Test
  fun syncOrderAndOptionalCopy_isolateTargetClassesOnly() {
    val sharedBangla = MarksheetSubjectSpec("es_ban", "Bangla", GradeScopes.ALL_CLASSES, 100L, 33L)
    val sharedMath = MarksheetSubjectSpec("es_math", "Math", GradeScopes.ALL_CLASSES, 100L, 33L)
    val exam1 = ExamTermConfig("exam_1", "Term 1", listOf(sharedBangla, sharedMath))
    val movedExam1Subjects = com.example.ui.components.moveSubjectForClassInList(
      subjectsList = exam1.subjects,
      activeClass = "Class 1",
      subjectId = "es_math",
      direction = -1
    )
    val updatedExam1 = exam1.copy(subjects = movedExam1Subjects)
    val exam2 = ExamTermConfig("exam_2", "Term 2", listOf(sharedBangla, sharedMath))

    val synced = com.example.ui.components.syncClassOrderAcrossAllExams(
      exams = listOf(updatedExam1, exam2),
      sourceExamIdx = 0,
      activeClass = "Class 1"
    )
    assertEquals(listOf("Math", "Bangla"), synced[1].subjects.filter { it.appliesToClass("Class 1") }.map { it.subjectName })
    assertEquals(listOf("Bangla", "Math"), synced[1].subjects.filter { it.appliesToClass("Class 4") }.map { it.subjectName })

    // Optional copy order ONLY to Class 2 leaves Class 4 completely untouched
    val optionalCopied = com.example.ui.components.applyClassOrderToSelectedClasses(
      exam = synced[0],
      sourceClass = "Class 1",
      targetClasses = setOf("Class 2")
    )
    assertEquals(listOf("Math", "Bangla"), optionalCopied.subjects.filter { it.appliesToClass("Class 2") }.map { it.subjectName })
    assertEquals(listOf("Bangla", "Math"), optionalCopied.subjects.filter { it.appliesToClass("Class 4") }.map { it.subjectName })
  }

  @Test
  fun subjectCodeHelper_generatesAndParsesTermUniqueCodes() {
    assertEquals("b1", com.example.data.model.SubjectCodeHelper.suggestBaseCode("বাংলা", "Class 1"))
    assertEquals("s3", com.example.data.model.SubjectCodeHelper.suggestBaseCode("প্রাথমিক বিজ্ঞান", "Class 3"))
    assertEquals("b1_01_2026", com.example.data.model.SubjectCodeHelper.buildTermUniqueCode("b1", "exam_1", 2026))
    assertEquals("b1_02_2026", com.example.data.model.SubjectCodeHelper.buildTermUniqueCode("b1", "exam_2", 2026))
    assertEquals("b1_03_2026", com.example.data.model.SubjectCodeHelper.buildTermUniqueCode("b1", "exam_3", 2026))
    // Regression: custom/legacy examIds like "ex_abc" or "final" must NOT fall back to "01" for Term 2/3
    assertEquals(
      "b1_03_2026",
      com.example.data.model.SubjectCodeHelper.buildTermUniqueCode(
        baseCode = "b1",
        examId = "ex_annual",
        academicYear = 2026,
        examTitle = "তৃতীয় প্রান্তিক মূল্যায়ন পরীক্ষা",
        examIndex = 2
      )
    )
    assertEquals(
      "b1_03_2026",
      com.example.data.model.SubjectCodeHelper.buildTermUniqueCode(
        baseCode = "b1",
        examId = "ex_k9m2",
        academicYear = 2026,
        examTitle = "Annual Exam",
        examIndex = 2
      )
    )
    assertEquals(
      "b1_02_2026",
      com.example.data.model.SubjectCodeHelper.buildTermUniqueCode(
        baseCode = "b1",
        examId = "ex_mid",
        academicYear = 2026,
        examTitle = "দ্বিতীয় প্রান্তিক মূল্যায়ন পরীক্ষা",
        examIndex = 1
      )
    )
    assertEquals("b1", com.example.data.model.SubjectCodeHelper.extractBaseCode("b1_02_2026"))

    val spec = MarksheetSubjectSpec(
      subjectId = "es_1",
      subjectName = "বাংলা",
      classScope = "Class 1",
      fullMarks = 100L,
      subjectCode = "b1"
    )
    val candidates = spec.allCandidateIds("exam_1", 2026)
    assertTrue("b1_01_2026" in candidates)
    assertTrue("b1" in candidates)
    assertTrue("es_1" in candidates)
  }

  @Test
  fun markValidation_blocksMarksExceeding50Or100() {
    assertNull(
      com.example.data.model.MarkValidation.validatePartsOrTotal(
        contRaw = "20",
        sumRaw = "30",
        fullMarks = 50L,
        subjectName = "Drawing"
      )
    )
    assertNotNull(
      com.example.data.model.MarkValidation.validatePartsOrTotal(
        contRaw = "25",
        sumRaw = "30",
        fullMarks = 50L,
        subjectName = "Drawing"
      )
    )
    assertNotNull(
      com.example.data.model.MarkValidation.validatePartsOrTotal(
        totalRaw = "105",
        fullMarks = 100L,
        subjectName = "Bangla"
      )
    )
    assertNull(
      com.example.data.model.MarkValidation.validatePartsOrTotal(
        totalRaw = StudentRecord.ABSENT_MARKER,
        fullMarks = 50L,
        subjectName = "Drawing"
      )
    )
  }

  @Test
  fun studentUniqueIdGenerator_approvalStatuses_andSignatureResolver() {
    val existing = listOf(
      StudentRecord(id = "s1", uniqueStudentId = "STU_2026_001"),
      StudentRecord(id = "s2", uniqueStudentId = "STU_2026_002"),
      StudentRecord(id = "s3", uniqueStudentId = "")
    )
    assertEquals("STU_2026_003", com.example.data.model.StudentUniqueIdGenerator.nextAvailableId(existing, 2026))

    // Legacy teacher with blank/null approvalStatus MUST stay APPROVED
    assertEquals(
      com.example.data.model.TeacherApprovalStatuses.APPROVED,
      com.example.data.model.TeacherApprovalStatuses.normalize(null)
    )
    assertEquals(
      com.example.data.model.TeacherApprovalStatuses.APPROVED,
      com.example.data.model.TeacherApprovalStatuses.normalize("")
    )
    assertEquals(
      com.example.data.model.TeacherApprovalStatuses.PENDING,
      com.example.data.model.TeacherApprovalStatuses.normalize("PENDING")
    )

    val teachers = listOf(
      com.example.data.model.SchoolTeacherMember(
        name = "Md. Hasan",
        nameBn = "মোঃ হাসান",
        designation = "প্রধান শিক্ষক",
        approvalStatus = "APPROVED"
      ),
      com.example.data.model.SchoolTeacherMember(
        name = "Fatema Begum",
        nameBn = "ফাতেমা বেগম",
        designation = "সহকারী শিক্ষক",
        classTeacherOf = "Class 3",
        approvalStatus = "" // legacy teacher
      ),
      com.example.data.model.SchoolTeacherMember(
        name = "Pending User",
        designation = "সহকারী শিক্ষক",
        classTeacherOf = "Class 3",
        approvalStatus = "PENDING"
      )
    )
    val resolved = com.example.data.model.TeacherSignatureResolver.resolve(teachers, "Class 3")
    assertEquals("মোঃ হাসান", resolved.headTeacherName)
    assertEquals("ফাতেমা বেগম", resolved.classTeacherName)
  }

  @Test
  fun evaluateSingleStudentSummary_matchesComputeClassResultSheetParity() {
    val specs = listOf(
      MarksheetSubjectSpec("es_ban", "Bangla", "Class 2", 100L, 33L, subjectCode = "b2"),
      MarksheetSubjectSpec("es_draw", "Drawing", "Class 2", 50L, 17L, subjectCode = "a2")
    )
    val exam = ExamTermConfig("exam_1", "1st Term", specs)
    val s1 = StudentRecord(
      id = "stu_1",
      classLevel = "Class 2",
      rollNumber = "1",
      studentNameEn = "Rafi",
      examResults = mapOf("exam_1__es_ban" to "84", "exam_1__es_draw" to "45")
    )
    val s2 = StudentRecord(
      id = "stu_2",
      classLevel = "Class 2",
      rollNumber = "2",
      studentNameEn = "Nadia",
      examResults = mapOf("exam_1__es_ban" to "92", "exam_1__es_draw" to "40")
    )
    val sheet = com.example.data.model.ExamResultCalculator.computeClassResultSheet(
      exam = exam,
      classLevel = "Class 2",
      allStudentsInYear = listOf(s1, s2),
      allExamConfigs = listOf(exam)
    )
    val single = com.example.data.model.ExamResultCalculator.evaluateSingleStudentSummary(
      exam = exam,
      student = s1,
      highestBySubjectId = sheet.highestBySubjectId,
      allExamConfigs = listOf(exam),
      meritPosition = sheet.studentSummaries.first { it.student.id == "stu_1" }.meritPosition
    )
    val fromSheet = sheet.studentSummaries.first { it.student.id == "stu_1" }
    assertEquals(fromSheet.totalObtained, single.totalObtained, 0.01)
    assertEquals(fromSheet.gpa, single.gpa, 0.01)
    assertEquals(fromSheet.outcome, single.outcome)
    assertEquals(fromSheet.percentage, single.percentage)
    assertEquals(92.0, single.subjectEvaluations.first { it.spec.subjectId == "es_ban" }.highestInClass, 0.01)
    assertEquals(45.0, single.subjectEvaluations.first { it.spec.subjectId == "es_draw" }.highestInClass, 0.01)
  }

  @Test
  fun teacherMember_serializesIpemisAndPhotoSafely_andBuildsIdCardFileName() {
    val member = com.example.data.model.SchoolTeacherMember(
      deviceId = "dev_1",
      name = "Md. Hasan",
      nameBn = "মোঃ হাসান",
      nameEn = "Md. Hasan",
      phoneNumber = "01711000000",
      designation = "সহকারী শিক্ষক",
      classTeacherOf = "Class 3",
      ipemisId = "9141107080401",
      photoDriveUrl = "https://drive.google.com/file/d/1AbCdEfGhIjKlMnOpQrStUvWxYz/view?usp=sharing",
      photoBase64 = "aGVsbG8="
    )
    val map = member.toMap()
    assertEquals("9141107080401", map["ipemisId"])
    assertEquals("aGVsbG8=", map["photoBase64"])
    assertEquals("মোঃ হাসান", member.effectiveDisplayName())
    assertTrue(member.stablePhotoKey().isNotBlank())
    val pdfName = com.example.export.ReportExporter.buildTeacherIdCardFileName(member, "pdf")
    assertTrue(pdfName.startsWith("Teacher_ID_Card_"))
    assertTrue(pdfName.contains("9141107080401"))
    assertTrue(pdfName.endsWith(".pdf"))
  }

  @Test
  fun studentPhotoHelper_compositeForegroundOverSolidColor_preservesSubjectAndAppliesSkyBlue() {
    val redForeground = 0xFFFF0000.toInt()
    val greenForeground = 0xFF00FF00.toInt()
    val darkPixel = 0xFF102030.toInt()
    val skyBlue = com.example.util.StudentPhotoHelper.OFFICIAL_SKY_BLUE_ARGB

    val fgPixels = intArrayOf(
      redForeground, // conf = 0.95 -> pure foreground
      darkPixel,     // conf = 0.10 -> pure light sky blue
      greenForeground // conf = 0.50 -> 50% feathered blend
    )
    val confidences = floatArrayOf(0.95f, 0.10f, 0.50f)

    val result = com.example.util.StudentPhotoHelper.compositeForegroundOverSolidColor(
      fgPixels = fgPixels,
      maskConfidence = confidences,
      bgArgb = skyBlue
    )

    assertEquals(3, result.size)
    assertEquals(redForeground, result[0])
    assertEquals(skyBlue, result[1])

    // At 0.50 confidence: t = (0.50 - 0.28)/0.44 = 0.50, smoothstep(0.50) = 0.50
    val blended = result[2]
    val r = (blended ushr 16) and 0xFF
    val g = (blended ushr 8) and 0xFF
    val b = blended and 0xFF
    val skyR = (skyBlue ushr 16) and 0xFF
    val skyG = (skyBlue ushr 8) and 0xFF
    val skyB = skyBlue and 0xFF
    assertEquals(0 * 0.5 + skyR * 0.5, r.toDouble(), 2.0)
    assertEquals(255 * 0.5 + skyG * 0.5, g.toDouble(), 2.0)
    assertEquals(0 * 0.5 + skyB * 0.5, b.toDouble(), 2.0)
  }

  @Test
  fun examCalculator_partialAbsentPassAndAbsPlusFail_workAsSpecified() {
    val specs = listOf(
      MarksheetSubjectSpec("es_ban", "Bangla", "Class 3", 100L, 33L, subjectCode = "b3"),
      MarksheetSubjectSpec("es_eng", "English", "Class 3", 100L, 33L, subjectCode = "e3")
    )
    val exam = ExamTermConfig("exam_1", "1st Term", specs)
    val student = StudentRecord(
      id = "stu_partial",
      classLevel = "Class 3",
      rollNumber = "1",
      studentNameEn = "Amina",
      examResults = mapOf(
        // Bangla: Cont ABS, Sum 40 -> total 40 >= 33 -> PASS (Grade C, GPA 2.0)
        "exam_1__es_ban__cont" to "ABS",
        "exam_1__es_ban__sum" to "40",
        "exam_1__es_ban" to "40",
        // English: Cont ABS, Sum 20 -> total 20 < 33 -> ABS+ F (GPA 0.0)
        "exam_1__es_eng__cont" to "ABS",
        "exam_1__es_eng__sum" to "20",
        "exam_1__es_eng" to "20"
      )
    )
    val summary = com.example.data.model.ExamResultCalculator.evaluateSingleStudentSummary(
      exam = exam,
      student = student,
      highestBySubjectId = mapOf("es_ban" to 80.0, "es_eng" to 80.0),
      allExamConfigs = listOf(exam)
    )
    val ban = summary.subjectEvaluations.first { it.spec.subjectId == "es_ban" }
    val eng = summary.subjectEvaluations.first { it.spec.subjectId == "es_eng" }

    assertTrue(ban.isPassed)
    assertEquals("C", ban.letterGrade)
    assertEquals(2.0, ban.gpa, 0.01)
    assertTrue(ban.hasAbsentPart)
    assertFalse(ban.isAbsent)
    assertFalse(ban.isAbsPlusFail)

    assertFalse(eng.isPassed)
    assertEquals("ABS+ F", eng.letterGrade)
    assertEquals(0.0, eng.gpa, 0.01)
    assertTrue(eng.hasAbsentPart)
    assertTrue(eng.isAbsPlusFail)
    assertEquals(1, summary.failedSubjectsCount)
    assertEquals(com.example.data.model.ExamPassOutcome.FAIL, summary.outcome)
    assertEquals(0.0, summary.gpa, 0.01)
  }

  @Test
  fun examCalculator_threeTermAverage_countsAbsentAsZero_andSetsAbsPlusFailStatus() {
    val specs1 = listOf(MarksheetSubjectSpec("es_ban_1", "Bangla", "Class 4", 100L, 33L, subjectCode = "b4"))
    val specs2 = listOf(MarksheetSubjectSpec("es_ban_2", "Bangla", "Class 4", 100L, 33L, subjectCode = "b4"))
    val specs3 = listOf(MarksheetSubjectSpec("es_ban_3", "Bangla", "Class 4", 100L, 33L, subjectCode = "b4"))
    val configs = listOf(
      ExamTermConfig("exam_1", "1st Term", specs1),
      ExamTermConfig("exam_2", "2nd Term", specs2),
      ExamTermConfig("exam_3", "3rd Term", specs3)
    )
    val student = StudentRecord(
      id = "stu_3t",
      classLevel = "Class 4",
      rollNumber = "2",
      studentNameEn = "Kamal",
      examResults = mapOf(
        "exam_1__es_ban_1" to "80",
        "exam_2__es_ban_2" to "ABS",
        "exam_3__es_ban_3" to "70"
      )
    )
    val held = com.example.data.model.ExamResultCalculator.computeHeldExamIds(listOf(student), configs)
    assertEquals(setOf("exam_1", "exam_2", "exam_3"), held)

    val combined = com.example.data.model.ExamResultCalculator.computeCombinedThreeTermTotals(
      student = student,
      examConfigs = configs,
      activeExamId = "exam_3",
      heldExamIds = held
    )
    val row = combined.subjectRows.first()
    // (80 + 0 + 70) / 3 = 50.0
    assertEquals(50.0, row.threeTermAverage ?: -1.0, 0.01)
    assertEquals("ABS+ F", row.activeTermGrade)
    assertFalse(row.activeTermPassed)
    assertTrue(row.activeTermAbsPlusFail)

    val summary = com.example.data.model.ExamResultCalculator.evaluateSingleStudentSummary(
      exam = configs[2],
      student = student,
      highestBySubjectId = mapOf("es_ban_3" to 90.0),
      allExamConfigs = configs,
      heldExamIds = held
    )
    assertEquals(com.example.data.model.ExamPassOutcome.FAIL, summary.outcome)
    assertEquals(1, summary.totalFailedAllExamsCount)
  }

  @Test
  fun examCalculator_heldExamMissingMarks_failNotPending_whileUnstartedExamStaysDash() {
    val specs1 = listOf(MarksheetSubjectSpec("es_m_1", "Math", "Class 5", 100L, 33L, subjectCode = "m5"))
    val specs2 = listOf(MarksheetSubjectSpec("es_m_2", "Math", "Class 5", 100L, 33L, subjectCode = "m5"))
    val specs3 = listOf(MarksheetSubjectSpec("es_m_3", "Math", "Class 5", 100L, 33L, subjectCode = "m5"))
    val configs = listOf(
      ExamTermConfig("exam_1", "1st Term", specs1),
      ExamTermConfig("exam_2", "2nd Term", specs2),
      ExamTermConfig("exam_3", "3rd Term", specs3)
    )
    val peerWithTerm1 = StudentRecord(
      id = "stu_peer",
      classLevel = "Class 5",
      rollNumber = "1",
      studentNameEn = "Salma",
      examResults = mapOf("exam_1__es_m_1" to "85")
    )
    val missingInTerm1 = StudentRecord(
      id = "stu_missing",
      classLevel = "Class 5",
      rollNumber = "2",
      studentNameEn = "Rana",
      examResults = emptyMap()
    )
    val held = com.example.data.model.ExamResultCalculator.computeHeldExamIds(
      listOf(peerWithTerm1, missingInTerm1),
      configs
    )
    assertTrue("exam_1" in held)
    assertFalse("exam_2" in held)
    assertFalse("exam_3" in held)

    val sheetTerm1 = com.example.data.model.ExamResultCalculator.computeClassResultSheet(
      exam = configs[0],
      classLevel = "Class 5",
      allStudentsInYear = listOf(peerWithTerm1, missingInTerm1),
      allExamConfigs = configs
    )
    val missingSummary = sheetTerm1.studentSummaries.first { it.student.id == "stu_missing" }
    assertEquals(com.example.data.model.ExamPassOutcome.FAIL, missingSummary.outcome)
    assertEquals(0.0, missingSummary.gpa, 0.01)
    assertEquals(1, missingSummary.failedSubjectsCount)
    assertTrue(missingSummary.subjectEvaluations.first().isMissingInHeldExam)
    assertEquals("F", missingSummary.subjectEvaluations.first().letterGrade)

    // Unstarted exam_3 remains PENDING with "—"
    val sheetTerm3 = com.example.data.model.ExamResultCalculator.computeClassResultSheet(
      exam = configs[2],
      classLevel = "Class 5",
      allStudentsInYear = listOf(peerWithTerm1, missingInTerm1),
      allExamConfigs = configs
    )
    val term3MissingSummary = sheetTerm3.studentSummaries.first { it.student.id == "stu_missing" }
    assertEquals("—", term3MissingSummary.subjectEvaluations.first().letterGrade)
  }

  @Test
  fun examCalculator_allAbsentStudent_ranksBehindStudentWithFewerFs() {
    val specs = listOf(
      MarksheetSubjectSpec("es_b", "Bangla", "Class 1", 100L, 33L, subjectCode = "b1"),
      MarksheetSubjectSpec("es_e", "English", "Class 1", 100L, 33L, subjectCode = "e1")
    )
    val configs = listOf(
      ExamTermConfig("exam_1", "1st Term", specs),
      ExamTermConfig("exam_2", "2nd Term", specs),
      ExamTermConfig("exam_3", "3rd Term", specs)
    )
    val passingStudent = StudentRecord(
      id = "stu_pass",
      classLevel = "Class 1",
      rollNumber = "1",
      studentNameEn = "A",
      examResults = mapOf(
        "exam_1__es_b" to "70", "exam_1__es_e" to "75",
        "exam_2__es_b" to "72", "exam_2__es_e" to "74",
        "exam_3__es_b" to "76", "exam_3__es_e" to "78"
      )
    )
    val oneFailStudent = StudentRecord(
      id = "stu_one_f",
      classLevel = "Class 1",
      rollNumber = "2",
      studentNameEn = "B",
      examResults = mapOf(
        "exam_1__es_b" to "60", "exam_1__es_e" to "60",
        "exam_2__es_b" to "60", "exam_2__es_e" to "60",
        "exam_3__es_b" to "60", "exam_3__es_e" to "20" // only 1 F across all terms
      )
    )
    val allAbsentStudent = StudentRecord(
      id = "stu_abs_all",
      classLevel = "Class 1",
      rollNumber = "3",
      studentNameEn = "C",
      examResults = mapOf(
        "exam_1__es_b" to "ABS", "exam_1__es_e" to "ABS",
        "exam_2__es_b" to "ABS", "exam_2__es_e" to "ABS",
        "exam_3__es_b" to "ABS", "exam_3__es_e" to "ABS"
      )
    )
    val sheet = com.example.data.model.ExamResultCalculator.computeClassResultSheet(
      exam = configs[2],
      classLevel = "Class 1",
      allStudentsInYear = listOf(allAbsentStudent, oneFailStudent, passingStudent),
      allExamConfigs = configs
    )
    val passRank = sheet.studentSummaries.first { it.student.id == "stu_pass" }
    val oneFRank = sheet.studentSummaries.first { it.student.id == "stu_one_f" }
    val absAllRank = sheet.studentSummaries.first { it.student.id == "stu_abs_all" }

    assertEquals(1, passRank.meritPosition)
    assertEquals(2, oneFRank.meritPosition)
    assertEquals(3, absAllRank.meritPosition)
    assertEquals(com.example.data.model.ExamPassOutcome.FAIL, absAllRank.outcome)
    assertEquals(0.0, absAllRank.gpa, 0.01)
    assertEquals(6, absAllRank.totalFailedAllExamsCount)
  }

  @Test
  fun markValidation_handlesPartialAbsentCorrectly() {
    assertNull(
      com.example.data.model.MarkValidation.validatePartsOrTotal(
        contRaw = "ABS",
        sumRaw = "40",
        fullMarks = 100L,
        subjectName = "Bangla"
      )
    )
    assertNotNull(
      com.example.data.model.MarkValidation.validatePartsOrTotal(
        contRaw = "ABS",
        sumRaw = "105",
        fullMarks = 100L,
        subjectName = "Bangla"
      )
    )
    assertNotNull(
      com.example.data.model.MarkValidation.validatePartsOrTotal(
        contRaw = "ABS",
        sumRaw = "-5",
        fullMarks = 100L,
        subjectName = "Bangla"
      )
    )
  }

  @Test
  fun studentPhotoHelper_studioBlueIsSlightlyDarkerBlueNotBlack_andEnhancesQuality() {
    val studioBlue = com.example.util.StudentPhotoHelper.OFFICIAL_SKY_BLUE_ARGB
    val r = (studioBlue ushr 16) and 0xFF
    val g = (studioBlue ushr 8) and 0xFF
    val b = studioBlue and 0xFF
    assertTrue("Blue channel must dominate", b > g && g > r)
    assertTrue("Must not be black or too dark", b >= 160)
    assertTrue("Must be deeper than old pale sky blue #D2ECFC", r < 120 && g < 180)
    assertEquals(600, com.example.util.StudentPhotoHelper.PASSPORT_OUTPUT_WIDTH)
    assertEquals(800, com.example.util.StudentPhotoHelper.PASSPORT_OUTPUT_HEIGHT)

    val mask2x2 = floatArrayOf(0f, 1f, 0f, 1f)
    val upsampled = com.example.util.StudentPhotoHelper.upsampleMaskBilinear(mask2x2, 2, 2, 3, 3)
    assertEquals(9, upsampled.size)
    assertEquals(0.5f, upsampled[1], 0.01f) // smoothly interpolated midpoint

    // Dim 4x4 portrait block with a bright center edge
    val pixels = IntArray(16) { 0xFF323842.toInt() }
    pixels[5] = 0xFF606878.toInt()
    val enhanced = com.example.util.StudentPhotoHelper.enhancePortraitPixels(pixels, 4, 4)
    assertEquals(16, enhanced.size)
    // Alpha must remain opaque and dim pixel should be gently lifted
    assertEquals(0xFF, (enhanced[0] ushr 24) and 0xFF)
    val origB = pixels[0] and 0xFF
    val enhB = enhanced[0] and 0xFF
    assertTrue("Dim classroom pixel should lift cleanly", enhB >= origB)
  }

  @Test
  fun passportBackgroundChoices_paletteAndLimitAreValid() {
    assertEquals(100_000, com.example.util.StudentPhotoHelper.MAX_PASSPORT_PHOTO_BYTES)
    val choices = com.example.util.PassportBackgroundChoice.SOLID_CHOICES
    assertEquals(5, choices.size)
    assertEquals(
      com.example.util.PassportBackgroundChoice.LIGHT_SKY_BLUE,
      com.example.util.PassportBackgroundChoice.fromKey(null)
    )
    assertEquals(
      com.example.util.PassportBackgroundChoice.LIGHT_SKY_BLUE,
      com.example.util.PassportBackgroundChoice.fromKey("unknown_key")
    )
    com.example.util.PassportBackgroundChoice.entries.forEach { choice ->
      assertEquals(choice, com.example.util.PassportBackgroundChoice.fromKey(choice.prefKey))
    }
    val whiteBg = com.example.util.PassportBackgroundChoice.PURE_WHITE.bgArgb!!
    val out = com.example.util.StudentPhotoHelper.compositeForegroundOverSolidColor(
      fgPixels = intArrayOf(0xFF112233.toInt()),
      maskConfidence = floatArrayOf(0.05f),
      bgArgb = whiteBg
    )
    assertEquals(whiteBg, out[0])
  }

  @Test
  fun studentRecord_talentsPersistenceAndExamPerformance_preserveExistingData() {
    val base = StudentRecord(
      id = "stu_talent_1",
      classLevel = "Class 4",
      rollNumber = "5",
      studentNameBn = "মাহি",
      customValues = mapOf(
        "cf_govt_brn" to "20151234567890123",
        "cf_govt_cub_pack" to "Shapla Pack"
      ),
      examResults = mapOf(
        "exam_1__es_ban" to "84",
        "exam_1__es_mat" to "76"
      )
    )
    // Auto-detects cub_scout from cf_govt_cub_pack even before manual tag
    assertTrue("cub_scout" in base.skilledTalents())

    val updated = base.withTalents(
      interested = listOf("drawing", "storytelling"),
      skilled = listOf("craft_tlm", "digital_content"),
      custom = listOf("বিতর্ক")
    )
    // Preserves existing customValues & examResults completely
    assertEquals("20151234567890123", updated.customValues["cf_govt_brn"])
    assertEquals("Shapla Pack", updated.customValues["cf_govt_cub_pack"])
    assertEquals(listOf("drawing", "storytelling"), updated.interestedTalents())
    assertTrue("craft_tlm" in updated.skilledTalents())
    assertTrue("digital_content" in updated.skilledTalents())
    assertTrue("cub_scout" in updated.skilledTalents())
    assertEquals(listOf("বিতর্ক"), updated.customTalents())

    val configs = listOf(
      ExamTermConfig(
        examId = "exam_1",
        title = "1st Term",
        subjects = listOf(
          MarksheetSubjectSpec("es_ban", "Bangla", "Class 4", 100L, 33L),
          MarksheetSubjectSpec("es_mat", "Math", "Class 4", 100L, 33L)
        )
      )
    )
    val examPct = updated.examPerformancePercentage(configs)
    assertEquals(80, examPct)
    assertEquals(80, updated.overallPerformanceScore(emptyList(), configs))
  }

  @Test
  fun coachingAnalytics_detectsRiskRisingStarActionPlanAndFinderQueries() {
    val specs1 = listOf(
      MarksheetSubjectSpec("es_b_1", "Bangla", "Class 5", 100L, 33L, subjectCode = "b5"),
      MarksheetSubjectSpec("es_m_1", "Math", "Class 5", 100L, 33L, subjectCode = "m5")
    )
    val specs2 = listOf(
      MarksheetSubjectSpec("es_b_2", "Bangla", "Class 5", 100L, 33L, subjectCode = "b5"),
      MarksheetSubjectSpec("es_m_2", "Math", "Class 5", 100L, 33L, subjectCode = "m5")
    )
    val configs = listOf(
      ExamTermConfig("exam_1", "1st Term", specs1),
      ExamTermConfig("exam_2", "2nd Term", specs2),
      ExamTermConfig("exam_3", "3rd Term", emptyList())
    )

    val riskStudent = StudentRecord(
      id = "stu_risk",
      classLevel = "Class 5",
      rollNumber = "1",
      studentNameBn = "রাফি",
      totalSchoolDays = 40L,
      daysPresent = 24L, // 60% attendance (<75%)
      customValues = emptyMap(), // Missing BRN
      examResults = mapOf(
        "exam_1__es_b_1" to "62", "exam_1__es_m_1" to "45",
        "exam_2__es_b_2__cont" to "ABS", "exam_2__es_b_2__sum" to "20", "exam_2__es_b_2" to "20",
        "exam_2__es_m_2" to "25"
      )
    ).withTalents(interested = emptyList(), skilled = listOf("drawing"), custom = emptyList())

    val risingStudent = StudentRecord(
      id = "stu_rising",
      classLevel = "Class 5",
      rollNumber = "2",
      studentNameBn = "তানিয়া",
      totalSchoolDays = 40L,
      daysPresent = 38L, // 95%
      customValues = mapOf("cf_govt_brn" to "20141234567890123"),
      examResults = mapOf(
        "exam_1__es_b_1" to "58", "exam_1__es_m_1" to "60",
        "exam_2__es_b_2" to "86", "exam_2__es_m_2" to "88"
      )
    ).withTalents(interested = listOf("storytelling"), skilled = listOf("cub_scout"), custom = emptyList())

    val allStudents = listOf(riskStudent, risingStudent)
    val summary = com.example.data.model.StudentCoachingAnalytics.buildGroupSummary(
      students = allStudents,
      allYearStudents = allStudents,
      subjects = emptyList(),
      examConfigs = configs,
      isBangla = true
    )

    val riskProfile = summary.profilesByStudentId["stu_risk"]!!
    assertEquals(com.example.data.model.FormBadgeTier.AT_RISK, riskProfile.formTier)
    assertTrue(riskProfile.riskReasonsBn.isNotEmpty())
    assertTrue(riskProfile.actionPlan.any { it.audience == "TEACHER" } && riskProfile.actionPlan.any { it.audience == "GUARDIAN" })
    assertTrue(riskProfile.reportCardSummaryBn.contains("রাফি"))
    assertTrue(summary.atRiskStudents.any { it.student.id == "stu_risk" })

    val risingProfile = summary.profilesByStudentId["stu_rising"]!!
    assertEquals(com.example.data.model.FormBadgeTier.RISING_STAR, risingProfile.formTier)
    assertTrue((risingProfile.termDeltaPct ?: 0) >= 20)
    assertTrue(summary.risingStars.any { it.student.id == "stu_rising" })

    // Finder tests:
    val failMatches = com.example.data.model.StudentCoachingAnalytics.queryWeakOrTargetStudents(
      query = com.example.data.model.WeaknessFinderQuery(
        classScope = "Class 5",
        category = com.example.data.model.WeaknessFinderCategory.EXAM_SUBJECT,
        subjectNameFilter = "Math",
        examCondition = com.example.data.model.ExamWeaknessCondition.FAIL_OR_UNDER_33
      ),
      allStudents = allStudents,
      groupSummary = summary,
      subjects = emptyList(),
      customFields = emptyList(),
      isBangla = true
    )
    assertEquals(listOf("stu_risk"), failMatches.map { it.student.id })

    val attMatches = com.example.data.model.StudentCoachingAnalytics.queryWeakOrTargetStudents(
      query = com.example.data.model.WeaknessFinderQuery(
        classScope = null,
        category = com.example.data.model.WeaknessFinderCategory.ATTENDANCE,
        attendanceThresholdPct = 75
      ),
      allStudents = allStudents,
      groupSummary = summary,
      subjects = emptyList(),
      customFields = emptyList(),
      isBangla = true
    )
    assertEquals(listOf("stu_risk"), attMatches.map { it.student.id })

    val brnMatches = com.example.data.model.StudentCoachingAnalytics.queryWeakOrTargetStudents(
      query = com.example.data.model.WeaknessFinderQuery(
        classScope = null,
        category = com.example.data.model.WeaknessFinderCategory.INCOMPLETE_DATA,
        incompleteType = com.example.data.model.IncompleteFieldType.MISSING_BRN
      ),
      allStudents = allStudents,
      groupSummary = summary,
      subjects = emptyList(),
      customFields = emptyList(),
      isBangla = true
    )
    assertEquals(listOf("stu_risk"), brnMatches.map { it.student.id })

    val drawingSkilledMatches = com.example.data.model.StudentCoachingAnalytics.queryWeakOrTargetStudents(
      query = com.example.data.model.WeaknessFinderQuery(
        classScope = null,
        category = com.example.data.model.WeaknessFinderCategory.CO_CURRICULAR_TALENT,
        talentId = "drawing",
        skilledOnlyForTalent = true
      ),
      allStudents = allStudents,
      groupSummary = summary,
      subjects = emptyList(),
      customFields = emptyList(),
      isBangla = true
    )
    assertEquals(listOf("stu_risk"), drawingSkilledMatches.map { it.student.id })
  }

  @Test
  fun appThemePalette_defaultsToFacebookBlueAndMapsAllKeysSafely() {
    assertEquals(
      com.example.ui.theme.AppThemePalette.FACEBOOK_BLUE,
      com.example.ui.theme.AppThemePalette.fromKey(null)
    )
    assertEquals(
      com.example.ui.theme.AppThemePalette.FACEBOOK_BLUE,
      com.example.ui.theme.AppThemePalette.fromKey("")
    )
    assertEquals(
      com.example.ui.theme.AppThemePalette.FACEBOOK_BLUE,
      com.example.ui.theme.AppThemePalette.fromKey("crimson_gold")
    )
    assertEquals(
      com.example.ui.theme.AppThemePalette.FACEBOOK_BLUE,
      com.example.ui.theme.AppThemePalette.fromKey("unknown_theme")
    )
    com.example.ui.theme.AppThemePalette.entries.forEach { pal ->
      assertEquals(pal, com.example.ui.theme.AppThemePalette.fromKey(pal.key))
      val light = com.example.ui.theme.colorSchemeForPalette(pal, darkTheme = false)
      val dark = com.example.ui.theme.colorSchemeForPalette(pal, darkTheme = true)
      assertNotEquals(light.primary, dark.primary)
      assertNotEquals(light.background, dark.background)
    }
  }

  @Test
  fun guardianMessagingPlatform_normalizesAndPersistsInFieldMap() {
    assertEquals(
      com.example.data.model.MessagingPlatforms.WHATSAPP,
      com.example.data.model.MessagingPlatforms.normalize(null)
    )
    assertEquals(
      com.example.data.model.MessagingPlatforms.WHATSAPP,
      com.example.data.model.MessagingPlatforms.normalize("unknown")
    )
    assertEquals(
      com.example.data.model.MessagingPlatforms.IMO,
      com.example.data.model.MessagingPlatforms.normalize("imo")
    )
    assertEquals(
      com.example.data.model.MessagingPlatforms.IMO,
      com.example.data.model.MessagingPlatforms.normalize("IMO")
    )

    val defaultStudent = StudentRecord(id = "s1", guardianPhone = "01711000001")
    assertEquals(com.example.data.model.MessagingPlatforms.WHATSAPP, defaultStudent.resolvedMessagingPlatform())
    assertFalse(defaultStudent.isImoPreferred())
    assertEquals("WA", com.example.data.model.MessagingPlatforms.shortBadge(defaultStudent.resolvedMessagingPlatform()))

    val imoStudent = StudentRecord(
      id = "s2",
      guardianPhone = "01711000002",
      guardianMessagingApp = "imo"
    )
    assertEquals(com.example.data.model.MessagingPlatforms.IMO, imoStudent.resolvedMessagingPlatform())
    assertTrue(imoStudent.isImoPreferred())
    assertEquals("imo", com.example.data.model.MessagingPlatforms.shortBadge(imoStudent.resolvedMessagingPlatform()))
    assertEquals(
      com.example.data.model.MessagingPlatforms.IMO,
      imoStudent.toMutableFieldMap()["guardianMessagingApp"]
    )
  }

  @Test
  fun parentMessagingTargets_preserveWhatsappAndImoPreferences() {
    val waChild = StudentRecord(
      id = "c1",
      classLevel = "Class 2",
      rollNumber = "1",
      studentNameEn = "Amina",
      guardianPhone = "01711111111",
      guardianMessagingApp = com.example.data.model.MessagingPlatforms.WHATSAPP
    )
    val imoChild = StudentRecord(
      id = "c2",
      classLevel = "Class 4",
      rollNumber = "2",
      studentNameEn = "Karim",
      guardianPhone = "01822222222",
      guardianMessagingApp = com.example.data.model.MessagingPlatforms.IMO
    )
    val targets = com.example.messaging.ParentMessagingHelper.buildGroupedParentTargets(listOf(waChild, imoChild))
    assertEquals(2, targets.size)
    assertEquals(com.example.data.model.MessagingPlatforms.WHATSAPP, targets[0].preferredPlatform)
    assertEquals(com.example.data.model.MessagingPlatforms.IMO, targets[1].preferredPlatform)
  }

  @Test
  fun coachingAnalytics_optimizedPeerContextMatchesSingleStudentProfile() {
    val specs1 = listOf(
      MarksheetSubjectSpec("es_b_1", "Bangla", "Class 3", 100L, 33L, subjectCode = "b3"),
      MarksheetSubjectSpec("es_m_1", "Math", "Class 3", 100L, 33L, subjectCode = "m3")
    )
    val exams = listOf(
      ExamTermConfig("exam_1", "1st Term", specs1),
      ExamTermConfig("exam_2", "2nd Term", emptyList()),
      ExamTermConfig("exam_3", "3rd Term", emptyList())
    )
    val batch = (1..25).map { idx ->
      StudentRecord(
        id = "stu_$idx",
        classLevel = "Class 3",
        rollNumber = idx.toString(),
        studentNameEn = "Student $idx",
        totalSchoolDays = 100L,
        daysPresent = (70 + (idx % 25)).toLong(),
        examResults = mapOf(
          "exam_1__es_b_1" to (40 + (idx * 2) % 55).toString(),
          "exam_1__es_m_1" to (35 + (idx * 3) % 60).toString()
        )
      )
    }
    val summary = com.example.data.model.StudentCoachingAnalytics.buildGroupSummary(
      students = batch,
      allYearStudents = batch,
      subjects = emptyList(),
      examConfigs = exams,
      isBangla = false
    )
    val sample = batch[10]
    val fromGroup = summary.profilesByStudentId[sample.id]
    assertNotNull(fromGroup)
    val direct = com.example.data.model.StudentCoachingAnalytics.buildStudentProfile(
      student = sample,
      classPeers = batch,
      subjects = emptyList(),
      examConfigs = exams,
      isBangla = false
    )
    assertEquals(direct.overallPct, fromGroup!!.overallPct)
    assertEquals(direct.examAvgPct, fromGroup.examAvgPct)
    assertEquals(direct.attendancePct, fromGroup.attendancePct)
    assertEquals(direct.formTier, fromGroup.formTier)
    assertEquals(direct.scorecard5Metrics, fromGroup.scorecard5Metrics)
  }

  @Test
  fun coachingAnalytics_handlesBlankIdsEmptyExamsAndExtremeYearsWithoutCrashing() {
    val blankIdStudent = com.example.data.model.StudentRecord(
      id = "",
      classLevel = "Class 3",
      rollNumber = "1",
      studentNameBn = "অজানা শিক্ষার্থী",
      academicYear = 0L
    )
    val dupA = com.example.data.model.StudentRecord(
      id = "dup_id",
      classLevel = "Class 3",
      rollNumber = "2",
      studentNameEn = "Student A"
    )
    val dupB = com.example.data.model.StudentRecord(
      id = "dup_id",
      classLevel = "Class 3",
      rollNumber = "3",
      studentNameEn = "Student B"
    )
    val students = listOf(blankIdStudent, dupA, dupB)

    val summary = com.example.data.model.StudentCoachingAnalytics.buildGroupSummary(
      students = students,
      allYearStudents = students,
      subjects = emptyList(),
      examConfigs = emptyList(),
      isBangla = false
    )
    assertEquals(3, summary.totalStudents)
    assertTrue(summary.profilesByStudentId.isNotEmpty())

    val single = com.example.data.model.StudentCoachingAnalytics.buildStudentProfile(
      student = blankIdStudent,
      classPeers = students,
      subjects = emptyList(),
      examConfigs = emptyList(),
      isBangla = true
    )
    assertTrue(single.scorecard5Metrics.size == 5)
    assertTrue(single.reportCardSummaryBn.isNotBlank())
  }

  @Test
  fun guardianPublishGate_roundTripsFlagAndStripsUnpublishedTermsReversibly() {
    val t1 = ExamTermConfig(
      examId = "exam_1",
      title = "1st Term",
      subjects = listOf(MarksheetSubjectSpec("es_b", "Bangla", "Class 4", 100L, 33L)),
      publishedForGuardians = true
    )
    val t2 = ExamTermConfig(
      examId = "exam_2",
      title = "2nd Term",
      subjects = listOf(MarksheetSubjectSpec("es_b", "Bangla", "Class 4", 100L, 33L)),
      publishedForGuardians = false
    )
    val t3 = ExamTermConfig(
      examId = "exam_3",
      title = "3rd Term",
      subjects = listOf(MarksheetSubjectSpec("es_b", "Bangla", "Class 4", 100L, 33L)),
      publishedForGuardians = false
    )

    assertEquals(true, t1.toMap()["publishedForGuardians"])
    assertEquals(false, t2.toMap()["publishedForGuardians"])
    val publishedOnly = com.example.data.model.GuardianPrivacyFilter.publishedExams(listOf(t1, t2, t3))
    assertEquals(listOf("exam_1"), publishedOnly.map { it.examId })

    val student = StudentRecord(
      id = "s_g1",
      classLevel = "Class 4",
      rollNumber = "05",
      guardianPhone = "+8801812345678",
      dateOfBirth = "2016-04-12",
      examResults = mapOf(
        "exam_1__es_b" to "82",
        "exam_2__es_b" to "15" // Failing/incomplete unpublished mark!
      )
    )
    assertTrue(com.example.data.model.GuardianPrivacyFilter.phonesMatch("01812345678", student.guardianPhone))
    assertEquals("5", com.example.data.model.GuardianPrivacyFilter.normalizeRoll("005"))
    assertTrue(com.example.data.model.GuardianPrivacyFilter.dobOrBrnMatches(student, "2016-04-12"))

    val guardianSafe = com.example.data.model.GuardianPrivacyFilter.filterStudentForGuardian(student, listOf(t1, t2, t3))
    assertEquals("82", guardianSafe.examResults["exam_1__es_b"])
    assertNull(guardianSafe.examResults["exam_2__es_b"])

    // Simulate Admin instant rollback (unpublishing T1) -> hides ALL terms!
    val rolledBackT1 = t1.copy(publishedForGuardians = false)
    val guardianAfterRollback = com.example.data.model.GuardianPrivacyFilter.filterStudentForGuardian(
      student,
      listOf(rolledBackT1, t2, t3)
    )
    assertTrue(guardianAfterRollback.examResults.isEmpty())
    // Original student record untouched
    assertEquals("15", student.examResults["exam_2__es_b"])
  }

  @Test
  fun fmScoutEngine_computesOvrStarsPercentilePendingFormAndWhatIfWithoutMutation() {
    val specs = listOf(
      MarksheetSubjectSpec("es_m", "Math", "Class 5", 100L, 33L, subjectCode = "m5"),
      MarksheetSubjectSpec("es_b", "Bangla", "Class 5", 100L, 33L, subjectCode = "b5")
    )
    val exams = listOf(
      ExamTermConfig("exam_1", "1st Term", specs, publishedForGuardians = true),
      ExamTermConfig("exam_2", "2nd Term", specs, publishedForGuardians = false),
      ExamTermConfig("exam_3", "3rd Term", specs, publishedForGuardians = false)
    )
    val peerTop = StudentRecord(
      id = "p1",
      classLevel = "Class 5",
      rollNumber = "1",
      studentNameEn = "Rafi",
      totalSchoolDays = 50L,
      daysPresent = 49L,
      examResults = mapOf("exam_1__es_m" to "92", "exam_1__es_b" to "86", "exam_2__es_m" to "40")
    )
    val peerMid = StudentRecord(
      id = "p2",
      classLevel = "Class 5",
      rollNumber = "2",
      studentNameEn = "Mina",
      totalSchoolDays = 50L,
      daysPresent = 40L,
      examResults = mapOf("exam_1__es_m" to "60", "exam_1__es_b" to "64")
    )
    val peerLow = StudentRecord(
      id = "p3",
      classLevel = "Class 5",
      rollNumber = "3",
      studentNameEn = "Rana",
      totalSchoolDays = 50L,
      daysPresent = 25L,
      examResults = mapOf("exam_1__es_m" to "28", "exam_1__es_b" to "36")
    )
    val peers = listOf(peerTop, peerMid, peerLow)
    val logs = listOf(
      com.example.data.model.AttendanceLog(
        id = "2026-03-01",
        academicYear = 2026L,
        classLevel = "Class 5",
        dateKey = "2026-03-01",
        statuses = mapOf("p1" to "P", "p2" to "A")
      )
    )

    val benchmark = com.example.data.model.FmScoutEngine.buildAnonymizedBenchmark(
      classLevel = "Class 5",
      classPeers = peers,
      subjects = emptyList(),
      allExams = exams,
      onlyPublishedExams = true,
      isBangla = false
    )
    assertTrue(benchmark.publishedClassAvgPct > 0)
    assertEquals(3, benchmark.assessedScoresDesc.size)

    val safeChild = com.example.data.model.GuardianPrivacyFilter.filterStudentForGuardian(peerTop, exams)
    val childProfile = com.example.data.model.StudentCoachingAnalytics.buildStudentProfile(
      student = safeChild,
      classPeers = listOf(safeChild),
      subjects = emptyList(),
      examConfigs = exams,
      isBangla = false
    )
    val scout = com.example.data.model.FmScoutEngine.buildScoutMetrics(
      profile = childProfile,
      allExams = exams,
      benchmark = benchmark,
      attendanceLogs = logs,
      guardianMode = true
    )
    assertTrue(scout.ovr in 60..99)
    assertTrue(scout.potentialStars in 1.0f..5.0f)
    assertNotNull(scout.percentile)
    assertEquals(com.example.data.model.FormPillStatus.GOOD, scout.formPills[0].status)
    assertEquals(com.example.data.model.FormPillStatus.PENDING_PUBLISH, scout.formPills[1].status)
    assertNull(scout.formPills[1].percentage)
    assertEquals(1, scout.heatmapCells.size)
    assertEquals("P", scout.heatmapCells[0].statusCode)

    val simInputs = com.example.data.model.WhatIfScoreCalculator.buildSubjectInputs(childProfile)
    val simResult = com.example.data.model.WhatIfScoreCalculator.simulate(
      inputs = simInputs,
      hypotheticalPctByKey = simInputs.associate { it.subjectKey to 98 },
      benchmark = benchmark
    )
    assertEquals(98, simResult.projectedAvgPct)
    assertEquals(1, simResult.projectedRank)
    // Peer marks were never mutated
    assertEquals("40", peerTop.examResults["exam_2__es_m"])
  }

  @Test
  fun teacherClassroomCoachAndVoiceObservations_handlePairingsBenchesScatterAndNotes() {
    val specs = listOf(MarksheetSubjectSpec("es_m", "Math", "Class 5", 100L, 33L))
    val exams = listOf(ExamTermConfig("exam_1", "1st Term", specs))
    val top = StudentRecord(id = "t1", classLevel = "Class 5", rollNumber = "1", studentNameEn = "Top", totalSchoolDays = 40, daysPresent = 38, examResults = mapOf("exam_1__es_m" to "92"))
    val mid = StudentRecord(id = "t2", classLevel = "Class 5", rollNumber = "2", studentNameEn = "Mid", totalSchoolDays = 40, daysPresent = 35, examResults = mapOf("exam_1__es_m" to "65"))
    val low = StudentRecord(id = "t3", classLevel = "Class 5", rollNumber = "3", studentNameEn = "Low", totalSchoolDays = 40, daysPresent = 20, examResults = mapOf("exam_1__es_m" to "25"))
    val list = listOf(top, mid, low)
    val summary = com.example.data.model.StudentCoachingAnalytics.buildGroupSummary(list, list, emptyList(), exams, isBangla = false)
    val profiles = summary.profilesByStudentId.values.toList()

    val buddies = com.example.data.model.TeacherClassroomCoachEngine.buildStudyBuddyPairings(profiles)
    assertTrue(buddies.isNotEmpty())
    assertEquals("t3", buddies.first().mentee.student.id)
    assertEquals("t1", buddies.first().mentor.student.id)

    val benches = com.example.data.model.TeacherClassroomCoachEngine.buildClassroomBenches(profiles, offsetSeed = 1)
    assertEquals(2, benches.size)

    val scatter = com.example.data.model.TeacherClassroomCoachEngine.buildFourQuadrantPoints(profiles)
    assertEquals(3, scatter.size)
    assertTrue(scatter.any { it.quadrant == com.example.data.model.ScatterQuadrant.STAR_PERFORMERS })
    assertTrue(scatter.any { it.quadrant == com.example.data.model.ScatterQuadrant.CRITICAL_RISK })

    val withNote = com.example.data.model.VoiceObservationHelper.appendObservation(low, "খুব ভালো উন্নতি করছে", nowMs = 1710000000000L)
    val notes = com.example.data.model.VoiceObservationHelper.readObservations(withNote)
    assertEquals(1, notes.size)
    assertEquals("খুব ভালো উন্নতি করছে", notes[0].text)
    val deleted = com.example.data.model.VoiceObservationHelper.deleteObservation(withNote, notes[0].noteKey)
    assertTrue(com.example.data.model.VoiceObservationHelper.readObservations(deleted).isEmpty())
  }

  @Test
  fun academicYearArchivePolicy_enforcesTwoMonthGracePeriodAndMarchAutoLock() {
    val jan15_2027 = java.util.Calendar.getInstance().apply {
      clear()
      set(2027, java.util.Calendar.JANUARY, 15, 10, 0, 0)
    }
    val feb28_2027 = java.util.Calendar.getInstance().apply {
      clear()
      set(2027, java.util.Calendar.FEBRUARY, 28, 10, 0, 0)
    }
    val mar01_2027 = java.util.Calendar.getInstance().apply {
      clear()
      set(2027, java.util.Calendar.MARCH, 1, 0, 1, 0)
    }

    // Current year (2027) is always editable
    val evalCurrent = com.example.data.model.AcademicYearArchivePolicy.evaluate(
      academicYear = 2027,
      unlockedArchiveYears = emptyList(),
      now = mar01_2027
    )
    assertEquals(com.example.data.model.YearEditLockStatus.CURRENT_OR_FUTURE, evalCurrent.status)
    assertTrue(evalCurrent.isMarksEditable)

    // Previous year (2026) during Jan & Feb 2027 is in editable 2-month grace window
    val evalJan = com.example.data.model.AcademicYearArchivePolicy.evaluate(
      academicYear = 2026,
      unlockedArchiveYears = emptyList(),
      now = jan15_2027
    )
    assertEquals(com.example.data.model.YearEditLockStatus.GRACE_PERIOD_EDITABLE, evalJan.status)
    assertTrue(evalJan.isMarksEditable)
    assertEquals(45, evalJan.daysRemainingInGrace)

    val evalFeb28 = com.example.data.model.AcademicYearArchivePolicy.evaluate(
      academicYear = 2026,
      unlockedArchiveYears = emptyList(),
      now = feb28_2027
    )
    assertEquals(com.example.data.model.YearEditLockStatus.GRACE_PERIOD_EDITABLE, evalFeb28.status)
    assertEquals(1, evalFeb28.daysRemainingInGrace)

    // From March 1 onward, 2026 automatically locks read-only
    val evalMar1 = com.example.data.model.AcademicYearArchivePolicy.evaluate(
      academicYear = 2026,
      unlockedArchiveYears = emptyList(),
      now = mar01_2027
    )
    assertEquals(com.example.data.model.YearEditLockStatus.ARCHIVED_LOCKED, evalMar1.status)
    assertFalse(evalMar1.isMarksEditable)
    assertTrue(evalMar1.isArchivedLocked)

    // Admin emergency unlock overrides the lock temporarily
    val evalUnlocked = com.example.data.model.AcademicYearArchivePolicy.evaluate(
      academicYear = 2026,
      unlockedArchiveYears = listOf(2026L),
      now = mar01_2027
    )
    assertEquals(com.example.data.model.YearEditLockStatus.ADMIN_EMERGENCY_UNLOCKED, evalUnlocked.status)
    assertTrue(evalUnlocked.isMarksEditable)
    assertTrue(evalUnlocked.isEmergencyUnlocked)
  }

  @Test
  fun lifelongPortfolioEngine_preservesContinuousTraitsAndCarryForwardBaseline() {
    val subEng = SubjectDefinition(
      id = "sub_eng",
      name = "English",
      gradeScope = GradeScopes.ALL_CLASSES,
      fields = listOf(
        SubjectFieldDef("f_speak", "Speaking", com.example.data.model.CustomFieldTypes.LEVEL, 0L),
        SubjectFieldDef("f_test", "Class Test", com.example.data.model.CustomFieldTypes.NUMBER, 20L),
        SubjectFieldDef("f_lead", "Group Leader", com.example.data.model.CustomFieldTypes.YES_NO, 0L)
      )
    )
    val specs2026 = listOf(
      MarksheetSubjectSpec("es_ban", "Bangla", "Class 4", 100L, 33L, subjectCode = "b4"),
      MarksheetSubjectSpec("es_math", "Math", "Class 4", 100L, 33L, subjectCode = "m4")
    )
    val configs = listOf(
      ExamTermConfig("exam_1", "1st Term", specs2026, publishedForGuardians = true),
      ExamTermConfig("exam_2", "2nd Term", emptyList(), publishedForGuardians = false),
      ExamTermConfig("exam_3", "3rd Term", emptyList(), publishedForGuardians = false)
    )

    // 2026 student: Strong in Bangla (86%), Weak in Math (28%), skilled Group Leader & drawing
    val stu2026 = StudentRecord(
      id = "stu_2026",
      uniqueStudentId = "STU_2024_007",
      academicYear = 2026L,
      classLevel = "Class 4",
      rollNumber = "7",
      studentNameBn = "তানভীর",
      totalSchoolDays = 50L,
      daysPresent = 45L,
      subjectValues = mapOf(
        "sub_eng__f_speak" to "Mastered",
        "sub_eng__f_test" to "18",
        "sub_eng__f_lead" to "Yes"
      ),
      examResults = mapOf("exam_1__es_ban" to "86", "exam_1__es_math" to "28")
    ).withTalents(interested = listOf("storytelling"), skilled = listOf("drawing", "cub_scout"), custom = emptyList())
      .let {
        com.example.data.model.VoiceObservationHelper.appendObservation(
          student = it,
          noteText = "দলনেতা হিসেবে চমৎকার নেতৃত্ব দেয়",
          nowMs = 1773300000000L
        )
      }

    // Qualitative subject competencies carry forward while numeric counters reset
    val carriedSubjects = com.example.data.model.LifelongPortfolioEngine.carryForwardSubjectValues(
      student = stu2026,
      subjects = listOf(subEng)
    )
    assertEquals("Mastered", carriedSubjects["sub_eng__f_speak"])
    assertEquals("Yes", carriedSubjects["sub_eng__f_lead"])
    assertNull(carriedSubjects["sub_eng__f_test"])

    // Compact carry-forward baseline round-trips cleanly within Firestore length bounds
    val baseline = com.example.data.model.LifelongPortfolioEngine.buildCarryForwardBaseline(
      student = stu2026,
      subjects = listOf(subEng),
      examConfigs = configs
    )
    val encoded = baseline.encodeCompact()
    assertTrue(encoded.length <= 290)
    val decoded = com.example.data.model.CarryForwardBaseline.decodeOrNull(encoded)
    assertNotNull(decoded)
    assertEquals(2026, decoded!!.sourceYear)
    assertTrue(decoded.strongSubjects.any { it.contains("Bangla") })
    assertTrue(decoded.weakSubjects.any { it.contains("Math") })

    // 2027 promoted student starts Day 1 with 0 current marks but carries forward baseline + overcomes Math weakness
    val specs2027 = listOf(
      MarksheetSubjectSpec("es_ban", "Bangla", "Class 5", 100L, 33L, subjectCode = "b5"),
      MarksheetSubjectSpec("es_math", "Math", "Class 5", 100L, 33L, subjectCode = "m5")
    )
    val configs2027 = listOf(
      ExamTermConfig("exam_1", "1st Term", specs2027, publishedForGuardians = true),
      ExamTermConfig("exam_2", "2nd Term", emptyList(), publishedForGuardians = false),
      ExamTermConfig("exam_3", "3rd Term", emptyList(), publishedForGuardians = false)
    )
    val stu2027Day1 = StudentRecord(
      id = "stu_2027",
      uniqueStudentId = "STU_2024_007",
      academicYear = 2027L,
      classLevel = "Class 5",
      rollNumber = "5",
      studentNameBn = "তানভীর",
      subjectValues = carriedSubjects,
      customValues = mapOf(com.example.data.model.CarryForwardBaseline.CUSTOM_VALUE_KEY to encoded)
    ).withTalents(interested = listOf("storytelling"), skilled = listOf("drawing", "cub_scout"), custom = emptyList())

    val day1EmptyProfile = com.example.data.model.StudentCoachingAnalytics.buildStudentProfile(
      student = stu2027Day1,
      classPeers = listOf(stu2027Day1),
      subjects = listOf(subEng),
      examConfigs = configs2027,
      isBangla = false
    )
    val withCarryProfile = com.example.data.model.LifelongPortfolioEngine.applyBaselineIfCurrentYearEmpty(
      profile = day1EmptyProfile,
      baseline = decoded,
      isBangla = false
    )
    assertEquals(baseline.examAvgPct, withCarryProfile.examAvgPct)
    assertTrue(withCarryProfile.strongSubjects.any { it.subjectName.contains("Bangla") })
    assertTrue(withCarryProfile.weakSubjects.any { it.subjectName.contains("Math") })
    assertTrue(withCarryProfile.actionPlan.isNotEmpty())

    // Now suppose in 2027 student improves Math to 80%! Portfolio detects Math weakness as resolved
    val schoolConfigsAllClasses = listOf(
      ExamTermConfig("exam_1", "1st Term", specs2026 + specs2027, publishedForGuardians = true),
      ExamTermConfig("exam_2", "2nd Term", emptyList(), publishedForGuardians = false),
      ExamTermConfig("exam_3", "3rd Term", emptyList(), publishedForGuardians = false)
    )
    val stu2027Scored = stu2027Day1.copy(
      examResults = mapOf("exam_1__es_ban" to "88", "exam_1__es_math" to "80")
    )
    val teacherPortfolio = com.example.data.model.LifelongPortfolioEngine.buildPortfolio(
      currentStudent = stu2027Scored,
      historyRecords = listOf(stu2026, stu2027Scored),
      subjects = listOf(subEng),
      examConfigs = schoolConfigsAllClasses,
      isBangla = false,
      guardianMode = false
    )
    assertEquals(2, teacherPortfolio.snapshotsAsc.size)
    assertTrue("Bangla" in teacherPortfolio.recurringStrengths)
    assertTrue("Math" in teacherPortfolio.resolvedWeaknesses)
    assertTrue("drawing" in teacherPortfolio.continuousTalents)
    assertTrue(teacherPortfolio.aggregatedObservations.isNotEmpty())

    // Guardian mode hides private teacher observation notes while keeping lifelong strengths & talents
    val guardianPortfolio = com.example.data.model.LifelongPortfolioEngine.buildPortfolio(
      currentStudent = stu2027Scored,
      historyRecords = listOf(stu2026, stu2027Scored),
      subjects = listOf(subEng),
      examConfigs = schoolConfigsAllClasses,
      isBangla = false,
      guardianMode = true
    )
    assertTrue(guardianPortfolio.aggregatedObservations.isEmpty())
    assertTrue("Bangla" in guardianPortfolio.recurringStrengths)
    assertTrue("drawing" in guardianPortfolio.continuousTalents)
  }

  @Test
  fun contactsAndGroupHelper_deduplicatesSiblingsIncludesTeachersAndValidatesInviteLinks() {
    val stuC5 = StudentRecord(
      id = "s_c5",
      uniqueStudentId = "STU_2026_001",
      classLevel = "Class 5",
      rollNumber = "1",
      studentNameBn = "রাফি",
      guardianPhone = "01711-223344"
    )
    val stuC5Sibling = StudentRecord(
      id = "s_c5_sib",
      uniqueStudentId = "STU_2026_002",
      classLevel = "Class 5",
      rollNumber = "2",
      studentNameBn = "মিনা; আক্তার",
      guardianPhone = "+8801711223344"
    )
    val stuC2 = StudentRecord(
      id = "s_c2",
      classLevel = "Class 2",
      rollNumber = "4",
      studentNameEn = "Tariq",
      guardianPhone = "01811000000"
    )
    val stuBlankPhone = StudentRecord(
      id = "s_blank",
      classLevel = "Class 5",
      rollNumber = "9",
      studentNameEn = "NoPhone",
      guardianPhone = "123"
    )
    val stuDeleted = StudentRecord(
      id = "s_del",
      classLevel = "Class 5",
      rollNumber = "10",
      studentNameEn = "Deleted",
      guardianPhone = "01911000000",
      deleted = true
    )

    val teachers = listOf(
      com.example.data.model.SchoolTeacherMember(
        deviceId = "t1",
        name = "Head Teacher",
        nameBn = "প্রধান শিক্ষক",
        phoneNumber = "01755667788",
        designation = "প্রধান শিক্ষক",
        approvalStatus = "APPROVED"
      ),
      com.example.data.model.SchoolTeacherMember(
        deviceId = "t_pending",
        name = "Pending Teacher",
        phoneNumber = "01611998877",
        approvalStatus = "PENDING"
      ),
      com.example.data.model.SchoolTeacherMember(
        deviceId = "t_same_as_parent",
        name = "Parent Teacher",
        phoneNumber = "01711223344",
        approvalStatus = "APPROVED"
      )
    )

    // 1. Class 5 scope merges siblings sharing +8801711223344, excludes deleted/short/Class 2, includes approved teacher only
    val c5Preview = com.example.messaging.ContactsAndGroupHelper.buildContactsExport(
      students = listOf(stuC5, stuC5Sibling, stuC2, stuBlankPhone, stuDeleted),
      teachers = teachers,
      classScope = "Class 5",
      schoolName = "Sreepur GPS",
      includeTeachers = true,
      isBangla = false
    )
    assertEquals("C5-", c5Preview.searchPrefix)
    assertEquals(1, c5Preview.guardianContactCount)
    assertEquals(1, c5Preview.teacherContactCount)
    assertEquals(2, c5Preview.contactCount)
    val vcfText = c5Preview.vcfBytes.toString(Charsets.UTF_8)
    assertTrue(vcfText.contains("C5-1 রাফি & 2 মিনা\\; আক্তার"))
    assertTrue(vcfText.contains("+8801711223344"))
    assertTrue(vcfText.contains("C5-Teacher - প্রধান শিক্ষক"))
    assertFalse(vcfText.contains("01611998877"))
    assertFalse(vcfText.contains("01911000000"))

    // 2. Full school scope includes Class 2 guardian too with SCH- prefix
    val allPreview = com.example.messaging.ContactsAndGroupHelper.buildContactsExport(
      students = listOf(stuC5, stuC5Sibling, stuC2),
      teachers = teachers,
      classScope = com.example.messaging.ContactsAndGroupHelper.SCOPE_ALL_SCHOOL,
      schoolName = "Sreepur GPS",
      includeTeachers = false,
      isBangla = true
    )
    assertEquals("SCH-", allPreview.searchPrefix)
    assertEquals(2, allPreview.guardianContactCount)
    assertEquals(0, allPreview.teacherContactCount)

    // 3. WhatsApp invite link validation + workspace map
    assertEquals(
      "https://chat.whatsapp.com/AbCdEf12345",
      com.example.messaging.ContactsAndGroupHelper.normalizeWhatsAppInviteUrl("chat.whatsapp.com/AbCdEf12345")
    )
    assertEquals(
      "https://chat.whatsapp.com/XYZ987",
      com.example.messaging.ContactsAndGroupHelper.normalizeWhatsAppInviteUrl("https://chat.whatsapp.com/XYZ987")
    )
    assertEquals(
      "",
      com.example.messaging.ContactsAndGroupHelper.normalizeWhatsAppInviteUrl("https://evil.example.com/phish")
    )

    val ws = com.example.data.model.SchoolWorkspace(
      schoolId = "139783",
      whatsappGroupLinks = mapOf("Class 5" to "https://chat.whatsapp.com/AbCdEf12345")
    )
    val wsMap = ws.toCreateMap()
    @Suppress("UNCHECKED_CAST")
    val links = wsMap["whatsappGroupLinks"] as Map<String, String>
    assertEquals("https://chat.whatsapp.com/AbCdEf12345", links["Class 5"])
  }

  @Test
  fun bankStylePinSecurity_validatesHashesSealsAndProtectsPrimaryAdmin() {
    // 1. Phone normalization equivalence across local and international formats
    val variants = listOf("01829326100", "+8801829326100", "8801829326100", "1829326100", "01829-326100")
    val normalized = variants.map { com.example.data.model.TeacherProfile.normalizePhone(it) }.distinct()
    assertEquals(listOf("+8801829326100"), normalized)
    variants.forEach { v ->
      assertEquals("01829326100", com.example.data.model.PinSecurityHelper.canonicalPhoneDigits(v))
      assertTrue(com.example.data.model.PinSecurityHelper.phonesEquivalent("01829326100", v))
    }
    assertFalse(com.example.data.model.PinSecurityHelper.phonesEquivalent("01829326100", "01711000000"))

    // 2. SchoolWorkspace.isTeacherAdmin resolves via canonical digits even with different formatting
    val ws = com.example.data.model.SchoolWorkspace(
      schoolId = "139783",
      adminDeviceId = "dev_admin",
      teachers = listOf(
        com.example.data.model.SchoolTeacherMember(
          deviceId = "dev_admin",
          phoneNumber = "+8801829326100",
          role = com.example.data.model.TeacherRoles.ADMIN
        )
      )
    )
    assertTrue(ws.isTeacherAdmin(deviceId = "new_device_id", phoneNumber = "01829326100"))
    assertFalse(ws.isTeacherAdmin(deviceId = "new_device_id", phoneNumber = "01711000000"))

    // 3. PIN format validation (strictly 4-6 numeric digits)
    assertTrue(com.example.data.model.PinSecurityHelper.isValidPin("4829"))
    assertTrue(com.example.data.model.PinSecurityHelper.isValidPin("123456"))
    assertFalse(com.example.data.model.PinSecurityHelper.isValidPin("123"))
    assertFalse(com.example.data.model.PinSecurityHelper.isValidPin("1234567"))
    assertFalse(com.example.data.model.PinSecurityHelper.isValidPin("12ab"))

    // 4. Random 4-digit generator avoids trivial PINs & hashes verify cleanly
    repeat(15) {
      val pin = com.example.data.model.PinSecurityHelper.generateRandom4DigitPin()
      assertTrue(com.example.data.model.PinSecurityHelper.isValidPin(pin))
      assertEquals(4, pin.length)
      val hash = com.example.data.model.PinSecurityHelper.hashPin(pin)
      assertTrue(com.example.data.model.PinSecurityHelper.verifyPin(pin, hash))
      assertFalse(com.example.data.model.PinSecurityHelper.verifyPin("0000", hash))
    }

    // 5. Vault seal/unseal works for Teacher/Guardian, strictly returns empty for Primary Admin
    val docId = com.example.data.model.PinSecurityHelper.accountDocId(
      com.example.data.model.PinAccountRoles.GUARDIAN,
      "01829326100"
    )
    assertEquals("G_01829326100", docId)
    val sealedGuardian = com.example.data.model.PinSecurityHelper.sealVaultPin(
      rawPin = "4829",
      schoolId = "139783",
      docId = docId,
      isPrimaryAdmin = false
    )
    assertTrue(sealedGuardian.startsWith("v1:"))
    assertFalse(sealedGuardian.contains("4829"))
    assertEquals(
      "4829",
      com.example.data.model.PinSecurityHelper.unsealVaultPin(
        sealed = sealedGuardian,
        schoolId = "139783",
        docId = docId,
        isPrimaryAdmin = false
      )
    )

    // Primary Admin MUST NEVER be sealed or unsealed
    assertEquals(
      "",
      com.example.data.model.PinSecurityHelper.sealVaultPin(
        rawPin = "4829",
        schoolId = "139783",
        docId = "T_01829326100",
        isPrimaryAdmin = true
      )
    )
    val adminRec = com.example.data.model.PinAccountRecord(
      id = "T_01829326100",
      schoolId = "139783",
      role = com.example.data.model.PinAccountRoles.TEACHER,
      isPrimaryAdmin = true,
      fullName = "Head Teacher",
      phoneNumber = "01829326100",
      vaultPinProtected = sealedGuardian // even if non-empty, reveal & write map MUST clear it
    )
    assertEquals("", adminRec.revealVaultPin())
    assertEquals("", adminRec.toWriteMap("139783", includeCreatedAt = false)["vaultPinProtected"])

    // 6. 30-day offline admin cache TTL constant
    assertEquals(30L * 24L * 60L * 1000L * 60L, com.example.data.local.AppPreferences.ADMIN_CACHE_TTL_MS)
  }

  @Test
  fun subjectPriorityClassifier_prioritizesCoreAndExcludesAuxiliaryFromOverview() {
    // 1. Bilingual case-insensitive & NFC classification
    assertEquals(
      com.example.data.model.SubjectPriorityTier.CATEGORY_A_PLUS,
      com.example.data.model.SubjectPriorityClassifier.classify("বাংলা").tier
    )
    assertEquals(
      com.example.data.model.SubjectPriorityTier.CATEGORY_A_PLUS,
      com.example.data.model.SubjectPriorityClassifier.classify("আমার বাংলা বই").tier
    )
    assertEquals(
      com.example.data.model.SubjectPriorityTier.CATEGORY_A_PLUS,
      com.example.data.model.SubjectPriorityClassifier.classify("english for today").tier
    )
    assertEquals(
      com.example.data.model.SubjectPriorityTier.CATEGORY_A_PLUS,
      com.example.data.model.SubjectPriorityClassifier.classify("ইংরেজি").tier
    )
    assertEquals(
      com.example.data.model.SubjectPriorityTier.CATEGORY_A_PLUS,
      com.example.data.model.SubjectPriorityClassifier.classify("প্রাথমিক গণিত").tier
    )
    assertEquals(
      com.example.data.model.SubjectPriorityTier.CATEGORY_A_PLUS,
      com.example.data.model.SubjectPriorityClassifier.classify("Mathematics").tier
    )

    // Category A (must NOT misclassify "বাংলাদেশ ও বিশ্বপরিচয়" as Category A+ Bangla)
    assertEquals(
      com.example.data.model.SubjectPriorityTier.CATEGORY_A,
      com.example.data.model.SubjectPriorityClassifier.classify("প্রাথমিক বিজ্ঞান").tier
    )
    assertEquals(
      com.example.data.model.SubjectPriorityTier.CATEGORY_A,
      com.example.data.model.SubjectPriorityClassifier.classify("বাংলাদেশ ও বিশ্বপরিচয়").tier
    )
    assertEquals(
      com.example.data.model.SubjectPriorityTier.CATEGORY_A,
      com.example.data.model.SubjectPriorityClassifier.classify("বাংলাদেশ ও বিশ্বপরিচয়").tier
    )
    assertEquals(
      com.example.data.model.SubjectPriorityTier.CATEGORY_A,
      com.example.data.model.SubjectPriorityClassifier.classify("bgs").tier
    )

    // Auxiliary subjects & defensive null/blank fallback
    listOf(
      "শারীরিক ও মানসিক স্বাস্থ্য শিক্ষা",
      "শিল্পকলা",
      "ধর্ম শিক্ষা",
      "Music",
      "",
      "   ",
      null
    ).forEach { aux ->
      assertEquals(
        com.example.data.model.SubjectPriorityTier.AUXILIARY,
        com.example.data.model.SubjectPriorityClassifier.classify(aux).tier
      )
    }

    // 2. End-to-end Coaching Profile prioritization & Auxiliary exclusion
    val specs = listOf(
      com.example.data.model.MarksheetSubjectSpec("sub_rel", "ধর্ম শিক্ষা", "All Classes", 100L, 33L),
      com.example.data.model.MarksheetSubjectSpec("sub_art", "শিল্পকলা", "All Classes", 100L, 33L),
      com.example.data.model.MarksheetSubjectSpec("sub_health", "শারীরিক ও মানসিক স্বাস্থ্য শিক্ষা", "All Classes", 100L, 33L),
      com.example.data.model.MarksheetSubjectSpec("sub_bgs", "বাংলাদেশ ও বিশ্বপরিচয়", "All Classes", 100L, 33L),
      com.example.data.model.MarksheetSubjectSpec("sub_sci", "প্রাথমিক বিজ্ঞান", "All Classes", 100L, 33L),
      com.example.data.model.MarksheetSubjectSpec("sub_math", "প্রাথমিক গণিত", "All Classes", 100L, 33L),
      com.example.data.model.MarksheetSubjectSpec("sub_eng", "English for Today", "All Classes", 100L, 33L),
      com.example.data.model.MarksheetSubjectSpec("sub_ban", "আমার বাংলা বই", "All Classes", 100L, 33L)
    )
    val exams = listOf(
      com.example.data.model.ExamTermConfig(examId = "exam_1", title = "1st Term", subjects = specs),
      com.example.data.model.ExamTermConfig(examId = "exam_2", title = "2nd Term", subjects = specs),
      com.example.data.model.ExamTermConfig(examId = "exam_3", title = "3rd Term", subjects = specs)
    )
    val student = com.example.data.model.StudentRecord(
      id = "stu_core_test",
      academicYear = 2026L,
      classLevel = "Class 5",
      rollNumber = "1",
      studentNameEn = "Rafi",
      examResults = mapOf(
        "exam_1__sub_rel" to "98",   // Auxiliary high score -> MUST be excluded from Top Strengths
        "exam_1__sub_art" to "95",   // Auxiliary high score -> MUST be excluded from Top Strengths
        "exam_1__sub_health" to "20",// Auxiliary low score  -> MUST be excluded from Focus Needed & Action Plan
        "exam_1__sub_sci" to "90",   // Category A strong -> comes AFTER Category A+ strong
        "exam_1__sub_ban" to "80",   // Category A+ strong -> comes FIRST in Top Strengths
        "exam_1__sub_eng" to "42",   // Category A+ weak  -> comes FIRST in Focus Needed & Action Plan
        "exam_1__sub_math" to "60",  // Category A+ mid
        "exam_1__sub_bgs" to "30"    // Category A weak   -> comes AFTER Category A+ weak
      )
    )

    val profile = com.example.data.model.StudentCoachingAnalytics.buildStudentProfile(
      student = student,
      classPeers = listOf(student),
      subjects = emptyList(),
      examConfigs = exams,
      isBangla = false
    )

    // Full marksheet / subjectMetrics keeps ALL 8 subjects completely intact
    assertEquals(8, profile.subjectMetrics.size)

    // Core display order: Category A+ (Bangla, English, Math) first, then Category A (Science, BGS); Auxiliary excluded
    val coreOrderNames = com.example.data.model.SubjectPriorityClassifier
      .coreSubjectsInDisplayOrder(profile.subjectMetrics)
      .map { it.subjectName }
    assertEquals(
      listOf("আমার বাংলা বই", "English for Today", "প্রাথমিক গণিত", "প্রাথমিক বিজ্ঞান", "বাংলাদেশ ও বিশ্বপরিচয়"),
      coreOrderNames
    )

    // Top Strengths: Category A+ ("আমার বাংলা বই" 80%) BEFORE Category A ("প্রাথমিক বিজ্ঞান" 90%); Auxiliary excluded
    assertEquals(
      listOf("আমার বাংলা বই", "প্রাথমিক বিজ্ঞান"),
      profile.strongSubjects.map { it.subjectName }
    )

    // Focus Needed: Category A+ ("English for Today" 42%) BEFORE Category A ("বাংলাদেশ ও বিশ্বপরিচয়" 30%); Auxiliary excluded
    assertEquals(
      listOf("English for Today", "বাংলাদেশ ও বিশ্বপরিচয়"),
      profile.weakSubjects.map { it.subjectName }
    )

    // Teacher & Guardian Action Plan references prioritized Category A+ subject, never Auxiliary
    val combinedPlanText = profile.actionPlan.joinToString(" | ") { "${it.titleEn} ${it.detailEn}" }
    assertTrue(combinedPlanText.contains("English for Today"))
    assertFalse(combinedPlanText.contains("শারীরিক"))
    assertFalse(combinedPlanText.contains("ধর্ম"))
    assertFalse(combinedPlanText.contains("শিল্পকলা"))
  }

  @Test
  fun teacherSavedPasswords_supportArbitraryLengthAndCharacters_whilePinHelperStaysStrict() {
    val samples = listOf(
      "ab",
      "123",
      "Teacher@2026!",
      "MyVeryLongLegacyTeacherPassword_2026#",
      "4829"
    )
    for (pwd in samples) {
      val hashed = com.example.data.model.TeacherProfile.hashPassword(pwd)
      assertTrue("Expected verifyPassword to accept '$pwd'", com.example.data.model.TeacherProfile.verifyPassword(pwd, hashed))
      assertFalse(com.example.data.model.TeacherProfile.verifyPassword("${pwd}x", hashed))
    }

    // Strict PIN helper remains 4-6 digits for PIN issuance & Guardian PINs
    assertTrue(com.example.data.model.PinSecurityHelper.isValidPin("4829"))
    assertTrue(com.example.data.model.PinSecurityHelper.isValidPin("482910"))
    assertFalse(com.example.data.model.PinSecurityHelper.isValidPin("123"))
    assertFalse(com.example.data.model.PinSecurityHelper.isValidPin("Teacher@2026!"))
  }

  @Test
  fun smartRoutineDefaults_supportsSunToThuTwoShiftsAndMyClassesFilter() {
    val merged = com.example.data.model.SmartRoutineDefaults.mergedAllClassRoutines(
      savedRoutines = emptyList(),
      schoolId = "139783"
    )
    assertEquals(com.example.data.model.ClassLevels.ALL.size, merged.size)

    // Pre-Primary has 1 continuous activity slot Sun-Thu
    val prePrimary = merged.first { it.classLevel == "Pre-Primary" }
    assertEquals(5, prePrimary.days.size)
    assertEquals("SUN", prePrimary.days.first().dayKey)
    assertEquals("THU", prePrimary.days.last().dayKey)

    // Class 4 (2nd shift) includes 5 teaching periods + 1 Lunch & Prayer Break
    val class4 = merged.first { it.classLevel == "Class 4" }
    val sunPeriods = class4.dayPeriods("SUN")
    assertEquals(6, sunPeriods.size)
    assertEquals(1, sunPeriods.count { it.isBreak })
    assertEquals("1:25 PM", sunPeriods.first { it.isBreak }.startTime)

    // Assign a teacher to Class 4 Monday Period 1 & verify findMyUpcomingClasses catches it on Sunday (tomorrow=MON)
    val updatedMon = class4.dayPeriods("MON").mapIndexed { idx, slot ->
      if (idx == 0) slot.copy(teacherName = "Kamal Hossain") else slot
    }
    val customRoutines = merged.map {
      if (it.classLevel == "Class 4") it.withDayPeriods("MON", updatedMon) else it
    }
    val sundayCal = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.MARCH, 15) // Sunday
    }
    val upcoming = com.example.data.model.SmartRoutineDefaults.findMyUpcomingClasses(
      routines = customRoutines,
      teacherNames = listOf("kamal hossain"),
      calendar = sundayCal
    )
    assertEquals(1, upcoming.size)
    assertTrue(upcoming.first().isTomorrow)
    assertEquals("Class 4", upcoming.first().classLevel)
    assertEquals("Kamal Hossain", upcoming.first().slot.teacherName)
  }

  @Test
  fun nctbPedagogyCatalog_andLessonPlanRecord_startEmptyAndProvideSubjectChips() {
    val emptyPlan = com.example.data.model.LessonPlanRecord()
    assertEquals("", emptyPlan.lessonTitle)
    assertEquals("", emptyPlan.learningOutcomes)
    assertEquals(3, emptyPlan.stages.size)
    assertTrue(emptyPlan.stages.all { it.teacherActivity.isBlank() && it.studentActivity.isBlank() })

    val banglaChips = com.example.data.model.NctbPedagogyCatalog.chipsForSubject("আমার বাংলা বই")
    assertTrue(banglaChips.any { it.chipLabelEn == "Pronunciation" })
    val englishChips = com.example.data.model.NctbPedagogyCatalog.chipsForSubject("English for Today")
    assertTrue(englishChips.any { it.chipLabelEn == "Phonics & Listening" })
    val mathChips = com.example.data.model.NctbPedagogyCatalog.chipsForSubject("প্রাথমিক গণিত")
    assertTrue(mathChips.any { it.chipLabelEn == "CPA Method" })
  }

  @Test
  fun studentTalents_supportInterestedSkilledCustomAndDeduplication() {
    val base = com.example.data.model.StudentRecord(
      id = "stu_talent_1",
      studentNameEn = "Nadia",
      customValues = mapOf("cf_govt_cub_pack" to "Yes")
    )
    // cub_scout inferred as skilled if not in interested
    assertTrue("cub_scout" in base.skilledTalents())

    // Custom talent tag in skilled overrides interested so it doesn't duplicate
    val withCustom = base.withTalents(
      interested = listOf("drawing", "নাচ"),
      skilled = listOf("recitation", "নাচ"), // "নাচ" in interested -> stripped from skilled
      custom = listOf("নাচ", "বিতর্ক")
    )
    assertTrue("নাচ" in withCustom.interestedTalents())
    assertFalse("নাচ" in withCustom.skilledTalents())
    assertEquals(listOf("নাচ", "বিতর্ক"), withCustom.customTalents())

    // 2nd tap promotes "নাচ" from interested to skilled
    val promoted = withCustom.withTalents(
      interested = listOf("drawing"),
      skilled = listOf("recitation", "নাচ"),
      custom = listOf("নাচ", "বিতর্ক")
    )
    assertFalse("নাচ" in promoted.interestedTalents())
    assertTrue("নাচ" in promoted.skilledTalents())
  }

  @Test
  fun smartNotificationItem_scopesGuardianAndTeacherAdminProperly() {
    val guardianNotice = com.example.data.model.SmartNotificationItem(
      id = "n1",
      recipientRole = com.example.data.model.NotificationRecipientRoles.GUARDIAN,
      recipientPhone = "+8801711223344",
      relatedStudentId = "stu_1"
    )
    assertTrue(guardianNotice.matchesGuardian("01711223344", setOf("stu_1")))
    assertFalse(guardianNotice.matchesGuardian("01800000000", setOf("stu_1")))
    assertFalse(guardianNotice.matchesGuardian("01711223344", setOf("stu_other")))
    assertFalse(guardianNotice.matchesTeacherOrAdmin(isAdmin = true))

    val adminOnly = com.example.data.model.SmartNotificationItem(
      id = "n2",
      recipientRole = com.example.data.model.NotificationRecipientRoles.ADMIN
    )
    assertTrue(adminOnly.matchesTeacherOrAdmin(isAdmin = true))
    assertFalse(adminOnly.matchesTeacherOrAdmin(isAdmin = false))
    assertFalse(adminOnly.matchesGuardian("01711223344", setOf("stu_1")))

    val allUsers = com.example.data.model.SmartNotificationItem(
      id = "n3",
      recipientRole = com.example.data.model.NotificationRecipientRoles.ALL
    )
    assertTrue(allUsers.matchesGuardian("01711223344", emptySet()))
    assertTrue(allUsers.matchesTeacherOrAdmin(isAdmin = false))
  }

  @Test
  fun pinSecurity_lockoutAndSessionVersionHelpers_behaveDeterministically() {
    val now = 1_700_000_000_000L
    assertEquals(5, com.example.data.model.PinSecurityHelper.LOCKOUT_THRESHOLD)
    assertEquals(15L * 60L * 1000L, com.example.data.model.PinSecurityHelper.LOCKOUT_DURATION_MS)

    val lockedUntil = now + 90_000L
    assertTrue(com.example.data.model.PinSecurityHelper.isLockoutActive(lockedUntil, now))
    assertFalse(com.example.data.model.PinSecurityHelper.isLockoutActive(lockedUntil, lockedUntil))
    assertEquals(90L, com.example.data.model.PinSecurityHelper.remainingLockoutSeconds(lockedUntil, now))
    assertTrue(com.example.data.model.PinSecurityHelper.formatLockoutRemaining(lockedUntil, isBangla = false, nowMs = now).contains("1m 30s"))

    val recDefault = com.example.data.model.PinAccountRecord(id = "G_01711223344", sessionVersion = 0L)
    assertEquals(1L, recDefault.effectiveSessionVersion())
    val recBumped = recDefault.copy(sessionVersion = 2L)
    assertTrue(recBumped.effectiveSessionVersion() > recDefault.effectiveSessionVersion())
  }

  @Test
  fun govtPortalHelper_stipendAttendanceThresholdAndDropdownOptions_workAsSpecified() {
    assertNotNull(com.example.data.model.GovtPortalHelper.dropdownOptionsForField("cf_govt_blood_group", "Blood Group"))
    assertNotNull(com.example.data.model.GovtPortalHelper.dropdownOptionsForField("cf_govt_gender", "Gender"))
    assertNotNull(com.example.data.model.GovtPortalHelper.dropdownOptionsForField("cf_govt_religion", "Religion"))
    assertNotNull(com.example.data.model.GovtPortalHelper.dropdownOptionsForField("cf_govt_mfs_provider", "MFS Provider"))
    assertNull(com.example.data.model.GovtPortalHelper.dropdownOptionsForField("cf_custom", "Favorite Hobby"))

    val student = StudentRecord(
      id = "stu_stipend",
      classLevel = "Class 3",
      academicYear = 2026L,
      totalSchoolDays = 20L,
      daysPresent = 16L // 80%
    )
    // With monthly attendance logs = 4/5 present (80%): passes 80% threshold, fails 85% threshold
    val logs = (1..5).map { day ->
      com.example.data.model.AttendanceLog(
        id = "log_$day",
        schoolId = "139783",
        academicYear = 2026L,
        classLevel = "Class 3",
        dateKey = "2026-03-0$day",
        monthKey = "2026-03",
        statuses = mapOf(
          "stu_stipend" to if (day <= 4) com.example.data.model.AttendanceCodes.PRESENT else com.example.data.model.AttendanceCodes.ABSENT
        )
      )
    }
    val at80 = com.example.data.model.GovtPortalHelper.computeStipendAttendanceEligibility(student, logs, thresholdPct = 80)
    assertEquals(80, at80.percentage)
    assertTrue(at80.usedMonthlyLogs)
    assertTrue(at80.isEligible)

    val at85 = com.example.data.model.GovtPortalHelper.computeStipendAttendanceEligibility(student, logs, thresholdPct = 85)
    assertEquals(80, at85.percentage)
    assertFalse(at85.isEligible)

    // Fallback to student's cumulative days when monthly logs are empty
    val fallback80 = com.example.data.model.GovtPortalHelper.computeStipendAttendanceEligibility(student, emptyList(), thresholdPct = 80)
    assertFalse(fallback80.usedMonthlyLogs)
    assertTrue(fallback80.isEligible)
  }

  @Test
  fun classTimerScheduler_evaluatesPreWarningAndSilentPeriodEndWindows() {
    val slot = com.example.data.model.RoutinePeriodSlot(
      periodNumber = 1,
      startTime = "10:00 AM",
      endTime = "10:40 AM",
      subjectName = "গণিত",
      teacherName = "Kamal Hossain",
      isBreak = false
    )
    val routine = com.example.data.model.SchoolRoutineDoc(
      id = "Class 4",
      classLevel = "Class 4"
    ).withDayPeriods("SUN", listOf(slot))

    // Sunday 10:35 AM -> 5 minutes remaining -> PRE_END_WARNING
    val preCal = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.MARCH, 15, 10, 35, 0)
    }
    val preTriggers = com.example.util.ClassTimerScheduler.evaluateDueTriggers(
      routines = listOf(routine),
      teacherNames = listOf("Kamal Hossain"),
      nowCal = preCal,
      warningMinutes = 5
    )
    assertEquals(1, preTriggers.size)
    assertEquals(com.example.util.ClassTimerPhase.PRE_END_WARNING, preTriggers.first().phase)
    assertEquals(5, preTriggers.first().minutesRemaining)

    // Sunday 10:40 AM -> PERIOD_END (bangla digits supported too)
    val endCal = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.MARCH, 15, 10, 40, 0)
    }
    val endTriggers = com.example.util.ClassTimerScheduler.evaluateDueTriggers(
      routines = listOf(routine),
      teacherNames = listOf("kamal hossain"),
      nowCal = endCal,
      warningMinutes = 5
    )
    assertEquals(1, endTriggers.size)
    assertEquals(com.example.util.ClassTimerPhase.PERIOD_END, endTriggers.first().phase)
    assertEquals(640, com.example.util.ClassTimerScheduler.parseTimeToMinutesOfDay("১০:৪০ AM"))
  }

  @Test
  fun excelBackupManager_definesFiveValidSheetsUnder31Chars() {
    val sheets = com.example.export.ExcelBackupManager.FIVE_SHEET_NAMES
    assertEquals(5, sheets.size)
    assertTrue(sheets.all { it.isNotBlank() && it.length <= 31 })
  }

  @Test
  fun writeVersionGuard_validatesSupportedRanksAndStamps() {
    assertEquals(0, com.example.data.model.WriteVersionGuard.parseVersionRank(null))
    assertEquals(2, com.example.data.model.WriteVersionGuard.parseVersionRank("v2_secure"))
    assertEquals(3, com.example.data.model.WriteVersionGuard.parseVersionRank("v3_required"))

    val supportedWs = com.example.data.model.SchoolWorkspace(
      schoolId = "139783",
      appVersion = "v2_secure",
      minRequiredAppVersion = "v2"
    )
    assertFalse(com.example.data.model.WriteVersionGuard.isClientOutdated(supportedWs))
    assertFalse(com.example.data.model.WriteVersionGuard.isClientOutdated(null))

    val outdatedMinWs = supportedWs.copy(minRequiredAppVersion = "v3_secure")
    assertTrue(com.example.data.model.WriteVersionGuard.isClientOutdated(outdatedMinWs))

    val outdatedAppWs = supportedWs.copy(appVersion = "v4")
    assertTrue(com.example.data.model.WriteVersionGuard.isClientOutdated(outdatedAppWs))

    val stamp = com.example.data.model.WriteVersionGuard.adminWriteStamp()
    assertEquals("v2_secure", stamp["appVersion"])
    assertEquals("admin", stamp["updatedByRole"])
  }

  @Test
  fun holidayCalendarEvaluator_evaluatesDhakaWeekendsDpeRangesAndCsvParsing() {
    // 2026-03-20 is Friday, 2026-03-21 is Saturday, 2026-03-22 is Sunday
    val friStatus = com.example.data.model.HolidayCalendarEvaluator.evaluateDate("2026-03-20", emptyList())
    assertFalse(friStatus.isOpen)
    assertTrue(friStatus.isWeeklyHoliday)
    assertTrue(friStatus.badgeText(true).startsWith("🔴 আজ বিদ্যালয় বন্ধ"))

    val satStatus = com.example.data.model.HolidayCalendarEvaluator.evaluateDate("2026-03-21", emptyList())
    assertFalse(satStatus.isOpen)
    assertTrue(satStatus.isWeeklyHoliday)

    val sunOpen = com.example.data.model.HolidayCalendarEvaluator.evaluateDate("2026-03-22", emptyList())
    assertTrue(sunOpen.isOpen)
    assertEquals("🟢 আজ বিদ্যালয় খোলা", sunOpen.badgeText(true))

    val eidRange = com.example.data.model.DpeHolidayEntry(
      id = "hol_eid",
      schoolId = "139783",
      titleBn = "ঈদুল ফিতর",
      titleEn = "Eid-ul-Fitr",
      startDate = "2026-03-22",
      endDate = "2026-03-25"
    )
    val sunHoliday = com.example.data.model.HolidayCalendarEvaluator.evaluateDate("2026-03-24", listOf(eidRange))
    assertFalse(sunHoliday.isOpen)
    assertFalse(sunHoliday.isWeeklyHoliday)
    assertEquals("🔴 আজ বিদ্যালয় বন্ধ — ঈদুল ফিতর", sunHoliday.badgeText(true))

    val parsed = com.example.data.model.HolidayCalendarEvaluator.parseHolidaysFromCsvOrText(
      rawInput = """
        date,title
        2026-02-21,আন্তর্জাতিক মাতৃভাষা দিবস
        2026-03-17,2026-03-26,ঈদ ছুটি
      """.trimIndent(),
      schoolId = "139783",
      actorName = "Head Teacher"
    )
    assertEquals(2, parsed.size)
    assertEquals("2026-02-21", parsed[0].startDate)
    assertEquals("2026-02-21", parsed[0].endDate)
    assertEquals("2026-03-17", parsed[1].startDate)
    assertEquals("2026-03-26", parsed[1].endDate)
  }

  @Test
  fun proxyAllocationHelper_findsAffectedPeriodsAndFiltersAbsentTeachers() {
    val slot1 = com.example.data.model.RoutinePeriodSlot(
      periodNumber = 1,
      startTime = "9:15 AM",
      endTime = "9:55 AM",
      subjectName = "বাংলা",
      teacherName = "Kamal Hossain"
    )
    val routine = com.example.data.model.SchoolRoutineDoc(
      id = "Class 4",
      classLevel = "Class 4",
      shiftLabel = "2nd Shift"
    ).withDayPeriods("SUN", listOf(slot1))

    val leave = com.example.data.model.TeacherLeaveProxyRecord(
      id = "lv_20260322_01711000001",
      schoolId = "139783",
      dateIso = "2026-03-22", // Sunday
      absentTeacherName = "Kamal Hossain",
      absentTeacherPhone = "01711000001",
      leaveType = com.example.data.model.LeaveTypes.CASUAL,
      proxyAssignments = mapOf("Class 4|1" to "Salma Begum")
    )
    val affected = com.example.data.model.ProxyAllocationHelper.findAffectedPeriodsForLeaves(
      routines = listOf(routine),
      leaves = listOf(leave),
      dateIso = "2026-03-22"
    )
    assertEquals(1, affected.size)
    assertEquals("Class 4|1", affected.first().slotKey)
    assertEquals("Salma Begum", affected.first().assignedProxyTeacher)

    // Friday returns empty
    assertTrue(
      com.example.data.model.ProxyAllocationHelper.findAffectedPeriodsForLeaves(
        routines = listOf(routine),
        leaves = listOf(leave.copy(dateIso = "2026-03-20")),
        dateIso = "2026-03-20"
      ).isEmpty()
    )

    val teachers = listOf(
      com.example.data.model.SchoolTeacherMember(
        deviceId = "t1",
        name = "Kamal Hossain",
        phoneNumber = "01711000001",
        approvalStatus = "APPROVED"
      ),
      com.example.data.model.SchoolTeacherMember(
        deviceId = "t2",
        name = "Salma Begum",
        phoneNumber = "01811000002",
        approvalStatus = "APPROVED"
      )
    )
    val present = com.example.data.model.ProxyAllocationHelper.presentTeachersForDate(
      allTeachers = teachers,
      leaves = listOf(leave),
      dateIso = "2026-03-22"
    )
    assertEquals(listOf("Salma Begum"), present.map { it.name })
  }

  @Test
  fun persistentUndoCodec_andBatchDraftCodec_roundTripWithoutOrgJson() {
    val payload = com.example.data.model.PersistentUndoPayload(
      snapshotId = "snap_1",
      title = "Class 4 -> 5 Promotion",
      actionType = "CLASS_PROMOTION",
      schoolId = "139783",
      sourceYear = 2025,
      targetYear = 2026,
      createdStudentIds = listOf("stu_new_1"),
      students = listOf(
        com.example.data.model.PersistentUndoStudentState(
          id = "stu_old_1",
          uniqueStudentId = "STU_2025_01",
          academicYear = 2025L,
          classLevel = "Class 4",
          rollNumber = "7",
          nextYearRollNumber = "5",
          promotionStatus = "Studying",
          isDeleted = false,
          examResults = mapOf("exam_3__sub_ban" to "84")
        )
      ),
      createdAtMs = 1770000000000L
    )
    val encodedUndo = com.example.data.model.PersistentUndoCodec.encode(payload)
    val decodedUndo = com.example.data.model.PersistentUndoCodec.decode(encodedUndo)
    assertNotNull(decodedUndo)
    assertEquals("snap_1", decodedUndo?.snapshotId)
    assertEquals(listOf("stu_new_1"), decodedUndo?.createdStudentIds)
    assertEquals("84", decodedUndo?.students?.first()?.examResults?.get("exam_3__sub_ban"))

    val draftJson = com.example.data.model.BatchDraftCodec.encodeDraftMap(
      scopeKey = "batch_2026_Class 5_exam_1",
      entries = mapOf("stu_1" to "88", "stu_2" to "ABS")
    )
    val decodedDraft = com.example.data.model.BatchDraftCodec.decodeDraftMap(draftJson)
    assertNotNull(decodedDraft)
    assertEquals("batch_2026_Class 5_exam_1", decodedDraft?.first)
    assertEquals("88", decodedDraft?.second?.get("stu_1"))
    assertEquals("ABS", decodedDraft?.second?.get("stu_2"))
  }
}
