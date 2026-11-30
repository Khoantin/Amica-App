package com.example.androidapp.pages.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.security.PrivacyDialogFocus
import com.example.androidapp.security.trackPrivacyInteraction
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaShapes
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTopBar
import com.example.androidapp.ui.components.AmicaTheme
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaCream
import com.example.androidapp.ui.theme.AmicaInk
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaPeach
import com.example.androidapp.ui.theme.AmicaSurface
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AmicaTealSoft
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Pieces for the refreshed admin pages (dashboard, accounts, regional
// resources). AdminUi.kt is shared with staff messaging and emergency and
// stays unchanged; this file only adds to it.

@Composable
internal fun AdminPageHeader(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    backEnabled: Boolean = true,
    backDescription: String = "Back",
    actions: @Composable RowScope.() -> Unit = {}
) {
    Column {
        AmicaTopBar(title = title, onBack = onBack, subtitle = subtitle,
            backEnabled = backEnabled, backDescription = backDescription, actions = actions)
        Spacer(Modifier.height(8.dp))
        RoleChip(text = "Administrator")
    }
}

internal val AdminCardShape = AmicaShapes.Card

// ---------------------------------------------------------
// TIMES
// ---------------------------------------------------------

/** "3:15 p.m." */
internal fun adminClock(millis: Long): String {
    val calendar = Calendar.getInstance().apply { timeInMillis = millis }
    val hour24 = calendar.get(Calendar.HOUR_OF_DAY)
    val hour12 = if (hour24 % 12 == 0) 12 else hour24 % 12
    val minute = calendar.get(Calendar.MINUTE).toString().padStart(2, '0')
    return "$hour12:$minute ${if (hour24 < 12) "a.m." else "p.m."}"
}

/** "Oct 2, 2026, 3:15 p.m.", or "Not recorded". */
internal fun adminDateTime(millis: Long?): String =
    millis?.let {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(it)) + ", " + adminClock(it)
    } ?: "Not recorded"

/** "3:15 p.m." today, otherwise "Nov 24, 3:15 p.m.". */
internal fun adminUpdatedTime(millis: Long, now: Long = System.currentTimeMillis()): String {
    val then = Calendar.getInstance().apply { timeInMillis = millis }
    val today = Calendar.getInstance().apply { timeInMillis = now }
    val sameDay = then.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
        then.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
    return if (sameDay) {
        adminClock(millis)
    } else {
        SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis)) + ", " + adminClock(millis)
    }
}

// ---------------------------------------------------------
// STATUS COLOURS (same statuses and labels as accountStatusStyle)
// ---------------------------------------------------------

/** Amica colours for the account statuses, used by the dashboard and accounts. */
internal fun amicaStatusStyle(status: String?): AccountStatusStyle = when (status) {
    "active" -> AccountStatusStyle("Active", AmicaTeal.copy(alpha = 0.12f), AmicaTeal, AmicaTeal)
    "inactive" -> AccountStatusStyle("Inactive", AmicaMutedInk.copy(alpha = 0.12f), AmicaMutedInk, AmicaMutedInk)
    "suspended" -> AccountStatusStyle("Suspended", AmicaPeach, AmicaBurntOrange, AmicaTealSoft)
    "disabled" -> AccountStatusStyle(
        "Disabled", AmicaBurntOrange.copy(alpha = 0.14f), AmicaBurntOrange, AmicaBurntOrange
    )
    else -> AccountStatusStyle(
        "Other / unspecified", AmicaCream, AmicaMutedInk, AmicaMutedInk.copy(alpha = 0.4f)
    )
}

// ---------------------------------------------------------
// CARDS, CHIPS, BANNERS
// ---------------------------------------------------------

