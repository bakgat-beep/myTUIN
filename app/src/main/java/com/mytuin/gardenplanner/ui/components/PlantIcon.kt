@file:Suppress("MagicNumber")

package com.mytuin.gardenplanner.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val COLOR_BADGE_ACTIVE_BG = Color(0xFFFCF9F2)
private val COLOR_BADGE_PLANNED_BG = Color(0xFFEEF4E9)
private val COLOR_BADGE_HISTORICAL_BG = Color(0xFFECEAE4)
private val COLOR_BADGE_ACTIVE_BORDER = Color(0xFF4A6B53)
private val COLOR_BADGE_PLANNED_BORDER = Color(0xFF839E85)
private val COLOR_BADGE_HISTORICAL_BORDER = Color(0xFF9A958B)

private val COLOR_DARK_BADGE_ACTIVE_BG = Color(0xFF2E322B)
private val COLOR_DARK_BADGE_PLANNED_BG = Color(0xFF2B372E)
private val COLOR_DARK_BADGE_HISTORICAL_BG = Color(0xFF33332F)
private val COLOR_DARK_BADGE_ACTIVE_BORDER = Color(0xFF9BC09F)
private val COLOR_DARK_BADGE_PLANNED_BORDER = Color(0xFF7B9E80)
private val COLOR_DARK_BADGE_HISTORICAL_BORDER = Color(0xFF7C776B)

private val COLOR_TOMATO_RED = Color(0xFFC85B48)
private val COLOR_TOMATO_HIGHLIGHT = Color(0xFFEB9B89)
private val COLOR_STEM_DARK = Color(0xFF2D4C35)
private val COLOR_LEAF_MEDIUM = Color(0xFF4A6B53)
private val COLOR_LEAF_BRIGHT = Color(0xFF638864)
private val COLOR_LEAF_LIGHT = Color(0xFF93B38F)
private val COLOR_LEAF_PALE = Color(0xFFB7CEB1)

private val COLOR_CARROT_ORANGE = Color(0xFFD6843E)
private val COLOR_CARROT_RING = Color(0xFFB25F25)
private val COLOR_PEPPER_RED_ORANGE = Color(0xFFCF6340)
private val COLOR_PEPPER_GOLD = Color(0xFFDDA14A)
private val COLOR_STRAWBERRY_RED = Color(0xFFBC4E43)
private val COLOR_SEED_GOLD = Color(0xFFEED38B)
private val COLOR_PEA_LIGHT = Color(0xFF99B871)
private val COLOR_BLOSSOM_YELLOW = Color(0xFFE4C05A)
private val COLOR_ONION_PURPLE = Color(0xFF8D5D7E)
private val COLOR_ONION_LIGHT = Color(0xFFC29EB5)
private val COLOR_FLOWER_CENTER = Color(0xFF5D4638)
private val COLOR_BRASSICA_HEAD = Color(0xFF698B56)

private const val FULL_TURN_RADIANS = 2.0 * Math.PI
private const val STROKE_THIN_FACTOR = 0.11f
private const val STROKE_MED_FACTOR = 0.15f
private const val STROKE_BOLD_FACTOR = 0.18f
private const val PIN_GLYPH_SCALE = 0.68f
private const val PIN_BORDER_FACTOR = 0.14f
private const val DASH_INTERVAL_FACTOR = 0.24f
private const val DASH_GAP_FACTOR = 0.16f

private const val HALF = 0.5f
private const val QUARTER = 0.25f
private const val ZERO = 0f

