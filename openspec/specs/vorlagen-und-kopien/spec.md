# vorlagen-und-kopien

## Purpose
Wiederkehrende Seiten wie Sitzungsprotokolle entstehen aus Vorlagen, und bestehende Seiten lassen sich kopieren und anpassen, auch in ein anderes Projekt.

## Requirements

### Requirement: Seite als Vorlage
Personen mit Schreibrecht SHALL eine Seite als Vorlage markieren koennen. Vorlagen SHALL im Dialog «Neue Seite» zur Auswahl stehen.

#### Scenario: Neue Seite aus Vorlage
- **WHEN** eine Person beim Anlegen eine Vorlage waehlt
- **THEN** uebernimmt die neue Seite den Inhalt der Vorlage, mit offenen Aufgaben

### Requirement: Seite kopieren
Personen mit Schreibrecht SHALL eine Seite mit frei waehlbarem Titel und Ablageort kopieren koennen, optional mit Unterseiten, mit Aufgaben als offen und ohne interne Unterseiten.

#### Scenario: Mit Unterseiten kopieren
- **WHEN** eine Person «Unterseiten mitkopieren» waehlt
- **THEN** entsteht der ganze Zweig in gleicher Struktur am Ziel

#### Scenario: Interne Unterseiten
- **WHEN** «Interne Unterseiten weglassen» gewaehlt ist
- **THEN** fehlen interne Zweige in der Kopie

### Requirement: Kopie in ein anderes Projekt
Beim Kopieren in ein anderes Projekt MUST das System Erwaehnungen durch «[Person]» und Daten durch «[Datum]» ersetzen, damit keine Personen und Termine eines Kunden zu einem anderen wandern.

#### Scenario: Von LUPS nach CERENEO
- **WHEN** eine Ayanta-Person eine LUPS-Sitzung nach CERENEO kopiert
- **THEN** enthaelt die Kopie keine Erwaehnungen von LUPS-Personen und keine LUPS-Termine
