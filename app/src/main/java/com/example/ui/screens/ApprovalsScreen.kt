package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ChangeEntityTypes
import com.example.data.model.ChangeStatuses
import com.example.data.model.CustomFieldDef
import com.example.data.model.ExamTermConfig
import com.example.data.model.GuardianAccountMember
import com.example.data.model.PendingChangeRequest
import com.example.data.model.PendingPayloadCodec
import com.example.data.model.PinAccountRecord
import com.example.data.model.PinAccountRoles
import com.example.data.model.PinRequestTypes
import com.example.data.model.PinSecurityHelper
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.data.model.TeacherApprovalStatuses
import com.example.ui.components.ChangeImpactConfirmDialog
import com.example.ui.components.ChangeImpactItem
import com.example.ui.components.ImpactSeverity
import com.example.ui.components.IssuePinModalDialog
import com.example.ui.components.computeCustomFieldImpacts
import com.example.ui.components.computeMarksheetChangeImpacts
import com.example.ui.components.computeSubjectFieldImpacts
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.UiState
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

private enum class ApprovalFilter(val label: String) {
    PENDING("Pending"),
    HISTORY("Reviewed"),
    ALL("All")
}

@Composable
fun ApprovalsScreen(
    pendingChangesState: UiState<List<PendingChangeRequest>>,
    isAdmin: Boolean,
    adminName: String,
    isSaving: Boolean,
    examConfigs: List<ExamTermConfig> = emptyList(),
    subjects: List<SubjectDefinition> = emptyList(),
    customFields: List<CustomFieldDef> = emptyList(),
    allStudents: List<StudentRecord> = emptyList(),
    onApproveChange: (PendingChangeRequest) -> Unit,
    onApproveAll: () -> Unit,
    onRejectChange: (PendingChangeRequest) -> Unit,
    guardianAccountsState: UiState<List<GuardianAccountMember>> = UiState.Success(emptyList()),
    onApproveGuardian: (GuardianAccountMember) -> Unit = {},
    onRejectGuardian: (GuardianAccountMember) -> Unit = {},
    onDeleteGuardian: (GuardianAccountMember) -> Unit = {},
    pinAccountsState: UiState<List<PinAccountRecord>> = UiState.Success(emptyList()),
    schoolName: String = "",
    schoolCode: String = "",
    onApprovePinAccount: (PinAccountRecord, String) -> Unit = { _, _ -> },
    onRejectPinAccount: (PinAccountRecord) -> Unit = {},
    onDeletePinAccount: (PinAccountRecord) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BN
    var filter by remember { mutableStateOf(ApprovalFilter.PENDING) }
    var pendingImpactApproval by remember { mutableStateOf<Pair<PendingChangeRequest, List<ChangeImpactItem>>?>(null) }
    var issuingPinTarget by remember { mutableStateOf<Pair<PinAccountRecord, Boolean>?>(null) }

    fun computeApprovalImpacts(change: PendingChangeRequest): List<ChangeImpactItem> {
        return when (change.entityType) {
            ChangeEntityTypes.EXAM_CONFIG_SAVE -> {
                val nextConfigs = runCatching { PendingPayloadCodec.decodeExamConfigs(change.payloadJson) }.getOrNull()
                    ?: return emptyList()
                computeMarksheetChangeImpacts(
                    original = examConfigs,
                    updated = nextConfigs,
                    activeClass = "__ALL__",
                    allStudents = allStudents,
                    isBn = isBn
                )
            }
            ChangeEntityTypes.SUBJECT_SAVE -> {
                val sub = runCatching { PendingPayloadCodec.decodeSubject(change.payloadJson) }.getOrNull()
                    ?: return emptyList()
                val covered = sub.coveredClasses()
                val existing = subjects.firstOrNull { it.id == sub.id }
                val baseImpacts = computeSubjectFieldImpacts(
                    subject = sub,
                    activeClass = covered.firstOrNull() ?: "Class 1",
                    actionLabelEn = "Applying teacher's subject update",
                    actionLabelBn = "শিক্ষকের বিষয় আপডেট প্রয়োগ",
                    targetField = null,
                    allStudents = allStudents,
                    isBn = isBn,
                    includeSameClassStudentsNote = true
                ).toMutableList()
                if (existing != null) {
                    val removedFields = existing.fields.filter { oldF -> sub.fields.none { it.fieldId == oldF.fieldId } }
                    removedFields.forEach { rf ->
                        baseImpacts += computeSubjectFieldImpacts(
                            subject = existing,
                            activeClass = covered.firstOrNull() ?: "Class 1",
                            actionLabelEn = "Removing field '${rf.label}'",
                            actionLabelBn = "'${rf.label}' ফিল্ড বাদ দেওয়া",
                            targetField = rf,
                            allStudents = allStudents,
                            isBn = isBn
                        )
                    }
                }
                baseImpacts
            }
            ChangeEntityTypes.SUBJECT_DELETE -> {
                val targetId = change.targetId.ifBlank {
                    runCatching { JSONObject(change.payloadJson).optString("id", "") }.getOrDefault("")
                }
                val existing = subjects.firstOrNull { it.id == targetId } ?: return emptyList()
                val covered = existing.coveredClasses()
                val count = allStudents.count { stu -> covered.any { it.equals(stu.classLevel, ignoreCase = true) } }
                listOf(
                    ChangeImpactItem(
                        title = if (isBn) "বিষয় '${existing.name}' ডিলিট হবে (${covered.joinToString(", ")})" else "Deletes '${existing.name}' (${covered.joinToString(", ")})",
                        detail = if (isBn) "$count জন শিক্ষার্থীর প্রোফাইল থেকে সরে যাবে।" else "Removes subject across $count student(s).",
                        severity = ImpactSeverity.HIGH
                    )
                )
            }
            ChangeEntityTypes.CUSTOM_FIELD_SAVE -> {
                val cf = runCatching { PendingPayloadCodec.decodeCustomField(change.payloadJson) }.getOrNull()
                    ?: return emptyList()
                computeCustomFieldImpacts(
                    field = cf,
                    actionLabelEn = "Applying teacher's category field",
                    actionLabelBn = "ক্যাটাগরি ফিল্ড প্রয়োগ",
                    allStudents = allStudents,
                    isBn = isBn
                )
            }
            ChangeEntityTypes.CUSTOM_FIELD_DELETE -> {
                val targetId = change.targetId.ifBlank {
                    runCatching { JSONObject(change.payloadJson).optString("id", "") }.getOrDefault("")
                }
                val cf = customFields.firstOrNull { it.id == targetId } ?: return emptyList()
                computeCustomFieldImpacts(
                    field = cf,
                    actionLabelEn = "Deleting school-wide field",
                    actionLabelBn = "স্কুল-ব্যাপী ফিল্ড ডিলিট",
                    allStudents = allStudents,
                    isBn = isBn
                )
            }
            else -> emptyList()
        }
    }

    val allItems = (pendingChangesState as? UiState.Success)?.data.orEmpty()
    val pendingItems = remember(allItems) { allItems.filter { it.status == ChangeStatuses.PENDING } }
    val historyItems = remember(allItems) { allItems.filter { it.status != ChangeStatuses.PENDING } }

    val displayed = when (filter) {
        ApprovalFilter.PENDING -> pendingItems
        ApprovalFilter.HISTORY -> historyItems
        ApprovalFilter.ALL -> allItems
    }

    val rawPinAccounts = (pinAccountsState as? UiState.Success)?.data.orEmpty()
    val manageablePinAccounts = remember(rawPinAccounts, isAdmin) {
        if (!isAdmin) emptyList() else rawPinAccounts.filter { !it.isPrimaryAdmin }
    }
    val pinAccountDigitsSet = remember(manageablePinAccounts) {
        manageablePinAccounts.map {
            PinSecurityHelper.canonicalPhoneDigits(it.phoneNumber.ifBlank { it.normalizedDigits })
        }.filter { it.length >= 10 }.toSet()
    }
    val pendingPinAccounts = remember(manageablePinAccounts) {
        manageablePinAccounts.filter { it.normalizedStatus() == TeacherApprovalStatuses.PENDING }
    }
    val reviewedPinAccounts = remember(manageablePinAccounts) {
        manageablePinAccounts.filter { it.normalizedStatus() != TeacherApprovalStatuses.PENDING }
    }
    val displayedPinAccounts = when (filter) {
        ApprovalFilter.PENDING -> pendingPinAccounts
        ApprovalFilter.HISTORY -> reviewedPinAccounts
        ApprovalFilter.ALL -> manageablePinAccounts
    }

    val allGuardians = remember(guardianAccountsState, pinAccountDigitsSet, isAdmin) {
        if (!isAdmin) emptyList()
        else (guardianAccountsState as? UiState.Success)?.data.orEmpty().filter { acc ->
            val d = PinSecurityHelper.canonicalPhoneDigits(acc.phoneNumber)
            d.isBlank() || d !in pinAccountDigitsSet
        }
    }
    val pendingGuardians = remember(allGuardians) {
        allGuardians.filter { it.normalizedApprovalStatus() == TeacherApprovalStatuses.PENDING }
    }
    val reviewedGuardians = remember(allGuardians) {
        allGuardians.filter { it.normalizedApprovalStatus() != TeacherApprovalStatuses.PENDING }
    }
    val displayedGuardians = when (filter) {
        ApprovalFilter.PENDING -> pendingGuardians
        ApprovalFilter.HISTORY -> reviewedGuardians
        ApprovalFilter.ALL -> allGuardians
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isAdmin) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    }
                ),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isAdmin) Icons.Rounded.AdminPanelSettings else Icons.Rounded.HourglassTop,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (isAdmin) "Admin Confirmation Queue" else "Pending Admin Confirmation",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (isAdmin) {
                            "Review teacher edits, new account requests, and PIN reset requests. Issued PINs are stored safely in Settings -> Admin Control Hub -> User PIN Vault."
                        } else {
                            "Your changes and other teachers' updates wait here until confirmed by the School Admin ($adminName)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isAdmin && pendingItems.isNotEmpty()) {
                        Button(
                            onClick = onApproveAll,
                            enabled = !isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("approvals_confirm_all_button")
                        ) {
                            Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Confirm & Apply All (${pendingItems.size})")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ApprovalFilter.entries.forEach { option ->
                    val count = when (option) {
                        ApprovalFilter.PENDING -> pendingItems.size + pendingPinAccounts.size + pendingGuardians.size
                        ApprovalFilter.HISTORY -> historyItems.size + reviewedPinAccounts.size + reviewedGuardians.size
                        ApprovalFilter.ALL -> allItems.size + manageablePinAccounts.size + allGuardians.size
                    }
                    FilterChip(
                        selected = filter == option,
                        onClick = { filter = option },
                        label = { Text("${option.label} ($count)") }
                    )
                }
            }
        }

        if (isAdmin && displayedPinAccounts.isNotEmpty()) {
            item(key = "pin_accounts_header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (isBn) {
                            "নতুন অ্যাকাউন্ট ও পিন রিসেট আবেদন (${displayedPinAccounts.size})"
                        } else {
                            "PIN Account & Reset Requests (${displayedPinAccounts.size})"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            itemsIndexed(displayedPinAccounts, key = { idx, acc -> "pin_${idx}_${acc.effectiveDocId()}" }) { _, acc ->
                val status = acc.normalizedStatus()
                val isGuardian = acc.normalizedRole() == PinAccountRoles.GUARDIAN
                val isReset = acc.normalizedRequestType() == PinRequestTypes.PIN_RESET
                val childInfo = acc.childPreview.ifBlank {
                    listOfNotNull(
                        acc.childClass.takeIf { it.isNotBlank() },
                        acc.childRoll.takeIf { it.isNotBlank() }?.let { r -> if (isBn) "রোল $r" else "Roll $r" }
                    ).joinToString(" • ")
                }
                val bg = when (status) {
                    TeacherApprovalStatuses.APPROVED -> MaterialTheme.colorScheme.primaryContainer
                    TeacherApprovalStatuses.REJECTED -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.tertiaryContainer
                }
                val fg = when (status) {
                    TeacherApprovalStatuses.APPROVED -> MaterialTheme.colorScheme.onPrimaryContainer
                    TeacherApprovalStatuses.REJECTED -> MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.onTertiaryContainer
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    color = if (isGuardian) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = if (isGuardian) (if (isBn) "অভিভাবক" else "Guardian") else (if (isBn) "শিক্ষক" else "Teacher"),
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = if (isReset) {
                                            if (isBn) "পিন রিসেট অনুরোধ" else "PIN Reset Request"
                                        } else {
                                            if (isBn) "নতুন আবেদন" else "New Request"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = status,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fg,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Text(
                            text = acc.fullName.ifBlank { acc.phoneNumber },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = acc.phoneNumber.ifBlank { acc.normalizedDigits },
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (isGuardian && childInfo.isNotBlank()) {
                            Text(
                                text = childInfo,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (acc.issuedByName.isNotBlank()) {
                            Text(
                                text = "Issued / Reviewed by ${acc.issuedByName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    issuingPinTarget = acc to (status == TeacherApprovalStatuses.APPROVED || isReset)
                                },
                                enabled = !isSaving,
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(48.dp)
                                    .testTag("approvals_issue_pin_${acc.effectiveDocId()}")
                            ) {
                                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (status == TeacherApprovalStatuses.APPROVED) {
                                        if (isBn) "নতুন পিন দিন" else "Reset / Change PIN"
                                    } else {
                                        if (isBn) "অনুমোদন ও পিন দিন" else "Approve & Issue PIN"
                                    }
                                )
                            }
                            if (status != TeacherApprovalStatuses.REJECTED) {
                                OutlinedButton(
                                    onClick = { onRejectPinAccount(acc) },
                                    enabled = !isSaving,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .height(48.dp)
                                        .testTag("approvals_reject_pin_${acc.effectiveDocId()}")
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (status == TeacherApprovalStatuses.APPROVED) (if (isBn) "বাতিল" else "Revoke") else (if (isBn) "প্রত্যাখ্যান" else "Reject"))
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onDeletePinAccount(acc) },
                                    enabled = !isSaving,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .height(48.dp)
                                        .testTag("approvals_delete_pin_${acc.effectiveDocId()}")
                                ) {
                                    Icon(Icons.Rounded.PersonRemove, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "মুছুন" else "Remove")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isAdmin && displayedGuardians.isNotEmpty()) {
            item(key = "guardian_accounts_header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FamilyRestroom,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (isBn) {
                            "পূর্ববর্তী অভিভাবক আবেদন (${displayedGuardians.size})"
                        } else {
                            "Legacy Guardian Requests (${displayedGuardians.size})"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            itemsIndexed(displayedGuardians, key = { idx, g -> "grd_${idx}_${g.effectiveDocId()}" }) { _, acc ->
                val status = acc.normalizedApprovalStatus()
                val bg = when (status) {
                    TeacherApprovalStatuses.APPROVED -> MaterialTheme.colorScheme.primaryContainer
                    TeacherApprovalStatuses.REJECTED -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.tertiaryContainer
                }
                val fg = when (status) {
                    TeacherApprovalStatuses.APPROVED -> MaterialTheme.colorScheme.onPrimaryContainer
                    TeacherApprovalStatuses.REJECTED -> MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.onTertiaryContainer
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (acc.passwordResetPending) {
                                        if (isBn) "অভিভাবক পাসওয়ার্ড রিসেট" else "Guardian Password Reset"
                                    } else {
                                        if (isBn) "অভিভাবক অ্যাকাউন্ট" else "Guardian Account"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = status,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fg,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Text(
                            text = acc.phoneNumber.ifBlank { acc.effectiveDocId() },
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (acc.studentPreview.isNotBlank()) {
                            Text(
                                text = acc.studentPreview,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (acc.reviewedByName.isNotBlank()) {
                            Text(
                                text = "Reviewed by ${acc.reviewedByName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (isAdmin) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (status != TeacherApprovalStatuses.APPROVED) {
                                    Button(
                                        onClick = { onApproveGuardian(acc) },
                                        enabled = !isSaving,
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .height(44.dp)
                                            .testTag("approve_guardian_${acc.effectiveDocId()}")
                                    ) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isBn) "অনুমোদন" else "Approve")
                                    }
                                }
                                if (status != TeacherApprovalStatuses.REJECTED) {
                                    OutlinedButton(
                                        onClick = { onRejectGuardian(acc) },
                                        enabled = !isSaving,
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .testTag("reject_guardian_${acc.effectiveDocId()}")
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (status == TeacherApprovalStatuses.APPROVED) (if (isBn) "বাতিল" else "Revoke") else (if (isBn) "প্রত্যাখ্যান" else "Decline"))
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { onDeleteGuardian(acc) },
                                        enabled = !isSaving,
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .testTag("delete_guardian_${acc.effectiveDocId()}")
                                    ) {
                                        Icon(Icons.Rounded.PersonRemove, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isBn) "মুছুন" else "Remove")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        when (pendingChangesState) {
            is UiState.Loading -> item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            is UiState.Error -> item {
                Text(
                    text = pendingChangesState.message,
                    color = MaterialTheme.colorScheme.error
                )
            }

            is UiState.Success -> {
                if (displayed.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(36.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (filter == ApprovalFilter.PENDING) {
                                        "No pending teacher edits"
                                    } else {
                                        "No review records yet"
                                    },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "When colleague teachers add or modify students, attendance, subjects, or exam marks, they appear here for Admin confirmation.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(displayed, key = { idx, item -> "app_${idx}_${item.id}" }) { _, item ->
                        ApprovalRequestCard(
                            change = item,
                            isAdmin = isAdmin,
                            isSaving = isSaving,
                            onApprove = {
                                val impacts = computeApprovalImpacts(item)
                                if (impacts.isNotEmpty()) {
                                    pendingImpactApproval = item to impacts
                                } else {
                                    onApproveChange(item)
                                }
                            },
                            onReject = { onRejectChange(item) }
                        )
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

    val pendingDialogPair = pendingImpactApproval
    if (pendingDialogPair != null) {
        val (targetChange, targetImpacts) = pendingDialogPair
        ChangeImpactConfirmDialog(
            title = if (isBn) {
                "সতর্কবার্তা: ${targetChange.submittedByName}-এর পরিবর্তন অনুমোদন প্রভাব"
            } else {
                "Warning: Approving ${targetChange.submittedByName}'s Change"
            },
            subtitle = if (isBn) {
                "এটি Confirm করলে নিচের পরিবর্তনগুলো ঘটে যাবে:"
            } else {
                "Approving this change will apply the following effects:"
            },
            impacts = targetImpacts,
            confirmLabel = if (isBn) "নিশ্চিত ও প্রয়োগ করুন" else "Confirm & Apply",
            cancelLabel = strings.cancelButton,
            onConfirm = {
                pendingImpactApproval = null
                onApproveChange(targetChange)
            },
            onDismiss = {
                pendingImpactApproval = null
            }
        )
    }
}

@Composable
private fun ApprovalRequestCard(
    change: PendingChangeRequest,
    isAdmin: Boolean,
    isSaving: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val entityLabel = when (change.entityType) {
        ChangeEntityTypes.STUDENT_CREATE -> "New Student"
        ChangeEntityTypes.STUDENT_UPDATE -> "Edit Student"
        ChangeEntityTypes.STUDENT_DELETE -> "Remove Student"
        ChangeEntityTypes.STUDENT_BATCH_UPDATE -> "Batch Score Edit"
        ChangeEntityTypes.SUBJECT_SAVE -> "Subject & Fields"
        ChangeEntityTypes.SUBJECT_DELETE -> "Remove Subject"
        ChangeEntityTypes.CUSTOM_FIELD_SAVE -> "Category Field"
        ChangeEntityTypes.CUSTOM_FIELD_DELETE -> "Remove Field"
        ChangeEntityTypes.ATTENDANCE_SAVE -> "Class Attendance"
        ChangeEntityTypes.EXAM_CONFIG_SAVE -> "Marksheet Setup"
        else -> "Change"
    }

    val statusBg = when (change.status) {
        ChangeStatuses.APPROVED -> MaterialTheme.colorScheme.primaryContainer
        ChangeStatuses.REJECTED -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val statusFg = when (change.status) {
        ChangeStatuses.APPROVED -> MaterialTheme.colorScheme.onPrimaryContainer
        ChangeStatuses.REJECTED -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onTertiaryContainer
    }
    val statusText = when (change.status) {
        ChangeStatuses.APPROVED -> "CONFIRMED"
        ChangeStatuses.REJECTED -> "REJECTED"
        else -> "PENDING"
    }

    val dateStr = remember(change.createdAt) {
        val d = change.createdAt?.toDate()
        if (d != null) SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(d) else "Just now"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = entityLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    color = statusBg,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = statusText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = change.summary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            if (change.detailsText.isNotBlank()) {
                Text(
                    text = change.detailsText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = buildString {
                    append("Submitted by ${change.submittedByName} • $dateStr")
                    if (change.reviewedByName.isNotBlank()) {
                        append(" • Reviewed by ${change.reviewedByName}")
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isAdmin && change.status == ChangeStatuses.PENDING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isSaving,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .weight(0.9f)
                            .height(48.dp)
                            .testTag("reject_change_${change.id}")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reject")
                    }
                    Button(
                        onClick = onApprove,
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("approve_change_${change.id}")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Confirm & Apply")
                    }
                }
            }
        }
    }
}
