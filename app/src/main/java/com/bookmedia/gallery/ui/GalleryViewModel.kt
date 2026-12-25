package com.bookmedia.gallery.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bookmedia.gallery.BuildConfig
import com.bookmedia.gallery.data.BookmediaRepository
import com.bookmedia.gallery.data.DownloadTaskInfo
import com.bookmedia.gallery.data.MediaCacheManager
import com.bookmedia.gallery.data.PendingSharedLink
import com.bookmedia.gallery.data.ProfilePreferences
import com.bookmedia.gallery.data.ServerProfile
import com.bookmedia.gallery.data.UnauthorizedException
import com.bookmedia.gallery.model.AppVersionInfo
import com.bookmedia.gallery.model.ArchiveItem
import com.bookmedia.gallery.model.CreatorGroup
import com.bookmedia.gallery.model.CreatorSortOption
import com.bookmedia.gallery.model.MediaFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.util.UUID

enum class SortOrder(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest")
}

enum class GridAspect(val storageValue: String, val label: String, val ratio: Float) {
    SQUARE("square", "Square", 1f),
    PORTRAIT("portrait", "4:5", 0.8f)
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val version: AppVersionInfo) : UpdateState
    data class Downloading(val progress: Float) : UpdateState
    data class ReadyToInstall(val apkFile: File) : UpdateState
    data class Error(val message: String) : UpdateState
}

data class GalleryUiState(
    val items: List<ArchiveItem> = emptyList(),
    val filteredItems: List<ArchiveItem> = emptyList(),
    val availablePlatforms: List<String> = emptyList(),
    val selectedMediaFilter: MediaFilter = MediaFilter.ALL,
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val gridAspect: GridAspect = GridAspect.SQUARE,
    val isLocalOnly: Boolean = false,
    val selectedPlatform: String? = null,
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val isOfflineMode: Boolean = false,
    val errorMessage: String? = null,
    val activeViewerIndex: Int? = null,
    val serverUrl: String = "http://192.168.18.11:8080",
    val profiles: List<ServerProfile> = emptyList(),
    val activeProfile: ServerProfile? = null,
    val favoriteIds: Set<Long> = emptySet(),
    val autoCacheFavorites: Boolean = true,
    val isBlurMedia: Boolean = false,
    val cacheSizeMb: Float = 0f,
    val updateCacheSizeMb: Float = 0f,
    val updateState: UpdateState = UpdateState.Idle,
    val creatorGroups: List<CreatorGroup> = emptyList(),
    val creatorSortOption: CreatorSortOption = CreatorSortOption.ALBUMS_DESC
)

@OptIn(FlowPreview::class)
class GalleryViewModel(application: Application) : AndroidViewModel(application) {
    private val thumbnailRequests = mutableSetOf<Long>()

    private val appInstance = application as? com.bookmedia.gallery.BookmediaApplication
    val profilePrefs = appInstance?.profilePrefs ?: ProfilePreferences(application)
    val mediaCacheManager = MediaCacheManager(application, appInstance?.sharedHttpClient)
    private val initialProfile = profilePrefs.getActiveProfile()
    private val repository = BookmediaRepository(
        baseUrl = initialProfile.url,
        authToken = initialProfile.token,
        sharedClient = appInstance?.sharedHttpClient
    )

    private val _rawItems = MutableStateFlow<List<ArchiveItem>>(emptyList())
    private val _selectedMediaFilter = MutableStateFlow(MediaFilter.ALL)
    private val _sortOrder = MutableStateFlow(SortOrder.NEWEST)
    private val _gridAspect = MutableStateFlow(
        GridAspect.entries.firstOrNull { it.storageValue == profilePrefs.getGridAspect() } ?: GridAspect.SQUARE
    )
    private val _isLocalOnly = MutableStateFlow(false)
    private val _selectedPlatform = MutableStateFlow<String?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _isLoading = MutableStateFlow(false)
    private val _isOfflineMode = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _activeViewerIndex = MutableStateFlow<Int?>(null)

    private val _profiles = MutableStateFlow(profilePrefs.getProfiles())
    private val _activeProfile = MutableStateFlow(profilePrefs.getActiveProfile())
    private val _isFilterTransitioning = MutableStateFlow(false)
    private var pollJob: Job? = null

    private val _favoriteIds = MutableStateFlow(profilePrefs.getFavoriteIds())
    private val _autoCacheFavorites = MutableStateFlow(profilePrefs.getAutoCacheFavorites())
    private val _isBlurMedia = MutableStateFlow(profilePrefs.getBlurMedia())
    private val _cacheSizeMb = MutableStateFlow(0f)
    private val _updateCacheSizeMb = MutableStateFlow(0f)
    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    private val _creatorSortOption = MutableStateFlow(CreatorSortOption.ALBUMS_DESC)
    private val detailRequests = mutableSetOf<Long>()
    private val loadedDetailIds = mutableSetOf<Long>()

    private var pendingSharedSubmitPayload: String? = null
    private var pendingSharedSubmitCount: Int = 1
    private val _reauthUrl = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val reauthUrl = _reauthUrl.asSharedFlow()

    private val _failedSharedLinks = MutableStateFlow(profilePrefs.getFailedSharedLinks())
    val failedSharedLinks: StateFlow<List<PendingSharedLink>> = _failedSharedLinks.asStateFlow()
    private val _isRetryingFailedLinks = MutableStateFlow(false)
    val isRetryingFailedLinks: StateFlow<Boolean> = _isRetryingFailedLinks.asStateFlow()
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val debouncedSearchQueryFlow = _searchQuery
        .debounce { query -> if (query.isBlank()) 0L else 120L }
        .distinctUntilChanged()

