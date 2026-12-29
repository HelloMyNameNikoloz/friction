# Permissions and recovery

Friction is a wellbeing tool. Android binds a service protected by BIND_ACCESSIBILITY_SERVICE only after the user enables it. Friction discloses local processing before opt-in. The service receives window-state events, uses the package name and does not request window content. It starts a normal secure Activity. Android can delay or deny [background launches](https://developer.android.com/guide/components/activities/secure-bal). No drawing-over-apps permission is requested.

Launcher and Home intent [visibility queries](https://developer.android.com/training/package-visibility/declaring) allow selection and safety exclusions. There is no QUERY_ALL_PACKAGES or [Usage Access](https://developer.android.com/reference/android/app/usage/UsageStatsManager). Observations begin with authorized sessions. There is no retrospective phone history.

[Notification permission](https://developer.android.com/develop/ui/views/notifications/notification-permission) is optional on Android 13+. AndroidX WorkManager contributes wake lock, boot, network state and foreground service declarations. No custom permanent service or [background foreground-service start](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start) is used. Network state cannot send data without INTERNET. An app-specific signature permission protects internal dynamic broadcasts.

## Galaxy S24 Ultra and Pixel setup

1. On Samsung use Settings → Accessibility → Installed apps → Friction. On Pixel check Accessibility → Downloaded apps. Names vary by firmware.
2. If Android marks a private installation restricted, verify the publisher and checksum first. Review App info and the system's restricted settings warning. Respect enterprise or device-owner restrictions. See [Android restricted settings](https://support.google.com/android/answer/12623953).
3. Confirm apps and protection inside Friction. Look for a connected service and recent event under Settings → Protection. Try Practice and separately open a selected nonessential app.
4. If protection drops, check Settings → Battery → Background usage limits on One UI, particularly sleeping or deep sleeping apps. Reconnect Accessibility after changes. Allow extra battery use only if needed.
5. For immediate recovery disable Friction in Android Accessibility, revoke notifications, clear storage or uninstall. Strict Mode cannot prevent these actions. Keep dialers, emergency tools, launchers, Settings and assistive software outside the selection.

## Play preparation

- [ ] Recheck [target SDK policy](https://developer.android.com/google/play/requirements/target-sdk) for the actual submission date.
- [ ] Review the [Accessibility API policy](https://support.google.com/googleplay/android-developer/answer/10964491). Keep isAccessibilityTool false. File the declaration and provide a video of the disclosure, consent, denial path and intervention. Verify narrower APIs cannot support the feature.
- [ ] Publish a privacy policy, audit all merged permissions and dependencies, complete [Data safety](https://support.google.com/googleplay/android-developer/answer/10787469) and submit applicable wellbeing declarations.
- [ ] Review localization, device tests, licenses, release signing and internal testing. Use only a distribution-signed build. Approval is uncertain.
