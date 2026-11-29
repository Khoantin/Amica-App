package com.example.androidapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.androidapp.ui.theme.AmicaCoral
import com.example.androidapp.ui.theme.AmicaCoralDark
import com.example.androidapp.ui.theme.AmicaInk
import com.example.androidapp.ui.theme.AmicaPeach
import com.example.androidapp.ui.theme.AmicaSurface
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme

/** Rounded light card with a hairline border. Tappable when [onClick] is set. */
@Composable
fun AmicaCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(8.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    AmicaCardSurface(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        enabled = enabled,
        selected = selected
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AmicaDimens.CardPadding),
            verticalArrangement = verticalArrangement,
            content = content
        )
    }
}

/** The card without its padding, for content that lays itself out. */
@Composable
fun AmicaCardSurface(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = CardDefaults.cardColors(
        containerColor = if (selected) AmicaPeach else AmicaSurface,
        contentColor = AmicaInk,
        disabledContainerColor = AmicaSurface,
        disabledContentColor = AmicaInk.copy(alpha = 0.5f)
    )
    val border = if (selected) {
        BorderStroke(1.dp, AmicaCoral.copy(alpha = 0.45f))
    } else {
        AmicaHairline
    }

    if (onClick != null) {
        Card(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            shape = AmicaShapes.Card,
            colors = colors,
            border = border,
            content = content
        )
    } else {
        Card(
            modifier = modifier,
            shape = AmicaShapes.Card,
            colors = colors,
            border = border,
            content = content
        )
    }
}

/** Soft square behind an icon, used on dashboard tiles. */
@Composable
fun AmicaIconBlock(icon: ImageVector, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = AmicaShapes.IconBlock,
        color = AmicaPeach,
        contentColor = AmicaTeal
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier
                .padding(10.dp)
                .size(26.dp)
        )
    }
}

/** Tappable settings-style row with a chevron. */
@Composable
fun AmicaRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth(),
        shape = AmicaShapes.IconBlock,
        color = AmicaSurface,
        border = AmicaHairline
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = AmicaDimens.ControlHeight)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = AmicaText.Label)
                if (subtitle != null) Text(subtitle, style = AmicaText.CardBody)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = AmicaTeal
            )
        }
    }
}

@Composable
fun AmicaErrorText(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = AmicaText.Caption, color = AmicaCoralDark)
}

@Composable
fun AmicaSuccessText(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = AmicaText.Caption, color = AmicaTeal)
}

/** Card shown in place of an empty list. */
@Composable
fun AmicaEmptyCard(text: String, modifier: Modifier = Modifier) {
    AmicaCard(modifier) { Text(text, style = AmicaText.Subtitle) }
}

@Composable
fun AmicaLoading(modifier: Modifier = Modifier, text: String? = null) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator(color = AmicaTeal)
        if (text != null) Text(text, style = AmicaText.Subtitle)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF7F3, widthDp = 412)
@Composable
private fun AmicaCardsPreview() {
    AndroidAppTheme {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AmicaCard(onClick = {}) {
                AmicaIconBlock(Icons.Outlined.EditNote)
                Text("Notes", style = AmicaText.CardTitle)
                Text("Notes and incidents", style = AmicaText.CardBody)
            }
            AmicaCard(selected = true) { Text("Selected", style = AmicaText.CardTitle) }
            AmicaRow("Change passcode", onClick = {})
            AmicaEmptyCard("Nothing here yet.")
            AmicaErrorText("Something went wrong.")
            AmicaLoading(text = "Loading...")
        }
    }
}
