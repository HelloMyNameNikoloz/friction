# Verification record

Local setup used JDK 21, API 36 compilation, Build Tools 36.0.0 and an isolated API 35 Android emulator. All adb commands targeted the emulator. No personal phone was modified.

| Check | Result |
|---|---|
| Android lint | 0 errors, 42 warnings including update suggestions, compatibility and Compose conventions |
| JVM tests | 57 passed, including 50,000 seeded arithmetic cases across five levels |
| Compose and Room instrumentation | 3 passed |
| Live Clock intervention | 1 passed, including a real one-minute wait |
| Secure capture | Manual adb screenshot of the debug gate was black apart from system navigation |
| Builds | Debug, screenshot, instrumentation, unsigned release APK and unsigned AAB built |
| Preview inspection | apksigner verified v3, aapt confirmed min 28, target 36 and no INTERNET |

The generation suite independently recalculates the tree in Long, checks positive and exact arithmetic, allowed characters and a 16-expression exclusion window. Each medal has a positive and invalid-history case. Additional checks exercise 40 day thresholds, missing records, duplicate dates, DST, changed app sets, absent budgets, short nights, rates and median. These checks do not prove every boundary or solve-time estimate.

In one warm emulator launch, ActivityTaskManager logged Gate start at 06:38:24.080 and display at 06:38:24.186. The latter two timestamps measure 106 ms for the challenge Activity launch portion only. Another launch took 593 ms for that portion. No sustained latency, frame-rate, power or Samsung measurements have been taken.

## Reproduce

Use a fresh disposable emulator with Google Clock installed. Run the following after building both debug APKs. Start with empty app data and English selected.

```sh
export ANDROID_SERIAL=emulator-5554
./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e class dev.friction.DeviceTest dev.friction.test/androidx.test.runner.AndroidJUnitRunner
./scripts/gallery.sh
```

The opt-in InterceptionTest overwrites protection settings on its test installation. Run exclusively on an empty emulator. Start the runner with arguments **-e isolated yes -e class dev.friction.InterceptionTest**. Instrumentation resets service binding. On the isolated emulator re-enable the service after the runner starts. The local run used the emulator's secure accessibility setting three seconds after test launch and removed that test setting afterwards. The app itself cannot grant this access. The test uses Android UiAutomation with other services preserved. It checks decline, wrong-answer regeneration, ID continuity, correct entry, duration selection, return to Clock, expiry and a new extension attempt. The test's transient expression parsing is restricted to the test keypad.

## Physical verification checklist

- [ ] S24 Ultra on current One UI and Pixel, cold start and both refresh rates
- [ ] Accept and decline each permission. Revoke during a challenge. Check Android recovery and uninstall
- [ ] Launch from launcher, recents, notification and deep link. Check duplicate and missing events
- [ ] Switch apps, call, rotate, lock, unlock, force process loss, reboot and test split screen and PiP
- [ ] Check screenshots, recordings, external displays, recents and screen readers
- [ ] Verify budget, absence, expiry, overlap, DST, timezone travel and first unlock windows
- [ ] Test TalkBack, 200% font, Georgian fallback, long German labels and reduced motion
- [ ] Resize widgets. Test notification channels, Doze, report delay and OEM sleep behavior
- [ ] Check exports, retention, full deletion, missing apps and restore after a signed upgrade
- [ ] Measure startup, interception percentiles, CPU, frame timing, database growth and standby drain

## Repeatability

Two full Clock runs passed before the final resource and backup changes. A subsequent run timed out waiting for a correct-answer transition. The test originally matched the first text node for a digit and relied on 100 ms sleeps. It now searches from the keypad end of the layout and waits for each displayed digit. This reduces ambiguity when consecutive digits match. The exact cause of the earlier timeout is unconfirmed. Keep testing rapid keypad input and accessibility focus on hardware.

Another measured API 35 launch logged the Clock start request at 06:48:27.347, the gate start at 06:48:27.509 and its display at 06:48:27.670. That single run took 323 ms from the Clock launch request to the gate display. Android can expose content during this interval. Timing varies by device.
