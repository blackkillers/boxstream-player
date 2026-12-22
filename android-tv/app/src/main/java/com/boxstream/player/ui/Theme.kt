package com.boxstream.player.ui

import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object BoxColors {
    val BgBlack = Color(0xFF06070A)
    val BgSurface = Color(0xFF10131A)
    val BgCard = Color(0xFF161A23)
    val BgElevated = Color(0xFF1F2430)
    val Gold = Color(0xFFFFC107)
    val GoldSoft = Color(0x33FFC107)
    val TextPrimary = Color(0xFFF5F7FA)
    val TextSecondary = Color(0xFF9CA3AF)
    val BorderSubtle = Color(0xFF252A36)
    val SuccessGreen = Color(0xFF22C55E)
    val DangerRed = Color(0xFFEF4444)
}

private val BoxDarkScheme = darkColorScheme(
    primary = BoxColors.Gold,
    onPrimary = Color.Black,
    secondary = BoxColors.Gold,
    onSecondary = Color.Black,
    background = BoxColors.BgBlack,
    onBackground = BoxColors.TextPrimary,
    surface = BoxColors.BgSurface,
    onSurface = BoxColors.TextPrimary,
    surfaceVariant = BoxColors.BgCard,
    onSurfaceVariant = BoxColors.TextSecondary,
    error = BoxColors.DangerRed,
    onError = Color.White
)

@Composable
fun BoxStreamTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BoxDarkScheme,
        content = content
    )
}

/**
 * TV D-Pad & Touch unified focusable modifier:
 * Shows a high-contrast 3dp gold border + subtle 1.03x zoom when focused by a TV remote.
 * Supports optional long-press OK (DPAD_CENTER/ENTER) & MENU key for context menus on TV boxes.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.tvFocusableCard(
    shape: Shape = RoundedCornerShape(12.dp),
    selected: Boolean = false,
    normalBg: Color = BoxColors.BgCard,
    focusedBg: Color = BoxColors.BgElevated,
    borderWidth: Dp = 2.5.dp,
    scaleOnFocus: Float = 1.03f,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    var longPressTriggered by remember { mutableStateOf(false) }
    val borderColor = when {
        focused -> BoxColors.Gold
        selected -> BoxColors.Gold.copy(alpha = 0.65f)
        else -> BoxColors.BorderSubtle
    }
    val bgColor = when {
        focused -> focusedBg
        selected -> BoxColors.GoldSoft
        else -> normalBg
    }
    val keyModifier = if (onLongClick != null) {
        Modifier.onPreviewKeyEvent { keyEvent ->
            val native = keyEvent.nativeKeyEvent
            if (RemoteKeyMapper.isMenuOrInfoKey(native.keyCode) && native.action == KeyEvent.ACTION_DOWN && native.repeatCount == 0) {
                onLongClick()
                return@onPreviewKeyEvent true
            }
            if (RemoteKeyMapper.isConfirmKey(native.keyCode)) {
                if (native.action == KeyEvent.ACTION_DOWN && (native.isLongPress || native.repeatCount == 5)) {
                    if (!longPressTriggered) {
                        longPressTriggered = true
                        onLongClick()
                    }
                    return@onPreviewKeyEvent true
                }
                if (native.action == KeyEvent.ACTION_UP && longPressTriggered) {
                    longPressTriggered = false
                    return@onPreviewKeyEvent true
                }
            }
            false
        }
    } else {
        Modifier
    }
    this
        .scale(if (focused) scaleOnFocus else 1f)
        .clip(shape)
        .background(bgColor, shape)
        .border(BorderStroke(if (focused) borderWidth else 1.dp, borderColor), shape)
        .onFocusChanged { focused = it.isFocused || it.hasFocus }
        .then(keyModifier)
        .then(
            if (onLongClick != null) {
                Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
            } else {
                Modifier.clickable(onClick = onClick)
            }
        )
}
