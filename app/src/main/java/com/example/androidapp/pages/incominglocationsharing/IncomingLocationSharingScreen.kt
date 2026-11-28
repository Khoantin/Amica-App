package com.example.androidapp.pages.incominglocationsharing

import android.Manifest
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.androidapp.data.IncomingLocationShare
import com.example.androidapp.pages.locationsharing.DarkMapStyle
import com.example.androidapp.pages.locationsharing.LightMapStyle
import com.example.androidapp.pages.locationsharing.LiveAvatar
import com.example.androidapp.pages.locationsharing.LiveLocationLogic
import com.example.androidapp.pages.locationsharing.LiveMarker
import com.example.androidapp.pages.locationsharing.ShareStatus
import com.example.androidapp.security.LocalPrivacyExternalInteraction
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.CameraMoveStartedReason
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import kotlin.math.roundToInt

/**
 * Someone's live location, like Google Maps' shared-location view: a full
 * map with their avatar moving smoothly, and a sheet with where they are.
 */
@Composable
fun IncomingLocationSharingScreen(
    onBackClick: () -> Unit,
    viewModel: IncomingLocationSharingViewModel = viewModel()
) {
    BackHandler(onBack = onBackClick)
    val state = viewModel.uiState

    when {
        state.isLoading -> CenteredMessage(onBackClick) { CircularProgressIndicator() }
        state.shares.isEmpty() -> CenteredMessage(onBackClick) {
            Text("Nobody is sharing their location with you", style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(6.dp))
            Text(state.errorMessage ?: "When a contact shares their live location with you, it appears here on a map.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        else -> LiveMapScreen(state, viewModel, onBackClick)
    }
}

@Composable
private fun CenteredMessage(onBackClick: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)) {
        TextButton(onClick = onBackClick, modifier = Modifier.heightIn(min = 48.dp)) { Text("Back") }
        Spacer(Modifier.height(24.dp))
        content()
    }
}

/** Who's selected: one sharer, or everyone at once. */
private const val EVERYONE = "*everyone*"

