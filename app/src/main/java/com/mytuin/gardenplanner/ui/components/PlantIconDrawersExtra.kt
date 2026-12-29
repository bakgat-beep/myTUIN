@file:Suppress("MagicNumber")

package com.mytuin.gardenplanner.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

private val COLOR_CHILI_RED = Color(0xFFB83E2F)
private val COLOR_CHILI_SHINE = Color(0xFFE17B69)
private val COLOR_EGGPLANT_PURPLE = Color(0xFF5D3A6A)
private val COLOR_EGGPLANT_HIGHLIGHT = Color(0xFF8D659C)
private val COLOR_PUMPKIN_ORANGE = Color(0xFFD27632)
private val COLOR_PUMPKIN_RIB = Color(0xFFA9531D)
private val COLOR_CORN_GOLD = Color(0xFFE1B54A)
private val COLOR_CORN_KERNEL = Color(0xFFF3D57C)
private val COLOR_POTATO_TAN = Color(0xFFC4A276)
private val COLOR_POTATO_SPOT = Color(0xFF8D6D47)
private val COLOR_BEET_MAGENTA = Color(0xFF8E2F4C)
private val COLOR_BEET_LIGHT = Color(0xFFB85A77)
private val COLOR_RADISH_RED = Color(0xFFC94B57)
private val COLOR_CREAM_ROOT = Color(0xFFEDE4D2)
private val COLOR_TURNIP_PURPLE = Color(0xFF9C6F9E)
private val COLOR_GINGER_OCHRE = Color(0xFFC59B62)
private val COLOR_GINGER_DARK = Color(0xFF977242)
private val COLOR_CABBAGE_OUTER = Color(0xFF5A825B)
private val COLOR_CABBAGE_INNER = Color(0xFF95B88E)
private val COLOR_KALE_DEEP = Color(0xFF35593E)
private val COLOR_KALE_VEIN = Color(0xFF7FA381)
private val COLOR_CELERY_GREEN = Color(0xFF7EA261)
private val COLOR_CELERY_PALE = Color(0xFFB8D19A)
private val COLOR_LEEK_WHITE = Color(0xFFE8E4D8)
private val COLOR_BEAN_BROWN = Color(0xFF8B583E)
private val COLOR_BEAN_POD = Color(0xFF6B9355)
private val COLOR_MINT_BRIGHT = Color(0xFF559672)
private val COLOR_MINT_LIGHT = Color(0xFFA2D2B4)
private val COLOR_ROSEMARY_SAGE = Color(0xFF648269)
private val COLOR_ROSEMARY_WOOD = Color(0xFF7A634C)
private val COLOR_PARSLEY_GREEN = Color(0xFF4F8149)
private val COLOR_LAVENDER_PURPLE = Color(0xFF8266A8)
private val COLOR_LAVENDER_SOFT = Color(0xFFB29AD0)
private val COLOR_CITRUS_ORANGE = Color(0xFFE39A38)
private val COLOR_CITRUS_HIGHLIGHT = Color(0xFFF5C978)
private val COLOR_GRAPE_PURPLE = Color(0xFF6F487A)
private val COLOR_GRAPE_LIGHT = Color(0xFF9C75A6)
private val COLOR_LEAF_MEDIUM_EX = Color(0xFF4A6B53)
private val COLOR_LEAF_BRIGHT_EX = Color(0xFF638864)
private val COLOR_LEAF_LIGHT_EX = Color(0xFF93B38F)
private val COLOR_LEAF_PALE_EX = Color(0xFFB7CEB1)
private val COLOR_STEM_DARK_EX = Color(0xFF2D4C35)

