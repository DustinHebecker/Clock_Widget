# Third-party notices

This project contains or uses the following third-party components and data.
Their licenses apply to those parts only. The project itself is licensed under GPL-3.0-or-later (see LICENSE);
the Apache License 2.0 is compatible with GPLv3, so the combined work can be distributed under GPLv3.

## Libraries bundled in the APK

| Component | Copyright | License |
|---|---|---|
| AndroidX Core KTX, Activity Compose, Lifecycle Runtime KTX (`androidx.*`) | The Android Open Source Project | [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) |
| Jetpack Compose UI, Material 3, Material Icons Extended (`androidx.compose.*`) | The Android Open Source Project | [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) |
| Kotlin standard library (`org.jetbrains.kotlin:kotlin-stdlib`) | JetBrains s.r.o. and Kotlin Programming Language contributors | [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) |
| kotlinx.coroutines (`org.jetbrains.kotlinx:kotlinx-coroutines-*`) | JetBrains s.r.o. and contributors | [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) |

The exact versions are listed in `gradle/libs.versions.toml` (transitive dependencies are resolved by Gradle;
`./gradlew :app:dependencies --configuration releaseRuntimeClasspath` prints the full tree).
The Material Icons are Google's Material Design icons, also under the Apache License 2.0.

## Build tooling in this repository

| Component | Files | License |
|---|---|---|
| Gradle Wrapper | `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` | [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0), © Gradle, Inc. and contributors |

Test-only dependencies (JUnit 4 – EPL 1.0, Robolectric – MIT, AndroidX Test – Apache 2.0, kotlinx-coroutines-test –
Apache 2.0) are downloaded at build time and are not part of the repository or the APK.

## Weather data

Weather and geocoding data are provided by [Open-Meteo.com](https://open-meteo.com/) under the
[Creative Commons Attribution 4.0 International (CC BY 4.0)](https://creativecommons.org/licenses/by/4.0/) license.
The app shows this attribution in the settings and weather details (string `attribution`).
Open-Meteo's free API is intended for non-commercial use; see the [Open-Meteo terms](https://open-meteo.com/en/terms).

The test fixtures in `app/src/test/resources/` (`forecast_berlin.json`, `geocoding_muenchen.json`) are responses
from the Open-Meteo API and are likewise covered by CC BY 4.0 (source: Open-Meteo.com; geocoding data:
[GeoNames](https://www.geonames.org/), CC BY 4.0).

## Own artwork

The weather images (`wx_*`, `wxw_*`), the moon phase drawables and the widget graphics were created for this project
(`tools/weather_art/`, `tools/generate_icons.py`, `tools/shelf_paths.py`) and are not third-party content.
No code, images or other assets from the app "3D Digital Weather Clock" by Factory Widgets are used.
