package com.boxstream.player.player

import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.ViewGroup
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.boxstream.player.data.AspectMode
import com.boxstream.player.data.HttpClients
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

/**
 * Returns true on container/virtualized environments like ReDroid where Android MediaCodec
 * fails C2AllocatorGralloc::lockYCbCr and LibVLC software decoding should be used immediately.
 */
internal fun shouldDefaultVlcEngine(): Boolean {
    val sig = "${Build.HARDWARE} ${Build.MODEL} ${Build.PRODUCT} ${Build.FINGERPRINT}".lowercase()
    return sig.contains("redroid")
}

internal class VlcPlaybackHandle {
    @Volatile
    var player: MediaPlayer? = null

    fun togglePlayPause() {
        val mp = player ?: return
        if (mp.isPlaying) mp.pause() else mp.play()
    }

    fun seekTo(positionMs: Long) {
        val mp = player ?: return
        val dur = mp.length
        val clamped = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        mp.time = clamped
    }

    fun seekDelta(deltaMs: Long) {
        val mp = player ?: return
        seekTo(mp.time + deltaMs)
    }

    fun currentPositionMs(): Long = (player?.time ?: 0L).coerceAtLeast(0L)
    fun durationMs(): Long = (player?.length ?: 0L).coerceAtLeast(0L)

    fun readTracks(): Pair<List<TrackChoice>, List<TrackChoice>> {
        val mp = player ?: return emptyList<TrackChoice>() to emptyList()
        val activeAudio = try { mp.audioTrack } catch (_: Exception) { -1 }
        val activeSpu = try { mp.spuTrack } catch (_: Exception) { -1 }

        val audios = try {
            mp.audioTracks
                ?.filter { it.id != -1 }
                ?.map { desc ->
                    TrackChoice(
                        id = "vlc_audio_${desc.id}",
                        label = desc.name?.ifBlank { "Audio #${desc.id}" } ?: "Audio #${desc.id}",
                        selected = desc.id == activeAudio,
                        vlcTrackId = desc.id
                    )
                }
                .orEmpty()
        } catch (_: Exception) {
            emptyList()
        }

        val subs = try {
            mp.spuTracks
                ?.filter { it.id != -1 }
                ?.map { desc ->
                    TrackChoice(
                        id = "vlc_sub_${desc.id}",
                        label = desc.name?.ifBlank { "Sous-titre #${desc.id}" } ?: "Sous-titre #${desc.id}",
                        selected = desc.id == activeSpu,
                        vlcTrackId = desc.id
                    )
                }
                .orEmpty()
        } catch (_: Exception) {
            emptyList()
        }

        return audios to subs
    }

    fun selectAudioTrack(trackId: Int): Pair<List<TrackChoice>, List<TrackChoice>> {
        val mp = player ?: return emptyList<TrackChoice>() to emptyList()
        try {
            mp.audioTrack = trackId
            Log.i("BoxStreamPlayer", "VLC_SELECT_AUDIO trackId=$trackId")
        } catch (e: Exception) {
            Log.w("BoxStreamPlayer", "VLC_SELECT_AUDIO_ERR ${e.message}")
        }
        return readTracks()
    }

    fun selectSubtitleTrack(trackId: Int): Pair<List<TrackChoice>, List<TrackChoice>> {
        val mp = player ?: return emptyList<TrackChoice>() to emptyList()
        try {
            mp.spuTrack = trackId
            Log.i("BoxStreamPlayer", "VLC_SELECT_SUB trackId=$trackId")
        } catch (e: Exception) {
            Log.w("BoxStreamPlayer", "VLC_SELECT_SUB_ERR ${e.message}")
        }
        return readTracks()
    }
}

/**
 * Embedded LibVLC software FFmpeg player surface (`setHWDecoderEnabled(false, false)` + TextureView).
 * Decodes H.264, HEVC, MPEG-2, AC3, EAC3, and DTS in CPU memory via libavcodec + OpenGL ES,
 * bypassing broken Android MediaCodec / C2AllocatorGralloc implementations.
 */
