# Wetteruhr – 3D Weather Clock Widget

[English](README.md) · **Deutsch**

Homescreen-Widget mit 3D-Flip-Uhr und Wetter für Android 12–17 (native Kotlin-App, optimiert für Pixel-Geräte).
Keine Werbung, kein Tracking, keine Analytics, keine Google-Play-Services.

Inspiriert vom nicht mehr gepflegten Widget „3D Digital Weather Clock“ von Factory Widgets (letztes Update 2015).
Dieses Projekt ist eine eigenständige Neuentwicklung: Es besteht **keine Verbindung** zum Hersteller des Originals,
und es werden weder Code noch Grafiken oder andere Inhalte der Original-App verwendet.

![Klassisch 4×2](docs/preview_classic_4x2.png)

| Dunkel | Hell | Kompakt 4×1 |
|---|---|---|
| ![](docs/preview_dark_4x2.png) | ![](docs/preview_light_4x2.png) | ![](docs/preview_compact_4x1.png) |

| Flach (5×2, ohne Vorhersage) | Groß (4×3) |
|---|---|
| ![](docs/preview_flat_5x2.png) | ![](docs/preview_large_4x3.png) |

Die App ist auf Deutsch und Englisch verfügbar (richtet sich nach der Systemsprache).

## Installation

1. Die APK der neuesten Version unter [Releases](../../releases/latest) herunterladen
   (z. B. `WeatherClock-1.3.1.apk`) und auf dem Telefon öffnen.
   Beim ersten Mal fragt Android, ob der Browser/Dateimanager Apps installieren darf. Das musst du erlauben.
2. Homescreen lange drücken → **Widgets** → **Wetteruhr** → „3D-Wetteruhr“ (Standard 4×2) platzieren.
3. Auf „Tippen: Standort festlegen“ tippen bzw. die App „Wetteruhr“ öffnen. Dort den Standort erlauben oder
   einen Ort manuell suchen.

**Update:** Die neue APK einfach über die installierte Version installieren; Einstellungen und Widgets bleiben erhalten.
Das funktioniert nur, wenn beide APKs mit demselben Schlüssel signiert sind. Alle offiziellen Releases sind es.
Eine selbst gebaute APK (eigener oder Debug-Schlüssel) lässt sich **nicht** über eine offizielle installieren und
umgekehrt – vorher deinstallieren (dabei gehen die Einstellungen verloren).

Update von Versionen vor 1.3.0: Gespeicherte Farben bleiben erhalten; eine geänderte Belegung von „Datum“ oder „Ort“
(bei beiden: „Datum“) geht auf die neue Kopfzeile über, die der Vorhersagezeile auf jeden einzelnen Tag. Wer die
hellgraue Plattform möchte, wählt in den Einstellungen einmal das Design „Klassisch“.

Prüfsumme: Die SHA-256 jeder APK steht in den Release-Notizen und in der angehängten `.sha256`-Datei.
Prüfen mit `sha256sum WeatherClock-<version>.apk`. Alle offiziellen Releases sind mit dem Zertifikat
SHA-256 `c9cf8c8aed4d2ea9fd4b35880e59c5e7e4bcb730b94a7ae8177af4faea7c03b5` signiert
(prüfen mit `apksigner verify --print-certs WeatherClock-<version>.apk`).

