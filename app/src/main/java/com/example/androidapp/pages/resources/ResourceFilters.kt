package com.example.androidapp.pages.resources

/** Pure filter rules for the Resources screen, tested on the JVM. */
internal object ResourceFilters {
    /** [any] is the "no filter" value used by the need and contact menus. */
    fun matches(
        need: String,
        contactMethods: List<String>,
        open24x7: Boolean,
        selectedNeed: String,
        selectedMethod: String,
        only24x7: Boolean,
        any: String
    ): Boolean =
        (selectedNeed == any || need == selectedNeed) &&
                (selectedMethod == any || selectedMethod in contactMethods) &&
                (!only24x7 || open24x7)
}
