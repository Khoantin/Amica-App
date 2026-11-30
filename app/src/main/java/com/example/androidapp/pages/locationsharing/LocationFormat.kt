package com.example.androidapp.pages.locationsharing

import java.util.Calendar

// Display-only helpers for the two location pages. Nothing here changes what
// is sent or stored.

/** "2:03 p.m." */
internal fun clockTime(millis: Long): String {
    val calendar = Calendar.getInstance().apply { timeInMillis = millis }
    val hour24 = calendar.get(Calendar.HOUR_OF_DAY)
    val hour12 = if (hour24 % 12 == 0) 12 else hour24 % 12
    val minute = calendar.get(Calendar.MINUTE).toString().padStart(2, '0')
    return "$hour12:$minute ${if (hour24 < 12) "a.m." else "p.m."}"
}
