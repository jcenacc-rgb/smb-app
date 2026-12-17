package com.example.data.model

import androidx.compose.runtime.Immutable
import com.google.firebase.firestore.FieldValue
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Version stamping & server-enforced upgrade gate for Admin writes.
 * All writes initiated by an Admin stamp `appVersion = "v2_secure"` and `updatedByRole = "admin"`.
 * If the workspace sets a `minRequiredAppVersion` (or higher version tag) above `SUPPORTED_VERSION_RANK`,
 * the client displays an update banner and blocks mutations until updated.
 */
object WriteVersionGuard {
    const val APP_WRITE_VERSION = "v2_secure"
    const val UPDATED_BY_ROLE_ADMIN = "admin"
    const val SUPPORTED_VERSION_RANK = 2

    fun parseVersionRank(rawVersion: String?): Int {
        val clean = rawVersion?.trim()?.lowercase(Locale.US).orEmpty()
        if (clean.isBlank()) return 0
        val match = Regex("""v?(\d+)""").find(clean)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    }

    fun isClientOutdated(workspace: SchoolWorkspace?): Boolean {
        if (workspace == null) return false
        val requiredTag = workspace.minRequiredAppVersion.trim()
        if (requiredTag.isNotBlank() && parseVersionRank(requiredTag) > SUPPORTED_VERSION_RANK) {
            return true
        }
        val workspaceTag = workspace.appVersion.trim()
        if (workspaceTag.isNotBlank() && parseVersionRank(workspaceTag) > SUPPORTED_VERSION_RANK) {
            return true
        }
        return false
    }

    fun adminWriteStamp(includeRole: Boolean = true): Map<String, Any> = buildMap {
        put("appVersion", APP_WRITE_VERSION)
        if (includeRole) {
            put("updatedByRole", UPDATED_BY_ROLE_ADMIN)
        }
    }
}

// ─────────────────────────── DPE HOLIDAY CALENDAR & LIVE OPEN/CLOSED EVALUATOR ───────────────────────────