    private val rawCreatorGroupsFlow = combine(
        _rawItems,
        _activeProfile
    ) { raw, activeProf ->
        val validItems = raw.filter { it.status.equals("archived", ignoreCase = true) }
        val serverUrl = activeProf.url
        validItems
            .filter { it.username.isNotBlank() }
            .groupBy { it.username.trim().lowercase() }
            .map { (_, albums) ->
                val displayName = albums
                    .map { it.username.trim() }
                    .firstOrNull { it != it.lowercase() }
                    ?: albums.first().username.trim()
                val totalMedia = albums.sumOf { it.totalMediaCount }
                val latest = albums.maxByOrNull { it.id } ?: albums.first()
                val thumb = latest.resolveThumbnailUrl(serverUrl, mediaCacheManager).ifBlank {
                    albums.firstNotNullOfOrNull { alb ->
                        alb.resolveThumbnailUrl(serverUrl, mediaCacheManager).takeIf { it.isNotBlank() }
                    }.orEmpty()
                }
                CreatorGroup(
                    name = displayName,
                    albums = albums.sortedByDescending { it.id },
                    totalMediaCount = totalMedia,
                    latestThumbnailUrl = thumb
                )
            }
    }.flowOn(Dispatchers.Default)

    private val creatorGroupsFlow = combine(
        rawCreatorGroupsFlow,
        _creatorSortOption
    ) { grouped, sort ->
        when (sort) {
            CreatorSortOption.ALBUMS_DESC -> grouped.sortedByDescending { it.albums.size }
            CreatorSortOption.MEDIA_DESC -> grouped.sortedByDescending { it.totalMediaCount }
            CreatorSortOption.NAME_ASC -> grouped.sortedBy { it.name.lowercase() }
            CreatorSortOption.RECENT -> grouped.sortedByDescending { it.albums.maxOfOrNull { alb -> alb.id } ?: 0L }
        }
    }.flowOn(Dispatchers.Default)

    private val creatorBundleFlow = combine(
        creatorGroupsFlow,
        _creatorSortOption
    ) { groups, sort ->
        CreatorBundle(groups, sort)
    }

    private val filterBundleFlow = combine(
        _rawItems,
        _selectedMediaFilter,
        _sortOrder,
        _isLocalOnly,
        _selectedPlatform
    ) { raw, filter, sort, localOnly, platform ->
        FilterBundle(raw, filter, sort, localOnly, platform)
    }

    private val queryAndBundleFlow = combine(
        filterBundleFlow,
        debouncedSearchQueryFlow,
        _favoriteIds
    ) { bundle, query, favIds ->
        val cleanQuery = query.trim().lowercase()
        val raw = bundle.raw.filter { it.status.equals("archived", ignoreCase = true) }
        val mediaFilter = bundle.filter
        val sortOrder = bundle.sortOrder
        val localOnly = bundle.localOnly
        val platform = bundle.platform

        val platforms = raw.map { it.platform.lowercase() }.filter { it.isNotBlank() }.distinct().sorted()

        val filtered = raw.filter { item ->
            val matchesLocal = !localOnly || item.hasLocalMedia || mediaCacheManager.isItemCached(item.id)
            val matchesKind = when (mediaFilter) {
                MediaFilter.ALL -> true
                MediaFilter.PHOTOS -> !item.isVideo
                MediaFilter.VIDEOS -> item.isVideo
                MediaFilter.FAVORITES -> favIds.contains(item.id)
            }
            val matchesPlatform = platform == null || item.platform.equals(platform, ignoreCase = true)
            val matchesQuery = cleanQuery.isBlank() ||
                    item.id.toString() == cleanQuery ||
                    item.username.lowercase().contains(cleanQuery) ||
                    item.platform.lowercase().contains(cleanQuery) ||
                    item.displayUrl.lowercase().contains(cleanQuery)

            matchesLocal && matchesKind && matchesPlatform && matchesQuery
        }.let { list ->
            when (sortOrder) {
                SortOrder.NEWEST -> list.sortedByDescending { it.id }
                SortOrder.OLDEST -> list.sortedBy { it.id }
            }
        }

        ComputedLibrary(
            items = raw,
            filteredItems = filtered,
            availablePlatforms = platforms,
            selectedMediaFilter = mediaFilter,
            sortOrder = sortOrder,
            isLocalOnly = localOnly,
            selectedPlatform = platform,
            searchQuery = query
        )
    }.flowOn(Dispatchers.Default)

    private val displayPrefsFlow = combine(
        _gridAspect,
        _favoriteIds,
        _autoCacheFavorites,
        _cacheSizeMb,
        _updateState
    ) { gridAspect, favs, autoCache, cacheMb, updateSt ->
        DisplayPrefsBundle(gridAspect, favs, autoCache, cacheMb, updateSt)
    }

    private val loadingFlow = combine(
        _isLoading,
        _isFilterTransitioning,
        _isOfflineMode,
        _updateCacheSizeMb,
        _isBlurMedia
    ) { loading, transitioning, offline, updateCacheMb, blurMedia ->
        LoadingAndMeta(loading || transitioning, offline, updateCacheMb, blurMedia)
    }

