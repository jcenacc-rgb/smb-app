package com.example.ui.commandcenter

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Minimize
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

enum class CommandLayoutPreset {
    AUTO_TILE,
    COMMAND_SPREAD
}

data class CommandWindowFrame(
    val slotIndex: Int,
    val xDp: Float,
    val yDp: Float,
    val widthDp: Float,
    val heightDp: Float,
    val zIndex: Float,
    val isMinimized: Boolean = false
)

/**
 * Computes crisp 5-window coordinates for both **Auto-Tile** (neat bento desktop grid:
 * 3 top windows + 2 wide bottom windows) and **Command Spread** (cinematic overlapping
 * fan/cascade deck for Samsung DeX / external TVs & projectors).
 */
fun computeFiveWindowLayout(
    preset: CommandLayoutPreset,
    containerWidthDp: Float,
    containerHeightDp: Float,
    existing: List<CommandWindowFrame>? = null
): List<CommandWindowFrame> {
    val safeW = containerWidthDp.coerceAtLeast(360f)
    val safeH = containerHeightDp.coerceAtLeast(300f)
    val gap = 10f
    val pad = 10f
    val innerW = (safeW - pad * 2f).coerceAtLeast(320f)
    val innerH = (safeH - pad * 2f).coerceAtLeast(260f)

    return when (preset) {
        CommandLayoutPreset.AUTO_TILE -> {
            val isWide = safeW >= 900f
            if (isWide) {
                val topH = (innerH - gap) * 0.50f
                val botH = (innerH - gap) * 0.50f
                val topCardW = (innerW - gap * 2f) / 3f
                val botCardW = (innerW - gap) / 2f
                listOf(
                    CommandWindowFrame(0, pad, pad, topCardW, topH, zIndex = 1f),
                    CommandWindowFrame(1, pad + topCardW + gap, pad, topCardW, topH, zIndex = 2f),
                    CommandWindowFrame(2, pad + (topCardW + gap) * 2f, pad, topCardW, topH, zIndex = 3f),
                    CommandWindowFrame(3, pad, pad + topH + gap, botCardW, botH, zIndex = 4f),
                    CommandWindowFrame(4, pad + botCardW + gap, pad + topH + gap, botCardW, botH, zIndex = 5f)
                )
            } else {
                // Compact tablet/phone fallback: 2 columns + full-width bottom card
                val colW = (innerW - gap) / 2f
                val rowH = (innerH - gap * 2f) / 3f
                listOf(
                    CommandWindowFrame(0, pad, pad, colW, rowH, zIndex = 1f),
                    CommandWindowFrame(1, pad + colW + gap, pad, colW, rowH, zIndex = 2f),
                    CommandWindowFrame(2, pad, pad + rowH + gap, colW, rowH, zIndex = 3f),
                    CommandWindowFrame(3, pad + colW + gap, pad + rowH + gap, colW, rowH, zIndex = 4f),
                    CommandWindowFrame(4, pad, pad + (rowH + gap) * 2f, innerW, rowH, zIndex = 5f)
                )
            }
        }

        CommandLayoutPreset.COMMAND_SPREAD -> {
            val cardW = (innerW * 0.44f).coerceIn(300f, 540f)
            val cardH = (innerH * 0.62f).coerceIn(250f, 440f)
            val stepX = ((innerW - cardW) / 4f).coerceAtLeast(24f)
            val maxY = (innerH - cardH).coerceAtLeast(16f)
            val ys = listOf(
                pad + maxY * 0.08f,
                pad + maxY * 0.56f,
                pad + maxY * 0.18f,
                pad + maxY * 0.68f,
                pad + maxY * 0.34f
            )
            val preservedOrder = existing?.map { it.slotIndex to it.zIndex }?.toMap().orEmpty()
            (0..4).map { idx ->
                CommandWindowFrame(
                    slotIndex = idx,
                    xDp = (pad + stepX * idx).coerceAtMost(safeW - cardW - pad).coerceAtLeast(pad),
                    yDp = ys[idx],
                    widthDp = cardW,
                    heightDp = cardH,
                    zIndex = preservedOrder[idx] ?: (idx + 1f),
                    isMinimized = false
                )
            }
        }
    }
}

