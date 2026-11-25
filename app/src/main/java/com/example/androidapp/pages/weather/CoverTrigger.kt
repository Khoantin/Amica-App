package com.example.androidapp.pages.weather

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.androidapp.pages.emergency.HiddenTriggerLogic

/** All the cover ever shows about a hidden alert. It looks like an ordinary refresh, sent or not. */
enum class CoverStatus { IDLE, REFRESHING, UPDATED }

/**
 * A still, one-finger hold. Deliberately not a long-click: that would show a
 * ripple, fire sooner, and be announced by TalkBack.
 */
@Composable
fun Modifier.coverHold(onHold: () -> Unit): Modifier {
    val latestOnHold by rememberUpdatedState(onHold)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val endedEarly = withTimeoutOrNull(HiddenTriggerLogic.HOLD_MILLIS) {
                while (true) {
                    // After scrolling had its chance to claim the movement.
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    val finger = event.changes.firstOrNull { it.id == down.id }
                    if (finger == null || !HiddenTriggerLogic.stillHolding(
                            movedPx = (finger.position - down.position).getDistance(),
                            slopPx = viewConfiguration.touchSlop,
                            pressedPointers = event.changes.count { it.pressed },
                            consumed = finger.isConsumed
                        )
                    ) break
                }
            }
            if (endedEarly == null) latestOnHold()
        }
    }
}

/** One short buzz, whatever the phone's touch-feedback setting. */
fun vibrateOnce(context: Context) {
    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION") context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    } ?: return
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(VIBRATION_MILLIS, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION") vibrator.vibrate(VIBRATION_MILLIS)
        }
    }
}

private const val VIBRATION_MILLIS = 60L

@Composable
fun CoverStatusBar(status: CoverStatus, onCancel: () -> Unit) {
    if (status == CoverStatus.IDLE) return
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (status == CoverStatus.REFRESHING) "Refreshing weather…" else "Updated just now",
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface
        )
        if (status == CoverStatus.REFRESHING) {
            TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
