---
name: verify
description: "Project verification driver for Coming Near (couple-noti, Android Kotlin/Compose geofence-to-Telegram app). Use for /verify, proving unit test or APK build behavior, running doctor checks, or verifying geofence/cooldown/Telegram changes with compact evidence."
---

# Verify — Coming Near (`couple-noti`)

Project-local verification harness for **Coming Near** (`com.henry.comingnear`), structured for `pstack` (`/poteto-mode`) and token-lean agent workflows.

## Surface

- **Primary automated surface**: Android JVM unit test suite (`testDebugUnitTest` — JUnit 4, `kotlinx-coroutines-test`, Mockito-Kotlin, OkHttp `MockWebServer`) + Debug APK assembly (`assembleDebug`).
- **Optional device/emulator surface**: Connected Android device/AVD via `adb` or `android` CLI (`com.henry.comingnear/.MainActivity`).

## Doctor

Run first whenever environment state is uncertain (checks `java`, JDK version, `ANDROID_HOME` / `local.properties`, and `./gradlew` executable permission):

```bash
bash .agents/skills/verify/scripts/verify.sh doctor
```

## Launch & Drive

Always drive Gradle through `scripts/verify.sh` so output stays under ~30 lines instead of streaming thousands of Gradle progress lines into context:

```bash
# Run full JVM unit test suite and print JUnit XML evidence table
bash .agents/skills/verify/scripts/verify.sh test

# Run a single test class (fast inner loop)
bash .agents/skills/verify/scripts/verify.sh test CooldownPolicyTest
bash .agents/skills/verify/scripts/verify.sh test GeofenceBroadcastReceiverTest
bash .agents/skills/verify/scripts/verify.sh test TelegramApiTest
bash .agents/skills/verify/scripts/verify.sh test DistanceUtilsTest

# Compile and assemble debug APK (proves Compose UI, resources, manifest, and R8/packaging)
bash .agents/skills/verify/scripts/verify.sh build
```

### Optional Live Emulator / Device Drive (when `adb devices` lists an online device)

```bash
# Install and launch MainActivity
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.henry.comingnear/.MainActivity

# Simulate GPS movement into target coordinates (example: Ho Chi Minh City)
adb emu geo fix 106.7009 10.7769
```

## Evidence

A valid verification proof must cite real execution output, never "it compiles in theory":

1. **Unit test proof**: `scripts/verify.sh test` parses `app/build/test-results/testDebugUnitTest/TEST-*.xml` and prints exact `tests`, `failures`, `errors`, and `skipped` counts per suite. Quote those counts.
2. **UI / Manifest / Resource proof**: `scripts/verify.sh build` verifies `app/build/outputs/apk/debug/app-debug.apk` exists and prints its byte size and timestamp.
3. **Feature map coverage**: Check [`features/README.md`](features/README.md) for user-POV flows and edge-case gotchas before declaring a feature done.

## Cleanup

Remove temporary verification logs without deleting Gradle caches or proof XML/APK artifacts:

```bash
bash .agents/skills/verify/scripts/verify.sh clean-logs
```

## Helpers

- [`scripts/verify.sh`](scripts/verify.sh) — Compact CLI driver (`doctor`, `test [Pattern]`, `build`, `clean-logs`).
- [`features/README.md`](features/README.md) — Feature verification index.
