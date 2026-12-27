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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.bookmedia.gallery.data.MediaCacheManager
import com.bookmedia.gallery.data.ServerProfile
import com.bookmedia.gallery.model.ArchiveItem
import com.bookmedia.gallery.model.CreatorGroup
import com.bookmedia.gallery.model.CreatorSortOption

internal enum class AlbumSortOption(val label: String) {
    NEWEST("Newest Archive"),
    OLDEST("Oldest Archive"),
    MEDIA_COUNT("Most Media"),
    TITLE("Title (A–Z)")
}

@Composable
internal fun CreatorsTopBar(
    totalCreators: Int,
    onSelectSection: (MainGallerySection) -> Unit,
    currentSort: CreatorSortOption,
    onSortSelected: (CreatorSortOption) -> Unit,
    onToggleSearch: () -> Unit,
    activeProfile: ServerProfile? = null,
    pendingLinksCount: Int = 0,
    onOpenSettings: () -> Unit = {}
) {
    var showSortMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(BackgroundLight)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SectionPillSwitcher(
                selectedSection = MainGallerySection.CREATORS,
                onSelectSection = onSelectSection
            )

            Surface(shape = RoundedCornerShape(10.dp), color = SurfaceElevated) {
                Text(
                    text = "$totalCreators",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = onToggleSearch, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.Search, contentDescription = "Search creators", tint = TextPrimary, modifier = Modifier.size(20.dp))
            }

            Box {
                IconButton(onClick = { showSortMenu = true }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.SwapVert, contentDescription = "Sort creators", tint = Accent, modifier = Modifier.size(20.dp))
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    CreatorSortOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option.label,
                                    fontWeight = if (option == currentSort) FontWeight.Bold else FontWeight.Normal,
                                    color = if (option == currentSort) Accent else TextPrimary
                                )
                            },
                            onClick = {
                                onSortSelected(option)
                                showSortMenu = false
                            }
                        )
                    }
                }
            }

            SettingsEntryButton(
                activeProfile = activeProfile,
                pendingLinksCount = pendingLinksCount,
                onClick = onOpenSettings
            )
        }
    }
}

