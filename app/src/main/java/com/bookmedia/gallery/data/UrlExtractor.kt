package com.bookmedia.gallery.data

object UrlExtractor {
    private val URL_REGEX = Regex("https?://[\\w\\d:#@%/;$()~_?\\+-=\\\\.&]+")
    private val TRAILING_PUNCTUATION = charArrayOf('.', ',', ')', ']', '}', ';', '!', '"', '\'')

    fun extractUrls(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        return URL_REGEX.findAll(text)
            .map { it.value.trimEnd(*TRAILING_PUNCTUATION) }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()
    }

    fun buildSharePayload(sharedText: String): SharePayload? {
        val trimmed = sharedText.trim()
        if (trimmed.isBlank()) return null
        val matches = extractUrls(trimmed)
        return if (matches.isNotEmpty()) {
            SharePayload(
                payload = matches.joinToString("\n"),
                urls = matches
            )
        } else {
            SharePayload(
                payload = trimmed,
                urls = listOf(trimmed)
            )
        }
    }
}

data class SharePayload(
    val payload: String,
    val urls: List<String>
)
