# Betrieb und Releases

## Build-Konfiguration

StayOn verwendet den [Gradle Wrapper](../gradle/wrapper/gradle-wrapper.properties) mit Gradle 9.1.0, Kotlin 2.3.20 und das Android Gradle Plugin 9.0.1. [`app/build.gradle.kts`](../app/build.gradle.kts) setzt die Application ID `de.obxy.stayon`, `minSdk = 33` sowie `compileSdk = 36` und `targetSdk = 36`.

| Einstellung | Verwendung |
| --- | --- |
| `ANDROID_HOME` | SDK-Pfad für lokale Builds und die APK-Prüfung. Das Skript akzeptiert auch `ANDROID_SDK_ROOT` als Fallback. |
| `sdk.dir` in `local.properties` | Alternativer SDK-Pfad für Gradle, den Android Studio beim Öffnen des Projekts einrichten kann. Die Datei ist lokal und wird vom APK-Prüfskript nicht gelesen. |
| `stayOnVersionCode` | Optionale Gradle-Eigenschaft für den positiven Versionscode. Standard im Checkout ist `6`. |
| `stayOnVersionName` | Optionale Gradle-Eigenschaft für die sichtbare Version. Standard im Checkout ist `1.1.3`. |

Build, Lint, APK-Prüfung und Signierung werden lokal angestoßen. Im Checkout ist keine CI- oder Publishing-Pipeline konfiguriert. Auf dem Gerät läuft StayOn offline und benötigt keine Zugangsdaten zur Laufzeit.

## Schriften aktualisieren

Die Originalschriften liegen in `scripts/fonts/`, die Lizenztexte in `app/src/main/assets/licenses/`. Die App enthält die verkleinerten Familien StayOn Sans, StayOn Serif und StayOn Mono. Nach Änderungen an Schriften oder Zeichensatz im Repository-Stamm mit FontTools 4.69.1 `python3 scripts/subset-fonts.py` ausführen und die erzeugten Dateien unter `app/src/main/res/font/` mit einchecken. Der Android-Build benötigt kein Python. Bei neuen Sprachen die Zeichenabdeckung und die Darstellung mit großer Schrift prüfen.

## Release erstellen

Führe die Befehle im **Repository-Stamm** mit eingerichtetem `ANDROID_HOME` aus. Erhöhe für einen neuen Release den Standard-`versionCode` in Gradle gegenüber der zuletzt veröffentlichten APK und setze den passenden `versionName`.

```sh
./gradlew :app:lintRelease :app:assembleRelease
```

R8 optimiert Code und Ressourcen im Release-Build. Bewahre `app/build/outputs/mapping/release/mapping.txt` zusammen mit der passenden APK für die Auswertung von Absturzberichten auf. Prüfe Kachel, Dienst und Einstellungen auch mit der optimierten APK.

Der Build erzeugt `app/build/outputs/apk/release/app-release-unsigned.apk`. Prüfe vor dem Signieren das Alignment. Falls die Prüfung fehlschlägt, rufe dasselbe `zipalign` aus den Build-Tools mit `-f 4`, dem unsignierten APK-Pfad und einem neuen Ausgabepfad auf. Verwende dann die ausgerichtete APK als Eingabe für die Signierung. [Android-Dokumentation zu zipalign](https://developer.android.com/tools/zipalign)

```sh
STAYON_BUILD_TOOLS="$ANDROID_HOME/build-tools/36.0.0"
STAYON_RELEASE_DIR="app/build/outputs/apk/release"

"$STAYON_BUILD_TOOLS/zipalign" -c 4 "$STAYON_RELEASE_DIR/app-release-unsigned.apk"
"$STAYON_BUILD_TOOLS/apksigner" sign \
  --ks "/sicherer/pfad/stayon-release.jks" \
  --ks-key-alias "release-alias" \
  --out "$STAYON_RELEASE_DIR/StayOn-1.1.3.apk" \
  "$STAYON_RELEASE_DIR/app-release-unsigned.apk"
scripts/check-apk.sh "$STAYON_RELEASE_DIR/StayOn-1.1.3.apk"
"$STAYON_BUILD_TOOLS/apksigner" verify --print-certs "$STAYON_RELEASE_DIR/StayOn-1.1.3.apk"
```

Ersetze Keystore-Pfad und Alias durch die Werte des bestehenden Release-Schlüssels und gib das Passwort bei der Abfrage ein. Der private Schlüssel und seine Zugangsdaten gehören außerhalb des Repositorys. Prüfe den ausgegebenen SHA-256-Zertifikatfingerabdruck gegen die bisherige Release-APK. Das Skript prüft Signatur und Manifestmerkmale, der Zertifikatsvergleich prüft die Update-Kompatibilität. [Android-Dokumentation zu apksigner](https://developer.android.com/tools/apksigner), [Android-Regeln für Updates](https://developer.android.com/google/play/app-updates)

Führe mit der signierten APK die [Geräteabnahme](specification.md#abnahme-der-fertigen-apk) durch. Lade die abgenommene APK als Asset in die [GitHub Releases](https://github.com/oliverbenduhn/StayOn/releases) hoch. Wer die App installiert, lädt die APK dort herunter und öffnet sie auf dem Android-Gerät. Falls Android danach fragt, erlaube der verwendeten Download- oder Datei-App, die APK zu installieren.

## Installation und Fehlerdiagnose

| Symptom | Prüfung |
| --- | --- |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | Für dieselbe Application ID muss die installierte APK mit demselben Zertifikat signiert sein. Debug- und Release-APK teilen die ID `de.obxy.stayon`, verwenden aber unterschiedliche Schlüssel. Nutze ein separates Testgerät oder einen Emulator. Eine Deinstallation löscht die lokalen Einstellungen. |
| `INSTALL_FAILED_VERSION_DOWNGRADE` | Vergleiche den Versionscode der installierten App mit der neuen APK. Verwende für ein reguläres Update einen höheren Code. |
| Kachel fehlt | Öffne StayOn und tippe auf **Kachel hinzufügen** oder suche **Bildschirm an** beim Bearbeiten der Schnelleinstellungen. |
| Kachel bleibt **Inaktiv** | Prüfe beim Reproduzieren die Meldungen zu `StayOnTile` und `StayOnService`. Der Befehl unten zeigt Meldungen beider Tags. |
| Benachrichtigung oder Kaffeetasse fehlt | Prüfe in StayOn und in den Android-Benachrichtigungseinstellungen die Berechtigung und den Kanal **StayOn-Sitzung**. Die Option **Über Benachrichtigung deaktivieren** steuert die Aktion. |

```sh
adb logcat -s StayOnTile StayOnService
```

## Hintergrundarbeit und Wiederherstellung

Die einzige von der App geplante Hintergrundarbeit ist die Ablaufprüfung für eine laufende Sitzung mit Zeitgrenze. Das Beenden der Sitzung entfernt Callback und Alarm. Nach einem Neustart startet der Dienst keine frühere Sitzung. [Sitzungszustand und Zeitgrenze](architecture.md#persistierte-einstellungen-und-sitzungszustand)

Ein Update über die bestehende Installation erhält die Einstellungen. Das [Manifest](../app/src/main/AndroidManifest.xml) setzt `allowBackup="false"`, und die [Datenextraktionsregeln](../app/src/main/res/xml/data_extraction_rules.xml) schließen Preferences von Cloud-Backup und Gerätetransfer aus. StayOn hat keinen eigenen Export oder Restore. Nach Deinstallation oder Gerätewechsel lassen sich die Einstellungen nach der Installation manuell neu setzen.
