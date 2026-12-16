# Awkward-Free

A native Android app for making informal payment reminders a little less awkward. Built with Kotlin and Jetpack Compose for friends and roommates.

## Features

- Dashboard, all dues, add/edit due, due details, settled tabs and payment settings.
- Instagram-inspired bottom navigation and the violet/indigo V2 design.
- Friendly, playful and direct messages that can be edited before opening WhatsApp.
- Optional WhatsApp number and UPI ID; reminders contain a UPI payment URI and the ID as a fallback.
- Manual settlement and reopen actions, delete confirmation, recent WhatsApp-open activity and a suggested three-day follow-up. Opening WhatsApp does not confirm that a message was sent.
- Record partial payments; outstanding balances and UPI links use the remaining amount.
- Optional daily on-device due-date reminders, sent only to you.
- Monthly repeating source tabs generate each due occurrence when the app opens or resumes; the daily reminder checks missed occurrences. Edit the source tab to stop future repeats. Removing the source stops future generation and keeps existing occurrences.
- A launcher shortcut opens the add-due form.
- Versioned local JSON backup export (version 4; imports versions 1–4) and confirmed restore via the Android file picker.
- On-device storage; existing entries from the original version are preserved.

The app does not send messages automatically, confirm WhatsApp delivery, process payments, or verify a UPI transfer. Confirm payment before marking a tab settled. UPI link handling depends on the recipient's messaging and payment apps. Data is local to the device and is removed if app data is cleared or the app is uninstalled.

## Build

Open in Android Studio with Android SDK 36 and JDK 17, then sync and run the `app` configuration on Android 8.0 or newer. The repository includes the Gradle wrapper and uses Gradle 8.11.1, matching GitHub Actions. From a terminal, use `./gradlew :app:testDebugUnitTest :app:assembleDebug` on macOS/Linux or `gradlew.bat :app:testDebugUnitTest :app:assembleDebug` on Windows.

Plus Jakarta Sans, the typeface used in the Figma design, is bundled under the SIL Open Font License; see `licenses/PlusJakartaSans-OFL.txt`.

## Closed testing

The release build uses R8 and resource shrinking. Run `gradlew.bat :app:bundleRelease :app:lintRelease :app:testReleaseUnitTest` with JDK 17 on Windows. On Linux use `bash ./gradlew` with the same tasks.

Without signing variables the release bundle is unsigned. To sign locally, set AF_UPLOAD_STORE to the absolute keystore path and AF_UPLOAD_PASSWORD to the store password through a private environment. AF_UPLOAD_ALIAS defaults to upload. Set AF_KEY_PASSWORD only for a separate key password. Keep these values out of source control and build logs.

Check the certificate and version code against Play Console before uploading. Run `jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab` and keep the matching mapping file from `app/build/outputs/mapping/release`. The automated Android 16 installation uses a temporary emulator key that must never be used for Play uploads.

See the [privacy policy](PRIVACY.md). Confirm the live privacy URL, the developer contact address, Data safety and financial declarations, and complete a phone test of notification delivery, WhatsApp, UPI handoff and restore before expanding distribution.

## Code structure

The Kotlin source is organized under `app/src/main/java/com/punith/awkwardfree/`:

- `ui/screens/` — Home, dues, add/edit, details, nudge, settled and settings screens.
- `ui/components/` — reusable UI elements, such as due cards and buttons.
- `ui/theme/` — colours and typography.
- `navigation/` — screen routing, app state and bottom navigation.
- `model/` — the `Due` data class.
- `data/` — Room storage, preferences and local backup handling.
- `util/` — formatting, reminder messages and UPI links.

`MainActivity.kt` sets up the app theme and launches the Compose UI. A ViewModel manages the ledger and screen state.

## Reminders and backups

Enable due-date reminders in Settings. Choose a daily time between 08:00 and 21:00, a lead time of 0–7 days, and whether to receive payment-to-make and payment-to-collect reminders. Overdue dues remain eligible until settled. Android may delay delivery; no WhatsApp messages are sent automatically. Android 13+ requires notification permission.

Settings can export a JSON backup or restore one after confirmation. Restore replaces the current dues, name and UPI ID; it does not change your reminder setting. Backup files include personal and financial details, so store them privately.

## Account-free local storage

No Google or Firebase login is required. On an upgrade with previous account-specific records on the device, choose the existing local data source to continue using. Other sources are not merged or deleted. Keep a JSON backup for device transfers. No Firebase setup is necessary to build the app.
