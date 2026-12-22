package com.boxstream.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.delay
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.boxstream.player.data.AccountProfile
import com.boxstream.player.data.CategoryItem
import com.boxstream.player.data.EpgItem
import com.boxstream.player.data.LiveChannel
import com.boxstream.player.data.LiveFormat
import com.boxstream.player.data.PlayerSettings
import com.boxstream.player.data.XtreamRepository

private fun formatReplayDayLabel(dayKey: String): String {
    if (dayKey.length < 10) return dayKey
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = parser.parse(dayKey) ?: return dayKey
        val today = Calendar.getInstance()
        val target = Calendar.getInstance().apply { time = parsed }
        val todayKey = parser.format(today.time)
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayKey = parser.format(yesterday.time)
        when (dayKey) {
            todayKey -> "Aujourd'hui"
            yesterdayKey -> "Hier"
            else -> SimpleDateFormat("EEE d MMM", Locale.FRENCH).format(target.time)
                .replaceFirstChar { it.uppercase() }
        }
    } catch (_: Exception) {
        dayKey
    }
}

/**
 * Replay (Catch-up 7j) Screen — Step 1: Choose Channel -> Step 2: Choose Date -> Step 3: Visual Program Poster Cards
 */
@Composable
internal fun ReplayScreen(
    profile: AccountProfile,
    xtream: XtreamRepository,
    categories: List<CategoryItem>,
    replayChannels: List<LiveChannel>,
    catalogPosterIndex: Map<String, String> = emptyMap(),
    onLongClickChannel: (LiveChannel) -> Unit = {},
    onPlayReplay: (LiveChannel, EpgItem) -> Unit
) {
    val replayCatIds = remember(replayChannels) { replayChannels.map { it.categoryId }.toSet() }
    val replayCategories = remember(categories, replayCatIds) {
        categories.filter { replayCatIds.contains(it.id) }.sortedBy { cat ->
            val n = cat.name.lowercase()
            when {
                n.contains("fr") || n.contains("france") || n.contains("français") -> 0
                n.contains("il") || n.contains("israel") || n.contains("hebrew") -> 1
                n.contains("sport") || n.contains("foot") || n.contains("bein") -> 2
                else -> 3
            }
        }
    }
    var selectedCatId by remember(replayCategories) {
        mutableStateOf(replayCategories.firstOrNull()?.id ?: "ALL")
    }
    val filteredChannels = remember(replayChannels, selectedCatId) {
        if (selectedCatId == "ALL") replayChannels else replayChannels.filter { it.categoryId == selectedCatId }
    }
    var selectedChannel by remember(filteredChannels) { mutableStateOf(filteredChannels.firstOrNull()) }
    var programs by remember { mutableStateOf<List<EpgItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }

    LaunchedEffect(selectedChannel?.id) {
        val ch = selectedChannel ?: return@LaunchedEffect
        loading = true
        programs = xtream.getReplayEpgTable(profile, ch.id)
        loading = false
    }

    val availableDays = remember(programs) {
        programs.map { it.dayKey }.filter { it.isNotBlank() }.distinct().sortedDescending()
    }
    var selectedDay by remember(selectedChannel?.id, availableDays) {
        mutableStateOf(availableDays.firstOrNull().orEmpty())
    }
    val dayPrograms = remember(programs, selectedDay) {
        if (selectedDay.isBlank()) programs else programs.filter { it.dayKey == selectedDay }
    }

    val panelShape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Step 0 (Far Left): Vertical Country & Category Sidebar (exact same layout as Live TV / Movies / Series!)
        if (replayCategories.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .width(230.dp)
                    .fillMaxHeight()
                    .clip(panelShape)
                    .background(Color.White.copy(alpha = 0.05f), panelShape)
                    .border(1.dp, Color.White.copy(alpha = 0.13f), panelShape)
                    .padding(12.dp)
            ) {
                Text(
                    "PAYS & CATÉGORIES",
                    color = BoxColors.Gold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.1.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
                Spacer(Modifier.height(4.dp))
                LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    item {
                        CategoryChipRow(label = "🌍  Toutes (${replayChannels.size})", selected = selectedCatId == "ALL") {
                            selectedCatId = "ALL"
                        }
                    }
                    items(replayCategories, key = { it.id }) { cat ->
                        CategoryChipRow(
                            label = "${categoryEmojiPrefix(cat.name)} ${cat.name}",
                            selected = selectedCatId == cat.id
                        ) { selectedCatId = cat.id }
                    }
                }
            }
        }

        // Step 1 (Middle): Replay Channels Panel
        Column(
            modifier = Modifier
                .width(240.dp)
                .fillMaxHeight()
                .clip(panelShape)
                .background(Color.White.copy(alpha = 0.05f), panelShape)
                .border(1.dp, Color.White.copy(alpha = 0.13f), panelShape)
                .padding(12.dp)
        ) {
            Text(
                "CHAÎNES REPLAY (${filteredChannels.size})",
                color = BoxColors.Gold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.1.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
            Spacer(Modifier.height(4.dp))
            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                items(filteredChannels, key = { it.id }) { ch ->
                    val sel = selectedChannel?.id == ch.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusableCard(
                                shape = RoundedCornerShape(12.dp),
                                selected = sel,
                                normalBg = if (sel) BoxColors.Gold else Color.Transparent,
                                focusedBg = if (sel) BoxColors.Gold else Color.White.copy(alpha = 0.12f),
                                onLongClick = { onLongClickChannel(ch) },
                                onClick = { selectedChannel = ch }
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        if (!ch.icon.isNullOrBlank()) {
                            AsyncImage(
                                model = ch.icon,
                                contentDescription = ch.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black.copy(alpha = 0.4f))
                                    .padding(2.dp)
                            )
                        }
                        Text(
                            ch.name,
                            color = if (sel) Color.Black else Color.White,
                            fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (ch.archiveDurationDays > 0) {
                            Text(
                                "${ch.archiveDurationDays}j",
                                color = if (sel) Color.Black.copy(alpha = 0.75f) else BoxColors.Gold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }

        // Step 2 & 3 (Right): Date Selector + Visual Program Poster Grid
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(panelShape)
                .background(Color.White.copy(alpha = 0.05f), panelShape)
                .border(1.dp, Color.White.copy(alpha = 0.13f), panelShape)
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!selectedChannel?.icon.isNullOrBlank()) {
                    AsyncImage(
                        model = selectedChannel?.icon,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(4.dp)
                    )
                } else {
                    Icon(Icons.Default.History, contentDescription = null, tint = BoxColors.Gold, modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        selectedChannel?.name ?: "Sélectionnez une chaîne Replay",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "2. Choisissez une date puis un programme à revoir",
                        color = BoxColors.TextSecondary,
                        fontSize = 11.5.sp
                    )
                }
            }

            if (availableDays.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(availableDays, key = { it }) { dayKey ->
                        val active = dayKey == selectedDay
                        Row(
                            modifier = Modifier
                                .tvFocusableCard(
                                    shape = CircleShape,
                                    selected = active,
                                    normalBg = if (active) BoxColors.Gold else Color.White.copy(alpha = 0.08f),
                                    focusedBg = BoxColors.Gold,
                                    onClick = { selectedDay = dayKey }
                                )
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = if (active) Color.Black else BoxColors.Gold,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                formatReplayDayLabel(dayKey),
                                color = if (active) Color.Black else Color.White,
                                fontWeight = if (active) FontWeight.Black else FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BoxColors.Gold)
                }
                dayPrograms.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Aucun programme Replay disponible pour cette date.",
                        color = BoxColors.TextSecondary,
                        fontSize = 14.sp
                    )
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(dayPrograms, key = { "${it.id}_${it.startEpochSec}" }) { prog ->
                        val ch = selectedChannel ?: return@items
                        ReplayProgramPosterCard(
                            channel = ch,
                            program = prog,
                            xtream = xtream,
                            catalogPosterIndex = catalogPosterIndex,
                            onClick = { onPlayReplay(ch, prog) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplayProgramPosterCard(
    channel: LiveChannel,
    program: EpgItem,
    xtream: XtreamRepository,
    catalogPosterIndex: Map<String, String>,
    onClick: () -> Unit
) {
    var posterUrl by remember(program.title) { mutableStateOf<String?>(null) }
    LaunchedEffect(program.title) {
        posterUrl = xtream.resolveReplayPosterUrl(program.title, catalogPosterIndex)
    }
    val durMin = if (program.endEpochSec > program.startEpochSec) {
        ((program.endEpochSec - program.startEpochSec) / 60L).toInt()
    } else 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusableCard(
                shape = RoundedCornerShape(16.dp),
                normalBg = Color.White.copy(alpha = 0.06f),
                focusedBg = BoxColors.GoldSoft,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.55f)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF1F1908), Color(0xFF121622), Color(0xFF0A0D14))
                    )
                )
        ) {
            if (!posterUrl.isNullOrBlank()) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = program.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (!channel.icon.isNullOrBlank()) {
                AsyncImage(
                    model = channel.icon,
                    contentDescription = channel.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(64.dp)
                )
            }
            // Subtle bottom scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
            )
            // Time pill
            Text(
                if (program.timeOnlyText.isNotBlank()) "${program.timeOnlyText} - ${program.endTimeText}" else program.startTimeText,
                color = Color.Black,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .background(BoxColors.Gold, RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            )
            if (durMin > 0) {
                Text(
                    "${durMin} min",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.68f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(28.dp)
                    .background(BoxColors.Gold, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
            }
        }
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                program.title,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (program.description.isNotBlank()) {
                Text(
                    program.description,
                    color = BoxColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Post-OTA "What's New" Glass Popup — automatically shown once after an app update!
 */
@Composable
internal fun WhatsNewModal(
    versionName: String,
    onDismiss: () -> Unit
) {
    val btnFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(120); runCatching { btnFocus.requestFocus() } }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.82f)),
            contentAlignment = Alignment.Center
        ) {
        val shape = RoundedCornerShape(26.dp)
        Column(
            modifier = Modifier
                .width(640.dp)
                .clip(shape)
                .background(BoxColors.BgSurface, shape)
                .border(1.5.dp, BoxColors.Gold.copy(alpha = 0.65f), shape)
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("✨ Nouveautés BoxStream v$versionName", color = BoxColors.Gold, fontSize = 22.sp, fontWeight = FontWeight.Black)
            }
            Text("Merci d'avoir mis à jour votre application ! Voici ce qui est nouveau :", color = BoxColors.TextSecondary, fontSize = 13.5.sp)

            listOf(
                "✨ Navigation encore plus fluide et rapide sur votre téléviseur",
                "⏮️ Replay 7 jours organisé par catégorie, chaîne et date avec affiches automatiques",
                "🎬 Fiches Films & Séries enrichies (résumé, casting, durée, bande-annonce)",
                "⭐ Appui long sur OK : ajoutez aux Favoris ou masquez une chaîne/un contenu en 1 clic",
                "🎮 Télécommande optimisée (Retour, Lecture/Pause, Zapping) et reprise automatique"
            ).forEach { line ->
                Text(line, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }

            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Box(
                    modifier = Modifier
                        .focusRequester(btnFocus)
                        .tvFocusableCard(
                            shape = CircleShape,
                            normalBg = BoxColors.Gold,
                            focusedBg = Color(0xFFFFD54F),
                            onClick = onDismiss
                        )
                        .padding(horizontal = 26.dp, vertical = 12.dp)
                ) {
                    Text("C'est parti !", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 14.sp)
                }
            }
        }
    }
    }
}

