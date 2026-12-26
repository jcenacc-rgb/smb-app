package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceCodes
import com.example.data.model.AttendanceLog
import com.example.data.model.ClassLevels
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamResultCalculator
import com.example.data.model.ExamTermConfig
import com.example.data.model.HolidayCalendarEvaluator
import com.example.data.model.LeaveTypes
import com.example.data.model.MessagingPlatforms
import com.example.data.model.ParentNotice
import com.example.data.model.ProxyAllocationHelper
import com.example.data.model.RoutinePeriodSlot
import com.example.data.model.SchoolChatMessage
import com.example.data.model.SchoolRoutineDoc
import com.example.data.model.SchoolTeacherMember
import com.example.data.model.SchoolWorkspace
import com.example.data.model.SmartRoutineDefaults
import com.example.data.model.StudentRecord
import com.example.data.model.SubjectDefinition
import com.example.data.model.TeacherApprovalStatuses
import com.example.data.model.TeacherLeaveProxyRecord
import com.example.data.model.TeacherProfile
import com.example.export.ReportExporter
import com.example.messaging.GroupedParentTarget
import com.example.messaging.ParentMessagingHelper
import com.example.ui.components.BlinkingNoticeBoardCard
import com.example.ui.components.isNoticeMarkedRead
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.UiState
import com.example.util.LocalFileStore
import com.example.util.LocalPhotoStore
import com.example.util.LocalSchoolFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class ConnectSubTab(val labelBn: String, val labelEn: String) {
    TEACHERS_CHAT("শিক্ষক চ্যাট", "Chat"),
    MESSAGE_PARENTS("নোটিশ ও বার্তা", "Notices"),
    LEAVE_PROXY("শিক্ষক ছুটি ও প্রক্সি", "Leave & Proxy")
}

private enum class ParentAudience(val code: String, val labelEn: String, val labelBn: String) {
    ALL_SCHOOL("ALL_SCHOOL", "Whole School", "পুরো বিদ্যালয়"),
    TEACHERS_ONLY("TEACHERS_ONLY", "Teachers Only", "শুধুমাত্র শিক্ষক"),
    CLASS("CLASS", "Specific Class", "নির্দিষ্ট শ্রেণি"),
    INDIVIDUAL("INDIVIDUAL", "Specific Student", "নির্দিষ্ট শিক্ষার্থী"),
    SELECTED_STUDENTS("SELECTED_STUDENTS", "Selected Students", "নির্বাচিত শিক্ষার্থী"),
    FAILED_STUDENTS("FAILED_STUDENTS", "Failed Students", "ফেল শিক্ষার্থী"),
    ABSENT_IRREGULAR("ABSENT_IRREGULAR", "Absent / Irregular", "অনুপস্থিত / অনিয়মিত")
}

private val CHAT_TAGS = listOf(
    "General",
    "Class Routine",
    "Exam / Marks",
    "Stipend / Govt",
    "Urgent"
)