@Composable
fun FloatingCommandWindow(
    title: String,
    badgeText: String,
    frame: CommandWindowFrame,
    isFocused: Boolean,
    isBangla: Boolean,
    isDragging: Boolean,
    canSwapWidget: Boolean,
    onBringToFront: () -> Unit,
    onDragDelta: (dxDp: Float, dyDp: Float) -> Unit,
    onDragStateChange: (Boolean) -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    onSwapWidget: () -> Unit,
    modifier: Modifier = Modifier,
    headerExtra: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val springSpec = spring<Dp>(
        dampingRatio = 0.82f,
        stiffness = Spring.StiffnessMediumLow
    )
    val animX by animateDpAsState(targetValue = frame.xDp.dp, animationSpec = springSpec, label = "winX_${frame.slotIndex}")
    val animY by animateDpAsState(targetValue = frame.yDp.dp, animationSpec = springSpec, label = "winY_${frame.slotIndex}")
    val animW by animateDpAsState(targetValue = frame.widthDp.dp, animationSpec = springSpec, label = "winW_${frame.slotIndex}")
    val animH by animateDpAsState(targetValue = frame.heightDp.dp, animationSpec = springSpec, label = "winH_${frame.slotIndex}")

    val targetX = if (isDragging) frame.xDp.dp else animX
    val targetY = if (isDragging) frame.yDp.dp else animY
    val borderColor = if (isFocused) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
    }

    Surface(
        modifier = modifier
            .offset {
                IntOffset(
                    x = with(density) { targetX.roundToPx() },
                    y = with(density) { targetY.roundToPx() }
                )
            }
            .width(animW)
            .height(animH)
            .zIndex(frame.zIndex)
            .shadow(
                elevation = if (isFocused) 12.dp else 4.dp,
                shape = RoundedCornerShape(16.dp),
                ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
            )
            .pointerInput(frame.slotIndex) {
                detectTapGestures(onPress = { onBringToFront() })
            }
            .testTag("cmd_window_slot_${frame.slotIndex}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.98f),
        border = BorderStroke(if (isFocused) 2.dp else 1.dp, borderColor),
        tonalElevation = if (isFocused) 3.dp else 1.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Draggable Window Chrome Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (isFocused) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f)
                        }
                    )
                    .pointerInput(frame.slotIndex) {
                        detectDragGestures(
                            onDragStart = {
                                onBringToFront()
                                onDragStateChange(true)
                            },
                            onDragEnd = { onDragStateChange(false) },
                            onDragCancel = { onDragStateChange(false) },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val dx = dragAmount.x / density.density
                                val dy = dragAmount.y / density.density
                                onDragDelta(dx, dy)
                            }
                        )
                    }
                    .padding(start = 10.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Window status dot
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (isFocused) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline
                        )
                )
                Spacer(Modifier.width(7.dp))
                Column(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (badgeText.isNotBlank()) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (headerExtra != null) {
                    headerExtra()
                }
                if (canSwapWidget) {
                    IconButton(
                        onClick = {
                            onBringToFront()
                            onSwapWidget()
                        },
                        modifier = Modifier.testTag("cmd_win_swap_${frame.slotIndex}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = if (isBangla) "উইজেট বদলান" else "Swap Widget",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onMinimize,
                    modifier = Modifier.testTag("cmd_win_minimize_${frame.slotIndex}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Minimize,
                        contentDescription = if (isBangla) "মিনিমাইজ" else "Minimize",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = {
                        onBringToFront()
                        onMaximize()
                    },
                    modifier = Modifier.testTag("cmd_win_maximize_${frame.slotIndex}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = if (isBangla) "ম্যাক্সিমাইজ" else "Maximize",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Content body
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
fun MaximizedSpotlightChrome(
    title: String,
    subtitle: String,
    isBangla: Boolean,
    onRestore: () -> Unit,
    headerExtra: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp)
            .zIndex(99f)
            .testTag("cmd_maximized_spotlight"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
        tonalElevation = 4.dp,
        shadowElevation = 16.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                    .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (headerExtra != null) {
                    headerExtra()
                }
                FilledTonalButton(
                    onClick = onRestore,
                    modifier = Modifier.testTag("cmd_spotlight_restore_button")
                ) {
                    Icon(Icons.Rounded.CloseFullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBangla) "গ্রিডে ফিরুন" else "Restore Grid")
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
fun CommandCenterTaskbarDock(
    isBangla: Boolean,
    singleStudentMode: Boolean,
    minimizedSlots: List<Pair<Int, String>>,
    onCommandSpread: () -> Unit,
    onAutoTile: () -> Unit,
    onOpenWidgetsCustomizer: () -> Unit,
    onToggleSingleStudentMode: () -> Unit,
    onRestoreMinimized: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.98f),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onCommandSpread,
                modifier = Modifier.testTag("cmd_taskbar_spread_button")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isBangla) "✨ কমান্ড স্প্রেড" else "✨ Command Spread", maxLines = 1)
            }
            FilledTonalButton(
                onClick = onAutoTile,
                modifier = Modifier.testTag("cmd_taskbar_tile_button")
            ) {
                Icon(Icons.Rounded.GridView, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isBangla) "⊞ অটো-সাজান" else "⊞ Auto-Tile", maxLines = 1)
            }
            OutlinedButton(
                onClick = onOpenWidgetsCustomizer,
                modifier = Modifier.testTag("cmd_taskbar_widgets_button")
            ) {
                Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isBangla) "🧩 উইজেট ও কাস্টমাইজার" else "🧩 Widgets & Customizer", maxLines = 1)
            }
            if (singleStudentMode) {
                FilledTonalButton(
                    onClick = onToggleSingleStudentMode,
                    modifier = Modifier.testTag("cmd_taskbar_single_student_button")
                ) {
                    Icon(Icons.Rounded.PersonSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBangla) "👤 একক শিক্ষার্থী: চালু" else "👤 Student Spotlight: ON", maxLines = 1)
                }
            } else {
                OutlinedButton(
                    onClick = onToggleSingleStudentMode,
                    modifier = Modifier.testTag("cmd_taskbar_single_student_button")
                ) {
                    Icon(Icons.Rounded.PersonSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBangla) "👤 একক শিক্ষার্থী মোড" else "👤 Single-Student Mode", maxLines = 1)
                }
            }

            if (minimizedSlots.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isBangla) "মিনিমাইজড:" else "Minimized:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                minimizedSlots.forEach { (slotIdx, label) ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clickable { onRestoreMinimized(slotIdx) }
                            .testTag("cmd_taskbar_restore_$slotIdx")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.DashboardCustomize, contentDescription = null, modifier = Modifier.size(15.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
