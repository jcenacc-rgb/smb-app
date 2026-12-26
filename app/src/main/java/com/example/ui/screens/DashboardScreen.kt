package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ClassLevels
import com.example.data.model.ParentNotice
import com.example.data.model.SchoolDefaults
import com.example.data.model.SchoolLifePhotoRecord
import com.example.data.model.SchoolOpenStatus
import com.example.data.model.SchoolTeacherMember
import com.example.data.model.SchoolWorkspace
import com.example.data.model.TeacherApprovalStatuses
import com.example.data.model.TeacherProfile
import com.example.data.model.TeacherRoles
import com.example.ui.components.BlinkingNoticeBoardCard
import com.example.ui.components.SchoolLifeGalleryCard
import com.example.ui.components.SchoolOpenClosedStatusBanner
import com.example.ui.components.TeacherIdCardDialog
import com.example.ui.components.YearSwitcherRow
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.DashboardSummary
import com.example.util.LocalPhotoStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    schoolId: String,
    teacherName: String,
    isAdmin: Boolean,
    canAddStudent: Boolean = isAdmin,
    canOpenExamMarks: Boolean = true,
    canOpenGovtPortal: Boolean = isAdmin,
    canOpenPromotion: Boolean = isAdmin,
    summary: DashboardSummary,
    schoolWorkspace: SchoolWorkspace?,
    selectedYear: Int,
    onYearSelected: (Int) -> Unit,
    onOpenClassRegister: (String) -> Unit,
    onAddStudent: () -> Unit,
    onOpenAttendanceSheet: () -> Unit,
    onOpenApprovals: () -> Unit,
    onOpenBatchEntry: () -> Unit,
    onOpenExamMarksSheet: () -> Unit = {},
    onOpenClassResults: () -> Unit = {},
    onOpenFieldManager: () -> Unit,
    onExportReport: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onShareApp: () -> Unit,
    onOpenPromotionManager: () -> Unit = {},
    onOpenGovtPortal: () -> Unit = {},
    onOpenCommandCenter: () -> Unit = {},
    onOpenSchoolSettings: () -> Unit,
    onApplyOfficialSchoolCode: () -> Unit = {},
    onOpenSetSchoolIdDialog: () -> Unit = {},
    currentDeviceId: String = "",
    currentTeacherPhone: String = "",
    onRemoveTeacher: ((SchoolTeacherMember) -> Unit)? = null,
    onEditMyProfile: () -> Unit = {},
    onEditTeacherProfile: ((SchoolTeacherMember) -> Unit)? = null,
    pendingTeacherCount: Int = 0,
    onApprovePendingTeacher: ((SchoolTeacherMember) -> Unit)? = null,
    onRejectPendingTeacher: ((SchoolTeacherMember) -> Unit)? = null,
    onOpenRoutine: () -> Unit = {},
    onOpenLessonPlan: () -> Unit = {},
    onOpenDailyDiary: () -> Unit = {},
    dailyDiaryCount: Int = 0,
    upcomingClassesCount: Int = 0,
    todaySchoolStatus: SchoolOpenStatus? = null,
    notices: List<ParentNotice> = emptyList(),
    readNoticeIds: Set<String> = emptySet(),
    schoolLifePhotos: List<SchoolLifePhotoRecord> = emptyList(),
    isGalleryUploading: Boolean = false,
    onMarkNoticeRead: (String) -> Unit = {},
    onDeleteNotice: ((ParentNotice) -> Unit)? = null,
    onOpenPostNotice: (() -> Unit)? = null,
    onUploadSchoolLifePhoto: (title: String, caption: String, eventDate: String, jpegBytes: ByteArray, onDone: () -> Unit) -> Unit = { _, _, _, _, done -> done() },
    onDeleteSchoolLifePhoto: ((SchoolLifePhotoRecord) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isBn = strings.language == AppLanguage.BN
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val localSchoolPhoto by produceState(
        initialValue = LocalPhotoStore.getCachedSchoolPhotoBitmap(schoolId),
        key1 = schoolId
    ) {
        value = LocalPhotoStore.loadSchoolPhotoBitmapAsync(context, schoolId)
    }
    var showQuickActionsMenu by remember { mutableStateOf(false) }
    var showReportsBackupMenu by remember { mutableStateOf(false) }
    var selectedTeacherForProfile by remember { mutableStateOf<SchoolTeacherMember?>(null) }
    var idCardTeacher by remember { mutableStateOf<SchoolTeacherMember?>(null) }
    var pendingRemoveTeacher by remember { mutableStateOf<SchoolTeacherMember?>(null) }
    var showAllTeachers by remember { mutableStateOf(false) }
    var teachersExpanded by remember { mutableStateOf(false) }
    var showClassesDropdown by remember { mutableStateOf(false) }

    val sortedTeachers = remember(schoolWorkspace) {
        val raw = schoolWorkspace?.teachers.orEmpty()
        val effectiveList = if (raw.isNotEmpty()) {
            raw
        } else if (schoolWorkspace != null && schoolWorkspace.adminName.isNotBlank()) {
            listOf(
                SchoolTeacherMember(
                    deviceId = schoolWorkspace.adminDeviceId,
                    name = schoolWorkspace.adminName,
                    role = TeacherRoles.ADMIN
                )
            )
        } else emptyList()

        effectiveList.sortedWith(
            compareByDescending<SchoolTeacherMember> {
                it.role.equals(TeacherRoles.ADMIN, ignoreCase = true) ||
                    (it.deviceId.isNotBlank() && it.deviceId == schoolWorkspace?.adminDeviceId)
            }.thenByDescending { it.joinedAtMs }
                .thenBy { it.name.lowercase() }
        )
    }

    val nowMs = remember { System.currentTimeMillis() }
    val recentJoinWindowMs = 7L * 24L * 60L * 60L * 1000L
    val newlyJoinedCount = remember(sortedTeachers, schoolWorkspace?.adminDeviceId, nowMs) {
        sortedTeachers.count { member ->
            val memberIsAdmin = member.role.equals(TeacherRoles.ADMIN, ignoreCase = true) ||
                (member.deviceId.isNotBlank() && member.deviceId == schoolWorkspace?.adminDeviceId)
            !memberIsAdmin && member.joinedAtMs > 0L && (nowMs - member.joinedAtMs) <= recentJoinWindowMs
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 640.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isWide) 160.dp else 182.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(enabled = isAdmin, onClick = onOpenSchoolSettings)
                ) {
                    val bannerPhoto = localSchoolPhoto
                    if (bannerPhoto != null) {
                        Image(
                            bitmap = bannerPhoto,
                            contentDescription = "School banner",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.img_school_banner),
                            contentDescription = "School banner",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
                                    )
                                )
                            )
                    )
                    // Unique School ID, EMIS & Role Badge top-end
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = Color(0xCC0F172A),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = isAdmin, onClick = onOpenSetSchoolIdDialog)
                                .testTag("dashboard_school_id_emis_badge")
                        ) {
                            val displayCode = schoolWorkspace?.effectiveDisplaySchoolCode()
                                ?: if (SchoolDefaults.isMasterSchool(schoolId)) SchoolDefaults.SCHOOL_CODE else schoolId
                            val emis = schoolWorkspace?.effectiveEmisCode()
                                ?: if (SchoolDefaults.isMasterSchool(schoolId)) SchoolDefaults.EMIS_CODE else ""
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "ID: $displayCode • EMIS: $emis",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                                if (isAdmin) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Set School ID & EMIS",
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                        Surface(
                            color = if (isAdmin) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (isAdmin) strings.roleAdmin else strings.roleTeacher,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_icon_foreground),
                            contentDescription = "My School Logo",
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Column {
                            Text(
                                text = schoolWorkspace?.schoolName?.ifBlank { SchoolDefaults.SCHOOL_NAME_EN }
                                    ?: SchoolDefaults.SCHOOL_NAME_EN,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subtitle = buildString {
                                append(teacherName.ifBlank { schoolWorkspace?.adminName ?: "Teacher" })
                                append(" • ${schoolWorkspace?.teachers?.size ?: 1} teacher(s)")
                                if (!schoolWorkspace?.upazilaDistrict.isNullOrBlank()) {
                                    append(" • ${schoolWorkspace?.upazilaDistrict}")
                                }
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFE0F2E9),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            val currentDisplayCode = schoolWorkspace?.displaySchoolCode?.trim().orEmpty()
            val currentEmis = schoolWorkspace?.emisCode?.trim().orEmpty()
            val needsOfficialIds = isAdmin && schoolWorkspace != null &&
                SchoolDefaults.isMasterSchool(schoolId) &&
                (currentDisplayCode != SchoolDefaults.SCHOOL_CODE || currentEmis != SchoolDefaults.EMIS_CODE)
            if (needsOfficialIds) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenSetSchoolIdDialog)
                            .testTag("dashboard_apply_official_code_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(26.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Set School ID (139783) & EMIS (91411 070 804)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = "Tap Apply for official codes, or tap card to edit manually with zero data loss.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            FilledTonalButton(onClick = onApplyOfficialSchoolCode) {
                                Text("Apply")
                            }
                        }
                    }
                }
            }

            if (isAdmin && summary.pendingChangesCount > 0) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onOpenApprovals)
                            .testTag("dashboard_pending_approvals_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (isAdmin) Icons.Rounded.AdminPanelSettings else Icons.Rounded.HourglassTop,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isAdmin) {
                                        "${summary.pendingChangesCount} Teacher Edit(s) Awaiting Your Confirmation"
                                    } else {
                                        "${summary.pendingChangesCount} Edit(s) Waiting for Admin Confirmation"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = if (isAdmin) "Tap to confirm or reject submissions" else "Tap to view approval queue",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Open Approvals",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            if (todaySchoolStatus != null) {
                item(key = "dashboard_open_closed_status") {
                    SchoolOpenClosedStatusBanner(
                        status = todaySchoolStatus,
                        isBangla = isBn
                    )
                }
            }

            item(key = "dashboard_notice_board") {
                val activeTeacherNotices = remember(notices) {
                    com.example.data.model.NoticeBoardFilterHelper.filterForTeacherOrAdmin(notices)
                }
                BlinkingNoticeBoardCard(
                    notices = activeTeacherNotices,
                    readNoticeIds = readNoticeIds,
                    isAdmin = isAdmin,
                    isBangla = isBn,
                    onMarkNoticeRead = onMarkNoticeRead,
                    onAddNoticeClick = onOpenPostNotice,
                    onDeleteNotice = if (isAdmin) onDeleteNotice else null
                )
            }

            item(key = "dashboard_calendar_year_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Calendar Year",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    YearSwitcherRow(
                        selectedYear = selectedYear,
                        onYearSelected = onYearSelected
                    )
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Annual Enrollment ($selectedYear)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Unlimited capacity • Fixed + Yearly + Subjects + Marks",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "${summary.totalStudents} ${strings.studentsCountWord}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            item {
                val cardGreenBg = com.example.ui.theme.SemanticPassGreenContainer
                val cardGreenTint = com.example.ui.theme.SemanticPassGreen
                val cardBlueBg = MaterialTheme.colorScheme.primaryContainer
                val cardBlueTint = MaterialTheme.colorScheme.primary
                val cardAmberBg = MaterialTheme.colorScheme.secondaryContainer
                val cardAmberTint = MaterialTheme.colorScheme.secondary
                val cardVioletBg = MaterialTheme.colorScheme.tertiaryContainer
                val cardVioletTint = MaterialTheme.colorScheme.tertiary
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricCard(
                            icon = Icons.Rounded.CheckCircle,
                            label = "Avg Completeness",
                            value = "${summary.averageCompletenessPct}%",
                            containerColor = cardGreenBg,
                            iconTint = cardGreenTint,
                            modifier = Modifier.weight(1f)
                        )
                        MetricCard(
                            icon = Icons.Rounded.EventAvailable,
                            label = "Avg Attendance",
                            value = "${summary.averageAttendancePct}%",
                            containerColor = cardBlueBg,
                            iconTint = cardBlueTint,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onOpenAttendanceSheet)
                        )
                        MetricCard(
                            icon = Icons.Rounded.Insights,
                            label = "Avg Performance",
                            value = "${summary.averagePerformancePct}%",
                            containerColor = cardAmberBg,
                            iconTint = cardAmberTint,
                            modifier = Modifier.weight(1f)
                        )
                        MetricCard(
                            icon = Icons.Rounded.MenuBook,
                            label = "Subjects / Fields",
                            value = "${summary.subjectsCount} / ${summary.customFieldsCount}",
                            containerColor = cardVioletBg,
                            iconTint = cardVioletTint,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = isAdmin, onClick = onOpenFieldManager)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricCard(
                                icon = Icons.Rounded.CheckCircle,
                                label = "Avg Completeness",
                                value = "${summary.averageCompletenessPct}%",
                                containerColor = cardGreenBg,
                                iconTint = cardGreenTint,
                                modifier = Modifier.weight(1f)
                            )
                            MetricCard(
                                icon = Icons.Rounded.EventAvailable,
                                label = "Avg Attendance",
                                value = "${summary.averageAttendancePct}%",
                                containerColor = cardBlueBg,
                                iconTint = cardBlueTint,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(onClick = onOpenAttendanceSheet)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricCard(
                                icon = Icons.Rounded.Insights,
                                label = "Avg Performance",
                                value = "${summary.averagePerformancePct}%",
                                containerColor = cardAmberBg,
                                iconTint = cardAmberTint,
                                modifier = Modifier.weight(1f)
                            )
                            MetricCard(
                                icon = Icons.Rounded.MenuBook,
                                label = "Subjects / Fields",
                                value = "${summary.subjectsCount} / ${summary.customFieldsCount}",
                                containerColor = cardVioletBg,
                                iconTint = cardVioletTint,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = isAdmin, onClick = onOpenFieldManager)
                            )
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (canAddStudent) {
                        Button(
                            onClick = onAddStudent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("dashboard_add_student_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = strings.newStudentButton,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            FilledTonalButton(
                                onClick = { showQuickActionsMenu = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("dashboard_quick_actions_dropdown")
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Quick Actions", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            DropdownMenu(
                                expanded = showQuickActionsMenu,
                                onDismissRequest = { showQuickActionsMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(strings.menuAttendanceSheet) },
                                    leadingIcon = { Icon(Icons.Rounded.EventAvailable, contentDescription = null) },
                                    onClick = {
                                        showQuickActionsMenu = false
                                        onOpenAttendanceSheet()
                                    }
                                )
                                if (canOpenExamMarks) {
                                    DropdownMenuItem(
                                        text = { Text(strings.dashboardQuickExamMarks) },
                                        leadingIcon = { Icon(Icons.Rounded.Grade, contentDescription = null) },
                                        onClick = {
                                            showQuickActionsMenu = false
                                            onOpenExamMarksSheet()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(strings.dashboardQuickClassResults) },
                                    leadingIcon = { Icon(Icons.Rounded.EmojiEvents, contentDescription = null) },
                                    onClick = {
                                        showQuickActionsMenu = false
                                        onOpenClassResults()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.modeBatchEntry) },
                                    leadingIcon = { Icon(Icons.Rounded.EditNote, contentDescription = null) },
                                    onClick = {
                                        showQuickActionsMenu = false
                                        onOpenBatchEntry()
                                    }
                                )
                                if (isAdmin) {
                                    DropdownMenuItem(
                                        text = { Text(strings.menuSubjectsFields) },
                                        leadingIcon = { Icon(Icons.Rounded.MenuBook, contentDescription = null) },
                                        onClick = {
                                            showQuickActionsMenu = false
                                            onOpenFieldManager()
                                        }
                                    )
                                }
                                if (canOpenPromotion) {
                                    DropdownMenuItem(
                                        text = { Text(strings.menuPromotionRolls) },
                                        leadingIcon = { Icon(Icons.Rounded.SwapVert, contentDescription = null) },
                                        onClick = {
                                            showQuickActionsMenu = false
                                            onOpenPromotionManager()
                                        }
                                    )
                                }
                                if (canOpenGovtPortal) {
                                    DropdownMenuItem(
                                        text = { Text(strings.menuGovtPortal) },
                                        leadingIcon = { Icon(Icons.Rounded.Public, contentDescription = null) },
                                        onClick = {
                                            showQuickActionsMenu = false
                                            onOpenGovtPortal()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(if (isBn) "🖥️ কমান্ড সেন্টার" else "🖥️ Command Center") },
                                    leadingIcon = { Icon(Icons.Rounded.DesktopWindows, contentDescription = null) },
                                    modifier = Modifier.testTag("dashboard_command_center_button"),
                                    onClick = {
                                        showQuickActionsMenu = false
                                        onOpenCommandCenter()
                                    }
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { showReportsBackupMenu = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("dashboard_reports_backup_dropdown")
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isAdmin) "Reports & Backup" else if (isBn) "ফলাফল ও এক্সপোর্ট" else "Results & Export",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            DropdownMenu(
                                expanded = showReportsBackupMenu,
                                onDismissRequest = { showReportsBackupMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(strings.dashboardQuickClassResults) },
                                    leadingIcon = { Icon(Icons.Rounded.EmojiEvents, contentDescription = null) },
                                    onClick = {
                                        showReportsBackupMenu = false
                                        onOpenClassResults()
                                    }
                                )
                                if (isAdmin) {
                                    DropdownMenuItem(
                                        text = { Text("Excel / JSON / Drive Backup") },
                                        leadingIcon = { Icon(Icons.Rounded.Backup, contentDescription = null) },
                                        onClick = {
                                            showReportsBackupMenu = false
                                            onOpenBackupRestore()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(strings.menuExportRegister) },
                                    leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                    enabled = summary.totalStudents > 0,
                                    onClick = {
                                        showReportsBackupMenu = false
                                        onExportReport()
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onOpenRoutine,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_open_routine_button")
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            val routineText = if (upcomingClassesCount > 0) {
                                if (isBn) "ক্লাস রুটিন ($upcomingClassesCount)" else "Routine ($upcomingClassesCount)"
                            } else {
                                if (isBn) "ক্লাস রুটিন" else "Class Routine"
                            }
                            Text(routineText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = onOpenLessonPlan,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_open_lesson_plan_button")
                        ) {
                            Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isBn) "পাঠ পরিকল্পনা" else "Lesson Plan",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = onOpenDailyDiary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dashboard_open_daily_diary_button")
                    ) {
                        Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        val diaryLabel = if (dailyDiaryCount > 0) {
                            if (isBn) "দৈনিক ডায়েরি ($dailyDiaryCount) — শ্রেণি ও ব্যক্তিগত" else "Daily Diary ($dailyDiaryCount) • Class & Student"
                        } else {
                            if (isBn) "দৈনিক ডায়েরি — শ্রেণি ও ব্যক্তিগত" else "Daily Diary • Class & Student"
                        }
                        Text(diaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Home Menu Teachers Panel (Collapsible Dropdown / Accordion)
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_teachers_panel")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { teachersExpanded = !teachersExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Groups,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (isBn) "শিক্ষক প্যানেল (${sortedTeachers.size})" else "Teachers Panel (${sortedTeachers.size})",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (isAdmin && pendingTeacherCount > 0) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.error,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = if (isBn) "$pendingTeacherCount অপেক্ষমাণ" else "$pendingTeacherCount Pending",
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        } else if (newlyJoinedCount > 0) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.tertiary,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = if (isBn) "$newlyJoinedCount নতুন" else "$newlyJoinedCount NEW",
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onTertiary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = if (isBn) {
                                            "শিক্ষকদের তালিকা ও অনুমোদন দেখতে ট্যাপ করুন"
                                        } else {
                                            "Tap to expand teachers list & profiles"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (teachersExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (teachersExpanded) "Collapse" else "Expand",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onEditMyProfile,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("dashboard_edit_my_profile_button")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isBn) "আমার প্রোফাইল এডিট" else "Edit My Profile",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isAdmin) {
                                OutlinedButton(
                                    onClick = onOpenSchoolSettings,
                                    modifier = Modifier
                                        .height(44.dp)
                                        .testTag("dashboard_teachers_manage_button")
                                ) {
                                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "ম্যানেজ" else "Manage")
                                }
                            }
                        }

                        AnimatedVisibility(visible = teachersExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (sortedTeachers.isEmpty()) {
                                    Text(
                                        text = if (isBn) "কোনো শিক্ষক প্রোফাইল এখনো পাওয়া যায়নি।" else "No teacher accounts found yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    val visibleTeachers = if (showAllTeachers) sortedTeachers else sortedTeachers.take(5)
                                    visibleTeachers.forEachIndexed { idx, member ->
                                        val memberIsAdmin = member.role.equals(TeacherRoles.ADMIN, ignoreCase = true) ||
                                            (member.deviceId.isNotBlank() && member.deviceId == schoolWorkspace?.adminDeviceId)
                                        val normCurrentPhone = TeacherProfile.normalizePhone(currentTeacherPhone)
                                        val normMemberPhone = TeacherProfile.normalizePhone(member.phoneNumber)
                                        val isCurrentUser = (normCurrentPhone.isNotBlank() && normMemberPhone == normCurrentPhone) ||
                                            (normCurrentPhone.isBlank() && currentDeviceId.isNotBlank() && member.deviceId == currentDeviceId)
                                        val isRecentJoin = !memberIsAdmin && member.joinedAtMs > 0L && (nowMs - member.joinedAtMs) <= recentJoinWindowMs

                                        TeacherPanelMemberRow(
                                            member = member,
                                            schoolId = schoolId,
                                            isAdminMember = memberIsAdmin,
                                            isCurrentUser = isCurrentUser,
                                            isRecentlyJoined = isRecentJoin,
                                            showAdminEditButton = isAdmin && onEditTeacherProfile != null,
                                            isBn = isBn,
                                            onAdminEditClick = { onEditTeacherProfile?.invoke(member) },
                                            onClick = { selectedTeacherForProfile = member },
                                            modifier = Modifier.testTag("dashboard_teacher_row_$idx")
                                        )
                                    }

                                    if (sortedTeachers.size > 5) {
                                        TextButton(
                                            onClick = { showAllTeachers = !showAllTeachers },
                                            modifier = Modifier.align(Alignment.CenterHorizontally)
                                        ) {
                                            Text(
                                                text = if (showAllTeachers) {
                                                    if (isBn) "সংক্ষিপ্ত করুন" else "Show Less"
                                                } else {
                                                    if (isBn) "সব শিক্ষক দেখুন (${sortedTeachers.size})" else "View All Teachers (${sortedTeachers.size})"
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

            // Home Menu Classes Dropdown Menu (Replaces flat card list)
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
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
                            Text(
                                text = if (isBn) "শ্রেণিভিত্তিক শিক্ষার্থী (ড্রপডাউন)" else "Classes & Class Registers",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "${summary.totalStudents} ${strings.studentsCountWord}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Box(modifier = Modifier.fillMaxWidth()) {
                            FilledTonalButton(
                                onClick = { showClassesDropdown = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("dashboard_classes_dropdown")
                            ) {
                                Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isBn) "শ্রেণি নির্বাচন করুন (${ClassLevels.ALL.size}টি শ্রেণি)" else "Select Class (${ClassLevels.ALL.size} Classes)",
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(
                                expanded = showClassesDropdown,
                                onDismissRequest = { showClassesDropdown = false },
                                modifier = Modifier.fillMaxWidth(0.86f)
                            ) {
                                ClassLevels.ALL.forEach { cls ->
                                    val count = summary.classCounts[cls] ?: 0
                                    val avgComplete = summary.classAvgCompleteness[cls] ?: 0
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = strings.localizeClass(cls),
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "$count • $avgComplete%",
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        },
                                        onClick = {
                                            showClassesDropdown = false
                                            onOpenClassRegister(cls)
                                        },
                                        modifier = Modifier.testTag("dashboard_class_menu_${cls.lowercase().replace(" ", "_")}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "dashboard_school_life_gallery") {
                SchoolLifeGalleryCard(
                    schoolId = schoolId,
                    photos = schoolLifePhotos,
                    isAdmin = isAdmin,
                    isBangla = isBn,
                    isUploading = isGalleryUploading,
                    onUploadPhotoBytes = onUploadSchoolLifePhoto,
                    onDeletePhoto = if (isAdmin) onDeleteSchoolLifePhoto else null
                )
            }
        }
    }

    val profileTeacher = selectedTeacherForProfile
    if (profileTeacher != null) {
        val memberIsAdmin = profileTeacher.role.equals(TeacherRoles.ADMIN, ignoreCase = true) ||
            (profileTeacher.deviceId.isNotBlank() && profileTeacher.deviceId == schoolWorkspace?.adminDeviceId)
        val normCurrentPhone = TeacherProfile.normalizePhone(currentTeacherPhone)
        val normMemberPhone = TeacherProfile.normalizePhone(profileTeacher.phoneNumber)
        val isCurrentUser = (normCurrentPhone.isNotBlank() && normMemberPhone == normCurrentPhone) ||
            (normCurrentPhone.isBlank() && currentDeviceId.isNotBlank() && profileTeacher.deviceId == currentDeviceId)

        TeacherProfileDialog(
            member = profileTeacher,
            schoolId = schoolId,
            schoolName = schoolWorkspace?.schoolName?.ifBlank {
                if (SchoolDefaults.isMasterSchool(schoolId)) SchoolDefaults.SCHOOL_NAME_EN else schoolId
            } ?: if (SchoolDefaults.isMasterSchool(schoolId)) SchoolDefaults.SCHOOL_NAME_EN else schoolId,
            displaySchoolCode = schoolWorkspace?.effectiveDisplaySchoolCode()
                ?: if (SchoolDefaults.isMasterSchool(schoolId)) SchoolDefaults.SCHOOL_CODE else schoolId,
            roomId = schoolId,
            isAdminMember = memberIsAdmin,
            isCurrentUser = isCurrentUser,
            viewerIsAdmin = isAdmin,
            isBn = isBn,
            onCallPhone = { phone ->
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                }.onFailure {
                    Toast.makeText(context, "Could not open phone dialer.", Toast.LENGTH_SHORT).show()
                }
            },
            onWhatsAppPhone = { phone ->
                val digits = phone.filter { it.isDigit() }
                val waDigits = when {
                    digits.startsWith("880") -> digits
                    digits.startsWith("01") -> "88$digits"
                    else -> digits
                }
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$waDigits")))
                }.onFailure {
                    Toast.makeText(context, "Could not open WhatsApp.", Toast.LENGTH_SHORT).show()
                }
            },
            onCopyPhone = { phone ->
                clipboardManager.setText(AnnotatedString(phone))
                Toast.makeText(
                    context,
                    if (isBn) "নম্বর কপি হয়েছে: $phone" else "Phone copied: $phone",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onGenerateIdCard = {
                selectedTeacherForProfile = null
                idCardTeacher = profileTeacher
            },
            onEditProfile = if (isAdmin && onEditTeacherProfile != null) {
                {
                    selectedTeacherForProfile = null
                    onEditTeacherProfile(profileTeacher)
                }
            } else if (isCurrentUser) {
                {
                    selectedTeacherForProfile = null
                    onEditMyProfile()
                }
            } else null,
            onOpenSettings = {
                selectedTeacherForProfile = null
                onOpenSchoolSettings()
            },
            onRequestRemove = if (isAdmin && !memberIsAdmin && onRemoveTeacher != null) {
                {
                    selectedTeacherForProfile = null
                    pendingRemoveTeacher = profileTeacher
                }
            } else null,
            onApproveMember = if (isAdmin && profileTeacher.normalizedApprovalStatus() == TeacherApprovalStatuses.PENDING && onApprovePendingTeacher != null) {
                {
                    selectedTeacherForProfile = null
                    onApprovePendingTeacher(profileTeacher)
                }
            } else null,
            onRejectMember = if (isAdmin && profileTeacher.normalizedApprovalStatus() == TeacherApprovalStatuses.PENDING && onRejectPendingTeacher != null) {
                {
                    selectedTeacherForProfile = null
                    onRejectPendingTeacher(profileTeacher)
                }
            } else null,
            onDismiss = { selectedTeacherForProfile = null }
        )
    }

    val activeIdCardTeacher = idCardTeacher
    if (activeIdCardTeacher != null) {
        TeacherIdCardDialog(
            member = activeIdCardTeacher,
            schoolId = schoolId,
            schoolWorkspace = schoolWorkspace,
            selectedYear = selectedYear,
            onDismiss = { idCardTeacher = null }
        )
    }

    val toRemove = pendingRemoveTeacher
    if (toRemove != null) {
        AlertDialog(
            onDismissRequest = { pendingRemoveTeacher = null },
            title = {
                Text(if (isBn) "${toRemove.name}-কে অপসারণ করবেন?" else "Remove ${toRemove.name}?")
            },
            text = {
                Text(
                    if (isBn) {
                        "এতে শুধুমাত্র এই শিক্ষকের অ্যাকাউন্ট স্কুলের টিচার্স প্যানেল থেকে বাদ যাবে। শিক্ষার্থী বা পরীক্ষার কোনো তথ্য মুছবে না।"
                    } else {
                        "This removes ${toRemove.name} from the School Teachers Panel. No student, subject, or marksheet data will be affected."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRemoveTeacher = null
                        onRemoveTeacher?.invoke(toRemove)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(if (isBn) "অপসারণ করুন" else "Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveTeacher = null }) {
                    Text(strings.cancelButton)
                }
            }
        )
    }
}

@Composable
private fun TeacherPanelMemberRow(
    member: SchoolTeacherMember,
    schoolId: String,
    isAdminMember: Boolean,
    isCurrentUser: Boolean,
    isRecentlyJoined: Boolean,
    showAdminEditButton: Boolean,
    isBn: Boolean,
    onAdminEditClick: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val photoBitmap by produceState(
        initialValue = LocalPhotoStore.getCachedTeacherPhoto(schoolId, member),
        schoolId,
        member
    ) {
        value = LocalPhotoStore.ensureTeacherPhotoBitmapAsync(context, schoolId, member, maxDimPx = 140)
    }
    val initials = remember(member.name, member.nameBn, member.nameEn) {
        member.effectiveDisplayName().trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "T" }
    }
    val joinDateText = remember(member.joinedAtMs, isBn) {
        if (member.joinedAtMs > 0L) {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(member.joinedAtMs))
        } else {
            if (isBn) "পূর্বের অ্যাকাউন্ট" else "Existing account"
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = if (isAdminMember) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.secondaryContainer,
                shape = CircleShape,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
            ) {
                if (photoBitmap != null) {
                    Image(
                        bitmap = photoBitmap!!,
                        contentDescription = "${member.effectiveDisplayName()} photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isAdminMember) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = member.effectiveDisplayName().ifBlank { "Teacher" },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isCurrentUser) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (isBn) "আপনি" else "You",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (isRecentlyJoined) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiary,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (isBn) "নতুন" else "NEW",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (showAdminEditButton) {
                        Surface(
                            color = if (isAdminMember) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (isAdminMember) strings.roleAdmin else strings.roleTeacher,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isAdminMember) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                val subLine = buildString {
                    if (member.ipemisId.isNotBlank()) {
                        append("IPEMIS: ${member.ipemisId.trim()}")
                        append(" • ")
                    }
                    if (member.phoneNumber.isNotBlank()) {
                        append(member.phoneNumber)
                        append(" • ")
                    }
                    append(joinDateText)
                }
                Text(
                    text = subLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (showAdminEditButton) {
                FilledTonalButton(
                    onClick = onAdminEditClick,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("dashboard_teacher_admin_edit_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isBn) "Edit Profile" else "Edit Profile",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            } else {
                Surface(
                    color = if (isAdminMember) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (isAdminMember) strings.roleAdmin else strings.roleTeacher,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isAdminMember) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = "View ${member.name} profile",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun TeacherProfileDialog(
    member: SchoolTeacherMember,
    schoolId: String,
    schoolName: String,
    displaySchoolCode: String,
    roomId: String,
    isAdminMember: Boolean,
    isCurrentUser: Boolean,
    viewerIsAdmin: Boolean,
    isBn: Boolean,
    onCallPhone: (String) -> Unit,
    onWhatsAppPhone: (String) -> Unit,
    onCopyPhone: (String) -> Unit,
    onGenerateIdCard: () -> Unit,
    onEditProfile: (() -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onRequestRemove: (() -> Unit)?,
    onApproveMember: (() -> Unit)? = null,
    onRejectMember: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val photoBitmap by produceState(
        initialValue = LocalPhotoStore.getCachedTeacherPhoto(schoolId, member),
        schoolId,
        member
    ) {
        value = LocalPhotoStore.ensureTeacherPhotoBitmapAsync(context, schoolId, member, maxDimPx = 240)
    }
    val joinDateStr = remember(member.joinedAtMs, isBn) {
        if (member.joinedAtMs > 0L) {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(member.joinedAtMs))
        } else {
            if (isBn) "পূর্বের / প্রাথমিক অ্যাকাউন্ট" else "Initial / Legacy Account"
        }
    }
    val initials = remember(member.name, member.nameBn, member.nameEn) {
        member.effectiveDisplayName().trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "T" }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = if (isAdminMember) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.secondaryContainer,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                ) {
                    if (photoBitmap != null) {
                        Image(
                            bitmap = photoBitmap!!,
                            contentDescription = "${member.effectiveDisplayName()} photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isAdminMember) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildString {
                            append(member.effectiveDisplayName().ifBlank { "Teacher" })
                            if (isCurrentUser) append(if (isBn) " (আপনি)" else " (You)")
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = if (isAdminMember) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.tertiary,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Text(
                            text = if (isAdminMember) strings.roleAdmin else strings.roleTeacher,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfileInfoLine(
                            label = if (isBn) "বিদ্যালয়" else "School",
                            value = "$schoolName (ID: $displaySchoolCode)"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ProfileInfoLine(
                            label = "IPEMIS ID",
                            value = member.ipemisId.trim().ifBlank {
                                if (isBn) "দেওয়া হয়নি" else "Not provided"
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ProfileInfoLine(
                            label = if (isBn) "মোবাইল নম্বর" else "Mobile Number",
                            value = member.phoneNumber.ifBlank {
                                if (isBn) "দেওয়া হয়নি" else "Not provided"
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ProfileInfoLine(
                            label = if (isBn) "অ্যাকাউন্ট তৈরির সময়" else "Joined / Registered",
                            value = joinDateStr
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ProfileInfoLine(
                            label = if (isBn) "পিন নিরাপত্তা (PIN)" else "Account PIN",
                            value = if (member.passwordHash.isNotBlank()) {
                                if (isBn) "সক্রিয় (পিন সেট আছে)" else "Active (PIN Protected)"
                            } else {
                                if (isBn) "পিন সেট নেই" else "Not Set"
                            }
                        )
                        if (member.designation.isNotBlank()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            ProfileInfoLine(
                                label = if (isBn) "পদবি" else "Designation",
                                value = member.designation
                            )
                        }
                        if (member.classTeacherOf.isNotBlank()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            ProfileInfoLine(
                                label = if (isBn) "শ্রেণি শিক্ষক" else "Class Teacher Of",
                                value = strings.localizeClass(member.classTeacherOf)
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ProfileInfoLine(
                            label = if (isBn) "অনুমোদন অবস্থা" else "Approval Status",
                            value = member.normalizedApprovalStatus()
                        )
                        if (member.deviceId.isNotBlank()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            ProfileInfoLine(
                                label = if (isBn) "ডিভাইস আইডি" else "Device ID",
                                value = member.deviceId.take(18)
                            )
                        }
                    }
                }

                // Available in EVERY teacher's profile: Generate ID Card
                Button(
                    onClick = onGenerateIdCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("teacher_profile_generate_id_card_button")
                ) {
                    Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBn) "Generate ID Card (আইডি কার্ড তৈরি)" else "Generate ID Card")
                }

                if (onEditProfile != null) {
                    FilledTonalButton(
                        onClick = onEditProfile,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("teacher_profile_edit_profile_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "প্রোফাইল এডিট করুন (Edit Profile)" else "Edit Profile")
                    }
                }

                if (member.phoneNumber.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onCallPhone(member.phoneNumber) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isBn) "কল" else "Call", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = { onWhatsAppPhone(member.phoneNumber) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("WhatsApp", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { onCopyPhone(member.phoneNumber) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy phone", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                if (viewerIsAdmin && (onApproveMember != null || onRejectMember != null)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onApproveMember != null) {
                            Button(
                                onClick = onApproveMember,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBn) "অনুমোদন করুন" else "Approve")
                            }
                        }
                        if (onRejectMember != null) {
                            OutlinedButton(
                                onClick = onRejectMember,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBn) "বাতিল" else "Decline")
                            }
                        }
                    }
                }

                if (viewerIsAdmin) {
                    OutlinedButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "অ্যাডমিন সেটিংস ও ভূমিকা পরিবর্তন" else "Manage Role / Admin Settings")
                    }
                    if (onRequestRemove != null) {
                        OutlinedButton(
                            onClick = onRequestRemove,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.PersonRemove, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBn) "শিক্ষক অ্যাকাউন্ট অপসারণ করুন" else "Remove Teacher Account")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBn) "বন্ধ করুন" else "Close")
            }
        }
    )
}

@Composable
private fun ProfileInfoLine(
    label: String,
    value: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ClassBreakdownCard(
    cls: String,
    index: Int,
    count: Int,
    avgComplete: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badgeBg = when (index % 6) {
        0 -> Color(0xFFFEF3C7)
        1 -> Color(0xFFFCE8EA)
        2 -> Color(0xFFEBE3E5)
        3 -> Color(0xFFFFEDD5)
        4 -> Color(0xFFDCFCE7)
        else -> Color(0xFFF3E8FF)
    }
    val badgeFg = when (index % 6) {
        0 -> Color(0xFFB4690E)
        1 -> Color(0xFF9E1B24)
        2 -> Color(0xFF4E4448)
        3 -> Color(0xFFC2410C)
        4 -> Color(0xFF15803D)
        else -> Color(0xFF7E22CE)
    }
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("dashboard_class_card_$index"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = badgeBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = cls,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (count > 0) "Avg $avgComplete% filled" else "No students enrolled yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "$count",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
                color = badgeFg
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Open $cls",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun MetricCard(
    icon: ImageVector,
    label: String,
    value: String,
    containerColor: Color,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineSmall,
                color = Color(0xFF0F172A)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF334155)
            )
        }
    }
}