Ältere Versionen (vor den automatischen Releases) bleiben in der Git-Historie, z. B.
[1.3.0](https://github.com/DustinHebecker/Clock_Widget/raw/3a66a99d8d63bda090bca198ce1f55e77c17c4b3/dist/WeatherClock-1.3.0.apk)
(SHA-256 `f08c977b0bf3398ed6ee3974b5a07f22d11509ad5ff84287cfa93dac87925449`).

## Funktionen

| Bereich | Umsetzung |
|---|---|
| Uhr | Zwei 3D-Flip-Karten (Stunden/Minuten) füllen die **linke Hälfte** des Widgets und stehen auf einer perspektivischen Plattform (Standard hellgrau), 24-h-Format (12 h optional mit AM/PM). Datumsformat wählbar (kurz, lang, numerisch, ISO). Zeitzone: automatisch (Gerät), Zeitzone des Wetterorts oder fest gewählt. Weicht sie vom Gerät ab, erscheint ein UTC-Abzeichen. |
| Klickbereiche (bis 12) | Stunden, Minuten, **Kopfzeile** (Ort, Wetterlage und Datum zusammen), Wetterbild/Temperatur, **jeder Vorhersagetag einzeln** (Standard: Wetterdetails mit genau diesem Tag aufgeklappt), **untere linke Ecke** (Standard: Systeminfo), **untere rechte Ecke** (Standard: Einstellungen). Die Ecken sind unsichtbare Tippflächen an den Enden der Plattform. Ein gemeinsamer Auswahldialog bietet für jeden Bereich die Widget-Funktionen (Wetterdetails, Systeminfo, Einstellungen, Wecker, Kalender, Wetter aktualisieren, nichts) **und** alle installierten Apps (durchsuchbar) – jede Belegung lässt sich jederzeit wieder auf eine Widget-Funktion zurückstellen. |
| Wetter | Ort, Wetterlage, Temperatur, Tages-Max./-Min., realistisches Wetterbild als breite 3:2-Szene über die **rechte Hälfte** (Wolken mit weichen Rändern, Sonnen-/Mondschein, Regen, Schnee, Gewitter, Nebel; nach Sonnenuntergang Mond statt Sonne), darunter Temperatur mit Max./Min. Vorhersage für 2–6 Tage (Standard 5) über die volle Breite, jeder Tag auf einer eigenen halbtransparenten Kachel (dunkel bei heller Schrift, hell bei dunkler Schrift) – dadurch lesbar auf jedem Hintergrundbild; in den Einstellungen abschaltbar. Bei flacher Skalierung (Höhe < 140 dp oder Höhe < 45 % der Breite) entfällt die Vorhersagezeile automatisch. |
| Extras | nächster Wecker unten rechts auf der Minutenkarte – auf schmalen Karten nur die Uhrzeit; die Ziffern haben Vorrang: auf sehr kleinen Widgets entfallen Mond und Wecker, bevor die Ziffern um mehr als 15 % schrumpfen (bei 12 h hat AM/PM Vorrang vor beiden und darf die Ziffern bis 25 % verkleinern) (standardmäßig nur von der Uhr-App: Erinnerungs-, Routine- oder Schlaf-Apps melden ihre Termine bei Android ebenfalls als „Wecker“; die Einstellungen zeigen, welche App den nächsten gesetzt hat), Mondphase auf der Stundenkarte, Kalenderwoche, Akkustand (optional) |
| Wetterdetails | Tage antippbar für Details (Niederschlag, Wind, UV, Sonnenzeiten), Koordinaten/Höhe/Zeitzone des Wetterorts, Zugang zur Systeminfo, aktuelle Werte (gefühlt, Feuchte, Wind + Richtung, Böen, Luftdruck, Niederschlag, UV), 24-h-Verlauf, 7-Tage-Vorhersage mit Temperaturbalken, Sonnenauf-/-untergang, Tageslänge, verbleibendes Tageslicht, Mondphase, nächster Voll-/Neumond |
| Systeminfo | Akku (Stand, Status, Temperatur, Spannung, Zustand, Ladezyklen), RAM, Speicher, Gerät, Android-Version, Sicherheitspatch, CPU, Temperaturstatus, Netzwerk, Laufzeit |
| Konfiguration | Designs (Klassisch = hellgraue Plattform, Graphit = dunkle Plattform, Dunkel, Hell, Glas, Material You, Eigene), Farben für Karten/Ziffern/Text/Plattform (HSV-Picker + Hex), Hintergrundstil (3D-Plattform/Fläche/keiner), Deckkraft für Plattform und Karten, Schriftgröße 60–160 %, Inhalte ein/aus, °C/°F, Windeinheit, Aktualisierungsintervall. Eine Live-Vorschau zeigt das echte Widget. |
| Standort | automatisch (ungefährer Standort) oder manuell per Ortssuche (Open-Meteo Geocoding) |
| Größe | frei skalierbar, Standard 4×2. Texte und Karten werden für jede Größe berechnet. Unter ca. 100 dp Höhe erscheint ein Kompakt-Layout (Uhr + Wetter in einer Zeile). |

## Akku, Daten, Berechtigungen

* **Uhrzeit und Datum** laufen über `TextClock`. Die Ziffern aktualisiert der Launcher selbst,
  die App wird dafür **nie geweckt**. Es gibt keinen Dienst, der jede Minute läuft.
* **Wetter** wird über den System-`JobScheduler` geladen: periodisch (Standard 60 min, wählbar 30 min–6 h),
  nur mit Netz und gebündelt mit anderen Jobs (Doze-konform). Eine Abfrage sind ca. 1 KB (gzip),
  also rund 25 KB pro Tag.
* Der periodische Wetter-Job existiert nur, solange ein Widget platziert ist.
* Ein einzelner, **nicht weckender** Alarm (`RTC`, Zeitfenster 10 min) zeichnet das Widget zum nächsten Sonnenauf- oder -untergang bzw. um
  Mitternacht neu (Mond/Sonne, Vorhersagetage). Wecker-, Zeitzonen- und Sprachänderungen kommen als System-Broadcasts.
* Berechtigungen:
  * `INTERNET`, `ACCESS_NETWORK_STATE`: Wetterabruf, Netzbedingung des Jobs (ab Android 14 Pflicht)
  * `RECEIVE_BOOT_COMPLETED`: periodischen Job nach Neustart beibehalten
  * `ACCESS_COARSE_LOCATION`: nur bei „automatisch“, wird zur Laufzeit erfragt. Stadtgenauigkeit reicht.
  * `ACCESS_BACKGROUND_LOCATION`: **optional** (Schalter „Standort im Hintergrund aktualisieren“).
    Ohne diese Berechtigung wird der Standort aktualisiert, sobald die App oder die Wetterdetails geöffnet werden.
    Dazwischen gilt die zuletzt bekannte Position.
  * Kein `QUERY_ALL_PACKAGES`. Die App-Auswahl nutzt einen `<queries>`-Block für Launcher-Apps sowie die Standard-Wecker- und -Kalender-App.

## Datenschutz

* Die App hat keine eigenen Server, kein Konto, keine Werbung, kein Tracking und keine Absturzberichte.
* Netzwerkverbindungen gehen ausschließlich an Open-Meteo (`api.open-meteo.com`, `geocoding-api.open-meteo.com`).
  Übertragen werden nur die auf 2 Nachkommastellen (ca. 1 km) gerundeten Koordinaten bzw. der eingegebene Suchbegriff.
  Es gelten die [Nutzungsbedingungen](https://open-meteo.com/en/terms) von Open-Meteo.
* Der Ortsname zu den Koordinaten kommt vom Android-Geocoder des Systems; je nach Gerät kann dieser seinerseits
  einen Dienst des Herstellers bzw. von Google nutzen. Das liegt außerhalb der App.
* Einstellungen und der Wetter-Cache bleiben lokal auf dem Gerät.

Wetterdaten: [Open-Meteo.com](https://open-meteo.com/) (CC BY 4.0), kostenlos und ohne Registrierung.

## Projekt bauen

Voraussetzungen: JDK 17+ (getestet mit 21) und Android SDK mit Plattform `android-37.2`.

```bash
./gradlew --max-workers=2 testDebugUnitTest lintDebug   # Tests + Lint
./gradlew assembleRelease                                # APK: app/build/outputs/apk/release/
```

### Eigene Signatur

Fehlt eine Signaturkonfiguration, wird das Release mit dem Debug-Schlüssel signiert (zum Ausprobieren genügt das).
Für eine eigene, dauerhafte Signatur einen Schlüssel erzeugen und **sicher sichern** – ohne ihn sind keine Updates
über die installierte Version möglich:

```bash
mkdir -p signing
keytool -genkeypair -v -keystore signing/release.keystore -alias weatherclock \
        -keyalg RSA -keysize 4096 -validity 10000
```

Dann `keystore.properties` im Projektwurzelverzeichnis anlegen (Pfad relativ zum Projektwurzelverzeichnis):

```properties
storeFile=signing/release.keystore
storePassword=<Passwort des Keystores>
keyAlias=weatherclock
keyPassword=<Passwort des Schlüssels>
```

Alternativ die Umgebungsvariablen `WC_STORE_FILE`, `WC_STORE_PASSWORD`, `WC_KEY_ALIAS`, `WC_KEY_PASSWORD` setzen
(z. B. in CI). `keystore.properties`, `signing/` und `*.keystore` sind per `.gitignore` ausgeschlossen –
**niemals committen**.

Wichtig: Wer eine Variante veröffentlicht, muss einen eigenen Schlüssel **und** eine eigene `applicationId`
verwenden (in `app/build.gradle.kts`), damit sie nicht mit den offiziellen Releases kollidiert.

### Weitere Befehle

* Live-Test gegen die echte API: `./gradlew testDebugUnitTest -PliveApi`
* Vorschaubilder der Wetterlagen (Showcase) rendern: `./gradlew testDebugUnitTest -Pshowcase` → `app/build/showcase/`
* Die Widget-Vorschaubilder entstehen beim Test `WidgetRendererTest.renderPreviews` in `app/build/previews/`.
* Die Wetterbilder (quadratisch `wx_*`, breite Widget-Szenen `wxw_*`) sind eigene Grafiken: als SVG beschrieben in `tools/weather_art/art.js` und mit `tools/weather_art/render.js` als WebP gerendert (zusammen ~0,9 MB). Die Mondphasen sind Vektorgrafiken aus `tools/generate_icons.py`.
* Die Texte (DE/EN) stehen in `tools/strings_src.py`; neu erzeugen mit `python3 tools/generate_strings.py app/src/main/res`.

### Releases (Maintainer)

Releases baut, signiert und veröffentlicht GitHub Actions (`.github/workflows/release.yml`):

1. `versionCode` und `versionName` in `app/build.gradle.kts` erhöhen (bei Bedarf die README ergänzen).
2. Nach `main` mergen. Gibt es noch keinen Tag `v<versionName>`, führt der Workflow Tests und Lint aus, baut die APK,
   signiert sie mit dem Release-Schlüssel aus den Repository-Secrets, prüft das Signaturzertifikat
   (SHA-256 `c9cf8c8aed4d2ea9fd4b35880e59c5e7e4bcb730b94a7ae8177af4faea7c03b5`) und legt Tag und Release mit
   `WeatherClock-<versionName>.apk` samt SHA-256 an.
3. Pushes ohne Versionsänderung bewirken nichts. Ein fehlgeschlagener Lauf lässt sich über
   *Actions → Release → Run workflow* wiederholen.

Benötigte Repository-Secrets (*Settings → Secrets and variables → Actions*): `SIGNING_KEYSTORE_BASE64` (Keystore
base64-kodiert), `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`. Für Pull Requests aus Forks
stehen Secrets nicht zur Verfügung; der CI-Workflow (`ci.yml`, Tests und Lint) braucht keine.

## Architektur

| | |
|---|---|
| Sprache / UI | Kotlin, Jetpack Compose (Material 3, dynamische Farben) für die App, `RemoteViews` für das Widget |
| SDK | minSdk 31 (Android 12), target/compile 37 (Android 17) |
| Build | Gradle 9.9, AGP 9.5 (eingebautes Kotlin 2.4), R8 mit Ressourcen-Shrinking |
| Abhängigkeiten | nur AndroidX/Compose und kotlinx-coroutines. Netzwerk über `HttpURLConnection`, JSON über `org.json` (Plattform). |

```
app/src/main/java/io/github/hebecked/weatherclock/
├── data/     Settings, Open-Meteo-Client + Parser, Cache, Standort, Mondphase, WMO-Codes
├── widget/   AppWidgetProvider, Renderer (größenabhängige RemoteViews), Klickaktionen, Updater
├── work/     JobScheduler-Planung + JobService
├── system/   Systeminfo-Erfassung, Wecker-Quelle
└── ui/       Einstellungen (= Widget-Konfiguration), Wetterdetails, Systeminfo-Popup
```

Designhinweise:

* Die Lesbarkeit der Texte über dem Hintergrundbild (Ort, Wetterlage, Datum, Temperatur) entsteht ausschließlich über
  einen kräftigen Textschatten – dahinter wird nichts weichgezeichnet oder abgedunkelt. Einzige Ausnahme sind die
  Vorhersage-Kacheln, die als eigene Flächen Teil des Designs sind.
* Flache Größen (rechte Hälfte breiter als 1,6 × Höhe, z. B. Querformat/Foldables): Die Temperatur steht neben statt
  unter der Wetterszene, die Karten dürfen breiter werden (bis 1,65 : 1), die Temperaturspalte bleibt mindestens 64 dp breit.

## Tests

44 JVM/Robolectric-Tests (`./gradlew testDebugUnitTest`): Parser mit echter API-Antwort, Tag/Nacht-Logik, Mondphase,
Einstellungen, Widget-Inflation für alle Designs × Größen × Schriftgrößen × Datumsformate × Zeitzonenmodi,
Layout-Geometrie (Uhr/Wetter je 50 % der Breite, Karten-Seitenverhältnis, Szene füllt die rechte Hälfte,
Ecken-Tippflächen, Vorhersage-Regel, Kontrast der Vorhersage-Kacheln, kein Abschneiden des Textschattens, Klick je
Vorhersagetag, Wecker-Filter, Übernahme alter Klick-Einstellungen; Wecker, Mond und AM/PM verdecken nie die Ziffern
(Pixelprüfung)), Klickziele, Job-Planung, Berechtigungs-Whitelist. Die Live-API-Tests laufen nur mit `-PliveApi`.
Die Testdaten in `app/src/test/resources` sind Antworten der Open-Meteo-API.

## Bekannte Grenzen

* Alle platzierten Widgets teilen sich eine Konfiguration.
* Die Ziffern „klappen“ nicht animiert um. Eine Animation würde minütliche App-Aufrufe erfordern und kostet Akku.
* Der Akkustand im Widget wird nur mit dem Wetterintervall aktualisiert (Android stellt Widgets keine
  Akku-Broadcasts zu). Deshalb ist er standardmäßig aus. Live-Werte zeigt das Systeminfo-Popup.
* Die Mondphase wird mit dem mittleren synodischen Monat berechnet (Abweichung bis ca. ±0,5 Tage).

## Mitwirken

Fehlerberichte, Vorschläge und Pull Requests sind willkommen – siehe [CONTRIBUTING.md](CONTRIBUTING.md).

## Lizenz

Copyright (C) 2026 Dustin Hebecker

Die Wetteruhr ist freie Software unter der **GNU General Public License, Version 3 oder später** (GPL-3.0-or-later):
siehe [LICENSE](LICENSE) und [NOTICE](NOTICE). Kurz gefasst:

* Nutzen, untersuchen, weitergeben und verändern ist erlaubt. Kopien und veränderte Versionen dürfen nur unter der
  GPL-3.0-or-later und zusammen mit ihrem Quellcode weitergegeben werden; Änderungen müssen kenntlich gemacht werden.
* Nach § 7 b) der GPL müssen die Nennung des Ursprungsautors (Dustin Hebecker) und der Hinweis, dass Teile der
  Software mit Unterstützung von KI-Werkzeugen erstellt wurden, erhalten bleiben – im Quellcode und im
  „Info“-Abschnitt der App (Appropriate Legal Notices).
* Eine kommerzielle Nutzung kann die GPL nicht verbieten. Die von der App genutzte kostenlose Open-Meteo-API ist jedoch
  für nicht-kommerzielle Nutzung gedacht; siehe die [Nutzungsbedingungen von Open-Meteo](https://open-meteo.com/en/terms).

Komponenten Dritter (AndroidX, Jetpack Compose, Kotlin, Gradle Wrapper; alle Apache-2.0, kompatibel mit GPLv3) und die
Wetterdaten von Open-Meteo (CC BY 4.0) stehen unter eigenen Lizenzen: siehe [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Haftungsausschluss

Die App wird unentgeltlich und ohne Gewähr bereitgestellt (GPL §§ 15, 16). Die Nutzung erfolgt auf eigenes Risiko.
Für die Richtigkeit, Vollständigkeit und Aktualität der angezeigten Wetterdaten, Uhrzeiten, Wecker- und
Systeminformationen wird keine Gewähr übernommen; sie sind nicht für sicherheitskritische Entscheidungen bestimmt.
Die Haftung ist ausgeschlossen, soweit gesetzlich zulässig; unberührt bleibt die Haftung für Vorsatz und grobe
Fahrlässigkeit (§ 521 BGB), für arglistig verschwiegene Mängel sowie nach zwingenden gesetzlichen Vorschriften,
insbesondere dem Produkthaftungsgesetz.

„3D Digital Weather Clock“ und Factory Widgets sind Namen bzw. Marken ihrer jeweiligen Inhaber; sie werden nur
genannt, um die Inspiration zu beschreiben. Android und Pixel sind Marken von Google LLC.
