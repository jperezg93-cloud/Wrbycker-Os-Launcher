package com.wrbycker.os.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.LruCache
import android.util.Xml
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.wrbycker.os.domain.model.IconOverride
import com.wrbycker.os.domain.model.IconStyleConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.File
import kotlin.math.max
import kotlin.math.min

class IconPipelineEngine(private val context: Context) {

    private val cache = LruCache<String, ImageBitmap>(180)
    private val packMapCache = mutableMapOf<String, Map<String, String>>()

    fun clearCache() {
        cache.evictAll()
    }

    /** Memory-cache lookup only: safe to call during composition. */
    fun peekAppIcon(packageName: String, style: IconStyleConfig, onDarkSurface: Boolean): ImageBitmap? =
        cache.get(cacheKeyFor(packageName, style, onDarkSurface))

    private fun cacheKeyFor(packageName: String, style: IconStyleConfig, onDarkSurface: Boolean): String {
        val override = style.overrides[packageName]
        return buildString {
            append(packageName)
            append("|mono=").append(style.monochromeMode)
            append("|out=").append(style.outlineWhiteMode)
            append("|dark=").append(onDarkSurface)
            append("|pack=").append(style.iconPackPackage.orEmpty())
            append("|photo=").append(override?.customPhotoUri.orEmpty())
            append("|scale=").append((override?.innerScale ?: style.iconScale).toString())
        }
    }

    suspend fun loadAppIcon(
        packageName: String,
        style: IconStyleConfig,
        onDarkSurface: Boolean
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        val override = style.overrides[packageName]
        val cacheKey = cacheKeyFor(packageName, style, onDarkSurface)
        cache.get(cacheKey)?.let { return@withContext it }

        val rawBitmap = loadRawBitmap(
            packageName = packageName,
            iconPackPackage = style.iconPackPackage,
            override = override,
            onDarkSurface = onDarkSurface,
            monochromeOrOutline = style.monochromeMode || style.outlineWhiteMode
        ) ?: return@withContext null
        val isCustomPhoto = !override?.customPhotoUri.isNullOrBlank()
        val processed = when {
            style.outlineWhiteMode -> applyOutlineWhiteFilter(rawBitmap)
            style.monochromeMode -> applyHighContrastMonochrome(rawBitmap, onDarkSurface = onDarkSurface)
            onDarkSurface && !isCustomPhoto -> stripGlaringWhitePlateForAmoled(rawBitmap)
            else -> rawBitmap
        }
        val imageBitmap = processed.asImageBitmap()
        imageBitmap.prepareToDraw()
        cache.put(cacheKey, imageBitmap)
        imageBitmap
    }

    private fun loadRawBitmap(
        packageName: String,
        iconPackPackage: String?,
        override: IconOverride?,
        onDarkSurface: Boolean,
        monochromeOrOutline: Boolean
    ): Bitmap? {
        val customPhotoUri = override?.customPhotoUri
        if (!customPhotoUri.isNullOrBlank()) {
            val photoBmp = runCatching {
                val parsed = Uri.parse(customPhotoUri)
                when {
                    parsed.scheme == "file" && !parsed.path.isNullOrBlank() ->
                        BitmapFactory.decodeFile(parsed.path)
                    customPhotoUri.startsWith("/") ->
                        BitmapFactory.decodeFile(customPhotoUri)
                    else ->
                        context.contentResolver.openInputStream(parsed)?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                }
            }.getOrNull()
            if (photoBmp != null) {
                return Bitmap.createScaledBitmap(photoBmp, 144, 144, true)
            }
        }

        if (!iconPackPackage.isNullOrBlank()) {
            val packDrawable = loadFromIconPack(iconPackPackage, packageName)
            if (packDrawable != null) {
                return drawableToBitmap(packDrawable, 144, onDarkSurface, monochromeOrOutline)
            }
        }

        val pm = context.packageManager
        val drawable = runCatching { pm.getApplicationIcon(packageName) }.getOrNull() ?: return null
        return drawableToBitmap(drawable, 144, onDarkSurface, monochromeOrOutline)
    }

