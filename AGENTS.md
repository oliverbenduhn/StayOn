# Arbeiten an StayOn

Lies für Änderungen am Verhalten die [Spezifikation mit Geräteabnahme](docs/specification.md) und verwende die Begriffe aus dem [Glossar](GLOSSARY.md).

| Änderung | Einstieg |
| --- | --- |
| Einstellungsseite, Texte, Systemdialoge | [`SettingsActivity.kt`](app/src/main/java/de/obxy/stayon/SettingsActivity.kt), [Layout](app/src/main/res/layout/settings.xml), [Strings](app/src/main/res/values/strings.xml) |
| Einstellungen, Standardwerte, Wertebereiche | [`StayOnSettings.kt`](app/src/main/java/de/obxy/stayon/StayOnSettings.kt) und [persistierte Schlüssel](docs/architecture.md#persistierte-einstellungen-und-sitzungszustand) |
| Kachel, Klickreihenfolge, Statusanzeige | [`StayOnTileService.kt`](app/src/main/java/de/obxy/stayon/StayOnTileService.kt) und [Kachelablauf](docs/architecture.md#ablauf-eines-kachelklicks) |
| Timer, WakeLock, Benachrichtigung, Sitzungsende | [`StayOnService.kt`](app/src/main/java/de/obxy/stayon/StayOnService.kt) und [Dienstereignisse](docs/architecture.md#android-schnittstellen-und-ereignisse) |
| Testabdeckung oder Gerätefehler | [Teststrategie](docs/testing.md), [Regressionslauf](docs/regression.md) |
| Android-Komponenten, Berechtigungen, Build oder Release | [Manifest](app/src/main/AndroidManifest.xml), [Gradle-Modul](app/build.gradle.kts) und [Release-Ablauf](docs/operations.md#release-erstellen) |

## Projektvorgaben

- Erhalte Android 13 als Mindestversion und den Offline-Betrieb ohne Internetberechtigung. Das [APK-Prüfskript](scripts/check-apk.sh) prüft beide Verträge und die Signatur. Prüfe bei Änderungen am Dienststart beide Zweige für Android 13 und ab Android 14.
- Halte die Sitzung im Dienst und die Benutzereinstellungen in `StayOnSettings`. Erhalte Preferences-Schlüssel und Typen über Updates oder stelle eine Migration bereit. Verwende die Benachrichtigungsberechtigung für die Anzeige und halte die Bedienung über die Kachel auch ohne diese Berechtigung verfügbar.
- Berechne die Zeitgrenze aus dem ursprünglichen `startedAt` und `SystemClock.elapsedRealtime()`. Bewahre die Ablaufprüfung bei Bildschirmereignissen und Zustandsabfragen. Führe die Sitzungszugriffe auf dem Hauptthread aus. Auch `currentSession()` und `isActive()` können eine abgelaufene Sitzung beenden.
- Entscheide bei eingereihten `ACTION_TOGGLE`-Intents im Dienst anhand des Zustands zum Verarbeitungszeitpunkt. Führe das Aufräumen über `clearSession()` und halte die Kachelaktualisierung daraus asynchron, damit sie bei einer ablaufenden Sitzung nicht in die laufende Zustandsabfrage zurückkehrt.
- Das Gradle-Modul legt Java 17 und die Android-SDK-Versionen fest. Bestehende Konventionen sind native Kotlin-Komponenten, XML-Layouts und englische Standardtexte in `values` und vollständige deutsche Übersetzungen in `values-de`. Android steuert die App-Sprache über `xml/locales_config.xml`. Jede freigegebene Sprache muss alle Texte einschließlich Pluralformen enthalten.

## Prüfen

Führe im **Repository-Stamm** mit eingerichtetem Android SDK aus.

```sh
scripts/check-translations.py
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintRelease
scripts/check-apk.sh app/build/outputs/apk/debug/app-debug.apk
```

Starte die Debug-APK nach dem [Quickstart](README.de.md#lokal-bauen-und-starten). Prüfe jede betroffene Zeile der [Abnahmematrix](docs/specification.md#abnahme-der-fertigen-apk) auf einem passenden Gerät oder Emulator. Halte tatsächlich ausgeführte Prüfungen und offene Geräteprüfungen im Ergebnis fest.
