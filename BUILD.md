# Build and installation

Android Studio with AGP 8.13.2 support, JDK 21, Android SDK Platform 36 and Build Tools 36.0.0. The wrapper uses Gradle 8.14.3. Kotlin targets JVM 17. Minimum Android API 28. Dependencies resolve from Google Maven and Maven Central. Runtime requires no network.

```sh
git clone https://github.com/HelloMyNameNikoloz/friction.git
cd friction
./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest
./gradlew assembleRelease bundleRelease
adb devices
adb -s SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
```

Set ANDROID_HOME or the untracked local.properties sdk.dir. Android Studio can also open the repository root. Consult the [AGP compatibility table](https://developer.android.com/build/releases/agp-8-13-0-release-notes), [Room releases](https://developer.android.com/jetpack/androidx/releases/room) and [Glance releases](https://developer.android.com/jetpack/androidx/releases/glance) before updating pins.

## Artifacts

| Build | Location | Use |
|---|---|---|
| Debug | app/build/outputs/apk/debug/app-debug.apk | Development |
| Release | app/build/outputs/apk/release/app-release-unsigned.apk | Sign before installation |
| Bundle | app/build/outputs/bundle/release/app-release.aab | Sign with an upload key before submission |
| Gallery | app/build/outputs/apk/screenshot/app-screenshot.apk | Isolated emulator only |

The downloadable preview uses the release configuration with an Android debug certificate. It is an evaluation build. Never adopt the debug key as a distribution identity. Debug builds can be inspected with adb. A differently signed future version requires removing the test install and loses local data. Export first. Exports cannot be reimported.

## Signing for distribution

Use Android Studio **Build → Generate Signed Bundle / APK** with a backed-up key outside the checkout. For command-line APK signing use Build Tools zipalign, then apksigner sign with an external keystore and interactive password entry. Verify with apksigner verify --verbose. Use Android Studio or jarsigner for bundles. Never commit signing files or credentials. Increment versionCode before upgrades. See [Android app signing](https://developer.android.com/studio/publish/app-signing).

Actions builds all three variants, compiles instrumentation tests, runs local tests and stores artifacts. Publishing is manual so production keys stay outside CI. Use gh release create against a reviewed commit with the signed package, checksums and git archive of the tag. Never publish the screenshot APK.
