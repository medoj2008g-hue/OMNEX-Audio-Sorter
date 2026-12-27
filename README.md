# OMNEX Audio Sorter

An Android 11+ audio library built with Kotlin and Jetpack Compose. Branded **OMNEX Medo sound**, with developer credit for **محمد عاطف**, it scans audio shared by Android's MediaStore and categorizes likely call recordings, voice recordings, WhatsApp audio and screen-recording audio. It also supports custom categories, search, sorting, multi-select, playback, sharing, and saving a user-selected copy of a recording.

## Privacy and permissions

- The app requests read access to audio when opened, and video access for screen-recording clips; it does not request broad file-system access, upload files, or use a server.
- Android 11–12 use `READ_EXTERNAL_STORAGE`; Android 13 and later use `READ_MEDIA_AUDIO`. Screen-recording videos additionally appear when `READ_MEDIA_VIDEO` is granted.
- Deleting first requires confirmation in the app and then uses Android's own system deletion approval dialog. A declined system request leaves the files intact.
- Category names and custom assignments stay in the app's local preferences.

Categories are inferred from available file names and MediaStore paths, which vary by phone maker and recording app. Use a custom category and assign selected tracks when automatic grouping does not match your device.

## Download and install the debug APK

1. Open the repository on GitHub and select **Actions**.
2. Open the latest successful **Build debug APK** workflow run.
3. Under **Artifacts**, download `omnex-audio-sorter-debug-apk` and unzip it.
4. On your phone, open `app-debug.apk`. If prompted, allow your browser or file manager to install unknown apps, then confirm **Install**.
5. Launch **OMNEX Audio Sorter** and grant audio access to scan.

The workflow builds `app/build/outputs/apk/debug/app-debug.apk` using Android's default debug signing key and uploads it as an Actions artifact for 14 days. The package name is `com.omnex.audiosorter`. Increment `versionCode` in `app/build.gradle.kts` for every release. This default debug signature is intended for installing the app directly, but a future build signed with a different key will require uninstalling this build first.

## Build locally

Use JDK 17 and Android SDK Platform 35:

```bash
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
