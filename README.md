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

The workflow builds `app/build/outputs/apk/debug/app-debug.apk` and uploads it as an Actions artifact for 14 days. Every installable release uses the same package name (`com.omnex.audiosorter`) and the persistent signing key configured in repository Actions secrets. Increment `versionCode` in `app/build.gradle.kts` for every release.

### Set up permanent signing from an Android phone

Repository secrets cannot be created by this session's GitHub app authorization. You can set them in the GitHub mobile website; create the signing key locally in Termux so the private key is never committed or uploaded outside the encrypted Actions secret.

1. Install **Termux** and **Termux:API** from the same trusted source (F-Droid or the official Termux GitHub releases). Open Termux and run:

   ```sh
   pkg update
   pkg install openjdk-17 openssl termux-api
   ```

2. Download this repository's `scripts/create-android-signing-key-termux.sh` file on your phone, then run it in Termux. For example, after downloading it to `~/storage/downloads`:

   ```sh
   termux-setup-storage
   bash ~/storage/downloads/create-android-signing-key-termux.sh
   ```

   The script creates a password-protected RSA-3072 keystore under `~/.omnex-signing/`, restricts its local file permissions, and refuses to overwrite an existing key. Back up `omnex-upload.p12` securely. Losing that file means future updates cannot use the same signing identity.

3. In a phone browser, open `https://github.com/medoj2008g-hue/OMNEX-Audio-Sorter/settings/secrets/actions`. Choose **New repository secret** and add these four secrets one at a time:

   | Secret name | Value |
   | --- | --- |
   | `OMNEX_KEYSTORE_BASE64` | Contents of `~/.omnex-signing/keystore-base64.txt` |
   | `OMNEX_KEYSTORE_PASSWORD` | Contents of `~/.omnex-signing/keystore-password.txt` |
   | `OMNEX_KEY_ALIAS` | `omnex-medo-sound-release` |
   | `OMNEX_KEY_PASSWORD` | Same value as `OMNEX_KEYSTORE_PASSWORD` |

   To copy a file's contents to the Android clipboard without printing it, run `termux-clipboard-set < ~/.omnex-signing/keystore-base64.txt` or `termux-clipboard-set < ~/.omnex-signing/keystore-password.txt`, then paste into the matching secret field. Install the separate Termux:API Android app when prompted. Clear the clipboard after entering each value. Never paste passwords or keystore contents into chat, issues, commits, or workflow logs.

4. If the settings page says you lack permission, the GitHub account must have **Admin** access to the repository to create repository Actions secrets. A GitHub App installation's permissions are separate from your own account access; this coding session's app currently receives HTTP 403 for secret writes. Use the repository owner's account to add the secrets, or start a session whose authorized GitHub App installation has access to this repository's Actions secrets.
5. After all four secrets appear by name on the Actions secrets page, open the repository's **Actions → Build debug APK** workflow and choose **Run workflow** on `main`. Once the run succeeds, download `omnex-audio-sorter-update-apk` under **Artifacts**.
6. Uninstall the earlier APK once if Android reports a signing-certificate mismatch. This only removes the app itself and its private app settings; OMNEX does not delete external audio recordings. Install the downloaded APK. For every later release, keep the same keystore and secrets and increase `versionCode`.

## Build locally

Use JDK 17 and Android SDK Platform 35:

```bash
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
