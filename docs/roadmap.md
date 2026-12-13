# StayOn 2.0 – Produktstrategie und Roadmap

Planungsstand vom 14. Dezember 2026 auf Basis von StayOn 1.1.2 und den lokalen Änderungen. Die [Spezifikation](specification.md) beschreibt das geltende Verhalten. Die folgenden Aufgaben sind offen. Versionsname, Aufwände, Designrichtungen und messbare Zielwerte sind Vorschläge zur Umsetzung.

> „Einfaches Programm ohne Bullshit, macht einfach was es soll.“

## Entscheidungen aus dem Strategie-Interview

StayOn soll als kostenlose Open-Source-App ein breites internationales Publikum erreichen. Der bestehende Funktionsumfang reicht aus. Im Alltag zählen Geschwindigkeit, Hochwertigkeit und Freude an der Bedienung. Die Reihenfolge der Prioritäten ist Bedienkomfort, visuelle Qualität, dann Tests und Veröffentlichung.

- **Gestaltung** – Die aktuelle Optik erreicht aus Sicht des Projektinhabers 4 von 10 Punkten. Ein vollständiger gestalterischer Neustart ist erwünscht. Besonders wichtig sind der erste Eindruck, haptisches Feedback und Mehrsprachigkeit.
- **Kontrolle** – Nur ausdrückliche Benutzeraktionen starten eine StayOn-Sitzung. Die vom Benutzer gewählten Regeln bestimmen den Ablauf. Keine kontextabhängige Aktivierung, Zeitpläne oder KI zur Laufzeit.
- **Eigenständigkeit** – Schlanke native Android-App ab Android 13, vollständig offline und ohne Internetberechtigung. Keine Konten, Cloud, externen APIs, Werbung, Abos oder Nutzungsanalyse. Widgets, zusätzliche Menüs und umfangreiche Theme-Auswahl liegen außerhalb des Ziels.
- **Technik** – Einfach und wartbar bleiben. Im Konfliktfall gewinnt nachweisbare Qualität. Möglichst viele Hersteller, Displaygrößen und Android-Versionen unterstützen.
- **Betrieb** – GitHub Releases und Google Play mit vollautomatisierten technischen Abläufen. Keine laufenden Kosten. Wenige Stunden Pflege pro Monat und längere Pausen sollen möglich sein.

## Ausgangslage und Umsetzung

Das einzelne App-Modul nutzt Kotlin 2.3.20, Java 17, Gradle 9.1.0, AGP 9.0.1, native Views und XML. Mindest-API ist 33, Ziel- und Compile-API sind 36. R8 und Ressourcenoptimierung sind aktiv. JUnit, Robolectric und UI Automator decken bereits wichtige Abläufe ab. Die Texte sind deutsch, die Veröffentlichung läuft bislang manuell.

Empfehlung für 2.0 ist, den [funktionalen Kern](architecture.md) zu erhalten. Dazu gehören die Sitzung im Dienst, die Zeitberechnung ab dem ursprünglichen Start mit der monotonen Systemuhr, kompatible Preferences, die Kachel und die Regressionstests. Für dieses Ziel ist kein Wechsel zu Compose, keine Datenbank, kein zusätzliches Framework und keine Aufteilung in weitere Module vorgesehen.

### Meilensteine und einmaliger Aufwand

| Phase | Ergebnis | Priorität | Stunden |
| --- | --- | --- | ---: |
| 0 | M1 · Gesicherter Ausgangsstand | P0 | 4–8 |
| 1 | M2 · Design und Markenidentität | P0 | 12–20 |
| 2 | M3 · Bedienerlebnis | P0 | 12–20 |
| 3 | M3 · Mehrsprachigkeit | P1 | 8–16 |
| 4 | M4 · Zuverlässigkeit und Gerätekompatibilität | P1 | 12–24 |
| 5 | M4 · Automatisierte Qualitätssicherung | P1 | 12–20 |
| 6 | M4 · Build und Veröffentlichung | P1 | 8–16 |
| 7 | M5 · Open Source und Google Play | P1 | 8–16 |
| 8 | M5 · Produktabnahme | P0 | 6–12 |
| **Gesamt** | | | **82–152** |

