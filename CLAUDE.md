# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

SIPConnect is an Android application (Kotlin + Jetpack Compose) that integrates with a SIPConnectServer to handle SIP device registration, incoming call notifications via FCM, and SMS messaging. On an incoming call it hands off to an external SIP client — **ZoIPer** or **Linphone**, selectable in Settings. It can also act as the device's default SMS manager, bridging GSM SMS and server-routed messages.

Note the source root does **not** match the repo name: code lives under `app/src/main/java/com/shaeed/fcmclient/` and `applicationId` is `com.shaeed.fcmclient` (minSdk 26, compileSdk/targetSdk 36).

## Git Workflow

Branch from **`dev`**, not `master`. Feature PRs squash-merge into `dev`; `master` is updated by periodic merge PRs from `dev` and therefore lags. Because merges are squashed, `git branch --merged dev` does not list landed feature branches — check `git log dev` or the files on `dev` instead.

## Build Commands

```powershell
# Build debug APK
./gradlew assembleDebug

# Build release APK
./gradlew assembleRelease

# Install debug build to connected device
./gradlew installDebug

# Run unit tests
./gradlew test

# Run instrumented tests (requires connected device/emulator)
./gradlew connectedAndroidTest

# Run a single test class
./gradlew test --tests "com.shaeed.fcmclient.viewmodel.CallViewModelTest"
```

## Architecture

The app uses a standard Android layered architecture with Jetpack Compose for UI.

### Presentation Layer
- `MainActivity.kt` — Thin host: creates the three notification channels, requests the SMS role + runtime permissions, and hosts `MainScreen`. Also declares `GlobalConfig`.
- `myui/MainScreen.kt` — **The NavHost and bottom nav live here, not in `MainActivity`.** Four tabs: Call History, Inbox, Server Logs, Settings; start destination is `inbox`. Additional routes: `inbox/newMessage`, `conversation/{contact}/{contactNormalized}`, `about`.
- `myui/SettingsScreen.kt` — Server IP, SIP credentials (user1/user2), and AppMode configuration
- `myui/CallHistoryScreen.kt` — Call log grouped by caller with count badge and detail bottom sheet; call buttons dial through `VoipAppHelper`
- `myui/ServerLogsScreen.kt` — Server-side SMS and call logs (two tabs), fetched over REST
- `myui/AboutScreen.kt` — App info
- `myui/IncomingCallActivity.kt` — Full-screen incoming call UI launched by FCM notification
- `myui/sms/InboxScreen.kt` — SMS conversation list (paged)
- `myui/sms/ConversationScreen.kt` / `ComposeMessageBar.kt` — Thread view and composer
- `myui/sms/ComposeSmsActivity.kt` / `NewMessageScreen.kt` — SMS composition

Legacy and not routed: `MainScreenOld` (in `MainScreen.kt`) and `myui/SmsHistoryScreen.kt`.

### ViewModel Layer
Four ViewModels — `CallViewModel`, `ContactViewModel`, `ConversationViewModel`, `InboxViewModel` — each paired with a hand-rolled `*Factory`. **There is no DI framework**; dependencies are passed through the factories.

**Convention:** a new ViewModel takes repository *interfaces* in its constructor (plain `ViewModel`, never `AndroidViewModel` or `AppDatabase` directly), ships with a matching `*Factory` that wires the Room/device implementations, and gets a fake in `src/test/` rather than a mocked Room.

### Data Layer
- `AppDatabase.kt` — Room database (version 5) with three entities: `CallLog`, `SmsLog`, `MessageEntity`
- Repository interfaces — `CallLogRepository`, `ContactRepository`, `MessageRepository`, implemented by `RoomCallLogRepository`, `DeviceContactRepository`, `RoomMessageRepository`. ViewModels depend on the interfaces so tests can supply fakes.
- `SmsRepository.kt` — Unified SMS business logic; reads/writes both system SMS database and Room DB
- `DatabaseOperations.kt` — DB maintenance helpers (e.g. pruning old rows)
- `SharedPreferences.kt` — `PrefKeys`, `PerfValues`, `AppMode` constants and get/save helpers over `app_prefs`

### Network Layer
- `RetrofitClient.kt` — Retrofit 3.0 HTTP client
- `ApiService.kt` — **Every method takes a `@Url` parameter**, so the full URL is built by the caller rather than from a fixed base URL. Endpoints: `registerDeviceOnServer`, `smsAlert`, `sendGsmSms`, `restartSip`, `getTokenFromServer`, `getSmsLogs`, `getCallLogs` (the last two back the Server Logs screen).
- `RESTData.kt` — Request/response data models

### Firebase & Notifications
- `MyFirebaseService.kt` — FCM message handler; routes payloads to call/SMS handlers, stores messages in Room DB, and resolves contact names
- `NotificationActionReceiver.kt` — Handles notification actions (dismiss call, mark SMS read, delete message)
- Channel IDs created in `MainActivity.kt`: `incoming_call_channel`, `sms_channel`, `default_channel_id`

