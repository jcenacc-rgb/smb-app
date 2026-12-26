package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassLevels
import com.example.data.model.CoCurricularCatalog
import com.example.data.model.CustomFieldDef
import com.example.data.model.ExamWeaknessCondition
import com.example.data.model.GroupCoachingSummary
import com.example.data.model.IncompleteFieldType
import com.example.data.model.StudentCoachingAnalytics
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.data.model.WeaknessFinderCategory
import com.example.data.model.WeaknessFinderQuery
import com.example.data.model.WeaknessMatchItem
import com.example.export.ReportExporter
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SemanticIronGold
import com.example.ui.theme.SemanticOnPassGreenContainer
import com.example.ui.theme.SemanticPassGreen
import com.example.ui.theme.SemanticPassGreenContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeaknessFinderSection(
    allStudents: List<StudentRecord>,
    groupSummary: GroupCoachingSummary,
    subjects: List<SubjectDefinition>,
    customFields: List<CustomFieldDef>,
    isWide: Boolean,
    onOpenStudentProfile: (StudentRecord) -> Unit,
    onExportMatchedStudents: (List<StudentRecord>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isBangla = LocalAppLanguage.current == AppLanguage.BN

    val allFieldPairs = remember(subjects) {
        subjects.flatMap { sub ->
            sub.fields.map { f -> Triple("${sub.id}__${f.fieldId}", sub, f.label) }
        }
    }

    var query by remember {
        mutableStateOf(
            WeaknessFinderQuery(
                subjectFieldPairKey = allFieldPairs.firstOrNull()?.first
            )
        )
    }

    val distinctSubjectNames = remember(subjects, groupSummary.subjectBottlenecks, query.classScope) {
        val scopedSubs = if (query.classScope == null) subjects else subjects.filter { it.appliesToClass(query.classScope!!) }
        (scopedSubs.map { it.name.trim() } + groupSummary.subjectBottlenecks.map { it.subjectName.trim() })
            .filter { it.isNotBlank() }
            .distinct()
    }

    val scopedFieldPairs = remember(allFieldPairs, query.classScope) {
        if (query.classScope == null) allFieldPairs
        else allFieldPairs.filter { it.second.appliesToClass(query.classScope!!) }
    }

    val effectiveQuery = remember(query, scopedFieldPairs) {
        if (query.category == WeaknessFinderCategory.SUBJECT_FIELD &&
            (query.subjectFieldPairKey == null || scopedFieldPairs.none { it.first == query.subjectFieldPairKey })
        ) {
            query.copy(subjectFieldPairKey = scopedFieldPairs.firstOrNull()?.first)
        } else {
            query
        }
    }

    val matches by produceState(
        initialValue = emptyList<WeaknessMatchItem>(),
        effectiveQuery,
        allStudents,
        groupSummary,
        subjects,
        customFields,
        isBangla
    ) {
        value = withContext(Dispatchers.Default) {
            StudentCoachingAnalytics.queryWeakOrTargetStudents(
                query = effectiveQuery,
                allStudents = allStudents,
                groupSummary = groupSummary,
                subjects = subjects,
                customFields = customFields,
                isBangla = isBangla
            )
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Filter Builder Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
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
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBangla) "দুর্বলতা ও বিশেষ শিক্ষার্থী খুঁজুন" else "School & Class Weakness / Talent Finder",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isBangla) {
                                "পুরো স্কুল বা নির্দিষ্ট ক্লাসে বিষয়, উপস্থিতি, দক্ষতা বা প্রতিভা অনুযায়ী তালিকা পান"
                            } else {
                                "Filter across the whole school or any class by exam, attendance, skill fields, or talents"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 1. Class Scope
                Text(
                    text = if (isBangla) "১. পরিধি (স্কুল / শ্রেণি):" else "1. Scope (School / Class):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = query.classScope == null,
                        onClick = { query = query.copy(classScope = null) },
                        label = { Text(if (isBangla) "পুরো স্কুল (${allStudents.size})" else "Whole School (${allStudents.size})") },
                        modifier = Modifier.testTag("finder_scope_all")
                    )
                    ClassLevels.ALL.forEach { cls ->
                        val count = allStudents.count { it.classLevel == cls }
                        FilterChip(
                            selected = query.classScope == cls,
                            onClick = { query = query.copy(classScope = cls) },
                            label = { Text("${ClassLevels.shortLabel(cls)} ($count)") },
                            modifier = Modifier.testTag("finder_scope_${cls.lowercase().replace(" ", "_")}")
                        )
                    }
                }

                // 2. Category
                Text(
                    text = if (isBangla) "২. কোন ধরনের তথ্য খুঁজছেন:" else "2. Finder Category:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WeaknessFinderCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = query.category == cat,
                            onClick = { query = query.copy(category = cat) },
                            label = { Text(cat.label(isBangla)) },
                            modifier = Modifier.testTag("finder_cat_${cat.name.lowercase()}")
                        )
                    }
                }

                HorizontalDivider()

                // 3. Category-Specific Sub-Filters
                when (query.category) {
                    WeaknessFinderCategory.EXAM_SUBJECT -> {
                        Text(
                            text = if (isBangla) "বিষয় নির্বাচন করুন:" else "Filter by Subject:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = query.subjectNameFilter == null,
                                onClick = { query = query.copy(subjectNameFilter = null) },
                                label = { Text(if (isBangla) "সব বিষয়" else "All Subjects") }
                            )
                            distinctSubjectNames.forEach { subName ->
                                FilterChip(
                                    selected = query.subjectNameFilter == subName,
                                    onClick = { query = query.copy(subjectNameFilter = subName) },
                                    label = { Text(subName) }
                                )
                            }
                        }

                        Text(
                            text = if (isBangla) "শর্ত:" else "Condition:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ExamWeaknessCondition.entries.forEach { cond ->
                                FilterChip(
                                    selected = query.examCondition == cond,
                                    onClick = { query = query.copy(examCondition = cond) },
                                    label = { Text(cond.label(isBangla)) },
                                    modifier = Modifier.testTag("finder_cond_${cond.name.lowercase()}")
                                )
                            }
                        }
                    }

                    WeaknessFinderCategory.ATTENDANCE -> {
                        Text(
                            text = if (isBangla) "উপস্থিতি সীমা:" else "Attendance Cutoff:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(75, 60, 50).forEach { threshold ->
                                FilterChip(
                                    selected = query.attendanceThresholdPct == threshold,
                                    onClick = { query = query.copy(attendanceThresholdPct = threshold) },
                                    label = { Text("< $threshold%") },
                                    modifier = Modifier.testTag("finder_att_$threshold")
                                )
                            }
                        }
                    }

                    WeaknessFinderCategory.SUBJECT_FIELD -> {
                        Text(
                            text = if (isBangla) "বিষয়ের ফিল্ড বেছে নিন (দুর্বল / ফাঁকা):" else "Select Subject Skill Field:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (scopedFieldPairs.isEmpty()) {
                            Text(
                                text = if (isBangla) "কোনো বিষয়ভিত্তিক ফিল্ড যুক্ত করা নেই।" else "No subject custom fields configured yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                scopedFieldPairs.forEach { (pairKey, sub, fieldLabel) ->
                                    FilterChip(
                                        selected = effectiveQuery.subjectFieldPairKey == pairKey,
                                        onClick = { query = query.copy(subjectFieldPairKey = pairKey) },
                                        label = { Text("${sub.name}: $fieldLabel") }
                                    )
                                }
                            }
                        }
                    }

                    WeaknessFinderCategory.INCOMPLETE_DATA -> {
                        Text(
                            text = if (isBangla) "তথ্যের ঘাটতি:" else "Missing Field:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IncompleteFieldType.entries.forEach { inc ->
                                FilterChip(
                                    selected = query.incompleteType == inc,
                                    onClick = { query = query.copy(incompleteType = inc) },
                                    label = { Text(if (isBangla) inc.labelBn else inc.labelEn) }
                                )
                            }
                        }
                    }

                    WeaknessFinderCategory.CO_CURRICULAR_TALENT -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isBangla) "সহশিক্ষা প্রতিভা:" else "Filter by Talent:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            FilterChip(
                                selected = query.skilledOnlyForTalent,
                                onClick = { query = query.copy(skilledOnlyForTalent = !query.skilledOnlyForTalent) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLeadingIconColor = SemanticIronGold
                                ),
                                label = { Text(if (isBangla) "শুধু পারদর্শী ★" else "Skilled ★ Only") }
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = query.talentId == null,
                                onClick = { query = query.copy(talentId = null) },
                                label = { Text(if (isBangla) "যেকোনো প্রতিভা" else "Any Talent") }
                            )
                            CoCurricularCatalog.PRESETS.forEach { preset ->
                                FilterChip(
                                    selected = query.talentId == preset.id,
                                    onClick = { query = query.copy(talentId = preset.id) },
                                    label = { Text(preset.localizedLabel(isBangla)) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Results Header & Actions
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isBangla) {
                                "ফলাফল: ${matches.size} জন শিক্ষার্থী"
                            } else {
                                "Matched: ${matches.size} Student(s)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (matches.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val scopeLabel = query.classScope ?: (if (isBangla) "পুরো স্কুল" else "Whole School")
                                    val shareText = buildString {
                                        appendLine("${query.category.label(isBangla)} — $scopeLabel (${matches.size})")
                                        appendLine("────────────────────────")
                                        matches.take(50).forEachIndexed { idx, m ->
                                            val desc = if (isBangla) m.detailBn else m.detailEn
                                            appendLine("${idx + 1}. ${m.student.primaryName()} (${ClassLevels.shortLabel(m.student.classLevel)}, Roll ${m.student.rollNumber}) • ${m.headlineMetric} — $desc")
                                        }
                                    }
                                    ReportExporter.sharePlainText(
                                        context = context,
                                        text = shareText,
                                        chooserTitle = if (isBangla) "তালিকা শেয়ার করুন" else "Share Filtered List"
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(38.dp).testTag("finder_share_text_btn")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBangla) "শেয়ার" else "Share", style = MaterialTheme.typography.labelSmall)
                            }
                            Button(
                                onClick = { onExportMatchedStudents(matches.map { it.student }) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(38.dp).testTag("finder_export_btn")
                            ) {
                                Icon(Icons.Rounded.TableView, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBangla) "এক্সপোর্ট" else "Export", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                if (matches.isEmpty()) {
                    Surface(
                        color = SemanticPassGreenContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = SemanticPassGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (isBangla) {
                                    "এই শর্তে কোনো শিক্ষার্থী পাওয়া যায়নি। অন্য শর্ত বা শ্রেণি নির্বাচন করে দেখুন।"
                                } else {
                                    "No students matched this filter. Try another condition or scope."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SemanticOnPassGreenContainer
                            )
                        }
                    }
                } else if (isWide) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        matches.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { item ->
                                    WeaknessMatchCard(
                                        item = item,
                                        isBangla = isBangla,
                                        onClick = { onOpenStudentProfile(item.student) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        matches.forEach { item ->
                            WeaknessMatchCard(
                                item = item,
                                isBangla = isBangla,
                                onClick = { onOpenStudentProfile(item.student) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeaknessMatchCard(
    item: WeaknessMatchItem,
    isBangla: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("finder_match_${item.student.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.student.primaryName(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    FormTierBadge(tier = item.badgeTier, isBangla = isBangla)
                }
                Text(
                    text = "${item.student.classLevel} • ${if (isBangla) "রোল" else "Roll"} ${item.student.rollNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (isBangla) item.detailBn else item.detailEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = item.headlineMetric,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}
