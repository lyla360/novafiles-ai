package com.novafiles.ai

import com.novafiles.ai.data.FileCategory
import com.novafiles.ai.data.FileItem
import com.novafiles.ai.data.SmartOrganizer
import com.novafiles.ai.data.ThemeMode
import com.novafiles.ai.i18n.AppLanguage
import com.novafiles.ai.i18n.AppStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V110FeaturesTest {

    @Test
    fun languages_resolveRtlOnlyForArabic() {
        assertTrue(AppStrings.forLanguage(AppLanguage.AR).isRtl)
        assertFalse(AppStrings.forLanguage(AppLanguage.EN).isRtl)
        assertFalse(AppStrings.forLanguage(AppLanguage.FR).isRtl)
        assertFalse(AppStrings.forLanguage(AppLanguage.ES).isRtl)
        assertFalse(AppStrings.forLanguage(AppLanguage.DE).isRtl)
        assertFalse(AppStrings.forLanguage(AppLanguage.TR).isRtl)
    }

    @Test
    fun themeModes_hasSevenThemes() {
        assertEquals(7, ThemeMode.entries.size)
    }

    @Test
    fun allLanguages_haveDistinctSettingsTitles() {
        val titles = listOf(AppLanguage.AR, AppLanguage.EN, AppLanguage.FR, AppLanguage.ES, AppLanguage.DE, AppLanguage.TR)
            .map { AppStrings.forLanguage(it).settingsTitle }
            .toSet()
        assertEquals(6, titles.size)
    }

    @Test
    fun smartOrganizer_groupsLooseFilesAndSkipsFoldersAndHidden() {
        val items = listOf(
            FileItem("/d/sub", "sub", true, 0L, 1L, "", FileCategory.ALL),
            FileItem("/d/.secret", ".secret", false, 10L, 1L, "", FileCategory.OTHER),
            FileItem("/d/a.jpg", "a.jpg", false, 100L, 1L, "jpg", FileCategory.IMAGES),
            FileItem("/d/b.png", "b.png", false, 200L, 1L, "png", FileCategory.IMAGES),
            FileItem("/d/doc.pdf", "doc.pdf", false, 300L, 1L, "pdf", FileCategory.PDF)
        )
        val plan = SmartOrganizer.buildPlan(items)
        assertEquals(2, plan.size)
        assertEquals("Images", plan.first().folderName)
        assertEquals(2, plan.first().items.size)
        assertEquals("PDF", plan[1].folderName)
    }
}
