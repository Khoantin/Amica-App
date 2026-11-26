package com.example.androidapp.pages.documents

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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.security.PrivacyDialogFocus
import com.example.androidapp.security.trackPrivacyInteraction
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaShapes
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaCream
import com.example.androidapp.ui.theme.AmicaInk
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaPeach
import com.example.androidapp.ui.theme.AmicaSurface
import com.example.androidapp.ui.theme.AmicaTeal

// Shared look for the two document pages. Private to this folder so the
// shared Amica components keep their defaults.

/**
 * The five stored category values. They are saved with each document, so
 * these strings must never change. Only [categoryLabel] may shorten them.
 */
internal val DocumentCategories = listOf(
    "Identification (Passport, License, Birth Cert)",
    "Legal & Protection Orders (Court/Custody)",
    "Financial & Housing (Lease, Deed, Bank)",
    "Incident Reports & Evidence",
    "Security Events"
)

/** Shorter display label. Unknown values are shown as stored. */
internal fun categoryLabel(category: String): String =
    when (category) {
        DocumentCategories[0] -> "Identification"
        DocumentCategories[1] -> "Legal and protection orders"
        DocumentCategories[2] -> "Financial and housing"
        DocumentCategories[3] -> "Incidents and evidence"
        DocumentCategories[4] -> "Security events"
        else -> category
    }

internal fun categoryIcon(category: String): ImageVector =
    when (category) {
        DocumentCategories[0] -> Icons.Outlined.Badge
        DocumentCategories[1] -> Icons.Outlined.Gavel
        DocumentCategories[2] -> Icons.Outlined.Home
        DocumentCategories[3] -> Icons.Outlined.ReportProblem
        DocumentCategories[4] -> Icons.Outlined.Shield
        else -> Icons.Outlined.Description
    }

private val imageExtensions = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")

/** Icon for a file, from the extension of its name. */
internal fun fileTypeIcon(fileName: String): ImageVector {
    val extension = fileName.substringAfterLast('.', "").lowercase()
    return when {
        extension == "pdf" -> Icons.Outlined.PictureAsPdf
        extension in imageExtensions -> Icons.Outlined.Image
        else -> Icons.Outlined.Description
    }
}

private val DocumentCardShape = RoundedCornerShape(16.dp)

/** The dashboard, Notes and Resources card: light fill with a teal outline. */
@Composable
internal fun DocumentsCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(8.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = CardDefaults.cardColors(
        containerColor = AmicaSurface,
        contentColor = AmicaInk,
        disabledContainerColor = AmicaSurface,
        disabledContentColor = AmicaInk
    )
    val border = BorderStroke(1.dp, AmicaTeal)
    val body: @Composable ColumnScope.() -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AmicaDimens.CardPadding),
            verticalArrangement = verticalArrangement,
            content = content
        )
    }

    if (onClick != null) {
        Card(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else 0.5f),
            shape = DocumentCardShape,
            colors = colors,
            border = border,
            content = body
        )
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = DocumentCardShape,
            colors = colors,
            border = border,
            content = body
        )
    }
}

/** Small rounded label. */
@Composable
internal fun DocumentChip(
    text: String,
    modifier: Modifier = Modifier,
    fill: Color = AmicaPeach,
    contentColor: Color = AmicaTeal,
    icon: ImageVector? = null
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = fill,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = text,
                style = AmicaText.Caption,
                color = contentColor,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun CategoryChip(category: String, modifier: Modifier = Modifier) {
    DocumentChip(text = categoryLabel(category), modifier = modifier)
}

/** Tinted message with a close button. Success is teal, errors burnt orange. */
@Composable
internal fun DocumentBanner(
    text: String,
    isError: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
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
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isError) Icons.Outlined.ErrorOutline else Icons.Outlined.CheckCircle,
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
                    .padding(vertical = 8.dp)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Dismiss message",
                    tint = AmicaTeal
                )
            }
        }
    }
}