private val PLANT_DRAWERS: Map<PlantIconKind, DrawScope.(Offset, Float) -> Unit> =
    mapOf(
        PlantIconKind.TOMATO to DrawScope::drawTomato,
        PlantIconKind.CARROT to DrawScope::drawCarrot,
        PlantIconKind.LETTUCE to DrawScope::drawLettuce,
        PlantIconKind.BELL_PEPPER to DrawScope::drawBellPepper,
        PlantIconKind.BASIL to DrawScope::drawBasil,
        PlantIconKind.STRAWBERRY to DrawScope::drawStrawberry,
        PlantIconKind.SPINACH to DrawScope::drawSpinach,
        PlantIconKind.CUCUMBER to DrawScope::drawCucumber,
        PlantIconKind.PEA to DrawScope::drawPea,
        PlantIconKind.ZUCCHINI to DrawScope::drawZucchini,
        PlantIconKind.ONION_GARLIC to DrawScope::drawOnionGarlic,
        PlantIconKind.BRASSICA to DrawScope::drawBrassica,
        PlantIconKind.FLOWER to DrawScope::drawFlower,
        PlantIconKind.GENERIC to DrawScope::drawGenericSprout,
    ) + EXTRA_PLANT_DRAWERS

/**
 * Standalone Compose botanical icon for plant lists, pills, and cards.
 */
@Composable
fun PlantIcon(
    kind: PlantIconKind,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val radius = min(size.width, size.height) / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawPlantGraphic(center = center, radius = radius, kind = kind)
    }
}

/**
 * Draws a circular plant map pin badge plus the species graphic inside it.
 */
@Suppress("LongParameterList")
fun DrawScope.drawPlantMapPin(
    center: Offset,
    radius: Float,
    kind: PlantIconKind,
    isPlanned: Boolean,
    isHistorical: Boolean = false,
    darkTheme: Boolean = false,
) {
    val palette = resolvePinPalette(isPlanned, isHistorical, darkTheme)
    val borderWidth = (radius * PIN_BORDER_FACTOR).coerceAtLeast(1.5f)
    val dashEffect = if (isPlanned && !isHistorical) cachedDashEffect(radius) else null

    drawCircle(color = palette.bg, radius = radius, center = center)
    drawCircle(
        color = palette.border,
        radius = radius,
        center = center,
        style = Stroke(width = borderWidth, pathEffect = dashEffect),
    )
    drawPlantGraphic(center = center, radius = radius * PIN_GLYPH_SCALE, kind = kind)
    if (isHistorical) {
        // Soften glyph contrast so past plantings read distinctly from active crops.
        drawCircle(
            color = palette.bg.copy(alpha = 0.45f),
            radius = radius * 0.86f,
            center = center,
        )
    }
}

private data class PinPalette(
    val bg: Color,
    val border: Color,
)

private fun resolvePinPalette(
    isPlanned: Boolean,
    isHistorical: Boolean,
    darkTheme: Boolean,
): PinPalette =
    when {
        isHistorical && darkTheme -> PinPalette(COLOR_DARK_BADGE_HISTORICAL_BG, COLOR_DARK_BADGE_HISTORICAL_BORDER)
        isHistorical -> PinPalette(COLOR_BADGE_HISTORICAL_BG, COLOR_BADGE_HISTORICAL_BORDER)
        isPlanned && darkTheme -> PinPalette(COLOR_DARK_BADGE_PLANNED_BG, COLOR_DARK_BADGE_PLANNED_BORDER)
        isPlanned -> PinPalette(COLOR_BADGE_PLANNED_BG, COLOR_BADGE_PLANNED_BORDER)
        darkTheme -> PinPalette(COLOR_DARK_BADGE_ACTIVE_BG, COLOR_DARK_BADGE_ACTIVE_BORDER)
        else -> PinPalette(COLOR_BADGE_ACTIVE_BG, COLOR_BADGE_ACTIVE_BORDER)
    }

/**
 * Draws the pure botanical graphic centered at [center] within [radius].
 */
fun DrawScope.drawPlantGraphic(
    center: Offset,
    radius: Float,
    kind: PlantIconKind,
) {
    val drawer = PLANT_DRAWERS[kind] ?: DrawScope::drawGenericSprout
    drawer(center, radius)
}

