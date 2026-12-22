package com.boxstream.player.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boxstream.player.BuildConfig
import com.boxstream.player.data.AccountProfile
import com.boxstream.player.data.AppLanguage
import com.boxstream.player.data.BufferProfile
import com.boxstream.player.data.CatalogBundle
import com.boxstream.player.data.LiveChannel
import com.boxstream.player.data.LiveFormat
import com.boxstream.player.data.PlayerSettings
import com.boxstream.player.data.SeriesItem
import com.boxstream.player.data.VodMovie

@Composable
internal fun FavoritesScreen(
    strings: AppStrings,
    catalog: CatalogBundle,
    favorites: Set<String>,
    onPlayLive: (LiveChannel) -> Unit,
    onSelectMovie: (VodMovie) -> Unit,
    onSelectSeries: (SeriesItem) -> Unit
) {
    val favLives = catalog.liveChannels.filter { favorites.contains("live:${it.id}") }
    val favMovies = catalog.vodMovies.filter { favorites.contains("movie:${it.id}") }
    val favSeries = catalog.seriesList.filter { favorites.contains("series:${it.id}") }

    if (favLives.isEmpty() && favMovies.isEmpty() && favSeries.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(strings.emptyResults, color = BoxColors.TextSecondary, fontSize = 16.sp)
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        if (favLives.isNotEmpty()) {
            item {
                SectionHeader(strings.liveChannels)
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(favLives, key = { it.id }) { ch -> LiveCard(ch) { onPlayLive(ch) } }
                }
            }
        }
        if (favMovies.isNotEmpty()) {
            item {
                SectionHeader(strings.moviesTitle)
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(favMovies, key = { it.id }) { m -> PosterCard(m.name, m.poster, m.rating) { onSelectMovie(m) } }
                }
            }
        }
        if (favSeries.isNotEmpty()) {
            item {
                SectionHeader(strings.seriesTitle)
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(favSeries, key = { it.id }) { s -> PosterCard(s.name, s.cover, s.rating) { onSelectSeries(s) } }
                }
            }
        }
    }
}

