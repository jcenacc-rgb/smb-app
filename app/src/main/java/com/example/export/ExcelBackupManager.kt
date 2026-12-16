package com.example.export

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.example.data.model.AttendanceLog
import com.example.data.model.ClassLevels
import com.example.data.model.CoCurricularCatalog
import com.example.data.model.CustomFieldDef
import com.example.data.model.CustomFieldTypes
import com.example.data.model.DpeHolidayEntry
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamTermConfig
import com.example.data.model.GradeScopes
import com.example.data.model.LessonPlanRecord
import com.example.data.model.ParentNotice
import com.example.data.model.PinAccountRecord
import com.example.data.model.SchoolLifePhotoRecord
import com.example.data.model.SchoolRoutineDoc
import com.example.data.model.SmartRoutineDefaults
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.data.model.SubjectFieldDef
import com.example.data.model.TeacherLeaveProxyRecord
import com.example.data.model.generateShortId
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupParseResult(
    val students: List<StudentRecord>,
    val subjectsToUpsert: List<SubjectDefinition>,
    val customFieldsToUpsert: List<CustomFieldDef>,
    val formatLabel: String,
    val replaceMatchedExisting: Boolean = true,
    val attendanceLogsToUpsert: List<AttendanceLog> = emptyList(),
    val routinesToUpsert: List<SchoolRoutineDoc> = emptyList(),
    val lessonPlansToUpsert: List<LessonPlanRecord> = emptyList(),
    val holidaysToUpsert: List<DpeHolidayEntry> = emptyList(),
    val teacherLeavesToUpsert: List<TeacherLeaveProxyRecord> = emptyList(),
    val parentNoticesToUpsert: List<ParentNotice> = emptyList(),
    val schoolLifePhotosToUpsert: List<SchoolLifePhotoRecord> = emptyList(),
    val pinAccountsPreviewCount: Int = 0
)

enum class ExcelColumnRole(val label: String) {
    IGNORE("Skip / Ignore"),
    STUDENT_NAME_EN("Student Name (English)"),
    STUDENT_NAME_BN("Student Name (Bangla)"),
    ROLL_NUMBER("Roll Number"),
    CLASS_LEVEL("Class Name"),
    SECTION("Section"),
    ACADEMIC_YEAR("Academic Year"),
    FATHER_NAME("Father's Name"),
    MOTHER_NAME("Mother's Name"),
    DATE_OF_BIRTH("Date of Birth"),
    GUARDIAN_PHONE("Phone Number"),
    ADDRESS("Address"),
    WORKING_DAYS("Working Days"),
    DAYS_PRESENT("Days Present"),
    PROMOTION_STATUS("Promotion Status"),
    EXAM_SUBJECT_MARK("Exam Mark (Subject)"),
    CUSTOM_TEXT_FIELD("Flexible Field")
}

data class RawWorksheetData(
    val sheetName: String,
    val rows: List<List<String>>,
    val suggestedHeaderRowIndex: Int
)

data class RawWorkbookPreview(
    val formatLabel: String,
    val sheets: List<RawWorksheetData>,
    val isNativeMySchoolBackup: Boolean,
    val nativeBackupResult: BackupParseResult? = null
)

object ExcelBackupManager {

    const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    const val MIME_CSV = "text/csv"
    const val MIME_JSON = "application/json"

    const val SHEET_PROFILES = "1_Complete_Profiles"
    const val SHEET_TERM_1 = "2_1st_Term_Marks"
    const val SHEET_TERM_2 = "3_2nd_Term_Marks"
    const val SHEET_TERM_3 = "4_3rd_Term_Annual"
    const val SHEET_CONFIG = "5_Attendance_Config"

    val FIVE_SHEET_NAMES: List<String> = listOf(
        SHEET_PROFILES,
        SHEET_TERM_1,
        SHEET_TERM_2,
        SHEET_TERM_3,
        SHEET_CONFIG
    )

    private sealed interface ExtraColumnMapping {
        data class SubjectCol(val subjectIdOrKey: String, val fieldId: String) : ExtraColumnMapping
        data class CustomCol(val fieldIdOrKey: String) : ExtraColumnMapping
    }

    // ─────────────────────────── EXPORT TO EXCEL (.XLSX) & JSON ───────────────────────────

    fun buildFullJsonBackupBytes(
        schoolId: String,
        students: List<StudentRecord>,
        subjects: List<SubjectDefinition>,
        customFields: List<CustomFieldDef>,
        attendanceLogs: List<AttendanceLog> = emptyList(),
        pinAccounts: List<PinAccountRecord> = emptyList(),
        routines: List<SchoolRoutineDoc> = emptyList(),
        lessonPlans: List<LessonPlanRecord> = emptyList(),
        holidays: List<DpeHolidayEntry> = emptyList(),
        teacherLeaves: List<TeacherLeaveProxyRecord> = emptyList(),
        parentNotices: List<ParentNotice> = emptyList(),
        schoolLifePhotos: List<SchoolLifePhotoRecord> = emptyList()
    ): ByteArray = FullJsonBackupCodec.encodeFullBackup(
        schoolId = schoolId,
        students = students,
        subjects = subjects,
        customFields = customFields,
        attendanceLogs = attendanceLogs,
        pinAccounts = pinAccounts,
        routines = routines,
        lessonPlans = lessonPlans,
        holidays = holidays,
        teacherLeaves = teacherLeaves,
        parentNotices = parentNotices,
        schoolLifePhotos = schoolLifePhotos
    )

    fun buildWorkbookXlsxBytes(
        students: List<StudentRecord>,
        subjects: List<SubjectDefinition>,
        customFields: List<CustomFieldDef>,
        attendanceLogs: List<AttendanceLog> = emptyList(),
        pinAccounts: List<PinAccountRecord> = emptyList(),
        routines: List<SchoolRoutineDoc> = emptyList(),
        lessonPlans: List<LessonPlanRecord> = emptyList(),
        examConfigs: List<ExamTermConfig> = emptyList(),
        holidays: List<DpeHolidayEntry> = emptyList(),
        teacherLeaves: List<TeacherLeaveProxyRecord> = emptyList(),
        parentNotices: List<ParentNotice> = emptyList(),
        schoolLifePhotos: List<SchoolLifePhotoRecord> = emptyList()
    ): ByteArray {
        val subjectCols = subjects.flatMap { sub ->
            sub.fields.map { f -> Triple(sub.id, f.fieldId, "[Sub: ${sub.name} | ${f.label}]") }
        }
        val customCols = customFields.map { cf ->
            cf.id to "[Cat: ${cf.category} | ${cf.label}]"
        }
        val normalizedExams = if (examConfigs.isNotEmpty()) ExamDefaults.ensureThreeExams(examConfigs) else ExamDefaults.defaultThreeExams()

        val studentHeaders = buildList {
            add("Unique Student ID")
            add("Academic Year")
            add("Class Name")
            add("Roll No")
            add("Next Year Roll")
            add("Student Name (EN)")
            add("Student Name (BN)")
            add("Gender")
            add("Birth Reg (BRN)")
            add("Father's Name")
            add("Father's NID")
            add("Mother's Name")
            add("Mother's NID")
            add("Date of Birth")
            add("Phone Number")
            add("Messaging App")
            add("Stipend MFS Number")
            add("Stipend MFS Provider")
            add("Religion")
            add("Blood Group")
            add("Cub Pack")
            add("Address")
            add("Working Days")
            add("Days Present")
            add("Attendance %")
            add("Promotion Status")
            add("Overview Comment")
            add("Interested Talents")
            add("Skilled ★ Talents")
            add("Custom Talents")
            subjectCols.forEach { add(it.third) }
            customCols.forEach { add(it.second) }
            add("Overall Performance %")
            add("Term Exam Marks Summary")
            add("Exam Marks JSON")
            add("Subject Values JSON")
            add("Custom Values JSON")
            add("Notes JSON")
            add("Drive Photo File ID")
            add("Drive Photo Folder ID")
            add("Drive Photo Email")
            add("Photo Base64")
        }

        val orderedStudents = students.sortedWith(
            compareBy<StudentRecord> { it.academicYear }
                .thenBy { ClassLevels.ALL.indexOf(it.classLevel).let { i -> if (i >= 0) i else 99 } }
                .thenBy { it.rollSortKey() }
                .thenBy { it.primaryName().lowercase() }
        )

        val studentRows = buildList<List<String>> {
            add(studentHeaders)
            orderedStudents.forEach { s ->
                val notesJson = JSONObject().apply {
                    s.sectorNotes.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
                }.toString()
                val examsJson = JSONObject().apply {
                    s.examResults.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
                }.toString()
                val subjectValsJson = JSONObject().apply {
                    s.subjectValues.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
                }.toString()
                val customValsJson = JSONObject().apply {
                    s.customValues.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
                }.toString()
                val termSummary = normalizedExams.joinToString(" | ") { exam ->
                    val scores = exam.subjects.filter { it.appliesToClass(s.classLevel) }.mapNotNull { spec ->
                        val str = s.examMarkRaw(exam.examId, spec)
                        if (str.isBlank()) null else "${spec.subjectName}=$str"
                    }
                    if (scores.isEmpty()) "" else "${exam.title}: ${scores.joinToString(", ")}"
                }.trim(' ', '|')
                val interestedStr = s.interestedTalents().joinToString(", ") { CoCurricularCatalog.displayLabel(it, false) }
                val skilledStr = s.skilledTalents().joinToString(", ") { "★ ${CoCurricularCatalog.displayLabel(it, false)}" }
                val customTalentStr = s.customTalents().joinToString(", ")

                add(
                    buildList {
                        add(s.uniqueStudentId)
                        add(s.academicYear.toString())
                        add(s.classLevel)
                        add(s.rollNumber)
                        add(s.nextYearRollNumber)
                        add(s.studentNameEn)
                        add(s.studentNameBn)
                        add(s.customValues["cf_govt_gender"].orEmpty())
                        add(s.customValues["cf_govt_brn"].orEmpty())
                        add(s.fatherNameEn)
                        add(s.customValues["cf_govt_father_nid"].orEmpty())
                        add(s.motherNameEn)
                        add(s.customValues["cf_govt_mother_nid"].orEmpty())
                        add(s.dateOfBirth)
                        add(s.guardianPhone)
                        add(s.resolvedMessagingPlatform())
                        add(s.customValues["cf_govt_mfs_number"].orEmpty())
                        add(s.customValues["cf_govt_mfs_provider"].orEmpty())
                        add(s.customValues["cf_govt_religion"].orEmpty())
                        add(s.customValues["cf_govt_blood_group"].orEmpty())
                        add(s.customValues["cf_govt_cub_pack"].orEmpty())
                        add(s.effectiveAddress())
                        add(s.totalSchoolDays.toString())
                        add(s.daysPresent.toString())
                        add("${s.attendancePercentage()}%")
                        add(s.promotionStatus)
                        add(s.overviewComment())
                        add(interestedStr)
                        add(skilledStr)
                        add(customTalentStr)
                        subjectCols.forEach { (subId, fId, _) -> add(s.subjectValue(subId, fId)) }
                        customCols.forEach { (cfId, _) -> add(s.customValue(cfId)) }
                        add("${s.overallPerformanceScore(subjects, normalizedExams)}%")
                        add(termSummary)
                        add(if (s.examResults.isEmpty()) "" else examsJson)
                        add(if (s.subjectValues.isEmpty()) "" else subjectValsJson)
                        add(if (s.customValues.isEmpty()) "" else customValsJson)
                        add(if (s.sectorNotes.isEmpty()) "" else notesJson)
                        add(s.drivePhotoFileId)
                        add(s.drivePhotoFolderId)
                        add(s.drivePhotoAccountEmail)
                        add(s.photoBase64)
                    }
                )
            }
        }

        // Precompute class-level summaries per (academicYear, classLevel) for Terms 1, 2, 3
        val yearClassGroups = orderedStudents.groupBy { it.academicYear to it.classLevel }
        val term1Rows = buildTermMarksSheetRows(
            termIndex = 0,
            orderedStudents = orderedStudents,
            yearClassGroups = yearClassGroups,
            normalizedExams = normalizedExams
        )
        val term2Rows = buildTermMarksSheetRows(
            termIndex = 1,
            orderedStudents = orderedStudents,
            yearClassGroups = yearClassGroups,
            normalizedExams = normalizedExams
        )
        val term3Rows = buildTermMarksSheetRows(
            termIndex = 2,
            orderedStudents = orderedStudents,
            yearClassGroups = yearClassGroups,
            normalizedExams = normalizedExams
        )

        // Sheet 5: Attendance Logs + Subjects + Custom Fields + Routines + Lesson Plans + Safe PIN Accounts Metadata
        val configRows = buildList<List<String>> {
            add(
                listOf(
                    "Record Type",
                    "ID",
                    "Scope / Year / Class",
                    "Key / Date / Name / Role",
                    "SubKey / Shift / Status",
                    "Label / Title / Phone",
                    "Value / Type / Teacher",
                    "Max / Resets / Child Info",
                    "Extra Metadata",
                    "Payload JSON"
                )
            )
            attendanceLogs.forEach { log ->
                val statusesJson = JSONObject().apply {
                    log.statuses.forEach { (k, v) -> put(k, v) }
                }.toString()
                add(
                    listOf(
                        "ATTENDANCE_LOG",
                        log.id,
                        "${log.academicYear}|${log.classLevel}",
                        log.dateKey,
                        log.monthKey,
                        log.markedByName,
                        "",
                        "",
                        "",
                        statusesJson
                    )
                )
            }
            subjects.forEach { sub ->
                if (sub.fields.isEmpty()) {
                    add(listOf("SUBJECT_FIELD", sub.id, sub.gradeScope, sub.name, "", "", "", "0", "", ""))
                } else {
                    sub.fields.forEach { f ->
                        add(listOf("SUBJECT_FIELD", sub.id, sub.gradeScope, sub.name, f.fieldId, f.label, f.fieldType, f.maxMarks.toString(), "", ""))
                    }
                }
            }
            customFields.forEach { cf ->
                add(listOf("CUSTOM_FIELD", cf.id, cf.category, cf.label, cf.fieldType, cf.resetsYearly.toString(), "", "", "", ""))
            }
            routines.forEach { r ->
                add(
                    listOf(
                        "ROUTINE",
                        r.id.ifBlank { SmartRoutineDefaults.docIdForClass(r.classLevel) },
                        r.classLevel,
                        r.shiftLabel,
                        "",
                        "",
                        "",
                        "",
                        "",
                        FullJsonBackupCodec.encodeDaysArray(r.days).toString()
                    )
                )
            }
            lessonPlans.forEach { p ->
                add(
                    listOf(
                        "LESSON_PLAN",
                        p.id,
                        p.classLevel,
                        p.subjectName,
                        p.dateText,
                        p.lessonTitle,
                        p.teacherName,
                        p.durationText,
                        "",
                        FullJsonBackupCodec.encodeLessonPlanJson(p).toString()
                    )
                )
            }
            // Safe metadata only — pinHash & vaultPinProtected are intentionally omitted for security
            pinAccounts.forEach { acc ->
                add(
                    listOf(
                        "PIN_ACCOUNT",
                        acc.id,
                        acc.normalizedRole(),
                        acc.fullName,
                        acc.normalizedStatus(),
                        acc.phoneNumber,
                        acc.normalizedRequestType(),
                        acc.childClass,
                        "${acc.childRoll}|${acc.childPreview}",
                        ""
                    )
                )
            }
            holidays.forEach { h ->
                add(
                    listOf(
                        "HOLIDAY",
                        h.id,
                        h.startDate,
                        h.effectiveEndDate(),
                        h.category,
                        h.titleBn,
                        h.titleEn,
                        h.createdByName,
                        "",
                        FullJsonBackupCodec.encodeHolidayJson(h).toString()
                    )
                )
            }
            teacherLeaves.forEach { lv ->
                add(
                    listOf(
                        "TEACHER_LEAVE",
                        lv.id,
                        lv.dateIso,
                        lv.absentTeacherName,
                        lv.leaveType,
                        lv.absentTeacherPhone,
                        lv.updatedByName,
                        lv.reason,
                        "",
                        FullJsonBackupCodec.encodeTeacherLeaveJson(lv).toString()
                    )
                )
            }
            parentNotices.forEach { n ->
                add(
                    listOf(
                        "PARENT_NOTICE",
                        n.id,
                        n.audienceType,
                        n.targetLabel,
                        n.channel,
                        n.title,
                        n.sentByName,
                        n.recipientCount.toString(),
                        "",
                        FullJsonBackupCodec.encodeParentNoticeJson(n).toString()
                    )
                )
            }
            schoolLifePhotos.forEach { p ->
                add(
                    listOf(
                        "SCHOOL_LIFE_PHOTO",
                        p.id,
                        p.eventDate,
                        p.title,
                        p.driveFileId,
                        p.uploadedByName,
                        p.imageUrl,
                        p.caption,
                        "",
                        FullJsonBackupCodec.encodeSchoolLifePhotoJson(p).toString()
                    )
                )
            }
        }

        return packageXlsx(
            sheets = listOf(
                SHEET_PROFILES to studentRows,
                SHEET_TERM_1 to term1Rows,
                SHEET_TERM_2 to term2Rows,
                SHEET_TERM_3 to term3Rows,
                SHEET_CONFIG to configRows
            )
        )
    }

