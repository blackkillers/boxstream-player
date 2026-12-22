package com.boxstream.player.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader

object M3uParser {
    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)="([^"]*)"""")

    suspend fun fetchAndParse(m3uUrl: String): CatalogBundle = withContext(Dispatchers.IO) {
        val cleanUrl = m3uUrl.trim().let {
            if (!it.startsWith("http://", true) && !it.startsWith("https://", true)) "https://$it" else it
        }
        val req = Request.Builder().url(cleanUrl).get().build()
        HttpClients.shared.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("Impossible de charger le M3U (HTTP ${resp.code})")
            }
            val stream = resp.body?.byteStream() ?: throw IOException("Playlist M3U vide")
            parseReader(BufferedReader(InputStreamReader(stream, Charsets.UTF_8)))
        }
    }

    private fun parseReader(reader: BufferedReader): CatalogBundle {
        val liveCatsMap = LinkedHashMap<String, CategoryItem>()
        val vodCatsMap = LinkedHashMap<String, CategoryItem>()
        val seriesCatsMap = LinkedHashMap<String, CategoryItem>()

        val lives = ArrayList<LiveChannel>(1024)
        val movies = ArrayList<VodMovie>(512)
        val series = ArrayList<SeriesItem>(256)

        var pendingTitle = ""
        var pendingGroup = "Général"
        var pendingLogo: String? = null
        var pendingEpgId: String? = null
        var hasExtInf = false
        var idx = 0

        reader.useLines { lines ->
            for (rawLine in lines) {
                val line = rawLine.trim()
                if (line.isEmpty()) continue
                if (line.startsWith("#EXTINF", ignoreCase = true)) {
                    hasExtInf = true
                    pendingLogo = null
                    pendingEpgId = null
                    pendingGroup = "Général"

                    val commaIdx = line.indexOf(',')
                    val header = if (commaIdx >= 0) line.substring(0, commaIdx) else line
                    pendingTitle = if (commaIdx >= 0) line.substring(commaIdx + 1).trim() else ""

                    for (m in attrRegex.findAll(header)) {
                        val k = m.groupValues[1].lowercase()
                        val v = m.groupValues[2].trim()
                        when (k) {
                            "tvg-logo" -> if (v.isNotBlank()) pendingLogo = v
                            "tvg-id" -> if (v.isNotBlank()) pendingEpgId = v
                            "group-title" -> if (v.isNotBlank()) pendingGroup = v
                            "tvg-name" -> if (pendingTitle.isBlank() && v.isNotBlank()) pendingTitle = v
                        }
                    }
                } else if (!line.startsWith("#") && (line.startsWith("http://", true) || line.startsWith("https://", true))) {
                    idx += 1
                    val title = pendingTitle.ifBlank { "Flux #$idx" }
                    val groupName = pendingGroup.ifBlank { "Général" }
                    val catId = "m3u_${groupName.lowercase().hashCode()}"
                    val lower = line.lowercase()

                    val isSeries = lower.contains("/series/")
                    val isMovie = !isSeries && (
                        lower.contains("/movie/") ||
                            lower.endsWith(".mp4") ||
                            lower.endsWith(".mkv") ||
                            lower.endsWith(".avi") ||
                            lower.endsWith(".mov")
                        )

                    val ext = lower.substringBefore('?').substringAfterLast('.', "mp4").take(6)

                    when {
                        isSeries -> {
                            seriesCatsMap.putIfAbsent(catId, CategoryItem(catId, groupName))
                            series.add(
                                SeriesItem(
                                    id = "m3u_s_$idx",
                                    name = title,
                                    categoryId = catId,
                                    cover = pendingLogo,
                                    directUrl = line
                                )
                            )
                        }
                        isMovie -> {
                            vodCatsMap.putIfAbsent(catId, CategoryItem(catId, groupName))
                            movies.add(
                                VodMovie(
                                    id = "m3u_m_$idx",
                                    name = title,
                                    categoryId = catId,
                                    poster = pendingLogo,
                                    extension = ext,
                                    directUrl = line
                                )
                            )
                        }
                        else -> {
                            liveCatsMap.putIfAbsent(catId, CategoryItem(catId, groupName))
                            lives.add(
                                LiveChannel(
                                    id = "m3u_l_$idx",
                                    name = title,
                                    categoryId = catId,
                                    icon = pendingLogo,
                                    epgChannelId = pendingEpgId,
                                    directUrl = line
                                )
                            )
                        }
                    }

                    hasExtInf = false
                    pendingTitle = ""
                } else if (hasExtInf && line.startsWith("#EXTGRP:", ignoreCase = true)) {
                    val g = line.substringAfter(':').trim()
                    if (g.isNotBlank()) pendingGroup = g
                }
            }
        }

        if (lives.isEmpty() && movies.isEmpty() && series.isEmpty()) {
            throw IOException("Aucun flux valide trouvé dans la playlist M3U")
        }

        return CatalogBundle(
            liveCategories = liveCatsMap.values.toList(),
            liveChannels = lives,
            vodCategories = vodCatsMap.values.toList(),
            vodMovies = movies,
            seriesCategories = seriesCatsMap.values.toList(),
            seriesList = series
        )
    }
}