@Composable
internal fun CreatorAlbumsTopBar(
    creatorName: String,
    albumCount: Int,
    currentSort: AlbumSortOption,
    onSortSelected: (AlbumSortOption) -> Unit,
    onToggleSearch: () -> Unit,
    onBack: () -> Unit
) {
    var showSortMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(BackgroundLight)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Creators", tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                val displayName = if (creatorName.startsWith("@")) creatorName else "@$creatorName"
                Text(
                    text = displayName,
                    fontSize = 16.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$albumCount ${if (albumCount == 1) "item" else "items"}",
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            IconButton(onClick = onToggleSearch, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.Search, contentDescription = "Search albums", tint = TextPrimary, modifier = Modifier.size(20.dp))
            }

            Box {
                IconButton(onClick = { showSortMenu = true }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.SwapVert, contentDescription = "Sort albums", tint = Accent, modifier = Modifier.size(20.dp))
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    AlbumSortOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option.label,
                                    fontWeight = if (option == currentSort) FontWeight.Bold else FontWeight.Normal,
                                    color = if (option == currentSort) Accent else TextPrimary
                                )
                            },
                            onClick = {
                                onSortSelected(option)
                                showSortMenu = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CreatorsListScreen(
    creators: List<CreatorGroup>,
    isBlurMedia: Boolean = false,
    onSelectCreator: (String) -> Unit
) {
    if (creators.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text("No creators found", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(creators, key = { it.name }) { creator ->
                CreatorCard(
                    creator = creator,
                    isBlurMedia = isBlurMedia,
                    onClick = { onSelectCreator(creator.name) }
                )
            }
        }
    }
}

@Composable
private fun CreatorCard(
    creator: CreatorGroup,
    isBlurMedia: Boolean = false,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SurfaceLight,
        border = BorderStroke(1.dp, BorderSubtle.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                val initial = creator.name.trimStart('@').firstOrNull()?.uppercaseChar()?.toString() ?: "C"
                Text(
                    text = initial,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = Accent,
                    fontFamily = FontFamily.Serif
                )
                if (creator.latestThumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(creator.latestThumbnailUrl)
                            .crossfade(false)
                            .build(),
                        contentDescription = creator.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().privacyBlur(isBlurMedia)
                    )
                    PrivacyBlurOverlay(isBlurMedia)
                }
            }

            Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                val displayName = if (creator.name.startsWith("@")) creator.name else "@${creator.name}"
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${creator.albums.size} ${if (creator.albums.size == 1) "item" else "items"} • ${creator.totalMediaCount} media",
                    fontSize = 11.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun CreatorAlbumsScreen(
    albums: List<ArchiveItem>,
    searchQuery: String,
    sortOption: AlbumSortOption,
    baseUrl: String,
    cacheManager: MediaCacheManager,
    cachedItemIds: Set<Long>,
    isBlurMedia: Boolean = false,
    favoriteIds: Set<Long>,
    onToggleFavorite: (Long) -> Unit,
    onOpenAlbum: (ArchiveItem) -> Unit
) {
    val sortedAlbums = remember(albums, sortOption) {
        when (sortOption) {
            AlbumSortOption.NEWEST -> albums.sortedByDescending { it.id }
            AlbumSortOption.OLDEST -> albums.sortedBy { it.id }
            AlbumSortOption.MEDIA_COUNT -> albums.sortedByDescending { it.totalMediaCount }
            AlbumSortOption.TITLE -> albums.sortedBy { it.effectiveTitle.lowercase() }
        }
    }
    val filteredAlbums = remember(sortedAlbums, searchQuery) {
        if (searchQuery.isBlank()) sortedAlbums
        else sortedAlbums.filter { it.text.contains(searchQuery, ignoreCase = true) || it.id.toString().contains(searchQuery) }
    }

    if (filteredAlbums.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text("No albums found", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filteredAlbums, key = { it.id }) { album ->
                CreatorAlbumItemCard(
                    album = album,
                    baseUrl = baseUrl,
                    cacheManager = cacheManager,
                    isCachedLocally = cachedItemIds.contains(album.id),
                    isBlurMedia = isBlurMedia,
                    isFavorite = favoriteIds.contains(album.id),
                    onToggleFavorite = { onToggleFavorite(album.id) },
                    onClick = { onOpenAlbum(album) }
                )
            }
        }
    }
}

@Composable
private fun CreatorAlbumItemCard(
    album: ArchiveItem,
    baseUrl: String,
    cacheManager: MediaCacheManager,
    isCachedLocally: Boolean,
    isBlurMedia: Boolean = false,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val thumbUrl = remember(album.id, album.thumbnailUrl, album.localUrl, baseUrl, isCachedLocally) {
        album.resolveThumbnailUrl(baseUrl, cacheManager)
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SurfaceLight,
        border = BorderStroke(1.dp, BorderSubtle.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 5f)
                    .background(Color(0xFF141110)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Collections,
                    contentDescription = null,
                    tint = BorderSubtle,
                    modifier = Modifier.size(32.dp)
                )
                if (thumbUrl.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(thumbUrl)
                            .crossfade(false)
                            .build(),
                        contentDescription = album.text,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().privacyBlur(isBlurMedia)
                    )
                    PrivacyBlurOverlay(isBlurMedia)
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(44.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (isFavorite) Accent else Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                MediaBreakdownBadge(
                    videoCount = album.videoCount,
                    photoCount = album.photoCount,
                    fallbackTotal = album.totalMediaCount,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                )
            }

            Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                Text(
                    text = album.text.ifBlank { "Album #${album.id}" },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = TextPrimary,
                    lineHeight = 16.sp
                )
            }
        }
    }
}
