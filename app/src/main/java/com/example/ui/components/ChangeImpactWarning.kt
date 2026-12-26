package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassLevels
import com.example.data.model.CustomFieldDef
import com.example.data.model.ExamResultCalculator
import com.example.data.model.ExamTermConfig
import com.example.data.model.MarksheetSubjectSpec
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.data.model.SubjectFieldDef

enum class ImpactSeverity {
    WARNING,
    HIGH
}

data class ChangeImpactItem(
    val title: String,
    val detail: String,
    val severity: ImpactSeverity = ImpactSeverity.WARNING
)

@Composable
fun ChangeImpactNoticeBanner(
    impacts: List<ChangeImpactItem>,
    isBn: Boolean,
    modifier: Modifier = Modifier,
    titleOverride: String? = null
) {
    if (impacts.isEmpty()) return
    val hasHigh = impacts.any { it.severity == ImpactSeverity.HIGH }
    val bgColor = if (hasHigh) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
    }
    val fgColor = if (hasHigh) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }
    val accentColor = if (hasHigh) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.tertiary
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("change_impact_notice_banner")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = titleOverride ?: if (isBn) {
                        "সতর্কবার্তা: এই পরিবর্তনে আরও ${impacts.size}টি জায়গায় প্রভাব পড়বে"
                    } else {
                        "Notice: This change affects ${impacts.size} other area(s)"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = fgColor
                )
            }
            impacts.take(3).forEach { item ->
                Text(
                    text = "• ${item.title}: ${item.detail}",
                    style = MaterialTheme.typography.labelSmall,
                    color = fgColor.copy(alpha = 0.92f)
                )
            }
            if (impacts.size > 3) {
                Text(
                    text = if (isBn) {
                        "• এবং আরও ${impacts.size - 3}টি পরিবর্তন (Save করলে পূর্ণ তালিকা দেখাবে)"
                    } else {
                        "• And ${impacts.size - 3} more change(s) (full list shown before saving)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor
                )
            }
        }
    }
}

@Composable
fun ChangeImpactConfirmDialog(
    title: String,
    subtitle: String,
    impacts: List<ChangeImpactItem>,
    confirmLabel: String,
    cancelLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val hasHigh = impacts.any { it.severity == ImpactSeverity.HIGH }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("change_impact_warning_dialog"),
        icon = {
            Surface(
                color = if (hasHigh) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = if (hasHigh) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(28.dp)
                )
            }
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                impacts.forEachIndexed { idx, impact ->
                    val isHigh = impact.severity == ImpactSeverity.HIGH
                    val stripColor = if (isHigh) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.tertiary
                    }
                    val cardBg = if (isHigh) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    }

                    Surface(
                        color = cardBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp))
                                    .background(stripColor)
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isHigh) {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Text(
                                        text = "${idx + 1}. ${impact.title}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = impact.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (hasHigh) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("change_impact_confirm_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("change_impact_cancel_button")
            ) {
                Text(cancelLabel)
            }
        }
    )
}

/**
 * Computes all downstream/cross-class/cross-exam/saved-mark ripple effects between
 * [original] and [updated] exam configs so the teacher sees an itemized list before saving.
 */