/**
 * First-Launch Smart Personalization Onboarding Wizard (3 quick steps for TV remote!)
 */
@Composable
internal fun OnboardingPersonalizationModal(
    settings: PlayerSettings,
    onComplete: (PlayerSettings) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var selectedRegions by remember { mutableStateOf(settings.preferredRegions.ifEmpty { setOf("FR", "IL") }) }
    var hideAdult by remember { mutableStateOf(settings.hideAdultCategories) }
    var liveFormat by remember { mutableStateOf(settings.liveFormat) }

    val regionChoices = listOf(
        "FR" to "🇫🇷 France",
        "IL" to "🇮🇱 Israël",
        "SPORT" to "⚽ Sport Live",
        "UK" to "🇬🇧 UK",
        "US" to "🇺🇸 USA",
        "ENFANTS" to "🧸 Enfants / Famille",
        "4K" to "🎬 Cinéma 4K"
    )

    val nextFocus = remember { FocusRequester() }
    LaunchedEffect(step) { delay(120); runCatching { nextFocus.requestFocus() } }
    Dialog(
        onDismissRequest = { onComplete(settings) },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.86f)),
            contentAlignment = Alignment.Center
        ) {
        val shape = RoundedCornerShape(26.dp)
        Column(
            modifier = Modifier
                .width(680.dp)
                .clip(shape)
                .background(BoxColors.BgSurface, shape)
                .border(1.5.dp, BoxColors.Gold.copy(alpha = 0.55f), shape)
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                BoxStreamWordmarkRow(fontSize = 18)
                Text("Étape ${step + 1} / 2", color = BoxColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            if (step == 0) {
                Text("Personnalisons votre BoxStream", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                Text(
                    "Choisissez vos pays et thèmes préférés : nous les placerons automatiquement tout en haut de vos chaînes, films et séries.",
                    color = BoxColors.TextSecondary,
                    fontSize = 13.5.sp
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    regionChoices.chunked(3).forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            rowItems.forEach { (code, label) ->
                                val active = selectedRegions.contains(code)
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusableCard(
                                            shape = RoundedCornerShape(14.dp),
                                            selected = active,
                                            normalBg = if (active) BoxColors.Gold else Color.White.copy(alpha = 0.08f),
                                            focusedBg = BoxColors.Gold,
                                            onClick = {
                                                selectedRegions = if (active) selectedRegions - code else selectedRegions + code
                                            }
                                        )
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (active) Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                    Text(label, color = if (active) Color.Black else Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            } else {
                Text("Filtrage & Qualité de lecture", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                Text(
                    "BoxStream apprendra aussi automatiquement les chaînes que vous regardez le plus pour vous les proposer en 1 clic sur l'accueil.",
                    color = BoxColors.TextSecondary,
                    fontSize = 13.5.sp
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusableCard(
                            shape = RoundedCornerShape(14.dp),
                            selected = hideAdult,
                            normalBg = Color.White.copy(alpha = 0.08f),
                            focusedBg = BoxColors.GoldSoft,
                            onClick = { hideAdult = !hideAdult }
                        )
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🔒 Masquer automatiquement les catégories Adultes (+18)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(if (hideAdult) "ACTIVÉ" else "DÉSACTIVÉ", color = if (hideAdult) BoxColors.Gold else BoxColors.TextSecondary, fontWeight = FontWeight.Black)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(LiveFormat.HLS to "HLS (.m3u8) — Recommandé", LiveFormat.TS to "MPEG-TS (.ts) — Zapping rapide").forEach { (fmt, lbl) ->
                        val sel = liveFormat == fmt
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .tvFocusableCard(
                                    shape = RoundedCornerShape(14.dp),
                                    selected = sel,
                                    normalBg = if (sel) BoxColors.Gold else Color.White.copy(alpha = 0.08f),
                                    focusedBg = BoxColors.Gold,
                                    onClick = { liveFormat = fmt }
                                )
                                .padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, color = if (sel) Color.Black else Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Box(
                    modifier = Modifier
                        .tvFocusableCard(shape = CircleShape, normalBg = Color.White.copy(alpha = 0.08f), onClick = {
                            if (step > 0) step = 0 else onComplete(settings)
                        })
                        .padding(horizontal = 20.dp, vertical = 11.dp)
                ) {
                    Text(if (step > 0) "Précédent" else "Passer", color = Color.White, fontWeight = FontWeight.SemiBold)
                }

                Box(
                    modifier = Modifier
                        .focusRequester(nextFocus)
                        .tvFocusableCard(shape = CircleShape, normalBg = BoxColors.Gold, focusedBg = Color(0xFFFFD54F), onClick = {
                            if (step == 0) {
                                step = 1
                            } else {
                                onComplete(
                                    settings.copy(
                                        preferredRegions = selectedRegions,
                                        hideAdultCategories = hideAdult,
                                        liveFormat = liveFormat
                                    )
                                )
                            }
                        })
                        .padding(horizontal = 24.dp, vertical = 11.dp)
                ) {
                    Text(if (step == 0) "Suivant →" else "Terminer & Enregistrer", color = Color.Black, fontWeight = FontWeight.Black)
                }
            }
        }
    }
    }
}

/**
 * Manual Category Visibility Manager Modal (Hide/Show any Live, Movie, or Series category)
 */
@Composable
internal fun CategoryManagerModal(
    liveCategories: List<CategoryItem>,
    vodCategories: List<CategoryItem>,
    seriesCategories: List<CategoryItem>,
    hiddenCategoryIds: Set<String>,
    onToggleHide: (String) -> Unit,
    onShowAll: () -> Unit,
    onClose: () -> Unit
) {
    var activeGroup by remember { mutableIntStateOf(0) } // 0=Live, 1=Movies, 2=Series
    val list = when (activeGroup) {
        0 -> liveCategories
        1 -> vodCategories
        else -> seriesCategories
    }
    val prefix = when (activeGroup) {
        0 -> "live:"
        1 -> "vod:"
        else -> "series:"
    }

    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(120); runCatching { closeFocus.requestFocus() } }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.84f)),
            contentAlignment = Alignment.Center
        ) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .width(720.dp)
                .fillMaxHeight(0.84f)
                .clip(shape)
                .background(BoxColors.BgSurface, shape)
                .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Masquer / Afficher des catégories", color = BoxColors.Gold, fontSize = 20.sp, fontWeight = FontWeight.Black)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .tvFocusableCard(shape = CircleShape, normalBg = Color.White.copy(alpha = 0.10f), onClick = onShowAll)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) { Text("Tout afficher", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    Box(
                        modifier = Modifier
                            .focusRequester(closeFocus)
                            .tvFocusableCard(shape = CircleShape, normalBg = BoxColors.Gold, onClick = onClose)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) { Text("Fermer", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Black) }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "TV Direct (${liveCategories.size})", 1 to "Films (${vodCategories.size})", 2 to "Séries (${seriesCategories.size})").forEach { (idx, lbl) ->
                    CategoryPill(lbl, activeGroup == idx) { activeGroup = idx }
                }
            }

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(list, key = { "$prefix${it.id}" }) { cat ->
                    val key = "$prefix${cat.id}"
                    val isHidden = hiddenCategoryIds.contains(key)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusableCard(
                                shape = RoundedCornerShape(12.dp),
                                normalBg = if (isHidden) Color(0x22EF4444) else Color.White.copy(alpha = 0.06f),
                                focusedBg = BoxColors.GoldSoft,
                                onClick = { onToggleHide(key) }
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${categoryEmojiPrefix(cat.name)} ${cat.name}",
                            color = if (isHidden) BoxColors.TextSecondary else Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                if (isHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = null,
                                tint = if (isHidden) BoxColors.DangerRed else BoxColors.SuccessGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                if (isHidden) "Masquée" else "Visible",
                                color = if (isHidden) BoxColors.DangerRed else BoxColors.SuccessGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

/**
 * Long-press OK / MENU Context Menu Dialog: Add/Remove Favorite + Hide Channel/Content
 */
internal data class ContextMenuTarget(
    val key: String, // "live:<id>" | "movie:<id>" | "series:<id>"
    val title: String,
    val typeLabel: String
)

@Composable
internal fun ItemContextMenuModal(
    target: ContextMenuTarget,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onHideItem: () -> Unit,
    onDismiss: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(120); runCatching { firstFocus.requestFocus() } }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = true)
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.78f)),
            contentAlignment = Alignment.Center
        ) {
            val shape = RoundedCornerShape(24.dp)
            Column(
                modifier = Modifier
                    .width(480.dp)
                    .clip(shape)
                    .background(BoxColors.BgSurface, shape)
                    .border(1.5.dp, BoxColors.Gold.copy(alpha = 0.6f), shape)
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(target.typeLabel.uppercase(), color = BoxColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                Text(target.title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(firstFocus)
                        .tvFocusableCard(
                            shape = RoundedCornerShape(14.dp),
                            normalBg = BoxColors.Gold,
                            focusedBg = Color(0xFFFFD54F),
                            onClick = {
                                onToggleFavorite()
                                onDismiss()
                            }
                        )
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        if (isFavorite) "Retirer des Favoris" else "Ajouter aux Favoris",
                        color = Color.Black,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusableCard(
                            shape = RoundedCornerShape(14.dp),
                            normalBg = Color(0x2AEF4444),
                            focusedBg = Color(0x55EF4444),
                            onClick = {
                                onHideItem()
                                onDismiss()
                            }
                        )
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = BoxColors.DangerRed, modifier = Modifier.size(20.dp))
                    Column {
                        Text("Masquer ce contenu", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Retrouvable à tout moment dans Réglages", color = BoxColors.TextSecondary, fontSize = 11.5.sp)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusableCard(
                            shape = RoundedCornerShape(14.dp),
                            normalBg = Color.White.copy(alpha = 0.08f),
                            focusedBg = Color.White.copy(alpha = 0.18f),
                            onClick = onDismiss
                        )
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Annuler", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                }
            }
        }
    }
}