@Composable
internal fun VlcSoftwarePlayerView(
    url: String,
    streamId: String,
    streamType: String,
    retryNonce: Int,
    resumePositionMs: Long,
    aspectMode: AspectMode,
    handle: VlcPlaybackHandle,
    onBufferingChanged: (Boolean) -> Unit,
    onPlayingChanged: (Boolean) -> Unit,
    onVideoResolution: (String) -> Unit,
    onTracksChanged: (audios: List<TrackChoice>, subs: List<TrackChoice>) -> Unit,
    onProgress: (positionMs: Long, durationMs: Long) -> Unit,
    onEnded: () -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current

    val cbBuffering by rememberUpdatedState(onBufferingChanged)
    val cbPlaying by rememberUpdatedState(onPlayingChanged)
    val cbResolution by rememberUpdatedState(onVideoResolution)
    val cbTracks by rememberUpdatedState(onTracksChanged)
    val cbProgress by rememberUpdatedState(onProgress)
    val cbEnded by rememberUpdatedState(onEnded)
    val cbError by rememberUpdatedState(onError)

    val libVlc = remember(context) {
        val opts = arrayListOf(
            "--no-drop-late-frames",
            "--no-skip-frames",
            "--avcodec-hw=none",
            "--avcodec-threads=4",
            "--network-caching=2000",
            "--live-caching=2000",
            "--file-caching=1500",
            "--clock-jitter=0",
            "--http-reconnect",
            "--http-user-agent=${HttpClients.IPTV_USER_AGENT}"
        )
        LibVLC(context, opts)
    }

    val mediaPlayer = remember(libVlc) {
        MediaPlayer(libVlc).also { mp ->
            handle.player = mp
        }
    }

    DisposableEffect(mediaPlayer, libVlc) {
        val eventListener = MediaPlayer.EventListener { event ->
            when (event.type) {
                MediaPlayer.Event.Opening -> {
                    cbBuffering(true)
                }
                MediaPlayer.Event.Buffering -> {
                    cbBuffering(event.buffering < 99.5f)
                }
                MediaPlayer.Event.Playing -> {
                    cbBuffering(false)
                    cbPlaying(true)
                    val (audios, subs) = handle.readTracks()
                    cbTracks(audios, subs)
                    Log.i("BoxStreamPlayer", "VLC_PLAYING type=$streamType id=$streamId audioTracks=${audios.size} subTracks=${subs.size}")
                }
                MediaPlayer.Event.Paused -> {
                    cbPlaying(false)
                }
                MediaPlayer.Event.ESAdded,
                MediaPlayer.Event.ESSelected,
                MediaPlayer.Event.ESDeleted -> {
                    val (audios, subs) = handle.readTracks()
                    cbTracks(audios, subs)
                }
                MediaPlayer.Event.Vout -> {
                    if (event.voutCount > 0) {
                        cbBuffering(false)
                        val track = mediaPlayer.currentVideoTrack
                        if (track != null && track.width > 0 && track.height > 0) {
                            val tag = when {
                                track.height >= 2100 -> "4K"
                                track.height >= 1000 -> "FHD"
                                track.height >= 700 -> "HD"
                                else -> "SD"
                            }
                            cbResolution("$tag ${track.width}×${track.height} • VLC")
                            Log.i(
                                "BoxStreamPlayer",
                                "VLC_VIDEO_SIZE type=$streamType id=$streamId res=${track.width}x${track.height}"
                            )
                        } else {
                            cbResolution("VLC SW")
                        }
                        val (audios, subs) = handle.readTracks()
                        cbTracks(audios, subs)
                    }
                }
                MediaPlayer.Event.TimeChanged -> {
                    val pos = mediaPlayer.time.coerceAtLeast(0L)
                    val dur = mediaPlayer.length.coerceAtLeast(0L)
                    cbProgress(pos, dur)
                }
                MediaPlayer.Event.EndReached -> {
                    cbPlaying(false)
                    Log.i("BoxStreamPlayer", "VLC_ENDED type=$streamType id=$streamId")
                    cbEnded()
                }
                MediaPlayer.Event.EncounteredError -> {
                    cbPlaying(false)
                    Log.w("BoxStreamPlayer", "VLC_ERROR type=$streamType id=$streamId")
                    cbError("VLC_PLAYBACK_ERROR")
                }
            }
        }
        mediaPlayer.setEventListener(eventListener)
        onDispose {
            handle.player = null
            try { mediaPlayer.setEventListener(null) } catch (_: Exception) {}
            try { mediaPlayer.stop() } catch (_: Exception) {}
            try { mediaPlayer.detachViews() } catch (_: Exception) {}
            try { mediaPlayer.release() } catch (_: Exception) {}
            try { libVlc.release() } catch (_: Exception) {}
        }
    }

    LaunchedEffect(mediaPlayer, aspectMode) {
        mediaPlayer.videoScale = when (aspectMode) {
            AspectMode.FIT -> MediaPlayer.ScaleType.SURFACE_BEST_FIT
            AspectMode.FILL -> MediaPlayer.ScaleType.SURFACE_FILL
            AspectMode.ZOOM -> MediaPlayer.ScaleType.SURFACE_FIT_SCREEN
        }
    }

    LaunchedEffect(mediaPlayer, url, retryNonce) {
        cbBuffering(true)
        cbTracks(emptyList(), emptyList())
        Log.i("BoxStreamPlayer", "VLC_LOAD type=$streamType id=$streamId retryNonce=$retryNonce")
        try {
            mediaPlayer.stop()
            val media = Media(libVlc, Uri.parse(url)).apply {
                setHWDecoderEnabled(false, false)
                addOption(":avcodec-hw=none")
                addOption(":network-caching=2000")
                addOption(":live-caching=2000")
                addOption(":http-reconnect=true")
                addOption(":http-user-agent=${HttpClients.IPTV_USER_AGENT}")
            }
            mediaPlayer.media = media
            media.release()
            mediaPlayer.play()
            if (streamType != "live" && resumePositionMs > 5000L && retryNonce == 0) {
                mediaPlayer.time = resumePositionMs
            }
        } catch (e: Exception) {
            Log.w("BoxStreamPlayer", "VLC_LOAD_EXCEPTION id=$streamId msg=${e.message}")
            cbError(e.message ?: "VLC_INIT_ERROR")
        }
    }

    AndroidView(
        factory = { ctx ->
            VLCVideoLayout(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                keepScreenOn = true
                mediaPlayer.attachViews(this, null, false, true)
            }
        },
        update = { _ ->
            mediaPlayer.videoScale = when (aspectMode) {
                AspectMode.FIT -> MediaPlayer.ScaleType.SURFACE_BEST_FIT
                AspectMode.FILL -> MediaPlayer.ScaleType.SURFACE_FILL
                AspectMode.ZOOM -> MediaPlayer.ScaleType.SURFACE_FIT_SCREEN
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}
