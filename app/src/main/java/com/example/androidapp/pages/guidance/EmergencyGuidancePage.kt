package com.example.androidapp.pages.guidance

import com.example.androidapp.data.EmergencyGuideContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaSecondaryButton
import com.example.androidapp.ui.components.AmicaCardSurface
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaTopBar
import androidx.compose.ui.tooling.preview.Preview
import com.example.androidapp.ui.theme.AndroidAppTheme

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
    var selectedId by remember { mutableStateOf<String?>(null) }

    // Resolve from the latest response rather than keeping an old copy.
    val selected = state.guides.find { it.id == selectedId }

    val handleBack: () -> Unit = {
        if (selectedId != null) {
            selectedId = null
        } else {
            onBack()
        }
    }

    BackHandler(onBack = handleBack)

    AmicaScreen(
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AmicaTopBar(
            title = "Emergency response guidance",
            subtitle = "Read published guidance and fictional practice examples. " +
                    "Opening this page does not send an emergency alert " +
                    "or contact anyone.",
            onBack = handleBack,
            backDescription = if (selectedId == null) "Back" else "Back to guides"
        )

        AmicaSecondaryButton(
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isLoading,
            onClick = { viewModel.refresh() }
        ) {
            Text("Refresh")
        }

        when {
            state.isLoading -> {
                CircularProgressIndicator()
            }

            state.error != null -> {
                Text(
                    state.error,
                    color = MaterialTheme.colorScheme.error
                )
            }

            selectedId != null -> {
                if (selected == null) {
                    Text(
                        "This guide is no longer available to your account. " +
                                "Return to the guide list."
                    )
                } else {
                    selected.lastReviewedAtMillis?.let {
                        Text(
                            "Last reviewed: " +
                                    DateFormat.getDateTimeInstance(
                                        DateFormat.MEDIUM,
                                        DateFormat.SHORT
                                    ).format(Date(it)),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    GuidancePreview(selected.content)
                }
            }

            state.guides.isEmpty() -> {
                Text("No published guides are available for your account yet.")
            }

            else -> {
                state.guides.forEach { guide ->
                    AmicaCardSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                guide.content.title,
                                style = MaterialTheme.typography.titleLarge
                            )

                            Text(guide.content.summary)

                            AmicaPrimaryButton(modifier = Modifier.fillMaxWidth(), onClick = { selectedId = guide.id }) {
                                Text("Read guide")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Emergency guidance", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun EmergencyGuidancePreview() {
    AndroidAppTheme {
        AmicaScreen(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AmicaTopBar(
                title = "Emergency response guidance",
                subtitle = "Read published guidance and fictional practice examples.",
                onBack = {}
            )
            GuidancePreview(
                EmergencyGuideContent(
                    title = "Example guide",
                    summary = "What to do first.",
                    audience = "both",
                    steps = listOf("Find a safe place.", "Contact someone you trust."),
                    practiceScenario = "A fictional example."
                )
            )
        }
    }
}
