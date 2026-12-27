package com.bookmedia.gallery.data

import com.bookmedia.gallery.model.AppVersionInfo
import com.bookmedia.gallery.model.ArchiveItem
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

sealed interface FetchArchivesResult {
    data object NotModified : FetchArchivesResult
    data class Updated(val items: List<ArchiveItem>, val etag: String?) : FetchArchivesResult
}

class BookmediaRepository(
    @Volatile private var baseUrl: String = ProfilePreferences.DEFAULT_URL,
    @Volatile private var authToken: String = "",
    sharedClient: OkHttpClient? = null
) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val okHttp: OkHttpClient = sharedClient ?: OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val apkOkHttp: OkHttpClient by lazy {
        okHttp.newBuilder()
            .readTimeout(45, TimeUnit.SECONDS)
            .build()
    }

    fun updateBaseUrl(newUrl: String) {
        baseUrl = newUrl.trim().trimEnd('/')
    }

    fun getBaseUrl(): String = baseUrl

    fun updateAuthToken(newToken: String) {
        authToken = newToken.trim()
    }

    fun getAuthToken(): String = authToken

    private fun newRequestBuilder(url: String): Request.Builder {
        val builder = Request.Builder().url(url)
        val token = authToken.trim()
        if (token.isNotBlank() && OriginAuth.isSameOrigin(url, baseUrl)) {
            builder.header("Authorization", "Bearer $token")
        }
        return builder
    }

    private inline fun <reified T> executeJson(request: Request): T {
        okHttp.newCall(request).execute().use { response ->
            val bodyText = response.body?.string().orEmpty()
            if (response.code == 401) throw UnauthorizedException(bodyText.ifBlank { "Unauthorized" })
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}: ${bodyText.take(200)}")
            }
            return json.decodeFromString(bodyText)
        }
    }

    suspend fun fetchDownloadStatus(): Result<DownloadStatusResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val req = newRequestBuilder("$baseUrl/api/downloads/status").get().build()
            executeJson(req)
        }
    }

    suspend fun fetchArchives(ifNoneMatch: String? = null): Result<FetchArchivesResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val reqBuilder = newRequestBuilder("$baseUrl/api/archives?summary=1").get()
                if (!ifNoneMatch.isNullOrBlank()) {
                    reqBuilder.header("If-None-Match", ifNoneMatch)
                }
                okHttp.newCall(reqBuilder.build()).execute().use { response ->
                    if (response.code == 304) {
                        return@runCatching FetchArchivesResult.NotModified
                    }
                    val bodyText = response.body?.string().orEmpty()
                    if (response.code == 401) throw UnauthorizedException(bodyText.ifBlank { "Unauthorized" })
                    if (!response.isSuccessful) {
                        throw IllegalStateException("HTTP ${response.code}: ${bodyText.take(200)}")
                    }
                    val items: List<ArchiveItem> = json.decodeFromString(bodyText)
                    val etag = response.header("ETag")
                    FetchArchivesResult.Updated(items = items, etag = etag)
                }
            }
        }

    suspend fun fetchArchiveDetail(rowId: Long): Result<ArchiveItem> = withContext(Dispatchers.IO) {
        runCatching {
            val req = newRequestBuilder("$baseUrl/api/archives/$rowId").get().build()
            executeJson(req)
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
            val req = newRequestBuilder("$baseUrl/api/submit")
                .post(jsonPayload.toRequestBody(jsonMediaType))
                .build()
            okHttp.newCall(req).execute().use { response ->
                val respText = response.body?.string() ?: "OK"
                if (response.code == 401) throw UnauthorizedException(respText)
                if (!response.isSuccessful) throw IllegalStateException(respText.ifBlank { "HTTP ${response.code}" })
                respText
            }
        }
    }

    suspend fun fetchAppVersion(): Result<AppVersionInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val req = newRequestBuilder("$baseUrl/api/app/version").get().build()
            executeJson(req)
        }
    }

    suspend fun fetchAuthStatus(): Result<AuthStatusResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val req = newRequestBuilder("$baseUrl/api/auth/status").get().build()
            executeJson(req)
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

            val reqBuilder = Request.Builder().url(fullUrl)
            val token = authToken.trim()
            if (token.isNotBlank() && OriginAuth.isSameOrigin(fullUrl, baseUrl)) {
                reqBuilder.header("Authorization", "Bearer $token")
            }

            apkOkHttp.newCall(reqBuilder.build()).execute().use { response ->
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
                if (!tempFile.renameTo(destinationFile)) {
                    tempFile.delete()
                    throw IllegalStateException("Failed to finalize downloaded APK")
                }
                destinationFile
            } else {
                tempFile.delete()
                throw IllegalStateException("Downloaded file is empty")
            }
        }
    }
}
