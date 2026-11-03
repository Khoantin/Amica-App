package com.example.androidapp.pages.resources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import com.example.androidapp.security.trackPrivacyInteraction

private const val ALL_NEEDS = "All resources"
private const val ALL_METHODS = "Any contact method"

private enum class ResourceNeed(val label: String) {
    HOUSING("Somewhere to stay"),
    CONVERSATION("Someone to talk to"),
    ESSENTIALS("Food and essentials")
}

private enum class ContactMethod(val label: String) {
    PHONE("Phone"),
    TEXT("Text-based contact"),
    IN_PERSON("In person")
}

private data class SupportResource(
    val id: String,
    val name: String,
    val region: String,
    val need: ResourceNeed,
    val summary: String,
    val contactMethods: List<ContactMethod>,
    val exampleProcess: String
)

// Fictional examples only. This list is not an admin publishing system.
private val demoResources = listOf(
    SupportResource(
        id = "demo-ab-housing",
        name = "Demo Alberta Housing Support",
        region = "Alberta",
        need = ResourceNeed.HOUSING,
        summary = "Example support for exploring temporary accommodation.",
        contactMethods = listOf(
            ContactMethod.PHONE,
            ContactMethod.TEXT
        ),
        exampleProcess = "In this fictional example, someone asks about " +
                "your accommodation needs and explains possible next steps."
    ),
    SupportResource(
        id = "demo-ab-conversation",
        name = "Demo Alberta Conversation Support",
        region = "Alberta",
        need = ResourceNeed.CONVERSATION,
        summary = "Example support for discussing your options.",
        contactMethods = listOf(ContactMethod.TEXT),
        exampleProcess = "In this fictional example, a text conversation " +
                "starts with what you would like help understanding."
    ),
    SupportResource(
        id = "demo-ab-essentials",
        name = "Demo Alberta Community Essentials",
        region = "Alberta",
        need = ResourceNeed.ESSENTIALS,
        summary = "Example support for finding food and essential supplies.",
        contactMethods = listOf(ContactMethod.IN_PERSON),
        exampleProcess = "In this fictional example, a visitor asks " +
                "about available supplies and access requirements."
    ),
    SupportResource(
        id = "demo-bc-housing",
        name = "Demo BC Housing Support",
        region = "British Columbia",
        need = ResourceNeed.HOUSING,
        summary = "Example support for asking about accommodation options.",
        contactMethods = listOf(ContactMethod.PHONE),
        exampleProcess = "In this fictional example, a phone conversation " +
                "covers accommodation options and how to request support."
    ),
    SupportResource(
        id = "demo-bc-conversation",
        name = "Demo BC Conversation Support",
        region = "British Columbia",
        need = ResourceNeed.CONVERSATION,
        summary = "Example support for talking through available services.",
        contactMethods = listOf(
            ContactMethod.PHONE,
            ContactMethod.TEXT
        ),
        exampleProcess = "In this fictional example, someone explains " +
                "the service and asks what you would like to discuss."
    ),
    SupportResource(
        id = "demo-bc-essentials",
        name = "Demo BC Community Essentials",
        region = "British Columbia",
        need = ResourceNeed.ESSENTIALS,
        summary = "Example support for exploring food and essential supplies.",
        contactMethods = listOf(
            ContactMethod.PHONE,
            ContactMethod.IN_PERSON
        ),
        exampleProcess = "In this fictional example, someone explains " +
                "what supplies may be available and how to access them."
    )
)

