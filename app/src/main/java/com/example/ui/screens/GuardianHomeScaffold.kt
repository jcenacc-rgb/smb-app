package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ExamTermConfig
import com.example.ui.components.GuardianThemePickerDialog
import com.example.ui.components.SiblingSwitcherBar
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.screens.sections.GuardianAttendanceSection
import com.example.ui.screens.sections.GuardianGuidanceSection
import com.example.ui.screens.sections.GuardianHomeSection
import com.example.ui.screens.sections.GuardianLessonDiarySection
import com.example.ui.screens.sections.GuardianProfileSection
import com.example.ui.screens.sections.GuardianResultsSection
import com.example.ui.screens.sections.GuardianSchoolInfoSection
import com.example.ui.theme.AppThemePalette
import com.example.ui.viewmodel.GuardianMainUiState
import com.example.ui.viewmodel.GuardianSection
import com.example.ui.viewmodel.LessonDateFilter
import com.example.ui.viewmodel.SchoolInfoSubTab

private data class GuardianNavDestination(
    val section: GuardianSection,
    val labelBn: String,
    val labelEn: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val ALL_DESTINATIONS = listOf(
    GuardianNavDestination(
        section = GuardianSection.HOME,
        labelBn = "হোম",
        labelEn = "Home",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home
    ),
    GuardianNavDestination(
        section = GuardianSection.LESSON_DIARY,
        labelBn = "ডায়েরি",
        labelEn = "Diary",
        selectedIcon = Icons.AutoMirrored.Rounded.MenuBook,
        unselectedIcon = Icons.Outlined.MenuBook
    ),
    GuardianNavDestination(
        section = GuardianSection.ATTENDANCE,
        labelBn = "হাজিরা",
        labelEn = "Attend",
        selectedIcon = Icons.Rounded.EventAvailable,
        unselectedIcon = Icons.Outlined.EventAvailable
    ),
    GuardianNavDestination(
        section = GuardianSection.RESULTS,
        labelBn = "ফলাফল",
        labelEn = "Results",
        selectedIcon = Icons.Rounded.Assessment,
        unselectedIcon = Icons.Outlined.Assessment
    ),
    GuardianNavDestination(
        section = GuardianSection.PROFILE,
        labelBn = "প্রোফাইল",
        labelEn = "Profile",
        selectedIcon = Icons.Rounded.Badge,
        unselectedIcon = Icons.Outlined.Badge
    ),
    GuardianNavDestination(
        section = GuardianSection.GUIDANCE,
        labelBn = "পরামর্শ",
        labelEn = "Guidance",
        selectedIcon = Icons.Rounded.Lightbulb,
        unselectedIcon = Icons.Outlined.Lightbulb
    ),
    GuardianNavDestination(
        section = GuardianSection.SCHOOL_INFO,
        labelBn = "তথ্য",
        labelEn = "School",
        selectedIcon = Icons.Rounded.NotificationsActive,
        unselectedIcon = Icons.Outlined.Notifications
    )
)

private val COMPACT_BOTTOM_DESTINATIONS = listOf(
    ALL_DESTINATIONS[0], // HOME
    ALL_DESTINATIONS[1], // LESSON_DIARY
    ALL_DESTINATIONS[2], // ATTENDANCE
    ALL_DESTINATIONS[3], // RESULTS
    ALL_DESTINATIONS[6]  // SCHOOL_INFO
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuardianHomeScaffold(
    uiState: GuardianMainUiState,
    currentPalette: AppThemePalette,
    onToggleLanguage: () -> Unit,
    onSelectPalette: (AppThemePalette) -> Unit,
    onSelectChild: (String) -> Unit,
    onNavigate: (GuardianSection) -> Unit,
    onSetLessonFilter: (LessonDateFilter) -> Unit,
    onSelectExam: (String) -> Unit,
    onSelectSchoolInfoTab: (SchoolInfoSubTab) -> Unit,
    onMarkNoticeRead: (String) -> Unit,
    onExportPdf: (ExamTermConfig) -> Unit,
    onClearFeedback: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val isBangla = LocalAppLanguage.current == AppLanguage.BN
    val snackbarHostState = remember { SnackbarHostState() }
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    // Back gesture / button returns cleanly from any secondary section back to HOME
    BackHandler(enabled = uiState.activeSection != GuardianSection.HOME) {
        onNavigate(GuardianSection.HOME)
    }

    val topTitle = when (uiState.activeSection) {
        GuardianSection.HOME -> uiState.snapshot.schoolName.ifBlank {
            if (isBangla) "শ্রীপুর মসজিদ বাড়ি সপ্রাবি" else "Sreepur Masjid Bari GPS"
        }
        GuardianSection.LESSON_DIARY -> if (isBangla) "আজকের পড়া ও ক্লাস ডায়েরি" else "Daily Lesson Diary"
        GuardianSection.PROFILE -> if (isBangla) "শিক্ষার্থীর সম্পূর্ণ প্রোফাইল" else "Full Student Profile"
        GuardianSection.ATTENDANCE -> if (isBangla) "উপস্থিতি ও অনুপস্থিতির হিসাব" else "Attendance Tracker"
        GuardianSection.RESULTS -> if (isBangla) "পরীক্ষার ফলাফল ও মার্কশিট" else "Exam Results & Marksheet"
        GuardianSection.GUIDANCE -> if (isBangla) "আগ্রহ, দক্ষতা ও পরামর্শ" else "Strengths & Guidance"
        GuardianSection.SCHOOL_INFO -> if (isBangla) "নোটিশ, রুটিন ও ছুটি" else "Notices, Routine & Holidays"
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 840.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavigationRail) {
                NavigationRail(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .testTag("guardian_navigation_rail")
                ) {
                    Spacer(modifier = Modifier.padding(top = 8.dp))
                    ALL_DESTINATIONS.forEach { dest ->
                        val selected = uiState.activeSection == dest.section
                        NavigationRailItem(
                            selected = selected,
                            onClick = { onNavigate(dest.section) },
                            icon = {
                                NavIconWithBadge(
                                    icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    badgeCount = if (dest.section == GuardianSection.SCHOOL_INFO) uiState.unreadNoticesCount else 0
                                )
                            },
                            label = {
                                Text(
                                    text = if (isBangla) dest.labelBn else dest.labelEn,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("rail_${dest.section.name.lowercase()}")
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets.navigationBars,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        navigationIcon = {
                            if (uiState.activeSection != GuardianSection.HOME) {
                                IconButton(
                                    onClick = { onNavigate(GuardianSection.HOME) },
                                    modifier = Modifier.testTag("topbar_back_home")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = if (isBangla) "হোমে ফিরুন" else "Back to Home"
                                    )
                                }
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = topTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${if (isBangla) "বিদ্যালয় কোড" else "School ID"}: ${uiState.snapshot.displaySchoolCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = onToggleLanguage,
                                modifier = Modifier.testTag("topbar_language_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Translate,
                                    contentDescription = if (isBangla) "English" else "বাংলা"
                                )
                            }
                            IconButton(
                                onClick = { showThemeDialog = true },
                                modifier = Modifier.testTag("topbar_theme_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = if (isBangla) "অ্যাপ থিম" else "App Theme"
                                )
                            }
                            IconButton(
                                onClick = onLogout,
                                modifier = Modifier.testTag("topbar_logout_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = if (isBangla) "লগআউট" else "Logout"
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            modifier = Modifier.testTag("guardian_bottom_bar")
                        ) {
                            COMPACT_BOTTOM_DESTINATIONS.forEach { dest ->
                                val selected = uiState.activeSection == dest.section
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { onNavigate(dest.section) },
                                    icon = {
                                        NavIconWithBadge(
                                            icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            badgeCount = if (dest.section == GuardianSection.SCHOOL_INFO) uiState.unreadNoticesCount else 0
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = if (isBangla) dest.labelBn else dest.labelEn,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_${dest.section.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                ) {
                    // Persistent Multi-Child Sibling Switcher Pill Bar whenever parent has >1 child
                    SiblingSwitcherBar(
                        children = uiState.snapshot.children,
                        selectedChildId = uiState.selectedChildId,
                        isBangla = isBangla,
                        onSelectChild = onSelectChild
                    )

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        key(uiState.selectedChildId) {
                            when (uiState.activeSection) {
                                GuardianSection.HOME -> GuardianHomeSection(
                                    snapshot = uiState.snapshot,
                                    selectedChild = uiState.selectedChild,
                                    unreadNoticesCount = uiState.unreadNoticesCount,
                                    isBangla = isBangla,
                                    onNavigate = onNavigate
                                )
                                GuardianSection.LESSON_DIARY -> GuardianLessonDiarySection(
                                    selectedChild = uiState.selectedChild,
                                    lessonPlansByClass = uiState.snapshot.lessonPlansByClass,
                                    activeFilter = uiState.lessonFilter,
                                    isBangla = isBangla,
                                    onSelectFilter = onSetLessonFilter
                                )
                                GuardianSection.PROFILE -> GuardianProfileSection(
                                    selectedChild = uiState.selectedChild,
                                    stipendThresholdPct = uiState.snapshot.stipendThresholdPct,
                                    isBangla = isBangla
                                )
                                GuardianSection.ATTENDANCE -> GuardianAttendanceSection(
                                    selectedChild = uiState.selectedChild,
                                    attendanceRecords = uiState.selectedChild?.let {
                                        uiState.snapshot.attendanceByChildId[it.id].orEmpty()
                                    }.orEmpty(),
                                    stipendThresholdPct = uiState.snapshot.stipendThresholdPct,
                                    isBangla = isBangla
                                )
                                GuardianSection.RESULTS -> GuardianResultsSection(
                                    snapshot = uiState.snapshot,
                                    selectedChild = uiState.selectedChild,
                                    selectedExamId = uiState.selectedExamId,
                                    isExportingPdf = uiState.isExportingPdf,
                                    isBangla = isBangla,
                                    onSelectExam = onSelectExam,
                                    onExportPdf = onExportPdf
                                )
                                GuardianSection.GUIDANCE -> GuardianGuidanceSection(
                                    snapshot = uiState.snapshot,
                                    selectedChild = uiState.selectedChild,
                                    isBangla = isBangla
                                )
                                GuardianSection.SCHOOL_INFO -> GuardianSchoolInfoSection(
                                    snapshot = uiState.snapshot,
                                    selectedChild = uiState.selectedChild,
                                    activeSubTab = uiState.schoolInfoSubTab,
                                    readNoticeIds = uiState.readNoticeIds,
                                    isBangla = isBangla,
                                    onSelectSubTab = onSelectSchoolInfoTab,
                                    onMarkNoticeRead = onMarkNoticeRead
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showThemeDialog) {
        GuardianThemePickerDialog(
            currentPalette = currentPalette,
            isBangla = isBangla,
            onSelect = onSelectPalette,
            onDismiss = { showThemeDialog = false }
        )
    }
}

@Composable
private fun NavIconWithBadge(
    icon: ImageVector,
    badgeCount: Int
) {
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = MaterialTheme.colorScheme.secondary) {
                    Text(if (badgeCount > 9) "9+" else badgeCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = null)
        }
    } else {
        Icon(imageVector = icon, contentDescription = null)
    }
}
