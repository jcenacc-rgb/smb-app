package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.NotificationCategories
import com.example.data.model.SmartNotificationItem
import com.example.ui.theme.SemanticOnPassGreenContainer
import com.example.ui.theme.SemanticPassGreen
import com.example.ui.theme.SemanticPassGreenContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotificationBellButton(
    unreadCount: Int,
    onClick: () -> Unit,
    testTag: String = "notification_bell_button",
    contentDescription: String = "Notifications"
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
    ) {
        BadgedBox(
            badge = {
                if (unreadCount > 0) {
                    Badge(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ) {
                        Text(
                            text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                            maxLines = 1
                        )
                    }
                }
            }
        ) {
            Icon(
                imageVector = if (unreadCount > 0) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                contentDescription = contentDescription,
                tint = if (unreadCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterSheet(
    notifications: List<SmartNotificationItem>,
    readIds: Set<String>,
    isBangla: Boolean,
    isGuardianMode: Boolean,
    onMarkRead: (List<String>) -> Unit,
    onMarkAllRead: () -> Unit,
    onAcknowledgeAsGuardian: (SmartNotificationItem) -> Unit = {},
    onDismiss: () -> Unit
) {
    val dateFormatter = remember(isBangla) {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
    }
    val unreadIds = remember(notifications, readIds) {
        notifications.filter { it.id.isNotBlank() && it.id !in readIds }.map { it.id }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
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
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = if (isBangla) "নোটিফিকেশন ও সতর্কবার্তা" else "Notifications & Alerts",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (unreadIds.isNotEmpty()) {
                                if (isBangla) "${unreadIds.size}টি নতুন অপঠিত বার্তা" else "${unreadIds.size} unread notification(s)"
                            } else {
                                if (isBangla) "সব বার্তা পড়া হয়েছে" else "All caught up"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (unreadIds.isNotEmpty()) {
                    TextButton(
                        onClick = onMarkAllRead,
                        modifier = Modifier.testTag("notifications_mark_all_read_button")
                    ) {
                        Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBangla) "সব পঠিত" else "Mark all read", maxLines = 1)
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("notifications_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = if (isBangla) "বন্ধ করুন" else "Close"
                    )
                }
            }

            HorizontalDivider()

            if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isBangla) "এখনো কোনো নোটিফিকেশন নেই।" else "No notifications yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(400.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notifications, key = { it.id.ifBlank { "${it.createdAtMs}_${it.titleEn}" } }) { item ->
                        val isUnread = item.id.isNotBlank() && item.id !in readIds
                        val categoryLabel = when (item.category) {
                            NotificationCategories.ACCOUNT_REQUEST ->
                                if (isBangla) "অ্যাকাউন্ট / পিন" else "Account / PIN"
                            NotificationCategories.TEACHER_EDIT ->
                                if (isBangla) "শিক্ষকের পরিবর্তন" else "Teacher Edit"
                            NotificationCategories.GUARDIAN_ACK ->
                                if (isBangla) "অভিভাবকের সম্মতি" else "Guardian Seen"
                            NotificationCategories.STUDENT_UPDATE ->
                                if (isBangla) "শিক্ষার্থী আপডেট" else "Profile Update"
                            NotificationCategories.MASTER_CONTROL ->
                                if (isBangla) "মাস্টার কন্ট্রোল" else "Master Control"
                            else ->
                                if (isBangla) "নোটিশ" else "Notice"
                        }
                        val tsMs = item.createdAtMs.takeIf { it > 0L } ?: item.appUpdatedAtMs
                        val timeText = remember(tsMs) {
                            if (tsMs > 0L) dateFormatter.format(Date(tsMs)) else ""
                        }

                        Card(
                            onClick = {
                                if (item.id.isNotBlank() && isUnread) {
                                    onMarkRead(listOf(item.id))
                                }
                            },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isUnread) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                }
                            ),
                            border = if (isUnread) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) else null,
                            shape = RoundedCornerShape(14.dp),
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
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (isUnread) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.error,
                                                shape = CircleShape,
                                                modifier = Modifier.size(8.dp)
                                            ) {}
                                        }
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = categoryLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (timeText.isNotBlank()) {
                                        Text(
                                            text = timeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Text(
                                    text = item.title(isBangla),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold
                                )
                                val bodyStr = item.body(isBangla)
                                if (bodyStr.isNotBlank()) {
                                    Text(
                                        text = bodyStr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (isGuardianMode &&
                                    (item.category == NotificationCategories.NOTICE ||
                                        item.category == NotificationCategories.STUDENT_UPDATE)
                                ) {
                                    if (item.acknowledgedByGuardian) {
                                        Surface(
                                            color = SemanticPassGreenContainer,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = SemanticPassGreen,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = if (isBangla) "আপনি এটি দেখেছেন ✓" else "Seen & Acknowledged ✓",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = SemanticOnPassGreenContainer
                                                )
                                            }
                                        }
                                    } else {
                                        Button(
                                            onClick = { onAcknowledgeAsGuardian(item) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = SemanticPassGreen,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("ack_notif_${item.id}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = if (isBangla) "মেসেজটি দেখেছি ও বুঝেছি (Acknowledge)" else "Message Seen & Understood (Acknowledge)",
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                } else if (!isGuardianMode && item.acknowledgedByGuardian) {
                                    Text(
                                        text = if (isBangla) "✓ অভিভাবক দেখেছেন: ${item.acknowledgedByName}" else "✓ Seen by Guardian: ${item.acknowledgedByName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SemanticPassGreen,
                                        fontWeight = FontWeight.SemiBold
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
