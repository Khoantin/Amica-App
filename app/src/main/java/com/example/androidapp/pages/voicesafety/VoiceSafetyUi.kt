package com.example.androidapp.pages.voicesafety

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaShapes
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaInk
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaPeach
import com.example.androidapp.ui.theme.AmicaSurface
import com.example.androidapp.ui.theme.AmicaTeal

// Voice-safety-only pieces. The shared Amica components keep their defaults.

private val VoiceCardShape = RoundedCornerShape(16.dp)

/** Light card with a 1dp outline: teal by default, grey or burnt orange when asked. */
@Composable
internal fun VoiceCard(
    modifier: Modifier = Modifier,
    outline: Color = AmicaTeal,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = VoiceCardShape,
        color = AmicaSurface,
        contentColor = AmicaInk,
        border = BorderStroke(1.dp, outline)
    ) {
        Column(
            modifier = Modifier.padding(AmicaDimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
internal fun VoiceCardTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = AmicaText.CardTitle, modifier = modifier.semantics { heading() })
}

/** Phrase status, worked out from the field and what's saved. */
internal enum class PhraseState(val label: String) {
    SAVED("Saved"), NOT_SET("Not set"), UNSAVED("Unsaved changes")
}

@Composable
internal fun PhraseStateChip(state: PhraseState) {
    val (fill, ink) = when (state) {
        PhraseState.SAVED -> AmicaTeal.copy(alpha = 0.12f) to AmicaTeal
        PhraseState.NOT_SET -> AmicaMutedInk.copy(alpha = 0.12f) to AmicaMutedInk
        // Amber stand-in: no amber token exists, so a warm peach with burnt-orange ink.
        PhraseState.UNSAVED -> AmicaPeach to AmicaBurntOrange
    }
    Surface(shape = CircleShape, color = fill, contentColor = ink) {
        Text(
            text = state.label,
            style = AmicaText.Caption,
            color = ink,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

internal enum class MessageTone { SUCCESS, ERROR, NEUTRAL, WORKING }

/**
 * Small tinted box, read politely by screen readers when it changes. Used
 * for one phrase's test result and for page-level messages.
 */
@Composable
internal fun VoiceMessageBox(text: String, tone: MessageTone, modifier: Modifier = Modifier) {
    val accent = when (tone) {
        MessageTone.SUCCESS -> AmicaTeal
        MessageTone.ERROR -> AmicaBurntOrange
        MessageTone.NEUTRAL, MessageTone.WORKING -> AmicaMutedInk
    }
    val icon: ImageVector? = when (tone) {
        MessageTone.SUCCESS -> Icons.Outlined.CheckCircle
        MessageTone.ERROR -> Icons.Outlined.ErrorOutline
        MessageTone.NEUTRAL -> Icons.Outlined.Info
        MessageTone.WORKING -> null
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        shape = AmicaShapes.Field,
        color = accent.copy(alpha = 0.12f),
        contentColor = AmicaInk
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 44.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = AmicaTeal,
                    strokeWidth = 2.dp
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(text, style = AmicaText.Body, modifier = Modifier.weight(1f))
        }
    }
}

/** Peach explanation box, or burnt-orange tinted when [warning]. */
@Composable
internal fun VoiceInfoBox(text: String, warning: Boolean = false, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AmicaShapes.Field,
        color = if (warning) AmicaBurntOrange.copy(alpha = 0.12f) else AmicaPeach,
        contentColor = AmicaInk
    ) {
        Row(modifier = Modifier.padding(12.dp)) {
            Icon(
                if (warning) Icons.Outlined.ErrorOutline else Icons.Outlined.Info,
                contentDescription = null,
                tint = if (warning) AmicaBurntOrange else AmicaTeal,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(text, style = AmicaText.Body)
        }
    }
}

/** Outlined pill in teal, or burnt orange for stop and cancel actions. */
@Composable
internal fun VoiceOutlinedButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    color: Color = AmicaTeal,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = AmicaDimens.ControlHeight),
        shape = AmicaShapes.Button,
        border = BorderStroke(1.dp, if (enabled) color else color.copy(alpha = 0.38f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color)
    ) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}
