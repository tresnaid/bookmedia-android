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
import com.bookmedia.gallery.BookmediaApplication
import com.bookmedia.gallery.BuildConfig
import com.bookmedia.gallery.data.BookmediaRepository
import com.bookmedia.gallery.data.DownloadTaskInfo
import com.bookmedia.gallery.data.FetchArchivesResult
import com.bookmedia.gallery.data.MediaCacheManager
import com.bookmedia.gallery.data.PendingSharedLink
import com.bookmedia.gallery.data.ProfilePreferences
import com.bookmedia.gallery.data.ServerProfile
import com.bookmedia.gallery.data.UnauthorizedException
import com.bookmedia.gallery.data.UrlExtractor
import com.bookmedia.gallery.model.AppVersionInfo
import com.bookmedia.gallery.model.ArchiveItem
import com.bookmedia.gallery.model.CreatorGroup
import com.bookmedia.gallery.model.CreatorSortOption
import com.bookmedia.gallery.model.MediaFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
import java.net.URLEncoder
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
    val isLoading: Boolean = false,
    val isOfflineMode: Boolean = false,
    val errorMessage: String? = null,
    val activeViewerIndex: Int? = null,
    val serverUrl: String = ProfilePreferences.DEFAULT_URL,
    val profiles: List<ServerProfile> = emptyList(),
    val activeProfile: ServerProfile? = null,
    val favoriteIds: Set<Long> = emptySet(),
    val cachedItemIds: Set<Long> = emptySet(),
    val cacheVersion: Int = 0,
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
    private val appInstance = application as? BookmediaApplication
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
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    private val _isLoading = MutableStateFlow(false)
    private val _isOfflineMode = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _activeViewerIndex = MutableStateFlow<Int?>(null)

    private val _profiles = MutableStateFlow(profilePrefs.getProfiles())
    private val _activeProfile = MutableStateFlow(profilePrefs.getActiveProfile())
    private val _isFilterTransitioning = MutableStateFlow(false)
    private var pollJob: Job? = null
    @Volatile private var isInForeground = true

    private val _favoriteIds = MutableStateFlow(profilePrefs.getFavoriteIds())
    private val _autoCacheFavorites = MutableStateFlow(profilePrefs.getAutoCacheFavorites())
    private val _isBlurMedia = MutableStateFlow(profilePrefs.getBlurMedia())
    private val _cacheSizeMb = MutableStateFlow(0f)
    private val _updateCacheSizeMb = MutableStateFlow(0f)
    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    private val _creatorSortOption = MutableStateFlow(CreatorSortOption.ALBUMS_DESC)
    private val detailRequests = mutableSetOf<Long>()
    private val loadedDetailIds = mutableSetOf<Long>()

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
        _activeProfile,
        mediaCacheManager.cachedItemIds
    ) { raw, activeProf, _ ->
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
        _favoriteIds,
        mediaCacheManager.cachedItemIds
    ) { bundle, query, favIds, cachedIds ->
        val cleanQuery = query.trim().lowercase()
        val raw = bundle.raw.filter { it.status.equals("archived", ignoreCase = true) }
        val mediaFilter = bundle.filter
        val sortOrder = bundle.sortOrder
        val localOnly = bundle.localOnly
        val platform = bundle.platform

        val platforms = raw.map { it.platform.lowercase() }.filter { it.isNotBlank() }.distinct().sorted()

        val filtered = raw.filter { item ->
            val matchesLocal = !localOnly || cachedIds.contains(item.id)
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
            selectedPlatform = platform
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
        creatorBundleFlow,
        combine(mediaCacheManager.cachedItemIds, mediaCacheManager.cacheVersion) { ids, ver -> ids to ver }
    ) { computed, stateBundle, displayPrefs, creatorBundle, cacheState ->
        GalleryUiState(
            items = computed.items,
            filteredItems = computed.filteredItems,
            availablePlatforms = computed.availablePlatforms,
            selectedMediaFilter = computed.selectedMediaFilter,
            sortOrder = computed.sortOrder,
            gridAspect = displayPrefs.gridAspect,
            isLocalOnly = computed.isLocalOnly,
            selectedPlatform = computed.selectedPlatform,
            isLoading = stateBundle.loading,
            isOfflineMode = stateBundle.isOfflineMode,
            errorMessage = stateBundle.error,
            activeViewerIndex = stateBundle.viewerIdx,
            serverUrl = stateBundle.activeProf.url,
            profiles = stateBundle.profileList,
            activeProfile = stateBundle.activeProf,
            favoriteIds = displayPrefs.favoriteIds,
            cachedItemIds = cacheState.first,
            cacheVersion = cacheState.second,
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
        }
        loadArchives()
        verifyActiveSession()
        checkForUpdates(silent = true)
        registerNetworkRetryCallback()
    }

    fun setForeground(active: Boolean) {
        isInForeground = active
        if (active) {
            refreshFailedSharedLinks()
            checkAndStartPolling()
        } else {
            stopPolling()
        }
    }

    fun refreshFailedSharedLinks() {
        _failedSharedLinks.value = profilePrefs.getFailedSharedLinks()
    }

    private fun stopPolling() {
        pollJob?.cancel()
        pollJob = null
    }

    private fun registerNetworkRetryCallback() {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                refreshFailedSharedLinks()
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
        stopPolling()
        networkCallback?.let { cb ->
            val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            runCatching { cm?.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
    }

    private val _downloadTasks = MutableStateFlow<Map<String, DownloadTaskInfo>>(emptyMap())
    val downloadTasks: StateFlow<Map<String, DownloadTaskInfo>> = _downloadTasks.asStateFlow()
    private val deviceDownloadCalls = java.util.concurrent.ConcurrentHashMap<String, okhttp3.Call>()
    private val deviceDownloadJobs = java.util.concurrent.ConcurrentHashMap<String, Job>()

    private val _downloadingToDeviceIds = MutableStateFlow<Set<Long>>(emptySet())
    val downloadingToDeviceIds: StateFlow<Set<Long>> = _downloadingToDeviceIds.asStateFlow()

    private val _downloadedToDeviceIds = MutableStateFlow<Set<Long>>(emptySet())
    val downloadedToDeviceIds: StateFlow<Set<Long>> = _downloadedToDeviceIds.asStateFlow()

    private val _cachedItemSizes = MutableStateFlow<Map<Long, Long>>(emptyMap())
    val cachedItemSizes: StateFlow<Map<Long, Long>> = _cachedItemSizes.asStateFlow()

    /**
     * Streams the selected media entry directly into app-private device cache
     * (never stored permanently on server or exposed in public File Manager/Gallery).
     */
    fun startMediaDownload(archiveId: Long, mediaIndex: Int) {
        val key = "${archiveId}_${mediaIndex}"
        if (deviceDownloadJobs[key]?.isActive == true) return
        _downloadTasks.value = _downloadTasks.value + (key to DownloadTaskInfo(
            key = key,
            id = archiveId,
            mediaIndex = mediaIndex,
            status = "downloading",
            percent = 0f
        ))
        val job = viewModelScope.launch {
            try {
                val item = ensureArchiveDetailsNow(archiveId)
                    ?: _rawItems.value.firstOrNull { it.id == archiveId }
                if (item == null) {
                    _downloadTasks.value = _downloadTasks.value - key
                    return@launch
                }
                val baseUrl = repository.getBaseUrl()
                val entries = item.resolveMediaList(baseUrl, mediaCacheManager)
                val entry = entries.firstOrNull { it.index == mediaIndex }
                    ?: entries.getOrNull((mediaIndex - 1).coerceAtLeast(0))
                if (entry == null) {
                    _downloadTasks.value = _downloadTasks.value - key
                    return@launch
                }

                val result = mediaCacheManager.downloadMediaEntryToCache(
                    baseUrl = baseUrl,
                    item = item,
                    entry = entry,
                    authToken = repository.getAuthToken(),
                    onProgress = { dl, tot ->
                        val pct = if (tot > 0L) (dl * 100f / tot).coerceIn(0f, 99f) else 0f
                        _downloadTasks.value = _downloadTasks.value + (key to DownloadTaskInfo(
                            key = key,
                            id = archiveId,
                            mediaIndex = mediaIndex,
                            filename = entry.filename,
                            downloadedBytes = dl,
                            totalBytes = tot,
                            percent = pct,
                            status = "downloading"
                        ))
                    },
                    onCallCreated = { call -> deviceDownloadCalls[key] = call }
                )

                if (result.isSuccess) {
                    val savedFile = result.getOrNull()
                    _downloadTasks.value = _downloadTasks.value + (key to DownloadTaskInfo(
                        key = key,
                        id = archiveId,
                        mediaIndex = mediaIndex,
                        filename = savedFile?.name ?: entry.filename,
                        downloadedBytes = savedFile?.length() ?: 0L,
                        totalBytes = savedFile?.length() ?: 0L,
                        percent = 100f,
                        status = "completed"
                    ))
                } else {
                    _downloadTasks.value = _downloadTasks.value - key
                }
            } finally {
                deviceDownloadCalls.remove(key)
                deviceDownloadJobs.remove(key)
            }
        }
        deviceDownloadJobs[key] = job
    }

    fun cancelMediaDownload(archiveId: Long, mediaIndex: Int) {
        val key = "${archiveId}_${mediaIndex}"
        deviceDownloadCalls.remove(key)?.cancel()
        deviceDownloadJobs.remove(key)?.cancel()
        _downloadTasks.value = _downloadTasks.value - key
    }

    private suspend fun refreshArchiveDetailsBatch(ids: List<Long>) {
        if (ids.isEmpty()) return
        val fetched = coroutineScope {
            ids.distinct().map { aid ->
                async { aid to repository.fetchArchiveDetail(aid).getOrNull() }
            }.awaitAll()
        }
        val updatedMap = fetched.mapNotNull { (aid, detail) ->
            if (detail != null) {
                loadedDetailIds.add(aid)
                aid to detail
            } else {
                null
            }
        }.toMap()
        if (updatedMap.isNotEmpty()) {
            val updated = _rawItems.value.map { updatedMap[it.id] ?: it }
            _rawItems.value = updated
            mediaCacheManager.saveArchiveIndex(_activeProfile.value.id, updated)
        }
    }

    suspend fun pollDownloadStatus(): Boolean {
        val result = repository.fetchDownloadStatus()
        val resp = result.getOrNull() ?: return false
        val prevTasks = _downloadTasks.value
        val activeLocalTasks = prevTasks.filterKeys { deviceDownloadJobs.containsKey(it) }
        val completedLocalTasks = prevTasks.filter { (k, t) ->
            t.status == "completed" && !resp.tasks.containsKey(k)
        }
        _downloadTasks.value = resp.tasks + completedLocalTasks + activeLocalTasks
        val completedArchiveIds = resp.tasks.entries
            .filter { (k, t) -> t.status == "completed" && prevTasks[k]?.status != "completed" }
            .map { (_, t) -> t.id }
            .distinct()
        refreshArchiveDetailsBatch(completedArchiveIds)
        return true
    }

    fun setCreatorSortOption(option: CreatorSortOption) {
        _creatorSortOption.value = option
    }

    private fun checkAndStartPolling() {
        if (!isInForeground) return
        val hasActiveTasks = _downloadTasks.value.values.any {
            it.status == "downloading" || it.status == "queued" || it.status == "started"
        }
        val anyDownloading = _rawItems.value.any { it.downloadingLocal } || hasActiveTasks
        if (anyDownloading && pollJob?.isActive != true) {
            pollJob = viewModelScope.launch {
                var consecutiveFailures = 0
                while (isInForeground) {
                    val backoffMs = (1500L * (1L shl consecutiveFailures.coerceAtMost(3))).coerceAtMost(12000L)
                    delay(backoffMs)
                    if (!isInForeground) return@launch

                    val ok = pollDownloadStatus()
                    if (!ok) {
                        consecutiveFailures++
                        if (consecutiveFailures >= MAX_POLL_FAILURES) {
                            return@launch
                        }
                        continue
                    }
                    consecutiveFailures = 0

                    val tasksActive = _downloadTasks.value.values.any {
                        it.status == "downloading" || it.status == "queued" || it.status == "started"
                    }
                    if (!tasksActive) {
                        val downloadingIds = _rawItems.value.filter { it.downloadingLocal }.map { it.id }
                        if (downloadingIds.isEmpty()) {
                            return@launch
                        }
                        refreshArchiveDetailsBatch(downloadingIds)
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
                prev.mediaItems.isNotEmpty() &&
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
            mediaCacheManager.saveArchiveIndex(_activeProfile.value.id, mutable)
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
            val previousEtag = if (_rawItems.value.isNotEmpty()) {
                profilePrefs.getArchiveEtag(profileId).takeIf { it.isNotBlank() }
            } else {
                null
            }
            launch { pollDownloadStatus() }
            repository.fetchArchives(ifNoneMatch = previousEtag)
                .onSuccess { result ->
                    when (result) {
                        is FetchArchivesResult.NotModified -> {
                            _isOfflineMode.value = false
                            _isLoading.value = false
                            checkAndStartPolling()
                        }
                        is FetchArchivesResult.Updated -> {
                            val merged = mergePreservingDetails(result.items.sortedByDescending { it.id })
                            _rawItems.value = merged
                            _isOfflineMode.value = false
                            _isLoading.value = false
                            profilePrefs.setArchiveEtag(profileId, result.etag)
                            mediaCacheManager.saveArchiveIndex(profileId, merged)
                            checkAndStartPolling()
                        }
                    }
                    refreshFailedSharedLinks()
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

    fun toggleFavorite(id: Long) {
        val isNowFav = profilePrefs.toggleFavorite(id)
        _favoriteIds.value = profilePrefs.getFavoriteIds()

        if (isNowFav && _autoCacheFavorites.value) {
            viewModelScope.launch {
                val item = ensureArchiveDetailsNow(id) ?: _rawItems.value.firstOrNull { it.id == id }
                if (item != null) {
                    mediaCacheManager.cacheItemMedia(repository.getBaseUrl(), item, repository.getAuthToken())
                }
            }
        } else if (!isNowFav) {
            viewModelScope.launch(Dispatchers.IO) {
                mediaCacheManager.removeCachedItem(id)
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

    fun refreshCachedItemSizes() {
        viewModelScope.launch {
            _cachedItemSizes.value = mediaCacheManager.getCachedItemSizesAsync()
            refreshCacheSize()
        }
    }

    fun removeCachedMedia(itemId: Long, onResult: (String) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            mediaCacheManager.removeCachedItem(itemId)
            val updatedIds = _downloadedToDeviceIds.value - itemId
            _downloadedToDeviceIds.value = updatedIds
            _cachedItemSizes.value = _cachedItemSizes.value - itemId
            val prefix = "${itemId}_"
            _downloadTasks.value = _downloadTasks.value.filterKeys { !it.startsWith(prefix) }
            refreshCacheSize()
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                onResult("Removed from phone")
            }
        }
    }

    fun clearMediaCache() {
        viewModelScope.launch(Dispatchers.IO) {
            mediaCacheManager.clearCache()
            profilePrefs.setArchiveEtag(_activeProfile.value.id, null)
            _downloadedToDeviceIds.value = emptySet()
            _cachedItemSizes.value = emptyMap()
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
                    } else if (!silent) {
                        _updateState.value = UpdateState.UpToDate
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
        when (val current = _updateState.value) {
            is UpdateState.ReadyToInstall -> installApk(context, current.apkFile)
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
    // Profiles & OAuth
    // ------------------------------------------------------------------

    fun getAuthToken(): String = _activeProfile.value.token

    fun prepareOAuthLoginUrl(profile: ServerProfile = _activeProfile.value): String {
        val base = profile.url.trim().trimEnd('/')
        val state = profilePrefs.createOAuthState()
        val encodedState = URLEncoder.encode(state, "UTF-8")
        return "$base/api/auth/login?appRedirect=archie%3A%2F%2Fauth%2Fcallback&appState=$encodedState"
    }

    private fun resetTransientProfileState() {
        stopPolling()
        deviceDownloadCalls.values.forEach { it.cancel() }
        deviceDownloadCalls.clear()
        deviceDownloadJobs.values.forEach { it.cancel() }
        deviceDownloadJobs.clear()
        loadedDetailIds.clear()
        detailRequests.clear()
        _downloadTasks.value = emptyMap()
        _downloadingToDeviceIds.value = emptySet()
        _downloadedToDeviceIds.value = emptySet()
        _activeViewerIndex.value = null
        _selectedPlatform.value = null
        _errorMessage.value = null
    }

    fun switchProfile(profileId: String) {
        val found = _profiles.value.firstOrNull { it.id == profileId } ?: return
        resetTransientProfileState()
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
        val sameHost = existing != null && existing.url.trimEnd('/').equals(sanitizedUrl, ignoreCase = true)
        val updatedProfile = ServerProfile(
            id = targetId,
            name = sanitizedName,
            url = sanitizedUrl,
            token = sanitizedToken.ifBlank { if (sameHost) existing?.token.orEmpty() else "" },
            userEmail = if (sameHost) existing?.userEmail.orEmpty() else "",
            userName = if (sameHost) existing?.userName.orEmpty() else "",
            userPicture = if (sameHost) existing?.userPicture.orEmpty() else "",
            userRole = if (sameHost) existing?.userRole.orEmpty() else ""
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
        profilePrefs.setArchiveEtag(profileId, null)
        _profiles.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            mediaCacheManager.clearArchiveIndex(profileId)
        }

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
        returnedState: String? = null,
        onResult: (String) -> Unit
    ) {
        if (!profilePrefs.consumeAndValidateOAuthState(returnedState)) {
            profilePrefs.savePendingShareSubmission(null)
            onResult("Sign in rejected: invalid or expired login session")
            return
        }
        if (error.isNotBlank()) {
            profilePrefs.savePendingShareSubmission(null)
            onResult("Sign in failed: $error")
            return
        }
        val cleanToken = token.trim()
        if (cleanToken.isBlank()) {
            profilePrefs.savePendingShareSubmission(null)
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
        val pending = profilePrefs.consumePendingShareSubmission()
        if (pending != null) {
            submitPayload(pending.payload, pending.count, onResult)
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
        resetTransientProfileState()
        profilePrefs.saveProfiles(currentList)
        profilePrefs.setArchiveEtag(active.id, null)
        _profiles.value = currentList
        _activeProfile.value = cleared
        repository.updateAuthToken("")
        viewModelScope.launch {
            kotlinx.coroutines.withContext(Dispatchers.IO) {
                mediaCacheManager.clearCache(profileId = active.id)
            }
            _rawItems.value = emptyList()
            _isOfflineMode.value = false
            loadArchives()
        }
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

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openViewer(index: Int) {
        val currentFiltered = uiState.value.filteredItems
        val safeIndex = index.coerceIn(0, (currentFiltered.size - 1).coerceAtLeast(0))
        if (currentFiltered.isEmpty()) return
        _activeViewerIndex.value = safeIndex
        currentFiltered.getOrNull(safeIndex)?.let { item ->
            ensureArchiveDetails(item.id)
        }
    }

    fun closeViewer() {
        _activeViewerIndex.value = null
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

                mediaCacheManager.downloadItemToPrivateCache(
                    baseUrl = repository.getBaseUrl(),
                    item = item,
                    authToken = repository.getAuthToken()
                ).onSuccess { count ->
                    _downloadedToDeviceIds.value = _downloadedToDeviceIds.value + rowId
                    val msg = if (count == 1) "Saved on phone" else "Saved $count files on phone"
                    onResult(msg)
                }.onFailure { err ->
                    onResult(err.message ?: "Failed to save on phone")
                }
            } finally {
                _downloadingToDeviceIds.value = _downloadingToDeviceIds.value - rowId
            }
        }
    }

    fun handleSharedText(sharedText: String, onResult: (String) -> Unit) {
        val sharePayload = UrlExtractor.buildSharePayload(sharedText) ?: return
        submitPayload(sharePayload.payload, sharePayload.urls.size.coerceAtLeast(1), onResult, sharePayload.urls)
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
                        profilePrefs.savePendingShareSubmission(submitPayload, matchCount)
                        val loginUrl = prepareOAuthLoginUrl(_activeProfile.value)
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
                            _reauthUrl.tryEmit(prepareOAuthLoginUrl(_activeProfile.value))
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
                                _reauthUrl.tryEmit(prepareOAuthLoginUrl(_activeProfile.value))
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
                        if (err is IOException) break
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

    companion object {
        private const val MAX_POLL_FAILURES = 5
    }

    private data class ComputedLibrary(
        val items: List<ArchiveItem>,
        val filteredItems: List<ArchiveItem>,
        val availablePlatforms: List<String>,
        val selectedMediaFilter: MediaFilter,
        val sortOrder: SortOrder,
        val isLocalOnly: Boolean,
        val selectedPlatform: String?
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
