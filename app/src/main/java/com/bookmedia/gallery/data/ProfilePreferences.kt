package com.bookmedia.gallery.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import java.util.Base64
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

data class PendingShareSubmission(
    val payload: String,
    val count: Int
)

class ProfilePreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("bookmedia_profiles_pref", Context.MODE_PRIVATE)

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val secureRandom = SecureRandom()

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
        private const val KEY_ARCHIVE_ETAG_PREFIX = "archive_etag_"
        private const val KEY_OAUTH_STATE = "pending_oauth_state"
        private const val KEY_OAUTH_STATE_AT = "pending_oauth_state_at"
        private const val KEY_PENDING_SHARE_PAYLOAD = "pending_share_payload"
        private const val KEY_PENDING_SHARE_COUNT = "pending_share_count"
        private const val OAUTH_STATE_TTL_MS = 10L * 60L * 1000L
        const val DEFAULT_URL = "http://192.168.18.11:8080"
    }

    @Synchronized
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
        var migratedPlaintext = false
        val parsed = try {
            json.decodeFromString<List<ServerProfile>>(serialized).map { profile ->
                if (profile.token.isNotBlank() && !TokenCipher.isEncrypted(profile.token)) {
                    migratedPlaintext = true
                    profile
                } else {
                    profile.copy(token = TokenCipher.decrypt(profile.token))
                }
            }
        } catch (_: Exception) {
            listOf(ServerProfile(id = "default", name = "Home WiFi", url = DEFAULT_URL))
        }
        cachedProfiles = parsed
        if (migratedPlaintext) {
            saveProfiles(parsed)
        }
        return parsed
    }

    @Synchronized
    fun saveProfiles(profiles: List<ServerProfile>) {
        cachedProfiles = profiles
        cachedActiveProfile = null
        val encrypted = profiles.map { profile ->
            profile.copy(token = if (profile.token.isNotBlank()) TokenCipher.encrypt(profile.token) else "")
        }
        val serialized = json.encodeToString(encrypted)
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

    fun getGridAspect(): String =
        prefs.getString(KEY_GRID_ASPECT, "square") ?: "square"

    fun setGridAspect(value: String) {
        prefs.edit().putString(KEY_GRID_ASPECT, value).apply()
    }

    fun getBlurMedia(): Boolean =
        prefs.getBoolean(KEY_BLUR_MEDIA, false)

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

    fun getArchiveEtag(profileId: String): String =
        prefs.getString("$KEY_ARCHIVE_ETAG_PREFIX$profileId", "").orEmpty()

    fun setArchiveEtag(profileId: String, etag: String?) {
        val editor = prefs.edit()
        if (etag.isNullOrBlank()) {
            editor.remove("$KEY_ARCHIVE_ETAG_PREFIX$profileId")
        } else {
            editor.putString("$KEY_ARCHIVE_ETAG_PREFIX$profileId", etag)
        }
        editor.apply()
    }

    fun createOAuthState(): String {
        val bytes = ByteArray(18)
        secureRandom.nextBytes(bytes)
        val state = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        prefs.edit()
            .putString(KEY_OAUTH_STATE, state)
            .putLong(KEY_OAUTH_STATE_AT, System.currentTimeMillis())
            .apply()
        return state
    }

    fun consumeAndValidateOAuthState(returnedState: String?): Boolean {
        val expected = prefs.getString(KEY_OAUTH_STATE, null)
        val createdAt = prefs.getLong(KEY_OAUTH_STATE_AT, 0L)
        prefs.edit()
            .remove(KEY_OAUTH_STATE)
            .remove(KEY_OAUTH_STATE_AT)
            .apply()

        if (expected.isNullOrBlank()) return false
        val age = System.currentTimeMillis() - createdAt
        if (age < 0L || age > OAUTH_STATE_TTL_MS) return false
        // If the server echoes a state parameter, it must match our nonce.
        if (!returnedState.isNullOrBlank() && returnedState != expected) return false
        return true
    }

    fun savePendingShareSubmission(payload: String?, count: Int = 1) {
        val editor = prefs.edit()
        if (payload.isNullOrBlank()) {
            editor.remove(KEY_PENDING_SHARE_PAYLOAD)
            editor.remove(KEY_PENDING_SHARE_COUNT)
        } else {
            editor.putString(KEY_PENDING_SHARE_PAYLOAD, payload)
            editor.putInt(KEY_PENDING_SHARE_COUNT, count.coerceAtLeast(1))
        }
        editor.apply()
    }

    fun consumePendingShareSubmission(): PendingShareSubmission? {
        val payload = prefs.getString(KEY_PENDING_SHARE_PAYLOAD, null)
        if (payload.isNullOrBlank()) return null
        val count = prefs.getInt(KEY_PENDING_SHARE_COUNT, 1).coerceAtLeast(1)
        prefs.edit()
            .remove(KEY_PENDING_SHARE_PAYLOAD)
            .remove(KEY_PENDING_SHARE_COUNT)
            .apply()
        return PendingShareSubmission(payload, count)
    }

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

    fun getAutoCacheFavorites(): Boolean =
        prefs.getBoolean(KEY_AUTO_CACHE, true)

    fun setAutoCacheFavorites(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CACHE, enabled).apply()
    }

    @Synchronized
    fun getFailedSharedLinks(): List<PendingSharedLink> {
        val serialized = prefs.getString(KEY_FAILED_SHARED_LINKS, null) ?: return emptyList()
        if (serialized.isBlank()) return emptyList()
        return try {
            json.decodeFromString<List<PendingSharedLink>>(serialized)
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun saveFailedSharedLinks(links: List<PendingSharedLink>) {
        val serialized = json.encodeToString(links)
        prefs.edit().putString(KEY_FAILED_SHARED_LINKS, serialized).apply()
    }

    @Synchronized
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
