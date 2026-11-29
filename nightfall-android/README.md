# Nightfall — native Android sleep lockdown & cognitive alarm

A local-only Android application designed for an automatic **9:00 PM–5:00 AM** black-clock interval (phone-local time zone), plus configurable challenge-to-dismiss alarms.

## What the first version provides
- Native Kotlin dashboard for lockdown schedule, enable/disable, alarms, challenges and difficulty.
- Permission dashboard for exact alarms, notifications, full-screen alarms, and the optional Accessibility lock-screen overlay.
- Accessibility overlay that covers ordinary apps with a black screen and current time while Nightfall is active. It re-checks every 15 seconds and reacts to system time changes.
- AlarmManager alarm-clock scheduling, rescheduling after reboot, timezone changes and edits.
- Full-screen alarm notifications, foreground ringing service, vibration, and randomized questions (math, number patterns, logic, memory).
- Daily recurring alarms; repeat challenge count (1–5); no snooze.
- No remote server, account, analytics, or cloud dependencies.

## Important limitations
This is an **initial implementation, not a tested security boundary**. Android does not allow an ordinary sideloaded app to take device-owner kiosk control just by requesting permissions. Users can disable Accessibility, enter system settings, reboot, or uninstall. The overlay cannot guarantee it appears on every OEM firmware or above privileged system screens. Emergency calling through the system should remain available; test your phone's emergency SOS behavior **without placing a test emergency call** before enabling overnight restrictions. Do not rely on this app as your only alarm until it has passed real-device tests. Battery optimizations and OEM behavior may interfere.

The clock overlay intentionally has no ordinary exit button. You can disable the Accessibility service in Android Settings if needed. The system emergency calling interface is not managed by this app.

## Build APK
GitHub Actions -> **Build Nightfall APK** -> latest successful run -> **Artifacts** -> `nightfall-debug-apk` -> download ZIP -> extract `app-debug.apk` -> install on your Android device. Sideload only from your own trusted workflow. For production distribution, configure your own signed release key; the workflow outputs a **debug** build.

To compile locally with JDK 17, Android SDK platform 35/build-tools 35 and Gradle 8.10.2:
```bash
gradle :app:assembleDebug
```

## Setup
1. Install APK and launch Nightfall.
2. Grant Android notification and Alarms & reminders access as prompted. Grant full-screen notification access if Android requires it.
3. Enable **Nightfall lock overlay** under **Accessibility > Installed apps**. It is optional for the alarms but necessary for the clock overlay.
4. Set your 9 PM / 5 AM schedule and create test alarms. Test with a one-minute test alarm before use.
5. Review device battery restrictions for this app if alarms do not arrive reliably.
6. Verify real-device behavior across sleep, screen off, restart, power-saving, local time and time-zone changes.

## Structure
- `MainActivity`: native dashboard + settings + permission onboarding
- `NightfallPrefs`: persistent schedule/alarm JSON
- `ScheduleEngine`: Android AlarmManager and timezone-aware next occurrences
- `AlarmReceiver`: alarm and lock-schedule broadcasts
- `NightfallAccessibilityService`: black clock overlay
- `AlarmSoundService`: foreground ringing/vibration
- `RingActivity`: challenge-required dismissal

This app does not request internet permission. Issue reports and improvements welcome in the project branch.
