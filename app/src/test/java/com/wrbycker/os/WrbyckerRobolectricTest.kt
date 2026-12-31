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
        assertEquals("Created by Jael", ctx.getString(R.string.brand_author))
        assertEquals("Buscar apps, cálculos o web", ctx.getString(R.string.search_placeholder))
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
              "fontFamily": "JETBRAINS_MONO",
              "backdropPattern": "MICRO_DOT",
              "cardCornerRadiusDp": 16,
              "cardBorderWidthDp": 1.5,
              "iconStyleMode": "MONOCHROME",
              "iconShape": "SQUIRCLE"
            }
            ```
        """.trimIndent()
        val blueprint = AiArtDirectorClient.parseThemeBlueprintJson(rawAi)
        assertEquals("Menta Arquitectónica", blueprint.themeName)
        assertEquals(ThemePresetId.LIQUID_STUDIO_HEX, blueprint.basePreset)
        assertEquals("#75EBCB", blueprint.accentHex)
        assertEquals(com.wrbycker.os.domain.model.AiFontChoice.JETBRAINS_MONO, blueprint.fontFamily)
        assertEquals(com.wrbycker.os.domain.model.AiIconStyleMode.MONOCHROME, blueprint.iconStyleMode)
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
    fun `media bridge operates without notification access and manifest declares zero notification listener`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        DefaultMediaNotificationsBridge.refreshPlaybackState(ctx)
        assertFalse(DefaultMediaNotificationsBridge.activeMedia.value.isPlaying)
        assertTrue(DefaultMediaNotificationsBridge.badgeCounts.value.isEmpty())

        val pkgInfo = ctx.packageManager.getPackageInfo(
            ctx.packageName,
            android.content.pm.PackageManager.GET_SERVICES or android.content.pm.PackageManager.GET_PERMISSIONS
        )
        val hasListenerService = pkgInfo.services.orEmpty().any {
            it.permission == android.Manifest.permission.BIND_NOTIFICATION_LISTENER_SERVICE
        }
        assertFalse("Manifest must not declare BIND_NOTIFICATION_LISTENER_SERVICE", hasListenerService)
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

    @Test
    fun `tanda1 desktop pages folders cross page moves stacks and configure intent work cleanly`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = com.wrbycker.os.domain.LauncherViewModel(app)

        // 1. Add a 3rd page and verify page count increases
        val initialPages = vm.uiState.value.config.desktopPages.size
        vm.addDesktopPage(navigateToNew = true)
        assertEquals(initialPages + 1, vm.uiState.value.config.desktopPages.size)

        // 2. Create a folder on page 0 and edit it
        vm.createOrUpdateFolder(
            request = com.wrbycker.os.domain.FolderEditorRequest(pageIndex = 0),
            name = "Productividad",
            packageNames = listOf("com.wrbycker.a", "com.wrbycker.b")
        )
        val createdFolder = vm.uiState.value.config.desktopPages.first().items
            .firstOrNull { it.kind == com.wrbycker.os.domain.model.DesktopItemKind.FOLDER && it.label == "Productividad" }
        assertNotNull("Folder should be created on desktop", createdFolder)
        assertEquals(2, createdFolder!!.folderPackages.size)

        // Move folder to page 2 (the newly added empty page)
        val lastIdx = vm.uiState.value.config.desktopPages.lastIndex
        vm.moveDesktopItemToPage(0, createdFolder.id, lastIdx)
        assertFalse(vm.uiState.value.config.desktopPages[0].items.any { it.id == createdFolder.id })
        assertTrue(vm.uiState.value.config.desktopPages[lastIdx].items.any { it.id == createdFolder.id })

        // Requesting to delete a non-empty page must ask for confirmation first
        vm.requestRemoveDesktopPage(lastIdx)
        assertEquals(lastIdx, vm.uiState.value.pendingDeletePageIndex)
        vm.confirmRemoveDesktopPage(lastIdx)
        assertEquals(initialPages, vm.uiState.value.config.desktopPages.size)
        assertEquals(null, vm.uiState.value.pendingDeletePageIndex)

        // 3. Create a widget stack, stack another widget onto it, cycle, and trim back
        vm.addWidgetStack(
            listOf(
                com.wrbycker.os.domain.model.NativeWidgetType.WEATHER_CARD,
                com.wrbycker.os.domain.model.NativeWidgetType.TELEMETRY_HUD
            ),
            pageIndex = 0
        )
        val stackPageIdx = vm.uiState.value.config.desktopPages.indexOfFirst { p ->
            p.items.any {
                it.kind == com.wrbycker.os.domain.model.DesktopItemKind.WIDGET_STACK &&
                    com.wrbycker.os.domain.model.NativeWidgetType.WEATHER_CARD in it.stackWidgets
            }
        }
        assertTrue("Widget stack should be added to a page", stackPageIdx >= 0)
        val stackItem = vm.uiState.value.config.desktopPages[stackPageIdx].items.first {
            it.kind == com.wrbycker.os.domain.model.DesktopItemKind.WIDGET_STACK &&
                com.wrbycker.os.domain.model.NativeWidgetType.WEATHER_CARD in it.stackWidgets
        }
        vm.addWidgetToStack(stackPageIdx, stackItem.id, com.wrbycker.os.domain.model.NativeWidgetType.CLOCK_MATRIX)
        val grownStack = vm.uiState.value.config.desktopPages[stackPageIdx].items.first { it.id == stackItem.id }
        assertEquals(3, grownStack.stackWidgets.size)

        vm.cycleWidgetStack(stackPageIdx, stackItem.id, step = 1)
        vm.removeWidgetFromStack(stackPageIdx, stackItem.id, 0)
        val trimmedStack = vm.uiState.value.config.desktopPages[stackPageIdx].items.first { it.id == stackItem.id }
        assertEquals(2, trimmedStack.stackWidgets.size)

        // 4. Verify AppWidgetHostBridge builds ACTION_APPWIDGET_CONFIGURE intent when configure != null
        val providerWithConfig = android.appwidget.AppWidgetProviderInfo().apply {
            configure = android.content.ComponentName("com.example.widget", "com.example.widget.ConfigActivity")
        }
        val cfgIntent = vm.appWidgetBridge.buildConfigureIntent(42, providerWithConfig)
        assertNotNull(cfgIntent)
        assertEquals(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_CONFIGURE, cfgIntent?.action)
        assertEquals(42, cfgIntent?.getIntExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, -1))
        assertEquals(null, vm.appWidgetBridge.buildConfigureIntent(42, android.appwidget.AppWidgetProviderInfo()))

        // 5. Verify Play-clean manifest (zero prohibited permissions/services)
        val pkgInfo = app.packageManager.getPackageInfo(
            app.packageName,
            android.content.pm.PackageManager.GET_SERVICES or android.content.pm.PackageManager.GET_PERMISSIONS
        )
        val requestedPerms = pkgInfo.requestedPermissions.orEmpty().toSet()
        assertFalse("Manifest must not request QUERY_ALL_PACKAGES", "android.permission.QUERY_ALL_PACKAGES" in requestedPerms)
        assertFalse("Manifest must not request READ_EXTERNAL_STORAGE", android.Manifest.permission.READ_EXTERNAL_STORAGE in requestedPerms)
        assertFalse("Manifest must not request READ_MEDIA_IMAGES", android.Manifest.permission.READ_MEDIA_IMAGES in requestedPerms)
        val services = pkgInfo.services.orEmpty()
        assertFalse(services.any { it.permission == android.Manifest.permission.BIND_NOTIFICATION_LISTENER_SERVICE })
        assertFalse(services.any { it.permission == android.Manifest.permission.BIND_ACCESSIBILITY_SERVICE })
    }

    @Test
    fun `tanda2 strict json payloads pixel silkscreen enforcement 5-item history revert and appfilter parser work`() {
        // 1. Gemini & OpenRouter payloads enforce strict JSON + a cap that leaves room for thinking
        val geminiPayload = AiArtDirectorClient.buildGeminiPayload(
            prompt = AiArtDirectorClient.buildCompactThemePrompt("pixel retro oscuro")
        )
        val genCfg = geminiPayload.getJSONObject("generationConfig")
        assertEquals("application/json", genCfg.getString("responseMimeType"))
        assertTrue(genCfg.getInt("maxOutputTokens") >= 8_192)

        val openRouterPayload = AiArtDirectorClient.buildOpenRouterPayload(
            modelId = "google/gemini-2.5-flash",
            prompt = AiArtDirectorClient.buildCompactThemePrompt("pixel retro oscuro")
        )
        assertEquals("json_object", openRouterPayload.getJSONObject("response_format").getString("type"))
        assertTrue(openRouterPayload.getInt("max_tokens") >= 8_192)

        // 2. Pixel prompt forces SILKSCREEN font, PIXEL_GRID backdrop, and straight corners (<= 4dp)
        val rawPixelJson = """
            {
              "themeName": "Pixel Neon",
              "basePreset": "WRBYCKER_AMOLED",
              "backgroundHex": "#080B12",
              "surfaceHex": "#101624",
              "accentHex": "#75EBCB",
              "secondaryAccentHex": "#9B75EF",
              "fontFamily": "PLUS_JAKARTA",
              "backdropPattern": "MICRO_DOT",
              "cardCornerRadiusDp": 22,
              "cardBorderWidthDp": 2.0,
              "iconStyleMode": "OUTLINE",
              "iconShape": "ROUNDED_SQUARE"
            }
        """.trimIndent()
        val pixelBp = AiArtDirectorClient.parseThemeBlueprintJson(rawPixelJson, userBrief = "Tema pixel retro")
        assertEquals(com.wrbycker.os.domain.model.AiFontChoice.SILKSCREEN, pixelBp.fontFamily)
        assertEquals(com.wrbycker.os.domain.model.CustomBackdropPattern.PIXEL_GRID, pixelBp.backdropPattern)
        assertTrue("Pixel theme corners must be straight (<= 4dp), was ${pixelBp.cardCornerRadiusDp}", pixelBp.cardCornerRadiusDp <= 4)
        assertEquals(com.wrbycker.os.domain.model.AiIconStyleMode.OUTLINE, pixelBp.iconStyleMode)

        // 3. Blueprint application updates real typography/pattern/card/icons and caps history at last 5 themes
        var config = com.wrbycker.os.domain.model.LauncherConfig()
        var previousSnapshot = config
        repeat(6) { idx ->
            previousSnapshot = config
            val bp = pixelBp.copy(
                id = "bp_$idx",
                themeName = "Tema IA $idx",
                cardCornerRadiusDp = if (idx == 5) 2 else 14
            )
            val (nextCfg, audit) = com.wrbycker.os.domain.LauncherViewModel.buildAppliedBlueprintState(
                current = config,
                blueprint = bp,
                wallpaperUri = null,
                recordInHistory = true
            )
            assertTrue("Contrast audit should keep readable contrast", audit.passed || audit.autoFixesApplied.isNotEmpty())
            config = nextCfg
        }
        assertEquals(5, config.aiThemeHistory.size)
        assertEquals("Tema IA 5", config.aiThemeHistory.first().themeName)
        assertEquals(com.wrbycker.os.domain.model.AiFontChoice.SILKSCREEN, config.customTheme.fontFamilyOverride)
        assertEquals(com.wrbycker.os.domain.model.CustomBackdropPattern.PIXEL_GRID, config.customTheme.backdropPatternOverride)
        val resolvedPalette = resolveThemePalette(config.activeThemeId, config.customTheme)
        assertEquals(2, resolvedPalette.cardCornerRadiusDp)
        assertTrue(config.iconStyle.outlineWhiteMode)
        assertEquals("Tema IA 4", previousSnapshot.aiThemeHistory.first().themeName)

        // Re-applying a history item without duplicating history
        val olderEntry = config.aiThemeHistory.last()
        val (reappliedCfg, _) = com.wrbycker.os.domain.LauncherViewModel.buildAppliedBlueprintState(
            current = config,
            blueprint = olderEntry,
            recordInHistory = false
        )
        assertEquals(5, reappliedCfg.aiThemeHistory.size)

        // 4. External Icon Pack appfilter.xml parser handles ADW/Nova/Teslacoil format
        val sampleAppFilter = """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <item component="ComponentInfo{com.whatsapp/com.whatsapp.Main}" drawable="ic_whatsapp" />
                <item component="ComponentInfo{org.mozilla.firefox/.App}" drawable="ic_firefox" />
            </resources>
        """.trimIndent()
        val parser = android.util.Xml.newPullParser()
        parser.setInput(java.io.StringReader(sampleAppFilter))
        val parsed = IconPipelineEngine.parseAppFilterXml(parser)
        assertEquals("ic_whatsapp", parsed["com.whatsapp/com.whatsapp.Main"])
        assertEquals("ic_whatsapp", parsed["com.whatsapp"])
        assertEquals("ic_firefox", parsed["org.mozilla.firefox/org.mozilla.firefox.App"])
        assertEquals("ic_firefox", parsed["org.mozilla.firefox"])
    }

    @Test
    fun `play store compliance verifies zero prohibited permissions, strict https, and metadata hygiene`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val appName = ctx.getString(R.string.app_name)
        assertTrue("Play Store app title must be <= 30 chars", appName.length <= 30)
        assertFalse("Play Store app title must not use promotional buzzwords", appName.contains("free", ignoreCase = true))

        val pkgInfo = ctx.packageManager.getPackageInfo(
            ctx.packageName,
            android.content.pm.PackageManager.GET_PERMISSIONS
        )
        val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()
        val prohibited = setOf(
            "android.permission.BIND_ACCESSIBILITY_SERVICE",
            "android.permission.REQUEST_INSTALL_PACKAGES",
            "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE",
            "android.permission.READ_CALL_LOG",
            "android.permission.WRITE_CALL_LOG",
            "android.permission.PROCESS_OUTGOING_CALLS",
            "android.permission.READ_SMS",
            "android.permission.SEND_SMS",
            "android.permission.WRITE_SMS",
            "android.permission.RECEIVE_SMS",
            "android.permission.RECEIVE_WAP_PUSH",
            "android.permission.RECEIVE_MMS",
            "android.permission.QUERY_ALL_PACKAGES",
            "android.permission.READ_EXTERNAL_STORAGE",
            "android.permission.WRITE_EXTERNAL_STORAGE",
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_VIDEO",
            "android.permission.MANAGE_EXTERNAL_STORAGE",
            "android.permission.SYSTEM_ALERT_WINDOW",
            "android.permission.ACCESS_BACKGROUND_LOCATION",
            "com.google.android.gms.permission.AD_ID"
        )
        prohibited.forEach { perm ->
            assertFalse("Manifest must not declare prohibited/broad permission: $perm", perm in requested)
        }

        val appFlags = ctx.applicationInfo.flags
        assertEquals(
            "Cleartext HTTP traffic must be disabled for Play Store security",
            0,
            appFlags and android.content.pm.ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC
        )
    }

    @Test
    fun `adaptive wallpaper luminance switches ink cleanly for light and dark bitmaps and viewModel cycles widget shapes`() {
        val whiteBmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
        }
        val darkBmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(10, 12, 18))
        }
        val lightInk = com.wrbycker.os.core.theme.WallpaperLuminanceAnalyzer.analyzeBitmap(whiteBmp)
        val darkInk = com.wrbycker.os.core.theme.WallpaperLuminanceAnalyzer.analyzeBitmap(darkBmp)

        assertTrue("White wallpaper must be classified as light backdrop", lightInk.isLightBackdrop)
        assertFalse("Dark wallpaper must be classified as dark backdrop", darkInk.isLightBackdrop)
        assertTrue("Light wallpaper luminance should exceed 0.85", lightInk.overallLuminance > 0.85f)
        assertTrue("Dark wallpaper luminance should stay below 0.15", darkInk.overallLuminance < 0.15f)
        assertTrue("Light backdrop header ink must be dark", lightInk.headerInk.red < 0.2f)
        assertTrue("Dark backdrop header ink must be light", darkInk.headerInk.red > 0.85f)

        whiteBmp.recycle()
        darkBmp.recycle()

        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = com.wrbycker.os.domain.LauncherViewModel(app)
        val firstWidget = vm.uiState.value.config.desktopPages.first().items
            .first { it.kind == com.wrbycker.os.domain.model.DesktopItemKind.NATIVE_WIDGET }
        assertEquals(com.wrbycker.os.domain.model.WidgetShapeType.ROUNDED, firstWidget.widgetShape)

        vm.cycleDesktopItemShape(0, firstWidget.id)
        val cycled = vm.uiState.value.config.desktopPages.first().items.first { it.id == firstWidget.id }
        assertEquals(com.wrbycker.os.domain.model.WidgetShapeType.SQUIRCLE, cycled.widgetShape)

        vm.setDesktopItemShape(0, firstWidget.id, com.wrbycker.os.domain.model.WidgetShapeType.SCALLOP)
        val scalloped = vm.uiState.value.config.desktopPages.first().items.first { it.id == firstWidget.id }
        assertEquals(com.wrbycker.os.domain.model.WidgetShapeType.SCALLOP, scalloped.widgetShape)
    }
}
