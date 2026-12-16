package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditActionTypes
import com.example.data.model.AuditLogEntry
import com.example.data.model.PendingPayloadCodec
import com.example.data.model.StudentRecord
import com.example.data.model.SystemSnapshotEntry
import com.example.ui.theme.JetBrainsMonoFontFamily
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
sealed interface UndoPreviewTarget {
    data class AuditLog(val entry: AuditLogEntry) : UndoPreviewTarget
    data class Snapshot(val snapshot: SystemSnapshotEntry) : UndoPreviewTarget
}

@Immutable
data class UndoPreviewDetails(
    val affectedScope: String,
    val exactFieldLabel: String,
    val currentValueText: String,
    val restoreValueText: String,
    val timestampText: String
)

fun buildUndoPreviewDetails(
    target: UndoPreviewTarget,
    allStudents: List<StudentRecord>,
    isBn: Boolean
): UndoPreviewDetails {
    val fmt = SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.getDefault())
    val studentsById = allStudents.associateBy { it.id }

    fun StudentRecord.labelFor(isBangla: Boolean): String =
        if (isBangla) studentNameBn.ifBlank { studentNameEn }.ifBlank { "—" }
        else studentNameEn.ifBlank { studentNameBn }.ifBlank { "—" }

    return when (target) {
        is UndoPreviewTarget.Snapshot -> {
            val snap = target.snapshot
            val previewRows = mutableListOf<String>()
            var studentCount = 0
            runCatching {
                val arr = JSONArray(snap.payloadJson)
                studentCount = arr.length()
                for (i in 0 until minOf(arr.length(), 4)) {
                    val obj = arr.getJSONObject(i)
                    val sid = obj.optString("id", "").trim()
                    val stu = studentsById[sid]
                    val stuLabel = if (stu != null) {
                        "${stu.labelFor(isBn)} (${stu.classLevel}, Roll ${stu.rollNumber})"
                    } else {
                        sid.ifBlank { "Student #${i + 1}" }
                    }
                    val marksCount = obj.optJSONObject("examResults")?.length() ?: 0
                    previewRows += "• $stuLabel — $marksCount mark key(s)"
                }
                if (arr.length() > 4) {
                    previewRows += "• +${arr.length() - 4} more student(s)"
                }
            }
            val currentLiveSummary = if (studentCount > 0) {
                if (isBn) "বর্তমান সংরক্ষিত নম্বর ($studentCount জন শিক্ষার্থী)" else "Current live exam marks ($studentCount student(s))"
            } else {
                if (isBn) "বর্তমান লাইভ অবস্থা" else "Current live state"
            }
            val restoreSummary = buildString {
                append(snap.title)
                if (previewRows.isNotEmpty()) {
                    append('\n')
                    append(previewRows.joinToString("\n"))
                }
            }
            UndoPreviewDetails(
                affectedScope = if (isBn) {
                    "স্ন্যাপশট রোলব্যাক: ${snap.title} ($studentCount জন শিক্ষার্থী)"
                } else {
                    "Snapshot Rollback: ${snap.title} ($studentCount student(s))"
                },
                exactFieldLabel = if (isBn) "পরীক্ষার নম্বরসমূহ (Exam Marks)" else "Exam Marksheet Snapshot",
                currentValueText = currentLiveSummary,
                restoreValueText = restoreSummary,
                timestampText = if (snap.createdAtMs > 0L) fmt.format(Date(snap.createdAtMs)) else (if (isBn) "অজানা সময়" else "Unknown time")
            )
        }

        is UndoPreviewTarget.AuditLog -> {
            val entry = target.entry
            val ts = if (entry.createdAtMs > 0L) fmt.format(Date(entry.createdAtMs)) else (if (isBn) "অজানা সময়" else "Unknown time")
            val matchedStudent = studentsById[entry.targetId]
            val scopeFallback = matchedStudent?.let {
                "${it.labelFor(isBn)} (${it.classLevel}, Roll ${it.rollNumber})"
            } ?: entry.summary.ifBlank { entry.targetId }

            when (entry.actionType) {
                AuditActionTypes.STUDENT_SOFT_DELETE -> {
                    val prev = runCatching {
                        if (entry.beforePayloadJson.isNotBlank()) PendingPayloadCodec.decodeStudent(entry.beforePayloadJson) else null
                    }.getOrNull()
                    val nameLabel = (prev ?: matchedStudent)?.let {
                        "${it.labelFor(isBn)} (${it.classLevel}, Roll ${it.rollNumber})"
                    } ?: scopeFallback
                    UndoPreviewDetails(
                        affectedScope = nameLabel,
                        exactFieldLabel = if (isBn) "শিক্ষার্থী মুছে ফেলা (Trash / Soft Delete)" else "Student Soft Delete Status",
                        currentValueText = if (isBn) "ট্র্যাশ/ডিলিট অবস্থায় আছে" else "Moved to Trash (deleted = true)",
                        restoreValueText = if (isBn) "রেজিস্টারে সক্রিয় অবস্থায় ফিরবে (deleted = false)" else "Restored to active Register (deleted = false)",
                        timestampText = ts
                    )
                }

                AuditActionTypes.STUDENT_UPDATE, AuditActionTypes.MARKS_SAVE -> {
                    val prev = runCatching { PendingPayloadCodec.decodeStudent(entry.beforePayloadJson) }.getOrNull()
                    val nextFromLog = runCatching {
                        if (entry.afterPayloadJson.isNotBlank()) PendingPayloadCodec.decodeStudent(entry.afterPayloadJson) else null
                    }.getOrNull()
                    val currentStu = matchedStudent ?: nextFromLog
                    val stuLabel = (prev ?: currentStu)?.let {
                        "${it.labelFor(isBn)} (${it.classLevel}, Roll ${it.rollNumber})"
                    } ?: scopeFallback

                    val changedLabels = mutableListOf<String>()
                    val curDiffs = mutableListOf<String>()
                    val prevDiffs = mutableListOf<String>()

                    if (prev != null && currentStu != null) {
                        fun checkField(label: String, curVal: String, prevVal: String) {
                            if (curVal != prevVal) {
                                changedLabels += label
                                curDiffs += "$label: ${curVal.ifBlank { "—" }}"
                                prevDiffs += "$label: ${prevVal.ifBlank { "—" }}"
                            }
                        }
                        checkField(if (isBn) "নাম (বাংলা)" else "Name (BN)", currentStu.studentNameBn, prev.studentNameBn)
                        checkField(if (isBn) "নাম (ইংরেজি)" else "Name (EN)", currentStu.studentNameEn, prev.studentNameEn)
                        checkField(if (isBn) "শ্রেণি" else "Class", currentStu.classLevel, prev.classLevel)
                        checkField(if (isBn) "রোল" else "Roll", currentStu.rollNumber, prev.rollNumber)
                        checkField(if (isBn) "অভিভাবকের ফোন" else "Guardian Phone", currentStu.guardianPhone, prev.guardianPhone)
                        checkField(if (isBn) "উপস্থিতি" else "Attendance", "${currentStu.daysPresent}/${currentStu.totalSchoolDays}", "${prev.daysPresent}/${prev.totalSchoolDays}")
                        checkField(if (isBn) "শিক্ষক মন্তব্য" else "Overview Comment", currentStu.overviewComment(), prev.overviewComment())
                        val allExamKeys = (currentStu.examResults.keys + prev.examResults.keys).distinct()
                        val changedMarks = allExamKeys.filter { key ->
                            currentStu.examResults[key].orEmpty() != prev.examResults[key].orEmpty()
                        }
                        if (changedMarks.isNotEmpty()) {
                            changedLabels += if (isBn) "পরীক্ষার নম্বর (${changedMarks.size})" else "Exam Marks (${changedMarks.size})"
                            changedMarks.take(4).forEach { key ->
                                curDiffs += "$key: ${currentStu.examResults[key].orEmpty().ifBlank { "—" }}"
                                prevDiffs += "$key: ${prev.examResults[key].orEmpty().ifBlank { "—" }}"
                            }
                            if (changedMarks.size > 4) {
                                curDiffs += "+${changedMarks.size - 4} more"
                                prevDiffs += "+${changedMarks.size - 4} more"
                            }
                        }
                        val allCustomKeys = (currentStu.customValues.keys + prev.customValues.keys).distinct()
                        val changedCustom = allCustomKeys.filter { k ->
                            currentStu.customValues[k].orEmpty() != prev.customValues[k].orEmpty()
                        }
                        if (changedCustom.isNotEmpty()) {
                            changedLabels += if (isBn) "অতিরিক্ত তথ্য (${changedCustom.size})" else "Custom Fields (${changedCustom.size})"
                            changedCustom.take(3).forEach { k ->
                                curDiffs += "$k: ${currentStu.customValues[k].orEmpty().ifBlank { "—" }}"
                                prevDiffs += "$k: ${prev.customValues[k].orEmpty().ifBlank { "—" }}"
                            }
                        }
                    }

                    val fieldLabel = changedLabels.takeIf { it.isNotEmpty() }?.joinToString(", ")
                        ?: entry.summary.ifBlank { entry.actionType }
                    val curText = curDiffs.takeIf { it.isNotEmpty() }?.joinToString("\n")
                        ?: (if (isBn) "বর্তমান পরিবর্তন: ${entry.summary}" else "Current state: ${entry.summary}")
                    val prevText = prevDiffs.takeIf { it.isNotEmpty() }?.joinToString("\n")
                        ?: (if (prev != null) {
                            "${prev.labelFor(isBn)} • ${prev.examResults.size} marks keys"
                        } else if (isBn) {
                            "পূর্বের সংরক্ষিত রেকর্ড"
                        } else {
                            "Previously saved record"
                        })

                    UndoPreviewDetails(
                        affectedScope = stuLabel,
                        exactFieldLabel = fieldLabel,
                        currentValueText = curText,
                        restoreValueText = prevText,
                        timestampText = ts
                    )
                }

                AuditActionTypes.BATCH_MARKS_SAVE, AuditActionTypes.MARKS_IMPORT -> {
                    val prevBatch = runCatching {
                        PendingPayloadCodec.decodeBatchStudentUpdates(entry.beforePayloadJson)
                    }.getOrDefault(emptyMap())
                    val nextBatch = runCatching {
                        if (entry.afterPayloadJson.isNotBlank()) {
                            PendingPayloadCodec.decodeBatchStudentUpdates(entry.afterPayloadJson)
                        } else {
                            emptyMap()
                        }
                    }.getOrDefault(emptyMap())

                    val curLines = mutableListOf<String>()
                    val prevLines = mutableListOf<String>()
                    val sampleKeys = mutableSetOf<String>()

                    prevBatch.entries.take(3).forEach { (sid, patch) ->
                        val stu = studentsById[sid]
                        val name = stu?.let { "${it.labelFor(isBn)} (R${it.rollNumber})" } ?: sid
                        val prevMarks = patch.entries.take(2).joinToString(", ") { (k, v) ->
                            sampleKeys += k.removePrefix("examResults.")
                            "${k.removePrefix("examResults.")}=${v.toString().ifBlank { "—" }}"
                        }
                        val nextPatch = nextBatch[sid].orEmpty()
                        val curMarks = patch.keys.take(2).joinToString(", ") { k ->
                            val liveVal = if (k.startsWith("examResults.") && stu != null) {
                                stu.examResults[k.removePrefix("examResults.")] ?: nextPatch[k]?.toString() ?: "—"
                            } else {
                                nextPatch[k]?.toString() ?: "—"
                            }
                            "${k.removePrefix("examResults.")}=$liveVal"
                        }
                        prevLines += "$name: $prevMarks"
                        curLines += "$name: $curMarks"
                    }
                    if (prevBatch.size > 3) {
                        prevLines += "+${prevBatch.size - 3} more student(s)"
                        curLines += "+${prevBatch.size - 3} more student(s)"
                    }

                    UndoPreviewDetails(
                        affectedScope = if (isBn) {
                            "${prevBatch.size} জন শিক্ষার্থী • ${entry.summary}"
                        } else {
                            "${prevBatch.size} student(s) • ${entry.summary}"
                        },
                        exactFieldLabel = sampleKeys.take(3).joinToString(", ").ifBlank {
                            if (isBn) "ব্যাচ পরীক্ষার নম্বর" else "Batch Exam Marks"
                        },
                        currentValueText = curLines.joinToString("\n").ifBlank { entry.summary },
                        restoreValueText = prevLines.joinToString("\n").ifBlank {
                            if (isBn) "পূর্বের ব্যাচ নম্বর" else "Previous batch marks"
                        },
                        timestampText = ts
                    )
                }

                AuditActionTypes.SUBJECT_CONFIG_SAVE, AuditActionTypes.SUBJECT_CODE_CHANGE -> {
                    val prevConfigs = runCatching {
                        PendingPayloadCodec.decodeExamConfigs(entry.beforePayloadJson)
                    }.getOrDefault(emptyList())
                    val nextConfigs = runCatching {
                        if (entry.afterPayloadJson.isNotBlank()) {
                            PendingPayloadCodec.decodeExamConfigs(entry.afterPayloadJson)
                        } else {
                            emptyList()
                        }
                    }.getOrDefault(emptyList())

                    val prevSummary = prevConfigs.joinToString("\n") { cfg ->
                        "• ${cfg.title.ifBlank { cfg.examId }}: ${cfg.subjects.size} subject(s)"
                    }.ifBlank { if (isBn) "পূর্বের বিষয়/পরীক্ষা কনফিগারেশন" else "Previous subject & exam setup" }
                    val curSummary = nextConfigs.joinToString("\n") { cfg ->
                        "• ${cfg.title.ifBlank { cfg.examId }}: ${cfg.subjects.size} subject(s)"
                    }.ifBlank { entry.summary }

                    UndoPreviewDetails(
                        affectedScope = if (isBn) "বিষয় কোড ও পরীক্ষা কাঠামো" else "School Exam & Subject Configuration",
                        exactFieldLabel = if (isBn) "পরীক্ষার বিষয়, পূর্ণমান ও বিষয় কোড" else "Subjects, Marks & Codes",
                        currentValueText = curSummary,
                        restoreValueText = prevSummary,
                        timestampText = ts
                    )
                }

                else -> {
                    UndoPreviewDetails(
                        affectedScope = scopeFallback,
                        exactFieldLabel = entry.actionType,
                        currentValueText = entry.summary,
                        restoreValueText = if (isBn) "পূর্বের সংরক্ষিত অবস্থা" else "Previous saved state",
                        timestampText = ts
                    )
                }
            }
        }
    }
}

