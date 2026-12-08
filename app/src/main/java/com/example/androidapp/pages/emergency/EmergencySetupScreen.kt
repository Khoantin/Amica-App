package com.example.androidapp.pages.emergency

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.example.androidapp.notifications.WeatherNotifications
import com.example.androidapp.security.LocalPrivacyExternalInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AmicaCream
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.androidapp.data.TrustedContact
import com.example.androidapp.data.TrustedContactRepository
import com.example.androidapp.data.EmergencySetupRules
import com.example.androidapp.connectivity.Connectivity
import com.example.androidapp.data.ContactLinkRepository
import com.example.androidapp.data.toContactLinkMessage
import com.example.androidapp.data.isLinkNeedsVerification
import com.example.androidapp.pages.emailverification.VerifyEmailCard
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.androidapp.data.EmergencyDispatcher
import com.example.androidapp.data.EmergencySmsSender
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaSectionTitle
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextField
import com.example.androidapp.ui.components.AmicaTheme
import com.example.androidapp.ui.components.AmicaTopBar
import com.example.androidapp.security.PrivacyDialogFocus
import com.example.androidapp.security.trackPrivacyInteraction
import com.example.androidapp.pages.contacts.ContactLinkSection
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmergencySetupScreen(
    onBack: () -> Unit,
    onOpenInbox: () -> Unit,
    onOpenSend: () -> Unit,
    onOpenTimer: () -> Unit
)  {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    val repository = remember { TrustedContactRepository(db) }
    val linkRepository = remember { ContactLinkRepository() }

    var receiveInApp by remember { mutableStateOf(false) }

    var contacts by remember {
        mutableStateOf<List<TrustedContact>>(emptyList())
    }
    var selectedIds by remember {
        mutableStateOf<Set<String>>(emptySet())
    }
    var savedIds by remember {
        mutableStateOf<Set<String>>(emptySet())
    }

    var message by remember { mutableStateOf("") }
    var savedMessage by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var loaded by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var savedNote by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    var generation by remember { mutableStateOf(0) }
    var activeUid by remember { mutableStateOf<String?>(null) }
    var showDiscard by remember { mutableStateOf(false) }
    var needsVerification by remember { mutableStateOf(false) }
    var contactsExpanded by remember { mutableStateOf(false) }
    var messageExpanded by remember { mutableStateOf(false) }
    var receivingExpanded by remember { mutableStateOf(false) }
    var notificationsExpanded by remember { mutableStateOf(false) }
    var gestureExpanded by remember { mutableStateOf(false) }
    var voiceExpanded by remember { mutableStateOf(false) }
    var duressExpanded by remember { mutableStateOf(false) }

    val dirty =
        loaded && (selectedIds != savedIds || message != savedMessage)

    // Notification permission is asked for here, never on the weather cover.
    val context = LocalContext.current
    val externalInteraction = LocalPrivacyExternalInteraction.current
    var notificationsAllowed by remember {
        mutableStateOf(WeatherNotifications.canPost(context))
    }
    var notificationsDenied by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        externalInteraction(false)
        notificationsAllowed = WeatherNotifications.canPost(context)
        notificationsDenied = !granted
    }

    // Device SMS (E4). Only the contact's flag is saved to the account.
    var smsExplainFor by remember { mutableStateOf<String?>(null) }
    var smsPermissionGranted by remember { mutableStateOf(EmergencySmsSender.hasPermission(context)) }

    fun setSms(contactId: String, enabled: Boolean) {
        val uid = activeUid
        if (uid == null || auth.currentUser?.uid != uid) {
            error = "Please sign in again."
            return
        }
        val requestGeneration = generation
        saving = true
        error = null
        notice = null
        repository.setContactEmergencySms(uid, contactId, enabled) { result ->
            if (generation != requestGeneration || auth.currentUser?.uid != uid) return@setContactEmergencySms
            saving = false
            result.onSuccess {
                contacts = contacts.map { if (it.id == contactId) it.copy(emergencySmsRecipient = enabled) else it }
                notice = EmergencySetupRules.savedNotice("Contact SMS preference saved.", Connectivity.state.value.internet)
            }.onFailure {
                error = (it as? IllegalStateException)?.message
                    ?: "Could not confirm the SMS preference. Reopen this screen to check before retrying."
            }
        }
    }

    fun setEmail(contactId: String, enabled: Boolean) {
        val uid = activeUid
        if (uid == null || auth.currentUser?.uid != uid) {
            error = "Please sign in again."
            return
        }
        val requestGeneration = generation
        saving = true
        error = null
        notice = null
        repository.setContactEmergencyEmail(uid, contactId, enabled) { result ->
            if (generation != requestGeneration || auth.currentUser?.uid != uid) return@setContactEmergencyEmail
            saving = false
            result.onSuccess {
                contacts = contacts.map { if (it.id == contactId) it.copy(emergencyEmailOptIn = enabled) else it }
                notice = EmergencySetupRules.savedNotice("Contact email preference saved.", Connectivity.state.value.internet)
            }.onFailure {
                error = (it as? IllegalStateException)?.message
                    ?: "Could not confirm the email preference. Reopen this screen to check before retrying."
            }
        }
    }

    // The contact waiting for the SMS permission answer; turned on whatever the answer.
    var smsPermissionFor by remember { mutableStateOf<String?>(null) }
    var smsPermissionDenied by remember { mutableStateOf(false) }
    val smsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        externalInteraction(false)
        smsPermissionGranted = granted
        smsPermissionDenied = !granted
        smsPermissionFor?.let { setSms(it, true) }
        smsPermissionFor = null
    }

    fun requestSmsPermission(contactId: String?) {
        smsPermissionFor = contactId
        // The system dialog takes focus; don't let the privacy guard exit.
        externalInteraction(true)
        try {
            smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
        } catch (_: Exception) {
            externalInteraction(false)
            smsPermissionFor = null
            smsPermissionDenied = true
            contactId?.let { setSms(it, true) }
        }
    }

    // It can change in the phone's settings while this screen is open.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) smsPermissionGranted = EmergencySmsSender.hasPermission(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (smsPermissionDenied) {
        AlertDialog(
            modifier = Modifier.trackPrivacyInteraction(),
            onDismissRequest = { smsPermissionDenied = false },
            title = { Text("Texts can't be sent") },
            text = {
                PrivacyDialogFocus()
                Text(EmergencySmsLogic.PERMISSION_WARNING + " Until then, you'd have to send each text from your Messages " +
                        "app, and the hidden trigger and voice phrase can't send any.")
            },
            confirmButton = {
                TextButton(onClick = { smsPermissionDenied = false }) { Text("OK") }
            }
        )
    }

    smsExplainFor?.let { contactId ->
        AlertDialog(
            modifier = Modifier.trackPrivacyInteraction(),
            onDismissRequest = { smsExplainFor = null },
            title = { Text("Send emergency texts from this phone?") },
            text = {
                PrivacyDialogFocus()
                Text(EmergencySmsLogic.SMS_PRIVACY_NOTE)
            },
            confirmButton = {
                TextButton(onClick = {
                    smsExplainFor = null
                    if (EmergencySmsSender.hasPermission(context)) {
                        smsPermissionGranted = true
                        setSms(contactId, true)
                    } else {
                        requestSmsPermission(contactId)
                    }
                }) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = { smsExplainFor = null }) { Text("Not now") }
            }
        )
    }

    DisposableEffect(auth, db, repository, reload) {
        var disposed = false

        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            generation++
            val requestGeneration = generation
            val uid = firebaseAuth.currentUser?.uid

            activeUid = uid
            contacts = emptyList()
            selectedIds = emptySet()
            savedIds = emptySet()
            message = ""
            savedMessage = ""
            receiveInApp = false
            loaded = false
            saving = false
            error = null
            notice = null
            savedNote = null
            showDiscard = false
            needsVerification = false
            loading = uid != null

            fun isCurrent(): Boolean =
                !disposed &&
                        generation == requestGeneration &&
                        auth.currentUser?.uid == uid

            if (uid == null) {
                error = "Please sign in to configure emergency contacts."
            } else {
                repository.getContacts(uid) { contactResult ->
                    if (isCurrent()) {
                        contactResult.fold(
                            onSuccess = { loadedContacts ->
                                db.collection("users")
                                    .document(uid)
                                    .collection("emergencySettings")
                                    .document("preset")
                                    // The phone's copy when offline: setup and Prepare alert must work without internet.
                                    .get(Source.DEFAULT)
                                    .addOnSuccessListener { settings ->
                                        if (isCurrent()) {
                                            savedNote = EmergencySetupRules.loadedNote(settings.metadata.isFromCache)
                                            contacts = loadedContacts.sortedBy {
                                                it.name.lowercase()
                                            }

                                            val initialIds = loadedContacts
                                                .filter { it.emergencyContact }
                                                .map { it.id }
                                                .toSet()

                                            val initialMessage =
                                                settings.getString("message")
                                                    ?: EmergencyAlertLogic.DEFAULT_MESSAGE

                                            selectedIds = initialIds
                                            savedIds = initialIds
                                            message = initialMessage
                                            savedMessage = initialMessage

                                            receiveInApp =
                                                settings.getBoolean("receiveInApp")
                                                    ?: false

                                            loading = false
                                            loaded = true
                                        }
                                    }
                                    .addOnFailureListener {
                                        if (isCurrent()) {
                                            loading = false
                                            error =
                                                // Only when this phone has no copy at all.
                                                "Unable to load emergency settings. Check your connection and retry."
                                        }
                                    }
                            },
                            onFailure = {
                                loading = false
                                error = "Unable to load contacts. Please retry."
                            }
                        )
                    }
                }
            }
        }

        auth.addAuthStateListener(listener)

        onDispose {
            disposed = true
            generation++
            auth.removeAuthStateListener(listener)
        }
    }

    // Links through the server, then re-reads only the contacts, so unsaved
    // selections and message edits on this screen are kept.
    fun changeLink(contactId: String, link: Boolean) {
        val uid = activeUid
        if (uid == null || auth.currentUser?.uid != uid) {
            error = "Please sign in again."
            return
        }
        val requestGeneration = generation
        fun isCurrent() = generation == requestGeneration && auth.currentUser?.uid == uid
        saving = true
        error = null
        notice = null

        fun refresh(message: String) {
            repository.getContactsFromServer(uid) { result ->
                if (!isCurrent()) return@getContactsFromServer
                saving = false
                result.onSuccess { fresh ->
                    contacts = fresh.sortedBy { it.name.lowercase() }
                    notice = message
                }.onFailure {
                    error = "$message Reopen this screen to see the latest contacts."
                }
            }
        }

        if (link) {
            linkRepository.link(contactId) { result ->
                if (!isCurrent()) return@link
                result.onSuccess { refresh(it.message) }
                    .onFailure {
                        saving = false
                        // The verify card explains this and offers the fix.
                        if (it.isLinkNeedsVerification()) needsVerification = true
                        else error = it.toContactLinkMessage()
                    }
            }
        } else {
            linkRepository.unlink(contactId) { result ->
                if (!isCurrent()) return@unlink
                result.onSuccess { refresh("Unlinked. In-app alerts to this contact are off.") }
                    .onFailure { saving = false; error = it.toContactLinkMessage() }
            }
        }
    }

    fun requestBack() {
        if (!saving) {
            if (dirty) {
                showDiscard = true
            } else {
                onBack()
            }
        }
    }

    BackHandler {
        requestBack()
    }

    if (showDiscard) {
        AlertDialog(
            onDismissRequest = { showDiscard = false },
            title = { Text("Discard changes?") },
            text = {
                Text("Your unsaved selections and message will be lost.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscard = false
                        onBack()
                    }
                ) {
                    Text("Discard")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscard = false }) {
                    Text("Keep editing")
                }
            }
        )
    }

    AmicaTheme {
    Surface(modifier = Modifier.fillMaxSize(), color = AmicaCream) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AmicaDimens.ScreenGutter),
        verticalArrangement = Arrangement.spacedBy(AmicaDimens.ItemSpacing)
    ) {
        AmicaTopBar(title = "Safety settings", onBack = { requestBack() }, backEnabled = !saving)
        Surface(color = AmicaTeal, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Your safety, your way.", style = AmicaText.Section, color = Color.White)
                    Text("Prepare contacts and discreet tools for when you need them.", style = AmicaText.Body, color = Color.White)
                }
            }
        }

        OfflineBanner("emergencySetup")
        savedNote?.let { Text(it, style = AmicaText.Caption) }

        VerifyEmailCard(
            forceShow = needsVerification,
            onVerified = { needsVerification = false }
        )

        Text("Emergency shortcuts", style = AmicaText.Section)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TextButton(onClick = onOpenSend, enabled = loaded && !saving && !dirty) { Text("Prepare alert") }
            TextButton(onClick = onOpenTimer, enabled = !saving && !dirty) { Text("Check-in timer") }
            TextButton(onClick = onOpenInbox, enabled = !saving && !dirty) { Text("Emergency inbox") }
        }

        if (dirty) {
            Text(
                text = "Save your contact and message changes before opening another screen.",
                style = MaterialTheme.typography.bodySmall
            )
        }

        Text(
            text = "Saving settings and changing delivery preferences do not send an alert.",
            style = MaterialTheme.typography.bodyMedium
        )

        if (loading) {
            CircularProgressIndicator()
        }

        error?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error
            )
        }

        if (!loading && !loaded) {
            Button(onClick = { reload++ }) {
                Text("Retry")
            }
        }

        if (loaded) {
            Text("Alert preferences", style = AmicaText.Section)
            Surface(color = Color.White, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SafetySettingsRow(Icons.Outlined.People, "Emergency contacts", "${selectedIds.size} selected · delivery preferences", contactsExpanded) {
                contactsExpanded = !contactsExpanded
            }
            if (contactsExpanded) {
            Text(
                text = "Save contact selections and message changes before changing a contact's delivery switch. Delivery switches save immediately.",
                style = MaterialTheme.typography.bodySmall
            )

            if (contacts.isEmpty()) {
                Text("Add a trusted contact in Contacts first.")
            }

            contacts.forEach { contact ->
                val linkedToOtherAccount =
                    !contact.linkedUserId.isNullOrBlank() &&
                            contact.linkedUserId != activeUid

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = contact.id in selectedIds,
                                enabled = !saving,
                                onCheckedChange = { checked ->
                                    selectedIds = if (checked) {
                                        selectedIds + contact.id
                                    } else {
                                        selectedIds - contact.id
                                    }

                                    notice = null
                                    error = null
                                }
                            )

                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(40.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(contact.name.trim().firstOrNull()?.uppercase() ?: "?", color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                contact.name.ifBlank {
                                    "Unnamed contact"
                                },
                                modifier = Modifier.weight(1f),
                                style = AmicaText.CardTitle
                            )
                        }

                        Text("Delivery preferences · saved immediately", style = AmicaText.Label)
                        ContactLinkSection(
                            linked = !contact.linkedUserId.isNullOrBlank(),
                            enabled = !saving,
                            onLink = { changeLink(contact.id, true) },
                            onUnlink = { changeLink(contact.id, false) }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Send in-app alerts",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium
                            )

                            Switch(
                                checked = contact.emergencyInAppOptIn,
                                enabled = !saving &&
                                        !dirty &&
                                        (
                                                contact.emergencyInAppOptIn ||
                                                        (
                                                                contact.id in savedIds &&
                                                                        linkedToOtherAccount
                                                                )
                                                ),
                                onCheckedChange = { enabled ->
                                    val uid = activeUid

                                    if (
                                        uid == null ||
                                        auth.currentUser?.uid != uid
                                    ) {
                                        error = "Please sign in again."
                                    } else {
                                        val requestGeneration = generation

                                        saving = true
                                        error = null
                                        notice = null

                                        repository.setContactEmergencyInApp(
                                            uid = uid,
                                            contactId = contact.id,
                                            enabled = enabled
                                        ) { result ->
                                            if (
                                                generation == requestGeneration &&
                                                auth.currentUser?.uid == uid
                                            ) {
                                                saving = false

                                                result.onSuccess {
                                                    contacts = contacts.map {
                                                        if (it.id == contact.id) {
                                                            it.copy(
                                                                emergencyInAppOptIn =
                                                                    enabled
                                                            )
                                                        } else {
                                                            it
                                                        }
                                                    }

                                                    notice =
                                                        EmergencySetupRules.savedNotice("Contact delivery preference saved.", Connectivity.state.value.internet)
                                                }

                                                result.onFailure {
                                                    error =
                                                        "Could not confirm the delivery preference. Reopen this screen to check before retrying."
                                                }
                                            }
                                        }
                                    }
                                }
                            )
                        }

                        // Device SMS: only the flag is saved; texts and their status stay on this phone.
                        val phoneValid = EmergencySmsLogic.isValidE164(contact.phoneNumber)
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Send SMS",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Switch(
                                checked = contact.emergencySmsRecipient,
                                enabled = !saving && !dirty && (contact.emergencySmsRecipient ||
                                        (contact.id in savedIds && phoneValid)),
                                onCheckedChange = { enabled ->
                                    // Explains texting for the first SMS contact, and whenever the permission must be asked for.
                                    if (enabled && (contacts.none { it.emergencySmsRecipient } ||
                                                EmergencySmsLogic.needsPermission(listOf(contact.id), EmergencySmsSender.hasPermission(context)))) {
                                        smsExplainFor = contact.id
                                    } else {
                                        setSms(contact.id, enabled)
                                    }
                                }
                            )
                        }
                        if (!phoneValid) {
                            Text(EmergencySmsLogic.PHONE_HINT, style = MaterialTheme.typography.bodySmall)
                        }

                        // Email: sent by the server, so unlike SMS it needs internet.
                        val emailValid = EmergencySmsLogic.isValidEmail(contact.email)
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Send by email",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Switch(
                                checked = contact.emergencyEmailOptIn,
                                enabled = !saving && !dirty && (contact.emergencyEmailOptIn ||
                                        (contact.id in savedIds && emailValid)),
                                onCheckedChange = { enabled -> setEmail(contact.id, enabled) }
                            )
                        }
                        Text(
                            if (emailValid) EmergencySmsLogic.EMAIL_NOTE
                            else "Add an email address for this contact in Contacts to send by email.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            if (contacts.any { it.emergencySmsRecipient } && !smsPermissionGranted) {
                Text(
                    EmergencySmsLogic.PERMISSION_WARNING,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                OutlinedButton(
                    onClick = { requestSmsPermission(null) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Allow SMS") }
            }

            }
            HorizontalDivider()
            SafetySettingsRow(Icons.Outlined.EditNote, "Emergency message", "Your saved help message", messageExpanded) {
                messageExpanded = !messageExpanded
            }
            Text("${selectedIds.size} contact(s) selected · Save settings to apply changes.", style = AmicaText.Caption)
            if (messageExpanded) {

            Text(
                text = "Deselecting a contact also turns off their emergency delivery preferences when you save. Selecting them again does not automatically re-enable those preferences.",
                style = MaterialTheme.typography.bodySmall
            )

            AmicaTextField(
                value = message,
                onValueChange = {
                    if (it.length <= 1000) {
                        message = it
                        notice = null
                        error = null
                    }
                },
                enabled = !saving,
                label = "Help message",
                supportingText = "${message.length}/1000 · Save settings to apply changes.",
                singleLine = false,
                minLines = 3
            )
            }
            Spacer(Modifier.height(8.dp))
            }
            }

            Button(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AmicaTeal, contentColor = Color.White),
                enabled = !saving && message.isNotBlank(),
                onClick = {
                    val uid = activeUid

                    if (
                        uid == null ||
                        auth.currentUser?.uid != uid
                    ) {
                        error = "Please sign in again."
                    } else {
                        val requestGeneration = generation
                        val idsToSave = selectedIds.toSet()
                        val messageToSave = message.trim()

                        saving = true
                        error = null
                        notice = null

                        repository.saveEmergencySetup(
                            uid = uid,
                            selectedContactIds = idsToSave,
                            message = messageToSave
                        ) { result ->
                            if (
                                generation == requestGeneration &&
                                auth.currentUser?.uid == uid
                            ) {
                                saving = false

                                result.onSuccess {
                                    savedIds = idsToSave
                                    savedMessage = messageToSave
                                    message = messageToSave

                                    contacts = contacts.map { contact ->
                                        val selected = contact.id in idsToSave

                                        contact.copy(
                                            emergencyContact = selected,
                                            emergencyInAppOptIn =
                                                selected &&
                                                        contact.emergencyInAppOptIn,
                                            emergencyEmailOptIn =
                                                selected &&
                                                        contact.emergencyEmailOptIn,
                                            emergencySmsRecipient =
                                                selected &&
                                                        contact.emergencySmsRecipient
                                        )
                                    }

                                    notice = EmergencySetupRules.savedNotice("Emergency settings saved.", Connectivity.state.value.internet)
                                }

                                result.onFailure {
                                    error =
                                        "Could not confirm saving. Check your connection and contact list, then retry."
                                }
                            }
                        }
                    }
                }
            ) {
                Text(
                    if (saving) {
                        "Saving…"
                    } else {
                        "Save settings"
                    }
                )
            }

            notice?.let {
                Text(it)
            }
            Text("Receiving alerts", style = AmicaText.Section)
            Surface(color = Color.White, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp)) {
            SafetySettingsRow(Icons.Outlined.NotificationsActive, "Incoming alerts", "Allow linked contacts to alert you", receivingExpanded) {
                receivingExpanded = !receivingExpanded
            }
            if (receivingExpanded) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Receive in-app emergency alerts",
                            modifier = Modifier.weight(1f)
                        )

                        Switch(
                            checked = receiveInApp,
                            enabled = !saving,
                            onCheckedChange = { enabled ->
                                val uid = activeUid

                                if (
                                    uid == null ||
                                    auth.currentUser?.uid != uid
                                ) {
                                    error = "Please sign in again."
                                } else {
                                    val requestGeneration = generation

                                    saving = true
                                    error = null
                                    notice = null

                                    repository.setReceiveEmergencyInApp(
                                        uid = uid,
                                        enabled = enabled
                                    ) { result ->
                                        if (
                                            generation == requestGeneration &&
                                            auth.currentUser?.uid == uid
                                        ) {
                                            saving = false

                                            result.onSuccess {
                                                receiveInApp = enabled
                                                notice =
                                                    EmergencySetupRules.savedNotice("Receiving preference saved.", Connectivity.state.value.internet)
                                            }

                                            result.onFailure {
                                                error =
                                                    "Could not confirm the receiving preference. Reopen this screen to check before retrying."
                                            }
                                        }
                                    }
                                }
                            }
                        )
                    }

                    Text(
                        text = "Allow other users who have you linked as an emergency contact to send you emergency alerts. You get a discreet notification that looks like a weather update.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            }
            HorizontalDivider()
            SafetySettingsRow(Icons.Outlined.Notifications, "Notifications", "Discreet weather-style notifications", notificationsExpanded) {
                notificationsExpanded = !notificationsExpanded
            }
            if (notificationsExpanded) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Alert notifications",
                        style = MaterialTheme.typography.titleMedium
                    )

                    Text(
                        text = "Get a notification when someone sends you an emergency alert. " +
                                "To keep the app disguised, it always reads \"WeatherNow: New weather update\" " +
                                "and is hidden on the lock screen. Open the app and unlock it to see the alert.",
                        style = MaterialTheme.typography.bodySmall
                    )

                    when {
                        notificationsAllowed -> Text("Notifications are on.")

                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsDenied ->
                            Button(
                                onClick = {
                                    externalInteraction(true)
                                    try {
                                        notificationPermissionLauncher.launch(
                                            Manifest.permission.POST_NOTIFICATIONS
                                        )
                                    } catch (_: Exception) {
                                        externalInteraction(false)
                                        notificationsDenied = true
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Allow notifications")
                            }

                        else -> Text(
                            text = "Notifications are off for this app. Turn them on in your phone's settings to be notified of alerts.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            }
            }
            }
            Text("Discreet safety tools", style = AmicaText.Section)
            activeUid?.let { uid ->
                Surface(color = Color.White, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                SafetySettingsRow(Icons.Outlined.TouchApp, "Hidden gesture", "Activate from the weather cover", gestureExpanded) { gestureExpanded = !gestureExpanded }
                RetainedDisclosure(gestureExpanded) {
                HiddenTriggerCard(
                    uid = uid,
                    hasReadyContact = contacts.any {
                        it.emergencyContact && EmergencyDispatcher.channelsOf(it, uid).selectable
                    }
                )
                }
                HorizontalDivider()
                SafetySettingsRow(Icons.Outlined.Mic, "Voice trigger", "Use a phrase from the weather cover", voiceExpanded) { voiceExpanded = !voiceExpanded }
                RetainedDisclosure(voiceExpanded) { VoicePhraseCard(uid) }
                HorizontalDivider()
                SafetySettingsRow(Icons.Outlined.Lock, "Duress passcode", "A discreet unlock option", duressExpanded) { duressExpanded = !duressExpanded }
                RetainedDisclosure(duressExpanded) {
                DuressPasscodeCard(
                    readyContactCount = contacts.count {
                        it.emergencyContact && EmergencyDispatcher.channelsOf(it, uid).selectable
                    }
                )
                }
                }
                }
            }


        }

        // Leave room for the existing global Quick Exit button.
        Spacer(modifier = Modifier.height(AmicaDimens.QuickExitClearance))
    }
    }
    }
}

@Composable
private fun SafetySettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth().semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
    ) {
        Row(
            modifier = Modifier.heightIn(min = 64.dp).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(icon, contentDescription = null, tint = AmicaTeal, modifier = Modifier.padding(10.dp).size(24.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = AmicaText.CardTitle)
                Text(subtitle, style = AmicaText.CardBody)
            }
            Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null, tint = AmicaTeal)
        }
    }
}

/** Keep the tool composed while hidden, so an active practice or recognition session is not cancelled. */
@Composable
private fun RetainedDisclosure(expanded: Boolean, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxWidth().layout { measurable, constraints ->
            val child = measurable.measure(constraints.copy(minHeight = 0))
            layout(child.width, if (expanded) child.height else 0) {
                if (expanded) child.placeRelative(0, 0)
            }
        }
    ) { content() }
}