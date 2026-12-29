# Architecture

One Android application module uses a Hilt application and singleton Store. Room owns attempts, monitoring days and awards. Preferences DataStore owns profile and policy values. Compose collects flows with lifecycle awareness. Navigation Compose handles the top-level graph. The gallery seed is compiled only from src/screenshot.

| File | Responsibility |
|---|---|
| Math.kt | Typed expression tree, exact positive arithmetic, difficulty floors and schedule windows |
| Store.kt | Persistence, transaction boundaries, options and periodic worker |
| Monitor.kt | Window events, screen receiver, coverage, policy and the sole in-memory lease |
| Gate.kt | Secure Activity, transient expression, keypad, session choice |
| Awards.kt | Eligibility, calendar continuity and persisted award decisions |
| Insights.kt, Trends.kt | Journal summaries, charts, gallery and reports |
| Reports.kt, Widget.kt | Optional local notifications and Glance |
| Design.kt, MainActivity.kt, Welcome.kt, Settings.kt | Theme, routes and user controls |

## Intervention transitions

1. Ignore system windows and safety exclusions. Require consent, protection and a selected package. Serialise service actions with a coroutine Mutex.
2. On foreground loss settle elapsedRealtime deltas against the authorized row. A new protected target revokes the old lease. A live matching lease can resume subject to relocking, the date, budget and shield.
3. Full blocking takes precedence over exhausted limits. Otherwise use the strongest active shield, with Block above three, two or one Expert question. Per-app settings override defaults. Shared and individual limits use the smaller remaining balance. Durations must fit in full.
4. Room checks the package for a pending attempt before counting the local date's rows. Reuse its ID and preserve the higher challenge when resuming. Wrong answers mutate the row. Each submission must match the current request object.
5. The final correct answer exposes duration choices. Only a selected, revalidated duration creates a lease. Decline returns to Home. On expiry the user can finish or make another attempt. Process loss revokes the in-memory lease.
6. Relative timers use monotonic time. The event-driven service checks active leases on minute boundaries and at expiry. A separate minute checkpoint maintains coverage while connected. WorkManager periodically reconciles awards, retention, widgets and optional reports. Work is best effort in Doze.

## Persistence changes

Room schema version 1 is tracked under app/schemas. For future changes increment the version, retain schema history, implement migrations and test existing journals before release. No destructive migration fallback. DataStore has string-backed options and is independent of Room transactions.
