package com.novafiles.ai.data

import java.io.File

data class OrganizeBucket(
    val category: FileCategory,
    val folderName: String,
    val items: List<FileItem>
)

object SmartOrganizer {

    fun folderNameFor(category: FileCategory): String = when (category) {
        FileCategory.IMAGES -> "Images"
        FileCategory.VIDEOS -> "Videos"
        FileCategory.AUDIO -> "Audio"
        FileCategory.PDF -> "PDF"
        FileCategory.DOCUMENTS -> "Documents"
        FileCategory.ARCHIVES -> "Archives"
        FileCategory.APKS -> "APKs"
        else -> "Other"
    }

    /** Pure JVM planner grouping loose files inside a folder by category. */
    fun buildPlan(items: List<FileItem>): List<OrganizeBucket> {
        return items
            .filter { !it.isDirectory && !it.name.startsWith(".") }
            .groupBy { it.category }
            .filterKeys { it != FileCategory.ALL }
            .map { (cat, list) ->
                OrganizeBucket(
                    category = cat,
                    folderName = folderNameFor(cat),
                    items = list
                )
            }
            .sortedByDescending { it.items.size }
    }

    suspend fun applyPlan(
        parentDir: String,
        selectedBuckets: List<OrganizeBucket>,
        fileRepo: FileRepository
    ): Int {
        var moved = 0
        for (bucket in selectedBuckets) {
            val targetDir = File(parentDir, bucket.folderName)
            targetDir.mkdirs()
            for (item in bucket.items) {
                if (fileRepo.moveTo(item.path, targetDir.absolutePath).isSuccess) {
                    moved++
                }
            }
        }
        return moved
    }
}
