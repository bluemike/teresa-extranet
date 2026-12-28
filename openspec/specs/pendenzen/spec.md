# pendenzen

## Purpose
Alle Aufgaben aus den Seiten eines Projekts erscheinen in einer Uebersicht, damit offene Punkte aus Sitzungen nicht verloren gehen.

## Requirements

### Requirement: Aufgaben aus Seiten sammeln
Das System SHALL beim Speichern einer Seite deren Aufgaben mit Text, erwaehnter Person, Faelligkeitsdatum und Erledigt-Status erfassen.

#### Scenario: Aufgabe mit Person und Datum
- **WHEN** eine Aufgabe eine Erwaehnung und ein Datum enthaelt
- **THEN** zeigt die Uebersicht die Person in der Spalte «Wer» und das Datum unter «Faellig»

### Requirement: Pendenzenuebersicht
Das System SHALL pro Projekt eine Uebersicht mit Filter «Offen» oder «Alle» und Filter nach Person zeigen, mit Link zur jeweiligen Seite. Ueberfaellige offene Aufgaben SHALL rot markiert sein.

#### Scenario: Ueberfaellige Aufgabe
- **WHEN** das Faelligkeitsdatum einer offenen Aufgabe vor heute liegt
- **THEN** ist das Datum rot hervorgehoben

#### Scenario: Abhaken
- **WHEN** eine Person eine Aufgabe erledigen will
- **THEN** hakt sie diese auf der Seite selbst ab und die Uebersicht zeigt sie danach als erledigt
