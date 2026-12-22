package com.boxstream.player.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Tracks
import com.boxstream.player.data.LiveChannel
import com.boxstream.player.ui.AppStrings
import com.boxstream.player.ui.BoxColors
import com.boxstream.player.ui.tvFocusableCard
import java.util.Locale

data class TrackChoice(
    val id: String,
    val label: String,
    val selected: Boolean,
    val exoGroupIndex: Int = -1,
    val exoTrackIndex: Int = -1,
    val exoTrackGroup: Tracks.Group? = null,
    val vlcTrackId: Int = Int.MIN_VALUE
)

/** Extracts selectable audio and subtitle tracks from Media3 Tracks metadata. */
internal fun extractTrackChoices(tracks: Tracks): Pair<List<TrackChoice>, List<TrackChoice>> {
    val audios = mutableListOf<TrackChoice>()
    val subs = mutableListOf<TrackChoice>()
    tracks.groups.forEachIndexed { gIdx, group ->
        for (tIdx in 0 until group.length) {
            val fmt = group.getTrackFormat(tIdx)
            val lang = fmt.language?.uppercase(Locale.ROOT) ?: "UND"
            val name = fmt.label ?: lang
            val selected = group.isTrackSelected(tIdx)
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> audios.add(
                    TrackChoice(
                        id = "exo_audio_${gIdx}_$tIdx",
                        label = "$name (${fmt.codecs ?: "audio"})",
                        selected = selected,
                        exoGroupIndex = gIdx,
                        exoTrackIndex = tIdx,
                        exoTrackGroup = group
                    )
                )
                C.TRACK_TYPE_TEXT -> subs.add(
                    TrackChoice(
                        id = "exo_sub_${gIdx}_$tIdx",
                        label = name,
                        selected = selected,
                        exoGroupIndex = gIdx,
                        exoTrackIndex = tIdx,
                        exoTrackGroup = group
                    )
                )
            }
        }
    }
    return audios to subs
}

/** Formats milliseconds into `HH:MM:SS` or `MM:SS`. */
internal fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

/** Side drawer displaying live TV channels for quick remote zapping. */
@Composable
internal fun ZappingDrawer(
    channels: List<LiveChannel>,
    currentStreamId: String,
    strings: AppStrings,
    onSelectChannel: (LiveChannel) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(340.dp)
            .fillMaxHeight()
            .background(BoxColors.BgSurface.copy(alpha = 0.96f))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(strings.zappingTitle, color = BoxColors.Gold, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            OsdActionChip(label = "✕", onClick = onDismiss)
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(channels.take(250), key = { it.id }) { ch ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusableCard(
                            selected = ch.id == currentStreamId,
                            onClick = { onSelectChannel(ch) }
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        ch.name,
                        color = if (ch.id == currentStreamId) BoxColors.Gold else BoxColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = if (ch.id == currentStreamId) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Engine-agnostic modal dialog for selecting audio and subtitle tracks (ExoPlayer & LibVLC). */
@Composable
internal fun TrackSelectorSheet(
    strings: AppStrings,
    audioChoices: List<TrackChoice>,
    subChoices: List<TrackChoice>,
    onSelectAudio: (TrackChoice) -> Unit,
    onSelectSubtitle: (TrackChoice) -> Unit,
    onDisableSubtitles: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(420.dp)
            .background(BoxColors.BgSurface.copy(alpha = 0.97f), RoundedCornerShape(16.dp))
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.tracksAudioSub, color = BoxColors.Gold, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            OsdActionChip(label = "OK", onClick = onDismiss)
        }
        Spacer(Modifier.height(14.dp))

        if (audioChoices.isNotEmpty()) {
            Text(strings.audioTrack, color = BoxColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            LazyColumn(modifier = Modifier.height(130.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(audioChoices, key = { it.id }) { choice ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusableCard(selected = choice.selected, onClick = {
                                onSelectAudio(choice)
                                onDismiss()
                            })
                            .padding(10.dp)
                    ) {
                        Text(choice.label, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        Text(strings.subtitleTrack, color = BoxColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        LazyColumn(modifier = Modifier.height(140.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusableCard(selected = subChoices.none { it.selected }, onClick = {
                            onDisableSubtitles()
                            onDismiss()
                        })
                        .padding(10.dp)
                ) {
                    Text(strings.noSubtitles, color = Color.White, fontSize = 14.sp)
                }
            }
            items(subChoices, key = { it.id }) { choice ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusableCard(selected = choice.selected, onClick = {
                            onSelectSubtitle(choice)
                            onDismiss()
                        })
                        .padding(10.dp)
                ) {
                    Text(choice.label, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
