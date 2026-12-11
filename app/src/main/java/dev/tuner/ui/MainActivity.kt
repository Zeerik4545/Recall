package dev.tuner.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tuner.Prefs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        enableEdgeToEdge()
        setContent { TunerTheme { TunerApp() } }
    }
}

/** The app takes its colour from the accent the user picks for the panels. */
@Composable
fun TunerTheme(content: @Composable () -> Unit) {
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val accent = Color(settings.accent)
    val scheme = if (isSystemInDarkTheme()) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color.Black,
            background = Color(0xFF0D0D10),
            surface = Color(0xFF0D0D10),
            surfaceContainer = Color(0xFF17171C),
            surfaceContainerHigh = Color(0xFF202027),
            surfaceContainerHighest = Color(0xFF2A2A32),
            secondaryContainer = accent.copy(alpha = 0.22f),
            onSecondaryContainer = Color.White,
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.Black,
            surfaceContainer = Color(0xFFF1F1F5),
            surfaceContainerHigh = Color(0xFFE9E9EF),
            surfaceContainerHighest = Color(0xFFDFDFE6),
            secondaryContainer = accent.copy(alpha = 0.22f),
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
