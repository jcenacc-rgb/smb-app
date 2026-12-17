package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.GovtPortalHelper
import com.example.data.model.StudentRecord
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.DocumentOcrParser
import com.example.util.ExtractedDocumentFields
import com.example.util.ScanDocumentType
import com.example.util.rememberCameraOrGalleryPhotoPicker
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentScannerDialog(
    student: StudentRecord,
    onDismiss: () -> Unit,
    onApplyToStudent: (StudentRecord) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isBangla = LocalAppLanguage.current == AppLanguage.BN

    var selectedDocType by remember { mutableStateOf(ScanDocumentType.BIRTH_REG) }
    var isScanning by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var previewResult by remember { mutableStateOf<ExtractedDocumentFields?>(null) }

    // Editable Admin verification preview fields
    var brnText by remember { mutableStateOf("") }
    var nidText by remember { mutableStateOf("") }
    var dobText by remember { mutableStateOf("") }
    var mobileText by remember { mutableStateOf("") }
    var nameEnText by remember { mutableStateOf("") }
    var fatherNameText by remember { mutableStateOf("") }
    var motherNameText by remember { mutableStateOf("") }

    var applyBrn by remember { mutableStateOf(false) }
    var applyNid by remember { mutableStateOf(false) }
    var applyDob by remember { mutableStateOf(false) }
    var applyMobile by remember { mutableStateOf(false) }
    var applyNameEn by remember { mutableStateOf(false) }
    var applyFatherName by remember { mutableStateOf(false) }
    var applyMotherName by remember { mutableStateOf(false) }
    var showRawOcr by remember { mutableStateOf(false) }

    val startOcrScan: (android.net.Uri) -> Unit = { uri ->
        isScanning = true
        scanError = null
        scope.launch {
            val res = DocumentOcrParser.scanDocumentUri(context, uri, selectedDocType)
            isScanning = false
            res.onSuccess { extracted ->
                previewResult = extracted
                brnText = extracted.brn17
                nidText = extracted.nidNumber
                dobText = extracted.dobDmy
                mobileText = extracted.mobile11
                nameEnText = extracted.englishName
                fatherNameText = extracted.fatherNameEn
                motherNameText = extracted.motherNameEn

                applyBrn = extracted.brn17.isNotBlank() && selectedDocType == ScanDocumentType.BIRTH_REG
                applyNid = extracted.nidNumber.isNotBlank() &&
                    (selectedDocType == ScanDocumentType.FATHER_NID || selectedDocType == ScanDocumentType.MOTHER_NID)
                applyDob = extracted.dobDmy.isNotBlank()
                applyMobile = extracted.mobile11.isNotBlank()
                applyNameEn = extracted.englishName.isNotBlank() &&
                    (selectedDocType == ScanDocumentType.BIRTH_REG || selectedDocType == ScanDocumentType.MOBILE_GENERAL)
                applyFatherName = extracted.fatherNameEn.isNotBlank() && selectedDocType == ScanDocumentType.BIRTH_REG
                applyMotherName = extracted.motherNameEn.isNotBlank() && selectedDocType == ScanDocumentType.BIRTH_REG
            }.onFailure { err ->
                scanError = err.message ?: if (isBangla) "কাগজ স্ক্যান করা যায়নি।" else "Could not scan document."
            }
        }
    }

    val pickerActions = rememberCameraOrGalleryPhotoPicker(
        onCameraPhotoUriCaptured = startOcrScan,
        onGalleryPhotoUriPicked = startOcrScan,
        onPhotoBase64 = {}
    )

    val activePreview = previewResult
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (activePreview != null) Icons.Rounded.CheckCircle else Icons.Rounded.DocumentScanner,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = when {
                    activePreview != null && isBangla -> "অ্যাডমিন যাচাইকরণ (OCR Preview)"
                    activePreview != null -> "Verify Scanned Data (Admin)"
                    isBangla -> "অফলাইন ডকুমেন্ট স্ক্যানার"
                    else -> "Offline Smart Document Scanner"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isScanning) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = if (isBangla) "অফলাইনে লেখা শনাক্ত করা হচ্ছে…" else "Reading document text offline with ML Kit…",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else if (activePreview == null) {
                    Text(
                        text = if (isBangla) {
                            "কোন কাগজ স্ক্যান করবেন নির্বাচন করুন (ইন্টারনেট ছাড়াই কাজ করে):"
                        } else {
                            "Select document type to scan offline (BRN, Parent NID, or Mobile):"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ScanDocumentType.entries.forEach { docType ->
                            FilterChip(
                                selected = selectedDocType == docType,
                                onClick = { selectedDocType = docType },
                                label = {
                                    Text(docType.label(isBangla), style = MaterialTheme.typography.labelSmall)
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("ocr_doc_type_${docType.key}")
                            )
                        }
                    }

                    if (!scanError.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = scanError ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { pickerActions.launchCamera() },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("ocr_launch_camera_button")
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBangla) "ক্যামেরা" else "Camera", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { pickerActions.launchGallery() },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("ocr_launch_gallery_button")
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBangla) "গ্যালারি" else "Gallery", maxLines = 1)
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isBangla) {
                                "প্রোফাইলে যুক্ত করার আগে শনাক্তকৃত তথ্য যাচাই ও ঠিক করুন (${selectedDocType.labelBn})।"
                            } else {
                                "Review and edit detected fields (${selectedDocType.labelEn}) before applying to student profile."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    if (!activePreview.hasAnyExtractedField()) {
                        Text(
                            text = if (isBangla) {
                                "স্বয়ংক্রিয়ভাবে কোনো পরিষ্কার নম্বর পাওয়া যায়নি। নিচে হাতে লিখে অথবা পুনরায় পরিষ্কার ছবি তুলুন।"
                            } else {
                                "No clean numbers matched automatically. You can type below or rescan a sharper photo."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    if (selectedDocType == ScanDocumentType.BIRTH_REG || brnText.isNotBlank()) {
                        VerifiedOcrFieldRow(
                            checked = applyBrn,
                            onCheckedChange = { applyBrn = it },
                            label = if (isBangla) "১৭ ডিজিট জন্ম নিবন্ধন (BRN)" else "17-Digit BRN",
                            value = brnText,
                            onValueChange = {
                                brnText = it
                                applyBrn = it.isNotBlank()
                            }
                        )
                    }

                    if (selectedDocType == ScanDocumentType.FATHER_NID || selectedDocType == ScanDocumentType.MOTHER_NID || nidText.isNotBlank()) {
                        val nidLabel = when (selectedDocType) {
                            ScanDocumentType.FATHER_NID -> if (isBangla) "পিতার NID নম্বর" else "Father's NID (10/13/17)"
                            ScanDocumentType.MOTHER_NID -> if (isBangla) "মাতার NID নম্বর" else "Mother's NID (10/13/17)"
                            else -> if (isBangla) "NID নম্বর" else "NID Number"
                        }
                        VerifiedOcrFieldRow(
                            checked = applyNid,
                            onCheckedChange = { applyNid = it },
                            label = nidLabel,
                            value = nidText,
                            onValueChange = {
                                nidText = it
                                applyNid = it.isNotBlank()
                            }
                        )
                    }

                    val dobLabel = when (selectedDocType) {
                        ScanDocumentType.FATHER_NID -> if (isBangla) "পিতার জন্ম তারিখ (DD-MM-YYYY)" else "Father's DOB (DD-MM-YYYY)"
                        ScanDocumentType.MOTHER_NID -> if (isBangla) "মাতার জন্ম তারিখ (DD-MM-YYYY)" else "Mother's DOB (DD-MM-YYYY)"
                        else -> if (isBangla) "শিক্ষার্থীর জন্ম তারিখ (DD-MM-YYYY)" else "Student DOB (DD-MM-YYYY)"
                    }
                    VerifiedOcrFieldRow(
                        checked = applyDob,
                        onCheckedChange = { applyDob = it },
                        label = dobLabel,
                        value = dobText,
                        onValueChange = {
                            dobText = it
                            applyDob = it.isNotBlank()
                        }
                    )

                    if (selectedDocType == ScanDocumentType.MOBILE_GENERAL || mobileText.isNotBlank()) {
                        VerifiedOcrFieldRow(
                            checked = applyMobile,
                            onCheckedChange = { applyMobile = it },
                            label = if (isBangla) "১১ ডিজিট মোবাইল (01...)" else "11-Digit Mobile (01...)",
                            value = mobileText,
                            onValueChange = {
                                mobileText = it
                                applyMobile = it.isNotBlank()
                            }
                        )
                    }

                    if (selectedDocType == ScanDocumentType.BIRTH_REG || selectedDocType == ScanDocumentType.MOBILE_GENERAL || nameEnText.isNotBlank()) {
                        VerifiedOcrFieldRow(
                            checked = applyNameEn,
                            onCheckedChange = { applyNameEn = it },
                            label = if (isBangla) "শিক্ষার্থীর নাম (ইংরেজি)" else "Student Name (English)",
                            value = nameEnText,
                            onValueChange = {
                                nameEnText = it
                                applyNameEn = it.isNotBlank()
                            }
                        )
                    }

                    if (selectedDocType == ScanDocumentType.BIRTH_REG || fatherNameText.isNotBlank()) {
                        VerifiedOcrFieldRow(
                            checked = applyFatherName,
                            onCheckedChange = { applyFatherName = it },
                            label = if (isBangla) "পিতার নাম (ইংরেজি)" else "Father's Name (English)",
                            value = fatherNameText,
                            onValueChange = {
                                fatherNameText = it
                                applyFatherName = it.isNotBlank()
                            }
                        )
                    }

                    if (selectedDocType == ScanDocumentType.BIRTH_REG || motherNameText.isNotBlank()) {
                        VerifiedOcrFieldRow(
                            checked = applyMotherName,
                            onCheckedChange = { applyMotherName = it },
                            label = if (isBangla) "মাতার নাম (ইংরেজি)" else "Mother's Name (English)",
                            value = motherNameText,
                            onValueChange = {
                                motherNameText = it
                                applyMotherName = it.isNotBlank()
                            }
                        )
                    }

                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { previewResult = null },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(if (isBangla) "পুনরায় স্ক্যান করুন" else "Rescan Another")
                        }
                        TextButton(
                            onClick = { showRawOcr = !showRawOcr },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(if (showRawOcr) "Hide Raw Text" else "Raw OCR Text")
                        }
                    }
                    if (showRawOcr) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = activePreview.rawTextPreview.ifBlank { "(empty)" },
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (activePreview != null && !isScanning) {
                Button(
                    onClick = {
                        var next = student
                        if (applyBrn && brnText.isNotBlank()) {
                            next = next.withCustomValue("cf_govt_brn", GovtPortalHelper.cleanDigits(brnText).ifBlank { brnText.trim() })
                        }
                        if (applyNid && nidText.isNotBlank()) {
                            val cleanNid = GovtPortalHelper.cleanDigits(nidText).ifBlank { nidText.trim() }
                            if (selectedDocType == ScanDocumentType.MOTHER_NID) {
                                next = next.withCustomValue("cf_govt_mother_nid", cleanNid)
                            } else {
                                next = next.withCustomValue("cf_govt_father_nid", cleanNid)
                            }
                        }
                        if (applyDob && dobText.isNotBlank()) {
                            val cleanDob = dobText.trim()
                            when (selectedDocType) {
                                ScanDocumentType.FATHER_NID -> next = next.withCustomValue("cf_govt_father_dob", cleanDob)
                                ScanDocumentType.MOTHER_NID -> next = next.withCustomValue("cf_govt_mother_dob", cleanDob)
                                else -> next = next.copy(dateOfBirth = cleanDob)
                            }
                        }
                        if (applyMobile && mobileText.isNotBlank()) {
                            val cleanPhone = GovtPortalHelper.normalizeBdPhone11(mobileText).ifBlank { mobileText.trim() }
                            next = next.copy(guardianPhone = cleanPhone)
                                .withCustomValue("cf_govt_mfs_number", cleanPhone)
                        }
                        if (applyNameEn && nameEnText.isNotBlank()) {
                            next = next.copy(studentNameEn = nameEnText.trim())
                        }
                        if (applyFatherName && fatherNameText.isNotBlank()) {
                            next = next.copy(fatherNameEn = fatherNameText.trim())
                        }
                        if (applyMotherName && motherNameText.isNotBlank()) {
                            next = next.copy(motherNameEn = motherNameText.trim())
                        }
                        onApplyToStudent(next)
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ocr_apply_verified_button")
                ) {
                    Text(if (isBangla) "প্রোফাইলে যুক্ত করুন" else "Apply to Profile")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (isBangla) "বাতিল" else "Cancel")
            }
        },
        modifier = Modifier.testTag("ocr_scanner_dialog")
    )
}

@Composable
private fun VerifiedOcrFieldRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
    }
}