/**
 * Settings modal to view and unhide individually hidden channels, movies, or series.
 */
@Composable
internal fun HiddenItemsManagerModal(
    hiddenItems: List<ContextMenuTarget>,
    onUnhideItem: (String) -> Unit,
    onUnhideAll: () -> Unit,
    onClose: () -> Unit
) {
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(120); runCatching { closeFocus.requestFocus() } }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.84f)),
            contentAlignment = Alignment.Center
        ) {
            val shape = RoundedCornerShape(24.dp)
            Column(
                modifier = Modifier
                    .width(680.dp)
                    .fillMaxHeight(0.80f)
                    .clip(shape)
                    .background(BoxColors.BgSurface, shape)
                    .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Chaînes & Contenus masqués (${hiddenItems.size})", color = BoxColors.Gold, fontSize = 19.sp, fontWeight = FontWeight.Black)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (hiddenItems.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .tvFocusableCard(shape = CircleShape, normalBg = Color.White.copy(alpha = 0.10f), onClick = onUnhideAll)
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) { Text("Tout réafficher", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        }
                        Box(
                            modifier = Modifier
                                .focusRequester(closeFocus)
                                .tvFocusableCard(shape = CircleShape, normalBg = BoxColors.Gold, onClick = onClose)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) { Text("Fermer", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Black) }
                    }
                }

                if (hiddenItems.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            "Aucune chaîne ni aucun contenu masqué.\nAstuce : appuyez longuement sur OK sur une chaîne, un film ou une série pour le masquer ou l'ajouter aux favoris.",
                            color = BoxColors.TextSecondary,
                            fontSize = 13.5.sp
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(hiddenItems, key = { it.key }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvFocusableCard(
                                        shape = RoundedCornerShape(12.dp),
                                        normalBg = Color.White.copy(alpha = 0.06f),
                                        focusedBg = BoxColors.GoldSoft,
                                        onClick = { onUnhideItem(item.key) }
                                    )
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.typeLabel, color = BoxColors.TextSecondary, fontSize = 11.5.sp)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.Visibility, contentDescription = null, tint = BoxColors.SuccessGreen, modifier = Modifier.size(18.dp))
                                    Text("Réafficher", color = BoxColors.SuccessGreen, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
