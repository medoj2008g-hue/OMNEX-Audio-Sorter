# OMNEX Audio Sorter

An Android 11+ audio library built with Kotlin and Jetpack Compose. It scans audio shared by Android's MediaStore and categorizes likely call recordings, voice recordings, WhatsApp audio and screen-recording audio. It also supports custom categories, search, sorting, multi-select and playback.

## Privacy and permissions

- The app requests read access to audio when opened, and video access for screen-recording clips; it does not request broad file-system access, upload files, or use a server.
- Android 11–12 use `READ_EXTERNAL_STORAGE`; Android 13 and later use `READ_MEDIA_AUDIO`. Screen-recording videos additionally appear when `READ_MEDIA_VIDEO` is granted.
- Deleting first requires confirmation in the app and then uses Android's own system deletion approval dialog. A declined system request leaves the files intact.
- Category names and custom assignments stay in the app's local preferences.

Categories are inferred from available file names and MediaStore paths, which vary by phone maker and recording app. Use a custom category and assign selected tracks when automatic grouping does not match your device.

## Download and install the debug APK

1. Open the repository on GitHub and select **Actions**.
2. Open the latest successful **Build debug APK** workflow run.
3. Under **Artifacts**, download `omnex-audio-sorter-update-apk` and unzip it.
4. On your phone, open `app-debug.apk`. If prompted, allow your browser or file manager to install unknown apps, then confirm **Install**.
5. Launch **OMNEX Audio Sorter** and grant audio access to scan.

The workflow builds `app/build/outputs/apk/debug/app-debug.apk` and uploads it as an Actions artifact for 14 days. Before a main-branch push or manual workflow run can produce the update artifact, configure these repository Actions secrets under **Settings → Secrets and variables → Actions**: `OMNEX_KEYSTORE_BASE64` (base64-encoded keystore), `OMNEX_KEYSTORE_PASSWORD`, `OMNEX_KEY_ALIAS`, and `OMNEX_KEY_PASSWORD`. Use the same key for future updates so Android accepts them in place. Never commit or share the keystore or passwords. The first published APK used GitHub's temporary debug key, whose private key cannot be recovered from the APK; uninstall that first build before installing this persistent-key-signed APK. Keep the new key backed up securely for subsequent updates.

## Build locally

Use JDK 17 and Android SDK Platform 35:

```bash
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
