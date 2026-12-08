package com.example.androidapp.pages.resources

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.androidapp.repository.SituationRepository
import com.example.androidapp.security.trackPrivacyInteraction
import com.example.androidapp.ui.components.AmicaBackButton
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaLoading
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaSectionTitle
import com.example.androidapp.ui.components.AmicaSubtitle
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaTextField
import com.example.androidapp.ui.components.AmicaTitle
import com.example.androidapp.ui.theme.AmicaBurntOrange
import com.example.androidapp.ui.theme.AmicaCream
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import java.net.URI

private const val ALL = "All"

private val regions = linkedMapOf(
    "CA-AB" to "Alberta",
    "CA-BC" to "British Columbia"
)

private val needs = linkedMapOf(
    ALL to "All resources",
    "GENERAL" to "Find local services",
    "HOUSING" to "Somewhere to stay",
    "CONVERSATION" to "Someone to talk to",
    "ESSENTIALS" to "Food and essentials"
)

private val methods = linkedMapOf(
    ALL to "Any contact method",
    "PHONE" to "Phone",
    "TEXT" to "Text-based contact",
    "IN_PERSON" to "In person",
    "WEBSITE" to "Website / online directory"
)

private data class SupportResource(
    val id: String,
    val name: String,
    val need: String,
    val summary: String,
    val contactMethods: List<String>,
    val exampleProcess: String,
    val isDemo: Boolean,
    val websiteUrl: String?,
    val phoneNumber: String?,
    val hoursNote: String?,
    val lastReviewed: String?,
    val open24x7: Boolean
)

// Optional contact fields are validated independently: a bad contact value
// hides that action without hiding an otherwise valid listing.
private fun validWebsite(value: String?): String? {
    val cleaned = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return runCatching {
        val uri = URI(cleaned)
        cleaned.takeIf {
            uri.scheme.equals("https", ignoreCase = true) &&
                    !uri.host.isNullOrBlank() &&
                    uri.rawUserInfo == null &&
                    (uri.port == -1 || uri.port == 443)
        }
    }.getOrNull()
}

private fun validPhone(value: String?): String? {
    val cleaned = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (!cleaned.matches(Regex("[+0-9() .-]+"))) return null
    val normalized = cleaned.filter { it in '0'..'9' || it == '+' }
    return normalized.takeIf { it.matches(Regex("[+]?[0-9]{3,15}")) }
}

// Reject malformed records instead of displaying misleading details.
private fun parseResource(
    document: DocumentSnapshot
): SupportResource? {
    val data = document.data ?: return null

    fun text(field: String): String? =
        (data[field] as? String)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    if (data["published"] != true) return null

    val name = text("name") ?: return null
    val need = text("need") ?: return null
    val summary = text("summary") ?: return null
    val process = text("exampleProcess") ?: return null
    val isDemo = data["isDemo"] as? Boolean ?: return null

    if (need == ALL || need !in needs) return null

    val rawMethods = data["contactMethods"] as? List<*>
        ?: return null

    if (rawMethods.isEmpty()) return null

    val contactMethods = rawMethods.map { value ->
        val method = value as? String ?: return null
        if (method == ALL || method !in methods) return null
        method
    }.distinct()

    return SupportResource(
        id = document.id,
        name = name,
        need = need,
        summary = summary,
        contactMethods = contactMethods,
        exampleProcess = process,
        isDemo = isDemo,
        websiteUrl = validWebsite(text("websiteUrl")),
        phoneNumber = validPhone(text("phoneNumber")),
        hoursNote = text("hoursNote"),
        lastReviewed = text("lastReviewed"),
        open24x7 = data["open24x7"] == true
    )
}

@Composable
fun ResourcesScreen(
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
    onGuidanceClick: () -> Unit = {}
) {
    val auth = remember { FirebaseAuth.getInstance() }

    var uid by remember {
        mutableStateOf(auth.currentUser?.uid)
    }

    var regionId by remember {
        mutableStateOf<String?>(null)
    }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener {
            uid = it.currentUser?.uid
        }

        auth.addAuthStateListener(listener)

        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    // Kept above the key below, so choosing a region doesn't collapse the card.
    var hotlinesExpanded by rememberSaveable(uid) { mutableStateOf(false) }

    // Changing accounts or regions disposes the previous region's state.
    key(uid, regionId) {
        RegionResourcesContent(
            uid = uid,
            regionId = regionId,
            hotlinesExpanded = hotlinesExpanded,
            onHotlinesExpandedChange = { hotlinesExpanded = it },
            onRegionSelected = { regionId = it },
            onBack = onBack,
            onGuidanceClick = onGuidanceClick,
            onQuickExit = {
                regionId = null
                onQuickExit()
            }
        )
    }
}

