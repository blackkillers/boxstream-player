package com.boxstream.player.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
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
import kotlinx.coroutines.delay
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.boxstream.player.data.AccountMode
import com.boxstream.player.data.AccountProfile
import com.boxstream.player.data.EpisodeItem
import com.boxstream.player.data.SeriesDetail
import com.boxstream.player.data.SeriesItem
import com.boxstream.player.data.VodDetail
import com.boxstream.player.data.VodMovie
import com.boxstream.player.data.WatchProgress
import com.boxstream.player.data.XtreamRepository

private fun openYouTubeTrailer(context: Context, title: String, trailerId: String?) {
    val cleanId = trailerId?.trim().orEmpty()
    val url = when {
        cleanId.startsWith("http", ignoreCase = true) -> cleanId
        cleanId.isNotBlank() -> "https://www.youtube.com/watch?v=$cleanId"
        else -> {
            val q = Uri.encode("${title.replace("|", " ")} bande annonce trailer")
            "https://www.youtube.com/results?search_query=$q"
        }
    }
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
private fun MetaGlassPill(text: String, isGold: Boolean = false) {
    Text(
        text = text,
        color = if (isGold) Color.Black else Color.White,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .background(if (isGold) BoxColors.Gold else Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
            .border(1.dp, if (isGold) BoxColors.Gold else Color.White.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    )
}

@Composable
internal fun MovieDetailScreen(
    movie: VodMovie,
    profile: AccountProfile,
    xtream: XtreamRepository,
    strings: AppStrings,
    isFavorite: Boolean,
    savedProgress: WatchProgress?,
    onPlay: (resumeMs: Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var detail by remember { mutableStateOf<VodDetail?>(null) }
    var loadingInfo by remember { mutableStateOf(true) }
    val playBtnFocus = remember { FocusRequester() }

    LaunchedEffect(movie.id) {
        loadingInfo = true
        if (profile.mode == AccountMode.XTREAM) {
            detail = xtream.getVodInfo(profile, movie.id)
        }
        loadingInfo = false
    }

    LaunchedEffect(Unit) {
        delay(120)
        runCatching { playBtnFocus.requestFocus() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed Translucent Backdrop (Netflix / macOS style)
        val bgUrl = detail?.backdrop ?: detail?.poster ?: movie.poster
        if (!bgUrl.isNullOrBlank()) {
            AsyncImage(
                model = bgUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                alpha = 0.32f
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xD906070A), Color(0xB306070A), Color(0xF006070A))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .tvFocusableCard(
                            shape = CircleShape,
                            normalBg = Color.White.copy(alpha = 0.10f),
                            focusedBg = BoxColors.GoldSoft,
                            onClick = onBack
                        )
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BoxColors.Gold, modifier = Modifier.size(18.dp))
                    Text("Retour au catalogue", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                BoxStreamWordmarkRow(fontSize = 18)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(24.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(24.dp))
                    .padding(24.dp)
            ) {
                AsyncImage(
                    model = detail?.poster ?: movie.poster,
                    contentDescription = movie.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(210.dp)
                        .aspectRatio(0.68f)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.5.dp, BoxColors.Gold.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.4f))
                )

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("FILM · BOXSTREAM 4K HDR", color = BoxColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                    Text(
                        detail?.title?.ifBlank { movie.name } ?: movie.name,
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Rich Metadata Pills (Rating, Year, Duration, Genre, Format)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        val r = (detail?.rating?.ifBlank { null } ?: movie.rating)?.takeIf { it.isNotBlank() && it != "0" }
                        if (r != null) MetaGlassPill("★ $r", isGold = true)
                        detail?.releaseDate?.takeIf { it.isNotBlank() }?.let { MetaGlassPill(it.take(4)) }
                        detail?.duration?.takeIf { it.isNotBlank() }?.let { MetaGlassPill(it) }
                        detail?.genre?.takeIf { it.isNotBlank() }?.let { MetaGlassPill(it) }
                        if (movie.extension.isNotBlank()) MetaGlassPill(movie.extension.uppercase())
                    }

                    if (loadingInfo) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(color = BoxColors.Gold, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            Text("Chargement des informations du film...", color = BoxColors.TextSecondary, fontSize = 13.sp)
                        }
                    } else {
                        val plot = detail?.plot?.trim().orEmpty()
                        Text(
                            if (plot.isNotBlank()) plot else "Synopsis non renseigné par le serveur pour ce titre.",
                            color = Color.White.copy(alpha = 0.90f),
                            fontSize = 14.5.sp,
                            lineHeight = 22.sp
                        )
                        if (!detail?.director.isNullOrBlank()) {
                            Text("Réalisateur : ${detail!!.director}", color = BoxColors.Gold, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (!detail?.cast.isNullOrBlank()) {
                            Text("Casting : ${detail!!.cast}", color = BoxColors.TextSecondary, fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier
                                .focusRequester(playBtnFocus)
                                .tvFocusableCard(
                                    shape = CircleShape,
                                    normalBg = BoxColors.Gold,
                                    focusedBg = Color(0xFFFFD54F),
                                    onClick = { onPlay(savedProgress?.positionMs ?: 0L) }
                                )
                                .padding(horizontal = 24.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black)
                            Text(
                                if (savedProgress != null && savedProgress.positionMs > 10_000L) strings.resumeFrom else strings.playNow,
                                color = Color.Black,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                        }

                        Row(
                            modifier = Modifier
                                .tvFocusableCard(
                                    shape = CircleShape,
                                    normalBg = Color.White.copy(alpha = 0.10f),
                                    focusedBg = BoxColors.GoldSoft,
                                    onClick = { openYouTubeTrailer(context, detail?.title?.ifBlank { movie.name } ?: movie.name, detail?.youtubeTrailer) }
                                )
                                .padding(horizontal = 18.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = BoxColors.DangerRed)
                            Text("Bande-annonce", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }

                        Row(
                            modifier = Modifier
                                .tvFocusableCard(
                                    shape = CircleShape,
                                    selected = isFavorite,
                                    normalBg = Color.White.copy(alpha = 0.10f),
                                    focusedBg = BoxColors.GoldSoft,
                                    onClick = onToggleFavorite
                                )
                                .padding(horizontal = 18.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = null, tint = BoxColors.Gold)
                            Text(strings.favorite, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SeriesDetailScreen(
    series: SeriesItem,
    profile: AccountProfile,
    xtream: XtreamRepository,
    strings: AppStrings,
    isFavorite: Boolean,
    watchProgress: List<WatchProgress>,
    onPlayEpisode: (EpisodeItem, List<EpisodeItem>, Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var detail by remember { mutableStateOf<SeriesDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var selectedSeason by remember { mutableIntStateOf(1) }

    LaunchedEffect(series.id) {
        loading = true
        val fetched = when {
            profile.mode == AccountMode.XTREAM -> xtream.getSeriesInfo(profile, series.id)
            !series.directUrl.isNullOrBlank() -> SeriesDetail(
                id = series.id,
                title = series.name,
                plot = series.plot.orEmpty(),
                cover = series.cover,
                seasons = mapOf(
                    1 to listOf(
                        EpisodeItem(
                            id = series.id,
                            season = 1,
                            episodeNum = 1,
                            title = series.name,
                            directUrl = series.directUrl
                        )
                    )
                )
            )
            else -> null
        }
        detail = fetched
        selectedSeason = fetched?.seasons?.keys?.firstOrNull() ?: 1
        loading = false
    }

    val allEpisodes = remember(detail) {
        detail?.seasons?.values?.flatten() ?: emptyList()
    }
    val seasonEpisodes = detail?.seasons?.get(selectedSeason) ?: emptyList()

    Box(modifier = Modifier.fillMaxSize()) {
        val bgUrl = detail?.backdrop ?: detail?.cover ?: series.cover
        if (!bgUrl.isNullOrBlank()) {
            AsyncImage(
                model = bgUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                alpha = 0.30f
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xCC06070A), Color(0xE606070A), Color(0xF506070A))
                    )
                )
        )

        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .tvFocusableCard(
                            shape = CircleShape,
                            normalBg = Color.White.copy(alpha = 0.10f),
                            focusedBg = BoxColors.GoldSoft,
                            onClick = onBack
                        )
                        .padding(horizontal = 15.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BoxColors.Gold, modifier = Modifier.size(18.dp))
                    Text("Retour", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier
                        .tvFocusableCard(
                            shape = CircleShape,
                            normalBg = Color.White.copy(alpha = 0.10f),
                            focusedBg = BoxColors.GoldSoft,
                            onClick = { openYouTubeTrailer(context, detail?.title?.ifBlank { series.name } ?: series.name, detail?.youtubeTrailer) }
                        )
                        .padding(horizontal = 15.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = BoxColors.DangerRed)
                    Text("Bande-annonce", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier
                        .tvFocusableCard(
                            shape = CircleShape,
                            selected = isFavorite,
                            normalBg = Color.White.copy(alpha = 0.10f),
                            focusedBg = BoxColors.GoldSoft,
                            onClick = onToggleFavorite
                        )
                        .padding(horizontal = 15.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = null, tint = BoxColors.Gold)
                    Text(strings.favorite, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(14.dp))

            // Glass Header Card with Poster + Metadata + Synopsis + Cast (matches macOS)
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(20.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                AsyncImage(
                    model = detail?.cover ?: series.cover,
                    contentDescription = series.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(120.dp)
                        .aspectRatio(0.68f)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, BoxColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        detail?.title?.ifBlank { series.name } ?: series.name,
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val r = (detail?.rating?.ifBlank { null } ?: series.rating)?.takeIf { it.isNotBlank() && it != "0" }
                        if (r != null) MetaGlassPill("★ $r", isGold = true)
                        detail?.releaseDate?.takeIf { it.isNotBlank() }?.let { MetaGlassPill(it.take(4)) }
                        detail?.genre?.takeIf { it.isNotBlank() }?.let { MetaGlassPill(it) }
                    }
                    val plot = (detail?.plot?.ifBlank { null } ?: series.plot).orEmpty().trim()
                    Text(
                        if (plot.isNotBlank()) plot else "Synopsis non renseigné par le serveur pour cette série.",
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!detail?.cast.isNullOrBlank()) {
                        Text("Casting : ${detail!!.cast}", color = BoxColors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BoxColors.Gold)
                }
            } else {
                val seasonsKeys = detail?.seasons?.keys?.toList() ?: emptyList()
                if (seasonsKeys.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(seasonsKeys) { sNum ->
                            CategoryPill("${strings.seasonSingular} $sNum", selectedSeason == sNum) {
                                selectedSeason = sNum
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(seasonEpisodes, key = { it.id }) { ep ->
                        val wp = watchProgress.find { it.key == "series:${series.id}:${ep.id}" }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFocusableCard(
                                    shape = RoundedCornerShape(16.dp),
                                    normalBg = Color.White.copy(alpha = 0.06f),
                                    focusedBg = BoxColors.GoldSoft,
                                    onClick = { onPlayEpisode(ep, allEpisodes, wp?.positionMs ?: 0L) }
                                )
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(BoxColors.Gold, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black)
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    "S${ep.season} E${ep.episodeNum}  •  ${ep.title}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (ep.plot.isNotBlank()) {
                                    Text(ep.plot, color = BoxColors.TextSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (ep.duration.isNotBlank()) {
                                Text(ep.duration, color = BoxColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
