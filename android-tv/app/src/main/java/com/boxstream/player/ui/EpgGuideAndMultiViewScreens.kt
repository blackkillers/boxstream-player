package com.boxstream.player.ui

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.boxstream.player.data.AccountProfile
import com.boxstream.player.data.BufferProfile
import com.boxstream.player.data.EpgItem
import com.boxstream.player.data.LiveChannel
import com.boxstream.player.data.LiveFormat
import com.boxstream.player.data.XtreamRepository
import com.boxstream.player.player.buildBoxStreamExoPlayer
import kotlinx.coroutines.delay

data class ProgramReminder(
    val id: String,
    val channel: LiveChannel,
    val programTitle: String,
    val startEpochSec: Long,
    val startTimeText: String
)

/**
 * Visual EPG TV Guide: Live "En ce moment" + Progress Bar + "À suivre" + 1-click StartOver + Match Reminders
 */
@Composable
internal fun EpgGuideScreen(
    profile: AccountProfile,
    xtream: XtreamRepository,
    channels: List<LiveChannel>,
    favorites: Set<String>,
    reminders: List<ProgramReminder>,
    onPlayLive: (LiveChannel) -> Unit,
    onStartOver: (LiveChannel, EpgItem) -> Unit,
    onToggleReminder: (ProgramReminder) -> Unit
) {
    val guideChannels = remember(channels, favorites) {
        val favs = channels.filter { favorites.contains("live:${it.id}") }
        val others = channels.filter { !favorites.contains("live:${it.id}") && it.hasArchive }.take(25)
        (favs + others).ifEmpty { channels.take(30) }.take(35)
    }
    val epgMap = remember { mutableStateMapOf<String, List<EpgItem>>() }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(guideChannels) {
        loading = true
        guideChannels.take(18).forEach { ch ->
            if (!epgMap.containsKey(ch.id)) {
                epgMap[ch.id] = xtream.getShortEpg(profile, ch.id)
            }
        }
        loading = false
    }

    val panelShape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 14.dp)
            .clip(panelShape)
            .background(Color.White.copy(alpha = 0.05f), panelShape)
            .border(1.dp, Color.White.copy(alpha = 0.13f), panelShape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Tv, contentDescription = null, tint = BoxColors.Gold, modifier = Modifier.size(22.dp))
                Column {
                    Text("Guide TV en direct (EPG) & StartOver", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    Text("En ce moment, progression en direct, reprise au début (StartOver) et rappels de matchs", color = BoxColors.TextSecondary, fontSize = 12.sp)
                }
            }
            if (reminders.isNotEmpty()) {
                Text(
                    "🔔 ${reminders.size} rappel(s) actif(s)",
                    color = Color.Black,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.background(BoxColors.Gold, CircleShape).padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        if (loading && epgMap.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BoxColors.Gold)
            }
        } else {
            val nowSec = System.currentTimeMillis() / 1000L
            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(guideChannels, key = { it.id }) { ch ->
                    val epg = epgMap[ch.id].orEmpty()
                    val currentProg = epg.firstOrNull { nowSec in it.startEpochSec..it.endEpochSec } ?: epg.firstOrNull()
                    val nextProg = epg.firstOrNull { it.startEpochSec > nowSec } ?: epg.getOrNull(1)
                    val progress = if (currentProg != null && currentProg.endEpochSec > currentProg.startEpochSec) {
                        ((nowSec - currentProg.startEpochSec).toFloat() / (currentProg.endEpochSec - currentProg.startEpochSec).toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Channel badge
                        Row(
                            modifier = Modifier.width(200.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AsyncImage(
                                model = ch.icon,
                                contentDescription = ch.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.45f)).padding(4.dp)
                            )
                            Text(ch.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }

                        // Current + Next program
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("EN COURS", color = Color.Black, fontSize = 9.5.sp, fontWeight = FontWeight.Black, modifier = Modifier.background(BoxColors.Gold, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
                                Text(
                                    currentProg?.let { "${it.startTimeText}–${it.endTimeText}  ${it.title}" } ?: "Programme en direct",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (progress > 0f) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = BoxColors.Gold,
                                    trackColor = Color.White.copy(alpha = 0.14f),
                                    modifier = Modifier.fillMaxWidth(0.85f).height(4.dp).clip(CircleShape)
                                )
                            }
                            if (nextProg != null) {
                                Text(
                                    "À suivre (${nextProg.startTimeText}) : ${nextProg.title}",
                                    color = BoxColors.TextSecondary,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Action buttons: Direct | StartOver | Rappel
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                modifier = Modifier
                                    .tvFocusableCard(shape = CircleShape, normalBg = BoxColors.Gold, focusedBg = Color(0xFFFFD54F), onClick = { onPlayLive(ch) })
                                    .padding(horizontal = 13.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Text("Direct", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            }
                            if (ch.hasArchive && currentProg != null && currentProg.startEpochSec > 0L) {
                                Row(
                                    modifier = Modifier
                                        .tvFocusableCard(shape = CircleShape, normalBg = Color.White.copy(alpha = 0.10f), focusedBg = BoxColors.GoldSoft, onClick = { onStartOver(ch, currentProg) })
                                        .padding(horizontal = 11.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.History, contentDescription = null, tint = BoxColors.Gold, modifier = Modifier.size(15.dp))
                                    Text("StartOver", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                }
                            }
                            if (nextProg != null && nextProg.startEpochSec > nowSec) {
                                val remId = "${ch.id}_${nextProg.startEpochSec}"
                                val hasRem = reminders.any { it.id == remId }
                                Row(
                                    modifier = Modifier
                                        .tvFocusableCard(
                                            shape = CircleShape,
                                            selected = hasRem,
                                            normalBg = if (hasRem) Color(0x3322C55E) else Color.White.copy(alpha = 0.10f),
                                            focusedBg = BoxColors.GoldSoft,
                                            onClick = {
                                                onToggleReminder(
                                                    ProgramReminder(
                                                        id = remId,
                                                        channel = ch,
                                                        programTitle = nextProg.title,
                                                        startEpochSec = nextProg.startEpochSec,
                                                        startTimeText = nextProg.startTimeText
                                                    )
                                                )
                                            }
                                        )
                                        .padding(horizontal = 11.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = if (hasRem) BoxColors.SuccessGreen else BoxColors.Gold, modifier = Modifier.size(15.dp))
                                    Text(if (hasRem) "Rappel ✓" else "Rappel", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 2-Screen Sport Multi-View on Android TV: Left/Right arrows switch audio focus instantly!
 */
@Composable
internal fun MultiViewTvScreen(
    profile: AccountProfile,
    liveFormat: LiveFormat,
    bufferProfile: BufferProfile,
    channels: List<LiveChannel>,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var leftCh by remember(channels) { mutableStateOf(channels.getOrNull(0)) }
    var rightCh by remember(channels) { mutableStateOf(channels.getOrNull(1) ?: channels.getOrNull(0)) }
    var audioSlot by remember { mutableIntStateOf(0) } // 0 = Left, 1 = Right
    var pickingSlot by remember { mutableStateOf<Int?>(null) }

    val leftPlayer = remember { buildBoxStreamExoPlayer(context, bufferProfile, compatDecoderMode = false) }
    val rightPlayer = remember { buildBoxStreamExoPlayer(context, bufferProfile, compatDecoderMode = false) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { leftPlayer.release() }
            runCatching { rightPlayer.release() }
        }
    }

    LaunchedEffect(leftCh?.id) {
        val ch = leftCh ?: return@LaunchedEffect
        val url = XtreamRepository.buildLiveUrl(profile, ch, liveFormat)
        leftPlayer.setMediaItem(MediaItem.fromUri(url))
        leftPlayer.prepare()
        leftPlayer.playWhenReady = true
    }

    LaunchedEffect(rightCh?.id) {
        val ch = rightCh ?: return@LaunchedEffect
        val url = XtreamRepository.buildLiveUrl(profile, ch, liveFormat)
        rightPlayer.setMediaItem(MediaItem.fromUri(url))
        rightPlayer.prepare()
        rightPlayer.playWhenReady = true
    }

    LaunchedEffect(audioSlot) {
        leftPlayer.volume = if (audioSlot == 0) 1f else 0f
        rightPlayer.volume = if (audioSlot == 1) 1f else 0f
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(16.dp)
            .onPreviewKeyEvent { ev ->
                val native = ev.nativeKeyEvent
                if (native.action == KeyEvent.ACTION_DOWN && pickingSlot == null) {
                    when (native.keyCode) {
                        KeyEvent.KEYCODE_DPAD_LEFT -> { audioSlot = 0; true }
                        KeyEvent.KEYCODE_DPAD_RIGHT -> { audioSlot = 1; true }
                        else -> false
                    }
                } else false
            },
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.GridView, contentDescription = null, tint = BoxColors.Gold, modifier = Modifier.size(22.dp))
                Text("Multi-Vue Sport 2 Écrans", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Text("← / → pour basculer le son", color = BoxColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CategoryPill("Changer Écran 1", false) { pickingSlot = 0 }
                CategoryPill("Changer Écran 2", false) { pickingSlot = 1 }
                CategoryPill("Quitter Multi-Vue", true) { onBack() }
            }
        }

        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(Triple(0, leftCh, leftPlayer), Triple(1, rightCh, rightPlayer)).forEach { (slot, ch, player) ->
                val activeAudio = audioSlot == slot
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .border(if (activeAudio) 3.dp else 1.dp, if (activeAudio) BoxColors.Gold else Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                ) {
                    AndroidView(
                        factory = { ctx -> PlayerView(ctx).apply { useController = false; this.player = player } },
                        update = { it.player = player },
                        modifier = Modifier.fillMaxSize()
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .background(Color.Black.copy(alpha = 0.72f), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            if (activeAudio) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                            contentDescription = null,
                            tint = if (activeAudio) BoxColors.Gold else BoxColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(ch?.name ?: "Écran ${slot + 1}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    if (pickingSlot != null) {
        val targetSlot = pickingSlot!!
        val closeFocus = remember { FocusRequester() }
        LaunchedEffect(targetSlot) { delay(120); runCatching { closeFocus.requestFocus() } }
        Dialog(onDismissRequest = { pickingSlot = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.84f)), contentAlignment = Alignment.Center) {
                val shape = RoundedCornerShape(22.dp)
                Column(
                    modifier = Modifier.width(560.dp).fillMaxHeight(0.8f).clip(shape).background(BoxColors.BgSurface, shape).border(1.dp, BoxColors.Gold.copy(alpha = 0.5f), shape).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Choisir chaîne — Écran ${targetSlot + 1}", color = BoxColors.Gold, fontWeight = FontWeight.Black, fontSize = 17.sp)
                        Box(Modifier.focusRequester(closeFocus).tvFocusableCard(shape = CircleShape, normalBg = BoxColors.Gold, onClick = { pickingSlot = null }).padding(horizontal = 14.dp, vertical = 7.dp)) {
                            Text("Fermer", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(channels.take(150), key = { it.id }) { ch ->
                            CategoryChipRow(label = ch.name, selected = (if (targetSlot == 0) leftCh?.id else rightCh?.id) == ch.id) {
                                if (targetSlot == 0) leftCh = ch else rightCh = ch
                                pickingSlot = null
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * QR Code Smartphone Remote Modal: Scan from iPhone/Android to type searches or control the TV!
 */
@Composable
internal fun QrRemoteModal(
    code: String,
    onClose: () -> Unit
) {
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(120); runCatching { closeFocus.requestFocus() } }
    val remoteUrl = "https://boxstream.stream/tv-remote?code=$code"
    val qrImageUrl = "https://api.qrserver.com/v1/create-qr-code/?size=280x280&bgcolor=ffffff&color=06070a&data=${java.net.URLEncoder.encode(remoteUrl, "UTF-8")}"

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.84f)), contentAlignment = Alignment.Center) {
            val shape = RoundedCornerShape(24.dp)
            Column(
                modifier = Modifier.width(520.dp).clip(shape).background(BoxColors.BgSurface, shape).border(1.5.dp, BoxColors.Gold.copy(alpha = 0.6f), shape).padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.QrCode2, contentDescription = null, tint = BoxColors.Gold, modifier = Modifier.size(26.dp))
                    Text("Télécommande & Clavier Smartphone", color = BoxColors.Gold, fontSize = 19.sp, fontWeight = FontWeight.Black)
                }
                Text(
                    "Scannez ce QR Code avec votre iPhone ou Android pour taper vos recherches de films/séries directement sur votre TV.",
                    color = BoxColors.TextSecondary,
                    fontSize = 13.sp
                )
                Box(
                    modifier = Modifier.size(210.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(model = qrImageUrl, contentDescription = "QR Remote", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
                Text("Code TV : $code", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                Text("boxstream.stream/tv-remote", color = BoxColors.Gold, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                Box(
                    modifier = Modifier.focusRequester(closeFocus).tvFocusableCard(shape = CircleShape, normalBg = BoxColors.Gold, onClick = onClose).padding(horizontal = 24.dp, vertical = 10.dp)
                ) {
                    Text("Fermer (la télécommande reste active)", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
            }
        }
    }
}
