package com.example

import com.example.data.model.AdminResetCooldownPolicy
import com.example.data.model.AdminResetCooldownResult
import com.example.data.model.ManagedSchoolRegistryEntry
import com.example.data.model.MasterPinOtpGenerator
import com.example.data.model.MasterRequestStatuses
import com.example.data.model.MasterRequestTypes
import com.example.data.model.MasterSchoolRequestRecord
import com.example.data.model.NewSchoolDraft
import com.example.data.model.NotificationCategories
import com.example.data.model.NotificationRecipientRoles
import com.example.data.model.PinSecurityHelper
import com.example.data.model.SchoolDefaults
import com.example.data.model.SchoolDeleteValidationResult
import com.example.data.model.SchoolStatusValues
import com.example.data.model.SchoolChatMessage
import com.example.data.model.SchoolTeacherMember
import com.example.data.model.SchoolWorkspace
import com.example.data.model.ServerClockHelper
import com.example.data.model.SmartNotificationItem
import com.example.data.model.TeacherProfile
import com.example.data.model.TeacherRoles
import com.example.data.model.ThreeStepSchoolDeleteValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MasterControlPlaneAndDeleteTest {

    @Test
    fun `master school 139783 is immutable and undeleteable across registry and 3-step delete`() {
        assertTrue(SchoolDefaults.isMasterSchool("139783"))
        assertTrue(SchoolDefaults.isMasterSchool(" 139783 "))
        assertFalse(SchoolDefaults.isMasterSchool("DEMO99"))

        val masterEntry = ManagedSchoolRegistryEntry(
            schoolId = "139783",
            schoolName = "Sreepur Masjid Bari GPS",
            schoolStatus = SchoolStatusValues.SOFT_ARCHIVED,
            isMasterSchool = true
        )
        assertTrue(masterEntry.isProtectedMaster())
        assertFalse(masterEntry.canSuspendOrArchive())
        assertFalse(masterEntry.canHardPurge())

        val step1 = ThreeStepSchoolDeleteValidator.validateStep1("139783", "139783")
        assertTrue(step1 is SchoolDeleteValidationResult.Invalid)

        val step3 = ThreeStepSchoolDeleteValidator.validateStep3(
            schoolId = "139783",
            firstCredential = "9988",
            secondCredential = "9988",
            verifyMasterCredential = { true }
        )
        assertTrue(step3 is SchoolDeleteValidationResult.Invalid)
    }

    @Test
    fun `five minute one-time PIN respects synced server clock window and burns on single use`() {
        val serverIssuedAtMs = 1_780_000_000_000L
        val localSkewNowMs = serverIssuedAtMs - 120_000L // Local clock lags server by 2 minutes
        val offsetMs = ServerClockHelper.computeOffsetMs(serverIssuedAtMs, localSkewNowMs)
        assertEquals(120_000L, offsetMs)

        val pin = MasterPinOtpGenerator.generateOneTime6DigitPin()
        assertEquals(6, pin.length)
        assertTrue(pin.all { it.isDigit() })

        val activeRecord = MasterSchoolRequestRecord(
            requestId = MasterSchoolRequestRecord.newSchoolRequestId("DEMO202"),
            requestType = MasterRequestTypes.NEW_SCHOOL,
            schoolId = "DEMO202",
            schoolName = "Demo Primary",
            status = MasterRequestStatuses.PIN_ISSUED,
            oneTimePinHash = PinSecurityHelper.hashPin(pin),
            oneTimePinUsed = false,
            pinIssuedAtMs = serverIssuedAtMs,
            pinExpiresAtMs = serverIssuedAtMs + ServerClockHelper.PIN_TTL_MS
        )

        val syncedAt4m59s = ServerClockHelper.syncedNowMs(offsetMs, localSkewNowMs + 299_000L)
        assertTrue(activeRecord.isPinActive(syncedAt4m59s))
        assertFalse(activeRecord.isPinExpired(syncedAt4m59s))
        assertEquals(1L, activeRecord.remainingPinSeconds(syncedAt4m59s))

        val syncedAt5m01s = ServerClockHelper.syncedNowMs(offsetMs, localSkewNowMs + 301_000L)
        assertFalse(activeRecord.isPinActive(syncedAt5m01s))
        assertTrue(activeRecord.isPinExpired(syncedAt5m01s))
        assertEquals(0L, activeRecord.remainingPinSeconds(syncedAt5m01s))

        val burnedRecord = activeRecord.copy(oneTimePinUsed = true, oneTimePinHash = "")
        assertFalse(burnedRecord.isPinActive(syncedAt4m59s))
        assertFalse(burnedRecord.isPinExpired(syncedAt4m59s))
    }

    @Test
    fun `new school draft persists all form inputs across expiry for seamless resend`() {
        val draft = NewSchoolDraft(
            schoolId = "884422",
            schoolName = "নতুন আদর্শ প্রাথমিক বিদ্যালয়",
            emisCode = "91411000001",
            upazilaDistrict = "Gazipur",
            adminName = "Kamal Uddin",
            adminPhone = "01711223344",
            lastRequestId = "NS_884422"
        )
        val decoded = NewSchoolDraft.fromJson(draft.toJson())
        assertNotNull(decoded)
        assertEquals(draft, decoded)
    }

    @Test
    fun `admin forgot password reset cooldown and 24h limit enforce anti-spam and allow resend after expiry`() {
        val t0 = 1_780_000_000_000L
        val first = AdminResetCooldownPolicy.evaluate(null, t0)
        assertTrue(first is AdminResetCooldownResult.Allowed)
        assertEquals(1, (first as AdminResetCooldownResult.Allowed).nextResetCount24h)

        val pendingReq = MasterSchoolRequestRecord(
            requestId = MasterSchoolRequestRecord.adminResetRequestId("DEMO202", "01711223344"),
            requestType = MasterRequestTypes.ADMIN_PIN_RESET,
            schoolId = "DEMO202",
            status = MasterRequestStatuses.PENDING,
            lastRequestedAtMs = t0,
            resetCount24h = 1,
            windowStartMs = t0
        )

        // Rapid retry at +30s is blocked by 2-min cooldown
        val rapidRetry = AdminResetCooldownPolicy.evaluate(pendingReq, t0 + 30_000L)
        assertTrue(rapidRetry is AdminResetCooldownResult.Blocked)
        assertTrue((rapidRetry as AdminResetCooldownResult.Blocked).waitSeconds > 0L)

        // Expired 5-min issued PIN allows resend immediately
        val expiredPinReq = pendingReq.copy(
            status = MasterRequestStatuses.PIN_ISSUED,
            pinIssuedAtMs = t0,
            lastRequestedAtMs = t0 + 280_000L
        )
        val afterExpiry = AdminResetCooldownPolicy.evaluate(expiredPinReq, t0 + 305_000L)
        assertTrue(afterExpiry is AdminResetCooldownResult.Allowed)

        // Reaching 5/24h cap blocks further requests until 24h window rolls over
        val cappedReq = pendingReq.copy(resetCount24h = AdminResetCooldownPolicy.MAX_RESETS_PER_24H)
        val blockedAtCap = AdminResetCooldownPolicy.evaluate(cappedReq, t0 + 3_600_000L)
        assertTrue(blockedAtCap is AdminResetCooldownResult.Blocked)

        val after24h = AdminResetCooldownPolicy.evaluate(
            cappedReq,
            t0 + AdminResetCooldownPolicy.WINDOW_24H_MS + 1_000L
        )
        assertTrue(after24h is AdminResetCooldownResult.Allowed)
        assertEquals(1, (after24h as AdminResetCooldownResult.Allowed).nextResetCount24h)
    }

    @Test
    fun `three-step non-master demo school delete enforces all 3 steps and credential check`() {
        val demoEntry = ManagedSchoolRegistryEntry(
            schoolId = "DEMO88",
            schoolName = "Demo School",
            schoolStatus = SchoolStatusValues.SOFT_ARCHIVED,
            isMasterSchool = false
        )
        assertTrue(demoEntry.canSuspendOrArchive())
        assertTrue(demoEntry.canHardPurge())

        assertTrue(
            ThreeStepSchoolDeleteValidator.validateStep1("DEMO88", "WRONG") is SchoolDeleteValidationResult.Invalid
        )
        assertTrue(
            ThreeStepSchoolDeleteValidator.validateStep1("DEMO88", "demo88") is SchoolDeleteValidationResult.Valid
        )
        assertTrue(
            ThreeStepSchoolDeleteValidator.validateStep2("123") is SchoolDeleteValidationResult.Invalid
        )
        assertTrue(
            ThreeStepSchoolDeleteValidator.validateStep2("1234") is SchoolDeleteValidationResult.Valid
        )
        assertTrue(
            ThreeStepSchoolDeleteValidator.validateStep3(
                schoolId = "DEMO88",
                firstCredential = "1234",
                secondCredential = "5678",
                verifyMasterCredential = { true }
            ) is SchoolDeleteValidationResult.Invalid
        )
        assertTrue(
            ThreeStepSchoolDeleteValidator.validateStep3(
                schoolId = "DEMO88",
                firstCredential = "1234",
                secondCredential = "1234",
                verifyMasterCredential = { false }
            ) is SchoolDeleteValidationResult.Invalid
        )
        assertTrue(
            ThreeStepSchoolDeleteValidator.validateStep3(
                schoolId = "DEMO88",
                firstCredential = "2468",
                secondCredential = "2468",
                verifyMasterCredential = { it == "2468" }
            ) is SchoolDeleteValidationResult.Valid
        )
    }

    @Test
    fun `control plane registry model strictly omits all student, marks, and attendance data fields`() {
        val fieldNames = ManagedSchoolRegistryEntry::class.java.declaredFields.map { it.name.lowercase() }
        val forbiddenTerms = listOf("student", "mark", "exam", "attendance", "roll", "guardian")
        forbiddenTerms.forEach { term ->
            assertFalse(
                "Registry metadata must never expose '$term' fields",
                fieldNames.any { it.contains(term) }
            )
        }
    }

    @Test
    fun `demo status is recognized and remains login-enabled while suspended archived and purged are blocked`() {
        assertEquals(SchoolStatusValues.DEMO, SchoolStatusValues.normalize("demo"))
        assertEquals(SchoolStatusValues.DEMO, SchoolStatusValues.normalize(" DEMO "))
        assertTrue(SchoolStatusValues.displayLabel(SchoolStatusValues.DEMO, isBangla = true).contains("ডেমো"))
        assertEquals("Demo", SchoolStatusValues.displayLabel(SchoolStatusValues.DEMO, isBangla = false))

        assertFalse(SchoolStatusValues.isLoginBlocked(SchoolStatusValues.ACTIVE))
        assertFalse(SchoolStatusValues.isLoginBlocked(SchoolStatusValues.DEMO))
        assertTrue(SchoolStatusValues.isLoginBlocked(SchoolStatusValues.SUSPENDED))
        assertTrue(SchoolStatusValues.isLoginBlocked(SchoolStatusValues.SOFT_ARCHIVED))
        assertTrue(SchoolStatusValues.isLoginBlocked(SchoolStatusValues.PURGED))
    }

    @Test
    fun `pending_approval blocks login and maps cleanly with active and rejected dual-read statuses`() {
        assertEquals(SchoolStatusValues.PENDING_APPROVAL, SchoolStatusValues.normalize("pending_approval"))
        assertEquals(SchoolStatusValues.PENDING_APPROVAL, SchoolStatusValues.normalize("PENDING_APPROVAL"))
        assertTrue(SchoolStatusValues.isLoginBlocked(SchoolStatusValues.PENDING_APPROVAL))

        assertTrue(MasterRequestStatuses.isPendingApproval("pending_approval"))
        assertTrue(MasterRequestStatuses.isPendingApproval("PENDING"))
        assertTrue(MasterRequestStatuses.isActiveOrActivated("active"))
        assertTrue(MasterRequestStatuses.isActiveOrActivated("ACTIVATED"))
        assertTrue(MasterRequestStatuses.isRejected("rejected"))
        assertTrue(MasterRequestStatuses.isRejected("REJECTED"))

        val entry = ManagedSchoolRegistryEntry(
            schoolId = "NEW505",
            schoolName = "নতুন প্রাথমিক বিদ্যালয়",
            emisCode = "91411000999",
            upazilaDistrict = "Sreepur, Gazipur",
            adminName = "Rahim",
            adminPhone = "01700001122",
            schoolStatus = SchoolStatusValues.ACTIVE,
            isMasterSchool = false,
            updatedAtMs = 1_780_000_000_000L
        )
        val roundTrip = ManagedSchoolRegistryEntry.fromCacheJson(entry.toCacheJson())
        assertNotNull(roundTrip)
        assertEquals("NEW505", roundTrip!!.schoolId)
        assertEquals(entry.schoolName, roundTrip.schoolName)
        assertEquals(entry.schoolStatus, roundTrip.schoolStatus)
        assertFalse(roundTrip.isProtectedMaster())
    }

    @Test
    fun `non-master school never falls back to master code or EMIS, requires manual EMIS, and drops roomId payload keys`() {
        val dummy = SchoolWorkspace(schoolId = "100000", displaySchoolCode = "139783", emisCode = "91411 070 804")
        assertEquals("100000", dummy.canonicalSchoolId())
        assertEquals("100000", dummy.effectiveDisplaySchoolCode())
        assertEquals("", dummy.effectiveEmisCode())
        assertTrue(SchoolDefaults.isLegacyDummySchoolId("100000"))
        assertFalse(SchoolDefaults.isLegacyDummySchoolId("139783"))

        val master = SchoolWorkspace(schoolId = SchoolDefaults.SCHOOL_CODE, displaySchoolCode = "", emisCode = "")
        assertEquals(SchoolDefaults.SCHOOL_CODE, master.canonicalSchoolId())
        assertEquals(SchoolDefaults.SCHOOL_CODE, master.effectiveDisplaySchoolCode())
        assertEquals(SchoolDefaults.EMIS_CODE, master.effectiveEmisCode())

        assertNotNull(
            SchoolDefaults.validateNonMasterIdentity(
                schoolId = "NEW505",
                displayCode = "NEW505",
                emisCode = "",
                requireNonEmptyEmis = true
            )
        )

        val chatPayload = SchoolChatMessage(roomId = "100000", schoolId = "100000", text = "hi").toCreateMapForSchool("100000")
        assertFalse(chatPayload.containsKey("roomId"))
        assertEquals("100000", chatPayload["schoolId"])

        val profilePayload = TeacherProfile(teacherName = "A", schoolRoomId = "100000").toCreateMap("u1")
        assertFalse(profilePayload.containsKey("schoolRoomId"))
    }

    @Test
    fun `non-master identity guard blocks master code, master EMIS in English or Bangla digits, and duplicate EMIS`() {
        assertNotNull(SchoolDefaults.validateNonMasterIdentity("DUMMY901", "139783", "91411000123"))
        assertNotNull(SchoolDefaults.validateNonMasterIdentity("DUMMY901", "DUMMY901", "91411 070 804"))
        assertNotNull(SchoolDefaults.validateNonMasterIdentity("DUMMY901", "DUMMY901", "91411070804"))
        assertNotNull(SchoolDefaults.validateNonMasterIdentity("DUMMY901", "DUMMY901", "৯১৪১১ ০৭০ ৮০৪"))
        assertNotNull(
            SchoolDefaults.validateNonMasterIdentity(
                schoolId = "DUMMY902",
                displayCode = "DUMMY902",
                emisCode = "91411000555",
                existingEmisBySchool = mapOf("DUMMY901" to "91411 000 555")
            )
        )
        assertNull(
            SchoolDefaults.validateNonMasterIdentity(
                schoolId = "DUMMY902",
                displayCode = "DUMMY902",
                emisCode = "91411000666",
                existingEmisBySchool = mapOf("DUMMY901" to "91411 000 555")
            )
        )
        assertNull(
            SchoolDefaults.validateNonMasterIdentity(
                schoolId = SchoolDefaults.SCHOOL_CODE,
                displayCode = SchoolDefaults.SCHOOL_CODE,
                emisCode = SchoolDefaults.EMIS_CODE
            )
        )
    }

    @Test
    fun `isTeacherAdmin does not leak admin to unlisted phone on shared device and notifications isolate per school`() {
        val ws = SchoolWorkspace(
            schoolId = "DUMMY901",
            adminDeviceId = "DEV_SHARED",
            teachers = listOf(
                SchoolTeacherMember(
                    deviceId = "DEV_SHARED",
                    name = "Owner Admin",
                    phoneNumber = "01711111111",
                    role = TeacherRoles.ADMIN
                ),
                SchoolTeacherMember(
                    deviceId = "DEV_SHARED",
                    name = "Teacher",
                    phoneNumber = "01722222222",
                    role = TeacherRoles.USER
                )
            )
        )
        assertTrue(ws.isTeacherAdmin("DEV_SHARED", "01711111111"))
        assertFalse(ws.isTeacherAdmin("DEV_SHARED", "01722222222"))
        assertFalse(ws.isTeacherAdmin("DEV_SHARED", "01799999999"))

        val masterNotif = SmartNotificationItem(
            id = "m1",
            schoolId = SchoolDefaults.SCHOOL_CODE,
            recipientRole = NotificationRecipientRoles.ADMIN,
            category = NotificationCategories.MASTER_CONTROL
        )
        assertTrue(masterNotif.matchesTeacherOrAdmin(isAdmin = true, isMasterSchool = true, activeSchoolId = SchoolDefaults.SCHOOL_CODE))
        assertFalse(masterNotif.matchesTeacherOrAdmin(isAdmin = true, isMasterSchool = false, activeSchoolId = "DUMMY901"))

        val foreignNotif = SmartNotificationItem(
            id = "f1",
            schoolId = "OTHER777",
            recipientRole = NotificationRecipientRoles.ALL,
            category = NotificationCategories.NOTICE
        )
        assertFalse(foreignNotif.matchesTeacherOrAdmin(isAdmin = true, isMasterSchool = false, activeSchoolId = "DUMMY901"))
    }
}


