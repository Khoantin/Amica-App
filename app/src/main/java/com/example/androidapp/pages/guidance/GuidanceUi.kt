package com.example.androidapp.pages.guidance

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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.data.EmergencyGuideContent
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaShapes
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaInk
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaPeach
import com.example.androidapp.ui.theme.AmicaSurface
import com.example.androidapp.ui.theme.AmicaTeal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Guidance-only pieces, used by the reader and admin pages. The shared Amica
// components keep their defaults.

internal val GuideCardShape = RoundedCornerShape(16.dp)

/** "Nov 24, 2026" */
internal fun guideDate(millis: Long): String =
    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))

/** Light card with a 1dp outline (teal by default). */
@Composable
internal fun GuideCard(
    modifier: Modifier = Modifier,
    outline: Color = AmicaTeal,
    fill: Color = AmicaSurface,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(10.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = GuideCardShape,
        color = fill,
        contentColor = AmicaInk,
        border = BorderStroke(1.dp, outline)
    ) {
        Column(
            modifier = Modifier.padding(AmicaDimens.CardPadding),
            verticalArrangement = verticalArrangement,
            content = content
        )
    }
}

/** Small non-interactive pill. */
@Composable
internal fun GuideChip(
    text: String,
    fill: Color = AmicaTeal.copy(alpha = 0.12f),
    ink: Color = AmicaTeal
) {
    Surface(shape = CircleShape, color = fill, contentColor = ink) {
        Text(
            text = text,
            style = AmicaText.Caption,
            color = ink,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

/**
 * Tinted message: burnt orange for errors, teal otherwise. Optional close
 * button and one text action.
 */
@Composable
internal fun GuideBanner(
    text: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val accent = if (isError) AmicaBurntOrange else AmicaTeal
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = AmicaShapes.Field,
        color = accent.copy(alpha = 0.12f),
        contentColor = AmicaInk
    ) {
        Column(Modifier.padding(start = 12.dp, end = if (onDismiss == null) 12.dp else 0.dp)) {
            Row(
                modifier = Modifier.heightIn(min = AmicaDimens.MinTouchTarget),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isError) Icons.Outlined.ErrorOutline else Icons.Outlined.Info,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = text,
                    style = AmicaText.Body,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 10.dp)
                )
                if (onDismiss != null) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Dismiss message", tint = AmicaTeal)
                    }
                }
            }
            if (actionLabel != null && onAction != null) {
                AmicaTextButton(onClick = onAction, modifier = Modifier.padding(start = 18.dp)) {
                    Text(actionLabel)
                }
            }
        }
    }
}

/** Slim teal progress line with a caption. */
@Composable
internal fun GuideProgressLine(text: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth(),
            color = AmicaTeal,
            trackColor = AmicaPeach
        )
        Text(text, style = AmicaText.Caption)
    }
}

/** Centred empty or error state in a card, with an optional action. */
@Composable
internal fun GuideStateCard(
    icon: ImageVector,
    title: String,
    message: String? = null,
    isError: Boolean = false,
    action: (@Composable () -> Unit)? = null
) {
    GuideCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .semantics(mergeDescendants = false) { if (isError) liveRegion = LiveRegionMode.Polite },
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
            action?.invoke()
        }
    }
}

/** Outlined pill, teal or burnt orange. */
@Composable
internal fun GuideOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = AmicaTeal
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = AmicaDimens.MinTouchTarget),
        shape = AmicaShapes.Button,
        border = BorderStroke(1.dp, if (enabled) color else color.copy(alpha = 0.38f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color)
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

/** One row of mutually exclusive options, read as a radio group. */
@Composable
internal fun GuideSegmentedControl(
    options: List<Pair<String, String>>,
    selected: String,
    enabled: Boolean,
    onSelect: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = AmicaShapes.Button,
        color = AmicaSurface,
        border = BorderStroke(1.dp, AmicaTeal)
    ) {
        Row(
            modifier = Modifier
                .padding(4.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { (value, label) ->
                val isSelected = selected == value
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .background(if (isSelected) AmicaTeal else Color.Transparent, AmicaShapes.Button)
                        .selectable(
                            selected = isSelected,
                            enabled = enabled,
                            role = Role.RadioButton,
                            onClick = { onSelect(value) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = AmicaText.Label,
                        color = if (isSelected) Color.White else AmicaTeal,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------
// GUIDE BODY (readers see this; the admin preview shows the same thing)
// ---------------------------------------------------------

private val GuideHeading = AmicaText.Title.copy(fontSize = 24.sp, lineHeight = 30.sp)

/**
 * The guide as readers see it. The admin preview draws exactly this, so
 * publishing shows what readers will get.
 */
@Composable
internal fun GuidancePreview(content: EmergencyGuideContent, reviewedLine: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = content.title.ifBlank { "Untitled guide" },
                style = GuideHeading,
                modifier = Modifier.semantics { heading() }
            )
            if (reviewedLine != null) {
                Text(reviewedLine, style = AmicaText.Caption)
            }
        }

        GuideCard(outline = AmicaMutedInk.copy(alpha = 0.5f)) {
            if (content.summary.isBlank()) {
                Text("Summary not added yet.", style = AmicaText.Body, color = AmicaMutedInk)
            } else {
                Text(content.summary, style = AmicaText.Body)
            }
        }

        Text("Steps", style = AmicaText.Section, modifier = Modifier.semantics { heading() })

        if (content.steps.isEmpty()) {
            Text("No steps added yet.", style = AmicaText.Body, color = AmicaMutedInk)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                content.steps.forEachIndexed { index, step ->
                    GuideStep(number = index + 1, text = step)
                }
            }
        }

        GuideCard(outline = AmicaPeach, fill = AmicaPeach) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Practice example",
                    style = AmicaText.CardTitle,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() }
                )
                GuideChip("Fictional", fill = AmicaSurface)
            }
            if (content.practiceScenario.isBlank()) {
                Text("Practice example not added yet.", style = AmicaText.Body, color = AmicaMutedInk)
            } else {
                Text(content.practiceScenario, style = AmicaText.Body)
            }
        }

        Text(
            "Reading this guide doesn't send an alert or contact anyone.",
            style = AmicaText.Caption,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun GuideStep(number: Int, text: String) {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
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
        Spacer(Modifier.width(12.dp))
        Text(text, style = AmicaText.Body, modifier = Modifier.padding(top = 3.dp))
    }
}
