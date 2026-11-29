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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaShapes
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaInk
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaPeach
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

/** Card heading with a small numbered circle: "1  Who can see it". */
@Composable
internal fun NumberedHeading(number: Int, title: String) {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .background(AmicaTeal, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number.toString(),
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(title, style = AmicaText.CardTitle)
    }
}

/** Small non-interactive pill. */
@Composable
internal fun LocationChip(
    text: String,
    fill: Color = AmicaTeal.copy(alpha = 0.12f),
    contentColor: Color = AmicaTeal,
    showDot: Boolean = false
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

/** Peach box for explanations. */
@Composable
internal fun LocationInfoBox(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AmicaShapes.Field,
        color = AmicaPeach,
        contentColor = AmicaInk
    ) {
        Row(modifier = Modifier.padding(12.dp)) {
            Icon(
                Icons.Outlined.Info,
                contentDescription = null,
                tint = AmicaTeal,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(text, style = AmicaText.CardBody, color = AmicaInk)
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

/** Peach circle with initials. Decorative: the name is always shown next to it. */
@Composable
internal fun InitialsAvatar(name: String, size: Dp = 44.dp, fontSize: TextUnit = 16.sp) {
    Box(
        modifier = Modifier
            .size(size)
            .background(AmicaPeach, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initialsOf(name),
            color = AmicaTeal,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold
        )
    }
}

internal fun initialsOf(name: String): String =
    name.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }

/** Big filled burnt-orange pill, for Stop sharing. */
@Composable
internal fun LocationStopButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp),
        shape = AmicaShapes.Button,
        colors = ButtonDefaults.buttonColors(
            containerColor = AmicaBurntOrange,
            contentColor = Color.White,
            disabledContainerColor = AmicaBurntOrange.copy(alpha = 0.45f),
            disabledContentColor = Color.White
        )
    ) {
        Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

/** Grey helper line. */
@Composable
internal fun LocationHint(text: String, color: Color = AmicaMutedInk, modifier: Modifier = Modifier) {
    Text(text, style = AmicaText.Caption, color = color, modifier = modifier)
}
