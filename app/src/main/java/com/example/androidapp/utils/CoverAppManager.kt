package com.example.androidapp.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

object CoverAppManager {

    fun updateAppIconAndSplash(context: Context, coverAppType: String) {
        try {
            val pm = context.packageManager
            val weatherAlias = ComponentName(context, "com.example.androidapp.MainActivityWeather")
            val clickerAlias = ComponentName(context, "com.example.androidapp.MainActivityClicker")

            if (coverAppType == "IDLE_CLICKER") {
                pm.setComponentEnabledSetting(
                    clickerAlias,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
                pm.setComponentEnabledSetting(
                    weatherAlias,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            } else {
                pm.setComponentEnabledSetting(
                    weatherAlias,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
                pm.setComponentEnabledSetting(
                    clickerAlias,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        } catch (_: Exception) {}
    }
}
