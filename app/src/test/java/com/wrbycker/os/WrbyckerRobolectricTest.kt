package com.wrbycker.os

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.security.keystore.KeyPermanentlyInvalidatedException
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.MainActivity
import com.example.R
import com.wrbycker.os.ai.AiArtDirectorClient
import com.wrbycker.os.ai.KeyReadResult
import com.wrbycker.os.ai.KeystoreSecretVault
import com.wrbycker.os.ai.VaultCryptoBackend
import com.wrbycker.os.core.theme.CuratedWrbyckerSwatches
import com.wrbycker.os.core.theme.basePaletteForPreset
import com.wrbycker.os.core.theme.resolveThemePalette
import com.wrbycker.os.core.theme.toHexString
import com.wrbycker.os.data.RssCacheStore
import com.wrbycker.os.data.WeatherCacheStore
import com.wrbycker.os.domain.ContrastAuditor
import com.wrbycker.os.domain.model.CustomThemeSpec
import com.wrbycker.os.domain.model.RssCachePayload
import com.wrbycker.os.domain.model.StatusBarContrastMode
import com.wrbycker.os.domain.model.ThemePresetId
import com.wrbycker.os.domain.model.WeatherCachePayload
import com.wrbycker.os.engine.DefaultMediaNotificationsBridge
import com.wrbycker.os.engine.IconPipelineEngine
import com.wrbycker.os.engine.OpenMeteoWeatherClient
import com.wrbycker.os.engine.RssFeedEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.crypto.AEADBadTagException
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class WrbyckerRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `brand string resources match unified lowercase wrbycker identity`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("wrbycker OS", ctx.getString(R.string.app_name))
        assertEquals("wrbycker", ctx.getString(R.string.brand_name))
        assertEquals("SOFTWARE · IA · CREATIVIDAD", ctx.getString(R.string.brand_descriptor))
        assertEquals("No porque se haga igual, va a ser igual.", ctx.getString(R.string.brand_philosophy))
        assertEquals("Created by Jael · wrbycker", ctx.getString(R.string.brand_author))
    }

    @Test
    fun `contrast auditor validates strict WCAG AA and zero red accents in official palettes`() {
        ThemePresetId.entries.forEach { preset ->
            val palette = basePaletteForPreset(preset)
            assertFalse(
                "Preset ${preset.name} must not use #E62E2D",
                palette.primaryAccent.toHexString().equals("#E62E2D", ignoreCase = true)
            )
            assertFalse(
                "Preset ${preset.name} secondary must not use #E62E2D",
                palette.secondaryAccent.toHexString().equals("#E62E2D", ignoreCase = true)
            )
            val (report, _) = ContrastAuditor.auditAndPolish(palette, CustomThemeSpec())
            assertTrue("Preset ${preset.name} must pass WCAG AA >= 4.5:1", report.passed)
        }

        CuratedWrbyckerSwatches.forEach { swatch ->
            assertFalse(swatch.accentHex.equals("#E62E2D", ignoreCase = true))
            assertFalse(swatch.secondaryHex.equals("#E62E2D", ignoreCase = true))
        }

        val dayPalette = basePaletteForPreset(ThemePresetId.PORCELAIN_GLASS)
        assertEquals(StatusBarContrastMode.DARK_ICONS, ContrastAuditor.recommendedStatusBarMode(dayPalette.background))

        val nightPalette = basePaletteForPreset(ThemePresetId.WRBYCKER_AMOLED)
        assertEquals(StatusBarContrastMode.LIGHT_ICONS, ContrastAuditor.recommendedStatusBarMode(nightPalette.background))

        val brokenSpec = CustomThemeSpec(backgroundHex = "#0B0E19", textPrimaryHex = "#1A1E2B")
        val brokenPalette = resolveThemePalette(ThemePresetId.WRBYCKER_AMOLED, brokenSpec)
        val (fixedReport, fixedSpec) = ContrastAuditor.auditAndPolish(brokenPalette, brokenSpec)
        assertFalse(fixedReport.passed)
        assertTrue(fixedReport.autoFixesApplied.isNotEmpty())
        assertEquals("#FDFDFD", fixedSpec.textPrimaryHex)
    }

    @Test
    fun `monochrome icon pipeline preserves silhouette and removes glaring white borders on AMOLED`() {
        val legacy = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
        for (y in 0 until 48) {
            for (x in 0 until 48) {
                val isCenterGlyph = x in 14..34 && y in 14..34
                legacy.setPixel(
                    x,
                    y,
                    if (isCenterGlyph) Color.rgb(42, 20, 140) else Color.rgb(252, 252, 252)
                )
            }
        }
        val mono = IconPipelineEngine.applyHighContrastMonochrome(legacy, onDarkSurface = true)
        val distinctTones = mutableSetOf<Int>()
        for (y in 0 until 48) {
            for (x in 0 until 48) {
                val px = mono.getPixel(x, y)
                val r = Color.red(px)
                val g = Color.green(px)
                val b = Color.blue(px)
                assertEquals(r, g)
                assertEquals(g, b)
                distinctTones += r
            }
        }
        assertTrue("Monochrome icon must preserve internal silhouette contrast", distinctTones.size >= 2)
        val cornerTone = Color.red(mono.getPixel(1, 1))
        val centerTone = Color.red(mono.getPixel(24, 24))
        assertTrue("Outer white backdrop must become dark on AMOLED ($cornerTone)", cornerTone < 70)
        assertTrue("Inner glyph must remain bright on AMOLED ($centerTone)", centerTone > 200)
    }

    @Test
    fun `rss open meteo and ai art director parsers decode android json and xml`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0"><channel>
              <item><title>Titular Uno</title><link>https://example.com/1</link><pubDate>Thu, 17 Dec 2026</pubDate></item>
              <item><title>Titular Dos</title><link>https://example.com/2</link></item>
              <item><title>Titular Tres</title><link>https://example.com/3</link></item>
            </channel></rss>
        """.trimIndent()
        val items = RssFeedEngine.parseRssXml(xml, sourceFallback = "BBC Mundo", maxItems = 5)
        assertEquals(3, items.size)
        assertEquals("Titular Uno", items[0].title)

        val weatherJson = """{"current":{"temperature_2m":23.6,"weather_code":2}}"""
        val weather = OpenMeteoWeatherClient.parseOpenMeteoForecast(weatherJson, "Guadalajara")
        assertNotNull(weather)
        assertEquals("Guadalajara", weather?.city)
        assertEquals(24, weather?.tempCelsius)
        assertEquals("Parcialmente nublado", weather?.condition)

        val rawAi = """
            ```json
            {
              "themeName": "Menta Arquitectónica",
              "basePreset": "LIQUID_STUDIO_HEX",
              "backgroundHex": "#0C152B",
              "surfaceHex": "#162344",
              "accentHex": "#75EBCB",
              "secondaryAccentHex": "#9B75EF",
              "iconShape": "HEXAGON",
              "monochromeIcons": true,
              "suggestedWidgets": ["AT_A_GLANCE", "CLOCK_MATRIX"],
              "artDirectionNotes": "* **Contraste:** Alto sobre azul noche."
            }
            ```
        """.trimIndent()
        val bundle = AiArtDirectorClient.parseThemeBundleJson(rawAi)
        assertEquals("Menta Arquitectónica", bundle.themeName)
        assertEquals(ThemePresetId.LIQUID_STUDIO_HEX, bundle.basePreset)
        assertEquals("#75EBCB", bundle.accentHex)
        assertTrue(bundle.monochromeIcons)
    }

    @Test
    fun `launcher starts on desktop page 1 and opens hybrid drawer and deep focus`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("desktop_canvas_page_0").assertIsDisplayed()
        composeRule.onNodeWithTag("thumb_search_bar").assertIsDisplayed()

        // Toggle Deep Focus -> contextual Wrbycker Pill appears
        composeRule.onNodeWithTag("deep_focus_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wrbycker_contextual_pill").assertIsDisplayed()

        // Open Hybrid App Drawer and toggle A-Z view
        composeRule.onNodeWithTag("open_drawer_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hybrid_app_drawer").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_mode_az").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_alphabet_rail").assertIsDisplayed()
    }

    @Test
    fun `amoled white plate removal strips glaring camera disc while preserving camera silhouette and all-white glyphs`() {
        // Simulate stock legacy Camera icon: transparent corners, white circular disc (r=28), dark charcoal camera body (r=12) with white inner lens highlight (r=3)
        val size = 64
        val cx = size / 2f
        val cy = size / 2f
        val cameraBmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dist = hypot((x - cx).toDouble(), (y - cy).toDouble())
                val color = when {
                    dist <= 3.0 -> Color.rgb(245, 245, 245) // Enclosed interior lens glint
                    dist <= 12.0 -> Color.rgb(40, 44, 52)   // Dark camera body
                    dist <= 28.0 -> Color.rgb(250, 250, 250) // Glaring white circular disc
                    else -> Color.TRANSPARENT
                }
                cameraBmp.setPixel(x, y, color)
            }
        }

        val cleaned = IconPipelineEngine.stripGlaringWhitePlateForAmoled(cameraBmp)
        // Outer white disc corner must be stripped to transparent (while compact camera body auto-centers cleanly)
        assertEquals(0, Color.alpha(cleaned.getPixel(4, 4)))
        assertEquals(0, Color.alpha(cleaned.getPixel(60, 60)))
        // Dark camera body must remain opaque and lifted for AMOLED readability
        val bodyPx = cleaned.getPixel(32, 20)
        assertEquals(255, Color.alpha(bodyPx))
        assertTrue("Dark camera glyph should be lifted for AMOLED visibility (${Color.red(bodyPx)})", Color.red(bodyPx) >= 120)
        // Enclosed interior lens glint must remain intact
        assertEquals(255, Color.alpha(cleaned.getPixel(32, 32)))

        // Safety check: an all-white glyph on transparent background must NOT be erased
        val allWhiteGlyph = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        for (y in 18..46) {
            for (x in 18..46) {
                allWhiteGlyph.setPixel(x, y, Color.WHITE)
            }
        }
        val preserved = IconPipelineEngine.stripGlaringWhitePlateForAmoled(allWhiteGlyph)
        assertEquals(255, Color.alpha(preserved.getPixel(32, 32)))
    }

    @Test
    fun `keystore secret vault recovers cleanly from KeyPermanentlyInvalidatedException and AEADBadTagException`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        var encryptFailuresRemaining = 1
        var decryptException: Exception? = null
        var deleteKeyCalls = 0

        val fakeBackend = object : VaultCryptoBackend {
            override fun encrypt(plainBytes: ByteArray): Pair<ByteArray, ByteArray> {
                if (encryptFailuresRemaining > 0) {
                    encryptFailuresRemaining--
                    throw KeyPermanentlyInvalidatedException("Biometric enrollment changed")
                }
                return ByteArray(12) { 7 } to plainBytes.reversedArray()
            }

            override fun decrypt(iv: ByteArray, ciphertext: ByteArray): ByteArray {
                decryptException?.let { throw it }
                return ciphertext.reversedArray()
            }

            override fun deleteKey() {
                deleteKeyCalls++
            }
        }

        val vault = KeystoreSecretVault(ctx, fakeBackend)
        vault.clearApiKey()

        // Save retries automatically once after KeyPermanentlyInvalidatedException
        assertTrue(vault.saveApiKey("AIzaSyWrbyckerPhase3TestKey"))
        assertEquals(1, deleteKeyCalls)
        assertEquals(KeyReadResult.Present("AIzaSyWrbyckerPhase3TestKey"), vault.readApiKeySafe())

        // Read recovers cleanly on AEADBadTagException without crashing, clearing stale blob & key
        decryptException = AEADBadTagException("Tag mismatch")
        val badTagResult = vault.readApiKeySafe()
        assertTrue(badTagResult is KeyReadResult.Invalidated)
        assertFalse(vault.hasApiKey())
        assertEquals(2, deleteKeyCalls)

        // Save again, then trigger KeyPermanentlyInvalidatedException on read
        decryptException = null
        assertTrue(vault.saveApiKey("AIzaSySecondKey123456"))
        decryptException = KeyPermanentlyInvalidatedException("Lock screen reset")
        val invalidatedResult = vault.readApiKeySafe()
        assertTrue(invalidatedResult is KeyReadResult.Invalidated)
        assertFalse(vault.hasApiKey())
        assertEquals(3, deleteKeyCalls)
    }

    @Test
    fun `weather and rss engines respect 30 minute cache ttl and fall back to stale cache offline`() = runBlocking {
        var nowMs = 1_000_000L
        var weatherNetworkCalls = 0
        var weatherOnline = true

        val weatherCache = object : WeatherCacheStore {
            var payload: WeatherCachePayload? = null
            override suspend fun loadWeatherCache(): WeatherCachePayload? = payload
            override suspend fun saveWeatherCache(payload: WeatherCachePayload) {
                this.payload = payload
            }
        }

        val weatherClient = OpenMeteoWeatherClient(
            cacheStore = weatherCache,
            clockMs = { nowMs },
            fetcher = { url ->
                weatherNetworkCalls++
                if (!weatherOnline) return@OpenMeteoWeatherClient null
                if (url.contains("geocoding-api")) {
                    """{"results":[{"name":"Monterrey","latitude":25.68,"longitude":-100.31}]}"""
                } else {
                    """{"current":{"temperature_2m":27.4,"weather_code":0}}"""
                }
            }
        )

        val liveWeather = weatherClient.fetchForCity("Monterrey")
        assertNotNull(liveWeather)
        assertEquals(27, liveWeather?.tempCelsius)
        assertEquals("Despejado", liveWeather?.condition)
        assertEquals(2, weatherNetworkCalls)

        // Within 30-min TTL: returns cached forecast with zero network calls
        nowMs += 10L * 60L * 1000L
        val cachedWeather = weatherClient.fetchForCity("Monterrey")
        assertEquals(27, cachedWeather?.tempCelsius)
        assertEquals(2, weatherNetworkCalls)

        // After TTL expires while offline: falls back cleanly to stale cached forecast
        nowMs += 40L * 60L * 1000L
        weatherOnline = false
        val offlineFallbackWeather = weatherClient.fetchForCity("Monterrey")
        assertEquals("Monterrey", offlineFallbackWeather?.city)
        assertEquals(27, offlineFallbackWeather?.tempCelsius)

        // RSS offline cache + TTL verification
        var rssNetworkCalls = 0
        var rssOnline = true
        val rssCache = object : RssCacheStore {
            var payload: RssCachePayload? = null
            override suspend fun loadRssCache(): RssCachePayload? = payload
            override suspend fun saveRssCache(payload: RssCachePayload) {
                this.payload = payload
            }
        }
        val rssEngine = RssFeedEngine(
            store = rssCache,
            clockMs = { nowMs },
            fetcher = {
                rssNetworkCalls++
                if (!rssOnline) return@RssFeedEngine null
                """
                    <rss version="2.0"><channel>
                      <item><title>Titular Cacheable</title><link>https://example.com/rss1</link></item>
                    </channel></rss>
                """.trimIndent()
            }
        )

        val liveRss = rssEngine.loadHeadlines()
        assertEquals(1, liveRss.size)
        assertEquals("Titular Cacheable", liveRss.first().title)
        val callsAfterFirstFetch = rssNetworkCalls

        // Within 30-min TTL: zero network calls
        nowMs += 5L * 60L * 1000L
        assertEquals(1, rssEngine.loadHeadlines().size)
        assertEquals(callsAfterFirstFetch, rssNetworkCalls)

        // After TTL expires while offline: preserves stale cached headlines
        nowMs += 45L * 60L * 1000L
        rssOnline = false
        val offlineRss = rssEngine.loadHeadlines()
        assertEquals(1, offlineRss.size)
        assertEquals("Titular Cacheable", offlineRss.first().title)
    }

    @Test
    fun `media notifications bridge degrades cleanly without listener permission`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        DefaultMediaNotificationsBridge.refreshAccessState(ctx)
        assertFalse(DefaultMediaNotificationsBridge.isListenerGranted.value)
        assertFalse(DefaultMediaNotificationsBridge.activeMedia.value.hasSession)
        assertTrue(DefaultMediaNotificationsBridge.badgeCounts.value.isEmpty())
        assertFalse(DefaultMediaNotificationsBridge.playPause())
        assertFalse(DefaultMediaNotificationsBridge.skipNext())
        assertFalse(DefaultMediaNotificationsBridge.skipPrevious())
    }

    @Test
    fun `amoled white plate removal strips full-bleed white square behind compact blue camera lens`() {
        // Simulate stock AOSP adaptive Camera icon: full-bleed 96x96 light-silver/white square
        // with subtle silver outer rim and compact 8%-area blue circular lens in center.
        val size = 96
        val cx = size / 2f
        val cy = size / 2f
        val adaptiveCamera = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dist = hypot((x - cx).toDouble(), (y - cy).toDouble())
                val isRim = x < 2 || y < 2 || x >= size - 2 || y >= size - 2
                val color = when {
                    dist <= 13.0 -> Color.rgb(33, 150, 243)   // Vivid blue camera lens (~5.7% area)
                    dist <= 16.0 -> Color.rgb(55, 71, 79)     // Dark metallic lens ring
                    isRim -> Color.rgb(186, 188, 192)         // Subtle silver outer bezel
                    else -> Color.rgb(242, 243, 245)          // Glaring white/off-white square plate
                }
                adaptiveCamera.setPixel(x, y, color)
            }
        }

        val cleaned = IconPipelineEngine.stripGlaringWhitePlateForAmoled(adaptiveCamera)
        // Outer white/silver square corners and rim must be 100% transparent
        assertEquals(0, Color.alpha(cleaned.getPixel(4, 4)))
        assertEquals(0, Color.alpha(cleaned.getPixel(48, 8)))
        // Center blue lens must remain vivid and opaque
        val centerPx = cleaned.getPixel(48, 48)
        assertEquals(255, Color.alpha(centerPx))
        assertTrue(
            "Blue camera lens must stay vivid blue after stripping white square (b=${Color.blue(centerPx)}, r=${Color.red(centerPx)})",
            Color.blue(centerPx) > Color.red(centerPx) + 80
        )

        // Verify OutlinedButton Porcelain (#FDFDFD) and Mint (#75EBCB) contrast on AMOLED card (#0F1322) >= 4.5:1
        val amoledCard = Color.parseColor("#0F1322")
        val porcelainContrast = androidx.core.graphics.ColorUtils.calculateContrast(Color.parseColor("#FDFDFD"), amoledCard)
        val mintContrast = androidx.core.graphics.ColorUtils.calculateContrast(Color.parseColor("#75EBCB"), amoledCard)
        assertTrue("Porcelain on AMOLED card must be >= 4.5:1 (was $porcelainContrast)", porcelainContrast >= 4.5)
        assertTrue("Mint on AMOLED card must be >= 4.5:1 (was $mintContrast)", mintContrast >= 4.5)
    }
}
