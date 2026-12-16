package com.example.ui.components

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SchoolDefaults
import com.example.data.model.SchoolTeacherMember
import com.example.data.model.SchoolWorkspace
import com.example.data.model.TeacherRoles
import com.example.export.ReportExporter
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.LocalPhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TeacherIdCardDialog(
    member: SchoolTeacherMember,
    schoolId: String,
    schoolWorkspace: SchoolWorkspace?,
    selectedYear: Int,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BN
    val scope = rememberCoroutineScope()

    var isExporting by remember { mutableStateOf(false) }

    val schoolNameEn = schoolWorkspace?.schoolName?.ifBlank { SchoolDefaults.SCHOOL_NAME_EN }
        ?: SchoolDefaults.SCHOOL_NAME_EN
    val schoolNameBn = SchoolDefaults.SCHOOL_NAME_BN
    val displaySchoolCode = schoolWorkspace?.effectiveDisplaySchoolCode() ?: SchoolDefaults.SCHOOL_CODE
    val emisCode = schoolWorkspace?.effectiveEmisCode() ?: SchoolDefaults.EMIS_CODE
    val upazilaDistrict = schoolWorkspace?.upazilaDistrict.orEmpty()

    val photoBytes by produceState<ByteArray?>(initialValue = null, schoolId, member) {
        value = withContext(Dispatchers.IO) {
            LocalPhotoStore.ensureTeacherPhotoBytesAsync(context, schoolId, member)
        }
    }

    val photoBitmap = remember(photoBytes) {
        photoBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }

    val bnTitle = remember(member) {
        member.nameBn.trim().ifBlank { member.name.trim() }.ifBlank { member.nameEn.trim() }.ifBlank { "Teacher" }
    }
    val enTitle = remember(member, bnTitle) {
        member.nameEn.trim().takeIf { it.isNotBlank() && !it.equals(bnTitle, ignoreCase = true) }.orEmpty()
    }
    val designationLabel = remember(member) {
        member.designation.trim().ifBlank {
            if (member.role.equals(TeacherRoles.ADMIN, ignoreCase = true)) "প্রধান শিক্ষক / Admin" else "সহকারী শিক্ষক"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Badge,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (isBn) "শিক্ষক আইডি কার্ড প্রিভিউ" else "Teacher ID Card Preview",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Visual CR80 Vertical Teacher ID Card Preview
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = 4.dp,
                    color = Color(0xFFFBFDFC),
                    modifier = Modifier
                        .widthIn(max = 276.dp)
                        .fillMaxWidth()
                        .border(1.5.dp, Color(0xFF006A4E), RoundedCornerShape(16.dp))
                        .testTag("teacher_id_card_preview")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Top Emerald School Header
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF006A4E))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = schoolNameBn,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = schoolNameEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFD9F2E6),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Gold Identity Banner
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFD97706))
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "শিক্ষক পরিচিতি পত্র • TEACHER ID CARD",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        // 3:4 Framed Portrait Photo
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFE8F4EF),
                            modifier = Modifier
                                .size(width = 88.dp, height = 108.dp)
                                .border(1.5.dp, Color(0xFF006A4E), RoundedCornerShape(10.dp))
                                .clip(RoundedCornerShape(10.dp))
                        ) {
                            if (photoBitmap != null) {
                                Image(
                                    bitmap = photoBitmap,
                                    contentDescription = "Teacher photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = Color(0xFF006A4E),
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = if (isBn) "ছবি" else "Photo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF006A4E)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = bnTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        if (enTitle.isNotBlank()) {
                            Text(
                                text = enTitle,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF334155),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        Surface(
                            color = Color(0xFFE8F4EF),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = designationLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF005C44),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        // Metadata Table Card
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                IdCardInfoRow(
                                    label = "IPEMIS ID",
                                    value = member.ipemisId.trim().ifBlank { "—" },
                                    monospace = true
                                )
                                HorizontalDivider(color = Color(0xFFE2E8F0))
                                IdCardInfoRow(
                                    label = if (isBn) "মোবাইল" else "Mobile",
                                    value = member.phoneNumber.trim().ifBlank { "—" },
                                    monospace = true
                                )
                                if (member.classTeacherOf.isNotBlank()) {
                                    HorizontalDivider(color = Color(0xFFE2E8F0))
                                    IdCardInfoRow(
                                        label = if (isBn) "শ্রেণি শিক্ষক" else "Class Duty",
                                        value = strings.localizeClass(member.classTeacherOf),
                                        monospace = false
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Footer Strip
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF006A4E))
                                .padding(vertical = 6.dp, horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Code: $displaySchoolCode • EMIS: $emisCode",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFE2F5EB),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Text(
                    text = if (isBn) {
                        "স্ট্যান্ডার্ড CR80 সাইজ (৫৪ × ৮৫.৬ মিমি) — সামনের ও পেছনের অংশ সহ A4 PDF ও প্রিন্টের জন্য প্রস্তুত।"
                    } else {
                        "Standard CR80 print size (54 × 85.6 mm) — Front & Back sides formatted on A4 with cut guides."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (isExporting) return@Button
                            isExporting = true
                            scope.launch {
                                try {
                                    val bytes = withContext(Dispatchers.IO) {
                                        val resolvedBytes = photoBytes ?: LocalPhotoStore.ensureTeacherPhotoBytesAsync(context, schoolId, member)
                                        ReportExporter.buildTeacherIdCardPdfBytes(
                                            member = member,
                                            schoolNameEn = schoolNameEn,
                                            schoolNameBn = schoolNameBn,
                                            displaySchoolCode = displaySchoolCode,
                                            emisCode = emisCode,
                                            upazilaDistrict = upazilaDistrict,
                                            teacherPhotoBytes = resolvedBytes,
                                            year = selectedYear
                                        )
                                    }
                                    val fileName = ReportExporter.buildTeacherIdCardFileName(member, "pdf")
                                    ReportExporter.printPdfBytes(
                                        context = context,
                                        jobName = "Teacher ID Card - ${member.effectiveDisplayName()}",
                                        pdfBytes = bytes,
                                        fallbackShareFileName = fileName
                                    )
                                } catch (e: Exception) {
                                    Toast.makeText(
                                        context,
                                        e.message ?: "Could not generate ID Card PDF.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } finally {
                                    isExporting = false
                                }
                            }
                        },
                        enabled = !isExporting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF006A4E),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("teacher_id_card_print_pdf_button")
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isBn) "প্রিন্ট / সেভ PDF" else "Print / Save PDF",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    FilledTonalButton(
                        onClick = {
                            if (isExporting) return@FilledTonalButton
                            isExporting = true
                            scope.launch {
                                try {
                                    val bytes = withContext(Dispatchers.IO) {
                                        val resolvedBytes = photoBytes ?: LocalPhotoStore.ensureTeacherPhotoBytesAsync(context, schoolId, member)
                                        ReportExporter.buildTeacherIdCardPdfBytes(
                                            member = member,
                                            schoolNameEn = schoolNameEn,
                                            schoolNameBn = schoolNameBn,
                                            displaySchoolCode = displaySchoolCode,
                                            emisCode = emisCode,
                                            upazilaDistrict = upazilaDistrict,
                                            teacherPhotoBytes = resolvedBytes,
                                            year = selectedYear
                                        )
                                    }
                                    val fileName = ReportExporter.buildTeacherIdCardFileName(member, "pdf")
                                    ReportExporter.shareFile(
                                        context = context,
                                        fileName = fileName,
                                        mimeType = "application/pdf",
                                        bytes = bytes,
                                        chooserTitle = if (isBn) "শিক্ষক আইডি কার্ড শেয়ার" else "Share Teacher ID Card"
                                    )
                                } catch (e: Exception) {
                                    Toast.makeText(
                                        context,
                                        e.message ?: "Could not share ID Card PDF.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } finally {
                                    isExporting = false
                                }
                            }
                        },
                        enabled = !isExporting,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("teacher_id_card_share_pdf_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = if (isBn) "শেয়ার PDF" else "Share PDF", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBn) "শেয়ার" else "Share")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("teacher_id_card_close_button")
            ) {
                Text(if (isBn) "বন্ধ করুন" else "Close")
            }
        }
    )
}

@Composable
private fun IdCardInfoRow(
    label: String,
    value: String,
    monospace: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF475569)
        )
        Text(
            text = value,
            fontFamily = if (monospace) JetBrainsMonoFontFamily else null,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
