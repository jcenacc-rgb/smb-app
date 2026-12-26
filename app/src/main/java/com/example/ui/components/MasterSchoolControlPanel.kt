package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.firebase.IssuedMasterPinPayload
import com.example.data.model.ManagedSchoolRegistryEntry
import com.example.data.model.MasterPinOtpGenerator
import com.example.data.model.MasterRequestStatuses
import com.example.data.model.MasterRequestTypes
import com.example.data.model.MasterSchoolRequestRecord
import com.example.data.model.SchoolDefaults
import com.example.data.model.SchoolDeleteValidationResult
import com.example.data.model.SchoolStatusValues
import com.example.data.model.ServerClockHelper
import com.example.data.model.ThreeStepSchoolDeleteValidator
import com.example.data.model.normalizeSchoolId
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay

/**
 * Master School (139783) Control Plane ONLY.
 * Strictly isolated from other schools' Data Plane (zero students/marks/attendance exposed).
 */
@Composable
fun MasterSchoolControlPanel(
    currentSchoolId: String,
    isAdmin: Boolean,
    isBangla: Boolean,
    isSaving: Boolean,
    serverOffsetMs: Long,
    requests: List<MasterSchoolRequestRecord>,
    managedSchools: List<ManagedSchoolRegistryEntry>,
    lastIssuedPin: IssuedMasterPinPayload?,
    onIssueOneTimePin: (MasterSchoolRequestRecord) -> Unit,
    onRejectRequest: (MasterSchoolRequestRecord) -> Unit,
    onUpdateSchoolStatus: (schoolId: String, newStatus: String) -> Unit,
    onVerifyMasterCredential: ((String) -> Boolean)?,
    onSoftArchiveSchool: (ManagedSchoolRegistryEntry) -> Unit,
    onHardPurgeDemoSchool: (ManagedSchoolRegistryEntry) -> Unit,
    modifier: Modifier = Modifier,
    masterSchoolNameFallback: String = "",
    masterAdminNameFallback: String = "",
    onIssuePinForSchool: (ManagedSchoolRegistryEntry) -> Unit = {},
    onSyncDirectory: () -> Unit = {},
    onApproveRequest: (MasterSchoolRequestRecord) -> Unit = {},
    onModifySchool: (
        schoolId: String,
        schoolName: String,
        schoolStatus: String,
        emisCode: String,
        upazilaDistrict: String,
        adminName: String,
        adminPhone: String,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, done -> done() }
) {
    if (!isAdmin || !SchoolDefaults.isMasterSchool(currentSchoolId)) return

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var tickNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        onSyncDirectory()
        while (true) {
            tickNowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val syncedNowMs = ServerClockHelper.syncedNowMs(serverOffsetMs, tickNowMs)

    var deleteTargetSchool by remember { mutableStateOf<ManagedSchoolRegistryEntry?>(null) }
    var editTargetSchool by remember { mutableStateOf<ManagedSchoolRegistryEntry?>(null) }
    var directorySearch by remember { mutableStateOf("") }

    val activeRequests = remember(requests) {
        requests.filter {
            val st = MasterRequestStatuses.normalize(it.status)
            st == MasterRequestStatuses.PENDING || st == MasterRequestStatuses.PIN_ISSUED
        }
    }

    // Guarantee Master School (139783) is always visible and pinned first, deduplicated by schoolId
    val effectiveDirectory = remember(managedSchools, masterSchoolNameFallback, masterAdminNameFallback, isBangla) {
        val fallbackMaster = ManagedSchoolRegistryEntry(
            schoolId = SchoolDefaults.SCHOOL_CODE,
            displaySchoolCode = SchoolDefaults.SCHOOL_CODE,
            schoolName = masterSchoolNameFallback.ifBlank {
                if (isBangla) SchoolDefaults.SCHOOL_NAME_BN else SchoolDefaults.SCHOOL_NAME_EN
            },
            emisCode = SchoolDefaults.EMIS_CODE,
            adminName = masterAdminNameFallback,
            schoolStatus = SchoolStatusValues.ACTIVE,
            isMasterSchool = true
        )
        val hasMaster = managedSchools.any { it.isProtectedMaster() }
        val combined = if (hasMaster) managedSchools else listOf(fallbackMaster) + managedSchools
        combined.sortedWith(
            compareByDescending<ManagedSchoolRegistryEntry> { it.isProtectedMaster() }
                .thenByDescending { it.updatedAtMs }
                .thenBy { it.schoolName.lowercase() }
        ).distinctBy { normalizeSchoolId(it.schoolId) }
    }

    val filteredDirectory = remember(effectiveDirectory, directorySearch) {
        val q = directorySearch.trim().lowercase()
        if (q.isBlank()) effectiveDirectory
        else effectiveDirectory.filter { entry ->
            entry.schoolId.lowercase().contains(q) ||
                entry.schoolName.lowercase().contains(q) ||
                entry.adminName.lowercase().contains(q) ||
                entry.adminPhone.lowercase().contains(q) ||
                entry.normalizedStatus().lowercase().contains(q)
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("master_school_control_panel")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AdminPanelSettings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBangla) {
                            "মাস্টার স্কুল কন্ট্রোল সেন্টার (Control Plane)"
                        } else {
                            "Master School Control Plane (139783)"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBangla) {
                            "নতুন স্কুল অনুমোদন, ৫-মিনিটের পিন ইস্যু, রিসেট ও স্কুল স্ট্যাটাস নিয়ন্ত্রণ"
                        } else {
                            "Manage school requests, 5-min one-time PINs, resets & school statuses"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Control-Plane vs Data-Plane Privacy Wall Banner
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isBangla) {
                            "প্রাইভেসি ওয়াল সক্রিয়: মাস্টার অ্যাডমিন শুধুমাত্র স্কুল অনুরোধ ও পিন নিয়ন্ত্রণ করবেন — অন্য স্কুলের শিক্ষার্থী বা নম্বরপত্র কখনোই দেখা যাবে না।"
                        } else {
                            "Privacy Wall Active: Only school requests, admins & PINs are visible — other schools' students and marksheets are strictly isolated."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            // Transient in-session display of just-issued 5-min One-Time PIN (Copy / WhatsApp Share)
            if (lastIssuedPin != null) {
                val remSec = ServerClockHelper.remainingSeconds(
                    issuedAtMs = lastIssuedPin.expiresAtMs - ServerClockHelper.PIN_TTL_MS,
                    serverNowMs = syncedNowMs
                )
                val shareMsg = remember(lastIssuedPin) {
                    MasterPinOtpGenerator.buildWhatsAppOneTimePinMessage(
                        requestType = lastIssuedPin.request.requestType,
                        schoolName = lastIssuedPin.request.schoolName,
                        schoolId = lastIssuedPin.request.schoolId,
                        adminName = lastIssuedPin.request.adminName,
                        oneTimePin = lastIssuedPin.plainOneTimePin
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("master_issued_pin_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isBangla) {
                                "৫-মিনিটের ১-বারের পিন তৈরি হয়েছে (${lastIssuedPin.request.schoolId})"
                            } else {
                                "5-Min One-Time PIN Issued (${lastIssuedPin.request.schoolId})"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = lastIssuedPin.plainOneTimePin,
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (remSec > 0L) {
                                    "${ServerClockHelper.formatCountdownMmSs(remSec)}"
                                } else {
                                    if (isBangla) "মেয়াদ শেষ" else "EXPIRED"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = if (remSec > 0L) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.error
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(lastIssuedPin.plainOneTimePin))
                                    Toast.makeText(
                                        context,
                                        if (isBangla) "১-বারের পিন কপি হয়েছে" else "One-time PIN copied",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("master_copy_otp_button")
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isBangla) "পিন কপি" else "Copy PIN", maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    val digits = lastIssuedPin.request.normalizedDigits
                                    val waUri = if (digits.length >= 10) {
                                        val intl = if (digits.startsWith("0")) "88$digits" else digits
                                        "https://wa.me/$intl?text=${Uri.encode(shareMsg)}"
                                    } else {
                                        "https://wa.me/?text=${Uri.encode(shareMsg)}"
                                    }
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(waUri)))
                                    }.onFailure {
                                        clipboard.setText(AnnotatedString(shareMsg))
                                        Toast.makeText(
                                            context,
                                            if (isBangla) "বার্তা কপি হয়েছে" else "Message copied",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("master_whatsapp_otp_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("WhatsApp", maxLines = 1)
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            // Section 1 (TOP — UNCONDITIONAL): All Existing Schools Directory (Control-Plane Metadata Only)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBangla) {
                        "১. বিদ্যমান সকল স্কুলের তালিকা ও নিয়ন্ত্রণ (${effectiveDirectory.size})"
                    } else {
                        "1. Existing Schools Directory (${effectiveDirectory.size})"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    enabled = !isSaving,
                    onClick = onSyncDirectory,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("master_sync_directory_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = if (isBangla) "স্কুল তালিকা সিঙ্ক" else "Sync directory"
                    )
                }
            }

            if (effectiveDirectory.size > 3) {
                OutlinedTextField(
                    value = directorySearch,
                    onValueChange = { directorySearch = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    label = { Text(if (isBangla) "নাম বা কোড দিয়ে খুঁজুন" else "Search by name, ID, or admin") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("master_directory_search_input")
                )
            }

            if (filteredDirectory.isEmpty()) {
                Text(
                    text = if (isBangla) "সার্চের সাথে মিল থাকা কোনো স্কুল পাওয়া যায়নি।" else "No matching schools found.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                filteredDirectory.forEach { entry ->
                    val isMaster = entry.isProtectedMaster()
                    val status = entry.normalizedStatus()
                    val hasActiveReq = activeRequests.any { it.schoolId.equals(entry.schoolId, ignoreCase = true) }
                    Surface(
                        color = if (isMaster) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isMaster) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("master_school_row_${entry.schoolId}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${entry.schoolName} (${entry.schoolId})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            entry.adminName.takeIf { it.isNotBlank() }?.let { "Admin: $it" },
                                            entry.adminPhone.takeIf { it.isNotBlank() },
                                            entry.emisCode.takeIf { it.isNotBlank() }?.let { "EMIS: $it" }
                                        ).joinToString(" • ").ifBlank { entry.upazilaDistrict },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    color = when {
                                        isMaster -> MaterialTheme.colorScheme.primary
                                        status == SchoolStatusValues.ACTIVE -> MaterialTheme.colorScheme.secondaryContainer
                                        else -> MaterialTheme.colorScheme.errorContainer
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.testTag(
                                        if (isMaster) "master_school_locked_badge" else "master_school_status_${entry.schoolId}"
                                    )
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        if (isMaster) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                        Text(
                                            text = if (isMaster) {
                                                if (isBangla) "লকড • মাস্টার" else "LOCKED • MASTER"
                                            } else {
                                                SchoolStatusValues.displayLabel(status, isBangla)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isMaster) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            if (isMaster) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (isBangla) {
                                                "মাস্টার স্কুল (139783) স্থায়ীভাবে লকড — স্থগিত বা ডিলিট করা যাবে না।"
                                            } else {
                                                "Primary master school (139783) is locked and undeleteable."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    OutlinedButton(
                                        enabled = false,
                                        onClick = {},
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("master_school_delete_locked_indicator")
                                    ) {
                                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isBangla) "লকড" else "Locked", maxLines = 1)
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        enabled = !isSaving,
                                        onClick = { editTargetSchool = entry },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("master_edit_school_${entry.schoolId}")
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isBangla) "এডিট" else "Modify", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        enabled = !isSaving,
                                        onClick = { deleteTargetSchool = entry },
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("master_delete_school_${entry.schoolId}")
                                    ) {
                                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isBangla) "ডিলিট" else "Delete", maxLines = 1)
                                    }
                                }
                                if (status != SchoolStatusValues.PURGED) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (status == SchoolStatusValues.ACTIVE || status == SchoolStatusValues.DEMO) {
                                            OutlinedButton(
                                                enabled = !isSaving,
                                                onClick = { onUpdateSchoolStatus(entry.schoolId, SchoolStatusValues.SUSPENDED) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("master_suspend_school_${entry.schoolId}")
                                            ) {
                                                Icon(Icons.Rounded.PauseCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(if (isBangla) "স্থগিত" else "Suspend", maxLines = 1)
                                            }
                                        } else {
                                            OutlinedButton(
                                                enabled = !isSaving,
                                                onClick = { onUpdateSchoolStatus(entry.schoolId, SchoolStatusValues.ACTIVE) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("master_restore_school_${entry.schoolId}")
                                            ) {
                                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(if (isBangla) "সক্রিয়" else "Restore", maxLines = 1)
                                            }
                                        }
                                        if (entry.adminPhone.isNotBlank() || hasActiveReq) {
                                            OutlinedButton(
                                                enabled = !isSaving,
                                                onClick = { onIssuePinForSchool(entry) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("master_school_issue_pin_${entry.schoolId}")
                                            ) {
                                                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = if (isBangla) "৫-মিঃ পিন" else "5-Min PIN",
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            // Section 2: Pending School Approval & Admin PIN Reset Queue
            Text(
                text = if (isBangla) {
                    "২. স্কুল অনুমোদন ও পিন রিসেট অনুরোধ (${activeRequests.size})"
                } else {
                    "2. Pending School Approvals & PIN Resets (${activeRequests.size})"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            if (activeRequests.isEmpty()) {
                Text(
                    text = if (isBangla) "বর্তমানে কোনো পেন্ডিং স্কুল অনুমোদন বা রিসেট অনুরোধ নেই।" else "No pending school approval or admin reset requests.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                activeRequests.forEach { req ->
                    val isReset = MasterRequestTypes.normalize(req.requestType) == MasterRequestTypes.ADMIN_PIN_RESET
                    val isIssued = MasterRequestStatuses.normalize(req.status) == MasterRequestStatuses.PIN_ISSUED
                    val isExpired = req.isPinExpired(syncedNowMs)
                    val remSec = req.remainingPinSeconds(syncedNowMs)

                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("master_request_row_${req.requestId}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isReset) {
                                        if (isBangla) "অ্যাডমিন পিন রিসেট" else "ADMIN PIN RESET"
                                    } else {
                                        if (isBangla) "নতুন স্কুল আবেদন" else "NEW SCHOOL REQUEST"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isReset) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = when {
                                        isExpired -> if (isBangla) "মেয়াদ শেষ" else "EXPIRED"
                                        isIssued -> ServerClockHelper.formatCountdownMmSs(remSec)
                                        else -> "pending_approval"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = if (isExpired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "${req.schoolName.ifBlank { req.schoolId }} (${req.schoolId})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = buildString {
                                    append(if (isBangla) "অ্যাডমিন: " else "Admin: ")
                                    append(req.adminName.ifBlank { "-" })
                                    if (req.adminPhone.isNotBlank()) append(" • ${req.adminPhone}")
                                    if (req.emisCode.isNotBlank()) append(" • EMIS: ${req.emisCode}")
                                    if (req.upazilaDistrict.isNotBlank()) append("\n${req.upazilaDistrict}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!isReset) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        enabled = !isSaving,
                                        onClick = { onApproveRequest(req) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("master_approve_req_${req.requestId}")
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isBangla) "অনুমোদন" else "Approve", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        enabled = !isSaving,
                                        onClick = { onRejectRequest(req) },
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("master_reject_req_${req.requestId}")
                                    ) {
                                        Text(if (isBangla) "বাতিল" else "Reject", maxLines = 1)
                                    }
                                }
                                OutlinedButton(
                                    enabled = !isSaving,
                                    onClick = { onIssueOneTimePin(req) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("master_issue_pin_${req.requestId}")
                                ) {
                                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isIssued) {
                                            if (isBangla) "নতুন ৫-মিঃ পিন দিন" else "Re-issue 5-Min PIN"
                                        } else {
                                            if (isBangla) "৫-মিঃ পিন ইস্যু করুন" else "Issue 5-Min PIN"
                                        },
                                        maxLines = 1
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        enabled = !isSaving,
                                        onClick = { onIssueOneTimePin(req) },
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .height(48.dp)
                                            .testTag("master_issue_pin_${req.requestId}")
                                    ) {
                                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (isIssued) {
                                                if (isBangla) "নতুন ৫-মিঃ পিন দিন" else "Re-issue 5-Min PIN"
                                            } else {
                                                if (isBangla) "৫-মিঃ পিন ইস্যু করুন" else "Issue 5-Min PIN"
                                            },
                                            maxLines = 1
                                        )
                                    }
                                    OutlinedButton(
                                        enabled = !isSaving,
                                        onClick = { onRejectRequest(req) },
                                        modifier = Modifier
                                            .weight(0.8f)
                                            .height(48.dp)
                                            .testTag("master_reject_req_${req.requestId}")
                                    ) {
                                        Text(if (isBangla) "বাতিল" else "Reject", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val targetForEdit = editTargetSchool
    if (targetForEdit != null && !targetForEdit.isProtectedMaster()) {
        ModifySchoolMetadataDialog(
            school = targetForEdit,
            isBangla = isBangla,
            isSaving = isSaving,
            onDismiss = { editTargetSchool = null },
            onSave = { name, status, emis, upazila, admName, admPhone ->
                onModifySchool(
                    targetForEdit.schoolId,
                    name,
                    status,
                    emis,
                    upazila,
                    admName,
                    admPhone
                ) { editTargetSchool = null }
            },
            onIssueOneTimePin = {
                editTargetSchool = null
                onIssuePinForSchool(targetForEdit)
            }
        )
    }

    val targetForDelete = deleteTargetSchool
    if (targetForDelete != null && !targetForDelete.isProtectedMaster()) {
        ThreeStepSchoolDeleteDialog(
            school = targetForDelete,
            isBangla = isBangla,
            onVerifyMasterCredential = onVerifyMasterCredential,
            onDismiss = { deleteTargetSchool = null },
            onSoftArchive = {
                deleteTargetSchool = null
                onSoftArchiveSchool(targetForDelete)
            },
            onConfirmHardPurge = {
                deleteTargetSchool = null
                onHardPurgeDemoSchool(targetForDelete)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModifySchoolMetadataDialog(
    school: ManagedSchoolRegistryEntry,
    isBangla: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        schoolName: String,
        schoolStatus: String,
        emisCode: String,
        upazilaDistrict: String,
        adminName: String,
        adminPhone: String
    ) -> Unit,
    onIssueOneTimePin: () -> Unit
) {
    var schoolName by remember(school.schoolId) { mutableStateOf(school.schoolName) }
    var selectedStatus by remember(school.schoolId) {
        mutableStateOf(
            school.normalizedStatus().takeUnless { it == SchoolStatusValues.PURGED } ?: SchoolStatusValues.ACTIVE
        )
    }
    var emisCode by remember(school.schoolId) { mutableStateOf(school.emisCode) }
    var upazilaDistrict by remember(school.schoolId) { mutableStateOf(school.upazilaDistrict) }
    var adminName by remember(school.schoolId) { mutableStateOf(school.adminName) }
    var adminPhone by remember(school.schoolId) { mutableStateOf(school.adminPhone) }
    var localError by remember { mutableStateOf<String?>(null) }

    val statusOptions = listOf(
        SchoolStatusValues.ACTIVE,
        SchoolStatusValues.DEMO,
        SchoolStatusValues.SUSPENDED,
        SchoolStatusValues.SOFT_ARCHIVED
    )

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
        title = {
            Text(
                if (isBangla) "স্কুলের তথ্য পরিবর্তন (${school.schoolId})"
                else "Modify School (${school.schoolId})"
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
                    value = schoolName,
                    onValueChange = { schoolName = it },
                    label = { Text(if (isBangla) "স্কুলের নাম" else "School Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("modify_school_name_input")
                )

                Text(
                    text = if (isBangla) "স্ট্যাটাস (Status)" else "Status",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    statusOptions.forEach { st ->
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = st },
                            label = { Text(SchoolStatusValues.displayLabel(st, isBangla), maxLines = 1) },
                            modifier = Modifier.testTag("modify_school_status_${st.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = adminName,
                    onValueChange = { adminName = it },
                    label = { Text(if (isBangla) "অ্যাডমিনের নাম" else "Admin Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("modify_school_admin_name_input")
                )
                OutlinedTextField(
                    value = adminPhone,
                    onValueChange = { adminPhone = it },
                    label = { Text(if (isBangla) "অ্যাডমিন মোবাইল নম্বর" else "Admin Mobile") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("modify_school_admin_phone_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = emisCode,
                        onValueChange = { emisCode = it },
                        label = { Text("EMIS") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = upazilaDistrict,
                        onValueChange = { upazilaDistrict = it },
                        label = { Text(if (isBangla) "উপজেলা/জেলা" else "Upazila/District") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                }

                OutlinedButton(
                    enabled = !isSaving && adminPhone.trim().isNotBlank(),
                    onClick = onIssueOneTimePin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("modify_school_issue_pin_button")
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isBangla) "৫-মিনিটের ১-বারের রিসেট পিন ইস্যু করুন"
                        else "Issue 5-Min One-Time Reset PIN",
                        maxLines = 1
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
                    if (schoolName.trim().isBlank()) {
                        localError = if (isBangla) "স্কুলের নাম লিখুন।" else "Enter a school name."
                        return@Button
                    }
                    localError = null
                    onSave(schoolName, selectedStatus, emisCode, upazilaDistrict, adminName, adminPhone)
                },
                modifier = Modifier.testTag("modify_school_save_button")
            ) {
                Text(if (isBangla) "সংরক্ষণ করুন" else "Save Changes")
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
fun ThreeStepSchoolDeleteDialog(
    school: ManagedSchoolRegistryEntry,
    isBangla: Boolean,
    onVerifyMasterCredential: ((String) -> Boolean)?,
    onDismiss: () -> Unit,
    onSoftArchive: () -> Unit,
    onConfirmHardPurge: () -> Unit,
    isSelfSchoolDelete: Boolean = false,
    onSoftArchiveWithCredentials: ((String, String) -> Unit)? = null,
    onConfirmHardPurgeWithCredentials: ((String, String) -> Unit)? = null
) {
    // Hard defense-in-depth exclusion: Master school (139783) can NEVER open or execute delete
    if (school.isProtectedMaster() || SchoolDefaults.isMasterSchool(school.schoolId)) return

    var step by remember { mutableIntStateOf(1) }
    var typedSchoolId by remember { mutableStateOf("") }
    var credential1 by remember { mutableStateOf("") }
    var credential2 by remember { mutableStateOf("") }
    var showCredentials by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = if (isBangla) {
                    "৩-ধাপে স্কুল সুরক্ষা ও ডিলিট (ধাপ $step/৩)"
                } else {
                    "3-Step School Delete (Step $step/3)"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = school.schoolName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = "School ID: ${school.schoolId}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }

                when (step) {
                    1 -> {
                        Text(
                            text = if (isSelfSchoolDelete) {
                                if (isBangla) {
                                    "ধাপ ১/৩: সতর্কতা! আপনি আপনার নিজস্ব স্কুল '${school.schoolName}' (${school.schoolId}) আর্কাইভ বা মুছে ফেলতে যাচ্ছেন। এটি শুধুমাত্র এই স্কুলের অ্যাকাউন্ট ও রেকর্ড প্রভাবিত করবে — মাস্টার স্কুল বা অন্য কোনো স্কুলে কোনো প্রভাব পড়বে না। নিশ্চিত করতে নিচে ঠিক স্কুল কোডটি লিখুন:"
                                } else {
                                    "Step 1/3: Warning! Deleting '${school.schoolName}' (${school.schoolId}) removes ONLY this school's account and records. Other schools and the Master school are completely unaffected. Type exact School ID (${school.schoolId}) to continue:"
                                }
                            } else {
                                if (isBangla) {
                                    "ধাপ ১/৩: নিশ্চিত করুন যে আপনি '${school.schoolName}' (${school.schoolId}) আর্কাইভ/ডিলিট করতে চান। এটি মাস্টার স্কুল (139783) নয়। নিশ্চিত করতে নিচে ঠিক স্কুল কোডটি লিখুন:"
                                } else {
                                    "Step 1/3: Type exact School ID (${school.schoolId}) to confirm action on '${school.schoolName}':"
                                }
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = typedSchoolId,
                            onValueChange = { typedSchoolId = it.uppercase() },
                            label = { Text(if (isBangla) "স্কুল কোড লিখুন: ${school.schoolId}" else "Type School ID: ${school.schoolId}") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("delete_school_step1_id_input")
                        )
                    }
                    2 -> {
                        Text(
                            text = if (isSelfSchoolDelete) {
                                if (isBangla) {
                                    "ধাপ ২/৩: যাচাইকরণের জন্য আপনার স্কুল অ্যাডমিন পাসওয়ার্ড অথবা পিন প্রথমবার লিখুন।"
                                } else {
                                    "Step 2/3: Enter your School Admin Password/PIN (#1) to verify."
                                }
                            } else {
                                if (isBangla) {
                                    "ধাপ ২/৩: মাস্টার অ্যাডমিনের পাসওয়ার্ড অথবা পিন প্রথমবার লিখুন।"
                                } else {
                                    "Step 2/3: Enter Master Admin Password/PIN (#1)."
                                }
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = credential1,
                            onValueChange = { credential1 = it },
                            label = {
                                Text(
                                    if (isSelfSchoolDelete) {
                                        if (isBangla) "অ্যাডমিন পাসওয়ার্ড/পিন (১ম বার)" else "Admin Password / PIN #1"
                                    } else {
                                        if (isBangla) "মাস্টার পাসওয়ার্ড/পিন (১ম বার)" else "Master Password / PIN #1"
                                    }
                                )
                            },
                            trailingIcon = {
                                IconButton(onClick = { showCredentials = !showCredentials }, modifier = Modifier.size(48.dp)) {
                                    Icon(
                                        imageVector = if (showCredentials) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle password"
                                    )
                                }
                            },
                            visualTransformation = if (showCredentials) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("delete_school_step2_pin_input")
                        )
                    }
                    3 -> {
                        Text(
                            text = if (isSelfSchoolDelete) {
                                if (isBangla) {
                                    "ধাপ ৩/৩: চূড়ান্ত নিশ্চিতকরণের জন্য আপনার স্কুল অ্যাডমিন পাসওয়ার্ড/পিন ২য় বার লিখুন। উভয় পিন মিলতে ও সঠিক হতে হবে। ডেটা সুরক্ষায় Soft-Archive সুপারিশকৃত।"
                                } else {
                                    "Step 3/3: Re-enter your School Admin Password/PIN (#2). Both entries must match and verify before deletion proceeds."
                                }
                            } else {
                                if (isBangla) {
                                    "ধাপ ৩/৩: নিশ্চিতকরণের জন্য মাস্টার অ্যাডমিনের পাসওয়ার্ড/পিন ২য় বার লিখুন। ডেটা নিরাপদ রাখতে Soft-Archive সুপারিশকৃত (Demo হলেই কেবল স্থায়ী ডিলিট করুন)।"
                                } else {
                                    "Step 3/3: Re-enter Master Admin Password/PIN (#2) to confirm. Soft-Archive is recommended; Hard Purge permanently removes demo school data."
                                }
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = credential2,
                            onValueChange = { credential2 = it },
                            label = {
                                Text(
                                    if (isSelfSchoolDelete) {
                                        if (isBangla) "অ্যাডমিন পাসওয়ার্ড/পিন (২য় বার)" else "Admin Password / PIN #2"
                                    } else {
                                        if (isBangla) "মাস্টার পাসওয়ার্ড/পিন (২য় বার)" else "Master Password / PIN #2"
                                    }
                                )
                            },
                            trailingIcon = {
                                IconButton(onClick = { showCredentials = !showCredentials }, modifier = Modifier.size(48.dp)) {
                                    Icon(
                                        imageVector = if (showCredentials) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle password"
                                    )
                                }
                            },
                            visualTransformation = if (showCredentials) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("delete_school_step3_pin_input")
                        )
                    }
                }

                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            when (step) {
                1 -> {
                    Button(
                        onClick = {
                            when (val check = ThreeStepSchoolDeleteValidator.validateStep1(school.schoolId, typedSchoolId)) {
                                is SchoolDeleteValidationResult.Valid -> {
                                    errorMsg = null
                                    step = 2
                                }
                                is SchoolDeleteValidationResult.Invalid -> {
                                    errorMsg = if (isBangla) check.messageBn else check.messageEn
                                }
                            }
                        },
                        modifier = Modifier.testTag("delete_school_step1_next")
                    ) {
                        Text(if (isBangla) "পরবর্তী (ধাপ ২)" else "Next (Step 2)")
                    }
                }
                2 -> {
                    Button(
                        onClick = {
                            when (val check = ThreeStepSchoolDeleteValidator.validateStep2(credential1)) {
                                is SchoolDeleteValidationResult.Valid -> {
                                    errorMsg = null
                                    step = 3
                                }
                                is SchoolDeleteValidationResult.Invalid -> {
                                    errorMsg = if (isBangla) check.messageBn else check.messageEn
                                }
                            }
                        },
                        modifier = Modifier.testTag("delete_school_step2_next")
                    ) {
                        Text(if (isBangla) "পরবর্তী (ধাপ ৩)" else "Next (Step 3)")
                    }
                }
                else -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                val verifier = onVerifyMasterCredential ?: { false }
                                when (val check = ThreeStepSchoolDeleteValidator.validateStep3(school.schoolId, credential1, credential2, verifier)) {
                                    is SchoolDeleteValidationResult.Valid -> {
                                        if (onSoftArchiveWithCredentials != null) {
                                            onSoftArchiveWithCredentials(credential1, credential2)
                                        } else {
                                            onSoftArchive()
                                        }
                                    }
                                    is SchoolDeleteValidationResult.Invalid -> {
                                        errorMsg = if (isBangla) check.messageBn else check.messageEn
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("delete_school_soft_archive_button")
                        ) {
                            Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBangla) "সফট-আর্কাইভ করুন (নিরাপদ)" else "Soft-Archive (Safe)")
                        }
                        OutlinedButton(
                            onClick = {
                                val verifier = onVerifyMasterCredential ?: { false }
                                when (val check = ThreeStepSchoolDeleteValidator.validateStep3(school.schoolId, credential1, credential2, verifier)) {
                                    is SchoolDeleteValidationResult.Valid -> {
                                        if (onConfirmHardPurgeWithCredentials != null) {
                                            onConfirmHardPurgeWithCredentials(credential1, credential2)
                                        } else {
                                            onConfirmHardPurge()
                                        }
                                    }
                                    is SchoolDeleteValidationResult.Invalid -> {
                                        errorMsg = if (isBangla) check.messageBn else check.messageEn
                                    }
                                }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("delete_school_hard_purge_button")
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (isSelfSchoolDelete) {
                                    if (isBangla) "এই স্কুলটি স্থায়ীভাবে মুছুন" else "Permanently Delete School"
                                } else {
                                    if (isBangla) "স্থায়ীভাবে মুছুন (ডেমো স্কুল)" else "Hard Purge (Demo Only)"
                                }
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBangla) "বাতিল" else "Cancel")
            }
        }
    )
}