internal val EXTRA_PLANT_DRAWERS: Map<PlantIconKind, DrawScope.(Offset, Float) -> Unit> =
    mapOf(
        PlantIconKind.CHILI_PEPPER to DrawScope::drawChiliPepper,
        PlantIconKind.EGGPLANT to DrawScope::drawEggplant,
        PlantIconKind.PUMPKIN to DrawScope::drawPumpkin,
        PlantIconKind.CORN to DrawScope::drawCorn,
        PlantIconKind.POTATO to DrawScope::drawPotato,
        PlantIconKind.BEETROOT to DrawScope::drawBeetroot,
        PlantIconKind.RADISH to DrawScope::drawRadish,
        PlantIconKind.TURNIP to DrawScope::drawTurnip,
        PlantIconKind.GINGER to DrawScope::drawGinger,
        PlantIconKind.CABBAGE to DrawScope::drawCabbage,
        PlantIconKind.KALE to DrawScope::drawKale,
        PlantIconKind.CELERY to DrawScope::drawCelery,
        PlantIconKind.LEEK to DrawScope::drawLeek,
        PlantIconKind.BEAN to DrawScope::drawBean,
        PlantIconKind.MINT to DrawScope::drawMint,
        PlantIconKind.ROSEMARY to DrawScope::drawRosemary,
        PlantIconKind.PARSLEY to DrawScope::drawParsley,
        PlantIconKind.LAVENDER to DrawScope::drawLavender,
        PlantIconKind.CITRUS to DrawScope::drawCitrus,
        PlantIconKind.GRAPE to DrawScope::drawGrape,
    )

private fun DrawScope.drawChiliPepper(
    c: Offset,
    r: Float,
) {
    val body =
        borrowScratchPathForExtra().apply {
            moveTo(c.x - r * 0.16f, c.y - r * 0.34f)
            quadraticTo(c.x + r * 0.48f, c.y - r * 0.12f, c.x + r * 0.28f, c.y + r * 0.42f)
            quadraticTo(c.x + r * 0.08f, c.y + r * 0.80f, c.x - r * 0.56f, c.y + r * 0.72f)
            quadraticTo(c.x - r * 0.08f, c.y + r * 0.38f, c.x - r * 0.18f, c.y - r * 0.08f)
            close()
        }
    drawPath(body, COLOR_CHILI_RED)
    drawLine(
        color = COLOR_CHILI_SHINE,
        start = Offset(c.x + r * 0.08f, c.y - r * 0.10f),
        end = Offset(c.x + r * 0.08f, c.y + r * 0.28f),
        strokeWidth = r * 0.11f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = COLOR_STEM_DARK_EX,
        start = Offset(c.x - r * 0.12f, c.y - r * 0.32f),
        end = Offset(c.x - r * 0.36f, c.y - r * 0.80f),
        strokeWidth = r * 0.16f,
        cap = StrokeCap.Round,
    )
    drawCircle(COLOR_LEAF_MEDIUM_EX, r * 0.16f, Offset(c.x - r * 0.14f, c.y - r * 0.28f))
}

