package com.boxstream.player.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.boxstream.player.BuildConfig
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

object UpdateManager {
    private const val TAG = "BoxStreamUpdate"
    private const val MANIFEST_ENDPOINT = "https://boxstream.stream/api/app-update"
    private const val ALLOWED_DOWNLOAD_PREFIX = "https://boxstream.stream/"

    private val gson = Gson()

    /**
     * Dedicated strict-TLS OkHttpClient for OTA checks & APK downloads.
     * Uses system TrustManager + standard hostname verification (never trusts self-signed certs).
     */
    private val strictTlsClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .protocols(listOf(Protocol.HTTP_1_1))
            .followRedirects(true)
            .followSslRedirects(false)
            .retryOnConnectionFailure(true)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchLatestManifest(): AppUpdateManifest = withContext(Dispatchers.IO) {
        val url = "$MANIFEST_ENDPOINT?_cb=${System.currentTimeMillis()}"
        val req = Request.Builder()
            .url(url)
            .header("Cache-Control", "no-cache")
            .get()
            .build()

        strictTlsClient.newCall(req).execute().use { resp ->
            Log.i(TAG, "GET /api/app-update -> HTTP ${resp.code}")
            if (!resp.isSuccessful) {
                throw IOException("HTTP ${resp.code}")
            }
            val body = resp.body?.string().orEmpty()
            val manifest = gson.fromJson(body, AppUpdateManifest::class.java)
                ?: throw IOException("Manifest OTA invalide")
            if (manifest.versionCode <= 0 || manifest.apkUrl.isBlank() || manifest.sha256.isBlank()) {
                throw IOException("Manifest OTA incomplet")
            }
            Log.i(TAG, "Manifest v${manifest.versionName} (${manifest.versionCode}) vs installed ${BuildConfig.VERSION_CODE}")
            manifest
        }
    }

    fun isUpdateAvailable(manifest: AppUpdateManifest): Boolean {
        return manifest.versionCode > BuildConfig.VERSION_CODE
    }

    suspend fun downloadAndVerifyApk(
        context: Context,
        manifest: AppUpdateManifest,
        onProgress: (Int) -> Unit
    ): File = withContext(Dispatchers.IO) {
        if (!manifest.apkUrl.startsWith(ALLOWED_DOWNLOAD_PREFIX, ignoreCase = true)) {
            throw SecurityException("URL OTA non autorisée")
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, "boxstream-update.apk")
        val tmpFile = File(updatesDir, "boxstream-update.tmp")

        var lastError: Exception? = null
        for (attempt in 1..3) {
            tmpFile.delete()
            try {
                val req = Request.Builder()
                    .url(manifest.apkUrl)
                    .header("Connection", "close")
                    .get()
                    .build()
                strictTlsClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IOException("Téléchargement APK échoué (HTTP ${resp.code})")
                    }
                    val body = resp.body ?: throw IOException("Corps APK vide")
                    val totalBytes = body.contentLength().takeIf { it > 0L } ?: manifest.sizeBytes.coerceAtLeast(1L)
                    val digest = MessageDigest.getInstance("SHA-256")
                    var downloaded = 0L
                    var lastReportedPct = -1

                    body.byteStream().use { input ->
                        FileOutputStream(tmpFile).use { output ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                output.write(buf, 0, read)
                                digest.update(buf, 0, read)
                                downloaded += read
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastReportedPct) {
                                    lastReportedPct = pct
                                    onProgress(pct)
                                }
                            }
                            output.flush()
                        }
                    }

                    val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!actualSha256.equals(manifest.sha256.trim(), ignoreCase = true)) {
                        tmpFile.delete()
                        throw SecurityException("Vérification SHA-256 échouée")
                    }

                    targetFile.delete()
                    if (!tmpFile.renameTo(targetFile)) {
                        tmpFile.copyTo(targetFile, overwrite = true)
                        tmpFile.delete()
                    }
                    onProgress(100)
                    Log.i(TAG, "APK verified SHA-256 (${downloaded} bytes) on attempt $attempt")
                    return@withContext targetFile
                }
            } catch (e: SecurityException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "OTA download attempt $attempt failed: ${e.message}")
                lastError = e
                if (attempt < 3) {
                    try { Thread.sleep(1500L) } catch (_: InterruptedException) {}
                }
            }
        }
        throw IOException("Connexion réseau/SSL interrompue pendant le téléchargement. Cliquez pour réessayer.", lastError)
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openUnknownSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
                val fallback = Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try { context.startActivity(fallback) } catch (_: Exception) {}
            }
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
