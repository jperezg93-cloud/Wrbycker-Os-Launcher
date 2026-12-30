package com.wrbycker.os

import com.wrbycker.os.ai.AiArtDirectorClient
import com.wrbycker.os.core.theme.resolveThemePalette
import com.wrbycker.os.data.JsonBackupCodec
import com.wrbycker.os.domain.LauncherViewModel
import com.wrbycker.os.domain.model.AiProvider
import com.wrbycker.os.domain.model.AiProviderConfig
import com.wrbycker.os.domain.model.LauncherConfig
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GeminiThinkingResponseTest {

    private var lastRequest: Request? = null

    /** Real client and payloads; only the network answer is canned. */
    private fun clientAnswering(body: String) = AiArtDirectorClient(
        OkHttpClient.Builder().addInterceptor { chain ->
            lastRequest = chain.request()
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
    )

    private fun sentGenerationConfig(): JSONObject {
        val buffer = Buffer().also { lastRequest!!.body!!.writeTo(it) }
        return JSONObject(buffer.readUtf8()).getJSONObject("generationConfig")
    }

    private val thinkingAteTheAnswer = """
        {"candidates":[{"content":{"role":"model"},"finishReason":"MAX_TOKENS"}],
         "usageMetadata":{"promptTokenCount":12,"thoughtsTokenCount":29,"totalTokenCount":41}}
    """

    @Test
    fun `ping uses low thinking and accepts an answer that comes after a thought part`() = runBlocking {
        val client = clientAnswering(
            """{"candidates":[{"content":{"parts":[
                {"text":"Voy a pensar","thought":true},{"text":"{\"status\":"},{"text":"\"OK\"}"}
            ]},"finishReason":"STOP"}]}"""
        )
        val result = client.testConnection(AiProvider.GEMINI, "gemini-4-hydrogen", "clave")
        assertTrue(result.exceptionOrNull()?.message, result.isSuccess)
        val config = sentGenerationConfig()
        assertEquals("low", config.getJSONObject("thinkingConfig").getString("thinkingLevel"))
        assertTrue(config.getInt("maxOutputTokens") >= 1_024)
        assertFalse(config.has("temperature"))
    }

    @Test
    fun `theme generator uses medium thinking and ignores thoughts that contain braces`() = runBlocking {
        val client = clientAnswering(
            """{"candidates":[{"content":{"parts":[
                {"text":"Probar {fondo} oscuro","thought":true},
                {"text":"{\"themeName\":\"Menta\",\"accentHex\":\"#75EBCB\"}"}
            ]},"finishReason":"STOP"}]}"""
        )
        val theme = client.generateTotalTheme(AiProvider.GEMINI, "gemini-4-hydrogen", "clave", "menta").getOrThrow()
        assertEquals("Menta", theme.themeName)
        assertEquals("#75EBCB", theme.accentHex)
        assertEquals("medium", sentGenerationConfig().getJSONObject("thinkingConfig").getString("thinkingLevel"))
    }

    @Test
    fun `an answer without text reports finishReason and token usage in ping and generator`() = runBlocking {
        val client = clientAnswering(thinkingAteTheAnswer)
        val errors = listOf(
            client.testConnection(AiProvider.GEMINI, "gemini-4-hydrogen", "clave").exceptionOrNull(),
            client.generateTotalTheme(AiProvider.GEMINI, "gemini-4-hydrogen", "clave", "menta").exceptionOrNull()
        )
        errors.forEach { error ->
            val message = error?.message.orEmpty()
            assertTrue(message, "finishReason=MAX_TOKENS" in message)
            assertTrue(message, "pensamiento 29" in message)
        }
    }

    @Test
    fun `blocked prompts empty bodies and broken themes give readable errors`() {
        fun messageOf(block: () -> Unit) = runCatching(block).exceptionOrNull()?.message.orEmpty()
        assertTrue("SAFETY" in messageOf {
            AiArtDirectorClient.extractGeminiText("""{"promptFeedback":{"blockReason":"SAFETY"}}""")
        })
        assertEquals("Gemini respondió sin contenido.", messageOf { AiArtDirectorClient.extractGeminiText("") })
        listOf("", "sin json", "{\"themeName\": }").forEach { raw ->
            val message = messageOf { AiArtDirectorClient.parseThemeBlueprintJson(raw) }
            assertTrue(message, message.startsWith("El modelo"))
        }
        assertTrue("finish_reason=length" in messageOf {
            AiArtDirectorClient.extractOpenRouterText("""{"choices":[{"message":{"content":null},"finish_reason":"length"}]}""")
        })
    }

    @Test
    fun `thinking level is only sent to models that know it`() {
        AiProvider.GEMINI.quickModels.forEach { assertTrue(it, AiArtDirectorClient.supportsThinkingLevel(it)) }
        assertFalse(AiArtDirectorClient.supportsThinkingLevel("gemini-2.5-pro"))
        assertFalse(AiArtDirectorClient.supportsThinkingLevel("gemini-flash-latest"))
    }

    @Test
    fun `saved configs on the retired default move to the new one and custom models stay`() {
        val codec = JsonBackupCodec()
        fun reload(model: String): String? {
            val saved = LauncherConfig(aiConfig = AiProviderConfig(AiProvider.GEMINI, model))
            assertEquals(
                codec.decodeConfig(codec.encodeConfig(saved))?.aiConfig,
                codec.importBackupJson(codec.exportBackupJson(saved)).getOrThrow().config.aiConfig
            )
            return codec.decodeConfig(codec.encodeConfig(saved))?.aiConfig?.modelId
        }
        assertEquals("gemini-4-hydrogen", reload("gemini-2.5-flash"))
        assertEquals("gemini-3.8-flash", reload("gemini-3.8-flash"))
    }

    @Test
    fun `a brief without borders gives a borderless theme all the way to the palette`() {
        val json = """{"themeName":"Amoled Dorado","backgroundHex":"#000000","surfaceHex":"#121212","accentHex":"#FFD600","cardBorderWidthDp":0.5}"""
        fun borderFor(brief: String) =
            AiArtDirectorClient.parseThemeBlueprintJson(json, userBrief = brief).cardBorderWidthDp

        assertEquals(0f, borderFor("Tema Amoled #000000 con acento dorado y sin bordes"), 0f)
        assertEquals(0.5f, borderFor("Tema Amoled con acento fucsia y bordes redondos"), 0f)
        assertEquals(0.5f, borderFor("Tema oscuro sin bordes redondos"), 0f)

        val blueprint = AiArtDirectorClient.parseThemeBlueprintJson(json, userBrief = "dorado sin bordes")
        val (config, _) = LauncherViewModel.buildAppliedBlueprintState(LauncherConfig(), blueprint)
        val reloaded = JsonBackupCodec().decodeConfig(JsonBackupCodec().encodeConfig(config))!!
        assertEquals(0f, resolveThemePalette(config.activeThemeId, config.customTheme).cardBorderWidthDp, 0f)
        assertEquals(0f, resolveThemePalette(reloaded.activeThemeId, reloaded.customTheme).cardBorderWidthDp, 0f)
    }
}
