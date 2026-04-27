# TouchLock

TouchLock: Lock the screen. Keep it playing.

Android app by fredware that keeps a draggable floating lock button above other apps. Tapping the button adds a transparent overlay that consumes touch input while the underlying video, music, recipe, or other app continues running.

## Behavior

- User grants **Display over other apps** permission.
- Opening the app silently starts the foreground overlay service.
- A draggable floating lock button appears over other apps.
- Tapping the button removes the floating button and adds a transparent touch-blocking overlay.
- Long-press anywhere on the overlay to unlock and restore the floating button.
- Drag the floating button to the bottom trash target to stop the service.
- The foreground notification provides **Unlock** and **Stop** actions.

TouchLock does not pause, inspect, store, or own media playback in the app underneath. It only uses an Android application overlay to catch touches until the user long-presses to unlock.

## Requirements

- Android Studio Narwhal 3 Feature Drop or newer, or the included Gradle wrapper.
- JDK 17.
- Android SDK platform 36.1.
- Device running Android 8.0+.

## Build

```powershell
.\gradlew.bat :app:assembleDebug
```

For release builds, provide signing credentials through environment variables:

```powershell
$env:FREDWARE_TOUCHLOCK_KEYSTORE="D:\keys\touchlock.jks"
$env:FREDWARE_TOUCHLOCK_KEYSTORE_PASSWORD="..."
$env:FREDWARE_TOUCHLOCK_KEY_ALIAS="release"
$env:FREDWARE_TOUCHLOCK_KEY_PASSWORD="..."
.\gradlew.bat :app:assembleRelease
```

Without signing environment variables, Gradle produces an unsigned release APK. With the variables set, it produces a signed release APK. Release outputs are written to `app/build/outputs/apk/release/`.

## Install For Testing

```powershell
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Open the app and grant overlay permission if Android asks. After permission is granted, opening the app starts the floating button and closes immediately.

## Play Store Notes

Package id: `com.fredware.touchlock`.

This app declares:

- `SYSTEM_ALERT_WINDOW` for drawing above other apps and blocking accidental touches.
- `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_SPECIAL_USE` for the persistent user-controlled overlay service.
- `POST_NOTIFICATIONS` for the foreground service notification on Android 13+.

For Google Play review, the foreground service special-use explanation should match the manifest property: a persistent user-controlled overlay button that places and removes a transparent touch-blocking overlay while another app continues running. The store listing and privacy disclosure should also clearly explain why overlay access is required.

## Limitations

Android does not allow ordinary third-party overlays to cover every system surface in all situations, including some secure system screens, lock screens, permission dialogs, and protected content paths. This project uses the supported `TYPE_APPLICATION_OVERLAY` window type.