fun computeMarksheetChangeImpacts(
    original: List<ExamTermConfig>,
    updated: List<ExamTermConfig>,
    activeClass: String,
    allStudents: List<StudentRecord>,
    isBn: Boolean
): List<ChangeImpactItem> {
    val impacts = mutableListOf<ChangeImpactItem>()

    updated.forEachIndexed { examIdx, newExam ->
        val oldExam = original.getOrNull(examIdx) ?: original.firstOrNull { it.examId == newExam.examId }
            ?: return@forEachIndexed

        // 1. Exam Title changed -> applies to EVERY class in this exam
        if (oldExam.title.trim() != newExam.title.trim()) {
            val classesWithStudents = ClassLevels.ALL.filter { cls ->
                allStudents.any { it.classLevel.equals(cls, ignoreCase = true) }
            }
            val scopeText = if (classesWithStudents.isNotEmpty()) {
                classesWithStudents.joinToString(", ")
            } else {
                ClassLevels.ALL.joinToString(", ")
            }
            impacts += ChangeImpactItem(
                title = if (isBn) {
                    "পরীক্ষার নাম পরিবর্তন (${oldExam.title} → ${newExam.title})"
                } else {
                    "Exam Title Changed (${oldExam.title} → ${newExam.title})"
                },
                detail = if (isBn) {
                    "এটি সব শ্রেণির ($scopeText) মার্কশিট, অ্যাডমিট ও রেজাল্ট শিটে পরিবর্তন হবে।"
                } else {
                    "Updates headers on marksheets and result sheets for ALL classes ($scopeText)."
                },
                severity = ImpactSeverity.WARNING
            )
        }

        // 2. Class-by-class subject diff & saved-mark effects
        ClassLevels.ALL.forEach { cls ->
            val oldForCls = oldExam.subjects.filter { it.appliesToClass(cls) }
            val newForCls = newExam.subjects.filter { it.appliesToClass(cls) }

            val oldById = oldForCls.associateBy { it.subjectId }
            val newById = newForCls.associateBy { it.subjectId }
            val oldCandidateIds = oldForCls.flatMap { it.allCandidateIds() }.toSet()
            val newCandidateIds = newForCls.flatMap { it.allCandidateIds() }.toSet()

            val removedSpecs = oldForCls.filter { old ->
                old.allCandidateIds().none { it in newCandidateIds }
            }
            val addedSpecs = newForCls.filter { cur ->
                cur.allCandidateIds().none { it in oldCandidateIds }
            }
            val modifiedSpecs = newForCls.mapNotNull { cur ->
                val prev = oldById[cur.subjectId]
                    ?: cur.allCandidateIds().firstNotNullOfOrNull { oldById[it] }
                    ?: return@mapNotNull null
                if (prev.subjectName != cur.subjectName ||
                    prev.fullMarks != cur.fullMarks ||
                    ExamResultCalculator.effectivePassMarks(prev) != ExamResultCalculator.effectivePassMarks(cur) ||
                    prev.highestMarkOverride != cur.highestMarkOverride
                ) prev to cur else null
            }

            fun matchesPrev(prev: MarksheetSubjectSpec, cur: MarksheetSubjectSpec): Boolean =
                prev.subjectId == cur.subjectId ||
                    prev.subjectId in cur.allCandidateIds() ||
                    cur.subjectId in prev.allCandidateIds()

            val orderChanged = oldForCls.size != newForCls.size ||
                oldForCls.zip(newForCls).any { (prev, cur) -> !matchesPrev(prev, cur) }
            val clsChanged = removedSpecs.isNotEmpty() || addedSpecs.isNotEmpty() || modifiedSpecs.isNotEmpty() || orderChanged
            val clsStudents = allStudents.filter { it.classLevel.equals(cls, ignoreCase = true) }

            // Cross-class effect (any class OTHER than the currently selected activeClass)
            if (clsChanged && !cls.equals(activeClass, ignoreCase = true)) {
                val parts = buildList {
                    if (addedSpecs.isNotEmpty()) {
                        add(
                            if (isBn) "${addedSpecs.size}টি নতুন বিষয় যোগ"
                            else "${addedSpecs.size} subject(s) added"
                        )
                    }
                    if (removedSpecs.isNotEmpty()) {
                        add(
                            if (isBn) "${removedSpecs.size}টি বিষয় বাদ"
                            else "${removedSpecs.size} subject(s) removed"
                        )
                    }
                    if (modifiedSpecs.isNotEmpty()) {
                        add(
                            if (isBn) "${modifiedSpecs.size}টি বিষয় সংশোধন"
                            else "${modifiedSpecs.size} subject(s) edited"
                        )
                    }
                    if (orderChanged && addedSpecs.isEmpty() && removedSpecs.isEmpty()) {
                        add(
                            if (isBn) "বিষয়ের ক্রম পরিবর্তন"
                            else "subject order updated"
                        )
                    }
                }.joinToString(", ")

                impacts += ChangeImpactItem(
                    title = "$cls • ${newExam.title}",
                    detail = if (isBn) {
                        "অন্য শ্রেণিতেও পরিবর্তন হচ্ছে ($parts) — ${clsStudents.size} জন শিক্ষার্থীর মার্কশিট প্রভাবিত হবে।"
                    } else {
                        "Another class is also changed ($parts) — affects ${clsStudents.size} student(s) in $cls."
                    },
                    severity = ImpactSeverity.HIGH
                )
            }

            // Saved student marks that will become unlinked/hidden when removing subjects
            removedSpecs.forEach { removed ->
                val withMarksCount = clsStudents.count { stu ->
                    stu.examMarkRaw(newExam.examId, removed).isNotBlank()
                }
                if (withMarksCount > 0) {
                    impacts += ChangeImpactItem(
                        title = if (isBn) {
                            "$cls • ${newExam.title} • '${removed.subjectName}'-এর সংরক্ষিত নম্বর লুকিয়ে যাবে"
                        } else {
                            "$cls • ${newExam.title} • Saved marks for '${removed.subjectName}' will hide"
                        },
                        detail = if (isBn) {
                            "$withMarksCount জন শিক্ষার্থীর নম্বর ইতিমধ্যে সেভ করা আছে। বিষয়টি বাদ দিলে মার্কশিট থেকে লুকিয়ে যাবে ও মোট নম্বর/GPA বদলাবে (পরে পুনরুদ্ধার করা যাবে)।"
                        } else {
                            "$withMarksCount student(s) have saved marks. Removing hides them from marksheets and recalculates total/GPA/merit (recoverable later)."
                        },
                        severity = ImpactSeverity.HIGH
                    )
                }
            }

            // Saved results/GPA/Pass/Fail recalculation when Full/Pass/Highest changes on existing marks
            modifiedSpecs.forEach { (prev, cur) ->
                val scoringChanged = prev.fullMarks != cur.fullMarks ||
                    ExamResultCalculator.effectivePassMarks(prev) != ExamResultCalculator.effectivePassMarks(cur) ||
                    prev.highestMarkOverride != cur.highestMarkOverride
                val nameChanged = prev.subjectName != cur.subjectName

                val withMarksCount = clsStudents.count { stu ->
                    stu.examMarkRaw(newExam.examId, cur).isNotBlank() ||
                        stu.examMarkRaw(newExam.examId, prev).isNotBlank()
                }
                if (withMarksCount > 0 && (scoringChanged || nameChanged)) {
                    val reasons = buildList {
                        if (nameChanged) add(if (isBn) "নাম '${prev.subjectName}' → '${cur.subjectName}'" else "name '${prev.subjectName}' → '${cur.subjectName}'")
                        if (prev.fullMarks != cur.fullMarks) add(if (isBn) "পূর্ণমান ${prev.fullMarks} → ${cur.fullMarks}" else "Full ${prev.fullMarks} → ${cur.fullMarks}")
                        val prevPass = ExamResultCalculator.effectivePassMarks(prev)
                        val curPass = ExamResultCalculator.effectivePassMarks(cur)
                        if (prevPass != curPass) add(if (isBn) "পাস মার্ক $prevPass → $curPass" else "Pass $prevPass → $curPass")
                        if (prev.highestMarkOverride != cur.highestMarkOverride) add(if (isBn) "সর্বোচ্চ নম্বর আপডেট" else "Highest mark override updated")
                    }.joinToString(", ")

                    impacts += ChangeImpactItem(
                        title = if (isBn) {
                            "$cls • ${newExam.title} • '${cur.subjectName}' ফলাফল পুনর্গণনা"
                        } else {
                            "$cls • ${newExam.title} • '${cur.subjectName}' Results Recalculated"
                        },
                        detail = if (isBn) {
                            "$withMarksCount জন শিক্ষার্থীর সংরক্ষিত নম্বরের গ্রেড, পাস/ফেল, GPA এবং মেধাক্রম নতুন নিয়মে ($reasons) বদলে যাবে।"
                        } else {
                            "Saved marks for $withMarksCount student(s) will recalculate grades, pass/fail, GPA & merit ($reasons)."
                        },
                        severity = if (scoringChanged) ImpactSeverity.HIGH else ImpactSeverity.WARNING
                    )
                }
            }
        }
    }

    return impacts
}

