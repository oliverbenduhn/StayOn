# StayOn-Dokumentation

| Seite | Inhalt |
| --- | --- |
| [Quickstart](../README.de.md#lokal-bauen-und-starten) | SDK einrichten, Debug-APK bauen, App starten und lokal prüfen |
| [Roadmap für StayOn 2.0](roadmap.md) | Produktziele, neun Phasen, Abnahmekriterien und Wartungsaufwand |
| [Spezifikation und Abnahme](specification.md) | Bedienung, Sollverhalten und Prüffälle für Android 13 und Pixel 7 Pro unter Android 17 |
| [Tassenmotive](mascot.md) | Herkunft der Vektorgrafiken und Prüfung der Systemsymbole |
| [Teststrategie](testing.md) | JVM-Tests, Android-System-UI und Zuordnung zur Geräteabnahme |
| [Geräte-Testartefakte](qa-journeys.md) | Bildschirmaufnahmen, UI-Hierarchie und Timeout-Diagnose |
| [Regressionslauf](regression.md) | Emulatorprofile, Bildvergleiche und Freigabe der Referenzbilder |
| [Architektur und Datenmodell](architecture.md) | Android-Einstiegspunkte, Sitzungsablauf, Ereignisse und Einstellungen |
| [Betrieb und Releases](operations.md) | Build-Konfiguration, Signierung, Installation, Diagnose und Wiederherstellung |
| [Freigabebericht](acceptance.md) | Leistungsmessung, Pflichtnachweise und Bewertung |
| [Glossar](../GLOSSARY.md) | StayOn-Sitzung und maximale Einschaltdauer |
| [AGENTS.md](../AGENTS.md) | Änderungs- und Prüfpfade für KI-Agenten |
| [Datenschutz](privacy/de.html) · [Privacy](privacy/index.html) | Statische Fassungen für GitHub Pages |

Bei Änderungen die Texte in `app/src/main/res/values*/privacy.xml` mit der fertigen APK und ihren Berechtigungen abgleichen. Im Repository-Stamm mit `python3 scripts/privacy-pages.py` beide Webseiten neu erzeugen. Bei Veröffentlichung aus `docs/` liegt die Erklärung unter `/StayOn/privacy/`.
