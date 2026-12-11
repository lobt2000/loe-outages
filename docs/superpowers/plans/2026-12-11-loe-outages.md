# LOE Outages Implementation Plan

> **For agentic workers:** Implement task-by-task. Steps use checkbox syntax.

**Goal:** Android app + Glance widget for Львівобленерго ГПВ schedules from public APIs.

**Architecture:** Single `app` module; Retrofit dual clients; DataStore cache; WorkManager refresh; Glance widget (full-tap, no ↻); ScheduleParser with unit tests.

**Tech Stack:** Kotlin, minSdk 26, targetSdk 35, Compose M3, Glance, OkHttp/Retrofit/kotlinx.serialization, WorkManager, DataStore, java.time Europe/Kyiv.

## Global Constraints

- UI language: Ukrainian
- No refresh icon on widget; tap opens first address details
- Colors per design doc (primary green, outage red/orange)
- Never show false "power on" when parse fails or data stale
- `ignoreUnknownKeys = true`; address API `pagination=false`

## File map

- `app/data/api/` — LoeAddressApi, LoeScheduleApi, DTOs
- `app/data/parse/ScheduleParser.kt` + unit tests
- `app/data/repo/` — AddressRepository, ScheduleRepository
- `app/data/store/` — DataStore
- `app/domain/PowerStatus.kt`
- `app/ui/` — addresses, add, details, settings + theme colors
- `app/widget/` — OutageWidget, Receiver, TimelineBitmap
- `app/work/` — RefreshWorker, WidgetTickScheduler

## Tasks

### Task 1: Gradle scaffold + theme
- [ ] Root/app Gradle, manifest, Application, MainActivity shell, Color/Theme

### Task 2: ScheduleParser (TDD)
- [ ] Failing tests from SPEC §4 → implement parser → green

### Task 3: Domain PowerStatus
- [ ] Tests + «є/немає до», наступне з Interval

### Task 4: APIs + DataStore + repos
- [ ] Retrofit clients, serializers, repositories, group multi-choice

### Task 5: WorkManager refresh
- [ ] Periodic + one-time, discovery 6h, menu_items, updateAll

### Task 6: Compose screens
- [ ] Addresses, Add flow, Details, Settings

### Task 7: Glance widget + tick
- [ ] 2×1 / 4×2 layouts, bitmap timeline, stale states, full-tap

### Task 8: Verify
- [ ] `./gradlew test` + `assembleDebug`
