package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import org.json.JSONObject
import java.security.SecureRandom
import java.util.Locale

object SchoolStatusValues {
    const val ACTIVE = "ACTIVE"
    const val DEMO = "DEMO"
    const val PENDING_APPROVAL = "pending_approval"
    const val SUSPENDED = "SUSPENDED"
    const val SOFT_ARCHIVED = "SOFT_ARCHIVED"
    const val PURGED = "PURGED"

    fun normalize(raw: String?): String = when (raw?.trim()?.uppercase(Locale.US)) {
        DEMO -> DEMO
        "PENDING_APPROVAL" -> PENDING_APPROVAL
        SUSPENDED -> SUSPENDED
        SOFT_ARCHIVED -> SOFT_ARCHIVED
        PURGED -> PURGED
        else -> ACTIVE
    }

    fun isLoginBlocked(status: String?): Boolean =
        normalize(status) in setOf(PENDING_APPROVAL, SUSPENDED, SOFT_ARCHIVED, PURGED)

    fun displayLabel(status: String?, isBangla: Boolean): String = when (normalize(status)) {
        DEMO -> if (isBangla) "ডেমো (Demo)" else "Demo"
        PENDING_APPROVAL -> if (isBangla) "অনুমোদনের অপেক্ষায়" else "Pending Approval"
        SUSPENDED -> if (isBangla) "স্থগিত (Suspended)" else "Suspended"
        SOFT_ARCHIVED -> if (isBangla) "সফট-আর্কাইভড" else "Soft-Archived"
        PURGED -> if (isBangla) "স্থায়ীভাবে মুছে ফেলা" else "Purged"
        else -> if (isBangla) "সক্রিয় (Active)" else "Active"
    }
}

object MasterRequestTypes {
    const val NEW_SCHOOL = "NEW_SCHOOL"
    const val ADMIN_PIN_RESET = "ADMIN_PIN_RESET"

    fun normalize(raw: String?): String = when (raw?.trim()?.uppercase(Locale.US)) {
        ADMIN_PIN_RESET -> ADMIN_PIN_RESET
        else -> NEW_SCHOOL
    }
}

object MasterRequestStatuses {
    const val PENDING = "PENDING"
    const val PENDING_APPROVAL = "pending_approval"
    const val PIN_ISSUED = "PIN_ISSUED"
    const val ACTIVATED = "ACTIVATED"
    const val ACTIVE = "active"
    const val REJECTED = "REJECTED"
    const val REJECTED_STATUS = "rejected"

    fun normalize(raw: String?): String = when (raw?.trim()?.uppercase(Locale.US)) {
        PIN_ISSUED -> PIN_ISSUED
        ACTIVATED, "ACTIVE" -> ACTIVATED
        REJECTED -> REJECTED
        "PENDING_APPROVAL", PENDING -> PENDING
        else -> PENDING
    }

    fun isPendingApproval(raw: String?): Boolean =
        normalize(raw) == PENDING

    fun isActiveOrActivated(raw: String?): Boolean =
        normalize(raw) == ACTIVATED

    fun isRejected(raw: String?): Boolean =
        normalize(raw) == REJECTED
}

object ServerClockHelper {
    const val PIN_TTL_MS: Long = 5L * 60L * 1000L
    private const val CLOCK_SKEW_TOLERANCE_MS: Long = 15_000L

    fun computeOffsetMs(serverTimestampMs: Long, localNowMs: Long = System.currentTimeMillis()): Long {
        if (serverTimestampMs <= 0L) return 0L
        return serverTimestampMs - localNowMs
    }

    fun syncedNowMs(serverOffsetMs: Long, localNowMs: Long = System.currentTimeMillis()): Long =
        localNowMs + serverOffsetMs

