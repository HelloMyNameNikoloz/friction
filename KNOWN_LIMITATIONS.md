# Preview scope and remaining work

This is an experimental 0.1.0 release. The following limits affect real use.

## Protection

- Android delivers events after a window change. Content can flash before a pause. A delayed or denied launch, service termination, multi-window, PiP, interactive notifications, another profile or an OEM restriction can permit access. A connected service does not guarantee interception. Recovery and emergency apps always take priority. Exclusions are best effort and require OEM validation.
- Only a subset of window transitions is observable. Temporary interruptions can regenerate an expression or leave an unresolved attempt. Home and external-app switching can be ambiguous. A stale task, process death or switching during authorization needs further device testing.
- Secure windows cover the main and intervention Activities in ordinary builds. Cameras, privileged capture, OEM behavior and assistive technologies limit anti-cheating. The screenshot variant permits sample capture and is unsuitable for personal use.
- Strict Mode applies a common Expert check to protected changes. Individual restriction switches, delayed disable, persistent error waits and all anti-tamper cases are unfinished. Android controls remain available. No device management or uninstall blocking.
- The shared pool covers all selected apps. Named groups, alternative exhaustion policies, budget extensions, arbitrary weekday shield schedules, reminder windows, last-minute alerts and distinct lock-on-protected-switch controls remain incomplete. Morning and night policies start switched off. Per-app settings can override global defaults. The default 15-minute cap filters longer custom choices.

## Measurement and history

- Usage means observed foreground time during a granted session. There is no independent UsageStats history. Background time consumes the countdown. Journal totals can lag a minute. Process death can lose the last interval. Cross-day, screen-off, service gaps and late or missing events can affect attribution. Charts associate usage with the opening hour. Missing observations can appear as empty chart cells or low totals.
- Full-day eligibility uses connection checkpoints and stable settings. This cannot prove every foreground change was received. Settings changes can disqualify an entire day. Some period awards are delayed to full-day reconciliation. Window overlap uses authorized spans as a conservative bound. Streaks and comparison history depend on retained raw rows. A permanent independent aggregate archive and progress for every medal are outstanding.
- The estimator needs complete retained days, does not extrapolate partial days and lacks fixed lifetime snapshots, multiple comparison periods and annual projections. Reports currently summarize the current week, month or year. The optional notifications are best effort. Detailed comparison stories, image exports, custom date ranges, full pattern and Time Mirror frequencies, math operation breakdowns and all personal record categories are unfinished.
- Hourly reconciliation and some screens read all retained rows. Scalability, error recovery, migration testing and long-run battery behavior need more work. Export covers attempt records. There is no import.

## Interface and distribution

- English is the most complete language. German, Georgian and Russian include disclosure, onboarding and core labels. Dynamic strings, settings, medal names and criteria, charts, notifications and date conventions still have English content. App language selection uses Android 13+ settings.
- Motion reduction covers chart drawing and error movement. Full screen-reader, high contrast, large-text and adaptive layout audits remain. The widget is one resizable provider with periodic snapshots. Status can lag, including after disconnection. Report and widget interactions, small heatmap targets, navigation restoration, personalized shortcuts, licensing UI and visual polish remain limited.
- The preview uses a test certificate and no store submission. CI runs JVM tests and builds the device suite. Physical verification, complete accessibility declarations, store metadata, full localization and production signing are pending.
