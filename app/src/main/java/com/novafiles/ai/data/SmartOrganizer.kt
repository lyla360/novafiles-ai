package com.novafiles.ai.data

import com.novafiles.ai.ai.AiClient
import com.novafiles.ai.ai.AiParser
import com.novafiles.ai.ai.AiPrompts
import com.novafiles.ai.i18n.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.Locale

data class OrganizeBucket(
    val category: FileCategory,
    val folderName: String,
    val items: List<FileItem>
)

sealed class SmartAction {
    data class RemoveDuplicate(val path: String, val keepPath: String, val sizeBytes: Long) : SmartAction()
    data class MoveAndRename(
        val srcPath: String,
        val targetDir: String,
        val newName: String,
        val pairedSubtitles: List<Pair<String, String>> = emptyList(), // (srcSubPath, newSubName)
        val note: String = ""
    ) : SmartAction()
}

data class SmartLibraryPlan(
    val rootDir: String,
    val duplicates: List<SmartAction.RemoveDuplicate>,
    val moves: List<SmartAction.MoveAndRename>,
    val emptyFolderCount: Int,
    val aiUsed: Boolean = false
) {
    val totalActions: Int get() = duplicates.size + moves.size
    val reclaimableBytes: Long get() = duplicates.sumOf { it.sizeBytes }
}

data class SmartExecutionResult(
    val movedCount: Int,
    val pairedSrtCount: Int,
    val dedupCount: Int,
    val freedBytes: Long,
    val emptyDirsRemoved: Int,
    val failedCount: Int
)

object SmartOrganizer {

    private val organizedSubdirRegex = Regex("^(Images|Videos|SRT|Subtitles|Audio|PDF|Documents|Archives|APKs|Other)(\\s*\\(\\d+\\))?$", RegexOption.IGNORE_CASE)
    private val duplicateArtifactDirRegex = Regex("^(Images|Videos|Audio|PDF|Documents|Archives|APKs|Other)\\s*\\(\\d+\\)$", RegexOption.IGNORE_CASE)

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

    /**
     * Safe Quick Plan by category:
     * NEVER separates `.srt` / `.ar.srt` / `.vtt` sidecar subtitles from their video!
     * Paired subtitles stay grouped inside `Videos/` alongside their video.
     */
    fun buildPlan(items: List<FileItem>): List<OrganizeBucket> {
        val loose = items.filter { !it.isDirectory && !it.name.startsWith(".") }
        val videoBases = loose
            .filter { MediaMetaUtils.isVideoExtension(it.extension) }
            .map { it.file.nameWithoutExtension.lowercase(Locale.ROOT) }
            .toSet()

        val grouped = linkedMapOf<FileCategory, MutableList<FileItem>>()
        for (item in loose) {
            val isSidecar = MediaMetaUtils.isSubtitleExtension(item.extension) &&
                MediaMetaUtils.splitSubtitleSuffix(item.name).first.lowercase(Locale.ROOT) in videoBases
            val targetCat = if (isSidecar) FileCategory.VIDEOS else item.category
            if (targetCat == FileCategory.ALL) continue
            grouped.getOrPut(targetCat) { mutableListOf() }.add(item)
        }
        return grouped
            .map { (cat, list) -> OrganizeBucket(cat, folderNameFor(cat), list) }
            .sortedByDescending { it.items.size }
    }

    suspend fun applyPlan(
        parentDir: String,
        selectedBuckets: List<OrganizeBucket>,
        fileRepo: FileRepository,
        onProgress: ((String) -> Unit)? = null
    ): Int {
        var moved = 0
        val total = selectedBuckets.sumOf { it.items.size }
        var done = 0
        for (bucket in selectedBuckets) {
            val targetDir = File(parentDir, bucket.folderName)
            targetDir.mkdirs()
            for (item in bucket.items) {
                done++
                onProgress?.invoke("[$done/$total] ${item.name}")
                if (fileRepo.moveTo(item.path, targetDir.absolutePath).isSuccess) {
                    moved++
                }
            }
        }
        return moved
    }

