# Stale Schedule Refresh Fix Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** After a schedule-update notification, app and widget always show the same (latest) «станом на» time and never roll cache backward.

**Architecture:** Live DataStore observation in Glance `provideContent`; unique one-time RefreshWorker; ScheduleRepository only commits newer today’s schedules.

**Tech Stack:** Kotlin, Glance, WorkManager, DataStore, JUnit

## Global Constraints

- Do not commit unless the user asks.
- Keep Ukrainian notification copy unchanged.
- No FCM / push work.

---

### Task 1: ScheduleRepository — reject older today schedules

**Files:**
- Modify: `app/src/main/java/ua/loe/outages/data/repo/ScheduleRepository.kt`
- Create: `app/src/test/java/ua/loe/outages/data/repo/ScheduleRepositoryRefreshTest.kt`
- Modify: `app/src/main/java/ua/loe/outages/data/api/NetworkModule.kt` (`cacheBustParam` → 1-minute bucket)

**Interfaces:**
- Produces: `refresh()` still returns `Result<RefreshOutcome>`; `scheduleChanged` only when today’s fingerprint advances; older `updatedAt` does not overwrite.

- [ ] Extract pure helpers `shouldReplaceSchedules(previousToday, incomingToday): Boolean` and keep `fingerprint` usable from tests (internal/visible).
- [ ] Write failing tests for newer replaces / older keeps / equal → `scheduleChanged` false.
- [ ] Implement replace guard + 1-minute cache bust.
- [ ] Run `./gradlew :app:testDebugUnitTest`

### Task 2: Unique one-time RefreshWorker

**Files:**
- Modify: `app/src/main/java/ua/loe/outages/work/RefreshWorker.kt`

- [ ] Add `UNIQUE_ONCE = "loe_schedule_refresh_once"`.
- [ ] `enqueueNow` → `enqueueUniqueWork(UNIQUE_ONCE, ExistingWorkPolicy.REPLACE, ...)`.

### Task 3: Widget live cache observation

**Files:**
- Modify: `app/src/main/java/ua/loe/outages/widget/OutageWidget.kt`

- [ ] `val initial = store.cacheFlow.first()` then inside `provideContent` `val cache by store.cacheFlow.collectAsState(initial)`.
- [ ] Pass live `cache` into `WidgetContent`; theme from live cache.

### Task 4: Verify + APK

- [ ] `./gradlew :app:testDebugUnitTest :app:assembleDebug`
- [ ] Report APK path.
