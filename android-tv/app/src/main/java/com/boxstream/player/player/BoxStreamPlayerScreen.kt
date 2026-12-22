package com.boxstream.player.player

import android.app.Activity
import android.util.Log
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.boxstream.player.R
import com.boxstream.player.data.AspectMode
import com.boxstream.player.data.BufferProfile
import com.boxstream.player.data.EpgItem
import com.boxstream.player.data.LiveChannel
import com.boxstream.player.data.LiveFormat
import com.boxstream.player.data.PlayableRequest
import com.boxstream.player.ui.AppStrings
import com.boxstream.player.ui.BoxColors
import com.boxstream.player.ui.RemoteKeyMapper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun BoxStreamPlayerScreen(
    request: PlayableRequest,
    strings: AppStrings,
    bufferProfile: BufferProfile,
    liveFormat: LiveFormat,
    aspectMode: AspectMode,
    isFavorite: Boolean,
    channels: List<LiveChannel>,
    epgLoader: suspend (String) -> List<EpgItem>,
    onZapChannel: (LiveChannel) -> Unit,
    onLastChannel: (() -> Unit)? = null,
    onToggleFavorite: () -> Unit,
    onSaveProgress: (positionMs: Long, durationMs: Long) -> Unit,
    onToggleLiveFormat: () -> Unit,
    onCycleAspectMode: () -> Unit,
    onNextEpisode: (() -> Unit)?,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showOsd by remember { mutableStateOf(true) }
    var osdNonce by remember { mutableIntStateOf(0) }
    var showZappingDrawer by remember { mutableStateOf(false) }
    var showTracksDialog by remember { mutableStateOf(false) }

    fun touchOsd() {
        showOsd = true
        osdNonce += 1
    }

    var isBuffering by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableLongStateOf(request.resumePositionMs) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var videoResolution by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reconnectingText by remember { mutableStateOf<String?>(null) }

    var activeUrl by remember(request.primaryUrl) { mutableStateOf(request.primaryUrl) }
    var usedFallback by remember(request.primaryUrl) { mutableStateOf(false) }
    var retryCount by remember(request.primaryUrl) { mutableIntStateOf(0) }
    var retryNonce by remember(request.primaryUrl) { mutableIntStateOf(0) }
    var useCompatMode by remember(request.primaryUrl) { mutableStateOf(shouldDefaultCompatDecoder()) }
    var useVlcEngine by remember(request.primaryUrl) { mutableStateOf(shouldDefaultVlcEngine()) }

    var audioChoices by remember { mutableStateOf<List<TrackChoice>>(emptyList()) }
    var subChoices by remember { mutableStateOf<List<TrackChoice>>(emptyList()) }
    var epgList by remember { mutableStateOf<List<EpgItem>>(emptyList()) }
    var seekFeedback by remember { mutableStateOf<String?>(null) }
    var numericInput by remember { mutableStateOf("") }

    LaunchedEffect(numericInput) {
        if (numericInput.isNotEmpty()) {
            delay(1300L)
            val num = numericInput.toIntOrNull()
            numericInput = ""
            if (num != null && num in 1..channels.size) {
                onZapChannel(channels[num - 1])
            }
        }
    }

    val currentRequest by rememberUpdatedState(request)
    val currentSaveProgress by rememberUpdatedState(onSaveProgress)
    val osdPlayFocus = remember { FocusRequester() }
    val rootFocus = remember { FocusRequester() }
    val vlcHandle = remember { VlcPlaybackHandle() }

    // Only instantiate ExoPlayer when Exo engine is active
    val exoPlayer: ExoPlayer? = remember(bufferProfile, useCompatMode, useVlcEngine) {
        if (useVlcEngine) null else buildBoxStreamExoPlayer(context, bufferProfile, compatDecoderMode = useCompatMode)
    }

    // Keep screen awake & hide system bars (immersive sticky fullscreen) during playback
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val insetsController = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        insetsController?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            if (currentRequest.type != "live") {
                val pos = if (useVlcEngine) vlcHandle.currentPositionMs() else currentPosMs
                val dur = if (useVlcEngine) vlcHandle.durationMs() else durationMs
                if (pos > 5000L) currentSaveProgress(pos, dur)
            }
        }
    }

    // Release ExoPlayer cleanly whenever engine/compat mode changes or screen exits
    DisposableEffect(exoPlayer) {
        onDispose {
            val player = exoPlayer ?: return@onDispose
            if (currentRequest.type != "live") {
                try {
                    currentSaveProgress(player.currentPosition, player.duration.coerceAtLeast(0L))
                } catch (_: Exception) {}
            }
            try { player.stop() } catch (_: Exception) {}
            player.release()
        }
    }

    fun triggerRecovery(reasonCode: String, isDecoderError: Boolean) {
        // 1. If ExoPlayer hits a codec/decoder failure, automatically rescue via built-in LibVLC software engine
        if (isDecoderError && !useVlcEngine) {
            Log.w("BoxStreamPlayer", "RECOVERY switching to built-in LibVLC software engine id=${currentRequest.streamId} reason=$reasonCode")
            reconnectingText = "${strings.reconnectNotice} (VLC)"
            errorMessage = null
            retryCount = 0
            useVlcEngine = true
            return
        }
        // 2. Try alternate stream format (HLS <-> TS)
        if (!usedFallback && !currentRequest.fallbackUrl.isNullOrBlank() && currentRequest.fallbackUrl != activeUrl) {
            usedFallback = true
            val altLabel = if (currentRequest.fallbackUrl!!.endsWith(".ts", ignoreCase = true)) "TS" else "HLS"
            Log.w("BoxStreamPlayer", "RECOVERY switching to fallback ($altLabel) id=${currentRequest.streamId}")
            reconnectingText = "${strings.reconnectNotice} ($altLabel)"
            activeUrl = currentRequest.fallbackUrl!!
            return
        }
        // 3. Up to 3 clean retries for Live streams
        if (currentRequest.type == "live" && retryCount < 3) {
            retryCount += 1
            reconnectingText = "${strings.reconnectNotice} ($retryCount/3)"
            scope.launch {
                delay(1500L)
                retryNonce += 1
            }
            return
        }
        isBuffering = false
        reconnectingText = null
        errorMessage = "${strings.errorPrefix} $reasonCode"
    }

    fun togglePlayPause() {
        if (useVlcEngine) {
            vlcHandle.togglePlayPause()
        } else {
            val p = exoPlayer ?: return
            if (p.isPlaying) p.pause() else p.play()
        }
    }

    fun seekTo(positionMs: Long) {
        if (useVlcEngine) {
            vlcHandle.seekTo(positionMs)
        } else {
            exoPlayer?.seekTo(positionMs)
        }
    }

    fun seekDelta(deltaMs: Long) {
        if (useVlcEngine) {
            vlcHandle.seekDelta(deltaMs)
        } else {
            val p = exoPlayer ?: return
            p.seekTo((p.currentPosition + deltaMs).coerceAtLeast(0L))
        }
    }

    LaunchedEffect(seekFeedback) {
        if (seekFeedback != null) {
            delay(900L)
            seekFeedback = null
        }
    }

    LaunchedEffect(request.streamId, request.type) {
        epgList = if (request.type == "live") epgLoader(request.streamId) else emptyList()
    }

    // ExoPlayer load effect (skipped when LibVLC engine is active)
    LaunchedEffect(exoPlayer, activeUrl, retryNonce) {
        val player = exoPlayer ?: return@LaunchedEffect
        isBuffering = true
        errorMessage = null
        Log.i(
            "BoxStreamPlayer",
            "LOAD engine=exo type=${request.type} id=${request.streamId} compat=$useCompatMode fallback=$usedFallback retry=$retryCount"
        )
        player.stop()
        player.clearMediaItems()
        player.setMediaItem(MediaItem.fromUri(activeUrl))
        if (request.type != "live" && request.resumePositionMs > 5000L && !usedFallback && retryNonce == 0) {
            player.seekTo(request.resumePositionMs)
        }
        player.prepare()
        player.playWhenReady = true
    }

    // 15-second buffering/stall watchdog so the player can NEVER freeze indefinitely
    LaunchedEffect(isBuffering, errorMessage, activeUrl, retryNonce, useCompatMode, useVlcEngine) {
        if (isBuffering && errorMessage == null) {
            delay(15_000L)
            if (isBuffering && errorMessage == null && !isPlaying) {
                Log.w("BoxStreamPlayer", "BUFFER_WATCHDOG_TIMEOUT engine=${if (useVlcEngine) "vlc" else "exo"} id=${currentRequest.streamId} retry=$retryCount")
                triggerRecovery("TIMEOUT_STREAM", isDecoderError = !useVlcEngine)
            }
        }
    }

    DisposableEffect(exoPlayer, request.primaryUrl, request.fallbackUrl) {
        val player = exoPlayer ?: return@DisposableEffect onDispose {}
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING || state == Player.STATE_IDLE
                if (state == Player.STATE_READY) {
                    Log.i("BoxStreamPlayer", "STATE_READY engine=exo type=${currentRequest.type} id=${currentRequest.streamId}")
                    errorMessage = null
                    reconnectingText = null
                    retryCount = 0
                }
                if (state == Player.STATE_ENDED && request.type == "series" && onNextEpisode != null) {
                    onNextEpisode()
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) {
                    Log.i("BoxStreamPlayer", "PLAYING engine=exo type=${currentRequest.type} id=${currentRequest.streamId}")
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val tag = when {
                        videoSize.height >= 2100 -> "4K"
                        videoSize.height >= 1000 -> "FHD"
                        videoSize.height >= 700 -> "HD"
                        else -> "SD"
                    }
                    videoResolution = "$tag ${videoSize.width}×${videoSize.height}"
                    Log.i("BoxStreamPlayer", "VIDEO_SIZE engine=exo type=${currentRequest.type} id=${currentRequest.streamId} res=${videoSize.width}x${videoSize.height}")
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val (audios, subs) = extractTrackChoices(tracks)
                audioChoices = audios
                subChoices = subs
            }

            override fun onPlayerError(error: PlaybackException) {
                val causeInfo = error.cause?.let { "${it.javaClass.simpleName}:${it.message}" } ?: "none"
                Log.w(
                    "BoxStreamPlayer",
                    "PLAYER_ERROR engine=exo type=${currentRequest.type} id=${currentRequest.streamId} code=${error.errorCodeName} cause=$causeInfo"
                )
                val isDecoderErr = error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES
                triggerRecovery(error.errorCodeName, isDecoderError = isDecoderErr)
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(exoPlayer, useVlcEngine, request.streamId) {
        var tick = 0
        while (true) {
            if (!useVlcEngine && exoPlayer != null) {
                currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
            }
            tick += 1
            if (request.type != "live" && tick % 10 == 0 && currentPosMs > 5000L) {
                onSaveProgress(currentPosMs, durationMs)
            }
            delay(1000L)
        }
    }

    LaunchedEffect(showOsd, osdNonce, showZappingDrawer, showTracksDialog, isPlaying) {
        if (showOsd && !showZappingDrawer && !showTracksDialog && isPlaying) {
            delay(10_000L)
            showOsd = false
        }
    }

    LaunchedEffect(Unit) {
        try { rootFocus.requestFocus() } catch (_: Exception) {}
    }

    LaunchedEffect(showOsd) {
        if (showOsd) {
            delay(80)
            try { osdPlayFocus.requestFocus() } catch (_: Exception) {}
        } else {
            try { rootFocus.requestFocus() } catch (_: Exception) {}
        }
    }

    fun handleBackAction() {
        when {
            showTracksDialog -> showTracksDialog = false
            showZappingDrawer -> showZappingDrawer = false
            else -> onBack()
        }
    }

    BackHandler { handleBackAction() }

    fun zapRelative(delta: Int) {
        if (channels.isEmpty()) return
        val curIdx = channels.indexOfFirst { it.id == request.streamId }
        val targetIdx = if (curIdx < 0) 0 else (curIdx + delta + channels.size) % channels.size
        onZapChannel(channels[targetIdx])
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                val native = keyEvent.nativeKeyEvent
                val code = native.keyCode
                // Handle Back / Escape / Button B / Stop reliably on ALL TV remotes (Xiaomi, Fire TV, Shield, BT)
                if (RemoteKeyMapper.isBackKey(code) || RemoteKeyMapper.isStopKey(code)) {
                    if (native.action == KeyEvent.ACTION_UP && !native.isCanceled) {
                        handleBackAction()
                    }
                    return@onPreviewKeyEvent true
                }
                if (native.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                if (showOsd) osdNonce += 1
                when {
                    RemoteKeyMapper.isConfirmKey(code) -> {
                        if (!showOsd && !showZappingDrawer && !showTracksDialog) {
                            touchOsd()
                            true
                        } else false
                    }
                    RemoteKeyMapper.isPlayPauseKey(code) -> {
                        togglePlayPause()
                        touchOsd()
                        true
                    }
                    RemoteKeyMapper.isPlayKey(code) -> {
                        if (!isPlaying) togglePlayPause()
                        touchOsd()
                        true
                    }
                    RemoteKeyMapper.isPauseKey(code) -> {
                        if (isPlaying) togglePlayPause()
                        touchOsd()
                        true
                    }
                    RemoteKeyMapper.isMenuOrInfoKey(code) -> {
                        if (showOsd) showTracksDialog = true else touchOsd()
                        true
                    }
                    RemoteKeyMapper.isRewindKey(code) && request.type != "live" -> {
                        seekDelta(-15_000L)
                        seekFeedback = "« -15s"
                        touchOsd()
                        true
                    }
                    RemoteKeyMapper.isFastForwardKey(code) && request.type != "live" -> {
                        seekDelta(15_000L)
                        seekFeedback = "+15s »"
                        touchOsd()
                        true
                    }
                    RemoteKeyMapper.isChannelUpKey(code) && request.type == "live" -> {
                        zapRelative(-1); true
                    }
                    RemoteKeyMapper.isChannelDownKey(code) && request.type == "live" -> {
                        zapRelative(1); true
                    }
                    (code == KeyEvent.KEYCODE_LAST_CHANNEL || code == KeyEvent.KEYCODE_TV_INPUT) && request.type == "live" && onLastChannel != null -> {
                        onLastChannel()
                        true
                    }
                    code in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 && request.type == "live" && channels.isNotEmpty() -> {
                        val digit = code - KeyEvent.KEYCODE_0
                        if (numericInput.length < 4) numericInput += digit.toString()
                        true
                    }
                    code == KeyEvent.KEYCODE_DPAD_UP && !showOsd && !showZappingDrawer && !showTracksDialog && request.type == "live" -> {
                        zapRelative(-1); true
                    }
                    code == KeyEvent.KEYCODE_DPAD_DOWN && !showOsd && !showZappingDrawer && !showTracksDialog && request.type == "live" -> {
                        zapRelative(1); true
                    }
                    code == KeyEvent.KEYCODE_DPAD_LEFT && !showOsd && !showZappingDrawer && !showTracksDialog && request.type != "live" -> {
                        seekDelta(-15_000L)
                        seekFeedback = "« -15s"
                        touchOsd()
                        true
                    }
                    code == KeyEvent.KEYCODE_DPAD_RIGHT && !showOsd && !showZappingDrawer && !showTracksDialog && request.type != "live" -> {
                        seekDelta(15_000L)
                        seekFeedback = "+15s »"
                        touchOsd()
                        true
                    }
                    else -> false
                }
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                if (!showZappingDrawer && !showTracksDialog) {
                    if (showOsd) {
                        showOsd = false
                    } else {
                        touchOsd()
                    }
                }
            }
    ) {
        if (useVlcEngine) {
            VlcSoftwarePlayerView(
                url = activeUrl,
                streamId = request.streamId,
                streamType = request.type,
                retryNonce = retryNonce,
                resumePositionMs = request.resumePositionMs,
                aspectMode = aspectMode,
                handle = vlcHandle,
                onBufferingChanged = { buf ->
                    isBuffering = buf
                    if (!buf) {
                        errorMessage = null
                        reconnectingText = null
                        retryCount = 0
                    }
                },
                onPlayingChanged = { playing ->
                    isPlaying = playing
                    if (playing) {
                        errorMessage = null
                        reconnectingText = null
                        retryCount = 0
                    }
                },
                onVideoResolution = { res -> videoResolution = res },
                onTracksChanged = { audios, subs ->
                    audioChoices = audios
                    subChoices = subs
                },
                onProgress = { pos, dur ->
                    currentPosMs = pos
                    durationMs = dur
                },
                onEnded = {
                    if (request.type == "series" && onNextEpisode != null) onNextEpisode()
                },
                onError = { errCode ->
                    triggerRecovery(errCode, isDecoderError = false)
                }
            )
        } else if (exoPlayer != null) {
            key(useCompatMode) {
                AndroidView(
                    factory = { ctx ->
                        val view = if (useCompatMode) {
                            LayoutInflater.from(ctx).inflate(R.layout.view_player_texture, null, false) as PlayerView
                        } else {
                            PlayerView(ctx).apply { useController = false }
                        }
                        view.apply {
                            useController = false
                            player = exoPlayer
                            keepScreenOn = true
                        }
                    },
                    update = { view ->
                        view.player = exoPlayer
                        view.resizeMode = when (aspectMode) {
                            AspectMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                            AspectMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                            AspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (isBuffering && errorMessage == null) {
            Column(modifier = Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = BoxColors.Gold, strokeWidth = 4.dp)
                if (!reconnectingText.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = reconnectingText!!,
                        color = BoxColors.Gold,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(8.dp)).padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (numericInput.isNotEmpty()) {
            Text(
                text = "CH $numericInput",
                color = Color.Black,
                fontWeight = FontWeight.Black,
                fontSize = 28.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(32.dp)
                    .background(BoxColors.Gold, RoundedCornerShape(14.dp))
                    .padding(horizontal = 22.dp, vertical = 10.dp)
            )
        }

        if (!seekFeedback.isNullOrBlank()) {
            Text(
                text = seekFeedback!!,
                color = Color.Black,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                modifier = Modifier.align(Alignment.Center).background(BoxColors.Gold.copy(alpha = 0.92f), RoundedCornerShape(12.dp)).padding(horizontal = 20.dp, vertical = 10.dp)
            )
        }

        if (errorMessage != null) {
            PlayerErrorOverlay(
                errorMessage = errorMessage!!,
                openInVlcLabel = strings.openInVlc,
                onRetry = {
                    retryCount = 0
                    errorMessage = null
                    reconnectingText = null
                    retryNonce += 1
                },
                onOpenVlc = { launchExternalVideoPlayer(context, activeUrl) },
                onBack = onBack,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        AnimatedVisibility(visible = showOsd && !showZappingDrawer && !showTracksDialog, enter = fadeIn(), exit = fadeOut()) {
            PlayerOsdOverlay(
                request = request,
                strings = strings,
                epgList = epgList,
                videoResolution = videoResolution,
                isFavorite = isFavorite,
                isPlaying = isPlaying,
                currentPosMs = currentPosMs,
                durationMs = durationMs,
                liveFormat = liveFormat,
                aspectMode = aspectMode,
                useVlcEngine = useVlcEngine,
                hasChannels = channels.isNotEmpty(),
                hasTrackChoices = audioChoices.isNotEmpty() || subChoices.isNotEmpty(),
                hasNextEpisode = onNextEpisode != null,
                osdPlayFocus = osdPlayFocus,
                onBack = onBack,
                onUserInteraction = ::touchOsd,
                onToggleFavorite = { touchOsd(); onToggleFavorite() },
                onTogglePlayPause = { touchOsd(); togglePlayPause() },
                onSeekTo = { pos -> touchOsd(); seekTo(pos) },
                onSeekDelta = { d -> touchOsd(); seekDelta(d) },
                onZapRelative = { d -> touchOsd(); zapRelative(d) },
                onOpenZapping = { touchOsd(); showZappingDrawer = true },
                onSwitchLiveFormat = {
                    touchOsd()
                    onToggleLiveFormat()
                    reconnectingText = null
                    activeUrl = if (!request.fallbackUrl.isNullOrBlank() && activeUrl == request.primaryUrl) request.fallbackUrl else request.primaryUrl
                },
                onToggleEngine = {
                    touchOsd()
                    retryCount = 0
                    errorMessage = null
                    reconnectingText = null
                    videoResolution = ""
                    useVlcEngine = !useVlcEngine
                },
                onNextEpisode = onNextEpisode?.let { cb -> { touchOsd(); cb() } },
                onOpenTracks = { touchOsd(); showTracksDialog = true },
                onCycleAspectMode = { touchOsd(); onCycleAspectMode() },
                onOpenVlc = { touchOsd(); launchExternalVideoPlayer(context, activeUrl) }
            )
        }

        AnimatedVisibility(visible = showZappingDrawer, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.CenterEnd)) {
            ZappingDrawer(
                channels = channels,
                currentStreamId = request.streamId,
                strings = strings,
                onSelectChannel = { ch -> showZappingDrawer = false; onZapChannel(ch) },
                onDismiss = { showZappingDrawer = false }
            )
        }

        AnimatedVisibility(visible = showTracksDialog, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.Center)) {
            TrackSelectorSheet(
                strings = strings,
                audioChoices = audioChoices,
                subChoices = subChoices,
                onSelectAudio = { choice ->
                    if (useVlcEngine) {
                        val (audios, subs) = vlcHandle.selectAudioTrack(choice.vlcTrackId)
                        audioChoices = audios
                        subChoices = subs
                    } else if (exoPlayer != null && choice.exoTrackGroup != null) {
                        val params = exoPlayer.trackSelectionParameters.buildUpon()
                            .setOverrideForType(
                                TrackSelectionOverride(choice.exoTrackGroup.mediaTrackGroup, choice.exoTrackIndex)
                            )
                            .build()
                        exoPlayer.trackSelectionParameters = params
                    }
                },
                onSelectSubtitle = { choice ->
                    if (useVlcEngine) {
                        val (audios, subs) = vlcHandle.selectSubtitleTrack(choice.vlcTrackId)
                        audioChoices = audios
                        subChoices = subs
                    } else if (exoPlayer != null && choice.exoTrackGroup != null) {
                        val params = exoPlayer.trackSelectionParameters.buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            .setOverrideForType(
                                TrackSelectionOverride(choice.exoTrackGroup.mediaTrackGroup, choice.exoTrackIndex)
                            )
                            .build()
                        exoPlayer.trackSelectionParameters = params
                    }
                },
                onDisableSubtitles = {
                    if (useVlcEngine) {
                        val (audios, subs) = vlcHandle.selectSubtitleTrack(-1)
                        audioChoices = audios
                        subChoices = subs
                    } else if (exoPlayer != null) {
                        val params = exoPlayer.trackSelectionParameters.buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            .build()
                        exoPlayer.trackSelectionParameters = params
                    }
                },
                onDismiss = { showTracksDialog = false }
            )
        }
    }
}
