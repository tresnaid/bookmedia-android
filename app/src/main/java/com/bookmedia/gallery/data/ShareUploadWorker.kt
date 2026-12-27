package com.bookmedia.gallery.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.bookmedia.gallery.BookmediaApplication
import java.io.IOException
import java.util.concurrent.TimeUnit

class ShareUploadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val payload = inputData.getString(KEY_PAYLOAD).orEmpty()
        val matchCount = inputData.getInt(KEY_COUNT, 1).coerceAtLeast(1)
        val urls = inputData.getStringArray(KEY_URLS)?.toList()?.takeIf { it.isNotEmpty() }
            ?: payload.lines().filter { it.isNotBlank() }

        if (payload.isBlank()) return Result.failure()

        val app = applicationContext as BookmediaApplication
        val profile = app.profilePrefs.getActiveProfile()
        val repo = BookmediaRepository(
            baseUrl = profile.url.trim().trimEnd('/'),
            authToken = app.profilePrefs.getActiveToken(),
            sharedClient = app.sharedHttpClient
        )

        val submitResult = repo.submitUrl(payload)
        if (submitResult.isSuccess) {
            val countLabel = if (matchCount > 1) " ($matchCount links)" else ""
            showToast("Queued for download & archive$countLabel", Toast.LENGTH_SHORT)
            return Result.success()
        }

        val err = submitResult.exceptionOrNull()
        if (err is UnauthorizedException) {
            val updated = app.profilePrefs.getProfiles().map {
                if (it.id == profile.id) it.copy(token = "") else it
            }
            app.profilePrefs.saveProfiles(updated)
            app.profilePrefs.enqueueFailedSharedLinks(urls, "Session expired")
            showToast("Session expired — open archie to sign in", Toast.LENGTH_LONG)
            return Result.failure()
        }

        if (err is IOException && runAttemptCount < MAX_RETRIES) {
            return Result.retry()
        }

        val reason = err?.localizedMessage?.takeIf { it.isNotBlank() } ?: "Server offline"
        app.profilePrefs.enqueueFailedSharedLinks(urls, reason)
        showToast("Saved to Retry Queue ($reason)", Toast.LENGTH_LONG)
        return Result.failure()
    }

    private fun showToast(message: String, duration: Int) {
        Handler(Looper.getMainLooper()).post {
            runCatching {
                Toast.makeText(applicationContext, message, duration).show()
            }
        }
    }

    companion object {
        private const val KEY_PAYLOAD = "payload"
        private const val KEY_COUNT = "count"
        private const val KEY_URLS = "urls"
        private const val MAX_RETRIES = 3

        fun enqueue(context: Context, sharePayload: SharePayload) {
            val data = Data.Builder()
                .putString(KEY_PAYLOAD, sharePayload.payload)
                .putInt(KEY_COUNT, sharePayload.urls.size.coerceAtLeast(1))
                .putStringArray(KEY_URLS, sharePayload.urls.toTypedArray())
                .build()

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<ShareUploadWorker>()
                .setInputData(data)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueue(request)
        }
    }
}
