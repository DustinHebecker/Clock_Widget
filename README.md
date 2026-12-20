# Weather Clock – 3D Weather Clock Widget

**English** · [Deutsch](README.de.md)

Home screen widget with a 3D flip clock and weather for Android 12–17 (native Kotlin app, optimised for Pixel devices).
No ads, no tracking, no analytics, no Google Play services.

Inspired by the no longer maintained widget "3D Digital Weather Clock" by Factory Widgets (last updated 2015).
This project is an independent re-implementation: it is **not affiliated** with the maker of the original, and it
uses no code, graphics or other content from the original app.

![Classic 4×2](docs/preview_classic_4x2.png)

| Dark | Light | Compact 4×1 |
|---|---|---|
| ![](docs/preview_dark_4x2.png) | ![](docs/preview_light_4x2.png) | ![](docs/preview_compact_4x1.png) |

| Flat (5×2, no forecast) | Large (4×3) |
|---|---|
| ![](docs/preview_flat_5x2.png) | ![](docs/preview_large_4x3.png) |

The app UI is available in English and German (follows the system language).

## Installation

1. Download the APK of the latest version from [Releases](../../releases/latest)
   (e.g. `WeatherClock-1.3.1.apk`) and open it on your phone.
   The first time, Android asks whether your browser/file manager may install apps; you have to allow this.
2. Long-press the home screen → **Widgets** → **Weather Clock** → place "3D Weather Clock" (default 4×2).
3. Tap "Tap to set location" or open the "Weather Clock" app. Allow location access there or search for a place manually.

**Updating:** install the new APK over the installed version; settings and widgets are kept.
This only works if both APKs are signed with the same key. All official releases are.
A self-built APK (own or debug key) can **not** be installed over an official one or vice versa –
uninstall first (this loses the settings).

Upgrading from versions before 1.3.0: saved colours are kept; a changed assignment of "date" or "place" (if both:
"date") moves to the new header, that of the forecast row to every single day. If you want the light grey platform,
select the "Classic" theme once in the settings.

Checksum: the SHA-256 of each APK is in its release notes and in the attached `.sha256` file.
Verify with `sha256sum WeatherClock-<version>.apk`. All official releases are signed with the certificate
SHA-256 `c9cf8c8aed4d2ea9fd4b35880e59c5e7e4bcb730b94a7ae8177af4faea7c03b5`
(check with `apksigner verify --print-certs WeatherClock-<version>.apk`).

