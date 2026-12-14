# StayOn testen

Die [Spezifikation](specification.md) definiert das erwartete Verhalten. Für eine Regression wird zuerst ein Test geschrieben, der den Fehler über den betroffenen Einstiegspunkt reproduziert. Der Test muss mit dem fehlerhaften Stand scheitern und mit der Korrektur bestehen.

| Ebene | Geprüfter Vertrag |
| --- | --- |
| JVM-Unit-Test | `SessionDeadlineTest` prüft die reine Berechnung der Zeitgrenze für alle Daueroptionen, einschließlich längerer Geräte-Laufzeiten. |
| JVM-Integration mit Robolectric | `StayOnServiceTest` führt den echten Kachel- und Sitzungsdienst mit Android-Simulation aus. Der Test liefert Intents, schaltet die Uhr kontrolliert fort und beobachtet Kachelzustand, WakeLock, Alarm und Benachrichtigung. `StayOnSettingsTest` prüft echte `SharedPreferences` in der Testumgebung, einschließlich vorhandener Schlüssel und Typen. |
| Android-System-UI mit UI Automator | `StayOnJourneyTest` bedient die Einstellungsseite, die Android-Schnelleinstellungen, den Berechtigungsdialog, die Benachrichtigung und das Ein- und Ausschalten des Displays. |
| APK-Prüfung | `scripts/check-apk.sh` verifiziert Signatur, Mindest-API 33 und das Fehlen der Internetberechtigung. |

## JVM und APK

```sh
scripts/check-translations.py
python3 scripts/privacy-pages.py
git diff --exit-code -- docs/privacy/
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintRelease
scripts/check-apk.sh app/build/outputs/apk/debug/app-debug.apk
```

Der JVM-Testbericht liegt unter `app/build/reports/tests/testDebugUnitTest/index.html`. Bei der Einrichtung prüft `TileSetupTest` die einmalige Nachfrage. `StayOnServiceTest` deckt Countdown und Sitzungsende ab. Die beiden Regressionen aus Commit `a81bb9f` betreffen die Verarbeitung zweier eingereihter Kachelklicks sowie die Kachelabfrage bei abgelaufener Sitzung und verspätetem Alarm. Der Test erwartet eine asynchrone Kachelaktualisierung und kontrolliert den Hauptthread ohne Wartezeit. Die Dienststartzweige laufen unter API 33 und 34. Die Android-System-UI-Tests prüfen die Einbindung in Android auf einem laufenden Gerät.

## Android-System-UI

Verwende einen dedizierten, entsperrten AOSP- oder Pixel-Testemulator ohne PIN und ohne vorherige StayOn-Installation. Die einmalige Benachrichtigungsfrage benötigt einen frischen App-Zustand. Der Lauf fügt die Kachel hinzu, verschiebt sie auf die erste Seite der Schnelleinstellungen, ändert StayOn-Einstellungen und bedient die Benachrichtigungsberechtigung. Führe die Tests auf API 33 und einer neueren Android-Version aus. Verwende für die Freigabe zusätzlich das in der Spezifikation genannte Pixel 7 Pro.

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
adb devices
serial=emulator-5554
adb -s "$serial" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$serial" install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s "$serial" shell pm revoke de.obxy.stayon android.permission.POST_NOTIFICATIONS
adb -s "$serial" shell pm clear-permission-flags de.obxy.stayon android.permission.POST_NOTIFICATIONS user-set user-fixed
adb -s "$serial" shell am instrument -w --no-window-animation -e class de.obxy.stayon.StayOnJourneyTest \
  de.obxy.stayon.test/androidx.test.runner.AndroidJUnitRunner
adb -s "$serial" shell am instrument -w --no-window-animation -e class de.obxy.stayon.StayOnVisualAuditTest \
  de.obxy.stayon.test/androidx.test.runner.AndroidJUnitRunner
```

Ersetze `emulator-5554` durch die Seriennummer des gewünschten Testziels. Schließe vorher Android-Einrichtungshinweise. Die Berechtigungsbefehle setzen den Ausgangszustand für den Android-Dialog zurück. Der Runner meldet bei Erfolg `OK (3 tests)` für die Bedienabläufe und `OK (2 tests)` für die visuellen Prüfungen einschließlich des Bildschirm-Timeouts. [Artefakte kopieren](qa-journeys.md#automatisierte-geräteabnahme)

## Bezug zur Geräteabnahme

| Prüffall | Automatisierte Abdeckung | Auf dem Gerät zusätzlich prüfen |
| --- | --- | --- |
| Erstinstallation und Update | Voreinstellungen sowie Kompatibilität der Preference-Schlüssel und -Typen | Manuelle Installation und Update mit zwei signierten Release-APKs |
| Kachel | Hinzufügen über Android, Start und Ende, Zustandswechsel und eingereihte Klicks | Zwei schnelle tatsächliche Tipps auf dem Zielgerät |
| App-Wechsel | Freigabe des WakeLocks und Entfernen der Foreground-Benachrichtigung | Display über den normalen Timeout hinweg in einer anderen App beobachten und Timeout nach Sitzungsende prüfen |
| Power-Taste | Beide Sperrmodi über die System-UI und Ablauf beim Aufwecken in Robolectric | Power-Taste und Entsperren auf dem Zielgerät |
| Timer | Alle fünf Optionen, Ablauf an der Grenze, Verkürzen und Verlängern, Wechsel zu und von Unbegrenzt, verzögerter Alarm | Tatsächlicher Timer und Bildschirmereignisse auf dem Zielgerät |
| Benachrichtigung | Dampfende Tasse als Benachrichtigungssymbol, Aktion ein- und ausblenden, sichtbare Aktion zum Beenden antippen | Darstellung der Tasse auf dem Zielgerät |
| Fehlende Benachrichtigung | Berechtigung verweigern und Sitzung mit der Kachel beenden | Wegwischen der Benachrichtigung, soweit Android dies erlaubt |
| Neustart | `START_NOT_STICKY`, erneutes Einlesen gespeicherter Einstellungen | Gerät bei aktiver Sitzung neu starten und danach Kachel und Einstellungen prüfen |
| Offline-Betrieb | APK enthält keine Internetberechtigung | Bedienung bei deaktivierten Netzverbindungen |

Den [signierten Update-Test](operations.md#neuinstallation-und-update) auf einem eigenen leeren Emulator durchführen. Für den [Freigabebericht](acceptance.md) je Prüffall Android-Version, APK-Version und beobachtetes Ergebnis gemäß [Abnahmematrix](specification.md#abnahme-der-fertigen-apk) erfassen.
