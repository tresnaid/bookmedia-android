package com.bookmedia.gallery.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.bookmedia.gallery.data.MediaCacheManager
import com.bookmedia.gallery.data.ServerProfile
import com.bookmedia.gallery.model.ArchiveItem

@Composable
internal fun GalleryMediaTopBar(
    onSelectSection: (MainGallerySection) -> Unit,
    isFavoritesOnly: Boolean,
    onToggleFavoritesOnly: () -> Unit,
    isBlurMedia: Boolean = false,
    onToggleBlurMedia: () -> Unit = {},
    hasActiveFilter: Boolean = false,
    activeProfile: ServerProfile? = null,
    pendingLinksCount: Int = 0,
    onOpenSearch: () -> Unit,
    onOpenBrowseOptions: () -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(BackgroundLight)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        SectionPillSwitcher(
            selectedSection = MainGallerySection.MEDIA,
            onSelectSection = onSelectSection
        )

        Row(horizontalArrangement = Arrangement.spacedBy(1.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onToggleBlurMedia,
                modifier = Modifier
                    .size(36.dp)
                    .background(if (isBlurMedia) Color(0xFFF3E2E2) else Color.Transparent, RoundedCornerShape(8.dp))
            ) {
                Icon(
                    imageVector = if (isBlurMedia) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (isBlurMedia) "Unblur media" else "Blur media",
                    tint = if (isBlurMedia) Accent else TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onOpenSearch, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Search, contentDescription = "Search media", tint = TextPrimary, modifier = Modifier.size(19.dp))
            }
            Box(modifier = Modifier.size(36.dp)) {
                IconButton(onClick = onOpenBrowseOptions, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Default.Tune,
                        contentDescription = "Browse options",
                        tint = if (hasActiveFilter) Accent else TextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                if (hasActiveFilter) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 6.dp)
                            .size(7.dp)
                            .background(Accent, CircleShape)
                    )
                }
            }
            IconButton(
                onClick = onToggleFavoritesOnly,
                modifier = Modifier
                    .size(36.dp)
                    .background(if (isFavoritesOnly) Color(0xFFF3E2E2) else Color.Transparent, RoundedCornerShape(8.dp))
            ) {
                Icon(
                    imageVector = if (isFavoritesOnly) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorites",
                    tint = if (isFavoritesOnly) Accent else TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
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
internal fun MediaGrid(
    items: List<ArchiveItem>,
    baseUrl: String,
    gridAspect: GridAspect,
    cacheManager: MediaCacheManager,
    cachedItemIds: Set<Long>,
    isBlurMedia: Boolean = false,
    favoriteIds: Set<Long>,
    onItemClick: (Int) -> Unit,
    onOpenVerticalReader: (ArchiveItem) -> Unit = {}
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(0.dp),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        itemsIndexed(
            items = items,
            key = { _, item -> item.id },
            contentType = { _, _ -> "media_tile" }
        ) { index, item ->
            MediaGridThumbnail(
                item = item,
                baseUrl = baseUrl,
                aspectRatio = gridAspect.ratio,
                cacheManager = cacheManager,
                isCachedLocally = cachedItemIds.contains(item.id),
                isBlurMedia = isBlurMedia,
                isFavorite = favoriteIds.contains(item.id),
                onClick = { onItemClick(index) },
                onOpenVerticalReader = onOpenVerticalReader
            )
        }
    }
}

@Composable
internal fun MediaGridThumbnail(
    item: ArchiveItem,
    baseUrl: String,
    aspectRatio: Float,
    cacheManager: MediaCacheManager,
    isCachedLocally: Boolean,
    isBlurMedia: Boolean = false,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onOpenVerticalReader: (ArchiveItem) -> Unit = {}
) {
    val context = LocalContext.current
    val imageSource = remember(item.id, item.thumbnailUrl, item.localUrl, baseUrl, isCachedLocally) {
        item.resolveThumbnailUrl(baseUrl, cacheManager)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .background(SurfaceElevated)
            .clickable(onClick = onClick)
    ) {
        var imageFailed by remember(imageSource) { mutableStateOf(imageSource.isBlank()) }

        if (imageSource.isNotBlank() && !imageFailed) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(imageSource)
                    .crossfade(false)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .privacyBlur(isBlurMedia),
                onError = { imageFailed = true }
            )
            PrivacyBlurOverlay(isBlurMedia)
        }

        if (imageFailed) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SurfaceElevated),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (item.isVideo) Icons.Default.Videocam else Icons.Default.BrokenImage,
                    contentDescription = "No Media",
                    tint = TextSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        if (isCachedLocally) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.OfflinePin,
                    contentDescription = "Saved on phone",
                    tint = Color(0xFF275A3C),
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        if (item.isCarousel || item.totalMediaCount > 1) {
            if (isFavorite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .size(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Favorite",
                        tint = Accent,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            MediaBreakdownBadge(
                videoCount = item.videoCount,
                photoCount = item.photoCount,
                fallbackTotal = item.totalMediaCount,
                modifier = Modifier
                    .align(if (isFavorite) Alignment.BottomStart else Alignment.TopStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onOpenVerticalReader(item) }
            )
        } else {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isFavorite) {
                    Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = "Favorite",
                            tint = Accent,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color(0xFF1E1715).copy(alpha = 0.88f)
                ) {
                    Icon(
                        imageVector = if (item.isVideo) Icons.Default.Videocam else Icons.Default.Image,
                        contentDescription = if (item.isVideo) "Video" else "Image",
                        tint = Color.White,
                        modifier = Modifier
                            .padding(horizontal = 4.dp, vertical = 3.dp)
                            .size(12.dp)
                    )
                }
            }
        }
    }
}
