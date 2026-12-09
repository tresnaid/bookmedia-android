package com.bookmedia.gallery.data

import android.content.Context
import com.bookmedia.gallery.model.ArchiveItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

    fun removeCachedItem(itemId: Long) {
        cachedItemIds.remove(itemId)
        cachedThumbnails.remove(itemId)
        val dir = File(cacheBaseDir, itemId.toString())
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    fun getCacheSizeBytes(): Long {
        if (!cacheBaseDir.exists()) return 0L
        return cacheBaseDir.walkTopDown().filter { it.isFile }.map { it.length() }.sum()
    }

    fun clearCache() {
        cachedItemIds.clear()
        cachedThumbnails.clear()
        if (cacheBaseDir.exists()) {
            cacheBaseDir.deleteRecursively()
            cacheBaseDir.mkdirs()
        }
    }
}
