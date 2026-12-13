# Number Nudge

Sends mental-math questions (addition/subtraction, 2–4 digit numbers, 2–4 numbers per question)
as notifications on a schedule. Expand the notification, tap **Answer**, type the result.
It replies in the same notification: exact / close enough (within your tolerance, default 10%) / wrong,
plus the correct answer.

## Install
Copy `NumberNudge.apk` to the phone and open it (allow "install unknown apps" for your file manager).
Or with USB debugging on: `adb install -r NumberNudge.apk`.

## Build
```
./gradlew testDebugUnitTest assembleDebug
```
Toolchain used here: `E:\Projects\.android-toolchain` (JDK 17, Android SDK 35, Gradle 8.9).
Set `JAVA_HOME` to its `jdk` folder; `local.properties` points at its `sdk` folder.

## Notes
- Alarms are battery-friendly (inexact), so questions may arrive a few minutes late.
- On Xiaomi/Oppo/Vivo/Realme/Samsung, set the app's battery usage to "Unrestricted"
  or questions may stop arriving.
- Replies accept `5243`, `5,243`, `₹5243`, `5.2k`.
