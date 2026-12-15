# StayOn-Spezifikation

StayOn ist eine kleine native Kotlin-App für Android 13 (API 33) und neuer. Sie hält das Display über App-Wechsel hinweg eingeschaltet. Android steuert die App-Sprache. Englisch ist die Rückfallsprache, Deutsch ist vollständig enthalten. Die App arbeitet offline, ohne Internetberechtigung, Werbung, Konto oder Telemetrie. Installation und Bedienung erfolgen ohne Root, ADB oder Play Store.

## Bedienung

- Sobald die Kachel eingerichtet ist, bietet die Einstellungsseite ohne aktive Sitzung „StayOn-Sitzung starten“ an. Ein Tipp startet die Sitzung auch ohne Benachrichtigungsberechtigung. Mehrere schnelle Tipps starten höchstens eine Sitzung. In der Einstellungsseite erscheint bei aktiver Sitzung die Aktion „StayOn-Sitzung beenden“. Sie funktioniert auch ohne Kachel oder Benachrichtigung. Nach Sitzungsende zeigt die schlafende Tasse den letzten Zustand mit Beendigungsgrund. Bei einem Startfehler bleibt die Kachel inaktiv. Die App empfiehlt, das Gerät zu entsperren und erneut auf die Kachel zu tippen.
- Das App-Symbol zeigt immer eine dampfende Kaffeetasse. Die Quick-Settings-Kachel „Bildschirm an“ lässt sich über Android hinzufügen. Die App bietet eine kurze Anleitung und den Systemdialog zum Hinzufügen an. Sobald Android die Kachel bestätigt, zeigt die App an derselben Stelle „Kachel hinzugefügt“. Bei fehlender Berechtigung bietet die App einmalig „Benachrichtigungen erlauben“ und „Überspringen“ an. Anschließend zeigt sie „Bereit“ mit einer Anleitung für die Schnelleinstellungen. Auch nach erneutem Hinzufügen bleibt die Berechtigungsanfrage über die Einstellungen erreichbar. Nach dem Entfernen erscheint die Aktion zum Hinzufügen erneut. Ein Tipp auf die Kachel startet oder beendet die StayOn-Sitzung. Lehnt Android 14 den direkten Dienststart ab, schließen sich die Schnelleinstellungen für den Start im Vordergrund. Ein weiterer Tipp ist dafür nicht nötig. Der Kachelzustand folgt der tatsächlich laufenden Sitzung, auch wenn sie durch Timer, Benachrichtigung oder System endet.
- „Maximale Einschaltdauer“ bietet Unbegrenzt, 15, 30, 60 und 120 Minuten. Der Countdown zeigt unter einer Stunde `MM:SS`, sonst `HH:MM:SS`. Ein Balken zeigt den verbleibenden Anteil. „Unbegrenzt“ ersetzt beide Anzeigen. Die Zeit zählt ab Aktivierung und läuft bei ausgeschaltetem Display weiter. Änderungen gelten sofort ab dem ursprünglichen Sitzungsstart. Nach zehn Minuten mit 30 Minuten Dauer bleiben beim Wechsel auf 15 Minuten noch fünf Minuten. Bei bereits erreichter Grenze endet die Sitzung sofort. „Unbegrenzt“ hebt die Zeitgrenze auf.
- „Beim Sperren deaktivieren“ beendet die Sitzung beim Wechsel des Displays in den Ruhezustand. Bei ausgeschalteter Option bleibt sie beim Sperren und Entsperren aktiv, sofern sie zwischenzeitlich nicht endet. Die Power-Taste kann das Display in beiden Fällen ausschalten.
- Die laufende Benachrichtigung zeigt die Restzeit als Countdown oder „Unbegrenzt“. Daueränderungen gelten auch hier ab Sitzungsstart. Sie zeigt eine dampfende Kaffeetasse, soweit Android das Symbol einblendet. Wenn Android nach Ablehnung keinen weiteren Berechtigungsdialog anbietet, führt die App zu den Android-Einstellungen. „Über Benachrichtigung deaktivieren“ steuert die Aktion „Deaktivieren“ unabhängig davon. Wegwischen oder fehlende Benachrichtigungsberechtigung lassen die Sitzung weiterlaufen. Die Kachel bleibt bedienbar.
- „Datenschutz“ am Ende der Einstellungen öffnet die lokale Erklärung ohne Netzwerk und ohne Zustimmungsdialog.
- Nach Erstinstallation ist StayOn inaktiv. Unbegrenzt, „Beim Sperren deaktivieren“ an und „Über Benachrichtigung deaktivieren“ an sind die Voreinstellungen. Einstellungswerte bleiben nach Neustart und Update erhalten. Nach Geräte- oder Prozessneustart ist die Sitzung aus.

