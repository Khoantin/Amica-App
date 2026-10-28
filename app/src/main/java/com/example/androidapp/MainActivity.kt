package com.example.androidapp

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.RequiresApi
import com.example.androidapp.navigation.AppNavigation
import com.example.androidapp.ui.theme.AndroidAppTheme

class MainActivity : ComponentActivity() {

    private var screenshotMonitor: ScreenshotMonitor? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            AndroidAppTheme {
                AppNavigation()
            }
        }
    }

    override fun onStart() {
        super.onStart()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val monitor = screenshotMonitor
                ?: ScreenshotMonitor(this).also {
                    screenshotMonitor = it
                }

            monitor.start()
        }
    }

    override fun onStop() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            screenshotMonitor?.stop()
        }

        super.onStop()
    }

    // Created only on Android 14 and newer.
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private class ScreenshotMonitor(
        private val activity: Activity
    ) {

        private var registered = false

        private val callback = Activity.ScreenCaptureCallback {
            Toast.makeText(
                activity,
                "Screenshot detected.",
                Toast.LENGTH_SHORT
            ).show()
        }

        fun start() {
            if (registered) return

            activity.registerScreenCaptureCallback(
                activity.mainExecutor,
                callback
            )

            registered = true
        }

        fun stop() {
            if (!registered) return

            activity.unregisterScreenCaptureCallback(callback)

            registered = false
        }
    }
}