private const val MIN_BITMAP_PX = 16
private const val BITMAP_PAD_FACTOR = 0.08f
private const val MAX_CACHED_DASH_EFFECTS = 32
private const val MAX_CACHED_MARKER_BITMAPS = 256
private const val BADGE_BG_COLOR_LIGHT = 0xFF2D4C35.toInt()
private const val BADGE_BG_COLOR_DARK = 0xFFE8EFE2.toInt()
private const val BADGE_TEXT_COLOR_LIGHT = 0xFFFAF9F5.toInt()
private const val BADGE_TEXT_COLOR_DARK = 0xFF1F2B21.toInt()

private data class MarkerBitmapKey(
    val kind: PlantIconKind,
    val isPlanned: Boolean,
    val isHistorical: Boolean,
    val sizePx: Int,
    val darkTheme: Boolean,
    val badgeKey: Int,
)

private fun <K, V> createLruMap(maxEntries: Int): MutableMap<K, V> =
    object : LinkedHashMap<K, V>(maxEntries, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > maxEntries
    }

private val markerBitmapCache: MutableMap<MarkerBitmapKey, Bitmap> = createLruMap(MAX_CACHED_MARKER_BITMAPS)
private val dashEffectCache: MutableMap<Int, PathEffect> = createLruMap(MAX_CACHED_DASH_EFFECTS)
private val scratchPath = ThreadLocal.withInitial { Path() }

private fun borrowScratchPath(): Path = (scratchPath.get() ?: Path().also(scratchPath::set)).apply { reset() }

private fun cachedDashEffect(radius: Float): PathEffect {
    val quantizedRadiusPx = radius.roundToInt().coerceAtLeast(1)
    synchronized(dashEffectCache) {
        dashEffectCache[quantizedRadiusPx]?.let { return it }
    }
    val dashOn = quantizedRadiusPx * DASH_INTERVAL_FACTOR
    val dashOff = quantizedRadiusPx * DASH_GAP_FACTOR
    val created = PathEffect.dashPathEffect(floatArrayOf(dashOn, dashOff), 0f)
    synchronized(dashEffectCache) {
        dashEffectCache[quantizedRadiusPx] = created
    }
    return created
}

/**
 * Renders (and caches) a density-scaled ARGB_8888 bitmap of a plant map pin for MapLibre's SymbolLayer.
 */
fun renderPlantMarkerBitmap(
    kind: PlantIconKind,
    isPlanned: Boolean,
    sizePx: Int,
    isHistorical: Boolean = false,
    darkTheme: Boolean = false,
    quantity: Int? = null,
): Bitmap {
    val safeSize = sizePx.coerceAtLeast(MIN_BITMAP_PX)
    val badgeKey = PlantIconResolver.badgeKeyFor(quantity)
    val key =
        MarkerBitmapKey(
            kind = kind,
            isPlanned = isPlanned,
            isHistorical = isHistorical,
            sizePx = safeSize,
            darkTheme = darkTheme,
            badgeKey = badgeKey,
        )
    synchronized(markerBitmapCache) {
        markerBitmapCache[key]?.takeIf { !it.isRecycled }?.let { return it }
    }
    val bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
    val composeCanvas =
        androidx.compose.ui.graphics
            .Canvas(bitmap.asImageBitmap())
    val drawScope = CanvasDrawScope()
    val size = Size(safeSize.toFloat(), safeSize.toFloat())
    val badgeLabel = PlantIconResolver.badgeLabelFor(quantity)
    drawScope.draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = composeCanvas,
        size = size,
    ) {
        val pad = safeSize * (if (badgeLabel != null) 0.14f else BITMAP_PAD_FACTOR)
        val radius = safeSize * HALF - pad
        drawPlantMapPin(
            center = Offset(safeSize * HALF, safeSize * HALF),
            radius = radius,
            kind = kind,
            isPlanned = isPlanned,
            isHistorical = isHistorical,
            darkTheme = darkTheme,
        )
    }
    if (badgeLabel != null) {
        drawQuantityBadge(bitmap, badgeLabel, darkTheme)
    }
    synchronized(markerBitmapCache) {
        markerBitmapCache[key] = bitmap
    }
    return bitmap
}

