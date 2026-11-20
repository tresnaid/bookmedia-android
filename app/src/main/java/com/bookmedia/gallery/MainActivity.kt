package com.bookmedia.gallery

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import coil.Coil
import coil.ImageLoader
import coil.decode.VideoFrameDecoder
import com.bookmedia.gallery.data.ProfilePreferences
import com.bookmedia.gallery.ui.GalleryColorScheme
import com.bookmedia.gallery.ui.GalleryScreen
import com.bookmedia.gallery.ui.GalleryTypography
import com.bookmedia.gallery.ui.GalleryViewModel
import okhttp3.OkHttpClient

class MainActivity : ComponentActivity() {

    private val viewModel: GalleryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val profilePrefs = ProfilePreferences(applicationContext)
        val okHttpClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val original = chain.request()
                val token = profilePrefs.getActiveProfile().token.trim()
                val req = if (token.isNotBlank()) {
                    original.newBuilder()
                        .header("Authorization", "Bearer $token")
                        .build()
                } else {
                    original
                }
                chain.proceed(req)
            }
            .build()

        val imageLoader = ImageLoader.Builder(applicationContext)
            .okHttpClient(okHttpClient)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
        Coil.setImageLoader(imageLoader)

        handleIntent(intent)

        setContent {
            MaterialTheme(
                colorScheme = GalleryColorScheme,
                typography = GalleryTypography
            ) {
                GalleryScreen(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action ?: return
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) return

        val sharedText = extractSharedText(intent)
        if (!sharedText.isNullOrBlank()) {
            // Clear action so activity recreation / rotation doesn't re-submit
            intent.action = null
            viewModel.handleSharedText(sharedText) { message ->
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun extractSharedText(intent: Intent): String? {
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
}
