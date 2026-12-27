package com.bookmedia.gallery.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.bookmedia.gallery.model.ArchiveItem
import com.bookmedia.gallery.model.MediaFilter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(viewModel: GalleryViewModel) {
    val state by viewModel.uiState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val downloadTasks by viewModel.downloadTasks.collectAsState()
    val downloadingToDeviceIds by viewModel.downloadingToDeviceIds.collectAsState()
    val downloadedToDeviceIds by viewModel.downloadedToDeviceIds.collectAsState()
    val cachedItemSizes by viewModel.cachedItemSizes.collectAsState()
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
    var showSavedMediaDialog by remember { mutableStateOf(false) }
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
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setForeground(true)
                Lifecycle.Event.ON_STOP -> viewModel.setForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hasBackTarget = activeVerticalReaderItem != null ||
        state.activeViewerIndex != null ||
        showSavedMediaDialog ||
        showPendingLinksDialog ||
        showSettingsDialog ||
        showBrowseOptions ||
        showSearch ||
        showCreatorSearch ||
        showAlbumSearch ||
        selectedCreator != null ||
        selectedSection != MainGallerySection.MEDIA

    BackHandler(enabled = hasBackTarget) {
        when {
            activeVerticalReaderItem != null -> activeVerticalReaderId = null
            state.activeViewerIndex != null -> viewModel.closeViewer()
            showSavedMediaDialog -> showSavedMediaDialog = false
            showPendingLinksDialog -> showPendingLinksDialog = false
            showSettingsDialog -> showSettingsDialog = false
            showBrowseOptions -> showBrowseOptions = false
            showSearch -> showSearch = false
            showAlbumSearch -> showAlbumSearch = false
            showCreatorSearch -> showCreatorSearch = false
            selectedCreator != null -> selectedCreator = null
            selectedSection != MainGallerySection.MEDIA -> selectedSection = MainGallerySection.MEDIA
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
                        isFavoritesOnly = state.selectedMediaFilter == MediaFilter.FAVORITES,
                        onToggleFavoritesOnly = viewModel::toggleFavoritesOnly,
                        isBlurMedia = state.isBlurMedia,
                        onToggleBlurMedia = viewModel::toggleBlurMedia,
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
                        OfflineBanner(onRetry = viewModel::loadArchives)
                    }
                    if (showSearch) {
                        SearchBarField(
                            query = searchQuery,
                            placeholder = "Search author or URL",
                            onQueryChange = viewModel::setSearchQuery,
                            onClose = { showSearch = false }
                        )
                    }

                    val pullRefreshState = rememberPullToRefreshState()
                    PullToRefreshBox(
                        isRefreshing = state.isLoading && state.items.isNotEmpty(),
                        onRefresh = viewModel::loadArchives,
                        state = pullRefreshState,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            when {
                                state.isLoading && state.items.isEmpty() -> {
                                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = Accent)
                                }
                                state.errorMessage != null && state.items.isEmpty() -> {
                                    Column(
                                        modifier = Modifier.align(Alignment.Center).padding(32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text("Unable to connect", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(state.errorMessage.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                        Spacer(modifier = Modifier.height(16.dp))
                                        TextButton(onClick = viewModel::loadArchives) {
                                            Text("Retry Connection", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                                state.filteredItems.isEmpty() -> {
                                    Text(
                                        text = if (state.isLocalOnly) "No media saved on this phone" else "No matching media found",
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
                                        cachedItemIds = state.cachedItemIds,
                                        isBlurMedia = state.isBlurMedia,
                                        favoriteIds = state.favoriteIds,
                                        onItemClick = { index -> viewModel.openViewer(index) },
                                        onOpenVerticalReader = openVerticalReader
                                    )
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
                        OfflineBanner(onRetry = viewModel::loadArchives)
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
                            SearchBarField(
                                query = creatorSearchQuery,
                                placeholder = "Search creator name...",
                                onQueryChange = { creatorSearchQuery = it },
                                onClose = { showCreatorSearch = false }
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
                            creatorName = selectedCreator.orEmpty(),
                            albumCount = rawCreatorAlbums.size,
                            currentSort = albumSortOption,
                            onSortSelected = { albumSortOption = it },
                            onToggleSearch = { showAlbumSearch = !showAlbumSearch },
                            onBack = { selectedCreator = null }
                        )

                        if (showAlbumSearch) {
                            SearchBarField(
                                query = albumSearchQuery,
                                placeholder = "Filter albums...",
                                onQueryChange = { albumSearchQuery = it },
                                onClose = { showAlbumSearch = false }
                            )
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            CreatorAlbumsScreen(
                                albums = rawCreatorAlbums,
                                searchQuery = albumSearchQuery,
                                sortOption = albumSortOption,
                                baseUrl = state.serverUrl,
                                cacheManager = viewModel.mediaCacheManager,
                                cachedItemIds = state.cachedItemIds,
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

        state.activeViewerIndex?.let { initialIndex ->
            MediaViewerOverlay(
                items = state.filteredItems,
                initialIndex = initialIndex,
                baseUrl = state.serverUrl,
                cacheManager = viewModel.mediaCacheManager,
                cachedItemIds = state.cachedItemIds,
                cacheVersion = state.cacheVersion,
                isBlurMedia = state.isBlurMedia,
                onToggleBlurMedia = viewModel::toggleBlurMedia,
                favoriteIds = state.favoriteIds,
                onToggleFavorite = viewModel::toggleFavorite,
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
                onRemoveFromPhone = { rowId ->
                    viewModel.removeCachedMedia(rowId) { msg ->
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

        activeVerticalReaderItem?.let { readerItem ->
            VerticalAlbumReaderScreen(
                item = readerItem,
                baseUrl = state.serverUrl,
                cacheManager = viewModel.mediaCacheManager,
                cacheVersion = state.cacheVersion,
                isBlurMedia = state.isBlurMedia,
                onToggleBlurMedia = viewModel::toggleBlurMedia,
                isFavorite = state.favoriteIds.contains(readerItem.id),
                onToggleFavorite = { viewModel.toggleFavorite(readerItem.id) },
                downloadTasks = downloadTasks,
                isDownloadingToDevice = downloadingToDeviceIds.contains(readerItem.id),
                isDownloadedToDevice = state.cachedItemIds.contains(readerItem.id) || downloadedToDeviceIds.contains(readerItem.id),
                onDownloadToDevice = {
                    viewModel.downloadToDevice(readerItem.id) { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
                onRemoveFromPhone = {
                    viewModel.removeCachedMedia(readerItem.id) { msg ->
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
            ServerProfilesScreen(
                profiles = state.profiles,
                activeProfile = state.activeProfile,
                autoCacheFavorites = state.autoCacheFavorites,
                cacheSizeMb = state.cacheSizeMb,
                savedMediaCount = cachedItemSizes.size,
                savedMediaBytes = cachedItemSizes.values.sum(),
                updateCacheSizeMb = state.updateCacheSizeMb,
                updateState = state.updateState,
                pendingLinksCount = failedSharedLinks.size,
                onRefreshCacheSize = viewModel::refreshCachedItemSizes,
                onOpenPendingLinks = { showPendingLinksDialog = true },
                onOpenSavedMedia = { showSavedMediaDialog = true },
                onToggleAutoCache = viewModel::toggleAutoCacheFavorites,
                onClearCache = {
                    viewModel.clearMediaCache()
                    Toast.makeText(context, "Phone storage cleared", Toast.LENGTH_SHORT).show()
                },
                onClearUpdateCache = {
                    viewModel.clearUpdateCache()
                    Toast.makeText(context, "Update cache cleared", Toast.LENGTH_SHORT).show()
                },
                onCheckForUpdates = { viewModel.checkForUpdates(silent = false) },
                onSelectProfile = {
                    viewModel.switchProfile(it.id)
                    showSettingsDialog = false
                },
                onAddOrUpdateProfile = { name, url, token, id ->
                    viewModel.addOrUpdateProfile(name, url, token, id)
                },
                onDeleteProfile = { viewModel.deleteProfile(it.id) },
                onSignInWithPassport = { profile ->
                    val loginUri = Uri.parse(viewModel.prepareOAuthLoginUrl(profile))
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, loginUri)) }
                },
                onSignOut = viewModel::signOutActiveProfile,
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
                onDeleteLink = viewModel::deleteFailedSharedLink,
                onClearAll = {
                    viewModel.clearAllFailedSharedLinks()
                    Toast.makeText(context, "Pending links cleared", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { showPendingLinksDialog = false }
            )
        }

        if (showSavedMediaDialog) {
            SavedMediaScreen(
                items = state.items,
                cachedItemSizes = cachedItemSizes,
                baseUrl = state.serverUrl,
                cacheManager = viewModel.mediaCacheManager,
                onRefresh = viewModel::refreshCachedItemSizes,
                onRemoveItem = { id ->
                    viewModel.removeCachedMedia(id) { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
                onClearAll = {
                    viewModel.clearMediaCache()
                    Toast.makeText(context, "Phone storage cleared", Toast.LENGTH_SHORT).show()
                },
                onOpenItem = { item ->
                    showSavedMediaDialog = false
                    showSettingsDialog = false
                    openVerticalReader(item)
                },
                onDismiss = { showSavedMediaDialog = false }
            )
        }

        if (showBrowseOptions) {
            BrowseOptionsSheet(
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
                onDismiss = { showBrowseOptions = false }
            )
        }
    }
}
