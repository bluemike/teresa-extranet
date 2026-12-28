# zugriffsrechte

## Purpose
Legt fest, wer welche Projekte und Seiten sehen und bearbeiten darf, damit Kunden nur ihr eigenes Projekt sehen und interne Notizen von Ayanta intern bleiben.

## Requirements

### Requirement: Rollen
Das System SHALL die Rollen Admin, Bearbeiten (EDITOR) und Lesen (LESER) kennen. Die Rolle Admin MUST Personen von Ayanta vorbehalten sein.

#### Scenario: Lesende Person
- **WHEN** eine Person mit der Rolle Lesen eine Seite oeffnet
- **THEN** ist der Editor schreibgeschuetzt und Aktionen wie Anlegen, Verschieben und Loeschen fehlen

#### Scenario: Admin fuer Kundenperson
- **WHEN** jemand einer Kundenperson oder einer externen Person die Rolle Admin geben will
- **THEN** lehnt das System dies ab

### Requirement: Mandantentrennung
Personen eines Kunden und externe Dritte MUST genau einem Kunden zugeordnet sein und SHALL nur dessen Seiten, Personen und Pendenzen sehen.

#### Scenario: Zugriff auf fremdes Projekt
- **WHEN** eine Kundenperson Daten eines anderen Kunden ueber die API anfragt
- **THEN** antwortet das System mit 403 oder 404 und gibt keine Inhalte preis

### Requirement: Ayanta projektuebergreifend
Ayanta-Admins SHALL alle Projekte sehen. Andere Ayanta-Personen SHALL nur Projekte sehen, denen sie mit einer Rolle zugeteilt sind.

#### Scenario: Zuteilung entfernt
- **WHEN** ein Admin die Zuteilung einer Ayanta-Person zu einem Projekt entfernt
- **THEN** verschwindet das Projekt fuer diese Person aus der Auswahl

### Requirement: Interne Seiten
Seiten mit der Eigenschaft «intern» und alle ihre Unterseiten MUST nur fuer Ayanta sichtbar sein, im Seitenbaum, in der Suche, in den Pendenzen und beim Kopieren.

#### Scenario: Kundenperson und interner Zweig
- **WHEN** eine Kundenperson den Seitenbaum laedt oder eine interne Seite direkt aufruft
- **THEN** fehlt der ganze interne Zweig und der direkte Aufruf ergibt 404

#### Scenario: Pendenzen aus internen Seiten
- **WHEN** eine Aufgabe auf einer internen Seite steht
- **THEN** erscheint sie nicht in den Pendenzen von Kundenpersonen
