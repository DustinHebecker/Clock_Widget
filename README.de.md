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

## Installation

1. Die APK der neuesten Version unter [Releases](../../releases/latest) herunterladen
   (z. B. `WeatherClock-1.3.0.apk`) und auf dem Telefon öffnen.
   Beim ersten Mal fragt Android, ob der Browser/Dateimanager Apps installieren darf. Das musst du erlauben.
2. Homescreen lange drücken → **Widgets** → **Wetteruhr** → „3D-Wetteruhr“ (Standard 4×2) platzieren.
3. Auf „Tippen: Standort festlegen“ tippen bzw. die App „Wetteruhr“ öffnen. Dort den Standort erlauben oder
   einen Ort manuell suchen.

**Update:** Die neue APK einfach über die installierte Version installieren; Einstellungen und Widgets bleiben erhalten.
Das funktioniert nur, wenn beide APKs mit demselben Schlüssel signiert sind. Alle offiziellen Releases sind es.
Eine selbst gebaute APK (eigener oder Debug-Schlüssel) lässt sich **nicht** über eine offizielle installieren und
umgekehrt – vorher deinstallieren (dabei gehen die Einstellungen verloren).

Prüfsumme: Zu jedem Release steht die SHA-256 der APK in den Release-Notizen. Prüfen mit
`sha256sum WeatherClock-<version>.apk`.

| Version | SHA-256 |
|---|---|
| 1.3.0 | `f08c977b0bf3398ed6ee3974b5a07f22d11509ad5ff84287cfa93dac87925449` |

## Funktionen

| Bereich | Umsetzung |
|---|---|
| Uhr | Zwei 3D-Flip-Karten (Stunden/Minuten) füllen die **linke Hälfte** des Widgets und stehen auf einer perspektivischen Plattform (Standard hellgrau wie im Original), 24-h-Format (12 h optional mit AM/PM). Datumsformat wählbar (kurz, lang, numerisch, ISO). Zeitzone: automatisch (Gerät), Zeitzone des Wetterorts oder fest gewählt. Weicht sie vom Gerät ab, erscheint ein UTC-Abzeichen. |
| Klickbereiche (bis 12) | Stunden, Minuten, **Kopfzeile** (Ort, Wetterlage und Datum zusammen), Wetterbild/Temperatur, **jeder Vorhersagetag einzeln** (Standard: Wetterdetails mit genau diesem Tag aufgeklappt), **untere linke Ecke** (Standard: Systeminfo), **untere rechte Ecke** (Standard: Einstellungen). Die Ecken sind wie im Original unsichtbare Tippflächen an den Enden der Plattform. Ein gemeinsamer Auswahldialog bietet für jeden Bereich die Widget-Funktionen (Wetterdetails, Systeminfo, Einstellungen, Wecker, Kalender, Wetter aktualisieren, nichts) **und** alle installierten Apps (durchsuchbar) – jede Belegung lässt sich jederzeit wieder auf eine Widget-Funktion zurückstellen. |
| Wetter | Ort, Wetterlage, Temperatur, Tages-Max./-Min., realistisches Wetterbild als breite 3:2-Szene über die **rechte Hälfte** (Wolken mit weichen Rändern, Sonnen-/Mondschein, Regen, Schnee, Gewitter, Nebel; nach Sonnenuntergang Mond statt Sonne), darunter Temperatur mit Max./Min. Vorhersage für 2–6 Tage (Standard 5) über die volle Breite, jeder Tag auf einer eigenen halbtransparenten Kachel (dunkel bei heller Schrift, hell bei dunkler Schrift) – dadurch lesbar auf jedem Hintergrundbild; in den Einstellungen abschaltbar. Bei flacher Skalierung (Höhe < 140 dp oder Höhe < 45 % der Breite) entfällt die Vorhersagezeile automatisch. |
| Extras wie im Original | nächster Wecker unten rechts auf der Minutenkarte – auf schmalen Karten nur die Uhrzeit; die Ziffern haben Vorrang: auf sehr kleinen Widgets entfallen Mond und Wecker, bevor die Ziffern um mehr als 15 % schrumpfen (bei 12 h hat AM/PM Vorrang vor beiden und darf die Ziffern bis 25 % verkleinern) (standardmäßig nur von der Uhr-App: Erinnerungs-, Routine- oder Schlaf-Apps melden ihre Termine bei Android ebenfalls als „Wecker“; die Einstellungen zeigen, welche App den nächsten gesetzt hat), Mondphase auf der Stundenkarte, Kalenderwoche, Akkustand (optional) |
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
  * Kein `QUERY_ALL_PACKAGES`. Die App-Auswahl nutzt einen `<queries>`-Block für Launcher-Apps.
