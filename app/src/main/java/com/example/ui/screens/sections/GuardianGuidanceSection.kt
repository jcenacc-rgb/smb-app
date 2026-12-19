package com.example.ui.screens.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.unit.dp
import com.example.data.firebase.GuardianDashboardSnapshot
import com.example.data.model.CoCurricularCatalog
import com.example.data.model.CommandCenterAnalytics
import com.example.data.model.FormBadgeTier
import com.example.data.model.StudentCoachingAnalytics
import com.example.data.model.StudentRecord
import com.example.ui.components.GuardianEmptyStateCard
import com.example.ui.components.GuardianSectionCard
import com.example.ui.theme.SemanticPassGreen
import com.example.ui.theme.SemanticPassGreenContainer
import com.example.ui.theme.SemanticWarningAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuardianGuidanceSection(
    snapshot: GuardianDashboardSnapshot,
    selectedChild: StudentRecord?,
    isBangla: Boolean
) {
    if (selectedChild == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            GuardianEmptyStateCard(
                icon = Icons.Rounded.Lightbulb,
                title = if (isBangla) "পরামর্শ দেখতে সন্তান নির্বাচন করুন" else "Select a Child First",
                subtitle = if (isBangla) {
                    "সন্তানের আগ্রহ, দক্ষতা, দুর্বলতা ও করণীয় পরামর্শ এখানে দেখতে পাবেন।"
                } else {
                    "Interests, strengths, weaknesses, and guardian action plan appear here."
                }
            )
        }
        return
    }

    val profile = remember(selectedChild, snapshot.coachingProfileByChildId, snapshot.subjects, snapshot.examConfigs, isBangla) {
        snapshot.coachingProfileByChildId[selectedChild.id]
            ?: StudentCoachingAnalytics.buildStudentProfile(
                student = selectedChild,
                classPeers = emptyList(),
                subjects = snapshot.subjects,
                examConfigs = snapshot.examConfigs,
                isBangla = isBangla
            )
    }

    val interests = remember(selectedChild, isBangla) {
        selectedChild.interestedTalents().map { CoCurricularCatalog.displayLabel(it, isBangla) }
    }
    val skilledTags = remember(selectedChild, isBangla) {
        (selectedChild.skilledTalents().map { CoCurricularCatalog.displayLabel(it, isBangla) } +
            selectedChild.customTalents()).distinct()
    }
    val strengths = remember(selectedChild, profile) {
        CommandCenterAnalytics.extractDynamicStrengths(selectedChild, profile)
    }
    val weaknesses = remember(selectedChild, profile) {
        CommandCenterAnalytics.extractDynamicWeaknesses(selectedChild, profile)
    }
    val teacherNotes = remember(selectedChild) {
        CommandCenterAnalytics.extractImprovementNotes(selectedChild)
    }
    val guardianActions = remember(profile) {
        profile.actionPlan.filter { it.audience.equals("GUARDIAN", ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("guardian_guidance_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Form Tier & Summary Card
        item {
            val tierAccent = when (profile.formTier) {
                FormBadgeTier.TOP_FORM, FormBadgeTier.RISING_STAR -> SemanticPassGreen
                FormBadgeTier.STEADY -> MaterialTheme.colorScheme.primary
                FormBadgeTier.WATCH -> SemanticWarningAmber
                FormBadgeTier.AT_RISK -> MaterialTheme.colorScheme.error
            }
            val tierBg = when (profile.formTier) {
                FormBadgeTier.TOP_FORM, FormBadgeTier.RISING_STAR -> SemanticPassGreenContainer
                FormBadgeTier.STEADY -> MaterialTheme.colorScheme.primaryContainer
                FormBadgeTier.WATCH -> MaterialTheme.colorScheme.secondaryContainer
                FormBadgeTier.AT_RISK -> MaterialTheme.colorScheme.errorContainer
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TrendingUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (isBangla) "সার্বিক মূল্যায়ন সারাংশ" else "Holistic Progress Summary",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tierBg
                        ) {
                            Text(
                                text = profile.formTier.localized(isBangla),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = tierAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = profile.reportCardSummary(isBangla),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Interests & Talents
        item {
            GuardianSectionCard(
                title = if (isBangla) "আগ্রহ ও সহশিক্ষা প্রতিভা" else "Interests & Co-Curricular Talents",
                icon = Icons.Rounded.Favorite
            ) {
                if (interests.isEmpty() && skilledTags.isEmpty()) {
                    Text(
                        text = if (isBangla) {
                            "এখনো কোনো আগ্রহ বা বিশেষ প্রতিভা ট্যাগ যুক্ত করা হয়নি।"
                        } else {
                            "No interests or talent tags recorded yet."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (skilledTags.isNotEmpty()) {
                            Text(
                                text = if (isBangla) "বিশেষ দক্ষতা / অংশগ্রহণ" else "Skilled / Active",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                skilledTags.forEach { tag ->
                                    TagPill(
                                        text = tag,
                                        container = MaterialTheme.colorScheme.primaryContainer,
                                        content = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        if (interests.isNotEmpty()) {
                            Text(
                                text = if (isBangla) "আগ্রহের ক্ষেত্র" else "Interests",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                interests.forEach { tag ->
                                    TagPill(
                                        text = tag,
                                        container = MaterialTheme.colorScheme.secondaryContainer,
                                        content = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Strengths
        item {
            GuardianSectionCard(
                title = if (isBangla) "দক্ষতা ও সবল দিক" else "Strengths & Strong Areas",
                icon = Icons.Rounded.AutoAwesome
            ) {
                if (strengths.isEmpty()) {
                    Text(
                        text = if (isBangla) {
                            "পরীক্ষা ও শ্রেণিকক্ষের মূল্যায়ন আপডেট হলে সবল বিষয়গুলো এখানে দেখা যাবে।"
                        } else {
                            "Strengths will highlight automatically as term marks and classroom notes are saved."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        strengths.forEach { item ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = SemanticPassGreen,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(16.dp)
                                )
                                Text(
                                    text = item,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }
        }

        // Weaknesses / Focus Needed
        item {
            GuardianSectionCard(
                title = if (isBangla) "দুর্বলতা ও বিশেষ মনোযোগের ক্ষেত্র" else "Weaknesses & Areas Needing Focus",
                icon = Icons.Rounded.WarningAmber
            ) {
                if (weaknesses.isEmpty()) {
                    Text(
                        text = if (isBangla) {
                            "এই মুহূর্তে কোনো বিশেষ দুর্বলতা চিহ্নিত হয়নি — নিয়মিত পড়াশোনা চালিয়ে যান।"
                        } else {
                            "No critical weaknesses flagged right now — keep up steady daily revision."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        weaknesses.forEach { w ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = SemanticWarningAmber,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(16.dp)
                                )
                                Text(
                                    text = w,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }
        }

        // Teacher Improvement Notes
        item {
            GuardianSectionCard(
                title = if (isBangla) "শিক্ষকের উন্নয়নমূলক মন্তব্য" else "Teacher's Improvement Notes",
                icon = Icons.Rounded.EditNote
            ) {
                if (teacherNotes.isEmpty()) {
                    Text(
                        text = if (isBangla) {
                            "শ্রেণি শিক্ষক এখনো আলাদা কোনো মন্তব্য যোগ করেননি।"
                        } else {
                            "No custom teacher notes recorded yet."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        teacherNotes.forEach { note ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = note,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Guardian Home Action Plan
        item {
            GuardianSectionCard(
                title = if (isBangla) "অভিভাবকের করণীয় পরামর্শ (Action Plan)" else "Guardian Home Action Plan",
                icon = Icons.Rounded.HomeWork
            ) {
                if (guardianActions.isEmpty()) {
                    Text(
                        text = if (isBangla) {
                            "প্রতিদিন কমপক্ষে ৩০ মিনিট সন্তানের হাতের লেখা ও পড়াশোনার খোঁজ নিন এবং নিয়মিত বিদ্যালয়ে পাঠান।"
                        } else {
                            "Review homework for 30 minutes daily and ensure regular on-time school attendance."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        guardianActions.forEach { action ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = action.title(isBangla),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = action.detail(isBangla),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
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
private fun TagPill(
    text: String,
    container: Color,
    content: Color
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = container
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = content,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