@Composable
fun ConnectScreen(
    schoolId: String,
    deviceId: String,
    teacherName: String,
    schoolWorkspace: SchoolWorkspace?,
    allStudents: List<StudentRecord>,
    examConfigs: List<ExamTermConfig> = ExamDefaults.defaultThreeExams(),
    subjects: List<SubjectDefinition> = emptyList(),
    attendanceLogs: List<AttendanceLog> = emptyList(),
    selectedYear: Int = 2026,
    messagesState: UiState<List<SchoolChatMessage>>,
    parentNoticesState: UiState<List<ParentNotice>>,
    isSaving: Boolean,
    onSendChatMessage: (tag: String, text: String, onSuccess: () -> Unit) -> Unit,
    onEditChatMessage: (messageId: String, newText: String, newTag: String, onSuccess: () -> Unit) -> Unit,
    onDeleteChatMessage: (messageId: String) -> Unit,
    onSaveParentNotice: (ParentNotice, onSuccess: () -> Unit) -> Unit,
    onDeleteParentNotice: (ParentNotice) -> Unit,
    isAdmin: Boolean = true,
    readNoticeIds: Set<String> = emptySet(),
    onMarkNoticeRead: (String) -> Unit = {},
    routines: List<SchoolRoutineDoc> = emptyList(),
    teacherLeaves: List<TeacherLeaveProxyRecord> = emptyList(),
    onSaveTeacherLeaveProxy: (TeacherLeaveProxyRecord, () -> Unit) -> Unit = { _, done -> done() },
    onDeleteTeacherLeaveProxy: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isBangla = LocalAppStrings.current.language == AppLanguage.BN
    var subTab by remember { mutableStateOf(ConnectSubTab.MESSAGE_PARENTS) }
    val teacherProfile = remember(schoolWorkspace, teacherName) {
        schoolWorkspace?.toTeacherProfileView(teacherName)
    }

    Column(modifier = modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            ConnectSubTab.entries.forEachIndexed { index, tab ->
                SegmentedButton(
                    selected = subTab == tab,
                    onClick = { subTab = tab },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = ConnectSubTab.entries.size
                    ),
                    icon = {
                        Icon(
                            imageVector = when (tab) {
                                ConnectSubTab.TEACHERS_CHAT -> Icons.Rounded.Forum
                                ConnectSubTab.MESSAGE_PARENTS -> Icons.Rounded.Campaign
                                ConnectSubTab.LEAVE_PROXY -> Icons.Rounded.EventBusy
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("connect_tab_${tab.name.lowercase()}")
                ) {
                    Text(
                        text = if (isBangla) tab.labelBn else tab.labelEn,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        when (subTab) {
            ConnectSubTab.TEACHERS_CHAT -> TeachersChatRoomContent(
                schoolId = schoolId,
                deviceId = deviceId,
                schoolWorkspace = schoolWorkspace,
                roomMessagesState = messagesState,
                onSendChatMessage = onSendChatMessage,
                onEditChatMessage = onEditChatMessage,
                onDeleteChatMessage = onDeleteChatMessage,
                modifier = Modifier.weight(1f)
            )

            ConnectSubTab.MESSAGE_PARENTS -> MessageParentsContent(
                schoolId = schoolId,
                isAdmin = isAdmin,
                teacherProfile = teacherProfile,
                teachersCount = (schoolWorkspace?.teachers?.size ?: 1).coerceAtLeast(1),
                allStudents = allStudents,
                examConfigs = examConfigs,
                attendanceLogs = attendanceLogs,
                parentNoticesState = parentNoticesState,
                readNoticeIds = readNoticeIds,
                onMarkNoticeRead = onMarkNoticeRead,
                isSaving = isSaving,
                onSaveParentNotice = onSaveParentNotice,
                onDeleteParentNotice = onDeleteParentNotice,
                modifier = Modifier.weight(1f)
            )

            ConnectSubTab.LEAVE_PROXY -> LeaveAndProxyContent(
                schoolId = schoolId,
                isAdmin = isAdmin,
                isBangla = isBangla,
                teachers = schoolWorkspace?.teachers.orEmpty(),
                routines = routines,
                teacherLeaves = teacherLeaves,
                isSaving = isSaving,
                onSaveTeacherLeaveProxy = onSaveTeacherLeaveProxy,
                onDeleteTeacherLeaveProxy = onDeleteTeacherLeaveProxy,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TeachersChatRoomContent(
    schoolId: String,
    deviceId: String,
    schoolWorkspace: SchoolWorkspace?,
    roomMessagesState: UiState<List<SchoolChatMessage>>,
    onSendChatMessage: (tag: String, text: String, onSuccess: () -> Unit) -> Unit,
    onEditChatMessage: (messageId: String, newText: String, newTag: String, onSuccess: () -> Unit) -> Unit,
    onDeleteChatMessage: (messageId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var messageText by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf(CHAT_TAGS.first()) }
    var editingMessage by remember { mutableStateOf<SchoolChatMessage?>(null) }

    val schoolName = schoolWorkspace?.schoolName?.ifBlank { "My School" } ?: "My School"
    val teacherCount = schoolWorkspace?.teachers?.size ?: 1
    val liveMessages = (roomMessagesState as? UiState.Success)?.data.orEmpty()
    val mergedMessages = remember(liveMessages, schoolWorkspace?.recentMessages, schoolId) {
        val liveIds = liveMessages.map { it.id }.toSet()
        val fallbackFromRecent = schoolWorkspace?.recentMessages.orEmpty()
            .filter { it.id !in liveIds }
            .map { entry ->
                SchoolChatMessage(
                    id = entry.id,
                    roomId = schoolId,
                    schoolId = schoolId,
                    senderUid = entry.senderUid,
                    senderName = entry.senderName,
                    tag = entry.tag,
                    text = entry.text,
                    editedFlag = false
                )
            }
        (fallbackFromRecent + liveMessages)
    }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 1.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = schoolName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "School ID: $schoolId • $teacherCount teacher(s) connected",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(schoolId))
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Join $schoolName in My School app using Unique School ID: $schoolId"
                            )
                        }
                        context.startActivity(Intent.createChooser(share, "Share Unique School ID"))
                    }
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share Unique School ID")
                }
            }
        }

        when (roomMessagesState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is UiState.Error -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(roomMessagesState.message, color = MaterialTheme.colorScheme.error)
                }
            }

            is UiState.Success -> {
                if (mergedMessages.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                Icons.Rounded.Forum,
                                contentDescription = null,
                                modifier = Modifier.size(40.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "No messages in School $schoolId yet",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "All teachers who enter Unique School ID '$schoolId' can message here together in real time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(mergedMessages, key = { idx, msg -> "msg_${idx}_${msg.id}" }) { _, msg ->
                            val isMine = msg.senderUid == deviceId
                            ChatMessageBubble(
                                message = msg,
                                isMine = isMine,
                                onEdit = { editingMessage = msg },
                                onDelete = { onDeleteChatMessage(msg.id) }
                            )
                        }
                    }
                }
            }
        }

        Surface(
            tonalElevation = 4.dp,
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CHAT_TAGS.forEach { tag ->
                        FilterChip(
                            selected = selectedTag == tag,
                            onClick = { selectedTag = tag },
                            label = { Text(tag) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = messageText,
                        onValueChange = { messageText = it },
                        placeholder = { Text("Message all teachers in school…") },
                        maxLines = 3,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    Button(
                        onClick = {
                            val trimmed = messageText.trim()
                            if (trimmed.isNotEmpty()) {
                                onSendChatMessage(selectedTag, trimmed) {
                                    messageText = ""
                                }
                            }
                        },
                        enabled = messageText.isNotBlank(),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("send_chat_message_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                    }
                }
            }
        }
    }

    val toEdit = editingMessage
    if (toEdit != null) {
        var editBody by remember(toEdit.id) { mutableStateOf(toEdit.text) }
        var editTag by remember(toEdit.id) { mutableStateOf(toEdit.tag.ifBlank { "General" }) }
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("Edit Message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CHAT_TAGS.forEach { tag ->
                            FilterChip(
                                selected = editTag == tag,
                                onClick = { editTag = tag },
                                label = { Text(tag) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = editBody,
                        onValueChange = { editBody = it },
                        label = { Text("Message") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editBody.isNotBlank()) {
                            onEditChatMessage(toEdit.id, editBody, editTag) {
                                editingMessage = null
                            }
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ChatMessageBubble(
    message: SchoolChatMessage,
    isMine: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val timeText = remember(message.createdAt) {
        val date = message.createdAt?.toDate()
        if (date != null) SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(date) else "Just now"
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isMine) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (isMine) "${message.senderName} (You)" else message.senderName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (message.tag.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = message.tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (isMine) {
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit message", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Delete message",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = if (message.editedFlag) "$timeText • edited" else timeText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MessageParentsContent(
    schoolId: String,
    isAdmin: Boolean,
    teacherProfile: TeacherProfile?,
    teachersCount: Int,
    allStudents: List<StudentRecord>,
    examConfigs: List<ExamTermConfig>,
    attendanceLogs: List<AttendanceLog>,
    parentNoticesState: UiState<List<ParentNotice>>,
    readNoticeIds: Set<String>,
    onMarkNoticeRead: (String) -> Unit,
    isSaving: Boolean,
    onSaveParentNotice: (ParentNotice, onSuccess: () -> Unit) -> Unit,
    onDeleteParentNotice: (ParentNotice) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val isBangla = strings.language == AppLanguage.BN
    val normalizedExams = remember(examConfigs) { ExamDefaults.ensureThreeExams(examConfigs) }

    var audience by remember { mutableStateOf(ParentAudience.CLASS) }
    var targetClass by remember { mutableStateOf(ClassLevels.ALL[1]) } // "All" or ClassLevels entry
    var studentSearch by remember { mutableStateOf("") }
    var rollSelectionInput by remember { mutableStateOf("") }
    var selectedStudentId by remember { mutableStateOf(allStudents.firstOrNull()?.id ?: "") }
    var selectedStudentIds by remember { mutableStateOf(setOf<String>()) }
    var multiSelectClassFilter by remember { mutableStateOf(ClassLevels.ALL[1]) }
    var manualPhone by remember { mutableStateOf(allStudents.firstOrNull()?.guardianPhone ?: "") }
    var noticeTitle by remember { mutableStateOf("") }
    var noticeBody by remember { mutableStateOf("") }
    var editingNotice by remember { mutableStateOf<ParentNotice?>(null) }

    // Phone-only local file attachments (saved in filesDir, never sent to Firebase/server)
    var localFiles by remember(schoolId) { mutableStateOf(LocalFileStore.listFiles(context, schoolId)) }
    var selectedLocalFileIds by remember(schoolId) { mutableStateOf(setOf<String>()) }
    var attachedMarksheetExamId by remember { mutableStateOf("") }
    var sentParentPhones by remember { mutableStateOf(setOf<String>()) }
    var sentStudentIds by remember { mutableStateOf(setOf<String>()) }
    var isPreparingFiles by remember { mutableStateOf(false) }

    val selectedLocalFiles = remember(localFiles, selectedLocalFileIds) {
        localFiles.filter { it.id in selectedLocalFileIds }
    }
    val attachedMarksheetExam = remember(attachedMarksheetExamId, normalizedExams) {
        normalizedExams.firstOrNull { it.examId == attachedMarksheetExamId }
    }
    val hasAttachments = selectedLocalFiles.isNotEmpty() || attachedMarksheetExam != null

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val imported = withContext(Dispatchers.IO) {
                    LocalFileStore.importFromUri(context, schoolId, uri)
                }
                if (imported != null) {
                    localFiles = LocalFileStore.listFiles(context, schoolId)
                    selectedLocalFileIds = selectedLocalFileIds + imported.id
                    Toast.makeText(
                        context,
                        if (isBangla) "ফাইলটি ফোনে সংরক্ষিত হয়েছে (সার্ভারে ০ KB): ${imported.displayName}"
                        else "Saved on phone only (0 KB on server): ${imported.displayName}",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(
                        context,
                        if (isBangla) "ফাইল সংরক্ষণ করা যায়নি" else "Could not import file",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val matchingStudents = remember(allStudents, studentSearch) {
        val q = studentSearch.trim().lowercase()
        val list = if (q.isBlank()) allStudents else allStudents.filter {
            it.studentNameBn.lowercase().contains(q) ||
                it.studentNameEn.lowercase().contains(q) ||
                it.rollNumber.lowercase().contains(q) ||
                it.guardianPhone.contains(q)
        }
        list.sortedWith(
            compareBy<StudentRecord> { ClassLevels.sortOrder(it.classLevel) }
                .thenBy { it.rollSortKey() }
                .thenBy { it.rollNumber }
        ).take(40)
    }

    val multiSelectPool = remember(allStudents, studentSearch, multiSelectClassFilter) {
        val q = studentSearch.trim().lowercase()
        allStudents.filter { s ->
            val classOk = multiSelectClassFilter == "All" || s.classLevel == multiSelectClassFilter
            val queryOk = q.isBlank() ||
                s.studentNameBn.lowercase().contains(q) ||
                s.studentNameEn.lowercase().contains(q) ||
                s.rollNumber.lowercase().contains(q) ||
                s.guardianPhone.contains(q)
            classOk && queryOk
        }.sortedWith(
            compareBy<StudentRecord> { ClassLevels.sortOrder(it.classLevel) }
                .thenBy { it.rollSortKey() }
                .thenBy { it.rollNumber }
        )
    }

    val selectedStudent = allStudents.firstOrNull { it.id == selectedStudentId } ?: allStudents.firstOrNull()

    val latestAbsentByClass = remember(attendanceLogs) {
        attendanceLogs
            .groupBy { it.classLevel }
            .mapValues { (_, logs) -> logs.maxByOrNull { it.dateKey }?.statuses.orEmpty() }
    }

    val targetedStudents: List<StudentRecord> = remember(
        audience, targetClass, allStudents, selectedStudent, selectedStudentIds, normalizedExams, latestAbsentByClass
    ) {
        val classFiltered = if (targetClass == "All") allStudents else allStudents.filter { it.classLevel == targetClass }
        val raw = when (audience) {
            ParentAudience.INDIVIDUAL -> listOfNotNull(selectedStudent)
            ParentAudience.SELECTED_STUDENTS -> allStudents.filter { it.id in selectedStudentIds }
            ParentAudience.ALL_SCHOOL -> allStudents
            ParentAudience.TEACHERS_ONLY -> emptyList()
            ParentAudience.CLASS -> {
                val chosenClass = if (targetClass == "All") ClassLevels.ALL[1] else targetClass
                allStudents.filter { it.classLevel == chosenClass }
            }
            ParentAudience.FAILED_STUDENTS -> {
                val heldByClass = allStudents.groupBy { it.classLevel }.mapValues { (_, list) ->
                    ExamResultCalculator.computeHeldExamIds(list, normalizedExams)
                }
                classFiltered.filter { stu ->
                    val clsHeld = heldByClass[stu.classLevel] ?: ExamResultCalculator.inferStudentHeldExamIds(stu, normalizedExams)
                    ExamResultCalculator.countTotalFailuresAcrossAllExams(stu, normalizedExams, clsHeld) > 0
                }
            }
            ParentAudience.ABSENT_IRREGULAR -> classFiltered.filter { stu ->
                val latestStatuses = latestAbsentByClass[stu.classLevel].orEmpty()
                val absentInLatestLog = latestStatuses[stu.id] == AttendanceCodes.ABSENT
                val lowAttendance = stu.totalSchoolDays > 0 && stu.attendancePercentage() < 75
                val absentInExam = stu.examResults.values.any { StudentRecord.isAbsentMark(it) }
                absentInLatestLog || lowAttendance || absentInExam
            }
        }
        raw.sortedWith(
            compareBy<StudentRecord> { ClassLevels.sortOrder(it.classLevel) }
                .thenBy { it.rollSortKey() }
                .thenBy { it.rollNumber }
                .thenBy { it.primaryName().lowercase() }
        )
    }

    val groupedParentTargets: List<GroupedParentTarget> = remember(
        audience, targetedStudents, manualPhone, selectedStudent
    ) {
        if (audience == ParentAudience.TEACHERS_ONLY) {
            emptyList()
        } else {
            val base = ParentMessagingHelper.buildGroupedParentTargets(targetedStudents)
            if (audience == ParentAudience.INDIVIDUAL && manualPhone.isNotBlank() &&
                base.none { it.displayPhone == manualPhone.trim() }
            ) {
                listOf(
                    GroupedParentTarget(
                        normalizedPhone = ParentMessagingHelper.normalizeBdPhoneForWhatsApp(manualPhone).ifBlank { manualPhone.trim() },
                        displayPhone = manualPhone.trim(),
                        students = listOfNotNull(selectedStudent)
                    )
                )
            } else {
                base
            }
        }
    }

    val siblingCountByNormPhone = remember(targetedStudents) {
        targetedStudents
            .filter { it.guardianPhone.isNotBlank() }
            .groupBy { ParentMessagingHelper.normalizeBdPhoneForWhatsApp(it.guardianPhone).ifBlank { it.guardianPhone.trim() } }
            .mapValues { it.value.size }
    }

    val recipientPhones = remember(groupedParentTargets) {
        groupedParentTargets.map { it.displayPhone }.filter { it.isNotBlank() }
    }

    val targetLabel = when (audience) {
        ParentAudience.INDIVIDUAL -> selectedStudent?.let { "${it.primaryName()} (${it.classLevel}, Roll ${it.rollNumber})" }
            ?: "Specific Student"
        ParentAudience.SELECTED_STUDENTS -> "Selected Students (${targetedStudents.size} students)"
        ParentAudience.ALL_SCHOOL -> "Whole School (${allStudents.size} students)"
        ParentAudience.TEACHERS_ONLY -> if (isBangla) "শুধুমাত্র শিক্ষক ও অ্যাডমিন" else "Teachers & Admin Only"
        ParentAudience.CLASS -> {
            val chosenClass = if (targetClass == "All") ClassLevels.ALL[1] else targetClass
            "$chosenClass (${targetedStudents.size} students)"
        }
        ParentAudience.FAILED_STUDENTS -> "Failed Students (${targetedStudents.size} students)"
        ParentAudience.ABSENT_IRREGULAR -> "Absent / Irregular Students (${targetedStudents.size} students)"
    }

    val closingSig = strings.parentClosingSignature
    val greeting = strings.parentGreeting
    val formattedPreview = remember(greeting, noticeTitle, noticeBody, closingSig, audience, selectedStudent, isBangla) {
        if (audience == ParentAudience.TEACHERS_ONLY) {
            buildString {
                if (noticeTitle.isNotBlank()) appendLine(noticeTitle.trim())
                append(noticeBody.trim().ifBlank { if (isBangla) "শিক্ষকদের জন্য জরুরি নোটিশ..." else "Important notice for teachers..." })
            }
        } else {
            val fullBody = buildString {
                if (noticeTitle.isNotBlank()) appendLine("*${noticeTitle.trim()}*")
                append(noticeBody.trim())
            }
            ParentMessagingHelper.formatFormalParentMessage(
                greeting = greeting,
                body = fullBody.ifBlank { if (isBangla) "আপনার সন্তানের বিদ্যালয় সংক্রান্ত গুরুত্বপূর্ণ বার্তা..." else "Important update regarding your child at school..." },
                closingSignature = closingSig,
                studentsForParent = if (audience == ParentAudience.INDIVIDUAL) listOfNotNull(selectedStudent) else emptyList(),
                isBangla = isBangla
            )
        }
    }

    fun buildMessageForStudents(studentsForParent: List<StudentRecord>, defaultAttachmentFallback: String = ""): String {
        val rawBody = noticeBody.trim().ifBlank { defaultAttachmentFallback }
        if (audience == ParentAudience.TEACHERS_ONLY) {
            return buildString {
                if (noticeTitle.isNotBlank()) appendLine(noticeTitle.trim())
                append(rawBody)
            }.trim()
        }
        val fullBody = buildString {
            if (noticeTitle.isNotBlank()) appendLine("*${noticeTitle.trim()}*")
            append(rawBody)
        }
        return ParentMessagingHelper.formatFormalParentMessage(
            greeting = greeting,
            body = fullBody,
            closingSignature = closingSig,
            studentsForParent = studentsForParent,
            isBangla = isBangla
        )
    }

    var lastInAppPublishKey by remember(schoolId) { mutableStateOf("") }
    var lastInAppPublishAtMs by remember(schoolId) { mutableStateOf(0L) }

    fun publishInAppNotice(onPublished: () -> Unit = {}) {
        val cleanBody = noticeBody.trim().take(1500)
        if (cleanBody.isBlank()) return

        val effectiveAudience = audience.code
        val resolvedTargetClass = when (audience) {
            ParentAudience.CLASS -> if (targetClass == "All") ClassLevels.ALL[1] else targetClass
            ParentAudience.INDIVIDUAL -> selectedStudent?.classLevel.orEmpty()
            ParentAudience.FAILED_STUDENTS, ParentAudience.ABSENT_IRREGULAR -> if (targetClass == "All") "" else targetClass
            else -> ""
        }
        val resolvedStudentId = if (audience == ParentAudience.INDIVIDUAL) selectedStudent?.id.orEmpty() else ""
        val resolvedGuardianPhone = if (audience == ParentAudience.INDIVIDUAL) {
            ParentNotice.normalizePhoneDigits(manualPhone.ifBlank { selectedStudent?.guardianPhone.orEmpty() })
        } else ""
        val resolvedStudentIds = when (audience) {
            ParentAudience.INDIVIDUAL -> listOfNotNull(selectedStudent?.id?.takeIf { it.isNotBlank() })
            ParentAudience.SELECTED_STUDENTS, ParentAudience.FAILED_STUDENTS, ParentAudience.ABSENT_IRREGULAR ->
                targetedStudents.map { it.id }.filter { it.isNotBlank() }
            else -> emptyList()
        }
        val resolvedGuardianPhones = when (audience) {
            ParentAudience.INDIVIDUAL -> listOfNotNull(resolvedGuardianPhone.takeIf { it.isNotBlank() })
            ParentAudience.SELECTED_STUDENTS, ParentAudience.FAILED_STUDENTS, ParentAudience.ABSENT_IRREGULAR ->
                targetedStudents.map { ParentNotice.normalizePhoneDigits(it.guardianPhone) }.filter { it.isNotBlank() }.distinct()
            else -> emptyList()
        }
        val cleanTitle = noticeTitle.trim().take(120)
        val finalCount = when (audience) {
            ParentAudience.TEACHERS_ONLY -> teachersCount.toLong().coerceAtLeast(1L)
            ParentAudience.INDIVIDUAL -> 1L
            else -> recipientPhones.size.toLong().coerceAtLeast(0L)
        }
        val nowMs = System.currentTimeMillis()
        val dayFmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        val todayBucket = dayFmt.format(java.util.Date(nowMs))
        val dedupCompositeKey = listOf(
            schoolId.trim(),
            effectiveAudience.uppercase(),
            resolvedTargetClass.trim().lowercase(),
            cleanTitle.lowercase(),
            cleanBody.lowercase(),
            todayBucket,
            resolvedStudentId
        ).joinToString("|")

        // Rapid double-tap guard before Firestore snapshot catches up
        if (dedupCompositeKey == lastInAppPublishKey && (nowMs - lastInAppPublishAtMs) < 15_000L) {
            return
        }
        lastInAppPublishKey = dedupCompositeKey
        lastInAppPublishAtMs = nowMs

        // Deterministic same-day check against active IN_APP notices (upsert instead of creating duplicates)
        val existingNotices = (parentNoticesState as? UiState.Success)?.data.orEmpty()
        val existingMatch = existingNotices.firstOrNull { existing ->
            existing.id.isNotBlank() &&
                existing.channel.equals("IN_APP", ignoreCase = true) &&
                existing.expiresAt > nowMs &&
                (existing.schoolId.isBlank() || existing.schoolId == schoolId) &&
                existing.audienceType.equals(effectiveAudience, ignoreCase = true) &&
                existing.targetClass.trim().equals(resolvedTargetClass.trim(), ignoreCase = true) &&
                existing.title.trim().equals(cleanTitle, ignoreCase = true) &&
                existing.messageBody.trim().equals(cleanBody, ignoreCase = true) &&
                existing.effectiveCreatedAtMs() > 0L &&
                dayFmt.format(java.util.Date(existing.effectiveCreatedAtMs())) == todayBucket &&
                (audience != ParentAudience.INDIVIDUAL || existing.targetStudentId == resolvedStudentId)
        }

        val noticeToSave = if (existingMatch != null) {
            val mergedIds = (existingMatch.targetStudentIds + resolvedStudentIds).filter { it.isNotBlank() }.distinct().take(500)
            val mergedPhones = (existingMatch.targetGuardianPhones + resolvedGuardianPhones).filter { it.isNotBlank() }.distinct().take(500)
            existingMatch.copy(
                audienceType = effectiveAudience,
                targetLabel = targetLabel,
                targetClass = resolvedTargetClass,
                targetStudentId = resolvedStudentId,
                targetGuardianPhone = resolvedGuardianPhone,
                targetStudentIds = mergedIds,
                targetGuardianPhones = mergedPhones,
                recipientCount = maxOf(existingMatch.recipientCount, finalCount),
                channel = "IN_APP",
                title = cleanTitle,
                messageBody = cleanBody,
                expiresAt = maxOf(existingMatch.expiresAt, nowMs + ParentNotice.SEVEN_DAYS_MS)
            )
        } else {
            ParentNotice(
                audienceType = effectiveAudience,
                targetLabel = targetLabel,
                targetClass = resolvedTargetClass,
                targetStudentId = resolvedStudentId,
                targetGuardianPhone = resolvedGuardianPhone,
                targetStudentIds = resolvedStudentIds,
                targetGuardianPhones = resolvedGuardianPhones,
                recipientCount = finalCount,
                channel = "IN_APP",
                title = cleanTitle,
                messageBody = cleanBody,
                createdAtMs = nowMs,
                expiresAt = nowMs + ParentNotice.SEVEN_DAYS_MS
            )
        }

        onSaveParentNotice(noticeToSave) {
            onPublished()
        }
    }

    fun applyRollNumbersFromInput() {
        val tokens = parseRollTokensForMessaging(rollSelectionInput)
        if (tokens.isEmpty()) {
            Toast.makeText(
                context,
                if (isBangla) "রোল নম্বর লিখুন (যেমন: 1, 3, 5-10)" else "Enter roll numbers (e.g. 1, 3, 5-10)",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val matched = multiSelectPool.filter { stu ->
            val rawRoll = stu.rollNumber.trim().lowercase()
            val trimmedZero = rawRoll.trimStart('0').ifBlank { if (rawRoll.isNotBlank()) "0" else "" }
            rawRoll in tokens || trimmedZero in tokens
        }.map { it.id }.toSet()

        if (matched.isEmpty()) {
            Toast.makeText(
                context,
                if (isBangla) "এই রোল নম্বরের কোনো শিক্ষার্থী পাওয়া যায়নি" else "No students matched those roll numbers",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            selectedStudentIds = selectedStudentIds + matched
            Toast.makeText(
                context,
                if (isBangla) "${matched.size} জন শিক্ষার্থী নির্বাচন করা হয়েছে" else "Selected ${matched.size} student(s) by roll",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun resolveCombinedAttachmentsAndSendBulk(separateStudentPdfs: Boolean) {
        if (targetedStudents.isEmpty() && selectedLocalFiles.isEmpty()) return
        scope.launch {
            isPreparingFiles = true
            try {
                val uris = withContext(Dispatchers.IO) {
                    val out = mutableListOf<Uri>()
                    val exam = attachedMarksheetExam
                    if (exam != null && targetedStudents.isNotEmpty()) {
                        if (separateStudentPdfs) {
                            val summaryById = mutableMapOf<String, com.example.data.model.StudentExamResultSummary>()
                            val heldByClass = mutableMapOf<String, Set<String>>()
                            allStudents.groupBy { it.classLevel }.forEach { (cls, clsList) ->
                                heldByClass[cls] = ExamResultCalculator.computeHeldExamIds(clsList, normalizedExams)
                                val sheet = ExamResultCalculator.computeClassResultSheet(
                                    exam = exam,
                                    classLevel = cls,
                                    allStudentsInYear = clsList,
                                    allExamConfigs = normalizedExams
                                )
                                sheet.studentSummaries.forEach { sum ->
                                    summaryById[sum.student.id] = sum
                                }
                            }
                            targetedStudents.take(25).forEach { stu ->
                                val sum = summaryById[stu.id]
                                    ?: ExamResultCalculator.computeClassResultSheet(
                                        exam = exam,
                                        classLevel = stu.classLevel,
                                        allStudentsInYear = listOf(stu),
                                        allExamConfigs = normalizedExams
                                    ).studentSummaries.first()
                                val stuPhotoBytes = LocalPhotoStore.ensureStudentPhotoBytesAsync(context, schoolId, stu)
                                val pdfBytes = ReportExporter.buildStudentExamResultPdfBytes(
                                    student = stu,
                                    exam = exam,
                                    summary = sum,
                                    examConfigs = normalizedExams,
                                    teacherProfile = teacherProfile,
                                    strings = strings,
                                    studentPhotoBytes = stuPhotoBytes,
                                    heldExamIds = heldByClass[stu.classLevel]
                                )
                                val fileName = ReportExporter.buildMarksheetShareFileName(
                                    student = stu,
                                    exam = exam,
                                    strings = strings,
                                    ext = "pdf"
                                )
                                out.add(ReportExporter.writeCacheFileAndGetUri(context, fileName, pdfBytes))
                            }
                        } else {
                            val photoMap = targetedStudents.associate { stu ->
                                stu.id to LocalPhotoStore.ensureStudentPhotoBytesAsync(context, schoolId, stu)
                            }
                            val pdfBytes = ReportExporter.buildBulkStudentsExamResultPdfBytes(
                                targetStudents = targetedStudents,
                                allStudentsInYear = allStudents,
                                exam = exam,
                                examConfigs = normalizedExams,
                                teacherProfile = teacherProfile,
                                strings = strings,
                                photoBytesProvider = { stu -> photoMap[stu.id] }
                            )
                            val labelSlug = audience.code.lowercase()
                            val fileName = "Bulk_Marksheet_${labelSlug}_${exam.examId}_${targetedStudents.size}students.pdf"
                            out.add(ReportExporter.writeCacheFileAndGetUri(context, fileName, pdfBytes))
                        }
                    }
                    selectedLocalFiles.forEach { lf ->
                        LocalFileStore.getContentUri(context, schoolId, lf)?.let { out.add(it) }
                    }
                    out
                }

                if (uris.isEmpty()) {
                    Toast.makeText(
                        context,
                        if (isBangla) "কোনো ফাইল বা মার্কশিট পাওয়া যায়নি" else "No attachment or marksheet to send",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@launch
                }

                val caption = buildMessageForStudents(
                    studentsForParent = if (groupedParentTargets.size == 1) groupedParentTargets.first().students else emptyList(),
                    defaultAttachmentFallback = buildString {
                        attachedMarksheetExam?.let {
                            append(
                                if (isBangla) "${strings.localizeExamTitle(it)} এর নম্বরপত্র সংযুক্ত করা হলো।"
                                else "Please find attached the ${strings.localizeExamTitle(it)} marksheet."
                            )
                        }
                        if (selectedLocalFiles.isNotEmpty()) {
                            if (isNotEmpty()) append("\n")
                            append(
                                if (isBangla) "সংযুক্ত ফাইল: ${selectedLocalFiles.joinToString { it.displayName }}"
                                else "Attached file(s): ${selectedLocalFiles.joinToString { it.displayName }}"
                            )
                        }
                    }
                )
                val mime = if (attachedMarksheetExam != null && selectedLocalFiles.isEmpty()) {
                    "application/pdf"
                } else if (attachedMarksheetExam == null && selectedLocalFiles.size == 1) {
                    selectedLocalFiles.first().mimeType
                } else {
                    "*/*"
                }
                val singlePhone = if (groupedParentTargets.size == 1) groupedParentTargets.first().displayPhone else null
                val bulkPlatform = when {
                    groupedParentTargets.size == 1 -> groupedParentTargets.first().preferredPlatform
                    groupedParentTargets.isNotEmpty() && groupedParentTargets.all { it.preferredPlatform == MessagingPlatforms.IMO } -> MessagingPlatforms.IMO
                    else -> MessagingPlatforms.WHATSAPP
                }
                if (uris.size == 1) {
                    ParentMessagingHelper.sendFileToPreferredApp(
                        context = context,
                        fileUri = uris.first(),
                        mimeType = mime,
                        messageText = caption,
                        targetPhoneForClipboard = singlePhone,
                        preferredPlatform = bulkPlatform
                    )
                } else {
                    ParentMessagingHelper.sendMultipleFilesToPreferredApp(
                        context = context,
                        fileUris = uris,
                        mimeType = mime,
                        messageText = caption,
                        targetPhoneForClipboard = singlePhone,
                        preferredPlatform = bulkPlatform
                    )
                }
            } finally {
                isPreparingFiles = false
            }
        }
    }

    fun sendToStudentWhatsApp(student: StudentRecord, displayPhone: String) {
        val normPhone = ParentMessagingHelper.normalizeBdPhoneForWhatsApp(displayPhone).ifBlank { displayPhone.trim() }
        val platform = student.resolvedMessagingPlatform()
        if (!hasAttachments) {
            val msg = buildMessageForStudents(
                studentsForParent = listOf(student),
                defaultAttachmentFallback = if (isBangla) {
                    "আপনার সন্তানের বিদ্যালয় সংক্রান্ত তথ্যের জন্য যোগাযোগ করা হলো।"
                } else {
                    "Contacting you regarding your child's school update."
                }
            )
            sentStudentIds = sentStudentIds + student.id
            sentParentPhones = sentParentPhones + normPhone
            ParentMessagingHelper.sendToParentPreferredApp(
                context = context,
                singlePhone = displayPhone,
                message = msg,
                preferredPlatform = platform
            )
            return
        }

        scope.launch {
            isPreparingFiles = true
            try {
                val uris = withContext(Dispatchers.IO) {
                    val out = mutableListOf<Uri>()
                    val exam = attachedMarksheetExam
                    if (exam != null) {
                        val classPeers = allStudents.filter { it.classLevel == student.classLevel }
                            .ifEmpty { listOf(student) }
                        val classHeldIds = ExamResultCalculator.computeHeldExamIds(classPeers, normalizedExams)
                        val sheet = ExamResultCalculator.computeClassResultSheet(
                            exam = exam,
                            classLevel = student.classLevel,
                            allStudentsInYear = classPeers,
                            allExamConfigs = normalizedExams
                        )
                        val summary = sheet.studentSummaries.firstOrNull { it.student.id == student.id }
                            ?: ExamResultCalculator.computeClassResultSheet(
                                exam = exam,
                                classLevel = student.classLevel,
                                allStudentsInYear = listOf(student),
                                allExamConfigs = normalizedExams
                            ).studentSummaries.first()
                        val stuPhotoBytes = LocalPhotoStore.ensureStudentPhotoBytesAsync(context, schoolId, student)
                        val pdfBytes = ReportExporter.buildStudentExamResultPdfBytes(
                            student = student,
                            exam = exam,
                            summary = summary,
                            examConfigs = normalizedExams,
                            teacherProfile = teacherProfile,
                            strings = strings,
                            studentPhotoBytes = stuPhotoBytes,
                            heldExamIds = classHeldIds
                        )
                        val fileName = ReportExporter.buildMarksheetShareFileName(
                            student = student,
                            exam = exam,
                            strings = strings,
                            ext = "pdf"
                        )
                        out.add(ReportExporter.writeCacheFileAndGetUri(context, fileName, pdfBytes))
                    }
                    selectedLocalFiles.forEach { lf ->
                        LocalFileStore.getContentUri(context, schoolId, lf)?.let { out.add(it) }
                    }
                    out
                }
                if (uris.isEmpty()) return@launch

                val caption = buildMessageForStudents(
                    studentsForParent = listOf(student),
                    defaultAttachmentFallback = buildString {
                        attachedMarksheetExam?.let {
                            append(
                                if (isBangla) "${strings.localizeExamTitle(it)} এর নম্বরপত্র সংযুক্ত করা হলো।"
                                else "Please find attached ${strings.localizeExamTitle(it)} marksheet."
                            )
                        }
                        if (selectedLocalFiles.isNotEmpty()) {
                            if (isNotEmpty()) append("\n")
                            append(
                                if (isBangla) "সংযুক্ত ফাইল: ${selectedLocalFiles.joinToString { it.displayName }}"
                                else "Attached file(s): ${selectedLocalFiles.joinToString { it.displayName }}"
                            )
                        }
                    }
                )
                val mime = if (attachedMarksheetExam != null && selectedLocalFiles.isEmpty()) {
                    "application/pdf"
                } else if (attachedMarksheetExam == null && selectedLocalFiles.size == 1) {
                    selectedLocalFiles.first().mimeType
                } else {
                    "*/*"
                }
                sentStudentIds = sentStudentIds + student.id
                sentParentPhones = sentParentPhones + normPhone
                if (uris.size == 1) {
                    ParentMessagingHelper.sendFileToPreferredApp(
                        context = context,
                        fileUri = uris.first(),
                        mimeType = mime,
                        messageText = caption,
                        targetPhoneForClipboard = displayPhone,
                        preferredPlatform = platform
                    )
                } else {
                    ParentMessagingHelper.sendMultipleFilesToPreferredApp(
                        context = context,
                        fileUris = uris,
                        mimeType = mime,
                        messageText = caption,
                        targetPhoneForClipboard = displayPhone,
                        preferredPlatform = platform
                    )
                }
            } finally {
                isPreparingFiles = false
            }
        }
    }

    val noticeListForBoard = remember(parentNoticesState) {
        val raw = (parentNoticesState as? UiState.Success)?.data.orEmpty()
        com.example.data.model.NoticeBoardFilterHelper.filterForTeacherOrAdmin(raw)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "connect_blinking_notice_board") {
            BlinkingNoticeBoardCard(
                notices = noticeListForBoard,
                readNoticeIds = readNoticeIds,
                isAdmin = isAdmin,
                isBangla = isBangla,
                onMarkNoticeRead = onMarkNoticeRead,
                onDeleteNotice = if (isAdmin) onDeleteParentNotice else null
            )
        }

        if (!isAdmin) {
            item(key = "connect_teacher_readonly_notice") {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isBangla) {
                                "শিক্ষক অ্যাকাউন্ট (Read-Only): শুধুমাত্র অ্যাডমিন নতুন নোটিশ প্রকাশ বা অভিভাবক বার্তা পাঠাতে পারবেন।"
                            } else {
                                "Teacher View (Read-Only): Only Admin can publish notices or send parent messages."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        if (isAdmin) {
            // 1. SELECTION & ATTACHMENT PANEL (Class / Roll Selection + Marksheet PDF / Phone-Only Files)
            item {
                Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isBangla) "অভিভাবকদের মার্কশিট, ফাইল ও বার্তা পাঠান" else "Send Marksheets, Files & Messages",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val orderedAudiences = listOf(
                            ParentAudience.ALL_SCHOOL,
                            ParentAudience.TEACHERS_ONLY,
                            ParentAudience.CLASS,
                            ParentAudience.INDIVIDUAL,
                            ParentAudience.SELECTED_STUDENTS,
                            ParentAudience.FAILED_STUDENTS,
                            ParentAudience.ABSENT_IRREGULAR
                        )
                        orderedAudiences.forEach { option ->
                            FilterChip(
                                selected = audience == option,
                                onClick = {
                                    audience = option
                                    if (option == ParentAudience.CLASS && targetClass == "All") {
                                        targetClass = ClassLevels.ALL[1]
                                    }
                                    if (option == ParentAudience.ABSENT_IRREGULAR && noticeBody.isBlank()) {
                                        noticeTitle = if (isBangla) "অনুপস্থিতি সংক্রান্ত নোটিশ" else "Absence Notice"
                                        noticeBody = if (isBangla) {
                                            "আপনার সন্তান আজ বিদ্যালয়ে উপস্থিত নেই। অনুগ্রহ করে নিয়মিত বিদ্যালয়ে উপস্থিত থাকার বিষয়টি নিশ্চিত করুন।"
                                        } else {
                                            "Your child is absent from school today. Please ensure regular school attendance."
                                        }
                                    }
                                },
                                label = { Text(if (isBangla) option.labelBn else option.labelEn) },
                                modifier = Modifier.testTag("parent_audience_${option.code.lowercase()}")
                            )
                        }
                    }

                    when (audience) {
                        ParentAudience.INDIVIDUAL -> {
                            OutlinedTextField(
                                value = studentSearch,
                                onValueChange = { studentSearch = it },
                                label = { Text("Find Student (Name, Roll, Phone)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (matchingStudents.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    matchingStudents.forEach { s ->
                                        val isSelected = selectedStudent?.id == s.id
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                selectedStudentId = s.id
                                                manualPhone = s.guardianPhone
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    if (isSelected) Icons.Rounded.Check else Icons.Rounded.Person,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            label = { Text("${s.primaryName()} (${ClassLevels.shortLabel(s.classLevel)}-${s.rollNumber})") }
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = manualPhone,
                                onValueChange = { manualPhone = it },
                                label = { Text("Guardian Phone / WhatsApp Number") },
                                placeholder = { Text("017xxxxxxxx") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("parent_phone_input")
                            )
                        }

                        ParentAudience.SELECTED_STUDENTS -> {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = multiSelectClassFilter == "All",
                                    onClick = { multiSelectClassFilter = "All" },
                                    label = { Text(strings.localizeClass("All Classes")) }
                                )
                                ClassLevels.ALL.forEach { cls ->
                                    FilterChip(
                                        selected = multiSelectClassFilter == cls,
                                        onClick = { multiSelectClassFilter = cls },
                                        label = { Text(strings.localizeClass(cls)) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = rollSelectionInput,
                                    onValueChange = { rollSelectionInput = it },
                                    label = { Text(if (isBangla) "রোল নম্বর লিখুন (যেমন: 1, 3, 5-10)" else "Select by Roll (e.g. 1, 3, 5-10)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("parent_roll_range_input")
                                )
                                FilledTonalButton(
                                    onClick = { applyRollNumbersFromInput() },
                                    modifier = Modifier
                                        .height(52.dp)
                                        .testTag("parent_apply_rolls_button")
                                ) {
                                    Text(if (isBangla) "যুক্ত করুন" else "Add Rolls", maxLines = 1)
                                }
                            }
                            OutlinedTextField(
                                value = studentSearch,
                                onValueChange = { studentSearch = it },
                                label = { Text(if (isBangla) "নাম বা মোবাইল দিয়ে খুঁজুন" else "Filter Students (Name, Roll, Phone)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        selectedStudentIds = selectedStudentIds + multiSelectPool.map { it.id }
                                    },
                                    modifier = Modifier.testTag("select_all_filtered_students_button")
                                ) {
                                    Text(if (isBangla) "সব নির্বাচন (${multiSelectPool.size})" else "Select All (${multiSelectPool.size})")
                                }
                                if (selectedStudentIds.isNotEmpty()) {
                                    TextButton(
                                        onClick = { selectedStudentIds = emptySet() },
                                        modifier = Modifier.testTag("clear_selected_students_button")
                                    ) {
                                        Text(if (isBangla) "বাতিল (${selectedStudentIds.size})" else "Clear (${selectedStudentIds.size})")
                                    }
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(vertical = 4.dp)
                                ) {
                                    multiSelectPool.take(120).forEach { stu ->
                                        val checked = stu.id in selectedStudentIds
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    selectedStudentIds = if (checked) {
                                                        selectedStudentIds - stu.id
                                                    } else {
                                                        selectedStudentIds + stu.id
                                                    }
                                                }
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = { isChk ->
                                                    selectedStudentIds = if (isChk) selectedStudentIds + stu.id else selectedStudentIds - stu.id
                                                }
                                            )
                                            Text(
                                                text = "Roll ${stu.rollNumber} • ${stu.primaryName()} (${ClassLevels.shortLabel(stu.classLevel)})",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = stu.guardianPhone.ifBlank { "—" },
                                                fontFamily = JetBrainsMonoFontFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        ParentAudience.CLASS, ParentAudience.FAILED_STUDENTS, ParentAudience.ABSENT_IRREGULAR -> {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (audience != ParentAudience.CLASS) {
                                    FilterChip(
                                        selected = targetClass == "All",
                                        onClick = { targetClass = "All" },
                                        label = { Text(strings.localizeClass("All Classes")) }
                                    )
                                }
                                ClassLevels.ALL.forEach { cls ->
                                    FilterChip(
                                        selected = targetClass == cls,
                                        onClick = { targetClass = cls },
                                        label = { Text(strings.localizeClass(cls)) }
                                    )
                                }
                            }
                        }

                        ParentAudience.ALL_SCHOOL -> Unit

                        ParentAudience.TEACHERS_ONLY -> {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isBangla) {
                                        "শুধুমাত্র শিক্ষক ও অ্যাডমিনের ড্যাশবোর্ডে ৭ দিনের জন্য প্রদর্শিত হবে — কোনো অভিভাবক এটি দেখতে পাবেন না।"
                                    } else {
                                        "Visible ONLY to Teachers & Admin for 7 days — strictly hidden from all Guardians."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    // Phone-Only Files & Exam Marksheet PDF Selector (hidden for Teachers Only internal notices)
                    if (audience != ParentAudience.TEACHERS_ONLY) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Rounded.AttachFile,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isBangla) "মার্কশিট PDF বা ফোনের ফাইল যুক্ত করুন" else "Attach Marksheet PDF or Any File",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (isBangla) "সার্ভারে ০ KB" else "Phone Only • 0 KB Server",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = attachedMarksheetExamId.isBlank(),
                                    onClick = { attachedMarksheetExamId = "" },
                                    label = { Text(if (isBangla) "মার্কশিট নেই" else "No Marksheet") }
                                )
                                normalizedExams.forEach { exam ->
                                    val labelText = if (ExamResultCalculator.isFinalExam(exam)) {
                                        if (isBangla) "${strings.localizeExamTitle(exam)} (সম্পূর্ণ বছর)" else "${strings.localizeExamTitle(exam)} (Full Year)"
                                    } else {
                                        strings.localizeExamTitle(exam)
                                    }
                                    FilterChip(
                                        selected = attachedMarksheetExamId == exam.examId,
                                        onClick = { attachedMarksheetExamId = exam.examId },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                                        },
                                        label = { Text(labelText) },
                                        modifier = Modifier.testTag("attach_marksheet_${exam.examId}")
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("parent_add_local_file_button")
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (isBangla) "ফোন থেকে যেকোনো ফাইল যোগ করুন" else "Add Any File from Phone (PDF / Image / Doc)")
                            }

                            if (localFiles.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    localFiles.forEach { file ->
                                        val isPicked = file.id in selectedLocalFileIds
                                        Surface(
                                            color = if (isPicked) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    selectedLocalFileIds = if (isPicked) {
                                                        selectedLocalFileIds - file.id
                                                    } else {
                                                        selectedLocalFileIds + file.id
                                                    }
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = isPicked,
                                                    onCheckedChange = { chk ->
                                                        selectedLocalFileIds = if (chk) {
                                                            selectedLocalFileIds + file.id
                                                        } else {
                                                            selectedLocalFileIds - file.id
                                                        }
                                                    }
                                                )
                                                Icon(
                                                    Icons.Rounded.Description,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = file.displayName,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${LocalFileStore.formatSize(file.sizeBytes)} • Saved on Phone",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        LocalFileStore.deleteFile(context, schoolId, file.id)
                                                        selectedLocalFileIds = selectedLocalFileIds - file.id
                                                        localFiles = LocalFileStore.listFiles(context, schoolId)
                                                    },
                                                    modifier = Modifier.size(40.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.Delete,
                                                        contentDescription = "Delete local file ${file.displayName}",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (audience == ParentAudience.TEACHERS_ONLY) {
                                if (isBangla) "লক্ষ্য: শুধুমাত্র শিক্ষক ও অ্যাডমিন (৭ দিন সক্রিয়)" else "Target: Teachers & Admin Only (Active 7 Days)"
                            } else if (isBangla) {
                                "নির্বাচিত: $targetLabel • ${groupedParentTargets.size} টি অভিভাবক WhatsApp নম্বর"
                            } else {
                                "Target: $targetLabel • ${groupedParentTargets.size} guardian WhatsApp number(s)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    }
                }
            }
        }

        // 2. MESSAGE COMPOSER, QUICK TEMPLATES, IN-APP PUBLISH & BULK SMS / WHATSAPP
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isBangla) "ঐচ্ছিক বার্তা ও SMS পাঠান" else "Optional Message Text & SMS All",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val templates = if (isBangla) {
                            listOf(
                                "অনুপস্থিতি বার্তা" to "আপনার সন্তান আজ বিদ্যালয়ে উপস্থিত ছিল না। অনুগ্রহ করে কারণ জানিয়ে নিয়মিত উপস্থিত থাকতে সহায়তা করুন।",
                                "ফলাফল / ফেল সতর্কতা" to "সাম্প্রতিক পরীক্ষার ফলাফলে আপনার সন্তানের কিছু বিষয়ে উন্নতির প্রয়োজন। অনুগ্রহ করে শ্রেণি শিক্ষকের সাথে যোগাযোগ করুন।",
                                "অভিভাবক সমাবেশ" to "আগামী বৃহস্পতিবার সকাল ১০টায় বিদ্যালয়ে অভিভাবক সমাবেশ অনুষ্ঠিত হবে। আপনার উপস্থিতি একান্তভাবে কাম্য।",
                                "পরীক্ষার নোটিশ" to "আগামী সপ্তাহ থেকে বিদ্যালয়ে মূল্যায়ন পরীক্ষা শুরু হবে। আপনার সন্তানকে বাসায় প্রস্তুতি নিতে সহায়তা করুন।"
                            )
                        } else {
                            listOf(
                                "Absent Today" to "Your child is absent from school today. Please inform us of the reason and ensure regular attendance.",
                                "Result Follow-up" to "In the recent exam assessment, your child needs extra attention in some subjects. Please meet the class teacher.",
                                "Parent Meeting" to "A parent-teacher meeting will be held at school on Thursday at 10:00 AM. Your kind presence is requested.",
                                "Exam Notice" to "Upcoming class assessments begin next week. Please help your child prepare at home."
                            )
                        }
                        templates.forEach { (title, body) ->
                            FilterChip(
                                selected = noticeTitle == title,
                                onClick = {
                                    noticeTitle = title
                                    noticeBody = body
                                },
                                label = { Text(title) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = noticeTitle,
                        onValueChange = { noticeTitle = it },
                        label = { Text("Subject / Title (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = noticeBody,
                        onValueChange = { noticeBody = it },
                        label = { Text("Message Body (Greeting & Signature added automatically)") },
                        placeholder = { Text("Write announcement, absence notice, or student feedback…") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parent_message_body_input")
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isBangla) "বার্তার ফরম্যাট প্রিভিউ:" else "Formatted Message Preview:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = formattedPreview,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val titleSnapshot = noticeTitle
                            publishInAppNotice {
                                Toast.makeText(
                                    context,
                                    if (isBangla) "৭ দিনের জন্য নোটিশ বোর্ডে প্রকাশিত হয়েছে!" else "Published to App Notice Board (7 days)!",
                                    Toast.LENGTH_SHORT
                                ).show()
                                if (titleSnapshot == noticeTitle) {
                                    noticeTitle = ""
                                    noticeBody = ""
                                }
                            }
                        },
                        enabled = noticeBody.isNotBlank() && !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("publish_in_app_notice_button")
                    ) {
                        Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isBangla) "নোটিশ বোর্ডে প্রকাশ করুন (৭ দিন সক্রিয়)" else "Publish to App Notice Board",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (audience != ParentAudience.TEACHERS_ONLY) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val bulkTextPlatform = when {
                                groupedParentTargets.size == 1 -> groupedParentTargets.first().preferredPlatform
                                groupedParentTargets.isNotEmpty() && groupedParentTargets.all { it.preferredPlatform == MessagingPlatforms.IMO } -> MessagingPlatforms.IMO
                                else -> MessagingPlatforms.WHATSAPP
                            }
                            FilledTonalButton(
                                onClick = {
                                    ParentMessagingHelper.sendToParentPreferredApp(
                                        context = context,
                                        singlePhone = if (groupedParentTargets.size == 1) groupedParentTargets.first().displayPhone else null,
                                        message = buildMessageForStudents(
                                            if (groupedParentTargets.size == 1) groupedParentTargets.first().students else emptyList()
                                        ),
                                        preferredPlatform = bulkTextPlatform
                                    )
                                },
                                enabled = noticeBody.isNotBlank() && !isSaving,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("parent_send_whatsapp_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (bulkTextPlatform == MessagingPlatforms.IMO) "imo Text" else "WhatsApp Text",
                                    maxLines = 1
                                )
                            }

                            FilledTonalButton(
                                onClick = {
                                    ParentMessagingHelper.sendSmsToRecipients(
                                        context = context,
                                        phones = recipientPhones,
                                        message = buildMessageForStudents(emptyList())
                                    )
                                },
                                enabled = noticeBody.isNotBlank() && !isSaving,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("parent_send_sms_button")
                            ) {
                                Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("SMS All", maxLines = 1)
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            ParentMessagingHelper.shareGeneric(context, buildMessageForStudents(emptyList()))
                        },
                        enabled = noticeBody.isNotBlank() && !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(if (isBangla) "যেকোনো অ্যাপে শেয়ার করুন" else "Share Text via Any App")
                    }
                }
            }
        }

        // 3. AUTO-GENERATED LIST OF SELECTED STUDENTS WITH TAPPABLE WHATSAPP NUMBER BESIDE EACH NAME
        if (audience != ParentAudience.TEACHERS_ONLY) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBangla) {
                                "শিক্ষার্থী ও অভিভাবকের WhatsApp / imo তালিকা (${targetedStudents.size})"
                            } else {
                                "Selected Students — Tap WhatsApp / imo Number (${targetedStudents.size})"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isBangla) {
                                if (hasAttachments) "নামের পাশের WhatsApp / imo নম্বরে ট্যাপ করলেই শিক্ষার্থীর নির্বাচিত অ্যাপে মার্কশিট/ফাইল চলে যাবে।"
                                else "নামের পাশের WhatsApp / imo নম্বরে ট্যাপ করে শিক্ষার্থীর নির্বাচিত অ্যাপে বার্তা পাঠান।"
                            } else {
                                if (hasAttachments) "Tap a student's number to send their marksheet PDF / attached file via their chosen app (WhatsApp or imo)."
                                else "Tap a student's number to message their parent via their chosen app (WhatsApp or imo)."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (sentStudentIds.isNotEmpty() || sentParentPhones.isNotEmpty()) {
                        TextButton(onClick = {
                            sentStudentIds = emptySet()
                            sentParentPhones = emptySet()
                        }) {
                            Text(if (isBangla) "রিসেট (${sentStudentIds.size})" else "Reset (${sentStudentIds.size})")
                        }
                    }
                }

                if (hasAttachments && targetedStudents.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { resolveCombinedAttachmentsAndSendBulk(separateStudentPdfs = false) },
                            enabled = !isPreparingFiles && !isSaving,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("parent_send_bulk_whatsapp_files_button")
                        ) {
                            if (isPreparingFiles) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(6.dp))
                            } else {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                text = if (isBangla) "বাল্ক PDF (${targetedStudents.size})" else "Bulk PDF (${targetedStudents.size})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (attachedMarksheetExam != null && targetedStudents.size in 2..25) {
                            FilledTonalButton(
                                onClick = { resolveCombinedAttachmentsAndSendBulk(separateStudentPdfs = true) },
                                enabled = !isPreparingFiles && !isSaving,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("parent_send_multi_pdfs_whatsapp_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isBangla) "আলাদা ${targetedStudents.size} PDF" else "${targetedStudents.size} Separate PDFs",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        if (targetedStudents.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isBangla) {
                            "উপরের অপশন থেকে শ্রেণি বা রোল নম্বর অনুযায়ী শিক্ষার্থী নির্বাচন করুন।"
                        } else {
                            "Select a class or pick students by roll number above to generate their parent WhatsApp list."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            itemsIndexed(targetedStudents, key = { idx, stu -> "cstu_${idx}_${stu.id}" }) { _, student ->
                val effectivePhone = if (audience == ParentAudience.INDIVIDUAL && manualPhone.isNotBlank()) {
                    manualPhone.trim()
                } else {
                    student.guardianPhone.trim()
                }
                val normPhone = ParentMessagingHelper.normalizeBdPhoneForWhatsApp(effectivePhone).ifBlank { effectivePhone }
                val siblingCount = siblingCountByNormPhone[normPhone] ?: 1
                val isSent = student.id in sentStudentIds

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSent) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_whatsapp_row_${student.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "R-${student.rollNumber}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = student.primaryName(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = strings.localizeClass(student.classLevel),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (siblingCount > 1 && effectivePhone.isNotBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "$siblingCount Siblings",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                if (effectivePhone.isNotBlank()) {
                                    Surface(
                                        color = if (student.isImoPreferred()) {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.primaryContainer
                                        },
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = MessagingPlatforms.displayLabel(student.resolvedMessagingPlatform(), isBangla),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (student.isImoPreferred()) {
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            },
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                if (isSent) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(Modifier.width(2.dp))
                                        Text(
                                            text = if (isBangla) "পাঠানো হয়েছে" else "Sent",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        if (effectivePhone.isNotBlank()) {
                            val platformName = MessagingPlatforms.displayLabel(student.resolvedMessagingPlatform(), isBangla = false)
                            FilledTonalButton(
                                onClick = { sendToStudentWhatsApp(student, effectivePhone) },
                                enabled = !isPreparingFiles && !isSaving,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("tap_whatsapp_number_${student.id}")
                            ) {
                                Icon(
                                    imageVector = if (hasAttachments) Icons.Rounded.AttachFile else Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send via $platformName to $effectivePhone",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = effectivePhone,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            IconButton(
                                onClick = {
                                    val msg = buildMessageForStudents(
                                        studentsForParent = listOf(student),
                                        defaultAttachmentFallback = if (isBangla) "বিদ্যালয় সংক্রান্ত জরুরি বার্তা।" else "Important school update."
                                    )
                                    sentStudentIds = sentStudentIds + student.id
                                    sentParentPhones = sentParentPhones + normPhone
                                    ParentMessagingHelper.sendSmsToRecipients(
                                        context = context,
                                        phones = listOf(effectivePhone),
                                        message = msg
                                    )
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Sms,
                                    contentDescription = "Send SMS to $effectivePhone",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = if (isBangla) "নম্বর নেই" else "No Number",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        }

        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(
                text = if (isAdmin) "Active Notices Log (Last 7 Days • Editable & Removable)" else if (isBangla) "সক্রিয় নোটিশ তালিকা (বিগত ৭ দিন)" else "Active Notices Log (Last 7 Days • Read-Only)",
                style = MaterialTheme.typography.titleMedium
            )
        }

        when (parentNoticesState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is UiState.Error -> item {
                Text(parentNoticesState.message, color = MaterialTheme.colorScheme.error)
            }

            is UiState.Success -> {
                val notices = noticeListForBoard
                if (notices.isEmpty()) {
                    item {
                        Text(
                            text = if (isBangla) "বিগত ৭ দিনের কোনো সক্রিয় নোটিশ নেই।" else "No active notices in the last 7 days.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    itemsIndexed(notices, key = { idx, notice -> "not_${idx}_${notice.id}" }) { _, notice ->
                        ParentNoticeHistoryCard(
                            notice = notice,
                            isAdmin = isAdmin,
                            onMarkRead = {
                                if (notice.id.isNotBlank() && !isNoticeMarkedRead(notice, readNoticeIds)) {
                                    onMarkNoticeRead("notice_${notice.id}")
                                }
                            },
                            onEdit = { editingNotice = notice },
                            onDelete = { onDeleteParentNotice(notice) },
                            onResend = {
                                ParentMessagingHelper.shareGeneric(context, notice.messageBody)
                            }
                        )
                    }
                }
            }
        }
    }

    val toEditNotice = editingNotice
    if (toEditNotice != null) {
        var titleDraft by remember(toEditNotice.id) { mutableStateOf(toEditNotice.title) }
        var bodyDraft by remember(toEditNotice.id) { mutableStateOf(toEditNotice.messageBody) }
        AlertDialog(
            onDismissRequest = { editingNotice = null },
            title = { Text("Edit Parent Notice") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bodyDraft,
                        onValueChange = { bodyDraft = it },
                        label = { Text("Message Body") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (bodyDraft.isNotBlank()) {
                            onSaveParentNotice(
                                toEditNotice.copy(
                                    title = titleDraft.trim(),
                                    messageBody = bodyDraft.trim()
                                )
                            ) {
                                editingNotice = null
                            }
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingNotice = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ParentNoticeHistoryCard(
    notice: ParentNotice,
    isAdmin: Boolean,
    onMarkRead: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onResend: () -> Unit
) {
    val dateLabel = remember(notice.createdAt) {
        val d = notice.createdAt?.toDate() ?: Date()
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(d)
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onMarkRead)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = notice.channel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = notice.targetLabel,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isAdmin) {
                    Row {
                        IconButton(onClick = onResend) {
                            Icon(Icons.Rounded.Share, contentDescription = "Resend notice", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit notice", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Delete notice",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            if (notice.title.isNotBlank()) {
                Text(
                    text = notice.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = notice.messageBody,
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "$dateLabel • ${notice.recipientCount} recipient(s)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LeaveAndProxyContent(
    schoolId: String,
    isAdmin: Boolean,
    isBangla: Boolean,
    teachers: List<SchoolTeacherMember>,
    routines: List<SchoolRoutineDoc>,
    teacherLeaves: List<TeacherLeaveProxyRecord>,
    isSaving: Boolean,
    onSaveTeacherLeaveProxy: (TeacherLeaveProxyRecord, () -> Unit) -> Unit,
    onDeleteTeacherLeaveProxy: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val todayIso = remember { HolidayCalendarEvaluator.todayDhakaIso() }
    val tomorrowIso = remember {
        HolidayCalendarEvaluator.calendarForIsoDhaka(todayIso)?.apply {
            add(Calendar.DAY_OF_MONTH, 1)
        }?.let { HolidayCalendarEvaluator.formatCalIso(it) } ?: todayIso
    }
    var selectedDateIso by remember { mutableStateOf(todayIso) }
    var showAddLeaveDialog by remember { mutableStateOf(false) }

    val normalizedDate = remember(selectedDateIso) {
        HolidayCalendarEvaluator.normalizeIsoDate(selectedDateIso) ?: todayIso
    }
    val dayKey = remember(normalizedDate) { ProxyAllocationHelper.dayKeyForDateIso(normalizedDate) }
    val approvedTeachers = remember(teachers) {
        teachers.filter { it.normalizedApprovalStatus() == TeacherApprovalStatuses.APPROVED }
    }
    val dayLeaves = remember(teacherLeaves, normalizedDate) {
        teacherLeaves.filter { HolidayCalendarEvaluator.normalizeIsoDate(it.dateIso) == normalizedDate }
    }
    val affectedPeriods = remember(routines, teacherLeaves, normalizedDate) {
        ProxyAllocationHelper.findAffectedPeriodsForLeaves(routines, teacherLeaves, normalizedDate)
    }
    val presentTeachers = remember(approvedTeachers, teacherLeaves, normalizedDate) {
        ProxyAllocationHelper.presentTeachersForDate(approvedTeachers, teacherLeaves, normalizedDate)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!isAdmin) {
            item(key = "leave_proxy_readonly_banner") {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isBangla) {
                                "শিক্ষক ছুটি ও প্রক্সি তালিকা (Read-Only): শুধুমাত্র অ্যাডমিন ছুটি এবং প্রক্সি ক্লাস নির্ধারণ করতে পারবেন।"
                            } else {
                                "Teacher Leave & Proxy Schedule (Read-Only): Only Admin can assign leaves and proxy classes."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        item(key = "leave_proxy_date_selector") {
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
                        text = if (isBangla) "শিক্ষক ছুটি ও প্রক্সি ক্লাস ব্যবস্থাপনা" else "Teacher Leave & Proxy Allocation",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = normalizedDate == todayIso,
                            onClick = { selectedDateIso = todayIso },
                            label = { Text(if (isBangla) "আজ ($todayIso)" else "Today") }
                        )
                        FilterChip(
                            selected = normalizedDate == tomorrowIso,
                            onClick = { selectedDateIso = tomorrowIso },
                            label = { Text(if (isBangla) "আগামীকাল" else "Tomorrow") }
                        )
                    }
                    OutlinedTextField(
                        value = selectedDateIso,
                        onValueChange = { selectedDateIso = it },
                        label = { Text(if (isBangla) "তারিখ (YYYY-MM-DD)" else "Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("leave_proxy_date_input")
                    )
                    val dayText = if (dayKey == "FRI" || dayKey == "SAT") {
                        if (isBangla) "$dayKey — সাপ্তাহিক ছুটি" else "$dayKey — Weekend"
                    } else {
                        "${SmartRoutineDefaults.dayLabel(dayKey, isBangla)} • " +
                            if (isBangla) "উপস্থিত শিক্ষক: ${presentTeachers.size} জন" else "Present teachers: ${presentTeachers.size}"
                    }
                    Text(
                        text = dayText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (isAdmin) {
                        Button(
                            onClick = { showAddLeaveDialog = true },
                            enabled = !isSaving && approvedTeachers.isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("leave_proxy_add_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBangla) "অনুপস্থিত শিক্ষক ও প্রক্সি যোগ করুন" else "Record Leave & Assign Proxy")
                        }
                    }
                }
            }
        }

        item(key = "leave_proxy_absent_header") {
            Text(
                text = if (isBangla) "ছুটিতে থাকা শিক্ষক (${dayLeaves.size})" else "Teachers on Leave (${dayLeaves.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (dayLeaves.isEmpty()) {
            item(key = "leave_proxy_no_leaves") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isBangla) "এই তারিখে কোনো শিক্ষকের ছুটি রেকর্ড করা হয়নি।" else "No teacher leave recorded for $normalizedDate.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(dayLeaves, key = { "lv_${it.id}" }) { lv ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("leave_record_card_${lv.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = lv.absentTeacherName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = LeaveTypes.label(lv.leaveType, isBangla),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (lv.reason.isNotBlank()) {
                                Text(
                                    text = lv.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (isBangla) {
                                    "নির্ধারিত প্রক্সি ক্লাস: ${lv.proxyAssignments.size} টি"
                                } else {
                                    "Assigned proxy slots: ${lv.proxyAssignments.size}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (isAdmin) {
                            IconButton(
                                onClick = { onDeleteTeacherLeaveProxy(lv.id) },
                                modifier = Modifier.testTag("delete_leave_${lv.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Delete leave record",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "leave_proxy_periods_header") {
            Text(
                text = if (isBangla) "প্রক্সি ক্লাস সময়সূচি (${affectedPeriods.size})" else "Proxy Class Schedule (${affectedPeriods.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (affectedPeriods.isEmpty()) {
            item(key = "leave_proxy_no_affected_periods") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isBangla) {
                            "এই তারিখে ছুটির কারণে কোনো রুটিন ক্লাস প্রভাবিত হয়নি।"
                        } else {
                            "No routine classes require proxy coverage on $normalizedDate."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(affectedPeriods, key = { "${it.leaveDocId}_${it.slotKey}" }) { period ->
                val isAssigned = period.assignedProxyTeacher.isNotBlank()
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isAssigned) Color(0xFFDCFCE7) else Color(0xFFFEF3C7)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${period.classLevel} • পিরিয়ড ${period.periodNumber}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                            if (period.shiftLabel.isNotBlank()) {
                                Text(
                                    text = period.shiftLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF334155)
                                )
                            }
                        }
                        Text(
                            text = buildString {
                                append(period.subjectName.ifBlank { if (isBangla) "নির্ধারিত বিষয়" else "Subject" })
                                if (period.timeRange.isNotBlank()) append(" (${period.timeRange})")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF1E293B)
                        )
                        Text(
                            text = if (isBangla) {
                                "মূল শিক্ষক: ${period.absentTeacherName}"
                            } else {
                                "Regular Teacher: ${period.absentTeacherName}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF475569)
                        )
                        Text(
                            text = if (isAssigned) {
                                if (isBangla) "✅ প্রক্সি শিক্ষক: ${period.assignedProxyTeacher}" else "✅ Proxy: ${period.assignedProxyTeacher}"
                            } else {
                                if (isBangla) "⚠️ প্রক্সি এখনো নির্ধারিত নয়" else "⚠️ Proxy Unassigned"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isAssigned) Color(0xFF065F46) else Color(0xFF92400E)
                        )
                    }
                }
            }
        }
    }

    if (showAddLeaveDialog && isAdmin) {
        var selectedTeacher by remember { mutableStateOf(approvedTeachers.firstOrNull()) }
        var leaveType by remember { mutableStateOf(LeaveTypes.CASUAL) }
        var reason by remember { mutableStateOf("") }
        val proxyBySlot = remember { mutableStateMapOf<String, String>() }

        val teacherAffectedSlots: List<Pair<SchoolRoutineDoc, RoutinePeriodSlot>> = remember(selectedTeacher, routines, dayKey) {
            val t = selectedTeacher ?: return@remember emptyList()
            val candidateName = t.effectiveDisplayName().ifBlank { t.name }
            if (dayKey == "FRI" || dayKey == "SAT") return@remember emptyList()
            buildList {
                routines.forEach { r ->
                    r.dayPeriods(dayKey).forEach { slot ->
                        if (!slot.isBreak && slot.teacherName.isNotBlank() &&
                            (ProxyAllocationHelper.namesMatch(candidateName, slot.teacherName) ||
                                ProxyAllocationHelper.namesMatch(t.name, slot.teacherName))
                        ) {
                            add(r to slot)
                        }
                    }
                }
            }.sortedWith(compareBy({ ClassLevels.sortOrder(it.first.classLevel) }, { it.second.periodNumber }))
        }

        val proxyChoices = remember(approvedTeachers, selectedTeacher) {
            approvedTeachers.filter { cand ->
                cand.phoneNumber != selectedTeacher?.phoneNumber &&
                    cand.effectiveDisplayName() != selectedTeacher?.effectiveDisplayName()
            }
        }

        AlertDialog(
            onDismissRequest = { showAddLeaveDialog = false },
            title = { Text(if (isBangla) "ছুটি ও প্রক্সি ক্লাস নির্ধারণ" else "Assign Leave & Proxy") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isBangla) "অনুপস্থিত শিক্ষক নির্বাচন করুন:" else "Select Absent Teacher:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        approvedTeachers.forEach { teacher ->
                            val label = teacher.effectiveDisplayName().ifBlank { teacher.name }
                            FilterChip(
                                selected = selectedTeacher?.effectiveDisplayName() == teacher.effectiveDisplayName() &&
                                    selectedTeacher?.phoneNumber == teacher.phoneNumber,
                                onClick = {
                                    selectedTeacher = teacher
                                    proxyBySlot.clear()
                                },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text(
                        text = if (isBangla) "ছুটির ধরন:" else "Leave Type:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LeaveTypes.ALL.forEach { t ->
                            FilterChip(
                                selected = leaveType == t,
                                onClick = { leaveType = t },
                                label = { Text(LeaveTypes.label(t, isBangla)) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text(if (isBangla) "কারণ / মন্তব্য (ঐচ্ছিক)" else "Reason / Note (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider()
                    Text(
                        text = if (isBangla) {
                            "প্রভাবিত রুটিন পিরিয়ড (${teacherAffectedSlots.size}) — প্রক্সি দিন:"
                        } else {
                            "Affected Routine Periods (${teacherAffectedSlots.size}) — Assign Proxy:"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (teacherAffectedSlots.isEmpty()) {
                        Text(
                            text = if (isBangla) {
                                "রুটিনে এই শিক্ষকের জন্য $dayKey-এ কোনো পিরিয়ড পাওয়া যায়নি।"
                            } else {
                                "No routine classes found for this teacher on $dayKey."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        teacherAffectedSlots.forEach { (routine, slot) ->
                            val slotKey = ProxyAllocationHelper.slotKey(routine.classLevel, slot.periodNumber)
                            var menuOpen by remember(slotKey) { mutableStateOf(false) }
                            val chosenProxy = proxyBySlot[slotKey].orEmpty()

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${routine.classLevel} • P-${slot.periodNumber} • ${slot.subjectName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Box {
                                        OutlinedButton(
                                            onClick = { menuOpen = true },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = chosenProxy.ifBlank {
                                                    if (isBangla) "প্রক্সি শিক্ষক বাছুন" else "Pick Proxy Teacher"
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = menuOpen,
                                            onDismissRequest = { menuOpen = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text(if (isBangla) "নির্ধারিত নয়" else "Unassigned") },
                                                onClick = {
                                                    proxyBySlot.remove(slotKey)
                                                    menuOpen = false
                                                }
                                            )
                                            proxyChoices.forEach { cand ->
                                                val candName = cand.effectiveDisplayName().ifBlank { cand.name }
                                                DropdownMenuItem(
                                                    text = { Text(candName) },
                                                    onClick = {
                                                        proxyBySlot[slotKey] = candName
                                                        menuOpen = false
                                                    }
                                                )
                                            }
                                        }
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
                        val absent = selectedTeacher ?: return@Button
                        val absentName = absent.effectiveDisplayName().ifBlank { absent.name }
                        val record = TeacherLeaveProxyRecord(
                            id = TeacherLeaveProxyRecord.buildDocId(normalizedDate, absentName, absent.phoneNumber),
                            schoolId = schoolId,
                            dateIso = normalizedDate,
                            absentTeacherName = absentName,
                            absentTeacherPhone = absent.phoneNumber,
                            leaveType = leaveType,
                            reason = reason.trim(),
                            proxyAssignments = proxyBySlot.toMap()
                        )
                        onSaveTeacherLeaveProxy(record) {
                            showAddLeaveDialog = false
                        }
                    },
                    enabled = selectedTeacher != null && !isSaving,
                    modifier = Modifier.testTag("leave_proxy_save_button")
                ) {
                    Text(if (isBangla) "সংরক্ষণ করুন" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddLeaveDialog = false }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

private fun parseRollTokensForMessaging(raw: String): Set<String> {
    if (raw.isBlank()) return emptySet()
    val result = linkedSetOf<String>()
    raw.split(Regex("[,;\\s]+"))
        .map { it.trim().lowercase() }
        .filter { it.isNotBlank() }
        .forEach { token ->
            val rangeParts = token.split("-")
            if (rangeParts.size == 2) {
                val start = rangeParts[0].toIntOrNull()
                val end = rangeParts[1].toIntOrNull()
                if (start != null && end != null) {
                    val low = minOf(start, end)
                    val high = maxOf(start, end).coerceAtMost(low + 500)
                    for (r in low..high) {
                        result.add(r.toString())
                    }
                    return@forEach
                }
            }
            result.add(token)
            val stripped = token.trimStart('0').ifBlank { "0" }
            result.add(stripped)
        }
    return result
}

