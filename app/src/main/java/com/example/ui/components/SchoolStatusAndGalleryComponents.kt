package com.example.ui.components

import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.HolidayCalendarEvaluator
import com.example.data.model.ParentNotice
import com.example.data.model.SchoolLifePhotoRecord
import com.example.data.model.SchoolOpenStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.LocalPhotoStore
import com.example.util.rememberCameraOrGalleryPhotoPicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val StatusOpenBg = Color(0xFFDCFCE7)
private val StatusOpenBorder = Color(0xFF15803D)
private val StatusOpenFg = Color(0xFF065F46)

private val StatusClosedBg = Color(0xFFFEE2E2)
private val StatusClosedBorder = Color(0xFFB91C1C)
private val StatusClosedFg = Color(0xFF7F1D1D)

@Composable
fun SchoolOpenClosedStatusBanner(
    status: SchoolOpenStatus,
    isBangla: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor = if (status.isOpen) StatusOpenBg else StatusClosedBg
    val borderColor = if (status.isOpen) StatusOpenBorder else StatusClosedBorder
    val fgColor = if (status.isOpen) StatusOpenFg else StatusClosedFg

    Surface(
        color = bgColor,
        border = BorderStroke(1.5.dp, borderColor),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("school_open_closed_status_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = borderColor,
                shape = CircleShape,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (status.isOpen) Icons.Rounded.EventAvailable else Icons.Rounded.EventBusy,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = status.badgeText(isBangla),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = fgColor
                )
                Text(
                    text = if (isBangla) {
                        "তারিখ (ঢাকা): ${status.dateIso}"
                    } else {
                        "Dhaka Date: ${status.dateIso}"
                    },
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = fgColor.copy(alpha = 0.85f)
                )
            }
        }
    }
}

fun noticeReadStorageKey(noticeId: String): String = "notice_$noticeId"

fun isNoticeMarkedRead(notice: ParentNotice, readIds: Set<String>): Boolean {
    if (notice.id.isBlank()) return true
    return notice.id in readIds || noticeReadStorageKey(notice.id) in readIds
}

