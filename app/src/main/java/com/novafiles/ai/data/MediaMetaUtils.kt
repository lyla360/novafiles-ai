package com.novafiles.ai.data

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs

/**
 * Pure-Kotlin media metadata helpers (no FFmpeg/Android dependency, 100% JVM unit-testable):
 * - Fast MP4 `mvhd` atom duration reader
 * - SRT cue end-timestamp parser
 * - Sidecar subtitle discovery & pairing
 * - Fast multi-point SHA-256 fingerprint for huge video files
 */
object MediaMetaUtils {

    private val subtitleExtensions = setOf("srt", "vtt", "ass", "ssa")
    private val videoExtensions = setOf("mp4", "mkv", "avi", "mov", "webm", "m4v", "3gp", "ts")
    private val langSuffixRegex = Regex("\\.([a-z]{2,3}(?:-[a-zA-Z]{2})?)$")

    fun isVideoExtension(ext: String): Boolean = ext.lowercase(Locale.ROOT) in videoExtensions
    fun isSubtitleExtension(ext: String): Boolean = ext.lowercase(Locale.ROOT) in subtitleExtensions
    fun isVideoFile(file: File): Boolean = file.isFile && isVideoExtension(file.extension)
    fun isSubtitleFile(file: File): Boolean = file.isFile && isSubtitleExtension(file.extension)

    /**
     * Extracts the language suffix (e.g. ".ar", ".en") and clean base name from a subtitle filename.
     * Example: "Series - E01.ar.srt" -> Pair("Series - E01", ".ar.srt")
     */
    fun splitSubtitleSuffix(fileName: String): Pair<String, String> {
        val dotExtIdx = fileName.lastIndexOf('.')
        if (dotExtIdx <= 0) return fileName to ""
        val ext = fileName.substring(dotExtIdx) // ".srt"
        val stem = fileName.substring(0, dotExtIdx) // "Series - E01.ar"
        val langMatch = langSuffixRegex.find(stem)
        return if (langMatch != null) {
            stem.substring(0, langMatch.range.first) to (langMatch.value + ext)
        } else {
            stem to ext
        }
    }

    private val subtitleFolderNames = listOf("SRT", "srt", "Subtitles", "subtitles", "Subs", "subs")

