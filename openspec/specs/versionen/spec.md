# versionen

## Purpose
Fruehere Staende jeder Seite bleiben erhalten, damit Personen nachvollziehen koennen, was sich geaendert hat, und versehentliche Aenderungen rueckgaengig machen koennen.

## Requirements

### Requirement: Versionen speichern
Das System SHALL beim Speichern eine Version mit Titel, Inhalt, Zeit und Person ablegen. Speicherungen derselben Person innert 10 Minuten SHALL in einer Version zusammengefasst werden.

#### Scenario: Laufendes Tippen
- **WHEN** eine Person waehrend 5 Minuten mehrmals automatisch speichert
- **THEN** entsteht dafuer eine einzige Version

### Requirement: Versionen ansehen und wiederherstellen
Personen SHALL die Versionsliste einer Seite sehen und eine fruehere Version schreibgeschuetzt ansehen koennen. Personen mit Schreibrecht SHALL eine Version wiederherstellen koennen, wobei der aktuelle Stand als Version erhalten MUST bleiben.

#### Scenario: Wiederherstellen
- **WHEN** eine Person eine fruehere Version wiederherstellt
- **THEN** wird diese zum aktuellen Stand und der bisherige Stand erscheint in der Liste
