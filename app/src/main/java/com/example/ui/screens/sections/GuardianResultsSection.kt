package com.example.ui.screens.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firebase.GuardianDashboardSnapshot
import com.example.data.model.CombinedThreeTermSubjectRow
import com.example.data.model.ExamPassOutcome
import com.example.data.model.ExamResultCalculator
import com.example.data.model.ExamTermConfig
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectEvaluation
import com.example.ui.components.GuardianEmptyStateCard
import com.example.ui.components.GuardianSectionCard
import com.example.ui.theme.SemanticPassGreen
import com.example.ui.theme.SemanticPassGreenContainer
import com.example.ui.theme.SemanticWarningAmber

@Composable
fun GuardianResultsSection(
    snapshot: GuardianDashboardSnapshot,
    selectedChild: StudentRecord?,
    selectedExamId: String,
    isExportingPdf: Boolean,
    isBangla: Boolean,
    onSelectExam: (String) -> Unit,
    onExportPdf: (ExamTermConfig) -> Unit
) {
    if (selectedChild == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            GuardianEmptyStateCard(
                icon = Icons.Rounded.Assessment,
                title = if (isBangla) "ফলাফল দেখার জন্য সন্তান নির্বাচন করুন" else "Select a Child First",
                subtitle = if (isBangla) {
                    "সন্তানের তথ্য লোড হলে প্রকাশিত প্রান্তিক ফলাফল ও মার্কশিট PDF দেখতে পাবেন।"
                } else {
                    "Once your child's profile loads, published term results and PDF marksheets appear here."
                }
            )
        }
        return
    }

    val activeExam = remember(snapshot.examConfigs, selectedExamId) {
        snapshot.examConfigs.firstOrNull { it.examId == selectedExamId }
            ?: snapshot.publishedExams.lastOrNull()
            ?: snapshot.examConfigs.firstOrNull()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("guardian_results_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (snapshot.publishedExams.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Column {
                            Text(
                                text = if (isBangla) "ফলাফল এখনো প্রকাশিত হয়নি" else "Results Not Published Yet",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isBangla) {
                                    "শ্রেণি শিক্ষক বা প্রধান শিক্ষক ফলাফল প্রকাশ করলে এই ট্যাবে দেখতে ও পিডিএফ ডাউনলোড করতে পারবেন।"
                                } else {
                                    "Once the teacher publishes exam results for guardians, marks and PDF download will unlock automatically."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Term Selector Strip (honoring publishedForGuardians strictly)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("results_exam_selector"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                snapshot.examConfigs.forEach { exam ->
                    val isSelected = activeExam?.examId == exam.examId
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectExam(exam.examId) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (exam.publishedForGuardians) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (exam.publishedForGuardians) SemanticPassGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        label = {
                            Text(
                                text = exam.title,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("exam_chip_${exam.examId}")
                    )
                }
            }
        }

        if (activeExam == null || !activeExam.publishedForGuardians) {
            item {
                GuardianEmptyStateCard(
                    icon = Icons.Rounded.Lock,
                    title = if (isBangla) {
                        "${activeExam?.title ?: "এই প্রান্তিকের"} ফলাফল এখনো প্রকাশিত হয়নি"
                    } else {
                        "${activeExam?.title ?: "This term's"} results are not published yet"
                    },
                    subtitle = if (isBangla) {
                        "শিক্ষার্থীর পরীক্ষার খাতা মূল্যায়ন ও অ্যাডমিন অনুমোদনের পর ফলাফল অভিভাবকদের জন্য উন্মুক্ত করা হবে।"
                    } else {
                        "Marks stay hidden until the school publishes this exam term for guardians."
                    }
                )
            }
            return@LazyColumn
        }

        // Published exam evaluation
        val highestMap = snapshot.highestByExamAndSubject[activeExam.examId].orEmpty()
        val meritPair = snapshot.meritRankByChildAndExam[selectedChild.id]?.get(activeExam.examId)
        val summary = ExamResultCalculator.evaluateSingleStudentSummary(
            exam = activeExam,
            student = selectedChild,
            highestBySubjectId = highestMap,
            allExamConfigs = snapshot.examConfigs,
            meritPosition = meritPair?.first
        )
        val publishedExamIds = snapshot.publishedExams.map { it.examId }.toSet()
        val combinedTotals = ExamResultCalculator.computeCombinedThreeTermTotals(
            student = selectedChild,
            examConfigs = snapshot.examConfigs,
            activeExamId = activeExam.examId
        )
        val combinedRowByName = combinedTotals.subjectRows.associateBy {
            it.subjectName.trim().lowercase()
        }

        // Outcome Summary Banner + Merit + GPA + PDF Export CTA
        item {
            val outcomeColor = when (summary.outcome) {
                ExamPassOutcome.PASS -> SemanticPassGreen
                ExamPassOutcome.FAIL -> MaterialTheme.colorScheme.error
                ExamPassOutcome.PENDING -> SemanticWarningAmber
            }
            val outcomeBg = when (summary.outcome) {
                ExamPassOutcome.PASS -> SemanticPassGreenContainer
                ExamPassOutcome.FAIL -> MaterialTheme.colorScheme.errorContainer
                ExamPassOutcome.PENDING -> MaterialTheme.colorScheme.secondaryContainer
            }
            val outcomeLabel = when (summary.outcome) {
                ExamPassOutcome.PASS -> if (isBangla) "উত্তীর্ণ (PASS)" else "PASSED"
                ExamPassOutcome.FAIL -> if (isBangla) "অকৃতকার্য (FAIL)" else "FAILED"
                ExamPassOutcome.PENDING -> if (isBangla) "প্রক্রিয়াধীন" else "PENDING"
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exam_summary_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeExam.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${selectedChild.primaryName()} • ${if (isBangla) "রোল" else "Roll"} ${selectedChild.rollNumber.ifBlank { "—" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = outcomeBg
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = when (summary.outcome) {
                                        ExamPassOutcome.PASS -> Icons.Rounded.CheckCircle
                                        ExamPassOutcome.FAIL -> Icons.Rounded.WarningAmber
                                        ExamPassOutcome.PENDING -> Icons.Rounded.HourglassEmpty
                                    },
                                    contentDescription = null,
                                    tint = outcomeColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = outcomeLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = outcomeColor
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ResultStatBox(
                            label = if (isBangla) "মোট প্রাপ্ত" else "Total Obtained",
                            value = "${ExamResultCalculator.formatMark(summary.totalObtained)} / ${summary.configuredFullMarks}",
                            sub = "${summary.percentage}%",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        ResultStatBox(
                            label = "GPA",
                            value = if (summary.outcome == ExamPassOutcome.PENDING) "—" else ExamResultCalculator.formatGpa(summary.gpa),
                            sub = if (summary.failedSubjectsCount > 0) {
                                if (isBangla) "${summary.failedSubjectsCount} বিষয়ে F" else "${summary.failedSubjectsCount} failed"
                            } else {
                                if (isBangla) "সকল বিষয়ে পাস" else "All passed"
                            },
                            accent = outcomeColor,
                            modifier = Modifier.weight(1f)
                        )
                        val meritTxt = meritPair?.let { (r, t) -> "${ExamResultCalculator.ordinal(r)}/$t" } ?: "—"
                        ResultStatBox(
                            label = if (isBangla) "মেধাক্রম" else "Merit Rank",
                            value = meritTxt,
                            sub = if (summary.isFinalExam) {
                                if (isBangla) "বার্ষিক মেধাতালিকা" else "Annual Merit"
                            } else {
                                if (isBangla) "সাময়িক মূল্যায়ন" else "Term Result"
                            },
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = { onExportPdf(activeExam) },
                        enabled = !isExportingPdf,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("download_marksheet_pdf_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (isExportingPdf) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isBangla) "পিডিএফ তৈরি হচ্ছে..." else "Generating PDF...")
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isBangla) "📥 মার্কশিট পিডিএফ ডাউনলোড/শেয়ার" else "Download / Share A4 Marksheet PDF",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Combined 3-Term Average Banner (Final Exam when multiple published terms exist)
        if (summary.isFinalExam && publishedExamIds.size > 1 && combinedTotals.threeTermAvgTotal != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = if (isBangla) "৩ প্রান্তিকের সম্মিলিত গড়" else "3-Term Combined Average",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${ExamResultCalculator.formatMark(combinedTotals.threeTermAvgTotal)} / ${combinedTotals.configuredFullMarks}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Subject-wise Breakdown Cards
        item {
            GuardianSectionCard(
                title = if (isBangla) "বিষয়ভিত্তিক নম্বর ও গ্রেড" else "Subject-wise Marks & Grade",
                icon = Icons.Rounded.Assessment
            ) {
                if (summary.subjectEvaluations.isEmpty()) {
                    Text(
                        text = if (isBangla) {
                            "এই প্রান্তিকের জন্য কোনো বিষয় নির্ধারিত নেই।"
                        } else {
                            "No subjects configured for this exam."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        summary.subjectEvaluations.forEachIndexed { idx, ev ->
                            val combinedRow = combinedRowByName[ev.spec.subjectName.trim().lowercase()]
                            SubjectResultRowCard(
                                ev = ev,
                                showCombinedTerms = summary.isFinalExam && publishedExamIds.size > 1,
                                publishedExamIds = publishedExamIds,
                                combinedRow = combinedRow,
                                isBangla = isBangla
                            )
                            if (idx < summary.subjectEvaluations.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectResultRowCard(
    ev: SubjectEvaluation,
    showCombinedTerms: Boolean,
    publishedExamIds: Set<String>,
    combinedRow: CombinedThreeTermSubjectRow?,
    isBangla: Boolean
) {
    val gradeColor = when {
        ev.isPassed -> SemanticPassGreen
        ev.letterGrade == "—" -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.error
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ev.spec.subjectName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isBangla) {
                        "পূর্ণ: ${ev.spec.fullMarks} • পাস: ${ev.effectivePassMarks}" +
                            if (ev.highestInClass > 0.0) " • শ্রেণি সর্বোচ্চ: ${ExamResultCalculator.formatMark(ev.highestInClass)}" else ""
                    } else {
                        "Full: ${ev.spec.fullMarks} • Pass: ${ev.effectivePassMarks}" +
                            if (ev.highestInClass > 0.0) " • Highest: ${ExamResultCalculator.formatMark(ev.highestInClass)}" else ""
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = gradeColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = ev.letterGrade,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = gradeColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val contStr = if (ev.continuousAbsent) "ABS" else ev.continuous?.let { ExamResultCalculator.formatMark(it) } ?: "—"
            val sumStr = if (ev.summativeAbsent) "ABS" else ev.summative?.let { ExamResultCalculator.formatMark(it) } ?: "—"
            val totStr = if (ev.isAbsent) "ABS" else ev.obtained?.let { ExamResultCalculator.formatMark(it) } ?: "—"

            MiniMarkCell(
                label = if (isBangla) "ধারাবাহিক" else "Continuous",
                value = contStr,
                modifier = Modifier.weight(1f)
            )
            MiniMarkCell(
                label = if (isBangla) "সামষ্টিক" else "Summative",
                value = sumStr,
                modifier = Modifier.weight(1f)
            )
            MiniMarkCell(
                label = if (isBangla) "মোট প্রাপ্ত" else "Total",
                value = totStr,
                highlight = gradeColor,
                modifier = Modifier.weight(1f)
            )
        }

        if (showCombinedTerms && combinedRow != null) {
            fun termTxt(termId: String, total: Double?, isAbs: Boolean): String = when {
                termId !in publishedExamIds -> "🔒"
                isAbs -> "ABS"
                total != null -> ExamResultCalculator.formatMark(total)
                else -> "—"
            }
            val t1 = termTxt(combinedRow.term1.examId, combinedRow.term1.total, combinedRow.term1.isAbsent)
            val t2 = termTxt(combinedRow.term2.examId, combinedRow.term2.total, combinedRow.term2.isAbsent)
            val t3 = termTxt(combinedRow.term3.examId, combinedRow.term3.total, combinedRow.term3.isAbsent)
            Text(
                text = if (isBangla) {
                    "১ম: $t1  •  ২য়: $t2  •  ৩য়: $t3"
                } else {
                    "T1: $t1  •  T2: $t2  •  T3: $t3"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MiniMarkCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Color? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = highlight ?: MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ResultStatBox(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