/**
 * Computes what will change in OTHER exams when copying [activeClass]'s subjects from [sourceExamIdx]
 * to all 3 exams.
 */
fun computeCopyClassToAllExamsImpacts(
    exams: List<ExamTermConfig>,
    sourceExamIdx: Int,
    activeClass: String,
    allStudents: List<StudentRecord>,
    isBn: Boolean
): List<ChangeImpactItem> {
    val srcExam = exams.getOrNull(sourceExamIdx) ?: return emptyList()
    val srcForClass = srcExam.subjects.filter { it.appliesToClass(activeClass) }
    val srcNamesLower = srcForClass.map { it.subjectName.trim().lowercase() }.toSet()
    val clsStudents = allStudents.filter { it.classLevel.equals(activeClass, ignoreCase = true) }

    val impacts = mutableListOf<ChangeImpactItem>()
    exams.forEachIndexed { idx, targetExam ->
        if (idx == sourceExamIdx) return@forEachIndexed

        val existingForClass = targetExam.subjects.filter { it.appliesToClass(activeClass) }
        val unmatchedExisting = existingForClass.filter {
            it.subjectName.trim().lowercase() !in srcNamesLower
        }
        val toAddCount = srcForClass.count { src ->
            existingForClass.none { it.subjectName.trim().equals(src.subjectName.trim(), ignoreCase = true) }
        }
        val existingSingleByName = existingForClass
            .filter { it.coveredClasses().size == 1 }
            .associateBy { it.subjectName.trim().lowercase() }

        // Marks on unmatched subjects OR on previously shared subjects whose ID would change
        val hiddenMarksSubjects = existingForClass.mapNotNull { oldSpec ->
            val matchedByName = srcNamesLower.contains(oldSpec.subjectName.trim().lowercase())
            val preservesId = matchedByName && existingSingleByName.containsKey(oldSpec.subjectName.trim().lowercase())
            if (preservesId) null
            else {
                val count = clsStudents.count { stu ->
                    stu.examMarkRaw(targetExam.examId, oldSpec).isNotBlank()
                }
                if (count > 0) oldSpec.subjectName to count else null
            }
        }

        if (unmatchedExisting.isNotEmpty() || toAddCount > 0 || hiddenMarksSubjects.isNotEmpty()) {
            val removedDesc = if (unmatchedExisting.isNotEmpty()) {
                unmatchedExisting.joinToString(", ") { it.subjectName }
            } else ""

            impacts += ChangeImpactItem(
                title = if (isBn) {
                    "অন্য পরীক্ষা: Exam ${idx + 1} (${targetExam.title})"
                } else {
                    "Other Exam: Exam ${idx + 1} (${targetExam.title})"
                },
                detail = if (isBn) {
                    buildString {
                        append("$activeClass-এর ${srcForClass.size}টি বিষয় কপি হবে")
                        if (toAddCount > 0) append(" ($toAddCount টি নতুন বিষয় যোগ)")
                        if (removedDesc.isNotBlank()) append("। আগের '$removedDesc' বিষয় বাদ পড়বে")
                    }
                } else {
                    buildString {
                        append("Copies ${srcForClass.size} subject(s) for $activeClass")
                        if (toAddCount > 0) append(" (+$toAddCount added)")
                        if (removedDesc.isNotBlank()) append("; removes '$removedDesc'")
                    }
                },
                severity = if (unmatchedExisting.isNotEmpty()) ImpactSeverity.HIGH else ImpactSeverity.WARNING
            )

            hiddenMarksSubjects.forEach { (subName, stuCount) ->
                impacts += ChangeImpactItem(
                    title = if (isBn) {
                        "Exam ${idx + 1}: '$subName'-এর সংরক্ষিত নম্বর প্রভাবিত হবে"
                    } else {
                        "Exam ${idx + 1}: Saved marks for '$subName' affected"
                    },
                    detail = if (isBn) {
                        "$stuCount জন শিক্ষার্থীর '$subName' নম্বর কপি করার পর লিংক বিচ্ছিন্ন হতে পারে (পুনরুদ্ধার টুল দিয়ে ফিরিয়ে আনা যাবে)।"
                    } else {
                        "$stuCount student(s) have saved marks under '$subName' that will unlink on copy (recoverable via restore tool)."
                    },
                    severity = ImpactSeverity.HIGH
                )
            }
        }
    }
    return impacts
}

