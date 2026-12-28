package com.novafiles.ai.data

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

class CleanerEngine(private val context: Context) {

    fun getStorageInfo(): StorageInfo {
        val stat = StatFs(Environment.getExternalStorageDirectory().absolutePath)
        val total = stat.totalBytes
        val free = stat.availableBytes
        val used = (total - free).coerceAtLeast(0L)
        val frac = if (total > 0L) (used.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
        return StorageInfo(total, used, free, frac)
    }

    fun getRamInfo(): RamInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val total = mi.totalMem
        val avail = mi.availMem
        val used = (total - avail).coerceAtLeast(0L)
        val frac = if (total > 0L) (used.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
        return RamInfo(total, avail, used, frac, mi.lowMemory)
    }

    /**
     * Performs a safe, policy-compliant memory boost:
     * 1. Clears app caches (internal/external cache).
     * 2. Requests background process trim for non-critical apps.
     * 3. Hints JVM GC & measures real before/after delta.
     */
    suspend fun boostMemory(): BoostResult = withContext(Dispatchers.IO) {
        val before = getRamInfo()
        var clearedCache = 0L
        listOfNotNull(context.cacheDir, context.externalCacheDir).forEach { dir ->
            clearedCache += clearDirContents(dir)
        }

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        var killedHints = 0
        runCatching {
            @Suppress("DEPRECATION")
            val procs = am.runningAppProcesses.orEmpty()
            for (proc in procs) {
                if (proc.processName != context.packageName &&
                    proc.importance >= ActivityManager.RunningAppProcessInfo.IMPORTANCE_BACKGROUND
                ) {
                    proc.pkgList?.forEach { pkg ->
                        runCatching {
                            am.killBackgroundProcesses(pkg)
                            killedHints++
                        }
                    }
                }
            }
        }

        System.gc()
        Thread.sleep(350)
        val after = getRamInfo()
        val freedRam = (before.usedBytes - after.usedBytes).coerceAtLeast(0L)
        BoostResult(
            freedRamBytes = freedRam,
            clearedCacheBytes = clearedCache,
            killedHintCount = killedHints,
            beforeUsedBytes = before.usedBytes,
            afterUsedBytes = after.usedBytes
        )
    }

    suspend fun scanJunkFiles(): List<FileItem> = withContext(Dispatchers.IO) {
        val junkExts = setOf("tmp", "temp", "log", "bak", "chk", "cache", "thumbdata3", "thumbdata4")
        val found = mutableListOf<FileItem>()
        val root = Environment.getExternalStorageDirectory()
        FileRepository.walkSafe(root, showHidden = true) { file ->
            if (found.size >= 400) return@walkSafe false
            if (file.isFile) {
                val ext = file.extension.lowercase()
                val nameLower = file.name.lowercase()
                val isThumb = file.absolutePath.contains("/.thumbnails/") || nameLower.startsWith(".thumbdata")
                val isTemp = ext in junkExts || nameLower.endsWith(".part") && (System.currentTimeMillis() - file.lastModified() > 86_400_000L * 3)
                val isLostDir = file.absolutePath.contains("/LOST.DIR/")
                if (isThumb || isTemp || isLostDir) {
                    found.add(FileUtils.fromFile(file))
                }
            }
            true
        }
        found.sortedByDescending { it.size }
    }

    suspend fun scanLargeFiles(minBytes: Long = 50L * 1024 * 1024): List<FileItem> = withContext(Dispatchers.IO) {
        val found = mutableListOf<FileItem>()
        FileRepository.walkSafe(Environment.getExternalStorageDirectory(), showHidden = false) { file ->
            if (file.isFile && file.length() >= minBytes) {
                found.add(FileUtils.fromFile(file))
            }
            found.size < 300
        }
        found.sortedByDescending { it.size }
    }

    suspend fun scanEmptyFolders(): List<FileItem> = withContext(Dispatchers.IO) {
        val empty = mutableListOf<FileItem>()
        val root = Environment.getExternalStorageDirectory()
        FileRepository.walkSafe(root, showHidden = false) { file ->
            if (file.isDirectory && file.absolutePath != root.absolutePath) {
                val children = file.list()
                if (children != null && children.isEmpty()) {
                    empty.add(FileUtils.fromFile(file))
                }
            }
            empty.size < 300
        }
        empty
    }

    suspend fun scanDuplicates(): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        val bySize = mutableMapOf<Long, MutableList<File>>()
        FileRepository.walkSafe(Environment.getExternalStorageDirectory(), showHidden = false) { file ->
            if (file.isFile && file.length() > 16 * 1024) {
                bySize.getOrPut(file.length()) { mutableListOf() }.add(file)
            }
            true
        }

        val candidates = bySize.values.filter { it.size > 1 }.flatten()
        val hashed = mutableListOf<Pair<String, FileItem>>()
        // First pass: quick head+tail hash to avoid hashing unique large files completely
        val byQuickHash = candidates.groupBy { quickHash(it) }.values.filter { it.size > 1 }.flatten()
        for (file in byQuickHash) {
            val fullHash = fullSha256(file)
            if (fullHash.isNotEmpty()) {
                hashed.add(fullHash to FileUtils.fromFile(file))
            }
        }
        FileUtils.groupDuplicatesByKey(hashed)
    }

