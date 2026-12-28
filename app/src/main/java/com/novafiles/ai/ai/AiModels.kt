package com.novafiles.ai.ai

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

enum class AiProvider(
    val displayName: String,
    val badgeAr: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val requiresKey: Boolean
) {
    POLLINATIONS(
        displayName = "Pollinations AI",
        badgeAr = "مجاني بلا مفتاح",
        defaultBaseUrl = "https://text.pollinations.ai/openai",
        defaultModel = "openai",
        requiresKey = false
    ),
    OPENROUTER(
        displayName = "OpenRouter Free",
        badgeAr = "نماذج :free",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "meta-llama/llama-3.3-70b-instruct:free",
        requiresKey = true
    ),
    OPENCODE(
        displayName = "OpenCode Zen / Custom",
        badgeAr = "مجاني / مخصص",
        defaultBaseUrl = "https://opencode.ai/zen/v1",
        defaultModel = "big-pickle",
        requiresKey = false
    ),
    GROQ(
        displayName = "Groq Cloud",
        badgeAr = "سريع جداً (مجاني)",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        requiresKey = true
    ),
    GEMINI(
        displayName = "Google Gemini",
        badgeAr = "خطة مجانية",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-2.5-flash",
        requiresKey = true
    )
}

@Serializable
data class AiChatMessage(
    val role: String, // "user" | "assistant" | "system"
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class AiModelOption(
    val id: String,
    val label: String,
    val isFree: Boolean = true
)

@Serializable
data class AiRenameSuggestion(
    val originalPath: String,
    val originalName: String,
    val suggestedName: String,
    val reason: String = ""
)

object AiParser {
    val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun normalizeBaseUrl(raw: String, fallback: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return fallback.trimEnd('/')
        return trimmed
            .removeSuffix("/chat/completions")
            .removeSuffix("/models")
            .trimEnd('/')
    }

    fun isFreeOpenRouterModel(id: String, promptPrice: String?, completionPrice: String?): Boolean {
        if (id.endsWith(":free", ignoreCase = true) || id.contains("big-pickle", ignoreCase = true)) {
            return true
        }
        val p = promptPrice?.toDoubleOrNull()
        val c = completionPrice?.toDoubleOrNull()
        return p != null && c != null && p == 0.0 && c == 0.0
    }

    fun parseOpenAiModels(body: String, provider: AiProvider, freeOnly: Boolean): List<AiModelOption> {
        return runCatching {
            val root = json.parseToJsonElement(body).jsonObject
            val data = root["data"]?.jsonArray ?: return@runCatching emptyList()
            data.mapNotNull { el ->
                val obj = el.jsonObject
                val id = obj["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val pricing = obj["pricing"]?.jsonObject
                val promptPrice = pricing?.get("prompt")?.jsonPrimitive?.content
                val completionPrice = pricing?.get("completion")?.jsonPrimitive?.content
                val isFree = when (provider) {
                    AiProvider.POLLINATIONS -> true
                    AiProvider.OPENROUTER -> isFreeOpenRouterModel(id, promptPrice, completionPrice)
                    AiProvider.OPENCODE -> isFreeOpenRouterModel(id, promptPrice, completionPrice) ||
                        id.contains("free", ignoreCase = true) ||
                        id.contains("big-pickle", ignoreCase = true)
                    else -> true
                }
                if (freeOnly && provider == AiProvider.OPENROUTER && !isFree) return@mapNotNull null
                AiModelOption(
                    id = id,
                    label = obj["name"]?.jsonPrimitive?.content ?: id,
                    isFree = isFree
                )
            }
        }.getOrDefault(emptyList())
    }

    fun parseOpenAiReply(body: String): String {
        val root = json.parseToJsonElement(body).jsonObject
        val choices = root["choices"]?.jsonArray
        val firstMsg = choices?.firstOrNull()?.jsonObject?.get("message")?.jsonObject
        val content = firstMsg?.get("content")?.jsonPrimitive?.content
        return content?.trim() ?: throw IllegalStateException("Empty AI response")
    }

    fun parseGeminiReply(body: String): String {
        val root = json.parseToJsonElement(body).jsonObject
        val candidates = root["candidates"]?.jsonArray
        val parts = candidates?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray
        val text = parts?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.content
        return text?.trim() ?: throw IllegalStateException("Empty Gemini response")
    }

    fun parseGeminiModels(body: String): List<AiModelOption> {
        return runCatching {
            val root = json.parseToJsonElement(body).jsonObject
            val models = root["models"]?.jsonArray ?: return@runCatching emptyList()
            models.mapNotNull { el ->
                val obj = el.jsonObject
                val rawName = obj["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val id = rawName.removePrefix("models/")
                val methods = obj["supportedGenerationMethods"]?.jsonArray?.map {
                    it.jsonPrimitive.content
                }.orEmpty()
                if ("generateContent" !in methods) return@mapNotNull null
                if (!id.contains("gemini", ignoreCase = true)) return@mapNotNull null
                AiModelOption(
                    id = id,
                    label = obj["displayName"]?.jsonPrimitive?.content ?: id,
                    isFree = true
                )
            }
        }.getOrDefault(emptyList())
    }

    /** Extracts a JSON array of {"original": "...", "suggested": "...", "reason": "..."} from AI text. */
    fun parseRenameJson(rawText: String): Map<String, Pair<String, String>> {
        val start = rawText.indexOf('[')
        val end = rawText.lastIndexOf(']')
        if (start == -1 || end <= start) return emptyMap()
        val slice = rawText.substring(start, end + 1)
        return runCatching {
            val arr = json.parseToJsonElement(slice).jsonArray
            buildMap {
                arr.forEach { el ->
                    val obj = el.jsonObject
                    val orig = obj["original"]?.jsonPrimitive?.content?.trim() ?: return@forEach
                    val sug = obj["suggested"]?.jsonPrimitive?.content?.trim() ?: return@forEach
                    val reason = obj["reason"]?.jsonPrimitive?.content?.trim().orEmpty()
                    if (orig.isNotEmpty() && sug.isNotEmpty()) {
                        put(orig, sug to reason)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }
}
