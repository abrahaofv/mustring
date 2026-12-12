<p align="center"><img src="logo.svg" width="128" alt="MustRing"></p>

# MustRing

*When it matters, it rings.*

Small Android app that makes the phone ring loudly when one specific person calls, even if it is on silent or vibrate. It works for regular phone calls and WhatsApp calls.

## What it does

When the configured contact calls:

1. Saves the current ringer mode and volumes.
2. Switches to normal mode, turns off Do Not Disturb (if allowed) and sets the ring and alarm volumes to maximum.
3. Plays the ringtone on the alarm channel, looping, until the call is answered, ends, or 60 seconds pass.
4. Restores the previous mode and volumes.

## How calls are detected

- **Regular calls:** `PHONE_STATE` broadcast; the incoming number is compared to the configured number (last 8 digits).
- **WhatsApp calls:** `NotificationListenerService` watching `com.whatsapp` call notifications; the title is compared to the configured contact name.

## Requirements

- Android 8.0 (API 26) or newer.
- Permissions: phone, call log, notification access, Do Not Disturb access, battery optimization exemption. The app shows each one and a button to grant it.
- On Xiaomi/MIUI/HyperOS: enable autostart, set battery to "No restrictions" and lock the app in recents.

## Build

```
./gradlew assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`. Plain Kotlin, no third-party dependencies. Not published on the Play Store; install the APK directly.