private fun drawQuantityBadge(
    bitmap: Bitmap,
    label: String,
    darkTheme: Boolean,
) {
    val w = bitmap.width.toFloat()
    val canvas = android.graphics.Canvas(bitmap)
    val textSize = (w * 0.25f).coerceAtLeast(10f)
    val textPaint =
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = if (darkTheme) BADGE_TEXT_COLOR_DARK else BADGE_TEXT_COLOR_LIGHT
            this.textSize = textSize
            isFakeBoldText = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
    val bgPaint =
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = if (darkTheme) BADGE_BG_COLOR_DARK else BADGE_BG_COLOR_LIGHT
            style = android.graphics.Paint.Style.FILL
        }
    val borderPaint =
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = if (darkTheme) BADGE_TEXT_COLOR_DARK else BADGE_TEXT_COLOR_LIGHT
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = (w * 0.03f).coerceAtLeast(1.5f)
        }
    val pillHeight = textSize * 1.38f
    val pillWidth = maxOf(pillHeight, textPaint.measureText(label) + textSize * 0.65f)
    val right = w - w * 0.02f
    val top = w * 0.02f
    val rect = android.graphics.RectF(right - pillWidth, top, right, top + pillHeight)
    val corner = pillHeight * 0.5f
    canvas.drawRoundRect(rect, corner, corner, bgPaint)
    canvas.drawRoundRect(rect, corner, corner, borderPaint)
    val fm = textPaint.fontMetrics
    val textY = rect.centerY() - (fm.ascent + fm.descent) * 0.5f
    canvas.drawText(label, rect.centerX(), textY, textPaint)
}

