package com.bookmedia.gallery.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed as lazyListItemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.bookmedia.gallery.data.DownloadTaskInfo
import com.bookmedia.gallery.data.MediaCacheManager
import com.bookmedia.gallery.model.ArchiveItem
import com.bookmedia.gallery.model.CarouselMediaEntry
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Minimalist vertical continuous media stream for albums (Manhwa / Webtoon reader style).
 */
@Composable
internal fun VerticalAlbumReaderScreen(
    item: ArchiveItem,
    baseUrl: String,
    cacheManager: MediaCacheManager,
    cacheVersion: Int = 0,
    isBlurMedia: Boolean = false,
    onToggleBlurMedia: () -> Unit = {},
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    downloadTasks: Map<String, DownloadTaskInfo> = emptyMap(),
    isDownloadingToDevice: Boolean = false,
    isDownloadedToDevice: Boolean = false,
    onDownloadToDevice: () -> Unit = {},
    onRemoveFromPhone: () -> Unit = {},
    onStartMediaDownload: (Long, Int) -> Unit = { _, _ -> },
    onCancelMediaDownload: (Long, Int) -> Unit = { _, _ -> },
    authToken: String = "",
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val systemBarsPadding = WindowInsets.systemBars.asPaddingValues()
    val playerController = rememberSharedPlayerController(baseUrl)
    val mediaList = remember(item, baseUrl, cacheManager, cacheVersion) {
        item.resolveMediaList(baseUrl, cacheManager)
    }
    var fullscreenVideo by remember(item.id) { mutableStateOf<Pair<CarouselMediaEntry, Float?>?>(null) }
    var showRemoveConfirm by remember(item.id) { mutableStateOf(false) }

    BackHandler(enabled = fullscreenVideo != null) {
        playerController.isInFullscreen = false
        fullscreenVideo = null
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0B0C0D))) {
        if (mediaList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = systemBarsPadding.calculateTopPadding() + 60.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("No media files available in this album", color = Color(0xFF9CA3A8), fontSize = 14.sp)
            }
        } else {
            val listState = rememberLazyListState()
            val activeVideoIdx by remember(mediaList) {
                derivedStateOf {
                    val info = listState.layoutInfo
                    val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2
                    info.visibleItemsInfo
                        .filter { it.index in mediaList.indices && mediaList[it.index].isVideo }
                        .minByOrNull { abs((it.offset + it.size / 2) - viewportCenter) }
                        ?.index
                }
            }

            Box(modifier = Modifier.fillMaxSize().privacyBlur(isBlurMedia)) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = systemBarsPadding.calculateTopPadding() + 52.dp,
                        bottom = systemBarsPadding.calculateBottomPadding() + 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    lazyListItemsIndexed(
                        items = mediaList,
                        key = { _, entry -> "${item.id}_${entry.index}_${entry.filename}" }
                    ) { idx, entry ->
                        if (entry.isVideo) {
                            var videoAspectRatio by remember(entry.url) { mutableStateOf<Float?>(null) }
                            var videoPlayer by remember(entry.url) { mutableStateOf<ExoPlayer?>(null) }
                            var showControls by remember(entry.url) { mutableStateOf(true) }
                            var isPlaying by remember(videoPlayer) { mutableStateOf(videoPlayer?.isPlaying == true) }
                            val aspect = videoAspectRatio ?: (4f / 3f)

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
                                    .fillMaxWidth()
                                    .aspectRatio(aspect)
                                    .background(Color.Black)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        if (videoPlayer != null) showControls = !showControls
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                val task = downloadTasks["${item.id}_${entry.index}"]
                                val fallbackMediaUrl = resolveVideoFallbackUrl(baseUrl, item.id, entry.filename, task)
                                VideoPlayerPage(
                                    videoUrl = entry.url,
                                    thumbnailUrl = entry.thumbnailUrl,
                                    previewUrl = if (entry.index == 1) item.resolvePreviewUrl(baseUrl) else "",
                                    isActive = (idx == activeVideoIdx && fullscreenVideo == null),
                                    authToken = authToken,
                                    playerController = playerController,
                                    onPlayerReady = { player -> videoPlayer = player },
                                    onVideoAspectRatio = { ratio -> videoAspectRatio = ratio },
                                    isLocal = entry.isLocal,
                                    fileSize = entry.size,
                                    downloadTask = task,
                                    fallbackUrl = fallbackMediaUrl,
                                    bottomPadding = 16.dp,
                                    onStartDownload = { onStartMediaDownload(item.id, entry.index) },
                                    onCancelDownload = { onCancelMediaDownload(item.id, entry.index) }
                                )

                                videoPlayer?.let { player ->
                                    if (showControls || !isPlaying) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.55f),
                                            modifier = Modifier
                                                .size(56.dp)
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
                                                    modifier = Modifier.size(32.dp)
                                                )
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .align(Alignment.BottomCenter)
                                                .background(Color.Black.copy(alpha = 0.65f))
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            VideoSeekerBar(
                                                exoPlayer = player,
                                                modifier = Modifier.fillMaxWidth(),
                                                isFullscreen = false,
                                                onToggleFullscreen = {
                                                    playerController.isInFullscreen = true
                                                    fullscreenVideo = entry to videoAspectRatio
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            var imageAspectRatio by remember(entry.url, entry.thumbnailUrl) { mutableStateOf<Float?>(null) }
                            var isFullLoaded by remember(entry.url) { mutableStateOf(false) }
                            var isFullFailed by remember(entry.url) { mutableStateOf(false) }

                            val containerModifier = if (imageAspectRatio != null) {
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(imageAspectRatio!!)
                                    .background(Color(0xFF121415))
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .height(280.dp)
                                    .background(Color(0xFF121415))
                            }

                            Box(modifier = containerModifier, contentAlignment = Alignment.Center) {
                                if (entry.thumbnailUrl.isNotBlank() && (!isFullLoaded || isFullFailed)) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context).data(entry.thumbnailUrl).crossfade(true).build(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        onSuccess = { state ->
                                            if (imageAspectRatio == null) {
                                                val d = state.result.drawable
                                                if (d.intrinsicWidth > 0 && d.intrinsicHeight > 0) {
                                                    imageAspectRatio = d.intrinsicWidth.toFloat() / d.intrinsicHeight.toFloat()
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                val highResUrl = entry.url.ifBlank { entry.thumbnailUrl }
                                AsyncImage(
                                    model = ImageRequest.Builder(context).data(highResUrl).crossfade(true).build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    onSuccess = { state ->
                                        val d = state.result.drawable
                                        if (d.intrinsicWidth > 0 && d.intrinsicHeight > 0) {
                                            imageAspectRatio = d.intrinsicWidth.toFloat() / d.intrinsicHeight.toFloat()
                                        }
                                        isFullLoaded = true
                                        isFullFailed = false
                                    },
                                    onError = {
                                        isFullLoaded = true
                                        isFullFailed = true
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )

                                if (imageAspectRatio == null && !isFullFailed) {
                                    CircularProgressIndicator(
                                        color = Color(0xFFD97706).copy(alpha = 0.5f),
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                PrivacyBlurOverlay(isBlurMedia, showIcon = true)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Color(0xFF17191A).copy(alpha = 0.95f))
                .padding(top = systemBarsPadding.calculateTopPadding())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = item.effectiveTitle,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onToggleBlurMedia, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = if (isBlurMedia) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (isBlurMedia) "Unblur media" else "Blur media",
                    tint = if (isBlurMedia) Accent else Color.White
                )
            }
            if (isDownloadingToDevice) {
                Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                }
            } else if (isDownloadedToDevice) {
                Icon(
                    imageVector = Icons.Default.OfflinePin,
                    contentDescription = "Saved on phone",
                    tint = Color(0xFF6FAA7F),
                    modifier = Modifier.padding(end = 2.dp).size(20.dp)
                )
                IconButton(onClick = { showRemoveConfirm = true }, modifier = Modifier.size(44.dp)) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Remove from phone",
                        tint = Color(0xFFFF9B9B)
                    )
                }
            } else {
                IconButton(onClick = onDownloadToDevice, modifier = Modifier.size(44.dp)) {
                    Icon(
                        imageVector = Icons.Default.DownloadForOffline,
                        contentDescription = "Save to phone",
                        tint = Color.White
                    )
                }
            }
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) Color(0xFFE25C6A) else Color.White
                )
            }
        }

        fullscreenVideo?.let { (entry, knownAspect) ->
            val task = downloadTasks["${item.id}_${entry.index}"]
            val fallbackMediaUrl = resolveVideoFallbackUrl(baseUrl, item.id, entry.filename, task)
            FullscreenVideoOverlay(
                videoUrl = entry.url,
                thumbnailUrl = entry.thumbnailUrl,
                previewUrl = if (entry.index == 1) item.resolvePreviewUrl(baseUrl) else "",
                title = "${item.effectiveTitle} • #${entry.index}",
                authToken = authToken,
                playerController = playerController,
                isLocal = entry.isLocal,
                fileSize = entry.size,
                downloadTask = task,
                fallbackUrl = fallbackMediaUrl,
                initialAspectRatio = knownAspect,
                onStartDownload = { onStartMediaDownload(item.id, entry.index) },
                onCancelDownload = { onCancelMediaDownload(item.id, entry.index) },
                onExit = {
                    playerController.isInFullscreen = false
                    fullscreenVideo = null
                }
            )
        }

        if (showRemoveConfirm) {
            val sizeLabel = remember(item.id) {
                com.bookmedia.gallery.model.formatBytes(cacheManager.getItemCacheSizeBytes(item.id))
            }
            RemoveFromPhoneDialog(
                sizeLabel = sizeLabel,
                onConfirm = {
                    showRemoveConfirm = false
                    onRemoveFromPhone()
                },
                onDismiss = { showRemoveConfirm = false }
            )
        }
    }
}
