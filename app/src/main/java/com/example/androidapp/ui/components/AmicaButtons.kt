package com.example.androidapp.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaCoralDark
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme

// Buttons use a minimum height, not a fixed one, so long labels and large
// font sizes wrap instead of being cut off.

/** Dark teal pill. The main action on a screen. */
@Composable
fun AmicaPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    AmicaPrimaryButton(onClick, modifier, enabled) {
        ButtonIcon(icon)
        Text(text = text, textAlign = TextAlign.Center)
    }
}

/** Slot version, for buttons whose content is more than a label. */
@Composable
fun AmicaPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    FilledPill(onClick, modifier, enabled, AmicaTeal, content)
}

/** Dark coral pill for actions that delete, remove or disconnect. */
@Composable
fun AmicaDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    AmicaDangerButton(onClick, modifier, enabled) {
        ButtonIcon(icon)
        Text(text = text, textAlign = TextAlign.Center)
    }
}

@Composable
fun AmicaDangerButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    FilledPill(onClick, modifier, enabled, AmicaCoralDark, content)
}

/**
 * Emergency pill in Amica orange; white text on it is 5.5:1. Coral is kept for
 * Quick Exit. Taller than other buttons so it is easy to hit.
 */
@Composable
fun AmicaEmergencyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    enabled: Boolean = true,
    icon: ImageVector? = null,
    minHeight: Dp = 64.dp
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = minHeight),
        shape = AmicaShapes.Button,
        colors = ButtonDefaults.buttonColors(
            containerColor = AmicaBurntOrange,
            contentColor = Color.White
        ),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
        }
        Text(
            text = text,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FilledPill(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    color: Color,
    content: @Composable RowScope.() -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = AmicaDimens.ControlHeight),
        shape = AmicaShapes.Button,
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = Color.White,
            disabledContainerColor = color.copy(alpha = 0.45f),
            disabledContentColor = Color.White
        ),
        contentPadding = PillPadding
    ) {
        ProvideTextStyle(ButtonText) { content() }
    }
}

/** Outlined pill. The secondary action on a screen. */
@Composable
fun AmicaSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    enabled: Boolean = true,
    icon: ImageVector? = null,
    contentColor: Color = AmicaTeal
) {
    AmicaSecondaryButton(onClick, modifier, enabled, contentColor) {
        ButtonIcon(icon)
        Text(text = text, textAlign = TextAlign.Center)
    }
}

@Composable
fun AmicaSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = AmicaTeal,
    content: @Composable RowScope.() -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = AmicaDimens.ControlHeight),
        shape = AmicaShapes.Button,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
        contentPadding = PillPadding
    ) {
        ProvideTextStyle(ButtonText.copy(fontSize = 16.sp)) { content() }
    }
}

/** Low-emphasis action, and the buttons in a dialog. */
@Composable
fun AmicaTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = AmicaTeal
) {
    AmicaTextButton(onClick, modifier, enabled, contentColor) { Text(text) }
}

@Composable
fun AmicaTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = AmicaTeal,
    content: @Composable RowScope.() -> Unit
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = AmicaDimens.MinTouchTarget),
        colors = ButtonDefaults.textButtonColors(contentColor = contentColor)
    ) {
        ProvideTextStyle(ButtonText.copy(fontSize = 15.sp)) { content() }
    }
}

private val ButtonText = TextStyle(
    fontSize = 17.sp,
    lineHeight = 22.sp,
    fontWeight = FontWeight.SemiBold,
    textAlign = TextAlign.Center
)

private val PillPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)

@Composable
private fun ButtonIcon(icon: ImageVector?) {
    if (icon != null) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF7F3, widthDp = 412)
@Composable
private fun AmicaButtonsPreview() {
    AndroidAppTheme {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AmicaPrimaryButton("Continue", onClick = {})
            AmicaPrimaryButton("Saving...", onClick = {}, enabled = false)
            AmicaSecondaryButton("Create account", onClick = {})
            AmicaDangerButton("Delete", onClick = {})
            AmicaEmergencyButton("Emergency", onClick = {}, icon = Icons.Outlined.WarningAmber)
            AmicaTextButton("Cancel", onClick = {})
        }
    }
}
