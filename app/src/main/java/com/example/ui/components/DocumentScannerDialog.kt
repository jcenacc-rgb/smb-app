package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.util.NameMergeAction
import com.example.util.OcrFieldConfidence
import com.example.util.ScanDocumentType
import com.example.util.rememberCameraOrGalleryPhotoPicker
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentScannerDialog(
    student: StudentRecord,
    onDismiss: () -> Unit,
    onApplyToStudent: (StudentRecord) -> Unit,
    onOpenQrInPortalBrowser: (url: String, updatedStudent: StudentRecord) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isBangla = LocalAppLanguage.current == AppLanguage.BN

    var selectedDocTypeKey by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(ScanDocumentType.BIRTH_REG.key)
    }
    val selectedDocType = ScanDocumentType.entries.firstOrNull { it.key == selectedDocTypeKey }
        ?: ScanDocumentType.BIRTH_REG
    var isScanning by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var autoSnapNotice by remember { mutableStateOf<String?>(null) }
    var previewResult by remember { mutableStateOf<ExtractedDocumentFields?>(null) }
    var lastScanUri by remember { mutableStateOf<Uri?>(null) }
    var rotationDegrees by remember { mutableIntStateOf(0) }
    var userEditedFields by remember { mutableStateOf<Set<String>>(emptySet()) }

    DisposableEffect(Unit) {
        onDispose {
            DocumentOcrParser.clearActiveScanCache(context)
        }
    }

    // Editable verification preview fields
    var brnText by remember { mutableStateOf("") }
    var nidText by remember { mutableStateOf("") }
    var dobText by remember { mutableStateOf("") }
    var mobileText by remember { mutableStateOf("") }
    var genderText by remember { mutableStateOf("") }
    var qrUrlText by remember { mutableStateOf("") }

    var nameBnText by remember { mutableStateOf("") }
    var nameEnText by remember { mutableStateOf("") }
    var fatherNameBnText by remember { mutableStateOf("") }
    var fatherNameEnText by remember { mutableStateOf("") }
    var motherNameBnText by remember { mutableStateOf("") }
    var motherNameEnText by remember { mutableStateOf("") }

    var applyBrn by remember { mutableStateOf(false) }
    var applyNid by remember { mutableStateOf(false) }
    var applyDob by remember { mutableStateOf(false) }
    var applyMobile by remember { mutableStateOf(false) }
    var applyGender by remember { mutableStateOf(false) }
    var applyNameBn by remember { mutableStateOf(false) }
    var applyNameEn by remember { mutableStateOf(false) }
    var applyFatherNameBn by remember { mutableStateOf(false) }
    var applyFatherNameEn by remember { mutableStateOf(false) }
    var applyMotherNameBn by remember { mutableStateOf(false) }
    var applyMotherNameEn by remember { mutableStateOf(false) }

    var brnMergeAction by remember { mutableStateOf(NameMergeAction.UNCHANGED) }
    var nidMergeAction by remember { mutableStateOf(NameMergeAction.UNCHANGED) }
    var dobMergeAction by remember { mutableStateOf(NameMergeAction.UNCHANGED) }
    var mobileMergeAction by remember { mutableStateOf(NameMergeAction.UNCHANGED) }
    var nameBnMergeAction by remember { mutableStateOf(NameMergeAction.UNCHANGED) }
    var nameEnMergeAction by remember { mutableStateOf(NameMergeAction.UNCHANGED) }
    var fatherBnMergeAction by remember { mutableStateOf(NameMergeAction.UNCHANGED) }
    var fatherEnMergeAction by remember { mutableStateOf(NameMergeAction.UNCHANGED) }
    var motherBnMergeAction by remember { mutableStateOf(NameMergeAction.UNCHANGED) }
    var motherEnMergeAction by remember { mutableStateOf(NameMergeAction.UNCHANGED) }
    var genderMergeAction by remember { mutableStateOf(NameMergeAction.UNCHANGED) }

    var showRawOcr by remember { mutableStateOf(false) }

    fun compareScalarField(existing: String, scanned: String): NameMergeAction {
        val cleanScan = scanned.trim()
        if (cleanScan.isBlank()) return NameMergeAction.UNCHANGED
        val cleanExist = existing.trim()
        if (cleanExist.isBlank()) return NameMergeAction.AUTO_FILLED_MISSING
        return if (cleanExist.equals(cleanScan, ignoreCase = true)) {
            NameMergeAction.UNCHANGED
        } else {
            NameMergeAction.CONFLICT_CHANGED
        }
    }

    fun openManualFallback() {
        scanError = null
        autoSnapNotice = null
        userEditedFields = emptySet()
        previewResult = ExtractedDocumentFields(
            docType = selectedDocType,
            isLowConfidenceScan = true
        )
        brnText = student.customValue("cf_govt_brn")
        nidText = when (selectedDocType) {
            ScanDocumentType.FATHER_NID -> student.customValue("cf_govt_father_nid")
            ScanDocumentType.MOTHER_NID -> student.customValue("cf_govt_mother_nid")
            else -> ""
        }
        dobText = when (selectedDocType) {
            ScanDocumentType.FATHER_NID -> student.customValue("cf_govt_father_dob")
            ScanDocumentType.MOTHER_NID -> student.customValue("cf_govt_mother_dob")
            else -> student.dateOfBirth
        }
        mobileText = student.guardianPhone
        genderText = student.customValue("cf_govt_gender")
        qrUrlText = ""
        nameBnText = student.studentNameBn
        nameEnText = student.studentNameEn
        fatherNameBnText = student.customValue("cf_govt_father_name_bn")
        fatherNameEnText = student.fatherNameEn
        motherNameBnText = student.customValue("cf_govt_mother_name_bn")
        motherNameEnText = student.motherNameEn

        brnMergeAction = NameMergeAction.UNCHANGED
        nidMergeAction = NameMergeAction.UNCHANGED
        dobMergeAction = NameMergeAction.UNCHANGED
        mobileMergeAction = NameMergeAction.UNCHANGED
        nameBnMergeAction = NameMergeAction.UNCHANGED
        nameEnMergeAction = NameMergeAction.UNCHANGED
        fatherBnMergeAction = NameMergeAction.UNCHANGED
        fatherEnMergeAction = NameMergeAction.UNCHANGED
        motherBnMergeAction = NameMergeAction.UNCHANGED
        motherEnMergeAction = NameMergeAction.UNCHANGED
        genderMergeAction = NameMergeAction.UNCHANGED

        applyBrn = false
        applyNid = false
        applyDob = false
        applyMobile = false
        applyGender = false
        applyNameBn = false
        applyNameEn = false
        applyFatherNameBn = false
        applyFatherNameEn = false
        applyMotherNameBn = false
        applyMotherNameEn = false
    }

    val runOcrScan: (Uri, Int, Boolean) -> Unit = { uri, targetRotDegrees, preserveUserEdits ->
        lastScanUri = uri
        rotationDegrees = targetRotDegrees
        if (!preserveUserEdits) {
            userEditedFields = emptySet()
        }
        isScanning = true
        scanError = null
        autoSnapNotice = null
        scope.launch {
            val res = DocumentOcrParser.scanDocumentUri(
                context = context,
                uri = uri,
                docType = selectedDocType,
                manualRotationDegrees = targetRotDegrees
            )
            isScanning = false
            res.onSuccess { extracted ->
                rotationDegrees = extracted.appliedRotationDegrees
                var effectiveDocType = selectedDocType
                if (selectedDocType == ScanDocumentType.FATHER_NID || selectedDocType == ScanDocumentType.MOTHER_NID) {
                    val matchedSlot = DocumentOcrParser.matchNidToParentSlot(student, extracted)
                    if (matchedSlot != null && matchedSlot != selectedDocType) {
                        effectiveDocType = matchedSlot
                        selectedDocTypeKey = matchedSlot.key
                        autoSnapNotice = when (matchedSlot) {
                            ScanDocumentType.FATHER_NID -> if (isBangla) {
                                "✓ পিতার নামের অ্যাঙ্করের সাথে মিলেছে — স্বয়ংক্রিয়ভাবে পিতার NID-তে নেওয়া হয়েছে।"
                            } else {
                                "✓ Matched Father Anchor — snapped automatically to Father's NID slot."
                            }
                            ScanDocumentType.MOTHER_NID -> if (isBangla) {
                                "✓ মাতার নামের অ্যাঙ্করের সাথে মিলেছে — স্বয়ংক্রিয়ভাবে মাতার NID-তে নেওয়া হয়েছে।"
                            } else {
                                "✓ Matched Mother Anchor — snapped automatically to Mother's NID slot."
                            }
                            else -> null
                        }
                    }
                }

                val adjustedExtracted = extracted.copy(docType = effectiveDocType)
                previewResult = adjustedExtracted

                val existingBrn = student.customValue("cf_govt_brn")
                val existingNid = when (effectiveDocType) {
                    ScanDocumentType.MOTHER_NID -> student.customValue("cf_govt_mother_nid")
                    else -> student.customValue("cf_govt_father_nid")
                }
                val existingDob = when (effectiveDocType) {
                    ScanDocumentType.FATHER_NID -> student.customValue("cf_govt_father_dob")
                    ScanDocumentType.MOTHER_NID -> student.customValue("cf_govt_mother_dob")
                    else -> student.dateOfBirth
                }

                if ("brn17" !in userEditedFields) brnText = adjustedExtracted.brn17
                if ("nidNumber" !in userEditedFields) nidText = adjustedExtracted.nidNumber
                if ("dobDmy" !in userEditedFields) dobText = adjustedExtracted.dobDmy
                if ("mobile11" !in userEditedFields) mobileText = adjustedExtracted.mobile11
                if ("gender" !in userEditedFields) genderText = adjustedExtracted.gender
                qrUrlText = adjustedExtracted.qrVerificationUrl

                val mappedStudentBn = when (effectiveDocType) {
                    ScanDocumentType.FATHER_NID, ScanDocumentType.MOTHER_NID -> ""
                    else -> adjustedExtracted.banglaName
                }
                val mappedStudentEn = when (effectiveDocType) {
                    ScanDocumentType.FATHER_NID, ScanDocumentType.MOTHER_NID -> ""
                    else -> adjustedExtracted.englishName
                }
                val mappedFatherBn = when (effectiveDocType) {
                    ScanDocumentType.FATHER_NID -> adjustedExtracted.banglaName
                    ScanDocumentType.MOTHER_NID -> ""
                    else -> adjustedExtracted.fatherNameBn
                }
                val mappedFatherEn = when (effectiveDocType) {
                    ScanDocumentType.FATHER_NID -> adjustedExtracted.englishName
                    ScanDocumentType.MOTHER_NID -> ""
                    else -> adjustedExtracted.fatherNameEn
                }
                val mappedMotherBn = when (effectiveDocType) {
                    ScanDocumentType.MOTHER_NID -> adjustedExtracted.banglaName
                    ScanDocumentType.FATHER_NID -> ""
                    else -> adjustedExtracted.motherNameBn
                }
                val mappedMotherEn = when (effectiveDocType) {
                    ScanDocumentType.MOTHER_NID -> adjustedExtracted.englishName
                    ScanDocumentType.FATHER_NID -> ""
                    else -> adjustedExtracted.motherNameEn
                }

                if ("banglaName" !in userEditedFields) nameBnText = mappedStudentBn
                if ("englishName" !in userEditedFields) nameEnText = mappedStudentEn
                if ("fatherNameBn" !in userEditedFields) fatherNameBnText = mappedFatherBn
                if ("fatherNameEn" !in userEditedFields) fatherNameEnText = mappedFatherEn
                if ("motherNameBn" !in userEditedFields) motherNameBnText = mappedMotherBn
                if ("motherNameEn" !in userEditedFields) motherNameEnText = mappedMotherEn

                brnMergeAction = compareScalarField(existingBrn, brnText)
                nidMergeAction = compareScalarField(existingNid, nidText)
                dobMergeAction = compareScalarField(existingDob, dobText)
                mobileMergeAction = compareScalarField(student.guardianPhone, mobileText)
                nameBnMergeAction = DocumentOcrParser.smartMergeNameField(student.studentNameBn, nameBnText)
                nameEnMergeAction = DocumentOcrParser.smartMergeNameField(student.studentNameEn, nameEnText)
                fatherBnMergeAction = DocumentOcrParser.smartMergeNameField(
                    student.customValue("cf_govt_father_name_bn"),
                    fatherNameBnText
                )
                fatherEnMergeAction = DocumentOcrParser.smartMergeNameField(student.fatherNameEn, fatherNameEnText)
                motherBnMergeAction = DocumentOcrParser.smartMergeNameField(
                    student.customValue("cf_govt_mother_name_bn"),
                    motherNameBnText
                )
                motherEnMergeAction = DocumentOcrParser.smartMergeNameField(student.motherNameEn, motherNameEnText)
                genderMergeAction = DocumentOcrParser.smartMergeNameField(
                    student.customValue("cf_govt_gender"),
                    genderText
                )

                // Safe Review Rule: auto-check ONLY missing fields; never auto-overwrite existing/saved values!
                if ("brn17" !in userEditedFields) {
                    applyBrn = brnText.isNotBlank() &&
                        effectiveDocType == ScanDocumentType.BIRTH_REG &&
                        brnMergeAction == NameMergeAction.AUTO_FILLED_MISSING
                }
                if ("nidNumber" !in userEditedFields) {
                    applyNid = nidText.isNotBlank() &&
                        (effectiveDocType == ScanDocumentType.FATHER_NID || effectiveDocType == ScanDocumentType.MOTHER_NID) &&
                        nidMergeAction == NameMergeAction.AUTO_FILLED_MISSING
                }
                if ("dobDmy" !in userEditedFields) {
                    applyDob = dobText.isNotBlank() && dobMergeAction == NameMergeAction.AUTO_FILLED_MISSING
                }
                if ("mobile11" !in userEditedFields) {
                    applyMobile = mobileText.isNotBlank() && mobileMergeAction == NameMergeAction.AUTO_FILLED_MISSING
                }
                if ("banglaName" !in userEditedFields) {
                    applyNameBn = nameBnText.isNotBlank() && nameBnMergeAction == NameMergeAction.AUTO_FILLED_MISSING
                }
                if ("englishName" !in userEditedFields) {
                    applyNameEn = nameEnText.isNotBlank() && nameEnMergeAction == NameMergeAction.AUTO_FILLED_MISSING
                }
                if ("fatherNameBn" !in userEditedFields) {
                    applyFatherNameBn = fatherNameBnText.isNotBlank() && fatherBnMergeAction == NameMergeAction.AUTO_FILLED_MISSING
                }
                if ("fatherNameEn" !in userEditedFields) {
                    applyFatherNameEn = fatherNameEnText.isNotBlank() && fatherEnMergeAction == NameMergeAction.AUTO_FILLED_MISSING
                }
                if ("motherNameBn" !in userEditedFields) {
                    applyMotherNameBn = motherNameBnText.isNotBlank() && motherBnMergeAction == NameMergeAction.AUTO_FILLED_MISSING
                }
                if ("motherNameEn" !in userEditedFields) {
                    applyMotherNameEn = motherNameEnText.isNotBlank() && motherEnMergeAction == NameMergeAction.AUTO_FILLED_MISSING
                }
                if ("gender" !in userEditedFields) {
                    applyGender = genderText.isNotBlank() &&
                        effectiveDocType == ScanDocumentType.BIRTH_REG &&
                        genderMergeAction == NameMergeAction.AUTO_FILLED_MISSING
                }
            }.onFailure { err ->
                scanError = err.message ?: if (isBangla) "কাগজ স্ক্যান করা যায়নি।" else "Could not scan document."
            }
        }
    }

    val startOcrScan: (Uri) -> Unit = { uri ->
        runOcrScan(uri, 0, false)
    }

    fun buildAppliedStudent(): StudentRecord {
        var next = student
        if (applyBrn && brnText.isNotBlank()) {
            next = next.withCustomValue(
                "cf_govt_brn",
                GovtPortalHelper.cleanDigits(brnText).ifBlank { brnText.trim() }
            )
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
            next = when (selectedDocType) {
                ScanDocumentType.FATHER_NID -> next.withCustomValue("cf_govt_father_dob", cleanDob)
                ScanDocumentType.MOTHER_NID -> next.withCustomValue("cf_govt_mother_dob", cleanDob)
                else -> next.copy(dateOfBirth = cleanDob)
            }
        }
        if (applyGender && genderText.isNotBlank()) {
            next = next.withCustomValue("cf_govt_gender", genderText.trim())
        }
        if (applyMobile && mobileText.isNotBlank()) {
            val cleanPhone = GovtPortalHelper.normalizeBdPhone11(mobileText).ifBlank { mobileText.trim() }
            next = next.copy(guardianPhone = cleanPhone)
                .withCustomValue("cf_govt_mfs_number", cleanPhone)
        }
        if (applyNameBn && nameBnText.isNotBlank()) {
            next = next.copy(studentNameBn = nameBnText.trim())
        }
        if (applyNameEn && nameEnText.isNotBlank()) {
            next = next.copy(studentNameEn = nameEnText.trim())
        }
        if (applyFatherNameBn && fatherNameBnText.isNotBlank()) {
            next = next.withCustomValue("cf_govt_father_name_bn", fatherNameBnText.trim())
        }
        if (applyFatherNameEn && fatherNameEnText.isNotBlank()) {
            next = next.copy(fatherNameEn = fatherNameEnText.trim())
        }
        if (applyMotherNameBn && motherNameBnText.isNotBlank()) {
            next = next.withCustomValue("cf_govt_mother_name_bn", motherNameBnText.trim())
        }
        if (applyMotherNameEn && motherNameEnText.isNotBlank()) {
            next = next.copy(motherNameEn = motherNameEnText.trim())
        }
        // Persist cross-verification anchors from Birth Certificate for subsequent NID auto-snapping
        if (selectedDocType == ScanDocumentType.BIRTH_REG) {
            if (fatherNameBnText.isNotBlank()) {
                next = next.withCustomValue(DocumentOcrParser.ANCHOR_FATHER_BN_KEY, fatherNameBnText.trim())
            }
            if (fatherNameEnText.isNotBlank()) {
                next = next.withCustomValue(DocumentOcrParser.ANCHOR_FATHER_EN_KEY, fatherNameEnText.trim())
            }
            if (motherNameBnText.isNotBlank()) {
                next = next.withCustomValue(DocumentOcrParser.ANCHOR_MOTHER_BN_KEY, motherNameBnText.trim())
            }
            if (motherNameEnText.isNotBlank()) {
                next = next.withCustomValue(DocumentOcrParser.ANCHOR_MOTHER_EN_KEY, motherNameEnText.trim())
            }
        }
        return next
    }

    val pickerActions = rememberCameraOrGalleryPhotoPicker(
        createCameraUri = DocumentOcrParser::createTempOcrScanCameraUri,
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
                    activePreview != null && isBangla -> "স্মার্ট ডকুমেন্ট যাচাই (OCR ও QR)"
                    activePreview != null -> "Verify Scanned Data (Smart Merge)"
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
                    .heightIn(max = 480.dp)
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
                            text = if (isBangla) {
                                "বাংলা-ইংরেজি OCR ও QR/PDF417 বারকোড অফলাইনে পড়া হচ্ছে…"
                            } else {
                                "Reading Bangla/English text & QR/PDF417 barcode offline…"
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else if (activePreview == null) {
                    Text(
                        text = if (isBangla) {
                            "কোন কাগজ স্ক্যান করবেন নির্বাচন করুন (ইন্টারনেট ছাড়াই BDRIS, NID ও QR পড়ে):"
                        } else {
                            "Select document type to scan offline (BDRIS, NID, PDF417/QR & Mobile):"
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
                                onClick = { selectedDocTypeKey = docType.key },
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val failedUri = lastScanUri
                        if (failedUri != null) {
                            OutlinedButton(
                                onClick = {
                                    val nextRot = DocumentOcrParser.computeNextRotationDegrees(rotationDegrees)
                                    runOcrScan(failedUri, nextRot, false)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("ocr_rotate_90_error_button")
                            ) {
                                Icon(Icons.Rounded.Rotate90DegreesCw, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isBangla) "৯০° ঘোরান" else "Rotate 90°", maxLines = 1)
                            }
                        }
                        TextButton(
                            onClick = { openManualFallback() },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("ocr_manual_fallback_button")
                        ) {
                            Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBangla) "হাতে লিখুন (Manual)" else "Manual Fallback", maxLines = 1)
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isBangla) {
                                    "স্মার্ট মার্জ চালু: খালি ঘরগুলো স্বয়ংক্রিয়ভাবে বসবে; পুরোনো নামের সাথে অমিল থাকলে হাইলাইট করা হয়েছে (${selectedDocType.labelBn})।"
                                } else {
                                    "Smart Merge active: missing names auto-fill; differing saved names are flagged before overwriting (${selectedDocType.labelEn})."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            if (activePreview.isAdmissionForm) {
                                Text(
                                    text = if (isBangla) "✓ ভর্তি ফরম মোড (প্রথম নাম নিয়ম সক্রিয়)" else "✓ Admission Form mode (first-name student block rule)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (activePreview.appliedRotationDegrees != 0) {
                                Text(
                                    text = if (isBangla) {
                                        "↻ ${activePreview.appliedRotationDegrees}° ঘুরিয়ে পড়া হয়েছে"
                                    } else {
                                        "↻ Scanned rotated at ${activePreview.appliedRotationDegrees}°"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (activePreview.barcodePayload.isNotBlank()) {
                                Text(
                                    text = if (isBangla) "✓ QR / PDF417 বারকোড তথ্য যুক্ত হয়েছে" else "✓ QR / PDF417 barcode payload decoded",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            val snapMsg = autoSnapNotice
                            if (!snapMsg.isNullOrBlank()) {
                                Text(
                                    text = snapMsg,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }

                    val retryScanUri = lastScanUri
                    if (retryScanUri != null) {
                        OutlinedButton(
                            onClick = {
                                val nextRot = DocumentOcrParser.computeNextRotationDegrees(rotationDegrees)
                                runOcrScan(retryScanUri, nextRot, true)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("ocr_rotate_90_button")
                        ) {
                            Icon(Icons.Rounded.Rotate90DegreesCw, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isBangla) {
                                    "৯০° ঘুরিয়ে পুনরায় পড়ুন (${DocumentOcrParser.computeNextRotationDegrees(rotationDegrees)}°)"
                                } else {
                                    "Rotate 90° & Rescan (${DocumentOcrParser.computeNextRotationDegrees(rotationDegrees)}°)"
                                }
                            )
                        }
                    }

                    if (qrUrlText.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = qrUrlText,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 2
                                )
                                Button(
                                    onClick = {
                                        onOpenQrInPortalBrowser(qrUrlText, buildAppliedStudent())
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("ocr_open_qr_embedded_button")
                                ) {
                                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isBangla) {
                                            "🔗 QR ভেরিফিকেশন লিংক খুলুন (Open QR Link)"
                                        } else {
                                            "🔗 Open QR Verification Link"
                                        }
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val parsed = runCatching { Uri.parse(qrUrlText) }.getOrNull()
                                        if (parsed == null) {
                                            Toast.makeText(
                                                context,
                                                if (isBangla) "অবৈধ QR লিংক।" else "Invalid QR URL.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        } else {
                                            val chromeIntent = Intent(Intent.ACTION_VIEW, parsed).apply {
                                                addCategory(Intent.CATEGORY_BROWSABLE)
                                                setPackage("com.android.chrome")
                                            }
                                            val fallbackIntent = Intent(Intent.ACTION_VIEW, parsed).apply {
                                                addCategory(Intent.CATEGORY_BROWSABLE)
                                            }
                                            val opened = runCatching { context.startActivity(chromeIntent); true }
                                                .getOrElse {
                                                    runCatching { context.startActivity(fallbackIntent); true }.getOrDefault(false)
                                                }
                                            if (!opened) {
                                                Toast.makeText(
                                                    context,
                                                    if (isBangla) "কোনো ব্রাউজার অ্যাপ পাওয়া যায়নি।" else "No browser app found.",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("ocr_open_qr_chrome_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isBangla) "বাইরের Chrome ব্রাউজারে খুলুন" else "Open in External Chrome"
                                    )
                                }
                            }
                        }
                    }

                    if (!activePreview.hasAnyExtractedField()) {
                        Text(
                            text = if (isBangla) {
                                "স্বয়ংক্রিয়ভাবে পরিষ্কার নম্বর বা নাম পাওয়া যায়নি। ছবি বাঁকা থাকলে উপরে '৯০° ঘোরান' চাপুন অথবা নিচে হাতে লিখে পূরণ করুন।"
                            } else {
                                "No clean numbers or names matched automatically. Tap 'Rotate 90°' if sideways, or fill fields manually below."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else if (activePreview.isLowConfidenceScan) {
                        Text(
                            text = if (isBangla) {
                                "⚠️ ছবি ঝাপসা বা কম নিশ্চিত — প্রোফাইলে যুক্ত করার আগে ঘরগুলো মিলিয়ে নিন।"
                            } else {
                                "⚠️ Low-confidence or blurry scan — please verify values before applying."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }

                    if (selectedDocType == ScanDocumentType.BIRTH_REG || brnText.isNotBlank()) {
                        VerifiedOcrFieldRow(
                            checked = applyBrn,
                            onCheckedChange = { applyBrn = it },
                            label = if (isBangla) "১৭ ডিজিট জন্ম নিবন্ধন (BRN)" else "17-Digit BRN",
                            value = brnText,
                            onValueChange = {
                                userEditedFields = userEditedFields + "brn17"
                                brnText = it
                                brnMergeAction = compareScalarField(student.customValue("cf_govt_brn"), it)
                                applyBrn = it.isNotBlank()
                            },
                            mergeAction = brnMergeAction,
                            existingValue = student.customValue("cf_govt_brn"),
                            confidence = activePreview.confidenceFor("brn17"),
                            isBangla = isBangla
                        )
                    }

                    if (selectedDocType == ScanDocumentType.FATHER_NID || selectedDocType == ScanDocumentType.MOTHER_NID || nidText.isNotBlank()) {
                        val existingNidVal = when (selectedDocType) {
                            ScanDocumentType.MOTHER_NID -> student.customValue("cf_govt_mother_nid")
                            else -> student.customValue("cf_govt_father_nid")
                        }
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
                                userEditedFields = userEditedFields + "nidNumber"
                                nidText = it
                                nidMergeAction = compareScalarField(existingNidVal, it)
                                applyNid = it.isNotBlank()
                            },
                            mergeAction = nidMergeAction,
                            existingValue = existingNidVal,
                            confidence = activePreview.confidenceFor("nidNumber"),
                            isBangla = isBangla
                        )
                    }

                    val existingDobVal = when (selectedDocType) {
                        ScanDocumentType.FATHER_NID -> student.customValue("cf_govt_father_dob")
                        ScanDocumentType.MOTHER_NID -> student.customValue("cf_govt_mother_dob")
                        else -> student.dateOfBirth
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
                            userEditedFields = userEditedFields + "dobDmy"
                            dobText = it
                            dobMergeAction = compareScalarField(existingDobVal, it)
                            applyDob = it.isNotBlank()
                        },
                        mergeAction = dobMergeAction,
                        existingValue = existingDobVal,
                        confidence = activePreview.confidenceFor("dobDmy"),
                        isBangla = isBangla
                    )

                    if (selectedDocType == ScanDocumentType.BIRTH_REG || genderText.isNotBlank()) {
                        VerifiedOcrFieldRow(
                            checked = applyGender,
                            onCheckedChange = { applyGender = it },
                            label = if (isBangla) "লিঙ্গ (Gender)" else "Gender",
                            value = genderText,
                            onValueChange = {
                                userEditedFields = userEditedFields + "gender"
                                genderText = it
                                genderMergeAction = DocumentOcrParser.smartMergeNameField(student.customValue("cf_govt_gender"), it)
                                applyGender = it.isNotBlank()
                            },
                            mergeAction = genderMergeAction,
                            existingValue = student.customValue("cf_govt_gender"),
                            confidence = activePreview.confidenceFor("gender"),
                            isBangla = isBangla
                        )
                        if (selectedDocType == ScanDocumentType.BIRTH_REG) {
                            FlowRow(
                                modifier = Modifier.padding(start = 48.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                GovtPortalHelper.GENDER_OPTIONS.forEach { option ->
                                    FilterChip(
                                        selected = genderText.equals(option, ignoreCase = true),
                                        onClick = {
                                            userEditedFields = userEditedFields + "gender"
                                            genderText = option
                                            genderMergeAction = DocumentOcrParser.smartMergeNameField(
                                                student.customValue("cf_govt_gender"),
                                                option
                                            )
                                            applyGender = true
                                        },
                                        label = { Text(option, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (selectedDocType == ScanDocumentType.MOBILE_GENERAL || mobileText.isNotBlank()) {
                        VerifiedOcrFieldRow(
                            checked = applyMobile,
                            onCheckedChange = { applyMobile = it },
                            label = if (isBangla) "১১ ডিজিট মোবাইল (01...)" else "11-Digit Mobile (01...)",
                            value = mobileText,
                            onValueChange = {
                                userEditedFields = userEditedFields + "mobile11"
                                mobileText = it
                                mobileMergeAction = compareScalarField(student.guardianPhone, it)
                                applyMobile = it.isNotBlank()
                            },
                            mergeAction = mobileMergeAction,
                            existingValue = student.guardianPhone,
                            confidence = activePreview.confidenceFor("mobile11"),
                            isBangla = isBangla
                        )
                    }

                    if (selectedDocType == ScanDocumentType.BIRTH_REG ||
                        selectedDocType == ScanDocumentType.MOBILE_GENERAL ||
                        nameBnText.isNotBlank()
                    ) {
                        VerifiedOcrFieldRow(
                            checked = applyNameBn,
                            onCheckedChange = { applyNameBn = it },
                            label = if (isBangla) "শিক্ষার্থীর নাম (বাংলা)" else "Student Name (Bangla)",
                            value = nameBnText,
                            onValueChange = {
                                userEditedFields = userEditedFields + "banglaName"
                                nameBnText = it
                                nameBnMergeAction = DocumentOcrParser.smartMergeNameField(student.studentNameBn, it)
                                applyNameBn = it.isNotBlank()
                            },
                            mergeAction = nameBnMergeAction,
                            existingValue = student.studentNameBn,
                            confidence = activePreview.confidenceFor("banglaName"),
                            isBangla = isBangla
                        )
                    }

                    if (selectedDocType == ScanDocumentType.BIRTH_REG ||
                        selectedDocType == ScanDocumentType.MOBILE_GENERAL ||
                        nameEnText.isNotBlank()
                    ) {
                        VerifiedOcrFieldRow(
                            checked = applyNameEn,
                            onCheckedChange = { applyNameEn = it },
                            label = if (isBangla) "শিক্ষার্থীর নাম (ইংরেজি)" else "Student Name (English)",
                            value = nameEnText,
                            onValueChange = {
                                userEditedFields = userEditedFields + "englishName"
                                nameEnText = it
                                nameEnMergeAction = DocumentOcrParser.smartMergeNameField(student.studentNameEn, it)
                                applyNameEn = it.isNotBlank()
                            },
                            mergeAction = nameEnMergeAction,
                            existingValue = student.studentNameEn,
                            confidence = activePreview.confidenceFor("englishName"),
                            isBangla = isBangla
                        )
                    }

                    if (selectedDocType == ScanDocumentType.BIRTH_REG ||
                        selectedDocType == ScanDocumentType.FATHER_NID ||
                        fatherNameBnText.isNotBlank()
                    ) {
                        VerifiedOcrFieldRow(
                            checked = applyFatherNameBn,
                            onCheckedChange = { applyFatherNameBn = it },
                            label = if (isBangla) "পিতার নাম (বাংলা)" else "Father's Name (Bangla)",
                            value = fatherNameBnText,
                            onValueChange = {
                                userEditedFields = userEditedFields + "fatherNameBn"
                                fatherNameBnText = it
                                fatherBnMergeAction = DocumentOcrParser.smartMergeNameField(
                                    student.customValue("cf_govt_father_name_bn"),
                                    it
                                )
                                applyFatherNameBn = it.isNotBlank()
                            },
                            mergeAction = fatherBnMergeAction,
                            existingValue = student.customValue("cf_govt_father_name_bn"),
                            confidence = activePreview.confidenceFor("fatherNameBn"),
                            isBangla = isBangla
                        )
                    }

                    if (selectedDocType == ScanDocumentType.BIRTH_REG ||
                        selectedDocType == ScanDocumentType.FATHER_NID ||
                        fatherNameEnText.isNotBlank()
                    ) {
                        VerifiedOcrFieldRow(
                            checked = applyFatherNameEn,
                            onCheckedChange = { applyFatherNameEn = it },
                            label = if (isBangla) "পিতার নাম (ইংরেজি)" else "Father's Name (English)",
                            value = fatherNameEnText,
                            onValueChange = {
                                userEditedFields = userEditedFields + "fatherNameEn"
                                fatherNameEnText = it
                                fatherEnMergeAction = DocumentOcrParser.smartMergeNameField(student.fatherNameEn, it)
                                applyFatherNameEn = it.isNotBlank()
                            },
                            mergeAction = fatherEnMergeAction,
                            existingValue = student.fatherNameEn,
                            confidence = activePreview.confidenceFor("fatherNameEn"),
                            isBangla = isBangla
                        )
                    }

                    if (selectedDocType == ScanDocumentType.BIRTH_REG ||
                        selectedDocType == ScanDocumentType.MOTHER_NID ||
                        motherNameBnText.isNotBlank()
                    ) {
                        VerifiedOcrFieldRow(
                            checked = applyMotherNameBn,
                            onCheckedChange = { applyMotherNameBn = it },
                            label = if (isBangla) "মাতার নাম (বাংলা)" else "Mother's Name (Bangla)",
                            value = motherNameBnText,
                            onValueChange = {
                                userEditedFields = userEditedFields + "motherNameBn"
                                motherNameBnText = it
                                motherBnMergeAction = DocumentOcrParser.smartMergeNameField(
                                    student.customValue("cf_govt_mother_name_bn"),
                                    it
                                )
                                applyMotherNameBn = it.isNotBlank()
                            },
                            mergeAction = motherBnMergeAction,
                            existingValue = student.customValue("cf_govt_mother_name_bn"),
                            confidence = activePreview.confidenceFor("motherNameBn"),
                            isBangla = isBangla
                        )
                    }

                    if (selectedDocType == ScanDocumentType.BIRTH_REG ||
                        selectedDocType == ScanDocumentType.MOTHER_NID ||
                        motherNameEnText.isNotBlank()
                    ) {
                        VerifiedOcrFieldRow(
                            checked = applyMotherNameEn,
                            onCheckedChange = { applyMotherNameEn = it },
                            label = if (isBangla) "মাতার নাম (ইংরেজি)" else "Mother's Name (English)",
                            value = motherNameEnText,
                            onValueChange = {
                                userEditedFields = userEditedFields + "motherNameEn"
                                motherNameEnText = it
                                motherEnMergeAction = DocumentOcrParser.smartMergeNameField(student.motherNameEn, it)
                                applyMotherNameEn = it.isNotBlank()
                            },
                            mergeAction = motherEnMergeAction,
                            existingValue = student.motherNameEn,
                            confidence = activePreview.confidenceFor("motherNameEn"),
                            isBangla = isBangla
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
                        onApplyToStudent(buildAppliedStudent())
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
    onValueChange: (String) -> Unit,
    mergeAction: NameMergeAction? = null,
    existingValue: String = "",
    confidence: OcrFieldConfidence? = null,
    isBangla: Boolean = true
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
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
        if (confidence != null && value.isNotBlank()) {
            val confColor = when (confidence) {
                OcrFieldConfidence.HIGH -> MaterialTheme.colorScheme.primary
                OcrFieldConfidence.MEDIUM -> MaterialTheme.colorScheme.tertiary
                OcrFieldConfidence.LOW -> MaterialTheme.colorScheme.error
            }
            Text(
                text = if (isBangla) {
                    "নিশ্চয়তা: ${confidence.labelBn}"
                } else {
                    "Confidence: ${confidence.labelEn}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = confColor,
                modifier = Modifier.padding(start = 48.dp)
            )
        }
        if (mergeAction != null && value.isNotBlank()) {
            when (mergeAction) {
                NameMergeAction.CONFLICT_CHANGED -> {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 48.dp)
                    ) {
                        Text(
                            text = if (isBangla) {
                                "⚠️ ভিন্ন তথ্য! সংরক্ষিত: \"$existingValue\" — বদলাতে টিক দিন"
                            } else {
                                "⚠️ Differs from saved: \"$existingValue\" — check to overwrite"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                NameMergeAction.AUTO_FILLED_MISSING -> {
                    Text(
                        text = if (isBangla) "✓ খালি ঘর স্বয়ংক্রিয়ভাবে পূরণ হবে (Auto-Fill)" else "✓ Missing field will auto-fill",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 48.dp)
                    )
                }
                NameMergeAction.UNCHANGED -> {
                    Text(
                        text = if (isBangla) "আগের তথ্যের সাথে মিল আছে (Unchanged)" else "Matches saved record (Unchanged)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 48.dp)
                    )
                }
            }
        }
    }
}
