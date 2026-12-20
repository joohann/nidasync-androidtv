# nidāsync for Android TV

Shows the **upcoming prayer** full screen on an Android TV, with a live countdown, today's prayer times, the hijri
date and, during Ramadan, a bar with the day, imsak, iftar and a countdown.

Status: fragment 1, **standalone** only (prayer times from Aladhan, places from Open-Meteo). Home Assistant with the
Nida integration follows, signed in with Home Assistant's own login page through a QR code on the TV.

## Requirements

- Android TV 8.0 (API 26) or later

## Use

- First launch: search your place and pick it.
- **OK** opens the settings (place, calculation method), **Back** returns or closes.
- The screen stays on while the app is in front, and drifts a few dp a minute against burn-in.

## Building

Kotlin and Jetpack Compose, Gradle wrapper, JDK 21:

```sh
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

- The name, version and all settings come from [`config.json`](config.json).
- Texts live in `Strings/<lang>.json` (EN is the source, empty values fall back to EN); the build turns them into
  Android string resources. `scripts/i18n.sh` lists missing keys, `scripts/i18n.sh new <lang>` starts a language.
- Debug builds only: `adb shell am start -S -n nl.majikan.nidaconnect/nl.majikan.nidaconnect.tv.ui.MainActivity --es demoTime 2027-02-21T17:26:00`
  shows another moment, for example Ramadan.

## License

MIT
