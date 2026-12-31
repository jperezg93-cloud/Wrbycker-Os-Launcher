package com.wrbycker.os.ai

import com.wrbycker.os.domain.model.AiFontChoice
import com.wrbycker.os.domain.model.AiIconStyleMode
import com.wrbycker.os.domain.model.AiProvider
import com.wrbycker.os.domain.model.AiThemeBlueprint
import com.wrbycker.os.domain.model.CustomBackdropPattern
import com.wrbycker.os.domain.model.IconShapeType
import com.wrbycker.os.domain.model.ThemePresetId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

class AiArtDirectorClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        // Thinking models stay silent while they reason, before sending the first byte
        .readTimeout(90, TimeUnit.SECONDS)
        .build()
) {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun testConnection(
        provider: AiProvider,
        modelId: String,
        apiKey: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotBlank()) { "Ingresa una API Key primero." }
            val resolvedModel = when (provider) {
                AiProvider.GEMINI -> normalizeGeminiModelId(modelId)
                AiProvider.OPENROUTER -> normalizeOpenRouterModelId(modelId)
            }
            val prompt = """{"status":"OK"}"""
            val text = when (provider) {
                AiProvider.GEMINI -> callGemini(
                    modelId = resolvedModel,
                    apiKey = cleanKey,
                    prompt = "Devuelve exactamente: $prompt",
                    imageBase64Jpeg = null,
                    strictJson = true,
                    maxOutputTokens = PING_MAX_OUTPUT_TOKENS,
                    thinkingLevel = PING_THINKING_LEVEL
                )
                AiProvider.OPENROUTER -> callOpenRouter(
                    modelId = resolvedModel,
                    apiKey = cleanKey,
                    prompt = "Devuelve exactamente: $prompt",
                    strictJson = true,
                    maxTokens = PING_MAX_OUTPUT_TOKENS
                )
            }
            check(text.isNotBlank()) { "${provider.label} devolvió texto vacío." }
            "Conexión verificada con ${provider.label} ($resolvedModel)."
        }
    }

    suspend fun generateTotalTheme(
        provider: AiProvider,
        modelId: String,
        apiKey: String,
        userBrief: String,
        imageBase64Jpeg: String? = null
    ): Result<AiThemeBlueprint> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotBlank()) { "Configura tu API Key o usa el modo offline con Palette." }

            val compactPrompt = buildCompactThemePrompt(userBrief)
            val rawResponse = when (provider) {
                AiProvider.GEMINI -> callGemini(
                    modelId = modelId,
                    apiKey = cleanKey,
                    prompt = compactPrompt,
                    imageBase64Jpeg = imageBase64Jpeg,
                    strictJson = true,
                    maxOutputTokens = DEFAULT_MAX_OUTPUT_TOKENS,
                    thinkingLevel = THEME_THINKING_LEVEL
                )
                AiProvider.OPENROUTER -> callOpenRouter(
                    modelId = modelId,
                    apiKey = cleanKey,
                    prompt = compactPrompt,
                    strictJson = true,
                    maxTokens = DEFAULT_MAX_OUTPUT_TOKENS
                )
            }
            parseThemeBlueprintJson(rawResponse, userBrief = userBrief)
        }
    }

    private fun callGemini(
        modelId: String,
        apiKey: String,
        prompt: String,
        imageBase64Jpeg: String?,
        strictJson: Boolean,
        maxOutputTokens: Int,
        thinkingLevel: String
    ): String {
        val cleanModel = normalizeGeminiModelId(modelId)
        val payload = buildGeminiPayload(
            prompt = prompt,
            imageBase64Jpeg = imageBase64Jpeg,
            strictJson = strictJson,
            maxOutputTokens = maxOutputTokens,
            thinkingLevel = thinkingLevel.takeIf { supportsThinkingLevel(cleanModel) }
        )
        val safeRoute = buildGeminiSafeRoute(cleanModel)
        val url = "https://generativelanguage.googleapis.com$safeRoute?key=$apiKey"
        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                error("Gemini HTTP ${response.code} ($safeRoute): ${extractErrorMessage(body, apiKey)}")
            }
            return extractGeminiText(body)
        }
    }

    private fun callOpenRouter(
        modelId: String,
        apiKey: String,
        prompt: String,
        strictJson: Boolean,
        maxTokens: Int
    ): String {
        val cleanModel = normalizeOpenRouterModelId(modelId)
        val payload = buildOpenRouterPayload(
            modelId = cleanModel,
            prompt = prompt,
            strictJson = strictJson,
            maxTokens = maxTokens
        )
        val safeRoute = "/api/v1/chat/completions"
        val request = Request.Builder()
            .url("https://openrouter.ai$safeRoute")
            .header("Authorization", "Bearer $apiKey")
            .header("HTTP-Referer", "https://wrbycker.os")
            .header("X-Title", "wrbycker OS")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                error("OpenRouter HTTP ${response.code} ($safeRoute): ${extractErrorMessage(body, apiKey)}")
            }
            return extractOpenRouterText(body)
        }
    }

    private fun extractErrorMessage(body: String, apiKey: String): String {
        val raw = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("").ifBlank { "Verifica tu API Key o modelo." }
        return if (apiKey.isNotBlank()) raw.replace(apiKey, "***") else raw
    }

    companion object {
        // The cap covers thinking + answer, so it needs room for both. Only tokens used are billed.
        const val DEFAULT_MAX_OUTPUT_TOKENS = 16_384
        const val PING_MAX_OUTPUT_TOKENS = 2_048
        const val THEME_THINKING_LEVEL = "medium"
        const val PING_THINKING_LEVEL = "low"

        /** thinkingLevel exists from Gemini 3 on; older or unknown ids keep the server default. */
        fun supportsThinkingLevel(modelId: String): Boolean {
            val major = Regex("^gemini-(\\d+)").find(normalizeGeminiModelId(modelId))
                ?.groupValues?.get(1)?.toIntOrNull()
            return major != null && major >= 3
        }

        /**
         * Joins the answer parts of a generateContent response, skipping thought summaries.
         * Fails with finishReason and token usage when there is no complete answer.
         */
        fun extractGeminiText(body: String): String {
            val root = parseResponseBody("Gemini", body)
            val candidate = root.optJSONArray("candidates")?.optJSONObject(0)
            val parts = candidate?.optJSONObject("content")?.optJSONArray("parts")
            val text = buildString {
                for (i in 0 until (parts?.length() ?: 0)) {
                    val part = parts?.optJSONObject(i) ?: continue
                    if (!part.optBoolean("thought", false) && !part.isNull("text")) append(part.optString("text"))
                }
            }.trim()
            val finishReason = candidate?.optString("finishReason").orEmpty()
            if (text.isNotEmpty() && finishReason != "MAX_TOKENS") return text

            val blockReason = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
            val usage = root.optJSONObject("usageMetadata")
            val details = listOfNotNull(
                "finishReason=${finishReason.ifBlank { "sin dato" }}",
                blockReason.takeIf { it.isNotBlank() }?.let { "blockReason=$it" },
                usage?.let {
                    "tokens: entrada ${it.optInt("promptTokenCount")}, " +
                        "pensamiento ${it.optInt("thoughtsTokenCount")}, " +
                        "respuesta ${it.optInt("candidatesTokenCount")}, " +
                        "total ${it.optInt("totalTokenCount")}"
                } ?: "sin usageMetadata"
            ).joinToString(" · ")
            error((if (text.isEmpty()) "Gemini no devolvió texto" else "Gemini cortó la respuesta") + " ($details).")
        }

        fun extractOpenRouterText(body: String): String {
            val root = parseResponseBody("OpenRouter", body)
            val choice = root.optJSONArray("choices")?.optJSONObject(0)
            val message = choice?.optJSONObject("message")
            val text = if (message == null || message.isNull("content")) "" else message.optString("content").trim()
            val finishReason = choice?.optString("finish_reason").orEmpty()
            if (text.isNotEmpty() && finishReason != "length") return text

            val usage = root.optJSONObject("usage")
            error(
                (if (text.isEmpty()) "OpenRouter no devolvió texto" else "OpenRouter cortó la respuesta") +
                    " (finish_reason=${finishReason.ifBlank { "sin dato" }}" +
                    (usage?.let { " · tokens: respuesta ${it.optInt("completion_tokens")}, total ${it.optInt("total_tokens")}" } ?: "") +
                    ")."
            )
        }

        private fun parseResponseBody(providerName: String, body: String): JSONObject {
            check(body.isNotBlank()) { "$providerName respondió sin contenido." }
            return runCatching { JSONObject(body) }
                .getOrElse { error("$providerName respondió con un formato que no es JSON.") }
        }

        fun normalizeGeminiModelId(rawModelId: String): String {
            var cleaned = rawModelId.trim().trimStart('/')
            if (cleaned.startsWith("models/", ignoreCase = true)) {
                cleaned = cleaned.substring("models/".length)
            }
            cleaned = cleaned.substringBefore(':').trim()
            return cleaned.ifBlank { AiProvider.GEMINI.defaultModel }
        }

        fun normalizeOpenRouterModelId(rawModelId: String): String {
            return rawModelId.trim().ifBlank { AiProvider.OPENROUTER.defaultModel }
        }

        fun buildGeminiSafeRoute(modelId: String): String {
            val cleanModel = normalizeGeminiModelId(modelId)
            return "/v1beta/models/$cleanModel:generateContent"
        }

        fun buildCompactThemePrompt(userBrief: String): String {
            val cleanBrief = userBrief.trim().take(280).ifBlank { "Tema minimalista oscuro wrbycker" }
            return """
Genera un JSON estricto para un tema de launcher Android (WCAG AA >= 4.5:1).
Claves exactas:
{"themeName":"string<=28","basePreset":"PORCELAIN_GLASS|WRBYCKER_AMOLED|LIQUID_STUDIO_HEX|SPATIAL_CARBON|GLASS_PASTEL","backgroundHex":"#RRGGBB","surfaceHex":"#RRGGBB","accentHex":"#RRGGBB","secondaryAccentHex":"#RRGGBB","fontFamily":"SPACE_GROTESK|PLUS_JAKARTA|JETBRAINS_MONO|SILKSCREEN","backdropPattern":"SOLID_POLED|MICRO_DOT|PIXEL_GRID|SUBTLE_GRADIENT","cardCornerRadiusDp":0-28,"cardBorderWidthDp":0-3.0,"iconStyleMode":"COLOR|MONOCHROME|OUTLINE","iconShape":"CIRCLE|SQUIRCLE|ROUNDED_SQUARE"}
Reglas: si piden "pixel" usa fontFamily="SILKSCREEN", backdropPattern="PIXEL_GRID" y cardCornerRadiusDp<=4. Si piden "sin bordes" usa cardBorderWidthDp=0.
Solicitud: $cleanBrief
            """.trimIndent()
        }

        fun buildGeminiPayload(
            prompt: String,
            imageBase64Jpeg: String? = null,
            strictJson: Boolean = true,
            maxOutputTokens: Int = DEFAULT_MAX_OUTPUT_TOKENS,
            thinkingLevel: String? = null
        ): JSONObject {
            val parts = JSONArray().apply {
                put(JSONObject().put("text", prompt))
                if (!imageBase64Jpeg.isNullOrBlank()) {
                    put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject()
                                .put("mime_type", "image/jpeg")
                                .put("data", imageBase64Jpeg)
                        )
                    )
                }
            }
            val genConfig = JSONObject()
                .put("maxOutputTokens", maxOutputTokens)
            if (thinkingLevel != null) {
                genConfig.put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevel))
            } else {
                // Thinking models tune sampling themselves; Gemini 4 ignores temperature
                genConfig.put("temperature", 0.4)
            }
            if (strictJson) {
                genConfig.put("responseMimeType", "application/json")
            }
            return JSONObject()
                .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
                .put("generationConfig", genConfig)
        }

        fun buildOpenRouterPayload(
            modelId: String,
            prompt: String,
            strictJson: Boolean = true,
            maxTokens: Int = DEFAULT_MAX_OUTPUT_TOKENS
        ): JSONObject {
            val payload = JSONObject()
                .put("model", normalizeOpenRouterModelId(modelId))
                .put("max_tokens", maxTokens)
                .put("temperature", 0.4)
                .put(
                    "messages",
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("role", "system")
                                .put("content", "Responde únicamente con JSON válido sin texto extra ni markdown.")
                        )
                        .put(
                            JSONObject()
                                .put("role", "user")
                                .put("content", prompt)
                        )
                )
            if (strictJson) {
                payload.put("response_format", JSONObject().put("type", "json_object"))
            }
            return payload
        }

        fun parseThemeBlueprintJson(raw: String, userBrief: String = ""): AiThemeBlueprint {
            val start = raw.indexOf('{')
            val end = raw.lastIndexOf('}')
            check(start >= 0 && end > start) {
                if (raw.isBlank()) "El modelo no devolvió ningún tema." else "El modelo no devolvió un tema en JSON."
            }
            val obj = runCatching { JSONObject(raw.substring(start, end + 1)) }
                .getOrElse { error("El modelo devolvió un tema con JSON incompleto o inválido.") }

            val wantsPixel = userBrief.contains("pixel", ignoreCase = true) ||
                userBrief.contains("8-bit", ignoreCase = true) ||
                userBrief.contains("8bit", ignoreCase = true)

            val preset = runCatching {
                ThemePresetId.valueOf(obj.optString("basePreset", "WRBYCKER_AMOLED").trim().uppercase())
            }.getOrDefault(ThemePresetId.WRBYCKER_AMOLED)

            val parsedFont = runCatching {
                AiFontChoice.valueOf(obj.optString("fontFamily", "SPACE_GROTESK").trim().uppercase())
            }.getOrDefault(AiFontChoice.SPACE_GROTESK)
            val fontFamily = if (wantsPixel) AiFontChoice.SILKSCREEN else parsedFont

            val parsedPattern = runCatching {
                CustomBackdropPattern.valueOf(obj.optString("backdropPattern", "MICRO_DOT").trim().uppercase())
            }.getOrDefault(CustomBackdropPattern.MICRO_DOT)
            val backdropPattern = if (wantsPixel) CustomBackdropPattern.PIXEL_GRID else parsedPattern

            val parsedRadius = obj.optInt("cardCornerRadiusDp", if (wantsPixel) 2 else 22).coerceIn(0, 28)
            val cardRadius = if (wantsPixel) parsedRadius.coerceAtMost(4) else parsedRadius

            val parsedBorder = if (asksForNoBorder(userBrief)) {
                0f
            } else {
                obj.optDouble("cardBorderWidthDp", if (wantsPixel) 2.0 else 1.0)
                    .toFloat()
                    .coerceIn(0f, 3.0f)
            }

            val iconStyleMode = runCatching {
                val rawStyle = obj.optString("iconStyleMode", "").trim().uppercase()
                if (rawStyle.isNotEmpty()) {
                    AiIconStyleMode.valueOf(rawStyle)
                } else if (obj.optBoolean("monochromeIcons", false)) {
                    AiIconStyleMode.MONOCHROME
                } else {
                    AiIconStyleMode.COLOR
                }
            }.getOrDefault(AiIconStyleMode.COLOR)

            val parsedShape = runCatching {
                IconShapeType.valueOf(obj.optString("iconShape", "SQUIRCLE").trim().uppercase())
            }.getOrDefault(IconShapeType.SQUIRCLE)
            val iconShape = if (wantsPixel && parsedShape == IconShapeType.CIRCLE) {
                IconShapeType.ROUNDED_SQUARE
            } else {
                parsedShape
            }

            return AiThemeBlueprint(
                id = "ai_${UUID.randomUUID().toString().take(8)}",
                themeName = obj.optString("themeName", "Tema wrbycker").trim().take(32).ifBlank { "Tema wrbycker" },
                basePreset = preset,
                backgroundHex = sanitizeHex(obj.optString("backgroundHex"), "#0B0E19"),
                surfaceHex = sanitizeHex(obj.optString("surfaceHex"), "#141827"),
                accentHex = sanitizeHex(obj.optString("accentHex"), "#7239FC"),
                secondaryAccentHex = sanitizeHex(obj.optString("secondaryAccentHex"), "#75EBCB"),
                fontFamily = fontFamily,
                backdropPattern = backdropPattern,
                cardCornerRadiusDp = cardRadius,
                cardBorderWidthDp = parsedBorder,
                iconStyleMode = iconStyleMode,
                iconShape = iconShape,
                createdAtEpochMs = System.currentTimeMillis()
            )
        }

        /** "sin bordes" means no outline; "sin bordes redondos" only talks about the corner shape. */
        private fun asksForNoBorder(userBrief: String): Boolean =
            Regex("\\bsin\\s+(?:los\\s+|ning[uú]n\\s+)?bordes?\\b(?!\\s+(?:muy\\s+)?(?:redond|curv|rect))", RegexOption.IGNORE_CASE)
                .containsMatchIn(userBrief)

        private fun sanitizeHex(raw: String?, fallback: String): String {
            val cleaned = raw?.trim()?.removePrefix("#").orEmpty()
            return if (cleaned.matches(Regex("^[0-9a-fA-F]{6}$"))) "#${cleaned.uppercase()}" else fallback
        }
    }
}
