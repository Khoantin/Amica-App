package com.example.androidapp.pages.locationsharing

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.androidapp.pages.incominglocationsharing.MarkerLook
import com.example.androidapp.pages.incominglocationsharing.MarkerStyle
import com.example.androidapp.pages.incominglocationsharing.Point
import com.example.androidapp.ui.components.AmicaCard
import com.example.androidapp.ui.components.AmicaCardSurface
import com.example.androidapp.ui.components.AmicaChip
import com.example.androidapp.ui.components.AmicaDangerButton
import com.example.androidapp.ui.components.AmicaDimens
import com.example.androidapp.ui.components.AmicaEmptyCard
import com.example.androidapp.ui.components.AmicaLoading
import com.example.androidapp.ui.components.AmicaPrimaryButton
import com.example.androidapp.ui.components.AmicaScreen
import com.example.androidapp.ui.components.AmicaSecondaryButton
import com.example.androidapp.ui.components.AmicaSectionTitle
import com.example.androidapp.ui.components.AmicaText
import com.example.androidapp.ui.components.AmicaTextButton
import com.example.androidapp.ui.components.AmicaTopBar
import com.example.androidapp.ui.theme.AmicaTeal
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.delay

/**
 * Sharing your live location: where you are on a map, who to share with and
 * for how long, then one button. While it runs, a status card replaces the
 * choices. Permissions are only asked from a tap here, never on the cover.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocationSharingScreen(
    onBackClick: () -> Unit,
    viewModel: LocationSharingViewModel = viewModel(),
    onPermissionRequestActiveChange: (Boolean) -> Unit = {}
) {
    BackHandler(onBack = onBackClick)
    val state = viewModel.uiState
    val context = LocalContext.current
    val activity = LocalActivity.current

    var granted by remember { mutableStateOf(hasLocationPermission(context)) }
    var refused by remember { mutableStateOf(false) }
    var batteryWarning by remember { mutableStateOf(batteryWarning(context)) }
    val step = SenderShareLogic.permissionStep(
        granted = granted,
        refused = refused,
        showRationale = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION)
    )

    // Settings can change while this screen is open.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                granted = hasLocationPermission(context)
                batteryWarning = batteryWarning(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(granted) { if (granted && state.firstFix == null) viewModel.getCurrentLocation() }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        onPermissionRequestActiveChange(false)
        granted = result.values.any { it } || hasLocationPermission(context)
        refused = !granted
    }
    val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        onPermissionRequestActiveChange(false)
        granted = hasLocationPermission(context)
        batteryWarning = batteryWarning(context)
    }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        onPermissionRequestActiveChange(false)
        viewModel.startSharing()
    }

    fun askLocation() {
        // The system dialog takes focus; the privacy guard waits for it.
        onPermissionRequestActiveChange(true)
        try {
            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        } catch (_: RuntimeException) {
            onPermissionRequestActiveChange(false)
            refused = true
        }
    }
    fun openSettings(intent: Intent) {
        onPermissionRequestActiveChange(true)
        try {
            settingsLauncher.launch(intent)
        } catch (_: RuntimeException) {
            onPermissionRequestActiveChange(false)
        }
    }
    fun share() {
        // Optional: without it the service still runs, its notification just isn't shown.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            onPermissionRequestActiveChange(true)
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else viewModel.startSharing()
    }

    // Insets, scrolling, the gutter and the Quick Exit clearance come from AmicaScreen.
    AmicaScreen {
        AmicaTopBar(
            title = "Share my location",
            subtitle = "Choose who can see where you are, and for how long.",
            onBack = onBackClick
        )
        Spacer(Modifier.height(AmicaDimens.SectionSpacing))

        // ---------------- where you are ----------------
        if (step == PermissionStep.READY) {
            MyPositionCard(state, viewModel.myUid, viewModel.myName, onRefresh = viewModel::getCurrentLocation)
        } else {
            PermissionCard(step, onAllow = ::askLocation,
                onSettings = { openSettings(appSettings(context)) })
        }

        if (batteryWarning) {
            Spacer(Modifier.height(AmicaDimens.ItemSpacing))
            NoticeCard(
                icon = Icons.Filled.BatteryAlert,
                title = "Keep sharing with the screen off",
                text = "Samsung's battery saving can pause sharing in the background. In the app's settings, open " +
                        "Battery and choose Unrestricted.",
                action = "Open battery settings"
            ) { openSettings(appSettings(context)) }
        }
        Spacer(Modifier.height(AmicaDimens.SectionSpacing))

        if (state.sharingActive) {
            SharingStatusCard(state, onAddTime = viewModel::addTime, onStop = viewModel::stopSharing)
        } else {
            // ---------------- who ----------------
            AmicaSectionTitle("Share with", Modifier.padding(bottom = 8.dp))
            when {
                state.isLoading -> AmicaLoading()
                state.contacts.isEmpty() -> AmicaEmptyCard(
                    "No one can see your location yet. Only trusted contacts you've given access, and who have linked " +
                            "their app account with yours, appear here. Add or link one in Trusted contacts."
                )
                else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.contacts.forEach { contact ->
                        AmicaChip(
                            text = contact.name,
                            selected = contact.id in state.selectedContactIds,
                            onClick = { viewModel.toggleContact(contact.id) },
                            modifier = Modifier.heightIn(min = AmicaDimens.MinTouchTarget)
                        )
                    }
                }
            }
            Spacer(Modifier.height(AmicaDimens.SectionSpacing))

            // ---------------- how long ----------------
            AmicaSectionTitle("For how long", Modifier.padding(bottom = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiveLocationLogic.DURATIONS.forEach { minutes ->
                    AmicaChip(
                        text = durationLabel(minutes),
                        selected = state.durationMinutes == minutes,
                        onClick = { viewModel.chooseDuration(minutes) },
                        modifier = Modifier.heightIn(min = AmicaDimens.MinTouchTarget)
                    )
                }
            }
            Spacer(Modifier.height(AmicaDimens.SectionSpacing))

            AmicaPrimaryButton(
                text = if (state.isStartingShare) "Starting…" else "Share live location",
                onClick = ::share,
                enabled = step == PermissionStep.READY && state.selectedContactIds.isNotEmpty() && !state.isStartingShare
            )
            val hint = when {
                step != PermissionStep.READY -> "Allow location above to share it."
                state.contacts.isNotEmpty() && state.selectedContactIds.isEmpty() -> "Choose who to share with."
                else -> null
            }
            hint?.let { LocationHint(it, modifier = Modifier.padding(top = 6.dp)) }
        }

        state.errorMessage?.let {
            Spacer(Modifier.height(AmicaDimens.ItemSpacing))
            LocationBanner(it, isError = true)
        }
        state.message?.let {
            Spacer(Modifier.height(AmicaDimens.ItemSpacing))
            LocationBanner(it, isError = false)
        }
    }
}

// ---------------------------------------------------------------
// Cards
// ---------------------------------------------------------------

/** A small map with you on it, in the same marker as recipients see, plus the address and accuracy. */
@Composable
private fun MyPositionCard(state: LocationSharingUiState, uid: String, name: String?, onRefresh: () -> Unit) {
    val fix = state.firstFix
    val density = LocalDensity.current
    AmicaCardSurface {
        Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
            if (fix == null) {
                if (state.isGettingLocation) AmicaLoading()
                else Text(state.locationError ?: "Finding where you are…", modifier = Modifier.padding(16.dp),
                    style = AmicaText.Subtitle)
            } else {
                val camera = rememberCameraPositionState {
                    position = CameraPosition.fromLatLngZoom(LatLng(fix.lat, fix.lng), 16f)
                }
                LaunchedEffect(fix.lat, fix.lng) {
                    runCatching { camera.animate(CameraUpdateFactory.newLatLng(LatLng(fix.lat, fix.lng)), 800) }
                }
                GoogleMap(
                    modifier = Modifier.fillMaxSize(),
                    cameraPositionState = camera,
                    properties = MapProperties(mapStyleOptions = LightMapStyle),
                    // A picture of where you are; it sits in a scrolling page.
                    uiSettings = MapUiSettings(compassEnabled = false, myLocationButtonEnabled = false,
                        zoomControlsEnabled = false, mapToolbarEnabled = false, indoorLevelPickerEnabled = false,
                        scrollGesturesEnabled = false, zoomGesturesEnabled = false, rotationGesturesEnabled = false,
                        tiltGesturesEnabled = false)
                ) {
                    LiveMarker(
                        key = uid.ifEmpty { "me" },
                        name = name,
                        target = Point(fix.lat, fix.lng),
                        bearingDeg = fix.bearingDeg?.takeIf { (fix.speedMps ?: 0f) > 0.5f },
                        accuracyM = fix.accuracyM.toDouble(),
                        trail = emptyList(),
                        // Your colour always; the pulsing ring only while sharing.
                        style = MarkerStyle(MarkerLook.OWN, ring = state.sharingActive),
                        detailed = true,
                        zoom = camera.position.zoom,
                        density = density.density
                    )
                }
            }
        }
        Row(Modifier.padding(start = AmicaDimens.CardPadding, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(state.address ?: if (fix == null) "Your location" else "Finding the address…",
                    style = AmicaText.Body, maxLines = 2)
                LiveLocationLogic.accuracyText(fix?.accuracyM?.toDouble())?.let { Text(it, style = AmicaText.Caption) }
            }
            if (!state.sharingActive) {
                AmicaTextButton(text = "Update", onClick = onRefresh, enabled = !state.isGettingLocation)
            }
        }
    }
}

