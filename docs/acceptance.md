# Leistung und Freigabebericht

[Stand der Abnahme von StayOn 2.0.0 und persönliche Prüfung](acceptance-2.0.md)

Grundlage sind die Beschlüsse zu [Geräten](https://github.com/oliverbenduhn/StayOn/issues/20), [Leistung](https://github.com/oliverbenduhn/StayOn/issues/21), [Pflichtprüfungen](https://github.com/oliverbenduhn/StayOn/issues/22) und [Bewertung](https://github.com/oliverbenduhn/StayOn/issues/28). Alle Befunde gehören zur selben [lokal signierten APK](operations.md). Das Archiv bleibt außerhalb des Repositorys. Python 3.10+ genügt für den Bericht, die Messung braucht zusätzlich ADB.

```sh
# ARCHIVE auf das lokale Versionsverzeichnis und SERIAL auf das Pixel setzen
VERSION=2.0.0
APK="$ARCHIVE/StayOn-$VERSION.apk"
# Nur beim Anlegen ausführen, vorhandene Eingaben schützen
(set -C; scripts/acceptance.py template "$APK" "$VERSION" > "$ARCHIVE/acceptance.json")
scripts/measure.py "$SERIAL" "$APK" > "$ARCHIVE/measurements.json"
```

## Pixel 7 Pro unter Android 17

Kandidaten installieren, Einrichtung abschließen, Kachel sichtbar platzieren, Sitzung beenden und Pixel entsperren. Während der Messung das Gerät unberührt lassen. Das Skript kontrolliert vor und nach dem Lauf die installierte APK, beendet den inaktiven App-Prozess für Kaltstarts und schaltet die Sitzung über die gebundene Kachel ein und aus. Es installiert nichts und setzt weder Einstellungen noch App-Daten zurück. Nach einem Abbruch den Sitzungszustand kontrollieren.

- [1.1.3](https://github.com/oliverbenduhn/StayOn/issues/31#issuecomment-7696468842) lief mit Build CP4A.261205.008.B2, 120 s Timeout, automatischer Helligkeit (15), 115 % Schrift, ohne Energiesparmodus oder Wachhalten beim Laden und mit Haptik und Benachrichtigungen. Abweichungen in `pixel.limitations` protokollieren. Die Rohmessung enthält Build und relevante Systemwerte.
- Ein Vorlauf, dann fünf bestätigte Prozesskaltstarts mit `am start -S -W` und `TotalTime`. Als auffällig gilt bereits ein Einzelwert ab 250 ms. Die zweite Reihe bleibt separat. Ein Median ab 500 ms in einer der Reihen sperrt die Freigabe. Drei TOTAL-PSS-Stichproben je Zustand mit 0,6 s Pause bei sichtbaren Einstellungen. Werte ab 90 MiB nachprüfen, ab 100 MiB die Ursache im Nachweis für `memory` dokumentieren.
- Während der Sitzung drei CPU-Stichproben über jeweils rund zwei Sekunden auf dem Startbildschirm. Die Prozesszeit wird in Prozent eines Kerns angegeben. Werte im Nachweis für `cpu` auf unnötige Dauerlast bewerten. Der JobScheduler-Schnappschuss nach Sitzungsende ergänzt die Prüfung auf periodische Hintergrundaufgaben unter `idle-jobs`. Keine Verbrauchsschätzung aus Displayzeit oder WakeLock ableiten. Auffälligkeiten getrennt für App und Display untersuchen.
- Den subjektiven Vergleich mit „gut“ für 1.1.3 unter `response` und `haptics` erfassen. Der Kachelbefehl erlaubt keine zuverlässige Zuordnung zwischen Berührung und Bildwechsel. Das 100-ms-Ziel bleibt ungemessen.

## Eingaben und Nachweise

Die Vorlage in `acceptance.json` enthält alle Pflichtprüfungen in `required` und freiwillige Geräte in `optional`. Weitere stabile Android-Versionen als `emulator-N` ergänzen. Für jeden Fall `status` auf `open`, `pass` oder `fail` setzen. Bei einem Ergebnis zusätzlich `device` (Modell, Emulatorprofil oder CI-Runner), `android` (Hauptversion als Text oder „–“ bei Hosttests), `limitations` und `evidence` (relativer Pfad zu einem nicht leeren Beleg im Archiv) ausfüllen. Die Belege müssen den geprüften Stand und das tatsächliche Ergebnis nachvollziehbar machen. Ein gemeinsames Protokoll darf mehrere Fälle abdecken. Der Bericht bildet die SHA-256 der Belege ab. Die inhaltliche Zuordnung erfolgt bei der Abnahme. Für `release-files` die lokalen Unterlagen prüfen. Den Abgleich mit dem GitHub-Entwurf separat nach dessen Erstellung durchführen.

- `design` ist die persönliche Note des Projektinhabers. Für 2.0.0 hat der Projektinhaber die Erstversuche mit Freiwilligen auf nach der Veröffentlichung verschoben. Bis dahin bleibt `first-use` offen und `first_use_seconds` leer. Die Einzelzeiten der freiwilligen Erstversuche gehören in `first_use_seconds`. Vom App-Symbol bis zur tatsächlich laufenden Sitzung messen. Bei Überschreitung von 15 s die Ursache im Beleg zu `first-use` dokumentieren.
- `findings` enthält je Einschränkung einen Eintrag. Beispiel für das Datenformat
  ```json
  {"id":"F1","area":"Design","severity":"minor","reason":"Uneinheitlicher Abstand","evidence":"review.md"}
  ```
  Bereichsnamen exakt wie im Bericht verwenden. `minor` kostet einen Punkt, `major` zwei. `critical` sperrt immer, auch auf freiwilligen Geräten. Alle [Ausschlussgründe](https://github.com/oliverbenduhn/StayOn/issues/28#issuecomment-7699276409) einschließlich störender Verzögerungen und reproduzierbarer Lecks als kritisch erfassen. Offene Pflichtprüfungen sperren unabhängig vom rechnerischen Punktestand.
- Ausschließlich veröffentlichbare Texte für Gerätebezeichnung, Einschränkungen, Befund-ID und Begründung verwenden. Keine Namen, Seriennummern oder internen Pfade aufnehmen. Vor Weitergabe Bericht prüfen. Messdaten, Formular und Originalbelege bleiben lokal.

```sh
scripts/acceptance.py report "$APK" "$VERSION" "$ARCHIVE/acceptance.json" \
  "$ARCHIVE/measurements.json" > "$ARCHIVE/report.md"
```

Nur Exitcode 0 erlaubt den nächsten Schritt. Er ersetzt weder die Signaturprüfung noch die Freigabe durch den Projektinhaber. Die Grenzfälle lassen sich mit `python3 scripts/test_acceptance.py` prüfen.
