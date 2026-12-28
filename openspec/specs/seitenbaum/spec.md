# seitenbaum

## Purpose
Jedes Projekt hat einen Baum aus beliebig tief verschachtelten Seiten, in dem Personen navigieren, Seiten anlegen, verschieben, suchen und loeschen.

## Requirements

### Requirement: Verschachtelte Seiten
Das System SHALL pro Kunde einen Seitenbaum mit beliebiger Tiefe und fester Reihenfolge der Geschwister fuehren.

#### Scenario: Projekt oeffnen
- **WHEN** eine Person ein Projekt waehlt
- **THEN** zeigt die Seitenleiste den Baum mit auf- und zuklappbaren Zweigen und oeffnet die erste Seite der obersten Ebene

#### Scenario: Pfad
- **WHEN** eine Unterseite geoeffnet ist
- **THEN** zeigt das System oberhalb des Titels den Pfad zu den Elternseiten als Links

### Requirement: Seite anlegen
Personen mit Schreibrecht SHALL auf oberster Ebene oder als Unterseite neue Seiten anlegen koennen, leer oder aus einer Vorlage.

#### Scenario: Unterseite anlegen
- **WHEN** eine Person beim Knoten «+» waehlt, einen Titel eingibt und bestaetigt
- **THEN** entsteht die Seite als letztes Kind und wird geoeffnet

### Requirement: Verschieben per Ziehen
Personen mit Schreibrecht SHALL Seiten per Ziehen und Ablegen unter eine andere Seite oder auf die oberste Ebene verschieben koennen. Eine Seite MUST NOT unter sich selbst oder einen eigenen Nachfahren verschoben werden.

#### Scenario: Ungueltiges Ziel
- **WHEN** eine Seite auf einen ihrer Nachfahren gezogen wird
- **THEN** lehnt das System ab und der Baum bleibt unveraendert

### Requirement: Suche
Das System SHALL Titel und Inhalt der fuer die Person sichtbaren Seiten eines Projekts durchsuchen.

#### Scenario: Treffer
- **WHEN** eine Person einen Suchbegriff eingibt und Enter drueckt
- **THEN** listet das System passende Seiten als Links auf

### Requirement: Seite loeschen
Personen mit Schreibrecht SHALL eine Seite samt Unterseiten nach Bestaetigung loeschen koennen.

#### Scenario: Loeschen bestaetigen
- **WHEN** eine Person «Seite loeschen» waehlt und bestaetigt
- **THEN** entfernt das System die Seite, ihre Unterseiten und deren Aufgaben
