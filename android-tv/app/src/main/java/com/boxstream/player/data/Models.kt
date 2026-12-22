package com.boxstream.player.data

enum class AccountMode {
    XTREAM,
    M3U
}

data class AccountProfile(
    val id: String,
    val label: String,
    val mode: AccountMode,
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val m3uUrl: String = "",
    val status: String = "Active",
    val expDate: String? = null,
    val createdAt: String? = null,
    val isTrial: Boolean = false,
    val activeCons: String? = null,
    val maxConnections: String? = null,
    val serverTimezone: String? = null,
    val allowedFormats: String? = null,
    val lastSyncedAt: Long = 0L
)

data class CategoryItem(
    val id: String,
    val name: String
)

data class LiveChannel(
    val id: String,
    val name: String,
    val categoryId: String,
    val icon: String? = null,
    val epgChannelId: String? = null,
    val directUrl: String? = null,
    val hasArchive: Boolean = false,
    val archiveDurationDays: Int = 0
)

data class VodMovie(
    val id: String,
    val name: String,
    val categoryId: String,
    val poster: String? = null,
    val rating: String? = null,
    val extension: String = "mp4",
    val directUrl: String? = null,
    val addedAt: Long = 0L
)

data class VodDetail(
    val id: String,
    val title: String,
    val plot: String = "",
    val cast: String = "",
    val director: String = "",
    val genre: String = "",
    val releaseDate: String = "",
    val duration: String = "",
    val rating: String = "",
    val backdrop: String? = null,
    val poster: String? = null,
    val youtubeTrailer: String = ""
)

data class SeriesItem(
    val id: String,
    val name: String,
    val categoryId: String,
    val cover: String? = null,
    val rating: String? = null,
    val plot: String? = null,
    val directUrl: String? = null,
    val lastModified: Long = 0L
)

data class EpisodeItem(
    val id: String,
    val season: Int,
    val episodeNum: Int,
    val title: String,
    val extension: String = "mp4",
    val duration: String = "",
    val plot: String = "",
    val stillUrl: String? = null,
    val directUrl: String? = null
)

data class SeriesDetail(
    val id: String,
    val title: String,
    val plot: String = "",
    val cast: String = "",
    val genre: String = "",
    val releaseDate: String = "",
    val rating: String = "",
    val cover: String? = null,
    val backdrop: String? = null,
    val youtubeTrailer: String = "",
    val seasons: Map<Int, List<EpisodeItem>> = emptyMap()
)

data class EpgItem(
    val id: String,
    val title: String,
    val description: String = "",
    val startEpochSec: Long = 0L,
    val endEpochSec: Long = 0L,
    val startTimeText: String = "",
    val endTimeText: String = "",
    val hasArchive: Boolean = false,
    val rawServerStart: String = "",
    val dayKey: String = "",
    val timeOnlyText: String = ""
)

data class WatchProgress(
    val key: String, // "movie:<id>" or "series:<seriesId>:<epId>"
    val type: String, // "movie" | "series"
    val itemId: String,
    val seriesId: String? = null,
    val title: String,
    val subtitle: String? = null,
    val imageUrl: String? = null,
    val positionMs: Long,
    val durationMs: Long,
    val directUrl: String? = null,
    val extension: String = "mp4",
    val updatedAt: Long = System.currentTimeMillis()
)

enum class AppLanguage(val code: String) {
    FR("fr"),
    EN("en"),
    HE("he")
}

enum class BufferProfile(val minBufferMs: Int, val maxBufferMs: Int, val playMs: Int, val rebufferMs: Int) {
    FAST(3000, 15000, 800, 1500),
    BALANCED(6000, 30000, 1500, 3000),
    ANTI_FREEZE(10000, 50000, 2500, 5000)
}

enum class LiveFormat {
    HLS,
    TS
}

enum class AspectMode {
    FIT,
    FILL,
    ZOOM
}

data class PlayerSettings(
    val language: AppLanguage = AppLanguage.FR,
    val liveFormat: LiveFormat = LiveFormat.HLS,
    val bufferProfile: BufferProfile = BufferProfile.BALANCED,
    val aspectMode: AspectMode = AspectMode.FIT,
    val autoCheckUpdates: Boolean = true,
    val hideAdultCategories: Boolean = true,
    val hiddenCategoryIds: Set<String> = emptySet(),
    val hiddenItemKeys: Set<String> = emptySet(),
    val preferredRegions: Set<String> = emptySet()
)

data class UpdateChangelog(
    val fr: String = "",
    val en: String = "",
    val he: String = ""
)

data class AppUpdateManifest(
    val appId: String = "com.boxstream.player",
    val versionCode: Int = 0,
    val versionName: String = "",
    val apkUrl: String = "",
    val sha256: String = "",
    val sizeBytes: Long = 0L,
    val mandatory: Boolean = false,
    val changelog: UpdateChangelog = UpdateChangelog(),
    val publishedAt: String = ""
)

data class CatalogBundle(
    val liveCategories: List<CategoryItem> = emptyList(),
    val liveChannels: List<LiveChannel> = emptyList(),
    val vodCategories: List<CategoryItem> = emptyList(),
    val vodMovies: List<VodMovie> = emptyList(),
    val seriesCategories: List<CategoryItem> = emptyList(),
    val seriesList: List<SeriesItem> = emptyList()
)

data class PlayableRequest(
    val title: String,
    val subtitle: String? = null,
    val type: String, // "live" | "movie" | "series"
    val streamId: String,
    val seriesId: String? = null,
    val imageUrl: String? = null,
    val primaryUrl: String,
    val fallbackUrl: String? = null,
    val resumePositionMs: Long = 0L,
    val extension: String = "m3u8",
    val channelIndex: Int = -1
)
