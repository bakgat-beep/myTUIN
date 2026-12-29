# Offline verification

**Document:** `docs/OFFLINE_VERIFICATION.md`
**Version:** 0.3
**Status:** Active specification
**Last updated:** December 2026

---

## 1. Purpose

Proves that myTUIN operates without network connectivity.

`PHASE_0_PROJECT_FOUNDATION.md` §19 requires six operations to work
offline. §30 item 23 requires the verification to be documented and
reproducible, "not an informal manual check". §31 requires that a
second developer can repeat it without verbal instruction.

---

## 2. Two phases

Offline capability is verified in two distinct phases. Each proves
something the other cannot.

### Phase 1 — Structural (permission allowlist)

Source manifests (`app/src/main/AndroidManifest.xml`, `app/src/debug/AndroidManifest.xml`)
and the merged manifest are checked against an explicit permission allowlist that
separates three network postures:

1. **Core functionality (offline-required):** Gardens, growing spaces, geometry
   editing, plant catalog, recommendations, activities, observations, soil
   measurements, problems, experiments, reminders, photos, journaling, harvest
   analytics, and JSON/CSV backup/export never require connectivity.
2. **Optional online features:** The Garden map (`GardenMapStyle.kt`,
   `MapOfflineCacheManager.kt`) loads remote raster basemap tiles (satellite
   by default when garden coordinates are configured) on top of the inline
   offline background style (`MapLibreStyleConstants.LOCAL_STYLE_JSON`).
3. **Explicit user-consented network operations:** Opt-in 7-day weather
   forecasts (`OpenMeteoWeatherClient.kt`) transmit only rounded garden
   coordinates when the user enables weather in Settings. Optional location
   lookup uses `ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION` when invoked.

Any unapproved permission in source or merged manifests, or any undocumented
dependency adding `INTERNET` beyond `org.maplibre.gl:android-sdk`, fails
Phase 1.

### Phase 2 — Behavioural

The instrumented test suite must pass with the device offline.

Every instrumented test that exercises a repository, a DAO, a
migration, or a UI component runs against local storage. If any of them
attempted a network call, disabling connectivity would make it fail.

Neither phase is sufficient alone. A structural pass without a
behavioural pass would allow an app that has `INTERNET` enabled by some
future dependency. A behavioural pass without a structural pass would
allow an app that happens to work offline today but could be changed to
require connectivity tomorrow without any test noticing.

---

## 3. What is verified

`PHASE_0_PROJECT_FOUNDATION.md` §19 requires six operations.

| §19 requirement | Exercised by |
| --- | --- |
| 1. Launch without network access | App install and launch via `connectedDebugAndroidTest` |
| 2. Open the local database | Every repository test, `GardenDatabaseMigrationTest` / `Migration35To36Test` / `Migration36To37Test` (v1–v37), `SeedDataTest` |
| 3. Read local data | `PlantRepositoryTest`, `GardenRepositoryTest`, `GrowingSpaceRepositoryTest`, `GrowingSpaceHistoryRepositoryTest`, `SpatialObjectRepositoryTest`, `PlanRepositoryTest`, `SoilRecordRepositoryTest`, `RecommendationRepositoryTest`, and sibling repository tests |
| 4. Create local data | Insert paths across all 28 repository test suites, including `PlantKnowledgeWriteRepositoryTest` and `PlantRoundTripTest` |
| 5. Update local data | `GardenRepositoryTest`, `GrowingSpaceHistoryRepositoryTest`, `SpatialObjectHistoryRepositoryTest`, `GrowingSpaceFieldsUpdateRepositoryTest`, `PlantInstanceHistoryRepositoryTest` |
| 6. Display local data | `VerticalSliceTest` (instrumented end-to-end) and Robolectric Compose UI CUJ suites (`CoreShellAndGardenUiCujTest`, `GardenMapFallbackUiTest`, `PlantsUiCujTest`, `PlannerUiCujTest`, `InboxScreenRobolectricTest`, `SettingsScreensRobolectricTest`) |

`TESTING_STRATEGY.md` §43 names further V1 operations — Quick Add,
activities, observations, measurements, harvests, losses, planning,
recommendations, search, filtering, experiments, Inbox, and offline
JSON/CSV plant pack import/export. Those features are now implemented
and covered offline by the JVM/Robolectric CUJ suite (`testDebugUnitTest`)
as well as the instrumented suite (`connectedDebugAndroidTest`).

---

## 4. How to run

From the project root:

`.\tools\Verify-Offline.ps1`

The script performs both phases in sequence and prints a pass or fail
for each. It restores the device's network state when it finishes,
including on failure.

### Prerequisites

- An Android emulator or device connected via `adb devices`.
- The device is not already in airplane mode when the script starts, or
  the script records that it was and leaves it that way.
- `adb` is on `PATH`, or `-AdbPath` is supplied.

### Flags