@Composable
internal fun SearchScreen(
    strings: AppStrings,
    catalog: CatalogBundle,
    initialQuery: String = "",
    onPlayLive: (LiveChannel) -> Unit,
    onSelectMovie: (VodMovie) -> Unit,
    onSelectSeries: (SeriesItem) -> Unit
) {
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    val q = query.trim().lowercase()

    val matchedLives = remember(q, catalog.liveChannels) {
        if (q.length < 2) emptyList() else catalog.liveChannels.filter { it.name.lowercase().contains(q) }.take(30)
    }
    val matchedMovies = remember(q, catalog.vodMovies) {
        if (q.length < 2) emptyList() else catalog.vodMovies.filter { it.name.lowercase().contains(q) }.take(30)
    }
    val matchedSeries = remember(q, catalog.seriesList) {
        if (q.length < 2) emptyList() else catalog.seriesList.filter { it.name.lowercase().contains(q) }.take(30)
    }

    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(strings.searchPlaceholder) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = BoxColors.Gold,
                unfocusedBorderColor = BoxColors.BorderSubtle,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = BoxColors.Gold
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            if (matchedLives.isNotEmpty()) {
                item {
                    SectionHeader("${strings.liveChannels} (${matchedLives.size})")
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(matchedLives, key = { it.id }) { ch -> LiveCard(ch) { onPlayLive(ch) } }
                    }
                }
            }
            if (matchedMovies.isNotEmpty()) {
                item {
                    SectionHeader("${strings.moviesTitle} (${matchedMovies.size})")
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(matchedMovies, key = { it.id }) { m -> PosterCard(m.name, m.poster, m.rating) { onSelectMovie(m) } }
                    }
                }
            }
            if (matchedSeries.isNotEmpty()) {
                item {
                    SectionHeader("${strings.seriesTitle} (${matchedSeries.size})")
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(matchedSeries, key = { it.id }) { s -> PosterCard(s.name, s.cover, s.rating) { onSelectSeries(s) } }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsScreen(
    strings: AppStrings,
    profile: AccountProfile,
    settings: PlayerSettings,
    catalog: CatalogBundle,
    isSyncing: Boolean,
    otaChecking: Boolean,
    otaStatusMessage: String?,
    otaUpdateAvailable: Boolean,
    onCheckOtaManual: () -> Unit,
    onUpdateSettings: (PlayerSettings) -> Unit,
    onOpenCategoryManager: () -> Unit = {},
    onOpenHiddenItemsManager: () -> Unit = {},
    onOpenOnboarding: () -> Unit = {},
    onOpenQrRemote: () -> Unit = {},
    onTriggerCloudSync: () -> Unit = {},
    cloudSyncStatus: String? = null,
    onResync: () -> Unit,
    onSwitchAccount: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(strings.settingsTitle, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)

        // Account summary card (ALL Xtream account metadata activated!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(profile.label, color = BoxColors.Gold, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(
                (if (profile.isTrial) "Essai 24h" else "${strings.statusActive}: ${profile.status}") +
                    (profile.expDate?.let { "  •  Expire le $it" } ?: "") +
                    (profile.createdAt?.let { "  •  Activé le $it" } ?: ""),
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "Connexions : ${profile.activeCons ?: "0"} / ${profile.maxConnections ?: "1"} écran(s)" +
                    (profile.serverTimezone?.let { "  •  TZ: $it" } ?: "") +
                    (profile.allowedFormats?.let { "  •  Formats: $it" } ?: ""),
                color = BoxColors.TextSecondary,
                fontSize = 12.5.sp
            )
            Text(
                "Catalogue : ${catalog.liveChannels.size} TV (${catalog.liveChannels.count { it.hasArchive }} Replay) • ${catalog.vodMovies.size} Films • ${catalog.seriesList.size} Séries",
                color = BoxColors.Gold,
                fontSize = 12.5.sp
            )
        }

        // Personalization & Manual Category / Content Hiding
        Text("Personnalisation, Catégories & Contenus masqués", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CategoryPill("👁️ Catégories masquées (${settings.hiddenCategoryIds.size})", false) {
                onOpenCategoryManager()
            }
            CategoryPill("🙈 Chaînes / Films masqués (${settings.hiddenItemKeys.size})", false) {
                onOpenHiddenItemsManager()
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CategoryPill("🧠 Assistant de personnalisation", false) {
                onOpenOnboarding()
            }
            CategoryPill(if (settings.hideAdultCategories) "🔒 Adultes (+18) masqués" else "🔓 Adultes (+18) visibles", settings.hideAdultCategories) {
                onUpdateSettings(settings.copy(hideAdultCategories = !settings.hideAdultCategories))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CategoryPill("📱 Télécommande & Clavier Smartphone (QR)", false) {
                onOpenQrRemote()
            }
            CategoryPill("☁️ Synchroniser Favoris & Reprises Cloud", false) {
                onTriggerCloudSync()
            }
        }
        if (!cloudSyncStatus.isNullOrBlank()) {
            Text(cloudSyncStatus, color = BoxColors.SuccessGreen, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
        }

        // Language
        Text(strings.languageLabel, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppLanguage.entries.forEach { lang ->
                CategoryPill(lang.name, settings.language == lang) {
                    onUpdateSettings(settings.copy(language = lang))
                }
            }
        }

        // Live Format
        Text(strings.liveFormatLabel, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CategoryPill("HLS (.m3u8) — Recommandé", settings.liveFormat == LiveFormat.HLS) {
                onUpdateSettings(settings.copy(liveFormat = LiveFormat.HLS))
            }
            CategoryPill("MPEG-TS (.ts)", settings.liveFormat == LiveFormat.TS) {
                onUpdateSettings(settings.copy(liveFormat = LiveFormat.TS))
            }
        }

        // Buffer Profile
        Text(strings.bufferLabel, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BufferProfile.entries.forEach { prof ->
                CategoryPill(prof.name, settings.bufferProfile == prof) {
                    onUpdateSettings(settings.copy(bufferProfile = prof))
                }
            }
        }

        if (BuildConfig.ENABLE_SELF_OTA) {
            // OTA App Update Card (Direct distribution only — omitted in Store builds)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BoxColors.BgCard, RoundedCornerShape(14.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(strings.otaTitle, color = BoxColors.Gold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    "${strings.otaInstalledVersion} : v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    color = Color.White,
                    fontSize = 13.sp
                )
                if (!otaStatusMessage.isNullOrBlank()) {
                    Text(
                        otaStatusMessage,
                        color = if (otaUpdateAvailable) BoxColors.Gold else BoxColors.SuccessGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CategoryPill(
                        label = (if (settings.autoCheckUpdates) "✓ " else "○ ") + strings.otaAutoCheckLabel,
                        selected = settings.autoCheckUpdates
                    ) {
                        onUpdateSettings(settings.copy(autoCheckUpdates = !settings.autoCheckUpdates))
                    }
                    Row(
                        modifier = Modifier
                            .tvFocusableCard(
                                normalBg = BoxColors.Gold,
                                focusedBg = Color(0xFFFFD54F),
                                onClick = onCheckOtaManual
                            )
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (otaChecking) {
                            CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        } else {
                            Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            if (otaChecking) strings.otaChecking else strings.otaCheckManualBtn,
                            color = Color.Black,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        } else {
            // Store Edition neutral version & privacy card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BoxColors.BgCard, RoundedCornerShape(14.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("BoxStream Player — Store Edition", color = BoxColors.Gold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    "${strings.otaInstalledVersion} : v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    color = Color.White,
                    fontSize = 13.sp
                )
                Text(
                    "Lecteur multimédia neutre • Mises à jour gérées via votre boutique d'applications.",
                    color = BoxColors.TextSecondary,
                    fontSize = 12.sp
                )
                Text(
                    "Confidentialité : https://boxstream.stream/privacy",
                    color = BoxColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        // Hardware compatibility diagnostics
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BoxColors.BgCard, RoundedCornerShape(14.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(strings.deviceCompatTitle, color = BoxColors.Gold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("Box / Appareil : ${Build.MANUFACTURER} ${Build.MODEL}", color = Color.White, fontSize = 13.sp)
            Text("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})  •  ABIs: ${Build.SUPPORTED_ABIS.joinToString()}", color = BoxColors.TextSecondary, fontSize = 12.sp)
            Text("Double moteur : Media3 ExoPlayer 1.4.1 (Hardware 4K) + LibVLC 3.6.5 (Secours logiciel)", color = BoxColors.SuccessGreen, fontSize = 12.sp)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier
                    .tvFocusableCard(selected = true, onClick = { if (!isSyncing) onResync() })
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = BoxColors.Gold)
                Text(strings.resyncCatalog, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }

            Row(
                modifier = Modifier
                    .tvFocusableCard(onClick = onSwitchAccount)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = BoxColors.DangerRed)
                Text(strings.switchAccount, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}