    private fun loadFromIconPack(packPackage: String, targetPackage: String): Drawable? {
        return runCatching {
            val packRes = context.packageManager.getResourcesForApplication(packPackage)
            // Many icons load in parallel on IO: parse each pack once and never mutate the map concurrently
            val mapping = synchronized(packMapCache) {
                packMapCache.getOrPut(packPackage) { parseIconPackAppFilter(packRes, packPackage) }
            }
            val launchComponent = runCatching {
                context.packageManager.getLaunchIntentForPackage(targetPackage)?.component
            }.getOrNull()
            val fullKey = launchComponent?.let { "${it.packageName}/${it.className}" }
            val drawableName = (fullKey?.let { mapping[it] } ?: mapping[targetPackage]) ?: return null
            val resId = packRes.getIdentifier(drawableName, "drawable", packPackage)
                .takeIf { it != 0 }
                ?: packRes.getIdentifier(drawableName, "mipmap", packPackage)
            if (resId != 0) packRes.getDrawable(resId, null) else null
        }.getOrNull()
    }

    private fun parseIconPackAppFilter(
        resources: android.content.res.Resources,
        packPackage: String
    ): Map<String, String> {
        val xmlId = resources.getIdentifier("appfilter", "xml", packPackage)
        if (xmlId != 0) {
            val parsed = runCatching { parseAppFilterXml(resources.getXml(xmlId)) }.getOrDefault(emptyMap())
            if (parsed.isNotEmpty()) return parsed
        }
        val fromAssets = runCatching {
            resources.assets.open("appfilter.xml").use { input ->
                val parser = Xml.newPullParser()
                parser.setInput(input, "UTF-8")
                parseAppFilterXml(parser)
            }
        }.getOrDefault(emptyMap())
        if (fromAssets.isNotEmpty()) return fromAssets

        val rawId = resources.getIdentifier("appfilter", "raw", packPackage)
        if (rawId != 0) {
            val fromRaw = runCatching {
                resources.openRawResource(rawId).use { input ->
                    val parser = Xml.newPullParser()
                    parser.setInput(input, "UTF-8")
                    parseAppFilterXml(parser)
                }
            }.getOrDefault(emptyMap())
            if (fromRaw.isNotEmpty()) return fromRaw
        }
        return emptyMap()
    }

