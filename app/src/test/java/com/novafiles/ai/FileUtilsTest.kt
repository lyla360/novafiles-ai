package com.novafiles.ai

import com.novafiles.ai.data.FileCategory
import com.novafiles.ai.data.FileItem
import com.novafiles.ai.data.FileUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FileUtilsTest {

    @Test
    fun classifyExtension_detectsAllCoreTypes() {
        assertEquals(FileCategory.IMAGES, FileUtils.classifyExtension("JPG"))
        assertEquals(FileCategory.VIDEOS, FileUtils.classifyExtension("mkv"))
        assertEquals(FileCategory.AUDIO, FileUtils.classifyExtension("mp3"))
        assertEquals(FileCategory.PDF, FileUtils.classifyExtension("pdf"))
        assertEquals(FileCategory.DOCUMENTS, FileUtils.classifyExtension("md"))
        assertEquals(FileCategory.ARCHIVES, FileUtils.classifyExtension("zip"))
        assertEquals(FileCategory.APKS, FileUtils.classifyExtension("apk"))
        assertEquals(FileCategory.OTHER, FileUtils.classifyExtension("xyz"))
    }

    @Test
    fun formatBytes_humanReadable() {
        assertEquals("0 B", FileUtils.formatBytes(0))
        assertEquals("512 B", FileUtils.formatBytes(512))
        assertEquals("1.0 KB", FileUtils.formatBytes(1024))
        assertEquals("1.5 MB", FileUtils.formatBytes(1024L * 1536))
    }

    @Test
    fun sanitizeAndEnsureExtension_preservesExtension() {
        assertEquals("invoice_2026.pdf", FileUtils.ensureExtension("invoice/2026", "pdf"))
        assertEquals("report_final.pdf", FileUtils.ensureExtension("report:final.pdf", "pdf"))
        assertTrue(FileUtils.sanitizeFileName("   ").isNotBlank())
    }

    @Test
    fun groupDuplicatesByKey_computesReclaimableBytes() {
        val f1 = FileItem("/a/1.jpg", "1.jpg", false, 5000L, 100L, "jpg", FileCategory.IMAGES)
        val f2 = FileItem("/b/2.jpg", "2.jpg", false, 5000L, 200L, "jpg", FileCategory.IMAGES)
        val f3 = FileItem("/c/unique.jpg", "unique.jpg", false, 3000L, 300L, "jpg", FileCategory.IMAGES)

        val groups = FileUtils.groupDuplicatesByKey(
            listOf("hashA" to f1, "hashA" to f2, "hashB" to f3)
        )
        assertEquals(1, groups.size)
        assertEquals(5000L, groups.first().reclaimableBytes)
        assertEquals("/b/2.jpg", groups.first().files.first().path)
    }
}
