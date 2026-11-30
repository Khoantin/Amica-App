# Amica UI integration (#59–#62)

Branch: `integration/amica-ui-refresh`, from `development` at 55a5580 (includes #63).
Rule applied everywhere: her layout, components, wording and visuals win; my behaviour is kept and placed inside her design.

| PR | Branch | How it came in |
|---|---|---|
| #59 | `work/weather-sync` | **Not merged.** Cover-safe UI ported by hand (see below) |
| #60 | `work/amica-weather-credits` | Merged, no conflicts |
| #61 | `work/amica-emergency-ui-only` | Merged, 7 conflict hunks in 4 files, resolved (below) |
| #62 | `work/amica-admin-final` | Merged, no conflicts |

## #59: why it was ported, not merged

#59 targets `release/weather-only`, not `development`. It is the standalone WeatherNow store app: its commits "Remove safety features and unused dependencies from weather-only app" and "Remove obsolete safety-feature tests" delete the safety app. Against `development` it is +1,505 / −19,614 lines, branched from the old commit 12c142b. A `git merge` would have deleted `AppNavigation`, the privacy layer, Quick Exit, voice, contacts, location sharing, messaging, notes, documents and every emergency/offline/duress test, silently for any file `development` hadn't touched since 12c142b.

It was not superseded wholesale, but #60 (her later PR, built on `development` for this app) re-does the credits work for the main app, so #60's version of the Settings screen is the one kept where the two overlap.

### #59 changes brought in

| Change | Where |
|---|---|
| Data-credits footer on the cover home screen | `pages/weather/WeatherCredits.kt`, `WeatherHomeScreen.kt:491-493`. Text colour uses the theme's `onBackground` instead of hard-coded white, so it stays readable on the light cover theme |
| "Contact us" → "Contact support" label in cover Settings | `WeatherSettingsScreen.kt:75` |

### #59 changes kept out, and why

| #59 change | Why it is not in |
|---|---|
| Cover home: `coverHold` removed from the temperature, loading and error text | Breaks E6 (the 2 s hidden hold) |
| Cover: voice button and `CoverStatusBar` ("Refreshing weather… Cancel" / "Updated just now") removed from `WeatherScreen` | Breaks voice access/duress and the E6 cancel window and cooldown bar. The rest of her `WeatherScreen` layout (bottom nav, tabs, picker) is already identical to ours |
| Offline note "⚠ Offline • Showing weather from 9:31 AM" | Replaces the O1 note "Offline · Updated N ago", which must stay |
| Settings: Contact support opens `mailto:weathernow.cmpt395@gmail.com`, plus the email address and "Opens your email app…" caption | Our "Contact support" opens the in-app `weatherContact` screen (PUBLIC route, which #60 reworded to "Support messaging is currently unavailable"). A caption saying it opens email would be false, and sending from the cover through the user's own email account leaves a trace outside the app |
| Settings: "Privacy policy" link to the WeatherNow website | That policy covers the weather-only app, not this app's location, SMS and contacts data. #60's description lists an app-specific policy as still pending |
| Settings: "About WeatherNow" row and "DATA AND LICENCES" section | Superseded by #60, her later PR for this app: "App version" with the real version, and "WEATHER DATA AND LICENCES" rows |
| Package move `pages.weather` → `com.example.androidapp.weather` | A refactor with no visual effect, and it would touch every caller |
| `applicationId` → `com.cmpt395.team5.weathernow`, launcher/manifest and `MainActivity` showing only `WeatherScreen()` | Makes a different app: separate install, no Firebase config match, no passcode, safety routes or Quick Exit |
| Migration from the old store app's prefs (`legacyId`, `savedWeatherLocation`, `use_fahrenheit`, legacy cache keys, `WeatherMigrationTest`) | Only for upgrading the published standalone app. This app never wrote those prefs. Not visual |
| `ui/theme` Color/Theme reset to the default purple template | Would remove the Amica theme her #60–#62 screens use |
| `backup_rules.xml` / `data_extraction_rules.xml` reset to the sample template | Removes the exclusions that keep notes and documents out of cloud backup: a privacy regression |
| Deleted resources and features | Would remove the safety app |

## #60

No conflicts. Brings: the colour launcher icon (`@mipmap/ic_launcher`), "Permissions and privacy" in authenticated Account settings, the "Support messaging is currently unavailable" wording on the cover's support screen, app version and the licence rows in cover Settings, and `docs/amica-permissions-and-privacy-review.md`. Nothing on the cover mentions Amica.

## #61 conflicts and resolutions

| # | File | Her side (UI) | My side (behaviour) | Resolution |
|---|---|---|---|---|
| 1 | `CheckInTimerScreen.kt` header | `AmicaScreen`, `AmicaTopBar`, `AmicaLoading`, `AmicaErrorText`, notice in `AmicaCard` | Old Column/headline + `OfflineBanner("emergencyTimer")` | Her header; `OfflineBanner` under her top bar |
| 2 | `CheckInTimerScreen.kt` I'm safe | `AmicaPrimaryButton("I'm safe")` | Offline text "Your check-in is sent when you're back online…" | Her button, then my text in `AmicaText.Body` |
| 3 | `EmergencyInboxScreen.kt` body | `InboxOverview`, Active/Cancelled tabs, empty card, top-bar subtitle | `OfflineBanner("emergencyInbox")` | Her version; `OfflineBanner` item after her top bar |
| 4 | `EmergencySendScreen.kt` description | New wording in `AmicaText.Subtitle`, ending "Email isn't sent yet." | That sentence deliberately removed (9a86e76) | Her wording and style without "Email isn't sent yet." |
| 5 | `EmergencySendScreen.kt` Retry | Always `AmicaPrimaryButton` | Retry is secondary while the alert waits for signal (it sends by itself) | `AmicaSecondaryButton` when waiting quietly, otherwise `AmicaPrimaryButton` |
| 6 | `EmergencySetupScreen.kt` header | `AmicaTopBar("Safety settings")` + teal "Your safety, your way." card replace the old title | `OfflineBanner("emergencySetup")` + "Showing saved settings" note | Her header; banner and note (`AmicaText.Caption`) under her card |
| 7 | `EmergencySetupScreen.kt` receive switch | Moved into her collapsible "Incoming alerts" section | Offline-aware saved notice | Her structure; her moved switch uses `EmergencySetupRules.savedNotice(…)` |

Auto-merged files in #61 (`HiddenTriggerSetup`, `DuressPasscodeSetup`, `VoicePhraseSetup`, `EmergencyAlertUi`, `AppNavigation`, `PrivacyRoutePolicy`, new `EmergencyHubScreen`) were audited line by line. Nothing had to be restored. Her wording changes kept as-is: "Hidden gesture" / "Practice gesture", inbox "Reminder · {time}".

New in #61: the dashboard's Emergency button opens `emergencyHub` (Prepare alert / Check-in timer / Inbox / Setup). It is CRITICAL in `PrivacyRoutePolicy`, and `PushMessagesTest` checks it.

## #62

No conflicts. Admin restyle (dashboard, accounts, regional resources, guidance, staff messaging). The only behaviour change: the dashboard greets the admin by name, read from the admin's **own** `users/{uid}` (`AppNavigation.kt:1125`), which owner rules already allow. No other user's data is read; stats still come only from the count functions.

## Feature checklist

Paths are under `app/src/main/java/com/example/androidapp/`. Line numbers are at the head of this branch.

| Feature | ✅ | Where it lives in the new UI |
|---|---|---|
| **E6** 2 s hold on the temperature | ✅ | `pages/weather/CoverTrigger.kt:35` (`HOLD_MILLIS` = 2 000, `HiddenTriggerLogic.kt:104`); applied at `WeatherHomeScreen.kt:268, 293, 353` |
| E6 "Refreshing weather… Cancel", "Updated just now" | ✅ | `CoverStatusBar`, `CoverTrigger.kt:78-91`, in the cover bottom bar `WeatherScreen.kt:219` |
| E6 30 s cooldown and its bar | ✅ | `TriggerCooldown.MILLIS` `HiddenTriggerLogic.kt:57`; "Updated just now" bar as above |
| **Cover offline** "Offline · Updated N ago", no error/safety wording | ✅ | `offlineUpdatedText` `WeatherHomeScreen.kt:226, 517` |
| No "Amica" on the cover or reachable from it | ✅ | Cover files contain only colour constant names; Settings/credits/support text is WeatherNow-only. `PasscodeScreen.kt:85-88` stays "Enter passcode" (unchanged) |
| **E9** duress code at passcode | ✅ | `pages/weather/WeatherAppViewModel.kt:62-64` (`UnlockResult.DURESS`), unchanged |
| E9 duress hiding on Send and Recent alerts | ✅ | `EmergencySendScreen.kt:159, 1148-1150`; `EmergencyAlertUi.kt:230-245, 435-436` |
| E9 pretend cancel / "I'm okay" | ✅ | `EmergencySendScreen.kt:540-542, 665, 1152`; timer `CheckInTimerScreen.kt:258, 280, 305` |
| Send: contact picker, quick chips | ✅ | `EmergencySendScreen.kt:909-960` (In-app/SMS chips), `QUICK_MESSAGES` :1000 under her "Change message" |
| Send: 5 s Undo | ✅ | `EmergencySendScreen.kt:170, 526, 787-792`; `UndoCountdownCard` `EmergencyAlertUi.kt:444` |
| Send: location snapshot | ✅ | `EmergencySendScreen.kt:175, 277` |
| Send: live recipient timeline (Delivered, Notified, Seen, Response) | ✅ | `SentAlertTimeline` `EmergencySendScreen.kt:771, 848`; steps `EmergencyAlertUi.kt:185`; labels in `EmergencyAlertLogic` |
| Send: Texts section (Sent / Failed / Delivered) | ✅ | `SmsStatusSection` `EmergencySendScreen.kt:667`, `EmergencyAlertUi.kt:353` |
| Send: "Send by text instead" + warning | ✅ | `EmergencySendScreen.kt:195, 677, 718` |
| Send: "Text them that you're okay" | ✅ | `EmergencySendScreen.kt:818` |
| Send: Cancel alert, Return to WeatherNow, Recent alerts | ✅ | `:611, 783, 865` / `:822, 870` / `:1132` |
| Send: SMS permission before the countdown | ✅ | `withSmsPermission` `EmergencySendScreen.kt:222-232, 1105` |
| **O1** offline banner | ✅ | `OfflineBanner(...)` on Send `:624`, Setup `:442`, Inbox `:157`, Timer `:221` |
| O1 "Showing saved settings" | ✅ | `EmergencySetupScreen.kt:279, 443`; Send `:625` |
| O1 timeline "Texts sent · waiting for signal · Sent ✓" | ✅ | `EmergencySendScreen.kt:759-760` |
| O1 calm queued wording, quiet Retry | ✅ | `EmergencySendScreen.kt:892-903` |
| O1 911 card | ✅ | `NoServiceCard` Send `:764`, Timer `:233` |
| O1 store-and-forward once on reconnect | ✅ | `data/EmergencyDispatcher.kt:88-101, 210-216`, `EmergencyForwardJob` (unchanged) |
| **E7** "No one has responded yet / Reminder sent at…", Consider calling 911 | ✅ | `EscalationCardView` `EmergencySendScreen.kt:817`; `EmergencyAlertUi.kt:310, 313`; headline in `EscalationLogic` |
| **E8** start with durations, test 2 min debug only | ✅ | `CheckInTimerScreen.kt:652-656`; `src/debug/.../CheckInTestTimer.kt` = 2, `src/release` = null (unit-tested) |
| E8 I'm safe, add time (disabled offline) | ✅ | `CheckInTimerScreen.kt:446-471` |
| E8 fired state with Cancel alert, 911 card | ✅ | `CheckInTimerScreen.kt:507-548`, `:233` |
| Setup: per-contact in-app and SMS switches | ✅ | `EmergencySetupScreen.kt:567, 642` |
| Setup: phone numbers with country code | ✅ | E.164 check `:632`, hint `:657-658`; `data/EmergencySetupRules.kt:39` |
| Setup: linking, verify email | ✅ | `:336-375`, `VerifyEmailCard` `:445` |
| Setup: help message | ✅ | `:693-744` |
| Setup: Hidden trigger + Practice | ✅ | `:920` → `HiddenTriggerSetup.kt` ("Hidden gesture" / "Practice gesture") |
| Setup: voice phrase | ✅ | `:929` → `VoicePhraseSetup.kt` (valid-phrase guard `:185`) |
| Setup: duress passcode + Practice | ✅ | `:933` → `DuressPasscodeSetup.kt` (unlock-mode guard `:145-149`) |
| Setup: SMS privacy warning + permission prompts | ✅ | `SMS_PRIVACY_NOTE` `:216`; prompts `:122, 160, 174` |
| Inbox: live alerts, Active / Cancelled | ✅ | `EmergencyInboxScreen.kt:154-213` (her tabs and overview) |
| Inbox: "Reminder sent" | ✅ | `:314`, her wording "Reminder · {time}" |
| Inbox: duress wording | ✅ | Server-side `DURESS_LEAD` (`functions/emergencyEvents.js:38`) inside the alert message, shown in full in her "Emergency message" panel |
| Inbox: I'm calling / On my way / Can't help | ✅ | `ResponseButtons` `:322` → `EmergencyAlertUi.kt:490-515` |
| **L1** location hub, Share my location, live map | ✅ | Routes `locationHub` / `locationSharing` / `incomingLocationSharing` `AppNavigation.kt:679, 704, 721`; `LocationSharingScreen.kt:177, 287`; `IncomingLocationSharingScreen.kt:277` (unchanged) |
| Quick Exit on every screen | ✅ | Drawn on every non-PUBLIC route at `AppNavigation.kt:2466`, including the new `emergencyHub` |
| Route levels | ✅ | `security/PrivacyRoutePolicy.kt`: PUBLIC `weather`, `weatherContact`; emergency, staff routes and the new `emergencyHub` CRITICAL; everything else PROTECTED |
| **Admin** counts incl. Hidden trigger, Check-in timer, Duress passcode | ✅ | `pages/admin/AdminDashboardPage.kt:420-426`; Total accounts `:345` |
| Admins see no personal data | ✅ | Only the admin's own profile name is read; stats from count functions; no rules or functions changed |

## Could not keep

Nothing. The #59 items listed above were left out on purpose, for the reasons given.

## Noted, not changed

`pages/weather/PasscodeSetupScreen.kt:304, 330, 334` say "enter Amica". This is already on `development` and not from these PRs. It shows during first-time passcode creation after sign-in (`createPasscode`), not on the cover or the unlock screen.

## Verification

Run on the branch head, 2026-11-30. Nothing needed fixing.

| Check | Result |
|---|---|
| `./gradlew testDebugUnitTest` | 345 tests, 0 failures |
| `./gradlew assembleDebug` | BUILD SUCCESSFUL |
| `./gradlew lint` | 0 errors, 113 warnings, 20 hints |
| `functions`: `node --test *.test.js` | 498 pass, 0 fail |
| Rules tests, one `emulators:exec --project demo-deals-rules` per file | admin-audit-log 8, admin-guidance 8, admin-privacy 33, check-in-timer 20, emergency 113, location-shares 28, messaging 36, messaging.storage 25, push-devices 10, staff-messaging 15, support-documents 16, support-documents.storage 13, user-profile 38: all pass, 0 fail |
| `functions/supportPairing.integration.test.cjs` (emulator) | 25 pass, 0 fail |

Not run: instrumented tests (`connectedDebugAndroidTest`, needs a device) and a manual run on a phone.
