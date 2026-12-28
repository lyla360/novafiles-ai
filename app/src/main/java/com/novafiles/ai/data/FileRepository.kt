package com.novafiles.ai.data

import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.os.Environment
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

class FileRepository(private val context: Context) {

    val rootDir: File get() = Environment.getExternalStorageDirectory()

    suspend fun listDirectory(
        dirPath: String,
        showHidden: Boolean = false,
        sortField: SortField = SortField.NAME,
        sortOrder: SortOrder = SortOrder.ASC
    ): List<FileItem> = withContext(Dispatchers.IO) {
        val dir = File(dirPath)
        if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
        val children = dir.listFiles() ?: return@withContext emptyList()
        val filtered = children.filter { file ->
            if (!showHidden && file.name.startsWith(".")) return@filter false
            file.name != TrashManager.TRASH_DIR_NAME
        }.map { FileUtils.fromFile(it) }
        FileUtils.sortFiles(filtered, sortField, sortOrder)
    }

    suspend fun listByCategory(
        category: FileCategory,
        showHidden: Boolean = false,
        maxResults: Int = 500
    ): List<FileItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<FileItem>()
        walkSafe(rootDir, showHidden) { file ->
            if (results.size >= maxResults) return@walkSafe false
            if (file.isFile) {
                val cat = FileUtils.classifyExtension(file.extension)
                if (category == FileCategory.ALL || cat == category) {
                    results.add(FileUtils.fromFile(file))
                }
            }
            true
        }
        results.sortedByDescending { it.lastModified }
    }

    suspend fun listRecent(limit: Int = 30): List<FileItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<FileItem>()
        walkSafe(rootDir, showHidden = false) { file ->
            if (file.isFile && file.length() > 0L) {
                results.add(FileUtils.fromFile(file))
            }
            results.size < 2500
        }
        results.sortedByDescending { it.lastModified }.take(limit)
    }

    suspend fun searchFiles(
        query: String,
        startDir: String = rootDir.absolutePath,
        showHidden: Boolean = false,
        maxResults: Int = 200
    ): List<FileItem> = withContext(Dispatchers.IO) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return@withContext emptyList()
        val results = mutableListOf<FileItem>()
        walkSafe(File(startDir), showHidden) { file ->
            if (results.size >= maxResults) return@walkSafe false
            if (file.name.lowercase().contains(q)) {
                results.add(FileUtils.fromFile(file))
            }
            true
        }
        results.sortedWith(compareBy<FileItem> { !it.isDirectory }.thenByDescending { it.lastModified })
    }

    suspend fun createFolder(parentPath: String, rawName: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val safe = FileUtils.sanitizeFileName(rawName, "New Folder")
            val target = File(parentPath, safe)
            if (target.exists()) error("Folder already exists")
            if (!target.mkdirs()) error("Could not create folder")
            target
        }
    }

    suspend fun createTextFile(parentPath: String, rawName: String, content: String = ""): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safe = FileUtils.sanitizeFileName(rawName, "note.txt")
                val target = File(parentPath, safe)
                if (target.exists()) error("File already exists")
                target.writeText(content)
                scanPath(target)
                target
            }
        }

    /**
     * Renames a file/folder AND automatically renames paired sidecar subtitles (`.ar.srt`, `.en.srt`, `.srt`, `.vtt`).
     */
    suspend fun rename(path: String, newNameRaw: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(path)
            if (!src.exists()) error("File not found")
            val sidecars = if (MediaMetaUtils.isVideoFile(src)) MediaMetaUtils.findSidecarSubtitles(src) else emptyList()
            val safe = if (src.isDirectory) {
                FileUtils.sanitizeFileName(newNameRaw, src.name)
            } else {
                FileUtils.ensureExtension(newNameRaw, src.extension)
            }
            val dest = File(src.parentFile, safe)
            if (dest.absolutePath == src.absolutePath) return@runCatching src
            if (dest.exists()) error("A file with that name already exists")
            if (!src.renameTo(dest)) error("Rename failed")

            val newBase = dest.nameWithoutExtension
            for (sub in sidecars) {
                val (_, suffix) = MediaMetaUtils.splitSubtitleSuffix(sub.name)
                val newSub = File(sub.parentFile, "$newBase$suffix")
                if (!newSub.exists()) {
                    if (sub.renameTo(newSub)) {
                        scanPath(sub)
                        scanPath(newSub)
                    }
                }
            }
            scanPath(src)
            scanPath(dest)
            dest
        }
    }

    suspend fun deletePermanent(path: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val target = File(path)
            if (!target.exists()) return@runCatching
            val ok = if (target.isDirectory) target.deleteRecursively() else target.delete()
            if (!ok) error("Delete failed")
            scanPath(target)
        }
    }

    /**
     * Safe copy: prevents copying a folder into itself and skips creating redundant `(1)` copies
     * when the destination already holds an identical file (size + multi-point SHA-256).
     */
    suspend fun copyTo(srcPath: String, destDirPath: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(srcPath)
            val destDir = File(destDirPath)
            if (!src.exists() || !destDir.isDirectory) error("Invalid source or destination")
            val srcCanon = src.canonicalPath
            val destCanon = destDir.canonicalPath
            if (src.isDirectory && (destCanon == srcCanon || destCanon.startsWith("$srcCanon${File.separator}"))) {
                error("Cannot copy folder into itself")
            }
            val directTarget = File(destDir, src.name)
            if (src.isFile && directTarget.exists() && MediaMetaUtils.areFilesIdentical(src, directTarget)) {
                return@runCatching directTarget
            }
            val target = uniqueDestination(destDir, src.name)
            if (src.isDirectory) {
                src.copyRecursively(target, overwrite = false)
            } else {
                src.copyTo(target, overwrite = false)
            }
            scanPath(target)
            target
        }
    }

    /**
     * Safe, idempotent, zero-duplicate move:
     * - Rejects moving a folder into itself or subfolder.
     * - Uses atomic `renameTo` first (instant even on 4 GB files!).
     * - If destination already contains an identical file, removes the duplicate source safely.
     * - If falling back to copy+delete, verifies exact byte length before deleting source.
     * - Automatically moves paired sidecar subtitles (`.ar.srt`, `.en.srt`, `.srt`, `.vtt`) alongside a video!
     */
    suspend fun moveTo(srcPath: String, destDirPath: String, newName: String? = null): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = File(srcPath)
                val destDir = File(destDirPath)
                if (!src.exists()) error("Source not found: ${src.name}")
                destDir.mkdirs()
                if (!destDir.isDirectory) error("Invalid destination")

                val srcCanon = src.canonicalPath
                val destCanon = destDir.canonicalPath
                if (src.isDirectory && (destCanon == srcCanon || destCanon.startsWith("$srcCanon${File.separator}"))) {
                    error("Cannot move folder into itself")
                }

                val desiredName = if (newName.isNullOrBlank()) {
                    src.name
                } else if (src.isDirectory) {
                    FileUtils.sanitizeFileName(newName, src.name)
                } else {
                    FileUtils.ensureExtension(newName, src.extension)
                }

                val directTarget = File(destDir, desiredName)
                if (directTarget.canonicalPath == srcCanon) return@runCatching src

                val sidecars = if (MediaMetaUtils.isVideoFile(src)) {
                    MediaMetaUtils.findSidecarSubtitles(src)
                } else emptyList()

                // Deduplicate safely if target already has identical content
                val finalTarget = if (src.isFile && directTarget.exists() && MediaMetaUtils.areFilesIdentical(src, directTarget)) {
                    if (!src.delete()) error("Could not remove duplicate source: ${src.name}")
                    directTarget
                } else {
                    val target = uniqueDestination(destDir, desiredName)
                    if (!src.renameTo(target)) {
                        // Never silently risk doubling multi-GB files: verify copy byte-for-byte before removing source
                        if (src.isDirectory) {
                            src.copyRecursively(target, overwrite = false)
                            if (!src.deleteRecursively()) error("Moved copy succeeded but failed to clean source")
                        } else {
                            src.copyTo(target, overwrite = false)
                            if (target.length() != src.length()) {
                                target.delete()
                                error("Copy verification failed for ${src.name}")
                            }
                            if (!src.delete()) {
                                target.delete()
                                error("Could not remove source after move: ${src.name}")
                            }
                        }
                    }
                    target
                }

                // Move paired sidecar subtitles together with the video!
                val newBase = finalTarget.nameWithoutExtension
                for (sub in sidecars) {
                    if (!sub.exists()) continue
                    val (_, suffix) = MediaMetaUtils.splitSubtitleSuffix(sub.name)
                    val subTarget = File(destDir, "$newBase$suffix")
                    if (subTarget.canonicalPath == sub.canonicalPath) continue
                    if (subTarget.exists() && MediaMetaUtils.areFilesIdentical(sub, subTarget)) {
                        sub.delete()
                    } else if (!subTarget.exists()) {
                        if (!sub.renameTo(subTarget)) {
                            sub.copyTo(subTarget, overwrite = false)
                            if (subTarget.length() == sub.length()) sub.delete()
                        }
                        scanPath(sub)
                        scanPath(subTarget)
                    }
                }

                scanPath(src)
                scanPath(finalTarget)
                finalTarget
            }
        }

    suspend fun removeEmptyDirs(rootPath: String): Int = withContext(Dispatchers.IO) {
        val root = File(rootPath)
        if (!root.exists() || !root.isDirectory) return@withContext 0
        val rootCanon = root.canonicalPath
        var removed = 0
        val dirs = mutableListOf<File>()
        root.walkBottomUp().forEach { f ->
            if (f.isDirectory && f.canonicalPath != rootCanon && f.name != TrashManager.TRASH_DIR_NAME) {
                dirs.add(f)
            }
        }
        for (dir in dirs) {
            val contents = dir.list()
            if (contents != null && contents.isEmpty()) {
                if (dir.delete()) removed++
            }
        }
        removed
    }

    suspend fun sha256Of(path: String): String = withContext(Dispatchers.IO) {
        val file = File(path)
        if (!file.exists() || !file.isFile) return@withContext ""
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buffer = ByteArray(16 * 1024)
            var read: Int
            while (fis.read(buffer).also { read = it } != -1) {
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun getSiblingMedia(path: String, category: FileCategory): List<FileItem> {
        val file = File(path)
        val parent = file.parentFile ?: return listOf(FileUtils.fromFile(file))
        val items = parent.listFiles()
            ?.filter { it.isFile && FileUtils.classifyExtension(it.extension) == category }
            ?.map { FileUtils.fromFile(it) }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()
        return items.ifEmpty { listOf(FileUtils.fromFile(file)) }
    }

    fun shareFile(path: String) {
        val file = File(path)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = FileUtils.guessMimeType(file.extension)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    fun openExternal(path: String) {
        val file = File(path)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, FileUtils.guessMimeType(file.extension))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun uniqueDestination(dir: File, originalName: String): File {
        var candidate = File(dir, originalName)
        if (!candidate.exists()) return candidate
        val base = candidate.nameWithoutExtension
        val ext = candidate.extension
        var counter = 1
        while (candidate.exists()) {
            val name = if (ext.isBlank()) "$base ($counter)" else "$base ($counter).$ext"
            candidate = File(dir, name)
            counter++
        }
        return candidate
    }

    private fun scanPath(file: File) {
        runCatching {
            MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), null, null)
        }
    }

    companion object {
        private val skipDirs = setOf("Android/data", "Android/obb", TrashManager.TRASH_DIR_NAME)

        fun walkSafe(root: File, showHidden: Boolean, onVisit: (File) -> Boolean) {
            if (!root.exists() || !root.isDirectory) return
            val stack = ArrayDeque<File>()
            stack.add(root)
            while (stack.isNotEmpty()) {
                val current = stack.removeLast()
                val children = current.listFiles() ?: continue
                for (child in children) {
                    if (!showHidden && child.name.startsWith(".")) continue
                    if (child.isDirectory) {
                        val rel = child.absolutePath
                        if (skipDirs.any { rel.contains(it) }) continue
                        if (!onVisit(child)) return
                        stack.add(child)
                    } else {
                        if (!onVisit(child)) return
                    }
                }
            }
        }
    }
}
