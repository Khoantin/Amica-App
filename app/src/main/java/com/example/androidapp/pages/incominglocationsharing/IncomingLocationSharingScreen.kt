package com.example.androidapp.pages.incominglocationsharing

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.androidapp.data.IncomingLocationShare
import com.example.androidapp.pages.locationsharing.InitialsAvatar
import com.example.androidapp.pages.locationsharing.LocationBanner
import com.example.androidapp.pages.locationsharing.LocationCard
import com.example.androidapp.pages.locationsharing.LocationChip
import com.example.androidapp.pages.locationsharing.LocationInfoBox
import com.example.androidapp.pages.locationsharing.LocationStateCard
import com.example.androidapp.pages.locationsharing.hasUsableLocation
import com.example.androidapp.pages.locationsharing.isLiveUpdate
import com.example.androidapp.pages.locationsharing.updateLine
import com.example.androidapp.ui.components.AmicaDialog
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaLoading
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaSecondaryButton
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaTopBar
import com.example.androidapp.ui.theme.AmicaCream
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AndroidAppTheme
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.firebase.Timestamp
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import java.util.Date
import kotlinx.coroutines.delay

@Composable
fun IncomingLocationSharingScreen(
    onBackClick: () -> Unit,
    viewModel: IncomingLocationSharingViewModel =
        viewModel()
) {
    BackHandler(onBack = onBackClick)

    // Ticks so "Updated 1 min ago" and the LIVE chip age without new data.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            now = System.currentTimeMillis()
        }
    }

    IncomingLocationSharingContent(
        state = viewModel.uiState,
        now = now,
        onBackClick = onBackClick
    )
}

