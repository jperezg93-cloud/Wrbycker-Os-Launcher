package com.wrbycker.os.ai

import com.wrbycker.os.domain.model.AiProvider
import com.wrbycker.os.domain.model.AiThemeBundle
import com.wrbycker.os.domain.model.IconShapeType
import com.wrbycker.os.domain.model.NativeWidgetType
import com.wrbycker.os.domain.model.ThemePresetId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class AiArtDirectorClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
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
            val prompt = "Responde únicamente con: CONEXION_OK"
            val text = when (provider) {
                AiProvider.GEMINI -> callGemini(modelId, cleanKey, prompt, null)
                AiProvider.OPENROUTER -> callOpenRouter(modelId, cleanKey, prompt)
            }
            if (text.isBlank()) error("Respuesta vacía del proveedor.")
            "Conexión verificada con ${provider.label} ($modelId)."
        }
    }

    suspend fun generateTotalTheme(
        provider: AiProvider,
        modelId: String,
        apiKey: String,
        userBrief: String,
        imageBase64Jpeg: String? = null
    ): Result<AiThemeBundle> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotBlank()) { "Configura tu API Key o usa el modo offline con Palette." }

            val systemDirective = """
Eres el Director de Arte de Temas Totales de wrbycker OS (filosofía: "No porque se haga igual, va a ser igual.").
Devuelve EXCLUSIVAMENTE un JSON válido sin bloques markdown ni texto extra con estas claves exactas:
{
  "themeName": "Nombre breve editorial",
  "basePreset": "PORCELAIN_GLASS | WRBYCKER_AMOLED | LIQUID_STUDIO_HEX | SPATIAL_CARBON | GLASS_PASTEL | DYNAMIC_WALLPAPER",
  "backgroundHex": "#RRGGBB",
  "surfaceHex": "#RRGGBB",
  "accentHex": "#RRGGBB",
  "secondaryAccentHex": "#RRGGBB",
  "iconShape": "SQUIRCLE | CIRCLE | HEXAGON | PILL",
  "monochromeIcons": true o false,
  "suggestedWidgets": ["AT_A_GLANCE", "NEURAL_CORE", "CLOCK_MATRIX"],
  "artDirectionNotes": "3 viñetas breves en español explicando contraste, geometría y ergonomía."
}
Garantiza contraste WCAG AA (>= 4.5:1) y evita clichés visuales.
Solicitud del usuario: $userBrief
            """.trimIndent()

            val rawResponse = when (provider) {
                AiProvider.GEMINI -> callGemini(modelId, cleanKey, systemDirective, imageBase64Jpeg)
                AiProvider.OPENROUTER -> callOpenRouter(modelId, cleanKey, systemDirective)
            }
            parseThemeBundleJson(rawResponse)
        }
    }

    private fun callGemini(
        modelId: String,
        apiKey: String,
        prompt: String,
        imageBase64Jpeg: String?
    ): String {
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
        val payload = JSONObject().put(
            "contents",
            JSONArray().put(JSONObject().put("parts", parts))
        )
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$apiKey"
        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                error("Gemini HTTP ${response.code}: ${extractErrorMessage(body)}")
            }
            val root = JSONObject(body)
            return root.getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .optString("text", "")
        }
    }

    private fun callOpenRouter(
        modelId: String,
        apiKey: String,
        prompt: String
    ): String {
        val payload = JSONObject()
            .put("model", modelId)
            .put(
                "messages",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", prompt)
                )
            )
        val request = Request.Builder()
            .url("https://openrouter.ai/api/v1/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .header("HTTP-Referer", "https://wrbycker.os")
            .header("X-Title", "wrbycker OS")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                error("OpenRouter HTTP ${response.code}: ${extractErrorMessage(body)}")
            }
            val root = JSONObject(body)
            return root.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .optString("content", "")
        }
    }

    private fun extractErrorMessage(body: String): String {
        return runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("").ifBlank { "Verifica tu API Key o modelo." }
    }

    companion object {
        fun parseThemeBundleJson(raw: String): AiThemeBundle {
            val start = raw.indexOf('{')
            val end = raw.lastIndexOf('}')
            val jsonSlice = if (start >= 0 && end > start) raw.substring(start, end + 1) else raw
            val obj = JSONObject(jsonSlice)

            val preset = runCatching {
                ThemePresetId.valueOf(obj.optString("basePreset", "WRBYCKER_AMOLED"))
            }.getOrDefault(ThemePresetId.WRBYCKER_AMOLED)

            val shape = runCatching {
                IconShapeType.valueOf(obj.optString("iconShape", "SQUIRCLE"))
            }.getOrDefault(IconShapeType.SQUIRCLE)

            val widgetsArr = obj.optJSONArray("suggestedWidgets")
            val widgets = mutableListOf<NativeWidgetType>()
            if (widgetsArr != null) {
                for (i in 0 until widgetsArr.length()) {
                    runCatching { NativeWidgetType.valueOf(widgetsArr.getString(i)) }
                        .getOrNull()?.let { widgets += it }
                }
            }
            if (widgets.isEmpty()) {
                widgets += listOf(
                    NativeWidgetType.AT_A_GLANCE,
                    NativeWidgetType.NEURAL_CORE,
                    NativeWidgetType.CLOCK_MATRIX
                )
            }

            return AiThemeBundle(
                themeName = obj.optString("themeName", "Tema Director wrbycker"),
                basePreset = preset,
                backgroundHex = sanitizeHex(obj.optString("backgroundHex"), "#0B0E19"),
                surfaceHex = sanitizeHex(obj.optString("surfaceHex"), "#141827"),
                accentHex = sanitizeHex(obj.optString("accentHex"), "#7239FC"),
                secondaryAccentHex = sanitizeHex(obj.optString("secondaryAccentHex"), "#75EBCB"),
                iconShape = shape,
                monochromeIcons = obj.optBoolean("monochromeIcons", false),
                suggestedWidgets = widgets,
                artDirectionNotes = obj.optString(
                    "artDirectionNotes",
                    "* **Dirección de arte aplicada:** Paleta calibrada y geometría lista para 120Hz."
                )
            )
        }

        private fun sanitizeHex(raw: String?, fallback: String): String {
            val cleaned = raw?.trim()?.removePrefix("#").orEmpty()
            return if (cleaned.matches(Regex("^[0-9a-fA-F]{6}$"))) "#${cleaned.uppercase()}" else fallback
        }
    }
}