    /**
     * Deep Smart Media & Series Organizer (same workflow as manual VeloDL cleanup!):
     * 1) Scans recursively under `rootDir` (skips hidden/trash).
     * 2) Detects exact duplicate files (exact byte size + 5-point SHA-256) and plans safe removal.
     * 3) Pairs videos with subtitles (`.ar.srt`, `.en.srt`, `.srt`) using exact base name OR
     *    MP4 `mvhd` duration vs SRT last cue end timestamp (±45s).
     * 4) Detects flattened mis-organized `Videos (1)` / `Documents (1)` folders and flattens files cleanly.
     * 5) Keeps orphan subtitles cleanly inside `<Series>/ترجمات بدون فيديو/` (or `Subtitles without video/`).
     * 6) Optionally refines file/folder names with Free AI (single JSON request) with zero breakage to `.srt` pairing.
     */
    suspend fun buildSmartLibraryPlan(
        rootDirPath: String,
        useAi: Boolean,
        useLinkedFolders: Boolean,
        prefs: AppPrefs,
        apiKey: String
    ): SmartLibraryPlan = withContext(Dispatchers.IO) {
        val root = File(rootDirPath)
        val allFiles = mutableListOf<File>()
        val emptyDirs = mutableListOf<File>()
        if (root.exists() && root.isDirectory) {
            root.walkTopDown().forEach { f ->
                if (f.name == TrashManager.TRASH_DIR_NAME || (f != root && f.name.startsWith("."))) return@forEach
                if (f.isFile) allFiles.add(f)
                else if (f.isDirectory && f != root && (f.list()?.isEmpty() == true)) emptyDirs.add(f)
            }
        }

        // Step 1: Deduplicate identical files (preferring shortest/cleanest path without " (1)")
        val bySize = allFiles.groupBy { it.length() }.filter { it.key > 0L && it.value.size > 1 }
        val dupActions = mutableListOf<SmartAction.RemoveDuplicate>()
        val removedPaths = mutableSetOf<String>()

        for ((_, candidates) in bySize) {
            val byFp = candidates.groupBy { MediaMetaUtils.fastFingerprint(it) }
                .filter { it.key.isNotEmpty() && it.value.size > 1 }
            for ((_, group) in byFp) {
                val sorted = group.sortedWith(
                    compareBy<File>(
                        { organizedSubdirRegex.matches(it.parentFile?.name.orEmpty()) },
                        { Regex("\\(\\d+\\)").containsMatchIn(it.name) },
                        { Regex("\\(\\d+\\)").containsMatchIn(it.parentFile?.name.orEmpty()) },
                        { it.absolutePath.length }
                    )
                )
                val keep = sorted.first()
                for (dup in sorted.drop(1)) {
                    removedPaths.add(dup.absolutePath)
                    dupActions.add(SmartAction.RemoveDuplicate(dup.absolutePath, keep.absolutePath, dup.length()))
                }
            }
        }

        val uniqueFiles = allFiles.filter { it.absolutePath !in removedPaths }
        val videos = uniqueFiles.filter { MediaMetaUtils.isVideoFile(it) }
        val subs = uniqueFiles.filter { MediaMetaUtils.isSubtitleFile(it) }

        // Step 2: Match videos <-> subtitles (exact base name first, then MP4 duration vs SRT end timestamp)
        val videosWithDur = videos.map { it to MediaMetaUtils.readMp4DurationSeconds(it) }
        val subsWithDur = subs.map { it to MediaMetaUtils.readSrtEndSeconds(it) }
        val subToVideo = MediaMetaUtils.matchSubtitlesByDuration(videosWithDur, subsWithDur, toleranceSec = 45.0)
        val videoToSubs = mutableMapOf<File, MutableList<File>>()
        for ((sf, vf) in subToVideo) {
            videoToSubs.getOrPut(vf) { mutableListOf() }.add(sf)
        }
        val orphanSubs = subs.filter { it !in subToVideo.keys }

        // Step 3: Optionally consult Free AI for cleaner series folder / filename suggestions
        var aiUsed = false
        val aiRenameMap = mutableMapOf<String, Pair<String, String>>() // absPath -> (targetFolderRel, newFileName)
        if (useAi && videos.isNotEmpty() && (!prefs.aiProvider.requiresKey || apiKey.isNotBlank())) {
            val client = AiClient()
            val sampleList = videos.take(25).map { vf ->
                val rel = vf.relativeTo(root).path
                val dur = MediaMetaUtils.formatDuration(videosWithDur.firstOrNull { it.first == vf }?.second)
                val subNames = videoToSubs[vf]?.joinToString(", ") { it.name }.orEmpty()
                "$rel | dur=$dur" + (if (subNames.isNotEmpty()) " | srt=$subNames" else "")
            }
            val msgs = AiPrompts.smartOrganizeMessages(root.name, sampleList, prefs.language)
            val res = client.chat(
                provider = prefs.aiProvider,
                model = prefs.aiModel,
                baseUrl = prefs.aiBaseUrl,
                apiKey = apiKey,
                messages = msgs
            )
            res.onSuccess { raw ->
                val parsed = parseSmartOrganizeJson(raw)
                if (parsed.isNotEmpty()) {
                    aiUsed = true
                    for (vf in videos) {
                        val rel = vf.relativeTo(root).path
                        val hit = parsed[rel] ?: parsed[vf.name]
                        if (hit != null) {
                            aiRenameMap[vf.absolutePath] = hit
                        }
                    }
                }
            }
        }

        // Step 4: Build move/rename actions (Flat vs linked Videos/ + SRT/ layout!)
        val moveActions = mutableListOf<SmartAction.MoveAndRename>()
        for (vf in videos) {
            val parent = vf.parentFile ?: root
            val parentName = parent.name
            val inArtifactDir = organizedSubdirRegex.matches(parentName)
            val baseSeriesDir = if (inArtifactDir) (parent.parentFile ?: root) else parent

            val aiHit = aiRenameMap[vf.absolutePath]
            val seriesOwnerDir = if (aiHit != null && aiHit.first.isNotBlank() && aiHit.first != ".") {
                File(root, FileUtils.sanitizeFileName(aiHit.first.trim('/'), baseSeriesDir.name))
            } else baseSeriesDir

            val pairedSubs = videoToSubs[vf].orEmpty()
            val targetVideoDir = if (useLinkedFolders && pairedSubs.isNotEmpty()) {
                File(seriesOwnerDir, "Videos")
            } else if (useLinkedFolders && parentName.equals("Videos", ignoreCase = true) && !duplicateArtifactDirRegex.matches(parentName)) {
                parent
            } else {
                seriesOwnerDir
            }
            val targetSubDir = if (useLinkedFolders && pairedSubs.isNotEmpty()) {
                File(seriesOwnerDir, "SRT")
            } else {
                targetVideoDir
            }

            val desiredName = if (aiHit != null && aiHit.second.isNotBlank()) {
                FileUtils.ensureExtension(aiHit.second, vf.extension)
            } else vf.name

            val desiredBase = File(desiredName).nameWithoutExtension
            val subPairsToMove = mutableListOf<Pair<String, String>>()
            for (sf in pairedSubs) {
                val (_, suffix) = MediaMetaUtils.splitSubtitleSuffix(sf.name)
                val targetSubName = "$desiredBase$suffix"
                val subDest = File(targetSubDir, targetSubName)
                if (subDest.canonicalPath != sf.canonicalPath) {
                    subPairsToMove.add(sf.absolutePath to File(targetSubDir, targetSubName).absolutePath)
                }
            }

            val videoDest = File(targetVideoDir, desiredName)
            if (videoDest.canonicalPath != vf.canonicalPath || subPairsToMove.isNotEmpty()) {
                val note = buildString {
                    if (useLinkedFolders && pairedSubs.isNotEmpty()) append("Videos+SRT ")
                    else if (inArtifactDir) append("flatten ")
                    if (pairedSubs.isNotEmpty()) append("+${pairedSubs.size} SRT")
                    if (aiHit != null) append(" • AI")
                }.trim()
                moveActions.add(
                    SmartAction.MoveAndRename(
                        srcPath = vf.absolutePath,
                        targetDir = targetVideoDir.absolutePath,
                        newName = desiredName,
                        pairedSubtitles = subPairsToMove,
                        note = note
                    )
                )
            }
        }

        // Step 5: Place orphan subtitles cleanly into "ترجمات بدون فيديو" (if Arabic) or "Subtitles"
        val orphanFolderName = if (prefs.isArabic) "ترجمات بدون فيديو" else "Unmatched Subtitles"
        for (sf in orphanSubs) {
            val parent = sf.parentFile ?: root
            val inArtifactDir = organizedSubdirRegex.matches(parent.name)
            val baseOwner = if (inArtifactDir) (parent.parentFile ?: root) else parent
            if (baseOwner.name == orphanFolderName) continue
            val targetDir = File(baseOwner, orphanFolderName)
            val dest = File(targetDir, sf.name)
            if (dest.canonicalPath != sf.canonicalPath) {
                moveActions.add(
                    SmartAction.MoveAndRename(
                        srcPath = sf.absolutePath,
                        targetDir = targetDir.absolutePath,
                        newName = sf.name,
                        note = "SRT"
                    )
                )
            }
        }

        SmartLibraryPlan(
            rootDir = root.absolutePath,
            duplicates = dupActions,
            moves = moveActions,
            emptyFolderCount = emptyDirs.size,
            aiUsed = aiUsed
        )
    }

