package com.example.androidapp.pages.emergency

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.androidapp.data.EmergencyAlertRepository
import com.example.androidapp.data.TrustedContact
import com.example.androidapp.data.TrustedContactRepository
import com.example.androidapp.data.toEmergencyAlertMessage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Composable
fun EmergencySendScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    val contactsRepository = remember { TrustedContactRepository(db) }
    val alertRepository = remember { EmergencyAlertRepository() }

    // Store request identifiers only, not message text or location.
    val preferences = remember(context) {
        context.getSharedPreferences(
            "emergency_pending_requests",
            Context.MODE_PRIVATE
        )
    }

    var activeUid by remember { mutableStateOf<String?>(null) }
    var generation by remember { mutableStateOf(0) }
    var reload by remember { mutableStateOf(0) }

    var contacts by remember {
        mutableStateOf<List<TrustedContact>>(emptyList())
    }
    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var ready by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showConfirm by remember { mutableStateOf(false) }

    var requestId by remember { mutableStateOf<String?>(null) }
    var requestContactIds by remember {
        mutableStateOf<List<String>>(emptyList())
    }
    var completed by remember { mutableStateOf(false) }
    var confirmedCount by remember { mutableStateOf(0) }
    var confirmedState by remember { mutableStateOf("") }

    fun requestJson(
        id: String,
        ids: List<String>,
        done: Boolean,
        count: Int = 0,
        state: String = ""
    ): String = JSONObject().apply {
        put("requestId", id)
        put("contactIds", JSONArray(ids))
        put("completed", done)
        put("count", count)
        put("state", state)
    }.toString()

    DisposableEffect(auth, db, reload) {
        var disposed = false

        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            generation++
            val version = generation
            val uid = firebaseAuth.currentUser?.uid

            activeUid = uid
            contacts = emptyList()
            message = ""
            loading = uid != null
            ready = false
            sending = false
            error = null
            showConfirm = false
            requestId = null
            requestContactIds = emptyList()
            completed = false
            confirmedCount = 0
            confirmedState = ""

            fun current(): Boolean =
                !disposed &&
                        generation == version &&
                        auth.currentUser?.uid == uid

            if (uid == null) {
                error = "Please sign in to send an alert."
            } else {
                val stored = preferences.getString(uid, null)

                if (stored != null) {
                    try {
                        val data = JSONObject(stored)
                        val id = data.getString("requestId")
                        val parsedId = UUID.fromString(id)

                        check(parsedId.version() == 4)

                        val array = data.getJSONArray("contactIds")
                        val ids = List(array.length()) {
                            array.getString(it)
                        }

                        check(ids.size in 1..10)
                        check(ids.all {
                            it.isNotBlank() &&
                                    !it.contains("/") &&
                                    it != "." &&
                                    it != ".."
                        })

                        requestId = id
                        requestContactIds = ids
                        completed = data.getBoolean("completed")
                        confirmedCount = data.optInt("count", 0)
                        confirmedState = data.optString("state", "")
                        loading = false
                        ready = true
                    } catch (_: Exception) {
                        loading = false
                        error =
                            "The saved alert request could not be read. Do not clear app data yet; check the existing alert before starting another."
                    }
                } else {
                    contactsRepository.getContacts(uid) { result ->
                        if (current()) {
                            result.fold(
                                onSuccess = { loadedContacts ->
                                    db.collection("users")
                                        .document(uid)
                                        .collection("emergencySettings")
                                        .document("preset")
                                        .get(Source.SERVER)
                                        .addOnSuccessListener { settings ->
                                            if (current()) {
                                                contacts = loadedContacts.filter {
                                                    it.emergencyContact &&
                                                            it.emergencyInAppOptIn &&
                                                            !it.linkedUserId.isNullOrBlank() &&
                                                            it.linkedUserId != uid
                                                }.sortedBy {
                                                    it.name.lowercase()
                                                }

                                                message =
                                                    settings.getString("message")
                                                        ?: ""

                                                loading = false
                                                ready = true
                                            }
                                        }
                                        .addOnFailureListener {
                                            if (current()) {
                                                loading = false
                                                error =
                                                    "Could not load your saved message. Check your connection and reload."
                                            }
                                        }
                                },
                                onFailure = {
                                    loading = false
                                    error =
                                        "Could not load your contacts. Check your connection and reload."
                                }
                            )
                        }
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

    fun sendRequest(id: String, ids: List<String>) {
        val uid = activeUid

        if (uid == null || auth.currentUser?.uid != uid) {
            error = "Please sign in again."
            return
        }

        if (sending) return

        val version = generation
        sending = true
        error = null

        alertRepository.sendInAppAlert(
            uid = uid,
            requestId = id,
            contactIds = ids
        ) { result ->
            if (
                generation == version &&
                auth.currentUser?.uid == uid
            ) {
                sending = false

                result.onSuccess { response ->
                    completed = true
                    confirmedCount = response.inAppRecordCount
                    confirmedState = response.state

                    val saved = preferences.edit()
                        .putString(
                            uid,
                            requestJson(
                                id = id,
                                ids = ids,
                                done = true,
                                count = response.inAppRecordCount,
                                state = response.state
                            )
                        )
                        .commit()

                    if (!saved) {
                        error =
                            "The server confirmed the alert, but its local confirmation could not be saved. Reopening may offer a retry of the same request."
                    }
                }

                result.onFailure {
                    error = it.toEmergencyAlertMessage()
                }
            }
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Send in-app emergency alert?") },
            text = {
                Text(
                    "Send your saved help message to the " +
                            "${contacts.size} contact(s) listed on this screen? " +
                            "This does not send SMS, email, location, or contact emergency services."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirm = false
                        val uid = activeUid

                        if (
                            uid == null ||
                            auth.currentUser?.uid != uid
                        ) {
                            error = "Please sign in again."
                        } else {
                            val id = UUID.randomUUID().toString()
                            val ids = contacts.map { it.id }.distinct().sorted()

                            // Persist before making the network request.
                            val saved = preferences.edit()
                                .putString(
                                    uid,
                                    requestJson(
                                        id = id,
                                        ids = ids,
                                        done = false
                                    )
                                )
                                .commit()

                            if (saved) {
                                requestId = id
                                requestContactIds = ids
                                sendRequest(id, ids)
                            } else {
                                error =
                                    "Could not save the alert request on this device. Nothing was sent."
                            }
                        }
                    }
                ) {
                    Text("Send alert")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("Back")
        }

        Text(
            text = "Send emergency alert",
            style = MaterialTheme.typography.headlineMedium
        )

        Text(
            "In-app alerts only. Recipients must open their emergency inbox " +
                    "and refresh. No phone push notification, SMS, email, or location is sent."
        )

        if (sending) {
            CircularProgressIndicator()
            Text("Waiting for server confirmation…")
        }

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        when {
            loading -> CircularProgressIndicator()

            completed -> {
                Text(
                    if (confirmedState == "cancelled") {
                        "This alert was previously created and is now cancelled."
                    } else {
                        "The server confirmed an alert record in " +
                                "$confirmedCount recipient inbox(es)."
                    }
                )

                Text("This does not confirm that anyone has read it or will respond.")

                OutlinedButton(
                    enabled = !sending,
                    onClick = {
                        val uid = activeUid
                        if (
                            uid != null &&
                            auth.currentUser?.uid == uid
                        ) {
                            if (preferences.edit().remove(uid).commit()) {
                                reload++
                            } else {
                                error = "Could not prepare a new alert. Please retry."
                            }
                        }
                    }
                ) {
                    Text("Prepare another alert")
                }
            }

            requestId != null -> {
                Text(
                    "An alert request is saved for ${requestContactIds.size} " +
                            "contact(s). Its outcome has not been confirmed here."
                )

                Text(
                    "Retry uses the same request ID. If the alert already exists, " +
                            "the server returns it without creating another."
                )

                Button(
                    enabled = !sending,
                    onClick = {
                        requestId?.let {
                            sendRequest(it, requestContactIds)
                        }
                    }
                ) {
                    Text("Retry same alert")
                }
            }

            ready -> {
                Text(
                    "Only saved emergency contacts with Send in-app alerts " +
                            "enabled are included."
                )

                if (contacts.isEmpty()) {
                    Text(
                        "No eligible contacts. Go back, select a linked contact, " +
                                "save settings, and enable their in-app channel."
                    )
                } else {
                    contacts.forEach { contact ->
                        Text("• ${contact.name.ifBlank { "Unnamed contact" }}")
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = message.ifBlank {
                            "No saved help message. Go back and save one first."
                        },
                        modifier = Modifier.padding(16.dp)
                    )
                }

                Text(
                    "The server checks the latest saved message and contact " +
                            "preferences when processing the request."
                )

                Button(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !sending &&
                            contacts.size in 1..10 &&
                            message.isNotBlank(),
                    onClick = { showConfirm = true }
                ) {
                    Text("Review and send alert")
                }

                if (contacts.size > 10) {
                    Text("This version supports up to 10 contacts per alert.")
                }

                OutlinedButton(
                    enabled = !sending,
                    onClick = { reload++ }
                ) {
                    Text("Reload saved settings")
                }
            }

            else -> {
                Button(onClick = { reload++ }) {
                    Text("Reload")
                }
            }
        }

        Text(
            "Back and Quick Exit leave this screen. They do not cancel " +
                    "a request already submitted."
        )

        Spacer(modifier = Modifier.height(80.dp))
    }
}