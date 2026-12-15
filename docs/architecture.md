# Architektur und Datenmodell

StayOn besteht aus dem Android-Anwendungsmodul `:app`. Android verbindet die Komponenten über das [Manifest](../app/src/main/AndroidManifest.xml). Activity, Kachel und Dienst laufen im selben App-Prozess. Die Sitzungslogik, Listener und Handler arbeiten auf dem Android-Hauptthread.

## Komponenten

| Komponente | Verantwortung |
| --- | --- |
| [`SettingsActivity`](../app/src/main/java/de/obxy/stayon/SettingsActivity.kt) | Zeigt den vom Dienst gelesenen Sitzungszustand und die Einstellungen, schreibt Benutzerauswahl über `StayOnSettings`, fordert bei Bedarf die Benachrichtigungsberechtigung an und öffnet den Systemdialog zum Hinzufügen der Kachel. |
| [`StayOnSettings`](../app/src/main/java/de/obxy/stayon/StayOnSettings.kt) | Kapselt die lokalen Preferences und liefert die Daueroptionen für die Einstellungsseite. |
| [`StayOnTileService`](../app/src/main/java/de/obxy/stayon/StayOnTileService.kt) | Übergibt Klicks an den Sitzungsdienst und liest dessen Zustand beim Öffnen der Schnelleinstellungen. |
| [`StayOnService`](../app/src/main/java/de/obxy/stayon/StayOnService.kt) | Verwaltet Sitzungsbeginn, WakeLock, Benachrichtigung, Zeitgrenze und Aufräumen. Reagiert auf Android-Ereignisse und Einstellungsänderungen. |

## Ablauf eines Kachelklicks

```mermaid
sequenceDiagram
    participant Tile as StayOnTileService
    participant Service as StayOnService
    Tile->>Service: endActiveSession()
    Service->>Service: checkExpiry() bei vorhandenem activeService
    alt Sitzung weiterhin aktiv
        Service->>Service: endSession() und clearSession()
        Service-->>Tile: true
    else Keine laufende Sitzung
        Service-->>Tile: false
        Tile->>Service: startForegroundService mit ACTION_TOGGLE
        Service->>Service: onStartCommand
        alt startedAt ist null
            Service->>Service: startSession(), startForeground(), WakeLock
            Service->>Service: startedAt und activeService setzen, dann scheduleExpiry()
            Service->>Tile: refresh() für die lauschende Kachel
            Tile->>Service: isActive() prüft auch den Ablauf
        else startedAt bereits gesetzt
            Service->>Service: endSession() und clearSession()
        end
    end
    opt clearSession() wurde ausgeführt
        Service->>Tile: refresh() im nächsten Handler-Durchlauf
        Tile->>Service: isActive() prüft auch den Ablauf
    end
```

Der Kachelklick beendet eine aktive Sitzung direkt. Mehrere Klicks vor dem asynchronen Dienststart können mehrere `ACTION_TOGGLE`-Intents einreihen. Bei deren Verarbeitung entscheidet `onStartCommand` anhand von `startedAt`, ob die Sitzung startet oder endet. `clearSession()` entfernt Timer und Alarm, gibt den WakeLock frei, entfernt die Foreground-Benachrichtigung und leert den Sitzungszustand. Die Kachelaktualisierung folgt danach über den Handler, da bereits die Zustandsabfrage ein Sitzungsende auslösen kann.

Unter Android 14 kann Android trotz Kachelklick den direkten Aufruf von `startForegroundService()` mit `ForegroundServiceStartNotAllowedException` ablehnen. Nur in diesem Fall schließt `startActivityAndCollapse()` die Schnelleinstellungen und öffnet über einen unveränderlichen `PendingIntent` die appinterne `TileLaunchActivity`. Sie reicht den Kachelklick im Vordergrund einmal an den Dienst weiter und beendet sich sofort. Eine wiederhergestellte Activity wiederholt den Klick nicht. Bei erneuter Ablehnung bleibt StayOn inaktiv.

