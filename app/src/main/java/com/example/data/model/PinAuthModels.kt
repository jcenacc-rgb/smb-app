package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

object PinAccountRoles {
    const val TEACHER = "TEACHER"
    const val GUARDIAN = "GUARDIAN"

    fun normalize(raw: String?): String =
        if (raw?.trim()?.equals(GUARDIAN, ignoreCase = true) == true) GUARDIAN else TEACHER
}

object PinRequestTypes {
    const val NEW_ACCOUNT = "NEW_ACCOUNT"
    const val PIN_RESET = "PIN_RESET"
    const val ADMIN_ISSUED = "ADMIN_ISSUED"

    fun normalize(raw: String?): String = when (raw?.trim()?.uppercase(Locale.US)) {
        PIN_RESET -> PIN_RESET
        ADMIN_ISSUED -> ADMIN_ISSUED
        else -> NEW_ACCOUNT
    }
}

object PinSecurityHelper {
    private val secureRandom = SecureRandom()
    private val TRIVIAL_PINS = setOf(
        "0000", "1111", "2222", "3333", "4444", "5555", "6666", "7777", "8888", "9999",
        "1234", "2345", "3456", "4567", "5678", "6789", "4321", "9876", "0123", "1122", "1212"
    )

    const val LOCKOUT_THRESHOLD = 5
    const val LOCKOUT_DURATION_MS = 15L * 60L * 1000L

