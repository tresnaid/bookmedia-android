package com.bookmedia.gallery.ui

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.imageLoader
import com.bookmedia.gallery.BookmediaApplication
import com.bookmedia.gallery.data.ServerProfile

internal enum class MainGallerySection(val label: String) {
    MEDIA("All Media"),
    CREATORS("Creators")
}

internal fun Modifier.privacyBlur(enabled: Boolean): Modifier =
    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) this.blur(26.dp) else this

@Composable
internal fun rememberAnimatedImageLoader(): ImageLoader {
    val context = LocalContext.current
    return remember(context) {
        (context.applicationContext as? BookmediaApplication)?.animatedImageLoader ?: context.imageLoader
    }
}

@Composable
internal fun PrivacyBlurOverlay(enabled: Boolean, showIcon: Boolean = false) {
    if (!enabled) return
    val veilAlpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.22f else 0.94f
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1E1715).copy(alpha = veilAlpha)),
        contentAlignment = Alignment.Center
    ) {
        if (showIcon || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            Icon(
                imageVector = Icons.Default.VisibilityOff,
                contentDescription = "Media blurred",
                tint = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
internal fun SectionPillSwitcher(
    selectedSection: MainGallerySection,
    onSelectSection: (MainGallerySection) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceElevated)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(MainGallerySection.MEDIA to "Media", MainGallerySection.CREATORS to "Creators")
            .forEach { (section, label) ->
                val isSelected = selectedSection == section
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) Accent else Color.Transparent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = !isSelected) { onSelectSection(section) }
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) Color.White else TextSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
    }
}

@Composable
internal fun OfflineBanner(onRetry: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(4.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Offline mode — showing cached data",
                fontSize = 12.sp,
                color = TextSecondary,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "Retry",
                fontSize = 12.sp,
                color = Accent,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onRetry)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
internal fun SearchBarField(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        placeholder = { Text(placeholder, fontSize = 13.sp, color = TextSecondary) },
        leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
        },
        trailingIcon = {
            IconButton(onClick = {
                onQueryChange("")
                onClose()
            }) {
                Icon(Icons.Default.Close, contentDescription = "Close search", tint = TextPrimary, modifier = Modifier.size(18.dp))
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(8.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = SurfaceLight,
            unfocusedContainerColor = SurfaceLight,
            focusedBorderColor = BorderSubtle,
            unfocusedBorderColor = BorderSubtle,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary
        )
    )
}

@Composable
internal fun UpdateBanner(
    updateState: UpdateState,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    when (updateState) {
        is UpdateState.Available -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = SurfaceElevated,
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Accent.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = "Update Available",
                            tint = Accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Update available · v${updateState.version.versionName}",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (updateState.version.changelog.isNotBlank()) {
                            Text(
                                text = updateState.version.changelog,
                                fontSize = 11.sp,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Accent,
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onUpdate)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Text("Update", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = TextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        is UpdateState.Downloading -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = SurfaceElevated,
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Downloading update...", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextPrimary)
                        Text("${(updateState.progress * 100).toInt()}%", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Accent)
                    }
                    LinearProgressIndicator(
                        progress = { updateState.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = Accent,
                        trackColor = BorderSubtle
                    )
                }
            }
        }
        is UpdateState.ReadyToInstall -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = SurfaceElevated,
                border = BorderStroke(1.dp, Color(0xFF2F6B45).copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Update ready to install",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF2F6B45),
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF2F6B45),
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onUpdate)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text("Install", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        is UpdateState.Error -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFFDF2F2),
                border = BorderStroke(1.dp, Color(0xFFEBC8C8))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = updateState.message,
                        fontSize = 12.sp,
                        color = Color(0xFF9E2A2B),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = Color(0xFF9E2A2B), modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        else -> {}
    }
}

@Composable
internal fun SettingsEntryButton(
    activeProfile: ServerProfile?,
    pendingLinksCount: Int,
    onClick: () -> Unit
) {
    val isSignedIn = activeProfile != null && activeProfile.token.isNotBlank()
    val displayName = activeProfile?.userName?.ifBlank {
        activeProfile.userEmail.substringBefore("@")
    }.orEmpty().ifBlank { if (isSignedIn) "Account" else "Archie" }

    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isSignedIn && activeProfile != null) {
            AccountAvatar(
                pictureUrl = activeProfile.userPicture,
                displayName = displayName,
                isSignedIn = true,
                size = 28.dp
            )
        } else {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Account & Settings",
                tint = TextPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
        if (pendingLinksCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 4.dp)
                    .size(8.dp)
                    .background(Accent, CircleShape)
            )
        }
    }
}

@Composable
internal fun AccountAvatar(
    pictureUrl: String,
    displayName: String,
    isSignedIn: Boolean,
    size: Dp
) {
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (isSignedIn) Accent.copy(alpha = 0.14f) else BorderSubtle.copy(alpha = 0.7f)),
        contentAlignment = Alignment.Center
    ) {
        if (isSignedIn && pictureUrl.isNotBlank()) {
            AsyncImage(
                model = pictureUrl,
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = if (isSignedIn) initial else "?",
                fontSize = (size.value * 0.42f).sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                color = if (isSignedIn) Accent else TextSecondary
            )
        }
    }
}

@Composable
internal fun MediaBreakdownBadge(
    videoCount: Int,
    photoCount: Int,
    fallbackTotal: Int = 0,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = Color(0xFF1E1715).copy(alpha = 0.88f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            var hasElement = false
            if (videoCount > 0) {
                hasElement = true
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = "Videos",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Text("$videoCount", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (photoCount > 0) {
                hasElement = true
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = "Photos",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Text("$photoCount", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (!hasElement && fallbackTotal > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Collections,
                        contentDescription = "Media",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Text("$fallbackTotal", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun RemoveFromPhoneDialog(
    sizeLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val sizeText = if (sizeLabel.isNotBlank()) " ($sizeLabel)" else ""
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceLight,
        title = { Text("Remove from phone?", color = TextPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Text(
                "Removes this copy$sizeText from this phone to free up space. You can download it again anytime.",
                color = TextSecondary,
                fontSize = 13.sp
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Remove", color = Color(0xFF9E2A2B), fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextPrimary)
            }
        }
    )
}
