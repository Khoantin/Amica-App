package com.example.androidapp.pages.emergency

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import java.text.DateFormat
import java.util.Date

private data class EmergencyInboxItem(
    val id: String,
    val message: String,
    val createdAt: Date?,
    val read: Boolean
)

@Composable
fun EmergencyInboxScreen(
    onBack: () -> Unit
) {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }

    var items by remember {
        mutableStateOf<List<EmergencyInboxItem>>(emptyList())
    }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }

    DisposableEffect(auth, db, reload) {
        var disposed = false
        var requestVersion = 0

        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val version = ++requestVersion
            val uid = firebaseAuth.currentUser?.uid

            items = emptyList()
            error = null
            loading = uid != null

            fun isCurrent(): Boolean =
                !disposed &&
                        version == requestVersion &&
                        auth.currentUser?.uid == uid

            if (uid == null) {
                error = "Please sign in to view your emergency alerts."
            } else {
                db.collection("users")
                    .document(uid)
                    .collection("emergencyNotifications")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(50)
                    .get(Source.SERVER)
                    .addOnSuccessListener { snapshot ->
                        if (isCurrent()) {
                            items = snapshot.documents.map { document ->
                                EmergencyInboxItem(
                                    id = document.id,
                                    message = document.getString("message")
                                        ?: "Alert message unavailable.",
                                    createdAt = document
                                        .getTimestamp("createdAt")
                                        ?.toDate(),
                                    read = document.getBoolean("read") ?: false
                                )
                            }
                            loading = false
                        }
                    }
                    .addOnFailureListener {
                        if (isCurrent()) {
                            items = emptyList()
                            loading = false
                            error =
                                "Unable to load emergency alerts. Check your connection and retry."
                        }
                    }
            }
        }

        auth.addAuthStateListener(listener)

        onDispose {
            disposed = true
            requestVersion++
            auth.removeAuthStateListener(listener)
        }
    }

    val dateFormat = remember {
        DateFormat.getDateTimeInstance(
            DateFormat.MEDIUM,
            DateFormat.SHORT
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
            text = "Emergency inbox",
            style = MaterialTheme.typography.headlineMedium
        )

        Text(
            text = "Your latest 50 alerts. Tap Refresh to check for new alerts.",
            style = MaterialTheme.typography.bodyMedium
        )

        Button(
            onClick = { reload++ },
            enabled = !loading
        ) {
            Text("Refresh")
        }

        when {
            loading -> CircularProgressIndicator()

            error != null -> {
                Text(
                    text = error.orEmpty(),
                    color = MaterialTheme.colorScheme.error
                )
            }

            items.isEmpty() -> {
                Text("No emergency alerts yet.")
            }

            else -> {
                items.forEach { item ->
                    key(item.id) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement =
                                    Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Emergency alert",
                                    style = MaterialTheme.typography.titleMedium
                                )

                                Text(item.message)

                                Text(
                                    text = item.createdAt?.let {
                                        dateFormat.format(it)
                                    } ?: "Time unavailable",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "Viewing this inbox does not send a response or confirm that help is on the way.",
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(modifier = Modifier.height(80.dp))
    }
}