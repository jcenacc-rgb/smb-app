package com.example.export

import com.example.data.model.AttendanceLog
import com.example.data.model.ClassLevels
import com.example.data.model.CustomFieldDef
import com.example.data.model.CustomFieldTypes
import com.example.data.model.CustomGovtPortal
import com.example.data.model.DayRoutine
import com.example.data.model.DpeHolidayEntry
import com.example.data.model.GradeScopes
import com.example.data.model.HolidayCalendarEvaluator
import com.example.data.model.LeaveTypes
import com.example.data.model.LessonPlanRecord
import com.example.data.model.LessonPlanStage
import com.example.data.model.ParentNotice
import com.example.data.model.PinAccountRecord
import com.example.data.model.RoutinePeriodSlot
import com.example.data.model.SchoolLifePhotoRecord
import com.example.data.model.SchoolRoutineDoc
import com.example.data.model.SmartRoutineDefaults
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.data.model.SubjectFieldDef
import com.example.data.model.TeacherLeaveProxyRecord
import com.example.data.model.generateShortId
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lossless full-school JSON snapshot encoder and decoder.
 * Never exports PIN hashes or vault secrets (only safe account roster metadata).
 */
object FullJsonBackupCodec {

    fun encodeFullBackup(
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
    ): ByteArray {
        val root = JSONObject().apply {
            put("format", "MYSCHOOL_FULL_JSON_V3")
            put("schoolId", schoolId)
            put("exportedAtMs", System.currentTimeMillis())

            put("students", JSONArray().apply {
                students.forEach { s -> put(encodeStudentJson(s)) }
            })

            put("subjects", JSONArray().apply {
                subjects.forEach { sub ->
                    put(JSONObject().apply {
                        put("id", sub.id)
                        put("name", sub.name)
                        put("gradeScope", sub.gradeScope)
                        put("fields", JSONArray().apply {
                            sub.fields.forEach { f ->
                                put(JSONObject().apply {
                                    put("fieldId", f.fieldId)
                                    put("label", f.label)
                                    put("fieldType", f.fieldType)
                                    put("maxMarks", f.maxMarks)
                                })
                            }
                        })
                    })
                }
            })

            put("customFields", JSONArray().apply {
                customFields.forEach { cf ->
                    put(JSONObject().apply {
                        put("id", cf.id)
                        put("category", cf.category)
                        put("label", cf.label)
                        put("fieldType", cf.fieldType)
                        put("resetsYearly", cf.resetsYearly)
                    })
                }
            })

            put("attendanceLogs", JSONArray().apply {
                attendanceLogs.forEach { log ->
                    put(JSONObject().apply {
                        put("id", log.id)
                        put("academicYear", log.academicYear)
                        put("classLevel", log.classLevel)
                        put("dateKey", log.dateKey)
                        put("monthKey", log.monthKey)
                        put("markedByName", log.markedByName)
                        put("statuses", JSONObject().apply {
                            log.statuses.forEach { (k, v) -> put(k, v) }
                        })
                    })
                }
            })

            put("pinAccounts", JSONArray().apply {
                pinAccounts.forEach { acc ->
                    put(JSONObject().apply {
                        put("id", acc.id)
                        put("role", acc.normalizedRole())
                        put("fullName", acc.fullName)
                        put("phoneNumber", acc.phoneNumber)
                        put("approvalStatus", acc.normalizedStatus())
                        put("requestType", acc.normalizedRequestType())
                        put("childClass", acc.childClass)
                        put("childRoll", acc.childRoll)
                        put("childPreview", acc.childPreview)
                    })
                }
            })

            put("routines", JSONArray().apply {
                routines.forEach { r -> put(encodeRoutineJson(r)) }
            })

            put("lessonPlans", JSONArray().apply {
                lessonPlans.forEach { p -> put(encodeLessonPlanJson(p)) }
            })

            put("holidays", JSONArray().apply {
                holidays.forEach { h -> put(encodeHolidayJson(h)) }
            })

            put("teacherLeaves", JSONArray().apply {
                teacherLeaves.forEach { lv -> put(encodeTeacherLeaveJson(lv)) }
            })

            put("parentNotices", JSONArray().apply {
                parentNotices.forEach { n -> put(encodeParentNoticeJson(n)) }
            })

            put("schoolLifePhotos", JSONArray().apply {
                schoolLifePhotos.forEach { p -> put(encodeSchoolLifePhotoJson(p)) }
            })
        }
        return root.toString(2).toByteArray(Charsets.UTF_8)
    }

