package com.example.androidapp.pages.locationsharing

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import com.example.androidapp.pages.incominglocationsharing.LiveMapLogic
import com.example.androidapp.pages.incominglocationsharing.MarkerLook
import com.example.androidapp.pages.incominglocationsharing.MarkerStyle
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.pages.incominglocationsharing.Point
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.Polygon
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberMarkerState
import kotlin.math.cos
import kotlin.math.pow

/** Google's route blue, for the trail, the accuracy circle and the cone. */
val LiveBlue = Color(0xFF1A73E8)
val LiveGreen = Color(0xFF1E8E3E)

private val DimmedGrey = Color(0xFF9AA0A6)

/** The same colour for the same person, every time. */
fun avatarColor(key: String): Color = Color(LiveMapLogic.AVATAR_COLORS[LiveMapLogic.avatarColorIndex(key)])

private fun colorFor(look: MarkerLook, key: String): Color = when (look) {
    MarkerLook.OWN -> AmicaTeal
    MarkerLook.PERSON -> avatarColor(key)
    MarkerLook.DIMMED -> DimmedGrey
}

/**
 * A round avatar with initials and a white border, like Google Maps' shared-location
 * pins. Without a [name], a person icon, never initials of a placeholder.
 */
@Composable
fun LiveAvatar(name: String?, key: String, size: Dp = 44.dp, look: MarkerLook = MarkerLook.PERSON) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(colorFor(look, key))
            .border(3.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (name.isNullOrBlank()) {
            Icon(Icons.Filled.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.55f))
        } else {
            Text(
                text = LiveMapLogic.initials(name),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.36f).sp
            )
        }
    }
}

/** Metres covered by one screen pixel at [zoom], at [lat]. */
fun metersPerPixel(lat: Double, zoom: Float, density: Float): Double =
    156_543.03392 * cos(Math.toRadians(lat)) / 2.0.pow(zoom.toDouble()) / density

/**
 * A sharer on the map: the avatar, moved smoothly over a second to each new
 * position, with (when [detailed]) the accuracy circle, a heading cone, the
 * fading trail and, when [style] has one, a soft pulsing ring.
 */
@Composable
fun LiveMarker(
    key: String,
    name: String?,
    target: Point,
    bearingDeg: Float?,
    accuracyM: Double?,
    trail: List<TrailPoint>,
    style: MarkerStyle,
    detailed: Boolean,
    zoom: Float,
    density: Float,
    onShown: (Point) -> Unit = {},
    onClick: () -> Unit = {}
) {
    // Interpolated position and bearing, from where it was drawn to the new target.
    var shown by remember(key) { mutableStateOf(target) }
    var shownBearing by remember(key) { mutableStateOf(bearingDeg ?: 0f) }
    val progress = remember(key) { Animatable(1f) }
    LaunchedEffect(target, bearingDeg) {
        val from = shown
        val fromBearing = shownBearing
        progress.snapTo(0f)
        progress.animateTo(1f, tween(LiveMapLogic.ANIMATION_MILLIS.toInt(), easing = LinearEasing)) {
            shown = LiveMapLogic.interpolate(from, target, value)
            if (bearingDeg != null) shownBearing = LiveMapLogic.interpolateBearing(fromBearing, bearingDeg, value)
            onShown(shown)
        }
    }
    val position = LatLng(shown.lat, shown.lng)

    if (detailed) {
        val alphas = LiveMapLogic.trailAlphas(trail.size - 1)
        trail.zipWithNext().forEachIndexed { i, (a, b) ->
            Polyline(points = listOf(LatLng(a.lat, a.lng), LatLng(b.lat, b.lng)), color = LiveBlue.copy(alpha = alphas[i]),
                width = 12f, zIndex = 1f)
        }
        // Hidden when only approximate: a circle many km wide hides the map.
        LiveLocationLogic.accuracyCircleM(accuracyM)?.let {
            Circle(center = position, radius = it, fillColor = LiveBlue.copy(alpha = 0.12f),
                strokeColor = LiveBlue.copy(alpha = 0.35f), strokeWidth = 2f, zIndex = 2f)
        }
        if (bearingDeg != null) {
            val cone = LiveMapLogic.headingCone(shown, shownBearing,
                lengthM = 70 * metersPerPixel(shown.lat, zoom, 1f) / metersPerPixel(shown.lat, 16f, 1f))
            Polygon(points = cone.map { LatLng(it.lat, it.lng) }, fillColor = LiveBlue.copy(alpha = 0.22f),
                strokeColor = Color.Transparent, strokeWidth = 0f, zIndex = 3f)
        }
    }
    if (style.ring) {
        // Sized in screen pixels, so it looks the same at every zoom.
        val pulse = rememberInfiniteTransition(label = "ring").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1_600, easing = LinearEasing), RepeatMode.Restart), label = "ring"
        )
        val mpp = metersPerPixel(shown.lat, zoom, 1f)
        Circle(center = position, radius = (26 + 22 * pulse.value) * density * mpp,
            fillColor = LiveBlue.copy(alpha = 0.25f * (1f - pulse.value)), strokeColor = Color.Transparent,
            strokeWidth = 0f, zIndex = 4f)
    }
    val markerState = rememberMarkerState(key = key, position = position)
    markerState.position = position
    // The keys re-render the marker's bitmap when the name or style changes.
    MarkerComposable(key, name.orEmpty(), style, state = markerState, anchor = Offset(0.5f, 0.5f), zIndex = 5f,
        onClick = { onClick(); true }) {
        LiveAvatar(name = name, key = key, look = style.look)
    }
}

/** A clean light style: fewer shop and business pins. */
val LightMapStyle = MapStyleOptions(
    """[
  {"featureType":"poi.business","stylers":[{"visibility":"off"}]},
  {"featureType":"poi","elementType":"labels.icon","stylers":[{"saturation":-60},{"lightness":20}]},
  {"featureType":"transit","elementType":"labels.icon","stylers":[{"visibility":"off"}]}
]"""
)