@Composable
private fun LiveMapScreen(
    state: IncomingLocationSharingUiState,
    viewModel: IncomingLocationSharingViewModel,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val external = LocalPrivacyExternalInteraction.current
    val dark = isSystemInDarkTheme()
    val withPosition = state.shares.filter { it.hasPosition && !it.ended }

    var selectedId by remember { mutableStateOf(state.shares.first().ownerId) }
    if (selectedId != EVERYONE && state.shares.none { it.ownerId == selectedId }) selectedId = state.shares.first().ownerId
    val selected = state.shares.firstOrNull { it.ownerId == selectedId }

    var following by remember { mutableStateOf(true) }
    var satellite by remember { mutableStateOf(false) }
    var sheetVisiblePx by remember { mutableFloatStateOf(0f) }
    val camera = rememberCameraPositionState {
        val first = withPosition.firstOrNull()
        position = CameraPosition.fromLatLngZoom(LatLng(first?.latitude ?: 53.5461, first?.longitude ?: -113.4938), 16f)
    }
    var shownPosition by remember { mutableStateOf<Point?>(null) }

    // Dragging the map pauses follow mode; Recenter turns it back on.
    LaunchedEffect(camera) {
        snapshotFlow { camera.isMoving to camera.cameraMoveStartedReason }.collect { (moving, reason) ->
            if (moving && reason == CameraMoveStartedReason.GESTURE) following = false
        }
    }
    // Follow the selected sharer along with their smoothly moving marker.
    LaunchedEffect(selectedId, following) {
        if (!following || selectedId == EVERYONE) return@LaunchedEffect
        snapshotFlow { shownPosition }.collect { point ->
            if (point != null && !camera.isMoving) camera.move(CameraUpdateFactory.newLatLng(LatLng(point.lat, point.lng)))
        }
    }

    fun fit(points: List<Point>) {
        val box = LiveMapLogic.boundsFor(points) ?: return
        following = false
        scope.launch {
            runCatching {
                camera.animate(CameraUpdateFactory.newLatLngBounds(
                    LatLngBounds(LatLng(box.south, box.west), LatLng(box.north, box.east)),
                    with(density) { 64.dp.roundToPx() }), 800)
            }
        }
    }

    fun recenter() {
        val share = selected?.takeIf { it.hasPosition && !it.ended }
        if (share == null) {
            fit(withPosition.map { Point(it.latitude, it.longitude) })
            return
        }
        following = true
        scope.launch { runCatching { camera.animate(CameraUpdateFactory.newLatLngZoom(LatLng(share.latitude, share.longitude), 16f), 700) } }
    }

    // "Show both of us": the only place this screen asks for location.
    var showBothPending by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        external(false)
        if (result.values.any { it }) {
            showBothPending = true
            viewModel.locateMe()
        } else Toast.makeText(context, "Without your location, only theirs can be shown.", Toast.LENGTH_SHORT).show()
    }
    fun showBoth() {
        if (!viewModel.hasLocationPermission()) {
            external(true)
            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            return
        }
        showBothPending = true
        viewModel.locateMe()
    }
    LaunchedEffect(showBothPending, state.myLocation) {
        val me = state.myLocation ?: return@LaunchedEffect
        if (!showBothPending) return@LaunchedEffect
        showBothPending = false
        val them = if (selectedId == EVERYONE) withPosition else listOfNotNull(selected?.takeIf { it.hasPosition && !it.ended })
        val points = LiveMapLogic.fitPoints(them.map { Point(it.latitude, it.longitude) }, me, state.myAccuracyM)
        if (points.size == them.size) {
            Toast.makeText(context, "Your location is only approximate, so only theirs is shown.", Toast.LENGTH_SHORT).show()
        }
        fit(points)
    }

    // Google Maps or the dialer: the privacy guard waits until we're back.
    val externalLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { external(false) }
    fun openExternal(intent: Intent, failure: String) {
        external(true)
        try {
            externalLauncher.launch(intent)
        } catch (_: Exception) {
            external(false)
            Toast.makeText(context, failure, Toast.LENGTH_SHORT).show()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val heightPx = with(density) { maxHeight.toPx() }
        val topBarHeight = 72.dp + if (state.shares.size > 1) 72.dp else 0.dp

        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = camera,
            properties = MapProperties(
                mapType = if (satellite) MapType.HYBRID else MapType.NORMAL,
                mapStyleOptions = if (satellite) null else if (dark) DarkMapStyle else LightMapStyle,
                isMyLocationEnabled = state.usableMe != null && viewModel.hasLocationPermission()
            ),
            uiSettings = MapUiSettings(compassEnabled = true, myLocationButtonEnabled = false, zoomControlsEnabled = false,
                mapToolbarEnabled = false, indoorLevelPickerEnabled = false),
            // Keeps the compass under the top bar and the Google logo above the sheet.
            contentPadding = PaddingValues(top = topBarHeight + 8.dp, bottom = with(density) { sheetVisiblePx.toDp() })
        ) {
            val zoom = camera.position.zoom
            withPosition.forEach { share ->
                LiveMarker(
                    key = share.ownerId,
                    name = share.ownerDisplayName,
                    target = Point(share.latitude, share.longitude),
                    // A cone only while they're actually moving.
                    bearingDeg = share.bearingDeg?.toFloat()?.takeIf { (share.speedMps ?: 0.0) > 0.5 },
                    accuracyM = share.accuracyM,
                    trail = share.trail,
                    live = statusOf(share) == ShareStatus.LIVE,
                    detailed = share.ownerId == selectedId,
                    zoom = zoom,
                    density = density.density,
                    onShown = { if (share.ownerId == selectedId) shownPosition = it },
                    onClick = {
                        selectedId = share.ownerId
                        following = true
                    }
                )
            }
        }

        // ---------------- top: back, and who's sharing ----------------
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MapButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = onBackClick)
                Spacer(Modifier.width(10.dp))
                Surface(shape = RoundedCornerShape(24.dp), shadowElevation = 4.dp, color = MaterialTheme.colorScheme.surface) {
                    Text(
                        text = if (selectedId == EVERYONE) "Everyone sharing with you" else "${selected?.ownerDisplayName ?: ""}'s location",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).semantics { heading() },
                        style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (state.shares.size > 1) {
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        AvatarChoice(selectedId == EVERYONE, "See everyone", { EveryoneIcon() }) {
                            selectedId = EVERYONE
                            fit(withPosition.map { Point(it.latitude, it.longitude) })
                        }
                    }
                    items(state.shares, key = { it.ownerId }) { share ->
                        AvatarChoice(selectedId == share.ownerId, share.ownerDisplayName, {
                            LiveAvatar(share.ownerDisplayName, share.ownerId, size = 44.dp, dimmed = statusOf(share) != ShareStatus.LIVE)
                        }) {
                            selectedId = share.ownerId
                            if (share.hasPosition && !share.ended) {
                                following = true
                                scope.launch {
                                    runCatching { camera.animate(CameraUpdateFactory.newLatLngZoom(LatLng(share.latitude, share.longitude), 16f), 700) }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ---------------- right: map buttons, just above the sheet (Quick Exit sits below it) ----------------
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset { IntOffset(0, -sheetVisiblePx.roundToInt()) }
                .padding(end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MapButton(if (satellite) Icons.Filled.Map else Icons.Filled.Layers, if (satellite) "Show the map" else "Show satellite") {
                satellite = !satellite
            }
            if (withPosition.isNotEmpty()) MapButton(Icons.Filled.People, "Show both of us") { showBoth() }
            if (withPosition.isNotEmpty()) MapButton(Icons.Filled.MyLocation, "Recenter", highlighted = !following) { recenter() }
        }

        // ---------------- the sheet ----------------
        LiveSheet(heightPx = heightPx, onVisibleHeight = { sheetVisiblePx = it }) {
            if (selectedId == EVERYONE) {
                EveryoneSheet(state.shares) { id ->
                    selectedId = id
                    following = true
                }
            } else selected?.let { share -> ShareSheet(share, state, ::openExternal) }
        }
    }
}

/** LIVE, Last seen or Sharing ended, kept current by the clock. */
@Composable
private fun statusOf(share: IncomingLocationShare): ShareStatus {
    val (now, elapsed) = rememberTicker()
    return LiveLocationLogic.status(share.updatedAt?.toDate()?.time, now, elapsed - share.receivedAtElapsed, share.ended)
}

/** This phone's clock (wall and elapsed), ticking every second so ages stay current. */
@Composable
private fun rememberTicker(): Pair<Long, Long> {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var elapsed by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            now = System.currentTimeMillis()
            elapsed = SystemClock.elapsedRealtime()
        }
    }
    return now to elapsed
}

// ---------------------------------------------------------------
// The sheet
// ---------------------------------------------------------------

/** A bottom sheet with three stops (peek, half, full), dragged and flung like Google Maps'. */
@Composable
private fun LiveSheet(heightPx: Float, onVisibleHeight: (Float) -> Unit, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val peek = with(density) { 176.dp.toPx() }
    val anchors = remember(heightPx) {
        mapOf(SheetStop.PEEK to heightPx - peek, SheetStop.HALF to heightPx * 0.5f, SheetStop.FULL to heightPx * 0.12f)
    }
    val full = anchors.getValue(SheetStop.FULL)
    // A plain state, so drags move the sheet in the same frame.
    var offset by remember { mutableFloatStateOf(heightPx * 0.5f) }
    var settling by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(heightPx) {
        snapshotFlow { offset }.collect { onVisibleHeight((heightPx - it).coerceAtLeast(0f)) }
    }
    /** Moves the sheet by [delta], within its stops; returns how much it moved. */
    fun move(delta: Float): Float {
        settling?.cancel()
        val before = offset
        offset = (offset + delta).coerceIn(full, anchors.getValue(SheetStop.PEEK))
        return offset - before
    }
    fun settle(velocity: Float) {
        val target = anchors.getValue(LiveMapLogic.settle(offset, velocity, anchors))
        settling = scope.launch {
            animate(offset, target, velocity, spring(stiffness = 400f)) { value, _ -> offset = value }
        }
    }
    // The content scrolls only once the sheet is at full: dragging up grows the sheet first,
    // and dragging down with the content at its top shrinks it, like Google Maps.
    val nested = remember(anchors) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                if (available.y < 0 && source == NestedScrollSource.UserInput) Offset(0f, move(available.y)) else Offset.Zero

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                if (available.y > 0 && source == NestedScrollSource.UserInput) Offset(0f, move(available.y)) else Offset.Zero

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (offset <= full + 0.5f) return Velocity.Zero
                settle(available.y)
                return available
            }
        }
    }
    val dragState = rememberDraggableState { move(it) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(with(density) { (heightPx - full).toDp() })
            .offset { IntOffset(0, offset.roundToInt()) }
            .shadow(16.dp, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .nestedScroll(nested)
            .draggable(dragState, Orientation.Vertical, onDragStopped = { settle(it) }),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        // Scrolls at full, so the last actions always reach above Quick Exit on small phones.
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Box(
                Modifier.align(Alignment.CenterHorizontally).padding(vertical = 10.dp)
                    .size(width = 36.dp, height = 4.dp).clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.outlineVariant)
                    .semantics { contentDescription = "Drag to show more or less" }
            )
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShareSheet(share: IncomingLocationShare, state: IncomingLocationSharingUiState, open: (Intent, String) -> Unit) {
    val context = LocalContext.current
    val (now, _) = rememberTicker()
    val status = statusOf(share)
    val address = state.addresses[share.ownerId]

    Row(verticalAlignment = Alignment.CenterVertically) {
        LiveAvatar(share.ownerDisplayName, share.ownerId, size = 48.dp, dimmed = status != ShareStatus.LIVE)
        Spacer(Modifier.width(12.dp))
        Text(share.ownerDisplayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        StatusChip(share)
    }
    Spacer(Modifier.height(12.dp))

    if (share.ended || !share.hasPosition) {
        Text(
            if (share.ended) "They stopped sharing, or it ended. Their location is no longer available."
            else "Waiting for their first location…",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(96.dp))
        return
    }

    Text(address ?: "Finding the address…", style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.height(4.dp))
    val updatedAge = share.updatedAt?.toDate()?.time?.let { now - it }
    Text(
        listOfNotNull(updatedAge?.let { LiveMapLogic.updatedText(it) }, LiveLocationLogic.activityLabel(share.speedMps?.toFloat()))
            .joinToString(" · "),
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val details = listOfNotNull(
        LiveMapLogic.batteryText(share.batteryPct, share.charging, share.batteryLow),
        state.usableMe?.let { LiveMapLogic.distanceText(LiveLocationLogic.distanceM(it.lat, it.lng, share.latitude, share.longitude)) },
        LiveLocationLogic.accuracyText(share.accuracyM)
    )
    if (details.isNotEmpty()) {
        Text(details.joinToString(" · "), style = MaterialTheme.typography.bodyMedium,
            color = if (share.batteryLow && !share.charging) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(
        share.expiresAt?.let { "Sharing until ${DateFormat.getTimeInstance(DateFormat.SHORT).format(it.toDate())}" }
            ?: "Sharing until they stop",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(16.dp))

    val at = "${share.latitude},${share.longitude}"
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.phones[share.ownerId]?.let { phone ->
            ActionButton(Icons.Filled.Call, "Call") { open(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")), "No phone app is available.") }
        }
        ActionButton(Icons.Filled.Directions, "Directions") {
            // Google Maps' own navigation by intent: no Directions API cost.
            val navigation = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$at&mode=w"))
                .setPackage("com.google.android.apps.maps")
            val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$at&travelmode=walking"))
            open(if (navigation.resolveActivity(context.packageManager) != null) navigation else web, "No maps app is available.")
        }
        ActionButton(Icons.Filled.Map, "Open in Google Maps") {
            open(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=$at")), "No maps app is available.")
        }
        if (address != null) {
            ActionButton(Icons.Filled.ContentCopy, "Copy address") {
                copySensitive(context, address)
                Toast.makeText(context, "Address copied", Toast.LENGTH_SHORT).show()
            }
        }
    }
    // Room for Quick Exit at the bottom.
    Spacer(Modifier.height(96.dp))
}

@Composable
private fun EveryoneSheet(shares: List<IncomingLocationShare>, onSelect: (String) -> Unit) {
    Text("Sharing with you", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    shares.forEach { share ->
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { onSelect(share.ownerId) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiveAvatar(share.ownerDisplayName, share.ownerId, size = 40.dp, dimmed = statusOf(share) != ShareStatus.LIVE)
            Spacer(Modifier.width(12.dp))
            Text(share.ownerDisplayName, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            StatusChip(share)
        }
    }
    Spacer(Modifier.height(96.dp))
}

// ---------------------------------------------------------------
// Small pieces
// ---------------------------------------------------------------

/** LIVE (green, pulsing) under 2 minutes, then amber "Last seen", then grey "Sharing ended". */
@Composable
private fun StatusChip(share: IncomingLocationShare) {
    val (now, elapsed) = rememberTicker()
    val status = statusOf(share)
    val age = maxOf(share.updatedAt?.toDate()?.time?.let { now - it } ?: 0L, elapsed - share.receivedAtElapsed)
    val (label, background, foreground) = when (status) {
        ShareStatus.LIVE -> Triple("LIVE", Color(0xFFE6F4EA), Color(0xFF137333))
        ShareStatus.LAST_SEEN -> Triple(LiveLocationLogic.lastSeenText(age), Color(0xFFFEF7E0), Color(0xFF8A5A00))
        ShareStatus.ENDED -> Triple("Sharing ended", Color(0xFFF1F3F4), Color(0xFF5F6368))
    }
    val pulse = rememberInfiniteTransition(label = "live").animateFloat(
        initialValue = 1f, targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse"
    )
    Surface(shape = RoundedCornerShape(50.dp), color = background) {
        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).alpha(if (status == ShareStatus.LIVE) pulse.value else 1f).clip(CircleShape).background(foreground))
            Spacer(Modifier.width(6.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = foreground)
        }
    }
}

@Composable
private fun MapButton(icon: ImageVector, label: String, highlighted: Boolean = false, onClick: () -> Unit) {
    SmallFloatingActionButton(
        onClick = onClick,
        containerColor = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        contentColor = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(48.dp)
    ) { Icon(icon, contentDescription = label) }
}

@Composable
private fun ActionButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

@Composable
private fun AvatarChoice(selected: Boolean, label: String, avatar: @Composable () -> Unit, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(64.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
            .semantics { contentDescription = label }
    ) {
        Box(
            Modifier.clip(CircleShape)
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                .padding(3.dp)
        ) { avatar() }
        Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)) {
            Text(label.substringBefore(' '), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp))
        }
    }
}

@Composable
private fun EveryoneIcon() {
    Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

/** Copies [text], marked sensitive so Android 13+ doesn't show it in the clipboard preview. */
private fun copySensitive(context: Context, text: String) {
    val clip = ClipData.newPlainText("Address", text)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    }
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
}
