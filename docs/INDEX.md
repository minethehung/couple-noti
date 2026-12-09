# Project Knowledge Index (`couple-noti` / Coming Near)

Single entry point for developers and AI agents working on **Coming Near** (`com.henry.comingnear`).

## Quick Facts

| Property | Value |
| :--- | :--- |
| **App Name** | Coming Near (`couple-noti`) |
| **Namespace / App ID** | `com.henry.comingnear` |
| **Platform** | Android (`minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`) |
| **Language / Toolchain** | Kotlin `2.3.20`, AGP `9.0.1`, Gradle `9.1.0`, JVM Toolchain `17` |
| **UI Stack** | Jetpack Compose (BOM `2026.03.01`, Material 3) + MapLibre (`13.0.2`, OpenFreeMap Liberty tiles) |
| **Storage & Networking** | Jetpack DataStore Preferences (`1.0.0`) + OkHttp (`4.12.0`) -> Telegram Bot API |
| **Location Engine** | Google Play Services Location (`21.1.0` — `GeofencingClient` + `FusedLocationProviderClient`) |

## Documentation Directory

1. **[CODE_MAP.md](CODE_MAP.md)** — Fast file & symbol lookup table (packages, classes, Composables, line ranges, and unit test pairs). Check here **first** to locate code.
2. **[ARCHITECTURE.md](ARCHITECTURE.md)** — System flow diagrams, DataStore preference keys, permission choreography, and background geofence execution rules.
3. **[TESTING_AND_BUILD.md](TESTING_AND_BUILD.md)** — Build, unit test, and APK commands for Linux/macOS and Windows PowerShell, plus verification harness usage.
4. **[AI_SKILLS.md](AI_SKILLS.md)** — Installed AI agent skills (`ponytail`, `caveman`, `gradle-run`, `verify`), `pstack` integration, and recommended skill extensions.

## Repository Layout

```text
couple-noti/
├── AGENTS.md                        # Compact always-on agent rules & pointers (<3 KB)
├── CLAUDE.md                        # @AGENTS.md include for Claude Code
├── README.md                        # End-user & developer overview
├── docs/                            # On-demand structured project reference (0 idle tokens)
│   ├── INDEX.md                     # This directory map
│   ├── CODE_MAP.md                  # File/symbol/test lookup index
│   ├── ARCHITECTURE.md              # Geofence -> Cooldown -> Telegram architecture & schemas
│   ├── TESTING_AND_BUILD.md         # Build, test, and troubleshooting runbook
│   └── AI_SKILLS.md                 # AI agent skills & pstack workflow guide
├── .agents/                         # Universal / Antigravity / Cursor agent customizations
│   ├── environment.json             # Cloud environment bootstrap
│   └── skills/                      # Installed & project-local skills (ponytail, caveman, gradle-run, verify)
├── .claude/skills/                  # Claude Code project skills mirror (Windows-safe copies)
├── skills-lock.json                 # Reproducible lockfile for `npx skills install`
├── gradle/libs.versions.toml        # Centralized dependency & plugin versions
└── app/
    ├── build.gradle.kts             # Android module configuration
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml  # Permissions, MainActivity, GeofenceBroadcastReceiver
        │   ├── java/com/henry/comingnear/
        │   │   ├── MainActivity.kt
        │   │   ├── data/            # local/ (DataStore) & telegram/ (OkHttp Bot API)
        │   │   ├── domain/          # GeofenceManager & model/TargetLocation
        │   │   ├── geofence/        # GeofenceBroadcastReceiver
        │   │   ├── ui/              # HomeScreen, MapPickerScreen, SettingsScreen, MapConfig, theme/
        │   │   └── util/            # CooldownPolicy, DistanceUtils (Haversine)
        │   └── res/                 # Drawables, icons, strings, themes, backup XML
        └── test/java/com/henry/comingnear/
            ├── data/telegram/TelegramApiTest.kt
            ├── geofence/GeofenceBroadcastReceiverTest.kt
            └── util/                # CooldownPolicyTest.kt, DistanceUtilsTest.kt
```
