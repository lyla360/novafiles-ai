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

    suspend fun rename(path: String, newNameRaw: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(path)
            if (!src.exists()) error("File not found")
            val safe = if (src.isDirectory) {
                FileUtils.sanitizeFileName(newNameRaw, src.name)
            } else {
                FileUtils.ensureExtension(newNameRaw, src.extension)
            }
            val dest = File(src.parentFile, safe)
            if (dest.absolutePath == src.absolutePath) return@runCatching src
            if (dest.exists()) error("A file with that name already exists")
            if (!src.renameTo(dest)) error("Rename failed")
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

    suspend fun copyTo(srcPath: String, destDirPath: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(srcPath)
            val destDir = File(destDirPath)
            if (!src.exists() || !destDir.isDirectory) error("Invalid source or destination")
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

    suspend fun moveTo(srcPath: String, destDirPath: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(srcPath)
            val destDir = File(destDirPath)
            if (!src.exists() || !destDir.isDirectory) error("Invalid source or destination")
            if (src.parentFile?.absolutePath == destDir.absolutePath) return@runCatching src
            val target = uniqueDestination(destDir, src.name)
            if (!src.renameTo(target)) {
                if (src.isDirectory) {
                    src.copyRecursively(target, overwrite = false)
                    src.deleteRecursively()
                } else {
                    src.copyTo(target, overwrite = false)
                    src.delete()
                }
            }
            scanPath(src)
            scanPath(target)
            target
        }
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