    suspend fun scanApks(): List<FileItem> = withContext(Dispatchers.IO) {
        val found = mutableListOf<FileItem>()
        FileRepository.walkSafe(Environment.getExternalStorageDirectory(), showHidden = false) { file ->
            if (file.isFile && file.extension.lowercase() in setOf("apk", "apks", "xapk")) {
                found.add(FileUtils.fromFile(file))
            }
            found.size < 200
        }
        found.sortedByDescending { it.size }
    }

    suspend fun scanMessengerMedia(): List<FileItem> = withContext(Dispatchers.IO) {
        val root = Environment.getExternalStorageDirectory()
        val roots = listOf(
            File(root, "WhatsApp/Media"),
            File(root, "Android/media/com.whatsapp/WhatsApp/Media"),
            File(root, "Telegram"),
            File(root, "Pictures/Telegram"),
            File(root, "Movies/Telegram")
        ).filter { it.exists() && it.isDirectory }
        val found = mutableListOf<FileItem>()
        for (dir in roots) {
            FileRepository.walkSafe(dir, showHidden = false) { file ->
                if (file.isFile && file.length() > 10 * 1024) {
                    found.add(FileUtils.fromFile(file))
                }
                found.size < 400
            }
        }
        found.sortedByDescending { it.size }
    }

    suspend fun scanOldScreenshots(olderThanDays: Int = 30): List<FileItem> = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - olderThanDays.toLong() * 86_400_000L
        val found = mutableListOf<FileItem>()
        val root = Environment.getExternalStorageDirectory()
        listOf(File(root, "Pictures/Screenshots"), File(root, "DCIM/Screenshots")).forEach { dir ->
            if (dir.exists()) {
                dir.listFiles()?.forEach { file ->
                    if (file.isFile && file.lastModified() < cutoff) {
                        found.add(FileUtils.fromFile(file))
                    }
                }
            }
        }
        found.sortedByDescending { it.size }
    }

    suspend fun scanCategoryBreakdown(): List<CategoryBreakdown> = withContext(Dispatchers.IO) {
        val totals = mutableMapOf<FileCategory, Long>()
        val counts = mutableMapOf<FileCategory, Int>()
        FileRepository.walkSafe(Environment.getExternalStorageDirectory(), showHidden = false) { file ->
            if (file.isFile) {
                val cat = FileUtils.classifyExtension(file.extension)
                totals[cat] = (totals[cat] ?: 0L) + file.length()
                counts[cat] = (counts[cat] ?: 0) + 1
            }
            true
        }
        totals.entries
            .map { (cat, size) -> CategoryBreakdown(cat, size, counts[cat] ?: 0) }
            .sortedByDescending { it.totalBytes }
    }

    private fun quickHash(file: File): String = runCatching {
        val md = MessageDigest.getInstance("SHA-256")
        val len = file.length()
        val buf = ByteArray(8192)
        FileInputStream(file).use { fis ->
            val r1 = fis.read(buf)
            if (r1 > 0) md.update(buf, 0, r1)
            if (len > 16384) {
                fis.channel.position(len - 8192)
                val r2 = fis.read(buf)
                if (r2 > 0) md.update(buf, 0, r2)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) } + "_$len"
    }.getOrDefault(file.absolutePath)

    private fun fullSha256(file: File): String = runCatching {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(16 * 1024)
        FileInputStream(file).use { fis ->
            var read: Int
            while (fis.read(buf).also { read = it } != -1) {
                md.update(buf, 0, read)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    }.getOrDefault("")

    private fun clearDirContents(dir: File): Long {
        if (!dir.exists()) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                freed += clearDirContents(child)
                child.delete()
            } else {
                val len = child.length()
                if (child.delete()) freed += len
            }
        }
        return freed
    }
}
