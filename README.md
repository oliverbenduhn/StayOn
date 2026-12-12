# StayOn

StayOn hält den Bildschirm auf Android 13 und neuer über App-Wechsel hinweg eingeschaltet. Die App arbeitet offline.

## Bedienung

1. Die signierte APK aus den [privaten GitHub Releases](https://github.com/oliverbenduhn/StayOn/releases) herunterladen und installieren.
2. StayOn öffnen und **Kachel hinzufügen** wählen. Die Kachel **Bildschirm an** lässt sich auch direkt beim Bearbeiten der Schnelleinstellungen hinzufügen.
3. Über die Kachel eine StayOn-Sitzung starten oder beenden. Die Power-Taste kann das Display jederzeit ausschalten.

In StayOn lassen sich die maximale Einschaltdauer, das Sitzungsende beim Sperren und der zusätzliche Ausschalter in der Benachrichtigung einstellen. Wenn Android Benachrichtigungen für StayOn erlaubt, zeigt die laufende Benachrichtigung das Augensymbol nach Maßgabe der Android-Einstellungen. Nach einem Neustart ist die Sitzung aus. Die Dauer zählt auch im Ruhezustand. Android kann die Freigabe des WakeLocks im tiefen Ruhezustand verzögern. Beim Aufwecken oder Abfragen der Kachel wird eine abgelaufene Sitzung sofort beendet.

## Bauen und prüfen

Voraussetzungen sind JDK 17 und ein Android SDK mit Plattform 36 und Build Tools 36.0.0. Die Umgebung findet das SDK über `ANDROID_HOME` oder die Android-Studio-Konfiguration.

```sh
./gradlew :app:assembleDebug :app:lintRelease
scripts/check-apk.sh app/build/outputs/apk/debug/app-debug.apk
```

`./gradlew :app:assembleRelease` baut die unsignierte Release-APK. Folgeversionen verwenden dieselbe Application ID, denselben Release-Schlüssel und einen höheren Versionscode. Die Gradle-Eigenschaften `stayOnVersionCode` und `stayOnVersionName` setzen die Version bei Bedarf für einen einzelnen Build.

Die [Spezifikation](docs/specification.md) enthält die Abnahme für Android 13 und das Pixel 7 Pro unter Android 17.
