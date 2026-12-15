# Automatisierte Geräteabnahme

Die Tests bedienen StayOn und Android-Systemoberflächen mit UI Automator. Verwende dedizierte, entsperrte Emulatoren ohne PIN mit frisch installierter Debug-APK. Die Tests verändern Kachel, App-Einstellungen und Benachrichtigungsberechtigung. Die Gerätenamen unten sind Beispiele. Ermittle die tatsächlichen Seriennummern mit `adb devices`.

| Profil | Android | Anzeige |
| --- | --- | --- |
| Kompakt | API 33 | Smartphone im Hochformat, ca. 412 dp breit |
| Breit | API 36 | Breiter Android-Bildschirm, beispielsweise ein Tablet ab 600 dp |

Führe den Block unter [Android-System-UI](testing.md#android-system-ui) je Profil aus. Die visuelle Suite legt PNGs an kritischen Übergängen ab und sichert bei Fehlern zusätzlich die sichtbare UI-Hierarchie. Sie misst die fünf Dauerzeilen gegen 48 dp, prüft die Position einer Zeile vor und nach ihrer Auswahl und gleicht die Sitzungsanzeige mit Start und Ende über die Kachel ab.

Kopiere die Artefakte vor einem Zurücksetzen des Testgeräts auf den Host. `serial` enthält dieselbe ADB-Seriennummer wie beim Testlauf. `run-as` greift über die installierte Debug-APK auf das private App-Verzeichnis zu.

```sh
mkdir -p "/tmp/stayon-qa-$serial"
adb -s "$serial" exec-out run-as de.obxy.stayon tar -cf - files/qa |
  tar -xf - -C "/tmp/stayon-qa-$serial"
```

Der Dauer-Flow prüft Auswahl und Persistenz. Den vollständigen Timerablauf und Änderungen während der StayOn-Sitzung deckt weiterhin die [Geräteabnahme](specification.md#abnahme-der-fertigen-apk) ab.

Der App-Wechsel-Test prüft den Bildschirm-Timeout zuerst ohne aktive StayOn-Sitzung in den Android-Einstellungen. Scheitert der Lauf bereits an der erwarteten Anzeige **Aktiv**, prüfe in der gesicherten UI-Hierarchie den Zustand von `session_state` und in [Logcat](operations.md#installation-und-fehlerdiagnose) den Dienststart. In diesem Fall hat der Test die Wachhalteprüfung in der anderen App noch nicht erreicht. Falls Android das Display schon in diesem Kontrolllauf wach hält, legt der Test unter `files/qa/power-timeout.txt` den Zustand der Energieverwaltung zur Diagnose ab. Hält Android dort `UndimDetectorWakeLock`, schalte das Display des Testemulators aus, warte auf den Zustand `Asleep` und entsperre es vor der Wiederholung.
