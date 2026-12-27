package com.bookmedia.gallery.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveItemTest {

    @Test
    fun cloudOnlyPhotoInSummaryModeIsNotClassifiedAsVideo() {
        val item = ArchiveItem(
            id = 42L,
            platform = "x",
            submittedUrl = "https://x.com/alice/status/123456",
            thumbnailUrl = "/media/42/thumb.jpg",
            previewUrl = "",
            localFiles = emptyList(),
            mediaItems = emptyList()
        )
        assertFalse(item.isVideo)
        assertEquals(0, item.videoCount)
        assertEquals(1, item.photoCount)
    }

    @Test
    fun cloudOnlyVideoWithPreviewOrVideoPlatformIsClassifiedAsVideo() {
        val tiktok = ArchiveItem(
            id = 1L,
            platform = "tiktok",
            submittedUrl = "https://www.tiktok.com/@bob/video/999",
            thumbnailUrl = "/media/1/thumb.jpg"
        )
        val xReelWithPreview = ArchiveItem(
            id = 2L,
            platform = "x",
            submittedUrl = "https://x.com/bob/status/888",
            thumbnailUrl = "/media/2/thumb.jpg",
            previewUrl = "/media/2/preview.webp"
        )
        assertTrue(tiktok.isVideo)
        assertTrue(xReelWithPreview.isVideo)
    }

    @Test
    fun resolvePlayableMediaUrlDoesNotDoublePrefixAbsoluteUrl() {
        val item = ArchiveItem(
            id = 7L,
            platform = "x",
            localUrl = "https://cdn.example.com/videos/clip.mp4",
            storedLocally = true
        )
        assertEquals(
            "https://cdn.example.com/videos/clip.mp4",
            item.resolvePlayableMediaUrl("http://192.168.18.11:8080")
        )
    }

    @Test
    fun encodeUrlPathEncodesSpacesAndPreservesQuery() {
        val encoded = ArchiveItem.encodeUrlPath("http://host:8080/media/5/my video (1).mp4?token=a+b")
        assertEquals("http://host:8080/media/5/my%20video%20(1).mp4?token=a+b", encoded)
    }

    @Test
    fun resolveMediaListSuppressesUrlForCloudOnlyVideo() {
        val item = ArchiveItem(
            id = 10L,
            platform = "x",
            mediaItems = listOf(
                MediaItemInfo(index = 1, filename = "clip.mp4", type = "video", isLocal = false)
            )
        )
        val entries = item.resolveMediaList("http://192.168.18.11:8080")
        assertEquals(1, entries.size)
        assertTrue(entries[0].isVideo)
        assertFalse(entries[0].isLocal)
        assertEquals("", entries[0].url)
    }

    @Test
    fun buildCachedFallbackEntriesHandlesMixedPhotoAndVideoAlbum() {
        val tmpDir = java.nio.file.Files.createTempDirectory("archie_cache_test").toFile()
        try {
            val photo = java.io.File(tmpDir, "01_pic.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val video = java.io.File(tmpDir, "02_clip.mp4").apply { writeBytes(byteArrayOf(4, 5, 6, 7)) }
            val entries = ArchiveItem.buildCachedFallbackEntries(listOf(photo, video), "file:///thumb.jpg")
            assertEquals(2, entries.size)
            assertFalse(entries[0].isVideo)
            assertTrue(entries[0].isLocal)
            assertEquals("file://${photo.absolutePath}", entries[0].url)
            assertEquals("file://${photo.absolutePath}", entries[0].thumbnailUrl)
            assertTrue(entries[1].isVideo)
            assertTrue(entries[1].isLocal)
            assertEquals("file://${video.absolutePath}", entries[1].url)
            assertEquals("file:///thumb.jpg", entries[1].thumbnailUrl)
            assertEquals(4L, entries[1].size)
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}
