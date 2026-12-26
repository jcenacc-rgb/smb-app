package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import java.util.UUID

object SessionRoles {
    const val TEACHER = "TEACHER"
    const val GUARDIAN = "GUARDIAN"
}

data class LocalSchoolSession(
    val deviceId: String,
    val activeSchoolId: String,
    val teacherName: String,
    val teacherPhone: String,
    val recentSchools: List<String>,
    val selectedYear: Int,
    val upgradedNoticeMessage: String? = null,
    val role: String = SessionRoles.TEACHER,
    val guardianPhone: String = "",
    val guardianVerifiedStudentIds: List<String> = emptyList()
) {
    fun isGuardianMode(): Boolean = role == SessionRoles.GUARDIAN && activeSchoolId.isNotBlank()
}

object AppPreferences {
    private const val PREFS_NAME = "my_school_prefs"
    private const val AUTH_PREFS_NAME = "my_school_teacher_auth"
    private const val KEY_DEVICE_ID = "device_id"
    private const val KEY_ACTIVE_SCHOOL_ID = "active_school_id"
    private const val KEY_TEACHER_NAME = "teacher_name"
    private const val KEY_TEACHER_PHONE = "teacher_phone"
    private const val KEY_SESSION_ROLE = "session_role"
    private const val KEY_GUARDIAN_PHONE = "guardian_phone"
    private const val KEY_GUARDIAN_STUDENT_IDS = "guardian_verified_student_ids"
    private const val KEY_RECENT_SCHOOLS = "recent_schools"
    private const val KEY_SELECTED_YEAR = "selected_year"
    private const val KEY_LAST_VERSION_CODE = "last_version_code"
    private const val KEY_MIGRATED_LEGACY_UID = "migrated_legacy_uid"
    private const val KEY_APP_LANGUAGE = "app_language"
    private const val KEY_PASSPORT_BG_CHOICE = "passport_bg_choice"
    private const val KEY_THEME_PALETTE = "theme_palette"
    private const val KEY_LITE_MODE = "lite_mode_enabled"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun authPrefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(AUTH_PREFS_NAME, Context.MODE_PRIVATE)

    fun loadLanguageCode(context: Context): String =
        prefs(context).getString(KEY_APP_LANGUAGE, "en").orEmpty().ifBlank { "en" }

    fun saveLanguageCode(context: Context, code: String) {
        prefs(context).edit().putString(KEY_APP_LANGUAGE, if (code == "bn") "bn" else "en").apply()
    }

