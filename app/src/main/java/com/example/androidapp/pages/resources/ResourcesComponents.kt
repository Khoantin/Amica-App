package com.example.androidapp.pages.resources

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.security.PrivacyDialogFocus
import com.example.androidapp.security.trackPrivacyInteraction
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaSecondaryButton
import com.example.androidapp.ui.components.AmicaShapes
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaInk
import com.example.androidapp.ui.theme.AmicaPeach
import com.example.androidapp.ui.theme.AmicaSurface
import com.example.androidapp.ui.theme.AmicaTeal
import kotlinx.coroutines.flow.first

private val ResourceCardShape = RoundedCornerShape(16.dp)

/** The dashboard and Notes card: light fill with a teal outline. */
@Composable
internal fun ResourceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    fill: Color = AmicaSurface,
    outline: Color = AmicaTeal,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(8.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = CardDefaults.cardColors(
        containerColor = fill,
        contentColor = AmicaInk,
        disabledContainerColor = fill,
        disabledContentColor = AmicaInk
    )
    val border = BorderStroke(1.dp, outline)
    val body: @Composable ColumnScope.() -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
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
            shape = ResourceCardShape,
            colors = colors,
            border = border,
            content = body
        )
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = ResourceCardShape,
            colors = colors,
            border = border,
            content = body
        )
    }
}

@Composable
internal fun GuidanceCard(
    enabled: Boolean,
    onClick: () -> Unit
) {
    ResourceCard(
        onClick = onClick,
        enabled = enabled,
        fill = AmicaPeach,
        outline = AmicaBurntOrange
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.MedicalServices,
                contentDescription = null,
                tint = AmicaBurntOrange,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Emergency response guidance", style = AmicaText.CardTitle)
                Text("What to do if you're in danger", style = AmicaText.CardBody)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = AmicaBurntOrange
            )
        }
    }
}

@Composable
internal fun ResourceChip(
    text: String,
    modifier: Modifier = Modifier,
    fill: Color = AmicaPeach,
    contentColor: Color = AmicaTeal
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = fill,
        contentColor = contentColor
    ) {
        Text(
            text = text,
            style = AmicaText.Caption,
            color = contentColor,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

/** An on/off filter, styled like the contact list's filter chips. */
@Composable
internal fun ToggleFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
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

/** The "What would help most right now?" chips, used in setup and Settings. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SituationChips(selected: Set<SituationNeed>, onChange: (Set<SituationNeed>) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SituationNeed.entries.forEach { chip ->
            ToggleFilterChip(
                label = chip.label,
                selected = chip in selected,
                onClick = { onChange(SituationLogic.toggle(selected, chip)) }
            )
        }
    }
}

/** Shown as well as the existing DEMO wording, never instead of it. */
@Composable
internal fun DemoChip() {
    ResourceChip(
        text = "Demo · not real",
        fill = AmicaBurntOrange,
        contentColor = Color.White
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChipRow(labels: List<String>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        labels.forEach { ResourceChip(it) }
    }
}

/** [methods] maps a contact method's code to its name for screen readers. */
@Composable
internal fun ContactMethodIcons(
    contactMethods: List<String>,
    methods: Map<String, String>
) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        contactMethods.forEach { method ->
            Icon(
                imageVector = when (method) {
                    "PHONE" -> Icons.Outlined.Phone
                    "TEXT" -> Icons.Outlined.Sms
                    "IN_PERSON" -> Icons.Outlined.PeopleOutline
                    else -> Icons.Outlined.Language
                },
                contentDescription = methods[method].orEmpty(),
                tint = AmicaTeal,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** Field-shaped region picker with a map pin. */
@Composable
internal fun RegionPicker(
    selected: String?,
    regions: Map<String, String>,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column {
        Text(
            text = "Choose your region",
            style = AmicaText.Label,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Box {
            Surface(
                onClick = { expanded = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { role = Role.DropdownList },
                shape = AmicaShapes.Field,
                color = AmicaSurface,
                contentColor = AmicaTeal,
                border = BorderStroke(1.dp, AmicaTeal)
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = AmicaDimens.ControlHeight)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Place, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = regions[selected] ?: "Select a region",
                        style = AmicaText.Input,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                }
            }
            OptionsMenu(
                expanded = expanded,
                selected = selected,
                options = regions,
                onDismiss = { expanded = false },
                onSelected = {
                    expanded = false
                    onSelected(it)
                }
            )
        }
    }
}

/** Compact filter that opens a menu. */
@Composable
internal fun FilterMenuChip(
    label: String,
    value: String,
    active: Boolean,
    selected: String,
    options: Map<String, String>,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            onClick = { expanded = true },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { role = Role.DropdownList },
            shape = CircleShape,
            color = if (active) AmicaPeach else AmicaSurface,
            contentColor = AmicaTeal,
            border = BorderStroke(1.dp, AmicaTeal)
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = AmicaDimens.MinTouchTarget)
                    .padding(start = 14.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$label: $value",
                    style = AmicaText.Label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
            }
        }
        OptionsMenu(
            expanded = expanded,
            selected = selected,
            options = options,
            onDismiss = { expanded = false },
            onSelected = {
                expanded = false
                onSelected(it)
            }
        )
    }
}

/**
 * Registers its window with the privacy focus guard, as the Notes and Contacts
 * menus do, so opening it doesn't count as leaving the app.
 */
@Composable
private fun OptionsMenu(
    expanded: Boolean,
    selected: String?,
    options: Map<String, String>,
    onDismiss: () -> Unit,
    onSelected: (String) -> Unit
) {
    DropdownMenu(
        modifier = Modifier.trackPrivacyInteraction(),
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        PrivacyDialogFocus()
        options.forEach { (id, name) ->
            DropdownMenuItem(
                text = { Text(if (id == selected) "✓ $name" else name) },
                onClick = { onSelected(id) }
            )
        }
    }
}

/** Centred empty or error state. */
@Composable
internal fun ResourceState(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    action: (@Composable () -> Unit)? = null
) {
    ResourceCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AmicaIconBlock(icon)
            if (isError) {
                // Same style as the hotline errors.
                Text(
                    text = text,
                    color = AmicaBurntOrange,
                    textAlign = TextAlign.Center
                )
            } else {
                Text(
                    text = text,
                    style = AmicaText.Subtitle,
                    textAlign = TextAlign.Center
                )
            }
            action?.invoke()
        }
    }
}

