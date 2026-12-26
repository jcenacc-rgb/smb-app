package com.example.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AcademicYearArchivePolicy
import com.example.data.model.AuditActionTypes
import com.example.data.model.AuditLogEntry
import com.example.data.model.ClassLevels
import com.example.data.model.DpeHolidayEntry
import com.example.data.model.ExamTermConfig
import com.example.data.model.GuardianAccountMember
import com.example.data.model.HolidayCalendarEvaluator
import com.example.data.model.MessagingPlatforms
import com.example.data.model.PinAccountRecord
import com.example.data.model.PinAccountRoles
import com.example.data.model.PinRequestTypes
import com.example.data.model.PinSecurityHelper
import com.example.data.model.SchoolTeacherMember
import com.example.data.model.SchoolWorkspace
import com.example.data.model.StudentRecord
import com.example.data.model.TeacherApprovalStatuses
import com.example.data.model.TeacherRoles
import com.example.data.model.YearArchiveEvaluation
import com.example.data.model.YearEditLockStatus
import com.example.messaging.ContactsAndGroupHelper
import com.example.messaging.ParentMessagingHelper
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.LocalPhotoStore
import com.example.util.rememberCameraOrGalleryPhotoPicker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class VaultRoleFilter {
    ALL,
    TEACHERS,
    GUARDIANS
}

