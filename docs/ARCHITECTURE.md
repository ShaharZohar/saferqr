# Architecture — SafeQrInspector

- **Platform:** Android (Kotlin + Jetpack Compose + Material 3)
- **Package:** `com.safeqr.inspector`
- **State Management:** `mvvm`
- **Networking Layer:** `retrofit`
- **Optional Modules:** 

## Directory Structure

- `app/src/main/kotlin/com/safeqr/inspector/ui/` — Jetpack Compose screens, ViewModels/Intents, and Material 3 theme
- `app/src/main/kotlin/com/safeqr/inspector/data/network/` — API client configuration (`retrofit`)
- `app/src/test/kotlin/com/safeqr/inspector/` — Unit tests
- `docs/` — Project documentation
