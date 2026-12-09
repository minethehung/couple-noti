# Code Map & Symbol Index

Use this map to jump straight to the right file and line range instead of running broad searches or reading full Compose files.

## Production Source (`app/src/main/java/com/henry/comingnear/`)

### Entry Point & Navigation

| File | Key Symbols | Responsibility |
| :--- | :--- | :--- |
| `MainActivity.kt` | `MainActivity`, `Screen` (`Home`, `MapPicker`, `Settings`) | Initializes `MapLibre`, `AppPreferences`, and `GeofenceManager`; manages foreground/background location & notification permission launchers; switches Compose screens via state. |

### Data Layer (`data/`)

| File | Key Symbols | Responsibility | Paired Test |
| :--- | :--- | :--- | :--- |
| `data/local/IAppPreferences.kt` | `IAppPreferences` | Testable interface over tracking state, Telegram config, cooldown interval, and atomic `checkAndApplyCooldown(now)`. | Mocked in `GeofenceBroadcastReceiverTest.kt` |
| `data/local/AppPreferences.kt` | `AppPreferences`, `Context.dataStore` | DataStore (`coming_near_preferences`) persistence for target coordinates, radius (default `500f`), tracking flag, bot token, chat ID, message, and cooldown (`1..1440` min, default `30`). Resets `last_notification_timestamp` when target location changes. | Covered indirectly via `CooldownPolicyTest.kt` |
| `data/telegram/TelegramApi.kt` | `TelegramApi`, `TelegramApiImpl` | Sends `POST /bot<token>/sendMessage` JSON via `OkHttpClient` (15s connect/read/write timeouts) on `Dispatchers.IO`; parses Telegram error descriptions. | `TelegramApiTest.kt` (MockWebServer) |

### Domain & Geofencing (`domain/`, `geofence/`, `util/`)

| File | Key Symbols | Responsibility | Paired Test |
| :--- | :--- | :--- | :--- |
| `domain/model/TargetLocation.kt` | `TargetLocation(latitude, longitude, radiusMeters)` | Value object for geofence center and radius in meters. | — |
| `domain/GeofenceManager.kt` | `GeofenceManager`, `GEOFENCE_ID = "girlfriend_location"` | Registers (`INITIAL_TRIGGER_ENTER`, `GEOFENCE_TRANSITION_ENTER`, `NEVER_EXPIRE`) and unregisters circular geofence via Play Services `GeofencingClient` using `FLAG_MUTABLE` `PendingIntent` on API 31+. | — |
| `geofence/GeofenceBroadcastReceiver.kt` | `GeofenceBroadcastReceiver`, `processGeofenceEvent(...)` | Receives OS geofence broadcasts (`goAsync()`), filters for error-free `GEOFENCE_TRANSITION_ENTER`, checks tracking + atomic cooldown, calls `TelegramApi.sendMessage`, and finishes `PendingResult`. | `GeofenceBroadcastReceiverTest.kt` |
| `util/CooldownPolicy.kt` | `CooldownPolicy.canSend(lastSentAt, now, cooldownMillis)` | Pure clock-safe boundary check (`now >= lastSentAt && now - lastSentAt >= cooldownMillis`). | `CooldownPolicyTest.kt` |
| `util/DistanceUtils.kt` | `DistanceUtils.calculateDistance(lat1, lon1, lat2, lon2)` | Pure Kotlin Haversine distance calculation in meters (no Android `Location` dependency). | `DistanceUtilsTest.kt` |

### UI Layer (`ui/`)

> **Token Tip:** `HomeScreen.kt` is ~720 lines. Read only the specific composable slice listed below when making UI edits.

| File | Landmarks (Approx. Lines) | Key Symbols & Responsibility |
| :--- | :--- | :--- |
| `ui/HomeScreen.kt` | `L45–299`: `HomeScreen(...)`<br>`L300–424`: `TrackingStatusHeroCard(...)`<br>`L425–472`: `ConfigurationWarningCard(...)`<br>`L473–562`: `TargetLocationCard(...)`<br>`L563–588`: `CoordinateTile(...)`<br>`L589–720`: `BackgroundGeofenceToggleCard(...)` | Main dashboard: live distance display, hero banner (`couple_proximity_banner`), quick custom radius input (100–1,000 m), configuration warnings, target coordinates card, and background geofence enable/disable switch. |
| `ui/MapPickerScreen.kt` | `L68–360`: `MapPickerScreen(...)` | Lifecycle-aware `MapView` (MapLibre) with center crosshair pin, current-location jump button, radius slider + custom numeric input (100–1,000 m), and Save action. |
| `ui/SettingsScreen.kt` | `L32–290`: `SettingsScreen(...)` | Configures Telegram Bot Token, Chat ID, arrival message, cooldown minutes (`1..1440`), and **Test Telegram** button (`TelegramApiImpl().sendMessage`). |
| `ui/MapConfig.kt` | `L1–10`: `MapConfig.STYLE_URL` | Single source of truth for no-key OpenFreeMap vector style (`https://tiles.openfreemap.org/styles/liberty`). |
| `ui/theme/Color.kt`<br>`ui/theme/Theme.kt`<br>`ui/theme/Type.kt` | `ComingNearTheme`, M3 color palettes & typography | Warm romantic Material 3 color tokens, light/dark schemes, and typography scale. |

## Unit Test Suite (`app/src/test/java/com/henry/comingnear/`)

| Test File | Cases Covered |
| :--- | :--- |
| `util/CooldownPolicyTest.kt` | Cooldown not elapsed (`false`), exact boundary elapsed (`true`), clock skew backwards (`false`). |
| `util/DistanceUtilsTest.kt` | Identical coordinates (`0.0 m`), known coordinate pair Haversine accuracy. |
| `data/telegram/TelegramApiTest.kt` | `200 OK` delivery, `400/401` JSON `description` extraction, generic HTTP error code reporting, socket timeout failure handling (via `MockWebServer`). |
| `geofence/GeofenceBroadcastReceiverTest.kt` | `ENTER` when tracking + cooldown allow -> sends message; tracking disabled -> skipped; cooldown active -> skipped; `EXIT` transition -> ignored; event with error -> ignored. |
