package com.example.androidapp.pages.guidance

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.androidapp.data.EmergencyGuide
import com.example.androidapp.data.EmergencyGuideContent
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaLoading
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaSecondaryButton
import com.example.androidapp.ui.components.AmicaShapes
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTopBar
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaInk
import com.example.androidapp.ui.theme.AmicaSurface
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme
import kotlinx.coroutines.launch

@Composable
fun EmergencyGuidancePage(
    viewModel: EmergencyGuidanceViewModel,
    onBack: () -> Unit
) {
    LaunchedEffect(viewModel) {
        viewModel.start(asAdmin = false)
    }

    key(viewModel.state.sessionVersion) {
        PublishedGuidanceContent(viewModel, onBack)
    }
}

@Composable
private fun PublishedGuidanceContent(
    viewModel: EmergencyGuidanceViewModel,
    onBack: () -> Unit
) {
    val state = viewModel.state
    // Saved so rotation keeps the open guide. It's reset with the rest of
    // this screen when the account changes (the key above).
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()

    val handleBack: () -> Unit = {
        if (selectedId != null) {
            selectedId = null
        } else {
            onBack()
        }
    }

    BackHandler(onBack = handleBack)

    ReaderLayout(
        state = state,
        selectedId = selectedId,
        scrollState = scrollState,
        onBack = handleBack,
        onRefresh = { viewModel.refresh() },
        onOpen = { id ->
            selectedId = id
            scope.launch { scrollState.scrollTo(0) }
        },
        onBackToList = { selectedId = null }
    )
}

@Composable
private fun ReaderLayout(
    state: EmergencyGuidanceState,
    selectedId: String?,
    scrollState: ScrollState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpen: (String) -> Unit,
    onBackToList: () -> Unit
) {
    // Resolve from the latest response rather than keeping an old copy.
    val selected = state.guides.find { it.id == selectedId }

    AmicaScreen(
        scrollState = scrollState,
        verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)
    ) {
        AmicaTopBar(
            title = "Emergency response guidance",
            subtitle = "What to do if you're in danger. Reading this doesn't contact anyone.",
            onBack = onBack,
            backDescription = if (selectedId == null) "Back" else "Back to guides",
            actions = {
                if (selectedId == null) {
                    IconButton(onClick = onRefresh, enabled = !state.isLoading) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh guides", tint = AmicaTeal)
                    }
                }
            }
        )

        ImmediateDangerCard()

        when {
            state.isLoading -> GuideCard { AmicaLoading(text = "Loading guides…") }

            state.error != null -> GuideStateCard(
                icon = Icons.Outlined.CloudOff,
                title = "Guides couldn't load",
                message = state.error,
                isError = true,
                action = {
                    AmicaSecondaryButton(
                        text = "Try again",
                        onClick = onRefresh,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            )

            selectedId != null -> {
                if (selected == null) {
                    GuideStateCard(
                        icon = Icons.Outlined.SearchOff,
                        title = "This guide is no longer available",
                        message = "It may have been withdrawn or isn't meant for your account.",
                        action = {
                            AmicaSecondaryButton(
                                text = "Back to guides",
                                onClick = onBackToList,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    )
                } else {
                    GuidancePreview(
                        content = selected.content,
                        reviewedLine = selected.lastReviewedAtMillis?.let { "Last reviewed ${guideDate(it)}" }
                    )
                }
            }

            state.guides.isEmpty() -> GuideStateCard(
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                title = "No guides yet",
                message = "Guides will show here once they're published."
            )

            else -> Column(verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)) {
                state.guides.forEach { guide ->
                    GuideListCard(guide = guide, onClick = { onOpen(guide.id) })
                }
            }
        }

        Spacer(Modifier.padding(bottom = 8.dp))
    }
}

/** Text only: the app never dials from here. */
@Composable
private fun ImmediateDangerCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = GuideCardShape,
        color = AmicaBurntOrange.copy(alpha = 0.12f),
        contentColor = AmicaInk,
        border = BorderStroke(1.dp, AmicaBurntOrange)
    ) {
        Row(
            modifier = Modifier.padding(AmicaDimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.Phone,
                contentDescription = null,
                tint = AmicaBurntOrange,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text("In immediate danger? Call 911.", style = AmicaText.CardTitle, color = AmicaInk)
        }
    }
}

