package com.novafiles.ai.ai

import com.novafiles.ai.data.FileItem
import com.novafiles.ai.data.FileUtils

object AiPrompts {

    fun assistantSystemPrompt(isArabic: Boolean): String = if (isArabic) {
        "أنت المساعد الذكي داخل تطبيق NovaFiles AI لإدارة وقراءة الملفات على Android. " +
            "أجب بإيجاز ووضوح باللغة العربية. ساعد المستخدم في تلخيص PDF والنصوص، ترجمة النصوص المستخرجة بالـ OCR، " +
            "تنظيم المجلدات، اقتراح أسماء احترافية للملفات، وتقديم نصائح لتوفير مساحة التخزين."
    } else {
        "You are the smart assistant inside NovaFiles AI, an Android file manager and universal reader. " +
            "Respond concisely and clearly. Help summarize PDFs/text, translate OCR text, organize folders, " +
            "suggest clean filenames, and give storage cleanup tips."
    }

    fun renameBatchMessages(files: List<FileItem>, isArabic: Boolean): List<AiChatMessage> {
        val listBlock = files.joinToString("\n") { item ->
            "- ${item.name} | type=${item.extension.ifBlank { "folder" }} | size=${FileUtils.formatBytes(item.size)} | date=${FileUtils.formatDate(item.lastModified)}"
        }
        val sys = "You are a file renaming assistant. Return ONLY a valid JSON array with no markdown fences. " +
            "Format: [{\"original\":\"exact original name\",\"suggested\":\"clean_readable_name.ext\",\"reason\":\"short reason\"}]. " +
            "Always preserve the original file extension. Avoid illegal filename characters (\\/:*?\"<>|)."
        val langHint = if (isArabic) "Write short reasons in Arabic." else "Write short reasons in English."
        return listOf(
            AiChatMessage("system", sys),
            AiChatMessage("user", "Suggest cleaner, descriptive filenames for:\n$listBlock\n$langHint")
        )
    }

    fun summarizeMessages(title: String, text: String, isArabic: Boolean): List<AiChatMessage> {
        val clipped = text.take(8000)
        val prompt = if (isArabic) {
            "لخّص المحتوى التالي من الملف ($title) في نقاط واضحة ومرتّبة باللغة العربية، ثم اذكر أهم الخلاصات:\n\n$clipped"
        } else {
            "Summarize the following content from ($title) into clear bullet points and key takeaways:\n\n$clipped"
        }
        return listOf(
            AiChatMessage("system", assistantSystemPrompt(isArabic)),
            AiChatMessage("user", prompt)
        )
    }

    fun translateMessages(text: String, targetArabic: Boolean): List<AiChatMessage> {
        val clipped = text.take(6000)
        val prompt = if (targetArabic) {
            "ترجم النص التالي إلى عربية سليمة وواضحة:\n\n$clipped"
        } else {
            "Translate the following text into clear, natural English:\n\n$clipped"
        }
        return listOf(
            AiChatMessage("system", "You are an accurate translator. Output only the translation."),
            AiChatMessage("user", prompt)
        )
    }
}