    fun isLockoutActive(lockedUntilMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean =
        lockedUntilMs > nowMs

    fun remainingLockoutSeconds(lockedUntilMs: Long, nowMs: Long = System.currentTimeMillis()): Long =
        ((lockedUntilMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L

    fun formatLockoutRemaining(lockedUntilMs: Long, isBangla: Boolean = true, nowMs: Long = System.currentTimeMillis()): String {
        val totalSec = remainingLockoutSeconds(lockedUntilMs, nowMs).coerceAtLeast(1L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return if (isBangla) {
            if (mins > 0L) "$mins মিনিট $secs সেকেন্ড" else "$secs সেকেন্ড"
        } else {
            if (mins > 0L) "${mins}m ${secs}s" else "${secs}s"
        }
    }

    fun canonicalPhoneDigits(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        return when {
            digits.startsWith("8801") && digits.length >= 13 -> "0" + digits.takeLast(10)
            digits.startsWith("01") && digits.length == 11 -> digits
            digits.startsWith("1") && digits.length == 10 -> "0$digits"
            digits.length >= 10 -> digits.takeLast(11)
            else -> digits
        }
    }

    fun phonesEquivalent(phoneA: String, phoneB: String): Boolean {
        val a = canonicalPhoneDigits(phoneA)
        val b = canonicalPhoneDigits(phoneB)
        if (a.length < 10 || b.length < 10) return false
        return a == b || a.takeLast(10) == b.takeLast(10)
    }

    fun accountDocId(role: String, rawPhone: String): String {
        val prefix = if (PinAccountRoles.normalize(role) == PinAccountRoles.GUARDIAN) "G" else "T"
        val canonical = canonicalPhoneDigits(rawPhone)
        val safeDigits = canonical.ifBlank {
            rawPhone.filter { it.isLetterOrDigit() }.ifBlank { "acc_${System.currentTimeMillis()}" }
        }
        return "${prefix}_${safeDigits}".take(48)
    }

    fun isValidPin(rawPin: String): Boolean {
        val clean = rawPin.trim()
        return clean.length in 4..6 && clean.all { it.isDigit() }
    }

    fun generateRandom4DigitPin(): String {
        repeat(40) {
            val candidate = (1000 + secureRandom.nextInt(9000)).toString()
            if (candidate !in TRIVIAL_PINS) return candidate
        }
        return (1000 + secureRandom.nextInt(9000)).toString()
    }

    fun hashPin(rawPin: String): String = TeacherProfile.hashPassword(rawPin.trim())

    fun verifyPin(rawPin: String, storedHash: String): Boolean {
        val clean = rawPin.trim()
        if (!isValidPin(clean)) return false
        return TeacherProfile.verifyPassword(clean, storedHash)
    }

    private fun deriveStreamMask(schoolId: String, docId: String, length: Int): ByteArray {
        val seed = "${normalizeSchoolId(schoolId)}|$docId|MY_SCHOOL_ADMIN_PIN_VAULT_V1"
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        return ByteArray(length) { idx -> digest[idx % digest.size] }
    }

    /**
     * Reversible scoped seal so non-Admin Teachers/Guardians PINs can be displayed & shared by
     * the School Admin inside User PIN Vault without storing raw digits directly.
     * Primary Admin's PIN MUST NEVER be sealed (returns empty string).
     */
    fun sealVaultPin(
        rawPin: String,
        schoolId: String,
        docId: String,
        isPrimaryAdmin: Boolean
    ): String {
        if (isPrimaryAdmin) return ""
        val clean = rawPin.trim()
        if (!isValidPin(clean)) return ""
        val plainBytes = clean.toByteArray(Charsets.UTF_8)
        val mask = deriveStreamMask(schoolId, docId, plainBytes.size)
        val xored = ByteArray(plainBytes.size) { i -> (plainBytes[i].toInt() xor mask[i].toInt()).toByte() }
        return "v1:" + xored.joinToString("") { "%02x".format(it) }
    }

    fun unsealVaultPin(
        sealed: String,
        schoolId: String,
        docId: String,
        isPrimaryAdmin: Boolean
    ): String {
        if (isPrimaryAdmin) return ""
        val trimmed = sealed.trim()
        if (!trimmed.startsWith("v1:")) return ""
        val hex = trimmed.removePrefix("v1:")
        if (hex.isEmpty() || hex.length % 2 != 0) return ""
        val cipherBytes = runCatching {
            ByteArray(hex.length / 2) { i ->
                hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull() ?: return ""
        val mask = deriveStreamMask(schoolId, docId, cipherBytes.size)
        val plainBytes = ByteArray(cipherBytes.size) { i -> (cipherBytes[i].toInt() xor mask[i].toInt()).toByte() }
        val decoded = String(plainBytes, Charsets.UTF_8)
        return if (isValidPin(decoded)) decoded else ""
    }

    fun buildWhatsAppPinMessage(
        schoolName: String,
        schoolCode: String,
        role: String,
        recipientName: String,
        phone: String,
        pin: String,
        isBangla: Boolean
    ): String {
        val cleanSchool = schoolName.trim().ifBlank { SchoolDefaults.SCHOOL_NAME_EN }
        val cleanCode = schoolCode.trim().ifBlank { SchoolDefaults.SCHOOL_CODE }
        val cleanName = recipientName.trim().ifBlank {
            if (PinAccountRoles.normalize(role) == PinAccountRoles.GUARDIAN) "অভিভাবক" else "শিক্ষক"
        }
        val cleanPhone = canonicalPhoneDigits(phone).ifBlank { phone.trim() }
        val isGuardian = PinAccountRoles.normalize(role) == PinAccountRoles.GUARDIAN

        return if (isBangla) {
            buildString {
                appendLine("আসসালামু আলাইকুম/আদাব $cleanName,")
                appendLine("$cleanSchool (School ID: $cleanCode)-এর ${if (isGuardian) "অভিভাবক" else "শিক্ষক"} অ্যাকাউন্ট অনুমোদিত হয়েছে।")
                appendLine()
                appendLine("• মোবাইল নম্বর: $cleanPhone")
                appendLine("• আপনার গোপন পিন (PIN): $pin")
                appendLine()
                append("লগইন স্ক্রিনে '${if (isGuardian) "অভিভাবক লগইন" else "শিক্ষক লগইন"}' ট্যাব থেকে মোবাইল নম্বর ও পিন দিয়ে প্রবেশ করুন। নিরাপত্তার স্বার্থে আপনার পিনটি কারো সাথে শেয়ার করবেন না।")
            }
        } else {
            buildString {
                appendLine("Hello $cleanName,")
                appendLine("Your ${if (isGuardian) "Guardian" else "Teacher"} account for $cleanSchool (School ID: $cleanCode) is now active.")
                appendLine()
                appendLine("• Registered Phone: $cleanPhone")
                appendLine("• Secret Login PIN: $pin")
                appendLine()
                append("Open the '${if (isGuardian) "Guardian Login" else "Teacher Login"}' tab and sign in with your mobile number and PIN. Please keep this PIN confidential.")
            }
        }
    }
}

@Keep
@IgnoreExtraProperties
data class PinAccountRecord(
    @DocumentId val id: String = "",
    val schoolId: String = "",
    val role: String = PinAccountRoles.TEACHER,
    val isPrimaryAdmin: Boolean = false,
    val fullName: String = "",
    val phoneNumber: String = "",
    val normalizedDigits: String = "",
    val childClass: String = "",
    val childRoll: String = "",
    val childPreview: String = "",
    val verifiedStudentIds: List<String> = emptyList(),
    val approvalStatus: String = TeacherApprovalStatuses.PENDING,
    val requestType: String = PinRequestTypes.NEW_ACCOUNT,
    val pinHash: String = "",
    val vaultPinProtected: String = "",
    val requestedAtMs: Long = 0L,
    val reviewedAtMs: Long = 0L,
    val issuedAtMs: Long = 0L,
    val issuedByName: String = "",
    val sessionVersion: Long = 1L,
    val failedPinAttempts: Long = 0L,
    val pinLockedUntilMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun normalizedRole(): String = PinAccountRoles.normalize(role)
    fun normalizedStatus(): String = TeacherApprovalStatuses.normalize(approvalStatus)
    fun normalizedRequestType(): String = PinRequestTypes.normalize(requestType)
    fun effectiveDocId(): String = id.ifBlank { PinSecurityHelper.accountDocId(normalizedRole(), phoneNumber.ifBlank { normalizedDigits }) }
    fun effectiveSessionVersion(): Long = sessionVersion.coerceAtLeast(1L)

    fun revealVaultPin(): String = PinSecurityHelper.unsealVaultPin(
        sealed = vaultPinProtected,
        schoolId = schoolId,
        docId = effectiveDocId(),
        isPrimaryAdmin = isPrimaryAdmin
    )

    fun toWriteMap(targetSchoolId: String, includeCreatedAt: Boolean): Map<String, Any> = buildMap {
        val normRole = normalizedRole()
        val canonDigits = normalizedDigits.ifBlank { PinSecurityHelper.canonicalPhoneDigits(phoneNumber) }
        val normPhone = TeacherProfile.normalizePhone(phoneNumber.ifBlank { canonDigits })
        put("schoolId", normalizeSchoolId(targetSchoolId).take(32))
        put("role", normRole)
        put("isPrimaryAdmin", isPrimaryAdmin)
        put("fullName", fullName.trim().ifBlank { if (normRole == PinAccountRoles.GUARDIAN) "Guardian" else "Teacher" }.take(100))
        put("phoneNumber", normPhone.take(25))
        put("normalizedDigits", canonDigits.take(20))
        put("childClass", childClass.trim().take(40))
        put("childRoll", childRoll.trim().take(20))
        put("childPreview", childPreview.trim().take(240))
        put("verifiedStudentIds", verifiedStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(30))
        put("approvalStatus", normalizedStatus())
        put("requestType", normalizedRequestType())
        put("pinHash", pinHash.trim().take(128))
        put("vaultPinProtected", if (isPrimaryAdmin) "" else vaultPinProtected.trim().take(128))
        put("requestedAtMs", if (requestedAtMs > 0L) requestedAtMs else System.currentTimeMillis())
        put("reviewedAtMs", reviewedAtMs.coerceAtLeast(0L))
        put("issuedAtMs", issuedAtMs.coerceAtLeast(0L))
        put("issuedByName", issuedByName.trim().take(100))
        put("sessionVersion", sessionVersion.coerceAtLeast(1L))
        put("failedPinAttempts", failedPinAttempts.coerceAtLeast(0L))
        put("pinLockedUntilMs", pinLockedUntilMs.coerceAtLeast(0L))
        if (includeCreatedAt) {
            put("createdAt", FieldValue.serverTimestamp())
        }
        put("updatedAt", FieldValue.serverTimestamp())
    }
}