@Composable
fun UndoConfirmDialog(
    target: UndoPreviewTarget,
    allStudents: List<StudentRecord>,
    isSaving: Boolean,
    isBangla: Boolean,
    onConfirmUndo: () -> Unit,
    onDismiss: () -> Unit
) {
    val details = remember(target, allStudents, isBangla) {
        buildUndoPreviewDetails(target, allStudents, isBangla)
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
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
                    "পূর্বাবস্থায় ফেরার নিশ্চিতকরণ"
                } else {
                    "Confirm Undo Action"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isBangla) {
                        "নিচের পরিবর্তনটি পূর্বের অবস্থায় ফিরিয়ে নেওয়া হবে। নিশ্চিত করার আগে যাচাই করুন:"
                    } else {
                        "Review the exact data that will be restored before confirming:"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isBangla) "শিক্ষার্থী / অংশ:" else "Affected Student / Scope:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = details.affectedScope,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        Text(
                            text = if (isBangla) "সংশ্লিষ্ট ফিল্ড / বিষয়:" else "Exact Field / Subject:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = details.exactFieldLabel,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${if (isBangla) "সময়:" else "Timestamp:"} ${details.timestampText}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isBangla) "বর্তমান মান (মুছে যাবে):" else "Current Value (Will Be Replaced):",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = details.currentValueText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isBangla) "পূর্বের মান (ফিরে আসবে):" else "Previous Value (To Restore):",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = details.restoreValueText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmUndo,
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("undo_confirm_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (isBangla) "হ্যাঁ, পূর্বের অবস্থায় ফিরুন" else "Confirm Undo",
                    maxLines = 1
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("undo_cancel_button")
            ) {
                Text(if (isBangla) "বাতিল" else "Cancel")
            }
        }
    )
}
