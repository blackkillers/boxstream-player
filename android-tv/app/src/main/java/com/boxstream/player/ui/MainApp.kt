package com.boxstream.player.ui

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.ImageLoader
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.boxstream.player.BuildConfig
import com.boxstream.player.R
import com.boxstream.player.data.AccountMode
import com.boxstream.player.data.AccountProfile
import com.boxstream.player.data.AppLanguage
import com.boxstream.player.data.AppUpdateManifest
import com.boxstream.player.data.AspectMode
import com.boxstream.player.data.CatalogBundle
import com.boxstream.player.data.CloudSyncAndRemoteManager
import com.boxstream.player.data.EpisodeItem
import com.boxstream.player.data.HttpClients
import com.boxstream.player.data.LiveChannel
import com.boxstream.player.data.LiveFormat
import com.boxstream.player.data.LocalStorage
import com.boxstream.player.data.M3uParser
import com.boxstream.player.data.PlayableRequest
import com.boxstream.player.data.SeriesItem
import com.boxstream.player.data.UpdateManager
import com.boxstream.player.data.VodMovie
import com.boxstream.player.data.WatchProgress
import com.boxstream.player.data.XtreamRepository
import com.boxstream.player.player.BoxStreamPlayerScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun BoxStreamAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storage = remember { LocalStorage(context) }
    val xtream = remember { XtreamRepository() }

    // Configure memory-bounded Coil ImageLoader once for 2GB RAM TV boxes
    remember {
        val loader = ImageLoader.Builder(context)
            .okHttpClient(HttpClients.shared)
            .memoryCache { MemoryCache.Builder(context).maxSizePercent(0.15).build() }
            .diskCachePolicy(CachePolicy.ENABLED)
            .crossfade(true)
            .build()
        Coil.setImageLoader(loader)
        loader
    }

    var settings by remember { mutableStateOf(storage.getSettings()) }
    var savedProfiles by remember { mutableStateOf(storage.getProfiles()) }
    var activeProfile by remember { mutableStateOf(storage.getActiveProfile()) }
    var catalog by remember { mutableStateOf(CatalogBundle()) }
    var favorites by remember { mutableStateOf(storage.getFavorites()) }
    var watchProgress by remember { mutableStateOf(storage.getWatchProgressList()) }

    var isSyncing by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var currentTab by remember { mutableStateOf(NavTab.HOME) }
    var selectedMovie by remember { mutableStateOf<VodMovie?>(null) }
    var selectedSeries by remember { mutableStateOf<SeriesItem?>(null) }
    var lastFocusedLiveId by remember { mutableStateOf<String?>(null) }
    var lastFocusedMovieId by remember { mutableStateOf<String?>(null) }
    var lastFocusedSeriesId by remember { mutableStateOf<String?>(null) }
    var activePlayerRequest by remember { mutableStateOf<PlayableRequest?>(null) }
    var activeEpisodeList by remember { mutableStateOf<List<EpisodeItem>>(emptyList()) }

    var otaChecking by remember { mutableStateOf(false) }
    var otaLatestManifest by remember { mutableStateOf<AppUpdateManifest?>(null) }
    var otaStatusMessage by remember { mutableStateOf<String?>(null) }
    var showOtaModal by remember { mutableStateOf(false) }
    var showWhatsNewModal by remember {
        val lastSeen = storage.getLastSeenVersionCode()
        mutableStateOf(lastSeen in 1 until BuildConfig.VERSION_CODE)
    }
    var showOnboardingModal by remember { mutableStateOf(!storage.hasCompletedOnboarding()) }
    var showCategoryManagerModal by remember { mutableStateOf(false) }
    var showHiddenItemsModal by remember { mutableStateOf(false) }
    var contextMenuTarget by remember { mutableStateOf<ContextMenuTarget?>(null) }
    var topWatchedIds by remember { mutableStateOf(storage.getTopWatchedChannelIds()) }

    var showBootSplash by remember { mutableStateOf(true) }
    var previousLiveChannel by remember { mutableStateOf<LiveChannel?>(null) }
    var currentLiveChannel by remember { mutableStateOf<LiveChannel?>(null) }
    var reminders by remember { mutableStateOf<List<ProgramReminder>>(emptyList()) }
    var activeReminderBanner by remember { mutableStateOf<ProgramReminder?>(null) }
    var showQrRemoteModal by remember { mutableStateOf(false) }
    var remoteSessionCode by remember {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rng = java.security.SecureRandom()
        mutableStateOf((1..8).map { chars[rng.nextInt(chars.length)] }.joinToString(""))
    }
    var remoteSearchQuery by remember { mutableStateOf("") }
    var cloudSyncStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (storage.getLastSeenVersionCode() == 0) {
            storage.setLastSeenVersionCode(BuildConfig.VERSION_CODE)
        }
    }
    var otaDownloadPct by remember { mutableStateOf<Int?>(null) }
    var otaVerifying by remember { mutableStateOf(false) }
    var otaNeedsUnknownSources by remember { mutableStateOf(false) }
    var otaReadyApkFile by remember { mutableStateOf<java.io.File?>(null) }
    var otaError by remember { mutableStateOf<String?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, otaNeedsUnknownSources, otaReadyApkFile) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && otaNeedsUnknownSources) {
                if (UpdateManager.canInstallPackages(context)) {
                    otaNeedsUnknownSources = false
                    otaReadyApkFile?.takeIf { it.exists() }?.let { apk ->
                        UpdateManager.launchApkInstaller(context, apk)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val strings = remember(settings.language) { stringsFor(settings.language) }
    val layoutDir = if (settings.language == AppLanguage.HE) LayoutDirection.Rtl else LayoutDirection.Ltr

    suspend fun performOtaCheck(userTriggered: Boolean) {
        if (!BuildConfig.ENABLE_SELF_OTA) return
        if (otaChecking) return
        otaChecking = true
        otaError = null
        if (userTriggered) otaStatusMessage = strings.otaChecking
        try {
            val manifest = UpdateManager.fetchLatestManifest()
            otaLatestManifest = manifest
            if (UpdateManager.isUpdateAvailable(manifest)) {
                otaStatusMessage = "${strings.otaAvailableTitle} : v${manifest.versionName}"
                showOtaModal = true
            } else {
                otaStatusMessage = "${strings.otaUpToDate} (v${BuildConfig.VERSION_NAME})"
                Log.i("BoxStreamUpdate", "App up to date v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            }
        } catch (e: Exception) {
            otaStatusMessage = "${strings.errorPrefix} ${e.message ?: "OTA"}"
            if (userTriggered) otaError = e.message
        } finally {
            otaChecking = false
        }
    }

    fun startOtaDownloadAndInstall(manifest: AppUpdateManifest) {
        if (!BuildConfig.ENABLE_SELF_OTA) return
        if (otaDownloadPct != null) return
        scope.launch {
            otaError = null
            otaNeedsUnknownSources = false
            otaDownloadPct = 0
            otaVerifying = false
            try {
                val apkFile = UpdateManager.downloadAndVerifyApk(context, manifest) { pct ->
                    otaDownloadPct = pct
                    if (pct >= 100) otaVerifying = true
                }
                otaVerifying = false
                otaDownloadPct = null
                otaReadyApkFile = apkFile
                if (!UpdateManager.canInstallPackages(context)) {
                    otaNeedsUnknownSources = true
                    UpdateManager.openUnknownSourcesSettings(context)
                } else {
                    otaNeedsUnknownSources = false
                    UpdateManager.launchApkInstaller(context, apkFile)
                }
            } catch (e: Exception) {
                otaDownloadPct = null
                otaVerifying = false
                otaError = e.message ?: "Erreur téléchargement OTA"
            }
        }
    }

    LaunchedEffect(settings.autoCheckUpdates) {
        if (!BuildConfig.ENABLE_SELF_OTA || !settings.autoCheckUpdates) return@LaunchedEffect
        while (true) {
            performOtaCheck(userTriggered = false)
            delay(6L * 3600L * 1000L)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        Box(modifier = Modifier.fillMaxSize()) {
            suspend fun syncProfileCatalog(profile: AccountProfile, forceNetwork: Boolean = false) {
                isSyncing = true
                authError = null
                try {
                    if (!forceNetwork) {
                        val cached = storage.loadCatalogCache(profile.id)
                        if (cached != null && (cached.liveChannels.isNotEmpty() || cached.vodMovies.isNotEmpty() || cached.seriesList.isNotEmpty())) {
                            catalog = cached
                        }
                    }
                    val fresh = if (profile.mode == AccountMode.XTREAM) {
                        xtream.loadFullCatalog(profile)
                    } else {
                        M3uParser.fetchAndParse(profile.m3uUrl)
                    }
                    catalog = fresh
                    storage.saveCatalogCache(profile.id, fresh)
                } catch (e: Exception) {
                    if (catalog.liveChannels.isEmpty() && catalog.vodMovies.isEmpty() && catalog.seriesList.isEmpty()) {
                        authError = e.message ?: "Sync failed"
                    }
                } finally {
                    isSyncing = false
                }
            }

            LaunchedEffect(activeProfile?.id) {
                val prof = activeProfile
                if (prof != null) {
                    syncProfileCatalog(prof, forceNetwork = false)
                    // Pull Cloud Sync (Favorites, Hidden Items, Watch Progress across devices)
                    val remote = CloudSyncAndRemoteManager.pullSync(prof)
                    if (remote != null && remote.updatedAt > 0L) {
                        val mergedFavs = favorites + remote.favorites
                        if (mergedFavs != favorites) {
                            mergedFavs.forEach { if (!favorites.contains(it)) storage.toggleFavorite(it) }
                            favorites = storage.getFavorites()
                        }
                        if (remote.hiddenItems.isNotEmpty() || remote.hiddenCategories.isNotEmpty()) {
                            val updatedSet = settings.copy(
                                hiddenItemKeys = settings.hiddenItemKeys + remote.hiddenItems,
                                hiddenCategoryIds = settings.hiddenCategoryIds + remote.hiddenCategories
                            )
                            settings = updatedSet
                            storage.saveSettings(updatedSet)
                        }
                        remote.watchProgress.forEach { wp ->
                            val local = watchProgress.find { it.key == wp.key }
                            if (local == null || wp.updatedAt > local.updatedAt) {
                                storage.saveWatchProgress(wp)
                            }
                        }
                        watchProgress = storage.getWatchProgressList()
                    }
                    // Register Smartphone QR Remote session
                    CloudSyncAndRemoteManager.registerRemoteSession(remoteSessionCode, prof.username.ifBlank { prof.label })
                }
            }

            // Poll Smartphone QR Remote commands (search from iPhone, quick controls)
            LaunchedEffect(activeProfile?.id, remoteSessionCode) {
                if (activeProfile == null) return@LaunchedEffect
                while (true) {
                    delay(2500L)
                    val pending = CloudSyncAndRemoteManager.pollRemoteAction(remoteSessionCode)
                    if (pending != null) {
                        CloudSyncAndRemoteManager.confirmRemoteAction(remoteSessionCode)
                        when (pending.type) {
                            "search" -> if (pending.query.isNotBlank()) {
                                remoteSearchQuery = pending.query
                                activePlayerRequest = null
                                selectedMovie = null
                                selectedSeries = null
                                showQrRemoteModal = false
                                currentTab = NavTab.SEARCH
                            }
                            "control" -> when (pending.command) {
                                "home" -> { activePlayerRequest = null; selectedMovie = null; selectedSeries = null; currentTab = NavTab.HOME }
                                "guide" -> { activePlayerRequest = null; selectedMovie = null; selectedSeries = null; currentTab = NavTab.GUIDE }
                                "back" -> {
                                    if (activePlayerRequest != null) activePlayerRequest = null
                                    else if (selectedMovie != null) selectedMovie = null
                                    else if (selectedSeries != null) selectedSeries = null
                                    else currentTab = NavTab.HOME
                                }
                            }
                        }
                    }
                }
            }

            // Program & Match Reminder Watcher (alerts 2 minutes before kickoff!)
            LaunchedEffect(reminders) {
                while (reminders.isNotEmpty()) {
                    val nowSec = System.currentTimeMillis() / 1000L
                    val due = reminders.firstOrNull { (it.startEpochSec - nowSec) in -30..120 }
                    if (due != null) {
                        activeReminderBanner = due
                        reminders = reminders.filterNot { it.id == due.id }
                    }
                    delay(10_000L)
                }
            }

            fun pushCloudSyncAsync() {
                val prof = activeProfile ?: return
                scope.launch {
                    val ok = CloudSyncAndRemoteManager.pushSync(
                        profile = prof,
                        favorites = favorites,
                        hiddenItems = settings.hiddenItemKeys,
                        hiddenCategories = settings.hiddenCategoryIds,
                        watchProgress = watchProgress
                    )
                    if (ok) cloudSyncStatus = "☁️ Synchronisé avec le Cloud (Favoris, Reprises & Masqués)"
                }
            }

            fun playLiveChannel(ch: LiveChannel, channelList: List<LiveChannel> = catalog.liveChannels) {
                val prof = activeProfile ?: return
                if (currentLiveChannel != null && currentLiveChannel?.id != ch.id) {
                    previousLiveChannel = currentLiveChannel
                }
                currentLiveChannel = ch
                storage.recordChannelWatch(ch.id)
                topWatchedIds = storage.getTopWatchedChannelIds()
                val primary = XtreamRepository.buildLiveUrl(prof, ch, settings.liveFormat)
                val altFormat = if (settings.liveFormat == LiveFormat.HLS) LiveFormat.TS else LiveFormat.HLS
                val fallback = if (ch.directUrl.isNullOrBlank()) XtreamRepository.buildLiveUrl(prof, ch, altFormat) else null
                activeEpisodeList = emptyList()
                activePlayerRequest = PlayableRequest(
                    title = ch.name,
                    type = "live",
                    streamId = ch.id,
                    imageUrl = ch.icon,
                    primaryUrl = primary,
                    fallbackUrl = fallback,
                    extension = if (settings.liveFormat == LiveFormat.TS) "ts" else "m3u8",
                    channelIndex = channelList.indexOfFirst { it.id == ch.id }
                )
            }

            fun playMovie(movie: VodMovie, resumeMs: Long = 0L) {
                val prof = activeProfile ?: return
                activeEpisodeList = emptyList()
                activePlayerRequest = PlayableRequest(
                    title = movie.name,
                    type = "movie",
                    streamId = movie.id,
                    imageUrl = movie.poster,
                    primaryUrl = XtreamRepository.buildMovieUrl(prof, movie),
                    resumePositionMs = resumeMs,
                    extension = movie.extension
                )
            }

            fun playEpisode(series: SeriesItem, ep: EpisodeItem, allEpisodes: List<EpisodeItem>, resumeMs: Long = 0L) {
                val prof = activeProfile ?: return
                activeEpisodeList = allEpisodes
                activePlayerRequest = PlayableRequest(
                    title = series.name,
                    subtitle = "S${ep.season} E${ep.episodeNum} • ${ep.title}",
                    type = "series",
                    streamId = ep.id,
                    seriesId = series.id,
                    imageUrl = ep.stillUrl ?: series.cover,
                    primaryUrl = XtreamRepository.buildEpisodeUrl(prof, ep),
                    resumePositionMs = resumeMs,
                    extension = ep.extension
                )
            }

            val playing = activePlayerRequest
            if (playing != null && activeProfile != null) {
                val favKey = when (playing.type) {
                    "live" -> "live:${playing.streamId}"
                    "movie" -> "movie:${playing.streamId}"
                    else -> "series:${playing.seriesId ?: playing.streamId}"
                }
                val nextEpCallback: (() -> Unit)? = if (playing.type == "series" && activeEpisodeList.isNotEmpty()) {
                    val idx = activeEpisodeList.indexOfFirst { it.id == playing.streamId }
                    if (idx >= 0 && idx + 1 < activeEpisodeList.size) {
                        val nextEp = activeEpisodeList[idx + 1]
                        val seriesObj = selectedSeries ?: SeriesItem(playing.seriesId ?: "", playing.title, "", playing.imageUrl)
                        ({ playEpisode(seriesObj, nextEp, activeEpisodeList, 0L) })
                    } else null
                } else null

                BoxStreamPlayerScreen(
                    request = playing,
                    strings = strings,
                    bufferProfile = settings.bufferProfile,
                    liveFormat = settings.liveFormat,
                    aspectMode = settings.aspectMode,
                    isFavorite = favorites.contains(favKey),
                    channels = catalog.liveChannels,
                    epgLoader = { streamId ->
                        val prof = activeProfile
                        if (prof != null) xtream.getShortEpg(prof, streamId) else emptyList()
                    },
                    onZapChannel = { nextCh -> playLiveChannel(nextCh) },
                    onLastChannel = previousLiveChannel?.let { prev -> { playLiveChannel(prev) } },
                    onToggleFavorite = {
                        favorites = storage.toggleFavorite(favKey)
                        pushCloudSyncAsync()
                    },
                    onSaveProgress = { posMs, durMs ->
                        val key = if (playing.type == "movie") "movie:${playing.streamId}" else "series:${playing.seriesId}:${playing.streamId}"
                        storage.saveWatchProgress(
                            WatchProgress(
                                key = key,
                                type = playing.type,
                                itemId = playing.streamId,
                                seriesId = playing.seriesId,
                                title = playing.title,
                                subtitle = playing.subtitle,
                                imageUrl = playing.imageUrl,
                                positionMs = posMs,
                                durationMs = durMs,
                                directUrl = playing.primaryUrl,
                                extension = playing.extension
                            )
                        )
                        watchProgress = storage.getWatchProgressList()
                        pushCloudSyncAsync()
                    },
                    onToggleLiveFormat = {
                        val updated = settings.copy(
                            liveFormat = if (settings.liveFormat == LiveFormat.HLS) LiveFormat.TS else LiveFormat.HLS
                        )
                        settings = updated
                        storage.saveSettings(updated)
                    },
                    onCycleAspectMode = {
                        val next = when (settings.aspectMode) {
                            AspectMode.FIT -> AspectMode.FILL
                            AspectMode.FILL -> AspectMode.ZOOM
                            AspectMode.ZOOM -> AspectMode.FIT
                        }
                        val updated = settings.copy(aspectMode = next)
                        settings = updated
                        storage.saveSettings(updated)
                    },
                    onNextEpisode = nextEpCallback,
                    onBack = { activePlayerRequest = null }
                )
            } else if (activeProfile == null) {
                LoginScreen(
                    strings = strings,
                    savedProfiles = savedProfiles,
                    isLoading = isSyncing,
                    errorText = authError,
                    onConnectXtream = { serverUrl, username, password, label ->
                        scope.launch {
                            isSyncing = true
                            authError = null
                            try {
                                val prof = xtream.authenticate(serverUrl, username, password, label)
                                storage.saveProfile(prof)
                                savedProfiles = storage.getProfiles()
                                activeProfile = prof
                            } catch (e: Exception) {
                                authError = e.message ?: "Connexion impossible"
                                isSyncing = false
                            }
                        }
                    },
                    onConnectM3u = { m3uUrl, label ->
                        scope.launch {
                            isSyncing = true
                            authError = null
                            try {
                                val parsed = M3uParser.fetchAndParse(m3uUrl)
                                val cleanUrl = m3uUrl.trim()
                                val host = cleanUrl.removePrefix("https://").removePrefix("http://").substringBefore("/")
                                val prof = AccountProfile(
                                    id = "m3u_${cleanUrl.hashCode()}",
                                    label = label.trim().ifBlank { "M3U ($host)" },
                                    mode = AccountMode.M3U,
                                    m3uUrl = cleanUrl,
                                    lastSyncedAt = System.currentTimeMillis()
                                )
                                catalog = parsed
                                storage.saveCatalogCache(prof.id, parsed)
                                storage.saveProfile(prof)
                                savedProfiles = storage.getProfiles()
                                activeProfile = prof
                                isSyncing = false
                            } catch (e: Exception) {
                                authError = e.message ?: "Erreur M3U"
                                isSyncing = false
                            }
                        }
                    },
                    onSelectSavedProfile = { prof ->
                        authError = null
                        storage.setActiveProfileId(prof.id)
                        activeProfile = prof
                    },
                    onDeleteSavedProfile = { id ->
                        storage.deleteProfile(id)
                        savedProfiles = storage.getProfiles()
                    }
                )
            } else {
                val visibleLiveChannels = remember(catalog.liveChannels, settings.hiddenItemKeys) {
                    catalog.liveChannels.filter { !settings.hiddenItemKeys.contains("live:${it.id}") }
                }
                val visibleVodMovies = remember(catalog.vodMovies, settings.hiddenItemKeys) {
                    catalog.vodMovies.filter { !settings.hiddenItemKeys.contains("movie:${it.id}") }
                }
                val visibleSeriesList = remember(catalog.seriesList, settings.hiddenItemKeys) {
                    catalog.seriesList.filter { !settings.hiddenItemKeys.contains("series:${it.id}") }
                }
                val replayChannels = remember(visibleLiveChannels) { visibleLiveChannels.filter { it.hasArchive } }
                val catalogPosterIndex = remember(catalog.vodMovies, catalog.seriesList) {
                    val map = HashMap<String, String>(catalog.vodMovies.size + catalog.seriesList.size)
                    fun normTitle(raw: String): String = raw
                        .replace(Regex("^\\[[^\\]]+\\]\\s*"), "")
                        .replace(Regex("^[A-Z]{2,3}\\|\\s*"), "")
                        .replace(Regex("\\s*[-–]\\s*\\d{4}.*$"), "")
                        .replace(Regex("\\s*\\(\\d{4}\\).*$"), "")
                        .lowercase()
                        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
                        .trim()
                    catalog.vodMovies.forEach { m ->
                        val p = m.poster
                        if (!p.isNullOrBlank()) {
                            val k = normTitle(m.name)
                            if (k.length >= 3) map.putIfAbsent(k, p)
                        }
                    }
                    catalog.seriesList.forEach { s ->
                        val c = s.cover
                        if (!c.isNullOrBlank()) {
                            val k = normTitle(s.name)
                            if (k.length >= 3) map.putIfAbsent(k, c)
                        }
                    }
                    map
                }
                val hiddenItemTargets = remember(settings.hiddenItemKeys, catalog) {
                    settings.hiddenItemKeys.mapNotNull { key ->
                        when {
                            key.startsWith("live:") -> {
                                val id = key.removePrefix("live:")
                                catalog.liveChannels.find { it.id == id }?.let { ContextMenuTarget(key, it.name, "Chaîne TV") }
                            }
                            key.startsWith("movie:") -> {
                                val id = key.removePrefix("movie:")
                                catalog.vodMovies.find { it.id == id }?.let { ContextMenuTarget(key, it.name, "Film") }
                            }
                            key.startsWith("series:") -> {
                                val id = key.removePrefix("series:")
                                catalog.seriesList.find { it.id == id }?.let { ContextMenuTarget(key, it.name, "Série") }
                            }
                            else -> null
                        }
                    }
                }
                val isAdultCat: (String) -> Boolean = { n ->
                    val l = n.lowercase()
                    l.contains("adult") || l.contains("xxx") || l.contains("+18") || l.contains("18+") || l.contains("porn")
                }
                val visibleLiveCats = remember(catalog.liveCategories, settings.hiddenCategoryIds, settings.hideAdultCategories, settings.preferredRegions) {
                    catalog.liveCategories
                        .filter { !settings.hiddenCategoryIds.contains("live:${it.id}") && (!settings.hideAdultCategories || !isAdultCat(it.name)) }
                        .sortedBy { cat ->
                            val u = cat.name.uppercase()
                            if (settings.preferredRegions.any { r -> u.contains(r) }) 0 else 1
                        }
                }
                val visibleVodCats = remember(catalog.vodCategories, settings.hiddenCategoryIds, settings.hideAdultCategories, settings.preferredRegions) {
                    catalog.vodCategories
                        .filter { !settings.hiddenCategoryIds.contains("vod:${it.id}") && (!settings.hideAdultCategories || !isAdultCat(it.name)) }
                        .sortedBy { cat ->
                            val u = cat.name.uppercase()
                            if (settings.preferredRegions.any { r -> u.contains(r) }) 0 else 1
                        }
                }
                val visibleSeriesCats = remember(catalog.seriesCategories, settings.hiddenCategoryIds, settings.hideAdultCategories, settings.preferredRegions) {
                    catalog.seriesCategories
                        .filter { !settings.hiddenCategoryIds.contains("series:${it.id}") && (!settings.hideAdultCategories || !isAdultCat(it.name)) }
                        .sortedBy { cat ->
                            val u = cat.name.uppercase()
                            if (settings.preferredRegions.any { r -> u.contains(r) }) 0 else 1
                        }
                }
                val topWatchedChannels = remember(topWatchedIds, catalog.liveChannels) {
                    val byId = catalog.liveChannels.associateBy { it.id }
                    topWatchedIds.mapNotNull { byId[it] }
                }

                BackHandler(
                    enabled = contextMenuTarget != null ||
                        showHiddenItemsModal ||
                        showCategoryManagerModal ||
                        showWhatsNewModal ||
                        showOtaModal ||
                        selectedMovie != null ||
                        selectedSeries != null ||
                        currentTab != NavTab.HOME
                ) {
                    when {
                        contextMenuTarget != null -> contextMenuTarget = null
                        showHiddenItemsModal -> showHiddenItemsModal = false
                        showCategoryManagerModal -> showCategoryManagerModal = false
                        showWhatsNewModal -> { storage.setLastSeenVersionCode(BuildConfig.VERSION_CODE); showWhatsNewModal = false }
                        showOtaModal -> if (otaLatestManifest?.mandatory != true) showOtaModal = false
                        selectedMovie != null -> selectedMovie = null
                        selectedSeries != null -> selectedSeries = null
                        currentTab != NavTab.HOME -> currentTab = NavTab.HOME
                    }
                }

                val navItems = listOf(
                    Triple(NavTab.HOME, Icons.Default.Home, strings.navHome),
                    Triple(NavTab.LIVE, Icons.Default.LiveTv, strings.navLive),
                    Triple(NavTab.MOVIES, Icons.Default.Movie, strings.navMovies),
                    Triple(NavTab.SERIES, Icons.Default.Tv, strings.navSeries),
                    Triple(NavTab.FAVORITES, Icons.Default.Favorite, strings.navFavorites),
                    Triple(NavTab.SEARCH, Icons.Default.Search, strings.navSearch),
                    Triple(NavTab.SETTINGS, Icons.Default.Settings, strings.navSettings)
                )

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF241705), BoxColors.BgBlack, Color(0xFF070A12))
                            )
                        )
                ) {
                    // Ambient Gold Glow behind all translucent glass screens (exact macOS parity)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(BoxColors.Gold.copy(alpha = 0.16f), Color.Transparent),
                                    radius = 950f
                                )
                            )
                    )
                    val isTvOrLandscape = maxWidth >= 720.dp

                    @Composable
                    fun MainContent(modifier: Modifier) {
                        Box(modifier = modifier) {
                            when {
                                selectedMovie != null -> {
                                    val m = selectedMovie!!
                                    MovieDetailScreen(
                                        movie = m,
                                        profile = activeProfile!!,
                                        xtream = xtream,
                                        strings = strings,
                                        isFavorite = favorites.contains("movie:${m.id}"),
                                        savedProgress = watchProgress.find { it.key == "movie:${m.id}" },
                                        onPlay = { resume -> playMovie(m, resume) },
                                        onToggleFavorite = { favorites = storage.toggleFavorite("movie:${m.id}") },
                                        onBack = { selectedMovie = null }
                                    )
                                }
                                selectedSeries != null -> {
                                    val s = selectedSeries!!
                                    SeriesDetailScreen(
                                        series = s,
                                        profile = activeProfile!!,
                                        xtream = xtream,
                                        strings = strings,
                                        isFavorite = favorites.contains("series:${s.id}"),
                                        watchProgress = watchProgress,
                                        onPlayEpisode = { ep, allEps, resume -> playEpisode(s, ep, allEps, resume) },
                                        onToggleFavorite = { favorites = storage.toggleFavorite("series:${s.id}") },
                                        onBack = { selectedSeries = null }
                                    )
                                }
                                else -> when (currentTab) {
                                    NavTab.HOME -> HomeScreen(
                                        strings = strings,
                                        profile = activeProfile!!,
                                        catalog = catalog,
                                        watchProgress = watchProgress,
                                        favorites = favorites,
                                        isSyncing = isSyncing,
                                        onOpenLive = { playLiveChannel(it) },
                                        onOpenMovie = { selectedMovie = it },
                                        onOpenSeries = { selectedSeries = it },
                                        onResumeProgress = { wp ->
                                            if (wp.type == "movie") {
                                                val found = catalog.vodMovies.find { it.id == wp.itemId }
                                                if (found != null) playMovie(found, wp.positionMs)
                                            } else if (!wp.directUrl.isNullOrBlank()) {
                                                activeEpisodeList = emptyList()
                                                activePlayerRequest = PlayableRequest(
                                                    title = wp.title,
                                                    subtitle = wp.subtitle,
                                                    type = wp.type,
                                                    streamId = wp.itemId,
                                                    seriesId = wp.seriesId,
                                                    imageUrl = wp.imageUrl,
                                                    primaryUrl = wp.directUrl,
                                                    resumePositionMs = wp.positionMs,
                                                    extension = wp.extension
                                                )
                                            }
                                        },
                                        onNavigateTab = { currentTab = it },
                                        onResync = { scope.launch { syncProfileCatalog(activeProfile!!, forceNetwork = true) } },
                                        onSwitchAccount = {
                                            storage.setActiveProfileId(null)
                                            catalog = CatalogBundle()
                                            selectedMovie = null
                                            selectedSeries = null
                                            activeProfile = null
                                        },
                                        topWatchedChannels = topWatchedChannels
                                    )
                                    NavTab.LIVE -> LiveScreen(
                                        strings = strings,
                                        categories = visibleLiveCats,
                                        channels = visibleLiveChannels,
                                        favorites = favorites,
                                        isTv = isTvOrLandscape,
                                        initialFocusId = lastFocusedLiveId,
                                        onLongClickChannel = { ch -> contextMenuTarget = ContextMenuTarget("live:${ch.id}", ch.name, "Chaîne TV") }
                                    ) { ch, list ->
                                        lastFocusedLiveId = ch.id
                                        playLiveChannel(ch, list)
                                    }
                                    NavTab.GUIDE -> EpgGuideScreen(
                                        profile = activeProfile!!,
                                        xtream = xtream,
                                        channels = visibleLiveChannels,
                                        favorites = favorites,
                                        reminders = reminders,
                                        onPlayLive = { ch -> playLiveChannel(ch) },
                                        onStartOver = { ch, prog ->
                                            val durMin = ((prog.endEpochSec - prog.startEpochSec) / 60L).toInt().coerceIn(15, 360)
                                            val tsUrl = XtreamRepository.buildReplayUrl(activeProfile!!, ch.id, prog.startEpochSec, durMin, prog.rawServerStart, "ts")
                                            val hlsUrl = XtreamRepository.buildReplayUrl(activeProfile!!, ch.id, prog.startEpochSec, durMin, prog.rawServerStart, "m3u8")
                                            activeEpisodeList = emptyList()
                                            activePlayerRequest = PlayableRequest(
                                                title = "${ch.name} — ${prog.title}",
                                                subtitle = "StartOver · ${prog.startTimeText}",
                                                type = "replay",
                                                streamId = ch.id,
                                                imageUrl = ch.icon,
                                                primaryUrl = tsUrl,
                                                fallbackUrl = hlsUrl,
                                                extension = "ts"
                                            )
                                        },
                                        onToggleReminder = { rem ->
                                            reminders = if (reminders.any { it.id == rem.id }) reminders.filterNot { it.id == rem.id } else reminders + rem
                                        }
                                    )
                                    NavTab.MULTIVIEW -> MultiViewTvScreen(
                                        profile = activeProfile!!,
                                        liveFormat = settings.liveFormat,
                                        bufferProfile = settings.bufferProfile,
                                        channels = visibleLiveChannels,
                                        onBack = { currentTab = NavTab.HOME }
                                    )
                                    NavTab.MOVIES -> MoviesScreen(
                                        strings = strings,
                                        categories = visibleVodCats,
                                        movies = visibleVodMovies,
                                        isTv = isTvOrLandscape,
                                        initialFocusId = lastFocusedMovieId,
                                        onLongClickMovie = { m -> contextMenuTarget = ContextMenuTarget("movie:${m.id}", m.name, "Film") }
                                    ) {
                                        lastFocusedMovieId = it.id
                                        selectedMovie = it
                                    }
                                    NavTab.SERIES -> SeriesScreen(
                                        strings = strings,
                                        categories = visibleSeriesCats,
                                        seriesList = visibleSeriesList,
                                        isTv = isTvOrLandscape,
                                        initialFocusId = lastFocusedSeriesId,
                                        onLongClickSeries = { s -> contextMenuTarget = ContextMenuTarget("series:${s.id}", s.name, "Série") }
                                    ) {
                                        lastFocusedSeriesId = it.id
                                        selectedSeries = it
                                    }
                                    NavTab.REPLAY -> ReplayScreen(
                                        profile = activeProfile!!,
                                        xtream = xtream,
                                        categories = visibleLiveCats,
                                        replayChannels = replayChannels,
                                        catalogPosterIndex = catalogPosterIndex,
                                        onLongClickChannel = { ch -> contextMenuTarget = ContextMenuTarget("live:${ch.id}", ch.name, "Chaîne TV") }
                                    ) { ch, prog ->
                                        val durMin = ((prog.endEpochSec - prog.startEpochSec) / 60L).toInt().coerceIn(15, 360)
                                        val tsUrl = XtreamRepository.buildReplayUrl(activeProfile!!, ch.id, prog.startEpochSec, durMin, prog.rawServerStart, "ts")
                                        val hlsUrl = XtreamRepository.buildReplayUrl(activeProfile!!, ch.id, prog.startEpochSec, durMin, prog.rawServerStart, "m3u8")
                                        activeEpisodeList = emptyList()
                                        activePlayerRequest = PlayableRequest(
                                            title = "${ch.name} — ${prog.title}",
                                            subtitle = "Replay · ${prog.startTimeText}",
                                            type = "replay",
                                            streamId = ch.id,
                                            imageUrl = ch.icon,
                                            primaryUrl = tsUrl,
                                            fallbackUrl = hlsUrl,
                                            extension = "ts"
                                        )
                                    }
                                    NavTab.FAVORITES -> FavoritesScreen(strings, catalog, favorites, { playLiveChannel(it) }, { selectedMovie = it }, { selectedSeries = it })
                                    NavTab.SEARCH -> SearchScreen(strings, catalog, remoteSearchQuery, { playLiveChannel(it) }, { selectedMovie = it }, { selectedSeries = it })
                                    NavTab.SETTINGS -> SettingsScreen(
                                        strings = strings,
                                        profile = activeProfile!!,
                                        settings = settings,
                                        catalog = catalog,
                                        isSyncing = isSyncing,
                                        otaChecking = otaChecking,
                                        otaStatusMessage = otaStatusMessage,
                                        otaUpdateAvailable = otaLatestManifest?.let { UpdateManager.isUpdateAvailable(it) } == true,
                                        onCheckOtaManual = { scope.launch { performOtaCheck(userTriggered = true) } },
                                        onUpdateSettings = { updated -> settings = updated; storage.saveSettings(updated) },
                                        onOpenCategoryManager = { showCategoryManagerModal = true },
                                        onOpenHiddenItemsManager = { showHiddenItemsModal = true },
                                        onOpenOnboarding = { showOnboardingModal = true },
                                        onOpenQrRemote = {
                                            scope.launch { CloudSyncAndRemoteManager.registerRemoteSession(remoteSessionCode, activeProfile?.username ?: "TV") }
                                            showQrRemoteModal = true
                                        },
                                        onTriggerCloudSync = { pushCloudSyncAsync() },
                                        cloudSyncStatus = cloudSyncStatus,
                                        onResync = { scope.launch { syncProfileCatalog(activeProfile!!, forceNetwork = true) } },
                                        onSwitchAccount = {
                                            storage.setActiveProfileId(null)
                                            catalog = CatalogBundle()
                                            selectedMovie = null
                                            selectedSeries = null
                                            activeProfile = null
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (isTvOrLandscape) {
                        // Exact macOS Apple TV Shell: Fullscreen Home Hub (no sidebar) + Floating Top Pill Bar on Browse tabs!
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (currentTab != NavTab.HOME && selectedMovie == null && selectedSeries == null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    // Unified Translucent Glass Capsule (Home + BOXSTREAM BETA + Tabs — exact macOS Screenshot 1 & 2)
                                    Row(
                                        modifier = Modifier
                                            .background(Color.White.copy(alpha = 0.07f), CircleShape)
                                            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        TopGlassIconButton(Icons.Default.Home, strings.navHome) {
                                            selectedMovie = null; selectedSeries = null; currentTab = NavTab.HOME
                                        }
                                        BoxStreamWordmarkRow(fontSize = 18)

                                        Row(
                                            modifier = Modifier.padding(start = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            buildList {
                                                add(NavTab.LIVE to strings.navLive)
                                                add(NavTab.GUIDE to "Guide TV")
                                                add(NavTab.MOVIES to strings.navMovies)
                                                add(NavTab.SERIES to strings.navSeries)
                                                if (replayChannels.isNotEmpty()) add(NavTab.REPLAY to "Replay")
                                                add(NavTab.MULTIVIEW to "Multi-Vue")
                                                add(NavTab.FAVORITES to strings.navFavorites)
                                            }.forEach { (tab, label) ->
                                                val active = currentTab == tab
                                                Box(
                                                    modifier = Modifier
                                                        .tvFocusableCard(
                                                            shape = CircleShape,
                                                            selected = active,
                                                            normalBg = if (active) BoxColors.Gold else Color.Transparent,
                                                            focusedBg = BoxColors.Gold,
                                                            onClick = { selectedMovie = null; selectedSeries = null; currentTab = tab }
                                                        )
                                                        .padding(horizontal = 16.dp, vertical = 7.dp)
                                                ) {
                                                    Text(
                                                        label,
                                                        color = if (active) Color.Black else Color.White,
                                                        fontWeight = if (active) FontWeight.Black else FontWeight.SemiBold,
                                                        fontSize = 13.sp
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Right Translucent Circular Action Buttons
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TopGlassIconButton(Icons.Default.Search, strings.navSearch) { currentTab = NavTab.SEARCH }
                                        TopGlassIconButton(Icons.Default.Settings, strings.navSettings) { currentTab = NavTab.SETTINGS }
                                        TopGlassIconButton(Icons.Default.Person, "Profils", accentGold = true) {
                                            storage.setActiveProfileId(null)
                                            catalog = CatalogBundle()
                                            selectedMovie = null; selectedSeries = null; activeProfile = null
                                        }
                                    }
                                }
                            }
                            MainContent(modifier = Modifier.weight(1f).fillMaxWidth())
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            MainContent(modifier = Modifier.weight(1f).fillMaxWidth())
                            Row(
                                modifier = Modifier.fillMaxWidth().background(BoxColors.BgSurface).padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val mobileTabs = listOf(
                                    Triple(NavTab.HOME, Icons.Default.Home, strings.navHome),
                                    Triple(NavTab.LIVE, Icons.Default.LiveTv, strings.navLive),
                                    Triple(NavTab.MOVIES, Icons.Default.Movie, strings.navMovies),
                                    Triple(NavTab.SERIES, Icons.Default.Tv, strings.navSeries),
                                    Triple(NavTab.SEARCH, Icons.Default.Search, strings.navSearch),
                                    Triple(NavTab.SETTINGS, Icons.Default.Settings, strings.navSettings)
                                )
                                mobileTabs.forEach { (tab, icon, label) ->
                                    val active = currentTab == tab && selectedMovie == null && selectedSeries == null
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .tvFocusableCard(selected = active, normalBg = Color.Transparent, onClick = { selectedMovie = null; selectedSeries = null; currentTab = tab })
                                            .padding(vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(icon, contentDescription = label, tint = if (active) BoxColors.Gold else BoxColors.TextSecondary, modifier = Modifier.size(20.dp))
                                        Text(label, color = if (active) BoxColors.Gold else BoxColors.TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }

                    val catalogEmpty = catalog.liveChannels.isEmpty() && catalog.vodMovies.isEmpty() && catalog.seriesList.isEmpty()
                    if (isSyncing && catalogEmpty) {
                        Column(
                            modifier = Modifier.fillMaxSize().background(BoxColors.BgBlack.copy(alpha = 0.88f)),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = BoxColors.Gold, strokeWidth = 4.dp)
                            Spacer(Modifier.height(14.dp))
                            Text(strings.loadingCatalog, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (showCategoryManagerModal && activePlayerRequest == null) {
                    CategoryManagerModal(
                        liveCategories = catalog.liveCategories,
                        vodCategories = catalog.vodCategories,
                        seriesCategories = catalog.seriesCategories,
                        hiddenCategoryIds = settings.hiddenCategoryIds,
                        onToggleHide = { key ->
                            val next = if (settings.hiddenCategoryIds.contains(key)) settings.hiddenCategoryIds - key else settings.hiddenCategoryIds + key
                            settings = settings.copy(hiddenCategoryIds = next)
                            storage.saveSettings(settings)
                        },
                        onShowAll = {
                            settings = settings.copy(hiddenCategoryIds = emptySet())
                            storage.saveSettings(settings)
                        },
                        onClose = { showCategoryManagerModal = false }
                    )
                }

                if (showHiddenItemsModal && activePlayerRequest == null) {
                    HiddenItemsManagerModal(
                        hiddenItems = hiddenItemTargets,
                        onUnhideItem = { key ->
                            settings = settings.copy(hiddenItemKeys = settings.hiddenItemKeys - key)
                            storage.saveSettings(settings)
                        },
                        onUnhideAll = {
                            settings = settings.copy(hiddenItemKeys = emptySet())
                            storage.saveSettings(settings)
                        },
                        onClose = { showHiddenItemsModal = false }
                    )
                }

                val activeCtx = contextMenuTarget
                if (activeCtx != null && activePlayerRequest == null) {
                    ItemContextMenuModal(
                        target = activeCtx,
                        isFavorite = favorites.contains(activeCtx.key),
                        onToggleFavorite = { favorites = storage.toggleFavorite(activeCtx.key) },
                        onHideItem = {
                            settings = settings.copy(hiddenItemKeys = settings.hiddenItemKeys + activeCtx.key)
                            storage.saveSettings(settings)
                        },
                        onDismiss = { contextMenuTarget = null }
                    )
                }

                if (showOnboardingModal && activePlayerRequest == null && !showOtaModal) {
                    OnboardingPersonalizationModal(
                        settings = settings,
                        onComplete = { updated ->
                            settings = updated
                            storage.saveSettings(updated)
                            storage.setOnboardingCompleted(true)
                            showOnboardingModal = false
                        }
                    )
                }

                if (showWhatsNewModal && activePlayerRequest == null && !showOtaModal) {
                    WhatsNewModal(
                        versionName = BuildConfig.VERSION_NAME,
                        onDismiss = {
                            storage.setLastSeenVersionCode(BuildConfig.VERSION_CODE)
                            showWhatsNewModal = false
                        }
                    )
                }

                if (showQrRemoteModal && activePlayerRequest == null) {
                    QrRemoteModal(
                        code = remoteSessionCode,
                        onClose = { showQrRemoteModal = false }
                    )
                }

                val bannerRem = activeReminderBanner
                if (bannerRem != null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(24.dp)
                            .background(BoxColors.BgSurface, androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                            .border(2.dp, BoxColors.Gold, androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.width(260.dp)) {
                            Text("🔔 Début imminent (${bannerRem.startTimeText})", color = BoxColors.Gold, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            Text(bannerRem.programTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(bannerRem.channel.name, color = BoxColors.TextSecondary, fontSize = 12.sp)
                        }
                        Box(
                            modifier = Modifier
                                .tvFocusableCard(shape = CircleShape, normalBg = BoxColors.Gold, onClick = {
                                    activeReminderBanner = null
                                    playLiveChannel(bannerRem.channel)
                                })
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Text("Basculer maintenant", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                        Box(
                            modifier = Modifier
                                .tvFocusableCard(shape = CircleShape, normalBg = Color.White.copy(alpha = 0.12f), onClick = { activeReminderBanner = null })
                                .padding(horizontal = 10.dp, vertical = 9.dp)
                        ) {
                            Text("✕", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                val modalManifest = otaLatestManifest
                if (showOtaModal && modalManifest != null && activePlayerRequest == null) {
                    OtaUpdateModal(
                        manifest = modalManifest,
                        language = settings.language,
                        strings = strings,
                        downloadPct = otaDownloadPct,
                        verifying = otaVerifying,
                        needsUnknownSources = otaNeedsUnknownSources,
                        error = otaError,
                        onPrimaryAction = {
                            if (otaNeedsUnknownSources) {
                                if (UpdateManager.canInstallPackages(context)) {
                                    otaNeedsUnknownSources = false
                                    val cached = otaReadyApkFile?.takeIf { it.exists() }
                                    if (cached != null) UpdateManager.launchApkInstaller(context, cached)
                                    else startOtaDownloadAndInstall(modalManifest)
                                } else {
                                    UpdateManager.openUnknownSourcesSettings(context)
                                }
                            } else {
                                startOtaDownloadAndInstall(modalManifest)
                            }
                        },
                        onDismiss = { showOtaModal = false }
                    )
                }
            }
            if (showBootSplash) {
                BootSplashOverlay(onFinished = { showBootSplash = false })
            }
        }
    }
}