@Composable
fun BlinkingNoticeBoardCard(
    notices: List<ParentNotice>,
    readNoticeIds: Set<String>,
    isAdmin: Boolean,
    isBangla: Boolean,
    onMarkNoticeRead: (String) -> Unit,
    onAddNoticeClick: (() -> Unit)? = null,
    onDeleteNotice: ((ParentNotice) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val activeNotices = remember(notices) {
        val nowMs = System.currentTimeMillis()
        notices
            .filter { com.example.data.model.NoticeBoardFilterHelper.isActiveFreshNotice(it, nowMs) }
            .sortedByDescending { it.effectiveCreatedAtMs() }
    }
    var optimisticReadKeys by remember { mutableStateOf(setOf<String>()) }
    val effectiveReadIds = remember(readNoticeIds, optimisticReadKeys) {
        readNoticeIds + optimisticReadKeys
    }
    val unreadCount = remember(activeNotices, effectiveReadIds) {
        activeNotices.count { it.id.isNotBlank() && !isNoticeMarkedRead(it, effectiveReadIds) }
    }
    var showAllNotices by remember { mutableStateOf(false) }
    var selectedNotice by remember { mutableStateOf<ParentNotice?>(null) }

    val pulseAlpha = if (unreadCount > 0) {
        val transition = rememberInfiniteTransition(label = "notice_pulse")
        val anim by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.32f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700),
                repeatMode = RepeatMode.Reverse
            ),
            label = "notice_alpha"
        )
        anim
    } else {
        1f
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (unreadCount > 0) {
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        border = if (unreadCount > 0) BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)) else null,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("blinking_notice_board_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = null,
                        tint = if (unreadCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (isBangla) "বিদ্যালয় নোটিশ বোর্ড (${activeNotices.size})" else "School Notice Board (${activeNotices.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (unreadCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.error,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .alpha(pulseAlpha)
                                .testTag("notice_board_blinking_badge")
                        ) {
                            Text(
                                text = if (isBangla) "নতুন নোটিশ ($unreadCount)" else "New Notice ($unreadCount)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                if (isAdmin && onAddNoticeClick != null) {
                    TextButton(
                        onClick = onAddNoticeClick,
                        modifier = Modifier.testTag("notice_board_post_button")
                    ) {
                        Text(if (isBangla) "নোটিশ দিন" else "Post")
                    }
                }
            }

            if (activeNotices.isEmpty()) {
                Text(
                    text = if (isBangla) "বিগত ৭ দিনের কোনো সক্রিয় নোটিশ নেই।" else "No active notices in the last 7 days.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val displayList = if (showAllNotices) activeNotices else activeNotices.take(4)
                displayList.forEach { notice ->
                    val isRead = isNoticeMarkedRead(notice, effectiveReadIds)
                    val dateText = remember(notice.createdAt, notice.createdAtMs) {
                        val ms = notice.effectiveCreatedAtMs().takeIf { it > 0L } ?: System.currentTimeMillis()
                        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(ms))
                    }
                    val scopeLabel = remember(notice.audienceType, notice.targetClass, notice.targetLabel, isBangla) {
                        when (notice.audienceType.uppercase()) {
                            com.example.data.model.NoticeAudienceTypes.ALL_SCHOOL ->
                                if (isBangla) "পুরো বিদ্যালয়" else "Whole School"
                            com.example.data.model.NoticeAudienceTypes.TEACHERS_ONLY ->
                                if (isBangla) "শুধুমাত্র শিক্ষক" else "Teachers Only"
                            com.example.data.model.NoticeAudienceTypes.CLASS -> {
                                val cls = com.example.data.model.NoticeBoardFilterHelper.resolveClassTarget(notice)
                                if (isBangla) "শ্রেণি: ${cls.ifBlank { notice.targetLabel }}" else "Class: ${cls.ifBlank { notice.targetLabel }}"
                            }
                            com.example.data.model.NoticeAudienceTypes.INDIVIDUAL ->
                                if (isBangla) "ব্যক্তিগত শিক্ষার্থী" else "Specific Student"
                            else -> notice.targetLabel.ifBlank { if (isBangla) "নির্বাচিত" else "Targeted" }
                        }
                    }
                    Surface(
                        color = if (!isRead) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                        border = if (!isRead) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) else null,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (notice.id.isNotBlank()) {
                                    val storageKey = noticeReadStorageKey(notice.id)
                                    optimisticReadKeys = optimisticReadKeys + notice.id + storageKey
                                    onMarkNoticeRead(storageKey)
                                }
                                selectedNotice = notice
                            }
                            .testTag("notice_board_item_${notice.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = notice.title.ifBlank { notice.targetLabel.ifBlank { if (isBangla) "বিদ্যালয় নোটিশ" else "School Notice" } },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (!isRead) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!isRead) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.error,
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.alpha(pulseAlpha)
                                    ) {
                                        Text(
                                            text = if (isBangla) "নতুন" else "NEW",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Read",
                                        tint = StatusOpenBorder,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = notice.messageBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = if (notice.audienceType.equals(com.example.data.model.NoticeAudienceTypes.TEACHERS_ONLY, ignoreCase = true)) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                    },
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = scopeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (notice.audienceType.equals(com.example.data.model.NoticeAudienceTypes.TEACHERS_ONLY, ignoreCase = true)) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                                Text(
                                    text = "$dateText • ${notice.targetLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                if (activeNotices.size > 4) {
                    TextButton(
                        onClick = { showAllNotices = !showAllNotices },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(
                            if (showAllNotices) {
                                if (isBangla) "সংক্ষিপ্ত করুন" else "Show Fewer"
                            } else {
                                if (isBangla) "সব নোটিশ দেখুন (${activeNotices.size})" else "View All (${activeNotices.size})"
                            }
                        )
                    }
                }
            }
        }
    }

    val activeNotice = selectedNotice
    if (activeNotice != null) {
        val dateText = remember(activeNotice.createdAt, activeNotice.createdAtMs) {
            val ms = activeNotice.effectiveCreatedAtMs().takeIf { it > 0L } ?: System.currentTimeMillis()
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(ms))
        }
        val daysLeft = remember(activeNotice.expiresAt) {
            val rem = (activeNotice.expiresAt - System.currentTimeMillis()).coerceAtLeast(0L)
            ((rem + 86_399_999L) / 86_400_000L).coerceAtLeast(1L)
        }
        AlertDialog(
            onDismissRequest = { selectedNotice = null },
            title = {
                Text(
                    text = activeNotice.title.ifBlank { activeNotice.targetLabel.ifBlank { if (isBangla) "নোটিশ" else "Notice" } },
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "$dateText • ${activeNotice.targetLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (isBangla) "মেয়াদ বাকি: প্রায় $daysLeft দিন" else "Auto-expires in ~$daysLeft day(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    Text(
                        text = activeNotice.messageBody,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (activeNotice.sentByName.isNotBlank()) {
                        Text(
                            text = if (isBangla) "প্রেরক: ${activeNotice.sentByName}" else "Sent by: ${activeNotice.sentByName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedNotice = null }) {
                    Text(if (isBangla) "বন্ধ করুন" else "Close")
                }
            },
            dismissButton = if (isAdmin && onDeleteNotice != null) {
                {
                    TextButton(
                        onClick = {
                            onDeleteNotice(activeNotice)
                            selectedNotice = null
                        }
                    ) {
                        Text(
                            text = if (isBangla) "মুছে ফেলুন" else "Delete",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            } else null
        )
    }
}

@Composable
fun SchoolLifeGalleryCard(
    schoolId: String,
    photos: List<SchoolLifePhotoRecord>,
    isAdmin: Boolean,
    isBangla: Boolean,
    isUploading: Boolean = false,
    onUploadPhotoBytes: (title: String, caption: String, eventDate: String, jpegBytes: ByteArray, onDone: () -> Unit) -> Unit,
    onDeletePhoto: ((SchoolLifePhotoRecord) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showUploadSourceDialog by remember { mutableStateOf(false) }
    var pendingPhotoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var previewPhoto by remember { mutableStateOf<SchoolLifePhotoRecord?>(null) }
    var pendingDeletePhoto by remember { mutableStateOf<SchoolLifePhotoRecord?>(null) }

    val handlePickedUri: (Uri) -> Unit = { uri ->
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()
            }
            if (bytes != null && bytes.isNotEmpty()) {
                pendingPhotoBytes = bytes
            } else {
                Toast.makeText(
                    context,
                    if (isBangla) "ছবি পড়া যায়নি।" else "Could not read selected photo.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val photoPicker = rememberCameraOrGalleryPhotoPicker(
        onCameraPhotoUriCaptured = handlePickedUri,
        onGalleryPhotoUriPicked = handlePickedUri,
        onPhotoBase64 = { b64 ->
            val decoded = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()
            if (decoded != null && decoded.isNotEmpty()) {
                pendingPhotoBytes = decoded
            }
        }
    )

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("school_life_gallery_card")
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
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = if (isBangla) "বিদ্যালয় জীবন ও গ্যালারি (${photos.size})" else "School Life Gallery (${photos.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isBangla) "স্কুলের বিশেষ কার্যক্রম ও অনুষ্ঠানের স্মৃতি" else "Activities, assemblies & special moments",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (isAdmin) {
                    FilledTonalButton(
                        onClick = { showUploadSourceDialog = true },
                        enabled = !isUploading,
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("gallery_upload_photo_button")
                    ) {
                        if (isUploading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBangla) "আপলোড" else "Upload", maxLines = 1)
                    }
                }
            }

            if (photos.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isBangla) {
                            if (isAdmin) "এখনো কোনো ছবি যোগ করা হয়নি। উপরে 'আপলোড' বাটনে ট্যাপ করে অনুষ্ঠানের ছবি দিন।"
                            else "এখনো গ্যালারিতে কোনো ছবি যুক্ত করা হয়নি।"
                        } else {
                            if (isAdmin) "No photos added yet. Tap Upload above to share school events."
                            else "No school life photos uploaded yet."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(photos, key = { it.id.ifBlank { it.driveFileId.ifBlank { it.hashCode().toString() } } }) { photo ->
                        SchoolLifePhotoThumbCard(
                            schoolId = schoolId,
                            photo = photo,
                            onClick = { previewPhoto = photo }
                        )
                    }
                }
            }
        }
    }

    if (showUploadSourceDialog) {
        AlertDialog(
            onDismissRequest = { showUploadSourceDialog = false },
            title = { Text(if (isBangla) "ছবির উৎস নির্বাচন করুন" else "Choose Photo Source") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            showUploadSourceDialog = false
                            photoPicker.launchGallery()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("gallery_pick_from_device_button")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBangla) "ফোন গ্যালারি (Photo Picker)" else "Phone Gallery (Photo Picker)")
                    }
                    OutlinedButton(
                        onClick = {
                            showUploadSourceDialog = false
                            photoPicker.launchCamera()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("gallery_capture_camera_button")
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBangla) "ক্যামেরা দিয়ে তুলুন" else "Capture with Camera")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showUploadSourceDialog = false }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }

    val bytesToUpload = pendingPhotoBytes
    if (bytesToUpload != null) {
        var title by remember { mutableStateOf("") }
        var caption by remember { mutableStateOf("") }
        var eventDate by remember { mutableStateOf(HolidayCalendarEvaluator.todayDhakaIso()) }
        var submitting by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!submitting) pendingPhotoBytes = null },
            title = { Text(if (isBangla) "গ্যালারিতে ছবি যুক্ত করুন" else "Add Photo to Gallery") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(if (isBangla) "শিরোনাম *" else "Event Title *") },
                        placeholder = { Text(if (isBangla) "যেমন: বার্ষিক ক্রীড়া প্রতিযোগিতা" else "e.g. Annual Sports Day") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gallery_title_input")
                    )
                    OutlinedTextField(
                        value = eventDate,
                        onValueChange = { eventDate = it },
                        label = { Text(if (isBangla) "তারিখ (YYYY-MM-DD)" else "Event Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it },
                        label = { Text(if (isBangla) "বিবরণ (ঐচ্ছিক)" else "Caption (Optional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        submitting = true
                        onUploadPhotoBytes(
                            title.trim().ifBlank { if (isBangla) "বিদ্যালয় কার্যক্রম" else "School Activity" },
                            caption.trim(),
                            eventDate.trim(),
                            bytesToUpload
                        ) {
                            submitting = false
                            pendingPhotoBytes = null
                        }
                    },
                    enabled = !submitting,
                    modifier = Modifier.testTag("gallery_confirm_upload_button")
                ) {
                    if (submitting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(if (isBangla) "সেভ ও আপলোড" else "Save & Upload")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingPhotoBytes = null },
                    enabled = !submitting
                ) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }

    val activePreview = previewPhoto
    if (activePreview != null) {
        val fullBitmap by produceState(
            initialValue = null as androidx.compose.ui.graphics.ImageBitmap?,
            schoolId,
            activePreview
        ) {
            value = LocalPhotoStore.ensureSchoolLifePhotoBitmapAsync(
                context = context,
                schoolId = schoolId,
                photoId = activePreview.id,
                driveFileId = activePreview.driveFileId,
                imageUrl = activePreview.resolvedImageUrl(),
                maxDimPx = 1280
            )
        }
        Dialog(
            onDismissRequest = { previewPhoto = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .padding(12.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activePreview.title.ifBlank { if (isBangla) "বিদ্যালয় কার্যক্রম" else "School Moment" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (activePreview.eventDate.isNotBlank()) {
                                Text(
                                    text = activePreview.eventDate,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (isAdmin && onDeletePhoto != null) {
                            IconButton(
                                onClick = { pendingDeletePhoto = activePreview },
                                modifier = Modifier.testTag("gallery_delete_preview_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Delete photo",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        IconButton(onClick = { previewPhoto = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close preview")
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 220.dp, max = 420.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        if (fullBitmap != null) {
                            Image(
                                bitmap = fullBitmap!!,
                                contentDescription = activePreview.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            CircularProgressIndicator()
                        }
                    }

                    if (activePreview.caption.isNotBlank()) {
                        Text(
                            text = activePreview.caption,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (activePreview.uploadedByName.isNotBlank()) {
                        Text(
                            text = if (isBangla) "আপলোড: ${activePreview.uploadedByName}" else "Uploaded by: ${activePreview.uploadedByName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    val toDelete = pendingDeletePhoto
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeletePhoto = null },
            title = { Text(if (isBangla) "ছবি মুছে ফেলবেন?" else "Delete Gallery Photo?") },
            text = { Text(toDelete.title) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePhoto?.invoke(toDelete)
                        pendingDeletePhoto = null
                        previewPhoto = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (isBangla) "মুছে ফেলুন" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePhoto = null }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun SchoolLifePhotoThumbCard(
    schoolId: String,
    photo: SchoolLifePhotoRecord,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val thumb by produceState(
        initialValue = null as androidx.compose.ui.graphics.ImageBitmap?,
        schoolId,
        photo
    ) {
        value = LocalPhotoStore.ensureSchoolLifePhotoBitmapAsync(
            context = context,
            schoolId = schoolId,
            photoId = photo.id,
            driveFileId = photo.driveFileId,
            imageUrl = photo.resolvedImageUrl(),
            maxDimPx = 420
        )
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .width(172.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("gallery_thumb_${photo.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb!!,
                        contentDescription = photo.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = photo.title.ifBlank { "School Event" },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (photo.eventDate.isNotBlank()) {
                    Text(
                        text = photo.eventDate,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