private fun DrawScope.drawTomato(
    c: Offset,
    r: Float,
) {
    val bodyCenter = Offset(c.x, c.y + r * 0.14f)
    val bodyRadius = r * 0.72f
    drawCircle(color = COLOR_TOMATO_RED, radius = bodyRadius, center = bodyCenter)
    drawCircle(
        color = COLOR_TOMATO_HIGHLIGHT,
        radius = bodyRadius * 0.22f,
        center = Offset(bodyCenter.x - bodyRadius * 0.34f, bodyCenter.y - bodyRadius * 0.28f),
    )
    val calyxPath =
        borrowScratchPath().apply {
            val topY = bodyCenter.y - bodyRadius * 0.85f
            moveTo(c.x, topY - r * 0.16f)
            lineTo(c.x + r * 0.16f, topY + r * 0.08f)
            lineTo(c.x + r * 0.42f, topY + r * 0.02f)
            lineTo(c.x + r * 0.12f, topY + r * 0.22f)
            lineTo(c.x, topY + r * 0.12f)
            lineTo(c.x - r * 0.12f, topY + r * 0.22f)
            lineTo(c.x - r * 0.42f, topY + r * 0.02f)
            lineTo(c.x - r * 0.16f, topY + r * 0.08f)
            close()
        }
    drawPath(path = calyxPath, color = COLOR_STEM_DARK)
    drawLine(
        color = COLOR_STEM_DARK,
        start = Offset(c.x, bodyCenter.y - bodyRadius * 0.85f),
        end = Offset(c.x + r * 0.06f, c.y - r * 0.84f),
        strokeWidth = r * STROKE_MED_FACTOR,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawCarrot(
    c: Offset,
    r: Float,
) {
    val root =
        borrowScratchPath().apply {
            moveTo(c.x - r * 0.34f, c.y - r * 0.26f)
            lineTo(c.x + r * 0.34f, c.y - r * 0.26f)
            lineTo(c.x + r * 0.04f, c.y + r * 0.88f)
            lineTo(c.x - r * 0.04f, c.y + r * 0.88f)
            close()
        }
    drawPath(path = root, color = COLOR_CARROT_ORANGE)
    drawLine(
        color = COLOR_CARROT_RING,
        start = Offset(c.x - r * 0.20f, c.y + r * 0.05f),
        end = Offset(c.x + r * 0.08f, c.y + r * 0.05f),
        strokeWidth = r * STROKE_THIN_FACTOR,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = COLOR_CARROT_RING,
        start = Offset(c.x - r * 0.06f, c.y + r * 0.35f),
        end = Offset(c.x + r * 0.14f, c.y + r * 0.35f),
        strokeWidth = r * STROKE_THIN_FACTOR,
        cap = StrokeCap.Round,
    )
    val leafBase = Offset(c.x, c.y - r * 0.26f)
    val leafWidth = r * STROKE_MED_FACTOR
    drawLine(COLOR_LEAF_BRIGHT, leafBase, Offset(c.x - r * 0.36f, c.y - r * 0.78f), leafWidth, StrokeCap.Round)
    drawLine(COLOR_LEAF_MEDIUM, leafBase, Offset(c.x, c.y - r * 0.88f), leafWidth, StrokeCap.Round)
    drawLine(COLOR_LEAF_BRIGHT, leafBase, Offset(c.x + r * 0.36f, c.y - r * 0.78f), leafWidth, StrokeCap.Round)
}

private fun DrawScope.drawLettuce(
    c: Offset,
    r: Float,
) {
    drawCircle(color = COLOR_LEAF_MEDIUM, radius = r * 0.62f, center = Offset(c.x - r * 0.24f, c.y + r * 0.08f))
    drawCircle(color = COLOR_LEAF_MEDIUM, radius = r * 0.62f, center = Offset(c.x + r * 0.24f, c.y + r * 0.08f))
    drawCircle(color = COLOR_LEAF_BRIGHT, radius = r * 0.60f, center = Offset(c.x, c.y - r * 0.16f))
    drawCircle(color = COLOR_LEAF_LIGHT, radius = r * 0.44f, center = Offset(c.x, c.y + r * 0.08f))
    drawCircle(
        color = COLOR_LEAF_PALE,
        radius = r * 0.24f,
        center = Offset(c.x, c.y + r * 0.12f),
        style = Stroke(width = r * STROKE_THIN_FACTOR),
    )
}

private fun DrawScope.drawBellPepper(
    c: Offset,
    r: Float,
) {
    val lobeW = r * 0.56f
    val lobeH = r * 1.12f
    drawOval(
        color = COLOR_PEPPER_RED_ORANGE,
        topLeft = Offset(c.x - r * 0.64f, c.y - r * 0.36f),
        size = Size(lobeW, lobeH),
    )
    drawOval(
        color = COLOR_PEPPER_RED_ORANGE,
        topLeft = Offset(c.x + r * 0.08f, c.y - r * 0.36f),
        size = Size(lobeW, lobeH),
    )
    drawOval(
        color = COLOR_PEPPER_GOLD,
        topLeft = Offset(c.x - r * 0.34f, c.y - r * 0.34f),
        size = Size(r * 0.68f, lobeH * 1.04f),
    )
    drawLine(
        color = COLOR_STEM_DARK,
        start = Offset(c.x, c.y - r * 0.34f),
        end = Offset(c.x + r * 0.18f, c.y - r * 0.80f),
        strokeWidth = r * STROKE_BOLD_FACTOR,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawBasil(
    c: Offset,
    r: Float,
) {
    drawLeafOval(
        tip = Offset(c.x - r * 0.78f, c.y - r * 0.24f),
        base = Offset(c.x, c.y + r * 0.36f),
        width = r * 0.42f,
        fill = COLOR_LEAF_BRIGHT,
        vein = COLOR_LEAF_PALE,
    )
    drawLeafOval(
        tip = Offset(c.x + r * 0.78f, c.y - r * 0.24f),
        base = Offset(c.x, c.y + r * 0.36f),
        width = r * 0.42f,
        fill = COLOR_LEAF_MEDIUM,
        vein = COLOR_LEAF_PALE,
    )
    drawLeafOval(
        tip = Offset(c.x, c.y - r * 0.82f),
        base = Offset(c.x, c.y + r * 0.28f),
        width = r * 0.34f,
        fill = COLOR_LEAF_BRIGHT,
        vein = COLOR_LEAF_PALE,
    )
    drawLine(
        color = COLOR_STEM_DARK,
        start = Offset(c.x, c.y + r * 0.28f),
        end = Offset(c.x, c.y + r * 0.84f),
        strokeWidth = r * STROKE_MED_FACTOR,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawStrawberry(
    c: Offset,
    r: Float,
) {
    val berry =
        borrowScratchPath().apply {
            moveTo(c.x - r * 0.62f, c.y - r * 0.24f)
            cubicTo(
                c.x - r * 0.72f,
                c.y + r * 0.28f,
                c.x - r * 0.28f,
                c.y + r * 0.82f,
                c.x,
                c.y + r * 0.88f,
            )
            cubicTo(
                c.x + r * 0.28f,
                c.y + r * 0.82f,
                c.x + r * 0.72f,
                c.y + r * 0.28f,
                c.x + r * 0.62f,
                c.y - r * 0.24f,
            )
            close()
        }
    drawPath(path = berry, color = COLOR_STRAWBERRY_RED)

    val seedR = r * 0.06f
    drawCircle(COLOR_SEED_GOLD, seedR, Offset(c.x - r * 0.24f, c.y + r * 0.08f))
    drawCircle(COLOR_SEED_GOLD, seedR, Offset(c.x + r * 0.24f, c.y + r * 0.08f))
    drawCircle(COLOR_SEED_GOLD, seedR, Offset(c.x, c.y + r * 0.28f))
    drawCircle(COLOR_SEED_GOLD, seedR, Offset(c.x - r * 0.14f, c.y + r * 0.50f))
    drawCircle(COLOR_SEED_GOLD, seedR, Offset(c.x + r * 0.14f, c.y + r * 0.50f))

    val crown =
        borrowScratchPath().apply {
            moveTo(c.x - r * 0.54f, c.y - r * 0.22f)
            lineTo(c.x - r * 0.22f, c.y - r * 0.58f)
            lineTo(c.x, c.y - r * 0.42f)
            lineTo(c.x + r * 0.22f, c.y - r * 0.58f)
            lineTo(c.x + r * 0.54f, c.y - r * 0.22f)
            lineTo(c.x, c.y - r * 0.12f)
            close()
        }
    drawPath(path = crown, color = COLOR_LEAF_MEDIUM)
}

private fun DrawScope.drawSpinach(
    c: Offset,
    r: Float,
) {
    drawLeafOval(
        tip = Offset(c.x - r * 0.58f, c.y - r * 0.46f),
        base = Offset(c.x, c.y + r * 0.52f),
        width = r * 0.34f,
        fill = COLOR_STEM_DARK,
        vein = COLOR_LEAF_LIGHT,
    )
    drawLeafOval(
        tip = Offset(c.x + r * 0.58f, c.y - r * 0.46f),
        base = Offset(c.x, c.y + r * 0.52f),
        width = r * 0.34f,
        fill = COLOR_LEAF_MEDIUM,
        vein = COLOR_LEAF_LIGHT,
    )
    drawLeafOval(
        tip = Offset(c.x, c.y - r * 0.80f),
        base = Offset(c.x, c.y + r * 0.46f),
        width = r * 0.38f,
        fill = COLOR_LEAF_BRIGHT,
        vein = COLOR_LEAF_PALE,
    )
    drawLine(
        color = COLOR_STEM_DARK,
        start = Offset(c.x, c.y + r * 0.44f),
        end = Offset(c.x, c.y + r * 0.86f),
        strokeWidth = r * STROKE_MED_FACTOR,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawCucumber(
    c: Offset,
    r: Float,
) {
    val pod =
        borrowScratchPath().apply {
            moveTo(c.x - r * 0.62f, c.y + r * 0.52f)
            quadraticTo(c.x - r * 0.10f, c.y - r * 0.42f, c.x + r * 0.60f, c.y - r * 0.56f)
        }
    drawPath(
        path = pod,
        color = COLOR_LEAF_MEDIUM,
        style = Stroke(width = r * 0.56f, cap = StrokeCap.Round),
    )
    drawPath(
        path = pod,
        color = COLOR_LEAF_LIGHT,
        style = Stroke(width = r * 0.14f, cap = StrokeCap.Round),
    )
    drawCircle(
        color = COLOR_BLOSSOM_YELLOW,
        radius = r * 0.14f,
        center = Offset(c.x - r * 0.68f, c.y + r * 0.58f),
    )
}

private fun DrawScope.drawPea(
    c: Offset,
    r: Float,
) {
    val pod =
        borrowScratchPath().apply {
            moveTo(c.x - r * 0.68f, c.y + r * 0.34f)
            quadraticTo(c.x, c.y + r * 0.72f, c.x + r * 0.72f, c.y - r * 0.36f)
            quadraticTo(c.x + r * 0.06f, c.y + r * 0.18f, c.x - r * 0.68f, c.y + r * 0.34f)
            close()
        }
    drawPath(path = pod, color = COLOR_LEAF_MEDIUM)
    val peaR = r * 0.19f
    drawCircle(COLOR_PEA_LIGHT, peaR, Offset(c.x - r * 0.24f, c.y + r * 0.28f))
    drawCircle(COLOR_PEA_LIGHT, peaR, Offset(c.x + r * 0.06f, c.y + r * 0.18f))
    drawCircle(COLOR_PEA_LIGHT, peaR, Offset(c.x + r * 0.34f, c.y - r * 0.02f))
}

private fun DrawScope.drawZucchini(
    c: Offset,
    r: Float,
) {
    val spine =
        borrowScratchPath().apply {
            moveTo(c.x - r * 0.54f, c.y + r * 0.56f)
            lineTo(c.x + r * 0.44f, c.y - r * 0.42f)
        }
    drawPath(
        path = spine,
        color = COLOR_STEM_DARK,
        style = Stroke(width = r * 0.66f, cap = StrokeCap.Round),
    )
    drawPath(
        path = spine,
        color = COLOR_LEAF_BRIGHT,
        style = Stroke(width = r * 0.18f, cap = StrokeCap.Round),
    )
    drawLine(
        color = COLOR_LEAF_MEDIUM,
        start = Offset(c.x + r * 0.44f, c.y - r * 0.42f),
        end = Offset(c.x + r * 0.68f, c.y - r * 0.68f),
        strokeWidth = r * STROKE_BOLD_FACTOR,
        cap = StrokeCap.Round,
    )
    drawCircle(
        color = COLOR_BLOSSOM_YELLOW,
        radius = r * 0.16f,
        center = Offset(c.x - r * 0.62f, c.y + r * 0.64f),
    )
}

private fun DrawScope.drawOnionGarlic(
    c: Offset,
    r: Float,
) {
    val bulbCenter = Offset(c.x, c.y + r * 0.26f)
    drawCircle(color = COLOR_ONION_PURPLE, radius = r * 0.56f, center = bulbCenter)
    drawOval(
        color = COLOR_ONION_LIGHT,
        topLeft = Offset(bulbCenter.x - r * 0.22f, bulbCenter.y - r * 0.44f),
        size = Size(r * 0.44f, r * 0.88f),
        style = Stroke(width = r * STROKE_THIN_FACTOR),
    )
    val shootStart = Offset(c.x, c.y - r * 0.22f)
    val shootW = r * STROKE_MED_FACTOR
    drawLine(COLOR_LEAF_BRIGHT, shootStart, Offset(c.x - r * 0.22f, c.y - r * 0.84f), shootW, StrokeCap.Round)
    drawLine(COLOR_LEAF_MEDIUM, shootStart, Offset(c.x + r * 0.18f, c.y - r * 0.86f), shootW, StrokeCap.Round)
}

private fun DrawScope.drawBrassica(
    c: Offset,
    r: Float,
) {
    drawCircle(color = COLOR_LEAF_MEDIUM, radius = r * 0.58f, center = Offset(c.x - r * 0.22f, c.y + r * 0.16f))
    drawCircle(color = COLOR_LEAF_MEDIUM, radius = r * 0.58f, center = Offset(c.x + r * 0.22f, c.y + r * 0.16f))
    drawCircle(color = COLOR_BRASSICA_HEAD, radius = r * 0.40f, center = Offset(c.x - r * 0.18f, c.y - r * 0.22f))
    drawCircle(color = COLOR_BRASSICA_HEAD, radius = r * 0.40f, center = Offset(c.x + r * 0.18f, c.y - r * 0.22f))
    drawCircle(color = COLOR_LEAF_BRIGHT, radius = r * 0.42f, center = Offset(c.x, c.y - r * 0.34f))
}

private fun DrawScope.drawFlower(
    c: Offset,
    r: Float,
) {
    drawLine(
        color = COLOR_LEAF_MEDIUM,
        start = c,
        end = Offset(c.x, c.y + r * 0.90f),
        strokeWidth = r * STROKE_MED_FACTOR,
        cap = StrokeCap.Round,
    )
    val petalCount = 6
    val petalDist = r * 0.42f
    val petalR = r * 0.26f
    val headCenter = Offset(c.x, c.y - r * 0.16f)
    for (i in 0 until petalCount) {
        val angle = (FULL_TURN_RADIANS * i) / petalCount
        val px = headCenter.x + (petalDist * cos(angle)).toFloat()
        val py = headCenter.y + (petalDist * sin(angle)).toFloat()
        drawCircle(color = COLOR_BLOSSOM_YELLOW, radius = petalR, center = Offset(px, py))
    }
    drawCircle(color = COLOR_FLOWER_CENTER, radius = r * 0.24f, center = headCenter)
}

private fun DrawScope.drawGenericSprout(
    c: Offset,
    r: Float,
) {
    drawLine(
        color = COLOR_STEM_DARK,
        start = Offset(c.x, c.y + r * 0.10f),
        end = Offset(c.x, c.y + r * 0.84f),
        strokeWidth = r * STROKE_MED_FACTOR,
        cap = StrokeCap.Round,
    )
    drawLeafOval(
        tip = Offset(c.x - r * 0.72f, c.y - r * 0.46f),
        base = Offset(c.x, c.y + r * 0.20f),
        width = r * 0.32f,
        fill = COLOR_LEAF_BRIGHT,
        vein = COLOR_LEAF_PALE,
    )
    drawLeafOval(
        tip = Offset(c.x + r * 0.72f, c.y - r * 0.46f),
        base = Offset(c.x, c.y + r * 0.20f),
        width = r * 0.32f,
        fill = COLOR_LEAF_MEDIUM,
        vein = COLOR_LEAF_PALE,
    )
}

private fun DrawScope.drawLeafOval(
    tip: Offset,
    base: Offset,
    width: Float,
    fill: Color,
    vein: Color,
) {
    val midX = (tip.x + base.x) * HALF
    val midY = (tip.y + base.y) * HALF
    val dx = tip.x - base.x
    val dy = tip.y - base.y
    val len = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
    val nx = -dy / len
    val ny = dx / len
    val leafPath =
        borrowScratchPath().apply {
            moveTo(base.x, base.y)
            quadraticTo(midX + nx * width, midY + ny * width, tip.x, tip.y)
            quadraticTo(midX - nx * width, midY - ny * width, base.x, base.y)
            close()
        }
    drawPath(path = leafPath, color = fill)
    drawLine(
        color = vein,
        start = base,
        end = Offset(base.x + dx * (HALF + QUARTER), base.y + dy * (HALF + QUARTER)),
        strokeWidth = (width * STROKE_THIN_FACTOR * 1.4f).coerceAtLeast(ZERO + 1f),
        cap = StrokeCap.Round,
    )
}
