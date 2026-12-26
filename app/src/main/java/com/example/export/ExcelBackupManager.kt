package com.example.export

import android.content.Context
import android.net.Uri
import com.example.data.model.AttendanceLog
import com.example.data.model.ClassLevels
import com.example.data.model.CoCurricularCatalog
import com.example.data.model.CustomFieldDef
import com.example.data.model.CustomFieldTypes
import com.example.data.model.CustomGovtPortal
import com.example.data.model.DpeHolidayEntry
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamResultCalculator
import com.example.data.model.ExamTermConfig
import com.example.data.model.GovtPortalHelper
import com.example.data.model.GovtPortalType
import com.example.data.model.GradeScopes
import com.example.data.model.LessonPlanRecord
import com.example.data.model.ParentNotice
import com.example.data.model.PinAccountRecord
import com.example.data.model.SchoolLifePhotoRecord
import com.example.data.model.SchoolRoutineDoc
import com.example.data.model.SchoolTeacherMember
import com.example.data.model.SmartRoutineDefaults
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.data.model.SubjectFieldDef
import com.example.data.model.TeacherLeaveProxyRecord
import com.example.data.model.generateShortId
import org.json.JSONObject
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.SAXParserFactory

enum class RestoreModuleScope(val labelEn: String, val labelBn: String) {
    FULL("Complete Backup", "সম্পূর্ণ ব্যাকআপ"),
    PROFILES("1. Profiles", "১. প্রোফাইল"),
    PHOTO_LINKS("2. Drive Photo Links", "২. ছবির লিংক"),
    EXAM_MARKS("3. Exam Marks & Promotion", "৩. প্রান্তিক পরীক্ষার নম্বর"),
    OFFICE_ATTENDANCE("4. Attendance, Portals & Office", "৪. উপস্থিতি ও অফিস")
}

