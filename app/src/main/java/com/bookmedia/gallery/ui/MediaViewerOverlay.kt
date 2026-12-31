package com.bookmedia.gallery.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.OfflinePin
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.bookmedia.gallery.data.DownloadTaskInfo
import com.bookmedia.gallery.data.MediaCacheManager
import com.bookmedia.gallery.model.ArchiveItem
import com.bookmedia.gallery.model.CarouselMediaEntry
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MediaViewerOverlay(
    items: List<ArchiveItem>,
    initialIndex: Int,
    baseUrl: String,
    cacheManager: MediaCacheManager,
    cachedItemIds: Set<Long>,
    cacheVersion: Int = 0,
    isBlurMedia: Boolean = false,
    onToggleBlurMedia: () -> Unit = {},
    favoriteIds: Set<Long>,
    onToggleFavorite: (Long) -> Unit,
    onOpenVerticalReader: (ArchiveItem) -> Unit = {},
    onSelectCreator: (String) -> Unit = {},
    downloadTasks: Map<String, DownloadTaskInfo> = emptyMap(),
    downloadingToDeviceIds: Set<Long> = emptySet(),
    downloadedToDeviceIds: Set<Long> = emptySet(),
    onDownloadToDevice: (Long) -> Unit = {},
    onRemoveFromPhone: (Long) -> Unit = {},
    onStartMediaDownload: (Long, Int) -> Unit = { _, _ -> },
    onCancelMediaDownload: (Long, Int) -> Unit = { _, _ -> },
    onEnsureDetails: (Long) -> Unit = {},
    authToken: String = "",
    onClose: () -> Unit
) {
    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    val safeInitial = initialIndex.coerceIn(0, items.lastIndex)
    val postPagerState = rememberPagerState(initialPage = safeInitial, pageCount = { items.size })
    val playerController = rememberSharedPlayerController(baseUrl)
    var showControls by remember { mutableStateOf(false) }
    var isPhotoZoomed by remember { mutableStateOf(false) }
    var activePlayer by remember { mutableStateOf<ExoPlayer?>(null) }
    var activeVideoEntry by remember { mutableStateOf<CarouselMediaEntry?>(null) }
    var activeVideoAspectRatio by remember { mutableStateOf<Float?>(null) }
    var fullscreenVideo by remember { mutableStateOf<Pair<ArchiveItem, CarouselMediaEntry>?>(null) }
    var pendingRemoveItemId by remember { mutableStateOf<Long?>(null) }
    val currentPost = items.getOrNull(postPagerState.currentPage.coerceIn(0, items.lastIndex))

    LaunchedEffect(postPagerState.currentPage) {
        isPhotoZoomed = false
    }

    BackHandler(enabled = fullscreenVideo != null) {
        playerController.isInFullscreen = false
        fullscreenVideo = null
    }
    LaunchedEffect(currentPost?.id) {
        currentPost?.let { onEnsureDetails(it.id) }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val offsetY = remember { Animatable(0f) }
    val dismissThreshold = 180f

    val draggableState = rememberDraggableState { delta ->
        scope.launch {
            offsetY.snapTo(offsetY.value + delta)
        }
    }

    val systemBarsPadding = WindowInsets.systemBars.asPaddingValues()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val progress = (abs(offsetY.value) / 600f).coerceIn(0f, 1f)
                alpha = 1f - (progress * 0.5f)
                translationY = offsetY.value
            }
            .background(Color(0xFF24282B))
            .draggable(
                state = draggableState,
                orientation = Orientation.Vertical,
                enabled = !isPhotoZoomed && fullscreenVideo == null,
                onDragStopped = { velocity ->
                    if (abs(offsetY.value) > dismissThreshold || abs(velocity) > 1200f) {
                        onClose()
                    } else {
                        scope.launch { offsetY.animateTo(0f) }
                    }
                }
            )
    ) {
        val isSettled = !postPagerState.isScrollInProgress
        Box(modifier = Modifier.fillMaxSize().privacyBlur(isBlurMedia)) {
            HorizontalPager(
                state = postPagerState,
                userScrollEnabled = !isPhotoZoomed && fullscreenVideo == null,
                beyondViewportPageCount = 0,
                key = { idx -> items.getOrNull(idx)?.id ?: -idx.toLong() - 1L },
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val post = items.getOrNull(page) ?: return@HorizontalPager
                val isCurrentPost = postPagerState.currentPage == page
                val canPlay = isCurrentPost && isSettled && fullscreenVideo == null

                PostMediaViewer(
                    post = post,
                    baseUrl = baseUrl,
                    cacheManager = cacheManager,
                    cacheVersion = cacheVersion,
                    isActivePost = canPlay,
                    authToken = authToken,
                    playerController = playerController,
                    onTap = { showControls = !showControls },
                    onZoomChanged = { zoomed ->
                        if (isCurrentPost) isPhotoZoomed = zoomed
                    },
                    onActivePlayerChanged = { player ->
                        if (canPlay) activePlayer = player
                    },
                    onActiveEntryChanged = { entry ->
                        if (canPlay) activeVideoEntry = entry
                    },
                    onActiveVideoAspectRatio = { ratio ->
                        if (canPlay) activeVideoAspectRatio = ratio
                    },
                    downloadTasks = downloadTasks,
                    onStartDownload = onStartMediaDownload,
                    onCancelDownload = onCancelMediaDownload
                )
            }
            PrivacyBlurOverlay(isBlurMedia, showIcon = true)
        }

        if (currentPost != null) {
            val isCachedLocally = cachedItemIds.contains(currentPost.id) || downloadedToDeviceIds.contains(currentPost.id)
            val isDownloadingToDevice = downloadingToDeviceIds.contains(currentPost.id)
            val showTopPill = !(showControls && isDownloadingToDevice)

            if (showTopPill) Surface(
                shape = RoundedCornerShape(12.dp),
                color = when {
                    isCachedLocally -> Color(0xFF275A3C).copy(alpha = if (showControls) 0.95f else 0.78f)
                    isDownloadingToDevice -> Accent.copy(alpha = if (showControls) 0.95f else 0.85f)
                    else -> Color.Black.copy(alpha = if (showControls) 0.75f else 0.55f)
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        top = systemBarsPadding.calculateTopPadding() + (if (showControls) 64.dp else 12.dp),
                        end = 12.dp
                    )
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !isDownloadingToDevice) {
                        if (isCachedLocally) pendingRemoveItemId = currentPost.id
                        else onDownloadToDevice(currentPost.id)
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    when {
                        isDownloadingToDevice -> {
                            CircularProgressIndicator(modifier = Modifier.size(10.dp), strokeWidth = 1.5.dp, color = Color.White)
                            Text("Saving...", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                        isCachedLocally -> {
                            Icon(Icons.Default.OfflinePin, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                            Text("On phone", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                        else -> {
                            Icon(Icons.Default.DownloadForOffline, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(12.dp))
                            Text("Not on phone", color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.Normal)
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = systemBarsPadding.calculateTopPadding(),
                        bottom = systemBarsPadding.calculateBottomPadding()
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color(0xFF24282B).copy(alpha = 0.92f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close viewer", tint = Color.White)
                    }
                    Text(
                        text = "${postPagerState.currentPage + 1} of ${items.size}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    currentPost?.let { post ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onToggleBlurMedia, modifier = Modifier.size(44.dp)) {
                                Icon(
                                    imageVector = if (isBlurMedia) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isBlurMedia) "Unblur media" else "Blur media",
                                    tint = if (isBlurMedia) Accent else Color.White
                                )
                            }
                            if (post.isCarousel) {
                                IconButton(onClick = { onOpenVerticalReader(post) }, modifier = Modifier.size(44.dp)) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription = "Read album vertically",
                                        tint = Color.White
                                    )
                                }
                            }
                            val isPostFavorite = favoriteIds.contains(post.id)
                            IconButton(onClick = { onToggleFavorite(post.id) }, modifier = Modifier.size(44.dp)) {
                                Icon(
                                    imageVector = if (isPostFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favorite",
                                    tint = if (isPostFavorite) Color(0xFFE25C6A) else Color.White
                                )
                            }
                            IconButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(post.displayUrl)))
                                    }
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open source", tint = Color.White)
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                ) {
                    currentPost?.let { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF181B1D).copy(alpha = 0.96f))
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            activePlayer?.let { player ->
                                VideoSeekerBar(
                                    exoPlayer = player,
                                    modifier = Modifier.fillMaxWidth(),
                                    isFullscreen = false,
                                    onToggleFullscreen = {
                                        val entry = activeVideoEntry ?: item.resolveMediaList(baseUrl, cacheManager).firstOrNull { it.isVideo }
                                        if (entry != null) {
                                            playerController.isInFullscreen = true
                                            fullscreenVideo = item to entry
                                        }
                                    }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    if (item.username.isNotBlank() && item.username != "pc_upload") {
                                        val author = item.username.trim()
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = Accent.copy(alpha = 0.22f),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    onClose()
                                                    onSelectCreator(author)
                                                }
                                        ) {
                                            Text(
                                                text = if (author.startsWith("@")) author else "@$author",
                                                color = Accent,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(5.dp))
                                    }

                                    Text(
                                        text = item.effectiveTitle,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.text.isNotBlank() && item.text != item.effectiveTitle) {
                                        Text(
                                            text = item.text,
                                            color = Color(0xFFCFD4D7),
                                            fontSize = 12.sp,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else if (item.localError.isNotBlank()) {
                                        Text(
                                            text = "Error: ${item.localError}",
                                            color = Color(0xFFFFB4AB),
                                            fontSize = 11.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                val isDownloadingToDevice = downloadingToDeviceIds.contains(item.id)
                                val isCachedOnDevice = cachedItemIds.contains(item.id) || downloadedToDeviceIds.contains(item.id)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isDownloadingToDevice) {
                                        Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                        }
                                    } else if (isCachedOnDevice) {
                                        Icon(
                                            imageVector = Icons.Default.OfflinePin,
                                            contentDescription = "Saved on phone",
                                            tint = Color(0xFF6FAA7F),
                                            modifier = Modifier.padding(end = 2.dp).size(20.dp)
                                        )
                                        IconButton(
                                            onClick = { pendingRemoveItemId = item.id },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Remove from phone",
                                                tint = Color(0xFFFF9B9B),
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                    } else {
                                        IconButton(
                                            onClick = { onDownloadToDevice(item.id) },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DownloadForOffline,
                                                contentDescription = "Save to phone",
                                                tint = Color.White,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        fullscreenVideo?.let { (fsPost, fsEntry) ->
            val task = downloadTasks["${fsPost.id}_${fsEntry.index}"]
            val fallbackMediaUrl = resolveVideoFallbackUrl(baseUrl, fsPost.id, fsEntry.filename, task)
            FullscreenVideoOverlay(
                videoUrl = fsEntry.url,
                thumbnailUrl = fsEntry.thumbnailUrl.ifBlank { fsPost.resolveThumbnailUrl(baseUrl, cacheManager) },
                previewUrl = if (fsEntry.index == 1) fsPost.resolvePreviewUrl(baseUrl) else "",
                title = fsPost.effectiveTitle,
                authToken = authToken,
                playerController = playerController,
                isLocal = fsEntry.isLocal,
                fileSize = fsEntry.size,
                downloadTask = task,
                fallbackUrl = fallbackMediaUrl,
                initialAspectRatio = activeVideoAspectRatio,
                onStartDownload = { onStartMediaDownload(fsPost.id, fsEntry.index) },
                onCancelDownload = { onCancelMediaDownload(fsPost.id, fsEntry.index) },
                onExit = {
                    playerController.isInFullscreen = false
                    fullscreenVideo = null
                }
            )
        }

        pendingRemoveItemId?.let { targetId ->
            val sizeLabel = remember(targetId) {
                com.bookmedia.gallery.model.formatBytes(cacheManager.getItemCacheSizeBytes(targetId))
            }
            RemoveFromPhoneDialog(
                sizeLabel = sizeLabel,
                onConfirm = {
                    pendingRemoveItemId = null
                    onRemoveFromPhone(targetId)
                },
                onDismiss = { pendingRemoveItemId = null }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PostMediaViewer(
    post: ArchiveItem,
    baseUrl: String,
    cacheManager: MediaCacheManager,
    cacheVersion: Int = 0,
    isActivePost: Boolean,
    authToken: String = "",
    playerController: SharedPlayerController,
    onTap: () -> Unit = {},
    onZoomChanged: (Boolean) -> Unit = {},
    onActivePlayerChanged: (ExoPlayer?) -> Unit = {},
    onActiveEntryChanged: (CarouselMediaEntry?) -> Unit = {},
    onActiveVideoAspectRatio: (Float) -> Unit = {},
    downloadTasks: Map<String, DownloadTaskInfo> = emptyMap(),
    onStartDownload: (Long, Int) -> Unit = { _, _ -> },
    onCancelDownload: (Long, Int) -> Unit = { _, _ -> }
) {
    val mediaEntries = remember(post, baseUrl, cacheManager, cacheVersion) { post.resolveMediaList(baseUrl, cacheManager) }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    if (mediaEntries.size <= 1) {
        val entry = mediaEntries.firstOrNull() ?: CarouselMediaEntry(1, "", false, "")
        if (entry.isVideo || post.isVideo) {
            val task = downloadTasks["${post.id}_${entry.index}"]
            val fallbackMediaUrl = resolveVideoFallbackUrl(baseUrl, post.id, entry.filename, task)
            Box(modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onTap = { onTap() }) }) {
                VideoPlayerPage(
                    videoUrl = if (entry.isVideo) entry.url else "",
                    thumbnailUrl = entry.thumbnailUrl.ifBlank { post.resolveThumbnailUrl(baseUrl, cacheManager) },
                    previewUrl = if (entry.index == 1) post.resolvePreviewUrl(baseUrl) else "",
                    isActive = isActivePost,
                    authToken = authToken,
                    playerController = playerController,
                    onPlayerReady = { player ->
                        onActivePlayerChanged(player)
                        if (player != null) onActiveEntryChanged(entry)
                    },
                    onVideoAspectRatio = onActiveVideoAspectRatio,
                    isLocal = entry.isLocal,
                    fileSize = entry.size,
                    downloadTask = task,
                    fallbackUrl = fallbackMediaUrl,
                    bottomPadding = navBottom + 24.dp,
                    onStartDownload = { onStartDownload(post.id, entry.index) },
                    onCancelDownload = { onCancelDownload(post.id, entry.index) }
                )
            }
        } else {
            DisposableEffect(Unit) {
                onActivePlayerChanged(null)
                onDispose { }
            }
            PhotoViewerPage(
                imageUrl = entry.url,
                thumbnailUrl = entry.thumbnailUrl.ifBlank { post.resolveThumbnailUrl(baseUrl, cacheManager) },
                onTap = onTap,
                onZoomChanged = onZoomChanged
            )
        }
    } else {
        val innerPagerState = rememberPagerState(initialPage = 0, pageCount = { mediaEntries.size })
        val isInnerSettled = !innerPagerState.isScrollInProgress
        var isInnerPhotoZoomed by remember { mutableStateOf(false) }

        LaunchedEffect(innerPagerState.currentPage) {
            isInnerPhotoZoomed = false
            onZoomChanged(false)
        }

        Box(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = innerPagerState,
                userScrollEnabled = !isInnerPhotoZoomed,
                beyondViewportPageCount = 0,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val entry = mediaEntries[page]
                val isEntryActive = isActivePost && innerPagerState.currentPage == page && isInnerSettled

                if (entry.isVideo) {
                    val task = downloadTasks["${post.id}_${entry.index}"]
                    val fallbackMediaUrl = resolveVideoFallbackUrl(baseUrl, post.id, entry.filename, task)
                    Box(modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onTap = { onTap() }) }) {
                        VideoPlayerPage(
                            videoUrl = entry.url,
                            thumbnailUrl = entry.thumbnailUrl.ifBlank { post.resolveThumbnailUrl(baseUrl, cacheManager) },
                            previewUrl = if (entry.index == 1) post.resolvePreviewUrl(baseUrl) else "",
                            isActive = isEntryActive,
                            authToken = authToken,
                            playerController = playerController,
                            onPlayerReady = { player ->
                                if (isEntryActive) {
                                    onActivePlayerChanged(player)
                                    if (player != null) onActiveEntryChanged(entry)
                                }
                            },
                            onVideoAspectRatio = { ratio ->
                                if (isEntryActive) onActiveVideoAspectRatio(ratio)
                            },
                            isLocal = entry.isLocal,
                            fileSize = entry.size,
                            downloadTask = task,
                            fallbackUrl = fallbackMediaUrl,
                            bottomPadding = navBottom + 56.dp,
                            onStartDownload = { onStartDownload(post.id, entry.index) },
                            onCancelDownload = { onCancelDownload(post.id, entry.index) }
                        )
                    }
                } else {
                    if (isEntryActive) {
                        DisposableEffect(Unit) {
                            onActivePlayerChanged(null)
                            onDispose { }
                        }
                    }
                    PhotoViewerPage(
                        imageUrl = entry.url,
                        thumbnailUrl = entry.thumbnailUrl.ifBlank { post.resolveThumbnailUrl(baseUrl, cacheManager) },
                        onTap = onTap,
                        onZoomChanged = { zoomed ->
                            if (innerPagerState.currentPage == page) {
                                isInnerPhotoZoomed = zoomed
                                onZoomChanged(zoomed)
                            }
                        }
                    )
                }
            }

            val total = mediaEntries.size
            val current = innerPagerState.currentPage

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = navBottom + 16.dp)
                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (total <= 7) {
                    repeat(total) { index ->
                        val isCurr = current == index
                        Box(
                            modifier = Modifier
                                .size(if (isCurr) 7.dp else 4.5.dp)
                                .background(
                                    color = if (isCurr) Color.White else Color.White.copy(alpha = 0.35f),
                                    shape = CircleShape
                                )
                        )
                    }
                } else {
                    val windowSize = 5
                    val startDot = (current - windowSize / 2).coerceIn(0, total - windowSize)
                    val endDot = startDot + windowSize - 1
                    for (idx in startDot..endDot) {
                        val isCurr = current == idx
                        val isEdge = (idx == startDot && startDot > 0) || (idx == endDot && endDot < total - 1)
                        val dotSize = when {
                            isCurr -> 7.dp
                            isEdge -> 3.dp
                            else -> 4.5.dp
                        }
                        val dotAlpha = when {
                            isCurr -> 1.0f
                            isEdge -> 0.25f
                            else -> 0.45f
                        }
                        Box(
                            modifier = Modifier
                                .size(dotSize)
                                .background(color = Color.White.copy(alpha = dotAlpha), shape = CircleShape)
                        )
                    }
                }

                Text(
                    text = "${current + 1}/$total",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
internal fun PhotoViewerPage(
    imageUrl: String,
    thumbnailUrl: String = "",
    onTap: () -> Unit = {},
    onZoomChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val animatedImageLoader = rememberAnimatedImageLoader()
    val scope = rememberCoroutineScope()
    var isFullLoaded by remember(imageUrl) { mutableStateOf(false) }
    var isFullFailed by remember(imageUrl) { mutableStateOf(false) }

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember(imageUrl) { mutableFloatStateOf(1f) }
    var offset by remember(imageUrl) { mutableStateOf(Offset.Zero) }

    fun clampOffset(rawOffset: Offset, targetScale: Float): Offset {
        if (targetScale <= 1.01f || containerSize == IntSize.Zero) return Offset.Zero
        val maxX = containerSize.width * (targetScale - 1f) / 2f
        val maxY = containerSize.height * (targetScale - 1f) / 2f
        return Offset(
            x = rawOffset.x.coerceIn(-maxX, maxX),
            y = rawOffset.y.coerceIn(-maxY, maxY)
        )
    }

    LaunchedEffect(scale) {
        onZoomChanged(scale > 1.01f)
    }
    DisposableEffect(imageUrl) {
        onDispose { onZoomChanged(false) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(imageUrl) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tapOffset ->
                        scope.launch {
                            if (scale > 1.05f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                val targetScale = 2.5f
                                val dx = tapOffset.x - containerSize.width / 2f
                                val dy = tapOffset.y - containerSize.height / 2f
                                scale = targetScale
                                offset = clampOffset(
                                    Offset(dx * (1f - targetScale), dy * (1f - targetScale)),
                                    targetScale
                                )
                            }
                        }
                    }
                )
            }
            .pointerInput(imageUrl) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        val shouldHandle = pointerCount >= 2 || scale > 1.01f
                        if (shouldHandle) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
                            scale = nextScale
                            offset = if (nextScale > 1.01f) {
                                clampOffset(offset + panChange, nextScale)
                            } else {
                                Offset.Zero
                            }
                            if (pointerCount >= 2 || nextScale > 1.01f) {
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val mediaModifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            }

        if (thumbnailUrl.isNotBlank() && !isFullLoaded) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(thumbnailUrl).crossfade(false).build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = mediaModifier
            )
        }

        AsyncImage(
            model = ImageRequest.Builder(context).data(imageUrl).crossfade(250).build(),
            imageLoader = animatedImageLoader,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = mediaModifier,
            onSuccess = {
                isFullLoaded = true
                isFullFailed = false
            },
            onError = {
                isFullFailed = true
            }
        )

        if (!isFullLoaded && !isFullFailed) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 80.dp, end = 20.dp)
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CircularProgressIndicator(
                        color = Color.White.copy(alpha = 0.85f),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(13.dp)
                    )
                    Text("HD", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (isFullFailed) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .padding(16.dp)
            ) {
                Icon(Icons.Default.BrokenImage, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(36.dp))
                Spacer(modifier = Modifier.height(8.dp))
                Text("Failed to load full photo", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
            }
        }
    }
}
