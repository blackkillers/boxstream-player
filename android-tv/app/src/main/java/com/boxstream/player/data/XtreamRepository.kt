package com.boxstream.player.data

import android.util.Base64
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap

class XtreamRepository {
    private val gson = Gson()

    private fun normalizeHost(raw: String): String {
        var trimmed = raw.trim().trimEnd('/')
        if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed = "https://$trimmed"
        }
        return trimmed
    }

    private fun buildApiUrl(serverUrl: String, username: String, password: String, action: String? = null, extra: Map<String, String> = emptyMap()): String {
        val base = normalizeHost(serverUrl)
        val parsed = "$base/player_api.php".toHttpUrlOrNull()
            ?: throw IllegalArgumentException("URL serveur invalide: $serverUrl")
        val builder = parsed.newBuilder()
            .addQueryParameter("username", username.trim())
            .addQueryParameter("password", password.trim())
        if (!action.isNullOrBlank()) {
            builder.addQueryParameter("action", action)
        }
        extra.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build().toString()
    }

    private suspend fun getJsonElement(url: String): JsonElement = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).get().build()
        HttpClients.shared.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("HTTP ${resp.code}: ${resp.message}")
            }
            val body = resp.body ?: throw IOException("Réponse vide du serveur")
            body.charStream().buffered(16 * 1024).use { reader ->
                val parsed = JsonParser.parseReader(reader)
                if (parsed == null || parsed.isJsonNull) throw IOException("Réponse vide du serveur")
                parsed
            }
        }
    }

    private fun JsonObject.str(vararg keys: String): String {
        for (k in keys) {
            val el = get(k)
            if (el != null && !el.isJsonNull && el.isJsonPrimitive) {
                return try { el.asString } catch (_: Exception) { "" }
            }
        }
        return ""
    }

    private fun JsonObject.longVal(vararg keys: String): Long {
        for (k in keys) {
            val el = get(k)
            if (el != null && !el.isJsonNull) {
                val parsed = el.asString.toLongOrNull()
                if (parsed != null) return parsed
            }
        }
        return 0L
    }

    suspend fun authenticate(serverUrl: String, username: String, password: String, customLabel: String = ""): AccountProfile {
        val cleanHost = normalizeHost(serverUrl)
        val root = getJsonElement(buildApiUrl(cleanHost, username, password)).asJsonObject
        val userInfo = root.getAsJsonObject("user_info")
            ?: throw IOException("Identifiants invalides (user_info manquant)")
        val auth = userInfo.str("auth")
        if (auth == "0") {
            throw IOException("Identifiants refusés par le serveur")
        }
        val status = userInfo.str("status").ifBlank { "Active" }
        val expTs = userInfo.str("exp_date").toLongOrNull()
        val expFormatted = expTs?.let {
            if (it > 0) SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(it * 1000L)) else null
        }
        val createdTs = userInfo.str("created_at").toLongOrNull()
        val createdFormatted = createdTs?.let {
            if (it > 0) SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(it * 1000L)) else null
        }
        val serverInfo = root.get("server_info")?.asJsonObjectOrNull()
        val allowedFmts = userInfo.get("allowed_output_formats")?.let { el ->
            if (el.isJsonArray) el.asJsonArray.mapNotNull { it.takeIf { p -> p.isJsonPrimitive }?.asString }.joinToString(", ") else null
        }

        val label = customLabel.trim().ifBlank {
            cleanHost.removePrefix("https://").removePrefix("http://").substringBefore("/")
        }
        return AccountProfile(
            id = "xtream_${username.trim()}_${cleanHost.hashCode()}",
            label = "$username ($label)",
            mode = AccountMode.XTREAM,
            serverUrl = cleanHost,
            username = username.trim(),
            password = password.trim(),
            status = status,
            expDate = expFormatted,
            createdAt = createdFormatted,
            isTrial = userInfo.str("is_trial") == "1",
            activeCons = userInfo.str("active_cons").ifBlank { null },
            maxConnections = userInfo.str("max_connections").ifBlank { null },
            serverTimezone = serverInfo?.str("timezone")?.ifBlank { null },
            allowedFormats = allowedFmts?.ifBlank { null },
            lastSyncedAt = System.currentTimeMillis()
        )
    }

    suspend fun loadFullCatalog(profile: AccountProfile): CatalogBundle = coroutineScope {
        val s = profile.serverUrl
        val u = profile.username
        val p = profile.password

        val liveCatsJob = async { safeArray(buildApiUrl(s, u, p, "get_live_categories")) }
        val liveStreamsJob = async { safeArray(buildApiUrl(s, u, p, "get_live_streams")) }
        val vodCatsJob = async { safeArray(buildApiUrl(s, u, p, "get_vod_categories")) }
        val vodStreamsJob = async { safeArray(buildApiUrl(s, u, p, "get_vod_streams")) }
        val seriesCatsJob = async { safeArray(buildApiUrl(s, u, p, "get_series_categories")) }
        val seriesListJob = async { safeArray(buildApiUrl(s, u, p, "get_series")) }

        val liveCats = parseCategories(liveCatsJob.await())
        val vodCats = parseCategories(vodCatsJob.await())
        val seriesCats = parseCategories(seriesCatsJob.await())

        val liveChannels = liveStreamsJob.await().mapNotNull { el ->
            val obj = el.asJsonObjectOrNull() ?: return@mapNotNull null
            val id = obj.str("stream_id", "id")
            val name = obj.str("name")
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            LiveChannel(
                id = id,
                name = name,
                categoryId = obj.str("category_id"),
                icon = obj.str("stream_icon").ifBlank { null },
                epgChannelId = obj.str("epg_channel_id").ifBlank { null },
                hasArchive = obj.str("tv_archive") == "1",
                archiveDurationDays = obj.str("tv_archive_duration").toIntOrNull() ?: 0
            )
        }

        val vodMovies = vodStreamsJob.await().mapNotNull { el ->
            val obj = el.asJsonObjectOrNull() ?: return@mapNotNull null
            val id = obj.str("stream_id", "id")
            val name = obj.str("name")
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            VodMovie(
                id = id,
                name = name,
                categoryId = obj.str("category_id"),
                poster = obj.str("stream_icon").ifBlank { null },
                rating = obj.str("rating", "rating_5based").ifBlank { null },
                extension = obj.str("container_extension").ifBlank { "mp4" },
                addedAt = obj.longVal("added")
            )
        }

        val seriesList = seriesListJob.await().mapNotNull { el ->
            val obj = el.asJsonObjectOrNull() ?: return@mapNotNull null
            val id = obj.str("series_id", "id")
            val name = obj.str("name")
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            SeriesItem(
                id = id,
                name = name,
                categoryId = obj.str("category_id"),
                cover = obj.str("cover").ifBlank { null },
                rating = obj.str("rating", "rating_5based").ifBlank { null },
                plot = obj.str("plot").ifBlank { null },
                lastModified = obj.longVal("last_modified")
            )
        }

        CatalogBundle(
            liveCategories = liveCats,
            liveChannels = liveChannels,
            vodCategories = vodCats,
            vodMovies = vodMovies,
            seriesCategories = seriesCats,
            seriesList = seriesList
        )
    }

    private suspend fun safeArray(url: String): JsonArray {
        return try {
            val el = getJsonElement(url)
            if (el.isJsonArray) el.asJsonArray else JsonArray()
        } catch (_: Exception) {
            JsonArray()
        }
    }

    private fun parseCategories(arr: JsonArray): List<CategoryItem> {
        return arr.mapNotNull { el ->
            val obj = el.asJsonObjectOrNull() ?: return@mapNotNull null
            val id = obj.str("category_id")
            val name = obj.str("category_name")
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            CategoryItem(id = id, name = name)
        }
    }

    suspend fun getVodInfo(profile: AccountProfile, vodId: String): VodDetail? {
        return try {
            val root = getJsonElement(
                buildApiUrl(profile.serverUrl, profile.username, profile.password, "get_vod_info", mapOf("vod_id" to vodId))
            ).asJsonObjectOrNull() ?: return null
            val info = root.get("info")?.asJsonObjectOrNull() ?: JsonObject()
            val movieData = root.get("movie_data")?.asJsonObjectOrNull() ?: JsonObject()
            val backdrops = info.get("backdrop_path")
            val backdropUrl = when {
                backdrops != null && backdrops.isJsonArray && backdrops.asJsonArray.size() > 0 ->
                    backdrops.asJsonArray[0]?.takeIf { it.isJsonPrimitive }?.asString
                backdrops != null && backdrops.isJsonPrimitive -> backdrops.asString
                else -> null
            }
            VodDetail(
                id = vodId,
                title = info.str("name", "o_name").ifBlank { movieData.str("name") },
                plot = info.str("plot", "description", "overview"),
                cast = info.str("cast", "actors"),
                director = info.str("director"),
                genre = info.str("genre"),
                releaseDate = info.str("releasedate", "release_date", "year"),
                duration = info.str("duration"),
                rating = info.str("rating", "rating_5based"),
                backdrop = backdropUrl?.ifBlank { null },
                poster = info.str("cover_big", "movie_image").ifBlank { null },
                youtubeTrailer = info.str("youtube_trailer")
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getSeriesInfo(profile: AccountProfile, seriesId: String): SeriesDetail? {
        return try {
            val root = getJsonElement(
                buildApiUrl(profile.serverUrl, profile.username, profile.password, "get_series_info", mapOf("series_id" to seriesId))
            ).asJsonObjectOrNull() ?: return null
            val info = root.get("info")?.asJsonObjectOrNull() ?: JsonObject()
            val episodesEl = root.get("episodes")
            val seasonsMap = sortedMapOf<Int, MutableList<EpisodeItem>>()

            fun addEpisodeArray(arr: JsonArray, defaultSeasonNum: Int) {
                arr.forEach { epEl ->
                    val ep = epEl.asJsonObjectOrNull() ?: return@forEach
                    val epId = ep.str("id")
                    if (epId.isBlank()) return@forEach
                    val epInfo = ep.get("info")?.asJsonObjectOrNull()
                    val seasonNum = ep.str("season").toIntOrNull() ?: defaultSeasonNum
                    val targetList = seasonsMap.getOrPut(seasonNum) { mutableListOf() }
                    targetList.add(
                        EpisodeItem(
                            id = epId,
                            season = seasonNum,
                            episodeNum = ep.str("episode_num").toIntOrNull() ?: (targetList.size + 1),
                            title = ep.str("title").ifBlank { "Épisode ${targetList.size + 1}" },
                            extension = ep.str("container_extension").ifBlank { "mp4" },
                            duration = epInfo?.str("duration").orEmpty(),
                            plot = epInfo?.str("plot", "overview", "description").orEmpty(),
                            stillUrl = epInfo?.str("movie_image")?.ifBlank { null }
                        )
                    )
                }
            }

            if (episodesEl != null && episodesEl.isJsonObject) {
                val episodesObj = episodesEl.asJsonObject
                for (seasonKey in episodesObj.keySet()) {
                    val arr = episodesObj.get(seasonKey)
                    if (arr != null && arr.isJsonArray) {
                        addEpisodeArray(arr.asJsonArray, seasonKey.toIntOrNull() ?: 1)
                    }
                }
            } else if (episodesEl != null && episodesEl.isJsonArray) {
                val outerArr = episodesEl.asJsonArray
                outerArr.forEachIndexed { idx, item ->
                    if (item.isJsonArray) {
                        addEpisodeArray(item.asJsonArray, idx + 1)
                    } else if (item.isJsonObject) {
                        val epObj = item.asJsonObject
                        val single = JsonArray().apply { add(epObj) }
                        addEpisodeArray(single, epObj.str("season").toIntOrNull() ?: 1)
                    }
                }
            }

            seasonsMap.values.forEach { list -> list.sortBy { it.episodeNum } }

            val backdrops = info.get("backdrop_path")
            val backdropUrl = when {
                backdrops != null && backdrops.isJsonArray && backdrops.asJsonArray.size() > 0 ->
                    backdrops.asJsonArray[0]?.takeIf { it.isJsonPrimitive }?.asString
                backdrops != null && backdrops.isJsonPrimitive -> backdrops.asString
                else -> null
            }

            SeriesDetail(
                id = seriesId,
                title = info.str("name"),
                plot = info.str("plot", "description", "overview"),
                cast = info.str("cast", "actors"),
                genre = info.str("genre"),
                releaseDate = info.str("releaseDate", "release_date", "releasedate"),
                rating = info.str("rating", "rating_5based"),
                cover = info.str("cover").ifBlank { null },
                backdrop = backdropUrl?.ifBlank { null },
                youtubeTrailer = info.str("youtube_trailer"),
                seasons = seasonsMap
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getShortEpg(profile: AccountProfile, streamId: String): List<EpgItem> {
        if (profile.mode != AccountMode.XTREAM) return emptyList()
        return try {
            val root = getJsonElement(
                buildApiUrl(profile.serverUrl, profile.username, profile.password, "get_short_epg", mapOf("stream_id" to streamId, "limit" to "6"))
            ).asJsonObject
            val listings = root.getAsJsonArray("epg_listings") ?: return emptyList()
            val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
            listings.mapNotNull { el ->
                val obj = el.asJsonObjectOrNull() ?: return@mapNotNull null
                val startSec = obj.str("start_timestamp").toLongOrNull() ?: 0L
                val endSec = obj.str("stop_timestamp").toLongOrNull() ?: 0L
                EpgItem(
                    id = obj.str("id"),
                    title = decodeBase64Safe(obj.str("title")),
                    description = decodeBase64Safe(obj.str("description")),
                    startEpochSec = startSec,
                    endEpochSec = endSec,
                    startTimeText = if (startSec > 0) fmt.format(Date(startSec * 1000L)) else obj.str("start").takeLast(8).take(5),
                    endTimeText = if (endSec > 0) fmt.format(Date(endSec * 1000L)) else obj.str("end").takeLast(8).take(5)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getReplayEpgTable(profile: AccountProfile, streamId: String): List<EpgItem> {
        if (profile.mode != AccountMode.XTREAM) return emptyList()
        return try {
            val root = getJsonElement(
                buildApiUrl(profile.serverUrl, profile.username, profile.password, "get_simple_data_table", mapOf("stream_id" to streamId))
            ).asJsonObjectOrNull() ?: return emptyList()
            val listings = root.getAsJsonArray("epg_listings") ?: return emptyList()
            val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
            val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
            val nowSec = System.currentTimeMillis() / 1000L
            listings.mapNotNull { el ->
                val obj = el.asJsonObjectOrNull() ?: return@mapNotNull null
                val startSec = obj.str("start_timestamp").toLongOrNull() ?: 0L
                val endSec = obj.str("stop_timestamp").toLongOrNull() ?: 0L
                val hasArch = obj.str("has_archive") == "1" || (endSec in 1 until nowSec)
                if (!hasArch) return@mapNotNull null
                val rawStart = obj.str("start")
                val startDate = if (startSec > 0) Date(startSec * 1000L) else null
                EpgItem(
                    id = obj.str("id").ifBlank { "${streamId}_$startSec" },
                    title = decodeBase64Safe(obj.str("title")).ifBlank { "Programme" },
                    description = decodeBase64Safe(obj.str("description")),
                    startEpochSec = startSec,
                    endEpochSec = endSec,
                    startTimeText = startDate?.let { fmt.format(it) } ?: rawStart,
                    endTimeText = if (endSec > 0) timeFmt.format(Date(endSec * 1000L)) else obj.str("end").takeLast(8).take(5),
                    hasArchive = true,
                    rawServerStart = rawStart,
                    dayKey = startDate?.let { dayFmt.format(it) } ?: rawStart.take(10),
                    timeOnlyText = startDate?.let { timeFmt.format(it) } ?: rawStart.drop(11).take(5)
                )
            }.reversed().take(300)
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun resolveReplayPosterUrl(
        programTitle: String,
        catalogPosterIndex: Map<String, String> = emptyMap()
    ): String? = withContext(Dispatchers.IO) {
        val cleaned = cleanProgramTitleForPoster(programTitle)
        if (cleaned.length < 3) return@withContext null
        val cacheKey = cleaned.lowercase(Locale.ROOT)
        posterCache[cacheKey]?.let { return@withContext it.ifBlank { null } }

        // 1. Instant 0ms match against user's own Xtream Movies & Series catalog posters
        val normKey = cacheKey.replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
        catalogPosterIndex[normKey]?.let { localPoster ->
            posterCache[cacheKey] = localPoster
            return@withContext localPoster
        }

        // Skip generic live news / weather / match scoreboards to avoid false posters
        val low = cacheKey
        if (low.contains(" vs ") || low.startsWith("jt ") || low == "météo" || low == "meteo" ||
            low.startsWith("le journal") || low.startsWith("journal de") || low.startsWith("les infos") ||
            low.startsWith("info ") || low.contains("direct ") || low.contains("multiplex")
        ) {
            posterCache[cacheKey] = ""
            return@withContext null
        }

        val found = tryFetchTvMazePoster(cleaned)
            ?: tryFetchItunesPoster(cleaned, "movie")
            ?: tryFetchItunesPoster(cleaned, "tvShow")
        posterCache[cacheKey] = found.orEmpty()
        found
    }

    private fun cleanProgramTitleForPoster(raw: String): String {
        var t = raw.trim()
        // Remove prefixes like "FR|", "[FR]", "(HD)"
        t = t.replace(Regex("^\\[[^\\]]+\\]\\s*"), "")
        t = t.replace(Regex("^[A-Z]{2,3}\\|\\s*"), "")
        // Cut episode / season / rediffusion suffixes
        t = t.replace(Regex("\\s*[-–:]\\s*(Saison|Season|Épisode|Episode|S\\d+E\\d+|Rediffusion|Inédit).*$", RegexOption.IGNORE_CASE), "")
        t = t.replace(Regex("\\s*\\((Rediffusion|Inédit|HD|4K|VF|VOSTFR|\\d{4})\\)", RegexOption.IGNORE_CASE), "")
        t = t.replace(Regex("\\s+S\\d+\\s*E\\d+.*$", RegexOption.IGNORE_CASE), "")
        return t.trim().take(70)
    }

    private fun titlesMatchConfidently(query: String, candidate: String): Boolean {
        val norm = { s: String -> s.lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim() }
        val q = norm(query)
        val c = norm(candidate)
        if (q.isBlank() || c.isBlank()) return false
        if (q == c || c.startsWith(q) || q.startsWith(c)) return true
        val qWords = q.split(" ").filter { it.length >= 3 }.toSet()
        val cWords = c.split(" ").filter { it.length >= 3 }.toSet()
        if (qWords.isEmpty()) return false
        val overlap = qWords.intersect(cWords).size.toFloat() / qWords.size.toFloat()
        return overlap >= 0.75f
    }

    private fun tryFetchTvMazePoster(query: String): String? {
        return try {
            val url = "https://api.tvmaze.com/singlesearch/shows?q=${enc(query)}"
            val req = Request.Builder().url(url).get().build()
            HttpClients.shared.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val obj = JsonParser.parseString(body).asJsonObjectOrNull() ?: return null
                val name = obj.str("name")
                if (!titlesMatchConfidently(query, name)) return null
                val img = obj.get("image")?.asJsonObjectOrNull() ?: return null
                img.str("medium", "original").ifBlank { null }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun tryFetchItunesPoster(query: String, mediaType: String = "movie"): String? {
        return try {
            val url = "https://itunes.apple.com/search?term=${enc(query)}&media=$mediaType&country=fr&limit=3"
            val req = Request.Builder().url(url).get().build()
            HttpClients.shared.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val root = JsonParser.parseString(body).asJsonObjectOrNull() ?: return null
                val arr = root.getAsJsonArray("results") ?: return null
                for (el in arr) {
                    val obj = el.asJsonObjectOrNull() ?: continue
                    val matchName = obj.str("trackName", "collectionName")
                    if (titlesMatchConfidently(query, matchName)) {
                        val art = obj.str("artworkUrl100").ifBlank { null }
                        if (art != null) return art.replace("100x100bb", "400x400bb")
                    }
                }
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private val posterCache = ConcurrentHashMap<String, String>()
        private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8").replace("+", "%20")

        fun buildReplayUrl(
            profile: AccountProfile,
            streamId: String,
            startEpochSec: Long,
            durationMinutes: Int,
            rawServerStart: String = "",
            extension: String = "ts"
        ): String {
            val base = profile.serverUrl.trimEnd('/')
            val dur = durationMinutes.coerceIn(15, 360)
            val ext = extension.trimStart('.').ifBlank { "ts" }
            // Prefer exact server timestamp string ("YYYY-MM-DD HH:MM:SS" -> "YYYY-MM-DD:HH-MM") to avoid client/server timezone mismatch 404s
            val startStr = if (rawServerStart.length >= 16 && rawServerStart[10] == ' ') {
                "${rawServerStart.substring(0, 10)}:${rawServerStart.substring(11, 16).replace(':', '-')}"
            } else {
                val tz = runCatching {
                    TimeZone.getTimeZone(profile.serverTimezone?.takeIf { it.isNotBlank() } ?: "UTC")
                }.getOrDefault(TimeZone.getTimeZone("UTC"))
                SimpleDateFormat("yyyy-MM-dd:HH-mm", Locale.US).apply { timeZone = tz }
                    .format(Date(startEpochSec * 1000L))
            }
            return "$base/timeshift/${enc(profile.username)}/${enc(profile.password)}/$dur/$startStr/$streamId.$ext"
        }

        fun buildLiveUrl(profile: AccountProfile, channel: LiveChannel, format: LiveFormat): String {
            if (!channel.directUrl.isNullOrBlank()) return channel.directUrl
            val base = profile.serverUrl.trimEnd('/')
            val ext = if (format == LiveFormat.TS) "ts" else "m3u8"
            return "$base/live/${enc(profile.username)}/${enc(profile.password)}/${channel.id}.$ext"
        }

        fun buildMovieUrl(profile: AccountProfile, movie: VodMovie): String {
            if (!movie.directUrl.isNullOrBlank()) return movie.directUrl
            val base = profile.serverUrl.trimEnd('/')
            val ext = movie.extension.ifBlank { "mp4" }
            return "$base/movie/${enc(profile.username)}/${enc(profile.password)}/${movie.id}.$ext"
        }

        fun buildEpisodeUrl(profile: AccountProfile, ep: EpisodeItem): String {
            if (!ep.directUrl.isNullOrBlank()) return ep.directUrl
            val base = profile.serverUrl.trimEnd('/')
            val ext = ep.extension.ifBlank { "mp4" }
            return "$base/series/${enc(profile.username)}/${enc(profile.password)}/${ep.id}.$ext"
        }

        fun decodeBase64Safe(raw: String): String {
            if (raw.isBlank()) return ""
            return try {
                val decoded = Base64.decode(raw.trim(), Base64.DEFAULT)
                val text = String(decoded, Charsets.UTF_8)
                // If decoded string contains lots of control chars, fallback to original
                if (text.any { it.code < 9 }) raw else text
            } catch (_: Exception) {
                raw
            }
        }

        private fun JsonElement.asJsonObjectOrNull(): JsonObject? =
            if (isJsonObject) asJsonObject else null
    }
}
