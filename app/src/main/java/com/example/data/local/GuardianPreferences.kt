package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.PinSecurityHelper
import com.example.data.model.SchoolDefaults
import com.example.data.model.normalizeSchoolId
import java.util.Calendar

data class GuardianSession(
    val schoolId: String = "",
    val guardianPhone: String = "",
    val guardianName: String = "",
    val verifiedStudentIds: List<String> = emptyList(),
    val selectedChildId: String = "",
    val sessionVersion: Long = 1L,
    val selectedYear: Int = Calendar.getInstance().get(Calendar.YEAR).coerceIn(2024, 2050)
) {
    val isLoggedIn: Boolean
        get() = schoolId.isNotBlank() && guardianPhone.isNotBlank()
}

data class LocalPinLockoutState(
    val failedAttempts: Int = 0,
    val lockedUntilMs: Long = 0L
)

object GuardianPreferences {
    private const val PREFS_NAME = "guardian_companion_prefs"
    private const val AUTH_PREFS_NAME = "guardian_companion_auth"

    private const val KEY_SCHOOL_ID = "school_id"
    private const val KEY_LAST_SCHOOL_ID = "last_school_id"
    private const val KEY_GUARDIAN_PHONE = "guardian_phone"
    private const val KEY_GUARDIAN_NAME = "guardian_name"
    private const val KEY_VERIFIED_IDS = "verified_student_ids"
    private const val KEY_SELECTED_CHILD_ID = "selected_child_id"
    private const val KEY_SESSION_VERSION = "session_version"
    private const val KEY_SELECTED_YEAR = "selected_year"
    private const val KEY_APP_LANGUAGE = "app_language"
    private const val KEY_THEME_PALETTE = "theme_palette"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun authPrefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(AUTH_PREFS_NAME, Context.MODE_PRIVATE)

    fun loadLanguageCode(context: Context): String =
        prefs(context).getString(KEY_APP_LANGUAGE, "bn").orEmpty().ifBlank { "bn" }

    fun saveLanguageCode(context: Context, code: String) {
        prefs(context).edit().putString(KEY_APP_LANGUAGE, if (code == "en") "en" else "bn").apply()
    }

    fun loadThemePaletteKey(context: Context): String {
        val raw = prefs(context).getString(KEY_THEME_PALETTE, "ocean_teal").orEmpty().ifBlank { "ocean_teal" }
        return if (raw.equals("crimson_gold", ignoreCase = true)) "ocean_teal" else raw
    }

    fun saveThemePaletteKey(context: Context, paletteKey: String) {
        prefs(context).edit().putString(KEY_THEME_PALETTE, paletteKey.trim()).apply()
    }

    fun loadLastEnteredSchoolId(context: Context): String =
        prefs(context).getString(KEY_LAST_SCHOOL_ID, SchoolDefaults.SCHOOL_CODE)
            .orEmpty()
            .ifBlank { SchoolDefaults.SCHOOL_CODE }

    fun loadSession(context: Context): GuardianSession {
        val p = prefs(context)
        val defaultYear = Calendar.getInstance().get(Calendar.YEAR).coerceIn(2024, 2050)
        val verified = p.getString(KEY_VERIFIED_IDS, "").orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
        return GuardianSession(
            schoolId = p.getString(KEY_SCHOOL_ID, "").orEmpty(),
            guardianPhone = p.getString(KEY_GUARDIAN_PHONE, "").orEmpty(),
            guardianName = p.getString(KEY_GUARDIAN_NAME, "").orEmpty(),
            verifiedStudentIds = verified,
            selectedChildId = p.getString(KEY_SELECTED_CHILD_ID, "").orEmpty(),
            sessionVersion = p.getLong(KEY_SESSION_VERSION, 1L).coerceAtLeast(1L),
            selectedYear = p.getInt(KEY_SELECTED_YEAR, defaultYear).coerceIn(2020, 2050)
        )
    }

    fun saveSession(
        context: Context,
        schoolId: String,
        guardianPhone: String,
        guardianName: String,
        verifiedStudentIds: List<String>,
        sessionVersion: Long
    ) {
        val cleanSchool = schoolId.trim()
        val cleanIds = verifiedStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        prefs(context).edit()
            .putString(KEY_SCHOOL_ID, cleanSchool)
            .putString(KEY_LAST_SCHOOL_ID, cleanSchool.ifBlank { SchoolDefaults.SCHOOL_CODE })
            .putString(KEY_GUARDIAN_PHONE, guardianPhone.trim())
            .putString(KEY_GUARDIAN_NAME, guardianName.trim())
            .putString(KEY_VERIFIED_IDS, cleanIds.joinToString(","))
            .putLong(KEY_SESSION_VERSION, sessionVersion.coerceAtLeast(1L))
            .apply()
    }

    fun saveSelectedChildId(context: Context, childId: String) {
        prefs(context).edit().putString(KEY_SELECTED_CHILD_ID, childId.trim()).apply()
    }

    fun clearSession(context: Context) {
        prefs(context).edit()
            .remove(KEY_SCHOOL_ID)
            .remove(KEY_GUARDIAN_PHONE)
            .remove(KEY_GUARDIAN_NAME)
            .remove(KEY_VERIFIED_IDS)
            .remove(KEY_SELECTED_CHILD_ID)
            .remove(KEY_SESSION_VERSION)
            .apply()
    }

    private fun pinLockKey(schoolId: String, phone: String): String {
        val cleanSchool = normalizeSchoolId(schoolId)
        val digits = PinSecurityHelper.canonicalPhoneDigits(phone)
        return "g_pin_lock_${cleanSchool}_$digits"
    }

    fun loadPinFailureState(
        context: Context,
        schoolId: String,
        phone: String,
        nowMs: Long = System.currentTimeMillis()
    ): LocalPinLockoutState {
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
        val nextLockedUntil = if (nextAttempts >= PinSecurityHelper.LOCKOUT_THRESHOLD) {
            nowMs + PinSecurityHelper.LOCKOUT_DURATION_MS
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

    fun loadReadNoticeIds(context: Context, scopeKey: String): Set<String> {
        val clean = scopeKey.trim().lowercase().ifBlank { "default" }
        return prefs(context).getStringSet("read_notice_ids_$clean", emptySet())?.toSet() ?: emptySet()
    }

    fun markNoticeRead(context: Context, scopeKey: String, noticeId: String) {
        if (noticeId.isBlank()) return
        val clean = scopeKey.trim().lowercase().ifBlank { "default" }
        val existing = loadReadNoticeIds(context, clean).toMutableSet()
        existing.add(noticeId.trim())
        val bounded = if (existing.size > 300) existing.toList().takeLast(250).toSet() else existing
        prefs(context).edit().putStringSet("read_notice_ids_$clean", bounded).apply()
    }
}
