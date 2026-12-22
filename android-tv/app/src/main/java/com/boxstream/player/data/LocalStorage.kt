package com.boxstream.player.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class LocalStorage(private val context: Context) {
    private val prefs = context.getSharedPreferences("boxstream_player_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    private fun getOrCreateAesKey(): SecretKey? {
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            (ks.getKey(KEY_ALIAS, null) as? SecretKey) ?: run {
                val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
                val spec = KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                keyGen.init(spec)
                keyGen.generateKey()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun encryptSensitive(plaintext: String): String {
        val key = getOrCreateAesKey() ?: return plaintext
        return try {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
            val ct = Base64.encodeToString(cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
            "$ENC_PREFIX$iv:$ct"
        } catch (_: Exception) {
            plaintext
        }
    }

    private fun decryptSensitive(stored: String): String {
        if (!stored.startsWith(ENC_PREFIX)) return stored
        val key = getOrCreateAesKey() ?: return "[]"
        return try {
            val body = stored.removePrefix(ENC_PREFIX)
            val parts = body.split(":", limit = 2)
            if (parts.size != 2) return "[]"
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ct = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        } catch (_: Exception) {
            "[]"
        }
    }

    fun getProfiles(): List<AccountProfile> {
        val stored = prefs.getString(KEY_PROFILES, null) ?: return emptyList()
        val raw = decryptSensitive(stored)
        return try {
            val type = object : TypeToken<List<AccountProfile>>() {}.type
            val parsed: List<AccountProfile> = gson.fromJson(raw, type) ?: emptyList()
            // Transparently migrate legacy plaintext profiles to Keystore AES-GCM
            if (!stored.startsWith(ENC_PREFIX) && parsed.isNotEmpty()) {
                prefs.edit().putString(KEY_PROFILES, encryptSensitive(raw)).apply()
            }
            parsed
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveProfile(profile: AccountProfile) {
        val list = getProfiles().filterNot { it.id == profile.id }.toMutableList()
        list.add(0, profile)
        prefs.edit()
            .putString(KEY_PROFILES, encryptSensitive(gson.toJson(list)))
            .putString(KEY_ACTIVE_PROFILE_ID, profile.id)
            .apply()
    }

    fun deleteProfile(profileId: String) {
        val list = getProfiles().filterNot { it.id == profileId }
        val editor = prefs.edit().putString(KEY_PROFILES, encryptSensitive(gson.toJson(list)))
        if (prefs.getString(KEY_ACTIVE_PROFILE_ID, null) == profileId) {
            editor.remove(KEY_ACTIVE_PROFILE_ID)
        }
        editor.apply()
        File(context.filesDir, "catalog_${profileId.hashCode()}.json").delete()
    }

    fun getActiveProfile(): AccountProfile? {
        val id = prefs.getString(KEY_ACTIVE_PROFILE_ID, null) ?: return null
        return getProfiles().find { it.id == id }
    }

    fun setActiveProfileId(profileId: String?) {
        val editor = prefs.edit()
        if (profileId == null) editor.remove(KEY_ACTIVE_PROFILE_ID) else editor.putString(KEY_ACTIVE_PROFILE_ID, profileId)
        editor.apply()
    }

    fun getSettings(): PlayerSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return PlayerSettings()
        return try {
            gson.fromJson(raw, PlayerSettings::class.java) ?: PlayerSettings()
        } catch (_: Exception) {
            PlayerSettings()
        }
    }

    fun saveSettings(settings: PlayerSettings) {
        prefs.edit().putString(KEY_SETTINGS, gson.toJson(settings)).apply()
    }

    fun getFavorites(): Set<String> {
        // Keys formatted as "live:<id>", "movie:<id>", "series:<id>"
        return prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()
    }

    fun toggleFavorite(key: String): Set<String> {
        val current = getFavorites().toMutableSet()
        if (!current.add(key)) current.remove(key)
        prefs.edit().putStringSet(KEY_FAVORITES, current).apply()
        return current
    }

    fun getWatchProgressList(): List<WatchProgress> {
        val raw = prefs.getString(KEY_PROGRESS, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<WatchProgress>>() {}.type
            (gson.fromJson<List<WatchProgress>>(raw, type) ?: emptyList()).sortedByDescending { it.updatedAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveWatchProgress(entry: WatchProgress) {
        if (entry.positionMs < 5000L) return
        val current = getWatchProgressList().filterNot { it.key == entry.key }.toMutableList()
        // Drop near-complete VOD (>95%) from continue watching
        val ratio = if (entry.durationMs > 0L) entry.positionMs.toDouble() / entry.durationMs.toDouble() else 0.0
        if (ratio < 0.95) {
            current.add(0, entry.copy(updatedAt = System.currentTimeMillis()))
        }
        prefs.edit().putString(KEY_PROGRESS, gson.toJson(current.take(40))).apply()
    }

    suspend fun saveCatalogCache(profileId: String, bundle: CatalogBundle) = withContext(Dispatchers.IO) {
        try {
            val file = File(context.filesDir, "catalog_${profileId.hashCode()}.json")
            file.bufferedWriter(Charsets.UTF_8).use { writer ->
                gson.toJson(bundle, writer)
            }
        } catch (_: Exception) {
        }
    }

    suspend fun loadCatalogCache(profileId: String): CatalogBundle? = withContext(Dispatchers.IO) {
        try {
            val file = File(context.filesDir, "catalog_${profileId.hashCode()}.json")
            if (!file.exists()) return@withContext null
            file.bufferedReader(Charsets.UTF_8).use { reader ->
                gson.fromJson(reader, CatalogBundle::class.java)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun hasCompletedOnboarding(): Boolean = prefs.getBoolean(KEY_ONBOARDING_DONE, false)

    fun setOnboardingCompleted(done: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, done).apply()
    }

    fun getLastSeenVersionCode(): Int = prefs.getInt(KEY_LAST_SEEN_VERSION, 0)

    fun setLastSeenVersionCode(code: Int) {
        prefs.edit().putInt(KEY_LAST_SEEN_VERSION, code).apply()
    }

    fun recordChannelWatch(channelId: String) {
        val map = getChannelWatchCounts().toMutableMap()
        map[channelId] = (map[channelId] ?: 0) + 1
        prefs.edit().putString(KEY_WATCH_COUNTS, gson.toJson(map)).apply()
    }

    fun getChannelWatchCounts(): Map<String, Int> {
        val raw = prefs.getString(KEY_WATCH_COUNTS, null) ?: return emptyMap()
        return try {
            val type = object : TypeToken<Map<String, Int>>() {}.type
            gson.fromJson(raw, type) ?: emptyMap()
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun getTopWatchedChannelIds(limit: Int = 8): List<String> {
        return getChannelWatchCounts().entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "boxstream_profiles_aes256"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val ENC_PREFIX = "enc_v1:"
        private const val KEY_PROFILES = "profiles_json"
        private const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"
        private const val KEY_SETTINGS = "player_settings_json"
        private const val KEY_FAVORITES = "favorite_keys"
        private const val KEY_PROGRESS = "watch_progress_json"
        private const val KEY_ONBOARDING_DONE = "onboarding_completed_v1"
        private const val KEY_LAST_SEEN_VERSION = "last_seen_version_code"
        private const val KEY_WATCH_COUNTS = "channel_watch_counts_json"
    }
}
