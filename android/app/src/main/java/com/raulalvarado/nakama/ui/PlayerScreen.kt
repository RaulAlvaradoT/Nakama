package com.raulalvarado.nakama.ui

import android.content.pm.ActivityInfo
import android.os.Build
import android.view.KeyEvent as AndroidKeyEvent
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.PopupProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.raulalvarado.nakama.NakamaApplication
import com.raulalvarado.nakama.R
import com.raulalvarado.nakama.data.CastDeviceInfo
import com.raulalvarado.nakama.data.CastMediaRequest
import com.raulalvarado.nakama.data.CastRoute
import com.raulalvarado.nakama.data.CastStartEvent
import com.raulalvarado.nakama.data.EpisodeDto
import com.raulalvarado.nakama.data.GoogleCastUiState
import com.raulalvarado.nakama.data.LocalCastClient
import com.raulalvarado.nakama.data.LocalCastPlaybackState
import com.raulalvarado.nakama.data.LocalCastServer
import com.raulalvarado.nakama.data.LocalCastStartRequest
import com.raulalvarado.nakama.data.SourceDto
import com.raulalvarado.nakama.data.displayLabel
import com.raulalvarado.nakama.data.toClockLabel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PlayerScreen(
    episode: EpisodeDto,
    arcTitle: String,
    coverUrl: String?,
    isTv: Boolean,
    initialProgressMs: Long,
    watched: Boolean,
    onBack: () -> Unit,
    onNext: (String) -> Unit,
    onProgress: (Long, Long, Boolean) -> Unit,
    onFlush: () -> Unit,
    nextEpisode: () -> com.raulalvarado.nakama.data.EpisodeRef?,
    castStart: CastStartEvent? = null,
) {
    val context = LocalContext.current
    val sources = remember(episode.episodeKey) {
        episode.sources.sortedWith(
            compareBy<SourceDto> { if (it.version == "sub") 0 else 1 }
                .thenBy { when (it.quality) { "1080p" -> 0; "720p" -> 1; "480p" -> 2; else -> 3 } }
        )
    }
    var sourceIndex by remember(episode.episodeKey) { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(episode.durationSeconds * 1000L) }
    var ended by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showControls by remember { mutableStateOf(true) }
    var sliderValue by remember { mutableFloatStateOf(0f) }
    var sliderDragging by remember { mutableStateOf(false) }
    var rootFocused by remember { mutableStateOf(false) }
    var sourceRevision by remember(episode.episodeKey) { mutableIntStateOf(0) }
    var controlsTick by remember { mutableIntStateOf(0) }
    var seekBaseMs by remember { mutableLongStateOf(0L) }
    var seekDeltaMs by remember { mutableLongStateOf(0L) }
    var lastSeekAt by remember { mutableLongStateOf(0L) }
    var lastSeekDirection by remember { mutableIntStateOf(0) }
    var seekUiUntil by remember { mutableLongStateOf(0L) }
    var seekHudText by remember { mutableStateOf<String?>(null) }
    var seekHudTick by remember { mutableIntStateOf(0) }
    var sourceMenuOpen by remember { mutableStateOf(false) }
    var holdJob by remember { mutableStateOf<Job?>(null) }
    var firstFrameRendered by remember(episode.episodeKey) { mutableStateOf(false) }
    var showCastDialog by remember { mutableStateOf(false) }
    var localCastDevice by remember { mutableStateOf<CastDeviceInfo?>(null) }
    var localCastState by remember { mutableStateOf<LocalCastPlaybackState?>(null) }
    var castMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val activity = context.findActivity()
    val googleCastManager = remember {
        if (isTv) null else (context.applicationContext as NakamaApplication).container.googleCastManager
    }
    val emptyGoogleCastState = remember { MutableStateFlow(GoogleCastUiState()) }
    val googleCastState by (googleCastManager?.state ?: emptyGoogleCastState).collectAsState()
    val serverCastState by LocalCastServer.state.collectAsState()

    val exoPlayer = remember(episode.episodeKey) {
        ExoPlayer.Builder(context).build().apply {
            setHandleAudioBecomingNoisy(true)
            playWhenReady = true
        }
    }

    val selectedSource = sources.getOrNull(sourceIndex)

    fun togglePlayback() {
        if (exoPlayer.playWhenReady) {
            exoPlayer.pause()
            showControls = true
            controlsTick += 1
        } else {
            exoPlayer.play()
            // Al reanudar, ocultar al instante para que los subtítulos queden visibles.
            showControls = false
            runCatching { focusRequester.requestFocus() }
        }
    }

    fun sendLocalControl(action: String, positionMs: Long = 0L) {
        val device = localCastDevice ?: return
        scope.launch { LocalCastClient.control(device, action, positionMs) }
    }

    fun startLocalCast(device: CastDeviceInfo) {
        val source = selectedSource
        if (source == null) {
            castMessage = "Este episodio no tiene una fuente disponible"
            return
        }
        showCastDialog = false
        scope.launch {
            val request = LocalCastStartRequest(
                episodeKey = episode.episodeKey,
                sourceIndex = sourceIndex,
                positionMs = position,
                durationMs = duration,
                title = episode.title,
                arcTitle = arcTitle,
                senderName = Build.MODEL,
            )
            if (LocalCastClient.start(device, request)) {
                localCastDevice = device
                localCastState = LocalCastPlaybackState(
                    active = true,
                    episodeKey = episode.episodeKey,
                    title = episode.title,
                    arcTitle = arcTitle,
                    positionMs = position,
                    durationMs = duration,
                    isPlaying = true,
                    sourceIndex = sourceIndex,
                    senderName = Build.MODEL,
                )
                exoPlayer.pause()
                castMessage = null
            } else {
                castMessage = "No se pudo conectar con ${device.name}"
            }
        }
    }

    fun startGoogleCast(route: CastRoute) {
        val source = selectedSource
        val manager = googleCastManager
        if (source == null || manager == null) {
            castMessage = "No se pudo iniciar la transmisión"
            return
        }
        showCastDialog = false
        manager.connectAndCast(
            route.id,
            CastMediaRequest(
                url = source.url,
                title = episode.title,
                subtitle = arcTitle,
                positionMs = position,
            ),
        )
        exoPlayer.pause()
    }

    fun seekBy(direction: Int, steps: Int = 1) {
        val now = System.currentTimeMillis()
        val changedDirection = lastSeekDirection != 0 && lastSeekDirection != direction
        if (now - lastSeekAt > 1_500L || changedDirection) {
            seekBaseMs = position
            seekDeltaMs = 0L
        }

        seekDeltaMs += direction * steps * 10_000L
        val max = if (duration > 0) duration else Long.MAX_VALUE
        val target = (seekBaseMs + seekDeltaMs).coerceIn(0L, max)
        val actualDelta = target - seekBaseMs

        lastSeekAt = now
        lastSeekDirection = direction
        seekUiUntil = now + 5_000L
        position = target
        if (!sliderDragging) sliderValue = target.toFloat()
        showControls = true
        controlsTick += 1
        seekHudText = formatSeekDelta(actualDelta)
        seekHudTick += 1
        exoPlayer.seekTo(target)
    }

    fun startHoldSeek(direction: Int) {
        if (holdJob?.isActive == true) return
        seekBy(direction)
        holdJob = scope.launch {
            delay(450)
            while (rootFocused) {
                seekBy(direction)
                delay(300)
            }
            holdJob = null
        }
    }

    fun stopHoldSeek() {
        holdJob?.cancel()
        holdJob = null
    }

    DisposableEffect(episode.episodeKey) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) ended = true
                val d = exoPlayer.duration
                if (d > 0) duration = d
            }

            override fun onRenderedFirstFrame() {
                firstFrameRendered = true
            }

            override fun onPlayerError(playerError: PlaybackException) {
                if (sourceIndex + 1 < sources.size) {
                    sourceIndex += 1
                    sourceRevision += 1
                    error = "Calidad no disponible. Probando ${sources[sourceIndex].quality}…"
                } else {
                    error = "No se pudo reproducir el episodio (${playerError.errorCodeName})."
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            val pos = exoPlayer.currentPosition
            val dur = exoPlayer.duration.coerceAtLeast(0)
            onProgress(pos, dur, ended)
            onFlush()
            if (isTv && LocalCastServer.state.value.let { it.active && it.episodeKey == episode.episodeKey }) {
                LocalCastServer.stopSession()
            }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(episode.episodeKey) {
        val cast = castStart?.takeIf { it.request.episodeKey == episode.episodeKey }
        val startSourceIndex = (cast?.request?.sourceIndex ?: 0)
            .coerceIn(0, (sources.size - 1).coerceAtLeast(0))
        val source = sources.getOrNull(startSourceIndex)
        if (source == null) {
            error = "Este episodio no tiene fuentes disponibles."
            return@LaunchedEffect
        }
        val resume = when {
            cast != null -> cast.request.positionMs.coerceAtLeast(0)
            !watched && initialProgressMs > 5_000 -> initialProgressMs
            else -> 0L
        }
        sourceIndex = startSourceIndex
        position = resume
        sliderValue = resume.toFloat()
        firstFrameRendered = false
        exoPlayer.setMediaItem(MediaItem.fromUri(source.url))
        exoPlayer.prepare()
        if (resume > 0) exoPlayer.seekTo(resume)
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(sourceRevision) {
        if (sourceRevision == 0) return@LaunchedEffect
        val source = sources.getOrNull(sourceIndex) ?: return@LaunchedEffect
        val currentPosition = exoPlayer.currentPosition.coerceAtLeast(0)
        exoPlayer.setMediaItem(MediaItem.fromUri(source.url))
        exoPlayer.prepare()
        if (currentPosition > 0) exoPlayer.seekTo(currentPosition)
        exoPlayer.playWhenReady = true
        error = null
    }

    LaunchedEffect(episode.episodeKey) {
        var lastSaved = 0L
        while (true) {
            if (exoPlayer.isPlaying) {
                val actual = exoPlayer.currentPosition.coerceAtLeast(0)
                val dur = exoPlayer.duration.coerceAtLeast(0)
                val now = System.currentTimeMillis()
                val closeToTarget = kotlin.math.abs(actual - position) < 2_000L
                if (now >= seekUiUntil || closeToTarget) {
                    position = actual
                    if (!sliderDragging) sliderValue = actual.toFloat()
                }
                if (dur > 0) duration = dur
                if (now - lastSaved > 5_000) {
                    onProgress(actual, if (dur > 0) dur else episode.durationSeconds * 1000L, false)
                    lastSaved = now
                }
            }
            if (isTv && LocalCastServer.state.value.active) {
                val current = exoPlayer.currentPosition.coerceAtLeast(0)
                val total = exoPlayer.duration.takeIf { it > 0 }
                    ?: (episode.durationSeconds * 1000L)
                LocalCastServer.updatePlayback(
                    episodeKey = episode.episodeKey,
                    title = episode.title,
                    arcTitle = arcTitle,
                    positionMs = current,
                    durationMs = total,
                    isPlaying = exoPlayer.isPlaying,
                    sourceIndex = sourceIndex,
                )
            }
            delay(1_000)
        }
    }

    LaunchedEffect(isTv, serverCastState.active) {
        if (!isTv || !serverCastState.active) return@LaunchedEffect
        LocalCastServer.controls.collect { control ->
            when (control.action) {
                "play" -> exoPlayer.play()
                "pause" -> exoPlayer.pause()
                "seek" -> {
                    val max = if (duration > 0) duration else Long.MAX_VALUE
                    val target = control.positionMs.coerceIn(0L, max)
                    position = target
                    sliderValue = target.toFloat()
                    seekUiUntil = System.currentTimeMillis() + 5_000L
                    exoPlayer.seekTo(target)
                }
                "next" -> {
                    val next = nextEpisode()
                    if (next != null) {
                        LocalCastServer.updateEpisode(next.episode.episodeKey)
                        onNext(next.episode.episodeKey)
                    }
                }
                "stop" -> {
                    LocalCastServer.stopSession()
                    onBack()
                }
            }
        }
    }

    LaunchedEffect(castMessage) {
        if (castMessage != null) {
            delay(4_000)
            castMessage = null
        }
    }

    LaunchedEffect(googleCastState.error) {
        val castError = googleCastState.error ?: return@LaunchedEffect
        castMessage = castError
        googleCastManager?.clearError()
    }

    LaunchedEffect(localCastDevice?.id) {
        val device = localCastDevice ?: return@LaunchedEffect
        while (true) {
            val state = LocalCastClient.playbackState(device)
            if (state != null) {
                if (!state.active) {
                    localCastState = null
                    localCastDevice = null
                    break
                }
                localCastState = state
            }
            delay(600)
        }
    }

    LaunchedEffect(ended) {
        if (ended) {
            onProgress(duration, duration, true)
            onFlush()
            val next = nextEpisode()
            if (next != null) onNext(next.episode.episodeKey) else onBack()
        }
    }

    RequestTvFocus(focusRequester, isTv, episode.episodeKey)

    LaunchedEffect(showControls, isPlaying, controlsTick) {
        if (showControls && isPlaying) {
            delay(6_000)
            showControls = false
            runCatching { focusRequester.requestFocus() }
        }
    }

    LaunchedEffect(seekHudTick) {
        if (seekHudTick > 0) {
            delay(1_000)
            seekHudText = null
        }
    }

    DisposableEffect(Unit) {
        if (PlayerSessionState.active == 0) {
            PlayerSessionState.previousOrientation = activity?.requestedOrientation
        }
        PlayerSessionState.active += 1

        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val controller = activity?.let { WindowCompat.getInsetsController(it.window, it.window.decorView) }
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (!isTv) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        onDispose {
            PlayerSessionState.active = (PlayerSessionState.active - 1).coerceAtLeast(0)
            if (PlayerSessionState.active == 0) {
                activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                controller?.show(WindowInsetsCompat.Type.systemBars())
                if (!isTv) {
                    activity?.requestedOrientation =
                        PlayerSessionState.previousOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
                PlayerSessionState.previousOrientation = null
            }
        }
    }

    LaunchedEffect(episode.episodeKey) {
        if (!isTv) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    BackHandler {
        localCastDevice?.let { device ->
            scope.launch { LocalCastClient.control(device, "stop") }
            localCastDevice = null
            localCastState = null
        }
        if (googleCastManager != null && (googleCastState.connecting || googleCastState.connectedDevice != null)) {
            googleCastManager.stopCast()
        }
        onBack()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .onFocusChanged { rootFocused = it.isFocused }
            .focusable()
            .onKeyEvent { event ->
                if (!rootFocused) return@onKeyEvent false
                if (event.key == Key.Back) return@onKeyEvent false
                if (!firstFrameRendered) return@onKeyEvent false

                if (event.type == KeyEventType.KeyDown) {
                    if (event.key == Key.DirectionLeft) {
                        startHoldSeek(-1)
                        return@onKeyEvent true
                    }
                    if (event.key == Key.DirectionRight) {
                        startHoldSeek(1)
                        return@onKeyEvent true
                    }
                    return@onKeyEvent false
                }
                if (event.type != KeyEventType.KeyUp) return@onKeyEvent false

                if (event.key == Key.DirectionLeft || event.key == Key.DirectionRight) {
                    stopHoldSeek()
                    return@onKeyEvent true
                }

                val nativeCode = event.nativeKeyEvent.keyCode
                if (nativeCode == AndroidKeyEvent.KEYCODE_MENU || nativeCode == AndroidKeyEvent.KEYCODE_SETTINGS) {
                    if (sources.size > 1) {
                        sourceIndex = (sourceIndex + 1) % sources.size
                        sourceRevision += 1
                    }
                    showControls = true
                    controlsTick += 1
                    return@onKeyEvent true
                }

                val isOkKey = event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.Spacebar
                when {
                    event.key == Key.DirectionUp || event.key == Key.DirectionDown -> {
                        showControls = !showControls
                        controlsTick += 1
                        true
                    }
                    isOkKey -> {
                        togglePlayback()
                        true
                    }
                    event.key == Key.MediaPlayPause -> {
                        togglePlayback()
                        true
                    }
                    else -> {
                        showControls = true
                        controlsTick += 1
                        false
                    }
                }
            },
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                }
            },
            update = { view ->
                view.subtitleView?.setBottomPaddingFraction(0.18f)
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (!firstFrameRendered) {
            Box(Modifier.fillMaxSize()) {
                CoverBackdrop(
                    url = coverUrl,
                    title = arcTitle,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.55f),
                                )
                            )
                        ),
                )
                Text(
                    text = error ?: "Cargando...",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = if (isTv) 12.sp else 10.sp,
                    ),
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 2,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = if (isTv) 30.dp else 18.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.58f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isTv) {
                    if (isTv) return@pointerInput
                    var tapCount = 0
                    var tapSide = 0
                    var resetJob: Job? = null

                    detectTapGestures(onTap = { offset ->
                        if (!firstFrameRendered) return@detectTapGestures
                        val side = if (offset.x < size.width / 2f) -1 else 1
                        if (tapSide == side) {
                            tapCount += 1
                        } else {
                            tapCount = 1
                            tapSide = side
                        }
                        resetJob?.cancel()
                        resetJob = scope.launch {
                            delay(380)
                            val count = tapCount
                            val finalSide = tapSide
                            tapCount = 0
                            tapSide = 0
                            if (count <= 1) {
                                showControls = !showControls
                            } else {
                                seekBy(finalSide, count - 1)
                            }
                        }
                    })
                }
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (showControls && firstFrameRendered) {
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.82f),
                                Color.Transparent,
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.9f),
                            )
                        )
                    } else {
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                    }
                )
        )

        if (seekHudText != null && firstFrameRendered) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = if (isTv) 80.dp else 24.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
                    .padding(
                        horizontal = if (isTv) 22.dp else 14.dp,
                        vertical = if (isTv) 14.dp else 10.dp,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = seekHudText ?: "",
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = if (isTv) 38.sp else 26.sp),
                    color = Color.White,
                )
                Text(
                    text = position.toClockLabel(),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 13.sp else 10.sp),
                    color = Color.White.copy(alpha = 0.72f),
                )
            }
        }

        if (showControls && firstFrameRendered) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (isTv) 34.dp else 14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TvIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        onClick = onBack,
                        isTv = isTv,
                        modifier = Modifier.focusProperties { canFocus = false },
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = arcTitle.uppercase(),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 10.sp else 7.sp),
                            color = NakamaCyan,
                            letterSpacing = 2.sp,
                        )
                        Text(
                            text = "Episodio ${episode.number} · ${episode.title}",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = if (isTv) 24.sp else 16.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!isTv) {
                        TvIconButton(
                            painter = painterResource(R.drawable.ic_cast),
                            contentDescription = "Transmitir",
                            onClick = { showCastDialog = true },
                            isTv = false,
                        )
                    }
                    if (selectedSource != null) {
                        Box {
                            SourceChip(
                                text = "${selectedSource.versionLabel} · ${selectedSource.quality}",
                                selected = true,
                                isTv = isTv,
                            ) {
                                if (isTv) {
                                    if (sources.size > 1) {
                                        sourceIndex = (sourceIndex + 1) % sources.size
                                        sourceRevision += 1
                                    }
                                } else {
                                    sourceMenuOpen = !sourceMenuOpen
                                }
                            }
                            DropdownMenu(
                                expanded = sourceMenuOpen,
                                onDismissRequest = { sourceMenuOpen = false },
                                properties = PopupProperties(focusable = false),
                                modifier = Modifier.background(NakamaSurface),
                            ) {
                                sources.forEachIndexed { index, source ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = source.displayLabel(),
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontSize = if (isTv) 13.sp else 11.sp,
                                                ),
                                                color = if (index == sourceIndex) NakamaCyan else NakamaText,
                                            )
                                        },
                                        onClick = {
                                            if (index != sourceIndex) {
                                                sourceIndex = index
                                                sourceRevision += 1
                                            }
                                            sourceMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(
                            if (isPlaying) R.drawable.player_pause else R.drawable.player_play
                        ),
                        contentDescription = if (isPlaying) "Pausa" else "Reproducir",
                        modifier = Modifier
                            .size(if (isTv) 78.dp else 62.dp)
                            .focusProperties { canFocus = false }
                            .clickable { togglePlayback() },
                        contentScale = ContentScale.Fit,
                    )
                }

                Column {
                    if (error != null) {
                        Text(
                            text = error ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFFC2C8),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF3A0C12))
                                .padding(8.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isTv) 14.dp else 8.dp),
                    ) {
                        Text(
                            text = "${position.toClockLabel()} / ${duration.toClockLabel()}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 12.sp else 9.sp),
                            color = Color.White,
                            maxLines = 1,
                        )
                        SeaSlider(
                            value = if (duration > 0) sliderValue.coerceIn(0f, duration.toFloat()) else 0f,
                            onValueChange = {
                                sliderDragging = true
                                sliderValue = it
                                position = it.toLong()
                                seekUiUntil = System.currentTimeMillis() + 5_000L
                            },
                            onValueChangeFinished = {
                                sliderDragging = false
                                seekUiUntil = System.currentTimeMillis() + 5_000L
                                exoPlayer.seekTo(sliderValue.toLong())
                            },
                            valueRange = 0f..(if (duration > 0) duration.toFloat() else 1f),
                            isTv = isTv,
                            modifier = Modifier.weight(1f),
                        )
                        Image(
                            painter = painterResource(R.drawable.player_next),
                            contentDescription = "Siguiente episodio",
                            modifier = Modifier
                                .size(if (isTv) 48.dp else 40.dp)
                                .focusProperties { canFocus = false }
                                .clickable {
                                    val next = nextEpisode()
                                    if (next != null) onNext(next.episode.episodeKey)
                                },
                            contentScale = ContentScale.Fit,
                        )
                    }
                }
            }
        }

        if (showCastDialog && !isTv) {
            CastPickerDialog(
                googleCastManager = googleCastManager,
                onDismiss = { showCastDialog = false },
                onSelectLocal = { startLocalCast(it) },
                onSelectGoogle = { startGoogleCast(it) },
            )
        }

        if (castMessage != null) {
            Text(
                text = castMessage ?: "",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xCC3A0C12))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        localCastDevice?.let { device ->
            LocalCastRemoteOverlay(
                device = device,
                state = localCastState,
                onPlayPause = {
                    val playing = localCastState?.isPlaying == true
                    localCastState = localCastState?.copy(isPlaying = !playing)
                    sendLocalControl(if (playing) "pause" else "play")
                },
                onSeekBy = { delta ->
                    val target = ((localCastState?.positionMs ?: position) + delta).coerceAtLeast(0)
                    localCastState = localCastState?.copy(positionMs = target)
                    sendLocalControl("seek", target)
                },
                onNext = { sendLocalControl("next") },
                onStop = {
                    sendLocalControl("stop")
                    localCastDevice = null
                    localCastState = null
                },
            )
        }

        val googleDevice = googleCastState.connectedDevice
        if (googleCastManager != null && (googleCastState.connecting || googleDevice != null)) {
            GoogleCastRemoteOverlay(
                deviceName = googleDevice ?: "Chromecast",
                connecting = googleCastState.connecting,
                title = googleCastState.castingTitle,
                onStop = { googleCastManager.stopCast() },
            )
        }
    }
}