    private fun buildTermMarksSheetRows(
        termIndex: Int,
        orderedStudents: List<StudentRecord>,
        yearClassGroups: Map<Pair<Long, String>, List<StudentRecord>>,
        normalizedExams: List<ExamTermConfig>
    ): List<List<String>> {
        val exam = normalizedExams.getOrElse(termIndex) { normalizedExams.last() }
        val isFinalTerm = termIndex == 2 || com.example.data.model.ExamResultCalculator.isFinalExam(exam)
        val distinctSpecs = exam.subjects
            .distinctBy { it.subjectId.ifBlank { it.subjectName.lowercase() } }

        val sheetsByGroup = yearClassGroups.mapValues { (_, grpStudents) ->
            com.example.data.model.ExamResultCalculator.computeClassResultSheet(
                exam = exam,
                classLevel = grpStudents.firstOrNull()?.classLevel.orEmpty(),
                allStudentsInYear = grpStudents,
                allExamConfigs = normalizedExams
            )
        }
        val summaryByStudentKey = mutableMapOf<String, com.example.data.model.StudentExamResultSummary>()
        sheetsByGroup.values.forEach { clsSheet ->
            clsSheet.studentSummaries.forEach { sum ->
                summaryByStudentKey[studentIdentityKey(sum.student)] = sum
            }
        }

        val headers = buildList {
            add("Unique Student ID")
            add("Academic Year")
            add("Class Name")
            add("Roll No")
            add("Student Name (EN)")
            add("Student Name (BN)")
            distinctSpecs.forEach { spec ->
                val subKey = spec.subjectId.ifBlank { spec.subjectName }
                if (isFinalTerm) {
                    add("${spec.subjectName} ($subKey) [T3 CA]")
                    add("${spec.subjectName} ($subKey) [T3 SA]")
                    add("${spec.subjectName} ($subKey) [T3 Total]")
                    add("${spec.subjectName} ($subKey) [3-Term Avg]")
                } else {
                    add("${spec.subjectName} ($subKey) [CA]")
                    add("${spec.subjectName} ($subKey) [SA]")
                    add("${spec.subjectName} ($subKey) [Total]")
                    add("${spec.subjectName} ($subKey) [Grade]")
                }
            }
            if (isFinalTerm) {
                add("Term 3 Total")
                add("3-Term Annual Avg")
                add("Full Marks")
                add("Annual %")
                add("Final GPA")
                add("Final Result")
                add("Merit Position")
            } else {
                add("Term Obtained")
                add("Term Full Marks")
                add("Term %")
                add("Term GPA")
                add("Term Result")
            }
        }

        val rows = mutableListOf(headers)
        orderedStudents.forEach { s ->
            val sum = summaryByStudentKey[studentIdentityKey(s)]
            val combinedTotals = if (isFinalTerm) {
                com.example.data.model.ExamResultCalculator.computeCombinedThreeTermTotals(
                    student = s,
                    examConfigs = normalizedExams
                )
            } else null

            rows.add(buildList {
                add(s.uniqueStudentId)
                add(s.academicYear.toString())
                add(s.classLevel)
                add(s.rollNumber)
                add(s.studentNameEn)
                add(s.studentNameBn)

                distinctSpecs.forEach { spec ->
                    val ev = sum?.subjectEvaluations?.firstOrNull {
                        it.spec.subjectId == spec.subjectId ||
                            it.spec.subjectName.equals(spec.subjectName, ignoreCase = true)
                    }
                    val contRaw = when {
                        ev?.continuousAbsent == true -> "ABS"
                        ev?.continuous != null -> ExamResultCalculatorCompat.cleanMarkString(ev.continuous)
                        else -> s.examContinuousRaw(exam.examId, spec)
                    }
                    val sumRaw = when {
                        ev?.summativeAbsent == true -> "ABS"
                        ev?.summative != null -> ExamResultCalculatorCompat.cleanMarkString(ev.summative)
                        else -> s.examSummativeRaw(exam.examId, spec)
                    }
                    val totRaw = when {
                        ev?.isAbsent == true -> "ABS"
                        ev?.obtained != null -> ExamResultCalculatorCompat.cleanMarkString(ev.obtained)
                        else -> s.examMarkRaw(exam.examId, spec)
                    }

                    add(contRaw)
                    add(sumRaw)
                    add(totRaw)
                    if (isFinalTerm) {
                        val rowAvg = combinedTotals?.subjectRows?.firstOrNull {
                            it.subjectName.equals(spec.subjectName, ignoreCase = true)
                        }?.threeTermAverage
                        add(rowAvg?.let { ExamResultCalculatorCompat.cleanMarkString(it) } ?: "")
                    } else {
                        add(ev?.letterGrade?.takeIf { ev.hasScore || ev.isAbsent }.orEmpty())
                    }
                }

                if (isFinalTerm) {
                    val outcomeStr = when (sum?.outcome) {
                        com.example.data.model.ExamPassOutcome.PASS -> "PASS"
                        com.example.data.model.ExamPassOutcome.FAIL -> "FAIL"
                        else -> "PENDING"
                    }
                    add(sum?.let { ExamResultCalculatorCompat.cleanMarkString(it.totalObtained) } ?: "")
                    add(combinedTotals?.threeTermAvgTotal?.let { ExamResultCalculatorCompat.cleanMarkString(it) } ?: "")
                    add(sum?.configuredFullMarks?.toString() ?: "")
                    add(sum?.percentage?.let { "$it%" } ?: "")
                    add(sum?.gpa?.let { com.example.data.model.ExamResultCalculator.formatGpa(it) } ?: "")
                    add(outcomeStr)
                    add(sum?.meritPosition?.toString() ?: "")
                } else {
                    val outcomeStr = when (sum?.outcome) {
                        com.example.data.model.ExamPassOutcome.PASS -> "PASS"
                        com.example.data.model.ExamPassOutcome.FAIL -> "FAIL"
                        else -> "PENDING"
                    }
                    add(sum?.let { ExamResultCalculatorCompat.cleanMarkString(it.totalObtained) } ?: "")
                    add(sum?.configuredFullMarks?.toString() ?: "")
                    add(sum?.percentage?.let { "$it%" } ?: "")
                    add(sum?.gpa?.let { com.example.data.model.ExamResultCalculator.formatGpa(it) } ?: "")
                    add(outcomeStr)
                }
            })
        }
        return rows
    }

