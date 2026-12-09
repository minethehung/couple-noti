# Build, Testing & Verification Guide

## Prerequisites

- **JDK 17** (`kotlin { jvmToolchain(17) }` in `app/build.gradle.kts`; Gradle 9.1 can also run under JDK 17–21+ when JDK 17 toolchain or auto-provisioning is available).
- **Android SDK Platform 36** (`ANDROID_HOME` or `local.properties` `sdk.dir`).

## Fast Verification Harness (Recommended for AI Agents)

Use the project's `verify` skill helper script to avoid flooding token context with verbose Gradle progress output:

```bash
# 1. Check environment readiness (JDK, ANDROID_HOME, gradlew)
bash .agents/skills/verify/scripts/verify.sh doctor

# 2. Run all JVM unit tests with compact pass/fail summary + XML evidence
bash .agents/skills/verify/scripts/verify.sh test

# 3. Run a single test class
bash .agents/skills/verify/scripts/verify.sh test CooldownPolicyTest

# 4. Assemble debug APK and verify artifact output
bash .agents/skills/verify/scripts/verify.sh build

# 5. Format Kotlin & Gradle KTS files (Spotless) — required before pushing
bash .agents/skills/verify/scripts/verify.sh format
bash .agents/skills/verify/scripts/verify.sh format-check
```

Alternatively, use the `gradle-run` skill (`python3 .agents/skills/gradle-run/scripts/gradle_run.py ...`) when diagnosing complex Gradle build failures.

## Direct Commands (Human / Local Terminal)

### Linux / macOS

```bash
./gradlew spotlessApply --console=plain
./gradlew spotlessCheck --console=plain
./gradlew testDebugUnitTest --console=plain
./gradlew assembleDebug --console=plain
```

### Windows (PowerShell with Android Studio JBR)

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat testDebugUnitTest assembleDebug
```

## Outputs & Evidence Paths

- **Unit Test XML Reports**: `app/build/test-results/testDebugUnitTest/TEST-*.xml`
- **Unit Test HTML Summary**: `app/build/reports/tests/testDebugUnitTest/index.html`
- **Debug APK**: `app/build/outputs/apk/debug/app-debug.apk`
