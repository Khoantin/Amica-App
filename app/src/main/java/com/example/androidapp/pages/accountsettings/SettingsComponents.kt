package com.example.androidapp.pages.accountsettings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaShapes
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaInk
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaPeach
import com.example.androidapp.ui.theme.AmicaSurface
import com.example.androidapp.ui.theme.AmicaTeal

// Settings-only pieces. The shared Amica components keep their defaults.

private val SettingsCardShape = RoundedCornerShape(16.dp)
private val SettingsCardBorder = BorderStroke(1.dp, AmicaTeal)
private val SettingsDividerColor = AmicaTeal.copy(alpha = 0.15f)

/** Heading above a grouped card. */
@Composable
internal fun SettingsSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = AmicaText.Section,
        modifier = modifier
            .padding(bottom = 8.dp)
            .semantics { heading() }
    )
}

/** Light card with a 1dp teal outline. Rows go inside, separated by [SettingsDivider]. */
@Composable
internal fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = SettingsCardShape,
        color = AmicaSurface,
        contentColor = AmicaInk,
        border = SettingsCardBorder
    ) {
        Column(content = content)
    }
}

/** Thin line between rows, inset past the icon. */
@Composable
internal fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 64.dp),
        thickness = 1.dp,
        color = SettingsDividerColor
    )
}

/** Small peach square with an icon. Decorative: the row title says what it is. */
@Composable
private fun SettingsIcon(icon: ImageVector) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = AmicaPeach,
        contentColor = AmicaTeal
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier
                .padding(7.dp)
                .size(20.dp)
        )
    }
}

@Composable
private fun SettingsRowLayout(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    modifier: Modifier,
    trailing: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = AmicaDimens.CardPadding, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIcon(icon)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = AmicaText.CardTitle)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = AmicaText.CardBody)
            }
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

/** Tappable row: icon, title, grey line, optional value or count, chevron. */
@Composable
internal fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    value: String? = null,
    count: Int? = null
) {
    SettingsRowLayout(
        icon = icon,
        title = title,
        subtitle = subtitle,
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick)
    ) {
        if (value != null) {
            Text(value, style = AmicaText.Label, color = AmicaMutedInk)
            Spacer(Modifier.width(2.dp))
        }
        if (count != null) {
            SettingsChip(count.toString())
            Spacer(Modifier.width(2.dp))
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = AmicaTeal
        )
    }
}

/** Switch row with one tap target, read as a single switch. */
@Composable
internal fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    SettingsRowLayout(
        icon = icon,
        title = title,
        subtitle = subtitle,
        modifier = Modifier.toggleable(
            value = checked,
            role = Role.Switch,
            onValueChange = onCheckedChange
        )
    ) {
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AmicaTeal,
                uncheckedThumbColor = AmicaMutedInk,
                uncheckedTrackColor = AmicaSurface,
                uncheckedBorderColor = AmicaMutedInk
            )
        )
    }
}

/** Small non-interactive pill (counts, the pairing countdown). */
@Composable
internal fun SettingsChip(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = AmicaTeal.copy(alpha = 0.12f),
        contentColor = AmicaTeal
    ) {
        Text(
            text = text,
            style = AmicaText.Caption,
            color = AmicaTeal,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

/** Tinted message. Errors are burnt orange, others teal. No close button when [onDismiss] is null. */
@Composable
internal fun SettingsBanner(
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
internal fun SettingsInfoBox(text: String, modifier: Modifier = Modifier) {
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

/** Small centred spinner with a caption, for background loading. */
@Composable
internal fun SettingsLoadingLine(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            color = AmicaTeal,
            strokeWidth = 2.dp
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = AmicaText.Caption)
    }
}

/** Outlined pill. Burnt orange for destructive actions such as signing out. */
@Composable
internal fun SettingsOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = AmicaTeal
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = AmicaDimens.ControlHeight),
        shape = AmicaShapes.Button,
        border = BorderStroke(1.dp, color),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color)
    ) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

/** Card with a radio button, read as one radio option. */
@Composable
internal fun SettingsRadioCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        shape = SettingsCardShape,
        color = if (selected) AmicaPeach else AmicaSurface,
        contentColor = AmicaInk,
        border = BorderStroke(if (selected) 2.dp else 1.dp, AmicaTeal)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = null,
                colors = RadioButtonDefaults.colors(
                    selectedColor = AmicaTeal,
                    unselectedColor = AmicaMutedInk
                ),
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            Column(Modifier.weight(1f)) {
                Text(title, style = AmicaText.CardTitle)
                Text(subtitle, style = AmicaText.CardBody)
            }
        }
    }
}

/** Plain card with padding, used inside dialogs (attempt items, the pairing code). */
@Composable
internal fun SettingsItemCard(
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = SettingsCardShape,
        color = AmicaSurface,
        contentColor = AmicaInk,
        border = SettingsCardBorder
    ) {
        Column(
            modifier = Modifier.padding(horizontal = AmicaDimens.CardPadding, vertical = 12.dp),
            horizontalAlignment = horizontalAlignment,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = content
        )
    }
}
