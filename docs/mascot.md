# Tassenmotive für StayOn 2.0

Die Android-Ressourcen beruhen auf dem privaten Grafikarchiv vom 14. Dezember 2026. Der [Herkunftsnachweis](https://github.com/oliverbenduhn/StayOn/issues/32#issuecomment-7695585746) ordnet die Vektorzeichnungen dem in Gemini per Textprompt erzeugten Tassenmotiv von Variante F zu. Für die Grafiken gelten die [gesonderten Nutzungsbedingungen](https://github.com/oliverbenduhn/StayOn/issues/33#issuecomment-7695651832).

| [Android-Ressource](../app/src/main/res/drawable) | Archivvorlage |
| --- | --- |
| `mascot_active`, `mascot_inactive`, `mascot_ready`, `mascot_success`, `mascot_error` | Jeweils `stayon-<Zustand>.svg` |
| `ic_launcher` | Adaptives Symbol aus den folgenden drei Ebenen |
| `launcher_background`, `launcher_foreground` | `stayon-launcher-background.svg`, `stayon-launcher-foreground.svg` |
| `ic_monochrome` | `android/ic_monochrome.xml` |
| `ic_coffee_cold` | `android/ic_tile_inactive.xml` |
| `ic_coffee_hot` für Kachel und Benachrichtigung | `android/ic_tile_active.xml`, identisch mit `android/ic_notification.xml` |

Die farbigen SVGs sind als Android-Vektoren mit Ellipsen aus Kreisbögen umgesetzt. Die Farbverläufe in `res/color/cup_*.xml` verwenden angepasste absolute Koordinaten. Im aktiven Motiv sind die Augen und der Dampf für die Bewegung gruppiert. Die Systemgrafiken verwenden die XML-Dateien aus dem Archiv.

Beim Austausch der Motive die Ebenen der adaptiven Grafik auf mehreren Launcher-Masken prüfen. Für Kachel und Benachrichtigung die kleinen monochromen Symbole mit und ohne Dampf prüfen. Die automatisierten Rastertests ergänzen die Sichtprüfung auf Geräten.

## Prüfung

`./gradlew :app:testDebugUnitTest --tests '*MascotTest'` zeichnet alle fünf Zustände mit Robolectric unter API 33. Bei 16, 20, 24 und 32 Pixeln müssen die drei Dampfwellen auch ohne Farbe getrennt erkennbar sein. Die untere Tassenhälfte bleibt für beide Kachelzustände identisch. Für die farbige und die monochrome Launcher-Ebene prüft der Test den gemeinsamen kreisförmigen Schutzbereich von 66 dp innerhalb der 108-dp-Fläche.

Für die Geräteabnahme beide Kachelzustände ohne zweite Textzeile vergleichen, die laufende Benachrichtigung prüfen und das Launcher-Symbol unter runder und abgerundet quadratischer Maske jeweils mit und ohne Systemfärbung ansehen. Android-Version, Launcher und beobachtetes Ergebnis im Freigabebericht festhalten.

Das [GitHub-Logo](images/stayon.svg) entspricht dem aktiven Motiv aus dem [Grafikverzeichnis](https://github.com/oliverbenduhn/StayOn/issues/32). Die vier README-Aufnahmen in `docs/images/` zeigen die Debug-APK 2.0.0 aus Commit `8baa3c5` auf einem Android-13-Emulator (Google APIs, 360 × 800 dp). Die [Grafikbedingungen](../GRAPHICS.md) gelten auch für diese Dateien.