    fun isWithinWindow(
        issuedAtMs: Long,
        serverNowMs: Long,
        ttlMs: Long = PIN_TTL_MS
    ): Boolean {
        if (issuedAtMs <= 0L || serverNowMs <= 0L) return false
        val elapsed = serverNowMs - issuedAtMs
        return elapsed >= -CLOCK_SKEW_TOLERANCE_MS && elapsed <= ttlMs
    }

    fun isExpired(
        issuedAtMs: Long,
        serverNowMs: Long,
        ttlMs: Long = PIN_TTL_MS
    ): Boolean {
        if (issuedAtMs <= 0L || serverNowMs <= 0L) return false
        return (serverNowMs - issuedAtMs) > ttlMs
    }

    fun remainingSeconds(
        issuedAtMs: Long,
        serverNowMs: Long,
        ttlMs: Long = PIN_TTL_MS
    ): Long {
        if (issuedAtMs <= 0L || serverNowMs <= 0L) return 0L
        val remMs = (issuedAtMs + ttlMs - serverNowMs).coerceAtLeast(0L)
        return (remMs + 999L) / 1000L
    }

    fun formatCountdownMmSs(remainingSeconds: Long): String {
        val safe = remainingSeconds.coerceAtLeast(0L)
        val mins = safe / 60L
        val secs = safe % 60L
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

@Keep
@IgnoreExtraProperties
@Immutable
data class MasterSchoolRequestRecord(
    @DocumentId val requestId: String = "",
    val requestType: String = MasterRequestTypes.NEW_SCHOOL,
    val schoolId: String = "",
    val schoolName: String = "",
    val emisCode: String = "",
    val upazilaDistrict: String = "",
    val adminName: String = "",
    val adminPhone: String = "",
    val normalizedDigits: String = "",
    val status: String = MasterRequestStatuses.PENDING,
    val oneTimePinHash: String = "",
    val oneTimePinUsed: Boolean = false,
    val pinIssuedAt: Timestamp? = null,
    val pinIssuedAtMs: Long = 0L,
    val pinExpiresAtMs: Long = 0L,
    val issuedByName: String = "",
    val requestedAt: Timestamp? = null,
    val lastRequestedAtMs: Long = 0L,
    val resetCount24h: Int = 0,
    val windowStartMs: Long = 0L,
    val appVersion: String = WriteVersionGuard.APP_WRITE_VERSION,
    val updatedAtMs: Long = 0L
) {
    fun effectivePinIssuedAtMs(): Long = when {
        pinIssuedAt != null -> pinIssuedAt.toDate().time
        pinIssuedAtMs > 0L -> pinIssuedAtMs
        pinExpiresAtMs > ServerClockHelper.PIN_TTL_MS -> pinExpiresAtMs - ServerClockHelper.PIN_TTL_MS
        else -> 0L
    }

    fun isPinActive(serverNowMs: Long): Boolean {
        val cleanStatus = MasterRequestStatuses.normalize(status)
        if (cleanStatus != MasterRequestStatuses.PIN_ISSUED) return false
        if (oneTimePinUsed || oneTimePinHash.isBlank()) return false
        return ServerClockHelper.isWithinWindow(effectivePinIssuedAtMs(), serverNowMs)
    }

    fun isPinExpired(serverNowMs: Long): Boolean {
        val cleanStatus = MasterRequestStatuses.normalize(status)
        if (cleanStatus != MasterRequestStatuses.PIN_ISSUED || oneTimePinUsed) return false
        return ServerClockHelper.isExpired(effectivePinIssuedAtMs(), serverNowMs)
    }

    fun remainingPinSeconds(serverNowMs: Long): Long {
        if (!isPinActive(serverNowMs)) return 0L
        return ServerClockHelper.remainingSeconds(effectivePinIssuedAtMs(), serverNowMs)
    }

    companion object {
        fun newSchoolRequestId(schoolId: String): String =
            "NS_${normalizeSchoolId(schoolId)}".take(64)

        fun adminResetRequestId(schoolId: String, adminPhone: String): String {
            val cleanId = normalizeSchoolId(schoolId)
            val digits = PinSecurityHelper.canonicalPhoneDigits(adminPhone)
                .ifBlank { adminPhone.filter { it.isLetterOrDigit() }.ifBlank { "admin" } }
            return "AR_${cleanId}_$digits".take(64)
        }
    }
}

@Keep
@IgnoreExtraProperties
@Immutable
data class ManagedSchoolRegistryEntry(
    @DocumentId val schoolId: String = "",
    val displaySchoolCode: String = "",
    val schoolName: String = "",
    val emisCode: String = "",
    val upazilaDistrict: String = "",
    val adminName: String = "",
    val adminPhone: String = "",
    val schoolStatus: String = SchoolStatusValues.ACTIVE,
    val isMasterSchool: Boolean = false,
    val archivedAtMs: Long = 0L,
    val statusUpdatedBy: String = "",
    val appVersion: String = WriteVersionGuard.APP_WRITE_VERSION,
    val updatedAtMs: Long = 0L
) {
    fun normalizedStatus(): String = SchoolStatusValues.normalize(schoolStatus)

    fun isProtectedMaster(): Boolean =
        isMasterSchool || SchoolDefaults.isMasterSchool(schoolId)

    fun canSuspendOrArchive(): Boolean = !isProtectedMaster()

    fun canHardPurge(): Boolean =
        !isProtectedMaster() &&
            normalizedStatus() in setOf(SchoolStatusValues.SOFT_ARCHIVED, SchoolStatusValues.PURGED)

    fun toRegistryMap(isCreate: Boolean = false): Map<String, Any> = buildMap {
        val cleanId = normalizeSchoolId(schoolId).take(32)
        val masterFlag = isProtectedMaster()
        put("schoolId", cleanId)
        put("displaySchoolCode", cleanId)
        put("schoolName", schoolName.trim().ifBlank { cleanId }.take(150))
        val safeEmis = if (!masterFlag && SchoolDefaults.isReservedMasterEmis(emisCode)) "" else emisCode.trim()
        put("emisCode", safeEmis.take(40))
        put("upazilaDistrict", upazilaDistrict.trim().take(120))
        put("adminName", adminName.trim().take(120))
        put("adminPhone", TeacherProfile.normalizePhone(adminPhone).take(30))
        put(
            "schoolStatus",
            if (masterFlag) SchoolStatusValues.ACTIVE else normalizedStatus()
        )
        put("isMasterSchool", masterFlag)
        put("archivedAtMs", if (masterFlag) 0L else archivedAtMs.coerceAtLeast(0L))
        put("statusUpdatedBy", statusUpdatedBy.trim().take(120))
        put("appVersion", WriteVersionGuard.APP_WRITE_VERSION)
        put("updatedAt", FieldValue.serverTimestamp())
        if (isCreate) {
            put("createdAt", FieldValue.serverTimestamp())
        }
    }

    fun toCacheJson(): JSONObject = JSONObject().apply {
        val cleanId = normalizeSchoolId(schoolId)
        val masterFlag = isProtectedMaster()
        put("schoolId", cleanId)
        put("displaySchoolCode", cleanId)
        put("schoolName", schoolName)
        put("emisCode", if (!masterFlag && SchoolDefaults.isReservedMasterEmis(emisCode)) "" else emisCode)
        put("upazilaDistrict", upazilaDistrict)
        put("adminName", adminName)
        put("adminPhone", adminPhone)
        put("schoolStatus", if (masterFlag) SchoolStatusValues.ACTIVE else normalizedStatus())
        put("isMasterSchool", masterFlag)
        put("archivedAtMs", if (masterFlag) 0L else archivedAtMs)
        put("statusUpdatedBy", statusUpdatedBy)
        put("appVersion", appVersion)
        put("updatedAtMs", updatedAtMs)
    }

    companion object {
        fun fromCacheJson(obj: JSONObject): ManagedSchoolRegistryEntry? {
            val sId = normalizeSchoolId(obj.optString("schoolId", ""))
            if (sId.length < 2) return null
            val isMaster = obj.optBoolean("isMasterSchool", SchoolDefaults.isMasterSchool(sId)) ||
                SchoolDefaults.isMasterSchool(sId)
            val rawEmis = obj.optString("emisCode", "")
            val safeEmis = if (!isMaster && SchoolDefaults.isReservedMasterEmis(rawEmis)) "" else rawEmis
            return ManagedSchoolRegistryEntry(
                schoolId = sId,
                displaySchoolCode = sId,
                schoolName = obj.optString("schoolName", sId).ifBlank { sId },
                emisCode = safeEmis,
                upazilaDistrict = obj.optString("upazilaDistrict", ""),
                adminName = obj.optString("adminName", ""),
                adminPhone = obj.optString("adminPhone", ""),
                schoolStatus = if (isMaster) SchoolStatusValues.ACTIVE else SchoolStatusValues.normalize(obj.optString("schoolStatus", SchoolStatusValues.ACTIVE)),
                isMasterSchool = isMaster,
                archivedAtMs = if (isMaster) 0L else obj.optLong("archivedAtMs", 0L),
                statusUpdatedBy = obj.optString("statusUpdatedBy", ""),
                appVersion = obj.optString("appVersion", WriteVersionGuard.APP_WRITE_VERSION),
                updatedAtMs = obj.optLong("updatedAtMs", 0L)
            )
        }
    }
}

sealed class AdminResetCooldownResult {
    data class Allowed(
        val nextResetCount24h: Int,
        val nextWindowStartMs: Long
    ) : AdminResetCooldownResult()

    data class Blocked(
        val reasonBn: String,
        val reasonEn: String,
        val waitSeconds: Long = 0L
    ) : AdminResetCooldownResult()
}

object AdminResetCooldownPolicy {
    const val COOLDOWN_MS: Long = 2L * 60L * 1000L
    const val WINDOW_24H_MS: Long = 24L * 60L * 60L * 1000L
    const val MAX_RESETS_PER_24H: Int = 5

    fun evaluate(
        existing: MasterSchoolRequestRecord?,
        serverNowMs: Long
    ): AdminResetCooldownResult {
        if (existing == null) {
            return AdminResetCooldownResult.Allowed(
                nextResetCount24h = 1,
                nextWindowStartMs = serverNowMs
            )
        }
        val windowExpired = existing.windowStartMs <= 0L ||
            (serverNowMs - existing.windowStartMs) > WINDOW_24H_MS
        val activeWindowStart = if (windowExpired) serverNowMs else existing.windowStartMs
        val currentCount = if (windowExpired) 0 else existing.resetCount24h.coerceAtLeast(0)

        if (currentCount >= MAX_RESETS_PER_24H) {
            return AdminResetCooldownResult.Blocked(
                reasonBn = "২৪ ঘণ্টায় সর্বোচ্চ $MAX_RESETS_PER_24H বার পাসওয়ার্ড রিসেট অনুরোধ পাঠানো যায়। পরে আবার চেষ্টা করুন।",
                reasonEn = "Daily limit of $MAX_RESETS_PER_24H admin reset requests reached. Try again after 24 hours."
            )
        }

        val cleanStatus = MasterRequestStatuses.normalize(existing.status)
        if (cleanStatus == MasterRequestStatuses.PIN_ISSUED && existing.isPinExpired(serverNowMs)) {
            return AdminResetCooldownResult.Allowed(
                nextResetCount24h = currentCount + 1,
                nextWindowStartMs = activeWindowStart
            )
        }

        val lastReqAt = maxOf(existing.lastRequestedAtMs, existing.updatedAtMs)
        val elapsedSinceLast = (serverNowMs - lastReqAt).coerceAtLeast(0L)
        if (cleanStatus in setOf(MasterRequestStatuses.PENDING, MasterRequestStatuses.PIN_ISSUED) &&
            lastReqAt > 0L &&
            elapsedSinceLast < COOLDOWN_MS
        ) {
            val waitSec = ((COOLDOWN_MS - elapsedSinceLast) + 999L) / 1000L
            return AdminResetCooldownResult.Blocked(
                reasonBn = "নতুন রিসেট অনুরোধ পাঠাতে অনুগ্রহ করে $waitSec সেকেন্ড অপেক্ষা করুন।",
                reasonEn = "Please wait $waitSec seconds before sending another reset request.",
                waitSeconds = waitSec
            )
        }

        return AdminResetCooldownResult.Allowed(
            nextResetCount24h = currentCount + 1,
            nextWindowStartMs = activeWindowStart
        )
    }
}

sealed class SchoolDeleteValidationResult {
    data object Valid : SchoolDeleteValidationResult()
    data class Invalid(
        val messageBn: String,
        val messageEn: String
    ) : SchoolDeleteValidationResult()
}

object ThreeStepSchoolDeleteValidator {
    fun validateStep1(schoolId: String, typedOrConfirmedId: String): SchoolDeleteValidationResult {
        val cleanId = normalizeSchoolId(schoolId)
        if (SchoolDefaults.isMasterSchool(cleanId)) {
            return SchoolDeleteValidationResult.Invalid(
                messageBn = "মাস্টার স্কুল (139783) সম্পূর্ণ সুরক্ষিত (IMMUTABLE) — কখনোই মুছে ফেলা বা স্থগিত করা যাবে না।",
                messageEn = "Master School (139783) is immutable and cannot be suspended, archived, or deleted."
            )
        }
        if (cleanId.isBlank() || !cleanId.equals(normalizeSchoolId(typedOrConfirmedId), ignoreCase = true)) {
            return SchoolDeleteValidationResult.Invalid(
                messageBn = "স্কুলের নাম ও কোড নিশ্চিত করুন।",
                messageEn = "Please confirm the exact School Name and School ID."
            )
        }
        return SchoolDeleteValidationResult.Valid
    }

    fun validateStep2(firstCredential: String): SchoolDeleteValidationResult {
        val clean = firstCredential.trim()
        if (clean.length < 4) {
            return SchoolDeleteValidationResult.Invalid(
                messageBn = "মাস্টার অ্যাডমিন পাসওয়ার্ড/পিন কমপক্ষে ৪ অক্ষরের হতে হবে।",
                messageEn = "Master Admin password/PIN must be at least 4 characters."
            )
        }
        return SchoolDeleteValidationResult.Valid
    }

    fun validateStep3(
        schoolId: String,
        firstCredential: String,
        secondCredential: String,
        verifyMasterCredential: (String) -> Boolean
    ): SchoolDeleteValidationResult {
        val cleanId = normalizeSchoolId(schoolId)
        if (SchoolDefaults.isMasterSchool(cleanId)) {
            return SchoolDeleteValidationResult.Invalid(
                messageBn = "মাস্টার স্কুল (139783) সম্পূর্ণ সুরক্ষিত (IMMUTABLE) — মুছে ফেলা সম্ভব নয়।",
                messageEn = "Master School (139783) is permanently protected and cannot be deleted."
            )
        }
        val p1 = firstCredential.trim()
        val p2 = secondCredential.trim()
        if (p1.length < 4 || p2.length < 4) {
            return SchoolDeleteValidationResult.Invalid(
                messageBn = "ধাপ ২ ও ধাপ ৩-এ মাস্টার অ্যাডমিন পাসওয়ার্ড/পিন সঠিকভাবে লিখুন।",
                messageEn = "Enter your Master Admin password/PIN in both verification steps."
            )
        }
        if (p1 != p2) {
            return SchoolDeleteValidationResult.Invalid(
                messageBn = "ধাপ ২ এবং ধাপ ৩-এর পাসওয়ার্ড/পিন মিলেনি। পুনরায় যাচাই করুন।",
                messageEn = "Password/PIN confirmation in Step 3 does not match Step 2."
            )
        }
        if (!verifyMasterCredential(p1)) {
            return SchoolDeleteValidationResult.Invalid(
                messageBn = "মাস্টার অ্যাডমিন পাসওয়ার্ড/পিন ভুল হয়েছে। স্কুল মুছে ফেলা বাতিল করা হয়েছে।",
                messageEn = "Incorrect Master Admin password/PIN. School delete rejected."
            )
        }
        return SchoolDeleteValidationResult.Valid
    }
}

@Immutable
data class NewSchoolDraft(
    val schoolId: String = "",
    val schoolName: String = "",
    val emisCode: String = "",
    val upazilaDistrict: String = "",
    val adminName: String = "",
    val adminPhone: String = "",
    val lastRequestId: String = ""
) {
    fun toJson(): String = JSONObject().apply {
        put("schoolId", schoolId)
        put("schoolName", schoolName)
        put("emisCode", emisCode)
        put("upazilaDistrict", upazilaDistrict)
        put("adminName", adminName)
        put("adminPhone", adminPhone)
        put("lastRequestId", lastRequestId)
    }.toString()

    companion object {
        fun fromJson(raw: String): NewSchoolDraft? {
            if (raw.isBlank()) return null
            return runCatching {
                val obj = JSONObject(raw)
                NewSchoolDraft(
                    schoolId = obj.optString("schoolId", ""),
                    schoolName = obj.optString("schoolName", ""),
                    emisCode = obj.optString("emisCode", ""),
                    upazilaDistrict = obj.optString("upazilaDistrict", ""),
                    adminName = obj.optString("adminName", ""),
                    adminPhone = obj.optString("adminPhone", ""),
                    lastRequestId = obj.optString("lastRequestId", "")
                )
            }.getOrNull()
        }
    }
}

object MasterPinOtpGenerator {
    private val secureRandom = SecureRandom()
    private val TRIVIAL_6 = setOf(
        "000000", "111111", "222222", "333333", "444444",
        "555555", "666666", "777777", "888888", "999999",
        "123456", "654321", "012345", "112233", "121212"
    )

    fun generateOneTime6DigitPin(): String {
        repeat(40) {
            val candidate = (100000 + secureRandom.nextInt(900000)).toString()
            if (candidate !in TRIVIAL_6) return candidate
        }
        return (100000 + secureRandom.nextInt(900000)).toString()
    }

    fun buildWhatsAppOneTimePinMessage(
        requestType: String,
        schoolName: String,
        schoolId: String,
        adminName: String,
        oneTimePin: String
    ): String {
        val actionBn = if (MasterRequestTypes.normalize(requestType) == MasterRequestTypes.ADMIN_PIN_RESET) {
            "স্কুল অ্যাডমিন পাসওয়ার্ড রিসেট (১-বারের পিন)"
        } else {
            "নতুন স্কুল অনুমোদন ও সক্রিয়করণ (১-বারের পিন)"
        }
        val nameDisplay = adminName.ifBlank { "প্রধান শিক্ষক/অ্যাডমিন" }
        return buildString {
            appendLine("🔐 শিক্ষাখাতা মাস্টার কন্ট্রোল")
            appendLine("বিষয়: $actionBn")
            appendLine("স্কুল: ${schoolName.ifBlank { schoolId }} (কোড: $schoolId)")
            appendLine("প্রাপক: $nameDisplay")
            appendLine("৫-মিনিটের ১-বারের পিন: $oneTimePin")
            appendLine("⚠️ সতর্কতা: এই পিনটি মাত্র ৫ মিনিট সক্রিয় থাকবে এবং একবার ব্যবহারের সাথে সাথেই অকার্যকর হয়ে যাবে। অ্যাপে এই পিন দিয়ে নিজের পাসওয়ার্ড সেট করুন।")
        }.trim()
    }
}