@Composable
private fun IncomingLocationSharingContent(
    state: IncomingLocationSharingUiState,
    now: Long,
    onBackClick: () -> Unit
) {
    AmicaScreen {
        AmicaTopBar(
            title = "Locations shared with me",
            subtitle = "Live locations from people who chose to share with you.",
            onBack = onBackClick
        )

        Spacer(Modifier.height(20.dp))

        when {
            state.isLoading -> LocationCard {
                AmicaLoading(text = "Loading shared locations…")
            }

            state.shares.isEmpty() && state.errorMessage != null -> LocationStateCard(
                icon = Icons.Outlined.CloudOff,
                title = "Shared locations couldn't load",
                message = state.errorMessage,
                isError = true
            )

            state.shares.isEmpty() -> LocationStateCard(
                icon = Icons.Outlined.LocationOn,
                title = "No one is sharing with you",
                message = "When someone shares their live location with you, it shows here."
            )

            else -> Column(verticalArrangement = Arrangement.spacedBy(AmicaDimens.SectionSpacing)) {
                state.errorMessage?.let { LocationBanner(it, isError = true) }

                state.shares.forEachIndexed { index, share ->
                    // Keyed by sender so each map keeps its own camera.
                    key(share.ownerId.ifBlank { "index-$index" }) {
                        SharedLocationCard(share = share, now = now)
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

// ---------------------------------------------------------
// SHARE CARD
// ---------------------------------------------------------

@Composable
private fun SharedLocationCard(
    share: IncomingLocationShare,
    now: Long
) {
    val context = LocalContext.current
    val senderName = share.ownerDisplayName.ifBlank { "User" }
    val updatedAt = share.updatedAt?.toDate()?.time
    val live = isLiveUpdate(updatedAt, now)
    val usable = hasUsableLocation(share.latitude, share.longitude)

    var showMapsConfirm by rememberSaveable { mutableStateOf(false) }
    var openError by rememberSaveable { mutableStateOf<String?>(null) }

    LocationCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InitialsAvatar(senderName)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(senderName, style = AmicaText.CardTitle)
                Text(updateLine(updatedAt, now), style = AmicaText.CardBody)
            }
            when {
                live -> LocationChip("LIVE", showDot = true)
                updatedAt != null -> LocationChip(
                    text = "Not updating",
                    fill = AmicaMutedInk.copy(alpha = 0.12f),
                    contentColor = AmicaMutedInk
                )
            }
        }

        if (updatedAt != null && !live) {
            LocationInfoBox(
                "$senderName's location hasn't updated for over 2 minutes. They may have left the page."
            )
        }

        if (usable) {
            SharedLocationMap(share = share, senderName = senderName)
        } else {
            LocationUnavailable()
        }

        openError?.let { LocationBanner(it, isError = true) }

        if (usable) {
            AmicaSecondaryButton(
                text = "Open in Google Maps",
                icon = Icons.Outlined.Map,
                onClick = {
                    openError = null
                    showMapsConfirm = true
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showMapsConfirm) {
        OpenInMapsDialog(
            onOpen = {
                showMapsConfirm = false
                val uri = Uri.parse(
                    "https://www.google.com/maps/search/?api=1&query=${share.latitude},${share.longitude}"
                )
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                } catch (_: ActivityNotFoundException) {
                    openError = "No app on this phone can open maps."
                }
            },
            onCancel = { showMapsConfirm = false }
        )
    }
}

private val MapShape = RoundedCornerShape(14.dp)

@Composable
private fun SharedLocationMap(share: IncomingLocationShare, senderName: String) {
    val modifier = Modifier
        .fillMaxWidth()
        .height(200.dp)
        .clip(MapShape)

    // The map SDK doesn't draw in Studio previews.
    if (LocalInspectionMode.current) {
        Surface(modifier = modifier, color = AmicaCream) {
            Box(contentAlignment = Alignment.Center) {
                Text("Map", style = AmicaText.Caption)
            }
        }
        return
    }

    val location = LatLng(share.latitude, share.longitude)
    val markerState = rememberUpdatedMarkerState(position = location)
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(location, 15.5f)
    }
    var mapLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(share.latitude, share.longitude, mapLoaded) {
        if (mapLoaded) {
            cameraPositionState.animate(
                update = CameraUpdateFactory.newLatLngZoom(location, 15.5f),
                durationMs = 700
            )
        }
    }

    val mapProperties = remember {
        MapProperties(mapType = MapType.NORMAL, isBuildingEnabled = true)
    }

    // Inside a scrolling page: no drag, tilt or rotate, so the page scrolls
    // normally. Pinch zoom and the zoom buttons stay.
    val mapUiSettings = remember {
        MapUiSettings(
            compassEnabled = false,
            zoomControlsEnabled = true,
            mapToolbarEnabled = false,
            scrollGesturesEnabled = false,
            zoomGesturesEnabled = true,
            tiltGesturesEnabled = false,
            rotationGesturesEnabled = false
        )
    }

    Box(modifier) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = mapProperties,
            uiSettings = mapUiSettings,
            onMapLoaded = { mapLoaded = true }
        ) {
            Marker(
                state = markerState,
                title = senderName
            )
        }
    }
}

@Composable
private fun LocationUnavailable() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp),
        shape = MapShape,
        color = AmicaCream
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Outlined.LocationOff, contentDescription = null, tint = AmicaMutedInk)
            Spacer(Modifier.height(6.dp))
            Text("Location unavailable", style = AmicaText.CardBody, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun OpenInMapsDialog(onOpen: () -> Unit, onCancel: () -> Unit) {
    // AmicaDialog applies trackPrivacyInteraction() and PrivacyDialogFocus().
    AmicaDialog(
        title = "Open in Google Maps?",
        onDismissRequest = onCancel,
        confirmButton = {
            AmicaTextButton(onClick = onOpen) { Text("Open") }
        },
        dismissButton = {
            AmicaTextButton(onClick = onCancel, contentColor = AmicaMutedInk) { Text("Cancel") }
        }
    ) {
        Text(
            "This leaves Amica and saves this place in your Maps history. Amica may close to your cover.",
            style = AmicaText.Body
        )
    }
}

// ---------------------------------------------------------
// PREVIEWS
// ---------------------------------------------------------

private val PreviewNow = System.currentTimeMillis()

private fun previewShare(
    id: String,
    name: String,
    minutesAgo: Long?,
    latitude: Double = 53.5461,
    longitude: Double = -113.4938
) = IncomingLocationShare(
    ownerId = id,
    ownerDisplayName = name,
    latitude = latitude,
    longitude = longitude,
    active = true,
    updatedAt = minutesAgo?.let { Timestamp(Date(PreviewNow - it * 60_000L)) }
)

@Composable
private fun Preview(state: IncomingLocationSharingUiState) {
    AndroidAppTheme {
        IncomingLocationSharingContent(state = state, now = PreviewNow, onBackClick = {})
    }
}

@Preview(name = "01 Incoming · loading", showBackground = true, widthDp = 412, heightDp = 700)
@Composable
private fun LoadingPreview() = Preview(IncomingLocationSharingUiState(isLoading = true))

@Preview(name = "02 Incoming · empty", showBackground = true, widthDp = 412, heightDp = 700)
@Composable
private fun EmptyPreview() = Preview(IncomingLocationSharingUiState(isLoading = false))

@Preview(name = "03 Incoming · error, nothing loaded", showBackground = true, widthDp = 412, heightDp = 700)
@Composable
private fun ErrorPreview() = Preview(
    IncomingLocationSharingUiState(
        isLoading = false,
        errorMessage = "Couldn't reach the server. Check your connection and try again."
    )
)

@Preview(name = "04 Incoming · error above shares", showBackground = true, widthDp = 412, heightDp = 1100)
@Composable
private fun ErrorWithSharesPreview() = Preview(
    IncomingLocationSharingUiState(
        isLoading = false,
        shares = listOf(previewShare("a", "Sarah Cole", minutesAgo = 1)),
        errorMessage = "Couldn't reach the server. Check your connection and try again."
    )
)

@Preview(name = "05 Incoming · live share", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun LivePreview() = Preview(
    IncomingLocationSharingUiState(
        isLoading = false,
        shares = listOf(previewShare("a", "Sarah Cole", minutesAgo = 1))
    )
)

@Preview(name = "06 Incoming · not updating", showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun StalePreview() = Preview(
    IncomingLocationSharingUiState(
        isLoading = false,
        shares = listOf(previewShare("b", "Priya Shah", minutesAgo = 75))
    )
)

@Preview(name = "07 Incoming · location unavailable", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
private fun UnavailablePreview() = Preview(
    IncomingLocationSharingUiState(
        isLoading = false,
        shares = listOf(previewShare("c", "Lee Park", minutesAgo = 0, latitude = 0.0, longitude = 0.0))
    )
)

@Preview(name = "08 Incoming · open in Maps confirmation", showBackground = true, widthDp = 412, heightDp = 500)
@Composable
private fun MapsConfirmPreview() {
    AndroidAppTheme { OpenInMapsDialog(onOpen = {}, onCancel = {}) }
}