@Composable
private fun RegionResourcesContent(
    uid: String?,
    regionId: String?,
    hotlinesExpanded: Boolean,
    onHotlinesExpandedChange: (Boolean) -> Unit,
    onRegionSelected: (String) -> Unit,
    onBack: () -> Unit,
    onQuickExit: () -> Unit,
    onGuidanceClick: () -> Unit
) {
    val db = remember { FirebaseFirestore.getInstance() }

    var resources by remember {
        mutableStateOf<List<SupportResource>>(emptyList())
    }

    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var skippedRecords by remember { mutableStateOf(0) }
    var retry by remember { mutableStateOf(0) }

    var selectedNeed by remember { mutableStateOf(ALL) }
    var selectedMethod by remember { mutableStateOf(ALL) }
    var only24x7 by remember { mutableStateOf(false) }
    // From the optional setup question; read only on this phone.
    val situationContext = LocalContext.current
    val suggestedNeeds = remember {
        SituationLogic.resourceNeeds(SituationRepository(situationContext).load())
    }
    var suggestedOnly by remember { mutableStateOf(suggestedNeeds.isNotEmpty()) }
    var selectedId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(uid, regionId, retry) {
        var disposed = false

        resources = emptyList()
        selectedId = null
        error = null
        skippedRecords = 0
        loading = uid != null && regionId != null

        val registration =
            if (uid != null && regionId != null) {
                db.collection("regionalResources")
                    .document(regionId)
                    .collection("resources")
                    .whereEqualTo("published", true)
                    .addSnapshotListener(
                        MetadataChanges.INCLUDE
                    ) { snapshot, exception ->
                        if (!disposed) {
                            when {
                                exception != null -> {
                                    resources = emptyList()
                                    selectedId = null
                                    loading = false
                                    Log.w(
                                        "Resources",
                                        "Listing load failed: ${exception.code.name}"
                                    )
                                    error =
                                        "Could not load resources. " +
                                                "Check your connection and access, " +
                                                "then retry."
                                }

                                snapshot == null -> {
                                    resources = emptyList()
                                    selectedId = null
                                    loading = false
                                    error = "No response received. Please retry."
                                }

                                snapshot.metadata.isFromCache -> {
                                    // Avoid presenting stale publication
                                    // information as a current server result.
                                    resources = emptyList()
                                    selectedId = null
                                    loading = true
                                    error = null
                                }

                                else -> {
                                    val parsed = snapshot.documents
                                        .mapNotNull { parseResource(it) }
                                        .sortedBy { it.name.lowercase() }

                                    resources = parsed
                                    skippedRecords =
                                        snapshot.documents.size - parsed.size

                                    if (
                                        selectedId != null &&
                                        parsed.none { it.id == selectedId }
                                    ) {
                                        selectedId = null
                                    }

                                    loading = false
                                    error = null
                                }
                            }
                        }
                    }
            } else {
                null
            }

        onDispose {
            disposed = true
            registration?.remove()
        }
    }

    val selectedResource = resources.firstOrNull {
        it.id == selectedId
    }

    val filteredResources = SituationLogic.rank(
        resources.filter { resource ->
            ResourceFilters.matches(resource.need, resource.contactMethods, resource.open24x7,
                selectedNeed, selectedMethod, only24x7, ALL,
                if (suggestedOnly) suggestedNeeds else emptySet())
        },
        suggestedNeeds
    ) { it.need }

    val resetFilters: () -> Unit = {
        selectedNeed = ALL
        selectedMethod = ALL
        only24x7 = false
        suggestedOnly = false
    }

    val handleBack: () -> Unit = {
        if (selectedId != null) {
            selectedId = null
        } else {
            onBack()
        }
    }

    BackHandler(onBack = handleBack)

    AmicaScreen(
        modifier = Modifier.trackPrivacyInteraction(),
        scrollable = false,
        bottomClearance = 0.dp
    ) {
        Spacer(Modifier.height(6.dp))

        AmicaBackButton(
            onClick = handleBack,
            contentDescription = if (selectedResource == null) {
                "Back"
            } else {
                "Back to results"
            }
        )

        if (selectedResource != null) {
            key(selectedResource.id) {
                ResourceDetails(
                    resource = selectedResource,
                    regionName = regions[regionId].orEmpty(),
                    onQuickExit = onQuickExit,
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
                Column {
                    AmicaTitle("Resources")
                    Spacer(Modifier.height(4.dp))
                    AmicaSubtitle(
                        "Find support near you, or keep your own hotlines close."
                    )
                }

                GuidanceCard(
                    enabled = uid != null,
                    onClick = onGuidanceClick
                )

                if (uid == null) {
                    SignedOutState()
                } else {
                    MySupportHotlinesSection(
                        uid = uid,
                        expanded = hotlinesExpanded,
                        onExpandedChange = onHotlinesExpandedChange,
                        onQuickExit = onQuickExit
                    )

                    AmicaSectionTitle("Find support")

                    RegionPicker(
                        selected = regionId,
                        regions = regions,
                        onSelected = onRegionSelected
                    )

                    when {
                        regionId == null -> {
                            ChooseRegionState()
                        }

                        error != null -> {
                            ListingsErrorState(
                                message = error.orEmpty(),
                                onRetry = { retry++ }
                            )
                        }

                        loading -> {
                            ListingsLoadingState(onRetry = { retry++ })
                        }

                        else -> {
                            if (skippedRecords > 0) {
                                SkippedListingsState()
                            }

                            if (resources.isEmpty()) {
                                NoListingsState()
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterMenuChip(
                                        label = "Need",
                                        value = if (selectedNeed == ALL) {
                                            "All"
                                        } else {
                                            needs[selectedNeed].orEmpty()
                                        },
                                        active = selectedNeed != ALL,
                                        selected = selectedNeed,
                                        options = needs,
                                        onSelected = { selectedNeed = it },
                                        modifier = Modifier.weight(1f)
                                    )

                                    FilterMenuChip(
                                        label = "Contact",
                                        value = if (selectedMethod == ALL) {
                                            "Any"
                                        } else {
                                            methods[selectedMethod].orEmpty()
                                        },
                                        active = selectedMethod != ALL,
                                        selected = selectedMethod,
                                        options = methods,
                                        onSelected = { selectedMethod = it },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (suggestedNeeds.isNotEmpty()) {
                                        ToggleFilterChip(
                                            label = "Suggested for you",
                                            selected = suggestedOnly,
                                            onClick = { suggestedOnly = !suggestedOnly }
                                        )
                                    }
                                    ToggleFilterChip(
                                        label = "24/7 only",
                                        selected = only24x7,
                                        onClick = { only24x7 = !only24x7 }
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = AmicaDimens.MinTouchTarget),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AmicaSectionTitle(
                                        text = resultCount(filteredResources.size),
                                        modifier = Modifier.weight(1f)
                                    )

                                    if (selectedNeed != ALL || selectedMethod != ALL || only24x7 || suggestedOnly) {
                                        AmicaTextButton(onClick = resetFilters) {
                                            Text("Reset")
                                        }
                                    }
                                }

                                if (resources.any { it.isDemo }) {
                                    Text(
                                        "Listings marked DEMO are " +
                                                "fictional, not real services.",
                                        style = AmicaText.Label
                                    )
                                }

                                if (filteredResources.isEmpty()) {
                                    NoMatchesState()
                                }

                                filteredResources.forEach { resource ->
                                    ResourceResultCard(
                                        resource = resource,
                                        onClick = { selectedId = resource.id }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(AmicaDimens.QuickExitClearance))
            }
        }
    }
}

@Composable
private fun SignedOutState() {
    ResourceState(
        icon = Icons.Outlined.Lock,
        text = "Sign in to browse regional resources."
    )
}

@Composable
private fun ChooseRegionState() {
    ResourceState(
        icon = Icons.Outlined.Place,
        text = "Select a region to begin."
    )
}

@Composable
private fun ListingsErrorState(
    message: String,
    onRetry: () -> Unit
) {
    ResourceState(
        icon = Icons.Outlined.ErrorOutline,
        text = message,
        isError = true,
        action = {
            AmicaTextButton(onClick = onRetry) {
                Text("Retry")
            }
        }
    )
}

@Composable
private fun ListingsLoadingState(onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AmicaLoading()

        Text(
            text = "Waiting for current resources. " +
                    "An internet connection is required.",
            style = AmicaText.Subtitle,
            textAlign = TextAlign.Center
        )

        AmicaTextButton(onClick = onRetry) {
            Text("Retry")
        }
    }
}

@Composable
private fun SkippedListingsState() {
    ResourceState(
        icon = Icons.Outlined.Info,
        text = "Some listings could not be " +
                "displayed because their " +
                "information is incomplete."
    )
}

@Composable
private fun NoListingsState() {
    ResourceState(
        icon = Icons.Outlined.SearchOff,
        text = "No resource listings are available " +
                "here yet. This does not mean " +
                "support is unavailable in " +
                "your region."
    )
}

@Composable
private fun NoMatchesState() {
    ResourceState(
        icon = Icons.Outlined.SearchOff,
        text = "No listings match these filters. " +
                "Try another contact method " +
                "or browse all resources."
    )
}

private fun resultCount(count: Int): String =
    if (count == 1) "1 result" else "$count results"

@Composable
private fun ResourceResultCard(
    resource: SupportResource,
    onClick: () -> Unit
) {
    ResourceCard(
        onClick = onClick,
        modifier = Modifier.semantics {
            onClick(label = "View details", action = null)
        }
    ) {
        if (resource.isDemo) {
            DemoChip()
            Text("Demo · fictional resource", style = AmicaText.Label)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = resource.name,
                style = AmicaText.CardTitle,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = AmicaTeal
            )
        }

        ChipRow(listOfNotNull(needs[resource.need].orEmpty(), "24/7".takeIf { resource.open24x7 }))

        Text(
            text = resource.summary,
            style = AmicaText.Subtitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        ContactMethodIcons(
            contactMethods = resource.contactMethods,
            methods = methods
        )
    }
}

@Composable
private fun ResourceDetails(
    resource: SupportResource,
    regionName: String,
    onQuickExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val initialMessage = when (resource.need) {
        "GENERAL" ->
            "Hi, I'm looking for local support services. Could you help " +
                    "me find options in my community and explain how to access them?"

        "HOUSING" ->
            "Hi, I'm looking for information about temporary " +
                    "accommodation. Could you explain your options " +
                    "and how to access them?"

        "CONVERSATION" ->
            "Hi, I'd like to speak with someone about support " +
                    "options. Could you explain how your service works?"

        else ->
            "Hi, I'm looking for help accessing food or essential " +
                    "supplies. Could you explain what support is " +
                    "available and any requirements?"
    }

    var contactMessage by remember(resource.id) {
        mutableStateOf(initialMessage)
    }

    var prepareExpanded by remember(resource.id) {
        mutableStateOf(false)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AmicaTitle(resource.name)

        if (resource.isDemo) {
            DemoChip()
            Text(
                "Demo · not a real service",
                style = AmicaText.Label
            )
        }

        ChipRow(listOfNotNull(regionName, needs[resource.need].orEmpty(), "24/7".takeIf { resource.open24x7 }))


        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Listed contact options", style = AmicaText.Label)
            ChipRow(resource.contactMethods.map { methods[it].orEmpty() })
        }

        ResourceCard {
            AmicaSectionTitle("About")
            Text(resource.summary, style = AmicaText.Body)
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (resource.isDemo) {
                    "What happens next? · Example only"
                } else {
                    "What happens next?"
                },
                style = AmicaText.CardTitle
            )
            Text(resource.exampleProcess, style = AmicaText.Body)
        }

        if (
            !resource.isDemo &&
            (resource.hoursNote != null || resource.lastReviewed != null)
        ) {
            ResourceCard {
                Row {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = AmicaTeal
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        resource.hoursNote?.let {
                            Text("Service hours: $it", style = AmicaText.Body)
                        }
                        resource.lastReviewed?.let {
                            Text(
                                text = "Listing checked: $it. Details can change; confirm with the provider.",
                                style = AmicaText.Subtitle
                            )
                        }
                    }
                }
            }
        }

        key(resource.websiteUrl, resource.phoneNumber, resource.isDemo, resource.contactMethods) {
            ResourceContactActions(resource, onQuickExit)
        }

        if (resource.isDemo) {
            Text(
                "Real hours, costs, eligibility and availability " +
                        "have not been verified for this fictional example."
            )
        }

        CollapsibleCard(
            title = "Prepare to reach out",
            icon = Icons.Outlined.ChatBubbleOutline,
            expanded = prepareExpanded,
            onExpandedChange = { prepareExpanded = it }
        ) {
            Text("Questions you could ask", style = AmicaText.CardTitle)

            BulletList(
                listOf(
                    "What support do you offer?",
                    "Who can use your service?",
                    "Is an appointment required?",
                    "Are there any costs?"
                )
            )

            Text("Help me take the first step", style = AmicaText.CardTitle)

            Text(
                text = "Prepare what you would like to say. This page does not " +
                        "send or save your message. Edits clear when you " +
                        "leave these details.",
                style = AmicaText.Subtitle
            )

            AmicaTextField(
                value = contactMessage,
                onValueChange = {
                    if (it.length <= 1000) {
                        contactMessage = it
                    }
                },
                label = "Your opening message",
                supportingText = "${contactMessage.length}/1000 characters",
                minLines = 4,
                maxLines = 8,
                singleLine = false
            )

            AmicaTextButton(
                onClick = {
                    contactMessage = initialMessage
                }
            ) {
                Text("Reset message")
            }

            Text(
                "Your opening message stays on this page. It is not passed to the website or dialler.",
                style = AmicaText.Caption
            )
        }

        Spacer(Modifier.height(AmicaDimens.QuickExitClearance))
    }
}

// Confirmation stays inside the protected screen, avoiding a separate dialog
// window that could activate the existing focus-loss privacy guard.
@Composable
private fun ResourceContactActions(
    resource: SupportResource,
    onQuickExit: () -> Unit
) {
    if (resource.isDemo) return

    val context = LocalContext.current
    val website = resource.websiteUrl
    val phone = resource.phoneNumber?.takeIf { "PHONE" in resource.contactMethods }
    var pendingAction by remember { mutableStateOf<String?>(null) }
    var launchError by remember { mutableStateOf<String?>(null) }

    ResourceCard {
        AmicaSectionTitle("Contact")

        if (website == null && phone == null) {
            Text("No usable website or phone number has been added to this listing yet.")
        }

        website?.let { url ->
            ContactButton(
                text = "Open website",
                detail = url,
                onClick = {
                    pendingAction = "website"
                    launchError = null
                }
            )
        }

        phone?.let { number ->
            ContactButton(
                text = "Open dialler",
                detail = number,
                onClick = {
                    pendingAction = "phone"
                    launchError = null
                }
            )
        }

        val action = pendingAction
        if (action != null) {
            val isWebsite = action == "website"
            val target = if (isWebsite) website else phone
            if (target != null) {
                ResourceCard(
                    fill = AmicaCream,
                    modifier = Modifier.scrollIntoViewOnOpen(action)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isWebsite) "Open this website?" else "Open the phone dialler?",
                            style = AmicaText.CardTitle,
                            fontWeight = FontWeight.Bold
                        )
                        Text(target)
                        InfoBox {
                            Text(
                                "This opens another app. Amica will close to your cover screen " +
                                        "and clear your draft message. Its privacy protections " +
                                        "do not cover the other app."
                            )
                            Text(
                                if (isWebsite) {
                                    "The website may appear in browser history."
                                } else {
                                    "No call is placed automatically. If you place a call, " +
                                            "it may appear in call history or phone records."
                                }
                            )
                        }
                        AmicaPrimaryButton(modifier = Modifier.fillMaxWidth(), onClick = {
                            // Revalidate at launch, and never pass the user's draft.
                            val destination = if (isWebsite) validWebsite(target) else validPhone(target)
                            if (destination == null) {
                                pendingAction = null
                                launchError = "This contact detail is not valid."
                            } else {
                                val intent = if (isWebsite) {
                                    Intent(Intent.ACTION_VIEW, Uri.parse(destination)).apply {
                                        addCategory(Intent.CATEGORY_BROWSABLE)
                                    }
                                } else {
                                    Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", destination, null))
                                }
                                pendingAction = null
                                val launched = try {
                                    context.startActivity(intent)
                                    true
                                } catch (_: ActivityNotFoundException) {
                                    launchError = "No app is available to open this contact option."
                                    false
                                } catch (_: SecurityException) {
                                    launchError = "This device could not open this contact option."
                                    false
                                }
                                if (launched) onQuickExit()
                            }
                        }) {
                            Text(if (isWebsite) "Continue to website" else "Continue to dialler")
                        }
                        AmicaTextButton(onClick = { pendingAction = null }) {
                            Text("Stay here")
                        }
                    }
                }
            }
        }

        launchError?.let { Text(it, style = AmicaText.Subtitle, color = AmicaBurntOrange) }
    }
}

