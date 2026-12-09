# Architecture & System Flows

**Coming Near** (`com.henry.comingnear`) is a serverless, privacy-preserving Android app. All user data (target coordinates, Telegram Bot credentials, tracking state, and cooldown timestamps) stays on-device in Jetpack DataStore Preferences.

## 1. End-to-End Runtime Flow

```mermaid
flowchart LR
    UI["Compose UI\n(Home / MapPicker / Settings)"] -->|Read & Write| DS[("DataStore\ncoming_near_preferences")]
    UI -->|Enable / Update Radius| GM["GeofenceManager"]
    GM -->|registerGeofence\nFLAG_MUTABLE PendingIntent| GMS["Google Play Services\nGeofencingClient"]
    GMS -->|GEOFENCE_TRANSITION_ENTER| GBR["GeofenceBroadcastReceiver\n(goAsync)"]
    GBR -->|1. isTrackingEnabled\n2. checkAndApplyCooldown| DS
    DS -->|CooldownRule| CP["CooldownPolicy"]
    GBR -->|3. POST /botTOKEN/sendMessage| TG["TelegramApiImpl\n(OkHttp)"]
```

## 2. DataStore Schema (`coming_near_preferences`)

Defined in `app/src/main/java/com/henry/comingnear/data/local/AppPreferences.kt`:

| Key Name | Type | Default | Notes |
| :--- | :--- | :--- | :--- |
| `target_latitude` | `Double` | unset (`null`) | Paired with `target_longitude` to emit `TargetLocation?`. |
| `target_longitude` | `Double` | unset (`null`) | Paired with `target_latitude`. |
| `radius_meters` | `Float` | `500f` | UI enforces `100f..1000f`. |
| `tracking_enabled` | `Boolean` | `false` | Master toggle checked on both registration and broadcast receipt. |
| `telegram_bot_token` | `String` | `""` | Trimmed before use; treat as secret. |
| `telegram_chat_id` | `String` | `""` | Destination user or group chat ID. |
| `notification_message` | `String` | `"Anh tới gần rồi 👀❤️"` | Message sent on `ENTER`. |
| `cooldown_minutes` | `Long` | `30L` | Clamped to `1L..1440L` (1 min to 24 hours). |
| `last_notification_timestamp` | `Long` | `0L` | Epoch millis (`System.currentTimeMillis()`). **Reset to `0L`** whenever `saveTargetLocation` is called. |

## 3. Critical Android Platform Rules

1. **Two-Step Location Permission Flow (`MainActivity.kt`)**:
   - Startup requests foreground location (`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`) and `POST_NOTIFICATIONS` (Android 13 / API 33+).
   - Enabling background tracking requires `ACCESS_BACKGROUND_LOCATION` ("Allow all the time") on Android 10+ (API 29+), gated behind an explicit rationale `AlertDialog` on Android 11+ (API 30+).
2. **Mutable PendingIntent (`GeofenceManager.kt`)**:
   - Android 12+ (API 31+) mandates explicit mutability flags. Geofencing **requires** `PendingIntent.FLAG_MUTABLE` so Play Services can populate `GeofencingEvent` extras on delivery. Switching to `FLAG_IMMUTABLE` silently breaks `GeofencingEvent.fromIntent(intent)` (returns empty/null transition data).
3. **Atomic Cooldown Check (`AppPreferences.checkAndApplyCooldown`)**:
   - Executed inside a single `context.dataStore.edit { ... }` transaction so concurrent broadcasts cannot double-send messages.
   - Note: If `TelegramApi.sendMessage` fails after cooldown is stamped, the cooldown timestamp was already written (see `GeofenceBroadcastReceiver.processGeofenceEvent` for current behavior if changing retry semantics).
4. **No-Key Map Tiles (`MapConfig.kt`)**:
   - `MapLibre.getInstance(applicationContext)` is initialized in `MainActivity.onCreate` prior to inflating `MapView`, using `https://tiles.openfreemap.org/styles/liberty`.
