# StayOn-Gerätetest auf dem Pixel 7 Pro

- Gerät und System: Pixel 7 Pro, Android 17 (API 37), Build `CP4A.261205.008.B2`.
- Test-App: `dev.stayon.probe`, Target SDK 36. Ein Foreground Service vom Typ `specialUse` hält einen `SCREEN_DIM_WAKE_LOCK` für höchstens zehn Minuten. Die App startet den Dienst aus ihrer sichtbaren Aktivität.
- Android-Einstellungen: Bildschirm-Timeout 30 Sekunden, `mStayOn=false`. Der Versuch änderte den Timeout nicht.
- Messung: Wireless ADB, `dumpsys power`, `dumpsys display` und protokollierte Screen- und Keyguard-Ereignisse der Test-App.

| Versuch | Beobachtung |
| --- | --- |
| Test-App verlassen und 37 Sekunden warten | Display weiterhin `ON`, Android `Awake`, WakeLock weiterhin gehalten. |
| Power-Tastendruck über ADB bei gehaltenem WakeLock | Android wechselt zu `Dozing`. Die App empfängt `SCREEN_OFF` mit `interactive=false` und `keyguard=true`, während der WakeLock gehalten bleibt. |
| Erneuter Power-Tastendruck über ADB | Android wechselt zu `Awake`. Die App empfängt `SCREEN_ON` mit `interactive=true` und `keyguard=true`, während der WakeLock gehalten bleibt. |
| Test-App stoppen und 35 Sekunden warten | WakeLock freigegeben. Android wechselt wieder zu `Dozing`, Display-Zustand `DOZE`. Der Timeout steht weiterhin auf 30 Sekunden. |

Der Versuch bestätigt systemweites Wachhalten trotz App-Wechsel und den Übergang in den Ruhezustand trotz gehaltenem WakeLock. Der Sperrbildschirm erscheint beim Aufwecken wieder. Die Spezifikation kann das Ende einer Sitzung beim Sperren als App-Verhalten definieren.

## Kontrolle mit der physischen Power-Taste

Der Nutzer sperrte und weckte das Pixel bei aktivem WakeLock manuell und bestätigte den Durchlauf einschließlich Entsperrung. Das Testprotokoll erfasste dabei `SCREEN_OFF` (nicht interaktiv, Keyguard aktiv) und rund vier Sekunden später `SCREEN_ON` (interaktiv, Keyguard beim Aufwecken noch aktiv). Beide Ereignisse wurden mit gehaltenem WakeLock erfasst. Eine separate `USER_PRESENT`-Zeile erschien in der App-Aufzeichnung nicht. Bei der anschließenden Geräteabfrage war Android `Awake`, der WakeLock aktiv und der Timeout weiterhin 30 Sekunden. Die Test-App wurde entfernt.