    private fun studentIdentityKey(s: StudentRecord): String =
        if (s.id.isNotBlank()) "id:${s.id}"
        else "meta:${s.academicYear}|${s.classLevel.lowercase()}|${s.rollNumber.trim().lowercase()}|${s.primaryName().trim().lowercase()}"

    fun buildSingleSheetXlsxBytes(
        sheetName: String,
        rows: List<List<String>>
    ): ByteArray = packageXlsx(listOf(sheetName to rows))

    private fun packageXlsx(sheets: List<Pair<String, List<List<String>>>>): ByteArray {
        val contentTypes = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
            append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
            append("""<Default Extension="xml" ContentType="application/xml"/>""")
            append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
            sheets.indices.forEach { idx ->
                append("""<Override PartName="/xl/worksheets/sheet${idx + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
            }
            append("""</Types>""")
        }

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbookXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
            append("""<sheets>""")
            sheets.forEachIndexed { idx, (name, _) ->
                val safeName = xmlEscape(name.take(31))
                append("""<sheet name="$safeName" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
            }
            append("""</sheets></workbook>""")
        }

        val workbookRels = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            sheets.indices.forEach { idx ->
                append("""<Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${idx + 1}.xml"/>""")
            }
            append("""</Relationships>""")
        }

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(contentTypes.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(rootRels.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/workbook.xml"))
            zip.write(workbookXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
            zip.write(workbookRels.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            sheets.forEachIndexed { idx, (_, rows) ->
                zip.putNextEntry(ZipEntry("xl/worksheets/sheet${idx + 1}.xml"))
                zip.write(buildWorksheetXml(rows).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun buildWorksheetXml(rows: List<List<String>>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rIdx, row ->
            val rowNum = rIdx + 1
            append("""<row r="$rowNum">""")
            row.forEachIndexed { cIdx, cellVal ->
                if (cellVal.isNotEmpty()) {
                    val ref = "${colIndexToLetters(cIdx)}$rowNum"
                    append("""<c r="$ref" t="inlineStr"><is><t xml:space="preserve">${xmlEscape(cellVal)}</t></is></c>""")
                }
            }
            append("""</row>""")
        }
        append("""</sheetData></worksheet>""")
    }

    private fun colIndexToLetters(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun colRefToIndex(ref: String): Int {
        var idx = 0
        for (ch in ref) {
            if (ch in 'A'..'Z') {
                idx = idx * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                idx = idx * 26 + (ch - 'a' + 1)
            } else break
        }
        return (idx - 1).coerceAtLeast(0)
    }

    // ─────────────────────────── RESTORE FROM EXCEL (.XLSX) OR CSV ───────────────────────────

    fun parseRawWorkbookFromUri(
        context: Context,
        uri: Uri,
        defaultAcademicYear: Int,
        existingSubjects: List<SubjectDefinition>,
        existingCustomFields: List<CustomFieldDef>
    ): RawWorkbookPreview {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Could not open selected Excel / CSV file.")
        if (bytes.isEmpty()) throw IllegalStateException("The selected file is empty.")

        val isZipXlsx = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
        if (!isZipXlsx) {
            val rawText = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF").trimStart()
            if (rawText.startsWith("{")) {
                val jsonRes = FullJsonBackupCodec.decodeFullBackup(
                    rawJsonText = rawText,
                    defaultAcademicYear = defaultAcademicYear,
                    existingSubjects = existingSubjects,
                    existingCustomFields = existingCustomFields
                )
                val summaryRows = listOf(
                    listOf("Section", "Count"),
                    listOf("Students", jsonRes.students.size.toString()),
                    listOf("Subjects", jsonRes.subjectsToUpsert.size.toString()),
                    listOf("CategoryFields", jsonRes.customFieldsToUpsert.size.toString()),
                    listOf("AttendanceLogs", jsonRes.attendanceLogsToUpsert.size.toString()),
                    listOf("Routines", jsonRes.routinesToUpsert.size.toString()),
                    listOf("LessonPlans", jsonRes.lessonPlansToUpsert.size.toString()),
                    listOf("Holidays", jsonRes.holidaysToUpsert.size.toString()),
                    listOf("TeacherLeaves", jsonRes.teacherLeavesToUpsert.size.toString()),
                    listOf("ParentNotices", jsonRes.parentNoticesToUpsert.size.toString()),
                    listOf("GalleryPhotos", jsonRes.schoolLifePhotosToUpsert.size.toString()),
                    listOf("PinAccountsMetadata", jsonRes.pinAccountsPreviewCount.toString())
                )
                return RawWorkbookPreview(
                    formatLabel = jsonRes.formatLabel,
                    sheets = listOf(RawWorksheetData("JSON_Backup", summaryRows, 0)),
                    isNativeMySchoolBackup = true,
                    nativeBackupResult = jsonRes
                )
            }

            val rows = parseCsvRows(rawText)
            if (rows.isEmpty()) throw IllegalStateException("Selected CSV file contains no rows.")
            val headerIdx = detectHeaderRowIndex(rows)
            val nativeTry = runCatching {
                buildResultFromTables(
                    studentRows = rows.drop(headerIdx),
                    subjectRows = emptyList(),
                    categoryRows = emptyList(),
                    defaultAcademicYear = defaultAcademicYear,
                    existingSubjects = existingSubjects,
                    existingCustomFields = existingCustomFields,
                    formatLabel = "CSV / Google Sheets"
                )
            }.getOrNull()
            return RawWorkbookPreview(
                formatLabel = "CSV / Google Sheets",
                sheets = listOf(RawWorksheetData("Sheet1", rows, headerIdx)),
                isNativeMySchoolBackup = nativeTry != null && isNativeHeaderRow(rows.getOrNull(headerIdx).orEmpty()),
                nativeBackupResult = nativeTry
            )
        }

        val entries = extractXlsxXmlEntries(bytes)
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val sheetEntries = resolveOrderedSheets(entries)
        if (sheetEntries.isEmpty()) {
            throw IllegalStateException("No worksheets found inside the selected Excel (.xlsx) file.")
        }

        val rawSheets = sheetEntries.map { (name, xml) ->
            val parsedRows = parseWorksheetXml(xml, sharedStrings)
            RawWorksheetData(
                sheetName = name,
                rows = parsedRows,
                suggestedHeaderRowIndex = detectHeaderRowIndex(parsedRows)
            )
        }.filter { it.rows.isNotEmpty() }

        if (rawSheets.isEmpty()) {
            throw IllegalStateException("The selected Excel (.xlsx) workbook has no data rows.")
        }

        val studentsSheet = rawSheets.firstOrNull {
            it.sheetName.equals(SHEET_PROFILES, ignoreCase = true) ||
                it.sheetName.equals("Students", ignoreCase = true)
        }
        val unifiedConfigSheet = rawSheets.firstOrNull { it.sheetName.equals(SHEET_CONFIG, ignoreCase = true) }
        val term1Sheet = rawSheets.firstOrNull { it.sheetName.equals(SHEET_TERM_1, ignoreCase = true) }
        val term2Sheet = rawSheets.firstOrNull { it.sheetName.equals(SHEET_TERM_2, ignoreCase = true) }
        val term3Sheet = rawSheets.firstOrNull { it.sheetName.equals(SHEET_TERM_3, ignoreCase = true) }

        val subjectsSheet = rawSheets.firstOrNull { it.sheetName.equals("Subjects", ignoreCase = true) }
        val categorySheet = rawSheets.firstOrNull { it.sheetName.equals("CategoryFields", ignoreCase = true) }
        val attendanceSheet = rawSheets.firstOrNull { it.sheetName.equals("AttendanceLogs", ignoreCase = true) }
        val routinesSheet = rawSheets.firstOrNull { it.sheetName.equals("Routines", ignoreCase = true) }
        val lessonPlansSheet = rawSheets.firstOrNull { it.sheetName.equals("LessonPlans", ignoreCase = true) }

        val isNative = studentsSheet != null && (
            unifiedConfigSheet != null ||
                subjectsSheet != null ||
                isNativeHeaderRow(studentsSheet.rows.firstOrNull().orEmpty())
            )
        val nativeTry = runCatching {
            val targetStu = studentsSheet ?: rawSheets.first()
            buildResultFromTables(
                studentRows = targetStu.rows.drop(targetStu.suggestedHeaderRowIndex),
                subjectRows = subjectsSheet?.rows.orEmpty(),
                categoryRows = categorySheet?.rows.orEmpty(),
                defaultAcademicYear = defaultAcademicYear,
                existingSubjects = existingSubjects,
                existingCustomFields = existingCustomFields,
                formatLabel = "Excel Workbook (.xlsx)",
                attendanceRows = attendanceSheet?.rows.orEmpty(),
                routineRows = routinesSheet?.rows.orEmpty(),
                lessonPlanRows = lessonPlansSheet?.rows.orEmpty(),
                unifiedConfigRows = unifiedConfigSheet?.rows.orEmpty(),
                termMarkSheets = listOfNotNull(
                    term1Sheet?.let { "exam_1" to it.rows },
                    term2Sheet?.let { "exam_2" to it.rows },
                    term3Sheet?.let { com.example.data.model.ExamResultCalculator.FINAL_EXAM_ID to it.rows }
                )
            )
        }.getOrNull()

        return RawWorkbookPreview(
            formatLabel = "Excel Workbook (.xlsx)",
            sheets = rawSheets,
            isNativeMySchoolBackup = isNative && nativeTry != null,
            nativeBackupResult = if (isNative) nativeTry else null
        )
    }

    private fun extractXlsxXmlEntries(bytes: ByteArray): Map<String, String> {
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory &&
                    (entry.name.endsWith(".xml", ignoreCase = true) || entry.name.endsWith(".rels", ignoreCase = true))
                ) {
                    val normalizedKey = entry.name.trimStart('/')
                    entries[normalizedKey] = zip.readBytes().toString(Charsets.UTF_8)
                }
                entry = zip.nextEntry
            }
        }
        return entries
    }

    private fun resolveOrderedSheets(entries: Map<String, String>): List<Pair<String, String>> {
        val relTargets = parseWorkbookRels(entries["xl/_rels/workbook.xml.rels"])
        val sheetMeta = parseWorkbookSheetRefs(entries["xl/workbook.xml"])
        val resolved = mutableListOf<Pair<String, String>>()

        if (sheetMeta.isNotEmpty()) {
            sheetMeta.forEachIndexed { idx, (name, rId, sheetId) ->
                val targetFromRel = relTargets[rId]
                val candidates = listOfNotNull(
                    targetFromRel,
                    targetFromRel?.let { if (it.startsWith("xl/")) it else "xl/$it" },
                    "xl/worksheets/sheet${idx + 1}.xml",
                    "xl/worksheets/sheet$sheetId.xml"
                )
                val xml = candidates.firstNotNullOfOrNull { entries[it] }
                if (xml != null) {
                    resolved += (name.ifBlank { "Sheet${idx + 1}" } to xml)
                }
            }
        }

        if (resolved.isEmpty()) {
            entries.keys
                .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
                .sortedBy { name ->
                    name.removePrefix("xl/worksheets/sheet").removeSuffix(".xml").toIntOrNull() ?: 99
                }
                .forEachIndexed { idx, key ->
                    val xml = entries[key]
                    if (xml != null) {
                        resolved += ("Sheet${idx + 1}" to xml)
                    }
                }
        }
        return resolved
    }

    fun detectHeaderRowIndex(rows: List<List<String>>): Int {
        if (rows.isEmpty()) return 0
        val keywords = listOf("name", "roll", "class", "student", "father", "phone", "mobile", "নাম", "রোল", "শ্রেণি", "marks", "bangla", "english", "math")
        val limit = minOf(rows.size, 10)
        var bestIdx = 0
        var bestScore = -1
        for (i in 0 until limit) {
            val row = rows[i]
            val nonEmpty = row.count { it.isNotBlank() }
            if (nonEmpty < 2 && rows.size > 1) continue
            val keywordHits = row.count { cell ->
                val low = cell.trim().lowercase()
                keywords.any { kw -> low.contains(kw) }
            }
            val score = keywordHits * 10 + nonEmpty
            if (score > bestScore) {
                bestScore = score
                bestIdx = i
            }
        }
        return bestIdx
    }

    private fun isNativeHeaderRow(headers: List<String>): Boolean {
        val low = headers.map { it.trim().lowercase() }
        return low.contains("student name (en)") || low.contains("exam marks json") || low.contains("notes json")
    }

    fun guessColumnRole(header: String): ExcelColumnRole {
        val h = header.trim().lowercase()
        return when {
            h.isBlank() || h == "sl" || h == "sl." || h == "s/n" || h.startsWith("sl no") -> ExcelColumnRole.IGNORE
            h.contains("student name (bn)") || h.contains("bangla name") || h.contains("বাংলা নাম") || h.contains("শিক্ষার্থীর নাম") || h == "নাম" -> ExcelColumnRole.STUDENT_NAME_BN
            h.contains("student name") || h == "name" || h.contains("full name") -> ExcelColumnRole.STUDENT_NAME_EN
            h.contains("roll") || h.contains("রোল") -> ExcelColumnRole.ROLL_NUMBER
            h == "class" || h.contains("class name") || h.contains("class level") || h.contains("শ্রেণি") || h.contains("grade") -> ExcelColumnRole.CLASS_LEVEL
            h.contains("section") || h.contains("শাখা") -> ExcelColumnRole.SECTION
            h.contains("year") || h.contains("শিক্ষাবর্ষ") -> ExcelColumnRole.ACADEMIC_YEAR
            h.contains("father") || h.contains("পিতা") -> ExcelColumnRole.FATHER_NAME
            h.contains("mother") || h.contains("মাতা") -> ExcelColumnRole.MOTHER_NAME
            h.contains("brn") || h.contains("birth reg") || h.contains("জন্ম নিবন্ধন") ||
                h.contains("nid") || h.contains("mfs") || h.contains("bkash") || h.contains("nagad") ||
                h.contains("rocket") || h.contains("blood") || h.contains("রক্ত") ||
                h.contains("gender") || h.contains("লিঙ্গ") || h.contains("religion") || h.contains("ধর্ম") ||
                h.contains("cub") || h.contains("কাব") -> ExcelColumnRole.CUSTOM_TEXT_FIELD
            h.contains("dob") || h.contains("date of birth") || h.contains("জন্ম তারিখ") ||
                (h.contains("birth") && !h.contains("reg")) -> ExcelColumnRole.DATE_OF_BIRTH
            h.contains("phone") || h.contains("mobile") || h.contains("contact") || h.contains("মোবাইল") -> ExcelColumnRole.GUARDIAN_PHONE
            h.contains("address") || h.contains("village") || h.contains("ঠিকানা") -> ExcelColumnRole.ADDRESS
            h.contains("working") || h.contains("total days") -> ExcelColumnRole.WORKING_DAYS
            h.contains("present") -> ExcelColumnRole.DAYS_PRESENT
            h.contains("promotion") -> ExcelColumnRole.PROMOTION_STATUS
            h.contains("attendance %") || h.contains("overall") || h.contains("json") || h.contains("photo") -> ExcelColumnRole.IGNORE
            h.contains("bangla") || h.contains("english") || h.contains("math") || h.contains("science") ||
                h.contains("religion") || h.contains("bgs") || h.contains("ict") || h.contains("mark") ||
                h.contains("বাংলা") || h.contains("ইংরেজি") || h.contains("গণিত") || h.contains("বিজ্ঞান") -> ExcelColumnRole.EXAM_SUBJECT_MARK
            else -> ExcelColumnRole.CUSTOM_TEXT_FIELD
        }
    }

    fun buildBackupResultFromMapping(
        sheet: RawWorksheetData,
        headerRowIndex: Int,
        columnMappings: Map<Int, ExcelColumnRole>,
        columnHeaders: List<String>,
        defaultClassLevel: String,
        defaultAcademicYear: Int,
        targetExamId: String,
        existingCustomFields: List<CustomFieldDef>,
        updateMatchedExisting: Boolean,
        formatLabel: String
    ): BackupParseResult {
        val dataRows = sheet.rows.drop((headerRowIndex + 1).coerceAtLeast(0))
        if (dataRows.isEmpty()) {
            throw IllegalStateException("No student rows found below the header row.")
        }

        val customCols = columnMappings.entries
            .filter { it.value == ExcelColumnRole.CUSTOM_TEXT_FIELD }
            .map { (colIdx, _) ->
                val colTitle = columnHeaders.getOrNull(colIdx)?.trim().orEmpty().ifBlank { "Column ${colIdx + 1}" }
                val existing = existingCustomFields.firstOrNull { it.label.equals(colTitle, ignoreCase = true) }
                val cf = existing ?: CustomFieldDef(
                    id = generateShortId("cf"),
                    category = "Imported Excel",
                    label = colTitle,
                    fieldType = CustomFieldTypes.TEXT,
                    resetsYearly = false
                )
                Triple(colIdx, cf, existing == null)
            }

        val newCustomFields = customCols.filter { it.third }.map { it.second }

        val students = dataRows.mapIndexedNotNull { rowOffset, row ->
            fun firstForRole(role: ExcelColumnRole): String {
                val idx = columnMappings.entries.firstOrNull { it.value == role }?.key ?: return ""
                return row.getOrNull(idx)?.trim().orEmpty()
            }

            val nameBn = firstForRole(ExcelColumnRole.STUDENT_NAME_BN)
            val nameEn = firstForRole(ExcelColumnRole.STUDENT_NAME_EN)
            if (nameBn.isBlank() && nameEn.isBlank()) return@mapIndexedNotNull null

            val rawClass = firstForRole(ExcelColumnRole.CLASS_LEVEL).ifBlank { defaultClassLevel }
            val resolvedClass = normalizeClassNameFlexible(rawClass, defaultClassLevel)
            val roll = firstForRole(ExcelColumnRole.ROLL_NUMBER).ifBlank { (rowOffset + 1).toString().padStart(2, '0') }
            val year = firstForRole(ExcelColumnRole.ACADEMIC_YEAR).filter { it.isDigit() }.toLongOrNull()
                ?.coerceIn(2020L, 2050L) ?: defaultAcademicYear.toLong()

            val customVals = mutableMapOf<String, String>()
            customCols.forEach { (colIdx, cf, _) ->
                val v = row.getOrNull(colIdx)?.trim().orEmpty()
                if (v.isNotBlank()) {
                    customVals[cf.id] = v.take(300)
                }
            }

            val examVals = mutableMapOf<String, String>()
            columnMappings.entries
                .filter { it.value == ExcelColumnRole.EXAM_SUBJECT_MARK }
                .forEach { (colIdx, _) ->
                    val rawVal = row.getOrNull(colIdx)?.trim().orEmpty()
                    val numeric = rawVal.toDoubleOrNull()
                    if (numeric != null && targetExamId.isNotBlank()) {
                        val headerName = columnHeaders.getOrNull(colIdx)?.trim().orEmpty().ifBlank { "sub_$colIdx" }
                        val cleanSubId = "imp_${headerName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(24)}"
                        examVals["${targetExamId}__$cleanSubId"] = ExamResultCalculatorCompat.cleanMarkString(numeric)
                    }
                }

            StudentRecord(
                studentNameEn = nameEn.take(120),
                studentNameBn = nameBn.take(120),
                fatherNameEn = firstForRole(ExcelColumnRole.FATHER_NAME).take(120),
                motherNameEn = firstForRole(ExcelColumnRole.MOTHER_NAME).take(120),
                dateOfBirth = firstForRole(ExcelColumnRole.DATE_OF_BIRTH).take(30),
                guardianPhone = normalizePhoneOnImport(firstForRole(ExcelColumnRole.GUARDIAN_PHONE)).take(30),
                address = firstForRole(ExcelColumnRole.ADDRESS).take(250),
                rollNumber = roll.take(20),
                classLevel = resolvedClass.take(40),
                section = "",
                academicYear = year,
                totalSchoolDays = firstForRole(ExcelColumnRole.WORKING_DAYS).filter { it.isDigit() }.toLongOrNull()?.coerceIn(0L, 366L) ?: 0L,
                daysPresent = firstForRole(ExcelColumnRole.DAYS_PRESENT).filter { it.isDigit() }.toLongOrNull()?.coerceIn(0L, 366L) ?: 0L,
                promotionStatus = firstForRole(ExcelColumnRole.PROMOTION_STATUS).ifBlank { "Studying" }.take(40),
                customValues = customVals,
                examResults = examVals
            )
        }

        if (students.isEmpty()) {
            throw IllegalStateException("No valid student rows found. Make sure a column is mapped to Student Name.")
        }

        return BackupParseResult(
            students = students,
            subjectsToUpsert = emptyList(),
            customFieldsToUpsert = newCustomFields,
            formatLabel = formatLabel,
            replaceMatchedExisting = updateMatchedExisting
        )
    }

    /**
     * Quick single-subject marks importer for Class-Wise Subject Marks Sheet.
     * Matches rows in any .xlsx or .csv file against classStudents by Roll Number or Student Name.
     */
    fun parseSubjectMarksFromUri(
        context: Context,
        uri: Uri,
        classStudents: List<StudentRecord>,
        subjectName: String
    ): Map<String, String> {
        val raw = parseRawWorkbookFromUri(
            context = context,
            uri = uri,
            defaultAcademicYear = 2026,
            existingSubjects = emptyList(),
            existingCustomFields = emptyList()
        )
        val sheet = raw.sheets.firstOrNull() ?: throw IllegalStateException("No rows found.")
        val headerIdx = sheet.suggestedHeaderRowIndex
        val headers = sheet.rows.getOrNull(headerIdx).orEmpty().map { it.trim().lowercase() }
        val dataRows = sheet.rows.drop(headerIdx + 1)

        val rollCol = headers.indexOfFirst { it.contains("roll") || it.contains("রোল") }
        val nameCol = headers.indexOfFirst { it.contains("name") || it.contains("নাম") }
        val subCol = headers.indexOfFirst { it.contains(subjectName.lowercase()) }.takeIf { it >= 0 }
            ?: headers.indexOfFirst { it.contains("mark") || it.contains("obtain") || it.contains("score") || it.contains("নম্বর") }
                .takeIf { it >= 0 }
            ?: headers.indexOfLast { idxHeader ->
                idxHeader.isNotBlank() && !idxHeader.contains("roll") && !idxHeader.contains("name") && !idxHeader.contains("class")
            }.takeIf { it >= 0 }
            ?: 1

        val result = mutableMapOf<String, String>()
        val byRoll = classStudents.associateBy { it.rollNumber.trim().lowercase() }
        val byRollNum = classStudents.associateBy { it.rollSortKey() }
        val byName = buildMap<String, StudentRecord> {
            classStudents.forEach { s ->
                if (s.studentNameEn.isNotBlank()) put(s.studentNameEn.trim().lowercase(), s)
                if (s.studentNameBn.isNotBlank()) put(s.studentNameBn.trim().lowercase(), s)
            }
        }

        dataRows.forEach { row ->
            val rawRoll = if (rollCol >= 0) row.getOrNull(rollCol)?.trim().orEmpty() else ""
            val rawName = if (nameCol >= 0) row.getOrNull(nameCol)?.trim().orEmpty() else ""
            val rawMark = row.getOrNull(subCol)?.trim().orEmpty()
            val numVal = rawMark.toDoubleOrNull() ?: return@forEach

            val matched = when {
                rawRoll.isNotBlank() -> byRoll[rawRoll.lowercase()]
                    ?: rawRoll.filter { it.isDigit() }.toIntOrNull()?.let { byRollNum[it] }
                rawName.isNotBlank() -> byName[rawName.lowercase()]
                else -> null
            } ?: if (rawName.isNotBlank()) byName[rawName.lowercase()] else null

            if (matched != null && matched.id.isNotBlank()) {
                result[matched.id] = ExamResultCalculatorCompat.cleanMarkString(numVal)
            }
        }
        return result
    }

    data class SubjectTermImportRow(
        val continuous: String? = null,
        val summative: String? = null,
        val totalOnly: String? = null
    )

    fun parseSubjectTermPartsFromUri(
        context: Context,
        uri: Uri,
        classStudents: List<StudentRecord>,
        subjectName: String
    ): Map<String, SubjectTermImportRow> {
        val raw = parseRawWorkbookFromUri(
            context = context,
            uri = uri,
            defaultAcademicYear = 2026,
            existingSubjects = emptyList(),
            existingCustomFields = emptyList()
        )
        val sheet = raw.sheets.firstOrNull() ?: throw IllegalStateException("No rows found.")
        val headerIdx = sheet.suggestedHeaderRowIndex
        val headers = sheet.rows.getOrNull(headerIdx).orEmpty().map { it.trim().lowercase() }
        val dataRows = sheet.rows.drop(headerIdx + 1)

        val rollCol = headers.indexOfFirst { it.contains("roll") || it.contains("রোল") }
        val nameCol = headers.indexOfFirst { it.contains("name") || it.contains("নাম") }
        val contCol = headers.indexOfFirst {
            it.contains("cont") || it.contains("ধারাবাহিক") || it == "ca" || it.contains("ca ")
        }
        val sumCol = headers.indexOfFirst {
            it.contains("sum") || it.contains("সামষ্টিক") || it == "sa" || it.contains("sa ")
        }
        val subCol = headers.indexOfFirst { it.contains(subjectName.lowercase()) }.takeIf { it >= 0 }
            ?: headers.indexOfFirst { it.contains("mark") || it.contains("obtain") || it.contains("score") || it.contains("নম্বর") || it.contains("total") || it.contains("মোট") }
                .takeIf { it >= 0 }
            ?: headers.indexOfLast { idxHeader ->
                idxHeader.isNotBlank() && !idxHeader.contains("roll") && !idxHeader.contains("name") && !idxHeader.contains("class")
            }.takeIf { it >= 0 }
            ?: 1

        val result = mutableMapOf<String, SubjectTermImportRow>()
        val byRoll = classStudents.associateBy { it.rollNumber.trim().lowercase() }
        val byRollNum = classStudents.associateBy { it.rollSortKey() }
        val byName = buildMap<String, StudentRecord> {
            classStudents.forEach { s ->
                if (s.studentNameEn.isNotBlank()) put(s.studentNameEn.trim().lowercase(), s)
                if (s.studentNameBn.isNotBlank()) put(s.studentNameBn.trim().lowercase(), s)
            }
        }

        dataRows.forEach { row ->
            val rawRoll = if (rollCol >= 0) row.getOrNull(rollCol)?.trim().orEmpty() else ""
            val rawName = if (nameCol >= 0) row.getOrNull(nameCol)?.trim().orEmpty() else ""

            val matched = when {
                rawRoll.isNotBlank() -> byRoll[rawRoll.lowercase()]
                    ?: rawRoll.filter { it.isDigit() }.toIntOrNull()?.let { byRollNum[it] }
                rawName.isNotBlank() -> byName[rawName.lowercase()]
                else -> null
            } ?: if (rawName.isNotBlank()) byName[rawName.lowercase()] else null

            if (matched != null && matched.id.isNotBlank()) {
                val contVal = if (contCol >= 0) row.getOrNull(contCol)?.trim()?.toDoubleOrNull()?.let { ExamResultCalculatorCompat.cleanMarkString(it) } else null
                val sumVal = if (sumCol >= 0) row.getOrNull(sumCol)?.trim()?.toDoubleOrNull()?.let { ExamResultCalculatorCompat.cleanMarkString(it) } else null
                if (contVal != null || sumVal != null) {
                    result[matched.id] = SubjectTermImportRow(continuous = contVal, summative = sumVal)
                } else {
                    val totVal = row.getOrNull(subCol)?.trim()?.toDoubleOrNull()?.let { ExamResultCalculatorCompat.cleanMarkString(it) }
                    if (totVal != null) {
                        result[matched.id] = SubjectTermImportRow(totalOnly = totVal)
                    }
                }
            }
        }
        return result
    }

    private fun normalizeClassNameFlexible(raw: String, fallback: String): String {
        val clean = raw.trim()
        if (clean.isBlank()) return fallback
        ClassLevels.ALL.firstOrNull { it.equals(clean, ignoreCase = true) }?.let { return it }
        val digits = clean.filter { it.isDigit() }.toIntOrNull()
        return when {
            clean.contains("pre", ignoreCase = true) || clean.contains("প্রাক") || digits == 0 -> "Pre-Primary"
            digits in 1..5 -> "Class $digits"
            else -> clean
        }
    }

    private object ExamResultCalculatorCompat {
        fun cleanMarkString(value: Double): String {
            val rounded = kotlin.math.round(value)
            return if (kotlin.math.abs(value - rounded) < 0.01) rounded.toInt().toString()
            else String.format(java.util.Locale.US, "%.1f", value)
        }
    }

    fun parseBackupFromUri(
        context: Context,
        uri: Uri,
        defaultAcademicYear: Int,
        existingSubjects: List<SubjectDefinition>,
        existingCustomFields: List<CustomFieldDef>
    ): BackupParseResult {
        val preview = parseRawWorkbookFromUri(
            context = context,
            uri = uri,
            defaultAcademicYear = defaultAcademicYear,
            existingSubjects = existingSubjects,
            existingCustomFields = existingCustomFields
        )
        return preview.nativeBackupResult ?: parseLegacyFallback(preview, defaultAcademicYear, existingSubjects, existingCustomFields)
    }

    private fun parseLegacyFallback(
        preview: RawWorkbookPreview,
        defaultAcademicYear: Int,
        existingSubjects: List<SubjectDefinition>,
        existingCustomFields: List<CustomFieldDef>
    ): BackupParseResult {
        val firstSheet = preview.sheets.first()
        return buildResultFromTables(
            studentRows = firstSheet.rows.drop(firstSheet.suggestedHeaderRowIndex),
            subjectRows = emptyList(),
            categoryRows = emptyList(),
            defaultAcademicYear = defaultAcademicYear,
            existingSubjects = existingSubjects,
            existingCustomFields = existingCustomFields,
            formatLabel = preview.formatLabel
        )
    }

    private fun buildResultFromTables(
        studentRows: List<List<String>>,
        subjectRows: List<List<String>>,
        categoryRows: List<List<String>>,
        defaultAcademicYear: Int,
        existingSubjects: List<SubjectDefinition>,
        existingCustomFields: List<CustomFieldDef>,
        formatLabel: String,
        attendanceRows: List<List<String>> = emptyList(),
        routineRows: List<List<String>> = emptyList(),
        lessonPlanRows: List<List<String>> = emptyList(),
        unifiedConfigRows: List<List<String>> = emptyList(),
        termMarkSheets: List<Pair<String, List<List<String>>>> = emptyList()
    ): BackupParseResult {
        if (studentRows.size < 2) {
            throw IllegalStateException("Backup spreadsheet contains no student data rows.")
        }

        // Demultiplex Sheet 5 ("5_Attendance_Config") if present alongside or instead of legacy individual sheets
        val effectiveSubjectRows = subjectRows.toMutableList()
        val effectiveCategoryRows = categoryRows.toMutableList()
        val effectiveAttendanceRows = attendanceRows.toMutableList()
        val effectiveRoutineRows = routineRows.toMutableList()
        val effectiveLessonRows = lessonPlanRows.toMutableList()
        val parsedHolidaysFromConfig = mutableListOf<DpeHolidayEntry>()
        val parsedLeavesFromConfig = mutableListOf<TeacherLeaveProxyRecord>()
        val parsedNoticesFromConfig = mutableListOf<ParentNotice>()
        val parsedPhotosFromConfig = mutableListOf<SchoolLifePhotoRecord>()
        var pinAccountsPreviewCount = 0

        if (unifiedConfigRows.size >= 2) {
            if (effectiveSubjectRows.isEmpty()) {
                effectiveSubjectRows += listOf("Subject Name", "Grade Scope", "Field ID", "Field Label", "Field Type", "Max Marks")
            }
            if (effectiveCategoryRows.isEmpty()) {
                effectiveCategoryRows += listOf("Field ID", "Category", "Label", "Field Type", "Resets Yearly")
            }
            if (effectiveAttendanceRows.isEmpty()) {
                effectiveAttendanceRows += listOf("Log ID", "Academic Year", "Class Name", "Date Key", "Marked By", "Statuses JSON")
            }
            if (effectiveRoutineRows.isEmpty()) {
                effectiveRoutineRows += listOf("Routine ID", "Class Level", "Shift Label", "Days JSON")
            }
            if (effectiveLessonRows.isEmpty()) {
                effectiveLessonRows += listOf("Plan ID", "Class Level", "Subject Name", "Lesson Title", "Teacher Name", "Date Text", "Duration Text", "Plan JSON")
            }
            unifiedConfigRows.drop(1).forEach { r ->
                when (r.getOrNull(0)?.trim()?.uppercase()) {
                    "SUBJECT_FIELD" -> {
                        effectiveSubjectRows += listOf(
                            r.getOrNull(3).orEmpty(),
                            r.getOrNull(2).orEmpty(),
                            r.getOrNull(4).orEmpty(),
                            r.getOrNull(5).orEmpty(),
                            r.getOrNull(6).orEmpty(),
                            r.getOrNull(7).orEmpty()
                        )
                    }
                    "CUSTOM_FIELD" -> {
                        effectiveCategoryRows += listOf(
                            r.getOrNull(1).orEmpty(),
                            r.getOrNull(2).orEmpty(),
                            r.getOrNull(3).orEmpty(),
                            r.getOrNull(4).orEmpty(),
                            r.getOrNull(5).orEmpty()
                        )
                    }
                    "ATTENDANCE_LOG" -> {
                        val scopeParts = r.getOrNull(2).orEmpty().split("|", limit = 2)
                        val yrStr = scopeParts.getOrNull(0).orEmpty()
                        val clsStr = scopeParts.getOrNull(1).orEmpty()
                        effectiveAttendanceRows += listOf(
                            r.getOrNull(1).orEmpty(),
                            yrStr,
                            clsStr,
                            r.getOrNull(3).orEmpty(),
                            r.getOrNull(5).orEmpty(),
                            r.getOrNull(9).orEmpty()
                        )
                    }
                    "ROUTINE" -> {
                        effectiveRoutineRows += listOf(
                            r.getOrNull(1).orEmpty(),
                            r.getOrNull(2).orEmpty(),
                            r.getOrNull(3).orEmpty(),
                            r.getOrNull(9).orEmpty()
                        )
                    }
                    "LESSON_PLAN" -> {
                        effectiveLessonRows += listOf(
                            r.getOrNull(1).orEmpty(),
                            r.getOrNull(2).orEmpty(),
                            r.getOrNull(3).orEmpty(),
                            r.getOrNull(5).orEmpty(),
                            r.getOrNull(6).orEmpty(),
                            r.getOrNull(4).orEmpty(),
                            r.getOrNull(7).orEmpty(),
                            r.getOrNull(9).orEmpty()
                        )
                    }
                    "HOLIDAY" -> {
                        val payload = r.getOrNull(9)?.trim().orEmpty()
                        val decoded = if (payload.startsWith("{")) {
                            runCatching { FullJsonBackupCodec.decodeHolidayJson(JSONObject(payload)) }.getOrNull()
                        } else null
                        if (decoded != null) {
                            parsedHolidaysFromConfig += decoded
                        } else {
                            val start = r.getOrNull(2)?.trim().orEmpty()
                            val titleBn = r.getOrNull(5)?.trim().orEmpty()
                            val titleEn = r.getOrNull(6)?.trim().orEmpty()
                            if (start.isNotBlank() && (titleBn.isNotBlank() || titleEn.isNotBlank())) {
                                parsedHolidaysFromConfig += DpeHolidayEntry(
                                    id = r.getOrNull(1)?.trim().orEmpty(),
                                    startDate = start,
                                    endDate = r.getOrNull(3)?.trim().orEmpty().ifBlank { start },
                                    category = r.getOrNull(4)?.trim().orEmpty().ifBlank { "DPE_HOLIDAY" },
                                    titleBn = titleBn.ifBlank { titleEn },
                                    titleEn = titleEn.ifBlank { titleBn },
                                    createdByName = r.getOrNull(7)?.trim().orEmpty().ifBlank { "Restore" }
                                )
                            }
                        }
                    }
                    "TEACHER_LEAVE" -> {
                        val payload = r.getOrNull(9)?.trim().orEmpty()
                        if (payload.startsWith("{")) {
                            runCatching { FullJsonBackupCodec.decodeTeacherLeaveJson(JSONObject(payload)) }
                                .getOrNull()?.let { parsedLeavesFromConfig += it }
                        }
                    }
                    "PARENT_NOTICE" -> {
                        val payload = r.getOrNull(9)?.trim().orEmpty()
                        val decoded = if (payload.startsWith("{")) {
                            runCatching { FullJsonBackupCodec.decodeParentNoticeJson(JSONObject(payload)) }.getOrNull()
                        } else null
                        if (decoded != null) {
                            parsedNoticesFromConfig += decoded
                        } else {
                            val title = r.getOrNull(5)?.trim().orEmpty()
                            if (title.isNotBlank()) {
                                parsedNoticesFromConfig += ParentNotice(
                                    id = r.getOrNull(1)?.trim().orEmpty(),
                                    audienceType = r.getOrNull(2)?.trim().orEmpty().ifBlank { "ALL_SCHOOL" },
                                    targetLabel = r.getOrNull(3)?.trim().orEmpty().ifBlank { "Parents" },
                                    channel = r.getOrNull(4)?.trim().orEmpty().ifBlank { "SHARE" },
                                    title = title,
                                    sentByName = r.getOrNull(6)?.trim().orEmpty().ifBlank { "Admin" },
                                    recipientCount = r.getOrNull(7)?.trim()?.toLongOrNull() ?: 1L
                                )
                            }
                        }
                    }
                    "SCHOOL_LIFE_PHOTO" -> {
                        val payload = r.getOrNull(9)?.trim().orEmpty()
                        if (payload.startsWith("{")) {
                            runCatching { FullJsonBackupCodec.decodeSchoolLifePhotoJson(JSONObject(payload)) }
                                .getOrNull()?.let { parsedPhotosFromConfig += it }
                        }
                    }
                    "PIN_ACCOUNT" -> {
                        pinAccountsPreviewCount++
                    }
                }
            }
        }

        // 1. Merge subjects from Subjects sheet (if present)
        val workingSubjects = existingSubjects.toMutableList()
        val newSubjectsToUpsert = mutableMapOf<String, SubjectDefinition>()

        if (effectiveSubjectRows.size >= 2) {
            val subHeaders = effectiveSubjectRows.first().map { it.trim().lowercase() }
            val nameIdx = subHeaders.indexOfFirst { it.contains("subject name") || it == "name" }.takeIf { it >= 0 } ?: 0
            val scopeIdx = subHeaders.indexOfFirst { it.contains("scope") || it.contains("grade") || it.contains("class") }.takeIf { it >= 0 } ?: 1
            val fidIdx = subHeaders.indexOfFirst { it.contains("field id") }.takeIf { it >= 0 } ?: 2
            val flabelIdx = subHeaders.indexOfFirst { it.contains("field label") || it == "label" }.takeIf { it >= 0 } ?: 3
            val ftypeIdx = subHeaders.indexOfFirst { it.contains("field type") || it == "type" }.takeIf { it >= 0 } ?: 4
            val maxIdx = subHeaders.indexOfFirst { it.contains("max") }.takeIf { it >= 0 } ?: 5

            val grouped = effectiveSubjectRows.drop(1)
                .filter { it.getOrNull(nameIdx)?.isNotBlank() == true }
                .groupBy { (it.getOrNull(nameIdx) ?: "").trim() to (it.getOrNull(scopeIdx) ?: GradeScopes.ALL_CLASSES).trim() }

            grouped.forEach { (key, rowsForSub) ->
                val (subName, scope) = key
                val importedFields = rowsForSub.mapNotNull { r ->
                    val lbl = r.getOrNull(flabelIdx)?.trim().orEmpty()
                    if (lbl.isBlank()) null
                    else SubjectFieldDef(
                        fieldId = r.getOrNull(fidIdx)?.trim()?.ifBlank { generateShortId("sf") } ?: generateShortId("sf"),
                        label = lbl,
                        fieldType = r.getOrNull(ftypeIdx)?.trim()?.takeIf { it in CustomFieldTypes.SUBJECT_TYPES }
                            ?: CustomFieldTypes.NUMBER,
                        maxMarks = r.getOrNull(maxIdx)?.trim()?.toLongOrNull() ?: 100L
                    )
                }
                val match = workingSubjects.firstOrNull {
                    it.name.equals(subName, ignoreCase = true) && it.gradeScope.equals(scope, ignoreCase = true)
                }
                if (match == null) {
                    val created = SubjectDefinition(name = subName, gradeScope = scope, fields = importedFields)
                    workingSubjects += created
                    newSubjectsToUpsert["$subName|$scope"] = created
                } else {
                    val missing = importedFields.filter { imp ->
                        match.fields.none { it.label.equals(imp.label, ignoreCase = true) }
                    }
                    if (missing.isNotEmpty()) {
                        val updated = match.copy(fields = match.fields + missing)
                        workingSubjects.remove(match)
                        workingSubjects += updated
                        newSubjectsToUpsert[match.id.ifBlank { "$subName|$scope" }] = updated
                    }
                }
            }
        }

        // 2. Merge custom category fields from CategoryFields sheet (if present)
        val workingCustomFields = existingCustomFields.toMutableList()
        val newCustomToUpsert = mutableListOf<CustomFieldDef>()
        if (effectiveCategoryRows.size >= 2) {
            effectiveCategoryRows.drop(1).forEach { r ->
                val rawId = r.getOrNull(0)?.trim().orEmpty()
                val cat = r.getOrNull(1)?.trim().orEmpty().ifBlank { "General" }
                val lbl = r.getOrNull(2)?.trim().orEmpty()
                if (lbl.isNotBlank()) {
                    val exists = workingCustomFields.any {
                        (rawId.isNotBlank() && it.id == rawId) ||
                            (it.category.equals(cat, ignoreCase = true) && it.label.equals(lbl, ignoreCase = true))
                    }
                    if (!exists) {
                        val cf = CustomFieldDef(
                            id = rawId,
                            category = cat,
                            label = lbl,
                            fieldType = r.getOrNull(3)?.trim()?.takeIf { it in CustomFieldTypes.ALL }
                                ?: CustomFieldTypes.TEXT,
                            resetsYearly = r.getOrNull(4)?.trim()?.equals("true", ignoreCase = true) ?: false
                        )
                        workingCustomFields += cf
                        newCustomToUpsert += cf
                    }
                }
            }
        }

        // 3. Map Student table headers flexibly
        val headers = studentRows.first().map { it.trim() }
        val normalizedHeaders = headers.map { it.lowercase() }

        fun findCol(vararg candidates: String): Int {
            for (c in candidates) {
                val exactIdx = normalizedHeaders.indexOfFirst { it == c }
                if (exactIdx >= 0) return exactIdx
            }
            for (c in candidates) {
                val partialIdx = normalizedHeaders.indexOfFirst { it.contains(c) }
                if (partialIdx >= 0) return partialIdx
            }
            return -1
        }

        val uniqueIdCol = findCol("unique student id")
        val yearCol = findCol("academic year", "year")
        val classCol = findCol("class name", "class level", "class")
        val rollCol = findCol("roll no", "roll number", "roll")
        val nextRollCol = findCol("next year roll")
        val sectionCol = findCol("section")
        val nameEnCol = findCol("student name (en)", "student name", "full name", "name")
        val nameBnCol = findCol("student name (bn)", "bangla")
        val genderCol = findCol("gender")
        val brnCol = findCol("birth reg (brn)", "brn")
        val fatherCol = findCol("father's name", "father name", "father")
        val fatherNidCol = findCol("father's nid", "father nid")
        val motherCol = findCol("mother's name", "mother name", "mother")
        val motherNidCol = findCol("mother's nid", "mother nid")
        val dobCol = findCol("date of birth", "dob")
        val phoneCol = findCol("phone number", "guardian phone", "phone", "mobile")
        val msgAppCol = findCol("messaging app")
        val mfsNumCol = findCol("stipend mfs number")
        val mfsProvCol = findCol("stipend mfs provider")
        val religionCol = findCol("religion")
        val bloodCol = findCol("blood group")
        val cubCol = findCol("cub pack")
        val addressCol = findCol("address")
        val workingDaysCol = findCol("working days", "total days")
        val presentDaysCol = findCol("days present", "present days")
        val promoCol = findCol("promotion")
        val overviewCol = findCol("overview comment")
        val examsJsonCol = findCol("exam marks json")
        val subjectJsonCol = findCol("subject values json")
        val customJsonCol = findCol("custom values json")
        val notesJsonCol = findCol("notes json")
        val notesTextCol = findCol("field comments")
        val driveFileCol = findCol("drive photo file id")
        val driveFolderCol = findCol("drive photo folder id")
        val driveEmailCol = findCol("drive photo email")
        val photoCol = findCol("photo base64", "photobase64")

        val fixedColIndices = setOf(
            uniqueIdCol, yearCol, classCol, rollCol, nextRollCol, sectionCol, nameEnCol, nameBnCol,
            genderCol, brnCol, fatherCol, fatherNidCol, motherCol, motherNidCol, dobCol,
            phoneCol, msgAppCol, mfsNumCol, mfsProvCol, religionCol, bloodCol, cubCol,
            addressCol, workingDaysCol, presentDaysCol, promoCol, overviewCol,
            examsJsonCol, subjectJsonCol, customJsonCol, notesJsonCol, notesTextCol,
            driveFileCol, driveFolderCol, driveEmailCol, photoCol,
            findCol("attendance %"), findCol("overall performance %"),
            findCol("term exam marks summary"), findCol("interested talents"),
            findCol("skilled"), findCol("custom talents")
        ).filter { it >= 0 }.toSet()

        val extraMappings = mutableMapOf<Int, ExtraColumnMapping>()
        headers.forEachIndexed { idx, rawHeader ->
            if (idx in fixedColIndices || rawHeader.isBlank()) return@forEachIndexed

            val subPipeMatch = Regex("""^\[Sub:\s*(.+?)\s*\|\s*(.+?)]$""", RegexOption.IGNORE_CASE).find(rawHeader)
            val catPipeMatch = Regex("""^\[Cat:\s*(.+?)\s*\|\s*(.+?)]$""", RegexOption.IGNORE_CASE).find(rawHeader)

            if (subPipeMatch != null) {
                val sName = subPipeMatch.groupValues[1].trim()
                val fLabel = subPipeMatch.groupValues[2].trim()
                val sub = workingSubjects.firstOrNull { it.name.equals(sName, ignoreCase = true) }
                val f = sub?.fields?.firstOrNull { it.label.equals(fLabel, ignoreCase = true) }
                if (sub != null && f != null) {
                    extraMappings[idx] = ExtraColumnMapping.SubjectCol(sub.id.ifBlank { sName }, f.fieldId)
                }
            } else if (catPipeMatch != null) {
                val cat = catPipeMatch.groupValues[1].trim()
                val lbl = catPipeMatch.groupValues[2].trim()
                val cf = workingCustomFields.firstOrNull {
                    it.category.equals(cat, ignoreCase = true) && it.label.equals(lbl, ignoreCase = true)
                }
                if (cf != null) {
                    extraMappings[idx] = ExtraColumnMapping.CustomCol(cf.id.ifBlank { "$cat|$lbl" })
                }
            } else if (rawHeader.contains(":")) {
                val parts = rawHeader.split(":", limit = 2)
                val left = parts[0].trim()
                val right = parts[1].trim()
                val sub = workingSubjects.firstOrNull { it.name.equals(left, ignoreCase = true) }
                val sf = sub?.fields?.firstOrNull { it.label.equals(right, ignoreCase = true) }
                if (sub != null && sf != null) {
                    extraMappings[idx] = ExtraColumnMapping.SubjectCol(sub.id, sf.fieldId)
                } else {
                    val cf = workingCustomFields.firstOrNull {
                        it.category.equals(left, ignoreCase = true) && it.label.equals(right, ignoreCase = true)
                    }
                    if (cf != null) {
                        extraMappings[idx] = ExtraColumnMapping.CustomCol(cf.id)
                    }
                }
            }
        }

        val parsedStudents = studentRows.drop(1).mapNotNull { row ->
            fun cell(colIdx: Int): String = if (colIdx >= 0) row.getOrNull(colIdx)?.trim().orEmpty() else ""

            val nameEn = cell(nameEnCol)
            val nameBn = cell(nameBnCol)
            if (nameEn.isBlank() && nameBn.isBlank()) return@mapNotNull null

            val rawClass = cell(classCol).ifBlank { "Class 1" }
            val resolvedClass = ClassLevels.ALL.firstOrNull { it.equals(rawClass, ignoreCase = true) } ?: rawClass
            val roll = cell(rollCol).ifBlank { "1" }
            val year = cell(yearCol).toLongOrNull()?.coerceIn(2020L, 2050L) ?: defaultAcademicYear.toLong()

            val subVals = mutableMapOf<String, String>()
            val rawSubJson = cell(subjectJsonCol)
            if (rawSubJson.startsWith("{")) {
                runCatching {
                    val obj = JSONObject(rawSubJson)
                    obj.keys().forEach { k ->
                        val v = obj.optString(k, "").trim()
                        if (v.isNotBlank()) subVals[k] = v.take(200)
                    }
                }
            }

            val cfVals = mutableMapOf<String, String>()
            val rawCfJson = cell(customJsonCol)
            if (rawCfJson.startsWith("{")) {
                runCatching {
                    val obj = JSONObject(rawCfJson)
                    obj.keys().forEach { k ->
                        val v = obj.optString(k, "").trim()
                        if (v.isNotBlank()) cfVals[k] = v.take(300)
                    }
                }
            }

            // Apply explicit Govt / profile columns cleanly if present
            cell(genderCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_gender", it.take(40)) }
            cell(brnCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_brn", cleanSpreadsheetNumericCell(it).take(30)) }
            cell(fatherNidCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_father_nid", cleanSpreadsheetNumericCell(it).take(30)) }
            cell(motherNidCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_mother_nid", cleanSpreadsheetNumericCell(it).take(30)) }
            cell(mfsNumCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_mfs_number", normalizePhoneOnImport(it).take(30)) }
            cell(mfsProvCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_mfs_provider", it.take(40)) }
            cell(religionCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_religion", it.take(40)) }
            cell(bloodCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_blood_group", it.take(20)) }
            cell(cubCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_cub_pack", it.take(40)) }

            extraMappings.forEach { (colIdx, mapping) ->
                val v = row.getOrNull(colIdx)?.trim().orEmpty()
                if (v.isNotBlank()) {
                    when (mapping) {
                        is ExtraColumnMapping.SubjectCol -> {
                            subVals["${mapping.subjectIdOrKey}__${mapping.fieldId}"] = v.take(200)
                        }
                        is ExtraColumnMapping.CustomCol -> {
                            cfVals[mapping.fieldIdOrKey] = v.take(300)
                        }
                    }
                }
            }

            val notes = mutableMapOf<String, String>()
            val rawNotesJson = cell(notesJsonCol)
            if (rawNotesJson.startsWith("{")) {
                runCatching {
                    val obj = JSONObject(rawNotesJson)
                    obj.keys().forEach { k ->
                        val v = obj.optString(k, "").trim()
                        if (v.isNotBlank()) notes[k] = v.take(300)
                    }
                }
            } else {
                val rawNotesText = cell(notesTextCol)
                if (rawNotesText.isNotBlank()) {
                    rawNotesText.split("|").forEach { segment ->
                        val parts = segment.split(":", limit = 2)
                        if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                            notes[parts[0].trim()] = parts[1].trim().take(300)
                        }
                    }
                }
            }

            val examResults = mutableMapOf<String, String>()
            val rawExamsJson = cell(examsJsonCol)
            if (rawExamsJson.startsWith("{")) {
                runCatching {
                    val obj = JSONObject(rawExamsJson)
                    obj.keys().forEach { k ->
                        val v = obj.optString(k, "").trim()
                        if (v.isNotBlank()) examResults[k] = v.take(20)
                    }
                }
            }

            val overviewNote = cell(overviewCol).trim().take(300)
            if (overviewNote.isNotBlank()) {
                notes[StudentRecord.OVERVIEW_COMMENT_KEY] = overviewNote
            }

            StudentRecord(
                uniqueStudentId = cell(uniqueIdCol).take(32),
                studentNameEn = nameEn.take(120),
                studentNameBn = nameBn.take(120),
                fatherNameEn = cell(fatherCol).take(120),
                motherNameEn = cell(motherCol).take(120),
                dateOfBirth = cell(dobCol).take(30),
                guardianPhone = normalizePhoneOnImport(cell(phoneCol)).take(30),
                guardianMessagingApp = cell(msgAppCol).ifBlank { "WHATSAPP" }.take(24),
                address = cell(addressCol).take(250),
                photoBase64 = cell(photoCol).take(140000),
                drivePhotoFileId = cell(driveFileCol).take(128),
                drivePhotoFolderId = cell(driveFolderCol).take(128),
                drivePhotoAccountEmail = cell(driveEmailCol).take(150),
                rollNumber = roll.take(20),
                nextYearRollNumber = cell(nextRollCol).take(20),
                classLevel = resolvedClass.take(40),
                section = "",
                academicYear = year,
                totalSchoolDays = cell(workingDaysCol).filter { it.isDigit() }.toLongOrNull()?.coerceIn(0L, 366L) ?: 0L,
                daysPresent = cell(presentDaysCol).filter { it.isDigit() }.toLongOrNull()?.coerceIn(0L, 366L) ?: 0L,
                promotionStatus = cell(promoCol).ifBlank { "Studying" }.take(40),
                customValues = cfVals,
                subjectValues = subVals,
                examResults = examResults,
                sectorNotes = notes
            )
        }

        if (parsedStudents.isEmpty()) {
            throw IllegalStateException("No valid student rows found. Ensure a 'Student Name (BN)' or 'Student Name' column exists.")
        }

        // Merge marks from dedicated Term 1 / Term 2 / Term 3 sheets if present (supports edited term cells or backups without JSON)
        val studentsWithMergedTerms = mergeTermSheetMarks(
            students = parsedStudents,
            termMarkSheets = termMarkSheets,
            defaultAcademicYear = defaultAcademicYear
        )

        val parsedAttendance = if (effectiveAttendanceRows.size >= 2) {
            effectiveAttendanceRows.drop(1).mapNotNull { r ->
                val dateKey = r.getOrNull(3)?.trim().orEmpty()
                if (dateKey.isBlank()) return@mapNotNull null
                val yr = r.getOrNull(1)?.trim()?.toLongOrNull()?.coerceIn(2020L, 2050L) ?: defaultAcademicYear.toLong()
                val cls = r.getOrNull(2)?.trim().orEmpty().ifBlank { "Class 1" }
                val statuses = runCatching {
                    val obj = JSONObject(r.getOrNull(5).orEmpty())
                    buildMap { obj.keys().forEach { k -> put(k, obj.optString(k, "")) } }
                }.getOrDefault(emptyMap())
                AttendanceLog(
                    id = r.getOrNull(0)?.trim()?.ifBlank { AttendanceLog.buildDocId(yr.toInt(), cls, dateKey) }
                        ?: AttendanceLog.buildDocId(yr.toInt(), cls, dateKey),
                    academicYear = yr,
                    classLevel = cls,
                    dateKey = dateKey,
                    monthKey = dateKey.take(7),
                    statuses = statuses,
                    markedByName = r.getOrNull(4)?.trim().orEmpty()
                )
            }
        } else emptyList()

        val parsedRoutines = if (effectiveRoutineRows.size >= 2) {
            effectiveRoutineRows.drop(1).mapNotNull { r ->
                val cls = r.getOrNull(1)?.trim().orEmpty()
                if (cls.isBlank()) return@mapNotNull null
                val days = runCatching {
                    FullJsonBackupCodec.decodeDaysArray(org.json.JSONArray(r.getOrNull(3).orEmpty()))
                }.getOrDefault(emptyList())
                SchoolRoutineDoc(
                    id = r.getOrNull(0)?.trim()?.ifBlank { SmartRoutineDefaults.docIdForClass(cls) }
                        ?: SmartRoutineDefaults.docIdForClass(cls),
                    classLevel = cls,
                    shiftLabel = r.getOrNull(2)?.trim().orEmpty(),
                    days = days
                )
            }
        } else emptyList()

        val parsedLessonPlans = if (effectiveLessonRows.size >= 2) {
            effectiveLessonRows.drop(1).mapNotNull { r ->
                val rawPlanJson = r.getOrNull(7)?.trim().orEmpty()
                if (rawPlanJson.startsWith("{")) {
                    runCatching { FullJsonBackupCodec.decodeLessonPlanJson(JSONObject(rawPlanJson)) }.getOrNull()
                } else null
            }
        } else emptyList()

        return BackupParseResult(
            students = studentsWithMergedTerms,
            subjectsToUpsert = newSubjectsToUpsert.values.toList(),
            customFieldsToUpsert = newCustomToUpsert,
            formatLabel = formatLabel,
            attendanceLogsToUpsert = parsedAttendance,
            routinesToUpsert = parsedRoutines,
            lessonPlansToUpsert = parsedLessonPlans,
            holidaysToUpsert = parsedHolidaysFromConfig,
            teacherLeavesToUpsert = parsedLeavesFromConfig,
            parentNoticesToUpsert = parsedNoticesFromConfig,
            schoolLifePhotosToUpsert = parsedPhotosFromConfig,
            pinAccountsPreviewCount = pinAccountsPreviewCount
        )
    }

    private fun mergeTermSheetMarks(
        students: List<StudentRecord>,
        termMarkSheets: List<Pair<String, List<List<String>>>>,
        defaultAcademicYear: Int
    ): List<StudentRecord> {
        if (termMarkSheets.isEmpty() || students.isEmpty()) return students
        val working = students.toMutableList()
        val byUniqueId = mutableMapOf<String, Int>()
        val byMeta = mutableMapOf<String, Int>()
        working.forEachIndexed { idx, s ->
            if (s.uniqueStudentId.isNotBlank()) byUniqueId[s.uniqueStudentId.trim()] = idx
            val nameKey = s.studentNameEn.ifBlank { s.studentNameBn }.trim().lowercase()
            byMeta["${s.academicYear}|${s.classLevel.lowercase()}|${s.rollNumber.trim().lowercase()}|$nameKey"] = idx
        }

        val colPattern = Regex("""^.+?\(([^()]+)\)\s*\[(T3\s+)?(CA|SA|Total)]$""", RegexOption.IGNORE_CASE)

        termMarkSheets.forEach { (examId, rows) ->
            if (rows.size < 2) return@forEach
            val hdr = rows.first().map { it.trim() }
            val lowHdr = hdr.map { it.lowercase() }
            val uidCol = lowHdr.indexOfFirst { it.contains("unique student id") }
            val yrCol = lowHdr.indexOfFirst { it.contains("academic year") }
            val clsCol = lowHdr.indexOfFirst { it.contains("class name") }
            val rollCol = lowHdr.indexOfFirst { it.contains("roll no") }
            val nameEnCol = lowHdr.indexOfFirst { it.contains("student name (en)") }
            val nameBnCol = lowHdr.indexOfFirst { it.contains("student name (bn)") }

            val markCols = hdr.mapIndexedNotNull { colIdx, label ->
                val m = colPattern.find(label) ?: return@mapIndexedNotNull null
                val subId = m.groupValues[1].trim()
                val kind = m.groupValues[3].trim().uppercase()
                if (subId.isBlank()) null else Triple(colIdx, subId, kind)
            }
            if (markCols.isEmpty()) return@forEach

            rows.drop(1).forEach { r ->
                val uid = if (uidCol >= 0) r.getOrNull(uidCol)?.trim().orEmpty() else ""
                val yr = (if (yrCol >= 0) r.getOrNull(yrCol)?.trim()?.toLongOrNull() else null) ?: defaultAcademicYear.toLong()
                val cls = if (clsCol >= 0) r.getOrNull(clsCol)?.trim().orEmpty() else ""
                val roll = if (rollCol >= 0) r.getOrNull(rollCol)?.trim().orEmpty() else ""
                val nEn = if (nameEnCol >= 0) r.getOrNull(nameEnCol)?.trim().orEmpty() else ""
                val nBn = if (nameBnCol >= 0) r.getOrNull(nameBnCol)?.trim().orEmpty() else ""
                val metaKey = "$yr|${cls.lowercase()}|${roll.lowercase()}|${nEn.ifBlank { nBn }.lowercase()}"

                val targetIdx = byUniqueId[uid] ?: byMeta[metaKey] ?: return@forEach
                val st = working[targetIdx]
                val nextExams = st.examResults.toMutableMap()
                var changed = false

                markCols.forEach { (colIdx, subId, kind) ->
                    val rawVal = r.getOrNull(colIdx)?.trim().orEmpty()
                    if (rawVal.isBlank()) return@forEach
                    val isValid = rawVal.equals("ABS", ignoreCase = true) ||
                        rawVal.equals("Absent", ignoreCase = true) ||
                        rawVal.toDoubleOrNull() != null
                    if (!isValid) return@forEach
                    val cleanVal = if (rawVal.equals("ABS", ignoreCase = true) || rawVal.equals("Absent", ignoreCase = true)) {
                        StudentRecord.ABSENT_MARKER
                    } else {
                        ExamResultCalculatorCompat.cleanMarkString(rawVal.toDouble())
                    }
                    val targetKey = when (kind) {
                        "CA" -> st.examContinuousKey(examId, subId)
                        "SA" -> st.examSummativeKey(examId, subId)
                        else -> st.examMarkKey(examId, subId)
                    }
                    if (nextExams[targetKey].isNullOrBlank()) {
                        nextExams[targetKey] = cleanVal
                        changed = true
                    }
                }
                if (changed) {
                    working[targetIdx] = st.copy(examResults = nextExams)
                }
            }
        }
        return working
    }

    // ─────────────────────────── XML & CSV HELPERS ───────────────────────────

    private fun parseWorkbookRels(relsXml: String?): Map<String, String> {
        if (relsXml.isNullOrBlank()) return emptyMap()
        val map = mutableMapOf<String, String>()
        try {
            val parser = Xml.newPullParser()
            parser.setInput(StringReader(relsXml))
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name.endsWith("Relationship")) {
                    val id = parser.getAttributeValue(null, "Id").orEmpty()
                    val target = parser.getAttributeValue(null, "Target").orEmpty().trimStart('/')
                    if (id.isNotBlank() && target.isNotBlank()) {
                        map[id] = if (target.startsWith("xl/")) target else "xl/$target"
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
        }
        return map
    }

    private fun parseWorkbookSheetRefs(workbookXml: String?): List<Triple<String, String, Int>> {
        if (workbookXml.isNullOrBlank()) return emptyList()
        val result = mutableListOf<Triple<String, String, Int>>()
        try {
            val parser = Xml.newPullParser()
            parser.setInput(StringReader(workbookXml))
            var event = parser.eventType
            var idx = 1
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && (parser.name == "sheet" || parser.name.endsWith(":sheet"))) {
                    val name = parser.getAttributeValue(null, "name").orEmpty()
                    val sheetId = parser.getAttributeValue(null, "sheetId")?.toIntOrNull() ?: idx
                    var rId = ""
                    for (i in 0 until parser.attributeCount) {
                        val attrName = parser.getAttributeName(i).orEmpty()
                        if (attrName == "id" || attrName == "r:id" || attrName.endsWith(":id")) {
                            rId = parser.getAttributeValue(i).orEmpty()
                        }
                    }
                    result += Triple(name.ifBlank { "Sheet$sheetId" }, rId, sheetId)
                    idx++
                }
                event = parser.next()
            }
        } catch (_: Exception) {
        }
        return result
    }

    private fun parseSharedStrings(xml: String): List<String> {
        val list = mutableListOf<String>()
        try {
            val parser = Xml.newPullParser()
            parser.setInput(StringReader(xml))
            var event = parser.eventType
            var insideSi = false
            val current = StringBuilder()
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        if (parser.name == "si") {
                            insideSi = true
                            current.setLength(0)
                        } else if (insideSi && parser.name == "t") {
                            current.append(parser.nextText())
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "si") {
                            list.add(current.toString())
                            insideSi = false
                        }
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
        }
        return list
    }

    private fun parseWorksheetXml(xml: String, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        try {
            val parser = Xml.newPullParser()
            parser.setInput(StringReader(xml))
            var event = parser.eventType
            var currentRow = mutableListOf<String>()
            var currentCellIdx = -1
            var currentType = ""
            var currentVal = StringBuilder()
            var inCell = false

            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> when (parser.name) {
                        "row" -> currentRow = mutableListOf()
                        "c" -> {
                            inCell = true
                            val ref = parser.getAttributeValue(null, "r").orEmpty()
                            currentCellIdx = if (ref.isNotBlank()) colRefToIndex(ref) else currentRow.size
                            currentType = parser.getAttributeValue(null, "t").orEmpty()
                            currentVal.setLength(0)
                        }
                        "v", "t" -> {
                            if (inCell) {
                                currentVal.append(parser.nextText())
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> when (parser.name) {
                        "c" -> {
                            val resolved = when (currentType) {
                                "s" -> {
                                    val idx = currentVal.toString().trim().toIntOrNull()
                                    if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                                }
                                "inlineStr", "str", "b" -> currentVal.toString()
                                else -> cleanSpreadsheetNumericCell(currentVal.toString())
                            }
                            while (currentRow.size <= currentCellIdx) {
                                currentRow.add("")
                            }
                            if (currentCellIdx >= 0) {
                                currentRow[currentCellIdx] = resolved
                            }
                            inCell = false
                        }
                        "row" -> {
                            if (currentRow.any { it.isNotBlank() }) {
                                rows.add(currentRow)
                            }
                        }
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
        }
        return rows
    }

    fun parseCsvRows(csvText: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < csvText.length) {
            val ch = csvText[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < csvText.length && csvText[i + 1] == '"') {
                            cell.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        cell.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == ',' -> {
                    currentRow.add(cell.toString())
                    cell.setLength(0)
                }
                ch == '\r' -> {
                    // ignore CR
                }
                ch == '\n' -> {
                    currentRow.add(cell.toString())
                    cell.setLength(0)
                    if (currentRow.any { it.isNotBlank() }) {
                        rows.add(currentRow.toList())
                    }
                    currentRow.clear()
                }
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString())
            if (currentRow.any { it.isNotBlank() }) {
                rows.add(currentRow.toList())
            }
        }
        return rows
    }

    private fun cleanSpreadsheetNumericCell(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        // Preserve values that already start with zero (except plain "0.0")
        if (trimmed.startsWith("0") && !trimmed.contains("e", ignoreCase = true) && !trimmed.endsWith(".0")) {
            return trimmed
        }
        val needsNormalization = trimmed.contains("e", ignoreCase = true) || trimmed.endsWith(".0")
        if (!needsNormalization) return trimmed
        return runCatching {
            val bd = java.math.BigDecimal(trimmed).stripTrailingZeros()
            bd.toPlainString()
        }.getOrDefault(trimmed)
    }

    private fun normalizePhoneOnImport(raw: String): String {
        val cleaned = cleanSpreadsheetNumericCell(raw).trim()
        if (cleaned.isBlank()) return ""
        val digitsOnly = cleaned.filter { it.isDigit() }
        // Restore leading 0 when Excel stored BD mobile (e.g. 017XXXXXXXX -> 17XXXXXXXX) as integer
        if (digitsOnly.length == 10 && digitsOnly.startsWith("1") && !cleaned.startsWith("+")) {
            return "0$digitsOnly"
        }
        if (digitsOnly.length == 13 && digitsOnly.startsWith("8801")) {
            return "0${digitsOnly.substring(3)}"
        }
        return cleaned
    }

    private fun xmlEscape(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
