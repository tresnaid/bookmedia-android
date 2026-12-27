package com.bookmedia.gallery

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.lifecycleScope
import com.bookmedia.gallery.ui.GalleryColorScheme
import com.bookmedia.gallery.ui.GalleryScreen
import com.bookmedia.gallery.ui.GalleryTypography
import com.bookmedia.gallery.ui.GalleryViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: GalleryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIntent(intent)

        lifecycleScope.launch {
            viewModel.reauthUrl.collect { loginUrl ->
                runCatching {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(loginUrl)))
                }
            }
        }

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
        val uri = intent.data
        if (action == Intent.ACTION_VIEW && uri != null && uri.scheme == "archie" && uri.host == "auth") {
            val token = uri.getQueryParameter("token").orEmpty()
            val email = uri.getQueryParameter("email").orEmpty()
            val name = uri.getQueryParameter("name").orEmpty()
            val picture = uri.getQueryParameter("picture").orEmpty()
            val role = uri.getQueryParameter("role").orEmpty()
            val error = uri.getQueryParameter("error").orEmpty()
            val returnedState = uri.getQueryParameter("state") ?: uri.getQueryParameter("appState")
            intent.data = null
            intent.action = null
            viewModel.handleOAuthCallback(token, email, name, role, error, picture, returnedState) { message ->
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
            return
        }
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) return

        val sharedText = extractSharedText(intent)
        if (!sharedText.isNullOrBlank()) {
            intent.action = null
            viewModel.handleSharedText(sharedText) { message ->
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
        }
    }
}