private val previewResource = SupportResource(
    id = "preview",
    name = "Example community service",
    need = "GENERAL",
    summary = "Helps people find local support, and explains how to reach it.",
    contactMethods = listOf("PHONE", "TEXT", "IN_PERSON", "WEBSITE"),
    exampleProcess = "Call and describe what you need.",
    isDemo = true,
    websiteUrl = null,
    phoneNumber = null,
    hoursNote = null,
    lastReviewed = null,
    open24x7 = true
)

@Preview(name = "Resource details", showBackground = true, widthDp = 412, heightDp = 1300)
@Composable
private fun ResourceDetailsPreview() {
    AndroidAppTheme {
        AmicaScreen(scrollable = false, bottomClearance = 0.dp) {
            AmicaBackButton(onClick = {}, contentDescription = "Back to results")
            ResourceDetails(
                resource = previewResource,
                regionName = "Alberta",
                onQuickExit = {}
            )
        }
    }
}

@Preview(name = "Resource results", showBackground = true, widthDp = 412, heightDp = 1000)
@Composable
private fun ResourceResultsPreview() {
    AndroidAppTheme {
        AmicaScreen(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AmicaBackButton(onClick = {})
            AmicaTitle("Resources")
            GuidanceCard(enabled = true, onClick = {})
            AmicaSectionTitle("Find support")
            RegionPicker(selected = "CA-AB", regions = regions, onSelected = {})
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterMenuChip(
                    label = "Need",
                    value = "Somewhere to stay",
                    active = true,
                    selected = "HOUSING",
                    options = needs,
                    onSelected = {},
                    modifier = Modifier.weight(1f)
                )
                FilterMenuChip(
                    label = "Contact",
                    value = "Any",
                    active = false,
                    selected = ALL,
                    options = methods,
                    onSelected = {},
                    modifier = Modifier.weight(1f)
                )
            }
            AmicaSectionTitle(resultCount(2))
            ResourceResultCard(resource = previewResource, onClick = {})
            ResourceResultCard(
                resource = previewResource.copy(
                    isDemo = false,
                    contactMethods = listOf("PHONE")
                ),
                onClick = {}
            )
        }
    }
}

