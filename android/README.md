# Checklist – Android app

The native Android client of the checklist server. So far this is only the project structure with a placeholder
screen; the next steps are phases 3 and 4 in `../doc/android-app-plan.md`.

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

`BuildConfig.DEFAULT_SERVER_URL` is meant to prefill the server address. In debug builds it is the local dev server
(`./gradlew quarkusDev` in the repo root), which the emulator reaches at `http://10.0.2.2:4715/`. On a real device
run `adb reverse tcp:4715 tcp:4715` and build with `-PdevServerUrl=http://localhost:4715/`. Plain HTTP only works
for these local hosts in debug builds; the release build talks HTTPS only.

## Planned structure

`com.tfassbender.checklist`, the same layers as in `../../todo_editor_quarkus/android`:

- `domain/` – plain Kotlin without Android classes, unit-tested
- `data/` – `remote/` (the REST API with OkHttp and kotlinx.serialization), the stored session and the token encryption
- `ui/` – session handling, `setup/` (server address, login), `main/` (overview, list), `theme/`
- `AppContainer` – manual dependency injection

## Texts

English is in `res/values/strings.xml`, German in `res/values-de/strings.xml`; `lintDebug` reports missing
translations. The app follows the language of the device, Android 13+ also has a language setting per app.
Server errors are translated by their `code` (`ErrorCode` in the backend), as in the web app.

## Release

1. Signing: `signing/` (gitignored) contains the keystore and `keystore.properties` with `storeFile`,
   `storePassword`, `keyAlias` and `keyPassword`. Every update must be signed with the same key. Without `signing/`
   the release build is unsigned.
2. Raise `version` in `../gradle.properties` (server and app share it, versionCode is derived from it), then
   `./gradlew assembleRelease`.