P0 bezeichnet die Schwerpunkte, P1 die weiteren geplanten Arbeiten. Externe Prüfzeiten, Übersetzungsreviews und die Beschaffung von Testgeräten sind separat einzuplanen. Technische Absicherung und Play-Vorbereitung können parallel zum Design beginnen.

### Phase 0 – Ausgangsstand sichern

- [ ] Lokale Änderungen an Symbolen, Schriften, Diensten, Tests und Dokumentation vom veröffentlichten Stand abgrenzen. Signierte 1.x-APK für Update-Tests sichern.
- [ ] [Teststrategie](testing.md) ausführen, bekannte Fehler und offene Geräteprüfungen dokumentieren. Alle relevanten Bildschirmzustände und Bedienabläufe aufnehmen.
- [ ] APK-Größe, Startzeit, Speicher und Energieverbrauch mit und ohne Sitzung auf einem benannten Referenzgerät messen. Den Verbrauch des Displays getrennt betrachten.
- [ ] Vorab die Signatur, den Diensttyp und die Kontovoraussetzungen aus Phase 7 prüfen.

**Abnahme** – Ein reproduzierbarer Vergleichsstand mit Messwerten, Bildern und bekannten Einschränkungen liegt vor.

### Phase 1 – Gestaltung neu entwickeln

- [ ] Drei Entwürfe mit denselben Zuständen vergleichen. „Silent Luxury“ nutzt warme Flächen, großzügige Abstände und elegante Typografie. „Precision“ betont Geometrie und Kontrast. „Soft Minimal“ arbeitet mit weichen Formen und natürlichen Farben. Erste Arbeitshypothese ist eine Kombination der ersten beiden Richtungen.
- [ ] Die Tasse mit einer Lichtquelle, einem reduzierten Display und einem abstrakten Wachsymbol vergleichen. Wiedererkennbarkeit und Unterscheidbarkeit von aktiv und inaktiv bei kleinen Größen prüfen.
- [ ] Adaptive und monochrome Launcher-Icons, Kachel, Benachrichtigung, Store-Icon und GitHub-Logo gemeinsam beurteilen. Android bestimmt Teile der Systemdarstellung.
- [ ] Farben für hell und dunkel, Schriftfamilien, Hierarchie, Abstände, Konturen, Fokus, Bewegung und Haptik dokumentieren. Die drei bestehenden Schriftfamilien neu bewerten.
- [ ] Start, Einrichtung, Einstellungen, laufende und beendete Sitzung, Berechtigungen und Fehler für Smartphone, Tablet und Querformat gestalten.

**Abnahme** – Drei vergleichbare Entwürfe liegen vor. Die ausgewählte Richtung funktioniert in beiden Helligkeitsmodi und erreicht beim Projektinhaber mindestens 9 von 10 Punkten.

### Phase 2 – Bedienung und erster Eindruck

- [ ] Auf der Einstellungsseite den Nutzen sofort erklären und „Kachel hinzufügen“ hervorheben. Nach dem Android-Dialog den tatsächlichen Erfolg anzeigen. Keine mehrseitige Einführung oder vorgeschaltete Berechtigungsabfrage.
- [ ] Nach Einrichtung die Bereitschaft zeigen. Bei aktiver Sitzung haben Status, verbleibende Zeit oder „Unbegrenzt“ Vorrang. Bei verweigerter Berechtigung die Auswirkung erklären. Die Kachel bleibt bedienbar.
- [ ] Bei Dauerwahl, Schaltern und Sitzungsende kurze native Rückmeldungen prüfen. Systemvorgaben beachten und doppelte Haptik vermeiden. Auf echten Geräten testen.
- [ ] Auswahl und Zustandswechsel unmittelbar anzeigen. Übergänge dürfen Eingaben nie blockieren und müssen auch bei deaktivierten Animationen funktionieren.
- [ ] Texte kürzen, Begriffe mit dem [Glossar](../GLOSSARY.md) abgleichen und bei Fehlern den nächsten möglichen Schritt nennen.

**Abnahme** – Beim ungestörten Erstversuch sollen neue Nutzer innerhalb von 15 Sekunden ab Öffnen die erste Sitzung über die Kachel starten können. Ohne Hilfestellung testen und Stolperstellen protokollieren.

