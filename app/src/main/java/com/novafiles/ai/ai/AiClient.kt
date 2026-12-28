package com.novafiles.ai.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class AiClient {

    suspend fun chat(
        provider: AiProvider,
        model: String,
        baseUrl: String,
        apiKey: String,
        messages: List<AiChatMessage>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (provider.requiresKey && apiKey.isBlank()) {
                error("API key required for ${provider.displayName}. Switch to Pollinations for free key-less AI.")
            }
            val cleanBase = AiParser.normalizeBaseUrl(baseUrl, provider.defaultBaseUrl)
            if (provider == AiProvider.GEMINI) {
                callGemini(cleanBase, model.ifBlank { provider.defaultModel }, apiKey, messages)
            } else {
                callOpenAiCompatible(provider, cleanBase, model.ifBlank { provider.defaultModel }, apiKey, messages)
            }
        }
    }

    suspend fun listAvailableModels(
        provider: AiProvider,
        baseUrl: String,
        apiKey: String,
        freeOnly: Boolean = true
    ): Result<List<AiModelOption>> = withContext(Dispatchers.IO) {
        runCatching {
            if (provider == AiProvider.POLLINATIONS) {
                return@runCatching listOf(
                    AiModelOption("openai", "OpenAI GPT (Free)", true),
                    AiModelOption("mistral", "Mistral (Free)", true),
                    AiModelOption("llama", "Llama (Free)", true),
                    AiModelOption("deepseek", "DeepSeek (Free)", true),
                    AiModelOption("qwen-coder", "Qwen Coder (Free)", true)
                )
            }
            val cleanBase = AiParser.normalizeBaseUrl(baseUrl, provider.defaultBaseUrl)
            val endpoint = if (provider == AiProvider.GEMINI) {
                "$cleanBase/models?key=$apiKey"
            } else {
                "$cleanBase/models"
            }
            val body = httpGet(endpoint, provider, apiKey)
            if (provider == AiProvider.GEMINI) {
                AiParser.parseGeminiModels(body)
            } else {
                AiParser.parseOpenAiModels(body, provider, freeOnly)
            }
        }
    }

    private fun callOpenAiCompatible(
        provider: AiProvider,
        baseUrl: String,
        model: String,
        apiKey: String,
        messages: List<AiChatMessage>
    ): String {
        val url = "$baseUrl/chat/completions"
        val payload = buildJsonObject {
            put("model", model)
            put("temperature", 0.4)
            put("messages", buildJsonArray {
                messages.forEach { msg ->
                    add(buildJsonObject {
                        put("role", msg.role)
                        put("content", msg.content)
                    })
                }
            })
        }.toString()

        val response = httpPost(url, payload, provider, apiKey)
        return AiParser.parseOpenAiReply(response)
    }

    private fun callGemini(
        baseUrl: String,
        model: String,
        apiKey: String,
        messages: List<AiChatMessage>
    ): String {
        val url = "$baseUrl/models/$model:generateContent?key=$apiKey"
        val systemText = messages.filter { it.role == "system" }.joinToString("\n") { it.content }
        val turns = messages.filter { it.role != "system" }
        val payload = buildJsonObject {
            if (systemText.isNotBlank()) {
                put("systemInstruction", buildJsonObject {
                    put("parts", JsonArray(listOf(JsonObject(mapOf("text" to JsonPrimitive(systemText))))))
                })
            }
            put("contents", buildJsonArray {
                turns.forEach { msg ->
                    add(buildJsonObject {
                        put("role", if (msg.role == "assistant") "model" else "user")
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", msg.content) })
                        })
                    })
                }
            })
        }.toString()

        val response = httpPost(url, payload, AiProvider.GEMINI, apiKey)
        return AiParser.parseGeminiReply(response)
    }

    private fun httpGet(urlStr: String, provider: AiProvider, apiKey: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/json")
            applyAuthHeaders(this, provider, apiKey)
        }
        return readResponse(conn)
    }

    private fun httpPost(urlStr: String, jsonBody: String, provider: AiProvider, apiKey: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 20_000
            readTimeout = 45_000
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
            applyAuthHeaders(this, provider, apiKey)
        }
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(jsonBody) }
        return readResponse(conn)
    }

    private fun applyAuthHeaders(conn: HttpURLConnection, provider: AiProvider, apiKey: String) {
        if (provider != AiProvider.GEMINI && apiKey.isNotBlank()) {
            conn.setRequestProperty("Authorization", "Bearer $apiKey")
        }
        if (provider == AiProvider.OPENROUTER) {
            conn.setRequestProperty("HTTP-Referer", "https://github.com/lyla360/novafiles-ai")
            conn.setRequestProperty("X-Title", "NovaFiles AI")
        }
    }

    private fun readResponse(conn: HttpURLConnection): String {
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.let {
            BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
        }.orEmpty()
        if (code !in 200..299) {
            val snippet = text.take(260)
            error("HTTP $code: $snippet")
        }
        return text
    }
}
