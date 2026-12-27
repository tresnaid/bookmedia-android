package com.bookmedia.gallery.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bookmedia.gallery.model.MediaFilter

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BrowseOptionsSheet(
    selectedMediaFilter: MediaFilter,
    availablePlatforms: List<String>,
    selectedPlatform: String?,
    isLocalOnly: Boolean,
    sortOrder: SortOrder,
    gridAspect: GridAspect,
    onApply: (MediaFilter, String?, Boolean, SortOrder, GridAspect) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) }
    var draftMediaFilter by remember(selectedMediaFilter) { mutableStateOf(selectedMediaFilter) }
    var draftPlatform by remember(selectedPlatform) { mutableStateOf(selectedPlatform) }
    var draftLocalOnly by remember(isLocalOnly) { mutableStateOf(isLocalOnly) }
    var draftSortOrder by remember(sortOrder) { mutableStateOf(sortOrder) }
    var draftGridAspect by remember(gridAspect) { mutableStateOf(gridAspect) }
    val navigationBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val hasActiveFilter = draftMediaFilter != MediaFilter.ALL || draftPlatform != null || draftLocalOnly
    val hasModifiedState = hasActiveFilter || draftSortOrder != SortOrder.NEWEST || draftGridAspect != GridAspect.SQUARE

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF2A201C).copy(alpha = 0.55f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BackgroundLight, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp + navigationBarPadding)
                .clickable(enabled = false) {},
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .background(BorderSubtle.copy(alpha = 0.8f), CircleShape)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Browse",
                    fontSize = 21.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (hasModifiedState) {
                        TextButton(
                            onClick = {
                                draftMediaFilter = MediaFilter.ALL
                                draftPlatform = null
                                draftLocalOnly = false
                                draftSortOrder = SortOrder.NEWEST
                                draftGridAspect = GridAspect.SQUARE
                            }
                        ) {
                            Text("Reset", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close options", tint = TextPrimary)
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SurfaceElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val filterLabel = if (hasActiveFilter) "Filter •" else "Filter"
                    val viewLabel = "View (${draftSortOrder.label} · ${draftGridAspect.label})"
                    listOf(filterLabel, viewLabel).forEachIndexed { index, title ->
                        val isSelected = selectedTab == index
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) SurfaceLight else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedTab = index }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = title,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) Accent else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (selectedTab == 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "MEDIA TYPE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary,
                            letterSpacing = 0.8.sp
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MediaFilter.entries.forEach { filter ->
                                val selected = filter == draftMediaFilter
                                val icon = when (filter) {
                                    MediaFilter.ALL -> Icons.Default.Collections
                                    MediaFilter.PHOTOS -> Icons.Default.Image
                                    MediaFilter.VIDEOS -> Icons.Default.Videocam
                                    MediaFilter.FAVORITES -> Icons.Default.Favorite
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) Accent.copy(alpha = 0.12f) else SurfaceLight,
                                    border = BorderStroke(1.dp, if (selected) Accent else BorderSubtle),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { draftMediaFilter = filter }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (selected) Accent else TextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = filter.label,
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) Accent else TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "PLATFORM",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary,
                            letterSpacing = 0.8.sp
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val allSelected = draftPlatform == null
                            Surface(
                                shape = RoundedCornerShape(100.dp),
                                color = if (allSelected) Accent.copy(alpha = 0.12f) else SurfaceLight,
                                border = BorderStroke(1.dp, if (allSelected) Accent else BorderSubtle),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .clickable { draftPlatform = null }
                            ) {
                                Text(
                                    text = "All Platforms",
                                    fontSize = 12.sp,
                                    fontWeight = if (allSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (allSelected) Accent else TextPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                            availablePlatforms.forEach { platform ->
                                val selected = draftPlatform.equals(platform, ignoreCase = true)
                                Surface(
                                    shape = RoundedCornerShape(100.dp),
                                    color = if (selected) Accent.copy(alpha = 0.12f) else SurfaceLight,
                                    border = BorderStroke(1.dp, if (selected) Accent else BorderSubtle),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .clickable { draftPlatform = if (selected) null else platform }
                                ) {
                                    Text(
                                        text = platform.uppercase(),
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) Accent else TextPrimary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { draftLocalOnly = !draftLocalOnly }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("On phone only", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                                Text("Show only media saved on this phone", fontSize = 11.sp, color = TextSecondary)
                            }
                            Switch(
                                checked = draftLocalOnly,
                                onCheckedChange = { draftLocalOnly = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Color(0xFF2F6B45),
                                    uncheckedThumbColor = SurfaceLight,
                                    uncheckedTrackColor = BorderSubtle,
                                    uncheckedBorderColor = Color.Transparent
                                )
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "SORT ORDER",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary,
                            letterSpacing = 0.8.sp
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SortOrder.entries.forEach { order ->
                                val selected = order == draftSortOrder
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) Accent.copy(alpha = 0.12f) else SurfaceLight,
                                    border = BorderStroke(1.dp, if (selected) Accent else BorderSubtle),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { draftSortOrder = order }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = order.label,
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) Accent else TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "GRID ASPECT",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary,
                            letterSpacing = 0.8.sp
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GridAspect.entries.forEach { aspect ->
                                val selected = aspect == draftGridAspect
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) Accent.copy(alpha = 0.12f) else SurfaceLight,
                                    border = BorderStroke(1.dp, if (selected) Accent else BorderSubtle),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { draftGridAspect = aspect }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "Grid ${aspect.label}",
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) Accent else TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        onApply(draftMediaFilter, draftPlatform, draftLocalOnly, draftSortOrder, draftGridAspect)
                        onDismiss()
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("Apply", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