### Phase 3 – Internationalisierung

- [ ] Deutsch und Englisch zuerst vollständig prüfen. Englische Standardressourcen und separate deutsche Ressourcen als Fallback-Konzept bewerten. Projektkonventionen in AGENTS.md entsprechend aktualisieren.
- [ ] Android-Sprachwahl, Pluralformen, Zeit- und Zahlenformate, Kachel, Benachrichtigungen und Store-Texte einbeziehen.
- [ ] Zeichenabdeckung der verkleinerten Schriften, lange Texte, große Schrift, Pseudolokalisierung und Rechts-nach-links-Layouts prüfen. Fehlende Texte und falsche Platzhalter automatisch erkennen.
- [ ] Danach Französisch, Spanisch, Italienisch und Portugiesisch erwägen, anschließend Niederländisch, Polnisch und Türkisch. Arabisch, Japanisch und Koreanisch zusätzlich für Layouttests berücksichtigen.

**Abnahme** – Nur geprüfte Übersetzungen ausliefern. Keine fest codierten UI-Texte, fehlenden Zeichen oder abgeschnittenen Beschriftungen.

### Phase 4 – Zuverlässigkeit und Gerätekompatibilität

- [ ] Doppeltipps, Sperren, Entsperren, Display-Timeout, Daueränderungen, App-Wechsel, Prozessende, Neustart, Energiesparmodus, Updates, Kachelentfernung und Berechtigungsentzug prüfen.
- [ ] Bestehenden SCREEN_DIM_WAKE_LOCK und die beiden Dienststartpfade für Android 13 und ab Android 14 auf realen Geräten untersuchen.
- [ ] Ab API 33 bis zur aktuellen stabilen Android-Version testen. Pixel, Samsung One UI, Xiaomi HyperOS und OnePlus OxygenOS priorisieren. Weitere Geräte wie Motorola und Sony über freiwillige Tests einbeziehen. Emulatoren und reale Nachweise getrennt ausweisen.
- [ ] Kleine und große Smartphones, Tablets, Foldables, Hoch- und Querformat sowie Multi-Window abdecken.

**Vorläufige Messziele** – Release-APK unter 2 MB, Kaltstart unter 500 ms und sichtbare Reaktion in der App unter 100 ms auf dem Referenzgerät. Nach Phase 0 überprüfen. Keine periodischen Aufgaben im Ruhezustand, keine verbleibenden WakeLocks oder Sitzungsalarme nach Sitzungsende, keine Internetberechtigung und keine bekannten reproduzierbaren Abstürze.

### Phase 5 – Qualität automatisch prüfen

