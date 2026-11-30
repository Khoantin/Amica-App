package com.example.androidapp.pages.contacts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.data.CONTACT_LINK_EXPLANATION
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaLoading
import com.example.androidapp.ui.components.AmicaShapes
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextField
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaInk
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaPeach
import com.example.androidapp.ui.theme.AmicaSurface
import com.example.androidapp.ui.theme.AmicaTeal

// Contacts-only pieces. Shared Amica components keep their defaults, and
// ContactLinkSection (also used by Emergency setup) is left untouched.

private val ContactCardShape = RoundedCornerShape(16.dp)

/** Dashboard-style card: light fill, 1dp teal outline. Clickable cards get a rounded ripple and button role. */
@Composable
internal fun ContactsCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(10.dp),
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
            modifier = modifier.fillMaxWidth(),
            shape = ContactCardShape,
            colors = colors,
            border = border,
            content = body
        )
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = ContactCardShape,
            colors = colors,
            border = border,
            content = body
        )
    }
}

/** Card heading inside a grouped card. */
@Composable
internal fun ContactsCardHeading(text: String) {
    Text(text, style = AmicaText.CardTitle)
}

internal fun initialsOf(name: String): String =
    name.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }

/** Peach circle with the contact's initials. Decorative: the name is always shown next to it. */
@Composable
internal fun ContactAvatar(name: String, size: Dp = 44.dp, fontSize: TextUnit = 16.sp) {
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

/** Small non-interactive label. Read as plain text, never as a button. */
@Composable
internal fun ContactLabel(
    text: String,
    fill: Color = AmicaPeach,
    contentColor: Color = AmicaTeal,
    icon: ImageVector? = null
) {
    Surface(shape = CircleShape, color = fill, contentColor = contentColor) {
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
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun LinkedLabel() {
    ContactLabel(
        text = "Linked",
        fill = AmicaTeal.copy(alpha = 0.12f),
        contentColor = AmicaTeal,
        icon = Icons.Outlined.Link
    )
}

/** Type labels in a fixed order, plus "Linked" when [linked]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ContactTypeLabels(types: Set<ContactType>, linked: Boolean = false) {
    if (types.isEmpty() && !linked) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ContactType.entries.filter { it in types }.forEach { ContactLabel(it.label) }
        if (linked) LinkedLabel()
    }
}

/** Search box with a search icon and a clear button. */
@Composable
internal fun ContactsSearchField(
    value: String,
    onValueChange: (String) -> Unit
) {
    AmicaTextField(
        value = value,
        onValueChange = onValueChange,
        label = "Search contacts",
        placeholder = "Name, phone, email or relationship",
        singleLine = true,
        leading = {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = AmicaTeal)
        },
        trailing = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = "Clear search",
                        tint = AmicaTeal
                    )
                }
            }
        } else {
            null
        }
    )
}

/** Selectable filter chips with counts. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ContactFilterChips(
    labels: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            FilterChip(
                selected = selected,
                onClick = { onSelected(index) },
                shape = AmicaShapes.Button,
                label = { Text(label) },
                leadingIcon = if (selected) {
                    { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else {
                    null
                },
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = AmicaTeal,
                    selectedBorderColor = AmicaTeal
                ),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = AmicaSurface,
                    labelColor = AmicaTeal,
                    selectedContainerColor = AmicaTeal,
                    selectedLabelColor = Color.White,
                    selectedLeadingIconColor = Color.White
                )
            )
        }
    }
}

/** Tinted message. Errors are burnt orange, others teal. No close button when [onDismiss] is null. */
@Composable
internal fun ContactsBanner(
    text: String,
    isError: Boolean,
    onDismiss: (() -> Unit)?,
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
            modifier = Modifier
                .heightIn(min = AmicaDimens.MinTouchTarget)
                .padding(start = 12.dp, end = if (onDismiss == null) 12.dp else 0.dp),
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
    }
}

