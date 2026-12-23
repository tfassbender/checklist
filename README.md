# Checklist Application

A mobile-optimized web application for managing checklists with a Quarkus (Java) backend and React (TypeScript) frontend,
and a native Android app for the same server.

## Tech Stack

- **Backend**: Quarkus 3.17 (Java 21)
- **Frontend**: React 18 + TypeScript + Vite
- **Styling**: Tailwind CSS
- **Android app**: Kotlin + Jetpack Compose, see [android/README.md](android/README.md)
- **Authentication**: JWT
- **Storage**: File-based (JSON)

## Features

- User authentication (register/login)
- Create, edit, and delete checklists
- Add, edit, check/uncheck, and reorder items
- Notes section for each list
- Reset (uncheck all items) functionality
- Dark/Light mode with system preference detection
- English and German
- Mobile-optimized UI with touch-friendly interactions

## Prerequisites

- Java 21 or later
- Node.js 18 or later
- npm

## Development

### Running in Development Mode

Start the backend with hot reload:

```bash
./gradlew quarkusDev
```

The application will be available at http://localhost:4715

For frontend-only development with hot reload:

```bash
cd frontend
npm install
npm run dev
```

This starts the Vite dev server at http://localhost:5173 (proxies API calls to backend).

### Building for Production

```bash
./gradlew build
```

This will:
1. Install frontend dependencies
2. Build the React frontend
3. Copy the built files to Quarkus resources
4. Build the Quarkus application

### Running the Production Build

The server needs a secret that signs the login tokens. There is no default; without it the server doesn't start.
Copy `config/application.properties.example` to `build/quarkus-app/config/application.properties` (on a server:
`config/` next to `quarkus-run.jar`), and set the secret and the data directory there. Generate the secret once and
keep it (a new secret logs out everyone):

```bash
openssl rand -hex 32
```

Then start the server from the folder that contains `quarkus-run.jar`, otherwise the file isn't found:

```bash
cd build/quarkus-app
java -jar quarkus-run.jar
```

Don't put the file into `config/` of the project itself: the tests and the dev server would use it, too. A copy of the
server's file can be kept in `deploy/` (not in git).

After changing the version, build with `./gradlew clean build`; otherwise the server may report the old one.

### Configuration

These settings can be set in `config/application.properties`. Environment variables (e.g.
`CHECKLIST_JWT_SECRET`) also work and win over the file:

| Setting | Default | Meaning |
|---------|---------|---------|
| `checklist.jwt.secret` | none | Signs the login tokens, at least 32 bytes, base64 or hex |
| `checklist.registration.enabled` | `true` | Whether new accounts can be created |
| `jwt.expiration.hours` | `720` | Login lifetime of the web app (30 days) |
| `jwt.expiration.long-lived.hours` | `8760` | Login lifetime of the Android app (365 days) |
| `checklist.rate-limit.*` | see `application.properties` | Limits for failed logins and registrations |

The rate limits use the client's address. Behind a reverse proxy or tunnel it comes from the `X-Forwarded-For`
header, which is only trusted from `localhost`. If the proxy runs on another machine, add its address to
`quarkus.http.proxy.trusted-proxies`; otherwise all users share one limit.

## Project Structure

```
checklist/
├── src/main/java/          # Java backend code
├── src/main/resources/     # Backend resources & configs
├── frontend/               # React frontend
├── android/                # Android app (separate Gradle build)
├── doc/                    # Plans
├── data/                   # File-based storage (gitignored)
└── build.gradle.kts        # Gradle build configuration
```

## API Endpoints

| Method | Path | Description |
|--------|------|-------------|
| POST | `/api/auth/register` | Create account |
| POST | `/api/auth/login` | Login, returns JWT |
| POST | `/api/auth/refresh` | Replace a valid token by a fresh one |
| POST | `/api/auth/logout-all` | Make all tokens of the user invalid |
| GET | `/api/version` | Application name and version (public) |
| GET | `/api/lists` | Get all lists (summary) |
| POST | `/api/lists` | Create new list |
| GET | `/api/lists/{id}` | Get list with items |
| PUT | `/api/lists/{id}` | Update list name/notes |
| DELETE | `/api/lists/{id}` | Delete list |
| POST | `/api/lists/{id}/reset` | Uncheck all items |
| PUT | `/api/lists/{id}/activate` | Activate list |
| PUT | `/api/lists/{id}/deactivate` | Deactivate list and uncheck all items |
| POST | `/api/lists/{id}/items` | Add item |
| PUT | `/api/lists/{id}/items/{itemId}` | Update item |
| DELETE | `/api/lists/{id}/items/{itemId}` | Delete item |
| PUT | `/api/lists/{id}/items/reorder` | Reorder items |

## License

MIT