- [ ] Bei jeder Änderung Build, JVM-Tests, Android Lint, APK-Verträge, Übersetzungen, Emulator-Abläufe und visuelle Regression prüfen.
- [ ] Referenzbilder für Erstinstallation, eingerichtete App, aktive und unbegrenzte Sitzung sowie verweigerte Berechtigung mit hellen und dunklen Farben, großer Schrift, mehreren Sprachen und Displaygrößen vergleichen. Abweichungen vor Übernahme neuer Referenzen bewerten.
- [ ] TalkBack, Fokusreihenfolge, Zustandsbeschreibungen, Kontraste, mindestens 48 dp große Berührungsflächen, Tastatur, Switch Access sowie Bedienung ohne Farbe und Bewegung prüfen.
- [ ] Vor Veröffentlichung die Android-Matrix erweitern, Leistung, Akku und WakeLocks messen, Update und optimierte APK testen. Bei relevanten Änderungen zusätzlich die [Geräteabnahme](specification.md#abnahme-der-fertigen-apk) durchführen.

**Abnahme** – Für jede Prüfung gibt es einen nachvollziehbaren Bericht. Offene manuelle Prüfungen bleiben sichtbar.

### Phase 6 – Build und Veröffentlichung automatisieren

- [ ] GitHub Actions für Push und Pull Requests einrichten. Kostenfreien Ausführungsrahmen und Kostenlimits vor Aktivierung prüfen.
- [ ] Nach bewusst gesetztem Release-Tag die Prüfungen ausführen, optimierte APK und Android App Bundle bauen, signieren und verifizieren.
- [ ] GitHub Release mit APK, SHA-256-Prüfsummen, Änderungsprotokoll und Versionsdaten erzeugen. Testergebnisse, Build-Herkunft und R8-Mapping nachvollziehbar archivieren.
- [ ] App Bundle zunächst in einen Play-Test-Track übertragen. Produktionsverteilung nach bestandenen Prüfungen automatisieren. Externe Freigaben und manuelle Gerätebefunde berücksichtigen.
- [ ] Abhängigkeitsupdates bündeln, Toolchain-Änderungen testen, Ziel-API überwachen und regelmäßig vollständige Prüfläufe ausführen.

**Abnahme** – Ein Probelauf erzeugt verifizierbare Artefakte. Ein fehlgeschlagener Test verhindert die Veröffentlichung.

### Phase 7 – Open Source und Google Play

- [ ] Projektlizenz bewusst wählen. Apache 2.0 ist ein Vorschlag. README mit Logo, Nutzen, Screenshots, Download, Play-Link, Bedienung, Datenschutz, Kompatibilität, Build und Lizenz ergänzen.
- [ ] Beiträge, Sicherheitsmeldungen, Datenschutz, Änderungen und Gerätekompatibilität dokumentieren. Vorlagen für Issues und Pull Requests sowie lokalisierte Store-Metadaten vorbereiten.
- [ ] Store-Icon, Titelgrafik, Screenshots, Kurzbeschreibung, Datenschutzerklärung, Angaben zur Datensicherheit und Berechtigungsbegründungen aufeinander abstimmen.
- [ ] Bestehende Signatur für kanalübergreifende Updates bei [Play App Signing](https://developer.android.com/studio/publish/app-signing) berücksichtigen. Upgrade von signierter 1.x-APK prüfen.
- [ ] Für den [Vordergrunddienst](https://support.google.com/googleplay/android-developer/answer/13392821?hl=de) vom Typ specialUse die Begründung und das Demonstrationsvideo vorbereiten. Zulassung ist offen.
- [ ] Vor Einreichung die aktuellen [Kontobedingungen](https://support.google.com/googleplay/android-developer/answer/6112435?hl=de) und [Testpflichten](https://support.google.com/googleplay/android-developer/answer/14151465?hl=de) prüfen. Zum Planungsstand bei Neuregistrierung einmalig 25 USD berücksichtigen. Für betroffene private Konten nach dem 13. November 2023 mindestens zwölf durchgehend teilnehmende Personen über 14 Tage einplanen.

**Abnahme** – GitHub- und Store-Materialien liegen vor. Signaturkompatibilität ist nachgewiesen und externe Freigaben sind dokumentiert.

### Phase 8 – Produktabnahme

| Bereich | Maximale Punkte |
| --- | ---: |
| Visuelle Qualität | 20 |
| Bedienkomfort | 15 |
| Funktionale Zuverlässigkeit | 20 |
| Erster Eindruck | 10 |
| Performance und Akkuverbrauch | 10 |
| Barrierefreiheit | 5 |
| Internationalisierung | 5 |
| Gerätekompatibilität | 5 |
| Qualitätssicherung | 5 |
| Veröffentlichung und Dokumentation | 5 |
| **Gesamt** | **100** |

- [ ] Bewertung mit Nachweisen festhalten. Ziel sind mindestens 95 von 100 Punkten und eine persönliche Designbewertung von mindestens 9 von 10.
- [ ] Alle automatisierten Prüfungen und die relevante Geräteabnahme bestehen. Update von 1.x ohne Einstellungsverlust nachweisen.
- [ ] Kritische Fehler, ungeklärte visuelle Regressionen, verbleibende WakeLocks und Internetberechtigung schließen eine Freigabe unabhängig von der Punktzahl aus.

## Pflege nach der Veröffentlichung

Monatliche Planwerte sind 15 Minuten für Testberichte und je 30 Minuten für Abhängigkeiten, Rückmeldungen, Kompatibilität und kleinere Releases. Das ergibt rund zwei bis drei Stunden. Neue Android-Versionen, Herstellerfehler und geänderte Store-Vorgaben können zusätzlichen Aufwand verursachen. Die installierte App soll auch bei längeren Pflegepausen eigenständig funktionieren.