    private val appStateFlow = combine(
        loadingFlow,
        _errorMessage,
        _activeViewerIndex,
        _activeProfile,
        _profiles
    ) { loadingMeta, error, viewerIdx, activeProf, profileList ->
        StateBundle(
            loading = loadingMeta.loading,
            isOfflineMode = loadingMeta.isOfflineMode,
            updateCacheSizeMb = loadingMeta.updateCacheSizeMb,
            isBlurMedia = loadingMeta.isBlurMedia,
            error = error,
            viewerIdx = viewerIdx,
            activeProf = activeProf,
            profileList = profileList
        )
    }

    val uiState: StateFlow<GalleryUiState> = combine(
        queryAndBundleFlow,
        appStateFlow,
        displayPrefsFlow,
        creatorBundleFlow
    ) { computed, stateBundle, displayPrefs, creatorBundle ->
        GalleryUiState(
            items = computed.items,
            filteredItems = computed.filteredItems,
            availablePlatforms = computed.availablePlatforms,
            selectedMediaFilter = computed.selectedMediaFilter,
            sortOrder = computed.sortOrder,
            gridAspect = displayPrefs.gridAspect,
            isLocalOnly = computed.isLocalOnly,
            selectedPlatform = computed.selectedPlatform,
            searchQuery = computed.searchQuery,
            isLoading = stateBundle.loading,
            isOfflineMode = stateBundle.isOfflineMode,
            errorMessage = stateBundle.error,
            activeViewerIndex = stateBundle.viewerIdx,
            serverUrl = stateBundle.activeProf.url,
            profiles = stateBundle.profileList,
            activeProfile = stateBundle.activeProf,
            favoriteIds = displayPrefs.favoriteIds,
            autoCacheFavorites = displayPrefs.autoCache,
            isBlurMedia = stateBundle.isBlurMedia,
            cacheSizeMb = displayPrefs.cacheSizeMb,
            updateCacheSizeMb = stateBundle.updateCacheSizeMb,
            updateState = displayPrefs.updateState,
            creatorGroups = creatorBundle.groups,
            creatorSortOption = creatorBundle.sortOption
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GalleryUiState(
            isLoading = true,
            serverUrl = profilePrefs.getActiveProfile().url,
            profiles = profilePrefs.getProfiles(),
            activeProfile = profilePrefs.getActiveProfile(),
            favoriteIds = profilePrefs.getFavoriteIds(),
            autoCacheFavorites = profilePrefs.getAutoCacheFavorites(),
            isBlurMedia = profilePrefs.getBlurMedia()
        )
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            mediaCacheManager.initializeCacheIndex()
            val cached = mediaCacheManager.loadArchiveIndex(initialProfile.id)
            if (cached.isNotEmpty() && _rawItems.value.isEmpty()) {
                _rawItems.value = cached
            }
            _cacheSizeMb.value = mediaCacheManager.getCacheSizeBytesAsync() / (1024f * 1024f)
            _updateCacheSizeMb.value = mediaCacheManager.getUpdateCacheSizeBytesAsync() / (1024f * 1024f)
        }
        loadArchives()
        verifyActiveSession()
        checkForUpdates(silent = true)
        registerNetworkRetryCallback()
    }

