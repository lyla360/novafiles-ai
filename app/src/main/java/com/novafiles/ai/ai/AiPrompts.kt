package com.novafiles.ai.ai

import com.novafiles.ai.data.FileItem
import com.novafiles.ai.data.FileUtils
import com.novafiles.ai.i18n.AppLanguage

object AiPrompts {

    fun assistantSystemPrompt(language: AppLanguage): String {
        val langName = language.englishName()
        return "You are the smart assistant inside NovaFiles AI, an Android file manager and universal reader. " +
            "Always reply concisely and clearly in $langName. Help summarize PDFs/text, translate OCR text, " +
            "organize folders, suggest clean filenames, and give storage cleanup tips."
    }

    fun renameBatchMessages(files: List<FileItem>, language: AppLanguage): List<AiChatMessage> {
        val listBlock = files.joinToString("\n") { item ->
            "- ${item.name} | type=${item.extension.ifBlank { "folder" }} | size=${FileUtils.formatBytes(item.size)} | date=${FileUtils.formatDate(item.lastModified)}"
        }
        val sys = "You are a file renaming assistant. Return ONLY a valid JSON array with no markdown fences. " +
            "Format: [{\"original\":\"exact original name\",\"suggested\":\"clean_readable_name.ext\",\"reason\":\"short reason\"}]. " +
            "Always preserve the original file extension. Avoid illegal filename characters (\\/:*?\"<>|)."
        val langHint = "Write short reasons in ${language.englishName()}."
        return listOf(
            AiChatMessage("system", sys),
            AiChatMessage("user", "Suggest cleaner, descriptive filenames for:\n$listBlock\n$langHint")
        )
    }

    fun smartOrganizeMessages(rootName: String, videoLines: List<String>, language: AppLanguage): List<AiChatMessage> {
        val sys = "You organize video/series folders cleanly while preserving pairing with .srt subtitles. " +
            "Return ONLY a valid JSON array with no markdown fences. " +
            "Schema: [{\"original\":\"exact relative path from list\",\"folder\":\"Series Name or '.'\",\"newName\":\"Series Name - م01 ج01.mp4\"}]. " +
            "Rules: keep series episodes under the same clean folder name; use consistent numbering (مXX جXX in Arabic or SXXEXX otherwise); " +
            "never put videos into generic 'Videos' or 'Documents' folders; keep standalone movies in a single standalone folder; always preserve the file extension."
        val langHint = "Target naming language: ${language.englishName()}."
        val list = videoLines.joinToString("\n") { "- $it" }
        return listOf(
            AiChatMessage("system", sys),
            AiChatMessage("user", "Organize folder '$rootName':\n$list\n$langHint")
        )
    }
}
