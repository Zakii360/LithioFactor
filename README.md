# LithioFactor

LithioFactor is an independent Android home-screen launcher built with Kotlin and Jetpack Compose. It aims for an iOS-inspired home-screen experience while using Android APIs and system settings.

## Requirements

- Android 12 or newer (minSdk 31)
- Android SDK 35 (compileSdk 35, targetSdk 35)
- JDK 17
- No root access

## Current implementation

- Horizontal home pages with a final, searchable App Library
- Installed-app discovery, launch intents and app icons
- Automatic App Library grouping by broad app category
- Persistent home visibility, app ordering and a four-item dock
- Long-press app menus to add/remove Home and Dock entries or move an app earlier
- Native Android AppWidgetHost picker and persisted widget IDs
- Import of installed icon-pack `appfilter.xml` mappings
- A Control Center with brightness control (after the Android write-settings grant), flashlight, and native Android panels for connectivity, Bluetooth, airplane mode, location, sound, Do Not Disturb, display and battery saver
- Optional floating Dynamic Island overlay using Android's overlay permission
- Notification-listener bridge for notification title and text metadata
- GitHub Releases lookup and APK download/install handoff
- First-run setup guidance, including Android 13+ restricted-settings instructions
- CI debug builds and signed GitHub releases

## Build

Install JDK 17, Android SDK Platform 35 and Gradle 8.9. From the project root:

```powershell
gradle :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Signed releases

The release workflow runs when a version tag such as `v0.1.0` is pushed. Add these repository Actions secrets:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

The workflow decodes the keystore to the temporary GitHub Actions runner, builds the signed release APK, and attaches it to the GitHub Release. The exact same keystore must be used for every future update. Keep it and its passwords securely backed up and never commit them.

## Android permissions and limitations

The launcher does not silently change protected system settings. Connectivity, Bluetooth, airplane mode, location, sound, Do Not Disturb and battery saver tiles open Android's own Settings panels. Brightness writes require the user to grant Modify system settings. The flashlight asks for camera permission only when used.

The floating island requires the user to grant Display over other apps and enable Notification access. Android's special-use foreground-service declaration is described in the service manifest because the overlay needs to remain visible while another app is in the foreground. Android/Google Play may assess this declared use case under foreground-service policy. <https://developer.android.com/develop/background-work/services/fgs/service-types>

Notification text is forwarded locally to the overlay and is not sent to a server or written to persistent storage. Android does not provide a universal API to render every third-party app's private live activity UI. Current notification cards display notification metadata, not a pixel-perfect replica of third-party app activities.

The AppWidgetHost uses widgets installed on the device. Individual widgets may have their own configuration flow or provider-specific limitations. Icon packs must be installed and the user must select that pack's `appfilter.xml`; enter the corresponding package name when prompted.

The update screen checks the public GitHub Releases endpoint, downloads an APK, then hands installation to Android's package installer. The user must allow LithioFactor to install unknown apps. The project must publish a signed APK asset for the updater to find it.

## Visual identity

The app icon is intentionally left as a placeholder until the LithioFactor logo is provided. No Apple logo, Apple-owned font file or Apple artwork is bundled. Typography and emoji use Android platform resources.

## License

Apache-2.0. See `LICENSE`.