@Immutable
data class DpeHolidayEntry(
    val id: String = "",
    val schoolId: String = "",
    val titleBn: String = "",
    val titleEn: String = "",
    val startDate: String = "", // YYYY-MM-DD
    val endDate: String = "",   // YYYY-MM-DD (blank -> single day)
    val category: String = "DPE_HOLIDAY",
    val createdByName: String = "",
    val updatedAtMs: Long = 0L
) {
    fun effectiveEndDate(): String = endDate.trim().ifBlank { startDate.trim() }

    fun displayTitle(isBangla: Boolean): String =
        if (isBangla) titleBn.ifBlank { titleEn } else titleEn.ifBlank { titleBn }

    fun coversDate(dateIso: String): Boolean {
        val target = HolidayCalendarEvaluator.normalizeIsoDate(dateIso) ?: return false
        val start = HolidayCalendarEvaluator.normalizeIsoDate(startDate) ?: return false
        val end = HolidayCalendarEvaluator.normalizeIsoDate(effectiveEndDate()) ?: start
        val low = minOf(start, end)
        val high = maxOf(start, end)
        return target >= low && target <= high
    }

    fun toWriteMap(targetSchoolId: String, actorName: String, includeCreatedAt: Boolean = false): Map<String, Any> = buildMap {
        put("schoolId", normalizeSchoolId(targetSchoolId).take(32))
        put("titleBn", titleBn.trim().ifBlank { titleEn.trim().ifBlank { "সরকারি ছুটি" } }.take(200))
        put("titleEn", titleEn.trim().ifBlank { titleBn.trim().ifBlank { "DPE Holiday" } }.take(200))
        put("startDate", (HolidayCalendarEvaluator.normalizeIsoDate(startDate) ?: startDate.trim()).take(16))
        put("endDate", (HolidayCalendarEvaluator.normalizeIsoDate(effectiveEndDate()) ?: startDate.trim()).take(16))
        put("category", category.trim().ifBlank { "DPE_HOLIDAY" }.take(40))
        put("createdByName", actorName.trim().ifBlank { "Admin" }.take(100))
        put("updatedAtMs", System.currentTimeMillis())
        put("appVersion", WriteVersionGuard.APP_WRITE_VERSION)
        put("updatedByRole", WriteVersionGuard.UPDATED_BY_ROLE_ADMIN)
        if (includeCreatedAt) {
            put("createdAt", FieldValue.serverTimestamp())
        }
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Immutable
data class SchoolOpenStatus(
    val dateIso: String,
    val isOpen: Boolean,
    val isWeeklyHoliday: Boolean,
    val holidayReasonBn: String = "",
    val holidayReasonEn: String = ""
) {
    fun badgeText(isBangla: Boolean): String = if (isOpen) {
        if (isBangla) "🟢 আজ বিদ্যালয় খোলা" else "🟢 School Open Today"
    } else {
        val reason = if (isBangla) holidayReasonBn.ifBlank { holidayReasonEn } else holidayReasonEn.ifBlank { holidayReasonBn }
        if (isBangla) {
            if (reason.isNotBlank()) "🔴 আজ বিদ্যালয় বন্ধ — $reason" else "🔴 আজ বিদ্যালয় বন্ধ"
        } else {
            if (reason.isNotBlank()) "🔴 School Closed Today — $reason" else "🔴 School Closed Today"
        }
    }
}

object HolidayCalendarEvaluator {
    private val DHAKA_TZ: TimeZone = TimeZone.getTimeZone("Asia/Dhaka")

    fun todayDhakaIso(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(DHAKA_TZ, Locale.US)
        cal.timeInMillis = nowMs
        return formatCalIso(cal)
    }

    fun formatCalIso(cal: Calendar): String {
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
    }

    fun normalizeIsoDate(raw: String?): String? {
        val clean = raw?.trim().orEmpty()
        if (clean.isBlank()) return null
        // YYYY-MM-DD or YYYY/MM/DD
        Regex("""^(\d{4})[-/](\d{1,2})[-/](\d{1,2})$""").matchEntire(clean)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return null
            val mo = m.groupValues[2].toIntOrNull() ?: return null
            val d = m.groupValues[3].toIntOrNull() ?: return null
            if (mo in 1..12 && d in 1..31) {
                return String.format(Locale.US, "%04d-%02d-%02d", y, mo, d)
            }
        }
        // DD-MM-YYYY or DD/MM/YYYY
        Regex("""^(\d{1,2})[-/](\d{1,2})[-/](\d{4})$""").matchEntire(clean)?.let { m ->
            val d = m.groupValues[1].toIntOrNull() ?: return null
            val mo = m.groupValues[2].toIntOrNull() ?: return null
            val y = m.groupValues[3].toIntOrNull() ?: return null
            if (mo in 1..12 && d in 1..31) {
                return String.format(Locale.US, "%04d-%02d-%02d", y, mo, d)
            }
        }
        return null
    }

    fun calendarForIsoDhaka(dateIso: String): Calendar? {
        val norm = normalizeIsoDate(dateIso) ?: return null
        val parts = norm.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        return Calendar.getInstance(DHAKA_TZ, Locale.US).apply {
            clear()
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, m - 1)
            set(Calendar.DAY_OF_MONTH, d)
            set(Calendar.HOUR_OF_DAY, 12)
        }
    }

    fun evaluateDate(
        dateIso: String,
        holidays: List<DpeHolidayEntry>
    ): SchoolOpenStatus {
        val norm = normalizeIsoDate(dateIso) ?: todayDhakaIso()
        val cal = calendarForIsoDhaka(norm)
        val dow = cal?.get(Calendar.DAY_OF_WEEK) ?: Calendar.SUNDAY
        if (dow == Calendar.FRIDAY) {
            return SchoolOpenStatus(
                dateIso = norm,
                isOpen = false,
                isWeeklyHoliday = true,
                holidayReasonBn = "সাপ্তাহিক ছুটি (শুক্রবার)",
                holidayReasonEn = "Weekly Holiday (Friday)"
            )
        }
        if (dow == Calendar.SATURDAY) {
            return SchoolOpenStatus(
                dateIso = norm,
                isOpen = false,
                isWeeklyHoliday = true,
                holidayReasonBn = "সাপ্তাহিক ছুটি (শনিবার)",
                holidayReasonEn = "Weekly Holiday (Saturday)"
            )
        }
        val matched = holidays.firstOrNull { it.coversDate(norm) }
        if (matched != null) {
            return SchoolOpenStatus(
                dateIso = norm,
                isOpen = false,
                isWeeklyHoliday = false,
                holidayReasonBn = matched.titleBn.ifBlank { matched.titleEn }.ifBlank { "সরকারি/ডিপিই ছুটি" },
                holidayReasonEn = matched.titleEn.ifBlank { matched.titleBn }.ifBlank { "DPE Holiday" }
            )
        }
        return SchoolOpenStatus(
            dateIso = norm,
            isOpen = true,
            isWeeklyHoliday = false
        )
    }

    /**
     * Parses CSV, TSV, JSON array, or plain text lines into normalized DPE Holiday entries.
     * Supports:
     * - `2026-02-21,আন্তর্জাতিক মাতৃভাষা দিবস`
     * - `2026-03-17,2026-03-26,পবিত্র ঈদুল ফিতর`
     * - `2026-03-26 - স্বাধীনতা ও জাতীয় দিবস`
     * - `2026-03-17 to 2026-03-26 | ঈদ ছুটি`
     * - JSON objects containing `"date"`/`"startDate"`, `"endDate"`, `"titleBn"`/`"title"`
     */
    fun parseHolidaysFromCsvOrText(
        rawInput: String,
        schoolId: String,
        actorName: String = "Admin"
    ): List<DpeHolidayEntry> {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return emptyList()
        val out = mutableListOf<DpeHolidayEntry>()
        val cleanSchool = normalizeSchoolId(schoolId)

        if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
            val objRegex = Regex("""\{([^{}]*)\}""")
            objRegex.findAll(trimmed).forEach { match ->
                val body = match.groupValues[1]
                fun extractField(vararg keys: String): String {
                    for (k in keys) {
                        val r = Regex("""["']$k["']\s*:\s*["']([^"']*)["']""")
                        r.find(body)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
                    }
                    return ""
                }
                val sRaw = extractField("startDate", "date", "from")
                val eRaw = extractField("endDate", "to").ifBlank { sRaw }
                val titleBn = extractField("titleBn", "title", "reason", "name")
                val titleEn = extractField("titleEn", "title", "reason", "name")
                val startIso = normalizeIsoDate(sRaw)
                val endIso = normalizeIsoDate(eRaw) ?: startIso
                if (startIso != null && (titleBn.isNotBlank() || titleEn.isNotBlank())) {
                    val docId = docIdForHoliday(startIso, endIso ?: startIso, titleBn.ifBlank { titleEn })
                    out += DpeHolidayEntry(
                        id = docId,
                        schoolId = cleanSchool,
                        titleBn = titleBn.ifBlank { titleEn },
                        titleEn = titleEn.ifBlank { titleBn },
                        startDate = startIso,
                        endDate = endIso ?: startIso,
                        createdByName = actorName
                    )
                }
            }
            if (out.isNotEmpty()) return out.distinctBy { it.id }
        }

        trimmed.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .forEachIndexed { idx, line ->
                if (idx == 0 && (line.lowercase(Locale.US).startsWith("date") || line.lowercase(Locale.US).startsWith("start"))) {
                    return@forEachIndexed
                }
                val csvCols = when {
                    line.contains("\t") -> line.split("\t").map { it.trim().trim('"') }
                    line.contains(",") -> line.split(",").map { it.trim().trim('"') }
                    line.contains("|") -> line.split("|").map { it.trim() }
                    else -> emptyList()
                }
                if (csvCols.size >= 2) {
                    val d1 = normalizeIsoDate(csvCols[0])
                    if (d1 != null) {
                        val d2 = normalizeIsoDate(csvCols[1])
                        if (d2 != null && csvCols.size >= 3) {
                            val title = csvCols.drop(2).joinToString(" ").trim()
                            if (title.isNotBlank()) {
                                out += DpeHolidayEntry(
                                    id = docIdForHoliday(d1, d2, title),
                                    schoolId = cleanSchool,
                                    titleBn = title,
                                    titleEn = title,
                                    startDate = d1,
                                    endDate = d2,
                                    createdByName = actorName
                                )
                                return@forEachIndexed
                            }
                        } else {
                            val title = csvCols.drop(1).joinToString(" ").trim()
                            if (title.isNotBlank()) {
                                out += DpeHolidayEntry(
                                    id = docIdForHoliday(d1, d1, title),
                                    schoolId = cleanSchool,
                                    titleBn = title,
                                    titleEn = title,
                                    startDate = d1,
                                    endDate = d1,
                                    createdByName = actorName
                                )
                                return@forEachIndexed
                            }
                        }
                    }
                }
                val dateMatches = Regex("""(\d{4}[-/]\d{1,2}[-/]\d{1,2}|\d{1,2}[-/]\d{1,2}[-/]\d{4})""").findAll(line).toList()
                if (dateMatches.isNotEmpty()) {
                    val startIso = normalizeIsoDate(dateMatches.first().value)
                    val endIso = if (dateMatches.size >= 2) normalizeIsoDate(dateMatches[1].value) ?: startIso else startIso
                    val lastEnd = dateMatches.last().range.last + 1
                    val title = line.substring(lastEnd)
                        .trim()
                        .trimStart('-', ':', '|', ',', '–', '—')
                        .trim()
                        .ifBlank { "সরকারি ছুটি" }
                    if (startIso != null) {
                        out += DpeHolidayEntry(
                            id = docIdForHoliday(startIso, endIso ?: startIso, title),
                            schoolId = cleanSchool,
                            titleBn = title,
                            titleEn = title,
                            startDate = startIso,
                            endDate = endIso ?: startIso,
                            createdByName = actorName
                        )
                    }
                }
            }
        return out.distinctBy { it.id }
    }

    fun formatUtcMillisToIso(utcMillis: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US)
        cal.timeInMillis = utcMillis
        return formatCalIso(cal)
    }

    /**
     * Parses structured spreadsheet tables (e.g. from Excel .xlsx or CSV sheets) into DpeHolidayEntry records.
     * Supports header-driven columns (`Start Date`/`Date`, `End Date`, `Title BN`/`Reason`, `Title EN`) as well
     * as headerless rows starting with valid dates.
     */
    fun parseHolidaysFromTables(
        sheets: List<Pair<String, List<List<String>>>>,
        schoolId: String,
        actorName: String = "Admin"
    ): List<DpeHolidayEntry> {
        val cleanSchool = normalizeSchoolId(schoolId)
        val out = mutableListOf<DpeHolidayEntry>()
        sheets.forEach { (sheetName, rows) ->
            if (rows.isEmpty()) return@forEach
            val isOfficeSetupSheet = sheetName.contains("Config", ignoreCase = true) ||
                sheetName.contains("Office_Setup", ignoreCase = true)
            // Find header row in first 5 rows
            var headerIdx = -1
            var startCol = -1
            var endCol = -1
            var titleBnCol = -1
            var titleEnCol = -1
            var categoryCol = -1
            var typeCol = -1

            for (rIdx in 0 until minOf(rows.size, 6)) {
                val r = rows[rIdx]
                r.forEachIndexed { cIdx, cell ->
                    val lc = cell.trim().lowercase(Locale.US)
                    if (lc.isBlank()) return@forEachIndexed
                    when {
                        lc == "type" || lc == "record type" -> typeCol = cIdx
                        lc.contains("start") || lc == "from" || lc == "from date" || lc == "date" || lc == "তারিখ" || lc == "শুরুর তারিখ" ->
                            if (startCol < 0) startCol = cIdx
                        lc.contains("end") || lc == "to" || lc == "to date" || lc == "শেষ তারিখ" ->
                            if (endCol < 0) endCol = cIdx
                        lc.contains("title bn") || lc.contains("bangla") || lc.contains("reason") || lc.contains("ছুটির কারণ") || lc == "ছুটি" ->
                            if (titleBnCol < 0) titleBnCol = cIdx
                        lc.contains("title en") || lc.contains("english") ->
                            if (titleEnCol < 0) titleEnCol = cIdx
                        lc == "title" || lc == "holiday" || lc == "name" || lc == "description" ->
                            if (titleBnCol < 0) titleBnCol = cIdx else if (titleEnCol < 0) titleEnCol = cIdx
                        lc == "category" -> categoryCol = cIdx
                    }
                }
                if (startCol >= 0 && (titleBnCol >= 0 || titleEnCol >= 0)) {
                    headerIdx = rIdx
                    break
                } else {
                    startCol = -1; endCol = -1; titleBnCol = -1; titleEnCol = -1; categoryCol = -1; typeCol = -1
                }
            }

            if (headerIdx >= 0) {
                for (rIdx in (headerIdx + 1) until rows.size) {
                    val row = rows[rIdx]
                    if (isOfficeSetupSheet && typeCol >= 0) {
                        val tVal = row.getOrNull(typeCol)?.trim().orEmpty()
                        if (!tVal.equals("DPE_HOLIDAY", ignoreCase = true) && !tVal.equals("HOLIDAY", ignoreCase = true)) {
                            continue
                        }
                    }
                    val startIso = normalizeIsoDate(row.getOrNull(startCol)) ?: continue
                    val endIso = normalizeIsoDate(row.getOrNull(endCol)) ?: startIso
                    val rawBn = row.getOrNull(titleBnCol)?.trim().orEmpty()
                    val rawEn = row.getOrNull(titleEnCol)?.trim().orEmpty()
                    val titleBn = rawBn.ifBlank { rawEn }.ifBlank { "সরকারি ছুটি" }
                    val titleEn = rawEn.ifBlank { rawBn }.ifBlank { "DPE Holiday" }
                    val category = row.getOrNull(categoryCol)?.trim()?.ifBlank { "DPE_HOLIDAY" } ?: "DPE_HOLIDAY"
                    out += DpeHolidayEntry(
                        id = docIdForHoliday(startIso, endIso, titleBn),
                        schoolId = cleanSchool,
                        titleBn = titleBn,
                        titleEn = titleEn,
                        startDate = startIso,
                        endDate = endIso,
                        category = category,
                        createdByName = actorName
                    )
                }
            } else if (!isOfficeSetupSheet) {
                // Headerless spreadsheet fallback: parse row text lines
                val joined = rows.joinToString("\n") { r -> r.filter { it.isNotBlank() }.joinToString(",") }
                out += parseHolidaysFromCsvOrText(joined, cleanSchool, actorName)
            }
        }
        return out.distinctBy { it.id }
    }

    fun docIdForHoliday(startIso: String, endIso: String, title: String): String {
        val s = startIso.replace("-", "")
        val e = endIso.replace("-", "")
        val slug = title.trim().lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(24)
            .ifBlank { Math.abs(title.hashCode()).toString() }
        return "hol_${s}_${e}_${slug}".take(80)
    }
}