/** Light card with a 1dp teal outline. Clickable when [onClick] is set. */
@Composable
internal fun AdminCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    padding: Dp = AmicaDimens.CardPadding,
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
                .padding(padding),
            verticalArrangement = verticalArrangement,
            content = content
        )
    }
    if (onClick != null) {
        Card(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.fillMaxWidth(),
            shape = AdminCardShape,
            colors = colors,
            border = border,
            content = body
        )
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = AdminCardShape,
            colors = colors,
            border = border,
            content = body
        )
    }
}

/** Small non-interactive pill. */
@Composable
internal fun AdminChip(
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

/** Role as a coloured chip, so it reads as clearly as the status badge. */
@Composable
internal fun RoleTag(role: String) {
    val label = com.example.androidapp.data.AdminAccountOptions.roleLabel(role)
    when (role) {
        "admin" -> AdminChip(label, fill = AmicaTeal, ink = Color.White)
        "support" -> AdminChip(label, fill = AmicaPeach, ink = AmicaTeal)
        "user" -> AdminChip(label)
        else -> AdminChip(label, fill = AmicaMutedInk.copy(alpha = 0.12f), ink = AmicaMutedInk)
    }
}

/** Tappable filter chip with a check when selected. */
@Composable
internal fun AdminSelectableChip(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick
            ),
        shape = AmicaShapes.Button,
        color = if (selected) AmicaTeal else AmicaSurface,
        contentColor = if (selected) Color.White else AmicaTeal,
        border = BorderStroke(1.dp, AmicaTeal.copy(alpha = if (enabled) 0.22f else 0.12f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected) {
                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(text, style = AmicaText.Label, color = if (selected) Color.White else AmicaTeal)
        }
    }
}

/** Tinted message: burnt orange for errors, teal otherwise. Optional X and one action. */
@Composable
internal fun AdminBanner(
    text: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    solid: Boolean = false
) {
    val accent = if (isError) AmicaBurntOrange else AmicaTeal
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = AmicaShapes.Field,
        // Solid when it floats over the list, so the rows don't show through.
        color = if (solid) AmicaCream else accent.copy(alpha = 0.12f),
        shadowElevation = if (solid) 4.dp else 0.dp,
        contentColor = AmicaInk,
        border = if (solid) BorderStroke(1.dp, accent) else null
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
                com.example.androidapp.ui.components.AmicaTextButton(
                    onClick = onAction,
                    modifier = Modifier.padding(start = 18.dp)
                ) { Text(actionLabel) }
            }
        }
    }
}

/** Peach explanation box. */
@Composable
internal fun AdminInfoBox(text: String, modifier: Modifier = Modifier) {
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

/** Peach circle with initials. Decorative: the name is always next to it. */
@Composable
internal fun AdminAvatar(name: String, size: Dp = 44.dp, fontSize: TextUnit = 16.sp) {
    val initials = name.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }
    Box(
        modifier = Modifier
            .size(size)
            .background(AmicaPeach, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(initials, color = AmicaTeal, fontSize = fontSize, fontWeight = FontWeight.Bold)
    }
}

// ---------------------------------------------------------
// BUTTONS
// ---------------------------------------------------------

/** Outlined pill, teal or burnt orange. */
@Composable
internal fun AdminOutlinedButton(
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
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

/** Filled burnt-orange pill for destructive actions. */
@Composable
internal fun AdminDestructiveButton(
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
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

/** One row of mutually exclusive options, read as a radio group. */
@Composable
internal fun AdminSegmentedControl(
    options: List<Pair<String, String>>,
    selected: String,
    enabled: Boolean,
    onSelect: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = AmicaShapes.Button,
        color = AmicaSurface,
        border = BorderStroke(1.dp, AmicaTeal.copy(alpha = if (enabled) 0.22f else 0.12f))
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
// SHEET (with the privacy hooks)
// ---------------------------------------------------------

/**
 * Bottom sheet that registers its window with the privacy focus guard and
 * resets the inactivity timer while it's used.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdminPrivacySheet(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    AmicaTheme {
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = Modifier.trackPrivacyInteraction(),
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = AmicaCream
        ) {
            PrivacyDialogFocus()
            content()
        }
    }
}
