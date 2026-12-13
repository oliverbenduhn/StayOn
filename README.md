# StayOn

StayOn hält den Bildschirm auf Android 13 und neuer über App-Wechsel hinweg eingeschaltet. Die native Kotlin-App arbeitet offline. Die Kachel **Bildschirm an** in den Schnelleinstellungen startet und beendet eine StayOn-Sitzung.

## Lokal bauen und starten

Vorausgesetzt sind JDK 17 und ein Android SDK mit **Android SDK Platform 36**, **Android SDK Build-Tools 36.0.0** und **Android SDK Platform-Tools**. Installiere diese Pakete über den SDK Manager in Android Studio oder mit `sdkmanager "platforms;android-36" "build-tools;36.0.0" "platform-tools"`. Der Gradle Wrapper lädt Gradle und die Build-Abhängigkeiten bei Bedarf.

Führe die folgenden Befehle im **Repository-Stamm** aus. Setze `ANDROID_HOME` auf den tatsächlichen SDK-Pfad. Für `adb` muss ein Android-Emulator ab API 33 laufen oder ein Gerät mit aktiviertem und autorisiertem USB- oder WLAN-Debugging verbunden sein.

```sh
export ANDROID_HOME="/pfad/zum/Android/Sdk"
export PATH="$ANDROID_HOME/platform-tools:$PATH"

./gradlew :app:assembleDebug
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -W -n de.obxy.stayon/.SettingsActivity
```

Der Start meldet `Status: ok` und auf dem Gerät erscheint die StayOn-Einstellungsseite. Sind mehrere Ziele verbunden, wähle für Installation und Start mit `adb -s <Seriennummer>` das gewünschte Ziel aus. Unter Windows steht `gradlew.bat` als Wrapper bereit. Bei einem Konflikt mit einer installierten Release-APK verwende ein separates Testgerät oder einen Emulator. [Signaturen und Installationsfehler](docs/operations.md#installation-und-fehlerdiagnose)

Wähle in StayOn **Kachel hinzufügen** oder füge **Bildschirm an** beim Bearbeiten der Schnelleinstellungen hinzu. Beim Antippen wechselt die Kachel von **Inaktiv** (Tasse ohne Dampf) auf **Aktiv** (dampfende Tasse). Ein weiterer Tipp beendet die Sitzung. Die maximale Einschaltdauer, das Sitzungsende beim Sperren und die Aktion **Deaktivieren** sind auf der Einstellungsseite konfigurierbar.

## Prüfen

Führe im Repository-Stamm die JVM-Tests, Android Lint und die APK-Prüfung aus.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintRelease
scripts/check-apk.sh app/build/outputs/apk/debug/app-debug.apk
```

Das Skript prüft Signatur, Mindest-API und das Fehlen der Internetberechtigung. Die [Teststrategie](docs/testing.md) beschreibt die automatisierten Android-Tests und die ergänzende [Geräteabnahme](docs/specification.md#abnahme-der-fertigen-apk).

## Ausliefern

`./gradlew :app:assembleRelease` erzeugt eine unsignierte Release-APK. Die signierte APK wird über die [GitHub Releases](https://github.com/oliverbenduhn/StayOn/releases) zur manuellen Installation verteilt. Für Folgeversionen gelten dieselbe Application ID, derselbe Release-Schlüssel und ein höherer `versionCode`. [Release-Ablauf](docs/operations.md#release-erstellen)

[Roadmap für StayOn 2.0](docs/roadmap.md) · [Projektdokumentation](docs/README.md) · [Einstieg für KI-Agenten](AGENTS.md)
