package com.example.ui.commandcenter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassLevels
import com.example.data.model.CommandWidgetType
import com.example.data.model.CommandWindowSlotConfig
import com.example.data.model.CustomWindowDefinition
import com.example.data.model.CustomWindowViewMode
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommandCenterCustomizerDialog(
    initialSlotIndex: Int,
    currentSlots: List<CommandWindowSlotConfig>,
    customWindows: List<CustomWindowDefinition>,
    isBangla: Boolean,
    onAssignWidget: (slotIndex: Int, widgetType: CommandWidgetType) -> Unit,
    onAssignCustomWindow: (slotIndex: Int, customId: String) -> Unit,
    onCreateCustomWindow: (assignToSlot: Int, def: CustomWindowDefinition) -> Unit,
    onDeleteCustomWindow: (customId: String) -> Unit,
    onDismiss: () -> Unit
) {
    var targetSlot by remember(initialSlotIndex) { mutableStateOf(initialSlotIndex.coerceIn(0, 4)) }
    var showCreateForm by remember { mutableStateOf(false) }

    // Custom window builder form state
    var title by remember { mutableStateOf("") }
    var filterClass by remember { mutableStateOf("") }
    var filterSubject by remember { mutableStateOf("") }
    var minMarks by remember { mutableStateOf("0") }
    var maxMarks by remember { mutableStateOf("100") }
    var minAtt by remember { mutableStateOf("0") }
    var maxAtt by remember { mutableStateOf("100") }
    var bloodGroup by remember { mutableStateOf("") }
    var stipendOnly by remember { mutableStateOf(false) }
    var interestKw by remember { mutableStateOf("") }
    var viewMode by remember { mutableStateOf(CustomWindowViewMode.LIST) }

    val bloodOptions = listOf("", "A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-")
    val activeSlotCfg = currentSlots.getOrNull(targetSlot)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Widgets, contentDescription = null) },
        title = {
            Text(
                text = if (isBangla) "উইজেট লাইব্রেরি ও কাস্টম উইন্ডো" else "Widget Library & Customizer",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isBangla) "টার্গেট উইন্ডো নির্বাচন করুন:" else "Target Window Slot:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (0..4).forEach { idx ->
                        FilterChip(
                            selected = targetSlot == idx,
                            onClick = { targetSlot = idx },
                            label = { Text(if (isBangla) "উইন্ডো ${idx + 1}" else "Slot ${idx + 1}") },
                            modifier = Modifier.testTag("cmd_customizer_slot_$idx")
                        )
                    }
                }

                // Toggle to create custom filter window
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBangla) "বিল্ট-ইন ১২টি উইজেট" else "12 Built-In Widgets",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = { showCreateForm = !showCreateForm },
                        modifier = Modifier.testTag("cmd_customizer_new_custom_toggle")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBangla) "+ নতুন কাস্টম উইন্ডো" else "+ New Custom Window")
                    }
                }

                if (showCreateForm) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isBangla) "কাস্টম ফিল্টার উইন্ডো তৈরি করুন" else "Create Custom Filter Window",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text(if (isBangla) "উইন্ডোর শিরোনাম *" else "Window Title *") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("cmd_custom_title_input")
                            )
                            Text(if (isBangla) "শ্রেণি:" else "Class:", style = MaterialTheme.typography.labelSmall)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = filterClass.isBlank(),
                                    onClick = { filterClass = "" },
                                    label = { Text(if (isBangla) "সব" else "All") }
                                )
                                ClassLevels.ALL.forEach { cls ->
                                    FilterChip(
                                        selected = filterClass == cls,
                                        onClick = { filterClass = cls },
                                        label = { Text(ClassLevels.localized(cls, isBangla)) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = filterSubject,
                                onValueChange = { filterSubject = it },
                                label = { Text(if (isBangla) "বিষয় (ঐচ্ছিক, যেমন: গণিত)" else "Subject (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = minMarks,
                                    onValueChange = { minMarks = it.filter(Char::isDigit).take(3) },
                                    label = { Text(if (isBangla) "নম্বর সর্বনিম্ন %" else "Min Marks %") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = maxMarks,
                                    onValueChange = { maxMarks = it.filter(Char::isDigit).take(3) },
                                    label = { Text(if (isBangla) "সর্বোচ্চ %" else "Max Marks %") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = minAtt,
                                    onValueChange = { minAtt = it.filter(Char::isDigit).take(3) },
                                    label = { Text(if (isBangla) "উপস্থিতি সর্বনিম্ন %" else "Min Att %") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = maxAtt,
                                    onValueChange = { maxAtt = it.filter(Char::isDigit).take(3) },
                                    label = { Text(if (isBangla) "সর্বোচ্চ %" else "Max Att %") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Text(if (isBangla) "রক্তের গ্রুপ:" else "Blood Group:", style = MaterialTheme.typography.labelSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                bloodOptions.forEach { bg ->
                                    FilterChip(
                                        selected = bloodGroup == bg,
                                        onClick = { bloodGroup = bg },
                                        label = { Text(bg.ifBlank { if (isBangla) "যেকোনো" else "Any" }) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(if (isBangla) "শুধু উপবৃত্তি তথ্যযুক্ত" else "Stipend (MFS) only", style = MaterialTheme.typography.labelMedium)
                                Switch(checked = stipendOnly, onCheckedChange = { stipendOnly = it })
                            }
                            OutlinedTextField(
                                value = interestKw,
                                onValueChange = { interestKw = it },
                                label = { Text(if (isBangla) "আগ্রহ/সহশিক্ষা/দুর্বলতা কীওয়ার্ড" else "Interest / tag keyword") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = viewMode == CustomWindowViewMode.LIST,
                                    onClick = { viewMode = CustomWindowViewMode.LIST },
                                    label = { Text(if (isBangla) "তালিকা ভিউ" else "List View") }
                                )
                                FilterChip(
                                    selected = viewMode == CustomWindowViewMode.BAR_CHART,
                                    onClick = { viewMode = CustomWindowViewMode.BAR_CHART },
                                    label = { Text(if (isBangla) "বার চার্ট" else "Bar Chart") }
                                )
                            }
                            Button(
                                enabled = title.isNotBlank(),
                                onClick = {
                                    val def = CustomWindowDefinition(
                                        id = "cw_${UUID.randomUUID().toString().take(8)}",
                                        title = title.trim(),
                                        filterClass = filterClass,
                                        filterSubject = filterSubject.trim(),
                                        minMarksPct = (minMarks.toIntOrNull() ?: 0).coerceIn(0, 100),
                                        maxMarksPct = (maxMarks.toIntOrNull() ?: 100).coerceIn(0, 100),
                                        minAttendancePct = (minAtt.toIntOrNull() ?: 0).coerceIn(0, 100),
                                        maxAttendancePct = (maxAtt.toIntOrNull() ?: 100).coerceIn(0, 100),
                                        bloodGroupFilter = bloodGroup,
                                        stipendOnly = stipendOnly,
                                        interestKeyword = interestKw.trim(),
                                        viewMode = viewMode
                                    )
                                    onCreateCustomWindow(targetSlot, def)
                                    title = ""
                                    showCreateForm = false
                                },
                                modifier = Modifier.fillMaxWidth().testTag("cmd_custom_save_button")
                            ) {
                                Text(if (isBangla) "সংরক্ষণ ও উইন্ডো ${targetSlot + 1}-এ সেট করুন" else "Save & Place in Slot ${targetSlot + 1}")
                            }
                        }
                    }
                    HorizontalDivider()
                }

                // Saved custom windows section
                if (customWindows.isNotEmpty()) {
                    Text(
                        text = if (isBangla) "সংরক্ষিত কাস্টম উইন্ডো (${customWindows.size})" else "Saved Custom Windows (${customWindows.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    customWindows.forEach { cw ->
                        val isAssigned = activeSlotCfg?.customWindowId == cw.id
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isAssigned) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, if (isAssigned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { onAssignCustomWindow(targetSlot, cw.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cw.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${cw.filterClass.ifBlank { if (isBangla) "সকল শ্রেণি" else "All" }} • ${cw.minMarksPct}-${cw.maxMarksPct}% • ${cw.viewMode.name}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isAssigned) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteCustomWindow(cw.id) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = if (isBangla) "মুছুন" else "Delete",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                }

                // 12 Built-in widgets list
                CommandWidgetType.entries.forEach { w ->
                    val isAssigned = activeSlotCfg != null && !activeSlotCfg.isCustom && activeSlotCfg.widgetType == w
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isAssigned) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            width = if (isAssigned) 1.5.dp else 1.dp,
                            color = if (isAssigned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { onAssignWidget(targetSlot, w) }
                            .testTag("cmd_pick_widget_${w.key}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(w.title(isBangla), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(w.subtitle(isBangla), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (isAssigned) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBangla) "বন্ধ করুন" else "Done")
            }
        }
    )
}