/** Explains before asking, then handles "denied" and "don't ask again". */
@Composable
private fun PermissionCard(step: PermissionStep, onAllow: () -> Unit, onSettings: () -> Unit) {
    when (step) {
        PermissionStep.READY -> Unit
        PermissionStep.EXPLAIN -> NoticeCard(
            Icons.Filled.LocationOff, "Allow location to share it",
            "Your location is used only while you share, and only the people you choose can see it. " +
                    "Sharing ends on its own at the time you pick.",
            "Allow location", onAllow
        )
        PermissionStep.DENIED -> NoticeCard(
            Icons.Filled.LocationOff, "Location is off",
            "Without it, your position can't be shared. You can allow it now, or keep it off.",
            "Allow location", onAllow
        )
        PermissionStep.BLOCKED -> NoticeCard(
            Icons.Filled.LocationOff, "Location is turned off for this app",
            "To share it, open the app's settings, then Permissions, Location, and choose \"Allow only while using the app\".",
            "Open settings", onSettings
        )
    }
}

@Composable
private fun NoticeCard(icon: ImageVector, title: String, text: String, action: String, onAction: () -> Unit) {
    AmicaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = AmicaTeal)
            Spacer(Modifier.width(10.dp))
            Text(title, style = AmicaText.CardTitle)
        }
        Text(text, style = AmicaText.CardBody)
        AmicaPrimaryButton(text = action, onClick = onAction)
    }
}

