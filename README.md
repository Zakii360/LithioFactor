# LithioFactor

LithioFactor is an independent Android home-screen launcher built with Kotlin and Jetpack Compose. It draws on familiar iOS home-screen patterns while using Android APIs, widgets and system settings.

## Requirements

- Android 12 or newer (minSdk 31)
- Android SDK 35 (compileSdk 35, targetSdk 35)
- JDK 17
- No root access

## Launcher features

- Horizontal home-screen paging with the searchable App Library as the final page
- Installed-app discovery, Android app icons and launch intents
- A visible app-drawer launcher entry plus the Android default Home-role entry
- LithioFactor adaptive launcher icon, supplied-color wordmark and branded Android 12+ splash screen
- Basic automatic App Library grouping by app name and package
- Persistent Home visibility, app order and a four-slot dock
- Long-press and drag app icons to reorder them; app options also allow Home/Dock pinning
- Gesture-navigation detection and a custom in-window Home indicator when gesture navigation is enabled
- Android's default Home-role request in the first-run setup checklist
- First-run guidance for Home selection, overlays, notification access, gesture navigation and Android 13+ sideloaded-app restricted settings

## Widgets and appearance

- Native Android `AppWidgetHost` picker, provider configuration and persisted widget IDs
- Remove widgets from the home screen
- Import an installed icon pack's `appfilter.xml` mappings by selecting the XML and entering its package name
- The adaptive app icon and horizontal wordmark are built from the supplied LithioFactor logo. No Apple logo, Apple font file or Apple artwork is bundled. Typography and emoji use Android platform resources.

## Control Center

- Brightness slider after the user grants Modify system settings
- Flashlight tile with camera permission requested only when needed
- Native Android panels/settings for Internet, Bluetooth, airplane mode, location, display, sound, Do Not Disturb and battery saver

Android restricts direct changes to several system controls. Those tiles open Android's own panels or settings instead of bypassing system protections.

## Dynamic Island

- Optional floating overlay pill, enabled by the user after granting Display over other apps
- Expands to show notification title/text metadata
- Active media-session title, artist and playback state
- Play/pause, previous and next controls when the active media session supports them
- Android notification-listener access is separately required for notification and media metadata

The island displays notification and media-session metadata. Android does not expose a universal API for rendering every third-party app's private live-activity interface, so this is not a pixel-perfect copy of each app's live activity UI. Notification content is handled locally and is not sent to a server or written to persistent storage.

## Updates and releases

The in-app updater checks the public GitHub Releases endpoint, downloads the latest APK asset, and hands installation to Android's package installer. The user must allow LithioFactor to install unknown apps. A published GitHub Release must contain an APK for the updater to find one. The release workflow derives the Android version name and monotonically increasing version code from the `vMAJOR.MINOR.PATCH` tag.

The release workflow runs when a version tag such as `v0.1.0` is pushed. The debug CI workflow also uploads a `LithioFactor-debug` APK artifact for 14 days after a successful build. The release workflow uses these repository Actions secrets:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

The workflow decodes the keystore into the temporary runner, builds the signed release APK and attaches it to the GitHub Release. The exact same keystore is required for every future update. Keep it and its passwords backed up securely and never commit them.

## Build locally

Install JDK 17, Android SDK Platform 35 and Gradle 8.9. From the project root:

```powershell
gradle :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Android service and permissions

The floating island uses an Android special-use foreground service to remain visible while another app is in the foreground. This service needs the user's overlay permission and a persistent foreground-service notification. Android requires a service-level declaration for the special-use case, and store distribution may require a policy review of that use case. See the [Android foreground-service type guidance](https://developer.android.com/develop/background-work/services/fgs/service-types).

The launcher does not silently change protected system settings. Brightness writes require the Modify system settings grant. The flashlight requests camera permission only when used. The updater uses Android's package installer and does not silently install APKs.

## License

Apache-2.0. See `LICENSE`.
