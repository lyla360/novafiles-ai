package com.novafiles.ai

import com.novafiles.ai.data.FileCategory
import com.novafiles.ai.data.FileItem
import com.novafiles.ai.data.MediaMetaUtils
import com.novafiles.ai.data.SmartOrganizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class V130OrganizerTest {

    @Test
    fun splitSubtitleSuffix_handlesLanguageCodes() {
        assertEquals("Series - م01 ج01" to ".ar.srt", MediaMetaUtils.splitSubtitleSuffix("Series - م01 ج01.ar.srt"))
        assertEquals("Movie" to ".en.srt", MediaMetaUtils.splitSubtitleSuffix("Movie.en.srt"))
        assertEquals("Plain" to ".srt", MediaMetaUtils.splitSubtitleSuffix("Plain.srt"))
    }

    @Test
    fun parseLastSrtTimestampSeconds_readsEndTime() {
        val srt = """
            1
            00:00:01,000 --> 00:00:03,500
            Hello

            2
            02:09:45,100 --> 02:09:50,432
            End line
        """.trimIndent()
        val endSec = MediaMetaUtils.parseLastSrtTimestampSeconds(srt)!!
        assertEquals(2 * 3600 + 9 * 60 + 50.432, endSec, 0.01)
    }

    @Test
    fun matchSubtitlesByDuration_pairsDifferentLanguagesAccurately() {
        val v1 = File("/tmp/space_m12.mp4")
        val v2 = File("/tmp/sect_m03.mp4")
        val s1 = File("/tmp/MULTISUB_12.ar.srt")
        val s2 = File("/tmp/MULTISUB_3.ar.srt")

        val matched = MediaMetaUtils.matchSubtitlesByDuration(
            videosWithDur = listOf(v1 to 7802.0, v2 to 10753.0),
            subsWithDur = listOf(s1 to 7790.4, s2 to 10753.4),
            toleranceSec = 45.0
        )
        assertEquals(v1, matched[s1])
        assertEquals(v2, matched[s2])
    }

    @Test
    fun quickPlan_neverSeparatesPairedSrtFromVideo() {
        val items = listOf(
            FileItem("/d/ep01.mp4", "ep01.mp4", false, 1000L, 1L, "mp4", FileCategory.VIDEOS),
            FileItem("/d/ep01.ar.srt", "ep01.ar.srt", false, 50L, 1L, "srt", FileCategory.DOCUMENTS),
            FileItem("/d/notes.txt", "notes.txt", false, 20L, 1L, "txt", FileCategory.DOCUMENTS)
        )
        val plan = SmartOrganizer.buildPlan(items)
        val videosBucket = plan.first { it.folderName == "Videos" }
        val docsBucket = plan.first { it.folderName == "Documents" }
        assertTrue(videosBucket.items.any { it.name == "ep01.ar.srt" })
        assertEquals(1, docsBucket.items.size)
        assertEquals("notes.txt", docsBucket.items.first().name)
    }

    @Test
    fun parseSmartOrganizeJson_extractsFolderAndNewName() {
        val raw = """
            ```json
            [{"original":"Videos/ep.mp4","folder":"My Series","newName":"My Series - م01 ج01.mp4"}]
            ```
        """.trimIndent()
        val parsed = SmartOrganizer.parseSmartOrganizeJson(raw)
        assertEquals("My Series" to "My Series - م01 ج01.mp4", parsed["Videos/ep.mp4"])
    }
}
