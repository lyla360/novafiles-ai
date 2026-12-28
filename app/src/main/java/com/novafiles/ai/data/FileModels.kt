package com.novafiles.ai.data

import kotlinx.serialization.Serializable
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

enum class FileCategory(val labelAr: String, val labelEn: String) {
    ALL("الكل", "All"),
    IMAGES("صور", "Images"),
    VIDEOS("فيديو", "Videos"),
    AUDIO("صوتيات", "Audio"),
    PDF("PDF", "PDF"),
    DOCUMENTS("مستندات", "Docs"),
    ARCHIVES("مضغوطة", "Archives"),
    APKS("APK", "APKs"),
    OTHER("أخرى", "Other")
}

enum class SortField(val labelAr: String, val labelEn: String) {
    NAME("الاسم", "Name"),
    SIZE("الحجم", "Size"),
    DATE("التاريخ", "Date"),
    TYPE("النوع", "Type")
}

enum class SortOrder { ASC, DESC }

data class FileItem(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
    val extension: String,
    val category: FileCategory,
    val childCount: Int = 0
) {
    val file: File get() = File(path)
    val mimeType: String get() = FileUtils.guessMimeType(extension)
}

data class StorageInfo(
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long,
    val usedFraction: Float
)

data class RamInfo(
    val totalBytes: Long,
    val availableBytes: Long,
    val usedBytes: Long,
    val usedFraction: Float,
    val isLowMemory: Boolean
)

data class BoostResult(
    val freedRamBytes: Long,
    val clearedCacheBytes: Long,
    val killedHintCount: Int,
    val beforeUsedBytes: Long,
    val afterUsedBytes: Long
)

data class DuplicateGroup(
    val sha256: String,
    val sizeEach: Long,
    val files: List<FileItem>
) {
    val reclaimableBytes: Long get() = if (files.size > 1) sizeEach * (files.size - 1) else 0L
}

data class CategoryBreakdown(
    val category: FileCategory,
    val totalBytes: Long,
    val count: Int
)

@Serializable
data class TrashEntry(
    val id: String,
    val originalPath: String,
    val trashedPath: String,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val deletedAt: Long
)

