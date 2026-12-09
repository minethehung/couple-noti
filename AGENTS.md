---
description: Compact project rules, architecture pointers, and token-lean pstack + ponytail + caveman workflow for Coming Near (couple-noti).
---

# AGENTS.md — Coming Near (`couple-noti`)

Android app (`com.henry.comingnear`, Kotlin 2.3, Jetpack Compose Material 3, minSdk 26, compileSdk/targetSdk 36, JDK 17) that monitors a circular geofence (100–1,000 m) and sends a Telegram Bot message on `ENTER` with a local DataStore cooldown. Zero backend.

## 1. Fast Navigation (Read Before Searching)

Do **not** scan the whole tree or read entire large UI files cold. Jump directly via:

- **[docs/INDEX.md](docs/INDEX.md)** — Master project map & quick-start reference.
- **[docs/CODE_MAP.md](docs/CODE_MAP.md)** — Every file, class, Composable, line landmark, and paired test.
- **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)** — Data flow, DataStore schema, permissions, and geofence pipeline.
- **[docs/TESTING_AND_BUILD.md](docs/TESTING_AND_BUILD.md)** — Gradle commands (Linux/macOS/Windows) and test matrix.
- **[docs/AI_SKILLS.md](docs/AI_SKILLS.md)** — Installed AI skills (`ponytail`, `caveman`, `gradle-run`, `verify`, `pstack`).

## 2. Agent Operating Stack (`caveman` + `ponytail` + `pstack`)

1. **Save Tokens (`caveman` + `gradle-run`)**:
   - Lead with the answer or action; skip filler, ceremony, and restating prompts.
   - Cite `path:line`. Slice large files (`HomeScreen.kt` is 700+ lines; read targeted line ranges from `docs/CODE_MAP.md`).
   - Never dump raw Gradle logs into chat. Use `.agents/skills/verify/scripts/verify.sh` or `.agents/skills/gradle-run` for compact build/test output.
2. **Smallest Complete Change (`ponytail`)**:
   - Prefer existing dependencies in `gradle/libs.versions.toml` (Kotlin stdlib, Compose M3, DataStore, OkHttp, MapLibre, Play Services Location) over adding libraries.
   - Do not add speculative abstractions, wrappers, or unrequested features. Mark intentional deferrals with `// shortcut: <reason>`.
3. **Prove It Works (`pstack` + `verify`)**:
   - Understand root cause before editing. Keep pure business logic decoupled from Android UI so JVM tests cover it.
   - Verify behavior changes using `.agents/skills/verify/SKILL.md` (`bash .agents/skills/verify/scripts/verify.sh test`) and report actual JUnit/build evidence.

## 3. Domain & Platform Invariants

- **Secrets**: Never hardcode, log, or commit real Telegram Bot tokens or Chat IDs.
- **Android 12+ Geofence PendingIntent**: `GeofenceManager` **must** keep `PendingIntent.FLAG_MUTABLE` on API 31+ (`LocationServices` mutates the broadcast intent with transition data).
- **Cooldown Reset on New Target**: Updating target coordinates/radius in `AppPreferences.saveTargetLocation` **must** reset `last_notification_timestamp` so a newly saved zone can trigger immediately.
- **Broadcast Lifetimes**: `GeofenceBroadcastReceiver.onReceive` uses `goAsync()` and **must** invoke `pendingResult.finish()` in `onComplete` on every exit path.

## 4. Safety & Verification Gates

- **Commit Gate**: Never `git commit`, `push`, or `tag` without explicit user approval.
- **Circuit Breaker**: After 3 consecutive failed fix/build attempts with zero progress, stop retrying and report root cause + blocker.
- **Kotlin/Android Bug Classes**: Watch for swallowed `CancellationException`, TOCTOU across `suspend`/DataStore transactions, `MapView`/listener lifecycle leaks, and null-safety at Android intent boundaries.
- **Call-Graph Reachability**: After wiring a new screen, receiver, or helper, verify callers or `AndroidManifest.xml` registration—zero callers means not wired.
- **Proportional TDD**: Use failing-test-first for pure JVM logic (`util/`, `data/`, `geofence/`); for Compose UI (`ui/`) and `GeofenceManager`, verify with `bash .agents/skills/verify/scripts/verify.sh build`.
- **Spotless Gate**: Run `bash .agents/skills/verify/scripts/verify.sh format` (`./gradlew spotlessApply`) and ensure `./gradlew spotlessCheck` passes before pushing code.
- **Gap-Round**: Before declaring done, explicitly list what was *not* verified (e.g., physical device GPS, live Telegram network call, or `assembleDebug` if only unit tests ran).

