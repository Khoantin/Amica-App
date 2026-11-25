package com.example.androidapp.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.androidapp.R
import com.example.androidapp.ui.theme.AmicaCream
import com.example.androidapp.ui.theme.AmicaInk
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme

/**
 * Cream screen root. Applies the system bar and keyboard insets once, so
 * content must not add safeDrawing, status bar or IME padding again.
 *
 * Set [scrollable] to false for a screen that holds its own LazyColumn.
 */
@Composable
fun AmicaScreen(
    modifier: Modifier = Modifier,
    scrollable: Boolean = true,
    scrollState: ScrollState = rememberScrollState(),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    bottomClearance: Dp = AmicaDimens.QuickExitClearance,
    content: @Composable ColumnScope.() -> Unit
) {
    AmicaTheme {
        Surface(
            modifier = modifier.fillMaxSize(),
            color = AmicaCream,
            contentColor = AmicaInk
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .then(
                        if (scrollable) Modifier.verticalScroll(scrollState) else Modifier
                    )
                    .padding(horizontal = AmicaDimens.ScreenGutter)
                    .padding(bottom = bottomClearance),
                verticalArrangement = verticalArrangement,
                content = content
            )
        }
    }
}

@Composable
fun AmicaBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String = "Back"
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(AmicaDimens.MinTouchTarget),
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = AmicaTeal,
            disabledContentColor = AmicaTeal.copy(alpha = 0.38f)
        )
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = contentDescription,
            modifier = Modifier.size(24.dp)
        )
    }
}

/** Back button row with the title and subtitle below it. */
@Composable
fun AmicaTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    backEnabled: Boolean = true,
    backDescription: String = "Back",
    actions: @Composable RowScope.() -> Unit = {}
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AmicaBackButton(
                onClick = onBack,
                enabled = backEnabled,
                contentDescription = backDescription
            )
            Row(verticalAlignment = Alignment.CenterVertically, content = actions)
        }
        AmicaTitle(title)
        if (subtitle != null) {
            Spacer(Modifier.height(4.dp))
            AmicaSubtitle(subtitle)
        }
    }
}

/** Header for a home screen, which has no back button. */
@Composable
fun AmicaHomeHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AmicaTitle(title, Modifier.weight(1f))
        Image(
            painter = painterResource(R.drawable.amica_icon),
            contentDescription = null,
            modifier = Modifier
                .padding(start = 16.dp)
                .size(48.dp)
        )
    }
}

@Composable
fun AmicaTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.semantics { heading() }, style = AmicaText.Title)
}

@Composable
fun AmicaSubtitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = AmicaText.Subtitle)
}

@Composable
fun AmicaSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.semantics { heading() }, style = AmicaText.Section)
}

@Preview(showBackground = true, widthDp = 412, heightDp = 500)
@Composable
private fun AmicaScreenPreview() {
    AndroidAppTheme {
        AmicaScreen {
            AmicaTopBar(
                title = "Screen title",
                subtitle = "A short grey line about this screen.",
                onBack = {}
            )
            Spacer(Modifier.height(AmicaDimens.SectionSpacing))
            AmicaSectionTitle("Section")
        }
    }
}
