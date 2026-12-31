package com.bookmedia.gallery.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.bookmedia.gallery.data.DownloadTaskInfo
import com.bookmedia.gallery.data.OriginAuth
import com.bookmedia.gallery.model.formatBytes
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

private val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

/**
 * Owns a single ExoPlayer instance across inline and fullscreen playback so toggling
 * fullscreen transfers the surface seamlessly without rebuffering or losing state.
 */
internal class SharedPlayerController(
    private val context: Context,
    private val baseUrl: String
) {
    private var currentUrl: String? = null
    private var currentToken: String? = null
    var player: ExoPlayer? = null
        private set
    @Volatile var isInFullscreen: Boolean = false
    @Volatile var isHostActive: Boolean = true

    fun acquire(videoUrl: String, authToken: String): ExoPlayer {
        val existing = player
        if (
            existing != null &&
            currentUrl == videoUrl &&
            currentToken == authToken &&
            existing.playerError == null
        ) {
            return existing
        }
        release()
        val token = authToken.trim()
        val shouldAttachAuth = token.isNotBlank() && OriginAuth.isSameOrigin(videoUrl, baseUrl)
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .apply {
                if (shouldAttachAuth) {
                    setDefaultRequestProperties(mapOf("Authorization" to "Bearer $token"))
                }
            }
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(context)
            .setDataSourceFactory(dataSourceFactory)
        val mediaUri = if (videoUrl.startsWith("file://", ignoreCase = true)) {
            Uri.fromFile(File(videoUrl.removePrefix("file://")))
        } else {
            Uri.parse(videoUrl)
        }
        val created = ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply {
                setSeekParameters(SeekParameters.CLOSEST_SYNC)
                setMediaItem(MediaItem.fromUri(mediaUri))
                prepare()
                playWhenReady = isHostActive
            }
        currentUrl = videoUrl
        currentToken = authToken
        player = created
        return created
    }

    fun pause() {
        player?.let {
            it.playWhenReady = false
            it.pause()
        }
    }

    fun releaseIfOwner(videoUrl: String) {
        if (!isInFullscreen && currentUrl == videoUrl) {
            release()
        }
    }

    fun release() {
        player?.let {
            it.stop()
            it.clearMediaItems()
            it.release()
        }
        player = null
        currentUrl = null
        currentToken = null
    }
}

@Composable
internal fun rememberSharedPlayerController(baseUrl: String): SharedPlayerController {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val controller = remember(context, baseUrl) {
        SharedPlayerController(context.applicationContext, baseUrl)
    }
    DisposableEffect(controller, lifecycleOwner) {
        val lifecycle = lifecycleOwner.lifecycle
        controller.isHostActive = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> controller.isHostActive = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    controller.isHostActive = false
                    controller.pause()
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            controller.release()
        }
    }
    return controller
}

internal fun resolveVideoFallbackUrl(
    baseUrl: String,
    archiveId: Long,
    filename: String,
    task: DownloadTaskInfo?
): String {
    val resolvedFilename = filename.ifBlank { task?.filename.orEmpty() }
    return if (resolvedFilename.isNotBlank()) {
        "${baseUrl.trimEnd('/')}/media/$archiveId/$resolvedFilename"
    } else {
        ""
    }
}

