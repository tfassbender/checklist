# Checklist – Android app

The native Android client of the checklist server, with the same features as the web app.

This is a **separate Gradle build** (not part of the server's build): open `android/` in Android Studio. Kotlin,
Compose + Material 3, minSdk 31, targetSdk 36. English and German. Online only.

## Commands

Run from `android/` (with Android Studio's JDK, e.g. `JAVA_HOME="C:/Program Files/Android/Android Studio/jbr"`):

```sh
./gradlew installDebug           # debug app (….checklist.debug, "Checklist (Debug)") on the emulator / device
./gradlew testDebugUnitTest      # unit tests
./gradlew lintDebug
./gradlew assembleRelease        # app/build/outputs/apk/release/
```

`BuildConfig.DEFAULT_SERVER_URL` prefills the server address. In debug builds it is the local dev server
(`./gradlew quarkusDev` in the repo root), which the emulator reaches at `http://10.0.2.2:4715/`. On a real device
run `adb reverse tcp:4715 tcp:4715` and build with `-PdevServerUrl=http://localhost:4715/`. Plain HTTP only works
for these local hosts in debug builds; the release build talks HTTPS only.

## Structure

`com.tfassbender.checklist`, the same layers as in `../../todo_organizer_2/android`:

- `domain/` – plain Kotlin without Android classes: the lists, the overview's counts and search, the age of a token
- `data/` – `remote/` (the REST API with OkHttp and kotlinx.serialization), the stored login and the token encryption
- `ui/` – `SessionViewModel` (server address → login → lists), `setup/` (server address, login), `main/` (overview,
  list), `theme/`
- `AppContainer` – manual dependency injection

## How it works

- **Login:** the app asks for a long-lived token (365 days) and stores it encrypted with a key of the Android Keystore.
  On start and resume it is renewed if it is older than a day. A saved login goes straight to the lists; only a 401 or
  logging out leads back to the login. Every login is a new `Session`, so late answers to an earlier one are ignored.
- **Requests** for lists and items run one after the other (`Session.requests`), so quick taps arrive in order and
  reloaded data never lacks a change made before.
- **Changes that show at once** (checking, moving and deleting items) are applied on top of the server's list until it
  has answered (`ListViewModel.showAtOnce`). If one fails, only that one disappears. Other changes wait for the answer.
- **Reloading:** on resume, when returning to the overview and with pull-to-refresh.

## Texts

English is in `res/values/strings.xml`, German in `res/values-de/strings.xml`; `lintDebug` reports missing
translations. The app follows the language of the device; on Android 13+ it can be changed in the app's settings (or the system's
language setting per app, it is the same). Theme and language are applied by Android itself, see `AppSettings`.
Server errors are translated by their `code` (`ErrorCode` in the backend), as in the web app: a new code needs a text
`error_<code>` in both files and an entry in `ErrorTexts.kt` (tests in the backend and the app check this).

## Release

1. Signing: `signing/` (gitignored) contains the keystore and `keystore.properties` with `storeFile`,
   `storePassword`, `keyAlias` and `keyPassword`. Every update must be signed with the same key. Without `signing/`
   the release build is unsigned.
2. Raise `version` in `../gradle.properties` (server and app share it, versionCode is derived from it), then
   `./gradlew assembleRelease`.