@Composable
fun ResourcesScreen(
    onBack: () -> Unit,
    onQuickExit: () -> Unit
) {
    // Session-only UI state; not written to disk or Firebase.
    var selectedRegion by remember { mutableStateOf<String?>(null) }
    var selectedNeed by remember { mutableStateOf(ALL_NEEDS) }
    var selectedMethod by remember { mutableStateOf(ALL_METHODS) }
    var selectedResource by remember {
        mutableStateOf<SupportResource?>(null)
    }

    val regions = listOf("Alberta", "British Columbia")
    val needs = listOf(ALL_NEEDS) +
            ResourceNeed.values().map { it.label }
    val methods = listOf(ALL_METHODS) +
            ContactMethod.values().map { it.label }

    val filteredResources = demoResources.filter { resource ->
        resource.region == selectedRegion &&
                (selectedNeed == ALL_NEEDS ||
                        resource.need.label == selectedNeed) &&
                (selectedMethod == ALL_METHODS ||
                        resource.contactMethods.any {
                            it.label == selectedMethod
                        })
    }

    val resetFilters: () -> Unit = {
        selectedNeed = ALL_NEEDS
        selectedMethod = ALL_METHODS
    }

    val leaveResources: () -> Unit = {
        selectedResource = null
        selectedRegion = null
        resetFilters()
        onBack()
    }

    val quickExit: () -> Unit = {
        selectedResource = null
        selectedRegion = null
        resetFilters()
        onQuickExit()
    }

    val handleBack: () -> Unit = {
        if (selectedResource != null) {
            selectedResource = null
        } else {
            leaveResources()
        }
    }

    BackHandler(onBack = handleBack)

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .trackPrivacyInteraction()
                .safeDrawingPadding()
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            // Navigation stays above the scrolling content.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = handleBack) {
                    Text(
                        if (selectedResource == null) {
                            "Back"
                        } else {
                            "Back to results"
                        }
                    )
                }

                TextButton(onClick = quickExit) {
                    Text("Quick Exit")
                }
            }

            val resource = selectedResource

            if (resource != null) {
                key(resource.id) {
                    ResourceDetails(
                        resource = resource,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Resources",
                        style = MaterialTheme.typography.headlineMedium
                    )

                    Text(
                        text = "Help that fits right now",
                        style = MaterialTheme.typography.titleLarge
                    )

                    Text(
                        "Choose your region, then browse all resources " +
                                "or narrow the examples by your needs."
                    )

                    Text(
                        text = "DEMO ONLY — all organizations and service " +
                                "details below are fictional.",
                        style = MaterialTheme.typography.labelLarge
                    )

                    ResourceDropdown(
                        label = "Choose your region",
                        selected = selectedRegion ?: "Select a region",
                        options = regions,
                        onSelected = {
                            selectedRegion = it
                            resetFilters()
                        }
                    )

                    if (selectedRegion == null) {
                        Text("Select a region to see demo resources.")
                    } else {
                        ResourceDropdown(
                            label = "What do you need?",
                            selected = selectedNeed,
                            options = needs,
                            onSelected = { selectedNeed = it }
                        )

                        ResourceDropdown(
                            label = "How would you like to contact them?",
                            selected = selectedMethod,
                            options = methods,
                            onSelected = { selectedMethod = it }
                        )

                        TextButton(onClick = resetFilters) {
                            Text("Reset filters / Browse all")
                        }

                        Text(
                            text = "${filteredResources.size} demo " +
                                    "result(s) for $selectedRegion",
                            style = MaterialTheme.typography.titleMedium
                        )

                        if (filteredResources.isEmpty()) {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement =
                                        Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("No matching demo resources.")

                                    Text(
                                        "Try another contact method or " +
                                                "reset your filters. This demo " +
                                                "does not represent all real " +
                                                "support available."
                                    )

                                    TextButton(onClick = resetFilters) {
                                        Text("Show all in this region")
                                    }
                                }
                            }
                        }

                        filteredResources.forEach { item ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement =
                                        Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography
                                            .titleMedium
                                    )

                                    Text(
                                        text = item.need.label,
                                        style = MaterialTheme.typography
                                            .labelLarge
                                    )

                                    Text(item.summary)

                                    Text(
                                        "Contact options: " +
                                                item.contactMethods.joinToString {
                                                    it.label
                                                }
                                    )

                                    Text(
                                        text = "Why this matches",
                                        style = MaterialTheme.typography
                                            .labelLarge
                                    )

                                    Text(
                                        buildString {
                                            append(
                                                "Listed in the demo for " +
                                                        item.region + "."
                                            )
                                            if (selectedNeed != ALL_NEEDS) {
                                                append(
                                                    " Matches your selected need."
                                                )
                                            }
                                            if (
                                                selectedMethod != ALL_METHODS
                                            ) {
                                                append(
                                                    " Offers your selected " +
                                                            "contact method in " +
                                                            "this example."
                                                )
                                            }
                                        }
                                    )

                                    TextButton(
                                        onClick = {
                                            selectedResource = item
                                        }
                                    ) {
                                        Text("View details")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResourceDropdown(
    label: String,
    selected: String,
    options: List<String>,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium
        )

        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(selected)
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (option == selected) {
                                    "✓ $option"
                                } else {
                                    option
                                }
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelected(option)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ResourceDetails(
    resource: SupportResource,
    modifier: Modifier = Modifier
) {
    val initialMessage = openingMessage(resource.need)

    var contactMessage by remember(resource.id) {
        mutableStateOf(initialMessage)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = resource.name,
            style = MaterialTheme.typography.headlineSmall
        )

        Text(
            text = "FICTIONAL DEMO — not a real service.",
            style = MaterialTheme.typography.labelLarge
        )

        Text("${resource.region} · ${resource.need.label}")
        Text(resource.summary)

        Text(
            "Example contact options: " +
                    resource.contactMethods.joinToString { it.label }
        )

        Text(
            text = "What happens next?",
            style = MaterialTheme.typography.titleMedium
        )

        Text(resource.exampleProcess)

        Text(
            "Real contact processes, hours, costs, eligibility and " +
                    "availability have not been verified for these examples."
        )

        Text(
            text = "Questions you could ask",
            style = MaterialTheme.typography.titleMedium
        )

        Text(
            "• What support do you offer?\n" +
                    "• Who can use your service?\n" +
                    "• Is an appointment required?\n" +
                    "• Are there any costs?"
        )

        Text(
            text = "Help me take the first step",
            style = MaterialTheme.typography.titleMedium
        )

        Text(
            "Prepare what you would like to say. This page does not " +
                    "send or save your message. Edits clear when you " +
                    "leave these details."
        )

        OutlinedTextField(
            value = contactMessage,
            onValueChange = {
                if (it.length <= 1000) {
                    contactMessage = it
                }
            },
            label = { Text("Your opening message") },
            supportingText = {
                Text("${contactMessage.length}/1000 characters")
            },
            modifier = Modifier.fillMaxWidth(),
            minLines = 4,
            maxLines = 8
        )

        TextButton(
            onClick = {
                contactMessage = initialMessage
            }
        ) {
            Text("Reset message")
        }

        Text(
            "No calls, messages or websites are launched from " +
                    "these fictional listings.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

private fun openingMessage(need: ResourceNeed): String {
    return when (need) {
        ResourceNeed.HOUSING ->
            "Hi, I'm looking for information about temporary " +
                    "accommodation. Could you explain your options " +
                    "and how to access them?"

        ResourceNeed.CONVERSATION ->
            "Hi, I'd like to speak with someone about support " +
                    "options. Could you explain how your service works?"

        ResourceNeed.ESSENTIALS ->
            "Hi, I'm looking for help accessing food or essential " +
                    "supplies. Could you explain what support is " +
                    "available and any requirements?"
    }
}