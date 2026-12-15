<img src="docs/images/stayon.svg" alt="StayOn" width="112">

# StayOn

**Dein Bildschirm bleibt an. Solange du willst.** Ein Tipp in den Android-Schnelleinstellungen hält dein Rezept, deine Karte oder deine Checkliste im Blick. Dein normaler Bildschirm-Timeout bleibt unverändert.

[English](README.md) · [Kostenlose signierte APK herunterladen](https://github.com/oliverbenduhn/StayOn/releases/latest) · [Änderungen](https://github.com/oliverbenduhn/StayOn/releases)

GitHub Releases ist die einzige offizielle Bezugsquelle. Diese Anleitung zeigt eine Vorschau auf 2.0. Prüfe vor der Installation die Versionsnummer auf der Release-Seite.

## Bildschirmaufnahmen

<img src="docs/images/de-first.png" width="260" alt="Kachel zu den Schnelleinstellungen hinzufügen"> <img src="docs/images/de-active.png" width="260" alt="Aktive Sitzung mit Schaltfläche zum Beenden">

Entwicklungsstand von StayOn 2.0 auf einem Android-13-Emulator.

## Eine StayOn-Sitzung starten

1. Öffne StayOn, tippe auf **Kachel hinzufügen** und bestätige in Android. Du kannst **Bildschirm an** auch beim Bearbeiten der Schnelleinstellungen hinzufügen.
2. Wähle **Benachrichtigungen erlauben** oder **Überspringen**. Die Kachel funktioniert in beiden Fällen.
3. Tippe in der App auf **StayOn-Sitzung starten** oder wische zweimal nach unten und tippe auf **Bildschirm an**. Der Dampf über der Tasse zeigt, dass die Sitzung läuft, auch beim Wechsel in eine andere App.
4. Tippe erneut auf die Kachel oder wähle **StayOn-Sitzung beenden** in der App. Auch die Aktion **Deaktivieren** in der Benachrichtigung beendet die Sitzung, sofern du sie aktiviert hast.

Die **maximale Einschaltdauer** steht anfangs auf **Unbegrenzt**. Wähle 15, 30 oder 60 Minuten oder 2 Stunden für einen Countdown. Änderungen zählen ab dem ursprünglichen Start. Wechselst du nach zehn Minuten auf 15 Minuten, bleiben fünf Minuten.

Mit der Power-Taste kannst du den Bildschirm jederzeit ausschalten. **Beim Sperren deaktivieren** beendet dabei standardmäßig die Sitzung. Schaltest du diese Option aus, läuft der Timer bei ausgeschaltetem Display weiter.

## Datenschutz und Berechtigungen

StayOn arbeitet offline ohne Internetberechtigung, Konto, Werbung oder Tracking. Die Einstellungen bleiben auf deinem Gerät. Ein Vordergrunddienst und ein WakeLock halten den Bildschirm über App-Wechsel hinweg eingeschaltet. Längeres Wachhalten kann den Akkuverbrauch erhöhen. Benachrichtigungen sind freiwillig. Die [Datenschutzerklärung](docs/privacy/de.html) findest du auch unter **Datenschutz** am Ende der Einstellungsseite.

## Kompatibilität und Installation

StayOn benötigt Android 13 oder neuer. Android steuert die App-Sprache. Neben Deutsch steht Englisch als Rückfallsprache bereit. Die [Geräteabnahme](docs/specification.md#abnahme-der-fertigen-apk) beschreibt die vorgesehenen Prüfungen.

Lade die APK aus den Release-Dateien herunter, öffne sie und folge den Hinweisen von Android. Android kann dich bitten, der öffnenden App die Installation zu erlauben. Installiere Updates über die offizielle Version, damit deine Einstellungen erhalten bleiben. Nach einem Update oder Neustart bleibt die Sitzung aus.

## Lokal bauen und starten

Vorausgesetzt sind JDK 17 und ein Android SDK mit **Android SDK Platform 36**, **Android SDK Build-Tools 36.0.0** und **Android SDK Platform-Tools**. Installiere diese Pakete über den SDK Manager in Android Studio oder mit `sdkmanager "platforms;android-36" "build-tools;36.0.0" "platform-tools"`. Der Gradle Wrapper lädt Gradle und die Build-Abhängigkeiten bei Bedarf.

Führe die folgenden Befehle im **Repository-Stamm** aus. Setze `ANDROID_HOME` auf den tatsächlichen SDK-Pfad. Für `adb` muss ein Android-Emulator ab API 33 laufen oder ein Gerät mit aktiviertem und autorisiertem USB- oder WLAN-Debugging verbunden sein.

```sh
export ANDROID_HOME="/pfad/zum/Android/Sdk"
export PATH="$ANDROID_HOME/platform-tools:$PATH"

./gradlew :app:assembleDebug
adb devices
# Beispielwert durch die Seriennummer aus adb devices ersetzen.
serial=emulator-5554
adb -s "$serial" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$serial" shell am start -W -n de.obxy.stayon/.SettingsActivity
```

Der Start meldet `Status: ok` und auf dem Gerät erscheint die StayOn-Einstellungsseite. Warte beim Emulator vor der Installation auf den Android-Startbildschirm und entsperre das Testziel. Unter Windows steht `gradlew.bat` als Wrapper bereit. Bei einem Konflikt mit einer installierten Release-APK verwende ein separates Testgerät oder einen Emulator. [Signaturen und Installationsfehler](docs/operations.md#installation-und-fehlerdiagnose)

[Teststrategie](docs/testing.md) · [Release-Ablauf](docs/operations.md#release-erstellen) · [Projektdokumentation](docs/README.md)

## Mitarbeit und Lizenz

[Beiträge](CONTRIBUTING.md) · [Vertrauliche Sicherheitsmeldungen](SECURITY.md) · [Hinweise zu Fremdbestandteilen](THIRD_PARTY.md)

Für eigenen Code, Dokumentation und Übersetzungen gilt [Apache 2.0](LICENSE). Für Tasse, Symbole, Logo und Bildschirmaufnahmen gelten [eigene Grafikbedingungen](GRAPHICS.md). Verwende für eigenständige Veröffentlichungen einen eigenen Namen und eigene Grafiken.
