# Abnahme von StayOn 2.0.0

**Freigabe gesperrt.** Für [#50](https://github.com/oliverbenduhn/StayOn/issues/50) zählen nur Nachweise zum selben Kandidaten. Der [Freigabebericht](acceptance.md) weist offene Pflichtnachweise aus. Die Generalprobe steht aus.

## Stand vom 15. Dezember 2026

Prüfkandidat aus [Commit 909cbab](https://github.com/oliverbenduhn/StayOn/commit/909cbab597618b1ca88429ae036c75acfc8fcae9), Versionscode 7.

Die lokal signierte APK umfasst 101.504 Byte. Ihre SHA-256 lautet `5d77cb4dafba0d2f7b4230545c39df1cc497d1e94de30a344e3502d7755a8bb3`.

### Pixel 7 Pro unter Android 17

Das Update von 1.1.3 auf 2.0.0 über WLAN-ADB auf Build `CP4A.261205.008.B2` behielt alle drei Einstellungen und die Kachel. Die Sitzung blieb inaktiv. Die SHA-256 beider installierter Versionen stimmte jeweils mit der vorgesehenen APK überein.

| Messung | [1.1.3](https://github.com/oliverbenduhn/StayOn/issues/31#issuecomment-7696468842) | 2.0.0 | Wiederholung 2.0.0 |
| --- | ---: | ---: | ---: |
| Kaltstart, Median | 150 ms | 130 ms | 142 ms |
| PSS ohne Sitzung, Median | 80.450 KiB | 85.859 KiB | 85.880 KiB |
| PSS mit Sitzung, Median | 80.670 KiB | 92.950 KiB | 91.659 KiB |

Der aktive Speicherbedarf überschritt im ersten Lauf mit 90,8 MiB das [Ziel von unter 90 MiB](https://github.com/oliverbenduhn/StayOn/issues/21). Die Wiederholung lag bei 89,5 MiB. Die fünf Kaltstarts im ersten Lauf dauerten 137, 166, 130, 129 und 129 ms.

Der WakeLock war nur während der Sitzung belegt. Danach blieben weder Sitzungsalarm noch registrierte Jobs. Drei CPU-Stichproben während der Sitzung ergaben jeweils 0,0 % eines Kerns. Der Energieverbrauch des Displays wurde nicht gemessen. Gegenüber dem Vergleichslauf lagen der Bildschirm-Timeout bei 300 statt 120 Sekunden und der Wert der automatischen Helligkeit bei 21 statt 15.

Der Projektinhaber bewertete das Design mit **10 von 10**. Sein Gesamteindruck von Bediengefühl, Haptik und Bewegung während einer aktiven Sitzung war positiv. Die sichtbare Reaktionszeit bleibt ungemessen.

### Automatisierte Prüfungen

Die folgenden Ergebnisse stammen aus lokalen Läufen. Die [GitHub-Prüfungen](https://github.com/oliverbenduhn/StayOn/actions/workflows/regression.yml) werden für den jeweiligen Commit gesondert ausgewiesen.

- **Build und Werkzeuge.** 57 JVM-Tests einschließlich sechs Bildvergleichen, 29 Python-Tests, Release-Lint und die APK-Prüfung bestanden.
- **Debug-APK aus demselben Quellstand.** Die Kernabläufe bestanden auf Emulatoren mit Android 13 bis 17. Unter Android 13 bestand auch der vollständige Lauf mit Kacheldialog, Benachrichtigungen, Sperrmodi, Einstellungen und App-Wechsel über den Bildschirm-Timeout. SHA-256 `eb7b91a214bf883b3c7052342a1a0d108d7a34791713762c77e25f81379bada2`.
- **Signierte APK.** Neuinstallation und Update von 1.1.3 bestanden im Android-13-Emulator. Die geänderten Einstellungen blieben erhalten, die Kachel startete und beendete die Sitzung und der WakeLock wurde freigegeben.

Im Android-13-Emulator funktionierten Start und Aufräumen auch im Energiesparmodus. Nach erzwungenem Prozessende und erneutem Öffnen war StayOn inaktiv. Nach einem Neustart während einer aktiven Sitzung blieb die Kachel erhalten und zeigte den inaktiven Zustand. Sie ließ sich erneut bedienen, der Alarm verschwand bei Sitzungsende. Zwei schnelle Kachelbefehle per Shell hinterließen weder WakeLock noch Alarm. Der Doppeltipp auf einem physischen Gerät bleibt offen.

## Ergänzung zur manuellen Abnahme

Der Projektinhaber bestätigte auf seinem Pixel 7 Pro unter Android 17 die lesbare Anzeige über den Bildschirm-Timeout hinaus und den erneuten Sitzungsstart in der App nach dem Sperren. Er bestätigte anschließend auch den zweiten Sperrmodus, die Rückkehr zum normalen Bildschirm-Timeout, Haptik und Animationen sowie die Bedienungshilfen. Die TalkBack-Ansagen zur Restzeit und zum Sitzungsende wurden bereits im gemeinsamen Gerätetest bestätigt. Die Versionsanzeige kam danach hinzu. Die Zuordnung zum finalen Kandidaten und seine technischen Nachweise stehen noch aus.

## Offene Prüfungen

Je Fall Gerät, Android-Version, Ergebnis und Einschränkungen im [Abnahmeformular](acceptance.md#eingaben-und-nachweise) erfassen. Vorher die eigenen Einstellungen notieren und danach wiederherstellen. Für Erstinstallationen ein separates Testgerät verwenden.

1. **Erster Start nach Veröffentlichung von 2.0.0.** Der Projektinhaber hat den Test mit Freiwilligen auf danach verschoben. Wenige Freiwillige nach Erstinstallation ohne Hilfe starten lassen. Vom Tipp auf das App-Symbol bis zur laufenden StayOn-Sitzung über die Kachel messen. Je Versuch Sekunden, Berechtigungsentscheidung und Stolperstellen ohne Namen festhalten. Bei mehr als 15 Sekunden die Ursache dokumentieren.
2. **Pixel 7 Pro unter Android 17.** Eine befristete Sitzung starten. Bei sichtbarer App Dampf und Blinzeln beobachten. In einer anderen App den normalen Bildschirm-Timeout abwarten. Sperren und Entsperren mit beiden Schalterstellungen prüfen. Zurück in StayOn die maximale Einschaltdauer ändern und manuell beenden. Je Änderung und beim manuellen Beenden genau einen kurzen Impuls prüfen. Beendigungsgrund und Rückkehr zum normalen Timeout kontrollieren. Bediengefühl mit 1.1.3 vergleichen.
3. **Bedienungshilfen.** Einrichtung, Dauerwechsel und Ende jeweils mit TalkBack, Tastatur und Switch Access durchlaufen. Auf sichtbaren Fokus, Reihenfolge und einmalige Ansagen achten. Die Restzeit soll beim Fokussieren hörbar sein. In Graustufen ohne Bewegung und Vibration Kachelzustand, Restzeit und Endgrund unterscheiden. Deutsch und Englisch einschließlich Datenschutz, Benachrichtigung und Kachel bis 200 % Schrift auch quer prüfen.
4. **Bewertung.** Offene Fälle der [Abnahmematrix](specification.md#abnahme-der-fertigen-apk) ergänzen. Für die Freigabe müssen alle Pflichtprüfungen belegt und bestanden sein, mindestens 95 von 100 Punkten erreicht sein und die Designnote mindestens 9 von 10 betragen. Kritische Befunde sperren die Freigabe unabhängig von der Punktzahl.

## Generalprobe

Erst nach erfolgreicher [Regression](regression.md) und bestandener Abnahme den [GitHub-Entwurf](operations.md#archiv-generalprobe-und-entwurf) prüfen. Die SHA-256 der abgenommenen APK mit Archiv und Entwurf vergleichen und das Ergebnis protokollieren. Die Generalprobe endet ohne Veröffentlichung.

**Freiwillige Geräteprüfungen** bleiben getrennt offen. Dazu gehören ein physisches Gerät mit Android 13, Samsung SM-X200 und weitere Geräte von Xiaomi, OnePlus, Motorola oder Sony.
