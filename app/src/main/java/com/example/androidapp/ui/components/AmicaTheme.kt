package com.example.androidapp.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.androidapp.ui.theme.AmicaCream
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaPeach
import com.example.androidapp.ui.theme.AmicaSurface
import com.example.androidapp.ui.theme.AmicaTeal

// Text inside buttons, fields and tabs takes its colour from the component,
// so only headings carry a colour of their own.
private fun TextStyle.uncoloured() = copy(color = Color.Unspecified)

private val ScopedTypography = Typography().run {
    copy(
        headlineLarge = AmicaText.Title,
        headlineMedium = AmicaText.Title,
        headlineSmall = AmicaText.DialogTitle,
        titleLarge = AmicaText.Section,
        titleMedium = AmicaText.CardTitle,
        bodyLarge = AmicaText.Body.uncoloured(),
        bodyMedium = AmicaText.Subtitle.uncoloured(),
        bodySmall = AmicaText.Caption.uncoloured()
    )
}

private val ScopedShapes = Shapes(
    extraSmall = AmicaShapes.Field,
    small = AmicaShapes.Field,
    medium = AmicaShapes.Card,
    large = AmicaShapes.Card,
    extraLarge = RoundedCornerShape(24.dp)
)

/**
 * Amica colours, type and shapes for the Material components inside [content].
 *
 * Scoped on purpose: AmicaScreen and the Amica dialogs apply it. It must never
 * wrap a cover or the whole app, because the game cover draws with the app
 * theme and the weather cover inherits its typography.
 */
@Composable
fun AmicaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(
            tertiary = AmicaMutedInk,
            secondaryContainer = AmicaPeach,
            onSecondaryContainer = AmicaTeal,
            surfaceTint = Color.Transparent,
            surfaceBright = AmicaCream,
            surfaceDim = AmicaSurface,
            surfaceContainerLowest = AmicaCream,
            surfaceContainerLow = AmicaCream,
            surfaceContainer = AmicaSurface,
            surfaceContainerHigh = AmicaCream,
            surfaceContainerHighest = AmicaSurface,
            outline = AmicaTeal.copy(alpha = 0.45f),
            outlineVariant = AmicaTeal.copy(alpha = 0.15f)
        ),
        typography = ScopedTypography,
        shapes = ScopedShapes,
        content = content
    )
}