/** Tinted box for explanations and warnings. */
@Composable
internal fun DocumentInfoBox(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = AmicaShapes.Field,
        color = AmicaPeach,
        contentColor = AmicaInk
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

/** Centred empty or error state with an icon. */
@Composable
internal fun DocumentState(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    action: (@Composable () -> Unit)? = null
) {
    DocumentsCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .semantics { if (isError) liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AmicaIconBlock(icon)
            Text(
                text = text,
                style = if (isError) AmicaText.Body else AmicaText.Subtitle,
                color = if (isError) AmicaBurntOrange else AmicaMutedInk,
                textAlign = TextAlign.Center
            )
            action?.invoke()
        }
    }
}

/** Two-option switch, read out as tabs. */
@Composable
internal fun DocumentTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = AmicaSurface,
        border = BorderStroke(1.dp, AmicaTeal)
    ) {
        Row(
            modifier = Modifier
                .padding(4.dp)
                .selectableGroup()
        ) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .background(
                            color = if (selected) AmicaTeal else Color.Transparent,
                            shape = CircleShape
                        )
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onSelected(index) }
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = AmicaText.Label,
                        color = if (selected) Color.White else AmicaTeal,
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

/**
 * Category picker with an icon per category. The menu registers with the
 * privacy focus guard, as the Notes menus do. Only the label is shortened;
 * [onSelected] always receives the stored value.
 */
@Composable
internal fun DocumentCategoryPicker(
    selected: String,
    onSelected: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxWidth()) {
        Surface(
            onClick = { expanded = true },
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else 0.5f)
                .semantics { role = Role.DropdownList },
            shape = AmicaShapes.Field,
            color = AmicaCream,
            contentColor = AmicaTeal,
            border = BorderStroke(1.dp, AmicaTeal)
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = AmicaDimens.ControlHeight)
                    .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(categoryIcon(selected), contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Category", style = AmicaText.Caption)
                    Text(
                        text = categoryLabel(selected),
                        style = AmicaText.Label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
            }
        }

        DropdownMenu(
            modifier = Modifier.trackPrivacyInteraction(),
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            PrivacyDialogFocus()
            DocumentCategories.forEach { category ->
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(categoryIcon(category), contentDescription = null, tint = AmicaTeal)
                    },
                    trailingIcon = if (category == selected) {
                        {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = "Selected",
                                tint = AmicaTeal
                            )
                        }
                    } else {
                        null
                    },
                    text = {
                        Column {
                            Text(categoryLabel(category), style = AmicaText.Label)
                            Text(category, style = AmicaText.Caption)
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelected(category)
                    }
                )
            }
        }
    }
}

/** Row that opens the older Personal Documents page. */
@Composable
internal fun EarlierUploadsRow(onClick: () -> Unit) {
    DocumentsCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AmicaIconBlock(Icons.Outlined.Inventory2)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Earlier uploads", style = AmicaText.CardTitle)
                Text("Files from the older upload page", style = AmicaText.CardBody)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = AmicaTeal
            )
        }
    }
}

/** Outlined pill in a chosen colour, e.g. burnt orange for Remove access. */
@Composable
internal fun DocumentOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = AmicaTeal
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = AmicaDimens.ControlHeight),
        shape = AmicaShapes.Button,
        border = BorderStroke(1.dp, if (enabled) color else color.copy(alpha = 0.38f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color)
    ) {
        Text(
            text = text,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
    }
}

/** Filled burnt-orange pill for confirming a delete. Coral is kept for Quick Exit. */
@Composable
internal fun DocumentConfirmDeleteButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = AmicaDimens.ControlHeight),
        shape = AmicaShapes.Button,
        colors = ButtonDefaults.buttonColors(
            containerColor = AmicaBurntOrange,
            contentColor = Color.White,
            disabledContainerColor = AmicaBurntOrange.copy(alpha = 0.45f),
            disabledContentColor = Color.White
        )
    ) {
        Text(text = text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}