/**
 * Computes cross-class and student-data impact when adding, editing, or deleting a field
 * inside a [SubjectDefinition] (used in FieldSchemaManagerScreen and StudentEditorScreen).
 */
fun computeSubjectFieldImpacts(
    subject: SubjectDefinition,
    activeClass: String,
    actionLabelEn: String,
    actionLabelBn: String,
    targetField: SubjectFieldDef?,
    allStudents: List<StudentRecord>,
    isBn: Boolean,
    includeSameClassStudentsNote: Boolean = false
): List<ChangeImpactItem> {
    val covered = subject.coveredClasses()
    val otherClasses = covered.filterNot { it.equals(activeClass, ignoreCase = true) }
    val impacts = mutableListOf<ChangeImpactItem>()

    if (otherClasses.isNotEmpty()) {
        val otherStudentsCount = allStudents.count { stu ->
            otherClasses.any { it.equals(stu.classLevel, ignoreCase = true) }
        }
        impacts += ChangeImpactItem(
            title = if (isBn) {
                "কমন বিষয় '${subject.name}' (${otherClasses.size}টি অন্য শ্রেণি)"
            } else {
                "Shared Subject '${subject.name}' (${otherClasses.size} other class(es))"
            },
            detail = if (isBn) {
                "$actionLabelBn করলে শুধু $activeClass নয়, ${otherClasses.joinToString(", ")} শ্রেণির মোট $otherStudentsCount জন শিক্ষার্থীর অ্যাসেসমেন্টও পরিবর্তন হবে।"
            } else {
                "$actionLabelEn affects not only $activeClass, but also ${otherClasses.joinToString(", ")} ($otherStudentsCount student(s))."
            },
            severity = ImpactSeverity.HIGH
        )
    } else if (includeSameClassStudentsNote) {
        val classStudentsCount = allStudents.count { stu ->
            covered.any { it.equals(stu.classLevel, ignoreCase = true) }
        }
        if (classStudentsCount > 1) {
            impacts += ChangeImpactItem(
                title = if (isBn) {
                    "পুরো শ্রেণির শিক্ষার্থীদের ওপর প্রভাব ($activeClass)"
                } else {
                    "Applies to Entire Class ($activeClass)"
                },
                detail = if (isBn) {
                    "এটি একজনের প্রোফাইলে নয়, $activeClass-এর সকল $classStudentsCount জন শিক্ষার্থীর জন্য $actionLabelBn করবে।"
                } else {
                    "This $actionLabelEn for ALL $classStudentsCount student(s) in $activeClass, not just one student."
                },
                severity = ImpactSeverity.WARNING
            )
        }
    }

    if (targetField != null) {
        val savedValuesCount = allStudents.count { stu ->
            covered.any { it.equals(stu.classLevel, ignoreCase = true) } &&
                stu.subjectValue(subject.id, targetField.fieldId).isNotBlank()
        }
        if (savedValuesCount > 0) {
            impacts += ChangeImpactItem(
                title = if (isBn) {
                    "'${targetField.label}' ফিল্ডে সংরক্ষিত তথ্য"
                } else {
                    "Saved Data in '${targetField.label}'"
                },
                detail = if (isBn) {
                    "$savedValuesCount জন শিক্ষার্থীর এই ফিল্ডে আগে থেকেই মান/নম্বর সেভ করা আছে — পরিবর্তন/মুছে ফেললে তাদের পারফরম্যান্স স্কোর ও চার্ট প্রভাবিত হবে।"
                } else {
                    "$savedValuesCount student(s) already have saved entries in this field — changing or removing it updates their performance % and charts."
                },
                severity = ImpactSeverity.HIGH
            )
        }
    }

    return impacts
}

