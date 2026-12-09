# Geofence ENTER -> Telegram Delivery

When the device crosses into the configured circular target zone while tracking is enabled and the cooldown interval has elapsed, the app sends the configured message directly to the Telegram Bot API.

## Sub-features

- `GEOFENCE_TRANSITION_ENTER` filtering (ignores `EXIT`, `DWELL`, and events with `hasError == true`).
- Master `isTrackingEnabled` guard before attempting network delivery.
- Atomic cooldown gate (`IAppPreferences.checkAndApplyCooldown`) backed by `CooldownPolicy.canSend`.
- `POST /bot<token>/sendMessage` JSON delivery via `TelegramApiImpl` (`OkHttpClient`).

## How to get to it (user POV)

1. User saves target location/radius, saves Telegram Bot Token + Chat ID, and switches **Enable Tracking** ON on `HomeScreen`.
2. User physically enters (or starts inside via `INITIAL_TRIGGER_ENTER`) the configured geofence circle.
3. OS delivers a broadcast intent to `GeofenceBroadcastReceiver`, resulting in a Telegram message arriving in the configured chat.

## Driving it with `verify.sh`

```bash
bash .agents/skills/verify/scripts/verify.sh test GeofenceBroadcastReceiverTest
bash .agents/skills/verify/scripts/verify.sh test TelegramApiTest
bash .agents/skills/verify/scripts/verify.sh test CooldownPolicyTest
```

Observable end state:
- `GeofenceBroadcastReceiverTest` passes all 5 cases (`enterEvent_whenTrackingAndCooldownAllow_sendsMessage`, `enterEvent_whenTrackingDisabled_doesNotSendMessage`, `enterEvent_whenCooldownActive_doesNotSendMessage`, `exitEvent_isIgnored`, `eventWithError_isIgnored`).
- `TelegramApiTest` passes all 4 MockWebServer cases (`200 OK`, Telegram API JSON error description, generic HTTP error code, network timeout).

## Gotchas

- `GeofenceManager` **must** create its broadcast `PendingIntent` with `PendingIntent.FLAG_MUTABLE` on Android 12+ (API 31+); `FLAG_IMMUTABLE` causes `GeofencingEvent.fromIntent(intent)` to drop transition extras.
- `GeofenceBroadcastReceiver.onReceive` calls `goAsync()`; `onComplete` (`pendingResult.finish()`) must execute on every return path in `processGeofenceEvent` to avoid ANRs.
