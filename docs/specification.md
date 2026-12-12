# StayOn-Spezifikation

StayOn ist eine kleine native Kotlin-App für Android 13 (API 33) und neuer. Sie hält das Display über App-Wechsel hinweg eingeschaltet. Die deutschsprachige App arbeitet offline, ohne Internetberechtigung, Werbung, Konto oder Telemetrie. Installation und Bedienung erfolgen ohne Root, ADB oder Play Store.

## Bedienung

- Die Quick-Settings-Kachel „Bildschirm an“ lässt sich über Android hinzufügen. Die App bietet eine kurze Anleitung und den Systemdialog zum Hinzufügen an. Ein Tipp startet oder beendet die StayOn-Sitzung. Der Kachelzustand folgt der tatsächlich laufenden Sitzung, auch wenn sie durch Timer, Benachrichtigung oder System endet.
- „Maximale Einschaltdauer“ bietet Unbegrenzt, 15, 30, 60 und 120 Minuten. Die Zeit zählt ab Aktivierung und läuft bei ausgeschaltetem Display weiter. Änderungen gelten sofort ab dem ursprünglichen Sitzungsstart. Nach zehn Minuten mit 30 Minuten Dauer bleiben beim Wechsel auf 15 Minuten noch fünf Minuten. Bei bereits erreichter Grenze endet die Sitzung sofort. „Unbegrenzt“ hebt die Zeitgrenze auf.
- „Beim Sperren deaktivieren“ beendet die Sitzung beim Wechsel des Displays in den Ruhezustand. Bei ausgeschalteter Option bleibt sie beim Sperren und Entsperren aktiv, sofern sie zwischenzeitlich nicht endet. Die Power-Taste kann das Display in beiden Fällen ausschalten.
- Die laufende Benachrichtigung zeigt ein festes Augensymbol, soweit Android das Symbol einblendet. Die App verweist für die Sichtbarkeit auf die Android-Einstellungen. „Über Benachrichtigung deaktivieren“ steuert die Aktion „Deaktivieren“ unabhängig davon. Wegwischen oder fehlende Benachrichtigungsberechtigung lassen die Sitzung weiterlaufen. Die Kachel bleibt bedienbar.
- Nach Erstinstallation ist StayOn inaktiv. Unbegrenzt, „Beim Sperren deaktivieren“ an und „Über Benachrichtigung deaktivieren“ an sind die Voreinstellungen. Einstellungswerte bleiben nach Neustart und Update erhalten. Nach Geräte- oder Prozessneustart ist die Sitzung aus.

## Umsetzung

- `TileService` startet den Foreground Service direkt aus dem Kachelklick. Ab Android 14 verwendet der Dienst den Typ `specialUse`. Android 13 nutzt den kompatiblen Start ohne diesen Typ. Scheitert der Dienststart, bleibt die Kachel inaktiv. [Android-Dokumentation zum Dienststart](https://developer.android.com/develop/background-work/services/fgs/launch)
- Der Dienst hält einen `SCREEN_DIM_WAKE_LOCK` nur während einer aktiven Sitzung und gibt ihn beim Ende frei. StayOn ändert den Android-Bildschirm-Timeout nicht und weckt das Display nicht selbst. Der Timer verwendet verstrichene Zeit einschließlich Ruhezustand. [Vorversuch auf dem Pixel 7 Pro](https://github.com/oliverbenduhn/StayOn/issues/5#issuecomment-7659246628)
- Die App speichert Einstellungen dauerhaft, hält den Sitzungszustand im laufenden Dienst und startet nach einem System- oder Prozessneustart keine alte Sitzung neu. Die Benachrichtigungsberechtigung ist optional. Die App benötigt die Plattformberechtigungen für WakeLock und Foreground Service sowie für die optionale Benachrichtigung. [Android-Dokumentation zur Benachrichtigungsberechtigung](https://developer.android.com/develop/ui/compose/notifications/notification-permission)

## Abnahme der fertigen APK

Die Freigabe erfordert einen Durchlauf auf dem Pixel 7 Pro unter Android 17 und einen Kompatibilitätsdurchlauf auf Android 13. Die Abnahme erfasst Android-Version, APK-Version und beobachtetes Ergebnis je Prüffall.

| Prüffall | Erwartung |
| --- | --- |
| Erstinstallation und Update | Manuelle Installation der signierten APK. Ein signiertes Update wird über die bestehende Installation eingespielt und behält geänderte Einstellungen. Erstinstallation entspricht den Voreinstellungen. |
| Kachel | Hinzufügen über Android. Start und Ende aus der Kachel bei geschlossener Einstellungs-App. Kachel zeigt den aktuellen Sitzungszustand. |
| App-Wechsel | Bei aktivem Modus bleibt das Display in einer anderen App über deren normalen Bildschirm-Timeout hinaus an. Nach Beenden greift der ursprüngliche Timeout wieder. |
| Power-Taste | Das Display geht in beiden Sperrmodi aus. Bei aktivierter Sperroption endet StayOn. Bei deaktivierter Sperroption ist die Sitzung nach dem Entsperren weiterhin aktiv, sofern ihre Dauer noch nicht abgelaufen ist. |
| Timer | Alle fünf Werte sind verfügbar. Ablauf, Verlängerung, Verkürzung mit Restzeit, Verkürzung unter die bereits verstrichene Zeit und Wechsel zu und von Unbegrenzt folgen der ursprünglichen Aktivierungszeit. Zeit während des Sperrens zählt mit. |
| Benachrichtigung | Bei erlaubter Anzeige verwendet die Benachrichtigung ein Auge. „Deaktivieren“ beendet die Sitzung, sobald die Aktion eingeschaltet und sichtbar ist. Die Einstellung entfernt oder ergänzt die Aktion. |
| Fehlende Benachrichtigung | Bei verweigerter Berechtigung und nach Wegwischen, soweit Android dies zulässt, läuft die Sitzung weiter und lässt sich über die Kachel beenden. |
| Neustart | Aktive Sitzung vor Neustart und inaktive Kachel danach. Geänderte Einstellungen bleiben erhalten. |
| Offline-Betrieb | Funktionen bleiben ohne Netzwerk verfügbar. Das APK-Manifest enthält keine Internetberechtigung. |

## Übergabe

Die signierte Release-APK wird als Download in den GitHub Releases des privaten StayOn-Repositories bereitgestellt. Folgereleases behalten dieselbe Application ID und denselben Signaturschlüssel und verwenden einen höheren `versionCode`. Der private Schlüssel bleibt außerhalb des Repositorys. [Android-Dokumentation zu App-Updates](https://developer.android.com/google/play/app-updates)
