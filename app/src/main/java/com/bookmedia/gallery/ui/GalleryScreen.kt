package com.bookmedia.gallery.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed as lazyListItemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.imageLoader
import coil.request.ImageRequest
import com.bookmedia.gallery.BuildConfig
import com.bookmedia.gallery.data.DownloadTaskInfo
import com.bookmedia.gallery.data.MediaCacheManager
import com.bookmedia.gallery.model.formatBytes
import com.bookmedia.gallery.model.AppVersionInfo
import com.bookmedia.gallery.model.ArchiveItem
import com.bookmedia.gallery.model.CarouselMediaEntry
import com.bookmedia.gallery.model.CreatorGroup
import com.bookmedia.gallery.model.CreatorSortOption
import com.bookmedia.gallery.model.MediaFilter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private fun Modifier.privacyBlur(enabled: Boolean): Modifier =
    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) this.blur(26.dp) else this

@Composable
private fun PrivacyBlurOverlay(enabled: Boolean, showIcon: Boolean = false) {
    if (!enabled) return
    val veilAlpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.22f else 0.94f
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1E1715).copy(alpha = veilAlpha)),
        contentAlignment = Alignment.Center
    ) {
        if (showIcon || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            Icon(
                imageVector = Icons.Default.VisibilityOff,
                contentDescription = "Media blurred",
                tint = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun UpdateBanner(
    updateState: UpdateState,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    when (updateState) {
        is UpdateState.Available -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = SurfaceElevated,
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Accent.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = "Update Available",
                            tint = Accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Update available · v${updateState.version.versionName}",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (updateState.version.changelog.isNotBlank()) {
                            Text(
                                text = updateState.version.changelog,
                                fontSize = 11.sp,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Accent,
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onUpdate)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Text(
                                text = "Update",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
        is UpdateState.Downloading -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = SurfaceElevated,
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Downloading update...",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "${(updateState.progress * 100).toInt()}%",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = Accent
                        )
                    }
                    LinearProgressIndicator(
                        progress = { updateState.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = Accent,
                        trackColor = BorderSubtle
                    )
                }
            }
        }
        is UpdateState.ReadyToInstall -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = SurfaceElevated,
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2F6B45).copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Update ready to install",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF2F6B45),
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF2F6B45),
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onUpdate)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = "Install",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
        is UpdateState.Error -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFFDF2F2),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEBC8C8))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = updateState.message,
                        fontSize = 12.sp,
                        color = Color(0xFF9E2A2B),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss",
                            tint = Color(0xFF9E2A2B),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
        else -> {}
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(viewModel: GalleryViewModel) {
    val state by viewModel.uiState.collectAsState()
    val downloadTasks by viewModel.downloadTasks.collectAsState()
    val downloadingToDeviceIds by viewModel.downloadingToDeviceIds.collectAsState()
    val downloadedToDeviceIds by viewModel.downloadedToDeviceIds.collectAsState()
    val failedSharedLinks by viewModel.failedSharedLinks.collectAsState()
    val isRetryingFailedLinks by viewModel.isRetryingFailedLinks.collectAsState()
    var selectedSection by remember { mutableStateOf(MainGallerySection.MEDIA) }
    var selectedCreator by remember { mutableStateOf<String?>(null) }
    var creatorSearchQuery by remember { mutableStateOf("") }
    var albumSearchQuery by remember { mutableStateOf("") }
    var showCreatorSearch by remember { mutableStateOf(false) }
    var showAlbumSearch by remember { mutableStateOf(false) }
    var albumSortOption by remember { mutableStateOf(AlbumSortOption.NEWEST) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showPendingLinksDialog by remember { mutableStateOf(false) }
    var showBrowseOptions by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var activeVerticalReaderId by remember { mutableStateOf<Long?>(null) }
    val activeVerticalReaderItem = remember(activeVerticalReaderId, state.items) {
        activeVerticalReaderId?.let { id -> state.items.firstOrNull { it.id == id } }
    }
    val openVerticalReader: (ArchiveItem) -> Unit = { item ->
        activeVerticalReaderId = item.id
        viewModel.ensureArchiveDetails(item.id)
    }
    val statusBarPadding = WindowInsets.statusBars.asPaddingValues()

    val context = LocalContext.current

    BackHandler(enabled = activeVerticalReaderItem != null || state.activeViewerIndex != null || showPendingLinksDialog || showSettingsDialog || showBrowseOptions || showSearch || showCreatorSearch || showAlbumSearch || selectedCreator != null || selectedSection != MainGallerySection.MEDIA) {
        if (activeVerticalReaderItem != null) {
            activeVerticalReaderId = null
        } else if (state.activeViewerIndex != null) {
            viewModel.closeViewer()
        } else if (showPendingLinksDialog) {
            showPendingLinksDialog = false
        } else if (showSettingsDialog) {
            showSettingsDialog = false
        } else if (showBrowseOptions) {
            showBrowseOptions = false
        } else if (showSearch) {
            showSearch = false
        } else if (showAlbumSearch) {
            showAlbumSearch = false
        } else if (showCreatorSearch) {
            showCreatorSearch = false
        } else if (selectedCreator != null) {
            selectedCreator = null
        } else if (selectedSection != MainGallerySection.MEDIA) {
            selectedSection = MainGallerySection.MEDIA
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .padding(top = statusBarPadding.calculateTopPadding())
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            when (selectedSection) {
                MainGallerySection.MEDIA -> {
                    GalleryMediaTopBar(
                        onSelectSection = { selectedSection = it },
                        isLocalOnly = state.isLocalOnly,
                        onToggleLocal = viewModel::toggleLocalOnly,
                        isFavoritesOnly = state.selectedMediaFilter == MediaFilter.FAVORITES,
                        onToggleFavoritesOnly = viewModel::toggleFavoritesOnly,
                        isBlurMedia = state.isBlurMedia,
                        onToggleBlurMedia = viewModel::toggleBlurMedia,
                        sortOrder = state.sortOrder,
                        onToggleSort = viewModel::toggleSortOrder,
                        hasActiveFilter = state.selectedMediaFilter != MediaFilter.ALL || state.selectedPlatform != null || state.isLocalOnly,
                        activeProfile = state.activeProfile,
                        pendingLinksCount = failedSharedLinks.size,
                        onOpenSearch = { showSearch = !showSearch },
                        onOpenBrowseOptions = { showBrowseOptions = true },
                        onOpenSettings = { showSettingsDialog = true }
                    )

                    UpdateBanner(
                        updateState = state.updateState,
                        onUpdate = { viewModel.downloadAndInstallUpdate(context) },
                        onDismiss = viewModel::dismissUpdateBanner
                    )
                    if (state.isOfflineMode) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(4.dp),
                            color = SurfaceElevated,
                            border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Offline mode — showing cached data",
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Retry",
                                    fontSize = 12.sp,
                                    color = Accent,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable { viewModel.loadArchives() }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (showSearch) {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = viewModel::setSearchQuery,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            placeholder = { Text("Search author or URL", fontSize = 13.sp, color = TextSecondary) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                            trailingIcon = {
                                IconButton(onClick = {
                                    viewModel.setSearchQuery("")
                                    showSearch = false
                                }) {
                                    Icon(Icons.Default.Close, contentDescription = "Close search", tint = TextPrimary)
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = SurfaceLight,
                                unfocusedContainerColor = SurfaceLight,
                                focusedBorderColor = BorderSubtle,
                                unfocusedBorderColor = BorderSubtle,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            )
                        )
                    }

                    // High Performance Pull-to-Refresh Grid
                    val pullRefreshState = rememberPullToRefreshState()
                    PullToRefreshBox(
                        isRefreshing = state.isLoading && state.items.isNotEmpty(),
                        onRefresh = viewModel::loadArchives,
                        state = pullRefreshState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            when {
                                state.isLoading && state.items.isEmpty() -> {
                                    CircularProgressIndicator(
                                        modifier = Modifier.align(Alignment.Center),
                                        color = Accent
                                    )
                                }
                                state.errorMessage != null && state.items.isEmpty() -> {
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .padding(32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "Unable to connect",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = state.errorMessage ?: "",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        TextButton(onClick = viewModel::loadArchives) {
                                            Text("Retry Connection", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                                state.filteredItems.isEmpty() -> {
                                    Text(
                                        text = if (state.isLocalOnly) "No server-stored media found" else "No matching media found",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        modifier = Modifier.align(Alignment.Center)
                                    )
                                }
                                else -> {
                                    MediaGrid(
                                        items = state.filteredItems,
                                        baseUrl = state.serverUrl,
                                        gridAspect = state.gridAspect,
                                        cacheManager = viewModel.mediaCacheManager,
                                        isBlurMedia = state.isBlurMedia,
                                        favoriteIds = state.favoriteIds,
                                        onItemClick = { index -> viewModel.openViewer(index) },
                                        onOpenVerticalReader = openVerticalReader
                                    )
                                }
                            }

                            if (state.isLoading && state.items.isNotEmpty()) {
                                Surface(
                                    modifier = Modifier.align(Alignment.Center),
                                    shape = CircleShape,
                                    color = SurfaceLight.copy(alpha = 0.95f),
                                    shadowElevation = 8.dp
                                ) {
                                    Box(modifier = Modifier.padding(14.dp)) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(28.dp),
                                            strokeWidth = 2.5.dp,
                                            color = Accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                MainGallerySection.CREATORS -> {
                    UpdateBanner(
                        updateState = state.updateState,
                        onUpdate = { viewModel.downloadAndInstallUpdate(context) },
                        onDismiss = viewModel::dismissUpdateBanner
                    )
                    if (state.isOfflineMode) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(4.dp),
                            color = SurfaceElevated,
                            border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Offline mode — showing cached data",
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Retry",
                                    fontSize = 12.sp,
                                    color = Accent,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable { viewModel.loadArchives() }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    val sortedCreatorGroups = state.creatorGroups

                    if (selectedCreator == null) {
                        CreatorsTopBar(
                            totalCreators = sortedCreatorGroups.size,
                            onSelectSection = { selectedSection = it },
                            currentSort = state.creatorSortOption,
                            onSortSelected = { viewModel.setCreatorSortOption(it) },
                            onToggleSearch = { showCreatorSearch = !showCreatorSearch },
                            activeProfile = state.activeProfile,
                            pendingLinksCount = failedSharedLinks.size,
                            onOpenSettings = { showSettingsDialog = true }
                        )

                        if (showCreatorSearch) {
                            OutlinedTextField(
                                value = creatorSearchQuery,
                                onValueChange = { creatorSearchQuery = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                placeholder = { Text("Search creator name...", fontSize = 13.sp, color = TextSecondary) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp)) },
                                trailingIcon = {
                                    IconButton(onClick = {
                                        creatorSearchQuery = ""
                                        showCreatorSearch = false
                                    }) {
                                        Icon(Icons.Default.Close, contentDescription = "Close search", tint = TextPrimary, modifier = Modifier.size(18.dp))
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(8.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = SurfaceLight,
                                    unfocusedContainerColor = SurfaceLight,
                                    focusedBorderColor = BorderSubtle,
                                    unfocusedBorderColor = BorderSubtle,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                )
                            )
                        }

                        val filteredCreators = remember(sortedCreatorGroups, creatorSearchQuery) {
                            if (creatorSearchQuery.isBlank()) sortedCreatorGroups
                            else sortedCreatorGroups.filter { it.name.contains(creatorSearchQuery, ignoreCase = true) }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            CreatorsListScreen(
                                creators = filteredCreators,
                                isBlurMedia = state.isBlurMedia,
                                onSelectCreator = { selectedCreator = it }
                            )
                        }
                    } else {
                        val currentCreatorGroup = sortedCreatorGroups.find { it.name.equals(selectedCreator, ignoreCase = true) }
                        val rawCreatorAlbums = currentCreatorGroup?.albums ?: emptyList()

                        CreatorAlbumsTopBar(
                            creatorName = selectedCreator ?: "",
                            albumCount = rawCreatorAlbums.size,
                            currentSort = albumSortOption,
                            onSortSelected = { albumSortOption = it },
                            onToggleSearch = { showAlbumSearch = !showAlbumSearch },
                            onBack = { selectedCreator = null }
                        )

                        if (showAlbumSearch) {
                            OutlinedTextField(
                                value = albumSearchQuery,
                                onValueChange = { albumSearchQuery = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                placeholder = { Text("Filter albums...", fontSize = 12.sp, color = TextSecondary) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp)) },
                                trailingIcon = {
                                    IconButton(onClick = {
                                        albumSearchQuery = ""
                                        showAlbumSearch = false
                                    }) {
                                        Icon(Icons.Default.Close, contentDescription = "Close search", tint = TextPrimary, modifier = Modifier.size(18.dp))
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(8.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = SurfaceLight,
                                    unfocusedContainerColor = SurfaceLight,
                                    focusedBorderColor = BorderSubtle,
                                    unfocusedBorderColor = BorderSubtle,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                )
                            )
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            CreatorAlbumsScreen(
                                albums = rawCreatorAlbums,
                                searchQuery = albumSearchQuery,
                                sortOption = albumSortOption,
                                baseUrl = state.serverUrl,
                                cacheManager = viewModel.mediaCacheManager,
                                isBlurMedia = state.isBlurMedia,
                                favoriteIds = state.favoriteIds,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onOpenAlbum = openVerticalReader
                            )
                        }
                    }
                }
            }
        }

        // Fullscreen Swipe Viewer Overlay
        state.activeViewerIndex?.let { initialIndex ->
            MediaViewerOverlay(
                items = state.filteredItems,
                initialIndex = initialIndex,
                baseUrl = state.serverUrl,
                cacheManager = viewModel.mediaCacheManager,
                isBlurMedia = state.isBlurMedia,
                onToggleBlurMedia = viewModel::toggleBlurMedia,
                favoriteIds = state.favoriteIds,
                onToggleFavorite = viewModel::toggleFavorite,
                onRequestLocalDownload = viewModel::requestLocalDownload,
                onDeleteLocalMedia = viewModel::deleteLocalMedia,
                onOpenVerticalReader = openVerticalReader,
                onSelectCreator = { creator ->
                    selectedSection = MainGallerySection.CREATORS
                    selectedCreator = creator
                },
                downloadTasks = downloadTasks,
                downloadingToDeviceIds = downloadingToDeviceIds,
                downloadedToDeviceIds = downloadedToDeviceIds,
                onDownloadToDevice = { rowId ->
                    viewModel.downloadToDevice(rowId) { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
                onStartMediaDownload = viewModel::startMediaDownload,
                onCancelMediaDownload = viewModel::cancelMediaDownload,
                onEnsureDetails = viewModel::ensureArchiveDetails,
                authToken = state.activeProfile?.token ?: viewModel.getAuthToken(),
                onClose = viewModel::closeViewer
            )
        }

        // Fullscreen Vertical Album Reader (Manhwa mode)
        activeVerticalReaderItem?.let { readerItem ->
            VerticalAlbumReaderScreen(
                item = readerItem,
                baseUrl = state.serverUrl,
                cacheManager = viewModel.mediaCacheManager,
                isBlurMedia = state.isBlurMedia,
                onToggleBlurMedia = viewModel::toggleBlurMedia,
                isFavorite = state.favoriteIds.contains(readerItem.id),
                onToggleFavorite = { viewModel.toggleFavorite(readerItem.id) },
                downloadTasks = downloadTasks,
                isDownloadingToDevice = downloadingToDeviceIds.contains(readerItem.id),
                isDownloadedToDevice = downloadedToDeviceIds.contains(readerItem.id),
                onDownloadToDevice = {
                    viewModel.downloadToDevice(readerItem.id) { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
                onStartMediaDownload = viewModel::startMediaDownload,
                onCancelMediaDownload = viewModel::cancelMediaDownload,
                authToken = state.activeProfile?.token ?: viewModel.getAuthToken(),
                onBack = { activeVerticalReaderId = null }
            )
        }

        if (showSettingsDialog) {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            ServerProfilesScreen(
                profiles = state.profiles,
                activeProfile = state.activeProfile,
                autoCacheFavorites = state.autoCacheFavorites,
                cacheSizeMb = state.cacheSizeMb,
                updateCacheSizeMb = state.updateCacheSizeMb,
                updateState = state.updateState,
                pendingLinksCount = failedSharedLinks.size,
                onOpenPendingLinks = { showPendingLinksDialog = true },
                onToggleAutoCache = viewModel::toggleAutoCacheFavorites,
                onClearCache = {
                    viewModel.clearMediaCache()
                    Toast.makeText(ctx, "Media cache cleared", Toast.LENGTH_SHORT).show()
                },
                onClearUpdateCache = {
                    viewModel.clearUpdateCache()
                    Toast.makeText(ctx, "Update cache cleared", Toast.LENGTH_SHORT).show()
                },
                onCheckForUpdates = { viewModel.checkForUpdates(silent = false) },
                onSelectProfile = {
                    viewModel.switchProfile(it.id)
                    showSettingsDialog = false
                },
                onAddOrUpdateProfile = { name, url, token, id ->
                    viewModel.addOrUpdateProfile(name, url, token, id)
                },
                onDeleteProfile = {
                    viewModel.deleteProfile(it.id)
                },
                onSignInWithPassport = { profile ->
                    val base = profile.url.trim().trimEnd('/')
                    val loginUri = Uri.parse("$base/api/auth/login?appRedirect=archie%3A%2F%2Fauth%2Fcallback")
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, loginUri))
                },
                onSignOut = {
                    viewModel.signOutActiveProfile()
                },
                onDismiss = { showSettingsDialog = false }
            )
        }

        if (showPendingLinksDialog) {
            PendingSharedLinksScreen(
                links = failedSharedLinks,
                isRetrying = isRetryingFailedLinks,
                onRetryLink = { id ->
                    viewModel.retryFailedSharedLink(id) { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
                onRetryAll = {
                    viewModel.retryAllFailedSharedLinks(silent = false) { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
                onDeleteLink = { id ->
                    viewModel.deleteFailedSharedLink(id)
                },
                onClearAll = {
                    viewModel.clearAllFailedSharedLinks()
                    Toast.makeText(context, "Pending links cleared", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { showPendingLinksDialog = false }
            )
        }

        if (showBrowseOptions) {
            BrowseOptionsSheet(
                activeProfile = state.activeProfile,
                selectedMediaFilter = state.selectedMediaFilter,
                availablePlatforms = state.availablePlatforms,
                selectedPlatform = state.selectedPlatform,
                isLocalOnly = state.isLocalOnly,
                sortOrder = state.sortOrder,
                gridAspect = state.gridAspect,
                onApply = { filter, platform, localOnly, order, aspect ->
                    viewModel.setMediaFilter(filter)
                    viewModel.setPlatform(platform)
                    viewModel.setLocalOnly(localOnly)
                    viewModel.setSortOrder(order)
                    viewModel.setGridAspect(aspect)
                },
                onOpenSettings = {
                    showBrowseOptions = false
                    showSettingsDialog = true
                },
                onDismiss = { showBrowseOptions = false }
            )
        }
    }
}

@Composable
fun SettingsEntryButton(
    activeProfile: com.bookmedia.gallery.data.ServerProfile?,
    pendingLinksCount: Int,
    onClick: () -> Unit
) {
    val isSignedIn = activeProfile != null && activeProfile.token.isNotBlank()
    val displayName = activeProfile?.userName?.ifBlank {
        activeProfile.userEmail.substringBefore("@")
    }.orEmpty().ifBlank { if (isSignedIn) "Account" else "Archie" }

    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isSignedIn && activeProfile != null) {
            AccountAvatar(
                pictureUrl = activeProfile.userPicture,
                displayName = displayName,
                isSignedIn = true,
                size = 28.dp
            )
        } else {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Account & Settings",
                tint = TextPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
        if (pendingLinksCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 4.dp)
                    .size(8.dp)
                    .background(Accent, CircleShape)
            )
        }
    }
}

@Composable
fun GalleryMediaTopBar(
    onSelectSection: (MainGallerySection) -> Unit,
    isLocalOnly: Boolean,
    onToggleLocal: () -> Unit,
    isFavoritesOnly: Boolean,
    onToggleFavoritesOnly: () -> Unit,
    isBlurMedia: Boolean = false,
    onToggleBlurMedia: () -> Unit = {},
    sortOrder: SortOrder,
    onToggleSort: () -> Unit,
    hasActiveFilter: Boolean = false,
    activeProfile: com.bookmedia.gallery.data.ServerProfile? = null,
    pendingLinksCount: Int = 0,
    onOpenSearch: () -> Unit,
    onOpenBrowseOptions: () -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(BackgroundLight)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Pill Switcher Tabs: Media | Creators
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(SurfaceElevated)
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Accent,
                modifier = Modifier.clip(RoundedCornerShape(16.dp))
            ) {
                Text(
                    text = "Media",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelectSection(MainGallerySection.CREATORS) }
            ) {
                Text(
                    text = "Creators",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(1.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onToggleBlurMedia,
                modifier = Modifier
                    .size(36.dp)
                    .background(if (isBlurMedia) Color(0xFFF3E2E2) else Color.Transparent, RoundedCornerShape(8.dp))
            ) {
                Icon(
                    imageVector = if (isBlurMedia) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (isBlurMedia) "Unblur media" else "Blur media",
                    tint = if (isBlurMedia) Accent else TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onOpenSearch, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Search, contentDescription = "Search media", tint = TextPrimary, modifier = Modifier.size(19.dp))
            }
            Box(modifier = Modifier.size(36.dp)) {
                IconButton(onClick = onOpenBrowseOptions, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Default.Tune,
                        contentDescription = "Browse options",
                        tint = if (hasActiveFilter) Accent else TextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                if (hasActiveFilter) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 6.dp)
                            .size(7.dp)
                            .background(Accent, CircleShape)
                    )
                }
            }
            IconButton(
                onClick = onToggleFavoritesOnly,
                modifier = Modifier
                    .size(36.dp)
                    .background(if (isFavoritesOnly) Color(0xFFF3E2E2) else Color.Transparent, RoundedCornerShape(8.dp))
            ) {
                Icon(
                    imageVector = if (isFavoritesOnly) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorites",
                    tint = if (isFavoritesOnly) Accent else TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            SettingsEntryButton(
                activeProfile = activeProfile,
                pendingLinksCount = pendingLinksCount,
                onClick = onOpenSettings
            )
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun BrowseOptionsSheet(
    activeProfile: com.bookmedia.gallery.data.ServerProfile? = null,
    selectedMediaFilter: MediaFilter,
    availablePlatforms: List<String>,
    selectedPlatform: String?,
    isLocalOnly: Boolean,
    sortOrder: SortOrder,
    gridAspect: GridAspect,
    onApply: (MediaFilter, String?, Boolean, SortOrder, GridAspect) -> Unit,
    onOpenSettings: () -> Unit = {},
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) }
    var draftMediaFilter by remember(selectedMediaFilter) { mutableStateOf(selectedMediaFilter) }
    var draftPlatform by remember(selectedPlatform) { mutableStateOf(selectedPlatform) }
    var draftLocalOnly by remember(isLocalOnly) { mutableStateOf(isLocalOnly) }
    var draftSortOrder by remember(sortOrder) { mutableStateOf(sortOrder) }
    var draftGridAspect by remember(gridAspect) { mutableStateOf(gridAspect) }
    val navigationBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val hasActiveFilter = draftMediaFilter != MediaFilter.ALL || draftPlatform != null || draftLocalOnly
    val hasModifiedState = hasActiveFilter || draftSortOrder != SortOrder.NEWEST || draftGridAspect != GridAspect.SQUARE

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF2A201C).copy(alpha = 0.55f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BackgroundLight, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp + navigationBarPadding)
                .clickable(enabled = false) {},
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Drag handle
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .background(BorderSubtle.copy(alpha = 0.8f), CircleShape)
                )
            }

            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Browse",
                    fontSize = 21.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (hasModifiedState) {
                        TextButton(
                            onClick = {
                                draftMediaFilter = MediaFilter.ALL
                                draftPlatform = null
                                draftLocalOnly = false
                                draftSortOrder = SortOrder.NEWEST
                                draftGridAspect = GridAspect.SQUARE
                            }
                        ) {
                            Text(
                                text = "Reset",
                                color = Accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close options", tint = TextPrimary)
                    }
                }
            }

            // 2-Tab Switcher: Filter | View
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SurfaceElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val filterLabel = if (hasActiveFilter) "Filter •" else "Filter"
                    val viewLabel = "View (${draftSortOrder.label} · ${draftGridAspect.label})"
                    listOf(filterLabel, viewLabel).forEachIndexed { index, title ->
                        val isSelected = selectedTab == index
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) SurfaceLight else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedTab = index }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = title,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) Accent else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (selectedTab == 0) {
                    // MEDIA TYPE
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "MEDIA TYPE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary,
                            letterSpacing = 0.8.sp
                        )
                        androidx.compose.foundation.layout.FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MediaFilter.entries.forEach { filter ->
                                val selected = filter == draftMediaFilter
                                val icon = when (filter) {
                                    MediaFilter.ALL -> Icons.Default.Collections
                                    MediaFilter.PHOTOS -> Icons.Default.Image
                                    MediaFilter.VIDEOS -> Icons.Default.Videocam
                                    MediaFilter.FAVORITES -> Icons.Default.Favorite
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) Accent.copy(alpha = 0.12f) else SurfaceLight,
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (selected) Accent else BorderSubtle
                                    ),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { draftMediaFilter = filter }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (selected) Accent else TextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = filter.label,
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) Accent else TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // PLATFORM
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "PLATFORM",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary,
                            letterSpacing = 0.8.sp
                        )
                        androidx.compose.foundation.layout.FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val allSelected = draftPlatform == null
                            Surface(
                                shape = RoundedCornerShape(100.dp),
                                color = if (allSelected) Accent.copy(alpha = 0.12f) else SurfaceLight,
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (allSelected) Accent else BorderSubtle
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .clickable { draftPlatform = null }
                            ) {
                                Text(
                                    text = "All Platforms",
                                    fontSize = 12.sp,
                                    fontWeight = if (allSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (allSelected) Accent else TextPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                            availablePlatforms.forEach { platform ->
                                val selected = draftPlatform.equals(platform, ignoreCase = true)
                                Surface(
                                    shape = RoundedCornerShape(100.dp),
                                    color = if (selected) Accent.copy(alpha = 0.12f) else SurfaceLight,
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (selected) Accent else BorderSubtle
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .clickable { draftPlatform = if (selected) null else platform }
                                ) {
                                    Text(
                                        text = platform.uppercase(),
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) Accent else TextPrimary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    // STORAGE FILTER
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceElevated,
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { draftLocalOnly = !draftLocalOnly }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Saved on server only",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Hide items that haven't finished downloading",
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = draftLocalOnly,
                                onCheckedChange = { draftLocalOnly = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Color(0xFF2F6B45),
                                    uncheckedThumbColor = SurfaceLight,
                                    uncheckedTrackColor = BorderSubtle,
                                    uncheckedBorderColor = Color.Transparent
                                )
                            )
                        }
                    }
                } else {
                    // VIEW TAB: SORT ORDER
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "SORT ORDER",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary,
                            letterSpacing = 0.8.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SortOrder.entries.forEach { order ->
                                val selected = order == draftSortOrder
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) Accent.copy(alpha = 0.12f) else SurfaceLight,
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (selected) Accent else BorderSubtle
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { draftSortOrder = order }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = order.label,
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) Accent else TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // VIEW TAB: GRID ASPECT
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "GRID ASPECT",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary,
                            letterSpacing = 0.8.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GridAspect.entries.forEach { aspect ->
                                val selected = aspect == draftGridAspect
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) Accent.copy(alpha = 0.12f) else SurfaceLight,
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (selected) Accent else BorderSubtle
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { draftGridAspect = aspect }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "Grid ${aspect.label}",
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) Accent else TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        onApply(draftMediaFilter, draftPlatform, draftLocalOnly, draftSortOrder, draftGridAspect)
                        onDismiss()
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Apply",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(
    containerColor = SurfaceElevated,
    labelColor = TextSecondary,
    selectedContainerColor = Accent,
    selectedLabelColor = Color.White
)

@Composable
fun MediaBreakdownBadge(
    videoCount: Int,
    photoCount: Int,
    fallbackTotal: Int = 0,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = Color(0xFF1E1715).copy(alpha = 0.88f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            var hasElement = false
            if (videoCount > 0) {
                hasElement = true
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = "Videos",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "$videoCount",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (photoCount > 0) {
                hasElement = true
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = "Photos",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "$photoCount",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (!hasElement && fallbackTotal > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Collections,
                        contentDescription = "Media",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "$fallbackTotal",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun MediaGrid(
    items: List<ArchiveItem>,
    baseUrl: String,
    gridAspect: GridAspect,
    cacheManager: MediaCacheManager,
    isBlurMedia: Boolean = false,
    favoriteIds: Set<Long>,
    onItemClick: (Int) -> Unit,
    onOpenVerticalReader: (ArchiveItem) -> Unit = {}
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(0.dp),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
            MediaGridThumbnail(
                item = item,
                baseUrl = baseUrl,
                aspectRatio = gridAspect.ratio,
                cacheManager = cacheManager,
                isBlurMedia = isBlurMedia,
                isFavorite = favoriteIds.contains(item.id),
                onClick = { onItemClick(index) },
                onOpenVerticalReader = onOpenVerticalReader
            )
        }
    }
}

@Composable
fun MediaGridThumbnail(
    item: ArchiveItem,
    baseUrl: String,
    aspectRatio: Float,
    cacheManager: MediaCacheManager,
    isBlurMedia: Boolean = false,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onOpenVerticalReader: (ArchiveItem) -> Unit = {}
) {
    val context = LocalContext.current
    val imageSource = remember(item.id, item.thumbnailUrl, item.localUrl, baseUrl) {
        item.resolveThumbnailUrl(baseUrl, cacheManager)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .background(SurfaceElevated)
            .clickable(onClick = onClick)
    ) {
        var imageFailed by remember(imageSource) { mutableStateOf(imageSource.isBlank()) }

        if (imageSource.isNotBlank() && !imageFailed) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(imageSource)
                    .crossfade(false)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .privacyBlur(isBlurMedia),
                onError = { imageFailed = true }
            )
            PrivacyBlurOverlay(isBlurMedia)
        }

        if (imageFailed) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SurfaceElevated),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (item.isVideo) Icons.Default.Videocam else Icons.Default.BrokenImage,
                    contentDescription = "No Media",
                    tint = TextSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        if (item.downloadingLocal) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(16.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 1.5.dp,
                    color = Accent
                )
            }
        } else if (item.localError.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = "Save failed",
                    tint = Color(0xFFB3263E),
                    modifier = Modifier.size(15.dp)
                )
            }
        } else if (item.isFullyLocal || cacheManager.isItemCached(item.id)) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.DownloadDone,
                    contentDescription = "Saved",
                    tint = Color(0xFF275A3C),
                    modifier = Modifier.size(15.dp)
                )
            }
        } else if (item.isPartiallyLocal) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = Color(0xFF2D2420).copy(alpha = 0.85f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
            ) {
                Text(
                    text = "${item.localCount}/${item.totalMediaCount} server",
                    color = Color(0xFFE2B96D),
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.5.dp)
                )
            }
        }

        if (item.isCarousel || item.totalMediaCount > 1) {
            if (isFavorite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .size(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Favorite",
                        tint = Accent,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            MediaBreakdownBadge(
                videoCount = item.videoCount,
                photoCount = item.photoCount,
                fallbackTotal = item.totalMediaCount,
                modifier = Modifier
                    .align(if (isFavorite) Alignment.BottomStart else Alignment.TopStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onOpenVerticalReader(item) }
            )
        } else {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isFavorite) {
                    Box(
                        modifier = Modifier.size(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = "Favorite",
                            tint = Accent,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color(0xFF1E1715).copy(alpha = 0.88f)
                ) {
                    Icon(
                        imageVector = if (item.isVideo) Icons.Default.Videocam else Icons.Default.Image,
                        contentDescription = if (item.isVideo) "Video" else "Image",
                        tint = Color.White,
                        modifier = Modifier
                            .padding(horizontal = 4.dp, vertical = 3.dp)
                            .size(12.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaViewerOverlay(
    items: List<ArchiveItem>,
    initialIndex: Int,
    baseUrl: String,
    cacheManager: MediaCacheManager,
    isBlurMedia: Boolean = false,
    onToggleBlurMedia: () -> Unit = {},
    favoriteIds: Set<Long>,
    onToggleFavorite: (Long) -> Unit,
    onRequestLocalDownload: (Long) -> Unit,
    onDeleteLocalMedia: (Long) -> Unit,
    onOpenVerticalReader: (ArchiveItem) -> Unit = {},
    onSelectCreator: (String) -> Unit = {},
    downloadTasks: Map<String, DownloadTaskInfo> = emptyMap(),
    downloadingToDeviceIds: Set<Long> = emptySet(),
    downloadedToDeviceIds: Set<Long> = emptySet(),
    onDownloadToDevice: (Long) -> Unit = {},
    onStartMediaDownload: (Long, Int) -> Unit = { _, _ -> },
    onCancelMediaDownload: (Long, Int) -> Unit = { _, _ -> },
    onEnsureDetails: (Long) -> Unit = {},
    authToken: String = "",
    onClose: () -> Unit
) {
    val postPagerState = rememberPagerState(initialPage = initialIndex, pageCount = { items.size })
    var showControls by remember { mutableStateOf(false) }
    var activePlayer by remember { mutableStateOf<ExoPlayer?>(null) }
    val currentPost = items.getOrNull(postPagerState.currentPage)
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
            .background(Color(0xFF2D2420))
            .draggable(
                state = draggableState,
                orientation = Orientation.Vertical,
                onDragStopped = { velocity ->
                    if (abs(offsetY.value) > dismissThreshold || abs(velocity) > 1200f) {
                        onClose()
                    } else {
                        scope.launch {
                            offsetY.animateTo(0f)
                        }
                    }
                }
            )
            .pointerInput(Unit) {
                detectTapGestures(onTap = { showControls = !showControls })
            }
    ) {
        // Post-level HorizontalPager with smooth settle detection
        val isSettled = !postPagerState.isScrollInProgress
        Box(modifier = Modifier.fillMaxSize().privacyBlur(isBlurMedia)) {
            HorizontalPager(
                state = postPagerState,
                beyondViewportPageCount = 0,
                key = { items[it].id },
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val post = items[page]
                val isCurrentPost = postPagerState.currentPage == page
                val canPlay = isCurrentPost && isSettled

                PostMediaViewer(
                    post = post,
                    baseUrl = baseUrl,
                    cacheManager = cacheManager,
                    isActivePost = canPlay,
                    authToken = authToken,
                    onActivePlayerChanged = { player ->
                        if (canPlay) {
                            activePlayer = player
                        }
                    },
                    downloadTasks = downloadTasks,
                    onStartDownload = onStartMediaDownload,
                    onCancelDownload = onCancelMediaDownload
                )
            }
            PrivacyBlurOverlay(isBlurMedia, showIcon = true)
        }

        // Always-visible subtle status indicator at top right (streaming vs server stored vs device cache vs downloading)
        if (currentPost != null) {
            val isCachedLocally = cacheManager.isItemCached(currentPost.id) || downloadedToDeviceIds.contains(currentPost.id)
            val isStoredOnServer = currentPost.isFullyLocal
            val isPartiallyOnServer = currentPost.isPartiallyLocal
            val isDownloadingToDevice = downloadingToDeviceIds.contains(currentPost.id)
            val isDownloading = currentPost.downloadingLocal || isDownloadingToDevice

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = when {
                    isCachedLocally || isStoredOnServer -> Color(0xFF275A3C).copy(alpha = if (showControls) 0.95f else 0.7f)
                    isPartiallyOnServer -> Color(0xFF8A6B2D).copy(alpha = if (showControls) 0.95f else 0.7f)
                    isDownloading -> Accent.copy(alpha = if (showControls) 0.95f else 0.8f)
                    else -> Color.Black.copy(alpha = if (showControls) 0.75f else 0.5f)
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        top = systemBarsPadding.calculateTopPadding() + (if (showControls) 64.dp else 12.dp),
                        end = 12.dp
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    when {
                        isDownloading -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(10.dp),
                                strokeWidth = 1.5.dp,
                                color = Color.White
                            )
                            Text("Downloading", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                        isCachedLocally -> {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                            Text("Device", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                        isStoredOnServer -> {
                            Icon(Icons.Default.DownloadDone, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                            Text("Server", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                        isPartiallyOnServer -> {
                            Icon(Icons.Default.DownloadDone, contentDescription = null, tint = Color(0xFFE2B96D), modifier = Modifier.size(12.dp))
                            Text("${currentPost.localCount}/${currentPost.totalMediaCount}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                        else -> {
                            Icon(Icons.Default.Cloud, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(12.dp))
                            Text("Cloud", color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.Normal)
                        }
                    }
                }
            }
        }

        // Overlay Chrome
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
                        .background(Color(0xFF2D2420).copy(alpha = 0.92f))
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
                            IconButton(
                                onClick = onToggleBlurMedia,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = if (isBlurMedia) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isBlurMedia) "Unblur media" else "Blur media",
                                    tint = if (isBlurMedia) Accent else Color.White
                                )
                            }
                            if (post.isCarousel) {
                                IconButton(
                                    onClick = { onOpenVerticalReader(post) },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription = "Read album vertically",
                                        tint = Color.White
                                    )
                                }
                            }
                            val isPostFavorite = favoriteIds.contains(post.id)
                            IconButton(
                                onClick = { onToggleFavorite(post.id) },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPostFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favorite",
                                    tint = if (isPostFavorite) Color(0xFFE25C6A) else Color.White
                                )
                            }
                            IconButton(
                                onClick = {
                                    val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(post.displayUrl))
                                    context.startActivity(browserIntent)
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = "Open source",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                // Bottom Controls: Video Seeker (on top) + Detail Metadata Bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                ) {
                    currentPost?.let { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF201816).copy(alpha = 0.96f))
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            activePlayer?.let { player ->
                                VideoSeekerBar(
                                    exoPlayer = player,
                                    modifier = Modifier.fillMaxWidth()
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
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = if (author.startsWith("@")) author else "@$author",
                                                    color = Accent,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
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
                                            color = Color(0xFFD8CEC7),
                                            fontSize = 12.sp,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else if (item.localError.isNotBlank()) {
                                        Text(
                                            text = "Save failed: ${item.localError}",
                                            color = Color(0xFFFFB4AB),
                                            fontSize = 11.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                val isDownloadingToDevice = downloadingToDeviceIds.contains(item.id)
                                val isDownloadedToDevice = downloadedToDeviceIds.contains(item.id)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onDownloadToDevice(item.id) },
                                        enabled = !isDownloadingToDevice,
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        if (isDownloadingToDevice) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = TextPrimary
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (isDownloadedToDevice) Icons.Default.DownloadDone else Icons.Default.Download,
                                                contentDescription = "Download to device",
                                                tint = if (isDownloadedToDevice) Color(0xFF6FAA7F) else Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    if (item.hasLocalMedia) {
                                        Box(
                                            modifier = Modifier.size(44.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Default.CloudDone,
                                                contentDescription = "Saved to server",
                                                tint = Color(0xFF6FAA7F),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else {
                                        IconButton(
                                            onClick = { onRequestLocalDownload(item.id) },
                                            enabled = !item.downloadingLocal,
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            if (item.downloadingLocal) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp,
                                                    color = TextPrimary
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.CloudDownload,
                                                    contentDescription = "Save to server",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp)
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
        }
    }
}

/**
 * Handles single or multiple media items within a single post
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PostMediaViewer(
    post: ArchiveItem,
    baseUrl: String,
    cacheManager: MediaCacheManager,
    isActivePost: Boolean,
    authToken: String = "",
    onActivePlayerChanged: (ExoPlayer?) -> Unit = {},
    downloadTasks: Map<String, DownloadTaskInfo> = emptyMap(),
    onStartDownload: (Long, Int) -> Unit = { _, _ -> },
    onCancelDownload: (Long, Int) -> Unit = { _, _ -> }
) {
    val mediaEntries = remember(post, baseUrl, cacheManager) { post.resolveMediaList(baseUrl, cacheManager) }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    if (mediaEntries.size <= 1) {
        val entry = mediaEntries.firstOrNull() ?: CarouselMediaEntry(1, "", false, "")
        if (entry.isVideo || post.isVideo) {
            val taskKey = "${post.id}_${entry.index}"
            val task = downloadTasks[taskKey]
            val resolvedFilename = entry.filename.ifBlank { task?.filename ?: "" }
            val fallbackMediaUrl = if (resolvedFilename.isNotBlank()) "${baseUrl.trimEnd('/')}/media/${post.id}/$resolvedFilename" else ""
            VideoPlayerPage(
                videoUrl = if (entry.isVideo) entry.url else "",
                thumbnailUrl = entry.thumbnailUrl.ifBlank { post.resolveThumbnailUrl(baseUrl, cacheManager) },
                previewUrl = if (entry.index == 1) post.resolvePreviewUrl(baseUrl) else "",
                isActive = isActivePost,
                authToken = authToken,
                onPlayerReady = onActivePlayerChanged,
                isLocal = entry.isLocal,
                fileSize = entry.size,
                downloadTask = task,
                fallbackUrl = fallbackMediaUrl,
                bottomPadding = navBottom + 24.dp,
                onStartDownload = { onStartDownload(post.id, entry.index) },
                onCancelDownload = { onCancelDownload(post.id, entry.index) }
            )
        } else {
            DisposableEffect(Unit) {
                onActivePlayerChanged(null)
                onDispose { }
            }
            PhotoViewerPage(
                imageUrl = entry.url,
                thumbnailUrl = entry.thumbnailUrl.ifBlank { post.resolveThumbnailUrl(baseUrl, cacheManager) }
            )
        }
    } else {
        // In-post Carousel Pager
        val innerPagerState = rememberPagerState(initialPage = 0, pageCount = { mediaEntries.size })
        val isInnerSettled = !innerPagerState.isScrollInProgress

        Box(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = innerPagerState,
                beyondViewportPageCount = 0,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val entry = mediaEntries[page]
                val isEntryActive = isActivePost && innerPagerState.currentPage == page && isInnerSettled

                if (entry.isVideo) {
                    val taskKey = "${post.id}_${entry.index}"
                    val task = downloadTasks[taskKey]
                    val resolvedFilename = entry.filename.ifBlank { task?.filename ?: "" }
                    val fallbackMediaUrl = if (resolvedFilename.isNotBlank()) "${baseUrl.trimEnd('/')}/media/${post.id}/$resolvedFilename" else ""
                    VideoPlayerPage(
                        videoUrl = entry.url,
                        thumbnailUrl = entry.thumbnailUrl.ifBlank { post.resolveThumbnailUrl(baseUrl, cacheManager) },
                        previewUrl = if (entry.index == 1) post.resolvePreviewUrl(baseUrl) else "",
                        isActive = isEntryActive,
                        authToken = authToken,
                        onPlayerReady = { player ->
                            if (isEntryActive) {
                                onActivePlayerChanged(player)
                            }
                        },
                        isLocal = entry.isLocal,
                        fileSize = entry.size,
                        downloadTask = task,
                        fallbackUrl = fallbackMediaUrl,
                        bottomPadding = navBottom + 56.dp,
                        onStartDownload = { onStartDownload(post.id, entry.index) },
                        onCancelDownload = { onCancelDownload(post.id, entry.index) }
                    )
                } else {
                    if (isEntryActive) {
                        DisposableEffect(Unit) {
                            onActivePlayerChanged(null)
                            onDispose { }
                        }
                    }
                    PhotoViewerPage(
                        imageUrl = entry.url,
                        thumbnailUrl = entry.thumbnailUrl.ifBlank { post.resolveThumbnailUrl(baseUrl, cacheManager) }
                    )
                }
            }

            // Adaptive Carousel Indicator with Sliding Window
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
                    // Small set: show all dots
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
                    // Large set: show sliding window of 5 dots
                    val windowSize = 5
                    val half = windowSize / 2
                    val startDot = (current - half).coerceIn(0, total - windowSize)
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
                                .background(
                                    color = Color.White.copy(alpha = dotAlpha),
                                    shape = CircleShape
                                )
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
private fun rememberAnimatedImageLoader(): ImageLoader {
    val context = LocalContext.current
    return remember(context) {
        context.imageLoader.newBuilder()
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }
}

@Composable
fun PhotoViewerPage(
    imageUrl: String,
    thumbnailUrl: String = ""
) {
    val context = LocalContext.current
    val animatedImageLoader = rememberAnimatedImageLoader()
    var isFullLoaded by remember(imageUrl) { mutableStateOf(false) }
    var isFullFailed by remember(imageUrl) { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // 1. Instant background thumbnail layer (displays on frame 1 from memory/disk cache)
        if (thumbnailUrl.isNotBlank() && !isFullLoaded) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(thumbnailUrl)
                    .crossfade(false)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. High-resolution / Full HD foreground layer (animates GIF/WebP in detail view)
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(imageUrl)
                .crossfade(250)
                .build(),
            imageLoader = animatedImageLoader,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
            onSuccess = {
                isFullLoaded = true
                isFullFailed = false
            },
            onError = {
                isFullFailed = true
            }
        )

        // 3. Subtle non-blocking spinner if high-res is still streaming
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

        // 4. If high-res failed completely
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

@Composable
fun VideoPlayerPage(
    videoUrl: String,
    thumbnailUrl: String = "",
    previewUrl: String = "",
    isActive: Boolean,
    authToken: String = "",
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

    // If video is not downloaded to local yet or source is unavailable, render animated preview (if available) over static thumbnail
    if (!effectiveLocal || effectiveUrl.isBlank()) {
        DisposableEffect(Unit) {
            onPlayerReady(null)
            onDispose { }
        }
        var previewFailed by remember(previewUrl) { mutableStateOf(previewUrl.isBlank()) }
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(thumbnailUrl)
                        .crossfade(false)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (previewUrl.isNotBlank() && !previewFailed) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(previewUrl)
                        .crossfade(false)
                        .build(),
                    imageLoader = animatedImageLoader,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                    onError = { previewFailed = true }
                )
            } else if (thumbnailUrl.isBlank()) {
                Text(
                    text = "Media in cloud",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 13.sp
                )
            }

            // Subtle, non-intrusive download controls floating at bottom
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
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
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
                                text = if (pct > 0) "$pct%${if (dlStr.isNotBlank()) " • $dlStr / $totStr" else ""}" else if (downloadTask.status == "queued") "Queued..." else "Connecting...",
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
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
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
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = "Download Video",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            val szText = if (fileSize > 0) " (${formatBytes(fileSize)})" else ""
                            Text(
                                text = "Download & Play$szText",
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

    // When swiping and page is not yet active, show thumbnail preview instead of black screen
    if (!isActive) {
        DisposableEffect(Unit) {
            onPlayerReady(null)
            onDispose { }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(thumbnailUrl)
                        .crossfade(false)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                CircularProgressIndicator(color = Color.White.copy(alpha = 0.4f), modifier = Modifier.size(24.dp))
            }
        }
        return
    }

    val exoPlayer = remember(effectiveUrl, authToken) {
        val token = authToken.trim()
        val httpFactory = if (token.isNotBlank()) {
            DefaultHttpDataSource.Factory()
                .setDefaultRequestProperties(mapOf("Authorization" to "Bearer $token"))
                .setAllowCrossProtocolRedirects(true)
        } else {
            DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
        }
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(context)
            .setDataSourceFactory(dataSourceFactory)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build().apply {
                setSeekParameters(SeekParameters.CLOSEST_SYNC)
                setMediaItem(MediaItem.fromUri(Uri.parse(effectiveUrl)))
                prepare()
                playWhenReady = true
            }
    }

    var isFirstFrameRendered by remember(videoUrl) { mutableStateOf(false) }

    DisposableEffect(exoPlayer) {
        val listener = object : androidx.media3.common.Player.Listener {
            override fun onRenderedFirstFrame() {
                isFirstFrameRendered = true
            }

            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    onVideoAspectRatio(videoSize.width.toFloat() / videoSize.height.toFloat())
                }
            }
        }
        exoPlayer.addListener(listener)
        onPlayerReady(exoPlayer)
        onDispose {
            exoPlayer.removeListener(listener)
            onPlayerReady(null)
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.release()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Seamless cover: Keep thumbnail displayed on top until the exact first video frame renders
        if (!isFirstFrameRendered && thumbnailUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(thumbnailUrl)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun VideoSeekerBar(
    exoPlayer: ExoPlayer,
    modifier: Modifier = Modifier
) {
    var isPlaying by remember { mutableStateOf(exoPlayer.isPlaying) }
    var currentPositionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderPosition by remember { mutableStateOf(0f) }

    DisposableEffect(exoPlayer) {
        val listener = object : androidx.media3.common.Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == androidx.media3.common.Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
        }
    }

    LaunchedEffect(exoPlayer, isDraggingSlider) {
        while (true) {
            if (!isDraggingSlider && exoPlayer.playbackState == androidx.media3.common.Player.STATE_READY) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
            }
            delay(250)
        }
    }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
                IconButton(
                    onClick = {
                        if (exoPlayer.isPlaying) {
                            exoPlayer.pause()
                        } else {
                            exoPlayer.play()
                        }
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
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
                        .padding(horizontal = 6.dp)
                )

                Text(
                    text = formatDuration(durationMs),
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
        }
    }
}

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%02d:%02d", minutes, seconds)
}

@Composable
private fun AccountAvatar(
    pictureUrl: String,
    displayName: String,
    isSignedIn: Boolean,
    size: androidx.compose.ui.unit.Dp
) {
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (isSignedIn) Accent.copy(alpha = 0.14f) else BorderSubtle.copy(alpha = 0.7f)),
        contentAlignment = Alignment.Center
    ) {
        if (isSignedIn && pictureUrl.isNotBlank()) {
            AsyncImage(
                model = pictureUrl,
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = if (isSignedIn) initial else "?",
                fontSize = (size.value * 0.42f).sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                color = if (isSignedIn) Accent else TextSecondary
            )
        }
    }
}

@Composable
fun ServerProfilesScreen(
    profiles: List<com.bookmedia.gallery.data.ServerProfile>,
    activeProfile: com.bookmedia.gallery.data.ServerProfile?,
    autoCacheFavorites: Boolean = true,
    cacheSizeMb: Float = 0f,
    updateCacheSizeMb: Float = 0f,
    updateState: UpdateState = UpdateState.Idle,
    pendingLinksCount: Int = 0,
    onOpenPendingLinks: () -> Unit = {},
    onToggleAutoCache: () -> Unit = {},
    onClearCache: () -> Unit = {},
    onClearUpdateCache: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onSelectProfile: (com.bookmedia.gallery.data.ServerProfile) -> Unit,
    onAddOrUpdateProfile: (name: String, url: String, token: String, id: String?) -> Unit,
    onDeleteProfile: (com.bookmedia.gallery.data.ServerProfile) -> Unit,
    onSignInWithPassport: (com.bookmedia.gallery.data.ServerProfile) -> Unit = {},
    onSignOut: () -> Unit = {},
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) }
    var isAdding by remember { mutableStateOf(false) }
    var profileName by remember { mutableStateOf("") }
    var profileUrl by remember { mutableStateOf("http://192.168.18.64:8080") }

    Surface(modifier = Modifier.fillMaxSize(), color = BackgroundLight) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Account & Settings",
                    fontSize = 22.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
            }
            HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f))

            // 3-Tab Bar: Account | Sync & Storage | App
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabs = listOf("Account", "Sync & Storage", "App")
                    tabs.forEachIndexed { index, title ->
                        val isSelected = selectedTab == index
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) SurfaceLight else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedTab = index }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = title,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) Accent else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (index == 1 && pendingLinksCount > 0) {
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = Accent
                                    ) {
                                        Text(
                                            text = pendingLinksCount.toString(),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            androidx.compose.foundation.lazy.LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (selectedTab == 0) {
                item {
                    Text(
                        "ACCOUNT",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary,
                        letterSpacing = 0.8.sp
                    )
                }

                item {
                    val isSignedIn = activeProfile != null && activeProfile.token.isNotBlank()
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceElevated,
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isSignedIn && activeProfile != null) {
                            val displayName = activeProfile.userName.ifBlank {
                                activeProfile.userEmail.substringBefore("@")
                            }.ifBlank { "Passport Account" }
                            val roleLabel = when (activeProfile.userRole.lowercase()) {
                                "admin" -> "Admin"
                                "user" -> "Member"
                                else -> activeProfile.userRole.replaceFirstChar { it.uppercase() }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    AccountAvatar(
                                        pictureUrl = activeProfile.userPicture,
                                        displayName = displayName,
                                        isSignedIn = true,
                                        size = 52.dp
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = displayName,
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (roleLabel.isNotBlank()) {
                                                Surface(
                                                    color = Accent.copy(alpha = 0.12f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = roleLabel,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Accent,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        if (activeProfile.userEmail.isNotBlank()) {
                                            Text(
                                                text = activeProfile.userEmail,
                                                fontSize = 13.sp,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "Connected to ${activeProfile.name}",
                                            fontSize = 11.sp,
                                            color = Color(0xFF2F6B45),
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }

                                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = BackgroundLight,
                                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onSignInWithPassport(activeProfile) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "Refresh session",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = TextPrimary
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFFDF2F2),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEBC8C8)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onSignOut() }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "Sign out",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF9E2A2B)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    AccountAvatar(
                                        pictureUrl = "",
                                        displayName = "Archie",
                                        isSignedIn = false,
                                        size = 46.dp
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Sign in to Archie",
                                            fontSize = 18.sp,
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "Connect your Passport account on ${activeProfile?.name ?: "this host"} to archive shared links and access your library.",
                                            fontSize = 12.sp,
                                            color = TextSecondary
                                        )
                                    }
                                }
                                if (activeProfile != null) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Accent,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onSignInWithPassport(activeProfile) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "Continue with Passport",
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "SERVER HOSTS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = if (isAdding) "Cancel" else "+ Add host",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { isAdding = !isAdding }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                items(profiles, key = { it.id }) { profile ->
                    val isActive = profile.id == activeProfile?.id
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectProfile(profile) },
                        color = if (isActive) SurfaceElevated else BackgroundLight,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isActive) Accent else BorderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(profile.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                    if (isActive) {
                                        Surface(
                                            color = Color(0xFFD8EADF),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = "Active",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF2F6B45),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    profile.url,
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!isActive) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Switch", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Accent)
                                    if (profiles.size > 1) {
                                        IconButton(onClick = { onDeleteProfile(profile) }, modifier = Modifier.size(36.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete ${profile.name}", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isAdding) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SurfaceElevated,
                            border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    "New server host",
                                    fontSize = 17.sp,
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary
                                )
                            OutlinedTextField(
                                value = profileName,
                                onValueChange = { profileName = it },
                                label = { Text("Profile name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    focusedBorderColor = BorderSubtle,
                                    unfocusedBorderColor = BorderSubtle
                                )
                            )
                            OutlinedTextField(
                                value = profileUrl,
                                onValueChange = { profileUrl = it },
                                label = { Text("Server URL") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    focusedBorderColor = BorderSubtle,
                                    unfocusedBorderColor = BorderSubtle
                                )
                            )
                            TextButton(
                                onClick = {
                                    if (profileUrl.isNotBlank()) {
                                        onAddOrUpdateProfile(profileName, profileUrl, "", null)
                                        profileName = ""
                                        isAdding = false
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .background(Accent, RoundedCornerShape(8.dp))
                            ) {
                                Text("Save host", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        }
                    }
                }

                } // end selectedTab == 0

                if (selectedTab == 1) {
                item {
                    Text(
                        "OFFLINE QUEUE & CACHE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary,
                        letterSpacing = 0.8.sp
                    )
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clickable { onOpenPendingLinks() }
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Pending Shared Links", fontSize = 14.sp, color = TextPrimary)
                                    Text(
                                        text = if (pendingLinksCount == 0) {
                                            "No failed links queued"
                                        } else {
                                            "$pendingLinksCount link${if (pendingLinksCount == 1) "" else "s"} waiting to sync"
                                        },
                                        fontSize = 11.sp,
                                        color = if (pendingLinksCount > 0) Accent else TextSecondary
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (pendingLinksCount > 0) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Accent.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = pendingLinksCount.toString(),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Accent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Open Pending Shared Links",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = BorderSubtle.copy(alpha = 0.5f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clickable { onToggleAutoCache() }
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Auto-cache favorites", fontSize = 14.sp, color = TextPrimary)
                                    Text("Save starred media to phone", fontSize = 11.sp, color = TextSecondary)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(width = 44.dp, height = 24.dp)
                                        .background(if (autoCacheFavorites) Color(0xFFD8EADF) else BorderSubtle, CircleShape)
                                        .padding(start = if (autoCacheFavorites) 20.dp else 0.dp),
                                    contentAlignment = if (autoCacheFavorites) Alignment.CenterEnd else Alignment.CenterStart
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .background(if (autoCacheFavorites) Color(0xFF2F6B45) else SurfaceLight, CircleShape)
                                    )
                                }
                            }
                            HorizontalDivider(color = BorderSubtle.copy(alpha = 0.5f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Media Cache: ${"%.1f".format(cacheSizeMb)} MB",
                                    fontSize = 14.sp,
                                    color = TextPrimary
                                )
                                TextButton(onClick = onClearCache) {
                                    Text("Clear", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                } // end selectedTab == 1

                if (selectedTab == 2) {
                item {
                    Text(
                        "APPLICATION",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary,
                        letterSpacing = 0.8.sp
                    )
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "archie v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                    fontSize = 14.sp,
                                    color = TextSecondary
                                )
                                TextButton(onClick = onCheckForUpdates) {
                                    Text(
                                        text = when (updateState) {
                                            is UpdateState.Checking -> "Checking..."
                                            is UpdateState.Available -> "Update Ready!"
                                            is UpdateState.UpToDate -> "Up to date"
                                            else -> "Check Update"
                                        },
                                        color = Accent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            HorizontalDivider(color = BorderSubtle.copy(alpha = 0.5f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Update APKs: ${"%.1f".format(updateCacheSizeMb)} MB",
                                    fontSize = 14.sp,
                                    color = TextPrimary
                                )
                                TextButton(onClick = onClearUpdateCache) {
                                    Text("Clear", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
                } // end selectedTab == 2
            }
        }
    }
}

@Composable
fun PendingSharedLinksScreen(
    links: List<com.bookmedia.gallery.data.PendingSharedLink>,
    isRetrying: Boolean,
    onRetryLink: (String) -> Unit,
    onRetryAll: () -> Unit,
    onDeleteLink: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val dateFormat = remember {
        java.text.SimpleDateFormat("MMM d, HH:mm", java.util.Locale.getDefault())
    }

    Surface(modifier = Modifier.fillMaxSize(), color = BackgroundLight) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Pending Shared Links",
                    fontSize = 20.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (links.isNotEmpty()) {
                    TextButton(
                        onClick = onRetryAll,
                        enabled = !isRetrying
                    ) {
                        if (isRetrying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Accent
                            )
                        } else {
                            Text(
                                text = "Retry All",
                                color = Accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    TextButton(
                        onClick = onClearAll,
                        enabled = !isRetrying
                    ) {
                        Text(
                            text = "Clear",
                            color = Color(0xFF9E2A2B),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f))

            if (links.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDone,
                            contentDescription = null,
                            tint = TextSecondary.copy(alpha = 0.6f),
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "No pending links",
                            fontSize = 17.sp,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Links shared from other apps that fail to upload will be saved here and retried automatically when the server is reachable.",
                            fontSize = 13.sp,
                            color = TextSecondary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            } else {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(links, key = { it.id }) { link ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceElevated,
                            border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = link.url,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = link.errorReason,
                                            fontSize = 11.sp,
                                            color = Color(0xFF9E2A2B),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Saved ${dateFormat.format(java.util.Date(link.createdAtMillis))}",
                                            fontSize = 11.sp,
                                            color = TextSecondary
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        TextButton(
                                            onClick = { onRetryLink(link.id) },
                                            enabled = !isRetrying
                                        ) {
                                            Text(
                                                text = "Retry",
                                                color = Accent,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteLink(link.id) },
                                            enabled = !isRetrying,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete pending link",
                                                tint = TextSecondary,
                                                modifier = Modifier.size(18.dp)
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
    }
}

@Composable
fun ServerProfilesDialog(
    profiles: List<com.bookmedia.gallery.data.ServerProfile>,
    activeProfile: com.bookmedia.gallery.data.ServerProfile?,
    onSelectProfile: (com.bookmedia.gallery.data.ServerProfile) -> Unit,
    onAddOrUpdateProfile: (name: String, url: String, token: String, id: String?) -> Unit,
    onDeleteProfile: (com.bookmedia.gallery.data.ServerProfile) -> Unit,
    onDismiss: () -> Unit
) {
    var isAdding by remember { mutableStateOf(false) }
    var profileName by remember { mutableStateOf("") }
    var profileUrl by remember { mutableStateOf("http://192.168.18.11:8080") }
    var profileToken by remember { mutableStateOf("") }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(onClick = onDismiss),
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceLight)
                    .padding(22.dp)
                    .clickable(enabled = false) {}
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isAdding) "New Server Profile" else "Server Profiles",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )

                    if (!isAdding) {
                        IconButton(onClick = { isAdding = true }) {
                            Icon(androidx.compose.material.icons.Icons.Default.Add, contentDescription = "Add Profile", tint = TextPrimary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (isAdding) {
                    OutlinedTextField(
                        value = profileName,
                        onValueChange = { profileName = it },
                        singleLine = true,
                        placeholder = { Text("e.g. Home Wi-Fi, Office, VPS", color = TextSecondary, fontSize = 13.sp) },
                        label = { Text("Profile Name") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = profileUrl,
                        onValueChange = { profileUrl = it },
                        singleLine = true,
                        placeholder = { Text("http://192.168.18.11:8080", color = TextSecondary, fontSize = 13.sp) },
                        label = { Text("Server URL") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = profileToken,
                        onValueChange = { profileToken = it },
                        singleLine = true,
                        placeholder = { Text("Optional DASHBOARD_TOKEN", color = TextSecondary, fontSize = 13.sp) },
                        label = { Text("API Token") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { isAdding = false }) {
                            Text("Cancel", color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(
                            onClick = {
                                if (profileUrl.isNotBlank()) {
                                    onAddOrUpdateProfile(profileName, profileUrl, profileToken, null)
                                    isAdding = false
                                }
                            }
                        ) {
                            Text("Save Profile", color = TextPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    androidx.compose.foundation.lazy.LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(profiles) { profile ->
                            val isActive = profile.id == activeProfile?.id
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectProfile(profile) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isActive) SurfaceElevated else Color.Transparent,
                                border = androidx.compose.foundation.BorderStroke(
                                    width = 1.dp,
                                    color = if (isActive) Accent else BorderSubtle
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = profile.name,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                                color = TextPrimary
                                            )
                                            if (isActive) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Icon(
                                                    imageVector = androidx.compose.material.icons.Icons.Default.Check,
                                                    contentDescription = "Active",
                                                    tint = TextPrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = profile.url,
                                            fontSize = 12.sp,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (profiles.size > 1) {
                                        IconButton(onClick = { onDeleteProfile(profile) }) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete",
                                                tint = TextSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("Close", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Minimalist vertical continuous media stream for albums (Manhwa / Webtoon reader style).
 * Displays all album media stacked vertically with edge-to-edge width and 0dp spacing.
 * Chrome is strictly minimal: only a back button and album title.
 */
@Composable
fun VerticalAlbumReaderScreen(
    item: ArchiveItem,
    baseUrl: String,
    cacheManager: MediaCacheManager,
    isBlurMedia: Boolean = false,
    onToggleBlurMedia: () -> Unit = {},
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    downloadTasks: Map<String, DownloadTaskInfo> = emptyMap(),
    isDownloadingToDevice: Boolean = false,
    isDownloadedToDevice: Boolean = false,
    onDownloadToDevice: () -> Unit = {},
    onStartMediaDownload: (Long, Int) -> Unit = { _, _ -> },
    onCancelMediaDownload: (Long, Int) -> Unit = { _, _ -> },
    authToken: String = "",
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val systemBarsPadding = WindowInsets.systemBars.asPaddingValues()
    val mediaList = remember(item, baseUrl, cacheManager) {
        item.resolveMediaList(baseUrl, cacheManager)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF120E0D))
    ) {
        if (mediaList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = systemBarsPadding.calculateTopPadding() + 60.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No media files available in this album",
                    color = Color(0xFFA89F91),
                    fontSize = 14.sp
                )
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

            // Continuous full-bleed vertical media stream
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
                        val aspect = videoAspectRatio ?: (9f / 16f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(aspect)
                                .background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) {
                            val taskKey = "${item.id}_${entry.index}"
                            val task = downloadTasks[taskKey]
                            val resolvedFilename = entry.filename.ifBlank { task?.filename ?: "" }
                            val fallbackMediaUrl = if (resolvedFilename.isNotBlank()) "${baseUrl.trimEnd('/')}/media/${item.id}/$resolvedFilename" else ""
                            VideoPlayerPage(
                                videoUrl = entry.url,
                                thumbnailUrl = entry.thumbnailUrl,
                                previewUrl = if (entry.index == 1) item.resolvePreviewUrl(baseUrl) else "",
                                isActive = (idx == activeVideoIdx),
                                authToken = authToken,
                                onVideoAspectRatio = { ratio -> videoAspectRatio = ratio },
                                isLocal = entry.isLocal,
                                fileSize = entry.size,
                                downloadTask = task,
                                fallbackUrl = fallbackMediaUrl,
                                bottomPadding = 16.dp,
                                onStartDownload = { onStartMediaDownload(item.id, entry.index) },
                                onCancelDownload = { onCancelMediaDownload(item.id, entry.index) }
                            )
                        }
                    } else {
                        var imageAspectRatio by remember(entry.url, entry.thumbnailUrl) { mutableStateOf<Float?>(null) }
                        var isFullLoaded by remember(entry.url) { mutableStateOf(false) }
                        var isFullFailed by remember(entry.url) { mutableStateOf(false) }

                        val containerModifier = if (imageAspectRatio != null) {
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(imageAspectRatio!!)
                                .background(Color(0xFF161211))
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .height(280.dp)
                                .background(Color(0xFF161211))
                        }

                        Box(
                            modifier = containerModifier,
                            contentAlignment = Alignment.Center
                        ) {
                            // 1. Show thumbnail preview immediately so screen is NEVER black or empty
                            if (entry.thumbnailUrl.isNotBlank() && (!isFullLoaded || isFullFailed)) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(entry.thumbnailUrl)
                                        .crossfade(true)
                                        .build(),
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

                            // 2. High-res image on top
                            val highResUrl = entry.url.ifBlank { entry.thumbnailUrl }
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(highResUrl)
                                    .crossfade(true)
                                    .build(),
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

                            // 3. Subtle loading spinner when no aspect ratio is known yet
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

        // Minimalist Top Bar: Back Button, Album Title, and Favorite Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Color(0xFF1E1715).copy(alpha = 0.95f))
                .padding(top = systemBarsPadding.calculateTopPadding())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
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
            IconButton(
                onClick = onToggleBlurMedia,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = if (isBlurMedia) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (isBlurMedia) "Unblur media" else "Blur media",
                    tint = if (isBlurMedia) Accent else Color.White
                )
            }
            IconButton(
                onClick = onDownloadToDevice,
                enabled = !isDownloadingToDevice,
                modifier = Modifier.size(44.dp)
            ) {
                if (isDownloadingToDevice) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Icon(
                        imageVector = if (isDownloadedToDevice) Icons.Default.DownloadDone else Icons.Default.Download,
                        contentDescription = "Download to device",
                        tint = if (isDownloadedToDevice) Color(0xFF6FAA7F) else Color.White
                    )
                }
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) Color(0xFFE25C6A) else Color.White
                )
            }
        }
    }
}

// --------------------------------------------------------------------------
// Creators & Authors Composables
// --------------------------------------------------------------------------

enum class MainGallerySection(val label: String) {
    MEDIA("All Media"),
    CREATORS("Creators")
}

enum class AlbumSortOption(val label: String) {
    NEWEST("Newest Archive"),
    OLDEST("Oldest Archive"),
    MEDIA_COUNT("Most Media"),
    TITLE("Title (A–Z)")
}

@Composable
fun CreatorsTopBar(
    totalCreators: Int,
    onSelectSection: (MainGallerySection) -> Unit,
    currentSort: CreatorSortOption,
    onSortSelected: (CreatorSortOption) -> Unit,
    onToggleSearch: () -> Unit,
    activeProfile: com.bookmedia.gallery.data.ServerProfile? = null,
    pendingLinksCount: Int = 0,
    onOpenSettings: () -> Unit = {}
) {
    var showSortMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(BackgroundLight)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Pill Switcher Tabs: Media | Creators
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceElevated)
                    .padding(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectSection(MainGallerySection.MEDIA) }
                ) {
                    Text(
                        text = "Media",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Accent,
                    modifier = Modifier.clip(RoundedCornerShape(16.dp))
                ) {
                    Text(
                        text = "Creators",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SurfaceElevated
            ) {
                Text(
                    text = "$totalCreators",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = onToggleSearch, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.Search, contentDescription = "Search creators", tint = TextPrimary, modifier = Modifier.size(20.dp))
            }

            Box {
                IconButton(onClick = { showSortMenu = true }, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Default.SwapVert,
                        contentDescription = "Sort creators",
                        tint = Accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false }
                ) {
                    CreatorSortOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option.label,
                                    fontWeight = if (option == currentSort) FontWeight.Bold else FontWeight.Normal,
                                    color = if (option == currentSort) Accent else TextPrimary
                                )
                            },
                            onClick = {
                                onSortSelected(option)
                                showSortMenu = false
                            }
                        )
                    }
                }
            }

            SettingsEntryButton(
                activeProfile = activeProfile,
                pendingLinksCount = pendingLinksCount,
                onClick = onOpenSettings
            )
        }
    }
}

@Composable
fun CreatorAlbumsTopBar(
    creatorName: String,
    albumCount: Int,
    currentSort: AlbumSortOption,
    onSortSelected: (AlbumSortOption) -> Unit,
    onToggleSearch: () -> Unit,
    onBack: () -> Unit
) {
    var showSortMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(BackgroundLight)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Creators",
                    tint = TextPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                val displayName = if (creatorName.startsWith("@")) creatorName else "@$creatorName"
                Text(
                    text = displayName,
                    fontSize = 16.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$albumCount ${if (albumCount == 1) "item" else "items"}",
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(onClick = onToggleSearch, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.Search, contentDescription = "Search albums", tint = TextPrimary, modifier = Modifier.size(20.dp))
            }

            Box {
                IconButton(onClick = { showSortMenu = true }, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Default.SwapVert,
                        contentDescription = "Sort albums",
                        tint = Accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false }
                ) {
                    AlbumSortOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option.label,
                                    fontWeight = if (option == currentSort) FontWeight.Bold else FontWeight.Normal,
                                    color = if (option == currentSort) Accent else TextPrimary
                                )
                            },
                            onClick = {
                                onSortSelected(option)
                                showSortMenu = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CreatorsListScreen(
    creators: List<CreatorGroup>,
    isBlurMedia: Boolean = false,
    onSelectCreator: (String) -> Unit
) {
    if (creators.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No creators found",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(creators, key = { it.name }) { creator ->
                CreatorCard(
                    creator = creator,
                    isBlurMedia = isBlurMedia,
                    onClick = { onSelectCreator(creator.name) }
                )
            }
        }
    }
}

@Composable
fun CreatorCard(
    creator: CreatorGroup,
    isBlurMedia: Boolean = false,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SurfaceLight,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                val initial = creator.name.trimStart('@').firstOrNull()?.uppercaseChar()?.toString() ?: "C"
                Text(
                    text = initial,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = Accent,
                    fontFamily = FontFamily.Serif
                )
                if (creator.latestThumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(creator.latestThumbnailUrl)
                            .crossfade(false)
                            .build(),
                        contentDescription = creator.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().privacyBlur(isBlurMedia)
                    )
                    PrivacyBlurOverlay(isBlurMedia)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp)
            ) {
                val displayName = if (creator.name.startsWith("@")) creator.name else "@${creator.name}"
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${creator.albums.size} ${if (creator.albums.size == 1) "item" else "items"} • ${creator.totalMediaCount} media",
                    fontSize = 11.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun CreatorAlbumsScreen(
    albums: List<ArchiveItem>,
    searchQuery: String,
    sortOption: AlbumSortOption,
    baseUrl: String,
    cacheManager: MediaCacheManager,
    isBlurMedia: Boolean = false,
    favoriteIds: Set<Long>,
    onToggleFavorite: (Long) -> Unit,
    onOpenAlbum: (ArchiveItem) -> Unit
) {
    val sortedAlbums = remember(albums, sortOption) {
        when (sortOption) {
            AlbumSortOption.NEWEST -> albums.sortedByDescending { it.id }
            AlbumSortOption.OLDEST -> albums.sortedBy { it.id }
            AlbumSortOption.MEDIA_COUNT -> albums.sortedByDescending { it.totalMediaCount }
            AlbumSortOption.TITLE -> albums.sortedBy { it.effectiveTitle.lowercase() }
        }
    }
    val filteredAlbums = remember(sortedAlbums, searchQuery) {
        if (searchQuery.isBlank()) sortedAlbums
        else sortedAlbums.filter { it.text.contains(searchQuery, ignoreCase = true) || it.id.toString().contains(searchQuery) }
    }

    if (filteredAlbums.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No albums found",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filteredAlbums, key = { it.id }) { album ->
                CreatorAlbumItemCard(
                    album = album,
                    baseUrl = baseUrl,
                    cacheManager = cacheManager,
                    isBlurMedia = isBlurMedia,
                    isFavorite = favoriteIds.contains(album.id),
                    onToggleFavorite = { onToggleFavorite(album.id) },
                    onClick = { onOpenAlbum(album) }
                )
            }
        }
    }
}

@Composable
fun CreatorAlbumItemCard(
    album: ArchiveItem,
    baseUrl: String,
    cacheManager: MediaCacheManager,
    isBlurMedia: Boolean = false,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val thumbUrl = remember(album.id, album.thumbnailUrl, album.localUrl, baseUrl) {
        album.resolveThumbnailUrl(baseUrl, cacheManager)
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SurfaceLight,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 5f)
                    .background(Color(0xFF141110)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Collections,
                    contentDescription = null,
                    tint = BorderSubtle,
                    modifier = Modifier.size(32.dp)
                )
                if (thumbUrl.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(thumbUrl)
                            .crossfade(false)
                            .build(),
                        contentDescription = album.text,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().privacyBlur(isBlurMedia)
                    )
                    PrivacyBlurOverlay(isBlurMedia)
                }

                // Favorite heart button on top-start
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(44.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (isFavorite) Accent else Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                // Media breakdown badge on top-end
                MediaBreakdownBadge(
                    videoCount = album.videoCount,
                    photoCount = album.photoCount,
                    fallbackTotal = album.totalMediaCount,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                Text(
                    text = album.text.ifBlank { "Album #${album.id}" },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = TextPrimary,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

