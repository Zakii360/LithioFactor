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
- Windows PowerShell helpers for signing-key creation and repository publishing

## Not implemented yet

This repository does not claim to contain the entire original concept. The live island overlay and notification/media aggregation are not implemented. The accessibility service does not inspect window text or node trees. A full Control Center, AppWidgetHost placement and persistence, icon-pack XML import, drag-and-drop home-layout persistence, and a user-facing update/install flow remain unfinished. The AGSL shader is a source asset only and is not wired to a rendering surface. The source has not been built or tested on a physical device in this environment.

## Build locally

Install JDK 17, Android SDK Platform 35, and Gradle 8.9. From the project root:

```powershell
gradle :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Publish this project to GitHub

The included script creates the repository under your GitHub account and pushes the current project. On Windows, install Git for Windows and [GitHub CLI](https://cli.github.com/), then authenticate once with `gh auth login`. From the project root, run:

```powershell
.\scripts\Publish-To-GitHub.ps1
```

It creates `Zakii360/LithioFactor` as a public repository by default. Use `-Visibility private` to create a private repository instead. The script refuses to replace an unrelated `origin`, never force-pushes, and does not overwrite an existing remote repository. If that repository already exists, the push must be a normal fast-forward.

## Signed GitHub releases

1. Run `scripts/New-AndroidSigningKey.ps1` on Windows with JDK 17 installed.
2. Add the four printed values as repository Actions secrets:
   - `ANDROID_KEYSTORE_BASE64`
   - `ANDROID_KEYSTORE_PASSWORD`
   - `ANDROID_KEY_ALIAS`
   - `ANDROID_KEY_PASSWORD`
3. Push a tag such as `v1.0.0`. The release workflow builds and attaches the signed APK.

Keep the keystore and passwords backed up securely. Every upgrade must use the same signing key or Android will reject the update. Never commit the keystore or passwords.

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
