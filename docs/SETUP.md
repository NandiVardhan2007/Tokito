# Developer Setup & Build Guide

## Prerequisites

- **Android**: JDK 17, Android SDK (Compile SDK 37, Target SDK 36, Min SDK 26), Gradle wrapper (`./gradlew` / `.\gradlew.bat`). Current app version is defined in `gradle.properties` (`tokito.versionName=1.4.0`, deriving `versionCode=10400`).

## Android Configuration

Create a `local.properties` file in the repository root (git-ignored). All fields are optional; blank values disable the corresponding external integration:

```properties
sdk.dir=C:\\Users\\<you>\\AppData\\Local\\Android\\Sdk


# Android Supabase Auth for com.teamtokito.tokito
SUPABASE_URL=
SUPABASE_PUBLISHABLE_KEY=
# OAuth web client ID for Google sign-in
GOOGLE_WEB_CLIENT_ID=

# Optional: Release signing keystore
RELEASE_STORE_FILE=
RELEASE_STORE_PASSWORD=
RELEASE_KEY_ALIAS=
RELEASE_KEY_PASSWORD=
```

## Building & Testing Android

```bash
# Run JVM unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug
```

On Windows PowerShell:

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

## Supabase setup (accounts and backups)

Supabase handles sign-in and stores encrypted backups. There is no separate server to deploy.

1. In the SQL editor, run `docs/supabase-storage.sql`. It creates the private `backups` bucket and the policies that let each user reach only their own folder.
2. Under Authentication → URL Configuration, add `com.teamtokito.tokito://auth` to the redirect URLs. Password-reset and verification emails open the app through it.
3. Under Authentication → Providers, enable Email and Google. For Google, add the web client ID in the dashboard and in `GOOGLE_WEB_CLIENT_ID`.
4. Put `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY` in `local.properties` or in a `.env` file in the repository root (both git-ignored; `local.properties` wins), then rebuild.

After signing in on a new phone, the app offers to restore the account's backup; the user enters their backup password. Setting or restoring a backup turns on daily automatic backups over Wi-Fi. A phone never overwrites a backup made by another phone: the user restores it or deletes it first.

## Account and backup verification

Register the debug and release signing fingerprints separately in the Google Cloud project. Use the web OAuth client ID for the Android credential exchange. The Supabase publishable key is packaged with the APK by design; never put a service-role key in the app.

Without the two Supabase properties, the app offers local use. Older installations retain their local data and onboarding progress. The legacy completion marker permits local entry only. Existing local credentials do not create a cloud identity. Open Backup to register or sign in, then follow the email verification link. Reset links open the app and let the user choose a new password there.

The local profile is shared on a device. Signing out stops scheduled backups and keeps local data. Changing accounts or upgrading from an unbound backup key requires setting a backup password again before upload. Keep the original backup password for restoring an existing backup.

For release QA, use a separate test account and Supabase project. Verify registration, verification link, sign-in, cancellation, recovery, sign-out, token expiration and encrypted backup round trips. Check a second account cannot read the first account's backup.

Run the unit suite with `gradlew testDebugUnitTest`, then install both debug APKs on a dedicated emulator and run `adb -s SERIAL shell am instrument -w com.teamtokito.tokito.test/androidx.test.runner.AndroidJUnitRunner`. Run `benchmark/measure.ps1 -Serial SERIAL` on a dedicated device after onboarding with seeded commitments. It reports Android launch timings, frame data and memory. The home/resume cycle measures a retained activity, not a full warm recreation.

## Gmail sign-in (one-time, by the app owner)

Users tap "Connect Gmail" and sign in with their own account. They never enter a client ID. You register the app once and put the ID in `local.properties`:

```properties
GOOGLE_OAUTH_CLIENT_ID=xxxx.apps.googleusercontent.com
```

**Google Cloud Console**
1. Enable the Gmail API. Under Google Auth Platform, set the app name and support email, and add the scope `https://www.googleapis.com/auth/gmail.modify`.
2. Create an OAuth client of type **Android**: package `com.teamtokito.tokito` plus the SHA-1 of each signing key you install with (debug and release). Turn on **Enable custom URI scheme** for the client. The redirect is `com.teamtokito.tokito:/oauth2redirect`.
3. While the consent screen is in *Testing*, only listed test users can sign in (100 at most). To open it to everyone, publish the app and pass Google's verification for the restricted Gmail scope, which includes a security assessment. Plan for that before launch.


With a blank ID, the connect button is hidden. Tokito checks connected inboxes every 30 minutes in the background and raises a notification for new mail it judges to be phishing.

## The bundled language model

The APK contains no language model or voices. `models/Downloads.kt` lists what the app fetches after install, each file pinned to one version and checked against its SHA-256: Qwen 3.5 0.8B (Apache-2.0), Supertonic 3 voices for English and Hindi (OpenRAIL-M), Piper's Telugu voices (trained on OpenSLR 66, CC BY-SA 4.0), and optionally Gemma 4 E2B (Apache-2.0). Until then the rule-based path and the phone's own voice are used.

- **Speech engine** (not in git): run `scripts/fetch-voices.sh` once before the first build. It needs curl and tar.
