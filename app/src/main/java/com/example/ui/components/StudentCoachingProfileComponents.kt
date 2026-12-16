package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CoCurricularCatalog
import com.example.data.model.FormBadgeTier
import com.example.data.model.StudentCoachingProfile
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectPriorityClassifier
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SemanticIronGold
import com.example.ui.theme.SemanticPassGreen
import com.example.ui.theme.SemanticPassGreenContainer
import com.example.ui.theme.SemanticOnPassGreenContainer
import com.example.ui.theme.SemanticWarningAmber

@Composable
fun FormTierBadge(
    tier: FormBadgeTier,
    isBangla: Boolean,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (tier) {
        FormBadgeTier.TOP_FORM -> SemanticPassGreenContainer to SemanticOnPassGreenContainer
        FormBadgeTier.RISING_STAR -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        FormBadgeTier.STEADY -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        FormBadgeTier.WATCH -> Color(0xFFFEF3C7) to Color(0xFF92400E)
        FormBadgeTier.AT_RISK -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = tier.localized(isBangla),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScoutQuickSummaryCard(
    profile: StudentCoachingProfile,
    isBangla: Boolean,
    onJumpToCoaching: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBangla) "কোচিং ও স্কাউট এক নজরে" else "Coach & Scout Snapshot",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                FormTierBadge(tier = profile.formTier, isBangla = isBangla)
            }

            // 4 KPI Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ScoutMiniStatBox(
                    label = if (isBangla) "পরীক্ষা গড়" else "Exam Avg",
                    value = "${profile.examAvgPct ?: profile.overallPct}%",
                    accentColor = scoreTierColor(profile.examAvgPct ?: profile.overallPct, profile.totalFailures > 0),
                    modifier = Modifier.weight(1f)
                )
                ScoutMiniStatBox(
                    label = if (isBangla) "উপস্থিতি" else "Attend",
                    value = if (profile.student.totalSchoolDays > 0) "${profile.attendancePct}%" else "—",
                    accentColor = if (profile.student.totalSchoolDays > 0 && profile.attendancePct < 75) MaterialTheme.colorScheme.error else SemanticPassGreen,
                    modifier = Modifier.weight(1f)
                )
                ScoutMiniStatBox(
                    label = if (isBangla) "ধারাবাহিক" else "Cont.",
                    value = profile.continuousAvgPct?.let { "$it%" } ?: "—",
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                ScoutMiniStatBox(
                    label = if (isBangla) "সামষ্টিক" else "Sum.",
                    value = profile.summativeAvgPct?.let { "$it%" } ?: "—",
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }

            // Term delta chip if available
            val delta = profile.termDeltaPct
            if (delta != null) {
                val up = delta >= 0
                Surface(
                    color = if (up) SemanticPassGreenContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (up) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown,
                            contentDescription = null,
                            tint = if (up) SemanticPassGreen else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isBangla) {
                                if (up) "প্রান্তিক অগ্রগতি: +$delta% উন্নতি হয়েছে" else "প্রান্তিক পরিবর্তন: $delta% কমেছে (মনোযোগ প্রয়োজন)"
                            } else {
                                if (up) "Term Trajectory: +$delta% improvement" else "Term Trajectory: $delta% drop (Needs check-in)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (up) SemanticOnPassGreenContainer else MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Core Subjects First-Glance Overview (Category A+ first with foundational emphasis, then Category A)
            val coreSubjects = remember(profile.subjectMetrics) {
                SubjectPriorityClassifier.coreSubjectsInDisplayOrder(profile.subjectMetrics)
            }
            val hasAuxiliarySubjects = remember(profile.subjectMetrics) {
                profile.subjectMetrics.any { SubjectPriorityClassifier.isAuxiliary(it.subjectName) }
            }
            if (coreSubjects.isNotEmpty()) {
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isBangla) "মূল ভিত্তি (A+) ও প্রধান বিষয় (A):" else "Core Priority Overview (A+ First, Then A):",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        coreSubjects.forEach { sub ->
                            val isAPlus = SubjectPriorityClassifier.isCategoryAPlus(sub.subjectName)
                            val hasScore = sub.avgPct > 0 || sub.failCount > 0 || sub.absCount > 0
                            val scoreStr = if (hasScore) {
                                "${sub.avgPct}%${if (sub.absCount > 0) " • ABS" else ""}"
                            } else {
                                "—"
                            }
                            Surface(
                                color = if (isAPlus) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f)
                                },
                                border = if (isAPlus) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                                } else null,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag(
                                    if (isAPlus) "scout_core_a_plus_chip" else "scout_core_a_chip"
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Surface(
                                        color = if (isAPlus) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                        shape = RoundedCornerShape(5.dp)
                                    ) {
                                        Text(
                                            text = if (isAPlus) "A+" else "A",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isAPlus) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondary,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                    Text(
                                        text = "${sub.subjectName}: $scoreStr",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isAPlus) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (isAPlus) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        }
                                    )
                                }
                            }
                        }
                    }
                    if (hasAuxiliarySubjects) {
                        Text(
                            text = if (isBangla) {
                                "সহায়ক বিষয়গুলো (স্বাস্থ্য, শিল্পকলা, ধর্ম) পূর্ণ মার্কশিটে সংরক্ষিত আছে।"
                            } else {
                                "Auxiliary subjects (Health, Arts, Religion) remain in full Marksheet."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Strengths vs Weaknesses pills (Core-only: Category A+ first, then Category A; Auxiliary excluded)
            val coreStrongSubjects = remember(profile.strongSubjects) {
                SubjectPriorityClassifier.sortForTopStrengths(profile.strongSubjects)
            }
            val coreWeakSubjects = remember(profile.weakSubjects) {
                SubjectPriorityClassifier.sortForFocusNeeded(profile.weakSubjects)
            }
            if (coreStrongSubjects.isNotEmpty() || coreWeakSubjects.isNotEmpty()) {
                HorizontalDivider()
                if (coreStrongSubjects.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isBangla) "শক্তিশালী বিষয়:" else "Top Strengths:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = SemanticPassGreen
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            coreStrongSubjects.take(5).forEach { sub ->
                                val isAPlus = SubjectPriorityClassifier.isCategoryAPlus(sub.subjectName)
                                Surface(
                                    color = SemanticPassGreenContainer,
                                    border = if (isAPlus) {
                                        BorderStroke(1.dp, SemanticPassGreen.copy(alpha = 0.55f))
                                    } else null,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${if (isAPlus) "A+ • " else ""}${sub.subjectName} (${sub.avgPct}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SemanticOnPassGreenContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                if (coreWeakSubjects.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isBangla) "উন্নতির ক্ষেত্র (দুর্বলতা):" else "Focus Needed:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            coreWeakSubjects.take(5).forEach { sub ->
                                val isAPlus = SubjectPriorityClassifier.isCategoryAPlus(sub.subjectName)
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    border = if (isAPlus) {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f))
                                    } else null,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${if (isAPlus) "A+ • " else ""}${sub.subjectName} (${sub.avgPct}%${if (sub.absCount > 0) " • ABS" else ""})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Talents preview strip (deduplicating custom tags that are categorized in skilled/interested)
            val allTalents = profile.skilledTalents.map { "★ ${CoCurricularCatalog.displayLabel(it, isBangla)}" } +
                profile.interestedTalents.map { CoCurricularCatalog.displayLabel(it, isBangla) } +
                profile.customTalents.filterNot { it in profile.skilledTalents || it in profile.interestedTalents }
            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onJumpToCoaching),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isBangla) "সহশিক্ষা প্রতিভা ও আগ্রহ:" else "Talents & Interests:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    if (allTalents.isEmpty()) {
                        Text(
                            text = if (isBangla) "এখনো যুক্ত করা হয়নি — 'করণীয় ও প্রতিভা' ট্যাবে যুক্ত করুন" else "Not tagged yet — add in Coaching tab",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            allTalents.take(6).forEach { tag ->
                                val isSkilled = tag.startsWith("★ ")
                                Surface(
                                    color = if (isSkilled) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSkilled) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSkilled) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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

@Composable
private fun ScoutMiniStatBox(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = accentColor,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ReportCardFeedbackSummaryCard(
    profile: StudentCoachingProfile,
    isBangla: Boolean,
    onCopySummary: (String) -> Unit,
    onShareWhatsApp: (String) -> Unit,
    onApplyToOverviewComment: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
    sharePlatformLabel: String = "WhatsApp"
) {
    val feedback = profile.reportCardSummary(isBangla)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isBangla) "৫. অভিভাবকের জন্য রিপোর্ট কার্ড মূল্যায়ন" else "5. Parent Report Card Feedback",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = feedback,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onCopySummary(feedback) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(40.dp).testTag("profile_copy_feedback_btn")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isBangla) "কপি" else "Copy", style = MaterialTheme.typography.labelSmall)
                }
                if (onApplyToOverviewComment != null) {
                    FilledTonalButton(
                        onClick = { onApplyToOverviewComment(feedback) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f).height(40.dp).testTag("profile_apply_feedback_btn")
                    ) {
                        Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBangla) "মন্তব্যে বসান" else "Use as Note", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Button(
                    onClick = { onShareWhatsApp(feedback) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(40.dp).testTag("profile_whatsapp_feedback_btn")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(sharePlatformLabel, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
fun RiskReasonsAndActionPlanSection(
    profile: StudentCoachingProfile,
    isBangla: Boolean,
    modifier: Modifier = Modifier
) {
    val reasons = profile.riskReasons(isBangla)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Risk / Status Diagnostics
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (reasons.isNotEmpty()) {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                } else {
                    SemanticPassGreenContainer.copy(alpha = 0.45f)
                }
            ),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (reasons.isNotEmpty()) Icons.Rounded.WarningAmber else Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = if (reasons.isNotEmpty()) MaterialTheme.colorScheme.error else SemanticPassGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isBangla) {
                            if (reasons.isNotEmpty()) "ঝুঁকি ও দুর্বলতার কারণ (${reasons.size})" else "শিক্ষার্থীর অবস্থা নিরাপদ ও স্থিতিশীল"
                        } else {
                            if (reasons.isNotEmpty()) "Risk Factors & Why (${reasons.size})" else "Status Healthy & On Track"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (reasons.isEmpty()) {
                    Text(
                        text = if (isBangla) {
                            "কোনো বিষয়ে অকৃতকার্য বা বড় উপস্থিতি-ঘাটতি নেই। বর্তমান ধারাবাহিকতা বজায় রাখুন।"
                        } else {
                            "No failing subjects or serious attendance drops detected. Maintain current study momentum."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    reasons.forEach { reason ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text("•", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                            Text(reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        // Action Plan (Teacher + Guardian)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isBangla) "৪. শিক্ষক ও অভিভাবকের করণীয় (Action Plan)" else "4. Teacher & Guardian Action Plan",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                profile.actionPlan.forEach { item ->
                    val isTeacher = item.audience == "TEACHER"
                    Surface(
                        color = if (isTeacher) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isTeacher) Icons.Rounded.School else Icons.Rounded.FamilyRestroom,
                                    contentDescription = null,
                                    tint = if (isTeacher) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = (if (isTeacher) (if (isBangla) "[শিক্ষক] " else "[Teacher] ")
                                    else (if (isBangla) "[অভিভাবক] " else "[Guardian] ")) + item.title(isBangla),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = item.detail(isBangla),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoCurricularTalentsEditorCard(
    student: StudentRecord,
    isBangla: Boolean,
    isSaving: Boolean,
    onSaveTalents: (StudentRecord) -> Unit,
    modifier: Modifier = Modifier,
    isAdmin: Boolean = true
) {
    var interested by remember(student.id, student.customValues[StudentRecord.TALENT_INTERESTED_KEY]) {
        mutableStateOf(student.interestedTalents())
    }
    var skilled by remember(student.id, student.customValues[StudentRecord.TALENT_SKILLED_KEY], student.customValues["cf_govt_cub_pack"]) {
        mutableStateOf(student.skilledTalents())
    }
    var customTags by remember(student.id, student.customValues[StudentRecord.TALENT_CUSTOM_KEY]) {
        mutableStateOf(student.customTalents())
    }
    var newCustomTag by remember { mutableStateOf("") }

    val savedUpdated = student.withTalents(interested = interested, skilled = skilled, custom = customTags)
    val isDirty = savedUpdated.customValues[StudentRecord.TALENT_INTERESTED_KEY] != student.customValues[StudentRecord.TALENT_INTERESTED_KEY] ||
        savedUpdated.customValues[StudentRecord.TALENT_SKILLED_KEY] != student.customValues[StudentRecord.TALENT_SKILLED_KEY] ||
        savedUpdated.customValues[StudentRecord.TALENT_CUSTOM_KEY] != student.customValues[StudentRecord.TALENT_CUSTOM_KEY]

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBangla) "সহশিক্ষা প্রতিভা ও আগ্রহ" else "Co-Curricular Talents & Interests",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBangla) {
                            "১ বার ট্যাপ = আগ্রহী • ২য় বার ট্যাপ = পারদর্শী (★) • ৩য় বার = বাদ"
                        } else {
                            "Tap 1x = Interested • Tap 2x = Skilled (★) • Tap 3x = Clear"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CoCurricularCatalog.PRESETS.forEach { preset ->
                    val isSkilled = preset.id in skilled
                    val isInterested = preset.id in interested
                    val selected = isSkilled || isInterested
                    FilterChip(
                        selected = selected,
                        enabled = isAdmin,
                        onClick = {
                            if (isAdmin) {
                                when {
                                    !selected -> {
                                        interested = interested + preset.id
                                        skilled = skilled - preset.id
                                    }
                                    isInterested -> {
                                        interested = interested - preset.id
                                        skilled = skilled + preset.id
                                    }
                                    else -> {
                                        interested = interested - preset.id
                                        skilled = skilled - preset.id
                                    }
                                }
                            }
                        },
                        leadingIcon = if (isSkilled) {
                            { Icon(Icons.Rounded.Star, contentDescription = "Skilled", modifier = Modifier.size(16.dp)) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (isSkilled) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = if (isSkilled) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = SemanticIronGold
                        ),
                        label = {
                            val suffix = if (isSkilled) " ★" else if (isInterested) " (আগ্রহ)" else ""
                            Text(preset.localizedLabel(isBangla) + suffix)
                        },
                        modifier = Modifier.testTag("talent_chip_${preset.id}")
                    )
                }
            }

            if (customTags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    customTags.forEach { tag ->
                        val isSkilledCustom = tag in skilled
                        val isInterestedCustom = tag in interested
                        val selectedCustom = isSkilledCustom || isInterestedCustom
                        FilterChip(
                            selected = selectedCustom || true,
                            enabled = isAdmin,
                            onClick = {
                                if (isAdmin) {
                                    when {
                                        isInterestedCustom -> {
                                            interested = interested - tag
                                            skilled = skilled + tag
                                        }
                                        isSkilledCustom -> {
                                            interested = interested - tag
                                            skilled = skilled - tag
                                            customTags = customTags - tag
                                        }
                                        else -> {
                                            interested = interested + tag
                                            skilled = skilled - tag
                                        }
                                    }
                                }
                            },
                            leadingIcon = if (isSkilledCustom) {
                                { Icon(Icons.Rounded.Star, contentDescription = "Skilled", modifier = Modifier.size(16.dp)) }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = when {
                                    isSkilledCustom -> MaterialTheme.colorScheme.secondaryContainer
                                    isInterestedCustom -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                selectedLabelColor = when {
                                    isSkilledCustom -> MaterialTheme.colorScheme.onSecondaryContainer
                                    isInterestedCustom -> MaterialTheme.colorScheme.onPrimaryContainer
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                selectedLeadingIconColor = SemanticIronGold
                            ),
                            label = {
                                val suffix = when {
                                    isSkilledCustom -> " ★"
                                    isInterestedCustom -> if (isBangla) " (আগ্রহ)" else " (Interested)"
                                    else -> ""
                                }
                                Text(tag + suffix)
                            },
                            modifier = Modifier.testTag("talent_custom_chip_$tag")
                        )
                    }
                }
            }

            if (isAdmin) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newCustomTag,
                        onValueChange = { newCustomTag = it.take(40) },
                        label = { Text(if (isBangla) "অন্যান্য প্রতিভা (যেমন: নাচ, বিতর্ক)" else "Custom talent tag") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("talent_custom_input")
                    )
                    FilledTonalButton(
                        onClick = {
                            val cleaned = newCustomTag.trim().replace(",", " ")
                            if (cleaned.isNotBlank()) {
                                if (cleaned !in customTags) {
                                    customTags = customTags + cleaned
                                }
                                if (cleaned !in skilled && cleaned !in interested) {
                                    interested = interested + cleaned
                                }
                                newCustomTag = ""
                            }
                        },
                        enabled = newCustomTag.isNotBlank(),
                        modifier = Modifier.height(50.dp).testTag("talent_custom_add_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add Custom Talent", modifier = Modifier.size(18.dp))
                    }
                }

                Button(
                    onClick = { onSaveTalents(savedUpdated) },
                    enabled = !isSaving && isDirty,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("talent_save_button")
                ) {
                    Text(
                        if (isBangla) {
                            if (isDirty) "প্রতিভা ও আগ্রহ সংরক্ষণ করুন" else "সংরক্ষিত আছে ✓"
                        } else {
                            if (isDirty) "Save Talents & Interests" else "Saved ✓"
                        }
                    )
                }
            }
        }
    }
}
