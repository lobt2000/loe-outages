# Design: Fix stale app/widget after schedule-update notification

**Date:** 2026-12-15  
**Status:** Approved

## Problem

After the “Графік ГПВ оновлено” notification, app screens and the Glance widget can still show an older «станом на» time than the notification body.

## Root causes

1. **Widget:** `OutageWidget.provideGlance` captures `cacheFlow.first()` once before `provideContent`. While a Glance session is active, `updateAll()` recomposes only — it does not re-read DataStore — so the widget stays on the snapshot.
2. **Overwrite race:** `RefreshWorker.enqueueNow()` enqueues non-unique one-time work that can overlap the periodic worker. A later finish can write older HTML over a newer cache after the notification already used the newer in-memory `updatedAtText`.

## Solution (Approach A)

1. Observe `cacheFlow` inside `provideContent` via `collectAsState(initial)`.
2. Make one-time refresh unique (`ExistingWorkPolicy.REPLACE`).
3. In `ScheduleRepository.refresh`, only replace schedules when today’s incoming data is newer (by `updatedAt`, else fingerprint); never roll today’s cache backward.
4. Tighten `cacheBustParam` to a 1-minute bucket.
5. Unit-test newer/older/equal schedule replacement rules.

## Out of scope

Push/FCM, notification copy changes, widget visual redesign.

## Done when

Notification time, app «станом на», and widget «станом на» match after a real publish; overlapping refreshes do not roll data back; unit tests pass; debug APK builds.
