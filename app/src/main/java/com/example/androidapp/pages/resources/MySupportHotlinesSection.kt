package com.example.androidapp.pages.resources

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.androidapp.data.SupportHotline
import com.example.androidapp.data.SupportHotlineRepository
import com.example.androidapp.data.toFriendlyFirestoreMessage

@Composable
internal fun MySupportHotlinesSection(uid: String) {
    // Recreate all private state when the signed-in account changes.
    key(uid) {
        MySupportHotlinesContent(uid)
    }
}

@Composable
private fun MySupportHotlinesContent(uid: String) {
    val repository = remember { SupportHotlineRepository() }

    var hotlines by remember {
        mutableStateOf<List<SupportHotline>>(emptyList())
    }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf(0) }

    var showForm by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var savedMessage by remember { mutableStateOf<String?>(null) }

    // Ignore save callbacks after leaving the screen.
    val active = remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        active.value = true
        onDispose { active.value = false }
    }

    DisposableEffect(uid, retry) {
        var disposed = false
        loading = true
        loadError = null
        hotlines = emptyList()

        val registration = repository.observeHotlines(uid) { result ->
            if (!disposed) {
                result.onSuccess {
                    hotlines = it
                    loading = false
                    loadError = null
                }.onFailure {
                    hotlines = emptyList()
                    loading = false
                    loadError = it.toFriendlyFirestoreMessage()
                }
            }
        }

        onDispose {
            disposed = true
            registration.remove()
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "My support hotlines",
            style = MaterialTheme.typography.titleLarge
        )

        Text("Save hotline names and numbers for your own reference.")

        if (!showForm) {
            OutlinedButton(
                onClick = {
                    showForm = true
                    savedMessage = null
                    saveError = null
                }
            ) {
                Text("Add hotline")
            }
        } else {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Add a support hotline",
                        style = MaterialTheme.typography.titleMedium
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            if (it.length <= 100) name = it
                        },
                        label = { Text("Hotline name") },
                        singleLine = true,
                        enabled = !saving,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = {
                            if (it.length <= 40) phone = it
                        },
                        label = { Text("Phone number") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone
                        ),
                        singleLine = true,
                        enabled = !saving,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = {
                            if (it.length <= 1000) notes = it
                        },
                        label = { Text("Notes (optional)") },
                        supportingText = {
                            Text("${notes.length}/1000")
                        },
                        minLines = 2,
                        maxLines = 4,
                        enabled = !saving,
                        modifier = Modifier.fillMaxWidth()
                    )

                    saveError?.let {
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    if (saving) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Saving… An internet connection is required.")
                    }

                    Button(
                        enabled = !saving,
                        onClick = {
                            saving = true
                            saveError = null

                            repository.addHotline(
                                uid = uid,
                                name = name,
                                phoneNumber = phone,
                                notes = notes
                            ) { result ->
                                if (active.value) {
                                    saving = false

                                    result.onSuccess {
                                        name = ""
                                        phone = ""
                                        notes = ""
                                        showForm = false
                                        savedMessage = "Hotline saved."
                                    }.onFailure {
                                        saveError =
                                            if (it is IllegalArgumentException) {
                                                it.message
                                            } else {
                                                it.toFriendlyFirestoreMessage()
                                            }
                                    }
                                }
                            }
                        }
                    ) {
                        Text(if (saving) "Saving…" else "Save hotline")
                    }

                    TextButton(
                        enabled = !saving,
                        onClick = {
                            name = ""
                            phone = ""
                            notes = ""
                            saveError = null
                            showForm = false
                        }
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }

        savedMessage?.let { Text(it) }

        when {
            loading -> {
                CircularProgressIndicator()
                Text("Loading your hotlines…")
            }

            loadError != null -> {
                Text(
                    loadError.orEmpty(),
                    color = MaterialTheme.colorScheme.error
                )
                TextButton(onClick = { retry++ }) {
                    Text("Retry")
                }
            }

            hotlines.isEmpty() -> {
                Text("You haven’t added any hotlines yet.")
            }

            else -> {
                hotlines.forEach { hotline ->
                    key(hotline.id) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement =
                                    Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    hotline.name,
                                    style =
                                        MaterialTheme.typography.titleMedium
                                )
                                Text(hotline.phoneNumber)

                                if (hotline.notes.isNotBlank()) {
                                    Text(hotline.notes)
                                }
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider()
    }
}