// ─────────────────────────── TEACHER LEAVE & PROXY CLASS ALLOCATION ───────────────────────────

object LeaveTypes {
    const val CASUAL = "CASUAL"
    const val SICK = "SICK"
    const val TRAINING = "TRAINING"
    const val OFFICIAL = "OFFICIAL"
    const val ABSENT = "ABSENT"

    val ALL = listOf(CASUAL, SICK, TRAINING, OFFICIAL, ABSENT)

    fun label(type: String, isBangla: Boolean): String = when (type.uppercase(Locale.US)) {
        CASUAL -> if (isBangla) "নৈমিত্তিক ছুটি" else "Casual Leave"
        SICK -> if (isBangla) "অসুস্থতাজনিত ছুটি" else "Sick Leave"
        TRAINING -> if (isBangla) "প্রশিক্ষণ / ওয়ার্কশপ" else "Training"
        OFFICIAL -> if (isBangla) "দাপ্তরিক কাজ" else "Official Duty"
        else -> if (isBangla) "অনুপস্থিত" else "Absent"
    }
}

@Immutable
data class TeacherLeaveProxyRecord(
    val id: String = "",
    val schoolId: String = "",
    val dateIso: String = "", // YYYY-MM-DD
    val absentTeacherName: String = "",
    val absentTeacherPhone: String = "",
    val leaveType: String = LeaveTypes.CASUAL,
    val reason: String = "",
    val proxyAssignments: Map<String, String> = emptyMap(), // "Class 3|1" -> "Proxy Teacher Name"
    val updatedByName: String = "",
    val updatedAtMs: Long = 0L
) {
    fun toWriteMap(targetSchoolId: String, actorName: String, includeCreatedAt: Boolean = false): Map<String, Any> = buildMap {
        put("schoolId", normalizeSchoolId(targetSchoolId).take(32))
        put("dateIso", (HolidayCalendarEvaluator.normalizeIsoDate(dateIso) ?: HolidayCalendarEvaluator.todayDhakaIso()).take(16))
        put("absentTeacherName", absentTeacherName.trim().take(120))
        put("absentTeacherPhone", absentTeacherPhone.trim().take(30))
        put("leaveType", leaveType.trim().ifBlank { LeaveTypes.CASUAL }.take(30))
        put("reason", reason.trim().take(300))
        put("proxyAssignments", proxyAssignments.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .take(50)
            .associate { it.key.trim().take(80) to it.value.trim().take(120) })
        put("updatedByName", actorName.trim().ifBlank { "Admin" }.take(100))
        put("updatedAtMs", System.currentTimeMillis())
        put("appVersion", WriteVersionGuard.APP_WRITE_VERSION)
        put("updatedByRole", WriteVersionGuard.UPDATED_BY_ROLE_ADMIN)
        if (includeCreatedAt) {
            put("createdAt", FieldValue.serverTimestamp())
        }
        put("updatedAt", FieldValue.serverTimestamp())
    }

    companion object {
        fun buildDocId(dateIso: String, teacherName: String, phone: String): String {
            val d = (HolidayCalendarEvaluator.normalizeIsoDate(dateIso) ?: dateIso).replace("-", "")
            val idPart = PinSecurityHelper.canonicalPhoneDigits(phone).ifBlank {
                teacherName.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").take(24)
            }.ifBlank { Math.abs(teacherName.hashCode()).toString() }
            return "lv_${d}_${idPart}".take(80)
        }
    }
}

