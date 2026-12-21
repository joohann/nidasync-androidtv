# nidā<sup>sync</sup> for Android TV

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

## Releases

Raise `version` in [`config.json`](config.json), commit, then push the tag `v<version>`:

```sh
git tag v1.7.1 && git push origin v1.7.1
```

The [release workflow](.github/workflows/release.yml) runs the tests, builds the release APK (minified, signed with
the release key from the repository secrets) and publishes it in a GitHub release. The tag must match the version.
Install it with `adb install -r <name>-<version>.apk`. The release key differs from the debug key, so a TV that has
a debug build needs the app removed once before the first release installs.

## License

MIT
