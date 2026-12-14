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
