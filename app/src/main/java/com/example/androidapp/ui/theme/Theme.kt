package com.example.androidapp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AmicaLightColorScheme = lightColorScheme(
    primary = AmicaTeal,
    onPrimary = Color.White,

    primaryContainer = Color(0xFFD9E7E4),
    onPrimaryContainer = AmicaInk,

    secondary = AmicaCoral,
    onSecondary = Color.White,

    secondaryContainer = Color(0xFFFFDAD0),
    onSecondaryContainer = Color(0xFF3C0A00),

    tertiary = AmicaBurntOrange,

    background = AmicaCream,
    onBackground = AmicaInk,

    surface = AmicaCream,
    onSurface = AmicaInk,

    surfaceVariant = AmicaSurface,
    onSurfaceVariant = AmicaMutedInk,

    error = AmicaCoralDark,
    onError = Color.White
)

private val AmicaDarkColorScheme = darkColorScheme(
    primary = Color(0xFFA7CDC6),
    onPrimary = Color(0xFF0C2926),

    secondary = Color(0xFFFFB5A4),
    onSecondary = Color(0xFF5A1608),

    background = Color(0xFF102724),
    onBackground = Color.White,

    surface = Color(0xFF173330),
    onSurface = Color.White
)

@Composable
fun AndroidAppTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme =
        if (darkTheme) {
            AmicaDarkColorScheme
        } else {
            AmicaLightColorScheme
        }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}