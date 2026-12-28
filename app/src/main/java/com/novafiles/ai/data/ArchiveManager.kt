package com.novafiles.ai.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ArchiveManager {

    suspend fun compress(paths: List<String>, outputZipPath: String): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val outFile = File(outputZipPath)
                outFile.parentFile?.mkdirs()
                ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
                    for (path in paths) {
                        val file = File(path)
                        if (!file.exists()) continue
                        if (file.isDirectory) {
                            addDirToZip(file, file.name, zos)
                        } else {
                            addFileToZip(file, file.name, zos)
                        }
                    }
                }
                outFile
            }
        }

    suspend fun extract(zipPath: String, destDirPath: String): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val zipFile = File(zipPath)
                val destDir = File(destDirPath)
                destDir.mkdirs()
                val canonicalDest = destDir.canonicalPath + File.separator
                ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                    val buffer = ByteArray(16 * 1024)
                    var entry: ZipEntry? = zis.nextEntry
                    while (entry != null) {
                        val target = File(destDir, entry.name)
                        // Zip-Slip path traversal protection
                        val canonicalTarget = target.canonicalPath
                        if (!canonicalTarget.startsWith(canonicalDest) && canonicalTarget != destDir.canonicalPath) {
                            throw SecurityException("Blocked unsafe ZIP entry: ${entry.name}")
                        }
                        if (entry.isDirectory) {
                            target.mkdirs()
                        } else {
                            target.parentFile?.mkdirs()
                            BufferedOutputStream(FileOutputStream(target)).use { fos ->
                                var count: Int
                                while (zis.read(buffer).also { count = it } != -1) {
                                    fos.write(buffer, 0, count)
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
                destDir
            }
        }

    private fun addDirToZip(dir: File, baseName: String, zos: ZipOutputStream) {
        val children = dir.listFiles() ?: return
        for (child in children) {
            val entryName = "$baseName/${child.name}"
            if (child.isDirectory) {
                addDirToZip(child, entryName, zos)
            } else {
                addFileToZip(child, entryName, zos)
            }
        }
    }

    private fun addFileToZip(file: File, entryName: String, zos: ZipOutputStream) {
        FileInputStream(file).use { fis ->
            BufferedInputStream(fis).use { bis ->
                val entry = ZipEntry(entryName)
                zos.putNextEntry(entry)
                val buffer = ByteArray(16 * 1024)
                var count: Int
                while (bis.read(buffer).also { count = it } != -1) {
                    zos.write(buffer, 0, count)
                }
                zos.closeEntry()
            }
        }
    }
}
