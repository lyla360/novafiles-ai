package com.novafiles.ai

import com.novafiles.ai.ai.AiParser
import com.novafiles.ai.ai.AiProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiParsingTest {

    @Test
    fun normalizeBaseUrl_stripsEndpoints() {
        assertEquals(
            "https://openrouter.ai/api/v1",
            AiParser.normalizeBaseUrl("https://openrouter.ai/api/v1/chat/completions/", AiProvider.OPENROUTER.defaultBaseUrl)
        )
        assertEquals(
            "https://opencode.ai/zen/v1",
            AiParser.normalizeBaseUrl("https://opencode.ai/zen/v1/models", AiProvider.OPENCODE.defaultBaseUrl)
        )
    }

    @Test
    fun parseOpenAiModels_filtersFreeModelsOnOpenRouter() {
        val sample = """
            {
              "data": [
                {"id": "meta-llama/llama-3.3-70b-instruct:free", "name": "Llama Free", "pricing": {"prompt": "0", "completion": "0"}},
                {"id": "openai/gpt-4o", "name": "GPT-4o Paid", "pricing": {"prompt": "0.000005", "completion": "0.000015"}},
                {"id": "qwen/qwen-zero", "name": "Zero Priced", "pricing": {"prompt": "0", "completion": "0"}}
              ]
            }
        """.trimIndent()

        val free = AiParser.parseOpenAiModels(sample, AiProvider.OPENROUTER, freeOnly = true)
        assertEquals(2, free.size)
        assertTrue(free.all { it.isFree })
        assertFalse(free.any { it.id == "openai/gpt-4o" })
    }

    @Test
    fun parseOpenAiReply_extractsContent() {
        val body = """
            {"choices":[{"message":{"role":"assistant","content":"  مرحباً بك في NovaFiles  "}}]}
        """.trimIndent()
        assertEquals("مرحباً بك في NovaFiles", AiParser.parseOpenAiReply(body))
    }

    @Test
    fun parseGeminiReply_extractsText() {
        val body = """
            {"candidates":[{"content":{"parts":[{"text":"Summary ready"}]}}]}
        """.trimIndent()
        assertEquals("Summary ready", AiParser.parseGeminiReply(body))
    }

    @Test
    fun parseRenameJson_extractsFromMarkdownWrappedResponse() {
        val raw = """
            Here are suggestions:
            ```json
            [{"original":"IMG_1024.jpg","suggested":"sunset_beach.jpg","reason":"Clearer name"}]
            ```
        """.trimIndent()
        val parsed = AiParser.parseRenameJson(raw)
        assertEquals(1, parsed.size)
        assertEquals("sunset_beach.jpg", parsed["IMG_1024.jpg"]?.first)
        assertEquals("Clearer name", parsed["IMG_1024.jpg"]?.second)
    }
}