object FileUtils {
    private val imageExt = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif", "svg")
    private val videoExt = setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "flv", "wmv", "m4v", "ts")
    private val audioExt = setOf("mp3", "m4a", "wav", "flac", "ogg", "aac", "opus", "wma", "amr")
    private val pdfExt = setOf("pdf")
    private val docExt = setOf(
        "txt", "md", "markdown", "json", "xml", "csv", "log", "srt", "vtt",
        "doc", "docx", "xls", "xlsx", "ppt", "pptx", "rtf", "html", "htm",
        "css", "js", "ts", "kt", "java", "py", "sh", "yaml", "yml", "ini", "gradle"
    )
    private val archiveExt = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz")
    private val apkExt = setOf("apk", "apks", "xapk")
    private val editableTextExt = setOf(
        "txt", "md", "markdown", "json", "xml", "csv", "log", "srt", "vtt",
        "html", "htm", "css", "js", "kts", "kt", "java", "py", "sh", "yaml", "yml", "ini", "conf", "env", "sql"
    )

    fun classifyExtension(ext: String): FileCategory {
        val e = ext.lowercase(Locale.ROOT)
        return when {
            e in imageExt -> FileCategory.IMAGES
            e in videoExt -> FileCategory.VIDEOS
            e in audioExt -> FileCategory.AUDIO
            e in pdfExt -> FileCategory.PDF
            e in docExt -> FileCategory.DOCUMENTS
            e in archiveExt -> FileCategory.ARCHIVES
            e in apkExt -> FileCategory.APKS
            else -> FileCategory.OTHER
        }
    }

    fun isEditableText(ext: String): Boolean = ext.lowercase(Locale.ROOT) in editableTextExt

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return if (digitGroups == 0) {
            "$bytes B"
        } else {
            String.format(Locale.US, "%.1f %s", value, units[digitGroups])
        }
    }

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return "—"
        return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(millis))
    }

    fun sanitizeFileName(raw: String, fallback: String = "file"): String {
        val cleaned = raw
            .replace(Regex("[\\\\/:*?\"<>|\\r\\n\\t]+"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimEnd('.', ' ')
        return cleaned.ifBlank { fallback }.take(120)
    }

    fun ensureExtension(suggestedName: String, originalExt: String): String {
        val clean = sanitizeFileName(suggestedName)
        if (originalExt.isBlank()) return clean
        val dotExt = ".${originalExt.lowercase(Locale.ROOT)}"
        return if (clean.lowercase(Locale.ROOT).endsWith(dotExt)) clean else "$clean$dotExt"
    }

    fun guessMimeType(ext: String): String = when (ext.lowercase(Locale.ROOT)) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "bmp" -> "image/bmp"
        "heic", "heif" -> "image/heic"
        "svg" -> "image/svg+xml"
        "mp4", "m4v" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "avi" -> "video/x-msvideo"
        "mov" -> "video/quicktime"
        "3gp" -> "video/3gpp"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "wav" -> "audio/wav"
        "flac" -> "audio/flac"
        "ogg", "opus" -> "audio/ogg"
        "aac" -> "audio/aac"
        "pdf" -> "application/pdf"
        "txt", "log", "md", "markdown", "srt", "vtt", "kt", "java", "py", "sh", "yaml", "yml" -> "text/plain"
        "json" -> "application/json"
        "xml" -> "application/xml"
        "html", "htm" -> "text/html"
        "csv" -> "text/csv"
        "zip" -> "application/zip"
        "rar" -> "application/vnd.rar"
        "7z" -> "application/x-7z-compressed"
        "apk" -> "application/vnd.android.package-archive"
        else -> "*/*"
    }

    fun fromFile(file: File): FileItem {
        val isDir = file.isDirectory
        val ext = if (isDir) "" else file.extension.lowercase(Locale.ROOT)
        val count = if (isDir) (file.list()?.size ?: 0) else 0
        return FileItem(
            path = file.absolutePath,
            name = file.name,
            isDirectory = isDir,
            size = if (isDir) 0L else file.length(),
            lastModified = file.lastModified(),
            extension = ext,
            category = if (isDir) FileCategory.ALL else classifyExtension(ext),
            childCount = count
        )
    }

    fun sortFiles(items: List<FileItem>, field: SortField, order: SortOrder): List<FileItem> {
        val comparator = when (field) {
            SortField.NAME -> compareBy<FileItem> { !it.isDirectory }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortField.SIZE -> compareBy<FileItem> { !it.isDirectory }.thenBy { it.size }
            SortField.DATE -> compareBy<FileItem> { !it.isDirectory }.thenBy { it.lastModified }
            SortField.TYPE -> compareBy<FileItem> { !it.isDirectory }.thenBy { it.extension }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        return if (order == SortOrder.ASC) {
            items.sortedWith(comparator)
        } else {
            items.sortedWith(
                compareBy<FileItem> { !it.isDirectory }.then { a, b ->
                    val inner = when (field) {
                        SortField.NAME -> b.name.compareTo(a.name, ignoreCase = true)
                        SortField.SIZE -> b.size.compareTo(a.size)
                        SortField.DATE -> b.lastModified.compareTo(a.lastModified)
                        SortField.TYPE -> {
                            val extCmp = b.extension.compareTo(a.extension, ignoreCase = true)
                            if (extCmp != 0) extCmp else b.name.compareTo(a.name, ignoreCase = true)
                        }
                    }
                    inner
                }
            )
        }
    }

    /** Group files with identical size and hash into duplicate groups (pure JVM helper for tests). */
    fun groupDuplicatesByKey(entries: List<Pair<String, FileItem>>): List<DuplicateGroup> {
        return entries
            .groupBy { it.first }
            .values
            .filter { it.size > 1 }
            .map { group ->
                val sorted = group.map { it.second }.sortedByDescending { it.lastModified }
                DuplicateGroup(
                    sha256 = group.first().first,
                    sizeEach = sorted.first().size,
                    files = sorted
                )
            }
            .sortedByDescending { it.reclaimableBytes }
    }
}
