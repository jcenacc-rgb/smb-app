package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassLevels
import com.example.data.model.SchoolDefaults
import com.example.data.model.SchoolTeacherMember
import com.example.data.model.SchoolWorkspace
import com.example.data.model.TeacherApprovalStatuses
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.LocalPhotoStore
import com.example.util.StudentPhotoHelper
import com.example.util.rememberCameraOrGalleryPhotoPicker

/**
 * Editable Teacher Profile Dialog (Self-Edit or Admin-Edit).
 * All fields are completely optional so teachers/admins never get blocked from saving.
 */
@Composable
fun EditMyTeacherProfileDialog(
    member: SchoolTeacherMember?,
    fallbackName: String,
    fallbackPhone: String,
    isSaving: Boolean,
    schoolId: String = "",
    isEditingOtherTeacher: Boolean = false,
    titleOverride: String? = null,
    onSave: (
        nameEn: String,
        nameBn: String,
        phoneNumber: String,
        designation: String,
        classTeacherOf: String,
        ipemisId: String,
        photoDriveUrl: String,
        photoBase64: String?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BN

    var nameEn by remember(member) { mutableStateOf(member?.nameEn?.ifBlank { member.name }.orEmpty().ifBlank { fallbackName }) }
    var nameBn by remember(member) { mutableStateOf(member?.nameBn.orEmpty()) }
    var phoneNumber by remember(member) { mutableStateOf(member?.phoneNumber?.ifBlank { fallbackPhone }.orEmpty()) }
    var designation by remember(member) { mutableStateOf(member?.designation.orEmpty()) }
    var classTeacherOf by remember(member) { mutableStateOf(member?.classTeacherOf.orEmpty()) }
    var ipemisId by remember(member) { mutableStateOf(member?.ipemisId.orEmpty()) }
    var photoDriveUrl by remember(member) { mutableStateOf(member?.photoDriveUrl.orEmpty()) }
    // null = keep existing local/Firestore photo; "" = explicitly cleared; non-blank = newly picked JPEG Base64
    var pendingPhotoBase64 by remember(member) { mutableStateOf<String?>(null) }
    var showClassMenu by remember { mutableStateOf(false) }

    val existingPhotoBitmap by produceState<ImageBitmap?>(
        initialValue = if (member != null && schoolId.isNotBlank()) {
            LocalPhotoStore.getCachedTeacherPhoto(schoolId, member)
        } else null,
        member,
        schoolId
    ) {
        if (member != null && schoolId.isNotBlank()) {
            value = LocalPhotoStore.ensureTeacherPhotoBitmapAsync(context, schoolId, member, maxDimPx = 280)
        }
    }

    val previewBitmap = remember(pendingPhotoBase64, existingPhotoBitmap) {
        when (val raw = pendingPhotoBase64) {
            null -> existingPhotoBitmap
            "" -> null
            else -> runCatching {
                val bytes = Base64.decode(raw, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }

    val (launchCamera, launchGallery) = rememberCameraOrGalleryPhotoPicker(
        compressor = { ctx, uri -> StudentPhotoHelper.compressUriToCompactTeacherBase64(ctx, uri) },
        onPhotoBase64 = { b64 -> pendingPhotoBase64 = b64 }
    )

    val quickDesignations = remember(isBn) {
        if (isBn) {
            listOf("প্রধান শিক্ষক", "সহকারী শিক্ষক", "ভারপ্রাপ্ত প্রধান শিক্ষক")
        } else {
            listOf("Head Teacher", "Assistant Teacher", "প্রধান শিক্ষক", "সহকারী শিক্ষক")
        }
    }

    val dialogTitle = titleOverride ?: if (isEditingOtherTeacher) {
        if (isBn) "শিক্ষকের প্রোফাইল এডিট (অ্যাডমিন)" else "Edit Teacher Profile (Admin)"
    } else {
        if (isBn) "আমার শিক্ষক প্রোফাইল (সকল তথ্য ঐচ্ছিক)" else "Edit My Teacher Profile (All Optional)"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = dialogTitle,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isBn) {
                            "ছবি, IPEMIS ID, পদবি ও শ্রেণি শিক্ষক নির্ধারণ করলে প্রোফাইল, আইডি কার্ড ও মার্কশিটে অটোমেটিক যুক্ত হবে।"
                        } else {
                            "Photo, IPEMIS ID, Designation & Class Duty sync automatically to Profiles, Teacher ID Cards & Marksheet signatures."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                // Teacher Photo Picker Card (Preview + Camera + Gallery + Remove)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("teacher_profile_photo_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .size(width = 64.dp, height = 80.dp)
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .clip(RoundedCornerShape(12.dp))
                        ) {
                            if (previewBitmap != null) {
                                Image(
                                    bitmap = previewBitmap,
                                    contentDescription = "Teacher profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = "No teacher photo",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isBn) "শিক্ষকের ছবি (ঐচ্ছিক)" else "Teacher Photo (Optional)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilledTonalButton(
                                    onClick = launchGallery,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("teacher_profile_gallery_button")
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "গ্যালারি" else "Gallery", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = launchCamera,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("teacher_profile_camera_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.CameraAlt,
                                        contentDescription = if (isBn) "ক্যামেরা" else "Camera",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (previewBitmap != null || photoDriveUrl.isNotBlank()) {
                                TextButton(
                                    onClick = {
                                        pendingPhotoBase64 = ""
                                        photoDriveUrl = ""
                                    },
                                    modifier = Modifier.testTag("teacher_profile_remove_photo_button")
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "ছবি মুছুন" else "Clear Photo", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = nameBn,
                    onValueChange = { nameBn = it },
                    label = { Text(if (isBn) "নাম (বাংলা — ঐচ্ছিক)" else "Name in Bangla (Optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .testTag("teacher_profile_name_bn_input")
                )

                OutlinedTextField(
                    value = nameEn,
                    onValueChange = { nameEn = it },
                    label = { Text(if (isBn) "নাম (ইংরেজি — ঐচ্ছিক)" else "Name in English (Optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .testTag("teacher_profile_name_en_input")
                )

                OutlinedTextField(
                    value = ipemisId,
                    onValueChange = { ipemisId = it },
                    label = { Text(if (isBn) "IPEMIS ID (ঐচ্ছিক)" else "IPEMIS ID (Optional)") },
                    placeholder = { Text(if (isBn) "যেমন: 9141107080401" else "e.g. 9141107080401") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .testTag("teacher_profile_ipemis_input")
                )

                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it },
                    label = { Text(if (isBn) "মোবাইল নম্বর (ঐচ্ছিক)" else "Phone Number (Optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .testTag("teacher_profile_phone_input")
                )

                OutlinedTextField(
                    value = designation,
                    onValueChange = { designation = it },
                    label = { Text(if (isBn) "পদবি (ঐচ্ছিক)" else "Designation (Optional)") },
                    placeholder = { Text(if (isBn) "যেমন: প্রধান শিক্ষক / সহকারী শিক্ষক" else "e.g. Head Teacher / Assistant Teacher") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .testTag("teacher_profile_designation_input")
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickDesignations.forEach { preset ->
                        FilterChip(
                            selected = designation.trim().equals(preset, ignoreCase = true),
                            onClick = { designation = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { showClassMenu = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("teacher_profile_class_dropdown")
                    ) {
                        Text(
                            text = if (classTeacherOf.isBlank()) {
                                if (isBn) "শ্রেণি শিক্ষক: কোনোটি নয় (ঐচ্ছিক)" else "Class Teacher Of: None (Optional)"
                            } else {
                                if (isBn) "শ্রেণি শিক্ষক: ${strings.localizeClass(classTeacherOf)}"
                                else "Class Teacher Of: $classTeacherOf"
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = showClassMenu,
                        onDismissRequest = { showClassMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (isBn) "নির্ধারিত নেই (None)" else "None") },
                            onClick = {
                                classTeacherOf = ""
                                showClassMenu = false
                            }
                        )
                        ClassLevels.ALL.forEach { cls ->
                            DropdownMenuItem(
                                text = { Text(strings.localizeClass(cls)) },
                                onClick = {
                                    classTeacherOf = cls
                                    showClassMenu = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = photoDriveUrl,
                    onValueChange = { photoDriveUrl = it },
                    label = { Text(if (isBn) "ছবির লিংক / Google Drive URL (ঐচ্ছিক)" else "Photo Drive Link / URL (Optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .testTag("teacher_profile_photo_url_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        nameEn.trim(),
                        nameBn.trim(),
                        phoneNumber.trim(),
                        designation.trim(),
                        classTeacherOf.trim(),
                        ipemisId.trim(),
                        photoDriveUrl.trim(),
                        pendingPhotoBase64
                    )
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("teacher_profile_save_button")
            ) {
                Text(strings.saveButton)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelButton)
            }
        }
    )
}

/**
 * Shown only for newly registered non-admin teachers whose approvalStatus == PENDING or REJECTED.
 * Legacy teachers without an approvalStatus default to APPROVED and never see this screen.
 */
@Composable
fun PendingApprovalScreen(
    schoolId: String,
    workspace: SchoolWorkspace?,
    member: SchoolTeacherMember?,
    teacherName: String,
    isSyncing: Boolean,
    onSyncNow: () -> Unit,
    onEditProfile: () -> Unit,
    onSwitchSchool: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BN
    val isRejected = member?.normalizedApprovalStatus() == TeacherApprovalStatuses.REJECTED

    Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .testTag("pending_approval_screen")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        color = if (isRejected) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.tertiaryContainer,
                        shape = CircleShape,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.HourglassTop,
                                contentDescription = null,
                                tint = if (isRejected) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    Text(
                        text = if (isRejected) {
                            if (isBn) "অ্যাকাউন্ট অনুমোদন স্থগিত/বাতিল" else "Account Approval Declined"
                        } else {
                            if (isBn) "অ্যাডমিন অনুমোদনের অপেক্ষায়" else "Waiting for Admin Approval"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = if (isRejected) {
                            if (isBn) {
                                "স্কুল অ্যাডমিন আপনার অ্যাকাউন্টটি অনুমোদন করেননি। অনুগ্রহ করে অ্যাডমিনের সাথে যোগাযোগ করুন।"
                            } else {
                                "The school Admin declined this request. Please contact your Head Teacher / Admin."
                            }
                        } else {
                            if (isBn) {
                                "${workspace?.schoolName?.ifBlank { SchoolDefaults.SCHOOL_NAME_BN } ?: SchoolDefaults.SCHOOL_NAME_BN} (কোড: ${workspace?.effectiveDisplaySchoolCode() ?: schoolId})-এর অ্যাডমিন আপনার নতুন শিক্ষক অ্যাকাউন্টটি অনুমোদন করলে অ্যাপটি স্বয়ংক্রিয়ভাবে চালু হয়ে যাবে।"
                            } else {
                                "Your new teacher account for ${workspace?.schoolName?.ifBlank { schoolId } ?: schoolId} is queued for Admin verification. Once approved, your register & marksheet will unlock automatically."
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${if (isBn) "শিক্ষকের নাম" else "Teacher"}: ${member?.effectiveDisplayName()?.ifBlank { teacherName } ?: teacherName}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            if (!member?.phoneNumber.isNullOrBlank()) {
                                Text(
                                    text = "${if (isBn) "মোবাইল" else "Phone"}: ${member?.phoneNumber}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "School ID: $schoolId • Status: ${member?.normalizedApprovalStatus() ?: TeacherApprovalStatuses.PENDING}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Button(
                        onClick = onSyncNow,
                        enabled = !isSyncing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pending_check_status_button")
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBn) "অনুমোদন অবস্থা চেক করুন (Sync)" else "Check Approval Status (Sync)")
                    }

                    FilledTonalButton(
                        onClick = onEditProfile,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pending_edit_profile_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBn) "আমার প্রোফাইল তথ্য লিখুন" else "Edit My Profile Info")
                    }

                    OutlinedButton(
                        onClick = onSwitchSchool,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pending_switch_school_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.menuLogoutSwitch)
                    }
                }
            }
        }
    }
}