/**
 * Computes ripple impact when creating, editing, or deleting a school-wide [CustomFieldDef].
 */
fun computeCustomFieldImpacts(
    field: CustomFieldDef,
    actionLabelEn: String,
    actionLabelBn: String,
    allStudents: List<StudentRecord>,
    isBn: Boolean
): List<ChangeImpactItem> {
    val impacts = mutableListOf<ChangeImpactItem>()
    impacts += ChangeImpactItem(
        title = if (isBn) {
            "সকল শ্রেণিতে প্রযোজ্য (${allStudents.size} জন শিক্ষার্থী)"
        } else {
            "School-Wide Field (${allStudents.size} students across all classes)"
        },
        detail = if (isBn) {
            "'${field.label}' ($actionLabelBn) প্রি-প্রাইমারি থেকে ৫ম শ্রেণির সকল শিক্ষার্থীর প্রোফাইল ও Excel এক্সপোর্টে পরিবর্তন আনবে।"
        } else {
            "$actionLabelEn '${field.label}' applies across Pre-Primary through Class 5 profiles and Excel exports."
        },
        severity = ImpactSeverity.WARNING
    )
    if (field.id.isNotBlank()) {
        val populatedCount = allStudents.count { it.customValue(field.id).isNotBlank() }
        if (populatedCount > 0) {
            impacts += ChangeImpactItem(
                title = if (isBn) {
                    "$populatedCount জন শিক্ষার্থীর সংরক্ষিত তথ্য আছে"
                } else {
                    "$populatedCount Student(s) Have Saved Values"
                },
                detail = if (isBn) {
                    "এই ফিল্ডে $populatedCount জন শিক্ষার্থীর তথ্য সংরক্ষিত রয়েছে।"
                } else {
                    "$populatedCount student(s) already have saved data in '${field.label}'."
                },
                severity = ImpactSeverity.HIGH
            )
        }
    }
    return impacts
}
