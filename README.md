# Coming Near

An Android app that watches a chosen geographic area and sends a Telegram message when the device enters it. Configuration is stored only on the device using DataStore; the app has no backend.

## What it does

- Choose a target location and a radius (100 m to 1,000 m) on a MapLibre map.
- Register an Android geofence while tracking is enabled.
- Send a configurable Telegram Bot API message on an ENTER transition.
- Avoid duplicate notifications with a configurable cooldown (30 minutes by default).
- Store the map location, tracking state, bot token, chat ID, and message locally.

## Prerequisites

- Android Studio with its bundled JDK 17 (or another JDK 17 installation).
- Android SDK Platform 36 and build tools installed.
- A Telegram bot token and the destination chat ID.

## Map tiles

The picker uses MapLibre with the no-key OpenFreeMap Liberty style, built from OpenStreetMap data. No cloud-map account, billing profile, or credit card is required.

The style URL lives in `MapConfig.kt` so a different compatible provider or self-hosted style can be substituted in one place. The public provider has no SLA; for a higher-traffic release, use a provider or hosting arrangement that suits the expected load.

## Configure Telegram

1. In Telegram, create a bot through [@BotFather](https://t.me/BotFather) and copy its token.
2. Start a chat with the bot and send it a message.
3. Get the chat ID, for example with [@userinfobot](https://t.me/userinfobot), or by opening `https://api.telegram.org/bot<TOKEN>/getUpdates` after messaging your bot.
4. In the app's Telegram settings, enter the bot token, chat ID, and message. Use **Test Telegram** before enabling tracking.

Treat the bot token as a password. Anyone with it can operate that bot.

## Use the app

1. Grant foreground location permission when requested. Grant background location permission when enabling tracking so geofence events can be delivered while the app is not open.
2. Open the map picker, center the map on the destination, choose a radius, and save.
3. Configure and test Telegram.
4. Enable tracking from the home screen.

The Telegram settings page controls the notification interval in minutes. Saving a new target location resets the interval immediately, so the new geofence is not blocked by a notification sent for the prior target.

An ENTER event may not be delivered immediately: Android geofencing is optimized for battery use and depends on the device's location availability and system restrictions. After a message sends, the 30-minute cooldown suppresses new messages.

## Build and test

From PowerShell, with JDK 17 available:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat clean testDebugUnitTest assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

The local test suite covers the cooldown boundary rule, Haversine distance calculation, Telegram success/error/timeout responses using MockWebServer, and geofence ENTER/error/ignored-transition processing.

## Permissions

- `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`: map and geofence location access.
- `ACCESS_BACKGROUND_LOCATION`: receives geofence transitions while the app is in the background on supported Android versions.
- `POST_NOTIFICATIONS`: requested on Android 13+ for app notifications.
- `INTERNET`: MapLibre tile/style downloads and Telegram Bot API requests.

## Project Docs & AI Agents

- **[docs/INDEX.md](docs/INDEX.md)**: Full project map, code/symbol index (`CODE_MAP.md`), architecture flow, and build/test guide.
- **[AGENTS.md](AGENTS.md)** & **[docs/AI_SKILLS.md](docs/AI_SKILLS.md)**: AI agent guidelines and installed skill stack (`ponytail`, `caveman`, `gradle-run`, `verify`, `pstack`).
