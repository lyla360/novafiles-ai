package com.novafiles.ai.data

import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class TrashManager {

    companion object {
        const val TRASH_DIR_NAME = ".novafiles_trash"
        private const val MANIFEST_NAME = "manifest.json"
        private const val RETENTION_MS = 30L * 24 * 60 * 60 * 1000
    }

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }
    private val trashDir: File
        get() = File(Environment.getExternalStorageDirectory(), TRASH_DIR_NAME).apply { mkdirs() }
    private val manifestFile: File get() = File(trashDir, MANIFEST_NAME)

    suspend fun listTrash(): List<TrashEntry> = withContext(Dispatchers.IO) {
        val entries = loadManifest()
        val now = System.currentTimeMillis()
        val valid = mutableListOf<TrashEntry>()
        for (entry in entries) {
            val f = File(entry.trashedPath)
            if (!f.exists()) continue
            if (now - entry.deletedAt > RETENTION_MS) {
                if (f.isDirectory) f.deleteRecursively() else f.delete()
            } else {
                valid.add(entry)
            }
        }
        if (valid.size != entries.size) saveManifest(valid)
        valid.sortedByDescending { it.deletedAt }
    }

    suspend fun moveToTrash(path: String): Result<TrashEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(path)
            if (!src.exists()) error("File does not exist")
            val id = UUID.randomUUID().toString().take(8)
            val dest = File(trashDir, "${id}_${src.name}")
            val size = if (src.isDirectory) dirSize(src) else src.length()
            val moved = src.renameTo(dest) || run {
                if (src.isDirectory) {
                    src.copyRecursively(dest, overwrite = true) && src.deleteRecursively()
                } else {
                    src.copyTo(dest, overwrite = true)
                    src.delete()
                }
            }
            if (!moved) error("Could not move file to trash")
            val entry = TrashEntry(
                id = id,
                originalPath = src.absolutePath,
                trashedPath = dest.absolutePath,
                name = src.name,
                isDirectory = dest.isDirectory,
                size = size,
                deletedAt = System.currentTimeMillis()
            )
            val updated = loadManifest().toMutableList().apply { add(entry) }
            saveManifest(updated)
            entry
        }
    }

    suspend fun restore(entry: TrashEntry): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val trashed = File(entry.trashedPath)
            if (!trashed.exists()) error("Trash item missing")
            val original = File(entry.originalPath)
            original.parentFile?.mkdirs()
            val target = if (original.exists()) {
                File(original.parentFile, "restored_${System.currentTimeMillis()}_${entry.name}")
            } else original
            val restored = trashed.renameTo(target) || run {
                if (trashed.isDirectory) {
                    trashed.copyRecursively(target, overwrite = true) && trashed.deleteRecursively()
                } else {
                    trashed.copyTo(target, overwrite = true)
                    trashed.delete()
                }
            }
            if (!restored) error("Restore failed")
            saveManifest(loadManifest().filterNot { it.id == entry.id })
            target
        }
    }

    suspend fun deleteForever(entry: TrashEntry): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(entry.trashedPath)
            if (f.exists()) {
                if (f.isDirectory) f.deleteRecursively() else f.delete()
            }
            saveManifest(loadManifest().filterNot { it.id == entry.id })
        }
    }

    suspend fun emptyTrash(): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val entries = loadManifest()
            var freed = 0L
            for (entry in entries) {
                val f = File(entry.trashedPath)
                if (f.exists()) {
                    freed += entry.size
                    if (f.isDirectory) f.deleteRecursively() else f.delete()
                }
            }
            saveManifest(emptyList())
            freed
        }
    }

    private fun loadManifest(): List<TrashEntry> {
        if (!manifestFile.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<List<TrashEntry>>(manifestFile.readText())
        }.getOrDefault(emptyList())
    }

    private fun saveManifest(entries: List<TrashEntry>) {
        runCatching {
            trashDir.mkdirs()
            manifestFile.writeText(json.encodeToString(entries))
        }
    }

    private fun dirSize(dir: File): Long {
        var total = 0L
        dir.walkTopDown().forEach { if (it.isFile) total += it.length() }
        return total
    }
}
