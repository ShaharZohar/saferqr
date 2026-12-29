# Building Strategy — SafeQrInspector

Every feature and change in **SafeQrInspector** follows a strict 4-phase engineering workflow.

```mermaid
flowchart LR
    P1["1. Planning & Design<br/>(Architecture, Diagrams, File Tree)"] --> P2["2. Implementation<br/>(Modular Code & Lint)"]
    P2 --> P3["3. Testing<br/>(Unit Tests & Edge Cases)"]
    P3 --> P4{"4. Go / No-Go Gate<br/>(Commit & Push to GitHub)"}
    P4 -- "NO-GO" --> P2
    P4 -- "GO" --> GH["Commit & Push to GitHub"]
```

---

## Phase 1 — Planning & Design
Before writing production code:
1. **Plan:** Define goals, acceptance criteria, constraints, and edge cases.
2. **Architecture:** Document module boundaries, state flow (`mvvm`), and data/networking contracts (`retrofit`).
3. **Diagrams:** Add/update Mermaid architecture or sequence diagrams in `docs/ARCHITECTURE.md`.
4. **File System Structure:** Map out every new/modified file path before implementation starts.

## Phase 2 — Implementation
1. Implement strictly according to the approved file structure and architecture.
2. Keep functions focused, typed, and aligned with `.editorconfig` / ktlint rules.
3. Update `docs/` and `README.md` alongside code changes.

## Phase 3 — Testing
1. Write unit tests covering normal flows, boundary values, and failure/error states.
2. Run the full verification suite:
   ```bash
   ./gradlew ktlintCheck
   ./gradlew testDebugUnitTest
   ./gradlew assembleDebug
   ```

## Phase 4 — Go / No-Go Gate (Commit & Push to GitHub)
Proceed with `git commit` and `git push` **only** when every item below is **GO**:

- [ ] **Plan & Architecture:** Design matches `docs/ARCHITECTURE.md` and file structure is clean.
- [ ] **Lint & Formatting:** `./gradlew ktlintCheck` passes with zero warnings/errors.
- [ ] **Unit Tests:** `./gradlew testDebugUnitTest` passes 100%.
- [ ] **Build:** `./gradlew assembleDebug` succeeds cleanly.
- [ ] **Security & Hygiene:** No secrets, debug keys, or untracked junk files staged.
- [ ] **Docs:** `README.md` / `docs/` updated if public behavior or architecture changed.