    fun decodeFullBackup(
        rawJsonText: String,
        defaultAcademicYear: Int,
        existingSubjects: List<SubjectDefinition>,
        existingCustomFields: List<CustomFieldDef>
    ): BackupParseResult {
        val root = JSONObject(rawJsonText.trim().removePrefix("\uFEFF"))

        val parsedSubjects = mutableListOf<SubjectDefinition>()
        val existingSubjectKeys = existingSubjects.map { "${it.name.lowercase()}|${it.gradeScope.lowercase()}" }.toMutableSet()
        root.optJSONArray("subjects")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isBlank()) continue
                val scope = obj.optString("gradeScope", GradeScopes.ALL_CLASSES).ifBlank { GradeScopes.ALL_CLASSES }
                val key = "${name.lowercase()}|${scope.lowercase()}"
                if (key !in existingSubjectKeys) {
                    val fieldsArr = obj.optJSONArray("fields")
                    val fields = buildList {
                        if (fieldsArr != null) {
                            for (j in 0 until fieldsArr.length()) {
                                val fObj = fieldsArr.optJSONObject(j) ?: continue
                                val lbl = fObj.optString("label", "").trim()
                                if (lbl.isNotBlank()) {
                                    add(
                                        SubjectFieldDef(
                                            fieldId = fObj.optString("fieldId", "").ifBlank { generateShortId("sf") },
                                            label = lbl,
                                            fieldType = fObj.optString("fieldType", CustomFieldTypes.NUMBER)
                                                .takeIf { it in CustomFieldTypes.SUBJECT_TYPES } ?: CustomFieldTypes.NUMBER,
                                            maxMarks = fObj.optLong("maxMarks", 100L).coerceIn(1L, 1000L)
                                        )
                                    )
                                }
                            }
                        }
                    }
                    parsedSubjects += SubjectDefinition(
                        id = obj.optString("id", "").ifBlank { generateShortId("sub") },
                        name = name,
                        gradeScope = scope,
                        fields = fields
                    )
                    existingSubjectKeys += key
                }
            }
        }

        val parsedCustomFields = mutableListOf<CustomFieldDef>()
        val existingCfKeys = existingCustomFields.map { "${it.category.lowercase()}|${it.label.lowercase()}" }.toMutableSet()
        root.optJSONArray("customFields")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val cat = obj.optString("category", "General").ifBlank { "General" }
                val lbl = obj.optString("label", "").trim()
                if (lbl.isBlank()) continue
                val key = "${cat.lowercase()}|${lbl.lowercase()}"
                if (key !in existingCfKeys) {
                    parsedCustomFields += CustomFieldDef(
                        id = obj.optString("id", "").ifBlank { generateShortId("cf") },
                        category = cat,
                        label = lbl,
                        fieldType = obj.optString("fieldType", CustomFieldTypes.TEXT)
                            .takeIf { it in CustomFieldTypes.ALL } ?: CustomFieldTypes.TEXT,
                        resetsYearly = obj.optBoolean("resetsYearly", false)
                    )
                    existingCfKeys += key
                }
            }
        }

        val parsedStudents = mutableListOf<StudentRecord>()
        root.optJSONArray("students")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val stu = decodeStudentJson(obj, defaultAcademicYear) ?: continue
                parsedStudents += stu
            }
        }

        val parsedAttendance = mutableListOf<AttendanceLog>()
        root.optJSONArray("attendanceLogs")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val year = obj.optLong("academicYear", defaultAcademicYear.toLong()).coerceIn(2020L, 2050L)
                val cls = obj.optString("classLevel", "Class 1").ifBlank { "Class 1" }
                val dateKey = obj.optString("dateKey", "").trim()
                if (dateKey.isBlank()) continue
                val statuses = jsonToStringMap(obj.optJSONObject("statuses"))
                parsedAttendance += AttendanceLog(
                    id = obj.optString("id", "").ifBlank { AttendanceLog.buildDocId(year.toInt(), cls, dateKey) },
                    academicYear = year,
                    classLevel = cls,
                    dateKey = dateKey,
                    monthKey = obj.optString("monthKey", dateKey.take(7)).ifBlank { dateKey.take(7) },
                    statuses = statuses,
                    markedByName = obj.optString("markedByName", "Restore")
                )
            }
        }

        val parsedRoutines = mutableListOf<SchoolRoutineDoc>()
        root.optJSONArray("routines")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                decodeRoutineJson(obj)?.let { parsedRoutines += it }
            }
        }

        val parsedPlans = mutableListOf<LessonPlanRecord>()
        root.optJSONArray("lessonPlans")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                decodeLessonPlanJson(obj)?.let { parsedPlans += it }
            }
        }

        val parsedHolidays = mutableListOf<DpeHolidayEntry>()
        root.optJSONArray("holidays")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                decodeHolidayJson(obj)?.let { parsedHolidays += it }
            }
        }

        val parsedLeaves = mutableListOf<TeacherLeaveProxyRecord>()
        root.optJSONArray("teacherLeaves")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                decodeTeacherLeaveJson(obj)?.let { parsedLeaves += it }
            }
        }

        val parsedNotices = mutableListOf<ParentNotice>()
        root.optJSONArray("parentNotices")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                decodeParentNoticeJson(obj)?.let { parsedNotices += it }
            }
        }

        val parsedPhotos = mutableListOf<SchoolLifePhotoRecord>()
        root.optJSONArray("schoolLifePhotos")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                decodeSchoolLifePhotoJson(obj)?.let { parsedPhotos += it }
            }
        }

        val pinPreviewCount = root.optJSONArray("pinAccounts")?.length() ?: 0

        if (parsedStudents.isEmpty() &&
            parsedRoutines.isEmpty() &&
            parsedPlans.isEmpty() &&
            parsedAttendance.isEmpty() &&
            parsedHolidays.isEmpty() &&
            parsedLeaves.isEmpty() &&
            parsedNotices.isEmpty() &&
            parsedPhotos.isEmpty()
        ) {
            throw IllegalStateException("JSON backup contains no restorable records.")
        }

        return BackupParseResult(
            students = parsedStudents,
            subjectsToUpsert = parsedSubjects,
            customFieldsToUpsert = parsedCustomFields,
            formatLabel = "Full JSON Backup (.json)",
            replaceMatchedExisting = true,
            attendanceLogsToUpsert = parsedAttendance,
            routinesToUpsert = parsedRoutines,
            lessonPlansToUpsert = parsedPlans,
            holidaysToUpsert = parsedHolidays,
            teacherLeavesToUpsert = parsedLeaves,
            parentNoticesToUpsert = parsedNotices,
            schoolLifePhotosToUpsert = parsedPhotos,
            pinAccountsPreviewCount = pinPreviewCount
        )
    }

    fun encodeStudentJson(s: StudentRecord): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("uniqueStudentId", s.uniqueStudentId)
        put("academicYear", s.academicYear)
        put("classLevel", s.classLevel)
        put("rollNumber", s.rollNumber)
        put("nextYearRollNumber", s.nextYearRollNumber)
        put("studentNameEn", s.studentNameEn)
        put("studentNameBn", s.studentNameBn)
        put("fatherNameEn", s.fatherNameEn)
        put("motherNameEn", s.motherNameEn)
        put("dateOfBirth", s.dateOfBirth)
        put("guardianPhone", s.guardianPhone)
        put("guardianMessagingApp", s.guardianMessagingApp)
        put("address", s.effectiveAddress())
        put("totalSchoolDays", s.totalSchoolDays)
        put("daysPresent", s.daysPresent)
        put("promotionStatus", s.promotionStatus)
        put("teacherOverviewComment", s.overviewComment())
        put("drivePhotoFileId", s.drivePhotoFileId)
        put("drivePhotoFolderId", s.drivePhotoFolderId)
        put("drivePhotoAccountEmail", s.drivePhotoAccountEmail)
        put("photoBase64", s.photoBase64)
        put("customValues", mapToJson(s.customValues))
        put("subjectValues", mapToJson(s.subjectValues))
        put("examResults", mapToJson(s.examResults))
        put("sectorNotes", mapToJson(s.sectorNotes))
    }

    private fun decodeStudentJson(obj: JSONObject, defaultAcademicYear: Int): StudentRecord? {
        val nameEn = obj.optString("studentNameEn", "").trim()
        val nameBn = obj.optString("studentNameBn", "").trim()
        if (nameEn.isBlank() && nameBn.isBlank()) return null
        val rawClass = obj.optString("classLevel", "Class 1").trim().ifBlank { "Class 1" }
        val resolvedClass = ClassLevels.ALL.firstOrNull { it.equals(rawClass, ignoreCase = true) } ?: rawClass
        val decodedNotes = jsonToStringMap(obj.optJSONObject("sectorNotes"), maxVal = 300).toMutableMap()
        val overviewNote = obj.optString("teacherOverviewComment", "").trim().take(300)
        if (overviewNote.isNotBlank() && StudentRecord.OVERVIEW_COMMENT_KEY !in decodedNotes) {
            decodedNotes[StudentRecord.OVERVIEW_COMMENT_KEY] = overviewNote
        }
        return StudentRecord(
            uniqueStudentId = obj.optString("uniqueStudentId", "").trim().take(32),
            studentNameEn = nameEn.take(120),
            studentNameBn = nameBn.take(120),
            fatherNameEn = obj.optString("fatherNameEn", "").trim().take(120),
            motherNameEn = obj.optString("motherNameEn", "").trim().take(120),
            dateOfBirth = obj.optString("dateOfBirth", "").trim().take(30),
            guardianPhone = obj.optString("guardianPhone", "").trim().take(30),
            guardianMessagingApp = obj.optString("guardianMessagingApp", "WHATSAPP").trim().take(24),
            address = obj.optString("address", "").trim().take(250),
            photoBase64 = obj.optString("photoBase64", "").take(140000),
            drivePhotoFileId = obj.optString("drivePhotoFileId", "").trim().take(128),
            drivePhotoFolderId = obj.optString("drivePhotoFolderId", "").trim().take(128),
            drivePhotoAccountEmail = obj.optString("drivePhotoAccountEmail", "").trim().take(150),
            rollNumber = obj.optString("rollNumber", "1").trim().ifBlank { "1" }.take(20),
            nextYearRollNumber = obj.optString("nextYearRollNumber", "").trim().take(20),
            classLevel = resolvedClass.take(40),
            academicYear = obj.optLong("academicYear", defaultAcademicYear.toLong()).coerceIn(2020L, 2050L),
            totalSchoolDays = obj.optLong("totalSchoolDays", 0L).coerceIn(0L, 366L),
            daysPresent = obj.optLong("daysPresent", 0L).coerceIn(0L, 366L),
            promotionStatus = obj.optString("promotionStatus", "Studying").ifBlank { "Studying" }.take(40),
            customValues = jsonToStringMap(obj.optJSONObject("customValues"), maxVal = 300),
            subjectValues = jsonToStringMap(obj.optJSONObject("subjectValues"), maxVal = 200),
            examResults = jsonToStringMap(obj.optJSONObject("examResults"), maxVal = 20),
            sectorNotes = decodedNotes
        )
    }

    fun encodeRoutineJson(r: SchoolRoutineDoc): JSONObject = JSONObject().apply {
        put("id", r.id.ifBlank { SmartRoutineDefaults.docIdForClass(r.classLevel) })
        put("classLevel", r.classLevel)
        put("shiftLabel", r.shiftLabel)
        put("days", encodeDaysArray(r.days))
    }

    fun encodeDaysArray(days: List<DayRoutine>): JSONArray = JSONArray().apply {
        days.forEach { d ->
            put(JSONObject().apply {
                put("dayKey", d.dayKey)
                put("periods", JSONArray().apply {
                    d.periods.forEach { p ->
                        put(JSONObject().apply {
                            put("slotId", p.slotId)
                            put("periodNumber", p.periodNumber)
                            put("startTime", p.startTime)
                            put("endTime", p.endTime)
                            put("subjectName", p.subjectName)
                            put("teacherName", p.teacherName)
                            put("isBreak", p.isBreak)
                            put("breakLabelBn", p.breakLabelBn)
                            put("breakLabelEn", p.breakLabelEn)
                        })
                    }
                })
            })
        }
    }

    fun decodeDaysArray(daysArr: JSONArray?): List<DayRoutine> {
        if (daysArr == null) return emptyList()
        return buildList {
            for (i in 0 until daysArr.length()) {
                val dObj = daysArr.optJSONObject(i) ?: continue
                val dayKey = dObj.optString("dayKey", "SUN").uppercase()
                val pArr = dObj.optJSONArray("periods")
                val periods = buildList {
                    if (pArr != null) {
                        for (j in 0 until pArr.length()) {
                            val pObj = pArr.optJSONObject(j) ?: continue
                            add(
                                RoutinePeriodSlot(
                                    slotId = pObj.optString("slotId", "p_${dayKey}_${j + 1}"),
                                    periodNumber = pObj.optInt("periodNumber", j + 1),
                                    startTime = pObj.optString("startTime", ""),
                                    endTime = pObj.optString("endTime", ""),
                                    subjectName = pObj.optString("subjectName", ""),
                                    teacherName = pObj.optString("teacherName", ""),
                                    isBreak = pObj.optBoolean("isBreak", false),
                                    breakLabelBn = pObj.optString("breakLabelBn", ""),
                                    breakLabelEn = pObj.optString("breakLabelEn", "")
                                )
                            )
                        }
                    }
                }
                add(DayRoutine(dayKey = dayKey, periods = periods))
            }
        }
    }

    fun decodeRoutineJson(obj: JSONObject): SchoolRoutineDoc? {
        val cls = obj.optString("classLevel", "").trim()
        if (cls.isBlank()) return null
        val days = decodeDaysArray(obj.optJSONArray("days"))
        return SchoolRoutineDoc(
            id = obj.optString("id", "").ifBlank { SmartRoutineDefaults.docIdForClass(cls) },
            classLevel = cls,
            shiftLabel = obj.optString("shiftLabel", ""),
            days = days
        )
    }

    fun encodeLessonPlanJson(p: LessonPlanRecord): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("classLevel", p.classLevel)
        put("subjectName", p.subjectName)
        put("lessonTitle", p.lessonTitle)
        put("teacherName", p.teacherName)
        put("dateText", p.dateText)
        put("durationText", p.durationText)
        put("learningOutcomes", p.learningOutcomes)
        put("methodsTechniques", p.methodsTechniques)
        put("teachingAids", p.teachingAids)
        put("remedialMinutes", p.remedialMinutes)
        put("remedialNotes", p.remedialNotes)
        put("remedialStudentIds", JSONArray(p.remedialStudentIds))
        put("remedialStudentNames", JSONArray(p.remedialStudentNames))
        put("stages", JSONArray().apply {
            p.stages.forEach { st ->
                put(JSONObject().apply {
                    put("stageKey", st.stageKey)
                    put("titleBn", st.titleBn)
                    put("titleEn", st.titleEn)
                    put("durationMinutes", st.durationMinutes)
                    put("teacherActivity", st.teacherActivity)
                    put("studentActivity", st.studentActivity)
                })
            }
        })
    }

    fun decodeLessonPlanJson(obj: JSONObject): LessonPlanRecord? {
        val cls = obj.optString("classLevel", "").trim()
        val title = obj.optString("lessonTitle", "").trim()
        val sub = obj.optString("subjectName", "").trim()
        if (cls.isBlank() && title.isBlank() && sub.isBlank()) return null

        val sArr = obj.optJSONArray("stages")
        val stages = buildList {
            if (sArr != null) {
                for (i in 0 until sArr.length()) {
                    val sObj = sArr.optJSONObject(i) ?: continue
                    add(
                        LessonPlanStage(
                            stageKey = sObj.optString("stageKey", "PREP"),
                            titleBn = sObj.optString("titleBn", ""),
                            titleEn = sObj.optString("titleEn", ""),
                            durationMinutes = sObj.optString("durationMinutes", ""),
                            teacherActivity = sObj.optString("teacherActivity", ""),
                            studentActivity = sObj.optString("studentActivity", "")
                        )
                    )
                }
            }
        }.ifEmpty { LessonPlanRecord.defaultEmptyStages() }

        return LessonPlanRecord(
            id = obj.optString("id", "").trim(),
            classLevel = cls.ifBlank { "Class 1" },
            subjectName = sub,
            lessonTitle = title,
            teacherName = obj.optString("teacherName", ""),
            dateText = obj.optString("dateText", ""),
            durationText = obj.optString("durationText", ""),
            learningOutcomes = obj.optString("learningOutcomes", ""),
            methodsTechniques = obj.optString("methodsTechniques", ""),
            teachingAids = obj.optString("teachingAids", ""),
            stages = stages,
            remedialMinutes = obj.optString("remedialMinutes", ""),
            remedialNotes = obj.optString("remedialNotes", ""),
            remedialStudentIds = jsonToStringList(obj.optJSONArray("remedialStudentIds")),
            remedialStudentNames = jsonToStringList(obj.optJSONArray("remedialStudentNames"))
        )
    }

    fun encodeHolidayJson(h: DpeHolidayEntry): JSONObject = JSONObject().apply {
        put("id", h.id)
        put("schoolId", h.schoolId)
        put("titleBn", h.titleBn)
        put("titleEn", h.titleEn)
        put("startDate", h.startDate)
        put("endDate", h.effectiveEndDate())
        put("category", h.category)
        put("createdByName", h.createdByName)
        put("updatedAtMs", h.updatedAtMs)
    }

    fun decodeHolidayJson(obj: JSONObject): DpeHolidayEntry? {
        val start = HolidayCalendarEvaluator.normalizeIsoDate(obj.optString("startDate", "")) ?: return null
        val end = HolidayCalendarEvaluator.normalizeIsoDate(obj.optString("endDate", "")) ?: start
        val titleBn = obj.optString("titleBn", "").trim()
        val titleEn = obj.optString("titleEn", "").trim()
        if (titleBn.isBlank() && titleEn.isBlank()) return null
        return DpeHolidayEntry(
            id = obj.optString("id", "").trim().ifBlank {
                HolidayCalendarEvaluator.docIdForHoliday(start, end, titleBn.ifBlank { titleEn })
            },
            schoolId = obj.optString("schoolId", "").trim(),
            titleBn = titleBn.ifBlank { titleEn },
            titleEn = titleEn.ifBlank { titleBn },
            startDate = start,
            endDate = end,
            category = obj.optString("category", "DPE_HOLIDAY").ifBlank { "DPE_HOLIDAY" },
            createdByName = obj.optString("createdByName", "Restore"),
            updatedAtMs = obj.optLong("updatedAtMs", 0L)
        )
    }

    fun encodeTeacherLeaveJson(lv: TeacherLeaveProxyRecord): JSONObject = JSONObject().apply {
        put("id", lv.id)
        put("schoolId", lv.schoolId)
        put("dateIso", lv.dateIso)
        put("absentTeacherName", lv.absentTeacherName)
        put("absentTeacherPhone", lv.absentTeacherPhone)
        put("leaveType", lv.leaveType)
        put("reason", lv.reason)
        put("proxyAssignments", mapToJson(lv.proxyAssignments))
        put("updatedByName", lv.updatedByName)
        put("updatedAtMs", lv.updatedAtMs)
    }

    fun decodeTeacherLeaveJson(obj: JSONObject): TeacherLeaveProxyRecord? {
        val dateIso = HolidayCalendarEvaluator.normalizeIsoDate(obj.optString("dateIso", "")) ?: return null
        val absentName = obj.optString("absentTeacherName", "").trim()
        if (absentName.isBlank()) return null
        val phone = obj.optString("absentTeacherPhone", "").trim()
        return TeacherLeaveProxyRecord(
            id = obj.optString("id", "").trim().ifBlank {
                TeacherLeaveProxyRecord.buildDocId(dateIso, absentName, phone)
            },
            schoolId = obj.optString("schoolId", "").trim(),
            dateIso = dateIso,
            absentTeacherName = absentName,
            absentTeacherPhone = phone,
            leaveType = obj.optString("leaveType", LeaveTypes.CASUAL).ifBlank { LeaveTypes.CASUAL },
            reason = obj.optString("reason", "").trim(),
            proxyAssignments = jsonToStringMap(obj.optJSONObject("proxyAssignments"), maxVal = 120),
            updatedByName = obj.optString("updatedByName", "Restore"),
            updatedAtMs = obj.optLong("updatedAtMs", 0L)
        )
    }

    fun encodeParentNoticeJson(n: ParentNotice): JSONObject = JSONObject().apply {
        put("id", n.id)
        put("schoolId", n.schoolId)
        put("audienceType", n.audienceType)
        put("targetLabel", n.targetLabel)
        put("recipientCount", n.recipientCount)
        put("channel", n.channel)
        put("title", n.title)
        put("messageBody", n.messageBody)
        put("sentByName", n.sentByName)
    }

    fun decodeParentNoticeJson(obj: JSONObject): ParentNotice? {
        val title = obj.optString("title", "").trim()
        val body = obj.optString("messageBody", "").trim()
        if (title.isBlank() && body.isBlank()) return null
        return ParentNotice(
            id = obj.optString("id", "").trim().ifBlank { generateShortId("notice") },
            schoolId = obj.optString("schoolId", "").trim(),
            audienceType = obj.optString("audienceType", "ALL_SCHOOL").ifBlank { "ALL_SCHOOL" },
            targetLabel = obj.optString("targetLabel", "Parents").ifBlank { "Parents" },
            recipientCount = obj.optLong("recipientCount", 1L).coerceIn(0L, 1000L),
            channel = obj.optString("channel", "SHARE").ifBlank { "SHARE" },
            title = title,
            messageBody = body,
            sentByName = obj.optString("sentByName", "Admin")
        )
    }

    fun encodeSchoolLifePhotoJson(p: SchoolLifePhotoRecord): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("schoolId", p.schoolId)
        put("title", p.title)
        put("caption", p.caption)
        put("eventDate", p.eventDate)
        put("driveFileId", p.driveFileId)
        put("imageUrl", p.imageUrl)
        put("uploadedByName", p.uploadedByName)
        put("createdAtMs", p.createdAtMs)
    }

    fun decodeSchoolLifePhotoJson(obj: JSONObject): SchoolLifePhotoRecord? {
        val fid = obj.optString("driveFileId", "").trim()
        val url = obj.optString("imageUrl", "").trim()
        if (fid.isBlank() && url.isBlank()) return null
        return SchoolLifePhotoRecord(
            id = obj.optString("id", "").trim().ifBlank { generateShortId("slp") },
            schoolId = obj.optString("schoolId", "").trim(),
            title = obj.optString("title", "").trim(),
            caption = obj.optString("caption", "").trim(),
            eventDate = obj.optString("eventDate", "").trim(),
            driveFileId = fid,
            imageUrl = url,
            uploadedByName = obj.optString("uploadedByName", "Admin").trim(),
            createdAtMs = obj.optLong("createdAtMs", 0L)
        )
    }

    fun encodeCustomPortalJson(p: CustomGovtPortal): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("url", CustomGovtPortal.sanitizePortalUrl(p.url))
        put("createdAtMs", p.createdAtMs)
    }

    fun decodeCustomPortalJson(obj: JSONObject): CustomGovtPortal? {
        val name = obj.optString("name", "").trim()
        val url = CustomGovtPortal.sanitizePortalUrl(obj.optString("url", ""))
        if (name.isBlank() || url.isBlank()) return null
        return CustomGovtPortal(
            id = obj.optString("id", "").trim().ifBlank { generateShortId("portal") },
            name = name.take(80),
            url = url.take(500),
            createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
        )
    }

    private fun mapToJson(map: Map<String, String>): JSONObject = JSONObject().apply {
        map.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) put(k, v)
        }
    }

    private fun jsonToStringMap(obj: JSONObject?, maxVal: Int = 300): Map<String, String> {
        if (obj == null) return emptyMap()
        val out = linkedMapOf<String, String>()
        obj.keys().forEach { k ->
            val v = obj.optString(k, "").trim()
            if (k.isNotBlank() && v.isNotBlank()) {
                out[k] = v.take(maxVal)
            }
        }
        return out
    }

    private fun jsonToStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i, "").trim()
                if (item.isNotBlank()) add(item)
            }
        }
    }
}