Der Dienst wechselt zuerst in den Vordergrund und übernimmt anschließend den `SCREEN_BRIGHT_WAKE_LOCK`. Das Manifest deklariert `WAKE_LOCK`, `FOREGROUND_SERVICE` und `FOREGROUND_SERVICE_SPECIAL_USE`. Android 13 nutzt den Aufruf von `startForeground()` ohne expliziten Typ. Ab Android 14 verwendet StayOn `FOREGROUND_SERVICE_TYPE_SPECIAL_USE`. Bei einem abgelehnten Start läuft keine neue Sitzung. Die App hält den Bildschirm wach, ändert den systemweiten Bildschirm-Timeout nicht und weckt das Display nicht selbst. [Android-Dokumentation zum Dienststart](https://developer.android.com/develop/background-work/services/fgs/launch)

## Android-Schnittstellen und Ereignisse

StayOn bietet eine Launcher-Activity und eine Android-Schnelleinstellungskachel. Es gibt keine HTTP-API oder öffentliche App-CLI. Der Zugriff auf den exportierten Kacheldienst ist im Manifest durch `android.permission.BIND_QUICK_SETTINGS_TILE` geschützt. Der Sitzungsdienst ist appintern und liefert beim Binden keinen Binder.

| Eingang | Herkunft | Wirkung |
| --- | --- | --- |
| `android.intent.action.MAIN` / `android.intent.category.LAUNCHER` | Android-Launcher | Öffnet `SettingsActivity`. |
| `android.service.quicksettings.action.QS_TILE` | Android-Schnelleinstellungen | Bindet `StayOnTileService`. `onStartListening()` liest den Sitzungszustand und setzt die Kachel auf **Aktiv** (Tasse mit Dampf) oder **Inaktiv** (Tasse ohne Dampf). |
| `de.obxy.stayon.TOGGLE` | Expliziter Intent aus `StayOnTileService` oder `TileLaunchActivity` | Startet oder beendet die Sitzung beim Verarbeiten des Intents. |
| `de.obxy.stayon.STOP` | Unveränderlicher `PendingIntent` der Benachrichtigungsaktion **Deaktivieren** | Beendet die Sitzung und stoppt den Dienst. |
| `de.obxy.stayon.EXPIRY` | Appgebundener Alarm mit unveränderlichem `PendingIntent` | Der dynamisch registrierte, nicht exportierte Receiver prüft die Zeitgrenze. |
| `Intent.ACTION_SCREEN_OFF` und `Intent.ACTION_SCREEN_ON` | Android | Beim Ausschalten des Displays endet die Sitzung, wenn `stopOnScreenOff` gesetzt ist. Beim Einschalten berechnet der Receiver die verbleibende Zeit für den Handler neu. Beim Ausschalten ohne Sperroption prüft er den Ablauf. |
| `OnSharedPreferenceChangeListener` | `StayOnSettings.preferences` | Der laufende Dienst berechnet die Zeitgrenze neu, aktualisiert die Benachrichtigung oder beendet die Sitzung bei aktivierter Sperroption und bereits nicht interaktivem Gerät. |

Die Benachrichtigung nutzt den Kanal `session`. Ein Tipp auf ihren Inhalt öffnet die Einstellungen. Android entscheidet über die Sichtbarkeit. Eine verweigerte `POST_NOTIFICATIONS`-Berechtigung hindert den Dienststart nicht. Wenn Android den Start wegen eines Berechtigungs- oder Zustandsfehlers ablehnt, protokolliert die Kachel oder der Dienst den Fehler. [Android-Dokumentation zur Benachrichtigungsberechtigung](https://developer.android.com/develop/ui/compose/notifications/notification-permission)

## Persistierte Einstellungen und Sitzungszustand

`StayOnSettings` verwendet die privaten `SharedPreferences` namens `stay_on`. Änderungen werden mit `apply()` gespeichert. Fehlende Schlüssel verwenden die hinterlegten Standardwerte.

| Feld | Schlüssel | Typ | Standard | Bedeutung |
| --- | --- | --- | --- | --- |
| `durationMinutes` | `duration_minutes` | `Int` | `0` | Die Oberfläche schreibt `0`, `15`, `30`, `60` oder `120`. `0` steht für **Unbegrenzt**. |
| `stopOnScreenOff` | `stop_on_screen_off` | `Boolean` | `true` | Beendet die Sitzung beim Ausschalten des Displays. |
| `notificationAction` | `notification_action` | `Boolean` | `true` | Steuert die Aktion **Deaktivieren**, unabhängig von der Android-Benachrichtigungsberechtigung. |
| `notificationPermissionDenied` | `notification_permission_denied` | `Boolean` | `false` | Merkt eine vom Berechtigungsdialog gemeldete Ablehnung. Sobald Android keine weitere Nachfrage anbietet, zeigt die App den Weg in die Android-Einstellungen. |
| `notificationOfferShown` | `notification_offer_shown` | `Boolean` | `false` | Verhindert eine erneute automatische Nachfrage nach der Kacheleinrichtung oder einer manuellen Berechtigungsanfrage. |
| `tileAdditionConfirmed` | `tile_addition_confirmed` | `Boolean` | `false` | Zeigt nach der Bestätigung „Bereit“ an. Android-Ereignisse zum Hinzufügen und Entfernen aktualisieren den Wert. |
| `KEY_TILE_PRESENCE_TRACKED` | `tile_presence_tracked` | `Boolean` | `false` | `tileAdditionConfirmed` setzt beide Kachelschlüssel gemeinsam und meldet Präsenz, wenn beide wahr sind. Nach einem Update von einer Version ohne diesen Schlüssel gilt die Kachel erst nach erneuter Erfassung durch Android als vorhanden. |

Die Integrität der auswählbaren Dauer ergibt sich aus `durationChoices` in der Oberfläche. Der Preference-Setter validiert den Wert nicht separat. `expiryAt()` setzt für jeden positiven gespeicherten Wert eine Zeitgrenze. Es gibt keine Datenbank, Beziehungen zwischen Datensätzen oder Schemamigrationen. App-Updates übernehmen die vorhandenen Werte über dieselben Schlüssel und Typen.

`startedAt` ist der flüchtige Sitzungsbeginn in Millisekunden nach `SystemClock.elapsedRealtime()`. Bei positiver Dauer berechnet der Dienst den Ablauf als `startedAt + durationMinutes * 60_000L`. Wählt man nach zehn Minuten einer 30-Minuten-Sitzung eine Dauer von 15 Minuten, bleiben fünf Minuten. Der Wechsel zu **Unbegrenzt** entfernt die Zeitgrenze. Eine bereits erreichte neue Grenze beendet die Sitzung sofort.

`currentSession()` liefert bei aktiver Sitzung eine Momentaufnahme und sonst `null`. `isActive()` und `currentSession()` prüfen den Ablauf und räumen eine abgelaufene Sitzung auf. `endActiveSession()` liefert `true`, wenn der Aufruf eine noch aktive Sitzung beendet. Ist die Zeitgrenze bereits erreicht, räumt der Aufruf die alte Sitzung auf und liefert `false`. Ein solcher Kachelklick reiht damit den Start einer neuen Sitzung ein. `totalMillis` und `remainingMillis` bleiben bei unbegrenzter Einschaltdauer leer. Nach dem Ende gibt `lastEndReason` Auskunft über Ablauf, Sperren, Kachel, Benachrichtigung, App, Dienstende oder einen fehlgeschlagenen Start. Beim nächsten erfolgreichen Start, bei erneuter Kachelbestätigung und beim Prozessneustart entfällt dieser Hinweis. Ein Prozessabbruch ohne `onDestroy()` hinterlässt keinen Beendigungsgrund.

Die sichtbare Activity liest den Sitzungszustand und die Zeitgrenze vom Dienst. Sie rundet angebrochene Sekunden auf, aktualisiert Countdown und Restzeitbalken an Sekundengrenzen und entfernt den Callback beim Pausieren. Bei einer unbegrenzten Sitzung entfällt die periodische Aktualisierung. Beim Fokussieren erhält die Bedienungshilfe die Restzeit ohne laufende Ansagen. Der Dienst meldet Start, Ende und Änderungen der Zeitgrenze asynchron an die Activity. Sie beendet eine aktive Sitzung über denselben Dienstpfad wie die Kachel. Während die Seite sichtbar ist, aktualisieren Preference-Ereignisse die Kachelbestätigung.

`scheduleExpiry()` ersetzt vorhandene Fristen durch einen Handler-Callback und einen Alarm mit `AlarmManager.ELAPSED_REALTIME_WAKEUP`. Die verstrichene Zeit schließt tiefen Ruhezustand ein. Android kann den Alarm verzögert zustellen. Der Handler zählt nur Wachzeit. Beim Aufwecken setzt der Dienst den Handler anhand der verbleibenden verstrichenen Echtzeit neu und behält den Alarm bei. Bei bereits erreichter Zeitgrenze endet die Sitzung. Kachelabfragen prüfen die Zeitgrenze ebenfalls. Durch `START_NOT_STICKY` und den flüchtigen Sitzungszustand bleibt StayOn nach einem Geräte- oder Prozessneustart aus.
