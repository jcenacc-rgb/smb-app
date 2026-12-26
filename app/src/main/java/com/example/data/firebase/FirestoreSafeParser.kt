package com.example.data.firebase

import com.example.data.model.AttendanceLog
import com.example.data.model.AuditLogEntry
import com.example.data.model.CustomFieldDef
import com.example.data.model.CustomFieldTypes
import com.example.data.model.DailyDiaryRecord
import com.example.data.model.DailyDiaryScopes
import com.example.data.model.DayRoutine
import com.example.data.model.DpeHolidayEntry
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamResultCalculator
import com.example.data.model.ExamTermConfig
import com.example.data.model.GradeScopes
import com.example.data.model.GuidanceSources
import com.example.data.model.GuardianAccountMember
import com.example.data.model.LessonPlanRecord
import com.example.data.model.LessonPlanStage
import com.example.data.model.ManagedSchoolRegistryEntry
import com.example.data.model.MarksheetSubjectSpec
import com.example.data.model.MasterRequestStatuses
import com.example.data.model.MasterRequestTypes
import com.example.data.model.MasterSchoolRequestRecord
import com.example.data.model.NotificationCategories
import com.example.data.model.NotificationRecipientRoles
import com.example.data.model.ParentNotice
import com.example.data.model.PendingChangeRequest
import com.example.data.model.RecentChatEntry
import com.example.data.model.RoutinePeriodSlot
import com.example.data.model.SchoolChatMessage
import com.example.data.model.SchoolDefaults
import com.example.data.model.SchoolLifePhotoRecord
import com.example.data.model.SchoolRoutineDoc
import com.example.data.model.SchoolStatusValues
import com.example.data.model.SchoolTeacherMember
import com.example.data.model.SchoolWorkspace
import com.example.data.model.SmartNotificationItem
import com.example.data.model.StudentMarkRecord
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.data.model.SubjectFieldDef
import com.example.data.model.SystemSnapshotEntry
import com.example.data.model.TeacherApprovalStatuses
import com.example.data.model.TeacherLeaveProxyRecord
import com.example.data.model.TeacherRoles
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Tolerant Firestore deserialization helpers so documents updated from the companion Web app
 * (for example, numeric marks stored as Long/Double inside `examResults` or mixed map types)
 * never throw RuntimeException ("Could not deserialize object") in the Android app.
 */
object FirestoreSafeParser {

    fun anyToCleanString(raw: Any?): String = when (raw) {
        null -> ""
        is String -> raw
        is Long -> raw.toString()
        is Int -> raw.toString()
        is Double -> {
            val rounded = raw.roundToLong()
            if (abs(raw - rounded.toDouble()) < 0.0001 && abs(raw) < 1e12) {
                rounded.toString()
            } else {
                raw.toString()
            }
        }
        is Float -> {
            val d = raw.toDouble()
            val rounded = d.roundToLong()
            if (abs(d - rounded.toDouble()) < 0.0001 && abs(d) < 1e12) {
                rounded.toString()
            } else {
                raw.toString()
            }
        }
        is Number -> raw.toLong().toString()
        is Boolean -> raw.toString()
        else -> raw.toString()
    }

    fun anyToLong(raw: Any?, default: Long = 0L): Long = when (raw) {
        null -> default
        is Number -> raw.toLong()
        is String -> raw.trim().toLongOrNull() ?: raw.trim().toDoubleOrNull()?.toLong() ?: default
        is Boolean -> if (raw) 1L else 0L
        else -> default
    }

    fun anyToBool(raw: Any?, default: Boolean = false): Boolean = when (raw) {
        null -> default
        is Boolean -> raw
        is Number -> raw.toLong() != 0L
        is String -> when (raw.trim().lowercase()) {
            "true", "1", "yes" -> true
            "false", "0", "no" -> false
            else -> default
        }
        else -> default
    }

    fun anyToStringMap(raw: Any?): Map<String, String> {
        val map = raw as? Map<*, *> ?: return emptyMap()
        if (map.isEmpty()) return emptyMap()
        val out = LinkedHashMap<String, String>(map.size)
        map.forEach { (k, v) ->
            val keyStr = k?.toString()?.trim().orEmpty()
            if (keyStr.isNotEmpty() && v != null) {
                val valStr = anyToCleanString(v)
                if (valStr.isNotEmpty()) {
                    out[keyStr] = valStr
                }
            }
        }
        return out
    }

    private fun DocumentSnapshot.safeData(): Map<String, Any?> =
        getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()

