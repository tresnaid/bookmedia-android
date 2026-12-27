package com.bookmedia.gallery

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import com.bookmedia.gallery.data.ShareUploadWorker
import com.bookmedia.gallery.data.UrlExtractor

/**
 * Translucent, no-history share receiver that schedules a guaranteed WorkManager upload
 * and finishes immediately so the user stays in the source social-media app.
 */
class ShareReceiverActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val action = intent?.action
        if (action == Intent.ACTION_SEND || action == Intent.ACTION_SEND_MULTIPLE) {
            val sharedText = extractSharedText(intent)
            if (!sharedText.isNullOrBlank()) {
                val payload = UrlExtractor.buildSharePayload(sharedText)
                if (payload != null) {
                    ShareUploadWorker.enqueue(this, payload)
                }
            }
        }

        finish()
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overridePendingTransition(0, 0)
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