    fun loadLiteModeEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LITE_MODE, false)

    fun saveLiteModeEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_LITE_MODE, enabled).apply()
    }

    fun loadPassportBgChoice(context: Context): String =
        prefs(context).getString(KEY_PASSPORT_BG_CHOICE, "light_sky_blue")
            .orEmpty()
            .ifBlank { "light_sky_blue" }

    fun savePassportBgChoice(context: Context, choiceKey: String) {
        prefs(context).edit().putString(KEY_PASSPORT_BG_CHOICE, choiceKey.trim()).apply()
    }

    fun loadThemePaletteKey(context: Context): String {
        val raw = prefs(context).getString(KEY_THEME_PALETTE, "facebook_blue").orEmpty().ifBlank { "facebook_blue" }
        return if (raw.equals("crimson_gold", ignoreCase = true)) "facebook_blue" else raw
    }

    fun saveThemePaletteKey(context: Context, paletteKey: String) {
        prefs(context).edit().putString(KEY_THEME_PALETTE, paletteKey.trim()).apply()
    }

    fun loadSession(context: Context, currentVersionCode: Int = 6): LocalSchoolSession {
        val p = prefs(context)
        var devId = p.getString(KEY_DEVICE_ID, null).orEmpty()
        if (devId.isBlank()) {
            devId = "dev_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            p.edit().putString(KEY_DEVICE_ID, devId).apply()
        }

        val lastVersion = p.getInt(KEY_LAST_VERSION_CODE, 0)
        var activeSchoolId = p.getString(KEY_ACTIVE_SCHOOL_ID, "").orEmpty()
        val storedRole = p.getString(KEY_SESSION_ROLE, SessionRoles.TEACHER).orEmpty()
            .ifBlank { SessionRoles.TEACHER }
        val upgradeMsg = if (lastVersion in 1 until currentVersionCode) {
            if (lastVersion < 3 && activeSchoolId.isNotBlank() && storedRole != SessionRoles.GUARDIAN) {
                // Only upgrades from pre-v1.2 require re-entering the refreshed Teachers Panel
                activeSchoolId = ""
                p.edit().putString(KEY_ACTIVE_SCHOOL_ID, "").apply()
                "Updated — Teachers Panel refreshed; all student & subject data preserved. First teacher to sign in becomes Admin."
            } else {
                // Upgrades from v1.2+ preserve login session and all existing school data seamlessly
                "Updated to v2.5 — Guardian Portal, Term Publish Gate & FM Scouting Analytics ready."
            }
        } else null
        if (lastVersion != currentVersionCode) {
            p.edit().putInt(KEY_LAST_VERSION_CODE, currentVersionCode).apply()
        }

        val recent = p.getString(KEY_RECENT_SCHOOLS, "")
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val guardianStudentIds = p.getString(KEY_GUARDIAN_STUDENT_IDS, "")
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }

        return LocalSchoolSession(
            deviceId = devId,
            activeSchoolId = activeSchoolId,
            teacherName = p.getString(KEY_TEACHER_NAME, "").orEmpty(),
            teacherPhone = p.getString(KEY_TEACHER_PHONE, "").orEmpty(),
            recentSchools = recent,
            selectedYear = p.getInt(KEY_SELECTED_YEAR, 2026).coerceIn(2020, 2050),
            upgradedNoticeMessage = upgradeMsg,
            role = if (storedRole == SessionRoles.GUARDIAN) SessionRoles.GUARDIAN else SessionRoles.TEACHER,
            guardianPhone = p.getString(KEY_GUARDIAN_PHONE, "").orEmpty(),
            guardianVerifiedStudentIds = guardianStudentIds
        )
    }

    fun saveActiveSchool(
        context: Context,
        schoolId: String,
        teacherName: String,
        teacherPhone: String = ""
    ) {
        val p = prefs(context)
        val cleanId = schoolId.trim()
        val cleanName = teacherName.trim()
        val cleanPhone = teacherPhone.trim()
        val existingRecent = p.getString(KEY_RECENT_SCHOOLS, "")
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.equals(cleanId, ignoreCase = true) }
        val nextRecent = (listOf(cleanId) + existingRecent).take(8).joinToString(",")

        p.edit()
            .putString(KEY_ACTIVE_SCHOOL_ID, cleanId)
            .putString(KEY_TEACHER_NAME, cleanName)
            .putString(KEY_SESSION_ROLE, SessionRoles.TEACHER)
            .putString(KEY_GUARDIAN_PHONE, "")
            .putString(KEY_GUARDIAN_STUDENT_IDS, "")
            .apply {
                if (cleanPhone.isNotBlank()) {
                    putString(KEY_TEACHER_PHONE, cleanPhone)
                }
            }
            .putString(KEY_RECENT_SCHOOLS, nextRecent)
            .apply()
    }

    fun saveGuardianSession(
        context: Context,
        schoolId: String,
        guardianPhone: String,
        verifiedStudentIds: List<String>
    ) {
        val p = prefs(context)
        val cleanId = schoolId.trim()
        val cleanPhone = guardianPhone.trim()
        val cleanIds = verifiedStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val existingRecent = p.getString(KEY_RECENT_SCHOOLS, "")
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.equals(cleanId, ignoreCase = true) }
        val nextRecent = (listOf(cleanId) + existingRecent).take(8).joinToString(",")

        p.edit()
            .putString(KEY_ACTIVE_SCHOOL_ID, cleanId)
            .putString(KEY_SESSION_ROLE, SessionRoles.GUARDIAN)
            .putString(KEY_GUARDIAN_PHONE, cleanPhone)
            .putString(KEY_GUARDIAN_STUDENT_IDS, cleanIds.joinToString(","))
            .putString(KEY_RECENT_SCHOOLS, nextRecent)
            .apply()
    }

    fun updateTeacherName(context: Context, teacherName: String) {
        prefs(context).edit().putString(KEY_TEACHER_NAME, teacherName.trim()).apply()
    }

    fun saveSelectedYear(context: Context, year: Int) {
        prefs(context).edit().putInt(KEY_SELECTED_YEAR, year.coerceIn(2020, 2050)).apply()
    }

    private const val KEY_CACHED_ROLE_SCHOOL_ID = "cached_role_school_id"
    private const val KEY_CACHED_ROLE_PHONE = "cached_role_phone"
    private const val KEY_CACHED_ROLE_IS_ADMIN = "cached_role_is_admin"
    private const val KEY_CACHED_ROLE_TEACHER_NAME = "cached_role_teacher_name"
    private const val KEY_CACHED_ROLE_SCHOOL_NAME = "cached_role_school_name"
    private const val KEY_CACHED_ROLE_AT_MS = "cached_role_at_ms"

    const val ADMIN_CACHE_TTL_MS: Long = 30L * 24L * 60L * 60L * 1000L

    fun saveCachedRoleMetadata(
        context: Context,
        schoolId: String,
        phone: String,
        isAdmin: Boolean,
        teacherName: String = "",
        schoolName: String = "",
        nowMs: Long = System.currentTimeMillis()
    ) {
        val cleanSchool = com.example.data.model.normalizeSchoolId(schoolId)
        val canonDigits = com.example.data.model.PinSecurityHelper.canonicalPhoneDigits(phone)
        prefs(context).edit()
            .putString(KEY_CACHED_ROLE_SCHOOL_ID, cleanSchool)
            .putString(KEY_CACHED_ROLE_PHONE, canonDigits)
            .putBoolean(KEY_CACHED_ROLE_IS_ADMIN, isAdmin)
            .putString(KEY_CACHED_ROLE_TEACHER_NAME, teacherName.trim())
            .putString(KEY_CACHED_ROLE_SCHOOL_NAME, schoolName.trim())
            .putLong(KEY_CACHED_ROLE_AT_MS, nowMs)
            .apply()
    }

    fun loadCachedIsAdmin(
        context: Context,
        schoolId: String,
        teacherPhone: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val p = prefs(context)
        val cachedSchool = p.getString(KEY_CACHED_ROLE_SCHOOL_ID, "").orEmpty()
        if (!cachedSchool.equals(com.example.data.model.normalizeSchoolId(schoolId), ignoreCase = true)) {
            return false
        }
        val cachedAt = p.getLong(KEY_CACHED_ROLE_AT_MS, 0L)
        val age = nowMs - cachedAt
        if (cachedAt <= 0L || age < 0L || age > ADMIN_CACHE_TTL_MS) {
            return false
        }
        val cachedPhone = p.getString(KEY_CACHED_ROLE_PHONE, "").orEmpty()
        val reqPhone = com.example.data.model.PinSecurityHelper.canonicalPhoneDigits(teacherPhone)
        if (cachedPhone.isNotBlank() && reqPhone.isNotBlank() &&
            !com.example.data.model.PinSecurityHelper.phonesEquivalent(cachedPhone, reqPhone)
        ) {
            return false
        }
        return p.getBoolean(KEY_CACHED_ROLE_IS_ADMIN, false)
    }

    fun clearCachedRoleMetadata(context: Context) {
        prefs(context).edit()
            .remove(KEY_CACHED_ROLE_SCHOOL_ID)
            .remove(KEY_CACHED_ROLE_PHONE)
            .remove(KEY_CACHED_ROLE_IS_ADMIN)
            .remove(KEY_CACHED_ROLE_TEACHER_NAME)
            .remove(KEY_CACHED_ROLE_SCHOOL_NAME)
            .remove(KEY_CACHED_ROLE_AT_MS)
            .apply()
    }

    fun clearActiveSchool(context: Context) {
        val p = prefs(context)
        val oldSchool = p.getString(KEY_ACTIVE_SCHOOL_ID, "").orEmpty()
        val oldRole = p.getString(KEY_SESSION_ROLE, SessionRoles.TEACHER).orEmpty()
        val oldPhone = if (oldRole == SessionRoles.GUARDIAN) {
            p.getString(KEY_GUARDIAN_PHONE, "").orEmpty()
        } else {
            p.getString(KEY_TEACHER_PHONE, "").orEmpty()
        }
        clearLocalSessionVersion(context, oldSchool, oldRole, oldPhone)
        clearCachedRoleMetadata(context)
        p.edit()
            .putString(KEY_ACTIVE_SCHOOL_ID, "")
            .putString(KEY_SESSION_ROLE, SessionRoles.TEACHER)
            .putString(KEY_GUARDIAN_PHONE, "")
            .putString(KEY_GUARDIAN_STUDENT_IDS, "")
            .apply()
    }

    fun getLastAutoRolloverYear(context: Context, schoolId: String): Int =
        prefs(context).getInt("auto_rollover_${schoolId.trim().uppercase()}", 0)

    fun markAutoRolloverDone(context: Context, schoolId: String, targetYear: Int) {
        prefs(context).edit()
            .putInt("auto_rollover_${schoolId.trim().uppercase()}", targetYear)
            .apply()
    }

    fun getMigratedLegacyUid(context: Context): String =
        prefs(context).getString(KEY_MIGRATED_LEGACY_UID, "").orEmpty()

    fun markLegacyUidMigrated(context: Context, uid: String) {
        prefs(context).edit().putString(KEY_MIGRATED_LEGACY_UID, uid).apply()
    }

    fun hasAutoAppliedOfficial139783(context: Context): Boolean =
        prefs(context).getBoolean("auto_applied_official_139783_v1", false)

    fun markAutoAppliedOfficial139783(context: Context) {
        prefs(context).edit().putBoolean("auto_applied_official_139783_v1", true).apply()
    }

    fun loadReadNotificationIds(context: Context, scopeKey: String): Set<String> {
        val clean = scopeKey.trim().lowercase().ifBlank { "default" }
        return prefs(context).getStringSet("read_notif_ids_$clean", emptySet())?.toSet() ?: emptySet()
    }

    fun markNotificationsRead(context: Context, scopeKey: String, ids: Collection<String>) {
        if (ids.isEmpty()) return
        val clean = scopeKey.trim().lowercase().ifBlank { "default" }
        val existing = loadReadNotificationIds(context, clean).toMutableSet()
        existing.addAll(ids.filter { it.isNotBlank() })
        val bounded = if (existing.size > 400) existing.toList().takeLast(350).toSet() else existing
        prefs(context).edit().putStringSet("read_notif_ids_$clean", bounded).apply()
    }

    fun loadSeenDiaryIds(context: Context, schoolId: String, studentId: String): Set<String> {
        val cleanSchool = schoolId.trim().uppercase().ifBlank { return emptySet() }
        val cleanStudent = studentId.trim().ifBlank { return emptySet() }
        return prefs(context).getStringSet("seen_diary_ids_${cleanSchool}_$cleanStudent", emptySet())?.toSet() ?: emptySet()
    }

    fun markDiarySeenLocal(context: Context, schoolId: String, studentId: String, diaryId: String) {
        val cleanSchool = schoolId.trim().uppercase().ifBlank { return }
        val cleanStudent = studentId.trim().ifBlank { return }
        val cleanDiary = diaryId.trim().ifBlank { return }
        val existing = loadSeenDiaryIds(context, cleanSchool, cleanStudent).toMutableSet()
        existing.add(cleanDiary)
        val bounded = if (existing.size > 400) existing.toList().takeLast(350).toSet() else existing
        prefs(context).edit().putStringSet("seen_diary_ids_${cleanSchool}_$cleanStudent", bounded).apply()
    }

    fun loadLastFullBackupAtMs(context: Context, schoolId: String): Long {
        val clean = schoolId.trim().uppercase()
        return prefs(context).getLong("last_full_backup_at_$clean", 0L)
    }

    fun saveLastFullBackupAtMs(context: Context, schoolId: String, timestampMs: Long = System.currentTimeMillis()) {
        val clean = schoolId.trim().uppercase()
        prefs(context).edit().putLong("last_full_backup_at_$clean", timestampMs).apply()
    }

    fun loadDismissedBackupReminderAtMs(context: Context, schoolId: String): Long {
        val clean = schoolId.trim().uppercase()
        return prefs(context).getLong("dismissed_backup_reminder_at_$clean", 0L)
    }

    fun saveDismissedBackupReminderAtMs(context: Context, schoolId: String, timestampMs: Long = System.currentTimeMillis()) {
        val clean = schoolId.trim().uppercase()
        prefs(context).edit().putLong("dismissed_backup_reminder_at_$clean", timestampMs).apply()
    }

    // ─────────────────────────── CLASS TIMER PREFERENCES ───────────────────────────

    private const val KEY_TIMER_POPUP = "class_timer_popup_enabled"
    private const val KEY_TIMER_PRE_TONE = "class_timer_pre_tone_enabled"
    private const val KEY_TIMER_SILENT_VIBRATE = "class_timer_silent_vibrate_enabled"
    private const val KEY_TIMER_WARNING_MIN = "class_timer_warning_minutes"

    fun loadClassTimerPopupEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_TIMER_POPUP, true)

    fun saveClassTimerPopupEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_TIMER_POPUP, enabled).apply()
    }

    fun loadClassTimerPreToneEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_TIMER_PRE_TONE, true)

    fun saveClassTimerPreToneEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_TIMER_PRE_TONE, enabled).apply()
    }

    fun loadClassTimerSilentVibrateEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_TIMER_SILENT_VIBRATE, true)

    fun saveClassTimerSilentVibrateEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_TIMER_SILENT_VIBRATE, enabled).apply()
    }

    fun loadClassTimerWarningMinutes(context: Context): Int =
        if (prefs(context).getInt(KEY_TIMER_WARNING_MIN, 5) == 10) 10 else 5

    fun saveClassTimerWarningMinutes(context: Context, minutes: Int) {
        val normalized = if (minutes == 10) 10 else 5
        prefs(context).edit().putInt(KEY_TIMER_WARNING_MIN, normalized).apply()
    }

    // ─────────────────────────── PIN LOCKOUT, SESSION VERSION & VERSION CACHE ───────────────────────────

    data class LocalPinLockoutState(
        val failedAttempts: Int = 0,
        val lockedUntilMs: Long = 0L
    )

    private fun pinLockKey(schoolId: String, phone: String): String {
        val cleanSchool = com.example.data.model.normalizeSchoolId(schoolId)
        val digits = com.example.data.model.PinSecurityHelper.canonicalPhoneDigits(phone)
        return "pin_lock_${cleanSchool}_$digits"
    }

    fun loadPinFailureState(context: Context, schoolId: String, phone: String, nowMs: Long = System.currentTimeMillis()): LocalPinLockoutState {
        val k = pinLockKey(schoolId, phone)
        val p = authPrefs(context)
        val lockedUntil = p.getLong("${k}_until", 0L)
        val attempts = p.getInt("${k}_cnt", 0)
        if (lockedUntil in 1..nowMs) {
            clearPinFailureState(context, schoolId, phone)
            return LocalPinLockoutState(0, 0L)
        }
        return LocalPinLockoutState(failedAttempts = attempts, lockedUntilMs = lockedUntil)
    }

    fun recordPinFailure(
        context: Context,
        schoolId: String,
        phone: String,
        nowMs: Long = System.currentTimeMillis()
    ): LocalPinLockoutState {
        val current = loadPinFailureState(context, schoolId, phone, nowMs)
        val nextAttempts = current.failedAttempts + 1
        val nextLockedUntil = if (nextAttempts >= com.example.data.model.PinSecurityHelper.LOCKOUT_THRESHOLD) {
            nowMs + com.example.data.model.PinSecurityHelper.LOCKOUT_DURATION_MS
        } else {
            current.lockedUntilMs
        }
        val k = pinLockKey(schoolId, phone)
        authPrefs(context).edit()
            .putInt("${k}_cnt", nextAttempts)
            .putLong("${k}_until", nextLockedUntil)
            .apply()
        return LocalPinLockoutState(failedAttempts = nextAttempts, lockedUntilMs = nextLockedUntil)
    }

    fun clearPinFailureState(context: Context, schoolId: String, phone: String) {
        val k = pinLockKey(schoolId, phone)
        authPrefs(context).edit()
            .remove("${k}_cnt")
            .remove("${k}_until")
            .apply()
    }

    private fun sessionVersionKey(schoolId: String, role: String, phone: String): String {
        val cleanSchool = com.example.data.model.normalizeSchoolId(schoolId)
        val cleanRole = if (role.equals(SessionRoles.GUARDIAN, ignoreCase = true)) SessionRoles.GUARDIAN else SessionRoles.TEACHER
        val digits = com.example.data.model.PinSecurityHelper.canonicalPhoneDigits(phone)
        return "session_ver_${cleanSchool}_${cleanRole}_$digits"
    }

    fun saveLocalSessionVersion(context: Context, schoolId: String, role: String, phone: String, version: Long) {
        val cleanVer = version.coerceAtLeast(1L)
        prefs(context).edit().putLong(sessionVersionKey(schoolId, role, phone), cleanVer).apply()
    }

    fun loadLocalSessionVersion(context: Context, schoolId: String, role: String, phone: String): Long =
        prefs(context).getLong(sessionVersionKey(schoolId, role, phone), 1L).coerceAtLeast(1L)

    fun clearLocalSessionVersion(context: Context, schoolId: String, role: String, phone: String) {
        if (schoolId.isBlank() && phone.isBlank()) return
        prefs(context).edit().remove(sessionVersionKey(schoolId, role, phone)).apply()
    }

    fun loadAcknowledgedRemoteAppVersion(context: Context, schoolId: String): String {
        val clean = com.example.data.model.normalizeSchoolId(schoolId)
        return prefs(context).getString("ack_remote_app_ver_$clean", "").orEmpty()
    }

    fun saveAcknowledgedRemoteAppVersion(context: Context, schoolId: String, versionTag: String) {
        val clean = com.example.data.model.normalizeSchoolId(schoolId)
        prefs(context).edit().putString("ack_remote_app_ver_$clean", versionTag.trim()).apply()
    }

    // ─────────────────────────── IN-APP NOTICE READ STATE, DRAFTS & PERSISTENT UNDO ───────────────────────────

    fun loadReadNoticeIds(context: Context, scopeKey: String): Set<String> {
        val clean = scopeKey.trim().lowercase().ifBlank { "default" }
        return prefs(context).getStringSet("read_notice_ids_$clean", emptySet())?.toSet() ?: emptySet()
    }

    fun markNoticeRead(context: Context, scopeKey: String, noticeId: String) {
        if (noticeId.isBlank()) return
        markNoticesRead(context, scopeKey, listOf(noticeId))
    }

    fun markNoticesRead(context: Context, scopeKey: String, noticeIds: Collection<String>) {
        if (noticeIds.isEmpty()) return
        val clean = scopeKey.trim().lowercase().ifBlank { "default" }
        val existing = loadReadNoticeIds(context, clean).toMutableSet()
        existing.addAll(noticeIds.map { it.trim() }.filter { it.isNotBlank() })
        val bounded = if (existing.size > 400) existing.toList().takeLast(350).toSet() else existing
        prefs(context).edit().putStringSet("read_notice_ids_$clean", bounded).apply()
    }

    private fun draftPrefsKey(prefix: String, schoolId: String): String =
        "${prefix}_${com.example.data.model.normalizeSchoolId(schoolId)}"

    fun saveBatchMarksDraftJson(context: Context, schoolId: String, json: String) {
        if (schoolId.isBlank()) return
        prefs(context).edit().putString(draftPrefsKey("batch_marks_draft", schoolId), json).apply()
    }

    fun loadBatchMarksDraftJson(context: Context, schoolId: String): String {
        if (schoolId.isBlank()) return ""
        return prefs(context).getString(draftPrefsKey("batch_marks_draft", schoolId), "").orEmpty()
    }

    fun clearBatchMarksDraftJson(context: Context, schoolId: String) {
        if (schoolId.isBlank()) return
        prefs(context).edit().remove(draftPrefsKey("batch_marks_draft", schoolId)).apply()
    }

    fun savePendingMarksDeltaQueueJson(context: Context, schoolId: String, json: String) {
        if (schoolId.isBlank()) return
        prefs(context).edit().putString(draftPrefsKey("pending_marks_delta_queue", schoolId), json).apply()
    }

    fun loadPendingMarksDeltaQueueJson(context: Context, schoolId: String): String {
        if (schoolId.isBlank()) return ""
        return prefs(context).getString(draftPrefsKey("pending_marks_delta_queue", schoolId), "").orEmpty()
    }

    fun clearPendingMarksDeltaQueueJson(context: Context, schoolId: String) {
        if (schoolId.isBlank()) return
        prefs(context).edit().remove(draftPrefsKey("pending_marks_delta_queue", schoolId)).apply()
    }

    fun saveAttendanceDraftJson(context: Context, schoolId: String, json: String) {
        if (schoolId.isBlank()) return
        prefs(context).edit().putString(draftPrefsKey("attendance_draft", schoolId), json).apply()
    }

    fun loadAttendanceDraftJson(context: Context, schoolId: String): String {
        if (schoolId.isBlank()) return ""
        return prefs(context).getString(draftPrefsKey("attendance_draft", schoolId), "").orEmpty()
    }

    fun clearAttendanceDraftJson(context: Context, schoolId: String) {
        if (schoolId.isBlank()) return
        prefs(context).edit().remove(draftPrefsKey("attendance_draft", schoolId)).apply()
    }

    fun saveLastUndoSnapshotJson(context: Context, schoolId: String, snapshotJson: String) {
        if (schoolId.isBlank()) return
        prefs(context).edit().putString(draftPrefsKey("last_undo_snapshot", schoolId), snapshotJson).apply()
    }

    fun loadLastUndoSnapshotJson(context: Context, schoolId: String): String {
        if (schoolId.isBlank()) return ""
        return prefs(context).getString(draftPrefsKey("last_undo_snapshot", schoolId), "").orEmpty()
    }

    fun clearLastUndoSnapshotJson(context: Context, schoolId: String) {
        if (schoolId.isBlank()) return
        prefs(context).edit().remove(draftPrefsKey("last_undo_snapshot", schoolId)).apply()
    }

    fun saveCustomDropdownOptions(
        context: Context,
        schoolId: String,
        optionsByField: Map<String, List<String>>
    ) {
        if (schoolId.isBlank()) return
        val json = com.example.data.model.PortalWorkspaceCodec.encodeDropdownOptions(optionsByField)
        prefs(context).edit().putString(draftPrefsKey("custom_dropdown_opts", schoolId), json).apply()
    }

    fun loadCustomDropdownOptions(context: Context, schoolId: String): Map<String, List<String>> {
        if (schoolId.isBlank()) return emptyMap()
        val raw = prefs(context).getString(draftPrefsKey("custom_dropdown_opts", schoolId), "").orEmpty()
        return com.example.data.model.PortalWorkspaceCodec.decodeDropdownOptions(raw)
    }

    fun saveCustomGovtPortals(
        context: Context,
        schoolId: String,
        portals: List<com.example.data.model.CustomGovtPortal>
    ) {
        if (schoolId.isBlank()) return
        val json = com.example.data.model.PortalWorkspaceCodec.encodeCustomPortals(portals)
        prefs(context).edit().putString(draftPrefsKey("custom_govt_portals", schoolId), json).apply()
    }

    fun loadCustomGovtPortals(context: Context, schoolId: String): List<com.example.data.model.CustomGovtPortal> {
        if (schoolId.isBlank()) return emptyList()
        val raw = prefs(context).getString(draftPrefsKey("custom_govt_portals", schoolId), "").orEmpty()
        return com.example.data.model.PortalWorkspaceCodec.decodeCustomPortals(raw)
    }

    fun saveCustomCommandWindows(
        context: Context,
        schoolId: String,
        windows: List<com.example.data.model.CustomWindowDefinition>
    ) {
        if (schoolId.isBlank()) return
        val json = com.example.data.model.CommandCenterPreferencesCodec.encodeCustomWindows(windows)
        prefs(context).edit().putString(draftPrefsKey("cmd_custom_windows", schoolId), json).apply()
    }

    fun loadCustomCommandWindows(context: Context, schoolId: String): List<com.example.data.model.CustomWindowDefinition> {
        if (schoolId.isBlank()) return emptyList()
        val raw = prefs(context).getString(draftPrefsKey("cmd_custom_windows", schoolId), "").orEmpty()
        return com.example.data.model.CommandCenterPreferencesCodec.decodeCustomWindows(raw)
    }

    fun saveCommandCenterSlots(
        context: Context,
        schoolId: String,
        slots: List<com.example.data.model.CommandWindowSlotConfig>
    ) {
        if (schoolId.isBlank()) return
        val encoded = com.example.data.model.CommandCenterPreferencesCodec.encodeSlotTokens(slots)
        prefs(context).edit().putString(draftPrefsKey("cmd_window_slots", schoolId), encoded).apply()
    }

    fun loadCommandCenterSlots(context: Context, schoolId: String): List<com.example.data.model.CommandWindowSlotConfig> {
        if (schoolId.isBlank()) return com.example.data.model.CommandCenterCatalog.defaultSlotConfigs()
        val raw = prefs(context).getString(draftPrefsKey("cmd_window_slots", schoolId), "").orEmpty()
        return com.example.data.model.CommandCenterPreferencesCodec.decodeSlotTokens(raw)
    }

    private const val KEY_NEW_SCHOOL_DRAFT_JSON = "master_new_school_onboarding_draft_v1"

    fun saveNewSchoolDraft(context: Context, draft: com.example.data.model.NewSchoolDraft) {
        prefs(context).edit().putString(KEY_NEW_SCHOOL_DRAFT_JSON, draft.toJson()).apply()
    }

    fun loadNewSchoolDraft(context: Context): com.example.data.model.NewSchoolDraft? {
        val raw = prefs(context).getString(KEY_NEW_SCHOOL_DRAFT_JSON, "").orEmpty()
        return com.example.data.model.NewSchoolDraft.fromJson(raw)
    }

    fun clearNewSchoolDraft(context: Context) {
        prefs(context).edit().remove(KEY_NEW_SCHOOL_DRAFT_JSON).apply()
    }

    private const val KEY_MASTER_MANAGED_SCHOOLS_CACHE_JSON = "master_managed_schools_registry_cache_v1"

    fun saveCachedManagedSchools(
        context: Context,
        entries: List<com.example.data.model.ManagedSchoolRegistryEntry>
    ) {
        runCatching {
            val arr = org.json.JSONArray()
            entries.distinctBy { com.example.data.model.normalizeSchoolId(it.schoolId) }
                .take(200)
                .forEach { arr.put(it.toCacheJson()) }
            prefs(context).edit().putString(KEY_MASTER_MANAGED_SCHOOLS_CACHE_JSON, arr.toString()).apply()
        }
    }

    fun loadCachedManagedSchools(
        context: Context
    ): List<com.example.data.model.ManagedSchoolRegistryEntry> {
        val raw = prefs(context).getString(KEY_MASTER_MANAGED_SCHOOLS_CACHE_JSON, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    com.example.data.model.ManagedSchoolRegistryEntry.fromCacheJson(obj)?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }
}
