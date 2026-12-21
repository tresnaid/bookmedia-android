package com.bookmedia.gallery

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import com.bookmedia.gallery.data.BookmediaRepository
import com.bookmedia.gallery.data.UnauthorizedException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Translucent, no-history share receiver that queues shared URLs in the background
 * and finishes immediately so the user stays in the source social-media app.
 */
class ShareReceiverActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val action = intent?.action
        if (action == Intent.ACTION_SEND || action == Intent.ACTION_SEND_MULTIPLE) {
            val sharedText = extractSharedText(intent)
            if (!sharedText.isNullOrBlank()) {
                submitInBackground(sharedText)
            }
        }

        finish()
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overridePendingTransition(0, 0)
        }
    }

    private fun submitInBackground(sharedText: String) {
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

        val matchCount = matches.size.coerceAtLeast(1)
        val itemsToQueue = if (matches.isNotEmpty()) matches else listOf(submitPayload)
        val app = application as BookmediaApplication

        app.appScope.launch {
            val profile = app.profilePrefs.getActiveProfile()
            val baseUrl = profile.url.trim().trimEnd('/')
            val repo = BookmediaRepository(
                baseUrl = baseUrl,
                authToken = app.profilePrefs.getActiveToken(),
                sharedClient = app.sharedHttpClient
            )
            repo.submitUrl(submitPayload)
                .onSuccess {
                    val count = if (matchCount > 1) " ($matchCount links)" else ""
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            app,
                            "Queued for download & archive$count",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                .onFailure { err ->
                    val message = if (err is UnauthorizedException) {
                        val updated = app.profilePrefs.getProfiles().map {
                            if (it.id == profile.id) it.copy(token = "") else it
                        }
                        app.profilePrefs.saveProfiles(updated)
                        app.profilePrefs.enqueueFailedSharedLinks(itemsToQueue, "Session expired")
                        "Session expired — open archie to sign in"
                    } else {
                        val reason = err.localizedMessage?.takeIf { it.isNotBlank() } ?: "Server offline"
                        app.profilePrefs.enqueueFailedSharedLinks(itemsToQueue, reason)
                        "Saved to Retry Queue ($reason)"
                    }
                    withContext(Dispatchers.Main) {
                        Toast.makeText(app, message, Toast.LENGTH_LONG).show()
                    }
                }
        }
    }
}

internal fun extractSharedText(intent: Intent): String? {
    val collected = mutableListOf<String>()

    // 1. Direct EXTRA_TEXT (String or CharSequence)
    val textExtra = intent.getStringExtra(Intent.EXTRA_TEXT)
        ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
    if (!textExtra.isNullOrBlank()) {
        collected.add(textExtra.trim())
    }

    // 2. EXTRA_TEXT list for ACTION_SEND_MULTIPLE
    val textList = intent.getStringArrayListExtra(Intent.EXTRA_TEXT)
        ?: intent.getCharSequenceArrayListExtra(Intent.EXTRA_TEXT)?.map { it.toString() }
    if (!textList.isNullOrEmpty()) {
        for (t in textList) {
            if (!t.isNullOrBlank()) collected.add(t.trim())
        }
    }

    // 3. ClipData (used by modern Android social media share targets)
    val clip = intent.clipData
    if (clip != null && clip.itemCount > 0) {
        for (i in 0 until clip.itemCount) {
            val item = clip.getItemAt(i)
            val cText = item.text?.toString() ?: item.uri?.toString()
            if (!cText.isNullOrBlank()) {
                collected.add(cText.trim())
            }
        }
    }

    // 4. EXTRA_SUBJECT (fallback if URL is in subject)
    val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
        ?: intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString()
    if (!subject.isNullOrBlank() && collected.isEmpty()) {
        collected.add(subject.trim())
    }

    // 5. Intent data URI
    val dataString = intent.dataString ?: intent.data?.toString()
    if (!dataString.isNullOrBlank() && collected.isEmpty()) {
        collected.add(dataString.trim())
    }

    if (collected.isEmpty()) return null
    return collected.distinct().joinToString("\n")
}
