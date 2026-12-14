# Übersetzungen in Prüfung

Die vier KI-gestützten Entwürfe für StayOn 2.0 liegen außerhalb der App. Die reguläre APK enthält Englisch als Rückfallsprache und Deutsch. Die Freigabe erfolgt für jede Sprache einzeln nach [Beschluss #19](https://github.com/oliverbenduhn/StayOn/issues/19#issuecomment-7694151885).

| Sprache | Ressourcen und AAPT2 | Schmale Ansicht bei 100 und 200 % | Sprachprüfung und Android-Systemoberflächen | Freigabe |
| --- | --- | --- | --- | --- |
| Spanisch (es) | bestanden | bestanden | offen | zurückgestellt |
| Französisch (fr) | bestanden | bestanden | offen | zurückgestellt |
| Italienisch (it) | bestanden | bestanden | offen | zurückgestellt |
| Portugiesisch (pt-BR) | bestanden | bestanden | offen | zurückgestellt |

## Technische Prüfung

Im Projektstamm mit Android SDK ausführen.

```sh
scripts/check-translations.py
"$ANDROID_HOME/build-tools/36.0.0/aapt2" compile --dir translations -o /tmp/stayon-drafts.zip
scripts/preview-translations.sh
```

Der erste Befehl vergleicht auch die Entwürfe mit den englischen Ressourcen einschließlich Kachel, Benachrichtigung, Sitzungsende, Bedienungshilfen und Datenschutz. Er prüft Schlüssel, Platzhalter und Pluralformen. AAPT2 kompiliert alle acht XML-Dateien. Die Vorschau verwendet eine temporäre Projektkopie mit den Entwürfen nur im Debug-Build. Robolectric rendert den ersten Bildschirm unter API 33 bei 320 dp Breite und prüft Kachelname, Minutentext, sichtbare Zeichen, Textauslassungen und Zeilenhöhe. Die PNGs liegen unter `app/build/reports/translations/`.

## Ergebnis vom 14. Dezember 2026

Alle vier Robolectric-Tests bestanden. Für jede Sprache entstanden zwei Aufnahmen der Einstellungsseite bei 320 dp Breite. Die Prüfung umfasst den lokalisierten Kachelnamen, die Formatierung von 30 Minuten und die sichtbaren Texte dieser Seite. Alle acht XML-Dateien bestanden die Ressourcenprüfung und die AAPT2-Kompilierung. Der Testlauf verwendete vorübergehend identische Kopien der Entwürfe im Debug-Quellbaum. Die Kopien wurden danach entfernt.

Die Werte in der Tabelle gelten nur für diese automatisierten Prüfungen. Die tatsächliche Darstellung in Androids Schnelleinstellungen und Benachrichtigungen, der Countdown, weitere Zustände und das unabhängige Sprachreview bleiben für alle vier Sprachen offen. Die Entwürfe bleiben deshalb außerhalb der ausgelieferten Ressourcen.

## Vor der Freigabe

- Jede Übersetzung unabhängig sprachlich gegenlesen lassen. Textstellen, Kürzungen und Ergebnis je Sprache dokumentieren.
- Auf Android mit der jeweiligen App-Sprache Einrichtung, Fehlermeldungen, Benachrichtigung, Kachel, Datenschutz, Sitzungsende, Zahlen und Restzeit unter und ab einer Stunde prüfen. Weitere Zustände bei 100 und 200 % Schriftgröße aufnehmen und auf Zeichenabdeckung, Umbrüche und Erreichbarkeit prüfen. Pseudolokalisierung und Rechts-nach-links-Darstellung ergänzend prüfen.
- Nach bestandener Prüfung den jeweiligen `values-*`-Ordner nach `app/src/main/res/` verschieben und das Sprachkürzel in `xml/locales_config.xml` aufnehmen. Für Brasilien heißt der Ordner `values-pt-rBR` und das Sprachkürzel `pt-BR`. Die technischen Prüfungen, Android Lint und die Geräteabnahme erneut ausführen.
