package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassLevels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.example.data.model.CustomFieldDef
import com.example.data.model.CustomFieldTypes
import com.example.data.model.GovtPortalHelper
import com.example.data.model.MessagingPlatforms
import com.example.data.model.SectorOptions
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.data.model.SubjectFieldDef
import com.example.ui.components.CameraPhotoBackgroundDialog
import com.example.ui.components.DocumentScannerDialog
import com.example.ui.components.FlexibleChipSelector
import com.example.ui.components.FlexibleFieldInput
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.LocalPhotoStore
import com.example.util.StudentPhotoHelper
import com.example.util.rememberCameraOrGalleryPhotoPicker
import com.example.util.rememberContactPhonePicker

@Composable
fun FixedCoreSectionFields(
    student: StudentRecord,
    expandAllDetails: Boolean,
    schoolId: String = "",
    customFields: List<CustomFieldDef> = emptyList(),
    customDropdownOptions: Map<String, List<String>> = emptyMap(),
    isAdmin: Boolean = true,
    canEditProfile: Boolean = isAdmin,
    offlineScannerEnabled: Boolean = true,
    onAddCustomDropdownOption: (fieldId: String, label: String, newOption: String) -> Unit = { _, _, _ -> },
    pendingPhotoBase64: String? = null,
    pendingPhotoDeleted: Boolean = false,
    onPhotoChanged: (base64: String?, deleted: Boolean) -> Unit = { _, _ -> },
    onOpenQrInPortalBrowser: (url: String, updatedStudent: StudentRecord) -> Unit = { _, _ -> },
    onChange: (StudentRecord) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var remoteDriveBitmap by remember(student.id, student.drivePhotoFileId, pendingPhotoDeleted, pendingPhotoBase64) {
        mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
    }
    val cachedLocalBitmap = remember(schoolId, student.id, pendingPhotoBase64, pendingPhotoDeleted) {
        when {
            pendingPhotoDeleted || !pendingPhotoBase64.isNullOrBlank() || schoolId.isBlank() -> null
            else -> LocalPhotoStore.getCachedFullStudentPhoto(schoolId, student)
        }
    }
    val localPhotoBitmap by produceState(
        cachedLocalBitmap,
        schoolId,
        student.id,
        pendingPhotoBase64,
        pendingPhotoDeleted,
        student.photoBase64
    ) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            when {
                pendingPhotoDeleted -> null
                !pendingPhotoBase64.isNullOrBlank() -> StudentPhotoHelper.decodeBase64ToImageBitmap(pendingPhotoBase64)
                schoolId.isNotBlank() -> LocalPhotoStore.loadStudentPhotoBitmap(context, schoolId, student)
                else -> StudentPhotoHelper.decodeBase64ToImageBitmap(student.photoBase64)
            }
        }
    }
    LaunchedEffect(schoolId, student.id, student.drivePhotoFileId, localPhotoBitmap, pendingPhotoDeleted) {
        if (!pendingPhotoDeleted && localPhotoBitmap == null && schoolId.isNotBlank() && student.drivePhotoFileId.isNotBlank()) {
            remoteDriveBitmap = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                LocalPhotoStore.ensureStudentPhotoBitmapAsync(context, schoolId, student)
            }
        }
    }
    val photoBitmap = if (pendingPhotoDeleted) null else (localPhotoBitmap ?: remoteDriveBitmap)
    var pendingCameraUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val applySelectedPhotoBase64: (String) -> Unit = { encoded ->
        if (schoolId.isNotBlank()) {
            onPhotoChanged(encoded, false)
            if (student.id.isNotBlank()) {
                LocalPhotoStore.saveStudentPhotoBase64(context, schoolId, student, encoded)
            }
            onChange(student.copy(photoBase64 = ""))
        } else {
            onChange(student.copy(photoBase64 = encoded))
        }
    }
    val applySelectedMasterPhotoBytes: (ByteArray, String) -> Unit = { hdBytes, compactFallbackB64 ->
        if (schoolId.isNotBlank()) {
            val hdB64 = android.util.Base64.encodeToString(hdBytes, android.util.Base64.NO_WRAP)
            onPhotoChanged(hdB64, false)
            if (student.id.isNotBlank()) {
                LocalPhotoStore.saveStudentPhotoBytes(context, schoolId, student, hdBytes)
            }
            onChange(student.copy(photoBase64 = ""))
        } else if (compactFallbackB64.isNotBlank()) {
            onChange(student.copy(photoBase64 = compactFallbackB64))
        }
    }
    val photoPickerActions = rememberCameraOrGalleryPhotoPicker(
        onCameraPhotoUriCaptured = { uri -> pendingCameraUri = uri },
        onGalleryPhotoUriPicked = { uri -> pendingCameraUri = uri },
        onPhotoBase64 = applySelectedPhotoBase64
    )
    val launchContactPicker = rememberContactPhonePicker { pickedPhone ->
        onChange(student.copy(guardianPhone = pickedPhone))
    }
    var showDocumentScanner by remember { mutableStateOf(false) }
    var showGovtProfileCard by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("editor_unique_student_id")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Unique Student ID",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = student.uniqueStudentId.ifBlank { "Auto-assigned on save (STU_${student.academicYear}_XXX)" },
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(width = 66.dp, height = 88.dp)
                ) {
                    if (photoBitmap != null) {
                        androidx.compose.foundation.Image(
                            bitmap = photoBitmap,
                            contentDescription = "Student passport photo",
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                    } else {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Text("3:4\nPhoto", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = strings.passportPhotoTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Crisp 600×750 HD portrait (200–300 KB) with background studio, cached locally & synced to Google Drive.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(
                            onClick = { photoPickerActions.launchCamera() },
                            enabled = canEditProfile,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("editor_camera_photo_button")
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = strings.captureWithCamera, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Camera", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = { photoPickerActions.launchGallery() },
                            enabled = canEditProfile,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("editor_pick_photo_button")
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = strings.chooseFromGallery, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Gallery", style = MaterialTheme.typography.labelSmall)
                        }
                        if (photoBitmap != null && canEditProfile) {
                            IconButton(
                                onClick = {
                                    if (schoolId.isNotBlank()) {
                                        LocalPhotoStore.deleteStudentPhoto(context, schoolId, student)
                                        onPhotoChanged(null, true)
                                    }
                                    onChange(student.copy(photoBase64 = ""))
                                }
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Remove photo", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        if (canEditProfile && offlineScannerEnabled) {
            val isBnScan = LocalAppLanguage.current == AppLanguage.BN
            FilledTonalButton(
                onClick = { showDocumentScanner = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("editor_scan_document_button")
            ) {
                Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isBnScan) "📷 কাগজ স্ক্যান করে তথ্য বসান" else "📷 Scan Document to Fill Info (BRN / NID)",
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isTwoCol = maxWidth >= 600.dp
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val nameBnInput: @Composable (Modifier) -> Unit = { mod ->
                    FlexibleFieldInput(
                        fieldKey = "fixed_name_bn",
                        badgeLabel = "Fixed",
                        label = if (strings.language == com.example.ui.i18n.AppLanguage.BN) {
                            "শিক্ষার্থীর নাম (বাংলা)"
                        } else {
                            "Student Name (Bangla / বাংলা নাম)"
                        },
                        value = student.studentNameBn,
                        onValueChange = { onChange(student.copy(studentNameBn = it)) },
                        detailNote = student.noteForKey("fixed_name_bn"),
                        onDetailNoteChange = { onChange(student.withNoteForKey("fixed_name_bn", it)) },
                        forceExpandDetail = expandAllDetails,
                        placeholder = "যেমন: নুসরাত জাহান মিম",
                        required = true,
                        allowClear = false,
                        modifier = mod
                    )
                }
                val nameEnInput: @Composable (Modifier) -> Unit = { mod ->
                    FlexibleFieldInput(
                        fieldKey = "fixed_name_en",
                        badgeLabel = "Fixed",
                        label = if (strings.language == com.example.ui.i18n.AppLanguage.BN) {
                            "শিক্ষার্থীর নাম (ইংরেজি - ঐচ্ছিক)"
                        } else {
                            "Student Name (English — Optional)"
                        },
                        value = student.studentNameEn,
                        onValueChange = { onChange(student.copy(studentNameEn = it)) },
                        detailNote = student.noteForKey("fixed_name_en"),
                        onDetailNoteChange = { onChange(student.withNoteForKey("fixed_name_en", it)) },
                        forceExpandDetail = expandAllDetails,
                        placeholder = "e.g. Nusrat Jahan Mim (Optional)",
                        modifier = mod
                    )
                }
                val fatherInput: @Composable (Modifier) -> Unit = { mod ->
                    FlexibleFieldInput(
                        fieldKey = "fixed_father",
                        badgeLabel = "Fixed",
                        label = "Father's Name",
                        value = student.fatherNameEn,
                        onValueChange = { onChange(student.copy(fatherNameEn = it)) },
                        detailNote = student.noteForKey("fixed_father"),
                        onDetailNoteChange = { onChange(student.withNoteForKey("fixed_father", it)) },
                        forceExpandDetail = expandAllDetails,
                        placeholder = "Father's full name",
                        modifier = mod
                    )
                }
                val motherInput: @Composable (Modifier) -> Unit = { mod ->
                    FlexibleFieldInput(
                        fieldKey = "fixed_mother",
                        badgeLabel = "Fixed",
                        label = "Mother's Name",
                        value = student.motherNameEn,
                        onValueChange = { onChange(student.copy(motherNameEn = it)) },
                        detailNote = student.noteForKey("fixed_mother"),
                        onDetailNoteChange = { onChange(student.withNoteForKey("fixed_mother", it)) },
                        forceExpandDetail = expandAllDetails,
                        placeholder = "Mother's full name",
                        modifier = mod
                    )
                }
                val dobInput: @Composable (Modifier) -> Unit = { mod ->
                    FlexibleFieldInput(
                        fieldKey = "fixed_dob",
                        badgeLabel = "Fixed",
                        label = "Date of Birth",
                        value = student.dateOfBirth,
                        onValueChange = { onChange(student.copy(dateOfBirth = it)) },
                        detailNote = student.noteForKey("fixed_dob"),
                        onDetailNoteChange = { onChange(student.withNoteForKey("fixed_dob", it)) },
                        forceExpandDetail = expandAllDetails,
                        placeholder = "DD/MM/YYYY",
                        modifier = mod
                    )
                }
                val phoneRowInput: @Composable (Modifier) -> Unit = { mod ->
                    Row(
                        modifier = mod,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        FlexibleFieldInput(
                            fieldKey = "fixed_phone",
                            badgeLabel = "Fixed",
                            label = strings.phoneNumberLabel,
                            value = student.guardianPhone,
                            onValueChange = { onChange(student.copy(guardianPhone = it)) },
                            detailNote = student.noteForKey("fixed_phone"),
                            onDetailNoteChange = { onChange(student.withNoteForKey("fixed_phone", it)) },
                            forceExpandDetail = expandAllDetails,
                            placeholder = "01XXXXXXXXX",
                            keyboardType = KeyboardType.Phone,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = launchContactPicker,
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .height(54.dp)
                                .testTag("editor_pick_contact_phone")
                        ) {
                            Icon(Icons.Rounded.Contacts, contentDescription = strings.pickFromContacts, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (isTwoCol) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        nameBnInput(Modifier.weight(1f))
                        nameEnInput(Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        fatherInput(Modifier.weight(1f))
                        motherInput(Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        dobInput(Modifier.weight(1f))
                        phoneRowInput(Modifier.weight(1f))
                    }
                } else {
                    nameBnInput(Modifier.fillMaxWidth())
                    nameEnInput(Modifier.fillMaxWidth())
                    fatherInput(Modifier.fillMaxWidth())
                    motherInput(Modifier.fillMaxWidth())
                    dobInput(Modifier.fillMaxWidth())
                    phoneRowInput(Modifier.fillMaxWidth())
                }
            }
        }
        val isBnEditor = LocalAppLanguage.current == AppLanguage.BN
        val activeMsgPlatform = student.resolvedMessagingPlatform()
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (isBnEditor) {
                        "এই নম্বরে বার্তা ও রেজাল্ট শেয়ার মাধ্যম"
                    } else {
                        "Messaging & Result Share App for This Number"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    MessagingPlatforms.ALL.forEachIndexed { idx, platform ->
                        val selected = activeMsgPlatform == platform
                        SegmentedButton(
                            selected = selected,
                            onClick = { onChange(student.copy(guardianMessagingApp = platform)) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = idx,
                                count = MessagingPlatforms.ALL.size
                            ),
                            modifier = Modifier.testTag("editor_messaging_${platform.lowercase()}")
                        ) {
                            Text(
                                text = MessagingPlatforms.displayLabel(platform, isBnEditor),
                                maxLines = 1
                            )
                        }
                    }
                }
                if (activeMsgPlatform == MessagingPlatforms.IMO) {
                    Text(
                        text = if (isBnEditor) {
                            "নোট: রেজাল্ট/বার্তা শেয়ারের সময় নম্বর ক্লিপবোর্ডে কপি হয়ে সরাসরি imo খুলবে।"
                        } else {
                            "Note: Sharing copies this phone number and opens imo directly."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        FlexibleFieldInput(
            fieldKey = "fixed_address",
            badgeLabel = "Fixed",
            label = "Address",
            value = student.effectiveAddress(),
            onValueChange = { onChange(student.copy(address = it)) },
            detailNote = student.noteForKey("fixed_address"),
            onDetailNoteChange = { onChange(student.withNoteForKey("fixed_address", it)) },
            forceExpandDetail = expandAllDetails,
            placeholder = "Village/Para, Union, Upazila & District",
            singleLine = false,
            maxLines = 3
        )
        FlexibleFieldInput(
            fieldKey = StudentRecord.OVERVIEW_COMMENT_KEY,
            badgeLabel = "Overview",
            label = strings.profileOverviewCommentTitle,
            value = student.overviewComment(),
            onValueChange = { onChange(student.withOverviewComment(it)) },
            detailNote = "",
            onDetailNoteChange = {},
            forceExpandDetail = false,
            placeholder = strings.profileOverviewCommentHint,
            singleLine = false,
            maxLines = 4
        )

        val isBnProfile = LocalAppLanguage.current == AppLanguage.BN
        val filledGovtCount = remember(student, customFields) {
            GovtPortalHelper.PRESET_FIELDS.count { spec ->
                GovtPortalHelper.resolveFieldValue(student, spec, customFields).isNotBlank()
            }
        }
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBnProfile) "সরকারি পোর্টাল, পারিবারিক ও অতিরিক্ত তথ্য" else "Govt Portal, Family & Guidance Fields",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isBnProfile) {
                                "$filledGovtCount/${GovtPortalHelper.PRESET_FIELDS.size}টি তথ্য পূরণকৃত (BRN, NID, MFS, ঠিকানা ও শিফট)"
                            } else {
                                "$filledGovtCount/${GovtPortalHelper.PRESET_FIELDS.size} fields filled (BRN, NID, MFS, Address & Notes)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { showGovtProfileCard = !showGovtProfileCard },
                        modifier = Modifier.testTag("editor_toggle_govt_fields")
                    ) {
                        Icon(
                            imageVector = if (showGovtProfileCard) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (showGovtProfileCard) "Collapse govt portal fields" else "Expand govt portal fields"
                        )
                    }
                }

                AnimatedVisibility(visible = showGovtProfileCard) {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isGovtTwoCol = maxWidth >= 560.dp
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            val groupedSpecs = remember {
                                GovtPortalHelper.PRESET_FIELDS
                                    .filter { it.id != "cf_govt_shift" } // Shift is in Yearly Class/Roll directly
                                    .groupBy { it.category }
                            }
                            groupedSpecs.forEach { (category, specs) ->
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = category,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                                @Composable
                                fun renderPortalSpec(spec: com.example.data.model.GovtPortalFieldSpec, fieldMod: Modifier) {
                                    val label = spec.label(isBnProfile)
                                    val value = GovtPortalHelper.resolveFieldValue(student, spec, customFields)
                                    val dropdownOpts = GovtPortalHelper.mergedDropdownOptions(spec.id, label, customDropdownOptions)
                                    val extensible = isAdmin && GovtPortalHelper.isExtensibleDropdownField(spec.id, label)
                                    if (dropdownOpts != null) {
                                        Box(modifier = fieldMod) {
                                            GovtCustomFieldDropdown(
                                                fieldKey = spec.id,
                                                label = label,
                                                value = value,
                                                options = dropdownOpts,
                                                canAddCustomOption = extensible,
                                                onAddCustomOption = { newOpt ->
                                                    onAddCustomDropdownOption(spec.id, label, newOpt)
                                                },
                                                onSelect = { newVal ->
                                                    onChange(GovtPortalHelper.withPortalFieldUpdated(student, spec, newVal, customFields))
                                                }
                                            )
                                        }
                                    } else {
                                        OutlinedTextField(
                                            value = value,
                                            onValueChange = { raw ->
                                                val cleaned = if (spec.fieldType == CustomFieldTypes.NUMBER) {
                                                    raw.filter { it.isDigit() }
                                                } else raw
                                                onChange(GovtPortalHelper.withPortalFieldUpdated(student, spec, cleaned, customFields))
                                            },
                                            label = { Text(label) },
                                            singleLine = spec.id !in setOf("cf_govt_weaknesses", "cf_govt_improvement_notes"),
                                            maxLines = if (spec.id in setOf("cf_govt_weaknesses", "cf_govt_improvement_notes")) 3 else 1,
                                            modifier = fieldMod.testTag("editor_${spec.id}")
                                        )
                                    }
                                }

                                val multiLineIds = setOf("cf_govt_weaknesses", "cf_govt_improvement_notes")
                                val singleSpecs = specs.filter { it.id !in multiLineIds }
                                val wideSpecs = specs.filter { it.id in multiLineIds }
                                if (isGovtTwoCol) {
                                    singleSpecs.chunked(2).forEach { pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            pair.forEach { spec -> renderPortalSpec(spec, Modifier.weight(1f)) }
                                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                    wideSpecs.forEach { spec -> renderPortalSpec(spec, Modifier.fillMaxWidth()) }
                                } else {
                                    specs.forEach { spec -> renderPortalSpec(spec, Modifier.fillMaxWidth()) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDocumentScanner) {
        DocumentScannerDialog(
            student = student,
            onDismiss = { showDocumentScanner = false },
            onApplyToStudent = { updatedStudent ->
                showDocumentScanner = false
                onChange(updatedStudent)
            },
            onOpenQrInPortalBrowser = { qrUrl, updatedStudent ->
                showDocumentScanner = false
                onChange(updatedStudent)
                onOpenQrInPortalBrowser(qrUrl, updatedStudent)
            }
        )
    }

    val capturedUri = pendingCameraUri
    if (capturedUri != null) {
        CameraPhotoBackgroundDialog(
            capturedUri = capturedUri,
            onSelectPhotoBase64 = { selectedBase64 ->
                pendingCameraUri = null
                applySelectedPhotoBase64(selectedBase64)
            },
            onSelectMasterPhotoBytes = { hdBytes, compactFallbackB64 ->
                pendingCameraUri = null
                applySelectedMasterPhotoBytes(hdBytes, compactFallbackB64)
            },
            onDismiss = { pendingCameraUri = null }
        )
    }
}

@Composable
fun YearlySectionFields(
    student: StudentRecord,
    expandAllDetails: Boolean,
    onChange: (StudentRecord) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FlexibleChipSelector(
            fieldKey = "yearly_year",
            badgeLabel = "Yearly",
            label = "Calendar Academic Year",
            options = SectorOptions.academicYears.map { it.toString() },
            selectedValue = student.academicYear.toString(),
            onSelect = { yearStr ->
                onChange(student.copy(academicYear = yearStr.toLongOrNull() ?: 2026L))
            },
            detailNote = student.noteForKey("yearly_year"),
            onDetailNoteChange = { onChange(student.withNoteForKey("yearly_year", it)) },
            forceExpandDetail = expandAllDetails,
            required = true,
            allowDeselect = false
        )
        FlexibleChipSelector(
            fieldKey = "yearly_class",
            badgeLabel = "Yearly",
            label = "Class Name",
            options = ClassLevels.ALL,
            selectedValue = student.classLevel,
            onSelect = { onChange(student.copy(classLevel = it)) },
            detailNote = student.noteForKey("yearly_class"),
            onDetailNoteChange = { onChange(student.withNoteForKey("yearly_class", it)) },
            forceExpandDetail = expandAllDetails,
            required = true,
            allowDeselect = false
        )
        GovtCustomFieldDropdown(
            fieldKey = "cf_govt_shift",
            label = if (LocalAppLanguage.current == AppLanguage.BN) "শিফট (১ম / ২য় শিফট)" else "School Shift (2-Shift School — No Section)",
            value = student.shiftLabel(),
            options = GovtPortalHelper.SHIFT_OPTIONS,
            canAddCustomOption = false,
            onSelect = { onChange(student.withCustomValue("cf_govt_shift", it)) }
        )
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isTwoCol = maxWidth >= 600.dp
            val rollInput: @Composable (Modifier) -> Unit = { mod ->
                FlexibleFieldInput(
                    fieldKey = "yearly_roll",
                    badgeLabel = "Yearly",
                    label = "Roll Number",
                    value = student.rollNumber,
                    onValueChange = { onChange(student.copy(rollNumber = it)) },
                    detailNote = student.noteForKey("yearly_roll"),
                    onDetailNoteChange = { onChange(student.withNoteForKey("yearly_roll", it)) },
                    forceExpandDetail = expandAllDetails,
                    placeholder = "e.g. 01",
                    keyboardType = KeyboardType.Number,
                    required = true,
                    allowClear = false,
                    modifier = mod
                )
            }
            val nextRollInput: @Composable (Modifier) -> Unit = { mod ->
                FlexibleFieldInput(
                    fieldKey = "yearly_next_roll",
                    badgeLabel = "Yearly",
                    label = "Next Year Roll / Position (31 Dec Auto)",
                    value = student.nextYearRollNumber,
                    onValueChange = { onChange(student.copy(nextYearRollNumber = it)) },
                    detailNote = student.noteForKey("yearly_next_roll"),
                    onDetailNoteChange = { onChange(student.withNoteForKey("yearly_next_roll", it)) },
                    forceExpandDetail = expandAllDetails,
                    placeholder = "Optional new serial for ${student.academicYear + 1}",
                    keyboardType = KeyboardType.Number,
                    modifier = mod
                )
            }
            if (isTwoCol) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rollInput(Modifier.weight(1f))
                    nextRollInput(Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    rollInput(Modifier.fillMaxWidth())
                    nextRollInput(Modifier.fillMaxWidth())
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FlexibleFieldInput(
                fieldKey = "yearly_working_days",
                badgeLabel = "Yearly",
                label = "Working Days",
                value = if (student.totalSchoolDays == 0L) "" else student.totalSchoolDays.toString(),
                onValueChange = { raw ->
                    val v = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L
                    onChange(student.copy(totalSchoolDays = v.coerceIn(0L, 366L)))
                },
                detailNote = student.noteForKey("yearly_attendance"),
                onDetailNoteChange = { onChange(student.withNoteForKey("yearly_attendance", it)) },
                forceExpandDetail = expandAllDetails,
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f)
            )
            FlexibleFieldInput(
                fieldKey = "yearly_days_present",
                badgeLabel = "Yearly",
                label = "Days Present",
                value = if (student.daysPresent == 0L) "" else student.daysPresent.toString(),
                onValueChange = { raw ->
                    val v = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L
                    onChange(student.copy(daysPresent = v.coerceIn(0L, 366L)))
                },
                detailNote = student.noteForKey("yearly_days_present"),
                onDetailNoteChange = { onChange(student.withNoteForKey("yearly_days_present", it)) },
                forceExpandDetail = expandAllDetails,
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f)
            )
        }
        FlexibleChipSelector(
            fieldKey = "yearly_promotion",
            badgeLabel = "Yearly",
            label = "Promotion Status",
            options = SectorOptions.promotionStatuses,
            selectedValue = student.promotionStatus,
            onSelect = { onChange(student.copy(promotionStatus = it)) },
            detailNote = student.noteForKey("yearly_promotion"),
            onDetailNoteChange = { onChange(student.withNoteForKey("yearly_promotion", it)) },
            forceExpandDetail = expandAllDetails,
            allowDeselect = false
        )
    }
}

@Composable
fun SubjectsSectionFields(
    student: StudentRecord,
    subjects: List<SubjectDefinition>,
    expandAllDetails: Boolean,
    isAdmin: Boolean = true,
    onChange: (StudentRecord) -> Unit,
    onRequestAddSubject: () -> Unit,
    onRequestEditSubject: (SubjectDefinition) -> Unit,
    onRequestDeleteSubject: (SubjectDefinition) -> Unit,
    onRequestAddSubjectField: (SubjectDefinition) -> Unit,
    onRequestEditSubjectField: (SubjectDefinition, SubjectFieldDef) -> Unit,
    onRequestDeleteSubjectField: (SubjectDefinition, String) -> Unit
) {
    var showAllSubjects by remember { mutableStateOf(false) }
    val visibleSubjects = remember(subjects, student.classLevel, showAllSubjects) {
        if (showAllSubjects) subjects
        else subjects.filter { it.appliesToClass(student.classLevel) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = showAllSubjects,
                onClick = { showAllSubjects = !showAllSubjects },
                label = { Text(if (showAllSubjects) "Showing All (${subjects.size})" else "For ${student.classLevel} (${visibleSubjects.size})") }
            )
            if (isAdmin) {
                Button(
                    onClick = onRequestAddSubject,
                    modifier = Modifier.testTag("editor_add_subject_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Subject")
                }
            }
        }

        if (visibleSubjects.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "No subjects configured for ${student.classLevel} yet.",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tap 'Add Subject' above (or open the Subjects & Fields menu) to create subjects for ${student.classLevel} and their assessment fields. All students in ${student.classLevel} inherit them automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            visibleSubjects.forEach { subject ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(subject.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${subject.gradeScope} • ${subject.fields.size} field(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isAdmin) {
                                Row {
                                    IconButton(onClick = { onRequestEditSubject(subject) }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit ${subject.name}", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onRequestDeleteSubject(subject) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete ${subject.name}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        if (subject.fields.isEmpty()) {
                            Text(
                                text = "No assessment fields created inside ${subject.name} yet. Tap '+' below to add fields.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            subject.fields.forEach { field ->
                                val noteKey = "sf_${subject.id}__${field.fieldId}"
                                val curValue = student.subjectValue(subject.id, field.fieldId)
                                val suffix = if (field.fieldType == CustomFieldTypes.NUMBER && field.maxMarks > 0) " / ${field.maxMarks}" else ""

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    when (field.fieldType) {
                                        CustomFieldTypes.LEVEL -> FlexibleChipSelector(
                                            fieldKey = noteKey,
                                            badgeLabel = subject.name.take(8),
                                            label = field.label,
                                            options = CustomFieldTypes.SKILL_LEVEL_OPTIONS,
                                            selectedValue = curValue,
                                            onSelect = { onChange(student.withSubjectValue(subject.id, field.fieldId, it)) },
                                            detailNote = student.noteForKey(noteKey),
                                            onDetailNoteChange = { onChange(student.withNoteForKey(noteKey, it)) },
                                            forceExpandDetail = expandAllDetails
                                        )
                                        CustomFieldTypes.YES_NO -> FlexibleChipSelector(
                                            fieldKey = noteKey,
                                            badgeLabel = subject.name.take(8),
                                            label = field.label,
                                            options = listOf("Yes", "No"),
                                            selectedValue = curValue,
                                            onSelect = { onChange(student.withSubjectValue(subject.id, field.fieldId, it)) },
                                            detailNote = student.noteForKey(noteKey),
                                            onDetailNoteChange = { onChange(student.withNoteForKey(noteKey, it)) },
                                            forceExpandDetail = expandAllDetails
                                        )
                                        else -> FlexibleFieldInput(
                                            fieldKey = noteKey,
                                            badgeLabel = subject.name.take(8),
                                            label = "${field.label}$suffix",
                                            value = curValue,
                                            onValueChange = { raw ->
                                                val cleaned = if (field.fieldType == CustomFieldTypes.NUMBER) {
                                                    raw.filter { it.isDigit() || it == '.' }
                                                } else raw
                                                onChange(student.withSubjectValue(subject.id, field.fieldId, cleaned))
                                            },
                                            detailNote = student.noteForKey(noteKey),
                                            onDetailNoteChange = { onChange(student.withNoteForKey(noteKey, it)) },
                                            forceExpandDetail = expandAllDetails,
                                            keyboardType = if (field.fieldType == CustomFieldTypes.NUMBER) KeyboardType.Decimal else KeyboardType.Text
                                        )
                                    }
                                    if (isAdmin) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            IconButton(
                                                onClick = { onRequestEditSubjectField(subject, field) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Rounded.Edit, contentDescription = "Rename ${field.label}", modifier = Modifier.size(15.dp))
                                            }
                                            IconButton(
                                                onClick = { onRequestDeleteSubjectField(subject, field.fieldId) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Remove ${field.label}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (isAdmin) {
                            OutlinedButton(
                                onClick = { onRequestAddSubjectField(subject) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_add_field_${subject.id}")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Field to ${subject.name}")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FlexibleCategorySectionFields(
    student: StudentRecord,
    customFields: List<CustomFieldDef>,
    expandAllDetails: Boolean,
    customDropdownOptions: Map<String, List<String>> = emptyMap(),
    isAdmin: Boolean = true,
    onAddCustomDropdownOption: (fieldId: String, label: String, newOption: String) -> Unit = { _, _, _ -> },
    onChange: (StudentRecord) -> Unit,
    onRequestAddCustomField: () -> Unit,
    onRequestEditCustomField: (CustomFieldDef) -> Unit,
    onRequestDeleteCustomField: (CustomFieldDef) -> Unit
) {
    val grouped = remember(customFields) { customFields.groupBy { it.category } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (isAdmin) {
            Button(
                onClick = onRequestAddCustomField,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_add_custom_field_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Create Flexible Field in Any Category")
            }
        }

        if (customFields.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "No extra fields created yet. Tap the button above to create flexible fields under Birth & Health, Stipend, Family, or any custom category you want — nothing is forced!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            grouped.forEach { (category, fieldsInCategory) ->
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = category,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                fieldsInCategory.forEach { cf ->
                    val noteKey = "cf_${cf.id}"
                    val curValue = student.customValue(cf.id)
                    val dropdownOptions = GovtPortalHelper.mergedDropdownOptions(cf.id, cf.label, customDropdownOptions)
                    val extensible = isAdmin && GovtPortalHelper.isExtensibleDropdownField(cf.id, cf.label)

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (dropdownOptions != null) {
                            GovtCustomFieldDropdown(
                                fieldKey = noteKey,
                                label = cf.label,
                                value = curValue,
                                options = dropdownOptions,
                                canAddCustomOption = extensible,
                                onAddCustomOption = { newOpt ->
                                    onAddCustomDropdownOption(cf.id, cf.label, newOpt)
                                },
                                onSelect = { onChange(student.withCustomValue(cf.id, it)) }
                            )
                        } else if (cf.fieldType == CustomFieldTypes.YES_NO) {
                            FlexibleChipSelector(
                                fieldKey = noteKey,
                                badgeLabel = cf.category.take(8),
                                label = cf.label,
                                options = listOf("Yes", "No", "Pending"),
                                selectedValue = curValue,
                                onSelect = { onChange(student.withCustomValue(cf.id, it)) },
                                detailNote = student.noteForKey(noteKey),
                                onDetailNoteChange = { onChange(student.withNoteForKey(noteKey, it)) },
                                forceExpandDetail = expandAllDetails
                            )
                        } else {
                            FlexibleFieldInput(
                                fieldKey = noteKey,
                                badgeLabel = cf.category.take(8),
                                label = cf.label,
                                value = curValue,
                                onValueChange = { raw ->
                                    val cleaned = if (cf.fieldType == CustomFieldTypes.NUMBER) {
                                        raw.filter { it.isDigit() || it == '.' }
                                    } else raw
                                    onChange(student.withCustomValue(cf.id, cleaned))
                                },
                                detailNote = student.noteForKey(noteKey),
                                onDetailNoteChange = { onChange(student.withNoteForKey(noteKey, it)) },
                                forceExpandDetail = expandAllDetails,
                                keyboardType = if (cf.fieldType == CustomFieldTypes.NUMBER) KeyboardType.Decimal else KeyboardType.Text
                            )
                        }
                        if (isAdmin) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                IconButton(
                                    onClick = { onRequestEditCustomField(cf) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit ${cf.label}", modifier = Modifier.size(15.dp))
                                }
                                IconButton(
                                    onClick = { onRequestDeleteCustomField(cf) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete ${cf.label}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GovtCustomFieldDropdown(
    fieldKey: String,
    label: String,
    value: String,
    options: List<String>,
    canAddCustomOption: Boolean = false,
    onAddCustomOption: (String) -> Unit = {},
    onSelect: (String) -> Unit
) {
    val isBangla = LocalAppLanguage.current == AppLanguage.BN
    var expanded by remember { mutableStateOf(false) }
    var customMode by remember(fieldKey, value) {
        mutableStateOf(value.isNotBlank() && options.none { it.equals(value.trim(), ignoreCase = true) })
    }
    var showAddOptionDialog by remember { mutableStateOf(false) }
    var newOptionInput by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                label = { Text(label) },
                placeholder = { Text(if (isBangla) "নির্বাচন করুন" else "Select option") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("dropdown_$fieldKey")
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { opt ->
                    DropdownMenuItem(
                        text = { Text(opt) },
                        onClick = {
                            customMode = false
                            expanded = false
                            onSelect(opt)
                        }
                    )
                }
                HorizontalDivider()
                if (canAddCustomOption) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (isBangla) "+ নতুন যোগ করুন (+ Add Custom)" else "+ Add Custom Option",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            expanded = false
                            newOptionInput = ""
                            showAddOptionDialog = true
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(if (isBangla) "অন্যান্য লিখুন..." else "Enter one-time custom value...") },
                    onClick = {
                        customMode = true
                        expanded = false
                    }
                )
            }
        }
        if (customMode) {
            OutlinedTextField(
                value = value,
                onValueChange = onSelect,
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showAddOptionDialog) {
        AlertDialog(
            onDismissRequest = { showAddOptionDialog = false },
            title = {
                Text(
                    text = if (isBangla) "নতুন ড্রপডাউন অপশন যোগ করুন" else "Add Permanent Dropdown Option",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBangla) {
                            "'$label'-এর তালিকায় স্থায়ীভাবে নতুন অপশন যোগ হবে এবং সব শিক্ষার্থীর জন্য দেখাবে।"
                        } else {
                            "Saves a new option permanently to '$label' for all students across the school."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newOptionInput,
                        onValueChange = { newOptionInput = it },
                        label = { Text(if (isBangla) "নতুন অপশনের নাম" else "Option Label") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_custom_dropdown_option_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newOptionInput.trim()
                        if (trimmed.isNotBlank()) {
                            onAddCustomOption(trimmed)
                            onSelect(trimmed)
                            customMode = false
                            showAddOptionDialog = false
                        }
                    },
                    enabled = newOptionInput.isNotBlank(),
                    modifier = Modifier.testTag("confirm_add_custom_dropdown_option")
                ) {
                    Text(if (isBangla) "যোগ ও নির্বাচন করুন" else "Add & Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddOptionDialog = false }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }
}