### SMS Module
- `SmsReceiver.kt` / `MmsReceiver.kt` — Broadcast receivers for incoming SMS/MMS
- `SmsSender.kt` / `SmsSendService.kt` — Outgoing SMS
- `DefaultSmsHelper.kt` — Default SMS app detection and request
- `HeadlessSmsSendService.kt` — Required service for default SMS app

Most SMS-manager components (`ComposeSmsActivity`, `SmsReceiver`, `MmsReceiver`, `HeadlessSmsSendService`, `SmsSendService`) are **commented out in `AndroidManifest.xml`** while the build ships in NORMAL mode. Re-enable them together with `GlobalConfig.compileMode` if working on SMS-manager features.

### Utilities
- `ContactHelper.kt` — Phone number normalization (libphonenumber) and contact name lookup
- `VoipAppHelper.kt` — **The only place that launches an external SIP client.** Resolves the selected `VoipApp` and either opens it (incoming call) or dials a number into it.
- `PermissionsHelper.kt` — Runtime permission handling (mode-aware: SMS permissions only in SMS_MANAGER mode)
- `UtilFunctions.kt` — Shared formatting/helper functions

## Key Concepts

**AppMode** — An `object` of `String` constants (not an enum) in `SharedPreferences.kt`:
- `NORMAL` — Basic call/SMS notifications only
- `CLIENT` — Registers with SIPConnectServer, receives server-routed notifications
- `SERVER` — Acts as SMS gateway, forwards received GSM SMS to server
- `SMS_MANAGER` — Full default SMS app with conversation UI

There are **two separate dials**, and confusing them is the main footgun here:
- `GlobalConfig.compileMode` (`MainActivity.kt`) — a hardcoded build-time switch, currently `AppMode.NORMAL`. It gates the SMS role request, SMS permissions, `SmsRepository` storage choice, and Settings UI.
- `PrefKeys.APP_MODE` in SharedPreferences — the runtime mode the user picks in Settings. The CLIENT/SERVER radio group only renders when `compileMode == SMS_MANAGER` (`SettingsScreen.kt:262`).

**VoIP client selection** — `data/VoipApp.kt` is an enum of supported external SIP clients (`ZOIPER` → `com.zoiper.android.app`, `LINPHONE` → `org.linphone`). The user's choice persists under `PrefKeys.VOIP_APP` as the enum's `key` string, never its ordinal; an unset value falls back to `VoipApp.DEFAULT` (ZoIPer) so existing installs are unaffected.

Adding another client means: a new enum entry, a matching `<package>` entry in the manifest's `<queries>` block (without it, package visibility on API 30+ reports the app as not installed), and nothing else — both launch paths already go through `VoipAppHelper`. ZoIPer accepts `ACTION_DIAL` on a `tel:` URI; `VoipAppHelper.dial` also tries `ACTION_VIEW` and then falls back to opening the client without the number, since not every client registers a `tel:` handler.

**Dual SIP user support** — Settings hold credentials for `user1` and `user2` (`SIP_SERVER_USER`/`_PASS` and `SIP_SERVER_USER2`/`_PASS2`); both can be registered with the server simultaneously.

**Hybrid SMS storage** — Incoming messages are stored in both the system SMS database (when set as default SMS app) and the local Room DB (`MessageEntity`). `SmsRepository` abstracts which source to read from, keyed off `GlobalConfig.compileMode`.

**Version code** — Derived from `git rev-list --count HEAD` at build time; `versionName` is `1.0.$commitCount` (see `app/build.gradle.kts`).

## Database Migrations

Schema version is **5**, but only `MIGRATION_1_2` and `MIGRATION_2_3` are registered, and the builder sets `fallbackToDestructiveMigration(true)`. Upgrades from schema 3 or 4 therefore **wipe the database silently**. When bumping the version, add a `Migration` object in `AppDatabase.kt` and register it in `Room.databaseBuilder(…).addMigrations(…)` — do not rely on the destructive fallback.

## Testing

- `app/src/test/` — JUnit4 unit tests for DAOs (Robolectric + `room-testing`), ViewModels (MockK, Turbine, `kotlinx-coroutines-test`), network models, and utils. Repository fakes (`FakeCallLogRepository`, `FakeContactRepository`, `FakeMessageRepository`) live alongside them.
- `app/src/androidTest/` — Compose UI tests (`CallHistoryScreenTest`, `ConversationScreenTest`, `InboxScreenTest`, `NavigationTest`, `NewMessageScreenTest`, `SettingsScreenTest`) with their own copies of the fakes.

## Dependencies

All versions are managed via the version catalog at `gradle/libs.versions.toml` — change versions there, not in `build.gradle.kts`. Key libraries: Compose BOM + Material3, Navigation Compose, Firebase Messaging, Retrofit + Gson, Room (KSP for annotation processing), Paging 3, libphonenumber; MockK, Turbine, Robolectric and coroutines-test for tests.
