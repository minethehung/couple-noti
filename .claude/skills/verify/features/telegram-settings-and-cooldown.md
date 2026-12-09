# Telegram Settings & Cooldown Configuration

Users configure their Telegram Bot Token, destination Chat ID, arrival message text, and notification cooldown interval (`1..1440` minutes), and verify credentials with **Test Telegram** before turning on background tracking.

## Sub-features

- Local DataStore persistence for `telegram_bot_token`, `telegram_chat_id`, `notification_message`, and `cooldown_minutes` (clamped `1..1440`, default `30`).
- **Test Telegram** action in `SettingsScreen.kt` calling `TelegramApiImpl().sendMessage` directly and surfacing success/failure feedback.
- `ConfigurationWarningCard` on `HomeScreen.kt` warning when Telegram credentials or target location are incomplete.

## How to get to it (user POV)

1. From `HomeScreen`, tap the Settings icon to open `SettingsScreen`.
2. Enter Bot Token, Chat ID, custom message, and cooldown minutes.
3. Tap **Test Telegram** to confirm delivery, then tap **Save** and return to `HomeScreen`.

## Driving it with `verify.sh`

```bash
bash .agents/skills/verify/scripts/verify.sh test TelegramApiTest
bash .agents/skills/verify/scripts/verify.sh test CooldownPolicyTest
bash .agents/skills/verify/scripts/verify.sh build
```

Observable end state:
- `TelegramApiTest` verifies payload formatting, JSON escaping, and HTTP/timeout error handling.
- `CooldownPolicyTest` verifies exact cooldown boundary and backwards clock-skew protection.
- `assembleDebug` succeeds with `SettingsScreen` compiled into `app-debug.apk`.

## Gotchas

- Never use a real Bot Token in automated tests; always drive `TelegramApiImpl` against `MockWebServer` (`baseUrl = mockWebServer.url("/").toString().trimEnd('/')`).
- `AppPreferences.saveCooldownMinutes` clamps values outside `1..1440` minutes.
