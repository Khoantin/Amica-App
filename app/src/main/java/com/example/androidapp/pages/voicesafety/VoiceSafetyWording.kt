package com.example.androidapp.pages.voicesafety

// Display-only wording for messages that come from security/voice. The
// originals are unchanged there; anything not listed here is shown as it comes.

/** Tester text for a successful test match (VoicePhraseTester). */
internal const val TESTER_MATCH = "Phrase recognized successfully. Test only—no action triggered."

/** Plain wording for a tester message, or the message itself when there's no match. */
internal fun friendlyTestMessage(raw: String): String = when {
    raw == TESTER_MATCH -> "Phrase recognized. This was only a test, so nothing happened."
    raw == "Listening—say your phrase now." -> "Listening. Say your phrase now."
    raw.startsWith("Error 12") || raw.contains("not supported", ignoreCase = true) ->
        "English voice recognition isn't available on this phone."
    raw.startsWith("Error 13") || raw.contains("Install it", ignoreCase = true) ->
        "This phone needs the English speech model. Install it in your phone's speech settings."
    raw.startsWith("Recognition could not finish") ->
        "Couldn't finish listening. Try again in a quiet place."
    raw.startsWith("Model download failed") ->
        "The English speech model couldn't download. Try again later."
    else -> raw
}

/** How a test message should look: still working, matched, neutral or a problem. */
internal fun testMessageTone(raw: String, inProgress: Boolean): MessageTone = when {
    inProgress -> MessageTone.WORKING
    raw == TESTER_MATCH -> MessageTone.SUCCESS
    raw.startsWith("Test stopped") ||
        raw.startsWith("English model downloaded") ||
        raw.startsWith("Download scheduled") -> MessageTone.NEUTRAL
    else -> MessageTone.ERROR
}
