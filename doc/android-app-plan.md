# Android app for Checklist

Reference project: `../todo_organizer_2` (the TODO organizer), which got its Android app the same way.

**Approach:** a native Kotlin + Compose app in `android/`, as a separate Gradle build using the existing REST API. Online only, English and German. The backend gets long-lived app logins, error codes and some hardening.

## Phase 1: Backend (done)
- **Long-lived app login:** the app asks for a long-lived token at login/register (new optional request field) and gets a JWT valid for 365 days. The web app's token goes from 24 hours to 30 days (`jwt.expiration.hours=720`).
- **Revoking logins:** tokens this long need an off switch, e.g. for a lost phone. Store a `tokenVersion` per user and in every token, reject tokens with an older version on every request, and add `POST /api/auth/logout-all`.
- **Automatic renewal:** new `POST /api/auth/refresh` swaps a valid token for a fresh one with the same lifetime (30 or 365 days). Expired or revoked tokens are rejected, so "log out on all devices" still works.
- **Signing key:** it is committed to git, so anyone with repo access can forge logins. Use a new key from external config; everyone logs in again once.
- **Error codes:** add a `code` (e.g. `LIST_NAME_EXISTS`) to `ErrorResponse`, so both clients can translate errors. It also replaces the current status detection via `getMessage().contains("not found")`.
- **Lost updates:** `ListService` loads, changes and saves the whole list without a lock, so quick taps can overwrite each other. Add a lock per user.
- **Atomic writes:** port `AtomicFiles` (temp file + move) from the reference.
- **Public server:** rate limits for login/register and a config switch to close registration.
- **List IDs:** accept only UUIDs, because the ID goes straight into a file path.
- **New `GET /api/version`** (public), so the app can check the server address. Server and app share the version in `gradle.properties`.
- **Tests:** token lifetimes, renewal and revocation, error codes, parallel item updates, rate limits, invalid IDs.

## Phase 2: Web frontend (i18n and login) (done)
- **Token renewal:** on start and when the tab becomes visible, renew the token if it is older than a day. A network error keeps the current token; a 401 shows the login.
- Use `react-i18next` with `en.json` and `de.json`; move all visible texts there, including plurals and dialogs.
- Follow the browser language, fall back to English; a switch in the account menu (header) and on the login page saves the choice in `localStorage`.
- Translate server errors by `code`. Add "Log out on all devices" to the account menu.

## Phase 3: App foundation (done)
- The project structure in `android/` (Gradle setup, release signing, HTTPS-only release config, icon, `strings.xml` in both languages) with a placeholder screen.
- Copy from the reference: `TokenCipher` (token encrypted via the Android Keystore), `ApiResult`, manual DI.
- Adapt `SessionStore` and `SessionViewModel`: server address → login/register → ready. The login survives restarts, and the token is renewed on start and resume by the same rules as in the web app; only a 401 returns to the login.
- Write `ChecklistApi` (OkHttp + kotlinx.serialization), tested with MockWebServer.
- **i18n from the start:** `values/strings.xml` (English) and `values-de/strings.xml`, following the device language; Android 13+ also offers a language setting per app. The reference has hard-coded English texts, so those are replaced when copying.

## Phase 4: App screens (same features as the web app) (done)
- **Overview:** active/inactive lists with progress, search, create, delete, activate/deactivate.
- **List:** check items, notes, reset; edit mode to rename the list and add, edit, delete or drag items. Checking an item activates an inactive list.
- **Behavior:** checkmarks show instantly and roll back on errors; data reloads on resume and pull-to-refresh.
- **Theme and account:** light/dark following the system or chosen in the settings, in the web app's colors; log out here or on all devices.

## Phase 5: Finish
- Done: tested in both languages on the emulator (Android 14), also minified like the release build; `README.md`,
  `CLAUDE.md` and `android/README.md` are up to date.
- Done: version 1.2.0 is signed with the same release key as the shopping list app (`android/signing/`, gitignored).
- Open: test it on a device against the real server.

## Left out of version 1
- Offline use, Play Store, widgets, notifications.

## Decided
- Users only log in again after not using the web app for 30 days or the Android app for 365 days, or after logging out.
- App ID `com.tfassbender.checklist`, minSdk 31 (Android 12).
