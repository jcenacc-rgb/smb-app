package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddBusiness
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firebase.SchoolRepository
import com.example.data.local.AppPreferences
import com.example.data.local.SessionRoles
import com.example.data.model.ClassLevels
import com.example.data.model.PinAccountRoles
import com.example.data.model.PinSecurityHelper
import com.example.data.model.TeacherProfile
import com.example.data.model.generateUniqueSchoolNumber
import com.example.data.model.normalizeSchoolId
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.LocalLiteMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.rememberContactPhonePicker
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch

private enum class LoginTab(val roleKey: String, val labelBn: String, val labelEn: String) {
    TEACHER(PinAccountRoles.TEACHER, "শিক্ষক লগইন", "Teacher Login"),
    GUARDIAN(PinAccountRoles.GUARDIAN, "অভিভাবক লগইন", "Guardian Login");

    fun display(isBangla: Boolean): String = if (isBangla) "$labelBn ($labelEn)" else labelEn
}

private fun accountKey(schoolId: String, phone: String): String {
    return "cred_${normalizeSchoolId(schoolId)}_${TeacherProfile.normalizePhone(phone)}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchoolEntryScreen(
    deviceId: String,
    initialTeacherName: String,
    initialTeacherPhone: String = "",
    recentSchools: List<String>,
    repository: SchoolRepository,
    onToggleLanguage: () -> Unit = {},
    isLiteMode: Boolean = LocalLiteMode.current,
    onToggleLiteMode: () -> Unit = {},
    onEnteredSchool: (schoolId: String, teacherName: String, teacherPhone: String) -> Unit,
    onEnteredGuardian: (schoolId: String, guardianPhone: String, verifiedStudentIds: List<String>) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val currentLang = LocalAppLanguage.current
    val isBangla = currentLang == AppLanguage.BN
    val strings = LocalAppStrings.current
    val credsPrefs = remember(context) {
        context.applicationContext.getSharedPreferences("my_school_teacher_auth", Context.MODE_PRIVATE)
    }
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableStateOf(LoginTab.TEACHER) }
    var schoolIdInput by remember { mutableStateOf(recentSchools.firstOrNull().orEmpty().ifBlank { "139783" }) }
    var phoneInput by remember {
        mutableStateOf(
            initialTeacherPhone.ifBlank { credsPrefs.getString("last_phone", "").orEmpty() }
        )
    }
    var pinInput by remember { mutableStateOf("") }
    var pinVisible by remember { mutableStateOf(false) }

    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    // Modal triggers
    var showRequestAccountDialog by remember { mutableStateOf(false) }
    var showForgotPinDialog by remember { mutableStateOf(false) }
    var showCreateSchoolDialog by remember { mutableStateOf(false) }

    fun saveDeviceCredentials(schoolKeyRaw: String, phoneRaw: String, pinHash: String, nameRaw: String) {
        val key = accountKey(schoolKeyRaw, phoneRaw)
        credsPrefs.edit()
            .putString("${key}_hash", pinHash)
            .putString("${key}_name", nameRaw.trim())
            .putString("last_phone", TeacherProfile.normalizePhone(phoneRaw))
            .apply()
    }

    val submitLogin: () -> Unit = {
        scope.launch {
            errorMessage = null
            statusBanner = null
            val cleanId = normalizeSchoolId(schoolIdInput)
            val cleanPin = pinInput.trim()
            if (cleanId.length < 2) {
                errorMessage = if (isBangla) "সঠিক স্কুল আইডি দিন।" else "Enter a valid School ID."
                return@launch
            }
            if (PinSecurityHelper.canonicalPhoneDigits(phoneInput).length < 10) {
                errorMessage = if (isBangla) "সঠিক ১১ ডিজিটের মোবাইল নম্বর দিন।" else "Enter a valid registered mobile number."
                return@launch
            }
            if (activeTab == LoginTab.TEACHER) {
                if (cleanPin.isEmpty()) {
                    errorMessage = if (isBangla) {
                        "আপনার পাসওয়ার্ড বা গোপন পিন (PIN) লিখুন।"
                    } else {
                        "Enter your password or Secret PIN."
                    }
                    return@launch
                }
            } else if (cleanPin.length < 4) {
                errorMessage = if (isBangla) "৪ থেকে ৬ ডিজিটের গোপন পিন (PIN) লিখুন।" else "Enter your 4-to-6 digit Secret PIN."
                return@launch
            }

            val localLockState = AppPreferences.loadPinFailureState(context, cleanId, phoneInput)
            if (PinSecurityHelper.isLockoutActive(localLockState.lockedUntilMs)) {
                val waitText = PinSecurityHelper.formatLockoutRemaining(localLockState.lockedUntilMs, isBangla = isBangla)
                errorMessage = if (isBangla) {
                    "সুরক্ষার জন্য লগইন সাময়িকভাবে লক করা হয়েছে। $waitText পর চেষ্টা করুন।"
                } else {
                    "Too many failed attempts. Try again in $waitText."
                }
                return@launch
            }

            isBusy = true
            if (activeTab == LoginTab.TEACHER) {
                val localKey = accountKey(cleanId, phoneInput)
                val localHash = credsPrefs.getString("${localKey}_hash", "").orEmpty()
                val res = repository.signInTeacherWithPin(
                    rawSchoolId = cleanId,
                    rawPhone = phoneInput,
                    rawPin = cleanPin,
                    deviceId = deviceId,
                    legacyDevicePasswordHash = localHash
                )
                isBusy = false
                res.onSuccess { auth ->
                    val hash = PinSecurityHelper.hashPin(cleanPin)
                    saveDeviceCredentials(auth.schoolId, auth.normalizedPhone, hash, auth.teacherName)
                    AppPreferences.clearPinFailureState(context, auth.schoolId, auth.normalizedPhone)
                    AppPreferences.saveLocalSessionVersion(
                        context = context,
                        schoolId = auth.schoolId,
                        role = SessionRoles.TEACHER,
                        phone = auth.normalizedPhone,
                        version = auth.sessionVersion
                    )
                    AppPreferences.saveCachedRoleMetadata(
                        context = context,
                        schoolId = auth.schoolId,
                        phone = auth.normalizedPhone,
                        isAdmin = auth.isAdmin
                    )
                    onEnteredSchool(auth.schoolId, auth.teacherName, auth.normalizedPhone)
                }.onFailure { err ->
                    val isOfflineError = (err is FirebaseFirestoreException && err.code == FirebaseFirestoreException.Code.UNAVAILABLE) ||
                        (err.message?.contains("offline", ignoreCase = true) == true)
                    if (isOfflineError && localHash.isNotBlank() && TeacherProfile.verifyPassword(cleanPin, localHash)) {
                        val normPhone = TeacherProfile.normalizePhone(phoneInput)
                        AppPreferences.clearPinFailureState(context, cleanId, normPhone)
                        val localName = credsPrefs.getString("${localKey}_name", "").orEmpty()
                            .ifBlank { initialTeacherName.ifBlank { "শিক্ষক" } }
                        val cachedAdmin = AppPreferences.loadCachedIsAdmin(context, cleanId, normPhone)
                        AppPreferences.saveCachedRoleMetadata(
                            context = context,
                            schoolId = cleanId,
                            phone = normPhone,
                            isAdmin = cachedAdmin
                        )
                        onEnteredSchool(cleanId, localName, normPhone)
                    } else {
                        val msg = err.message.orEmpty()
                        if (msg.contains("ভুল পাসওয়ার্ড") || msg.contains("ভুল পিন") || msg.contains("Incorrect", ignoreCase = true)) {
                            AppPreferences.recordPinFailure(context, cleanId, phoneInput)
                        }
                        errorMessage = msg.ifBlank { if (isBangla) "লগইন সফল হয়নি।" else "Teacher sign-in failed." }
                    }
                }
            } else {
                val res = repository.signInGuardianWithPin(
                    rawSchoolId = cleanId,
                    rawPhone = phoneInput,
                    rawPin = cleanPin
                )
                isBusy = false
                res.onSuccess { auth ->
                    AppPreferences.clearPinFailureState(context, auth.schoolId, auth.normalizedPhone)
                    AppPreferences.saveLocalSessionVersion(
                        context = context,
                        schoolId = auth.schoolId,
                        role = SessionRoles.GUARDIAN,
                        phone = auth.normalizedPhone,
                        version = auth.sessionVersion
                    )
                    onEnteredGuardian(auth.schoolId, auth.normalizedPhone, auth.verifiedStudentIds)
                }.onFailure { err ->
                    val msg = err.message.orEmpty()
                    if (msg.contains("ভুল পিন") || msg.contains("Incorrect", ignoreCase = true)) {
                        AppPreferences.recordPinFailure(context, cleanId, phoneInput)
                    }
                    errorMessage = msg.ifBlank { if (isBangla) "অভিভাবক লগইন সফল হয়নি।" else "Guardian sign-in failed." }
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isWide = maxWidth >= 700.dp

            Image(
                painter = painterResource(id = R.drawable.img_simple_bg),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.32f),
                contentScale = ContentScale.Crop
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 960.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.appName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = isLiteMode,
                                onClick = onToggleLiteMode,
                                leadingIcon = {
                                    Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = {
                                    Text(if (isBangla) "লাইট" else "Lite")
                                },
                                modifier = Modifier.testTag("entry_lite_mode_toggle")
                            )
                            FilterChip(
                                selected = currentLang == AppLanguage.BN,
                                onClick = onToggleLanguage,
                                leadingIcon = {
                                    Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = {
                                    Text(if (currentLang == AppLanguage.EN) "EN / বাংলা" else "বাংলা / EN")
                                },
                                modifier = Modifier.testTag("entry_language_toggle")
                            )
                        }
                    }
                }

                item {
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            SchoolEntryHeroCard(
                                isBangla = isBangla,
                                modifier = Modifier.weight(0.95f)
                            )
                            DualTabPinLoginCard(
                                activeTab = activeTab,
                                onTabSelected = {
                                    activeTab = it
                                    errorMessage = null
                                    statusBanner = null
                                },
                                schoolIdInput = schoolIdInput,
                                onSchoolIdChange = { schoolIdInput = it.uppercase() },
                                recentSchools = recentSchools,
                                phoneInput = phoneInput,
                                onPhoneChange = { phoneInput = it },
                                pinInput = pinInput,
                                onPinChange = {
                                    pinInput = if (activeTab == LoginTab.TEACHER) it.take(64) else it.take(24)
                                },
                                pinVisible = pinVisible,
                                onTogglePinVisible = { pinVisible = !pinVisible },
                                isBusy = isBusy,
                                errorMessage = errorMessage,
                                statusBanner = statusBanner,
                                onSubmitLogin = submitLogin,
                                onOpenRequestAccount = { showRequestAccountDialog = true },
                                onOpenForgotPin = { showForgotPinDialog = true },
                                onOpenCreateSchool = { showCreateSchoolDialog = true },
                                isBangla = isBangla,
                                modifier = Modifier.weight(1.25f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            SchoolEntryHeroCard(
                                isBangla = isBangla,
                                modifier = Modifier.fillMaxWidth()
                            )
                            DualTabPinLoginCard(
                                activeTab = activeTab,
                                onTabSelected = {
                                    activeTab = it
                                    errorMessage = null
                                    statusBanner = null
                                },
                                schoolIdInput = schoolIdInput,
                                onSchoolIdChange = { schoolIdInput = it.uppercase() },
                                recentSchools = recentSchools,
                                phoneInput = phoneInput,
                                onPhoneChange = { phoneInput = it },
                                pinInput = pinInput,
                                onPinChange = {
                                    pinInput = if (activeTab == LoginTab.TEACHER) it.take(64) else it.take(24)
                                },
                                pinVisible = pinVisible,
                                onTogglePinVisible = { pinVisible = !pinVisible },
                                isBusy = isBusy,
                                errorMessage = errorMessage,
                                statusBanner = statusBanner,
                                onSubmitLogin = submitLogin,
                                onOpenRequestAccount = { showRequestAccountDialog = true },
                                onOpenForgotPin = { showForgotPinDialog = true },
                                onOpenCreateSchool = { showCreateSchoolDialog = true },
                                isBangla = isBangla,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRequestAccountDialog) {
        RequestNewPinAccountDialog(
            initialRole = activeTab.roleKey,
            initialSchoolId = schoolIdInput,
            initialName = initialTeacherName,
            initialPhone = phoneInput,
            repository = repository,
            isBangla = isBangla,
            onDismiss = { showRequestAccountDialog = false },
            onSubmitted = { submittedRecord ->
                showRequestAccountDialog = false
                errorMessage = null
                phoneInput = submittedRecord.phoneNumber
                activeTab = if (submittedRecord.normalizedRole() == PinAccountRoles.GUARDIAN) {
                    LoginTab.GUARDIAN
                } else {
                    LoginTab.TEACHER
                }
                statusBanner = if (isBangla) {
                    "আপনার অ্যাকাউন্ট আবেদন (${submittedRecord.fullName}) স্কুল অ্যাডমিনের কাছে পাঠানো হয়েছে। অনুমোদনের পর স্কুল অ্যাডমিনের কাছ থেকে আপনার লগইন পিন (PIN) সংগ্রহ করুন।"
                } else {
                    "Account request submitted for ${submittedRecord.fullName}. Once approved, please collect your Login PIN from the School Admin."
                }
            }
        )
    }

    if (showForgotPinDialog) {
        ForgotPinRequestDialog(
            initialRoleHint = activeTab.roleKey,
            initialSchoolId = schoolIdInput,
            initialPhone = phoneInput,
            repository = repository,
            isBangla = isBangla,
            onDismiss = { showForgotPinDialog = false },
            onSubmitted = { submittedRecord ->
                showForgotPinDialog = false
                errorMessage = null
                phoneInput = submittedRecord.phoneNumber
                statusBanner = if (isBangla) {
                    "পিন রিসেট অনুরোধ পাঠানো হয়েছে। অনুগ্রহ করে স্কুল অ্যাডমিনের সাথে যোগাযোগ করে নতুন পিন সংগ্রহ করুন।"
                } else {
                    "পিন রিসেট অনুরোধ পাঠানো হয়েছে। অনুগ্রহ করে স্কুল অ্যাডমিনের সাথে যোগাযোগ করে নতুন পিন সংগ্রহ করুন। (PIN reset request sent — contact your School Admin for a new PIN.)"
                }
            }
        )
    }

    if (showCreateSchoolDialog) {
        CreateSchoolAdminDialog(
            deviceId = deviceId,
            initialAdminName = initialTeacherName,
            initialPhone = phoneInput,
            repository = repository,
            isBangla = isBangla,
            onDismiss = { showCreateSchoolDialog = false },
            onCreatedSchool = { createdId, adminName, adminPhone, pin ->
                val pinHash = PinSecurityHelper.hashPin(pin)
                saveDeviceCredentials(createdId, adminPhone, pinHash, adminName)
                AppPreferences.clearPinFailureState(context, createdId, adminPhone)
                AppPreferences.saveLocalSessionVersion(context, createdId, SessionRoles.TEACHER, adminPhone, 1L)
                AppPreferences.saveCachedRoleMetadata(
                    context = context,
                    schoolId = createdId,
                    phone = adminPhone,
                    isAdmin = true
                )
                showCreateSchoolDialog = false
                onEnteredSchool(createdId, adminName, adminPhone)
            }
        )
    }
}

@Composable
private fun SchoolEntryHeroCard(
    isBangla: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
                .clip(RoundedCornerShape(24.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_school_banner),
                contentDescription = "My School banner",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_icon_foreground),
                    contentDescription = "My School icon",
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Crop
                )
                Column {
                    Text(
                        text = if (isBangla) "শিক্ষক খাতা • My School" else "My School",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = if (isBangla) {
                            "ব্যাংক-স্টাইল অ্যাডমিন পিন সুরক্ষিত স্কুল রেজিস্টার"
                        } else {
                            "Admin-Issued PIN Protected School Register"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE0F2E9)
                    )
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.62f)
            ),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = if (isBangla) {
                            "নিরাপদ পিন (PIN) লগইন ব্যবস্থা"
                        } else {
                            "Bank-Style Admin-Issued PIN Access"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = if (isBangla) {
                        "• শিক্ষকরা পূর্বের পাসওয়ার্ড অথবা অ্যাডমিনের দেওয়া পিন (PIN) দিয়ে প্রবেশ করতে পারবেন; অভিভাবকরা ৪–৬ ডিজিটের পিন ব্যবহার করবেন।\n" +
                            "• নতুন অ্যাকাউন্ট বা পিন ভুলে গেলে আবেদন করুন—অনুমোদনের পর স্কুল অ্যাডমিন আপনাকে পিন দেবেন।\n" +
                            "• কোনো ওটিপি (OTP) বা ইমেইল লাগবে না।"
                    } else {
                        "• Teachers can sign in with their saved Password or Admin-issued PIN; Guardians use their 4-to-6 digit Secret PIN.\n" +
                            "• New users submit an approval request and receive their PIN directly from the School Admin.\n" +
                            "• No on-screen OTP or email verification required."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

@Composable
private fun DualTabPinLoginCard(
    activeTab: LoginTab,
    onTabSelected: (LoginTab) -> Unit,
    schoolIdInput: String,
    onSchoolIdChange: (String) -> Unit,
    recentSchools: List<String>,
    phoneInput: String,
    onPhoneChange: (String) -> Unit,
    pinInput: String,
    onPinChange: (String) -> Unit,
    pinVisible: Boolean,
    onTogglePinVisible: () -> Unit,
    isBusy: Boolean,
    errorMessage: String?,
    statusBanner: String?,
    onSubmitLogin: () -> Unit,
    onOpenRequestAccount: () -> Unit,
    onOpenForgotPin: () -> Unit,
    onOpenCreateSchool: () -> Unit,
    isBangla: Boolean,
    modifier: Modifier = Modifier
) {
    val pickContactPhone = rememberContactPhonePicker { picked ->
        onPhoneChange(picked)
    }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                LoginTab.entries.forEachIndexed { idx, tab ->
                    SegmentedButton(
                        selected = activeTab == tab,
                        onClick = { onTabSelected(tab) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = idx,
                            count = LoginTab.entries.size
                        ),
                        icon = {
                            Icon(
                                imageVector = when (tab) {
                                    LoginTab.TEACHER -> Icons.Rounded.Groups
                                    LoginTab.GUARDIAN -> Icons.Rounded.FamilyRestroom
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("entry_mode_${tab.name.lowercase()}")
                    ) {
                        Text(
                            text = tab.display(isBangla),
                            maxLines = 1
                        )
                    }
                }
            }

            OutlinedTextField(
                value = schoolIdInput,
                onValueChange = onSchoolIdChange,
                label = { Text(if (isBangla) "স্কুল আইডি (School ID)" else "School ID") },
                placeholder = { Text("139783") },
                leadingIcon = { Icon(Icons.Rounded.School, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("entry_join_school_id_input")
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = { onSchoolIdChange("139783") },
                    label = { Text("Official: 139783", fontFamily = JetBrainsMonoFontFamily) }
                )
                recentSchools.filter { it != "139783" }.forEach { code ->
                    AssistChip(
                        onClick = { onSchoolIdChange(code) },
                        label = {
                            Text(
                                text = code,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                    )
                }
            }

            OutlinedTextField(
                value = phoneInput,
                onValueChange = onPhoneChange,
                label = {
                    Text(
                        if (isBangla) "নিবন্ধিত মোবাইল নম্বর (Mobile Number)" else "Registered Mobile Number"
                    )
                },
                placeholder = { Text("01829326100") },
                leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = pickContactPhone,
                        modifier = Modifier.testTag("entry_pick_contact_phone")
                    ) {
                        Icon(
                            Icons.Rounded.Contacts,
                            contentDescription = LocalAppStrings.current.pickFromContacts
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("entry_phone_input")
            )

            OutlinedTextField(
                value = pinInput,
                onValueChange = onPinChange,
                label = {
                    Text(
                        if (activeTab == LoginTab.TEACHER) {
                            if (isBangla) "পাসওয়ার্ড বা গোপন পিন (Password / PIN)" else "Password or Secret PIN"
                        } else {
                            if (isBangla) "গোপন পিন (৪–৬ ডিজিট PIN)" else "Secret PIN (4-6 digits)"
                        }
                    )
                },
                placeholder = { Text(if (activeTab == LoginTab.TEACHER) "••••••" else "••••") },
                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = onTogglePinVisible,
                        modifier = Modifier.testTag("entry_toggle_pin_visibility")
                    ) {
                        Icon(
                            imageVector = if (pinVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (pinVisible) "Hide Password or PIN" else "Show Password or PIN"
                        )
                    }
                },
                visualTransformation = if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (activeTab == LoginTab.TEACHER) KeyboardType.Password else KeyboardType.NumberPassword
                ),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("entry_pin_input")
            )

            if (!statusBanner.isNullOrBlank() && errorMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusBanner,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            val canSubmit = !isBusy &&
                normalizeSchoolId(schoolIdInput).length >= 2 &&
                PinSecurityHelper.canonicalPhoneDigits(phoneInput).length >= 10 &&
                if (activeTab == LoginTab.TEACHER) pinInput.trim().isNotEmpty() else pinInput.trim().length >= 4

            Button(
                onClick = onSubmitLogin,
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("entry_submit_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBangla) "যাচাই হচ্ছে…" else "Signing in…")
                } else {
                    Text(
                        text = when (activeTab) {
                            LoginTab.TEACHER -> if (isBangla) "শিক্ষক হিসেবে প্রবেশ করুন" else "Sign In as Teacher"
                            LoginTab.GUARDIAN -> if (isBangla) "অভিভাবক পোর্টালে প্রবেশ করুন" else "Sign In to Guardian Portal"
                        }
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TextButton(
                    onClick = onOpenRequestAccount,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("entry_request_account_button")
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isBangla) {
                            "নতুন অ্যাকাউন্টের জন্য আবেদন করুন (Request New Account)"
                        } else {
                            "Request New Account"
                        }
                    )
                }

                TextButton(
                    onClick = onOpenForgotPin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("entry_forgot_pin_button")
                ) {
                    Icon(Icons.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isBangla) {
                            "পিন ভুলে গেছেন? (Forgot PIN?)"
                        } else {
                            "Forgot PIN?"
                        }
                    )
                }
            }

            HorizontalDivider()

            OutlinedButton(
                onClick = onOpenCreateSchool,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("entry_open_create_school_button")
            ) {
                Icon(Icons.Rounded.AddBusiness, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (isBangla) "নতুন স্কুল খুলুন (Create New School)" else "Create New School"
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RequestNewPinAccountDialog(
    initialRole: String,
    initialSchoolId: String,
    initialName: String,
    initialPhone: String,
    repository: SchoolRepository,
    isBangla: Boolean,
    onDismiss: () -> Unit,
    onSubmitted: (com.example.data.model.PinAccountRecord) -> Unit
) {
    val scope = rememberCoroutineScope()
    var role by remember { mutableStateOf(PinAccountRoles.normalize(initialRole)) }
    var schoolId by remember { mutableStateOf(initialSchoolId.ifBlank { "139783" }) }
    var fullName by remember { mutableStateOf(initialName) }
    var phone by remember { mutableStateOf(initialPhone) }
    var childClass by remember { mutableStateOf(ClassLevels.ALL.first()) }
    var childRoll by remember { mutableStateOf("") }
    var classDropdownExpanded by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val pickContactPhone = rememberContactPhonePicker { picked -> phone = picked }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        icon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null) },
        title = {
            Text(
                if (isBangla) "নতুন অ্যাকাউন্ট আবেদন" else "Request New Account"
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
                    listOf(
                        PinAccountRoles.TEACHER to (if (isBangla) "শিক্ষক" else "Teacher"),
                        PinAccountRoles.GUARDIAN to (if (isBangla) "অভিভাবক" else "Guardian")
                    ).forEachIndexed { idx, (rKey, label) ->
                        SegmentedButton(
                            selected = role == rKey,
                            onClick = {
                                role = rKey
                                localError = null
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                            modifier = Modifier.testTag("request_role_${rKey.lowercase()}")
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }

                OutlinedTextField(
                    value = schoolId,
                    onValueChange = { schoolId = it.uppercase() },
                    label = { Text(if (isBangla) "স্কুল আইডি (School ID)" else "School ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text(if (isBangla) "পূর্ণ নাম (Full Name)" else "Full Name") },
                    placeholder = { Text(if (isBangla) "যেমন: মো. রফিকুল ইসলাম" else "e.g. Md. Rafiqul Islam") },
                    leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("request_full_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(if (isBangla) "মোবাইল নম্বর (Mobile Number)" else "Mobile Number") },
                    placeholder = { Text("01829326100") },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = pickContactPhone) {
                            Icon(Icons.Rounded.Contacts, contentDescription = LocalAppStrings.current.pickFromContacts)
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("request_phone_input")
                )

                if (role == PinAccountRoles.GUARDIAN) {
                    ExposedDropdownMenuBox(
                        expanded = classDropdownExpanded,
                        onExpandedChange = { classDropdownExpanded = !classDropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = childClass,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(if (isBangla) "শিক্ষার্থীর শ্রেণি (Class)" else "Child's Class") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = classDropdownExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .testTag("request_child_class_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = classDropdownExpanded,
                            onDismissRequest = { classDropdownExpanded = false }
                        ) {
                            ClassLevels.ALL.forEach { cls ->
                                DropdownMenuItem(
                                    text = { Text(cls) },
                                    onClick = {
                                        childClass = cls
                                        classDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = childRoll,
                        onValueChange = { childRoll = it },
                        label = { Text(if (isBangla) "শিক্ষার্থীর রোল নম্বর (Roll)" else "Child's Roll Number") },
                        placeholder = { Text("01") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("request_child_roll_input")
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isBangla) {
                            "নিরাপত্তা নিয়ম: আবেদনকারী নিজে পিন সেট করতে পারবেন না। স্কুল অ্যাডমিন যাচাই করে অনুমোদন দিলে আপনার ৪–৬ ডিজিটের গোপন পিন প্রদান করবেন।"
                        } else {
                            "Bank-Style Security: You do not choose a PIN here. Once School Admin verifies and approves your request, they will issue your secret login PIN."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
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
            Button(
                enabled = !isSaving,
                onClick = {
                    scope.launch {
                        localError = null
                        isSaving = true
                        val res = repository.submitNewPinAccountRequest(
                            rawSchoolId = schoolId,
                            role = role,
                            fullName = fullName,
                            rawPhone = phone,
                            childClass = childClass,
                            childRoll = childRoll
                        )
                        isSaving = false
                        res.onSuccess { record ->
                            onSubmitted(record)
                        }.onFailure { err ->
                            localError = err.message ?: "Request could not be submitted."
                        }
                    }
                },
                modifier = Modifier.testTag("request_submit_button")
            ) {
                Text(
                    if (isSaving) (if (isBangla) "পাঠানো হচ্ছে…" else "Sending…")
                    else (if (isBangla) "আবেদন পাঠান" else "Submit Request")
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text(if (isBangla) "বাতিল" else "Cancel")
            }
        }
    )
}

@Composable
private fun ForgotPinRequestDialog(
    initialRoleHint: String,
    initialSchoolId: String,
    initialPhone: String,
    repository: SchoolRepository,
    isBangla: Boolean,
    onDismiss: () -> Unit,
    onSubmitted: (com.example.data.model.PinAccountRecord) -> Unit
) {
    val scope = rememberCoroutineScope()
    var roleHint by remember { mutableStateOf(PinAccountRoles.normalize(initialRoleHint)) }
    var schoolId by remember { mutableStateOf(initialSchoolId.ifBlank { "139783" }) }
    var phone by remember { mutableStateOf(initialPhone) }
    var isSaving by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        icon = { Icon(Icons.Rounded.Pin, contentDescription = null) },
        title = {
            Text(if (isBangla) "পিন রিসেট অনুরোধ" else "Forgot PIN Request")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        PinAccountRoles.TEACHER to (if (isBangla) "শিক্ষক" else "Teacher"),
                        PinAccountRoles.GUARDIAN to (if (isBangla) "অভিভাবক" else "Guardian")
                    ).forEachIndexed { idx, (rKey, label) ->
                        SegmentedButton(
                            selected = roleHint == rKey,
                            onClick = { roleHint = rKey },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2)
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }

                OutlinedTextField(
                    value = schoolId,
                    onValueChange = { schoolId = it.uppercase() },
                    label = { Text(if (isBangla) "স্কুল আইডি (School ID)" else "School ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(if (isBangla) "নিবন্ধিত মোবাইল নম্বর" else "Registered Mobile Number") },
                    placeholder = { Text("01829326100") },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("forgot_pin_phone_input")
                )

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isBangla) {
                            "নিরাপত্তার স্বার্থে ব্যবহারকারী নিজে পিন পরিবর্তন করতে পারবেন না। আপনার অনুরোধ স্কুল অ্যাডমিনের অনুমোদন তালিকায় যাবে।"
                        } else {
                            "For security, PINs cannot be self-reset without Admin approval. Your request will appear in the School Admin's queue."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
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
            Button(
                enabled = !isSaving,
                onClick = {
                    scope.launch {
                        localError = null
                        isSaving = true
                        val res = repository.submitForgotPinRequest(
                            rawSchoolId = schoolId,
                            roleHint = roleHint,
                            rawPhone = phone
                        )
                        isSaving = false
                        res.onSuccess { record ->
                            onSubmitted(record)
                        }.onFailure { err ->
                            localError = err.message ?: "Could not submit PIN reset request."
                        }
                    }
                },
                modifier = Modifier.testTag("forgot_pin_submit_button")
            ) {
                Text(
                    if (isSaving) (if (isBangla) "পাঠানো হচ্ছে…" else "Sending…")
                    else (if (isBangla) "রিসেট অনুরোধ পাঠান" else "Request PIN Reset")
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text(if (isBangla) "বাতিল" else "Cancel")
            }
        }
    )
}

@Composable
private fun CreateSchoolAdminDialog(
    deviceId: String,
    initialAdminName: String,
    initialPhone: String,
    repository: SchoolRepository,
    isBangla: Boolean,
    onDismiss: () -> Unit,
    onCreatedSchool: (schoolId: String, adminName: String, adminPhone: String, pin: String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var createSchoolId by remember { mutableStateOf(generateUniqueSchoolNumber()) }
    var schoolName by remember { mutableStateOf("") }
    var emisCode by remember { mutableStateOf("") }
    var upazilaDistrict by remember { mutableStateOf("") }
    var adminName by remember { mutableStateOf(initialAdminName) }
    var adminPhone by remember { mutableStateOf(initialPhone) }
    var adminPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        icon = { Icon(Icons.Rounded.AddBusiness, contentDescription = null) },
        title = { Text(if (isBangla) "নতুন স্কুল খুলুন (অ্যাডমিন)" else "Create New School (Admin)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = createSchoolId,
                    onValueChange = { createSchoolId = it.uppercase() },
                    label = { Text("Unique School ID") },
                    trailingIcon = {
                        IconButton(onClick = { createSchoolId = generateUniqueSchoolNumber() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Generate School ID")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = schoolName,
                    onValueChange = { schoolName = it },
                    label = { Text(if (isBangla) "স্কুলের নাম" else "School Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = emisCode,
                        onValueChange = { emisCode = it },
                        label = { Text("EMIS Code") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = upazilaDistrict,
                        onValueChange = { upazilaDistrict = it },
                        label = { Text("Upazila / District") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                }
                OutlinedTextField(
                    value = adminName,
                    onValueChange = { adminName = it },
                    label = { Text(if (isBangla) "প্রধান শিক্ষক / অ্যাডমিনের নাম" else "Head Teacher / Admin Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = adminPhone,
                    onValueChange = { adminPhone = it },
                    label = { Text(if (isBangla) "অ্যাডমিন মোবাইল নম্বর" else "Admin Mobile Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = adminPin,
                    onValueChange = { adminPin = it.filter { ch -> ch.isDigit() }.take(6) },
                    label = { Text(if (isBangla) "অ্যাডমিন গোপন পিন (৪–৬ ডিজিট)" else "Admin Secret PIN (4-6 digits)") },
                    trailingIcon = {
                        IconButton(onClick = { showPin = !showPin }) {
                            Icon(
                                imageVector = if (showPin) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPin) "Hide PIN" else "Show PIN"
                            )
                        }
                    },
                    visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { confirmPin = it.filter { ch -> ch.isDigit() }.take(6) },
                    label = { Text(if (isBangla) "পিন নিশ্চিত করুন" else "Confirm PIN") },
                    visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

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
            Button(
                enabled = !isSaving,
                onClick = {
                    val cleanId = normalizeSchoolId(createSchoolId)
                    val cleanName = adminName.trim()
                    val normPhone = TeacherProfile.normalizePhone(adminPhone)
                    when {
                        cleanId.length < 2 -> localError = "Enter a valid School ID."
                        schoolName.trim().isBlank() -> localError = "Enter School Name."
                        cleanName.isBlank() -> localError = "Enter Admin Name."
                        PinSecurityHelper.canonicalPhoneDigits(normPhone).length < 10 ->
                            localError = "Enter a valid 11-digit mobile number."
                        !PinSecurityHelper.isValidPin(adminPin) ->
                            localError = "Admin PIN must be 4 to 6 numeric digits."
                        adminPin != confirmPin ->
                            localError = "PIN and Confirm PIN do not match."
                        else -> {
                            scope.launch {
                                localError = null
                                isSaving = true
                                val res = repository.createSchoolWorkspace(
                                    rawSchoolId = cleanId,
                                    schoolName = schoolName,
                                    emisCode = emisCode,
                                    upazilaDistrict = upazilaDistrict,
                                    teacherName = cleanName,
                                    deviceId = deviceId,
                                    phoneNumber = normPhone,
                                    passwordHash = PinSecurityHelper.hashPin(adminPin)
                                )
                                isSaving = false
                                res.onSuccess { createdId ->
                                    onCreatedSchool(createdId, cleanName, normPhone, adminPin)
                                }.onFailure { err ->
                                    localError = err.message ?: "Could not create school."
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("create_school_submit_button")
            ) {
                Text(if (isSaving) "Creating…" else (if (isBangla) "স্কুল তৈরি করুন" else "Create School"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text(if (isBangla) "বাতিল" else "Cancel")
            }
        }
    )
}