| Flag | Effect |
| --- | --- |
| `-SkipStructural` | Skip Phase 1 |
| `-SkipBehavioural` | Skip Phase 2 |
| `-AdbPath <path>` | Use a specific adb executable |

Both phases are run by default.

---

## 5. Expected result

```text
Device: emulator-5554
Prior network state: airplane_mode=0 wifi=1 data=1

Phase 1 - structural (permission allowlist)
  Source manifest permissions: android.permission.ACCESS_COARSE_LOCATION, android.permission.ACCESS_FINE_LOCATION, android.permission.ACCESS_NETWORK_STATE, android.permission.INTERNET, android.permission.POST_NOTIFICATIONS
  Posture: core workflows offline-only; INTERNET used only for optional raster basemaps & opt-in weather.
  PASS: All source and merged permissions match the documented offline-first / optional-online allowlist.

Phase 2 — behavioural
  Disabling connectivity...
  Connectivity method: cmd connectivity airplane-mode
  Verifying connectivity is off...
    airplane_mode=1 wifi=0 data=0
  Running connectedDebugAndroidTest...
  PASS: All instrumented tests passed offline.

Restoring network state...
  airplane_mode=0 wifi=1 data=1
  confirmed

Both phases passed.
```

---

## 6. When a phase fails

### Phase 1 fails

An unapproved permission was added to a source or merged manifest, or an
undocumented dependency contributed `INTERNET`. Diagnose with:

```powershell
.\gradlew :app:processReleaseManifest
Get-Content app\build\intermediates\merged_manifest\release\processReleaseManifest\AndroidManifest.xml |
Select-String -Pattern 'uses-permission'
```

If an unexpected permission is present, either:
- remove the dependency that requires it;
- exclude the permission via `tools:node="remove"` in the main manifest after
  confirming the dependency behaves safely without it;
- update the allowlist and document the reason in §7.

This phase failing is not a bug in the verification. It is the
verification catching a change.

### Phase 2 fails

An instrumented test failed with the device offline. The failing test
names itself. Diagnose by:

1. Reading the test output. If the failure is a network exception or a
   timeout, the test requires connectivity and should not.
2. Running the same test with the device online to confirm it passes.
   If it fails online too, the failure is unrelated to offline
   operation.

---

## 7. Declared permissions and optional online features

### Source manifest permissions

`app/src/main/AndroidManifest.xml` explicitly declares:

- `android.permission.POST_NOTIFICATIONS` — local task reminders (offline).
- `android.permission.INTERNET` and `android.permission.ACCESS_NETWORK_STATE` — optional remote raster basemaps (`GardenMapStyle.kt` / `MapOfflineCacheManager.kt`) and explicitly user-consented Open-Meteo weather forecasts (`OpenMeteoWeatherClient.kt`).
- `android.permission.ACCESS_COARSE_LOCATION` and `android.permission.ACCESS_FINE_LOCATION` — optional user-triggered location lookup.

Additionally, `org.maplibre.gl:android-sdk:11.8.7` merges `ACCESS_WIFI_STATE` and `INTERNET`, and AndroidX WorkManager/Core may merge `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, and `FOREGROUND_SERVICE`.

### Weather data scope note

When Open-Meteo weather is enabled by the user, `soil_moisture_0_to_1cm` is a near-surface (0–1 cm) model estimate rather than root-zone soil moisture, and missing precipitation fields are preserved as `null` rather than coerced to `0`.

### Release build APK inspection

Phase 1 in `tools/Verify-Offline.ps1` inspects the source manifest and, when present, the merged manifest. CI also builds `:app:assembleRelease` (unsigned) to verify R8 minification and resource shrinking; on release hardware, also inspect the built APK via `aapt2 dump permissions`.

---

## 8. Relationship to other documents

- `PHASE_0_PROJECT_FOUNDATION.md` §19, §30 item 23, §31 (Offline)
- `TESTING_STRATEGY.md` §43, §66
- `V1_TECHNICAL_ARCHITECTURE.md` §50, §52
- `CORE_ARCHITECTURE.md` §55
- `V1_SCOPE.md` §48
- `CONTRIBUTION_AND_DEVELOPMENT_GUIDELINES.md` §99
- `docs/DEVELOPMENT_WORKFLOW.md` — where this procedure sits in the
  broader workflow

---

## 9. What this procedure does not prove

- That the app behaves correctly with a captive-portal network (one
  that accepts a connection but blocks traffic). Only air-gapped
  offline is tested.
- That the app behaves correctly when connectivity is lost mid-operation.
  Tests run entirely offline; they do not transition between states.
- That the app does not attempt network access that fails silently. A
  library could attempt a fetch, catch the exception, and continue. The
  structural check is the guarantee against this, not the behavioural
  check.
- That the app works on a device with no SIM and no Wi-Fi hardware.
  Emulators and typical test devices have both.
