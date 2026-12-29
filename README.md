<div align="center">

# Friction

**Think before you scroll.**

[![Android](https://github.com/HelloMyNameNikoloz/friction/actions/workflows/android.yml/badge.svg)](https://github.com/HelloMyNameNikoloz/friction/actions)
[![Android 9+](https://img.shields.io/badge/Android-9%2B-087C54)](BUILD.md)

[Download preview](https://github.com/HelloMyNameNikoloz/friction/releases) · [Privacy](PRIVACY.md) · [Device setup](PERMISSIONS.md) · [Known limitations](KNOWN_LIMITATIONS.md)

</div>

Friction adds a moment of choice before an Android app opens. Solve a short arithmetic problem, choose how much time you need, or leave with one tap. Each new attempt can raise the difficulty. No account, ads, cloud sync or Internet permission.

**Engineering preview** · Protection depends on Android delivering window events. Use it as a personal cue. It cannot provide security or parental controls.

## Get started

1. Download the signed test APK from [Releases](https://github.com/HelloMyNameNikoloz/friction/releases). Check its SHA-256 against the attached checksums. Install on Android 9 or later.
2. Select apps, adjust the challenge and choose session lengths. No app is protected until you confirm.
3. Read the local monitoring disclosure and opt in. In Android Accessibility, enable Friction, then return and confirm protection. Android may restrict sideloaded services. Review [the permission guide](PERMISSIONS.md) before enabling.
4. Open a selected app. Try **I've changed my mind** first. Then solve the next challenge and select a session. Leave notifications off unless you want a countdown or report.
5. Turn the service off in Android Accessibility at any time.

## What's included

- Five arithmetic levels, global or individual progression, secure keypad and intentional sessions
- Per-app and shared limits, optional strict changes, waking and overnight windows
- Local attempts, observed session time, hourly charts, heatmap and swipeable period summaries
- Fifty medals, monitored-day checks, a resizable widget, JSON and CSV exports
- System, light, dark and OLED themes with six accent choices

## Gallery

These are Android emulator captures from the separate screenshot variant with synthetic history. It displays the real disconnected service state. Only the gallery build allows capture of sample questions. Select an image for full resolution.

| Welcome | Home | Apps |
|:--:|:--:|:--:|
| <img src="docs/screenshots/Welcome-OLED.png" width="246" alt="Welcome OLED"> | <img src="docs/screenshots/Home-OLED.png" width="246" alt="Home OLED"> | <img src="docs/screenshots/Apps-OLED.png" width="246" alt="Apps OLED"> |
| <img src="docs/screenshots/Welcome-Light.png" width="246" alt="Welcome Light"> | <img src="docs/screenshots/Home-Light.png" width="246" alt="Home Light"> | <img src="docs/screenshots/Apps-Light.png" width="246" alt="Apps Light"> |

| Challenge | Sessions | Protection |
|:--:|:--:|:--:|
| <img src="docs/screenshots/Challenge-OLED.png" width="246" alt="Challenge OLED"> | <img src="docs/screenshots/Sessions-OLED.png" width="246" alt="Sessions OLED"> | <img src="docs/screenshots/Protection-OLED.png" width="246" alt="Protection OLED"> |
| <img src="docs/screenshots/Challenge-Light.png" width="246" alt="Challenge Light"> | <img src="docs/screenshots/Sessions-Light.png" width="246" alt="Sessions Light"> | <img src="docs/screenshots/Protection-Light.png" width="246" alt="Protection Light"> |

| Insights | Achievements | Review |
|:--:|:--:|:--:|
| <img src="docs/screenshots/Insights-OLED.png" width="246" alt="Insights OLED"> | <img src="docs/screenshots/Achievements-OLED.png" width="246" alt="Achievements OLED"> | <img src="docs/screenshots/Review-OLED.png" width="246" alt="Review OLED"> |
| <img src="docs/screenshots/Insights-Light.png" width="246" alt="Insights Light"> | <img src="docs/screenshots/Achievements-Light.png" width="246" alt="Achievements Light"> | <img src="docs/screenshots/Review-Light.png" width="246" alt="Review Light"> |

| Settings | Schedule | Health |
|:--:|:--:|:--:|
| <img src="docs/screenshots/Settings-OLED.png" width="246" alt="Settings OLED"> | <img src="docs/screenshots/Schedule-OLED.png" width="246" alt="Schedule OLED"> | <img src="docs/screenshots/Health-OLED.png" width="246" alt="Health OLED"> |
| <img src="docs/screenshots/Settings-Light.png" width="246" alt="Settings Light"> | <img src="docs/screenshots/Schedule-Light.png" width="246" alt="Schedule Light"> | <img src="docs/screenshots/Health-Light.png" width="246" alt="Health Light"> |

| Appearance | Privacy | Personal |
|:--:|:--:|:--:|
| <img src="docs/screenshots/Appearance-OLED.png" width="246" alt="Appearance OLED"> | <img src="docs/screenshots/Privacy-OLED.png" width="246" alt="Privacy OLED"> | <img src="docs/screenshots/Personal-OLED.png" width="246" alt="Personal OLED"> |
| <img src="docs/screenshots/Appearance-Light.png" width="246" alt="Appearance Light"> | <img src="docs/screenshots/Privacy-Light.png" width="246" alt="Privacy Light"> | <img src="docs/screenshots/Personal-Light.png" width="246" alt="Personal Light"> |

## Development

Use JDK 21, SDK 36 and the checked-in wrapper.

```sh
./gradlew testDebugUnitTest assembleDebug
./gradlew assembleRelease bundleRelease
```

[Build and signing](BUILD.md) · [Testing](TESTING.md) · [Architecture](ARCHITECTURE.md) · [Design](DESIGN_SYSTEM.md) · [Awards](ACHIEVEMENTS.md) · [Changes](CHANGELOG.md)
