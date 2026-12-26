package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddBusiness
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.OneTimePinCheckResult
import com.example.data.firebase.SchoolRepository
import com.example.data.local.AppPreferences
import com.example.data.model.MasterRequestStatuses
import com.example.data.model.MasterSchoolRequestRecord
import com.example.data.model.NewSchoolDraft
import com.example.data.model.PinSecurityHelper
import com.example.data.model.SchoolDefaults
import com.example.data.model.ServerClockHelper
import com.example.data.model.TeacherProfile
import com.example.data.model.normalizeSchoolId
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NewSchoolOnboardingDialog(
    deviceId: String,
    initialAdminName: String,
    initialPhone: String,
    repository: SchoolRepository,
    isBangla: Boolean,
    onDismiss: () -> Unit,
    onActivatedSchool: (schoolId: String, adminName: String, adminPhone: String, password: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedDraft = remember { AppPreferences.loadNewSchoolDraft(context) }

    var stepIndex by remember {
        mutableIntStateOf(if (savedDraft?.lastRequestId?.isNotBlank() == true) 1 else 0)
    }
    var schoolId by remember {
        mutableStateOf(savedDraft?.schoolId.orEmpty())
    }
    var schoolName by remember { mutableStateOf(savedDraft?.schoolName.orEmpty()) }
    var emisCode by remember { mutableStateOf(savedDraft?.emisCode.orEmpty()) }
    var upazilaDistrict by remember { mutableStateOf(savedDraft?.upazilaDistrict.orEmpty()) }
    var adminName by remember { mutableStateOf(savedDraft?.adminName?.ifBlank { initialAdminName } ?: initialAdminName) }
    var adminPhone by remember { mutableStateOf(savedDraft?.adminPhone?.ifBlank { initialPhone } ?: initialPhone) }

    var oneTimePin by remember { mutableStateOf("") }
    var isPinUnlocked by remember { mutableStateOf(false) }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPasswords by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var infoBanner by remember { mutableStateOf<String?>(null) }

    var serverOffsetMs by remember { mutableLongStateOf(0L) }
    var tickerNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val cleanSchoolId = normalizeSchoolId(schoolId)
    val activeReqId = remember(cleanSchoolId) {
        if (cleanSchoolId.length >= 2) MasterSchoolRequestRecord.newSchoolRequestId(cleanSchoolId) else ""
    }
    val liveRequestFlow = remember(activeReqId) {
        if (activeReqId.isNotBlank()) repository.observeMasterSchoolRequest(activeReqId) else null
    }
    val liveRequest by (liveRequestFlow?.collectAsStateWithLifecycle(initialValue = null)
        ?: remember { mutableStateOf<MasterSchoolRequestRecord?>(null) })

    // Persist draft on every field change so inputs survive PIN expiry or dialog close
    LaunchedEffect(schoolId, schoolName, emisCode, upazilaDistrict, adminName, adminPhone, stepIndex) {
        AppPreferences.saveNewSchoolDraft(
            context,
            NewSchoolDraft(
                schoolId = schoolId,
                schoolName = schoolName,
                emisCode = emisCode,
                upazilaDistrict = upazilaDistrict,
                adminName = adminName,
                adminPhone = adminPhone,
                lastRequestId = if (stepIndex == 1 && activeReqId.isNotBlank()) activeReqId else ""
            )
        )
    }

    // Sync server clock and tick 1s countdown
    LaunchedEffect(Unit) {
        serverOffsetMs = repository.syncServerTimeOffsetMs()
        while (true) {
            tickerNowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val syncedNowMs = ServerClockHelper.syncedNowMs(serverOffsetMs, tickerNowMs)
    val reqStatus = liveRequest?.let { MasterRequestStatuses.normalize(it.status) }.orEmpty()
    val isLivePinExpired = liveRequest?.isPinExpired(syncedNowMs) == true
    val liveRemainingSeconds = liveRequest?.remainingPinSeconds(syncedNowMs) ?: 0L

    LaunchedEffect(isLivePinExpired, reqStatus, liveRequest?.oneTimePinUsed) {
        if (isLivePinExpired || liveRequest?.oneTimePinUsed == true || reqStatus != MasterRequestStatuses.PIN_ISSUED) {
            if (isPinUnlocked && reqStatus != MasterRequestStatuses.ACTIVATED) {
                isPinUnlocked = false
            }
        }
    }

    val sendOrResendRequest: () -> Unit = {
        val cleanId = normalizeSchoolId(schoolId)
        val cleanName = schoolName.trim()
        val cleanEmis = emisCode.trim()
        val cleanAdmin = adminName.trim()
        val normPhone = TeacherProfile.normalizePhone(adminPhone)
        val identityError = SchoolDefaults.validateNonMasterIdentity(
            schoolId = cleanId,
            displayCode = cleanId,
            emisCode = cleanEmis,
            requireNonEmptyEmis = true
        )
        when {
            cleanId.length < 2 -> localError = if (isBangla) "সরকারি স্কুল আইডি (School ID) নিজে লিখুন।" else "Enter your Govt. School ID manually."
            SchoolDefaults.isMasterSchool(cleanId) -> localError = if (isBangla) {
                "মাস্টার স্কুল (139783) কোড সংরক্ষিত — অন্য একটি সরকারি স্কুল আইডি লিখুন।"
            } else {
                "Master School ID (139783) is reserved. Enter your own School ID."
            }
            SchoolDefaults.isLegacyDummySchoolId(cleanId) -> localError = if (isBangla) {
                "'100000' কোডটি বিদ্যমান ডেমো স্কুলের জন্য সংরক্ষিত — অন্য একটি সরকারি স্কুল আইডি লিখুন।"
            } else {
                "School ID '100000' is already assigned. Enter your own School ID."
            }
            identityError != null -> localError = identityError
            cleanName.isBlank() -> localError = if (isBangla) "স্কুলের নাম লিখুন।" else "Enter School Name."
            cleanAdmin.isBlank() -> localError = if (isBangla) "প্রধান শিক্ষক / অ্যাডমিনের নাম লিখুন।" else "Enter Admin Name."
            PinSecurityHelper.canonicalPhoneDigits(normPhone).length < 10 ->
                localError = if (isBangla) "সঠিক ১১ ডিজিটের মোবাইল নম্বর দিন।" else "Enter a valid 11-digit mobile number."
            else -> {
                scope.launch {
                    localError = null
                    infoBanner = null
                    isBusy = true
                    val res = repository.submitNewSchoolRequest(
                        rawSchoolId = cleanId,
                        schoolName = cleanName,
                        emisCode = emisCode,
                        upazilaDistrict = upazilaDistrict,
                        adminName = cleanAdmin,
                        adminPhone = normPhone
                    )
                    isBusy = false
                    res.onSuccess {
                        isPinUnlocked = false
                        oneTimePin = ""
                        newPassword = ""
                        confirmPassword = ""
                        stepIndex = 1
                        infoBanner = if (isBangla) {
                            "আবেদন মাস্টার অ্যাডমিনের কাছে পাঠানো হয়েছে! মাস্টার অ্যাডমিন ৫-মিনিটের ১-বারের পিন ইস্যু করলে নিচে পিন দিয়ে পাসওয়ার্ড সেট করুন।"
                        } else {
                            "Request sent to Master Admin! Enter the 5-min one-time PIN below once issued."
                        }
                    }.onFailure { err ->
                        localError = err.message ?: "Could not submit request."
                    }
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = { Icon(Icons.Rounded.AddBusiness, contentDescription = null) },
        title = {
            Text(
                if (isBangla) "নতুন স্কুল আবেদন ও সক্রিয়করণ" else "Request New School & Activate"
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = stepIndex == 0,
                        onClick = { stepIndex = 0; localError = null },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("onboarding_tab_request")
                    ) {
                        Text(if (isBangla) "১. আবেদন তথ্য" else "1. Request", maxLines = 1)
                    }
                    SegmentedButton(
                        selected = stepIndex == 1,
                        onClick = { stepIndex = 1; localError = null },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("onboarding_tab_activate")
                    ) {
                        Text(if (isBangla) "২. পিন ও পাসওয়ার্ড" else "2. PIN & Password", maxLines = 1)
                    }
                }

                if (stepIndex == 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isBangla) {
                                "সরাসরি স্কুল খোলা বন্ধ আছে। তথ্য পূরণ করে মাস্টার অ্যাডমিনের কাছে আবেদন পাঠান (কোনো ইমেইল/ওটিপি লাগবে না) — এরপর ৫-মিনিটের ১-বারের পিন নিয়ে নিজের পাসওয়ার্ড সেট করুন।"
                            } else {
                                "Direct self-creation is disabled. Submit this request to the Master Admin (no email/OTP required), then use the 5-min one-time PIN to set your password."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    OutlinedTextField(
                        value = schoolId,
                        onValueChange = { schoolId = it.uppercase() },
                        label = { Text(if (isBangla) "সরকারি স্কুল আইডি (School ID) *" else "Govt. School ID *") },
                        placeholder = { Text(if (isBangla) "নিজে লিখুন (অটো নয়)" else "Enter manually") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_school_id_input")
                    )
                    OutlinedTextField(
                        value = schoolName,
                        onValueChange = { schoolName = it },
                        label = { Text(if (isBangla) "স্কুলের নাম *" else "School Name *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_school_name_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = emisCode,
                            onValueChange = { emisCode = it },
                            label = { Text(if (isBangla) "সরকারি EMIS কোড *" else "EMIS Code *") },
                            placeholder = { Text(if (isBangla) "নিজে লিখুন" else "Enter EMIS") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("onboarding_emis_input")
                        )
                        OutlinedTextField(
                            value = upazilaDistrict,
                            onValueChange = { upazilaDistrict = it },
                            label = { Text(if (isBangla) "উপজেলা / জেলা" else "Upazila / District") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("onboarding_upazila_input")
                        )
                    }
                    OutlinedTextField(
                        value = adminName,
                        onValueChange = { adminName = it },
                        label = { Text(if (isBangla) "প্রধান শিক্ষক / অ্যাডমিনের নাম" else "Admin Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_admin_name_input")
                    )
                    OutlinedTextField(
                        value = adminPhone,
                        onValueChange = { adminPhone = it },
                        label = { Text(if (isBangla) "অ্যাডমিন মোবাইল নম্বর" else "Admin Mobile") },
                        leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_admin_phone_input")
                    )
                } else {
                    // Step 2: 5-min One-Time PIN -> Unlock Password + Confirm Password
                    OutlinedTextField(
                        value = schoolId,
                        onValueChange = { schoolId = it.uppercase(); isPinUnlocked = false },
                        label = { Text(if (isBangla) "স্কুল আইডি (School ID)" else "School ID") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_step2_school_id_input")
                    )

                    if (liveRequest != null) {
                        val statusColor = when {
                            isLivePinExpired -> MaterialTheme.colorScheme.errorContainer
                            reqStatus == MasterRequestStatuses.PIN_ISSUED -> MaterialTheme.colorScheme.primaryContainer
                            reqStatus == MasterRequestStatuses.REJECTED -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                        Surface(
                            color = statusColor,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    text = when {
                                        isLivePinExpired ->
                                            if (isBangla) "পিনের ৫ মিনিটের মেয়াদ শেষ! আপনার সব তথ্য সংরক্ষিত আছে — নিচে থেকে রিসেন্ড করুন।"
                                            else "5-min PIN expired! All inputs are preserved — resend below."
                                        reqStatus == MasterRequestStatuses.PIN_ISSUED ->
                                            if (isBangla) "পিন সক্রিয় আছে • বাকি সময়: ${ServerClockHelper.formatCountdownMmSs(liveRemainingSeconds)}"
                                            else "PIN active • Time left: ${ServerClockHelper.formatCountdownMmSs(liveRemainingSeconds)}"
                                        reqStatus == MasterRequestStatuses.REJECTED ->
                                            if (isBangla) "আবেদনটি বাতিল হয়েছে। তথ্য সংশোধন করে আবার পাঠান।"
                                            else "Request was rejected. Resubmit from Step 1."
                                        reqStatus == MasterRequestStatuses.ACTIVATED ->
                                            if (isBangla) "এই স্কুলটি ইতোমধ্যে সক্রিয় হয়ে গেছে।"
                                            else "School already activated."
                                        else ->
                                            if (isBangla) "মাস্টার অ্যাডমিনের অনুমোদন ও ৫-মিনিটের পিনের অপেক্ষায় আছে..."
                                            else "Waiting for Master Admin to issue 5-min PIN..."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = oneTimePin,
                        onValueChange = { oneTimePin = it.filter { c -> c.isDigit() }.take(6); isPinUnlocked = false },
                        label = { Text(if (isBangla) "মাস্টার অ্যাডমিনের ৫-মিনিটের পিন" else "Master Admin 5-Min PIN") },
                        placeholder = { Text("123456") },
                        leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_otp_pin_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            enabled = !isBusy && activeReqId.isNotBlank() && oneTimePin.length >= 4,
                            onClick = {
                                scope.launch {
                                    localError = null
                                    infoBanner = null
                                    isBusy = true
                                    val check: OneTimePinCheckResult = repository.verifyOneTimePinStatus(
                                        requestId = activeReqId,
                                        enteredPin = oneTimePin
                                    )
                                    isBusy = false
                                    if (check.isValid) {
                                        serverOffsetMs = check.serverOffsetMs
                                        isPinUnlocked = true
                                        infoBanner = if (isBangla) {
                                            "পিন যাচাই সম্পন্ন (${ServerClockHelper.formatCountdownMmSs(check.remainingSeconds)} বাকি)। এবার নিচে নিজের পাসওয়ার্ড সেট করুন।"
                                        } else {
                                            "PIN verified (${ServerClockHelper.formatCountdownMmSs(check.remainingSeconds)} left). Set your password below."
                                        }
                                    } else {
                                        isPinUnlocked = false
                                        localError = check.errorMessageBn
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("onboarding_verify_pin_button")
                        ) {
                            Icon(
                                imageVector = if (isPinUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBangla) "পিন যাচাই" else "Verify PIN", maxLines = 1)
                        }

                        if (isLivePinExpired || reqStatus == MasterRequestStatuses.REJECTED || liveRequest == null) {
                            OutlinedButton(
                                enabled = !isBusy,
                                onClick = sendOrResendRequest,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("onboarding_resend_request_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBangla) "রিসেন্ড করুন" else "Resend", maxLines = 1)
                            }
                        }
                    }

                    HorizontalDivider()

                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it.take(32) },
                        enabled = isPinUnlocked && !isLivePinExpired && !isBusy,
                        label = { Text(if (isBangla) "নিজের পাসওয়ার্ড / পিন (কমপক্ষে ৪ অক্ষর)" else "Set Own Password (min 4 chars)") },
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(
                                onClick = { showPasswords = !showPasswords },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (showPasswords) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPasswords) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_new_password_input")
                    )

                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it.take(32) },
                        enabled = isPinUnlocked && !isLivePinExpired && !isBusy,
                        label = { Text(if (isBangla) "পাসওয়ার্ড নিশ্চিত করুন (Confirm)" else "Confirm Password") },
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                        visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_confirm_password_input")
                    )
                }

                if (!infoBanner.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = infoBanner!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (!localError.isNullOrBlank()) {
                    Text(
                        text = localError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            if (stepIndex == 0) {
                Button(
                    enabled = !isBusy,
                    onClick = sendOrResendRequest,
                    modifier = Modifier.testTag("create_school_submit_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(if (isBangla) "আবেদন পাঠান" else "Submit Request")
                }
            } else {
                Button(
                    enabled = !isBusy && isPinUnlocked && !isLivePinExpired &&
                        newPassword.trim().length >= 4 && newPassword.trim() == confirmPassword.trim(),
                    onClick = {
                        scope.launch {
                            localError = null
                            isBusy = true
                            val cleanName = schoolName.trim().ifBlank { liveRequest?.schoolName.orEmpty() }
                            val cleanEmis = emisCode.trim().ifBlank { liveRequest?.emisCode.orEmpty() }
                            val cleanUpazila = upazilaDistrict.trim().ifBlank { liveRequest?.upazilaDistrict.orEmpty() }
                            val cleanAdmin = adminName.trim().ifBlank { liveRequest?.adminName.orEmpty() }
                            val cleanPhone = TeacherProfile.normalizePhone(
                                adminPhone.ifBlank { liveRequest?.adminPhone.orEmpty() }
                            )
                            val res = repository.completeNewSchoolActivationWithPin(
                                rawSchoolId = cleanSchoolId,
                                schoolName = cleanName,
                                emisCode = cleanEmis,
                                upazilaDistrict = cleanUpazila,
                                adminName = cleanAdmin,
                                adminPhone = cleanPhone,
                                oneTimePin = oneTimePin,
                                newPassword = newPassword,
                                confirmPassword = confirmPassword,
                                deviceId = deviceId
                            )
                            isBusy = false
                            res.onSuccess { activatedId ->
                                AppPreferences.clearNewSchoolDraft(context)
                                onActivatedSchool(activatedId, cleanAdmin, cleanPhone, newPassword.trim())
                            }.onFailure { err ->
                                localError = err.message ?: "Activation failed."
                            }
                        }
                    },
                    modifier = Modifier.testTag("activate_school_confirm_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(if (isBangla) "স্কুল চালু করুন" else "Activate School")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(if (isBangla) "বাতিল" else "Cancel")
            }
        }
    )
}

@Composable
fun AdminPinResetWithOneTimePinDialog(
    initialSchoolId: String,
    initialPhone: String,
    repository: SchoolRepository,
    isBangla: Boolean,
    onDismiss: () -> Unit,
    onResetSuccess: (schoolId: String, phone: String, message: String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var schoolId by remember { mutableStateOf(initialSchoolId) }
    var phone by remember { mutableStateOf(initialPhone) }
    var oneTimePin by remember { mutableStateOf("") }
    var isPinUnlocked by remember { mutableStateOf(false) }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPasswords by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var infoBanner by remember { mutableStateOf<String?>(null) }

    var serverOffsetMs by remember { mutableLongStateOf(0L) }
    var tickerNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val cleanSchoolId = normalizeSchoolId(schoolId)
    val digits = PinSecurityHelper.canonicalPhoneDigits(phone)
    val activeReqId = remember(cleanSchoolId, digits) {
        if (cleanSchoolId.length >= 2 && digits.length >= 10) {
            MasterSchoolRequestRecord.adminResetRequestId(cleanSchoolId, phone)
        } else ""
    }
    val liveRequestFlow = remember(activeReqId) {
        if (activeReqId.isNotBlank()) repository.observeMasterSchoolRequest(activeReqId) else null
    }
    val liveRequest by (liveRequestFlow?.collectAsStateWithLifecycle(initialValue = null)
        ?: remember { mutableStateOf<MasterSchoolRequestRecord?>(null) })

    LaunchedEffect(Unit) {
        serverOffsetMs = repository.syncServerTimeOffsetMs()
        while (true) {
            tickerNowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val syncedNowMs = ServerClockHelper.syncedNowMs(serverOffsetMs, tickerNowMs)
    val isLivePinExpired = liveRequest?.isPinExpired(syncedNowMs) == true
    val liveRemainingSeconds = liveRequest?.remainingPinSeconds(syncedNowMs) ?: 0L
    val reqStatus = liveRequest?.let { MasterRequestStatuses.normalize(it.status) }.orEmpty()

    LaunchedEffect(isLivePinExpired, reqStatus, liveRequest?.oneTimePinUsed) {
        if (isLivePinExpired || liveRequest?.oneTimePinUsed == true || reqStatus != MasterRequestStatuses.PIN_ISSUED) {
            if (isPinUnlocked && reqStatus != MasterRequestStatuses.ACTIVATED) {
                isPinUnlocked = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = { Icon(Icons.Rounded.Key, contentDescription = null) },
        title = {
            Text(
                if (isBangla) "অ্যাডমিন পিন/পাসওয়ার্ড রিসেট (৫-মিঃ পিন)" else "Admin Password Reset (5-Min PIN)"
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = schoolId,
                    onValueChange = { schoolId = it.uppercase(); isPinUnlocked = false },
                    label = { Text(if (isBangla) "স্কুল আইডি (School ID)" else "School ID") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_reset_school_id_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it; isPinUnlocked = false },
                    label = { Text(if (isBangla) "অ্যাডমিন মোবাইল নম্বর" else "Admin Mobile Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_reset_phone_input")
                )

                if (liveRequest != null) {
                    Surface(
                        color = if (isLivePinExpired) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = when {
                                isLivePinExpired ->
                                    if (isBangla) "পিনের ৫ মিনিটের মেয়াদ শেষ! কোলডাউন শেষে নতুন অনুরোধ পাঠান।"
                                    else "5-min PIN expired! Send a new request."
                                reqStatus == MasterRequestStatuses.PIN_ISSUED ->
                                    if (isBangla) "রিসেট পিন সক্রিয় • বাকি: ${ServerClockHelper.formatCountdownMmSs(liveRemainingSeconds)}"
                                    else "Reset PIN active • Left: ${ServerClockHelper.formatCountdownMmSs(liveRemainingSeconds)}"
                                reqStatus == MasterRequestStatuses.PENDING ->
                                    if (isBangla) "মাস্টার অ্যাডমিনের অনুমোদনের অপেক্ষায় আছে..."
                                    else "Waiting for Master Admin..."
                                else ->
                                    if (isBangla) "স্ট্যাটাস: $reqStatus" else "Status: $reqStatus"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = oneTimePin,
                    onValueChange = { oneTimePin = it.filter { c -> c.isDigit() }.take(6); isPinUnlocked = false },
                    label = { Text(if (isBangla) "মাস্টার অ্যাডমিনের ৫-মিনিটের পিন" else "Master 5-Min PIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_reset_otp_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        enabled = !isBusy && activeReqId.isNotBlank() && oneTimePin.length >= 4,
                        onClick = {
                            scope.launch {
                                localError = null
                                infoBanner = null
                                isBusy = true
                                val check = repository.verifyOneTimePinStatus(activeReqId, oneTimePin)
                                isBusy = false
                                if (check.isValid) {
                                    serverOffsetMs = check.serverOffsetMs
                                    isPinUnlocked = true
                                    infoBanner = if (isBangla) {
                                        "পিন যাচাই সম্পন্ন (${ServerClockHelper.formatCountdownMmSs(check.remainingSeconds)} বাকি)। নিচে নতুন পাসওয়ার্ড লিখুন।"
                                    } else {
                                        "PIN verified (${ServerClockHelper.formatCountdownMmSs(check.remainingSeconds)} left). Set new password below."
                                    }
                                } else {
                                    isPinUnlocked = false
                                    localError = check.errorMessageBn
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_reset_verify_pin_button")
                    ) {
                        Text(if (isBangla) "পিন যাচাই" else "Verify PIN", maxLines = 1)
                    }
                    OutlinedButton(
                        enabled = !isBusy && cleanSchoolId.length >= 2 && digits.length >= 10,
                        onClick = {
                            scope.launch {
                                localError = null
                                infoBanner = null
                                isBusy = true
                                val res = repository.submitAdminPinResetRequest(cleanSchoolId, phone)
                                isBusy = false
                                res.onSuccess {
                                    isPinUnlocked = false
                                    infoBanner = if (isBangla) {
                                        "নতুন রিসেট অনুরোধ মাস্টার অ্যাডমিনের কাছে পাঠানো হয়েছে।"
                                    } else {
                                        "Reset request sent to Master Admin."
                                    }
                                }.onFailure { err ->
                                    localError = err.message ?: "Request blocked."
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_reset_resend_button")
                    ) {
                        Text(if (isBangla) "পুনরায় অনুরোধ" else "Send/Resend", maxLines = 1)
                    }
                }

                HorizontalDivider()

                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it.take(32) },
                    enabled = isPinUnlocked && !isLivePinExpired && !isBusy,
                    label = { Text(if (isBangla) "নতুন পাসওয়ার্ড / পিন" else "New Password / PIN") },
                    trailingIcon = {
                        IconButton(onClick = { showPasswords = !showPasswords }, modifier = Modifier.size(48.dp)) {
                            Icon(
                                imageVector = if (showPasswords) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle visibility"
                            )
                        }
                    },
                    visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_reset_new_password_input")
                )

                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it.take(32) },
                    enabled = isPinUnlocked && !isLivePinExpired && !isBusy,
                    label = { Text(if (isBangla) "নতুন পাসওয়ার্ড নিশ্চিত করুন" else "Confirm New Password") },
                    visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_reset_confirm_password_input")
                )

                if (!infoBanner.isNullOrBlank()) {
                    Text(infoBanner!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                if (!localError.isNullOrBlank()) {
                    Text(localError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy && isPinUnlocked && !isLivePinExpired &&
                    newPassword.trim().length >= 4 && newPassword.trim() == confirmPassword.trim(),
                onClick = {
                    scope.launch {
                        localError = null
                        isBusy = true
                        val res = repository.completeAdminPinResetWithPin(
                            rawSchoolId = cleanSchoolId,
                            rawPhone = phone,
                            oneTimePin = oneTimePin,
                            newPassword = newPassword,
                            confirmPassword = confirmPassword
                        )
                        isBusy = false
                        res.onSuccess {
                            onResetSuccess(
                                cleanSchoolId,
                                TeacherProfile.normalizePhone(phone),
                                if (isBangla) "নতুন অ্যাডমিন পাসওয়ার্ড সেট সম্পন্ন হয়েছে! এখন নতুন পাসওয়ার্ড দিয়ে প্রবেশ করুন।"
                                else "Admin password reset complete! Sign in with your new password."
                            )
                        }.onFailure { err ->
                            localError = err.message ?: "Reset failed."
                        }
                    }
                },
                modifier = Modifier.testTag("admin_reset_confirm_submit_button")
            ) {
                Text(if (isBangla) "পাসওয়ার্ড পরিবর্তন করুন" else "Update Password")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(if (isBangla) "বাতিল" else "Cancel")
            }
        }
    )
}