Older versions (before automatic releases) remain in the Git history, e.g.
[1.3.0](https://github.com/DustinHebecker/Clock_Widget/raw/3a66a99d8d63bda090bca198ce1f55e77c17c4b3/dist/WeatherClock-1.3.0.apk)
(SHA-256 `f08c977b0bf3398ed6ee3974b5a07f22d11509ad5ff84287cfa93dac87925449`).

## Features

| Area | Details |
|---|---|
| Clock | Two 3D flip cards (hours/minutes) fill the **left half** of the widget and stand on a perspective platform (light grey by default). 24 h format (12 h with AM/PM optional). Selectable date format (short, long, numeric, ISO). Time zone: automatic (device), time zone of the weather location, or a fixed zone. If it differs from the device, a UTC badge is shown. |
| Tap areas (up to 12) | Hours, minutes, **header** (place, condition and date), weather image/temperature, **each forecast day separately** (default: weather details with that day expanded), **bottom-left corner** (default: system info), **bottom-right corner** (default: settings). The corners are invisible tap areas at the ends of the platform. One picker offers the widget functions (weather details, system info, settings, alarm, calendar, refresh weather, nothing) **and** all installed apps (searchable); every assignment can be reset to a widget function at any time. |
| Weather | Place, condition, temperature, daily max/min, a realistic weather image as a wide 3:2 scene over the **right half** (soft clouds, sun/moon light, rain, snow, thunderstorm, fog; moon instead of sun after sunset), temperature with max/min below. Forecast for 2–6 days (default 5) across the full width, each day on its own semi-transparent tile (dark for light text, light for dark text), so it stays readable on any wallpaper; can be switched off. On flat sizes (height < 140 dp or height < 45 % of width) the forecast row is dropped automatically. |
| Extras | Next alarm at the bottom right of the minute card (only the time on narrow cards). The digits take priority: on very small widgets the moon and alarm disappear before the digits shrink by more than 15 % (in 12 h mode AM/PM takes priority over both and may shrink the digits by up to 25 %). By default only alarms from the clock app are shown, because reminder, routine or sleep apps also report their events to Android as "alarms"; the settings show which app set the next one. Moon phase on the hour card, calendar week, battery level (optional). |
| Weather details | Tap a day for details (precipitation, wind, UV, sun times); coordinates/elevation/time zone of the location; access to system info; current values (feels like, humidity, wind + direction, gusts, pressure, precipitation, UV); 24 h trend; 7-day forecast with temperature bars; sunrise/sunset, day length, remaining daylight; moon phase, next full/new moon. |
| System info | Battery (level, status, temperature, voltage, health, charge cycles), RAM, storage, device, Android version, security patch, CPU, thermal status, network, uptime. |
| Configuration | Themes (Classic = light grey platform, Graphite = dark platform, Dark, Light, Glass, Material You, Custom), colours for cards/digits/text/platform (HSV picker + hex), background style (3D platform/flat/none), opacity for platform and cards, font size 60–160 %, content on/off, °C/°F, wind unit, refresh interval. A live preview shows the real widget. |
| Location | Automatic (approximate location) or manual via place search (Open-Meteo geocoding). |
| Size | Freely resizable, default 4×2. Text and cards are laid out for every size. Below about 100 dp height a compact layout is used (clock + weather in one row). |

## Battery, data, permissions

* **Time and date** use `TextClock`: the launcher updates the digits itself, the app is **never woken** for it.
  There is no service running every minute.
* **Weather** is loaded via the system `JobScheduler`: periodically (default 60 min, selectable 30 min–6 h),
  only with network and batched with other jobs (Doze-friendly). One request is about 1 KB (gzip), i.e. roughly 25 KB per day.
* The periodic weather job only exists while a widget is placed.
* A single **non-waking** alarm (`RTC`, 10 min window) redraws the widget at the next sunrise/sunset or at midnight
  (moon/sun, forecast days). Alarm, time zone and locale changes arrive as system broadcasts.
* Permissions:
  * `INTERNET`, `ACCESS_NETWORK_STATE`: weather requests, network constraint of the job (required from Android 14)
  * `RECEIVE_BOOT_COMPLETED`: keep the periodic job after a reboot
  * `ACCESS_COARSE_LOCATION`: only for "automatic" location, requested at runtime. City-level accuracy is enough.
  * `ACCESS_BACKGROUND_LOCATION`: **optional** (switch "Update location in background").
    Without it the location is updated whenever the app or the weather details are opened; in between the last known position is used.
  * No `QUERY_ALL_PACKAGES`. The app picker uses a `<queries>` block for launcher apps and the default alarm and calendar apps.

## Privacy

* The app has no servers of its own, no account, no ads, no tracking and no crash reporting.
* Network connections go exclusively to Open-Meteo (`api.open-meteo.com`, `geocoding-api.open-meteo.com`).
  Only coordinates rounded to 2 decimal places (about 1 km) or the entered search term are sent.
  Open-Meteo's [terms](https://open-meteo.com/en/terms) apply.
* The place name for the coordinates comes from the system's Android geocoder; depending on the device, it may in
  turn use a service of the manufacturer or Google. This is outside the app.
* Settings and the weather cache stay local on the device.

Weather data: [Open-Meteo.com](https://open-meteo.com/) (CC BY 4.0), free and without registration.

## Building from source

Requirements: JDK 17+ (tested with 21) and the Android SDK with platform `android-37.2`.

```bash
./gradlew --max-workers=2 testDebugUnitTest lintDebug   # tests + lint
./gradlew assembleRelease                                # APK: app/build/outputs/apk/release/
```

### Your own signing key

Without a signing configuration the release build is signed with the debug key (fine for trying it out).
For a permanent signature of your own, create a key and **back it up safely** – without it you cannot update
an installed version:

```bash
mkdir -p signing
keytool -genkeypair -v -keystore signing/release.keystore -alias weatherclock \
        -keyalg RSA -keysize 4096 -validity 10000
```

Then create `keystore.properties` in the project root (path relative to the project root):

```properties
storeFile=signing/release.keystore
storePassword=<keystore password>
keyAlias=weatherclock
keyPassword=<key password>
```

Alternatively set the environment variables `WC_STORE_FILE`, `WC_STORE_PASSWORD`, `WC_KEY_ALIAS`, `WC_KEY_PASSWORD`
(e.g. in CI). `keystore.properties`, `signing/` and `*.keystore` are excluded via `.gitignore` – **never commit them**.

Important: if you publish a variant, use your own key **and** your own `applicationId` (in `app/build.gradle.kts`)
so it does not clash with the official releases.

### More commands

* Live test against the real API: `./gradlew testDebugUnitTest -PliveApi`
* Render the weather showcase images: `./gradlew testDebugUnitTest -Pshowcase` → `app/build/showcase/`
* The widget preview images are produced by `WidgetRendererTest.renderPreviews` in `app/build/previews/`.
* The weather images (square `wx_*`, wide widget scenes `wxw_*`) are original artwork, described as SVG in
  `tools/weather_art/art.js` and rendered to WebP with `tools/weather_art/render.js` (about 0.9 MB in total).
  The moon phases are vector drawables generated by `tools/generate_icons.py`.
* UI texts (EN/DE) live in `tools/strings_src.py`; regenerate with `python3 tools/generate_strings.py app/src/main/res`.

### Releases (maintainers)

Releases are built, signed and published by GitHub Actions (`.github/workflows/release.yml`):

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts` (and add the changes to the README if needed).
2. Merge to `main`. If no tag `v<versionName>` exists yet, the workflow runs tests and lint, builds the APK, signs it
   with the release key from the repository secrets, checks the signing certificate
   (SHA-256 `c9cf8c8aed4d2ea9fd4b35880e59c5e7e4bcb730b94a7ae8177af4faea7c03b5`) and creates the tag and the release
   with `WeatherClock-<versionName>.apk` and its SHA-256.
3. Pushes without a version change do nothing. A failed run can be repeated via *Actions → Release → Run workflow*.

Required repository secrets (*Settings → Secrets and variables → Actions*): `SIGNING_KEYSTORE_BASE64` (the keystore,
base64-encoded), `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`. Secrets are not available to
pull requests from forks; the CI workflow (`ci.yml`, tests and lint) needs none.

## Architecture

| | |
|---|---|
| Language / UI | Kotlin, Jetpack Compose (Material 3, dynamic colours) for the app, `RemoteViews` for the widget |
| SDK | minSdk 31 (Android 12), target/compile 37 (Android 17) |
| Build | Gradle 9.9, AGP 9.5 (built-in Kotlin 2.4), R8 with resource shrinking |
| Dependencies | Only AndroidX/Compose and kotlinx-coroutines. Networking via `HttpURLConnection`, JSON via `org.json` (platform). |

```
app/src/main/java/io/github/hebecked/weatherclock/
├── data/     settings, Open-Meteo client + parser, cache, location, moon phase, WMO codes
├── widget/   AppWidgetProvider, renderer (size-dependent RemoteViews), click actions, updater
├── work/     JobScheduler scheduling + JobService
├── system/   system info, alarm source
└── ui/       settings (= widget configuration), weather details, system info popup
```

Design notes:

* Readability of text over the wallpaper comes only from a strong text shadow – nothing behind it is blurred or darkened.
  The only exception are the forecast tiles, which are part of the design.
* Flat sizes (right half wider than 1.6 × height, e.g. landscape/foldables): the temperature sits next to the scene
  instead of below it, the cards may get wider (up to 1.65 : 1), and the temperature column stays at least 64 dp wide.

## Tests

44 JVM/Robolectric tests (`./gradlew testDebugUnitTest`): parser with a real API response, day/night logic, moon phase,
settings, widget inflation for all themes × sizes × font sizes × date formats × time zone modes, layout geometry
(clock/weather 50 % each, card aspect ratio, scene fills the right half, corner tap areas, forecast rule, contrast of
forecast tiles, no clipped text shadow, click per forecast day, alarm filter, migration of old click settings;
alarm, moon and AM/PM never cover the digits (pixel check)), click targets, job scheduling, permission whitelist.
The live API tests are skipped unless `-PliveApi` is given. The test fixtures in `app/src/test/resources` are
Open-Meteo API responses.

## Known limitations

* All placed widgets share one configuration.
* The digits do not flip with an animation; that would require waking the app every minute and cost battery.
* The battery level in the widget only updates with the weather interval (Android does not deliver battery broadcasts
  to widgets), so it is off by default. The system info popup shows live values.
* The moon phase is computed from the mean synodic month (error up to about ±0.5 days).

## Contributing

Bug reports, suggestions and pull requests are welcome – see [CONTRIBUTING.md](CONTRIBUTING.md).

## License

Copyright (C) 2026 Dustin Hebecker

Weather Clock is free software under the **GNU General Public License, version 3 or later** (GPL-3.0-or-later):
see [LICENSE](LICENSE) and [NOTICE](NOTICE). In short:

* You may use, study, share and modify it. Copies and modified versions may only be distributed under the
  GPL-3.0-or-later, together with their source code, and modified versions must be marked as changed.
* Under section 7 b) of the GPL, the attribution to the original author (Dustin Hebecker) and the notice
  "Parts of this software were created with the assistance of AI tools." must be preserved – in the source code and in the
  app's "About" section (Appropriate Legal Notices).
* The GPL does not allow forbidding commercial use. Note, however, that the free Open-Meteo API used by the app is
  intended for non-commercial use; see the [Open-Meteo terms](https://open-meteo.com/en/terms).

Third-party components (AndroidX, Jetpack Compose, Kotlin, Gradle Wrapper; all Apache-2.0, which is compatible with
GPLv3) and the Open-Meteo weather data (CC BY 4.0) are under their own licenses:
see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Disclaimer

The app is provided free of charge and without warranty (GPL sections 15 and 16). Use it at your own risk. No guarantee is given for the
correctness, completeness or timeliness of the displayed weather data, times, alarm or system information; they are not
intended for safety-critical decisions. Liability is excluded to the extent permitted by law; liability for intent and
gross negligence (section 521 of the German Civil Code), for fraudulently concealed defects and under mandatory
statutory provisions, in particular product liability law, remains unaffected.

"3D Digital Weather Clock" and Factory Widgets are names or trademarks of their respective owners and are mentioned only
to describe the inspiration. Android and Pixel are trademarks of Google LLC.
