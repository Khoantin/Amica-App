package com.example.androidapp.pages.notes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaIconBlock
import com.example.androidapp.ui.components.AmicaShapes
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaCoral
import com.example.androidapp.ui.theme.AmicaInk
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaPeach
import com.example.androidapp.ui.theme.AmicaSurface
import com.example.androidapp.ui.theme.AmicaTeal

private val NotesCardShape = RoundedCornerShape(16.dp)

/** The dashboard's card: light fill with a teal outline. */
@Composable
internal fun NotesCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(8.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = CardDefaults.cardColors(
        containerColor = AmicaSurface,
        contentColor = AmicaInk
    )
    val outline = BorderStroke(1.dp, AmicaTeal)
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
            modifier = modifier.fillMaxWidth(),
            shape = NotesCardShape,
            colors = colors,
            border = outline,
            content = body
        )
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = NotesCardShape,
            colors = colors,
            border = outline,
            content = body
        )
    }
}

/** Search box with its label inside. The Search key closes the keyboard. */
@Composable
internal fun NotesSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        singleLine = true,
        textStyle = AmicaText.Input,
        cursorBrush = SolidColor(AmicaCoral),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                keyboard?.hide()
                focusManager.clearFocus()
            }
        ),
        decorationBox = { innerTextField ->
            Surface(
                shape = AmicaShapes.Field,
                color = AmicaSurface,
                border = BorderStroke(1.dp, AmicaTeal)
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = AmicaDimens.ControlHeight)
                        .padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        // Names the field for screen readers, in place of the old label.
                        contentDescription = "Search notes",
                        tint = AmicaTeal
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (value.isEmpty()) {
                            Text(
                                text = "Search notes",
                                style = AmicaText.Input,
                                color = AmicaMutedInk,
                                modifier = Modifier.clearAndSetSemantics {}
                            )
                        }
                        innerTextField()
                    }
                    if (value.isNotEmpty()) {
                        IconButton(onClick = { onValueChange("") }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Clear search",
                                tint = AmicaMutedInk
                            )
                        }
                    }
                }
            }
        }
    )
}

@Composable
internal fun TemplateCard(
    title: String,
    hint: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    NotesCard(
        onClick = onClick,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AmicaIconBlock(icon)
        Spacer(Modifier.height(4.dp))
        Text(title, style = AmicaText.CardTitle)
        Text(hint, style = AmicaText.CardBody)
    }
}

@Composable
internal fun ChecklistProgressChip(
    done: Int,
    total: Int
) {
    Surface(
        shape = CircleShape,
        color = AmicaPeach,
        contentColor = AmicaTeal
    ) {
        Text(
            text = "$done of $total done",
            style = AmicaText.Caption,
            color = AmicaTeal,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

/** The whole row ticks the item, as it did before. */
@Composable
internal fun ChecklistRow(
    item: NoteChecklist.Item,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AmicaDimens.MinTouchTarget)
            .toggleable(
                value = item.done,
                role = Role.Checkbox,
                onValueChange = { onToggle() }
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = item.done,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(
                checkedColor = AmicaTeal,
                uncheckedColor = AmicaMutedInk,
                checkmarkColor = Color.White
            )
        )
        Spacer(Modifier.width(12.dp))
        Text(item.text, style = AmicaText.Body)
    }
}

@Composable
internal fun NoteAttachmentRow(
    attachment: NoteAttachment,
    onOpen: () -> Unit,
    onRemove: (() -> Unit)? = null
) {
    NotesCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                tint = AmicaTeal
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = attachment.name,
                style = AmicaText.Label,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onOpen) {
                Icon(
                    imageVector = Icons.Outlined.Visibility,
                    contentDescription = "View file ${attachment.name}",
                    tint = AmicaTeal
                )
            }
            if (onRemove != null) {
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Remove ${attachment.name}",
                        tint = AmicaBurntOrange
                    )
                }
            }
        }
    }
}

@Composable
internal fun NotesEmptyState(
    title: String,
    message: String,
    icon: ImageVector
) {
    NotesCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AmicaIconBlock(icon)
            Spacer(Modifier.height(2.dp))
            Text(title, style = AmicaText.CardTitle)
            Text(message, style = AmicaText.Subtitle)
        }
    }
}

@Composable
internal fun DeleteNoteButton(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        shape = AmicaShapes.Button,
        border = BorderStroke(1.dp, AmicaBurntOrange),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = AmicaBurntOrange)
    ) {
        Icon(
            imageVector = Icons.Outlined.Delete,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Delete note",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * Space needed under a pinned button so it clears the floating Quick Exit
 * button, which sits above the navigation bar and stays behind the keyboard.
 */
@Composable
internal fun quickExitClearance(): Dp {
    val density = LocalDensity.current
    val navigationBar = WindowInsets.navigationBars.getBottom(density)
    val keyboard = WindowInsets.ime.getBottom(density)

    return with(density) {
        // How far the keyboard already lifts the screen above the navigation bar.
        val lifted = (keyboard - navigationBar).coerceAtLeast(0).toDp()
        (AmicaDimens.QuickExitClearance - lifted).coerceAtLeast(12.dp)
    }
}
