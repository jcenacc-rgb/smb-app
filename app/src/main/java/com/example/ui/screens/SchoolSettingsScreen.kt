package com.example.ui.screens

import android.app.ActivityManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.AppPreferences
import com.example.data.local.UpdateLinkHelper
import com.example.data.model.SchoolWorkspace
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.LocalLiteMode
import com.example.ui.theme.AppThemePalette
import com.example.ui.theme.JetBrainsMonoFontFamily

/**
 * Clean personal user Settings screen visible to Teachers and Admins alike.
 * Exposes ONLY personal preferences (Language, Color Palette, Lite Mode,
 * App Update & Sync Status, My Profile, Logout/Switch School, and Share App ID).
 * All school administration, database, backup/restore, Drive sync, and technical
 * controls live exclusively inside AdminPanelScreen (gated by isAdmin).
 */
@Composable
fun SchoolSettingsScreen(
    schoolId: String,
    teacherName: String,
    workspace: SchoolWorkspace?,
    isAdmin: Boolean,
    isSaving: Boolean,
    isOnline: Boolean = true,
    hasPendingSync: Boolean = false,
    currentPalette: AppThemePalette = AppThemePalette.OCEAN_TEAL,
    onSelectPalette: (AppThemePalette) -> Unit = {},
    onSelectLanguage: (AppLanguage) -> Unit = {},
    onSyncNow: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {},
    onSwitchSchool: () -> Unit,
    onShareApp: () -> Unit,
    isLiteMode: Boolean = LocalLiteMode.current,
    onToggleLiteMode: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    val isBnLang = currentLanguage == AppLanguage.BN

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 200.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Language Selector (English / বাংলা)
        item(key = "settings_language") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = strings.languageSettingTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = strings.languageSettingDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AppLanguage.entries.forEachIndexed { idx, lang ->
                            SegmentedButton(
                                selected = currentLanguage == lang,
                                onClick = { onSelectLanguage(lang) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = AppLanguage.entries.size
                                ),
                                modifier = Modifier.testTag("settings_lang_${lang.code}")
                            ) {
                                Text(lang.displayLabel)
                            }
                        }
                    }
                }
            }
        }

        // 2. Color Palette Theme Switcher
        item(key = "settings_palette") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = if (isBnLang) "অ্যাপের কালার প্যালেট" else "App Color Palette",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (isBnLang) {
                            "আপনার পছন্দমতো চোখে আরামদায়ক রঙের থিম বেছে নিন (তাৎক্ষণিক পরিবর্তন)।"
                        } else {
                            "Pick a clean, eye-friendly color theme for the whole app."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AppThemePalette.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { pal ->
                                val selected = pal == currentPalette
                                Surface(
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectPalette(pal) }
                                        .testTag("settings_palette_${pal.key}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(pal.previewPrimary)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(pal.previewSecondary)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(pal.previewTertiary)
                                            )
                                            Spacer(Modifier.weight(1f))
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (isBnLang) pal.labelBn else pal.labelEn,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = if (isBnLang) pal.subtitleBn else pal.subtitleEn,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. In-App Lite Mode (Low-RAM & Fast Scrolling Toggle)
        item(key = "settings_lite_mode") {
            val isLowRamSuggested = remember(context) {
                runCatching {
                    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                    am != null && (am.isLowRamDevice || am.memoryClass <= 128)
                }.getOrDefault(false)
            }
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isLiteMode) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    }
                ),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isBnLang) "অ্যাপের লাইট ভার্সন (Lite Mode)" else "App Lite Mode (Fast & Smooth)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (isLowRamSuggested) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (isBnLang) "এই ফোনের জন্য উপযোগী" else "Recommended for this phone",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = if (isBnLang) {
                                "চালু করলে ভারী ছবি ও জটিল চার্ট বদলে হালকা বার দেখাবে — পুরনো ফোনে দ্রুত চলবে।"
                            } else {
                                "Replaces heavy Canvas charts & thumbnails with lightweight bars for instant scrolling."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isLiteMode,
                        onCheckedChange = onToggleLiteMode,
                        modifier = Modifier.testTag("settings_lite_mode_switch")
                    )
                }
            }
        }

        // 3B. Smart Class Timer & Silent End Vibration
        item(key = "settings_class_timer") {
            var popupEnabled by remember { mutableStateOf(AppPreferences.loadClassTimerPopupEnabled(context)) }
            var preToneEnabled by remember { mutableStateOf(AppPreferences.loadClassTimerPreToneEnabled(context)) }
            var silentVibrateEnabled by remember { mutableStateOf(AppPreferences.loadClassTimerSilentVibrateEnabled(context)) }
            var warningMinutes by remember { mutableStateOf(AppPreferences.loadClassTimerWarningMinutes(context)) }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = if (isBnLang) "স্মার্ট ক্লাস টাইমার ও রিমাইন্ডার" else "Smart Class Timer & Alerts",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (isBnLang) {
                            "আপনার নির্ধারিত রুটিন পিরিয়ড শেষ হওয়ার আগে মৃদু রিমাইন্ডার এবং পিরিয়ড শেষ মুহূর্তে নীরব ভাইব্রেশন (কোনো শব্দ নয়) পাবেন।"
                        } else {
                            "Receive pre-end alerts before your assigned period ends and a silent vibration (zero audio chime) at exact class end."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isBnLang) "স্ক্রিনে পপ-আপ ব্যানার দেখান" else "Show on-screen alert banner",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = popupEnabled,
                            onCheckedChange = {
                                popupEnabled = it
                                AppPreferences.saveClassTimerPopupEnabled(context, it)
                            },
                            modifier = Modifier.testTag("settings_timer_popup_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBnLang) "ক্লাস শেষের আগে মৃদু টোন" else "Soft pre-end chime",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = if (isBnLang) "শুধু সতর্কবার্তায় (৫/১০ মি. আগে)" else "Only on pre-warning (5/10 min prior)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preToneEnabled,
                            onCheckedChange = {
                                preToneEnabled = it
                                AppPreferences.saveClassTimerPreToneEnabled(context, it)
                            },
                            modifier = Modifier.testTag("settings_timer_pretone_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Vibration, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = if (isBnLang) "ক্লাস শেষে নীরব ভাইব্রেশন (শব্দবিহীন)" else "Silent end vibration (No audio)",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Text(
                                text = if (isBnLang) "সঠিক সময়ে শুধু ফোন কাঁপবে, ক্লাসে শব্দ হবে না" else "Vibrates silently at exact end time",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = silentVibrateEnabled,
                            onCheckedChange = {
                                silentVibrateEnabled = it
                                AppPreferences.saveClassTimerSilentVibrateEnabled(context, it)
                            },
                            modifier = Modifier.testTag("settings_timer_vibrate_switch")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isBnLang) "কত মিনিট আগে সতর্কতা:" else "Pre-warning lead time:",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10).forEach { mins ->
                                FilterChip(
                                    selected = warningMinutes == mins,
                                    onClick = {
                                        warningMinutes = mins
                                        AppPreferences.saveClassTimerWarningMinutes(context, mins)
                                    },
                                    label = {
                                        Text(if (isBnLang) "$mins মিনিট আগে" else "$mins min")
                                    },
                                    modifier = Modifier.testTag("settings_timer_lead_${mins}m")
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. App Updates & Sync Status (Personal only — no DB diagnostics or release link publisher)
        item(key = "settings_app_updates") {
            val remoteCode = workspace?.latestAppVersionCode ?: 0L
            val remoteName = workspace?.latestAppVersionName.orEmpty()
            val remoteUrl = UpdateLinkHelper.normalizeWebUrl(workspace?.appUpdateUrl.orEmpty())
            val hasUpdateAvailable = remoteCode > BuildConfig.VERSION_CODE.toLong() && remoteUrl.isNotBlank()
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (hasUpdateAvailable) {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    }
                ),
                shape = RoundedCornerShape(20.dp)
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = strings.updateCheckTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME} • Build ${BuildConfig.BUILD_TIMESTAMP}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Surface(
                        color = when {
                            !isOnline -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                            hasPendingSync -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    !isOnline -> Icons.Rounded.CloudOff
                                    hasPendingSync -> Icons.Rounded.CloudSync
                                    else -> Icons.Rounded.CloudDone
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = when {
                                    !isOnline -> strings.offlineBannerText
                                    hasPendingSync -> strings.pendingSyncBannerText
                                    else -> strings.syncedStatusText
                                },
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    if (hasUpdateAvailable) {
                        Text(
                            text = "${strings.updateAvailableBadge}: v${remoteName.ifBlank { remoteCode.toString() }}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onSyncNow,
                            enabled = !isSaving,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_sync_now_button")
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.syncNowButton, maxLines = 1)
                        }
                        Button(
                            onClick = onOpenUpdateDialog,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_update_app_button")
                        ) {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.updateAppButton, maxLines = 1)
                        }
                    }
                }
            }
        }

        // 5. My Account & Session (Read-only info + Logout + Share App ID)
        item(key = "settings_my_account") {
            val schoolTitle = workspace?.schoolName?.ifBlank { strings.appName } ?: strings.appName
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(20.dp)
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(
                                    text = teacherName.ifBlank { if (isBnLang) "শিক্ষক" else "Teacher" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$schoolTitle ($schoolId)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            color = if (isAdmin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (isAdmin) "ADMIN" else "TEACHER",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isAdmin) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSwitchSchool,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_logout_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBnLang) "লগআউট / বদল" else "Logout / Switch", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = onShareApp,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_share_app_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBnLang) "অ্যাপ শেয়ার" else "Share App ID", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}