/** Peach box for explanations. */
@Composable
internal fun ContactsInfoBox(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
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
            Text(text, style = AmicaText.Body)
        }
    }
}

/** Centred empty or error state. */
@Composable
internal fun ContactsState(
    icon: ImageVector,
    title: String,
    message: String? = null,
    isError: Boolean = false,
    action: (@Composable () -> Unit)? = null
) {
    ContactsCard {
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

@Composable
internal fun ContactsLoadingState(text: String = "Loading contacts…") {
    ContactsCard { AmicaLoading(text = text) }
}

/** Slim progress line used under the title while something saves. */
@Composable
internal fun ContactsProgressLine(text: String) {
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

/** Checkbox row with one tap target, read as a single checkbox. */
@Composable
internal fun ContactCheckboxRow(
    title: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AmicaDimens.MinTouchTarget)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onCheckedChange
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = CheckboxDefaults.colors(
                checkedColor = AmicaTeal,
                uncheckedColor = AmicaMutedInk,
                checkmarkColor = Color.White
            )
        )
        Spacer(Modifier.width(8.dp))
        Text(title, style = AmicaText.Body)
    }
}

/** Outlined pill in a chosen colour (teal, or burnt orange for destructive actions). */
@Composable
internal fun ContactsOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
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
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

/** Filled burnt-orange pill for confirming a destructive action. */
@Composable
internal fun ContactsDangerButton(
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
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Tappable row card with an icon block, title, grey line and chevron. */
@Composable
internal fun ContactsRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    ContactsCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AmicaIconBlock(icon)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = AmicaText.CardTitle)
                Text(subtitle, style = AmicaText.CardBody)
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = AmicaTeal
            )
        }
    }
}

/** Scrolls this element into view each time [trigger] changes to a non-null value. */
@Composable
internal fun Modifier.bringIntoViewOn(trigger: Any?): Modifier {
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(trigger) {
        if (trigger != null) requester.bringIntoView()
    }
    return this.bringIntoViewRequester(requester)
}

/**
 * Contacts' own app account card. It replaces ContactLinkSection on this
 * page only and calls the same link and unlink actions. Unlink asks first.
 */
@Composable
internal fun ContactAppAccountCard(
    contactId: String,
    linked: Boolean,
    enabled: Boolean,
    notice: String?,
    onLink: () -> Unit,
    onUnlink: () -> Unit,
    initiallyConfirming: Boolean = false
) {
    var confirmingUnlink by rememberSaveable(contactId, linked) {
        mutableStateOf(initiallyConfirming)
    }

    ContactsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("App account", style = AmicaText.CardTitle, modifier = Modifier.weight(1f))
            if (linked) {
                LinkedLabel()
            } else {
                ContactLabel(
                    text = "Not linked",
                    fill = AmicaMutedInk.copy(alpha = 0.12f),
                    contentColor = AmicaMutedInk
                )
            }
        }

        if (!linked) {
            Text(CONTACT_LINK_EXPLANATION, style = AmicaText.Subtitle)
        }

        notice?.let {
            Text(
                text = it,
                style = AmicaText.Body,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }

        when {
            !linked -> ContactsOutlinedButton(
                text = "Link app account",
                onClick = onLink,
                enabled = enabled
            )

            confirmingUnlink -> {
                HorizontalDivider()
                Text(
                    "Unlink this app account? In-app alerts to this contact turn off straight away.",
                    style = AmicaText.Body,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ContactsDangerButton(
                        text = "Unlink",
                        enabled = enabled,
                        onClick = {
                            confirmingUnlink = false
                            onUnlink()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ContactsOutlinedButton(
                        text = "Keep linked",
                        onClick = { confirmingUnlink = false },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            else -> ContactsOutlinedButton(
                text = "Unlink",
                onClick = { confirmingUnlink = true },
                enabled = enabled,
                color = AmicaBurntOrange
            )
        }
    }
}