@Composable
fun IssuePinModalDialog(
    applicantName: String,
    role: String,
    phoneNumber: String,
    requestType: String,
    isResetOrChange: Boolean,
    childSummary: String = "",
    isSaving: Boolean,
    isBn: Boolean,
    onConfirmPin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pinDraft by remember { mutableStateOf("") }
    var pinVisible by remember { mutableStateOf(true) }
    val isGuardian = PinAccountRoles.normalize(role) == PinAccountRoles.GUARDIAN
    val isPinValid = PinSecurityHelper.isValidPin(pinDraft)

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Rounded.Key,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = when {
                    isResetOrChange -> if (isBn) "নতুন পিন সেট / রিসেট করুন" else "Issue New / Reset PIN"
                    else -> if (isBn) "অনুমোদন ও পিন ইস্যু করুন" else "Approve & Issue PIN"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = applicantName.ifBlank { if (isGuardian) "Guardian" else "Teacher" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = if (isGuardian) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (isGuardian) (if (isBn) "অভিভাবক" else "Guardian") else (if (isBn) "শিক্ষক" else "Teacher"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = phoneNumber,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (isGuardian && childSummary.isNotBlank()) {
                            Text(
                                text = childSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = when (PinRequestTypes.normalize(requestType)) {
                                PinRequestTypes.PIN_RESET -> if (isBn) "ধরন: পিন রিসেট অনুরোধ" else "Type: PIN Reset Request"
                                PinRequestTypes.ADMIN_ISSUED -> if (isBn) "ধরন: অ্যাডমিন পিন পরিবর্তন" else "Type: Admin PIN Update"
                                else -> if (isBn) "ধরন: নতুন অ্যাকাউন্ট আবেদন" else "Type: New Account Request"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

                OutlinedTextField(
                    value = pinDraft,
                    onValueChange = { raw ->
                        pinDraft = raw.filter { it.isDigit() }.take(6)
                    },
                    label = {
                        Text(if (isBn) "৪ থেকে ৬ সংখ্যার গোপন পিন" else "Secret PIN (4-6 digits)")
                    },
                    placeholder = { Text("e.g. 4829") },
                    singleLine = true,
                    visualTransformation = if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    trailingIcon = {
                        IconButton(
                            onClick = { pinVisible = !pinVisible },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (pinVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (pinVisible) "Hide PIN" else "Show PIN"
                            )
                        }
                    },
                    supportingText = {
                        Text(
                            if (pinDraft.isNotEmpty() && !isPinValid) {
                                if (isBn) "কমপক্ষে ৪ থেকে সর্বোচ্চ ৬ ডিজিটের সংখ্যা দিন" else "Enter 4 to 6 numeric digits"
                            } else {
                                if (isBn) "অটো জেনারেট অথবা নিজে ৪–৬ ডিজিটের পিন লিখুন" else "Auto-generate or enter a 4–6 digit secret PIN"
                            }
                        )
                    },
                    isError = pinDraft.isNotEmpty() && !isPinValid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_issue_pin_input")
                )

                FilledTonalButton(
                    onClick = {
                        pinDraft = PinSecurityHelper.generateRandom4DigitPin()
                        pinVisible = true
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_auto_generate_pin_button")
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "স্বয়ংক্রিয় ৪-ডিজিট পিন তৈরি করুন" else "Auto-Generate 4-Digit PIN")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmPin(pinDraft.trim()) },
                enabled = !isSaving && isPinValid,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("admin_confirm_issue_pin_button")
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isBn) "নিশ্চিত ও সক্রিয় করুন" else "Confirm & Activate")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving
            ) {
                Text(if (isBn) "বাতিল" else "Cancel")
            }
        }
    )
}

@Composable
internal fun AdminPeopleApprovalsPanel(
    pendingTeachers: List<SchoolTeacherMember>,
    guardianAccounts: List<GuardianAccountMember>,
    pinAccounts: List<PinAccountRecord> = emptyList(),
    workspaceTeachers: List<SchoolTeacherMember> = emptyList(),
    schoolId: String = "",
    adminDeviceId: String = "",
    schoolName: String = "",
    schoolCode: String = "",
    isSaving: Boolean,
    isBn: Boolean,
    onApproveTeacher: (SchoolTeacherMember) -> Unit,
    onRejectTeacher: (SchoolTeacherMember) -> Unit,
    onApproveGuardian: (GuardianAccountMember) -> Unit,
    onRejectGuardian: (GuardianAccountMember) -> Unit,
    onDeleteGuardian: (GuardianAccountMember) -> Unit,
    onApprovePinAccount: (PinAccountRecord, String) -> Unit = { _, _ -> },
    onRejectPinAccount: (PinAccountRecord) -> Unit = {},
    onDeletePinAccount: (PinAccountRecord) -> Unit = {},
    hasAdminPasswordSet: Boolean = false,
    onVerifyAdminPassword: ((String) -> Boolean)? = null,
    onForceLogoutPinAccount: (PinAccountRecord) -> Unit = {},
    onAddTeacherWithPin: (
        fullName: String,
        designation: String,
        phoneNumber: String,
        assignedClassOrSubject: String,
        photoBytes: ByteArray?,
        plainPin: String,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, done -> done() },
    onDeleteTeacherWithVerify: (
        adminPasswordOrPin: String,
        targetMember: SchoolTeacherMember,
        onDone: () -> Unit
    ) -> Unit = { _, _, done -> done() }
) {
    val context = LocalContext.current
    var issuingPinTarget by remember { mutableStateOf<Pair<PinAccountRecord, Boolean>?>(null) }
    var vaultExpanded by remember { mutableStateOf(false) }
    var vaultUnlocked by remember { mutableStateOf(false) }
    var showVaultUnlockDialog by remember { mutableStateOf(false) }
    var vaultUnlockInput by remember { mutableStateOf("") }
    var vaultUnlockError by remember { mutableStateOf<String?>(null) }
    var vaultSearch by remember { mutableStateOf("") }
    var vaultRoleFilter by remember { mutableStateOf(VaultRoleFilter.ALL) }
    var revealedDocIds by remember { mutableStateOf(setOf<String>()) }

    var showAddTeacherDialog by remember { mutableStateOf(false) }
    var newTeacherName by remember { mutableStateOf("") }
    var newTeacherDesignation by remember { mutableStateOf("Assistant Teacher") }
    var newTeacherPhone by remember { mutableStateOf("") }
    var newTeacherAssigned by remember { mutableStateOf("") }
    var newTeacherPin by remember { mutableStateOf("") }
    var newTeacherPhotoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var deleteTeacherTarget by remember { mutableStateOf<SchoolTeacherMember?>(null) }
    var deleteVerifyInput by remember { mutableStateOf("") }
    var deleteVerifyError by remember { mutableStateOf<String?>(null) }

    val addTeacherPhotoPicker = rememberCameraOrGalleryPhotoPicker(
        onPhotoBase64 = { b64 ->
            val decoded = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()
            if (decoded != null && decoded.isNotEmpty()) {
                newTeacherPhotoBytes = decoded
            }
        }
    )

    DisposableEffect(Unit) {
        onDispose {
            vaultUnlocked = false
            revealedDocIds = emptySet()
        }
    }

    val pinPendingAccounts = remember(pinAccounts) {
        pinAccounts.filter { !it.isPrimaryAdmin && it.normalizedStatus() == TeacherApprovalStatuses.PENDING }
    }
    val pinApprovedAccounts = remember(pinAccounts) {
        pinAccounts.filter { it.normalizedStatus() == TeacherApprovalStatuses.APPROVED }
    }
    val pinRejectedAccounts = remember(pinAccounts) {
        pinAccounts.filter { !it.isPrimaryAdmin && it.normalizedStatus() == TeacherApprovalStatuses.REJECTED }
    }

    val pendingPinPhoneDigits = remember(pinPendingAccounts) {
        pinPendingAccounts.map {
            PinSecurityHelper.canonicalPhoneDigits(it.phoneNumber.ifBlank { it.normalizedDigits })
        }.filter { it.length >= 10 }.toSet()
    }
    val allPinPhoneDigits = remember(pinAccounts) {
        pinAccounts.map {
            PinSecurityHelper.canonicalPhoneDigits(it.phoneNumber.ifBlank { it.normalizedDigits })
        }.filter { it.length >= 10 }.toSet()
    }

    val legacyPendingTeachers = remember(pendingTeachers, pendingPinPhoneDigits) {
        pendingTeachers.filter { member ->
            val d = PinSecurityHelper.canonicalPhoneDigits(member.phoneNumber)
            d.isBlank() || d !in pendingPinPhoneDigits
        }
    }
    val legacyGuardians = remember(guardianAccounts, allPinPhoneDigits) {
        guardianAccounts.filter { acc ->
            val d = PinSecurityHelper.canonicalPhoneDigits(acc.phoneNumber)
            d.isBlank() || d !in allPinPhoneDigits
        }
    }

    val filteredVaultAccounts = remember(pinApprovedAccounts, vaultSearch, vaultRoleFilter) {
        val q = vaultSearch.trim().lowercase(Locale.ROOT)
        pinApprovedAccounts.filter { rec ->
            val roleOk = when (vaultRoleFilter) {
                VaultRoleFilter.ALL -> true
                VaultRoleFilter.TEACHERS -> rec.normalizedRole() == PinAccountRoles.TEACHER
                VaultRoleFilter.GUARDIANS -> rec.normalizedRole() == PinAccountRoles.GUARDIAN
            }
            val queryOk = q.isBlank() ||
                rec.fullName.lowercase(Locale.ROOT).contains(q) ||
                rec.phoneNumber.lowercase(Locale.ROOT).contains(q) ||
                rec.normalizedDigits.contains(q) ||
                rec.childClass.lowercase(Locale.ROOT).contains(q) ||
                rec.childRoll.lowercase(Locale.ROOT).contains(q) ||
                rec.childPreview.lowercase(Locale.ROOT).contains(q)
            roleOk && queryOk
        }.sortedWith(
            compareByDescending<PinAccountRecord> { it.isPrimaryAdmin }
                .thenBy { it.normalizedRole() }
                .thenBy { it.fullName.lowercase(Locale.ROOT) }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Section 0: Admin Teacher Profile Manager (Add + Photo + PIN / Verified Delete)
        val approvedTeachers = remember(workspaceTeachers) {
            workspaceTeachers.filter { it.normalizedApprovalStatus() == TeacherApprovalStatuses.APPROVED }
        }
        AdminHubSubSectionHeader(
            icon = Icons.Rounded.Groups,
            title = if (isBn) "শিক্ষক প্রোফাইল ম্যানেজার (${approvedTeachers.size})" else "Teacher Profile Manager (${approvedTeachers.size})"
        )
        FilledTonalButton(
            onClick = {
                newTeacherName = ""
                newTeacherDesignation = if (isBn) "সহকারী শিক্ষক" else "Assistant Teacher"
                newTeacherPhone = ""
                newTeacherAssigned = ""
                newTeacherPin = PinSecurityHelper.generateRandom4DigitPin()
                newTeacherPhotoBytes = null
                showAddTeacherDialog = true
            },
            enabled = !isSaving,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("admin_add_teacher_with_pin_button")
        ) {
            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (isBn) "নতুন শিক্ষক যোগ করুন ও পিন দিন" else "Add Teacher + Photo & PIN")
        }
        if (approvedTeachers.isNotEmpty()) {
            approvedTeachers.forEach { member ->
                val isPrimary = member.role == TeacherRoles.ADMIN ||
                    (adminDeviceId.isNotBlank() && member.deviceId == adminDeviceId)
                var avatarBmp by remember(member.stablePhotoKey(), member.photoDriveUrl, member.photoBase64) {
                    mutableStateOf<ImageBitmap?>(null)
                }
                LaunchedEffect(member.stablePhotoKey(), member.photoDriveUrl, member.photoBase64, schoolId) {
                    if (schoolId.isNotBlank()) {
                        avatarBmp = LocalPhotoStore.ensureTeacherPhotoBitmapAsync(context, schoolId, member, maxDimPx = 128)
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(40.dp)
                        ) {
                            if (avatarBmp != null) {
                                Image(
                                    bitmap = avatarBmp!!,
                                    contentDescription = member.effectiveDisplayName(),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = member.effectiveDisplayName().take(1).uppercase(Locale.ROOT),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = member.effectiveDisplayName(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = listOfNotNull(
                                    member.designation.takeIf { it.isNotBlank() },
                                    member.classTeacherOf.takeIf { it.isNotBlank() },
                                    member.phoneNumber.takeIf { it.isNotBlank() }
                                ).joinToString(" • ").ifBlank { if (isBn) "শিক্ষক" else "Teacher" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isPrimary) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (isBn) "প্রধান অ্যাডমিন" else "Primary Admin",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    deleteVerifyInput = ""
                                    deleteVerifyError = null
                                    deleteTeacherTarget = member
                                },
                                enabled = !isSaving,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("admin_delete_teacher_${member.stablePhotoKey()}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = if (isBn) "শিক্ষক মুছুন" else "Delete Teacher",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        // Section 1: Pending Account & PIN Reset Approvals Queue
        val totalQueueCount = pinPendingAccounts.size + legacyPendingTeachers.size +
            legacyGuardians.count { it.normalizedApprovalStatus() == TeacherApprovalStatuses.PENDING }
        AdminHubSubSectionHeader(
            icon = Icons.Rounded.PersonAdd,
            title = if (isBn) "নতুন অ্যাকাউন্ট ও পিন রিসেট আবেদন ($totalQueueCount)" else "Pending Account & PIN Reset Queue ($totalQueueCount)"
        )

        if (pinPendingAccounts.isEmpty() && legacyPendingTeachers.isEmpty()) {
            AdminEmptyHintCard(
                text = if (isBn) {
                    "এই মুহূর্তে কোনো নতুন অ্যাকাউন্ট বা পিন রিসেটের আবেদন অপেক্ষমাণ নেই।"
                } else {
                    "No pending new-account or PIN reset requests right now."
                }
            )
        } else {
            pinPendingAccounts.forEach { rec ->
                val isGuardian = rec.normalizedRole() == PinAccountRoles.GUARDIAN
                val isReset = rec.normalizedRequestType() == PinRequestTypes.PIN_RESET
                val childInfo = rec.childPreview.ifBlank {
                    listOfNotNull(
                        rec.childClass.takeIf { it.isNotBlank() },
                        rec.childRoll.takeIf { it.isNotBlank() }?.let { r -> if (isBn) "রোল $r" else "Roll $r" }
                    ).joinToString(" • ")
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = if (isGuardian) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (isGuardian) (if (isBn) "অভিভাবক" else "Guardian") else (if (isBn) "শিক্ষক" else "Teacher"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Surface(
                                color = if (isReset) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (isReset) {
                                        if (isBn) "পিন রিসেট অনুরোধ" else "PIN Reset Request"
                                    } else {
                                        if (isBn) "নতুন আবেদন" else "New Request"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isReset) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = rec.fullName.ifBlank { rec.phoneNumber },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = rec.phoneNumber.ifBlank { rec.normalizedDigits },
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (isGuardian && childInfo.isNotBlank()) {
                                Text(
                                    text = childInfo,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { issuingPinTarget = rec to isReset },
                                enabled = !isSaving,
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(48.dp)
                                    .testTag("admin_approve_issue_pin_${rec.effectiveDocId()}")
                            ) {
                                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isBn) "অনুমোদন ও পিন দিন" else "Approve & Issue PIN",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = { onRejectPinAccount(rec) },
                                enabled = !isSaving,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("admin_reject_pin_${rec.effectiveDocId()}")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = if (isBn) "প্রত্যাখ্যান" else "Reject", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBn) "প্রত্যাখ্যান" else "Reject", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            legacyPendingTeachers.forEach { member ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = member.effectiveDisplayName(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${member.phoneNumber.ifBlank { member.deviceId.take(12) }} • ${member.designation.ifBlank { "Teacher" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = { onApproveTeacher(member) },
                            enabled = !isSaving,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("admin_approve_teacher_${member.deviceId}")
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = "Approve", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isBn) "অনুমোদন" else "Approve", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = { onRejectTeacher(member) },
                            enabled = !isSaving,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Decline", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        // Section 2: Collapsible User PIN Vault
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                    if (vaultExpanded) {
                        vaultExpanded = false
                        vaultUnlocked = false
                        revealedDocIds = emptySet()
                    } else if (!hasAdminPasswordSet || onVerifyAdminPassword == null || vaultUnlocked) {
                        vaultExpanded = true
                    } else {
                        vaultUnlockInput = ""
                        vaultUnlockError = null
                        showVaultUnlockDialog = true
                    }
                }
                .testTag("admin_pin_vault_header")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (vaultExpanded) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "শিক্ষক ও অভিভাবকদের পিন ভল্ট (${pinApprovedAccounts.size})" else "User PIN Vault (${pinApprovedAccounts.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (hasAdminPasswordSet && onVerifyAdminPassword != null && !vaultUnlocked) {
                            if (isBn) {
                                "অ্যাডমিন পাসওয়ার্ড/পিন দিয়ে খুলুন (সুরক্ষিত)"
                            } else {
                                "Locked — tap and verify Admin PIN/Password to open"
                            }
                        } else if (isBn) {
                            "পিন দেখুন, পরিবর্তন করুন, লগআউট করুন বা WhatsApp-এ পাঠান"
                        } else {
                            "Tap to search, reveal, reset, force logout, or share active PINs"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (vaultExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (vaultExpanded) "Collapse User PIN Vault" else "Expand User PIN Vault"
                )
            }
        }

        AnimatedVisibility(visible = vaultExpanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = vaultSearch,
                    onValueChange = { vaultSearch = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    label = { Text(if (isBn) "নাম, মোবাইল, শ্রেণি বা রোল দিয়ে খুঁজুন" else "Search name, phone, class or roll") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_pin_vault_search")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = vaultRoleFilter == VaultRoleFilter.ALL,
                        onClick = { vaultRoleFilter = VaultRoleFilter.ALL },
                        label = { Text(if (isBn) "সব (${pinApprovedAccounts.size})" else "All (${pinApprovedAccounts.size})") },
                        modifier = Modifier.testTag("admin_vault_filter_all")
                    )
                    FilterChip(
                        selected = vaultRoleFilter == VaultRoleFilter.TEACHERS,
                        onClick = { vaultRoleFilter = VaultRoleFilter.TEACHERS },
                        label = {
                            val cnt = pinApprovedAccounts.count { it.normalizedRole() == PinAccountRoles.TEACHER }
                            Text(if (isBn) "শিক্ষক ($cnt)" else "Teachers ($cnt)")
                        },
                        modifier = Modifier.testTag("admin_vault_filter_teachers")
                    )
                    FilterChip(
                        selected = vaultRoleFilter == VaultRoleFilter.GUARDIANS,
                        onClick = { vaultRoleFilter = VaultRoleFilter.GUARDIANS },
                        label = {
                            val cnt = pinApprovedAccounts.count { it.normalizedRole() == PinAccountRoles.GUARDIAN }
                            Text(if (isBn) "অভিভাবক ($cnt)" else "Guardians ($cnt)")
                        },
                        modifier = Modifier.testTag("admin_vault_filter_guardians")
                    )
                }

                if (filteredVaultAccounts.isEmpty()) {
                    AdminEmptyHintCard(
                        text = if (isBn) {
                            "ভল্টে কোনো সক্রিয় পিন অ্যাকাউন্ট পাওয়া যায়নি।"
                        } else {
                            "No matching active PIN accounts found in the vault."
                        }
                    )
                } else {
                    filteredVaultAccounts.forEach { rec ->
                        val docId = rec.effectiveDocId()
                        val isGuardian = rec.normalizedRole() == PinAccountRoles.GUARDIAN
                        val childInfo = rec.childPreview.ifBlank {
                            listOfNotNull(
                                rec.childClass.takeIf { it.isNotBlank() },
                                rec.childRoll.takeIf { it.isNotBlank() }?.let { r -> if (isBn) "রোল $r" else "Roll $r" }
                            ).joinToString(" • ")
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = rec.fullName.ifBlank { rec.phoneNumber },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        color = if (isGuardian) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = if (isGuardian) (if (isBn) "অভিভাবক" else "Guardian") else (if (isBn) "শিক্ষক" else "Teacher"),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (rec.isPrimaryAdmin) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.tertiaryContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Shield,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = if (isBn) "প্রাইমারি অ্যাডমিন" else "Primary Admin",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }

                                Text(
                                    text = rec.phoneNumber.ifBlank { rec.normalizedDigits },
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (isGuardian && childInfo.isNotBlank()) {
                                    Text(
                                        text = childInfo,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (rec.isPrimaryAdmin) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (isBn) {
                                                "অ্যাডমিন পিন সুরক্ষিত (ভল্টে দৃশ্যমান নয় — কেবল সেটিংস থেকে পরিবর্তনযোগ্য)"
                                            } else {
                                                "Admin PIN Protected (hidden from Vault — update only from School Settings)"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        )
                                    }
                                } else {
                                    val revealedPin = rec.revealVaultPin()
                                    val isRevealed = docId in revealedDocIds && revealedPin.isNotBlank()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = when {
                                                    revealedPin.isBlank() -> if (isBn) "পিন সেট/রিসেট করুন" else "Re-issue PIN needed"
                                                    isRevealed -> "PIN: $revealedPin"
                                                    else -> "PIN: ••••"
                                                },
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.labelMedium,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                revealedDocIds = if (docId in revealedDocIds) {
                                                    revealedDocIds - docId
                                                } else {
                                                    revealedDocIds + docId
                                                }
                                            },
                                            enabled = revealedPin.isNotBlank(),
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("pin_vault_toggle_$docId")
                                        ) {
                                            Icon(
                                                imageVector = if (isRevealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = if (isRevealed) "Hide PIN" else "Reveal PIN"
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilledTonalButton(
                                            onClick = { issuingPinTarget = rec to true },
                                            enabled = !isSaving,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("pin_vault_reset_$docId")
                                        ) {
                                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (isBn) "পিন পরিবর্তন" else "Reset / Change PIN",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                if (revealedPin.isBlank()) {
                                                    Toast.makeText(
                                                        context,
                                                        if (isBn) "আগে নতুন পিন সেট করুন।" else "Please issue a PIN first before sending.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                } else {
                                                    val waMsg = PinSecurityHelper.buildWhatsAppPinMessage(
                                                        schoolName = schoolName,
                                                        schoolCode = schoolCode,
                                                        role = rec.normalizedRole(),
                                                        recipientName = rec.fullName,
                                                        phone = rec.phoneNumber,
                                                        pin = revealedPin,
                                                        isBangla = isBn
                                                    )
                                                    ParentMessagingHelper.sendToParentPreferredApp(
                                                        context = context,
                                                        singlePhone = rec.phoneNumber,
                                                        message = waMsg,
                                                        preferredPlatform = MessagingPlatforms.WHATSAPP
                                                    )
                                                }
                                            },
                                            enabled = revealedPin.isNotBlank(),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("pin_vault_wa_$docId")
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (isBn) "WhatsApp-এ পিন" else "Send WhatsApp",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (PinSecurityHelper.isLockoutActive(rec.pinLockedUntilMs)) {
                                            Text(
                                                text = if (isBn) {
                                                    "লকড (${PinSecurityHelper.formatLockoutRemaining(rec.pinLockedUntilMs, true)})"
                                                } else {
                                                    "Locked (${PinSecurityHelper.formatLockoutRemaining(rec.pinLockedUntilMs, false)})"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.weight(1f)
                                            )
                                        } else {
                                            Text(
                                                text = if (isBn) "সেশন v${rec.effectiveSessionVersion()}" else "Session v${rec.effectiveSessionVersion()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onForceLogoutPinAccount(rec) },
                                            enabled = !isSaving,
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("pin_vault_force_logout_$docId")
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (isBn) "ফোর্স লগআউট" else "Force Logout",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (pinRejectedAccounts.isNotEmpty()) {
                    HorizontalDivider()
                    AdminHubSubSectionHeader(
                        icon = Icons.Rounded.PersonRemove,
                        title = if (isBn) "প্রত্যাখ্যাত আবেদন (${pinRejectedAccounts.size})" else "Declined Requests (${pinRejectedAccounts.size})"
                    )
                    pinRejectedAccounts.forEach { rec ->
                        val docId = rec.effectiveDocId()
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.fullName.ifBlank { rec.phoneNumber }, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = "${rec.phoneNumber} • ${rec.normalizedRole()}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onDeletePinAccount(rec) },
                                    enabled = !isSaving,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("pin_vault_delete_$docId")
                                ) {
                                    Icon(Icons.Rounded.PersonRemove, contentDescription = if (isBn) "মুছুন" else "Remove", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Legacy Guardian Accounts fallback (only accounts not yet present in pinAccounts)
        if (legacyGuardians.isNotEmpty()) {
            HorizontalDivider()
            AdminHubSubSectionHeader(
                icon = Icons.Rounded.FamilyRestroom,
                title = if (isBn) "পূর্ববর্তী অভিভাবক আবেদন (${legacyGuardians.size})" else "Legacy Guardian Accounts (${legacyGuardians.size})"
            )
            legacyGuardians.forEach { acc ->
                val st = acc.normalizedApprovalStatus()
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${acc.phoneNumber.ifBlank { acc.effectiveDocId() }} • $st",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (acc.studentPreview.isNotBlank()) {
                                Text(
                                    text = acc.studentPreview,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (st != TeacherApprovalStatuses.APPROVED) {
                            FilledTonalButton(
                                onClick = { onApproveGuardian(acc) },
                                enabled = !isSaving,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("admin_approve_guardian_${acc.effectiveDocId()}")
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = "Approve", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBn) "অনুমোদন" else "Approve", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (st != TeacherApprovalStatuses.REJECTED) {
                            OutlinedButton(
                                onClick = { onRejectGuardian(acc) },
                                enabled = !isSaving,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Revoke or Decline", modifier = Modifier.size(16.dp))
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onDeleteGuardian(acc) },
                                enabled = !isSaving,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.PersonRemove, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    issuingPinTarget?.let { (targetRecord, isReset) ->
        val childSummary = targetRecord.childPreview.ifBlank {
            listOfNotNull(
                targetRecord.childClass.takeIf { it.isNotBlank() },
                targetRecord.childRoll.takeIf { it.isNotBlank() }?.let { r -> if (isBn) "রোল $r" else "Roll $r" }
            ).joinToString(" • ")
        }
        IssuePinModalDialog(
            applicantName = targetRecord.fullName,
            role = targetRecord.normalizedRole(),
            phoneNumber = targetRecord.phoneNumber,
            requestType = targetRecord.normalizedRequestType(),
            isResetOrChange = isReset,
            childSummary = childSummary,
            isSaving = isSaving,
            isBn = isBn,
            onConfirmPin = { newPin ->
                onApprovePinAccount(targetRecord, newPin)
                issuingPinTarget = null
            },
            onDismiss = { issuingPinTarget = null }
        )
    }

    if (showVaultUnlockDialog) {
        AlertDialog(
            onDismissRequest = { showVaultUnlockDialog = false },
            icon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = {
                Text(
                    text = if (isBn) "পিন ভল্ট খুলুন" else "Unlock User PIN Vault",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBn) {
                            "শিক্ষক ও অভিভাবকদের গোপন পিন দেখতে আপনার অ্যাডমিন পাসওয়ার্ড বা পিন লিখুন।"
                        } else {
                            "Enter your Admin password or secret PIN to view and manage user PINs."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = vaultUnlockInput,
                        onValueChange = {
                            vaultUnlockInput = it
                            vaultUnlockError = null
                        },
                        label = { Text(if (isBn) "অ্যাডমিন পিন/পাসওয়ার্ড" else "Admin PIN / Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        isError = vaultUnlockError != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pin_vault_unlock_password_input")
                    )
                    if (!vaultUnlockError.isNullOrBlank()) {
                        Text(
                            text = vaultUnlockError!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val verify = onVerifyAdminPassword
                        if (verify == null || verify(vaultUnlockInput)) {
                            vaultUnlocked = true
                            vaultExpanded = true
                            showVaultUnlockDialog = false
                            vaultUnlockInput = ""
                            vaultUnlockError = null
                        } else {
                            vaultUnlockError = if (isBn) "ভুল অ্যাডমিন পিন/পাসওয়ার্ড।" else "Incorrect Admin PIN/Password."
                        }
                    },
                    modifier = Modifier.testTag("pin_vault_unlock_confirm_button")
                ) {
                    Text(if (isBn) "খুলুন" else "Unlock")
                }
            },
                    dismissButton = {
                TextButton(onClick = { showVaultUnlockDialog = false }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }

    if (showAddTeacherDialog) {
        val isPinOk = PinSecurityHelper.isValidPin(newTeacherPin)
        val previewBmp = remember(newTeacherPhotoBytes) {
            newTeacherPhotoBytes?.let { bytes ->
                runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
            }
        }
        AlertDialog(
            onDismissRequest = { if (!isSaving) showAddTeacherDialog = false },
            icon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = {
                Text(
                    text = if (isBn) "নতুন শিক্ষক যোগ করুন" else "Add New Teacher + PIN",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = CircleShape,
                            modifier = Modifier.size(56.dp)
                        ) {
                            if (previewBmp != null) {
                                Image(
                                    bitmap = previewBmp,
                                    contentDescription = "Teacher photo preview",
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.AddAPhoto, contentDescription = null)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { addTeacherPhotoPicker.launchGallery() },
                                enabled = !isSaving,
                                modifier = Modifier.weight(1f).height(44.dp)
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBn) "গ্যালারি" else "Gallery", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = { addTeacherPhotoPicker.launchCamera() },
                                enabled = !isSaving,
                                modifier = Modifier.weight(1f).height(44.dp)
                            ) {
                                Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBn) "ক্যামেরা" else "Camera", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = newTeacherName,
                        onValueChange = { newTeacherName = it },
                        label = { Text(if (isBn) "শিক্ষকের পূর্ণ নাম *" else "Full Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_add_teacher_name_input")
                    )
                    OutlinedTextField(
                        value = newTeacherDesignation,
                        onValueChange = { newTeacherDesignation = it },
                        label = { Text(if (isBn) "পদবি" else "Designation") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newTeacherPhone,
                        onValueChange = { newTeacherPhone = it.take(20) },
                        label = { Text(if (isBn) "মোবাইল নম্বর *" else "Phone Number *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_add_teacher_phone_input")
                    )
                    OutlinedTextField(
                        value = newTeacherAssigned,
                        onValueChange = { newTeacherAssigned = it.take(50) },
                        label = { Text(if (isBn) "দায়িত্বপ্রাপ্ত শ্রেণি / বিষয়" else "Assigned Class / Subject") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newTeacherPin,
                            onValueChange = { raw -> newTeacherPin = raw.filter { it.isDigit() }.take(6) },
                            label = { Text(if (isBn) "৪-৬ সংখ্যার পিন *" else "4-6 Digit PIN *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            isError = newTeacherPin.isNotEmpty() && !isPinOk,
                            modifier = Modifier.weight(1f).testTag("admin_add_teacher_pin_input")
                        )
                        FilledTonalButton(
                            onClick = { newTeacherPin = PinSecurityHelper.generateRandom4DigitPin() },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddTeacherWithPin(
                            newTeacherName.trim(),
                            newTeacherDesignation.trim(),
                            newTeacherPhone.trim(),
                            newTeacherAssigned.trim(),
                            newTeacherPhotoBytes,
                            newTeacherPin.trim()
                        ) {
                            showAddTeacherDialog = false
                        }
                    },
                    enabled = !isSaving && newTeacherName.isNotBlank() && newTeacherPhone.trim().length >= 6 && isPinOk,
                    modifier = Modifier.testTag("admin_confirm_add_teacher_button")
                ) {
                    Text(if (isBn) "শিক্ষক সংরক্ষণ ও সক্রিয় করুন" else "Save & Activate")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddTeacherDialog = false },
                    enabled = !isSaving
                ) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }

    deleteTeacherTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!isSaving) deleteTeacherTarget = null },
            icon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = {
                Text(
                    text = if (isBn) "শিক্ষক অ্যাকাউন্ট মুছবেন?" else "Delete Teacher Account?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBn) {
                            "${target.effectiveDisplayName()}-কে তালিকা থেকে মুছে ফেলতে আপনার অ্যাডমিন পিন বা পাসওয়ার্ড দিন। প্রাইমারি অ্যাডমিন কখনোই ডিলিট হবে না।"
                        } else {
                            "Enter your Admin PIN or password to remove ${target.effectiveDisplayName()} from this school."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (hasAdminPasswordSet && onVerifyAdminPassword != null) {
                        OutlinedTextField(
                            value = deleteVerifyInput,
                            onValueChange = {
                                deleteVerifyInput = it
                                deleteVerifyError = null
                            },
                            label = { Text(if (isBn) "অ্যাডমিন পিন / পাসওয়ার্ড" else "Admin PIN / Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            isError = deleteVerifyError != null,
                            modifier = Modifier.fillMaxWidth().testTag("admin_delete_teacher_verify_input")
                        )
                    }
                    deleteVerifyError?.let { err ->
                        Text(err, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val verify = onVerifyAdminPassword
                        if (hasAdminPasswordSet && verify != null && !verify(deleteVerifyInput)) {
                            deleteVerifyError = if (isBn) "অ্যাডমিন পিন বা পাসওয়ার্ড ভুল।" else "Incorrect Admin PIN or password."
                        } else {
                            onDeleteTeacherWithVerify(deleteVerifyInput, target) {
                                deleteTeacherTarget = null
                            }
                        }
                    },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("admin_confirm_delete_teacher_button")
                ) {
                    Text(if (isBn) "নিশ্চিত করে মুছুন" else "Confirm Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTeacherTarget = null }, enabled = !isSaving) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdminAcademicsPanel(
    exams: List<ExamTermConfig>,
    selectedYear: Int,
    yearArchiveEvaluation: YearArchiveEvaluation?,
    isSaving: Boolean,
    isBn: Boolean,
    strings: AppStrings,
    onToggleTermPublish: (examId: String, publish: Boolean) -> Unit,
    onRequestUnpublishConfirm: (ExamTermConfig) -> Unit,
    onRequestArchiveUnlockDialog: () -> Unit,
    onRelockArchive: () -> Unit,
    onOpenSubjectCustomizer: () -> Unit,
    holidays: List<DpeHolidayEntry> = emptyList(),
    onSaveHolidayEntries: (List<DpeHolidayEntry>, () -> Unit) -> Unit = { _, done -> done() },
    onImportHolidaysText: (String, () -> Unit) -> Unit = { _, done -> done() },
    onImportHolidayFile: (Uri, () -> Unit) -> Unit = { _, done -> done() },
    onDeleteHolidayEntry: (String) -> Unit = {}
) {
    var selectedClassForSubjects by remember { mutableStateOf(ClassLevels.ALL[1]) }
    var showClassSubjectMenu by remember { mutableStateOf(false) }
    var holidayStartDate by remember { mutableStateOf(HolidayCalendarEvaluator.todayDhakaIso()) }
    var holidayEndDate by remember { mutableStateOf("") }
    var holidayTitleBn by remember { mutableStateOf("") }
    var holidayTitleEn by remember { mutableStateOf("") }
    var showHolidayBulkDialog by remember { mutableStateOf(false) }
    var showHolidayDateRangeDialog by remember { mutableStateOf(false) }
    var holidayBulkInput by remember { mutableStateOf("") }
    val holidayFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportHolidayFile(uri) {
                showHolidayBulkDialog = false
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Guardian Result Publish Control
        AdminHubSubSectionHeader(
            icon = Icons.Rounded.Public,
            title = if (isBn) "অভিভাবক ফলাফল প্রকাশ নিয়ন্ত্রণ" else "Guardian Result Publish Control"
        )
        Text(
            text = if (isBn) {
                "যেই প্রান্তিকের সুইচ চালু (Published) করবেন কেবল সেই প্রান্তিকের নম্বর অভিভাবক পোর্টালে দেখা যাবে। ভুল হলে Unpublish করে গোপন করা যাবে।"
            } else {
                "Guardians only view terms marked Published. Toggle Unpublish anytime to hide a term while Teachers & Admin retain full access."
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        exams.forEach { exam ->
            val isPub = exam.publishedForGuardians
            Surface(
                color = if (isPub) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surface
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isPub) Icons.Rounded.Public else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (isPub) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.localizeExamTitle(exam),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isPub) {
                                if (isBn) "প্রকাশিত — অভিভাবকেরা দেখতে পাচ্ছেন" else "Published — Visible to Guardians"
                            } else {
                                if (isBn) "অপ্রকাশিত — অভিভাবক থেকে গোপন" else "Unpublished — Hidden from Guardians"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPub) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isPub,
                        enabled = !isSaving,
                        onCheckedChange = { wantPublish ->
                            if (wantPublish) {
                                onToggleTermPublish(exam.examId, true)
                            } else {
                                onRequestUnpublishConfirm(exam)
                            }
                        },
                        modifier = Modifier.testTag("admin_publish_toggle_${exam.examId}")
                    )
                }
            }
        }

        // 2. Academic Year Archive Lock
        if (yearArchiveEvaluation != null) {
            HorizontalDivider()
            AdminHubSubSectionHeader(
                icon = if (yearArchiveEvaluation.isArchivedLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                title = if (isBn) "বার্ষিক আর্কাইভ ও নম্বর লক ($selectedYear)" else "Year Archive & Marks Lock ($selectedYear)"
            )
            val policySummary = AcademicYearArchivePolicy.bannerText(yearArchiveEvaluation, isBn).ifBlank {
                if (isBn) {
                    "$selectedYear সাল সক্রিয় শিক্ষাবর্ষ। বছর শেষে ৩১ ডিসেম্বরের পর ২ মাস নম্বর সংশোধনের সুযোগ থাকবে এবং ১ মার্চ থেকে অটো-আর্কাইভ (Read-Only) হবে।"
                } else {
                    "$selectedYear is an active academic year. Marks stay editable for a 2-month grace period after Dec 31 and auto-archive read-only on March 1."
                }
            }
            Text(
                text = policySummary,
                style = MaterialTheme.typography.bodySmall,
                color = if (yearArchiveEvaluation.isArchivedLocked) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            when (yearArchiveEvaluation.status) {
                YearEditLockStatus.ARCHIVED_LOCKED -> {
                    FilledTonalButton(
                        onClick = onRequestArchiveUnlockDialog,
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_emergency_unlock_archive_button")
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "জরুরি অ্যাডমিন আনলক ($selectedYear)" else "Admin Emergency Unlock ($selectedYear)")
                    }
                }
                YearEditLockStatus.ADMIN_EMERGENCY_UNLOCKED -> {
                    Button(
                        onClick = onRelockArchive,
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_relock_archive_button")
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "আবার আর্কাইভ লক করুন ($selectedYear)" else "Re-Lock $selectedYear Archive")
                    }
                }
                else -> Unit
            }
        }

        HorizontalDivider()

        // 3. Class-Wise Subjects & Unique Codes
        AdminHubSubSectionHeader(
            icon = Icons.Rounded.MenuBook,
            title = if (isBn) "শ্রেণিভিত্তিক বিষয় ও ইউনিক কোড" else "Class Subjects & Unique Codes"
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { showClassSubjectMenu = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_subject_class_dropdown")
            ) {
                Text(
                    text = "${if (isBn) "শ্রেণি নির্বাচন" else "Select Class"}: ${strings.localizeClass(selectedClassForSubjects)}",
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(
                expanded = showClassSubjectMenu,
                onDismissRequest = { showClassSubjectMenu = false }
            ) {
                ClassLevels.ALL.forEach { cls ->
                    DropdownMenuItem(
                        text = { Text(strings.localizeClass(cls)) },
                        onClick = {
                            selectedClassForSubjects = cls
                            showClassSubjectMenu = false
                        }
                    )
                }
            }
        }

        exams.forEachIndexed { examIdx, exam ->
            val specs = exam.subjects.filter { it.appliesToClass(selectedClassForSubjects) }
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${strings.localizeExamTitle(exam)} (${specs.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (specs.isEmpty()) {
                        Text(
                            text = if (isBn) "কোনো বিষয় নির্ধারিত নেই" else "No subjects assigned yet",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        specs.forEach { spec ->
                            val termCode = spec.termUniqueCode(
                                examId = exam.examId,
                                academicYear = selectedYear,
                                examTitle = exam.title,
                                examIndex = examIdx
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = spec.subjectName,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$termCode • Full ${spec.fullMarks}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = onOpenSubjectCustomizer,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("admin_open_subject_setup_button")
        ) {
            Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (isBn) "বিষয়, অর্ডার ও ইউনিক কোড সম্পাদনা" else "Edit Subjects, Order & Unique Codes")
        }

        HorizontalDivider()

        // 4. DPE Primary Holiday Calendar Manager
        AdminHubSubSectionHeader(
            icon = Icons.Rounded.CalendarMonth,
            title = if (isBn) "DPE ছুটির ক্যালেন্ডার (${holidays.size})" else "DPE Holiday Calendar (${holidays.size})"
        )
        Text(
            text = if (isBn) {
                "শুক্রবার ও শনিবার স্বয়ংক্রিয় সাপ্তাহিক ছুটি। নিচে DPE সরকারি ছুটির তারিখ বা CSV তালিকা যোগ করলে অ্যাপ ও পোর্টালে লাইভ বিদ্যালয় খোলা/বন্ধ দেখাবে।"
            } else {
                "Fri & Sat are weekly holidays automatically. Add DPE holidays or import CSV below for live Open/Closed status across App & Portal."
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = holidayStartDate,
                onValueChange = { holidayStartDate = it.take(16) },
                label = { Text(if (isBn) "শুরুর তারিখ (YYYY-MM-DD)" else "Start (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("admin_holiday_start_input")
            )
            OutlinedTextField(
                value = holidayEndDate,
                onValueChange = { holidayEndDate = it.take(16) },
                label = { Text(if (isBn) "শেষ (ঐচ্ছিক)" else "End (Optional)") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("admin_holiday_end_input")
            )
        }
        OutlinedButton(
            onClick = { showHolidayDateRangeDialog = true },
            enabled = !isSaving,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("admin_holiday_date_range_button")
        ) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (isBn) {
                    "ক্যালেন্ডার থেকে শুরুর ও শেষ তারিখ বাছুন"
                } else {
                    "Pick From-Date → To-Date on Calendar"
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        OutlinedTextField(
            value = holidayTitleBn,
            onValueChange = { holidayTitleBn = it },
            label = { Text(if (isBn) "ছুটির কারণ (বাংলা)" else "Holiday Title (Bangla)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_holiday_title_bn_input")
        )
        OutlinedTextField(
            value = holidayTitleEn,
            onValueChange = { holidayTitleEn = it },
            label = { Text(if (isBn) "ইংরেজি শিরোনাম (ঐচ্ছিক)" else "Holiday Title (English)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val startIso = HolidayCalendarEvaluator.normalizeIsoDate(holidayStartDate)
            val endIso = HolidayCalendarEvaluator.normalizeIsoDate(holidayEndDate) ?: startIso
            FilledTonalButton(
                onClick = {
                    if (startIso != null) {
                        val titleBnClean = holidayTitleBn.trim().ifBlank { holidayTitleEn.trim() }
                        val titleEnClean = holidayTitleEn.trim().ifBlank { holidayTitleBn.trim() }
                        if (titleBnClean.isNotBlank()) {
                            val entry = DpeHolidayEntry(
                                id = HolidayCalendarEvaluator.docIdForHoliday(startIso, endIso ?: startIso, titleBnClean),
                                titleBn = titleBnClean,
                                titleEn = titleEnClean,
                                startDate = startIso,
                                endDate = endIso ?: startIso
                            )
                            onSaveHolidayEntries(listOf(entry)) {
                                holidayTitleBn = ""
                                holidayTitleEn = ""
                                holidayEndDate = ""
                            }
                        }
                    }
                },
                enabled = !isSaving && startIso != null && (holidayTitleBn.isNotBlank() || holidayTitleEn.isNotBlank()),
                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_add_holiday_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isBn) "ছুটি যোগ করুন" else "Add Holiday")
            }
            OutlinedButton(
                onClick = { showHolidayBulkDialog = true },
                enabled = !isSaving,
                modifier = Modifier.height(48.dp).testTag("admin_bulk_import_holidays_button")
            ) {
                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isBn) "Excel / বাল্ক" else "Excel / Bulk")
            }
        }

        if (holidays.isNotEmpty()) {
            holidays.take(15).forEach { h ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = h.displayTitle(isBn),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (h.effectiveEndDate() != h.startDate) "${h.startDate} → ${h.effectiveEndDate()}" else h.startDate,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { onDeleteHolidayEntry(h.id) },
                            enabled = !isSaving,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = if (isBn) "ছুটি মুছুন" else "Delete Holiday",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }

    if (showHolidayDateRangeDialog) {
        val dateRangeState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showHolidayDateRangeDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val sMillis = dateRangeState.selectedStartDateMillis
                        val eMillis = dateRangeState.selectedEndDateMillis ?: sMillis
                        if (sMillis != null) {
                            holidayStartDate = HolidayCalendarEvaluator.formatUtcMillisToIso(sMillis)
                            holidayEndDate = eMillis?.let { HolidayCalendarEvaluator.formatUtcMillisToIso(it) }
                                ?.takeIf { it != holidayStartDate }
                                .orEmpty()
                        }
                        showHolidayDateRangeDialog = false
                    },
                    enabled = dateRangeState.selectedStartDateMillis != null,
                    modifier = Modifier.testTag("admin_holiday_range_confirm_button")
                ) {
                    Text(if (isBn) "তারিখ নির্বাচন করুন" else "Apply Dates")
                }
            },
            dismissButton = {
                TextButton(onClick = { showHolidayDateRangeDialog = false }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        ) {
            DateRangePicker(
                state = dateRangeState,
                title = {
                    Text(
                        text = if (isBn) "ছুটির শুরু ও শেষ তারিখ বাছুন" else "Select Holiday Start & End Date",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                },
                modifier = Modifier.height(440.dp)
            )
        }
    }

    if (showHolidayBulkDialog) {
        val parsedPreviewCount = remember(holidayBulkInput) {
            HolidayCalendarEvaluator.parseHolidaysFromCsvOrText(holidayBulkInput, "").size
        }
        AlertDialog(
            onDismissRequest = { if (!isSaving) showHolidayBulkDialog = false },
            icon = { Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = {
                Text(
                    text = if (isBn) "DPE ছুটি ইমপোর্ট (Excel / CSV / টেক্সট)" else "Bulk Import DPE Holidays",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(
                        onClick = {
                            holidayFileLauncher.launch(
                                arrayOf(
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "application/vnd.ms-excel",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "text/plain",
                                    "*/*"
                                )
                            )
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_upload_holiday_excel_button")
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "Excel (.xlsx) বা CSV ফাইল আপলোড করুন" else "Upload Excel (.xlsx) or CSV File")
                    }
                    HorizontalDivider()
                    Text(
                        text = if (isBn) {
                            "অথবা প্রতি লাইনে তারিখ ও কারণ পেস্ট করুন:\n2026-02-21,আন্তর্জাতিক মাতৃভাষা দিবস\n2026-03-17,2026-03-26,পবিত্র ঈদুল ফিতর"
                        } else {
                            "Or paste multiple holiday lines:\n2026-02-21,International Mother Language Day\n2026-03-17,2026-03-26,Eid-ul-Fitr"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = holidayBulkInput,
                        onValueChange = { holidayBulkInput = it },
                        minLines = 4,
                        maxLines = 8,
                        placeholder = { Text("2026-03-26,স্বাধীনতা দিবস") },
                        modifier = Modifier.fillMaxWidth().testTag("admin_bulk_holidays_input")
                    )
                    if (parsedPreviewCount > 0) {
                        Text(
                            text = if (isBn) "$parsedPreviewCount টি ছুটি শনাক্ত হয়েছে" else "$parsedPreviewCount holiday entry(ies) detected",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportHolidaysText(holidayBulkInput) {
                            holidayBulkInput = ""
                            showHolidayBulkDialog = false
                        }
                    },
                    enabled = !isSaving && parsedPreviewCount > 0,
                    modifier = Modifier.testTag("admin_confirm_bulk_holidays_button")
                ) {
                    Text(if (isBn) "ইমপোর্ট ও সংরক্ষণ" else "Import & Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showHolidayBulkDialog = false }, enabled = !isSaving) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@Composable
internal fun AdminContactsWhatsAppPanel(
    workspace: SchoolWorkspace?,
    allStudents: List<StudentRecord>,
    isSaving: Boolean,
    isBn: Boolean,
    strings: AppStrings,
    onSaveClassWhatsAppGroupLink: (classKey: String, inviteUrl: String) -> Unit
) {
    val context = LocalContext.current
    var selectedScope by remember { mutableStateOf(ContactsAndGroupHelper.SCOPE_ALL_SCHOOL) }
    var includeTeachers by remember { mutableStateOf(true) }

    val schoolName = workspace?.schoolName?.trim().orEmpty().ifBlank { "My School" }
    val teachers = workspace?.teachers.orEmpty()
    val savedInviteLink = workspace?.whatsappGroupLinks?.get(selectedScope).orEmpty()
    var inviteUrlInput by remember(selectedScope, savedInviteLink) {
        mutableStateOf(savedInviteLink)
    }

    val exportPreview = remember(allStudents, teachers, selectedScope, includeTeachers, schoolName, isBn) {
        ContactsAndGroupHelper.buildContactsExport(
            students = allStudents,
            teachers = teachers,
            classScope = selectedScope,
            schoolName = schoolName,
            includeTeachers = includeTeachers,
            isBangla = isBn
        )
    }

    val scopeOptions = remember {
        listOf(ContactsAndGroupHelper.SCOPE_ALL_SCHOOL) + ClassLevels.ALL
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AdminHubSubSectionHeader(
            icon = Icons.Rounded.Contacts,
            title = if (isBn) "ফোনে কনট্যাক্ট সেভ ও WhatsApp গ্রুপ" else "Phone Contacts & WhatsApp Groups"
        )
        Text(
            text = if (isBn) {
                "এক ক্লিকে শ্রেণি বা পুরো স্কুলের অভিভাবক ও শিক্ষকদের নম্বর নামের আগে কোড ('${exportPreview.searchPrefix}') সহ ফোনের Contacts-এ সেভ করুন, এবং WhatsApp গ্রুপে সবাইকে যুক্ত করুন।"
            } else {
                "Save guardian & teacher phone numbers directly into your phone Contacts with searchable prefix '${exportPreview.searchPrefix}', then set up or share your class/school WhatsApp group."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Scope Selector Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            scopeOptions.forEach { scope ->
                val label = if (scope == ContactsAndGroupHelper.SCOPE_ALL_SCHOOL) {
                    if (isBn) "পুরো স্কুল (SCH-)" else "All School (SCH-)"
                } else {
                    "${strings.localizeClass(scope)} (${ContactsAndGroupHelper.classSearchPrefix(scope)})"
                }
                FilterChip(
                    selected = selectedScope == scope,
                    onClick = { selectedScope = scope },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("admin_contacts_scope_${scope.lowercase().replace(" ", "_")}")
                )
            }
        }

        // Include Approved Teachers Switch
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Groups,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "স্কুলের অনুমোদিত শিক্ষকদের যুক্ত করুন" else "Include Approved School Teachers",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isBn) {
                            "প্রতিটি গ্রুপের কন্টাক্টে শিক্ষক ও অভিভাবকের নম্বর একসাথে থাকবে"
                        } else {
                            "Adds approved teachers alongside guardians so every group includes teachers"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = includeTeachers,
                    onCheckedChange = { includeTeachers = it },
                    modifier = Modifier.testTag("admin_contacts_include_teachers_switch")
                )
            }
        }

        // Live Deduplicated Contact Summary Card
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = exportPreview.searchPrefix,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) {
                            "মোট ${exportPreview.contactCount}টি ইউনিক নম্বর প্রস্তুত"
                        } else {
                            "${exportPreview.contactCount} Unique Contact(s) Ready"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBn) {
                            "অভিভাবক: ${exportPreview.guardianContactCount} (সহোদর একত্রিত) • শিক্ষক: ${exportPreview.teacherContactCount}"
                        } else {
                            "Guardians: ${exportPreview.guardianContactCount} (siblings merged) • Teachers: ${exportPreview.teacherContactCount}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Primary 1-Tap Save Contacts to Phone (.vcf)
        Button(
            onClick = {
                ContactsAndGroupHelper.launchVcfImport(context, exportPreview, isBn)
            },
            enabled = exportPreview.contactCount > 0,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("admin_save_contacts_vcf_btn")
        ) {
            Icon(Icons.Rounded.Contacts, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isBn) {
                    "ফোনে সেভ করুন (${exportPreview.contactCount}টি নম্বর .vcf)"
                } else {
                    "Save Contacts to Phone (${exportPreview.contactCount} .vcf)"
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // 1-Tap Open WhatsApp to create group using search prefix
        FilledTonalButton(
            onClick = {
                ContactsAndGroupHelper.openWhatsAppAppForGroupSetup(
                    context = context,
                    searchPrefix = exportPreview.searchPrefix,
                    isBangla = isBn
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("admin_open_whatsapp_group_btn")
        ) {
            Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isBn) {
                    "WhatsApp খুলুন ('${exportPreview.searchPrefix}' সার্চ করে গ্রুপ বানান)"
                } else {
                    "Open WhatsApp (Search '${exportPreview.searchPrefix}' for Group)"
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        HorizontalDivider()

        // Official WhatsApp Group Invite Link Storage + Distribution
        AdminHubSubSectionHeader(
            icon = Icons.Rounded.Link,
            title = if (isBn) "WhatsApp গ্রুপ ইনভাইট লিংক শেয়ার" else "WhatsApp Group Invite Link"
        )
        Text(
            text = if (isBn) {
                "WhatsApp-এ গ্রুপ খোলার পর 'Invite via link' কপি করে এখানে সেভ করুন — এক ক্লিকে সকল অভিভাবক ও শিক্ষককে SMS বা WhatsApp-এ পাঠানো যাবে।"
            } else {
                "After creating the WhatsApp group, paste its invite link here so all guardians & teachers can join via 1-tap SMS or WhatsApp share."
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = inviteUrlInput,
            onValueChange = { inviteUrlInput = it },
            label = {
                Text(if (isBn) "WhatsApp গ্রুপ লিংক (https://chat.whatsapp.com/...)" else "Group Invite Link (https://chat.whatsapp.com/...)")
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewOnFocus()
                .testTag("admin_wa_group_link_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { onSaveClassWhatsAppGroupLink(selectedScope, inviteUrlInput) },
                enabled = !isSaving,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("admin_save_wa_link_btn")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isBn) "লিংক সেভ" else "Save Link", maxLines = 1)
            }
            if (savedInviteLink.isNotBlank()) {
                OutlinedButton(
                    onClick = {
                        if (!ContactsAndGroupHelper.openWhatsAppInviteLink(context, savedInviteLink)) {
                            Toast.makeText(
                                context,
                                if (isBn) "লিংকটি খোলা যায়নি।" else "Could not open invite link.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_open_saved_wa_link_btn")
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isBn) "গ্রুপ খুলুন" else "Open", maxLines = 1)
                }
            }
        }

        val activeLinkForShare = ContactsAndGroupHelper.normalizeWhatsAppInviteUrl(
            inviteUrlInput.ifBlank { savedInviteLink }
        )
        if (activeLinkForShare.isNotBlank()) {
            val inviteMessage = remember(schoolName, selectedScope, activeLinkForShare, isBn) {
                ContactsAndGroupHelper.buildGroupInviteMessage(
                    schoolName = schoolName,
                    classScope = selectedScope,
                    inviteUrl = activeLinkForShare,
                    isBangla = isBn
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        ParentMessagingHelper.sendWhatsAppToParentOrBroadcast(
                            context = context,
                            singlePhone = null,
                            message = inviteMessage
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_share_wa_invite_btn")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "WhatsApp-এ পাঠান" else "Share WhatsApp", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        val phones = ContactsAndGroupHelper.collectPhonesForInvite(
                            students = allStudents,
                            teachers = teachers,
                            classScope = selectedScope,
                            includeTeachers = includeTeachers
                        )
                        if (phones.isEmpty()) {
                            Toast.makeText(
                                context,
                                if (isBn) "পাঠানোর মতো কোনো ফোন নম্বর নেই।" else "No phone numbers found in scope.",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            ParentMessagingHelper.sendSmsToRecipients(context, phones, inviteMessage)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_send_sms_invite_btn")
                ) {
                    Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "সবাইকে SMS" else "Bulk SMS", maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun AdminRecoveryBackupPanel(
    exams: List<ExamTermConfig>,
    selectedYear: Int,
    allStudents: List<StudentRecord>,
    softDeletedStudents: List<StudentRecord>,
    auditLogs: List<AuditLogEntry>,
    studentsWithoutUniqueId: Int,
    isSaving: Boolean,
    isBn: Boolean,
    strings: AppStrings,
    onUndoAuditLog: (AuditLogEntry) -> Unit,
    onRestoreSoftDeletedStudent: (StudentRecord) -> Unit,
    onRestoreArchivedMarks: (classLevel: String, uniqueCodeOrKey: String, examId: String, targetSubjectId: String) -> Unit,
    onAutoAssignStudentIds: () -> Unit,
    onFullBackupExcel: () -> Unit
) {
    var archiveClass by remember { mutableStateOf(ClassLevels.ALL[1]) }
    var showArchiveClassMenu by remember { mutableStateOf(false) }
    var archiveCodeQuery by remember { mutableStateOf("") }
    var archiveExamIdx by remember { mutableIntStateOf(0) }
    val archiveExam = exams[archiveExamIdx.coerceIn(0, 2)]
    val archiveClassSpecs = remember(archiveExam, archiveClass) {
        archiveExam.subjects.filter { it.appliesToClass(archiveClass) }
    }
    var archiveTargetSpecId by remember(archiveExam.examId, archiveClass) {
        mutableStateOf(archiveClassSpecs.firstOrNull()?.subjectId.orEmpty())
    }
    val selectedArchiveTargetSpec = archiveClassSpecs.firstOrNull { it.subjectId == archiveTargetSpecId }
        ?: archiveClassSpecs.firstOrNull()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Student IDs & 1-Click Excel Backup
        AdminHubSubSectionHeader(
            icon = Icons.Rounded.Badge,
            title = if (isBn) "ইউনিক আইডি ও সম্পূর্ণ ব্যাকআপ" else "Unique Student IDs & Backup"
        )
        Button(
            onClick = onAutoAssignStudentIds,
            enabled = !isSaving && studentsWithoutUniqueId > 0,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("admin_auto_assign_ids_button")
        ) {
            Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (studentsWithoutUniqueId > 0) {
                    if (isBn) "পুরনো $studentsWithoutUniqueId জন শিক্ষার্থীকে STU_${selectedYear}_XXX আইডি দিন"
                    else "Auto-Assign STU_${selectedYear}_XXX ID to $studentsWithoutUniqueId Students"
                } else {
                    if (isBn) "সকল শিক্ষার্থীর ইউনিক আইডি সম্পন্ন আছে" else "All Students Have Unique IDs"
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        FilledTonalButton(
            onClick = onFullBackupExcel,
            enabled = allStudents.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("admin_one_click_backup_button")
        ) {
            Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (isBn) "১-ক্লিকে সম্পূর্ণ স্কুল এক্সেল ব্যাকআপ (.xlsx)" else "1-Click Full School Excel Backup (.xlsx)")
        }

        HorizontalDivider()

        // 2. Soft-Deleted Students Trash
        AdminHubSubSectionHeader(
            icon = Icons.Rounded.RestoreFromTrash,
            title = if (isBn) "সফট-ডিলিট করা শিক্ষার্থী (${softDeletedStudents.size})" else "Soft-Deleted Trash (${softDeletedStudents.size})"
        )
        if (softDeletedStudents.isEmpty()) {
            AdminEmptyHintCard(
                text = if (isBn) "ট্র্যাশে কোনো ডিলিট করা শিক্ষার্থী নেই।" else "Trash is empty — zero deleted records waiting."
            )
        } else {
            softDeletedStudents.forEach { stu ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stu.primaryName(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "${stu.classLevel} • Roll ${stu.rollNumber} • By ${stu.deletedBy.ifBlank { "Admin" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = { onRestoreSoftDeletedStudent(stu) },
                            enabled = !isSaving,
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("admin_restore_deleted_${stu.id}")
                        ) {
                            Text(if (isBn) "পুনরুদ্ধার" else "Restore", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        // 3. Archive Marks Recovery by Class & Code
        AdminHubSubSectionHeader(
            icon = Icons.AutoMirrored.Rounded.Send,
            title = if (isBn) "আর্কাইভ করা পুরনো নম্বর ফেরানো" else "Restore Archived Marks by Code"
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { showArchiveClassMenu = true },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("${if (isBn) "শ্রেণি" else "Class"}: ${strings.localizeClass(archiveClass)}", modifier = Modifier.weight(1f))
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(
                expanded = showArchiveClassMenu,
                onDismissRequest = { showArchiveClassMenu = false }
            ) {
                ClassLevels.ALL.forEach { cls ->
                    DropdownMenuItem(
                        text = { Text(strings.localizeClass(cls)) },
                        onClick = {
                            archiveClass = cls
                            showArchiveClassMenu = false
                        }
                    )
                }
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            exams.forEachIndexed { idx, ex ->
                FilterChip(
                    selected = archiveExamIdx == idx,
                    onClick = { archiveExamIdx = idx },
                    label = { Text(strings.localizeExamTitle(ex), style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        if (archiveClassSpecs.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                archiveClassSpecs.forEach { spec ->
                    FilterChip(
                        selected = selectedArchiveTargetSpec?.subjectId == spec.subjectId,
                        onClick = { archiveTargetSpecId = spec.subjectId },
                        label = { Text("${spec.subjectName} (${spec.effectiveBaseCode()})", style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
        OutlinedTextField(
            value = archiveCodeQuery,
            onValueChange = { archiveCodeQuery = it },
            label = { Text(if (isBn) "কোড/কী ফিল্টার (যেমন: b1 অথবা ফাঁকা)" else "Archived Key / Code Filter (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().bringIntoViewOnFocus()
        )
        Button(
            onClick = {
                val targetSpec = selectedArchiveTargetSpec ?: return@Button
                onRestoreArchivedMarks(
                    archiveClass,
                    archiveCodeQuery.trim().ifBlank { targetSpec.effectiveBaseCode() },
                    archiveExam.examId,
                    targetSpec.subjectId
                )
            },
            enabled = !isSaving && selectedArchiveTargetSpec != null,
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text(if (isBn) "আর্কাইভ থেকে নম্বর পুনরুদ্ধার করুন" else "Restore Archived Marks")
        }

        HorizontalDivider()

        // 4. Universal Audit Log & Undo
        AdminHubSubSectionHeader(
            icon = Icons.Rounded.History,
            title = if (isBn) "সর্বজনীন অডিট লগ ও Undo (${auditLogs.size})" else "Universal Audit Log & Undo (${auditLogs.size})"
        )
        if (auditLogs.isEmpty()) {
            AdminEmptyHintCard(
                text = if (isBn) {
                    "এখনো কোনো পরিবর্তন রেকর্ড হয়নি। শিক্ষক বা অ্যাডমিন যেকোনো নম্বর/বিষয় বদলালে এখানে দেখা যাবে।"
                } else {
                    "No activity recorded yet. Mutations by Teachers and Admins appear here with 1-click Undo."
                }
            )
        } else {
            val fmt = remember { SimpleDateFormat("dd MMM hh:mm a", Locale.getDefault()) }
            auditLogs.take(25).forEach { entry ->
                val canUndo = !entry.undone && entry.actionType in setOf(
                    AuditActionTypes.STUDENT_SOFT_DELETE,
                    AuditActionTypes.STUDENT_UPDATE,
                    AuditActionTypes.MARKS_SAVE,
                    AuditActionTypes.BATCH_MARKS_SAVE,
                    AuditActionTypes.MARKS_IMPORT,
                    AuditActionTypes.SUBJECT_CONFIG_SAVE,
                    AuditActionTypes.SUBJECT_CODE_CHANGE
                ) && (entry.actionType == AuditActionTypes.STUDENT_SOFT_DELETE || entry.beforePayloadJson.isNotBlank())

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = entry.actorName.ifBlank { "Teacher" },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = if (entry.actorRole == TeacherRoles.ADMIN) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = entry.actorRole,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = entry.summary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${entry.actionType} • ${if (entry.createdAtMs > 0L) fmt.format(Date(entry.createdAtMs)) else ""}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (entry.undone) {
                            Text(
                                text = if (isBn) "পূর্বাবস্থায়" else "Undone",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else if (canUndo) {
                            OutlinedButton(
                                onClick = { onUndoAuditLog(entry) },
                                enabled = !isSaving,
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("admin_undo_audit_${entry.id}")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Undo", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminHubSubSectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun AdminEmptyHintCard(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp)
        )
    }
}
