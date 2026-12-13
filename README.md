# LithioFactor

LithioFactor is a locally running Android launcher built with Kotlin and Jetpack Compose. It brings a calm, spacious home screen, horizontal pages, a searchable App Library and a configurable live activity pill to Android devices.

## Highlights

- Horizontal home-screen pages with the App Library at the far right.
- Installed app discovery with Android app icons and launch intents.
- Customizable 3, 4 or 5-column home grid, icon sizing, app labels, four-slot dock and persistent app placement.
- Native Android widget hosting with provider configuration and removal.
- Custom gradient wallpapers or a photo selected from the device.
- Light, dark and system themes with selectable accent colours.
- App Library search, category filters, app information and uninstall shortcuts.
- Floating live activity pill for notification metadata and active media sessions, with playback controls and notification handoff.
- Quick Control Center for brightness and commonly used Android settings panels.
- Optional appfilter.xml icon pack mappings.
- First-run checklist for the Home role, overlay, notifications and gesture navigation.
- GitHub Releases updater that downloads an APK and hands it to Android's package installer.
- No root access required. Notification and media metadata are processed locally.

## Requirements

- Android 12 or newer (minSdk 31).
- Android SDK Platform 36 and Build Tools 36.0.0.
- JDK 17.
- Android Gradle Plugin 8.13.2, Gradle 8.13 and Kotlin 2.4.21.

## Build

Open the project in a current Android Studio version or install the listed toolchain. From the project root:

```powershell
gradle :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Debug builds use a separate `.debug` application ID and can be installed alongside a release build.

## First launch

Set LithioFactor as the default Home app. The overlay and notification listener are optional. The floating island requires Display over other apps and Notification access. Android 13+ may require enabling **Allow restricted settings** from the app info overflow menu for sideloaded builds before enabling notification access.

The Home Indicator is displayed when gesture navigation is enabled on the device. LithioFactor does not silently change Android's system navigation mode.

## Platform boundaries

Android intentionally protects a number of system settings. The Control Center opens Android's own connectivity, Bluetooth, airplane mode, location, sound, display, Do Not Disturb and battery panels where direct changes are restricted. Brightness changes require the system's Modify system settings grant.

The floating island is a user-enabled special-use foreground service and needs overlay permission. It can show notification title/text metadata and active media-session metadata. Android does not expose every third-party app's private live-activity UI, so the pill cannot reproduce each app's proprietary live activity layout. Notification content and media metadata remain in memory on the device and are not uploaded.

The launcher requests broad app visibility because discovering installed launchable applications is central to its role. Distribution through Google Play may require a prominent disclosure and approval under the installed-app visibility policy. The live island's special-use foreground service and unknown-app installer handoff are also subject to store policy review.

## Releases

The debug CI workflow builds a debug APK and uploads it as a 14-day Actions artifact. The release workflow runs for tags using the format `vMAJOR.MINOR.PATCH`, builds a signed release APK, verifies its signature and attaches it to a GitHub Release.

Required repository Actions secrets:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

The same keystore must sign every upgrade of the installed release application. Back it up securely and never commit it.

## License

Apache-2.0. See [LICENSE](LICENSE).
