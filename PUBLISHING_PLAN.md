# Google Play publishing plan

**Status:** proposed, nothing here is built yet.

**Goal:** publish to internal testing or production with one command, with the behaviour set in configuration.

```powershell
.\gradlew.bat :app:publishToPlay "-Ptarget=internal"
```

```powershell
.\gradlew.bat :app:publishToPlay "-Ptarget=production"
```

## How it works

| Target | What the command does |
|---|---|
| `internal` | Builds and signs the release bundle, then uploads it to the internal testing track |
| `production` | Promotes the build already on internal to production. It does not rebuild |

Production therefore gets the exact build that was tested. This also means both use the `release` section of `APP_CONFIG`, so internal testers use the production API.

The upload uses [Gradle Play Publisher](https://github.com/Triple-T/gradle-play-publisher) (GPP) **3.13.0**. Version 4 needs Android Gradle Plugin 9, and this project is on 8.13.

## Configuration

Two new variables in `.env`, next to `APP_CONFIG`. As with `APP_CONFIG`, an environment variable of the same name wins, so CI needs no file.

```dotenv
PLAY_CONFIG='{
  "internal":   { "action": "upload",  "track": "internal", "status": "completed" },
  "production": { "action": "promote", "from_track": "internal", "track": "production",
                  "status": "inProgress", "user_fraction": 0.1 }
}'

SIGNING_CONFIG='{
  "store_file": "C:/keys/tthoron-upload.jks",
  "store_password": "",
  "key_alias": "upload",
  "key_password": "",
  "play_credentials_file": "C:/keys/tthoron-play.json"
}'
```

- `PLAY_CONFIG` holds no secrets. `status` is `draft`, `inProgress` (staged rollout) or `completed`. `user_fraction` is only used with `inProgress`.
- `SIGNING_CONFIG` is secret. It must never reach `BuildConfig`, logs or git. The key files stay outside the repo.

## Steps

### 1. Play Console and Google Cloud (manual, once)

1. Create the app in Play Console with package `ai.tthoron.app`. **The package name can't be changed after the first upload**, and SPEC.md still calls it a placeholder, so confirm it first.
2. Create the upload keystore and back it up:
   ```powershell
   keytool -genkeypair -v -keystore C:\keys\tthoron-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
   ```
3. Upload the first signed bundle by hand. The Play API can't register a new app.
4. In Google Cloud, enable the Google Play Android Developer API, then create a service account and a JSON key.
5. Invite the service account in Play Console → **Users and permissions**, for this app only, with permission to release to testing tracks and to production.
6. Add internal testers and complete the store listing and app content forms.

### 2. Release signing

In `app/build.gradle.kts`:

- Move the `.env` reading into a small helper shared by all three variables.
- Add a `release` signing config built from `SIGNING_CONFIG` (resolves `TODO(APP-001)`).
- If `SIGNING_CONFIG` is missing, keep building unsigned so other developers aren't blocked.

**Done when** `:app:bundleRelease` makes a signed bundle, and still works without `SIGNING_CONFIG`.

### 3. Publishing task

- Add GPP to `gradle/libs.versions.toml` and apply it in `:app`.
- Read the `PLAY_CONFIG` section named by `-Ptarget` and pass its values to GPP.
- Register `publishToPlay`, which runs `publishReleaseBundle` for `upload` and `promoteReleaseArtifact` for `promote`.
- Stop with a clear error on an unknown target, invalid setting or missing credentials.
- Set the version code strategy to `AUTO`, so GPP picks the next free `versionCode`. `versionName` stays manual.
- Add release notes in `app/src/main/play/release-notes/en-US/default.txt` (500 characters at most).
- Add both variables to `.env.example`, with empty secrets.

**Done when** an internal upload with `"status": "draft"` appears in Play Console.

### 4. First releases

1. Publish to `internal` and install from the tester link. Check sign-in, because Play re-signs the app with a different key.
2. Publish to `production` with `"status": "completed"`. Staged rollout only works for updates, not for the first production release.
3. Update the README: remove the "planned" note and the manual steps.

### 5. CI (later)

Run the same commands from GitHub Actions: `internal` on a version tag, and `production` by manual trigger with an approval. Store the config as secrets. This matches the workflows in [build-logic/SPEC.md](build-logic/SPEC.md).

## Day-to-day release

1. Raise `versionName` and update the release notes.
2. Run the `internal` command and test.
3. Run the `production` command, which starts at 10% of users.
4. Watch crashes and ANRs, then widen the rollout:
   ```powershell
   .\gradlew.bat :app:promoteReleaseArtifact --update production --user-fraction 0.5
   ```
5. Finish the rollout:
   ```powershell
   .\gradlew.bat :app:promoteReleaseArtifact --update production --release-status completed
   ```

Don't rerun the `production` command to widen a rollout: it would promote whatever is on internal at that moment. To stop a bad release, halt the rollout in Play Console, then ship a fix with a higher version code.

## Before production

- [ ] Replace the fake data and fake sign-in. Release builds currently include them, including the `123456` code
- [ ] Register the Play **app signing key** with Google and Facebook sign-in ([README](README.md#1-prerequisites))
- [ ] Offer account deletion in the app and at a web URL (a Play rule for apps with accounts)
- [ ] If the Play account is a personal one created after 13 November 2023: run a closed test with 12+ testers for 14 days in a row, then apply for production access ([rule](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en))
- [x] Target API 36, [required since 31 August 2026](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en)

## Decisions needed

1. **Is `ai.tthoron.app` final?** It is permanent after the first upload.
2. **Should internal testers use the production API?** The plan assumes yes. A staging API would need a separate build, and that build could not be promoted to production.
3. **Is the Play account personal or an organization?** A new personal account adds at least two weeks before production.
