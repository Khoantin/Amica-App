package com.example.androidapp.ui.components

import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.androidapp.security.PrivacyLevel
import com.example.androidapp.security.PrivacyRoutePolicy

// Messaging screens keep the automatic system bar style.
private val messagingRoutes = setOf(
    "messages",
    "adminStaffMessages",
    "adminStaffThread/{supportUid}",
    "supportStaffThread"
)

/** True for the cream Amica screens; false for the covers and messaging. */
private fun usesDarkStatusBarIcons(route: String?): Boolean =
    route != null &&
            PrivacyRoutePolicy.levelFor(route) != PrivacyLevel.PUBLIC &&
            route !in messagingRoutes

/**
 * Keeps status bar icons dark on Amica's cream background, even when the phone
 * is in dark mode. Covers and messaging keep their own system bar style.
 *
 * [liveRoute] is read on every frame rather than passed as composed state: the
 * weather cover resets the system bars when its exit animation ends, after the
 * route has already changed, and nothing may be applied once a cover is current.
 */
@Composable
fun AmicaStatusBarIcons(
    activity: ComponentActivity,
    currentRoute: String?,
    liveRoute: () -> String?
) {
    val view = LocalView.current
    val latestLiveRoute by rememberUpdatedState(liveRoute)

    DisposableEffect(activity, view) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        val listener = ViewTreeObserver.OnPreDrawListener {
            if (
                usesDarkStatusBarIcons(latestLiveRoute()) &&
                !controller.isAppearanceLightStatusBars
            ) {
                controller.isAppearanceLightStatusBars = true
            }
            true
        }
        view.viewTreeObserver.addOnPreDrawListener(listener)
        onDispose {
            view.viewTreeObserver.removeOnPreDrawListener(listener)
        }
    }

    // The weather cover sets its own bars and the game cover uses
    // AutomaticSystemBars, so "weather" is deliberately not handled here.
    LaunchedEffect(activity, currentRoute) {
        if (currentRoute == "weatherContact" || currentRoute in messagingRoutes) {
            activity.enableEdgeToEdge()
        }
    }
}

/** Restores the automatic system bar style, as the game cover has always had. */
@Composable
fun AutomaticSystemBars(activity: ComponentActivity) {
    LaunchedEffect(activity) {
        activity.enableEdgeToEdge()
    }
}
