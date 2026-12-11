package dev.tuner.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.tuner.R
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
    MaterialExpressiveTheme(
        colorScheme = scheme, motionScheme = MotionScheme.expressive(), typography = RecallType, content = content,
    )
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

// ---------- Type: Google Sans Flex, the font Material 3 Expressive is drawn in ----------

@OptIn(ExperimentalTextApi::class)
private fun flex(weight: Int, width: Float, round: Float) = Font(
    R.font.google_sans_flex, FontWeight(weight),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight), FontVariation.width(width), FontVariation.Setting("ROND", round),
    ),
)

/** Big, rounded and a little wide: for display, headline and emphasized titles. */
private val Chunky = FontFamily((300..900 step 100).map { flex(it, 108f, 100f) })

/** Calmer for reading. */
private val Reading = FontFamily((300..800 step 100).map { flex(it, 100f, 30f) })

private val RecallType: Typography = Typography().let { t ->
    fun TextStyle.chunky(w: Int, size: Int? = null) =
        copy(fontFamily = Chunky, fontWeight = FontWeight(w), fontSize = size?.sp ?: fontSize, letterSpacing = 0.sp)
    fun TextStyle.read(w: Int = 400) = copy(fontFamily = Reading, fontWeight = FontWeight(w))
    Typography(
        displayLarge = t.displayLarge.chunky(500), displayMedium = t.displayMedium.chunky(500), displaySmall = t.displaySmall.chunky(500),
        headlineLarge = t.headlineLarge.chunky(500), headlineMedium = t.headlineMedium.chunky(500), headlineSmall = t.headlineSmall.chunky(500),
        titleLarge = t.titleLarge.chunky(500), titleMedium = t.titleMedium.read(500), titleSmall = t.titleSmall.read(500),
        bodyLarge = t.bodyLarge.read(), bodyMedium = t.bodyMedium.read(), bodySmall = t.bodySmall.read(),
        labelLarge = t.labelLarge.read(600), labelMedium = t.labelMedium.read(600), labelSmall = t.labelSmall.read(600),
        displayLargeEmphasized = t.displayLargeEmphasized.chunky(800), displayMediumEmphasized = t.displayMediumEmphasized.chunky(800),
        displaySmallEmphasized = t.displaySmallEmphasized.chunky(800),
        headlineLargeEmphasized = t.headlineLargeEmphasized.chunky(750), headlineMediumEmphasized = t.headlineMediumEmphasized.chunky(750),
        headlineSmallEmphasized = t.headlineSmallEmphasized.chunky(750),
        titleLargeEmphasized = t.titleLargeEmphasized.chunky(700), titleMediumEmphasized = t.titleMediumEmphasized.chunky(700),
        titleSmallEmphasized = t.titleSmallEmphasized.chunky(700),
        bodyLargeEmphasized = t.bodyLargeEmphasized.read(600), bodyMediumEmphasized = t.bodyMediumEmphasized.read(600),
        bodySmallEmphasized = t.bodySmallEmphasized.read(600),
        labelLargeEmphasized = t.labelLargeEmphasized.chunky(700), labelMediumEmphasized = t.labelMediumEmphasized.chunky(700),
        labelSmallEmphasized = t.labelSmallEmphasized.chunky(700),
    )
}

/** Keeps the old name working for anything that still calls it. */
@Composable
fun TunerTheme(content: @Composable () -> Unit) = RecallTheme(content)

@Suppress("unused")
private fun Color.argb() = toArgb()