@Immutable
data class AffectedRoutinePeriod(
    val slotKey: String,
    val classLevel: String,
    val shiftLabel: String,
    val periodNumber: Int,
    val timeRange: String,
    val subjectName: String,
    val absentTeacherName: String,
    val assignedProxyTeacher: String,
    val leaveDocId: String
)

object ProxyAllocationHelper {
    fun slotKey(classLevel: String, periodNumber: Int): String =
        "${classLevel.trim()}|$periodNumber"

    fun dayKeyForDateIso(dateIso: String): String {
        val cal = HolidayCalendarEvaluator.calendarForIsoDhaka(dateIso) ?: return "SUN"
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SUNDAY -> "SUN"
            Calendar.MONDAY -> "MON"
            Calendar.TUESDAY -> "TUE"
            Calendar.WEDNESDAY -> "WED"
            Calendar.THURSDAY -> "THU"
            Calendar.FRIDAY -> "FRI"
            Calendar.SATURDAY -> "SAT"
            else -> "SUN"
        }
    }

    fun namesMatch(a: String, b: String): Boolean {
        val na = a.trim().lowercase(Locale.ROOT)
        val nb = b.trim().lowercase(Locale.ROOT)
        if (na.length < 2 || nb.length < 2) return false
        return na == nb || na.contains(nb) || nb.contains(na)
    }

    fun findAffectedPeriodsForLeaves(
        routines: List<SchoolRoutineDoc>,
        leaves: List<TeacherLeaveProxyRecord>,
        dateIso: String
    ): List<AffectedRoutinePeriod> {
        val normDate = HolidayCalendarEvaluator.normalizeIsoDate(dateIso) ?: return emptyList()
        val dayKey = dayKeyForDateIso(normDate)
        if (dayKey == "FRI" || dayKey == "SAT") return emptyList()
        val dayLeaves = leaves.filter { HolidayCalendarEvaluator.normalizeIsoDate(it.dateIso) == normDate }
        if (dayLeaves.isEmpty()) return emptyList()

        val result = mutableListOf<AffectedRoutinePeriod>()
        routines.forEach { routine ->
            routine.dayPeriods(dayKey).forEach { slot ->
                if (slot.isBreak || slot.teacherName.isBlank()) return@forEach
                val matchingLeave = dayLeaves.firstOrNull { lv ->
                    namesMatch(lv.absentTeacherName, slot.teacherName)
                }
                if (matchingLeave != null) {
                    val sKey = slotKey(routine.classLevel, slot.periodNumber)
                    result += AffectedRoutinePeriod(
                        slotKey = sKey,
                        classLevel = routine.classLevel,
                        shiftLabel = routine.shiftLabel,
                        periodNumber = slot.periodNumber,
                        timeRange = slot.effectiveTimeRange(),
                        subjectName = slot.subjectName,
                        absentTeacherName = matchingLeave.absentTeacherName.ifBlank { slot.teacherName },
                        assignedProxyTeacher = matchingLeave.proxyAssignments[sKey].orEmpty(),
                        leaveDocId = matchingLeave.id
                    )
                }
            }
        }
        return result.sortedWith(compareBy({ ClassLevels.ALL.indexOf(it.classLevel) }, { it.periodNumber }))
    }

    fun presentTeachersForDate(
        allTeachers: List<SchoolTeacherMember>,
        leaves: List<TeacherLeaveProxyRecord>,
        dateIso: String
    ): List<SchoolTeacherMember> {
        val normDate = HolidayCalendarEvaluator.normalizeIsoDate(dateIso) ?: return allTeachers
        val dayLeaves = leaves.filter { HolidayCalendarEvaluator.normalizeIsoDate(it.dateIso) == normDate }
        return allTeachers.filter { member ->
            member.normalizedApprovalStatus() == TeacherApprovalStatuses.APPROVED &&
                dayLeaves.none { lv ->
                    (lv.absentTeacherPhone.isNotBlank() && member.phoneNumber.isNotBlank() &&
                        PinSecurityHelper.phonesEquivalent(lv.absentTeacherPhone, member.phoneNumber)) ||
                        namesMatch(lv.absentTeacherName, member.effectiveDisplayName()) ||
                        namesMatch(lv.absentTeacherName, member.name)
                }
        }
    }
}

