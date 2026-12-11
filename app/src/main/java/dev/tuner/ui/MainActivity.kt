package dev.tuner.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tuner.Prefs
import dev.tuner.WALLPAPER_ACCENT

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        enableEdgeToEdge()
        setContent { RecallTheme { TunerApp() } }
    }
}

/**
 * Material 3 Expressive: wallpaper colours (Material You) by default, or a full tonal scheme
 * built from the accent the user picks, plus the springy expressive motion.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RecallTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val dark = isSystemInDarkTheme()
    val scheme = remember(settings.accent, dark) {
        when {
            settings.accent == WALLPAPER_ACCENT && dark -> dynamicDarkColorScheme(context)
            settings.accent == WALLPAPER_ACCENT -> dynamicLightColorScheme(context)
            else -> seededScheme(settings.accent, dark)
        }
    }
    MaterialExpressiveTheme(colorScheme = scheme, motionScheme = MotionScheme.expressive(), content = content)
}

/** A colour with the seed's hue, at the given saturation and lightness (0–1). */
private fun tone(seed: Int, lightness: Float, saturation: Float? = null, hueShift: Float = 0f): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seed, hsl)
    hsl[0] = (hsl[0] + hueShift + 360f) % 360f
    if (saturation != null) hsl[1] = saturation else hsl[1] = hsl[1].coerceAtMost(0.85f)
    hsl[2] = lightness
    return Color(ColorUtils.HSLToColor(hsl))
}

/** Roughly what Material's tonal palettes give, without the colour-utilities library. */
private fun seededScheme(seed: Int, dark: Boolean): ColorScheme = if (dark) {
    darkColorScheme(
        primary = tone(seed, 0.78f),
        onPrimary = tone(seed, 0.16f),
        primaryContainer = tone(seed, 0.30f),
        onPrimaryContainer = tone(seed, 0.90f),
        secondary = tone(seed, 0.78f, 0.25f),
        onSecondary = tone(seed, 0.16f, 0.25f),
        secondaryContainer = tone(seed, 0.26f, 0.25f),
        onSecondaryContainer = tone(seed, 0.90f, 0.30f),
        tertiary = tone(seed, 0.78f, 0.45f, 60f),
        onTertiary = tone(seed, 0.16f, 0.45f, 60f),
        tertiaryContainer = tone(seed, 0.30f, 0.40f, 60f),
        onTertiaryContainer = tone(seed, 0.90f, 0.45f, 60f),
        background = tone(seed, 0.06f, 0.10f),
        surface = tone(seed, 0.06f, 0.10f),
        surfaceDim = tone(seed, 0.06f, 0.10f),
        surfaceBright = tone(seed, 0.22f, 0.08f),
        surfaceContainerLowest = tone(seed, 0.04f, 0.10f),
        surfaceContainerLow = tone(seed, 0.09f, 0.10f),
        surfaceContainer = tone(seed, 0.11f, 0.10f),
        surfaceContainerHigh = tone(seed, 0.15f, 0.09f),
        surfaceContainerHighest = tone(seed, 0.19f, 0.08f),
        surfaceVariant = tone(seed, 0.19f, 0.10f),
        onSurface = tone(seed, 0.91f, 0.10f),
        onSurfaceVariant = tone(seed, 0.78f, 0.10f),
        outline = tone(seed, 0.55f, 0.08f),
        outlineVariant = tone(seed, 0.28f, 0.08f),
    )
} else {
    lightColorScheme(
        primary = tone(seed, 0.40f),
        onPrimary = Color.White,
        primaryContainer = tone(seed, 0.88f),
        onPrimaryContainer = tone(seed, 0.18f),
        secondary = tone(seed, 0.40f, 0.20f),
        onSecondary = Color.White,
        secondaryContainer = tone(seed, 0.88f, 0.35f),
        onSecondaryContainer = tone(seed, 0.18f, 0.30f),
        tertiary = tone(seed, 0.40f, 0.40f, 60f),
        onTertiary = Color.White,
        tertiaryContainer = tone(seed, 0.88f, 0.55f, 60f),
        onTertiaryContainer = tone(seed, 0.18f, 0.45f, 60f),
        background = tone(seed, 0.98f, 0.30f),
        surface = tone(seed, 0.98f, 0.30f),
        surfaceDim = tone(seed, 0.86f, 0.12f),
        surfaceBright = tone(seed, 0.98f, 0.30f),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = tone(seed, 0.96f, 0.25f),
        surfaceContainer = tone(seed, 0.94f, 0.22f),
        surfaceContainerHigh = tone(seed, 0.92f, 0.18f),
        surfaceContainerHighest = tone(seed, 0.90f, 0.15f),
        surfaceVariant = tone(seed, 0.90f, 0.15f),
        onSurface = tone(seed, 0.11f, 0.10f),
        onSurfaceVariant = tone(seed, 0.30f, 0.10f),
        outline = tone(seed, 0.48f, 0.08f),
        outlineVariant = tone(seed, 0.80f, 0.10f),
    )
}

/** Keeps the old name working for anything that still calls it. */
@Composable
fun TunerTheme(content: @Composable () -> Unit) = RecallTheme(content)

@Suppress("unused")
private fun Color.argb() = toArgb()
