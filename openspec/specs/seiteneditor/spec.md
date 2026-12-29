# seiteneditor

## Purpose
Seiten werden direkt im Browser im Confluence-Stil bearbeitet, mit Bausteinen fuer Projektsitzungen und Dokumentation wie Tabellen, Aufgaben, Datum, Status und Erwaehnungen.

## Requirements

### Requirement: Formatierung und Bausteine
Der Editor SHALL Ueberschriften, Fett, Kursiv, Listen, nummerierte Listen, Zitate, Trennlinien, Links, Tabellen, Aufgabenlisten mit Checkboxen, Datum, Status, Erwaehnungen und Hinweiskaesten (Info, Warnung, Entscheid) sowie Bilder und Dateien als Anhang (siehe anhaenge) anbieten.

#### Scenario: Werkzeugleiste
- **WHEN** eine Person mit Schreibrecht eine Seite bearbeitet
- **THEN** steht oberhalb des Inhalts eine haftende Werkzeugleiste mit den wichtigsten Bausteinen

#### Scenario: Tabelle bearbeiten
- **WHEN** der Cursor in einer Tabelle steht
- **THEN** bietet die Werkzeugleiste Zeile und Spalte hinzufuegen oder entfernen sowie Tabelle loeschen

### Requirement: Slash-Menue
Der Editor SHALL beim Tippen von «/» ein filterbares Menue der Bausteine zeigen, bedienbar mit Pfeiltasten, Enter, Tab und Escape.

#### Scenario: Tabelle per Slash
- **WHEN** eine Person «/tab» tippt und Enter drueckt
- **THEN** ersetzt der Editor den Text durch eine Tabelle 3 mal 3 mit Kopfzeile

### Requirement: Erwaehnungen
Der Editor SHALL beim Tippen von «@» die Personen des Projekts zur Auswahl anbieten und die Auswahl als Chip einfuegen.

#### Scenario: Person erwaehnen
- **WHEN** eine Person «@Le» tippt und einen Vorschlag waehlt
- **THEN** steht die erwaehnte Person als Chip im Text

### Requirement: Datum und Status
Datum SHALL als Chip mit Datumsauswahl und Anzeige im Format TT.MM.JJJJ erscheinen. Status SHALL die Werte Offen, In Arbeit, Erledigt und Blockiert mit eigener Farbe haben.

#### Scenario: Status aendern
- **WHEN** eine Person beim Status-Chip einen anderen Wert waehlt
- **THEN** aendern sich Wert und Farbe und die Seite wird gespeichert

### Requirement: Automatisches Speichern
Das System SHALL Aenderungen an Titel und Inhalt ohne Speichern-Knopf etwa 1 Sekunde nach der letzten Eingabe sichern und den Stand anzeigen. Aenderungen MUST beim Seitenwechsel und beim Schliessen des Fensters noch gesichert werden. Laden einer Seite MUST NOT als Aenderung gelten.

#### Scenario: Stand anzeigen
- **WHEN** eine Person tippt
- **THEN** wechselt die Anzeige von «Aenderungen» ueber «Speichert» zu «Gespeichert»

#### Scenario: Speichern scheitert
- **WHEN** der Server nicht erreichbar ist
- **THEN** zeigt das System «Nicht gespeichert» und versucht es mit der naechsten Aenderung erneut

### Requirement: Gleichzeitiges Bearbeiten (Etappe 1)
In Etappe 1 SHALL der zuletzt gespeicherte Stand gelten. Echtzeit-Zusammenarbeit mit Yjs und Hocuspocus ist fuer Etappe 2 vorgesehen.

#### Scenario: Zwei Personen auf derselben Seite
- **WHEN** zwei Personen dieselbe Seite nacheinander speichern
- **THEN** gilt der spaetere Stand und der fruehere bleibt in den Versionen erhalten
