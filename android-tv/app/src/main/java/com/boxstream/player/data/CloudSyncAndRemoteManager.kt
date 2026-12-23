package com.boxstream.player.data

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class CloudSyncPayload(
    val favorites: Set<String> = emptySet(),
    val hiddenItems: Set<String> = emptySet(),
    val hiddenCategories: Set<String> = emptySet(),
    val watchProgress: List<WatchProgress> = emptyList(),
    val updatedAt: Long = 0L
)

data class RemotePendingAction(
    val type: String, // "search" | "control" | "switch"
    val query: String = "",
    val command: String = ""
)

object CloudSyncAndRemoteManager {
    private const val SYNC_ENDPOINT = "https://boxstream.stream/api/cloud-sync"
    private const val REMOTE_ENDPOINT = "https://boxstream.stream/api/remote"
    private val JSON_MT = "application/json; charset=utf-8".toMediaType()
    private val gson = Gson()

    fun computeLegacySyncKey(profile: AccountProfile): String {
        val raw = if (profile.mode == AccountMode.XTREAM) {
            "${profile.serverUrl.trim().lowercase().trimEnd('/')}|${profile.username.trim()}|${profile.password.trim()}"
        } else {
            profile.m3uUrl.trim()
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * Derives a hardened sync key using PBKDF2-HMAC-SHA256 (100,000 iterations, app+host salt)
     * followed by HMAC-SHA256 so the key cannot be used for offline password guessing.
     */
    fun computeSyncKey(profile: AccountProfile): String {
        val host = if (profile.mode == AccountMode.XTREAM) {
            runCatching { URI(profile.serverUrl.trim()).host?.lowercase() }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: profile.serverUrl.trim().lowercase()
        } else {
            "m3u"
        }
        val secret = if (profile.mode == AccountMode.XTREAM) profile.password.trim() else profile.m3uUrl.trim()
        val msg = if (profile.mode == AccountMode.XTREAM) "$host|${profile.username.trim()}" else "m3u|${profile.m3uUrl.trim()}"
        val salt = "boxstream-sync-v2:$host".toByteArray(Charsets.UTF_8)

        val spec = PBEKeySpec(secret.toCharArray(), salt, 100_000, 256)
        val derived = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(derived, "HmacSHA256"))
        return mac.doFinal(msg.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    private fun fetchBySyncKey(key: String): CloudSyncPayload? {
        val req = Request.Builder()
            .url(SYNC_ENDPOINT)
            .header("X-Sync-Key", key)
            .get()
            .build()
        HttpClients.shared.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string() ?: return null
            val obj = JsonParser.parseString(body).asJsonObject
            val favs = obj.getAsJsonArray("favorites")?.mapNotNull { it.asString }?.toSet() ?: emptySet()
            val hiddenItems = obj.getAsJsonArray("hiddenItems")?.mapNotNull { it.asString }?.toSet() ?: emptySet()
            val hiddenCats = obj.getAsJsonArray("hiddenCategories")?.mapNotNull { it.asString }?.toSet() ?: emptySet()
            val wpType = object : TypeToken<List<WatchProgress>>() {}.type
            val wp: List<WatchProgress> = obj.get("watchProgress")?.let {
                runCatching { gson.fromJson<List<WatchProgress>>(it, wpType) }.getOrNull()
            } ?: emptyList()
            val updatedAt = obj.get("updatedAt")?.asLong ?: 0L
            return CloudSyncPayload(favs, hiddenItems, hiddenCats, wp, updatedAt)
        }
    }

    suspend fun pullSync(profile: AccountProfile): CloudSyncPayload? = withContext(Dispatchers.IO) {
        try {
            val v2Key = computeSyncKey(profile)
            val v2Data = fetchBySyncKey(v2Key)
            if (v2Data != null && v2Data.updatedAt > 0L) {
                return@withContext v2Data
            }
            // Transparent migration from legacy SHA-256 sync key
            val legacyKey = computeLegacySyncKey(profile)
            if (legacyKey != v2Key) {
                val legacyData = fetchBySyncKey(legacyKey)
                if (legacyData != null && legacyData.updatedAt > 0L) {
                    pushSync(
                        profile = profile,
                        favorites = legacyData.favorites,
                        hiddenItems = legacyData.hiddenItems,
                        hiddenCategories = legacyData.hiddenCategories,
                        watchProgress = legacyData.watchProgress
                    )
                    return@withContext legacyData
                }
            }
            v2Data
        } catch (_: Exception) {
            null
        }
    }

    suspend fun pushSync(
        profile: AccountProfile,
        favorites: Set<String>,
        hiddenItems: Set<String>,
        hiddenCategories: Set<String>,
        watchProgress: List<WatchProgress>
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val v2Key = computeSyncKey(profile)
            val payload = mapOf(
                "favorites" to favorites.toList(),
                "hiddenItems" to hiddenItems.toList(),
                "hiddenCategories" to hiddenCategories.toList(),
                "watchProgress" to watchProgress.take(40)
            )
            val req = Request.Builder()
                .url(SYNC_ENDPOINT)
                .header("X-Sync-Key", v2Key)
                .post(gson.toJson(payload).toRequestBody(JSON_MT))
                .build()
            HttpClients.shared.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun registerRemoteSession(code: String, username: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val payload = mapOf(
                "code" to code,
                "action" to "register",
                "username" to username,
                "lang" to "fr"
            )
            val req = Request.Builder()
                .url(REMOTE_ENDPOINT)
                .post(gson.toJson(payload).toRequestBody(JSON_MT))
                .build()
            HttpClients.shared.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun pollRemoteAction(code: String): RemotePendingAction? = withContext(Dispatchers.IO) {
        try {
            val payload = mapOf("code" to code, "action" to "heartbeat")
            val req = Request.Builder()
                .url(REMOTE_ENDPOINT)
                .post(gson.toJson(payload).toRequestBody(JSON_MT))
                .build()
            HttpClients.shared.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string() ?: return@withContext null
                val root = JsonParser.parseString(body).asJsonObject
                val pendingEl = root.get("pendingAction")
                if (pendingEl == null || pendingEl.isJsonNull || !pendingEl.isJsonObject) return@withContext null
                val obj = pendingEl.asJsonObject
                val type = obj.get("type")?.asString.orEmpty()
                val query = obj.get("query")?.asString.orEmpty()
                val command = obj.get("command")?.asString.orEmpty()
                if (type.isBlank()) null else RemotePendingAction(type, query, command)
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun confirmRemoteAction(code: String) = withContext(Dispatchers.IO) {
        try {
            val payload = mapOf("code" to code, "action" to "confirm")
            val req = Request.Builder()
                .url(REMOTE_ENDPOINT)
                .post(gson.toJson(payload).toRequestBody(JSON_MT))
                .build()
            HttpClients.shared.newCall(req).execute().close()
        } catch (_: Exception) {}
    }
}
