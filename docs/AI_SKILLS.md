# AI Agent Stack & Skills Guide

This project is configured with a token-efficient, cross-agent skill stack compatible with **Antigravity (`agy`)**, **Cursor**, **Codex**, and **Gemini CLI**.

- **Skills & Rules**: Loaded from `.agents/skills/` and `AGENTS.md`.
- **Lockfile**: `skills-lock.json` pins exact Git commits and hashes (`npx skills install` restores them).

---

## 1. Installed Repo Skills

### A. Lean Code & Anti-Bloat — [`DietrichGebert/ponytail`](https://github.com/DietrichGebert/ponytail)
> *"Makes your AI agent think like the laziest senior dev in the room. The best code is the code you never wrote."*

| Skill / Command | Purpose |
| :--- | :--- |
| `/ponytail` (`lite` \| `full` \| `ultra` \| `off`) | Enforces the smallest complete change, reuses existing platform/stdlib capabilities, and avoids speculative abstractions. |
| `/ponytail-review` | Reviews a diff + connected callers for logic bugs, safety, load behavior, missing tests, and unnecessary lines. |
| `/ponytail-audit` | Read-only quality & bloat audit across the whole repository, ranked by urgency. |
| `/ponytail-debt` | Lists all `shortcut:` (and legacy `ponytail:`) comments as an explicit technical debt ledger. |
| `/ponytail-gain` / `/ponytail-help` | Benchmark summary and quick command cheat-sheet. |

### B. Token Compression & Fast Exploration — [`JuliusBrussee/caveman`](https://github.com/JuliusBrussee/caveman)
> Cuts output token waste (~65–75% shorter prose) and keeps exploration reads out of main context while preserving 100% technical accuracy.

| Skill / Command | Purpose |
| :--- | :--- |
| `/caveman` (`lite` \| `full` \| `ultra` \| `off`) | Strips conversational filler; answers first with exact technical facts and code intact. |
| `/caveman-explore` | Cold-start read-only exploration returning compact `path:line` citations instead of dumping full files into context. |
| `/caveman-commit` | Writes tight, intent-focused Conventional Commit messages. |
| `/caveman-review` | One-line-per-finding code review (`location` -> `problem` -> `fix`). |
| `/caveman-compress` | Compresses large Markdown memory/note files while keeping a backup. |
| `/caveman-help` | Quick-reference card for Caveman modes and commands. |

> **Why only 6 of Caveman's 22 skills are installed:** Progressive disclosure still injects every installed skill's `name` + `description` into the system prompt. Skipping the 16 unused *Caveman Cloud* enterprise billing skills saves hundreds of input tokens on **every** turn.

### C. Build Log Token Guard — [`chrisbanes/skills` (`gradle-run`)](https://github.com/chrisbanes/skills)
| Skill | Purpose |
| :--- | :--- |
| `gradle-run` | Wraps `./gradlew` executions in a compact-output workflow ledger and redacts secrets so verbose Gradle downloads/stacktraces never flood the context window. |

### D. `pstack` App Verification Harness — `verify` (`.agents/skills/verify/`)
| Skill | Purpose |
| :--- | :--- |
| `verify` (`/verify`) | Project-local verification driver required by **`pstack` (`/poteto-mode`)**. Provides `doctor`, `test`, and `build` subcommands (`scripts/verify.sh`) plus user-POV feature maps under `features/`. |

### E. Standard Pull Request Generator — `create-pr` (`.agents/skills/create-pr/`)
| Skill | Purpose |
| :--- | :--- |
| `create-pr` (`/create-pr`) | Inspects branch commits/diff and opens a GitHub PR via `gh pr create` using the team's standard PR template. |

### F. Agent-Ready Issue Writer — `agent-ready-issue` (`.agents/skills/agent-ready-issue/`)
| Skill | Purpose |
| :--- | :--- |
| `agent-ready-issue` | Turns a rough request into a scoped, self-contained GitHub/Jira issue with verifiable acceptance criteria and a required restatement gate before creation. |

---

## 2. Working Effectively with `pstack`

Lauren Tan's **`pstack`** ([`cursor/plugins`](https://github.com/cursor/plugins/tree/main/pstack) / cross-harness port [`michael-denyer/pstack-claude`](https://github.com/michael-denyer/pstack-claude)) routes tasks through **Investigate -> Design -> Implement -> Prove It Works** via `/poteto-mode`.

### One-Time Machine Setup for `pstack`
`pstack` ships ~70 skills + a `SessionStart` routing hook, so it should be installed **globally as a plugin** on your machine (not committed as 70 folders in git):

```bash
# Auto-detect and install into your local harnesses (Claude Code, Antigravity, Codex, Copilot, etc.)
npx open-pstack

# Or target a specific harness:
npx open-pstack --only agy      # Antigravity
npx open-pstack --only claude   # Claude Code
npx open-pstack --only codex    # Codex
```
*(In Cursor, install `pstack` directly from Cursor Plugins (`cursor/plugins`).)*

### High-Leverage `pstack` + `ponytail` + `caveman` Workflow

1. **Orient cheaply**: `AGENTS.md` routes the agent to `docs/CODE_MAP.md` first (0 wasted grep turns).
2. **Execute with `/poteto-mode` + `/ponytail`**:
   - Example prompt:
     ```text
     /poteto-mode /ponytail When TelegramApi returns HTTP 429 or 5xx, cooldown shouldn't lock out retries for 30 minutes. Investigate GeofenceBroadcastReceiver + AppPreferences first, fix at the narrowest layer, and prove it with verify.
     ```
3. **Adversarial diff check before PR**:
   - Use `/interrogate` or `/blast-radius` (from `pstack`) or `/ponytail-review` / `/caveman-review` to catch edge cases (like Android 12 `FLAG_MUTABLE` or DataStore concurrency).
4. **Prove completion**:
   - Every behavior change finishes with `bash .agents/skills/verify/scripts/verify.sh test` and reports real JUnit XML test counts.

---

## 3. Recommended Next Additions

Depending on what you build next in `couple-noti`, consider adding these vetted tools/skills:

1. **[RTK — Rust Token Killer (`rtk-ai/rtk`)](https://github.com/rtk-ai/rtk)** *(CLI Proxy — saves 60–90% input tokens on shell outputs)*
   - Automatically compresses `git diff`, `git log`, `rg`, and test runner stdout before it enters the LLM context window. Pairs directly with `caveman` (which compresses *output* tokens).
2. **Targeted Jetpack Compose & Coroutines Skills ([`chrisbanes/skills`](https://github.com/chrisbanes/skills))**
   - Install selectively when doing heavy UI or Flow refactoring:
     ```bash
     npx skills add chrisbanes/skills --skill compose-state-and-effects kotlin-concurrency-and-flow compose-performance --copy -y
     ```
3. **Official Android CLI (`android-cli`)**
   - Enables AI agents to boot emulators, inspect live Compose semantics trees (`android layout`), capture annotated screenshots (`android screen`), and query official Android SDK 36 docs (`android docs search "..."`).
4. **TDD Skill (`mattpocock/skills` or `pstack`'s `/tdd`)**
   - Great for pure domain/data rules (`CooldownPolicy`, `DistanceUtils`, `TelegramApi`, `GeofenceBroadcastReceiver`):
     ```bash
     npx skills add mattpocock/skills --skill tdd --copy -y
     ```
5. **GitHub Actions CI Workflow (`.github/workflows/ci.yml`)**
   - Adding a lightweight Ubuntu + JDK 17 workflow running `./gradlew testDebugUnitTest assembleDebug` unlocks `pstack`'s `/babysit` and `/fix-ci` PR automation skills.
