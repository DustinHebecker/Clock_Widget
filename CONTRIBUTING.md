# Contributing

Thanks for your interest! Issues and pull requests are welcome, in English or German
(Beiträge und Fehlerberichte gern auch auf Deutsch).

## Reporting bugs

Please include:

* app version (settings → about, or the APK name), device model and Android version, launcher;
* widget size (e.g. 4×2) and the theme/font size in use;
* what you expected and what happened; a screenshot of the widget helps (please crop out anything personal
  such as other apps, notifications or your location).

## Pull requests

1. Keep changes focused; one topic per pull request.
2. Run the checks before submitting – both must pass without new findings:
   ```bash
   ./gradlew --max-workers=2 testDebugUnitTest lintDebug
   ```
   Add or adjust tests for behaviour changes (layout rules are tested in `WidgetRendererTest`).
3. UI texts are maintained in `tools/strings_src.py` (English and German). Do not edit the generated
   `strings.xml` files directly; regenerate them with
   `python3 tools/generate_strings.py app/src/main/res`.
4. Weather artwork is generated from `tools/weather_art/`; moon phases and platform drawables from the Python
   scripts in `tools/`. Change the generator, then regenerate.
5. No new dependencies, network hosts, permissions, trackers or analytics without prior discussion in an issue.
   Privacy (only Open-Meteo, rounded coordinates) and battery behaviour (no minute-by-minute wake-ups) are core goals.
6. Only contribute code and assets you have the right to contribute. Do not copy code, graphics or other content
   from other apps (in particular the original "3D Digital Weather Clock").
7. If you used AI tools for substantial parts of a contribution, please mention it in the pull request.

## Never commit

* `keystore.properties`, the `signing/` folder, `*.keystore` / `*.jks` / `*.p12` files, passwords or API keys;
* built APKs (official APKs are attached to [GitHub Releases](../../releases)).

## License of contributions

This project is licensed under the GNU GPL version 3 or later (see [LICENSE](LICENSE) and [NOTICE](NOTICE)).
By submitting a contribution you agree that it is distributed under GPL-3.0-or-later. New source files start with:

```kotlin
// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.
```

You may add your own copyright line for substantial contributions; do not remove existing notices.
