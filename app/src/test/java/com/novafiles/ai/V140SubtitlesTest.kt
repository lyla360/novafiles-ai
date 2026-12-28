package com.novafiles.ai

import com.novafiles.ai.data.MediaMetaUtils
import com.novafiles.ai.data.SubtitleBgStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class V140SubtitlesTest {

    @Test
    fun shiftSrtTimestamps_shiftsForwardAndClampsAtZero() {
        val srt = "1\n00:00:01,500 --> 00:00:04,250\nLine\n"
        val forward = MediaMetaUtils.shiftSrtTimestamps(srt, 1250L)
        assertTrue(forward.contains("00:00:02,750 --> 00:00:05,500"))

        val clamped = MediaMetaUtils.shiftSrtTimestamps(srt, -3000L)
        assertTrue(clamped.contains("00:00:00,000 --> 00:00:01,250"))
    }

    @Test
    fun findSidecarSubtitles_discoversLinkedSiblingSrtFolder() {
        val root = Files.createTempDirectory("nf_linked_test").toFile()
        try {
            val vidDir = File(root, "Videos").apply { mkdirs() }
            val srtDir = File(root, "SRT").apply { mkdirs() }
            val vid = File(vidDir, "ep01.mp4").apply { writeText("v") }
            val arSrt = File(srtDir, "ep01.ar.srt").apply { writeText("s") }
            File(srtDir, "ep01.en.srt").apply { writeText("s") }
            File(srtDir, "other.ar.srt").apply { writeText("s") }

            val found = MediaMetaUtils.findSidecarSubtitles(vid)
            assertEquals(2, found.size)
            assertEquals(arSrt.absolutePath, MediaMetaUtils.findBestSubtitleForPlayback(vid)?.absolutePath)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun subtitleBgStyle_hasAllExpectedStyles() {
        assertEquals(5, SubtitleBgStyle.entries.size)
    }
}
