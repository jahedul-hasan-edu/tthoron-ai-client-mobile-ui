# Tthoron Android

Kotlin + Jetpack Compose app. Package `ai.tthoron.app` (debug: `ai.tthoron.app.debug`), Android 8.0+ (API 26).

> **Status:** the app runs on built-in fake data and doesn't call the backend. Google sign-in is simulated, Facebook sign-in isn't built, and phone sign-in accepts the code `123456`.

## 1. Prerequisites

**Setup and run**

- Android Studio with Android SDK 36
- JDK 17+ (bundled with Android Studio)
- An emulator, or a phone with USB debugging on

**Publish to Google Play**

- A Google Play Console developer account, with an app created for `ai.tthoron.app`
- An upload keystore, backed up outside this repo, and Play App Signing turned on
- A privacy policy URL and completed store listing and app content forms

**Google sign-in** (needed once real sign-in is built)

- A Google Cloud project with a configured OAuth consent screen
- An **Android** OAuth client for each package name and SHA-1 pair in the table below
- A **Web** OAuth client. Its ID goes in the app and in the backend's allowed client IDs

**Facebook sign-in** (needed once it is built)

- A Meta developer app with Facebook Login and the Android platform added
- Its App ID and Client Token. The App Secret stays on the backend
- Both package names, the main activity `ai.tthoron.app.MainActivity`, and the key hashes below
- A privacy policy URL, a data deletion URL, and the Meta app switched to Live

| Build | Package | Certificate to register |
|---|---|---|
| Debug | `ai.tthoron.app.debug` | Debug keystore on each developer's PC |
| Release, installed directly | `ai.tthoron.app` | Upload key |
| Release, installed from Play | `ai.tthoron.app` | **App signing key**, from Play Console's app signing page |

Google uses the SHA-1. Facebook uses the same SHA-1 encoded as Base64 (the "key hash"). Print the debug SHA-1 with:

```powershell
keytool -list -v -keystore "$env:USERPROFILE\.android\debug.keystore" -alias androiddebugkey -storepass android
```

Official guides: [Google](https://developer.android.com/identity/sign-in/credential-manager-siwg-implementation) · [Facebook](https://developers.facebook.com/documentation/facebook-login/android)

## 2. Setup and run

**Configure (optional).** The defaults work as they are. To change the API or web URL, copy the template, edit `.env`, and re-sync Gradle:

```powershell
Copy-Item .env.example .env
```

`APP_CONFIG` has a `debug` and a `release` section. For a local backend, use `10.0.2.2` on the emulator and your PC's LAN IP on a phone. These values ship inside the app, so never put secrets in `APP_CONFIG`.

**Android Studio:** open this folder, pick an emulator or phone, and run **app**.

**Command line:** start an emulator or plug in a phone, check that it is listed, then install:

```powershell
adb devices
```

```powershell
.\gradlew.bat :app:installDebug
```

```powershell
adb shell am start -n ai.tthoron.app.debug/ai.tthoron.app.MainActivity
```

If Gradle can't find Java, run `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"` first.

**Checks.** Run before finishing any change. This covers formatting, lint, unit tests and screenshots:

```powershell
.\gradlew.bat checkAll
```

| To | Run |
|---|---|
| Fix formatting | `.\gradlew.bat spotlessApply` |
| Record screenshots after an **intended** UI change | `.\gradlew.bat :app:recordRoborazziDebug` |

Baselines are in `app/src/test/screenshots`. When a screenshot check fails, before and after images are in `app/build/outputs/roborazzi`.

## 3. Publish

**Set up once**

1. Do the Play Console and Google Cloud steps in the [publishing plan](PUBLISHING_PLAN.md#1-play-console-and-google-cloud-manual-once).
2. Fill in `SIGNING_CONFIG` in `.env` (keystore and Play service account). It is secret, so never commit it.
3. Build the first bundle and upload it by hand in Play Console. Google requires this for a new app:

```powershell
.\gradlew.bat :app:bundleRelease
```

The bundle is saved to `app/build/outputs/bundle/release/app-release.aab`.

**Every release**

Raise `versionName` in [app/build.gradle.kts](app/build.gradle.kts) and update the [release notes](app/src/main/play/release-notes/en-US/default.txt). Upload to internal testing (`versionCode` is picked for you):

```powershell
.\gradlew.bat :app:publishToPlay "-Ptarget=internal"
```

After testing, promote that same build to production. By default it goes to 10% of users:

```powershell
.\gradlew.bat :app:publishToPlay "-Ptarget=production"
```

Tracks and rollout come from `PLAY_CONFIG` in `.env`. To widen or finish a rollout, see [day-to-day release](PUBLISHING_PLAN.md#day-to-day-release). Add `--dry-run` to list the tasks without publishing.

> Release builds still contain the fake data and sign-in, so don't publish to production yet.

Architecture and module specs: [SPEC.md](SPEC.md) · [Development standards](ANDROID_STANDARDS.md) · [UI and UX plan](UI_UX_PLAN.md)