    /**
     * Finds all sidecar subtitle files linked to a given video:
     * 1) In the SAME directory as the video.
     * 2) If the video sits inside a `Videos/` (or `Video/`) subfolder, also searches sibling `../SRT/`, `../Subtitles/`, etc.
     */
    fun findSidecarSubtitles(videoFile: File): List<File> {
        val parent = videoFile.parentFile ?: return emptyList()
        val base = videoFile.nameWithoutExtension
        val searchDirs = mutableListOf<File>()
        searchDirs.add(parent)
        if (parent.name.equals("Videos", ignoreCase = true) || parent.name.equals("Video", ignoreCase = true)) {
            val seriesRoot = parent.parentFile
            if (seriesRoot != null) {
                for (name in subtitleFolderNames) {
                    val sib = File(seriesRoot, name)
                    if (sib.exists() && sib.isDirectory) searchDirs.add(sib)
                }
            }
        }
        val found = linkedMapOf<String, File>()
        for (dir in searchDirs) {
            dir.listFiles()?.forEach { f ->
                if (isSubtitleFile(f)) {
                    val (subBase, _) = splitSubtitleSuffix(f.name)
                    if (subBase.equals(base, ignoreCase = true)) {
                        found[f.absolutePath] = f
                    }
                }
            }
        }
        return found.values.sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    /**
     * Shifts every SRT cue timestamp by `offsetMs` (positive = delay subtitle, negative = show earlier).
     * Pure JVM function so unit tests verify exact formatting & clamping at 00:00:00,000.
     */
    fun shiftSrtTimestamps(srtContent: String, offsetMs: Long): String {
        if (offsetMs == 0L) return srtContent
        val regex = Regex("""(\d{2}):(\d{2}):(\d{2})([,.])(\d{3})""")
        return regex.replace(srtContent) { m ->
            val h = m.groupValues[1].toLong()
            val min = m.groupValues[2].toLong()
            val s = m.groupValues[3].toLong()
            val sep = m.groupValues[4]
            val ms = m.groupValues[5].toLong()
            val total = (h * 3_600_000L + min * 60_000L + s * 1_000L + ms + offsetMs).coerceAtLeast(0L)
            val nh = total / 3_600_000L
            val nmin = (total % 3_600_000L) / 60_000L
            val ns = (total % 60_000L) / 1_000L
            val nms = total % 1_000L
            String.format(Locale.US, "%02d:%02d:%02d%s%03d", nh, nmin, ns, sep, nms)
        }
    }

    /**
     * Best sidecar subtitle for playback: prefers Arabic (`.ar.srt`), then plain `.srt`, then English (`.en.srt`).
     */
    fun findBestSubtitleForPlayback(videoFile: File): File? {
        val subs = findSidecarSubtitles(videoFile)
        if (subs.isEmpty()) return null
        return subs.firstOrNull { it.name.lowercase(Locale.ROOT).endsWith(".ar.srt") }
            ?: subs.firstOrNull { it.name.lowercase(Locale.ROOT) == "${videoFile.nameWithoutExtension.lowercase(Locale.ROOT)}.srt" }
            ?: subs.firstOrNull { it.name.lowercase(Locale.ROOT).endsWith(".en.srt") }
            ?: subs.firstOrNull()
    }

    /** Computes exact MP4 duration in seconds by reading the `moov -> mvhd` atom. Instant even on 4 GB files. */
    fun readMp4DurationSeconds(file: File): Double? = runCatching {
        if (!file.exists() || !file.isFile) return@runCatching null
        RandomAccessFile(file, "r").use { raf ->
            scanMp4Box(raf, 0L, raf.length())
        }
    }.getOrNull()

    private fun scanMp4Box(raf: RandomAccessFile, start: Long, end: Long): Double? {
        var pos = start
        val hdr = ByteArray(8)
        while (pos + 8L <= end) {
            raf.seek(pos)
            if (raf.read(hdr) < 8) return null
            val bb = ByteBuffer.wrap(hdr).order(ByteOrder.BIG_ENDIAN)
            var boxSize = bb.int.toLong() and 0xFFFFFFFFL
            val typeBytes = ByteArray(4)
            bb.get(typeBytes)
            val boxType = String(typeBytes, Charsets.US_ASCII)
            var hdrLen = 8L
            if (boxSize == 1L) {
                val ext = ByteArray(8)
                if (raf.read(ext) < 8) return null
                boxSize = ByteBuffer.wrap(ext).order(ByteOrder.BIG_ENDIAN).long
                hdrLen = 16L
            } else if (boxSize == 0L) {
                boxSize = end - pos
            }
            if (boxSize < hdrLen) return null
            when (boxType) {
                "moov" -> return scanMp4Box(raf, pos + hdrLen, (pos + boxSize).coerceAtMost(end))
                "mvhd" -> {
                    raf.seek(pos + hdrLen)
                    val version = raf.readUnsignedByte()
                    raf.skipBytes(3) // flags
                    return if (version == 1) {
                        raf.skipBytes(16) // creation + modification
                        val timescale = raf.readInt().toLong() and 0xFFFFFFFFL
                        val duration = raf.readLong()
                        if (timescale > 0L) duration.toDouble() / timescale.toDouble() else null
                    } else {
                        raf.skipBytes(8) // creation + modification
                        val timescale = raf.readInt().toLong() and 0xFFFFFFFFL
                        val duration = raf.readInt().toLong() and 0xFFFFFFFFL
                        if (timescale > 0L) duration.toDouble() / timescale.toDouble() else null
                    }
                }
            }
            pos += boxSize
        }
        return null
    }

    /** Parses the last cue end timestamp from an `.srt` file in seconds. */
    fun readSrtEndSeconds(file: File): Double? = runCatching {
        if (!file.exists() || !file.isFile) return@runCatching null
        // Read tail 8 KB first (fast for huge SRT files), fallback to full text if needed
        val tailText = RandomAccessFile(file, "r").use { raf ->
            val len = raf.length()
            val readLen = len.coerceAtMost(8192L).toInt()
            raf.seek((len - readLen).coerceAtLeast(0L))
            val buf = ByteArray(readLen)
            raf.readFully(buf)
            String(buf, Charsets.UTF_8)
        }
        parseLastSrtTimestampSeconds(tailText)
            ?: parseLastSrtTimestampSeconds(file.readText(Charsets.UTF_8))
    }.getOrNull()

    fun parseLastSrtTimestampSeconds(text: String): Double? {
        val regex = Regex("""(\d{2}):(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{2}):(\d{2}):(\d{2})[,.](\d{3})""")
        val last = regex.findAll(text).lastOrNull() ?: return null
        val h = last.groupValues[5].toLong()
        val m = last.groupValues[6].toLong()
        val s = last.groupValues[7].toLong()
        val ms = last.groupValues[8].toLong()
        return h * 3600.0 + m * 60.0 + s + ms / 1000.0
    }

    /**
     * Pairs videos to subtitles using:
     * 1) exact base name match
     * 2) closest unique duration match (within toleranceSec, default 45s)
     */
    fun matchSubtitlesByDuration(
        videosWithDur: List<Pair<File, Double?>>,
        subsWithDur: List<Pair<File, Double?>>,
        toleranceSec: Double = 45.0
    ): Map<File, File> {
        val matched = mutableMapOf<File, File>()
        val usedVideos = mutableSetOf<File>()
        val usedSubs = mutableSetOf<File>()

        // Pass 1: exact base name
        for ((vid, _) in videosWithDur) {
            val base = vid.nameWithoutExtension
            val exactSub = subsWithDur.firstOrNull { (sf, _) ->
                sf !in usedSubs && splitSubtitleSuffix(sf.name).first.equals(base, ignoreCase = true)
            }?.first
            if (exactSub != null) {
                matched[exactSub] = vid
                usedVideos.add(vid)
                usedSubs.add(exactSub)
            }
        }

        // Pass 2: greedy closest duration match within tolerance
        val pairs = mutableListOf<Triple<File, File, Double>>()
        for ((sf, sd) in subsWithDur) {
            if (sf in usedSubs || sd == null || sd <= 10.0) continue
            for ((vf, vd) in videosWithDur) {
                if (vf in usedVideos || vd == null || vd <= 10.0) continue
                val diff = abs(vd - sd)
                if (diff <= toleranceSec) {
                    pairs.add(Triple(sf, vf, diff))
                }
            }
        }
        pairs.sortBy { it.third }
        for ((sf, vf, _) in pairs) {
            if (sf in usedSubs || vf in usedVideos) continue
            matched[sf] = vf
            usedSubs.add(sf)
            usedVideos.add(vf)
        }
        return matched
    }

    /**
     * Fast, strong duplicate fingerprint (exact byte size + 5 × 64 KB SHA-256 samples across the file).
     * Instant even on 3 GB videos while avoiding accidental false positives.
     */
    fun fastFingerprint(file: File): String = runCatching {
        val sz = file.length()
        val md = MessageDigest.getInstance("SHA-256")
        val chunk = 65536
        RandomAccessFile(file, "r").use { raf ->
            if (sz <= chunk * 5L) {
                val buf = ByteArray(sz.toInt().coerceAtLeast(0))
                if (buf.isNotEmpty()) {
                    raf.readFully(buf)
                    md.update(buf)
                }
            } else {
                val buf = ByteArray(chunk)
                for (frac in doubleArrayOf(0.0, 0.25, 0.5, 0.75, 1.0)) {
                    val pos = ((sz - chunk) * frac).toLong().coerceIn(0L, sz - chunk)
                    raf.seek(pos)
                    raf.readFully(buf)
                    md.update(buf)
                }
            }
        }
        val hex = md.digest().joinToString("") { "%02x".format(it) }.take(24)
        "${sz}_$hex"
    }.getOrDefault("")

    fun areFilesIdentical(a: File, b: File): Boolean {
        if (!a.exists() || !b.exists() || !a.isFile || !b.isFile) return false
        if (a.length() != b.length()) return false
        val fpA = fastFingerprint(a)
        val fpB = fastFingerprint(b)
        return fpA.isNotEmpty() && fpA == fpB
    }

    fun formatDuration(seconds: Double?): String {
        if (seconds == null || seconds <= 0.0) return "—"
        val total = seconds.toLong()
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%02d:%02d", m, s)
    }
}
