package com.bookmedia.gallery.data

import com.bookmedia.gallery.model.AppVersionInfo
import com.bookmedia.gallery.model.ArchiveItem
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

@Serializable
data class DownloadTaskInfo(
    val key: String = "",
    val id: Long = 0L,
    @SerialName("media_index") val mediaIndex: Int = 1,
    val filename: String = "",
    @SerialName("downloaded_bytes") val downloadedBytes: Long = 0L,
    @SerialName("total_bytes") val totalBytes: Long = 0L,
    val percent: Float = 0f,
    val speed: Float = 0f,
    val status: String = "idle"
)

@Serializable
data class DownloadStatusResponse(
    val paused: Boolean = false,
    val tasks: Map<String, DownloadTaskInfo> = emptyMap()
)

class BookmediaRepository(
    private var baseUrl: String = "http://192.168.18.11:8080",
    private var authToken: String = ""
) {

    @Serializable
    private data class ThumbnailResponse(
        @SerialName("thumbnail_url") val thumbnailUrl: String = ""
    )

    suspend fun fetchDownloadStatus(): Result<DownloadStatusResponse> = withContext(Dispatchers.IO) {
        runCatching {
            client.get("$baseUrl/api/downloads/status").body()
        }
    }

    suspend fun startMediaDownload(rowId: Long, mediaIndex: Int): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = client.post("$baseUrl/api/archives/$rowId/media/$mediaIndex/download")
            if (resp.status.value !in 200..299) {
                throw IllegalStateException("Failed to start media download: ${resp.status.value}")
            }
            Unit
        }
    }

    suspend fun cancelMediaDownload(rowId: Long, mediaIndex: Int): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = client.post("$baseUrl/api/archives/$rowId/media/$mediaIndex/cancel")
            if (resp.status.value !in 200..299) {
                throw IllegalStateException("Failed to cancel media download: ${resp.status.value}")
            }
            Unit
        }
    }

    suspend fun cancelArchiveDownload(rowId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            client.post("$baseUrl/api/archives/$rowId/cancel")
            Unit
        }
    }

    private val client = HttpClient(OkHttp) {
        engine {
            config {
                connectTimeout(15, TimeUnit.SECONDS)
                readTimeout(30, TimeUnit.SECONDS)
                addInterceptor { chain ->
                    val request = chain.request()
                    val token = authToken.trim()
                    val newRequest = if (token.isNotBlank()) {
                        request.newBuilder()
                            .header("Authorization", "Bearer $token")
                            .build()
                    } else {
                        request
                    }
                    chain.proceed(newRequest)
                }
            }
        }
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                coerceInputValues = true
                isLenient = true
            })
        }
    }

    fun updateBaseUrl(newUrl: String) {
        baseUrl = newUrl.trimEnd('/')
    }

    fun getBaseUrl(): String = baseUrl

    fun updateAuthToken(newToken: String) {
        authToken = newToken.trim()
    }

    fun getAuthToken(): String = authToken

    suspend fun fetchArchives(): Result<List<ArchiveItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val response: List<ArchiveItem> = client.get("$baseUrl/api/archives?summary=1").body()
            response
        }
    }

    suspend fun fetchArchiveDetail(rowId: Long): Result<ArchiveItem> = withContext(Dispatchers.IO) {
        runCatching {
            val response: ArchiveItem = client.get("$baseUrl/api/archives/$rowId").body()
            response
        }
    }

    suspend fun submitUrl(url: String, threadId: Int = 1): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val escapedUrl = url.replace("\"", "\\\"").replace("\n", "\\n")
            val connection = URL("$baseUrl/api/submit").openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            val token = authToken.trim()
            if (token.isNotBlank()) {
                connection.setRequestProperty("Authorization", "Bearer $token")
            }
            connection.doOutput = true
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            val targetThread = if (threadId >= 1) threadId else 1
            connection.outputStream.use { os ->
                val body = "{\"urls\":\"$escapedUrl\",\"keep_local\":true,\"thread_id\":$targetThread}".toByteArray(Charsets.UTF_8)
                os.write(body)
            }
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            val respText = stream?.bufferedReader()?.use { it.readText() } ?: "OK"
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException(respText)
            }
            respText
        }
    }

    suspend fun triggerLocalDownload(rowId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            client.post("$baseUrl/api/archives/$rowId/download-local")
            Unit
        }
    }

    suspend fun deleteLocalMedia(rowId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            client.post("$baseUrl/api/archives/$rowId/delete-local")
            Unit
        }
    }

    suspend fun fetchThumbnail(rowId: Long): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val response: ThumbnailResponse = client.post("$baseUrl/api/archives/$rowId/fetch-thumbnail").body()
            response.thumbnailUrl
        }
    }

    suspend fun fetchAppVersion(): Result<AppVersionInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val response: AppVersionInfo = client.get("$baseUrl/api/app/version").body()
            response
        }
    }

    suspend fun checkAuthStatus(): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val response: String = client.get("$baseUrl/api/auth/status").body()
            response.contains("\"authenticated\":true") || response.contains("\"authenticated\": true")
        }
    }

    suspend fun downloadApk(
        apkUrl: String,
        destinationFile: File,
        onProgress: ((Float) -> Unit)? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val fullUrl = if (apkUrl.startsWith("http://") || apkUrl.startsWith("https://")) {
                apkUrl
            } else {
                val trimmedBase = baseUrl.trimEnd('/')
                val trimmedPath = apkUrl.trimStart('/')
                "$trimmedBase/$trimmedPath"
            }
            destinationFile.parentFile?.mkdirs()
            val tempFile = File(destinationFile.parentFile, "${destinationFile.name}.download")

            val url = URL(fullUrl)
            val connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 15000
            connection.readTimeout = 40000
            connection.instanceFollowRedirects = true
            val token = authToken.trim()
            if (token.isNotBlank()) {
                connection.setRequestProperty("Authorization", "Bearer $token")
            }

            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("Server returned HTTP ${connection.responseCode}")
            }

            val totalBytes = connection.contentLengthLong
            var downloadedBytes = 0L

            connection.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(32768)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        if (totalBytes > 0 && onProgress != null) {
                            val progress = (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            onProgress(progress)
                        }
                    }
                }
            }

            if (tempFile.exists() && tempFile.length() > 0) {
                if (destinationFile.exists()) destinationFile.delete()
                tempFile.renameTo(destinationFile)
                destinationFile
            } else {
                tempFile.delete()
                throw IllegalStateException("Downloaded file is empty")
            }
        }
    }
}
