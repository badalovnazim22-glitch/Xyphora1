# Xyphora

Android music player (Java, Android SDK 35, minimum Android 8.0).

## Current implementation
- Local MediaStore music library and search
- Playback, queue, next/previous, seek, shuffle and repeat
- Background playback and notification controls
- Favorites and locally saved playlists
- Bass boost and five-band equalizer (subject to device audio effects support)
- Dark, warm brown interface with rounded translucent-style panels and artwork

Online streaming is planned for a later version. No streaming catalog or external music service is connected.

## Build
Install JDK 17, Android SDK 35 and Gradle 8.9. Run `gradle :app:assembleDebug`.
GitHub Actions also defines an Android debug APK build. Check the Actions tab for build status and artifacts. The project has not yet been verified on a physical device.
