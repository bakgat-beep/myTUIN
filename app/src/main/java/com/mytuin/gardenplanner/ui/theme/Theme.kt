package com.mytuin.gardenplanner.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColorScheme =
    lightColorScheme(
        primary = Forest,
        onPrimary = IvorySheet,
        primaryContainer = SoftSageWash,
        onPrimaryContainer = DeepForest,
        secondary = Terracotta,
        onSecondary = IvorySheet,
        secondaryContainer = SandstoneWash,
        onSecondaryContainer = LoamBrown,
        tertiary = Ochre,
        onTertiary = IvorySheet,
        tertiaryContainer = HoneyWash,
        onTertiaryContainer = UmberInk,
        background = WarmWhite,
        onBackground = Charcoal,
        surface = WarmWhite,
        onSurface = Charcoal,
        surfaceVariant = Paper,
        onSurfaceVariant = GraphiteEarth,
        surfaceContainerLowest = IvorySheet,
        surfaceContainerLow = Paper,
        surfaceContainer = LinenPaper,
        surfaceContainerHigh = OatCard,
        surfaceContainerHighest = KraftTan,
        outline = MidStone,
        outlineVariant = Stone,
        error = Clay,
        onError = IvorySheet,
        errorContainer = BlushClay,
        onErrorContainer = DeepRust,
    )

private val DarkColorScheme =
    darkColorScheme(
        primary = DarkSoftFern,
        onPrimary = DarkDeepCanopy,
        primaryContainer = DarkCanopyContainer,
        onPrimaryContainer = SoftSageWash,
        secondary = DarkSoftTerracotta,
        onSecondary = DarkLoamText,
        secondaryContainer = DarkTerracottaContainer,
        onSecondaryContainer = DarkSandstoneText,
        tertiary = DarkWarmStraw,
        onTertiary = DarkUmberText,
        tertiaryContainer = DarkStrawContainer,
        onTertiaryContainer = DarkHoneyText,
        background = DarkSurface,
        onBackground = DarkParchmentText,
        surface = DarkSurface,
        onSurface = DarkParchmentText,
        surfaceVariant = DarkSurfaceVariant,
        onSurfaceVariant = DarkMutedLinen,
        surfaceContainerLowest = DarkSurfaceLowest,
        surfaceContainerLow = DarkSurfaceLow,
        surfaceContainer = DarkSurfaceVariant,
        surfaceContainerHigh = DarkSurfaceHigh,
        surfaceContainerHighest = DarkSurfaceHighest,
        outline = DarkOutline,
        outlineVariant = DarkOutlineVariant,
        error = DarkClayError,
        onError = DarkClayOnError,
        errorContainer = DarkClayContainer,
        onErrorContainer = DarkClayOnContainer,
    )

/**
 * Pressed-paper & soft earthy botanical Material 3 theme supporting
 * both sunlit parchment light mode and evening compost dark mode.
 */
@Composable
fun MyTuinTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity() ?: return@SideEffect
            WindowCompat.getInsetsController(activity.window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MyTuinTypography,
        shapes = MyTuinShapes,
        content = content,
    )
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
