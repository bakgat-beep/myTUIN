package com.mytuin.gardenplanner.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardElevation
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private const val GRAIN_CELL_STEP_DP = 44f
private const val GRAIN_DOT_RADIUS_DP = 0.85f
private const val GRAIN_ALPHA_PRIMARY = 0.045f
private const val GRAIN_ALPHA_SECONDARY = 0.03f
private const val WASH_TOP_ALPHA = 0.55f
private const val WASH_BOTTOM_ALPHA = 0.22f
private const val HASH_MULTIPLIER_X = 73856093
private const val HASH_MULTIPLIER_Y = 19349663
private const val HASH_MASK = 0xFF
private const val HASH_DIVISOR = 255f
private const val HASH_OFFSET_SHIFT = 11
private const val PAPER_BORDER_DP = 1f
private const val PAPER_ELEVATION_DP = 1f

/**
 * Tactile paper surface helpers: crisp cardstock fills, delicate
 * ink-rule outlines, and low resting elevation.
 */
object PaperCardDefaults {
    @Composable
    fun sheetColors(): CardColors =
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurface,
        )

    @Composable
    fun botanicalWashColors(): CardColors =
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )

    @Composable
    fun sandstoneWashColors(): CardColors =
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )

    @Composable
    fun hairlineBorder(color: Color = MaterialTheme.colorScheme.outlineVariant): BorderStroke = BorderStroke(PAPER_BORDER_DP.dp, color)

    @Composable
    fun cardElevation(): CardElevation = CardDefaults.cardElevation(defaultElevation = PAPER_ELEVATION_DP.dp)
}

/**
 * Subtle procedural pressed-paper wash and natural fiber fleck texture
 * drawn behind app scaffolds without allocating bitmaps.
 */
fun Modifier.paperGrainBackground(
    baseColor: Color,
    highlightColor: Color,
    warmTintColor: Color,
    grainColor: Color,
): Modifier =
    drawWithCache {
        val stepPx = GRAIN_CELL_STEP_DP.dp.toPx().coerceAtLeast(1f)
        val dotRadiusPx = GRAIN_DOT_RADIUS_DP.dp.toPx()
        val washBrush =
            Brush.verticalGradient(
                colors =
                    listOf(
                        highlightColor.copy(alpha = WASH_TOP_ALPHA),
                        baseColor,
                        warmTintColor.copy(alpha = WASH_BOTTOM_ALPHA),
                    ),
            )
        onDrawBehind {
            drawRect(color = baseColor)
            drawRect(brush = washBrush)
            val cols = (size.width / stepPx).toInt() + 1
            val rows = (size.height / stepPx).toInt() + 1
            val primarySpeckColor = grainColor.copy(alpha = GRAIN_ALPHA_PRIMARY)
            val secondarySpeckColor = warmTintColor.copy(alpha = GRAIN_ALPHA_SECONDARY)
            for (row in 0..rows) {
                for (col in 0..cols) {
                    val hash = (col * HASH_MULTIPLIER_X) xor (row * HASH_MULTIPLIER_Y)
                    val fx = (hash and HASH_MASK) / HASH_DIVISOR
                    val fy = ((hash shr HASH_OFFSET_SHIFT) and HASH_MASK) / HASH_DIVISOR
                    val cx = col * stepPx + fx * stepPx
                    val cy = row * stepPx + fy * stepPx
                    val color = if ((col + row) % 2 == 0) primarySpeckColor else secondarySpeckColor
                    drawCircle(color = color, radius = dotRadiusPx, center = Offset(cx, cy))
                }
            }
        }
    }
