# CLAUDE.md — SafeQrInspector

- **Platform:** Android (Kotlin / Jetpack Compose / Material 3)
- **Package:** `com.safeqr.inspector`
- **State:** `mvvm` | **Networking:** `retrofit`
- **Scaffold CLI:** Use `/scaffold` (or `rapid create`) automatically whenever starting a new companion project.
- **Snippet Vault:** Use `/snip` (or `snip search|get|add --yes --json`) automatically to pull reusable commands/snippets and store this project's build/test/deploy commands.

## Mandatory Building Strategy
Always follow [docs/BUILDING_STRATEGY.md](docs/BUILDING_STRATEGY.md) for every feature or change:
1. **Planning & Design First:** Outline the plan, architecture, Mermaid diagrams, and exact file system structure before writing code.
2. **Implementation:** Build cleanly according to the plan and `.editorconfig` / ktlint rules.
3. **Testing:** Write and run unit tests (`./gradlew testDebugUnitTest`) and lint (`./gradlew ktlintCheck`).
4. **Go / No-Go Gate:** Verify lint, unit tests, debug build (`./gradlew assembleDebug`), docs, and clean diff before committing and pushing to GitHub.

## 24/7 Software Factory Readiness
- **Rules:** Follow [.factory/rules.md](.factory/rules.md) (<1,200 tokens, aligned across Gemini & local Qwen).
- **Config & Limits:** [.factory/config.yaml](.factory/config.yaml) (`MAX_TURNS=15`, `TIMEOUT_SECONDS=900`, `MAX_RETRIES=3`, `<=10 files` / `<=500 lines`).
- **Deterministic Gate:** Always confirm `./.factory/verify.sh` exits `0` before opening a Draft PR. Never push directly to `main`.
