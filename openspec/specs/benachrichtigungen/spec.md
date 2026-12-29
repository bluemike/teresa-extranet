# benachrichtigungen

## Purpose
Personen erfahren per E-Mail von Aenderungen an Seiten, die sie beobachten, und davon, dass jemand sie mit @ erwaehnt hat, ohne das Extranet staendig oeffnen zu muessen.

## Requirements

### Requirement: Seiten beobachten
Personen SHALL jede Seite, die sie sehen duerfen, beobachten und das Beobachten wieder beenden koennen, wahlweise mit allen Unterseiten. Wer eine Seite anlegt oder kopiert, SHALL die neue Seite automatisch beobachten.

#### Scenario: Mit Unterseiten
- **WHEN** eine Person eine Seite mit «Auch Unterseiten» beobachtet
- **THEN** gelten Aenderungen und neue Seiten im ganzen Zweig als beobachtet, und Unterseiten zeigen «Wird ueber ... beobachtet»

### Requirement: Gebuendelte Aenderungsmails
Das System SHALL Aenderungen an beobachteten Seiten pro Person sammeln und erst versenden, wenn seit der letzten Aenderung die eingestellte Wartezeit (Standard 10 Minuten) vergangen ist. Eigene Aenderungen MUST NOT gemeldet werden.

#### Scenario: Laufendes Bearbeiten
- **WHEN** jemand eine beobachtete Seite waehrend 20 Minuten laufend bearbeitet
- **THEN** erhaelt die beobachtende Person danach eine einzige Mail mit dieser Seite und dem Namen der bearbeitenden Person

### Requirement: Erwaehnungen
Wird eine Person mit @ neu in einem Absatz, einer Ueberschrift oder einer Aufgabe erwaehnt, SHALL das System ihr beim naechsten Versandlauf eine Mail mit Seite, Projekt, Absender und dem betreffenden Text schicken. Eine Erwaehnung, die schon vorher auf der Seite stand, MUST NOT erneut gemeldet werden.

#### Scenario: Erwaehnung in einer Aufgabe
- **WHEN** eine Person in einer Aufgabe «Bitte pruefen @Erika Muster» schreibt
- **THEN** erhaelt Erika Muster innert etwa einer Minute eine Mail «Sie wurden im TERESA-Extranet erwaehnt» mit dem Aufgabentext und einem Link zur Seite

### Requirement: Nur sichtbare Inhalte melden
Das System MUST beim Versand pruefen, ob die empfangende Person die Seite noch sehen darf (Projektzugang, interne Seiten nur fuer Ayanta), und sonst nichts melden. Gesperrte und abgelaufene Konten MUST keine Mails erhalten.

#### Scenario: Kunde auf interner Seite erwaehnt
- **WHEN** eine Kundenperson auf einer internen Seite erwaehnt wird
- **THEN** erhaelt sie keine Mail

### Requirement: Benachrichtigungen verwalten
Personen SHALL auf der Seite «Benachrichtigungen» alle Mails ein- oder ausschalten und ihre beobachteten Seiten sehen und einzeln entfernen koennen. Jede Mail SHALL einen Link dorthin enthalten.

#### Scenario: Mails ausschalten
- **WHEN** eine Person «E-Mails erhalten» ausschaltet
- **THEN** verschickt das System ihr keine Aenderungs- und Erwaehnungsmails mehr

### Requirement: Einladungen per E-Mail
Ist der Versand eingerichtet, SHALL das System Einladungen fuer lokale Konten direkt per Mail mit dem Einladungslink verschicken und den Link in der Verwaltung weiterhin anzeigen.

#### Scenario: Versand nicht eingerichtet
- **WHEN** kein Absender konfiguriert ist
- **THEN** zeigt die Verwaltung den Link zum Weitergeben und weist darauf hin, dass keine Mail verschickt wurde

### Requirement: Versand ueber Microsoft 365
Das System SHALL Mails ueber Microsoft Graph aus einem Ayanta-Postfach (z.B. extranet@ayanta.ch) mit der Entra-App des Extranets versenden. Die Berechtigung zum Senden MUST auf dieses eine Postfach beschraenkt sein.

#### Scenario: Microsoft lehnt ab
- **WHEN** Microsoft eine Mail ablehnt oder nicht erreichbar ist
- **THEN** bleibt die Meldung offen und wird beim naechsten Lauf erneut versucht
