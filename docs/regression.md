# Regression ab StayOn 2.0

## Prüfumfang

Im Repository-Stamm mit Java 17 und Android SDK ausführen. Für Geräte einen dedizierten, entsperrten AOSP- oder Pixel-Emulator ohne Einrichtungshinweise und ohne PIN verwenden. Der Gerätelauf ersetzt die Debug-APK, löscht ihre Daten und entfernt die StayOn-Kachel. Das Skript lehnt physische Geräte ab.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
scripts/device-regression.sh emulator-5554 quick
```

Der kurze Lauf umfasst die Bildauswahl und die Kernabläufe auf Android 13 und 17. Den Gerätebefehl je Emulator wiederholen. Für den vollständigen Lauf alle Android-Versionen von 13 bis 17 verwenden und die Matrix bei neuen stabilen Hauptversionen ergänzen.

```sh
./gradlew :app:testDebugUnitTest -PfullRegression=true :app:assembleDebug :app:assembleDebugAndroidTest
scripts/device-regression.sh emulator-5554 full
```

Jeder Emulatortest prüft native Dauerzeilen, wählt 30 Minuten, startet über die von Android gebundene Kachel und kontrolliert den gehaltenen WakeLock und den vorgemerkten Sitzungsalarm. Nach dem zweiten Kachelklick müssen beide Einträge verschwunden sein. Fehlende Ausgaben von Android oder des Test-Runners sind Fehler. API 33 führt im vollständigen Lauf außerdem den Android-Kacheldialog, Ablehnung und Erlaubnis, Benachrichtigungsaktion, Entfernen der Kachel, Einstellungswechsel, beide Sperrmodi und den App-Wechsel über den Display-Timeout aus. Diese Systemdialoge und Bedienelemente hängen vom konkreten Systembild ab. Jede Reise beginnt mit eigenen App-Daten.

## Bildvergleich

`ScreenshotTest` rendert den gesamten scrollbaren Inhalt in Robolectric 4.17 mit Android 13, nativer Grafik und angehaltener Uhr. Die Vergleiche laufen auf Linux x86_64 in mdpi. Die Fenstergrößen modellieren verfügbare Fläche. Sie simulieren weder Scharniere noch das Verschieben der Android-Fenstergrenze.

| Vergleich | Fenster in dp | Sprache | Schrift | Modus | Umfang |
| --- | --- | --- | --- | --- | --- |
| first · Erstinstallation | 320 × 480 | EN | 100 % | hell | beide |
| timed · befristete Sitzung im geteilten Fenster | 320 × 360 | DE | 200 % | dunkel | beide |
| ready · eingerichtetes Tablet quer | 960 × 600 | EN | 200 % | dunkel | vollständig |
| unlimited · großes Smartphone | 432 × 920 | DE | 150 % | hell | vollständig |
| denied · Benachrichtigung verweigert, Foldable | 673 × 841 | EN | 200 % | hell | vollständig |
| ended · Sitzungsende quer | 760 × 360 | DE | 100 % | dunkel | vollständig |

Für jedes Profil werden Textkontrast (mindestens 4,5 zu 1), Zielgröße (48 dp, Hauptaktionen 52 dp hoch), Zeilenenden, Auslassungen, Höhe, Überlappungen und horizontale Grenzen geprüft. Die Referenzen enthalten die App ohne Systemleisten. Vorher und Nachher stehen als `NAME-before.png` und `NAME-after.png` unter `app/build/reports/screenshots`. Fehlende Bilder, abweichende Pixel und fehlende oder veraltete Prüfvermerke sperren den Vergleich.

Änderungen in beiden Bildern ansehen. Bei einem Fehler die Ursache korrigieren. Eine gewollte Änderung einzeln lokal mit der SHA-256 des tatsächlich geprüften Nachher-Bilds und einer Begründung übernehmen. Die ersten Referenzen dokumentieren den technischen Ausgangsstand. Die persönliche Designnote und die Freigabe des Pull Requests bleiben gesonderte Schritte.

```sh
sha256sum app/build/reports/screenshots/timed-after.png
scripts/approve-screenshot.sh timed GEPRÜFTE_SHA256 'Begründung der geprüften Änderung'
./gradlew :app:testDebugUnitTest -PfullRegression=true
git diff --stat app/src/test/screenshots
```

PNG und zugehörigen Prüfvermerk zusammen einchecken. CI darf keine Bilder übernehmen. Vor dem Merge jede Änderung im Pull Request ausdrücklich prüfen.

## Ergänzende Nachweise

Die [Gerätematrix](specification.md) und der [Freigabebericht](acceptance.md) bleiben verbindlich. Der automatisierte Lauf ersetzt folgende Prüfungen nur teilweise.

- JVM-Tests prüfen eingereihte Kacheltipps, Ablauf mit simulierter Zeit, Dauerwechsel, verspätete Alarme, Dienstende und alle Endwege. Echte Doppeltipps, das Wachhalten und Aufwecken nach längeren Sperrzeiten sowie verzögerte Zustellung bei Energiesparmodus müssen wegen der Hersteller- und Zeitabhängigkeit zusätzlich auf dem Pixel 7 Pro unter Android 17 beobachtet werden.
- Berechtigungsentzug im laufenden Betrieb, Wegwischen der Benachrichtigung, Prozessende, Geräte-Neustart, Offline-Betrieb im Flugmodus und Kachelzustand danach am signierten Kandidaten prüfen. Android verwaltet diese Zustände außerhalb des Testprozesses. Erstinstallation und Update von 1.1.3 separat mit [lokaler Signatur](operations.md) durchführen.
- Split-Screen tatsächlich ändern, Fokus, TalkBack, Tastatur, Switch Access, Bedienung ohne Farbe, Bewegung oder Vibration, Haptik und Animationen am Gerät prüfen. Statische Bilder belegen weder ein erreichbares Fokusziel noch eine korrekte Ansage. Weitere physische Geräte sind freiwillig. Offene Pflichtfälle bleiben im Bericht ausdrücklich ungeprüft.

## GitHub Actions

[StayOn regression](../.github/workflows/regression.yml) führt die Basisprüfungen für jeden Branch-Push und Pull Request aus, einschließlich Dokumentationsänderungen. Der erste Tag jedes Monats, ein manueller Start und Versions-Tags im Format `vX.Y.Z` lösen die vollständige Regression aus. Am 8., 15. und 22. jedes Monats prüft der Workflow zusätzlich den stabilen SDK-Kanal. Sobald eine weitere stabile Hauptversion verfügbar ist, startet auch dieser Lauf die vollständige Regression mit der erweiterten Matrix. Fehlt ein erforderliches Systembild, bleibt die Prüfung rot.

Die Jobs verwenden öffentliche Standardrunner mit Ubuntu 24.04, ausschließlich Leserechte für den Quellcode und keinen Release-Schlüssel. Vor der Einrichtung wurden der öffentliche Projektstatus, aktivierte Actions, 10 GB Cachelimit und ein leerer Artefaktspeicher geprüft. Der Hostjob nutzt den Gradle-Cache von `setup-java` für Abhängigkeiten und Wrapper innerhalb dieses Limits. Die Gerätejobs verwenden die übertragenen APKs. Gradle und Robolectric beziehen Maven-Central-Abhängigkeiten über den Google-Spiegel. Das Google-Repository für Android-Artefakte bleibt separat. Die Debug-APKs stehen den Gerätejobs einen Tag zur Verfügung. Berichte, Fehlerprotokolle und Bildvergleiche bleiben 14 Tage verfügbar. Vor einer Änderung der Sichtbarkeit oder Runner die Kosten erneut prüfen.

Der Job **Regression result** verlangt erfolgreiche Host- und Geräteprüfungen. Als Pflichtprüfung im Branchschutz auswählen. Schon ein fehlgeschlagener Matrixeintrag blockiert den erfolgreichen Abschluss. Bei erkannten technischen Störungen wie Verbindungsabbrüchen, einem nicht erreichbaren Emulator oder einem ausgefallenen Gradle-Daemon wird der betroffene Befehl einmal wiederholt. Beide Versuche bleiben im Protokoll. Prüffehler untersuchen, bevor neue Referenzen bestätigt werden.

Die Jobübersichten enthalten die einzelnen Testfälle. Für eine Veröffentlichung den bereinigten [Freigabebericht](acceptance.md) dauerhaft mit den Release-Unterlagen sichern. Lokal lassen sich die Regeln mit `python3 scripts/test_ci.py` und die Workflow-Datei mit `actionlint .github/workflows/regression.yml` prüfen.
