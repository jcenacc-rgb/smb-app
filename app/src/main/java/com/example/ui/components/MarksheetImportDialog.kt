package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamResultCalculator
import com.example.data.model.ExamTermConfig
import com.example.data.model.MarkValidation
import com.example.data.model.MarksheetSubjectSpec
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectCodeHelper
import com.example.export.ExcelBackupManager
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import org.json.JSONArray
import org.json.JSONObject

/**
 * Allows importing marks directly into an individual student's marksheet
 * from Website JSON, pasted CSV/rows, or an Excel (.xlsx / .csv) file.
 * Matches subjects by termUniqueCode (e.g. b1_01_2026), base subjectCode (b1), subjectId, or subjectName.
 * Enforces fullMarks validation before applying!
 */
@Composable
fun MarksheetImportDialog(
    student: StudentRecord,
    exam: ExamTermConfig,
    applicableSpecs: List<MarksheetSubjectSpec>,
    onApplyImportedMarks: (Map<MarksheetSubjectSpec, Triple<String, String, String>>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BN
    val academicYear = student.academicYear.toInt().coerceIn(2020, 2099)

    var pasteInput by remember { mutableStateOf("") }
    var parsedMap by remember { mutableStateOf<Map<MarksheetSubjectSpec, Triple<String, String, String>>>(emptyMap()) }
    var parseError by remember { mutableStateOf<String?>(null) }

    val examIndex = remember(exam) { ExamDefaults.inferTermIndex(exam) }

    fun findSpecByToken(token: String): MarksheetSubjectSpec? {
        val clean = token.trim()
        if (clean.isBlank()) return null
        val lower = clean.lowercase()
        val extractedBase = SubjectCodeHelper.extractBaseCode(clean)
        return applicableSpecs.firstOrNull { spec ->
            spec.termUniqueCode(exam.examId, academicYear, exam.title, examIndex).equals(clean, ignoreCase = true) ||
                spec.subjectId.equals(clean, ignoreCase = true) ||
                spec.allCandidateIds(exam.examId, academicYear, exam.title, examIndex).any { it.equals(clean, ignoreCase = true) } ||
                (extractedBase.isNotBlank() && spec.effectiveBaseCode(student.classLevel).equals(extractedBase, ignoreCase = true)) ||
                spec.subjectName.trim().lowercase() == lower ||
                lower.contains(spec.subjectName.trim().lowercase())
        }
    }

    fun validateAndSet(candidate: Map<MarksheetSubjectSpec, Triple<String, String, String>>) {
        if (candidate.isEmpty()) {
            parseError = if (isBn) {
                "কোনো মিল পাওয়া যায়নি। বিষয়ের নাম বা কোড (${applicableSpecs.firstOrNull()?.termUniqueCode(exam.examId, academicYear, exam.title, examIndex) ?: "b1_01_2026"}) দিন।"
            } else {
                "No matching subjects found. Include subject names or unique codes (e.g. b1_01_2026)."
            }
            parsedMap = emptyMap()
            return
        }
        for ((spec, parts) in candidate) {
            val err = MarkValidation.validatePartsOrTotal(
                contRaw = parts.first,
                sumRaw = parts.second,
                totalRaw = parts.third,
                fullMarks = spec.fullMarks,
                subjectName = spec.subjectName
            )
            if (err != null) {
                parseError = err
                parsedMap = emptyMap()
                return
            }
        }
        parseError = null
        parsedMap = candidate
    }

    fun parsePastedText(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) {
            parseError = null
            parsedMap = emptyMap()
            return
        }
        val out = linkedMapOf<MarksheetSubjectSpec, Triple<String, String, String>>()
        // 1. Try JSON Object or JSON Array from Website export
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            val handledJson = runCatching {
                val obj: JSONObject = if (trimmed.startsWith("[")) {
                    val arr = JSONArray(trimmed)
                    var matchedObj: JSONObject? = null
                    for (i in 0 until arr.length()) {
                        val row = arr.optJSONObject(i) ?: continue
                        val rowUid = row.optString("uniqueStudentId", "")
                        val rowRoll = row.optString("rollNumber", row.optString("roll", ""))
                        val rowName = row.optString("studentNameEn", row.optString("name", ""))
                        if ((student.uniqueStudentId.isNotBlank() && rowUid.equals(student.uniqueStudentId, ignoreCase = true)) ||
                            (student.rollNumber.isNotBlank() && rowRoll.trim() == student.rollNumber.trim()) ||
                            rowName.equals(student.primaryName(), ignoreCase = true)
                        ) {
                            matchedObj = row
                            break
                        }
                    }
                    matchedObj ?: arr.optJSONObject(0) ?: JSONObject()
                } else {
                    JSONObject(trimmed)
                }

                val marksObj = obj.optJSONObject("examResults")
                    ?: obj.optJSONObject("marks")
                    ?: obj
                marksObj.keys().forEach { key ->
                    val strippedKey = key.removePrefix("${exam.examId}__")
                    if (strippedKey.endsWith("__cont") || strippedKey.endsWith("__sum")) return@forEach
                    val spec = findSpecByToken(strippedKey) ?: return@forEach
                    val rawVal = marksObj.optString(key, "").trim()
                    val contVal = marksObj.optString("${key}__cont", "").trim()
                    val sumVal = marksObj.optString("${key}__sum", "").trim()
                    if (contVal.isNotBlank() || sumVal.isNotBlank()) {
                        out[spec] = Triple(contVal, sumVal, rawVal)
                    } else if (rawVal.isNotBlank()) {
                        out[spec] = Triple("", "", rawVal)
                    }
                }
                true
            }.getOrDefault(false)
            if (handledJson) {
                validateAndSet(out)
                return
            }
        }

        // 2. Fallback: CSV / Line-by-Line ("Subject, Cont, Sum" or "Subject, Total" or "b1_01_2026: 25, 60")
        val rows = trimmed.lines().map { it.trim() }.filter { it.isNotBlank() }
        rows.forEach { line ->
            val parts = line.split(Regex("[,;\\t:|]+")).map { it.trim() }.filter { it.isNotBlank() }
            if (parts.size < 2) return@forEach
            val spec = findSpecByToken(parts[0]) ?: return@forEach
            val nums = parts.drop(1).map { p ->
                if (StudentRecord.isAbsentMark(p)) StudentRecord.ABSENT_MARKER else p
            }
            when {
                nums.size >= 2 -> {
                    val c = nums[0]
                    val s = nums[1]
                    val tot = if (nums.size >= 3) nums[2] else {
                        val cd = c.toDoubleOrNull()
                        val sd = s.toDoubleOrNull()
                        if (cd != null || sd != null) ExamResultCalculator.formatMark((cd ?: 0.0) + (sd ?: 0.0)) else ""
                    }
                    out[spec] = Triple(c, s, tot)
                }
                nums.size == 1 -> {
                    out[spec] = Triple("", "", nums[0])
                }
            }
        }
        validateAndSet(out)
    }

    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = ExcelBackupManager.parseRawWorkbookFromUri(
                    context = context,
                    uri = uri,
                    defaultAcademicYear = academicYear,
                    existingSubjects = emptyList(),
                    existingCustomFields = emptyList()
                )
                val sheet = raw.sheets.firstOrNull() ?: throw IllegalStateException("Empty spreadsheet.")
                val hdrIdx = sheet.suggestedHeaderRowIndex.coerceIn(0, (sheet.rows.size - 1).coerceAtLeast(0))
                val headers = sheet.rows.getOrElse(hdrIdx) { emptyList() }
                val rollCol = headers.indexOfFirst { it.contains("roll", ignoreCase = true) || it.contains("রোল") }
                val idCol = headers.indexOfFirst { it.contains("unique", ignoreCase = true) || it.contains("stu_", ignoreCase = true) }
                val nameCol = headers.indexOfFirst { it.contains("name", ignoreCase = true) || it.contains("নাম") }

                val matchedRow = sheet.rows.drop(hdrIdx + 1).firstOrNull { row ->
                    val rId = idCol.takeIf { it >= 0 }?.let { row.getOrNull(it)?.trim() }.orEmpty()
                    val rRoll = rollCol.takeIf { it >= 0 }?.let { row.getOrNull(it)?.trim() }.orEmpty()
                    val rName = nameCol.takeIf { it >= 0 }?.let { row.getOrNull(it)?.trim() }.orEmpty()
                    (student.uniqueStudentId.isNotBlank() && rId.equals(student.uniqueStudentId, ignoreCase = true)) ||
                        (student.rollNumber.isNotBlank() && rRoll.trimStart('0') == student.rollNumber.trimStart('0')) ||
                        (rName.isNotBlank() && rName.equals(student.primaryName(), ignoreCase = true))
                } ?: sheet.rows.getOrNull(hdrIdx + 1)

                val out = linkedMapOf<MarksheetSubjectSpec, Triple<String, String, String>>()
                if (matchedRow != null) {
                    headers.forEachIndexed { colIdx, hdr ->
                        val spec = findSpecByToken(hdr) ?: return@forEachIndexed
                        val cell = matchedRow.getOrNull(colIdx)?.trim().orEmpty()
                        if (cell.isNotBlank()) {
                            out[spec] = Triple("", "", cell)
                        }
                    }
                }
                validateAndSet(out)
            }.onFailure { err ->
                parseError = err.localizedMessage ?: "Failed to read file."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isBn) "ওয়েবসাইট / এক্সেল থেকে নম্বর ইমপোর্ট" else "Import Marks (Website / Excel)",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (isBn) {
                            "${student.primaryName()} (রোল ${student.rollNumber}) • ${strings.localizeExamTitle(exam)}\nওয়েবসাইটের JSON বা বিষয়: ধারাবাহিক, সামষ্টিক ফরম্যাটে পেস্ট করুন অথবা .xlsx/.csv ফাইল বাছুন।"
                        } else {
                            "${student.primaryName()} (Roll ${student.rollNumber}) • ${strings.localizeExamTitle(exam)}\nPaste Website JSON or 'Subject: Cont, Sum' lines, or pick an Excel/CSV file."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                FilledTonalButton(
                    onClick = {
                        fileLauncher.launch(
                            arrayOf(
                                ExcelBackupManager.MIME_XLSX,
                                "text/csv",
                                "application/vnd.ms-excel",
                                "*/*"
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("marksheet_import_pick_file_button")
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "ফাইল থেকে ইমপোর্ট (.xlsx / .csv)" else "Pick Excel / CSV File")
                }

                OutlinedTextField(
                    value = pasteInput,
                    onValueChange = {
                        pasteInput = it
                        parsePastedText(it)
                    },
                    label = { Text(if (isBn) "ওয়েবসাইট JSON / নম্বর পেস্ট করুন" else "Paste Website JSON / CSV Marks") },
                    placeholder = {
                        Text(
                            text = "বাংলা: 25, 62\nb1_01_$academicYear: 25, 62\n{\"b1_01_$academicYear\": \"87\"}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .testTag("marksheet_import_paste_input")
                )

                if (!parseError.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = parseError.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                if (parsedMap.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (isBn) "প্রিভিউ (${parsedMap.size}টি বিষয়):" else "Ready to Import (${parsedMap.size} subjects):",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            parsedMap.forEach { (spec, parts) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(spec.subjectName, style = MaterialTheme.typography.bodySmall)
                                    val txt = if (parts.first.isNotBlank() || parts.second.isNotBlank()) {
                                        "C:${parts.first.ifBlank { "0" }} S:${parts.second.ifBlank { "0" }} = ${parts.third}"
                                    } else parts.third
                                    Text(
                                        text = "$txt (/${spec.fullMarks})",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onApplyImportedMarks(parsedMap)
                    onDismiss()
                },
                enabled = parsedMap.isNotEmpty() && parseError == null,
                modifier = Modifier.testTag("marksheet_import_confirm_button")
            ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isBn) "নম্বর ইমপোর্ট করুন" else "Apply Marks")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelButton)
            }
        }
    )
}
