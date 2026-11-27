package com.example.androidapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.androidapp.security.PrivacyDialogFocus
import com.example.androidapp.security.trackPrivacyInteraction
import com.example.androidapp.ui.theme.AmicaCoral
import com.example.androidapp.ui.theme.AmicaCoralDark
import com.example.androidapp.ui.theme.AmicaInk
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaPeach
import com.example.androidapp.ui.theme.AmicaSurface
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme

private val ErrorBorder = BorderStroke(1.dp, AmicaCoralDark)

/**
 * Rounded light field with its label above, as on the Login screen.
 *
 * The label is drawn inside the field's own decoration box so screen readers
 * announce it together with the text.
 */
@Composable
fun AmicaTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    placeholder: String? = null,
    supportingText: String? = null,
    isPassword: Boolean = false,
    isError: Boolean = false,
    errorMessage: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    var passwordVisible by remember { mutableStateOf(false) }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .semantics(mergeDescendants = true) {
                if (isError) error(errorMessage ?: "Invalid input")
            },
        enabled = enabled,
        readOnly = readOnly,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        textStyle = AmicaText.Input,
        cursorBrush = SolidColor(AmicaCoral),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = when {
            isPassword && !passwordVisible -> PasswordVisualTransformation()
            isPassword -> VisualTransformation.None
            else -> visualTransformation
        },
        decorationBox = { innerTextField ->
            Column {
                Text(
                    text = label,
                    style = AmicaText.Label,
                    color = if (isError) AmicaCoralDark else AmicaTeal
                )
                Spacer(Modifier.height(6.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = AmicaShapes.Field,
                    color = AmicaSurface,
                    border = if (isError) ErrorBorder else AmicaHairline
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = AmicaDimens.ControlHeight)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (leading != null) {
                            leading()
                            Spacer(Modifier.width(10.dp))
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = if (singleLine) 0.dp else 14.dp)
                        ) {
                            if (value.isEmpty() && placeholder != null) {
                                Text(
                                    text = placeholder,
                                    style = AmicaText.Input,
                                    color = AmicaMutedInk
                                )
                            }
                            innerTextField()
                        }
                        if (isPassword) {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) {
                                        Icons.Outlined.VisibilityOff
                                    } else {
                                        Icons.Outlined.Visibility
                                    },
                                    contentDescription = if (passwordVisible) {
                                        "Hide password"
                                    } else {
                                        "Show password"
                                    },
                                    tint = AmicaMutedInk
                                )
                            }
                        }
                        trailing?.invoke()
                    }
                }
                val helper = if (isError && errorMessage != null) errorMessage else supportingText
                if (helper != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = helper,
                        style = AmicaText.Caption,
                        color = if (isError) AmicaCoralDark else AmicaMutedInk
                    )
                }
            }
        }
    )
}

/**
 * Field-shaped button that opens a menu. The caller supplies the menu items.
 *
 * The menu registers its window with the privacy focus guard and counts as
 * user interaction, as the Resources and Documents pickers do.
 */
@Composable
fun AmicaDropdown(
    label: String,
    value: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    menuItems: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(label, style = AmicaText.Label)
        Spacer(Modifier.height(6.dp))
        Box {
            Surface(
                onClick = { onExpandedChange(true) },
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (enabled) 1f else 0.5f),
                shape = AmicaShapes.Field,
                color = AmicaSurface,
                border = AmicaHairline
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = AmicaDimens.ControlHeight)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(value, Modifier.weight(1f), style = AmicaText.Input)
                    Icon(
                        imageVector = Icons.Filled.ArrowDropDown,
                        contentDescription = null,
                        tint = AmicaTeal
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { onExpandedChange(false) },
                modifier = Modifier.trackPrivacyInteraction(),
                containerColor = AmicaSurface
            ) {
                PrivacyDialogFocus()
                menuItems()
            }
        }
    }
}

@Composable
fun AmicaSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true
) {
    LabelledRow(title, subtitle, modifier) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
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

@Composable
fun AmicaCheckboxRow(
    title: String,
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true
) {
    LabelledRow(title, subtitle, modifier) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = CheckboxDefaults.colors(
                checkedColor = AmicaTeal,
                uncheckedColor = AmicaMutedInk,
                checkmarkColor = Color.White
            )
        )
    }
}

@Composable
private fun LabelledRow(
    title: String,
    subtitle: String?,
    modifier: Modifier,
    control: @Composable () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = AmicaDimens.MinTouchTarget),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = AmicaText.Body)
            if (subtitle != null) Text(subtitle, style = AmicaText.CardBody)
        }
        control()
    }
}

@Composable
fun AmicaChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = AmicaShapes.Button,
        label = { Text(text) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = AmicaSurface,
            labelColor = AmicaInk,
            selectedContainerColor = AmicaPeach,
            selectedLabelColor = AmicaTeal
        )
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF7F3, widthDp = 412)
@Composable
private fun AmicaFieldsPreview() {
    AndroidAppTheme {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AmicaTextField("Sam", {}, label = "Name")
            AmicaTextField("secret", {}, label = "Password", isPassword = true)
            AmicaTextField(
                "", {}, label = "Phone number", isError = true,
                errorMessage = "Enter a phone number"
            )
            AmicaTextField(
                "A longer note.", {}, label = "Note", singleLine = false, minLines = 4,
                supportingText = "14/1000"
            )
            AmicaDropdown("Category", "Identification", false, {}) {}
            AmicaSwitchRow("Location sharing", checked = true, onCheckedChange = {})
            AmicaCheckboxRow("Share with Alex", checked = true, onCheckedChange = {})
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AmicaChip("Family", selected = true, onClick = {})
                AmicaChip("Friend", selected = false, onClick = {})
            }
        }
    }
}
