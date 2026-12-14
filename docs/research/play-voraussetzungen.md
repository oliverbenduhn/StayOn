# Google Play für StayOn 2.0

Recherche vom 14. Dezember 2026 zum [Stand 1.1.3](https://github.com/oliverbenduhn/StayOn/tree/8884884). Die Ziel-API passt. Offen sind die kontobezogenen Nachweise, die Platzierung der Datenschutzerklärung und die Anerkennung des Vordergrunddienstes. Vor der Einreichung die verlinkten Anforderungen erneut prüfen.

## Konto und Zeitplanung

- Bei Neuregistrierung fallen einmalig 25 USD an. Identität und Kontaktdaten verifizieren. Bei einem persönlichen Konto den Gerätenachweis über die Play-Console-App prüfen. Organisationen benötigen im Regelfall eine D-U-N-S-Nummer. [Registrierung](https://support.google.com/googleplay/android-developer/answer/6112435?hl=en) und [Kontodaten](https://support.google.com/googleplay/android-developer/answer/13628312?hl=en)
- Für persönliche Konten, die nach dem 13. November 2023 angelegt wurden, müssen beim Antrag mindestens zwölf Personen seit mindestens 14 Tagen durchgehend zum geschlossenen Test angemeldet sein. Rückmeldungen, Nutzung, Änderungen und Produktionsreife dokumentieren. Anschließend Produktionszugang beantragen. Ein interner Test erfüllt diese Bedingung nicht. [Testanforderungen](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)
- Kontotyp, Erstellungsdatum, Verifizierungsstand und Produktionszugang in der Play Console prüfen. Hier wurde kein Konto eingesehen. Die Testdauer allein erlaubt keine Zusage eines Starttermins.

## Ziel-API und Daten

Für neue Smartphone-Apps und Updates gilt seit 31. August 2026 mindestens Android 16 (API 36). [StayOns Gradle-Modul](../../app/build.gradle.kts) setzt bereits targetSdk 36 und behält minSdk 33. [Play-Vorgabe](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en)

Ab dem geschlossenen Test ist die Datensicherheitserklärung auch ohne Datenerhebung erforderlich. Ausschließlich interne Tests sind vom Formular ausgenommen. Im [Manifest](../../app/src/main/AndroidManifest.xml) fehlt die Internetberechtigung, im [Modul](../../app/build.gradle.kts) sind nur Testabhängigkeiten deklariert. Vor der Angabe „keine Erhebung oder Weitergabe“ das tatsächliche Release einschließlich Bibliotheken und Datenflüssen prüfen. [Datensicherheit](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en)

Play verlangt eine öffentliche Datenschutz-URL in der Console sowie einen Link oder Text in der App. App oder Herausgeber, Kontakt, Datenverarbeitung, Aufbewahrung und Löschung erläutern. In den [bisherigen Texten](../../app/src/main/res/values/strings.xml) fehlt eine Datenschutzerklärung. Für den Entwurf bietet sich ein lokal verfügbarer Text auf der Einstellungsseite an. [Google-Play-Programmrichtlinien, Abschnitt Privacy Policy](https://support.google.com/googleplay/android-developer/answer/18977446?hl=en&rd=1)

## Vordergrunddienst

Das [Manifest](../../app/src/main/AndroidManifest.xml) enthält beide Dienstberechtigungen, den Typ specialUse und die Begründung in PROPERTY_SPECIAL_USE_FGS_SUBTYPE. [StayOnService](../../app/src/main/java/de/obxy/stayon/StayOnService.kt) übergibt den Typ ab Android 14 und nutzt auf Android 13 den bisherigen Startpfad. Android sieht specialUse für begründete Fälle außerhalb der übrigen Typen vor. Google prüft die Begründung bei der Einreichung. [Android-Diensttypen](https://developer.android.com/develop/background-work/services/fgs/service-types#special-use)

Für die [Play-Erklärung](https://support.google.com/googleplay/android-developer/answer/13392821?hl=en) und die [Dienstregeln](https://support.google.com/googleplay/android-developer/answer/16559646?hl=en) folgende Nachweise vorbereiten.

1. Kernfunktion und Wahl des Typs erklären. Nutzer starten das Wachhalten ausdrücklich über die Kachel, auch für andere Apps. Bei Aufschub oder Unterbrechung kann der Bildschirm bereits während der gewünschten Sitzung ausgehen. Darlegen, weshalb die anderen Diensttypen dafür nicht passen.
2. Video verlinken. Empfohlener Ablauf gemäß [Spezifikation](../specification.md) ist das Hinzufügen der Kachel, Start, App-Wechsel über den normalen Bildschirm-Timeout hinaus und Beenden per Kachel. Sichtbaren Status, Abbruch über die Einstellungsseite und automatisches Ende bei erreichter Grenze belegen.
3. Besonders „Unbegrenzt“, verweigerte Benachrichtigungsberechtigung und deaktiviertes „Beim Sperren deaktivieren“ begründen. Belegen, wie Nutzer die Sitzung erkennen und jederzeit beenden können und warum der Dienst nur für die erforderliche Dauer läuft.

Diese Nachweise bereiten die Prüfung vor. Ob Google den konkreten Einsatz akzeptiert, bleibt bis zur Entscheidung offen.
