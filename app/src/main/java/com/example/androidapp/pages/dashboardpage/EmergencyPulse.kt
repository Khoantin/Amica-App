package com.example.androidapp.pages.dashboardpage

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

// Out and back, so one full pulse takes 1.2 seconds.
private const val HALF_PULSE_MILLIS = 600

/**
 * Slow swell with a soft glow around a pill-shaped button. The button itself
 * never fades or changes colour, so there is no flashing and its text stays
 * readable. Does nothing when the phone's animations are turned off.
 */
@Composable
internal fun Modifier.gentlePulse(glow: Color): Modifier {
    if (!rememberAnimationsEnabled()) return this

    val pulse = rememberInfiniteTransition(label = "emergency pulse").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(HALF_PULSE_MILLIS, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "emergency pulse"
    )

    // Read only while drawing, so the dashboard doesn't recompose every frame.
    return this
        .graphicsLayer {
            val scale = 1f + 0.02f * pulse.value
            scaleX = scale
            scaleY = scale
        }
        .drawBehind {
            val spread = 8.dp.toPx() * pulse.value
            val radius = 28.dp.toPx() + spread
            drawRoundRect(
                color = glow.copy(alpha = 0.25f * pulse.value),
                topLeft = Offset(-spread, -spread),
                size = Size(size.width + 2 * spread, size.height + 2 * spread),
                cornerRadius = CornerRadius(radius, radius)
            )
        }
}

/** False when "Remove animations" is on. Follows the setting while on screen. */
@Composable
private fun rememberAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    var enabled by remember(context) { mutableStateOf(animationsEnabled(context)) }

    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                enabled = animationsEnabled(context)
            }
        }
        context.contentResolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer
        )
        enabled = animationsEnabled(context)
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }

    return enabled
}

private fun animationsEnabled(context: Context): Boolean =
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    ) > 0f
