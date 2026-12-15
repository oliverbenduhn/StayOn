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

Nur ein bewusst gesetzter Versions-Tag `vX.Y.Z` startet die Release-Prüfung. Der [Regressionsworkflow](../.github/workflows/regression.yml) führt dafür die volle Matrix aus. Andere Auslöser der Regression erteilen keine Release-Freigabe. Der Tag muss lokal und auf GitHub auf denselben Commit zeigen. Vor dem Signieren diesen Commit auschecken und `RUN_ID` auf die numerische Lauf-ID aus der URL des erfolgreichen Tag-Laufs setzen. Die GitHub CLI `gh` muss Zugriff auf das Repository haben.

Für einen lokalen Build ohne Signierung stehen die Gradle-Aufgaben im [Quickstart](../README.de.md#lokal-bauen-und-starten) und in der [Teststrategie](testing.md#jvm-und-apk).

Der lokale, ausschließlich für den Eigentümer zugängliche Ordner `STAYON_SIGNING_DIR` enthält den bisherigen Keystore `release.p12` und die Passwortdatei `password`. Beide bleiben außerhalb von Git, CI und Release-Archiv. Das Skript baut aus einer separaten Kopie des geprüften Commits. Es kontrolliert Alignment, Signatur, Zertifikat, App-ID, Mindest-API, Offline-Vertrag, Versionsname und Versionscode. Die Prüfsumme bezieht sich auf die signierte Datei. Im neuen Zielverzeichnis liegen außerdem das passende R8-Mapping und die Build-Herkunft.

```sh
version=2.0.0
out="$HOME/stayon-archive/$version"
scripts/draft.py --preflight "v$version" "${RUN_ID:?ID des Tag-Laufs fehlt}" &&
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

### Archiv, Generalprobe und Entwurf

Die folgenden Schritte laufen im selben sauberen Checkout. Die [Abnahme](acceptance.md) gehört zu genau der lokal signierten APK. Das private Archiv `$out` dauerhaft je Version sichern. Darin zusätzlich zu APK, SHA-256, `mapping.txt` und `provenance.json` aufbewahren

- `acceptance.json`, `measurements.json`, die darin referenzierten Prüfprotokolle sowie den neu erzeugten `report.md`
- `recovery.md` mit Build-Umgebung, Werkzeugversionen, Sicherungsort und Ergebnis der Wiederherstellungsprobe, ohne Geheimnisse
- `changes.de.md` und `changes.en.md` mit den jeweiligen Änderungen

Die Build-Herkunft enthält den Hash des R8-Mappings. Den Bericht, die beiden Änderungstexte und Dateinamen vor dem Upload auf personenbezogene Daten und vertrauliche Angaben prüfen. Die Texte aus den Eingabefeldern des Berichts sind öffentlich. Rohdaten, interne Belege und lokale Werkzeugdaten bleiben im Archiv. Temporäre Fehlerberichte und Bildvergleiche nach 14 Tagen löschen.

```sh
# Leseprüfung auf GitHub und lokale Vorschau, ohne Schreibzugriff
scripts/draft.py "$out" "$RUN_ID"

# Erst nach Prüfung der Vorschau mit Schreibzugriff ausführen
scripts/draft.py "$out" "$RUN_ID" --draft
```

Der zweite Aufruf erzeugt ausschließlich einen GitHub-Entwurf. Er gleicht die SHA-256 aller sechs öffentlichen Dateien mit GitHub ab. Dies umfasst die abgenommene APK aus dem Archiv, die Prüfsummendatei, beide Änderungstexte, den Bericht und die öffentliche Herkunft mit Tag, Commit, Version und Regressionslauf. Ein bestehender Entwurf wird nur bei übereinstimmenden Texten und Dateien um fehlende Dateien ergänzt. Nach einer technischen Störung denselben Aufruf wiederholen. Bei Abweichungen die Ursache klären, betroffene Prüfungen erneuern und den Bericht erneut prüfen. Das Skript überschreibt keine Dateien auf GitHub.

Für die erste Generalprobe die erfolgreiche Entwurfsprüfung mit dem Lauf und der SHA-256 im privaten Protokoll festhalten. Die Generalprobe endet hier. Auch nach erfolgreicher Prüfung bleibt der Entwurf unveröffentlicht. Ausschließlich der Projektinhaber veröffentlicht den geprüften Entwurf ausdrücklich in GitHub. Eine Korrektur nach Veröffentlichung braucht einen neuen Tag, eine höhere Versionsnummer und einen höheren Versionscode. Die letzte Version vor 2.0 ist 1.1.3 mit Code 6. Für spätere Updates liest das Skript den Code aus der öffentlichen Herkunft der letzten Version.

`python3 scripts/test_draft.py` simuliert den Ablauf ohne echten Schlüssel oder GitHub-Zugriff. Diese Tests ersetzen die Generalprobe mit echten Nachweisen nicht.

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