    companion object {
        fun parseAppFilterXml(parser: XmlPullParser): Map<String, String> {
            val map = linkedMapOf<String, String>()
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == "item") {
                    val comp = parser.getAttributeValue(null, "component").orEmpty()
                    val drawable = parser.getAttributeValue(null, "drawable").orEmpty().trim()
                    if (drawable.isNotBlank() && comp.contains("ComponentInfo{")) {
                        val inner = comp.substringAfter("ComponentInfo{").substringBefore("}")
                        val pkg = inner.substringBefore("/").trim()
                        val act = inner.substringAfter("/", "").trim()
                        if (pkg.isNotBlank()) {
                            if (act.isNotBlank()) {
                                val normalizedAct = if (act.startsWith(".")) "$pkg$act" else act
                                map["$pkg/$normalizedAct"] = drawable
                                map["$pkg/$act"] = drawable
                            }
                            if (!map.containsKey(pkg)) {
                                map[pkg] = drawable
                            }
                        }
                    }
                }
                event = parser.next()
            }
            return map
        }
        fun drawableToBitmap(
            drawable: Drawable,
            sizePx: Int = 144,
            onDarkSurface: Boolean = false,
            monochromeOrOutline: Boolean = false
        ): Bitmap {
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            if (drawable is AdaptiveIconDrawable) {
                val fg = drawable.foreground
                val bg = drawable.background
                val hasGlaringWhiteBg = onDarkSurface && bg != null && isBrightDrawable(bg)
                if (fg != null && (hasGlaringWhiteBg || (onDarkSurface && monochromeOrOutline))) {
                    // Render clean foreground glyph without glaring white adaptive backing on AMOLED
                    val inset = -(sizePx * 0.22f).toInt()
                    fg.setBounds(inset, inset, sizePx - inset, sizePx - inset)
                    fg.draw(canvas)
                    if (!monochromeOrOutline && isPredominantlyDarkGlyph(bitmap)) {
                        return liftDarkGlyphForAmoled(bitmap)
                    }
                    return bitmap
                }
                drawable.setBounds(0, 0, sizePx, sizePx)
                drawable.draw(canvas)
            } else {
                drawable.setBounds(0, 0, sizePx, sizePx)
                drawable.draw(canvas)
            }
            return bitmap
        }

        /**
         * Strips glaring circular or square white/light-silver backing plates baked into legacy
         * or adaptive foreground icons (such as stock Android Camera icons with a white/silver
         * square behind a blue lens) when rendering on dark AMOLED surfaces.
         * Uses outer-edge/transparent-edge BFS flood-fill so enclosed interior white highlights
         * stay intact, aborts safely if the icon itself is an all-white monochrome glyph, and
         * neatly recenters compact inner glyphs (like camera lenses) after plate removal.
         */
        fun stripGlaringWhitePlateForAmoled(source: Bitmap): Bitmap {
            val w = source.width
            val h = source.height
            if (w <= 0 || h <= 0) return source

            val total = w * h
            val pixels = IntArray(total)
            source.getPixels(pixels, 0, w, 0, 0, w, h)

            var totalOpaque = 0
            for (i in 0 until total) {
                if (Color.alpha(pixels[i]) > 40) totalOpaque++
            }
            if (totalOpaque == 0) return source

            fun pixelLum(px: Int): Float =
                0.299f * Color.red(px) + 0.587f * Color.green(px) + 0.114f * Color.blue(px)

            fun pixelChroma(px: Int): Int {
                val r = Color.red(px)
                val g = Color.green(px)
                val b = Color.blue(px)
                return max(r, max(g, b)) - min(r, min(g, b))
            }

            fun isNearWhitePlate(px: Int): Boolean {
                val a = Color.alpha(px)
                if (a <= 90) return false
                return pixelLum(px) >= 176f && pixelChroma(px) <= 36
            }

            fun isOuterBezelOrWhiteSeed(px: Int): Boolean {
                val a = Color.alpha(px)
                if (a <= 90) return false
                return pixelLum(px) >= 145f && pixelChroma(px) <= 32
            }

            fun isOuterShadowOrTransparent(px: Int): Boolean = Color.alpha(px) <= 135

            val visited = BooleanArray(total)
            val queue = IntArray(total)
            var head = 0
            var tail = 0

            val rimDepth = max(2, min(w, h) / 36)
            for (y in 0 until h) {
                val rowOffset = y * w
                for (x in 0 until w) {
                    val idx = rowOffset + x
                    val px = pixels[idx]
                    val nearOuterFrame = x < rimDepth || y < rimDepth || x >= w - rimDepth || y >= h - rimDepth
                    val touchesAlpha = x > 0 && isOuterShadowOrTransparent(pixels[idx - 1]) ||
                        x < w - 1 && isOuterShadowOrTransparent(pixels[idx + 1]) ||
                        y > 0 && isOuterShadowOrTransparent(pixels[idx - w]) ||
                        y < h - 1 && isOuterShadowOrTransparent(pixels[idx + w])

                    if ((nearOuterFrame || touchesAlpha) && isOuterBezelOrWhiteSeed(px)) {
                        visited[idx] = true
                        queue[tail++] = idx
                    }
                }
            }

            if (tail == 0) return source

            while (head < tail) {
                val cur = queue[head++]
                val cx = cur % w
                val cy = cur / w

                if (cx > 0) {
                    val left = cur - 1
                    if (!visited[left] && isNearWhitePlate(pixels[left])) {
                        visited[left] = true
                        queue[tail++] = left
                    }
                }
                if (cx < w - 1) {
                    val right = cur + 1
                    if (!visited[right] && isNearWhitePlate(pixels[right])) {
                        visited[right] = true
                        queue[tail++] = right
                    }
                }
                if (cy > 0) {
                    val up = cur - w
                    if (!visited[up] && isNearWhitePlate(pixels[up])) {
                        visited[up] = true
                        queue[tail++] = up
                    }
                }
                if (cy < h - 1) {
                    val down = cur + w
                    if (!visited[down] && isNearWhitePlate(pixels[down])) {
                        visited[down] = true
                        queue[tail++] = down
                    }
                }
            }

            val removedCount = tail
            val remainingOpaque = totalOpaque - removedCount
            // Guard: only strip if a substantial white/light plate exists AND a real inner glyph remains
            // (all-white monochrome glyphs have remainingOpaque == 0 and are strictly preserved).
            if (removedCount < (totalOpaque * 0.18f).toInt() ||
                remainingOpaque < (totalOpaque * 0.025f).toInt() ||
                remainingOpaque < (total * 0.015f).toInt()
            ) {
                return source
            }

            val outPixels = pixels.copyOf()
            for (i in 0 until total) {
                if (visited[i]) {
                    outPixels[i] = Color.TRANSPARENT
                }
            }

            // Softly clean 1px bright neutral anti-aliased fringe & outer drop-shadow pixels hugging the removed plate
            for (y in 1 until h - 1) {
                val rowOffset = y * w
                for (x in 1 until w - 1) {
                    val idx = rowOffset + x
                    if (visited[idx]) continue
                    val px = outPixels[idx]
                    val a = Color.alpha(px)
                    if (a == 0) continue
                    val touchesPlate = visited[idx - 1] || visited[idx + 1] || visited[idx - w] || visited[idx + w]
                    if (!touchesPlate) continue
                    val chroma = pixelChroma(px)
                    if ((a <= 140 && chroma <= 32) || (pixelLum(px) >= 172f && chroma <= 34)) {
                        outPixels[idx] = Color.TRANSPARENT
                    }
                }
            }

            val cleaned = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            cleaned.setPixels(outPixels, 0, w, 0, 0, w, h)
            val balanced = recenterCompactGlyphIfNeeded(cleaned, outPixels)
            return if (isPredominantlyDarkGlyph(balanced)) {
                liftDarkGlyphForAmoled(balanced)
            } else {
                balanced
            }
        }

        private fun recenterCompactGlyphIfNeeded(cleaned: Bitmap, pixels: IntArray): Bitmap {
            val w = cleaned.width
            val h = cleaned.height
            var minX = w
            var minY = h
            var maxX = -1
            var maxY = -1
            for (y in 0 until h) {
                val row = y * w
                for (x in 0 until w) {
                    if (Color.alpha(pixels[row + x]) > 48) {
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                    }
                }
            }
            if (maxX <= minX || maxY <= minY) return cleaned
            val boxW = maxX - minX + 1
            val boxH = maxY - minY + 1
            // Only rescale if the inner glyph was compact inside a large removed white plate
            if (boxW >= (w * 0.72f).toInt() || boxH >= (h * 0.72f).toInt()) return cleaned

            val cropped = Bitmap.createBitmap(cleaned, minX, minY, boxW, boxH)
            val targetMax = (min(w, h) * 0.76f).toInt().coerceAtLeast(1)
            val scale = min(targetMax.toFloat() / boxW, targetMax.toFloat() / boxH)
            val dstW = (boxW * scale).toInt().coerceIn(1, w)
            val dstH = (boxH * scale).toInt().coerceIn(1, h)
            val scaled = Bitmap.createScaledBitmap(cropped, dstW, dstH, true)

            val centered = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(centered)
            canvas.drawBitmap(scaled, (w - dstW) / 2f, (h - dstH) / 2f, Paint(Paint.FILTER_BITMAP_FLAG))
            return centered
        }

        private fun isBrightDrawable(drawable: Drawable): Boolean {
            val sampleSize = 24
            val bmp = Bitmap.createBitmap(sampleSize, sampleSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, sampleSize, sampleSize)
            drawable.draw(canvas)
            val pixels = IntArray(sampleSize * sampleSize)
            bmp.getPixels(pixels, 0, sampleSize, 0, 0, sampleSize, sampleSize)
            var sumLum = 0f
            var sumChroma = 0f
            var count = 0
            for (px in pixels) {
                if (Color.alpha(px) > 120) {
                    val r = Color.red(px)
                    val g = Color.green(px)
                    val b = Color.blue(px)
                    sumLum += 0.299f * r + 0.587f * g + 0.114f * b
                    sumChroma += (max(r, max(g, b)) - min(r, min(g, b))).toFloat()
                    count++
                }
            }
            bmp.recycle()
            return count > 0 && (sumLum / count) >= 176f && (sumChroma / count) <= 34f
        }

        private fun isPredominantlyDarkGlyph(bitmap: Bitmap): Boolean {
            val w = bitmap.width
            val h = bitmap.height
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            var sumLum = 0f
            var count = 0
            for (px in pixels) {
                if (Color.alpha(px) > 80) {
                    sumLum += 0.299f * Color.red(px) + 0.587f * Color.green(px) + 0.114f * Color.blue(px)
                    count++
                }
            }
            return count > 0 && (sumLum / count) < 84f
        }

        private fun liftDarkGlyphForAmoled(source: Bitmap): Bitmap {
            val w = source.width
            val h = source.height
            val pixels = IntArray(w * h)
            source.getPixels(pixels, 0, w, 0, 0, w, h)
            for (i in pixels.indices) {
                val px = pixels[i]
                val a = Color.alpha(px)
                if (a > 0) {
                    val r = (Color.red(px) * 1.15f + 95f).toInt().coerceIn(0, 255)
                    val g = (Color.green(px) * 1.15f + 95f).toInt().coerceIn(0, 255)
                    val b = (Color.blue(px) * 1.15f + 105f).toInt().coerceIn(0, 255)
                    pixels[i] = Color.argb(a, r, g, b)
                }
            }
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            out.setPixels(pixels, 0, w, 0, 0, w, h)
            return out
        }

        /**
         * True high-contrast monochrome transform for BOTH adaptive and legacy non-adaptive icons.
         * Preserves internal silhouette & tonal detail (NEVER fills flat solid blocks, NEVER leaks
         * chromatic color pixels, and inverts glaring white borders on dark AMOLED surfaces).
         */
        fun applyHighContrastMonochrome(source: Bitmap, onDarkSurface: Boolean): Bitmap {
            val w = source.width
            val h = source.height
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(w * h)
            source.getPixels(pixels, 0, w, 0, 0, w, h)

            var minLum = 255f
            var maxLum = 0f
            var borderLumSum = 0f
            var borderOpaqueCount = 0
            var borderTotal = 0
            val lums = FloatArray(pixels.size)

            for (y in 0 until h) {
                for (x in 0 until w) {
                    val i = y * w + x
                    val a = Color.alpha(pixels[i])
                    val isBorder = x < 3 || x >= w - 3 || y < 3 || y >= h - 3
                    if (isBorder) borderTotal++
                    if (a > 24) {
                        val r = Color.red(pixels[i])
                        val g = Color.green(pixels[i])
                        val b = Color.blue(pixels[i])
                        val lum = 0.299f * r + 0.587f * g + 0.114f * b
                        lums[i] = lum
                        if (lum < minLum) minLum = lum
                        if (lum > maxLum) maxLum = lum
                        if (isBorder) {
                            borderLumSum += lum
                            borderOpaqueCount++
                        }
                    } else {
                        lums[i] = -1f
                    }
                }
            }

            val invertBrightBackdrop = onDarkSurface &&
                borderTotal > 0 &&
                borderOpaqueCount.toFloat() / borderTotal > 0.55f &&
                (borderLumSum / max(borderOpaqueCount, 1)) > 195f

            val range = max(maxLum - minLum, 1f)
            val targetFloor = if (onDarkSurface) {
                if (invertBrightBackdrop) 22f else 58f
            } else {
                22f
            }
            val targetCeil = if (onDarkSurface) 246f else 225f

            for (i in pixels.indices) {
                val a = Color.alpha(pixels[i])
                if (a <= 24) {
                    pixels[i] = Color.TRANSPARENT
                } else {
                    val rawNorm = ((lums[i] - minLum) / range).coerceIn(0f, 1f)
                    val normalized = if (invertBrightBackdrop) 1f - rawNorm else rawNorm
                    // S-curve contrast boost preserving internal glyph/silhouette detail
                    val contrasted = (normalized * normalized * (3f - 2f * normalized))
                    val mapped = (targetFloor + contrasted * (targetCeil - targetFloor))
                        .toInt()
                        .coerceIn(0, 255)
                    pixels[i] = Color.argb(a, mapped, mapped, mapped)
                }
            }

            out.setPixels(pixels, 0, w, 0, 0, w, h)
            return out
        }

        /**
         * Spatial Carbon high-contrast luminous white glyph filter for industrial dark surfaces.
         */
        fun applyOutlineWhiteFilter(source: Bitmap): Bitmap {
            val mono = applyHighContrastMonochrome(source, onDarkSurface = true)
            val out = Bitmap.createBitmap(mono.width, mono.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val matrix = ColorMatrix(
                floatArrayOf(
                    1.35f, 0f, 0f, 0f, 18f,
                    0f, 1.35f, 0f, 0f, 18f,
                    0f, 0f, 1.35f, 0f, 18f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            paint.colorFilter = ColorMatrixColorFilter(matrix)
            canvas.drawBitmap(mono, 0f, 0f, paint)
            return out
        }
    }
}
