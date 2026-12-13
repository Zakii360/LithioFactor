# LithioFactor

LithioFactor is an independent Android home-screen launcher built with Kotlin and Jetpack Compose. It is an early, installable foundation, not yet a feature-complete launcher.

## Project targets

- Android 12 and newer (`minSdk 31`)
- Android 15 SDK (`compileSdk 35`, `targetSdk 35`)
- Kotlin 2.0.21, Jetpack Compose, Android Gradle Plugin 8.7.3
- No root access required

## Implemented foundation

- Horizontal home paging with the App Library as the final page
- Installed-app discovery, real Android app icons, launching, search and basic category grouping
- Home dock and page indicator
- Android Home role request
- Gesture-navigation state detection and a first-run setup checklist
- Settings entry points for notification and accessibility access
- Notification-listener and metadata-only accessibility-service scaffolding
- GitHub latest-release APK lookup foundation
- GitHub Actions workflows for debug CI and signed APK releases
- Windows PowerShell helper for creating the Android signing key

## Not implemented yet

This repository does not claim to contain the entire original concept. The live island overlay and notification/media aggregation are not implemented. The accessibility service does not inspect window text or node trees. A full Control Center, AppWidgetHost placement and persistence, icon-pack XML import, drag-and-drop home-layout persistence, and a user-facing update/install flow remain unfinished. The release lookup class is not connected to an in-app update screen. The source has not yet completed a successful GitHub Actions build or been tested on a physical device.

## Build locally

Install JDK 17, Android SDK Platform 35, and Gradle 8.9. From the project root:

```powershell
gradle :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Signed GitHub releases

The release workflow is triggered by pushing a version tag such as `v1.0.0`, or by manually running **Build and publish release** from the Actions tab.

The repository Actions secrets must be named exactly:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

The workflow decodes the keystore into the temporary GitHub Actions runner, builds a signed release APK, and attaches it to the GitHub Release. The APK is produced at `app/build/outputs/apk/release/app-release.apk`.

Keep the original keystore and passwords backed up securely. Every update must use the same signing key or Android will reject it as an update. Never commit the keystore or passwords. Do not generate a replacement signing key for an existing installation.

The latest-release lookup is configured for `Zakii360/LithioFactor`. GitHub Releases must contain an APK asset for the current parser to find one. The lookup is not connected to an in-app update screen yet.

## Android setup notes

Select LithioFactor under Android's Default apps → Home app. Third-party launchers cannot switch the device's navigation mode themselves. Gesture navigation is read from Android Settings; the launcher can only guide users to the relevant settings. The home indicator shown by this app is drawn inside its own window.

On Android 13 and newer, Android may block notification-listener or accessibility access for an app installed from an APK. In that case, open App info → ⋮ → Allow restricted settings, then enable the relevant service in Android Settings. Wording differs across device manufacturers.

## Design and third-party assets

The interface uses Android platform APIs and broad platform conventions. No Apple logos, Apple-owned UI resources, or Apple font files are bundled. Android system fonts and emoji are used.

## License

Apache-2.0. See `LICENSE`.

## Reference material

- [Android Jetpack Compose](https://developer.android.com/compose)
- [Android 15 behavior changes](https://developer.android.com/about/versions/15/behavior-changes-15)
- [Vitreo Launcher](https://github.com/sPROFFEs/vitreo-launcher)
- [Launcher iOS for Android](https://github.com/adnan120hz/launcher-ios-for-android)
- [Dynamic Island for Android](https://github.com/ajitpal/dynamic-island-android)
- [Folio Launcher](https://github.com/McCal-Codes/folio)
- [Don't Kill My App](https://dontkillmyapp.com/)
