package com.bookmedia.gallery.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.bookmedia.gallery.data.MediaCacheManager
import com.bookmedia.gallery.model.ArchiveItem
import com.bookmedia.gallery.model.formatBytes

private data class SavedMediaEntry(
    val id: Long,
    val item: ArchiveItem?,
    val sizeBytes: Long
)

@Composable
internal fun SavedMediaScreen(
    items: List<ArchiveItem>,
    cachedItemSizes: Map<Long, Long>,
    baseUrl: String,
    cacheManager: MediaCacheManager,
    onRefresh: () -> Unit,
    onRemoveItem: (Long) -> Unit,
    onClearAll: () -> Unit,
    onOpenItem: (ArchiveItem) -> Unit,
    onDismiss: () -> Unit
) {
    LaunchedEffect(Unit) { onRefresh() }

    val context = LocalContext.current
    var showClearAllConfirm by remember { mutableStateOf(false) }

    val entries = remember(items, cachedItemSizes) {
        val byId = items.associateBy { it.id }
        cachedItemSizes.entries
            .map { (id, size) -> SavedMediaEntry(id = id, item = byId[id], sizeBytes = size) }
            .sortedByDescending { it.sizeBytes }
    }
    val totalSavedBytes = remember(entries) { entries.sumOf { it.sizeBytes } }

    Surface(modifier = Modifier.fillMaxSize(), color = BackgroundLight) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Saved on phone",
                        fontSize = 20.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (entries.isNotEmpty()) {
                        Text(
                            text = "${entries.size} ${if (entries.size == 1) "item" else "items"} · ${formatBytes(totalSavedBytes)}",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                }
                if (entries.isNotEmpty()) {
                    TextButton(onClick = { showClearAllConfirm = true }) {
                        Text("Clear all", color = Color(0xFF9E2A2B), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f))

            if (entries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.OfflinePin,
                            contentDescription = null,
                            tint = TextSecondary.copy(alpha = 0.5f),
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Nothing saved on this phone",
                            fontSize = 17.sp,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Media you download inside the app is stored privately here so you can view it without internet. Remove items individually anytime to free up space.",
                            fontSize = 13.sp,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(entries, key = { it.id }) { entry ->
                        val item = entry.item
                        val thumbUrl = remember(entry.id, item?.thumbnailUrl, baseUrl) {
                            item?.resolveThumbnailUrl(baseUrl, cacheManager)
                                ?: cacheManager.getCachedThumbnailFile(entry.id)?.let { "file://${it.absolutePath}" }.orEmpty()
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceElevated,
                            border = BorderStroke(1.dp, BorderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = item != null) {
                                    if (item != null) onOpenItem(item)
                                }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF1E1715)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (thumbUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context).data(thumbUrl).crossfade(false).build(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(Icons.Default.Videocam, contentDescription = null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = item?.effectiveTitle ?: "Item #${entry.id}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val metaParts = buildList {
                                        if (item != null && item.username.isNotBlank() && item.username != "pc_upload") {
                                            add(if (item.username.startsWith("@")) item.username else "@${item.username}")
                                        }
                                        add(formatBytes(entry.sizeBytes).ifBlank { "< 1 KB" })
                                    }
                                    Text(
                                        text = metaParts.joinToString(" · "),
                                        fontSize = 12.sp,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveItem(entry.id) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Remove from phone",
                                        tint = Color(0xFF9E2A2B),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            containerColor = SurfaceLight,
            title = { Text("Clear all saved media?", color = TextPrimary, fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    "This removes all ${entries.size} downloaded ${if (entries.size == 1) "item" else "items"} (${formatBytes(totalSavedBytes)}) from this phone. You can download them again anytime.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearAllConfirm = false
                    onClearAll()
                }) {
                    Text("Clear all", color = Color(0xFF9E2A2B), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirm = false }) {
                    Text("Cancel", color = TextPrimary)
                }
            }
        )
    }
}