    private fun DocumentSnapshot.safeTimestamp(field: String): Timestamp? =
        runCatching { getTimestamp(field, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }.getOrNull()

    fun parseStudent(doc: DocumentSnapshot): StudentRecord? {
        if (!doc.exists()) return null
        val d = doc.safeData()
        val fastParsed = runCatching {
            doc.toObject(StudentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.getOrNull()

        val base = fastParsed ?: StudentRecord(
            id = doc.id,
            uniqueStudentId = anyToCleanString(d["uniqueStudentId"]),
            userId = anyToCleanString(d["userId"]),
            schoolId = anyToCleanString(d["schoolId"]),
            lastUpdatedByName = anyToCleanString(d["lastUpdatedByName"]),
            studentNameEn = anyToCleanString(d["studentNameEn"]),
            studentNameBn = anyToCleanString(d["studentNameBn"]),
            fatherNameEn = anyToCleanString(d["fatherNameEn"]),
            motherNameEn = anyToCleanString(d["motherNameEn"]),
            dateOfBirth = anyToCleanString(d["dateOfBirth"]),
            guardianPhone = anyToCleanString(d["guardianPhone"]),
            guardianMessagingApp = com.example.data.model.MessagingPlatforms.normalize(anyToCleanString(d["guardianMessagingApp"])),
            address = anyToCleanString(d["address"]),
            photoBase64 = anyToCleanString(d["photoBase64"]),
            drivePhotoFileId = anyToCleanString(d["drivePhotoFileId"]),
            drivePhotoFolderId = anyToCleanString(d["drivePhotoFolderId"]),
            drivePhotoAccountEmail = anyToCleanString(d["drivePhotoAccountEmail"]),
            villageWard = anyToCleanString(d["villageWard"]),
            unionMunicipality = anyToCleanString(d["unionMunicipality"]),
            upazilaDistrict = anyToCleanString(d["upazilaDistrict"]),
            rollNumber = anyToCleanString(d["rollNumber"]),
            nextYearRollNumber = anyToCleanString(d["nextYearRollNumber"]),
            classLevel = anyToCleanString(d["classLevel"]).ifBlank { "Class 1" },
            section = anyToCleanString(d["section"]),
            academicYear = anyToLong(d["academicYear"], 2026L),
            totalSchoolDays = anyToLong(d["totalSchoolDays"], 0L),
            daysPresent = anyToLong(d["daysPresent"], 0L),
            promotionStatus = anyToCleanString(d["promotionStatus"]).ifBlank { "Studying" },
            annualTotalMarks = anyToLong(d["annualTotalMarks"], 0L),
            banglaMarks = anyToLong(d["banglaMarks"], 0L),
            englishMarks = anyToLong(d["englishMarks"], 0L),
            mathMarks = anyToLong(d["mathMarks"], 0L),
            customValues = anyToStringMap(d["customValues"]),
            subjectValues = anyToStringMap(d["subjectValues"]),
            examResults = anyToStringMap(d["examResults"]),
            archivedMarks = anyToStringMap(d["archivedMarks"]),
            deleted = anyToBool(d["isDeleted"], false),
            deletedAtMs = anyToLong(d["deletedAtMs"], 0L),
            deletedBy = anyToCleanString(d["deletedBy"]),
            sectorNotes = anyToStringMap(d["sectorNotes"]),
            guidanceText = anyToCleanString(d["guidanceText"]).trim().take(2500),
            guidanceSource = GuidanceSources.normalize(anyToCleanString(d["guidanceSource"])),
            guidanceUpdatedAtMs = anyToLong(d["guidanceUpdatedAtMs"], 0L),
            createdAt = doc.safeTimestamp("createdAt"),
            updatedAt = doc.safeTimestamp("updatedAt")
        )

        var resolved = base
        if (resolved.studentNameBn.isBlank() && resolved.studentNameEn.isBlank()) {
            val fallbackName = anyToCleanString(d["name"])
                .ifBlank { anyToCleanString(d["studentName"]) }
                .ifBlank { anyToCleanString(d["fullName"]) }
                .trim()
            if (fallbackName.isNotBlank()) {
                resolved = resolved.copy(studentNameBn = fallbackName)
            }
        }
        if (resolved.guardianPhone.isBlank()) {
            val fallbackPhone = anyToCleanString(d["phone"])
                .ifBlank { anyToCleanString(d["mobile"]) }
                .ifBlank { anyToCleanString(d["parentPhone"]) }
                .trim()
            if (fallbackPhone.isNotBlank()) {
                resolved = resolved.copy(guardianPhone = fallbackPhone)
            }
        }
        val normMsgApp = com.example.data.model.MessagingPlatforms.normalize(resolved.guardianMessagingApp)
        if (resolved.guardianMessagingApp != normMsgApp) {
            resolved = resolved.copy(guardianMessagingApp = normMsgApp)
        }
        if (resolved.rollNumber.isBlank()) {
            val fallbackRoll = anyToCleanString(d["roll"]).trim()
            if (fallbackRoll.isNotBlank()) {
                resolved = resolved.copy(rollNumber = fallbackRoll)
            }
        }
        if (resolved.overviewComment().isBlank()) {
            val topLevelComment = anyToCleanString(d["overviewComment"])
                .ifBlank { anyToCleanString(d["comment"]) }
                .trim()
            if (topLevelComment.isNotBlank()) {
                resolved = resolved.withOverviewComment(topLevelComment)
            }
        }
        val normGuidanceSrc = GuidanceSources.normalize(resolved.guidanceSource)
        if (resolved.guidanceSource != normGuidanceSrc) {
            resolved = resolved.copy(guidanceSource = normGuidanceSrc)
        }
        return resolved
    }

    fun parseSchoolWorkspace(doc: DocumentSnapshot): SchoolWorkspace? {
        if (!doc.exists()) return null
        runCatching {
            doc.toObject(SchoolWorkspace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.getOrNull()?.takeIf { ws ->
            ws.examConfigs.none { ex ->
                ex.subjects.any { it.subjectId.isBlank() || it.subjectName.isBlank() }
            }
        }?.let { return it }

        val d = doc.safeData()
        val teachersList = (d["teachers"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            SchoolTeacherMember(
                deviceId = anyToCleanString(m["deviceId"]),
                name = anyToCleanString(m["name"]),
                phoneNumber = anyToCleanString(m["phoneNumber"]),
                passwordHash = anyToCleanString(m["passwordHash"]),
                role = anyToCleanString(m["role"]).ifBlank { TeacherRoles.USER },
                joinedAtMs = anyToLong(m["joinedAtMs"], 0L),
                nameEn = anyToCleanString(m["nameEn"]),
                nameBn = anyToCleanString(m["nameBn"]),
                designation = anyToCleanString(m["designation"]),
                classTeacherOf = anyToCleanString(m["classTeacherOf"]),
                photoDriveUrl = anyToCleanString(m["photoDriveUrl"]),
                approvalStatus = TeacherApprovalStatuses.normalize(anyToCleanString(m["approvalStatus"])),
                ipemisId = anyToCleanString(m["ipemisId"]),
                photoBase64 = anyToCleanString(m["photoBase64"])
            )
        }.orEmpty()

        val rawExams = (d["examConfigs"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            val subs = (m["subjects"] as? List<*>)?.mapNotNull { subItem ->
                val sm = subItem as? Map<*, *> ?: return@mapNotNull null
                val resolvedName = anyToCleanString(sm["subjectName"])
                    .ifBlank { anyToCleanString(sm["name"]) }
                val resolvedId = anyToCleanString(sm["subjectId"])
                    .ifBlank { anyToCleanString(sm["id"]) }
                val aliases = (sm["aliasSubjectIds"] as? List<*>)
                    ?.map { anyToCleanString(it) }
                    ?.filter { it.isNotBlank() && it != resolvedId }
                    ?.distinct()
                    .orEmpty()
                val parsedFull = anyToLong(sm["fullMarks"], 100L).coerceIn(1L, 1000L)
                val parsedPass = anyToLong(sm["passMarks"], ExamResultCalculator.bangladeshPassMarks(parsedFull))
                MarksheetSubjectSpec(
                    subjectId = resolvedId,
                    subjectName = resolvedName,
                    classScope = anyToCleanString(sm["classScope"]).ifBlank { GradeScopes.ALL_CLASSES },
                    fullMarks = parsedFull,
                    passMarks = if (parsedFull == 50L && (parsedPass <= 0L || parsedPass == 33L)) 17L else parsedPass,
                    highestMarkOverride = anyToLong(sm["highestMarkOverride"], 0L),
                    aliasSubjectIds = aliases,
                    subjectCode = anyToCleanString(sm["subjectCode"])
                )
            }.orEmpty()
            ExamTermConfig(
                examId = anyToCleanString(m["examId"]),
                title = anyToCleanString(m["title"]),
                subjects = subs,
                publishedForGuardians = anyToBool(m["publishedForGuardians"], false)
            )
        }.orEmpty()

        val recentMessagesList = (d["recentMessages"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            RecentChatEntry(
                id = anyToCleanString(m["id"]),
                senderUid = anyToCleanString(m["senderUid"]),
                senderName = anyToCleanString(m["senderName"]),
                tag = anyToCleanString(m["tag"]),
                text = anyToCleanString(m["text"]),
                sentAtEpochMs = anyToLong(m["sentAtEpochMs"], 0L)
            )
        }.orEmpty()

        val canonicalWsId = com.example.data.model.normalizeSchoolId(anyToCleanString(d["schoolId"]).ifBlank { doc.id })
        val rawWsEmis = anyToCleanString(d["emisCode"])
        val safeWsEmis = if (!SchoolDefaults.isMasterSchool(canonicalWsId) && SchoolDefaults.isReservedMasterEmis(rawWsEmis)) {
            ""
        } else {
            rawWsEmis
        }
        return SchoolWorkspace(
            id = doc.id,
            schoolId = canonicalWsId.ifBlank { doc.id },
            displaySchoolCode = canonicalWsId.ifBlank { doc.id },
            schoolName = anyToCleanString(d["schoolName"]),
            emisCode = safeWsEmis,
            upazilaDistrict = anyToCleanString(d["upazilaDistrict"]),
            defaultAcademicYear = anyToLong(d["defaultAcademicYear"], 2026L),
            lastAutoRolloverYear = anyToLong(d["lastAutoRolloverYear"], 0L),
            teachersPanelVersion = anyToLong(d["teachersPanelVersion"], 1L),
            adminDeviceId = anyToCleanString(d["adminDeviceId"]),
            adminName = anyToCleanString(d["adminName"]),
            drivePhotoFolderId = anyToCleanString(d["drivePhotoFolderId"]),
            driveOwnerEmail = anyToCleanString(d["driveOwnerEmail"]).ifBlank { com.example.data.model.SchoolDefaults.DRIVE_PHOTO_OWNER_EMAIL },
            teachers = teachersList,
            examConfigs = ExamDefaults.ensureThreeExams(rawExams),
            recentMessages = recentMessagesList,
            latestAppVersionCode = anyToLong(d["latestAppVersionCode"], 0L),
            latestAppVersionName = anyToCleanString(d["latestAppVersionName"]),
            appUpdateUrl = anyToCleanString(d["appUpdateUrl"]),
            appUpdateNotes = anyToCleanString(d["appUpdateNotes"]),
            unlockedArchiveYears = (d["unlockedArchiveYears"] as? List<*>)
                ?.mapNotNull { it?.toString()?.toLongOrNull() }
                ?.distinct()
                .orEmpty(),
            whatsappGroupLinks = anyToStringMap(d["whatsappGroupLinks"]),
            appVersion = anyToCleanString(d["appVersion"]),
            minRequiredAppVersion = anyToCleanString(d["minRequiredAppVersion"]),
            updatedByRole = anyToCleanString(d["updatedByRole"]),
            stipendAttendanceThresholdPct = anyToLong(d["stipendAttendanceThresholdPct"], 80L).coerceIn(50L, 100L),
            customDropdownOptions = (d["customDropdownOptions"] as? Map<*, *>)?.entries
                ?.mapNotNull { (k, v) ->
                    val key = anyToCleanString(k)
                    val list = (v as? List<*>)?.map { anyToCleanString(it) }?.filter { it.isNotBlank() }?.distinct().orEmpty()
                    if (key.isNotBlank() && list.isNotEmpty()) key to list else null
                }?.toMap().orEmpty(),
            customGovtPortals = (d["customGovtPortals"] as? List<*>)?.mapNotNull { item ->
                val m = item as? Map<*, *> ?: return@mapNotNull null
                val name = anyToCleanString(m["name"])
                val url = com.example.data.model.CustomGovtPortal.sanitizePortalUrl(anyToCleanString(m["url"]))
                if (name.isBlank() || url.isBlank()) return@mapNotNull null
                com.example.data.model.CustomGovtPortal(
                    id = anyToCleanString(m["id"]).ifBlank { "portal_${anyToLong(m["createdAtMs"], 0L)}" },
                    name = name,
                    url = url,
                    createdAtMs = anyToLong(m["createdAtMs"], 0L)
                )
            }.orEmpty(),
            teacherDataInputEnabled = anyToBool(d["teacherDataInputEnabled"], false),
            examMarksBatchEntryEnabled = anyToBool(d["examMarksBatchEntryEnabled"], true),
            govtPortalsEditEnabled = anyToBool(d["govtPortalsEditEnabled"], true),
            offlineDocScannerEnabled = anyToBool(d["offlineDocScannerEnabled"], true),
            classPromotionBulkToolsEnabled = anyToBool(d["classPromotionBulkToolsEnabled"], true),
            schoolStatus = if (SchoolDefaults.isMasterSchool(anyToCleanString(d["schoolId"]).ifBlank { doc.id })) {
                SchoolStatusValues.ACTIVE
            } else {
                SchoolStatusValues.normalize(anyToCleanString(d["schoolStatus"]))
            },
            createdAt = doc.safeTimestamp("createdAt"),
            updatedAt = doc.safeTimestamp("updatedAt")
        )
    }

    fun parseSubjectDefinition(doc: DocumentSnapshot): SubjectDefinition? {
        if (!doc.exists()) return null
        runCatching {
            doc.toObject(SubjectDefinition::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.getOrNull()?.let { return it }

        val d = doc.safeData()
        val fieldsList = (d["fields"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            SubjectFieldDef(
                fieldId = anyToCleanString(m["fieldId"]),
                label = anyToCleanString(m["label"]),
                fieldType = anyToCleanString(m["fieldType"]).ifBlank { CustomFieldTypes.NUMBER },
                maxMarks = anyToLong(m["maxMarks"], 100L)
            )
        }.orEmpty()

        return SubjectDefinition(
            id = doc.id,
            userId = anyToCleanString(d["userId"]),
            schoolId = anyToCleanString(d["schoolId"]),
            name = anyToCleanString(d["name"]),
            gradeScope = anyToCleanString(d["gradeScope"]).ifBlank { GradeScopes.GRADES_3_TO_5 },
            fields = fieldsList,
            createdAt = doc.safeTimestamp("createdAt"),
            updatedAt = doc.safeTimestamp("updatedAt")
        )
    }

    fun parseCustomFieldDef(doc: DocumentSnapshot): CustomFieldDef? {
        if (!doc.exists()) return null
        runCatching {
            doc.toObject(CustomFieldDef::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.getOrNull()?.let { return it }

        val d = doc.safeData()
        return CustomFieldDef(
            id = doc.id,
            userId = anyToCleanString(d["userId"]),
            schoolId = anyToCleanString(d["schoolId"]),
            category = anyToCleanString(d["category"]).ifBlank { "General" },
            label = anyToCleanString(d["label"]),
            fieldType = anyToCleanString(d["fieldType"]).ifBlank { CustomFieldTypes.TEXT },
            resetsYearly = anyToBool(d["resetsYearly"], false),
            createdAt = doc.safeTimestamp("createdAt"),
            updatedAt = doc.safeTimestamp("updatedAt")
        )
    }

    fun parseAttendanceLog(doc: DocumentSnapshot): AttendanceLog? {
        if (!doc.exists()) return null
        runCatching {
            doc.toObject(AttendanceLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.getOrNull()?.let { return it }

        val d = doc.safeData()
        val dateKey = anyToCleanString(d["dateKey"])
        val inferredYear = dateKey.take(4).toLongOrNull()?.takeIf { it in 2020L..2050L } ?: 2026L
        return AttendanceLog(
            id = doc.id,
            schoolId = anyToCleanString(d["schoolId"]),
            academicYear = anyToLong(d["academicYear"], inferredYear),
            classLevel = anyToCleanString(d["classLevel"]).ifBlank { "Class 1" },
            dateKey = dateKey,
            monthKey = anyToCleanString(d["monthKey"]).ifBlank { dateKey.take(7) },
            statuses = anyToStringMap(d["statuses"]),
            markedByName = anyToCleanString(d["markedByName"]),
            createdAt = doc.safeTimestamp("createdAt"),
            updatedAt = doc.safeTimestamp("updatedAt")
        )
    }

    fun parsePendingChange(doc: DocumentSnapshot): PendingChangeRequest? {
        if (!doc.exists()) return null
        runCatching {
            doc.toObject(PendingChangeRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.getOrNull()?.let { return it }

        val d = doc.safeData()
        return PendingChangeRequest(
            id = doc.id,
            schoolId = anyToCleanString(d["schoolId"]),
            entityType = anyToCleanString(d["entityType"]),
            targetId = anyToCleanString(d["targetId"]),
            submittedByDeviceId = anyToCleanString(d["submittedByDeviceId"]),
            submittedByName = anyToCleanString(d["submittedByName"]),
            summary = anyToCleanString(d["summary"]),
            detailsText = anyToCleanString(d["detailsText"]),
            payloadJson = anyToCleanString(d["payloadJson"]).ifBlank { "{}" },
            status = anyToCleanString(d["status"]),
            reviewedByName = anyToCleanString(d["reviewedByName"]),
            createdAt = doc.safeTimestamp("createdAt"),
            updatedAt = doc.safeTimestamp("updatedAt")
        )
    }

    fun parseParentNotice(doc: DocumentSnapshot): ParentNotice? {
        if (!doc.exists()) return null
        val d = doc.safeData()
        val parsedStudentIds = (d["targetStudentIds"] as? List<*>)
            ?.map { anyToCleanString(it) }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val parsedGuardianPhones = (d["targetGuardianPhones"] as? List<*>)
            ?.map { anyToCleanString(it) }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        runCatching {
            doc.toObject(ParentNotice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.getOrNull()?.let { obj ->
            return obj.copy(
                id = obj.id.ifBlank { doc.id },
                createdAtMs = obj.createdAtMs.takeIf { it > 0L } ?: anyToLong(d["createdAtMs"], 0L),
                expiresAt = obj.expiresAt.takeIf { it > 0L } ?: anyToLong(d["expiresAt"], 0L),
                targetClass = obj.targetClass.ifBlank { anyToCleanString(d["targetClass"]) },
                targetStudentId = obj.targetStudentId.ifBlank { anyToCleanString(d["targetStudentId"]) },
                targetGuardianPhone = obj.targetGuardianPhone.ifBlank { anyToCleanString(d["targetGuardianPhone"]) },
                targetStudentIds = if (obj.targetStudentIds.isNotEmpty()) obj.targetStudentIds else parsedStudentIds,
                targetGuardianPhones = if (obj.targetGuardianPhones.isNotEmpty()) obj.targetGuardianPhones else parsedGuardianPhones
            )
        }

        return ParentNotice(
            id = doc.id,
            userId = anyToCleanString(d["userId"]),
            schoolId = anyToCleanString(d["schoolId"]),
            audienceType = anyToCleanString(d["audienceType"]).ifBlank { "ALL_SCHOOL" },
            targetLabel = anyToCleanString(d["targetLabel"]),
            targetClass = anyToCleanString(d["targetClass"]),
            targetStudentId = anyToCleanString(d["targetStudentId"]),
            targetGuardianPhone = anyToCleanString(d["targetGuardianPhone"]),
            targetStudentIds = parsedStudentIds,
            targetGuardianPhones = parsedGuardianPhones,
            recipientCount = anyToLong(d["recipientCount"], 1L),
            channel = anyToCleanString(d["channel"]).ifBlank { "IN_APP" },
            title = anyToCleanString(d["title"]),
            messageBody = anyToCleanString(d["messageBody"]),
            sentByName = anyToCleanString(d["sentByName"]),
            createdAtMs = anyToLong(d["createdAtMs"], 0L),
            expiresAt = anyToLong(d["expiresAt"], 0L),
            createdAt = doc.safeTimestamp("createdAt"),
            updatedAt = doc.safeTimestamp("updatedAt")
        )
    }

    fun parseSchoolChatMessage(doc: DocumentSnapshot): SchoolChatMessage? {
        if (!doc.exists()) return null
        runCatching {
            doc.toObject(SchoolChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.getOrNull()?.let { return it }

        val d = doc.safeData()
        val members = (d["memberUids"] as? List<*>)?.map { anyToCleanString(it) }?.filter { it.isNotBlank() }.orEmpty()
        return SchoolChatMessage(
            id = doc.id,
            roomId = anyToCleanString(d["roomId"]),
            schoolId = anyToCleanString(d["schoolId"]),
            senderUid = anyToCleanString(d["senderUid"]),
            senderName = anyToCleanString(d["senderName"]),
            tag = anyToCleanString(d["tag"]).ifBlank { "General" },
            text = anyToCleanString(d["text"]),
            editedFlag = anyToBool(d["editedFlag"], false),
            memberUids = members,
            createdAt = doc.safeTimestamp("createdAt"),
            updatedAt = doc.safeTimestamp("updatedAt")
        )
    }

    fun parseStudentMarkRecord(doc: DocumentSnapshot): StudentMarkRecord? {
        if (!doc.exists()) return null
        val d = doc.safeData()
        return StudentMarkRecord(
            id = doc.id,
            schoolId = anyToCleanString(d["schoolId"]),
            studentDocId = anyToCleanString(d["studentDocId"]).ifBlank { doc.id },
            uniqueStudentId = anyToCleanString(d["uniqueStudentId"]),
            academicYear = anyToLong(d["academicYear"], 2026L),
            marks = anyToStringMap(d["marks"]),
            updatedByName = anyToCleanString(d["updatedByName"]),
            updatedAtMs = anyToLong(d["updatedAtMs"], 0L),
            updatedAt = doc.safeTimestamp("updatedAt")
        )
    }

    fun parseAuditLogEntry(doc: DocumentSnapshot): AuditLogEntry? {
        if (!doc.exists()) return null
        val d = doc.safeData()
        return AuditLogEntry(
            id = doc.id,
            schoolId = anyToCleanString(d["schoolId"]),
            actorName = anyToCleanString(d["actorName"]),
            actorRole = anyToCleanString(d["actorRole"]).ifBlank { TeacherRoles.USER },
            actionType = anyToCleanString(d["actionType"]),
            targetId = anyToCleanString(d["targetId"]),
            summary = anyToCleanString(d["summary"]),
            beforePayloadJson = anyToCleanString(d["beforePayloadJson"]),
            afterPayloadJson = anyToCleanString(d["afterPayloadJson"]),
            undone = anyToBool(d["undone"], false),
            createdAtMs = anyToLong(d["createdAtMs"], 0L),
            createdAt = doc.safeTimestamp("createdAt")
        )
    }

    fun parseSystemSnapshotEntry(doc: DocumentSnapshot): SystemSnapshotEntry? {
        if (!doc.exists()) return null
        val d = doc.safeData()
        return SystemSnapshotEntry(
            id = doc.id,
            schoolId = anyToCleanString(d["schoolId"]),
            title = anyToCleanString(d["title"]),
            createdByName = anyToCleanString(d["createdByName"]),
            payloadJson = anyToCleanString(d["payloadJson"]).ifBlank { "{}" },
            studentCount = anyToLong(d["studentCount"], 0L),
            rolledBack = anyToBool(d["rolledBack"], false),
            createdAtMs = anyToLong(d["createdAtMs"], 0L),
            createdAt = doc.safeTimestamp("createdAt")
        )
    }

    fun parseGuardianAccount(doc: DocumentSnapshot): GuardianAccountMember? {
        if (!doc.exists()) return null
        val d = doc.safeData()
        val ids = (d["verifiedStudentIds"] as? List<*>)
            ?.map { anyToCleanString(it) }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        return GuardianAccountMember(
            id = doc.id,
            schoolId = anyToCleanString(d["schoolId"]),
            phoneNumber = anyToCleanString(d["phoneNumber"]),
            passwordHash = anyToCleanString(d["passwordHash"]),
            approvalStatus = TeacherApprovalStatuses.normalize(anyToCleanString(d["approvalStatus"])),
            verifiedStudentIds = ids,
            studentPreview = anyToCleanString(d["studentPreview"]),
            requestedAtMs = anyToLong(d["requestedAtMs"], 0L),
            reviewedAtMs = anyToLong(d["reviewedAtMs"], 0L),
            reviewedByName = anyToCleanString(d["reviewedByName"]),
            passwordResetPending = anyToBool(d["passwordResetPending"], false),
            createdAt = doc.safeTimestamp("createdAt"),
            updatedAt = doc.safeTimestamp("updatedAt")
        )
    }

    fun parsePinAccount(doc: DocumentSnapshot): com.example.data.model.PinAccountRecord? {
        if (!doc.exists()) return null
        val d = doc.safeData()
        val ids = (d["verifiedStudentIds"] as? List<*>)
            ?.map { anyToCleanString(it) }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        return com.example.data.model.PinAccountRecord(
            id = doc.id,
            schoolId = anyToCleanString(d["schoolId"]),
            role = com.example.data.model.PinAccountRoles.normalize(anyToCleanString(d["role"])),
            isPrimaryAdmin = anyToBool(d["isPrimaryAdmin"], false),
            fullName = anyToCleanString(d["fullName"]),
            phoneNumber = anyToCleanString(d["phoneNumber"]),
            normalizedDigits = anyToCleanString(d["normalizedDigits"]),
            childClass = anyToCleanString(d["childClass"]),
            childRoll = anyToCleanString(d["childRoll"]),
            childPreview = anyToCleanString(d["childPreview"]),
            verifiedStudentIds = ids,
            approvalStatus = TeacherApprovalStatuses.normalize(anyToCleanString(d["approvalStatus"])),
            requestType = com.example.data.model.PinRequestTypes.normalize(anyToCleanString(d["requestType"])),
            pinHash = anyToCleanString(d["pinHash"]),
            vaultPinProtected = anyToCleanString(d["vaultPinProtected"]),
            requestedAtMs = anyToLong(d["requestedAtMs"], 0L),
            reviewedAtMs = anyToLong(d["reviewedAtMs"], 0L),
            issuedAtMs = anyToLong(d["issuedAtMs"], 0L),
            issuedByName = anyToCleanString(d["issuedByName"]),
            sessionVersion = anyToLong(d["sessionVersion"], 1L).coerceAtLeast(1L),
            failedPinAttempts = anyToLong(d["failedPinAttempts"], 0L).coerceAtLeast(0L),
            pinLockedUntilMs = anyToLong(d["pinLockedUntilMs"], 0L).coerceAtLeast(0L),
            createdAt = doc.safeTimestamp("createdAt"),
            updatedAt = doc.safeTimestamp("updatedAt")
        )
    }

    fun parseRoutineDoc(doc: DocumentSnapshot): SchoolRoutineDoc? {
        if (!doc.exists()) return null
        val d = doc.safeData()
        val parsedDays = (d["days"] as? List<*>)?.mapNotNull { dayItem ->
            val dm = dayItem as? Map<*, *> ?: return@mapNotNull null
            val dayKey = anyToCleanString(dm["dayKey"]).ifBlank { "SUN" }
            val periods = (dm["periods"] as? List<*>)?.mapIndexedNotNull { idx, slotItem ->
                val sm = slotItem as? Map<*, *> ?: return@mapIndexedNotNull null
                RoutinePeriodSlot(
                    slotId = anyToCleanString(sm["slotId"]).ifBlank { "${doc.id}_${dayKey}_${idx + 1}" },
                    periodNumber = anyToLong(sm["periodNumber"], (idx + 1).toLong()).toInt(),
                    startTime = anyToCleanString(sm["startTime"]),
                    endTime = anyToCleanString(sm["endTime"]),
                    subjectName = anyToCleanString(sm["subjectName"]),
                    teacherName = anyToCleanString(sm["teacherName"]),
                    isBreak = anyToBool(sm["isBreak"], false),
                    breakLabelBn = anyToCleanString(sm["breakLabelBn"]),
                    breakLabelEn = anyToCleanString(sm["breakLabelEn"])
                )
            }.orEmpty()
            DayRoutine(dayKey = dayKey, periods = periods)
        }.orEmpty()

        return SchoolRoutineDoc(
            id = doc.id,
            schoolId = anyToCleanString(d["schoolId"]),
            classLevel = anyToCleanString(d["classLevel"]).ifBlank { "Class 1" },
            shiftLabel = anyToCleanString(d["shiftLabel"]),
            days = parsedDays,
            updatedByName = anyToCleanString(d["updatedByName"]),
            appUpdatedAtMs = anyToLong(d["appUpdatedAtMs"], 0L)
        )
    }

    fun parseLessonPlanDoc(doc: DocumentSnapshot): LessonPlanRecord? {
        if (!doc.exists()) return null
        val d = doc.safeData()
        val parsedStages = (d["stages"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            LessonPlanStage(
                stageKey = anyToCleanString(m["stageKey"]).ifBlank { "PREP" },
                titleBn = anyToCleanString(m["titleBn"]),
                titleEn = anyToCleanString(m["titleEn"]),
                durationMinutes = anyToCleanString(m["durationMinutes"]),
                teacherActivity = anyToCleanString(m["teacherActivity"]),
                studentActivity = anyToCleanString(m["studentActivity"])
            )
        }.orEmpty().ifEmpty { LessonPlanRecord.defaultEmptyStages() }

        val remIds = (d["remedialStudentIds"] as? List<*>)
            ?.map { anyToCleanString(it) }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val remNames = (d["remedialStudentNames"] as? List<*>)
            ?.map { anyToCleanString(it) }
            ?.filter { it.isNotBlank() }
            .orEmpty()

        return LessonPlanRecord(
            id = doc.id,
            schoolId = anyToCleanString(d["schoolId"]),
            classLevel = anyToCleanString(d["classLevel"]).ifBlank { "Class 1" },
            subjectName = anyToCleanString(d["subjectName"]),
            lessonTitle = anyToCleanString(d["lessonTitle"]),
            teacherName = anyToCleanString(d["teacherName"]),
            dateText = anyToCleanString(d["dateText"]),
            durationText = anyToCleanString(d["durationText"]),
            learningOutcomes = anyToCleanString(d["learningOutcomes"]),
            methodsTechniques = anyToCleanString(d["methodsTechniques"]),
            teachingAids = anyToCleanString(d["teachingAids"]),
            stages = parsedStages,
            remedialMinutes = anyToCleanString(d["remedialMinutes"]),
            remedialNotes = anyToCleanString(d["remedialNotes"]),
            remedialStudentIds = remIds,
            remedialStudentNames = remNames,
            updatedAtMs = anyToLong(d["updatedAtMs"], 0L)
        )
    }

    fun parseSmartNotificationItem(doc: DocumentSnapshot): SmartNotificationItem? {
        if (!doc.exists()) return null
        val d = doc.safeData()
        return SmartNotificationItem(
            id = doc.id,
            schoolId = anyToCleanString(d["schoolId"]),
            recipientRole = anyToCleanString(d["recipientRole"]).ifBlank { NotificationRecipientRoles.ADMIN },
            recipientPhone = anyToCleanString(d["recipientPhone"]),
            category = anyToCleanString(d["category"]).ifBlank { NotificationCategories.NOTICE },
            titleBn = anyToCleanString(d["titleBn"]),
            titleEn = anyToCleanString(d["titleEn"]),
            bodyBn = anyToCleanString(d["bodyBn"]),
            bodyEn = anyToCleanString(d["bodyEn"]),
            relatedStudentId = anyToCleanString(d["relatedStudentId"]),
            relatedNoticeId = anyToCleanString(d["relatedNoticeId"]),
            acknowledgedByGuardian = anyToBool(d["acknowledgedByGuardian"], false),
            acknowledgedByName = anyToCleanString(d["acknowledgedByName"]),
            acknowledgedAtMs = anyToLong(d["acknowledgedAtMs"], 0L),
            createdAtMs = anyToLong(d["createdAtMs"], doc.safeTimestamp("createdAt")?.seconds?.times(1000L) ?: 0L),
            appUpdatedAtMs = anyToLong(d["appUpdatedAtMs"], 0L)
        )
    }

    fun parseDpeHolidayEntry(doc: DocumentSnapshot): DpeHolidayEntry? {
        if (!doc.exists()) return null
        val d = doc.safeData()
        val start = anyToCleanString(d["startDate"]).ifBlank { anyToCleanString(d["date"]) }
        if (start.isBlank()) return null
        return DpeHolidayEntry(
            id = doc.id,
            schoolId = anyToCleanString(d["schoolId"]),
            titleBn = anyToCleanString(d["titleBn"]).ifBlank { anyToCleanString(d["title"]) },
            titleEn = anyToCleanString(d["titleEn"]).ifBlank { anyToCleanString(d["title"]) },
            startDate = start,
            endDate = anyToCleanString(d["endDate"]).ifBlank { start },
            category = anyToCleanString(d["category"]).ifBlank { "DPE_HOLIDAY" },
            createdByName = anyToCleanString(d["createdByName"]),
            updatedAtMs = anyToLong(d["updatedAtMs"], 0L)
        )
    }

    fun parseTeacherLeaveProxyRecord(doc: DocumentSnapshot): TeacherLeaveProxyRecord? {
        if (!doc.exists()) return null
        val d = doc.safeData()
        val dateIso = anyToCleanString(d["dateIso"])
        val absentName = anyToCleanString(d["absentTeacherName"])
        if (dateIso.isBlank() || absentName.isBlank()) return null
        return TeacherLeaveProxyRecord(
            id = doc.id,
            schoolId = anyToCleanString(d["schoolId"]),
            dateIso = dateIso,
            absentTeacherName = absentName,
            absentTeacherPhone = anyToCleanString(d["absentTeacherPhone"]),
            leaveType = anyToCleanString(d["leaveType"]).ifBlank { "CASUAL" },
            reason = anyToCleanString(d["reason"]),
            proxyAssignments = anyToStringMap(d["proxyAssignments"]),
            updatedByName = anyToCleanString(d["updatedByName"]),
            updatedAtMs = anyToLong(d["updatedAtMs"], 0L)
        )
    }

    fun parseSchoolLifePhotoRecord(doc: DocumentSnapshot): SchoolLifePhotoRecord? {
        if (!doc.exists()) return null
        val d = doc.safeData()
        val driveId = anyToCleanString(d["driveFileId"])
        val imageUrl = anyToCleanString(d["imageUrl"])
        if (driveId.isBlank() && imageUrl.isBlank()) return null
        return SchoolLifePhotoRecord(
            id = doc.id,
            schoolId = anyToCleanString(d["schoolId"]),
            title = anyToCleanString(d["title"]).ifBlank { "বিদ্যালয় কার্যক্রম" },
            caption = anyToCleanString(d["caption"]),
            eventDate = anyToCleanString(d["eventDate"]),
            driveFileId = driveId,
            imageUrl = imageUrl,
            uploadedByName = anyToCleanString(d["uploadedByName"]),
            createdAtMs = anyToLong(d["createdAtMs"], doc.safeTimestamp("createdAt")?.seconds?.times(1000L) ?: 0L)
        )
    }

    fun parseMasterSchoolRequest(doc: DocumentSnapshot): MasterSchoolRequestRecord? {
        if (!doc.exists()) return null
        val d = doc.safeData()
        val schoolId = anyToCleanString(d["schoolId"])
        if (schoolId.isBlank()) return null
        val pinTs = doc.safeTimestamp("pinIssuedAt")
        val reqTs = doc.safeTimestamp("requestedAt")
        val updTs = doc.safeTimestamp("updatedAt")
        return MasterSchoolRequestRecord(
            requestId = anyToCleanString(d["requestId"]).ifBlank { doc.id },
            requestType = MasterRequestTypes.normalize(anyToCleanString(d["requestType"])),
            schoolId = schoolId,
            schoolName = anyToCleanString(d["schoolName"]),
            emisCode = anyToCleanString(d["emisCode"]),
            upazilaDistrict = anyToCleanString(d["upazilaDistrict"]),
            adminName = anyToCleanString(d["adminName"]),
            adminPhone = anyToCleanString(d["adminPhone"]),
            normalizedDigits = anyToCleanString(d["normalizedDigits"]),
            status = MasterRequestStatuses.normalize(anyToCleanString(d["status"])),
            oneTimePinHash = anyToCleanString(d["oneTimePinHash"]),
            oneTimePinUsed = anyToBool(d["oneTimePinUsed"], false),
            pinIssuedAt = pinTs,
            pinIssuedAtMs = pinTs?.toDate()?.time ?: anyToLong(d["pinIssuedAtMs"], 0L),
            pinExpiresAtMs = anyToLong(d["pinExpiresAtMs"], 0L),
            issuedByName = anyToCleanString(d["issuedByName"]),
            requestedAt = reqTs,
            lastRequestedAtMs = anyToLong(d["lastRequestedAtMs"], reqTs?.toDate()?.time ?: 0L),
            resetCount24h = anyToLong(d["resetCount24h"], 0L).toInt(),
            windowStartMs = anyToLong(d["windowStartMs"], 0L),
            appVersion = anyToCleanString(d["appVersion"]),
            updatedAtMs = updTs?.toDate()?.time ?: anyToLong(d["updatedAtMs"], 0L)
        )
    }

    fun parseManagedSchoolRegistry(doc: DocumentSnapshot): ManagedSchoolRegistryEntry? {
        if (!doc.exists()) return null
        val d = doc.safeData()
        val sId = anyToCleanString(d["schoolId"]).ifBlank { doc.id }
        if (sId.isBlank()) return null
        val isMaster = anyToBool(d["isMasterSchool"], SchoolDefaults.isMasterSchool(sId)) ||
            SchoolDefaults.isMasterSchool(sId)
        val rawRegEmis = anyToCleanString(d["emisCode"])
        val safeRegEmis = if (!isMaster && SchoolDefaults.isReservedMasterEmis(rawRegEmis)) "" else rawRegEmis
        return ManagedSchoolRegistryEntry(
            schoolId = sId,
            displaySchoolCode = sId,
            schoolName = anyToCleanString(d["schoolName"]).ifBlank { sId },
            emisCode = safeRegEmis,
            upazilaDistrict = anyToCleanString(d["upazilaDistrict"]),
            adminName = anyToCleanString(d["adminName"]),
            adminPhone = anyToCleanString(d["adminPhone"]),
            schoolStatus = if (isMaster) SchoolStatusValues.ACTIVE else SchoolStatusValues.normalize(anyToCleanString(d["schoolStatus"])),
            isMasterSchool = isMaster,
            archivedAtMs = if (isMaster) 0L else anyToLong(d["archivedAtMs"], 0L),
            statusUpdatedBy = anyToCleanString(d["statusUpdatedBy"]),
            appVersion = anyToCleanString(d["appVersion"]),
            updatedAtMs = doc.safeTimestamp("updatedAt")?.toDate()?.time ?: 0L
        )
    }

    fun parseDailyDiaryRecord(doc: DocumentSnapshot): DailyDiaryRecord? {
        if (!doc.exists()) return null
        val d = doc.safeData()
        val title = anyToCleanString(d["title"]).trim()
        val body = anyToCleanString(d["body"]).trim()
        if (title.isBlank() && body.isBlank()) return null
        val scope = DailyDiaryScopes.normalize(anyToCleanString(d["scope"]))
        val targets = (d["targetStudentIds"] as? List<*>)
            ?.mapNotNull { anyToCleanString(it).trim().takeIf(String::isNotBlank) }
            ?.distinct()
            .orEmpty()
        val seenRaw = d["seenByStudentIds"] as? Map<*, *>
        val seenMap = LinkedHashMap<String, Long>()
        seenRaw?.forEach { (k, v) ->
            val key = k?.toString()?.trim().orEmpty()
            val ts = anyToLong(v, 0L)
            if (key.isNotEmpty() && ts > 0L) {
                seenMap[key] = ts
            }
        }
        val createdFallback = doc.safeTimestamp("createdAt")?.toDate()?.time ?: 0L
        val updatedFallback = doc.safeTimestamp("updatedAt")?.toDate()?.time ?: 0L
        return DailyDiaryRecord(
            id = doc.id,
            schoolId = anyToCleanString(d["schoolId"]).trim(),
            scope = scope,
            academicYear = anyToLong(d["academicYear"], 2026L),
            className = anyToCleanString(d["className"]).trim(),
            section = anyToCleanString(d["section"]).trim(),
            subject = anyToCleanString(d["subject"]).trim(),
            date = anyToCleanString(d["date"]).trim(),
            title = title,
            body = body,
            targetStudentIds = if (scope == DailyDiaryScopes.STUDENT) targets else emptyList(),
            postedBy = anyToCleanString(d["postedBy"]).trim(),
            postedByUid = anyToCleanString(d["postedByUid"]).trim(),
            postedByRole = com.example.data.model.DailyDiaryRoles.normalize(anyToCleanString(d["postedByRole"])),
            postedByPhone = anyToCleanString(d["postedByPhone"]).trim(),
            postedByDeviceId = anyToCleanString(d["postedByDeviceId"]).trim(),
            seenByStudentIds = seenMap,
            appVersion = anyToCleanString(d["appVersion"]).trim(),
            createdAtMs = anyToLong(d["createdAtMs"], createdFallback),
            updatedAtMs = anyToLong(d["updatedAtMs"], updatedFallback)
        )
    }
}
