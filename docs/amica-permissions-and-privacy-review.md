# Amica permissions and privacy review

This is an engineering inventory, not a published privacy policy or a claim that Play disclosures are complete. It reflects the main manifest and the debug merged manifest inspected during this change. Review the merged release manifest, deployed services, actual retention, recipients, vendors, and Play Console declarations before release.

| Permission | Source and observed purpose |
| --- | --- |
| INTERNET | Main manifest. Network access for weather, search, map assets, Firebase, and other online features. |
| ACCESS_NETWORK_STATE | Main manifest. Connectivity monitoring, including check-in retry behavior. |
| ACCESS_COARSE_LOCATION and ACCESS_FINE_LOCATION | Main manifest. Requested in location sharing, incoming sharing, emergency, and check-in flows where location is selected. |
| RECORD_AUDIO | Main manifest. Requested during voice setup; explicit voice sessions use the on-device speech recognizer when available. A recognition model may be downloaded during setup. |
| SEND_SMS | Main manifest. Optional phone-sent emergency and check-in texts; requested in the relevant safety flow. |
| POST_NOTIFICATIONS | Main manifest. Requested in safety and sharing flows for notifications and reminders on supported Android versions. |
| FOREGROUND_SERVICE and FOREGROUND_SERVICE_LOCATION | Main manifest. Location foreground services support live sharing and the voice-location flow. |
| SCHEDULE_EXACT_ALARM | Main manifest. Special access used for timely device-sent check-in texts where supported; the server-side alert is separate. |
| RECEIVE_BOOT_COMPLETED | Main manifest. The check-in receiver restores scheduled work after restart and handles package/time changes. |
| DETECT_SCREEN_CAPTURE | Main manifest. Android 14+ screen capture callback reports screenshots while the activity is active. |
| VIBRATE | Main manifest. Feedback for the configured cover trigger and its practice flow. |
| WAKE_LOCK | Added by a dependency in the inspected debug merged manifest. Confirm the current dependency's behavior and release manifest. |
| com.google.android.c2dm.permission.RECEIVE | Added by a dependency in the inspected debug merged manifest; Firebase Messaging is configured. Review the release manifest and delivery behavior. |
| com.google.android.providers.gsf.permission.READ_GSERVICES | Added by a dependency in the inspected debug merged manifest. Confirm the current dependency's purpose and release manifest. |
| com.example.androidapp.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION | Signature-protected permission generated in the inspected debug merged manifest for AndroidX receiver infrastructure. Confirm the corresponding release manifest. |

## Data and external services requiring policy review

The code uses Firebase Authentication, Firestore, Storage, Functions and Messaging for account and feature workflows, including messaging, documents, contacts, safety alerts and location sharing. Actual data categories, recipients, retention and deployed server behavior require a separate end-to-end review.

Weather forecasts and location search use Open-Meteo; the weather map loads Leaflet assets from unpkg.com and OpenStreetMap tiles. The operating system geocoder may use a device-dependent provider for map-point names. Google Maps and Play services are also used in location-sharing features. Review the requests, service terms, attribution, caching and privacy disclosures, including IP addresses, user-entered searches, map areas and selected coordinates.

Voice phrase matching explicitly uses Android's on-device speech recognizer when available; setup can request a model download. Review the platform provider's behavior and all voice-related storage and safety flows before making broader privacy claims. Phone-sent SMS is handed to the carrier. The weather support screen does not currently send messages; an Amica-approved support destination is required before enabling email support.

No Amica-wide privacy policy URL or approved policy content was identified in the app source. Do not substitute the standalone weather-only policy. The team must approve an Amica-appropriate policy, provide its URL, review Play Data Safety and permissions declarations, and verify all third-party licence notices before publication.