/** While sharing: a pulsing dot, who it goes to, how long, when it stops, and the two actions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SharingStatusCard(state: LocationSharingUiState, onAddTime: (Int) -> Unit, onStop: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            now = System.currentTimeMillis()
        }
    }
    val pulse = rememberInfiniteTransition(label = "sharing").animateFloat(
        initialValue = 1f, targetValue = 0.3f, animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "dot"
    )
    // Selected = the peach Amica card, so the running share stands out from the rest.
    AmicaCard(selected = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).alpha(pulse.value).clip(CircleShape).background(LiveGreen))
            Spacer(Modifier.width(10.dp))
            Text(SenderShareLogic.sharingWithText(state.sharingWith), style = AmicaText.CardTitle)
        }
        state.startedAtMillis?.let { Text(SenderShareLogic.elapsedText(now - it), style = AmicaText.Body) }
        Text(state.expiresAtMillis?.let { "Stops automatically at ${clockTime(it)}" } ?: "Shares until you stop it",
            style = AmicaText.Body)
        Text("It keeps going with the screen off and on the weather screen. Stopping deletes your location and trail straight away.",
            style = AmicaText.CardBody)
        if (state.expiresAtMillis != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiveLocationLogic.ADD_TIME_MINUTES.forEach { minutes ->
                    AmicaSecondaryButton(text = "+${durationLabel(minutes)}", onClick = { onAddTime(minutes) },
                        modifier = Modifier)
                }
            }
        }
        AmicaDangerButton(
            text = if (state.isStoppingShare) "Stopping…" else "Stop sharing",
            onClick = onStop,
            enabled = !state.isStoppingShare
        )
    }
}

// ---------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------

private fun hasLocationPermission(context: Context): Boolean =
    listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

private fun batteryWarning(context: Context): Boolean {
    val power = context.getSystemService(PowerManager::class.java)
    return SenderShareLogic.showBatteryWarning(Build.MANUFACTURER, power?.isIgnoringBatteryOptimizations(context.packageName) == true)
}

/** The app's own settings page: Permissions, and on Samsung, Battery. */
private fun appSettings(context: Context) =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))

private fun durationLabel(minutes: Int?): String = when {
    minutes == null -> "Until I stop"
    minutes < 60 -> "$minutes min"
    else -> "${minutes / 60} h"
}