@Composable
internal fun VideoPlayerPage(
    videoUrl: String,
    thumbnailUrl: String = "",
    previewUrl: String = "",
    isActive: Boolean,
    authToken: String = "",
    playerController: SharedPlayerController,
    onPlayerReady: (ExoPlayer?) -> Unit = {},
    onVideoAspectRatio: (Float) -> Unit = {},
    isLocal: Boolean = true,
    fileSize: Long = 0L,
    downloadTask: DownloadTaskInfo? = null,
    bottomPadding: Dp = 60.dp,
    fallbackUrl: String = "",
    onStartDownload: () -> Unit = {},
    onCancelDownload: () -> Unit = {}
) {
    val context = LocalContext.current
    val animatedImageLoader = rememberAnimatedImageLoader()

    val isTaskCompleted = downloadTask?.status == "completed" || (downloadTask != null && downloadTask.percent >= 100f)
    val effectiveLocal = isLocal || isTaskCompleted
    val effectiveUrl = if (videoUrl.isNotBlank()) videoUrl else if (isTaskCompleted && fallbackUrl.isNotBlank()) fallbackUrl else ""

    if (!effectiveLocal || effectiveUrl.isBlank()) {
        DisposableEffect(Unit) {
            onPlayerReady(null)
            onDispose { }
        }
        var previewFailed by remember(previewUrl) { mutableStateOf(previewUrl.isBlank()) }
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(thumbnailUrl).crossfade(false).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    onSuccess = { state ->
                        val d = state.result.drawable
                        if (d.intrinsicWidth > 0 && d.intrinsicHeight > 0) {
                            onVideoAspectRatio(d.intrinsicWidth.toFloat() / d.intrinsicHeight.toFloat())
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (previewUrl.isNotBlank() && !previewFailed) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(previewUrl).crossfade(false).build(),
                    imageLoader = animatedImageLoader,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    onSuccess = { state ->
                        val d = state.result.drawable
                        if (d.intrinsicWidth > 0 && d.intrinsicHeight > 0) {
                            onVideoAspectRatio(d.intrinsicWidth.toFloat() / d.intrinsicHeight.toFloat())
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    onError = { previewFailed = true }
                )
            } else if (thumbnailUrl.isBlank()) {
                Text("Not saved on this phone", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
            }

            val isDownloading = downloadTask != null &&
                (downloadTask.status == "downloading" || downloadTask.status == "queued" || downloadTask.status == "started") &&
                !isTaskCompleted
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomPadding)
            ) {
                if (isDownloading && downloadTask != null) {
                    val pct = downloadTask.percent.toInt().coerceIn(0, 100)
                    val dlStr = formatBytes(downloadTask.downloadedBytes)
                    val totStr = formatBytes(if (downloadTask.totalBytes > 0) downloadTask.totalBytes else fileSize)
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (pct > 0) {
                                CircularProgressIndicator(
                                    progress = { (pct / 100f).coerceIn(0f, 1f) },
                                    color = Accent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                CircularProgressIndicator(
                                    color = Accent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = if (pct > 0) "$pct%${if (dlStr.isNotBlank()) " • $dlStr / $totStr" else ""}"
                                else if (downloadTask.status == "queued") "Queued..." else "Connecting...",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Cancel",
                                color = Color(0xFFFF8B8B),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable { onCancelDownload() }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onStartDownload() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DownloadForOffline,
                                contentDescription = "Save to phone and play",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            val szText = if (fileSize > 0) " (${formatBytes(fileSize)})" else ""
                            Text(
                                text = "Save to phone & Play$szText",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
        return
    }

    if (!isActive) {
        DisposableEffect(Unit) {
            onPlayerReady(null)
            onDispose { }
        }
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(thumbnailUrl).crossfade(false).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    onSuccess = { state ->
                        val d = state.result.drawable
                        if (d.intrinsicWidth > 0 && d.intrinsicHeight > 0) {
                            onVideoAspectRatio(d.intrinsicWidth.toFloat() / d.intrinsicHeight.toFloat())
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                CircularProgressIndicator(color = Color.White.copy(alpha = 0.4f), modifier = Modifier.size(24.dp))
            }
        }
        return
    }

    var retryKey by remember(effectiveUrl, authToken) { mutableIntStateOf(0) }
    val exoPlayer = remember(playerController, effectiveUrl, authToken, retryKey) {
        playerController.acquire(effectiveUrl, authToken)
    }

    var isFirstFrameRendered by remember(effectiveUrl, exoPlayer) {
        mutableStateOf(exoPlayer.playbackState == Player.STATE_READY && exoPlayer.currentPosition > 0L)
    }
    var playbackError by remember(effectiveUrl, exoPlayer) {
        mutableStateOf<String?>(exoPlayer.playerError?.let { formatPlaybackError(it) })
    }

    DisposableEffect(exoPlayer, effectiveUrl) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                isFirstFrameRendered = true
                playbackError = null
            }

            override fun onPlayerError(error: PlaybackException) {
                playbackError = formatPlaybackError(error)
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val ratio = (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                    onVideoAspectRatio(ratio)
                }
            }
        }
        exoPlayer.addListener(listener)
        onPlayerReady(exoPlayer)
        onDispose {
            exoPlayer.removeListener(listener)
            onPlayerReady(null)
            playerController.releaseIfOwner(effectiveUrl)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
            onRelease = { view ->
                if (view.player === playerController.player) {
                    view.player = null
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (!isFirstFrameRendered && playbackError == null && thumbnailUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(thumbnailUrl).build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        playbackError?.let { errMsg ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.82f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = Color(0xFFFF8B8B),
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = errMsg,
                        color = Color.White,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                playerController.release()
                                playbackError = null
                                retryKey++
                            }
                    ) {
                        Text(
                            text = "Retry",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatPlaybackError(error: PlaybackException): String {
    val detail = error.cause?.message?.takeIf { it.isNotBlank() } ?: error.message.orEmpty()
    return if (detail.isNotBlank()) {
        "Video error (${error.errorCodeName}): $detail"
    } else {
        "Video error (${error.errorCodeName})"
    }
}

@Composable
internal fun VideoSeekerBar(
    exoPlayer: ExoPlayer,
    modifier: Modifier = Modifier,
    isFullscreen: Boolean = false,
    onToggleFullscreen: (() -> Unit)? = null
) {
    var isPlaying by remember(exoPlayer) { mutableStateOf(exoPlayer.isPlaying) }
    var isMuted by remember(exoPlayer) { mutableStateOf(exoPlayer.volume == 0f) }
    var repeatMode by remember(exoPlayer) { mutableIntStateOf(exoPlayer.repeatMode) }
    var playbackSpeed by remember(exoPlayer) { mutableFloatStateOf(exoPlayer.playbackParameters.speed) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var currentPositionMs by remember(exoPlayer) { mutableLongStateOf(exoPlayer.currentPosition.coerceAtLeast(0L)) }
    var durationMs by remember(exoPlayer) { mutableLongStateOf(exoPlayer.duration.coerceAtLeast(0L)) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderPosition by remember { mutableFloatStateOf(0f) }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onVolumeChanged(volume: Float) {
                isMuted = volume == 0f
            }

            override fun onRepeatModeChanged(newMode: Int) {
                repeatMode = newMode
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                playbackSpeed = playbackParameters.speed
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    // Only poll playback position while actively playing and not scrubbing.
    LaunchedEffect(exoPlayer, isPlaying, isDraggingSlider) {
        if (exoPlayer.playbackState == Player.STATE_READY) {
            currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
        }
        while (isPlaying && !isDraggingSlider) {
            delay(250)
            if (exoPlayer.playbackState == Player.STATE_READY) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
            modifier = Modifier.size(34.dp)
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }

        Text(
            text = formatDuration(currentPositionMs),
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )

        Slider(
            value = if (isDraggingSlider) sliderPosition else {
                if (durationMs > 0) (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
            },
            onValueChange = { newPos ->
                isDraggingSlider = true
                sliderPosition = newPos
            },
            onValueChangeFinished = {
                isDraggingSlider = false
                val targetMs = (sliderPosition * durationMs).toLong()
                val resumeAfterSeek = exoPlayer.playWhenReady
                currentPositionMs = targetMs
                exoPlayer.seekTo(targetMs)
                exoPlayer.playWhenReady = resumeAfterSeek
                if (resumeAfterSeek) exoPlayer.play()
            },
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.25f)
            ),
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
                .padding(horizontal = 4.dp)
        )

        Text(
            text = formatDuration(durationMs),
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )

        Box {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (playbackSpeed != 1f) Accent.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.12f),
                modifier = Modifier
                    .padding(start = 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { showSpeedMenu = true }
            ) {
                Text(
                    text = formatSpeed(playbackSpeed),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
            DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
                PLAYBACK_SPEEDS.forEach { speed ->
                    val selected = speed == playbackSpeed
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = formatSpeed(speed),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) Accent else TextPrimary
                            )
                        },
                        onClick = {
                            exoPlayer.setPlaybackParameters(PlaybackParameters(speed))
                            showSpeedMenu = false
                        }
                    )
                }
            }
        }

        val isLooping = repeatMode == Player.REPEAT_MODE_ONE
        IconButton(
            onClick = {
                exoPlayer.repeatMode = if (isLooping) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
            },
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                imageVector = if (isLooping) Icons.Default.RepeatOne else Icons.Default.Repeat,
                contentDescription = if (isLooping) "Disable loop" else "Loop video",
                tint = if (isLooping) Accent else Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp)
            )
        }

        IconButton(
            onClick = {
                val nextMuted = !isMuted
                isMuted = nextMuted
                exoPlayer.volume = if (nextMuted) 0f else 1f
            },
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = if (isMuted) "Unmute" else "Mute",
                tint = Color.White.copy(alpha = if (isMuted) 0.6f else 0.95f),
                modifier = Modifier.size(16.dp)
            )
        }

        if (onToggleFullscreen != null) {
            IconButton(onClick = onToggleFullscreen, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                    contentDescription = if (isFullscreen) "Exit fullscreen" else "Fullscreen",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

private fun formatSpeed(speed: Float): String {
    val label = if (speed == speed.toInt().toFloat()) {
        speed.toInt().toString()
    } else {
        speed.toString().trimEnd('0').trimEnd('.')
    }
    return "${label}x"
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
internal fun FullscreenVideoOverlay(
    videoUrl: String,
    thumbnailUrl: String = "",
    previewUrl: String = "",
    title: String = "",
    authToken: String = "",
    playerController: SharedPlayerController,
    isLocal: Boolean = true,
    fileSize: Long = 0L,
    downloadTask: DownloadTaskInfo? = null,
    fallbackUrl: String = "",
    initialAspectRatio: Float? = null,
    onStartDownload: () -> Unit = {},
    onCancelDownload: () -> Unit = {},
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }
    val systemBarsPadding = WindowInsets.systemBars.asPaddingValues()
    var videoPlayer by remember(videoUrl) { mutableStateOf<ExoPlayer?>(null) }
    var videoAspectRatio by remember(videoUrl) { mutableStateOf(initialAspectRatio) }
    var showControls by remember(videoUrl) { mutableStateOf(true) }
    var isPlaying by remember(videoPlayer) { mutableStateOf(videoPlayer?.isPlaying == true) }

    BackHandler { onExit() }

    DisposableEffect(activity, view) {
        val originalOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val window = activity?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, view) }
        insetsController?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            activity?.requestedOrientation = originalOrientation
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(activity, videoAspectRatio) {
        val ratio = videoAspectRatio ?: return@LaunchedEffect
        activity?.requestedOrientation = if (ratio > 1.05f) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
    }

    DisposableEffect(videoPlayer) {
        val player = videoPlayer
        if (player == null) {
            onDispose { }
        } else {
            isPlaying = player.isPlaying
            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }
            }
            player.addListener(listener)
            onDispose { player.removeListener(listener) }
        }
    }

    LaunchedEffect(videoPlayer, showControls, isPlaying) {
        if (videoPlayer != null && showControls && isPlaying) {
            delay(3500)
            showControls = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                showControls = !showControls
            },
        contentAlignment = Alignment.Center
    ) {
        VideoPlayerPage(
            videoUrl = videoUrl,
            thumbnailUrl = thumbnailUrl,
            previewUrl = previewUrl,
            isActive = true,
            authToken = authToken,
            playerController = playerController,
            onPlayerReady = { player -> videoPlayer = player },
            onVideoAspectRatio = { ratio -> videoAspectRatio = ratio },
            isLocal = isLocal,
            fileSize = fileSize,
            downloadTask = downloadTask,
            fallbackUrl = fallbackUrl,
            bottomPadding = systemBarsPadding.calculateBottomPadding() + 24.dp,
            onStartDownload = onStartDownload,
            onCancelDownload = onCancelDownload
        )

        if (showControls || !isPlaying) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(top = systemBarsPadding.calculateTopPadding())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onExit, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit fullscreen", tint = Color.White)
                }
                if (title.isNotBlank()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        videoPlayer?.let { player ->
            if (showControls || !isPlaying) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier
                        .size(64.dp)
                        .align(Alignment.Center)
                        .clip(CircleShape)
                        .clickable {
                            if (player.isPlaying) player.pause() else player.play()
                            showControls = true
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Color.Black.copy(alpha = 0.7f))
                        .padding(bottom = systemBarsPadding.calculateBottomPadding())
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    VideoSeekerBar(
                        exoPlayer = player,
                        modifier = Modifier.fillMaxWidth(),
                        isFullscreen = true,
                        onToggleFullscreen = onExit
                    )
                }
            }
        }
    }
}

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