private fun DrawScope.drawEggplant(
    c: Offset,
    r: Float,
) {
    val body =
        borrowScratchPathForExtra().apply {
            moveTo(c.x, c.y - r * 0.38f)
            cubicTo(c.x + r * 0.50f, c.y - r * 0.28f, c.x + r * 0.64f, c.y + r * 0.38f, c.x + r * 0.24f, c.y + r * 0.74f)
            cubicTo(c.x - r * 0.18f, c.y + r * 0.96f, c.x - r * 0.62f, c.y + r * 0.50f, c.x - r * 0.36f, c.y - r * 0.02f)
            close()
        }
    drawPath(body, COLOR_EGGPLANT_PURPLE)
    drawOval(
        color = COLOR_EGGPLANT_HIGHLIGHT,
        topLeft = Offset(c.x - r * 0.22f, c.y + r * 0.04f),
        size = Size(r * 0.20f, r * 0.44f),
    )
    val calyx =
        borrowScratchPathForExtra().apply {
            moveTo(c.x - r * 0.38f, c.y - r * 0.14f)
            lineTo(c.x - r * 0.12f, c.y - r * 0.52f)
            lineTo(c.x + r * 0.28f, c.y - r * 0.42f)
            lineTo(c.x + r * 0.36f, c.y - r * 0.08f)
            lineTo(c.x, c.y - r * 0.24f)
            close()
        }
    drawPath(calyx, COLOR_LEAF_MEDIUM_EX)
    drawLine(
        color = COLOR_STEM_DARK_EX,
        start = Offset(c.x, c.y - r * 0.46f),
        end = Offset(c.x + r * 0.10f, c.y - r * 0.84f),
        strokeWidth = r * 0.16f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawPumpkin(
    c: Offset,
    r: Float,
) {
    drawOval(COLOR_PUMPKIN_ORANGE, Offset(c.x - r * 0.84f, c.y - r * 0.32f), Size(r * 0.72f, r * 1.04f))
    drawOval(COLOR_PUMPKIN_ORANGE, Offset(c.x + r * 0.12f, c.y - r * 0.32f), Size(r * 0.72f, r * 1.04f))
    drawOval(COLOR_PUMPKIN_RIB, Offset(c.x - r * 0.48f, c.y - r * 0.34f), Size(r * 0.96f, r * 1.08f))
    drawOval(COLOR_PUMPKIN_ORANGE, Offset(c.x - r * 0.38f, c.y - r * 0.34f), Size(r * 0.76f, r * 1.08f))
    drawLine(
        color = COLOR_STEM_DARK_EX,
        start = Offset(c.x, c.y - r * 0.32f),
        end = Offset(c.x + r * 0.12f, c.y - r * 0.78f),
        strokeWidth = r * 0.20f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawCorn(
    c: Offset,
    r: Float,
) {
    drawOval(COLOR_CORN_GOLD, Offset(c.x - r * 0.34f, c.y - r * 0.74f), Size(r * 0.68f, r * 1.28f))
    val kernelR = r * 0.09f
    for (row in 0..3) {
        val y = c.y - r * 0.48f + row * r * 0.26f
        drawCircle(COLOR_CORN_KERNEL, kernelR, Offset(c.x - r * 0.12f, y))
        drawCircle(COLOR_CORN_KERNEL, kernelR, Offset(c.x + r * 0.12f, y))
    }
    drawLeafOvalExtra(Offset(c.x - r * 0.70f, c.y - r * 0.12f), Offset(c.x - r * 0.06f, c.y + r * 0.80f), r * 0.26f, COLOR_LEAF_BRIGHT_EX)
    drawLeafOvalExtra(Offset(c.x + r * 0.70f, c.y - r * 0.12f), Offset(c.x + r * 0.06f, c.y + r * 0.80f), r * 0.26f, COLOR_LEAF_MEDIUM_EX)
}

private fun DrawScope.drawPotato(
    c: Offset,
    r: Float,
) {
    drawOval(COLOR_POTATO_TAN, Offset(c.x - r * 0.72f, c.y - r * 0.44f), Size(r * 1.44f, r * 0.96f))
    drawCircle(COLOR_POTATO_SPOT, r * 0.09f, Offset(c.x - r * 0.30f, c.y - r * 0.10f))
    drawCircle(COLOR_POTATO_SPOT, r * 0.07f, Offset(c.x + r * 0.26f, c.y - r * 0.14f))
    drawCircle(COLOR_POTATO_SPOT, r * 0.08f, Offset(c.x + r * 0.08f, c.y + r * 0.22f))
    drawCircle(COLOR_POTATO_SPOT, r * 0.06f, Offset(c.x - r * 0.18f, c.y + r * 0.26f))
}

private fun DrawScope.drawBeetroot(
    c: Offset,
    r: Float,
) {
    val bulbCenter = Offset(c.x, c.y + r * 0.24f)
    drawCircle(COLOR_BEET_MAGENTA, r * 0.56f, bulbCenter)
    drawCircle(COLOR_BEET_LIGHT, r * 0.16f, Offset(bulbCenter.x - r * 0.20f, bulbCenter.y - r * 0.16f))
    drawLine(COLOR_BEET_MAGENTA, Offset(c.x, c.y + r * 0.68f), Offset(c.x, c.y + r * 0.92f), r * 0.10f, StrokeCap.Round)
    drawLine(COLOR_BEET_LIGHT, Offset(c.x, c.y - r * 0.26f), Offset(c.x - r * 0.32f, c.y - r * 0.70f), r * 0.12f, StrokeCap.Round)
    drawLine(COLOR_BEET_LIGHT, Offset(c.x, c.y - r * 0.26f), Offset(c.x + r * 0.32f, c.y - r * 0.70f), r * 0.12f, StrokeCap.Round)
    drawCircle(COLOR_LEAF_MEDIUM_EX, r * 0.20f, Offset(c.x - r * 0.36f, c.y - r * 0.70f))
    drawCircle(COLOR_LEAF_BRIGHT_EX, r * 0.22f, Offset(c.x, c.y - r * 0.78f))
    drawCircle(COLOR_LEAF_MEDIUM_EX, r * 0.20f, Offset(c.x + r * 0.36f, c.y - r * 0.70f))
}

private fun DrawScope.drawRadish(
    c: Offset,
    r: Float,
) {
    val center = Offset(c.x, c.y + r * 0.20f)
    drawCircle(COLOR_RADISH_RED, r * 0.52f, center)
    val tip =
        borrowScratchPathForExtra().apply {
            moveTo(c.x - r * 0.42f, c.y + r * 0.46f)
            lineTo(c.x + r * 0.42f, c.y + r * 0.46f)
            lineTo(c.x, c.y + r * 0.90f)
            close()
        }
    drawPath(tip, COLOR_CREAM_ROOT)
    drawLeafOvalExtra(Offset(c.x - r * 0.48f, c.y - r * 0.76f), Offset(c.x, c.y - r * 0.22f), r * 0.22f, COLOR_LEAF_BRIGHT_EX)
    drawLeafOvalExtra(Offset(c.x + r * 0.48f, c.y - r * 0.76f), Offset(c.x, c.y - r * 0.22f), r * 0.22f, COLOR_LEAF_MEDIUM_EX)
}

private fun DrawScope.drawTurnip(
    c: Offset,
    r: Float,
) {
    drawCircle(COLOR_CREAM_ROOT, r * 0.56f, Offset(c.x, c.y + r * 0.24f))
    drawArc(
        color = COLOR_TURNIP_PURPLE,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(c.x - r * 0.56f, c.y - r * 0.32f),
        size = Size(r * 1.12f, r * 1.12f),
    )
    drawLine(COLOR_LEAF_BRIGHT_EX, Offset(c.x, c.y - r * 0.28f), Offset(c.x - r * 0.28f, c.y - r * 0.80f), r * 0.14f, StrokeCap.Round)
    drawLine(COLOR_LEAF_MEDIUM_EX, Offset(c.x, c.y - r * 0.28f), Offset(c.x + r * 0.28f, c.y - r * 0.80f), r * 0.14f, StrokeCap.Round)
    drawLine(COLOR_LEAF_BRIGHT_EX, Offset(c.x, c.y - r * 0.28f), Offset(c.x, c.y - r * 0.88f), r * 0.14f, StrokeCap.Round)
}

private fun DrawScope.drawGinger(
    c: Offset,
    r: Float,
) {
    drawRoundRect(
        color = COLOR_GINGER_OCHRE,
        topLeft = Offset(c.x - r * 0.70f, c.y + r * 0.04f),
        size = Size(r * 1.40f, r * 0.54f),
        cornerRadius = CornerRadius(r * 0.27f, r * 0.27f),
    )
    drawLine(COLOR_GINGER_OCHRE, Offset(c.x - r * 0.30f, c.y + r * 0.16f), Offset(c.x - r * 0.42f, c.y - r * 0.46f), r * 0.34f, StrokeCap.Round)
    drawLine(COLOR_GINGER_OCHRE, Offset(c.x + r * 0.20f, c.y + r * 0.12f), Offset(c.x + r * 0.36f, c.y - r * 0.34f), r * 0.30f, StrokeCap.Round)
    drawLine(COLOR_GINGER_DARK, Offset(c.x - r * 0.14f, c.y + r * 0.12f), Offset(c.x - r * 0.14f, c.y + r * 0.48f), r * 0.08f, StrokeCap.Round)
    drawLine(COLOR_GINGER_DARK, Offset(c.x + r * 0.28f, c.y + r * 0.12f), Offset(c.x + r * 0.28f, c.y + r * 0.48f), r * 0.08f, StrokeCap.Round)
}

private fun DrawScope.drawCabbage(
    c: Offset,
    r: Float,
) {
    drawCircle(COLOR_CABBAGE_OUTER, r * 0.74f, c)
    drawCircle(COLOR_CABBAGE_INNER, r * 0.54f, c)
    drawCircle(COLOR_LEAF_PALE_EX, r * 0.34f, c, style = Stroke(width = r * 0.11f))
    drawArc(
        color = COLOR_CABBAGE_OUTER,
        startAngle = 210f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(c.x - r * 0.52f, c.y - r * 0.52f),
        size = Size(r * 1.04f, r * 1.04f),
        style = Stroke(width = r * 0.10f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawKale(
    c: Offset,
    r: Float,
) {
    drawLeafOvalExtra(Offset(c.x - r * 0.62f, c.y - r * 0.42f), Offset(c.x, c.y + r * 0.54f), r * 0.34f, COLOR_KALE_DEEP)
    drawLeafOvalExtra(Offset(c.x + r * 0.62f, c.y - r * 0.42f), Offset(c.x, c.y + r * 0.54f), r * 0.34f, COLOR_KALE_DEEP)
    drawLeafOvalExtra(Offset(c.x, c.y - r * 0.84f), Offset(c.x, c.y + r * 0.48f), r * 0.38f, COLOR_LEAF_MEDIUM_EX)
    drawLine(COLOR_KALE_VEIN, Offset(c.x, c.y - r * 0.56f), Offset(c.x, c.y + r * 0.84f), r * 0.13f, StrokeCap.Round)
}

private fun DrawScope.drawCelery(
    c: Offset,
    r: Float,
) {
    val base = Offset(c.x, c.y + r * 0.82f)
    drawLine(COLOR_CELERY_PALE, Offset(c.x - r * 0.10f, base.y), Offset(c.x - r * 0.32f, c.y - r * 0.34f), r * 0.22f, StrokeCap.Round)
    drawLine(COLOR_CELERY_GREEN, Offset(c.x, base.y), Offset(c.x, c.y - r * 0.44f), r * 0.24f, StrokeCap.Round)
    drawLine(COLOR_CELERY_PALE, Offset(c.x + r * 0.10f, base.y), Offset(c.x + r * 0.32f, c.y - r * 0.34f), r * 0.22f, StrokeCap.Round)
    drawCircle(COLOR_LEAF_BRIGHT_EX, r * 0.22f, Offset(c.x - r * 0.34f, c.y - r * 0.54f))
    drawCircle(COLOR_LEAF_MEDIUM_EX, r * 0.24f, Offset(c.x, c.y - r * 0.64f))
    drawCircle(COLOR_LEAF_BRIGHT_EX, r * 0.22f, Offset(c.x + r * 0.34f, c.y - r * 0.54f))
}

private fun DrawScope.drawLeek(
    c: Offset,
    r: Float,
) {
    drawLine(COLOR_LEEK_WHITE, Offset(c.x, c.y + r * 0.82f), Offset(c.x, c.y + r * 0.08f), r * 0.40f, StrokeCap.Round)
    drawLine(COLOR_LEAF_BRIGHT_EX, Offset(c.x, c.y + r * 0.10f), Offset(c.x - r * 0.34f, c.y - r * 0.78f), r * 0.18f, StrokeCap.Round)
    drawLine(COLOR_LEAF_MEDIUM_EX, Offset(c.x, c.y + r * 0.10f), Offset(c.x, c.y - r * 0.86f), r * 0.18f, StrokeCap.Round)
    drawLine(COLOR_LEAF_BRIGHT_EX, Offset(c.x, c.y + r * 0.10f), Offset(c.x + r * 0.34f, c.y - r * 0.78f), r * 0.18f, StrokeCap.Round)
}

private fun DrawScope.drawBean(
    c: Offset,
    r: Float,
) {
    val pod =
        borrowScratchPathForExtra().apply {
            moveTo(c.x - r * 0.58f, c.y + r * 0.56f)
            quadraticTo(c.x + r * 0.26f, c.y + r * 0.24f, c.x + r * 0.54f, c.y - r * 0.58f)
        }
    drawPath(pod, COLOR_BEAN_POD, style = Stroke(width = r * 0.44f, cap = StrokeCap.Round))
    drawCircle(COLOR_BEAN_BROWN, r * 0.14f, Offset(c.x - r * 0.24f, c.y + r * 0.38f))
    drawCircle(COLOR_BEAN_BROWN, r * 0.14f, Offset(c.x + r * 0.06f, c.y + r * 0.12f))
    drawCircle(COLOR_BEAN_BROWN, r * 0.14f, Offset(c.x + r * 0.30f, c.y - r * 0.20f))
}

private fun DrawScope.drawMint(
    c: Offset,
    r: Float,
) {
    drawLine(COLOR_STEM_DARK_EX, Offset(c.x, c.y - r * 0.46f), Offset(c.x, c.y + r * 0.86f), r * 0.13f, StrokeCap.Round)
    drawLeafOvalExtra(Offset(c.x - r * 0.74f, c.y + r * 0.14f), Offset(c.x, c.y + r * 0.36f), r * 0.26f, COLOR_MINT_BRIGHT, COLOR_MINT_LIGHT)
    drawLeafOvalExtra(Offset(c.x + r * 0.74f, c.y + r * 0.14f), Offset(c.x, c.y + r * 0.36f), r * 0.26f, COLOR_MINT_BRIGHT, COLOR_MINT_LIGHT)
    drawLeafOvalExtra(Offset(c.x - r * 0.58f, c.y - r * 0.46f), Offset(c.x, c.y - r * 0.02f), r * 0.24f, COLOR_LEAF_MEDIUM_EX, COLOR_MINT_LIGHT)
    drawLeafOvalExtra(Offset(c.x + r * 0.58f, c.y - r * 0.46f), Offset(c.x, c.y - r * 0.02f), r * 0.24f, COLOR_LEAF_MEDIUM_EX, COLOR_MINT_LIGHT)
    drawLeafOvalExtra(Offset(c.x, c.y - r * 0.88f), Offset(c.x, c.y - r * 0.18f), r * 0.22f, COLOR_MINT_BRIGHT, COLOR_MINT_LIGHT)
}

private fun DrawScope.drawRosemary(
    c: Offset,
    r: Float,
) {
    drawLine(COLOR_ROSEMARY_WOOD, Offset(c.x - r * 0.12f, c.y + r * 0.86f), Offset(c.x + r * 0.08f, c.y - r * 0.82f), r * 0.12f, StrokeCap.Round)
    val pairs = listOf(0.50f, 0.16f, -0.18f, -0.50f)
    pairs.forEach { yFactor ->
        val cx = c.x - yFactor * r * 0.10f
        val cy = c.y + yFactor * r
        drawLine(COLOR_ROSEMARY_SAGE, Offset(cx, cy), Offset(cx - r * 0.46f, cy - r * 0.26f), r * 0.11f, StrokeCap.Round)
        drawLine(COLOR_ROSEMARY_SAGE, Offset(cx, cy), Offset(cx + r * 0.46f, cy - r * 0.26f), r * 0.11f, StrokeCap.Round)
    }
}

private fun DrawScope.drawParsley(
    c: Offset,
    r: Float,
) {
    val base = Offset(c.x, c.y + r * 0.82f)
    val centers =
        listOf(
            Offset(c.x - r * 0.36f, c.y - r * 0.18f),
            Offset(c.x + r * 0.36f, c.y - r * 0.18f),
            Offset(c.x, c.y - r * 0.44f),
        )
    centers.forEach { target ->
        drawLine(COLOR_STEM_DARK_EX, base, target, r * 0.11f, StrokeCap.Round)
        drawCircle(COLOR_PARSLEY_GREEN, r * 0.24f, Offset(target.x - r * 0.14f, target.y))
        drawCircle(COLOR_LEAF_BRIGHT_EX, r * 0.22f, Offset(target.x + r * 0.14f, target.y))
        drawCircle(COLOR_PARSLEY_GREEN, r * 0.22f, Offset(target.x, target.y - r * 0.16f))
    }
}

private fun DrawScope.drawLavender(
    c: Offset,
    r: Float,
) {
    drawLine(COLOR_LEAF_MEDIUM_EX, Offset(c.x, c.y + r * 0.86f), Offset(c.x, c.y - r * 0.30f), r * 0.12f, StrokeCap.Round)
    val florets =
        listOf(
            Offset(c.x - r * 0.18f, c.y + r * 0.04f) to COLOR_LAVENDER_PURPLE,
            Offset(c.x + r * 0.18f, c.y + r * 0.04f) to COLOR_LAVENDER_SOFT,
            Offset(c.x - r * 0.16f, c.y - r * 0.26f) to COLOR_LAVENDER_SOFT,
            Offset(c.x + r * 0.16f, c.y - r * 0.26f) to COLOR_LAVENDER_PURPLE,
            Offset(c.x - r * 0.12f, c.y - r * 0.56f) to COLOR_LAVENDER_PURPLE,
            Offset(c.x + r * 0.12f, c.y - r * 0.56f) to COLOR_LAVENDER_SOFT,
            Offset(c.x, c.y - r * 0.78f) to COLOR_LAVENDER_PURPLE,
        )
    florets.forEach { (pt, color) ->
        drawCircle(color, r * 0.16f, pt)
    }
}

private fun DrawScope.drawCitrus(
    c: Offset,
    r: Float,
) {
    val bodyCenter = Offset(c.x, c.y + r * 0.10f)
    drawCircle(COLOR_CITRUS_ORANGE, r * 0.68f, bodyCenter)
    drawCircle(COLOR_CITRUS_HIGHLIGHT, r * 0.18f, Offset(bodyCenter.x - r * 0.24f, bodyCenter.y - r * 0.24f))
    drawLeafOvalExtra(Offset(c.x + r * 0.56f, c.y - r * 0.76f), Offset(c.x + r * 0.04f, c.y - r * 0.52f), r * 0.20f, COLOR_LEAF_MEDIUM_EX)
    drawLine(COLOR_STEM_DARK_EX, Offset(c.x, c.y - r * 0.54f), Offset(c.x, c.y - r * 0.78f), r * 0.13f, StrokeCap.Round)
}

private fun DrawScope.drawGrape(
    c: Offset,
    r: Float,
) {
    drawLine(COLOR_STEM_DARK_EX, Offset(c.x, c.y - r * 0.44f), Offset(c.x, c.y - r * 0.84f), r * 0.13f, StrokeCap.Round)
    drawLeafOvalExtra(Offset(c.x + r * 0.48f, c.y - r * 0.74f), Offset(c.x + r * 0.04f, c.y - r * 0.56f), r * 0.18f, COLOR_LEAF_BRIGHT_EX)
    val berryR = r * 0.22f
    val berries =
        listOf(
            Offset(c.x - r * 0.30f, c.y - r * 0.16f) to COLOR_GRAPE_PURPLE,
            Offset(c.x, c.y - r * 0.16f) to COLOR_GRAPE_LIGHT,
            Offset(c.x + r * 0.30f, c.y - r * 0.16f) to COLOR_GRAPE_PURPLE,
            Offset(c.x - r * 0.16f, c.y + r * 0.20f) to COLOR_GRAPE_LIGHT,
            Offset(c.x + r * 0.16f, c.y + r * 0.20f) to COLOR_GRAPE_PURPLE,
            Offset(c.x, c.y + r * 0.56f) to COLOR_GRAPE_PURPLE,
        )
    berries.forEach { (pt, color) -> drawCircle(color, berryR, pt) }
}

private val extraScratchPath = ThreadLocal.withInitial { androidx.compose.ui.graphics.Path() }

private fun borrowScratchPathForExtra(): androidx.compose.ui.graphics.Path =
    (extraScratchPath.get() ?: androidx.compose.ui.graphics.Path().also(extraScratchPath::set)).apply { reset() }

private fun DrawScope.drawLeafOvalExtra(
    tip: Offset,
    base: Offset,
    width: Float,
    fill: Color,
    vein: Color = COLOR_LEAF_PALE_EX,
) {
    val midX = (tip.x + base.x) * 0.5f
    val midY = (tip.y + base.y) * 0.5f
    val dx = tip.x - base.x
    val dy = tip.y - base.y
    val len = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
    val nx = -dy / len
    val ny = dx / len
    val leafPath =
        borrowScratchPathForExtra().apply {
            moveTo(base.x, base.y)
            quadraticTo(midX + nx * width, midY + ny * width, tip.x, tip.y)
            quadraticTo(midX - nx * width, midY - ny * width, base.x, base.y)
            close()
        }
    drawPath(path = leafPath, color = fill)
    drawLine(
        color = vein,
        start = base,
        end = Offset(base.x + dx * 0.75f, base.y + dy * 0.75f),
        strokeWidth = (width * 0.16f).coerceAtLeast(1f),
        cap = StrokeCap.Round,
    )
}