// ─────────────────────────── SCHOOL LIFE PHOTO GALLERY (DRIVE + FIRESTORE) ───────────────────────────

@Immutable
data class SchoolLifePhotoRecord(
    val id: String = "",
    val schoolId: String = "",
    val title: String = "",
    val caption: String = "",
    val eventDate: String = "",
    val driveFileId: String = "",
    val imageUrl: String = "",
    val uploadedByName: String = "",
    val createdAtMs: Long = 0L
) {
    fun resolvedImageUrl(): String {
        val direct = imageUrl.trim()
        if (direct.isNotBlank()) return direct
        val fid = driveFileId.trim()
        return if (fid.isNotBlank()) "https://lh3.googleusercontent.com/d/$fid" else ""
    }

    fun toWriteMap(targetSchoolId: String, includeCreatedAt: Boolean = false): Map<String, Any> = buildMap {
        val fid = driveFileId.trim()
        val url = imageUrl.trim().ifBlank { if (fid.isNotBlank()) "https://lh3.googleusercontent.com/d/$fid" else "" }
        put("schoolId", normalizeSchoolId(targetSchoolId).take(32))
        put("title", title.trim().ifBlank { "বিদ্যালয় কার্যক্রম" }.take(160))
        put("caption", caption.trim().take(600))
        put("eventDate", (HolidayCalendarEvaluator.normalizeIsoDate(eventDate) ?: eventDate.trim()).take(30))
        put("driveFileId", fid.take(128))
        put("imageUrl", url.take(400))
        put("uploadedByName", uploadedByName.trim().ifBlank { "Admin" }.take(100))
        put("createdAtMs", if (createdAtMs > 0L) createdAtMs else System.currentTimeMillis())
        put("appVersion", WriteVersionGuard.APP_WRITE_VERSION)
        put("updatedByRole", WriteVersionGuard.UPDATED_BY_ROLE_ADMIN)
        if (includeCreatedAt) {
            put("createdAt", FieldValue.serverTimestamp())
        }
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

// ─────────────────────────── PERSISTENT UNDO & BATCH DRAFT PURE KOTLIN CODECS ───────────────────────────

data class PersistentUndoStudentState(
    val id: String,
    val uniqueStudentId: String = "",
    val academicYear: Long = 2026L,
    val classLevel: String = "",
    val rollNumber: String = "",
    val nextYearRollNumber: String = "",
    val promotionStatus: String = "Studying",
    val isDeleted: Boolean = false,
    val examResults: Map<String, String> = emptyMap()
)

data class PersistentUndoPayload(
    val snapshotId: String = "",
    val title: String = "",
    val actionType: String = "BULK_EDIT", // "CLASS_PROMOTION" | "BULK_EDIT"
    val schoolId: String = "",
    val sourceYear: Int = 2026,
    val targetYear: Int = 2026,
    val createdStudentIds: List<String> = emptyList(),
    val students: List<PersistentUndoStudentState> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * Pure Kotlin delimited/JSON-safe serializer for persistent Undo snapshots and unsaved Batch drafts,
 * requiring zero `org.json` / `android.*` runtime classes so it is 100% testable in pure JVM unit tests.
 */
object PersistentUndoCodec {
    private fun escape(raw: String): String = buildString(raw.length + 4) {
        raw.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    fun encode(payload: PersistentUndoPayload): String {
        val sb = StringBuilder()
        sb.append("{")
        sb.append("\"snapshotId\":\"").append(escape(payload.snapshotId)).append("\",")
        sb.append("\"title\":\"").append(escape(payload.title)).append("\",")
        sb.append("\"actionType\":\"").append(escape(payload.actionType)).append("\",")
        sb.append("\"schoolId\":\"").append(escape(payload.schoolId)).append("\",")
        sb.append("\"sourceYear\":").append(payload.sourceYear).append(",")
        sb.append("\"targetYear\":").append(payload.targetYear).append(",")
        sb.append("\"createdAtMs\":").append(payload.createdAtMs).append(",")
        sb.append("\"createdStudentIds\":[")
        payload.createdStudentIds.forEachIndexed { idx, cid ->
            if (idx > 0) sb.append(",")
            sb.append("\"").append(escape(cid)).append("\"")
        }
        sb.append("],\"students\":[")
        payload.students.forEachIndexed { idx, s ->
            if (idx > 0) sb.append(",")
            sb.append("{")
            sb.append("\"id\":\"").append(escape(s.id)).append("\",")
            sb.append("\"uniqueStudentId\":\"").append(escape(s.uniqueStudentId)).append("\",")
            sb.append("\"academicYear\":").append(s.academicYear).append(",")
            sb.append("\"classLevel\":\"").append(escape(s.classLevel)).append("\",")
            sb.append("\"rollNumber\":\"").append(escape(s.rollNumber)).append("\",")
            sb.append("\"nextYearRollNumber\":\"").append(escape(s.nextYearRollNumber)).append("\",")
            sb.append("\"promotionStatus\":\"").append(escape(s.promotionStatus)).append("\",")
            sb.append("\"isDeleted\":").append(s.isDeleted).append(",")
            sb.append("\"examResults\":{")
            s.examResults.entries.forEachIndexed { mIdx, (mk, mv) ->
                if (mIdx > 0) sb.append(",")
                sb.append("\"").append(escape(mk)).append("\":\"").append(escape(mv)).append("\"")
            }
            sb.append("}}")
        }
        sb.append("]}")
        return sb.toString()
    }

    fun decode(jsonStr: String): PersistentUndoPayload? {
        val raw = jsonStr.trim()
        if (!raw.startsWith("{")) return null
        return runCatching {
            val parser = SimpleJsonReader(raw)
            val root = parser.readObject()
            val createdIds = (root["createdStudentIds"] as? List<*>)
                ?.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }
                .orEmpty()
            val studentsList = (root["students"] as? List<*>)?.mapNotNull { item ->
                val m = item as? Map<*, *> ?: return@mapNotNull null
                val id = m["id"]?.toString().orEmpty()
                if (id.isBlank()) return@mapNotNull null
                val marksMap = (m["examResults"] as? Map<*, *>)?.entries
                    ?.mapNotNull { (k, v) ->
                        val ks = k?.toString().orEmpty()
                        val vs = v?.toString().orEmpty()
                        if (ks.isNotBlank()) ks to vs else null
                    }?.toMap().orEmpty()
                PersistentUndoStudentState(
                    id = id,
                    uniqueStudentId = m["uniqueStudentId"]?.toString().orEmpty(),
                    academicYear = (m["academicYear"] as? Number)?.toLong()
                        ?: m["academicYear"]?.toString()?.toLongOrNull() ?: 2026L,
                    classLevel = m["classLevel"]?.toString().orEmpty(),
                    rollNumber = m["rollNumber"]?.toString().orEmpty(),
                    nextYearRollNumber = m["nextYearRollNumber"]?.toString().orEmpty(),
                    promotionStatus = m["promotionStatus"]?.toString()?.ifBlank { "Studying" } ?: "Studying",
                    isDeleted = (m["isDeleted"] as? Boolean) ?: false,
                    examResults = marksMap
                )
            }.orEmpty()
            PersistentUndoPayload(
                snapshotId = root["snapshotId"]?.toString().orEmpty(),
                title = root["title"]?.toString().orEmpty(),
                actionType = root["actionType"]?.toString()?.ifBlank { "BULK_EDIT" } ?: "BULK_EDIT",
                schoolId = root["schoolId"]?.toString().orEmpty(),
                sourceYear = (root["sourceYear"] as? Number)?.toInt()
                    ?: root["sourceYear"]?.toString()?.toIntOrNull() ?: 2026,
                targetYear = (root["targetYear"] as? Number)?.toInt()
                    ?: root["targetYear"]?.toString()?.toIntOrNull() ?: 2026,
                createdStudentIds = createdIds,
                students = studentsList,
                createdAtMs = (root["createdAtMs"] as? Number)?.toLong() ?: 0L
            )
        }.getOrNull()
    }
}

object BatchDraftCodec {
    private fun escape(raw: String): String = buildString(raw.length + 4) {
        raw.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    fun encodeDraftMap(scopeKey: String, entries: Map<String, String>, savedAtMs: Long = System.currentTimeMillis()): String {
        val sb = StringBuilder()
        sb.append("{\"scopeKey\":\"").append(escape(scopeKey)).append("\",")
        sb.append("\"savedAtMs\":").append(savedAtMs).append(",\"entries\":{")
        entries.entries.forEachIndexed { idx, (k, v) ->
            if (idx > 0) sb.append(",")
            sb.append("\"").append(escape(k)).append("\":\"").append(escape(v)).append("\"")
        }
        sb.append("}}")
        return sb.toString()
    }

    fun decodeDraftMap(jsonStr: String): Pair<String, Map<String, String>>? {
        val raw = jsonStr.trim()
        if (!raw.startsWith("{")) return null
        return runCatching {
            val obj = SimpleJsonReader(raw).readObject()
            val scope = obj["scopeKey"]?.toString().orEmpty()
            val entries = (obj["entries"] as? Map<*, *>)?.entries
                ?.mapNotNull { (k, v) ->
                    val ks = k?.toString().orEmpty()
                    if (ks.isNotBlank()) ks to (v?.toString().orEmpty()) else null
                }?.toMap().orEmpty()
            scope to entries
        }.getOrNull()
    }
}

private class SimpleJsonReader(private val input: String) {
    private var idx = 0

    private fun skipWs() {
        while (idx < input.length && input[idx].isWhitespace()) idx++
    }

    fun readValue(): Any? {
        skipWs()
        if (idx >= input.length) return null
        return when (input[idx]) {
            '{' -> readObject()
            '[' -> readArray()
            '"' -> readString()
            't', 'f' -> readBoolean()
            'n' -> { idx += 4; null }
            else -> readNumber()
        }
    }

    fun readObject(): Map<String, Any?> {
        skipWs()
        if (idx >= input.length || input[idx] != '{') throw IllegalArgumentException("Expected {")
        idx++
        val map = LinkedHashMap<String, Any?>()
        skipWs()
        if (idx < input.length && input[idx] == '}') {
            idx++
            return map
        }
        while (idx < input.length) {
            skipWs()
            val key = readString()
            skipWs()
            if (idx < input.length && input[idx] == ':') idx++
            val value = readValue()
            map[key] = value
            skipWs()
            if (idx < input.length && input[idx] == ',') {
                idx++
            } else if (idx < input.length && input[idx] == '}') {
                idx++
                break
            } else {
                break
            }
        }
        return map
    }

    private fun readArray(): List<Any?> {
        skipWs()
        if (idx >= input.length || input[idx] != '[') throw IllegalArgumentException("Expected [")
        idx++
        val list = mutableListOf<Any?>()
        skipWs()
        if (idx < input.length && input[idx] == ']') {
            idx++
            return list
        }
        while (idx < input.length) {
            list += readValue()
            skipWs()
            if (idx < input.length && input[idx] == ',') {
                idx++
            } else if (idx < input.length && input[idx] == ']') {
                idx++
                break
            } else {
                break
            }
        }
        return list
    }

    private fun readString(): String {
        skipWs()
        if (idx >= input.length || input[idx] != '"') throw IllegalArgumentException("Expected \"")
        idx++
        val sb = StringBuilder()
        while (idx < input.length) {
            val c = input[idx++]
            if (c == '"') return sb.toString()
            if (c == '\\' && idx < input.length) {
                when (val esc = input[idx++]) {
                    '"', '\\', '/' -> sb.append(esc)
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> {
                        if (idx + 4 <= input.length) {
                            val code = input.substring(idx, idx + 4).toIntOrNull(16)
                            if (code != null) sb.append(code.toChar())
                            idx += 4
                        }
                    }
                    else -> sb.append(esc)
                }
            } else {
                sb.append(c)
            }
        }
        return sb.toString()
    }

    private fun readBoolean(): Boolean {
        return if (input.startsWith("true", idx)) {
            idx += 4; true
        } else {
            idx += 5; false
        }
    }

    private fun readNumber(): Number {
        val start = idx
        while (idx < input.length && (input[idx].isDigit() || input[idx] in listOf('-', '+', '.', 'e', 'E'))) {
            idx++
        }
        val numStr = input.substring(start, idx)
        return numStr.toLongOrNull() ?: numStr.toDoubleOrNull() ?: 0L
    }
}
