# Feature Verification Map — Coming Near (`couple-noti`)

Maintained verification map for `pstack` (`/poteto-mode`, `/maintain-verification-skill`) and project agents.

| Feature | Map File | Core Source Files | Primary Test Coverage |
| :--- | :--- | :--- | :--- |
| **Geofence ENTER -> Telegram Delivery** | [geofence-enter-telegram.md](geofence-enter-telegram.md) | `GeofenceBroadcastReceiver.kt`, `TelegramApi.kt`, `CooldownPolicy.kt` | `GeofenceBroadcastReceiverTest`, `TelegramApiTest`, `CooldownPolicyTest` |
| **Target Location & Custom Radius (100–1,000 m)** | [target-location-and-radius.md](target-location-and-radius.md) | `HomeScreen.kt`, `MapPickerScreen.kt`, `AppPreferences.kt`, `DistanceUtils.kt` | `DistanceUtilsTest` + `assembleDebug` |
| **Telegram Settings & Cooldown Configuration** | [telegram-settings-and-cooldown.md](telegram-settings-and-cooldown.md) | `SettingsScreen.kt`, `AppPreferences.kt`, `TelegramApi.kt` | `TelegramApiTest`, `CooldownPolicyTest` + `assembleDebug` |
