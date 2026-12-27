package com.bookmedia.gallery.data

import com.bookmedia.gallery.ui.formatDuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpersTest {

    @Test
    fun originAuthMatchesSameOriginIncludingDefaultPorts() {
        assertTrue(OriginAuth.isSameOrigin("http://192.168.18.11:8080/api/archives", "http://192.168.18.11:8080"))
        assertTrue(OriginAuth.isSameOrigin("https://archie.example.com:443/media/1/a.jpg", "https://archie.example.com"))
        assertTrue(OriginAuth.isSameOrigin("http://archie.example.com:80/api", "http://archie.example.com/"))
        assertFalse(OriginAuth.isSameOrigin("https://lh3.googleusercontent.com/avatar.jpg", "https://archie.example.com"))
        assertFalse(OriginAuth.isSameOrigin("http://192.168.18.11:9090/api", "http://192.168.18.11:8080"))
        assertFalse(OriginAuth.isSameOrigin("https://192.168.18.11:8080/api", "http://192.168.18.11:8080"))
    }

    @Test
    fun urlExtractorDeduplicatesAndTrimsTrailingPunctuation() {
        val text = "Check this out (https://x.com/a/status/1), and https://x.com/a/status/1! Also https://instagram.com/p/xyz."
        val urls = UrlExtractor.extractUrls(text)
        assertEquals(
            listOf("https://x.com/a/status/1", "https://instagram.com/p/xyz"),
            urls
        )
        val payload = UrlExtractor.buildSharePayload(text)
        assertNotNull(payload)
        assertEquals("https://x.com/a/status/1\nhttps://instagram.com/p/xyz", payload?.payload)
        assertNull(UrlExtractor.buildSharePayload("   "))
    }

    @Test
    fun formatDurationHandlesMinutesAndHours() {
        assertEquals("00:00", formatDuration(0L))
        assertEquals("01:05", formatDuration(65_000L))
        assertEquals("1:15:12", formatDuration((75L * 60L + 12L) * 1000L))
    }
}
