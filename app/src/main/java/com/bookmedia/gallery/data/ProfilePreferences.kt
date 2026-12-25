package com.bookmedia.gallery.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class PendingSharedLink(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val errorReason: String = "Server offline",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val lastTriedAtMillis: Long? = null
)

@Serializable
data class ServerProfile(
    val id: String,
    val name: String,
    val url: String,
    val token: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val userPicture: String = "",
    val userRole: String = ""
)

class ProfilePreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("bookmedia_profiles_pref", Context.MODE_PRIVATE)

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    @Volatile private var cachedProfiles: List<ServerProfile>? = null
    @Volatile private var cachedActiveId: String? = null
    @Volatile private var cachedActiveProfile: ServerProfile? = null

    companion object {
        private const val KEY_PROFILES = "saved_server_profiles"
        private const val KEY_BLUR_MEDIA = "blur_media"
        private const val KEY_ACTIVE_ID = "active_profile_id"
        private const val KEY_GRID_ASPECT = "grid_aspect"
        private const val KEY_FAVORITES = "user_favorites_set"
        private const val KEY_AUTO_CACHE = "auto_cache_favorites"
        private const val KEY_FAILED_SHARED_LINKS = "failed_shared_links"
        private const val DEFAULT_URL = "http://192.168.18.11:8080"
    }

    fun getProfiles(): List<ServerProfile> {
        cachedProfiles?.let { return it }
        val serialized = prefs.getString(KEY_PROFILES, null)
        if (serialized.isNullOrBlank()) {
            val defaultList = listOf(
                ServerProfile(id = "default", name = "Home WiFi", url = DEFAULT_URL)
            )
            saveProfiles(defaultList)
            return defaultList
        }
        val parsed = try {
            json.decodeFromString<List<ServerProfile>>(serialized)
        } catch (e: Exception) {
            listOf(ServerProfile(id = "default", name = "Home WiFi", url = DEFAULT_URL))
        }
        cachedProfiles = parsed
        return parsed
    }

    fun saveProfiles(profiles: List<ServerProfile>) {
        cachedProfiles = profiles
        cachedActiveProfile = null
        val serialized = json.encodeToString(profiles)
        prefs.edit().putString(KEY_PROFILES, serialized).apply()
    }

    fun getActiveProfileId(): String {
        cachedActiveId?.let { return it }
        val id = prefs.getString(KEY_ACTIVE_ID, "default") ?: "default"
        cachedActiveId = id
        return id
    }

    fun setActiveProfileId(id: String) {
        cachedActiveId = id
        cachedActiveProfile = null
        prefs.edit().putString(KEY_ACTIVE_ID, id).apply()
    }

    fun getGridAspect(): String {
        return prefs.getString(KEY_GRID_ASPECT, "square") ?: "square"
    }

    fun setGridAspect(value: String) {
        prefs.edit().putString(KEY_GRID_ASPECT, value).apply()
    }

    fun getBlurMedia(): Boolean {
        return prefs.getBoolean(KEY_BLUR_MEDIA, false)
    }

    fun setBlurMedia(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLUR_MEDIA, enabled).apply()
    }

    fun getActiveProfile(): ServerProfile {
        cachedActiveProfile?.let { return it }
        val list = getProfiles()
        val activeId = getActiveProfileId()
        val resolved = list.firstOrNull { it.id == activeId } ?: list.firstOrNull() ?: ServerProfile(
            id = "default",
            name = "Home WiFi",
            url = DEFAULT_URL
        )
        cachedActiveProfile = resolved
        return resolved
    }

    fun getActiveToken(): String = getActiveProfile().token.trim()

    fun getFavoriteIds(): Set<Long> {
        val set = prefs.getStringSet(KEY_FAVORITES, emptySet()) ?: emptySet()
        return set.mapNotNull { it.toLongOrNull() }.toSet()
    }

    fun toggleFavorite(id: Long): Boolean {
        val current = getFavoriteIds().toMutableSet()
        val isNowFav = if (current.contains(id)) {
            current.remove(id)
            false
        } else {
            current.add(id)
            true
        }
        prefs.edit().putStringSet(KEY_FAVORITES, current.map { it.toString() }.toSet()).apply()
        return isNowFav
    }

    fun isFavorite(id: Long): Boolean {
        return getFavoriteIds().contains(id)
    }

    fun getAutoCacheFavorites(): Boolean {
        return prefs.getBoolean(KEY_AUTO_CACHE, true)
    }

    fun setAutoCacheFavorites(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CACHE, enabled).apply()
    }

    fun getFailedSharedLinks(): List<PendingSharedLink> {
        val serialized = prefs.getString(KEY_FAILED_SHARED_LINKS, null) ?: return emptyList()
        if (serialized.isBlank()) return emptyList()
        return try {
            json.decodeFromString<List<PendingSharedLink>>(serialized)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveFailedSharedLinks(links: List<PendingSharedLink>) {
        val serialized = json.encodeToString(links)
        prefs.edit().putString(KEY_FAILED_SHARED_LINKS, serialized).apply()
    }

    fun enqueueFailedSharedLinks(urls: List<String>, errorReason: String): List<PendingSharedLink> {
        val current = getFailedSharedLinks().toMutableList()
        val now = System.currentTimeMillis()
        for (rawUrl in urls) {
            val trimmed = rawUrl.trim()
            if (trimmed.isBlank()) continue
            val existingIdx = current.indexOfFirst { it.url == trimmed }
            if (existingIdx >= 0) {
                current[existingIdx] = current[existingIdx].copy(
                    errorReason = errorReason,
                    lastTriedAtMillis = now
                )
            } else {
                current.add(
                    0,
                    PendingSharedLink(
                        url = trimmed,
                        errorReason = errorReason,
                        createdAtMillis = now,
                        lastTriedAtMillis = now
                    )
                )
            }
        }
        saveFailedSharedLinks(current)
        return current
    }
}