/** Tinted box for what will happen and what trace it may leave. */
@Composable
internal fun InfoBox(content: @Composable ColumnScope.() -> Unit) {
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

/** A card that opens and closes. The caller owns [expanded]. */
@Composable
internal fun CollapsibleCard(
    title: String,
    icon: ImageVector,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val focusManager = LocalFocusManager.current

    ResourceCard(verticalArrangement = Arrangement.Top) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = AmicaDimens.MinTouchTarget)
                .clickable(
                    role = Role.Button,
                    onClickLabel = if (expanded) "Collapse" else "Expand"
                ) {
                    if (expanded) focusManager.clearFocus()
                    onExpandedChange(!expanded)
                }
                .semantics {
                    stateDescription = if (expanded) "Expanded" else "Collapsed"
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            AmicaIconBlock(icon)
            Spacer(Modifier.width(12.dp))
            Text(
                text = title,
                style = AmicaText.CardTitle,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (expanded) {
                    Icons.Outlined.ExpandLess
                } else {
                    Icons.Outlined.ExpandMore
                },
                contentDescription = null,
                tint = AmicaTeal
            )
        }

        // Hidden rather than removed, so collapsing never loses typed text.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .hideWhen(!expanded)
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

/** Measures the content but never places it, so it can't be seen, tapped or read out. */
private fun Modifier.hideWhen(hidden: Boolean): Modifier =
    if (!hidden) {
        this
    } else {
        layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            layout(placeable.width, 0) {}
        }
    }

/** Burnt orange, because coral is kept for Quick Exit. */
@Composable
internal fun ConfirmDeleteButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AmicaDimens.ControlHeight),
        shape = AmicaShapes.Button,
        colors = ButtonDefaults.buttonColors(
            containerColor = AmicaBurntOrange,
            contentColor = Color.White,
            disabledContainerColor = AmicaBurntOrange.copy(alpha = 0.45f),
            disabledContentColor = Color.White
        )
    ) {
        Text(
            text = text,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** Outlined button with a grey second line showing where it leads. */
@Composable
internal fun ContactButton(
    text: String,
    detail: String,
    onClick: () -> Unit
) {
    AmicaSecondaryButton(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text)
            Text(
                text = detail,
                style = AmicaText.Caption,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun BulletList(items: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { item ->
            Row {
                Text(
                    text = "•",
                    style = AmicaText.Body,
                    modifier = Modifier
                        .width(18.dp)
                        .clearAndSetSemantics {}
                )
                Text(item, style = AmicaText.Body)
            }
        }
    }
}

/**
 * Scrolls this into view once, when it first appears, with room below it for
 * the floating Quick Exit button.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.scrollIntoViewOnOpen(trigger: Any): Modifier {
    val requester = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val clearance = with(LocalDensity.current) {
        AmicaDimens.QuickExitClearance.toPx()
    }

    LaunchedEffect(trigger) {
        // Wait until the card has been laid out.
        snapshotFlow { size }.first { it.height > 0 }
        requester.bringIntoView(
            Rect(0f, 0f, size.width.toFloat(), size.height + clearance)
        )
    }

    return this
        .bringIntoViewRequester(requester)
        .onSizeChanged { size = it }
}
