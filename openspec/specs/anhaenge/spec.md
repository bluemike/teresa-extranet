# anhaenge

## Purpose
Protokolle, Offerten, Praesentationen und Bilder liegen direkt bei der Seite, zu der sie gehoeren, mit denselben Rechten wie die Seite.

## Requirements

### Requirement: Dateien hochladen
Personen mit Schreibrecht SHALL Dateien bis 20 MB per Knopf, durch Ziehen auf den Bereich «Anhaenge» oder durch Ziehen und Einfuegen in den Text an eine Seite haengen koennen. Pro Projekt SHALL hoechstens 2 GB belegt werden.

#### Scenario: Bild in den Text ziehen
- **WHEN** eine Person ein PNG- oder JPEG-Bild in den Text zieht oder einfuegt
- **THEN** wird es als Anhang gespeichert und erscheint an dieser Stelle im Text

#### Scenario: Dokument einfuegen
- **WHEN** eine Person ein PDF ueber «Datei» in der Werkzeugleiste waehlt
- **THEN** wird es als Anhang gespeichert und als Link mit dem Dateinamen in den Text eingefuegt

#### Scenario: Zu grosse Datei
- **WHEN** eine Datei groesser als 20 MB ist
- **THEN** lehnt das System ab und nennt die Grenze

### Requirement: Rechte und sichere Auslieferung
Anhaenge MUST nur fuer Personen abrufbar sein, die die Seite sehen duerfen. Nur PNG, JPEG, GIF und WebP SHALL im Browser angezeigt werden, alles andere MUST als Download ausgeliefert werden. Ausfuehrbare Dateien, HTML und SVG MUST abgelehnt werden.

#### Scenario: Interne Seite
- **WHEN** eine Kundenperson die Adresse eines Anhangs einer internen Seite aufruft
- **THEN** antwortet das System mit 404

### Requirement: Anhaenge verwalten
Die Seite SHALL ihre Anhaenge mit Name, Groesse, Person und Zeit auflisten. Personen mit Schreibrecht SHALL Anhaenge nach Bestaetigung loeschen koennen. Hochladen und Loeschen SHALL protokolliert werden.

#### Scenario: Seite geloescht
- **WHEN** eine Seite geloescht wird
- **THEN** werden auch ihre Anhaenge geloescht
