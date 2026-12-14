# StayOn zwischen GitHub und Google Play aktualisieren

Stand 14. Dezember 2026 · [Update-Kompatibilität zwischen GitHub und Play untersuchen](https://github.com/oliverbenduhn/StayOn/issues/11)

## Befund an den veröffentlichten APKs

Alle fünf GitHub-APKs tragen die App-ID `de.obxy.stayon` und dasselbe Signaturzertifikat. Die Versionscodes steigen von [1.0.0 · 2](https://github.com/oliverbenduhn/StayOn/releases/tag/v1.0.0) über [1.1.0 · 3](https://github.com/oliverbenduhn/StayOn/releases/tag/v1.1.0), [1.1.1 · 4](https://github.com/oliverbenduhn/StayOn/releases/tag/v1.1.1) und [1.1.2 · 5](https://github.com/oliverbenduhn/StayOn/releases/tag/v1.1.2) auf [1.1.3 · 6](https://github.com/oliverbenduhn/StayOn/releases/tag/v1.1.3).

Mit Android Build Tools 36.0.0 je APK über `aapt2 dump badging` und `apksigner verify --verbose --print-certs` geprüft. Der SHA-256-Fingerabdruck des Zertifikats ist `65c992138383e49662f04ff0104147bb91bbd6dea8c727d756403388d0d0005e`. Die veröffentlichte Dateiprüfsumme für 1.1.3 stimmt ebenfalls. Der öffentliche RSA-Schlüssel mit 3072 Bit erfüllt die [Größenvorgabe für eigene Play-Schlüssel](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en).

## Bedingungen für den Kanalwechsel

- Android akzeptiert bei gleicher App-ID und passender Signatur auch einen anderen Installer. Der Versionscode muss mindestens gleich sein. Play bietet ein Update erst bei höherem Code an. Die App muss für Gerät und Nutzer verfügbar und normalerweise bereits in der Play-Bibliothek eines aktiven Kontos sein. Eine reine GitHub-Installation garantiert daher kein automatisches Play-Update. [Android zu kanalübergreifenden Updates](https://developer.android.com/google/play/app-updates)
- Vorschlag für beide Kanäle einschließlich Testversionen: eine gemeinsame aufsteigende Folge führen. Bei unverändertem Stand ist 7 der nächste Kandidat. Bereits auf Play verwendete Codes ausschließen. Bei identischem Stand in beiden Kanälen ist der Wechsel über das nächste höhere Release testbar. [Android-Versionierung](https://developer.android.com/studio/publish/versioning)
- Wer die App-ID wechselt, veröffentlicht eine separate App. Ein fremdes Signaturzertifikat bei gleicher ID verhindert das direkte Update, außer bei gültigem Rotationsnachweis. Eine Deinstallation löscht App-Daten. [Android-Updatebedingungen](https://developer.android.com/google/play/app-updates)

## Wahl vor der ersten Play-Veröffentlichung

1. **Bestehenden Schlüssel übernehmen.** Wenn der private 1.x-Schlüssel verfügbar ist, bei Einrichtung von Play App Signing die eigene App-Signatur wählen und den Schlüssel verschlüsselt per PEPK übertragen. Für GitHub eine gesicherte eigene Kopie behalten. Einen separaten Upload-Schlüssel für das App Bundle verwenden. Dessen Reset ändert die ausgelieferte Signatur nicht. Google gibt den hinterlegten privaten App-Signaturschlüssel nicht wieder heraus. [Play-Einrichtung](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en) und [Android-Schlüsselverwaltung](https://developer.android.com/studio/publish/app-signing)
2. **Neuen Google-Schlüssel wählen.** Die von Play [signierte universelle APK](https://support.google.com/googleplay/android-developer/answer/9844279?hl=en) ließe sich auch auf GitHub verteilen. Ohne gültige Rotation fehlt jedoch die Kompatibilität mit 1.x. Den alten Schlüssel allein für den Upload zu verwenden löst das Problem nicht, weil Google die Installationsdateien mit dem App-Signaturschlüssel signiert. [Signaturrollen](https://developer.android.com/studio/publish/app-signing)

## Ausstehender Nachweis

Vor der Auswahl den Zugriff auf den privaten 1.x-Schlüssel durch eine lokale Probesignatur bestätigen. Den Fingerabdruck des App-Signaturzertifikats in Play Console und der GitHub-APK mit dem obigen Wert vergleichen. Kontozustand, Schlüsselverfügbarkeit und Geräteverhalten wurden hier nicht geprüft.

Für die [Geräteabnahme](../specification.md#abnahme-der-fertigen-apk) eine signierte 1.x-APK mit geänderten Einstellungen auf die jeweils höhere GitHub- und Play-Testversion aktualisieren. Anschließend beide Kanalwechsel mit steigendem Versionscode ohne Deinstallation prüfen. Je Schritt Einstellungen, inaktive Sitzung nach Prozessneustart und Bedienung über die Kachel kontrollieren.
