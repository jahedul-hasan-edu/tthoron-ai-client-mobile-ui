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

**Tests:**

```powershell
.\gradlew.bat testDebugUnitTest
```

## 3. Publish

**Today (manual).** Release signing isn't set up in Gradle yet.

1. Raise `versionCode` (and `versionName`) in [app/build.gradle.kts](app/build.gradle.kts).
2. In Android Studio, choose **Build → Generate Signed App Bundle** and pick the `release` variant.
3. Upload the `.aab` in Play Console to **Internal testing**, then promote it to **Production**.

**Planned (one command).** These commands **don't work yet**. The [publishing plan](PUBLISHING_PLAN.md) adds them, with the track and rollout read from `.env`:

| Target | Command |
|---|---|
| Internal testing | `.\gradlew.bat :app:publishToPlay "-Ptarget=internal"` |
| Production | `.\gradlew.bat :app:publishToPlay "-Ptarget=production"` |

Architecture and module specs: [SPEC.md](SPEC.md)