@Preview(name = "Demo card", showBackground = true, widthDp = 412)
@Composable
private fun DemoCardPreview() {
    AndroidAppTheme {
        AmicaScreen(bottomClearance = 16.dp) {
            Spacer(Modifier.height(16.dp))
            ResourceResultCard(resource = previewResource, onClick = {})
        }
    }
}

@Preview(name = "Real listing details", showBackground = true, widthDp = 412, heightDp = 1100)
@Composable
private fun RealResourceDetailsPreview() {
    AndroidAppTheme {
        AmicaScreen(scrollable = false, bottomClearance = 0.dp) {
            AmicaBackButton(onClick = {}, contentDescription = "Back to results")
            ResourceDetails(
                resource = previewResource.copy(
                    isDemo = false,
                    websiteUrl = "https://example.org/support",
                    phoneNumber = "7805550100",
                    hoursNote = "Weekdays, 9 to 5",
                    lastReviewed = "November 2026"
                ),
                regionName = "Alberta",
                onQuickExit = {}
            )
        }
    }
}

@Composable
private fun StatePreview(content: @Composable () -> Unit) {
    AndroidAppTheme {
        AmicaScreen(bottomClearance = 16.dp) {
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}

@Preview(name = "State: signed out", showBackground = true, widthDp = 412, heightDp = 260)
@Composable
private fun SignedOutPreview() = StatePreview { SignedOutState() }

@Preview(name = "State: choose a region", showBackground = true, widthDp = 412, heightDp = 260)
@Composable
private fun ChooseRegionPreview() = StatePreview { ChooseRegionState() }

@Preview(name = "State: loading", showBackground = true, widthDp = 412, heightDp = 300)
@Composable
private fun ListingsLoadingPreview() = StatePreview { ListingsLoadingState(onRetry = {}) }

@Preview(name = "State: error", showBackground = true, widthDp = 412, heightDp = 320)
@Composable
private fun ListingsErrorPreview() = StatePreview {
    ListingsErrorState(
        message = "Could not load resources. Check your connection and access, then retry.",
        onRetry = {}
    )
}

@Preview(name = "State: some unreadable", showBackground = true, widthDp = 412, heightDp = 280)
@Composable
private fun SkippedListingsPreview() = StatePreview { SkippedListingsState() }

@Preview(name = "State: no listings", showBackground = true, widthDp = 412, heightDp = 300)
@Composable
private fun NoListingsPreview() = StatePreview { NoListingsState() }

@Preview(name = "State: no matches", showBackground = true, widthDp = 412, heightDp = 300)
@Composable
private fun NoMatchesPreview() = StatePreview { NoMatchesState() }
