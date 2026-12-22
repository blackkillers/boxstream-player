package com.boxstream.player.data

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object HttpClients {
    const val IPTV_USER_AGENT = "BoxStreamTV/2.0 (AndroidTV; Media3)"

    /**
     * Adds cache-busting `_cb` query param on BoxStream live .m3u8 manifest fetches
     * so CDN edge caching never freezes live playlists on Android TV boxes.
     */
    private val liveManifestCacheBuster = Interceptor { chain ->
        val req = chain.request()
        val url = req.url
        val path = url.encodedPath
        val newUrl = if (
            url.host.endsWith("boxstream.stream", ignoreCase = true) &&
            path.contains("/live/") &&
            path.endsWith(".m3u8", ignoreCase = true)
        ) {
            url.newBuilder()
                .setQueryParameter("_cb", System.currentTimeMillis().toString())
                .build()
        } else {
            url
        }

        val updated = req.newBuilder()
            .url(newUrl)
            .header("User-Agent", IPTV_USER_AGENT)
            .build()
        chain.proceed(updated)
    }

    /**
     * Uses Android's default system TrustManager and strict hostname verification
     * (protects HTTPS calls against MitM, while allowing HTTP Xtream URLs via network_security_config.xml).
     */
    val shared: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(liveManifestCacheBuster)
            .build()
    }
}
