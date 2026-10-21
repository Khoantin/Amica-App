package com.example.androidapp.pages.locationsharing

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel


@Composable
fun LocationSharingScreen(
    onBackClick: () -> Unit,
    viewModel: LocationSharingViewModel =
        viewModel()
) {

    val state =
        viewModel.uiState


    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(
                rememberScrollState()
            )
            .padding(
                horizontal = 24.dp
            )
    ) {

        Spacer(
            modifier =
                Modifier.height(16.dp)
        )


        TextButton(
            onClick =
                onBackClick
        ) {

            Text(
                text = "←",
                fontSize = 30.sp,
                fontWeight =
                    FontWeight.Bold
            )
        }


        Text(
            text =
                "Location Sharing",

            fontSize =
                32.sp,

            fontWeight =
                FontWeight.Bold,

            color =
                MaterialTheme
                    .colorScheme
                    .primary
        )


        Spacer(
            modifier =
                Modifier.height(8.dp)
        )


        Text(
            text =
                "Choose who can receive your location.",

            color =
                MaterialTheme
                    .colorScheme
                    .onSurfaceVariant
        )


        Spacer(
            modifier =
                Modifier.height(28.dp)
        )


        when {

            state.isLoading -> {

                CircularProgressIndicator()
            }


            state.contacts.isEmpty() -> {

                Text(
                    text =
                        "No trusted contacts with access are available.",

                    color =
                        MaterialTheme
                            .colorScheme
                            .onSurfaceVariant
                )


                Spacer(
                    modifier =
                        Modifier.height(8.dp)
                )


                Text(
                    text =
                        "Add a trusted contact and enable access before sharing your location.",

                    fontSize =
                        14.sp,

                    color =
                        MaterialTheme
                            .colorScheme
                            .onSurfaceVariant
                )
            }


            else -> {

                state.contacts
                    .forEach { contact ->

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {

                                    viewModel
                                        .toggleContact(
                                            contact.id
                                        )
                                }
                                .padding(
                                    vertical = 12.dp
                                ),

                            verticalAlignment =
                                Alignment.CenterVertically
                        ) {

                            Checkbox(
                                checked =
                                    state
                                        .selectedContactIds
                                        .contains(
                                            contact.id
                                        ),

                                onCheckedChange = {

                                    viewModel
                                        .toggleContact(
                                            contact.id
                                        )
                                }
                            )


                            Column(
                                modifier =
                                    Modifier
                                        .padding(
                                            start = 12.dp
                                        )
                            ) {

                                Text(
                                    text =
                                        contact.name,

                                    fontWeight =
                                        FontWeight.SemiBold,

                                    fontSize =
                                        17.sp
                                )


                                Text(
                                    text =
                                        contact.relationship,

                                    fontSize =
                                        14.sp,

                                    color =
                                        MaterialTheme
                                            .colorScheme
                                            .onSurfaceVariant
                                )


                                Text(
                                    text =
                                        contact.phoneNumber,

                                    fontSize =
                                        14.sp,

                                    color =
                                        MaterialTheme
                                            .colorScheme
                                            .onSurfaceVariant
                                )
                            }
                        }
                    }
            }
        }


        Spacer(
            modifier =
                Modifier.height(24.dp)
        )


        state.errorMessage
            ?.let {

                Text(
                    text = it,

                    color =
                        MaterialTheme
                            .colorScheme
                            .error
                )


                Spacer(
                    modifier =
                        Modifier.height(12.dp)
                )
            }


        state.message
            ?.let {

                Text(
                    text = it,

                    color =
                        MaterialTheme
                            .colorScheme
                            .primary
                )


                Spacer(
                    modifier =
                        Modifier.height(12.dp)
                )
            }


        Button(
            onClick = {
                viewModel.saveSelection()
            },

            enabled =
                !state.isSaving &&
                        state.contacts.isNotEmpty(),

            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
        ) {

            Text(
                text =
                    if (
                        state.isSaving
                    ) {
                        "Saving..."
                    } else {
                        "Save Selection"
                    }
            )
        }


        Spacer(
            modifier =
                Modifier.height(32.dp)
        )
    }
}