* Daten gehen ausschließlich an `api.open-meteo.com` bzw. `geocoding-api.open-meteo.com`
  (Koordinaten auf 2 Nachkommastellen, also ca. 1 km, gerundet). Die Umrechnung von Koordinaten in einen Ortsnamen erledigt der
  Android-Geocoder des Systems.

Wetterdaten: [Open-Meteo.com](https://open-meteo.com/) (CC BY 4.0), kostenlos und ohne Registrierung.

## Datenschutz

* Die App hat keine eigenen Server, kein Konto, keine Werbung, kein Tracking und keine Absturzberichte.
* Netzwerkverbindungen gehen ausschließlich an Open-Meteo (`api.open-meteo.com`, `geocoding-api.open-meteo.com`).
  Übertragen werden nur die auf 2 Nachkommastellen (ca. 1 km) gerundeten Koordinaten bzw. der eingegebene Suchbegriff.
  Es gelten die [Nutzungsbedingungen](https://open-meteo.com/en/terms) von Open-Meteo.
* Der Ortsname zu den Koordinaten kommt vom Android-Geocoder des Systems; je nach Gerät kann dieser seinerseits
  einen Dienst des Herstellers bzw. von Google nutzen. Das liegt außerhalb der App.
* Einstellungen und der Wetter-Cache bleiben lokal auf dem Gerät.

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
* Lesbarkeit der Texte über dem Hintergrundbild (Ort, Wetterlage, Datum, Temperatur) entsteht ausschließlich über einen kräftigen Textschatten – dahinter wird nichts weichgezeichnet oder abgedunkelt. Einzige Ausnahme sind die Vorhersage-Kacheln, die als eigene Flächen Teil des Designs sind.
* Flache Größen (rechte Hälfte breiter als 1,6 × Höhe, z. B. Querformat/Foldables): Temperatur steht neben statt unter der Wetterszene, die Karten dürfen breiter werden (bis 1,65 : 1), die Temperaturspalte bleibt mindestens 64 dp breit – so bleiben beide Hälften gefüllt.
* Update von älteren Versionen: gespeicherte Farben bleiben erhalten; die geänderte Belegung von „Datum“ oder „Ort“ (bei beiden geändert: „Datum“) geht auf die neue Kopfzeile über, die der Vorhersagezeile auf jeden einzelnen Tag. Wer die neue hellgraue Plattform möchte, wählt in den Einstellungen einmal das Design „Klassisch“.
  Die Texte (DE/EN) kommen aus `tools/strings_src.py` (`python3 tools/generate_strings.py app/src/main/res`).

## Technik

| | |
|---|---|
| Sprache / UI | Kotlin, Jetpack Compose (Material 3, dynamische Farben) für die App, `RemoteViews` für das Widget |
| SDK | minSdk 31 (Android 12), target/compile 37 (Android 17) |
| Build | Gradle 9.9, AGP 9.5 (eingebautes Kotlin 2.4), R8 mit Ressourcen-Shrinking |
| Abhängigkeiten | nur AndroidX/Compose und kotlinx-coroutines. Netzwerk über `HttpURLConnection`, JSON über `org.json` (Plattform). |
| Tests | 44 JVM/Robolectric-Tests: Parser mit echter API-Antwort, Tag/Nacht-Logik, Mondphase, Einstellungen, Widget-Inflation für alle Designs × Größen × Schriftgrößen × Datumsformate × Zeitzonenmodi, Layout-Geometrie (Uhr/Wetter je 50 % der Breite, Karten-Seitenverhältnis, Szene füllt die rechte Hälfte, Ecken-Tippflächen, Vorhersage-Regel, Kontrast der Vorhersage-Kacheln, Kartenschattierung, kein Abschneiden des Textschattens, Plattform als ein Körper ohne Kerben, Klick je Vorhersagetag, Wecker-Filter, Übernahme alter Klick-Einstellungen, Wecker, Mond und AM/PM verdecken nie die Ziffern (Pixelprüfung), Weckertext nie abgeschnitten; Größen bis 700×150 dp, Schriftgrößen 60–160 %, ohne Wecker / mit Wecker in 24 h und 12 h), Klickziele, Job-Planung, Berechtigungs-Whitelist, Live-API |

```
app/src/main/java/io/github/hebecked/weatherclock/
├── data/     Settings, Open-Meteo-Client + Parser, Cache, Standort, Mondphase, WMO-Codes
├── widget/   AppWidgetProvider, Renderer (größenabhängige RemoteViews), Klickaktionen, Updater
├── work/     JobScheduler-Planung + JobService
├── system/   Systeminfo-Erfassung
└── ui/       Einstellungen (= Widget-Konfiguration), Wetterdetails, Systeminfo-Popup
```

## Bekannte Grenzen

* Alle platzierten Widgets teilen sich eine Konfiguration.
* Die Ziffern „klappen“ nicht animiert um. Eine Animation würde minütliche App-Aufrufe erfordern und kostet Akku.
* Der Akkustand im Widget wird nur mit dem Wetterintervall aktualisiert (Android stellt Widgets keine
  Akku-Broadcasts zu). Deshalb ist er standardmäßig aus. Live-Werte zeigt das Systeminfo-Popup.
* Die Mondphase wird mit dem mittleren synodischen Monat berechnet (Abweichung bis ca. ±0,5 Tage).

## Mitwirken

Fehlerberichte, Vorschläge und Pull Requests sind willkommen – siehe [CONTRIBUTING.md](CONTRIBUTING.md).

## Lizenz

*Die Lizenz ist noch nicht festgelegt.* Bis dahin gilt: Alle Rechte vorbehalten, © 2026 Dustin Hebecker.
Der Quellcode ist einsehbar, eine Nutzung, Änderung oder Weitergabe über das gesetzlich Erlaubte hinaus ist
ohne Zustimmung des Autors nicht gestattet.

Komponenten Dritter (AndroidX, Jetpack Compose, Kotlin, Gradle Wrapper) und die Wetterdaten von Open-Meteo
stehen unter eigenen Lizenzen: siehe [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

Teile des Quellcodes und der Dokumentation wurden mit Unterstützung von KI-Werkzeugen erstellt.

## Haftungsausschluss

Die App wird unentgeltlich und ohne Gewähr bereitgestellt. Die Nutzung erfolgt auf eigenes Risiko.
Für die Richtigkeit, Vollständigkeit und Aktualität der angezeigten Wetterdaten, Uhrzeiten, Wecker- und
Systeminformationen wird keine Gewähr übernommen; sie sind nicht für sicherheitskritische Entscheidungen bestimmt.
Die Haftung ist ausgeschlossen, soweit gesetzlich zulässig; unberührt bleibt die Haftung für Vorsatz und grobe
Fahrlässigkeit sowie nach zwingenden gesetzlichen Vorschriften.

„3D Digital Weather Clock“ und Factory Widgets sind Namen bzw. Marken ihrer jeweiligen Inhaber; sie werden nur
genannt, um die Inspiration zu beschreiben. Android und Pixel sind Marken von Google LLC.