/** Whole card is the tap target, read as "Read <title>". */
@Composable
private fun GuideListCard(guide: EmergencyGuide, onClick: () -> Unit) {
    val title = guide.content.title.ifBlank { "Untitled guide" }
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = "Read $title"
            },
        shape = GuideCardShape,
        colors = CardDefaults.cardColors(containerColor = AmicaSurface, contentColor = AmicaInk),
        border = BorderStroke(1.dp, AmicaTeal)
    ) {
        Row(
            modifier = Modifier.padding(AmicaDimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = AmicaText.CardTitle)
                if (guide.content.summary.isNotBlank()) {
                    Text(
                        guide.content.summary,
                        style = AmicaText.CardBody,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = AmicaTeal
            )
        }
    }
}

// ---------------------------------------------------------
// PREVIEWS (fake state, no view model)
// ---------------------------------------------------------

internal val PreviewGuides = listOf(
    EmergencyGuide(
        id = "leave",
        revision = 3,
        content = EmergencyGuideContent(
            title = "Leaving in a hurry",
            summary = "What to take and where to go if you need to leave right away. Keep it short and simple, and only take what you can carry.",
            audience = "both",
            steps = listOf(
                "Go somewhere with other people around.",
                "Take your phone, ID and any medication.",
                "Contact someone you trust or a support line."
            ),
            practiceScenario = "Sam hears shouting next door at night and decides to go to a friend's place."
        ),
        isPublished = true,
        lastReviewedAtMillis = 1_795_500_000_000L
    ),
    EmergencyGuide(
        id = "online",
        revision = 1,
        content = EmergencyGuideContent(
            title = "Staying safe online",
            summary = "Simple checks for your phone and accounts.",
            audience = "user",
            steps = listOf("Check which devices are signed in."),
            practiceScenario = ""
        ),
        isPublished = true,
        lastReviewedAtMillis = 1_795_000_000_000L
    )
)

@Composable
private fun ReaderPreview(state: EmergencyGuidanceState, selectedId: String? = null) {
    AndroidAppTheme {
        ReaderLayout(
            state = state,
            selectedId = selectedId,
            scrollState = rememberScrollState(),
            onBack = {},
            onRefresh = {},
            onOpen = {},
            onBackToList = {}
        )
    }
}

@Preview(name = "01 Reader · loading", showBackground = true, widthDp = 412, heightDp = 700)
@Composable
private fun ReaderLoadingPreview() = ReaderPreview(EmergencyGuidanceState(isLoading = true))

@Preview(name = "02 Reader · error", showBackground = true, widthDp = 412, heightDp = 700)
@Composable
private fun ReaderErrorPreview() = ReaderPreview(
    EmergencyGuidanceState(error = "Unable to complete the request. Reload and try again.")
)

@Preview(name = "03 Reader · empty", showBackground = true, widthDp = 412, heightDp = 700)
@Composable
private fun ReaderEmptyPreview() = ReaderPreview(EmergencyGuidanceState())

@Preview(name = "04 Reader · list", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
private fun ReaderListPreview() = ReaderPreview(EmergencyGuidanceState(guides = PreviewGuides))

@Preview(name = "05 Reader · guide", showBackground = true, widthDp = 412, heightDp = 1200)
@Composable
private fun ReaderGuidePreview() = ReaderPreview(EmergencyGuidanceState(guides = PreviewGuides), selectedId = "leave")

@Preview(name = "06 Reader · guide no longer available", showBackground = true, widthDp = 412, heightDp = 700)
@Composable
private fun ReaderGonePreview() = ReaderPreview(EmergencyGuidanceState(guides = PreviewGuides), selectedId = "removed")
