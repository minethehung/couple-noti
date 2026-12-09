# Target Location & Custom Radius (100–1,000 m)

Users pick a geographic coordinate on a no-key OpenFreeMap MapLibre canvas and adjust the geofence radius (100 m to 1,000 m) via slider or custom numeric input, while `HomeScreen` displays live Haversine distance to the target.

## Sub-features

- MapLibre `MapView` picker (`MapPickerScreen.kt`) using `MapConfig.STYLE_URL` (`https://tiles.openfreemap.org/styles/liberty`).
- Custom radius input & slider (`100f..1000f` meters) on both `MapPickerScreen` and `HomeScreen`.
- Live distance calculation via `DistanceUtils.calculateDistance` (Haversine formula).
- Saving a new target location in `AppPreferences.saveTargetLocation` resets `last_notification_timestamp` to `0L` and re-registers the geofence if tracking is active.

## How to get to it (user POV)

1. Launch app (`HomeScreen`) -> tap target/map action to open `MapPickerScreen`.
2. Pan map crosshair to target, choose or type a radius between `100` and `1000` meters, and tap **Save**.
3. Return to `HomeScreen` to inspect coordinates, live distance, and adjust custom radius inline.

## Driving it with `verify.sh`

```bash
bash .agents/skills/verify/scripts/verify.sh test DistanceUtilsTest
bash .agents/skills/verify/scripts/verify.sh build
```

Observable end state:
- `DistanceUtilsTest` passes both `0.0 m` identity and known-coordinate Haversine distance assertions.
- `assembleDebug` compiles all Compose screens (`HomeScreen`, `MapPickerScreen`, `ComingNearTheme`) and produces `app/build/outputs/apk/debug/app-debug.apk`.

## Gotchas

- `MapLibre.getInstance(applicationContext)` **must** be called in `MainActivity.onCreate` before `MapPickerScreen` inflates `MapView`.
- Changing target coordinates must always reset `KEY_LAST_NOTIFICATION_TIMESTAMP` so a previous target's 30-minute cooldown does not block the newly chosen target.
