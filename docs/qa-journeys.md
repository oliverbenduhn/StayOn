# Automatisierte Geräteabnahme

Die StayOn-Prozesse laufen mit UI Automator in Android einschließlich Schnelleinstellungen und Berechtigungsdialogen. Verwende dedizierte, entsperrte Emulatoren ohne PIN mit frisch installierter Debug-APK. Die Tests verändern Kachel, App-Einstellungen und Benachrichtigungsberechtigung. Die Gerätenamen unten sind Beispiele. Ermittle die tatsächlichen Seriennummern mit `adb devices`.

| Profil | Android | Anzeige |
| --- | --- | --- |
| Kompakt | API 33 | Smartphone im Hochformat, ca. 412 dp breit |
| Breit | API 36 | Breiter Android-Bildschirm, beispielsweise ein Tablet ab 600 dp |

Führe den Block unter [Android-System-UI](testing.md#android-system-ui) je Profil aus. Die visuelle Suite legt PNGs an kritischen Übergängen ab und sichert bei Fehlern zusätzlich die sichtbare UI-Hierarchie. Sie misst die fünf Dauerzeilen gegen 48 dp, prüft die Position einer Zeile vor und nach ihrer Auswahl und gleicht die Sitzungsanzeige mit Start und Ende über die Kachel ab.

Kopiere die Artefakte nach dem Lauf mit derselben Geräte-Seriennummer auf den Host.

```sh
mkdir -p "/tmp/stayon-qa-$serial"
adb -s "$serial" exec-out run-as de.obxy.stayon tar -cf - files/qa |
  tar -xf - -C "/tmp/stayon-qa-$serial"
```

Der Dauer-Flow prüft Auswahl und Persistenz. Den vollständigen Timerablauf und Änderungen während der StayOn-Sitzung deckt weiterhin die [Geräteabnahme](specification.md#abnahme-der-fertigen-apk) ab.

Der App-Wechsel-Test prüft den Bildschirm-Timeout zuerst ohne aktive StayOn-Sitzung in den Android-Einstellungen. Falls Android das Display schon in diesem Kontrolllauf wach hält, legt der Test unter `files/qa/power-timeout.txt` den Zustand der Energieverwaltung zur Diagnose ab. Hält Android dort `UndimDetectorWakeLock`, schalte das Display des Testemulators aus, warte auf den Zustand `Asleep` und entsperre es vor der Wiederholung.
