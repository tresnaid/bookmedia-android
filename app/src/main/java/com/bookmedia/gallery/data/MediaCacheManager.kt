package com.bookmedia.gallery.data

import android.content.Context
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.bookmedia.gallery.model.ArchiveItem
import com.bookmedia.gallery.model.CarouselMediaEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class MediaCacheManager(
    private val context: Context,
    sharedClient: OkHttpClient? = null
) {
    private val httpClient: OkHttpClient = sharedClient ?: OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val streamingHttpClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .readTimeout(10, TimeUnit.MINUTES)
            .build()
    }

    private val cachedItemIdSet = ConcurrentHashMap.newKeySet<Long>()
    private val _cachedItemIds = MutableStateFlow<Set<Long>>(emptySet())
    val cachedItemIds: StateFlow<Set<Long>> = _cachedItemIds.asStateFlow()

    private val _cacheVersion = MutableStateFlow(0)
    val cacheVersion: StateFlow<Int> = _cacheVersion.asStateFlow()

    private val cachedThumbnails = ConcurrentHashMap<Long, File>()
    @Volatile private var isInitialized = false

    private val cacheBaseDir: File
        get() = File(context.filesDir, "media_cache").apply { if (!exists()) mkdirs() }

    private fun publishCacheChanged() {
        _cachedItemIds.value = cachedItemIdSet.toSet()
        _cacheVersion.value = _cacheVersion.value + 1
    }

    private fun isThumbOrPreviewName(name: String): Boolean {
        val lower = name.lowercase()
        return lower == "thumb.jpg" ||
            lower == "thumb.png" ||
            lower == "thumbnail.jpg" ||
            lower == "preview.jpg" ||
            lower == "preview.webp" ||
            lower.startsWith("thumb_") ||
            lower.startsWith("preview_")
    }

    private fun isCacheableImageName(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
            lower.endsWith(".png") || lower.endsWith(".webp")
    }

    private fun isRealMediaFile(file: File): Boolean =
        file.isFile &&
            file.length() > 0L &&
            !file.name.endsWith(".tmp") &&
            !isThumbOrPreviewName(file.name) &&
            isKnownMediaExtension(file.name)

    private fun isKnownMediaExtension(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
            lower.endsWith(".png") || lower.endsWith(".webp") ||
            lower.endsWith(".gif") || lower.endsWith(".avif") ||
            lower.endsWith(".heic") || lower.endsWith(".heif") ||
            lower.endsWith(".mp4") || lower.endsWith(".mov") ||
            lower.endsWith(".webm") || lower.endsWith(".mkv") ||
            lower.endsWith(".m4v")
    }

    fun initializeCacheIndex() {
        try {
            val base = File(context.filesDir, "media_cache")
            if (!base.exists() || !base.isDirectory) {
                isInitialized = true
                publishCacheChanged()
                return
            }
            val itemDirs = base.listFiles { f -> f.isDirectory } ?: return
            for (dir in itemDirs) {
                val id = dir.name.toLongOrNull() ?: continue
                val files = dir.listFiles()?.filter { it.isFile && it.length() > 0L && !it.name.endsWith(".tmp") }
                    ?: continue
                if (files.isEmpty()) continue

                val thumb = files.firstOrNull { f ->
                    f.name == "thumb.jpg" || f.name == "thumb.png" || f.name == "thumbnail.jpg" || f.name == "preview.jpg"
                } ?: files.firstOrNull { f -> isCacheableImageName(f.name) }
                if (thumb != null) {
                    cachedThumbnails[id] = thumb
                }
                // Only mark the item as saved on phone when a real media file is present.
                if (files.any { isRealMediaFile(it) }) {
                    cachedItemIdSet.add(id)
                }
            }
        } catch (_: Exception) {
        } finally {
            isInitialized = true
            publishCacheChanged()
        }
    }

    fun getItemDir(itemId: Long): File =
        File(cacheBaseDir, itemId.toString()).apply { if (!exists()) mkdirs() }

    fun getCachedThumbnailFile(itemId: Long): File? {
        val mem = cachedThumbnails[itemId]
        if (mem != null && mem.exists() && mem.length() > 0L) return mem

        val dir = File(cacheBaseDir, itemId.toString())
        if (!dir.exists() || !dir.isDirectory) return null
        val candidates = listOf("thumb.jpg", "thumb.png", "thumbnail.jpg", "preview.jpg")
        for (name in candidates) {
            val f = File(dir, name)
            if (f.exists() && f.length() > 0L) {
                cachedThumbnails[itemId] = f
                return f
            }
        }
        val firstImage = dir.listFiles { _, name -> isCacheableImageName(name) && !name.endsWith(".tmp") }
            ?.firstOrNull { it.length() > 0L }
        if (firstImage != null) {
            cachedThumbnails[itemId] = firstImage
        }
        return firstImage
    }

    fun getCachedFile(itemId: Long, filename: String): File? {
        if (filename.isBlank()) return null
        val dir = File(cacheBaseDir, itemId.toString())
        if (!dir.exists()) return null
        val cleanName = File(filename).name
        val f = File(dir, cleanName)
        return if (f.exists() && f.length() > 0L) f else null
    }

    fun getCachedMediaFiles(itemId: Long): List<File> {
        val dir = File(cacheBaseDir, itemId.toString())
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles()
            ?.filter { isRealMediaFile(it) }
            ?.sortedBy { it.name.lowercase() }
            .orEmpty()
    }

    fun isItemCached(itemId: Long): Boolean {
        if (cachedItemIdSet.contains(itemId)) return true
        if (!isInitialized) {
            val dir = File(cacheBaseDir, itemId.toString())
            if (!dir.exists() || !dir.isDirectory) return false
            val hasMedia = dir.listFiles()?.any { isRealMediaFile(it) } == true
            if (hasMedia && cachedItemIdSet.add(itemId)) {
                publishCacheChanged()
            }
            return hasMedia
        }
        return false
    }

    suspend fun cacheItemMedia(baseUrl: String, item: ArchiveItem, authToken: String = ""): Boolean =
        downloadItemToPrivateCache(baseUrl, item, authToken).isSuccess

    private fun resolveEntryCacheFilename(item: ArchiveItem, entry: CarouselMediaEntry): String {
        val defaultExt = if (entry.isVideo) "mp4" else "jpg"
        val rawName = entry.filename.ifBlank {
            entry.url.substringBefore('?').substringBefore('#').substringAfterLast('/')
        }.ifBlank { "archie_${item.id}_${entry.index}.$defaultExt" }
        return File(rawName).name.let { name ->
            if (name.contains('.')) name else "$name.$defaultExt"
        }
    }

    private fun cacheThumbIfMissing(targetDir: File, trimmedBase: String, item: ArchiveItem, authToken: String) {
        val thumbTarget = File(targetDir, "thumb.jpg")
        if (thumbTarget.exists() && thumbTarget.length() > 0L) {
            cachedThumbnails[item.id] = thumbTarget
            return
        }
        val candidateThumbUrls = buildList {
            if (item.thumbnailUrl.isNotBlank()) add(item.thumbnailUrl)
            add("/media/${item.id}/thumb.jpg")
        }
        for (u in candidateThumbUrls) {
            val fullUrl = if (u.startsWith("http://") || u.startsWith("https://")) u else "$trimmedBase/${u.trimStart('/')}"
            if (downloadToFile(fullUrl, thumbTarget, trimmedBase, authToken)) {
                cachedThumbnails[item.id] = thumbTarget
                break
            }
        }
    }

    /**
     * Streams a single media entry directly into app-private cache storage (`filesDir/media_cache`),
     * inaccessible to external file managers or gallery apps (same model as Telegram).
     */
    suspend fun downloadMediaEntryToCache(
        baseUrl: String,
        item: ArchiveItem,
        entry: CarouselMediaEntry,
        authToken: String = "",
        onProgress: ((downloadedBytes: Long, totalBytes: Long) -> Unit)? = null,
        onCallCreated: ((Call) -> Unit)? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmedBase = baseUrl.trimEnd('/')
            val targetDir = getItemDir(item.id)
            val cleanName = resolveEntryCacheFilename(item, entry)
            val destinationFile = File(targetDir, cleanName)
            if (destinationFile.exists() && destinationFile.length() > 0L) {
                if (isRealMediaFile(destinationFile)) {
                    cachedItemIdSet.add(item.id)
                }
                publishCacheChanged()
                return@runCatching destinationFile
            }

            val downloadUrl = when {
                entry.isLocal && entry.url.startsWith("http", ignoreCase = true) -> entry.url
                trimmedBase.isNotBlank() -> "$trimmedBase/api/archives/${item.id}/device-download?index=${entry.index}"
                else -> entry.url
            }
            if (downloadUrl.isBlank()) {
                throw IllegalStateException("No download URL available")
            }

            val tempFile = File(targetDir, "$cleanName.tmp")
            val safeUrl = ArchiveItem.encodeUrlPath(downloadUrl)
            val reqBuilder = Request.Builder().url(safeUrl)
            val token = authToken.trim()
            if (token.isNotBlank() && OriginAuth.isSameOrigin(safeUrl, trimmedBase)) {
                reqBuilder.header("Authorization", "Bearer $token")
            }

            val call = streamingHttpClient.newCall(reqBuilder.build())
            onCallCreated?.invoke(call)
            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Server returned HTTP ${response.code}")
                    }
                    val body = response.body ?: throw IllegalStateException("Empty media response")
                    val contentLen = body.contentLength()
                    val expectedTotal = if (contentLen > 0L) contentLen else entry.size.coerceAtLeast(0L)
                    var downloaded = 0L
                    var lastReportAt = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            val buffer = ByteArray(32768)
                            var read: Int
                            while (input.read(buffer).also { read = it } != -1) {
                                if (call.isCanceled()) {
                                    throw CancellationException("Download canceled")
                                }
                                output.write(buffer, 0, read)
                                downloaded += read
                                if (onProgress != null) {
                                    val now = System.currentTimeMillis()
                                    if (now - lastReportAt >= 120L || (expectedTotal > 0L && downloaded >= expectedTotal)) {
                                        lastReportAt = now
                                        onProgress(downloaded, expectedTotal)
                                    }
                                }
                            }
                        }
                    }
                }
                if (!tempFile.exists() || tempFile.length() == 0L) {
                    tempFile.delete()
                    throw IllegalStateException("Downloaded file is empty")
                }
                if (destinationFile.exists()) destinationFile.delete()
                if (!tempFile.renameTo(destinationFile)) {
                    tempFile.delete()
                    throw IllegalStateException("Failed to finalize cached file")
                }
                cacheThumbIfMissing(targetDir, trimmedBase, item, authToken)
                if (isRealMediaFile(destinationFile)) {
                    cachedItemIdSet.add(item.id)
                }
                publishCacheChanged()
                destinationFile
            } catch (e: Throwable) {
                tempFile.delete()
                throw e
            }
        }
    }

    /**
     * Downloads all media entries of an archive into app-private cache storage
     * (never written to public MediaStore / File Manager folders).
     */
    suspend fun downloadItemToPrivateCache(
        baseUrl: String,
        item: ArchiveItem,
        authToken: String = "",
        onEntryProgress: ((entryIndex: Int, downloadedBytes: Long, totalBytes: Long) -> Unit)? = null
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmedBase = baseUrl.trimEnd('/')
            val targetDir = getItemDir(item.id)
            cacheThumbIfMissing(targetDir, trimmedBase, item, authToken)

            val entries = item.resolveMediaList(baseUrl, this@MediaCacheManager)
            if (entries.isEmpty()) {
                throw IllegalStateException("No media entries available")
            }

            var savedCount = 0
            for (entry in entries) {
                if (entry.url.startsWith("file://", ignoreCase = true)) {
                    val localPath = android.net.Uri.parse(entry.url).path.orEmpty()
                    val localFile = File(localPath)
                    if (isRealMediaFile(localFile)) {
                        savedCount++
                    }
                    continue
                }
                val result = downloadMediaEntryToCache(
                    baseUrl = baseUrl,
                    item = item,
                    entry = entry,
                    authToken = authToken,
                    onProgress = { dl, tot -> onEntryProgress?.invoke(entry.index, dl, tot) }
                )
                if (result.isSuccess && result.getOrNull()?.let { isRealMediaFile(it) } == true) {
                    savedCount++
                }
            }

            if (getCachedMediaFiles(item.id).isEmpty() || savedCount == 0) {
                throw IllegalStateException("Failed to save media on phone")
            }
            cachedItemIdSet.add(item.id)
            publishCacheChanged()
            savedCount
        }
    }

    private fun downloadToFile(
        urlString: String,
        destinationFile: File,
        baseUrl: String,
        authToken: String = ""
    ): Boolean {
        return try {
            val tempFile = File(destinationFile.parentFile, "${destinationFile.name}.tmp")
            val safeUrl = ArchiveItem.encodeUrlPath(urlString)
            val reqBuilder = Request.Builder().url(safeUrl)
            val token = authToken.trim()
            if (token.isNotBlank() && OriginAuth.isSameOrigin(safeUrl, baseUrl)) {
                reqBuilder.header("Authorization", "Bearer $token")
            }
            httpClient.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return false
                val body = response.body ?: return false
                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        input.copyTo(output, bufferSize = 32768)
                    }
                }
            }
            if (tempFile.exists() && tempFile.length() > 0L) {
                if (destinationFile.exists()) destinationFile.delete()
                tempFile.renameTo(destinationFile)
                true
            } else {
                tempFile.delete()
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun getCacheSizeBytesAsync(): Long = withContext(Dispatchers.IO) {
        getCacheSizeBytes()
    }

    suspend fun getUpdateCacheSizeBytesAsync(): Long = withContext(Dispatchers.IO) {
        getUpdateCacheSizeBytes()
    }

    fun getUpdateCacheSizeBytes(): Long {
        val updatesDir = File(context.cacheDir, "updates")
        if (!updatesDir.exists()) return 0L
        return updatesDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun clearUpdateCache(keepFileName: String? = null) {
        val updatesDir = File(context.cacheDir, "updates")
        if (!updatesDir.exists()) return
        updatesDir.listFiles()?.forEach { file ->
            if (keepFileName == null || file.name != keepFileName) {
                file.deleteRecursively()
            }
        }
    }

    fun getItemCacheSizeBytes(itemId: Long): Long {
        val dir = File(cacheBaseDir, itemId.toString())
        if (!dir.exists() || !dir.isDirectory) return 0L
        return dir.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.sumOf { it.length() }
    }

    suspend fun getCachedItemSizesAsync(): Map<Long, Long> = withContext(Dispatchers.IO) {
        val base = File(context.filesDir, "media_cache")
        if (!base.exists() || !base.isDirectory) return@withContext emptyMap()
        val result = mutableMapOf<Long, Long>()
        for (dir in base.listFiles { f -> f.isDirectory }.orEmpty()) {
            val id = dir.name.toLongOrNull() ?: continue
            val files = dir.listFiles()?.filter { it.isFile && it.length() > 0L && !it.name.endsWith(".tmp") }.orEmpty()
            if (files.any { isRealMediaFile(it) }) {
                result[id] = files.sumOf { it.length() }
            }
        }
        result
    }

    fun removeCachedItem(itemId: Long) {
        cachedItemIdSet.remove(itemId)
        cachedThumbnails.remove(itemId)
        val dir = File(cacheBaseDir, itemId.toString())
        if (dir.exists()) {
            dir.deleteRecursively()
        }
        publishCacheChanged()
    }

    private val indexJson = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    private fun archiveIndexFile(profileId: String): File {
        val safeId = profileId.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "default" }
        return File(context.filesDir, "archive_index_$safeId.json")
    }

    suspend fun saveArchiveIndex(profileId: String, items: List<ArchiveItem>) = withContext(Dispatchers.IO) {
        runCatching {
            val target = archiveIndexFile(profileId)
            val tmp = File(context.filesDir, "${target.name}.tmp")
            tmp.writeText(indexJson.encodeToString(items))
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        }
    }

    suspend fun loadArchiveIndex(profileId: String): List<ArchiveItem> = withContext(Dispatchers.IO) {
        runCatching {
            val target = archiveIndexFile(profileId)
            if (!target.exists() || target.length() == 0L) return@runCatching emptyList()
            indexJson.decodeFromString<List<ArchiveItem>>(target.readText())
        }.getOrDefault(emptyList())
    }

    fun clearArchiveIndex(profileId: String? = null) {
        if (profileId != null) {
            archiveIndexFile(profileId).delete()
        } else {
            context.filesDir.listFiles { _, name ->
                name.startsWith("archive_index_") && name.endsWith(".json")
            }?.forEach { it.delete() }
        }
    }

    fun getCacheSizeBytes(): Long {
        var total = 0L
        if (cacheBaseDir.exists()) {
            total += cacheBaseDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
        val imageCacheDir = File(context.cacheDir, "image_cache")
        if (imageCacheDir.exists()) {
            total += imageCacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
        val httpCacheDir = File(context.cacheDir, "http_cache")
        if (httpCacheDir.exists()) {
            total += httpCacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
        context.filesDir.listFiles { _, name ->
            name.startsWith("archive_index_") && name.endsWith(".json")
        }?.forEach { total += it.length() }
        return total
    }

    /**
     * Evicts active caches without deleting live journal directories belonging to Coil or OkHttp.
     */
    @OptIn(ExperimentalCoilApi::class)
    fun clearCache(profileId: String? = null) {
        clearArchiveIndex(profileId)
        if (profileId != null) {
            runCatching { context.imageLoader.memoryCache?.clear() }
            return
        }
        cachedItemIdSet.clear()
        cachedThumbnails.clear()
        if (cacheBaseDir.exists()) {
            cacheBaseDir.deleteRecursively()
            cacheBaseDir.mkdirs()
        }
        runCatching {
            context.imageLoader.memoryCache?.clear()
            context.imageLoader.diskCache?.clear()
        }
        runCatching {
            httpClient.cache?.evictAll()
        }
        publishCacheChanged()
    }
}
