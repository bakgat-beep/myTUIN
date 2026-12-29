# myTUIN

Offline-first Android garden planning, mapping, and botanical recordkeeping app built with Kotlin, Jetpack Compose, Room, Hilt, and MapLibre (inline local style JSON).

## Architecture

- **Offline-first core with optional online data:** Core workflows (gardens, spaces, geometry editing, plant catalog, seasonal guidance, recommendations, activities, observations, soil measurements, problems, experiments, reminders, photos, journaling, harvest analytics, and JSON/CSV import/export) run offline against the local Room database (`schema v37`) and DataStore preferences with zero cloud accounts or AI services. Optional online features are limited to remote/cached raster map basemaps (`GardenMapStyle.kt`, `MapOfflineCacheManager.kt`) and user-consented 7-day Open-Meteo weather forecasts (using rounded coordinates; `soil_moisture_0_to_1cm` is a near-surface model estimate, not root-zone moisture).
- **Layered MVVM:**
  - `domain/` — pure Kotlin models, geometry validation, spacing/capacity calculators (`BedCapacityCalculator`, `SpaceDimensionsResolver`, `PlantSpacingResolver`), recommendation rules, seasonal resolvers, reminder evaluation, harvest analytics, and repository interfaces.
  - `data/` — Room entities, DAOs, migrations (`v1–v37`), backward-compatible built-in seed data (`33` plants, `6` reference `Source` entries, `plant_source` citations, bilingual EN/AF aliases), repositories, DataStore preferences, and the opt-in Open-Meteo client.
  - `platform/` — Android notifications, WorkManager reminder scheduling, and native per-app locale switching (`AppLocaleController` using API 33+ `LocaleManager` with legacy configuration fallback for API 26–32).
  - `ui/` — Jetpack Compose + Material 3 screens, adaptive navigation, interactive map editor, and composable read-only map filters.
- **Localisation:** English (`en`) is canonical for IDs, taxonomy keys, and database values. Afrikaans (`af`) is supported as the primary display localisation target via `values-af/strings.xml`, `res/xml/locales_config.xml`, and bilingual `plant_alias` search entries.

## Prerequisites

- JDK 17
- Android SDK Platform 36 (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`)
- Android Build Tools `36.0.0`

## Build & Verification Commands

Run from the repository root:

```bash
# Formatting & static analysis
./gradlew :app:spotlessCheck :app:detekt

# Auto-format Kotlin & Gradle scripts
./gradlew :app:spotlessApply

# JVM & Robolectric unit/UI tests
./gradlew :app:testDebugUnitTest

# Compile instrumented tests (does not require an emulator)
./gradlew :app:compileDebugAndroidTestKotlin

# Build debug and unsigned release APKs (release checks R8 minification & shrinking)
./gradlew :app:assembleDebug :app:assembleRelease
```

## Signing & Release Configuration

- No signing secrets or production credentials are committed.
- For production release builds, configure signing credentials outside source control (for example via CI environment variables or your local Gradle configuration) rather than committing a keystore or passwords.
- Note: In this workspace, `app/build.gradle.kts` retains the environment-managed `debugConfig` signing block (`$rootDir/debug.keystore`) to preserve build-container APK compatibility; outside this environment, standard AGP debug signing applies if that block is removed.

## Offline Verification & Permissions

- `app/src/main/AndroidManifest.xml` declares `POST_NOTIFICATIONS` (local reminders), `INTERNET` and `ACCESS_NETWORK_STATE` (optional remote raster basemaps & opt-in Open-Meteo weather), and `ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION` (optional user-triggered location lookup).
- `org.maplibre.gl:android-sdk:11.8.7` also merges `ACCESS_WIFI_STATE` and `INTERNET`. Core workflows run entirely offline using MapLibre's inline `LOCAL_STYLE_JSON` fallback when offline or without coordinates.
- `tools/Verify-Offline.ps1` validates manifests against an explicit permission allowlist (Phase 1) and runs `connectedDebugAndroidTest` with connectivity disabled (Phase 2). See `docs/OFFLINE_VERIFICATION.md`.
- **Verification scope:** Automated checks here run on JVM/Robolectric plus APK compilation. Physical-device/emulator testing (`connectedDebugAndroidTest`, `tools/Verify-Offline.ps1`, release APK smoke tests, `aapt2 dump permissions`, TalkBack, and per-app locale switching across OS versions) must be executed separately on target hardware.
- **Additional documentation:** See `docs/` for architecture, database schema, migration strategy, vocabulary definitions, testing strategy, and offline verification details.
