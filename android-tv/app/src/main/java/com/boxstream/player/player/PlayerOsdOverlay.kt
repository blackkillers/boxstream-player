package com.boxstream.player.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boxstream.player.data.AspectMode
import com.boxstream.player.data.EpgItem
import com.boxstream.player.data.LiveFormat
import com.boxstream.player.data.PlayableRequest
import com.boxstream.player.ui.AppStrings
import com.boxstream.player.ui.BoxColors
import com.boxstream.player.ui.tvFocusableCard

/** Playback failure overlay offering Retry, External Player (VLC), and Back actions. */
@Composable
internal fun PlayerErrorOverlay(
    errorMessage: String,
    openInVlcLabel: String,
    onRetry: () -> Unit,
    onOpenVlc: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(BoxColors.BgSurface.copy(alpha = 0.94f), RoundedCornerShape(16.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(errorMessage, color = BoxColors.DangerRed, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OsdActionChip(label = "Retry", onClick = onRetry)
            OsdActionChip(label = openInVlcLabel, onClick = onOpenVlc)
            OsdActionChip(label = "Retour", onClick = onBack)
        }
    }
}

/** Full OSD top/bottom playback controls overlay for TV D-Pad and touchscreens. */
@Composable
internal fun PlayerOsdOverlay(
    request: PlayableRequest,
    strings: AppStrings,
    epgList: List<EpgItem>,
    videoResolution: String,
    isFavorite: Boolean,
    isPlaying: Boolean,
    currentPosMs: Long,
    durationMs: Long,
    liveFormat: LiveFormat,
    aspectMode: AspectMode,
    useVlcEngine: Boolean,
    hasChannels: Boolean,
    hasTrackChoices: Boolean,
    hasNextEpisode: Boolean,
    osdPlayFocus: FocusRequester,
    onBack: () -> Unit,
    onUserInteraction: () -> Unit = {},
    onToggleFavorite: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekDelta: (Long) -> Unit,
    onZapRelative: (Int) -> Unit,
    onOpenZapping: () -> Unit,
    onSwitchLiveFormat: () -> Unit,
    onToggleEngine: () -> Unit,
    onNextEpisode: (() -> Unit)?,
    onOpenTracks: () -> Unit,
    onCycleAspectMode: () -> Unit,
    onOpenVlc: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Top Bar (consumes background taps so touching near buttons never hides OSD)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.88f), Color.Transparent)))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onUserInteraction
                )
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(44.dp).tvFocusableCard(shape = CircleShape, onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = request.title,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val nowEpg = epgList.firstOrNull()
                val subLine = when {
                    nowEpg != null && nowEpg.title.isNotBlank() -> "${nowEpg.startTimeText}-${nowEpg.endTimeText} • ${nowEpg.title}"
                    !request.subtitle.isNullOrBlank() -> request.subtitle
                    else -> null
                }
                if (!subLine.isNullOrBlank()) {
                    Text(
                        text = subLine,
                        color = BoxColors.Gold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (videoResolution.isNotBlank()) {
                Text(
                    text = videoResolution,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .background(BoxColors.Gold, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Spacer(Modifier.width(10.dp))
            }
            Box(
                modifier = Modifier.size(44.dp).tvFocusableCard(shape = CircleShape, onClick = onToggleFavorite),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = strings.favorite,
                    tint = if (isFavorite) BoxColors.Gold else Color.White
                )
            }
        }

        // Bottom Bar (consumes background taps + horizontally scrollable action chips so buttons are ALWAYS clickable on phones & TVs)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.92f))))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onUserInteraction
                )
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            if (request.type != "live" && durationMs > 0L) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(formatMs(currentPosMs), color = Color.White, fontSize = 13.sp)
                    Slider(
                        value = (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                        onValueChange = { frac -> onSeekTo((frac * durationMs).toLong()) },
                        colors = SliderDefaults.colors(
                            thumbColor = BoxColors.Gold,
                            activeTrackColor = BoxColors.Gold,
                            inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                    )
                    Text(formatMs(durationMs), color = BoxColors.TextSecondary, fontSize = 13.sp)
                }
            } else if (request.type == "live") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                    Box(modifier = Modifier.size(9.dp).background(BoxColors.DangerRed, CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text("EN DIRECT • ${liveFormat.name}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (request.type == "live") {
                    OsdIconBtn(Icons.Default.SkipPrevious, "Ch-") { onZapRelative(-1) }
                } else {
                    OsdIconBtn(Icons.Default.Replay10, "-15s") { onSeekDelta(-15_000L) }
                }

                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .focusRequester(osdPlayFocus)
                        .tvFocusableCard(shape = CircleShape, selected = true, onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = BoxColors.Gold,
                        modifier = Modifier.size(30.dp)
                    )
                }

                if (request.type == "live") {
                    OsdIconBtn(Icons.Default.SkipNext, "Ch+") { onZapRelative(1) }
                } else {
                    OsdIconBtn(Icons.Default.Forward10, "+15s") { onSeekDelta(15_000L) }
                }

                Spacer(Modifier.width(8.dp))

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (request.type == "live" && hasChannels) {
                        OsdActionChip(Icons.AutoMirrored.Filled.List, strings.zappingTitle, onOpenZapping)
                        OsdActionChip(
                            Icons.Default.Tune,
                            if (liveFormat == LiveFormat.HLS) "HLS → TS" else "TS → HLS",
                            onSwitchLiveFormat
                        )
                    }

                    if (request.type == "series" && hasNextEpisode && onNextEpisode != null) {
                        OsdActionChip(Icons.Default.SkipNext, strings.nextEpisode, onNextEpisode)
                    }

                    if (hasTrackChoices) {
                        OsdActionChip(Icons.Default.ClosedCaption, strings.tracksAudioSub, onOpenTracks)
                    }

                    OsdActionChip(Icons.Default.Tune, if (useVlcEngine) "Moteur: VLC" else "Moteur: Exo", onToggleEngine)
                    OsdActionChip(Icons.Default.AspectRatio, aspectMode.name, onCycleAspectMode)
                    OsdActionChip(Icons.AutoMirrored.Filled.OpenInNew, "Externe", onOpenVlc)
                }
            }
        }
    }
}

@Composable
internal fun OsdIconBtn(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(44.dp).tvFocusableCard(shape = CircleShape, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
internal fun OsdActionChip(icon: ImageVector? = null, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .tvFocusableCard(shape = RoundedCornerShape(10.dp), onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = label, tint = BoxColors.Gold, modifier = Modifier.size(16.dp))
        }
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
