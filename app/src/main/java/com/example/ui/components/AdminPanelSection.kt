package com.example.ui.components

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditLogEntry
import com.example.data.model.DpeHolidayEntry
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamTermConfig
import com.example.data.model.GuardianAccountMember
import com.example.data.model.PersistentUndoPayload
import com.example.data.model.PinAccountRecord
import com.example.data.model.PinSecurityHelper
import com.example.data.model.SchoolTeacherMember
import com.example.data.model.SchoolWorkspace
import com.example.data.model.StudentRecord
import com.example.data.model.SystemSnapshotEntry
import com.example.data.model.TeacherApprovalStatuses
import com.example.data.model.YearArchiveEvaluation
import com.example.data.model.YearEditLockStatus
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings

private enum class AdminHubCategory(val key: String) {
    PEOPLE("people"),
    ACADEMICS("academics"),
    CONTACTS_WA("contacts_wa"),
    RECOVERY("recovery")
}

/**
 * Organized 2x2 Material 3 Category Hub Admin Control Panel.
 * Strictly gated to Admin users (isAdmin == true).
 */
@Composable
fun AdminPanelSection(
    workspace: SchoolWorkspace?,
    selectedYear: Int,
    allStudents: List<StudentRecord>,
    softDeletedStudents: List<StudentRecord>,
    auditLogs: List<AuditLogEntry>,
    systemSnapshots: List<SystemSnapshotEntry>,
    isSaving: Boolean,
    onOpenSubjectCustomizer: () -> Unit,
    onApproveTeacher: (SchoolTeacherMember) -> Unit,
    onRejectTeacher: (SchoolTeacherMember) -> Unit,
    onUndoAuditLog: (AuditLogEntry) -> Unit,
    onRollbackSnapshot: (SystemSnapshotEntry) -> Unit,
    onRestoreSoftDeletedStudent: (StudentRecord) -> Unit,
    onRestoreArchivedMarks: (classLevel: String, uniqueCodeOrKey: String, examId: String, targetSubjectId: String) -> Unit,
    onAutoAssignStudentIds: () -> Unit,
    onFullBackupExcel: () -> Unit,
    onToggleTermPublish: (examId: String, publish: Boolean) -> Unit = { _, _ -> },
    guardianAccounts: List<GuardianAccountMember> = emptyList(),
    onApproveGuardian: (GuardianAccountMember) -> Unit = {},
    onRejectGuardian: (GuardianAccountMember) -> Unit = {},
    onDeleteGuardian: (GuardianAccountMember) -> Unit = {},
    pinAccounts: List<PinAccountRecord> = emptyList(),
    onApprovePinAccount: (PinAccountRecord, String) -> Unit = { _, _ -> },
    onRejectPinAccount: (PinAccountRecord) -> Unit = {},
    onDeletePinAccount: (PinAccountRecord) -> Unit = {},
    yearArchiveEvaluation: YearArchiveEvaluation? = null,
    onToggleArchiveYearLock: (unlock: Boolean) -> Unit = {},
    hasAdminPasswordSet: Boolean = false,
    onVerifyAdminPassword: ((String) -> Boolean)? = null,
    onForceLogoutPinAccount: (PinAccountRecord) -> Unit = {},
    onSaveClassWhatsAppGroupLink: (classKey: String, inviteUrl: String) -> Unit = { _, _ -> },
    localUndoSnapshot: PersistentUndoPayload? = null,
    onRollbackLocalUndo: () -> Unit = {},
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
    ) -> Unit = { _, _, done -> done() },
    holidays: List<DpeHolidayEntry> = emptyList(),
    onSaveHolidayEntries: (List<DpeHolidayEntry>, () -> Unit) -> Unit = { _, done -> done() },
    onImportHolidaysText: (String, () -> Unit) -> Unit = { _, done -> done() },
    onImportHolidayFile: (Uri, () -> Unit) -> Unit = { _, done -> done() },
    onDeleteHolidayEntry: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BN
    val exams = remember(workspace?.examConfigs) { ExamDefaults.ensureThreeExams(workspace?.examConfigs.orEmpty()) }
    val publishedCount = remember(exams) { exams.count { it.publishedForGuardians } }

    val pendingTeachers = remember(workspace?.teachers) {
        workspace?.teachers.orEmpty().filter {
            it.normalizedApprovalStatus() == TeacherApprovalStatuses.PENDING
        }
    }
    val pendingGuardians = remember(guardianAccounts) {
        guardianAccounts.filter {
            it.normalizedApprovalStatus() == TeacherApprovalStatuses.PENDING
        }
    }
    val pendingPinAccounts = remember(pinAccounts) {
        pinAccounts.filter { !it.isPrimaryAdmin && it.normalizedStatus() == TeacherApprovalStatuses.PENDING }
    }
    val totalPendingAccounts = remember(pendingPinAccounts, pendingTeachers, pendingGuardians) {
        val pinDigits = pendingPinAccounts.map {
            PinSecurityHelper.canonicalPhoneDigits(it.phoneNumber.ifBlank { it.normalizedDigits })
        }.filter { it.length >= 10 }.toSet()
        val legacyT = pendingTeachers.count {
            val d = PinSecurityHelper.canonicalPhoneDigits(it.phoneNumber)
            d.isBlank() || d !in pinDigits
        }
        val legacyG = pendingGuardians.count {
            val d = PinSecurityHelper.canonicalPhoneDigits(it.phoneNumber)
            d.isBlank() || d !in pinDigits
        }
        pendingPinAccounts.size + legacyT + legacyG
    }
    val undoableLatestSnapshot = remember(systemSnapshots) {
        systemSnapshots.firstOrNull { !it.rolledBack }
    }
    val studentsWithoutUniqueId = remember(allStudents) {
        allStudents.count { it.uniqueStudentId.isBlank() }
    }
    val validPhoneCount = remember(allStudents) {
        allStudents.count { !it.deleted && it.guardianPhone.isNotBlank() }
    }

    var expandedPanel by remember { mutableStateOf(true) }
    var activeHub by remember { mutableStateOf<AdminHubCategory?>(null) }
    var pendingUnpublishExam by remember { mutableStateOf<ExamTermConfig?>(null) }
    var showArchiveUnlockPasswordDialog by remember { mutableStateOf(false) }
    var archiveUnlockPassword by remember { mutableStateOf("") }
    var archiveUnlockError by remember { mutableStateOf<String?>(null) }
    var pendingUndoTarget by remember { mutableStateOf<UndoPreviewTarget?>(null) }
    var showConfirmLocalUndoDialog by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_panel_section_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Panel Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { expandedPanel = !expandedPanel }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "অ্যাডমিন কন্ট্রোল হাব" else "Admin Control Hub",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBn) {
                            "অনুমোদন, ফলাফল, কন্ট্যাক্ট/WhatsApp ও ব্যাকআপ"
                        } else {
                            "Approvals, Results, Contacts/WhatsApp & Safety"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (totalPendingAccounts > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiary,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "$totalPendingAccounts Pending",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Icon(
                    imageVector = if (expandedPanel) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expandedPanel) "Collapse Admin Panel" else "Expand Admin Panel"
                )
            }

            AnimatedVisibility(visible = expandedPanel) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Compact Status Pill Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AdminStatusPill(
                            text = if (isBn) "অনুমোদন বাকি: $totalPendingAccounts" else "Pending: $totalPendingAccounts",
                            container = if (totalPendingAccounts > 0) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            content = if (totalPendingAccounts > 0) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AdminStatusPill(
                            text = if (isBn) "প্রকাশিত পরীক্ষা: $publishedCount/${exams.size}" else "Published: $publishedCount/${exams.size}",
                            container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            content = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        val archivePillText = when (yearArchiveEvaluation?.status) {
                            YearEditLockStatus.ARCHIVED_LOCKED -> if (isBn) "$selectedYear লকড" else "$selectedYear Locked"
                            YearEditLockStatus.ADMIN_EMERGENCY_UNLOCKED -> if (isBn) "$selectedYear আনলকড" else "$selectedYear Unlocked"
                            YearEditLockStatus.GRACE_PERIOD_EDITABLE -> if (isBn) "$selectedYear গ্রেস (${yearArchiveEvaluation.daysRemainingInGrace}d)" else "$selectedYear Grace (${yearArchiveEvaluation.daysRemainingInGrace}d)"
                            else -> if (isBn) "বর্ষ $selectedYear সক্রিয়" else "$selectedYear Active"
                        }
                        AdminStatusPill(
                            text = archivePillText,
                            container = if (yearArchiveEvaluation?.isArchivedLocked == true) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                            content = if (yearArchiveEvaluation?.isArchivedLocked == true) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }

                    // 1-Click Quick Safeguard Rollback Bar (Always confirms with detailed diff preview)
                    if (undoableLatestSnapshot != null) {
                        FilledTonalButton(
                            onClick = { pendingUndoTarget = UndoPreviewTarget.Snapshot(undoableLatestSnapshot) },
                            enabled = !isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_undo_last_major_update_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isBn) {
                                    "১-ক্লিক রোলব্যাক: ${undoableLatestSnapshot.title}"
                                } else {
                                    "Undo Last Update: ${undoableLatestSnapshot.title}"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else if (localUndoSnapshot != null) {
                        FilledTonalButton(
                            onClick = { showConfirmLocalUndoDialog = true },
                            enabled = !isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_undo_local_persistent_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isBn) {
                                    "সর্বশেষ পরিবর্তন ফেরান: ${localUndoSnapshot.title}"
                                } else {
                                    "Restore Previous State: ${localUndoSnapshot.title}"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val selectedHub = activeHub
                    if (selectedHub == null) {
                        // Clean 2x2 Category Hub Grid
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AdminHubCard(
                                    title = if (isBn) "অ্যাকাউন্ট ও অনুমোদন" else "People & Access",
                                    subtitle = if (isBn) "শিক্ষক ও অভিভাবক অনুমোদন" else "Teachers & Guardians",
                                    badge = if (totalPendingAccounts > 0) "$totalPendingAccounts" else null,
                                    icon = Icons.Rounded.Groups,
                                    tintColor = MaterialTheme.colorScheme.primary,
                                    badgeColor = MaterialTheme.colorScheme.primaryContainer,
                                    onClick = { activeHub = AdminHubCategory.PEOPLE },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_hub_card_people")
                                )
                                AdminHubCard(
                                    title = if (isBn) "ফলাফল ও শিক্ষাবর্ষ" else "Results & Archive",
                                    subtitle = if (isBn) "পাবলিশ, লক ও বিষয় কোড" else "Publish, Lock & Subjects",
                                    badge = "$publishedCount/${exams.size}",
                                    icon = Icons.Rounded.MenuBook,
                                    tintColor = MaterialTheme.colorScheme.secondary,
                                    badgeColor = MaterialTheme.colorScheme.secondaryContainer,
                                    onClick = { activeHub = AdminHubCategory.ACADEMICS },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_hub_card_academics")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AdminHubCard(
                                    title = if (isBn) "কনট্যাক্ট ও WhatsApp" else "Contacts & WhatsApp",
                                    subtitle = if (isBn) "ফোনে সেভ ও গ্রুপ তৈরি" else "Save Phones & Groups",
                                    badge = if (validPhoneCount > 0) "$validPhoneCount" else null,
                                    icon = Icons.Rounded.Contacts,
                                    tintColor = MaterialTheme.colorScheme.tertiary,
                                    badgeColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    onClick = { activeHub = AdminHubCategory.CONTACTS_WA },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_hub_card_contacts_wa")
                                )
                                AdminHubCard(
                                    title = if (isBn) "ব্যাকআপ ও পুনরুদ্ধার" else "Safety & Backup",
                                    subtitle = if (isBn) "অডিট লগ, ট্র্যাশ ও এক্সেল" else "Audit, Trash & Excel",
                                    badge = if (softDeletedStudents.isNotEmpty()) "${softDeletedStudents.size}" else null,
                                    icon = Icons.Rounded.RestoreFromTrash,
                                    tintColor = MaterialTheme.colorScheme.primary,
                                    badgeColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    onClick = { activeHub = AdminHubCategory.RECOVERY },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_hub_card_recovery")
                                )
                            }
                        }
                    } else {
                        // Hub Detail Navigation Bar: Back to Hub + Quick Switch Chips
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = { activeHub = null },
                                    modifier = Modifier
                                        .height(42.dp)
                                        .testTag("admin_hub_back_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "হাব মেনু" else "Admin Hub", style = MaterialTheme.typography.labelMedium)
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    AdminHubCategory.entries.forEach { cat ->
                                        val label = when (cat) {
                                            AdminHubCategory.PEOPLE -> if (isBn) "অনুমোদন" else "People"
                                            AdminHubCategory.ACADEMICS -> if (isBn) "ফলাফল" else "Results"
                                            AdminHubCategory.CONTACTS_WA -> if (isBn) "WhatsApp" else "Contacts"
                                            AdminHubCategory.RECOVERY -> if (isBn) "ব্যাকআপ" else "Backup"
                                        }
                                        FilterChip(
                                            selected = selectedHub == cat,
                                            onClick = { activeHub = cat },
                                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                            modifier = Modifier.testTag("admin_hub_chip_${cat.key}")
                                        )
                                    }
                                }
                            }

                            HorizontalDivider()

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(modifier = Modifier.padding(14.dp)) {
                                    when (selectedHub) {
                                        AdminHubCategory.PEOPLE -> AdminPeopleApprovalsPanel(
                                            pendingTeachers = pendingTeachers,
                                            guardianAccounts = guardianAccounts,
                                            pinAccounts = pinAccounts,
                                            workspaceTeachers = workspace?.teachers.orEmpty(),
                                            schoolId = workspace?.schoolId.orEmpty(),
                                            adminDeviceId = workspace?.adminDeviceId.orEmpty(),
                                            schoolName = workspace?.schoolName.orEmpty(),
                                            schoolCode = workspace?.effectiveDisplaySchoolCode().orEmpty(),
                                            isSaving = isSaving,
                                            isBn = isBn,
                                            onApproveTeacher = onApproveTeacher,
                                            onRejectTeacher = onRejectTeacher,
                                            onApproveGuardian = onApproveGuardian,
                                            onRejectGuardian = onRejectGuardian,
                                            onDeleteGuardian = onDeleteGuardian,
                                            onApprovePinAccount = onApprovePinAccount,
                                            onRejectPinAccount = onRejectPinAccount,
                                            onDeletePinAccount = onDeletePinAccount,
                                            hasAdminPasswordSet = hasAdminPasswordSet,
                                            onVerifyAdminPassword = onVerifyAdminPassword,
                                            onForceLogoutPinAccount = onForceLogoutPinAccount,
                                            onAddTeacherWithPin = onAddTeacherWithPin,
                                            onDeleteTeacherWithVerify = onDeleteTeacherWithVerify
                                        )
                                        AdminHubCategory.ACADEMICS -> AdminAcademicsPanel(
                                            exams = exams,
                                            selectedYear = selectedYear,
                                            yearArchiveEvaluation = yearArchiveEvaluation,
                                            isSaving = isSaving,
                                            isBn = isBn,
                                            strings = strings,
                                            onToggleTermPublish = onToggleTermPublish,
                                            onRequestUnpublishConfirm = { pendingUnpublishExam = it },
                                            onRequestArchiveUnlockDialog = {
                                                archiveUnlockPassword = ""
                                                archiveUnlockError = null
                                                showArchiveUnlockPasswordDialog = true
                                            },
                                            onRelockArchive = { onToggleArchiveYearLock(false) },
                                            onOpenSubjectCustomizer = onOpenSubjectCustomizer,
                                            holidays = holidays,
                                            onSaveHolidayEntries = onSaveHolidayEntries,
                                            onImportHolidaysText = onImportHolidaysText,
                                            onImportHolidayFile = onImportHolidayFile,
                                            onDeleteHolidayEntry = onDeleteHolidayEntry
                                        )
                                        AdminHubCategory.CONTACTS_WA -> AdminContactsWhatsAppPanel(
                                            workspace = workspace,
                                            allStudents = allStudents,
                                            isSaving = isSaving,
                                            isBn = isBn,
                                            strings = strings,
                                            onSaveClassWhatsAppGroupLink = onSaveClassWhatsAppGroupLink
                                        )
                                        AdminHubCategory.RECOVERY -> AdminRecoveryBackupPanel(
                                            exams = exams,
                                            selectedYear = selectedYear,
                                            allStudents = allStudents,
                                            softDeletedStudents = softDeletedStudents,
                                            auditLogs = auditLogs,
                                            studentsWithoutUniqueId = studentsWithoutUniqueId,
                                            isSaving = isSaving,
                                            isBn = isBn,
                                            strings = strings,
                                            onUndoAuditLog = { entry -> pendingUndoTarget = UndoPreviewTarget.AuditLog(entry) },
                                            onRestoreSoftDeletedStudent = onRestoreSoftDeletedStudent,
                                            onRestoreArchivedMarks = onRestoreArchivedMarks,
                                            onAutoAssignStudentIds = onAutoAssignStudentIds,
                                            onFullBackupExcel = onFullBackupExcel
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

    pendingUnpublishExam?.let { targetExam ->
        AlertDialog(
            onDismissRequest = { pendingUnpublishExam = null },
            icon = { Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = {
                Text(
                    text = if (isBn) "ফলাফল সাময়িকভাবে স্থগিত করবেন?" else "Unpublish Term Results?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isBn) {
                        "\"${strings.localizeExamTitle(targetExam)}\" ফলাফল Unpublish করলে সাথে সাথে সকল অভিভাবক পোর্টাল থেকে নম্বর ও গ্রাফ গোপন হয়ে যাবে। শিক্ষক ও অ্যাডমিনরা আগের মতোই সব দেখতে ও সম্পাদনা করতে পারবেন।"
                    } else {
                        "Unpublishing '${strings.localizeExamTitle(targetExam)}' immediately hides this term's marks, status, and graphs from all Guardian accounts. Teachers & Admin retain full access."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingUnpublishExam = null
                        onToggleTermPublish(targetExam.examId, false)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_unpublish_term_button")
                ) {
                    Text(if (isBn) "হ্যাঁ, গোপন করুন (Unpublish)" else "Confirm Unpublish")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUnpublishExam = null }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }

    if (showArchiveUnlockPasswordDialog) {
        AlertDialog(
            onDismissRequest = { showArchiveUnlockPasswordDialog = false },
            icon = { Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = {
                Text(
                    text = if (isBn) "$selectedYear আর্কাইভ আনলক করবেন?" else "Unlock $selectedYear Archive?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBn) {
                            "আগের বছরের আর্কাইভ করা নম্বর জরুরি সংশোধনের জন্য সাময়িকভাবে আনলক করতে অ্যাডমিন পিন / পাসওয়ার্ড দিন।"
                        } else {
                            "Enter your Admin PIN / password to temporarily unlock archived marks for $selectedYear."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (onVerifyAdminPassword != null) {
                        OutlinedTextField(
                            value = archiveUnlockPassword,
                            onValueChange = {
                                archiveUnlockPassword = it
                                archiveUnlockError = null
                            },
                            label = { Text(if (isBn) "অ্যাডমিন পিন / পাসওয়ার্ড" else "Admin PIN / Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            isError = archiveUnlockError != null,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    archiveUnlockError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (onVerifyAdminPassword != null && !onVerifyAdminPassword(archiveUnlockPassword)) {
                            archiveUnlockError = if (isBn) "পিন / পাসওয়ার্ড ভুল হয়েছে।" else "Incorrect Admin PIN / password."
                        } else {
                            showArchiveUnlockPasswordDialog = false
                            onToggleArchiveYearLock(true)
                        }
                    },
                    modifier = Modifier.testTag("confirm_admin_unlock_archive_button")
                ) {
                    Text(if (isBn) "আনলক করুন" else "Unlock Archive")
                }
            },
            dismissButton = {
                TextButton(onClick = { showArchiveUnlockPasswordDialog = false }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }

    pendingUndoTarget?.let { target ->
        UndoConfirmDialog(
            target = target,
            allStudents = allStudents,
            isSaving = isSaving,
            isBangla = isBn,
            onConfirmUndo = {
                pendingUndoTarget = null
                when (target) {
                    is UndoPreviewTarget.AuditLog -> onUndoAuditLog(target.entry)
                    is UndoPreviewTarget.Snapshot -> onRollbackSnapshot(target.snapshot)
                }
            },
            onDismiss = { pendingUndoTarget = null }
        )
    }

    if (showConfirmLocalUndoDialog && localUndoSnapshot != null) {
        AlertDialog(
            onDismissRequest = { if (!isSaving) showConfirmLocalUndoDialog = false },
            icon = { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = {
                Text(
                    text = if (isBn) "পূর্বের অবস্থায় ফিরে যাবেন?" else "Confirm Local State Restore?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isBn) {
                        "\"${localUndoSnapshot.title}\" এর পূর্ববর্তী ${localUndoSnapshot.students.size} জন শিক্ষার্থীর তথ্য ফিরিয়ে আনা হবে এবং নতুন তৈরি অস্থায়ী রেকর্ডগুলো বাতিল করা হবে।"
                    } else {
                        "Restore ${localUndoSnapshot.students.size} student record(s) from '${localUndoSnapshot.title}' and revert created records from that operation?"
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmLocalUndoDialog = false
                        onRollbackLocalUndo()
                    },
                    enabled = !isSaving,
                    modifier = Modifier.testTag("confirm_local_persistent_undo_button")
                ) {
                    Text(if (isBn) "নিশ্চিত রোলব্যাক" else "Confirm Rollback")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmLocalUndoDialog = false }, enabled = !isSaving) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun AdminStatusPill(
    text: String,
    container: Color,
    content: Color
) {
    Surface(
        color = container,
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = content,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun AdminHubCard(
    title: String,
    subtitle: String,
    badge: String?,
    icon: ImageVector,
    tintColor: Color,
    badgeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = modifier
            .heightIn(min = 104.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = badgeColor,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = tintColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (!badge.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
