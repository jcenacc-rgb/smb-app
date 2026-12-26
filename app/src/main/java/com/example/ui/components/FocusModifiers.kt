package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Ensures any focused TextField smoothly scrolls above the soft/floating keyboard and bottom
 * action bars after IME insets or layout changes settle, keeping the field and any chip below
 * completely visible.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.bringIntoViewOnFocus(recheckKey: Any? = null): Modifier = composed {
    val requester = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(isFocused, recheckKey) {
        if (isFocused) {
            delay(240L)
            val extraBottomPx = with(density) { 64.dp.toPx() }
            val rect = Rect(
                left = 0f,
                top = 0f,
                right = size.width.toFloat().coerceAtLeast(1f),
                bottom = (size.height.toFloat() + extraBottomPx).coerceAtLeast(1f)
            )
            runCatching { requester.bringIntoView(rect) }
        }
    }

    this
        .onSizeChanged { size = it }
        .bringIntoViewRequester(requester)
        .onFocusEvent { state -> isFocused = state.isFocused }
}

