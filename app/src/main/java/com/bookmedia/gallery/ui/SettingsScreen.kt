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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.bookmedia.gallery.BuildConfig
import com.bookmedia.gallery.data.ProfilePreferences
import com.bookmedia.gallery.data.ServerProfile

@Composable
internal fun ServerProfilesScreen(
    profiles: List<ServerProfile>,
    activeProfile: ServerProfile?,
    autoCacheFavorites: Boolean = true,
    cacheSizeMb: Float = 0f,
    savedMediaCount: Int = 0,
    savedMediaBytes: Long = 0L,
    updateCacheSizeMb: Float = 0f,
    updateState: UpdateState = UpdateState.Idle,
    pendingLinksCount: Int = 0,
    onRefreshCacheSize: () -> Unit = {},
    onOpenPendingLinks: () -> Unit = {},
    onOpenSavedMedia: () -> Unit = {},
    onToggleAutoCache: () -> Unit = {},
    onClearCache: () -> Unit = {},
    onClearUpdateCache: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onSelectProfile: (ServerProfile) -> Unit,
    onAddOrUpdateProfile: (name: String, url: String, token: String, id: String?) -> Unit,
    onDeleteProfile: (ServerProfile) -> Unit,
    onSignInWithPassport: (ServerProfile) -> Unit = {},
    onSignOut: () -> Unit = {},
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var isAdding by remember { mutableStateOf(false) }
    var profileName by remember { mutableStateOf("") }
    var profileUrl by remember { mutableStateOf(ProfilePreferences.DEFAULT_URL) }
    var showClearAllConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onRefreshCacheSize()
    }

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
                Text(
                    text = "Account & Settings",
                    fontSize = 22.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
            }
            HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f))

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SurfaceElevated,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Account", "Sync & Storage", "App").forEachIndexed { index, title ->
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
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = title,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) Accent else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (index == 1 && pendingLinksCount > 0) {
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Surface(shape = CircleShape, color = Accent) {
                                        Text(
                                            text = pendingLinksCount.toString(),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (selectedTab == 0) {
                    item {
                        Text("ACCOUNT", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary, letterSpacing = 0.8.sp)
                    }

                    item {
                        val isSignedIn = activeProfile != null && activeProfile.token.isNotBlank()
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SurfaceElevated,
                            border = BorderStroke(1.dp, BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (activeProfile != null && activeProfile.token.isNotBlank()) {
                                val displayName = activeProfile.userName.ifBlank {
                                    activeProfile.userEmail.substringBefore("@")
                                }.ifBlank { "Passport Account" }
                                val roleLabel = when (activeProfile.userRole.lowercase()) {
                                    "admin" -> "Admin"
                                    "user" -> "Member"
                                    else -> activeProfile.userRole.replaceFirstChar { it.uppercase() }
                                }
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        AccountAvatar(
                                            pictureUrl = activeProfile.userPicture,
                                            displayName = displayName,
                                            isSignedIn = true,
                                            size = 52.dp
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = displayName,
                                                    fontSize = 17.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (roleLabel.isNotBlank()) {
                                                    Surface(color = Accent.copy(alpha = 0.12f), shape = RoundedCornerShape(6.dp)) {
                                                        Text(
                                                            text = roleLabel,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = Accent,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            if (activeProfile.userEmail.isNotBlank()) {
                                                Text(
                                                    text = activeProfile.userEmail,
                                                    fontSize = 13.sp,
                                                    color = TextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = "Connected to ${activeProfile.name}",
                                                fontSize = 11.sp,
                                                color = Color(0xFF2F6B45),
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }

                                    HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f))

                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = BackgroundLight,
                                            border = BorderStroke(1.dp, BorderSubtle),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(40.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onSignInWithPassport(activeProfile) }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("Refresh session", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFFFDF2F2),
                                            border = BorderStroke(1.dp, Color(0xFFEBC8C8)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(40.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onSignOut() }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("Sign out", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF9E2A2B))
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        AccountAvatar(pictureUrl = "", displayName = "Archie", isSignedIn = false, size = 46.dp)
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "Sign in to Archie",
                                                fontSize = 18.sp,
                                                fontFamily = FontFamily.Serif,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TextPrimary
                                            )
                                            Text(
                                                text = "Connect your Passport account on ${activeProfile?.name ?: "this host"} to archive shared links and access your library.",
                                                fontSize = 12.sp,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                    if (activeProfile != null) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Accent,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(44.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onSignInWithPassport(activeProfile) }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("Continue with Passport", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("SERVER HOSTS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary, letterSpacing = 0.8.sp)
                            Text(
                                text = if (isAdding) "Cancel" else "+ Add host",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Accent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { isAdding = !isAdding }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    items(profiles, key = { it.id }) { profile ->
                        val isActive = profile.id == activeProfile?.id
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectProfile(profile) },
                            color = if (isActive) SurfaceElevated else BackgroundLight,
                            border = BorderStroke(1.dp, if (isActive) Accent else BorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(profile.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                        if (isActive) {
                                            Surface(color = Color(0xFFD8EADF), shape = RoundedCornerShape(4.dp)) {
                                                Text(
                                                    text = "Active",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color(0xFF2F6B45),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(profile.url, fontSize = 12.sp, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (!isActive) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Switch", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Accent)
                                        if (profiles.size > 1) {
                                            IconButton(onClick = { onDeleteProfile(profile) }, modifier = Modifier.size(36.dp)) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete ${profile.name}", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isAdding) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SurfaceElevated,
                                border = BorderStroke(1.dp, BorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        "New server host",
                                        fontSize = 17.sp,
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary
                                    )
                                    OutlinedTextField(
                                        value = profileName,
                                        onValueChange = { profileName = it },
                                        label = { Text("Profile name") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = Color.White,
                                            unfocusedContainerColor = Color.White,
                                            focusedTextColor = TextPrimary,
                                            unfocusedTextColor = TextPrimary,
                                            focusedBorderColor = BorderSubtle,
                                            unfocusedBorderColor = BorderSubtle
                                        )
                                    )
                                    OutlinedTextField(
                                        value = profileUrl,
                                        onValueChange = { profileUrl = it },
                                        label = { Text("Server URL") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = Color.White,
                                            unfocusedContainerColor = Color.White,
                                            focusedTextColor = TextPrimary,
                                            unfocusedTextColor = TextPrimary,
                                            focusedBorderColor = BorderSubtle,
                                            unfocusedBorderColor = BorderSubtle
                                        )
                                    )
                                    TextButton(
                                        onClick = {
                                            if (profileUrl.isNotBlank()) {
                                                onAddOrUpdateProfile(profileName, profileUrl, "", null)
                                                profileName = ""
                                                isAdding = false
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                            .background(Accent, RoundedCornerShape(8.dp))
                                    ) {
                                        Text("Save host", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }

                if (selectedTab == 1) {
                    item {
                        Text("OFFLINE QUEUE & CACHE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary, letterSpacing = 0.8.sp)
                    }

                    item {
                        Surface(shape = RoundedCornerShape(10.dp), color = SurfaceElevated, modifier = Modifier.fillMaxWidth()) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .clickable { onOpenPendingLinks() }
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Pending Shared Links", fontSize = 14.sp, color = TextPrimary)
                                        Text(
                                            text = if (pendingLinksCount == 0) {
                                                "No failed links queued"
                                            } else {
                                                "$pendingLinksCount link${if (pendingLinksCount == 1) "" else "s"} waiting to sync"
                                            },
                                            fontSize = 11.sp,
                                            color = if (pendingLinksCount > 0) Accent else TextSecondary
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (pendingLinksCount > 0) {
                                            Surface(shape = CircleShape, color = Accent.copy(alpha = 0.14f)) {
                                                Text(
                                                    text = pendingLinksCount.toString(),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Accent,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = "Open Pending Shared Links",
                                            tint = TextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .clickable { onToggleAutoCache() }
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("Save favorites to phone", fontSize = 14.sp, color = TextPrimary)
                                        Text("Keep starred media inside the app", fontSize = 11.sp, color = TextSecondary)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(width = 44.dp, height = 24.dp)
                                            .background(if (autoCacheFavorites) Color(0xFFD8EADF) else BorderSubtle, CircleShape)
                                            .padding(start = if (autoCacheFavorites) 20.dp else 0.dp),
                                        contentAlignment = if (autoCacheFavorites) Alignment.CenterEnd else Alignment.CenterStart
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .background(if (autoCacheFavorites) Color(0xFF2F6B45) else SurfaceLight, CircleShape)
                                        )
                                    }
                                }
                                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .clickable { onOpenSavedMedia() }
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Manage saved media", fontSize = 14.sp, color = TextPrimary)
                                        val savedSummary = if (savedMediaCount == 0) {
                                            "No items saved on this phone"
                                        } else {
                                            "$savedMediaCount ${if (savedMediaCount == 1) "item" else "items"} · ${com.bookmedia.gallery.model.formatBytes(savedMediaBytes)} — tap to remove one"
                                        }
                                        Text(savedSummary, fontSize = 11.sp, color = TextSecondary)
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Manage saved media",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Phone storage: ${"%.1f".format(cacheSizeMb)} MB",
                                        fontSize = 14.sp,
                                        color = TextPrimary
                                    )
                                    TextButton(onClick = { showClearAllConfirm = true }) {
                                        Text("Clear all", color = Color(0xFF9E2A2B), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }

                if (selectedTab == 2) {
                    item {
                        Text("APPLICATION", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary, letterSpacing = 0.8.sp)
                    }

                    item {
                        Surface(shape = RoundedCornerShape(10.dp), color = SurfaceElevated, modifier = Modifier.fillMaxWidth()) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "archie v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                        fontSize = 14.sp,
                                        color = TextSecondary
                                    )
                                    TextButton(onClick = onCheckForUpdates) {
                                        Text(
                                            text = when (updateState) {
                                                is UpdateState.Checking -> "Checking..."
                                                is UpdateState.Available -> "Update Ready!"
                                                is UpdateState.UpToDate -> "Up to date"
                                                else -> "Check Update"
                                            },
                                            color = Accent,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Update APKs: ${"%.1f".format(updateCacheSizeMb)} MB",
                                        fontSize = 14.sp,
                                        color = TextPrimary
                                    )
                                    TextButton(onClick = onClearUpdateCache) {
                                        Text("Delete APKs", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearAllConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            containerColor = SurfaceLight,
            title = { Text("Clear all saved media?", color = TextPrimary, fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    "Removes all downloaded media and cached thumbnails (${"%.1f".format(cacheSizeMb)} MB) from this phone. You can download them again anytime.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearAllConfirm = false
                    onClearCache()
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
