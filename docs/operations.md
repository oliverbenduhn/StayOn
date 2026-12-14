# Betrieb und Releases

## Build-Konfiguration

StayOn verwendet den [Gradle Wrapper](../gradle/wrapper/gradle-wrapper.properties) mit Gradle 9.1.0, Kotlin 2.3.20 und das Android Gradle Plugin 9.0.1. [`app/build.gradle.kts`](../app/build.gradle.kts) setzt die Application ID `de.obxy.stayon`, `minSdk = 33` sowie `compileSdk = 36` und `targetSdk = 36`.

| Einstellung | Verwendung |
| --- | --- |
| `ANDROID_HOME` | SDK-Pfad für lokale Builds und die APK-Prüfung. Das Skript akzeptiert auch `ANDROID_SDK_ROOT` als Fallback. |
| `sdk.dir` in `local.properties` | Alternativer SDK-Pfad für Gradle, den Android Studio beim Öffnen des Projekts einrichten kann. Die Datei ist lokal und wird vom APK-Prüfskript nicht gelesen. |
| `stayOnVersionCode` | Optionale Gradle-Eigenschaft für den positiven Versionscode. Standard im Checkout ist `7`. |
| `stayOnVersionName` | Optionale Gradle-Eigenschaft für die sichtbare Version. Standard im Checkout ist `2.0.0`. |

Der Release-Schlüssel bleibt lokal. Auf dem Gerät läuft StayOn offline und benötigt keine Zugangsdaten zur Laufzeit.

## Schrift

StayOn verwendet die Systemschrift von Android. Bei neuen Sprachen die Zeichenabdeckung und die Darstellung mit bis zu 200 % Schriftgröße prüfen.

## Release erstellen

Für StayOn 2.0 gilt das [Freigabeverfahren aus #25](https://github.com/oliverbenduhn/StayOn/issues/25). Die folgenden Befehle bilden den lokalen Teil nach den erfolgreichen Vorprüfungen für den Commit des Versions-Tags ab. Mit Python 3.10+, Java 17 und Android Build Tools 36.0.0 im sauberen Repository-Stamm ausführen. Für spätere Releases Versionscode und Referenzversion samt Testdaten auf die jeweils letzte Veröffentlichung anheben.

Der lokale, ausschließlich für den Eigentümer zugängliche Ordner `STAYON_SIGNING_DIR` enthält den bisherigen Keystore `release.p12` und die Passwortdatei `password`. Beide bleiben außerhalb von Git, CI und Release-Archiv. Das Skript baut aus einer separaten Kopie des geprüften Commits. Es kontrolliert Alignment, Signatur, Zertifikat, App-ID, Mindest-API, Offline-Vertrag, Versionsname und Versionscode. Die Prüfsumme bezieht sich auf die signierte Datei. Im neuen Zielverzeichnis liegen außerdem das passende R8-Mapping und die Build-Herkunft.

```sh
version=2.0.0
out="$HOME/stayon-archive/$version"
scripts/release.py build "$(git rev-parse "v$version^{commit}")" "$version" "$out"
(cd "$out" && sha256sum -c "StayOn-$version.apk.sha256")
scripts/release.py verify "$out/StayOn-$version.apk" "$version"
```

### Sicherung und Wiederherstellung

Keystore verschlüsselt auf einem unabhängigen Offline-Datenträger sichern und Zugangsdaten separat im Passwortmanager verwahren. Auf einem vertrauenswürdigen lokalen System in ein neues privates Verzeichnis wiederherstellen, dieses über `STAYON_SIGNING_DIR` auswählen und den Build mit einem separaten Probeverzeichnis wiederholen. Die Prüfung muss das Zertifikat von 1.1.3 bestätigen. Datum, verantwortliche Person, Zertifikatfingerabdruck und Ergebnis vertraulich protokollieren. Die Probe-APK nie verteilen. Wiederhergestellte Arbeitskopien anschließend entfernen. Eine erfolgreiche Signatur mit dem Originalschlüssel allein belegt keine Wiederherstellung.

### Neuinstallation und Update

Einen ausschließlich für diese Prüfung vorgesehenen, entsperrten Emulator mit deutscher oder englischer Sprache, Standardgröße und ohne StayOn verwenden. Keine persönlichen Daten verwenden. Das Skript installiert die neue APK frisch, prüft die Standardwerte und entfernt diese eigene Installation. Anschließend installiert es die [veröffentlichte 1.1.3](https://github.com/oliverbenduhn/StayOn/releases/tag/v1.1.3) nach SHA-256-Abgleich, ändert die Einstellungen, startet die Sitzung und aktualisiert **ohne Deinstallation**. Die Kachel muss die Sitzung erneut starten und beenden können. Das Skript prüft den WakeLock und belässt die aktualisierte Installation auf dem Testemulator.

```sh
baseline="$HOME/Downloads/StayOn-1.1.3.apk"
./gradlew :app:assembleDebug
python3 scripts/test_release.py "$baseline" app/build/outputs/apk/debug/app-debug.apk
scripts/release.py update "$baseline" "$out/StayOn-$version.apk" "$version" emulator-5554
```

Die Negativtests benötigen keinen privaten Release-Schlüssel. Die [vollständige Geräteabnahme](specification.md#abnahme-der-fertigen-apk) und Freigabe durch den Projektinhaber bleiben erforderlich.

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
