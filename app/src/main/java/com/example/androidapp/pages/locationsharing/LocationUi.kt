package com.example.androidapp.pages.locationsharing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaShapes
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaInk
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaSurface
import com.example.androidapp.ui.theme.AmicaTeal

// Location-only pieces, used by Share my location and Locations shared with
// me. The shared Amica components keep their defaults.

internal val LocationCardShape = RoundedCornerShape(16.dp)

/** Light card with a 1dp teal outline. */
@Composable
internal fun LocationCard(
    modifier: Modifier = Modifier,
    fill: Color = AmicaSurface,
    padding: Dp = AmicaDimens.CardPadding,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(12.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = LocationCardShape,
        color = fill,
        contentColor = AmicaInk,
        border = BorderStroke(1.dp, AmicaTeal)
    ) {
        Column(
            modifier = Modifier.padding(padding),
            verticalArrangement = verticalArrangement,
            content = content
        )
    }
}

/** Small non-interactive pill. */
@Composable
internal fun LocationChip(
    text: String,
    fill: Color = AmicaTeal.copy(alpha = 0.12f),
    contentColor: Color = AmicaTeal,
    showDot: Boolean = false,
    dotAlpha: Float = 1f
) {
    Surface(shape = CircleShape, color = fill, contentColor = contentColor) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showDot) {
                Box(
                    Modifier
                        .size(8.dp)
                        .alpha(dotAlpha)
                        .background(contentColor, CircleShape)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = AmicaText.Caption,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/** Tinted message. Errors are burnt orange, others teal. */
@Composable
internal fun LocationBanner(text: String, isError: Boolean, modifier: Modifier = Modifier) {
    val accent = if (isError) AmicaBurntOrange else AmicaTeal
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = AmicaShapes.Field,
        color = accent.copy(alpha = 0.12f),
        contentColor = AmicaInk
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = AmicaDimens.MinTouchTarget)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isError) Icons.Outlined.ErrorOutline else Icons.Outlined.Info,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(text = text, style = AmicaText.Body, modifier = Modifier.weight(1f))
        }
    }
}

/** Centred empty or error state inside a card. */
@Composable
internal fun LocationStateCard(
    icon: ImageVector,
    title: String,
    message: String? = null,
    isError: Boolean = false,
    outlined: Boolean = true
) {
    val body: @Composable ColumnScope.() -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .semantics(mergeDescendants = true) { if (isError) liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AmicaIconBlock(icon)
            Text(
                text = title,
                style = AmicaText.CardTitle,
                color = if (isError) AmicaBurntOrange else AmicaTeal,
                textAlign = TextAlign.Center
            )
            if (message != null) {
                Text(message, style = AmicaText.Subtitle, textAlign = TextAlign.Center)
            }
        }
    }
    if (outlined) LocationCard(content = body) else Column(content = body)
}

/** Grey helper line. */
@Composable
internal fun LocationHint(text: String, color: Color = AmicaMutedInk, modifier: Modifier = Modifier) {
    Text(text, style = AmicaText.Caption, color = color, modifier = modifier)
}
