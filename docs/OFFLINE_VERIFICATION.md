# Offline verification

**Document:** `docs/OFFLINE_VERIFICATION.md`
**Version:** 0.2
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

### Phase 1 — Structural

Neither `app/src/main/AndroidManifest.xml` nor
`app/src/debug/AndroidManifest.xml` may declare the `INTERNET`
permission. The merged manifest is checked against the manifest merger
blame report (`app/build/outputs/logs/manifest-merger-*-report.txt`):
any unverified or unexpected dependency contributing `INTERNET` fails
Phase 1, while the documented `org.maplibre.gl:android-sdk` transitive
merge (§7) produces a warning instead of hiding the permission.

This check confirms that a future commit has not silently added the
permission to the app's own manifests or pulled it in via a new
dependency's manifest merger.

The Garden map (`GardenShapesCanvas.kt`, `GardenMapStyle.kt`) renders
purely against MapLibre's inline background JSON
(`MapLibreStyleConstants.LOCAL_STYLE_JSON`) and client-side GeoJSON
sources, making zero tile or style network requests.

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
| 2. Open the local database | Every repository test, `GardenDatabaseMigrationTest` (v1–v31), `SeedDataTest` |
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

Phase 1 — structural
  Release manifest declares INTERNET permission: no
  PASS: Release manifest has no INTERNET permission.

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

The release manifest declares `INTERNET`. Most likely cause: a new
dependency's manifest contributes it via manifest merging. Diagnose
with:

```powershell
.\gradlew :app:processReleaseManifest
Get-Content app\build\intermediates\merged_manifest\release\processReleaseManifest\AndroidManifest.xml |
Select-String -Pattern 'INTERNET'
```

If the permission is present, either:
- remove the dependency that requires it;
- exclude the permission via `tools:node="remove"` in the main manifest,
  which requires a decision about whether the dependency's network use
  is acceptable;
- add an explicit decision record.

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

## 7. Known exceptions

### Transitive MapLibre SDK manifest permissions

`app/src/main/AndroidManifest.xml` declares only `POST_NOTIFICATIONS`. However, inspection of the merged manifest (`app/build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml`) confirms that `org.maplibre.gl:android-sdk:11.8.7` transitively merges the following permissions:

- `android.permission.INTERNET`
- `android.permission.ACCESS_WIFI_STATE`
- `android.permission.ACCESS_COARSE_LOCATION`
- `android.permission.ACCESS_FINE_LOCATION`

The Garden map (`GardenShapesCanvas.kt`, `GardenMapStyle.kt`) renders exclusively against inline `MapLibreStyleConstants.LOCAL_STYLE_JSON` and client-side GeoJSON sources, making zero tile or style network requests. Do not strip these transitive permissions with `tools:node="remove"` without verifying on a real device/emulator that MapLibre's native initialization does not throw a `SecurityException` or crash when they are absent.

### Release build APK inspection

Phase 1 in `tools/Verify-Offline.ps1` inspects the source manifest and, when present, the merged manifest. When a production release signing config exists, Phase 1 should also inspect the built release APK via `aapt2 dump permissions`.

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