    private fun registerNetworkRetryCallback() {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (_failedSharedLinks.value.isNotEmpty()) {
                    retryAllFailedSharedLinks(silent = true)
                }
            }
        }
        networkCallback = callback
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
        } catch (_: Exception) {
            networkCallback = null
        }
    }

    override fun onCleared() {
        super.onCleared()
        networkCallback?.let { cb ->
            val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            try {
                cm?.unregisterNetworkCallback(cb)
            } catch (_: Exception) {}
        }
        networkCallback = null
    }

    private val _downloadTasks = MutableStateFlow<Map<String, DownloadTaskInfo>>(emptyMap())
    val downloadTasks: StateFlow<Map<String, DownloadTaskInfo>> = _downloadTasks.asStateFlow()

    private val _downloadingToDeviceIds = MutableStateFlow<Set<Long>>(emptySet())
    val downloadingToDeviceIds: StateFlow<Set<Long>> = _downloadingToDeviceIds.asStateFlow()

    private val _downloadedToDeviceIds = MutableStateFlow<Set<Long>>(emptySet())
    val downloadedToDeviceIds: StateFlow<Set<Long>> = _downloadedToDeviceIds.asStateFlow()

    fun getTaskForMedia(archiveId: Long, mediaIndex: Int): DownloadTaskInfo? {
        val key = "${archiveId}_${mediaIndex}"
        return _downloadTasks.value[key]
    }

    fun startMediaDownload(archiveId: Long, mediaIndex: Int) {
        val key = "${archiveId}_${mediaIndex}"
        val cur = _downloadTasks.value.toMutableMap()
        cur[key] = DownloadTaskInfo(
            key = key,
            id = archiveId,
            mediaIndex = mediaIndex,
            status = "downloading",
            percent = 0f
        )
        _downloadTasks.value = cur
        viewModelScope.launch {
            val res = repository.startMediaDownload(archiveId, mediaIndex)
            if (res.isFailure) {
                val curMap = _downloadTasks.value.toMutableMap()
                curMap.remove(key)
                _downloadTasks.value = curMap
            } else {
                pollDownloadStatus()
                checkAndStartPolling()
            }
        }
    }

    fun cancelMediaDownload(archiveId: Long, mediaIndex: Int) {
        val key = "${archiveId}_${mediaIndex}"
        val cur = _downloadTasks.value.toMutableMap()
        cur.remove(key)
        _downloadTasks.value = cur
        viewModelScope.launch {
            repository.cancelMediaDownload(archiveId, mediaIndex)
            pollDownloadStatus()
        }
    }

    suspend fun pollDownloadStatus() {
        repository.fetchDownloadStatus().onSuccess { resp ->
            val prevTasks = _downloadTasks.value
            _downloadTasks.value = resp.tasks
            val completedArchiveIds = resp.tasks.entries
                .filter { (k, t) -> t.status == "completed" && prevTasks[k]?.status != "completed" }
                .map { (_, t) -> t.id }
                .distinct()
            if (completedArchiveIds.isNotEmpty()) {
                val updatedMap = mutableMapOf<Long, ArchiveItem>()
                for (aid in completedArchiveIds) {
                    repository.fetchArchiveDetail(aid).onSuccess { detail ->
                        loadedDetailIds.add(aid)
                        updatedMap[aid] = detail
                    }
                }
                if (updatedMap.isNotEmpty()) {
                    _rawItems.value = _rawItems.value.map { updatedMap[it.id] ?: it }
                }
            }
        }
    }

    fun setCreatorSortOption(option: CreatorSortOption) {
        _creatorSortOption.value = option
    }

    private fun checkAndStartPolling() {
        val hasActiveTasks = _downloadTasks.value.values.any { it.status == "downloading" || it.status == "queued" || it.status == "started" }
        val anyDownloading = _rawItems.value.any { it.downloadingLocal } || hasActiveTasks
        if (anyDownloading && (pollJob == null || pollJob?.isActive == false)) {
            pollJob = viewModelScope.launch {
                while (true) {
                    delay(1500)
                    pollDownloadStatus()
                    val tasksActive = _downloadTasks.value.values.any {
                        it.status == "downloading" || it.status == "queued" || it.status == "started"
                    }
                    if (!tasksActive) {
                        val downloadingIds = _rawItems.value.filter { it.downloadingLocal }.map { it.id }
                        if (downloadingIds.isEmpty()) {
                            return@launch
                        }
                        val refreshedMap = mutableMapOf<Long, ArchiveItem>()
                        for (aid in downloadingIds) {
                            repository.fetchArchiveDetail(aid).onSuccess { detail ->
                                loadedDetailIds.add(aid)
                                refreshedMap[aid] = detail
                            }
                        }
                        if (refreshedMap.isNotEmpty()) {
                            _rawItems.value = _rawItems.value.map { refreshedMap[it.id] ?: it }
                        }
                        if (!_rawItems.value.any { it.downloadingLocal }) {
                            return@launch
                        }
                    }
                }
            }
        }
    }

    private fun mergePreservingDetails(newList: List<ArchiveItem>): List<ArchiveItem> {
        val prevById = _rawItems.value.associateBy { it.id }
        return newList.map { item ->
            val prev = prevById[item.id]
            if (
                prev != null &&
                item.mediaItems.isEmpty() &&
                loadedDetailIds.contains(item.id) &&
                prev.updatedAt == item.updatedAt &&
                prev.mediaCount == item.mediaCount
            ) {
                item.copy(mediaItems = prev.mediaItems)
            } else {
                item
            }
        }
    }

    suspend fun ensureArchiveDetailsNow(rowId: Long): ArchiveItem? {
        val existing = _rawItems.value.firstOrNull { it.id == rowId }
        if (existing != null && (existing.mediaItems.isNotEmpty() || loadedDetailIds.contains(rowId))) {
            return existing
        }
        val fetched = repository.fetchArchiveDetail(rowId).getOrNull() ?: return existing
        loadedDetailIds.add(rowId)
        val current = _rawItems.value
        val idx = current.indexOfFirst { it.id == rowId }
        if (idx >= 0) {
            val mutable = current.toMutableList()
            mutable[idx] = fetched
            _rawItems.value = mutable
        }
        return fetched
    }

    fun ensureArchiveDetails(rowId: Long) {
        if (loadedDetailIds.contains(rowId) || !detailRequests.add(rowId)) return
        viewModelScope.launch {
            try {
                ensureArchiveDetailsNow(rowId)
            } finally {
                detailRequests.remove(rowId)
            }
        }
    }

    fun loadArchives() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val profileId = _activeProfile.value.id
            launch { pollDownloadStatus() }
            repository.fetchArchives()
                .onSuccess { list ->
                    val merged = mergePreservingDetails(list.sortedByDescending { it.id })
                    _rawItems.value = merged
                    _isOfflineMode.value = false
                    _isLoading.value = false
                    mediaCacheManager.saveArchiveIndex(profileId, merged)
                    refreshCacheSize()
                    checkAndStartPolling()
                    if (_failedSharedLinks.value.isNotEmpty()) {
                        retryAllFailedSharedLinks(silent = true)
                    }
                }
                .onFailure { error ->
                    val cached = if (_rawItems.value.isNotEmpty()) {
                        _rawItems.value
                    } else {
                        mediaCacheManager.loadArchiveIndex(profileId)
                    }
                    if (cached.isNotEmpty()) {
                        _rawItems.value = cached
                        _isOfflineMode.value = true
                        _errorMessage.value = null
                    } else {
                        _isOfflineMode.value = false
                        _errorMessage.value = error.localizedMessage ?: "Failed to connect to archie server"
                    }
                    _isLoading.value = false
                }
        }
    }

    // ------------------------------------------------------------------
    // Favorites & Offline Caching
    // ------------------------------------------------------------------

    fun isFavorite(id: Long): Boolean {
        return _favoriteIds.value.contains(id)
    }

    fun toggleFavorite(id: Long) {
        val isNowFav = profilePrefs.toggleFavorite(id)
        val updatedSet = profilePrefs.getFavoriteIds()
        _favoriteIds.value = updatedSet

        if (isNowFav && _autoCacheFavorites.value) {
            viewModelScope.launch {
                val item = ensureArchiveDetailsNow(id) ?: _rawItems.value.firstOrNull { it.id == id }
                if (item != null) {
                    mediaCacheManager.cacheItemMedia(repository.getBaseUrl(), item, repository.getAuthToken())
                    refreshCacheSize()
                }
            }
        } else if (!isNowFav) {
            viewModelScope.launch {
                mediaCacheManager.removeCachedItem(id)
                refreshCacheSize()
            }
        }
    }

    fun toggleFavoritesOnly() {
        if (_selectedMediaFilter.value == MediaFilter.FAVORITES) {
            setMediaFilter(MediaFilter.ALL)
        } else {
            setMediaFilter(MediaFilter.FAVORITES)
        }
    }

    fun toggleAutoCacheFavorites() {
        val next = !_autoCacheFavorites.value
        profilePrefs.setAutoCacheFavorites(next)
        _autoCacheFavorites.value = next
    }

    fun toggleBlurMedia() {
        val next = !_isBlurMedia.value
        profilePrefs.setBlurMedia(next)
        _isBlurMedia.value = next
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            _cacheSizeMb.value = mediaCacheManager.getCacheSizeBytesAsync() / (1024f * 1024f)
            _updateCacheSizeMb.value = mediaCacheManager.getUpdateCacheSizeBytesAsync() / (1024f * 1024f)
        }
    }

    fun clearMediaCache() {
        viewModelScope.launch(Dispatchers.IO) {
            mediaCacheManager.clearCache()
            refreshCacheSize()
        }
    }

    fun clearUpdateCache() {
        viewModelScope.launch(Dispatchers.IO) {
            mediaCacheManager.clearUpdateCache()
            refreshCacheSize()
        }
    }

    // ------------------------------------------------------------------
    // OTA In-App Updates
    // ------------------------------------------------------------------

    fun checkForUpdates(silent: Boolean = false) {
        if (!silent) _updateState.value = UpdateState.Checking
        viewModelScope.launch {
            repository.fetchAppVersion()
                .onSuccess { info ->
                    if (info.versionCode > BuildConfig.VERSION_CODE) {
                        _updateState.value = UpdateState.Available(info)
                    } else {
                        if (!silent) _updateState.value = UpdateState.UpToDate
                    }
                }
                .onFailure { error ->
                    if (!silent) {
                        _updateState.value = UpdateState.Error(error.localizedMessage ?: "Failed to check for updates")
                    }
                }
        }
    }

    fun downloadAndInstallUpdate(context: Context) {
        val current = _updateState.value
        when (current) {
            is UpdateState.ReadyToInstall -> {
                installApk(context, current.apkFile)
            }
            is UpdateState.Available -> {
                val versionInfo = current.version
                viewModelScope.launch {
                    _updateState.value = UpdateState.Downloading(0f)
                    mediaCacheManager.clearUpdateCache()
                    val updatesDir = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }
                    val apkFile = File(updatesDir, "archie-v${versionInfo.versionName}.apk")
                    repository.downloadApk(versionInfo.apkUrl, apkFile) { progress ->
                        _updateState.value = UpdateState.Downloading(progress)
                    }.onSuccess { file ->
                        refreshCacheSize()
                        _updateState.value = UpdateState.ReadyToInstall(file)
                        installApk(context, file)
                    }.onFailure { error ->
                        refreshCacheSize()
                        _updateState.value = UpdateState.Error(error.localizedMessage ?: "Failed to download update")
                    }
                }
            }
            else -> return
        }
    }

    fun installApk(context: Context, apkFile: File) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                val permissionIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(permissionIntent)
                return
            }

            val contentUri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
                putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            _updateState.value = UpdateState.Error("Failed to launch installer: ${e.message}")
        }
    }

    fun dismissUpdateBanner() {
        _updateState.value = UpdateState.Idle
    }

    // ------------------------------------------------------------------
    // Profiles
    // ------------------------------------------------------------------

    fun getAuthToken(): String = _activeProfile.value.token

    fun switchProfile(profileId: String) {
        val found = _profiles.value.firstOrNull { it.id == profileId } ?: return
        profilePrefs.setActiveProfileId(found.id)
        _activeProfile.value = found
        _isOfflineMode.value = false
        repository.updateBaseUrl(found.url)
        repository.updateAuthToken(found.token)
        viewModelScope.launch {
            _rawItems.value = mediaCacheManager.loadArchiveIndex(found.id)
            loadArchives()
            checkForUpdates(silent = true)
        }
    }

    fun addOrUpdateProfile(name: String, url: String, token: String = "", profileId: String? = null) {
        val sanitizedUrl = url.trim().trimEnd('/')
        val sanitizedName = name.trim().ifBlank { "Profile" }
        val sanitizedToken = token.trim()
        if (sanitizedUrl.isBlank()) return

        val currentList = _profiles.value.toMutableList()
        val targetId = profileId ?: UUID.randomUUID().toString()

        val existingIndex = currentList.indexOfFirst { it.id == targetId }
        val existing = if (existingIndex >= 0) currentList[existingIndex] else null
        val updatedProfile = ServerProfile(
            id = targetId,
            name = sanitizedName,
            url = sanitizedUrl,
            token = sanitizedToken.ifBlank { existing?.token ?: "" },
            userEmail = existing?.userEmail ?: "",
            userName = existing?.userName ?: "",
            userRole = existing?.userRole ?: ""
        )

        if (existingIndex >= 0) {
            currentList[existingIndex] = updatedProfile
        } else {
            currentList.add(updatedProfile)
        }

        profilePrefs.saveProfiles(currentList)
        _profiles.value = currentList

        switchProfile(targetId)
    }

    fun deleteProfile(profileId: String) {
        if (_profiles.value.size <= 1) return
        val updated = _profiles.value.filterNot { it.id == profileId }
        profilePrefs.saveProfiles(updated)
        _profiles.value = updated

        if (_activeProfile.value.id == profileId) {
            switchProfile(updated.first().id)
        }
    }

    fun handleOAuthCallback(
        token: String,
        email: String,
        name: String,
        role: String,
        error: String,
        picture: String = "",
        onResult: (String) -> Unit
    ) {
        if (error.isNotBlank()) {
            pendingSharedSubmitPayload = null
            onResult("Sign in failed: $error")
            return
        }
        val cleanToken = token.trim()
        if (cleanToken.isBlank()) {
            pendingSharedSubmitPayload = null
            onResult("Sign in failed: missing session token")
            return
        }
        val active = _activeProfile.value
        val updatedProfile = active.copy(
            token = cleanToken,
            userEmail = email.trim(),
            userName = name.trim(),
            userPicture = picture.trim(),
            userRole = role.trim()
        )
        val currentList = _profiles.value.map {
            if (it.id == active.id) updatedProfile else it
        }
        profilePrefs.saveProfiles(currentList)
        _profiles.value = currentList
        _activeProfile.value = updatedProfile
        repository.updateAuthToken(cleanToken)
        loadArchives()
        val label = name.ifBlank { email }.ifBlank { "Passport" }
        onResult("Signed in as $label")
        val pendingPayload = pendingSharedSubmitPayload
        if (!pendingPayload.isNullOrBlank()) {
            val pendingCount = pendingSharedSubmitCount
            pendingSharedSubmitPayload = null
            pendingSharedSubmitCount = 1
            submitPayload(pendingPayload, pendingCount, onResult)
        }
    }

    private fun clearExpiredSession() {
        val active = _activeProfile.value
        if (active.token.isBlank()) return
        val cleared = active.copy(token = "")
        val currentList = _profiles.value.map {
            if (it.id == active.id) cleared else it
        }
        profilePrefs.saveProfiles(currentList)
        _profiles.value = currentList
        _activeProfile.value = cleared
        repository.updateAuthToken("")
    }

    fun verifyActiveSession() {
        if (_activeProfile.value.token.isBlank()) return
        viewModelScope.launch {
            repository.fetchAuthStatus()
                .onSuccess { status ->
                    if (!status.authenticated) {
                        clearExpiredSession()
                    } else if (status.user != null) {
                        val active = _activeProfile.value
                        val u = status.user
                        val updated = active.copy(
                            userEmail = u.email.ifBlank { active.userEmail }.trim(),
                            userName = u.name.ifBlank { active.userName }.trim(),
                            userPicture = u.picture.ifBlank { active.userPicture }.trim(),
                            userRole = u.role.ifBlank { status.role.ifBlank { active.userRole } }.trim()
                        )
                        if (updated != active) {
                            val currentList = _profiles.value.map {
                                if (it.id == active.id) updated else it
                            }
                            profilePrefs.saveProfiles(currentList)
                            _profiles.value = currentList
                            _activeProfile.value = updated
                        }
                    }
                }
        }
    }

    fun signOutActiveProfile() {
        val active = _activeProfile.value
        val cleared = active.copy(token = "", userEmail = "", userName = "", userPicture = "", userRole = "")
        val currentList = _profiles.value.map {
            if (it.id == active.id) cleared else it
        }
        profilePrefs.saveProfiles(currentList)
        _profiles.value = currentList
        _activeProfile.value = cleared
        repository.updateAuthToken("")
        viewModelScope.launch(Dispatchers.IO) {
            mediaCacheManager.clearCache()
            _rawItems.value = emptyList()
            _isOfflineMode.value = false
            refreshCacheSize()
        }
        loadArchives()
    }

    private fun triggerFilterLoading() {
        viewModelScope.launch {
            _isFilterTransitioning.value = true
            delay(100)
            _isFilterTransitioning.value = false
        }
    }

    fun setMediaFilter(filter: MediaFilter) {
        if (_selectedMediaFilter.value != filter) {
            triggerFilterLoading()
            _selectedMediaFilter.value = filter
        }
    }

    fun toggleSortOrder() {
        triggerFilterLoading()
        _sortOrder.value = if (_sortOrder.value == SortOrder.NEWEST) SortOrder.OLDEST else SortOrder.NEWEST
    }

    fun setSortOrder(order: SortOrder) {
        if (_sortOrder.value != order) {
            triggerFilterLoading()
            _sortOrder.value = order
        }
    }

    fun setGridAspect(aspect: GridAspect) {
        if (_gridAspect.value != aspect) {
            _gridAspect.value = aspect
            profilePrefs.setGridAspect(aspect.storageValue)
        }
    }

    fun toggleLocalOnly() {
        triggerFilterLoading()
        _isLocalOnly.value = !_isLocalOnly.value
    }

    fun setLocalOnly(enabled: Boolean) {
        if (_isLocalOnly.value != enabled) {
            triggerFilterLoading()
            _isLocalOnly.value = enabled
        }
    }

    fun setPlatform(platform: String?) {
        if (_selectedPlatform.value != platform) {
            triggerFilterLoading()
            _selectedPlatform.value = platform
        }
    }

    fun ensureThumbnail(rowId: Long) {
        if (!thumbnailRequests.add(rowId)) return
        viewModelScope.launch {
            repository.fetchThumbnail(rowId)
                .onSuccess { thumbnailUrl ->
                    if (thumbnailUrl.isNotBlank()) {
                        val current = _rawItems.value
                        val idx = current.indexOfFirst { it.id == rowId }
                        if (idx >= 0 && current[idx].thumbnailUrl != thumbnailUrl) {
                            val mutable = current.toMutableList()
                            mutable[idx] = current[idx].copy(thumbnailUrl = thumbnailUrl)
                            _rawItems.value = mutable
                        }
                    }
                }
            thumbnailRequests.remove(rowId)
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openViewer(index: Int) {
        _activeViewerIndex.value = index
        uiState.value.filteredItems.getOrNull(index)?.let { item ->
            ensureArchiveDetails(item.id)
        }
    }

    fun closeViewer() {
        _activeViewerIndex.value = null
    }

    fun requestLocalDownload(rowId: Long) {
        viewModelScope.launch {
            _rawItems.value = _rawItems.value.map {
                if (it.id == rowId) it.copy(downloadingLocal = true) else it
            }
            repository.triggerLocalDownload(rowId)
            delay(1000)
            repository.fetchArchives().onSuccess { list ->
                _rawItems.value = mergePreservingDetails(list.sortedByDescending { it.id })
                checkAndStartPolling()
            }
        }
    }

    fun downloadToDevice(rowId: Long, onResult: (String) -> Unit = {}) {
        if (_downloadingToDeviceIds.value.contains(rowId)) return
        _downloadingToDeviceIds.value = _downloadingToDeviceIds.value + rowId
        viewModelScope.launch {
            try {
                val item = ensureArchiveDetailsNow(rowId)
                    ?: _rawItems.value.firstOrNull { it.id == rowId }
                if (item == null) {
                    onResult("Archive not found")
                    return@launch
                }

                mediaCacheManager.downloadItemToDevice(
                    baseUrl = repository.getBaseUrl(),
                    item = item,
                    authToken = repository.getAuthToken()
                ).onSuccess { count ->
                    _downloadedToDeviceIds.value = _downloadedToDeviceIds.value + rowId
                    val msg = if (count == 1) "Saved to device" else "Saved $count files to device"
                    onResult(msg)
                }.onFailure { err ->
                    onResult(err.message ?: "Failed to download to device")
                }
            } finally {
                _downloadingToDeviceIds.value = _downloadingToDeviceIds.value - rowId
            }
        }
    }

    fun handleSharedText(sharedText: String, onResult: (String) -> Unit) {
        val urlRegex = Regex("https?://[\\w\\d:#@%/;$()~_?\\+-=\\\\.&]+")
        val matches = urlRegex.findAll(sharedText)
            .map { it.value.trimEnd('.', ',', ')', ']', '}', ';', '!', '"', '\'') }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()

        val submitPayload = if (matches.isNotEmpty()) {
            matches.joinToString("\n")
        } else {
            sharedText.trim()
        }

        if (submitPayload.isBlank()) return

        val itemsToQueue = if (matches.isNotEmpty()) matches else listOf(submitPayload)
        submitPayload(submitPayload, matches.size.coerceAtLeast(1), onResult, itemsToQueue)
    }

    private fun submitPayload(
        submitPayload: String,
        matchCount: Int,
        onResult: (String) -> Unit,
        itemsToQueue: List<String> = submitPayload.lines().filter { it.isNotBlank() }
    ) {
        viewModelScope.launch {
            repository.submitUrl(submitPayload)
                .onSuccess {
                    val count = if (matchCount > 1) " ($matchCount links)" else ""
                    onResult("Queued for download & archive$count")
                    delay(1500)
                    loadArchives()
                }
                .onFailure { err ->
                    if (err is UnauthorizedException) {
                        clearExpiredSession()
                        pendingSharedSubmitPayload = submitPayload
                        pendingSharedSubmitCount = matchCount
                        val base = _activeProfile.value.url.trim().trimEnd('/')
                        val loginUrl = "$base/api/auth/login?appRedirect=archie%3A%2F%2Fauth%2Fcallback"
                        onResult("Session expired, refreshing Passport sign-in...")
                        _reauthUrl.tryEmit(loginUrl)
                    } else {
                        val reason = err.localizedMessage?.takeIf { it.isNotBlank() } ?: "Server offline"
                        _failedSharedLinks.value = profilePrefs.enqueueFailedSharedLinks(itemsToQueue, reason)
                        onResult("Saved to Pending Links ($reason)")
                    }
                }
        }
    }

    fun retryFailedSharedLink(id: String, onResult: ((String) -> Unit)? = null) {
        val target = _failedSharedLinks.value.firstOrNull { it.id == id } ?: return
        if (_isRetryingFailedLinks.value) return
        viewModelScope.launch {
            _isRetryingFailedLinks.value = true
            try {
                repository.submitUrl(target.url)
                    .onSuccess {
                        val updated = _failedSharedLinks.value.filterNot { it.id == id }
                        profilePrefs.saveFailedSharedLinks(updated)
                        _failedSharedLinks.value = updated
                        onResult?.invoke("Link sent & archived")
                        delay(1000)
                        loadArchives()
                    }
                    .onFailure { err ->
                        if (err is UnauthorizedException) {
                            clearExpiredSession()
                            val base = _activeProfile.value.url.trim().trimEnd('/')
                            _reauthUrl.tryEmit("$base/api/auth/login?appRedirect=archie%3A%2F%2Fauth%2Fcallback")
                            onResult?.invoke("Session expired — please sign in")
                        } else {
                            val reason = err.localizedMessage?.takeIf { it.isNotBlank() } ?: "Server offline"
                            val now = System.currentTimeMillis()
                            val updated = _failedSharedLinks.value.map {
                                if (it.id == id) it.copy(errorReason = reason, lastTriedAtMillis = now) else it
                            }
                            profilePrefs.saveFailedSharedLinks(updated)
                            _failedSharedLinks.value = updated
                            onResult?.invoke("Retry failed: $reason")
                        }
                    }
            } finally {
                _isRetryingFailedLinks.value = false
            }
        }
    }

    fun retryAllFailedSharedLinks(silent: Boolean = false, onResult: ((String) -> Unit)? = null) {
        val snapshot = _failedSharedLinks.value
        if (snapshot.isEmpty() || _isRetryingFailedLinks.value) return
        viewModelScope.launch {
            _isRetryingFailedLinks.value = true
            var sentCount = 0
            try {
                for (item in snapshot) {
                    val result = repository.submitUrl(item.url)
                    if (result.isSuccess) {
                        sentCount++
                        val updated = _failedSharedLinks.value.filterNot { it.id == item.id }
                        profilePrefs.saveFailedSharedLinks(updated)
                        _failedSharedLinks.value = updated
                    } else {
                        val err = result.exceptionOrNull()
                        if (err is UnauthorizedException) {
                            if (!silent) {
                                clearExpiredSession()
                                val base = _activeProfile.value.url.trim().trimEnd('/')
                                _reauthUrl.tryEmit("$base/api/auth/login?appRedirect=archie%3A%2F%2Fauth%2Fcallback")
                                onResult?.invoke("Session expired — please sign in")
                            }
                            break
                        }
                        val reason = err?.localizedMessage?.takeIf { it.isNotBlank() } ?: "Server offline"
                        val now = System.currentTimeMillis()
                        val updated = _failedSharedLinks.value.map {
                            if (it.id == item.id) it.copy(errorReason = reason, lastTriedAtMillis = now) else it
                        }
                        profilePrefs.saveFailedSharedLinks(updated)
                        _failedSharedLinks.value = updated
                        // Stop early if the server itself is unreachable
                        if (err is IOException) {
                            break
                        }
                    }
                }
                if (sentCount > 0) {
                    onResult?.invoke("Synced $sentCount pending link${if (sentCount == 1) "" else "s"}")
                    delay(1000)
                    loadArchives()
                } else if (!silent) {
                    onResult?.invoke("Could not sync pending links — server still unreachable")
                }
            } finally {
                _isRetryingFailedLinks.value = false
            }
        }
    }

    fun deleteFailedSharedLink(id: String) {
        val updated = _failedSharedLinks.value.filterNot { it.id == id }
        profilePrefs.saveFailedSharedLinks(updated)
        _failedSharedLinks.value = updated
    }

    fun clearAllFailedSharedLinks() {
        profilePrefs.saveFailedSharedLinks(emptyList())
        _failedSharedLinks.value = emptyList()
    }

    fun deleteLocalMedia(rowId: Long) {
        viewModelScope.launch {
            repository.deleteLocalMedia(rowId)
            delay(500)
            loadArchives()
        }
    }

    private data class ComputedLibrary(
        val items: List<ArchiveItem>,
        val filteredItems: List<ArchiveItem>,
        val availablePlatforms: List<String>,
        val selectedMediaFilter: MediaFilter,
        val sortOrder: SortOrder,
        val isLocalOnly: Boolean,
        val selectedPlatform: String?,
        val searchQuery: String
    )

    private data class DisplayPrefsBundle(
        val gridAspect: GridAspect,
        val favoriteIds: Set<Long>,
        val autoCache: Boolean,
        val cacheSizeMb: Float,
        val updateState: UpdateState
    )

    private data class FilterBundle(
        val raw: List<ArchiveItem>,
        val filter: MediaFilter,
        val sortOrder: SortOrder,
        val localOnly: Boolean,
        val platform: String?
    )

    private data class LoadingAndMeta(
        val loading: Boolean,
        val isOfflineMode: Boolean,
        val updateCacheSizeMb: Float,
        val isBlurMedia: Boolean
    )

    private data class StateBundle(
        val loading: Boolean,
        val isOfflineMode: Boolean,
        val updateCacheSizeMb: Float,
        val isBlurMedia: Boolean,
        val error: String?,
        val viewerIdx: Int?,
        val activeProf: ServerProfile,
        val profileList: List<ServerProfile>
    )

    private data class CreatorBundle(
        val groups: List<CreatorGroup>,
        val sortOption: CreatorSortOption
    )
}
