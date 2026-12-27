package com.bookmedia.gallery.data

import java.net.URI

object OriginAuth {
    fun isSameOrigin(targetUrl: String, baseUrl: String): Boolean {
        val cleanTarget = targetUrl.trim()
        val cleanBase = baseUrl.trim()
        if (cleanTarget.isBlank() || cleanBase.isBlank()) return false
        val targetUri = runCatching { URI(cleanTarget) }.getOrNull() ?: return false
        val baseUri = runCatching { URI(cleanBase) }.getOrNull() ?: return false
        val targetScheme = targetUri.scheme?.lowercase() ?: return false
        val baseScheme = baseUri.scheme?.lowercase() ?: return false
        val targetHost = targetUri.host?.lowercase() ?: return false
        val baseHost = baseUri.host?.lowercase() ?: return false
        return targetScheme == baseScheme &&
            targetHost == baseHost &&
            effectivePort(targetUri.port, targetScheme) == effectivePort(baseUri.port, baseScheme)
    }

    private fun effectivePort(port: Int, scheme: String): Int = when {
        port > 0 -> port
        scheme == "https" -> 443
        scheme == "http" -> 80
        else -> -1
    }
}
