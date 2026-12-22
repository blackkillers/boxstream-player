package com.boxstream.player.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boxstream.player.R
import com.boxstream.player.data.AccountProfile
import com.boxstream.player.data.CatalogBundle
import com.boxstream.player.data.LiveChannel
import com.boxstream.player.data.SeriesItem
import com.boxstream.player.data.VodMovie
import com.boxstream.player.data.WatchProgress
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

@Composable
internal fun BoxStreamWordmarkRow(fontSize: Int = 24) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Image(
            painter = painterResource(R.mipmap.ic_launcher),
            contentDescription = "BoxStream",
            modifier = Modifier
                .size((fontSize + 12).dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, BoxColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("BOX", color = Color.White, fontSize = fontSize.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp)
            Text("STREAM", color = BoxColors.Gold, fontSize = fontSize.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp)
        }
        Text(
            "BÊTA",
            color = Color.Black,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier
                .background(BoxColors.Gold, CircleShape)
                .padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

/**
 * Exact Apple TV BoxStream macOS Home Hub — 1:1 UI/UX parity for Android TV & Mobile.
 * - Full-screen OLED + Gold radial glow background (no side rail)
 * - Top bar: Active status pill | Centered BOXSTREAM BÊTA logo | Search, Settings, Profiles circles
 * - Center: Large Apple TV Glass Hub Cards with dynamic gold top glow bar + 1.05x D-Pad focus lift
 * - Continue Watching strip with progress bar & timecode
 * - Bottom bar: My Favorites & Sync pills | Live Digital Clock + Date + Engine badge
 */
@Composable
internal fun HomeScreen(
    strings: AppStrings,
    profile: AccountProfile,
    catalog: CatalogBundle,
    watchProgress: List<WatchProgress>,
    favorites: Set<String>,
    isSyncing: Boolean,
    onOpenLive: (LiveChannel) -> Unit,
    onOpenMovie: (VodMovie) -> Unit,
    onOpenSeries: (SeriesItem) -> Unit,
    onResumeProgress: (WatchProgress) -> Unit,
    onNavigateTab: (NavTab) -> Unit,
    onResync: () -> Unit = {},
    onSwitchAccount: () -> Unit = {},
    topWatchedChannels: List<LiveChannel> = emptyList()
) {
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    val timeText = remember(nowMillis) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis)) }
    val dateText = remember(nowMillis) {
        SimpleDateFormat("EEEE d MMMM", Locale.FRENCH).format(Date(nowMillis))
            .replaceFirstChar { it.uppercase() }
    }

    val firstCardFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { firstCardFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1A1405), BoxColors.BgBlack, Color(0xFF070A12))
                )
            )
    ) {
        // Subtle radial BoxStream Gold ambient glow at top (matches macOS HomeBackgroundView)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(BoxColors.Gold.copy(alpha = 0.16f), Color.Transparent),
                        radius = 900f
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 36.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. TOP BAR — 3 balanced zones so centered BoxStream logo NEVER overlaps expiration pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left zone (weight 1f): Compact Account Status Pill
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    Row(
                        modifier = Modifier
                            .background(Color.White.copy(alpha = 0.08f), CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(BoxColors.SuccessGreen, CircleShape)
                        )
                        Text(
                            if (profile.isTrial) "Essai 24h" else "Actif",
                            color = BoxColors.Gold,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text("•", color = BoxColors.TextSecondary, fontSize = 11.5.sp)
                        Text(
                            profile.expDate?.let { "Exp. $it" } ?: profile.label,
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isSyncing) {
                            CircularProgressIndicator(color = BoxColors.Gold, strokeWidth = 2.dp, modifier = Modifier.size(13.dp))
                        }
                    }
                }

                // Center zone: Strictly centered BoxStream Logo + Wordmark + BÊTA
                Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    BoxStreamWordmarkRow(fontSize = 22)
                }

                // Right zone (weight 1f): Search, Settings, Profile Circles
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TopGlassIconButton(Icons.Default.Search, strings.navSearch) { onNavigateTab(NavTab.SEARCH) }
                        TopGlassIconButton(Icons.Default.Settings, strings.navSettings) { onNavigateTab(NavTab.SETTINGS) }
                        TopGlassIconButton(Icons.Default.Person, "Profils", accentGold = true) { onSwitchAccount() }
                    }
                }
            }

            // 2. CENTER: HERO APPLE TV GLASS CARDS + CONTINUE WATCHING
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    AppleTvHubCard(
                        title = strings.navLive,
                        countText = "+${catalog.liveChannels.size} Chaînes",
                        subtitle = "4K & Full HD · Media3 / LibVLC",
                        icon = Icons.Default.LiveTv,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(firstCardFocus),
                        onClick = { onNavigateTab(NavTab.LIVE) }
                    )
                    AppleTvHubCard(
                        title = strings.navMovies,
                        countText = "+${catalog.vodMovies.size} Films",
                        subtitle = "4K HDR · Cinéma & VOSTFR",
                        icon = Icons.Default.Movie,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(NavTab.MOVIES) }
                    )
                    AppleTvHubCard(
                        title = strings.navSeries,
                        countText = "+${catalog.seriesList.size} Séries",
                        subtitle = "Saisons complètes & Épisodes",
                        icon = Icons.Default.Tv,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(NavTab.SERIES) }
                    )
                    val replayCount = remember(catalog.liveChannels) { catalog.liveChannels.count { it.hasArchive } }
                    if (replayCount > 0) {
                        AppleTvHubCard(
                            title = "Replay",
                            countText = "$replayCount Chaînes",
                            subtitle = "Catch-up 7j",
                            icon = Icons.Default.History,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigateTab(NavTab.REPLAY) }
                        )
                    } else {
                        AppleTvHubCard(
                            title = strings.navFavorites,
                            countText = "${favorites.size} Favoris",
                            subtitle = "Accès rapide 1 clic",
                            icon = Icons.Default.Favorite,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigateTab(NavTab.FAVORITES) }
                        )
                    }
                }

                // Learned Top Watched Channels Strip (Personalized for this client!)
                if (topWatchedChannels.isNotEmpty() && watchProgress.isEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "⭐  Vos chaînes les plus regardées",
                            color = BoxColors.Gold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(topWatchedChannels.take(8), key = { it.id }) { ch ->
                                Box(
                                    modifier = Modifier
                                        .tvFocusableCard(
                                            shape = RoundedCornerShape(14.dp),
                                            normalBg = Color.White.copy(alpha = 0.08f),
                                            focusedBg = BoxColors.GoldSoft,
                                            onClick = { onOpenLive(ch) }
                                        )
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Text("▶  ${ch.name}", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // Continue Watching Strip (identical to macOS v2.8.0)
                if (watchProgress.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "▶  ${strings.continueWatching}",
                            color = BoxColors.Gold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(watchProgress.take(8), key = { it.key }) { wp ->
                                val frac = if (wp.durationMs > 0) (wp.positionMs.toFloat() / wp.durationMs.toFloat()).coerceIn(0f, 1f) else 0.1f
                                Column(
                                    modifier = Modifier
                                        .width(235.dp)
                                        .tvFocusableCard(
                                            shape = RoundedCornerShape(14.dp),
                                            normalBg = Color.White.copy(alpha = 0.08f),
                                            focusedBg = BoxColors.GoldSoft,
                                            onClick = { onResumeProgress(wp) }
                                        )
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            wp.title,
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            formatDurationMs(wp.positionMs),
                                            color = BoxColors.Gold,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { frac },
                                        color = BoxColors.Gold,
                                        trackColor = Color.White.copy(alpha = 0.18f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. BOTTOM BAR (Favorites & Sync pills | Live Digital Clock & Engine Badge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .tvFocusableCard(
                                shape = CircleShape,
                                normalBg = Color.White.copy(alpha = 0.08f),
                                focusedBg = BoxColors.GoldSoft,
                                onClick = { onNavigateTab(NavTab.FAVORITES) }
                            )
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Favorite, contentDescription = null, tint = BoxColors.Gold, modifier = Modifier.size(16.dp))
                        Text("${strings.navFavorites} (${favorites.size})", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Row(
                        modifier = Modifier
                            .tvFocusableCard(
                                shape = CircleShape,
                                normalBg = Color.White.copy(alpha = 0.07f),
                                focusedBg = BoxColors.GoldSoft,
                                onClick = onResync
                            )
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Synchroniser", color = BoxColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }

                // Right: Live Clock + Date + Codec Engine
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(timeText, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Light)
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(28.dp)
                            .background(Color.White.copy(alpha = 0.25f))
                    )
                    Column {
                        Text(dateText, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("${profile.activeCons ?: "0"}/${profile.maxConnections ?: "1"} écran(s)  •  v3.0 BÊTA  •  Media3 + LibVLC 4K", color = BoxColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun TopGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    accentGold: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .tvFocusableCard(
                shape = CircleShape,
                normalBg = Color.White.copy(alpha = 0.10f),
                focusedBg = BoxColors.GoldSoft,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (accentGold) BoxColors.Gold else Color.White,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun AppleTvHubCard(
    title: String,
    countText: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier
            .height(205.dp)
            .scale(if (focused) 1.05f else 1f)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.TopCenter
    ) {
        // Glass Card Surface
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        if (focused) listOf(Color(0x38FFC107), Color(0xFF141B26))
                        else listOf(Color.White.copy(alpha = 0.09f), Color.White.copy(alpha = 0.03f))
                    )
                )
                .border(
                    BorderStroke(
                        if (focused) 2.5.dp else 1.dp,
                        if (focused) BoxColors.Gold else Color.White.copy(alpha = 0.16f)
                    ),
                    shape
                )
                .padding(22.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    title,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            countText,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            subtitle,
                            color = BoxColors.TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (focused) BoxColors.Gold else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
        }

        // Dynamic Gold Top Accent Bar (identical to macOS HubGlassCard!)
        if (focused) {
            Box(
                modifier = Modifier
                    .offset(y = (-3).dp)
                    .width(92.dp)
                    .height(6.dp)
                    .background(BoxColors.Gold, CircleShape)
            )
        }
    }
}
