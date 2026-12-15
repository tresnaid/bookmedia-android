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
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class UnauthorizedException(message: String) : IllegalStateException(message)

@Serializable
data class AuthUserInfo(
    val sub: String = "",
    val email: String = "",
    val name: String = "",
    val picture: String = "",
    val role: String = ""
)

@Serializable
data class AuthStatusResponse(
    val authenticated: Boolean = false,
    val role: String = "",
    val user: AuthUserInfo? = null
)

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
    private var authToken: String = "",
    sharedClient: OkHttpClient? = null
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

    private val baseOkHttp: OkHttpClient = (sharedClient ?: OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build())
        .newBuilder()
        .addInterceptor { chain ->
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
        .build()

    private val apkOkHttp: OkHttpClient by lazy {
        baseOkHttp.newBuilder()
            .readTimeout(45, TimeUnit.SECONDS)
            .build()
    }

    private val client = HttpClient(OkHttp) {
        engine {
            preconfigured = baseOkHttp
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

    suspend fun submitUrl(url: String, threadId: Int? = null): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val jsonPayload = buildJsonObject {
                put("urls", url)
                put("keep_local", true)
                if (threadId != null && threadId >= 1) {
                    put("thread_id", threadId)
                }
            }.toString()
            val request = Request.Builder()
                .url("$baseUrl/api/submit")
                .post(jsonPayload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            baseOkHttp.newCall(request).execute().use { response ->
                val respText = response.body?.string() ?: "OK"
                if (response.code == 401) {
                    throw UnauthorizedException(respText)
                }
                if (!response.isSuccessful) {
                    throw IllegalStateException(respText)
                }
                respText
            }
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

    suspend fun fetchAuthStatus(): Result<AuthStatusResponse> = withContext(Dispatchers.IO) {
        runCatching {
            client.get("$baseUrl/api/auth/status").body()
        }
    }

    suspend fun checkAuthStatus(): Result<Boolean> = withContext(Dispatchers.IO) {
        fetchAuthStatus().map { it.authenticated }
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

            val request = Request.Builder().url(fullUrl).build()
            apkOkHttp.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Server returned HTTP ${response.code}")
                }
                val body = response.body ?: throw IllegalStateException("Empty APK response")
                val totalBytes = body.contentLength()
                var downloadedBytes = 0L

                body.byteStream().use { input ->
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