## Technische Referenzen

Die [Architekturdokumentation](architecture.md) beschreibt den Dienststart, die Ereignisse und die Speicherung. Das Wachhalten per WakeLock wurde vor der Umsetzung auf dem Pixel 7 Pro erprobt. [Vorversuch auf dem Pixel 7 Pro](https://github.com/oliverbenduhn/StayOn/issues/5#issuecomment-7659246628)

## Abnahme der fertigen APK

Die Freigabe erfordert einen Durchlauf auf dem Pixel 7 Pro unter Android 17 und die vollständige Emulatormatrix für Android 13 bis 17 einschließlich des Kompatibilitätsdurchlaufs auf Android 13. Die Anforderungen an die [Freigabe](acceptance.md) gelten zusätzlich. Die Abnahme erfasst Android-Version, APK-Version und beobachtetes Ergebnis je Prüffall.

| Prüffall | Erwartung |
| --- | --- |
| Erstinstallation und Update | Manuelle Installation der signierten APK. Ein signiertes Update wird über die bestehende Installation eingespielt und behält geänderte Einstellungen. Erstinstallation entspricht den Voreinstellungen. |
| Kachel | Hinzufügen über Android. Start und Ende aus der Kachel bei geschlossener Einstellungs-App. Unter „Bildschirm an“ steht „Inaktiv“ bei der Tasse ohne Dampf und „Aktiv“ bei der dampfenden Tasse, sofern Android die zweite Zeile anzeigt. Auch zwei schnelle Tipps aus dem inaktiven Zustand ergeben Start und Ende. Die aktive Sitzung lässt sich auch in der Einstellungsseite beenden. |
| App-Wechsel | Bei aktivem Modus bleibt das Display in einer anderen App über den normalen Bildschirm-Timeout hinaus an, ohne wegen Inaktivität abzudunkeln. Die automatische Helligkeit von Android bleibt wirksam. Nach Beenden greift der ursprüngliche Timeout wieder. |
| Power-Taste | Das Display geht in beiden Sperrmodi aus. Bei aktivierter Sperroption endet StayOn. Bei deaktivierter Sperroption ist die Sitzung nach dem Entsperren weiterhin aktiv, sofern ihre Dauer noch nicht abgelaufen ist. |
| Timer | Alle fünf Werte sind verfügbar. Ablauf, Verlängerung, Verkürzung mit Restzeit, Verkürzung unter die bereits verstrichene Zeit und Wechsel zu und von Unbegrenzt folgen der ursprünglichen Aktivierungszeit. Zeit während des Sperrens zählt mit. Beim Aufwecken oder Abfragen der Kachel wird eine bereits abgelaufene Sitzung beendet, falls Android den Alarm verzögert hat. Beim Aufwecken vor Fristablauf zählt der lokale Timer nur die verbleibende Zeit. |
| Benachrichtigung | Bei erlaubter Anzeige verwendet die Benachrichtigung eine dampfende Kaffeetasse. „Deaktivieren“ beendet die Sitzung, sobald die Aktion eingeschaltet und sichtbar ist. Die Einstellung entfernt oder ergänzt die Aktion. |
| Fehlende Benachrichtigung | Bei verweigerter Berechtigung und nach Wegwischen, soweit Android dies zulässt, läuft die Sitzung weiter und lässt sich über die Kachel beenden. |
| Status und Rückmeldung | Beendigungsgründe, Startfehler und Restzeit bei Fokus prüfen. Zustandswechsel einmal ansagen, keine sekündlichen Ansagen. Dampf und Blinzeln nur bei sichtbarer aktiver Sitzung und erlaubter Bewegung. Haptik und Bedienung auch ohne Bewegung, Farbe oder Vibration prüfen. |
| Sprache und Bedienung | Android-App-Sprache vor Systemsprache, Rückfall auf Englisch. Einstellungen, Kachel, Benachrichtigung und Datenschutz in Deutsch und Englisch prüfen. Bis 200 % Schrift alle Aktionen erreichbar, auch quer, mit Tastatur, TalkBack und Switch Access. |
| Neustart | Aktive Sitzung vor Neustart und inaktive Kachel danach. Geänderte Einstellungen bleiben erhalten. |
| Offline-Betrieb | Funktionen bleiben ohne Netzwerk verfügbar. Das APK-Manifest enthält keine Internetberechtigung. |

## Übergabe

Die signierte Release-APK wird über die GitHub Releases bereitgestellt. Build, Signierung und Veröffentlichung sind im [Release-Ablauf](operations.md#release-erstellen) beschrieben.
