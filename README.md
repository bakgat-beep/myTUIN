# myTUIN

Offline-first Android garden planning, mapping, and botanical recordkeeping app built with Kotlin, Jetpack Compose, Room, Hilt, and MapLibre (inline local style JSON).

## Architecture

- **Offline-first & local-only:** Core workflows (gardens, spaces, geometry editing, plant catalog, seasonal guidance, recommendations, activities, observations, soil measurements, problems, experiments, reminders, and JSON/CSV import/export) run against the local Room database (`schema v31`) and DataStore preferences with zero cloud accounts, external APIs, or AI services.
- **Layered MVVM:**
  - `domain/` — pure Kotlin models, geometry validation, spacing/capacity calculators (`BedCapacityCalculator`, `SpaceDimensionsResolver`, `PlantSpacingResolver`), recommendation rules, seasonal resolvers, reminder evaluation, and repository interfaces.
  - `data/` — Room entities, DAOs, migrations (`v1–v31`), backward-compatible built-in seed data (`33` plants, `6` reference `Source` entries, `plant_source` citations, bilingual EN/AF aliases), repositories, and DataStore preferences.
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

# Build debug APK
./gradlew :app:assembleDebug
```

## Signing & Release Configuration

- No signing secrets or production credentials are committed.
- For production release builds, configure signing credentials outside source control (for example via CI environment variables or your local Gradle configuration) rather than committing a keystore or passwords.
- Note: In this workspace, `app/build.gradle.kts` retains the environment-managed `debugConfig` signing block (`$rootDir/debug.keystore`) to preserve build-container APK compatibility; outside this environment, standard AGP debug signing applies if that block is removed.

## Offline Verification & Known Limitations

- `app/src/main/AndroidManifest.xml` declares only `POST_NOTIFICATIONS`.
- **Transitive MapLibre permissions:** `org.maplibre.gl:android-sdk:11.8.7` merges `INTERNET`, `ACCESS_WIFI_STATE`, `ACCESS_COARSE_LOCATION`, and `ACCESS_FINE_LOCATION` into the merged APK manifest even though `GardenShapesCanvas` uses strictly inline `MapLibreStyleConstants.LOCAL_STYLE_JSON` with zero remote tile or style fetches. Removing those merged permissions via `tools:node="remove"` requires on-device MapLibre smoke testing before release; see `docs/OFFLINE_VERIFICATION.md`.
- **Verification scope:** All automated checks here run on JVM/Robolectric plus APK compilation. Physical-device/emulator testing (`connectedDebugAndroidTest`, `tools/Verify-Offline.ps1`, TalkBack, and per-app locale switching across OS versions) must be executed separately on target hardware.
- **Additional documentation:** See `docs/` for architecture, database schema, migration strategy, vocabulary definitions, testing strategy, and offline verification details.
