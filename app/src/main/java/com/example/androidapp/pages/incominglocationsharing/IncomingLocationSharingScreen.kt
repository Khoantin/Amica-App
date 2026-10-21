package com.example.androidapp.pages.incominglocationsharing

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.DateFormat


@Composable
fun IncomingLocationSharingScreen(
    onBackClick: () -> Unit,
    viewModel: IncomingLocationSharingViewModel =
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
                "Incoming Location Shares",

            fontSize =
                30.sp,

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
                "Active locations shared with your account.",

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


            state.errorMessage != null -> {

                Text(
                    text =
                        state.errorMessage,

                    color =
                        MaterialTheme
                            .colorScheme
                            .error
                )
            }


            state.shares.isEmpty() -> {

                Text(
                    text =
                        "No active locations are currently being shared with you.",

                    color =
                        MaterialTheme
                            .colorScheme
                            .onSurfaceVariant
                )
            }


            else -> {

                state.shares
                    .forEach { share ->


                        Card(
                            modifier =
                                Modifier
                                    .fillMaxWidth(),

                            shape =
                                RoundedCornerShape(
                                    20.dp
                                ),

                            colors =
                                CardDefaults
                                    .cardColors(
                                        containerColor =
                                            MaterialTheme
                                                .colorScheme
                                                .surfaceVariant
                                    )
                        ) {


                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            20.dp
                                        )
                            ) {


                                Text(
                                    text =
                                        "Active Location Share",

                                    fontSize =
                                        18.sp,

                                    fontWeight =
                                        FontWeight.Bold,

                                    color =
                                        MaterialTheme
                                            .colorScheme
                                            .primary
                                )


                                Spacer(
                                    modifier =
                                        Modifier.height(
                                            12.dp
                                        )
                                )


                                Text(
                                    text =
                                        "Latitude: ${share.latitude}"
                                )


                                Text(
                                    text =
                                        "Longitude: ${share.longitude}"
                                )


                                Spacer(
                                    modifier =
                                        Modifier.height(
                                            12.dp
                                        )
                                )


                                Text(
                                    text =
                                        "Sender ID: ${share.ownerId.take(10)}...",

                                    fontSize =
                                        13.sp,

                                    color =
                                        MaterialTheme
                                            .colorScheme
                                            .onSurfaceVariant
                                )


                                share.updatedAt
                                    ?.let {
                                            timestamp ->


                                        Spacer(
                                            modifier =
                                                Modifier.height(
                                                    6.dp
                                                )
                                        )


                                        Text(
                                            text =
                                                "Last updated: ${
                                                    DateFormat
                                                        .getDateTimeInstance()
                                                        .format(
                                                            timestamp.toDate()
                                                        )
                                                }",

                                            fontSize =
                                                13.sp,

                                            color =
                                                MaterialTheme
                                                    .colorScheme
                                                    .onSurfaceVariant
                                        )
                                    }
                            }
                        }


                        Spacer(
                            modifier =
                                Modifier.height(
                                    16.dp
                                )
                        )
                    }
            }
        }


        Spacer(
            modifier =
                Modifier.height(
                    32.dp
                )
        )
    }
}