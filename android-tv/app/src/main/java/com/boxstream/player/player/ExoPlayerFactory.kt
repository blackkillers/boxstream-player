package com.boxstream.player.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import com.boxstream.player.data.BufferProfile
import com.boxstream.player.data.HttpClients

/**
 * Returns true on software/virtualized Android environments (e.g. ReDroid, AVD emulators)
 * where synchronous MediaCodec queueing + TextureView is safer than async SurfaceView decoding.
 */
internal fun shouldDefaultCompatDecoder(): Boolean {
    val sig = "${Build.HARDWARE} ${Build.MODEL} ${Build.PRODUCT} ${Build.FINGERPRINT}".lowercase()
    return sig.contains("redroid") ||
        sig.contains("ranchu") ||
        sig.contains("goldfish") ||
        sig.contains("sdk_gphone") ||
        sig.contains("emulator")
}

/**
 * Builds a configured Media3 ExoPlayer with safe buffer bounds, IPTV-friendly TS/HLS extraction,
 * hardware/extension decoder fallback, optional synchronous MediaCodec compat mode, audio focus
 * management, and shared OkHttp transport.
 */
@OptIn(UnstableApi::class)
internal fun buildBoxStreamExoPlayer(
    context: Context,
    bufferProfile: BufferProfile,
    compatDecoderMode: Boolean = false
): ExoPlayer {
    val renderersFactory = DefaultRenderersFactory(context).apply {
        setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
        setEnableDecoderFallback(true)
        if (compatDecoderMode) {
            forceDisableMediaCodecAsynchronousQueueing()
        }
    }
    val safeMinBufferMs = maxOf(bufferProfile.minBufferMs, bufferProfile.playMs, bufferProfile.rebufferMs)
    val safeMaxBufferMs = maxOf(bufferProfile.maxBufferMs, safeMinBufferMs)
    val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            safeMinBufferMs,
            safeMaxBufferMs,
            bufferProfile.playMs,
            bufferProfile.rebufferMs
        )
        .build()

    val extractorsFactory = DefaultExtractorsFactory()
        .setConstantBitrateSeekingEnabled(true)
        .setTsExtractorFlags(
            DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
        )

    val okHttpFactory = OkHttpDataSource.Factory(HttpClients.shared)
    val mediaSourceFactory = DefaultMediaSourceFactory(okHttpFactory, extractorsFactory)

    return ExoPlayer.Builder(context, renderersFactory)
        .setLoadControl(loadControl)
        .setMediaSourceFactory(mediaSourceFactory)
        .setAudioAttributes(AudioAttributes.DEFAULT, true)
        .setHandleAudioBecomingNoisy(true)
        .build()
}

/**
 * Opens the active stream URL in an external Android video player (e.g. VLC, Kodi).
 */
internal fun launchExternalVideoPlayer(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse(url), "video/*")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}