data class BackupParseResult(
    val students: List<StudentRecord>,
    val subjectsToUpsert: List<SubjectDefinition>,
    val customFieldsToUpsert: List<CustomFieldDef>,
    val formatLabel: String,
    val replaceMatchedExisting: Boolean = true,
    val restoreScopes: Set<RestoreModuleScope> = setOf(RestoreModuleScope.FULL),
    val attendanceLogsToUpsert: List<AttendanceLog> = emptyList(),
    val routinesToUpsert: List<SchoolRoutineDoc> = emptyList(),
    val lessonPlansToUpsert: List<LessonPlanRecord> = emptyList(),
    val holidaysToUpsert: List<DpeHolidayEntry> = emptyList(),
    val teacherLeavesToUpsert: List<TeacherLeaveProxyRecord> = emptyList(),
    val parentNoticesToUpsert: List<ParentNotice> = emptyList(),
    val schoolLifePhotosToUpsert: List<SchoolLifePhotoRecord> = emptyList(),
    val customPortalsToUpsert: List<CustomGovtPortal> = emptyList(),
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

    // Modular 4-Part Relational Backup Sheet Names (Zero Base64)
    const val MOD_SHEET_PROFILES = "1_Profiles_Backup"
    const val MOD_SHEET_PHOTOS = "2_Photos_Backup"
    const val MOD_SHEET_EXAMS_T1 = "3_1st_Term_Marks"
    const val MOD_SHEET_EXAMS_T2 = "3_2nd_Term_Marks"
    const val MOD_SHEET_EXAMS_T3 = "3_3rd_Annual_Promotion"
    const val MOD_SHEET_OFFICE_ATTENDANCE = "4_Student_Attendance_Portals"
    const val MOD_SHEET_OFFICE_SETUP = "4_Office_Setup_Backup"

    val FIVE_SHEET_NAMES: List<String> = listOf(
        SHEET_PROFILES,
        SHEET_TERM_1,
        SHEET_TERM_2,
        SHEET_TERM_3,
        SHEET_CONFIG
    )

    fun directDrivePhotoUrl(fileId: String): String {
        val clean = fileId.trim()
        return if (clean.isNotBlank()) "https://lh3.googleusercontent.com/d/$clean" else ""
    }

    fun extractDriveFileIdFromUrl(raw: String): String {
        val clean = raw.trim()
        if (clean.isBlank() || clean.startsWith("data:image", ignoreCase = true)) return ""
        val match = Regex("""(?:/d/|file/d/|[?&]id=)([A-Za-z0-9_-]{12,})""").find(clean)
        if (match != null) return match.groupValues[1]
        if (!clean.contains("/") && !clean.contains(" ") && clean.length >= 12) return clean
        return ""
    }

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
            add("Direct Photo URL")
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
                val notesJson = encodeFlatMapJson(s.sectorNotes)
                val examsJson = encodeFlatMapJson(s.examResults)
                val subjectValsJson = encodeFlatMapJson(s.subjectValues)
                val customValsJson = encodeFlatMapJson(s.customValues)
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
                        add(directDrivePhotoUrl(s.drivePhotoFileId))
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
                val statusesJson = encodeFlatMapJson(log.statuses)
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
                        runCatching { FullJsonBackupCodec.encodeDaysArray(r.days).toString() }.getOrDefault("")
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
                        runCatching { FullJsonBackupCodec.encodeLessonPlanJson(p).toString() }.getOrDefault("")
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
                        runCatching { FullJsonBackupCodec.encodeHolidayJson(h).toString() }
                            .getOrElse {
                                encodeFlatMapJson(
                                    mapOf(
                                        "id" to h.id,
                                        "schoolId" to h.schoolId,
                                        "titleBn" to h.titleBn,
                                        "titleEn" to h.titleEn,
                                        "startDate" to h.startDate,
                                        "endDate" to h.effectiveEndDate(),
                                        "category" to h.category,
                                        "createdByName" to h.createdByName
                                    )
                                )
                            }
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
                        runCatching { FullJsonBackupCodec.encodeTeacherLeaveJson(lv).toString() }.getOrDefault("")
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
                        runCatching { FullJsonBackupCodec.encodeParentNoticeJson(n).toString() }.getOrDefault("")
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
                        runCatching { FullJsonBackupCodec.encodeSchoolLifePhotoJson(p).toString() }.getOrDefault("")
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

    // ─────────────────────────── 4 MODULAR RELATIONAL EXPORTS (ZERO BASE64) ───────────────────────────

    private fun sortStudentsForExport(students: List<StudentRecord>): List<StudentRecord> =
        students.sortedWith(
            compareBy<StudentRecord> { it.academicYear }
                .thenBy { ClassLevels.ALL.indexOf(it.classLevel).let { i -> if (i >= 0) i else 99 } }
                .thenBy { it.rollSortKey() }
                .thenBy { it.primaryName().lowercase() }
        )

    fun buildModule1ProfilesXlsxBytes(
        students: List<StudentRecord>,
        customFields: List<CustomFieldDef> = emptyList()
    ): ByteArray {
        val ordered = sortStudentsForExport(students)
        val extraCustomCols = customFields
            .filter { cf -> !cf.id.startsWith("cf_govt_") && !cf.id.startsWith("__") }
            .map { cf -> cf.id to "[Cat: ${cf.category} | ${cf.label}]" }

        val headers = buildList {
            add("Student ID")
            add("Academic Year")
            add("Class Name")
            add("Roll No")
            add("Student Name (EN)")
            add("Student Name (BN)")
            add("Shift")
            add("Gender")
            add("Religion")
            add("Blood Group")
            add("Date of Birth")
            add("Birth Reg (BRN)")
            add("CRVS / IPEMIS UID")
            add("Admission Reg No")
            add("Admission Year")
            add("Disability")
            add("Ethnic Identity")
            add("Father's Name (EN)")
            add("Father's Name (BN)")
            add("Father's NID")
            add("Father's DOB")
            add("Mother's Name (EN)")
            add("Mother's Name (BN)")
            add("Mother's NID")
            add("Mother's DOB")
            add("Guardian Name")
            add("Guardian Relation")
            add("Stipend MFS Provider")
            add("Stipend MFS Account Holder NID")
            add("Stipend MFS Number")
            add("Phone Number")
            add("Messaging App")
            add("Village / Para")
            add("Ward")
            add("Union / Municipality")
            add("Upazila")
            add("District")
            add("Full Address")
            add("Cub Scout Pack")
            add("Interested Talents")
            add("Skilled Talents")
            add("Custom Talents")
            add("Weaknesses")
            add("Improvement Notes")
            add("Overview Comment")
            extraCustomCols.forEach { add(it.second) }
            add("Custom Values JSON")
            add("Notes JSON")
        }

        val rows = buildList<List<String>> {
            add(headers)
            ordered.forEach { s ->
                val cleanCustom = s.customValues.filterKeys { k -> !k.startsWith("__scholarship_") }
                val customValsJson = encodeFlatMapJson(cleanCustom)
                val cleanNotes = s.sectorNotes.filterKeys { k -> !k.startsWith("govt_") }
                val notesJson = encodeFlatMapJson(cleanNotes)

                add(
                    buildList {
                        add(s.uniqueStudentId)
                        add(s.academicYear.toString())
                        add(s.classLevel)
                        add(s.rollNumber)
                        add(s.studentNameEn)
                        add(s.studentNameBn)
                        add(s.customValues["cf_govt_shift"].orEmpty())
                        add(s.customValues["cf_govt_gender"].orEmpty())
                        add(s.customValues["cf_govt_religion"].orEmpty())
                        add(s.customValues["cf_govt_blood_group"].orEmpty())
                        add(s.dateOfBirth)
                        add(s.customValues["cf_govt_brn"].orEmpty())
                        add(s.customValues["cf_govt_uid"].orEmpty())
                        add(s.customValues["cf_govt_adm_reg"].orEmpty())
                        add(s.customValues["cf_govt_adm_year"].orEmpty())
                        add(s.customValues["cf_govt_disability"].orEmpty())
                        add(s.customValues["cf_govt_ethnic"].orEmpty())
                        add(s.fatherNameEn)
                        add(s.customValues["cf_govt_father_name_bn"].orEmpty())
                        add(s.customValues["cf_govt_father_nid"].orEmpty())
                        add(s.customValues["cf_govt_father_dob"].orEmpty())
                        add(s.motherNameEn)
                        add(s.customValues["cf_govt_mother_name_bn"].orEmpty())
                        add(s.customValues["cf_govt_mother_nid"].orEmpty())
                        add(s.customValues["cf_govt_mother_dob"].orEmpty())
                        add(s.customValues["cf_govt_guardian_name"].orEmpty())
                        add(s.customValues["cf_govt_guardian_relation"].orEmpty())
                        add(s.customValues["cf_govt_mfs_provider"].orEmpty())
                        add(s.customValues["cf_govt_mfs_nid_owner"].orEmpty())
                        add(s.customValues["cf_govt_mfs_number"].orEmpty())
                        add(s.guardianPhone)
                        add(s.resolvedMessagingPlatform())
                        add(s.customValues["cf_govt_village"].orEmpty())
                        add(s.customValues["cf_govt_ward"].orEmpty())
                        add(s.customValues["cf_govt_union"].orEmpty())
                        add(s.customValues["cf_govt_upazila"].orEmpty())
                        add(s.customValues["cf_govt_district"].orEmpty())
                        add(s.effectiveAddress())
                        add(s.customValues["cf_govt_cub_pack"].orEmpty())
                        add(s.interestedTalents().joinToString(", "))
                        add(s.skilledTalents().joinToString(", "))
                        add(s.customTalents().joinToString(", "))
                        add(s.customValues["cf_govt_weaknesses"].orEmpty())
                        add(s.customValues["cf_govt_improvement_notes"].orEmpty())
                        add(s.overviewComment())
                        extraCustomCols.forEach { (cfId, _) -> add(s.customValue(cfId)) }
                        add(if (cleanCustom.isEmpty()) "" else customValsJson)
                        add(if (cleanNotes.isEmpty()) "" else notesJson)
                    }
                )
            }
        }
        return packageXlsx(listOf(MOD_SHEET_PROFILES to rows))
    }

    fun buildModule2PhotoLinksXlsxBytes(students: List<StudentRecord>): ByteArray {
        val ordered = sortStudentsForExport(students)
        val headers = listOf(
            "Student ID",
            "Academic Year",
            "Class Name",
            "Roll No",
            "Student Name (EN)",
            "Student Name (BN)",
            "Google Drive File ID",
            "Drive Photo Folder ID",
            "Drive Account Email",
            "Direct Photo URL"
        )
        val rows = buildList<List<String>> {
            add(headers)
            ordered.forEach { s ->
                add(
                    listOf(
                        s.uniqueStudentId,
                        s.academicYear.toString(),
                        s.classLevel,
                        s.rollNumber,
                        s.studentNameEn,
                        s.studentNameBn,
                        s.drivePhotoFileId,
                        s.drivePhotoFolderId,
                        s.drivePhotoAccountEmail,
                        directDrivePhotoUrl(s.drivePhotoFileId)
                    )
                )
            }
        }
        return packageXlsx(listOf(MOD_SHEET_PHOTOS to rows))
    }

    fun buildModule3ExamsXlsxBytes(
        students: List<StudentRecord>,
        examConfigs: List<ExamTermConfig>
    ): ByteArray {
        val ordered = sortStudentsForExport(students)
        val yearClassGroups = ordered.groupBy { it.academicYear to it.classLevel }
        val normalizedExams = if (examConfigs.isNotEmpty()) {
            ExamDefaults.ensureThreeExams(examConfigs)
        } else {
            ExamDefaults.defaultThreeExams()
        }
        val t1 = buildTermMarksSheetRows(
            termIndex = 0,
            orderedStudents = ordered,
            yearClassGroups = yearClassGroups,
            normalizedExams = normalizedExams,
            columnAHeader = "Student ID",
            includePromotionAndJsonCols = false
        )
        val t2 = buildTermMarksSheetRows(
            termIndex = 1,
            orderedStudents = ordered,
            yearClassGroups = yearClassGroups,
            normalizedExams = normalizedExams,
            columnAHeader = "Student ID",
            includePromotionAndJsonCols = false
        )
        val t3 = buildTermMarksSheetRows(
            termIndex = 2,
            orderedStudents = ordered,
            yearClassGroups = yearClassGroups,
            normalizedExams = normalizedExams,
            columnAHeader = "Student ID",
            includePromotionAndJsonCols = true
        )
        return packageXlsx(
            sheets = listOf(
                MOD_SHEET_EXAMS_T1 to t1,
                MOD_SHEET_EXAMS_T2 to t2,
                MOD_SHEET_EXAMS_T3 to t3
            )
        )
    }

    fun buildModule4OfficeAttendanceXlsxBytes(
        students: List<StudentRecord>,
        attendanceLogs: List<AttendanceLog> = emptyList(),
        pinAccounts: List<PinAccountRecord> = emptyList(),
        routines: List<SchoolRoutineDoc> = emptyList(),
        lessonPlans: List<LessonPlanRecord> = emptyList(),
        holidays: List<DpeHolidayEntry> = emptyList(),
        teacherLeaves: List<TeacherLeaveProxyRecord> = emptyList(),
        parentNotices: List<ParentNotice> = emptyList(),
        schoolLifePhotos: List<SchoolLifePhotoRecord> = emptyList(),
        customPortals: List<CustomGovtPortal> = emptyList(),
        teachers: List<SchoolTeacherMember> = emptyList(),
        subjects: List<SubjectDefinition> = emptyList(),
        customFields: List<CustomFieldDef> = emptyList()
    ): ByteArray {
        val ordered = sortStudentsForExport(students)
        val attHeaders = listOf(
            "Student ID",
            "Academic Year",
            "Class Name",
            "Roll No",
            "Student Name (EN)",
            "Student Name (BN)",
            "Working Days",
            "Days Present",
            "Days Absent",
            "Attendance %",
            "Stipend Status",
            "Cub Scout Status",
            "Primary Scholarship Status",
            "Scholarship Override",
            "Scholarship Award",
            "Scholarship Merit Note"
        )
        val attRows = buildList<List<String>> {
            add(attHeaders)
            ordered.forEach { s ->
                val yr = s.academicYear.toInt()
                val stipendSub = if (GovtPortalHelper.isSubmitted(s, GovtPortalType.STIPEND, yr)) "Submitted" else ""
                val cubSub = if (GovtPortalHelper.isSubmitted(s, GovtPortalType.CUB_SCOUT, yr)) "Submitted" else ""
                val schSub = if (GovtPortalHelper.isSubmitted(s, GovtPortalType.PRIMARY_SCHOLARSHIP, yr)) "Submitted" else ""
                val overrideStr = when (s.scholarshipCandidateOverride(yr)) {
                    true -> "YES"
                    false -> "NO"
                    null -> ""
                }
                val absentDays = (s.totalSchoolDays - s.daysPresent).coerceAtLeast(0L)
                add(
                    listOf(
                        s.uniqueStudentId,
                        s.academicYear.toString(),
                        s.classLevel,
                        s.rollNumber,
                        s.studentNameEn,
                        s.studentNameBn,
                        s.totalSchoolDays.toString(),
                        s.daysPresent.toString(),
                        absentDays.toString(),
                        "${s.attendancePercentage()}%",
                        stipendSub,
                        cubSub,
                        schSub,
                        overrideStr,
                        s.scholarshipAwardStatus(yr),
                        s.scholarshipMeritNote(yr)
                    )
                )
            }
        }

        val setupRows = buildOfficeConfigRows(
            attendanceLogs = attendanceLogs,
            subjects = subjects,
            customFields = customFields,
            routines = routines,
            lessonPlans = lessonPlans,
            pinAccounts = pinAccounts,
            holidays = holidays,
            teacherLeaves = teacherLeaves,
            parentNotices = parentNotices,
            schoolLifePhotos = schoolLifePhotos,
            customPortals = customPortals,
            teachers = teachers
        )

        return packageXlsx(
            sheets = listOf(
                MOD_SHEET_OFFICE_ATTENDANCE to attRows,
                MOD_SHEET_OFFICE_SETUP to setupRows
            )
        )
    }

    private fun buildOfficeConfigRows(
        attendanceLogs: List<AttendanceLog>,
        subjects: List<SubjectDefinition>,
        customFields: List<CustomFieldDef>,
        routines: List<SchoolRoutineDoc>,
        lessonPlans: List<LessonPlanRecord>,
        pinAccounts: List<PinAccountRecord>,
        holidays: List<DpeHolidayEntry>,
        teacherLeaves: List<TeacherLeaveProxyRecord>,
        parentNotices: List<ParentNotice>,
        schoolLifePhotos: List<SchoolLifePhotoRecord>,
        customPortals: List<CustomGovtPortal> = emptyList(),
        teachers: List<SchoolTeacherMember> = emptyList()
    ): List<List<String>> = buildList {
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
            val statusesJson = encodeFlatMapJson(log.statuses)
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
                    runCatching { FullJsonBackupCodec.encodeDaysArray(r.days).toString() }.getOrDefault("")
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
                    runCatching { FullJsonBackupCodec.encodeLessonPlanJson(p).toString() }.getOrDefault("")
                )
            )
        }
        teachers.forEach { t ->
            add(
                listOf(
                    "TEACHER_MEMBER",
                    t.deviceId,
                    t.role,
                    t.name,
                    t.normalizedApprovalStatus(),
                    t.phoneNumber,
                    t.designation,
                    t.classTeacherOf,
                    t.ipemisId,
                    ""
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
                    runCatching { FullJsonBackupCodec.encodeHolidayJson(h).toString() }
                        .getOrElse {
                            encodeFlatMapJson(
                                mapOf(
                                    "id" to h.id,
                                    "schoolId" to h.schoolId,
                                    "titleBn" to h.titleBn,
                                    "titleEn" to h.titleEn,
                                    "startDate" to h.startDate,
                                    "endDate" to h.effectiveEndDate(),
                                    "category" to h.category,
                                    "createdByName" to h.createdByName
                                )
                            )
                        }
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
                    runCatching { FullJsonBackupCodec.encodeTeacherLeaveJson(lv).toString() }.getOrDefault("")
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
                    runCatching { FullJsonBackupCodec.encodeParentNoticeJson(n).toString() }.getOrDefault("")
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
                    runCatching { FullJsonBackupCodec.encodeSchoolLifePhotoJson(p).toString() }.getOrDefault("")
                )
            )
        }
        customPortals.forEach { portal ->
            add(
                listOf(
                    "CUSTOM_PORTAL",
                    portal.id,
                    "GOVT_PORTAL",
                    portal.name,
                    "ACTIVE",
                    CustomGovtPortal.sanitizePortalUrl(portal.url),
                    "",
                    "",
                    "",
                    runCatching { FullJsonBackupCodec.encodeCustomPortalJson(portal).toString() }
                        .getOrElse {
                            encodeFlatMapJson(
                                mapOf(
                                    "id" to portal.id,
                                    "name" to portal.name,
                                    "url" to CustomGovtPortal.sanitizePortalUrl(portal.url)
                                )
                            )
                        }
                )
            )
        }
    }

    private fun buildTermMarksSheetRows(
        termIndex: Int,
        orderedStudents: List<StudentRecord>,
        yearClassGroups: Map<Pair<Long, String>, List<StudentRecord>>,
        normalizedExams: List<ExamTermConfig>,
        columnAHeader: String = "Unique Student ID",
        includePromotionAndJsonCols: Boolean = false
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
            add(columnAHeader)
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
            if (includePromotionAndJsonCols) {
                add("Next Year Roll")
                add("Promotion Status")
                add("Exam Marks JSON")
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
                if (includePromotionAndJsonCols) {
                    add(s.nextYearRollNumber)
                    add(s.promotionStatus)
                    val examsJson = encodeFlatMapJson(s.examResults)
                    add(if (s.examResults.isEmpty()) "" else examsJson)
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
        return parseRawWorkbookFromBytes(
            bytes = bytes,
            defaultAcademicYear = defaultAcademicYear,
            existingSubjects = existingSubjects,
            existingCustomFields = existingCustomFields
        )
    }

    fun parseModularBackupFromUris(
        context: Context,
        uris: List<Uri>,
        defaultAcademicYear: Int,
        existingSubjects: List<SubjectDefinition>,
        existingCustomFields: List<CustomFieldDef>
    ): BackupParseResult {
        if (uris.isEmpty()) throw IllegalStateException("No files selected.")
        if (uris.size == 1) {
            return parseBackupFromUri(
                context = context,
                uri = uris.first(),
                defaultAcademicYear = defaultAcademicYear,
                existingSubjects = existingSubjects,
                existingCustomFields = existingCustomFields
            )
        }
        val parsedParts = uris.map { uri ->
            parseBackupFromUri(
                context = context,
                uri = uri,
                defaultAcademicYear = defaultAcademicYear,
                existingSubjects = existingSubjects,
                existingCustomFields = existingCustomFields
            )
        }
        return combineBackupParseResults(parsedParts)
    }

    fun combineBackupParseResults(parts: List<BackupParseResult>): BackupParseResult {
        require(parts.isNotEmpty()) { "No parsed backup parts to combine." }
        if (parts.size == 1) return parts.first()

        val combinedScopes = linkedSetOf<RestoreModuleScope>()
        parts.forEach { combinedScopes.addAll(it.restoreScopes) }

        val mergedStudents = mutableListOf<StudentRecord>()
        val idxByUid = mutableMapOf<String, Int>()
        val idxByMeta = mutableMapOf<String, Int>()

        parts.forEach { part ->
            val partScopes = part.restoreScopes
            part.students.forEach { stu ->
                val uidKey = stu.uniqueStudentId.trim().uppercase()
                val metaKey = "${stu.academicYear}|${stu.classLevel.lowercase()}|${stu.rollNumber.trim().lowercase()}|${stu.primaryName().trim().lowercase()}"
                val existingIdx = uidKey.takeIf { it.isNotBlank() }?.let { idxByUid[it] } ?: idxByMeta[metaKey]
                if (existingIdx == null) {
                    val newIdx = mergedStudents.size
                    mergedStudents += stu
                    if (uidKey.isNotBlank()) idxByUid[uidKey] = newIdx
                    idxByMeta[metaKey] = newIdx
                } else {
                    mergedStudents[existingIdx] = mergeStudentForRestore(
                        existing = mergedStudents[existingIdx],
                        incoming = stu,
                        scopes = partScopes
                    )
                }
            }
        }

        val labels = parts.flatMap { it.restoreScopes }
            .distinct()
            .joinToString(" + ") { it.labelEn }
            .ifBlank { "Multi-File Modular Restore" }

        return BackupParseResult(
            students = mergedStudents,
            subjectsToUpsert = parts.flatMap { it.subjectsToUpsert }.distinctBy { it.name.lowercase() + "|" + it.gradeScope.lowercase() },
            customFieldsToUpsert = parts.flatMap { it.customFieldsToUpsert }.distinctBy { it.category.lowercase() + "|" + it.label.lowercase() },
            formatLabel = labels,
            replaceMatchedExisting = parts.any { it.replaceMatchedExisting },
            restoreScopes = combinedScopes,
            attendanceLogsToUpsert = parts.flatMap { it.attendanceLogsToUpsert }.distinctBy { "${it.academicYear}|${it.classLevel}|${it.dateKey}" },
            routinesToUpsert = parts.flatMap { it.routinesToUpsert }.distinctBy { it.classLevel },
            lessonPlansToUpsert = parts.flatMap { it.lessonPlansToUpsert }.distinctBy { it.id.ifBlank { "${it.classLevel}|${it.dateText}|${it.lessonTitle}" } },
            holidaysToUpsert = parts.flatMap { it.holidaysToUpsert }.distinctBy { it.id },
            teacherLeavesToUpsert = parts.flatMap { it.teacherLeavesToUpsert }.distinctBy { it.id },
            parentNoticesToUpsert = parts.flatMap { it.parentNoticesToUpsert }.distinctBy { it.id },
            schoolLifePhotosToUpsert = parts.flatMap { it.schoolLifePhotosToUpsert }.distinctBy { it.id },
            customPortalsToUpsert = parts.flatMap { it.customPortalsToUpsert }.distinctBy { it.id.ifBlank { it.url } },
            pinAccountsPreviewCount = parts.sumOf { it.pinAccountsPreviewCount }
        )
    }

    fun mergeStudentForRestore(
        existing: StudentRecord,
        incoming: StudentRecord,
        scopes: Set<RestoreModuleScope>
    ): StudentRecord {
        if (RestoreModuleScope.FULL in scopes || scopes.isEmpty()) {
            val mergedCustom = existing.customValues.toMutableMap().apply {
                incoming.customValues.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
            }
            val mergedSubjects = existing.subjectValues.toMutableMap().apply {
                incoming.subjectValues.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
            }
            val mergedExams = existing.examResults.toMutableMap().apply {
                incoming.examResults.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
            }
            val mergedNotes = existing.sectorNotes.toMutableMap().apply {
                incoming.sectorNotes.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
            }
            val resolvedDriveId = incoming.drivePhotoFileId.ifBlank { existing.drivePhotoFileId }
            return existing.copy(
                uniqueStudentId = incoming.uniqueStudentId.ifBlank { existing.uniqueStudentId },
                studentNameEn = incoming.studentNameEn.ifBlank { existing.studentNameEn },
                studentNameBn = incoming.studentNameBn.ifBlank { existing.studentNameBn },
                fatherNameEn = incoming.fatherNameEn.ifBlank { existing.fatherNameEn },
                motherNameEn = incoming.motherNameEn.ifBlank { existing.motherNameEn },
                dateOfBirth = incoming.dateOfBirth.ifBlank { existing.dateOfBirth },
                guardianPhone = incoming.guardianPhone.ifBlank { existing.guardianPhone },
                guardianMessagingApp = incoming.guardianMessagingApp.ifBlank { existing.guardianMessagingApp },
                address = incoming.address.ifBlank { existing.address },
                rollNumber = incoming.rollNumber.ifBlank { existing.rollNumber },
                nextYearRollNumber = incoming.nextYearRollNumber.ifBlank { existing.nextYearRollNumber },
                classLevel = incoming.classLevel.ifBlank { existing.classLevel },
                academicYear = if (incoming.academicYear > 0L) incoming.academicYear else existing.academicYear,
                totalSchoolDays = if (incoming.totalSchoolDays > 0L) incoming.totalSchoolDays else existing.totalSchoolDays,
                daysPresent = if (incoming.daysPresent > 0L || incoming.totalSchoolDays > 0L) incoming.daysPresent else existing.daysPresent,
                promotionStatus = incoming.promotionStatus.ifBlank { existing.promotionStatus },
                drivePhotoFileId = resolvedDriveId,
                drivePhotoFolderId = incoming.drivePhotoFolderId.ifBlank { existing.drivePhotoFolderId },
                drivePhotoAccountEmail = incoming.drivePhotoAccountEmail.ifBlank { existing.drivePhotoAccountEmail },
                photoBase64 = if (resolvedDriveId.isNotBlank()) "" else existing.photoBase64,
                customValues = mergedCustom,
                subjectValues = mergedSubjects,
                examResults = mergedExams,
                sectorNotes = mergedNotes,
                lastUpdatedByName = incoming.lastUpdatedByName.ifBlank { existing.lastUpdatedByName }
            )
        }

        var result = existing.copy(
            uniqueStudentId = existing.uniqueStudentId.ifBlank { incoming.uniqueStudentId },
            lastUpdatedByName = incoming.lastUpdatedByName.ifBlank { existing.lastUpdatedByName }
        )

        if (RestoreModuleScope.PROFILES in scopes) {
            val nextCustom = result.customValues.toMutableMap()
            incoming.customValues.forEach { (k, v) ->
                if (v.isNotBlank() && !k.startsWith("__scholarship_")) {
                    nextCustom[k] = v
                }
            }
            val nextNotes = result.sectorNotes.toMutableMap()
            incoming.sectorNotes.forEach { (k, v) ->
                if (v.isNotBlank() && !k.startsWith("govt_")) {
                    nextNotes[k] = v
                }
            }
            result = result.copy(
                studentNameEn = incoming.studentNameEn.ifBlank { result.studentNameEn },
                studentNameBn = incoming.studentNameBn.ifBlank { result.studentNameBn },
                fatherNameEn = incoming.fatherNameEn.ifBlank { result.fatherNameEn },
                motherNameEn = incoming.motherNameEn.ifBlank { result.motherNameEn },
                dateOfBirth = incoming.dateOfBirth.ifBlank { result.dateOfBirth },
                guardianPhone = incoming.guardianPhone.ifBlank { result.guardianPhone },
                guardianMessagingApp = incoming.guardianMessagingApp.ifBlank { result.guardianMessagingApp },
                address = incoming.address.ifBlank { result.address },
                rollNumber = incoming.rollNumber.ifBlank { result.rollNumber },
                classLevel = incoming.classLevel.ifBlank { result.classLevel },
                academicYear = if (incoming.academicYear > 0L) incoming.academicYear else result.academicYear,
                customValues = nextCustom,
                sectorNotes = nextNotes
            )
        }

        if (RestoreModuleScope.PHOTO_LINKS in scopes) {
            val nextFileId = incoming.drivePhotoFileId.ifBlank { result.drivePhotoFileId }
            result = result.copy(
                drivePhotoFileId = nextFileId,
                drivePhotoFolderId = incoming.drivePhotoFolderId.ifBlank { result.drivePhotoFolderId },
                drivePhotoAccountEmail = incoming.drivePhotoAccountEmail.ifBlank { result.drivePhotoAccountEmail },
                photoBase64 = if (nextFileId.isNotBlank()) "" else result.photoBase64
            )
        }

        if (RestoreModuleScope.EXAM_MARKS in scopes) {
            val nextExams = result.examResults.toMutableMap()
            incoming.examResults.forEach { (k, v) ->
                if (v.isNotBlank()) nextExams[k] = v
            }
            val nextRoll = incoming.nextYearRollNumber.ifBlank { result.nextYearRollNumber }
            val nextPromo = if (incoming.promotionStatus.isNotBlank() &&
                (incoming.promotionStatus != "Studying" || result.promotionStatus.isBlank())
            ) {
                incoming.promotionStatus
            } else {
                result.promotionStatus
            }
            result = result.copy(
                examResults = nextExams,
                nextYearRollNumber = nextRoll,
                promotionStatus = nextPromo
            )
        }

        if (RestoreModuleScope.OFFICE_ATTENDANCE in scopes) {
            val nextCustom = result.customValues.toMutableMap()
            incoming.customValues.forEach { (k, v) ->
                if (k.startsWith("__scholarship_") && v.isNotBlank()) {
                    nextCustom[k] = v
                }
            }
            val nextNotes = result.sectorNotes.toMutableMap()
            incoming.sectorNotes.forEach { (k, v) ->
                if (k.startsWith("govt_") && v.isNotBlank()) {
                    nextNotes[k] = v
                }
            }
            result = result.copy(
                totalSchoolDays = if (incoming.totalSchoolDays > 0L) incoming.totalSchoolDays else result.totalSchoolDays,
                daysPresent = if (incoming.daysPresent > 0L || incoming.totalSchoolDays > 0L) incoming.daysPresent else result.daysPresent,
                customValues = nextCustom,
                sectorNotes = nextNotes
            )
        }

        return result
    }

    fun parseRawWorkbookFromBytes(
        bytes: ByteArray,
        defaultAcademicYear: Int,
        existingSubjects: List<SubjectDefinition>,
        existingCustomFields: List<CustomFieldDef>
    ): RawWorkbookPreview {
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

        val modProfilesSheet = rawSheets.firstOrNull { it.sheetName.equals(MOD_SHEET_PROFILES, ignoreCase = true) }
        val modPhotosSheet = rawSheets.firstOrNull { it.sheetName.equals(MOD_SHEET_PHOTOS, ignoreCase = true) }
        val modExamT1Sheet = rawSheets.firstOrNull { it.sheetName.equals(MOD_SHEET_EXAMS_T1, ignoreCase = true) }
        val modExamT2Sheet = rawSheets.firstOrNull { it.sheetName.equals(MOD_SHEET_EXAMS_T2, ignoreCase = true) }
        val modExamT3Sheet = rawSheets.firstOrNull { it.sheetName.equals(MOD_SHEET_EXAMS_T3, ignoreCase = true) }
        val modOfficeAttSheet = rawSheets.firstOrNull { it.sheetName.equals(MOD_SHEET_OFFICE_ATTENDANCE, ignoreCase = true) }
        val modOfficeSetupSheet = rawSheets.firstOrNull { it.sheetName.equals(MOD_SHEET_OFFICE_SETUP, ignoreCase = true) }

        val isModularWorkbook = modProfilesSheet != null ||
            modPhotosSheet != null ||
            modExamT1Sheet != null ||
            modExamT2Sheet != null ||
            modExamT3Sheet != null ||
            modOfficeAttSheet != null ||
            modOfficeSetupSheet != null

        if (isModularWorkbook) {
            val detectedScopes = linkedSetOf<RestoreModuleScope>()
            if (modProfilesSheet != null) detectedScopes += RestoreModuleScope.PROFILES
            if (modPhotosSheet != null) detectedScopes += RestoreModuleScope.PHOTO_LINKS
            if (modExamT1Sheet != null || modExamT2Sheet != null || modExamT3Sheet != null) {
                detectedScopes += RestoreModuleScope.EXAM_MARKS
            }
            if (modOfficeAttSheet != null || modOfficeSetupSheet != null) {
                detectedScopes += RestoreModuleScope.OFFICE_ATTENDANCE
            }
            val seedSheet = modProfilesSheet ?: modPhotosSheet ?: modOfficeAttSheet ?: modExamT3Sheet ?: modExamT1Sheet ?: modExamT2Sheet
            val termSheets = listOfNotNull(
                modExamT1Sheet?.let { "exam_1" to it.rows },
                modExamT2Sheet?.let { "exam_2" to it.rows },
                modExamT3Sheet?.let { ExamResultCalculator.FINAL_EXAM_ID to it.rows }
            )
            val modResult = runCatching {
                buildResultFromTables(
                    studentRows = seedSheet?.rows?.drop(seedSheet.suggestedHeaderRowIndex) ?: emptyList(),
                    subjectRows = emptyList(),
                    categoryRows = emptyList(),
                    defaultAcademicYear = defaultAcademicYear,
                    existingSubjects = existingSubjects,
                    existingCustomFields = existingCustomFields,
                    formatLabel = detectedScopes.joinToString(" + ") { it.labelEn },
                    unifiedConfigRows = modOfficeSetupSheet?.rows.orEmpty(),
                    termMarkSheets = termSheets,
                    restoreScopes = detectedScopes,
                    allowEmptyStudentsWhenConfigPresent = modOfficeSetupSheet != null
                )
            }.getOrNull()

            if (modResult != null) {
                return RawWorkbookPreview(
                    formatLabel = modResult.formatLabel,
                    sheets = rawSheets,
                    isNativeMySchoolBackup = true,
                    nativeBackupResult = modResult
                )
            }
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
        return low.contains("student id") ||
            low.contains("unique student id") ||
            low.contains("student name (en)") ||
            low.contains("exam marks json") ||
            low.contains("notes json")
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
        termMarkSheets: List<Pair<String, List<List<String>>>> = emptyList(),
        restoreScopes: Set<RestoreModuleScope> = setOf(RestoreModuleScope.FULL),
        allowEmptyStudentsWhenConfigPresent: Boolean = false
    ): BackupParseResult {
        if (studentRows.size < 2 && !(allowEmptyStudentsWhenConfigPresent && unifiedConfigRows.size >= 2)) {
            throw IllegalStateException("Backup spreadsheet contains no student data rows.")
        }

        // Demultiplex Sheet 5 ("5_Attendance_Config" / "4_Office_Setup_Backup") if present alongside or instead of legacy individual sheets
        val effectiveSubjectRows = subjectRows.toMutableList()
        val effectiveCategoryRows = categoryRows.toMutableList()
        val effectiveAttendanceRows = attendanceRows.toMutableList()
        val effectiveRoutineRows = routineRows.toMutableList()
        val effectiveLessonRows = lessonPlanRows.toMutableList()
        val parsedHolidaysFromConfig = mutableListOf<DpeHolidayEntry>()
        val parsedLeavesFromConfig = mutableListOf<TeacherLeaveProxyRecord>()
        val parsedNoticesFromConfig = mutableListOf<ParentNotice>()
        val parsedPhotosFromConfig = mutableListOf<SchoolLifePhotoRecord>()
        val parsedCustomPortalsFromConfig = mutableListOf<CustomGovtPortal>()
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
                    "CUSTOM_PORTAL" -> {
                        val payload = r.getOrNull(9)?.trim().orEmpty()
                        val decoded = if (payload.startsWith("{")) {
                            runCatching { FullJsonBackupCodec.decodeCustomPortalJson(JSONObject(payload)) }.getOrNull()
                        } else null
                        if (decoded != null) {
                            parsedCustomPortalsFromConfig += decoded
                        } else {
                            val portalName = r.getOrNull(3)?.trim().orEmpty()
                            val portalUrl = CustomGovtPortal.sanitizePortalUrl(r.getOrNull(5)?.trim().orEmpty())
                            if (portalName.isNotBlank() && portalUrl.isNotBlank()) {
                                parsedCustomPortalsFromConfig += CustomGovtPortal(
                                    id = r.getOrNull(1)?.trim()?.ifBlank { generateShortId("portal") } ?: generateShortId("portal"),
                                    name = portalName.take(80),
                                    url = portalUrl.take(500)
                                )
                            }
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

        val parsedStudents = if (studentRows.size >= 2) {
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

            val uniqueIdCol = findCol("student id", "unique student id")
            val yearCol = findCol("academic year", "year")
            val classCol = findCol("class name", "class level", "class")
            val rollCol = findCol("roll no", "roll number", "roll")
            val nextRollCol = findCol("next year roll")
            val sectionCol = findCol("section")
            val shiftCol = findCol("shift")
            val nameEnCol = findCol("student name (en)", "student name", "full name", "name")
            val nameBnCol = findCol("student name (bn)", "bangla")
            val genderCol = findCol("gender")
            val brnCol = findCol("birth reg (brn)", "brn")
            val uidCol = findCol("crvs / ipemis uid", "crvs uid", "ipemis uid")
            val admRegCol = findCol("admission reg no", "admission reg")
            val admYearCol = findCol("admission year")
            val disabilityCol = findCol("disability")
            val ethnicCol = findCol("ethnic identity", "ethnic")
            val fatherCol = findCol("father's name (en)", "father's name", "father name", "father")
            val fatherBnCol = findCol("father's name (bn)")
            val fatherNidCol = findCol("father's nid", "father nid")
            val fatherDobCol = findCol("father's dob")
            val motherCol = findCol("mother's name (en)", "mother's name", "mother name", "mother")
            val motherBnCol = findCol("mother's name (bn)")
            val motherNidCol = findCol("mother's nid", "mother nid")
            val motherDobCol = findCol("mother's dob")
            val guardianNameCol = findCol("guardian name")
            val guardianRelCol = findCol("guardian relation")
            val dobCol = findCol("date of birth", "dob")
            val phoneCol = findCol("phone number", "guardian phone", "phone", "mobile")
            val msgAppCol = findCol("messaging app")
            val mfsNumCol = findCol("stipend mfs number")
            val mfsProvCol = findCol("stipend mfs provider")
            val mfsOwnerCol = findCol("stipend mfs account holder nid", "mfs nid owner")
            val religionCol = findCol("religion")
            val bloodCol = findCol("blood group")
            val villageCol = findCol("village / para", "village")
            val wardCol = findCol("ward")
            val unionCol = findCol("union / municipality", "union")
            val upazilaCol = findCol("upazila")
            val districtCol = findCol("district")
            val cubCol = findCol("cub scout pack", "cub pack")
            val addressCol = findCol("full address", "address")
            val workingDaysCol = findCol("working days", "total days")
            val presentDaysCol = findCol("days present", "present days")
            val promoCol = findCol("promotion")
            val overviewCol = findCol("overview comment")
            val weaknessesCol = findCol("weaknesses")
            val improvementCol = findCol("improvement notes")
            val stipendStatusCol = findCol("stipend status")
            val cubStatusCol = findCol("cub scout status")
            val scholarshipStatusCol = findCol("primary scholarship status")
            val scholarshipOverrideCol = findCol("scholarship override")
            val scholarshipAwardCol = findCol("scholarship award")
            val scholarshipNoteCol = findCol("scholarship merit note")
            val examsJsonCol = findCol("exam marks json")
            val subjectJsonCol = findCol("subject values json")
            val customJsonCol = findCol("custom values json")
            val notesJsonCol = findCol("notes json")
            val notesTextCol = findCol("field comments")
            val driveFileCol = findCol("google drive file id", "drive photo file id")
            val driveFolderCol = findCol("drive photo folder id")
            val driveEmailCol = findCol("drive account email", "drive photo email")
            val directPhotoUrlCol = findCol("direct photo url")
            val photoCol = findCol("photo base64", "photobase64")

            val fixedColIndices = setOf(
                uniqueIdCol, yearCol, classCol, rollCol, nextRollCol, sectionCol, shiftCol, nameEnCol, nameBnCol,
                genderCol, brnCol, uidCol, admRegCol, admYearCol, disabilityCol, ethnicCol,
                fatherCol, fatherBnCol, fatherNidCol, fatherDobCol,
                motherCol, motherBnCol, motherNidCol, motherDobCol,
                guardianNameCol, guardianRelCol, dobCol,
                phoneCol, msgAppCol, mfsNumCol, mfsProvCol, mfsOwnerCol,
                religionCol, bloodCol, villageCol, wardCol, unionCol, upazilaCol, districtCol,
                cubCol, addressCol, workingDaysCol, presentDaysCol, promoCol, overviewCol,
                weaknessesCol, improvementCol, stipendStatusCol, cubStatusCol,
                scholarshipStatusCol, scholarshipOverrideCol, scholarshipAwardCol, scholarshipNoteCol,
                examsJsonCol, subjectJsonCol, customJsonCol, notesJsonCol, notesTextCol,
                driveFileCol, driveFolderCol, driveEmailCol, directPhotoUrlCol, photoCol,
                findCol("days absent"), findCol("attendance %"), findCol("overall performance %"),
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

            studentRows.drop(1).mapNotNull { row ->
                fun cell(colIdx: Int): String = if (colIdx >= 0) row.getOrNull(colIdx)?.trim().orEmpty() else ""

                val rawUid = cell(uniqueIdCol).take(32)
                val nameEn = cell(nameEnCol)
                val nameBn = cell(nameBnCol)
                if (nameEn.isBlank() && nameBn.isBlank() && rawUid.isBlank()) return@mapNotNull null

                val rawClass = cell(classCol).ifBlank { "Class 1" }
                val resolvedClass = ClassLevels.ALL.firstOrNull { it.equals(rawClass, ignoreCase = true) } ?: rawClass
                val roll = cell(rollCol).ifBlank { "1" }
                val year = cell(yearCol).toLongOrNull()?.coerceIn(2020L, 2050L) ?: defaultAcademicYear.toLong()

                val subVals = mutableMapOf<String, String>()
                val rawSubJson = cell(subjectJsonCol)
                if (rawSubJson.startsWith("{")) {
                    decodeFlatMapJson(rawSubJson).forEach { (k, v) ->
                        if (v.isNotBlank()) subVals[k] = v.take(200)
                    }
                }

                val cfVals = mutableMapOf<String, String>()
                val rawCfJson = cell(customJsonCol)
                if (rawCfJson.startsWith("{")) {
                    decodeFlatMapJson(rawCfJson).forEach { (k, v) ->
                        if (v.isNotBlank()) cfVals[k] = v.take(300)
                    }
                }

                // Apply explicit Govt / profile columns cleanly if present
                cell(shiftCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_shift", it.take(60)) }
                cell(genderCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_gender", it.take(40)) }
                cell(brnCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_brn", cleanSpreadsheetNumericCell(it).take(30)) }
                cell(uidCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_uid", cleanSpreadsheetNumericCell(it).take(40)) }
                cell(admRegCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_adm_reg", cleanSpreadsheetNumericCell(it).take(40)) }
                cell(admYearCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_adm_year", cleanSpreadsheetNumericCell(it).take(16)) }
                cell(disabilityCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_disability", it.take(60)) }
                cell(ethnicCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_ethnic", it.take(60)) }
                cell(fatherBnCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_father_name_bn", it.take(120)) }
                cell(fatherNidCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_father_nid", cleanSpreadsheetNumericCell(it).take(30)) }
                cell(fatherDobCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_father_dob", it.take(30)) }
                cell(motherBnCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_mother_name_bn", it.take(120)) }
                cell(motherNidCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_mother_nid", cleanSpreadsheetNumericCell(it).take(30)) }
                cell(motherDobCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_mother_dob", it.take(30)) }
                cell(guardianNameCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_guardian_name", it.take(120)) }
                cell(guardianRelCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_guardian_relation", it.take(60)) }
                cell(mfsNumCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_mfs_number", normalizePhoneOnImport(it).take(30)) }
                cell(mfsProvCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_mfs_provider", it.take(40)) }
                cell(mfsOwnerCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_mfs_nid_owner", it.take(60)) }
                cell(religionCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_religion", it.take(40)) }
                cell(bloodCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_blood_group", it.take(20)) }
                cell(villageCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_village", it.take(100)) }
                cell(wardCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_ward", it.take(40)) }
                cell(unionCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_union", it.take(100)) }
                cell(upazilaCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_upazila", it.take(100)) }
                cell(districtCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_district", it.take(100)) }
                cell(cubCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_cub_pack", it.take(40)) }
                cell(weaknessesCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_weaknesses", it.take(300)) }
                cell(improvementCol).takeIf { it.isNotBlank() }?.let { cfVals.putIfAbsent("cf_govt_improvement_notes", it.take(300)) }

                val yrInt = year.toInt()
                cell(scholarshipOverrideCol).trim().uppercase().takeIf { it == "YES" || it == "NO" }?.let {
                    cfVals[StudentRecord.scholarshipCandidateKey(yrInt)] = it
                }
                cell(scholarshipAwardCol).trim().takeIf { it.isNotBlank() }?.let {
                    cfVals[StudentRecord.scholarshipAwardKey(yrInt)] = it.uppercase().take(40)
                }
                cell(scholarshipNoteCol).trim().takeIf { it.isNotBlank() }?.let {
                    cfVals[StudentRecord.scholarshipNoteKey(yrInt)] = it.take(300)
                }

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
                    decodeFlatMapJson(rawNotesJson).forEach { (k, v) ->
                        if (v.isNotBlank()) notes[k] = v.take(300)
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
                if (cell(stipendStatusCol).equals("Submitted", ignoreCase = true)) {
                    notes[GovtPortalHelper.submissionNoteKey(GovtPortalType.STIPEND, yrInt)] = "Submitted"
                }
                if (cell(cubStatusCol).equals("Submitted", ignoreCase = true)) {
                    notes[GovtPortalHelper.submissionNoteKey(GovtPortalType.CUB_SCOUT, yrInt)] = "Submitted"
                }
                if (cell(scholarshipStatusCol).equals("Submitted", ignoreCase = true)) {
                    notes[GovtPortalHelper.submissionNoteKey(GovtPortalType.PRIMARY_SCHOLARSHIP, yrInt)] = "Submitted"
                }

                val examResults = mutableMapOf<String, String>()
                val rawExamsJson = cell(examsJsonCol)
                if (rawExamsJson.startsWith("{")) {
                    decodeFlatMapJson(rawExamsJson).forEach { (k, v) ->
                        if (v.isNotBlank()) examResults[k] = v.take(20)
                    }
                }

                val overviewNote = cell(overviewCol).trim().take(300)
                if (overviewNote.isNotBlank()) {
                    notes[StudentRecord.OVERVIEW_COMMENT_KEY] = overviewNote
                }

                val parsedDriveId = cell(driveFileCol).ifBlank {
                    extractDriveFileIdFromUrl(cell(directPhotoUrlCol))
                }.take(128)
                val rawPhotoB64 = cell(photoCol).let { if (it.startsWith("data:", ignoreCase = true)) "" else it }.take(140000)

                StudentRecord(
                    uniqueStudentId = rawUid,
                    studentNameEn = nameEn.take(120),
                    studentNameBn = nameBn.take(120),
                    fatherNameEn = cell(fatherCol).take(120),
                    motherNameEn = cell(motherCol).take(120),
                    dateOfBirth = cell(dobCol).take(30),
                    guardianPhone = normalizePhoneOnImport(cell(phoneCol)).take(30),
                    guardianMessagingApp = cell(msgAppCol).ifBlank { "WHATSAPP" }.take(24),
                    address = cell(addressCol).take(250),
                    photoBase64 = if (parsedDriveId.isNotBlank()) "" else rawPhotoB64,
                    drivePhotoFileId = parsedDriveId,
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
        } else {
            emptyList()
        }

        if (parsedStudents.isEmpty() && !(allowEmptyStudentsWhenConfigPresent && unifiedConfigRows.size >= 2)) {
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
                val statuses = decodeFlatMapJson(r.getOrNull(5).orEmpty())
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
            restoreScopes = restoreScopes,
            attendanceLogsToUpsert = parsedAttendance,
            routinesToUpsert = parsedRoutines,
            lessonPlansToUpsert = parsedLessonPlans,
            holidaysToUpsert = parsedHolidaysFromConfig,
            teacherLeavesToUpsert = parsedLeavesFromConfig,
            parentNoticesToUpsert = parsedNoticesFromConfig,
            schoolLifePhotosToUpsert = parsedPhotosFromConfig,
            customPortalsToUpsert = parsedCustomPortalsFromConfig,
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
            val uidCol = lowHdr.indexOfFirst { it == "student id" || it.contains("unique student id") }
            val yrCol = lowHdr.indexOfFirst { it.contains("academic year") }
            val clsCol = lowHdr.indexOfFirst { it.contains("class name") }
            val rollCol = lowHdr.indexOfFirst { it.contains("roll no") }
            val nameEnCol = lowHdr.indexOfFirst { it.contains("student name (en)") }
            val nameBnCol = lowHdr.indexOfFirst { it.contains("student name (bn)") }
            val nextRollCol = lowHdr.indexOfFirst { it == "next year roll" }
            val promoCol = lowHdr.indexOfFirst { it == "promotion status" }
            val examsJsonCol = lowHdr.indexOfFirst { it == "exam marks json" }

            val markCols = hdr.mapIndexedNotNull { colIdx, label ->
                val m = colPattern.find(label) ?: return@mapIndexedNotNull null
                val subId = m.groupValues[1].trim()
                val kind = m.groupValues[3].trim().uppercase()
                if (subId.isBlank()) null else Triple(colIdx, subId, kind)
            }
            if (markCols.isEmpty() && examsJsonCol < 0 && nextRollCol < 0 && promoCol < 0) return@forEach

            rows.drop(1).forEach { r ->
                val uid = if (uidCol >= 0) r.getOrNull(uidCol)?.trim().orEmpty() else ""
                val yr = (if (yrCol >= 0) r.getOrNull(yrCol)?.trim()?.toLongOrNull() else null) ?: defaultAcademicYear.toLong()
                val cls = if (clsCol >= 0) r.getOrNull(clsCol)?.trim().orEmpty() else ""
                val roll = if (rollCol >= 0) r.getOrNull(rollCol)?.trim().orEmpty() else ""
                val nEn = if (nameEnCol >= 0) r.getOrNull(nameEnCol)?.trim().orEmpty() else ""
                val nBn = if (nameBnCol >= 0) r.getOrNull(nameBnCol)?.trim().orEmpty() else ""
                val metaKey = "$yr|${cls.lowercase()}|${roll.lowercase()}|${nEn.ifBlank { nBn }.lowercase()}"

                val targetIdx = uid.takeIf { it.isNotBlank() }?.let { byUniqueId[it] } ?: byMeta[metaKey] ?: return@forEach
                val st = working[targetIdx]
                val nextExams = st.examResults.toMutableMap()
                var changed = false

                val rawJson = if (examsJsonCol >= 0) r.getOrNull(examsJsonCol)?.trim().orEmpty() else ""
                if (rawJson.startsWith("{")) {
                    decodeFlatMapJson(rawJson).forEach { (k, v) ->
                        if (v.isNotBlank() && nextExams[k].isNullOrBlank()) {
                            nextExams[k] = v.take(20)
                            changed = true
                        }
                    }
                }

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
                val nextRollVal = if (nextRollCol >= 0) r.getOrNull(nextRollCol)?.trim().orEmpty() else ""
                val promoVal = if (promoCol >= 0) r.getOrNull(promoCol)?.trim().orEmpty() else ""
                if (changed || nextRollVal.isNotBlank() || promoVal.isNotBlank()) {
                    working[targetIdx] = st.copy(
                        examResults = nextExams,
                        nextYearRollNumber = nextRollVal.ifBlank { st.nextYearRollNumber },
                        promotionStatus = promoVal.ifBlank { st.promotionStatus }
                    )
                }
            }
        }
        return working
    }

    // ─────────────────────────── XML & CSV HELPERS ───────────────────────────

    private fun parseWithSax(xml: String, handler: DefaultHandler) {
        val factory = SAXParserFactory.newInstance().apply {
            isNamespaceAware = true
        }
        factory.newSAXParser().parse(InputSource(StringReader(xml)), handler)
    }

    private fun saxTagName(localName: String?, qName: String?): String =
        localName?.takeIf { it.isNotBlank() } ?: qName.orEmpty()

    private fun parseWorkbookRels(relsXml: String?): Map<String, String> {
        if (relsXml.isNullOrBlank()) return emptyMap()
        val map = mutableMapOf<String, String>()
        try {
            parseWithSax(relsXml, object : DefaultHandler() {
                override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
                    val tag = saxTagName(localName, qName)
                    if (tag.endsWith("Relationship") && attributes != null) {
                        val id = attributes.getValue("Id").orEmpty()
                        val target = attributes.getValue("Target").orEmpty().trimStart('/')
                        if (id.isNotBlank() && target.isNotBlank()) {
                            map[id] = if (target.startsWith("xl/")) target else "xl/$target"
                        }
                    }
                }
            })
        } catch (_: Exception) {
        }
        return map
    }

    private fun parseWorkbookSheetRefs(workbookXml: String?): List<Triple<String, String, Int>> {
        if (workbookXml.isNullOrBlank()) return emptyList()
        val result = mutableListOf<Triple<String, String, Int>>()
        try {
            var idx = 1
            parseWithSax(workbookXml, object : DefaultHandler() {
                override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
                    val tag = saxTagName(localName, qName)
                    if ((tag == "sheet" || tag.endsWith(":sheet")) && attributes != null) {
                        val name = attributes.getValue("name").orEmpty()
                        val sheetId = attributes.getValue("sheetId")?.toIntOrNull() ?: idx
                        var rId = ""
                        for (i in 0 until attributes.length) {
                            val aLocal = attributes.getLocalName(i).orEmpty()
                            val aQName = attributes.getQName(i).orEmpty()
                            if (aLocal == "id" || aQName == "id" || aQName == "r:id" || aQName.endsWith(":id")) {
                                rId = attributes.getValue(i).orEmpty()
                            }
                        }
                        result += Triple(name.ifBlank { "Sheet$sheetId" }, rId, sheetId)
                        idx++
                    }
                }
            })
        } catch (_: Exception) {
        }
        return result
    }

    private fun parseSharedStrings(xml: String): List<String> {
        val list = mutableListOf<String>()
        try {
            var insideSi = false
            var insideT = false
            val current = StringBuilder()
            parseWithSax(xml, object : DefaultHandler() {
                override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
                    when (saxTagName(localName, qName)) {
                        "si" -> {
                            insideSi = true
                            current.setLength(0)
                        }
                        "t" -> if (insideSi) insideT = true
                    }
                }

                override fun characters(ch: CharArray?, start: Int, length: Int) {
                    if (insideSi && insideT && ch != null && length > 0) {
                        current.append(ch, start, length)
                    }
                }

                override fun endElement(uri: String?, localName: String?, qName: String?) {
                    when (saxTagName(localName, qName)) {
                        "t" -> insideT = false
                        "si" -> {
                            list.add(current.toString())
                            insideSi = false
                            insideT = false
                        }
                    }
                }
            })
        } catch (_: Exception) {
        }
        return list
    }

    private fun parseWorksheetXml(xml: String, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        try {
            var currentRow = mutableListOf<String>()
            var currentCellIdx = -1
            var currentType = ""
            val currentVal = StringBuilder()
            var inCell = false
            var inValOrT = false

            parseWithSax(xml, object : DefaultHandler() {
                override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
                    when (saxTagName(localName, qName)) {
                        "row" -> currentRow = mutableListOf()
                        "c" -> {
                            inCell = true
                            inValOrT = false
                            val ref = attributes?.getValue("r").orEmpty()
                            currentCellIdx = if (ref.isNotBlank()) colRefToIndex(ref) else currentRow.size
                            currentType = attributes?.getValue("t").orEmpty()
                            currentVal.setLength(0)
                        }
                        "v", "t" -> if (inCell) inValOrT = true
                    }
                }

                override fun characters(ch: CharArray?, start: Int, length: Int) {
                    if (inCell && inValOrT && ch != null && length > 0) {
                        currentVal.append(ch, start, length)
                    }
                }

                override fun endElement(uri: String?, localName: String?, qName: String?) {
                    when (saxTagName(localName, qName)) {
                        "v", "t" -> inValOrT = false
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
                            inValOrT = false
                        }
                        "row" -> {
                            if (currentRow.any { it.isNotBlank() }) {
                                rows.add(currentRow)
                            }
                        }
                    }
                }
            })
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

    private fun encodeFlatMapJson(map: Map<String, String>): String {
        val nonBlank = map.entries.filter { it.value.isNotBlank() }
        if (nonBlank.isEmpty()) return "{}"
        return buildString {
            append('{')
            nonBlank.forEachIndexed { idx, (k, v) ->
                if (idx > 0) append(',')
                append('"').append(escapeJsonString(k)).append("\":\"")
                append(escapeJsonString(v)).append('"')
            }
            append('}')
        }
    }

    private fun escapeJsonString(raw: String): String = buildString(raw.length) {
        raw.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\b' -> append("\\b")
                '\u000c' -> append("\\f")
                else -> if (ch.code < 0x20) {
                    append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    append(ch)
                }
            }
        }
    }

    private fun decodeFlatMapJson(raw: String): Map<String, String> {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) return emptyMap()
        val out = linkedMapOf<String, String>()
        var i = 1
        val n = trimmed.length

        fun skipWs() {
            while (i < n && trimmed[i].isWhitespace()) i++
        }

        fun readJsonString(): String? {
            skipWs()
            if (i >= n || trimmed[i] != '"') return null
            i++
            val sb = StringBuilder()
            while (i < n) {
                val ch = trimmed[i++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= n) return null
                        when (val esc = trimmed[i++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000c')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (i + 4 <= n) {
                                    val hex = trimmed.substring(i, i + 4)
                                    hex.toIntOrNull(16)?.let { sb.append(it.toChar()) }
                                    i += 4
                                }
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            return null
        }

        skipWs()
        while (i < n && trimmed[i] != '}') {
            val key = readJsonString() ?: break
            skipWs()
            if (i >= n || trimmed[i] != ':') break
            i++
            skipWs()
            if (i < n && trimmed[i] == '"') {
                val value = readJsonString() ?: break
                out[key] = value.trim()
            } else {
                val start = i
                var depth = 0
                var inQuote = false
                while (i < n) {
                    val ch = trimmed[i]
                    if (inQuote) {
                        if (ch == '\\') i++ else if (ch == '"') inQuote = false
                    } else {
                        when (ch) {
                            '"' -> inQuote = true
                            '{', '[' -> depth++
                            '}', ']' -> if (depth == 0) break else depth--
                            ',' -> if (depth == 0) break
                        }
                    }
                    i++
                }
                val token = trimmed.substring(start, i).trim()
                if (token != "null" && !token.startsWith("{") && !token.startsWith("[")) {
                    out[key] = token
                }
            }
            skipWs()
            if (i < n && trimmed[i] == ',') i++
            skipWs()
        }
        return out
    }

    private fun xmlEscape(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