    suspend fun executeSmartLibraryPlan(
        plan: SmartLibraryPlan,
        includeDuplicates: Boolean,
        selectedMoves: List<SmartAction.MoveAndRename>,
        fileRepo: FileRepository,
        onProgress: ((String) -> Unit)? = null
    ): SmartExecutionResult = withContext(Dispatchers.IO) {
        var dedupCount = 0
        var freedBytes = 0L
        var movedCount = 0
        var pairedSrtCount = 0
        var failedCount = 0

        if (includeDuplicates) {
            for ((idx, dup) in plan.duplicates.withIndex()) {
                onProgress?.invoke("Dedup [${idx + 1}/${plan.duplicates.size}] ${File(dup.path).name}")
                val f = File(dup.path)
                val keep = File(dup.keepPath)
                if (f.exists() && keep.exists() && MediaMetaUtils.areFilesIdentical(f, keep)) {
                    if (f.delete()) {
                        dedupCount++
                        freedBytes += dup.sizeBytes
                    } else failedCount++
                }
            }
        }

        for ((idx, mv) in selectedMoves.withIndex()) {
            onProgress?.invoke("Move [${idx + 1}/${selectedMoves.size}] ${mv.newName}")
            val videoFile = File(mv.srcPath)
            if (!videoFile.exists()) continue

            // First move explicitly matched duration-paired subtitles alongside target base name
            val targetDir = File(mv.targetDir).apply { mkdirs() }
            val mvRes = fileRepo.moveTo(mv.srcPath, targetDir.absolutePath, mv.newName)
            if (mvRes.isSuccess) {
                movedCount++
                for ((subSrcPath, subDestFullPath) in mv.pairedSubtitles) {
                    val subFile = File(subSrcPath)
                    if (!subFile.exists()) continue
                    val subDestFile = File(subDestFullPath)
                    val subDestDir = subDestFile.parentFile ?: targetDir
                    subDestDir.mkdirs()
                    if (fileRepo.moveTo(subSrcPath, subDestDir.absolutePath, subDestFile.name).isSuccess) {
                        pairedSrtCount++
                    }
                }
            } else {
                failedCount++
            }
        }

        onProgress?.invoke("Cleaning empty folders…")
        val emptyRemoved = fileRepo.removeEmptyDirs(plan.rootDir)
        SmartExecutionResult(movedCount, pairedSrtCount, dedupCount, freedBytes, emptyRemoved, failedCount)
    }

    fun parseSmartOrganizeJson(raw: String): Map<String, Pair<String, String>> {
        val start = raw.indexOf('[')
        val end = raw.lastIndexOf(']')
        if (start == -1 || end <= start) return emptyMap()
        return runCatching {
            val arr = AiParser.json.parseToJsonElement(raw.substring(start, end + 1)).jsonArray
            buildMap {
                arr.forEach { el ->
                    val obj = el.jsonObject
                    val orig = obj["original"]?.jsonPrimitive?.content?.trim() ?: return@forEach
                    val folder = obj["folder"]?.jsonPrimitive?.content?.trim().orEmpty()
                    val name = obj["newName"]?.jsonPrimitive?.content?.trim().orEmpty()
                    if (orig.isNotEmpty() && (folder.isNotEmpty() || name.isNotEmpty())) {
                        put(orig, folder to name)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }
}
