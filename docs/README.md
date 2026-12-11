# Garden Planner & Manager — Specification & Baseline Package

This package defines the V1 baselines for **myTUIN** (`com.mytuin.gardenplanner`, app version `0.1.0`, Room schema `30`).

## Files

- `PRODUCT_SPECIFICATION.md` — what V1 must do.
- `ARCHITECTURE_PLAN.md` — how the application is structured and the rules that govern it.
- `IMPLEMENTATION_PLAN.md` — the order in which V1 is built and validated.
- `ARCHITECTURE_OVERVIEW.md` — the one-page architecture, ERD/domain model and data flows.

## Consolidation & implementation status

1. The Phase 0 native Android technology choice is authoritative for V1: Kotlin, Jetpack Compose, Room/SQLite, Coroutines/Flow and Android Jetpack (`Hilt`, `DataStore`).
2. V1 capabilities across Phases 0–8 (offline inline MapLibre Garden canvas, spatial history, Plant Library & custom authoring/import/export, sparse cultivar overrides, recurring plans, deterministic recommendations, Inbox, Experiments, and garden backup import/export) are implemented at schema `30`.
3. The conceptual data model, V1 database schema, module architecture, UX/screen specifications, recommendation architecture, import/export strategy, migration strategy, testing strategy and decision log (`DEC-052`–`DEC-054`) remain the detailed supporting specifications beneath these consolidated documents.
4. The architecture remains an offline-first modular monolith with zero network permissions in `AndroidManifest.xml`. Future cloud, weather, community and AI capabilities remain optional extension points, not V1 dependencies.
