package com.bookmedia.gallery.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import coil.imageLoader
import com.bookmedia.gallery.model.ArchiveItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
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
    private val cachedItemIds = ConcurrentHashMap.newKeySet<Long>()
    private val cachedThumbnails = ConcurrentHashMap<Long, File>()
    @Volatile private var isInitialized = false

    private val cacheBaseDir: File
        get() = File(context.filesDir, "media_cache").apply { if (!exists()) mkdirs() }

    fun initializeCacheIndex() {
        try {
            val base = File(context.filesDir, "media_cache")
            if (!base.exists() || !base.isDirectory) {
                isInitialized = true
                return
            }
            val itemDirs = base.listFiles { f -> f.isDirectory } ?: return
            for (dir in itemDirs) {
                val id = dir.name.toLongOrNull() ?: continue
                val files = dir.listFiles() ?: continue
                if (files.any { it.length() > 0 }) {
                    cachedItemIds.add(id)
                    val thumb = files.firstOrNull { f ->
                        f.length() > 0 && (f.name == "thumb.jpg" || f.name == "thumb.png" || f.name == "thumbnail.jpg" || f.name == "preview.jpg")
                    } ?: files.firstOrNull { f ->
                        f.length() > 0 && f.name.lowercase().let { it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".png") || it.endsWith(".webp") }
                    }
                    if (thumb != null) {
                        cachedThumbnails[id] = thumb
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            isInitialized = true
        }
    }

    fun getItemDir(itemId: Long): File {
        return File(cacheBaseDir, itemId.toString()).apply { if (!exists()) mkdirs() }
    }

    fun getCachedThumbnailFile(itemId: Long): File? {
        val mem = cachedThumbnails[itemId]
        if (mem != null && mem.exists() && mem.length() > 0) return mem
        if (!cachedItemIds.contains(itemId) && isInitialized) return null

        val dir = File(cacheBaseDir, itemId.toString())
        if (!dir.exists() || !dir.isDirectory) return null
        val candidates = listOf("thumb.jpg", "thumb.png", "thumbnail.jpg", "preview.jpg")
        for (name in candidates) {
            val f = File(dir, name)
            if (f.exists() && f.length() > 0) {
                cachedThumbnails[itemId] = f
                cachedItemIds.add(itemId)
                return f
            }
        }
        val firstImage = dir.listFiles { _, name ->
            val n = name.lowercase()
            n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".webp")
        }?.firstOrNull { it.length() > 0 }
        if (firstImage != null) {
            cachedThumbnails[itemId] = firstImage
            cachedItemIds.add(itemId)
        }
        return firstImage
    }

    fun getCachedFile(itemId: Long, filename: String): File? {
        if (!isItemCached(itemId)) return null
        val dir = File(cacheBaseDir, itemId.toString())
        if (!dir.exists()) return null
        val cleanName = File(filename).name
        val f = File(dir, cleanName)
        return if (f.exists() && f.length() > 0) f else null
    }

    fun isItemCached(itemId: Long): Boolean {
        if (cachedItemIds.contains(itemId)) return true
        if (!isInitialized) {
            val dir = File(cacheBaseDir, itemId.toString())
            if (!dir.exists() || !dir.isDirectory) return false
            val hasFiles = dir.listFiles()?.any { it.length() > 0 } == true
            if (hasFiles) cachedItemIds.add(itemId)
            return hasFiles
        }
        return false
    }

    suspend fun cacheItemMedia(baseUrl: String, item: ArchiveItem, authToken: String = ""): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val targetDir = getItemDir(item.id)
            val trimmedBase = baseUrl.trimEnd('/')

            // 1. Download thumb if missing
            val thumbTarget = File(targetDir, "thumb.jpg")
            if (!thumbTarget.exists() || thumbTarget.length() == 0L) {
                val candidateThumbUrls = buildList {
                    if (item.thumbnailUrl.isNotBlank()) add(item.thumbnailUrl)
                    add("/media/${item.id}/thumb.jpg")
                }
                for (u in candidateThumbUrls) {
                    val fullUrl = if (u.startsWith("http://") || u.startsWith("https://")) u else "$trimmedBase/${u.trimStart('/')}"
                    if (downloadToFile(fullUrl, thumbTarget, authToken)) break
                }
            }

            // 2. Download media files (images or video)
            val mediaUrls = buildList {
                item.validLocalFiles.forEach { lf ->
                    val name = lf.filename.ifBlank { File(lf.url).name }
                    add(Pair(lf.url, name))
                }
                item.mediaItems.forEach { mi ->
                    val name = mi.filename.trim()
                    if (name.isNotBlank()) {
                        add(Pair("/media/${item.id}/$name", name))
                    }
                }
                if (isEmpty() && item.hasLocalMedia && item.localUrl.isNotBlank()) {
                    add(Pair(item.localUrl, File(item.localUrl).name))
                }
            }.distinctBy { it.second }

            for ((urlPath, fname) in mediaUrls) {
                if (fname.isBlank()) continue
                val fileTarget = File(targetDir, fname)
                if (fileTarget.exists() && fileTarget.length() > 0L) continue
                val fullUrl = if (urlPath.startsWith("http://") || urlPath.startsWith("https://")) {
                    urlPath
                } else {
                    "$trimmedBase/${urlPath.trimStart('/')}"
                }
                downloadToFile(fullUrl, fileTarget, authToken)
            }
            cachedItemIds.add(item.id)
            getCachedThumbnailFile(item.id)
            true
        }.getOrDefault(false)
    }

    private val streamingHttpClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .readTimeout(10, TimeUnit.MINUTES)
            .build()
    }

    suspend fun downloadItemToDevice(
        baseUrl: String,
        item: ArchiveItem,
        authToken: String = ""
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmedBase = baseUrl.trimEnd('/')
            val entries = item.resolveMediaList(baseUrl, this@MediaCacheManager)
            if (entries.isEmpty()) {
                throw IllegalStateException("No media entries available")
            }

            var savedCount = 0
            for (entry in entries) {
                val defaultExt = if (entry.isVideo) "mp4" else "jpg"
                val rawName = entry.filename.ifBlank {
                    entry.url.substringBefore('?').substringBefore('#').substringAfterLast('/')
                }.ifBlank { "archie_${item.id}_${entry.index}.$defaultExt" }
                val cleanName = File(rawName).name.let { name ->
                    if (name.contains('.')) name else "$name.$defaultExt"
                }
                val isVideo = entry.isVideo || ArchiveItem.isVideoFilename(cleanName)
                val mimeType = mimeTypeFor(cleanName, isVideo)

                val saved = if (entry.url.startsWith("file://", ignoreCase = true)) {
                    val localFile = File(Uri.parse(entry.url).path ?: "")
                    if (localFile.exists() && localFile.length() > 0L) {
                        FileInputStream(localFile).use { input ->
                            saveStreamToDeviceStorage(input, cleanName, mimeType, isVideo)
                        }
                    } else {
                        false
                    }
                } else {
                    val downloadUrl = if (trimmedBase.isNotBlank()) {
                        "$trimmedBase/api/archives/${item.id}/device-download?index=${entry.index}"
                    } else {
                        entry.url
                    }
                    if (downloadUrl.isBlank()) {
                        false
                    } else {
                        val safeUrl = ArchiveItem.encodeUrlPath(downloadUrl)
                        val reqBuilder = Request.Builder().url(safeUrl)
                        val token = authToken.trim()
                        if (token.isNotBlank() && trimmedBase.isNotBlank() && safeUrl.startsWith(trimmedBase, ignoreCase = true)) {
                            reqBuilder.header("Authorization", "Bearer $token")
                        }
                        streamingHttpClient.newCall(reqBuilder.build()).execute().use { response ->
                            if (!response.isSuccessful) {
                                false
                            } else {
                                val body = response.body ?: return@use false
                                body.byteStream().use { input ->
                                    saveStreamToDeviceStorage(input, cleanName, mimeType, isVideo)
                                }
                            }
                        }
                    }
                }

                if (saved) savedCount++
            }

            if (savedCount == 0) {
                throw IllegalStateException("Failed to save media to device")
            }
            savedCount
        }
    }

    private fun saveStreamToDeviceStorage(
        input: InputStream,
        displayName: String,
        mimeType: String,
        isVideo: Boolean
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val collection = if (isVideo) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val relativePath = if (isVideo) {
                "${Environment.DIRECTORY_MOVIES}/Archie"
            } else {
                "${Environment.DIRECTORY_PICTURES}/Archie"
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(collection, values) ?: return false
            return try {
                val copied = resolver.openOutputStream(uri)?.use { output ->
                    input.copyTo(output, bufferSize = 32768)
                } ?: 0L
                if (copied <= 0L) {
                    resolver.delete(uri, null, null)
                    false
                } else {
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    true
                }
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                false
            }
        } else {
            val targetDir = try {
                @Suppress("DEPRECATION")
                File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Archie").apply {
                    if (!exists()) mkdirs()
                }
            } catch (_: Exception) {
                File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "Archie").apply {
                    if (!exists()) mkdirs()
                }
            }
            val outFile = File(targetDir, displayName)
            val tempFile = File(targetDir, "$displayName.tmp")
            return try {
                val copied = FileOutputStream(tempFile).use { output ->
                    input.copyTo(output, bufferSize = 32768)
                }
                if (copied > 0L) {
                    if (outFile.exists()) outFile.delete()
                    tempFile.renameTo(outFile)
                    true
                } else {
                    tempFile.delete()
                    false
                }
            } catch (_: Exception) {
                tempFile.delete()
                false
            }
        }
    }

    private fun mimeTypeFor(filename: String, isVideo: Boolean): String {
        val lower = filename.lowercase()
        return when {
            lower.endsWith(".mp4") -> "video/mp4"
            lower.endsWith(".mov") -> "video/quicktime"
            lower.endsWith(".webm") -> "video/webm"
            lower.endsWith(".mkv") -> "video/x-matroska"
            lower.endsWith(".m4v") -> "video/x-m4v"
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".gif") -> "image/gif"
            lower.endsWith(".avif") -> "image/avif"
            isVideo -> "video/mp4"
            else -> "image/jpeg"
        }
    }

    private fun downloadToFile(urlString: String, destinationFile: File, authToken: String = ""): Boolean {
        return try {
            val tempFile = File(destinationFile.parentFile, "${destinationFile.name}.tmp")
            val safeUrl = ArchiveItem.encodeUrlPath(urlString)
            val reqBuilder = Request.Builder().url(safeUrl)
            val token = authToken.trim()
            if (token.isNotBlank()) {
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
            if (tempFile.exists() && tempFile.length() > 0) {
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
        return updatesDir.walkTopDown().filter { it.isFile }.map { it.length() }.sum()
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

    fun removeCachedItem(itemId: Long) {
        cachedItemIds.remove(itemId)
        cachedThumbnails.remove(itemId)
        val dir = File(cacheBaseDir, itemId.toString())
        if (dir.exists()) {
            dir.deleteRecursively()
        }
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
            total += cacheBaseDir.walkTopDown().filter { it.isFile }.map { it.length() }.sum()
        }
        val imageCacheDir = File(context.cacheDir, "image_cache")
        if (imageCacheDir.exists()) {
            total += imageCacheDir.walkTopDown().filter { it.isFile }.map { it.length() }.sum()
        }
        val httpCacheDir = File(context.cacheDir, "http_cache")
        if (httpCacheDir.exists()) {
            total += httpCacheDir.walkTopDown().filter { it.isFile }.map { it.length() }.sum()
        }
        context.filesDir.listFiles { _, name ->
            name.startsWith("archive_index_") && name.endsWith(".json")
        }?.forEach { total += it.length() }
        return total
    }

    fun clearCache() {
        cachedItemIds.clear()
        cachedThumbnails.clear()
        if (cacheBaseDir.exists()) {
            cacheBaseDir.deleteRecursively()
            cacheBaseDir.mkdirs()
        }
        clearArchiveIndex(null)
        runCatching {
            context.imageLoader.memoryCache?.clear()
            context.imageLoader.diskCache?.clear()
        }
        val imageCacheDir = File(context.cacheDir, "image_cache")
        if (imageCacheDir.exists()) {
            imageCacheDir.deleteRecursively()
        }
        val httpCacheDir = File(context.cacheDir, "http_cache")
        if (httpCacheDir.exists()) {
            httpCacheDir.deleteRecursively()
        }
    }
}
