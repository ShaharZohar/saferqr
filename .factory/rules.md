# .factory/rules.md — SafeQrInspector (Android)

Keep this file concise (<1,200 tokens) so local **Qwen** models preserve context window for code while staying aligned with **Gemini's** architectural plan.

## 1. General Rules
* **Minimal Diffs Only:** Touch only files required to solve the issue. Do not reformat unrelated files or rename public APIs unless explicitly requested.
* **No Silent Stubs:** Do not leave `TODO()`, empty `catch {}` blocks, or hardcoded mock data in production code.
* **Verify Before Finishing:** Every change must pass `./.factory/verify.sh` with exit code `0`.
* **Never Push to `main`:** Open Draft PRs from `factory/<issue-id>` worktrees only (<=10 files, <=500 lines unless labeled `large-refactor`).

## 2. Android / Compose (`com.safeqr.inspector`)
* **Architecture:** Strict unidirectional data flow (`MVVM`). ViewModels expose immutable `StateFlow<UiState>`; Composables emit events via lambdas.
* **Compose Best Practices:**
  * Always accept `modifier: Modifier = Modifier` in reusable Composables.
  * Support **Light/Dark themes** (`MaterialTheme.colorScheme.*`, never hardcoded hex colors).
  * Support **RTL (Hebrew)** layouts (`start`/`end` padding instead of `left`/`right`).
* **Concurrency:** Never use `GlobalScope`. Use `viewModelScope` and injected `CoroutineDispatcher`.

## 3. Testing Expectations
* Every bug fix must include at least one JUnit test covering the failing case.
* Prefer deterministic fakes over heavy mocking libraries when testing repositories or ViewModels.
